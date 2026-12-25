package spdcoop.testkit;

import com.shatteredpixel.shatteredpixeldungeon.ui.Window;
import com.watabou.noosa.Group;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.Set;
import spdcoop.api.LocalPads;
import spdcoop.splitscreen.Splitscreen;
import spdcoop.splitscreen.WndSplitscreen;

/** Players sit down with their controllers in the window for splitscreen, without a screen. */
final class SplitCheck {
	private static List<LocalPads.Pad> pads = new ArrayList<>();

	private static LocalPads.Pad pad(int id, String... down) {
		return new LocalPads.Pad(id, "Pad " + id, "gamepad", "XBOX", true, Map.of(), Set.of(down));
	}

	static void run(NetCheck.Check check) {
		var before = LocalPads.all;
		try {
			LocalPads.all = () -> pads;
			pads = List.of(pad(1), pad(2), pad(3));
			Window w = new WndSplitscreen();
			new Group().add(w);
			boolean taken = LocalPads.taken.getAsBoolean();
			int alone = Splitscreen.players();
			press(w, 1, "b0");
			int two = Splitscreen.players();
			press(w, 3, "b0");
			int three = Splitscreen.players();
			press(w, 3, "b14"); // another hero
			boolean stays = w.parent != null;
			press(w, 3, "b0"); // is there already, and goes on
			boolean goes = w.parent == null;
			int same = Splitscreen.players();
			w = new WndSplitscreen();
			new Group().add(w);
			press(w, 1, "b1");
			int left = Splitscreen.players();
			check.check("controllers join and leave the splitscreen by themselves", taken && alone == 1 && two == 2 && three == 3 && same == 3 && left == 2 && stays && goes,
					Arrays.toString(new int[] {alone, two, three, same, left}) + ", reads them " + taken + ", stays open " + stays + ", goes on " + goes);
			press(w, 3, "b1");
		} catch (Throwable t) {
			t.printStackTrace();
			check.check("controllers join and leave the splitscreen by themselves", false, t.toString());
		} finally {
			LocalPads.all = before;
		}
	}

	private static void press(Window w, int id, String button) {
		com.watabou.noosa.Game.elapsed = 0.05f;
		pads = List.of(1, 2, 3).stream().map(i -> i == id ? pad(i, button) : pad(i)).toList();
		w.update();
		pads = List.of(pad(1), pad(2), pad(3));
		for (int i = 0; i < 4; i++) w.update();
	}
}
