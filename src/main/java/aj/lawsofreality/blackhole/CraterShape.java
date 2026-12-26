package aj.lawsofreality.blackhole;

import java.util.Arrays;

import net.minecraft.core.BlockPos;

/**
 * All block offsets a black hole can reach, ordered from the inside out. The distance is distorted a little by
 * direction, so craters look torn open instead of perfectly round. The list is shared and built once.
 */
public final class CraterShape {
	private static final double WOBBLE = 0.07;
	private static final int EXTENT = (int) Math.ceil(BlackHoleTimeline.BLAST_RADIUS / (1.0 - WOBBLE)) + 1;
	/** Distance in 1/1000 blocks in the high half and the packed offset in the low half, so sorting sorts by distance. */
	private static final long[] ENTRIES = build();

	private CraterShape() {
	}

	/** Builds the list by loading this class. Done while the game starts, because it would delay the first black hole. */
	public static void prepare() {
	}

	/** Number of offsets closer than the given distance. */
	public static int countWithin(double distance) {
		int index = Arrays.binarySearch(ENTRIES, (long) (distance * 1000.0) << 32);
		return index >= 0 ? index : -index - 1;
	}

	/** Moves the position to the offset with this index, relative to the center. */
	public static BlockPos.MutableBlockPos at(int index, BlockPos center, BlockPos.MutableBlockPos position) {
		int packed = (int) ENTRIES[index];
		return position.set(center.getX() + (packed & 0xFF) - 128, center.getY() + (packed >> 8 & 0xFF) - 128, center.getZ() + (packed >> 16 & 0xFF) - 128);
	}

	private static long[] build() {
		long[] entries = new long[(2 * EXTENT + 1) * (2 * EXTENT + 1) * (2 * EXTENT + 1)];
		int count = 0;

		for (int x = -EXTENT; x <= EXTENT; x++) {
			for (int y = -EXTENT; y <= EXTENT; y++) {
				for (int z = -EXTENT; z <= EXTENT; z++) {
					double distance = distortedDistance(x, y, z);

					if (distance <= BlackHoleTimeline.BLAST_RADIUS) {
						int packed = x + 128 | y + 128 << 8 | z + 128 << 16;
						entries[count++] = (long) (distance * 1000.0) << 32 | packed;
					}
				}
			}
		}

		entries = Arrays.copyOf(entries, count);
		Arrays.sort(entries);
		return entries;
	}

	private static double distortedDistance(int x, int y, int z) {
		double distance = Math.sqrt(x * x + y * y + z * z);

		if (distance == 0.0) {
			return 0.0;
		}

		double dx = x / distance;
		double dy = y / distance;
		double dz = z / distance;
		double wave = Math.sin(5.1 * dx + 2.3 * dy + 1.0) + Math.sin(4.7 * dz - 3.1 * dx + 2.0) + Math.sin(6.3 * dy + 3.7 * dz + 4.0);
		return distance * (1.0 + WOBBLE * wave / 3.0);
	}
}
