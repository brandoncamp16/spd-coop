package spdcoop.testkit;

import com.shatteredpixel.shatteredpixeldungeon.actors.Actor;
import com.shatteredpixel.shatteredpixeldungeon.actors.Char;
import com.shatteredpixel.shatteredpixeldungeon.actors.hero.Hero;
import com.shatteredpixel.shatteredpixeldungeon.actors.mobs.Mob;
import com.shatteredpixel.shatteredpixeldungeon.actors.mobs.Pylon;
import com.shatteredpixel.shatteredpixeldungeon.actors.mobs.Tengu;
import com.shatteredpixel.shatteredpixeldungeon.actors.mobs.YogFist;
import com.shatteredpixel.shatteredpixeldungeon.levels.CityBossLevel;
import com.shatteredpixel.shatteredpixeldungeon.levels.Level;
import com.shatteredpixel.shatteredpixeldungeon.levels.PrisonBossLevel;
import com.shatteredpixel.shatteredpixeldungeon.levels.Terrain;
import com.shatteredpixel.shatteredpixeldungeon.levels.features.LevelTransition;
import com.watabou.utils.PathFinder;
import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.List;
import spdcoop.server.Room;

/** Two heroes play every boss fight from the first step inside until the way on is open. */
final class BossCheck {
	private final FallCheck f;
	private NetCheck.Client a, b;
	private Hero ha, hb;
	private Room room;

	private BossCheck(FallCheck f) { this.f = f; }

	/** The two who shut a door behind the first one in. */
	static void doors(FallCheck f) throws Exception {
		BossCheck c = new BossCheck(f);
		c.enter();
		c.tengu();
		c.king();
	}

	static void others(FallCheck f) throws Exception {
		BossCheck c = new BossCheck(f);
		c.enter();
		for (int depth : new int[] {5, 15, 25}) c.boss(depth);
	}

	private void enter() throws Exception {
		a = f.join("ann", "WARRIOR");
		b = f.join("bob", "MAGE");
		heroes();
	}

	private void heroes() {
		ha = f.hero(a);
		hb = f.hero(b);
		room = f.room(ha.id());
	}

	private void go(int depth) throws Exception {
		FallCheck.send(f.room(ha.id()), ha, depth);
		f.until(200, () -> a.snapshot.depth() == depth);
		FallCheck.send(f.room(hb.id()), hb, depth);
		f.until(200, () -> b.snapshot.depth() == depth);
		f.until(20, () -> false);
		room = f.room(ha.id());
	}

	private void put(Hero h, int cell) {
		room.withHero(h, () -> {
			h.pos = cell;
			room.level().occupyCell(h);
		});
	}

	/** Hits whatever is hostile until {@code done}, while nobody can die of it. */
	private boolean fight(int beats, java.util.function.BooleanSupplier done) throws Exception {
		int[] n = {0};
		return f.until(beats, () -> {
			for (Hero h : List.of(ha, hb)) h.HP = h.HT = 5000;
			if (++n[0] % 8 == 0) {
				Hero by = n[0] % 16 == 0 ? ha : hb;
				room.withHero(by, () -> {
					lure();
					for (Mob m : new ArrayList<>(room.level().mobs)) {
						if (m.alignment == Char.Alignment.ENEMY && room.level().mobs.contains(m)) m.damage(25, by);
					}
				});
			}
			return done.getAsBoolean();
		});
	}

	/** Yog's fists cannot be hurt beside it, so they have to follow the heroes away from it. */
	private void lure() {
		Level l = room.level();
		for (Mob m : l.mobs) {
			if (!(m instanceof YogFist) || l.distance(m.pos, l.exit() + 3 * l.width()) > 4) continue;
			for (int c = l.length() - 1; c >= 0; c--) {
				if (!l.passable[c] || Actor.findChar(c) != null || l.distance(c, l.exit() + 3 * l.width()) <= 6) continue;
				m.pos = c;
				break;
			}
		}
	}

	/** Whether both heroes stand on open floor, on different cells, with a way to each other. */
	private boolean together() {
		boolean[] ok = {false};
		room.withGlobals(() -> {
			Level l = room.level();
			PathFinder.buildDistanceMap(ha.pos, l.passable);
			ok[0] = l.passable[ha.pos] && l.passable[hb.pos] && ha.pos != hb.pos && PathFinder.distance[hb.pos] != Integer.MAX_VALUE;
		});
		return ok[0];
	}

	/** Whether both can walk from where they are to the stairs down. */
	private boolean wayOut() {
		boolean[] ok = {false};
		room.withGlobals(() -> {
			Level l = room.level();
			LevelTransition t = l.getTransition(LevelTransition.Type.REGULAR_EXIT);
			if (t == null) return;
			PathFinder.buildDistanceMap(t.cell(), l.passable);
			ok[0] = !l.locked && PathFinder.distance[ha.pos] != Integer.MAX_VALUE && PathFinder.distance[hb.pos] != Integer.MAX_VALUE;
		});
		return ok[0];
	}

	private String where() {
		int w = room.level().width();
		return "ann " + ha.pos % w + "," + ha.pos / w + ", bob " + hb.pos % w + "," + hb.pos / w + ", locked " + room.level().locked;
	}

	private PrisonBossLevel.State state() { return ((PrisonBossLevel) room.level()).state(); }

	private void tengu() throws Exception {
		go(10);
		int w = room.level().width();
		put(ha, 8 + 25 * w);
		put(hb, 12 + 25 * w);
		boolean began = state() == PrisonBossLevel.State.FIGHT_START && room.level().locked;
		int before = f.failures();
		fight(1500, () -> state() != PrisonBossLevel.State.FIGHT_START);
		f.until(20, () -> false);
		f.check("the tengu leaves his cell when he is half beaten", began && state() == PrisonBossLevel.State.FIGHT_PAUSE && f.failures() == before && together() && f.differs() == null,
				"began " + began + ", " + state() + ", " + where() + ", failures " + (f.failures() - before) + ", " + f.differs());
		if (state() != PrisonBossLevel.State.FIGHT_PAUSE) return;

		// Older versions broke off right here: he was gone and the floor stayed shut for good.
		room.withGlobals(() -> {
			set("state", PrisonBossLevel.State.FIGHT_START);
			set("tengu", null);
		});
		f.restart();
		a = f.join("ann", "WARRIOR");
		b = f.join("bob", "MAGE");
		heroes();
		f.check("a saved run that was stuck there goes on", state() == PrisonBossLevel.State.FIGHT_PAUSE && together() && f.differs() == null,
				state() + ", " + where() + ", " + f.differs());

		// Only one of them walks up the hallway, and the rest of the floor turns to rock.
		put(ha, 10 + 8 * w);
		f.until(20, () -> false);
		boolean there = false;
		for (Mob m : room.level().mobs) there |= m instanceof Tengu t && t.HP == t.HT / 2;
		f.check("everybody is in the arena for the second half", state() == PrisonBossLevel.State.FIGHT_ARENA && there && together() && f.differs() == null,
				state() + ", tengu " + there + ", " + where() + ", " + f.differs());
		fight(3000, () -> state() == PrisonBossLevel.State.WON);
		f.until(20, () -> false);
		f.check("the way on is open to everybody after the tengu", state() == PrisonBossLevel.State.WON && together() && wayOut() && f.differs() == null,
				state() + ", way out " + wayOut() + ", " + where() + ", " + f.differs());
	}

	private void set(String name, Object value) {
		try {
			Field x = PrisonBossLevel.class.getDeclaredField(name);
			x.setAccessible(true);
			x.set(room.level(), value);
		} catch (ReflectiveOperationException e) {
			throw new IllegalStateException(e);
		}
	}

	/** The king's door shuts behind the first one in as well. */
	private void king() throws Exception {
		go(20);
		Level l = room.level();
		int w = l.width(), door = -1;
		for (int c = 0; c < l.length(); c++) if (l.map[c] == Terrain.DOOR) door = c;
		put(hb, door + 2 * w);
		put(ha, door - 2 * w);
		boolean held = l instanceof CityBossLevel && !l.locked;
		put(hb, door - 3 * w);
		f.check("the king's door waits for a friend who is still outside", held && l.locked, "held " + held + ", door " + door + ", " + where());
		end(20);
	}

	private void boss(int depth) throws Exception {
		go(depth);
		Level l = room.level();
		int foe = -1;
		for (Mob m : l.mobs) if (m.alignment == Char.Alignment.ENEMY) foe = m.pos;
		int near = foe >= 0 ? foe : depth == 15 ? pylon(l) : l.exit() + 7 * l.width(); // Yog wakes when it sees somebody
		int[] at = {-1, -1};
		room.withGlobals(() -> {
			for (int i = 0; i < 2; i++) {
				for (int c = 0; c < l.length(); c++) {
					if (!l.passable[c] || l.avoid[c] || c == at[0] || Actor.findChar(c) != null) continue;
					if (at[i] < 0 || l.distance(c, near) < l.distance(at[i], near)) at[i] = c;
				}
			}
		});
		put(ha, at[0]);
		put(hb, at[1]);
		end(depth);
	}

	private static int pylon(Level l) {
		for (Mob m : l.mobs) if (m instanceof Pylon) return m.pos;
		return l.entrance();
	}

	private void end(int depth) throws Exception {
		int before = f.failures();
		boolean began = fight(400, () -> room.level().locked);
		boolean over = fight(8000, () -> !room.level().locked);
		f.until(20, () -> false);
		f.check("two heroes finish the boss of floor " + depth, began && over && together() && wayOut() && f.failures() == before && f.differs() == null,
				"began " + began + ", over " + over + ", way out " + wayOut() + ", " + where() + ", failures " + (f.failures() - before) + ", " + f.differs());
	}
}
