package spdcoop.controller;

import com.shatteredpixel.shatteredpixeldungeon.scenes.GameScene;
import com.shatteredpixel.shatteredpixeldungeon.scenes.PixelScene;
import com.shatteredpixel.shatteredpixeldungeon.ui.Button;
import com.shatteredpixel.shatteredpixeldungeon.ui.OptionSlider;
import com.shatteredpixel.shatteredpixeldungeon.ui.ScrollPane;
import com.shatteredpixel.shatteredpixeldungeon.ui.ScrollingGridPane;
import com.shatteredpixel.shatteredpixeldungeon.ui.ScrollingListPane;
import com.watabou.noosa.Camera;
import com.watabou.noosa.Gizmo;
import com.watabou.noosa.Group;
import com.watabou.noosa.PointerArea;
import com.watabou.noosa.ui.Component;
import com.watabou.utils.PointF;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import spdcoop.controller.logic.HighlightNav;
import spdcoop.controller.mixin.ButtonAccess;
import spdcoop.controller.mixin.GroupAccess;

/**
 * Something the frame can be on: a button, a slider, or a line in a list that can be clicked.
 *
 * @param pane the list it scrolls with, or null
 * @param part for a line with several places to click, which one, from 1; otherwise 0
 */
record Spot(Component item, ScrollPane pane, int part) {
	/** Whether the game's lists do something with a click on this kind of line. */
	private static final Map<Class<?>, Boolean> CLICKABLE = new HashMap<>();
	/** A line in the game's list of keys: its name in two fifths, then a fifth for each of three keys. */
	private static final String KEYS = "WndKeyBindings$BindingItem";
	private static final int KEYS_EACH = 3;

	/** Everything in a group tree that can be used right now, in the order it was added. */
	static List<Spot> in(Group g) {
		List<Spot> out = new ArrayList<>();
		if (g instanceof GameScene) { // only what lies over the dungeon, not the dungeon itself
			for (Gizmo m : members(g)) if (over(m)) collect(m, null, out);
		} else {
			collect(g, null, out);
		}
		return out;
	}

	private static boolean over(Gizmo m) { return m != null && m.camera() == PixelScene.uiCamera; }

	/** Other places that do something when they are clicked, like a link in a text. Not those behind a window, which close it. */
	static List<PointerArea> areas(Group g) {
		List<PointerArea> out = new ArrayList<>();
		for (Gizmo m : members(g)) {
			if (m == null || !m.exists || !m.active || g instanceof GameScene && !over(m)) continue;
			if (m instanceof PointerArea a) { // which counts as invisible itself
				Camera c = a.camera();
				if (c != null && a.width * a.height < c.width * c.height / 4f && AREAS.computeIfAbsent(a.getClass(), Spot::clicks)) out.add(a);
			} else if (!m.visible) {
				continue;
			} else if (m instanceof ScrollPane p) {
				out.addAll(areas(p.content()));
			} else if (m instanceof Group child && !(m instanceof Button) && !(m instanceof OptionSlider)) {
				out.addAll(areas(child));
			}
		}
		return out;
	}

	private static final Map<Class<?>, Boolean> AREAS = new HashMap<>();

	private static boolean clicks(Class<?> type) {
		for (Class<?> k = type; k != PointerArea.class; k = k.getSuperclass()) for (Method m : k.getDeclaredMethods()) if (m.getName().equals("onClick")) return true;
		return false;
	}

	/** The scrolling parts of a group tree. */
	static List<ScrollPane> panes(Group g) {
		List<ScrollPane> out = new ArrayList<>();
		for (Gizmo m : members(g)) {
			if (m == null || !m.visible || !m.active) continue;
			if (m instanceof ScrollPane p) out.add(p);
			else if (m instanceof Group child) out.addAll(panes(child));
		}
		return out;
	}

	private static List<Gizmo> members(Group g) {
		Collection<Gizmo> m = ((GroupAccess) g).spdcoop$members();
		return m == null ? List.of() : new ArrayList<>(m);
	}

	private static void collect(Group g, ScrollPane pane, List<Spot> out) { for (Gizmo m : members(g)) collect(m, pane, out); }

	private static void collect(Gizmo m, ScrollPane pane, List<Spot> out) {
		if (m == null || !m.exists || !m.visible || !m.active) return;
		boolean shown = m instanceof Component c && c.width() > 0 && c.height() > 0;
		if (m instanceof Button || m instanceof OptionSlider) { // what is in them is their picture and label
			if (shown) out.add(new Spot((Component) m, pane, 0));
		} else if (m instanceof ScrollPane p) {
			collect(p.content(), p, out);
		} else if (m instanceof Group child) {
			int before = out.size();
			collect(child, pane, out);
			if (pane == null || !shown || out.size() > before || !clickable(m.getClass())) return;
			if (m.getClass().getName().endsWith(KEYS)) for (int i = 1; i <= KEYS_EACH; i++) out.add(new Spot((Component) m, pane, i));
			else out.add(new Spot((Component) m, pane, 0));
		}
	}

	private static boolean clickable(Class<?> type) {
		return CLICKABLE.computeIfAbsent(type, t -> {
			for (Class<?> k = t; k != null && k != Component.class; k = k.getSuperclass()) {
				if (k == ScrollingListPane.ListItem.class || k == ScrollingGridPane.GridItem.class) return false; // these do nothing by themselves
				for (Method m : k.getDeclaredMethods()) {
					if (!m.getName().equals("onClick")) continue;
					Class<?>[] in = m.getParameterTypes();
					if (in.length == 0 || in.length == 2 && in[0] == float.class && in[1] == float.class) return true;
				}
			}
			return false;
		});
	}

	OptionSlider slider() { return item instanceof OptionSlider s ? s : null; }

	private float left() { return part == 0 ? item.left() : item.left() + item.width() * (part + 1) / 5; }
	private float width() { return part == 0 ? item.width() : item.width() / 5; }

	/** Where it is on the screen's or window's own scale, wherever its list is scrolled to. */
	HighlightNav.Box box() {
		if (pane == null) return new HighlightNav.Box(left(), item.top(), width(), item.height());
		Camera c = pane.content().camera;
		return new HighlightNav.Box(left() + pane.left() - c.scroll.x, item.top() + pane.top() - c.scroll.y, width(), item.height());
	}

	/** Whether its middle is on the screen, as far as its list goes. */
	boolean inView() {
		float y = box().cy();
		return pane == null || y >= pane.top() && y <= pane.bottom();
	}

	/** Whether this point of the screen is on the part of it that can be seen. */
	boolean under(PointF screen) {
		Camera c = camera();
		if (c == null) return false;
		PointF p = c.screenToCamera((int) screen.x, (int) screen.y);
		HighlightNav.Box b = box();
		return p.x >= b.x() && p.x < b.x() + b.w() && p.y >= b.y() && p.y < b.y() + b.h() && (pane == null || p.y >= pane.top() && p.y < pane.bottom()) && inView();
	}

	/** What {@link #box} is measured by. */
	Camera camera() { return pane == null ? item.camera() : pane.camera(); }

	/** Scrolls its list, if need be, until all of it can be seen. */
	void show() {
		if (pane == null) return;
		Camera c = pane.content().camera;
		float y = c.scroll.y, margin = 2;
		// The start of a list is shown with the heading above it.
		if (item.bottom() + margin <= pane.height()) y = 0;
		else if (item.top() - margin < y) y = item.top() - margin;
		else if (item.bottom() + margin > y + pane.height()) y = item.bottom() + margin - pane.height();
		if (y != c.scroll.y) pane.scrollTo(c.scroll.x, y);
	}

	/** Does what a click on it does. Sliders have to be moved instead. */
	void press() {
		if (item instanceof Button) {
			// Most buttons make their sound when they go down, not when they are clicked.
			ButtonAccess b = (ButtonAccess) item;
			b.spdcoop$down();
			b.spdcoop$up();
			b.spdcoop$click();
		} else if (pane != null) pane.onClick(left() + width() / 2, item.centerY());
	}
}
