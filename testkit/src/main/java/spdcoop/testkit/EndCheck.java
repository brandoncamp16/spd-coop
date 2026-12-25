package spdcoop.testkit;

import com.shatteredpixel.shatteredpixeldungeon.Badges;
import com.shatteredpixel.shatteredpixeldungeon.Dungeon;
import com.shatteredpixel.shatteredpixeldungeon.Rankings;
import com.shatteredpixel.shatteredpixeldungeon.Statistics;
import com.shatteredpixel.shatteredpixeldungeon.actors.Actor;
import com.shatteredpixel.shatteredpixeldungeon.actors.hero.Hero;
import com.shatteredpixel.shatteredpixeldungeon.items.Amulet;
import com.shatteredpixel.shatteredpixeldungeon.items.Item;
import com.shatteredpixel.shatteredpixeldungeon.items.bags.VelvetPouch;
import com.shatteredpixel.shatteredpixeldungeon.items.potions.Potion;
import com.shatteredpixel.shatteredpixeldungeon.items.potions.PotionOfFrost;
import com.shatteredpixel.shatteredpixeldungeon.items.scrolls.ScrollOfIdentify;
import com.shatteredpixel.shatteredpixeldungeon.items.scrolls.exotic.ScrollOfDivination;
import com.shatteredpixel.shatteredpixeldungeon.items.trinkets.Trinket;
import com.shatteredpixel.shatteredpixeldungeon.items.trinkets.TrinketCatalyst;
import com.shatteredpixel.shatteredpixeldungeon.levels.Level;
import com.shatteredpixel.shatteredpixeldungeon.levels.Terrain;
import com.shatteredpixel.shatteredpixeldungeon.plants.Firebloom;
import com.watabou.utils.PathFinder;
import java.io.IOException;
import java.net.InetAddress;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.function.BooleanSupplier;
import spdcoop.net.Messages;
import spdcoop.net.Protocol;
import spdcoop.server.GameServer;
import spdcoop.server.Room;

/** Brewing at a pot, and the Amulet: what it asks, and how it ends the run for everyone. */
final class EndCheck {
	private final NetCheck.Check check;
	private final GameServer server;
	private final Path file = Files.createTempDirectory("spdcoop").resolve("run.dat");
	private final List<NetCheck.Client> clients = new ArrayList<>();
	private long now = 1_000_000;

	private EndCheck(NetCheck.Check check) throws IOException {
		this.check = check;
		server = new GameServer(0, InetAddress.getLoopbackAddress(), "", 4242, file, false);
	}

	static void run(NetCheck.Check check) {
		try {
			EndCheck c = new EndCheck(check);
			try {
				c.play();
			} finally {
				for (NetCheck.Client x : c.clients) x.conn.close(1000, "");
				c.server.close();
				Files.deleteIfExists(c.file);
				Files.deleteIfExists(c.file.getParent());
			}
		} catch (Exception e) {
			e.printStackTrace();
			check.check("brewing and the Amulet", false, e.toString());
		}
	}

	private boolean until(int beats, long ms, BooleanSupplier done) throws IOException, InterruptedException {
		for (int i = 0; i < beats; i++) {
			server.beat(now += ms);
			if (ms > 100 || i % 80 == 79) for (NetCheck.Client c : clients) c.send(new Messages.Ping(now));
			Thread.sleep(1);
			for (NetCheck.Client c : clients) c.read();
			if (done.getAsBoolean()) return true;
		}
		return false;
	}

	private boolean until(int beats, BooleanSupplier done) throws IOException, InterruptedException { return until(beats, 25, done); }

	private NetCheck.Client join(String name, String cls) throws IOException, InterruptedException {
		NetCheck.Client c = new NetCheck.Client(server.port(), name, "", Protocol.VERSION, cls);
		clients.add(c);
		until(2000, () -> c.party > 0 && c.bags > 0);
		return c;
	}

	/** Presses the button that starts with these words. */
	private boolean press(NetCheck.Client c, String words) throws Exception {
		if (!until(200, () -> c.question != null)) return false;
		for (int i = 0; i < c.question.choices().size(); i++) {
			if (!c.question.choices().get(i).startsWith(words) || !c.question.usable().contains(i)) continue;
			c.answer(i);
			return true;
		}
		return false;
	}

	private boolean pick(NetCheck.Client c, Class<? extends Item> what) throws Exception {
		if (!until(200, () -> c.question != null && c.question.kind() == Messages.Question.KIND_ITEM)) return false;
		int id = c.known.id(c.item(what));
		if (!c.question.usable().contains(id)) return false;
		c.answer(id);
		return true;
	}

	private void click(Room room, NetCheck.Client c, int cell) throws IOException {
		int w = room.level().width();
		c.send(new Messages.Act(cell % w, cell / w));
	}

	private static void quiet(Room room) {
		room.withGlobals(() -> {
			for (com.shatteredpixel.shatteredpixeldungeon.actors.mobs.Mob m : new ArrayList<>(room.level().mobs)) Actor.remove(m);
			room.level().mobs.clear();
		});
	}

	private static int beside(Room room, Hero h) {
		int[] out = {-1};
		room.withGlobals(() -> {
			Level l = room.level();
			for (int o : PathFinder.NEIGHBOURS8) {
				int cell = h.pos + o;
				if (l.passable[cell] && Actor.findChar(cell) == null && l.heaps.get(cell) == null && l.getTransition(cell) == null) out[0] = cell;
			}
		});
		return out[0];
	}

	private void play() throws Exception {
		NetCheck.Client a = join("ann", "WARRIOR"), b = join("bob", "MAGE");
		Room room = server.lobby().rooms().get(0);
		Hero ha = room.heroes().get(0), hb = room.heroes().get(1);
		quiet(room);
		brew(room, ha, hb, a, b);

		// Picking the Amulet up asks, and staying changes nothing but the way: it is up now.
		int cell = beside(room, ha);
		room.withHero(ha, () -> Dungeon.level.drop(new Amulet(), cell));
		click(room, a, cell);
		boolean asked = until(800, () -> a.question != null);
		String words = asked ? a.question.prompt() : "";
		boolean stayed = asked && press(a, a.question.choices().get(1));
		boolean goesOn = !until(40, () -> a.ended != null || b.ended != null) && Statistics.amuletObtained && a.item(Amulet.class) != null;
		check.check("the Amulet asks whoever picks it up, and staying ends nothing", asked && stayed && goesOn && words.contains("everyone") && b.question == null && server.failures() == 0, words.replace("\n", " "));

		// The other one asks to end it by the Amulet's own action.
		boolean saved = until(3000, () -> Files.exists(file));
		String keep = System.getProperty("spdcoop.keep"); // a run one press away from its end, to try a window with
		if (keep != null) {
			ha.HP = ha.HT = hb.HP = hb.HT = 2000; // monsters come while it waits
			long old = file.toFile().lastModified();
			until(6000, () -> file.toFile().lastModified() != old);
			Files.copy(file, Path.of(keep), java.nio.file.StandardCopyOption.REPLACE_EXISTING);
		}
		a.use(a.item(Amulet.class), "END", 0);
		boolean again = until(200, () -> a.question != null) && press(a, a.question.choices().get(0));
		boolean told = until(100, () -> a.ended != null && b.ended != null);
		int pos = hb.pos, step = beside(room, hb), floors = b.floors;
		click(room, b, step);
		boolean still = !until(60, () -> hb.pos != pos);
		boolean gone = !Files.exists(file);
		check.check("one hero ending the game ends it for everyone", saved && again && told && !b.ended.surface() && b.ended.name().equals("ann") && still && gone,
				"saved " + saved + ", asked " + again + ", told " + told + ", stands still " + still + ", save gone " + gone);
		ranked(a, ha);
		boolean fresh = until(40, 1000, () -> a.floors > 1 && b.floors > floors) && until(400, () -> a.bags > 0 && server.lobby().rooms().size() == 1);
		Room next = server.lobby().rooms().get(0);
		check.check("then the next run begins", fresh && next != room && next.depth() == 1 && !Statistics.amuletObtained && next.heroes().size() == 2 && !next.heroes().contains(ha)
				&& next.heroes().get(0).belongings.getItem(Amulet.class) == null, "new floor " + fresh);

		// The way out of the first floor, without the Amulet and with it.
		quiet(next);
		a.ended = b.ended = null;
		// The two may stand in the list either way round.
		Hero h = next.heroes().stream().filter(x -> x.id() == a.own.id()).findFirst().orElseThrow();
		int[] door = {-1};
		next.withGlobals(() -> door[0] = next.level().entrance());
		until(100, () -> false);
		next.withHero(h, () -> { h.pos = door[0]; });
		click(next, a, door[0]);
		boolean refused = until(400, () -> a.question != null) && a.ended == null;
		if (a.question != null) a.answer(-1);
		until(20, () -> false);
		next.withHero(h, () -> new Amulet().collect());
		click(next, a, door[0]);
		boolean out = until(400, () -> a.ended != null && b.ended != null);
		check.check("carrying the Amulet to the surface wins, and nothing else leaves", refused && out && b.ended.surface() && server.failures() == 0, "refused " + refused + ", won " + out);
	}

	/** What a window does with the news. Its own files are those of this process. */
	private void ranked(NetCheck.Client c, Hero h) throws Exception {
		Hero before = Dungeon.hero;
		Rankings.INSTANCE.load();
		int won = Rankings.INSTANCE.wonNumber, total = Rankings.INSTANCE.totalNumber;
		Dungeon.hero = c.own;
		int buffs = c.own.buffs().size(), things = c.own.belongings.backpack.items.size();
		spdcoop.client.WonRun.record(c.ended);
		boolean same = Dungeon.hero == c.own && c.own.buffs().size() == buffs && c.own.belongings.backpack.items.size() == things;
		Dungeon.hero = before;
		Rankings.INSTANCE.records = null;
		Rankings.INSTANCE.load();
		Rankings.Record r = Rankings.INSTANCE.records.get(Rankings.INSTANCE.lastRecord);
		boolean badge = Badges.isUnlocked(Badges.Badge.VICTORY_WARRIOR);
		check.check("the run that was won is in each player's own rankings, and the hero on the screen stays as it was", Rankings.INSTANCE.wonNumber == won + 1 && Rankings.INSTANCE.totalNumber == total + 1
				&& r.win && r.heroClass == h.heroClass && r.herolevel == h.lvl && r.score > 0 && badge && same, "won " + Rankings.INSTANCE.wonNumber + ", score " + r.score + ", class badge " + badge + ", hero kept " + same);
	}

	private void brew(Room room, Hero ha, Hero hb, NetCheck.Client a, NetCheck.Client b) throws Exception {
		int pot = beside(room, ha);
		room.withHero(ha, () -> {
			Level.set(pot, Terrain.ALCHEMY, room.level());
			new Firebloom.Seed().quantity(3).collect();
			new PotionOfFrost().identify().quantity(2).collect();
			new ScrollOfIdentify().identify().collect();
			new TrinketCatalyst().collect();
			Dungeon.energy = 6;
		});
		until(400, () -> a.item(Firebloom.Seed.class) != null && a.item(TrinketCatalyst.class) != null);
		int potions = potions(ha);
		click(room, a, pot);
		boolean open = until(400, () -> a.question != null);
		String first = open ? a.question.prompt() + a.question.choices() : "";
		boolean in = press(a, "Add") && until(200, () -> a.question != null) && !a.question.usable().contains(a.known.id(a.item(VelvetPouch.class)));
		if (a.question != null) a.answer(-1);
		for (int i = 0; i < 3; i++) in &= press(a, "Add") && pick(a, Firebloom.Seed.class);
		boolean untouched = ha.belongings.getItem(Firebloom.Seed.class).quantity() == 3;
		boolean made = press(a, "Craft") && until(200, () -> potions(ha) == potions + 1 && potions(a.own) == potions + 1);
		check.check("three seeds in the pot make a potion", open && in && untouched && made && ha.belongings.getItem(Firebloom.Seed.class) == null && b.question == null,
				"open " + open + ", in " + in + ", only taken when brewed " + untouched + ", made " + made + ": " + first.replace("\n", " "));

		// Energy is the brewer's own, and pays for what needs it.
		int others = hb.belongings.backpack.items.size();
		boolean cost = press(a, "Add") && pick(a, ScrollOfIdentify.class) && until(100, () -> a.question != null);
		String offers = cost ? a.question.choices().toString() : "";
		int exotic = -1;
		for (int i = 0; cost && i < a.question.choices().size(); i++) if (a.question.choices().get(i).contains("Divination")) exotic = i;
		if (exotic >= 0) a.answer(exotic);
		boolean paid = until(200, () -> ha.belongings.getItem(ScrollOfDivination.class) != null) && until(200, () -> a.question != null && a.question.prompt().contains(" 0"));
		boolean energized = press(a, "Energize") && pick(a, PotionOfFrost.class) && until(100, () -> a.question != null) && a.question.usable().size() == 2;
		if (energized) a.answer(1);
		boolean charged = until(200, () -> a.question != null && !a.question.prompt().contains(" 0")) && ha.belongings.getItem(PotionOfFrost.class) == null;
		check.check("energy pays for an exotic scroll, and potions turn into energy", cost && paid && energized && charged && hb.belongings.backpack.items.size() == others,
				"offered " + offers + ", paid " + paid + ", energized " + energized + ", charged " + charged);

		// The trinket is chosen in windows of its own.
		if (a.question != null) a.answer(-1);
		until(20, () -> false);
		room.withHero(ha, () -> Dungeon.energy = 6);
		click(room, a, pot);
		boolean four = press(a, "Add") && pick(a, TrinketCatalyst.class) && press(a, "Craft") && until(100, () -> a.question != null) && a.question.choices().size() == 4;
		if (four) a.answer(2);
		boolean sure = until(100, () -> a.question != null && a.question.choices().size() == 2);
		if (sure) a.answer(0);
		boolean trinket = until(400, () -> a.item(Trinket.class) != null) && ha.belongings.getItem(TrinketCatalyst.class) == null;
		check.check("a trinket is made in the pot", four && sure && trinket && server.failures() == 0, "four " + four + ", sure " + sure + ", got " + trinket);
		if (a.question != null) a.answer(-1);
		until(100, () -> ha.ready);

		// Hurt or leaving in the middle of it loses nothing.
		room.withHero(ha, () -> new Firebloom.Seed().quantity(2).collect());
		until(100, () -> a.item(Firebloom.Seed.class) != null);
		click(room, a, pot);
		press(a, "Add");
		pick(a, Firebloom.Seed.class);
		until(100, () -> a.question != null);
		if (a.question != null) a.answer(-1);
		int away = beside(room, ha);
		click(room, a, away);
		until(400, () -> ha.pos == away);
		check.check("walking off from the pot keeps everything", ha.pos == away && ha.belongings.getItem(Firebloom.Seed.class).quantity() == 2 && a.question == null, "");
		room.withHero(ha, () -> Level.set(pot, Terrain.EMPTY, room.level()));
	}

	private static int potions(Hero h) {
		int n = 0;
		for (Item i : h.belongings) if (i instanceof Potion) n += i.quantity();
		return n;
	}
}
