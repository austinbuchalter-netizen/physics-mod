package aj.lawsofreality;

import aj.lawsofreality.block.entity.FieldMachineBlockEntity;
import aj.lawsofreality.field.FieldManager;
import aj.lawsofreality.registry.ModBlockEntities;
import aj.lawsofreality.registry.ModBlocks;
import aj.lawsofreality.registry.ModCreativeTabs;
import aj.lawsofreality.registry.ModEntities;
import aj.lawsofreality.registry.ModItems;
import aj.lawsofreality.registry.ModMenus;

import net.fabricmc.api.ModInitializer;

import net.minecraft.resources.Identifier;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Common entrypoint for Laws of Reality. Runs on both the client and the dedicated server,
 * so nothing here may reference client-only classes.
 */
public class LawsOfReality implements ModInitializer {
	/** Namespace for every registered ID. It is written into saved worlds, so it must not change after release. */
	public static final String MOD_ID = "laws-of-reality";

	public static final Logger LOGGER = LoggerFactory.getLogger(MOD_ID);

	@Override
	public void onInitialize() {
		ModBlocks.initialize();
		ModItems.initialize();
		ModCreativeTabs.initialize();
		ModBlockEntities.initialize();
		ModMenus.initialize();
		ModEntities.initialize();
		FieldManager.initialize();
		FieldMachineBlockEntity.registerEvents();

		LOGGER.info("Laws of Reality: common setup complete");
	}

	public static Identifier id(String path) {
		return Identifier.fromNamespaceAndPath(MOD_ID, path);
	}
}
