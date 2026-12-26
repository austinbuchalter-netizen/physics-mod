package aj.lawsofreality.blackhole;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;

import aj.lawsofreality.LawsOfReality;
import aj.lawsofreality.registry.ModEntities;

import net.fabricmc.fabric.api.networking.v1.PlayerLookup;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.level.TicketType;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.TagKey;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageType;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** A lit black hole. See {@link BlackHoleTimeline} for what happens when. */
public class BlackHoleEntity extends Entity {
	/** Blocks in this tag survive. Blocks that cannot be broken in survival mode, such as bedrock, always do. */
	public static final TagKey<Block> IMMUNE = TagKey.create(Registries.BLOCK, LawsOfReality.id("black_hole_immune"));
	public static final ResourceKey<DamageType> DAMAGE = ResourceKey.create(Registries.DAMAGE_TYPE, LawsOfReality.id("black_hole"));

	private static final EntityDataAccessor<Integer> SYNCED_AGE = SynchedEntityData.defineId(BlackHoleEntity.class, EntityDataSerializers.INT);
	private static final int AGE_SYNC_INTERVAL = 20;

	/**
	 * Swallowed blocks change silently: no drops, no spilled chests, and no updates that would make thousands of
	 * neighbors react. The edge of the final crater is updated normally, so sand falls and water flows in.
	 */
	private static final int SILENT = Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE | Block.UPDATE_SUPPRESS_DROPS | Block.UPDATE_SKIP_BLOCK_ENTITY_SIDEEFFECTS;
	private static final int EDGE = Block.UPDATE_ALL | Block.UPDATE_SUPPRESS_DROPS | Block.UPDATE_SKIP_BLOCK_ENTITY_SIDEEFFECTS;
	private static final double EDGE_WIDTH = 1.5;

	private static final double MAX_INWARD_SPEED = 0.9;
	private static final float DAMAGE_PER_HIT = 12.0F;
	/** Vanilla damages and throws entities up to twice this far. TNT has 4. */
	private static final float EXPLOSION_POWER = 40.0F;
	/** Flying blocks are only decoration, so clients get a sample of the swallowed blocks. */
	private static final int MAX_DEBRIS_PER_TICK = 8;
	private static final int MAX_DEBRIS = 280;

	/**
	 * Time one tick may spend on removing blocks. A tick lasts 50 ms, so the game keeps running smoothly and a slow
	 * server simply takes a little longer to finish the crater.
	 */
	private static final long WORK_NANOS_PER_TICK = 25_000_000;
	/** Keeps the whole crater loaded, also where no player is near, or it would end at a straight wall. */
	private static final int LOADED_CHUNK_RADIUS = (int) Math.ceil(BlackHoleTimeline.BLAST_RADIUS / 16.0) + 1;

	private int age;
	/** How many entries of the crater shape have been dealt with. */
	private int cleared;
	/** Client only. */
	private final Deque<Debris> debris = new ArrayDeque<>();

	/** A swallowed block on its way in, as shown by the renderer. */
	public record Debris(BlockPos from, BlockState state, int startAge) {
		public static final int LIFETIME = 35;
	}

	public BlackHoleEntity(EntityType<? extends BlackHoleEntity> type, Level level) {
		super(type, level);
		noPhysics = true;
		setNoGravity(true);
	}

	/** Creates a black hole in the middle of a block. */
	public static void create(ServerLevel level, BlockPos pos) {
		BlackHoleEntity blackHole = new BlackHoleEntity(ModEntities.BLACK_HOLE, level);
		blackHole.setPos(Vec3.atCenterOf(pos));
		level.addFreshEntity(blackHole);
		level.playSound(null, pos, SoundEvents.CONDUIT_ACTIVATE, SoundSource.BLOCKS, 4.0F, 0.5F);
	}

	public int age() {
		return age;
	}

	public Iterable<Debris> debris() {
		return debris;
	}

	@Override
	public void tick() {
		super.tick();
		age++;
		pullEntities();

		if (level() instanceof ServerLevel level) {
			serverTick(level);
		} else {
			debris.removeIf(piece -> age - piece.startAge() > Debris.LIFETIME);
		}
	}

	private void serverTick(ServerLevel level) {
		if (age % AGE_SYNC_INTERVAL == 0) {
			entityData.set(SYNCED_AGE, age);
			level.getChunkSource().addTicketWithRadius(TicketType.PORTAL, chunkPosition(), LOADED_CHUNK_RADIUS);
		}

		clearBlocks(level);

		if (age < BlackHoleTimeline.EXPLOSION_TIME) {
			if (age % 40 == 1) {
				float pitch = 0.5F + 0.3F * age / BlackHoleTimeline.EXPLOSION_TIME;
				level.playSound(null, blockPosition(), SoundEvents.CONDUIT_AMBIENT, SoundSource.BLOCKS, 6.0F, pitch);
			}

			if (age == BlackHoleTimeline.COLLAPSE_START) {
				level.playSound(null, blockPosition(), SoundEvents.WARDEN_SONIC_CHARGE, SoundSource.BLOCKS, 8.0F, 0.6F);
			}
		} else if (age == BlackHoleTimeline.EXPLOSION_TIME) {
			explode(level);
		} else if (age >= BlackHoleTimeline.END && cleared == CraterShape.countWithin(BlackHoleTimeline.BLAST_RADIUS)) {
			discard();
		}
	}

	/** Removes the blocks that the timeline has reached, as far as the time for one tick allows. */
	private void clearBlocks(ServerLevel level) {
		int target = CraterShape.countWithin(BlackHoleTimeline.clearedRadius(age));

		if (cleared >= target) {
			return;
		}

		long deadline = System.nanoTime() + WORK_NANOS_PER_TICK;
		boolean feeding = age <= BlackHoleTimeline.COLLAPSE_START;
		int edge = CraterShape.countWithin(BlackHoleTimeline.BLAST_RADIUS - EDGE_WIDTH);
		BlockPos center = blockPosition();
		BlockPos.MutableBlockPos position = new BlockPos.MutableBlockPos();
		List<BlockPos> shownPositions = new ArrayList<>();
		List<BlockState> shownStates = new ArrayList<>();
		// Spread the visible samples over the whole layer.
		int sampleStep = Math.max(1, (target - cleared) / (MAX_DEBRIS_PER_TICK * 2));

		while (cleared < target) {
			if (cleared % 128 == 0 && System.nanoTime() > deadline) {
				break;
			}

			boolean atEdge = cleared >= edge;
			CraterShape.at(cleared++, center, position);

			if (level.isOutsideBuildHeight(position) || !level.isLoaded(position)) {
				continue;
			}

			BlockState state = level.getBlockState(position);

			if (state.isAir() || state.getDestroySpeed(level, position) < 0 || state.is(IMMUNE)) {
				continue;
			}

			level.setBlock(position, Blocks.AIR.defaultBlockState(), atEdge ? EDGE : SILENT);

			if (feeding && shownStates.size() < MAX_DEBRIS_PER_TICK && random.nextInt(sampleStep) == 0 && state.getRenderShape() == RenderShape.MODEL) {
				shownPositions.add(position.immutable());
				shownStates.add(state);
			}
		}

		if (!shownStates.isEmpty()) {
			SwallowedBlocksPayload payload = new SwallowedBlocksPayload(getId(), shownPositions, shownStates);

			for (ServerPlayer player : PlayerLookup.tracking(this)) {
				ServerPlayNetworking.send(player, payload);
			}
		}
	}

	/**
	 * Runs on both sides, but each side only moves the entities it is in charge of: the server moves mobs and items, and
	 * a player's own client moves that player, as with all player movement.
	 */
	private void pullEntities() {
		double reach = BlackHoleTimeline.PULL_RADIUS;
		Vec3 center = position();
		AABB area = AABB.ofSize(center, reach * 2, reach * 2, reach * 2);
		double swallowDistance = 1.2 + BlackHoleTimeline.size(age) * 0.6;

		for (Entity entity : level().getEntities(this, area, BlackHoleEntity::canBePulled)) {
			Vec3 toCenter = center.subtract(entity.getBoundingBox().getCenter());
			double distance = toCenter.length();
			double pull = BlackHoleTimeline.pull(age, distance);

			if (pull == 0.0) {
				continue;
			}

			if (level() instanceof ServerLevel level) {
				entity.resetFallDistance();

				if (entity instanceof ServerPlayer player) {
					// Being dragged through the air is not flying.
					player.connection.resetFlyingTicks();
				}

				if (distance < swallowDistance) {
					swallow(level, entity);
					continue;
				}
			}

			if (entity.isLocalInstanceAuthoritative() && distance > 0.1) {
				Vec3 direction = toCenter.scale(1.0 / distance);

				if (entity.getDeltaMovement().dot(direction) < MAX_INWARD_SPEED) {
					entity.addDeltaMovement(direction.scale(pull));
				}
			}
		}
	}

	private static boolean canBePulled(Entity entity) {
		if (entity.isSpectator() || entity instanceof BlackHoleEntity) {
			return false;
		}

		return !(entity instanceof Player player && player.getAbilities().flying);
	}

	private void swallow(ServerLevel level, Entity entity) {
		if (entity instanceof LivingEntity) {
			entity.hurtServer(level, damageSource(level), DAMAGE_PER_HIT);
		} else {
			entity.discard();
		}
	}

	private void explode(ServerLevel level) {
		// Vanilla handles the damage, the knockback and the sound. The blocks are removed by clearBlocks.
		level.explode(this, getX(), getY(), getZ(), EXPLOSION_POWER, Level.ExplosionInteraction.NONE);
		level.playSound(null, blockPosition(), SoundEvents.GENERIC_EXPLODE.value(), SoundSource.BLOCKS, 30.0F, 0.5F);
		level.playSound(null, blockPosition(), SoundEvents.LIGHTNING_BOLT_THUNDER, SoundSource.BLOCKS, 30.0F, 0.5F);
		level.sendParticles(ParticleTypes.CAMPFIRE_SIGNAL_SMOKE, true, true, getX(), getY(), getZ(), 300, 25.0, 10.0, 25.0, 0.05);
	}

	private DamageSource damageSource(ServerLevel level) {
		return new DamageSource(level.registryAccess().lookupOrThrow(Registries.DAMAGE_TYPE).getOrThrow(DAMAGE), this);
	}

	/** Client only. */
	public void addDebris(List<BlockPos> positions, List<BlockState> states) {
		for (int i = 0; i < positions.size() && debris.size() < MAX_DEBRIS; i++) {
			debris.add(new Debris(positions.get(i), states.get(i), age));
		}
	}

	@Override
	protected void defineSynchedData(SynchedEntityData.Builder builder) {
		builder.define(SYNCED_AGE, 0);
	}

	@Override
	public void onSyncedDataUpdated(EntityDataAccessor<?> key) {
		super.onSyncedDataUpdated(key);

		if (SYNCED_AGE.equals(key) && level().isClientSide()) {
			age = entityData.get(SYNCED_AGE);
		}
	}

	@Override
	protected void addAdditionalSaveData(ValueOutput output) {
		output.putInt("age", age);
		output.putInt("cleared", cleared);
	}

	@Override
	protected void readAdditionalSaveData(ValueInput input) {
		age = Math.max(0, input.getIntOr("age", 0));
		cleared = Math.max(0, input.getIntOr("cleared", CraterShape.countWithin(BlackHoleTimeline.clearedRadius(age))));
		entityData.set(SYNCED_AGE, age);
	}

	@Override
	public boolean hurtServer(ServerLevel level, DamageSource source, float amount) {
		return false;
	}

	@Override
	public boolean canUsePortal(boolean ignorePassengers) {
		return false;
	}

	/** Visible from as far away as clients know about it. */
	@Override
	public boolean shouldRenderAtSqrDistance(double distance) {
		return true;
	}
}
