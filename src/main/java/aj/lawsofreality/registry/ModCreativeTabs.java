package aj.lawsofreality.registry;

import aj.lawsofreality.LawsOfReality;

import net.fabricmc.fabric.api.creativetab.v1.FabricCreativeModeTab;

import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.ItemStack;

public final class ModCreativeTabs {
	public static final ResourceKey<CreativeModeTab> MAIN = ResourceKey.create(Registries.CREATIVE_MODE_TAB, LawsOfReality.id("main"));

	private ModCreativeTabs() {
	}

	public static void initialize() {
		Registry.register(BuiltInRegistries.CREATIVE_MODE_TAB, MAIN, FabricCreativeModeTab.builder()
				.icon(() -> new ItemStack(ModBlocks.LAW_ENGINE))
				.title(Component.translatable("creativeTab.laws-of-reality"))
				.displayItems((parameters, output) -> {
					output.accept(ModBlocks.LAW_ENGINE);
					output.accept(ModBlocks.GRAVITY_FIELD_GENERATOR);
					output.accept(ModBlocks.FRICTION_FIELD_GENERATOR);
					output.accept(ModItems.PHYSICS_ANALYZER);
					output.accept(ModBlocks.BLACK_HOLE);
				})
				.build());
	}
}
