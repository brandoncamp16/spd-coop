package spdcoop.loader;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import org.junit.jupiter.api.Test;

class ServerConfigTest {
	/** What spdcoop.server.Rules writes when nothing was chosen. */
	private static final String USUAL = "respawns=fast,rewards=one,masks=one,bosses=normal,public=no";

	@Test void theFirstFileIsOnePrivateGameForThisComputer() {
		ServerConfig c = ServerConfig.parse(ServerConfig.FIRST);
		assertFalse(c.open());
		assertEquals("", c.game());
		assertEquals(List.of(new ServerConfig.Room("", "", 25570, false, 5, USUAL)), c.rooms());
	}

	@Test void oneGameCanDifferFromTheOthers() {
		ServerConfig c = ServerConfig.parse("rooms=2\nport=30000\nopen = YES\ngame = \"C:\\Games\\new\\SPD\"\nname=Halls\npassword=a=b\n2.password=x\n2.difficulty=easy\nmasks=EACH\n1.masks=one\n2.bosses=party\n2.public=yes\n2.respawns=normal\n1.players=3\n");
		assertTrue(c.open());
		assertEquals("C:\\Games\\new\\SPD", c.game());
		assertEquals(List.of(new ServerConfig.Room("Halls 1", "a=b", 30000, false, 3, USUAL), new ServerConfig.Room("Halls 2", "x", 30001, true, 5, "respawns=normal,rewards=one,masks=each,bosses=party,public=yes")), c.rooms());
	}

	@Test void mistakesAreNamed() {
		for (String bad : List.of("prot=1", "port=80", "rooms=99", "players=6", "open=maybe", "difficulty=hard", "masks=two", "public=maybe", "4.rewards=each", "2.name=x", "just words"))
			assertThrows(IllegalArgumentException.class, () -> ServerConfig.parse(bad), bad);
	}
}
