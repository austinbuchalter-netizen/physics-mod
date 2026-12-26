package aj.lawsofreality.physics;

import java.util.List;

import aj.lawsofreality.field.LawCategory;
import aj.lawsofreality.field.PhysicalLaw;
import aj.lawsofreality.field.PhysicsField;

import net.minecraft.world.phys.Vec3;

/** Pure gravity calculations. They know nothing about entities, so they can be tested without a running game. */
public final class GravityPhysics {
	/**
	 * Upward speed, in blocks per tick, at which inverted gravity stops accelerating. Air drag holds mobs and players
	 * below about 0.67 (13 blocks per second). Without this limit, leaving a large field would launch entities far away.
	 */
	public static final double MAX_RISE_SPEED = 0.8;

	private GravityPhysics() {
	}

	/** Factor to apply to gravity: 1 is normal, 0 is weightless and -1 is fully inverted. Always from -1 to 1. */
	public static double multiplier(List<PhysicsField> fields, Vec3 position) {
		return LawBlending.blend(1.0, fields, position, LawCategory.GRAVITY, GravityPhysics::target);
	}

	/**
	 * Gravity for this tick, where positive pulls down.
	 *
	 * @param gravity       the entity's own gravity, which already includes attributes and the "no gravity" flag
	 * @param verticalSpeed current speed, positive when rising
	 */
	public static double apply(double gravity, double multiplier, double verticalSpeed) {
		if (multiplier >= 0.0) {
			return gravity * multiplier;
		}

		return gravity * multiplier * Math.clamp(1.0 - verticalSpeed / MAX_RISE_SPEED, 0.0, 1.0);
	}

	/** How much of a downward movement counts as falling. Being carried down weightlessly is not a fall. */
	public static double fallFactor(double multiplier) {
		return Math.max(0.0, multiplier);
	}

	private static double target(PhysicalLaw law) {
		return switch (law) {
			case GRAVITY_NULLIFICATION -> 0.0;
			case GRAVITY_INVERSION -> -1.0;
			case NORMAL_GRAVITY -> 1.0;
			case LOW_FRICTION, HIGH_FRICTION -> throw new IllegalArgumentException(law + " is not a gravity law");
		};
	}
}
