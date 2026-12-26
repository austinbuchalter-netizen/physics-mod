package aj.lawsofreality.test;

import aj.lawsofreality.block.entity.FieldMachineBlockEntity;
import aj.lawsofreality.client.screen.FieldMachineScreen;
import aj.lawsofreality.field.PhysicalLaw;
import aj.lawsofreality.registry.ModBlocks;

import com.mojang.blaze3d.platform.InputConstants;

import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;

import net.minecraft.core.BlockPos;

/** Opens the real menu and uses it with the mouse, then checks what the server did. */
public class MenuClientGameTest implements FabricClientGameTest {
	private static final int LEFT_BUTTON = InputConstants.MOUSE_BUTTON_LEFT;

	@Override
	public void runTest(ClientGameTestContext context) {
		try (TestSingleplayerContext world = context.worldBuilder().create()) {
			BlockPos machine = context.computeOnClient(client -> client.player.blockPosition()).south(2);
			world.getServer().runCommand("setblock %d %d %d laws-of-reality:gravity_field_generator".formatted(machine.getX(), machine.getY(), machine.getZ()));
			world.getServer().runCommand("item replace entity @a hotbar.0 with minecraft:redstone 10");
			context.waitFor(client -> client.level.getBlockState(machine).is(ModBlocks.GRAVITY_FIELD_GENERATOR));
			context.getInput().lookAt(machine);
			context.waitTick();
			context.getInput().pressKey(options -> options.keyUse);
			context.waitForScreen(FieldMachineScreen.class);
			context.waitTicks(5);
			check(read(context, world, machine).equals("GRAVITY_NULLIFICATION 16 100 off 0"), "Opening the menu should change nothing");

			// Law button, then the middle of both sliders.
			click(context, 88, 27);
			click(context, 88, 48);
			click(context, 88, 69);
			// Shift-click the redstone in the first hotbar slot, then switch on.
			context.getInput().holdShift();
			click(context, 16, 184);
			context.getInput().releaseShift();
			click(context, 143, 92);
			context.waitTicks(10);
			context.getInput().setCursorPos(5, 5);
			context.waitTicks(5);
			context.takeScreenshot("machine_menu");

			String state = read(context, world, machine);
			String[] parts = state.split(" ");
			check(parts[0].equals(PhysicalLaw.GRAVITY_INVERSION.name()), "The law button should select inversion: " + state);
			check(Math.abs(Integer.parseInt(parts[1]) - 16) <= 1, "The radius should be near the middle: " + state);
			check(Math.abs(Integer.parseInt(parts[2]) - 50) <= 2, "The intensity should be near the middle: " + state);
			check(parts[3].equals("on") && parts[4].equals("9"), "The machine should run and have burned one redstone: " + state);

			// Drag the radius slider to its right end.
			moveTo(context, 88, 48);
			context.getInput().holdMouse(LEFT_BUTTON);
			context.waitTick();

			for (int x = 90; x <= 170; x += 10) {
				moveTo(context, x, 48);
				context.waitTick();
			}

			context.getInput().releaseMouse(LEFT_BUTTON);
			context.waitTicks(5);
			check(read(context, world, machine).startsWith("GRAVITY_INVERSION 32 "), "Dragging should set the largest radius: " + read(context, world, machine));

			click(context, 143, 92);
			context.waitTicks(5);
			check(read(context, world, machine).contains(" off "), "The button should switch the machine off");
			context.setScreen(() -> null);
		}
	}

	/** Clicks at a position relative to the top left corner of the menu. */
	private static void click(ClientGameTestContext context, int x, int y) {
		moveTo(context, x, y);
		context.waitTick();
		context.getInput().pressMouse(LEFT_BUTTON);
		context.waitTicks(5);
	}

	private static void moveTo(ClientGameTestContext context, int x, int y) {
		double[] position = context.computeOnClient(client -> {
			double scale = (double) client.getWindow().getScreenWidth() / client.getWindow().getGuiScaledWidth();
			int left = (client.getWindow().getGuiScaledWidth() - 176) / 2;
			int top = (client.getWindow().getGuiScaledHeight() - 200) / 2;
			return new double[] {(left + x) * scale, (top + y) * scale};
		});
		context.getInput().setCursorPos(position[0], position[1]);
	}

	/** Law, radius, intensity, on or off, and items in the fuel slot, as the server has them. */
	private static String read(ClientGameTestContext context, TestSingleplayerContext world, BlockPos pos) {
		world.getConnection().waitForServerboundPackets();
		return world.getServer().computeOnServer(server -> {
			FieldMachineBlockEntity machine = (FieldMachineBlockEntity) server.overworld().getBlockEntity(pos);
			return machine.law().name() + " " + machine.radius() + " " + machine.intensity() + " " + (machine.isActive() ? "on" : "off")
					+ " " + machine.getItem(0).getCount();
		});
	}

	private static void check(boolean condition, String message) {
		if (!condition) {
			throw new AssertionError(message);
		}
	}
}
