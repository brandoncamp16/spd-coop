package spdcoop.controller;

import com.watabou.noosa.Camera;
import com.watabou.noosa.Group;
import spdcoop.controller.logic.HighlightNav;

/** Corners around where the controller or the mouse is in a window or on a screen: white, or green while a slider is held. */
final class NavFrame {
	private final Group parent;
	private Corners corners;
	private boolean held;

	NavFrame(Group parent) {
		this.parent = parent;
	}

	void hide() {
		if (corners != null) corners.visible = false;
	}

	/** @param camera what the box is measured by */
	void show(HighlightNav.Box at, Camera camera, boolean holding) {
		if (corners == null || corners.parent == null) {
			// added once: windows opened later are members after it, so they
			// draw over it and a stale one can never sit on top of an open window
			corners = new Corners();
			held = false;
			parent.addToFront(corners);
		}
		corners.visible = true;
		corners.camera = camera;
		if (held != holding) corners.color(holding ? Corners.GREEN : Corners.WHITE);
		held = holding;
		corners.around(at.x(), at.y(), at.x() + at.w(), at.y() + at.h());
	}
}
