package spdcoop.splitscreen;

import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import spdcoop.api.LocalPads;

/** Who plays on this computer, and with which controller. The first of them also has keyboard and mouse. */
final class Seats {
	static final int MOST = 4;
	/** Controllers that push a button within this time, in seconds, may be one that the computer sees twice. */
	private static final float TWICE = 0.12f;

	static final class Seat {
		String name, hero;
		/** The number of their controller, or {@link LocalPads#NONE}. */
		int pad = LocalPads.NONE;
		/** What it is called. One of the same name takes its place when it is plugged in again. */
		String called = "";

		Seat(String name, String hero) {
			this.name = name;
			this.hero = hero;
		}
	}

	final List<Seat> all = new ArrayList<>();
	private final Map<Integer, Set<String>> before = new HashMap<>();
	/** Controllers that asked to join, and how long ago. */
	private final Map<Integer, Float> asking = new HashMap<>();

	Seat of(int pad) {
		for (Seat s : all) if (pad != LocalPads.NONE && s.pad == pad) return s;
		return null;
	}

	static void give(Seat s, LocalPads.Pad p) {
		s.pad = p.id();
		s.called = p.name();
	}

	/** What each controller has begun to push since the last time. What is down the first time does not count. */
	Map<LocalPads.Pad, Set<String>> pressed(Collection<LocalPads.Pad> pads) {
		Map<LocalPads.Pad, Set<String>> out = new java.util.LinkedHashMap<>();
		for (LocalPads.Pad p : pads) {
			Set<String> now = new HashSet<>(p.plain()), was = before.put(p.id(), p.plain());
			now.removeAll(was == null ? p.plain() : was);
			if (!now.isEmpty()) out.put(p, now);
		}
		return out;
	}

	/** This controller asks for a player. One that has a player may do so too, and get nothing. */
	void ask(LocalPads.Pad p) { asking.putIfAbsent(p.id(), 0f); }

	boolean asks(int pad) { return asking.containsKey(pad); }
	void answered() { asking.clear(); }

	/**
	 * Those who have asked and are to get a player now. Some programs show the computer a second, pretend Xbox controller
	 * that repeats what the real one does; of two that ask at once, only the other kind counts then.
	 */
	List<LocalPads.Pad> joining(Collection<LocalPads.Pad> pads, float seconds) {
		List<LocalPads.Pad> there = pads.stream().filter(p -> asking.containsKey(p.id())).toList();
		asking.keySet().retainAll(there.stream().map(LocalPads.Pad::id).toList());
		asking.replaceAll((id, t) -> t + seconds);
		if (asking.values().stream().noneMatch(t -> t >= TWICE)) return List.of();
		asking.clear();
		boolean real = there.stream().anyMatch(p -> p.known() && !xbox(p));
		List<LocalPads.Pad> out = new ArrayList<>();
		for (LocalPads.Pad p : there) {
			if (of(p.id()) == null && !(real && p.known() && xbox(p))) out.add(p);
		}
		return out;
	}

	/** Whether this may be a pretend one. */
	static boolean pretend(LocalPads.Pad p) { return p.known() && xbox(p); }

	/** The first player whose controller is not there, or who has none; or null. */
	Seat without(Collection<LocalPads.Pad> pads) {
		for (Seat s : all) if (pads.stream().noneMatch(p -> p.id() == s.pad)) return s;
		return null;
	}

	private static boolean xbox(LocalPads.Pad p) { return p.family().startsWith("XBOX"); }

	/** Finds those again that were unplugged. True if somebody's controller has changed. */
	boolean replug(Collection<LocalPads.Pad> pads) {
		boolean changed = false;
		for (Seat s : all) {
			if (s.called.isEmpty() || pads.stream().anyMatch(p -> p.id() == s.pad)) continue;
			for (LocalPads.Pad p : pads) {
				if (!p.name().equals(s.called) || of(p.id()) != null) continue;
				give(s, p);
				changed = true;
				break;
			}
		}
		return changed;
	}

	/** A name nobody else here has, as the host lets each in only once. */
	String free(String wanted, Seat but) {
		String name = wanted;
		for (int n = 2; taken(name, but); n++) name = wanted.substring(0, Math.min(wanted.length(), spdcoop.net.Protocol.NAME_MAX - 2)) + " " + n;
		return name;
	}

	private boolean taken(String name, Seat but) {
		for (Seat s : all) if (s != but && s.name.strip().equalsIgnoreCase(name.strip())) return true;
		return false;
	}
}
