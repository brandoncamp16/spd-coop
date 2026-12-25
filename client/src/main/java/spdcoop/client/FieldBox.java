package spdcoop.client;

import com.shatteredpixel.shatteredpixeldungeon.Chrome;
import com.shatteredpixel.shatteredpixeldungeon.messages.Messages;
import com.shatteredpixel.shatteredpixeldungeon.scenes.PixelScene;
import com.shatteredpixel.shatteredpixeldungeon.ui.Button;
import com.shatteredpixel.shatteredpixeldungeon.ui.RenderedTextBlock;
import com.watabou.noosa.ColorBlock;
import com.watabou.noosa.NinePatch;
import com.watabou.noosa.TextInput;
import java.util.function.Consumer;
import java.util.function.Supplier;
import spdcoop.api.Typing;

/**
 * A field shown as a dark box with a grey name and its value, or as a red button, that turns into a text box when it is
 * pressed. Only one field is ever being typed into at a time, which {@link Fields} keeps track of.
 */
public final class FieldBox extends Button {
	/** What the box being typed into tells its owner about. */
	public interface Owner {
		/** Another box is about to be typed into; finish with this one first. */
		void fieldPressed(FieldBox box);
		/** This box was finished, by pressing Enter or by another box taking over. */
		void fieldFinished(FieldBox box);
	}

	private final Owner owner;
	private final String label;
	private final Supplier<String> value;
	private final Consumer<String> set;
	private final int max;
	private final boolean masked;
	/** The red button, or null for a dark box. */
	private final NinePatch red;
	private final ColorBlock frame = new ColorBlock(1, 1, 0xFF7D8072), inside = new ColorBlock(1, 1, 0xFF24261F);
	private final RenderedTextBlock name, text;
	private TextInput field;
	private String shown = "";
	private float lastW;

	FieldBox(Owner owner, String label, Supplier<String> value, int max, Consumer<String> set) {
		this(owner, label, value, max, set, false, false);
	}

	public FieldBox(Owner owner, String label, Supplier<String> value, int max, Consumer<String> set, boolean masked, boolean button) {
		this.owner = owner;
		this.label = label;
		this.value = value;
		this.max = max;
		this.set = set;
		this.masked = masked;
		red = button ? Chrome.get(Chrome.Type.RED_BUTTON) : null;
		if (button) add(red);
		else {
			add(frame);
			add(inside);
		}
		add(name = PixelScene.renderTextBlock(label + (button ? ":" : ""), 6));
		if (!button) name.hardlight(0xB0B0A4);
		text = PixelScene.renderTextBlock(6);
		text.setHightlighting(false);
		add(text);
		refresh();
	}

	/** Shows the value again, as it is now; a masked one shows stars instead of itself. */
	void refresh() {
		String v = value.get();
		shown = v.isEmpty() ? "None" : masked ? "*".repeat(Math.min(8, v.length())) : v;
		if (red != null) shown = Messages.capitalize(shown);
		updateText();
	}

	/** As if it had been clicked. */
	public void press() { onClick(); }

	@Override
	protected void onClick() {
		if (field == null) owner.fieldPressed(this);
	}

	/** Turns the box into a text box. Called by its owner, never by the box itself. */
	void beginEdit() {
		if (field != null) return;
		name.visible = text.visible = false;
		field = new TextInput(Chrome.get(Chrome.Type.TOAST_WHITE), false, (int) PixelScene.uiCamera.zoom * 6) {
			@Override public void enterPressed() {
				endEdit();
				owner.fieldFinished(FieldBox.this);
			}
			@Override public void onChanged() {
				set.accept(getText().strip());
			}
		};
		field.setMaxLength(max);
		field.setText(value.get());
		add(field);
		layout();
		Typing.ask.accept(field);
	}

	/** Turns the text box back into the dark box, with the value that was typed in. */
	void endEdit() {
		if (field == null) return;
		remove(field);
		field.destroy();
		field = null;
		name.visible = text.visible = true;
		refresh();
	}

	@Override
	protected void layout() {
		super.layout();
		if (red != null) {
			red.size(width, height);
			red.x = x;
			red.y = y;
		}
		frame.size(width, height);
		frame.x = x;
		frame.y = y;
		inside.size(width - 2, height - 2);
		inside.x = x + 1;
		inside.y = y + 1;
		if (width != lastW) updateText();
		name.setPos(x + (red == null ? 4 : 5), y + (height - name.height()) / 2);
		PixelScene.align(name);
		text.setPos(name.right() + 2, y + (height - text.height()) / 2);
		PixelScene.align(text);
		if (field != null) field.setRect(x, y, width, height);
	}

	/** The value, cut short with an ellipsis when the box is too narrow for them. */
	private void updateText() {
		String t = shown;
		float room = width - name.width() - 9;
		text.text(t);
		if (text.width() > room) {
			int keep = t.length();
			while (keep > 0) {
				keep--;
				text.text(t.substring(0, keep) + "...");
				if (text.width() <= room) break;
			}
			if (text.width() > room) text.text("...");
		}
		lastW = width;
	}

	/** Keeps track of the one field box being typed into, so that only one text box is live at a time. */
	public static final class Fields implements Owner {
		private FieldBox live;

		@Override public void fieldPressed(FieldBox box) {
			if (live != null && live != box) live.endEdit();
			if (live != box) {
				live = box;
				box.beginEdit();
			}
		}

		@Override public void fieldFinished(FieldBox box) {
			if (live == box) live = null;
		}

		/** Finishes whatever is being typed into, if anything is. */
		public void stop() {
			if (live != null) {
				live.endEdit();
				live = null;
			}
		}
	}
}