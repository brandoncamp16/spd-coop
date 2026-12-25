package spdcoop.splitscreen;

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
import java.util.List;
import spdcoop.api.MainButton;
import spdcoop.api.Typing;
import spdcoop.base.ui.Heading;
import spdcoop.base.ui.Rows;
import spdcoop.client.FieldBox;
import spdcoop.net.Protocol;

/**
 * What a player who has just picked up a controller sees first, in their own part of the window: the characters that were played here
 * before and that nobody plays now, or a new one. Then they go straight into the game.
 */
public final class WndJoin extends Window {
	private static final int ROW = 17, ACROSS = 3, SHOWN = 3;
	private final int wide = Rows.window();
	private final Component rows = new Component();
	private final float top;
	private final RedButton[] heroes = new RedButton[HeroClass.values().length];
	private FieldBox.Fields fields = new FieldBox.Fields();
	private List<People.Person> people;
	/** The first of them on this page. */
	private int first;

	/** Where the controller's frame begins. */
	private abstract static class Main extends RedButton implements MainButton {
		Main(String label, int size) { super(label, size); }
	}

	public WndJoin() {
		RenderedTextBlock title = PixelScene.renderTextBlock("Join The Game", 9);
		title.hardlight(TITLE_COLOR);
		add(title);
		ColorBlock line = new ColorBlock(1, 1, 0xFF000000);
		add(line);
		top = new Rows(wide).title(title, line).bottom() + 1;
		add(rows);
		build();
	}

	private void build() {
		fields.stop();
		fields = new FieldBox.Fields();
		rows.clear();
		people = Guest.people();
		float y = top;
		// Someone who comes back most likely wants what they had in this very run.
		boolean back = !people.isEmpty() && people.get(0).level() > 0;
		if (first >= people.size()) first = 0;
		if (!people.isEmpty()) {
			y = heading("Last Played", y);
			for (int i = first; i < Math.min(first + SHOWN, people.size()); i++) {
				People.Person p = people.get(i);
				HeroClass c = HeroClass.valueOf(p.hero());
				String label = Messages.capitalize(p.name()) + ", " + (p.level() > 0 ? "level " + p.level() + ", floor " + p.depth() : Messages.titleCase(c.title()));
				RedButton b = i == first && back ? new Main(label, 6) {
					@Override protected void onClick() { go(p); }
				} : new RedButton(label, 6) {
					@Override protected void onClick() { go(p); }
				};
				b.icon(HeroSprite.avatar(c, 1));
				b.setRect(0, y, wide, ROW);
				rows.add(b);
				y += ROW + 1;
			}
			if (people.size() > SHOWN) {
				RedButton more = new RedButton("More", 6) {
					@Override protected void onClick() {
						first += SHOWN;
						build();
					}
				};
				more.setRect(0, y, wide, ROW - 3);
				rows.add(more);
				y += ROW - 2;
			}
			y = heading("New Character", y);
		} else y++;
		FieldBox name = new FieldBox(fields, "Name", Guest::name, Protocol.NAME_MAX, v -> { if (!v.isBlank()) Guest.name(v); }, false, false);
		name.setRect(0, y, wide, ROW);
		rows.add(name);
		y += ROW + 1;
		float each = (wide - ACROSS + 1f) / ACROSS;
		for (HeroClass c : HeroClass.values()) {
			int i = c.ordinal();
			RedButton b = heroes[i] = new RedButton(Messages.titleCase(c.title()), 6) {
				@Override protected void onClick() {
					Guest.hero(c);
					mark();
				}
			};
			b.icon(HeroSprite.avatar(c, 1));
			b.setRect(i % ACROSS * (each + 1), y + i / ACROSS * (ROW + 1), each, ROW);
			rows.add(b);
		}
		y += (heroes.length + ACROSS - 1) / ACROSS * (ROW + 1);
		mark();
		RedButton join = back ? new RedButton("Join", 7) {
			@Override protected void onClick() { go(null); }
		} : new Main("Join", 7) {
			@Override protected void onClick() { go(null); }
		};
		RedButton leave = new RedButton("Leave", 6) {
			@Override protected void onClick() { WndJoin.this.onBackPressed(); }
		};
		join.setRect(0, y, wide * 0.65f, ROW + 1);
		leave.setRect(join.right() + 1, y, wide - join.right() - 1, ROW + 1);
		rows.add(join);
		rows.add(leave);
		resize(wide, (int) Math.ceil(join.bottom()));
	}

	private float heading(String words, float y) {
		Heading h = new Heading(words);
		h.setRect(0, y, wide, Heading.HEIGHT);
		rows.add(h);
		return y + Heading.HEIGHT + 1;
	}

	private void mark() {
		for (int i = 0; i < heroes.length; i++) heroes[i].textColor(i == Guest.hero().ordinal() ? TITLE_COLOR : 0xFFFFFF);
	}

	/** As this one, or as what is written below if it is null. */
	private void go(People.Person p) {
		fields.stop();
		if (p != null) {
			Guest.name(p.name());
			Guest.hero(HeroClass.valueOf(p.hero()));
		}
		hide();
		Guest.chosen();
		Game.scene().addToFront(Guest.connecting());
	}

	@Override
	public synchronized void update() {
		super.update();
		if (parent != null && !people.equals(Guest.people()) && !Typing.open.getAsBoolean()) build();
	}

	@Override
	public void destroy() {
		fields.stop();
		super.destroy();
	}
}
