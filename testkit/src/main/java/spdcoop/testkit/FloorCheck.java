package spdcoop.testkit;

import com.shatteredpixel.shatteredpixeldungeon.actors.Actor;
import com.shatteredpixel.shatteredpixeldungeon.actors.Char;
import com.shatteredpixel.shatteredpixeldungeon.actors.blobs.Blob;
import com.shatteredpixel.shatteredpixeldungeon.actors.blobs.Fire;
import com.shatteredpixel.shatteredpixeldungeon.actors.blobs.WaterOfAwareness;
import com.shatteredpixel.shatteredpixeldungeon.actors.blobs.WaterOfHealth;
import com.shatteredpixel.shatteredpixeldungeon.actors.blobs.WellWater;
import com.shatteredpixel.shatteredpixeldungeon.actors.buffs.Buff;
import com.shatteredpixel.shatteredpixeldungeon.actors.buffs.HeroDisguise;
import com.shatteredpixel.shatteredpixeldungeon.actors.buffs.Invisibility;
import com.shatteredpixel.shatteredpixeldungeon.actors.buffs.Paralysis;
import com.shatteredpixel.shatteredpixeldungeon.actors.buffs.Shadows;
import com.shatteredpixel.shatteredpixeldungeon.actors.hero.Hero;
import com.shatteredpixel.shatteredpixeldungeon.actors.mobs.DM100;
import com.shatteredpixel.shatteredpixeldungeon.actors.mobs.Eye;
import com.shatteredpixel.shatteredpixeldungeon.actors.mobs.Goo;
import com.shatteredpixel.shatteredpixeldungeon.actors.mobs.Mob;
import com.shatteredpixel.shatteredpixeldungeon.actors.mobs.Rat;
import com.shatteredpixel.shatteredpixeldungeon.items.Gold;
import com.shatteredpixel.shatteredpixeldungeon.items.Heap;
import com.shatteredpixel.shatteredpixeldungeon.items.weapon.melee.Sword;
import com.shatteredpixel.shatteredpixeldungeon.levels.Level;
import com.shatteredpixel.shatteredpixeldungeon.levels.Terrain;
import com.shatteredpixel.shatteredpixeldungeon.levels.traps.AlarmTrap;
import com.shatteredpixel.shatteredpixeldungeon.levels.traps.Trap;
import com.shatteredpixel.shatteredpixeldungeon.plants.Blindweed;
import com.shatteredpixel.shatteredpixeldungeon.plants.Plant;
import com.shatteredpixel.shatteredpixeldungeon.scenes.GameScene;
import com.shatteredpixel.shatteredpixeldungeon.tiles.CustomTilemap;
import com.watabou.utils.PathFinder;
import java.io.IOException;
import java.lang.reflect.Field;
import java.lang.reflect.Modifier;
import java.net.InetAddress;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.function.BooleanSupplier;
import spdcoop.net.Messages;
import spdcoop.net.Protocol;
import spdcoop.server.Carried;
import spdcoop.server.GameServer;
import spdcoop.server.Room;
import spdcoop.server.Saves;
import spdcoop.server.headless.Stage;

/**
 * What the rules do to the floor and to creatures reaches every player: each client's own copy, built
 * from the messages alone, is compared with the host's.
 */
final class FloorCheck {
	private final NetCheck.Check check;
	private final GameServer server;
	private final List<NetCheck.Client> clients = new ArrayList<>();
	private long now = 1_000_000;
	private Room room;

	private FloorCheck(NetCheck.Check check) throws IOException {
		this.check = check;
		server = new GameServer(0, InetAddress.getLoopbackAddress(), "", 4242);
	}

	static void run(NetCheck.Check check) {
		try {
			FloorCheck f = new FloorCheck(check);
			try {
				f.play();
			} finally {
				for (NetCheck.Client c : f.clients) c.conn.close(1000, "");
				f.server.close();
			}
		} catch (Exception e) {
			e.printStackTrace();
			check.check("players see the floor change", false, e.toString());
		}
	}

	private boolean until(int beats, BooleanSupplier done) throws IOException, InterruptedException {
		for (int i = 0; i < beats; i++) {
			if (i % 80 == 79) for (NetCheck.Client c : clients) c.send(new Messages.Ping(now));
			server.beat(now += 25);
			for (NetCheck.Client c : clients) c.read();
			if (done.getAsBoolean()) return true;
			Thread.sleep(1);
		}
		return false;
	}

	private NetCheck.Client join(String name, String cls) throws IOException {
		NetCheck.Client c = new NetCheck.Client(server.port(), name, "", Protocol.VERSION, cls);
		c.watchFloor = true;
		clients.add(c);
		return c;
	}

	/** Wells take what is thrown in and whoever steps in, and are dry afterwards. */
	private void wells(NetCheck.Client a, Hero h) throws Exception {
		Level l = room.level();
		String wrong = "";
		int home = h.pos;
		for (Class<? extends WellWater> kind : List.of(WaterOfAwareness.class, WaterOfHealth.class)) for (boolean thrown : new boolean[] {true, false}) {
			int cell = spots(1).get(0);
			Sword sword = new Sword();
			sword.cursed = true;
			room.withGlobals(() -> {
				Level.set(cell, Terrain.WELL);
				GameScene.add(Blob.seed(cell, 1, kind));
			});
			until(10, () -> false);
			String error = null;
			try {
				room.withHero(h, () -> {
					if (thrown) l.drop(sword, cell);
					else {
						h.pos = cell;
						l.occupyCell(h);
					}
				});
			} catch (RuntimeException e) {
				error = e.toString();
			}
			until(20, () -> false);
			boolean took = !thrown || (kind == WaterOfAwareness.class ? sword.isIdentified() : !sword.cursed);
			if (error != null || !took || l.map[cell] != Terrain.EMPTY_WELL || a.conn.closed()) wrong += kind.getSimpleName() + (thrown ? " sword" : " hero") + " took " + took + ", dry " + (l.map[cell] == Terrain.EMPTY_WELL) + " " + error + "; ";
			room.withHero(h, () -> {
				if (l.heaps.get(cell) != null) l.heaps.get(cell).destroy();
				h.pos = home;
				com.shatteredpixel.shatteredpixeldungeon.Dungeon.observe();
			});
			until(10, () -> false);
		}
		same("wells work for heroes and for what is thrown in", wrong.isEmpty(), wrong);
	}

	private void play() throws Exception {
		NetCheck.Client a = join("ann", "WARRIOR");
		// The very beat that lets ann in: what happens before the next one must reach her as well.
		until(2000, () -> server.lobby().playerCount() == 1);
		room = server.lobby().rooms().get(0);
		Level l = room.level();
		int w = l.width();
		Hero ha = room.heroes().get(0);
		room.withGlobals(() -> {
			for (Mob m : new ArrayList<>(l.mobs)) Actor.remove(m);
			l.mobs.clear();
			ha.HP = ha.HT = 100_000;
		});
		int early = spots(1).get(0);
		room.withGlobals(() -> Level.set(early, Terrain.EMBERS));
		until(2000, () -> a.party > 0 && a.bags > 0);
		// Later checks compare everything, so one that fails here would fail them all.
		until(20, () -> false);
		same("the first player on a floor misses nothing", true, "");

		// A real walk through a real door, and out of it again.
		int[] door = door();
		boolean open = false, shut = false;
		if (door != null) {
			room.withHero(ha, () -> {
				ha.pos = door[1];
				com.shatteredpixel.shatteredpixeldungeon.Dungeon.observe();
			});
			a.send(new Messages.Act(door[0] % w, door[0] / w));
			open = until(2000, () -> a.level.map[door[0]] == Terrain.OPEN_DOOR);
			until(40, () -> false);
			a.send(new Messages.Act(door[1] % w, door[1] / w));
			shut = until(2000, () -> a.level.map[door[0]] == Terrain.DOOR);
		}
		same("doors open and shut in every window", open && shut, "door " + Arrays.toString(door) + ", opened " + open + ", shut " + shut);

		wells(a, ha);

		List<Integer> at = spots(12);
		int trap = at.get(0), plant = at.get(1), heap = at.get(2);
		room.withGlobals(() -> {
			Level.set(trap, Terrain.SECRET_TRAP);
			l.setTrap(new AlarmTrap().hide(), trap);
		});
		boolean hidden = until(100, () -> a.level.traps.get(trap) != null && !a.level.traps.get(trap).visible);
		room.withHero(ha, () -> l.discover(trap));
		boolean found = until(100, () -> a.level.map[trap] == Terrain.TRAP && a.level.traps.get(trap) != null && a.level.traps.get(trap).visible);
		room.withHero(ha, () -> l.traps.get(trap).trigger());
		boolean sprung = until(100, () -> a.level.map[trap] == Terrain.INACTIVE_TRAP && !a.level.traps.get(trap).active);
		same("a hidden trap is found and sprung in every window", hidden && found && sprung, "hidden " + hidden + ", found " + found + ", sprung " + sprung);

		room.withHero(ha, () -> l.plant(new Blindweed.Seed(), plant));
		boolean grew = until(100, () -> a.level.plants.get(plant) instanceof Blindweed);
		room.withHero(ha, () -> l.plants.get(plant).trigger());
		boolean trodden = until(100, () -> a.level.plants.get(plant) == null);
		same("a plant grows and is trodden on in every window", grew && trodden, "grew " + grew + ", gone " + trodden);

		room.withHero(ha, () -> l.drop(new Gold(5), heap));
		boolean lies = until(100, () -> a.level.heaps.get(heap) != null);
		room.withHero(ha, () -> { for (int i = 3; i < 12; i++) l.mapped[at.get(i)] = true; });
		until(20, () -> false);
		same("drops and mapped cells reach every window", lies, "");

		room.withHero(ha, () -> l.seal());
		boolean sealed = until(100, () -> a.level.locked);
		room.withHero(ha, () -> l.unseal());
		same("a floor locks and unlocks in every window", sealed && until(100, () -> !a.level.locked), "locked " + sealed);

		int grass = meadow(ha.pos);
		room.withHero(ha, () -> {
			for (int o : PathFinder.NEIGHBOURS9) if (l.passable[grass + o]) Level.set(grass + o, Terrain.HIGH_GRASS);
			com.shatteredpixel.shatteredpixeldungeon.scenes.GameScene.add(Blob.seed(grass, 2, Fire.class));
		});
		boolean burns = until(200, () -> a.level.blobs.get(Fire.class) != null && a.level.blobs.get(Fire.class).volume > 0);
		String during = differs();
		boolean out = until(4000, () -> a.level.blobs.get(Fire.class).volume == 0 && l.blobs.get(Fire.class).volume == 0);
		int left = 0;
		for (int o : PathFinder.NEIGHBOURS9) if (a.level.map[grass + o] == Terrain.HIGH_GRASS) left++;
		same("grass burns down in every window", burns && during == null && out && left == 0, "burns " + burns + ", out " + out + ", " + left + " still grass" + (during == null ? "" : ", meanwhile " + during));

		NetCheck.Client b = join("bob", "MAGE");
		until(2000, () -> b.party > 0 && b.bags > 0);
		until(20, () -> false);
		same("a newcomer gets the floor as it is by then", b.level != null, "");

		sounds(ha, a, b);
		creatures(ha, a, b);
	}

	/** A sound reaches the player it is about, and the other one only when they can see that hero. */
	private void sounds(Hero ha, NetCheck.Client a, NetCheck.Client b) throws Exception {
		Hero hb = room.heroes().get(1);
		int home = hb.pos;
		int[] far = {-1};
		room.withGlobals(() -> {
			PathFinder.buildDistanceMap(ha.pos, room.level().passable);
			for (int c = 0; c < room.level().length(); c++) {
				int d = PathFinder.distance[c];
				if (d != Integer.MAX_VALUE && (far[0] < 0 || d > PathFinder.distance[far[0]])) far[0] = c;
			}
			hb.pos = far[0];
		});
		until(120, () -> false);
		room.withHero(ha, () -> com.watabou.noosa.audio.Sample.INSTANCE.play("far"));
		boolean own = until(100, () -> a.sounds.contains("far"));
		until(20, () -> false);
		boolean quiet = !b.sounds.contains("far");
		room.withGlobals(() -> hb.pos = home);
		until(120, () -> false);
		room.withHero(ha, () -> com.watabou.noosa.audio.Sample.INSTANCE.play("near"));
		boolean both = until(100, () -> a.sounds.contains("near") && b.sounds.contains("near"));
		check.check("a sound reaches those who can see where it is", own && quiet && both, "own " + own + ", not from afar " + quiet + ", both nearby " + both);
	}

	/** Things about a creature other than its place and health. */
	private void creatures(Hero ha, NetCheck.Client a, NetCheck.Client b) throws Exception {
		Hero hb = room.heroes().get(1);
		room.withGlobals(() -> hb.HP = hb.HT = 100_000);
		Hero bob = (Hero) a.creatures.get(hb.id());
		room.withHero(hb, () -> Buff.affect(hb, HeroDisguise.class, HeroDisguise.DURATION));
		boolean on = until(100, () -> bob.buff(HeroDisguise.class) != null);
		boolean right = on && bob.buff(HeroDisguise.class).getDisguise() == hb.buff(HeroDisguise.class).getDisguise();
		String during = differs();
		room.withHero(hb, () -> hb.buff(HeroDisguise.class).detach());
		boolean off = until(100, () -> bob.buff(HeroDisguise.class) == null);
		same("a disguise shows on the others' screens", right && during == null && off && a.creatures.get(hb.id()) == bob,
				"on " + on + ", the same one " + right + ", off " + off + (during == null ? "" : ", meanwhile " + during));

		// The game shows a creature again only if nothing else hides it, so the count has to be right by then.
		bob.sprite = hb.sprite;
		b.own.sprite = hb.sprite;
		room.withHero(hb, () -> Buff.affect(hb, Hidden.class, 100f));
		on = until(100, () -> bob.invisible == 1 && b.own.invisible == 1);
		Hidden.left.clear();
		room.withHero(hb, () -> hb.buff(Hidden.class).detach());
		off = until(100, () -> bob.invisible == 0 && b.own.invisible == 0);
		bob.sprite = b.own.sprite = null;
		same("who was invisible is seen again in every window", on && off && Hidden.left.equals(List.of(0, 0, 0)), "hidden " + on + ", over " + off + ", still hidden by " + Hidden.left);

		effects(hb, a);

		Rat rat = NetCheck.rat(room, ha);
		until(100, () -> a.creatures.containsKey(rat.id()) && b.creatures.containsKey(rat.id()));
		room.withHero(ha, () -> Buff.affect(rat, Paralysis.class, 3f));
		boolean stiff = until(100, () -> a.creatures.get(rat.id()).paralysed > 0 && b.creatures.get(rat.id()).paralysed > 0);
		during = differs();
		boolean free = until(4000, () -> rat.paralysed == 0) && until(100, () -> a.creatures.get(rat.id()).paralysed == 0);
		same("paralysis comes and goes in every window", stiff && during == null && free, "stiff " + stiff + ", free " + free + (during == null ? "" : ", meanwhile " + during));

		Goo goo = new Goo();
		room.withHero(ha, () -> {
			Actor.remove(rat);
			room.level().mobs.remove(rat);
			for (int o : PathFinder.NEIGHBOURS8) {
				if (!room.level().passable[ha.pos + o] || Actor.findChar(ha.pos + o) != null) continue;
				goo.pos = ha.pos + o;
				break;
			}
			room.level().mobs.add(goo);
			Stage.dress(goo);
			Actor.add(goo);
			goo.aggro(ha);
		});
		until(100, () -> a.creatures.containsKey(goo.id()));
		int[] seen = {0, 0};
		boolean cycle = until(4000, () -> {
			int is = pumped(goo), shown = pumped(a.creatures.get(goo.id()));
			if (is > 0 && is == shown) seen[0]++;
			if (seen[0] > 0 && is == 0 && shown == 0) seen[1]++;
			return seen[1] > 0;
		});
		same("Goo pumps itself up in every window", cycle, "beats seen pumped up " + seen[0] + ", over again " + (seen[1] > 0));

		// Creatures whose special attack lands when its animation ends: with no window it has to end by itself.
		List<String> idle = new ArrayList<>();
		for (Mob m : new Mob[] {new Eye(), new DM100()}) {
			room.withHero(ha, () -> {
				for (Mob x : new ArrayList<>(room.level().mobs)) Actor.remove(x);
				room.level().mobs.clear();
				for (Buff x : new ArrayList<>(ha.buffs())) if (x.type == Buff.buffType.NEGATIVE) x.detach(); // Goo's ooze still hurts
				ha.HP = ha.HT;
				m.pos = ahead(ha.pos);
				room.level().mobs.add(m);
				Stage.dress(m);
				Actor.add(m);
				m.aggro(ha);
			});
			// Only a beam that went off starts its cooldown; a bite does not.
			if (!until(2000, () -> ha.HP < ha.HT && (!(m instanceof Eye) || number(m, Eye.class, "beamCooldown") > 0))) idle.add(m.getClass().getSimpleName());
		}
		check.check("special attacks land without a window to animate them", idle.isEmpty() && room.abandoned().isEmpty(),
				"never hit: " + idle + ", left waiting: " + room.abandoned());
	}

	/** Every effect in the game can come and go on another player's hero without a window stumbling over it. */
	private void effects(Hero of, NetCheck.Client c) throws Exception {
		List<String> bad = new ArrayList<>();
		int tried = 0;
		boolean hides = false;
		java.net.URL here = Buff.class.getResource("Buff.class");
		try (java.util.jar.JarFile jar = new java.util.jar.JarFile(new java.io.File(new java.net.URI(here.getPath().substring(0, here.getPath().indexOf('!')))))) {
			for (java.util.jar.JarEntry e : java.util.Collections.list(jar.entries())) {
				if (!e.getName().startsWith("com/shatteredpixel/") || !e.getName().endsWith(".class")) continue;
				Class<?> k;
				try {
					k = Class.forName(e.getName().substring(0, e.getName().length() - 6).replace('/', '.'), false, Buff.class.getClassLoader());
				} catch (Throwable t) {
					continue; // needs a window
				}
				if (!Buff.class.isAssignableFrom(k) || Modifier.isAbstract(k.getModifiers()) || k.isMemberClass() && !Modifier.isStatic(k.getModifiers())) continue;
				byte[][] saves = new byte[2][];
				room.withHero(of, () -> {
					try {
						saves[0] = Saves.whole(of);
						Hero with = (Hero) Saves.readActor(saves[0]);
						if (!((Buff) k.getDeclaredConstructor().newInstance()).attachTo(with)) return;
						byte[] now = Saves.whole(with);
						Saves.readActor(now); // the game itself has to be able to load it
						saves[1] = now;
					} catch (Throwable t) {
						// not an effect that a hero can simply be given
					}
				});
				if (saves[1] == null) continue;
				tried++;
				hides |= k == Shadows.class;
				Hero shown = (Hero) c.creatures.get(of.id());
				try {
					c.floor(() -> Carried.merge(shown, saves[1]));
					c.floor(() -> Carried.merge(shown, saves[0]));
				} catch (RuntimeException t) {
					bad.add(k.getSimpleName() + " " + t);
				}
			}
		}
		check.check("no effect on another player's hero stops a window", tried > 100 && hides && bad.isEmpty(), tried + " effects, Shadows " + hides + (bad.isEmpty() ? "" : ", bad: " + bad));
	}

	/** Notes how many things still hide its creature when it ends. Public, as the game's saves need it. */
	public static class Hidden extends Invisibility {
		static final List<Integer> left = new ArrayList<>();

		@Override public void fx(boolean on) { if (!on) left.add(target.invisible); }
	}

	/** A free cell two steps from this one in a straight line. */
	private int ahead(int from) {
		for (int o : PathFinder.NEIGHBOURS8) {
			if (room.level().passable[from + o] && room.level().passable[from + 2 * o] && Actor.findChar(from + o) == null && Actor.findChar(from + 2 * o) == null) return from + 2 * o;
		}
		throw new IllegalStateException("no room beside the hero");
	}

	// ---- comparing ----

	private void same(String name, boolean ok, String detail) throws InterruptedException {
		String d = differs();
		check.check(name, ok && d == null && server.failures() == 0, detail + (d == null ? "" : (detail.isEmpty() ? "" : ", ") + d));
	}

	/** How any client's floor or creatures differ from the host's, or null. Never beats the server, so what it failed to send stays missing. */
	private String differs() throws InterruptedException {
		String d = null;
		for (int i = 0; i < 100; i++) {
			d = null;
			for (NetCheck.Client c : clients) {
				c.read();
				if (d == null) d = compare(room, c);
			}
			if (d == null) return null;
			Thread.sleep(5);
		}
		return d;
	}

	/** The first thing about this floor that the player's window has wrong, or null. */
	static String compare(Room room, NetCheck.Client c) {
		Map<String, Object> host = floor(room.level()), client = floor(c.level);
		for (String k : host.keySet()) {
			Object x = host.get(k), y = client.get(k);
			if (x.equals(y)) continue;
			if (x instanceof List<?> p && y instanceof List<?> q && p.size() == q.size()) {
				for (int i = 0; i < p.size(); i++) if (!p.get(i).equals(q.get(i))) return k + " at " + i + ": host " + p.get(i) + ", window " + q.get(i);
			}
			return k + ": host " + x + ", window " + y;
		}
		List<Char> all = new ArrayList<>(room.heroes());
		all.addAll(room.level().mobs);
		for (Char x : all) {
			if (x.id() == c.welcome.heroId()) continue; // their own hero comes in other messages
			Char y = c.creatures.get(x.id());
			String is = y == null ? "nothing" : look(y);
			if (!look(x).equals(is)) return x.getClass().getSimpleName() + ": host " + look(x) + ", window " + is;
		}
		return null;
	}

	static Map<String, Object> floor(Level l) {
		Map<String, Object> out = new TreeMap<>();
		out.put("terrain", Arrays.stream(l.map).boxed().toList());
		out.put("passable", bits(l.passable));
		out.put("blocks sight", bits(l.losBlocking));
		out.put("burnable", bits(l.flamable));
		out.put("mapped", bits(l.mapped));
		out.put("locked", l.locked);
		Map<Integer, String> traps = new TreeMap<>(), plants = new TreeMap<>(), heaps = new TreeMap<>();
		for (Trap t : l.traps.valueList()) traps.put(t.pos, t.getClass().getSimpleName() + " " + t.visible + " " + t.active);
		for (Plant p : l.plants.valueList()) plants.put(p.pos, p.getClass().getSimpleName());
		for (Heap h : l.heaps.valueList()) heaps.put(h.pos, h.type + " " + h.size());
		out.put("traps", traps);
		out.put("plants", plants);
		out.put("heaps", heaps);
		Map<String, String> gas = new TreeMap<>();
		for (Blob b : l.blobs.values()) if (b.volume > 0) gas.put(b.getClass().getSimpleName(), b.volume + " " + Arrays.hashCode(b.cur));
		out.put("gas", gas);
		out.put("decoration", tiles(l.customTiles));
		out.put("wall decoration", tiles(l.customWalls));
		return out;
	}

	private static List<Boolean> bits(boolean[] b) {
		List<Boolean> out = new ArrayList<>();
		for (boolean x : b) out.add(x);
		return out;
	}

	private static List<String> tiles(Iterable<CustomTilemap> all) {
		List<String> out = new ArrayList<>();
		for (CustomTilemap t : all) out.add(t.getClass().getSimpleName() + " " + t.tileX + "," + t.tileY);
		return out;
	}

	private static String look(Char c) {
		List<String> buffs = new ArrayList<>();
		// A worn item's own effect belongs to the item, and is not sent as a buff.
		for (Buff b : c.buffs()) if (!b.getClass().isMemberClass() || Modifier.isStatic(b.getClass().getModifiers())) buffs.add(b.getClass().getSimpleName());
		// Dying strips them all, and a window puts those of worn armour back. Getting up does so for real.
		if (!c.isAlive()) buffs.clear();
		buffs.sort(null);
		return "HT " + c.HT + " " + c.alignment + " paralysed " + c.paralysed + " rooted " + c.rooted + " flying " + c.flying + " invisible " + c.invisible
				+ (c instanceof Mob m && m.state != null ? " " + m.state.getClass().getSimpleName() : "") + " " + buffs;
	}

	private static int pumped(Char goo) { return number(goo, Goo.class, "pumpedUp"); }

	private static int number(Char c, Class<?> owner, String field) {
		try {
			Field f = owner.getDeclaredField(field);
			f.setAccessible(true);
			return ((Number) f.get(c)).intValue();
		} catch (ReflectiveOperationException e) {
			throw new IllegalStateException(e);
		}
	}

	// ---- places ----

	/** Bare cells away from everyone, no two of them neighbours. */
	private List<Integer> spots(int n) {
		List<Integer> out = new ArrayList<>();
		Level l = room.level();
		room.withGlobals(() -> {
			for (int c = 0; c < l.length() && out.size() < n; c++) {
				int cell = c;
				if (l.map[c] != Terrain.EMPTY || l.heaps.get(c) != null || l.plants.get(c) != null || l.getTransition(c) != null) continue;
				if (room.heroes().stream().anyMatch(h -> l.distance(h.pos, cell) < 3) || out.stream().anyMatch(o -> l.distance(o, cell) < 2)) continue;
				out.add(c);
			}
		});
		if (out.size() < n) throw new IllegalStateException("only " + out.size() + " bare cells");
		return out;
	}

	/** The middle of nine open cells well away from the hero. */
	private int meadow(int hero) {
		Level l = room.level();
		for (int c = l.width() + 1; c < l.length() - l.width() - 1; c++) {
			if (l.distance(hero, c) < 5) continue;
			boolean bare = true;
			for (int o : PathFinder.NEIGHBOURS9) bare &= l.map[c + o] == Terrain.EMPTY || l.map[c + o] == Terrain.GRASS;
			if (bare) return c;
		}
		throw new IllegalStateException("no open ground");
	}

	/** A closed door and a free cell straight in front of it, or null. */
	private int[] door() {
		Level l = room.level();
		for (int c = 0; c < l.length(); c++) {
			if (l.map[c] != Terrain.DOOR) continue;
			for (int o : PathFinder.NEIGHBOURS4) if (l.map[c + o] == Terrain.EMPTY && l.heaps.get(c + o) == null) return new int[] {c, c + o};
		}
		return null;
	}
}
