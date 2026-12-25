package spdcoop.server;

import com.shatteredpixel.shatteredpixeldungeon.Dungeon;
import com.shatteredpixel.shatteredpixeldungeon.GamesInProgress;
import com.shatteredpixel.shatteredpixeldungeon.QuickSlot;
import com.shatteredpixel.shatteredpixeldungeon.actors.hero.Hero;
import com.shatteredpixel.shatteredpixeldungeon.actors.hero.HeroClass;
import com.shatteredpixel.shatteredpixeldungeon.actors.hero.Talent;
import com.watabou.noosa.Game;
import com.watabou.utils.Bundle;
import com.watabou.utils.FileUtils;
import java.io.BufferedInputStream;
import java.io.ByteArrayOutputStream;
import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.stream.Collectors;

/**
 * A whole run in one file: what the floors share, every floor and every hero. It is written beside
 * the old one and then takes its place, so a crash in the middle loses nothing but the last minute.
 */
public final class RunSave {
	private static final String MAGIC = "spd-coop run";
	private static final int VERSION = 1;
	/** A folder for the game's own save code to work in. Only ever holds a file for a moment. */
	private static final int SCRATCH = 90;
	private static final int MAX_PART = 64 << 20;
	private static final String NAME = "name", CLASS = "class", RESPAWNS = "respawns", DEPTH = "depth", BRANCH = "branch", OWNER = "owner";

	private RunSave() {}

	/** Who is in the run saved here and how far they got, or null when there is none. */
	public static String summary(Path file) {
		if (!Files.isRegularFile(file)) return null;
		try (DataInputStream in = open(file)) {
			return in.readUTF();
		} catch (IOException e) {
			return "a game this version cannot read";
		}
	}

	private static DataInputStream open(Path file) throws IOException {
		DataInputStream in = new DataInputStream(new BufferedInputStream(Files.newInputStream(file)));
		try {
			if (!in.readUTF().equals(MAGIC) || in.readInt() != VERSION) throw new IOException("The saved game is from another version of the mod");
			String game = in.readUTF();
			if (!game.equals(Game.version)) throw new IOException("The saved game is from game version " + game);
			return in;
		} catch (IOException e) {
			in.close();
			throw e;
		}
	}

	/** Call it between steps, with no room current. */
	static void write(Path file, List<Room> rooms, Collection<Seat> seats) throws IOException {
		ByteArrayOutputStream bytes = new ByteArrayOutputStream();
		DataOutputStream out = new DataOutputStream(bytes);
		out.writeUTF(MAGIC);
		out.writeInt(VERSION);
		out.writeUTF(Game.version);
		out.writeUTF(seats.stream().map(s -> s.name).collect(Collectors.joining(", ")) + " - floor "
				+ seats.stream().mapToInt(s -> s.depth).max().orElse(1));
		part(out, Saves.bytes(shared()));
		out.writeInt(rooms.size());
		for (Room r : rooms) {
			out.writeInt(r.depth());
			out.writeInt(r.branch());
			out.writeFloat(r.now());
			part(out, r.save());
		}
		out.writeInt(seats.size());
		for (Seat s : seats) {
			Bundle b = new Bundle();
			b.put(NAME, s.name);
			b.put(CLASS, s.cls.name());
			b.put(RESPAWNS, s.respawns);
			b.put(DEPTH, s.depth);
			b.put(BRANCH, s.branch);
			b.put(OWNER, s.owner);
			Room.pack(s.hero, at(rooms, s.hero), b);
			part(out, Saves.bytes(b));
		}
		Path parent = file.toAbsolutePath().getParent();
		Files.createDirectories(parent);
		Path fresh = parent.resolve(file.getFileName() + ".new");
		Files.write(fresh, bytes.toByteArray());
		Files.move(fresh, file, StandardCopyOption.REPLACE_EXISTING);
	}

	static Room at(List<Room> rooms, Hero h) {
		for (Room r : rooms) if (r.heroes().contains(h)) return r;
		return null;
	}

	/** Makes the saved run the current one. */
	static void read(Path file, Stands.Sink sink, List<Room> rooms, List<Seat> seats) throws IOException {
		try (DataInputStream in = open(file)) {
			in.readUTF();
			shared(Saves.read(part(in)));
			for (int n = in.readInt(); n > 0; n--) {
				int depth = in.readInt(), branch = in.readInt();
				float now = in.readFloat();
				rooms.add(Room.restore(depth, branch, now, part(in), sink));
			}
			seats(in, seats);
		} catch (RuntimeException e) {
			throw new IOException("The saved game is damaged", e);
		}
	}

	private static void seats(DataInputStream in, List<Seat> seats) throws IOException {
		for (int n = in.readInt(); n > 0; n--) {
			Bundle b = Saves.read(part(in));
			Seat s = new Seat(b.getString(NAME), HeroClass.valueOf(b.getString(CLASS)), Room.unpack(b));
			s.respawns = b.getInt(RESPAWNS);
			s.depth = b.getInt(DEPTH);
			s.branch = b.getInt(BRANCH);
			if (b.contains(OWNER)) s.owner = b.getString(OWNER); // older saves have none
			seats.add(s);
		}
	}

	/** The seed of the dungeon saved here, or 0 if there is none that can be read. */
	public static long seed(Path file) {
		if (!Files.isRegularFile(file)) return 0;
		try (DataInputStream in = open(file)) {
			in.readUTF();
			return Saves.read(part(in)).getLong("seed");
		} catch (IOException | RuntimeException e) {
			return 0;
		}
	}

	/** Only the heroes, and only if they were in the dungeon with this seed. */
	static List<Seat> seats(Path file, long seed) {
		List<Seat> out = new ArrayList<>();
		if (!Files.isRegularFile(file)) return out;
		try (DataInputStream in = open(file)) {
			in.readUTF();
			if (Saves.read(part(in)).getLong("seed") != seed) return out;
			for (int n = in.readInt(); n > 0; n--) {
				in.readInt();
				in.readInt();
				in.readFloat();
				part(in);
			}
			seats(in, out);
			return out;
		} catch (IOException | RuntimeException e) {
			Game.reportException(e); // the run itself is fine without them
			return new ArrayList<>();
		}
	}

	private static void part(DataOutputStream out, byte[] b) throws IOException {
		out.writeInt(b.length);
		out.write(b);
	}

	private static byte[] part(DataInputStream in) throws IOException {
		int n = in.readInt();
		if (n < 0 || n > MAX_PART) throw new IOException("The saved game is damaged");
		byte[] b = in.readNBytes(n);
		if (b.length != n) throw new IOException("The saved game is damaged");
		return b;
	}

	/** What all floors share, as the game's own save code sees it: seed, labels, quests, drops, statistics. */
	static Bundle shared() throws IOException {
		Hero hero = Dungeon.hero;
		QuickSlot slots = Dungeon.quickslot;
		// That code also wants a hero. The real ones are saved by themselves.
		Dungeon.hero = new Hero();
		Talent.initClassTalents(Dungeon.hero);
		Dungeon.quickslot = new QuickSlot();
		try {
			Dungeon.saveGame(SCRATCH);
			return FileUtils.bundleFromFile(GamesInProgress.gameFile(SCRATCH));
		} finally {
			FileUtils.deleteDir(GamesInProgress.gameFolder(SCRATCH));
			Dungeon.hero = hero;
			Dungeon.quickslot = slots;
		}
	}

	static void shared(Bundle b) throws IOException {
		try {
			FileUtils.bundleToFile(GamesInProgress.gameFile(SCRATCH), b);
			Dungeon.loadGame(SCRATCH, true);
		} finally {
			FileUtils.deleteDir(GamesInProgress.gameFolder(SCRATCH));
		}
	}

}
