package spdcoop.splitscreen;

import java.util.function.LongSupplier;
import org.lwjgl.system.JNI;
import org.lwjgl.system.MemoryStack;
import org.lwjgl.system.MemoryUtil;
import org.lwjgl.system.windows.GDI32;
import org.lwjgl.system.windows.MSG;
import org.lwjgl.system.windows.POINT;
import org.lwjgl.system.windows.RECT;
import org.lwjgl.system.windows.User32;
import org.lwjgl.system.windows.WindowProc;
import org.lwjgl.system.windows.WindowProcI;
import org.lwjgl.system.windows.WindowsLibrary;
import org.lwjgl.system.windows.WNDCLASSEX;

/** What GLFW does not offer: windows inside another window, also from another process. Windows only. */
final class Win32 {
	static final int STYLE = -16;
	static final long CHILD = 0x40000000L, POPUP = 0x80000000L, CLIP_CHILDREN = 0x02000000L;
	/** Title bar, borders, buttons. */
	static final long FRAMED = 0x00CF0000L;
	private static final long MAXIMIZED = 0x01000000L, MINIMIZED = 0x20000000L;
	static final int NO_SIZE = 1, NO_MOVE = 2, NO_ORDER = 4, NO_FOCUS = 0x10, FRAME_CHANGED = 0x20, SHOW = 0x40, HIDE = 0x80;
	private static final int GET_ICON = 0x7F, SET_ICON = 0x80, ARROW = 32512, OWN_DC = 0x20, BLACK = 4;

	private static final long SET_PARENT = address("SetParent"), FOREGROUND = address("GetForegroundWindow"), SET_FOCUS = address("SetFocus"), ACTIVE = address("SetActiveWindow"),
			TO_FRONT = address("SetForegroundWindow"), INSIDE = address("GetClientRect"), SEND = address("SendMessageW");

	private Win32() {}

	private static long address(String name) { return User32.getLibrary().getFunctionAddress(name); }

	/** Makes {@code window} a part of {@code in}, at this place of its inside, and shows it. */
	static void put(long window, long in, Panes.Pane p) {
		long style = User32.GetWindowLongPtr(window, STYLE);
		if ((style & CHILD) == 0) {
			User32.SetWindowLongPtr(window, STYLE, style & ~(POPUP | FRAMED | MAXIMIZED | MINIMIZED) | CHILD);
			JNI.callPPP(window, in, SET_PARENT);
		}
		User32.SetWindowPos(window, 0, p.x(), p.y(), p.width(), p.height(), NO_ORDER | NO_FOCUS | FRAME_CHANGED | SHOW);
	}

	/** Hides and shows it. The graphics driver goes on drawing nowhere in a window that has just become a part of another, until this. */
	static void again(long window) {
		for (int how : new int[] {HIDE, SHOW}) User32.SetWindowPos(window, 0, 0, 0, 0, 0, NO_SIZE | NO_MOVE | NO_ORDER | NO_FOCUS | how);
	}

	static boolean inside(long window) { return (User32.GetWindowLongPtr(window, STYLE) & CHILD) != 0; }

	/** Makes it a window of its own again. What it looks like then is up to GLFW. */
	static void release(long window) {
		JNI.callPPP(window, 0L, SET_PARENT);
		User32.SetWindowLongPtr(window, STYLE, User32.GetWindowLongPtr(window, STYLE) & ~CHILD | POPUP);
		User32.SetWindowPos(window, 0, 0, 0, 0, 0, NO_SIZE | NO_MOVE | NO_ORDER | NO_FOCUS | FRAME_CHANGED);
	}

	/** The window that the user works with. */
	static long front() { return JNI.callP(FOREGROUND); }
	static void toFront(long window) { JNI.callPI(window, TO_FRONT); }

	/** Makes it the one that this process works with, whether or not the user does. */
	static void active(long window) { JNI.callPP(window, ACTIVE); }

	/** Handles whatever the system has to tell this thread's windows. */
	static void messages() {
		try (MemoryStack stack = MemoryStack.stackPush()) {
			MSG m = MSG.malloc(stack);
			while (User32.PeekMessage(m, 0, 0, 0, 1)) {
				User32.TranslateMessage(m);
				User32.DispatchMessage(m);
			}
		}
	}

	/** Gives a part of our window the keyboard. */
	static void keyboard(long window) { JNI.callPP(window, SET_FOCUS); }

	/** Where the inside of a window is on the screen. */
	static Panes.Pane placeOf(long window) {
		try (MemoryStack stack = MemoryStack.stackPush()) {
			RECT r = RECT.malloc(stack);
			POINT at = POINT.calloc(stack);
			JNI.callPPI(window, r.address(), INSIDE);
			User32.ClientToScreen(window, at);
			return new Panes.Pane(at.x(), at.y(), r.right() - r.left(), r.bottom() - r.top());
		}
	}

	/** Moves a window so that its inside is there. */
	static void placeInside(long window, Panes.Pane p) {
		Panes.Pane now = placeOf(window);
		try (MemoryStack stack = MemoryStack.stackPush()) {
			RECT r = RECT.malloc(stack);
			User32.GetWindowRect(window, r);
			User32.SetWindowPos(window, 0, p.x() - (now.x() - r.left()), p.y() - (now.y() - r.top()), p.width() + (r.right() - r.left()) - now.width(),
					p.height() + (r.bottom() - r.top()) - now.height(), NO_ORDER | NO_FOCUS | FRAME_CHANGED);
		}
	}

	/** A window with a title bar that is not shown yet. Not one of GLFW's: that takes any of those that is active for one of its own process. */
	static long create(String title, WindowProcI what) {
		try (MemoryStack stack = MemoryStack.stackPush()) {
			String name = "spdcoop-players";
			WNDCLASSEX c = WNDCLASSEX.calloc(stack);
			c.cbSize(WNDCLASSEX.SIZEOF).style(OWN_DC).lpfnWndProc(WindowProc.create(what)).hInstance(WindowsLibrary.HINSTANCE)
					.hCursor(User32.nLoadCursor(0, ARROW)).hbrBackground(JNI.callP(BLACK, GDI32.getLibrary().getFunctionAddress("GetStockObject"))).lpszClassName(stack.UTF16(name));
			User32.RegisterClassEx(c);
			return User32.CreateWindowEx(0, name, title, (int) (FRAMED | CLIP_CHILDREN), 0, 0, 800, 600, 0, 0, WindowsLibrary.HINSTANCE, 0);
		}
	}

	/** The same icon as another window. */
	static void icon(long window, long from) {
		for (int size = 0; size < 2; size++) {
			long icon = JNI.callPPPP(from, GET_ICON, (long) size, 0L, SEND);
			if (icon != 0) JNI.callPPPP(window, SET_ICON, (long) size, icon, SEND);
		}
	}

	/** For the message that asks how small a window may get. */
	static void least(long info, int wide, int high) {
		MemoryUtil.memPutInt(info + 24, wide);
		MemoryUtil.memPutInt(info + 28, high);
	}

	/** Runs what a message asks for. Nothing may be thrown into the system. */
	static long safely(LongSupplier what) {
		try {
			return what.getAsLong();
		} catch (Throwable t) {
			t.printStackTrace();
			return 0;
		}
	}
}
