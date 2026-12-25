package spdcoop.realtime;

import com.badlogic.gdx.Input;
import com.shatteredpixel.shatteredpixeldungeon.Dungeon;
import com.shatteredpixel.shatteredpixeldungeon.SPDAction;
import com.shatteredpixel.shatteredpixeldungeon.actors.Actor;
import com.shatteredpixel.shatteredpixeldungeon.actors.Char;
import com.shatteredpixel.shatteredpixeldungeon.actors.hero.Hero;
import com.shatteredpixel.shatteredpixeldungeon.items.Item;
import com.shatteredpixel.shatteredpixeldungeon.items.bombs.Bomb;
import com.shatteredpixel.shatteredpixeldungeon.items.potions.Potion;
import com.shatteredpixel.shatteredpixeldungeon.items.wands.Wand;
import com.shatteredpixel.shatteredpixeldungeon.items.weapon.SpiritBow;
import com.shatteredpixel.shatteredpixeldungeon.items.weapon.melee.MagesStaff;
import com.shatteredpixel.shatteredpixeldungeon.items.weapon.missiles.MissileWeapon;
import com.shatteredpixel.shatteredpixeldungeon.scenes.GameScene;
import com.shatteredpixel.shatteredpixeldungeon.utils.GLog;
import com.watabou.input.GameAction;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import spdcoop.api.Feel;
import spdcoop.realtime.mixin.StaffAccess;

/**
 * One button for everything that is thrown or shot, in a quickslot or not. The first press takes the item in
 * hand and locks on to an enemy, the next one throws. Pressed again quickly, weapons go on flying at the
 * same enemy or spot. Potions are on offer only once they are known, and only those that the game itself throws.
 */
public final class Ranged {
	/** In the game's own list of keys, B to begin with. */
	public static final GameAction ACTION = new Key();
	public static final int DEFAULT_KEY = Input.Keys.B;
	/** Longest time between two presses that belong together, and how long an item may take until it asks where to, in seconds. */
	private static final float SPAM = 1, AIM_WAITS = 2;

	/** Bombs and potions are only taken when the player has chosen them. */
	private static final int NEVER = 4;

	/** The item in hand, or on its way there. */
	private static Item using;
	private static boolean waiting, aims;
	private static float left, since = SPAM;
	/** Fire as soon as it can be aimed, and at the same place as the last time. */
	private static boolean soon, again;
	/** Nothing but quick presses since the last shot, which went at an enemy, or else at a cell. */
	private static boolean burst, shot;
	private static Char shotAt, firingAt;
	private static int shotCell = -1;
	/** The player's choice was there to be used in this game. Once it has run out, only other weapons take its place. */
	private static String had = "";

	private Ranged() {}

	private static final class Key extends GameAction {
		Key() { super("spdcoop_ranged"); }
	}

	/** Puts the action in the game's list, after the game's own. */
	static void register() {
		GameAction first = SPDAction.NONE; // makes the game add its own before ours
		if (first == ACTION) throw new AssertionError();
	}

	/** Another floor: nothing is in hand any more. */
	public static void forget() {
		using = null;
		waiting = aims = soon = again = burst = shot = false;
		shotAt = null;
		shotCell = -1;
	}

	public static void newGame() { had = ""; }

	// ---- which item

	/** Everything the hero carries that can be thrown or shot, as far as the player knows: the bow first and potions last. */
	public static List<Item> known(Hero h) {
		List<Item> items = new ArrayList<>();
		for (Item i : h.belongings) if (kind(h, i) >= 0) items.add(i);
		items.sort(Comparator.comparingInt(i -> kind(h, i)));
		return items;
	}

	private static int kind(Hero h, Item i) {
		if (h.belongings.lostInventory() && !i.keptThroughLostInventory()) return -1;
		if (i instanceof SpiritBow) return 0;
		if (i instanceof MissileWeapon) return 1;
		if (i instanceof MagesStaff) return wand(i) == null ? -1 : 2;
		if (i instanceof Wand) return 3;
		if (i instanceof Bomb) return 4;
		return i instanceof Potion p && p.isKnown() && Item.AC_THROW.equals(p.defaultAction()) ? 5 : -1;
	}

	private static Wand wand(Item i) { return i instanceof MagesStaff s ? ((StaffAccess) s).spdcoop$wand() : i instanceof Wand w ? w : null; }

	/** Thrown or shot again and again. Not a wand: its charges are too few to spend by accident. */
	private static boolean steady(Item i) { return i instanceof MissileWeapon || i instanceof SpiritBow; }

	/** A wand that the player knows to have no charge left. */
	public static boolean empty(Item i) {
		Wand w = wand(i);
		return w != null && w.curChargeKnown && w.curCharges <= 0;
	}

	/**
	 * What the button takes. When the player's choice has run out that is another thrown weapon or the bow,
	 * and never something that is better saved. Null if there is nothing.
	 */
	public static Item next(Hero h) {
		String name = Settings.ranged();
		boolean ranOut = !name.isEmpty() && name.equals(had);
		Item other = null;
		int least = Integer.MAX_VALUE;
		for (Item i : h.belongings) { // the box on the screen asks every frame, so without making lists
			int kind = kind(h, i);
			if (kind < 0) continue;
			if (i.getClass().getName().equals(name)) {
				had = name;
				return i;
			}
			int rank = !ranOut ? kind : kind == 1 ? 0 : kind == 0 ? 1 : NEVER; // thrown weapons before the bow
			if (rank >= NEVER || rank >= least) continue;
			other = i;
			least = rank;
		}
		return other;
	}

	public static void choose(Item item) { Settings.ranged(item.getClass().getName()); }

	// ---- throwing it

	/** The button was tapped: takes the item in hand now, or as soon as the hero is free. */
	public static void press() {
		since = 0;
		Hero h = Dungeon.hero;
		if (h == null || !h.isAlive()) return;
		Item item = next(h);
		if (item != null) {
			take(item);
			return;
		}
		GLog.w(known(h).isEmpty() ? "You have nothing to throw or shoot." : "Nothing left of that. Hold the button to choose something else.");
		Feel.refused.run();
	}

	/** Aims this item, and no other. */
	public static void take(Item item) {
		if (!empty(item)) {
			begin(item, false);
			return;
		}
		GLog.w("No charge left.");
		Feel.refused.run();
	}

	/** The button went down while a throw may be going on. False if none is. */
	public static boolean pressAgain() {
		boolean quick = since < SPAM;
		since = 0;
		if (aims()) {
			fire();
			return true;
		}
		if (waiting) return soon = true;
		Hero h = Dungeon.hero;
		if (!quick || !burst || h == null || !h.isAlive()) return burst = false;
		Item item = next(h);
		if (item == null || !steady(item)) return true; // still meant for the weapon that is used up
		begin(item, shotAt != null ? Lock.inSight(shotAt) : shotCell >= 0);
		return true;
	}

	private static void begin(Item item, boolean same) {
		Hero h = Dungeon.hero;
		using = item;
		// News from the host may have put a fresh copy in its place while the wheel was open.
		if (!h.belongings.contains(item)) for (Item i : known(h)) if (i.getClass() == item.getClass()) using = i;
		waiting = true;
		left = AIM_WAITS;
		soon = again = same;
		if (h.ready || RealTime.replica != null) start(); // the host waits by itself
		else if (RealTime.active()) QuickKeys.key(QuickKeys.RANGED, true);
		else waiting = false;
	}

	/** The hero is free now. */
	public static void start() {
		Hero h = Dungeon.hero;
		if (!waiting || h == null || !h.isAlive() || !h.belongings.contains(using)) {
			waiting = false;
			return;
		}
		left = AIM_WAITS;
		GameScene.cancel();
		using.execute(h);
	}

	/** An item from this button waits for the player to say where to. */
	public static boolean aims() { return aims && Lock.asks(); }
	/** What is being aimed, or null. */
	static Item inHand() { return aims() ? using : null; }

	/** Healing darts and wards are not for enemies. */
	public static boolean locksOn() { return !aims() || using.usesTargeting || using instanceof Potion; }

	/** Called every frame. */
	public static void frame(float elapsed) {
		since += elapsed;
		boolean asks = Lock.asks();
		if (waiting && asks) {
			waiting = false;
			aims = true;
			shot = false;
			if (soon) fire();
			soon = again = false;
		} else if (waiting) {
			if ((left -= elapsed) <= 0) waiting = soon = again = false;
		} else if (aims && !asks) {
			aims = false;
			if (!shot) burst = false; // called off
		}
	}

	/** Throws at the enemy that is locked on. With nobody to hit the player has to point at a cell. */
	private static void fire() {
		if (again && shotAt == null) {
			GameScene.handleCell(shotCell);
			return;
		}
		Char c = again && Lock.inSight(shotAt) ? shotAt : Lock.target();
		if (c == null) return;
		int cell = Lock.cell(c, using);
		if (cell < 0) Feel.refused.run(); // something will stop it
		firingAt = c; // the cell may be beside them
		GameScene.handleCell(cell >= 0 ? cell : c.pos);
		firingAt = null;
	}

	/** Something is about to be done to this cell. Remembers where to throw again. */
	public static void shot(int cell) {
		if (!aims()) return;
		shot = true;
		burst = steady(using);
		Char there = firingAt != null ? firingAt : Actor.findChar(cell);
		shotAt = Lock.inSight(there) ? there : null;
		shotCell = shotAt == null ? cell : -1;
	}
}
