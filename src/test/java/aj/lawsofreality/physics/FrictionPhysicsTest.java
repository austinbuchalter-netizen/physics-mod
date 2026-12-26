package aj.lawsofreality.physics;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import java.util.UUID;

import aj.lawsofreality.field.PhysicalLaw;
import aj.lawsofreality.field.PhysicsField;

import net.minecraft.SharedConstants;
import net.minecraft.core.BlockPos;
import net.minecraft.server.Bootstrap;
import net.minecraft.world.phys.Vec3;

import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

class FrictionPhysicsTest {
	private static final Vec3 CENTER = new Vec3(0.5, 0.5, 0.5);
	private static final double NORMAL_GROUND = 0.6;
	private static final double BLUE_ICE = 0.989;
	private static final double AIR = 1.0;

	@BeforeAll
	static void startMinecraft() {
		SharedConstants.tryDetectVersion();
		Bootstrap.bootStrap();
	}

	@Test
	void eachLawHasItsEffectAtFullIntensity() {
		assertEquals(0.546, FrictionPhysics.retention(0.546, List.of(), CENTER), 1e-9);
		assertEquals(0.96, FrictionPhysics.retention(0.546, low(100), CENTER), 1e-9);
		assertEquals(0.1, FrictionPhysics.retention(0.546, high(100), CENTER), 1e-9);
	}

	@Test
	void intensityAndOverlapsFollowTheSharedRule() {
		assertEquals(0.5 * 0.546 + 0.5 * 0.96, FrictionPhysics.retention(0.546, low(50), CENTER), 1e-9);
		List<PhysicsField> both = List.of(low(100).getFirst(), high(100).getFirst());
		assertEquals((0.96 + 0.1) / 2, FrictionPhysics.retention(0.546, both, CENTER), 1e-9);
	}

	@Test
	void lawsNeverWorkBackwards() {
		assertEquals(0.98, FrictionPhysics.retention(0.98, low(100), CENTER), 1e-9);
		assertEquals(0.05, FrictionPhysics.retention(0.05, high(100), CENTER), 1e-9);
	}

	@Test
	void gravityFieldsDoNotChangeFriction() {
		assertEquals(0.546, FrictionPhysics.retention(0.546, List.of(field(PhysicalLaw.GRAVITY_INVERSION, 100)), CENTER), 1e-9);
	}

	@Test
	void noCombinationKeepsAllSpeedOrAddsToIt() {
		Random random = new Random(11);
		PhysicalLaw[] laws = PhysicalLaw.values();

		for (int i = 0; i < 20_000; i++) {
			List<PhysicsField> fields = new ArrayList<>();

			for (int j = random.nextInt(6); j >= 0; j--) {
				fields.add(field(laws[random.nextInt(laws.length)], random.nextInt(1, 101)));
			}

			Vec3 position = CENTER.add(random.nextDouble(-18, 18), 0, 0);
			double retention = FrictionPhysics.retention(random.nextDouble(0.3, 0.98), fields, position);
			assertTrue(retention >= 0.1 - 1e-9 && retention <= 0.98 + 1e-9, () -> retention + " from " + fields);
		}
	}

	@Test
	void walkingReachesALimitedSpeed() {
		double vanilla = topSpeed(NORMAL_GROUND, List.of());

		for (double ground : new double[] {NORMAL_GROUND, BLUE_ICE}) {
			for (int intensity = 1; intensity <= 100; intensity++) {
				assertTrue(topSpeed(ground, low(intensity)) < 3 * vanilla, "low friction at " + intensity + "% on " + ground);
				assertTrue(topSpeed(ground, high(intensity)) < 1.1 * vanilla, "high friction at " + intensity + "% on " + ground);
			}
		}

		assertTrue(topSpeed(NORMAL_GROUND, high(100)) < 0.6 * vanilla, "High friction should slow walking down");
	}

	@Test
	void slidingDistancesDiffer() {
		double vanilla = slide(NORMAL_GROUND, List.of());
		assertTrue(slide(NORMAL_GROUND, low(100)) > 8 * vanilla);
		assertTrue(slide(NORMAL_GROUND, high(100)) < 0.6 * vanilla);
		assertTrue(slide(AIR, high(100)) < 0.2 * slide(AIR, List.of()));
	}

	/** Vanilla walking: grip depends on the ground friction, then the move, then the slowdown. */
	private static double topSpeed(double ground, List<PhysicsField> fields) {
		double friction = FrictionPhysics.groundFriction(ground, fields, CENTER);
		double grip = friction > 0.6 ? 0.1 * 0.216 / (friction * friction * friction) : 0.1;
		double speed = 0;
		double top = 0;

		for (int i = 0; i < 2000; i++) {
			speed += grip;
			top = Math.max(top, speed);
			speed *= friction * 0.91;
		}

		return top;
	}

	private static double slide(double ground, List<PhysicsField> fields) {
		double retention = FrictionPhysics.groundFriction(ground, fields, CENTER) * 0.91;
		double speed = 0.2;
		double distance = 0;

		for (int i = 0; i < 2000; i++) {
			distance += speed;
			speed *= retention;
		}

		return distance;
	}

	private static List<PhysicsField> low(int intensity) {
		return List.of(field(PhysicalLaw.LOW_FRICTION, intensity));
	}

	private static List<PhysicsField> high(int intensity) {
		return List.of(field(PhysicalLaw.HIGH_FRICTION, intensity));
	}

	private static PhysicsField field(PhysicalLaw law, int intensity) {
		return new PhysicsField(UUID.randomUUID(), BlockPos.ZERO, law, 16, intensity, true, true);
	}
}
