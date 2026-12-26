package aj.lawsofreality.test;

import java.util.ArrayList;
import java.util.List;

import aj.lawsofreality.registry.ModBlocks;
import aj.lawsofreality.registry.ModItems;

import net.fabricmc.fabric.api.gametest.v1.GameTest;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.ItemLike;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.state.BlockState;

/** Runs on a real server: placement, drops and recipes of everything the mod registers. */
public class ContentGameTest {
	private static final List<Block> MACHINES = List.of(
			ModBlocks.LAW_ENGINE, ModBlocks.GRAVITY_FIELD_GENERATOR, ModBlocks.FRICTION_FIELD_GENERATOR);
	private static final BlockPos FLOOR = new BlockPos(1, 1, 1);

	@GameTest
	public void playersCanPlaceEveryMachine(GameTestHelper helper) {
		Player player = helper.makeMockPlayer(GameType.SURVIVAL);
		helper.setBlock(FLOOR, Blocks.STONE);

		for (Block machine : MACHINES) {
			place(helper, player, machine);
			helper.assertBlockPresent(machine, FLOOR.above());
			helper.setBlock(FLOOR.above(), Blocks.AIR);
		}

		helper.succeed();
	}

	@GameTest
	public void lawEngineFacesThePlayer(GameTestHelper helper) {
		Player player = helper.makeMockPlayer(GameType.SURVIVAL);
		helper.setBlock(FLOOR, Blocks.STONE);

		for (Direction looking : Direction.Plane.HORIZONTAL) {
			player.setYRot(looking.toYRot());
			place(helper, player, ModBlocks.LAW_ENGINE);
			helper.assertBlockProperty(FLOOR.above(), HorizontalDirectionalBlock.FACING, looking.getOpposite());
			helper.setBlock(FLOOR.above(), Blocks.AIR);
		}

		helper.succeed();
	}

	@GameTest
	public void machinesNeedAnIronPickaxeAndDropThemselves(GameTestHelper helper) {
		ItemStack iron = new ItemStack(Items.IRON_PICKAXE);
		ItemStack stone = new ItemStack(Items.STONE_PICKAXE);

		for (Block machine : MACHINES) {
			BlockState state = machine.defaultBlockState();
			helper.assertTrue(iron.isCorrectToolForDrops(state), machine + " should be mineable with an iron pickaxe");
			helper.assertFalse(stone.isCorrectToolForDrops(state), machine + " should not drop with a stone pickaxe");

			List<ItemStack> drops = Block.getDrops(state, helper.getLevel(), helper.absolutePos(FLOOR), null, null, iron);
			helper.assertValueEqual(1, drops.size(), "number of drops from " + machine);
			helper.assertTrue(drops.getFirst().is(machine.asItem()), machine + " should drop itself");
		}

		helper.succeed();
	}

	@GameTest
	public void everythingCanBeCrafted(GameTestHelper helper) {
		Item iron = Items.IRON_INGOT;
		Item shard = Items.AMETHYST_SHARD;
		Item copper = Items.COPPER_INGOT;
		Item power = Items.REDSTONE_BLOCK;
		Item core = Items.AMETHYST_BLOCK;

		assertCrafts(helper, ModBlocks.LAW_ENGINE,
				iron, shard, iron,
				shard, Items.DIAMOND, shard,
				iron, power, iron);
		assertCrafts(helper, ModBlocks.GRAVITY_FIELD_GENERATOR,
				iron, Items.PHANTOM_MEMBRANE, iron,
				Items.PHANTOM_MEMBRANE, core, Items.PHANTOM_MEMBRANE,
				iron, power, iron);
		assertCrafts(helper, ModBlocks.FRICTION_FIELD_GENERATOR,
				iron, Items.PACKED_ICE, iron,
				Items.SLIME_BALL, core, Items.SLIME_BALL,
				iron, power, iron);
		assertCrafts(helper, ModItems.PHYSICS_ANALYZER,
				null, shard, null,
				copper, Items.GLASS_PANE, copper,
				copper, Items.REDSTONE, copper);
		helper.succeed();
	}

	private static void place(GameTestHelper helper, Player player, Block machine) {
		// placeAt clicks the block next to the given position, so start below the floor and click its top.
		helper.placeAt(player, new ItemStack(machine), FLOOR.below(), Direction.UP);
	}

	private static void assertCrafts(GameTestHelper helper, ItemLike expected, Item... grid) {
		List<ItemStack> stacks = new ArrayList<>();

		for (Item item : grid) {
			stacks.add(item == null ? ItemStack.EMPTY : new ItemStack(item));
		}

		CraftingInput input = CraftingInput.of(3, 3, stacks);
		ItemStack result = helper.getLevel().recipeAccess()
				.getRecipeFor(RecipeType.CRAFTING, input, helper.getLevel())
				.map(recipe -> recipe.value().assemble(input))
				.orElse(ItemStack.EMPTY);
		helper.assertTrue(result.is(expected.asItem()), "Expected the recipe to make " + expected + " but got " + result);
	}
}
