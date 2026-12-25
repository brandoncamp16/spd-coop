package spdcoop.base.ui;

import com.shatteredpixel.shatteredpixeldungeon.windows.WndSettings;
import com.shatteredpixel.shatteredpixeldungeon.windows.WndTabbed;

/** Makes the tab that opens the Gameplay page. Only a class that is such a window itself may do that. */
public abstract class SettingsTabs extends WndTabbed {
	private SettingsTabs() {}

	public static Tab gameplay(WndTabbed w, GameplayTab page) {
		return w.new IconTab(TabArt.swords()) {
			@Override
			protected void select(boolean value) {
				super.select(value);
				page.visible = page.active = value;
				GameplayTab.last = value;
				if (value) WndSettings.last_index = 0;
			}
		};
	}
}
