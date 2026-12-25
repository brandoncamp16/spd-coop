package spdcoop.testkit;

import java.io.IOException;
import spdcoop.controller.sdl.SdlPads;

/** The controller library for this system is there, loads, and can be asked. No controller is needed. */
final class SdlCheck {
	private SdlCheck() {}

	static void run(ShopkeeperCheck.Report r) {
		try {
			SdlPads pads = new SdlPads();
			pads.update(1, spdcoop.api.LocalPads.ANY);
			r.check("SDL reads controllers", true, pads.all().size() + " plugged in");
		} catch (IOException | LinkageError e) {
			r.check("SDL reads controllers", false, e.toString());
		}
	}
}
