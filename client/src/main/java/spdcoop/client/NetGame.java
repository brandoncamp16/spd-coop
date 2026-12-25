package spdcoop.client;

import com.shatteredpixel.shatteredpixeldungeon.Assets;
import com.shatteredpixel.shatteredpixeldungeon.Badges;
import com.shatteredpixel.shatteredpixeldungeon.Dungeon;
import com.shatteredpixel.shatteredpixeldungeon.GamesInProgress;
import com.shatteredpixel.shatteredpixeldungeon.QuickSlot;
import com.shatteredpixel.shatteredpixeldungeon.ShatteredPixelDungeon;
import com.shatteredpixel.shatteredpixeldungeon.Statistics;
import com.shatteredpixel.shatteredpixeldungeon.actors.Actor;
import com.shatteredpixel.shatteredpixeldungeon.actors.Char;
import com.shatteredpixel.shatteredpixeldungeon.actors.hero.Hero;
import com.shatteredpixel.shatteredpixeldungeon.actors.hero.HeroClass;
import com.shatteredpixel.shatteredpixeldungeon.actors.hero.Talent;
import com.shatteredpixel.shatteredpixeldungeon.actors.mobs.Mob;
import com.shatteredpixel.shatteredpixeldungeon.effects.MagicMissile;
import com.shatteredpixel.shatteredpixeldungeon.items.Heap;
import com.shatteredpixel.shatteredpixeldungeon.items.Item;
import com.shatteredpixel.shatteredpixeldungeon.items.bags.Bag;
import com.shatteredpixel.shatteredpixeldungeon.journal.Journal;
import com.shatteredpixel.shatteredpixeldungeon.scenes.CellSelector;
import com.shatteredpixel.shatteredpixeldungeon.scenes.GameScene;
import com.shatteredpixel.shatteredpixeldungeon.scenes.InterlevelScene;
import com.shatteredpixel.shatteredpixeldungeon.scenes.PixelScene;
import com.shatteredpixel.shatteredpixeldungeon.scenes.TitleScene;
import com.shatteredpixel.shatteredpixeldungeon.sprites.CharSprite;
import com.shatteredpixel.shatteredpixeldungeon.sprites.HeroSprite;
import com.shatteredpixel.shatteredpixeldungeon.sprites.MissileSprite;
import com.shatteredpixel.shatteredpixeldungeon.tiles.CustomTilemap;
import com.shatteredpixel.shatteredpixeldungeon.ui.AttackIndicator;
import com.shatteredpixel.shatteredpixeldungeon.ui.BuffIndicator;
import com.shatteredpixel.shatteredpixeldungeon.ui.RenderedTextBlock;
import com.shatteredpixel.shatteredpixeldungeon.ui.StatusPane;
import com.shatteredpixel.shatteredpixeldungeon.ui.Window;
import com.shatteredpixel.shatteredpixeldungeon.utils.GLog;
import com.shatteredpixel.shatteredpixeldungeon.windows.WndBag;
import com.watabou.noosa.Camera;
import com.watabou.noosa.Game;
import com.watabou.noosa.audio.Music;
import com.watabou.noosa.audio.Sample;
import com.watabou.utils.Callback;
import java.io.IOException;
import java.lang.reflect.Method;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import spdcoop.api.AttackMode;
import spdcoop.api.Balance;
import spdcoop.api.Difficulty;
import spdcoop.api.GameRules;
import spdcoop.api.HeroControl;
import spdcoop.api.HeroControls;
import spdcoop.api.Talk;
import spdcoop.api.Thrown;
import spdcoop.base.tutorial.Practice;
import spdcoop.dropamount.DropAmount;
import spdcoop.net.Codec;
import spdcoop.net.Deltas;
import spdcoop.net.Message;
import spdcoop.net.Messages.Delta;
import spdcoop.net.Messages;
import spdcoop.net.ProtocolException;
import spdcoop.realtime.Acts;
import spdcoop.realtime.ClassButton;
import spdcoop.realtime.Combat;
import spdcoop.realtime.Heal;
import spdcoop.realtime.HealWheel;
import spdcoop.realtime.Pace;
import spdcoop.realtime.Ranged;
import spdcoop.realtime.RangedWheel;
import spdcoop.realtime.RealTime;
import spdcoop.realtime.RtHero;
import spdcoop.realtime.Settings;
import spdcoop.realtime.logic.Move;
import spdcoop.realtime.mixin.ActorStatics;
import spdcoop.realtime.ui.TurnList;
import spdcoop.realtime.ui.TurnTrack;
import spdcoop.server.Carried;
import spdcoop.server.FloorNews;
import spdcoop.server.Saves;
import spdcoop.server.ws.WsConnection;

/**
 * A game someone else's computer runs. The floor shown here is a picture of the host's: creatures
 * move, are hurt and vanish because a message said so, and no rule runs in this window. Everything
 * except the pings happens on the game's own drawing thread.
 */
public final class NetGame {
	private static final long PING_MS = 2000;
	/** Messages in a row that may fail before the game is given up. */
	private static final int MOST_FAILURES = 20;
	/** A creature that has not taken a step for this long stands. Longer than any gap within a walk. */
	private static final float STANDS_AFTER = 0.25f;
	/** Seconds a fallen player looks at their own hero before they are shown a friend. */
	private static final float OFFER_AFTER = 1.5f;
	private static NetGame current;
	static {
		Talk.company = NetGame::company;
		Talk.open = () -> GameScene.show(new WndChat());
	}
	/** Why the last game ended, for the title screen to show once. */
	private static String notice;

	private final WsConnection conn;
	private final Map<Integer, Char> creatures = new HashMap<>();
	private final HeroControl solo = HeroControls.get();
	private final int slot;
	/** Lines to print once the dungeon screen, and with it the log, exists. */
	private final List<String> greetings;
	private AttackMode sentMode;
	private boolean sentHeld;
	private boolean sentPause;
	private boolean ended;
	private int failures;
	private final StepHold steps = new StepHold();
	/** The creatures seen walking, and when their last step was still going on. */
	private final Map<Char, Float> walking = new HashMap<>();
	private Carried.Known known = new Carried.Known();
	/** What the host said that this window has not acted on yet. */
	private final Deque<byte[]> inbox = new ArrayDeque<>();
	/** The next floor, from when the host sends it until the dungeon screen shows it. */
	private Messages.Snapshot next;
	/** The lowest floor so far, which decides whether the game says "descend" or "return". */
	private int deepest;
	/** Everyone playing and in the lobby, as the host last told. */
	/** So many small icons there are for texts such as a damage. */
	private static final int TEXT_ICONS = 144;

	private List<Messages.Party.Member> all = List.of();
	/** Everyone playing. */
	private List<Messages.Party.Member> members = List.of();
	private final int playerId;
	/** The friend whose view is on the screen, as the number of their hero, or -1. */
	private int watched = -1;
	/** What the player's own hero saw when that began. A fallen hero could not see it again. */
	private boolean[] ownView;
	/** How long this hero has lain there, in seconds, or -1 once a friend's view has been offered. */
	private float fallenFor;
	private WatchBar watchBar;
	/** When the host gets this fallen hero up, in milliseconds since the epoch, or 0 for not by itself. */
	private long riseAt;
	/** What a fallen player reads in the middle of the screen, or null. */
	private RenderedTextBlock fallen;
	/** The quickslots as the host knows them. */
	private final Item[] slots = new Item[QuickSlot.SIZE];
	/** The question on the screen, or null. */
	private Messages.Question question;
	/** The window it is in, or null when it is about a cell or in the side panel. */
	private Window asking;

	/** Whether this window is showing a network game. */
	public static boolean active() { return current != null; }

	/** Where the first player's game is, once they are in its lobby. May block. */
	public interface FirstPlayer {
		int port() throws IOException;
	}

	/** The window of a further player on this computer goes into the first one's game. */
	public static Window guest(String host, FirstPlayer first, String name, String password, HeroClass hero) {
		return new WndConnecting("Waiting for player 1...", new Arrival(() -> WsConnection.connect(host, first.port(), 10_000), name, password, hero, List.of()), null, null);
	}

	/** Everybody who is in the game or in its lobby. */
	public static List<Messages.Party.Member> people() { return current == null ? Arrival.people() : current.members; }

	/** Whether this window's own server has the game. */
	public static boolean hosting() { return HostProcess.running(); }

	/** The seed of the dungeon that this player is in, or that their own server goes on with. 0 if it is not known, or a new one. */
	public static long run() { return current != null ? Dungeon.seed : hosting() ? HostProcess.run() : 0; }

	/** The floor that a player of this name is on, or 0. */
	public static int floorOf(String name) {
		if (current != null) for (Messages.Party.Member m : current.members) if (m.name().equalsIgnoreCase(name.strip())) return m.depth();
		return 0;
	}

	public static String takeNotice() {
		String n = notice;
		notice = null;
		return n;
	}

	/** Shows the floor in {@code s} and starts playing on it. */
	static void start(WsConnection conn, int playerId, int heroId, Messages.Snapshot s, HeroClass cls, List<String> greetings) throws IOException {
		if (!(Game.scene() instanceof GameScene)) {
			load(conn, playerId, heroId, s, cls, greetings);
			ShatteredPixelDungeon.switchScene(GameScene.class);
			return;
		}
		// From the practice room: that dungeon screen could not cope with another hero, so it goes first.
		Game.switchScene(GameScene.class, new Game.SceneChangeCallback() {
			@Override public void beforeCreate() {
				try {
					load(conn, playerId, heroId, s, cls, greetings);
				} catch (IOException | RuntimeException e) {
					Game.reportException(e);
					notice = "The host's game could not be loaded.";
					conn.close(1000, "left");
					Dungeon.hero = null; // the dungeon screen then goes to the title screen by itself
				}
			}
			@Override public void afterCreate() {}
		});
	}

	private static void load(WsConnection conn, int playerId, int heroId, Messages.Snapshot s, HeroClass cls, List<String> greetings) throws IOException {
		leave();
		// Anything solo play still had to write goes out now; nothing is written until this game ends.
		Badges.saveGlobal();
		Journal.saveGlobal();
		GamesInProgress.selectedClass = cls;
		Dungeon.daily = Dungeon.dailyReplay = false;
		Dungeon.customSeedText = "";
		// Not one of the player's own slots: starting a game writes its difficulty to the current slot.
		int slot = GamesInProgress.curSlot;
		GamesInProgress.curSlot = 0;
		try {
			Saves.load(s.depth(), s.floor(), s.hero());
			Dungeon.challenges = 0;
			if (Dungeon.hero.id() != heroId) throw new IOException("the host sent someone else's hero");
			current = new NetGame(conn, playerId, slot, greetings);
		} finally {
			if (current == null) GamesInProgress.curSlot = slot;
		}
	}

	private NetGame(WsConnection conn, int playerId, int slot, List<String> greetings) {
		this.conn = conn;
		this.playerId = playerId;
		this.slot = slot;
		this.greetings = new ArrayList<>(greetings);
		InterlevelScene.mode = InterlevelScene.Mode.NONE;
		loaded();
		RealTime.replica = this::frame;
		HeroControls.set(new NetControl());
		boolean hosting = HostProcess.running() && !Practice.on(); // what the bots are at is not up to the player
		if (hosting) Settings.newGame(); // the server was started with what was picked last
		GameRules.set(new GameRules() {
			@Override public Role role() { return hosting ? Role.HOSTING : Role.JOINED; }
			@Override public void difficulty(Difficulty d) { HostProcess.difficulty(d); }
		});
		Thread t = new Thread(this::ping, "net-ping");
		t.setDaemon(true);
		t.start();
	}

	/** A floor has just been read: these are its creatures. */
	private void loaded() {
		Hero h = Dungeon.hero;
		creatures.clear();
		walking.clear();
		watched = -1;
		ownView = null;
		creatures.put(h.id(), h);
		for (Mob m : Dungeon.level.mobs) creatures.put(m.id(), m);
		h.fieldOfView = Dungeon.level.heroFOV;
		h.viewDistance = Dungeon.level.viewDistance;
		RealTime.replicaFighting = false;
		RealTime.replicaFoe.clear();
		deepest = Math.max(deepest, Dungeon.depth);
		Statistics.deepestFloor = deepest;
		Dungeon.observe();
	}

	/**
	 * The hero went to another floor. The one on the screen is swapped for it between the old dungeon
	 * screen and the new, since nothing in the old one could cope with a new hero.
	 */
	private void travel() {
		Game.switchScene(GameScene.class, new Game.SceneChangeCallback() {
			@Override public void beforeCreate() {
				Messages.Snapshot s = next;
				next = null;
				if (s == null || current != NetGame.this) return;
				int from = Dungeon.depth;
				try {
					Saves.load(s.depth(), s.floor(), s.hero());
				} catch (IOException | RuntimeException e) {
					Game.reportException(e);
					notice = "The next floor could not be shown";
					Dungeon.hero = null; // the dungeon screen then goes to the title screen by itself
					return;
				}
				Dungeon.challenges = 0;
				known = new Carried.Known();
				loaded();
				for (int i = 0; i < slots.length; i++) slots[i] = Dungeon.quickslot.getItem(i);
				// With this set, the dungeon screen says where the hero is and what the floor is like.
				InterlevelScene.mode = Dungeon.depth > from ? InterlevelScene.Mode.DESCEND : InterlevelScene.Mode.ASCEND;
				send(new Messages.Order(Messages.Order.ARRIVED, ""));
			}
			@Override public void afterCreate() {}
		});
	}

	/** Ends the network game, if there is one, and hands the window back to solo play. */
	public static void leave() {
		NetGame g = current;
		if (g == null) return;
		current = null;
		RealTime.replica = null;
		HeroControls.set(g.solo);
		GameRules.set(null);
		GamesInProgress.curSlot = g.slot;
		Combat.held = false;
		Dungeon.hero = null;
		Dungeon.level = null;
		Actor.clear();
		// Forget what this game added to the journal and badges, and take the player's own back.
		Badges.unload();
		Badges.loadGlobal();
		Journal.unload();
		Journal.loadGlobal();
		g.conn.close(1000, "left");
		HostProcess.stop();
		LocalPlayers.mod.stop();
		HostProcess.settle();
		GamesInProgress.setUnknown(g.slot);
	}

	/** Keeps the connection alive even while the window is minimised and draws nothing. */
	private void ping() {
		while (!conn.closed()) {
			send(new Messages.Ping(System.currentTimeMillis()));
			try {
				Thread.sleep(PING_MS);
			} catch (InterruptedException e) {
				return;
			}
		}
	}

	private void send(Message m) {
		try {
			conn.send(Codec.encode(m));
		} catch (IOException e) {
			// the next frame sees the closed connection
		}
	}

	/** Asks the host to act on a cell, as a click there would. */
	public static void act(int cell) {
		if (current == null || Dungeon.level == null || cell < 0 || cell >= Dungeon.level.length()) return;
		int w = Dungeon.level.width();
		if (current.lookedAway()) return;
		current.send(new Messages.Act(cell % w, cell / w));
		current.steps.asked(RealTime.replicaTime);
	}

	/**
	 * A click on this cell of the dungeon. With attacks by hand it strikes a friend who stands there within reach.
	 * True if it did; every other click is an ordinary one.
	 */
	public static boolean strike(int cell) {
		Hero h = Dungeon.hero;
		if (current == null || current.watched >= 0 || h == null || !h.isAlive() || Settings.attackMode() != AttackMode.MANUAL) return false;
		if (!(Actor.findChar(cell) instanceof Hero friend) || friend == h || !friend.isAlive() || ((RtHero) friend).spdcoop$afk() || !h.canAttack(friend)) return false;
		current.send(new Messages.Target(friend.id()));
		return true;
	}

	/** Whether the hero's last step is still going on, so that a held key must not ask for another yet. */
	public static boolean stepping() { return current != null && current.steps.waiting(RealTime.replicaTime); }

	/**
	 * Asks the host to do something with an item. False for what this window can do by itself, which
	 * is to look into a bag.
	 */
	public static boolean use(Item item, String action) {
		if (current == null || item instanceof Bag && Bag.AC_OPEN.equals(action)) return false;
		// A stack asks how many first, and that window comes back through drop().
		if (action != null && !(Item.AC_DROP.equals(action) && DropAmount.ask(Dungeon.hero, item))) current.use(item, action, 0);
		return true;
	}

	public static void drop(Item item, int amount) {
		if (current != null) current.use(item, Item.AC_DROP, amount);
	}

	private void use(Item item, String action, int amount) {
		int id = known.id(item);
		if (id != 0) send(new Messages.UseItem(id, action, amount));
	}

	/** One of the orders in {@link Messages.Order}. */
	public static void order(int what, String name) {
		if (current != null) current.send(new Messages.Order(what, name));
	}

	/**
	 * The Wait button. With no enemy about it goes away from the keyboard and back. In a fight a turn
	 * without doing anything is only of use to those whom a talent rewards for it.
	 */
	public static void rest(Hero h) {
		if (current == null) return;
		if (h.waitOrPickup) {
			// The key that also picks things up. The host has just been asked to do that, if there is anything.
			h.waitOrPickup = false;
			if (Dungeon.level.heaps.get(h.pos) != null || h.canSelfTrample()) return;
		}
		if (current.afk() || !current.threatened()) order(Messages.Order.AFK, "");
		else if (rewarded(h)) order(Messages.Order.WAIT, "");
	}

	/** Whether {@link #rest} would do anything now. */
	public static boolean canWait() {
		Hero h = Dungeon.hero;
		return current == null || h != null && h.isAlive() && (current.afk() || !current.threatened() || rewarded(h));
	}

	private static boolean rewarded(Hero h) { return h.hasTalent(Talent.HOLD_FAST) || h.hasTalent(Talent.PATIENT_STRIKE); }

	private boolean threatened() { return RealTime.replicaFighting || Pace.threatened(Dungeon.hero); }

	/** Whether the player at this window is away from the keyboard. */
	private boolean afk() {
		for (Messages.Party.Member m : members) if (m.playerId() == playerId) return m.afk();
		return false;
	}

	/** The sprites of everyone on this floor who is away from the keyboard. */
	static List<CharSprite> afkSprites() {
		if (current == null) return List.of();
		List<CharSprite> out = new ArrayList<>();
		for (Messages.Party.Member m : current.members)
			if (m.afk() && m.depth() == Dungeon.depth && current.creatures.get(m.heroId()) instanceof Hero h && h.sprite != null && h.sprite.visible) out.add(h.sprite);
		return out;
	}

	private static String capital(String name) { return com.shatteredpixel.shatteredpixeldungeon.messages.Messages.capitalize(name); }

	/** Says in the log what is new about the others. */
	private void tellParty(List<Messages.Party.Member> now) {
		Map<Integer, Messages.Party.Member> before = new HashMap<>();
		for (Messages.Party.Member m : all) before.put(m.playerId(), m);
		boolean first = all.isEmpty();
		for (Messages.Party.Member m : now) {
			Messages.Party.Member was = before.remove(m.playerId());
			if (m.playerId() == playerId) continue;
			String who = capital(m.name()), what = null;
			if (was == null) what = !first ? " joined the game." : m.heroId() == 0 ? " is in the lobby." : " is on floor " + m.depth() + ".";
			else if (was.heroId() == 0 && m.heroId() != 0) what = " entered the dungeon.";
			else if (was.heroId() != 0 && was.depth() != m.depth()) what = " went to floor " + m.depth() + ".";
			if (what != null) GLog.i("%s", who + what);
		}
		for (Messages.Party.Member m : before.values()) GLog.i("%s", capital(m.name()) + " left the game.");
	}

	/** Everyone playing but the player at this window. */
	static List<Messages.Party.Member> friends() {
		return current == null ? List.of() : current.members.stream().filter(m -> m.playerId() != current.playerId).toList();
	}

	/** The name of the other player this heap's top item is waiting for, or null if this player may have it. */
	public static String keeper(Heap heap) {
		if (current == null || Dungeon.hero == null || heap == null || heap.type != Heap.Type.HEAP) return null;
		return heap.peek() instanceof Thrown t && t.spdcoop$by() != 0 && t.spdcoop$by() != Dungeon.hero.id() ? current.called(t.spdcoop$by()) : null;
	}

	private String called(int hero) {
		for (Messages.Party.Member m : members) if (m.heroId() == hero) return m.name();
		return null;
	}

	/** What the player of this hero is called, or null for anything else. */
	static String nameOf(Char c) {
		if (current != null && c instanceof Hero) for (Messages.Party.Member m : current.members) if (m.heroId() == c.id()) return m.name();
		return null;
	}

	/** Whether anybody would read what the player writes. */
	static boolean company() { return current != null && current.all.size() > 1; }

	static void chat(String line) {
		if (current != null) current.send(new Messages.Chat(line));
	}

	/** The cell where they are, or the stairs that lead closer to them, or -1. */
	static int wayTo(Messages.Party.Member m) {
		if (current == null) return -1;
		if (m.depth() == Dungeon.depth) return current.creatures.get(m.heroId()) instanceof Hero h ? h.pos : -1;
		int cell = m.depth() > Dungeon.depth ? Dungeon.level.exit() : Dungeon.level.entrance();
		return cell > 0 && (Dungeon.level.visited[cell] || Dungeon.level.mapped[cell]) ? cell : -1; // no telling where it is
	}

	// ---- every frame ----

	private void frame() {
		// Nothing ticks actors in this window, but animations and warnings still time against the
		// clock, and effects count down by it. A turn is shorter in a fight, so it goes as fast as the host says.
		ActorStatics.spdcoop$rtNow(Actor.now() + Game.elapsed * RealTime.replicaPace);
		boolean closed = conn.closed(); // looked at first, so that the last messages still count
		List<byte[]> in = new ArrayList<>();
		conn.drain(in);
		inbox.addAll(in);
		boolean changed = false;
		try {
			// What comes after a new floor is about that floor, and waits until it is there.
			while (next == null && !inbox.isEmpty()) {
				Message m = Codec.decode(inbox.poll());
				try {
					changed |= apply(m);
					failures = 0;
				} catch (RuntimeException e) {
					// One thing shown wrongly is better than a closed window; the next message may put it right.
					Game.reportException(e);
					if (++failures >= MOST_FAILURES) throw new IOException(e);
				}
			}
		} catch (ProtocolException | IOException e) {
			end("The host sent something this version does not understand");
			return;
		}
		if (next != null) {
			// Asked again on every frame it takes: a resize in between would forget it.
			travel();
			return;
		}
		if (closed) {
			end(conn.closeReason().isEmpty() ? "The connection to the host was lost. Join again under the same name to go on with your hero." : conn.closeReason());
			return;
		}
		while (!greetings.isEmpty()) GLog.p(greetings.remove(0));
		Hero h = Dungeon.hero;
		// The host decides when the hero may act, so the controls here are never held back.
		h.ready = h.isAlive();
		Hero friend = watch(h);
		if (changed && friend != null) {
			see(friend);
		} else if (changed && h.isAlive()) {
			Dungeon.observe();
			h.checkVisibleMobs();
			AttackIndicator.updateState();
		}
		if (changed) for (Char c : creatures.values()) if (c != h && c.sprite != null) c.sprite.visible = Dungeon.level.heroFOV[c.pos];
		// A friend who is away is in nobody's way here either.
		for (Messages.Party.Member m : members) if (creatures.get(m.heroId()) instanceof RtHero r && r != h) r.spdcoop$afk(m.afk());
		stand();
		fallen(h);
		AttackMode mode = Settings.attackMode();
		for (int i = 0; i < slots.length; i++) {
			Item now = Dungeon.quickslot.getItem(i);
			if (now == slots[i]) continue;
			slots[i] = now;
			int id = now == null ? 0 : known.id(now);
			if (now == null || id != 0) send(new Messages.Slot(i, id));
		}
		if (mode != sentMode) send(new Messages.Mode(sentMode = mode));
		if (Combat.held != sentHeld) send(new Messages.Attack(sentHeld = Combat.held));
		// The host only heeds it while nobody else is there.
		boolean pause = Settings.pauseInMenus() && all.size() <= 1 && GameScene.showingWindow();
		if (pause != sentPause) order((sentPause = pause) ? Messages.Order.PAUSE : Messages.Order.GO_ON, "");
	}

	/** Nobody's turn runs out in this window, which is what ends the walking animation elsewhere. */
	private void stand() {
		float now = RealTime.replicaTime;
		for (Char c : creatures.values()) if (c.sprite != null && c.sprite.isMoving) walking.put(c, now);
		walking.entrySet().removeIf(e -> {
			if (now - e.getValue() < STANDS_AFTER) return false;
			Char c = e.getKey();
			if (c.sprite != null && c.isAlive() && !c.flying && c.sprite.looping()) c.sprite.idle();
			return true;
		});
	}

	// ---- watching a friend ----

	/** The hero of that number, if they can be watched: a friend on this floor who is up. */
	private Hero friend(int id) {
		return creatures.get(id) instanceof Hero h && h != Dungeon.hero && h.isAlive() && h.sprite != null ? h : null;
	}

	/** The camera and the eyes are a friend's from now on. The player's own hero stays where they are. */
	static void watch(int heroId) {
		NetGame g = current;
		if (g == null || g.friend(heroId) == null) return;
		if (g.watched < 0) g.ownView = Dungeon.level.heroFOV.clone();
		g.watched = heroId;
		see(g.friend(heroId));
		GameScene.updateFog();
	}

	static void watchNext(int dir) {
		if (current == null) return;
		List<Integer> ids = current.members.stream().map(Messages.Party.Member::heroId).filter(id -> current.friend(id) != null).toList();
		watch(WatchList.next(ids, current.watched, dir));
	}

	static void stopWatching() {
		NetGame g = current;
		if (g == null || g.watched < 0) return;
		g.watched = -1;
		Hero h = Dungeon.hero;
		if (h.isAlive()) Dungeon.observe();
		else if (g.ownView != null && g.ownView.length == Dungeon.level.length()) System.arraycopy(g.ownView, 0, Dungeon.level.heroFOV, 0, g.ownView.length);
		g.ownView = null;
		GameScene.updateFog();
		g.showSeen();
		if (h.sprite != null) Camera.main.panFollow(h.sprite, 5f);
	}

	/** Whether the camera belongs to a friend's hero. */
	static boolean watching() { return current != null && current.watched >= 0; }

	/** Doing something with one's own hero ends watching first. True if that is all it did. */
	private boolean lookedAway() {
		if (watched < 0) return false;
		if (Dungeon.hero.isAlive()) stopWatching();
		steps.asked(RealTime.replicaTime); // the same press must not make them walk as well
		return true;
	}

	/** Looks at the floor through this hero's eyes. */
	private static void see(Hero friend) {
		Hero own = Dungeon.hero;
		friend.viewDistance = Dungeon.level.viewDistance;
		Dungeon.hero = friend;
		try {
			Dungeon.observe();
		} finally {
			Dungeon.hero = own;
		}
		current.showSeen();
	}

	private void showSeen() {
		for (Char c : creatures.values()) if (c != Dungeon.hero && c.sprite != null) c.sprite.visible = Dungeon.level.heroFOV[c.pos];
	}

	/** Every frame: keeps the camera on the friend who is watched, and returns them, or null. */
	private Hero watch(Hero h) {
		if (h.isAlive()) {
			if (fallenFor != 0) stopWatching(); // back on their feet
			fallenFor = 0;
		} else if (fallenFor >= 0 && (fallenFor += Game.elapsed) > OFFER_AFTER) {
			fallenFor = -1;
			if (watched < 0) watchNext(1);
		}
		Hero friend = watched < 0 ? null : friend(watched);
		if (watched >= 0 && friend == null) { // left, fell or went to another floor
			if (!h.isAlive()) watchNext(1);
			friend = friend(watched);
			if (friend == null) stopWatching();
		}
		if (friend != null) Camera.main.panFollow(friend.sprite, 5f);
		if (watchBar == null || watchBar.parent != Game.scene()) Game.scene().add(watchBar = new WatchBar());
		String name = null;
		if (friend != null) for (Messages.Party.Member m : members) if (m.heroId() == watched) name = m.name();
		watchBar.show(name == null ? null : "Watching " + name);
		return friend;
	}

	private void fallen(Hero h) {
		if (h.isAlive()) {
			if (fallen != null) fallen.killAndErase();
			fallen = null;
			return;
		}
		long left = riseAt - System.currentTimeMillis();
		String text = "You have fallen.\n" + (riseAt == 0 ? "" : "Back at the stairs in " + Math.max(0, (left + 999) / 1000) + " s.\n") + "A friend can clear the room and step onto you to help you up.";
		if (fallen == null || fallen.parent == null) {
			fallen = PixelScene.renderTextBlock(8);
			fallen.camera = PixelScene.uiCamera;
			fallen.maxWidth(150);
			fallen.align(RenderedTextBlock.CENTER_ALIGN);
			Game.scene().add(fallen);
		}
		if (text.equals(fallen.text())) return;
		fallen.text(text);
		fallen.setPos((PixelScene.uiCamera.width - fallen.width()) / 2, PixelScene.uiCamera.height / 5f);
		PixelScene.align(fallen);
	}

	/** The title screen does the leaving: this screen still needs its hero until it is gone. */
	private void end(String why) {
		if (ended) return;
		ended = true;
		notice = why;
		ShatteredPixelDungeon.switchNoFade(TitleScene.class);
	}

	/** Returns whether the floor looks different now. */
	private boolean apply(Message m) throws IOException {
		if (m instanceof Delta d) {
			for (Delta.Change c : d.changes()) change(c);
			return true;
		}
		if (m instanceof Messages.Floor f) {
			floor(f.save());
			return true;
		}
		if (m instanceof Messages.Snapshot s) {
			close();
			next = s;
			return false;
		}
		if (m instanceof Messages.Bag b) {
			Carried.readBag(Dungeon.hero, b.save(), known);
			for (int i = 0; i < slots.length; i++) slots[i] = Dungeon.quickslot.getItem(i);
			if (Dungeon.hero.sprite instanceof HeroSprite s) s.updateArmor();
			Item.updateQuickslot();
			GameScene.updateKeyDisplay();
			return false;
		}
		if (m instanceof Messages.Self s) {
			int level = Dungeon.hero.lvl;
			boolean lost = Dungeon.hero.belongings.lostInventory();
			Carried.readSelf(Dungeon.hero, s.save());
			// This may come later than the bag, and the slots only look at it when they are told to.
			if (Dungeon.hero.belongings.lostInventory() != lost) Item.updateQuickslot();
			if (Dungeon.hero.lvl > level && level > 0) {
				Sample.INSTANCE.play(Assets.Sounds.LEVELUP);
				StatusPane.talentBlink = 10f;
			}
			BuffIndicator.refreshHero();
			return true; // what the hero can see may depend on it
		}
		if (m instanceof Messages.Pong p) steps.trip((System.currentTimeMillis() - p.echo()) / 1000f);
		else if (m instanceof Messages.Question q) ask(q);
		else if (m instanceof Messages.Result r) {
			if (question != null && question.questionId() == r.questionId()) close();
		} else if (m instanceof Messages.Event e) event(e.event());
		else if (m instanceof Messages.ChatMessage c) {
			ChatLog.add(c.name(), c.text());
			GLog.i("%s: %s", capital(c.name()), c.text());
		}
		else if (m instanceof Messages.Respawn r) riseAt = r.timerMs() == 0 ? 0 : System.currentTimeMillis() + r.timerMs();
		else if (m instanceof Messages.Ended x) {
			close();
			Music.INSTANCE.play(Assets.Music.THEME_FINALE, true); // until the next dungeon brings its own
			GameScene.show(new WndEnded(x, members));
			if (!Practice.on()) WonRun.record(x);
		} else if (m instanceof Messages.Party p) {
			tellParty(p.members());
			all = p.members();
			List<Integer> before = members.stream().map(Messages.Party.Member::heroId).toList();
			members = all.stream().filter(x -> x.heroId() != 0).toList();
			// Somebody came or went, and with them who may take what they threw.
			if (!before.equals(members.stream().map(Messages.Party.Member::heroId).toList()) && GameSceneParts.showing())
				for (Heap h : Dungeon.level.heaps.valueList()) if (h.sprite != null && h.peek() instanceof Thrown) h.sprite.view(h);
		}
		return false;
	}

	private void event(Messages.GameEvent e) {
		if (e instanceof Messages.Text t) GLog.i("%s", t.text());
		else if (e instanceof Messages.Swing s) swing(s);
		else if (e instanceof Messages.Bolt b) bolt(b);
		else if (e instanceof Messages.Sound snd) Sample.INSTANCE.play(snd.name(), snd.volume() / 100f, snd.pitch() / 100f);
		else if (e instanceof Messages.Status st) status(st);
		else if (e instanceof Messages.Pose p) pose(p);
		else if (e instanceof Messages.Warning w) {
			int cell = w.x() + w.y() * Dungeon.level.width();
			if (sees(cell)) GameScene.targetedCell(cell, w.inMs() / 1000f);
		}
	}

	private static boolean sees(int cell) { return cell >= 0 && cell < Dungeon.level.length() && Dungeon.level.heroFOV[cell]; }

	private void swing(Messages.Swing s) {
		Char c = creatures.get(s.actorId());
		if (c != null && c.sprite != null && c.isAlive()) {
			CharSprite sprite = c.sprite;
			// With a callback the sprite only animates; without one it would run the attack itself.
			sprite.attack(s.x() + s.y() * Dungeon.level.width(), sprite::idle);
			if (c == Dungeon.hero) turn(Dungeon.hero.attackDelay());
		}
	}

	private void bolt(Messages.Bolt b) {
		int width = Dungeon.level.width();
		int from = b.fromX() + b.fromY() * width;
		int to = b.toX() + b.toY() * width;
		if (!sees(from) && !sees(to)) return;
		if (b.look() >= 0) {
			MagicMissile m = (MagicMissile) Game.scene().recycle(MagicMissile.class);
			m.reset(b.look(), from, to, null);
		} else {
			// A thrown item: the host sent its image, so this sprite has something to draw.
			Item it = new Item();
			it.image = -1 - b.look();
			MissileSprite m = (MissileSprite) Game.scene().recycle(MissileSprite.class);
			m.reset(from, to, it, null);
		}
	}

	private void status(Messages.Status st) {
		Char c = creatures.get(st.actorId());
		if (c == null || c.sprite == null) return;
		CharSprite s = c.sprite;
		if (st.icon() != -1) s.showStatusWithIcon(st.color(), st.text(), st.icon());
		else s.showStatus(st.color(), st.text());
	}

	/** Runs the sprite method the host's copy of the game called, by name and packed arguments. */
	private void pose(Messages.Pose p) {
		if (p.name().equals(Messages.Pose.CHECKED)) {
			boolean mine = p.actorId() == Dungeon.hero.id();
			List<Integer> cells = p.args();
			// What others search shows only as far as this hero sees.
			for (int i = 1; i < cells.size(); i++) if (inside(cells.get(i)) && (mine || sees(cells.get(i)))) GameScene.checkedCell(cells.get(i), cells.get(0));
			return;
		}
		Char c = creatures.get(p.actorId());
		if (c == null || c.sprite == null) return;
		walking.remove(c); // it does something else now, and that must not be cut short
		List<Integer> args = p.args();
		for (Method m : c.sprite.getClass().getMethods()) {
			// The headless game names a sprite method and packs its int-shaped arguments; find it again.
			if (!m.getName().equals(p.name()) || m.getReturnType() != Void.TYPE) continue;
			Class<?>[] types = m.getParameterTypes();
			Object[] call = new Object[types.length];
			int at = 0;
			boolean fits = true;
			for (int i = 0; i < types.length; i++) {
				Class<?> t = types[i];
				if (t == Callback.class) call[i] = null; // the host never sends one
				else if (at >= args.size()) { fits = false; break; }
				else if (t == int.class) call[i] = args.get(at++);
				else if (t == boolean.class) call[i] = args.get(at++) != 0;
				else if (t == float.class) call[i] = Float.intBitsToFloat(args.get(at++));
				else { fits = false; break; } // a shape the host's report never packs
			}
			if (!fits || at != args.size()) continue;
			try {
				m.invoke(c.sprite, call);
				return;
			} catch (ReflectiveOperationException e) {
				// A pose this window cannot run is not worth stopping for.
			}
		}
	}

	/** Puts a question on the screen. Its answer goes out once, however the screen is left. */
	private void ask(Messages.Question q) {
		close();
		if (Dungeon.hero.isAlive()) stopWatching(); // it may be about a cell near them
		question = q;
		if (!GameSceneParts.showing()) return; // sceneReady asks it
		if (q.kind() == Messages.Question.KIND_CELL) {
			GameScene.selectCell(new CellSelector.Listener() {
				@Override public void onSelect(Integer cell) { answer(q, cell == null ? -1 : cell); }
				@Override public String prompt() { return q.prompt(); }
			});
		} else if (q.kind() == Messages.Question.KIND_ITEM) {
			asking = GameScene.selectItem(new WndBag.ItemSelector() {
				@Override public String textPrompt() { return q.prompt(); }
				@Override public boolean itemSelectable(Item item) { return q.usable().contains(known.id(item)); }
				@Override public void onSelect(Item item) { answer(q, item == null ? -1 : known.id(item)); }
			});
		} else {
			asking = new WndQuestion(q.prompt(), q.choices(), q.usable(), choice -> answer(q, choice));
			GameScene.show(asking);
		}
	}

	/** Takes the question off the screen without answering it. */
	private void close() {
		Messages.Question q = question;
		question = null;
		Window w = asking;
		asking = null;
		if (w != null && w.parent != null) w.hide();
		else if (q != null && q.kind() != Messages.Question.KIND_BUTTON) GameScene.cancelCellSelector();
	}

	private void answer(Messages.Question q, int choice) {
		if (question != q) return;
		question = null;
		send(new Messages.Choose(q.questionId(), choice));
	}

	private void heap(int cell, byte[] save) throws IOException {
		if (!inside(cell)) throw new IOException("bad heap");
		Heap old = Dungeon.level.heaps.get(cell);
		if (old != null) old.destroy();
		if (save.length == 0) return;
		Heap heap = Saves.readHeap(save);
		heap.pos = cell;
		heap.seen = old != null && old.seen;
		if (heap.isEmpty()) return;
		Dungeon.level.heaps.put(cell, heap);
		if (!GameSceneParts.showing()) return;
		GameScene.add(heap);
		if (old == null) heap.sprite.drop();
	}

	/** The floor itself moved under this one: doors, traps, plants, gas, fire and custom tiles. */
	private void floor(byte[] save) throws IOException {
		FloorNews.Changes ch = FloorNews.read(save, Dungeon.level);
		if (!GameSceneParts.showing()) return;
		GameSceneParts.showGas(Dungeon.level.blobs.values());
		// A quarter of the floor or more changed: redraw everything; otherwise just the cells.
		if (ch.cells().size() * 4 > Dungeon.level.length()) GameScene.resetMap();
		else for (int cell : ch.cells()) GameScene.updateMap(cell);
		for (CustomTilemap t : ch.newTiles()) GameScene.add(t, false);
		for (CustomTilemap t : ch.newWalls()) GameScene.add(t, true);
		// Tiles the host no longer has keep drawing here until a whole-map redraw; the level data
		// itself is already right.
	}

	private void change(Delta.Change d) throws IOException {
		if (d.kind() == Delta.KIND_HEAP) {
			heap(d.entityId(), d.payload());
			return;
		}
		Char c = creatures.get(d.entityId());
		if (d.kind() == Delta.KIND_ADD) {
			if (c != null) remove(c);
			c = Saves.readActor(d.payload());
			if (c == null || !inside(c.pos)) throw new IOException("bad arrival");
			creatures.put(d.entityId(), c);
			if (c instanceof Mob m) {
				GameScene.add(m);
			} else if (c instanceof Hero h) {
				Actor.add(h);
				show(h);
			}
			return;
		}
		if (c == null) return;
		switch (d.kind()) {
			case Delta.KIND_MOVE -> {
				int[] xy = Deltas.readMove(d.payload());
				int to = xy[0] + xy[1] * Dungeon.level.width();
				if (xy[0] < 0 || xy[0] >= Dungeon.level.width() || !inside(to)) throw new IOException("bad move");
				move(c, to);
			}
			case Delta.KIND_STATE -> {
				if (c == Dungeon.hero) RealTime.replicaFighting = (d.payload()[0] & Delta.STATE_FIGHTING) != 0;
			}
			case Delta.KIND_FOE_TURN -> {
				if (c != Dungeon.hero) return;
				float[] t = Deltas.readFoeTurn(d.payload());
				float until = RealTime.replicaTime + t[1];
				if (t[0] > 0) RealTime.replicaFoe.set(until - t[0], until);
				else RealTime.replicaFoe.clear();
			}
			case Delta.KIND_TURN -> {
				float[] t = Deltas.readFoeTurn(d.payload());
				float until = RealTime.replicaTime + t[1];
				TurnTrack.LOG.add(d.entityId(), until - t[0], until);
			}
			case Delta.KIND_ACT -> {
				Deltas.Act a = Deltas.readAct(d.payload());
				Move what = Move.of(a.what());
				if (what != null) TurnList.add(new Acts.Act(c, what, creatures.get(a.target()), a.damage(), a.icon() < TEXT_ICONS ? a.icon() : -1, a.item()));
			}
			case Delta.KIND_HIT -> TurnTrack.LOG.hit(d.entityId(), RealTime.replicaTime, Deltas.readHp(d.payload()));
			case Delta.KIND_HP -> health(c, Deltas.readHp(d.payload()));
			case Delta.KIND_CHANGED -> {
				// The local hero's own fields arrive through the Self message instead.
				if (c != Dungeon.hero) {
					Carried.merge(c, d.payload());
					if (c instanceof Hero h && h.sprite instanceof HeroSprite hs) hs.updateArmor();
				}
			}
			case Delta.KIND_REMOVE -> {
				creatures.remove(d.entityId());
				walking.remove(c);
				remove(c);
			}
			default -> { }
		}
	}

	/** Shows our hero as busy for this many turns. The host does not say; it knows better, but not by much. */
	private static void turn(float turns) {
		((RtHero) Dungeon.hero).spdcoop$turn().begin(RealTime.shownTime(), turns * Balance.get().combatTurn());
	}

	private static boolean inside(int cell) { return cell >= 0 && cell < Dungeon.level.length(); }

	private void move(Char c, int to) {
		int from = c.pos;
		boolean step = Dungeon.level.adjacent(from, to);
		// What walking changes on the floor - doors, tall grass - arrives in Floor messages, not here.
		c.pos = to;
		if (c == Dungeon.hero && step) {
			turn(1 / c.speed());
			Balance b = Balance.get();
			steps.stepped(RealTime.replicaTime, (RealTime.replicaFighting ? b.heroAttack() * b.combatTurn() : b.heroStep()) / c.speed());
		}
		if (c.sprite == null) return;
		c.sprite.interruptMotion();
		if (step) c.sprite.move(from, to);
		else c.sprite.place(to);
	}

	private void health(Char c, int hp) {
		int lost = c.HP - hp;
		boolean lived = c.HP > 0;
		c.HP = hp;
		if (hp > c.HT) c.HT = hp;
		CharSprite s = c.sprite;
		if (s == null) return;
		// The damage numbers and the hit sound arrive from the host as Status and Sound events; the
		// flash stays local because the host's own copy of the sprite never reports it.
		if (lost > 0) s.flash();
		if (lived && hp <= 0 && c instanceof Hero) s.die();
	}

	private static void remove(Char c) {
		CharSprite s = c.sprite;
		if (c instanceof Mob m) {
			Dungeon.level.mobs.remove(m);
			m.HP = 0; // the host has no more to say about it, and its health bar would stay with the body
		}
		Actor.remove(c);
		if (s == null) return;
		if (c instanceof Mob) s.die();
		else {
			s.visible = false; // its health bar goes by this
			s.killAndErase();
		}
	}

	// ---- the dungeon screen ----

	/** The dungeon screen was built, or rebuilt after a resize: put the other players back on it. */
	public static void sceneReady() {
		if (current == null || Dungeon.hero == null || Dungeon.level == null) return;
		// The game listens for clicks on the floor once the hero's first turn comes, and here none ever does.
		GameScene.ready();
		for (Char c : current.creatures.values()) if (c instanceof Hero h && h != Dungeon.hero) show(h);
		if (!Dungeon.hero.isAlive()) Dungeon.hero.sprite.die();
		if (current.question != null) current.ask(current.question);
	}

	private static void show(Hero h) {
		if (!GameSceneParts.showing()) return;
		GuestSprite s = GuestSprite.of(h);
		GameSceneParts.addMobSprite(s);
		s.place(h.pos);
		s.visible = Dungeon.level.heroFOV[h.pos];
		if (h.invisible > 0) s.add(CharSprite.State.INVISIBLE); // a cloak is no effect a save would hold
		if (!h.isAlive()) s.die();
	}

	/** The pad and any other input mod end up here instead of at the local rules. */
	private final class NetControl implements HeroControl {
		@Override public void move(int dx, int dy) { if (!lookedAway()) send(new Messages.Move(Integer.signum(dx), Integer.signum(dy))); }
		@Override public void attack(boolean pressed) { Combat.held = pressed; }
		@Override public void target(int actorId) {
			if (creatures.get(actorId) instanceof Mob m) AttackIndicator.target(m);
			send(new Messages.Target(actorId));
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
		@Override public boolean realTime() { return true; }
		@Override public boolean canWait() { return NetGame.canWait(); }
		@Override public boolean watching() { return NetGame.watching(); }
		@Override public void watchNext(int dir) { NetGame.watchNext(dir); }
	}
}
