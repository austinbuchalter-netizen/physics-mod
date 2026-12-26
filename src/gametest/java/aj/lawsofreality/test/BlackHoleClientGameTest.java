package aj.lawsofreality.test;

import java.util.concurrent.atomic.AtomicLong;

import aj.lawsofreality.blackhole.BlackHoleEntity;
import aj.lawsofreality.blackhole.BlackHoleTimeline;
import aj.lawsofreality.registry.ModEntities;

import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.fabricmc.fabric.api.client.gametest.v1.world.TestWorldSave;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;

import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

/** Lights real black holes in a world of their own and watches everything they do. */
public class BlackHoleClientGameTest implements FabricClientGameTest {
	private static final AtomicLong TICK_START = new AtomicLong();
	private static final AtomicLong SLOWEST_TICK = new AtomicLong();

	@Override
	public void runTest(ClientGameTestContext context) {
		ServerTickEvents.START_SERVER_TICK.register(_ -> TICK_START.set(System.nanoTime()));
		ServerTickEvents.END_SERVER_TICK.register(_ -> SLOWEST_TICK.accumulateAndGet(System.nanoTime() - TICK_START.get(), Math::max));
		TestWorldSave save;
		int renderDistance = context.computeOnClient(client -> client.options.renderDistance().get());
		context.runOnClient(client -> client.options.renderDistance().set(12));

		try (TestSingleplayerContext world = context.worldBuilder().create()) {
			save = world.getWorldSave();
			watchOneFromAfar(context, world);
			standTooClose(context, world);
			swallowSolidGround(context, world);
			// Leave one running, to be continued after reloading the world.
			world.getServer().runCommand("gamemode creative @a");
			world.getServer().runCommand("tp @a 1000 -60 1000 0 0");
			context.waitTicks(40);
			world.getServer().runOnServer(server -> BlackHoleEntity.create(server.overworld(), new BlockPos(1000, -40, 1040)));
			context.waitTicks(60);
			check(age(world) >= 50, "The black hole should be growing before the world closes");
		}

		try (TestSingleplayerContext world = save.open()) {
			context.waitTicks(20);
			int age = age(world);
			check(age >= 50 && age < BlackHoleTimeline.COLLAPSE_START, "The black hole should continue where it was but its age is " + age);
			waitForEnd(world);
		}

		context.runOnClient(client -> client.options.renderDistance().set(renderDistance));
	}

	private static void watchOneFromAfar(ClientGameTestContext context, TestSingleplayerContext world) {
		BlockPos start = context.computeOnClient(client -> client.player.blockPosition());
		BlockPos hole = start.offset(0, 2, 44);
		buildScenery(world, hole);
		world.getServer().runCommand("gamemode spectator @a");
		context.getInput().lookAt(0, 0);
		context.waitTicks(40);
		int bedrock = world.getServer().computeOnServer(server -> count(server.overworld(), hole, 60, Blocks.BEDROCK.defaultBlockState()));
		SLOWEST_TICK.set(0);
		world.getServer().runCommand("setblock %d %d %d laws-of-reality:black_hole".formatted(hole.getX(), hole.getY(), hole.getZ()));
		world.getServer().runCommand("setblock %d %d %d redstone_block".formatted(hole.getX() + 1, hole.getY(), hole.getZ()));

		screenshotAt(context, world, 38, "black_hole_1_forming");
		screenshotAt(context, world, 150, "black_hole_2_feeding");
		screenshotAt(context, world, 278, "black_hole_3_full");
		screenshotAt(context, world, 312, "black_hole_4_collapse");
		System.out.println("Black hole: slowest tick while swallowing was " + SLOWEST_TICK.getAndSet(0) / 1_000_000 + " ms");
		waitForEnd(world);
		System.out.println("Black hole: slowest tick while exploding was " + SLOWEST_TICK.get() / 1_000_000 + " ms");
		context.waitTicks(100);
		context.takeScreenshot("black_hole_6_crater");

		world.getServer().runOnServer(server -> {
			ServerLevel level = server.overworld();
			check(count(level, hole, 54, null) == 0, "Everything within 54 blocks should be gone except bedrock");
			check(count(level, hole, 60, Blocks.BEDROCK.defaultBlockState()) == bedrock, "All bedrock should survive");
			check(level.getBlockState(hole.offset(70, -3, 0)).is(Blocks.GRASS_BLOCK), "The ground 70 blocks away should be untouched");
			check(level.getEntities(EntityTypes.PIG, _ -> true).isEmpty(), "The pigs should have been swallowed");
			check(level.getEntities(EntityTypes.ITEM, _ -> true).isEmpty(), "Nothing should have dropped");
		});
		world.getServer().runCommand("gamemode survival @a");
	}

	private static void standTooClose(ClientGameTestContext context, TestSingleplayerContext world) {
		world.getServer().runCommand("tp @a 500 -60 500 0 0");
		context.waitTicks(40);
		world.getServer().runOnServer(server -> BlackHoleEntity.create(server.overworld(), new BlockPos(500, -57, 514)));
		int ticks = context.waitFor(client -> client.player.isDeadOrDying(), 400);
		System.out.println("Black hole: a player 14 blocks away survived for " + ticks + " ticks");
		check(ticks > 40 && ticks < BlackHoleTimeline.EXPLOSION_TIME, "The player should be pulled in, not blown up, but died after " + ticks);
		context.waitTicks(5);
		context.takeScreenshot("black_hole_7_death");
		context.runOnClient(client -> client.player.respawn());
		waitForEnd(world);
		context.waitTicks(20);
	}

	private static void waitForEnd(TestSingleplayerContext world) {
		world.getServer().waitFor(server -> age(server) == -1, 4 * BlackHoleTimeline.END);
	}

	/** Deep, solid ground is the most work a black hole can have, so this shows whether the server keeps up. */
	private static void swallowSolidGround(ClientGameTestContext context, TestSingleplayerContext world) {
		BlockPos hole = new BlockPos(-500, 0, -500);
		world.getServer().runCommand("gamemode spectator @a");
		world.getServer().runCommand("tp @a -500 45 -615 0 18");
		context.waitTicks(100);
		world.getServer().runOnServer(server -> {
			for (BlockPos pos : BlockPos.betweenClosed(hole.offset(-70, -62, -70), hole.offset(70, -2, 70))) {
				BlockState state = (pos.getY() == -2 ? Blocks.GRASS_BLOCK : pos.getY() > -6 ? Blocks.DIRT : Blocks.STONE).defaultBlockState();
				server.overworld().setBlock(pos, state, Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
			}
		});

		for (String tree : new String[] {"oak -508 -1 -494", "oak -490 -1 -492", "birch -495 -1 -508", "birch -510 -1 -505", "oak -486 -1 -503", "oak -500 -1 -488"}) {
			world.getServer().runCommand("place feature minecraft:" + tree);
		}

		context.waitTicks(100);
		SLOWEST_TICK.set(0);
		world.getServer().runOnServer(server -> BlackHoleEntity.create(server.overworld(), hole));
		screenshotAt(context, world, 270, "black_hole_8_ground");
		world.getServer().waitFor(server -> age(server) >= BlackHoleTimeline.EXPLOSION_TIME - 1, 400);
		long swallowing = SLOWEST_TICK.getAndSet(0) / 1_000_000;

		for (int ticks : new int[] {4, 10, 18, 32, 50, 75}) {
			screenshotAt(context, world, BlackHoleTimeline.EXPLOSION_TIME + ticks, "black_hole_9_blast_%02d".formatted(ticks));
		}

		waitForEnd(world);
		long exploding = SLOWEST_TICK.get() / 1_000_000;
		System.out.println("Black hole: in solid ground the slowest tick was " + swallowing + " ms while swallowing and " + exploding + " ms while exploding");
		context.waitTicks(200);
		context.takeScreenshot("black_hole_10_ground_crater");
		check(swallowing < 250 && exploding < 250, "The server should not freeze");
	}

	private static void buildScenery(TestSingleplayerContext world, BlockPos hole) {
		String[] commands = {
				"fill ~-9 ~-2 ~-4 ~-4 ~2 ~2 oak_planks hollow", "fill ~-8 ~3 ~-3 ~-5 ~3 ~1 bricks", "setblock ~-6 ~0 ~-4 glass",
				"fill ~6 ~-2 ~-2 ~8 ~6 ~0 stone_bricks", "fill ~7 ~7 ~-1 ~7 ~8 ~-1 gold_block",
				"fill ~-3 ~-3 ~-12 ~3 ~-3 ~-9 water", "setblock ~5 ~-2 ~-6 obsidian", "setblock ~4 ~-2 ~-8 bedrock",
				"setblock ~-6 ~-1 ~-1 chest{Items:[{Slot:0b,id:\"minecraft:diamond\",count:64}]}",
				"summon pig ~2 ~-2 ~-7", "summon pig ~-2 ~-2 ~-8", "summon item ~1 ~-2 ~-6 {Item:{id:\"minecraft:emerald\",count:1}}"};

		for (String command : commands) {
			world.getServer().runCommand("execute positioned %d %d %d run %s".formatted(hole.getX(), hole.getY(), hole.getZ(), command));
		}
	}

	private static void screenshotAt(ClientGameTestContext context, TestSingleplayerContext world, int age, String name) {
		world.getServer().waitFor(server -> age(server) >= age, 400);
		context.takeScreenshot(name);
	}

	/** Blocks of this kind within a sphere, or all blocks except air and bedrock if the kind is null. */
	private static int count(ServerLevel level, BlockPos center, int radius, BlockState kind) {
		int count = 0;

		for (BlockPos pos : BlockPos.betweenClosed(center.offset(-radius, -radius, -radius), center.offset(radius, radius, radius))) {
			if (pos.distSqr(center) <= radius * radius && !level.isOutsideBuildHeight(pos)) {
				BlockState state = level.getBlockState(pos);

				if (kind == null ? !state.isAir() && !state.is(Blocks.BEDROCK) : state == kind) {
					count++;
				}
			}
		}

		return count;
	}

	private static int age(TestSingleplayerContext world) {
		return world.getServer().computeOnServer(BlackHoleClientGameTest::age);
	}

	/** Age of the only black hole, or -1 if there is none. */
	private static int age(MinecraftServer server) {
		return server.overworld().getEntities(ModEntities.BLACK_HOLE, _ -> true).stream().mapToInt(BlackHoleEntity::age).findFirst().orElse(-1);
	}

	private static void check(boolean condition, String message) {
		if (!condition) {
			throw new AssertionError(message);
		}
	}
}
