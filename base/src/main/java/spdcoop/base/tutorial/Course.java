package spdcoop.base.tutorial;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import spdcoop.api.tutorial.Lesson;

/** Goes through the lessons in order. Which ones there are can change on the way, for example when a controller is plugged in. */
final class Course {
	private final List<Lesson> left;
	private int past;
	private Lesson now;

	Course(List<Lesson> all) {
		left = new ArrayList<>(all);
		left.sort(Comparator.comparingInt(l -> l.order));
	}

	Lesson now() { return now; }

	/** The next one that makes sense now, or null after the last. */
	Lesson next() {
		if (now != null) past++;
		now = null;
		for (Lesson l : left) {
			if (!l.offered()) continue;
			now = l;
			left.remove(l);
			break;
		}
		return now;
	}

	/** Which one this is, from 1, and how many there are as things stand. */
	int number() { return past + 1; }
	int count() { return past + (now == null ? 0 : 1) + (int) left.stream().filter(Lesson::offered).count(); }
}
