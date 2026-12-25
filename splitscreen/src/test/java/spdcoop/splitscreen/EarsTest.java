package spdcoop.splitscreen;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class EarsTest {
	@Test void whatAllSeeIsHeardOnce() {
		Ears e = new Ears();
		assertTrue(e.fresh(1, "hit", 1000));
		assertFalse(e.fresh(2, "hit", 1040));
		assertFalse(e.fresh(3, "hit", 1100));
		assertTrue(e.fresh(2, "door", 1100));
	}

	@Test void twoBlowsAreTwo() {
		Ears e = new Ears();
		assertTrue(e.fresh(1, "hit", 1000));
		assertTrue(e.fresh(1, "hit", 1050));
		assertFalse(e.fresh(2, "hit", 1060));
		assertFalse(e.fresh(2, "hit", 1110));
		assertTrue(e.fresh(2, "hit", 1120));
	}

	@Test void laterIsSomethingElse() {
		Ears e = new Ears();
		assertTrue(e.fresh(1, "hit", 1000));
		assertTrue(e.fresh(2, "hit", 1300));
	}
}
