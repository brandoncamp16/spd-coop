package spdcoop.controller.logic;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.EnumSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/** Which inputs do what on one kind of controller. Can be written as a line of text and read back. */
public final class PadMap {
	/** Marks text written since the quick menu gave up its button. Older versions skip it. */
	private static final String VERSION = "version=3";
	private final boolean known;
	private final Map<PadAction, List<String>> inputs = new EnumMap<>(PadAction.class);

	/** {@code known}: SDL knows this controller's buttons, so the usual layout fits. */
	public PadMap(boolean known) {
		this.known = known;
		reset();
	}

	public void reset() {
		for (PadAction a : PadAction.values()) inputs.put(a, new ArrayList<>(a.defaults(known)));
	}

	public List<String> inputs(PadAction a) { return List.copyOf(inputs.get(a)); }

	/** How far the furthest of its inputs is pushed. */
	float pushed(PadAction a, Map<String, Float> now) {
		float most = 0;
		List<String> in = inputs.get(a);
		for (int i = 0; i < in.size(); i++) {
			Float v = now.get(in.get(i));
			if (v != null) most = Math.max(most, v);
		}
		return most;
	}

	/** The input at this place, or "" when it is empty. */
	public String input(PadAction a, int place) {
		List<String> in = inputs.get(a);
		return place < in.size() ? in.get(place) : "";
	}

	/** @param done whether anything changed; @param from the action the input was taken from, or null */
	public record Change(boolean done, PadAction from) {}

	/**
	 * Puts {@code input} in this place. If it already did something else that could be wanted at the same
	 * time, the two trade places. Refused if that would leave the player without something essential.
	 */
	public Change assign(PadAction a, int place, String input) {
		String old = input(a, place);
		if (input.isEmpty() || old.equals(input)) return new Change(false, null);
		List<String> mine = inputs.get(a);
		if (mine.contains(input)) { // it only moves to the other place
			mine.remove(input);
			if (!old.isEmpty()) mine.set(0, old);
			mine.add(Math.min(place, mine.size()), input);
			return new Change(true, null);
		}
		List<PadAction> owners = new ArrayList<>();
		for (PadAction o : PadAction.values()) if (!a.shares(o) && inputs.get(o).contains(input)) owners.add(o);
		for (PadAction o : owners) if (old.isEmpty() && o.essential() && inputs.get(o).size() == 1) return new Change(false, o);
		if (place < mine.size()) mine.set(place, input);
		else mine.add(input);
		for (PadAction o : owners) {
			List<String> theirs = inputs.get(o);
			int at = theirs.indexOf(input);
			boolean last = theirs.size() == 1, taken = old.isEmpty() || theirs.contains(old);
			for (PadAction p : PadAction.values()) {
				if (taken || p == o || p.shares(o) || !inputs.get(p).contains(old)) continue;
				if (o.essential() && last) inputs.get(p).remove(old); // something has to go, but not this
				else taken = true;
			}
			if (taken) theirs.remove(at);
			else theirs.set(at, old);
		}
		return new Change(true, owners.isEmpty() ? null : owners.get(0));
	}

	/** Empties this place. Returns false, and changes nothing, if the player could not do without it. */
	public boolean clear(PadAction a, int place) {
		List<String> in = inputs.get(a);
		if (place >= in.size() || a.essential() && in.size() == 1) return false;
		in.remove(place);
		return true;
	}

	/** One line of text with everything in it. */
	public String write() {
		StringBuilder s = new StringBuilder(VERSION);
		for (PadAction a : PadAction.values()) s.append(";").append(a.name()).append('=').append(String.join(",", inputs.get(a)));
		return s.toString();
	}

	/** Reads {@link #write} back. What it doesn't mention, or can't be read, stays at its default. */
	public static PadMap read(String text, boolean known) {
		PadMap m = new PadMap(known);
		Set<PadAction> chosen = EnumSet.noneOf(PadAction.class);
		for (String part : (text == null ? "" : text).split(";")) {
			int eq = part.indexOf('=');
			if (eq < 0) continue;
			PadAction a;
			try {
				a = PadAction.valueOf(part.substring(0, eq));
			} catch (IllegalArgumentException e) {
				continue; // from another version
			}
			List<String> in = new ArrayList<>();
			for (String i : part.substring(eq + 1).split(",")) if (valid(i) && !in.contains(i) && in.size() < PadAction.INPUTS) in.add(i);
			if (!in.isEmpty() || !a.essential()) {
				m.inputs.put(a, in);
				chosen.add(a);
			}
		}
		String from = text == null ? "" : text;
		if (!from.contains(VERSION)) {
			if (!from.contains("version=2")) m.renew(chosen);
			m.ranged(chosen);
		}
		// An action newer than the text gets its usual button only if the player has not given that away.
		for (PadAction a : PadAction.values()) {
			if (chosen.contains(a) || a.essential()) continue;
			for (PadAction o : chosen) if (!a.shares(o)) m.inputs.get(a).removeAll(m.inputs.get(o));
		}
		return m;
	}

	/** Text from before: what still has its old button gets the new one, unless the player gave that something else to do. */
	private void renew(Set<PadAction> chosen) {
		if (inputs.get(PadAction.QUICK).equals(List.of("b17"))) inputs.get(PadAction.QUICK).clear();
		if (!chosen.contains(PadAction.QUICKSWAP) || !inputs.get(PadAction.QUICKSWAP).equals(known ? List.of("b18") : List.of())) return;
		for (PadAction o : chosen) if (o != PadAction.QUICKSWAP && !PadAction.QUICKSWAP.shares(o) && inputs.get(o).contains("b2")) return;
		inputs.put(PadAction.QUICKSWAP, new ArrayList<>(List.of("b2")));
	}

	/**
	 * Before the ranged button its trigger went to the next enemy, and that has the previous one's button now. Only
	 * where both are still as they were, and always so that what the player set stays.
	 */
	private void ranged(Set<PadAction> chosen) {
		if (!chosen.contains(PadAction.TARGET_RIGHT) || !inputs.get(PadAction.TARGET_RIGHT).equals(List.of(known ? "a5+" : "b7"))) return;
		boolean both = chosen.contains(PadAction.TARGET_LEFT) && inputs.get(PadAction.TARGET_LEFT).equals(known ? List.of("b18") : List.of());
		inputs.put(PadAction.TARGET_RIGHT, new ArrayList<>(both ? PadAction.TARGET_RIGHT.defaults(known) : List.of()));
		if (both) inputs.get(PadAction.TARGET_LEFT).clear();
	}

	static boolean valid(String input) { return input.matches("b\\d{1,3}|a\\d{1,2}[+-]|h\\d[udlr]"); }
}
