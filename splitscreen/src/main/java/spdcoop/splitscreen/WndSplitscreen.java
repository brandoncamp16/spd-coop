package spdcoop.splitscreen;

import com.shatteredpixel.shatteredpixeldungeon.ShatteredPixelDungeon;
import com.shatteredpixel.shatteredpixeldungeon.actors.hero.HeroClass;
import com.shatteredpixel.shatteredpixeldungeon.messages.Messages;
import com.shatteredpixel.shatteredpixeldungeon.scenes.PixelScene;
import com.shatteredpixel.shatteredpixeldungeon.sprites.HeroSprite;
import com.shatteredpixel.shatteredpixeldungeon.ui.RedButton;
import com.shatteredpixel.shatteredpixeldungeon.ui.RenderedTextBlock;
import com.shatteredpixel.shatteredpixeldungeon.ui.Window;
import com.watabou.noosa.ColorBlock;
import com.watabou.noosa.Game;
import com.watabou.noosa.ui.Component;
import com.watabou.utils.GameSettings;
import java.util.List;
import java.util.Map;
import java.util.Set;
import spdcoop.api.LocalPads;
import spdcoop.api.Typing;
import spdcoop.base.ui.Choice;
import spdcoop.base.ui.Rows;
import spdcoop.client.FieldBox;
import spdcoop.client.WndMultiplayer;
import spdcoop.net.Protocol;

/**
 * Who plays on this computer. Every controller is read by itself here: its lower button sits its player down, and then
 * it changes that player's hero and name. The mouse can do the same.
 */
public final class WndSplitscreen extends Window {
	private static final int ROW = 15, HEAD = 12, CARD = HEAD + 3 * (ROW + 1), GREY = 0xB0B0A4, PALE = 0x77776E;

	private final int wide = Rows.window();
	private final Component rows = new Component();
	private final float top;
	private FieldBox.Fields fields = new FieldBox.Fields();
	/** Gets the next controller that presses its lower button. */
	private Seats.Seat waiting;
	/** Whose name is being written with a controller. */
	private boolean typing;

	private static Seats seats() { return Splitscreen.seats; }

	public WndSplitscreen() {
		RenderedTextBlock title = PixelScene.renderTextBlock("Splitscreen", 9);
		title.hardlight(TITLE_COLOR);
		add(title);
		ColorBlock line = new ColorBlock(1, 1, 0xFF000000);
		add(line);
		top = new Rows(wide).title(title, line).bottom() + 2;
		add(rows);
		if (seats().all.isEmpty()) {
			Seats.Seat first = new Seats.Seat(WndMultiplayer.name(), WndMultiplayer.heroClass().name());
			seats().all.add(first);
			int now = LocalPads.current.get();
			if (com.watabou.input.ControllerHandler.controllerActive) for (LocalPads.Pad p : LocalPads.all.get()) if (p.id() == now) Seats.give(first, p);
		}
		seats().all.get(0).name = WndMultiplayer.name();
		seats().all.get(0).hero = WndMultiplayer.heroClass().name();
		seats().pressed(LocalPads.all.get()); // what is down already does not count
		build();
		LocalPads.taken = () -> parent != null && alive && !Typing.open.getAsBoolean();
	}

	private void build() {
		fields.stop();
		fields = new FieldBox.Fields();
		rows.clear();
		float each = (wide - 1) / 2f, y = top;
		for (int i = 0; i < Seats.MOST; i++) {
			// Everybody is where their part of the window will be.
			float x = i % 2 * (each + 1), up = top + i / 2 * (CARD + 1);
			ColorBlock back = new ColorBlock(each, CARD, 0xFF24261F);
			back.x = x;
			back.y = up;
			rows.add(back);
			if (i >= seats().all.size()) {
				boolean next = i == seats().all.size();
				text("Player " + (i + 1), x + each / 2, up + CARD / 2f - 7, next ? GREY : PALE);
				if (next) text("Press A To Join", x + each / 2, up + CARD / 2f + 4, TITLE_COLOR);
				continue;
			}
			Seats.Seat s = seats().all.get(i);
			boolean first = i == 0;
			text("Player " + (i + 1), x + each / 2, up + HEAD / 2f, 0xFFFFFF);
			FieldBox name = new FieldBox(fields, "Name", () -> s.name, Protocol.NAME_MAX, v -> name(s, v), false, false);
			RedButton hero = new RedButton(Messages.titleCase(cls(s).title()), 6) {
				@Override protected void onClick() { turn(s, 1); }
			};
			hero.icon(HeroSprite.avatar(cls(s), 1));
			RedButton pad = new RedButton(waiting == s ? "Press A On It" : s.called.isEmpty() ? "Keyboard And Mouse" : s.called, 6) {
				@Override protected void onClick() {
					if (first && !s.called.isEmpty()) {
						s.pad = LocalPads.NONE;
						s.called = "";
					} else waiting = waiting == s ? null : s;
					build();
				}
			};
			if (waiting == s) pad.textColor(TITLE_COLOR);
			else if (!s.called.isEmpty() && LocalPads.all.get().stream().noneMatch(p -> p.id() == s.pad)) pad.textColor(PALE);
			rows.add(name);
			rows.add(hero);
			rows.add(pad);
			name.setRect(x + 1, up + HEAD, each - 2, ROW);
			hero.setRect(x + 1, name.bottom() + 1, each - 2, ROW);
			pad.setRect(x + 1, hero.bottom() + 1, each - 2, ROW);
			if (first) continue;
			RedButton gone = new RedButton("X", 6) {
				@Override protected void onClick() { stand(s); }
			};
			gone.setRect(x + each - HEAD, up + 1, HEAD - 1, HEAD - 2);
			rows.add(gone);
		}
		y += 2 * (CARD + 1);
		Choice how = new Choice(6, "Two Players", () -> Splitscreen.stacked() ? 0 : 1, i -> Splitscreen.stacked(i == 0), "Horizontal", "Vertical");
		rows.add(how);
		how.setRect(0, y + 1, wide, how.wanted(16));
		y = how.bottom() + 3;
		RenderedTextBlock help = PixelScene.renderTextBlock(6);
		help.hardlight(GREY);
		help.text("A joins, and A again goes on. Left and right: hero. Y: name. LB and RB: who played here before. B leaves. On a Nintendo controller A is B, and Y is X.", wide - 4);
		help.setPos(2, y);
		PixelScene.align(help);
		rows.add(help);
		RedButton done = new RedButton("Done", 6) {
			@Override protected void onClick() { WndSplitscreen.this.onBackPressed(); }
		};
		done.setRect(0, help.bottom() + 3, wide, 16);
		rows.add(done);
		resize(wide, (int) Math.ceil(done.bottom()));
	}

	/** With its middle there. */
	private void text(String what, float x, float y, int colour) {
		RenderedTextBlock t = PixelScene.renderTextBlock(what, 6);
		t.hardlight(colour);
		t.setPos(x - t.width() / 2, y - t.height() / 2);
		PixelScene.align(t);
		rows.add(t);
	}

	private static HeroClass cls(Seats.Seat s) {
		for (HeroClass c : HeroClass.values()) if (c.name().equals(s.hero)) return c;
		return HeroClass.WARRIOR;
	}

	private static void name(Seats.Seat s, String to) {
		if (to.isBlank()) return;
		s.name = to;
		if (s == seats().all.get(0)) GameSettings.put(WndMultiplayer.NAME, to);
	}

	private void turn(Seats.Seat s, int by) {
		HeroClass[] all = HeroClass.values();
		s.hero = all[Math.floorMod(cls(s).ordinal() + by, all.length)].name();
		if (s == seats().all.get(0)) GameSettings.put(WndMultiplayer.CLASS, s.hero);
		build();
	}

	/** The next or the last of the characters that were played here before. */
	private void known(Seats.Seat s, int by) {
		if (s == seats().all.get(0)) return;
		java.util.List<People.Person> all = Splitscreen.people().free(0, seats().all.stream().filter(o -> o != s).map(o -> o.name).toList());
		if (all.isEmpty()) return;
		int now = -1;
		for (int i = 0; i < all.size(); i++) if (all.get(i).is(s.name)) now = i;
		People.Person p = all.get(now < 0 ? by > 0 ? 0 : all.size() - 1 : Math.floorMod(now + by, all.size()));
		s.name = p.name();
		s.hero = p.hero();
		build();
	}

	private void stand(Seats.Seat s) {
		Splitscreen.keep();
		seats().all.remove(s);
		if (waiting == s) waiting = null;
		build();
	}

	@Override
	public synchronized void update() {
		super.update();
		if (parent == null || !alive) return;
		if (typing) {
			if (Typing.open.getAsBoolean()) return;
			typing = false;
			LocalPads.mine = LocalPads.ANY;
			seats().pressed(LocalPads.all.get());
			build();
			return;
		}
		if (Typing.open.getAsBoolean()) return;
		List<LocalPads.Pad> pads = LocalPads.all.get();
		boolean changed = seats().replug(pads);
		for (Map.Entry<LocalPads.Pad, Set<String>> e : seats().pressed(pads).entrySet()) {
			LocalPads.Pad p = e.getKey();
			Set<String> down = e.getValue();
			Seats.Seat s = seats().of(p.id());
			if (down.contains("b0")) seats().ask(p);
			if (s == null) continue;
			if (down.contains("b6") || down.contains("b0") && waiting == null || down.contains("b1") && s == seats().all.get(0)) {
				onBackPressed();
				return;
			}
			if (down.contains("b1")) {
				stand(s);
				return;
			}
			if (down.contains("b3")) {
				write(s, p);
				return;
			}
			if (down.contains("b9")) known(s, -1);
			else if (down.contains("b10")) known(s, 1);
			if (down.contains("b13") || down.contains("a0-")) turn(s, -1);
			else if (down.contains("b14") || down.contains("a0+")) turn(s, 1);
		}
		if (waiting != null) {
			// Anybody's will do here, also one that has a player already.
			for (LocalPads.Pad p : pads) {
				if (!seats().asks(p.id())) continue;
				Seats.Seat before = seats().of(p.id());
				if (before != null && before != waiting) {
					before.pad = waiting.pad;
					before.called = waiting.called;
				}
				Seats.give(waiting, p);
				waiting = null;
				seats().answered();
				changed = true;
				break;
			}
		} else {
			for (LocalPads.Pad p : seats().joining(pads, Game.elapsed)) {
				if (seats().all.size() >= Seats.MOST) break;
				Seats.give(Splitscreen.sit(seats().all.size() + 1), p);
				changed = true;
			}
		}
		if (changed) build();
	}

	/** The player writes their name with their own controller. */
	private void write(Seats.Seat s, LocalPads.Pad p) {
		LocalPads.mine = p.id();
		com.watabou.input.ControllerHandler.controllerActive = true;
		typing = true;
		names(s).press();
	}

	private FieldBox names(Seats.Seat s) {
		int n = seats().all.indexOf(s);
		for (com.watabou.noosa.Gizmo g : ((spdcoop.client.mixin.MembersAccess) rows).spdcoop$all()) if (g instanceof FieldBox f && n-- == 0) return f;
		throw new IllegalStateException();
	}

	@Override
	public void onBackPressed() {
		fields.stop();
		Splitscreen.keep();
		hide();
		ShatteredPixelDungeon.scene().addToFront(new WndMultiplayer());
	}

	@Override
	public void destroy() {
		fields.stop();
		if (typing) LocalPads.mine = LocalPads.ANY;
		super.destroy();
	}
}
