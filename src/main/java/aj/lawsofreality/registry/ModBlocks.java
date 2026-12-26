package aj.lawsofreality.registry;

import java.util.function.Function;

import aj.lawsofreality.LawsOfReality;
import aj.lawsofreality.block.BlackHoleBlock;
import aj.lawsofreality.block.FieldMachineBlock;
import aj.lawsofreality.block.LawEngineBlock;
import aj.lawsofreality.field.LawCategory;
import aj.lawsofreality.field.PhysicalLaw;

import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.references.BlockItemId;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.sounds.BlockSoundSets;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;

public final class ModBlocks {
	public static final Block LAW_ENGINE = registerMachine("law_engine", LawEngineBlock::new);
	public static final Block GRAVITY_FIELD_GENERATOR = registerMachine("gravity_field_generator",
			properties -> new FieldMachineBlock(PhysicalLaw.in(LawCategory.GRAVITY), properties));
	public static final Block FRICTION_FIELD_GENERATOR = registerMachine("friction_field_generator",
			properties -> new FieldMachineBlock(PhysicalLaw.in(LawCategory.FRICTION), properties));

	public static final Block BLACK_HOLE = register("black_hole", BlackHoleBlock::new, BlockBehaviour.Properties.of()
			.mapColor(MapColor.COLOR_BLACK)
			.sound(BlockSoundSets.STONE)
			.strength(10.0F, 1200.0F)
			.lightLevel(_ -> 5)
			.requiresCorrectToolForDrops());

	private ModBlocks() {
	}

	/** Loads this class, which runs the static registrations above. */
	public static void initialize() {
	}

	/** Registers a machine. All machines share the same metal casing properties. */
	private static Block registerMachine(String name, Function<BlockBehaviour.Properties, Block> factory) {
		return register(name, factory, BlockBehaviour.Properties.of()
				.mapColor(MapColor.METAL)
				.sound(BlockSoundSets.METAL)
				.strength(4.0F, 6.0F)
				.lightLevel(state -> state.getValue(FieldMachineBlock.ACTIVE) ? 7 : 0)
				.requiresCorrectToolForDrops());
	}

	/** Registers a block and its item. */
	private static Block register(String name, Function<BlockBehaviour.Properties, Block> factory, BlockBehaviour.Properties properties) {
		Identifier identifier = LawsOfReality.id(name);
		BlockItemId id = BlockItemId.create(identifier, identifier);
		Block block = Registry.register(BuiltInRegistries.BLOCK, id.block(), factory.apply(properties.setId(id.block())));
		Registry.register(BuiltInRegistries.ITEM, id.item(),
				new BlockItem(block, new Item.Properties().useBlockDescriptionPrefix().setId(id.item())));
		return block;
	}
}
