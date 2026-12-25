package spdcoop.controller;

import com.watabou.input.ControllerHandler;
import org.lwjgl.glfw.GLFW;
import spdcoop.controller.logic.MouseMoves;

/** The mouse's pointer is only there for whoever uses mouse or keyboard. With a controller there is the controller's cursor, or none. */
public final class MousePointer {
	static final MouseMoves MOVES = new MouseMoves();

	private MousePointer() {}

	/**
	 * Called every frame, and whenever something changes. The window itself hides the pointer: a picture with
	 * nothing on it is a black square on Windows. The mouse stays free to leave the window.
	 */
	public static void frame() {
		long window = GLFW.glfwGetCurrentContext();
		if (window == 0) return;
		int is = GLFW.glfwGetInputMode(window, GLFW.GLFW_CURSOR), want = ControllerHandler.controllerActive ? GLFW.GLFW_CURSOR_HIDDEN : GLFW.GLFW_CURSOR_NORMAL;
		if (is != GLFW.GLFW_CURSOR_DISABLED && is != want) GLFW.glfwSetInputMode(window, GLFW.GLFW_CURSOR, want); // the game has disabled it for its own cursor
	}

	/** The controller's cursor has come or gone. The game then moves the mouse to it, which nobody has done by hand. */
	public static void swapped() {
		MOVES.jumped();
		frame();
	}

	/** The mouse has moved. False if that is to be ignored; otherwise the mouse is what the player uses now. */
	public static boolean moved(int x, int y) {
		if (!ControllerHandler.controllerActive) return true;
		if (!MOVES.meant(x, y)) return false;
		ControllerHandler.controllerActive = false;
		frame();
		return true;
	}

	/** A key went down, so the keyboard is what the player uses now. */
	public static void typed() {
		if (!ControllerHandler.controllerActive || MOVES.busy()) return;
		ControllerHandler.setControllerPointer(false);
		ControllerHandler.controllerActive = false;
		frame();
	}
}
