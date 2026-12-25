package spdcoop.launcher;

import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.io.RandomAccessFile;
import java.nio.channels.FileLock;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.jar.JarEntry;
import java.util.jar.JarFile;
import java.util.zip.CRC32;

/**
 * Java can only run jars that are files of their own, so those in the release are put beside each other in a folder. The folder is
 * named after what is in it: a newer release gets another one, and a game that is still running keeps its own.
 */
final class Unpack {
	private static final String INSIDE = "bundle/", USED = ".used", NEW = "new-";
	private static final long DAY = 24 * 60 * 60 * 1000L;

	/** Says that this folder is needed for as long as the program runs. */
	private static RandomAccessFile held;

	private Unpack() {}

	/** The folder with everything in it. */
	static File ready(File jar, File bundles) throws IOException {
		Files.createDirectories(bundles.toPath());
		String name;
		try (JarFile in = new JarFile(jar)) {
			name = name(inside(in));
		}
		hold(new File(bundles, name + USED));
		File to = fresh(jar, bundles);
		clean(bundles, name);
		return to;
	}

	private static List<JarEntry> inside(JarFile in) throws IOException {
		List<JarEntry> all = new ArrayList<JarEntry>();
		for (JarEntry e : Collections.list(in.entries())) if (!e.isDirectory() && e.getName().startsWith(INSIDE)) all.add(e);
		if (all.isEmpty()) throw new IOException("There are no mods in " + in.getName());
		return all;
	}

	static File fresh(File jar, File bundles) throws IOException {
		Files.createDirectories(bundles.toPath());
		try (JarFile in = new JarFile(jar)) {
			List<JarEntry> all = inside(in);
			String name = name(all);
			File to = new File(bundles, name);
			if (!to.isDirectory()) {
				File fresh = Files.createTempDirectory(bundles.toPath(), NEW).toFile();
				for (JarEntry e : all) copy(in, e, new File(fresh, inside(e)));
				move(fresh, to);
			}
			// Something may have been deleted or cut short since.
			for (JarEntry e : all) {
				File f = new File(to, inside(e));
				if (f.length() != e.getSize()) copy(in, e, f);
			}
			return to;
		}
	}

	private static String inside(JarEntry e) throws IOException {
		String name = e.getName().substring(INSIDE.length());
		if (!name.matches("(lib|mods)/[^/\\\\]+\\.jar")) throw new IOException("Unexpected file " + e.getName());
		return name;
	}

	private static String name(List<JarEntry> all) {
		List<String> lines = new ArrayList<String>();
		for (JarEntry e : all) lines.add(e.getName() + " " + e.getSize() + " " + e.getCrc());
		Collections.sort(lines);
		CRC32 one = new CRC32(), two = new CRC32();
		for (String s : lines) one.update(s.getBytes(StandardCharsets.UTF_8));
		two.update(7);
		for (String s : lines) two.update(new StringBuilder(s).reverse().toString().getBytes(StandardCharsets.UTF_8));
		return String.format("%08x%08x", one.getValue(), two.getValue());
	}

	private static void copy(JarFile in, JarEntry e, File to) throws IOException {
		Files.createDirectories(to.getParentFile().toPath());
		File part = new File(to.getPath() + ".part");
		try (InputStream from = in.getInputStream(e)) {
			Files.copy(from, part.toPath(), StandardCopyOption.REPLACE_EXISTING);
		}
		Files.move(part.toPath(), to.toPath(), StandardCopyOption.REPLACE_EXISTING);
	}

	/** Another start may have been faster, and a virus scanner may hold new files for a moment. */
	private static void move(File fresh, File to) throws IOException {
		for (int i = 0; ; i++) {
			try {
				Files.move(fresh.toPath(), to.toPath());
				return;
			} catch (IOException e) {
				if (to.isDirectory()) {
					delete(fresh);
					return;
				}
				if (i == 30) throw e;
			}
			try {
				Thread.sleep(100);
			} catch (InterruptedException e) {
				throw new IOException(e);
			}
		}
	}

	private static void hold(File lock) throws IOException {
		release();
		held = new RandomAccessFile(lock, "rw");
		held.getChannel().lock(0, 1, true);
	}

	static void release() throws IOException {
		if (held != null) held.close();
		held = null;
	}

	/** Folders of other releases that no game uses, and what was left of a start that did not finish. */
	private static void clean(File bundles, String mine) {
		File[] all = bundles.listFiles();
		if (all == null) return;
		for (File f : all) {
			if (f.getName().startsWith(NEW) && System.currentTimeMillis() - f.lastModified() > DAY) delete(f);
			if (!f.isDirectory() || !f.getName().matches("[0-9a-f]{16}") || f.getName().equals(mine)) continue;
			File used = new File(bundles, f.getName() + USED);
			try (RandomAccessFile r = new RandomAccessFile(used, "rw"); FileLock lock = r.getChannel().tryLock()) {
				if (lock != null) delete(f);
			} catch (IOException | RuntimeException e) {
				// the next start tries again
			}
			if (!f.exists()) used.delete();
		}
	}

	private static void delete(File f) {
		File[] in = f.listFiles();
		if (in != null) for (File c : in) delete(c);
		f.delete();
	}
}
