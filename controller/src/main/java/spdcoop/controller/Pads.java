package spdcoop.controller;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.Input;
import com.shatteredpixel.shatteredpixeldungeon.SPDAction;
import com.shatteredpixel.shatteredpixeldungeon.scenes.GameScene;
import com.watabou.input.ControllerHandler;
import com.watabou.input.GameAction;
import com.watabou.noosa.Game;
import com.watabou.utils.GameSettings;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.lwjgl.glfw.GLFW;
import spdcoop.api.Buttons;
import spdcoop.api.Controls;
import spdcoop.api.Feel;
import spdcoop.api.LocalPads;
import spdcoop.api.Typing;
import spdcoop.controller.logic.PadAction;
import spdcoop.controller.logic.PadMap;
import spdcoop.controller.logic.PadNames;
import spdcoop.controller.logic.PadReader;
import spdcoop.controller.logic.PadWords;
import spdcoop.controller.logic.StickFilter;
import spdcoop.controller.sdl.PadDevice;
import spdcoop.controller.sdl.SdlPads;

/**
 * Where controller input comes in. SDL 3 reads every controller. If it cannot start on this computer,
 * the game's own controller library is used instead, with the same button map.
 */
public final class Pads {
	private static final String SAVED = "spdcoop_pad_map_", SAVED_MODERN = "spdcoop_pad_modern_map_";

	private static SdlPads sdl;
	private static boolean tried;
	/** Input that comes from the game's own library, or from the developer keys. */
	private static final Map<String, Float> given = new HashMap<>();
	private static PadDevice givenDevice;

	private static final Map<String, PadMap> maps = new HashMap<>();
	private static final PadReader reader = new PadReader();
	private static final StickFilter[] sticks = {new StickFilter(), new StickFilter()};
	/** The keyboard stands in for a controller. Such keys also reach a window that is not in front. */
	public static final boolean DEVELOPER = "1".equals(System.getenv("SPDCOOP_KEYS_AS_PAD"));
	private static final PadDriver driver = new PadDriver();

	private Pads() {}

	/** Starts SDL. Returns false if this computer has to do without. */
	public static boolean start() {
		if (tried) return sdl != null || LocalPads.handed != null;
		if (Gdx.graphics == null) return false; // a server, or a check: nobody plays here
		tried = true;
		Feel.refused = Pads::refuse;
		Buttons.pad = ControllerTutorial::name;
		Typing.ask = PadKeyboard::ask;
		Typing.open = PadKeyboard::isOpen;
		LocalPads.all = Pads::all;
		LocalPads.current = Pads::number;
		LocalPads.rumble = Pads::shake;
		LocalPads.named = (p, button) -> PadNames.of(button, PadNames.Family.valueOf(p.family()), true);
		if (LocalPads.handed != null) return true; // the first player's window reads them all
		try {
			sdl = new SdlPads();
			System.out.println("Controllers: SDL 3");
		} catch (Throwable t) { // also a library that is missing or does not fit
			System.err.println("Controllers: SDL 3 is not available, using the game's own library (" + t + ")");
		}
		return sdl != null;
	}

	public static boolean usesSdl() { return sdl != null || LocalPads.handed != null; }

	// ---- several players on one computer

	/** Numbers for the controllers that the developer keys stand in for. SDL counts from 1. */
	private static final int PRETEND = 100_000;
	/** What the developer keys push on each of them, and which they push at the moment. */
	private static final List<Map<String, Float>> pretend = List.of(given, new HashMap<>(), new HashMap<>(), new HashMap<>());
	private static int pretending;

	/** The developer keys belong to the next of the controllers they stand in for. */
	public static void pretendNext() {
		pretend.get(pretending).clear();
		pretending = (pretending + 1) % pretend.size();
		give("b20", 0);
	}

	private static PadDevice pretended(int id) {
		int n = id - PRETEND;
		return n < 0 || n >= pretend.size() ? null : new PadDevice("Keys " + (n + 1), PadDevice.GAMEPAD, PadNames.Family.XBOX_360, true, pretend.get(n));
	}

	private static List<LocalPads.Pad> all() {
		Map<Integer, PadDevice> there = new LinkedHashMap<>();
		if (sdl != null) there.putAll(sdl.all());
		if (DEVELOPER) for (int i = 0; i < pretend.size(); i++) there.put(PRETEND + i, pretended(PRETEND + i));
		List<LocalPads.Pad> out = new ArrayList<>();
		there.forEach((id, d) -> out.add(pad(id, d)));
		return out;
	}

	private static LocalPads.Pad pad(int id, PadDevice d) {
		Set<String> plain = new HashSet<>();
		d.inputs().forEach((in, v) -> { if (v >= PadReader.DOWN) plain.add(PadWords.plain(in, d.known(), family(d))); });
		return new LocalPads.Pad(id, d.name(), d.profile(), d.family().name(), d.known(), Map.copyOf(d.inputs()), plain);
	}

	private static int number() {
		if (DEVELOPER && LocalPads.mine >= PRETEND) return LocalPads.mine;
		if (DEVELOPER && givenDevice != null && ControllerHandler.controllerActive) return PRETEND;
		return sdl == null ? LocalPads.NONE : sdl.number();
	}

	private static void shake(int id, float strength, int milliseconds) { if (sdl != null) sdl.rumble(id, strength, milliseconds); }

	private static PadDevice handed() {
		LocalPads.Pad p = LocalPads.handed.get();
		return p == null ? null : new PadDevice(p.name(), p.profile(), PadNames.Family.valueOf(p.family()), p.known(), p.inputs());
	}

	/** The controller in use, or null. */
	public static PadDevice device() {
		if (LocalPads.handed != null) return handed();
		if (DEVELOPER && LocalPads.mine >= PRETEND) return pretended(LocalPads.mine);
		if (LocalPads.mine == LocalPads.NONE) return null;
		PadDevice d = sdl == null ? null : sdl.device();
		return d != null && !(givenDevice != null && !given.isEmpty()) ? d : givenDevice != null ? givenDevice : d;
	}

	/** Called every frame, before the game looks at its input. */
	public static void frame() {
		Controls.modern = PadSettings.modern();
		if (sdl != null) {
			try {
				sdl.update(Game.elapsed, LocalPads.mine);
			} catch (Throwable t) {
				sdl = null;
				Game.reportException(new IllegalStateException("Controllers stopped working", t));
			}
		}
		PadDevice d = device();
		// Another window is in front: the controller is not for us.
		Map<String, Float> inputs = d == null || !focused() && !(DEVELOPER && (d == givenDevice || LocalPads.mine >= PRETEND)) ? Map.of() : settled(d.inputs());
		if (second >= 0 && (second -= Game.elapsed) < 0) light(0.6f, 50);
		reader.speed(Controls.modern ? PadSettings.stepSpeed() : 3);
		reader.update(inputs, d == null ? map(PadDevice.GAMEPAD, true) : map(d.profile(), d.known()), Game.elapsed);
		MousePointer.MOVES.frame(Game.elapsed);
		boolean pushed = false;
		for (float v : inputs.values()) pushed |= v >= PadReader.DOWN;
		if (pushed) {
			ControllerHandler.controllerActive = true;
			MousePointer.MOVES.pad();
		}
		MousePointer.frame();
		if (PadKeyboard.capture(inputs, reader)) {
			driver.rest();
			return;
		}
		if (LocalPads.taken.getAsBoolean()) {
			driver.rest();
			return;
		}
		if (WndPadButtons.capture(inputs)) {
			driver.rest();
			return;
		}
		if (WndPadLayout.capture(inputs, reader)) {
			driver.rest();
			return;
		}
		driver.frame(reader);
	}

	/** What is pushed, without the sticks springing back. */
	private static Map<String, Float> settled(Map<String, Float> raw) {
		Map<String, Float> out = new HashMap<>(raw);
		for (int i = 0; i < sticks.length; i++) {
			String x = "a" + 2 * i, y = "a" + (2 * i + 1);
			sticks[i].update(raw.getOrDefault(x + "+", 0f) - raw.getOrDefault(x + "-", 0f),
					raw.getOrDefault(y + "+", 0f) - raw.getOrDefault(y + "-", 0f), Game.elapsed);
			if (sticks[i].x() != 0 || sticks[i].y() != 0) continue;
			for (String end : new String[] {"+", "-"}) {
				out.remove(x + end);
				out.remove(y + end);
			}
		}
		return out;
	}

	private static boolean focused() {
		if (LocalPads.front != null) return LocalPads.front.getAsBoolean();
		try {
			return GLFW.glfwGetWindowAttrib(GLFW.glfwGetCurrentContext(), GLFW.GLFW_FOCUSED) == GLFW.GLFW_TRUE;
		} catch (Throwable t) {
			return true;
		}
	}

	public static void rumble(int milliseconds) {
		if (LocalPads.handed != null) LocalPads.shake.shake(0, 1, milliseconds);
		else if (sdl != null) sdl.rumble(1, milliseconds);
	}

	/** Seconds until the second half of {@link #refuse}, or -1. */
	private static float second = -1;

	private static void light(float strength, int milliseconds) {
		if (!Controls.modern || !ControllerHandler.controllerActive || !PadSettings.vibration()) return;
		if (LocalPads.handed != null) LocalPads.shake.shake(0, strength, milliseconds);
		else if (sdl != null) sdl.rumble(strength, milliseconds);
	}

	/** Barely more than a click: another enemy is locked on. */
	static void tick() { light(0.35f, 30); }

	/** Twice in a row: that does not work. */
	static void refuse() {
		light(0.6f, 50);
		second = 0.12f;
	}

	// ---- button maps, kept with the game's settings

	/** The button map for this kind of controller, as saved. Each preset has its own; Modern starts out as a copy of Classic. */
	public static PadMap map(String profile, boolean known) {
		return maps.computeIfAbsent(saved(profile), key -> {
			String text = GameSettings.getString(key, "", 4000);
			return PadMap.read(text.isEmpty() ? GameSettings.getString(SAVED + profile, "", 4000) : text, known);
		});
	}

	private static String saved(String profile) { return (PadSettings.modern() ? SAVED_MODERN : SAVED) + profile; }

	/** Keeps it for the next time the game starts. */
	public static void save(String profile, PadMap map) { GameSettings.put(saved(profile), map.write()); }

	/** The controller has the inventory at the bottom of the screen. */
	static PadDriver driver() { return driver; }
	/** A cell was picked, perhaps for a shot. */
	public static void aimed(int cell) { driver.shot(cell); }
	static boolean inPane() { return driver.inPane(); }

	/** The first input for this action on the controller in use, or "". */
	static String input(PadAction a) {
		PadDevice d = device();
		return d == null ? "" : map(d.profile(), d.known()).input(a, 0);
	}

	// ---- what the buttons look like

	private static final String LOOK = "spdcoop_pad_look";

	/**
	 * Whose buttons to show: what the controller says it is, unless the player has said otherwise. Null for
	 * a controller nobody knows: its buttons have numbers until the player says what it looks like.
	 */
	static PadNames.Family family(PadDevice d) {
		PadNames.Family chosen = look();
		return chosen != null ? chosen : d == null ? PadNames.Family.XBOX : d.known() || d.family() == PadNames.Family.NINTENDO ? d.family() : null;
	}

	/** The player's own choice, or null to go by the controller. */
	static PadNames.Family look() {
		try {
			return PadNames.Family.valueOf(GameSettings.getString(LOOK, ""));
		} catch (IllegalArgumentException e) {
			return null;
		}
	}

	static void look(PadNames.Family f) { GameSettings.put(LOOK, f == null ? "" : f.name()); }

	/** Codes for our actions, for where the game wants the name of a key. */
	private static final int NAMED = 9000;

	/** A code for the button that does this, or 0. */
	public static int keyFor(GameAction action) {
		PadAction a = action == SPDAction.INVENTORY ? PadAction.INVENTORY
				: action == SPDAction.QUICKSLOT_SELECTOR ? PadAction.QUICK
				: action == SPDAction.HERO_INFO ? PadAction.HERO
				: action == SPDAction.TAG_ATTACK || action == SPDAction.RIGHT_CLICK ? PadAction.ATTACK
				: action == SPDAction.TAG_ACTION ? Controls.modern && input(PadAction.ABILITY).isEmpty() ? PadAction.MODE : PadAction.ABILITY
				: action == SPDAction.JOURNAL ? PadAction.JOURNAL
				: action == SPDAction.ZOOM_IN ? PadAction.ZOOM_IN
				: action == SPDAction.ZOOM_OUT ? PadAction.ZOOM_OUT
				: action == SPDAction.LEFT_CLICK || action == SPDAction.TAG_LOOT ? PadAction.SELECT
				: action == SPDAction.BACK ? Game.scene() instanceof GameScene && !GameScene.showingWindow() ? PadAction.PAUSE : PadAction.BACK
				: null;
		boolean held = Controls.modern && a == PadAction.JOURNAL && !input(PadAction.HERO).isEmpty();
		return a == null || input(a).isEmpty() && !held ? 0 : NAMED + a.ordinal();
	}

	/** What is printed on that button, or null if the code is none of ours. */
	public static String nameOf(int code) {
		int n = code - NAMED;
		if (n < 0 || n >= PadAction.values().length) return null;
		PadDevice d = device();
		PadAction a = PadAction.values()[n];
		boolean held = Controls.modern && a == PadAction.JOURNAL && input(a).isEmpty();
		return (held ? "hold " : "") + PadNames.of(input(held ? PadAction.HERO : a), family(d), d == null || d.known());
	}

	// ---- input from elsewhere

	/** An input of the game's own library or of the developer keys, by its name in the button map. */
	public static void give(String input, float value) {
		if (givenDevice == null) givenDevice = new PadDevice("Controller", PadDevice.GAMEPAD, PadNames.Family.XBOX_360, true, given);
		Map<String, Float> given = pretend.get(pretending);
		if (value > 0.02f) given.put(input, value);
		else given.remove(input);
	}

	public static void giveAxis(int axis, float value) {
		give("a" + axis + "+", Math.max(0, value));
		give("a" + axis + "-", Math.max(0, -value));
	}

	/** The input for one of the game's own button codes, or null. */
	public static String inputFor(int key) {
		return switch (key) {
			case Input.Keys.BUTTON_A -> "b0";
			case Input.Keys.BUTTON_B -> "b1";
			case Input.Keys.BUTTON_X -> "b2";
			case Input.Keys.BUTTON_Y -> "b3";
			case Input.Keys.BUTTON_SELECT -> "b4";
			case Input.Keys.BUTTON_START -> "b6";
			case Input.Keys.BUTTON_THUMBL -> "b7";
			case Input.Keys.BUTTON_THUMBR -> "b8";
			case Input.Keys.BUTTON_L1 -> "b9";
			case Input.Keys.BUTTON_R1 -> "b10";
			case Input.Keys.BUTTON_L2 -> "a4+";
			case Input.Keys.BUTTON_R2 -> "a5+";
			case Input.Keys.DPAD_UP + 1000 -> "b11";
			case Input.Keys.DPAD_DOWN + 1000 -> "b12";
			case Input.Keys.DPAD_LEFT + 1000 -> "b13";
			case Input.Keys.DPAD_RIGHT + 1000 -> "b14";
			default -> null;
		};
	}
}
