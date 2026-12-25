package spdcoop.controller.logic;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/** What every button does in each place, for the picture of the controller: whatever the player has set, and not a fixed text. */
public final class PadWords {
	/** Places where the buttons do different things. */
	public enum Page {
		DUNGEON("Dungeon"), AIMING("Aiming"), INVENTORY("Inventory"), WHEELS("Wheels");

		public final String title;
		Page(String title) { this.title = title; }
	}

	/** The settings that change what buttons do. {@code chat}: there is a mod to play with others. */
	public record Rules(boolean modern, boolean dpadOnly, boolean wheelOnly, boolean chat) {}

	/**
	 * One line of a label.
	 *
	 * @param extra what the button does besides, or when it is held
	 * @param action what it belongs to, and {@code place} which of its buttons this is
	 * @param changed the player has given it this button
	 */
	public record Line(String text, boolean extra, PadAction action, int place, boolean changed) {}

	private static final String[] WAYS = {"up", "down", "left", "right"};

	private PadWords() {}

	/** What an action does there, and then what holding it does. Empty if it does nothing. */
	static List<String> of(Page page, PadAction a, Rules r) {
		boolean dungeon = page == Page.DUNGEON;
		if (page == Page.WHEELS) return switch (a) {
			case SELECT -> List.of("Use");
			case BACK, PAUSE -> List.of("Cancel");
			case ATTACK -> List.of("Replace, or make first");
			case HEAL -> List.of("Healing wheel", "let go: Use");
			case RANGED -> List.of("Ranged wheel", "let go: Aim");
			case INVENTORY, QUICK -> List.of("Quick menu", "let go: Use");
			case MOVE_UP, MOVE_DOWN, MOVE_LEFT, MOVE_RIGHT, CURSOR_UP, CURSOR_DOWN, CURSOR_LEFT, CURSOR_RIGHT -> List.of("Point at an item");
			default -> List.of();
		};
		if (a == PadAction.PAUSE) return r.modern() ? List.of("Pause", "hold: Auto / Manual") : List.of("Pause");
		if (page == Page.INVENTORY) return switch (a) {
			case SELECT -> List.of("Use");
			case BACK -> List.of("Back");
			case INVENTORY -> List.of("Close");
			case SLOT_LEFT -> List.of("Previous bag");
			case SLOT_RIGHT -> List.of("Next bag");
			case BAG_LEFT -> List.of("Previous section");
			case BAG_RIGHT -> List.of("Next section");
			case QUICKSWAP -> List.of("Quick slot on / off");
			case SEARCH -> List.of("Examine");
			case MODE -> List.of("Wait", "hold: Rest");
			case MOVE_UP, MOVE_DOWN, MOVE_LEFT, MOVE_RIGHT -> List.of("Move");
			case CURSOR_UP, CURSOR_DOWN, CURSOR_LEFT, CURSOR_RIGHT -> List.of("Cursor");
			default -> List.of();
		};
		return switch (a) {
			case SELECT -> List.of(dungeon ? "Select, pick up" : "Throw");
			case BACK -> !dungeon ? List.of("Cancel") : r.modern() && r.chat() ? List.of("Back", "hold: Chat") : List.of("Back");
			case CHAT -> dungeon && r.chat() ? List.of(a.title(r.modern())) : List.of();
			case SLOT_LEFT -> r.wheelOnly() ? List.of() : List.of("Previous quickslot");
			case SLOT_RIGHT -> r.wheelOnly() ? List.of() : List.of("Next quickslot");
			case INVENTORY -> List.of("Inventory", "hold: Quick menu");
			case HERO -> r.modern() ? List.of("Hero and talents", "hold: Journal") : List.of("Hero and talents");
			case SEARCH -> List.of("Search");
			case ATTACK -> dungeon ? List.of("Attack") : List.of();
			case HEAL -> List.of("Heal", "hold: Choose");
			case RANGED -> dungeon ? List.of("Ranged", "hold: Choose") : List.of("Throw");
			case MODE -> List.of(r.modern() ? "Ability" : "Auto / Manual");
			case QUICK, ABILITY, JOURNAL, TARGET_LEFT, TARGET_RIGHT, ZOOM_IN, ZOOM_OUT -> List.of(a.title(r.modern()));
			case MOVE_UP, MOVE_DOWN, MOVE_LEFT, MOVE_RIGHT -> List.of(dungeon ? "Walk" : "Enemy that way");
			case CURSOR_UP, CURSOR_DOWN, CURSOR_LEFT, CURSOR_RIGHT -> List.of(dungeon ? "Cursor" : "Aim by hand");
			default -> List.of();
		};
	}

	/** Everything a button, a stick or the D-pad does there. {@code key} is as in {@link PadArt#spots}. */
	public static List<Line> label(Page page, String key, PadMap map, boolean known, Rules rules) {
		List<Line> out = new ArrayList<>();
		switch (key) {
			case PadArt.LEFT -> stick(out, page, map, known, rules, "a0", "a1", "b7");
			case PadArt.RIGHT -> stick(out, page, map, known, rules, "a2", "a3", "b8");
			case PadArt.PAD -> add(out, page, map, known, rules, List.of("b11", "b12", "b13", "b14"), "");
			default -> add(out, page, map, known, rules, List.of(key), "");
		}
		return out;
	}

	private static void stick(List<Line> out, Page page, PadMap map, boolean known, Rules rules, String across, String down, String press) {
		// The left stick walks while only the D-pad goes through the inventory.
		boolean walks = page == Page.INVENTORY && rules.dpadOnly();
		int before = out.size();
		add(out, page, map, known, rules, List.of(down + "-", down + "+", across + "-", across + "+"), "");
		if (walks) for (int i = before; i < out.size(); i++) {
			Line l = out.get(i);
			if (l.text().equals("Move")) out.set(i, new Line("Walk", l.extra(), l.action(), l.place(), l.changed()));
		}
		add(out, page, map, known, rules, List.of(press), "press: ");
	}

	private static void add(List<Line> out, Page page, PadMap map, boolean known, Rules rules, List<String> inputs, String how) {
		Set<String> said = new LinkedHashSet<>();
		// What the whole stick or D-pad is for comes first, then what the player has put on one direction of it.
		for (boolean whole : new boolean[] {true, false}) for (String input : inputs) for (PadAction a : PadAction.values()) {
			List<String> words = of(page, a, rules);
			if (words.isEmpty() || whole != (a.page == PadAction.Page.STICKS)) continue;
			String first = whole || inputs.size() == 1 ? how : WAYS[inputs.indexOf(input)] + ": ";
			for (int place = 0; place < PadAction.INPUTS; place++) {
				String its = map.input(a, place);
				if (its.isEmpty() || !input.equals(plain(its, known, null)) || !said.add(first + words.get(0))) continue;
				boolean changed = !a.defaults(known).contains(its);
				for (int i = 0; i < words.size(); i++) out.add(new Line(i == 0 ? first + words.get(i) : words.get(i), i > 0 || !how.isEmpty(), a, place, changed));
			}
		}
	}

	/** An input as it is called on a controller that SDL knows. For any other it is a guess, or "". */
	public static String plain(String input, boolean known, PadNames.Family family) {
		String g = known ? input : PadNames.guess(input, family);
		return g == null ? "" : g;
	}
}
