package spdcoop.splitscreen;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;

/**
 * Everybody on this computer hears the same speakers. What happens in sight of two of them sounds in both of their games,
 * and is to be heard once.
 */
final class Ears {
	/** What is heard in different windows within this time, in milliseconds, is the same thing. */
	private static final long SAME = 250;

	private record Heard(long at, Set<Integer> by) {}

	private final Map<Object, Deque<Heard>> lately = new HashMap<>();

	/** The game of player {@code who} plays this sound. Whether it is a new one, and not another's again. */
	boolean fresh(int who, Object sound, long now) {
		Deque<Heard> before = lately.computeIfAbsent(sound, s -> new ArrayDeque<>());
		while (!before.isEmpty() && now - before.peek().at() > SAME) before.remove();
		for (Heard h : before) if (h.by().add(who)) return false;
		before.add(new Heard(now, new HashSet<>(Set.of(who))));
		return true;
	}
}
