package spdcoop.server;

import com.shatteredpixel.shatteredpixeldungeon.actors.Actor;
import com.shatteredpixel.shatteredpixeldungeon.actors.Char;
import com.shatteredpixel.shatteredpixeldungeon.actors.buffs.Buff;
import com.shatteredpixel.shatteredpixeldungeon.actors.hero.Belongings;
import com.shatteredpixel.shatteredpixeldungeon.actors.hero.Hero;
import com.shatteredpixel.shatteredpixeldungeon.actors.mobs.Goo;
import com.shatteredpixel.shatteredpixeldungeon.actors.mobs.Mob;
import com.shatteredpixel.shatteredpixeldungeon.actors.mobs.Necromancer;
import com.shatteredpixel.shatteredpixeldungeon.items.Heap;
import com.shatteredpixel.shatteredpixeldungeon.items.Item;
import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import spdcoop.net.Deltas;
import spdcoop.net.Messages.Delta;
import spdcoop.realtime.Acts;
import spdcoop.realtime.Hits;
import spdcoop.realtime.Pace;
import spdcoop.realtime.RealTime;
import spdcoop.realtime.RtHero;
import spdcoop.realtime.RtMob;
import spdcoop.realtime.logic.TurnMeter;

/**
 * Finds what changed on one floor since the last look, by comparing every creature with what the
 * players were last told. Call it with the room's globals installed.
 */
final class Broadcaster {
	/** The enemy a hero faces and when its turn began, or -1. */
	private record Beat(int foe, float from) {}
	private record Seen(int pos, int hp, int state, Beat beat, float turn, String sig) {}

	private static final Beat NONE = new Beat(-1, 0);

	private Map<Integer, Seen> last = new HashMap<>();
	/** Cell to what tells one heap from another, cheap enough to look at on every beat. */
	private Map<Integer, List<Object>> heaps = new HashMap<>();

	/** Everything that moved, was hurt or healed, began or ended a fight, arrived or left, in that order per creature. */
	List<Delta.Change> changes(Room room) {
		int w = room.level().width();
		Map<Integer, Seen> now = new HashMap<>();
		List<Delta.Change> out = new ArrayList<>();
		for (Char c : creatures(room)) {
			int id = c.id();
			Mob foe = c instanceof Hero h ? Pace.foe(h) : null;
			TurnMeter turn = foe == null ? null : ((RtMob) foe).spdcoop$turn();
			Seen is = new Seen(c.pos, c.HP, state(c), foe == null ? NONE : new Beat(foe.id(), turn.from()), turn(c), sig(c)), was = last.get(id);
			now.put(id, is);
			if (was == null) {
				out.add(add(c));
				now.put(id, new Seen(c.pos, c.HP, 0, NONE, 0, is.sig())); // an arrival says nothing about its status; the next look does
				continue;
			}
			if (was.pos != is.pos) out.add(new Delta.Change(id, Delta.KIND_MOVE, Deltas.move(c.pos % w, c.pos / w)));
			if (was.hp != is.hp) out.add(new Delta.Change(id, Delta.KIND_HP, Deltas.hp(c.HP)));
			if (was.state != is.state) out.add(new Delta.Change(id, Delta.KIND_STATE, new byte[] {(byte) is.state}));
			if (!was.sig().equals(is.sig())) out.add(new Delta.Change(id, Delta.KIND_CHANGED, Saves.actor(c, Carried.fields(c))));
			if (is.turn > 0 && was.turn != is.turn) {
				byte[] t = turnOf(c);
				if (t[0] != 0) out.add(new Delta.Change(id, Delta.KIND_TURN, t)); // too short to tell is too short to show
			}
			if (!was.beat.equals(is.beat)) out.add(new Delta.Change(id, Delta.KIND_FOE_TURN, turn == null ? Deltas.foeTurn(0, 0)
					: Deltas.foeTurn((turn.until() - turn.from()) * RealTime.turnSeconds(), (turn.until() - RealTime.world()) * RealTime.turnSeconds())));
		}
		// Before anyone is gone, since a blow may have been their last. Nobody sees what happens before they arrive.
		for (Acts.Act a : RealTime.takeActs()) {
			int by = a.by().id(), at = a.target() == null ? 0 : a.target().id();
			if (last.containsKey(by)) out.add(new Delta.Change(by, Delta.KIND_ACT, Deltas.act(new Deltas.Act(a.what().ordinal(), at, a.damage(), a.icon(), a.item()))));
		}
		for (Integer id : last.keySet()) {
			if (!now.containsKey(id)) out.add(new Delta.Change(id, Delta.KIND_REMOVE, new byte[0]));
		}
		for (Hits.Hit h : RealTime.takeHits())
			if (now.containsKey(h.by()) && last.containsKey(h.by())) out.add(new Delta.Change(h.by(), Delta.KIND_HIT, Deltas.hp(h.damage())));
		last = now;
		heaps(room, out);
		return out;
	}

	/** Makes the next look see this creature arrive. For a fallen hero who is back on their feet. */
	void forget(int id) { last.remove(id); }

	private void heaps(Room room, List<Delta.Change> out) {
		Map<Integer, List<Object>> now = new HashMap<>();
		for (Heap h : room.level().heaps.valueList()) {
			if (h == null || h.isEmpty()) continue;
			List<Object> is = new ArrayList<>(List.of(h.type, h.hidden, h.haunted));
			for (Item i : h.items) {
				is.add(System.identityHashCode(i));
				is.add(i.quantity());
				is.add(i.isIdentified());
			}
			now.put(h.pos, is);
			if (!is.equals(heaps.get(h.pos))) out.add(new Delta.Change(h.pos, Delta.KIND_HEAP, Saves.heap(h)));
		}
		for (Integer cell : heaps.keySet()) {
			if (!now.containsKey(cell)) out.add(new Delta.Change(cell, Delta.KIND_HEAP, new byte[0]));
		}
		heaps = now;
	}

	/** When the turn of someone who takes part in a fight began, or 0 if they are not taking one. */
	private static float turn(Char c) {
		if (c instanceof Hero h) return h.isAlive() && Pace.fighting(h) && ((RtHero) h).spdcoop$turn().until() > RealTime.real() ? ((RtHero) h).spdcoop$turn().from() : 0;
		TurnMeter t = ((RtMob) c).spdcoop$turn();
		return t.until() > RealTime.world() && Pace.byTurns((Mob) c) ? t.from() : 0;
	}

	/** A hero's turn is in seconds, an enemy's in turns of the floor's clock. */
	private static byte[] turnOf(Char c) {
		if (c instanceof RtHero h) return Deltas.foeTurn(h.spdcoop$turn().until() - h.spdcoop$turn().from(), h.spdcoop$turn().until() - RealTime.real());
		TurnMeter t = ((RtMob) c).spdcoop$turn();
		return Deltas.foeTurn((t.until() - t.from()) * RealTime.turnSeconds(), (t.until() - RealTime.world()) * RealTime.turnSeconds());
	}

	private static int state(Char c) {
		return c instanceof Hero h && h.isAlive() && Pace.fighting(h) ? Delta.STATE_FIGHTING : 0;
	}

	/**
	 * What tells one state of a creature from another: everything a window draws that is not its
	 * position, its hit points or whether it is fighting. When it changes, the whole creature goes
	 * out again, the way it did when it arrived.
	 */
	private static String sig(Char c) {
		StringBuilder s = new StringBuilder(c.getClass().getName()).append('|').append(c.HT).append('|').append(c.alignment);
		s.append(c.paralysed > 0 ? '1' : '0').append(c.rooted ? '1' : '0').append(c.flying ? '1' : '0').append(Carried.hidden(c) > 0 ? '1' : '0');
		List<String> buffs = new ArrayList<>();
		for (Buff b : c.buffs()) buffs.add(b.getClass().getName());
		Collections.sort(buffs); // the set keeps insertion order, which shifts with every add and remove
		s.append('|').append(String.join(",", buffs));
		if (c instanceof Mob m) s.append('|').append(m.state == null ? "" : m.state.getClass().getName());
		if (c instanceof Necromancer n) s.append('|').append(n.summoning);
		if (c instanceof Goo g) s.append('|').append(pumped(g));
		if (c instanceof Hero h) s.append('|').append(h.exp);
		if (c instanceof Hero h && h.belongings != null) {
			Belongings b = h.belongings;
			s.append('|').append(b.armor == null ? -1 : b.armor.tier);
			s.append('|').append(slot(b.weapon)).append('|').append(slot(b.armor)).append('|').append(slot(b.artifact));
			s.append('|').append(slot(b.misc)).append('|').append(slot(b.ring)).append('|').append(slot(b.secondWep));
		}
		return s.toString();
	}

	private static String slot(Item i) { return i == null ? "" : i.getClass().getName(); }

	private static final Field PUMPED = pumpedField();

	private static Field pumpedField() {
		try {
			Field f = Goo.class.getDeclaredField("pumpedUp");
			f.setAccessible(true);
			return f;
		} catch (ReflectiveOperationException e) {
			throw new ExceptionInInitializerError(e);
		}
	}

	private static int pumped(Goo g) {
		try {
			return PUMPED.getInt(g);
		} catch (IllegalAccessException e) {
			return 0;
		}
	}

	/** The heroes a snapshot leaves out: everyone's but the receiver's own. */
	static List<Delta.Change> others(Room room, Hero own) {
		List<Delta.Change> out = new ArrayList<>();
		for (Hero h : room.heroes()) if (h != own) out.add(add(h));
		return out;
	}

	private static Delta.Change add(Char c) {
		return new Delta.Change(c.id(), Delta.KIND_ADD, Saves.actor(c));
	}

	/** Fallen heroes stay listed: their player is still here and still has to see the floor. */
	private static List<Char> creatures(Room room) {
		List<Char> all = new ArrayList<>(room.heroes());
		Set<Char> there = Actor.chars(); // a new copy each time
		for (Mob m : room.level().mobs) if (there.contains(m)) all.add(m);
		return all;
	}
}
