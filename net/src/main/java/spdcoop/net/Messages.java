package spdcoop.net;

import spdcoop.api.AttackMode;
import java.util.List;

/**
 * Every message on the wire, as a record. Client-to-server types are 0x01 to 0x0D;
 * server-to-client types are 0x81 to 0x90, so the high bit of the type byte says the
 * direction and one {@code decode} serves both ends. The byte-level layout of each payload
 * is in {@code docs/04-protocol.md}; the codec must match it exactly.
 *
 * <p>Records holding {@code byte[]} (snapshot blobs, delta payloads) use identity equals;
 * compare them with {@link java.util.Arrays#equals} after a round trip.
 */
public final class Messages {
	private Messages() {}

	// ---------------------------------------------------------------- client to server

	/**
	 * First message a joiner sends. {@code password} may be empty. {@code heroClass} is the name of
	 * the game's own hero class constant, "WARRIOR" for example; the server checks it. {@code token}
	 * is a secret of the player's own: whoever first joins under a name is the only one who gets that
	 * hero back. It may be empty, and then anyone does.
	 */
	public record Hello(int proto, String gameVer, String name, String password, String heroClass, String token) implements Message {
		public static final int TYPE = 0x01;
	}

	/** One walking step; each value is -1, 0 or 1. Mirrors {@code HeroControl.move}. */
	public record Move(int dx, int dy) implements Message {
		public static final int TYPE = 0x02;
	}

	/** Attack pressed or released; held means keep swinging where the mode allows. */
	public record Attack(boolean pressed) implements Message {
		public static final int TYPE = 0x03;
	}

	/** Picks an enemy by actor id; -1 clears the target. */
	public record Target(int actorId) implements Message {
		public static final int TYPE = 0x04;
	}

	/** The player's attack mode choice. */
	public record Mode(AttackMode mode) implements Message {
		public static final int TYPE = 0x05;
	}

	/**
	 * Do {@code action} (the game's own action name, "THROW" for example) with the item the server
	 * calls {@code itemId}; see {@link Bag}. {@code amount} is how many of a stack to drop, and 0
	 * for everything else. The server checks it all.
	 */
	public record UseItem(int itemId, String action, int amount) implements Message {
		public static final int TYPE = 0x06;
	}

	/** The answer to a {@link Question}, in the terms of its kind; -1 means none or cancelled. */
	public record Choose(int questionId, int choice) implements Message {
		public static final int TYPE = 0x07;
	}

	/** A chat line. */
	public record Chat(String text) implements Message {
		public static final int TYPE = 0x08;
	}

	/**
	 * Sent instead of a {@link Hello}: which games may be seen here? With {@code all} the server also asks
	 * the others that run beside it; without, it speaks for itself only.
	 */
	public record Look(boolean all) implements Message {
		public static final int TYPE = 0x0D;
	}

	/** Milliseconds since the epoch, for the round-trip time echo. */
	public record Ping(long clientTime) implements Message {
		public static final int TYPE = 0x09;
	}

	/**
	 * Act on the cell (x, y), as a click on it would: walk there, attack what stands on it, open
	 * it. The server decides which, so the client never has to.
	 */
	public record Act(int x, int y) implements Message {
		public static final int TYPE = 0x0A;
	}

	/** An order that needs neither an item nor a cell. {@code name} is empty where unused. */
	public record Order(int what, String name) implements Message {
		public static final int TYPE = 0x0B;
		/** Search the surroundings. */
		public static final int SEARCH = 1;
		/** Wait one turn. */
		public static final int WAIT = 2;
		/** Put a point in the talent called {@code name}. */
		public static final int TALENT = 3;
		/** Use the class ability the action button offers; {@code name} is its class. */
		public static final int ABILITY = 4;
		/** The window shows the floor of the last {@link Snapshot} now, so what follows is about that one. */
		public static final int ARRIVED = 5;
		/**
		 * Go down into the dungeon. Until then the player is in the lobby, and can only chat and see who is there.
		 * While the lobby is {@link Party#waiting()} this starts the game for everyone, and only counts from the
		 * first player there, once all the others are ready.
		 */
		public static final int ENTER = 6;
		/** Away from the keyboard, or back again. Only without an enemy in sight. */
		public static final int AFK = 7;
		/** In a lobby that is {@link Party#waiting()}: the player is ready for the game to start, or not any more. */
		public static final int READY = 8, NOT_READY = 9;
		/** From the lobby, by an operator: the player called {@code name} has to go. They may join again. */
		public static final int KICK = 10;
		/** A window covers the dungeon, or no longer. Time stands still meanwhile, but only for a player who has the dungeon to themselves. */
		public static final int PAUSE = 11, GO_ON = 12;
	}

	/** Put an item in a quickslot; item 0 empties the slot. */
	public record Slot(int slot, int itemId) implements Message {
		public static final int TYPE = 0x0C;
	}

	// ---------------------------------------------------------------- server to client

	/** The answer to {@link Order#ENTER}: the joiner's id, the protocol in use, and this player's actor id on the floor. */
	public record Welcome(int playerId, int proto, int heroId) implements Message {
		public static final int TYPE = 0x81;
	}

	/** Refusal with a reason the client can show. */
	public record Refuse(String reason) implements Message {
		public static final int TYPE = 0x82;
	}

	/**
	 * The whole floor at once: {@code floor} and {@code hero} are gzip-compressed saves in the
	 * game's own Bundle format, so only the server needs to parse them.
	 */
	public record Snapshot(int depth, long timeMs, byte[] floor, byte[] hero) implements Message {
		public static final int TYPE = 0x83;
	}

	/** State changes since the last message, one per changed entity. */
	public record Delta(List<Change> changes) implements Message {
		public static final int TYPE = 0x84;
		/** Moved to a cell: payload is zigzag x then zigzag y. */
		public static final int KIND_MOVE = 1;
		/** New hit points: payload is zigzag hp. */
		public static final int KIND_HP = 2;
		/** New status byte: payload is one u8. */
		public static final int KIND_STATE = 3;
		/** Status bit on a hero: an enemy is in their line of sight or after them. */
		public static final int STATE_FIGHTING = 1;
		/** Gone from the floor: payload is empty. */
		public static final int KIND_REMOVE = 4;
		/**
		 * Arrived on the floor: payload is the actor itself, a gzip-compressed save in the game's
		 * Bundle format. Covers a creature spawned mid-fight and every hero but the receiver's own.
		 */
		public static final int KIND_ADD = 5;
		/**
		 * On a hero: the enemy they face began a turn. Payload is two u8, how long it lasts and how much of
		 * that is left, in steps of 20 ms. Two zeros mean that no enemy is awake.
		 */
		public static final int KIND_FOE_TURN = 6;
		/**
		 * The items lying on a cell: {@code entityId} is the cell, x + y * width. The payload is the
		 * heap as a gzip-compressed Bundle, or empty when nothing lies there any more.
		 */
		public static final int KIND_HEAP = 7;
		/**
		 * Something about a creature besides its place and hit points is new: what it is up to, its
		 * effects, its armour. The payload is the whole creature again, as for {@link #KIND_ADD}.
		 */
		public static final int KIND_CHANGED = 8;

		/**
		 * A creature or hero who takes part in a fight began a turn. The payload is the same as for
		 * {@link #KIND_FOE_TURN}, and never zeros.
		 */
		public static final int KIND_TURN = 9;

		/** This creature or hero dealt damage with an attack: zigzag how much, never less than 1. */
		public static final int KIND_HIT = 10;

		/** This creature or hero did something: see {@link Deltas.Act}. */
		public static final int KIND_ACT = 11;

		public record Change(int entityId, int kind, byte[] payload) {}
	}

	/** One visible effect: a swing, hit, bolt, sound or text line. */
	public record Event(GameEvent event) implements Message {
		public static final int TYPE = 0x85;
	}

	/**
	 * A question the rules need this player to answer. What {@link Choose#choice()} means depends on
	 * {@code kind}. {@code usable} lists the choices that may be picked, by the same numbers.
	 */
	public record Question(int questionId, int kind, String prompt, List<String> choices, List<Integer> usable, long timeoutMs) implements Message {
		public static final int TYPE = 0x86;
		/** Pick a cell: the choice is x + y * width. {@code choices} and {@code usable} are empty. */
		public static final int KIND_CELL = 1;
		/** Pick an item: the choice is an item id out of {@code usable}. */
		public static final int KIND_ITEM = 2;
		/** Press a button: {@code prompt} is the window's text and the choice an index in {@code choices}. */
		public static final int KIND_BUTTON = 3;
	}

	/** A {@link Question} is over without this player's answer, because time ran out or the rules moved on. */
	public record Result(int questionId, int choice) implements Message {
		public static final int TYPE = 0x87;
	}

	/**
	 * Who is in the party right now, on whichever floor. Sent again when anything in it changes, but not
	 * more than a few times a second. The first one tells a joiner that they have been let into the lobby.
	 * {@code waiting} means that nobody is in the dungeon: everyone in the lobby goes down together, when the
	 * first of {@code members} starts the game. They are in the order they came.
	 */
	public record Party(boolean waiting, List<Member> members) implements Message {
		public static final int TYPE = 0x88;

		/** Who is still in the lobby has no hero and depth 0. {@code armorTier} is what their portrait wears. {@code expMax} is what the next level takes. {@code op} is the host, or an operator of the server. */
		public record Member(int playerId, int heroId, String name, String heroClass, int armorTier, int hp, int hpMax, int level, int exp, int expMax,
				int depth, boolean alive, boolean afk, boolean ready, boolean op) {}
	}

	/** The answer to a {@link Look}, after which the server closes the connection. */
	public record Games(List<Game> games) implements Message {
		public static final int TYPE = 0x90;

		/** One game at the address that was asked. {@code locked} means that it wants a password. */
		public record Game(String name, int port, int players, int most, boolean locked) {}
	}

	/** Respawn countdown in milliseconds; 0 means the timer is off. */
	public record Respawn(long timerMs) implements Message {
		public static final int TYPE = 0x89;
	}

	/**
	 * The run is won, for everyone: {@code name} took the Amulet's ending, or carried it to the surface.
	 * The dungeon stands still, and the next run starts after {@code nextMs}.
	 * {@code stats} are the statistics of the run as the game saves them, for each player's own rankings.
	 */
	public record Ended(String name, boolean surface, long nextMs, byte[] stats) implements Message {
		public static final int TYPE = 0x8F;
	}

	/** Server time and the echoed {@link Ping#clientTime()}, for latency. */
	public record Pong(long serverTime, long echo) implements Message {
		public static final int TYPE = 0x8A;
	}

	/** A chat line from one player. */
	public record ChatMessage(int playerId, String name, String text) implements Message {
		public static final int TYPE = 0x8B;
	}

	/**
	 * What the receiver's own hero carries, sent whenever it changes: a gzip-compressed Bundle with
	 * the items, quickslots, gold, keys and what the party has identified. Every item in it has a
	 * number that stays the same for as long as the item exists; {@link UseItem} refers to it.
	 */
	public record Bag(byte[] save) implements Message {
		public static final int TYPE = 0x8C;
	}

	/** The receiver's own hero apart from what they carry: level, strength, talents and buffs. */
	public record Self(byte[] save) implements Message {
		public static final int TYPE = 0x8D;
	}

	/**
	 * What changed about the floor itself: doors, grass, traps, plants, gas and fire. A
	 * gzip-compressed Bundle that holds only the changes.
	 */
	public record Floor(byte[] save) implements Message {
		public static final int TYPE = 0x8E;
	}

	// ---------------------------------------------------------------- event payloads

	/** The payload of an {@link Event}; each record names its own subtype byte. */
	public sealed interface GameEvent {
		int subtype();
	}

	/** A weapon swing at a cell, for the animation and sound. */
	public record Swing(int actorId, int x, int y) implements GameEvent {
		public static final int SUBTYPE = 1;
		@Override public int subtype() { return SUBTYPE; }
	}

	/** Damage landed: who was hit, by what, and how much. */
	public record Hit(int targetId, int sourceId, int dmg) implements GameEvent {
		public static final int SUBTYPE = 2;
		@Override public int subtype() { return SUBTYPE; }
	}

	/**
	 * A ranged effect travelling between two cells. {@code look} is one of the game's own bolt types,
	 * or, when negative, the picture of a thrown item: -1 minus its place on the item sheet.
	 */
	public record Bolt(int look, int fromX, int fromY, int toX, int toY) implements GameEvent {
		public static final int SUBTYPE = 3;
		@Override public int subtype() { return SUBTYPE; }
	}

	/** A named game sound, played at the listener. Volume and pitch are in percent of the usual. */
	public record Sound(String name, int volume, int pitch) implements GameEvent {
		public static final int SUBTYPE = 4;
		@Override public int subtype() { return SUBTYPE; }
	}

	/** A line of game text, such as the combat log. */
	public record Text(String text) implements GameEvent {
		public static final int SUBTYPE = 5;
		@Override public int subtype() { return SUBTYPE; }
	}

	/** Text that floats up from a creature, such as damage. {@code icon} is the game's own number, -1 for none. */
	public record Status(int actorId, int color, String text, int icon) implements GameEvent {
		public static final int SUBTYPE = 6;
		@Override public int subtype() { return SUBTYPE; }
	}

	/** A creature shows one of its own animations or moods, by the name the game gives it. */
	public record Pose(int actorId, String name, List<Integer> args) implements GameEvent {
		/** Not a pose: the creature looked at cells, which light up blue. The first is where they spread from. */
		public static final String CHECKED = "checked cells";
		public static final int SUBTYPE = 7;
		@Override public int subtype() { return SUBTYPE; }
	}

	/** Something is about to happen to a cell, {@code inMs} from now. */
	public record Warning(int x, int y, int inMs) implements GameEvent {
		public static final int SUBTYPE = 8;
		@Override public int subtype() { return SUBTYPE; }
	}
}