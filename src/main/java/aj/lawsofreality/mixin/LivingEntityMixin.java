package aj.lawsofreality.mixin;

import aj.lawsofreality.physics.EntityPhysics;

import net.minecraft.world.entity.LivingEntity;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

@Mixin(LivingEntity.class)
abstract class LivingEntityMixin {
	/**
	 * travelInAir handles walking, falling and sliding, but not swimming or gliding. Its first float is the friction of
	 * the ground, or 1 in the air. Vanilla uses it for both grip and slowing down, so changing it once keeps the two
	 * consistent and nothing has to push the entity.
	 */
	@ModifyVariable(method = "travelInAir", at = @At("STORE"), ordinal = 0)
	private float lawsOfReality$applyFrictionFields(float groundFriction) {
		return EntityPhysics.groundFriction((LivingEntity) (Object) this, groundFriction);
	}
}
