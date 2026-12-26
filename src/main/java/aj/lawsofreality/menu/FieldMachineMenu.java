package aj.lawsofreality.menu;

import aj.lawsofreality.block.entity.FieldMachineBlockEntity;
import aj.lawsofreality.energy.MachineEnergy;
import aj.lawsofreality.field.PhysicalLaw;
import aj.lawsofreality.field.PhysicsField;
import aj.lawsofreality.registry.ModMenus;

import net.minecraft.world.Container;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.inventory.SimpleContainerData;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;

import org.jspecify.annotations.Nullable;

/**
 * The settings menu of a machine. The server owns every value. The client only displays the synchronized data and asks
 * for changes through vanilla's menu buttons, which the server accepts only from players who have this menu open and are
 * close enough to the machine.
 */
public class FieldMachineMenu extends AbstractContainerMenu {
	/** Indexes of the synchronized values. Vanilla sends them as 16-bit numbers. */
	public static final int DATA_LAW = 0;
	public static final int DATA_RADIUS = 1;
	public static final int DATA_INTENSITY = 2;
	public static final int DATA_ENABLED = 3;
	public static final int DATA_ACTIVE = 4;
	public static final int DATA_CHARGE = 5;
	public static final int DATA_SECONDS_LEFT = 6;
	public static final int DATA_AVAILABLE_LAWS = 7;
	public static final int DATA_COUNT = 8;
	/** Charge is sent in steps of 1/1000. */
	public static final int FULL_CHARGE = 1000;

	private static final int BUTTON_TOGGLE = 0;
	private static final int BUTTON_LAW = 100;
	private static final int BUTTON_RADIUS = 200;
	private static final int BUTTON_INTENSITY = 300;

	public static final int FUEL_X = 8;
	public static final int FUEL_Y = 84;
	public static final int INVENTORY_X = 8;
	public static final int INVENTORY_Y = 118;
	private static final int FUEL_SLOT = 0;
	private static final int INVENTORY_START = 1;
	private static final int INVENTORY_END = INVENTORY_START + 36;

	private final Container container;
	private final ContainerData data;
	private final @Nullable FieldMachineBlockEntity machine;

	/** Client side: the contents arrive from the server. */
	public FieldMachineMenu(int containerId, Inventory inventory) {
		this(containerId, inventory, new SimpleContainer(1), new SimpleContainerData(DATA_COUNT), null);
	}

	/** Server side. */
	public FieldMachineMenu(int containerId, Inventory inventory, FieldMachineBlockEntity machine) {
		this(containerId, inventory, machine, machine.menuData(), machine);
	}

	private FieldMachineMenu(int containerId, Inventory inventory, Container container, ContainerData data,
			@Nullable FieldMachineBlockEntity machine) {
		super(ModMenus.FIELD_MACHINE, containerId);
		checkContainerSize(container, 1);
		checkContainerDataCount(data, DATA_COUNT);
		this.container = container;
		this.data = data;
		this.machine = machine;
		addSlot(new Slot(container, FUEL_SLOT, FUEL_X, FUEL_Y, Slot.Section.CONTAINER) {
			@Override
			public boolean mayPlace(ItemStack stack) {
				return MachineEnergy.isFuel(stack);
			}
		});
		addStandardInventorySlots(inventory, INVENTORY_X, INVENTORY_Y);
		addDataSlots(data);
	}

	public int value(int index) {
		return data.get(index);
	}

	public PhysicalLaw law() {
		return PhysicalLaw.ALL.get(Math.floorMod(data.get(DATA_LAW), PhysicalLaw.ALL.size()));
	}

	/** The law after the current one among those this machine can impose. */
	public PhysicalLaw nextLaw() {
		int count = PhysicalLaw.ALL.size();

		for (int step = 1; step <= count; step++) {
			int ordinal = (law().ordinal() + step) % count;

			if ((data.get(DATA_AVAILABLE_LAWS) & 1 << ordinal) != 0) {
				return PhysicalLaw.ALL.get(ordinal);
			}
		}

		return law();
	}

	public static int toggleButton() {
		return BUTTON_TOGGLE;
	}

	public static int lawButton(PhysicalLaw law) {
		return BUTTON_LAW + law.ordinal();
	}

	public static int radiusButton(int radius) {
		return BUTTON_RADIUS + radius;
	}

	public static int intensityButton(int intensity) {
		return BUTTON_INTENSITY + intensity;
	}

	/** Runs on the server with a number chosen by the client, so everything is checked here. */
	@Override
	public boolean clickMenuButton(Player player, int button) {
		if (machine == null) {
			return false;
		}

		if (button == BUTTON_TOGGLE) {
			machine.setEnabled(!machine.isEnabled());
			return true;
		}

		if (button >= BUTTON_LAW && button < BUTTON_LAW + PhysicalLaw.ALL.size()) {
			PhysicalLaw law = PhysicalLaw.ALL.get(button - BUTTON_LAW);

			if (!machine.availableLaws().contains(law)) {
				return false;
			}

			machine.configure(law, machine.radius(), machine.intensity());
			return true;
		}

		if (button >= BUTTON_RADIUS + PhysicsField.MIN_RADIUS && button <= BUTTON_RADIUS + PhysicsField.MAX_RADIUS) {
			machine.configure(machine.law(), button - BUTTON_RADIUS, machine.intensity());
			return true;
		}

		if (button >= BUTTON_INTENSITY + PhysicsField.MIN_INTENSITY && button <= BUTTON_INTENSITY + PhysicsField.MAX_INTENSITY) {
			machine.configure(machine.law(), machine.radius(), button - BUTTON_INTENSITY);
			return true;
		}

		return false;
	}

	@Override
	public ItemStack quickMoveStack(Player player, int slotIndex) {
		Slot slot = slots.get(slotIndex);

		if (!slot.hasItem()) {
			return ItemStack.EMPTY;
		}

		ItemStack stack = slot.getItem();
		ItemStack before = stack.copy();
		boolean moved = slotIndex == FUEL_SLOT
				? moveItemStackTo(stack, INVENTORY_START, INVENTORY_END, true)
				: moveItemStackTo(stack, FUEL_SLOT, FUEL_SLOT + 1, false);

		if (!moved) {
			return ItemStack.EMPTY;
		}

		if (stack.isEmpty()) {
			slot.setByPlayer(ItemStack.EMPTY);
		} else {
			slot.setChanged();
		}

		return before;
	}

	@Override
	public boolean stillValid(Player player) {
		return container.stillValid(player);
	}
}
