package spdcoop.soundtrack;

import java.util.EnumSet;
import java.util.List;
import java.util.Set;

/**
 * The recordings. Their files are already levelled, so no volume needs to be corrected in the code: the
 * loudest moment of each is equally loud, except for a few that are meant to stay in the background
 * ({@code keep_lower}, {@code bass_sounds_two, _three, _four, _six}, {@code bass_slide} and {@code scratchy}: 11 to 12 dB below).
 * From {@code piano} to {@code playing_with_my_foot} it is 5 dB below: quiet recordings, none of them played quieter than recorded.
 */
enum Clip {
	SILENT("silent_ambience", 8.87f),
	MENU("menu_ambience", 34.94f, 3),
	KEEP_LOWER("keep_lower", 46.89f, 3),
	RATTLING("rattling", 8.32f, 3),
	MINECRAFT_END("minecraft_end", 30.33f, 3),
	BROKEN_PIANO("broken_piano", 6.54f, 3),
	HOLLOW_SCREAMS("hollow_screams", 13.9f, 3),
	BASS_SOUNDS("bass_sounds", 26.53f, 3),
	BASS_SOUNDS_2("bass_sounds_two", 21.07f, 3),
	BASS_SOUNDS_3("bass_sounds_three", 10.83f, 3),
	BASS_SOUNDS_4("bass_sounds_four", 20.48f, 3),
	BASS_SOUNDS_6("bass_sounds_six", 29.31f, 3),
	BASS_SOUNDS_7("bass_sounds_seven", 16.81f, 3),
	BASS_SOUNDS_8("bass_sounds_eight", 17.96f, 3),
	BASS_SLIDE("bass_slide", 17.62f, 3),
	SCRATCHY("scratchy", 9.64f, 3),
	NAPKINS("napkins", 16f, 3),
	PIANO("piano", 6.95f, 3),
	DARK_BELLS("dark_bells", 7.16f, 3),
	PIPE_ORGAN("pipe_organ", 25.81f, 3),
	FLUTE("flute", 26.23f, 3),
	SAME_NOTE("same_note", 23.5f, 3),
	WEIRD_PERCUSSION("weird_percussion", 25.94f, 3),
	BOWSERS_CASTLE("bowsers_castle", 26.53f, 3),
	CANT_PLAY_PIANO("cant_play_piano", 15.48f, 3),
	PLAYING_WITH_MY_FOOT("playing_with_my_foot", 8.02f, 3),
	/** Slowed, damaged bits of the boss's music. There is no clean take of them, nor should there be. */
	BOSS_PIECE_1("boss_piece_one", 6f),
	BOSS_PIECE_2("boss_piece_two", 6f),
	BOSS_PIECE_3("boss_piece_three", 6f),
	BOSS_PIECE_4("boss_piece_four", 6f),
	BOSS_PIECE_5("boss_piece_five", 6f),
	BOSS_PIECE_6("boss_piece_six", 6f),
	BUILD_UP("boss_build_up", 31.75f),
	BOSS("boss_music", 103.33f),
	GRASS("grass", 10.45f);

	/** What comes and goes over the silent ambience in the dungeon. */
	static final List<Clip> OVERLAYS = List.of(MENU, KEEP_LOWER, RATTLING, MINECRAFT_END, BROKEN_PIANO, HOLLOW_SCREAMS,
			BASS_SOUNDS, BASS_SOUNDS_2, BASS_SOUNDS_3, BASS_SOUNDS_4, BASS_SOUNDS_6, BASS_SOUNDS_7, BASS_SOUNDS_8, BASS_SLIDE,
			SCRATCHY, NAPKINS, PIANO, DARK_BELLS, PIPE_ORGAN, FLUTE, SAME_NOTE, WEIRD_PERCUSSION, BOWSERS_CASTLE, CANT_PLAY_PIANO,
			PLAYING_WITH_MY_FOOT, BOSS_PIECE_1, BOSS_PIECE_2, BOSS_PIECE_3, BOSS_PIECE_4, BOSS_PIECE_5, BOSS_PIECE_6);

	/** These are only ever heard damaged, so there is no file of their clean take. */
	private static final Set<Clip> NEVER_CLEAN = EnumSet.of(PIANO, DARK_BELLS, PIPE_ORGAN, FLUTE, SAME_NOTE, WEIRD_PERCUSSION,
			BOWSERS_CASTLE, CANT_PLAY_PIANO, PLAYING_WITH_MY_FOOT);

	private static final String[] TAKES = {"", "_corrupt_one", "_corrupt_two", "_corrupt_three"};

	private final String name;
	final float seconds;
	/** How many damaged takes there are besides the clean one, all of the same length. */
	final int corrupted;

	Clip(String name, float seconds) { this(name, seconds, 0); }

	Clip(String name, float seconds, int corrupted) {
		this.name = name;
		this.seconds = seconds;
		this.corrupted = corrupted;
	}

	boolean neverClean() { return NEVER_CLEAN.contains(this); }

	/** Take 0 is the clean one. */
	String file(int take) { return name + TAKES[take] + ".ogg"; }

	/** Which of the player's three volumes it goes by, and which of the three switches it belongs to. */
	enum Kind { SOUND, AMBIENCE, MUSIC }

	Kind kind() { return this == GRASS ? Kind.SOUND : this == SILENT ? Kind.AMBIENCE : Kind.MUSIC; }
}
