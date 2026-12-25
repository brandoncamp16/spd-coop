package spdcoop.loader;

import java.awt.GraphicsEnvironment;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.DirectoryIteratorException;
import java.nio.file.DirectoryStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.DigestInputStream;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.ArrayList;
import java.util.HexFormat;
import java.util.List;
import java.util.Locale;
import java.util.Properties;
import javax.swing.JFileChooser;
import javax.swing.JOptionPane;

/** Locates the original game's jar and checks that it is a version the mods were written for. */
final class GameLocator {
	record Game(Path jar, String version) {}

	static final class NotFound extends Exception {
		private static final long serialVersionUID = 1L;
		/** The player closed the window, and knows that. */
		final boolean nothingChosen;

		NotFound(String message) { this(message, false); }

		NotFound(String message, boolean nothingChosen) {
			super(message);
			this.nothingChosen = nothingChosen;
		}
	}

	static final String CONFIG = "config/game-path.txt";
	/** The game's jar is a good deal larger than any of ours. Smaller ones are not worth reading. */
	private static final long LEAST = 30_000_000;

	private static final String MAC_APP = "Shattered Pixel Dungeon.app";

	private GameLocator() {}

	static Game locate(String argument, Path dir, boolean mayAsk) throws NotFound {
		if (argument != null) return check(Path.of(argument));
		Path config = dir.resolve(CONFIG);
		if (Files.isRegularFile(config)) {
			try {
				return check(Path.of(Files.readString(config).trim()));
			} catch (NotFound | IOException | RuntimeException e) {
				if (!mayAsk) throw new NotFound("The saved game location no longer works: " + e.getMessage());
			}
		}
		if (!mayAsk || GraphicsEnvironment.isHeadless())
			throw new NotFound("Start with --game <path to your copy of the game>.");
		Game chosen = ask();
		remember(chosen, dir);
		return chosen;
	}

	static void remember(Game game, Path dir) {
		Path config = dir.resolve(CONFIG);
		try {
			Files.createDirectories(config.getParent());
			Files.writeString(config, game.jar().toString());
		} catch (IOException e) {
			System.err.println("Could not remember the game location: " + e);
		}
	}

	/** Where the game was the last time, or null if it is not there any more. */
	static Game remembered(Path dir) {
		try {
			return check(Path.of(Files.readString(dir.resolve(CONFIG)).strip()));
		} catch (NotFound | IOException | RuntimeException e) {
			return null;
		}
	}

	/** Looks for the game in a folder: its jar, or one of the official downloads, unpacked. Null if there is none that works. */
	static Game beside(Path folder) {
		if (folder == null) return null;
		List<Path> all = new ArrayList<>();
		try (DirectoryStream<Path> s = Files.newDirectoryStream(folder)) {
			for (Path p : s) {
				if (Files.isDirectory(p)) {
					Path jar = findJar(p);
					if (jar != null) all.add(jar);
				} else if (p.toString().toLowerCase(Locale.ROOT).endsWith(".jar") && Files.size(p) >= LEAST) {
					all.add(p);
				}
			}
		} catch (IOException | DirectoryIteratorException e) {
			return null;
		}
		all.sort(null);
		for (Path jar : all) try {
			return check(jar);
		} catch (NotFound e) {
			System.out.println(e.getMessage());
		}
		return null;
	}

	/** Accepts the standalone jar, or the folder of an official desktop download, on a Mac also the app itself. */
	static Game check(Path path) throws NotFound {
		Path jar = findJar(path);
		if (jar == null) throw new NotFound("No game jar found at " + path);
		String hash;
		try {
			hash = sha256(jar);
		} catch (IOException e) {
			throw new NotFound("Could not read " + jar + ": " + e.getMessage());
		}
		Properties known = supported();
		String version = known.getProperty(hash);
		if (version == null) {
			throw new NotFound("This copy of the game is not supported: " + jar
					+ "\nSupported: official GitHub release " + versions()
					+ "\nIts SHA-256 is " + hash);
		}
		return new Game(jar.toAbsolutePath().normalize(), version);
	}

	private static Path findJar(Path path) {
		if (Files.isRegularFile(path)) return path;
		for (Path dir : new Path[] {path.resolve("app"), path.resolve("lib/app"), path.resolve("Contents/app"), path.resolve(MAC_APP).resolve("Contents/app"), path}) {
			if (!Files.isDirectory(dir)) continue;
			try (DirectoryStream<Path> s = Files.newDirectoryStream(dir, "desktop-*.jar")) {
				for (Path p : s) return p;
			} catch (IOException e) {
				return null;
			}
		}
		return null;
	}

	/** Which versions of the game work. */
	static String versions() { return String.join(", ", new java.util.TreeSet<>(supported().values().stream().map(Object::toString).toList())); }

	static Properties supported() {
		Properties p = new Properties();
		try (InputStream in = GameLocator.class.getResourceAsStream("/supported-games.properties")) {
			p.load(in);
		} catch (IOException e) {
			throw new IllegalStateException(e);
		}
		return p;
	}

	static String sha256(Path file) throws IOException {
		try {
			MessageDigest md = MessageDigest.getInstance("SHA-256");
			try (InputStream in = new DigestInputStream(Files.newInputStream(file), md)) {
				in.transferTo(java.io.OutputStream.nullOutputStream());
			}
			return HexFormat.of().formatHex(md.digest());
		} catch (NoSuchAlgorithmException e) {
			throw new IllegalStateException(e);
		}
	}

	private static Game ask() throws NotFound { return ask(null); }

	static Game ask(java.awt.Component over) throws NotFound {
		JFileChooser chooser = new JFileChooser();
		chooser.setDialogTitle("Choose your game folder or desktop jar");
		chooser.setFileSelectionMode(JFileChooser.FILES_AND_DIRECTORIES);
		if (chooser.showOpenDialog(over) != JFileChooser.APPROVE_OPTION) throw new NotFound("No game was chosen.", true);
		return check(chooser.getSelectedFile().toPath());
	}

	static void showError(String message) {
		if (!GraphicsEnvironment.isHeadless())
			JOptionPane.showMessageDialog(null, message, "spd-coop", JOptionPane.ERROR_MESSAGE);
	}
}
