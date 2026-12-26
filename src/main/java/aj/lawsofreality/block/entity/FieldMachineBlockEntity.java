package aj.lawsofreality.block.entity;

import java.util.List;
import java.util.UUID;

import aj.lawsofreality.block.FieldMachineBlock;
import aj.lawsofreality.energy.MachineEnergy;
import aj.lawsofreality.field.FieldManager;
import aj.lawsofreality.field.PhysicalLaw;
import aj.lawsofreality.field.PhysicsField;
import aj.lawsofreality.menu.FieldMachineMenu;
import aj.lawsofreality.registry.ModBlockEntities;

import net.fabricmc.fabric.api.event.lifecycle.v1.ServerBlockEntityEvents;

import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderGetter;
import net.minecraft.core.NonNullList;
import net.minecraft.core.UUIDUtil;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.world.Container;
import net.minecraft.world.ContainerHelper;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;

/**
 * Stores a machine's settings, fuel and energy, and publishes its field. This is the only saved copy of a field.
 *
 * <p>The server ticks machines to use energy. The field itself is only published when the machine loads, starts, stops
 * or is changed, and withdrawn when the machine is removed or its chunk or world unloads.
 */
public class FieldMachineBlockEntity extends BlockEntity implements Container, MenuProvider {
	private UUID fieldId = UUID.randomUUID();
	private PhysicalLaw law;
	private int radius = PhysicsField.DEFAULT_RADIUS;
	private int intensity = PhysicsField.DEFAULT_INTENSITY;
	/** Whether a player switched the machine on. It only runs while it also has energy. */
	private boolean enabled;
	private int energy;
	/** Energy of the last item burned, so the menu can show how much of it is left. */
	private int lastFuelValue;
	private final NonNullList<ItemStack> fuel = NonNullList.withSize(1, ItemStack.EMPTY);

	public FieldMachineBlockEntity(BlockPos pos, BlockState state) {
		super(ModBlockEntities.FIELD_MACHINE, pos, state);
		law = availableLaws().getFirst();
	}

	/** Fabric fires these events for placing and breaking as well as for chunks and worlds loading and unloading. */
	public static void registerEvents() {
		ServerBlockEntityEvents.BLOCK_ENTITY_LOAD.register((blockEntity, _) -> onLoad(blockEntity));
		ServerBlockEntityEvents.BLOCK_ENTITY_UNLOAD.register(FieldMachineBlockEntity::onUnload);
	}

	/** Also registered for the matching client events. */
	public static void onLoad(BlockEntity blockEntity) {
		if (blockEntity instanceof FieldMachineBlockEntity machine) {
			machine.publishField();
		}
	}

	/** Also registered for the matching client events. */
	public static void onUnload(BlockEntity blockEntity, Level level) {
		if (blockEntity instanceof FieldMachineBlockEntity machine) {
			FieldManager.get(level).remove(machine.fieldId, machine.worldPosition);
		}
	}

	public PhysicsField field() {
		if (level != null && level.isClientSide()) {
			// Clients only need to know whether the field operates, which the block state tells them.
			return new PhysicsField(fieldId, worldPosition, law, radius, intensity, isActive(), isActive());
		}

		return new PhysicsField(fieldId, worldPosition, law, radius, intensity, enabled ? isActive() : canRun(), enabled);
	}

	public int radius() {
		return radius;
	}

	public int intensity() {
		return intensity;
	}

	public PhysicalLaw law() {
		return law;
	}

	public List<PhysicalLaw> availableLaws() {
		return ((FieldMachineBlock) getBlockState().getBlock()).laws();
	}

	/** Changes the settings. Radius and intensity are limited to their allowed ranges. */
	public void configure(PhysicalLaw newLaw, int newRadius, int newIntensity) {
		if (!availableLaws().contains(newLaw)) {
			throw new IllegalArgumentException(getBlockState().getBlock() + " cannot impose " + newLaw.getSerializedName());
		}

		law = newLaw;
		radius = Math.clamp(newRadius, PhysicsField.MIN_RADIUS, PhysicsField.MAX_RADIUS);
		intensity = Math.clamp(newIntensity, PhysicsField.MIN_INTENSITY, PhysicsField.MAX_INTENSITY);
		setChanged();
		publishField();
		sendToClients();
		updateActive();
	}

	/** Whether the machine is switched on, even if it has no energy. */
	public boolean isEnabled() {
		return enabled;
	}

	public void setEnabled(boolean enabled) {
		this.enabled = enabled;
		setChanged();
		publishField();
		updateActive();
	}

	/**
	 * Whether the field is operating: switched on and powered. The block state is the only record of this, so the look
	 * of a machine can never disagree with its field, and clients learn about it without extra messages.
	 */
	public boolean isActive() {
		return getBlockState().getValue(FieldMachineBlock.ACTIVE);
	}

	public int energy() {
		return energy;
	}

	private int costPerTick() {
		return MachineEnergy.costPerTick(radius, intensity);
	}

	private boolean canRun() {
		return energy >= costPerTick() || MachineEnergy.isFuel(fuel.getFirst());
	}

	/** Server only, once per tick. */
	public void tick() {
		if (enabled) {
			int cost = costPerTick();

			while (energy < cost && MachineEnergy.isFuel(fuel.getFirst())) {
				lastFuelValue = MachineEnergy.fuelValue(fuel.getFirst());
				energy += lastFuelValue;
				fuel.getFirst().shrink(1);
			}

			if (energy >= cost) {
				energy -= cost;
				setChanged();
			}
			// Otherwise the rest stays, because a smaller field could still use it.
		}

		updateActive();
	}

	private void updateActive() {
		setActive(enabled && canRun());
	}

	private void setActive(boolean active) {
		if (level != null && !level.isClientSide() && active != isActive()) {
			// This also calls setBlockState below, which publishes the change.
			level.setBlockAndUpdate(worldPosition, getBlockState().setValue(FieldMachineBlock.ACTIVE, active));
		}
	}

	/** Values for an open menu. Read-only: changes go through the menu's buttons. */
	public ContainerData menuData() {
		return new ContainerData() {
			@Override
			public int get(int index) {
				return switch (index) {
					case FieldMachineMenu.DATA_LAW -> law.ordinal();
					case FieldMachineMenu.DATA_RADIUS -> radius;
					case FieldMachineMenu.DATA_INTENSITY -> intensity;
					case FieldMachineMenu.DATA_ENABLED -> enabled ? 1 : 0;
					case FieldMachineMenu.DATA_ACTIVE -> isActive() ? 1 : 0;
					case FieldMachineMenu.DATA_CHARGE -> lastFuelValue == 0 ? 0
							: (int) Math.min(FieldMachineMenu.FULL_CHARGE, (long) energy * FieldMachineMenu.FULL_CHARGE / lastFuelValue);
					case FieldMachineMenu.DATA_SECONDS_LEFT -> secondsLeft();
					case FieldMachineMenu.DATA_AVAILABLE_LAWS -> availableLaws().stream().mapToInt(available -> 1 << available.ordinal()).sum();
					default -> 0;
				};
			}

			@Override
			public void set(int index, int value) {
			}

			@Override
			public int getCount() {
				return FieldMachineMenu.DATA_COUNT;
			}
		};
	}

	/** How long the energy and the fuel in the slot last with the current settings, limited to what a menu can send. */
	private int secondsLeft() {
		ItemStack stack = fuel.getFirst();
		long total = energy + (long) MachineEnergy.fuelValue(stack) * stack.getCount();
		// Round up, so the display only reaches zero when the machine stops.
		return (int) Math.min(Short.MAX_VALUE, (total / costPerTick() + 19) / 20);
	}

	@Override
	public Component getDisplayName() {
		return getBlockState().getBlock().getName();
	}

	@Override
	public AbstractContainerMenu createMenu(int containerId, Inventory inventory, Player player) {
		return new FieldMachineMenu(containerId, inventory, this);
	}

	@Override
	public int getContainerSize() {
		return fuel.size();
	}

	@Override
	public boolean isEmpty() {
		return fuel.getFirst().isEmpty();
	}

	@Override
	public ItemStack getItem(int slot) {
		return fuel.get(slot);
	}

	@Override
	public ItemStack removeItem(int slot, int count) {
		ItemStack removed = ContainerHelper.removeItem(fuel, slot, count);
		setChanged();
		return removed;
	}

	@Override
	public ItemStack removeItemNoUpdate(int slot) {
		return ContainerHelper.takeItem(fuel, slot);
	}

	@Override
	public void setItem(int slot, ItemStack stack) {
		fuel.set(slot, stack);
		stack.limitSize(getMaxStackSize(stack));
		setChanged();
	}

	@Override
	public void clearContent() {
		fuel.clear();
	}

	@Override
	public boolean stillValid(Player player) {
		return Container.stillValidBlockEntity(this, player);
	}

	/** Hoppers may add fuel but not take it out again. */
	@Override
	public boolean canPlaceItem(int slot, ItemStack stack) {
		return MachineEnergy.isFuel(stack);
	}

	@Override
	public boolean canTakeItem(Container target, int slot, ItemStack stack) {
		return false;
	}

	@Override
	public void setBlockState(BlockState state) {
		super.setBlockState(state);
		publishField();
	}

	private void publishField() {
		if (level == null || isRemoved()) {
			return;
		}

		FieldManager manager = FieldManager.get(level);

		if (!level.isClientSide() && manager.isUsedElsewhere(fieldId, worldPosition)) {
			// This machine was copied together with its data, for example by /clone or a structure block.
			fieldId = UUID.randomUUID();
			setChanged();
			sendToClients();
		}

		manager.update(field());
	}

	private void sendToClients() {
		if (level != null && !level.isClientSide()) {
			level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), Block.UPDATE_CLIENTS);
		}
	}

	/** Sent with the chunk, so clients know the fields around them as soon as they load the area. */
	@Override
	public CompoundTag getUpdateTag(HolderGetter.Provider registries) {
		CompoundTag tag = saveCustomOnly(registries);
		// Fuel and energy change all the time and are only shown in the menu, which has its own synchronization.
		tag.remove("Items");
		tag.remove("energy");
		tag.remove("last_fuel_value");
		tag.remove("enabled");
		return tag;
	}

	@Override
	public Packet<ClientGamePacketListener> getUpdatePacket() {
		return ClientboundBlockEntityDataPacket.create(this);
	}

	@Override
	protected void saveAdditional(ValueOutput output) {
		super.saveAdditional(output);
		output.store("field_id", UUIDUtil.CODEC, fieldId);
		output.store("law", PhysicalLaw.CODEC, law);
		output.putInt("radius", radius);
		output.putInt("intensity", intensity);
		output.putBoolean("enabled", enabled);
		output.putInt("energy", energy);
		output.putInt("last_fuel_value", lastFuelValue);
		ContainerHelper.saveAllItems(output, fuel);
	}

	@Override
	protected void loadAdditional(ValueInput input) {
		super.loadAdditional(input);

		// Data can change on a loaded machine (/data merge, or an update from the server), so withdraw the old field in
		// case its ID changes.
		if (level != null) {
			FieldManager.get(level).remove(fieldId, worldPosition);
		}

		fieldId = input.read("field_id", UUIDUtil.CODEC).orElse(fieldId);
		law = input.read("law", PhysicalLaw.CODEC).filter(availableLaws()::contains).orElse(availableLaws().getFirst());
		radius = Math.clamp(input.getIntOr("radius", PhysicsField.DEFAULT_RADIUS), PhysicsField.MIN_RADIUS, PhysicsField.MAX_RADIUS);
		intensity = Math.clamp(input.getIntOr("intensity", PhysicsField.DEFAULT_INTENSITY),
				PhysicsField.MIN_INTENSITY, PhysicsField.MAX_INTENSITY);
		// Worlds from before machines used energy only have the block state.
		enabled = input.getBooleanOr("enabled", isActive());
		energy = Math.max(0, input.getIntOr("energy", 0));
		lastFuelValue = Math.max(0, input.getIntOr("last_fuel_value", 0));
		fuel.clear();
		ContainerHelper.loadAllItems(input, fuel);
		publishField();
	}
}
