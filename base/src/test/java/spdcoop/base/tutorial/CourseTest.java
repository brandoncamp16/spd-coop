package spdcoop.base.tutorial;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

import java.util.List;
import org.junit.jupiter.api.Test;
import spdcoop.api.tutorial.Lesson;
import spdcoop.api.tutorial.Room;
import spdcoop.api.tutorial.TutorialPart;

class CourseTest {
	private static boolean pad;

	private static Lesson lesson(int order, String id, boolean needsPad) {
		return new Lesson(order, id, id) {
			@Override public boolean offered() { return pad || !needsPad; }
			@Override public String text() { return id; }
			@Override public boolean done(Room room) { return false; }
		};
	}

	private static TutorialPart part(boolean asks, String... topics) {
		return new TutorialPart() {
			@Override public String name() { return "x"; }
			@Override public String news() { return "x"; }
			@Override public boolean asks() { return asks; }
			@Override public List<String> topics() { return List.of(topics); }
		};
	}

	@Test
	void lessonsOfAllModsComeInOneOrder() {
		pad = true;
		Course c = new Course(List.of(lesson(20, "walk", false), lesson(60, "heal", false), lesson(10, "pad", true), lesson(50, "ability", true)));
		StringBuilder all = new StringBuilder();
		while (c.next() != null) all.append(c.now().id).append(' ').append(c.number()).append('/').append(c.count()).append(' ');
		assertEquals("pad 1/4 walk 2/4 ability 3/4 heal 4/4 ", all.toString());
	}

	@Test
	void aControllerThatComesOrGoesChangesWhatIsLeft() {
		pad = false;
		Course c = new Course(List.of(lesson(10, "pad", true), lesson(20, "walk", false), lesson(50, "ability", true), lesson(60, "heal", false)));
		assertEquals("walk", c.next().id);
		assertEquals(2, c.count());
		pad = true;
		assertEquals("pad", c.next().id); // it is still worth knowing
		pad = false;
		assertEquals("heal", c.next().id);
		assertNull(c.next());
	}

	@Test
	void onlyModsWithSomethingNewAsk() {
		TutorialPart time = part(true, "realtime"), pads = part(true, "controller", "controller-pad"), slots = part(false, "slots");
		List<TutorialPart> all = List.of(time, pads, slots);
		assertEquals(List.of(time, pads), Tutorials.fresh(all, List.of()));
		assertEquals(List.of(pads), Tutorials.fresh(all, List.of("realtime", "controller")));
		assertEquals(List.of(), Tutorials.fresh(all, List.of("realtime", "controller", "controller-pad")));
	}
}
