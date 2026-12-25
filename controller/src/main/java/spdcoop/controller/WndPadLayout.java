package spdcoop.controller;

import com.badlogic.gdx.graphics.Pixmap;
import com.shatteredpixel.shatteredpixeldungeon.Chrome;
import com.shatteredpixel.shatteredpixeldungeon.ShatteredPixelDungeon;
import com.shatteredpixel.shatteredpixeldungeon.scenes.PixelScene;
import com.shatteredpixel.shatteredpixeldungeon.ui.Button;
import com.shatteredpixel.shatteredpixeldungeon.ui.RedButton;
import com.shatteredpixel.shatteredpixeldungeon.ui.RenderedTextBlock;
import com.shatteredpixel.shatteredpixeldungeon.ui.Window;
import com.shatteredpixel.shatteredpixeldungeon.windows.WndSettings;
import com.watabou.gltextures.SmartTexture;
import com.watabou.gltextures.TextureCache;
import com.watabou.glwrap.Texture;
import com.watabou.noosa.Game;
import com.watabou.noosa.Image;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import spdcoop.api.Controls;
import spdcoop.api.Talk;
import spdcoop.controller.logic.PadAction;
import spdcoop.controller.logic.PadArt;
import spdcoop.controller.logic.PadMap;
import spdcoop.controller.logic.PadNames;
import spdcoop.controller.logic.PadReader;
import spdcoop.controller.logic.PadSheet;
import spdcoop.controller.logic.PadWords;
import spdcoop.controller.sdl.PadDevice;

/**
 * The player's controller with what each button does. Whatever is pressed lights up, so the controller does
 * nothing else meanwhile, except that L1 and R1 change the page, holding Select switches between the two
 * presets and holding Back closes the window.
 */
public final class WndPadLayout extends Window {
	private static final String TEXTURE = "spdcoop-pad-layout";
	private static final int TAB = 13, TABS_Y = 12;
	private static final int PRESET = 46, PRESET_HEIGHT = 13;
	/** Seconds that Back or Select has to be held. */
	private static final float HELD = 0.6f;

	private final String profile;
	private final boolean known;
	private final PadNames.Family family;
	private final PadWords.Page page;
	private final Map<String, List<PadWords.Line>> labels;
	private final boolean wide, picture;
	private final int across;
	private final int tabsLeft, tabsRight;
	private final SmartTexture texture;
	private final List<RenderedTextBlock> words = new ArrayList<>();

	private Set<String> lit = Set.of();
	private float[] tilt = new float[4];
	/** Each has been up since this opened, and for how long it is down now. */
	private boolean backWasUp, selectWasUp;
	private float back, select;
	/** The preset was changed here, and the settings behind this do not show it yet. */
	private static boolean stale;

	/** The one that is open, if any. */
	private static WndPadLayout open;

	public WndPadLayout() { this(PadWords.Page.DUNGEON, null); }

	private WndPadLayout(PadWords.Page page, String note) {
		super(0, 0, Chrome.get(Chrome.Type.WINDOW));
		PadDevice d = Pads.device();
		profile = d == null ? PadDevice.GAMEPAD : d.profile();
		known = d == null || d.known();
		PadNames.Family its = Pads.family(d);
		family = its != null ? its : PadNames.Family.XBOX_360;
		this.page = page;
		PadMap map = Pads.map(profile, known);
		labels = PadSheet.labels(family, page, map, known, new PadWords.Rules(PadSettings.modern(), PadSettings.dpadOnly(), PadSettings.wheel(), Talk.open != null));

		int roomX = (int) PixelScene.uiCamera.width - 14, roomY = (int) PixelScene.uiCamera.height - 14, foot = 11;
		wide = roomX >= PadSheet.WIDE && roomY >= PadSheet.TALL + foot;
		across = wide ? PadSheet.WIDE : Math.min(200, roomX);
		picture = wide || across >= PadSheet.NARROW && PadSheet.narrow(family, labels, lit, tilt, across, true).height + foot + PRESET_HEIGHT + 1 <= roomY;

		RenderedTextBlock title = PixelScene.renderTextBlock(d == null ? "Controller" : d.name(), 6);
		title.hardlight(TITLE_COLOR);
		title.setPos(0, 1);
		PixelScene.align(title);
		add(title);

		PadWords.Page[] pages = PadWords.Page.values();
		float tab = Math.min(62, across / (float) pages.length);
		tabsLeft = (int) ((across - tab * pages.length) / 2);
		tabsRight = across - tabsLeft;
		for (PadWords.Page p : pages) {
			RedButton b = new RedButton(p.title, 6) {
				@Override protected void onClick() { reopen(p, null); }
			};
			if (p == page) b.textColor(TITLE_COLOR);
			b.setRect(tabsLeft + p.ordinal() * tab + 0.5f, TABS_Y, tab - 1, TAB);
			add(b);
		}

		PadSheet s = sheet();
		TextureCache.remove(TEXTURE); // the last one may have been of another size
		texture = TextureCache.create(TEXTURE, s.width, s.height);
		texture.filter(Texture.NEAREST, Texture.NEAREST);
		texture.bitmap.setBlending(Pixmap.Blending.None);
		paint(s);
		add(new Image(texture));
		for (PadSheet.Text t : s.texts) word(t);

		int presets = wide ? s.height - PRESET_HEIGHT : s.height + 1; // there is room below the wide picture
		for (boolean modern : new boolean[] {false, true}) {
			RedButton b = new RedButton(modern ? "Modern" : "Classic", 6) {
				@Override protected void onClick() { preset(modern); }
			};
			if (modern == PadSettings.modern()) b.textColor(TITLE_COLOR);
			b.setRect(across / 2f - (modern ? 0 : PRESET) + 0.5f, presets, PRESET - 1, PRESET_HEIGHT);
			add(b);
		}

		String close = "Hold " + PadNames.of(map.input(PadAction.SELECT, 0), family, known) + " to swap, hold " + PadNames.of(map.input(PadAction.BACK, 0), family, known) + " to close.";
		RenderedTextBlock text = PixelScene.renderTextBlock(note != null ? note : its == null ? "This controller doesn't say what it is, so this is a guess. " + close
				: wide ? close + " Click a label to change its button." : close, 6);
		text.maxWidth(across);
		text.hardlight(0xC8C8C0);
		text.setPos((across - text.width()) / 2, presets + PRESET_HEIGHT + 2);
		PixelScene.align(text);
		add(text);
		resize(across, (int) Math.ceil(text.bottom()));
		PadCursor.hide();
		open = this;
	}

	private PadSheet sheet() {
		PadSheet s = wide ? PadSheet.wide(family, labels, lit, tilt) : PadSheet.narrow(family, labels, lit, tilt, across, picture);
		if (wide && labels.containsKey("b9")) {
			s.button("b9", tabsLeft - 24, TABS_Y + 2);
			s.button("b10", tabsRight + 6, TABS_Y + 2);
		}
		return s;
	}

	private void paint(PadSheet s) {
		for (int y = 0; y < s.height; y++) for (int x = 0; x < s.width; x++) texture.bitmap.drawPixel(x, y, s.pixels[y][x] << 8 | s.pixels[y][x] >>> 24); // ARGB to RGBA
		texture.bitmap(texture.bitmap);
	}

	private void word(PadSheet.Text t) {
		RenderedTextBlock b = PixelScene.renderTextBlock(t.line().text(), 6);
		b.hardlight(t.color());
		b.setPos(t.before() ? t.x() - b.width() : t.x(), t.y() + 1);
		PixelScene.align(b);
		add(b);
		words.add(b);
		Button hit = new Button() {
			@Override protected void onClick() { change(t.line()); }
		};
		hit.setRect(b.left() - 1, t.y(), b.width() + 2, 9);
		add(hit);
	}

	/** Asks for another button. The sticks are set one direction at a time, in the list. */
	private void change(PadWords.Line l) {
		if (l.action().page == PadAction.Page.STICKS) {
			hide();
			Game.scene().addToFront(new WndPadButtons(PadAction.Page.STICKS));
		} else {
			Game.scene().addToFront(new WndPadButtons.WndPress(l.action(), l.place(), profile, known, note -> reopen(page, note)));
		}
	}

	private void preset(boolean modern) {
		if (modern == PadSettings.modern()) return;
		PadSettings.modern(modern);
		Controls.modern = modern;
		stale = true;
		reopen(page, null);
	}

	/** Called every frame that this is not open. Shows the settings anew if they are what it was opened from. */
	static void settle(Window top) {
		if (!stale || top != null && !(top instanceof WndSettings)) return;
		stale = false;
		if (top != null) ShatteredPixelDungeon.seamlessResetScene();
	}

	static boolean isOpen() { return open != null && open.parent != null; }

	private void reopen(PadWords.Page p, String note) {
		hide();
		Game.scene().addToFront(new WndPadLayout(p, note));
	}

	@Override
	public void destroy() {
		super.destroy();
		if (open == this) open = null;
	}

	/** Shows what is pressed. True while the controller belongs to this window. */
	static boolean capture(Map<String, Float> inputs, PadReader pad) {
		if (!isOpen()) return false;
		WindowNav.hover(PadDriver.topWindow(Game.scene()));
		open.see(inputs, pad);
		return true;
	}

	private void see(Map<String, Float> inputs, PadReader pad) {
		Set<String> now = new HashSet<>();
		float[] pushed = new float[4];
		boolean left = false, right = false;
		for (Map.Entry<String, Float> e : inputs.entrySet()) {
			String in = PadWords.plain(e.getKey(), known, family);
			if (in.matches("a[0-3][+-]")) { // a quarter at a time is enough to see it move
				pushed[in.charAt(1) - '0'] += Math.round(e.getValue() * 3) / 3f * (in.endsWith("+") ? 1 : -1);
				if (e.getValue() >= PadReader.UP) now.add(in.charAt(1) < '2' ? PadArt.LEFT : PadArt.RIGHT);
			} else if (!in.isEmpty() && e.getValue() >= PadReader.DOWN) {
				boolean pads = in.matches("b1[1-4]");
				now.add(pads ? PadArt.PAD : in);
				boolean pages = labels.containsKey("b9") ? in.equals("b9") || in.equals("b10") : pads;
				left |= pages && (in.equals("b9") || in.equals("b13"));
				right |= pages && (in.equals("b10") || in.equals("b14"));
			}
		}
		backWasUp |= !pad.held(PadAction.BACK);
		selectWasUp |= !pad.held(PadAction.SELECT);
		back = backWasUp && pad.held(PadAction.BACK) ? back + Game.elapsed : 0;
		select = selectWasUp && pad.held(PadAction.SELECT) ? select + Game.elapsed : 0;
		if (back >= HELD) {
			hide();
			return;
		}
		if (select >= HELD) {
			preset(!PadSettings.modern());
			return;
		}
		boolean fresh = now.stream().anyMatch(k -> !lit.contains(k));
		if (fresh && left != right && turns) {
			PadWords.Page[] all = PadWords.Page.values();
			reopen(all[Math.floorMod(page.ordinal() + (right ? 1 : -1), all.length)], null);
			return;
		}
		turns = !left && !right;
		if (now.equals(lit) && Arrays.equals(pushed, tilt)) return;
		lit = now;
		tilt = pushed;
		PadSheet s = sheet();
		paint(s);
		for (int i = 0; i < words.size(); i++) words.get(i).hardlight(s.texts.get(i).color());
	}

	/** L1 and R1 are up, so that the next press changes the page. A window that has just replaced another one waits for that. */
	private boolean turns;
}
