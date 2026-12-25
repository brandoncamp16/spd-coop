package spdcoop.client;

import com.shatteredpixel.shatteredpixeldungeon.ui.RedButton;
import com.watabou.noosa.Group;

/** Further players on this computer, for the splitscreen mod to fill in. Without it there are none, and nothing here does anything. */
public class LocalPlayers {
	public static LocalPlayers mod = new LocalPlayers();

	/** What a host knows this window's player by, if they are a further one on this computer. Null for the first. */
	public String token() { return null; }

	/** The first player is on the way to a game, hosted here or not. */
	public void begin(String host, int port, String password, String first) {}

	/** The run they played alone so far is hosted at this port. */
	public void hosting(int port) {}

	/** They are in the game's lobby, so the others may come. */
	public void joined() {}

	/** They have left it, or never got there. */
	public void stop() {}

	/** The host did not let this window's player in. */
	public void refused() {}

	/** Tells the player something, whatever is on the screen. */
	public void say(String what) {}

	/** Whether this window's player goes into a game that is on without waiting in its lobby. */
	public boolean hurries() { return false; }

	/** The number of who came last. */
	public int newest() { return 2; }

	/** The way to choose who plays here, for the Multiplayer window, or null. {@code leave} closes that window. */
	public RedButton button(Runnable leave) { return null; }

	/** The dungeon's screen has been made. */
	public void dungeon(Group scene) {}
}
