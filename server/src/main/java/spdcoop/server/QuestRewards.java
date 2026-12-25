package spdcoop.server;

import com.shatteredpixel.shatteredpixeldungeon.Dungeon;
import com.shatteredpixel.shatteredpixeldungeon.Statistics;
import com.shatteredpixel.shatteredpixeldungeon.actors.hero.Hero;
import com.shatteredpixel.shatteredpixeldungeon.actors.hero.HeroSubClass;
import com.shatteredpixel.shatteredpixeldungeon.actors.mobs.Mob;
import com.shatteredpixel.shatteredpixeldungeon.actors.mobs.npcs.Ghost;
import com.shatteredpixel.shatteredpixeldungeon.actors.mobs.npcs.Imp;
import com.shatteredpixel.shatteredpixeldungeon.actors.mobs.npcs.Wandmaker;
import com.shatteredpixel.shatteredpixeldungeon.items.EquipableItem;
import com.shatteredpixel.shatteredpixeldungeon.items.Item;
import com.shatteredpixel.shatteredpixeldungeon.items.armor.Armor;
import com.shatteredpixel.shatteredpixeldungeon.items.bags.Bag;
import com.shatteredpixel.shatteredpixeldungeon.items.quest.CorpseDust;
import com.shatteredpixel.shatteredpixeldungeon.items.quest.DwarfToken;
import com.shatteredpixel.shatteredpixeldungeon.items.quest.Embers;
import com.shatteredpixel.shatteredpixeldungeon.items.quest.EscapeCrystal;
import com.shatteredpixel.shatteredpixeldungeon.items.quest.ImpStatue;
import com.shatteredpixel.shatteredpixeldungeon.items.wands.Wand;
import com.shatteredpixel.shatteredpixeldungeon.items.weapon.Weapon;
import com.shatteredpixel.shatteredpixeldungeon.messages.Messages;
import com.shatteredpixel.shatteredpixeldungeon.plants.Rotberry;
import com.shatteredpixel.shatteredpixeldungeon.utils.GLog;
import com.shatteredpixel.shatteredpixeldungeon.windows.WndSadGhost;
import com.shatteredpixel.shatteredpixeldungeon.windows.WndWandmaker;
import com.watabou.utils.Reflection;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Predicate;

/**
 * Who gets what at the end of a quest and of a boss. Solo play keeps the game's own way.
 *
 * <p>The wandmaker has two wands, and gives them to the first two heroes who bring an offering. The ghost
 * rewards one hero, and so do the Tengu and the Dwarf King. The imp lets everybody who is in his vault take one
 * thing out. With {@link Rules#rewards} and {@link Rules#masks} each of these has something for every hero, once.
 */
public class QuestRewards {
	private static final String GHOST = "ghost", WANDMAKER = "wandmaker", IMP = "imp";
	/** What the imp pays the most for: his statue. */
	private static final int STATUE = 4000;

	private final Lobby lobby;

	QuestRewards(Lobby lobby) {
		this.lobby = lobby;
	}

	private List<Hero> heroes() {
		List<Hero> all = new ArrayList<>();
		for (Lobby.Slot slot : lobby.slots()) all.addAll(slot.heroes());
		return all;
	}

	/** How many heroes the run has. */
	public int party() { return heroes().size(); }

	private static boolean had(Hero h, String quest) { return Room.rewarded(h).contains(quest); }

	/** Whether nobody here is still to be rewarded. */
	private boolean all(String quest) { return heroes().stream().allMatch(h -> had(h, quest)); }

	private int without(Predicate<Hero> what) { return (int) heroes().stream().filter(what).count(); }

	/** How many masks the Tengu leaves. Even where it is one, it is there if anybody can use it. */
	public int masks() { return most(without(h -> h.subClass == HeroSubClass.NONE)); }

	/** How many crowns the Dwarf King leaves: always one, as in the game. */
	public int crowns() { return Math.max(1, most(without(h -> h.armorAbility == null))); }

	private static int most(int n) { return Rules.now().masks() ? n : Math.min(1, n); }

	private static void give(Hero h, Item reward, int cell) {
		reward.identify(false);
		if (reward.doPickUp(h)) GLog.i(Messages.capitalize(Messages.get(h, "you_now_have", reward.name())));
		else Dungeon.level.drop(reward, cell).sprite.drop();
	}

	// ---- the ghost ----

	/** Takes the hand-out over. False leaves it to the game, which then gives the one reward and ends the quest. */
	public boolean ghost(Hero h, Ghost ghost, Item reward) {
		if (reward != Ghost.Quest.weapon && reward != Ghost.Quest.armor) return true; // somebody else was faster
		if (!Rules.now().rewards()) return false;
		if (had(h, GHOST)) {
			GLog.w("You have had your reward. This one is for the others.");
			return true;
		}
		Item own = reward.duplicate();
		// What it is enchanted with is a secret until somebody chooses, and each gets a copy.
		if (own instanceof Weapon w && Ghost.Quest.enchant != null) w.enchant(Reflection.newInstance(Ghost.Quest.enchant.getClass()));
		else if (own instanceof Armor a && Ghost.Quest.glyph != null) a.inscribe(Reflection.newInstance(Ghost.Quest.glyph.getClass()));
		give(h, own, ghost.pos);
		Room.rewarded(h).add(GHOST);
		if (all(GHOST)) {
			ghost.yell(Messages.get(WndSadGhost.class, "farewell"));
			ghost.die(null);
			Ghost.Quest.complete();
		}
		return true;
	}

	// ---- the wandmaker ----

	/** Hands the chosen wand to the hero who asked, takes their offering, and sees the wandmaker
	 *  off once no wand is left or everyone has one. A hero gets one wand, ever; anything that is
	 *  not a wand on offer now is a stale window, and nothing happens. */
	public void serve(Hero h, Item reward) {
		if (h == null || reward == null || had(h, WANDMAKER)) return;
		if (reward != Wandmaker.Quest.wand1 && reward != Wandmaker.Quest.wand2) return;
		boolean each = Rules.now().rewards();
		Item quest = questItem(h);
		if (quest != null) quest.detach(h.belongings.backpack);
		else if (!each) return;
		// Where every hero gets one, both stay on offer for the next.
		give(h, each ? reward.duplicate() : reward, h.pos);
		Room.rewarded(h).add(WANDMAKER);
		if (!each) {
			if (reward == Wandmaker.Quest.wand1) Wandmaker.Quest.wand1 = null;
			else Wandmaker.Quest.wand2 = null;
		}
		if (Wandmaker.Quest.wand1 == null && Wandmaker.Quest.wand2 == null || all(WANDMAKER)) {
			Wandmaker npc = wandmaker();
			if (npc != null) {
				npc.yell(Messages.get(WndWandmaker.class, "farewell", Messages.titleCase(h.name())));
				npc.destroy();
				npc.sprite.die();
			}
			Wandmaker.Quest.complete();
		}
	}

	/** Whether this hero may have a wand for an offering that a friend brought. */
	public boolean owed(Hero h) {
		return Rules.now().rewards() && !had(h, WANDMAKER) && heroes().stream().anyMatch(o -> had(o, WANDMAKER));
	}

	/** Stands for the offering that a friend brought, for the wandmaker's window to show, or null. */
	public Item offering(Class<? extends Item> kind) { return owed(Dungeon.hero) ? Reflection.newInstance(kind) : null; }

	/** The offering the hero carries, whichever of the three the quest takes. */
	private static Item questItem(Hero h) {
		Item quest = h.belongings.getItem(CorpseDust.class);
		if (quest == null) quest = h.belongings.getItem(Embers.class);
		if (quest == null) quest = h.belongings.getItem(Rotberry.Seed.class);
		return quest;
	}

	/** The wandmaker on this floor, if there is one still to see off. */
	private static Wandmaker wandmaker() {
		for (Mob m : Dungeon.level.mobs) if (m instanceof Wandmaker w) return w;
		return null;
	}

	// ---- the imp ----

	/** Whether this hero can no longer go into the vault, now that somebody has come out. */
	public boolean vaultClosed(Hero h) { return !Rules.now().rewards() || had(h, IMP); }

	/** Whether the statue counts for a hero who does not have it: a friend found it, or has already brought it out. */
	public boolean statue() {
		if (!Rules.now().rewards()) return false;
		if (Statistics.questScores[3] >= STATUE) return true;
		return heroes().stream().anyMatch(h -> h.belongings.getItem(ImpStatue.class) != null);
	}

	/** The game destroys what a hero has in there but for one thing. Where others are still to choose, they find it on the floor. */
	public void leaveVault(Hero h, Item keeps) {
		Room.rewarded(h).add(IMP);
		if (!Rules.now().rewards() || all(IMP)) return;
		List<Item> found = new ArrayList<>();
		for (Item i : h.belongings) if (!(i instanceof Bag || i instanceof EscapeCrystal || i instanceof ImpStatue || i instanceof DwarfToken)) found.add(i);
		for (Item i : found) {
			// One of several potions is a copy, so the rest of them are for the others too.
			if (i == keeps) continue;
			if (i.isEquipped(h)) {
				i.cursed = false;
				if (!((EquipableItem) i).doUnequip(h, false, false)) continue;
			} else {
				i.detachAll(h.belongings.backpack);
			}
			if (keeps != null && i.isSimilar(keeps) && !(i instanceof EquipableItem || i instanceof Wand)) {
				if (i.quantity() <= 1) continue;
				i.quantity(i.quantity() - 1);
			}
			Dungeon.level.drop(i, h.pos).sprite.drop();
		}
	}

	/** The best that anybody came out with counts. */
	public void vaultScore(int score) {
		if (Imp.Quest.isCompleted() && score <= Statistics.questScores[3]) return;
		Statistics.questScores[3] = 0;
		Imp.Quest.complete(score);
	}
}
