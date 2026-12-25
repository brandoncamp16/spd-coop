package spdcoop.launcher;

import java.io.File;
import java.util.Locale;

/** Where the unpacked files, the settings of the launcher, the logs and other people's mods are kept. */
final class Folders {
	private Folders() {}

	static File home() {
		String own = System.getProperty("spdcoop.home");
		if (own != null) return new File(own).getAbsoluteFile();
		return home(System.getProperty("os.name"), System.getProperty("user.home"), System.getenv("APPDATA"), System.getenv("XDG_DATA_HOME"));
	}

	static File home(String os, String user, String appData, String xdg) {
		String name = os.toLowerCase(Locale.ROOT);
		if (name.startsWith("windows")) return new File(appData != null ? new File(appData) : new File(user, "AppData/Roaming"), ".spdcoop/launcher");
		if (name.startsWith("mac")) return new File(user, "Library/Application Support/spd-coop-launcher");
		return new File(xdg != null && !xdg.isEmpty() ? new File(xdg) : new File(user, ".local/share"), ".spdcoop/launcher");
	}
}
