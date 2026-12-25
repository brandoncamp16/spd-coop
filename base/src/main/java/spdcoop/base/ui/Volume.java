package spdcoop.base.ui;

import com.shatteredpixel.shatteredpixeldungeon.SPDSettings;
import com.shatteredpixel.shatteredpixeldungeon.ui.OptionSlider;
import com.watabou.utils.GameSettings;
import java.util.function.Supplier;

/** The volume of everything together. The game's own two are multiplied by it. */
public final class Volume {
	private static final String MASTER = "spdcoop_master_vol";

	private Volume() {}

	/** From 0 to 10, like the game's own. */
	public static int master() { return GameSettings.getInt(MASTER, 10, 0, 10); }

	public static void master(int value) {
		GameSettings.put(MASTER, value);
		SPDSettings.musicVol(SPDSettings.musicVol());
		SPDSettings.SFXVol(SPDSettings.SFXVol());
	}

	/** What to multiply by. It grows like the game's own volumes do, slowly at first. */
	public static float factor() { return master() * master() / 100f; }

	public static OptionSlider masterSlider() {
		OptionSlider s = new OptionSlider("Master Volume", "0", "10", 0, 10) {
			@Override protected void onChange() { master(getSelectedValue()); }
		};
		s.setSelectedValue(master());
		return s;
	}

	/** Makes the slider for the ambience, if a mod has any. The game itself has none. */
	public static Supplier<OptionSlider> ambient = () -> null;
}
