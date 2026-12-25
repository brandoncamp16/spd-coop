package spdcoop.realtime.logic;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import org.junit.jupiter.api.Test;
import spdcoop.realtime.logic.Reveal.Box;
import spdcoop.realtime.logic.Reveal.Shift;

class RevealTest {
	private static final Box SCREEN = new Box(0, 0, 400, 300), HERO = at(192, 142);
	private static final List<Box> FRONT = List.of(new Box(0, 260, 160, 40), new Box(260, 150, 140, 150));

	private static Box at(float x, float y) { return new Box(x, y, 16, 16); }
	private static Shift shift(Box foe) { return Reveal.shift(foe, HERO, SCREEN, FRONT, 8); }

	@Test
	void whatIsInSightStaysWhereItIs() {
		assertEquals(Shift.NONE, shift(at(200, 100)));
		assertEquals(Shift.NONE, shift(at(0, 0))); // no margin needed as long as it can be seen
	}

	@Test
	void whatIsOffTheScreenComesInJustFarEnough() {
		assertEquals(new Shift(38, 0), shift(at(-30, 100)));
		assertEquals(new Shift(0, 28), shift(at(200, -20)));
	}

	@Test
	void whatIsBehindTheInventoryComesOutTheShortWay() {
		assertEquals(new Shift(-44, 0), shift(at(280, 250))); // left of it
		assertEquals(new Shift(0, -44), shift(at(360, 170))); // above it
	}

	@Test
	void theHeroStaysOnTheScreen() {
		assertEquals(Shift.NONE, shift(at(-300, 142))); // too far away for both
		Shift s = shift(at(-150, 142));
		assertEquals(158, s.x(), 0.01f);
		assertTrue(HERO.x() + s.x() + 16 <= 400);
	}

	@Test
	void theHeroIsKeptClearIfThatCanBe() {
		// Straight right would put the hero behind the inventory at the lower right; going up as well does not.
		Shift s = Reveal.shift(at(-60, 170), at(200, 160), SCREEN, FRONT, 8);
		Box h = at(200, 160).moved(s.x(), s.y());
		assertTrue(FRONT.stream().noneMatch(h::touches), s.toString());
	}
}
