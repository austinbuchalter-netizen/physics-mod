package aj.lawsofreality.physics;

import java.util.List;
import java.util.function.ToDoubleFunction;

import aj.lawsofreality.field.LawCategory;
import aj.lawsofreality.field.PhysicalLaw;
import aj.lawsofreality.field.PhysicsField;

import net.minecraft.world.phys.Vec3;

/** Works out how strongly fields act at a position and what overlapping fields add up to. */
public final class LawBlending {
	/** Fields fade out over this many blocks at their edge, or over half the radius for very small fields. */
	public static final double EDGE_WIDTH = 2.0;

	private LawBlending() {
	}

	/** Strength of a field at a position: its intensity (0 to 1) inside, fading smoothly to 0 at its boundary. */
	public static double strengthAt(PhysicsField field, Vec3 position) {
		double depth = field.radius() - Math.sqrt(field.center().distanceToSqr(position));
		double t = Math.clamp(depth / Math.min(EDGE_WIDTH, field.radius() / 2.0), 0.0, 1.0);
		return field.intensity() / 100.0 * t * t * (3.0 - 2.0 * t);
	}

	/**
	 * Combines all fields of one category into a single value.
	 *
	 * <p>Each law pulls the value toward its own target, weighted by the field's strength. While the strengths add up to
	 * less than 1, the rest of the weight goes to the vanilla value. Above 1 the result is the weighted average of the
	 * targets. It therefore always lies between the vanilla value and the targets: stacking fields makes an effect more
	 * complete but never stronger than one field at full intensity.
	 *
	 * @param vanilla the value without any field
	 * @param target  the value each law would impose at full strength
	 */
	public static double blend(double vanilla, List<PhysicsField> fields, Vec3 position, LawCategory category,
			ToDoubleFunction<PhysicalLaw> target) {
		double weight = 0.0;
		double sum = 0.0;

		for (PhysicsField field : fields) {
			if (field.law().category() == category) {
				double strength = strengthAt(field, position);
				weight += strength;
				sum += strength * target.applyAsDouble(field.law());
			}
		}

		return weight <= 1.0 ? vanilla * (1.0 - weight) + sum : sum / weight;
	}
}
