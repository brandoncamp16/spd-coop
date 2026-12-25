package spdcoop.loader;

import java.io.File;
import java.io.IOException;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/** How to start another process of the same game: one that hosts, or the window of a further player. */
public final class Child {
	private static final int ASKS_FOR_NATIVES = 24;

	private Child() {}

	/** The whole command, up to where {@link Main}'s other arguments go. {@code options} are for Java. */
	public static List<String> command(boolean window, List<String> options) throws IOException {
		String game = System.getProperty("spdcoop.game");
		if (game == null) throw new IOException("Cannot find the game's file");
		List<String> c = new ArrayList<>(java(window, false));
		// The same mods as here, even if the player has chosen others for the next start.
		c.add("-D" + ModChoice.PROPERTY + "=" + System.getProperty(ModChoice.PROPERTY, ""));
		c.addAll(options);
		String classPath = Stream.of(System.getProperty("java.class.path").split(File.pathSeparator))
				.map(p -> Path.of(p).toAbsolutePath().toString()).collect(Collectors.joining(File.pathSeparator));
		c.addAll(List.of("-cp", classPath, Main.class.getName(), "--game", game));
		return c;
	}

	/** This Java, with what it needs on this system. {@code quiet}: without a black window of its own, where there is such a thing. */
	static List<String> java(boolean window, boolean quiet) {
		String os = System.getProperty("os.name").toLowerCase(Locale.ROOT);
		List<String> c = new ArrayList<>();
		c.add(Path.of(System.getProperty("java.home"), "bin", !os.startsWith("windows") ? "java" : quiet ? "javaw.exe" : "java.exe").toString());
		if (window && os.startsWith("mac")) c.add("-XstartOnFirstThread"); // or a Mac shows no window
		if (Runtime.version().feature() >= ASKS_FOR_NATIVES) c.add("--enable-native-access=ALL-UNNAMED");
		return c;
	}
}
