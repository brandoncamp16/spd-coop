package spdcoop.realtime.logic;

import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.Test;

class GlanceTest {
	private final Glance glance = new Glance();

	/** Each of them is an id, a cell and a state. */
	private boolean due(float now, int[]... all) {
		glance.begin();
		for (int[] a : all) glance.add(a[0], a[1], a[2]);
		return glance.due(now);
	}

	@Test void onceATurnWhileNothingChanges() {
		assertTrue(due(5, new int[] {1, 10, 0}));
		assertFalse(due(5.2f, new int[] {1, 10, 0}));
		assertFalse(due(5.9f, new int[] {1, 10, 0}));
		assertTrue(due(6, new int[] {1, 10, 0}));
	}

	@Test void atOnceWhenSomethingDoes() {
		assertTrue(due(0, new int[] {1, 10, 0}, new int[] {2, 11, 0}));
		assertFalse(due(0.1f, new int[] {2, 11, 0}, new int[] {1, 10, 0}));
		assertTrue(due(0.2f, new int[] {1, 11, 0}, new int[] {2, 10, 0})); // they traded places
		assertTrue(due(0.3f, new int[] {1, 11, 1}, new int[] {2, 10, 0}));
		assertTrue(due(0.4f, new int[] {1, 11, 1}));
		assertTrue(due(0.5f));
	}

	@Test void anotherClockBeginsAnew() {
		assertTrue(due(50));
		assertTrue(due(3));
	}
}
