package aj.lawsofreality.blackhole;

/**
 * What a black hole does at each age, in ticks. Everything follows from the age, so a saved and reloaded black hole
 * continues exactly where it was, and the client can animate it without extra messages.
 */
public final class BlackHoleTimeline {
	/** Grows from a point and starts to pull. */
	public static final int FORMING_TICKS = 40;
	/** Swallows blocks, from the inside out. */
	public static final int FEEDING_TICKS = 240;
	/** Shrinks to a point before it explodes. */
	public static final int COLLAPSE_TICKS = 40;
	/** The explosion travels outward. It can take longer if the server needs more time to remove the blocks. */
	public static final int BLAST_TICKS = 100;

	public static final int COLLAPSE_START = FORMING_TICKS + FEEDING_TICKS;
	public static final int EXPLOSION_TIME = COLLAPSE_START + COLLAPSE_TICKS;
	public static final int END = EXPLOSION_TIME + BLAST_TICKS;

	/** Blocks up to this distance are swallowed. */
	public static final double SWALLOW_RADIUS = 18.0;
	/** Blocks up to this distance are destroyed by the explosion. */
	public static final double BLAST_RADIUS = 60.0;
	/** Entities up to this distance are pulled in. */
	public static final double PULL_RADIUS = 36.0;

	private static final double MIN_SIZE = 0.6;
	private static final double MAX_SIZE = 3.0;
	private static final double MAX_PULL = 0.16;

	private BlackHoleTimeline() {
	}

	/** Radius of the black sphere, in blocks. 0 once it has exploded. */
	public static double size(double age) {
		if (age <= 0 || age >= EXPLOSION_TIME) {
			return 0.0;
		}

		if (age < FORMING_TICKS) {
			return MIN_SIZE * smooth(age / FORMING_TICKS);
		}

		if (age < COLLAPSE_START) {
			return MIN_SIZE + (MAX_SIZE - MIN_SIZE) * smooth((age - FORMING_TICKS) / FEEDING_TICKS);
		}

		double left = 1.0 - (age - COLLAPSE_START) / COLLAPSE_TICKS;
		return MAX_SIZE * left * left;
	}

	/** Everything closer than this has been swallowed or blown away. */
	public static double clearedRadius(double age) {
		if (age <= FORMING_TICKS) {
			return 0.0;
		}

		if (age < COLLAPSE_START) {
			return SWALLOW_RADIUS * (age - FORMING_TICKS) / FEEDING_TICKS;
		}

		if (age <= EXPLOSION_TIME) {
			return SWALLOW_RADIUS;
		}

		// Equal volume per tick: the blast starts fast and slows down, and every tick has the same amount of work.
		double progress = Math.min(1.0, (age - EXPLOSION_TIME) / BLAST_TICKS);
		return Math.cbrt(cube(SWALLOW_RADIUS) + (cube(BLAST_RADIUS) - cube(SWALLOW_RADIUS)) * progress);
	}

	/** Acceleration toward the center, in blocks per tick squared, for an entity at this distance. */
	public static double pull(double age, double distance) {
		if (age >= EXPLOSION_TIME || distance >= PULL_RADIUS) {
			return 0.0;
		}

		return MAX_PULL * Math.min(1.0, age / FORMING_TICKS) * (1.0 - distance / PULL_RADIUS);
	}

	private static double smooth(double t) {
		return t * t * (3.0 - 2.0 * t);
	}

	private static double cube(double value) {
		return value * value * value;
	}
}
