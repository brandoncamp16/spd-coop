package spdcoop.controller;

import com.shatteredpixel.shatteredpixeldungeon.Assets;
import com.shatteredpixel.shatteredpixeldungeon.ui.OptionSlider;
import com.shatteredpixel.shatteredpixeldungeon.ui.ScrollPane;
import com.watabou.input.PointerEvent;
import com.watabou.noosa.Camera;
import com.watabou.noosa.Game;
import com.watabou.noosa.Group;
import com.watabou.noosa.PointerArea;
import com.watabou.noosa.audio.Sample;
import com.watabou.utils.PointF;
import java.util.ArrayList;
import java.util.List;
import java.util.function.BiFunction;
import java.util.function.Function;
import spdcoop.api.MainButton;
import spdcoop.controller.logic.HighlightNav;
import spdcoop.controller.mixin.SliderAccess;

/**
 * Where the controller is in one window or menu screen. The frame goes from {@link Spot} to spot. Select
 * takes hold of a slider; left and right then move it until Select, Back, up or down lets it go. Text
 * that is longer than its place scrolls when there is nothing else to go to in that direction.
 */
final class Focus {
	/** A slider with more places than this moves by several at a time. */
	private static final int MANY = 30, STRIDE = 5;

	private final Group root;
	private final NavFrame frame;
	/** Which of the spots may be used, and which of those to begin on. */
	private final Function<List<Spot>, List<Spot>> usable, first;
	/** Which of them the frame can go to from where it is. */
	private final BiFunction<List<Spot>, Spot, List<Spot>> near;
	private Spot current;
	private HighlightNav.Box last;
	/** The main button, while it cannot be pressed for now. The frame goes back to it unless the player has moved on. */
	private Spot away;
	private boolean holding, moved;
	/** Left and right also go to what is in another row, when there is nothing in this one. */
	private final boolean anyRow;

	Focus(Group root, Function<List<Spot>, List<Spot>> usable, Function<List<Spot>, List<Spot>> first) { this(root, usable, first, (all, from) -> all); }

	Focus(Group root, Function<List<Spot>, List<Spot>> usable, Function<List<Spot>, List<Spot>> first, BiFunction<List<Spot>, Spot, List<Spot>> near) { this(root, usable, first, near, false); }

	Focus(Group root, Function<List<Spot>, List<Spot>> usable, Function<List<Spot>, List<Spot>> first, BiFunction<List<Spot>, Spot, List<Spot>> near, boolean anyRow) {
		this.near = near;
		this.anyRow = anyRow;
		this.root = root;
		this.usable = usable;
		this.first = first;
		frame = new NavFrame(root);
	}

	Group root() { return root; }
	Spot current() { return current; }
	List<Spot> spots() { return usable.apply(Spot.in(root)); }
	void hide() { frame.hide(); }

	/** Begins anew the next time, as after another tab was opened. */
	void forget() {
		letGo();
		current = null;
		last = null;
		away = null;
	}

	/** Puts the frame where it belongs now. {@code start} is the spot to begin on, or -1. */
	void refresh(int start) {
		List<Spot> all = spots();
		if (all.isEmpty()) {
			current = null;
			holding = false;
			frame.hide();
			return;
		}
		if (away != null && all.contains(away)) {
			current = away;
			away = null;
		}
		if (current != null && current.item() instanceof MainButton m && !m.second() && !all.contains(current)) {
			away = current;
			last = null;
		}
		if (current == null || !all.contains(current)) {
			holding = false;
			current = start >= 0 && start < all.size() ? all.get(start) : last != null ? nearest(all, last) : begin(all);
		}
		draw();
	}

	/** Seconds until a mouse that rests on nothing looks again, in case something has appeared there. */
	private static final float LOOK = 0.1f;
	private float look, restX, restY;

	/** The mouse is what is used: the frame goes where that is, or away. False if it is on nothing a controller can go to. */
	boolean hover() {
		letGo();
		PointF mouse = PointerEvent.currentHoverPos();
		if ((look -= Game.elapsed) > 0 && mouse.x == restX && mouse.y == restY) return false; // most of the time, over the dungeon
		look = 0;
		Spot on = null;
		for (Spot s : Spot.in(root)) if (s.under(mouse)) on = s; // the last one is on top
		if (on != null) {
			current = on;
			draw();
			return true;
		}
		for (PointerArea a : Spot.areas(root)) {
			Camera c = a.camera();
			PointF p = c.screenToCamera((int) mouse.x, (int) mouse.y);
			if (!c.hitTest(mouse.x, mouse.y) || p.x < a.x || p.x >= a.x + a.width || p.y < a.y || p.y >= a.y + a.height) continue;
			frame.show(new HighlightNav.Box(a.x, a.y, a.width, a.height), c, false);
			return false;
		}
		frame.hide();
		look = LOOK;
		restX = mouse.x;
		restY = mouse.y;
		return false;
	}

	private Spot begin(List<Spot> all) {
		List<Spot> from = first.apply(all);
		if (from.isEmpty()) from = all;
		List<Spot> seen = inView(from);
		if (seen.isEmpty()) seen = from;
		return seen.get(HighlightNav.nearestTopLeft(boxes(seen)));
	}

	/** A list was made again under the frame: the spot in the same place takes over. */
	private static Spot nearest(List<Spot> all, HighlightNav.Box to) {
		Spot best = all.get(0);
		float least = Float.MAX_VALUE;
		for (Spot s : all) {
			HighlightNav.Box b = s.box();
			float d = Math.abs(b.cx() - to.cx()) + Math.abs(b.cy() - to.cy());
			if (d >= least) continue;
			least = d;
			best = s;
		}
		return best;
	}

	private void draw() {
		look = 0;
		last = current.box();
		if (current.inView()) frame.show(last, current.camera(), holding);
		else frame.hide();
	}

	/** One step in a direction. */
	void move(int dx, int dy) {
		away = null;
		List<Spot> all = spots();
		if (all.isEmpty()) {
			if (dy != 0) scrollText(all, dy);
			return;
		}
		if (current == null || !all.contains(current)) current = last != null ? nearest(all, last) : begin(all); // the first step goes on from there
		if (holding && dx != 0) {
			slide(dx);
			return;
		}
		letGo();
		all = near.apply(all, current);
		ScrollPane in = current.pane();
		if (dy != 0 && in != null) { // its own list comes first, also what is out of sight
			List<Spot> same = new ArrayList<>();
			for (Spot s : all) if (s.pane() == in) same.add(s);
			int i = HighlightNav.direct(boxes(same), same.indexOf(current), 0, dy);
			if (i >= 0 && Math.abs(same.get(i).box().cy() - current.box().cy()) <= in.height()) {
				go(same.get(i));
				return;
			}
			if (scroll(in, dy)) return;
			if (i >= 0) {
				go(same.get(i));
				return;
			}
		}
		List<Spot> near = new ArrayList<>();
		for (Spot s : all) if (s.equals(current) || s.inView()) near.add(s);
		int at = near.indexOf(current), to = HighlightNav.direct(boxes(near), at, dx, dy);
		if (to < 0 && dx != 0 && anyRow) to = HighlightNav.beside(boxes(near), at, dx);
		if (to < 0 && dy != 0 && scrollText(all, dy)) return;
		go(near.get(to >= 0 ? to : HighlightNav.next(boxes(near), at, dx, dy)));
	}

	/** Puts the frame on this spot. */
	void go(Spot s) {
		away = null;
		current = s;
		s.show();
		draw();
	}

	/** What Select does. The first press on a screen without a frame only shows it. */
	void press() {
		away = null;
		if (current == null || !spots().contains(current)) {
			refresh(-1);
			return;
		}
		if (holding) {
			letGo();
			Sample.INSTANCE.play(Assets.Sounds.CLICK);
		} else if (current.slider() != null) {
			holding = true;
			Sample.INSTANCE.play(Assets.Sounds.CLICK);
		} else {
			current.press();
			return; // the screen may be another one now
		}
		draw();
	}

	private void slide(int dir) {
		OptionSlider s = current.slider();
		SliderAccess a = (SliderAccess) s;
		int least = a.spdcoop$least(), most = a.spdcoop$most(), by = most - least > MANY ? STRIDE : 1;
		int to = Math.max(least, Math.min(most, s.getSelectedValue() + dir * by));
		if (to == s.getSelectedValue()) return;
		s.setSelectedValue(to);
		moved = true;
	}

	/** Lets go of a slider, which is when it takes effect, as with a mouse. False if none was held. */
	boolean letGo() {
		if (!holding) return false;
		holding = false;
		if (moved && current != null && current.slider() != null) ((SliderAccess) current.slider()).spdcoop$changed();
		moved = false;
		return true;
	}

	/** Scrolls a text that has nothing in it to go to. */
	private boolean scrollText(List<Spot> all, int dy) {
		for (ScrollPane p : Spot.panes(root)) {
			boolean text = true;
			for (Spot s : all) text &= s.pane() != p;
			if (text && scroll(p, dy)) return true;
		}
		return false;
	}

	/** False if it is at its end already. */
	private static boolean scroll(ScrollPane p, int dy) {
		float before = p.content().camera.scroll.y;
		p.scrollTo(p.content().camera.scroll.x, before + dy * p.height() / 3);
		return Math.abs(p.content().camera.scroll.y - before) > 0.5f;
	}

	private static List<Spot> inView(List<Spot> all) {
		List<Spot> out = new ArrayList<>();
		for (Spot s : all) if (s.inView()) out.add(s);
		return out;
	}

	private static List<HighlightNav.Box> boxes(List<Spot> spots) {
		List<HighlightNav.Box> out = new ArrayList<>();
		for (Spot s : spots) out.add(s.box());
		return out;
	}
}
