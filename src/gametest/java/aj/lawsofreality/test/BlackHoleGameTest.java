package aj.lawsofreality.test;

import java.util.List;

import aj.lawsofreality.blackhole.BlackHoleEntity;
import aj.lawsofreality.registry.ModBlocks;
import aj.lawsofreality.registry.ModEntities;

import net.fabricmc.fabric.api.gametest.v1.GameTest;

import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;

/**
 * Only lights black holes and removes them at once, because a real one would destroy the other tests. What it does
 * afterwards is covered by BlackHoleClientGameTest, which has a world of its own.
 */
public class BlackHoleGameTest {
	private static final BlockPos POS = new BlockPos(3, 2, 3);

	@GameTest
	public void placingAndTouchingItIsSafe(GameTestHelper helper) {
		Player player = helper.makeMockPlayer(GameType.SURVIVAL);
		helper.setBlock(POS, ModBlocks.BLACK_HOLE);
		helper.useBlock(POS, player);
		player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.STICK));
		helper.useBlock(POS, player);
		helper.assertBlockPresent(ModBlocks.BLACK_HOLE, POS);
		helper.assertValueEqual(0, removeBlackHoles(helper), "black holes");
		helper.setBlock(POS, Blocks.AIR);
		helper.succeed();
	}

	@GameTest
	public void flintAndFireChargesLightIt(GameTestHelper helper) {
		for (ItemStack stack : List.of(new ItemStack(Items.FLINT_AND_STEEL), new ItemStack(Items.FIRE_CHARGE))) {
			Player player = helper.makeMockPlayer(GameType.SURVIVAL);
			player.setItemInHand(InteractionHand.MAIN_HAND, stack);
			helper.setBlock(POS, ModBlocks.BLACK_HOLE);
			helper.useBlock(POS, player);
			helper.assertBlockPresent(Blocks.AIR, POS);
			helper.assertValueEqual(1, removeBlackHoles(helper), "black holes");
		}

		helper.succeed();
	}

	@GameTest
	public void redstoneLightsIt(GameTestHelper helper) {
		helper.setBlock(POS, ModBlocks.BLACK_HOLE);
		helper.setBlock(POS.east(), Blocks.REDSTONE_BLOCK);
		helper.assertBlockPresent(Blocks.AIR, POS);
		helper.assertValueEqual(1, removeBlackHoles(helper), "black holes");
		helper.setBlock(POS, ModBlocks.BLACK_HOLE);
		helper.assertValueEqual(1, removeBlackHoles(helper), "black holes after placing one next to power");
		helper.setBlock(POS.east(), Blocks.AIR);
		helper.succeed();
	}

	private static int removeBlackHoles(GameTestHelper helper) {
		List<BlackHoleEntity> found = helper.getEntities(ModEntities.BLACK_HOLE, POS, 2);
		found.forEach(BlackHoleEntity::discard);
		return found.size();
	}
}
