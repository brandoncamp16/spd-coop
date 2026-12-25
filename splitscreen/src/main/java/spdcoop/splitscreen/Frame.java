package spdcoop.splitscreen;

import com.badlogic.gdx.Gdx;
import com.shatteredpixel.shatteredpixeldungeon.SPDSettings;
import java.util.function.Consumer;
import org.lwjgl.system.windows.RECT;
import org.lwjgl.system.windows.User32;
import org.lwjgl.system.windows.WINDOWPLACEMENT;

/**
 * The one window that all players on this computer are in. It draws nothing itself: the first player's window and those of the
 * others are parts of it, so it is dragged, resized, minimised, switched to and closed as one. Drawing thread of the first
 * player only. It is kept for the next time, hidden.
 */
final class Frame {
	private static final int LEAST_WIDE = 720, LEAST_HIGH = 400;
	private static final int MOVED = 3, SIZED = 5, HAS_KEYBOARD = 7, CLOSE = 0x10, LIMITS = 0x24, COMMAND = 0x112, OTHER_SCREEN = 0x2E0;
	private static final int MENU_KEY = 0xF100, HIDE = 0, MAXIMIZE = 3, SHOW = 5, SHOW_BEHIND = 8;

	private static Frame only;

	private final long id, first;
	private Consumer<Panes.Pane> resized;
	/** Where it is while it neither fills the screen nor is maximised. */
	private Panes.Pane usual;
	/** Where the first player's own window was, and is again if nobody moves this one. */
	private Panes.Pane was, grown;
	private boolean full;
	/** How it was before it filled the screen. */
	private final WINDOWPLACEMENT before = WINDOWPLACEMENT.create();

	private Frame(long first) {
		this.first = first;
		String profile = System.getProperty("spdcoop.profile", "");
		id = Win32.create(profile.isEmpty() ? "spd-coop" : "spd-coop-" + profile, this::message);
		if (id == 0) throw new IllegalStateException("no window for the players to be in");
		Win32.icon(id, first);
	}

	private long message(long window, int what, long w, long l) {
		if (what == LIMITS) {
			Win32.least(l, LEAST_WIDE, LEAST_HIGH);
			return 0;
		}
		// Alt alone would open a menu that there is none of.
		if (what == COMMAND && (w & 0xFFF0) == MENU_KEY) return 0;
		if (resized != null) switch (what) {
			case CLOSE -> {
				Gdx.app.exit();
				return 0;
			}
			// Only the first player has a keyboard. Before their window is in here this would make it the active one, on which GLFW in another process crashes.
			case HAS_KEYBOARD -> {
				if (Win32.inside(first)) Win32.keyboard(first);
				return 0;
			}
			case SIZED, MOVED -> Win32.safely(() -> {
				if (User32.IsIconic(id)) return 0;
				if (!full && !maximized()) usual = Win32.placeOf(id);
				if (what == SIZED) resized.accept(inside());
				return 0;
			});
			case OTHER_SCREEN -> {
				RECT r = RECT.create(l);
				User32.SetWindowPos(id, 0, r.left(), r.top(), r.right() - r.left(), r.bottom() - r.top(), Win32.NO_ORDER | Win32.NO_FOCUS);
				return 0;
			}
			default -> { }
		}
		return User32.DefWindowProc(window, what, w, l);
	}

	/** Whether this computer can do it. Without it every player has a window without a frame beside the others. */
	static boolean possible() { return System.getProperty("os.name", "").startsWith("Windows") && !"1".equals(System.getenv("SPDCOOP_SPLIT_APART")); }

	/** Takes the place of the first player's window, which the caller then puts into it. */
	static Frame open(long first, Panes.Pane at, boolean maximized, Consumer<Panes.Pane> resized) {
		if (only == null) only = new Frame(first);
		Frame f = only;
		boolean front = Win32.front() == first;
		f.full = false;
		f.was = at;
		f.usual = Panes.roomy(at, SplitWindow.screenAt(at));
		Win32.placeInside(f.id, f.usual);
		f.grown = f.usual = Win32.placeOf(f.id);
		f.resized = resized;
		User32.ShowWindow(f.id, maximized ? MAXIMIZE : front ? SHOW : SHOW_BEHIND);
		f.look();
		if (front) Win32.toFront(f.id);
		return f;
	}

	/** For the next game, while it is still open from the last. */
	Panes.Pane again(Consumer<Panes.Pane> resized) {
		this.resized = resized;
		return inside();
	}

	/** Fills the screen, or not, as the player has chosen. */
	void look() {
		boolean want = SPDSettings.fullscreen();
		if (want == full) return;
		long style = User32.GetWindowLongPtr(id, Win32.STYLE);
		if (want) {
			before.length(WINDOWPLACEMENT.SIZEOF);
			User32.GetWindowPlacement(id, before);
			Panes.Pane screen = SplitWindow.screenAt(Win32.placeOf(id));
			full = true;
			User32.SetWindowLongPtr(id, Win32.STYLE, style & ~Win32.FRAMED | Win32.POPUP);
			User32.SetWindowPos(id, 0, screen.x(), screen.y(), screen.width(), screen.height(), Win32.NO_ORDER | Win32.FRAME_CHANGED);
		} else {
			full = false;
			User32.SetWindowLongPtr(id, Win32.STYLE, style & ~Win32.POPUP | Win32.FRAMED);
			User32.SetWindowPlacement(id, before);
			User32.SetWindowPos(id, 0, 0, 0, 0, 0, Win32.NO_SIZE | Win32.NO_MOVE | Win32.NO_ORDER | Win32.FRAME_CHANGED);
		}
	}

	/** The number by which a window of another process can become a part of it. */
	long id() { return id; }

	/** All of its inside. */
	Panes.Pane inside() {
		Panes.Pane p = Win32.placeOf(id);
		return new Panes.Pane(0, 0, Math.max(1, p.width()), Math.max(1, p.height()));
	}

	boolean maximized() { return User32.IsZoomed(id); }

	/** Where the first player's own window belongs afterwards. */
	Panes.Pane usual() { return usual.equals(grown) ? was : usual; }

	/** The first player's window is in it now, and must not stay the active one: see {@link Guest#messages}. */
	void taken() {
		Win32.active(id);
		if (front()) Win32.keyboard(first);
	}

	/** Whether the players look at it. */
	boolean front() { return Win32.front() == id; }

	void close() {
		resized = null;
		User32.ShowWindow(id, HIDE);
	}
}
