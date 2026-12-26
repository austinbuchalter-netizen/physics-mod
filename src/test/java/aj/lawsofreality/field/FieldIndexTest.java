package aj.lawsofreality.field;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Random;
import java.util.UUID;

import net.minecraft.SharedConstants;
import net.minecraft.core.BlockPos;
import net.minecraft.server.Bootstrap;

import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

class FieldIndexTest {
	@BeforeAll
	static void startMinecraft() {
		SharedConstants.tryDetectVersion();
		Bootstrap.bootStrap();
	}

	@Test
	void settingsAreLimitedToTheirRanges() {
		PhysicsField tooBig = new PhysicsField(new UUID(0, 1), BlockPos.ZERO, PhysicalLaw.LOW_FRICTION, 999, 999, true, true);
		PhysicsField tooSmall = new PhysicsField(new UUID(0, 1), BlockPos.ZERO, PhysicalLaw.LOW_FRICTION, -5, -5, true, true);
		assertEquals(PhysicsField.MAX_RADIUS, tooBig.radius());
		assertEquals(PhysicsField.MAX_INTENSITY, tooBig.intensity());
		assertEquals(PhysicsField.MIN_RADIUS, tooSmall.radius());
		assertEquals(PhysicsField.MIN_INTENSITY, tooSmall.intensity());
	}

	@Test
	void theEdgeOfAFieldIsInside() {
		PhysicsField field = field(1, 0, 0, 0, 4);
		assertTrue(field.contains(4.5, 0.5, 0.5));
		assertFalse(field.contains(4.5001, 0.5, 0.5));
	}

	@Test
	void lookupsMatchCheckingEveryField() {
		Random random = new Random(42);
		FieldIndex index = new FieldIndex();
		List<PhysicsField> fields = new ArrayList<>();

		for (int i = 0; i < 300; i++) {
			PhysicsField field = field(i, random.nextInt(-150, 150), random.nextInt(-64, 200), random.nextInt(-150, 150), random.nextInt(1, 33));
			fields.add(field);
			index.add(field);
		}

		// Remove every third field so that removal is covered too.
		for (int i = fields.size() - 1; i >= 0; i -= 3) {
			index.remove(fields.remove(i));
		}

		int found = 0;

		for (int i = 0; i < 20_000; i++) {
			double x = random.nextDouble(-190, 190);
			double y = random.nextDouble(-100, 240);
			double z = random.nextDouble(-190, 190);
			List<PhysicsField> expected = fields.stream().filter(field -> field.contains(x, y, z)).sorted(FieldIndex.ORDER).toList();
			assertEquals(expected, index.at(x, y, z));
			found += expected.size();
		}

		assertTrue(found > 1000, "The test positions should hit many fields but hit " + found);

		for (PhysicsField field : fields) {
			List<PhysicsField> expected = fields.stream()
					.filter(other -> other != field && other.overlaps(field)).sorted(FieldIndex.ORDER).toList();
			assertEquals(expected, index.overlapping(field));
		}
	}

	@Test
	void resultsDoNotDependOnTheOrderFieldsWereAdded() {
		List<PhysicsField> fields = new ArrayList<>();

		for (int i = 0; i < 10; i++) {
			fields.add(field(i, i, 0, 0, 16));
		}

		FieldIndex forward = new FieldIndex();
		fields.forEach(forward::add);
		Collections.reverse(fields);
		FieldIndex backward = new FieldIndex();
		fields.forEach(backward::add);
		assertEquals(10, forward.at(5, 0, 0).size());
		assertEquals(forward.at(5, 0, 0), backward.at(5, 0, 0));
	}

	@Test
	void removedFieldsLeaveNothingBehind() {
		FieldIndex index = new FieldIndex();
		PhysicsField field = field(1, -20, 70, 35, 32);
		index.add(field);
		assertTrue(index.cellCount() > 0);
		index.remove(field);
		assertEquals(0, index.cellCount());
	}

	private static PhysicsField field(int id, int x, int y, int z, int radius) {
		return new PhysicsField(new UUID(0, id), new BlockPos(x, y, z), PhysicalLaw.GRAVITY_NULLIFICATION, radius, 100, true, true);
	}
}
