package spdcoop.loader;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import java.util.stream.Collectors;

/**
 * Which mods the player has switched off. Only those are written down, so a mod that comes with a later version starts on.
 * A mod never stays on without the ones it needs. The game's own list of mods uses this too.
 */
public final class ModChoice {
	/** For further processes of the same game: what it runs without, whatever the file says by now. */
	public static final String PROPERTY = "spdcoop.without";
	/** Whether somebody starts the game again when it ends with {@link #AGAIN}. */
	static final String RESTARTS = "spdcoop.restarts";
	static final int AGAIN = 75;
	static final String FILE = "config/mods-off.txt";
	/** All others stand on these, and without them the original's saves would be used. */
	private static final Set<String> ALWAYS = Set.of("spdcoop-api", "spdcoop-base");
	/** Parts of the co-op mod. They go with it. */
	private static final Set<String> PARTS = Set.of("spdcoop-net", "spdcoop-server");
	private static final String COOP = "spdcoop-client", TESTS = "spdcoop-testkit";
	/** Ours in the order they are shown. */
	private static final List<String> OURS = List.of(COOP, "spdcoop-splitscreen", "spdcoop-realtime", "spdcoop-controller",
			"spdcoop-quickslots", "spdcoop-soundtrack", "spdcoop-shopkeeper", "spdcoop-dropamount");

	private static ModChoice running;
	private static boolean again;

	private final Path file;
	/** By every id that it stands for. */
	private final Map<String, Requirements.Mod> by = new LinkedHashMap<>();
	/** What the player wants off, and what the game was started without. */
	private Set<String> off;
	private final Set<String> started;

	ModChoice(Collection<Requirements.Mod> all, Path file, Set<String> off) {
		this.file = file;
		for (Requirements.Mod m : all) for (String id : m.brings()) by.putIfAbsent(id, m);
		this.off = settled(off);
		started = this.off;
	}

	/** What this game runs with, or null in a test. */
	public static ModChoice running() { return running; }

	static ModChoice start(Collection<Requirements.Mod> all, Path dir) {
		String given = System.getProperty(PROPERTY);
		running = new ModChoice(all, dir.resolve(FILE), given != null ? ids(given.split(",")) : read(dir.resolve(FILE)));
		System.setProperty(PROPERTY, String.join(",", running.off));
		return running;
	}

	static Set<String> read(Path file) {
		try {
			return Files.isRegularFile(file) ? ids(Files.readString(file).split("\n")) : Set.of();
		} catch (IOException e) {
			System.err.println("Could not read " + file + ": " + e);
			return Set.of();
		}
	}

	private static Set<String> ids(String[] lines) {
		Set<String> out = new TreeSet<>();
		for (String s : lines) if (!s.isBlank() && !s.startsWith("#")) out.add(s.strip());
		return out;
	}

	/** Without the ones that cannot be off, and with those that need one that is. */
	private Set<String> settled(Set<String> ids) {
		Set<String> out = new TreeSet<>(ids);
		out.removeAll(ALWAYS);
		out.removeAll(PARTS);
		out.remove(TESTS);
		for (Requirements.Mod m : new LinkedHashSet<>(by.values()))
			if (switchable(m) && all(m).stream().anyMatch(n -> out.contains(n.id()))) out.add(m.id());
		return out;
	}

	private static boolean switchable(Requirements.Mod m) { return !ALWAYS.contains(m.id()) && !PARTS.contains(m.id()) && !m.id().equals(TESTS); }

	/** Itself and everything it needs, as far as that is there. */
	private Set<Requirements.Mod> all(Requirements.Mod m) {
		Set<Requirements.Mod> out = new HashSet<>();
		List<Requirements.Mod> next = new ArrayList<>(List.of(m));
		while (!next.isEmpty()) {
			Requirements.Mod n = next.remove(next.size() - 1);
			if (n == null || !out.add(n)) continue;
			for (String id : n.needs()) next.add(by.get(id));
		}
		return out;
	}

	/** Those the player can switch, ours first. */
	List<Requirements.Mod> shown() {
		List<Requirements.Mod> out = new ArrayList<>();
		for (String id : OURS) if (by.containsKey(id)) out.add(by.get(id));
		by.values().stream().distinct().filter(m -> !m.id().startsWith("spdcoop-")).sorted((a, b) -> a.name().compareToIgnoreCase(b.name())).forEach(out::add);
		return out;
	}

	/** The same for the game: the id, the name and the version of each. */
	public List<String[]> list() { return shown().stream().map(m -> new String[] {m.id(), m.name(), m.version()}).toList(); }

	/** Whether it can be switched at all. */
	public boolean has(String id) { return by.containsKey(id) && switchable(by.get(id)); }

	/** Whether the player wants it. */
	public boolean on(String id) { return !off.contains(id); }

	/** Whether this game was started with it. */
	public boolean started(String id) { return !started.contains(id); }

	/** Whether the next start will be different from this one. */
	public boolean changed() { return !off.equals(started); }

	/** On brings along what it needs, and off takes along what needs it. */
	public void set(String id, boolean on) {
		Set<String> next = new TreeSet<>(off);
		if (on) for (Requirements.Mod m : all(by.get(id))) next.remove(m.id());
		else next.add(id);
		off = settled(next);
	}

	/** Returns whether it will be remembered. */
	public boolean save() {
		try {
			Files.createDirectories(file.getParent());
			Files.writeString(file, "# Mods that are switched off, one on each line\n" + off.stream().map(id -> id + "\n").collect(Collectors.joining()));
			return true;
		} catch (IOException e) {
			System.err.println("Could not write " + file + ": " + e);
			return false;
		}
	}

	/** Everything to leave out, with the parts of a mod that is off. Without the co-op mod among the files this is a server, which needs them. */
	Set<String> out() {
		Set<String> out = new TreeSet<>(off);
		if (off.contains(COOP) && by.containsKey(COOP)) out.addAll(PARTS);
		return out;
	}

	/** Whether the game can start itself again. */
	public static boolean restarts() { return Boolean.getBoolean(RESTARTS); }

	/** The game is about to end. It starts again right after. */
	public static void again() { again = true; }

	static boolean wantsAgain() { return again && restarts(); }
}
