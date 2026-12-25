package spdcoop.splitscreen;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.junit.jupiter.api.Test;
import spdcoop.api.LocalPads;

class KnockTest {
	private static final float FRAME = 1 / 60f;
	private static final LocalPads.Pad PS = pad(1, "PS5"), COPY = pad(2, "XBOX_360"), OTHER = pad(3, "XBOX");
	private final Knock knock = new Knock();

	private static LocalPads.Pad pad(int id, String family) { return new LocalPads.Pad(id, family, "gamepad", family, true, Map.of(), Set.of()); }

	/** What comes out within half a second, as controller and button. The first push comes at once, the second three frames later. */
	private String run(int seated, LocalPads.Pad a, String first, LocalPads.Pad b, String second) {
		StringBuilder out = new StringBuilder();
		for (int i = 0; i < 30; i++) {
			Map<LocalPads.Pad, Set<String>> now = new HashMap<>();
			if (i == 0) now.put(a, Set.of(first));
			if (i == 3 && b != null) now.put(b, Set.of(second));
			for (Knock.Push p : knock.feed(now, id -> id == seated, FRAME)) out.append(p.pad().id()).append(p.button()).append(' ');
		}
		return out.toString().trim();
	}

	@Test void aStrangerCountsOnce() { assertEquals("3b6", run(1, OTHER, "b6", null, null)); }
	@Test void aPlayerDoesNot() { assertEquals("", run(3, OTHER, "b6", null, null)); }
	@Test void sticksDoNot() { assertEquals("", run(1, OTHER, "a0+", null, null)); }

	@Test void theCopyOfAPlayersControllerDoesNot() {
		assertEquals("", run(1, PS, "b6", COPY, "b6"));
		assertEquals("", run(1, COPY, "b6", PS, "b6"));
		assertEquals("2b0", run(1, PS, "b6", COPY, "b0"));
	}

	@Test void ofAStrangersTwoTheRealOneCounts() {
		assertEquals("1b6", run(9, PS, "b6", COPY, "b6"));
		assertEquals("1b6", run(9, COPY, "b6", PS, "b6"));
	}

	@Test void whoHasNoController() {
		Seats s = new Seats();
		s.all.add(new Seats.Seat("Ann", "MAGE"));
		assertSame(s.all.get(0), s.without(List.of(PS)));
		Seats.give(s.all.get(0), PS);
		assertNull(s.without(List.of(PS)));
		assertSame(s.all.get(0), s.without(List.of(OTHER)));
	}
}
