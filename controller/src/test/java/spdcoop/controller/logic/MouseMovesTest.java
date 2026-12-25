package spdcoop.controller.logic;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class MouseMovesTest {
	@Test
	void aMouseThatIsUsedCounts() {
		MouseMoves m = new MouseMoves();
		m.pad();
		m.frame(1);
		assertFalse(m.meant(700, 300)); // where it lies is no movement
		assertTrue(m.meant(702, 300));
	}

	@Test
	void tremblingDoesNot() {
		MouseMoves m = new MouseMoves();
		m.pad();
		m.frame(1);
		for (int i = 0; i < 20; i++) {
			assertFalse(m.meant(100 + i % 2, 100));
			m.frame(0.6f);
		}
	}

	/** As when its own cursor goes away and the mouse takes that place. */
	@Test
	void neitherDoesAJumpTheGameMakes() {
		MouseMoves m = new MouseMoves();
		m.frame(1);
		assertFalse(m.meant(700, 300));
		m.jumped();
		assertFalse(m.meant(100, 100));
		m.frame(0.2f);
		assertFalse(m.meant(400, 100));
		assertTrue(m.meant(403, 100));
	}

	/** Some controllers also move the mouse. */
	@Test
	void nothingCountsWhileTheControllerIsUsed() {
		MouseMoves m = new MouseMoves();
		for (int i = 0; i < 20; i++) {
			m.pad();
			m.frame(0.02f);
			assertFalse(m.meant(100 + 50 * i, 100));
		}
	}
}
