package spdcoop.splitscreen;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;

/**
 * The characters that others have played on this computer, the last one first. A character goes with its name, not with the number
 * of the player: whoever was player 2 the last time can be player 4 now, and still finds theirs.
 */
final class People {
	private static final int MOST = 24;

	/**
	 * @param level 0 for one that is not in the run that is on: then only name and hero are theirs again
	 * @param run   the seed of the dungeon they were in
	 * @param at    whose game that was: an address, or {@link #HERE}
	 */
	record Person(String name, String hero, int level, int depth, long run, String at) {
		boolean is(String other) { return name.strip().equalsIgnoreCase(other.strip()); }

		String write() { return String.join("\t", name.replaceAll("[\\t\\r\\n]", " "), hero, "" + level, "" + depth, "" + run, at); }

		static Person read(String line) {
			String[] s = line.split("\t", -1);
			return new Person(s[0], s[1], Integer.parseInt(s[2]), Integer.parseInt(s[3]), Long.parseLong(s[4]), s[5]);
		}
	}

	static final String HERE = "here";

	private final List<Person> all = new ArrayList<>();
	private final Path file;

	People(Path file) {
		this.file = file;
		if (file == null || !Files.isRegularFile(file)) return;
		try {
			for (String line : Files.readAllLines(file, StandardCharsets.UTF_8)) all.add(Person.read(line));
		} catch (IOException | RuntimeException e) {
			e.printStackTrace(); // then they begin anew
		}
	}

	/** Somebody plays, or has got further. */
	void note(Person p) {
		if (all.contains(p)) return;
		all.removeIf(o -> o.is(p.name()) && o.run() == p.run());
		all.add(0, p);
		while (all.size() > MOST) all.remove(all.size() - 1);
		if (file == null) return;
		try {
			Path fresh = file.resolveSibling(file.getFileName() + ".new");
			Files.write(fresh, all.stream().map(Person::write).toList(), StandardCharsets.UTF_8);
			Files.move(fresh, file, StandardCopyOption.REPLACE_EXISTING);
		} catch (IOException e) {
			e.printStackTrace();
		}
	}

	/** The run that somebody from here was last in at this address, or 0. */
	long last(String at) {
		for (Person p : all) if (p.at().equals(at)) return p.run();
		return 0;
	}

	/** Whether a character of this name waits in that run. */
	boolean in(long run, String name) { return all.stream().anyMatch(p -> p.run() == run && p.is(name)); }

	/** Whom somebody new can go on as: those who wait in this run, and then everybody else once, without what they had reached elsewhere. */
	List<Person> free(long run, Collection<String> playing) {
		List<Person> out = new ArrayList<>();
		for (int pass = 0; pass < 2; pass++) {
			for (Person p : all) {
				if ((p.run() == run) != (pass == 0) || playing.stream().anyMatch(p::is) || out.stream().anyMatch(o -> o.is(p.name()))) continue;
				out.add(pass == 0 ? p : new Person(p.name(), p.hero(), 0, 0, 0, HERE));
			}
		}
		return out;
	}
}
