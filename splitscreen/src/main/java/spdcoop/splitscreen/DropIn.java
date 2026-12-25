package spdcoop.splitscreen;

import com.shatteredpixel.shatteredpixeldungeon.messages.Messages;
import com.watabou.input.ControllerHandler;
import com.watabou.noosa.Game;
import java.util.List;
import spdcoop.api.LocalPads;
import spdcoop.api.Typing;

/**
 * Somebody picks up another controller while a game is on. The controllers of those who play belong to them until the game ends;
 * on any other one, the button in the middle joins, and the rest say so.
 */
final class DropIn {
	private static final String JOIN = "b6", TAKE = "b0";
	private static final Knock knock = new Knock();
	/** The controller that was asked what it wants, or {@link LocalPads#NONE}, and for how much longer. */
	private static int asked = LocalPads.NONE;
	private static float wait;

	private DropIn() {}

	/** A game begins or ends. */
	static void reset() {
		knock.forget();
		asked = LocalPads.NONE;
		Splitscreen.seats.pressed(LocalPads.all.get()); // what is down already does not count
		Prompt.hide();
	}

	/** {@code looking}: the game is what the players look at. */
	static void frame(List<LocalPads.Pad> pads, boolean looking) {
		Prompt.frame();
		if ((wait -= Game.elapsed) <= 0) asked = LocalPads.NONE;
		List<Knock.Push> all = knock.feed(Splitscreen.seats.pressed(pads), id -> Splitscreen.seats.of(id) != null, Game.elapsed);
		if (!looking || Typing.open.getAsBoolean() || LocalPads.taken.getAsBoolean()) return;
		for (Knock.Push p : all) if (Splitscreen.seats.of(p.pad().id()) == null) push(p.pad(), p.button(), pads);
	}

	private static void push(LocalPads.Pad p, String button, List<LocalPads.Pad> pads) {
		Seats.Seat without = Splitscreen.seats.without(pads);
		boolean before = asked == p.id();
		String no = Splitscreen.full();
		if (button.equals(JOIN) && no != null && (without == null || before)) {
			if (!no.isEmpty()) Prompt.show(no);
			return;
		}
		if (button.equals(JOIN) && before) {
			asked = LocalPads.NONE;
			Splitscreen.add(p);
			return;
		}
		if (button.equals(TAKE) && without != null && before) {
			asked = LocalPads.NONE;
			Seats.give(without, p);
			if (without == Splitscreen.seats.all.get(0)) {
				LocalPads.mine = p.id();
				ControllerHandler.controllerActive = true;
			}
			Prompt.hide();
			return;
		}
		if (no != null && without == null) return;
		String join = no != null ? null : "press " + LocalPads.named.apply(p, JOIN) + " to join game";
		String take = without == null ? null : "press " + LocalPads.named.apply(p, TAKE) + " to play as " + Messages.capitalize(without.name) + " with this controller";
		String both = take == null ? join : join == null ? take : take + ", or " + join;
		Prompt.show(both.substring(0, 1).toUpperCase(java.util.Locale.ROOT) + both.substring(1));
		asked = p.id();
		wait = 6;
	}
}
