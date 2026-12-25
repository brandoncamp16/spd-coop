package spdcoop.loader;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import net.fabricmc.api.EnvType;
import net.fabricmc.loader.impl.launch.knot.Knot;
import net.fabricmc.loader.impl.util.SystemProperties;

/** Finds the player's own copy of the game, then hands over to Fabric Loader. */
public final class Main {
	private Main() {}

	public static void main(String[] args) {
		String game = null;
		List<String> rest = new ArrayList<>();
		for (int i = 0; i < args.length; i++) {
			if (args[i].equals("--game") && i + 1 < args.length) game = args[++i];
			else if (args[i].equals("--headless") && i + 1 < args.length) SpdGameProvider.entrypoint = args[++i];
			else rest.add(args[i]);
		}
		boolean headless = SpdGameProvider.entrypoint != null;
		Path dir = Path.of("").toAbsolutePath();
		// Mods read this to tell a server or a test from a player's window.
		System.setProperty("spdcoop.headless", Boolean.toString(headless));
		// The first player's window keeps the log of the others on this computer.
		if (!headless && System.getProperty("spdcoop.split") == null) keepLog(dir.resolve("logs").resolve("latest.log"));
		try {
			SpdGameProvider.game = GameLocator.locate(game, dir, !headless);
		} catch (GameLocator.NotFound e) {
			System.err.println(e.getMessage());
			if (!headless) GameLocator.showError(e.getMessage());
			System.exit(2);
		}
		// The mods that came with the release are beside the libraries, and those of others in the folder the game runs in.
		List<Requirements.Mod> mods = new ArrayList<>(Requirements.read(dir.resolve("mods")));
		Path bundled = bundled(dir);
		if (bundled != null) {
			mods.addAll(Requirements.read(bundled));
			System.setProperty(SystemProperties.ADD_MODS, bundled.toString());
		}
		List<Requirements.Off> off = Requirements.apply(mods, ModChoice.start(mods, dir).out());
		if (Requirements.baseless(off)) {
			System.err.println(Requirements.explain(off));
			if (!headless) GameLocator.showError(Requirements.explain(off));
			System.exit(2);
		}
		// "Host game" starts a second process on the same jar.
		System.setProperty("spdcoop.game", SpdGameProvider.game.jar().toAbsolutePath().toString());
		// There is no separate "server" build of this game, so everything runs as the client side.
		Knot.launch(rest.toArray(String[]::new), EnvType.CLIENT);
	}

	/** The folder "mods" next to the one that this class is from, unless Fabric looks there anyway. */
	private static Path bundled(Path dir) {
		try {
			Path mods = Path.of(Main.class.getProtectionDomain().getCodeSource().getLocation().toURI()).resolveSibling("../mods").normalize();
			return java.nio.file.Files.isDirectory(mods) && !mods.equals(dir.resolve("mods")) ? mods : null;
		} catch (java.net.URISyntaxException | RuntimeException e) {
			return null;
		}
	}

	/**
	 * The packaged game runs without a console, so its output (including any crash) would be lost.
	 * Copy everything it prints to a file next to start.bat, for bug reports.
	 */
	private static void keepLog(Path file) {
		try {
			java.nio.file.Files.createDirectories(file.getParent());
			java.io.OutputStream log = new java.io.BufferedOutputStream(java.nio.file.Files.newOutputStream(file));
			System.setOut(new java.io.PrintStream(new Tee(System.out, log), true, java.nio.charset.StandardCharsets.UTF_8));
			System.setErr(new java.io.PrintStream(new Tee(System.err, log), true, java.nio.charset.StandardCharsets.UTF_8));
		} catch (java.io.IOException e) {
			System.err.println("Could not open " + file + ": " + e);
		}
	}

	/** Writes to the console and the log file; flushes so a crash still leaves a complete file. */
	private static final class Tee extends java.io.OutputStream {
		private final java.io.OutputStream a, b;

		Tee(java.io.OutputStream a, java.io.OutputStream b) { this.a = a; this.b = b; }

		@Override public void write(int x) throws java.io.IOException { a.write(x); synchronized (b) { b.write(x); } }
		@Override public void write(byte[] d, int o, int n) throws java.io.IOException { a.write(d, o, n); synchronized (b) { b.write(d, o, n); } }
		@Override public void flush() throws java.io.IOException { a.flush(); synchronized (b) { b.flush(); } }
	}
}
