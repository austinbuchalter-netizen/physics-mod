package aj.lawsofreality.physics;

import java.util.List;

import aj.lawsofreality.field.LawCategory;
import aj.lawsofreality.field.PhysicalLaw;
import aj.lawsofreality.field.PhysicsField;

import net.minecraft.world.phys.Vec3;

/**
 * Pure friction calculations. "Retention" is the share of horizontal speed that is left after one tick: vanilla uses
 * about 0.55 on normal ground, 0.89 on ice and 0.91 in the air.
 */
public final class FrictionPhysics {
	/** Slipperier than any vanilla ice, but still below 1, so speed always settles at a limit. */
	public static final double LOW_FRICTION_RETENTION = 0.96;
	public static final double HIGH_FRICTION_RETENTION = 0.1;
	/** Vanilla multiplies the friction of the ground (1.0 in the air) by this to get the retention of living entities. */
	private static final double LIVING_AIR_FACTOR = 0.91;

	private FrictionPhysics() {
	}

	/** Retention inside the given fields. Low friction never slows an entity down, and high friction never frees it. */
	public static double retention(double vanilla, List<PhysicsField> fields, Vec3 position) {
		return LawBlending.blend(vanilla, fields, position, LawCategory.FRICTION, law -> target(law, vanilla));
	}

	/**
	 * The same, for the ground friction value that vanilla passes through its walking code. Vanilla derives both the
	 * retention and the walking acceleration from it: slippery ground also gives less grip, which limits the top speed.
	 */
	public static double groundFriction(double vanilla, List<PhysicsField> fields, Vec3 position) {
		return retention(vanilla * LIVING_AIR_FACTOR, fields, position) / LIVING_AIR_FACTOR;
	}

	private static double target(PhysicalLaw law, double vanilla) {
		return switch (law) {
			case LOW_FRICTION -> Math.max(vanilla, LOW_FRICTION_RETENTION);
			case HIGH_FRICTION -> Math.min(vanilla, HIGH_FRICTION_RETENTION);
			case GRAVITY_NULLIFICATION, GRAVITY_INVERSION, NORMAL_GRAVITY ->
					throw new IllegalArgumentException(law + " is not a friction law");
		};
	}
}
