package spdcoop.soundtrack;

import com.shatteredpixel.shatteredpixeldungeon.ui.CheckBox;

/** One of the three switches. */
public final class BetterBox extends CheckBox {
	private final Soundtrack.Better what;

	public BetterBox(Soundtrack.Better what) {
		super(what.title);
		this.what = what;
		checked(what.on());
	}

	@Override
	protected void onClick() {
		super.onClick();
		what.on(checked());
		Ambience.fade();
	}
}
