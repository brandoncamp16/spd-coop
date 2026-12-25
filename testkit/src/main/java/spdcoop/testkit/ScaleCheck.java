package spdcoop.testkit;

import com.shatteredpixel.shatteredpixeldungeon.Dungeon;
import com.shatteredpixel.shatteredpixeldungeon.Statistics;
import com.shatteredpixel.shatteredpixeldungeon.actors.Actor;
import com.shatteredpixel.shatteredpixeldungeon.actors.hero.Hero;
import com.shatteredpixel.shatteredpixeldungeon.actors.hero.HeroSubClass;
import com.shatteredpixel.shatteredpixeldungeon.actors.mobs.DwarfKing;
import com.shatteredpixel.shatteredpixeldungeon.actors.mobs.Goo;
import com.shatteredpixel.shatteredpixeldungeon.actors.mobs.Mob;
import com.shatteredpixel.shatteredpixeldungeon.actors.mobs.Tengu;
import com.shatteredpixel.shatteredpixeldungeon.actors.mobs.npcs.Ghost;
import com.shatteredpixel.shatteredpixeldungeon.actors.mobs.npcs.Imp;
import com.shatteredpixel.shatteredpixeldungeon.actors.mobs.npcs.Wandmaker;
import com.shatteredpixel.shatteredpixeldungeon.items.Gold;
import com.shatteredpixel.shatteredpixeldungeon.items.Heap;
import com.shatteredpixel.shatteredpixeldungeon.items.Item;
import com.shatteredpixel.shatteredpixeldungeon.items.KingsCrown;
import com.shatteredpixel.shatteredpixeldungeon.items.TengusMask;
import com.shatteredpixel.shatteredpixeldungeon.items.armor.LeatherArmor;
import com.shatteredpixel.shatteredpixeldungeon.items.armor.PlateArmor;
import com.shatteredpixel.shatteredpixeldungeon.items.quest.CorpseDust;
import com.shatteredpixel.shatteredpixeldungeon.items.quest.EscapeCrystal;
import com.shatteredpixel.shatteredpixeldungeon.items.quest.ImpStatue;
import com.shatteredpixel.shatteredpixeldungeon.items.wands.Wand;
import com.shatteredpixel.shatteredpixeldungeon.items.wands.WandOfFireblast;
import com.shatteredpixel.shatteredpixeldungeon.items.wands.WandOfMagicMissile;
import com.shatteredpixel.shatteredpixeldungeon.items.weapon.melee.Sword;
import com.shatteredpixel.shatteredpixeldungeon.levels.features.LevelTransition;
import com.shatteredpixel.shatteredpixeldungeon.scenes.GameScene;
import com.shatteredpixel.shatteredpixeldungeon.windows.WndSadGhost;
import java.util.ArrayList;
import java.util.List;
import spdcoop.net.Messages;
import spdcoop.realtime.RtHero;
import spdcoop.server.Room;
import spdcoop.server.Rules;

/** What grows with the party: how soon enemies come back, and with the rules for it, rewards and bosses. */
final class ScaleCheck {
	private final FallCheck f;
	private NetCheck.Client a, b;
	private Hero ha, hb;
	private Room room;

	private ScaleCheck(FallCheck f) { this.f = f; }

	static void play(FallCheck f) throws Exception {
		ScaleCheck c = new ScaleCheck(f);
		try {
			c.enter();
			c.respawns();
			c.ghost();
			c.wandmaker();
			c.bosses();
			c.vault();
		} finally {
			Rules.use(Rules.USUAL);
		}
	}

	private void enter() throws Exception {
		Rules.use(Rules.USUAL);
		a = f.join("ann", "WARRIOR");
		ha = f.hero(a);
		room = f.room(ha.id());
	}

	private float cooldown() {
		float[] out = {0};
		room.withHero(ha, () -> out[0] = Dungeon.level.respawnCooldown());
		return out[0];
	}

	private void go(int depth) throws Exception {
		for (NetCheck.Client c : b == null ? List.of(a) : List.of(a, b)) {
			Hero h = f.hero(c);
			FallCheck.send(f.room(h.id()), h, depth);
			f.until(200, () -> f.room(h.id()).depth() == depth);
		}
		f.until(20, () -> false);
		room = f.room(ha.id());
	}

	private static boolean near(float is, float wanted) { return Math.abs(is - wanted) < 0.02f; }

	private void respawns() throws Exception {
		go(3);
		// The clock of this computer counts in this, and the dark floors too.
		float alone = cooldown();
		b = f.join("bob", "MAGE");
		hb = f.hero(b);
		FallCheck.send(f.room(hb.id()), hb, 3);
		f.until(200, () -> f.room(hb.id()) == room);
		float two = cooldown();
		((RtHero) hb).spdcoop$afk(true);
		float away = cooldown();
		((RtHero) hb).spdcoop$afk(false);
		Rules.use(Rules.parse("respawns=normal"));
		float chosen = cooldown();
		Rules.use(Rules.USUAL);
		check("enemies come back after 2.95 turns on floor 3 for two heroes, and as in the game for one", near(two, alone * 2.95f / 50) && alone > 30 && near(away, alone) && near(chosen, alone),
				alone + " turns alone, " + two + " for two, " + away + " beside one who is AFK, " + chosen + " with the rule off");

		StairsCheck.calm(room);
		int[] limit = {0, 0};
		boolean[] seen = {false};
		List<Mob> known = new ArrayList<>();
		f.until(1600, () -> {
			for (Hero h : List.of(ha, hb)) h.HP = h.HT;
			for (Mob m : room.level().mobs) {
				if (known.contains(m)) continue;
				known.add(m);
				if (m.state == m.SLEEPING) limit[1]++;
				for (Hero h : List.of(ha, hb)) if (h.fieldOfView[m.pos]) seen[0] = true;
			}
			limit[0] = Math.max(limit[0], room.level().mobCount());
			return false;
		});
		// Three, one for each floor of the region, and up to two; a third more on a large floor.
		check("and only as many as the floor has room for, asleep and out of sight", known.size() >= 4 && limit[0] <= 11 && limit[1] == known.size() && !seen[0],
				known.size() + " came in 40 seconds, " + limit[1] + " asleep, at most " + limit[0] + " at once, seen " + seen[0]);
		go(5);
		boolean[] none = {false};
		room.withGlobals(() -> none[0] = room.level().addRespawner() == null);
		check("none come back on a boss floor", none[0], "");
	}

	private Ghost spirit() {
		Ghost g = new Ghost();
		room.withHero(ha, () -> {
			g.pos = room.level().randomRespawnCell(g);
			GameScene.add(g);
		});
		Ghost.Quest.weapon = new Sword();
		Ghost.Quest.armor = new LeatherArmor();
		return g;
	}

	/** Chooses the reward with this name in the ghost's window. */
	private void choose(NetCheck.Client c, Hero h, Ghost g, Item what) throws Exception {
		room.withHero(h, () -> GameScene.show(new WndSadGhost(g, 1)));
		f.until(200, () -> offer(c, what.title()) >= 0);
		Messages.Question first = c.question;
		if (offer(c, what.title()) >= 0) c.answer(offer(c, what.title()));
		f.until(200, () -> c.question != null && c.question != first);
		if (c.question != null && c.question != first) c.answer(c.question.usable().get(0));
		f.until(40, () -> false);
		for (int i = 0; i < 5 && c.question != null; i++) { c.answer(-1); f.until(10, () -> false); }
	}

	private static int offer(NetCheck.Client c, String want) {
		if (c.question == null) return -1;
		for (int i : c.question.usable()) if (i >= 0 && i < c.question.choices().size() && c.question.choices().get(i).contains(want)) return i;
		return -1;
	}

	private static int count(Hero h, Class<? extends Item> kind) {
		int n = 0;
		for (Item i : h.belongings.backpack) if (i.getClass() == kind) n++;
		return n;
	}

	private void ghost() throws Exception {
		go(4);
		StairsCheck.calm(room);
		Ghost g = spirit();
		choose(a, ha, g, Ghost.Quest.weapon);
		boolean one = count(ha, Sword.class) == 1 && !room.level().mobs.contains(g) && Ghost.Quest.weapon == null;
		check("the ghost rewards one hero as a rule", one, "has it " + count(ha, Sword.class));

		Rules.use(Rules.parse("rewards=each"));
		Ghost second = spirit();
		choose(a, ha, second, Ghost.Quest.weapon);
		boolean stays = count(ha, Sword.class) == 2 && room.level().mobs.contains(second);
		choose(a, ha, second, Ghost.Quest.weapon);
		boolean once = count(ha, Sword.class) == 2 && room.level().mobs.contains(second);
		choose(b, hb, second, Ghost.Quest.weapon);
		boolean each = count(hb, Sword.class) == 1 && !room.level().mobs.contains(second);
		check("with the rule for it each hero gets a reward of their own, once, and then the ghost leaves", stays && once && each && f.failures() == 0,
				"stays " + stays + ", once " + once + ", each " + each + ", failures " + f.failures());
	}

	private static int wands(Hero h) {
		int n = 0;
		for (Item i : h.belongings.backpack) if (i instanceof Wand) n++;
		return n;
	}

	/** Only one of the two has the dust. */
	private void wandmaker() throws Exception {
		Wandmaker npc = new Wandmaker();
		int[] spot = {-1};
		room.withHero(ha, () -> {
			npc.pos = spot[0] = room.level().randomRespawnCell(npc);
			GameScene.add(npc);
			new CorpseDust().collect();
			com.watabou.utils.Bundle b = new com.watabou.utils.Bundle(), node = new com.watabou.utils.Bundle();
			node.put("spawned", true);
			node.put("type", 1);
			node.put("given", true);
			node.put("wand1", new WandOfFireblast());
			node.put("wand2", new WandOfMagicMissile());
			b.put("wandmaker", node);
			Wandmaker.Quest.restoreFromBundle(b);
		});
		take(b, hb, npc);
		boolean nothing = wands(hb) == 0;
		take(a, ha, npc);
		boolean first = wands(ha) == 1 && ha.belongings.getItem(CorpseDust.class) == null && Wandmaker.Quest.wand1 != null && room.level().mobs.contains(npc);
		take(a, ha, npc);
		first &= wands(ha) == 1;
		take(b, hb, npc);
		boolean second = wands(hb) == 1 && !room.level().mobs.contains(npc);
		check("and one offering gets each hero a wand", nothing && first && second && f.failures() == 0, "before it is brought " + nothing + ", who brought it " + first + ", the friend " + second);
	}

	private void take(NetCheck.Client c, Hero h, Wandmaker npc) throws Exception {
		room.withHero(h, () -> npc.interact(h));
		if (!f.until(100, () -> c.question != null)) return;
		String want = Wandmaker.Quest.wand1 == null ? "?" : Wandmaker.Quest.wand1.title();
		Messages.Question first = c.question;
		if (offer(c, want) >= 0) {
			c.answer(offer(c, want));
			if (f.until(100, () -> c.question != null && c.question != first)) c.answer(c.question.usable().get(0));
		}
		f.until(40, () -> false);
		for (int i = 0; i < 5 && c.question != null; i++) { c.answer(-1); f.until(10, () -> false); }
	}

	private int lying(Class<? extends Item> kind) {
		int n = 0;
		for (Heap h : room.level().heaps.valueList()) for (Item i : h.items) if (i.getClass() == kind) n += i.quantity();
		return n;
	}

	private void fall(Mob boss, int cell) {
		room.withHero(ha, () -> {
			boss.pos = cell;
			GameScene.add(boss);
			boss.HP = 1;
			boss.die(ha);
		});
	}

	private void bosses() throws Exception {
		go(7);
		StairsCheck.calm(room);
		int cell = ha.pos;
		Rules.use(Rules.USUAL);
		fall(new Tengu(), cell);
		int one = lying(TengusMask.class);
		ha.subClass = HeroSubClass.BERSERKER;
		fall(new Tengu(), cell);
		int needed = lying(TengusMask.class) - one;
		hb.subClass = HeroSubClass.WARLOCK;
		fall(new Tengu(), cell);
		int none = lying(TengusMask.class) - one - needed;
		ha.subClass = hb.subClass = HeroSubClass.NONE;
		Rules.use(Rules.parse("masks=each"));
		int had = lying(TengusMask.class);
		fall(new Tengu(), cell);
		int two = lying(TengusMask.class) - had;
		check("the Tengu leaves one mask while somebody needs it, or with the rule for it one for each hero", one == 1 && needed == 1 && none == 0 && two == 2,
				one + ", then " + needed + " for the friend, then " + none + ", with the rule " + two);

		go(20);
		int crowns = lying(KingsCrown.class);
		int throne = ha.pos;
		Rules.use(Rules.USUAL);
		fall(new DwarfKing(), throne);
		int usual = lying(KingsCrown.class) - crowns;
		Rules.use(Rules.parse("masks=each"));
		fall(new DwarfKing(), throne);
		int each = lying(KingsCrown.class) - crowns - usual;
		check("and the Dwarf King as many crowns", usual == 1 && each == 2, usual + ", with the rule " + each);

		go(5);
		Goo goo = new Goo();
		Rat rat = new Rat();
		room.withHero(ha, () -> { goo.pos = rat.pos = room.level().randomRespawnCell(goo); GameScene.add(goo); GameScene.add(rat); });
		int plain = lost(goo), servant = 0;
		Rules.use(Rules.parse("bosses=party"));
		int party = lost(goo);
		servant = lost(rat);
		room.withHero(hb, () -> ((RtHero) hb).spdcoop$afk(true));
		int away = lost(goo);
		((RtHero) hb).spdcoop$afk(false);
		check("a boss lasts half as long again against two, and nothing else does", plain == 600 && party == 400 && servant == 600 && away == 600,
				"of 600 it loses " + plain + ", with the rule " + party + ", a rat " + servant + ", with one hero AFK " + away);
		room.withHero(ha, () -> { for (Mob m : new ArrayList<>(room.level().mobs)) { Actor.remove(m); room.level().mobs.remove(m); } });
	}

	private static final class Rat extends com.shatteredpixel.shatteredpixeldungeon.actors.mobs.Rat {}

	private int lost(Mob m) {
		int[] out = {0};
		room.withHero(ha, () -> {
			m.HP = m.HT = 5000;
			for (int i = 0; i < 20; i++) m.damage(30, new Gold());
			out[0] = 5000 - m.HP;
		});
		return out[0];
	}

	/** Two heroes come out of the imp's vault, one long after the other. */
	private void vault() throws Exception {
		go(17);
		StairsCheck.calm(room);
		boolean[] shut = {false, false, false, false}, statue = {false, false};
		Rules.use(Rules.USUAL);
		room.withHero(ha, () -> {
			Imp.Quest.reset();
			com.watabou.utils.Bundle b = new com.watabou.utils.Bundle(), node = new com.watabou.utils.Bundle();
			node.put("spawned", true);
			node.put("old_quest", false);
			node.put("given", true);
			node.put("reward_options", new ArrayList<Item>());
			b.put("demon", node);
			Imp.Quest.restoreFromBundle(b);
			Statistics.questScores[3] = 0;
			shut[0] = !asks(a, ha);
		});
		f.until(20, () -> false);
		Rules.use(Rules.parse("rewards=each"));
		PlateArmor own = new PlateArmor();
		Sword left = new Sword();
		int swords = lying(Sword.class);
		room.withHero(ha, () -> {
			EscapeCrystal c = new EscapeCrystal();
			c.storeHeroBelongings(ha);
			c.collect();
			new ImpStatue().collect();
			own.collect();
			left.collect();
			leave(c, own);
		});
		// Without a beat in between: the test's own windows load the run anew in this same process.
		boolean took = count(ha, PlateArmor.class) == 1 && lying(Sword.class) == swords + 1 && Imp.Quest.isCompleted() && Statistics.questScores[3] == 4000;
		room.withHero(ha, () -> shut[1] = !asks(a, ha));
		room.withHero(hb, () -> {
			shut[2] = !asks(b, hb);
			statue[0] = spdcoop.server.headless.Stage.rewards.statue();
			spdcoop.server.headless.Stage.rewards.vaultScore(1000);
		});
		int score = Statistics.questScores[3];
		Rules.use(Rules.USUAL);
		room.withHero(hb, () -> shut[3] = !asks(b, hb));
		check("the vault stays open for whoever has not been in it, who finds what was left", !shut[0] && took && shut[1] && !shut[2] && shut[3] && statue[0] && score == 4000 && f.failures() == 0,
				"open at first " + !shut[0] + ", one thing out and the rest left " + took + " (" + count(ha, PlateArmor.class) + " armor, " + (lying(Sword.class) - swords) + " swords, completed " + Imp.Quest.isCompleted() + "), closed to ann " + shut[1] + ", to bob " + shut[2] + ", without the rule " + shut[3] + ", statue " + statue[0] + ", score " + score);
		f.until(40, () -> false);
	}

	/** Whether the way into the vault asks this hero to come in. */
	private boolean asks(NetCheck.Client c, Hero h) {
		var before = spdcoop.server.headless.Stage.asker;
		boolean[] asked = {false};
		spdcoop.server.headless.Stage.asker = new spdcoop.server.headless.Stage.Asker() {
			@Override public void cell(com.shatteredpixel.shatteredpixeldungeon.scenes.CellSelector.Listener l) {}
			@Override public void item(com.shatteredpixel.shatteredpixeldungeon.windows.WndBag.ItemSelector s) {}
			@Override public void window(com.shatteredpixel.shatteredpixeldungeon.ui.Window w) { asked[0] = true; }
		};
		try {
			room.level().activateTransition(h, new LevelTransition(room.level(), h.pos, LevelTransition.Type.BRANCH_EXIT, 17, 1, LevelTransition.Type.BRANCH_ENTRANCE));
		} finally {
			spdcoop.server.headless.Stage.asker = before;
		}
		return asked[0];
	}

	private static void leave(EscapeCrystal c, Item keeps) {
		try {
			var m = EscapeCrystal.class.getDeclaredMethod("leaveVault", Item.class, int.class);
			m.setAccessible(true);
			m.invoke(c, keeps, 4000);
		} catch (ReflectiveOperationException e) {
			throw new IllegalStateException(e);
		}
	}

	private void check(String what, boolean ok, String detail) { f.check(what, ok, detail); }
}
