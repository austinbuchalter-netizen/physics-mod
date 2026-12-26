package aj.lawsofreality.registry;

import aj.lawsofreality.LawsOfReality;
import aj.lawsofreality.block.entity.FieldMachineBlockEntity;

import net.fabricmc.fabric.api.object.builder.v1.block.entity.FabricBlockEntityTypeBuilder;

import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.level.block.entity.BlockEntityType;

public final class ModBlockEntities {
	public static final BlockEntityType<FieldMachineBlockEntity> FIELD_MACHINE = Registry.register(
			BuiltInRegistries.BLOCK_ENTITY_TYPE, LawsOfReality.id("field_machine"),
			FabricBlockEntityTypeBuilder.create(FieldMachineBlockEntity::new,
					ModBlocks.LAW_ENGINE, ModBlocks.GRAVITY_FIELD_GENERATOR, ModBlocks.FRICTION_FIELD_GENERATOR).build());

	private ModBlockEntities() {
	}

	/** Loads this class, which runs the static registration above. */
	public static void initialize() {
	}
}
