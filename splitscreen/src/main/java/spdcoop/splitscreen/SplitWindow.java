package spdcoop.splitscreen;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.backends.lwjgl3.Lwjgl3Graphics;
import com.shatteredpixel.shatteredpixeldungeon.SPDSettings;
import com.watabou.noosa.Game;
import com.watabou.utils.Point;
import java.util.function.Consumer;
import org.lwjgl.PointerBuffer;
import org.lwjgl.glfw.GLFW;
import org.lwjgl.glfw.GLFWNativeWin32;
import org.lwjgl.glfw.GLFWVidMode;

/**
 * Makes this window one part of a {@link Frame}, or of the screen where that is not possible, and an ordinary window again.
 * Drawing thread only, and never while input is being handled: moving a window brings new input, which a click under way cannot cope with.
 */
public final class SplitWindow {
	private static Panes.Pane pane;
	/** The number of the window that this one is a part of, or 0. */
	private static long in;
	/** The first player's only. */
	private static Frame frame;
	/** How the window was before. */
	private static Point size;
	private static boolean maximized;
	private static boolean front;

	private SplitWindow() {}

	/** While it is, what happens to the window is not remembered as it happens. */
	public static boolean active() { return pane != null; }

	private static long handle() { return ((Lwjgl3Graphics) Gdx.graphics).getWindow().getWindowHandle(); }

	/** Developer testing: where the players' window is, or their screen. It counts as looked at there. */
	private static Panes.Pane given() {
		String given = System.getenv("SPDCOOP_SPLIT_SCREEN");
		return given == null ? null : Panes.Pane.read(given);
	}

	/** Opens the window for all players, and says how much room there is to share out, now and whenever that changes. */
	static Panes.Pane open(Consumer<Panes.Pane> resized) {
		if (frame != null) return frame.again(resized);
		size = SPDSettings.windowResolution();
		maximized = SPDSettings.windowMaximized();
		if (!Frame.possible()) return given() != null ? given() : screenOf(handle());
		if (GLFW.glfwGetWindowMonitor(handle()) != 0) Gdx.graphics.setWindowedMode(size.x, size.y);
		Panes.Pane at = placeOf(handle());
		boolean large = GLFW.glfwGetWindowAttrib(handle(), GLFW.GLFW_MAXIMIZED) == GLFW.GLFW_TRUE;
		GLFW.glfwSetWindowSizeLimits(handle(), GLFW.GLFW_DONT_CARE, GLFW.GLFW_DONT_CARE, GLFW.GLFW_DONT_CARE, GLFW.GLFW_DONT_CARE);
		if (large) {
			GLFW.glfwRestoreWindow(handle());
			at = placeOf(handle());
		}
		if (given() != null) at = given();
		frame = Frame.open(GLFWNativeWin32.glfwGetWin32Window(handle()), at, large, resized);
		in = frame.id();
		place(frame.inside());
		frame.taken();
		return frame.inside();
	}

	/** For the other windows, to become a part of the same one. */
	static long in() { return in; }
	static void in(long id) { in = id; }

	/** Where the inside of a window is on the screen. */
	static Panes.Pane placeOf(long window) {
		int[] x = {0}, y = {0}, w = {0}, h = {0};
		GLFW.glfwGetWindowPos(window, x, y);
		GLFW.glfwGetWindowSize(window, w, h);
		return new Panes.Pane(x[0], y[0], w[0], h[0]);
	}

	/** All of the screen that a window is on. */
	static Panes.Pane screenOf(long window) {
		long on = GLFW.glfwGetWindowMonitor(window);
		if (on == 0) {
			return screenAt(placeOf(window));
		}
		return area(on);
	}

	/** All of the screen that has the middle of this. */
	static Panes.Pane screenAt(Panes.Pane at) {
		int midX = at.x() + at.width() / 2, midY = at.y() + at.height() / 2;
		PointerBuffer all = GLFW.glfwGetMonitors();
		for (int i = 0; all != null && i < all.limit(); i++) {
			Panes.Pane p = area(all.get(i));
			if (p != null && midX >= p.x() && midX < p.x() + p.width() && midY >= p.y() && midY < p.y() + p.height()) return p;
		}
		return area(GLFW.glfwGetPrimaryMonitor());
	}

	private static Panes.Pane area(long monitor) {
		int[] x = {0}, y = {0};
		GLFW.glfwGetMonitorPos(monitor, x, y);
		GLFWVidMode mode = GLFW.glfwGetVideoMode(monitor);
		return mode == null ? null : new Panes.Pane(x[0], y[0], mode.width(), mode.height());
	}

	/** Puts the window in its place, and shows it. */
	static void place(Panes.Pane p) {
		pane = p;
		if (in != 0) Win32.put(GLFWNativeWin32.glfwGetWin32Window(handle()), in, p);
		else apart();
	}

	/** Once it has drawn a few times in its place. */
	static void again() {
		if (in == 0) return;
		Win32.again(GLFWNativeWin32.glfwGetWin32Window(handle()));
		if (frame != null) frame.taken(); // a hidden window loses the keyboard
	}

	/** The settings say something about the window: fullscreen, or its size. That is for the window that all are in. */
	public static void apply() {
		Gdx.app.postRunnable(() -> {
			if (pane == null) return;
			if (frame != null) frame.look();
			else if (in == 0) apart();
		});
	}

	/** Without a window around them all, each covers its part of the screen. */
	private static void apart() {
		long w = handle();
		GLFW.glfwSetWindowSizeLimits(w, GLFW.GLFW_DONT_CARE, GLFW.GLFW_DONT_CARE, GLFW.GLFW_DONT_CARE, GLFW.GLFW_DONT_CARE);
		if (GLFW.glfwGetWindowAttrib(w, GLFW.GLFW_MAXIMIZED) == GLFW.GLFW_TRUE) GLFW.glfwRestoreWindow(w);
		GLFW.glfwSetWindowAttrib(w, GLFW.GLFW_DECORATED, GLFW.GLFW_FALSE);
		if (GLFW.glfwGetWindowMonitor(w) != 0) {
			GLFW.glfwSetWindowMonitor(w, 0, pane.x(), pane.y(), pane.width(), pane.height(), GLFW.GLFW_DONT_CARE);
		} else {
			GLFW.glfwSetWindowPos(w, pane.x(), pane.y());
			GLFW.glfwSetWindowSize(w, pane.width(), pane.height());
		}
		GLFW.glfwSetWindowAttrib(w, GLFW.GLFW_FLOATING, front ? GLFW.GLFW_TRUE : GLFW.GLFW_FALSE);
		// A hidden one must not take the keyboard away from whichever has it.
		GLFW.glfwSetWindowAttrib(w, GLFW.GLFW_FOCUS_ON_SHOW, GLFW.GLFW_FALSE);
		GLFW.glfwShowWindow(w);
	}

	/** Windows of their own are before everything else on the screen, the taskbar too, for as long as the players look at one of them. */
	static void front(boolean on) {
		if (front == on) return;
		front = on;
		if (pane != null && in == 0) GLFW.glfwSetWindowAttrib(handle(), GLFW.GLFW_FLOATING, on ? GLFW.GLFW_TRUE : GLFW.GLFW_FALSE);
	}

	/** Whether the players look at this window, or at the one it is a part of. */
	static boolean focused() {
		if (given() != null || frame != null && frame.front()) return true;
		return GLFW.glfwGetWindowAttrib(handle(), GLFW.GLFW_FOCUSED) == GLFW.GLFW_TRUE;
	}

	/** The player's own window again, where the one for all was. */
	static void restore() {
		if (pane == null) return;
		front(false);
		pane = null;
		in = 0;
		long w = handle();
		boolean looking = frame != null && frame.front();
		if (frame != null) {
			size = new Point(frame.usual().width(), frame.usual().height());
			maximized = frame.maximized() || maximized && SPDSettings.fullscreen();
			Panes.Pane at = frame.usual();
			Win32.release(GLFWNativeWin32.glfwGetWin32Window(w));
			GLFW.glfwSetWindowPos(w, at.x(), at.y());
		}
		SPDSettings.windowResolution(size);
		GLFW.glfwSetWindowAttrib(w, GLFW.GLFW_DECORATED, GLFW.GLFW_TRUE);
		GLFW.glfwSetWindowSizeLimits(w, 720, 400, GLFW.GLFW_DONT_CARE, GLFW.GLFW_DONT_CARE);
		GLFW.glfwSetWindowSize(w, size.x, size.y);
		if (frame != null) {
			frame.close();
			frame = null;
			if (looking) GLFW.glfwFocusWindow(w);
		}
		Game.platform.updateSystemUI();
		if (maximized && !SPDSettings.fullscreen()) Gdx.app.postRunnable(() -> GLFW.glfwMaximizeWindow(w));
	}
}
