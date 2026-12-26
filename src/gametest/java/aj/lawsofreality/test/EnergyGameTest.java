package aj.lawsofreality.test;

import java.util.List;

import aj.lawsofreality.block.entity.FieldMachineBlockEntity;
import aj.lawsofreality.field.FieldManager;
import aj.lawsofreality.field.PhysicalLaw;
import aj.lawsofreality.field.PhysicsField;
import aj.lawsofreality.menu.FieldMachineMenu;
import aj.lawsofreality.registry.ModBlocks;

import net.fabricmc.fabric.api.gametest.v1.GameTest;

import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.Container;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;

/** Runs on a real server: fuel, energy and the menu's server side. */
public class EnergyGameTest {
	private static final BlockPos MACHINE = new BlockPos(2, 2, 2);

	@GameTest(maxTicks = 40)
	public void withoutFuelNothingHappens(GameTestHelper helper) {
		FieldMachineBlockEntity machine = place(helper, ModBlocks.FRICTION_FIELD_GENERATOR);
		machine.setEnabled(true);
		helper.runAfterDelay(20, () -> {
			helper.assertTrue(machine.isEnabled(), "The machine should stay switched on");
			helper.assertFalse(isOperating(helper), "It should not run without fuel");
			machine.setItem(0, new ItemStack(Items.COAL));
		});
		helper.runAfterDelay(25, () -> {
			helper.assertTrue(isOperating(helper), "It should start by itself once it has fuel");
			finish(helper);
		});
	}

	@GameTest(maxTicks = 300)
	public void oneRedstoneLastsAsLongAsPromised(GameTestHelper helper) {
		FieldMachineBlockEntity machine = place(helper, ModBlocks.FRICTION_FIELD_GENERATOR);
		// Four times the reference cost, so 30 seconds become 7.5 seconds, or 150 ticks.
		machine.configure(PhysicalLaw.LOW_FRICTION, 32, 100);
		machine.setItem(0, new ItemStack(Items.REDSTONE));
		machine.setEnabled(true);
		helper.runAfterDelay(140, () -> helper.assertTrue(isOperating(helper), "One redstone should last 150 ticks"));
		helper.runAfterDelay(160, () -> {
			helper.assertFalse(isOperating(helper), "The energy should be used up");
			helper.assertTrue(machine.isEnabled(), "Running out should not switch the machine off");
			finish(helper);
		});
	}

	@GameTest(maxTicks = 40)
	public void machinesThatAreOffUseNothing(GameTestHelper helper) {
		FieldMachineBlockEntity machine = place(helper, ModBlocks.FRICTION_FIELD_GENERATOR);
		machine.setItem(0, new ItemStack(Items.COAL, 5));
		helper.runAfterDelay(20, () -> {
			helper.assertValueEqual(5, machine.getItem(0).getCount(), "coal left");
			finish(helper);
		});
	}

	@GameTest(maxTicks = 60)
	public void hoppersAddFuelButNothingElse(GameTestHelper helper) {
		FieldMachineBlockEntity machine = place(helper, ModBlocks.FRICTION_FIELD_GENERATOR);
		helper.setBlock(MACHINE.above(), Blocks.HOPPER);
		Container hopper = (Container) helper.getLevel().getBlockEntity(helper.absolutePos(MACHINE.above()));
		hopper.setItem(0, new ItemStack(Items.DIRT));
		hopper.setItem(1, new ItemStack(Items.COAL));
		helper.runAfterDelay(40, () -> {
			helper.assertTrue(machine.getItem(0).is(Items.COAL), "The hopper should insert coal but the slot has " + machine.getItem(0));
			helper.assertTrue(hopper.getItem(0).is(Items.DIRT), "The hopper should keep the dirt");
			helper.setBlock(MACHINE.above(), Blocks.AIR);
			finish(helper);
		});
	}

	@GameTest
	public void breakingAMachineDropsItsFuel(GameTestHelper helper) {
		FieldMachineBlockEntity machine = place(helper, ModBlocks.FRICTION_FIELD_GENERATOR);
		machine.setItem(0, new ItemStack(Items.COAL, 5));
		helper.destroyBlock(MACHINE);
		helper.assertItemEntityCountIs(Items.COAL, MACHINE, 2, 5);
		finish(helper);
	}

	@GameTest
	public void menuButtonsChangeSettings(GameTestHelper helper) {
		for (Block block : List.of(ModBlocks.LAW_ENGINE, ModBlocks.GRAVITY_FIELD_GENERATOR, ModBlocks.FRICTION_FIELD_GENERATOR)) {
			FieldMachineBlockEntity machine = place(helper, block);
			Player player = helper.makeMockPlayer(GameType.SURVIVAL);
			FieldMachineMenu menu = (FieldMachineMenu) machine.createMenu(1, player.getInventory(), player);

			for (PhysicalLaw law : PhysicalLaw.ALL) {
				boolean allowed = machine.availableLaws().contains(law);
				helper.assertValueEqual(allowed, menu.clickMenuButton(player, FieldMachineMenu.lawButton(law)), block + " accepting " + law);
				helper.assertValueEqual(allowed, machine.law() == law, block + " using " + law);
			}

			menu.clickMenuButton(player, FieldMachineMenu.radiusButton(7));
			menu.clickMenuButton(player, FieldMachineMenu.intensityButton(33));
			menu.clickMenuButton(player, FieldMachineMenu.toggleButton());
			helper.assertValueEqual(7, machine.radius(), "radius");
			helper.assertValueEqual(33, machine.intensity(), "intensity");
			helper.assertTrue(machine.isEnabled(), "The menu should switch the machine on");

			// Numbers a normal client would never send.
			for (int button : new int[] {-1, 1, 99, 100 + PhysicalLaw.ALL.size(), 200, 233, 300, 401, Integer.MAX_VALUE, Integer.MIN_VALUE}) {
				helper.assertFalse(menu.clickMenuButton(player, button), "Button " + button + " should be rejected");
			}

			helper.assertValueEqual(7, machine.radius(), "radius after invalid buttons");
			helper.assertValueEqual(33, machine.intensity(), "intensity after invalid buttons");
			helper.setBlock(MACHINE, Blocks.AIR);
		}

		helper.succeed();
	}

	@GameTest
	public void shiftClickingMovesOnlyFuel(GameTestHelper helper) {
		FieldMachineBlockEntity machine = place(helper, ModBlocks.LAW_ENGINE);
		Player player = helper.makeMockPlayer(GameType.SURVIVAL);
		player.getInventory().setItem(0, new ItemStack(Items.COAL, 10));
		player.getInventory().setItem(1, new ItemStack(Items.DIRT, 10));
		FieldMachineMenu menu = (FieldMachineMenu) machine.createMenu(1, player.getInventory(), player);
		// Menu slots: the fuel slot, 27 inventory slots, then the hotbar.
		menu.quickMoveStack(player, 28);
		menu.quickMoveStack(player, 29);
		helper.assertTrue(machine.getItem(0).is(Items.COAL) && machine.getItem(0).getCount() == 10, "The coal should move into the machine");
		helper.assertTrue(player.getInventory().getItem(1).is(Items.DIRT), "The dirt should stay");
		menu.quickMoveStack(player, 0);
		helper.assertTrue(machine.isEmpty(), "The coal should move back out");
		helper.assertValueEqual(10, player.getInventory().countItem(Items.COAL), "coal in the inventory");
		finish(helper);
	}

	private static FieldMachineBlockEntity place(GameTestHelper helper, Block block) {
		helper.setBlock(MACHINE, block);
		return helper.getBlockEntity(MACHINE, FieldMachineBlockEntity.class);
	}

	private static boolean isOperating(GameTestHelper helper) {
		BlockPos pos = helper.absolutePos(MACHINE);
		return FieldManager.get(helper.getLevel()).fieldsAt(Vec3.atCenterOf(pos)).stream().map(PhysicsField::source).anyMatch(pos::equals);
	}

	private static void finish(GameTestHelper helper) {
		helper.setBlock(MACHINE, Blocks.AIR);
		helper.succeed();
	}
}
