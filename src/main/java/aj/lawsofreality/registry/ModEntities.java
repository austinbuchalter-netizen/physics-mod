package aj.lawsofreality.registry;

import aj.lawsofreality.LawsOfReality;
import aj.lawsofreality.blackhole.BlackHoleEntity;
import aj.lawsofreality.blackhole.CraterShape;
import aj.lawsofreality.blackhole.SwallowedBlocksPayload;

import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;

import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;

public final class ModEntities {
	private static final ResourceKey<EntityType<?>> BLACK_HOLE_KEY = ResourceKey.create(Registries.ENTITY_TYPE, LawsOfReality.id("black_hole"));
	public static final EntityType<BlackHoleEntity> BLACK_HOLE = Registry.register(BuiltInRegistries.ENTITY_TYPE, BLACK_HOLE_KEY,
			EntityType.Builder.<BlackHoleEntity>of(BlackHoleEntity::new, MobCategory.MISC)
					.sized(1.0F, 1.0F)
					.fireImmune()
					// In chunks, and in ticks. It never moves, so position updates are not needed.
					.clientTrackingRange(16)
					.updateInterval(Integer.MAX_VALUE)
					.build(BLACK_HOLE_KEY));

	private ModEntities() {
	}

	public static void initialize() {
		PayloadTypeRegistry.clientboundPlay().register(SwallowedBlocksPayload.TYPE, SwallowedBlocksPayload.CODEC);
		CraterShape.prepare();
	}
}
