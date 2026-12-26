package spdcoop.server;

import com.shatteredpixel.shatteredpixeldungeon.Dungeon;
import com.shatteredpixel.shatteredpixeldungeon.actors.hero.Hero;
import com.shatteredpixel.shatteredpixeldungeon.actors.hero.HeroSubClass;
import com.shatteredpixel.shatteredpixeldungeon.actors.mobs.Mob;
import com.shatteredpixel.shatteredpixeldungeon.actors.mobs.npcs.Wandmaker;
import com.shatteredpixel.shatteredpixeldungeon.items.Item;
import com.shatteredpixel.shatteredpixeldungeon.items.quest.CorpseDust;
import com.shatteredpixel.shatteredpixeldungeon.items.quest.Embers;
import com.shatteredpixel.shatteredpixeldungeon.messages.Messages;
import com.shatteredpixel.shatteredpixeldungeon.plants.Rotberry;
import com.shatteredpixel.shatteredpixeldungeon.utils.GLog;
import com.shatteredpixel.shatteredpixeldungeon.windows.WndWandmaker;
import java.util.HashSet;
import java.util.Set;

/** The wandmaker's reward, one per hero of the run. Solo play keeps the vanilla window; in a run
 *  every hero who brings an offering gets their own wand, and a window left open from before the
 *  last hand-out cannot give the same wand away twice. The wandmaker leaves when the last wand is
 *  gone, or as soon as everyone has taken one. */
public class QuestRewards {
	private final Lobby lobby;
	private final Set<Hero> claimed = new HashSet<>();

	QuestRewards(Lobby lobby) {
		this.lobby = lobby;
	}

	/** How many heroes the run has. */
	public int party() {
		int n = 0;
		for (Lobby.Slot slot : lobby.slots()) {
			n += slot.heroes().size();
		}
		return n;
	}

	/** Whether anybody in the run has no subclass yet. */
	public boolean maskNeeded() {
		for (Lobby.Slot slot : lobby.slots()) for (Hero h : slot.heroes()) if (h.subClass == HeroSubClass.NONE) return true;
		return false;
	}

	/** Hands the chosen wand to the hero who asked, takes their offering, and sees the wandmaker
	 *  off once no wand is left or everyone has one. A hero gets one wand, ever; anything that is
	 *  not a wand on offer now is a stale window, and nothing happens. */
	public void serve(Hero h, Item reward) {
		if (h == null || reward == null) {
			return;
		}
		if (claimed.contains(h)) {
			return;
		}
		if (reward != Wandmaker.Quest.wand1 && reward != Wandmaker.Quest.wand2) {
			return;
		}
		Item quest = questItem(h);
		if (quest != null) {
			quest.detach(h.belongings.backpack);
		}
		reward.identify(false);
		if (reward.doPickUp(h)) {
			GLog.i(Messages.capitalize(Messages.get(h, "you_now_have", reward.name())));
		} else {
			Dungeon.level.drop(reward, h.pos).sprite.drop();
		}
		claimed.add(h);
		if (reward == Wandmaker.Quest.wand1) {
			Wandmaker.Quest.wand1 = null;
		} else {
			Wandmaker.Quest.wand2 = null;
		}
		if ((Wandmaker.Quest.wand1 == null && Wandmaker.Quest.wand2 == null) || claimed.size() >= party()) {
			Wandmaker npc = wandmaker();
			if (npc != null) {
				npc.yell(Messages.get(WndWandmaker.class, "farewell", Messages.titleCase(h.name())));
				npc.destroy();
				npc.sprite.die();
			}
			Wandmaker.Quest.complete();
		}
	}

	/** The offering the hero carries, whichever of the three the quest takes. */
	private static Item questItem(Hero h) {
		Item quest = h.belongings.getItem(CorpseDust.class);
		if (quest == null) {
			quest = h.belongings.getItem(Embers.class);
		}
		if (quest == null) {
			quest = h.belongings.getItem(Rotberry.Seed.class);
		}
		return quest;
	}

	/** The wandmaker on this floor, if there is one still to see off. */
	private static Wandmaker wandmaker() {
		for (Mob m : Dungeon.level.mobs) {
			if (m instanceof Wandmaker) {
				return (Wandmaker) m;
			}
		}
		return null;
	}
}