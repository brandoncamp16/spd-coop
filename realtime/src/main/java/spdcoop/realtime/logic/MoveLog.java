package spdcoop.realtime.logic;

import java.util.ArrayList;
import java.util.List;

/**
 * The last moves of everyone in a fight, the oldest first, and how far the list of them has slid. The
 * newest is the one that happens now. Steps that follow each other become one line, and so do blows
 * that land together.
 */
public final class MoveLog {
	/** {@code what} is null for one that has yet to come. {@code damage} and {@code icon} are for a hit. */
	public record Line(int who, Move what, int target, int damage, int icon, int times, String whose, String text, float at) {}

	private static final int KEEP = 12;
	/** Blows of one swing land within this many seconds. */
	private static final float TOGETHER = 0.05f;
	/** Of what is left to slide, the share it does in a second, and the least it moves, in lines. */
	private static final float QUICK = 9, LEAST = 1.5f;

	private final List<Line> lines = new ArrayList<>();
	/** The line in the middle, counted from the oldest there is. In between two while it slides. */
	private float middle = -1;
	/** How many of the oldest are not kept any more. */
	private int gone;

	public void clear() {
		lines.clear();
		middle = -1;
		gone = 0;
	}

	/** Someone did something. {@code whose} and {@code text} are how it is written, without a damage or how often. */
	public void add(int who, Move what, int target, int damage, int icon, String whose, String text, float at) {
		Line last = lines.isEmpty() ? null : lines.get(lines.size() - 1);
		if (last != null && last.who == who && last.what == what) {
			if (what == Move.STEP) {
				lines.set(lines.size() - 1, new Line(who, what, target, 0, icon, last.times + 1, whose, text, at));
				return;
			}
			if (what == Move.HIT && last.target == target && at - last.at < TOGETHER) {
				lines.set(lines.size() - 1, new Line(who, what, target, last.damage + damage, icon, 1, whose, text, last.at));
				return;
			}
		}
		lines.add(new Line(who, what, target, damage, icon, 1, whose, text, at));
		if (lines.size() > KEEP) {
			lines.remove(0);
			gone++;
			middle = Math.max(0, middle - 1);
		}
		if (lines.size() == 1) middle = 0; // the first one has nothing to slide away from
	}

	/** Lets the list slide on towards the newest line. */
	public void slide(float seconds) {
		float to = lines.size() - 1, left = to - middle;
		if (left <= 0) {
			middle = to;
			return;
		}
		middle += Math.min(left, Math.max(LEAST, left * QUICK) * seconds);
	}

	public float middle() { return middle; }
	public List<Line> lines() { return lines; }
	/** The number the first of the lines has among all there ever were. Each line keeps its own. */
	public int first() { return gone; }
}
