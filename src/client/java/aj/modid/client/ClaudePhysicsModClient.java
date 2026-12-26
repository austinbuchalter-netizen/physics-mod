package aj.modid.client;

import aj.modid.ClaudePhysicsMod;

import net.fabricmc.api.ClientModInitializer;

/** Client entrypoint: screens, rendering and other code that must never load on a dedicated server. */
public class ClaudePhysicsModClient implements ClientModInitializer {
	@Override
	public void onInitializeClient() {
		ClaudePhysicsMod.LOGGER.info("Laws of Reality: client setup complete");
	}
}
