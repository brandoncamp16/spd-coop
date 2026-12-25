package spdcoop.soundtrack;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.audio.Music;
import com.badlogic.gdx.audio.Sound;
import com.badlogic.gdx.files.FileHandle;
import com.watabou.noosa.Game;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.util.EnumMap;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.CompletableFuture;

/** Plays the recordings, several at once. The game's own player can only do one. */
final class Speakers implements Deck {
	private static final String WATER = "water_dripping.wav";

	private static final class Voice {
		final Music music;
		final boolean loop;
		final Clip.Kind kind;
		boolean held;
		float level;

		Voice(Music music, Clip clip, boolean loop, float level) {
			kind = clip.kind();
			this.music = music;
			this.loop = loop;
			this.level = level;
		}
	}

	private final Map<Clip, Voice> voices = new EnumMap<>(Clip.class);
	/** Recordings that could not be played; each is reported once and left out after that. */
	private final Set<Clip> broken = EnumSet.noneOf(Clip.class);
	/** Short sounds by file name; null for one that could not be loaded. */
	private final Map<String, Sound> effects = new HashMap<>();
	private final Unpacker unpacker = new Unpacker();
	/** Drips do not overlap, so there is one at most. */
	private Music drip;
	/** The next one, while its piece is cut out of the long recording. That goes on beside the game. */
	private CompletableFuture<byte[]> cutting;
	/** The whole recording, once it was needed. */
	private volatile byte[] water;
	private boolean dry;
	private float music, ambience, sounds;
	private boolean paused;

	@Override
	public void start(Clip clip, int take, boolean loop, float level) {
		stop(clip);
		if (broken.contains(clip)) return;
		try {
			Music m = Gdx.audio.newMusic(new Recording(clip.file(take)));
			voices.put(clip, new Voice(m, clip, loop, level));
			m.setLooping(loop);
			m.setVolume(loud(voices.get(clip)));
			if (!paused) m.play();
		} catch (RuntimeException e) {
			broken.add(clip);
			Game.reportException(e);
		}
	}

	@Override
	public void level(Clip clip, float level) {
		Voice v = voices.get(clip);
		if (v == null) return;
		v.level = level;
		v.music.setVolume(loud(v));
	}

	private float loud(Voice v) { return volume(v.kind) * v.level * Loudness.USUAL; }

	private float volume(Clip.Kind kind) {
		return switch (kind) {
			case SOUND -> sounds;
			case AMBIENCE -> ambience;
			case MUSIC -> music;
		};
	}


	@Override
	public void hold(Clip clip, boolean held) {
		Voice v = voices.get(clip);
		if (v == null || v.held == held) return;
		v.held = held;
		if (held) v.music.pause();
		else if (!paused) v.music.play();
	}

	@Override
	public void drip(float from) {
		if (dry) return;
		cutting = CompletableFuture.supplyAsync(() -> {
			if (water == null) water = new Recording(WATER).readBytes();
			return Wave.cut(water, from, Drips.SECONDS, 0.4f, Loudness.WATER);
		});
	}

	private void startDrip() {
		try {
			endDrip();
			drip = Gdx.audio.newMusic(new Recording(WATER, cutting.join()));
			drip.setVolume(ambience * Loudness.USUAL);
			drip.play();
		} catch (RuntimeException e) {
			dry = true;
			Game.reportException(e);
		}
		cutting = null;
	}

	private void endDrip() {
		if (drip != null) drip.dispose();
		drip = null;
	}

	@Override
	public void stop(Clip clip) {
		Voice v = voices.remove(clip);
		if (v != null) v.music.dispose();
	}

	/** Follows the player's volumes, 0 for what is off, and the game's pause while the window is minimized. */
	void follow(float music, float ambience, float sounds, boolean paused) {
		if (music != this.music || ambience != this.ambience || sounds != this.sounds) {
			this.music = music;
			this.ambience = ambience;
			this.sounds = sounds;
			for (Voice v : voices.values()) v.music.setVolume(loud(v));
			if (drip != null) drip.setVolume(ambience * Loudness.USUAL);
		}
		if (paused != this.paused) {
			this.paused = paused;
			for (Voice v : voices.values()) {
				if (v.held) continue;
				if (paused) v.music.pause();
				else v.music.play();
			}
			if (drip != null) {
				if (paused) drip.pause();
				else drip.play();
			}
		}
		// Too many sounds at once can leave none of the sound card's voices for one that starts.
		if (!paused) for (Voice v : voices.values()) if (v.loop && !v.held && !v.music.isPlaying()) v.music.play();
		if (!paused && drip != null && !drip.isPlaying()) endDrip();
		if (!paused && cutting != null && cutting.isDone()) startDrip();
	}

	/** What the player has switched on, and can hear any moment. One sound a frame goes to the sound card once it is unpacked. */
	void prepare(boolean effects, boolean drips) {
		if (effects) unpacker.need(Unpacker.SOUNDS);
		if (drips) unpacker.need(Unpacker.DRIPS);
		String next = unpacker.any();
		if (next == null) return;
		try {
			load(next);
		} catch (RuntimeException e) {
			Game.reportException(e);
		}
		unpacker.take(next); // it had to be unpacked in a hurry before
	}

	private void load(String file) {
		if (effects.containsKey(file)) return;
		effects.put(file, null);
		byte[] wav = unpacker.take(file);
		effects.put(file, Gdx.audio.newSound(wav == null ? new Recording(file) : new Recording(file.replace(".ogg", ".wav"), wav)));
	}

	void effect(String file, float volume) {
		try {
			load(file);
			Sound s = effects.get(file);
			if (s == null) return;
			s.stop(); // they ring for seconds, and quick repeats would pile up
			s.play(volume * Loudness.of(file));
		} catch (RuntimeException e) {
			Game.reportException(e);
		}
	}

	/** Whatever drips, stops. */
	void quiet() {
		cutting = null;
		endDrip();
		Sound cave = effects.get(Unpacker.CAVE);
		if (cave != null) cave.stop();
	}

	void close() {
		for (Voice v : voices.values()) v.music.dispose();
		voices.clear();
		quiet();
		for (Sound s : effects.values()) if (s != null) s.dispose();
		effects.clear();
	}

	/** A file inside our own jar, which the game's file system does not have to know about. */
	static final class Recording extends FileHandle {
		private final String path;

		/** What it holds, if that is not simply the file. */
		private final byte[] instead;

		Recording(String name) { this(name, null); }

		Recording(String name, byte[] instead) {
			super(name);
			path = "/spdcoop/soundtrack/" + name;
			this.instead = instead;
		}

		@Override
		public InputStream read() {
			if (instead != null) return new ByteArrayInputStream(instead);
			InputStream in = Recording.class.getResourceAsStream(path);
			if (in == null) throw new IllegalStateException("missing " + path);
			return in;
		}

		@Override
		public long length() {
			try (InputStream in = read()) {
				return in.readAllBytes().length;
			} catch (IOException e) {
				return 0;
			}
		}

		@Override public boolean exists() { return true; }
	}
}
