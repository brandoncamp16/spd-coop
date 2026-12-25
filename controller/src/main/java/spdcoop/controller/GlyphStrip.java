package spdcoop.controller;

import com.shatteredpixel.shatteredpixeldungeon.Dungeon;
import com.shatteredpixel.shatteredpixeldungeon.SPDSettings;
import com.shatteredpixel.shatteredpixeldungeon.actors.Char;
import com.shatteredpixel.shatteredpixeldungeon.scenes.GameScene;
import com.shatteredpixel.shatteredpixeldungeon.scenes.PixelScene;
import com.shatteredpixel.shatteredpixeldungeon.ui.ActionIndicator;
import com.shatteredpixel.shatteredpixeldungeon.ui.InventoryPane;
import com.shatteredpixel.shatteredpixeldungeon.ui.RadialMenu;
import com.shatteredpixel.shatteredpixeldungeon.ui.RenderedTextBlock;
import com.shatteredpixel.shatteredpixeldungeon.ui.StatusPane;
import com.shatteredpixel.shatteredpixeldungeon.ui.Window;
import com.shatteredpixel.shatteredpixeldungeon.windows.WndBag;
import com.shatteredpixel.shatteredpixeldungeon.windows.WndTabbed;
import com.watabou.input.ControllerHandler;
import com.watabou.noosa.ColorBlock;
import com.watabou.noosa.Game;
import com.watabou.noosa.Group;
import com.watabou.noosa.ui.Component;
import java.util.ArrayList;
import java.util.List;
import spdcoop.api.AttackMode;
import spdcoop.api.ClassItem;
import spdcoop.api.Controls;
import spdcoop.api.HeroControl;
import spdcoop.api.HeroControls;
import spdcoop.api.RangedMenu;
import spdcoop.controller.logic.PadAction;
import spdcoop.controller.logic.PadNames;
import spdcoop.controller.logic.PadTips;
import spdcoop.controller.mixin.GameSceneAccess;
import spdcoop.controller.mixin.GameToolbarAccess;
import spdcoop.controller.mixin.InventoryPaneAccess;
import spdcoop.controller.mixin.StatusPaneAccess;
import spdcoop.controller.mixin.WndBagAccess;
import spdcoop.controller.sdl.PadDevice;

/**
 * A row along the bottom of the dungeon with the controller's buttons and what they do right now. It has
 * the bottom of the screen to itself: the toolbar, the inventory and a status pane down there move up.
 */
public final class GlyphStrip extends Group {
	private static final float HEIGHT = 11, GAP = 6, EDGE = 3, OFF = 0.35f;
	/** A controller has been used. Touching the mouse afterwards does not take the row away again. */
	private static boolean used;

	private final float bottom;
	private String made = "";
	private boolean raised;

	/** @param inset what the screen itself keeps free at the bottom */
	public GlyphStrip(float inset) { bottom = PixelScene.uiCamera.height - inset; }

	@Override
	public void update() {
		super.update();
		used |= ControllerHandler.controllerActive;
		PadDevice d = used && PadSettings.glyphs() ? Pads.device() : null;
		visible = d != null && Dungeon.hero != null && Dungeon.level != null;
		if (visible || raised) raise(visible ? HEIGHT : 0);
		raised = visible;
		if (!visible) {
			if (!made.isEmpty()) clear();
			made = "";
			return;
		}
		List<PadTips.Tip> tips = tips();
		PadNames.Family family = Pads.family(d);
		StringBuilder now = new StringBuilder(d.profile()).append(family);
		for (PadTips.Tip t : tips) {
			now.append(t.off() ? '~' : '|').append(t.label());
			for (PadAction a : t.buttons()) now.append(' ').append(Pads.input(a));
		}
		if (now.toString().equals(made)) return;
		made = now.toString();
		build(tips, family, d.known());
	}

	private void build(List<PadTips.Tip> tips, PadNames.Family family, boolean known) {
		clear();
		ColorBlock back = new ColorBlock(PixelScene.uiCamera.width, HEIGHT, 0xAA000000);
		back.y = bottom - HEIGHT;
		add(back);
		List<List<PadGlyph>> glyphs = new ArrayList<>();
		List<RenderedTextBlock> labels = new ArrayList<>();
		List<Float> widths = new ArrayList<>();
		List<Boolean> off = new ArrayList<>();
		for (PadTips.Tip t : tips) {
			List<PadGlyph> row = new ArrayList<>();
			float w = 0;
			for (PadAction a : t.buttons()) {
				PadGlyph g = PadGlyph.of(Pads.input(a), family, known);
				if (g == null) continue;
				row.add(g);
				w += g.width() + 1;
			}
			if (row.isEmpty()) continue; // no button does this
			RenderedTextBlock label = PixelScene.renderTextBlock(t.label(), 6);
			glyphs.add(row);
			off.add(t.off());
			labels.add(label);
			widths.add(w + 1 + label.width());
		}
		int fit = PadTips.fitting(widths, GAP, PixelScene.uiCamera.width - 2 * EDGE);
		float x = EDGE;
		for (int i = 0; i < labels.size(); i++) {
			RenderedTextBlock label = labels.get(i);
			if (i >= fit) {
				label.destroy();
				continue;
			}
			if (off.get(i)) label.alpha(OFF);
			for (PadGlyph g : glyphs.get(i)) {
				if (off.get(i)) g.alpha(OFF);
				g.x = x;
				g.y = bottom - HEIGHT + 1;
				PixelScene.align(g);
				add(g);
				x += g.width() + 1;
			}
			label.setPos(x + 1, bottom - HEIGHT + (HEIGHT - label.height()) / 2);
			PixelScene.align(label);
			add(label);
			x += 1 + label.width() + GAP;
		}
	}

	private static List<PadTips.Tip> tips() {
		Char foe = Foes.best();
		HeroControl control = HeroControls.get();
		Boolean auto = control != null && control.realTime() ? control.attackMode() == AttackMode.AUTO : null;
		List<PadTips.Tip> tips = PadTips.list(place(), foe != null, foe != null && Dungeon.hero.canAttack(foe), auto, ActionIndicator.action != null || ClassItem.of(Dungeon.hero) != null, Controls.modern, Pads.driver().paneState());
		boolean others = control != null && control.watching();
		// With the wheel only there is no row of slots to go along.
		return tips.stream().filter(t -> (others || !t.label().equals(PadTips.OTHERS)) && !(PadSettings.wheel() && t.label().equals("Quickslots"))).toList();
	}

	private static PadTips.Place place() {
		Window w = PadDriver.topWindow(Game.scene());
		if (w instanceof ItemWheel i) return i.putting() ? PadTips.Place.PUTTING : PadTips.Place.WHEEL;
		if (w instanceof RangedMenu) return PadTips.Place.RANGED;
		if (w instanceof RadialMenu) return PadTips.Place.HEALING;
		if (w instanceof WndBag b) return ((WndBagAccess) b).spdcoop$selector() == null ? PadTips.Place.BAG : PadTips.Place.TABS;
		if (w != null) return w instanceof WndTabbed ? PadTips.Place.TABS : PadTips.Place.WINDOW;
		if (!Dungeon.hero.isAlive()) return PadTips.Place.FALLEN;
		if (GameSceneAccess.spdcoop$cellSelector() != null && PadDriver.aiming()) return PadDriver.examining() ? PadTips.Place.EXAMINING : PadTips.Place.AIMING;
		if (Pads.driver().putting()) return PadTips.Place.PUTTING;
		if (Pads.inPane()) {
			InventoryPane pane = InventoryPaneAccess.spdcoop$instance();
			return pane != null && pane.isSelecting() ? PadTips.Place.CHOOSING : PadTips.Place.PANE;
		}
		if (!PadCursor.shown()) return PadTips.Place.WALKING;
		ToolRow.Tool tool = ToolRow.under();
		return tool != null && tool.slot() >= 0 ? PadTips.Place.SLOT : PadTips.Place.CURSOR;
	}

	/** Keeps everything at the bottom this far up; the game puts the toolbar back when the inventory opens. */
	private void raise(float by) {
		if (!(Game.scene() instanceof GameToolbarAccess scene)) return;
		float under = bottom - by;
		boolean moved = false;
		InventoryPane pane = InventoryPaneAccess.spdcoop$instance();
		if (pane != null) {
			moved = put(pane, under);
			if (pane.visible) under = pane.top();
		}
		moved |= put(scene.spdcoop$toolbar(), under);
		if (SPDSettings.interfaceSize() > 0) moved |= put(scene.spdcoop$status(), bottom - by);
		if (moved) GameScene.layoutTags();
	}

	private static boolean put(Component c, float under) {
		if (c == null) return false;
		float h = c instanceof StatusPane ? 39 : c.height(); // the pane does not know its own height
		if (Math.abs(c.top() + h - under) < 0.01f) return false;
		c.setPos(c.left(), under - h);
		if (c instanceof StatusPaneAccess s) s.spdcoop$lastLevel(-1); // the number only moves when it is written
		return true;
	}
}
