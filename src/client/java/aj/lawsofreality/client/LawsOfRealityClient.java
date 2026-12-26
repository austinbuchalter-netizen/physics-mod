package aj.lawsofreality.client;

import aj.lawsofreality.LawsOfReality;
import aj.lawsofreality.block.entity.FieldMachineBlockEntity;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientBlockEntityEvents;

/** Client entrypoint: screens, rendering and other code that must never load on a dedicated server. */
public class LawsOfRealityClient implements ClientModInitializer {
	@Override
	public void onInitializeClient() {
		ClientBlockEntityEvents.BLOCK_ENTITY_LOAD.register((blockEntity, _) -> FieldMachineBlockEntity.onLoad(blockEntity));
		ClientBlockEntityEvents.BLOCK_ENTITY_UNLOAD.register(FieldMachineBlockEntity::onUnload);

		LawsOfReality.LOGGER.info("Laws of Reality: client setup complete");
	}
}
