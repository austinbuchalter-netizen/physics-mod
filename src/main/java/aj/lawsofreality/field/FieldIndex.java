package aj.lawsofreality.field;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.Set;
import java.util.TreeSet;
import java.util.function.LongConsumer;

import it.unimi.dsi.fastutil.longs.Long2ObjectMap;
import it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap;

/**
 * Finds the fields at a position without looking at blocks or at distant fields.
 *
 * <p>Space is divided into 16-block cells, and each cell lists the fields that reach into it. A lookup reads one cell.
 * The cost of updating a field is only paid when a machine changes, never per tick.
 */
final class FieldIndex {
	private static final int CELL_BITS = 4;
	/** Results are always in this order, so overlapping fields combine the same way every time. */
	static final Comparator<PhysicsField> ORDER = Comparator.comparing(PhysicsField::id);

	private final Long2ObjectMap<List<PhysicsField>> cells = new Long2ObjectOpenHashMap<>();

	void add(PhysicsField field) {
		forEachCell(field, key -> {
			List<PhysicsField> cell = cells.computeIfAbsent(key, _ -> new ArrayList<>(2));
			int position = Collections.binarySearch(cell, field, ORDER);

			if (position >= 0) {
				throw new IllegalStateException("Field is already indexed: " + field.id());
			}

			cell.add(-position - 1, field);
		});
	}

	/** Removes a field. This must be the same snapshot that was added, because its radius decides which cells to clean. */
	void remove(PhysicsField field) {
		forEachCell(field, key -> {
			List<PhysicsField> cell = cells.get(key);

			if (cell != null && cell.remove(field) && cell.isEmpty()) {
				cells.remove(key);
			}
		});
	}

	List<PhysicsField> at(double x, double y, double z) {
		List<PhysicsField> cell = cells.get(key(cell(x), cell(y), cell(z)));

		if (cell == null) {
			return List.of();
		}

		List<PhysicsField> result = new ArrayList<>(cell.size());

		for (PhysicsField field : cell) {
			if (field.contains(x, y, z)) {
				result.add(field);
			}
		}

		return result;
	}

	/** All indexed fields whose spheres intersect the given one, excluding itself. */
	List<PhysicsField> overlapping(PhysicsField field) {
		Set<PhysicsField> result = new TreeSet<>(ORDER);
		forEachCell(field, key -> {
			for (PhysicsField other : cells.getOrDefault(key, List.of())) {
				if (!other.id().equals(field.id()) && other.overlaps(field)) {
					result.add(other);
				}
			}
		});
		return List.copyOf(result);
	}

	int cellCount() {
		return cells.size();
	}

	private static void forEachCell(PhysicsField field, LongConsumer action) {
		double x = field.source().getX() + 0.5;
		double y = field.source().getY() + 0.5;
		double z = field.source().getZ() + 0.5;
		int radius = field.radius();

		for (int cx = cell(x - radius); cx <= cell(x + radius); cx++) {
			for (int cy = cell(y - radius); cy <= cell(y + radius); cy++) {
				for (int cz = cell(z - radius); cz <= cell(z + radius); cz++) {
					action.accept(key(cx, cy, cz));
				}
			}
		}
	}

	private static int cell(double coordinate) {
		return (int) Math.floor(coordinate) >> CELL_BITS;
	}

	/** Packs cell coordinates into one long. 22 bits per axis for x and z cover far more than the world border. */
	private static long key(int x, int y, int z) {
		return (x & 0x3FFFFFL) << 42 | (z & 0x3FFFFFL) << 20 | (y & 0xFFFFFL);
	}
}
