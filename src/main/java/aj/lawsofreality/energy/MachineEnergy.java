package aj.lawsofreality.energy;

import java.util.LinkedHashMap;
import java.util.Map;

import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/** The prototype energy system: what fuels are worth and what fields cost. */
public final class MachineEnergy {
	/** A field of this radius at full intensity costs this many units per tick. */
	private static final int REFERENCE_RADIUS = 16;
	private static final int REFERENCE_COST = 16;
	private static final int UNITS_PER_REFERENCE_SECOND = REFERENCE_COST * 20;

	private static final Map<Item, Integer> FUELS = new LinkedHashMap<>();

	static {
		// Seconds that one item powers a 16-block field at full intensity.
		addFuel(Items.REDSTONE, 30);
		addFuel(Items.REDSTONE_BLOCK, 270);
		addFuel(Items.COAL, 60);
		addFuel(Items.CHARCOAL, 60);
		addFuel(Items.COAL_BLOCK, 540);
		addFuel(Items.BLAZE_ROD, 90);
	}

	private MachineEnergy() {
	}

	private static void addFuel(Item item, int seconds) {
		FUELS.put(item, seconds * UNITS_PER_REFERENCE_SECOND);
	}

	/** Energy units in one item, or 0 if it is not a fuel. */
	public static int fuelValue(ItemStack stack) {
		return stack.isEmpty() ? 0 : FUELS.getOrDefault(stack.getItem(), 0);
	}

	public static boolean isFuel(ItemStack stack) {
		return fuelValue(stack) > 0;
	}

	/** Units per tick. Grows with the area a field covers, so doubling the radius costs four times as much. */
	public static int costPerTick(int radius, int intensity) {
		double area = (double) (radius * radius) / (REFERENCE_RADIUS * REFERENCE_RADIUS);
		return Math.max(1, (int) Math.round(REFERENCE_COST * area * intensity / 100.0));
	}
}
