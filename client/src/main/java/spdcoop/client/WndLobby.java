package spdcoop.client;

import com.shatteredpixel.shatteredpixeldungeon.scenes.PixelScene;
import com.shatteredpixel.shatteredpixeldungeon.ui.RedButton;
import com.shatteredpixel.shatteredpixeldungeon.ui.RenderedTextBlock;
import com.shatteredpixel.shatteredpixeldungeon.ui.Window;
import com.watabou.input.PointerEvent;
import com.watabou.noosa.ColorBlock;
import com.watabou.noosa.Image;
import com.watabou.noosa.ui.Component;
import java.util.List;
import java.util.Locale;
import spdcoop.api.MainButton;
import spdcoop.base.ui.Heading;
import spdcoop.base.ui.Rows;
import spdcoop.net.Messages;
import spdcoop.server.Lobby;

/**
 * Who is there, and a word with them, before the player goes down into the dungeon. With nobody down there yet
 * everyone waits here until they are ready, and the first player starts the game for all.
 */
public final class WndLobby extends Window {
	private static final int ROW = 17, KICK = 28, CHAT = 50, MORE_LINES = 3, BUTTON = 16, LEAVE = 70, GREY = 0xB0B0A4, GREEN = 0x44FF44;
	private final int wide = Rows.window();
	private final float top, countTop;
	private final Arrival arrival;
	private final Component rows = new Component();
	private final Heading heading = new Heading("Chat");
	private final RenderedTextBlock title, count;
	private final ChatPane chat;
	private final RedButton enter, leave;
	/** One for each row, for an operator. They stay while the rows are made anew, so that a press is never lost. */
	private final RedButton[] kick = new RedButton[Lobby.MAX_PLAYERS];
	private final String[] names = new String[kick.length];
	private Messages.Party shown;
	/** Whether the player may start the game, and whether they have said that they are ready. */
	private boolean first, ready;

	/** What a controller is on when the window opens. */
	private static class Enter extends RedButton implements MainButton {
		Enter() { super("Enter The Dungeon", 6); }
	}

	/** For when the screen makes its windows anew, as its size has changed. */
	public WndLobby() { this(Arrival.open()); }

	WndLobby(Arrival arrival) {
		this.arrival = arrival;
		title = PixelScene.renderTextBlock("Lobby", 9);
		title.hardlight(TITLE_COLOR);
		add(title);
		ColorBlock line = new ColorBlock(1, 1, 0xFF000000);
		add(line);
		top = new Rows(wide).title(title, line).bottom() + 2;
		count = PixelScene.renderTextBlock(6);
		count.hardlight(GREY);
		count.text(" ");
		countTop = title.top() + (title.height() - count.height()) / 2;
		add(count);
		add(rows);
		add(heading);
		add(chat = new ChatPane(said -> arrival.send(new Messages.Chat(said)), null));
		enter = new Enter() {
			@Override protected void onClick() {
				enable(false);
				if (!shown.waiting()) arrival.enter();
				else if (first) arrival.start();
				else arrival.ready(!ready);
			}
		};
		add(enter);
		leave = new RedButton("Leave", 6) {
			@Override protected void onClick() { WndLobby.this.onBackPressed(); }
		};
		add(leave);
		for (int i = 0; i < kick.length; i++) {
			int n = i;
			add(kick[i] = new RedButton("Kick", 6) {
				@Override protected void onClick() { if (names[n] != null) arrival.kick(names[n]); }
			});
		}
		show(arrival.party());
		PointerEvent.clearKeyboardThisPress = false;
	}

	/** The window is as high as the party needs, so everything below the rows moves with them. */
	private void show(Messages.Party now) {
		shown = now;
		List<Messages.Party.Member> party = now.members();
		title.text(now.waiting() ? "Waiting For Players" : "Lobby");
		title.setPos((wide - title.width()) / 2, title.top());
		PixelScene.align(title);
		first = !party.isEmpty() && arrival.isMe(party.get(0));
		ready = party.stream().anyMatch(m -> arrival.isMe(m) && m.ready());
		boolean all = party.stream().skip(1).allMatch(Messages.Party.Member::ready);
		enter.text(!now.waiting() ? "Enter The Dungeon" : first ? "Start Game" : ready ? "Not Ready" : "Ready");
		enter.enable(now.waiting() ? !first || all : !arrival.entering());
		count.text(party.size() + " of " + Lobby.MAX_PLAYERS + " players");
		count.setPos(wide - 4 - count.width(), countTop);
		PixelScene.align(count);
		rows.clear();
		float y = top;
		boolean op = arrival.op();
		for (int i = 0; i < kick.length; i++) {
			Messages.Party.Member m = i < party.size() ? party.get(i) : null;
			names[i] = op && m != null && !arrival.isMe(m) ? m.name() : null;
			kick[i].visible = kick[i].active = names[i] != null;
			kick[i].setRect(wide - KICK - 2, top + i * (ROW + 1) + 2, KICK, ROW - 4);
		}
		for (Messages.Party.Member m : party.subList(0, Math.min(party.size(), Lobby.MAX_PLAYERS))) {
			ColorBlock back = new ColorBlock(wide, ROW, 0xFF34362F);
			back.y = y;
			rows.add(back);
			Image face = PartyPortraits.Portrait.face(m);
			face.x = 3 + (13 - face.width()) / 2;
			face.y = y + (ROW - face.height()) / 2;
			PixelScene.align(face);
			rows.add(face);
			text(com.shatteredpixel.shatteredpixeldungeon.messages.Messages.capitalize(m.name()) + (arrival.isMe(m) ? " (you)" : ""), y + ROW / 2f, true, 0xFFFFFF);
			String is = titleCase(m.heroClass());
			boolean starts = m == party.get(0);
			if (now.waiting()) text(is + (starts ? ", starts the game" : m.ready() ? ", ready" : ", not ready yet"), y + ROW / 2f, false, m.ready() && !starts ? GREEN : GREY);
			else text(m.heroId() == 0 ? is + ", in the lobby" : is + ", level " + m.level() + ", floor " + m.depth() + (m.alive() ? "" : ", fallen"), y + ROW / 2f, false, GREY);
			y += ROW + 1;
		}
		float chatTop = y + Heading.HEIGHT + 2;
		// As high as the screen allows with this many players.
		float room = PixelScene.uiCamera.height - chrome.marginVer() - 8 - (chatTop + 2 + BUTTON);
		int chatHigh = (int) Math.max(CHAT, Math.min(room, CHAT + Math.ceil(MORE_LINES * ChatPane.line())));
		resize(wide, (int) Math.ceil(chatTop + chatHigh + 2 + BUTTON));
		heading.setRect(0, y, wide, Heading.HEIGHT);
		chat.setRect(0, chatTop, wide, chatHigh);
		enter.setRect(0, chatTop + chatHigh + 2, wide - LEAVE - 1, BUTTON);
		leave.setRect(wide - LEAVE, enter.top(), LEAVE, BUTTON);
	}

	/** "WARRIOR" as "Warrior", the way the game names classes everywhere else. */
	private static String titleCase(String cls) {
		return cls.isEmpty() ? cls : cls.substring(0, 1).toUpperCase(Locale.ROOT) + cls.substring(1).toLowerCase(Locale.ROOT);
	}

	/** A line of a row, that ends or starts at its middle. */
	private void text(String what, float middle, boolean above, int colour) {
		RenderedTextBlock t = PixelScene.renderTextBlock(6);
		t.setHightlighting(false);
		t.text(what);
		t.hardlight(colour);
		t.setPos(20, above ? middle - t.height() - 0.5f : middle + 0.5f);
		PixelScene.align(t);
		rows.add(t);
	}

	@Override
	public synchronized void update() {
		super.update();
		if (arrival.update()) WndConnecting.failed(this, arrival);
		else if (arrival.party() != shown) show(arrival.party());
		// Whoever has just picked up a controller wants to play, not to wait.
		if (LocalPlayers.mod.hurries() && !shown.waiting()) arrival.enter();
	}

	@Override
	public void onBackPressed() {
		arrival.giveUp();
		super.onBackPressed();
	}
}
