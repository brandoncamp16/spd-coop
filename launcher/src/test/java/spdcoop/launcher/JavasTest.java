package spdcoop.launcher;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class JavasTest {
	@TempDir Path dir;

	@Test void versions() {
		assertEquals(8, Javas.major("1.8.0_432"));
		assertEquals(17, Javas.major("17.0.13"));
		assertEquals(26, Javas.major("26-ea"));
		assertEquals(21, Javas.major("\"21\""));
		assertEquals(0, Javas.major("nothing"));
		assertEquals(0, Javas.major(null));
	}

	private File java(String name, String inside, String version) throws IOException {
		Path home = Files.createDirectories(dir.resolve(name).resolve(inside));
		Files.writeString(home.resolve("release"), "IMPLEMENTOR=\"x\"\nJAVA_VERSION=\"" + version + "\"\n");
		Files.createDirectories(home.resolve("bin"));
		Files.writeString(home.resolve("bin/java"), "");
		return dir.resolve(name).toFile();
	}

	@Test void theOldestThatIsNewEnough() throws IOException {
		List<File> all = List.of(java("a", "", "25.0.2"), java("b", "Contents/Home", "17.0.1"), java("c", "", "1.8.0_1"), new File("nowhere"));
		assertEquals(dir.resolve("b/Contents/Home/bin/java").toFile(), Javas.best(all, 17));
		assertNull(Javas.best(all, 30));
	}

	@Test void foldersOnEachSystem() {
		assertEquals(new File("r/.spdcoop/launcher"), Folders.home("Windows 11", "u", "r", null));
		assertEquals(new File("u/Library/Application Support/spd-coop-launcher"), Folders.home("Mac OS X", "u", null, null));
		assertEquals(new File("u/.local/share/.spdcoop/launcher"), Folders.home("Linux", "u", null, ""));
	}
}
