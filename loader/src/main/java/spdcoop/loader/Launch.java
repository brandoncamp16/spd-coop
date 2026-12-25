package spdcoop.loader;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import javax.swing.SwingUtilities;
import javax.swing.UIManager;

/**
 * What the release jar runs once it is unpacked: asks what there is to ask, and then starts the game in a process of its own.
 * It has to be another one, because a Mac shows the game only from a program's first thread, and Java's windows only without that.
 */
public final class Launch {
	/** For tests: nothing is asked, and the rest of the arguments goes to {@link Main}. */
	private static final String QUIET = "--quiet";
	private static final long SHIFT_MILLIS = 1000, WINDOW_SECONDS = 3;
	private static final String LOG = "logs/start.log";

	private Launch() {}

	/** {@code args}: the folder to run in, the folder with lib and mods, the folder the release jar is in, and then the player's own. */
	public static void main(String[] args) throws Exception {
		Path home = Path.of(args[0]), files = Path.of(args[1]), beside = Path.of(args[2]);
		List<String> rest = new ArrayList<>(List.of(args).subList(3, args.length));
		boolean quiet = rest.remove(QUIET);
		for (String d : List.of("config", "logs", "mods")) Files.createDirectories(home.resolve(d));

		StartWindow window = null;
		if (!quiet) {
			System.setProperty("apple.awt.UIElement", "true"); // the game has the only icon in a Mac's Dock
			UIManager.setLookAndFeel(UIManager.getSystemLookAndFeelClassName());
			CompletableFuture<StartWindow> w = new CompletableFuture<>();
			SwingUtilities.invokeLater(() -> w.complete(new StartWindow()));
			window = w.join();
		}
		CompletableFuture<Boolean> shift = quiet ? CompletableFuture.completedFuture(false) : watch(window);

		GameLocator.Game game = GameLocator.remembered(home);
		if (game == null) game = GameLocator.beside(beside);
		boolean first = !Files.exists(home.resolve(ModChoice.FILE));
		if (!quiet && (first || game == null || shift.join())) {
			window.close();
			window = null;
			List<Requirements.Mod> mods = new ArrayList<>(Requirements.read(home.resolve("mods")));
			mods.addAll(Requirements.read(files.resolve("mods")));
			game = Picker.ask(game, new ModChoice(mods, home.resolve(ModChoice.FILE), ModChoice.read(home.resolve(ModChoice.FILE))), home.resolve("mods"));
			if (game == null) System.exit(0); // closed
		}
		if (game == null) {
			System.err.println("No game found in " + beside);
			System.exit(2);
		}
		GameLocator.remember(game, home);

		int code;
		do {
			Process p = start(home, files, game, rest, quiet);
			if (window != null) {
				window.starting();
				p.waitFor(WINDOW_SECONDS, TimeUnit.SECONDS);
				window.close();
				window = null;
			}
			code = p.waitFor();
		} while (code == ModChoice.AGAIN);
		if (code != 0 && !quiet) GameLocator.showError("The game ended with an error.\nWhat happened is in " + home.resolve("logs"));
		System.exit(code);
	}

	private static CompletableFuture<Boolean> watch(StartWindow window) {
		return CompletableFuture.supplyAsync(() -> {
			long end = System.nanoTime() + TimeUnit.MILLISECONDS.toNanos(SHIFT_MILLIS);
			while (System.nanoTime() < end) {
				if (Shift.held() || window.heardShift()) return true;
				try {
					Thread.sleep(20);
				} catch (InterruptedException e) {
					return false;
				}
			}
			return false;
		});
	}

	private static Process start(Path home, Path files, GameLocator.Game game, List<String> rest, boolean quiet) throws IOException {
		ProcessBuilder b = new ProcessBuilder(command(files, game.jar(), rest)).directory(home.toFile());
		if (quiet) b.inheritIO();
		else b.redirectErrorStream(true).redirectOutput(home.resolve(LOG).toFile());
		return b.start();
	}

	private static List<String> command(Path files, Path game, List<String> rest) throws IOException {
		List<String> c = new ArrayList<>(Child.java(!rest.contains("--headless"), true));
		// What somebody sets for the release is meant for the game.
		for (String name : System.getProperties().stringPropertyNames())
			if (name.startsWith("spdcoop.") && !name.equals("spdcoop.home")) c.add("-D" + name + "=" + System.getProperty(name));
		c.add("-D" + ModChoice.RESTARTS + "=true");
		c.add("-cp");
		try (Stream<Path> lib = Files.list(files.resolve("lib"))) {
			c.add(lib.map(Path::toString).filter(p -> p.endsWith(".jar")).sorted().collect(Collectors.joining(java.io.File.pathSeparator)));
		}
		c.addAll(List.of(Main.class.getName(), "--game", game.toString()));
		c.addAll(rest);
		return c;
	}
}
