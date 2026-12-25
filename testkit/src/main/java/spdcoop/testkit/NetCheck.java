package spdcoop.testkit;

import com.shatteredpixel.shatteredpixeldungeon.Dungeon;
import com.shatteredpixel.shatteredpixeldungeon.QuickSlot;
import com.shatteredpixel.shatteredpixeldungeon.actors.Actor;
import com.shatteredpixel.shatteredpixeldungeon.actors.Char;
import com.shatteredpixel.shatteredpixeldungeon.actors.buffs.Hunger;
import com.shatteredpixel.shatteredpixeldungeon.actors.hero.Hero;
import com.shatteredpixel.shatteredpixeldungeon.actors.hero.HeroClass;
import com.shatteredpixel.shatteredpixeldungeon.actors.mobs.Acidic;
import com.shatteredpixel.shatteredpixeldungeon.actors.mobs.Mob;
import com.shatteredpixel.shatteredpixeldungeon.actors.mobs.Rat;
import com.shatteredpixel.shatteredpixeldungeon.actors.hero.Talent;
import com.shatteredpixel.shatteredpixeldungeon.items.EquipableItem;
import com.shatteredpixel.shatteredpixeldungeon.items.Gold;
import com.shatteredpixel.shatteredpixeldungeon.items.Heap;
import com.shatteredpixel.shatteredpixeldungeon.items.Item;
import com.shatteredpixel.shatteredpixeldungeon.items.armor.LeatherArmor;
import com.shatteredpixel.shatteredpixeldungeon.items.food.Food;
import com.shatteredpixel.shatteredpixeldungeon.items.potions.Potion;
import com.shatteredpixel.shatteredpixeldungeon.items.potions.PotionOfExperience;
import com.shatteredpixel.shatteredpixeldungeon.items.food.MysteryMeat;
import com.shatteredpixel.shatteredpixeldungeon.items.potions.PotionOfHealing;
import com.shatteredpixel.shatteredpixeldungeon.items.wands.Wand;
import com.shatteredpixel.shatteredpixeldungeon.items.weapon.melee.MagesStaff;
import com.shatteredpixel.shatteredpixeldungeon.items.weapon.missiles.ThrowingStone;
import com.shatteredpixel.shatteredpixeldungeon.levels.Level;
import com.watabou.utils.Bundle;
import com.watabou.utils.PathFinder;
import java.io.IOException;
import java.lang.reflect.Field;
import java.net.InetAddress;
import java.net.Socket;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.concurrent.CompletableFuture;
import java.util.function.BooleanSupplier;
import spdcoop.api.AttackMode;
import spdcoop.net.Codec;
import spdcoop.net.Deltas;
import spdcoop.net.Message;
import spdcoop.net.Messages;
import spdcoop.net.Messages.Delta;
import spdcoop.net.Protocol;
import spdcoop.server.Carried;
import spdcoop.server.FloorNews;
import spdcoop.server.GameServer;
import spdcoop.server.Globals;
import spdcoop.server.Listing;
import spdcoop.server.Lobby;
import spdcoop.server.Room;
import spdcoop.server.Saves;
import spdcoop.server.headless.Stage;
import spdcoop.server.ws.WsConnection;

/** Two players join a real server over real sockets, walk, fight, die and leave. */
final class NetCheck {
	interface Check { void check(String name, boolean ok, String detail); }

	/** A player's end: only what the messages said, never a look at the server's state. */
	/** The wand in a staff, which the game keeps to itself. */
	static Wand inside(MagesStaff staff) {
		try {
			Field f = MagesStaff.class.getDeclaredField("wand");
			f.setAccessible(true);
			return (Wand) f.get(staff);
		} catch (ReflectiveOperationException e) {
			throw new IllegalStateException(e);
		}
	}

	static final class Client {
		final WsConnection conn;
		Messages.Welcome welcome;
		Messages.Snapshot snapshot;
		String refused;
		int swings, party, floors;
		/** The last countdown the host sent, or -1. */
		long respawn = -1;
		Messages.Ended ended;
		/** Everyone's name and floor. */
		String where = "";
		final List<String> sounds = new ArrayList<>();
		/** This player's own hero as their window would show it, kept up to date by Bag and Self. */
		Hero own;
		final QuickSlot slots = new QuickSlot();
		Carried.Known known = new Carried.Known();
		int gold, bags;
		Messages.Question question;
		final List<String> lines = new ArrayList<>(), chat = new ArrayList<>();
		/** Cell to how many items lie there, from the changes alone. */
		final Map<Integer, Integer> heaps = new TreeMap<>();
		boolean orphan;
		/** Nobody is in the dungeon yet, says the host. */
		boolean waiting;
		/** The host says this player's hero is in a fight. */
		boolean fighting;
		int foeTurns;
		List<Messages.Party.Member> members = List.of();
		final Map<Integer, Integer> turns = new HashMap<>(), dealt = new HashMap<>(), told = new HashMap<>();
		float foeTurn;
		/** The cells the last search was shown on. */
		List<Integer> searched = List.of();
		/** Another hero's arrival changed this player's quickslots. */
		boolean slotsTaken;
		/** Actor id to {x, y, hp}, built from the snapshot and the deltas alone. */
		final Map<Integer, int[]> world = new TreeMap<>();
		/** Set this before joining to keep a copy of the floor and its creatures as well. */
		boolean watchFloor;
		Level level;
		final Map<Integer, Char> creatures = new TreeMap<>();

		/** Each name is a player of its own, with a secret of its own. */
		Client(int port, String name, String password, int proto, String cls) throws IOException {
			this(port, name, password, proto, cls, "secret of " + name.toLowerCase(java.util.Locale.ROOT));
		}

		Client(int port, String name, String password, int proto, String cls, String token) throws IOException {
			conn = WsConnection.connect("127.0.0.1", port, 5000);
			send(new Messages.Hello(proto, "4.0.4", name, password, cls, token));
			if (!List.of("gil", "hal", "ida").contains(name)) enter();
		}

		/** Everybody goes straight down, but for gil, hal and ida, who wait in the lobby first. */
		void enter() throws IOException { send(new Messages.Order(Messages.Order.ENTER, "")); }

		void send(Message m) throws IOException { conn.send(Codec.encode(m)); }

		void read() {
			List<byte[]> in = new ArrayList<>();
			conn.drain(in);
			for (byte[] b : in) {
				Message m = Codec.decode(b);
				if (m instanceof Messages.Welcome x) welcome = x;
				else if (m instanceof Messages.Refuse x) refused = x.reason();
				else if (m instanceof Messages.Snapshot x) snapshot(x);
				else if (m instanceof Messages.Event x && x.event() instanceof Messages.Swing) swings++;
				else if (m instanceof Messages.Event x && x.event() instanceof Messages.Pose p && p.name().equals(Messages.Pose.CHECKED)) searched = p.args();
				else if (m instanceof Messages.Event x && x.event() instanceof Messages.Sound s) sounds.add(s.name());
				else if (m instanceof Messages.Event x && x.event() instanceof Messages.Text t) lines.add(t.text());
				else if (m instanceof Messages.ChatMessage x) chat.add(x.text());
				else if (m instanceof Messages.Question x) question = x;
				else if (m instanceof Messages.Result x) { if (question != null && question.questionId() == x.questionId()) question = null; }
				else if (m instanceof Messages.Bag x) mine(() -> { Carried.readBag(own, x.save(), known); gold = Dungeon.gold; bags++; });
				else if (m instanceof Messages.Self x) mine(() -> Carried.readSelf(own, x.save()));
				else if (m instanceof Messages.Floor x) { if (watchFloor) floor(() -> FloorNews.read(x.save(), level)); }
				else if (m instanceof Messages.Respawn x) respawn = x.timerMs();
				else if (m instanceof Messages.Ended x) ended = x;
				else if (m instanceof Messages.Party x) {
					party = x.members().size();
					waiting = x.waiting();
					members = x.members();
					where = x.members().stream().map(p -> p.name() + " " + p.depth()).collect(java.util.stream.Collectors.joining(", "));
				}
				else if (m instanceof Delta x) for (Delta.Change c : x.changes()) change(c);
			}
		}

		interface Read { void run() throws IOException; }

		/** Reads news about the own hero with this player's statics in place, as in a window of their own. */
		private void mine(Read what) {
			Hero hero = Dungeon.hero;
			QuickSlot q = Dungeon.quickslot;
			Dungeon.hero = own;
			Dungeon.quickslot = slots;
			try {
				what.run();
			} catch (IOException e) {
				throw new IllegalStateException(e);
			} finally {
				Dungeon.hero = hero;
				Dungeon.quickslot = q;
			}
		}

		/** Reads news about the floor with this player's own copy of it in place. */
		void floor(Read what) {
			Level was = Dungeon.level;
			Dungeon.level = level;
			try {
				mine(what);
			} finally {
				Dungeon.level = was;
			}
		}

		<T extends Item> T item(Class<T> type) { return own.belongings.getItem(type); }

		void use(Item item, String action, int amount) throws IOException { send(new Messages.UseItem(known.id(item), action, amount)); }

		void answer(int choice) throws IOException {
			send(new Messages.Choose(question.questionId(), choice));
			question = null;
		}

		private void snapshot(Messages.Snapshot s) {
			snapshot = s;
			world.clear();
			creatures.clear();
			heaps.clear();
			known = new Carried.Known();
			question = null;
			fighting = false;
			// A real client has a game to itself. Here the server's floor shares these statics, so
			// give the load its own instead of letting it clear the server's.
			Bundle ids = new Bundle();
			Actor.storeNextID(ids);
			Globals.fresh();
			Dungeon.quickslot = new QuickSlot();
			try {
				Saves.load(s.depth(), s.floor(), s.hero());
			} catch (IOException e) {
				throw new IllegalStateException(e);
			}
			Actor.restoreNextID(ids);
			own = Dungeon.hero;
			level = Dungeon.level;
			for (Mob m : level.mobs) creatures.put(m.id(), m);
			put(Dungeon.hero);
			for (Mob m : Dungeon.level.mobs) put(m);
			if (++floors == 1) return;
			try {
				send(new Messages.Order(Messages.Order.ARRIVED, ""));
			} catch (IOException e) {
				// the connection is gone, and whoever reads next finds out
			}
		}

		private void change(Delta.Change c) {
			if (c.kind() == Delta.KIND_HEAP) {
				try {
					Heap heap = c.payload().length == 0 ? null : Saves.readHeap(c.payload());
					heaps.put(c.entityId(), heap == null ? 0 : heap.size());
					if (heap == null) level.heaps.remove(c.entityId());
					else level.heaps.put(c.entityId(), heap);
				} catch (IOException e) {
					throw new IllegalStateException(e);
				}
				return;
			}
			int[] at = world.get(c.entityId());
			if (at == null && c.kind() != Delta.KIND_ADD) {
				orphan = true;
				return;
			}
			switch (c.kind()) {
				case Delta.KIND_MOVE -> { int[] xy = Deltas.readMove(c.payload()); at[0] = xy[0]; at[1] = xy[1]; }
				case Delta.KIND_HP -> {
					at[2] = Deltas.readHp(c.payload());
					if (creatures.get(c.entityId()) != null) creatures.get(c.entityId()).HP = at[2];
				}
				case Delta.KIND_STATE -> {
					if (c.entityId() == welcome.heroId()) fighting = (c.payload()[0] & Delta.STATE_FIGHTING) != 0;
				}
				case Delta.KIND_TURN -> turns.merge(c.entityId(), 1, Integer::sum);
				case Delta.KIND_ACT -> { Deltas.Act x = Deltas.readAct(c.payload()); if (x.damage() > 0) told.merge(c.entityId(), x.damage(), Integer::sum); }
				case Delta.KIND_HIT -> dealt.merge(c.entityId(), Deltas.readHp(c.payload()), Integer::sum);
				case Delta.KIND_FOE_TURN -> {
					if (c.entityId() == welcome.heroId()) { foeTurns++; foeTurn = Deltas.readFoeTurn(c.payload())[0]; }
				}
				case Delta.KIND_REMOVE -> { world.remove(c.entityId()); creatures.remove(c.entityId()); }
				case Delta.KIND_CHANGED -> {
					Char who = creatures.get(c.entityId());
					if (watchFloor && who != null) floor(() -> Carried.merge(who, c.payload()));
				}
				case Delta.KIND_ADD -> {
					try {
						QuickSlot mine = Dungeon.quickslot;
						Item first = mine.getItem(0), second = mine.getItem(1);
						Char ch = Saves.readActor(c.payload());
						slotsTaken |= Dungeon.quickslot != mine || mine.getItem(0) != first || mine.getItem(1) != second;
						creatures.put(c.entityId(), ch);
						world.put(c.entityId(), new int[] {ch.pos % width(), ch.pos / width(), ch.HP});
					} catch (IOException e) {
						throw new IllegalStateException(e);
					}
				}
				default -> { }
			}
		}

		private int width;
		private int width() { return width; }

		private void put(Char c) {
			width = Dungeon.level.width();
			world.put(c.id(), new int[] {c.pos % width, c.pos / width, c.HP});
		}

		int[] me() { return world.get(welcome.heroId()); }
	}

	private final Check check;
	private final GameServer server;
	private final List<Client> clients = new ArrayList<>();
	private long now = 1_000_000;

	private NetCheck(Check check) throws IOException {
		this.check = check;
		server = new GameServer(0, InetAddress.getLoopbackAddress(), "sesame", 4242);
	}

	static void run(Check check) {
		try {
			NetCheck n = new NetCheck(check);
			try {
				n.play();
			} finally {
				for (Client c : n.clients) c.conn.close(1000, "");
				n.server.close();
			}
		} catch (IOException | InterruptedException | RuntimeException e) {
			e.printStackTrace();
			check.check("two players play over the network", false, e.toString());
		}
	}

	/** Beats the server until {@code done}, giving the sockets time to deliver. */
	private boolean until(int beats, BooleanSupplier done) throws InterruptedException, IOException {
		for (int i = 0; i < beats; i++) {
			// A real client pings every couple of seconds; without that it counts as gone.
			if (i % 80 == 79) for (Client c : clients) if (!c.conn.closed()) c.send(new Messages.Ping(now));
			server.beat(now += 25);
			for (Client c : clients) c.read();
			if (done.getAsBoolean()) return true;
			Thread.sleep(1);
		}
		return false;
	}

	private Client join(String name, String password, int proto) throws IOException, InterruptedException {
		Client c = new Client(server.port(), name, password, proto, name.equals("bob") ? "MAGE" : "WARRIOR");
		clients.add(c);
		until(2000, () -> c.refused != null || c.party > 0);
		return c;
	}

	/**
	 * How this client's picture differs from the server's floor, or null. What the last beat sent may
	 * still be on its way, so this reads for up to a second - without beating the server, so that a
	 * change it failed to send stays missing.
	 */
	private String differs(Client c) throws InterruptedException {
		String d = compare(c);
		for (int i = 0; d != null && i < 200; i++) {
			Thread.sleep(5);
			c.read();
			d = compare(c);
		}
		return d;
	}

	private String compare(Client c) {
		Room room = server.lobby().rooms().get(0);
		String[] out = {null};
		room.withGlobals(() -> {
			Map<Integer, String> truth = new TreeMap<>(), seen = new TreeMap<>();
			int w = room.level().width();
			List<Char> all = new ArrayList<>(room.heroes());
			all.addAll(room.level().mobs);
			for (Char x : all) truth.put(x.id(), x.pos % w + "," + x.pos / w + " hp " + x.HP);
			c.world.forEach((id, v) -> seen.put(id, v[0] + "," + v[1] + " hp " + v[2]));
			if (!truth.equals(seen)) out[0] = "server " + truth + " client " + seen;
		});
		return out[0];
	}

	private void play() throws IOException, InterruptedException {
		Client wrong = join("eve", "guess", Protocol.VERSION);
		Client old = join("old", "sesame", 1);
		check.check("a wrong password or an old version is refused", "Wrong password".equals(wrong.refused) && old.refused != null
				&& server.lobby().playerCount() == 0, wrong.refused + " / " + old.refused);
		clients.clear();

		Client a = join("ann", "sesame", Protocol.VERSION);
		// Long enough for the floor to be hunting ann, which bob's copy then has to cope with.
		until(200, () -> false);
		Client b = join("bob", "sesame", Protocol.VERSION);
		check.check("two players join one floor", server.lobby().rooms().size() == 1 && server.lobby().playerCount() == 2
				&& a.world.containsKey(b.welcome.heroId()) && b.world.containsKey(a.welcome.heroId()),
				"snapshot " + (a.snapshot.floor().length + a.snapshot.hero().length) + " bytes");
		check.check("another hero's arrival leaves a player's quickslots alone", !a.slotsTaken && !b.slotsTaken, "");

		Lobby.Slot slot = server.lobby().slots().get(0);
		Room room = slot.room();
		Hero ha = slot.heroes().get(0), hb = slot.heroes().get(1);
		room.withGlobals(() -> {
			for (Mob m : new ArrayList<>(room.level().mobs)) Actor.remove(m);
			room.level().mobs.clear();
			ha.HP = ha.HT = hb.HP = hb.HT = 1000;
		});
		until(20, () -> false);

		// Walk somewhere with one click, and step with the keys.
		int start = ha.pos, goal = far(room, ha);
		int w = room.level().width();
		a.send(new Messages.Act(goal % w, goal / w));
		boolean arrived = until(4000, () -> a.me()[0] == goal % w && a.me()[1] == goal / w);
		until(40, () -> false);
		int from = hb.pos, dir = step(room, hb);
		b.send(new Messages.Move((from + dir) % w - from % w, (from + dir) / w - from / w));
		boolean stepped = until(2000, () -> hb.pos == from + dir);
		until(40, () -> false);
		String da = differs(a), db = differs(b);
		check.check("clicks and keys move heroes, and both players see it", arrived && stepped && da == null && db == null,
				"from " + start + " to " + goal + ", at " + ha.pos + " ready " + ha.ready + " doing " + ha.curAction + ": arrived " + arrived + ", stepped " + stepped + (da == null ? "" : ", ann: " + da) + (db == null ? "" : ", bob: " + db));

		// Nonsense from a client changes nothing.
		int before = ha.pos;
		a.send(new Messages.Act(-5, 100_000));
		a.send(new Messages.Target(987654));
		a.send(new Messages.UseItem(99, "THROW", 1));
		until(80, () -> false);
		check.check("nonsense from a player is ignored", ha.pos == before && !a.conn.closed(), "");

		// Another click on the way takes the place of the first at once.
		int away = far(room, ha);
		a.send(new Messages.Act(away % w, away / w));
		until(2000, () -> ha.pos != before);
		int turned = ha.pos;
		a.send(new Messages.Act(before % w, before / w));
		int[] on = {0};
		boolean back = until(2000, () -> {
			if (ha.pos != turned && ha.pos != before) on[0]++;
			return ha.pos == before;
		});
		check.check("a click on the way takes the place of the one before", turned != before && back && on[0] == 0, "back " + back + ", elsewhere for " + on[0]);

		away(room, ha, hb, a, b);
		friends(room, ha, hb, a);
		tooMuch(room, ha, hb, a, b);
		items(room, ha, hb, a, b);

		boolean calm = !a.fighting && !b.fighting;
		int quiet = a.foeTurns;
		// Both fight, in their own modes; one of the rats arrives mid-game.
		Rat[] rats = {rat(room, ha), rat(room, hb)};
		a.send(new Messages.Mode(AttackMode.AUTO));
		// Auto carries on a fight the player starts, so ann clicks the rat once - after seeing it, since
		// a new enemy coming into view stops whatever the hero is doing.
		until(40, () -> false);
		a.send(new Messages.Act(rats[0].pos % w, rats[0].pos / w));
		b.send(new Messages.Mode(AttackMode.MANUAL));
		int swings = a.swings;
		until(400, () -> false);
		int untouched = rats[1].HT - rats[1].HP;
		b.send(new Messages.Target(rats[1].id()));
		b.send(new Messages.Attack(true));
		boolean hurt = until(4000, () -> rats[0].HP < rats[0].HT && rats[1].HP < rats[1].HT);
		b.send(new Messages.Attack(false));
		until(40, () -> false);
		hb.exp += 3;
		boolean known = until(40, () -> a.members.stream().anyMatch(m -> m.heroId() == hb.id() && m.level() == hb.lvl && m.exp() == hb.exp && m.expMax() == hb.maxExp()
				&& m.hp() == hb.HP && m.heroClass().equals(hb.heroClass.name())));
		check.check("friends are told of each other's health and experience", known, a.members + "");
		check.check("both players are told when their hero is in a fight", calm && a.fighting && b.fighting, calm + " " + a.fighting + " " + b.fighting);
		check.check("each player is told of the turns of the enemy they face", a.foeTurns > quiet + 2 && b.foeTurns > 2 && Math.abs(a.foeTurn - 0.75f) < 0.06f && Math.abs(b.foeTurn - 0.75f) < 0.06f,
				String.format("%d and %d turns, of %.2f and %.2f s", a.foeTurns - quiet, b.foeTurns, a.foeTurn, b.foeTurn));
		int[] ids = {ha.id(), hb.id(), rats[0].id(), rats[1].id()};
		boolean all = true;
		for (int id : ids) all &= a.turns.getOrDefault(id, 0) > 0 && a.turns.get(id).equals(b.turns.get(id));
		check.check("each player is told of everyone's turns in the fight", all, a.turns + " and " + b.turns + ", heroes " + ids[0] + " " + ids[1] + ", rats " + ids[2] + " " + ids[3]);
		check.check("both players are told who hit whom, with the same damage", a.told.equals(a.dealt) && b.told.equals(b.dealt), a.told + " and " + b.told);
		check.check("both players are told who dealt how much", a.dealt.getOrDefault(ha.id(), 0) > 0 && a.dealt.getOrDefault(rats[0].id(), 0) + a.dealt.getOrDefault(rats[1].id(), 0) > 0 && a.dealt.equals(b.dealt), a.dealt + " and " + b.dealt);
		da = differs(a);
		db = differs(b);
		check.check("two players fight on one floor", hurt && untouched == 0 && a.swings > swings && da == null && db == null,
				"rats lost " + (rats[0].HT - rats[0].HP) + " and " + (rats[1].HT - rats[1].HP) + " HP, " + (a.swings - swings) + " swings seen"
						+ (da == null ? "" : ", ann: " + da) + (db == null ? "" : ", bob: " + db));

		// A kill on the floor pays the others half of it, rounded up. Ann slays; Bob stands by with
		// what he had, and the share is half of nine, rounded up to five.
		int annExp = ha.exp, bobExp = hb.exp;
		Rat shared = rat(room, ha);
		shared.EXP = 9;
		room.withHero(ha, () -> shared.die(null));
		boolean xpShared = until(2000, () -> a.own.exp == annExp + 9 && b.own.exp == bobExp + 5
				&& a.members.stream().anyMatch(m -> m.heroId() == hb.id() && m.exp() == bobExp + 5 && m.level() == hb.lvl)
				&& b.members.stream().anyMatch(m -> m.heroId() == ha.id() && m.exp() == annExp + 9 && m.level() == ha.lvl && m.alive()));
		check.check("a kill on the floor is shared, half to each other hero", xpShared,
				"ann " + a.own.exp + " of " + (annExp + 9) + ", bob " + b.own.exp + " of " + (bobExp + 5)
						+ ", rows " + a.members + " " + b.members);

		// One dies; the other keeps playing at the normal pace.
		float clock = room.clock();
		int turns = room.actions();
		room.withHero(ha, () -> ha.die(null));
		boolean told = until(2000, () -> a.me()[2] <= 0 && b.world.get(a.welcome.heroId())[2] <= 0);
		until(400, () -> false);
		float passed = room.clock() - clock;
		int rate = Math.round((room.actions() - turns) / passed);
		check.check("one hero's death leaves the floor running for the other", told && hb.isAlive() && passed >= 9.9f && rate < 200 && room.spins() == 0,
				String.format("%.1f s played on, %d turns a second, %d stuck", passed, rate, room.spins()));

		// A hero who has fallen earns nothing more from the floor's kills. Ann lies dead at her
		// shared nine; the small kill pays Bob his one, and leaves her row untouched.
		int living = hb.exp;
		Rat fallen = rat(room, hb);
		fallen.EXP = 1;
		room.withHero(hb, () -> fallen.die(null));
		boolean xpFallen = until(2000, () -> b.own.exp == living + 1
				&& b.members.stream().anyMatch(m -> m.heroId() == ha.id() && m.exp() == annExp + 9 && !m.alive()));
		check.check("a fallen hero earns nothing from the floor's kills", xpFallen,
				"bob " + b.own.exp + " of " + (living + 1) + ", rows " + b.members + " " + a.members);

		// The party's share of the drop. Ann lies dead and Bob stands alone, so a kill drops what it
		// always would. Two more join, and the same enemy drops twice over; gear never scales. Healing
		// grows faster: three and a half times for three.
		Acidic lone = critter(room, hb, new Acidic());
		int loneCell = lone.pos;
		int oneBefore = drops(room, loneCell, PotionOfExperience.class);
		room.withHero(hb, () -> lone.die(null));
		int oneAfter = drops(room, loneCell, PotionOfExperience.class);
		check.check("with one hero living, a slain enemy drops what it always would", oneAfter == oneBefore + 1,
				oneAfter + " potions of experience at " + loneCell + ", " + oneBefore + " before");

		Client cal = join("cal", "sesame", Protocol.VERSION);
		Client dan = join("dan", "sesame", Protocol.VERSION);
		boolean joined = until(2000, () -> room.heroes().stream().filter(Hero::isAlive).count() == 3);
		Acidic pair = critter(room, hb, new Acidic());
		int pairCell = pair.pos;
		int twoBefore = drops(room, pairCell, PotionOfExperience.class);
		room.withHero(hb, () -> pair.die(null));
		int twoAfter = drops(room, pairCell, PotionOfExperience.class);
		check.check("with three heroes living, the same enemy drops twice over", joined && twoAfter == twoBefore + 2,
				"living " + room.heroes().stream().filter(Hero::isAlive).count() + ", " + twoAfter + " potions at "
						+ pairCell + ", " + twoBefore + " before");

		CureRat curing = critter(room, hb, new CureRat());
		int cureCell = curing.pos, curesBefore = drops(room, cureCell, PotionOfHealing.class);
		room.withHero(hb, () -> curing.die(null));
		int cures = drops(room, cureCell, PotionOfHealing.class) - curesBefore;
		MealRat feeding = critter(room, hb, new MealRat());
		int mealCell = feeding.pos, mealsBefore = drops(room, mealCell, MysteryMeat.class);
		room.withHero(hb, () -> feeding.die(null));
		int meals = drops(room, mealCell, MysteryMeat.class) - mealsBefore;
		check.check("healing and food from a slain enemy are enough for each of the three", cures >= 3 && cures <= 4 && meals >= 3 && meals <= 4,
				cures + " healing, " + meals + " meat");

		GearRat armored = critter(room, hb, new GearRat());
		int armoredCell = armored.pos;
		int gearBefore = drops(room, armoredCell, LeatherArmor.class);
		room.withHero(hb, () -> armored.die(null));
		int gearAfter = drops(room, armoredCell, LeatherArmor.class);
		check.check("gear from a slain enemy is never doubled", gearAfter == gearBefore + 1,
				gearAfter + " armors at " + armoredCell + ", " + gearBefore + " before");

		// The kill that raises the killer past the enemy's last worthwhile level is still shared.
		Hero hc = room.heroes().stream().filter(h -> h.id() == cal.welcome.heroId()).findFirst().orElseThrow();
		int bobLevel = hb.lvl;
		hc.exp = 0;
		Rat last = rat(room, hb);
		last.EXP = 9;
		last.maxLvl = hb.lvl;
		room.withHero(hb, () -> {
			hb.exp = hb.maxExp() - 1;
			last.die(null);
			hb.HP = hb.HT = 1000; // a new level counts health anew
		});
		check.check("a kill that raises the killer's level is shared all the same", hb.lvl == bobLevel + 1 && hb.lvl > last.maxLvl && hc.exp == 5,
				"bob from level " + bobLevel + " to " + hb.lvl + ", cal has " + hc.exp + " of 5");

		// The joiners go back the way they came, and the floor is as the leaving checks expect it.
		cal.conn.close(1000, "bye");
		dan.conn.close(1000, "bye");
		clients.remove(cal);
		clients.remove(dan);
		boolean guestsLeft = until(2000, () -> room.heroes().stream().filter(Hero::isAlive).count() == 1);
		check.check("joiners who leave take their heroes along", guestsLeft,
				room.heroes().size() + " heroes on the floor, "
						+ room.heroes().stream().filter(Hero::isAlive).count() + " living");

		// The first player leaves, and the hero goes with them.
		int gone = a.welcome.heroId();
		a.conn.close(1000, "bye");
		clients.remove(a);
		boolean left = until(2000, () -> !b.world.containsKey(gone) && b.party == 1);
		until(200, () -> false);
		db = differs(b);
		check.check("a player who leaves takes their hero along", left && room.heroes().size() == 1 && db == null && !b.orphan,
				db == null ? "" : db);

		// Silence for too long ends the connection, and an empty floor closes.
		now += 60_000;
		boolean dropped = until(2000, b.conn::closed);
		float stopped = room.clock();
		until(80, () -> false);
		check.check("a silent player is dropped, and the floor waits", dropped && server.lobby().playerCount() == 0 && room.heroes().isEmpty() && room.clock() == stopped, b.conn.closeReason());
		strangers();
	}

	/** Orders that reach too far, name what is not theirs, or come too often. */
	private static boolean afk(Client c, Hero h) { return c.members.stream().anyMatch(m -> m.heroId() == h.id() && m.afk()); }

	/** Bob goes away from the keyboard and comes back. */
	private void away(Room room, Hero ha, Hero hb, Client a, Client b) throws IOException, InterruptedException {
		int w = room.level().width(), at = hb.pos, exp = hb.exp;
		b.send(new Messages.Order(Messages.Order.AFK, ""));
		boolean told = until(200, () -> afk(a, hb) && afk(b, hb) && a.lines.stream().anyMatch(l -> l.contains("Bob is AFK.")));
		check.check("everyone is told who is AFK", told, a.lines + "");

		Rat rat = rat(room, hb);
		room.withGlobals(() -> rat.aggro(hb));
		int hp = hb.HP;
		until(400, () -> false);
		room.withHero(hb, () -> hb.damage(5, rat));
		check.check("nothing hurts whoever is AFK, and nobody hunts them", hb.HP == hp && !b.fighting, "HP " + hb.HP + " of " + hp + ", fighting " + b.fighting);
		rat.EXP = 4;
		int annExp = ha.exp, annLevel = ha.lvl;
		room.withHero(ha, () -> rat.die(null));
		until(20, () -> false);
		check.check("whoever is AFK earns nothing from the others' kills", hb.exp == exp && (ha.exp != annExp || ha.lvl != annLevel), hb.exp + " of " + exp);

		a.send(new Messages.Act(at % w, at / w));
		boolean through = until(4000, () -> ha.pos == at) && hb.pos == at;
		until(40, () -> false);
		b.send(new Messages.Order(Messages.Order.AFK, ""));
		boolean back = until(200, () -> !afk(a, hb) && a.lines.stream().anyMatch(l -> l.contains("Bob is back.")));
		until(20, () -> false);
		check.check("others walk through whoever is AFK, who comes back beside them", through && back && hb.pos != ha.pos && hb.invisible == 0 && differs(a) == null && differs(b) == null,
				"through " + through + ", back " + back + ", ann at " + ha.pos + ", bob at " + hb.pos + ", hidden " + hb.invisible);

		b.send(new Messages.Order(Messages.Order.AFK, ""));
		until(200, () -> afk(a, hb));
		int from = hb.pos, dir = step(room, hb);
		b.send(new Messages.Move((from + dir) % w - from % w, (from + dir) / w - from / w));
		boolean moved = until(2000, () -> hb.pos == from + dir && !afk(a, hb));
		check.check("moving ends being AFK", moved, "at " + hb.pos + " from " + from);

		Rat near = rat(room, hb);
		until(20, () -> false);
		b.send(new Messages.Order(Messages.Order.AFK, ""));
		boolean refused = until(200, () -> b.lines.stream().anyMatch(l -> l.contains("Not while an enemy")));
		check.check("nobody goes AFK with an enemy in sight", refused && !afk(a, hb), "");
		room.withGlobals(() -> {
			Actor.remove(near);
			room.level().mobs.clear();
			ha.HP = ha.HT;
			hb.HP = hb.HT;
		});
		until(80, () -> false);
	}

	private void tooMuch(Room room, Hero ha, Hero hb, Client a, Client b) throws IOException, InterruptedException {
		int w = room.level().width();
		Item staff = hb.belongings.weapon;
		a.send(new Messages.UseItem(Carried.id(staff), "UNEQUIP", 0));
		a.send(new Messages.UseItem(Carried.id(staff), "DROP", 0));
		until(80, () -> false);
		check.check("nobody can use what another player carries", hb.belongings.weapon == staff && ha.belongings.weapon != staff, "");

		Rat rat = rat(room, ha);
		int away = far(room, ha);
		room.withGlobals(() -> { rat.pos = away; rat.HP = rat.HT = 500; });
		until(4, () -> false);
		a.send(new Messages.Mode(AttackMode.MANUAL));
		a.send(new Messages.Target(rat.id()));
		a.send(new Messages.Attack(true));
		until(16, () -> false);
		a.send(new Messages.Attack(false));
		int apart = room.level().distance(ha.pos, rat.pos), hp = rat.HP;
		room.withGlobals(() -> { Actor.remove(rat); room.level().mobs.remove(rat); });
		until(20, () -> false);
		check.check("nobody can hit an enemy out of reach", apart > 2 && hp == 500, "at " + apart + " steps, HP " + hp);

		int heard = b.chat.size();
		for (int i = 0; i < 40; i++) a.send(new Messages.Chat("line " + i + "\nof many"));
		until(40, () -> b.chat.size() > heard + 5);
		boolean few = b.chat.size() == heard + 5 && b.chat.get(heard).equals("line 0 of many") && a.lines.stream().anyMatch(l -> l.contains("too fast"));
		check.check("a flood of chat stops after a few lines", few, (b.chat.size() - heard) + " lines came through");

		// Fifty orders in every beat for a second, none of them a crime by itself.
		int from = ha.pos, at = far(room, ha);
		for (int k = 0; k < 40; k++) {
			for (int i = 0; i < 50; i++) a.send(new Messages.Act((i % 2 == 0 ? at : from) % w, (i % 2 == 0 ? at : from) / w));
			until(1, () -> false);
		}
		until(20, () -> false);
		int bob = hb.pos, dir = step(room, hb);
		b.send(new Messages.Move((bob + dir) % w - bob % w, (bob + dir) / w - bob / w));
		boolean plays = until(200, () -> hb.pos == bob + dir);
		until(400, () -> false);
		a.send(new Messages.Act(from % w, from / w));
		boolean again = until(4000, () -> ha.pos == from && ha.ready);
		check.check("a flood of orders neither stops the others nor ends the game", plays && again && !a.conn.closed() && server.failures() == 0, "bob plays " + plays + ", ann again " + again + " " + a.conn.closeReason());
	}

	/** People at the door who are not playing. */
	private void strangers() throws IOException, InterruptedException {
		try (Socket silent = new Socket("127.0.0.1", server.port())) {
			long t = System.nanoTime();
			Client c = join("cat", "sesame", Protocol.VERSION);
			long ms = (System.nanoTime() - t) / 1_000_000;
			check.check("someone who connects and says nothing keeps nobody waiting", silent.isConnected() && c.welcome != null && ms < 5000, ms + " ms");
			c.send(new Messages.Chat("x".repeat(9000)));
			check.check("a message far too long ends the connection", until(400, c.conn::closed) && c.conn.closeReason().equals("message too long"), c.conn.closeReason());
			clients.remove(c);
			until(40, () -> false);
		}
		String last = "";
		for (int i = 0; i < 6; i++) last = join("eve", "guess " + i, Protocol.VERSION).refused;
		String right = join("eve", "sesame", Protocol.VERSION).refused;
		clients.clear();
		now += 61_000;
		Client later = join("eve", "sesame", Protocol.VERSION);
		check.check("guessing the password has to wait", last != null && last.startsWith("Too many") && right != null && right.startsWith("Too many") && later.welcome != null, last + " / " + right + " / " + later.refused);
		listed();
		waiting(later);
	}

	/** A game is only in the list if it wants to be, and one server also names the others beside it. */
	private void listed() throws IOException, InterruptedException {
		try (GameServer other = new GameServer(0, InetAddress.getLoopbackAddress(), "", 99)) {
			other.list("Open dungeon");
			List<Messages.Games.Game> none = look(other, false);
			server.list("", other.port(), 1);
			List<Messages.Games.Game> one = look(other, true);
			server.list("Locked dungeon", other.port());
			List<Messages.Games.Game> two = look(other, true);
			check.check("a private game is not in the list, the public one beside it is", none.isEmpty()
					&& one.equals(List.of(new Messages.Games.Game("Open dungeon", other.port(), 0, Lobby.MAX_PLAYERS, false))), none + ", " + one);
			check.check("a public game with a password is in the list, and still wants it", two.size() == 2 && two.get(0).locked() && two.get(0).port() == server.port()
					&& two.get(0).players() == lobbySize() && !two.get(1).locked() && "Wrong password".equals(join("fay", "", Protocol.VERSION).refused), two + "");
		}
	}

	/** Whoever joins is in the lobby first: seen, heard, and on no floor. */
	private void waiting(Client eve) throws IOException, InterruptedException {
		Client gil = join("gil", "sesame", Protocol.VERSION);
		boolean in = until(200, () -> gil.members.size() == 2 && eve.members.size() == 2);
		Messages.Party.Member own = gil.members.stream().filter(m -> m.name().equals("gil")).findFirst().orElse(null);
		String twin = join("GIL", "sesame", Protocol.VERSION).refused;
		gil.send(new Messages.Chat("may I come in?"));
		gil.send(new Messages.Act(5, 5));
		boolean heard = until(200, () -> eve.chat.contains("may I come in?"));
		check.check("whoever joins waits in the lobby, seen and heard by the others", in && heard && gil.welcome == null && own != null && own.depth() == 0 && own.heroId() == 0
				&& lobbySize() == 1 && twin != null && twin.contains("already here"), gil.members + ", " + twin);
		gil.enter();
		boolean down = until(200, () -> gil.welcome != null && gil.members.stream().allMatch(m -> m.depth() == 1) && gil.world.size() > 1);
		check.check("they go down when they want to", down && lobbySize() == 2, "" + gil.members);
		Client gone = join("hal", "sesame", Protocol.VERSION);
		until(20, () -> false);
		gone.conn.close(1000, "");
		check.check("a place in the lobby is free again when they leave", until(200, () -> eve.members.size() == 2), "" + eve.members);
	}

	private int lobbySize() { return server.lobby().playerCount(); }

	private List<Messages.Games.Game> look(GameServer other, boolean all) throws IOException, InterruptedException {
		CompletableFuture<List<Messages.Games.Game>> answer = CompletableFuture.supplyAsync(() -> {
			try {
				return Listing.ask("127.0.0.1", server.port(), all, 8000);
			} catch (IOException e) {
				throw new java.io.UncheckedIOException(e);
			}
		});
		until(4000, () -> {
			other.beat(now);
			return answer.isDone();
		});
		return answer.join();
	}

	/** With attacks by hand a player can strike a friend they pick; nothing else ever does. */
	private void friends(Room room, Hero ha, Hero hb, Client a) throws IOException, InterruptedException {
		int was = hb.pos, beside = ha.pos + step(room, ha);
		room.withHero(hb, () -> { hb.pos = beside; hb.HP = hb.HT; });
		until(4, () -> false);
		int w = room.level().width();
		a.send(new Messages.Mode(AttackMode.AUTO));
		a.send(new Messages.Target(hb.id()));
		a.send(new Messages.Attack(true));
		until(100, () -> false);
		boolean spared = hb.HP == hb.HT;
		a.send(new Messages.Mode(AttackMode.MANUAL));
		until(100, () -> false);
		a.send(new Messages.Attack(false));
		spared &= hb.HP == hb.HT;
		int stood = ha.pos;
		for (int i = 0; i < 40 && hb.HP == hb.HT; i++) {
			a.send(new Messages.Target(hb.id()));
			until(50, () -> hb.HP < hb.HT);
		}
		check.check("only a player's own hand strikes a friend", spared && hb.HP < hb.HT && ha.pos == stood, "spared " + spared + ", HP " + hb.HP + " of " + hb.HT);
		room.withHero(hb, () -> { hb.pos = was; hb.HP = hb.HT; });
		until(20, () -> false);
	}

	/** Both players loot, wear, drop, throw and drink their own things, and nobody else's. */
	private void items(Room room, Hero ha, Hero hb, Client a, Client b) throws IOException, InterruptedException {
		int w = room.level().width();
		boolean start = until(200, () -> a.item(Food.class) != null && b.item(MagesStaff.class) != null);
		check.check("each player is told what they carry", start && sameBag(room, ha, a) && sameBag(room, hb, b), bags(room, ha, a));

		int here = ha.pos + step(room, ha);
		PotionOfHealing healing = new PotionOfHealing();
		room.withHero(ha, () -> {
			healing.quantity(3);
			room.level().drop(new Gold(50), here);
			room.level().drop(healing, here);
			room.level().drop(new LeatherArmor(), here);
		});
		boolean shown = until(400, () -> a.heaps.getOrDefault(here, 0) == 3 && b.heaps.getOrDefault(here, 0) == 3);
		a.send(new Messages.Act(here % w, here / w));
		boolean looted = until(4000, () -> a.item(LeatherArmor.class) != null && a.item(PotionOfHealing.class) != null && a.gold == 50
				&& a.heaps.get(here) == 0 && b.heaps.get(here) == 0);
		check.check("a player loots a pile, and it is theirs alone", shown && looted && b.gold == 0 && b.item(LeatherArmor.class) == null
				&& a.lines.stream().anyMatch(l -> l.contains("leather armor")) && b.lines.stream().noneMatch(l -> l.contains("leather armor")),
				"shown " + shown + ", gold " + a.gold + " and " + b.gold + ", " + a.lines);

		// Wearing something new, and the same item object staying the same through every update.
		LeatherArmor armor = a.item(LeatherArmor.class);
		a.use(armor, EquipableItem.AC_EQUIP, 0);
		// A warrior is asked about the seal on the old armour; the other player hears nothing of it.
		boolean seal = until(4000, () -> a.question != null);
		Messages.Question q = a.question;
		if (seal) a.answer(0);
		// The armour goes on before the question, so the seal is what arrives last.
		boolean worn = until(4000, () -> a.own.belongings.armor == armor && armor.checkSeal() != null && ha.belongings.armor instanceof LeatherArmor);
		check.check("a player puts on armour", seal && b.question == null && worn && sameBag(room, ha, a), "asked " + seal + ", worn " + worn + ", armour " + a.own.belongings.armor + " on the host " + ha.belongings.armor);

		// A quickslot is the player's own choice, and the host remembers it.
		a.send(new Messages.Slot(3, a.known.id(a.item(PotionOfHealing.class))));
		boolean slotted = until(400, () -> a.slots.getItem(3) instanceof PotionOfHealing);
		check.check("a player fills a quickslot", slotted && !(b.slots.getItem(3) instanceof PotionOfHealing), "slot 4 holds " + a.slots.getItem(3));

		int feet = ha.pos;
		a.use(a.item(PotionOfHealing.class), Item.AC_DROP, 2);
		boolean dropped = until(2000, () -> a.item(PotionOfHealing.class).quantity() == 1 && b.heaps.getOrDefault(feet, 0) == 1);
		check.check("a player drops part of a stack", dropped, "kept " + a.item(PotionOfHealing.class));

		room.withGlobals(() -> ha.HP = 10);
		int most = ha.HT;
		// While a stick is held, which goes on asking for steps before the potion has had its turn.
		int[] ways = {1, -1};
		a.send(new Messages.Move(1, 0));
		until(2, () -> false);
		a.use(a.item(PotionOfHealing.class), Potion.AC_DRINK, 0);
		for (int i = 0; i < 12; i++) {
			a.send(new Messages.Move(ways[i / 3 % 2], 0));
			until(1, () -> false);
		}
		boolean drunk = until(4000, () -> a.item(PotionOfHealing.class) == null && a.me()[2] > 10);
		check.check("a player drinks a potion, also while walking", drunk && ha.HT == most && a.own.HT == most, "HP " + a.me()[2] + " of " + a.own.HT);

		// Throwing asks where. Both players are asked at once, and each answer goes with its own item.
		room.withHero(hb, () -> new ThrowingStone().quantity(2).collect());
		until(400, () -> b.item(ThrowingStone.class) != null);
		int stones = a.item(ThrowingStone.class).quantity();
		a.use(a.item(ThrowingStone.class), Item.AC_THROW, 0);
		b.use(b.item(ThrowingStone.class), Item.AC_THROW, 0);
		boolean asked = until(2000, () -> a.question != null && b.question != null);
		int ta = ha.pos + step(room, ha), tb = hb.pos + step(room, hb);
		if (asked) {
			a.answer(ta);
			b.answer(tb);
		}
		boolean thrown = until(4000, () -> a.item(ThrowingStone.class) != null && a.item(ThrowingStone.class).quantity() == stones - 1
				&& b.item(ThrowingStone.class) != null && b.item(ThrowingStone.class).quantity() == 1);
		until(40, () -> false);
		check.check("two players throw at the same time", asked && thrown && a.heaps.getOrDefault(ta, 0) > 0 && b.heaps.getOrDefault(tb, 0) > 0,
				"asked " + asked + ", thrown " + thrown + ", landed " + a.heaps.get(ta) + " and " + b.heaps.get(tb));

		// A question can be left open, and backed out of.
		a.use(a.item(ThrowingStone.class), Item.AC_THROW, 0);
		until(2000, () -> a.question != null);
		a.answer(-1);
		until(80, () -> false);
		check.check("backing out of a throw keeps the item", a.item(ThrowingStone.class).quantity() == stones - 1, "");

		// Searching takes the hero's time and costs hunger, like in a window.
		int hunger = ha.buff(Hunger.class).hunger();
		a.send(new Messages.Order(Messages.Order.SEARCH, ""));
		boolean busy = until(400, () -> ha.buff(Hunger.class).hunger() > hunger);
		boolean done = until(2000, () -> ha.ready);
		boolean lit = a.searched.size() > 3 && a.searched.get(0) == ha.pos && !a.searched.subList(1, a.searched.size()).contains(ha.pos) && b.searched.equals(a.searched);
		check.check("the cells a hero searches light up in every window", lit, a.searched + " and " + b.searched + " around " + ha.pos);

		// Talents: one point per level, and not one more.
		room.withHero(ha, () -> ha.earnExp(ha.maxExp(), getClass()));
		boolean level = until(400, () -> a.own.lvl == 2);
		Talent t = ha.talents.get(0).keySet().iterator().next();
		for (int i = 0; i < 5; i++) a.send(new Messages.Order(Messages.Order.TALENT, t.name()));
		boolean learnt = until(400, () -> a.own.pointsInTalent(t) > 0);
		until(40, () -> false);
		int spent = ha.pointsInTalent(t), left = ha.talentPointsAvailable(1);
		check.check("searching, levels and talents", busy && done && level && learnt && spent + left <= 2 && left == 0 || busy && done && level && learnt && spent == t.maxPoints(),
				"busy " + busy + ", done " + done + ", level " + a.own.lvl + ", points " + spent + ", left " + left);
		check.check("after all that both bags still match, and no order broke a rule", server.failures() == 0 && sameBag(room, ha, a) && sameBag(room, hb, b), bags(room, ha, a) + " / " + bags(room, hb, b));
	}

	private boolean sameBag(Room room, Hero h, Client c) throws IOException, InterruptedException {
		return until(200, () -> list(h).equals(list(c.own)));
	}

	private static String bags(Room room, Hero h, Client c) { return "host " + list(h) + ", player " + list(c.own); }

	static List<String> list(Hero h) {
		List<String> all = new ArrayList<>();
		for (Item i : h.belongings) if (i != null) all.add(i.getClass().getSimpleName() + (i.isEquipped(h) ? " worn" : "") + " x" + i.quantity() + " +" + i.level());
		all.sort(null);
		return all;
	}

	/** One critter beside the hero, on the first free neighbour cell. */
	static <T extends Mob> T critter(Room room, Hero h, T mob) {
		mob.HP = mob.HT = 100_000;
		room.withGlobals(() -> {
			for (int o : PathFinder.NEIGHBOURS8) {
				if (!room.level().passable[h.pos + o] || Actor.findChar(h.pos + o) != null) continue;
				mob.pos = h.pos + o;
				break;
			}
			room.level().mobs.add(mob);
			Stage.dress(mob);
			Actor.add(mob);
		});
		return mob;
	}

	static Rat rat(Room room, Hero h) { return critter(room, h, new Rat()); }

	/** A rat that drops leather armor, to prove that gear never scales with the party. */
	static class GearRat extends Rat {
		{
			loot = LeatherArmor.class;
			lootChance = 1f;
		}
	}

	static class CureRat extends Rat {
		{
			loot = PotionOfHealing.class;
			lootChance = 1f;
		}
	}

	static class MealRat extends Rat {
		{
			loot = MysteryMeat.class;
			lootChance = 1f;
		}
	}

	/** How many of one kind of thing lie on a cell's heap. */
	private static int drops(Room room, int cell, Class<? extends Item> what) {
		int[] n = {0};
		room.withGlobals(() -> {
			Heap heap = room.level().heaps.get(cell);
			if (heap != null) for (Item i : heap.items) if (what.isInstance(i)) n[0] += i.quantity();
		});
		return n[0];
	}

	/** A cell some steps away with nothing on it that a click would do instead of walking. */
	static int far(Room room, Hero h) {
		int[] best = {h.pos};
		room.withGlobals(() -> {
			// The game only finds paths over cells the players have seen.
			boolean[] known = new boolean[room.level().length()];
			for (int c = 0; c < known.length; c++) known[c] = room.level().passable[c] && room.level().visited[c];
			PathFinder.buildDistanceMap(h.pos, known);
			int most = 0;
			for (int c = 0; c < room.level().length(); c++) {
				int d = PathFinder.distance[c];
				if (d == Integer.MAX_VALUE || d > 8 || d <= most || !plain(room, c)) continue;
				most = d;
				best[0] = c;
			}
		});
		return best[0];
	}

	private static boolean plain(Room room, int c) {
		return room.level().passable[c] && !room.level().avoid[c] && room.level().heaps.get(c) == null
				&& room.level().getTransition(c) == null && Actor.findChar(c) == null;
	}

	/** The offset of a free cell beside the hero. */
	static int step(Room room, Hero h) {
		int[] out = {0};
		room.withGlobals(() -> { for (int o : PathFinder.NEIGHBOURS8) if (plain(room, h.pos + o)) out[0] = o; });
		return out[0];
	}
}
