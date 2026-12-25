package spdcoop.soundtrack;

import com.shatteredpixel.shatteredpixeldungeon.SPDSettings;
import com.shatteredpixel.shatteredpixeldungeon.ui.OptionSlider;
import com.watabou.utils.GameSettings;
import spdcoop.base.ui.Volume;

/** The volume of the ambience, a third one beside the game's own for music and for sounds. */
public final class Ambience {
	private static final String KEY = "spdcoop_ambient_vol";

	private Ambience() {}

	/** From 0 to 10, like the game's own. It went by the music's volume once, and so begins where that is now. */
	private static int chosen() {
		if (!GameSettings.contains(KEY)) GameSettings.put(KEY, SPDSettings.musicVol());
		return GameSettings.getInt(KEY, 10, 0, 10);
	}

	/** What to play it at. It grows like the game's own volumes do, slowly at first. */
	static float volume() { return chosen() * chosen() / 100f * Volume.factor(); }

	private static OptionSlider shown;

	static OptionSlider slider() {
		shown = new OptionSlider("Ambient Volume", "0", "10", 0, 10) {
			@Override protected void onChange() { GameSettings.put(KEY, getSelectedValue()); }
		};
		shown.setSelectedValue(chosen());
		return shown;
	}

	/** The slider is faded while better ambience is off: the game has none of its own to adjust. */
	public static void fade() { if (shown != null) shown.enable(Soundtrack.Better.AMBIENCE.on()); }
}
