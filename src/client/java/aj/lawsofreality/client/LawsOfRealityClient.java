package aj.lawsofreality.client;

import aj.lawsofreality.LawsOfReality;
import aj.lawsofreality.blackhole.BlackHoleEntity;
import aj.lawsofreality.blackhole.SwallowedBlocksPayload;
import aj.lawsofreality.block.entity.FieldMachineBlockEntity;
import aj.lawsofreality.client.blackhole.BlackHoleRenderer;
import aj.lawsofreality.client.screen.FieldMachineScreen;
import aj.lawsofreality.registry.ModEntities;
import aj.lawsofreality.registry.ModMenus;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientBlockEntityEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;

import net.minecraft.client.core.registries.BuiltInClientRegistries;
import net.minecraft.client.core.registries.ClientRegistries;
import net.minecraft.client.gui.screens.MenuScreens;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.core.Registry;
import net.minecraft.core.WritableRegistry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceKey;

/** Client entrypoint: screens, rendering and other code that must never load on a dedicated server. */
public class LawsOfRealityClient implements ClientModInitializer {
	@Override
	@SuppressWarnings("unchecked")
	public void onInitializeClient() {
		ClientBlockEntityEvents.BLOCK_ENTITY_LOAD.register((blockEntity, _) -> FieldMachineBlockEntity.onLoad(blockEntity));
		ClientBlockEntityEvents.BLOCK_ENTITY_UNLOAD.register(FieldMachineBlockEntity::onUnload);

		MenuScreens.register((WritableRegistry<MenuScreens.ScreenConstructor<?, ?>>) BuiltInClientRegistries.MENU_SCREEN,
				ModMenus.FIELD_MACHINE, FieldMachineScreen::new);

		ResourceKey<EntityRendererProvider<?>> blackHoleRenderer = ResourceKey.create(ClientRegistries.ENTITY_RENDERER,
				BuiltInRegistries.ENTITY_TYPE.getKey(ModEntities.BLACK_HOLE));
		EntityRendererProvider<BlackHoleEntity> blackHoleProvider = BlackHoleRenderer::new;
		Registry.register(BuiltInClientRegistries.ENTITY_RENDERER, blackHoleRenderer, blackHoleProvider);
		ClientPlayNetworking.registerGlobalReceiver(SwallowedBlocksPayload.TYPE, (payload, context) -> {
			if (context.client().level != null && context.client().level.getEntity(payload.entityId()) instanceof BlackHoleEntity blackHole) {
				blackHole.addDebris(payload.positions(), payload.states());
			}
		});

		LawsOfReality.LOGGER.info("Laws of Reality: client setup complete");
	}
}
