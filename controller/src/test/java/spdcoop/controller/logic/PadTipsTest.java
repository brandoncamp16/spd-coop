package spdcoop.controller.logic;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.HashSet;
import java.util.List;
import org.junit.jupiter.api.Test;
import spdcoop.controller.logic.PadTips.Place;
import spdcoop.controller.logic.PadTips.Tip;

class PadTipsTest {
	private static String label(List<Tip> tips, PadAction a) {
		return tips.stream().filter(t -> t.buttons().contains(a)).map(Tip::label).findFirst().orElse(null);
	}

	@Test
	void selectSaysWhatItWouldDo() {
		assertEquals("Interact", label(PadTips.list(Place.WALKING, false, false, null, false, false, PadTips.Pane.NONE), PadAction.SELECT));
		assertEquals("Approach", label(PadTips.list(Place.WALKING, true, false, null, false, false, PadTips.Pane.NONE), PadAction.SELECT));
		assertEquals("Attack", label(PadTips.list(Place.WALKING, true, true, null, false, false, PadTips.Pane.NONE), PadAction.SELECT));
		assertEquals("Throw", label(PadTips.list(Place.AIMING, true, true, null, false, false, PadTips.Pane.NONE), PadAction.RANGED));
	}

	/** The classic controls say what they always did, whether an ability is ready or not. */
	@Test
	void classicButtonsDoOneThing() {
		for (boolean ability : new boolean[] {true, false}) {
			List<Tip> tips = PadTips.list(Place.WALKING, true, true, true, ability, false, PadTips.Pane.NONE);
			assertEquals(List.of("Attack", "Attack", "Enemy", "Ranged, hold: Choose", "Heal, hold: Choose", "Quickslots", "Inventory, hold: Quick menu",
					"Search", "Set manual", "Quick menu", "Hero", "Menu"), tips.stream().map(Tip::label).toList());
		}
	}

	@Test
	void theModeIsOnlyThereInRealTime() {
		assertEquals(null, label(PadTips.list(Place.WALKING, false, false, null, false, false, PadTips.Pane.NONE), PadAction.MODE));
		assertEquals("Menu, hold: Set manual", label(PadTips.list(Place.WALKING, false, false, true, false, true, PadTips.Pane.NONE), PadAction.PAUSE));
		assertEquals("Menu, hold: Set auto", label(PadTips.list(Place.WALKING, false, false, false, false, true, PadTips.Pane.NONE), PadAction.PAUSE));
		assertEquals("Menu", label(PadTips.list(Place.WALKING, false, false, null, false, true, PadTips.Pane.NONE), PadAction.PAUSE));
	}

	@Test
	void anAbilityThatIsReadyIsNamedFirst() {
		assertEquals("Ability", label(PadTips.list(Place.WALKING, false, false, true, true, true, PadTips.Pane.NONE), PadAction.MODE));
		assertEquals("Ability", label(PadTips.list(Place.WALKING, false, false, null, true, true, PadTips.Pane.NONE), PadAction.MODE));
	}

	/** One button must not promise two things at once, whatever the controller. */
	@Test
	void noButtonIsShownTwice() {
		for (Place p : Place.values()) for (boolean known : new boolean[] {true, false}) {
			var seen = new HashSet<String>();
			List<Tip> tips = PadTips.list(p, true, true, true, true, true, PadTips.Pane.NONE);
			assertFalse(tips.isEmpty());
			for (Tip t : tips) for (PadAction a : t.buttons()) {
				List<String> in = a.defaults(known);
				if (!in.isEmpty()) assertTrue(seen.add(in.get(0)), p + " shows " + in.get(0) + " twice");
			}
		}
	}

	@Test
	void theInventorySaysWhatXWouldDoAndWhenWaitingDoesNothing() {
		assertEquals("Quick slot on/off", label(pane(false, true, false, true), PadAction.QUICKSWAP));
		assertEquals("Quick slot on/off", label(pane(false, true, true, true), PadAction.QUICKSWAP));
		assertEquals("Take out", label(pane(true, true, true, true), PadAction.QUICKSWAP));
		assertEquals("Choose item", label(pane(true, false, false, true), PadAction.QUICKSWAP));
		assertEquals(null, label(pane(true, true, true, true), PadAction.SLOT_LEFT));
		for (boolean can : new boolean[] {true, false})
			assertEquals(!can, pane(false, true, false, can).stream().filter(t -> t.label().equals("Wait")).findFirst().orElseThrow().off());
	}

	@Test
	void theQuickslotButtonIsFadedForWhatCannotGoInOne() {
		for (Place p : new Place[] {Place.PANE, Place.BAG}) for (boolean fits : new boolean[] {true, false}) {
			List<Tip> tips = PadTips.list(p, false, false, true, false, true, new PadTips.Pane(false, true, false, fits, true));
			assertEquals(!fits, tips.stream().filter(t -> t.buttons().contains(PadAction.QUICKSWAP)).findFirst().orElseThrow().off());
		}
	}

	private static List<Tip> pane(boolean row, boolean item, boolean quick, boolean canWait) {
		return PadTips.list(Place.PANE, false, false, true, false, true, new PadTips.Pane(row, item, quick, item, canWait));
	}

	@Test
	void theLastOnesGoWhenThereIsNoRoom() {
		assertEquals(3, PadTips.fitting(List.of(10f, 10f, 10f), 5, 40));
		assertEquals(2, PadTips.fitting(List.of(10f, 10f, 10f), 5, 39));
		assertEquals(0, PadTips.fitting(List.of(10f), 5, 9));
		assertEquals(0, PadTips.fitting(List.of(), 5, 9));
	}
}
