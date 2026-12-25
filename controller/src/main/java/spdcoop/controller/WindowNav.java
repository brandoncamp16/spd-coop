package spdcoop.controller;

import com.shatteredpixel.shatteredpixeldungeon.ui.Button;
import com.shatteredpixel.shatteredpixeldungeon.ui.InventorySlot;
import com.shatteredpixel.shatteredpixeldungeon.ui.RedButton;
import com.shatteredpixel.shatteredpixeldungeon.ui.Window;
import com.shatteredpixel.shatteredpixeldungeon.windows.WndBag;
import com.shatteredpixel.shatteredpixeldungeon.windows.WndUseItem;
import com.watabou.input.ControllerHandler;
import com.watabou.input.KeyEvent;
import com.watabou.noosa.Game;
import com.watabou.noosa.Gizmo;
import com.watabou.noosa.Group;
import com.watabou.utils.Signal;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;
import spdcoop.api.MainButton;
import spdcoop.controller.logic.HighlightNav;
import spdcoop.controller.mixin.ButtonTextAccess;
import spdcoop.controller.mixin.GroupAccess;
import spdcoop.controller.mixin.TextColourAccess;
import spdcoop.controller.mixin.WndTabbedAccess;

/**
 * Highlight movement in a window: the D-pad moves a frame between what can be used in it and A
 * presses the framed one. Only for controller players; the cursor keeps working alongside.
 */
public final class WindowNav implements Signal.Listener<KeyEvent> {
	/**
	 * Codes that no key has and the game knows nothing of. Its own codes for a D-pad and for A also mean
	 * something to it: right on the D-pad was the next tab as well, whatever the frame did.
	 */
	static final int UP = 6900, DOWN = 6901, LEFT = 6902, RIGHT = 6903, PRESS = 6904;

	private static final Map<Window, WindowNav> ALL = new WeakHashMap<>();
	/** Which button the next window starts on, for one that replaces itself. */
	private static int start = -1;

	private final Window window;
	private final Focus focus;

	public WindowNav(Window window) {
		this.window = window;
		focus = new Focus(window, window instanceof WndBag ? this::noTabs : all -> all, window instanceof WndUseItem ? WindowNav::mainAction : WindowNav::main,
				window instanceof WndBag ? this::section : (all, from) -> all);
		ALL.put(window, this);
	}

	/** What the window itself says is the one to begin on. */
	private static List<Spot> main(List<Spot> all) {
		List<Spot> out = new ArrayList<>(), second = new ArrayList<>();
		for (Spot s : all) if (s.item() instanceof MainButton m) (m.second() ? second : out).add(s);
		return out.isEmpty() ? second : out;
	}

	/** What an item is mostly for has its name in yellow. The note about it, further up, is not that. */
	private static List<Spot> mainAction(List<Spot> all) {
		List<Spot> out = new ArrayList<>(), actions = new ArrayList<>();
		for (Spot s : all) {
			if (!(s.item() instanceof RedButton b)) continue;
			actions.add(s);
			if (((TextColourAccess) ((ButtonTextAccess) b).spdcoop$text()).spdcoop$colour() == Window.TITLE_COLOR) out.add(s);
		}
		if (!out.isEmpty() || actions.isEmpty()) return out;
		// Some have none, like armour. Drop and Throw always come first, and nobody should drop it by accident.
		return List.of(actions.get(Math.min(2, actions.size() - 1)));
	}

	/** The tabs of the bag window are the other bags, which L1 and R1 are for. */
	private List<Spot> noTabs(List<Spot> all) {
		List<?> tabs = ((WndTabbedAccess) window).spdcoop$tabs();
		List<Spot> out = new ArrayList<>(all);
		out.removeIf(s -> tabs.contains(s.item()));
		return out;
	}

	/** In the bag as a window: what the hero wears, or what is in the bag, whichever the frame is in. */
	private List<Spot> section(List<Spot> all, Spot from) {
		if (!PadSettings.stay() || !(from.item() instanceof InventorySlot)) return all;
		float top = wornRow(window);
		boolean worn = from.item().top() <= top;
		List<Spot> out = new ArrayList<>(all);
		out.removeIf(s -> !(s.item() instanceof InventorySlot) || s.item().top() <= top != worn);
		return out;
	}

	/** Where the top row of a bag is, which is what the hero wears. Slots that cannot be used now count too. */
	static float wornRow(Window bag) {
		float top = Float.MAX_VALUE;
		for (Gizmo g : ((GroupAccess) bag).spdcoop$members()) if (g instanceof InventorySlot s && s.visible) top = Math.min(top, s.top());
		return top;
	}

	static void startOn(int button) { start = button; }

	/** Keeps the frame of this window where it belongs. Called every frame. */
	static void focus(Window w) {
		WindowNav n = ALL.get(w);
		if (n == null) return;
		n.focus.refresh(start);
		start = -1;
	}

	/** Marks what the mouse is on, in this window and none under it. With a controller in use it marks nothing. */
	static void hover(Window w) {
		for (Map.Entry<Window, WindowNav> e : ALL.entrySet()) {
			if (e.getKey() != w || ControllerHandler.controllerActive) e.getValue().focus.hide();
			else e.getValue().focus.hover();
		}
	}

	/** The window shows something else now, like another tab. */
	static void startOver(Window w) {
		WindowNav n = ALL.get(w);
		if (n != null) n.focus.forget();
	}

	/** What the frame is on in this window, or null. */
	static Spot current(Window w) {
		WindowNav n = ALL.get(w);
		return n == null ? null : n.focus.current();
	}

	static List<Spot> spots(Window w) {
		WindowNav n = ALL.get(w);
		return n == null ? List.of() : n.focus.spots();
	}

	static void go(Window w, Spot s) {
		WindowNav n = ALL.get(w);
		if (n != null) n.focus.go(s);
	}

	/** Lets go of a slider. False if none was held. */
	static boolean letGo(Window w) {
		WindowNav n = ALL.get(w);
		return n != null && n.focus.letGo();
	}

	@Override
	public boolean onSignal(KeyEvent e) {
		if (!ControllerHandler.controllerActive || window.parent == null) return false;
		MenuNav.hideFrame(); // a window is open: the menu's frame must not peek out over it
		int dx = e.code == RIGHT ? 1 : e.code == LEFT ? -1 : 0;
		int dy = e.code == DOWN ? 1 : e.code == UP ? -1 : 0;
		boolean press = e.code == PRESS;
		if (dx == 0 && dy == 0 && !press) return false;
		if (PadDriver.topWindow(Game.scene()) != window) return false; // the one over it has the controller
		if (!e.pressed) return true; // the press already did the work
		if (press) focus.press();
		else focus.move(dx, dy);
		return true;
	}

	static List<HighlightNav.Box> boxes(List<Button> buttons) {
		List<HighlightNav.Box> boxes = new ArrayList<>();
		for (Button b : buttons) boxes.add(new HighlightNav.Box(b.left(), b.top(), b.width(), b.height()));
		return boxes;
	}

	/** The buttons of a group tree, in screen order. */
	static List<Button> buttonsIn(Group group) {
		List<Button> out = new ArrayList<>();
		for (Spot s : Spot.in(group)) if (s.item() instanceof Button b) out.add(b);
		return out;
	}
}
