package aj.lawsofreality.test;

import aj.lawsofreality.registry.ModBlocks;
import aj.lawsofreality.registry.ModCreativeTabs;

import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;

import net.minecraft.client.gui.screens.inventory.CreativeModeInventoryScreen;
import net.minecraft.client.gui.screens.worldselection.WorldCreationUiState;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;

/** Opens the real client, places the machines in front of the player and takes screenshots for review. */
public class ContentClientGameTest implements FabricClientGameTest {
	@Override
	public void runTest(ClientGameTestContext context) {
		try (TestSingleplayerContext world = context.worldBuilder()
				.adjustSettings(settings -> settings.setGameMode(WorldCreationUiState.SelectedGameMode.CREATIVE))
				.create()) {
			BlockPos player = context.computeOnClient(client -> client.player.blockPosition());
			BlockPos middle = player.south(3);

			world.getServer().runCommand("time set noon");
			setBlock(world, middle.east(), "gravity_field_generator");
			setBlock(world, middle, "law_engine[facing=north]");
			setBlock(world, middle.west(), "friction_field_generator");

			for (String item : new String[] {"law_engine", "gravity_field_generator", "friction_field_generator", "physics_analyzer"}) {
				world.getServer().runCommand("give @a laws-of-reality:" + item);
			}

			context.waitFor(client -> client.level.getBlockState(middle).is(ModBlocks.LAW_ENGINE));
			context.getInput().lookAt(middle);
			world.getConnection().waitForChunksRender();
			context.waitTicks(220); // the command messages in chat take 10 seconds to fade
			context.takeScreenshot("machines");

			// Select the analyzer and use it on the switched-on Law Engine.
			setBlock(world, middle.east(), "gravity_field_generator[active=true]{enabled:true,energy:100000}");
			setBlock(world, middle, "law_engine[facing=north,active=true]{enabled:true,energy:100000}");
			context.waitTicks(220);
			context.getInput().pressKey(options -> options.keyHotbarSlots[3]);
			context.waitTick();
			context.getInput().pressKey(options -> options.keyUse);
			context.waitTicks(10);
			context.takeScreenshot("machines_active");

			// Opening the creative inventory makes the game fill in every creative tab.
			context.getInput().pressKey(options -> options.keyInventory);
			context.waitForScreen(CreativeModeInventoryScreen.class);
			int entries = context.computeOnClient(client ->
					BuiltInRegistries.CREATIVE_MODE_TAB.getValue(ModCreativeTabs.MAIN).getDisplayItems().size());

			if (entries != 5) {
				throw new AssertionError("Expected 5 items in the Laws of Reality creative tab but found " + entries);
			}

			context.setScreen(() -> null);
		}
	}

	private static void setBlock(TestSingleplayerContext world, BlockPos pos, String block) {
		world.getServer().runCommand("setblock %d %d %d laws-of-reality:%s".formatted(pos.getX(), pos.getY(), pos.getZ(), block));
	}
}
