# How multiplayer scales

Date: 2026-12-25. What changes when several heroes play one run, by how much, and who is counted. This is
what the code does now. `docs/01-gameplay.md` has the decisions behind it. Solo play never runs any of it.

A run holds up to five players, on any number of floors at once.

## At a glance

| Heroes | 1 | 2 | 3 | 4 | 5 |
|---|---|---|---|---|---|
| Potions and scrolls | 1x | 1.5x | 2x | 2.5x | 3x |
| Healing potions and food | 1x | 2.25x | 3.5x | 4.75x | 6x |
| Experience of a kill, for all together | 1x | 1.5x | 2x | 2.5x | 3x |
| Turns until the next enemy on floor 2 / 12 / 24 | 50 | 2.8 / 4.3 / 6.1 | the same | the same | the same |
| Embers from the Wandmaker's elemental | 1 | 2 | 3 | 4 | 5 |
| Boss toughness, only with `bosses = party` | 1x | 1.5x | 2x | 2.5x | 3x |
| Masks and crowns, only with `masks = each` | 1 | up to 2 | up to 3 | up to 4 | up to 5 |

For each hero, that is:

| Heroes | 1 | 2 | 3 | 4 | 5 |
|---|---|---|---|---|---|
| Potions and scrolls | 1 | 0.75 | 0.67 | 0.63 | 0.6 |
| Healing potions and food | 1 | 1.13 | 1.17 | 1.19 | 1.2 |

Never scaled, by any rule: the health, damage, speed and number of ordinary enemies on a floor; gold; weapons, armour,
rings, artifacts and wands; Potions of Strength and Scrolls of Upgrade; a shop's stock and its prices; hunger, which every hero has alone.

## Who is counted

| Rule | Heroes counted | When |
|---|---|---|
| What lies on a new floor | The whole run, on any floor, and those coming down together | Once, as the floor is made |
| What an enemy drops | On that floor | At the kill |
| Experience | On that floor | At the kill |
| How soon enemies come back | The whole run | All the time |
| Boss toughness | On that floor | At each blow |
| Embers, masks, crowns, quest rewards | The whole run, fallen and AFK too | When they are handed out |

- **Fallen** and **AFK** heroes count for nothing in the first five rows. An AFK hero gets no experience, and enemies ignore them.
- **Players who left** are not in the dungeon and never count. Their hero is kept for them.
- **Players in the lobby** do not count until they go down.
- **Late joiners** change nothing about floors that are there already. New floors are made for them too.
- Heroes past the fifth would add nothing, but there cannot be more.

## Loot

Code: `server/PartyLoot`, `PartyLootMixin`.

With `n` heroes and `k` things in the game's own amount, there are more of them:

    potions, scrolls:        k * 0.5  * (n - 1)
    healing potions, food:   k * 1.25 * (n - 1)

The whole part is certain. The part left over is the chance of one more: 1.5 more is one, and another one half the time.

**On a new floor**

- Potions and scrolls count, each for themselves, if they lie open or in the shop. What chests, skeletons, tombs and mimics hold does not.
- Food and healing potions count wherever they lie, chests too, but not in the shop.
- The extras lie free in ordinary rooms. Extra potions and scrolls are of random common kinds, so never Strength or Upgrade, though healing can be
  among them. Extra healing is always a healing potion.
- Potions of Strength and Scrolls of Upgrade count towards `k`, but the party still shares the solo number of them.
- The floor itself stays exactly as its seed makes it. The extras come from random numbers of their own and do not use up the game's supply of kinds.
- Boss floors, the blacksmith's mine and the Imp's vault get no extras.

**From an enemy**

- Whether it drops something, and what, is the game's own roll. If that is a potion, a scroll or food, more of the same kind fall beside it.
- What a Ring of Wealth or a lucky weapon finds on top does not grow.

*Example:* a floor with 3 potions, 2 scrolls, 1 ration and 1 healing potion in a chest, made while four heroes are up, gets 4 or 5 potions, 3 scrolls,
3 or 4 meals and 3 or 4 healing potions more.

Whoever picks something up first has it. Gold belongs to who picks it up.

## Experience

Code: `SharedXpMixin`.

- The killer gets all of it, as alone. Every other hero on the floor who is up and not AFK gets half, rounded up.
- It is not split: a second hero takes nothing from the first. 5 experience is 5 and 3; 1 is 1 and 1.
- What the killer gets decides. An enemy too weak to teach the killer anything teaches the others nothing either.
- Only experience is shared. What a kill does for a ring, an artifact or a monk stays with the killer.
- Heroes on other floors get nothing.

## Enemies that come back

Code: `server/Respawns`.

- Alone, one comes back every 50 turns. With two or more heroes in the run it is **2.5 turns, and 0.15 more for each floor down**.
  It does not get faster with a third.

| Floor | 2 | 4 | 7 | 12 | 17 | 24 |
|---|---|---|---|---|---|---|
| Turns | 2.8 | 3.1 | 3.55 | 4.3 | 5.05 | 6.1 |

- A turn is one second, and 0.75 s in a fight on Normal.
- The floor's limit is the game's own: 3, and the last step towards the next boss (floor number modulo 5), and 0 to 2 more; a third more on a large floor.
  So cleared floors fill up again quickly, but never more than usual.
- What makes the game's own time shorter makes this one shorter by the same share: a dark floor, carrying the Amulet, a Dimensional Sundial's effect. Never under half a turn.
- They come asleep, unless the Amulet has been found, and never where any hero of the floor can see it.
- Not on floor 1, not on boss floors, and in the mines at their own pace.
- When the second hero leaves, falls or goes AFK, it is 50 turns again, and the other way round at once.

## Bosses

Code: `server/BossHealth`, `MoreMasksMixin`, `MoreCrownsMixin`, `TenguDoorMixin`, `KingDoorMixin`.

- **Usually bosses are as tough as alone.**
- With `bosses = party` a blow takes less: its damage is divided by 1 + 0.5 for each hero past the first. A part left over is a chance of one more point.
  The health shown stays the usual number, because the fights change at certain health.

| Heroes up on the floor | 1 | 2 | 3 | 4 | 5 |
|---|---|---|---|---|---|
| A blow of 30 takes | 30 | 20 | 15 | 12 | 10 |

- It holds for the boss alone, on boss floors: not for who the boss calls, and not for the part of the Dwarf King's fight in which his servants have to fall.
- It follows the heroes: when one falls, the next blow takes more again.
- What a boss does to heroes never grows.
- The doors to Tengu and the Dwarf King close once every hero on the floor who is up is inside.
- Tengu leaves one mask if anybody still needs one, and the Dwarf King one crown. With `masks = each` it is a mask for each hero without a subclass,
  and a crown for each without an armor ability, but at least one.

## Quests

Code: `server/QuestRewards`.

| Quest | Usually | With `rewards = each` |
|---|---|---|
| Ghost | One reward for one hero | Every hero may choose one, the same two to choose from. The Ghost leaves when all have |
| Wandmaker | Two wands, for the first two heroes who bring an offering | Every hero may choose one wand, and one offering is enough for all |
| Imp | Everybody who is in the vault takes one thing out. Once the first comes out nobody else can go in | It stays open until every hero has been in. The statue counts for all, and what one cannot take stays for the next |
| Blacksmith | As alone: one favour, shared | The same |

- Nobody is rewarded twice for one quest. That is saved with the hero.
- The newborn elemental leaves an ember for each hero, under either rule.

## Falling and getting up

Code: `GameServer.fall`, `rise`, `Room.raise`.

| | What happens |
|---|---|
| A friend helps | Clear the room and step onto the fallen hero: they get up with 1 health and everything they had. No limit |
| Nobody on the floor can | After 10 s the hero is back at the stairs with half their health. **Three times** in a run |
| On a boss floor, or with none left | They lie there until a friend helps |
| Ankh | As in the game, for its owner |
| Everybody has fallen | The run is lost, and a new one starts after 10 s |

- Each hero has three returns, however many heroes there are.
- On Normal the hero comes back with weapon and armour, and the rest lies in a backpack where they fell, which only they can pick up. On Easy they keep it all.

## Difficulty

Easy or Normal does not depend on the number of heroes, and comes on top of everything here.

| | Easy | Normal |
|---|---|---|
| Time between an enemy's attacks | 3 s | 1 s |
| A turn in a fight | 1 s | 0.75 s |
| After a return to the stairs | Everything is kept | A backpack to fetch |

## Rules a host can change

On the Host page: "Rules". On a server: `server.txt`, for all of its games or, as in `2.masks = each`, for one. They hold from the start of the server.
What is not as usual is said in the chat to everybody who joins, and `/rules` says it again.

| `server.txt` | Usual | Other |
|---|---|---|
| `respawns` | `fast` | `normal`: 50 turns, whatever the party |
| `rewards` | `one` | `each` |
| `masks` | `one` | `each` |
| `bosses` | `normal` | `party` |
| `public` | `no` | `yes` |

The amounts of loot and experience cannot be changed.

## Public dungeon

`public = yes`. A dungeon that goes on, for people who come and go. Code: `server/Refill`, `GameServer.bosses`, `GameServer.anew`.

- **Enemies** come back in three quarters of the time above, also for one hero alone. Floor 1 has up to 8.
- **Items:** every 5 s up to 2 new things, and one more for each player on the floor, until as much lies there as when the floor was made. 28 % potions,
  28 % scrolls, 15 % armour, 14 % stones, 8 % food, 7 % thrown weapons. Never Strength or Upgrade.
- **Chests:** 20 s after one is opened there is another of its kind somewhere, with 1 to 3 of these things in it, and its key lies on the floor.
- Items and chests come back only while somebody is on the floor, and not on boss floors or in quest areas.
- **Bosses** come back 30 s after they died at the earliest, once everybody has left the floor and no backpack lies there. Everybody is told. Who comes up from below
  to such a floor starts at its entrance.
- **Heroes who are lost for good** are replaced by a new one of the same class on floor 1, 10 s after nobody on their floor can help. The dungeon does not end.
  Only winning with the Amulet ends it.
- New players start on floor 1.
- Strength and upgrades stay as many as one hero finds. That makes a long public dungeon hard, as in the online version.
- A run that was played alone never becomes public.

## Winning

One hero with the Amulet can end the run for everybody. Each player gets a place in their own rankings, with their own hero and the statistics of the run, and the badges
for winning. All other badges, and the journal, belong to solo play.

## Time

- All floors with a hero on them run at the same time. Empty ones stand still.
- In a fight, everybody on a floor shares one beat.
- A player who has the dungeon to themselves pauses it by opening a window, if "Pause In Menus" is on. With a second player in the dungeon nothing pauses.

## Where this is not the online version

| | Online version | Here |
|---|---|---|
| Food and healing | Food as alone, healing like other potions | Both grow faster than the party |
| Helping a friend up | Broken | Works |
| Easy | Loses more than Normal | Keeps everything |
| Bosses with the party | Never | A rule, off at first; the factor is ours |
| Rewards, masks and crowns for each hero | Never | Rules, off at first |
| Bosses of a public dungeon | Come back while heroes are there | Only once the floor is empty, as the floor is made anew |
| Enemies on floor 1 of a public dungeon | None come back | Up to 8 |
| A player who leaves | Their hero can die after 60 s | Their hero is kept |

## Where the numbers are

| Number | Place | Check |
|---|---|---|
| Loot 0.5 and 1.25, at most 5 | `PartyLoot` | `coop`, `scaling` |
| 2.5 and 0.15 turns, public x0.75, 8 on floor 1 | `Respawns` | `scaling`, `public` |
| Boss 0.5, at most 5 | `BossHealth` | `scaling` |
| 5 s, 20 s, 2 things, 1 to 3 in a chest | `Refill` | `public` |
| 30 s for a boss, 10 s for a return, 10 s for a new run | `GameServer` | `public`, `fall` |
| Three returns | `Seat` | `fall` |
| Five players | `Lobby` | `net` |

The checks are parts of `./gradlew headlessCheck`.
