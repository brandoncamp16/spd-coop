package spdcoop.splitscreen;

import com.shatteredpixel.shatteredpixeldungeon.ShatteredPixelDungeon;
import com.shatteredpixel.shatteredpixeldungeon.scenes.PixelScene;
import com.shatteredpixel.shatteredpixeldungeon.ui.RedButton;
import com.watabou.noosa.Group;
import net.fabricmc.api.ModInitializer;
import spdcoop.client.Identity;
import spdcoop.client.LocalPlayers;

/** What the co-op mod asks this one. */
public final class Hooks extends LocalPlayers implements ModInitializer {
	@Override public void onInitialize() { mod = this; }

	@Override public String token() { return Splitscreen.guest() ? Identity.of(Guest.shared(), Guest.name()) : null; }
	@Override public void begin(String host, int port, String password, String first) { Splitscreen.begin(host, port, password, first); }
	@Override public void hosting(int port) { Splitscreen.port(port); }
	@Override public void joined() { Splitscreen.join(); }
	@Override public void stop() { Splitscreen.stop(); }
	@Override public void refused() { Guest.refused(); }
	@Override public void say(String what) { Splitscreen.say(what); }
	@Override public boolean hurries() { return Guest.chooses(); }
	@Override public int newest() { return Splitscreen.newest(); }

	@Override
	public RedButton button(Runnable leave) {
		int here = Splitscreen.players();
		return new RedButton("Splitscreen: " + (here < 2 ? "Off" : here + " Players"), 6) {
			@Override protected void onClick() {
				leave.run();
				ShatteredPixelDungeon.scene().addToFront(new WndSplitscreen());
			}
		};
	}

	@Override
	public void dungeon(Group scene) {
		NameTag name = new NameTag();
		name.camera = PixelScene.uiCamera;
		scene.add(name);
	}
}
