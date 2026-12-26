package aj.lawsofreality.mixin;

import aj.lawsofreality.physics.EntityPhysics;

import net.minecraft.world.entity.item.ItemEntity;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;

/** Dropped items slow down in their own tick method, by multiplying their speed with (horizontal, vertical, horizontal). */
@Mixin(ItemEntity.class)
abstract class ItemEntityMixin {
	private static final String MULTIPLY = "Lnet/minecraft/world/phys/Vec3;multiply(DDD)Lnet/minecraft/world/phys/Vec3;";

	@ModifyArg(method = "tick", at = @At(value = "INVOKE", target = MULTIPLY, ordinal = 0), index = 0)
	private double lawsOfReality$applyFrictionFieldsX(double retention) {
		return EntityPhysics.itemRetention((ItemEntity) (Object) this, retention);
	}

	@ModifyArg(method = "tick", at = @At(value = "INVOKE", target = MULTIPLY, ordinal = 0), index = 2)
	private double lawsOfReality$applyFrictionFieldsZ(double retention) {
		return EntityPhysics.itemRetention((ItemEntity) (Object) this, retention);
	}
}
