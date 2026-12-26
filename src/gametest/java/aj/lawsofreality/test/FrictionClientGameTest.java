package aj.lawsofreality.test;

import aj.lawsofreality.block.entity.FieldMachineBlockEntity;
import aj.lawsofreality.field.FieldManager;
import aj.lawsofreality.field.PhysicalLaw;
import aj.lawsofreality.registry.ModBlocks;

import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;

import net.minecraft.core.BlockPos;
import net.minecraft.world.phys.Vec3;

/** Walks a real player with real key presses through friction fields. */
public class FrictionClientGameTest implements FabricClientGameTest {
	@Override
	public void runTest(ClientGameTestContext context) {
		try (TestSingleplayerContext world = context.worldBuilder().create()) {
			BlockPos start = context.computeOnClient(client -> client.player.blockPosition());
			// Beside the walking path, and far enough ahead that the whole walk stays in the field.
			BlockPos machine = start.offset(5, 0, 14);

			Walk normal = walk(context, world, start);
			System.out.println("Walk without a field: " + normal);

			setField(context, world, machine, PhysicalLaw.LOW_FRICTION);
			Walk low = walk(context, world, start);
			System.out.println("Walk in low friction: " + low);

			setField(context, world, machine, PhysicalLaw.HIGH_FRICTION);
			Walk high = walk(context, world, start);
			System.out.println("Walk in high friction: " + high);

			check(low.slide > 5 && low.slide > 10 * normal.slide, "Low friction should make the player slide far: " + low);
			check(low.topSpeed < 3 * normal.topSpeed, "Low friction should not make the player uncontrollably fast: " + low);
			check(high.topSpeed < 0.6 * normal.topSpeed, "High friction should slow the player down: " + high);
			check(high.slide < normal.slide, "High friction should stop the player sooner: " + high);

			// Sprint-jumping adds speed on every jump, which makes it the fastest way to move.
			setField(context, world, machine, PhysicalLaw.LOW_FRICTION);
			returnToStart(context, world, start);
			context.getInput().holdKey(options -> options.keyUp);
			context.getInput().holdKey(options -> options.keySprint);
			context.getInput().holdKey(options -> options.keyJump);
			double fastest = 0;

			for (int i = 0; i < 60; i++) {
				context.waitTick();
				fastest = Math.max(fastest, horizontalSpeed(context));
			}

			context.getInput().releaseKey(options -> options.keyUp);
			context.getInput().releaseKey(options -> options.keySprint);
			context.getInput().releaseKey(options -> options.keyJump);
			System.out.println("Sprint-jumping in low friction: " + fastest);
			check(fastest < 1.5, "Sprint-jumping should stay below 1.5 blocks per tick but reached " + fastest);
		}
	}

	private record Walk(double topSpeed, double slide) {
	}

	/** Walks for 3 seconds, lets go and waits until the player stands still. */
	private static Walk walk(ClientGameTestContext context, TestSingleplayerContext world, BlockPos start) {
		returnToStart(context, world, start);
		double topSpeed = 0;
		Vec3 before = position(context);
		context.getInput().holdKey(options -> options.keyUp);

		for (int i = 0; i < 60; i++) {
			context.waitTick();
			Vec3 now = position(context);
			topSpeed = Math.max(topSpeed, now.subtract(before).horizontalDistance());
			before = now;
		}

		context.getInput().releaseKey(options -> options.keyUp);
		Vec3 released = position(context);
		context.waitTicks(200);
		Vec3 stopped = position(context);
		check(horizontalSpeed(context) < 0.005, "The player should have stopped");

		world.getConnection().waitForServerboundPackets();
		Vec3 onServer = world.getServer().computeOnServer(_ -> world.getConnection().getServerPlayer().position());
		check(onServer.distanceTo(stopped) < 0.1, "The client has the player at " + stopped + " but the server at " + onServer);
		return new Walk(topSpeed, stopped.subtract(released).horizontalDistance());
	}

	private static void returnToStart(ClientGameTestContext context, TestSingleplayerContext world, BlockPos start) {
		world.getServer().runCommand("tp @a %d %d %d 0 0".formatted(start.getX(), start.getY(), start.getZ()));
		world.getConnection().waitForClientboundPackets();
		context.waitTicks(20);
	}

	private static void setField(ClientGameTestContext context, TestSingleplayerContext world, BlockPos pos, PhysicalLaw law) {
		world.getServer().runOnServer(server -> {
			server.overworld().setBlockAndUpdate(pos, ModBlocks.FRICTION_FIELD_GENERATOR.defaultBlockState());
			FieldMachineBlockEntity machine = (FieldMachineBlockEntity) server.overworld().getBlockEntity(pos);
			machine.configure(law, 32, 100);
			TestMachines.start(machine);
		});
		context.waitFor(client -> FieldManager.get(client.level).all().stream().anyMatch(field -> field.isOperating() && field.law() == law));
	}

	private static Vec3 position(ClientGameTestContext context) {
		return context.computeOnClient(client -> client.player.position());
	}

	private static double horizontalSpeed(ClientGameTestContext context) {
		return context.computeOnClient(client -> client.player.getDeltaMovement().horizontalDistance());
	}

	private static void check(boolean condition, String message) {
		if (!condition) {
			throw new AssertionError(message);
		}
	}
}
