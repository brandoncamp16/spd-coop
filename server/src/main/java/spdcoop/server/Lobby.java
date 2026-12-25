package spdcoop.server;

import spdcoop.realtime.RtHero;
import com.shatteredpixel.shatteredpixeldungeon.actors.hero.Hero;
import com.shatteredpixel.shatteredpixeldungeon.actors.hero.HeroClass;
import java.util.ArrayList;
import java.util.List;

/**
 * Puts players on floors. A {@link Slot} is one room and the sessions in it. Everyone plays one run:
 * {@link #join} puts a player beside the others, {@link #travel} moves one to another floor, and
 * {@link #drop} removes one. A floor nobody is on stays as it was left, and is not stepped. The run
 * waits like that when everyone has left.
 *
 * <p>Everything here runs on the host thread and only there. Reader threads enqueue; they never
 * join or leave, because a room's globals are swapped in and out around the step and a second
 * thread putting a hero on a floor mid-step would corrupt them.
 *
 * <p>A player who leaves takes their hero along, so that enemies do not keep fighting a hero
 * nobody plays. {@link GameServer} keeps it for when they come back.
 */
public final class Lobby {

	/** Players in one game. */
	public static final int MAX_PLAYERS = 5;
	/** The depth a run starts at. */
	public static final int START_DEPTH = 1;

	private final Server server;
	private final Stands.Sink sink;
	private final List<Slot> slots = new ArrayList<>();
	private int nextId = 1;
	/** Players about to go down together, for whom a floor that opens meanwhile is stocked. */
	private int coming;

	/**
	 * One floor and the players on it. The hero list runs parallel to the player list, so
	 * {@link #heroOf} can answer which actor on the floor belongs to which player - the number
	 * {@code Welcome} reports and every later delta refers to.
	 */
	public static final class Slot {
		private final Room room;
		private final List<Session> players = new ArrayList<>();
		private final List<Hero> heroes = new ArrayList<>();

		Slot(Room room) { this.room = room; }

		public Room room() { return room; }
		public List<Session> players() { return List.copyOf(players); }
		public List<Hero> heroes() { return List.copyOf(heroes); }
		public int size() { return players.size(); }

		/** The hero on this floor belonging to {@code s}, or null when they are not on it. */
		public Hero heroOf(Session s) {
			int i = players.indexOf(s);
			return i < 0 ? null : heroes.get(i);
		}
	}

	public Lobby(Server server, Stands.Sink sink) {
		if (server == null) throw new IllegalArgumentException("server");
		if (sink == null) throw new IllegalArgumentException("sink");
		this.server = server;
		this.sink = sink;
	}

	/** The id the next player to join gets. Ids are never reused, so a stale delta cannot match. */
	public int nextId() { return nextId++; }

	/**
	 * Gives {@code s} a floor and returns the slot it landed in: the highest one with players, since
	 * a newcomer's hero is a beginner. The first player opens the first floor, whose hero
	 * {@link Server#open} makes; everyone after that arrives by {@link Room#addHero}, beside the first.
	 */
	public Slot join(Session s, HeroClass cls) {
		if (s == null) throw new IllegalArgumentException("session");
		if (cls == null) throw new IllegalArgumentException("hero class");
		Slot slot = null;
		// Whoever comes to a public dungeon, or starts over in it, begins at the top like everybody before them.
		if (!Rules.now().open()) for (Slot each : slots) {
			if (each.size() > 0 && (slot == null || each.room.depth() < slot.room.depth())) slot = each;
		}
		// With nobody else playing, a new hero starts at the top of the run.
		if (slot == null) slot = at(START_DEPTH, 0);
		if (slot == null) {
			Room room = open(START_DEPTH, 0, Room.hero(cls));
			slot = new Slot(room);
			slot.heroes.add(room.hero());
			slots.add(slot);
		} else {
			slot.heroes.add(slot.room.addHero(cls));
		}
		slot.players.add(s);
		return slot;
	}

	/**
	 * Takes a player's hero to another floor, which opens if nobody has been there yet, and returns
	 * their new slot. If the floor cannot be made the player is on none, and has to be dropped.
	 */
	Slot travel(Session s, Trip trip) {
		Slot from = slotOf(s);
		int i = from.players.indexOf(s);
		Hero h = from.heroes.get(i);
		from.players.remove(i);
		from.heroes.remove(i);
		from.room.depart(h, trip.alone());
		return enter(s, h, trip);
	}

	/** Puts a player and the hero they already have on a floor, which opens if there is none yet. */
	Slot enter(Session s, Hero h, Trip trip) {
		Slot to = at(trip.depth(), trip.branch());
		if (to == null) {
			// The hero on the way is on no floor just now.
			to = new Slot(open(trip.depth(), trip.branch(), h));
			slots.add(to);
		}
		to.room.arrive(h, trip);
		to.players.add(s);
		to.heroes.add(h);
		return to;
	}

	/** Makes a floor for a hero who is on none, and counts them for it. */
	private Room open(int depth, int branch, Hero h) {
		int before = coming;
		coming = Math.max(coming, living() + 1);
		try {
			return server.open(depth, branch, h, coming, sink);
		} finally {
			coming = before;
		}
	}

	/** How many heroes of the run are up and at the keyboard, on any floor, or on their way to one. */
	int playing() { return Math.max(coming, living()); }

	private int living() {
		int n = 0;
		for (Slot each : slots) for (Hero h : each.heroes) if (h.isAlive() && !((RtHero) h).spdcoop$afk()) n++;
		return n;
	}

	private Slot at(int depth, int branch) {
		for (Slot each : slots) if (each.room.depth() == depth && each.room.branch() == branch) return each;
		return null;
	}

	/** Lets {@code players} go down together in {@code how}: a floor the first of them opens is made for all. */
	void together(int players, Runnable how) {
		coming = players;
		try {
			how.run();
		} finally {
			coming = 0;
		}
	}

	/** Ends the run: every floor closes, and the next player to join opens a new dungeon. */
	void restart() {
		slots.clear();
		server.restart();
	}

	/** Goes on with a saved run. */
	void resume(List<Room> rooms) {
		slots.clear();
		server.resume(rooms);
		for (Room r : rooms) slots.add(new Slot(r));
	}

	/** Closes a floor whose rules broke, once its players are gone. Going there again makes it anew. */
	void close(Slot slot) {
		if (slots.remove(slot)) server.close(slot.room);
	}

	/**
	 * Takes a player and their hero off their floor. A player who is not in the
	 * lobby is ignored rather than an error: dropping happens from several places and racing to
	 * drop the same session twice is normal.
	 */
	public void drop(Session s) {
		for (Slot slot : slots) {
			int i = slot.players.indexOf(s);
			if (i < 0) continue;
			slot.players.remove(i);
			Hero gone = slot.heroes.remove(i);
			// Their allies stay and fight on for the others.
			slot.room.depart(gone, true);
			break;
		}
	}

	/** The slot a player is on, or null when they are not in the lobby. */
	public Slot slotOf(Session s) {
		for (Slot slot : slots) {
			if (slot.players.contains(s)) return slot;
		}
		return null;
	}

	/** Every open floor with its players, in the order they were opened. Some have none. */
	public List<Slot> slots() { return List.copyOf(slots); }

	/** Every player in the lobby, in the order they joined. */
	public List<Session> players() {
		List<Session> all = new ArrayList<>();
		for (Slot slot : slots) all.addAll(slot.players);
		return all;
	}

	/** Every open floor, in the order they were opened. */
	public List<Room> rooms() {
		List<Room> all = new ArrayList<>();
		for (Slot slot : slots) all.add(slot.room);
		return all;
	}

	/** How many floors are open. */
	public int roomCount() { return slots.size(); }

	/** How many players are in the lobby. */
	public int playerCount() { return players().size(); }
}