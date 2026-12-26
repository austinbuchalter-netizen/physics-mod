package aj.lawsofreality.blackhole;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.HashSet;
import java.util.Set;

import net.minecraft.core.BlockPos;

import org.junit.jupiter.api.Test;

class BlackHoleTimelineTest {
	@Test
	void theSizeChangesSmoothlyAndEndsAtNothing() {
		double previous = 0;

		for (int age = 0; age <= BlackHoleTimeline.END; age++) {
			double size = BlackHoleTimeline.size(age);
			assertTrue(size >= 0 && Math.abs(size - previous) < 0.2, "size jumps at " + age);
			previous = size;
		}

		assertEquals(0, BlackHoleTimeline.size(BlackHoleTimeline.EXPLOSION_TIME));
	}

	@Test
	void theClearedAreaOnlyGrowsUpToTheBlastRadius() {
		double previous = 0;

		for (int age = 0; age <= BlackHoleTimeline.END; age++) {
			double radius = BlackHoleTimeline.clearedRadius(age);
			assertTrue(radius >= previous, "cleared radius shrinks at " + age);
			previous = radius;
		}

		assertEquals(BlackHoleTimeline.SWALLOW_RADIUS, BlackHoleTimeline.clearedRadius(BlackHoleTimeline.COLLAPSE_START), 1e-9);
		assertEquals(BlackHoleTimeline.BLAST_RADIUS, previous, 1e-9);
	}

	@Test
	void everyOffsetInReachIsVisitedOnceAndInsideOut() {
		int count = CraterShape.countWithin(BlackHoleTimeline.BLAST_RADIUS + 1);
		Set<BlockPos> visited = new HashSet<>();
		BlockPos.MutableBlockPos position = new BlockPos.MutableBlockPos();

		for (int i = 0; i < count; i++) {
			visited.add(CraterShape.at(i, new BlockPos(1000, -60, -1000), position).immutable());
		}

		assertEquals(count, visited.size());
		assertEquals(new BlockPos(1000, -60, -1000), CraterShape.at(0, new BlockPos(1000, -60, -1000), position).immutable());
		// The volume of a sphere with this radius, allowing for the uneven edge.
		double sphere = 4.0 / 3.0 * Math.PI * Math.pow(BlackHoleTimeline.BLAST_RADIUS, 3);
		assertEquals(1.0, count / sphere, 0.05);
	}

	@Test
	void noTickHasToCheckTooManyBlocks() {
		int previous = 0;

		for (int age = 0; age <= BlackHoleTimeline.END; age++) {
			int cleared = CraterShape.countWithin(BlackHoleTimeline.clearedRadius(age));
			int thisTick = cleared - previous;
			assertTrue(thisTick < 4000, thisTick + " blocks at age " + age);
			previous = cleared;
		}
	}

	@Test
	void thePullIsStrongestAtTheCenterAndStopsAtTheExplosion() {
		int age = BlackHoleTimeline.COLLAPSE_START;
		assertTrue(BlackHoleTimeline.pull(age, 1) > BlackHoleTimeline.pull(age, 10));
		assertTrue(BlackHoleTimeline.pull(age, 10) > 0.08, "It should lift things against gravity from 10 blocks away");
		assertEquals(0, BlackHoleTimeline.pull(age, BlackHoleTimeline.PULL_RADIUS));
		assertEquals(0, BlackHoleTimeline.pull(BlackHoleTimeline.EXPLOSION_TIME, 1));
	}
}
