package spdcoop.loader;

import java.io.BufferedReader;
import java.io.File;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.PrintWriter;
import java.nio.charset.Charset;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.TimeUnit;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/**
 * A server without a player: reads {@code server.txt}, runs each game in a process of its own, because the
 * game's rules can only hold one run at a time, and passes on what is typed. It ends with the last game.
 */
public final class Dedicated {
	private static final String READY = "SPDCOOP SERVER READY ", SAYS = "SPDCOOP SAYS ", HELP_ROOMS = "With several games, a command goes to all of them, or to one with its number in front: 2 kick bob";
	private static final int END_SECONDS = 20;

	private record Running(int number, Process process, PrintWriter in, Thread reader) {}

	private static List<Running> games = List.of();

	private Dedicated() {}

	public static void main(String[] args) throws IOException, InterruptedException {
		Path dir = Path.of("").toAbsolutePath(), file = dir.resolve("server.txt");
		if (!Files.exists(file)) {
			Files.writeString(file, ServerConfig.FIRST.replace("\n", System.lineSeparator()));
			System.out.println("Made " + file + ". Change it and start again for other computers to join.");
		}
		ServerConfig config;
		String game;
		try {
			config = ServerConfig.parse(Files.readString(file));
			String given = args.length > 1 && args[0].equals("--game") ? args[1] : config.game().isEmpty() ? null : config.game();
			game = GameLocator.locate(given, dir, true).jar().toString();
		} catch (IllegalArgumentException | GameLocator.NotFound e) {
			System.err.println(e.getMessage());
			System.exit(2);
			return;
		}
		Files.createDirectories(dir.resolve("logs"));
		System.out.println(config.open() ? "Other computers can join." : "Only this computer can join. Say \"open = yes\" in server.txt to change that.");
		for (ServerConfig.Room r : config.rooms())
			if (config.open() && r.password().isEmpty()) System.out.println("Port " + r.port() + " has no password: anyone who can reach this computer can join.");
		List<Running> all = new ArrayList<>();
		for (int i = 0; i < config.rooms().size(); i++) all.add(start(config, i, game));
		games = List.copyOf(all);
		Runtime.getRuntime().addShutdownHook(new Thread(Dedicated::end, "end-games"));
		Thread t = new Thread(Dedicated::type, "console");
		t.setDaemon(true);
		t.start();
		int worst = 0;
		for (Running g : games) {
			worst = Math.max(worst, g.process.waitFor());
			g.reader.join(2000);
		}
		System.out.println("Stopped.");
		System.exit(worst);
	}

	private static Running start(ServerConfig config, int i, String game) throws IOException {
		ServerConfig.Room r = config.rooms().get(i);
		int number = i + 1;
		String java = Path.of(System.getProperty("java.home"), "bin", File.separatorChar == '\\' ? "java.exe" : "java").toString();
		String classPath = Stream.of(System.getProperty("java.class.path").split(File.pathSeparator)).map(p -> Path.of(p).toAbsolutePath().toString()).collect(Collectors.joining(File.pathSeparator));
		String beside = config.rooms().stream().filter(o -> o != r).map(o -> "" + o.port()).collect(Collectors.joining(","));
		ProcessBuilder b = new ProcessBuilder(java, "-Xmx512m", "-Dspdcoop.port=" + r.port(), "-Dspdcoop.open=" + config.open(), "-Dspdcoop.console=true",
				"-Dspdcoop.players=" + r.players(), "-Dspdcoop.difficulty=" + (r.easy() ? "EASY" : "NORMAL"), "-Dspdcoop.beside=" + beside, "-Dspdcoop.rules=" + r.rules(),
				"-Dspdcoop.saves=saves/game-" + number, "-Dspdcoop.save=saves/game-" + number + "/multiplayer.dat",
				"-cp", classPath, "spdcoop.loader.Main", "--game", game, "--headless", "spdcoop.server.ServerMain");
		b.environment().put("SPDCOOP_PASSWORD", r.password());
		b.environment().put("SPDCOOP_ROOM", r.name());
		b.redirectErrorStream(true);
		Process p = b.start();
		String who = config.rooms().size() == 1 ? "" : "[" + number + "] ";
		Thread t = new Thread(() -> read(p, number, who), "game-" + number);
		t.start();
		return new Running(number, p, new PrintWriter(p.outputWriter(StandardCharsets.UTF_8), true), t);
	}

	/** Everything goes to the game's log, and what matters to the console. */
	private static void read(Process p, int number, String who) {
		boolean ready = false;
		try (BufferedReader in = p.inputReader(StandardCharsets.UTF_8);
				PrintWriter log = new PrintWriter(Files.newBufferedWriter(Path.of("logs", "server-" + number + ".log")), true)) {
			for (String line; (line = in.readLine()) != null; ) {
				log.println(line);
				if (line.startsWith(READY)) {
					ready = true;
					System.out.println(who + "Ready on port " + line.substring(READY.length()).trim() + ". Type help for the commands.");
				} else if (line.startsWith(SAYS)) {
					System.out.println(who + line.substring(SAYS.length()));
				} else if (line.startsWith("Could not open port") || line.startsWith("The saved game")) {
					System.out.println(who + line);
				}
			}
		} catch (IOException e) {
			// the process ended
		}
		try {
			int code = p.waitFor();
			if (code != 0 || !ready) System.out.println(who + "This game ended by itself. See logs/server-" + number + ".log");
		} catch (InterruptedException e) {
			// nobody left to tell
		}
	}

	private static void type() {
		try (BufferedReader in = new BufferedReader(new InputStreamReader(System.in, Charset.forName(System.getProperty("native.encoding", "UTF-8"))))) {
			for (String line; (line = in.readLine()) != null; ) {
				line = line.strip();
				if (line.isEmpty()) continue;
				String[] words = line.split("\\s+", 2);
				boolean one = words[0].matches("\\d{1,3}");
				int number = one ? Integer.parseInt(words[0]) : 0;
				String command = !one ? line : words.length > 1 ? words[1] : "list";
				if (one && games.stream().noneMatch(g -> g.number == number)) System.out.println("There is no game " + number + ".");
				for (Running g : games) if ((!one || g.number == number) && g.process.isAlive()) g.in.println(command);
				if (games.size() > 1 && command.equals("help")) System.out.println(HELP_ROOMS);
			}
		} catch (IOException e) {
			// the same as the end of the input
		}
		// Nothing to type in, as when it runs as a service: the games go on until this process is ended.
	}

	/** Closing their input asks the games to save and end. */
	private static void end() {
		for (Running g : games) g.in.close();
		long until = System.nanoTime() + TimeUnit.SECONDS.toNanos(END_SECONDS);
		try {
			for (Running g : games) if (!g.process.waitFor(Math.max(0, until - System.nanoTime()), TimeUnit.NANOSECONDS)) g.process.destroy();
		} catch (InterruptedException e) {
			// the games see that their input has ended
		}
	}
}
