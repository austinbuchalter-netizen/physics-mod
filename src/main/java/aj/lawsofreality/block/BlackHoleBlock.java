package aj.lawsofreality.block;

import aj.lawsofreality.blackhole.BlackHoleEntity;

import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.gamerules.GameRules;
import net.minecraft.world.level.redstone.Orientation;
import net.minecraft.world.phys.BlockHitResult;

import org.jspecify.annotations.Nullable;

/**
 * Does nothing until it is lit with flint and steel, a fire charge or redstone, like TNT. It also follows the game rule
 * that switches TNT off, so server owners who disabled explosions are not surprised by this one.
 */
public class BlackHoleBlock extends Block {
	public BlackHoleBlock(Properties properties) {
		super(properties);
	}

	/** Turns the block into a black hole. Returns false where that is not allowed. */
	public static boolean ignite(Level level, BlockPos pos) {
		if (!(level instanceof ServerLevel serverLevel) || !serverLevel.getGameRules().get(GameRules.TNT_EXPLODES)) {
			return false;
		}

		level.removeBlock(pos, false);
		BlackHoleEntity.create(serverLevel, pos);
		return true;
	}

	@Override
	protected void onPlace(BlockState state, Level level, BlockPos pos, BlockState oldState, boolean movedByPiston) {
		if (!oldState.is(state.getBlock()) && level.hasNeighborSignal(pos)) {
			ignite(level, pos);
		}
	}

	@Override
	protected void neighborChanged(BlockState state, Level level, BlockPos pos, Block neighbor, @Nullable Orientation orientation, boolean movedByPiston) {
		if (level.hasNeighborSignal(pos)) {
			ignite(level, pos);
		}
	}

	@Override
	protected InteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player,
			InteractionHand hand, BlockHitResult hit) {
		boolean flint = stack.is(Items.FLINT_AND_STEEL);

		if (!player.mayBuild() || !flint && !stack.is(Items.FIRE_CHARGE)) {
			return super.useItemOn(stack, state, level, pos, player, hand, hit);
		}

		if (!level.isClientSide()) {
			if (!ignite(level, pos)) {
				player.sendOverlayMessage(Component.translatable("message.laws-of-reality.black_hole_disabled"));
				return InteractionResult.PASS;
			}

			if (flint) {
				stack.hurtAndBreak(1, player, hand.asEquipmentSlot());
			} else {
				stack.consume(1, player);
			}
		}

		return InteractionResult.SUCCESS;
	}
}
