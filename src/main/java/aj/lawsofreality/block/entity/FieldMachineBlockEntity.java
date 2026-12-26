package aj.lawsofreality.block.entity;

import java.util.List;
import java.util.UUID;

import aj.lawsofreality.block.FieldMachineBlock;
import aj.lawsofreality.field.FieldManager;
import aj.lawsofreality.field.PhysicalLaw;
import aj.lawsofreality.field.PhysicsField;
import aj.lawsofreality.registry.ModBlockEntities;

import net.fabricmc.fabric.api.event.lifecycle.v1.ServerBlockEntityEvents;

import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderGetter;
import net.minecraft.core.UUIDUtil;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;

/**
 * Stores a machine's settings and publishes its field. This is the only saved copy of a field.
 *
 * <p>It does not tick. The field is published when the machine loads or a setting changes, and withdrawn when the
 * machine is removed or its chunk or world unloads.
 */
public class FieldMachineBlockEntity extends BlockEntity {
	private UUID fieldId = UUID.randomUUID();
	private PhysicalLaw law;
	private int radius = PhysicsField.DEFAULT_RADIUS;
	private int intensity = PhysicsField.DEFAULT_INTENSITY;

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
		return new PhysicsField(fieldId, worldPosition, law, radius, intensity, hasPower(), isActive());
	}

	public PhysicalLaw law() {
		return law;
	}

	public List<PhysicalLaw> availableLaws() {
		return ((FieldMachineBlock) getBlockState().getBlock()).laws();
	}

	public void selectNextLaw() {
		List<PhysicalLaw> laws = availableLaws();
		configure(laws.get((laws.indexOf(law) + 1) % laws.size()), radius, intensity);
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
	}

	/** The block state is the only record of whether the machine is on, so its look can never disagree with its field. */
	public boolean isActive() {
		return getBlockState().getValue(FieldMachineBlock.ACTIVE);
	}

	public void setActive(boolean active) {
		if (level != null && active != isActive()) {
			// This also calls setBlockState below, which publishes the change.
			level.setBlockAndUpdate(worldPosition, getBlockState().setValue(FieldMachineBlock.ACTIVE, active));
		}
	}

	/** Always true until machines consume energy. */
	private boolean hasPower() {
		return true;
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
		return saveCustomOnly(registries);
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
		publishField();
	}
}
