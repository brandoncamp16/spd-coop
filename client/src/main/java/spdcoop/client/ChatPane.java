package spdcoop.client;

import com.shatteredpixel.shatteredpixeldungeon.Chrome;
import com.shatteredpixel.shatteredpixeldungeon.scenes.PixelScene;
import com.shatteredpixel.shatteredpixeldungeon.ui.Button;
import com.shatteredpixel.shatteredpixeldungeon.ui.RenderedTextBlock;
import com.shatteredpixel.shatteredpixeldungeon.ui.ScrollPane;
import com.watabou.input.ControllerHandler;
import com.watabou.noosa.TextInput;
import com.watabou.noosa.ui.Component;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.List;
import java.util.function.Consumer;
import spdcoop.api.MainButton;
import spdcoop.api.Typing;
import spdcoop.net.Protocol;

/**
 * What everyone wrote, the newest at the bottom, and a field to write in. Enter sends it. The mouse wheel goes
 * back to older lines, and new ones then do not move what is being read.
 */
final class ChatPane extends Component {
	private static final float FIELD = 14, GAP = 2;
	private final Consumer<String> send;
	/** Enter in an empty field, or null when that does nothing. */
	private final Runnable leave;
	private final ScrollPane pane;
	private final Component text;
	private final TextInput field;
	private Button write;
	/** The lines on the pane, oldest first. */
	private final Deque<RenderedTextBlock> blocks = new ArrayDeque<>();
	/** Shown instead of lines while there are none. */
	private RenderedTextBlock none;
	/** How many lines had been written when it was filled, and for which width. */
	private int shown = -1;
	private float wide = -1;

	private static class Write extends Button implements MainButton {
		@Override public boolean second() { return true; }
	}

	ChatPane(Consumer<String> send, Runnable leave) {
		this.send = send;
		this.leave = leave;
		add(pane = new ScrollPane(text = new Component()));
		add(field = new TextInput(Chrome.get(Chrome.Type.TOAST_WHITE), false, (int) PixelScene.uiCamera.zoom * 7) {
			@Override public void enterPressed() {
				String line = getText().strip();
				setText("");
				if (!line.isEmpty()) ChatPane.this.send.accept(line);
				else if (ChatPane.this.leave != null) ChatPane.this.leave.run();
			}
		});
		field.setMaxLength(Protocol.CHAT_MAX);
		// A controller has to choose the box first, but in the chat's own window there is nothing else to choose.
		if (leave == null) add(write = new Write() {
			@Override protected void onClick() { Typing.ask.accept(field); }
		});
		else Typing.ask.accept(field);
	}

	/** What one more line takes. */
	static float line() { return PixelScene.renderTextBlock("Ay", 6).height() + GAP; }

	@Override
	protected void layout() {
		if (pane == null || field == null) return;
		boolean atEnd = atEnd();
		field.setRect(x, y + height - FIELD, width, FIELD);
		if (write != null) write.setRect(x, y + height - FIELD, width, FIELD);
		if (wide != width) {
			text.clear();
			blocks.clear();
			none = null;
			shown = -1;
			wide = width;
		}
		fill(atEnd);
	}

	private boolean atEnd() { return shown < 0 || text.camera.scroll.y + pane.height() >= text.height() - 1; }

	/** Adds what is new and drops what is too old. Only once the window has its size, since the pane has a camera of its own. */
	private void fill(boolean toEnd) {
		List<String> lines = ChatLog.lines();
		int fresh = shown < 0 ? lines.size() : Math.min(lines.size(), ChatLog.added() - shown);
		shown = ChatLog.added();
		if (none != null) none.destroy();
		if (none != null) text.remove(none);
		none = null;
		for (String line : lines.subList(lines.size() - fresh, lines.size())) blocks.add(block(line));
		float gone = 0, at = 0;
		while (blocks.size() > lines.size()) {
			RenderedTextBlock old = blocks.remove();
			gone += old.height() + GAP;
			text.remove(old);
			old.destroy();
		}
		if (lines.isEmpty()) (none = block("Nobody has written anything yet.")).setPos(2, 0);
		for (RenderedTextBlock b : blocks) {
			b.setPos(2, at);
			PixelScene.align(b);
			at = b.bottom() + GAP;
		}
		if (none != null) at = none.bottom() + GAP;
		text.setSize(width, at);
		float was = text.camera.scroll.y;
		pane.setRect(x, y, width, height - FIELD - GAP); // the thumb is as long as the text allows
		pane.scrollTo(0, toEnd ? Math.max(0, at - pane.height()) : Math.max(0, was - gone));
	}

	private RenderedTextBlock block(String line) {
		RenderedTextBlock t = PixelScene.renderTextBlock(6);
		t.setHightlighting(false); // what players write is not markup
		t.text(line, (int) width - 4);
		text.add(t);
		return t;
	}

	@Override
	public synchronized void update() {
		super.update();
		if (write != null) write.visible = write.active = ControllerHandler.controllerActive;
		if (shown != ChatLog.added()) fill(atEnd());
	}
}
