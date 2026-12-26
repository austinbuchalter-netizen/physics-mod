package aj.lawsofreality.energy;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import net.minecraft.SharedConstants;
import net.minecraft.server.Bootstrap;

import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

class MachineEnergyTest {
	@BeforeAll
	static void startMinecraft() {
		SharedConstants.tryDetectVersion();
		Bootstrap.bootStrap();
	}

	@Test
	void costGrowsWithAreaAndIntensity() {
		assertEquals(16, MachineEnergy.costPerTick(16, 100));
		assertEquals(64, MachineEnergy.costPerTick(32, 100));
		assertEquals(4, MachineEnergy.costPerTick(8, 100));
		assertEquals(8, MachineEnergy.costPerTick(16, 50));
	}

	@Test
	void nothingIsFreeAndMoreNeverCostsLess() {
		for (int radius = 1; radius <= 32; radius++) {
			int previous = 1;

			for (int intensity = 1; intensity <= 100; intensity++) {
				int cost = MachineEnergy.costPerTick(radius, intensity);
				assertTrue(cost >= previous);
				assertTrue(radius == 1 || cost >= MachineEnergy.costPerTick(radius - 1, intensity));
				previous = cost;
			}
		}
	}
}
