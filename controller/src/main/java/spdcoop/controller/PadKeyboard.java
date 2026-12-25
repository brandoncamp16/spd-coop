package spdcoop.controller;

import com.badlogic.gdx.scenes.scene2d.ui.TextField;
import com.shatteredpixel.shatteredpixeldungeon.Assets;
import com.shatteredpixel.shatteredpixeldungeon.scenes.PixelScene;
import com.shatteredpixel.shatteredpixeldungeon.ui.RenderedTextBlock;
import com.shatteredpixel.shatteredpixeldungeon.ui.Window;
import com.watabou.input.ControllerHandler;
import com.watabou.noosa.ColorBlock;
import com.watabou.noosa.Game;
import com.watabou.noosa.Group;
import com.watabou.noosa.TextInput;
import com.watabou.noosa.audio.Sample;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import spdcoop.controller.logic.KeyGrid;
import spdcoop.controller.logic.PadAction;
import spdcoop.controller.logic.PadNames;
import spdcoop.controller.logic.PadReader;
import spdcoop.controller.logic.PadWords;
import spdcoop.controller.mixin.TextInputAccess;
import spdcoop.controller.sdl.PadDevice;

/** A keyboard for whoever holds a controller. It writes into a text box, which it leaves in sight, and has the controller while it is there. */
final class PadKeyboard extends Group {
	private static final float KEY = 13, LINE = 13, PAD = 3, MOST = 220;
	private static final int BACK = 0xF0181A16, PLAIN = 0xFF34362F, WIDE = 0xFF24261F, MARKED = 0xFF7A6A28, ON = 0xFF4A5A38;

	private static PadKeyboard open;

	private final TextInput field;
	private final TextField text;
	private final KeyGrid grid = new KeyGrid();
	private final Group keys = new Group();
	private final float left, top, wide;
	private final RenderedTextBlock written;
	private String shown;
	private Set<String> before;

	/** For {@link spdcoop.api.Typing}. */
	static void ask(TextInput field) {
		if (!ControllerHandler.controllerActive || Game.scene() == null || Pads.device() == null) return;
		close();
		wanted = field;
		wait = 1;
	}

	/** A box to write into that is not on the screen yet, and how much longer to wait for it, in seconds. */
	private static TextInput wanted;
	private static float wait;

	static boolean isOpen() { return open != null && open.alive && open.parent != null; }

	private static void close() {
		if (isOpen()) open.killAndErase();
		open = null;
	}

	/** Takes what the controller does while the keyboard is open. */
	static boolean capture(Map<String, Float> inputs, PadReader pad) {
		if (wanted != null) {
			if (there(wanted)) {
				Game.scene().addToFront(open = new PadKeyboard(wanted));
				wanted = null;
			} else if ((wait -= Game.elapsed) <= 0) wanted = null;
		}
		if (open == null) return false;
		// The box is gone, or the player has gone back to a real keyboard.
		if (!isOpen() || open.parent != Game.scene() || !there(open.field) || !ControllerHandler.controllerActive) {
			close();
			return false;
		}
		open.see(inputs, pad);
		return true;
	}

	private static boolean there(TextInput field) {
		Group g = field;
		while (g.parent != null) g = g.parent;
		return g == Game.scene();
	}

	private PadKeyboard(TextInput field) {
		this.field = field;
		text = ((TextInputAccess) field).spdcoop$field();
		camera = PixelScene.uiCamera;
		wide = Math.min(MOST, camera.width - 4);
		left = (int) ((camera.width - wide) / 2);
		float high = LINE + 5 * KEY + 11 + 2 * PAD;
		// Below the box, or above it when that is where the box is.
		float at = field.camera() == null ? 0 : field.camera().cameraToScreen(0, field.bottom()).y / camera.zoom;
		top = (int) (at > camera.height - high - 2 ? 2 : camera.height - high - 2);
		ColorBlock back = new ColorBlock(wide, high, BACK);
		back.x = left;
		back.y = top;
		add(back);
		add(written = PixelScene.renderTextBlock(7));
		written.setHightlighting(false);
		add(keys);
		if (Pads.DEVELOPER && text.getStage() != null) text.getStage().setKeyboardFocus(null); // the keys are the controller
		hints(top + high - 11);
		paint();
	}

	/** What the other buttons do. */
	private void hints(float y) {
		PadDevice d = Pads.device();
		PadNames.Family family = Pads.family(d);
		String[][] all = {{"b2", "Delete"}, {"b3", "Space"}, {"a4+", "Shift"}, {"a5+", "More"}, {"b1", "Close"}, {"b6", "Done"}};
		float x = left + PAD;
		for (String[] h : all) {
			PadGlyph g = PadGlyph.of(h[0], family == null ? PadNames.Family.XBOX : family, true);
			RenderedTextBlock t = PixelScene.renderTextBlock(h[1], 5);
			if (x + (g == null ? 0 : g.width()) + t.width() > left + wide - PAD) {
				t.destroy();
				break;
			}
			if (g != null) {
				g.x = x;
				g.y = y;
				PixelScene.align(g);
				add(g);
				x += g.width() + 1;
			}
			t.setPos(x, y + (10 - t.height()) / 2);
			PixelScene.align(t);
			add(t);
			x += t.width() + 4;
		}
	}

	private void paint() {
		for (com.watabou.noosa.Gizmo g : ((spdcoop.controller.mixin.GroupAccess) keys).spdcoop$members().toArray(new com.watabou.noosa.Gizmo[0])) if (g != null) g.destroy();
		keys.clear();
		KeyGrid.Key marked = grid.marked();
		float each = (wide - 2 * PAD) / KeyGrid.WIDE;
		for (KeyGrid.Key k : grid.keys()) {
			float x = left + PAD + k.from() * each, y = top + PAD + LINE + k.row() * KEY, w = (k.to() - k.from() + 1) * each - 1;
			boolean on = k.name().equals(KeyGrid.SHIFT) && grid.upper() || k.name().equals(KeyGrid.MORE) && grid.signs();
			ColorBlock b = new ColorBlock(w, KEY - 1, k.equals(marked) ? MARKED : on ? ON : k.name().length() == 1 ? PLAIN : WIDE);
			b.x = x;
			b.y = y;
			keys.add(b);
			RenderedTextBlock t = PixelScene.renderTextBlock(k.name().length() == 1 ? 7 : 5);
			t.setHightlighting(false);
			t.text(k.name());
			if (k.equals(marked)) t.hardlight(Window.TITLE_COLOR);
			t.setPos(x + (w - t.width()) / 2, y + (KEY - 1 - t.height()) / 2);
			PixelScene.align(t);
			keys.add(t);
		}
		shown = null;
	}

	/** The end of the line, with a bar where the next letter goes. */
	private void line() {
		int at = Math.min(text.getCursorPosition(), text.getText().length());
		String now = text.getText().substring(0, at) + "|" + text.getText().substring(at);
		if (now.equals(shown)) return;
		shown = now;
		String s = now.replace('\n', ' ');
		written.text(s);
		while (written.width() > wide - 2 * PAD && s.length() > 1) {
			s = s.indexOf('|') > s.length() / 2 ? s.substring(1) : s.substring(0, s.length() - 1);
			written.text(s);
		}
		written.setPos(left + (wide - written.width()) / 2, top + PAD + (LINE - written.height()) / 2);
		PixelScene.align(written);
	}

	private void see(Map<String, Float> inputs, PadReader pad) {
		line();
		PadDevice d = Pads.device();
		Set<String> now = new HashSet<>();
		if (d != null) for (Map.Entry<String, Float> e : inputs.entrySet()) if (e.getValue() >= PadReader.DOWN) now.add(PadWords.plain(e.getKey(), d.known(), Pads.family(d)));
		Set<String> fresh = new HashSet<>(now);
		// What opened the keyboard is still down.
		fresh.removeAll(before == null ? now : before);
		before = now;
		int dx = pad.step(PadAction.MOVE_LEFT, PadAction.MOVE_RIGHT), dy = pad.step(PadAction.MOVE_UP, PadAction.MOVE_DOWN);
		if (dx != 0 || dy != 0) {
			grid.move(dx, dx != 0 ? 0 : dy);
			paint();
		}
		if (fresh.contains("b1")) close();
		else if (fresh.contains("b6")) done();
		else if (fresh.contains("b0")) press(grid.marked().name());
		else if (fresh.contains("b2")) press(KeyGrid.DELETE);
		else if (fresh.contains("b3")) press(KeyGrid.SPACE);
		else if (fresh.contains("a4+")) press(KeyGrid.SHIFT);
		else if (fresh.contains("a5+")) press(KeyGrid.MORE);
		else if (fresh.contains("b9")) text.setCursorPosition(Math.max(0, text.getCursorPosition() - 1));
		else if (fresh.contains("b10")) text.setCursorPosition(Math.min(text.getText().length(), text.getCursorPosition() + 1));
	}

	private void press(String key) {
		Sample.INSTANCE.play(Assets.Sounds.CLICK, 0.6f);
		int at = Math.min(text.getCursorPosition(), text.getText().length());
		String was = text.getText();
		switch (key) {
			case KeyGrid.DONE -> done();
			case KeyGrid.SHIFT -> { grid.shift(); paint(); }
			case KeyGrid.MORE -> { grid.more(); paint(); }
			case KeyGrid.DELETE -> {
				if (at == 0) return;
				text.setText(was.substring(0, at - 1) + was.substring(at));
				text.setCursorPosition(at - 1);
			}
			default -> {
				text.setText(was.substring(0, at) + (key.equals(KeyGrid.SPACE) ? " " : key) + was.substring(at));
				text.setCursorPosition(Math.min(at + 1, text.getText().length()));
			}
		}
	}

	/** As Enter does. Where Enter begins a new line, the window's own buttons go on. */
	private void done() {
		TextInput f = field;
		boolean lines = text instanceof com.badlogic.gdx.scenes.scene2d.ui.TextArea;
		close();
		if (!lines) f.enterPressed();
	}
}
