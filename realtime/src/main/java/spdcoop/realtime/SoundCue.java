package spdcoop.realtime;

import com.shatteredpixel.shatteredpixeldungeon.actors.Char;
import com.watabou.noosa.audio.Sample;

/**
 * Says what the game's next sound is about, where its name alone does not tell. Like {@link DropSound} these are names
 * the game does not know, so it plays nothing for them, and a host passes them on. The enhanced audio mod listens for them.
 */
public final class SoundCue {
	/** Right before the sound of the thing itself. */
	public static final String DEW = "spdcoop_cue_dew", KEY = "spdcoop_cue_key", SNEAK = "spdcoop_cue_sneak", SHARP = "spdcoop_cue_sharp", BLOOM = "spdcoop_cue_bloom";
	/** A spell that strikes with the weapon: its own sounds are left alone. */
	public static final String SPELL = "spdcoop_cue_spell";
	/** A hero hits the ground after a fall. */
	public static final String FELL = "spdcoop_cue_fell";

	/** Somebody strikes, followed by their id: what sounds next is their blow. */
	public static final String STRIKES = "spdcoop_cue_by_";

	private SoundCue() {}

	/** Only where the turns of a fight begin together. With the game's own turns the blows are apart anyway. */
	public static void strikes(Char who) { if (RealTime.active()) play(STRIKES + who.id()); }

	public static void play(String cue) { Sample.INSTANCE.play(cue); }
}
