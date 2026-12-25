package spdcoop.client;

import com.shatteredpixel.shatteredpixeldungeon.ShatteredPixelDungeon;
import com.shatteredpixel.shatteredpixeldungeon.scenes.PixelScene;
import com.shatteredpixel.shatteredpixeldungeon.ui.RedButton;
import com.shatteredpixel.shatteredpixeldungeon.ui.RenderedTextBlock;
import com.shatteredpixel.shatteredpixeldungeon.ui.Window;
import com.shatteredpixel.shatteredpixeldungeon.windows.WndMessage;
import java.util.Locale;

/**
 * Waits for the host to let the player in, and then {@link WndLobby} takes over. Closing the window gives up. When the host turns the player away
 * because of the password, {@link Retry} is asked for another try instead of only showing the problem.
 */
public final class WndConnecting extends Window {
	private static final int WIDTH = 120;

	/** Asks the player for the password again, after the host turned them away for it. */
	interface Retry {
		void ask();
	}

	private final Arrival arrival;
	private final Retry retry;
	private final Runnable joined;

	/** What the last one was made with. The screen makes its windows anew when its size changes. */
	private static String lastMessage;
	private static Retry lastRetry;
	private static Runnable lastJoined;

	public WndConnecting() { this(lastMessage, Arrival.open(), lastRetry, lastJoined); }

	WndConnecting(String message, Arrival arrival, Retry retry, Runnable joined) {
		this.arrival = arrival;
		this.retry = retry;
		this.joined = joined;
		lastMessage = message;
		lastRetry = retry;
		lastJoined = joined;
		RenderedTextBlock text = PixelScene.renderTextBlock(message, 8);
		text.setPos((WIDTH - text.width()) / 2, 4);
		add(text);
		RedButton cancel = new RedButton("Cancel") {
			@Override protected void onClick() { onBackPressed(); }
		};
		cancel.setRect(0, text.bottom() + 6, WIDTH, 16);
		add(cancel);
		resize(WIDTH, (int) cancel.bottom());
	}

	@Override
	public synchronized void update() {
		super.update();
		if (arrival.update()) {
			failed(this, arrival, retry);
		} else if (arrival.party() != null) {
			hide();
			if (joined != null) joined.run();
			ShatteredPixelDungeon.scene().addToFront(new WndLobby(arrival));
		}
	}

	/** Says why it did not work, if it did not. */
	static void failed(Window w, Arrival arrival) {
		failed(w, arrival, null);
	}

	private static void failed(Window w, Arrival arrival, Retry retry) {
		if (arrival.problem() == null || w.parent == null) return;
		String problem = arrival.problem();
		LocalPlayers.mod.refused();
		w.hide();
		if (retry != null && problem.toLowerCase(Locale.ROOT).contains("password")) retry.ask();
		else ShatteredPixelDungeon.scene().addToFront(new WndMessage(problem));
	}

	@Override
	public void onBackPressed() {
		arrival.giveUp();
		super.onBackPressed();
	}
}