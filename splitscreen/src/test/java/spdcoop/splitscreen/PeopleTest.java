package spdcoop.splitscreen;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import spdcoop.splitscreen.People.Person;

class PeopleTest {
	@TempDir Path dir;

	private static Person person(String name, int level, long run) { return new Person(name, "MAGE", level, 3, run, People.HERE); }

	@Test void bobFindsHisAgain() {
		People p = new People(dir.resolve("p.txt"));
		p.note(person("Bob", 4, 7));
		p.note(person("Player 2", 1, 7));
		p.note(person("Eve", 9, 8));
		p.note(person("bob", 5, 7));
		People again = new People(dir.resolve("p.txt"));
		// Another player 2 is here now, and Eve was in another run.
		assertEquals(List.of(person("bob", 5, 7), new Person("Eve", "MAGE", 0, 0, 0, People.HERE)), again.free(7, List.of("ann", "player 2")));
		assertEquals(7, again.last(People.HERE));
		assertTrue(again.in(7, "BOB"));
		assertFalse(again.in(8, "Bob"));
	}

	@Test void aBrokenFileIsNoTrouble() throws Exception {
		Files.writeString(dir.resolve("p.txt"), "nonsense\n");
		assertTrue(new People(dir.resolve("p.txt")).free(0, List.of()).isEmpty());
	}
}
