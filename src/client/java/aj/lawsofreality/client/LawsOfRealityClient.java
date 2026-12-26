package aj.lawsofreality.client;

import aj.lawsofreality.LawsOfReality;

import net.fabricmc.api.ClientModInitializer;

/** Client entrypoint: screens, rendering and other code that must never load on a dedicated server. */
public class LawsOfRealityClient implements ClientModInitializer {
	@Override
	public void onInitializeClient() {
		LawsOfReality.LOGGER.info("Laws of Reality: client setup complete");
	}
}
