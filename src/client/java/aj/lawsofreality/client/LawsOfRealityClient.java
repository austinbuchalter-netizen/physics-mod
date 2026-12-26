package aj.lawsofreality.client;

import aj.lawsofreality.LawsOfReality;
import aj.lawsofreality.block.entity.FieldMachineBlockEntity;
import aj.lawsofreality.client.screen.FieldMachineScreen;
import aj.lawsofreality.registry.ModMenus;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientBlockEntityEvents;

import net.minecraft.client.core.registries.BuiltInClientRegistries;
import net.minecraft.client.gui.screens.MenuScreens;
import net.minecraft.core.WritableRegistry;

/** Client entrypoint: screens, rendering and other code that must never load on a dedicated server. */
public class LawsOfRealityClient implements ClientModInitializer {
	@Override
	@SuppressWarnings("unchecked")
	public void onInitializeClient() {
		ClientBlockEntityEvents.BLOCK_ENTITY_LOAD.register((blockEntity, _) -> FieldMachineBlockEntity.onLoad(blockEntity));
		ClientBlockEntityEvents.BLOCK_ENTITY_UNLOAD.register(FieldMachineBlockEntity::onUnload);

		MenuScreens.register((WritableRegistry<MenuScreens.ScreenConstructor<?, ?>>) BuiltInClientRegistries.MENU_SCREEN,
				ModMenus.FIELD_MACHINE, FieldMachineScreen::new);

		LawsOfReality.LOGGER.info("Laws of Reality: client setup complete");
	}
}
