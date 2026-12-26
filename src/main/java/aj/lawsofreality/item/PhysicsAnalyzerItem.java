package aj.lawsofreality.item;

import aj.lawsofreality.block.entity.FieldMachineBlockEntity;
import aj.lawsofreality.field.FieldManager;
import aj.lawsofreality.field.PhysicsField;

import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.context.UseOnContext;

/** Reports a machine's field in chat when used on it. */
public class PhysicsAnalyzerItem extends Item {
	public PhysicsAnalyzerItem(Properties properties) {
		super(properties);
	}

	@Override
	public InteractionResult useOn(UseOnContext context) {
		if (!(context.getLevel().getBlockEntity(context.getClickedPos()) instanceof FieldMachineBlockEntity machine)) {
			return InteractionResult.PASS;
		}

		if (context.getLevel() instanceof ServerLevel level && context.getPlayer() != null) {
			PhysicsField field = machine.field();
			String state = field.isOperating() ? "operating" : field.active() ? "unpowered" : "off";
			context.getPlayer().sendSystemMessage(Component.translatable("message.laws-of-reality.analysis",
					machine.getBlockState().getBlock().getName(),
					field.law().displayName(),
					Component.translatable("message.laws-of-reality.state." + state),
					field.radius(),
					field.intensity(),
					FieldManager.entitiesIn(level, field).size(),
					FieldManager.get(level).overlapping(field).size()));
		}

		return InteractionResult.SUCCESS;
	}
}
