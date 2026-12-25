package spdcoop.controller;

import com.shatteredpixel.shatteredpixeldungeon.scenes.PixelScene;
import com.shatteredpixel.shatteredpixeldungeon.ui.RedButton;
import com.shatteredpixel.shatteredpixeldungeon.ui.RenderedTextBlock;
import com.shatteredpixel.shatteredpixeldungeon.ui.Window;
import com.watabou.noosa.Game;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;
import spdcoop.api.Controls;
import spdcoop.controller.logic.PadAction;
import spdcoop.controller.logic.PadMap;
import spdcoop.controller.logic.PadNames;
import spdcoop.controller.logic.PadReader;
import spdcoop.controller.sdl.PadDevice;

/** Shows which button does what, and lets the player change it. Every change is saved at once. */
public final class WndPadButtons extends Window {
	private static final int ROW = 13, GAP = 1, TAB = 15;

	private final String profile;
	private final boolean known;
	private final PadNames.Family family;
	private final PadAction.Page page;

	public WndPadButtons() { this(Pads.device(), PadAction.Page.BUTTONS, null); }

	WndPadButtons(PadAction.Page page) { this(Pads.device(), page, null); }

	private WndPadButtons(PadDevice d, PadAction.Page page, String note) {
		super(0, 0, com.shatteredpixel.shatteredpixeldungeon.Chrome.get(com.shatteredpixel.shatteredpixeldungeon.Chrome.Type.WINDOW));
		profile = d == null ? PadDevice.GAMEPAD : d.profile();
		known = d == null || d.known();
		family = Pads.family(d);
		this.page = page;

		boolean wide = PixelScene.landscape();
		int w = wide ? 230 : 130, columns = wide ? 2 : 1;
		RenderedTextBlock title = PixelScene.renderTextBlock(d == null ? "Controller buttons" : d.name(), 8);
		title.hardlight(TITLE_COLOR);
		title.maxWidth(w);
		title.setPos((w - title.width()) / 2, 0);
		add(title);
		float y = title.bottom() + 2;
		RenderedTextBlock text = PixelScene.renderTextBlock(note != null ? note : d == null ? "No controller found. Plug one in, or press a button on it."
				: family == null ? "This controller doesn't say what is printed on it. Pick what it looks like at the bottom."
				: "Pick a button to change it. The second one is a spare.", 5);
		text.maxWidth(w);
		text.setPos(0, y);
		add(text);
		y = text.bottom() + 2;

		PadAction.Page[] pages = PadAction.Page.values();
		for (int i = 0; i < pages.length; i++) {
			PadAction.Page p = pages[i];
			RedButton b = new RedButton(p.title, 7) {
				@Override protected void onClick() { reopen(p, null); }
			};
			if (p == page) b.textColor(TITLE_COLOR);
			b.setRect(i * w / 3f, y, w / 3f - GAP, TAB);
			add(b);
		}
		y += TAB + 2;

		List<PadAction> actions = new ArrayList<>();
		for (PadAction a : PadAction.values()) if (a.page == page) actions.add(a);
		int rows = (actions.size() + columns - 1) / columns;
		float column = (w - (columns - 1) * 4f) / columns;
		for (int i = 0; i < actions.size(); i++) row(actions.get(i), i / rows * (column + 4), y + i % rows * (ROW + GAP), column);
		y += rows * (ROW + GAP) + 2;

		RedButton reset = new RedButton("Reset all", 7) {
			@Override protected void onClick() {
				PadMap m = map();
				m.reset();
				Pads.save(profile, m);
				reopen(page, "All buttons are back to how they were at first.");
			}
		};
		reset.setRect(0, y, w * 0.28f - GAP, TAB);
		add(reset);
		RedButton done = new RedButton("Done", 7) {
			@Override protected void onClick() { hide(); }
		};
		done.setRect(w * 0.76f, y, w * 0.24f, TAB);
		PadNames.Family look = Pads.look();
		RedButton pictures = new RedButton((look == null ? "Auto: " : "") + (family == null ? "numbers" : family.title), 6) {
			@Override protected void onClick() {
				int next = look == null ? 0 : look.ordinal() + 1;
				Pads.look(next < PadNames.Family.values().length ? PadNames.Family.values()[next] : null);
				WindowNav.startOn(3 + actions.size() * PadAction.INPUTS + 1);
				reopen(page, Pads.look() == null ? "Shows the buttons of the controller that is found." : null);
			}
		};
		pictures.setRect(w * 0.28f, y, w * 0.48f - GAP, TAB);
		add(pictures);
		add(done);
		resize(w, (int) Math.ceil(done.bottom()));
	}

	/** Where the button that was asked for last is in the window: after the three pages, in order. */
	private static int asked = -1;

	private PadMap map() { return Pads.map(profile, known); }

	private void row(PadAction a, float x, float y, float width) {
		RenderedTextBlock label = PixelScene.renderTextBlock(a.title(Controls.modern), 6);
		float buttons = width * 0.6f, each = buttons / PadAction.INPUTS;
		label.setPos(x, y + (ROW - label.height()) / 2);
		PixelScene.align(label);
		add(label);
		int first = 0;
		for (PadAction o : PadAction.values()) if (o.page.ordinal() < a.page.ordinal()) first += PadAction.INPUTS;
		int before = first;
		for (int i = 0; i < PadAction.INPUTS; i++) {
			int place = i;
			PadGlyph picture = PadGlyph.of(map().input(a, i), family, known);
			RedButton b = new RedButton(picture == null ? "-" : "", 5) {
				@Override protected void onClick() {
					asked = 3 + a.ordinal() * PadAction.INPUTS + place - before;
					Game.scene().addToFront(new WndPress(a, place, profile, known, note -> {
						WindowNav.startOn(asked); // back where the player was
						reopen(page, note);
					}));
				}
			};
			if (picture != null) b.icon(picture);
			b.setRect(x + width - buttons + i * each, y, each - GAP, ROW);
			add(b);
		}
	}

	private void reopen(PadAction.Page p, String note) {
		hide();
		Game.scene().addToFront(new WndPadButtons(Pads.device(), p, note));
	}

	// ---- waiting for a button

	private static WndPress waiting;
	/** After a button was taken nothing else happens until it is let go. */
	private static boolean draining;

	/** Gives the open question, if there is one, what is pressed. True while the controller belongs to it. */
	static boolean capture(Map<String, Float> inputs) {
		if (draining) draining = inputs.values().stream().anyMatch(v -> v >= PadReader.UP);
		if (draining) return true;
		if (waiting == null) return false;
		if (waiting.parent == null) {
			waiting = null;
			return false;
		}
		waiting.see(inputs);
		return true;
	}

	/** Waits for a button to give to an action. */
	static final class WndPress extends Window {
		private static final float PATIENCE = 8, CLEARLY = 0.7f;
		private final PadAction action;
		private final int place;
		private final String profile;
		private final boolean known;
		private final Consumer<String> after;
		private boolean armed;
		private float left = PATIENCE;

		/** {@code after}: gets what there is to say about it, or null. */
		WndPress(PadAction action, int place, String profile, boolean known, Consumer<String> after) {
			super(0, 0, com.shatteredpixel.shatteredpixeldungeon.Chrome.get(com.shatteredpixel.shatteredpixeldungeon.Chrome.Type.WINDOW));
			this.action = action;
			this.place = place;
			this.profile = profile;
			this.known = known;
			this.after = after;
			int w = 120;
			RenderedTextBlock text = PixelScene.renderTextBlock("Press the button, trigger or stick direction for _" + action.title(Controls.modern) + "_.", 7);
			text.maxWidth(w);
			add(text);
			RedButton clear = new RedButton("Clear", 7) {
				@Override protected void onClick() {
					PadMap m = Pads.map(profile, known);
					boolean ok = m.clear(action, place);
					Pads.save(profile, m);
					finish(ok ? null : action.title(Controls.modern) + " needs at least one button.");
				}
			};
			clear.setRect(0, text.bottom() + 4, w / 2f - GAP, TAB);
			add(clear);
			RedButton keep = new RedButton("Keep", 7) {
				@Override protected void onClick() { finish(null); }
			};
			keep.setRect(w / 2f, clear.top(), w / 2f, TAB);
			add(keep);
			resize(w, (int) Math.ceil(keep.bottom()));
			waiting = this;
		}

		@Override public void update() {
			super.update();
			if ((left -= Game.elapsed) <= 0) finish(null);
		}

		@Override public void destroy() {
			super.destroy();
			if (waiting == this) waiting = null;
		}

		private void see(Map<String, Float> inputs) {
			if (!armed) { // the press that opened this must end first
				armed = inputs.values().stream().allMatch(v -> v < PadReader.UP);
				return;
			}
			String most = null;
			for (Map.Entry<String, Float> e : inputs.entrySet())
				if (e.getValue() >= CLEARLY && (most == null || e.getValue() > inputs.get(most))) most = e.getKey();
			PadDevice d = Pads.device();
			if (most == null || d == null) return;
			draining = true;
			// It may come from another controller than the list was opened with. Then that one's map changes.
			PadMap m = Pads.map(d.profile(), d.known());
			PadMap.Change c = m.assign(action, place, most);
			Pads.save(d.profile(), m);
			String name = PadNames.of(most, Pads.family(d), d.known());
			finish(c.done() ? c.from() == null ? null : name + " was " + c.from().title(Controls.modern) + ". " + (m.inputs(c.from()).isEmpty() ? "That has no button now." : "That now has another button.")
					: c.from() == null ? null : name + " is the only button for " + c.from().title(Controls.modern) + ". Give that another one first.");
		}

		private void finish(String note) {
			hide();
			after.accept(note);
		}
	}
}
