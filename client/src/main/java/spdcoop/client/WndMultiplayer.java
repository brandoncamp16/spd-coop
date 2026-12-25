package spdcoop.client;

import com.shatteredpixel.shatteredpixeldungeon.ShatteredPixelDungeon;
import com.shatteredpixel.shatteredpixeldungeon.actors.hero.HeroClass;
import com.shatteredpixel.shatteredpixeldungeon.messages.Messages;
import com.shatteredpixel.shatteredpixeldungeon.scenes.PixelScene;
import com.shatteredpixel.shatteredpixeldungeon.ui.RedButton;
import com.shatteredpixel.shatteredpixeldungeon.ui.RenderedTextBlock;
import com.shatteredpixel.shatteredpixeldungeon.windows.WndMessage;
import com.shatteredpixel.shatteredpixeldungeon.windows.WndTabbed;
import com.shatteredpixel.shatteredpixeldungeon.windows.WndTextInput;
import com.watabou.noosa.ColorBlock;
import com.watabou.noosa.ui.Component;
import com.watabou.utils.GameSettings;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;
import spdcoop.api.Difficulty;
import spdcoop.base.tutorial.Tutorials;
import spdcoop.base.ui.Choice;
import spdcoop.base.ui.Heading;
import spdcoop.base.ui.Rows;
import spdcoop.net.Protocol;
import spdcoop.realtime.Settings;
import spdcoop.server.Rules;
import spdcoop.server.RunSave;
import spdcoop.server.ServerMain;
import spdcoop.server.ws.WsConnection;

/**
 * Hosting or joining a game, on two tabs. Join lists the games joined before, which one press joins
 * again, and a new address to type in. Host says who may join, at what difficulty, on what port and
 * password, and whether the game goes on or starts anew. Fields are typed into where they are shown,
 * and only one of them is ever being typed into.
 */
public final class WndMultiplayer extends WndTabbed {
	private static final int ROW = 16, EDIT = 33, SHOWN = 4, TUTORIAL = 38;
	/** Room between the last row and the tabs. */
	private static final int END = 6;
	private static final int GREY = 0xB0B0A4, PALE = 0xE0C8C0;
	public static final String NAME = "spdcoop_name", CLASS = "spdcoop_class", ADDRESS = "spdcoop_address",
			PORT = "spdcoop_port", OPEN = "spdcoop_open", LISTED = "spdcoop_listed";
	/** Kept while the game runs, never written to disk. */
	private static String password = "";
	private static final Consumer<String> PORT_SET = v -> {
		try {
			int p = Integer.parseInt(v);
			if (p >= 1024 && p <= 65535) GameSettings.put(PORT, p);
		} catch (NumberFormatException e) {
			// keep the old one
		}
	};

	private final int wide = Rows.window();
	private final FieldBox.Fields fields = new FieldBox.Fields();
	private final Component joinPage = new Component(), hostPage = new Component();
	private final FieldBox nameBox;
	private FieldBox addressBox, portBox, passBox, portBoxHost;
	private Tab joinTab, hostTab;
	private RenderedTextBlock note;
	private String saved;

	public WndMultiplayer() {
		RenderedTextBlock title = PixelScene.renderTextBlock("Multiplayer", 9);
		title.hardlight(TITLE_COLOR);
		add(title);
		ColorBlock line = new ColorBlock(1, 1, 0xFF000000);
		add(line);
		float top = new Rows(wide).title(title, line).bottom() + 1;
		RedButton tutorial = new RedButton("Tutorial", 6) {
			@Override protected void onClick() {
				WndMultiplayer.this.hide();
				Tutorials.begin(CoopTutorial.class);
			}
		};
		tutorial.setRect(wide - TUTORIAL, 0, TUTORIAL, line.y - 1);
		add(tutorial);

		nameBox = new FieldBox(fields, "Name", WndMultiplayer::name, Protocol.NAME_MAX, v -> GameSettings.put(NAME, v), false, true);
		add(nameBox);
		HeroBox hero = new HeroBox();
		add(hero);
		top = pair(top, ROW, nameBox, hero) + 1;
		RedButton here = LocalPlayers.mod.button(() -> {
			fields.stop();
			hide();
		});
		if (here != null) {
			here.setRect(0, top, wide, ROW);
			add(here);
			top = here.bottom() + 1;
		}

		add(joinPage);
		add(hostPage);
		float joinBottom = buildJoin(top);
		float hostBottom = buildHost(top);
		// A page that is not drawn also must not take presses: hidden means no drawing and no input.
		hostPage.visible = hostPage.active = false;

		joinTab = add(new LabeledTab("Join"));
		hostTab = add(new LabeledTab("Host"));
		select(joinTab);

		resize(wide, (int) Math.ceil(Math.max(joinBottom, hostBottom)) + END);
		layoutTabs();
	}

	/** Two side by side, or one below the other on a narrow screen. Returns where they end. */
	private float pair(float y, float high, Component a, Component b) {
		if (!Rows.wide(wide)) {
			a.setRect(0, y, wide, high);
			b.setRect(0, y + high + 1, wide, high);
			return y + 2 * high + 1;
		}
		float half = (wide - 1) / 2f;
		a.setRect(0, y, half, high);
		b.setRect(half + 1, y, half, high);
		return y + high;
	}

	private float heading(Component page, String words, float y) {
		Heading h = new Heading(words);
		h.setRect(0, y, wide, Heading.HEIGHT);
		page.add(h);
		return y + Heading.HEIGHT + 2;
	}

	/** The Join page: games remembered, then a new address to type in. Returns where the page ends. */
	private float buildJoin(float top) {
		float y = heading(joinPage, "Recent Games", top);
		List<RememberedGames.Game> games = RememberedGames.all();
		if (games.isEmpty()) {
			RenderedTextBlock none = PixelScene.renderTextBlock(6);
			none.hardlight(GREY);
			none.text("Games you join are kept here, so one press joins them again.", wide - 4);
			none.setPos(2, y);
			PixelScene.align(none);
			joinPage.add(none);
			y = none.bottom() + 3;
		}
		for (RememberedGames.Game g : games.subList(0, Math.min(SHOWN, games.size()))) {
			Recent row = new Recent(g);
			row.setRect(0, y, wide - EDIT - 1, ROW + 1);
			joinPage.add(row);
			RedButton edit = new RedButton("Edit", 6) {
				@Override protected void onClick() { edit(g); }
			};
			edit.setRect(wide - EDIT, y, EDIT, ROW + 1);
			joinPage.add(edit);
			y += ROW + 2;
		}
		y = heading(joinPage, "New Address", y + 1);

		addressBox = new FieldBox(fields, "Address", WndMultiplayer::hostOnly, 100, v -> GameSettings.put(ADDRESS, v));
		portBox = new FieldBox(fields, "Port", () -> Integer.toString(port()), 5, PORT_SET);
		RedButton join = new RedButton("Join", 6) {
			@Override protected void onClick() { joinNew(); }
		};
		RedButton list = new RedButton("List Games", 6) {
			@Override protected void onClick() { look(); }
		};
		joinPage.add(addressBox);
		joinPage.add(portBox);
		joinPage.add(join);
		joinPage.add(list);
		if (Rows.wide(wide)) {
			list.setRect(wide - 43, y, 43, ROW);
			join.setRect(list.left() - 32, y, 31, ROW);
			portBox.setRect(join.left() - 49, y, 48, ROW);
			addressBox.setRect(0, y, portBox.left() - 1, ROW);
			return y + ROW;
		}
		return pair(pair(y, ROW, addressBox, portBox) + 1, ROW, join, list);
	}

	/** The Host page: who may join, at what difficulty, on what port and password, and how it goes on. */
	private float buildHost(float top) {
		float y = heading(hostPage, "Your Game", top);
		y = choice(y, new Choice(6, "Who Can Join", () -> !open() ? 0 : listed() ? 2 : 1, i -> {
			GameSettings.put(OPEN, i > 0);
			if (i > 0) GameSettings.put(LISTED, i == 2);
			refreshNote();
		}, "This Computer", "Anyone", "Anyone, Listed"));
		y = choice(y, new Choice(6, "Difficulty", () -> Settings.chosenDifficulty().ordinal(),
				i -> Settings.chooseDifficulty(Difficulty.values()[i]), "Easy", "Normal"));

		RedButton rules = new RedButton(rulesLabel(), 6) {
			@Override protected void onClick() {
				fields.stop();
				ShatteredPixelDungeon.scene().addToFront(new WndRules(() -> text(rulesLabel())));
			}
		};
		rules.setRect(0, y, wide, ROW);
		hostPage.add(rules);
		y = rules.bottom() + 1;

		portBoxHost = new FieldBox(fields, "Port", () -> Integer.toString(port()), 5, v -> {
			PORT_SET.accept(v);
			refreshNote();
		});
		hostPage.add(portBoxHost);
		passBox = new FieldBox(fields, "Password", () -> password, 64, v -> password = v, true, false);
		hostPage.add(passBox);
		y = pair(y, ROW, portBoxHost, passBox) + 3;

		note = PixelScene.renderTextBlock(6);
		note.setHightlighting(false);
		note.hardlight(GREY);
		hostPage.add(note);
		note.setPos(2, y);
		refreshNote();
		y = note.bottom() + 3;

		saved = RunSave.summary(HostProcess.save());
		RedButton cont = new Continue(saved == null ? null : rearrange(saved));
		hostPage.add(cont);
		RedButton start = new RedButton("Start New Game", 6) {
			@Override protected void onClick() { host(true); }
		};
		hostPage.add(start);
		return pair(y, 20, cont, start);
	}

	private static String rulesLabel() { return "Rules: " + (WndRules.chosen().equals(Rules.USUAL) ? "As Usual" : "Your Own"); }

	private float choice(float y, Choice c) {
		float high = c.wanted(ROW);
		c.setRect(0, y, wide, high);
		hostPage.add(c);
		return y + high + 1;
	}

	/** Goes on with the saved game, and says below that which one it is. */
	private final class Continue extends RedButton {
		private final RenderedTextBlock which;

		Continue(String run) {
			super("Continue Saved Game", 6);
			which = PixelScene.renderTextBlock(6);
			which.setHightlighting(false);
			which.text(run == null ? "None Yet" : run);
			which.hardlight(PALE);
			add(which);
			enable(run != null);
			which.alpha(run != null ? 1 : 0.3f);
		}

		@Override protected void onClick() { host(false); }

		@Override protected void layout() {
			super.layout();
			if (which == null) return;
			text.setPos(text.left(), y + height / 2 - text.height() - 1);
			PixelScene.align(text);
			which.setPos(x + (width - which.width()) / 2, y + height / 2 + 1);
			PixelScene.align(which);
		}
	}

	/** One remembered game: pressing it joins. Its name and address, and when it was last played. */
	private final class Recent extends RedButton {
		private final RememberedGames.Game game;
		private final RenderedTextBlock address, when;

		Recent(RememberedGames.Game g) {
			super(" ", 6);
			game = g;
			text.setHightlighting(false); // names are not markup
			text.text(g.name().isEmpty() ? g.host() : g.name());
			address = pale(g.address());
			when = pale(RememberedGames.playedWhen(g.lastPlayed()));
		}

		private RenderedTextBlock pale(String what) {
			RenderedTextBlock t = PixelScene.renderTextBlock(6);
			t.setHightlighting(false);
			t.text(what);
			t.hardlight(PALE);
			add(t);
			return t;
		}

		@Override protected void onClick() { join(game.host(), game.port(), game.name()); }

		@Override protected void layout() {
			super.layout();
			if (when == null) return;
			text.setPos(x + 5, y + height / 2 - text.height() - 1);
			PixelScene.align(text);
			address.setPos(x + 5, y + height / 2 + 1);
			PixelScene.align(address);
			when.setPos(x + width - 5 - when.width(), y + (height - when.height()) / 2);
			PixelScene.align(when);
		}
	}

	private void refreshNote() {
		String what;
		if (!open()) {
			what = "Hosting for this computer only, port " + port() + ".";
		} else {
			List<String> at = HostProcess.addresses();
			what = at.isEmpty() ? "Hosting on port " + port() + "."
					: "Others join at " + String.join(" or ", at) + ", port " + port() + ".";
		}
		note.text(what, wide - 4);
	}

	/** "Ann, Bob - floor 4" as "Floor 4: Ann, Bob", for the button that goes on with it. */
	private static String rearrange(String saved) {
		int dash = saved.indexOf(" - floor ");
		if (dash < 0) return saved;
		List<String> names = new ArrayList<>();
		for (String n : saved.substring(0, dash).split(", ")) names.add(Messages.capitalize(n));
		return "Floor " + saved.substring(dash + 9) + ": " + String.join(", ", names);
	}

	@Override
	protected void onClick(Tab tab) {
		fields.stop();
		refreshAll();
		joinPage.visible = joinPage.active = tab == joinTab;
		hostPage.visible = hostPage.active = tab == hostTab;
		super.onClick(tab);
	}

	private void refreshAll() {
		nameBox.refresh();
		addressBox.refresh();
		portBox.refresh();
		if (portBoxHost != null) portBoxHost.refresh();
		passBox.refresh();
		refreshNote();
	}

	private void edit(RememberedGames.Game g) {
		ShatteredPixelDungeon.scene().addToFront(new WndEditGame(g, this::reopen));
	}

	/** The list has changed under the window; open it again so the change is seen. */
	private void reopen() {
		hide();
		ShatteredPixelDungeon.scene().addToFront(new WndMultiplayer());
	}

	private void joinNew() {
		String host = hostOnly();
		if (host.isEmpty()) {
			ShatteredPixelDungeon.scene().addToFront(new WndMessage("Enter an address like 192.168.1.20."));
			return;
		}
		join(host, port(), "");
	}

	private void join(String host, int port, String name) {
		fields.stop();
		hide();
		connecting("Connecting...", host, port, name);
	}

	private static void connecting(String message, String host, int port, String name) {
		LocalPlayers.mod.begin(host, port, password, name());
		ShatteredPixelDungeon.scene().addToFront(new WndConnecting(message,
				new Arrival(() -> WsConnection.connect(host, port, 10_000), name(), password, heroClass(), List.of()),
				() -> askPassword(host, port, name),
				() -> {
					RememberedGames.played(name, host, port);
					LocalPlayers.mod.joined();
				}));
	}

	private static void askPassword(String host, int port, String name) {
		ShatteredPixelDungeon.scene().addToFront(new WndTextInput("Password", null, password, 64, false, "Join", "Cancel") {
			@Override public void onSelect(boolean ok, String text) {
				if (!ok) return;
				password = text.strip();
				connecting("Connecting...", host, port, name);
			}
		});
	}

	/** Shows which games are at the address and port, and joins the one that is chosen. */
	private void look() {
		String host = hostOnly();
		if (host.isEmpty()) {
			ShatteredPixelDungeon.scene().addToFront(new WndMessage("Enter an address like 192.168.1.20."));
			return;
		}
		int port = port();
		ShatteredPixelDungeon.scene().addToFront(new WndGames(host, port, g -> {
			if (!g.locked()) join(host, port, g.name());
			else ShatteredPixelDungeon.scene().addToFront(new WndTextInput("Password", null, password, 64, false, "Join", "Cancel") {
				@Override public void onSelect(boolean ok, String text) {
					if (!ok) return;
					password = text.strip();
					join(host, port, g.name());
				}
			});
		}));
	}

	private void host(boolean fresh) {
		fields.stop();
		int port = port();
		boolean open = open();
		String pass = password;
		String room = open && listed() ? name() + "'s game" : "";
		List<String> greetings = new ArrayList<>();
		if (open) {
			List<String> at = HostProcess.addresses();
			greetings.add(at.isEmpty() ? "Hosting on port " + port + "." : "Others can join at " + String.join(" or ", at) + ", port " + port + ".");
			if (pass.isEmpty()) greetings.add("No password is set: anyone who can reach this computer can join.");
		} else {
			greetings.add("Hosting for this computer only, port " + port + ".");
		}
		hide();
		LocalPlayers.mod.begin("127.0.0.1", port, pass, name());
		ShatteredPixelDungeon.scene().addToFront(new WndConnecting("Starting the game...",
				new Arrival(() -> WsConnection.connect("127.0.0.1", HostProcess.start(port, pass, open, room, fresh), 10_000),
						name(), pass, heroClass(), greetings),
				null, LocalPlayers.mod::joined));
	}

	@Override
	public void hide() {
		fields.stop();
		super.hide();
	}

	@Override
	public void destroy() {
		fields.stop();
		super.destroy();
	}

	public static String name() { return GameSettings.getString(NAME, "Player"); }
	private static int port() { return GameSettings.getInt(PORT, ServerMain.DEFAULT_PORT); }
	private static boolean open() { return GameSettings.getBoolean(OPEN, false); }
	/** Whether a game that others can reach also tells them that it is there. */
	private static boolean listed() { return GameSettings.getBoolean(LISTED, false); }
	private static String address() { return GameSettings.getString(ADDRESS, "localhost"); }
	/** The address as it was typed in, without a port an older version may have left in it. */
	private static String hostOnly() {
		String a = address().strip();
		int colon = a.lastIndexOf(':');
		return colon > 0 && a.indexOf(':') == colon ? a.substring(0, colon) : a;
	}

	public static HeroClass heroClass() {
		String saved = GameSettings.getString(CLASS, HeroClass.WARRIOR.name());
		for (HeroClass c : HeroClass.values()) if (c.name().equals(saved)) return c;
		return HeroClass.WARRIOR;
	}
}