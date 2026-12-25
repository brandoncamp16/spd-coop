package spdcoop.launcher;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.jar.JarEntry;
import java.util.jar.JarOutputStream;
import java.util.stream.IntStream;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class UnpackTest {
	@TempDir Path dir;

	private File release(String name, String... files) throws IOException {
		File f = dir.resolve(name).toFile();
		try (JarOutputStream out = new JarOutputStream(Files.newOutputStream(f.toPath()))) {
			for (String entry : files) {
				out.putNextEntry(new JarEntry(entry));
				out.write((name + entry).getBytes());
			}
		}
		return f;
	}

	/** Lets go of the folder, so that it can be deleted. */
	@AfterEach void end() throws IOException { Unpack.release(); }

	private File bundles() { return dir.resolve("bundles").toFile(); }

	@Test void everythingIsThereAndMendedLater() throws IOException {
		File jar = release("one.jar", "Other.class", "bundle/lib/a.jar", "bundle/mods/b.jar");
		File to = Unpack.ready(jar, bundles());
		assertEquals("one.jarbundle/lib/a.jar", Files.readString(to.toPath().resolve("lib/a.jar")));
		Files.delete(to.toPath().resolve("lib/a.jar"));
		Files.writeString(to.toPath().resolve("mods/b.jar"), "cut");
		assertEquals(to, Unpack.ready(jar, bundles()));
		assertEquals("one.jarbundle/lib/a.jar", Files.readString(to.toPath().resolve("lib/a.jar")));
		assertEquals("one.jarbundle/mods/b.jar", Files.readString(to.toPath().resolve("mods/b.jar")));
	}

	@Test void anUpdateReplacesTheOldOne() throws IOException {
		File old = Unpack.ready(release("one.jar", "bundle/lib/a.jar"), bundles()), now = Unpack.ready(release("two.jar", "bundle/lib/a.jar"), bundles());
		assertNotEquals(old, now);
		assertFalse(old.exists());
		assertTrue(new File(now, "lib/a.jar").isFile());
	}

	@Test void nothingLeavesTheFolder() throws IOException {
		for (String bad : List.of("bundle/../a.jar", "bundle/lib/../../a.jar", "bundle/lib/..\\a.jar"))
			assertThrows(IOException.class, () -> Unpack.ready(release("bad.jar", bad), bundles()));
		assertThrows(IOException.class, () -> Unpack.ready(release("none.jar", "a.jar"), bundles()));
	}

	/** Several at once, each in a process of its own as far as the files go. */
	@Test void severalStartsAtOnce() throws IOException {
		File jar = release("one.jar", IntStream.range(0, 40).mapToObj(i -> "bundle/lib/" + i + ".jar").toArray(String[]::new));
		List<File> all = IntStream.range(0, 8).parallel().mapToObj(i -> {
			try {
				return Unpack.fresh(jar, bundles());
			} catch (IOException e) {
				throw new java.io.UncheckedIOException(e);
			}
		}).distinct().toList();
		assertEquals(1, all.size());
		assertEquals(40, new File(all.get(0), "lib").list().length);
		assertEquals(1, bundles().list().length);
	}
}
