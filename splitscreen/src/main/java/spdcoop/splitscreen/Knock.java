package spdcoop.splitscreen;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.IntPredicate;
import spdcoop.api.LocalPads;

/**
 * Buttons pushed on controllers that no player here has. Some programs show the computer a second, pretend Xbox controller that
 * repeats what the real one does. So each push waits for a moment, and what a player's own controller does at the same time does not count.
 */
final class Knock {
	/** Within this time, in seconds, the same button on two controllers may be one push. */
	static final float TWICE = 0.12f;

	record Push(LocalPads.Pad pad, String button) {}

	private static final class Waiting {
		final Push push;
		final boolean seated;
		float age;

		Waiting(Push push, boolean seated) {
			this.push = push;
			this.seated = seated;
		}
	}

	private final List<Waiting> all = new ArrayList<>();

	/** Takes what was pushed in this frame, and gives what strangers have pushed a moment ago. Sticks and triggers never count: they move by themselves. */
	List<Push> feed(Map<LocalPads.Pad, Set<String>> pressed, IntPredicate seated, float seconds) {
		for (Waiting w : all) w.age += seconds;
		pressed.forEach((pad, down) -> {
			for (String b : down) if (b.startsWith("b")) all.add(new Waiting(new Push(pad, b), seated.test(pad.id())));
		});
		List<Push> out = new ArrayList<>();
		for (Waiting w : all) {
			if (w.age < TWICE || w.age >= TWICE + seconds || w.seated || seated.test(w.push.pad().id()) || copied(w)) continue;
			out.add(w.push);
		}
		for (Iterator<Waiting> i = all.iterator(); i.hasNext(); ) if (i.next().age >= 2 * TWICE + seconds) i.remove();
		return out;
	}

	private boolean copied(Waiting w) {
		for (Waiting o : all) {
			if (o == w || o.push.pad().id() == w.push.pad().id() || !o.push.button().equals(w.push.button()) || Math.abs(o.age - w.age) > TWICE) continue;
			if (o.seated || Seats.pretend(w.push.pad()) && o.push.pad().known() && !Seats.pretend(o.push.pad())) return true;
		}
		return false;
	}

	void forget() { all.clear(); }
}
