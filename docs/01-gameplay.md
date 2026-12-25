# Co-op gameplay: what the fork does, and what we should do

Date: 2026-12-20. Sources: the fork at `pixel_dungeon_online` (`296f9d8`) and upstream
Shattered Pixel Dungeon v4.0.4 (`f04c9b0`). Paths are relative to the fork's `backend/app/`.

This replaces `docs/2026-12-20-multiplayer-gameplay-handoff.md` in the fork, which has
errors (listed at the end).

## 1. How the fork plays

### Time

This is the biggest departure from vanilla. A room uses one of two modes.

**Real-time (the default).** Everything runs on a 40 Hz clock. One vanilla turn is one real
second, and a base-speed step takes 0.15 s. The tactical layer of SPD (stop, think, spend a
consumable) mostly disappears, because thinking costs health.

**Turn-based (labelled experimental).** This is the valuable part. It is *not* round-robin
(`engine/turn/instance.py`):

- Each hero has their own next-action time. Acting costs that hero the normal SPD time.
- The world advances only when no hero who matters is due. Several heroes can be due at
  once and act in any order.
- A hero who sees no enemy and is idle is **parked**: they never hold up the clock.
- A hero who is due and can see an enemy holds up the clock until they act, or until the
  turn timer (60 s by default) makes them wait.
- Long walks continue one step per turn and stop when a new enemy appears.

Its main flaw is that there is **one clock for the whole room**:

- A fight on floor 3 freezes a teammate who is exploring floor 5.
- A parked hero's time still passes, so an idle player gets hungrier while others act.

### The party

| Rule | Fork behaviour | Where |
|---|---|---|
| Size | 5 connected in private rooms; no cap found for the public room | `api/connection_manager.py:81,703` |
| Floors | Each hero takes stairs alone. Any number of floors can be active; empty floors freeze | `engine/game/floors.py:66` |
| Vision | Fog and explored map are per hero | `engine/game/visited_cells.py` |
| XP | Killer gets full XP. Other living heroes on that floor get half, rounded up | `engine/game/mob_death.py`, `_award_kill_xp` |
| Gold | Per hero | `engine/game/npc_economy.py` |
| Floor loot | First to pick it up owns it. In this mod a thrown weapon stays its thrower's | `engine/game/items.py` |
| Friendly fire | Direct attacks cannot hit allies. **Bombs can** | `engine/game/bombs.py`, `_explosion_victims` |
| Enemy targeting | Current aggro target, else the nearest visible hostile | `engine/game/ai_spd_common.py` |
| Boss entry | Party vote for Tengu and Dwarf King only | `tengu_arena.py`, `ai_dwarf_king.py` |
| Winning | One hero holding the Amulet ends the run for everyone | `engine/game/amulet_flow.py` |
| PvP | Optional "dungeon faction" lets players be monsters | `api/connection_manager.py:703` |

### Loot and difficulty scaling

- Potions and scrolls scale with the number of living heroes: 1x solo, then +0.5x per
  extra hero, up to 3x for five. This applies to floor generation and monster drops.
- Food, gear and gold do **not** scale, but every hero has their own hunger. (Ours does scale food: see below.)
- I found **no** scaling of enemy or boss health, damage or count with party size.
- Monsters respawn every 2.5 turns plus 0.15 per depth, up to the floor's limit. Vanilla
  is 50 turns, so this is roughly 15 to 20 times faster. It is an XP and loot farm.
- Only the public room also respawns items, chests and bosses.

### Death

| Case | Result |
|---|---|
| Blessed Ankh | Instant revive |
| Unblessed Ankh | Choose 2 items to keep |
| Easy or Normal, not a boss floor | Up to 3 respawns at the stairs with 50% HP |
| Hard, boss floor, or respawns used up | Final death |
| Gear | Dropped in a backpack that only its owner can recover |
| Disconnect | Hero becomes a ghost enemies ignore. After 60 s it **dies**, except in private rooms that reached depth 2, where it is kept |

## 2. Design problems to avoid

These are the co-op flaws in the fork, by reading the code.

1. **One subclass per party.** Tengu drops one mask and the Dwarf King one crown, however
   many heroes there are. In a party of five, four never get a subclass or armor ability
   from that kill.
2. **One reward per quest.** The Ghost, Wandmaker and Imp each pay one hero.
3. **Confused identification.** When one hero identifies a potion, the rules treat it as
   known to the party, but teammates still see it as unknown.
4. **Teammate revive appears broken.** The Reviving Potion clears `is_downed` but never
   sets `is_alive` (`engine/game/movement/melee.py:94-108`).
5. **Easy is harsher than Normal on respawn.** The comment says Easy keeps all gear. The
   code keeps weapon and armor only on Normal (`engine/game/players.py:706-709`).
6. **Loot depends on who is alive when a floor is first generated,** so late joiners
   dilute a floor that was rolled for fewer people.
7. **Bosses do not scale,** so five heroes flatten them.

## 3. Rules for the new game

**Decision (brandoncamp16, 2026-12-20): keep the fork's gameplay systems fully intact.** Section 1
is therefore the specification, including real-time and turn-based rooms, the public
dungeon, private rooms, playable monsters, party loot, shared XP, respawns and AFK ghosts.

**Update (same day):** turn-based rooms are postponed. brandoncamp16 may want their own turn-based
version later, so the fork's is not being carried over. Balance numbers are reused as they are.

The original jar supplies vanilla behaviour. The server mod supplies everything in
section 1 that differs from it.

Section 2 lists flaws. Until decided otherwise:

- **Fix** what is clearly broken: teammate revive (4) and Easy dropping more gear than
  Normal (5).
- **Keep** what may be intended: single mask, crown and quest rewards (1, 2), split
  identification (3), loot rolled for living heroes (6), unscaled bosses (7). Each gets a
  server setting, defaulting to the fork's behaviour.

**Built 2026-12-24.** What all of it does now, with every number, is in `docs/07-multiplayer-scaling.md`. Playable monsters
become a mod of their own later (brandoncamp16, 2026-12-24).

### How potions and scrolls scale

Built 2026-12-22. All of it is in `server/.../PartyLoot.java`; solo play never runs it.

| Living heroes | 1 | 2 | 3 | 4 | 5 |
|---|---|---|---|---|---|
| Potions and scrolls | 1x | 1.5x | 2x | 2.5x | 3x |

| Healing potions and food | 1x | 2.25x | 3.5x | 4.75x | 6x |

**Decision (brandoncamp16, 2026-12-23):** healing and food must be easier to come by in a party, not harder, as
the difficulty grows in other ways. With the fork's rule two heroes shared one hero's food, and each found less
healing than alone. Now each finds as much as alone and a bit more. It counts food and healing wherever they lie on a
floor, chests too, but not a shop's stock, and also what enemies drop.

A part left over is a chance of one more. The two places it applies differ a little, as
they do in the fork:

| | A new floor | What an enemy drops |
|---|---|---|
| Heroes counted | Living heroes of the whole run, on any floor | Living heroes on the enemy's floor |
| When | Once, when the first hero arrives. Later joiners and deaths change nothing | At each kill |
| What is counted | Potions and scrolls lying open, separately, with a shop's stock among them. What chests, skeletons, tombs and mimics hold is not counted | The potion or scroll the enemy dropped, if it dropped one |
| What is added | Random common kinds, free to take, in ordinary rooms. Never strength or upgrading | More of the same kind, on the same cell |

- **Strength and upgrades** are counted but never added, so a party of five shares the solo
  number of them on each floor.
- **The rest of the dungeon stays as the seed has it.** The extras are laid after the floor is
  made, from random numbers of their own, and do not use up the game's supply of kinds.
- **People starting together** wait for each other before the first floor is made, so it is made for all
  of them. The first who came starts the game once the others are ready. Who joins later is not counted on
  floors that are there already. When a lost run starts over, its first floor is made for everyone.
- **Not scaled:** quest areas (the mine and the vault), boss floors (nothing lies there), and
  extra finds from a Ring of Wealth or a lucky weapon.
- **Healing** may also be among the random extra potions, on top of its own share.
- **Example:** a floor with 3 potions and 2 scrolls, made while four heroes live (2.5x), gets 4
  or 5 more potions and 3 more scrolls.

## 4. Errors in the old handoff doc

- "Mobs stay dead" in vanilla: wrong. Vanilla respawns them every 50 turns.
- Item, chest and boss respawns apply to the public room only.
- Teammates cannot resurrect a dead hero; that path appears broken.
- Party identification is only half shared.
- `sim_unit` is not the only difference between modes. Turn mode has about 2,000 lines of
  its own code.
- The global loop does not always broadcast: idle private rooms hibernate after 60 s.
- Several file paths are wrong, such as `engine/game/turn/` (it is `engine/turn/`).
