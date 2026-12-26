package aj.lawsofreality.registry;

import aj.lawsofreality.LawsOfReality;
import aj.lawsofreality.menu.FieldMachineMenu;

import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.flag.FeatureFlagSet;
import net.minecraft.world.inventory.MenuType;

public final class ModMenus {
	public static final MenuType<FieldMachineMenu> FIELD_MACHINE = Registry.register(BuiltInRegistries.MENU,
			LawsOfReality.id("field_machine"), new MenuType<>(FieldMachineMenu::new, FeatureFlagSet.of()));

	private ModMenus() {
	}

	/** Loads this class, which runs the static registration above. */
	public static void initialize() {
	}
}
