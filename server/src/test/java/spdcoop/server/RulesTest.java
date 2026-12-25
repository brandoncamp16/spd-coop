package spdcoop.server;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import org.junit.jupiter.api.Test;

class RulesTest {
	@Test void whatIsWrittenIsReadAgain() {
		for (int i = 0; i < 32; i++) {
			Rules r = new Rules((i & 1) > 0, (i & 2) > 0, (i & 4) > 0, (i & 8) > 0, (i & 16) > 0);
			assertEquals(r, Rules.parse(r.toString()));
		}
	}

	@Test void whatMakesNoSenseStaysAsUsual() {
		for (String text : new String[] {null, "", "masks", "masks=two", "=,=,", "x=y"}) assertEquals(Rules.USUAL, Rules.parse(text));
		assertTrue(Rules.parse("nonsense, Masks=Each").masks());
	}

	/** The loader cannot see this class and writes the same by itself; its own test holds that text. */
	@Test void theUsualRulesAreWhatTheLoaderWrites() {
		assertEquals("respawns=fast,rewards=one,masks=one,bosses=normal,public=no", Rules.USUAL.toString());
		assertEquals(List.of(), Rules.USUAL.words());
	}

	@Test void aBossIsWorthHalfAsMuchAgainForEachHero() {
		assertEquals(1f, BossHealth.times(0));
		assertEquals(1f, BossHealth.times(1));
		assertEquals(1.5f, BossHealth.times(2));
		assertEquals(3f, BossHealth.times(5));
		assertEquals(3f, BossHealth.times(9));
	}
}
