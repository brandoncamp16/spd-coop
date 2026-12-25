package spdcoop.soundtrack;

import com.badlogic.gdx.Gdx;
import com.shatteredpixel.shatteredpixeldungeon.Assets;
import com.shatteredpixel.shatteredpixeldungeon.Dungeon;
import com.shatteredpixel.shatteredpixeldungeon.Statistics;
import com.shatteredpixel.shatteredpixeldungeon.actors.Actor;
import com.shatteredpixel.shatteredpixeldungeon.actors.Char;
import com.shatteredpixel.shatteredpixeldungeon.actors.hero.Belongings;
import com.shatteredpixel.shatteredpixeldungeon.actors.hero.Hero;
import com.shatteredpixel.shatteredpixeldungeon.actors.hero.HeroAction;
import com.shatteredpixel.shatteredpixeldungeon.actors.mobs.Mob;
import com.shatteredpixel.shatteredpixeldungeon.actors.mobs.Piranha;
import com.shatteredpixel.shatteredpixeldungeon.items.Heap;
import com.shatteredpixel.shatteredpixeldungeon.levels.Level;
import com.shatteredpixel.shatteredpixeldungeon.levels.Terrain;
import com.shatteredpixel.shatteredpixeldungeon.scenes.AlchemyScene;
import com.shatteredpixel.shatteredpixeldungeon.scenes.AmuletScene;
import com.shatteredpixel.shatteredpixeldungeon.scenes.GameScene;
import com.shatteredpixel.shatteredpixeldungeon.scenes.InterlevelScene;
import com.watabou.noosa.Game;
import com.watabou.noosa.Scene;
import com.watabou.noosa.audio.Music;
import com.watabou.noosa.audio.Sample;
import com.watabou.utils.GameSettings;
import com.watabou.utils.PathFinder;
import java.util.ArrayList;
import java.util.ConcurrentModificationException;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Random;
import java.util.Set;
import spdcoop.api.Elsewhere;
import spdcoop.soundtrack.mixin.SampleAccess;

/**
 * The three switches, and their link to the game. While better music is on, the game's own music player
 * is kept disabled: it still notes what it would play, so switching back brings the right piece.
 */
public final class Soundtrack {
	/** There was one switch for all three. Whoever had it on has them all on. */
	private static final String ALL = "spdcoop_better_soundtrack";

	/** Each can be on without the others. */
	public enum Better {
		/** Recorded sounds in place of the game's: hits, doors, steps in water and grass, items, scrolls, the menu's buttons. */
		SFX("Better SFX"),
		/** The quiet of the dungeon, and water that drips somewhere. */
		AMBIENCE("Better Ambience"),
		/** What is played in the menu, now and then in the dungeon, and for a boss. */
		MUSIC("Better Music");

		public final String title;
		private final String key = "spdcoop_better_" + name().toLowerCase(Locale.ROOT);

		Better(String title) { this.title = title; }

		public boolean on() { return GameSettings.getBoolean(key, GameSettings.getBoolean(ALL, false)); }

		public void on(boolean on) {
			GameSettings.put(key, on);
			if (this == SFX && !on) silenceSounds();
			if (this == AMBIENCE && !on) silenceDrips();
			if (!AMBIENCE.on() && !MUSIC.on()) SCORE.clear();
			Music.INSTANCE.enable(music); // the game's own comes back through gameMusic
		}
	}

	private static final Speakers SPEAKERS = new Speakers();
	private static final Score SCORE = new Score(SPEAKERS, new Random());
	private static final Steps STEPS = new Steps(SPEAKERS, () -> SPEAKERS.effect("wet_footsteps.ogg", Soundtrack.soundVolume));
	private static final Random RANDOM = new Random();
	private static final Drips DRIPS = new Drips(() -> SPEAKERS.drip(RANDOM.nextFloat()), Drips.SECONDS, RANDOM);
	private static final Drips CAVE = new Drips(() -> SPEAKERS.effect("cave_dripping.ogg", Soundtrack.ambienceVolume), Drips.CAVE, RANDOM);
	private static final Waders WADERS = new Waders();
	private static final FloorEar EAR = new FloorEar();
	/** The player's volumes for sounds and for ambience, 0 if they are off. */
	private static float soundVolume, ambienceVolume;
	/** The game's sounds that belong to reading a scroll. */
	private static final Set<String> OF_SCROLLS = Set.of(Assets.Sounds.READ, Assets.Sounds.LULLABY, Assets.Sounds.CHALLENGE, Assets.Sounds.BLAST, Assets.Sounds.CHARMS);
	private static final Reading READING = new Reading(() -> SPEAKERS.effect("scroll.ogg", soundVolume), 1.15f);
	private static final Worn WORN = new Worn();
	private static final Drops DROPS = new Drops(file -> SPEAKERS.effect(file, soundVolume));
	/** What {@code spdcoop.realtime.DropSound} calls an item that is put down; the rest is the name of ours. */
	private static final String PUT_DOWN = "spdcoop_drop_";
	private static final Set<String> LANDING = Set.of(Assets.Sounds.WATER, Assets.Sounds.STURDY, Assets.Sounds.GRASS, Assets.Sounds.STEP);
	private static final Exchange EXCHANGE = new Exchange();
	private static final Blows BLOWS = new Blows(file -> EXCHANGE.sound(() -> SPEAKERS.effect(file, soundVolume)));
	/** What {@code spdcoop.realtime.SoundCue} says about the sound that comes next. */
	private static final String CUE = "spdcoop_cue_";
	/** Our sound for what is being picked up, and for how long that is still about the next sound. */
	private static String pickedUp;
	private static float pickedUpLeft;
	/** For how long a plant that grows is a seed somebody threw or planted. */
	private static float bloomLeft;
	/** Set while a sound that had to wait is played after all. */
	private static boolean letThrough;
	private static final BossWatch BOSSES = new BossWatch();
	private static BossWatch.Boss lastBoss = BossWatch.Boss.NONE;
	/** Whether the player has music on at all. */
	private static boolean music = true;

	private Soundtrack() {}

	/** The game switches its music on or off. Returns whether its own player should be. */
	public static boolean gameMusic(boolean on) {
		music = on;
		return on && !Better.MUSIC.on();
	}

	/**
	 * Every frame.
	 * @param ordinary whether the game would now play a region's or the menu's ordinary tracks. On a boss's
	 *                 floor it does so only once the boss is dead.
	 */
	public static void update(float volume, boolean paused, boolean ordinary) {
		Score.Where where = where();
		BossWatch.Boss boss = BossWatch.Boss.NONE;
		if (where == Score.Where.DUNGEON) boss = boss(ordinary); // also while off, to be right when switched on
		else if (where == Score.Where.MENU) BOSSES.forget();
		boolean sfx = Better.SFX.on(), ambience = Better.AMBIENCE.on(), better = Better.MUSIC.on();
		if (!sfx && !ambience && !better) return;
		float volumeOfSounds = Sample.INSTANCE.isEnabled() ? ((SampleAccess) (Object) Sample.INSTANCE).spdcoop$volume() : 0;
		soundVolume = volumeOfSounds;
		ambienceVolume = ambience ? Ambience.volume() : 0;
		SPEAKERS.follow(music && better ? volume : 0, ambienceVolume, volumeOfSounds, paused);
		SPEAKERS.prepare(sfx, ambience);
		if (paused) return;
		float dt = Math.min(0.2f, Gdx.graphics.getDeltaTime());
		// It has the quiet of the dungeon under the music. Whichever of the two is off is played at no volume.
		if (ambience || better) SCORE.tick(dt, where, Dungeon.depth, boss);
		boolean here = where == Score.Where.DUNGEON;
		if (sfx) sounds(dt, here, volumeOfSounds);
		if (!ambience) return;
		if (here) {
			DRIPS.tick(dt);
			CAVE.tick(dt);
		} else if (where == Score.Where.MENU) {
			DRIPS.clear();
			CAVE.clear();
		}
	}

	private static void sounds(float dt, boolean here, float volumeOfSounds) {
		floor(dt, here ? Dungeon.level : null, volumeOfSounds);
		READING.tick(dt);
		if (here) DROPS.tick(dt);
		else DROPS.clear();
		if (here) equipment();
		else WORN.forget();
		if (here) {
			BLOWS.tick(dt);
			EXCHANGE.tick(dt);
		} else {
			BLOWS.clear();
			EXCHANGE.clear();
		}
		pickedUpLeft -= dt;
		bloomLeft -= dt;
	}

	/**
	 * The game plays one of its short sounds. Returns whether ours takes its place. While better sounds are off, none does.
	 * @param loudness how loud this one is meant to be, 1 for most
	 * @param volume   the player's volume for sounds, 0 if they are off
	 */
	public static boolean replaces(Object id, float loudness, float right, float pitch, float volume) {
		if (!(id instanceof String) || letThrough) return false;
		if (Better.MUSIC.on() && !Elsewhere.sounds && id.equals(Assets.Sounds.DESCEND) && InterlevelScene.mode == InterlevelScene.Mode.DESCEND) {
			// An ability of the Duelist uses the same sound; the mode is set only while a floor is being entered.
			SCORE.arrived();
			return true;
		}
		if (!Better.SFX.on()) {
			if (!Elsewhere.sounds && id.equals(Assets.Sounds.FALLING) && where() == Score.Where.DUNGEON) SCORE.fell();
			return false;
		}
		// What only we understand is about this screen. From another player's floor their sounds stay as they are.
		if (Elsewhere.sounds) return ((String) id).startsWith(PUT_DOWN) || ((String) id).startsWith(CUE);
		if (((String) id).startsWith(PUT_DOWN)) {
			if (where() == Score.Where.DUNGEON) DROPS.dropped("drop_" + ((String) id).substring(PUT_DOWN.length()) + ".ogg");
			return true;
		}
		if (((String) id).startsWith(CUE)) {
			cue(((String) id).substring(CUE.length()), volume);
			return true;
		}
		if (loudness == 0.8f && LANDING.contains(id)) return DROPS.lands(); // only items that land are this loud
		if (id.equals(Assets.Sounds.CLICK)) {
			if (where() != Score.Where.MENU) return false; // only the menu has a button sound of its own
			SPEAKERS.effect("button_press.ogg", volume);
			return true;
		}
		if (id.equals(Assets.Sounds.SECRET)) {
			SPEAKERS.effect("search_noise.ogg", volume);
			return true;
		}
		if (id.equals(Assets.Sounds.DESCEND)) return InterlevelScene.mode == InterlevelScene.Mode.FALL; // the landing is heard instead
		// Steps are played at full loudness; an item that lands in water or grass is not.
		if (loudness == 1 && where() == Score.Where.DUNGEON) {
			// These are heard by what happens on the floor instead, see floor(). A step on short grass stays as it was.
			if (id.equals(Assets.Sounds.WATER) || id.equals(Assets.Sounds.TRAMPLE) || id.equals(Assets.Sounds.OPEN)) return true;
			if (id.equals(Assets.Sounds.UNLOCK)) {
				String lock = lock();
				if (lock != null) SPEAKERS.effect(lock, volume);
				return lock != null;
			}
			Runnable original = () -> {
				letThrough = true;
				Sample.INSTANCE.play(id, loudness, right, pitch);
				letThrough = false;
			};
			if (OF_SCROLLS.contains(id)) return READING.waits(original);
			if (id.equals(Assets.Sounds.HIT) || id.equals(Assets.Sounds.HIT_CRUSH)) return BLOWS.hit(false, false);
			if (id.equals(Assets.Sounds.HIT_SLASH) || id.equals(Assets.Sounds.HIT_ARROW)) return BLOWS.hit(true, false);
			if (id.equals(Assets.Sounds.HIT_STAB)) return BLOWS.hit(true, true);
			if (id.equals(Assets.Sounds.HIT_STRONG)) return BLOWS.strong(original);
			if (id.equals(Assets.Sounds.HIT_MAGIC)) BLOWS.magic();
			if ((id.equals(Assets.Sounds.MISS) || id.equals(Assets.Sounds.HIT_PARRY)) && EXCHANGE.told()) {
				EXCHANGE.sound(original);
				return true;
			}
			if (id.equals(Assets.Sounds.FALLING)) { // heard when they land instead
				SCORE.fell();
				return true;
			}
			if (id.equals(Assets.Sounds.DEWDROP) && pickedUpLeft > 0) { // a few other things sound like dew, too
				pickedUpLeft = 0;
				SPEAKERS.effect(pickedUp, volume);
				return true;
			}
			if (id.equals(Assets.Sounds.PLANT) && bloomLeft > 0) {
				bloomLeft = 0;
				SPEAKERS.effect("seed_blooming.ogg", volume);
				return true;
			}
			if (id.equals(Assets.Sounds.ITEM)) { // picked up
				SPEAKERS.effect(pickedUpLeft > 0 ? pickedUp : "item_pickup.ogg", volume);
				pickedUpLeft = 0;
				return true;
			}
			if (id.equals(Assets.Sounds.DRINK)) {
				SPEAKERS.effect("drinking.ogg", volume);
				return true;
			}
			if (id.equals(Assets.Sounds.EAT)) {
				SPEAKERS.effect("eating.ogg", volume);
				return true;
			}
		}
		return false;
	}

	private static void cue(String about, float volume) {
		if (about.startsWith("by_")) {
			EXCHANGE.swings(Dungeon.hero != null && about.equals("by_" + Dungeon.hero.id()));
			return;
		}
		switch (about) {
			case "sneak" -> BLOWS.sneak();
			case "sharp" -> BLOWS.sharp();
			case "spell" -> BLOWS.spell();
			case "bloom" -> bloomLeft = 0.1f;
			case "dew", "key" -> {
				pickedUp = about + "_pickup.ogg";
				pickedUpLeft = 0.1f;
			}
			case "fell" -> {
				SCORE.fell();
				SPEAKERS.effect("fall_damage.ogg", volume);
			}
			default -> { } // from a newer host
		}
	}

	/** A hero in sight reads a scroll. */
	public static void reads() { if (Better.SFX.on() && where() == Score.Where.DUNGEON) READING.reads(); }

	private static void equipment() {
		Hero h = Dungeon.hero;
		Belongings b = h.belongings;
		try {
			if (WORN.look(h, b, b.weapon, b.armor, b.artifact, b.misc, b.ring, b.secondWep)) SPEAKERS.effect("item_pickup.ogg", soundVolume);
		} catch (ConcurrentModificationException e) {
			// Turn-based rules run beside the window; the next frame looks again.
		}
	}

	private static void silenceSounds() {
		READING.clear();
		DROPS.clear();
		BLOWS.clear();
		EXCHANGE.clear();
		pickedUpLeft = bloomLeft = 0;
		WORN.forget();
		STEPS.clear();
	}

	private static void silenceDrips() {
		DRIPS.clear();
		CAVE.clear();
		SPEAKERS.quiet();
	}

	public static void close() {
		silenceSounds();
		silenceDrips();
		SCORE.clear();
		SPEAKERS.close();
	}

	private static Score.Where where() {
		Scene s = Game.scene();
		if (s instanceof GameScene) return Dungeon.level != null && Dungeon.hero != null ? Score.Where.DUNGEON : Score.Where.BETWEEN;
		if (s == null || s instanceof InterlevelScene || s instanceof AlchemyScene || s instanceof AmuletScene) return Score.Where.BETWEEN;
		return Score.Where.MENU;
	}

	/** What anybody in sight does to the floor: water, tall grass, plants and doors. */
	private static void floor(float dt, Level level, float volume) {
		if (level == null) {
			EAR.listen(null, null, null, null, null);
			STEPS.tick(dt, WADERS.look(null, List.of()), false);
			return;
		}
		Set<Char> all = everybody(level);
		List<Waders.Walker> walkers = new ArrayList<>();
		for (Char c : all) {
			boolean mine = c == Dungeon.hero;
			// Fish never leave the water, and would be heard all the time.
			if (!c.isAlive() || c instanceof Piranha || !level.insideMap(c.pos) || !mine && !level.heroFOV[c.pos]) continue;
			walkers.add(new Waders.Walker(c, c.pos, level.water[c.pos] && !c.flying));
		}
		Set<FloorEar.Event> heard = EAR.listen(level, level.map, i -> level.plants.get(i) != null, level.heroFOV,
				i -> all.stream().anyMatch(c -> level.insideMap(c.pos) && level.distance(c.pos, i) <= 1));
		if (heard.contains(FloorEar.Event.OPENED)) SPEAKERS.effect("door_open.ogg", volume);
		if (heard.contains(FloorEar.Event.SHUT)) SPEAKERS.effect("door_shut.ogg", volume);
		STEPS.tick(dt, WADERS.look(level, walkers), heard.contains(FloorEar.Event.RUSTLED));
	}

	private static Set<Char> lastSeen = Set.of();

	private static Set<Char> everybody(Level level) {
		try {
			Set<Char> all = new HashSet<>(Actor.chars());
			all.addAll(level.mobs);
			all.add(Dungeon.hero);
			return lastSeen = all;
		} catch (ConcurrentModificationException e) {
			return lastSeen; // turn-based rules run beside the window
		}
	}

	/**
	 * The sound for what is being opened, or null if it is neither a door nor a chest: a few items share the
	 * game's sound for it. A host does not say what it was, so in its game we go by what a hero stands beside.
	 */
	private static String lock() {
		HeroAction mine = Dungeon.hero.curAction;
		if (mine instanceof HeroAction.OpenChest) return "chest_open.ogg";
		if (mine instanceof HeroAction.Unlock) return "door_unlock.ogg";
		Level level = Dungeon.level;
		boolean chest = false;
		for (Char c : everybody(level)) {
			if (!(c instanceof Hero) || !level.insideMap(c.pos)) continue;
			for (int i : PathFinder.NEIGHBOURS9) {
				int is = level.map[c.pos + i];
				if (is == Terrain.LOCKED_DOOR || is == Terrain.HERO_LKD_DR || is == Terrain.CRYSTAL_DOOR || is == Terrain.LOCKED_EXIT) return "door_unlock.ogg";
				Heap h = level.heaps.get(c.pos + i);
				chest |= h != null && (h.type == Heap.Type.CHEST || h.type == Heap.Type.LOCKED_CHEST || h.type == Heap.Type.CRYSTAL_CHEST);
			}
		}
		return chest ? "chest_open.ogg" : null;
	}

	private static BossWatch.Boss boss(boolean ordinary) {
		Level level = Dungeon.level;
		boolean bossFloor = Dungeon.bossLevel() && Dungeon.branch == 0 && !Statistics.amuletObtained;
		boolean here = false, inSight = false;
		if (bossFloor) {
			try {
				for (Mob m : level.mobs) {
					if (!m.isAlive() || !Char.hasProp(m, Char.Property.BOSS)) continue;
					here = true;
					if (m.pos >= 0 && m.pos < level.heroFOV.length && level.heroFOV[m.pos]) inSight = true;
				}
			} catch (ConcurrentModificationException e) {
				return lastBoss; // turn-based rules run beside the window; the next frame looks again
			}
		}
		return lastBoss = BOSSES.look(level, bossFloor, ordinary, level.locked, here, inSight);
	}
}
