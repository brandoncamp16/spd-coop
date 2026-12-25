package spdcoop.splitscreen;

import java.util.HashMap;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.stream.Collectors;
import spdcoop.api.LocalPads;

/** A controller as one line of text, the way it goes to another player's window. */
final class PadLine {
	private static final String NOTHING = "-";

	private PadLine() {}

	static String write(LocalPads.Pad p) {
		if (p == null) return NOTHING;
		return clean(p.name()) + "\t" + clean(p.profile()) + "\t" + p.family() + "\t" + p.known() + "\t"
				+ new TreeMap<>(p.inputs()).entrySet().stream().map(e -> e.getKey() + "=" + e.getValue()).collect(Collectors.joining(","));
	}

	static LocalPads.Pad read(String line) {
		String[] s = line.split("\t", -1);
		if (s.length < 5) return null;
		Map<String, Float> in = new HashMap<>();
		if (!s[4].isEmpty()) for (String e : s[4].split(",")) {
			int at = e.lastIndexOf('=');
			in.put(e.substring(0, at), Float.parseFloat(e.substring(at + 1)));
		}
		return new LocalPads.Pad(0, s[0], s[1], s[2], Boolean.parseBoolean(s[3]), in, Set.of());
	}

	private static String clean(String s) { return s.replaceAll("[\\t\\r\\n]", " "); }
}
