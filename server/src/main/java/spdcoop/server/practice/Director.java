package spdcoop.server.practice;

import com.shatteredpixel.shatteredpixeldungeon.Dungeon;
import com.shatteredpixel.shatteredpixeldungeon.actors.Actor;
import com.shatteredpixel.shatteredpixeldungeon.actors.Char;
import com.shatteredpixel.shatteredpixeldungeon.actors.hero.Hero;
import com.shatteredpixel.shatteredpixeldungeon.actors.hero.HeroClass;
import com.shatteredpixel.shatteredpixeldungeon.actors.mobs.Mob;
import com.shatteredpixel.shatteredpixeldungeon.items.Heap;
import com.shatteredpixel.shatteredpixeldungeon.items.Item;
import com.shatteredpixel.shatteredpixeldungeon.items.food.SmallRation;
import com.shatteredpixel.shatteredpixeldungeon.items.potions.PotionOfHealing;
import com.shatteredpixel.shatteredpixeldungeon.items.potions.PotionOfMindVision;
import com.shatteredpixel.shatteredpixeldungeon.levels.Level;
import com.shatteredpixel.shatteredpixeldungeon.scenes.GameScene;
import com.watabou.utils.Random;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ConcurrentLinkedQueue;
import java.util.function.Consumer;
import java.util.function.IntSupplier;
import spdcoop.net.Messages;
import spdcoop.realtime.RtHero;
import spdcoop.server.GameServer;
import spdcoop.server.Lobby;
import spdcoop.server.Session;

/**
 * Lets two bots show the player how to play together. The window asks for a scene by name and is told how far it has
 * come. All of it runs between two beats of the {@link GameServer}, whose rules do the rest: only rats, things on
 * the floor and everyone's health are put there from here.
 */
public final class Director {
	/** What the window writes, before the name of a scene; and what it is told: the scene and a number, or only the scene. */
	public static final String SCENE = "SCENE ", STEP = "SCENE STEP ", DONE = "SCENE DONE ";
	public static final String LOBBY = "lobby", FRIENDS = "friends", EXPERIENCE = "experience", LOOT = "loot", HELPING = "helping", FALLEN = "fallen", AWAY = "away", CHAT = "chat";
	public static final String MIRA = "Mira (bot)", TOBIN = "Tobin (bot)";

	/** Seconds between two requests of a bot, and between two walks when it has nothing to do. */
	private static final float AGAIN = 0.4f, STROLL = 1.6f;

	private final GameServer server;
	private final String password;
	private final Consumer<String> out;
	private final Bot mira = new Bot(MIRA, HeroClass.HUNTRESS), tobin = new Bot(TOBIN, HeroClass.WARRIOR);
	private final ConcurrentLinkedQueue<String> asked = new ConcurrentLinkedQueue<>();
	private String name = LOBBY;
	private Script script;
	private long before;
	private float again;
	/** Whoever is meant to fall now, or null. */
	private Hero falls;
	private StageRat rat;
	private int cell;

	public Director(GameServer server, String password, Consumer<String> out) {
		this.server = server;
		this.password = password;
		this.out = out;
		script = lobby();
	}

	/** Starts this scene, whatever is going on. Safe from any thread. */
	public void scene(String which) { asked.add(which); }

	/** Call it after every beat of the server. */
	public void beat(long now) {
		float seconds = before == 0 ? 0 : (now - before) / 1000f;
		before = now;
		again -= seconds;
		mira.frame(now);
		tobin.frame(now);
		boolean inside = hero(MIRA) != null && hero(TOBIN) != null && guest() != null;
		if (!name.equals(LOBBY) && !inside) return;
		if (inside) for (String next; (next = asked.poll()) != null; ) begin(next);
		if (inside) for (Hero h : slot().heroes()) if (h != falls && h.isAlive() && h.HP < h.HT / 2) h.HP = h.HT / 2; // this is a lesson, not a fight
		if (script != null && script.frame(seconds)) {
			script = null;
			falls = null;
			out.accept(DONE + name);
		}
	}

	private void begin(String next) {
		Script s = switch (next) {
			case FRIENDS -> friends();
			case EXPERIENCE -> experience();
			case LOOT -> loot();
			case HELPING -> helping();
			case FALLEN -> fallen();
			case AWAY -> away();
			case CHAT -> chat();
			default -> null;
		};
		if (s == null) return;
		clear();
		name = next;
		script = s;
	}

	/** The scene before may have been left in the middle. */
	private void clear() {
		falls = null;
		rat = null;
		for (Session s : slot().players()) server.help(s.name());
		Lobby.Slot slot = slot();
		slot.room().withGlobals(() -> {
			for (Mob m : new ArrayList<>(Dungeon.level.mobs)) remove(m);
			for (Heap h : new ArrayList<>(Dungeon.level.heaps.valueList())) h.destroy();
			for (Hero h : slot.heroes()) h.HP = h.HT;
		});
		for (Bot b : List.of(mira, tobin)) if (((RtHero) hero(b.name)).spdcoop$afk()) go(b, free(hero(b.name).pos, 1));
	}

	private static void remove(Mob m) {
		m.HP = 0;
		Actor.remove(m);
		Dungeon.level.mobs.remove(m);
	}

	// ---- the scenes

	private Script lobby() {
		return new Script().await(() -> server.count() > 0)
				.pause(1.5f).then(() -> mira.join(server.port(), password))
				.pause(1.2f).then(() -> mira.say("Hi! I am a bot. I will show you around."))
				.pause(1.8f).then(mira::ready)
				.pause(0.8f).then(() -> tobin.join(server.port(), password))
				.pause(1.2f).then(() -> tobin.say("Me too. Let's go!"))
				.pause(1).then(tobin::ready)
				.await(() -> hero(MIRA) != null && hero(TOBIN) != null && guest() != null);
	}

	/** The window knows when the player has watched one of them. */
	private Script friends() {
		float[] rest = {0, 0};
		return say(new Script(), () -> 1).until(() -> false, 0, () -> {
			for (int i = 0; i < 2; i++) {
				Bot b = i == 0 ? mira : tobin;
				if ((rest[i] -= 0.025f) > 0) continue;
				rest[i] = STROLL + Random.Float(STROLL);
				go(b, free(hero(b.name).pos, 2 + Random.Int(4)));
			}
		});
	}

	private Script experience() {
		Script s = say(new Script(), () -> 1).then(() -> go(tobin, free(guest().pos, 3))).pause(2.5f)
				.then(() -> rat(2, hero(TOBIN), hero(TOBIN), 10, 1));
		say(fight(s, tobin), () -> 2).pause(5)
				.then(() -> rat(3, guest(), guest(), 8, 1));
		say(say(s, () -> 3).await(this::ratGone), () -> 4).pause(4);
		return s;
	}

	private Script loot() {
		Script s = say(new Script(), () -> 1).then(() -> {
			cell = leave(new PotionOfMindVision(), 3);
			leave(new SmallRation(), 3);
		}).pause(3).until(() -> !lies(cell), 12, () -> ask(mira, cell));
		say(s, () -> guest().belongings.getItem(PotionOfMindVision.class) == null ? 2 : 5).pause(5)
				.until(() -> level().distance(hero(MIRA).pos, guest().pos) <= 2, 8, () -> ask(mira, free(guest().pos, 1)))
				.until(() -> hero(MIRA).ready, 4, () -> { }).pause(0.3f)
				.then(() -> slot().room().withHero(hero(MIRA), () -> {
					Item gift = new PotionOfHealing().identify();
					Hero h = hero(MIRA);
					cell = h.pos;
					gift.collect(h.belongings.backpack);
					h.belongings.getItem(PotionOfHealing.class).doDrop(h);
				})).pause(1).then(() -> go(mira, free(hero(MIRA).pos, 3)));
		say(say(s, () -> 3).await(() -> !lies(cell)), () -> 4).pause(3);
		return s;
	}

	private Script helping() {
		Script s = say(new Script(), () -> 1).then(() -> go(tobin, free(guest().pos, 4))).pause(2.5f).then(() -> {
			falls = hero(TOBIN);
			falls.HP = Math.min(falls.HP, 8);
			rat(2, falls, falls, 8, 100);
		});
		down(s, () -> hero(TOBIN));
		say(s, () -> 2).await(() -> hero(TOBIN).isAlive());
		return say(s, () -> 3).pause(5);
	}

	private Script fallen() {
		Script s = say(new Script(), () -> 1).pause(2.5f).then(() -> {
			falls = guest();
			rat(4, falls, falls, 60, 12);
		});
		down(s, this::guest);
		say(s, () -> 2).pause(8);
		say(s, () -> 3).then(() -> { if (!ratGone()) rat.HP = Math.min(rat.HP, 4); });
		fight(s, mira).until(() -> guest().isAlive(), 15, () -> ask(mira, guest().pos)).then(() -> server.help(slotName(guest())));
		return say(s, () -> 4).pause(5);
	}

	private Script away() {
		Script s = say(new Script(), () -> 1).until(() -> isAfk(hero(MIRA)), 5, () -> { if (due()) mira.order(Messages.Order.AFK); })
				.pause(2).then(() -> rat(1, hero(MIRA), null, 10, 1)).pause(3);
		fight(s, tobin).pause(1).then(() -> { if (isAfk(hero(MIRA))) go(mira, free(hero(MIRA).pos, 1)); });
		say(s, () -> 2).await(() -> isAfk(guest()));
		return say(s, () -> 3).await(() -> !isAfk(guest()));
	}

	private Script chat() {
		Script s = say(new Script(), () -> 1).pause(1).then(() -> {
			tobin.heard = null;
			tobin.say("Hey, can you read this?");
		}).pause(0.2f).then(() -> tobin.heard = null).await(() -> tobin.heard != null).pause(1).then(() -> tobin.say("Good. See you in the dungeon!"));
		return say(s, () -> 2).pause(3);
	}

	// ---- parts of scenes

	/** Tells the window how far the scene has come. */
	private Script say(Script s, IntSupplier step) { return s.then(() -> out.accept(STEP + name + " " + step.getAsInt())); }

	/** The bot goes for the rat until there is none. It wins, one way or another. */
	private Script fight(Script s, Bot b) {
		return s.until(this::ratGone, 25, () -> ask(b, rat.pos)).then(() -> {
			if (!ratGone()) slot().room().withHero(hero(b.name), () -> rat.die(hero(b.name)));
		});
	}

	/** Waits for this hero to fall. A rat that cannot get at them does it from where it is. */
	private Script down(Script s, java.util.function.Supplier<Hero> who) {
		return s.until(() -> !who.get().isAlive(), 20, () -> { }).then(() -> {
			Hero h = who.get();
			if (h.isAlive()) slot().room().withHero(h, () -> h.damage(1000, rat));
		});
	}

	private boolean due() {
		if (again > 0) return false;
		again = AGAIN;
		return true;
	}

	private void ask(Bot b, int cell) { if (due()) go(b, cell); }
	private void go(Bot b, int cell) { b.act(cell, level().width()); }

	private boolean ratGone() { return rat == null || !rat.isAlive() || !level().mobs.contains(rat); }
	private boolean lies(int cell) { return level().heaps.get(cell) != null; }
	private static boolean isAfk(Hero h) { return ((RtHero) h).spdcoop$afk(); }

	private void rat(int steps, Hero from, Char victim, int health, int bite) {
		slot().room().withGlobals(() -> {
			rat = new StageRat(health, victim, bite);
			rat.pos = free(from.pos, steps);
			GameScene.add(rat);
		});
	}

	private int leave(Item item, int steps) {
		int at = free(guest().pos, steps);
		slot().room().withGlobals(() -> Dungeon.level.drop(item.identify(), at));
		return at;
	}

	/** An empty cell about this far from another, a different one each time. */
	private int free(int from, int steps) {
		Level l = level();
		List<Integer> best = new ArrayList<>();
		int gap = Integer.MAX_VALUE;
		for (int c = 0; c < l.length(); c++) {
			int at = c;
			if (c == from || !l.passable[c] || l.heaps.get(c) != null || slot().heroes().stream().anyMatch(h -> h.pos == at) || l.mobs.stream().anyMatch(m -> m.pos == at)) continue;
			int off = Math.abs(l.distance(c, from) - steps);
			if (off < gap) best.clear();
			if (off <= gap) best.add(c);
			gap = Math.min(gap, off);
		}
		return best.isEmpty() ? from : best.get(Random.Int(best.size()));
	}

	// ---- who is there

	private Lobby.Slot slot() { return server.lobby().slots().get(0); }
	private Level level() { return slot().room().level(); }

	private Hero hero(String its) {
		for (Lobby.Slot s : server.lobby().slots()) for (Session p : s.players()) if (p.name().equals(its)) return s.heroOf(p);
		return null;
	}

	/** The hero of the only player who is no bot. */
	private Hero guest() {
		for (Lobby.Slot s : server.lobby().slots()) for (Session p : s.players()) if (!p.name().equals(MIRA) && !p.name().equals(TOBIN)) return s.heroOf(p);
		return null;
	}

	private String slotName(Hero h) {
		for (Session p : slot().players()) if (slot().heroOf(p) == h) return p.name();
		return "";
	}
}
