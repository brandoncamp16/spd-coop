package spdcoop.controller.logic;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;
import spdcoop.controller.logic.TapHold.Did;

class TapHoldTest {
	private final TapHold b = new TapHold();

	@Test
	void aTapCountsOnceAsItIsLetGo() {
		b.press();
		assertEquals(Did.NOTHING, b.frame(true, 0.1f));
		assertEquals(Did.TAP, b.frame(false, 0.1f));
		assertEquals(Did.NOTHING, b.frame(false, 0.1f));
	}

	@Test
	void holdingCountsOnceAndLettingGoDoesNothingMore() {
		b.press();
		assertEquals(Did.NOTHING, b.frame(true, 0.2f));
		assertEquals(Did.HOLD, b.frame(true, 0.2f));
		assertEquals(Did.NOTHING, b.frame(true, 0.2f));
		assertEquals(Did.NOTHING, b.frame(false, 0.2f));
	}

	@Test
	void whatIsForgottenDoesNothing() {
		b.press();
		b.forget();
		assertEquals(Did.NOTHING, b.frame(true, 1));
		assertEquals(Did.NOTHING, b.frame(false, 1));
	}

	@Test
	void theCursorSlowsDownButStillMoves() {
		for (float v : new float[] {0.3f, 0.6f, 1}) assertTrue(StickMath.sticky(v) < v && StickMath.sticky(v) > 0.2f);
		// The game moves it by the power of 1.5.
		assertEquals(0.45, Math.pow(StickMath.sticky(1), 1.5), 0.01);
	}
}
