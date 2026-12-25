package spdcoop.launcher;

import java.io.File;
import java.io.FileInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Properties;

/** The Javas on this computer, by the files they come with. None of them is started to find out. */
final class Javas {
	private Javas() {}

	/** 8 for "1.8.0_432", 17 for "17.0.13", 0 if it is not a version. */
	static int major(String version) {
		if (version == null) return 0;
		String[] parts = version.replace("\"", "").trim().split("[^0-9]+");
		if (parts.length == 0) return 0;
		try {
			int first = Integer.parseInt(parts[0]);
			return first == 1 && parts.length > 1 ? Integer.parseInt(parts[1]) : first;
		} catch (NumberFormatException e) {
			return 0;
		}
	}

	/** The program of the oldest one that is new enough, which is what the mods are tested with most. Null if there is none. */
	static File find(int needed) {
		List<File> places = new ArrayList<File>();
		String home = System.getenv("JAVA_HOME"), user = System.getProperty("user.home");
		if (home != null) places.add(new File(home));
		for (String variable : new String[] {"ProgramFiles", "ProgramW6432", "LOCALAPPDATA"}) {
			String folder = System.getenv(variable);
			if (folder == null) continue;
			for (String maker : new String[] {"Eclipse Adoptium", "Java", "Microsoft", "Zulu", "BellSoft", "Amazon Corretto", "Programs/Eclipse Adoptium"}) inside(new File(folder, maker), places);
		}
		inside(new File("/Library/Java/JavaVirtualMachines"), places);
		inside(new File(user, "Library/Java/JavaVirtualMachines"), places);
		inside(new File("/opt/homebrew/opt"), places);
		inside(new File("/usr/local/opt"), places);
		inside(new File("/usr/lib/jvm"), places);
		return best(places, needed);
	}

	private static void inside(File folder, List<File> to) {
		File[] all = folder.listFiles();
		if (all != null) to.addAll(Arrays.asList(all));
	}

	static File best(List<File> places, int needed) {
		File best = null;
		int version = Integer.MAX_VALUE;
		for (File place : places) {
			for (File home : new File[] {place, new File(place, "Contents/Home"), new File(place, "libexec/openjdk.jdk/Contents/Home")}) {
				int v = major(release(home));
				File java = program(home);
				if (v < needed || v >= version || java == null) continue;
				best = java;
				version = v;
			}
		}
		return best;
	}

	private static String release(File home) {
		Properties p = new Properties();
		try (InputStream in = new FileInputStream(new File(home, "release"))) {
			p.load(in);
		} catch (IOException | IllegalArgumentException e) {
			return null;
		}
		return p.getProperty("JAVA_VERSION");
	}

	/** The one that opens no black window, where there are two. */
	private static File program(File home) {
		for (String name : new String[] {"bin/javaw.exe", "bin/java"}) {
			File f = new File(home, name);
			if (f.isFile()) return f;
		}
		return null;
	}
}
