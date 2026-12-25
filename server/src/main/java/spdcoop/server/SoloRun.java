package spdcoop.server;

import com.shatteredpixel.shatteredpixeldungeon.Dungeon;
import com.shatteredpixel.shatteredpixeldungeon.GamesInProgress;
import com.shatteredpixel.shatteredpixeldungeon.QuickSlot;
import com.shatteredpixel.shatteredpixeldungeon.actors.hero.HeroClass;
import com.watabou.noosa.Game;
import com.watabou.utils.Bundle;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;

/**
 * A run that somebody played alone, in one of the game's own slots, and that others now join. The slot stays up to date,
 * so that its player can go on alone afterwards. What it has no room for, the other heroes, is in the usual {@link RunSave}
 * beside it, and they are there again the next time that others join.
 */
public final class SoloRun {
	private static final String HERO = "hero", LEVEL = "level", FLOOR = "floor", GOLD = "gold", ENERGY = "energy", DEPTH = "depth", BRANCH = "branch", PLAYED = "last_played";
	private static final Pattern FILE = Pattern.compile("depth(\\d+)(?:-branch(\\d+))?\\.dat");

	private final Path folder;
	private final String name, owner;
	/** Somebody has been in the dungeon. Until then the slot is still the player's own to write. */
	private boolean begun;

	/** {@code folder} is that of the slot, and the hero in it belongs to the player of this name and {@link GameServer#fingerprint}. */
	public SoloRun(Path folder, String name, String owner) {
		this.folder = folder;
		this.name = name;
		this.owner = owner;
	}

	void begin() { begun = true; }
	boolean begun() { return begun; }

	/** Makes it the current run. {@code others} is the file with those who played along before, if there is one. */
	void read(Path others, Stands.Sink sink, List<Room> rooms, List<Seat> seats) throws IOException {
		try {
			Bundle game = Saves.read(Files.readAllBytes(folder.resolve(file(GamesInProgress.gameFile(1)))));
			RunSave.shared(game);
			Bundle b = new Bundle();
			Dungeon.quickslot.storePlaceholders(b);
			Dungeon.quickslot = new QuickSlot();
			Dungeon.hero = null;
			Dungeon.gold = Dungeon.energy = 0;
			b.put(Saves.ACTOR, game.getBundle(HERO));
			b.put(GOLD, game.getInt(GOLD));
			b.put(ENERGY, game.getInt(ENERGY));
			for (Path p : floors()) {
				Matcher m = FILE.matcher(p.getFileName().toString());
				if (!m.matches()) continue;
				Bundle floor = new Bundle();
				floor.put(FLOOR, Saves.read(Files.readAllBytes(p)).getBundle(LEVEL));
				rooms.add(Room.restore(Integer.parseInt(m.group(1)), m.group(2) == null ? 0 : Integer.parseInt(m.group(2)), 0, Saves.bytes(floor), sink));
			}
			var hero = Room.unpack(b);
			Seat own = new Seat(name, HeroClass.valueOf(hero.heroClass.name()), hero);
			own.depth = game.getInt(DEPTH);
			own.branch = game.getInt(BRANCH);
			own.owner = owner;
			seats.add(own);
			for (Seat s : RunSave.seats(others, Dungeon.seed)) if (!Seat.key(s.name).equals(Seat.key(name))) seats.add(s);
		} catch (RuntimeException e) {
			throw new IOException("The saved game is damaged", e);
		}
	}

	/** Brings the slot up to date. As in the game itself, a hero who has fallen is not saved. */
	void write(List<Room> rooms, List<Seat> seats) throws IOException {
		Seat own = null;
		for (Seat s : seats) if (Seat.key(s.name).equals(Seat.key(name)) && s.owner.equals(owner)) own = s;
		if (own == null || !own.hero.isAlive()) return;
		Bundle game = RunSave.shared(), b = new Bundle();
		Room.pack(own.hero, RunSave.at(rooms, own.hero), b);
		QuickSlot slots = new QuickSlot();
		slots.restorePlaceholders(b);
		slots.storePlaceholders(game);
		game.put(HERO, b.getBundle(Saves.ACTOR));
		game.put(GOLD, b.getInt(GOLD));
		game.put(ENERGY, b.getInt(ENERGY));
		game.put(DEPTH, own.depth);
		game.put(BRANCH, own.branch);
		game.put(PLAYED, System.currentTimeMillis());
		Files.createDirectories(folder);
		for (Room r : rooms) {
			Bundle floor = new Bundle();
			floor.put(LEVEL, Saves.read(r.alone()).getBundle(FLOOR));
			put(file(GamesInProgress.depthFile(1, r.depth(), r.branch())), Saves.bytes(floor));
		}
		put(file(GamesInProgress.gameFile(1)), Saves.bytes(game));
	}

	/** The run is over, and with it the slot is empty. */
	void forget() throws IOException {
		for (Path p : floors()) if (FILE.matcher(p.getFileName().toString()).matches()) Files.delete(p);
		put(file(GamesInProgress.gameFile(1)), new byte[1]); // which is how the game does it
	}

	private List<Path> floors() throws IOException {
		if (!Files.isDirectory(folder)) return List.of();
		try (Stream<Path> all = Files.list(folder)) {
			return all.sorted().toList();
		}
	}

	private void put(String name, byte[] what) throws IOException {
		Path fresh = folder.resolve(name + ".new");
		Files.write(fresh, what);
		Files.move(fresh, folder.resolve(name), StandardCopyOption.REPLACE_EXISTING);
	}

	/** Without the folder. */
	private static String file(String path) { return path.substring(path.lastIndexOf('/') + 1); }
}
