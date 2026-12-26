package aj.lawsofreality.registry;

import java.util.function.Function;

import aj.lawsofreality.LawsOfReality;
import aj.lawsofreality.block.LawEngineBlock;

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
	public static final Block GRAVITY_FIELD_GENERATOR = registerMachine("gravity_field_generator", Block::new);
	public static final Block FRICTION_FIELD_GENERATOR = registerMachine("friction_field_generator", Block::new);

	private ModBlocks() {
	}

	/** Loads this class, which runs the static registrations above. */
	public static void initialize() {
	}

	/** Registers a machine block and its item. All machines share the same metal casing properties. */
	private static Block registerMachine(String name, Function<BlockBehaviour.Properties, Block> factory) {
		Identifier identifier = LawsOfReality.id(name);
		BlockItemId id = BlockItemId.create(identifier, identifier);

		BlockBehaviour.Properties properties = BlockBehaviour.Properties.of()
				.mapColor(MapColor.METAL)
				.sound(BlockSoundSets.METAL)
				.strength(4.0F, 6.0F)
				.requiresCorrectToolForDrops();

		Block block = Registry.register(BuiltInRegistries.BLOCK, id.block(), factory.apply(properties.setId(id.block())));
		Registry.register(BuiltInRegistries.ITEM, id.item(),
				new BlockItem(block, new Item.Properties().useBlockDescriptionPrefix().setId(id.item())));
		return block;
	}
}
