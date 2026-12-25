package spdcoop.soundtrack;

import net.fabricmc.api.ModInitializer;
import spdcoop.base.ui.Volume;

/** Gives the settings Audio tab the volume that only this mod has something for. */
public final class EnhancedAudio implements ModInitializer {
	@Override public void onInitialize() { Volume.ambient = Ambience::slider; }
}
