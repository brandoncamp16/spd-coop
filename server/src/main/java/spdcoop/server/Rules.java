package spdcoop.server;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * What whoever runs a game can change about playing together. Each of these is the online version's way unless
 * they choose otherwise. {@code docs/11-multiplayer-scaling.md} says what they do, and what else grows with the party.
 *
 * @param fast enemies come back within seconds once two heroes play, rather than after 50 turns
 * @param rewards the Ghost, the Wandmaker and the Imp have something for every hero, rather than for one or two
 * @param masks the Tengu and the Dwarf King leave a mask and a crown for every hero, rather than one
 * @param bosses the five bosses take less damage the more heroes fight them
 * @param open the dungeon refills and never ends for lack of heroes: items, chests and bosses come back
 */
public record Rules(boolean fast, boolean rewards, boolean masks, boolean bosses, boolean open) {
	/** Holds the rules of a new game, as "respawns=fast,rewards=one". */
	public static final String PROPERTY = "spdcoop.rules";
	public static final Rules USUAL = new Rules(true, false, false, false, false);
	/** Those of the game that this process runs. */
	private static volatile Rules now = USUAL;

	public static Rules now() { return now; }
	public static void use(Rules r) { now = r; }

	/** Reads what {@link #toString} writes. What is not there, or makes no sense, stays as usual. */
	public static Rules parse(String text) {
		boolean fast = USUAL.fast, rewards = USUAL.rewards, masks = USUAL.masks, bosses = USUAL.bosses, open = USUAL.open;
		for (String part : (text == null ? "" : text).toLowerCase(Locale.ROOT).split(",")) {
			switch (part.strip()) {
				case "respawns=fast" -> fast = true;
				case "respawns=normal" -> fast = false;
				case "rewards=each" -> rewards = true;
				case "rewards=one" -> rewards = false;
				case "masks=each" -> masks = true;
				case "masks=one" -> masks = false;
				case "bosses=party" -> bosses = true;
				case "bosses=normal" -> bosses = false;
				case "public=yes" -> open = true;
				case "public=no" -> open = false;
				default -> { }
			}
		}
		return new Rules(fast, rewards, masks, bosses, open);
	}

	@Override public String toString() {
		return "respawns=" + (fast ? "fast" : "normal") + ",rewards=" + (rewards ? "each" : "one") + ",masks=" + (masks ? "each" : "one")
				+ ",bosses=" + (bosses ? "party" : "normal") + ",public=" + (open ? "yes" : "no");
	}

	/** What is not as usual, for players to read. */
	public List<String> words() {
		List<String> out = new ArrayList<>();
		if (open) out.add("a public dungeon, where items, chests and bosses come back");
		if (!fast) out.add("enemies come back as slowly as alone");
		if (rewards) out.add("quest rewards for every hero");
		if (masks) out.add("masks and crowns for every hero");
		if (bosses) out.add("bosses as tough as the party is large");
		return out;
	}
}
