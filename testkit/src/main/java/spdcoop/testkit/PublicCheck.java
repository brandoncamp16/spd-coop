package spdcoop.testkit;

import com.shatteredpixel.shatteredpixeldungeon.Dungeon;
import com.shatteredpixel.shatteredpixeldungeon.actors.hero.Hero;
import com.shatteredpixel.shatteredpixeldungeon.actors.mobs.Goo;
import com.shatteredpixel.shatteredpixeldungeon.actors.mobs.Mob;
import com.shatteredpixel.shatteredpixeldungeon.items.Gold;
import com.shatteredpixel.shatteredpixeldungeon.items.Heap;
import com.shatteredpixel.shatteredpixeldungeon.items.Item;
import com.shatteredpixel.shatteredpixeldungeon.items.keys.GoldenKey;
import com.shatteredpixel.shatteredpixeldungeon.items.potions.PotionOfStrength;
import com.shatteredpixel.shatteredpixeldungeon.items.scrolls.ScrollOfUpgrade;
import com.shatteredpixel.shatteredpixeldungeon.levels.features.LevelTransition;
import com.shatteredpixel.shatteredpixeldungeon.scenes.InterlevelScene;
import com.watabou.noosa.Game;
import java.util.ArrayList;
import java.util.List;
import spdcoop.server.Room;
import spdcoop.server.Rules;

/** A public dungeon: things, chests and bosses come back, and a hero who is lost for good is followed by another. */
final class PublicCheck {
	private final FallCheck f;

	private PublicCheck(FallCheck f) { this.f = f; }

	static void play(FallCheck f) throws Exception {
		Rules.use(Rules.parse("public=yes"));
		try {
			new PublicCheck(f).all();
		} finally {
			Rules.use(Rules.USUAL);
		}
	}

	private static int lying(Room room) {
		int n = 0;
		for (Heap h : room.level().heaps.valueList()) if (h.type != Heap.Type.FOR_SALE) n++;
		return n;
	}

	private void go(Hero h, int depth, int pos) throws Exception {
		f.room(h.id()).withHero(h, () -> {
			InterlevelScene.mode = InterlevelScene.Mode.RETURN;
			InterlevelScene.returnDepth = depth;
			InterlevelScene.returnBranch = 0;
			InterlevelScene.returnPos = pos;
			Game.switchScene(InterlevelScene.class);
		});
		f.until(200, () -> f.room(h.id()).depth() == depth);
	}

	/** Lets this much time pass on a floor where nothing can happen to anybody. */
	private void pass(Room room, float seconds) throws Exception {
		f.until((int) (seconds * 40), () -> {
			for (Hero h : room.heroes()) h.HP = h.HT;
			return false;
		});
	}

	private void all() throws Exception {
		NetCheck.Client a = f.join("ann", "WARRIOR");
		Hero ha = f.hero(a);
		go(ha, 3, -1);
		Room third = f.room(ha.id());
		StairsCheck.calm(third);

		int made = lying(third);
		third.withHero(ha, () -> { for (Heap h : new ArrayList<>(third.level().heaps.valueList())) if (h.type != Heap.Type.FOR_SALE) h.destroy(); });
		pass(third, 4.5f);
		int early = lying(third);
		pass(third, 1);
		int first = lying(third);
		pass(third, 5);
		int second = lying(third);
		pass(third, Math.max(0, (made - second) / 3f) * 5 + 6);
		int full = lying(third);
		List<String> rare = new ArrayList<>();
		for (Heap h : third.level().heaps.valueList()) for (Item i : h.items) if (i instanceof PotionOfStrength || i instanceof ScrollOfUpgrade) rare.add(i.name());
		check("things come back three at a time every five seconds, up to as many as there were", made > 3 && early == 0 && first == Math.min(3, made) && second == Math.min(6, made) && full == made && rare.isEmpty(),
				"made with " + made + ", then " + early + ", " + first + ", " + second + ", " + full + (rare.isEmpty() ? "" : ", rare " + rare));

		int chests = count(third, Heap.Type.LOCKED_CHEST), keys = keys(third);
		third.withHero(ha, () -> {
			Heap h = Dungeon.level.drop(new Gold(1), ha.pos);
			h.type = Heap.Type.LOCKED_CHEST;
			h.open(ha);
		});
		pass(third, 19);
		int before = count(third, Heap.Type.LOCKED_CHEST) - chests;
		pass(third, 2);
		check("twenty seconds after a locked chest was opened there is another, with a key", before == 0 && count(third, Heap.Type.LOCKED_CHEST) == chests + 1 && keys(third) == keys + 1,
				before + " early, then " + (count(third, Heap.Type.LOCKED_CHEST) - chests) + " and " + (keys(third) - keys) + " keys");

		int[] cool = {0, 0};
		third.withHero(ha, () -> cool[0] = Math.round(Dungeon.level.respawnCooldown() * 100));
		go(ha, 1, -1);
		Room top = f.room(ha.id());
		StairsCheck.calm(top);
		pass(top, 25);
		int enemies = top.level().mobCount();
		check("enemies come back a quarter sooner even for one hero, and on the first floor too", cool[0] >= 145 && cool[0] <= 222 && enemies >= 4 && enemies <= 8, cool[0] / 100f + " turns on floor 3, " + enemies + " on the first floor");

		boss(a, ha);
		lost(a);
	}

	private static int count(Room room, Heap.Type type) {
		int n = 0;
		for (Heap h : room.level().heaps.valueList()) if (h.type == type) n++;
		return n;
	}

	private static int keys(Room room) {
		int n = 0;
		for (Heap h : room.level().heaps.valueList()) for (Item i : h.items) if (i instanceof GoldenKey) n++;
		return n;
	}

	private static Mob goo(Room room) {
		for (Mob m : room.level().mobs) if (m instanceof Goo) return m;
		return null;
	}

	private void boss(NetCheck.Client a, Hero ha) throws Exception {
		go(ha, 5, -1);
		Room fifth = f.room(ha.id());
		ha.HP = ha.HT = 5000;
		fifth.withHero(ha, () -> {
			Mob goo = goo(fifth);
			fifth.level().seal();
			goo.HP = 1;
			goo.damage(100, new Gold());
		});
		boolean dead = goo(fifth) == null;
		f.until(1400, () -> { ha.HP = ha.HT; return false; });
		boolean waits = f.room(ha.id()) == fifth;
		go(ha, 4, -1);
		f.until(200, () -> a.lines.toString().contains("stirs again on floor 5"));
		boolean told = a.lines.toString().contains("stirs again on floor 5");
		// From below, where the way in is on the wrong side of him.
		go(ha, 6, -1);
		f.room(ha.id()).withHero(ha, () -> {
			InterlevelScene.mode = InterlevelScene.Mode.ASCEND;
			InterlevelScene.curTransition = Dungeon.level.getTransition(LevelTransition.Type.REGULAR_ENTRANCE);
			Game.switchScene(InterlevelScene.class);
		});
		f.until(200, () -> f.room(ha.id()).depth() == 5);
		Room again = f.room(ha.id());
		int[] far = {99};
		again.withHero(ha, () -> far[0] = again.level().distance(ha.pos, again.level().entrance()));
		check("a boss is back once everybody has left his floor, and whoever comes up stands at the entrance", dead && waits && told && again != fifth && goo(again) != null && far[0] <= 1 && f.failures() == 0,
				"dead " + dead + ", floor stays while a hero is there " + waits + ", told " + told + ", new floor " + (again != fifth) + ", boss " + (goo(again) != null) + ", from the entrance " + far[0]);
	}

	/** Falling on a boss floor with nobody there is the end of a hero, and not of the dungeon. */
	private void lost(NetCheck.Client a) throws Exception {
		NetCheck.Client b = f.join("bob", "MAGE");
		Hero hb = f.hero(b), ha = f.hero(a);
		boolean top = f.room(hb.id()).depth() == 1;
		Room fifth = f.room(ha.id());
		int was = a.floors;
		fifth.withHero(ha, () -> ha.damage(99999, new Gold()));
		boolean told = f.until(100, () -> a.lines.toString().contains("this hero is lost"));
		f.until(500, () -> a.floors > was);
		f.until(100, () -> f.room(a.own.id()) != null);
		Hero next = null;
		// The greeting told of the first hero; the floor tells of this one.
		for (Hero h : f.room(hb.id()).heroes()) if (h.id() == a.own.id()) next = h;
		boolean fresh = next != null && next != ha && next.isAlive() && f.room(next.id()).depth() == 1 && next.lvl == 1;
		f.until(20, () -> false);
		boolean on = f.hero(b) == hb;
		check("a hero lost for good is followed by a new one on the first floor, and the others play on", top && told && fresh && on && f.failures() == 0,
				"newcomers start at the top " + top + ", told " + told + ", fresh " + fresh + ", the friend plays on " + on);
	}

	private void check(String what, boolean ok, String detail) { f.check(what, ok, detail); }
}
