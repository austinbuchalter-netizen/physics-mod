package aj.lawsofreality.field;

import java.util.UUID;

import net.minecraft.core.BlockPos;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * An immutable snapshot of one spherical field. Machines publish a new snapshot whenever a setting changes.
 *
 * @param id        stays the same for the lifetime of the machine, including across saves
 * @param source    the machine that projects the field; the field is centered on this block
 * @param radius    in blocks, measured from the center of the source block
 * @param intensity strength in percent, from {@link #MIN_INTENSITY} to {@link #MAX_INTENSITY}
 * @param powered   whether the machine has enough energy
 * @param active    whether the machine is switched on
 */
public record PhysicsField(UUID id, BlockPos source, PhysicalLaw law, int radius, int intensity, boolean powered, boolean active) {
	public static final int MIN_RADIUS = 1;
	/**
	 * Must not exceed 32. Entities only move in chunks that have two more rings of loaded chunks around them, so with
	 * this limit the source of every field that can reach a moving entity is always loaded. That is why fields can live
	 * in their machine's block entity and need no separate save file.
	 */
	public static final int MAX_RADIUS = 32;
	public static final int DEFAULT_RADIUS = 16;
	public static final int MIN_INTENSITY = 1;
	public static final int MAX_INTENSITY = 100;
	public static final int DEFAULT_INTENSITY = 100;

	public PhysicsField {
		source = source.immutable();
		radius = Math.clamp(radius, MIN_RADIUS, MAX_RADIUS);
		intensity = Math.clamp(intensity, MIN_INTENSITY, MAX_INTENSITY);
	}

	/** Only operating fields affect the world. */
	public boolean isOperating() {
		return active && powered;
	}

	public Vec3 center() {
		return Vec3.atCenterOf(source);
	}

	public boolean contains(double x, double y, double z) {
		double dx = x - (source.getX() + 0.5);
		double dy = y - (source.getY() + 0.5);
		double dz = z - (source.getZ() + 0.5);
		return dx * dx + dy * dy + dz * dz <= (double) radius * radius;
	}

	public boolean contains(Vec3 position) {
		return contains(position.x, position.y, position.z);
	}

	public boolean overlaps(PhysicsField other) {
		double reach = radius + other.radius;
		return center().distanceToSqr(other.center()) < reach * reach;
	}

	public AABB bounds() {
		return AABB.ofSize(center(), radius * 2.0, radius * 2.0, radius * 2.0);
	}
}
