package aj.lawsofreality.test;

import java.util.List;

import aj.lawsofreality.block.entity.FieldMachineBlockEntity;
import aj.lawsofreality.field.FieldManager;
import aj.lawsofreality.field.PhysicalLaw;
import aj.lawsofreality.field.PhysicsField;
import aj.lawsofreality.physics.GravityPhysics;
import aj.lawsofreality.registry.ModBlocks;

import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;

import net.minecraft.core.BlockPos;

/**
 * Moves a real player through fields. Player movement is calculated on the client and checked by the server, so this
 * also proves that both know the same fields.
 */
public class GravityClientGameTest implements FabricClientGameTest {
	private static final int RADIUS = 10;

	@Override
	public void runTest(ClientGameTestContext context) {
		try (TestSingleplayerContext world = context.worldBuilder().create()) {
			BlockPos start = context.computeOnClient(client -> client.player.blockPosition());
			BlockPos machine = start.south(2);
			placeMachine(world, machine, PhysicalLaw.GRAVITY_INVERSION, RADIUS);
			waitForSync(context, world, 1);

			// Rise and settle.
			for (int i = 0; i < 300; i++) {
				context.waitTick();
				double speed = context.computeOnClient(client -> client.player.getDeltaMovement().y);
				double height = playerHeight(context, start);
				check(speed <= GravityPhysics.MAX_RISE_SPEED, "The player rises too fast: " + speed);
				check(height < RADIUS + 4, "The player was launched out of the field to " + height);
			}

			double resting = playerHeight(context, start);
			check(resting > RADIUS - 4 && resting < RADIUS, "The player should hover below the top of the field but is at " + resting);
			double serverHeight = world.getServer().computeOnServer(_ -> world.getConnection().getServerPlayer().getY()) - start.getY();
			check(Math.abs(resting - serverHeight) < 0.1, "The client has the player at " + resting + " but the server at " + serverHeight);
			context.takeScreenshot("player_hovering");

			// Switch off: ordinary gravity and ordinary fall damage return.
			world.getServer().runOnServer(server -> machine(server.overworld().getBlockEntity(machine)).setEnabled(false));
			waitForSync(context, world, 0);
			float lowestHealth = 20;

			for (int i = 0; i < 60; i++) {
				context.waitTick();
				lowestHealth = Math.min(lowestHealth, context.computeOnClient(client -> client.player.getHealth()));
			}

			check(playerHeight(context, start) < 0.01, "The player should be back on the ground");
			check(lowestHealth < 20 && lowestHealth > 0, "Falling " + resting + " blocks should hurt but not kill; health was " + lowestHealth);

			// Weightless: a normal jump carries the player away from the ground, slowly and without speeding up.
			world.getServer().runOnServer(server -> {
				FieldMachineBlockEntity blockEntity = machine(server.overworld().getBlockEntity(machine));
				blockEntity.configure(PhysicalLaw.GRAVITY_NULLIFICATION, RADIUS, 100);
				TestMachines.start(blockEntity);
			});
			waitForSync(context, world, 1);
			context.getInput().holdKeyFor(options -> options.keyJump, 2);
			context.waitTicks(15);
			double jump = playerHeight(context, start);
			double speed = context.computeOnClient(client -> client.player.getDeltaMovement().y);
			check(jump > 3, "A weightless jump should go higher than 3 blocks but reached " + jump);
			check(speed > 0 && speed < 0.42, "A weightless jump should keep rising without speeding up; speed was " + speed);

			// A picture of mobs and items in an inverted field, seen from outside it.
			world.getServer().runCommand("setblock %d %d %d air".formatted(machine.getX(), machine.getY(), machine.getZ()));
			waitForSync(context, world, 0);
			context.waitTicks(60);
			BlockPos display = start.south(12);
			placeMachine(world, display, PhysicalLaw.GRAVITY_INVERSION, 6);
			String[] entities = {"pig ~-2 ~ ~", "sheep ~2 ~ ~1", "cow ~ ~ ~-2", "chicken ~1 ~ ~-3",
					"item ~-3 ~ ~-2 {Item:{id:\"minecraft:diamond_block\",count:1}}", "item ~3 ~ ~-2 {Item:{id:\"minecraft:gold_block\",count:1}}"};

			for (String entity : entities) {
				world.getServer().runCommand("execute positioned %d %d %d run summon %s".formatted(display.getX(), display.getY(), display.getZ(), entity));
			}

			context.waitTicks(260);
			context.getInput().lookAt(display.above(2));
			context.waitTicks(5);
			context.takeScreenshot("gravity_inversion");
		}
	}

	private static void placeMachine(TestSingleplayerContext world, BlockPos pos, PhysicalLaw law, int radius) {
		world.getServer().runOnServer(server -> {
			server.overworld().setBlockAndUpdate(pos, ModBlocks.LAW_ENGINE.defaultBlockState());
			FieldMachineBlockEntity machine = machine(server.overworld().getBlockEntity(pos));
			machine.configure(law, radius, 100);
			TestMachines.start(machine);
		});
	}

	private static FieldMachineBlockEntity machine(Object blockEntity) {
		return (FieldMachineBlockEntity) blockEntity;
	}

	/** Waits until the client has exactly the operating fields the server has. */
	private static void waitForSync(ClientGameTestContext context, TestSingleplayerContext world, int expected) {
		List<PhysicsField> onServer = world.getServer().computeOnServer(server -> operating(FieldManager.get(server.overworld())));
		check(onServer.size() == expected, "Expected " + expected + " operating fields but the server has " + onServer);
		context.waitFor(client -> operating(FieldManager.get(client.level)).equals(onServer));
	}

	private static List<PhysicsField> operating(FieldManager manager) {
		return manager.all().stream().filter(PhysicsField::isOperating).toList();
	}

	private static double playerHeight(ClientGameTestContext context, BlockPos start) {
		return context.computeOnClient(client -> client.player.getY()) - start.getY();
	}

	private static void check(boolean condition, String message) {
		if (!condition) {
			throw new AssertionError(message);
		}
	}
}
