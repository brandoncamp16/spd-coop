package spdcoop.testkit;

import com.shatteredpixel.shatteredpixeldungeon.Dungeon;
import com.shatteredpixel.shatteredpixeldungeon.actors.Actor;
import com.shatteredpixel.shatteredpixeldungeon.actors.Char;
import com.shatteredpixel.shatteredpixeldungeon.actors.blobs.Blob;
import com.shatteredpixel.shatteredpixeldungeon.actors.buffs.Buff;
import com.shatteredpixel.shatteredpixeldungeon.actors.hero.Hero;
import com.shatteredpixel.shatteredpixeldungeon.actors.hero.HeroClass;
import com.shatteredpixel.shatteredpixeldungeon.actors.hero.HeroSubClass;
import com.shatteredpixel.shatteredpixeldungeon.actors.mobs.DM300;
import com.shatteredpixel.shatteredpixeldungeon.actors.mobs.DwarfKing;
import com.shatteredpixel.shatteredpixeldungeon.actors.mobs.Elemental;
import com.shatteredpixel.shatteredpixeldungeon.actors.mobs.Goo;
import com.shatteredpixel.shatteredpixeldungeon.actors.mobs.Mob;
import com.shatteredpixel.shatteredpixeldungeon.actors.mobs.Tengu;
import com.shatteredpixel.shatteredpixeldungeon.actors.mobs.npcs.Blacksmith;
import com.shatteredpixel.shatteredpixeldungeon.actors.mobs.npcs.Ghost;
import com.shatteredpixel.shatteredpixeldungeon.actors.mobs.npcs.Imp;
import com.shatteredpixel.shatteredpixeldungeon.actors.mobs.npcs.RatKing;
import com.shatteredpixel.shatteredpixeldungeon.actors.mobs.npcs.Shopkeeper;
import com.shatteredpixel.shatteredpixeldungeon.actors.mobs.npcs.Wandmaker;
import com.shatteredpixel.shatteredpixeldungeon.items.Amulet;
import com.shatteredpixel.shatteredpixeldungeon.items.Ankh;
import com.shatteredpixel.shatteredpixeldungeon.items.quest.CorpseDust;
import com.shatteredpixel.shatteredpixeldungeon.items.quest.Embers;
import com.shatteredpixel.shatteredpixeldungeon.items.quest.EscapeCrystal;
import com.shatteredpixel.shatteredpixeldungeon.items.quest.GooBlob;
import com.shatteredpixel.shatteredpixeldungeon.items.quest.MetalShard;
import com.shatteredpixel.shatteredpixeldungeon.ui.Window;
import com.shatteredpixel.shatteredpixeldungeon.windows.WndBlacksmith;
import com.shatteredpixel.shatteredpixeldungeon.windows.WndResurrect;
import com.shatteredpixel.shatteredpixeldungeon.windows.WndWandmaker;
import com.shatteredpixel.shatteredpixeldungeon.items.Heap;
import com.shatteredpixel.shatteredpixeldungeon.items.Item;
import com.shatteredpixel.shatteredpixeldungeon.items.KingsCrown;
import com.shatteredpixel.shatteredpixeldungeon.items.TengusMask;
import com.shatteredpixel.shatteredpixeldungeon.items.armor.LeatherArmor;
import com.shatteredpixel.shatteredpixeldungeon.items.armor.PlateArmor;
import com.shatteredpixel.shatteredpixeldungeon.items.bags.Bag;
import com.shatteredpixel.shatteredpixeldungeon.items.scrolls.ScrollOfIdentify;
import com.shatteredpixel.shatteredpixeldungeon.items.scrolls.ScrollOfUpgrade;
import com.shatteredpixel.shatteredpixeldungeon.items.wands.Wand;
import com.shatteredpixel.shatteredpixeldungeon.items.wands.WandOfFireblast;
import com.shatteredpixel.shatteredpixeldungeon.items.wands.WandOfMagicMissile;
import com.shatteredpixel.shatteredpixeldungeon.levels.Level;
import com.shatteredpixel.shatteredpixeldungeon.levels.Terrain;
import com.watabou.utils.PathFinder;
import com.shatteredpixel.shatteredpixeldungeon.scenes.InterlevelScene;
import com.watabou.noosa.Game;
import java.io.IOException;
import java.lang.reflect.Modifier;
import java.net.InetAddress;
import com.shatteredpixel.shatteredpixeldungeon.items.weapon.missiles.ThrowingKnife;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import java.util.TreeSet;
import java.util.function.BooleanSupplier;
import java.util.function.Supplier;
import java.util.zip.ZipFile;
import spdcoop.api.Junk;
import spdcoop.api.Thrown;
import spdcoop.realtime.Marks;
import spdcoop.realtime.PickUp;
import spdcoop.net.Messages;
import spdcoop.net.Protocol;
import spdcoop.server.GameServer;
import spdcoop.server.Room;

/**
 * Everything the rules may ask a player: a wand's target, a scroll's item, a shop, a quest. Then
 * every action of every item in the game, answered at random, to find a window the host cannot build.
 */
final class ChoiceCheck {
	private final NetCheck.Check check;
	private final GameServer server;
	private final List<NetCheck.Client> clients = new ArrayList<>();
	private final Random random = new Random(7);
	private int falls;
	private long now = 1_000_000;

	private ChoiceCheck(NetCheck.Check check) throws IOException {
		this.check = check;
		server = new GameServer(0, InetAddress.getLoopbackAddress(), "", 777);
	}

	static void run(NetCheck.Check check) {
		try {
			ChoiceCheck c = new ChoiceCheck(check);
			try {
				c.play();
			} finally {
				for (NetCheck.Client x : c.clients) x.conn.close(1000, "");
				c.server.close();
			}
		} catch (Exception e) {
			e.printStackTrace();
			check.check("players answer what the rules ask", false, e.toString());
		}
	}

	private boolean until(int beats, BooleanSupplier done) throws IOException, InterruptedException {
		for (int i = 0; i < beats; i++) {
			server.beat(now += 25);
			if (i % 80 == 79) for (NetCheck.Client c : clients) c.send(new Messages.Ping(now));
			for (NetCheck.Client c : clients) c.read();
			if (done.getAsBoolean()) return true;
			Thread.sleep(1);
		}
		return false;
	}

	private NetCheck.Client join(String name, HeroClass cls) throws IOException, InterruptedException {
		NetCheck.Client c = new NetCheck.Client(server.port(), name, "", Protocol.VERSION, cls.name());
		clients.add(c);
		until(2000, () -> c.party > 0 && c.bags > 0);
		return c;
	}

	private void play() throws Exception {
		NetCheck.Client a = join("ann", HeroClass.WARRIOR), b = join("bob", HeroClass.MAGE);
		Room room = server.lobby().rooms().get(0);
		Hero ha = room.heroes().get(0), hb = room.heroes().get(1);
		calm(room);

		// Two players read at once. Each picks among their own things, and gets their own effect.
		give(room, ha, new ScrollOfUpgrade());
		give(room, hb, new ScrollOfUpgrade());
		until(400, () -> a.item(ScrollOfUpgrade.class) != null && b.item(ScrollOfUpgrade.class) != null);
		a.use(a.item(ScrollOfUpgrade.class), "READ", 0);
		b.use(b.item(ScrollOfUpgrade.class), "READ", 0);
		boolean asked = until(400, () -> kind(a) == Messages.Question.KIND_ITEM && kind(b) == Messages.Question.KIND_ITEM);
		int armor = ha.belongings.armor.level(), staff = hb.belongings.weapon.level();
		if (asked) {
			a.answer(a.known.id(a.own.belongings.armor));
			b.answer(b.known.id(b.own.belongings.weapon));
		}
		// The game then shows what the upgrade would do, and wants a yes.
		boolean shown = until(400, () -> kind(a) == Messages.Question.KIND_BUTTON && kind(b) == Messages.Question.KIND_BUTTON);
		String window = shown ? a.question.prompt() + " " + a.question.choices() : "";
		if (shown) {
			a.answer(0);
			b.answer(0);
		}
		boolean done = until(400, () -> a.own.belongings.armor.level() == armor + 1 && b.own.belongings.weapon.level() == staff + 1);
		check.check("two players read upgrade scrolls at once", asked && shown && done && ha.belongings.weapon.level() == 0 && hb.belongings.armor.level() == 0,
				"asked " + asked + ", shown " + shown + ", " + window.replace("\n", " "));

		// A wand asks for a cell; the bolt comes from its own hero.
		Mob rat = NetCheck.rat(room, hb);
		until(80, () -> false);
		b.use(b.own.belongings.weapon, "ZAP", 0);
		boolean aim = until(400, () -> kind(b) == Messages.Question.KIND_CELL);
		if (aim) b.answer(rat.pos);
		check.check("a player zaps a wand at an enemy", aim && until(400, () -> rat.HP < rat.HT), "asked " + aim + ", rat lost " + (rat.HT - rat.HP) + ", " + b.lines + ", staff " + hb.belongings.weapon + " wants " + hb.belongings.weapon.actions(hb));

		// Nobody answers: the question closes by itself, and the scroll is not lost for nothing.
		give(room, ha, new ScrollOfIdentify());
		until(400, () -> a.item(ScrollOfIdentify.class) != null);
		a.use(a.item(ScrollOfIdentify.class), "READ", 0);
		until(400, () -> a.question != null);
		boolean open = a.question != null;
		for (int i = 0; i < 25; i++) {
			now += 10_000;
			for (NetCheck.Client c : clients) c.send(new Messages.Ping(now));
			Thread.sleep(5);
			until(3, () -> false);
		}
		int late = a.question == null ? 0 : a.question.kind();
		check.check("a question nobody answers closes by itself", open && late != Messages.Question.KIND_ITEM && a.conn != null && !a.conn.closed(), "left " + a.question);
		for (int i = 0; i < 10 && a.question != null; i++) { a.answer(0); until(20, () -> a.question != null); }

		shop(room, ha, a, b);
		junk(room, ha, a);
		thrown(room, ha, hb, a, b);
		windows(room, ha, a);
		quests(room, ha, a);
		flames(room, ha, hb, a, b);
		bosses(room, ha, hb);
		unsaved(room, ha, a);
		everyItem(room, ha, a);
	}

	private static int kind(NetCheck.Client c) { return c.question == null ? 0 : c.question.kind(); }

	private static void give(Room room, Hero h, Item item) { room.withHero(h, () -> { item.identify(); item.collect(); }); }

	/** No creatures, gases or fires, and heroes who cannot die of what the check does to them. */
	/** Some items drop the hero through the floor. Brings them back up. */
	private void home(Room room, Hero h) throws Exception {
		if (room.heroes().contains(h)) return;
		falls++;
		for (Room r : server.lobby().rooms()) {
			if (!r.heroes().contains(h)) continue;
			r.withHero(h, () -> {
				h.HP = h.HT;
				InterlevelScene.mode = InterlevelScene.Mode.RETURN;
				InterlevelScene.returnDepth = room.depth();
				InterlevelScene.returnBranch = 0;
				InterlevelScene.returnPos = -1;
				Game.switchScene(InterlevelScene.class);
			});
		}
		until(20, () -> false);
		if (!room.heroes().contains(h)) throw new IllegalStateException("the hero is lost");
	}

	private static void calm(Room room) {
		room.withGlobals(() -> {
			for (Mob m : new ArrayList<>(room.level().mobs)) Actor.remove(m);
			room.level().mobs.clear();
			for (Blob b : room.level().blobs.values()) b.fullyClear();
			room.level().plants.clear();
			for (Hero h : room.heroes()) {
				for (Buff b : new ArrayList<>(h.buffs())) if (b.type == Buff.buffType.NEGATIVE) b.detach();
				h.HP = h.HT = 100_000;
				h.STR = 30;
				h.curAction = null;
				h.ready = true;
				h.paralysed = 0;
			}
		});
	}

	private void shop(Room room, Hero h, NetCheck.Client c, NetCheck.Client other) throws Exception {
		calm(room);
		int[] at = free(room, h, 2);
		LeatherArmor goods = new LeatherArmor();
		room.withHero(h, () -> {
			Dungeon.gold = 5000;
			Heap heap = room.level().drop(goods, at[0]);
			heap.type = Heap.Type.FOR_SALE;
			Shopkeeper keeper = new Shopkeeper();
			keeper.pos = at[1];
			com.shatteredpixel.shatteredpixeldungeon.scenes.GameScene.add(keeper);
		});
		until(20, () -> false);
		click(room, c, at[0]);
		boolean offer = until(4000, () -> kind(c) == Messages.Question.KIND_BUTTON);
		String window = offer ? c.question.prompt() + " " + c.question.choices() : "";
		if (offer) c.answer(0);
		boolean bought = until(400, () -> c.item(LeatherArmor.class) != null && c.gold < 5000);
		int left = c.gold;
		until(20, () -> false);
		click(room, c, at[1]);
		boolean menu = until(4000, () -> kind(c) == Messages.Question.KIND_BUTTON);
		if (menu) c.answer(0);
		boolean pick = until(400, () -> kind(c) == Messages.Question.KIND_ITEM);
		if (pick && c.item(LeatherArmor.class) != null) c.answer(c.known.id(c.item(LeatherArmor.class)));
		boolean price = until(400, () -> kind(c) == Messages.Question.KIND_BUTTON);
		if (price) c.answer(0);
		boolean sold = until(400, () -> c.item(LeatherArmor.class) == null && c.gold > left);
		check.check("a player buys and sells in a shop", offer && bought && menu && pick && price && sold && other.gold == 0 && other.question == null,
				"offer " + offer + " bought " + bought + " menu " + menu + " pick " + pick + " price " + price + " sold " + sold + ", " + window.replace("\n", " "));
		drain(c);
	}

	/** Marked in the bag by a client, and sold in one go by the host. The keeper from before is still there. */
	private void junk(Room room, Hero h, NetCheck.Client c) throws Exception {
		calm(room);
		LeatherArmor old = new LeatherArmor();
		give(room, h, old);
		give(room, h, new ThrowingKnife().quantity(2));
		until(400, () -> c.item(LeatherArmor.class) != null && c.item(ThrowingKnife.class) != null);
		c.use(c.item(LeatherArmor.class), Marks.ACTION, 0); // one at a time: a hero does what was asked last
		until(400, () -> Junk.is(c.item(LeatherArmor.class)));
		c.use(c.item(ThrowingKnife.class), Marks.ACTION, 0);
		boolean marked = until(400, () -> Junk.is(c.item(LeatherArmor.class)) && Junk.is(c.item(ThrowingKnife.class)));
		c.use(c.item(ThrowingKnife.class), Marks.ACTION, 0);
		boolean unmarked = until(400, () -> !Junk.is(c.item(ThrowingKnife.class)));
		int gold = c.gold, worth = old.value();
		Mob[] keeper = {null};
		for (Mob m : room.level().mobs) if (m instanceof Shopkeeper) keeper[0] = m;
		if (keeper[0] == null) {
			int at = free(room, h, 1)[0];
			room.withHero(h, () -> {
				keeper[0] = new Shopkeeper();
				keeper[0].pos = at;
				com.shatteredpixel.shatteredpixeldungeon.scenes.GameScene.add(keeper[0]);
			});
		}
		until(20, () -> false);
		click(room, c, keeper[0].pos);
		boolean offer = until(4000, () -> offer(c, "Sell All Junk: 1 item, " + worth + " gold") >= 0);
		String menu = c.question == null ? "" : c.question.choices().toString();
		if (offer) c.answer(offer(c, "Sell All Junk"));
		boolean sold = until(400, () -> c.item(LeatherArmor.class) == null && c.gold == gold + worth);
		check.check("junk is marked by its player and sold all at once", marked && unmarked && offer && sold && c.item(ThrowingKnife.class) != null,
				"marked " + marked + " unmarked " + unmarked + " offer " + offer + " sold " + sold + ", " + menu);
		drain(c);
	}

	/** A weapon somebody threw can only be picked up by them, for as long as they are in the game. */
	private void thrown(Room room, Hero ha, Hero hb, NetCheck.Client a, NetCheck.Client b) throws Exception {
		calm(room);
		int[] at = free(room, ha, 1);
		a.use(a.item(ThrowingKnife.class), "THROW", 0);
		boolean aim = until(400, () -> kind(a) == Messages.Question.KIND_CELL);
		if (aim) a.answer(at[0]);
		boolean landed = until(800, () -> room.level().heaps.get(at[0]) != null && room.level().heaps.get(at[0]).peek() instanceof ThrowingKnife);
		boolean fewer = until(400, () -> a.item(ThrowingKnife.class).quantity() == 1);
		int home = ha.pos, other = hb.pos;
		boolean[] kept = {false, false}, sent = {false};
		if (landed) {
			room.withHero(hb, () -> {
				hb.pos = at[0];
				PickUp.sweep(hb);
				Heap heap = room.level().heaps.get(at[0]);
				kept[0] = heap != null && hb.belongings.getItem(ThrowingKnife.class) == null;
				kept[1] = heap != null && !heap.peek().doPickUp(hb);
				hb.pos = other;
			});
			Heap heap = room.level().heaps.get(at[0]);
			sent[0] = heap != null && ((Thrown) heap.peek()).spdcoop$by() == ha.id();
		}
		boolean told = until(400, () -> b.lines.toString().contains("Only ann can take this."));
		// One of somebody else's on the same cell stays apart from it, and beside it the thrower gets theirs back.
		room.withHero(ha, () -> {
			ha.pos = home;
			PickUp.sweep(ha);
		});
		boolean back = room.level().heaps.get(at[0]) == null && until(400, () -> a.item(ThrowingKnife.class) != null && a.item(ThrowingKnife.class).quantity() == 2);
		check.check("what a player throws is only theirs to pick up", aim && landed && kept[0] && kept[1] && sent[0] && told, "aim " + aim + " landed " + landed + " kept " + kept[0] + kept[1] + " owner " + sent[0] + " told " + told);
		check.check("and comes back to them from the cell beside", fewer && back, "fewer " + fewer + ", adjacent " + room.level().adjacent(home, at[0]) + ", there " + room.level().heaps.get(at[0]));

		ThrowingKnife free = new ThrowingKnife();
		room.withHero(ha, () -> {
			((Thrown) (Object) free).spdcoop$by(987654);
			room.level().drop(free, at[0]);
		});
		boolean[] taken = {false};
		room.withHero(hb, () -> {
			hb.pos = at[0];
			PickUp.sweep(hb);
			taken[0] = hb.belongings.getItem(ThrowingKnife.class) == free && ((Thrown) (Object) free).spdcoop$by() == 0;
			hb.pos = other;
		});
		check.check("what a player who is gone threw is anyone's", taken[0], "");
	}

	/** Windows the game opens at rare moments, built and read here without playing up to them. */
	private void windows(Room room, Hero h, NetCheck.Client c) throws Exception {
		calm(room);
		// The mask makes a warrior choose a path: a choice, then a yes.
		room.withHero(h, () -> { while (h.lvl < 13) h.earnExp(h.maxExp(), getClass()); });
		give(room, h, new TengusMask());
		until(400, () -> c.item(TengusMask.class) != null);
		c.use(c.item(TengusMask.class), "WEAR", 0);
		boolean mask = until(400, () -> kind(c) == Messages.Question.KIND_BUTTON);
		int paths = mask ? c.question.usable().size() : 0;
		String text = mask ? c.question.choices().toString() : "";
		int path = -1;
		for (int i = 0; mask && i < c.question.choices().size(); i++) if (c.question.choices().get(i).length() > 40) { path = i; break; }
		if (mask) c.answer(path);
		until(400, () -> c.question != null);
		if (c.question != null) c.answer(0);
		boolean chosen = until(400, () -> c.own.subClass != HeroSubClass.NONE);
		drain(c);

		// The crown does the same for an ability, on whatever armour is worn.
		give(room, h, new KingsCrown());
		until(400, () -> c.item(KingsCrown.class) != null);
		c.use(c.item(KingsCrown.class), "WEAR", 0);
		until(400, () -> c.question != null);
		boolean crown = false;
		for (int i = 0; i < 6 && c.question != null && c.own.armorAbility == null; i++) {
			int pick = 0;
			for (int k = 0; k < c.question.choices().size(); k++) if (c.question.choices().get(k).length() > 40) { pick = k; break; }
			c.answer(pick);
			until(100, () -> c.question != null || c.own.armorAbility != null);
		}
		crown = until(400, () -> c.own.armorAbility != null);
		check.check("a player chooses a subclass and an armour ability", mask && paths >= 2 && chosen && crown, c.own.subClass + ", " + c.own.armorAbility + ", " + text);
		drain(c);
	}

	/** The people who want something. What they say is a window with nothing but a way out, or a choice. */
	private void quests(Room room, Hero h, NetCheck.Client c) throws Exception {
		List<String> silent = new ArrayList<>(), said = new ArrayList<>();
		int before = server.failures();
		for (Mob npc : new Mob[] {new Ghost(), new Wandmaker(), new Imp(), new Blacksmith(), new RatKing()}) {
			calm(room);
			String name = npc.getClass().getSimpleName();
			int at = free(room, h, 1)[0];
			room.withHero(h, () -> {
				npc.pos = at;
				com.shatteredpixel.shatteredpixeldungeon.scenes.GameScene.add(npc);
			});
			until(20, () -> false);
			int lines = c.lines.size();
			click(room, c, at);
			if (until(600, () -> c.question != null)) said.add(name + ": " + c.question.prompt().replace("\n", " ").substring(0, Math.min(40, c.question.prompt().length())));
			else if (c.lines.size() == lines) silent.add(name);
			drain(c);
		}
		// The rewards at the end, which the game shows only after the quest is done.
		calm(room);
		int[] shown = {0};
		Blacksmith.Quest.favor = 5000;
		for (Supplier<Window> w : List.<Supplier<Window>>of(() -> new WndBlacksmith(new Blacksmith(), h), () -> new WndResurrect(new Ankh()),
				() -> new WndWandmaker(new Wandmaker(), new CorpseDust()))) {
			room.withHero(h, () -> com.shatteredpixel.shatteredpixeldungeon.scenes.GameScene.show(w.get()));
			if (until(200, () -> c.question != null) && c.question.choices().size() >= 2) shown[0]++;
			for (int i = 0; i < 20 && c.question != null; i++) {
				c.answer(random(room, h, c.question));
				until(7, () -> c.question != null);
			}
			drain(c);
			if (c.question != null) room.withHero(h, () -> h.HP = h.HT);
		}
		check.check("people with quests and rewards can be talked to", silent.isEmpty() && said.size() >= 3 && shown[0] == 3 && server.failures() == before,
				said + (silent.isEmpty() ? "" : ", silent: " + silent) + ", rewards " + shown[0]);
	}

	/** The index of the offered button whose words contain want, or -1 when there is none. */
	private static int offer(NetCheck.Client c, String want) {
		if (c.question == null) return -1;
		List<String> choices = c.question.choices();
		for (int i = 0; i < choices.size(); i++) {
			if (c.question.usable().contains(i) && choices.get(i).contains(want)) return i;
		}
		return -1;
	}

	/** How many embers lie on the room's floor. */
	private static int emberCount(Room room) {
		int[] n = {0};
		room.withGlobals(() -> {
			for (Heap heap : room.level().heaps.values()) {
				for (Item i : heap.items) {
					if (i instanceof Embers) n[0]++;
				}
			}
		});
		return n[0];
	}

	/** Whether the given creature is still standing on the room's floor. */
	private static boolean onFloor(Room room, Mob npc) {
		boolean[] here = {false};
		room.withGlobals(() -> here[0] = room.level().mobs.contains(npc));
		return here[0];
	}

	private static int lying(Room room, Class<? extends Item> kind) {
		int[] n = {0};
		room.withGlobals(() -> { for (Heap heap : room.level().heaps.values()) for (Item i : heap.items) if (i.getClass() == kind) n[0] += i.quantity(); });
		return n[0];
	}

	private static int left(Room room, Hero by, Mob boss, int cell, Class<? extends Item> kind) {
		int before = lying(room, kind);
		room.withHero(by, () -> {
			boss.pos = cell;
			com.shatteredpixel.shatteredpixeldungeon.scenes.GameScene.add(boss);
			boss.die(null);
		});
		return lying(room, kind) - before;
	}

	/** Two heroes, so twice of everything a boss leaves. */
	private void bosses(Room room, Hero ha, Hero hb) {
		calm(room);
		int cell = free(room, ha, 1)[0];
		int blobs = left(room, ha, new Goo(), cell, GooBlob.class), shards = left(room, ha, new DM300(), cell, MetalShard.class);
		check.check("the Goo and the DM-300 leave twice as much for two heroes", blobs >= 4 && blobs <= 8 && blobs % 2 == 0 && shards >= 4 && shards <= 8 && shards % 2 == 0,
				blobs + " blobs, " + shards + " shards");
		int crowns = left(room, ha, new DwarfKing(), cell, KingsCrown.class);
		HeroSubClass a = ha.subClass, b = hb.subClass;
		ha.subClass = hb.subClass = HeroSubClass.NONE;
		int masks = left(room, ha, new Tengu(), cell, TengusMask.class);
		ha.subClass = HeroSubClass.BERSERKER;
		int one = left(room, ha, new Tengu(), cell, TengusMask.class);
		hb.subClass = HeroSubClass.WARLOCK;
		int none = left(room, ha, new Tengu(), cell, TengusMask.class);
		ha.subClass = a;
		hb.subClass = b;
		check.check("the Tengu and the Dwarf King leave a mask and a crown for each of two heroes", crowns == 2 && masks == 2 && one == 2 && none == 0,
				crowns + " crowns, " + masks + " masks, " + one + " if one has a subclass, " + none + " if both have");
		room.withGlobals(() -> {
			for (Heap heap : room.level().heaps.valueList()) if (heap.pos == cell || room.level().adjacent(heap.pos, cell)) heap.destroy();
		});
	}

	/** The wandmaker's reward in multiplayer: one ember for every hero of the run, one wand for
	 *  every hero who brings an offering, and a window left over from an earlier hand-out cannot
	 *  give the same wand away twice. */
	private void flames(Room room, Hero ha, Hero hb, NetCheck.Client a, NetCheck.Client b) throws Exception {
		int before = server.failures();
		calm(room);

		// One offering elemental falls: two heroes of the run, so two embers on the floor.
		int embers = emberCount(room);
		int[] at = free(room, ha, 1);
		Elemental.NewbornFireElemental flame = new Elemental.NewbornFireElemental();
		room.withHero(ha, () -> {
			flame.pos = at[0];
			com.shatteredpixel.shatteredpixeldungeon.scenes.GameScene.add(flame);
		});
		room.withHero(ha, () -> flame.die(null));
		until(40, () -> false);
		boolean dropped = emberCount(room) == embers + 2;
		check.check("a fallen offering elemental leaves an ember for every hero", dropped,
				"embers on the floor " + (emberCount(room) - embers) + ", wanted 2");

		// The wandmaker waits with two wands. Each hero brings an ember and takes one wand through
		// their own window; Ann leaves hers open while Bob takes the first one.
		Wandmaker npc = new Wandmaker();
		int[] spot = free(room, ha, 1);
		room.withHero(ha, () -> {
			npc.pos = spot[0];
			com.shatteredpixel.shatteredpixeldungeon.scenes.GameScene.add(npc);
		});
		Wandmaker.Quest.wand1 = new WandOfFireblast();
		Wandmaker.Quest.wand2 = new WandOfMagicMissile();
		Wand wand1 = Wandmaker.Quest.wand1, wand2 = Wandmaker.Quest.wand2;
		give(room, ha, new Embers());
		give(room, hb, new Embers());
		until(400, () -> a.item(Embers.class) != null && b.item(Embers.class) != null);

		room.withHero(ha, () -> com.shatteredpixel.shatteredpixeldungeon.scenes.GameScene.show(
				new WndWandmaker(npc, ha.belongings.getItem(Embers.class))));
		boolean aAsked = until(400, () -> offer(a, wand1.title()) >= 0);

		room.withHero(hb, () -> com.shatteredpixel.shatteredpixeldungeon.scenes.GameScene.show(
				new WndWandmaker(npc, hb.belongings.getItem(Embers.class))));
		boolean bAsked = until(400, () -> offer(b, wand1.title()) >= 0);
		Messages.Question old = b.question;
		if (bAsked) b.answer(offer(b, wand1.title()));
		boolean bTake = until(400, () -> b.question != null && b.question != old);
		if (bTake) b.answer(b.question.usable().get(0));
		until(80, () -> false);
		boolean first = Wandmaker.Quest.wand1 == null && Wandmaker.Quest.wand2 == wand2 && onFloor(room, npc);
		drain(b);

		// Ann's window is stale now: the wand she still sees was already given away.
		Messages.Question stale = a.question;
		if (aAsked) a.answer(offer(a, wand1.title()));
		boolean aTake = until(400, () -> a.question != null && a.question != stale);
		if (aTake) a.answer(a.question.usable().get(0));
		until(80, () -> false);
		boolean[] kept = {false};
		room.withHero(ha, () -> kept[0] = ha.belongings.getItem(Embers.class) != null);
		boolean staleHeld = Wandmaker.Quest.wand1 == null && Wandmaker.Quest.wand2 == wand2
				&& onFloor(room, npc) && kept[0] && server.failures() == before;
		drain(a);

		// A fresh window offers the last wand. Taking it ends the quest, and the wandmaker leaves.
		room.withHero(ha, () -> com.shatteredpixel.shatteredpixeldungeon.scenes.GameScene.show(
				new WndWandmaker(npc, ha.belongings.getItem(Embers.class))));
		boolean aAgain = until(400, () -> offer(a, wand2.title()) >= 0);
		Messages.Question again = a.question;
		if (aAgain) a.answer(offer(a, wand2.title()));
		boolean aConfirm = until(400, () -> a.question != null && a.question != again);
		if (aConfirm) a.answer(a.question.usable().get(0));
		until(80, () -> false);
		boolean[] spent = {false};
		room.withHero(ha, () -> spent[0] = ha.belongings.getItem(Embers.class) == null);
		boolean last = Wandmaker.Quest.wand1 == null && Wandmaker.Quest.wand2 == null
				&& !onFloor(room, npc) && spent[0];
		check.check("every hero of the run takes their own wandmaker reward",
				aAsked && bAsked && bTake && first && aTake && staleHeld && aAgain && aConfirm && last
						&& server.failures() == before,
				"windows " + (aAsked ? "a" : "-") + (bAsked ? "b" : "-") + ", first " + first + ", stale held "
						+ staleHeld + ", last " + last + ", failures " + (server.failures() - before));
		drain(a);
	}

	/** An item that cannot be saved spoils that player's bag for as long as it is there, and nothing else. */
	private void unsaved(Room room, Hero h, NetCheck.Client c) throws Exception {
		int before = server.failures();
		EscapeCrystal bad = new EscapeCrystal();
		give(room, h, bad);
		boolean said = until(100, () -> server.failures() > before);
		until(100, () -> false);
		boolean once = server.failures() == before + 1 && !c.conn.closed();
		room.withHero(h, () -> bad.detachAll(h.belongings.backpack));
		give(room, h, new CorpseDust());
		boolean again = until(400, () -> c.item(CorpseDust.class) != null);
		check.check("an item that cannot be saved does not end the game", said && once && again, "told " + (server.failures() - before) + " times, news again " + again);
		drain(c);
	}

	/** Every action of every item, with random answers. No answer may break a rule on the host. */
	private void everyItem(Room room, Hero h, NetCheck.Client c) throws Exception {
		List<String> broken = new ArrayList<>();
		TreeSet<String> stuck = new TreeSet<>();
		int uses = 0, questions = 0;
		List<Class<? extends Item>> all = items();
		for (Class<? extends Item> type : all) {
			for (int n = 0; n < 6; n++) {
				home(room, h);
				calm(room);
				Item[] made = {null};
				String[] action = {null};
				int turn = n;
				int before = server.failures();
				room.withHero(h, () -> {
					try {
						tidy(room, h);
						Item i = type.getDeclaredConstructor().newInstance();
						// The game never makes one that holds nothing, and cannot save one.
						if (i instanceof EscapeCrystal e) e.storedItems = new com.watabou.utils.Bundle();
						if (random.nextBoolean()) i.identify();
						if (!i.collect(h.belongings.backpack)) return;
						List<String> can = i.actions(h);
						if (turn >= can.size()) return;
						if (i instanceof Amulet) return; // ends the run; EndCheck is about that
						action[0] = can.get(turn);
						made[0] = i;
					} catch (ReflectiveOperationException e) {
						// needs something to be made from
					}
				});
				if (made[0] == null) break;
				int id = spdcoop.server.Carried.id(made[0]);
				c.send(new Messages.UseItem(id, action[0], 0));
				uses++;
				until(7, () -> c.question != null);
				for (int k = 0; k < 12 && c.question != null; k++) {
					questions++;
					c.answer(random(room, h, c.question));
					until(7, () -> c.question != null);
				}
				if (c.question != null) stuck.add(type.getSimpleName());
				drain(c);
				// Whatever the item did, the hero gets their turn back. The longest curse turns them to stone for 100 seconds.
				for (int k = 0; k < 4800 && !h.ready && h.isAlive(); k++) server.beat(now += 1);
				if (!h.ready || !h.isAlive()) stuck.add(type.getSimpleName() + " " + action[0] + (h.isAlive() ? "" : " (died)"));
				if (server.failures() > before) broken.add(type.getSimpleName() + " " + action[0]);
				if (c.conn.closed()) {
					check.check("every item can be used", false, type.getSimpleName() + " " + action[0] + " ended the game: " + c.conn.closeReason());
					return;
				}
			}
		}
		check.check("every action of every item, answered at random, breaks nothing", broken.isEmpty() && stuck.isEmpty() && uses > 500,
				all.size() + " items, " + uses + " uses, " + questions + " questions, " + falls + " falls" + (broken.isEmpty() ? "" : ", broke: " + broken) + (stuck.isEmpty() ? "" : ", never finished: " + stuck));
	}

	private int random(Room room, Hero h, Messages.Question q) {
		if (random.nextInt(8) == 0) return -1;
		if (q.kind() == Messages.Question.KIND_CELL) {
			int[] near = {h.pos};
			room.withGlobals(() -> {
				int cell = h.pos + random.nextInt(5) - 2 + (random.nextInt(5) - 2) * room.level().width();
				if (room.level().insideMap(cell)) near[0] = cell;
			});
			return near[0];
		}
		return q.usable().isEmpty() ? -1 : q.usable().get(random.nextInt(q.usable().size()));
	}

	/** Back to a hero in armour with a few things to choose from, standing on plain floor. */
	private static void tidy(Room room, Hero h) {
		if (h.belongings.weapon != null && h.belongings.weapon.cursed) h.belongings.weapon = null;
		if (h.belongings.artifact != null) { h.belongings.artifact.cursed = false; h.belongings.artifact.doUnequip(h, false, false); h.belongings.artifact = null; }
		if (h.belongings.misc != null) { h.belongings.misc.cursed = false; h.belongings.misc.doUnequip(h, false, false); h.belongings.misc = null; }
		if (h.belongings.ring != null) { h.belongings.ring.cursed = false; h.belongings.ring.doUnequip(h, false, false); h.belongings.ring = null; }
		for (Item i : new ArrayList<>(h.belongings.backpack.items)) i.detachAll(h.belongings.backpack);
		new LeatherArmor().collect();
		new WandOfFireblast().collect();
		new ScrollOfIdentify().quantity(2).collect();
		if (h.belongings.armor == null) h.belongings.armor = new PlateArmor();
		h.belongings.armor.cursed = false;
		Dungeon.energy = 50;
	}

	private void drain(NetCheck.Client c) throws Exception {
		for (int i = 0; i < 12; i++) {
			if (c.question != null) c.answer(-1);
			if (!until(3, () -> c.question != null)) return;
		}
	}

	private void click(Room room, NetCheck.Client c, int cell) throws IOException {
		int w = room.level().width();
		c.send(new Messages.Act(cell % w, cell / w));
	}

	private static int[] free(Room room, Hero h, int count) {
		int[] out = new int[count];
		room.withGlobals(() -> {
			Level level = room.level();
			int n = 0;
			for (int o : PathFinder.NEIGHBOURS8) {
				int cell = h.pos + o;
				Char there = Actor.findChar(cell);
				if (n < count && level.passable[cell] && there == null && level.heaps.get(cell) == null && level.getTransition(cell) == null
						&& level.map[cell] != Terrain.DOOR) out[n++] = cell;
			}
		});
		return out;
	}

	/** Every kind of item the game has, read off its own jar. */
	private static List<Class<? extends Item>> items() throws IOException {
		List<Class<? extends Item>> all = new ArrayList<>();
		String home = "com/shatteredpixel/shatteredpixeldungeon/items/";
		TreeSet<String> names = new TreeSet<>();
		try (ZipFile zip = new ZipFile(gameJar())) {
			zip.stream().map(e -> e.getName()).filter(n -> n.startsWith(home) && n.endsWith(".class")).forEach(names::add);
		}
		for (String n : names) {
			try {
				Class<?> k = Class.forName(n.substring(0, n.length() - 6).replace('/', '.'));
				if (!Item.class.isAssignableFrom(k) || Bag.class.isAssignableFrom(k) || Modifier.isAbstract(k.getModifiers()) || !Modifier.isPublic(k.getModifiers())) continue;
				if (k.isMemberClass() && !Modifier.isStatic(k.getModifiers())) continue;
				k.getDeclaredConstructor();
				all.add(k.asSubclass(Item.class));
			} catch (ClassNotFoundException | NoSuchMethodException | LinkageError e) {
				// not something a player can hold
			}
		}
		// Shared parents such as Artifact can be made, but no player ever holds one.
		all.removeIf(k -> all.stream().anyMatch(o -> o.getSuperclass() == k && o.getPackage() == k.getPackage() && k.getSimpleName().length() < 9));
		return all;
	}

	private static String gameJar() { return System.getProperty("spdcoop.game"); }
}
