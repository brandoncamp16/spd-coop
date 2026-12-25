package spdcoop.splitscreen;

import com.badlogic.gdx.Gdx;
import com.shatteredpixel.shatteredpixeldungeon.actors.hero.HeroClass;
import com.shatteredpixel.shatteredpixeldungeon.scenes.TitleScene;
import com.shatteredpixel.shatteredpixeldungeon.ui.Window;
import com.watabou.input.ControllerHandler;
import com.watabou.noosa.Game;
import com.watabou.noosa.Gizmo;
import com.watabou.noosa.audio.Music;
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import org.lwjgl.openal.AL10;
import spdcoop.api.LocalPads;
import spdcoop.client.NetGame;
import spdcoop.client.mixin.MembersAccess;

/** The window of a second, third or fourth player on this computer: goes straight into the game, and closes when its player leaves it. */
public final class Guest {
	private static final CountDownLatch JOIN = new CountDownLatch(1);
	private static volatile int port;
	private static volatile LocalPads.Pad pad;
	private static volatile boolean front = true;
	private static volatile Panes.Pane pane;
	/** The number of the window that this one is to be a part of. Written before {@link #pane}. */
	private static volatile long inside;
	private static String name = told(Splitscreen.NAME);
	private static HeroClass hero;
	/** Shown after the controller's player was turned away, to try again. */
	private static boolean again;
	private static boolean focused, listening, begun;
	private static boolean silent;

	private Guest() {}

	private static String told(String what) {
		String s = System.getenv(what);
		return s == null ? "" : s;
	}

	public static String name() { return name; }
	static void name(String to) { name = to; }
	static void hero(HeroClass to) { hero = to; }

	/** This player came while the game was on, and says who they are only now. */
	public static boolean chooses() { return Splitscreen.guest() && !told(Splitscreen.CHOOSE).isEmpty(); }

	/** Whom they can go on as. */
	private static volatile List<People.Person> people = List.of();
	static List<People.Person> people() { return people; }

	/** See {@link spdcoop.client.Identity}. */
	public static String shared() { return told(Splitscreen.SECRET); }

	/** They have said it. */
	static void chosen() { tell(Splitscreen.ME + hero().name() + " " + name); }

	/** The host did not let them in. */
	public static void refused() { again = chooses(); }

	public static String password() { return told(Splitscreen.PASSWORD); }
	public static HeroClass hero() { return hero == null ? hero = HeroClass.valueOf(told(Splitscreen.HERO)) : hero; }
	public static String host() { return told(Splitscreen.HOST); }

	/** The window that goes into the first player's game. */
	static Window connecting() { return NetGame.guest(host(), Guest::first, name, password(), hero()); }

	/** Before the game looks for controllers. */
	public static void prepare() {
		if (listening) return;
		listening = true;
		LocalPads.handed = () -> pad;
		LocalPads.front = () -> front;
		LocalPads.shake = (id, strength, ms) -> tell(Splitscreen.SHAKE + strength + " " + ms);
		Thread t = new Thread(Guest::listen, "split-input");
		t.setDaemon(true);
		t.start();
	}

	private static void listen() {
		try (BufferedReader in = new BufferedReader(new InputStreamReader(System.in, StandardCharsets.UTF_8))) {
			for (String line; (line = in.readLine()) != null; ) {
				if (line.startsWith(Splitscreen.JOIN)) {
					port = Integer.parseInt(line.substring(Splitscreen.JOIN.length()));
					JOIN.countDown();
				}
				else if (line.startsWith(Splitscreen.PAD)) pad = PadLine.read(line.substring(Splitscreen.PAD.length()));
				else if (line.startsWith(Splitscreen.PANE)) {
					String[] p = line.substring(Splitscreen.PANE.length()).split(" ", 2);
					inside = Long.parseLong(p[0]);
					pane = Panes.Pane.read(p[1]);
				}
				else if (line.startsWith(Splitscreen.WHO)) {
					String all = line.substring(Splitscreen.WHO.length());
					people = all.isEmpty() ? List.of() : Arrays.stream(all.split(Splitscreen.NEXT)).map(People.Person::read).toList();
				} else if (line.startsWith(Splitscreen.FRONT)) front = line.endsWith("1");
			}
		} catch (IOException | RuntimeException e) {
			e.printStackTrace();
		}
		// The first player's window has closed, or wants this one gone. Settings are written as they change, so nothing is lost.
		Runtime.getRuntime().halt(0);
	}

	/** Blocks until the first player is in the lobby, and says where that is. */
	private static int first() throws IOException {
		try {
			JOIN.await();
			return port;
		} catch (InterruptedException e) {
			throw new IOException("Cancelled");
		}
	}

	/** This window's game plays a sound, which the first window does for it. */
	public static void sound(Object id, float left, float right, float pitch) {
		if (id instanceof String s) tell(Splitscreen.SOUND + left + " " + right + " " + pitch + " " + s);
	}

	private static void tell(String what) { System.out.println(Splitscreen.TOLD + what); }

	private static final int SETTLED = 5;
	static final int AGAIN = 30;
	private static int drawn;
	private static boolean here;
	private static Panes.Pane placed;
	private static LocalPads.Pad seen;

	/** Reads the messages for this window, where GLFW must not. False where it can. */
	public static boolean messages() {
		if (!Frame.possible()) return false;
		Win32.messages();
		return true;
	}

	/** Called on every frame. */
	public static void frame() {
		if (!here) tell(Splitscreen.HERE);
		here = true;
		if (pane != placed) {
			placed = pane;
			SplitWindow.in(inside);
			SplitWindow.place(placed);
		}
		if (placed != null && drawn < AGAIN && (++drawn == 3 || drawn == AGAIN)) SplitWindow.again();
		SplitWindow.front(front);
		if (SplitWindow.focused() != focused) tell(Splitscreen.FOCUS + ((focused = !focused) ? 1 : 0));
		// The player has nothing but the controller, so its buttons and frames show from the beginning.
		LocalPads.Pad now = pad;
		if (now != null && seen == null) ControllerHandler.controllerActive = true;
		seen = now;
		if (Music.INSTANCE.isEnabled()) Music.INSTANCE.enable(false);
		// Whatever does not go through sound() is not to be heard either.
		if (!silent) AL10.alListenerf(AL10.AL_GAIN, 0);
		silent = true;
		if (drawn < SETTLED || Game.switchingScene() || NetGame.active() || !(Game.scene() instanceof TitleScene t) || anyWindow(t)) return;
		if (begun && !again) Gdx.app.exit();
		else t.addToFront(chooses() ? new WndJoin() : connecting());
		begun = true;
		again = false;
	}

	private static boolean anyWindow(TitleScene t) {
		for (Gizmo g : ((MembersAccess) t).spdcoop$all()) if (g instanceof Window) return true;
		return false;
	}
}
