package spdcoop.controller.sdl;

import com.sun.jna.Library;
import com.sun.jna.Pointer;
import com.sun.jna.ptr.IntByReference;

/**
 * The part of SDL 3 that reads controllers, as its headers declare it. C's {@code bool} is one byte;
 * JNA's {@code boolean} reads four, so those are bytes here, and anything but 0 is true.
 */
public interface Sdl3 extends Library {
	int INIT_JOYSTICK = 0x200, INIT_GAMEPAD = 0x2000;
	int BUTTONS = 26, AXES = 6;

	byte SDL_SetHint(String name, String value);
	byte SDL_Init(int flags);
	void SDL_Quit();
	String SDL_GetError();
	void SDL_free(Pointer memory);
	void SDL_FlushEvents(int first, int last);

	/** Also updates joysticks that are no gamepads. */
	void SDL_UpdateGamepads();
	Pointer SDL_GetJoysticks(IntByReference count);

	byte SDL_IsGamepad(int id);
	Pointer SDL_OpenGamepad(int id);
	void SDL_CloseGamepad(Pointer gamepad);
	byte SDL_GamepadConnected(Pointer gamepad);
	String SDL_GetGamepadName(Pointer gamepad);
	int SDL_GetGamepadType(Pointer gamepad);
	/** The type of the device itself, whatever its button mapping says. */
	int SDL_GetRealGamepadType(Pointer gamepad);
	short SDL_GetGamepadVendor(Pointer gamepad);
	short SDL_GetGamepadProduct(Pointer gamepad);
	/** What is printed on a face button. */
	int SDL_GetGamepadButtonLabel(Pointer gamepad, int button);
	byte SDL_GetGamepadButton(Pointer gamepad, int button);
	short SDL_GetGamepadAxis(Pointer gamepad, int axis);
	byte SDL_RumbleGamepad(Pointer gamepad, short low, short high, int milliseconds);

	Pointer SDL_OpenJoystick(int id);
	void SDL_CloseJoystick(Pointer joystick);
	byte SDL_JoystickConnected(Pointer joystick);
	String SDL_GetJoystickName(Pointer joystick);
	short SDL_GetJoystickVendorForID(int id);
	short SDL_GetJoystickProductForID(int id);
	int SDL_GetNumJoystickAxes(Pointer joystick);
	int SDL_GetNumJoystickButtons(Pointer joystick);
	int SDL_GetNumJoystickHats(Pointer joystick);
	/** How SDL reads this controller, to be freed. Null for one it doesn't know. */
	Pointer SDL_GetGamepadMapping(Pointer gamepad);
	short SDL_GetJoystickAxis(Pointer joystick, int axis);
	byte SDL_GetJoystickButton(Pointer joystick, int button);
	byte SDL_GetJoystickHat(Pointer joystick, int hat);
	byte SDL_RumbleJoystick(Pointer joystick, short low, short high, int milliseconds);
}
