package aj.lawsofreality.test;

import java.util.List;

import aj.lawsofreality.block.entity.FieldMachineBlockEntity;
import aj.lawsofreality.field.FieldManager;
import aj.lawsofreality.field.PhysicalLaw;
import aj.lawsofreality.field.PhysicsField;
import aj.lawsofreality.registry.ModBlocks;
import aj.lawsofreality.registry.ModItems;

import net.fabricmc.fabric.api.gametest.v1.GameTest;

import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;

/** Runs on a real server: creating, configuring, finding and removing fields. */
public class FieldGameTest {
	private static final BlockPos MACHINE = new BlockPos(2, 2, 2);

	@GameTest
	public void usingAMachineSwitchesItsField(GameTestHelper helper) {
		Player player = helper.makeMockPlayer(GameType.SURVIVAL);

		for (Block block : List.of(ModBlocks.LAW_ENGINE, ModBlocks.GRAVITY_FIELD_GENERATOR, ModBlocks.FRICTION_FIELD_GENERATOR)) {
			helper.setBlock(MACHINE, block);
			helper.assertFalse(isFieldHere(helper), "A new machine should be off");
			helper.useBlock(MACHINE, player);
			helper.assertTrue(isFieldHere(helper), "Using a machine should turn it on");
			helper.useBlock(MACHINE, player);
			helper.assertFalse(isFieldHere(helper), "Using it again should turn it off");
			helper.setBlock(MACHINE, Blocks.AIR);
		}

		helper.succeed();
	}

	@GameTest
	public void sneakingSelectsTheNextLaw(GameTestHelper helper) {
		Player player = helper.makeMockPlayer(GameType.SURVIVAL);
		player.setShiftKeyDown(true);
		assertLawCycle(helper, player, ModBlocks.LAW_ENGINE, PhysicalLaw.ALL);
		assertLawCycle(helper, player, ModBlocks.GRAVITY_FIELD_GENERATOR,
				List.of(PhysicalLaw.GRAVITY_NULLIFICATION, PhysicalLaw.GRAVITY_INVERSION, PhysicalLaw.NORMAL_GRAVITY));
		assertLawCycle(helper, player, ModBlocks.FRICTION_FIELD_GENERATOR, List.of(PhysicalLaw.LOW_FRICTION, PhysicalLaw.HIGH_FRICTION));
		helper.succeed();
	}

	@GameTest
	public void theAnalyzerDoesNotSwitchMachines(GameTestHelper helper) {
		Player player = helper.makeMockPlayer(GameType.SURVIVAL);
		player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(ModItems.PHYSICS_ANALYZER));
		helper.setBlock(MACHINE, ModBlocks.LAW_ENGINE);
		helper.useBlock(MACHINE, player);
		helper.assertFalse(isFieldHere(helper), "The analyzer should not turn the machine on");
		helper.succeed();
	}

	@GameTest
	public void removingAMachineRemovesItsField(GameTestHelper helper) {
		FieldMachineBlockEntity broken = activeMachine(helper, MACHINE, ModBlocks.LAW_ENGINE);
		helper.destroyBlock(MACHINE);
		assertGone(helper, broken, "Breaking a machine");

		FieldMachineBlockEntity replaced = activeMachine(helper, MACHINE, ModBlocks.LAW_ENGINE);
		helper.setBlock(MACHINE, ModBlocks.FRICTION_FIELD_GENERATOR);
		assertGone(helper, replaced, "Replacing a machine with another one");
		helper.setBlock(MACHINE, Blocks.AIR);
		helper.succeed();
	}

	@GameTest
	public void onlyEntitiesInsideAreFound(GameTestHelper helper) {
		FieldMachineBlockEntity machine = activeMachine(helper, MACHINE, ModBlocks.GRAVITY_FIELD_GENERATOR);
		machine.configure(PhysicalLaw.GRAVITY_INVERSION, 3, 100);
		Entity inside = helper.spawnWithNoFreeWill(EntityTypes.PIG, new Vec3(4.5, 2, 2.5));
		// In the corner of the field's bounding box, but outside its sphere.
		Entity corner = helper.spawnWithNoFreeWill(EntityTypes.PIG, new Vec3(5.2, 4.9, 5.2));

		List<Entity> found = FieldManager.entitiesIn(helper.getLevel(), machine.field());
		helper.assertTrue(found.contains(inside), "The pig inside the field should be found");
		helper.assertFalse(found.contains(corner), "The pig outside the sphere should not be found");

		FieldManager manager = FieldManager.get(helper.getLevel());
		helper.assertTrue(manager.fieldsAt(inside.position()).contains(machine.field()), "The field should be found from the pig inside");
		helper.assertFalse(manager.fieldsAt(corner.position()).contains(machine.field()), "The field should not reach the pig outside");
		helper.setBlock(MACHINE, Blocks.AIR);
		helper.succeed();
	}

	@GameTest
	public void editedDataTakesEffectAndIsLimited(GameTestHelper helper) {
		FieldMachineBlockEntity machine = activeMachine(helper, MACHINE, ModBlocks.FRICTION_FIELD_GENERATOR);
		BlockPos pos = helper.absolutePos(MACHINE);
		runCommand(helper, "data merge block %d %d %d {law:\"high_friction\",radius:5,intensity:40}".formatted(pos.getX(), pos.getY(), pos.getZ()));
		PhysicsField field = published(helper, machine);
		helper.assertValueEqual(PhysicalLaw.HIGH_FRICTION, field.law(), "law");
		helper.assertValueEqual(5, field.radius(), "radius");
		helper.assertValueEqual(40, field.intensity(), "intensity");

		// A friction machine cannot impose gravity, and the numbers are out of range.
		runCommand(helper, "data merge block %d %d %d {law:\"gravity_inversion\",radius:5000,intensity:-3}".formatted(pos.getX(), pos.getY(), pos.getZ()));
		field = published(helper, machine);
		helper.assertValueEqual(PhysicalLaw.LOW_FRICTION, field.law(), "law after an invalid edit");
		helper.assertValueEqual(PhysicsField.MAX_RADIUS, field.radius(), "radius after an invalid edit");
		helper.assertValueEqual(PhysicsField.MIN_INTENSITY, field.intensity(), "intensity after an invalid edit");
		helper.setBlock(MACHINE, Blocks.AIR);
		helper.succeed();
	}

	@GameTest
	public void copiedMachinesGetTheirOwnField(GameTestHelper helper) {
		FieldMachineBlockEntity original = activeMachine(helper, MACHINE, ModBlocks.LAW_ENGINE);
		original.configure(PhysicalLaw.LOW_FRICTION, 2, 70);
		BlockPos from = helper.absolutePos(MACHINE);
		BlockPos to = helper.absolutePos(MACHINE.east(3));
		runCommand(helper, "clone %1$d %2$d %3$d %1$d %2$d %3$d %4$d %5$d %6$d".formatted(
				from.getX(), from.getY(), from.getZ(), to.getX(), to.getY(), to.getZ()));

		FieldMachineBlockEntity copy = helper.getBlockEntity(MACHINE.east(3), FieldMachineBlockEntity.class);
		PhysicsField first = published(helper, original);
		PhysicsField second = published(helper, copy);
		helper.assertFalse(first.id().equals(second.id()), "A copied machine needs its own field ID");
		helper.assertValueEqual(70, second.intensity(), "copied intensity");
		helper.assertTrue(FieldManager.get(helper.getLevel()).overlapping(first).contains(second), "The two fields should overlap");
		helper.setBlock(MACHINE, Blocks.AIR);
		helper.setBlock(MACHINE.east(3), Blocks.AIR);
		helper.succeed();
	}

	private static void assertLawCycle(GameTestHelper helper, Player player, Block block, List<PhysicalLaw> laws) {
		helper.setBlock(MACHINE, block);
		FieldMachineBlockEntity machine = helper.getBlockEntity(MACHINE, FieldMachineBlockEntity.class);

		for (int i = 0; i <= laws.size(); i++) {
			helper.assertValueEqual(laws.get(i % laws.size()), published(helper, machine).law(), "law " + i + " of " + block);
			helper.useBlock(MACHINE, player);
		}

		helper.assertFalse(machine.isActive(), "Selecting laws should not turn the machine on");
		helper.setBlock(MACHINE, Blocks.AIR);
	}

	private static FieldMachineBlockEntity activeMachine(GameTestHelper helper, BlockPos pos, Block block) {
		helper.setBlock(pos, block);
		FieldMachineBlockEntity machine = helper.getBlockEntity(pos, FieldMachineBlockEntity.class);
		machine.setActive(true);
		return machine;
	}

	private static PhysicsField published(GameTestHelper helper, FieldMachineBlockEntity machine) {
		PhysicsField field = FieldManager.get(helper.getLevel()).get(machine.field().id());
		helper.assertTrue(machine.field().equals(field), "The published field should match the machine but was " + field);
		return field;
	}

	private static boolean isFieldHere(GameTestHelper helper) {
		BlockPos pos = helper.absolutePos(MACHINE);
		return FieldManager.get(helper.getLevel()).fieldsAt(Vec3.atCenterOf(pos)).stream().anyMatch(field -> field.source().equals(pos));
	}

	private static void assertGone(GameTestHelper helper, FieldMachineBlockEntity machine, String action) {
		helper.assertTrue(FieldManager.get(helper.getLevel()).get(machine.field().id()) == null, action + " should remove its field");
	}

	private static void runCommand(GameTestHelper helper, String command) {
		var server = helper.getLevel().getServer();
		server.getCommands().performPrefixedCommand(server.createCommandSourceStack(), command);
	}
}
