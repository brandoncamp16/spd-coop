package spdcoop.server;

import com.shatteredpixel.shatteredpixeldungeon.utils.DungeonSeed;
import java.io.BufferedReader;
import java.io.FileDescriptor;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.PrintStream;
import java.net.InetAddress;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import spdcoop.api.Difficulty;
import spdcoop.realtime.Settings;
import spdcoop.server.headless.Stage;
import spdcoop.server.practice.Director;
import spdcoop.server.practice.StageLevel;

/**
 * Starts one game with no window. The loader runs it through {@code --headless}, which is what
 * empties the drawing code. The password comes from the environment, so that it never shows in
 * the system's process list. A dedicated server starts one of these for each of its games.
 */
public final class ServerMain {
	/** Printed with the port once players can connect. */
	public static final String READY = "SPDCOOP SERVER READY ";
	/** What a window that hosts writes to its server when the player picks another difficulty, before its name. */
	public static final String DIFFICULTY = "DIFFICULTY ";
	private static final String FAILED = "Could not open port ";
	public static final String PASSWORD = "SPDCOOP_PASSWORD";
	/** What the game is called in the list of games. Without it the game is private. */
	public static final String ROOM = "SPDCOOP_ROOM";
	/** Who hosts: the {@link GameServer#fingerprint} of the player whose window started this. */
	public static final String HOST = "SPDCOOP_HOST";
	/** What that player is called, for a run they have played alone so far. */
	public static final String NAME = "SPDCOOP_NAME";
	public static final int DEFAULT_PORT = 25570;
	/** Before every line that is meant for whoever runs the server, and not for the log. */
	private static final String SAYS = "SPDCOOP SAYS ";
	/** How long the last save may take when the computer or the player wants this to end. */
	private static final int END_SECONDS = 10;

	private ServerMain() {}

	public static void main(String[] args) {
		int port = Integer.getInteger("spdcoop.port", DEFAULT_PORT);
		// With bots that show how to play together, for one player on this computer, and nothing is kept.
		boolean practice = Boolean.getBoolean("spdcoop.practice");
		// Only this computer can connect unless the player asked to be reachable.
		boolean open = !practice && Boolean.getBoolean("spdcoop.open");
		StageLevel.only = practice;
		Stage.boot();
		if (!practice) Rules.use(Rules.parse(System.getProperty(Rules.PROPERTY)));
		if ("EASY".equals(System.getProperty("spdcoop.difficulty"))) Settings.chooseDifficulty(Difficulty.EASY);
		try {
			GameServer server = new GameServer(port, open ? null : InetAddress.getLoopbackAddress(),
					System.getenv(PASSWORD), Long.getLong("spdcoop.seed", DungeonSeed.randomSeed()),
					practice ? null : Path.of(System.getProperty("spdcoop.save", "saves/multiplayer.dat")), !Boolean.getBoolean("spdcoop.new"), solo());
			String room = System.getenv(ROOM);
			server.list(room == null ? "" : room, ports(System.getProperty("spdcoop.beside", "")));
			server.limit(Integer.getInteger("spdcoop.players", Lobby.MAX_PLAYERS));
			boolean console = Boolean.getBoolean("spdcoop.console");
			if (console) {
				PrintStream out = new PrintStream(new FileOutputStream(FileDescriptor.out), true, StandardCharsets.UTF_8);
				server.console(Path.of(System.getProperty("spdcoop.bans", "bans.txt")), Path.of(System.getProperty("spdcoop.ops", "ops.txt")), line -> out.println(SAYS + line));
			}
			String host = System.getenv(HOST);
			if (!console && host != null) server.host(host);
			Director director = practice ? new Director(server, System.getenv(PASSWORD), System.out::println) : null;
			if (practice) {
				server.limit(3);
				server.after(director::beat);
			}
			if (console || Boolean.getBoolean("spdcoop.child")) listen(server, console, director);
			CountDownLatch saved = new CountDownLatch(1);
			Runtime.getRuntime().addShutdownHook(new Thread(() -> {
				server.stop();
				try {
					saved.await(END_SECONDS, TimeUnit.SECONDS);
				} catch (InterruptedException e) {
					// then it ends without
				}
			}, "last-save"));
			System.out.println(READY + server.port());
			try {
				server.run();
			} finally {
				saved.countDown();
			}
			System.exit(0);
		} catch (IOException e) {
			boolean save = e.getMessage() != null && e.getMessage().startsWith("The saved game");
			if (e.getCause() != null) e.getCause().printStackTrace(); // for the log: what the player reads does not say why
			System.err.println(save ? e.getMessage() : FAILED + port + ": " + e.getMessage());
			System.exit(3);
		}
	}

	/** The run that the hosting player has played alone so far, if that is what others join. */
	private static SoloRun solo() {
		String folder = System.getProperty("spdcoop.solo");
		return folder == null ? null : new SoloRun(Path.of(folder), System.getenv(NAME), System.getenv(HOST));
	}

	private static int[] ports(String list) {
		return Arrays.stream(list.split(",")).filter(s -> !s.isBlank()).mapToInt(s -> Integer.parseInt(s.trim())).toArray();
	}

	/** Whoever started this process holds its input open; when that ends, so does the game. */
	private static void listen(GameServer server, boolean console, Director director) {
		Thread t = new Thread(() -> {
			try (BufferedReader in = new BufferedReader(new InputStreamReader(System.in, StandardCharsets.UTF_8))) {
				for (String line; (line = in.readLine()) != null; ) {
					if (console) server.command(line);
					else if (director != null && line.startsWith(Director.SCENE)) director.scene(line.substring(Director.SCENE.length()).trim());
					else if (line.startsWith(DIFFICULTY)) server.difficulty(Difficulty.valueOf(line.substring(DIFFICULTY.length())));
				}
			} catch (IOException e) {
				// the same as the end of the input
			}
			server.stop();
		}, "parent-watch");
		t.setDaemon(true);
		t.start();
	}
}
