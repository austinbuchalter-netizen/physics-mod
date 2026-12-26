package aj.lawsofreality.test;

import java.util.List;

import aj.lawsofreality.field.FieldManager;
import aj.lawsofreality.field.PhysicalLaw;
import aj.lawsofreality.field.PhysicsField;

import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.fabricmc.fabric.api.client.gametest.v1.world.TestWorldSave;

import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;

/** Saves and reopens a real world, and walks away from a machine until its chunk unloads. */
public class FieldPersistenceClientGameTest implements FabricClientGameTest {
	private static final int CHUNK_TIMEOUT_TICKS = 60 * 20;

	@Override
	public void runTest(ClientGameTestContext context) {
		PhysicsField saved;
		TestWorldSave save;

		try (TestSingleplayerContext world = context.worldBuilder().create()) {
			save = world.getWorldSave();
			BlockPos pos = context.computeOnClient(client -> client.player.blockPosition()).south(3);
			String at = "%d %d %d".formatted(pos.getX(), pos.getY(), pos.getZ());
			world.getServer().runCommand("setblock " + at + " laws-of-reality:law_engine");
			world.getServer().runCommand("data merge block " + at + " {law:\"gravity_inversion\",radius:12,intensity:35,enabled:true,Items:[{Slot:0b,id:\"minecraft:redstone_block\",count:3}]}");
			world.getServer().runCommand("setblock %d %d %d laws-of-reality:friction_field_generator".formatted(pos.getX() + 2, pos.getY(), pos.getZ()));
			world.getServer().waitFor(server -> !operatingFields(server).isEmpty());
			saved = onlyOperatingField(world);

			if (saved.law() != PhysicalLaw.GRAVITY_INVERSION || saved.radius() != 12 || saved.intensity() != 35) {
				throw new AssertionError("The machine was not configured: " + saved);
			}
		}

		try (TestSingleplayerContext world = save.open()) {
			world.getServer().waitFor(server -> !operatingFields(server).isEmpty(), CHUNK_TIMEOUT_TICKS);
			assertSame(saved, onlyOperatingField(world), "reopening the world");

			// Stay at ground level: a player who dies from the fall would no longer load chunks.
			world.getServer().runCommand("tp @a 5000 %d 5000".formatted(saved.source().getY()));
			world.getServer().waitFor(server -> {
				finishUnloadingChunks(server);
				return FieldManager.get(server.overworld()).all().isEmpty();
			}, CHUNK_TIMEOUT_TICKS);

			BlockPos pos = saved.source();
			world.getServer().runCommand("tp @a %d %d %d".formatted(pos.getX(), pos.getY(), pos.getZ() - 3));
			world.getServer().waitFor(server -> !operatingFields(server).isEmpty(), CHUNK_TIMEOUT_TICKS);
			assertSame(saved, onlyOperatingField(world), "unloading and reloading the chunk");
		}
	}

	/**
	 * The game finishes unloading chunks only when a tick has time to spare. Client game tests run ticks back to back and
	 * never have any, so this gives the chunk system one update with spare time, as it gets on a normal server.
	 */
	private static void finishUnloadingChunks(MinecraftServer server) {
		server.overworld().getChunkSource().tick(() -> true, false);
	}

	private static List<PhysicsField> operatingFields(MinecraftServer server) {
		return FieldManager.get(server.overworld()).all().stream().filter(PhysicsField::isOperating).toList();
	}

	private static PhysicsField onlyOperatingField(TestSingleplayerContext world) {
		List<PhysicsField> fields = world.getServer().computeOnServer(FieldPersistenceClientGameTest::operatingFields);

		if (fields.size() != 1) {
			throw new AssertionError("Expected one operating field but found " + fields);
		}

		return fields.getFirst();
	}

	private static void assertSame(PhysicsField expected, PhysicsField actual, String action) {
		if (!expected.equals(actual)) {
			throw new AssertionError("After " + action + " expected " + expected + " but found " + actual);
		}
	}
}
