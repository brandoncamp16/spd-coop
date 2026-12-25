package spdcoop.server;

import com.shatteredpixel.shatteredpixeldungeon.Dungeon;
import com.shatteredpixel.shatteredpixeldungeon.actors.Char;
import com.shatteredpixel.shatteredpixeldungeon.actors.blobs.Blob;
import com.shatteredpixel.shatteredpixeldungeon.actors.mobs.Mob;
import com.shatteredpixel.shatteredpixeldungeon.items.Heap;
import com.shatteredpixel.shatteredpixeldungeon.levels.Level;
import com.watabou.utils.PathFinder;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import spdcoop.server.headless.Stage;

/** What a floor's rules asked to show, and the stand-ins for everything on it that a window would draw. */
public final class Stands {
	private Stands() {}

	/** Receives one named event per visual the rules requested. */
	public interface Sink {
		void record(String what);
		/** {@code who} swung at {@code cell}. */
		default void swing(Char who, int cell) {}
		/** {@code who} sent a bolt of one of the {@code MagicMissile} types to {@code cell}. */
		default void bolt(int type, Char who, int cell) {}
		/** An item with this picture flies from one cell to another. */
		default void thrown(int image, int from, int to) {}
		/** Text floats up from {@code who}; {@code icon} is -1 for none. */
		default void status(Char who, int color, String text, int icon) {}
		/** {@code who} shows an animation or mood that goes by this name in the game. */
		default void pose(Char who, String name, int[] args) {}
		default void sound(String name, float volume, float pitch) {}
		/** {@code cell} lights up blue, as when somebody searches at {@code source}. */
		default void checked(int cell, int source) {}
		/** Something hits {@code cell} in {@code delay} turns. */
		default void warning(int cell, float delay) {}
	}

	/** A {@link Sink} that collects event names in order. */
	public static final class Recording implements Sink {
		private final List<String> events = new ArrayList<>();
		@Override public void record(String what){ events.add(what); }
		/** Unmodifiable view of the recorded events. */
		public List<String> events(){ return Collections.unmodifiableList(events); }
		/** How many times {@code what} was recorded. */
		public int count(String what){ int n=0; for(String e:events) if(e.equals(what)) n++; return n; }
		/** Drop all recorded events. */
		public void clear(){ events.clear(); }
	}

	/** Gives one creature its stand-in: an object of its own sprite class that draws nothing. */
	public static void standIn(Char c){
		if(c!=null && c.sprite==null) Stage.dress(c);
	}

	/**
	 * Give a stand-in to anything on the floor that arrived without one: a mob spawned mid-fight,
	 * an item dropped into a new heap, or a gas blob whose emitter the window would normally
	 * attach. Cheap enough to call on every beat, so the rules never see a null sprite or emitter.
	 */
	public static void standIns(Level level){
		for(Mob m:level.mobs) standIn(m);
		standIn(Dungeon.hero);
		for(Heap h:level.heaps.valueList()) if(h!=null) Stage.add(h);
		for(Blob b:level.blobs.values()){
			if(b!=null && b.emitter==null) Stage.emit(b);
		}
	}

	/** Enter a floor: make it current and resize the pathfinder to match. */
	public static void enter(Level level){
		Dungeon.level=level;
		PathFinder.setMapSize(level.width(), level.height());
	}
}
