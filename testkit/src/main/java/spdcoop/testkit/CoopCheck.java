package spdcoop.testkit;

import com.shatteredpixel.shatteredpixeldungeon.actors.hero.Hero;
import com.shatteredpixel.shatteredpixeldungeon.actors.mobs.Mob;
import com.shatteredpixel.shatteredpixeldungeon.items.Heap;
import com.shatteredpixel.shatteredpixeldungeon.items.potions.PotionOfHealing;
import com.shatteredpixel.shatteredpixeldungeon.items.potions.PotionOfMindVision;
import java.io.IOException;
import java.net.InetAddress;
import java.util.ArrayList;
import java.util.List;
import java.util.function.BooleanSupplier;
import spdcoop.api.AttackMode;
import spdcoop.net.Messages;
import spdcoop.net.Protocol;
import spdcoop.realtime.RtHero;
import spdcoop.server.GameServer;
import spdcoop.server.Lobby;
import spdcoop.server.Session;
import spdcoop.server.practice.Director;
import spdcoop.server.practice.StageLevel;
import spdcoop.server.practice.StageRat;

/** The bots of the co-op tutorial play every scene to its end, for a player who does their part and for one who skips. */
final class CoopCheck {
	private static final String PASSWORD = "stage";
	private static final List<String> SCENES = List.of(Director.FRIENDS, Director.EXPERIENCE, Director.LOOT, Director.HELPING, Director.FALLEN, Director.AWAY, Director.CHAT);

	private final NetCheck.Check check;
	private final GameServer server;
	private final Director director;
	private final List<String> said = new ArrayList<>();
	private final NetCheck.Client me;
	private long now = 1_000_000;

	private CoopCheck(NetCheck.Check check) throws IOException {
		this.check = check;
		server = new GameServer(0, InetAddress.getLoopbackAddress(), PASSWORD, 4242);
		server.limit(3);
		director = new Director(server, PASSWORD, said::add);
		me = new NetCheck.Client(server.port(), "gil", PASSWORD, Protocol.VERSION, "ROGUE");
	}

	static void run(NetCheck.Check check) {
		StageLevel.only = true;
		try {
			for (boolean skips : new boolean[] {false, true}) {
				CoopCheck c = new CoopCheck(check);
				try {
					if (skips) c.skip();
					else c.play();
				} finally {
					c.me.conn.close(1000, "");
					c.server.close();
				}
			}
		} catch (Exception e) {
			e.printStackTrace();
			check.check("the bots play their scenes", false, e.toString());
		} finally {
			StageLevel.only = false;
		}
	}

	private boolean until(float seconds, BooleanSupplier done) throws IOException, InterruptedException {
		for (int i = 0; i < seconds * 40; i++) {
			if (i % 80 == 0) me.send(new Messages.Ping(now));
			server.beat(now += 25);
			director.beat(now);
			me.read();
			if (done.getAsBoolean()) return true;
			Thread.sleep(1);
		}
		return false;
	}

	private Hero hero(String name) {
		for (Lobby.Slot s : server.lobby().slots()) for (Session p : s.players()) if (p.name().equals(name)) return s.heroOf(p);
		return null;
	}

	private Hero mine() { return hero("gil"); }
	private Lobby.Slot slot() { return server.lobby().slots().get(0); }
	private boolean at(String scene, int step) { return said.contains(Director.STEP + scene + " " + step); }
	private boolean over(String scene) { return said.contains(Director.DONE + scene); }
	private void act(int cell) throws IOException { me.send(new Messages.Act(cell % slot().room().level().width(), cell / slot().room().level().width())); }

	/** Does something every half second until it has worked. */
	private boolean trying(float seconds, BooleanSupplier done, NetCheck.Client.Read what) throws IOException, InterruptedException {
		for (float t = 0; t < seconds; t += 0.5f) {
			if (done.getAsBoolean()) return true;
			what.run();
			if (until(0.5f, done)) return true;
		}
		return false;
	}

	private void hunt() throws IOException {
		for (Mob m : slot().room().level().mobs) if (m instanceof StageRat && m.isAlive()) {
			act(m.pos);
			return;
		}
	}

	private boolean start() throws IOException, InterruptedException {
		boolean ready = until(20, () -> me.members.size() == 3 && me.members.stream().skip(1).allMatch(Messages.Party.Member::ready));
		boolean waited = me.waiting && me.members.get(0).name().equals("gil");
		me.enter();
		boolean in = until(5, () -> me.snapshot != null && over(Director.LOBBY));
		me.send(new Messages.Order(Messages.Order.ARRIVED, ""));
		me.send(new Messages.Mode(AttackMode.MANUAL));
		check.check("two bots come to the lobby, say hello and get ready", ready && waited && in && me.chat.size() >= 2, me.members.size() + " there, wrote " + me.chat);
		check.check("they play in a room of their own", slot().room().level() instanceof StageLevel, "");
		return in;
	}

	private void play() throws IOException, InterruptedException {
		if (!start()) return;
		int[] from = {hero(Director.MIRA).pos, hero(Director.TOBIN).pos};
		director.scene(Director.FRIENDS);
		boolean moved = until(8, () -> hero(Director.MIRA).pos != from[0] && hero(Director.TOBIN).pos != from[1]);
		check.check("the bots walk about", moved && at(Director.FRIENDS, 1) && !over(Director.FRIENDS), said.toString());

		Hero h = mine(), tobin = hero(Director.TOBIN), mira = hero(Director.MIRA);
		int exp = h.exp, his = tobin.exp;
		director.scene(Director.EXPERIENCE);
		boolean second = until(40, () -> at(Director.EXPERIENCE, 2));
		int half = h.exp - exp, all = tobin.exp - his;
		until(15, () -> at(Director.EXPERIENCE, 3));
		boolean still = !until(3, () -> at(Director.EXPERIENCE, 4));
		int had = h.exp;
		boolean won = trying(30, () -> at(Director.EXPERIENCE, 4), this::hunt);
		check.check("a bot's rat is worth half to the player, and the player's own all of it", second && still && won && all == StageRat.WORTH && half == all / 2 && h.exp - had == all,
				"bot " + all + ", shared " + half + ", own " + (h.exp - had) + " " + said);
		check.check("the scene ends", until(10, () -> over(Director.EXPERIENCE)), "");

		director.scene(Director.LOOT);
		boolean took = until(30, () -> at(Director.LOOT, 2)) && mira.belongings.getItem(PotionOfMindVision.class) != null;
		boolean gave = until(30, () -> at(Director.LOOT, 3));
		boolean got = trying(20, () -> h.belongings.getItem(PotionOfHealing.class) != null, () -> {
			for (Heap x : slot().room().level().heaps.valueList()) if (x.peek() instanceof PotionOfHealing) act(x.pos);
		});
		check.check("a bot takes one thing and gives the player another", took && gave && got && until(10, () -> over(Director.LOOT)), said.toString());

		director.scene(Director.HELPING);
		boolean fell = until(40, () -> at(Director.HELPING, 2)) && !tobin.isAlive();
		boolean lies = !until(15, tobin::isAlive);
		boolean helped = trying(40, tobin::isAlive, () -> {
			if (slot().room().level().mobs.isEmpty()) act(tobin.pos);
			else hunt();
		});
		check.check("a bot falls, waits, and the player helps them up", fell && lies && helped && until(10, () -> over(Director.HELPING)), said.toString());

		int floors = me.floors;
		director.scene(Director.FALLEN);
		boolean down = until(40, () -> at(Director.FALLEN, 2)) && !h.isAlive();
		boolean up = until(60, () -> over(Director.FALLEN)) && h.isAlive() && me.floors > floors;
		me.send(new Messages.Order(Messages.Order.ARRIVED, ""));
		check.check("the player falls, and a bot helps them up", down && up && me.lines.stream().anyMatch(l -> l.contains("You are back on your feet")), said.toString());

		director.scene(Director.AWAY);
		int[] least = {Integer.MAX_VALUE}; // from when they are away: the scene heals them first
		boolean away = until(40, () -> {
			if (((RtHero) mira).spdcoop$afk()) least[0] = Math.min(least[0], mira.HP);
			return at(Director.AWAY, 2);
		});
		check.check("nothing hurts a bot who is away", away && least[0] == mira.HT, "least health " + least[0] + " of " + mira.HT);
		until(2, () -> false);
		me.send(new Messages.Order(Messages.Order.AFK, ""));
		boolean gone = until(5, () -> at(Director.AWAY, 3));
		me.send(new Messages.Move(1, 0));
		me.send(new Messages.Move(-1, 0));
		check.check("the player goes away and comes back", gone && until(5, () -> over(Director.AWAY)), said.toString());

		director.scene(Director.CHAT);
		int lines = me.chat.size();
		boolean asked = until(10, () -> me.chat.size() > lines);
		until(5, () -> false);
		boolean waits = !over(Director.CHAT);
		me.send(new Messages.Chat("yes"));
		check.check("a bot writes, and answers the player", asked && waits && until(10, () -> over(Director.CHAT)) && me.chat.size() == lines + 3, me.chat.toString());
		check.check("no rule broke on the stage", server.failures() == 0, server.failures() + " broke");
	}

	/** Goes on to the next scene at any moment, also with somebody down or away. */
	private void skip() throws IOException, InterruptedException {
		if (!start()) return;
		String wrong = "";
		for (float wait : new float[] {0.5f, 4, 9, 14}) for (String scene : SCENES) {
			said.clear();
			director.scene(scene);
			if (!until(2, () -> at(scene, 1))) wrong += " " + scene + " did not begin";
			until(wait, () -> false);
			for (String n : new String[] {"gil", Director.MIRA, Director.TOBIN}) if (hero(n) == null) wrong += " " + n + " is gone in " + scene;
		}
		director.scene(Director.CHAT);
		until(1, () -> false);
		boolean well = mine().isAlive() && hero(Director.MIRA).isAlive() && hero(Director.TOBIN).isAlive() && slot().room().level().mobs.isEmpty() && slot().room().level().heaps.valueList().isEmpty();
		check.check("every scene can be left at any moment", wrong.isEmpty() && well && server.failures() == 0, wrong + " " + server.failures() + " broke, all well " + well);
	}
}
