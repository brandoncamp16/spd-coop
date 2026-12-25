package spdcoop.realtime;

import com.shatteredpixel.shatteredpixeldungeon.Dungeon;
import com.shatteredpixel.shatteredpixeldungeon.SPDSettings;
import com.shatteredpixel.shatteredpixeldungeon.actors.Char;
import com.shatteredpixel.shatteredpixeldungeon.scenes.PixelScene;
import com.shatteredpixel.shatteredpixeldungeon.sprites.CharSprite;
import com.shatteredpixel.shatteredpixeldungeon.ui.InventoryPane;
import com.shatteredpixel.shatteredpixeldungeon.ui.MenuPane;
import com.shatteredpixel.shatteredpixeldungeon.ui.QuickSlotButton;
import com.shatteredpixel.shatteredpixeldungeon.ui.StatusPane;
import com.shatteredpixel.shatteredpixeldungeon.ui.Toast;
import com.watabou.input.ControllerHandler;
import com.watabou.noosa.Camera;
import com.watabou.noosa.Game;
import com.watabou.noosa.Gizmo;
import com.watabou.utils.PointF;
import java.util.ArrayList;
import java.util.List;
import spdcoop.api.Controls;
import spdcoop.realtime.logic.Reveal;
import spdcoop.realtime.logic.Reveal.Box;
import spdcoop.realtime.mixin.QuickSlotButtonAccess;
import spdcoop.realtime.mixin.SelectorAccess;

/**
 * Moves the view when the enemy that is locked on is off the screen or behind the interface, and back to the
 * hero afterwards. With modern controls only. Not for the mouse, which points at what it sees, and never against the player's own dragging.
 */
public final class TargetView extends Gizmo {
	private static final float MARGIN = 8, SPEED = 5, BACK = 1;
	/** The player has moved the view while this enemy was locked on. */
	private static boolean dragged;

	private final StatusPane status;
	private final InventoryPane pane;
	private final MenuPane menu;
	private Char at;
	/** The middle of the view that we asked for, or null while it is the game's own. */
	private PointF asked;
	private float since;

	public TargetView(StatusPane status, InventoryPane pane, MenuPane menu) {
		this.status = status;
		this.pane = pane;
		this.menu = menu;
		dragged = false;
	}

	public static void dragged() { dragged = true; }

	@Override
	public void update() {
		Camera c = Camera.main;
		CharSprite hero = Dungeon.hero == null ? null : Dungeon.hero.sprite;
		if (c == null || hero == null) return;
		if (asked != null && (dragged || c.followTarget() != null)) asked = null; // somebody else moves it now
		Char foe = Controls.modern && (ControllerHandler.controllerActive || Ranged.aims()) ? Lock.target() : null;
		if (foe != at) dragged = false;
		at = foe;
		if (foe == null || foe.sprite == null) {
			// Not between two throws in a row.
			if (asked != null && (since += Game.elapsed) >= BACK) {
				asked = null;
				c.panFollow(hero, SPEED);
			}
			return;
		}
		since = 0;
		if (dragged) return;
		PointF middle = asked != null ? asked : new PointF(c.scroll.x + c.width / 2f, c.scroll.y + c.height / 2f);
		Reveal.Shift s = Reveal.shift(box(foe.sprite, c, middle), box(hero, c, middle), new Box(0, 0, Game.width, Game.height), front(), MARGIN * c.zoom);
		if (s == Reveal.Shift.NONE) return;
		asked = new PointF(middle.x - s.x() / c.zoom, middle.y - s.y() / c.zoom);
		// The game adds its own offset to where it is sent.
		c.panTo(new PointF(asked.x - c.centerOffset.x, asked.y - c.centerOffset.y), SPEED);
	}

	/** Where a creature is on the screen once the view has its middle there. */
	private static Box box(CharSprite s, Camera c, PointF middle) {
		return new Box((s.x - middle.x + c.width / 2f) * c.zoom + c.x, (s.y - middle.y + c.height / 2f) * c.zoom + c.y, s.width() * c.zoom, s.height() * c.zoom);
	}

	/** Everything of the interface that a creature could be behind. */
	private List<Box> front() {
		List<Box> out = new ArrayList<>();
		float right = PixelScene.uiCamera.width;
		boolean large = SPDSettings.interfaceSize() > 0;
		// The portrait with its bars and the two boxes beside it. The pane says it is as wide as the screen.
		ui(out, status.left(), status.top(), large ? 208 : 90, large ? 39 : 42);
		ui(out, menu.left(), menu.top(), right - menu.left(), 40);
		Toast prompt = Game.scene() instanceof SelectorAccess g ? g.spdcoop$prompt() : null;
		if (prompt != null && prompt.isVisible()) ui(out, prompt.left(), prompt.top(), prompt.width(), prompt.height());
		if (pane != null && pane.visible) ui(out, pane.left(), pane.top(), pane.width(), pane.height());
		float left = right, top = 0, height = 0;
		for (QuickSlotButton b : QuickSlotButtonAccess.spdcoop$quickslots()) {
			if (b == null || !b.visible) continue;
			left = Math.min(left, b.left());
			top = height == 0 ? b.top() : Math.min(top, b.top());
			height = Math.max(height, b.height());
		}
		if (height > 0) ui(out, large ? left : 0, top, right, large && pane != null && pane.visible ? pane.top() - top : PixelScene.uiCamera.height - top);
		return out;
	}

	private static void ui(List<Box> out, float x, float y, float w, float h) {
		float zoom = PixelScene.uiCamera.zoom;
		out.add(new Box(x * zoom, y * zoom, w * zoom, h * zoom));
	}
}
