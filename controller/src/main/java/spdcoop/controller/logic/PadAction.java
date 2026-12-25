package spdcoop.controller.logic;

import java.util.List;

/**
 * Everything a controller can do, with what does it to begin with. An input is one button ({@code b0}),
 * one half of an axis ({@code a1-}) or one side of a hat ({@code h0u}). For controllers SDL knows, the
 * numbers are SDL's gamepad buttons and axes, which go by place and not by what is printed on them.
 */
public enum PadAction {
	MOVE_UP("Move up", Page.STICKS, "a1-,b11", "a1-,h0u"),
	MOVE_DOWN("Move down", Page.STICKS, "a1+,b12", "a1+,h0d"),
	MOVE_LEFT("Move left", Page.STICKS, "a0-,b13", "a0-,h0l"),
	MOVE_RIGHT("Move right", Page.STICKS, "a0+,b14", "a0+,h0r"),
	CURSOR_UP("Cursor up", Page.STICKS, "a3-", "a3-"),
	CURSOR_DOWN("Cursor down", Page.STICKS, "a3+", "a3+"),
	CURSOR_LEFT("Cursor left", Page.STICKS, "a2-", "a2-"),
	CURSOR_RIGHT("Cursor right", Page.STICKS, "a2+", "a2+"),

	SELECT("Select", Page.BUTTONS, "b0", "b0"),
	BACK("Back", Page.BUTTONS, "b1", "b1"),
	PAUSE("Pause", "Pause, auto/manual", Page.BUTTONS, "b6", "b9"),
	SLOT_LEFT("Quickslot / bag left", Page.BUTTONS, "b9", "b4"),
	SLOT_RIGHT("Quickslot / bag right", Page.BUTTONS, "b10", "b5"),
	INVENTORY("Inventory", Page.BUTTONS, "b3", "b3"),
	BAG_LEFT("Previous section", Page.BUTTONS, "a4+", "b6"),
	BAG_RIGHT("Next section", Page.BUTTONS, "a5+", "b7"),
	QUICK("Quick menu", Page.BUTTONS, "", ""),
	QUICKSWAP("Quick slot on/off", Page.BUTTONS, "b2", "b2"),
	HERO("Hero & talents", "Hero, journal", Page.BUTTONS, "b4,b19", "b8"),
	SEARCH("Search", Page.BUTTONS, "b7,b16", "b10"),

	ATTACK("Attack", Page.MORE, "b2", "b2"),
	HEAL("Heal", Page.MORE, "a4+", "b6"),
	RANGED("Ranged", Page.MORE, "a5+", "b7"),
	TARGET_LEFT("Previous enemy", Page.MORE, "", ""),
	TARGET_RIGHT("Next enemy", Page.MORE, "b18", ""),
	MODE("Auto / manual, wait", "Ability, wait", Page.MORE, "b8", "b11"),
	ABILITY("Class ability", Page.MORE, "", ""),
	JOURNAL("Journal", Page.MORE, "", ""),
	CHAT("Chat", Page.MORE, "", ""),
	ZOOM_IN("Zoom in", Page.MORE, "", ""),
	ZOOM_OUT("Zoom out", Page.MORE, "", "");

	public enum Page {
		STICKS("Move & cursor"), BUTTONS("Buttons"), MORE("More");

		public final String title;
		Page(String title) { this.title = title; }
	}

	/** Most inputs one action can have. */
	public static final int INPUTS = 2;

	private final String classic, modern;
	public final Page page;
	private final String gamepad, other;

	PadAction(String title, Page page, String gamepad, String other) { this(title, title, page, gamepad, other); }

	PadAction(String classic, String modern, Page page, String gamepad, String other) {
		this.classic = classic;
		this.modern = modern;
		this.page = page;
		this.gamepad = gamepad;
		this.other = other;
	}

	/** What it is called: some buttons do more with modern controls. */
	public String title(boolean modern) { return modern ? this.modern : classic; }

	/** What the action starts with: on a controller SDL knows, or a guess for any other. */
	public List<String> defaults(boolean known) {
		String s = known ? gamepad : other;
		return s.isEmpty() ? List.of() : List.of(s.split(","));
	}

	/** Without these the player could not get back to the button settings. */
	public boolean essential() { return this == SELECT || this == BACK || name().startsWith("MOVE_"); }

	private boolean inventoryOnly() { return this == BAG_LEFT || this == BAG_RIGHT || this == QUICKSWAP; }
	private boolean dungeonOnly() { return this == TARGET_LEFT || this == TARGET_RIGHT || this == HEAL || this == RANGED || this == ATTACK; }

	/** Whether one input can do both, because the two are never wanted at the same time. */
	public boolean shares(PadAction o) {
		return this != o && (inventoryOnly() && o.dungeonOnly() || dungeonOnly() && o.inventoryOnly());
	}
}
