package spdcoop.realtime;

import com.shatteredpixel.shatteredpixeldungeon.Dungeon;
import com.shatteredpixel.shatteredpixeldungeon.actors.Actor;
import com.shatteredpixel.shatteredpixeldungeon.actors.Char;
import com.shatteredpixel.shatteredpixeldungeon.actors.hero.Hero;
import com.shatteredpixel.shatteredpixeldungeon.ui.AttackIndicator;
import spdcoop.api.AttackMode;
import spdcoop.api.HeroControl;

/** Solo play: input acts on the local hero straight away. */
public final class SoloControl implements HeroControl {
	@Override
	public void move(int dx, int dy) {
		Hero h = Dungeon.hero;
		if (h == null || Dungeon.level == null) return;
		int cell = h.pos + Integer.signum(dx) + Integer.signum(dy) * Dungeon.level.width();
		if (cell == h.pos) return;
		if (NextInput.applies() && NextInput.busy(h)) NextInput.click(cell);
		else if (h.ready && h.handle(cell)) h.next();
	}

	@Override
	public void attack(boolean pressed) {
		Combat.held = pressed;
		Hero h = Dungeon.hero;
		if (pressed && h instanceof RtHero x && RealTime.active()) x.spdcoop$presses().press(RealTime.world(), x.spdcoop$tapped());
	}

	@Override
	public void target(int actorId) {
		Hero h = Dungeon.hero;
		if (h == null) return;
		RtHero x = (RtHero) h;
		x.spdcoop$tapped(actorId);
		// Mid-fight this switches enemies. Otherwise it only aims: the player still strikes first.
		if (x.spdcoop$current() >= 0) x.spdcoop$current(actorId);
		Actor a = actorId < 0 ? null : Actor.findById(actorId);
		if (a instanceof Char c) AttackIndicator.target(c);
	}

	@Override public void heal() { Heal.press(); }
	@Override public void healWheel() { HealWheel.open(); }
	@Override public void ranged() { Ranged.press(); }
	@Override public boolean rangedAgain() { return Ranged.pressAgain(); }
	@Override public void rangedWheel() { RangedWheel.open(); }
	@Override public boolean rangedAims() { return Ranged.aims(); }
	@Override public boolean locksOn() { return Ranged.locksOn(); }
	@Override public boolean classItem() { return ClassButton.press(); }
	@Override public void attackMode(AttackMode mode) { Settings.attackMode(mode); }
	@Override public AttackMode attackMode() { return Settings.attackMode(); }
	@Override public boolean realTime() { return RealTime.active(); }
}
