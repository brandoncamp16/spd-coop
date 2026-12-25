package spdcoop.loader;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class ModChoiceTest {
	@TempDir Path dir;

	private static Requirements.Mod mod(String id, String... needs) {
		return new Requirements.Mod("spdcoop-" + id, id, "1", "", Set.of("spdcoop-" + id), Set.of(needs).stream().map(n -> "spdcoop-" + n).collect(java.util.stream.Collectors.toSet()));
	}

	/** The same shape as our own mods. */
	private static List<Requirements.Mod> ours() {
		return new ArrayList<>(List.of(mod("api"), mod("base", "api"), mod("net"), mod("dropamount", "base"), mod("realtime", "base"), mod("controller", "base"),
				mod("server", "realtime", "dropamount", "net"), mod("client", "server", "realtime", "dropamount"), mod("splitscreen", "client", "controller"), mod("soundtrack", "base")));
	}

	private ModChoice choice(String... off) { return new ModChoice(ours(), dir.resolve("config/mods-off.txt"), Set.of(off)); }

	@Test void everythingIsOnAtFirst() {
		assertEquals(Set.of(), choice().out());
		assertEquals(Set.of(), ModChoice.read(dir.resolve("nothing.txt")));
	}

	@Test void offTakesAlongWhatNeedsIt() {
		ModChoice c = choice();
		c.set("spdcoop-realtime", false);
		assertEquals(Set.of("spdcoop-realtime", "spdcoop-client", "spdcoop-splitscreen", "spdcoop-net", "spdcoop-server"), c.out());
		assertTrue(c.on("spdcoop-controller"));
		assertTrue(c.started("spdcoop-realtime"));
		assertTrue(c.changed());
	}

	@Test void onBringsAlongWhatItNeeds() {
		ModChoice c = choice("spdcoop-realtime", "spdcoop-controller", "spdcoop-soundtrack");
		assertFalse(c.on("spdcoop-splitscreen"));
		c.set("spdcoop-splitscreen", true);
		assertEquals(Set.of("spdcoop-soundtrack"), c.out());
	}

	@Test void theSameAgainIsNoChange() {
		ModChoice c = choice();
		c.set("spdcoop-soundtrack", false);
		c.set("spdcoop-soundtrack", true);
		assertFalse(c.changed());
	}

	@Test void theBaseStaysOn() { assertEquals(Set.of(), choice("spdcoop-base", "spdcoop-api", "spdcoop-net").out()); }

	/** The download for servers has no co-op mod to go by. */
	@Test void aServerKeepsItsParts() {
		List<Requirements.Mod> all = ours();
		all.removeIf(m -> m.id().equals("spdcoop-client") || m.id().equals("spdcoop-splitscreen"));
		assertEquals(Set.of("spdcoop-client"), new ModChoice(all, dir, Set.of("spdcoop-client")).out());
	}

	@Test void itIsRemembered() throws IOException {
		ModChoice c = choice("of-somebody-else");
		c.set("spdcoop-soundtrack", false);
		assertTrue(c.save());
		assertEquals(Set.of("spdcoop-soundtrack", "of-somebody-else"), ModChoice.read(dir.resolve("config/mods-off.txt")));
		Files.writeString(dir.resolve("windows.txt"), "# x\r\n\r\nspdcoop-soundtrack \r\n");
		assertEquals(Set.of("spdcoop-soundtrack"), ModChoice.read(dir.resolve("windows.txt")));
	}

	@Test void onlyModsForPlayersAreShown() {
		List<Requirements.Mod> all = ours();
		all.add(new Requirements.Mod("theirs", "Theirs", "1", "", Set.of("theirs"), Set.of("a-library")));
		assertEquals(List.of("client", "splitscreen", "realtime", "controller", "soundtrack", "dropamount", "Theirs"),
				new ModChoice(all, dir, Set.of()).shown().stream().map(Requirements.Mod::name).toList());
	}
}
