package aj.lawsofreality.test;

import aj.lawsofreality.block.entity.FieldMachineBlockEntity;

import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

final class TestMachines {
	private TestMachines() {
	}

	/** Fuels a machine for longer than any test runs and switches it on. */
	static void start(FieldMachineBlockEntity machine) {
		if (machine.energy() == 0) {
			machine.setItem(0, new ItemStack(Items.REDSTONE_BLOCK));
		}

		machine.setEnabled(true);
	}
}
