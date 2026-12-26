package aj.lawsofreality.mixin;

import aj.lawsofreality.physics.EntityPhysics;
import aj.lawsofreality.physics.GravityPhysics;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;

import net.minecraft.world.entity.Entity;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

@Mixin(Entity.class)
abstract class EntityMixin {
	@Shadow
	public abstract void resetFallDistance();

	/**
	 * Vanilla reads gravity from here for walking, falling, gliding, swimming and dropped items, and applies it once per
	 * tick. Changing the value, instead of pushing the entity, replaces ordinary gravity rather than fighting it, and
	 * keeps vanilla collisions and drag. The server's "floating too long" check reads it too, so players who float in a
	 * field are not kicked for flying.
	 */
	@ModifyReturnValue(method = "getGravity", at = @At("RETURN"))
	private double lawsOfReality$applyGravityFields(double gravity) {
		if (gravity == 0.0) {
			return gravity;
		}

		Entity self = (Entity) (Object) this;
		double multiplier = EntityPhysics.gravityMultiplier(self);
		return multiplier == 1.0 ? gravity : GravityPhysics.apply(gravity, multiplier, self.getDeltaMovement().y);
	}

	/**
	 * Vanilla measures falls by distance alone. Inside a field, only the part of the movement that gravity is responsible
	 * for counts, and being lifted ends a fall. Distance fallen before entering a field is kept, so a field right above
	 * the ground does not cancel a long fall.
	 */
	@ModifyVariable(method = "updateFallDistanceAndCheckFallDamage", at = @At("HEAD"), argsOnly = true)
	private double lawsOfReality$scaleFallDistance(double verticalMovement) {
		if (verticalMovement == 0.0) {
			return verticalMovement;
		}

		double multiplier = EntityPhysics.gravityMultiplier((Entity) (Object) this);

		if (multiplier == 1.0) {
			return verticalMovement;
		}

		if (verticalMovement > 0.0) {
			resetFallDistance();
			return verticalMovement;
		}

		return verticalMovement * GravityPhysics.fallFactor(multiplier);
	}
}
