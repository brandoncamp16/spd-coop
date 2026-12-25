package spdcoop.controller.logic;

import java.util.ArrayList;
import java.util.List;

/** What the buttons do right now, most useful first: the text of the row along the bottom of the screen. */
public final class PadTips {
	/** What the controller is busy with. */
	public enum Place { WINDOW, TABS, BAG, WHEEL, HEALING, RANGED, PUTTING, FALLEN, AIMING, EXAMINING, PANE, CHOOSING, SLOT, CURSOR, WALKING }

	/** One or two buttons and what they do. {@code off}: nothing right now. */
	public record Tip(String label, List<PadAction> buttons, boolean off) {
		Tip(String label, PadAction... buttons) { this(label, List.of(buttons), false); }
	}

	/**
	 * Where the cursor is in the inventory.
	 *
	 * @param row on a quickslot, and not on a slot of the inventory itself
	 * @param item there is something in it
	 * @param quick what is there is in a quickslot
	 * @param fits it could go in one
	 * @param canWait waiting does something now
	 */
	public record Pane(boolean row, boolean item, boolean quick, boolean fits, boolean canWait) {
		public static final Pane NONE = new Pane(false, false, false, false, true);

		/** What the quickslot button would do. */
		private Tip swap() {
			return new Tip(row ? quick ? "Take out" : "Choose item" : "Quick slot on/off", List.of(PadAction.QUICKSWAP), !quick && !row && !fits);
		}
	}

	/** Only of use while somebody can be watched. */
	public static final String OTHERS = "Switch Player";

	private PadTips() {}

	/**
	 * @param foe an enemy is in sight
	 * @param near and within reach
	 * @param auto whether the hero attacks by itself, or null in turn-based play
	 * @param ability the class ability can be used
	 * @param modern the modern controls, where some buttons do more when they are held
	 * @param pane for the inventory
	 */
	public static List<Tip> list(Place place, boolean foe, boolean near, Boolean auto, boolean ability, boolean modern, Pane pane) {
		List<Tip> out = new ArrayList<>();
		switch (place) {
			case WINDOW, TABS -> {
				out.add(new Tip("Select", PadAction.SELECT));
				out.add(new Tip("Back", PadAction.BACK));
				if (place == Place.TABS) out.add(new Tip("Tab", PadAction.BAG_LEFT, PadAction.BAG_RIGHT));
			}
			case BAG -> {
				out.add(new Tip("Select", PadAction.SELECT));
				out.add(pane.swap());
				out.add(new Tip("Section", PadAction.BAG_LEFT, PadAction.BAG_RIGHT));
				out.add(new Tip("Bag", PadAction.SLOT_LEFT, PadAction.SLOT_RIGHT));
				out.add(new Tip("Back", PadAction.BACK));
			}
			case PUTTING -> {
				out.add(new Tip("Put here", PadAction.SELECT));
				out.add(new Tip("Cancel", PadAction.BACK));
			}
			case EXAMINING -> {
				out.add(new Tip("Examine", PadAction.SELECT));
				out.add(new Tip("Search now", PadAction.SEARCH));
				out.add(new Tip("Cancel", PadAction.BACK));
			}
			case WHEEL -> {
				out.add(new Tip("Use", PadAction.SELECT));
				out.add(new Tip("Replace", PadAction.ATTACK));
				out.add(new Tip("Back", PadAction.BACK));
			}
			case HEALING -> {
				out.add(new Tip("Use", PadAction.SELECT));
				out.add(new Tip("Set as quick heal", PadAction.ATTACK));
				out.add(new Tip("Cancel", PadAction.BACK));
			}
			case RANGED -> {
				out.add(new Tip("Aim", PadAction.SELECT));
				out.add(new Tip("Set as ranged item", PadAction.ATTACK));
				out.add(new Tip("Cancel", PadAction.BACK));
			}
			case FALLEN -> {
				out.add(new Tip(OTHERS, PadAction.HEAL, PadAction.RANGED));
				out.add(new Tip("Select", PadAction.SELECT));
				out.add(new Tip("Menu", PadAction.PAUSE));
			}
			case AIMING -> {
				out.add(new Tip("Throw", PadAction.SELECT, PadAction.RANGED));
				if (foe) out.add(new Tip("Target", PadAction.MOVE_LEFT, PadAction.MOVE_RIGHT));
				out.add(new Tip("Aim by hand", PadAction.CURSOR_LEFT, PadAction.CURSOR_RIGHT));
				out.add(new Tip("Cancel", PadAction.BACK));
			}
			case PANE -> {
				out.add(new Tip(pane.row() && !pane.item() ? "Choose item" : "Use", PadAction.SELECT));
				out.add(pane.swap());
				out.add(new Tip("Section", PadAction.BAG_LEFT, PadAction.BAG_RIGHT));
				if (!pane.row()) out.add(new Tip("Bag", PadAction.SLOT_LEFT, PadAction.SLOT_RIGHT));
				out.add(new Tip("Search", PadAction.SEARCH));
				out.add(new Tip("Wait", List.of(PadAction.MODE), !pane.canWait()));
				out.add(new Tip("Back", PadAction.BACK));
			}
			case CHOOSING -> {
				out.add(new Tip("Choose", PadAction.SELECT));
				out.add(new Tip("Section", PadAction.BAG_LEFT, PadAction.BAG_RIGHT));
				out.add(new Tip("Bag", PadAction.SLOT_LEFT, PadAction.SLOT_RIGHT));
				out.add(new Tip("Back", PadAction.BACK));
			}
			default -> {
				out.add(new Tip(switch (place) {
					case SLOT -> "Use";
					case CURSOR -> "Select";
					default -> near ? "Attack" : foe ? "Approach" : "Interact";
				}, PadAction.SELECT));
				if (place != Place.WALKING) out.add(new Tip("Back", PadAction.BACK));
				if (foe) out.add(new Tip("Attack", PadAction.ATTACK));
				String mode = auto == null ? null : auto ? "Set manual" : "Set auto";
				if (modern && ability) out.add(new Tip("Ability", PadAction.MODE));
				if (foe) out.add(new Tip("Enemy", PadAction.TARGET_LEFT, PadAction.TARGET_RIGHT));
				out.add(new Tip("Ranged, hold: Choose", PadAction.RANGED));
				out.add(new Tip("Heal, hold: Choose", PadAction.HEAL));
				out.add(new Tip("Quickslots", PadAction.SLOT_LEFT, PadAction.SLOT_RIGHT));
				out.add(new Tip("Inventory, hold: Quick menu", PadAction.INVENTORY));
				out.add(new Tip("Search", PadAction.SEARCH));
				if (mode != null && !modern) out.add(new Tip(mode, PadAction.MODE));
				out.add(new Tip("Quick menu", PadAction.QUICK));
				out.add(new Tip(modern ? "Hero, hold: Journal" : "Hero", PadAction.HERO));
				out.add(new Tip(modern && mode != null ? "Menu, hold: " + mode : "Menu", PadAction.PAUSE));
			}
		}
		return out;
	}

	/** How many of these, from the first on, fit next to each other. */
	public static int fitting(List<Float> widths, float gap, float room) {
		float used = 0;
		for (int i = 0; i < widths.size(); i++) {
			used += widths.get(i) + (i > 0 ? gap : 0);
			if (used > room) return i;
		}
		return widths.size();
	}
}
