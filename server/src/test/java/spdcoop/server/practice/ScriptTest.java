package spdcoop.server.practice;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class ScriptTest {
	private final StringBuilder said = new StringBuilder();
	private boolean there;

	@Test
	void oneThingAfterTheOther() {
		Script s = new Script().then(() -> said.append('a')).then(() -> said.append('b')).pause(1).then(() -> said.append('c'));
		assertFalse(s.frame(0.5f));
		assertEquals("ab", said.toString());
		assertFalse(s.frame(0.6f));
		assertTrue(s.frame(0.6f));
		assertEquals("abc", said.toString());
	}

	@Test
	void waitsForThePlayerAsLongAsItTakes() {
		Script s = new Script().await(() -> there).then(() -> said.append('x'));
		for (int i = 0; i < 1000; i++) assertFalse(s.frame(10));
		there = true;
		assertTrue(s.frame(0.1f));
		assertEquals("x", said.toString());
	}

	@Test
	void whatNeverWorksIsGivenUp() {
		Script s = new Script().until(() -> there, 2, () -> said.append('.')).then(() -> said.append('!'));
		for (int i = 0; i < 4; i++) assertFalse(s.frame(0.6f));
		assertTrue(s.frame(0.6f));
		assertEquals("....!", said.toString());
	}

	@Test
	void whatIsOverAlreadyIsNotDone() {
		there = true;
		assertTrue(new Script().until(() -> there, 5, () -> said.append('.')).frame(0));
		assertEquals("", said.toString());
	}
}
