package aj.lawsofreality.test;

import aj.lawsofreality.block.entity.FieldMachineBlockEntity;
import aj.lawsofreality.field.PhysicalLaw;
import aj.lawsofreality.registry.ModBlocks;

import net.fabricmc.fabric.api.gametest.v1.GameTest;

import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;

/** Pushes real mobs and items across a stone floor and measures how far they slide. */
public class FrictionGameTest {
	private static final BlockPos MACHINE = new BlockPos(4, 1, 4);
	private static final BlockPos SECOND_MACHINE = new BlockPos(4, 1, 5);
	private static final double PUSH = 0.15;

	@GameTest(maxTicks = 200)
	public void withoutAFieldThingsStopQuickly(GameTestHelper helper) {
		assertSlide(helper, null, 0.1, 0.6);
	}

	@GameTest(maxTicks = 200)
	public void lowFrictionLetsThingsSlideFar(GameTestHelper helper) {
		assertSlide(helper, PhysicalLaw.LOW_FRICTION, 3.0, 4.5);
	}

	@GameTest(maxTicks = 200)
	public void highFrictionStopsThingsAlmostAtOnce(GameTestHelper helper) {
		assertSlide(helper, PhysicalLaw.HIGH_FRICTION, 0.1, 0.25);
	}

	@GameTest(maxTicks = 200)
	public void frictionWorksOnWeightlessThings(GameTestHelper helper) {
		machine(helper, MACHINE, PhysicalLaw.GRAVITY_NULLIFICATION);
		machine(helper, SECOND_MACHINE, PhysicalLaw.HIGH_FRICTION);
		Entity pig = push(helper.spawnWithNoFreeWill(EntityTypes.PIG, new Vec3(3, 3, 4.5)));
		Entity item = push(helper.spawnItem(Items.DIAMOND, new Vec3(3, 3, 5.5)));
		helper.runAfterDelay(60, () -> {
			for (Entity entity : new Entity[] {pig, item}) {
				Vec3 position = helper.relativeVec(entity.position());
				helper.assertValueInBetween(0.1, position.x - 3, 0.25, "distance " + entity + " drifted");
				helper.assertValueInBetween(2.99, position.y, 3.01, "height of " + entity);
			}

			finish(helper);
		});
	}

	private static void assertSlide(GameTestHelper helper, PhysicalLaw law, double shortest, double longest) {
		for (int x = 0; x < 8; x++) {
			for (int z = 2; z < 8; z++) {
				helper.setBlock(new BlockPos(x, 1, z), Blocks.STONE);
			}
		}

		if (law != null) {
			machine(helper, MACHINE, law);
		}

		Entity pig = helper.spawnWithNoFreeWill(EntityTypes.PIG, new Vec3(2.5, 2, 3.5));
		Entity item = helper.spawnItem(Items.DIAMOND, new Vec3(2.5, 2, 5.5));
		// Give both a moment to land before pushing them.
		helper.runAfterDelay(5, () -> {
			push(pig);
			push(item);
		});
		helper.onEachTick(() -> {
			for (Entity entity : new Entity[] {pig, item}) {
				helper.assertTrue(entity.getDeltaMovement().horizontalDistance() <= PUSH + 1e-6, entity + " sped up by itself");
			}
		});
		helper.runAfterDelay(160, () -> {
			for (Entity entity : new Entity[] {pig, item}) {
				double distance = helper.relativeVec(entity.position()).x - 2.5;
				helper.assertValueInBetween(shortest, distance, longest, "distance " + entity + " slid");
			}

			finish(helper);
		});
	}

	private static Entity push(Entity entity) {
		entity.setDeltaMovement(PUSH, entity.getDeltaMovement().y, 0);
		return entity;
	}

	private static void machine(GameTestHelper helper, BlockPos pos, PhysicalLaw law) {
		helper.setBlock(pos, ModBlocks.LAW_ENGINE);
		FieldMachineBlockEntity machine = helper.getBlockEntity(pos, FieldMachineBlockEntity.class);
		machine.configure(law, 5, 100);
		TestMachines.start(machine);
	}

	/** Removes the machines, so their fields cannot reach a test that runs nearby. */
	private static void finish(GameTestHelper helper) {
		helper.setBlock(MACHINE, Blocks.AIR);
		helper.setBlock(SECOND_MACHINE, Blocks.AIR);
		helper.succeed();
	}
}
