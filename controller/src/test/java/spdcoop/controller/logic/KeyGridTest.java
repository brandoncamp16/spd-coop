package spdcoop.controller.logic;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.stream.Collectors;
import org.junit.jupiter.api.Test;

class KeyGridTest {
	private static String all(KeyGrid g) { return g.keys().stream().map(KeyGrid.Key::text).collect(Collectors.joining()); }

	@Test void anAddressNeedsNoOtherPage() {
		String keys = all(new KeyGrid());
		for (char c : "0123456789.:-abcxyz".toCharArray()) assertTrue(keys.indexOf(c) >= 0, "" + c);
	}

	@Test void shiftAndSigns() {
		KeyGrid g = new KeyGrid();
		assertEquals("q", g.marked().text());
		g.shift();
		assertEquals("Q", g.marked().text());
		g.more();
		assertEquals("!", g.marked().text());
	}

	@Test void goesAroundAndOverWideKeys() {
		KeyGrid g = new KeyGrid();
		g.move(-1, 0);
		assertEquals("p", g.marked().text());
		g.move(0, 3);
		assertEquals(KeyGrid.DONE, g.marked().name());
		g.move(1, 0);
		assertEquals(KeyGrid.SHIFT, g.marked().name());
		g.move(1, 0);
		assertEquals(KeyGrid.MORE, g.marked().name());
		g.move(0, 1);
		assertEquals("3", g.marked().text());
	}

	@Test void everyPlaceHasAKey() {
		KeyGrid g = new KeyGrid();
		for (int y = 0; y < 5; y++, g.move(0, 1)) for (int x = 0; x < KeyGrid.WIDE; x++, g.move(1, 0)) g.marked();
	}
}
