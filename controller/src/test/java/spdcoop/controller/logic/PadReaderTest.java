package spdcoop.controller.logic;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Map;
import org.junit.jupiter.api.Test;

class PadReaderTest {
	private final PadMap map = new PadMap(true);
	private final PadReader r = new PadReader();

	@Test void aPressGoesDownOnceAndUpOnce() {
		r.update(Map.of("b0", 1f), map, 0.02f);
		assertTrue(r.pressed(PadAction.SELECT) && r.held(PadAction.SELECT));
		r.update(Map.of("b0", 1f), map, 0.02f);
		assertTrue(!r.pressed(PadAction.SELECT) && r.held(PadAction.SELECT));
		r.update(Map.of(), map, 0.02f);
		assertTrue(r.released(PadAction.SELECT) && !r.held(PadAction.SELECT));
		r.update(Map.of(), map, 0.02f);
		assertFalse(r.released(PadAction.SELECT));
	}

	@Test void aTriggerDoesNotFlicker() {
		int presses = 0;
		for (float v : new float[] {0.4f, 0.51f, 0.45f, 0.52f, 0.4f, 0.51f}) {
			r.update(Map.of("a4+", v), map, 0.02f);
			if (r.pressed(PadAction.BAG_LEFT)) presses++;
		}
		assertEquals(1, presses);
	}

	@Test void sticksAndButtonsBothMove() {
		r.update(Map.of("a0-", 0.7f, "a1+", 0.3f), map, 0.02f);
		assertEquals(-0.7f, r.axis(PadAction.MOVE_LEFT, PadAction.MOVE_RIGHT), 1e-4f);
		assertEquals(0.3f, r.axis(PadAction.MOVE_UP, PadAction.MOVE_DOWN), 1e-4f);
		r.update(Map.of("b14", 1f), map, 0.02f);
		assertEquals(1, r.axis(PadAction.MOVE_LEFT, PadAction.MOVE_RIGHT), 1e-4f);
	}

	@Test void theDPadAndTheStickCanBeToldApart() {
		r.update(Map.of("a0-", 0.9f), map, 0.02f);
		assertEquals(0, r.buttons().step(PadAction.MOVE_LEFT, PadAction.MOVE_RIGHT));
		assertEquals(-0.9f, r.stick(PadAction.MOVE_LEFT, PadAction.MOVE_RIGHT), 1e-4f);
		r.update(Map.of("a1-", 0.9f, "b14", 1f), map, 0.02f);
		assertEquals(1, r.buttons().step(PadAction.MOVE_LEFT, PadAction.MOVE_RIGHT));
		assertEquals(0, r.stick(PadAction.MOVE_LEFT, PadAction.MOVE_RIGHT), 1e-4f);
		assertEquals(-0.9f, r.stick(PadAction.MOVE_UP, PadAction.MOVE_DOWN), 1e-4f);
	}

	@Test void aHeldDirectionRepeatsInMenus() {
		int steps = 0;
		for (int i = 0; i < 60; i++) {
			r.update(Map.of("b12", 1f), map, 1 / 60f);
			steps += r.step(PadAction.MOVE_UP, PadAction.MOVE_DOWN);
		}
		assertTrue(steps >= 6 && steps <= 8, "steps " + steps);
	}

	@Test void theSpeedOfThatCanBeSet() {
		int[] steps = new int[6];
		for (int level = 1; level <= 5; level++) {
			PadReader p = new PadReader();
			p.speed(level);
			for (int i = 0; i < 60; i++) {
				p.update(Map.of("b12", 1f), map, 1 / 60f);
				steps[level] += p.step(PadAction.MOVE_UP, PadAction.MOVE_DOWN);
				assertEquals(p.step(PadAction.MOVE_UP, PadAction.MOVE_DOWN), p.buttons().step(PadAction.MOVE_UP, PadAction.MOVE_DOWN));
			}
		}
		for (int level = 2; level <= 5; level++) assertTrue(steps[level] > steps[level - 1], java.util.Arrays.toString(steps));
	}

	@Test void slotsGoRound() {
		boolean[] all = {true, true, true, true, true, true}, swapped = {false, false, false, true, true, true};
		assertEquals(0, SlotWalk.next(all, -1, -1, 1));
		assertEquals(5, SlotWalk.next(all, -1, -1, -1));
		assertEquals(1, SlotWalk.next(all, 0, 0, 1));
		assertEquals(5, SlotWalk.next(all, 0, 0, -1));
		assertEquals(2, SlotWalk.next(all, -1, 2, 1));
		assertEquals(3, SlotWalk.next(swapped, 5, 5, 1));
		assertEquals(3, SlotWalk.next(swapped, -1, 1, 1));
		assertEquals(-1, SlotWalk.next(new boolean[6], -1, 2, 1));
	}

	@Test void namesFitTheController() {
		assertEquals("A", PadNames.of("b0", PadNames.Family.XBOX, true));
		assertEquals("Cross", PadNames.of("b0", PadNames.Family.PS5, true));
		assertEquals("Create", PadNames.of("b4", PadNames.Family.PS5, true));
		assertEquals("Share", PadNames.of("b4", PadNames.Family.PS4, true));
		assertEquals("B", PadNames.of("b0", PadNames.Family.NINTENDO, true));
		assertEquals("RT", PadNames.of("a5+", PadNames.Family.XBOX, true));
		assertEquals("ZR", PadNames.of("a5+", PadNames.Family.NINTENDO, true));
		assertEquals("L stick up", PadNames.of("a1-", PadNames.Family.XBOX, true));
		assertEquals("Button 1", PadNames.of("b0", null, false));
		assertEquals("Axis 2-", PadNames.of("a1-", null, false));
	}

	@Test void theControllerIsRecognised() {
		assertEquals(PadNames.Family.PS5, PadNames.detect(6, 6, 0x54C, 0, "DualSense Wireless Controller", 5));
		assertEquals(PadNames.Family.XBOX, PadNames.detect(3, 3, 0x45E, 0, "Xbox Series X Controller", 1));
		assertEquals(PadNames.Family.NINTENDO, PadNames.detect(7, 7, 0x57E, 0, "Nintendo Switch Pro Controller", 2));
		assertEquals(PadNames.Family.PS4, PadNames.detect(1, 5, 0x54C, 0, "Wireless Controller", 0)); // only the device itself says so
		assertEquals(PadNames.Family.PS4, PadNames.detect(1, 1, 0x54C, 0, "Wireless Controller", 0));
		assertEquals(PadNames.Family.PS5, PadNames.detect(1, 1, 0, 0, "PS5 Controller", 0));
		assertEquals(PadNames.Family.XBOX, PadNames.detect(1, 0, 0x45E, 0, null, 1));
		assertEquals(PadNames.Family.XBOX_360, PadNames.detect(1, 1, 0x2DC8, 0, "8BitDo Ultimate", 1));
		assertEquals(PadNames.Family.NINTENDO, PadNames.detect(1, 1, 0x2DC8, 0, "8BitDo SN30", 2));
	}

	@Test void steamAndGameCubeButtonsAreNamedAsPrinted() {
		PadNames.Family steam = PadNames.Family.STEAM, cube = PadNames.Family.GAMECUBE;
		assertEquals("A B X Y", faces(steam));
		assertEquals("A X B Y", faces(cube));
		assertEquals("B A Y X", faces(PadNames.Family.NINTENDO));
		assertEquals("A B X Y", faces(PadNames.Family.XBOX));
		String[] in = {"b4", "b6", "b7", "b8", "b9", "b10", "b15", "b16", "b17", "b18", "b19", "a4+", "a5+"};
		String[] out = {"View", "Menu", "L3", "R3", "L1", "R1", "...", "R4", "L4", "R5", "L5", "L2", "R2"};
		for (int i = 0; i < in.length; i++) assertEquals(out[i], PadNames.of(in[i], steam, true));
		assertEquals("Z", PadNames.of("b10", cube, true));
		assertEquals("L", PadNames.of("a4+", cube, true));
	}

	private static String faces(PadNames.Family f) {
		return PadNames.of("b0", f, true) + " " + PadNames.of("b1", f, true) + " " + PadNames.of("b2", f, true) + " " + PadNames.of("b3", f, true);
	}

	@Test void steamControllersAreToldApart() {
		// What the real SDL 3.4.14 answers for each: a standard controller from Valve, with A at the bottom.
		for (int second : new int[] {0x1302, 0x1303, 0x1304, 0x1305, 0x1205}) assertEquals(PadNames.Family.STEAM, PadNames.detect(1, 1, 0x28DE, second, "Steam Controller", 1));
		for (int first : new int[] {0x1102, 0x1106, 0x1142, 0x11FF}) assertEquals(PadNames.Family.XBOX_360, PadNames.detect(1, 1, 0x28DE, first, "Steam Controller", 1));
		assertEquals(PadNames.Family.NINTENDO, PadNames.detect(7, 7, 0x28DE, 0x11FF, "Steam Virtual Gamepad", 2)); // a Switch controller through Steam
		assertEquals(PadNames.Family.STEAM, PadNames.detect(1, 1, 0x0F0D, 0x01AB, "HORIPAD STEAM", 1));
		assertEquals(PadNames.Family.GAMECUBE, PadNames.detect(11, 11, 0x057E, 0x0337, "GameCube", 1));
	}

	/** They count Y, B, A, X. Its A has to select, not its Y. */
	@Test void anUnknownSwitchControllerIsReadByItsLetters() {
		assertTrue(PadNames.switchOrder(0x20D6, "Wired Controller", 14, 4, 1));
		assertTrue(PadNames.switchOrder(0x1234, "Lic Pro Controller", 16, 4, 0));
		assertFalse(PadNames.switchOrder(0x1234, "USB Gamepad", 12, 4, 1));
		assertFalse(PadNames.switchOrder(0x045E, "Xbox Pro Controller", 14, 4, 1));
		String[] printed = {"Y", "B", "A", "X"};
		PadMap map = new PadMap(false);
		Map<String, PadAction> does = Map.of("A", PadAction.SELECT, "B", PadAction.BACK, "Y", PadAction.ATTACK, "X", PadAction.INVENTORY);
		for (int raw = 0; raw < 4; raw++) {
			String in = "b" + PadNames.fromSwitch(raw);
			assertEquals(printed[raw], PadNames.of(in, PadNames.Family.NINTENDO, false));
			assertEquals(in, map.input(does.get(printed[raw]), 0));
		}
	}

	@Test void anUnknownControllerHasLettersOnceThePlayerSaysWhatItLooksLike() {
		assertEquals("Button 1", PadNames.of("b0", null, false));
		assertEquals("A", PadNames.of("b0", PadNames.Family.XBOX, false));
		assertEquals("A", PadNames.of("b0", PadNames.Family.NINTENDO, false));
		assertEquals("Button 31", PadNames.of("b30", PadNames.Family.XBOX, false));
		// Each action's first button is called the same as on a controller that is known.
		PadMap known = new PadMap(true), other = new PadMap(false);
		for (PadAction a : PadAction.values()) {
			if (a == PadAction.MODE || known.inputs(a).isEmpty() || other.inputs(a).isEmpty()) continue;
			assertEquals(PadNames.of(known.input(a, 0), PadNames.Family.XBOX, true), PadNames.of(other.input(a, 0), PadNames.Family.XBOX, false), a.name());
		}
	}

	@Test void everyButtonHasAPicture() {
		PadMap map = new PadMap(true), other = new PadMap(false);
		for (PadNames.Family f : PadNames.Family.values()) {
			for (int b = 0; b < 26; b++) picture("b" + b, f, true);
			for (PadAction a : PadAction.values()) {
				for (String i : map.inputs(a)) picture(i, f, true);
				for (String i : other.inputs(a)) picture(i, f, false);
				for (String i : other.inputs(a)) picture(i, null, false);
			}
		}
	}

	private static void picture(String input, PadNames.Family f, boolean known) {
		int[][] g = GlyphArt.draw(input, f, known);
		assertEquals(GlyphArt.HEIGHT, g.length);
		assertTrue(g[0].length >= 9 && g[0].length <= 40, input + " is " + g[0].length + " wide");
	}
}
