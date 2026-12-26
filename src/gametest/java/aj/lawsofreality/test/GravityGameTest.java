package aj.lawsofreality.test;

import java.util.List;

import aj.lawsofreality.block.entity.FieldMachineBlockEntity;
import aj.lawsofreality.field.PhysicalLaw;
import aj.lawsofreality.physics.EntityPhysics;
import aj.lawsofreality.physics.GravityPhysics;
import aj.lawsofreality.registry.ModBlocks;

import net.fabricmc.fabric.api.gametest.v1.GameTest;

import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.animal.pig.Pig;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;

/** Runs on a real server with real mobs and items. The floor is at y = 1, so entities stand at y = 2. */
public class GravityGameTest {
	private static final BlockPos MACHINE = new BlockPos(4, 1, 4);
	private static final Vec3 ON_FLOOR = new Vec3(3.5, 2, 4.5);
	private static final double PIG_GRAVITY = 0.08;

	@GameTest(maxTicks = 300, skyAccess = true)
	public void invertedGravityLiftsAndThenHolds(GameTestHelper helper) {
		buildPlatform(helper, 1);
		machine(helper, MACHINE, PhysicalLaw.GRAVITY_INVERSION, 5, 100);
		Pig pig = helper.spawnWithNoFreeWill(EntityTypes.PIG, ON_FLOOR);
		ItemEntity item = helper.spawnItem(Items.DIAMOND, new Vec3(5.5, 2, 4.5));

		helper.onEachTick(() -> {
			for (Entity entity : List.of(pig, item)) {
				helper.assertTrue(Math.abs(entity.getDeltaMovement().y) <= GravityPhysics.MAX_RISE_SPEED, entity + " moves too fast");
				helper.assertTrue(height(helper, entity) < 9, entity + " was launched out of the field");
			}
		});
		helper.runAfterDelay(250, () -> {
			for (Entity entity : List.of(pig, item)) {
				helper.assertValueInBetween(4.5, height(helper, entity), 6.5, "resting height of " + entity);
				// They sway around the balance point for a while. After 12 seconds, only about 0.2 blocks of that is left.
				helper.assertTrue(Math.abs(entity.getDeltaMovement().y) < 0.06, entity + " should have almost stopped");
			}

			finish(helper);
		});
	}

	@GameTest(maxTicks = 200)
	public void ceilingsStopRisingEntitiesAndSwitchingOffDropsThem(GameTestHelper helper) {
		buildPlatform(helper, 1);
		buildPlatform(helper, 5);
		FieldMachineBlockEntity machine = machine(helper, MACHINE, PhysicalLaw.GRAVITY_INVERSION, 5, 100);
		Pig pig = helper.spawnWithNoFreeWill(EntityTypes.PIG, ON_FLOOR);
		ItemEntity item = helper.spawnItem(Items.DIAMOND, new Vec3(5.5, 2, 4.5));

		helper.runAfterDelay(60, () -> {
			for (Entity entity : List.of(pig, item)) {
				double top = height(helper, entity) + entity.getBbHeight();
				helper.assertValueInBetween(4.9, top, 5.001, "top of " + entity + " against the ceiling at 5");
				helper.assertTrue(Math.abs(entity.getDeltaMovement().y) < 0.2, entity + " should not build up speed against the ceiling");
			}

			machine.setEnabled(false);
		});
		helper.runAfterDelay(120, () -> {
			helper.assertValueInBetween(1.99, height(helper, pig), 2.01, "height of the pig after switching off");
			helper.assertValueInBetween(1.99, height(helper, item), 2.01, "height of the item after switching off");
			helper.assertValueEqual(pig.getMaxHealth(), pig.getHealth(), "health of the pig after a short fall");
			finish(helper);
		});
	}

	@GameTest(maxTicks = 100)
	public void weightlessEntitiesStayInTheAir(GameTestHelper helper) {
		machine(helper, MACHINE, PhysicalLaw.GRAVITY_NULLIFICATION, 5, 100);
		Pig pig = helper.spawnWithNoFreeWill(EntityTypes.PIG, new Vec3(4.5, 4, 4.5));
		ItemEntity item = helper.spawnItem(Items.DIAMOND, new Vec3(2.5, 3, 4.5));
		helper.runAfterDelay(60, () -> {
			helper.assertValueInBetween(3.99, height(helper, pig), 4.01, "height of the pig");
			helper.assertValueInBetween(2.99, height(helper, item), 3.01, "height of the item");
			finish(helper);
		});
	}

	@GameTest(maxTicks = 100)
	public void aFallWithoutAFieldHurts(GameTestHelper helper) {
		buildPlatform(helper, 1);
		Pig pig = helper.spawnWithNoFreeWill(EntityTypes.PIG, new Vec3(4.5, 7, 4.5));
		helper.runAfterDelay(60, () -> {
			helper.assertTrue(pig.onGround(), "The pig should have landed");
			helper.assertTrue(pig.getHealth() < pig.getMaxHealth(), "Falling 5 blocks should hurt");
			finish(helper);
		});
	}

	@GameTest(maxTicks = 100)
	public void theSameFallInWeakGravityDoesNotHurt(GameTestHelper helper) {
		buildPlatform(helper, 1);
		machine(helper, new BlockPos(2, 3, 4), PhysicalLaw.GRAVITY_NULLIFICATION, 5, 60);
		Pig pig = helper.spawnWithNoFreeWill(EntityTypes.PIG, new Vec3(4.5, 7, 4.5));
		helper.runAfterDelay(80, () -> {
			helper.assertTrue(pig.onGround(), "The pig should have landed");
			helper.assertValueEqual(pig.getMaxHealth(), pig.getHealth(), "health of the pig");
			finish(helper);
		});
	}

	@GameTest
	public void gravityOutsideAFieldIsUntouched(GameTestHelper helper) {
		machine(helper, MACHINE, PhysicalLaw.GRAVITY_INVERSION, 2, 100);
		Pig outside = helper.spawnWithNoFreeWill(EntityTypes.PIG, new Vec3(4.5, 5, 4.5));
		Pig inside = helper.spawnWithNoFreeWill(EntityTypes.PIG, new Vec3(4.5, 2, 4.5));
		Entity arrow = helper.spawn(EntityTypes.ARROW, new Vec3(4.5, 2, 4.5));
		helper.assertValueInBetween(PIG_GRAVITY - 1e-6, outside.getGravity(), PIG_GRAVITY + 1e-6, "gravity outside");
		helper.assertTrue(inside.getGravity() < 0, "Gravity should be inverted inside but was " + inside.getGravity());
		helper.assertTrue(arrow.getGravity() > 0, "Arrows are not supported and should keep their gravity");
		finish(helper);
	}

	@GameTest
	public void overlappingFieldsCombineTheSameWayInAnyOrder(GameTestHelper helper) {
		BlockPos other = MACHINE.north();
		Pig pig = helper.spawnWithNoFreeWill(EntityTypes.PIG, new Vec3(4.5, 2, 4));

		machine(helper, MACHINE, PhysicalLaw.GRAVITY_INVERSION, 5, 100);
		machine(helper, other, PhysicalLaw.NORMAL_GRAVITY, 5, 100);
		helper.assertValueInBetween(-1e-9, EntityPhysics.gravityMultiplier(pig), 1e-9, "inverted and normal gravity");
		helper.setBlock(MACHINE, Blocks.AIR);
		helper.setBlock(other, Blocks.AIR);

		machine(helper, other, PhysicalLaw.NORMAL_GRAVITY, 5, 100);
		machine(helper, MACHINE, PhysicalLaw.GRAVITY_NULLIFICATION, 5, 100);
		helper.assertValueInBetween(0.5 - 1e-9, EntityPhysics.gravityMultiplier(pig), 0.5 + 1e-9, "normal gravity and nullification");
		helper.setBlock(other, Blocks.AIR);
		finish(helper);
	}

	private static double height(GameTestHelper helper, Entity entity) {
		return helper.relativeVec(entity.position()).y;
	}

	private static void buildPlatform(GameTestHelper helper, int y) {
		for (int x = 1; x < 8; x++) {
			for (int z = 1; z < 8; z++) {
				helper.setBlock(new BlockPos(x, y, z), Blocks.STONE);
			}
		}
	}

	private static FieldMachineBlockEntity machine(GameTestHelper helper, BlockPos pos, PhysicalLaw law, int radius, int intensity) {
		helper.setBlock(pos, ModBlocks.LAW_ENGINE);
		FieldMachineBlockEntity machine = helper.getBlockEntity(pos, FieldMachineBlockEntity.class);
		machine.configure(law, radius, intensity);
		TestMachines.start(machine);
		return machine;
	}

	/** Removes the machines, so their fields cannot reach a test that runs nearby. */
	private static void finish(GameTestHelper helper) {
		helper.setBlock(MACHINE, Blocks.AIR);
		helper.setBlock(new BlockPos(2, 3, 4), Blocks.AIR);
		helper.succeed();
	}
}
