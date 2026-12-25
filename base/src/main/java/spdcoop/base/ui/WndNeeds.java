package spdcoop.base.ui;

import com.shatteredpixel.shatteredpixeldungeon.ShatteredPixelDungeon;
import com.shatteredpixel.shatteredpixeldungeon.windows.WndOptions;
import java.util.List;
import java.util.stream.Collectors;

/** Says once after the game has started which mods are off, and what to install for them. */
public final class WndNeeds extends WndOptions {
	private static boolean told;

	private WndNeeds(List<Mods.Entry> off) {
		super(off.size() == 1 ? "A Mod Is Off" : off.size() + " Mods Are Off", words(off), "Show Mods", "Continue");
	}

	/** Returns whether there was something to say. The windows of further players on this computer leave it to the first. */
	public static boolean tell() {
		if (told || System.getProperty("spdcoop.split") != null) return false;
		told = true;
		List<Mods.Entry> off = Mods.off();
		if (off.isEmpty()) return false;
		ShatteredPixelDungeon.scene().addToFront(new WndNeeds(off));
		return true;
	}

	static String words(List<Mods.Entry> off) {
		return off.stream().map(e -> "_" + e.name + "_ needs _" + e.needed() + "_.").collect(Collectors.joining("\n\n"))
				+ "\n\nPut what is missing into the mods folder and start the game again.";
	}

	@Override
	protected void onSelect(int index) {
		if (index == 0) ShatteredPixelDungeon.scene().addToFront(new WndMods());
	}
}
