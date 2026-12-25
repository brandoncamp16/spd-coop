package spdcoop.realtime.ui;

import com.shatteredpixel.shatteredpixeldungeon.Dungeon;
import com.shatteredpixel.shatteredpixeldungeon.actors.Char;
import com.shatteredpixel.shatteredpixeldungeon.items.Item;
import com.shatteredpixel.shatteredpixeldungeon.scenes.PixelScene;
import com.shatteredpixel.shatteredpixeldungeon.sprites.CharSprite;
import com.shatteredpixel.shatteredpixeldungeon.ui.QuickSlotButton;
import com.shatteredpixel.shatteredpixeldungeon.ui.RenderedTextBlock;
import com.watabou.input.ControllerHandler;
import com.watabou.noosa.Camera;
import com.watabou.noosa.ColorBlock;
import com.watabou.noosa.Game;
import com.watabou.noosa.Group;
import com.watabou.noosa.Image;
import spdcoop.realtime.Lock;
import spdcoop.realtime.mixin.CrossAccess;
import spdcoop.realtime.mixin.QuickSlotButtonAccess;

/**
 * Four corners round the enemy that a shot would go for, with its name. They are grey when something is in
 * the way. The original's small crosshair gives way to them.
 */
public final class LockMark extends Group {
	private static final int GOLD = 0xFFD400, GREY = 0x9A9A9A, TEXT = 7;
	/** How long and thick a corner is, how far the corners stay from the creature, and how far they swing. */
	private static final float LONG = 5, THICK = 1, OFF = 1, SWING = 1.5f;
	/** The least each side measures, so that small creatures can still be seen inside. */
	private static final float LEAST = 14;
	/** Seconds until the way is looked at again, in case somebody else has stepped into it. */
	private static final float LOOK = 0.25f;

	/** For each corner a flat and an upright piece, the dark ones behind them first. */
	private final ColorBlock[] dark = new ColorBlock[8], bright = new ColorBlock[8];
	private final RenderedTextBlock name;
	private String told = "";
	private float time, look;
	private Char at;
	private Item item;
	private int from, to;
	private boolean clear;

	public LockMark() {
		for (int i = 0; i < 8; i++) add(dark[i] = new ColorBlock(1, 1, 0xFF000000));
		for (int i = 0; i < 8; i++) add(bright[i] = new ColorBlock(1, 1, 0xFFFFFFFF));
		name = new RenderedTextBlock("", TEXT * PixelScene.defaultZoom);
		name.zoom(1 / (float) PixelScene.defaultZoom);
		name.align(RenderedTextBlock.CENTER_ALIGN);
		add(name);
		show(false);
	}

	private void show(boolean on) {
		for (int i = 0; i < 8; i++) dark[i].visible = bright[i].visible = on;
		name.visible = on;
	}

	@Override
	public void update() {
		super.update();
		Char c = Lock.target();
		CharSprite s = c == null ? null : c.sprite;
		boolean on = s != null && s.visible;
		crosshairs(!on && !ControllerHandler.controllerActive);
		show(on);
		if (!on) {
			at = null;
			time = 0;
			return;
		}
		look(c);
		time += Game.elapsed;
		int color = clear ? GOLD : GREY;
		String text = Words.title(c.name()) + (clear ? "" : "\nNo Clear Shot");
		if (!text.equals(told)) name.text(told = text);
		name.hardlight(color);
		// Just locked on, the corners close in from further out.
		float out = OFF + SWING * (0.5f + 0.5f * (float) Math.sin(time * 5)) + Math.max(0, 6 - time * 40);
		float w = Math.max(LEAST, s.width()) + 2 * out, h = Math.max(LEAST, s.height()) + 2 * out;
		float x = s.x + (s.width() - w) / 2, y = s.y + (s.height() - h) / 2;
		for (int i = 0; i < 4; i++) {
			boolean right = (i & 1) == 1, low = i > 1;
			piece(2 * i, right ? x + w - LONG : x, low ? y + h - THICK : y, LONG, THICK, color);
			piece(2 * i + 1, right ? x + w - THICK : x, low ? y + h - LONG : y, THICK, LONG, color);
		}
		// Above the health bar, which the game puts over the creature.
		name.setPos(PixelScene.align(Camera.main, s.x + (s.width() - name.width()) / 2), PixelScene.align(Camera.main, Math.min(y, s.y - 4) - name.height() - 1));
	}

	private void piece(int i, float x, float y, float w, float h, int color) {
		float rim = 0.5f;
		dark[i].x = x - rim;
		dark[i].y = y - rim;
		dark[i].size(w + 2 * rim, h + 2 * rim);
		bright[i].x = x;
		bright[i].y = y;
		bright[i].size(w, h);
		bright[i].hardlight(color);
	}

	/** Whether the shot would get there. That takes the game a while to find out, so only when it may have changed. */
	private void look(Char c) {
		Item now = Lock.item();
		look -= Game.elapsed;
		if (c == at && now == item && c.pos == to && Dungeon.hero.pos == from && look > 0) return;
		if (c != at) time = 0;
		at = c;
		item = now;
		to = c.pos;
		from = Dungeon.hero.pos;
		look = LOOK;
		clear = Lock.cell(c, now) >= 0;
	}

	private static void crosshairs(boolean on) {
		for (QuickSlotButton b : QuickSlotButtonAccess.spdcoop$quickslots()) if (b != null) hide((((QuickSlotButtonAccess) b).spdcoop$cross()), on);
		hide(CrossAccess.spdcoop$cross(), on);
	}

	private static void hide(Image cross, boolean on) { if (cross != null) cross.visible = on; }
}
