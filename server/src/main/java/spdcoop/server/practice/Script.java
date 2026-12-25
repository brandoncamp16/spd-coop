package spdcoop.server.practice;

import java.util.ArrayList;
import java.util.List;
import java.util.function.BooleanSupplier;

/** What happens in a scene, one thing after the other. Everything the bots do has a time limit, so a scene always goes on. */
final class Script {
	private record Step(Runnable begin, Runnable each, BooleanSupplier over, float most) {}

	private static final Runnable NOTHING = () -> { };

	private final List<Step> steps = new ArrayList<>();
	private int at;
	private boolean begun;
	private float since;

	/** Something that takes no time. */
	Script then(Runnable what) { return add(what, NOTHING, () -> true, 0); }

	Script pause(float seconds) { return add(NOTHING, NOTHING, () -> false, seconds); }

	/** Waits for this, however long the player takes. */
	Script await(BooleanSupplier over) { return add(NOTHING, NOTHING, over, 0); }

	/** Does something again and again until it has worked, or for so many seconds at most. 0 is for ever. */
	Script until(BooleanSupplier over, float most, Runnable each) { return add(NOTHING, each, over, most); }

	private Script add(Runnable begin, Runnable each, BooleanSupplier over, float most) {
		steps.add(new Step(begin, each, over, most));
		return this;
	}

	/** Goes on by so many seconds. True once everything has happened. */
	boolean frame(float seconds) {
		if (begun) since += seconds;
		while (at < steps.size()) {
			Step s = steps.get(at);
			if (!begun) {
				begun = true;
				since = 0;
				s.begin.run();
			}
			if (!s.over.getAsBoolean() && (s.most == 0 || since < s.most)) {
				s.each.run();
				return false;
			}
			at++;
			begun = false;
		}
		return true;
	}
}
