package spdcoop.controller.logic;

import java.util.Locale;

/** What is printed on a controller's buttons, and how to tell which controller it is. */
public final class PadNames {
	/** Kinds of controller that have different things printed on them. */
	public enum Family {
		XBOX("Xbox"), XBOX_360("Xbox 360"), PS3("PlayStation 3"), PS4("PlayStation 4"), PS5("PlayStation 5"), NINTENDO("Nintendo"),
		GAMECUBE("GameCube"), STEAM("Steam");

		public final String title;
		Family(String title) { this.title = title; }

		public boolean playStation() { return this == PS3 || this == PS4 || this == PS5; }
		/** L1, L2 and L3, not LB, LT and a stick. */
		boolean numbered() { return playStation() || this == STEAM; }
	}

	private static final int SONY = 0x054C, MICROSOFT = 0x045E, NINTENDO_CO = 0x057E, VALVE = 0x28DE, HORI = 0x0F0D;

	private static final String[] XBOX_FACE = {"A", "B", "X", "Y"}, NINTENDO_FACE = {"B", "A", "Y", "X"}, GAMECUBE_FACE = {"A", "X", "B", "Y"};
	private static final String[] PLAYSTATION_FACE = {"Cross", "Circle", "Square", "Triangle"};
	private static final String[] REST = {"D-pad up", "D-pad down", "D-pad left", "D-pad right", "Extra",
			"R paddle 1", "L paddle 1", "R paddle 2", "L paddle 2", "Touchpad", "Extra 2", "Extra 3", "Extra 4", "Extra 5", "Extra 6"};

	private PadNames() {}

	/**
	 * The gamepad input that an input of a controller SDL doesn't know most likely is: the same guess that
	 * its first button map is made from ({@link PadAction}). Null if there is no good guess.
	 */
	static String guess(String input, Family family) {
		// Its A is on the right and its B at the bottom, but A selects all the same.
		if (family == Family.NINTENDO && input.equals("b0")) return "b1";
		if (family == Family.NINTENDO && input.equals("b1")) return "b0";
		char kind = input.charAt(0);
		if (kind == 'h') return "b" + (11 + "udlr".indexOf(input.charAt(input.length() - 1)));
		int n = number(input);
		if (kind == 'a') return n < 4 ? input : null;
		return n < 4 ? input : switch (n) {
			case 4 -> "b9";
			case 5 -> "b10";
			case 6 -> "a4+";
			case 7 -> "a5+";
			case 8 -> "b4";
			case 9 -> "b6";
			case 10 -> "b7";
			case 11 -> "b8";
			default -> null;
		};
	}

	/**
	 * Whether a controller SDL doesn't know was made for the first Switch. Those all count Y, B, A, X, where others count
	 * A, B, X, Y: then A and Y would trade places.
	 */
	public static boolean switchOrder(int vendor, String name, int buttons, int axes, int hats) {
		String n = name == null ? "" : name.toLowerCase(Locale.ROOT);
		if (n.contains("xbox") || n.contains("xinput")) return false;
		if (vendor == NINTENDO_CO || n.contains("switch") || n.contains("nintendo") || n.contains("nsw") || n.contains("pro controller")) return true;
		return buttons == 14 && axes == 4 && hats == 1; // what the console asks of a controller on a cable
	}

	/** The number a button of such a controller goes by here: A, B, Y, X, by what each does. */
	public static int fromSwitch(int button) { return button == 0 ? 2 : button == 2 ? 0 : button; }

	/**
	 * @param family whose buttons they are, or null to go by number
	 * @param known  whether SDL knows the controller. If not, and there is a family, the player said what it looks like.
	 */
	public static String of(String input, Family family, boolean known) {
		if (!known && family != null && input != null && !input.isEmpty()) {
			String g = guess(input, family);
			if (g != null) return of(g, family, true);
		}
		if (input == null || input.isEmpty()) return "-";
		char kind = input.charAt(0), end = input.charAt(input.length() - 1);
		if (kind == 'h') return "Hat " + (end == 'u' ? "up" : end == 'd' ? "down" : end == 'l' ? "left" : "right");
		int n = number(input);
		if (kind == 'a') {
			if (!known) return "Axis " + (n + 1) + end;
			if (n >= 4) return trigger(n == 4, family);
			return (n < 2 ? "L stick " : "R stick ") + (n % 2 == 0 ? end == '-' ? "left" : "right" : end == '-' ? "up" : "down");
		}
		if (!known) return "Button " + (n + 1);
		if (n < 4) return faces(family)[n];
		if (n == 15) switch (family) {
			case XBOX: return "Share";
			case PS5: return "Mute";
			case NINTENDO, GAMECUBE: return "Capture";
			case STEAM: return "...";
			default: break;
		}
		if (family == Family.STEAM && n >= 16 && n <= 19) return (n % 2 == 0 ? "R" : "L") + (n < 18 ? 4 : 5);
		if (n > 10) return n - 11 < REST.length ? REST[n - 11] : "Button " + (n + 1);
		return switch (n) {
			case 4 -> switch (family) {
				case XBOX, STEAM -> "View";
				case XBOX_360 -> "Back";
				case PS3 -> "Select";
				case PS4 -> "Share";
				case PS5 -> "Create";
				case NINTENDO, GAMECUBE -> "Minus";
			};
			case 5 -> family.playStation() ? "PS" : family == Family.STEAM ? "Steam" : family == Family.NINTENDO || family == Family.GAMECUBE ? "Home" : "Guide";
			case 6 -> switch (family) {
				case XBOX, STEAM -> "Menu";
				case XBOX_360, PS3, GAMECUBE -> "Start";
				case PS4, PS5 -> "Options";
				case NINTENDO -> "Plus";
			};
			case 7, 8 -> (n == 7 ? "L" : "R") + (family.numbered() ? "3" : " stick click");
			default -> family == Family.GAMECUBE ? n == 9 ? "ZL" : "Z" : (n == 9 ? "L" : "R") + (family.numbered() ? "1" : family == Family.NINTENDO ? "" : "B");
		};
	}

	/** The bottom, right, left and top button. */
	private static String[] faces(Family f) {
		return switch (f) {
			case PS3, PS4, PS5 -> PLAYSTATION_FACE;
			case NINTENDO -> NINTENDO_FACE;
			case GAMECUBE -> GAMECUBE_FACE;
			case XBOX, XBOX_360, STEAM -> XBOX_FACE;
		};
	}

	/** The number in an input's name. */
	static int number(String input) {
		int end = input.length();
		while (!Character.isDigit(input.charAt(end - 1))) end--;
		return Integer.parseInt(input.substring(1, end));
	}

	static String trigger(boolean left, Family f) {
		String side = left ? "L" : "R";
		return f.numbered() ? side + "2" : f == Family.GAMECUBE ? side : f == Family.NINTENDO ? "Z" + side : side + "T";
	}

	/**
	 * Which controller this is.
	 *
	 * @param type   SDL's gamepad type, from 0 (unknown) and 1 (some standard controller) up
	 * @param real   the same for the device itself, whatever a button mapping says
	 * @param vendor the maker's USB number, and {@code product} the model's
	 * @param label  what SDL thinks is printed on the bottom button: 1 A, 2 B, 5 Cross
	 */
	public static Family detect(int type, int real, int vendor, int product, String name, int label) {
		Family f = ofType(type);
		if (f == null) f = ofType(real);
		if (f != null) return f;
		if (vendor == VALVE) return switch (product) {
			// The first Steam Controller has coloured letters and arrows like an Xbox 360 one, and so does Steam's pretend one.
			case 0x1101, 0x1102, 0x1105, 0x1106, 0x1142, 0x1201, 0x1202, 0x11FF -> Family.XBOX_360;
			default -> Family.STEAM; // the second one, and the Steam Deck
		};
		if (vendor == HORI && (product == 0x01AB || product == 0x0196)) return Family.STEAM; // the Horipad for Steam
		String n = name == null ? "" : name.toLowerCase(Locale.ROOT);
		if (n.contains("dualsense") || n.contains("ps5") || n.contains("playstation 5")) return Family.PS5;
		if (n.contains("ps3") || n.contains("playstation(r)3") || n.contains("playstation 3") || n.contains("sixaxis")) return Family.PS3;
		if (vendor == SONY || n.contains("dualshock") || n.contains("ps4") || n.contains("playstation")) return Family.PS4;
		if (vendor == NINTENDO_CO || n.contains("nintendo") || n.contains("switch") || n.contains("joy-con")) return Family.NINTENDO;
		if (n.contains("360")) return Family.XBOX_360;
		if (vendor == MICROSOFT || n.contains("xbox")) return Family.XBOX;
		// Nobody we know. Most others are printed like an Xbox 360 controller.
		return label == 5 ? Family.PS4 : label == 2 ? Family.NINTENDO : Family.XBOX_360;
	}

	private static Family ofType(int type) {
		return switch (type) {
			case 2 -> Family.XBOX_360;
			case 3 -> Family.XBOX;
			case 4 -> Family.PS3;
			case 5 -> Family.PS4;
			case 6 -> Family.PS5;
			case 7, 8, 9, 10 -> Family.NINTENDO;
			case 11 -> Family.GAMECUBE;
			default -> null;
		};
	}
}
