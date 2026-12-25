package spdcoop.server;

import com.shatteredpixel.shatteredpixeldungeon.Dungeon;
import com.shatteredpixel.shatteredpixeldungeon.QuickSlot;
import com.shatteredpixel.shatteredpixeldungeon.Statistics;
import com.shatteredpixel.shatteredpixeldungeon.actors.Actor;
import com.shatteredpixel.shatteredpixeldungeon.actors.Char;
import com.shatteredpixel.shatteredpixeldungeon.actors.hero.Hero;
import com.shatteredpixel.shatteredpixeldungeon.actors.mobs.npcs.Blacksmith;
import com.shatteredpixel.shatteredpixeldungeon.items.Heap;
import com.shatteredpixel.shatteredpixeldungeon.items.potions.Potion;
import com.shatteredpixel.shatteredpixeldungeon.items.rings.Ring;
import com.shatteredpixel.shatteredpixeldungeon.items.scrolls.Scroll;
import com.shatteredpixel.shatteredpixeldungeon.levels.Level;
import com.watabou.utils.Bundle;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;

/**
 * The saves a {@code Snapshot} and an "added" change carry, in the game's own Bundle format.
 * Writing and reading live side by side so that the two ends cannot disagree on a key.
 *
 * <p>Reading an actor keeps its id only while no other actor holds that id, so the reader has to
 * start from an empty actor list; {@link #load} sees to that.
 */
public final class Saves {
	private static final String SEED = "seed", AMULET = "spdcoop_amulet", BRANCH = "branch", LEVEL = "level", HEAP = "heap";
	/** The creature key, which {@code Carried} reads too, and the fields its bundle leaves out. */
	static final String ACTOR = "actor", FIELDS = "spdcoop_fields";
	/** Ids the reader hands to actors of its own, far above any the server will reach. */
	private static final int LOCAL_IDS = 1_000_000_000;

	private Saves() {}

	/** The floor, with the seed and labels that decide what unidentified items look like. */
	public static byte[] floor(Level level) {
		Bundle b = new Bundle();
		b.put(SEED, Dungeon.seed);
		b.put(BRANCH, Dungeon.branch);
		b.put(LEVEL, level);
		b.put(AMULET, Statistics.amuletObtained);
		Blacksmith.Quest.storeInBundle(b); // the mine is drawn by the kind of quest: without it, crystals and boulders cannot be seen
		Scroll.save(b);
		Potion.save(b);
		Ring.save(b);
		return bytes(b);
	}

	public static byte[] actor(Char c) {
		Bundle b = new Bundle();
		b.put(ACTOR, c);
		return bytes(b);
	}

	/** Everything about a creature, as {@link Carried#merge} reads it. */
	public static byte[] whole(Char c) { return actor(c, Carried.fields(c)); }

	/** The same, plus fields the actor bundle itself leaves out. */
	static byte[] actor(Char c, int[] fields) {
		Bundle b = new Bundle();
		b.put(ACTOR, c);
		b.put(FIELDS, fields);
		return bytes(b);
	}

	/**
	 * Replaces the current run with the one saved here: floor, own hero and actor list. The hero
	 * keeps the position it was saved with.
	 */
	public static void load(int depth, byte[] floor, byte[] hero) throws IOException {
		Bundle b = read(floor);
		Dungeon.seed = b.getLong(SEED);
		Dungeon.init();
		Statistics.amuletObtained = b.getBoolean(AMULET); // the way is up from then on
		Dungeon.depth = depth;
		Dungeon.branch = b.getInt(BRANCH);
		Blacksmith.Quest.restoreFromBundle(b);
		Scroll.restore(b);
		Potion.restore(b);
		Ring.restore(b);
		Actor.clear();
		// Before anything is read: an effect that is not in the save gets a new id, which must not be
		// one that the saved creatures already use for each other.
		Bundle ids = new Bundle();
		Actor.storeNextID(ids);
		String key = ids.getKeys().get(0);
		ids.put(key, LOCAL_IDS);
		Actor.restoreNextID(ids);
		Dungeon.hero = null;
		Dungeon.level = null;
		Dungeon.quickslot.reset();
		// A hero's items put themselves in the quickslots they were saved in, which is right for this one.
		Hero own = (Hero) read(hero).get(ACTOR);
		Level level = (Level) b.get(LEVEL);
		if (own == null || level == null) throw new IOException("the save holds no hero or no floor");
		Dungeon.hero = own;
		Stands.enter(level);
		Actor.init();
	}

	/**
	 * Reads one actor. The caller puts it on the floor. Another player's hero arrives this way, and
	 * its items must not end up in this player's quickslots.
	 */
	public static Char readActor(byte[] data) throws IOException {
		QuickSlot own = Dungeon.quickslot;
		Dungeon.quickslot = new QuickSlot();
		try {
			return (Char) read(data).get(ACTOR);
		} finally {
			Dungeon.quickslot = own;
		}
	}

	/** The items lying on one cell. */
	static byte[] heap(Heap heap) {
		Bundle b = new Bundle();
		b.put(HEAP, heap);
		return bytes(b);
	}

	public static Heap readHeap(byte[] data) throws IOException {
		if (!(read(data).get(HEAP) instanceof Heap heap)) throw new IOException("the save holds no items");
		return heap;
	}

	public static byte[] bytes(Bundle b) {
		ByteArrayOutputStream out = new ByteArrayOutputStream();
		if (!Bundle.write(b, out)) throw new IllegalStateException("the game could not write a save");
		return out.toByteArray();
	}

	public static Bundle read(byte[] data) throws IOException {
		return Bundle.read(new ByteArrayInputStream(data));
	}
}
