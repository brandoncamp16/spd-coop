package spdcoop.loader;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class RequirementsTest {
	@TempDir Path dir;

	/** Every mod as it says itself in the repository. */
	private void install(Set<String> without) throws IOException {
		for (Map.Entry<String, String> m : ours().entrySet()) if (!without.contains(m.getKey())) jar(m.getKey(), m.getValue());
	}

	private static Map<String, String> ours() throws IOException {
		Map<String, String> out = new TreeMap<>();
		Path root = Path.of("").toAbsolutePath();
		while (!Files.exists(root.resolve("settings.gradle"))) root = root.getParent();
		try (var all = Files.newDirectoryStream(root)) {
			for (Path p : all) {
				Path json = p.resolve("src/main/resources/fabric.mod.json");
				if (Files.isRegularFile(json) && !p.endsWith("testkit")) out.put(p.getFileName().toString(), Files.readString(json).replace("${version}", "1.2.3"));
			}
		}
		return out;
	}

	private void jar(String name, String json) throws IOException {
		try (OutputStream file = Files.newOutputStream(dir.resolve(name + ".jar")); ZipOutputStream zip = new ZipOutputStream(file)) {
			zip.putNextEntry(new ZipEntry("fabric.mod.json"));
			zip.write(json.getBytes(StandardCharsets.UTF_8));
		}
	}

	/** What the game is told after an installation without these. */
	private List<String> without(String... names) throws IOException {
		install(Set.of(names));
		String lines = Requirements.lines(Requirements.check(Requirements.read(dir)));
		List<String> out = new ArrayList<>();
		if (!lines.isEmpty()) for (String line : lines.split("\n")) out.add(line.replace('\t', '|'));
		out.sort(null);
		return out;
	}

	@Test void nothingIsOffWithEverythingThere() throws IOException { assertEquals(List.of(), without()); }

	@Test void coopNeedsRealTimeCombat() throws IOException {
		assertEquals(List.of("spdcoop-client|Co-op Multiplayer|1.2.3|Real Time Combat", "spdcoop-splitscreen|Splitscreen|1.2.3|Real Time Combat"), without("realtime"));
	}

	@Test void splitscreenNeedsCoopAndControllers() throws IOException {
		assertEquals(List.of("spdcoop-splitscreen|Splitscreen|1.2.3|Co-op Multiplayer|Controller Support"), without("client", "controller"));
	}

	@Test void theOthersNeedNoneOfThese() throws IOException { assertEquals(List.of(), without("client", "server", "net", "splitscreen", "realtime", "controller")); }

	@Test void withoutTheBaseTheGameCannotSaySo() throws IOException {
		install(Set.of("base"));
		assertTrue(Requirements.baseless(Requirements.check(Requirements.read(dir))));
		assertTrue(Requirements.explain(Requirements.check(Requirements.read(dir))).contains("Mod Base"));
		jar("base", ours().get("base"));
		assertFalse(Requirements.baseless(Requirements.check(Requirements.read(dir))));
	}

	@Test void aModOfSomebodyElse() throws IOException {
		install(Set.of());
		jar("theirs", "{\"schemaVersion\":1,\"id\":\"theirs\",\"version\":\"1\",\"name\":\"Their Mod\",\"depends\":{\"their-library\":\"*\",\"java\":\">=17\",\"fabricloader\":\"*\"}}");
		assertEquals(List.of("theirs|Their Mod|1|their-library"), without());
		jar("library", "{\"schemaVersion\":1,\"id\":\"library\",\"version\":\"1\",\"provides\":[\"their-library\"]}");
		assertEquals(List.of(), without());
	}

	@Test void aCircleEnds() {
		Requirements.Mod a = new Requirements.Mod("a", "A", "1", "", Set.of("a"), Set.of("b")), b = new Requirements.Mod("b", "B", "1", "", Set.of("b"), Set.of("a", "c"));
		assertEquals(2, Requirements.check(List.of(a, b)).size());
	}

	@Test void theNamesAreTheirOwn() throws IOException {
		Map<String, String> own = new TreeMap<>();
		for (String json : ours().values()) own.put(find("id", json), find("name", json));
		assertEquals(own, new TreeMap<>(Requirements.NAMES));
	}

	private static String find(String key, String json) {
		Matcher m = Pattern.compile("\"" + key + "\": \"([^\"]*)\"").matcher(json);
		assertTrue(m.find());
		return m.group(1);
	}
}
