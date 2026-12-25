package spdcoop.base.ui;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import org.junit.jupiter.api.Test;

class ModsTest {
	@Test void whatTheLoaderLeftOut() {
		var off = Mods.off("spdcoop-splitscreen\tSplitscreen\t1.0\tController Support\tCo-op Multiplayer\nx\tTheirs\t2\ty");
		assertEquals(List.of("spdcoop-splitscreen", "x"), List.copyOf(off.keySet()));
		assertEquals("Controller Support and Co-op Multiplayer", off.get("spdcoop-splitscreen").needed());
		assertEquals("y", off.get("x").needed());
		assertTrue(Mods.off("").isEmpty());
	}
}
