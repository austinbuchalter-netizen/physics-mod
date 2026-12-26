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

class GravityPhysicsTest {
	private static final Vec3 CENTER = new Vec3(0.5, 0.5, 0.5);
	private static final double MOB_GRAVITY = 0.08;
	private static final double ITEM_GRAVITY = 0.04;
	private static final double DRAG = 0.98;

	@BeforeAll
	static void startMinecraft() {
		SharedConstants.tryDetectVersion();
		Bootstrap.bootStrap();
	}

	@Test
	void eachLawHasItsEffectAtFullIntensity() {
		assertEquals(1.0, at(CENTER), 1e-9);
		assertEquals(0.0, at(CENTER, field(PhysicalLaw.GRAVITY_NULLIFICATION, 8, 100)), 1e-9);
		assertEquals(-1.0, at(CENTER, field(PhysicalLaw.GRAVITY_INVERSION, 8, 100)), 1e-9);
		assertEquals(1.0, at(CENTER, field(PhysicalLaw.NORMAL_GRAVITY, 8, 100)), 1e-9);
	}

	@Test
	void intensityScalesTheEffect() {
		assertEquals(0.7, at(CENTER, field(PhysicalLaw.GRAVITY_NULLIFICATION, 8, 30)), 1e-9);
		assertEquals(0.0, at(CENTER, field(PhysicalLaw.GRAVITY_INVERSION, 8, 50)), 1e-9);
	}

	@Test
	void overlappingFieldsFollowTheDocumentedRule() {
		PhysicsField nullify = field(PhysicalLaw.GRAVITY_NULLIFICATION, 8, 100);
		PhysicsField invert = field(PhysicalLaw.GRAVITY_INVERSION, 8, 100);
		PhysicsField normal = field(PhysicalLaw.NORMAL_GRAVITY, 8, 100);
		assertEquals(-1.0, at(CENTER, invert, invert), 1e-9, "stacking does not go past full inversion");
		assertEquals(-0.5, at(CENTER, nullify, invert), 1e-9);
		assertEquals(0.0, at(CENTER, normal, invert), 1e-9);
		assertEquals(0.4, at(CENTER, field(PhysicalLaw.GRAVITY_NULLIFICATION, 8, 30), field(PhysicalLaw.GRAVITY_NULLIFICATION, 8, 30)), 1e-9);
	}

	@Test
	void frictionFieldsDoNotChangeGravity() {
		assertEquals(1.0, at(CENTER, field(PhysicalLaw.LOW_FRICTION, 8, 100), field(PhysicalLaw.HIGH_FRICTION, 8, 100)), 1e-9);
	}

	@Test
	void theResultNeverLeavesItsRange() {
		Random random = new Random(7);
		PhysicalLaw[] laws = PhysicalLaw.values();

		for (int i = 0; i < 20_000; i++) {
			List<PhysicsField> fields = new ArrayList<>();

			for (int j = random.nextInt(6); j >= 0; j--) {
				fields.add(field(laws[random.nextInt(laws.length)], random.nextInt(1, 33), random.nextInt(1, 101)));
			}

			Vec3 position = CENTER.add(random.nextDouble(-34, 34), random.nextDouble(-34, 34), 0);
			double multiplier = GravityPhysics.multiplier(fields, position);
			assertTrue(multiplier >= -1.0 - 1e-9 && multiplier <= 1.0 + 1e-9, () -> multiplier + " from " + fields);
		}
	}

	@Test
	void gravityChangesGraduallyAtTheEdge() {
		for (int radius : new int[] {1, 2, 8, 32}) {
			PhysicsField field = field(PhysicalLaw.GRAVITY_INVERSION, radius, 100);
			double previous = at(CENTER.add(0, radius + 1.0, 0), field);
			assertEquals(1.0, previous, 1e-9);

			for (double distance = radius + 1.0; distance >= 0; distance -= 0.01) {
				double current = at(CENTER.add(0, distance, 0), field);
				assertTrue(Math.abs(current - previous) < 0.07, "Gravity jumps at distance " + distance + " of radius " + radius);
				previous = current;
			}
		}
	}

	@Test
	void invertedEntitiesRiseAtALimitedSpeedAndSettleNearTheTop() {
		for (int radius : new int[] {2, 4, 8, 16, 32}) {
			for (double gravity : new double[] {MOB_GRAVITY, ITEM_GRAVITY}) {
				PhysicsField field = field(PhysicalLaw.GRAVITY_INVERSION, radius, 100);
				// Start low in the field, inside the part where gravity already points up.
				Flight flight = fly(List.of(field), -radius + 1.5, 0.0, gravity, 6000);
				String description = "radius " + radius + ", gravity " + gravity + ": " + flight;
				assertTrue(flight.maxSpeed < GravityPhysics.MAX_RISE_SPEED, description);
				assertTrue(flight.maxHeight < radius + 4.0, description);
				assertTrue(Math.abs(flight.speed) < 0.01, description);
				assertTrue(flight.height > radius - 2.0 && flight.height < radius, description);
			}
		}
	}

	@Test
	void aFastFallIntoAnInvertedFieldIsNotAmplified() {
		Flight flight = fly(List.of(field(PhysicalLaw.GRAVITY_INVERSION, 32, 100)), 31.0, -3.5, MOB_GRAVITY, 6000);
		assertTrue(flight.maxSpeed <= 3.5, flight.toString());
		assertTrue(Math.abs(flight.speed) < 0.01, flight.toString());
	}

	@Test
	void weightlessEntitiesDriftToAStop() {
		Flight flight = fly(List.of(field(PhysicalLaw.GRAVITY_NULLIFICATION, 32, 100)), 0.0, 0.42, MOB_GRAVITY, 1000);
		assertTrue(flight.maxSpeed <= 0.42, flight.toString());
		assertTrue(Math.abs(flight.speed) < 1e-6, flight.toString());
	}

	private record Flight(double height, double speed, double maxSpeed, double maxHeight) {
	}

	/** Repeats the vertical part of vanilla movement: gravity, then the move, then drag. */
	private static Flight fly(List<PhysicsField> fields, double height, double speed, double gravity, int ticks) {
		double maxSpeed = 0;
		double maxHeight = height;

		for (int i = 0; i < ticks; i++) {
			speed -= GravityPhysics.apply(gravity, GravityPhysics.multiplier(fields, CENTER.add(0, height, 0)), speed);
			height += speed;
			speed *= DRAG;
			maxSpeed = Math.max(maxSpeed, Math.abs(speed));
			maxHeight = Math.max(maxHeight, height);
		}

		return new Flight(height, speed, maxSpeed, maxHeight);
	}

	private static double at(Vec3 position, PhysicsField... fields) {
		return GravityPhysics.multiplier(List.of(fields), position);
	}

	private static PhysicsField field(PhysicalLaw law, int radius, int intensity) {
		return new PhysicsField(UUID.randomUUID(), BlockPos.ZERO, law, radius, intensity, true, true);
	}
}
