package spdcoop.controller.sdl;

import com.sun.jna.Pointer;
import com.sun.jna.ptr.IntByReference;
import java.io.IOException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import spdcoop.api.LocalPads;
import spdcoop.controller.logic.PadNames;

/**
 * Every controller plugged in, read with SDL 3. Known gamepads (Xbox, PlayStation, Nintendo and hundreds
 * more) report by the place of each button. Any other joystick is read by number. The one used last is
 * the one that counts. Call it from one thread only.
 */
public final class SdlPads {
	/** Seconds between looks for new controllers. */
	private static final float LOOK = 0.5f;
	private static final float USED = 0.5f;

	private static final class Open {
		int id;
		Pointer handle;
		boolean known;
		String name, profile;
		PadNames.Family family = PadNames.Family.XBOX_360;
		int axes, buttons, hats;
		/** SDL doesn't know it, and it numbers its buttons the way controllers made for the Switch do. */
		boolean nintendo;
		/** Where each axis of an unknown joystick rests. Not every one rests in the middle. */
		float[] rest;
	}

	private final Sdl3 sdl;
	private final Map<Integer, Open> open = new LinkedHashMap<>();
	private final Set<Integer> refused = new HashSet<>();
	private float look;
	private Open current;
	private Map<String, Float> inputs = Map.of();

	/** Loads and starts SDL. */
	public SdlPads() throws IOException { this(SdlLibrary.load()); }

	SdlPads(Sdl3 sdl) throws IOException {
		this.sdl = sdl;
		// SDL has no window here, so it would always think that it is in the background.
		sdl.SDL_SetHint("SDL_JOYSTICK_ALLOW_BACKGROUND_EVENTS", "1");
		sdl.SDL_SetHint("SDL_JOYSTICK_THREAD", "1");
		sdl.SDL_SetHint("SDL_NO_SIGNAL_HANDLERS", "1");
		if (sdl.SDL_Init(Sdl3.INIT_JOYSTICK | Sdl3.INIT_GAMEPAD) == 0) throw new IOException("SDL did not start: " + sdl.SDL_GetError());
	}

	/** Reads everything. Call once a frame. {@code mine} is the only controller that counts, or see {@link LocalPads}. */
	public void update(float seconds, int mine) {
		sdl.SDL_UpdateGamepads();
		if ((look -= seconds) <= 0) {
			look = LOOK;
			find();
			sdl.SDL_FlushEvents(0, 0xFFFF); // we ask, so nobody reads the events
		}
		for (Iterator<Open> i = open.values().iterator(); i.hasNext(); ) {
			Open o = i.next();
			if ((o.known ? sdl.SDL_GamepadConnected(o.handle) : sdl.SDL_JoystickConnected(o.handle)) != 0) continue;
			close(o);
			i.remove();
			if (o == current) current = null;
		}
		if (mine != LocalPads.ANY) {
			current = open.get(mine);
			inputs = current == null ? Map.of() : read(current);
			return;
		}
		if (current == null && !open.isEmpty()) current = open.values().iterator().next();
		inputs = current == null ? Map.of() : read(current);
		if (used(inputs)) {
			preferReal();
			return;
		}
		for (Open o : open.values()) {
			if (o == current) continue;
			Map<String, Float> m = read(o);
			if (!used(m)) continue;
			current = o;
			inputs = m;
			return;
		}
	}

	/**
	 * Some programs show the computer a second, pretend Xbox controller that repeats what the real one does.
	 * When another kind of controller does the same thing at the same time, that is the one in the hand.
	 */
	private void preferReal() {
		if (!current.known || current.family != PadNames.Family.XBOX && current.family != PadNames.Family.XBOX_360) return;
		for (Open o : open.values()) {
			if (o == current || !o.known || o.family == PadNames.Family.XBOX || o.family == PadNames.Family.XBOX_360) continue;
			Map<String, Float> m = read(o);
			for (Map.Entry<String, Float> e : m.entrySet()) {
				if (e.getValue() < USED || inputs.getOrDefault(e.getKey(), 0f) < USED) continue;
				current = o;
				inputs = m;
				return;
			}
		}
	}

	/** The controller in use, or null if there is none. */
	public PadDevice device() {
		return current == null ? null : new PadDevice(current.name, current.profile, current.family, current.known, inputs);
	}

	/** All that are plugged in, by their number. */
	public Map<Integer, PadDevice> all() {
		Map<Integer, PadDevice> out = new LinkedHashMap<>();
		open.forEach((id, o) -> out.put(id, new PadDevice(o.name, o.profile, o.family, o.known, o == current ? inputs : read(o))));
		return out;
	}

	/** The number of the one in use, or {@link LocalPads#NONE}. */
	public int number() { return current == null ? LocalPads.NONE : current.id; }

	/** {@code strength} from 0 to 1. */
	public void rumble(float strength, int milliseconds) { shake(current, strength, milliseconds); }

	public void rumble(int id, float strength, int milliseconds) { shake(open.get(id), strength, milliseconds); }

	private void shake(Open current, float strength, int milliseconds) {
		if (current == null) return;
		short s = (short) Math.round(Math.max(0, Math.min(1, strength)) * 0xFFFF);
		if (current.known) sdl.SDL_RumbleGamepad(current.handle, s, s, milliseconds);
		else sdl.SDL_RumbleJoystick(current.handle, s, s, milliseconds);
	}

	private static boolean used(Map<String, Float> m) {
		for (float v : m.values()) if (v >= USED) return true;
		return false;
	}

	private void find() {
		IntByReference count = new IntByReference();
		Pointer list = sdl.SDL_GetJoysticks(count);
		if (list == null) return;
		int[] ids = count.getValue() > 0 ? list.getIntArray(0, count.getValue()) : new int[0];
		sdl.SDL_free(list);
		List<Integer> there = new ArrayList<>();
		for (int id : ids) {
			there.add(id);
			if (open.containsKey(id) || refused.contains(id)) continue;
			Open o = open(id);
			if (o == null) refused.add(id);
			else open.put(id, o);
		}
		refused.retainAll(there);
	}

	private Open open(int id) {
		Open o = new Open();
		o.id = id;
		o.known = sdl.SDL_IsGamepad(id) != 0;
		if (o.known) {
			o.handle = sdl.SDL_OpenGamepad(id);
			if (o.handle == null) return null;
			o.name = sdl.SDL_GetGamepadName(o.handle);
			o.family = PadNames.detect(sdl.SDL_GetGamepadType(o.handle), sdl.SDL_GetRealGamepadType(o.handle),
					sdl.SDL_GetGamepadVendor(o.handle) & 0xFFFF, sdl.SDL_GetGamepadProduct(o.handle) & 0xFFFF, o.name, sdl.SDL_GetGamepadButtonLabel(o.handle, 0));
			Pointer mapping = sdl.SDL_GetGamepadMapping(o.handle);
			System.out.printf("Controller: %s (%04x:%04x), shown as %s, read as %s%n", o.name, sdl.SDL_GetGamepadVendor(o.handle) & 0xFFFF,
					sdl.SDL_GetGamepadProduct(o.handle) & 0xFFFF, o.family.title, mapping == null ? "?" : mapping.getString(0, "UTF-8"));
			if (mapping != null) sdl.SDL_free(mapping);
			o.profile = PadDevice.GAMEPAD;
		} else {
			o.handle = sdl.SDL_OpenJoystick(id);
			if (o.handle == null) return null;
			o.name = sdl.SDL_GetJoystickName(o.handle);
			o.profile = String.format("%04x_%04x", sdl.SDL_GetJoystickVendorForID(id) & 0xFFFF, sdl.SDL_GetJoystickProductForID(id) & 0xFFFF);
			o.axes = Math.max(0, sdl.SDL_GetNumJoystickAxes(o.handle));
			o.buttons = Math.max(0, sdl.SDL_GetNumJoystickButtons(o.handle));
			o.hats = Math.max(0, sdl.SDL_GetNumJoystickHats(o.handle));
			if (o.buttons == 0) { // some keyboards and mice say they are joysticks
				close(o);
				return null;
			}
			int vendor = sdl.SDL_GetJoystickVendorForID(id) & 0xFFFF;
			o.nintendo = PadNames.switchOrder(vendor, o.name, o.buttons, o.axes, o.hats);
			if (o.nintendo) {
				o.family = PadNames.Family.NINTENDO;
				o.profile += "_n"; // buttons chosen before this was known were numbered differently
			}
			System.out.printf("Controller: %s (%s), not known to SDL, %d buttons, %d axes, %d hats%s%n", o.name, o.profile, o.buttons, o.axes, o.hats, o.nintendo ? ", made for a Switch" : "");
			o.rest = new float[o.axes];
			for (int a = 0; a < o.axes; a++) {
				float v = part(sdl.SDL_GetJoystickAxis(o.handle, a));
				o.rest[a] = v > 0.8f ? 1 : v < -0.8f ? -1 : 0;
			}
		}
		if (o.name == null) o.name = "Controller";
		return o;
	}

	private void close(Open o) {
		if (o.known) sdl.SDL_CloseGamepad(o.handle);
		else sdl.SDL_CloseJoystick(o.handle);
	}

	private Map<String, Float> read(Open o) {
		Map<String, Float> m = new HashMap<>();
		if (o.known) {
			for (int b = 0; b < Sdl3.BUTTONS; b++) if (sdl.SDL_GetGamepadButton(o.handle, b) != 0) m.put("b" + b, 1f);
			for (int a = 0; a < Sdl3.AXES; a++) axis(m, a, part(sdl.SDL_GetGamepadAxis(o.handle, a)));
			return m;
		}
		for (int b = 0; b < o.buttons; b++) if (sdl.SDL_GetJoystickButton(o.handle, b) != 0) m.put("b" + (o.nintendo ? PadNames.fromSwitch(b) : b), 1f);
		for (int a = 0; a < o.axes; a++) {
			float v = part(sdl.SDL_GetJoystickAxis(o.handle, a));
			axis(m, a, o.rest[a] == 0 ? v : (v - o.rest[a]) / 2);
		}
		for (int h = 0; h < o.hats; h++) {
			int v = sdl.SDL_GetJoystickHat(o.handle, h);
			if ((v & 1) != 0) m.put("h" + h + "u", 1f);
			if ((v & 2) != 0) m.put("h" + h + "r", 1f);
			if ((v & 4) != 0) m.put("h" + h + "d", 1f);
			if ((v & 8) != 0) m.put("h" + h + "l", 1f);
		}
		return m;
	}

	private static float part(short v) { return Math.max(-1, v / 32767f); }

	private static void axis(Map<String, Float> m, int a, float v) {
		if (v > 0.02f) m.put("a" + a + "+", Math.min(1, v));
		else if (v < -0.02f) m.put("a" + a + "-", Math.min(1, -v));
	}
}
