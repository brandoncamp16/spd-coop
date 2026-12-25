package spdcoop.controller;

import com.shatteredpixel.shatteredpixeldungeon.Dungeon;
import com.shatteredpixel.shatteredpixeldungeon.actors.Actor;
import com.shatteredpixel.shatteredpixeldungeon.actors.Char;
import com.shatteredpixel.shatteredpixeldungeon.actors.mobs.Mob;
import com.shatteredpixel.shatteredpixeldungeon.ui.QuickSlotButton;
import com.watabou.input.ControllerHandler;
import com.watabou.noosa.Camera;
import com.watabou.utils.PointF;
import java.util.ArrayList;
import java.util.List;
import spdcoop.api.HeroControl;
import spdcoop.api.HeroControls;
import spdcoop.api.TargetStep;
import spdcoop.controller.logic.TargetCycle;
import spdcoop.controller.mixin.ActorAccess;

/** The enemies in sight, and which of them the player means. */
public final class Foes {
	private static int picked = -1;

	private Foes() {}

	static boolean inSight(Char c) {
		return c != null && c.isAlive() && c.alignment == Char.Alignment.ENEMY && c.invisible <= 0
				&& ActorAccess.spdcoop$chars().contains(c) && Dungeon.level.heroFOV[c.pos];
	}

	/** Visible living enemies, as offsets from the hero. */
	public static List<TargetStep.Foe> all() {
		List<TargetStep.Foe> out = new ArrayList<>();
		if (Dungeon.level == null || Dungeon.hero == null) return out;
		int w = Dungeon.level.width(), at = Dungeon.hero.pos;
		for (Mob m : new ArrayList<>(Dungeon.level.mobs))
			if (inSight(m)) out.add(new TargetStep.Foe(m.id(), m.pos % w - at % w, m.pos / w - at / w));
		return out;
	}

	/** The enemy the player picked, else the last one aimed at, else the nearest. Null if none is in sight. */
	static Char best() {
		if (Dungeon.level == null || Dungeon.hero == null) return null;
		if (picked >= 0 && Actor.findById(picked) instanceof Char c && inSight(c)) return c;
		if (inSight(QuickSlotButton.lastTarget)) return QuickSlotButton.lastTarget;
		return nearest();
	}

	/** Who an item is aimed at to begin with: the enemy the player picked, else the nearest. */
	static Char toAim() {
		if (Dungeon.level == null || Dungeon.hero == null) return null;
		return picked >= 0 && Actor.findById(picked) instanceof Char c && inSight(c) ? c : nearest();
	}

	/** One of them is under the cursor. */
	static boolean underCursor() {
		if (Dungeon.level == null || Dungeon.hero == null || !PadCursor.shown() || Camera.main == null) return false;
		PointF s = ControllerHandler.getControllerPointerPos(), p = Camera.main.screenToCamera((int) s.x, (int) s.y);
		for (Mob m : Dungeon.level.mobs) {
			if (!inSight(m) || m.sprite == null) continue;
			if (p.x >= m.sprite.x - 1 && p.x <= m.sprite.x + m.sprite.width() + 1 && p.y >= m.sprite.y - 1 && p.y <= m.sprite.y + m.sprite.height() + 1) return true;
		}
		return false;
	}

	private static Mob nearest() {
		Mob near = null;
		for (Mob m : Dungeon.level.mobs)
			if (inSight(m) && (near == null || Dungeon.level.distance(m.pos, Dungeon.hero.pos) < Dungeon.level.distance(near.pos, Dungeon.hero.pos))) near = m;
		return near;
	}

	/** Picks the next enemy in that direction, or returns null if there is none. */
	static Char next(int dir) { return pick(TargetCycle.step(all(), picked, dir)); }

	/** Picks the nearest enemy that way from the hero. */
	static Char first(float x, float y) { return pick(TargetStep.first(all(), x, y)); }

	/** Goes on that way from the enemy that is aimed at. */
	static Char toward(float x, float y) {
		Char now = best();
		return pick(TargetStep.next(all(), now == null ? -1 : now.id(), x, y));
	}

	private static Char pick(int id) {
		if (id < 0 || !(Actor.findById(id) instanceof Char c)) return null;
		if (id != picked) Pads.tick();
		picked = id;
		QuickSlotButton.target(c);
		HeroControl control = HeroControls.get();
		if (control != null && control.realTime()) control.target(id);
		return c;
	}
}
