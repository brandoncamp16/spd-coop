package spdcoop.realtime.logic;

import static org.junit.jupiter.api.Assertions.*;

import java.util.List;
import org.junit.jupiter.api.Test;

class MoveLogTest {
	private final MoveLog log = new MoveLog();

	private void step(int who, float at) { log.add(who, Move.STEP, 0, 0, -1, "Bob", "moves", at); }
	private void hit(int who, int target, int damage, float at) { log.add(who, Move.HIT, target, damage, 0, "You", "hit Rat", at); }

	@Test void stepsInARowAreOneLine() {
		step(1, 0);
		step(1, 1);
		step(1, 2);
		assertEquals(1, log.lines().size());
		assertEquals(3, log.lines().get(0).times());
	}

	@Test void anotherMoveInBetweenBreaksTheRow() {
		step(1, 0);
		hit(2, 3, 4, 0.5f);
		step(1, 1);
		assertEquals(3, log.lines().size());
	}

	@Test void blowsOfOneSwingAddUp() {
		hit(1, 3, 4, 1);
		hit(1, 3, 2, 1.01f);
		assertEquals(1, log.lines().size());
		assertEquals(6, log.lines().get(0).damage());
	}

	@Test void theNextSwingIsALineOfItsOwn() {
		hit(1, 3, 4, 1);
		hit(1, 3, 2, 1.5f);
		hit(1, 4, 2, 1.5f);
		assertEquals(3, log.lines().size());
	}

	@Test void slidesSmoothlyAndStopsAtTheNewest() {
		step(1, 0);
		log.slide(0.016f);
		assertEquals(0, log.middle());
		hit(2, 1, 1, 1);
		log.slide(0.016f);
		assertTrue(log.middle() > 0 && log.middle() < 1);
		for (int i = 0; i < 60; i++) log.slide(0.016f);
		assertEquals(1, log.middle());
	}

	@Test void keepsAFewLinesAndTheListStaysWhereItIs() {
		for (int i = 0; i < 12; i++) hit(1, 3, 1, i);
		for (int i = 0; i < 200; i++) log.slide(0.016f);
		assertEquals(11, log.middle());
		hit(1, 3, 1, 12);
		assertEquals(12, log.lines().size());
		assertEquals(10, log.middle());
	}

	@Test void clearsAll() {
		step(1, 0);
		log.clear();
		assertTrue(log.lines().isEmpty());
	}

	@Test void theFirstToBeFreeIsNext() {
		assertEquals(List.of(2, 1), TurnQueue.next(List.of(new TurnQueue.Entry(1, 5), new TurnQueue.Entry(2, 4), new TurnQueue.Entry(3, 6)), 0, 3, 2));
	}

	@Test void whoJustActedGoesLastOnTheSameBeat() {
		assertEquals(List.of(2, 1), TurnQueue.next(List.of(new TurnQueue.Entry(1, 5), new TurnQueue.Entry(2, 5.01f)), 1, 3, 2));
		assertEquals(List.of(1), TurnQueue.next(List.of(new TurnQueue.Entry(1, 5)), 1, 3, 2));
	}

	@Test void itemActionsHaveTheirVerbs() {
		assertEquals(Move.DRINK, Move.ofItem("DRINK"));
		assertEquals(Move.USE, Move.ofItem("STEALTH"));
		assertEquals(Move.USE, Move.ofItem("HIT")); // no action of an item is a blow
		assertNull(Move.of(-1));
		assertNull(Move.of(99));
	}

	@Test void aLineKeepsItsNumberWhenOldOnesGo() {
		MoveLog log = new MoveLog();
		for (int i = 0; i < 20; i++) log.add(i, Move.MISS, 0, 0, -1, "a", "" + i, i);
		for (int i = 0; i < log.lines().size(); i++) assertEquals("" + (log.first() + i), log.lines().get(i).text());
		log.clear();
		assertEquals(0, log.first());
	}
}
