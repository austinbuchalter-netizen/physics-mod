package aj.lawsofreality.registry;

import java.util.function.Function;

import aj.lawsofreality.LawsOfReality;
import aj.lawsofreality.item.PhysicsAnalyzerItem;

import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.item.Item;

public final class ModItems {
	public static final Item PHYSICS_ANALYZER = register("physics_analyzer", PhysicsAnalyzerItem::new,
			new Item.Properties().stacksTo(1));

	private ModItems() {
	}

	/** Loads this class, which runs the static registrations above. */
	public static void initialize() {
	}

	private static Item register(String name, Function<Item.Properties, Item> factory, Item.Properties properties) {
		ResourceKey<Item> key = ResourceKey.create(Registries.ITEM, LawsOfReality.id(name));
		return Registry.register(BuiltInRegistries.ITEM, key, factory.apply(properties.setId(key)));
	}
}
