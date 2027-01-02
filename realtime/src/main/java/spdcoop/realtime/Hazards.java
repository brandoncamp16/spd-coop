package spdcoop.realtime;

import com.shatteredpixel.shatteredpixeldungeon.Dungeon;
import com.shatteredpixel.shatteredpixeldungeon.actors.blobs.Blizzard;
import com.shatteredpixel.shatteredpixeldungeon.actors.blobs.Blob;
import com.shatteredpixel.shatteredpixeldungeon.actors.blobs.ConfusionGas;
import com.shatteredpixel.shatteredpixeldungeon.actors.blobs.CorrosiveGas;
import com.shatteredpixel.shatteredpixeldungeon.actors.blobs.Electricity;
import com.shatteredpixel.shatteredpixeldungeon.actors.blobs.Fire;
import com.shatteredpixel.shatteredpixeldungeon.actors.blobs.Freezing;
import com.shatteredpixel.shatteredpixeldungeon.actors.blobs.Inferno;
import com.shatteredpixel.shatteredpixeldungeon.actors.blobs.ParalyticGas;
import com.shatteredpixel.shatteredpixeldungeon.actors.blobs.StenchGas;
import com.shatteredpixel.shatteredpixeldungeon.actors.blobs.ToxicGas;
import com.shatteredpixel.shatteredpixeldungeon.actors.buffs.Buff;
import com.shatteredpixel.shatteredpixeldungeon.actors.buffs.Burning;
import com.shatteredpixel.shatteredpixeldungeon.actors.buffs.Ooze;
import com.shatteredpixel.shatteredpixeldungeon.actors.hero.Hero;
import com.shatteredpixel.shatteredpixeldungeon.actors.mobs.Mob;
import com.shatteredpixel.shatteredpixeldungeon.actors.mobs.npcs.VaultLaser;
import com.shatteredpixel.shatteredpixeldungeon.actors.mobs.npcs.VaultSentry;
import com.shatteredpixel.shatteredpixeldungeon.levels.RegularLevel;
import com.shatteredpixel.shatteredpixeldungeon.levels.Terrain;
import com.shatteredpixel.shatteredpixeldungeon.levels.VaultLevel;
import com.shatteredpixel.shatteredpixeldungeon.levels.rooms.Room;
import com.shatteredpixel.shatteredpixeldungeon.levels.rooms.secret.SecretChestChasmRoom;
import com.shatteredpixel.shatteredpixeldungeon.levels.rooms.special.TrapsRoom;
import com.shatteredpixel.shatteredpixeldungeon.levels.traps.Trap;
import com.watabou.utils.Point;
import java.util.List;

/**
 * What is no enemy, and yet goes by turns. A hero who explores is several tiles further before a turn is over, and would be past it.
 * So a step takes a turn there, as in a fight.
 */
final class Hazards {
	/** These do something to whoever stands in them, once a turn. */
	private static final List<Class<? extends Blob>> CLOUDS = List.of(ToxicGas.class, CorrosiveGas.class, ParalyticGas.class, ConfusionGas.class, StenchGas.class,
			Inferno.class, Blizzard.class, Fire.class, Freezing.class, Electricity.class);
	/** These are washed off by water, which would be reached too soon. */
	private static final List<Class<? extends Buff>> EFFECTS = List.of(Burning.class, Ooze.class);

	private Hazards() {}

	static boolean near(Hero h) {
		if (((RtHero) h).spdcoop$afk() || h.pos < 0) return false;
		for (Class<? extends Buff> k : EFFECTS) if (h.buff(k) != null) return true;
		return inCloud(h) || inVaultRoom(h) || inPitRoom(h);
	}

	/** Who is immune is slowed down too, or the turns that it lasts would take them much further through it than in the original. */
	private static boolean inCloud(Hero h) {
		for (Class<? extends Blob> k : CLOUDS) {
			Blob b = Dungeon.level.blobs.get(k);
			if (b != null && b.volume > 0 && b.cur != null && b.cur[h.pos] > 0) return true;
		}
		return false;
	}

	/** Whether the hero is in one of the two rooms with chests beyond a pit, which a potion of levitation is meant for. Anywhere else it slows nobody down. */
	private static boolean inPitRoom(Hero h) {
		if (!(Dungeon.level instanceof RegularLevel l)) return false;
		Room room = l.room(h.pos);
		if (room instanceof SecretChestChasmRoom) return true;
		if (!(room instanceof TrapsRoom)) return false; // most of these have traps instead of a pit
		for (Point p : room.getPoints()) if (l.map[l.pointToCell(p)] == Terrain.CHASM) return true;
		return false;
	}

	/** Whether the hero is in a room of the Imp's vault with sentries that scan, lasers or flame traps. */
	private static boolean inVaultRoom(Hero h) {
		if (!(Dungeon.level instanceof RegularLevel l)) return false;
		Room room = null;
		for (Mob m : l.mobs) {
			if (!(m instanceof VaultSentry || m instanceof VaultLaser)) continue;
			if (room == null && (room = l.room(h.pos)) == null) return false;
			if (room.inside(l.cellToPoint(m.pos))) return true;
		}
		for (Trap t : l.traps.valueList()) {
			if (!(t instanceof VaultLevel.VaultFlameTrap)) continue;
			if (room == null && (room = l.room(h.pos)) == null) return false;
			if (room.inside(l.cellToPoint(t.pos))) return true;
		}
		return false;
	}
}
