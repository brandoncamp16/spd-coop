package spdcoop.base.ui;

import com.badlogic.gdx.Gdx;
import com.shatteredpixel.shatteredpixeldungeon.Assets;
import com.shatteredpixel.shatteredpixeldungeon.scenes.PixelScene;
import com.shatteredpixel.shatteredpixeldungeon.scenes.TitleScene;
import com.shatteredpixel.shatteredpixeldungeon.ui.Button;
import com.shatteredpixel.shatteredpixeldungeon.ui.Icons;
import com.shatteredpixel.shatteredpixeldungeon.ui.RedButton;
import com.shatteredpixel.shatteredpixeldungeon.ui.RenderedTextBlock;
import com.shatteredpixel.shatteredpixeldungeon.ui.Window;
import com.watabou.noosa.ColorBlock;
import com.watabou.noosa.Game;
import com.watabou.noosa.Image;
import com.watabou.noosa.audio.Sample;
import java.util.List;
import spdcoop.loader.ModChoice;

/**
 * Every mod that is installed, its version, and whether a newer one is out, with a tick to switch it on or off from the next start on.
 * One that is off for want of another says what it needs.
 */
public final class WndMods extends Window {
	private static final int ROW = 16, BUTTON = 16, GET_IT = 32;
	private static final int BACK = 0xFF34362F, GREY = 0xB0B0A4, GREEN = 0x77DD66, RED = 0xFF7766;
	private static final String SHOPKEEPER = "spdcoop-shopkeeper";
	/** Where the version and the news start, as parts of the width. */
	private static final float VERSION = 88 / 223f, NEWS = 116 / 223f;

	private final int wide = Rows.window();
	private final List<Mods.Entry> entries = Mods.installed();
	private final RenderedTextBlock[] news = new RenderedTextBlock[entries.size()];
	private final RenderedTextBlock[] names = new RenderedTextBlock[entries.size()];
	private final RedButton[] getIt = new RedButton[entries.size()];
	private final Tick[] ticks = new Tick[entries.size()];
	private final RenderedTextBlock footer;
	private final RedButton check, restart;
	private final float top, row;
	/** Null where nothing can be switched: further players on this computer play with what the first one has. */
	private final ModChoice choice = System.getProperty("spdcoop.split") == null ? Mods.choice() : null;
	/** Something to know about the last change, or null. */
	private String warning;
	private int seen = UpdateCheck.changed();

	public WndMods() {
		RenderedTextBlock title = PixelScene.renderTextBlock("Mods", 9);
		title.hardlight(TITLE_COLOR);
		add(title);
		ColorBlock line = new ColorBlock(1, 1, 0xFF000000);
		add(line);
		top = new Rows(wide).title(title, line).bottom() + 1;
		// With a lot of mods, or on a low screen, the rows move closer together.
		float room = PixelScene.uiCamera.height - 20 - top - 10 - BUTTON;
		row = Math.max(8, Math.min(ROW, (float) Math.floor(room / Math.max(1, entries.size()))));
		for (int i = 0; i < entries.size(); i++) row(i);
		float y = top + entries.size() * row + 1;
		add(footer = text("Not checked yet.", 2, y, 8, GREY));
		y += 9;
		check = new RedButton("Check Now") {
			@Override protected void onClick() { UpdateCheck.start(); }
		};
		check.setRect(0, y, wide, BUTTON);
		add(check);
		restart = new RedButton("Restart Now") {
			@Override protected void onClick() {
				ModChoice.again();
				Gdx.app.exit();
			}
		};
		restart.setRect(wide / 2f + 1, y, wide / 2f - 1, BUTTON);
		add(restart);
		resize(wide, (int) Math.ceil(y + BUTTON));
		refresh();
	}

	private void row(int i) {
		Mods.Entry e = entries.get(i);
		float y = top + i * row, high = row - 1;
		ColorBlock back = new ColorBlock(wide, high, BACK);
		back.y = y;
		add(back);
		float version = Math.round(wide * VERSION);
		boolean can = choice != null && choice.has(e.id);
		if (can) add(ticks[i] = new Tick(e.id, y, high));
		RenderedTextBlock name = names[i] = text(e.name, can ? Tick.WIDE : 5, y, high, WHITE);
		for (int keep = e.name.length() - 1; keep > 0 && name.right() > version - 2; keep--) name.text(e.name.substring(0, keep) + "...");
		if (!e.needs.isEmpty()) {
			name.hardlight(GREY);
			news[i] = text("", version, y, high, RED);
			news[i].text("Off. Needs " + e.needed(), (int) (wide - version - 2));
			news[i].setPos(version, y + (high - news[i].height()) / 2);
			PixelScene.align(news[i]);
			return;
		}
		text("v" + e.version, version, y, high, GREY);
		news[i] = text("Not Checked", Math.round(wide * NEWS), y, high, GREY);
		getIt[i] = new RedButton("Get It", 6) {
			@Override protected void onClick() { open(e.page); }
		};
		getIt[i].setRect(wide - GET_IT - 1, y + 0.5f, GET_IT, high - 1);
		add(getIt[i]);
	}

	/** What the rows say now. Called once at the start and after every check. */
	private void refresh() {
		for (int i = 0; i < entries.size(); i++) {
			Mods.Entry e = entries.get(i);
			if (ticks[i] != null) ticks[i].show();
			if (!e.needs.isEmpty()) continue;
			boolean on = choice == null || choice.on(e.id), runs = e.runs();
			names[i].hardlight(on ? WHITE : GREY);
			if (on != runs || !on) {
				news[i].text(on ? "On From Next Start" : runs ? "Off From Next Start" : "Off");
				news[i].hardlight(on != runs ? TITLE_COLOR : GREY);
				getIt[i].visible = getIt[i].active = false;
				continue;
			}
			boolean out = UpdateCheck.out(e), known = UpdateCheck.known(e);
			news[i].text(e.repo == null ? "No Update Page" : out ? "v" + UpdateCheck.latest(e) + " Is Out" : known ? "Up To Date" : UpdateCheck.checkedToday() ? "No Answer" : "Not Checked");
			news[i].hardlight(out ? TITLE_COLOR : known ? GREEN : GREY);
			getIt[i].visible = getIt[i].active = out && e.page != null;
		}
		boolean changed = choice != null && choice.changed(), now = changed && ModChoice.restarts() && Game.scene() instanceof TitleScene;
		restart.visible = restart.active = now;
		check.setRect(0, check.top(), now ? wide / 2f - 1 : wide, BUTTON);
		if (changed) footer.text(warning != null ? warning : "Changes count from the next start.");
		else footer.text((UpdateCheck.checkedToday() ? "Checked today." : "Not checked today.") + " Get It opens the download page.");
	}

	/** Switches a mod. All of the row up to the version can be pressed. */
	private final class Tick extends Button {
		static final float WIDE = 16;
		private static final float ICON = 12;

		private final String id;
		private final Image box = Icons.get(Icons.UNCHECKED);
		private final float high;

		Tick(String id, float y, float high) {
			this.id = id;
			this.high = high;
			add(box);
			setRect(0, y, wide * VERSION, high);
		}

		void show() {
			box.copy(Icons.get(choice.on(id) ? Icons.CHECKED : Icons.UNCHECKED));
			box.scale.set(Math.min(1, high / ICON));
			box.x = x + (WIDE - box.width()) / 2;
			box.y = y + (high - box.height()) / 2;
			PixelScene.align(box);
		}

		@Override
		protected void onClick() {
			Sample.INSTANCE.play(Assets.Sounds.CLICK);
			choice.set(id, !choice.on(id));
			warning = !choice.save() ? "This could not be saved." : id.equals(SHOPKEEPER) && !choice.on(id) ? "A shopkeeper who is fighting you in a saved run will be gone." : null;
			refresh();
		}
	}

	private RenderedTextBlock text(String s, float x, float y, float high, int color) {
		RenderedTextBlock t = PixelScene.renderTextBlock(6);
		t.setHightlighting(false); // names are not markup
		t.text(s);
		t.hardlight(color);
		t.setPos(x, y + (high - t.height()) / 2);
		PixelScene.align(t);
		add(t);
		return t;
	}

	private static void open(String page) {
		if (page != null) Game.platform.openURI(page);
	}

	@Override
	public void update() {
		super.update();
		if (UpdateCheck.changed() != seen) {
			seen = UpdateCheck.changed();
			refresh();
		}
	}
}
