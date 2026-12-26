package aj.lawsofreality.block;

import java.util.List;

import aj.lawsofreality.block.entity.FieldMachineBlockEntity;
import aj.lawsofreality.field.PhysicalLaw;
import aj.lawsofreality.registry.ModBlockEntities;
import aj.lawsofreality.registry.ModItems;

import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.phys.BlockHitResult;

import org.jspecify.annotations.Nullable;

/** A machine that projects one field. Using it opens its menu; sneaking switches it on or off. */
public class FieldMachineBlock extends BaseEntityBlock {
	public static final BooleanProperty ACTIVE = BooleanProperty.create("active");

	private final List<PhysicalLaw> laws;

	/** @param laws the laws this machine can impose, in selection order; the first is the default */
	public FieldMachineBlock(List<PhysicalLaw> laws, Properties properties) {
		super(properties);
		this.laws = List.copyOf(laws);
		registerDefaultState(stateDefinition.any().setValue(ACTIVE, false));
	}

	public List<PhysicalLaw> laws() {
		return laws;
	}

	@Override
	protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
		builder.add(ACTIVE);
	}

	@Override
	public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
		return new FieldMachineBlockEntity(pos, state);
	}

	@Override
	public <T extends BlockEntity> @Nullable BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
		return level.isClientSide() ? null : createTickerHelper(type, ModBlockEntities.FIELD_MACHINE, (_, _, _, machine) -> machine.tick());
	}

	@Override
	protected InteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player,
			InteractionHand hand, BlockHitResult hit) {
		// Let the analyzer inspect the machine instead of switching it.
		return stack.is(ModItems.PHYSICS_ANALYZER) ? InteractionResult.PASS : super.useItemOn(stack, state, level, pos, player, hand, hit);
	}

	@Override
	protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
		if (!level.isClientSide() && level.getBlockEntity(pos) instanceof FieldMachineBlockEntity machine) {
			if (player.isSecondaryUseActive()) {
				machine.setEnabled(!machine.isEnabled());
				String message = machine.isActive() ? "activated" : machine.isEnabled() ? "needs_fuel" : "deactivated";
				player.sendOverlayMessage(Component.translatable("message.laws-of-reality." + message, machine.law().displayName()));
			} else {
				player.openMenu(machine);
			}
		}

		return InteractionResult.SUCCESS;
	}
}
