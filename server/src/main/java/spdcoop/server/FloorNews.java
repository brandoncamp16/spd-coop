package spdcoop.server;

import com.shatteredpixel.shatteredpixeldungeon.actors.blobs.Blob;
import com.shatteredpixel.shatteredpixeldungeon.levels.Level;
import com.shatteredpixel.shatteredpixeldungeon.levels.Terrain;
import com.shatteredpixel.shatteredpixeldungeon.levels.traps.Trap;
import com.shatteredpixel.shatteredpixeldungeon.plants.Plant;
import com.shatteredpixel.shatteredpixeldungeon.tiles.CustomTilemap;
import com.watabou.utils.Bundlable;
import com.watabou.utils.Bundle;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * What changed about the floor itself: doors, grass, traps, plants, gas, decoration. The host keeps
 * one of these per floor and asks it on every beat; a player's window reads what it wrote. Both ends
 * are here so that they cannot disagree on a key.
 */
public final class FloorNews {
	private static final String CELLS = "cells", TERRAIN = "terrain", MAPPED = "mapped", TRAPS = "traps", NO_TRAPS = "no_traps",
			PLANTS = "plants", NO_PLANTS = "no_plants", GAS = "gas", LOCKED = "locked", TILES = "tiles", WALLS = "walls";

	/** What a window has to draw again. */
	public record Changes(Map<Integer, Integer> terrainBefore, Set<Integer> cells, List<CustomTilemap> newTiles,
			List<CustomTilemap> newWalls, List<CustomTilemap> gone, boolean lockChanged) {}

	private int[] map;
	private boolean[] mapped;
	private boolean locked;
	private Map<Integer, Object> traps, plants;
	private Map<Class<? extends Blob>, int[]> gas;
	private List<CustomTilemap> tiles, walls;

	/** The changes since the last call, or null when there are none. The first call only looks. */
	byte[] changes(Level l) {
		if (map == null) {
			look(l);
			return null;
		}
		Bundle b = new Bundle();
		boolean any = false;
		if (!Arrays.equals(map, l.map)) {
			int[] cells = differing(l.length(), i -> map[i] != l.map[i]);
			b.put(CELLS, cells);
			b.put(TERRAIN, Arrays.stream(cells).map(i -> l.map[i]).toArray());
			any = true;
		}
		if (!Arrays.equals(mapped, l.mapped)) {
			b.put(MAPPED, differing(l.length(), i -> l.mapped[i] && !mapped[i]));
			any = true;
		}
		any |= things(b, TRAPS, NO_TRAPS, traps, traps(l), l.traps::get);
		any |= things(b, PLANTS, NO_PLANTS, plants, plants(l), l.plants::get);
		List<Blob> changed = new ArrayList<>();
		for (Blob x : l.blobs.values()) if (!Arrays.equals(gas.getOrDefault(x.getClass(), NONE), amounts(x))) changed.add(x);
		if (!changed.isEmpty()) {
			b.put(GAS, changed);
			any = true;
		}
		if (locked != l.locked) {
			b.put(LOCKED, l.locked);
			any = true;
		}
		if (!same(tiles, l.customTiles)) {
			b.put(TILES, l.customTiles);
			any = true;
		}
		if (!same(walls, l.customWalls)) {
			b.put(WALLS, l.customWalls);
			any = true;
		}
		if (!any) return null;
		look(l);
		return Saves.bytes(b);
	}

	/** Everything about the floor as it is now, for a window that has just arrived. */
	byte[] full(Level l) {
		// The first player on a floor arrives before the first beat: what changes in that beat is news to them.
		if (map == null) look(l);
		Bundle b = new Bundle();
		b.put(CELLS, differing(l.length(), i -> true));
		b.put(TERRAIN, l.map.clone());
		b.put(MAPPED, differing(l.length(), i -> l.mapped[i]));
		b.put(TRAPS, new ArrayList<>(l.traps.valueList()));
		b.put(NO_TRAPS, new int[0]);
		b.put(PLANTS, new ArrayList<>(l.plants.valueList()));
		b.put(NO_PLANTS, new int[0]);
		b.put(GAS, new ArrayList<>(l.blobs.values()));
		b.put(LOCKED, l.locked);
		b.put(TILES, l.customTiles);
		b.put(WALLS, l.customWalls);
		return Saves.bytes(b);
	}

	private void look(Level l) {
		map = l.map.clone();
		mapped = l.mapped.clone();
		locked = l.locked;
		traps = traps(l);
		plants = plants(l);
		gas = new HashMap<>();
		for (Blob x : l.blobs.values()) gas.put(x.getClass(), amounts(x).clone());
		tiles = new ArrayList<>(l.customTiles);
		walls = new ArrayList<>(l.customWalls);
	}

	private static final int[] NONE = {};

	private static int[] amounts(Blob b) { return b.cur == null || b.volume <= 0 ? NONE : b.cur; }

	private static Map<Integer, Object> traps(Level l) {
		Map<Integer, Object> out = new HashMap<>();
		for (Trap t : l.traps.valueList()) out.put(t.pos, List.of(t.getClass(), t.visible, t.active));
		return out;
	}

	private static Map<Integer, Object> plants(Level l) {
		Map<Integer, Object> out = new HashMap<>();
		for (Plant p : l.plants.valueList()) out.put(p.pos, p.getClass());
		return out;
	}

	private static boolean things(Bundle b, String here, String gone, Map<Integer, Object> was, Map<Integer, Object> is,
			java.util.function.IntFunction<? extends Bundlable> at) {
		if (was.equals(is)) return false;
		List<Bundlable> now = new ArrayList<>();
		is.forEach((cell, look) -> { if (!look.equals(was.get(cell))) now.add(at.apply(cell)); });
		b.put(here, now);
		b.put(gone, was.keySet().stream().filter(c -> !is.containsKey(c)).mapToInt(c -> c).toArray());
		return true;
	}

	private static int[] differing(int n, java.util.function.IntPredicate differs) {
		return java.util.stream.IntStream.range(0, n).filter(differs).toArray();
	}

	private static boolean same(List<CustomTilemap> a, Collection<CustomTilemap> b) {
		if (a.size() != b.size()) return false;
		int i = 0;
		for (CustomTilemap t : b) if (a.get(i++) != t) return false;
		return true;
	}

	// ---- the player's side ----

	/** Makes {@code l}, the current floor, what the host says it is now. Draws nothing. */
	public static Changes read(byte[] data, Level l) throws IOException {
		Bundle b = Saves.read(data);
		Changes c = new Changes(new LinkedHashMap<>(), new HashSet<>(), new ArrayList<>(), new ArrayList<>(), new ArrayList<>(), b.contains(LOCKED));
		if (b.contains(CELLS)) {
			int[] cells = b.getIntArray(CELLS), terrain = b.getIntArray(TERRAIN);
			for (int i = 0; i < cells.length; i++) {
				if (terrain[i] < 0 || terrain[i] >= Terrain.flags.length) throw new IOException("unknown terrain");
				// Setting a cell again is not harmless: the edge of the map is solid whatever is drawn there.
				if (l.map[cell(cells[i], l)] == terrain[i]) continue;
				c.terrainBefore.put(cells[i], l.map[cells[i]]);
				Level.set(cells[i], terrain[i], l);
				edge(cells[i], l);
			}
			c.cells.addAll(c.terrainBefore.keySet());
		}
		if (b.contains(MAPPED)) {
			for (int i : b.getIntArray(MAPPED)) {
				l.mapped[cell(i, l)] = true;
				c.cells.add(i);
			}
		}
		if (b.contains(TRAPS)) {
			for (int i : b.getIntArray(NO_TRAPS)) {
				l.traps.remove(cell(i, l));
				c.cells.add(i);
			}
			for (Bundlable x : b.getCollection(TRAPS)) {
				Trap t = (Trap) x;
				l.traps.put(cell(t.pos, l), t);
				c.cells.add(t.pos);
			}
		}
		if (b.contains(PLANTS)) {
			for (int i : b.getIntArray(NO_PLANTS)) {
				l.plants.remove(cell(i, l));
				c.cells.add(i);
			}
			for (Bundlable x : b.getCollection(PLANTS)) {
				Plant p = (Plant) x;
				l.plants.put(cell(p.pos, l), p);
				c.cells.add(p.pos);
			}
		}
		if (b.contains(GAS)) {
			// An actor read here must not push aside one that has its number.
			Globals.apart(() -> { for (Bundlable x : b.getCollection(GAS)) gas((Blob) x, l); });
		}
		if (b.contains(LOCKED)) l.locked = b.getBoolean(LOCKED);
		if (b.contains(TILES)) decoration(b.getCollection(TILES), l.customTiles, c.newTiles, c.gone);
		if (b.contains(WALLS)) decoration(b.getCollection(WALLS), l.customWalls, c.newWalls, c.gone);
		return c;
	}

	/** A boss may rebuild a floor up to its very edge, where nobody can go or look whatever is drawn there. */
	private static void edge(int cell, Level l) {
		int x = cell % l.width(), y = cell / l.width();
		if (x > 0 && y > 0 && x < l.width() - 1 && y < l.height() - 1) return;
		l.passable[cell] = l.avoid[cell] = false;
		l.solid[cell] = l.losBlocking[cell] = true;
	}

	/** The gas a window knows keeps its emitter, so that the clouds do not blink. */
	private static void gas(Blob fresh, Level l) {
		Blob old = l.blobs.get(fresh.getClass());
		int[] amounts = fresh.volume > 0 && fresh.cur.length == l.length() ? fresh.cur : new int[l.length()];
		if (old == null) l.blobs.put(fresh.getClass(), old = fresh);
		int[] before = old.cur == null || old == fresh ? new int[l.length()] : old.cur;
		int volume = 0;
		for (int a : amounts) volume += a;
		old.cur = amounts;
		old.volume = volume;
		old.area.setEmpty();
		for (int i = 0; i < amounts.length; i++) {
			if (amounts[i] > 0) old.area.union(i % l.width(), i / l.width());
			// Some of them change what a cell is like: a web blocks the way.
			if ((amounts[i] > 0) != (before[i] > 0)) l.updateCellFlags(i);
		}
	}

	private static void decoration(Collection<Bundlable> now, Collection<CustomTilemap> have, List<CustomTilemap> fresh, List<CustomTilemap> gone) {
		List<CustomTilemap> before = new ArrayList<>(have);
		have.clear();
		for (Bundlable x : now) {
			CustomTilemap t = (CustomTilemap) x, same = null;
			for (CustomTilemap o : before) if (o.getClass() == t.getClass() && o.tileX == t.tileX && o.tileY == t.tileY) same = o;
			if (same == null) fresh.add(t);
			else before.remove(same);
			have.add(same == null ? t : same);
		}
		gone.addAll(before);
	}

	private static int cell(int cell, Level l) throws IOException {
		if (cell < 0 || cell >= l.length()) throw new IOException("bad cell");
		return cell;
	}
}
