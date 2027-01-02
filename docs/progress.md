# Progress

## Phase 0: foundation. Done 2026-12-20

- Loader: Fabric Loader 0.20.1 with our own game provider, instead of the custom ASM patcher first planned.
- Packaged Windows build starts the official Windows 4.0.4 download to its welcome screen, using
  only its bundled Java. Game files were unchanged and saves go to a separate folder.
- Headless check: 26/26 floors, 100/100 two-hero fights, 20/20 real-time rooms, 4 weapon speeds.
- `balance.json` holds step, attack and wind-up times. Attack speeds are read from the online
  version's classes by `tools/extract_attack_speed.py`.

Not checked: playing a full run by hand, macOS, Linux.

### Things learned

- Fabric does not expose the game jar's manifest, so the loader publishes it as system properties.
- The bundled Java needs all of `java.se`; Mixin uses modules a trimmed one leaves out.
- The local model returned nothing for Tengu's timings. Checks on its work must also look for
  **missing** answers. `data/reference/online-enemy-timings.json` is therefore only a starting point.

## Phase 1: real-time core. Done 2026-12-20

- New mod `realtime/`: a 40-steps-a-second clock replaces the turn loop on the render thread.
  The original actor thread is never started while real time is on.
- Each creature keeps the original's own turn time. A creature waiting on an animation is
  skipped until it reports back, and released after 3 s.
- Hero: walks 0.15 s a tile and can walk during the weapon cooldown. The weapon cooldown is the
  original swing delay. Auto, Manual and Off modes. Presses during the cooldown are remembered
  for 0.25 s. Hold the attack key or button to keep swinging in Manual. Fork rest healing:
  1 HP per 3 s after standing still 2 s with no enemy within 5 tiles.
- Enemies: 1 s wind-up on contact, then the online version's per-class cooldown. They walk
  0.3 s a tile, and the hit lands at the start of the swing.
- Screen: an attack-mode button with a cooldown bar under the top-right menu. F6 cycles the mode.
  The clock pauses while a window is open (setting, on by default).
- Headless check, now through the real engine:
  - weapon speeds in Auto;
  - a rat bites 10 times in 30 s;
  - Manual is silent until pressed and keeps swinging while held;
  - Off never swings;
  - the hero walks 0.142 s a tile and a rat 0.3 s a tile;
  - bots on floors 1 to 4, 40/40 runs, no creature stuck.
- Real window, driven by `tools/drive-windows.ps1`: new game, the floor loads in real time,
  arrow keys walk, F6 switches Auto to Manual.

Who wrote what: the local model was blocked by its low-memory guard (2 GB free against a 6 GB
limit) for the four small logic classes, so the lead wrote them. Once memory was free, the local
model reviewed all Phase 1 code in 32 s. 3 of its 11 findings were real and are fixed:
- slowed enemies waited too long;
- back-dated rest healing after a floor change;
- a missing null check.
The other 8 were checked against the original and rejected.

Not checked yet:
- live combat watched in the window (covered headless only);
- floor 5: Goo's code casts to its own sprite class, which the test kit's stand-in cannot be,
  so boss floors need sprite stand-ins (Phase 2).

### Things learned

- The original only forwards keys bound to an action, so new keys need `KeyBindings.isKeyBound`.
- Clock steps add rounding error; the attack gate allows 0.0001 s so 0.5 s weapons do not drift
  a step per swing.
- PowerShell must be DPI-aware to capture and click the game window at its real size.

## Phase 2: real time complete. Release 1 (0.2.0, Windows). Done 2026-12-20

- Enemy ability counters that count turns follow seconds instead. The 17 fields are listed in
  `balance.json` (`enemy.turnCounters`): DM-200 vents, Golem teleports, Evil Eye beam, Succubus
  blink, Spinner webs, Elemental, Geomancer, Tengu, DM-300, Dwarf King, Yog and its fists,
  Crystal Spire, Demon Spawner, and Investigating's give-up count. Code: `TurnCounters` and
  `TurnScale`; the local model drafted `TurnScale`.
- Per-turn random rolls keep their rate per second: the chance a wandering enemy notices you,
  and a fleeing enemy escaping. The local model's audit of `Mob.java` found these.
- Goo and the Rotting Fist heal in water per second, not per turn (`enemy.turnHeals`).
- Using an item keeps the hero busy for its original turn cost in seconds, the same rule the
  online version uses. Checked with a potion: 1.02 s.
- Automatic swings count as a hero action for buffs that wait for one, such as Endure's release.
- Boss floors run: the headless loader patch stubs every creature sprite class, so boss code that
  casts to its own sprite works in tests. Players never get this patch.
- Checks:
  - bots of all six classes on all 26 floors, 312/312 over 12 seeds, no stuck creature;
  - the real window: new game, walking, F6.

Not done or not checked:
- Enemy item use: off by default per the plan, and not built. The original's enemies do not use
  items, so "off" is the current behaviour.
- Bosses are checked for errors and stuck turns, not yet tuned or played by hand.
- Live combat has not been watched in the window; it is covered by the headless checks.

## Phase 3: controller (Release 2)

Done when a full run needs no mouse in all three modes. Checked in the window: a
turn-based pad-only run from title to combat, real time with the stick click
switching Auto and Manual, and every menu and window navigated by pad.

- `MenuNav` frames the buttons of Title, HeroSelect and Start; `WindowNav` frames the
  buttons inside an open window and takes input first while one is open, because the
  original's key signal dispatches the most recently added listener first.
  `HighlightNav` steps the frame, wraps at the edges, and breaks ties by order.
- `NavFrame` draws the highlight as four colour blocks in one child group added once, so
  windows opened later draw over it. It hides while a window is open and comes back on
  the next directional press, so nothing peeks over an open window.
- Pad layout per the plan: left stick walks in every mode; D-pad for ability, loot,
  resume and cycle; bumpers jump between enemies while aiming and cycle targets in real
  time; left bumper held plus A/B/X/Y uses hotbar slots 1 to 4.
- Right stick click switches Auto and Manual in real time; turn-based keeps the
  original's click at the cursor. The original turns stick click into a tap at the
  controller pointer and hides the key event, so `KeyEventMixin` takes it out of the
  queue in real time; with real time off nothing changes.
- The mode badge (`AttackModeButton`) follows the setting from every change path:
  click, F6 and the pad.
- Settings rows for stick dead zone and vibration. The dead zone is an option slider,
  which is not a button, so it stays mouse-only; a documented limitation.
- Dev key mapping behind `SPDCOOP_KEYS_AS_PAD=1`: I/J/K/L d-pad, U A, O B, 7/8/9/0
  X/Y/L1/R1, P right stick click, W/A/S/D left stick.
- Checks: headless gate and repo rules; window runs of turn-based title-to-combat,
  real time entry, the stick click both ways with no stray click, and menus and
  windows framed and clean.

Not done or not checked:
- The gamepad tab in Settings shows, but its rows were not exercised by hand.
- Option sliders stay mouse-only, so the dead zone row needs a mouse or a keyboard.

## Quality of life, from play testing

- Every hero is unlocked, and there is no tutorial mode: the first doors of floors 1 and 2 are never
  hidden and the guidebook is optional. The arrow on the hero screen goes back, like Esc. (`base/`)
- Walking over items picks them up, and picking up takes no time. A search no longer holds the hero up.
- Auto only keeps hitting the enemy the player struck first. Moving away ends the fight.
- A sneak attack stays possible until the hero or the enemy moves, or the hero strikes (`Ambush`).
- Hunger counts the turns the hero's actions would take, not seconds. Standing still is free, so
  healing by waiting is free too.
- In a fight a step takes as long as an attack, for the hero and everything they see or are chased by, and waits for the
  last swing. A turn then lasts 0.75 s (`hero.combatTurn`), effects included. A fight means that an enemy
  is in the hero's line of sight, asleep or not, or after them from anywhere (`Pace`, `PaceCheck`). A red border blinks twice as it begins (`CombatBorder`); in a network game the
  host tells each window through the status byte. The border has not been seen in a window.
- Time holds while the hero's own shot is in the air, so an enemy that takes a step cannot make it miss,
  and a click on the cell an enemy just left means the enemy (`Shots`, `ShotCheck`).
- In a fight a white circle over the hero's head shows the beat (`TurnCircle`), theirs and the enemies'
  alike, and goes on while they stand still. In a network game the host tells each window when an enemy's turn
  begins. The counter and spinner in the corner are hidden in real time. The walking animation ends
  with the step, not the turn.
- In a fight everyone on a floor shares one beat (`Beat`, `Beats`): turns begin and end together, and a
  click between two beats waits for the next, at most 0.75 s. Up to a quarter of a turn late still counts
  as on the beat. Quick creatures act on halves of it, and odd speeds,
  such as a weapon that is too heavy, skip a beat now and then to keep their average. Items work at once, and their turn ends on a beat.
- Every difficulty has the combat pace. Easy had none until 2027-01-02.
- Stepping on the stairs down takes the hero down, also with enemies in sight (`Stairs`, `QolCheck`). The original wants a
  second click then. The stairs up do the same.
- Each quickslot shows its key in the lower left corner. Not seen in a window yet.
- Quickslot keys pressed while the hero is busy are used as soon as the hero is free (`QuickKeys`).
  The original ignores them. None of these four has been seen in a window. Rules: `TurnCheck`.
- Checks: `QolCheck`. The hero screen's arrow and the first-run menus are not covered headless.

## Controllers through SDL 3

- `SdlPads` reads every controller with SDL 3 (`Sdl3`, through JNA) each frame. Known gamepads report by the
  place of a button, any other joystick by number. The one used last counts. The build takes SDL from
  LWJGL's published packages and puts it in the controller mod; nothing of it is in the repo. Where SDL
  cannot start (macOS for now) the game's own library feeds the same button map.
- `PadMap` holds up to two inputs for each `PadAction`. The player changes it in Settings, Input,
  "Controller buttons" (`WndPadButtons`). Taking a button that is in use trades places. It is saved with
  the game's settings at once, one map for gamepads and one for each other model.
- `PadDriver` decides what an action does: the quickslot buttons put the cursor on a slot, Select uses it, and
  a second Select fires at the picked, last or nearest enemy. The triggers change bags, and go from enemy
  to enemy in the dungeon. In menus and windows moving goes from button to button.
- Button pictures (`GlyphArt`) are drawn from the kind of controller, which `PadNames.detect` takes from SDL's type,
  the maker and the name. A pretend Xbox controller that repeats a real one gives way to it. The player can
  choose another look. The second Steam Controller, the Steam Deck and the Horipad for Steam have a look of their
  own (L1, L4, View, Menu); the first Steam Controller looks like an Xbox 360 one. GameCube pads have A X B Y.
  A controller SDL doesn't know has numbers until the player says what it looks like; then the letters follow
  the same guess as its first button map. The inventory button shows its own (`PadHints`), and tooltips name the player's own buttons.
- This replaces the fixed layout of phase 3, with its hotbar chord on the left bumper.
- Dev keys changed: see `PadKeysMixin`.
- Checked without a window: the SDL layer against a stand-in library with four devices, and the driver on
  the game's own quickslots, bag, inventory and windows. Checked by hand with the real SDL 3.4.14: made-up Xbox, Switch,
  GameCube and Steam controllers, and a real second Steam Controller being found. Not checked: pressing the buttons
  of a real controller. On that Steam Controller look at View and Menu first: SDL's driver names them the other way round.

## Phase 4: first connection. Done 2026-12-22

- One player hosts from the title screen's Multiplayer button, another joins by address, and both
  fight on one floor. The design is in `06-multiplayer.md`; what is missing is in `STATUS.md`.
- Checks:
  - two socket clients against a real server: refused, join, walk, nonsense, fight in different
    modes, death, leaving, silence. Each client's picture must equal the server's floor;
  - two real windows, by `tools/two-windows.ps1`: host, join, walk, fight, different attack modes,
    resize, leave by the menu, the host closing, no host at the address;
  - save files, journal and badges compared before and after: unchanged;
  - the packaged download starts, and its own Java runs the server;
  - the Multiplayer button and window by pad input; typing text still needs a keyboard;
  - one hero dying in a real window while the floor runs on.

Not checked: two computers, the firewall prompt.

### Things learned

- The real windows found four bugs the headless checks had passed: clashing creature ids, two
  heroes on one cell, another player's items in the quickslots, and the journal overwritten.
  The first three now have a headless check that fails on the old code.
- A floor has one array for what "the hero" sees, and every hero adopts it on their turn. A room now
  swaps in each hero's own (`ownEyes` check); before, whoever looked last decided what all could see.
- Comparing a client with the server straight after a beat is a race on a busy computer. The check
  reads on for up to a second without stepping the server, so a lost change still fails it.

## Phase 5, step 4: the floor changes for everyone. Done 2026-12-22

- Doors, grass, traps, plants, gas, fire, decoration and boss locks reach every window (`Floor`, written
  and read by `FloorNews`). So do a creature's effects, armour and mood (`Delta` kind 7), the text above
  it, its own animations, sounds and warnings.
- Checks: `FloorCheck` compares each client's whole floor and creatures with the host's after a door, a
  trap, a plant, a drop, a lock, a fire, a late arrival, a disguise, paralysis and Goo pumping up. In two
  real windows: a click through a door and back, a throw, a zap.
- Not seen in a window: traps, plants, fire, bosses, and bolts in flight (the pictures came too late).

### Things learned

- An attack that lands when its animation ends never landed on the host, which animates nothing: Goo's
  big hit, the Evil Eye's beam, DM-300's rocks; a DM-100 paused 3 s after each bolt. `Stage` now ends them, and
  `RealTime.abandoned` names any creature left waiting; the soaks expect none.
- The other way round, a window that shows such an animation must not run the attack too
  (`AttackEndsMixin` and the ones like it).
- Clicking the floor did nothing in a network game until the first throw: the game starts listening at
  the hero's first turn, which a window that runs no turns never has. Earlier window checks used keys.
- What an answer to a question caused was cleared before it was sent. Events now last until reported.

## Phase 5, step 5: stairs and many floors. Done 2026-12-22

- One run, many floors. A hero leaves alone, by stairs, chasm, beacon, scroll or quest: the original ends
  them all in `Game.switchScene(InterlevelScene.class)`, so the host catches that one call (`Trip`).
- Allies go with the hero they are nearest to, and the rose's ghost with whoever carries the rose.
- A floor nobody is on stays in memory and is not stepped. When the last player leaves the game, all floors
  close and the next player starts the same dungeon from the top.
- Someone who comes to a boss floor after the fight has locked it arrives beside the others.
- Monsters now come back over time on the host as in solo play. It never did that before.
- Chat and the list of players cover every floor.
- Checks: `StairsCheck` (`-Ponly=stairs`), which ends with an arrival on all 33 floors, quest areas included.
  In two real windows: down, up, and a jump into a chasm.
- Not seen in a window: allies on the stairs, boss floors, quest areas. New monsters keep their distance
  from the first hero on a floor only, so one may appear near another player.

### Things learned

- `Actor.remove` ends every effect a creature has. A hero who only changes floors needs `Globals.take`.
- Setting every cell of a map again is not harmless: the edge of the map lost its solid flag in the
  window. `FloorNews.read` skips cells that already match.
- A click can be on its way while the host moves the hero. The host ignores clicks until the window says
  it shows the new floor (`Order` 5).
- A window swaps floors between two dungeon screens (`beforeCreate`), as the old one holds the old hero.
- The random item check had two rare false alarms: a curse that turns the hero to stone for 100 s, and one
  that opens the floor under them. Repeating that spell 900 times also showed a curse that closes the
  whole game as a joke; on the host it now closes only its window (`CurseJokeMixin`).
- The game's window over a chasm takes no answer until it has been drawn for 0.2 s. The host draws nothing.

## Phase 5, step 6: falling, getting up and coming back. Done 2026-12-22

- A fallen hero gets up at the stairs, or where they lie with a friend's help. Players who leave get their
  hero back by name. The run is saved, and the host can continue it. Rules: `docs/06-multiplayer.md`.
- The host catches the original's `Hero.die` (`HeroFallsMixin`), so no run ends or is ranked there.
- Checks: `FallCheck` (`-Ponly=fall`), 18 of its own. Eight deliberate breaks were tried; the one it missed
  got a check. In two real windows: falling, the countdown, a friend helping, the return with a backpack,
  closing the host, and Continue with both heroes back.
- Not seen in a window: the ankh, picking the backpack up, a lost run, falling on a boss floor.

### Things learned

- The window ended effects before it knew how many still hide a creature, so whoever had been invisible
  stayed faded. The game asks for that count while an effect ends; `Carried` now sets it first.
- `HeroSprite.updateArmor` asks `Dungeon.hero` whether to stand or lie, and for the armour. Other players'
  sprites followed the window's own hero, until a fallen player saw a living friend as a skull.
- The game's own save code needs a hero with talents set up, even for the parts all floors share.
- Getting up runs the original's `resurrect`, which also hides the hero for 3 turns.

## Merged with main, and reviving as in pull request 4. Done 2026-12-22

- The co-op run and `main` (one beat in fights, turn circle, controllers) are one again. Both had given delta
  kind 6 a meaning: the enemy's turn keeps it, items on a cell are 7 and a changed creature is 8. Protocol 4.
- Helping someone up now follows Aiden's rules instead of standing beside them for 3 seconds. A fallen hero
  waits while a friend is on the floor; the countdown to the stairs starts when none is.
- Hunger and the effects that outlast death stay with a fallen hero. Before, falling ended them all.
- Checks: `FallCheck`, now 20 of its own, with six deliberate breaks. In two real windows: a fight with the
  turn circle, leaving it by another floor, "Clear the room first", and being helped up on the stairs.

## Fixes after the first evening of play. Done 2026-12-22

- The window closed when fire made another hero glow: `Carried.merge` had taken the window's own hero away
  while that hero's effects were attached. `FloorCheck` now puts every effect of the game on another hero.
  A message that fails is now reported and skipped; only 20 in a row end the game.
- Fire and gas that start after the dungeon screen was made now get something that draws them.
- Heroes and enemies stand still again after a walk, and a held key asks for one step at a time (`StepHold`).
- Menus: one press went two ways, since the game's code for the D-pad also means "next tab". Our codes are now
  our own. Right and left stay in their row, and sliders, lists, key bindings and the wheel can be used.
- New buttons for searching, talents and quick items. Dead zone 0.35, and a stick that springs back is ignored.
- A monster that dies in a network game takes its health bar with it.
- With a controller the inventory stays in use after an item was used. Aiming an item still leaves it. An item's
  window starts on what the item is for, never on Drop.
- Checked in two real windows. Not checked: the feel on a real controller. Typing a name, password or address
  still needs a keyboard.

## Fixes from the second evening of play. Done 2026-12-22

- Searching lights the cells blue in every window. The host gathers one search into a single message, and a
  window shows a friend's search only as far as its own hero sees (`Pose` "checked cells", `NetCheck`).
- A cloak that runs out fades for good in a network game. A hero who arrives hidden stays faded, and one whose
  cloak ends is shown again (`Carried.seen`); before, the invisibility stayed on past the cloak.
- The inventory and hotbar keep their colour while walking. In a network game the hero's `ready` flips every
  turn and both panes greyed every slot on each flip (`SteadyBarMixin`). A probe on `ItemSlot.enable` counted
  the greys: walking used to grey 82 slots, now 28, the same as standing still.
- The attack-mode button sits below the menu row and the enemy count, at the right end where the menu pane is.
  It used to cover what was under the top-right menu. Checked at full and small interface sizes.
- Paralysis out of a fight is quick: while every hero on the floor can only wait, the clock runs a quarter of a
  second a turn, and with friends about who can act, what holds a hero hurries (`Pace`). Ten turns take about
  2.5 s alone or beside a friend, 7.5 s with an enemy in sight (`PaceCheck`, `FallCheck`). Not a multiplayer
  bug: out of a fight the host's clock is a second a turn, as in solo. Two host bugs were behind the rest: an
  effect put back after a fall kept its old clock and slept twice as long (`CharMixin`), and the clock's own
  handler crashed when the game removed an effect that was not there.
- Gear worn again brings its effects back, so a wand charges again after a fall or a pick-up without a manual
  re-equip (`Carried`).
- Checks: the nine headless parts, unit tests and repo rules; two real windows for the search marks, the cloak,
  the button and the flicker probe. Not checked: how the steady bar feels by hand.

## The enemy count below the button, and gear after a friend's help. Done 2026-12-22

- The switch-enemy count now sits below the attack-mode button instead of on top of it. `MenuPaneMixin`
  redirects the `setPos` the game makes in `MenuPane.layout`, dropping the tag by the button's height. The
  stack is menu row, then the button, then the count. The tag only draws while an enemy is in the hero's
  sight, and four window runs never caught one in sight, so the new spot is proven from the layout
  constants and the clean window logs, not by eye.
- Server-side re-equip audited along every path that gives gear back: stairs, ankh, easy, a friend's help,
  picking the pack up, rejoining, travel, save and resume. `FallCheck` gains a phase for a friend's help:
  after being raised, the kept staff charges its wand, a loose wand charges, everything is back in hand,
  and the client's picture of the floor agrees. No defect found; the audit also ruled out two suspected
  edges (an orphan pack husk across floors, and easy mode keeping the lost-inventory effect by design).

## An ankh on a sealed boss floor. Done 2026-12-22

- A play-test report: an ankh used in the second boss fight broke the fight, with no progression after.
  The cause: a boss phase rebuilds the floor (walls round the arena, doors changing), and a hero lying there
  at the time ends up inside a rock cell. The body does not move while the ankh window is open (`rest` is
  skipped for the dying), so getting up placed the hero where they fell — which was now rock. They could
  neither move nor go on. `Room.freeCell` never returns an impassable cell now: it takes the nearest free
  floor, or the straight-line nearest when no way out leads from the rock. All three callers are covered —
  arriving, getting up, and being helped up.
- `FallCheck` gains the phase: a hero falls with an ankh on a sealed floor, the floor rebuilds around the
  body, the window is answered, and the hero must stand up on open floor with the gear and the client's map
  intact. The phase was confirmed to fail against the old `freeCell` (the hero stands in the rock) and to
  pass against the new one. The fall part is now 23 checks, 220 across the nine parts.
- From the same report, the boss room's door was fixed in the next section; the offering-flames reward
  vanishing in multiplayer is fixed in the section after that.

## The boss door waits for the last hero. Done 2026-12-22

- The report: entering the second boss room, the door locked too fast for another player to enter. The
  Tengu's floor seals the moment the first hero steps past the door's row, whatever friends are still
  walking up the hallway behind them. `TenguDoorMixin` now holds that seal: while any other living hero of
  the floor stands outside the door's row, the fight's start is postponed; the trigger runs on every step,
  so the seal goes through on the second hero's next step and nobody waits on a move. A hero nobody knows,
  one already down, or one on another floor never holds it, and a solo fight is untouched -- the hook is
  null outside a hosted game, so the vanilla behaviour stands.
- `GameServer` owns the question (`allInside`): every other hero in the same lobby slot, still alive and
  not down, must be past the door's row. `Stage.allInside` carries it to the mixin alongside the other
  host hooks, and is nulled again when the server closes.
- `FallCheck` gains the phase: two heroes walk to the boss floor, the first steps inside and the floor must
  stay open and unsealed, the second steps inside and only then does it seal and the Tengu arrive; the fight
  is taken apart again before a beat lets it act, and the heroes go home. The fall part is now 24 checks,
  221 across the nine parts, and the unit tests and repo rules are green.
- Not checked in two windows: reaching the second boss by hand takes a full run, and the headless phase
  covers the exact hold-then-seal behaviour. Two items came out of this floor: a hero standing below the
  arena when its walls go up ends up inside the rock until the fight is won (pre-existing, unrelated to
  the door, still open), and the offering-flames reward, fixed in the section below.

## The offering-flames reward in multiplayer. Done 2026-12-22

- The chain itself survived multiplayer: the window, the choices and the bag all synced. The loss was the
  fork's own design -- one reward per quest, held in global statics (`Quest.type`, the wand pair). The
  first hero to claim destroyed the Wandmaker and completed the quest, so the second hero's claim found
  nothing, and only one Embers ever dropped from the elemental.
- This play-test report supersedes the "keep quest rewards" default of 01-gameplay.md section 3 for the
  Wandmaker quest: in a hosted run every hero of the party gets their own reward, and solo play is
  untouched. `MoreEmbersMixin` drops one extra Embers for every hero past the first when an offering
  elemental falls; friendly elementals share the class and are left alone. `WandmakerRewardMixin` takes
  the claim over -- each hero's window closes and `QuestRewards.serve` hands that hero their own wand,
  takes their offering, and sees the Wandmaker off only once both wands are gone or every hero has one.
  A window left open from before the last hand-out holds a stale wand reference, and pressing it does
  nothing, so no wand is given away twice. A party of one behaves exactly as the fork had it: the first
  claim completes the quest.
- Score and the other quests: the vanilla score handling stands (the elemental's 2000 points and
  `Quest.complete`'s own). The Ghost and Imp quests share the one-reward-per-party shape and are not
  touched here; the report was about the offering flames.
- Claim state lives in memory only: a save taken between two claims and resumed would forget who has
  claimed, so a hero could take a second wand and the Wandmaker's farewell could play twice. Left as a
  known gap.
- `ChoiceCheck` gains the phase: two heroes, one elemental falls and leaves two embers; the Wandmaker
  waits with two wands; Bob takes the first through his own window while Ann's stays open; Ann's stale
  press does nothing and keeps her ember; a fresh window offers the last wand, taking it spends her
  ember and the Wandmaker leaves. The choices part is now 12 checks, 223 across the nine parts, and the
  unit tests and repo rules are green.

## A button to swap to a quickslot from the inventory. Done 2026-12-22

- The report: alongside easy swap and unequipping, a button to swap to quick access slots in the
  inventory, with on-screen glyphs in the inventory. The game has half of this already -- a long
  press on an inventory slot puts its item to a quickslot -- but that gesture is not wired to the
  controller, and nothing anywhere unequips. The new button is the controller's version of both:
  one press, doing what the cursor is on.
- `PadAction.QUICKSWAP` ("Swap to quickslot", buttons page) presses in the open inventory pane: on
  an equipped item it unequips through the game's own path -- a cursed item gets the game's own
  warning -- and on anything else in the bag it goes to the first free quickslot, replacing the
  first when all are full, the game's own `QuickSlotButton.set`, behind the same guard the game's
  long press uses: an item with no default action stays put. Window-mode inventory (interface size
  below two) is untouched, as the rest of the pad inventory path leaves it.
- The default is b18, "R paddle 2" on the Xbox looks and "R5" on the Steam one -- the one free
  suitable input on a known gamepad: Guide and the system button are unusable, and b16, b17 and b19
  are taken. An unknown controller starts empty, like Quick items, until the player maps it in
  "Controller buttons". Being an inventory-page action it shares its input with the enemy-target
  buttons, so one button can do both -- the bag page and the fight are never up at once.
- `PadHints` draws the glyph over the slot the cursor is on in the open pane, in the same corner as
  the toolbar glyph, and hides it when the pane is closed or the cursor is off an item.
- Multiplayer caveat: `Dungeon.quickslot` is one bar for the whole party, so an assignment overwrites
  the shared slot a friend may be using. Left as is; a per-hero bar would be a protocol change.
- `PadMapTest` locks it in: b18 by default on a known pad, empty on an unknown one, sharing with the
  enemy buttons, and an older map without the action takes b18 only if the player has not given it
  away. The nine headless parts stay green (223 checks), and the unit tests and repo rules pass.
- Not checked on a real controller, as with the rest of the pad driving. The two-window script sends
  only keys and mouse, and the driver and hints do nothing without an active gamepad, so a window
  run would prove only that keyboard and mouse play is untouched.

## A row of controller buttons along the bottom. Done 2026-12-22

- `GlyphStrip` shows the controller's buttons and what they do right now, in a row of its own at the
  bottom of the dungeon: "Interact", "Approach" or "Attack" for Select, by what it would do; other rows
  while aiming, in the inventory, in a window and on the wheel. What does not fit is left out from the end.
- On by default, from the first use of a controller; "Button hints" in Settings, Input tab, turns it off.
  With only a keyboard and mouse nothing changes. Touching the mouse later does not take the row away.
- The toolbar, the inventory and the status pane at the bottom move up by the height of the row. The
  pane's level number stayed behind at first: the game only places it when the level changes, so
  the pane is made to write it again.
- What each place shows is in `PadTips` and unit-tested, also that no button is ever listed twice.
- Seen in a window with `SPDCOOP_KEYS_AS_PAD=1`, which turns keys into a controller. The earlier
  note that the two-window script cannot show controller features was wrong. No real controller yet.

## Cooldowns look like the experience bar. Done 2026-12-22

- `PaneBar` draws a small bar from the picture of the game's status pane, frame and all. The weapon
  cooldown now hangs under the attack-mode button as one, and the turns of a fight fill one over the
  hero's head. "Turns as a circle" in Settings, Input tab, brings the old circle back. (The circle is the default again since the batch at the end.)
- The button with its bar is 17 high instead of 12, and the enemy count under it moves down with it.
- Watched in two windows with rats put next to the heroes by a throw-away mod outside the repo. The
  enemy count below the button, never caught in a picture before, is there and overlaps nothing.

## One button to heal. Done 2026-12-22

- V on the keyboard, and the left trigger on a controller, use the item that heals the hero best: the
  smallest that makes up for everything missing, or else the largest there is. The key is in the game's own
  list of keys as "Use a healing item" and can be changed there; the button is in "Controller buttons".
- It counts the waterskin, healing potions, honeyed healing, phantom meat, and the aquatic elixir
  while standing in water. An unidentified potion is never touched, since choosing it would give it away.
- Nothing is wasted: only water is used for less than a quarter of the hero's health, a second potion
  waits while the first still works, and with the challenge that turns healing into poison, potions are left out.
- Pressed while the hero is busy it waits its turn, like the quickslot keys. In a network game the choice is
  made in the player's window and sent as an ordinary item use, so the protocol is the same.
- The left trigger used to pick the previous enemy. No button on a common controller was free; the right
  trigger still goes round all enemies, and "Previous enemy" now starts on the lower right paddle. Buttons
  the player has already changed and saved stay as they are.
- Solo part of the headless checks: 6 more, 65 there now. The key was tried in a network game window.

## A chasm only asks when the player means it. Done 2026-12-22

- Walking into a chasm used to open "Do you really want to jump?" at the first step. Now the hero just
  stops at the edge. The question comes when the player keeps walking at it for half a second, or tries
  three times. After an answer it takes the same again. Turn-based play is as it was.
- `EdgeGate` counts the tries, for each hero, on the host's clock. Steps less than a quarter of a second
  apart are one try, so a tap never counts double.
- Stairs part: two more checks, one step asks nothing and holding on asks after about half a second.

## Everyone's turns, side by side. Done 2026-12-22

- In a fight on Normal, `TurnTrack` under the enemy count shows a row for the player, then friends, then the
  closest enemies in sight, six at most. Turns run from right to left through a line that stands for
  now: over ones fade out behind it, the ones to come wait, faded, ahead. Quick enemies show short turns.
- Someone who lets a beat pass is shown with a faint one, so it is plain that enemies go on without them.
- What comes next is a guess: turns as long as the last one. `TurnLog` keeps the turns and is unit-tested.
- A window in a network game only knew the turns of the enemy its hero faces. The host now tells of every
  turn in a fight, two bytes each: `Delta` kind 9, protocol 5. Enemies out of sight are never drawn.
- Net part: one more check, that both players hear of the same turns, 25 there now. Watched in two
  windows.

## Portraits of the other players. Done 2026-12-22

- `PartyPortraits`, top left (under the player's own pane where that is at the top): for each friend their
  face in the armour they wear, a health and an experience bar in the style of the game's pane, and
  their name, with the floor if it is another one. A gold compass needle goes round the face and points at
  them, or at the stairs towards their floor once those have been seen. Whoever has fallen is a skull.
- `Party` now carries class, armour, level and experience, and goes out whenever something in it
  changes, five times a second at most, instead of only when players come, go, fall or change floors. That
  covers every floor, which experience in `KIND_CHANGED`, as planned at first, would not have.
- Net part: one more check, friends hear of each other's health and experience, 26 there now.

## Watching a friend. Done 2026-12-22

- A fallen player is shown a friend on the same floor after a second and a half, through that friend's
  eyes and with the camera on them. This was the last thing missing for the fallen. The bar above the
  middle says whose view it is; its arrows go to the next friend, and so do left and right on the
  keyboard or controller while the hero is down. The cross goes back.
- Standing players can watch too, by clicking a portrait. Walking, or clicking the floor, comes back first and
  moves the hero only the next time. A question that opens also ends it. The hero stands still
  meanwhile, and the game goes on around them.
- When the friend falls, leaves or takes the stairs, the next one is shown. A friend on another
  floor cannot be watched: a window only has the floor its own hero is on.
- The watcher sees and remembers what the friend sees; the host is not involved. `WatchList` is
  unit-tested, the rest was tried in two windows.

## A wheel for the quickslots. Done 2026-12-22

- "Item wheel, no bar" in the Input settings, off by default, replaces the row of quickslots with one button that
  shows the six items in a small ring. A click on it or T opens the wheel. Holding T, pointing with the mouse and
  letting go uses the item; right click puts another one in its place. It also names the charges
  and how many are left, which the bar is no longer there to show.
- The slots are still there below the screen, so 1 to 6, aiming and a press while the hero is busy
  work as before. On a controller the wheel opens the way it did.
- Tried in two windows with the keyboard standing in for a controller: aiming and throwing a knife, filling an empty
  slot, and the settings page, whose rows "Button hints" and "Turns as a circle" are now seen as well.
  Pointing with a real mouse is not tried: the script cannot move one inside the wheel.

## Brewing, and winning together. Done 2026-12-22

- The alchemy pot and the Alchemist's Toolkit work in multiplayer. The original opens a screen of its own, which would
  take the player out of a dungeon that goes on without them; here it is a window at the host, like the
  others: put things in, see what can be made and what it costs, turn things into energy. Nothing
  leaves the pack before the brewing, so walking off loses nothing. Choosing a trinket works as well.
- Picking up the Amulet asks what the original asks, and says that ending the game there ends it for
  everyone. So does carrying it out of the first floor. Everybody then sees who won, with whom,
  the dungeon stands still for 30 seconds and the next run starts (`Ended`, 0x8F). The saved run is
  deleted, as after a defeat. Rankings and badges are a player's own and stay as they were.
- A player on a new floor is told whether the Amulet has been taken, as the way is up from then on.
- Found on the way: with the inventory at the bottom of the screen, a request for an item pulled the mouse pointer over
  to it, even with no controller in use. It leaves the mouse alone now.
- Checks: `end`, a new part with ten of them. The pot, the Amulet's question and the victory were seen in two windows.
  The way up through a whole dungeon with the Amulet is not played.

## A hero belongs to a player. Done 2026-12-22

- Each installation makes up a secret once and sends it when joining. The first to join under a name owns that
  hero; anybody else who tries the name is told that it belongs to another player, also while its
  player is away and after the run was saved and loaded. A run saved before this belongs to whoever joins first.
- The host keeps only a fingerprint of the secret (SHA-256). What this does not protect against is in
  `docs/06-multiplayer.md`.
- A player who loses their settings, or moves to another computer, has lost the name in runs that are under way.
- Checks: `fall` +2.

## No more than a player could mean. Done 2026-12-22

- Reach, timing and ownership were already checked where an order is carried out. What was missing is how much one
  player may ask for: orders above 60 a second (200 at once) and chat above a line every two seconds
  (five at once) are dropped, and the writer is told. Only 500 messages between two steps end the
  connection. That limit was 64, which a network that stutters could reach by itself.
- Five wrong passwords from one address have to wait a minute. A connection that says nothing no longer keeps the
  next one waiting, and one message from a player may have 8 KB.
- Checks: `net` +5 (a flood of orders and of chat, a silent connection, a message too long, guessing), `Allowance` is
  unit-tested.

## A list of games. Done 2026-12-22

- "List games" in the Multiplayer window asks the address which games may be seen there, shows how many play and
  which want a password, and joins the one that is clicked. Every game is a server on a port of its own;
  the one that is asked also asks the others beside it (`Look` 0x0D, `Games` 0x90).
- A hosted game is private unless "Players" says "any computer, listed". A private one is joined by its address, as before.
- This lists what runs on one computer. There is no central list, and no matchmaking. The public dungeon of the
  other fork, whose items and bosses come back, is not built either: it is a rule of its own.
- Checks: `net` +2; the list and the password question were seen in a window, against two servers on this computer.

## A lobby and a chat. Done 2026-12-22

- Whoever joins a game that somebody is in comes to a lobby first: who plays, as what and on which floor, who
  else is waiting, and a field to write to all of them. "Enter the dungeon" goes down. With nobody else there the
  lobby is skipped. A place in the lobby counts as one of the five, and the name is taken from then on
  (`Order` 6, and a `Party` before `Welcome`).
- While playing, Y or the scroll below the portraits opens the chat, with what was written since the player
  joined. Enter sends, Enter in an empty field or Escape closes. The key can be changed in the game's own list.
- Writing needs a keyboard. A controller can open the chat and close it, but has nothing to write with.
- Checks: `net` +3; lobby and chat were seen in two windows, with lines going both ways.

## A server of its own. Done 2026-12-22

- `gradlew distWindowsServer` builds a download that runs games with nobody playing on that computer. `server.txt`,
  which the first start makes, has the game's place, whether other computers may join, the number of games and the port,
  and for all or for one of them name, password, difficulty and number of players. Mistakes in it are named.
- Each game is a process of its own, since the rules can hold only one run at a time, on the next port. `Dedicated` in
  the loader starts them, passes on what is typed and shows what they say; the rest is in `logs/`.
- Commands: `list`, `say`, `kick`, `ban`, `unban`, `release` (gives a hero to a player who has lost their secret), `save`,
  `stop`. A ban knows a player by address or by secret, and holds for all games of the server.
- Every game saves each minute, and once more when it ends, now also when its process is asked to end.
- Checks: `console`, a new part with seven of its own; the settings are unit-tested; `tools/try-server.ps1` starts the
  packaged server with two games and types at it. Not tried: the question for the game's folder on the first
  start, closing its window instead of typing `stop`, and players from another computer.

## Better soundtrack. Built 2026-12-22

- "Better soundtrack" in the settings Audio tab, off by default, in solo and network games. The original music is untouched:
  its player is kept disabled while ours is on, and still notes what it would play, so switching back works at any time.
- Menu: its own ambience and button sound. Dungeon: the silent ambience never stops; alone for 10 to 20 s, then with one of
  21 overlays, all heard before any repeats. The broken piano plays on entering the dungeon and on every way down, in the
  place of the game's own sound for it. Finding a hidden door or trap has a sound of its own as well.
- Boss floors: the build-up until the boss is in sight, 3 s fade, boss music, 3 s fade at its death, then as elsewhere.
- The recordings are levelled to one loudest moment (-18 LUFS momentary, peaks under -6 dB); `keep_lower` is 11 dB
  below, and the 15 clips from `bass_sounds` to `napkins` are 12 dB below.
- `repoRules` lets `.ogg` files into the soundtrack's own folder only, and still compares them with the game's.
- Checks: `ScoreTest`, `RepoRulesTest`. Not tried: hearing any of it in the game.

## Shared experience. Done 2026-12-22

- In a run with others, an enemy slain on a shared floor pays its killer its whole experience, as in solo play, and
  half of it, rounded up, to each other living hero of the floor. Only the experience is shared: what the kill itself
  feeds — a monk's energy, the vault's rings — stays with the killer, a hero who has fallen earns nothing, and the
  others' bars move while the kill's experience popup shows only to the killer.
- `SharedXpMixin` in the server notes the very number the game pays the killer, ascension included, and then pays each
  other hero through `Stage.turn`, so the rules point at the hero being paid. At first it worked the number out again
  after the payment, and a kill that raised the killer past the enemy's last worthwhile level shared nothing. `Room.withGlobals` installs the floor's heroes as `Stage.party`; in solo play it stays null and
  nothing changes.
- Experience now travels in every change the server notices: the broadcast signature carries a hero's experience, so
  a partial gain reaches the other players' copies of the hero and anyone watching, not only a level-up. Experience
  already rides the hero bundle to its player, and the party rows carry it.
- Checks: `net`, three of its own — a kill shared with the round-up proven (a nine pays its neighbour five), a
  fallen hero left out of the next one, and a kill that raises the killer's level; the eleven parts stay green, and `gradlew test repoRules`.

## The party's share of the drop. Done 2026-12-22

- In a run with others, the potions and scrolls an enemy drops come in greater number: half a copy more for each
  living hero beyond the first, counted to five heroes at most - each whole copy sure, each half a chance. Gear,
  food and gold do not scale, and neither does the chance of the drop itself; the enemy still drops, or does not,
  as it always would. With one hero living, as in solo play, nothing changes.
- `PartyLootMixin` redirects the game's own call to `createLoot` in `rollToDropLoot`: the enemy's drop is made by
  the enemy's own rules and comes back as it was, and the extra copies are rolled and dropped on the same cell,
  where the game drops its own. Only this roll is touched; what a ring adds on top stays as it is.
- Checks: `net`, four of its own — with one hero living a slain enemy drops what it always would; with three
  living the same enemy drops twice over; gear from a slain enemy is never doubled; and joiners who leave take
  their heroes along. The net part is now forty-four. The eleven parts stay green, and `gradlew test repoRules`.

## Fights: sizes, circle, damage and the latest click. Built 2026-12-22

- Creatures and heroes shrank when a fight began: the turn bars' little pictures are copies of the sprites, and a copy in this
  game shares its size with the original. They have a size of their own now. Easy has no turn bars, so it never happened there.
- The white circle over the hero's head is back as the default; the bar stays behind "Turns as a circle".
- "Turn bars and damage" in Settings, Input tab, switches the bars in the corner. A turn that hurt somebody has the damage on
  it: strikes, shots, wands and spells, not poison or fire (`Hits`, `TurnLog.damage`). Hosts tell of it with delta kind 10, protocol 6.
- `NextInput`: a click or a movement key during a turn takes the place of whatever the hero was going to do next, instead of
  only stopping it or being lost. Being hit no longer undoes it. Something half done, like opening a chest, ends first. The
  host treats clicks from its players the same way.
- Checks: `rules` +3 (`TurnCheck`), `net` +2, `KeyTapsTest`, `TurnLogTest`, `DeltasTest`. Not seen in a window: any of it.

## The party's share of a new floor. Done 2026-12-22

- The other half of the loot rule: a new floor's potions and scrolls grow with the living heroes of the whole run, to three
  times as many for five. `docs/01-gameplay.md`, "How potions and scrolls scale", has the whole rule with its exceptions.
- `PartyLoot` holds the numbers for floors and for drops. `Room.create` calls it once the game has made the floor, so the
  floor itself is the same for every party size. `Lobby` counts the heroes, with the one on the way.
- Read from the online version's code: a shop's stock counts towards the extras, and chests do not.
- Checks: `rules` +5 (`LootCheck`: 25 floors of one seed for 1, 2, 3, 5 and 7 heroes, where only potions and scrolls may
  differ), `stairs` +1, `fall` +1. Not played by hand.

## Better soundtrack: corrupted ambience, water, grass and drips. Built 2026-12-23

- Half of the time an overlay is one of three corrupted takes: uneven tape, lag, stutters, dropouts, reversed bits, pitch
  drops, a dark echo, and static made of the recording's own samples in the wrong order. They are made ahead of time by
  `soundtrack/recordings/corrupt.py`, all as long as the original. Six slowed, bass-heavy pieces of the boss music are overlays too.
- `Steps`: in water the two cups of ice take turns until the hero is out; the grass recording plays while they pass through
  grass, and stops when a turn goes by without. Both replace the game's own steps there, and go by the sound volume.
- `Drips`: every 5 to 30 s, any five seconds of the dripping water (`Wave` cuts them from a wav), in the dungeon only.
- No piano on a floor where a boss waits. Gone from the overlays: scootching, stomping, bass sounds 5 and the cups of ice.
  Back at the common loudness: bass slide, bass sounds, 7 and 8, napkins. Search noise 3 dB louder.
- Checks: `ScoreTest`, `StepsTest`, `RepoRulesTest`. Not heard in the game yet.

## Better soundtrack: doors, and everybody's steps. Built 2026-12-23

- Doors have a sound for opening, one for shutting and one for being unlocked. Opening a chest and eating have
  their own as well, since the batch after; the piano and the opening door were recorded again.
- `FloorEar` compares the floor with how it was a frame ago: doors, tall grass and plants are heard whoever goes through them,
  hero, creature or another player, if the hero sees it. Windows of a network game need no message for it.
- Short grass is only the game's own step again. `Waders`: water is heard for others while they walk in it, fish left out.
- Bass slide is among the quiet ones. Checks: `StepsTest`. Not heard in the game yet.

## A held key fights on. Built 2026-12-23

- With a movement key held towards an enemy, the hero stopped when it died, even if another took its place: the original gives
  the order for a cell once per press. `HeldWay` lets the key count again when somebody else, or nobody, is in the cell.
- Check: `rules` +1 (`TurnCheck`).

## Better soundtrack: scrolls, equipment and drinks; menu sounds for the pad. Built 2026-12-23

- `Reading`: the scroll is heard first, and the game's own sound for it when that is over. Hosts now send the pose `read`.
- `Worn`: whatever is put on or taken off makes the equipping sound. Drinking has its own as well.
- A button chosen with the pad's frame was clicked without ever going down, which is when most buttons make their sound, in
  either soundtrack. Now it goes down and up first. Sliders click too when they are taken and let go.
- Checks: `ItemSoundsTest`. Not heard in the game yet.

## Better soundtrack: levels. Built 2026-12-23

- Everything in it sounds 15 % quieter, doors and picking up 25 %: `Loudness` is the one place to change that. The files stay as
  they were. Picking up an item has its own recording now, and no longer the equipping one.

## The blacksmith's mine. Built 2026-12-23

- A window in a network game was not told which quest it was, and drew the mine with the tiles of the caves, which have no
  crystals or boulders: they blocked the way and could not be seen. `Saves.floor` carries the quest now.
- The pad's select button did nothing beside gold. It mines gold, crystals and boulders beside the hero now (`Rock`); plain rock is
  still mined by walking into it. A direction that is held goes on through what was mined.
- Gold in the caves outside the mine looks the same and cannot be mined, in the original too. Now the log says so (`Veins`).
- Checks: `QuestCheck` plays the whole quest over the network. Not seen in a window yet.

## Turns left on effects, the alchemy table and the wheel. Built 2026-12-23

- Effects always ran for the right number of turns, but showed it wrongly: parts of a turn, one turn too many at first, numbers that
  stood still while the hero walked or was paralysed, and in network games a clock that ran at one turn a second whatever the floor
  did. `TurnsLeft` rounds a begun turn up and keeps the icons fresh, `Carried` sends the floor's pace, and the window about an effect
  counts while it is open. With friends about, a paralysed hero's effect loses its turns one by one, no longer three at once.
- With a controller the alchemy table starts with the frame on the first ingredient, and left and right reach every column.
- An item used from the quick wheel leaves the cursor on its quickslot, as L1 and R1 do, so Select uses it again.
- Checks: `EffectCheck`, `HighlightNavTest`. A one-off run went through the 105 effects that have an icon and a count, at rest and in a fight. Not seen in a window yet.

## Shots go past the other players. Built 2026-12-23

- `Through`: what a hero, or a ward, throws, shoots or zaps no longer stops at another player on the way to its target. Enemies, allies
  that are not players and walls still stop it. A player who is aimed at is still hit, so things can be thrown to a friend.
- The beam of disintegration, the wand of fireblast and the potion of dragon's breath leave the other players out. Fire can
  still spread to them over grass, and other things with an area, such as bombs and gas, are as they were.
- Being knocked back, the gladiator's leap and the stone of blink never put two heroes on one cell.
- Checks: `ShotCheck` with two heroes and a rat in a line. Not seen in a window yet.

## Sounds for putting things down. Built 2026-12-23

- With the better soundtrack, an item that is dropped is heard as it lands: scrolls, potions and weapons (wands, bows and thrown
  weapons too) have their own sound, the rest a thud. They take the place of the game's landing sound. Thrown items and what enemies
  leave behind sound as before.
- `DropSound` names the kind from `Item.doDrop`; a host passes it on like any sound, so other players in sight hear it. `Drops` times it.
- Later the same day: the metal is an octave lower, played at half speed and so twice as long, and the potion 25 % louder twice over (6.4 dB in all, in the file, which is as loud as a file can be).
- Checks: `ItemSoundsTest`. Not heard in the game yet.

## Sounds for hits, falls, wet feet and pickups. Built 2026-12-24

- All of it with the better soundtrack only. `Blows`: a hit sounds sharp (the game's slash, stab and arrow, and the pickaxe) or blunt
  (the rest, fists and enemies too), and a sneak attack with a dagger, dirk or assassin's blade has its own sound. The game's extra sound for
  a strong hit is left out when a hit comes with it. Spells, wands, blocks and misses sound as before.
- `SoundCue`: names the game does not know, played by the rules right before a sound that needs explaining (dewdrop, key, sneak attack,
  pickaxe, smite, landing after a fall). A host passes them on like `DropSound`.
- Falling: silent on the way down, then the landing. No piano for that floor, and nothing for whoever falls like a feather.
- `Steps`: one wet footstep for each cell of water somebody in sight steps onto. Its peak, as played, is that of the game's own step (-7.1 dB). The cups of ice are gone.
- `Drips` runs twice, the second with the cave dripping, each with its own pauses of 5 to 30 s.
- Dewdrops, keys and dropped seeds have their own sounds. Equipping sounds like picking up an item.
- Checks: `ItemSoundsTest`, `StepsTest`, `ScoreTest`, and a one-off hosted game with two players that listed the sounds each was sent. Not heard in the game yet.

## Blows of the same turn, one after the other. Built 2026-12-24

- With the better soundtrack, in real time: `Exchange` plays the player's own blow first and then each one struck back, 0.15 s apart, or
  closer when many strike. Misses and parries take their turn too. Only the sounds are spaced; damage and animations are as before.
- `SoundCue.strikes` tells whose blow the next sound is. An enemy's blow that comes first waits up to 0.22 s for the player's while they
  are fighting, as a click may still count for that turn; otherwise it is heard at once.
- Checks: `ItemSoundsTest`, and a one-off hosted fight with two rats. Not heard in the game yet.

## Sounds for thrown items and seeds. Built 2026-12-24

- With the better soundtrack, a thrown item that lands as it is sounds as it does when dropped (`DropSound`, from `Item.onThrow` and
  `MissileWeapon.rangedHit`). What breaks, bursts or changes keeps its own sound: potions, honeypots, stones, liquid metal, burning and tipped darts.
- A seed that is thrown or planted and grows has the blooming sound (`SoundCue.BLOOM`). One that cannot grow there lands like a dropped seed.
- The cave drips 30 % quieter again, the older water 25 % louder.
- Checks: `ItemSoundsTest`, and a one-off hosted game that listed the sounds of each throw. Not heard in the game yet.

## Nine more ambience recordings. Built 2026-12-24

- Overlays with the better soundtrack, 31 now: piano, dark bells, pipe organ, flute, same note, weird percussion, Bowser's castle, can't play
  piano, playing with my foot. Whole, not limited or cleaned. They are only ever heard as one of three corrupted takes from
  `corrupt.py` (seeds 501 to 527), so the clean ones are not in the mod (`Clip.neverClean`).
- They were recorded quietly, so all were raised to one loudness, 5 dB below the loud ones and 7 above the quiet ones. That includes
  what `Loudness.USUAL` takes away, so none plays quieter than it was recorded.
- Checks: `ScoreTest`. Not heard in the game yet.

- 2026-12-25: pipe organ, flute, Bowser's castle and weird percussion are gone, 27 overlays are left. The others are as loud as the loud ones now (4.6 dB more,
  same note 3.5 dB).

## Boss rewards for every player. Built 2026-12-25

- In a hosted run a boss leaves its rewards once for each hero of the run, fallen and AFK ones too: the Goo's blobs and the DM-300's shards
  (`MoreBossLootMixin`: the game rolls once, then times the party), the Tengu's masks (`MoreMasksMixin`, while anybody has no subclass) and the
  Dwarf King's crowns (`MoreCrownsMixin`). The key to the stairs stays one. Solo play is untouched.
- 2026-12-26: these replaced the version of branch `brandon`, and its rule `masks` is gone (brandoncamp16). A `server.txt` that still has it works.
- Checks: `ChoiceCheck` +2, played in a hosted game with two heroes. Not played in a real window yet.

## Branch `merging-branches`. Made 2026-12-25

- main, `multiplayer-fixes`, `splitscreen` (which has `tutorial-controls`), `boss-rewards` and `remove-weird-percussion` in one. Not in it: `brandon`, and
  the old `revive` mod, whose place `server/.../Reviving` has taken.
- The one conflict was the list of mixins in `spdcoop-server.mixins.json`; both sides are kept.
- Checks: the unit tests that run without Gradle, and the boss rewards in a hosted game with two heroes. Not built with Gradle or started in a window yet.

## Splitscreen keyboard, black spots, a bar that stayed. Built 2026-12-26

- Any one player can have keyboard and mouse in splitscreen: whoever has no controller, or the first if all have one. Windows still gives the
  keyboard to the first window; `Keyboard` stands before its input and passes keys on to the other window (`KEY` lines), which feeds them to its own
  input. The mouse works in whichever part it is over, as before. Clicking a controller in the Splitscreen window swaps it for keyboard and mouse.
- Whoever has the keyboard also gets player 1's key bindings when their window opens. `LocalPads.escape` replaces asking the keyboard directly.
- Black areas: a window never worked out anew which cells can be seen (`Level.discoverable`) when walls went. `FloorNews` does it now whenever
  terrain changes, for the Tengu's floors, mining, the DM-300 and the gnoll geomancer.
- The geomancer counts as alive in a window even at 0 HP (`inFinalBracket` is not saved), so the bar over the targeted enemy stayed where he
  died. `NetGame.remove` takes the target off it.
- Checks: `SplitTest` +2; `FloorCheck.compare` looks at what can be seen, `BossCheck` opens rock. The Tengu's whole fight with two heroes failed
  this before and passes now. Not tried in real windows: the keyboard, and the bar.

## Size of buttons and text, stronger shopkeepers. Built 2026-12-26

- The game shows its Interface Scale only in a window with room for 3X, so it was missing in half a screen. `UiScale` puts one of ours in its place,
  "UI Scale", always there. The large interface may be scaled as long as 360 x 160 fit (the game asks for 360 x 200), so half of
  1920 x 1080 has 2X and 3X. With room for one size only a line says so. Whole steps only, as everything is pixel art.
- What is taken without a choice is as before (`UiRoomMixin` only lets larger choices through). Changing it leaves the dungeon's zoom alone.
- A shopkeeper who fights does 5 more damage with everything, fists and spells (`AngryShopkeeper.EXTRA`). Fire, frost and blindness did none before
  and do 5 now; for those the damage comes first, or it would thaw whoever was frozen.
- Since 2026-12-27 his spells do 10 more (`EXTRA_SPELL`), so fire, frost and blindness do 10. His fists still do 5 more.
- Checks: `UiScaleTest`, `ShopkeeperCheck` +4 and all of it passed. The setting has not been seen in a window yet.

## A tougher shopkeeper (2026-12-29)

- An angry shopkeeper has 10% more health and armor and 20% more dodge than the best of his region (`AngryShopkeeper.HEALTH`, `ARMOR`,
  `DODGE`), and the game's boss health bar while he fights. A window in a network game puts the bar up when it reads him, as it does
  for the game's own bosses. A fight that is already in a save keeps the health it had.
- Checks: `ShopkeeperCheck`. The bar has not been seen in a window.

## Effects in multiplayer, and the cursed wand that holds its user. Built 2026-12-27

- The host only told of bolts, thrown items, sprites, text and sounds. Whatever else the rules draw was lost: beams (disintegration),
  lightning, chains, flares, particles, splashes, blood, knockbacks, screen flashes and shakes, level-up stars, "boss slain". Now `Stage`
  and the `Fx...Mixin` classes tell of them, as a `Pose` whose name starts with `fx:`, and `FxPlayer` makes them in the window with the
  game's own classes. `Fx` has the list. Particles go by the name of the constant that holds them. What follows a shot waits for it to land.
- Particles that never end are left out: they belong to an effect or a gas, which every window has itself.
- DM-300's sparks fly to the coil that is on, which the game remembered until its rules forgot it. A window runs no rules, so
  they went on flying to the first coil. `CoilSparks` makes it look again.
- A cursed wand can take its user out of time for 100 turns, which took up to 75 s here, with no icon. Now it is 20 turns at the quick
  pace (up to 5 s), with an icon and the turns left, also for the hourglass. Bosses then come back to that hero.
- Checks: `FxCheck` (`-Ponly=effects`). A one-off run sent all 38 kinds to a window's code and compared what it made. Not seen in a window yet.

## A potion of shielding heals too. Built 2026-12-27

- The healing button, its box and its wheel know the potion of shielding, once it is identified. The button takes it only when nothing
  but water is left besides; against water it is weighed like a healing potion. It waits while a shield still holds or a potion still heals.
- Check: "a potion of shielding comes after everything that heals" in `QolCheck`.

## Charmed heroes stop swinging. Fixed 2026-12-27

- A hero charmed by a succubus went on trying to hit her, and the game refused every time, with a message, 40 times a second. Now the
  automatic attack passes over whoever charmed the hero and goes on by itself when the charm ends. A click or press on her says why not,
  at most once a second.
- Check: "a charmed hero" in `QolCheck`.

## No second potion by accident. Built 2026-12-27

- `Sips` refuses a known potion whose effect the hero still has, and says so. What runs out by itself (invisibility, purity, haste,
  levitation, mind vision and so on) can be drunk again when half of it is over; healing and shielding when less than a tenth of the
  hero's health is left of the last one. Healing and shields from anything else than a bottle do not count.
- At full health there is no healing unless it cures something. Shielding is allowed then, since the shield goes on top; only the
  healing button never takes it for a hero who is not hurt.
- One hook in `Potion.execute`, so it holds for the bag, the quickslots and the healing button. In a network game the host decides.
- Checks: `QolCheck.sips`.

## `main` into `brandon`, 2026-12-27

- Both had an own `GameScene.bossSlain` for the host: it brings bosses of a public dungeon back, and tells the windows to show the banner. One does both now.
- `Heal.best` keeps the cheaper loop and has the rule for potions of shielding.
- Checks: all headless parts; in hidden windows the title, UI Scale in the settings, and a second player joining in splitscreen.

## One set of controls. Built 2026-12-27

- The Classic preset is gone, and with it the preset button, the two buttons below the picture of the controller, and `Controls` in the api.
  What the notes call Modern is simply how the controller works now, for everybody and with nothing to choose.
- Buttons are read from where Modern kept them, and from Classic's place for a player who only ever changed those (`Pads.map`).
- Two things came with Modern for the keyboard as well: the view slides to a target that is off the screen, and an ability pressed while the hero
  is busy is kept until they are free.

## Menu sounds, Esc and the player setup (2026-12-27)

- Better SFX: `button_press.ogg` is only for buttons that lead into the dungeon at once (`api/DungeonButton`): Start on the hero screen, Continue on a saved game, and Start Game or Enter The Dungeon in the lobby. Every other menu button has `hit_puncture.ogg`.
- Esc never closes the game (`NoQuitMixin`, `ExitButtonMixin`): it used to press the exit button of the title. On a controller, Back on the title asks whether to quit, as the exit button does (2026-12-28; for a day it did nothing). The exit button still asks first when a controller is in use.
- Esc on the hero screen goes to the saved games if there are any, else to the title. Esc or Cancel while connecting, and Leave in the lobby, go back to the Multiplayer window.
- The player setup and the "press A to join" of a running game take Select and Back from each controller's own settings (`LocalPads.meant`, `PadMeant`). Players 2 to 4 get player 1's button settings for controllers they have none for.
- The "Press A To Join" box can be clicked. Whoever was added that way gets the next controller that joins (`Seats.bare`), or keyboard and mouse if nobody has those.
- Checked without a window: `PadMeantTest`, `SplitTest`, `SplitCheck`. Not seen or heard in a real one.

## The ability button on a controller (2026-12-27)

- A duelist's button (right stick pressed in, `PadAction.MODE`) uses the ability of the weapon she holds. It did nothing, as she has no class item. Since 2026-12-31 it can be changed (see _Walking to a place_ below). Holding it used the ability of her subclass (monk, champion) if there is one.
- Everybody else can hold it to pick an item from the bag, which a press then uses as a quickslot would. Picking the same item again undoes that (`AbilityChoice`). It is kept for each hero of each run in the settings; a new run begins with the usual.
- What has to be aimed is aimed at the first press and fired at the second, or with Select.
- Whoever puts an item there still reaches the class ability by its symbol on the screen, or by a button for "Class ability" in the control settings.
- Checked without a window in `TurnCheck`. The picking itself and the held stick have not been tried with a controller.

## A cleric's spells for the whole party (2026-12-27)

- Guiding light: whoever makes the next physical attack on an enemy that a cleric has lit is sure to hit, unless their weapon is too heavy. It was so for the cleric only, and a friend's blow put the light out for nothing. The enemy remembers who lit it and how good they were then (`IlluminatedMixin`), so the talent Searing Light (+3 / +5) counts for a friend's blow, and a priest's flare (level + 5) goes off for a friend's blow, wand or artifact.
- Holy weapon and holy ward were lent to heroes nearby at first. Since 2026-12-31 they are the cleric's alone, as their descriptions say.
- Checked without a window in `HolyCheck`. Not played with two people.

## More boss music (2026-12-27)

- (Until 2026-12-28, see below.) A new boss gets the next piece of a shuffled list, looped until it is dead (`BossShuffle`, `Clip.BOSSES`). When all have been heard the same order begins again. The order is in the settings, so it goes on after a restart; the same boss of the same run keeps its music.
- `boss_music_two`: the recording was one piece of 49.33 s twice over, with a short bump where they met. The loop is one of them, cut on the beat. Peak -11.6 dB and -18.3 LUFS; the first has -11.5 and -18.7. New pieces are made as loud on average as these.
- Six pieces of it, made with `corrupt.py piece`, are overlays in the dungeon like the six of the first: `boss_two_piece_one` to `_six`, peaks of -12.3 dB.
- `boss_music_three`: 119 s twice over in the recording, with a dropout where they met and off the beat. The loop is one of them, 118.72 s, its last quarter second laid over its beginning so that the beat goes on. It has more
  quiet between its peaks than the others, so at their peak it sounded 3 dB quieter. It is now as loud on average (-18.5 LUFS), with a peak of about -8.5 dB; nothing is squashed. `boss_three_piece_one` to `_six` are its overlays.
- Checks: `ScoreTest`. Not heard in the game.

## The game on a Mac (2026-12-27)

- `packaging/play` holds the launchers of the zip that is played from: `PLAY.command`, `CHECK.command` and `start.sh` for a Mac, beside `PLAY.bat`, `CHECK.bat` and `start.ps1` for Windows. Each fetches the game and Java 17 (Apple Silicon or Intel), checks them, and builds.
- `runGame` and splitscreen's other windows start with `-XstartOnFirstThread`, without which a Mac gives them no window. The game's own launcher would start itself again without the mods.
- Java's own windows would freeze beside the game there, so they are off (`Main`): an error is only printed, and pages open with `open`.
- The controller mod carries SDL 3 for both kinds of Mac. libusb is not in it, so a Switch 2 controller by cable may not work.
- Splitscreen: every player has a window without a frame beside the others, since one window for all is made with Windows' own functions. They stay clear of the menu bar and the Dock.
- Checked: the launcher with the real downloads on a pretended Mac, `SdlLibraryTest`. Nothing has run on a real Mac yet.

## A clean start, rewards for everyone, stairs and blessings (2026-12-27)

- Nobody gets up with an effect that landed after the blow that felled them (`Reviving.cleanse`). A poison dart hurts first and
  poisons then, so the poison waited on whoever lay there.
- A quest is done once and everyone chooses a reward (`QuestRewards`). The Wandmaker and the Ghost stay until each hero here has
  chosen, and two may choose the same. The blacksmith keeps an account of favour for each hero; there is still one pickaxe to buy
  back. The Imp's vault stays open to whoever has not been through it, and no longer throws out a friend who is still inside. The
  statue counts for all, the things on the pedestals are there once each. Who has had what is saved with the run.
- One step onto the stairs goes down or up, in a network game too, with enemies in sight (`Stairs`). Whoever goes there to help
  up a friend stays, and so does whoever only moves about on wide stairs. The way out of floor 1 still takes a click.
- Bless locks on to the cleric first (`Friends`). Left stick or movement keys go to the other heroes and allies in sight, the
  target buttons go through them in order; the button that cast it, or the attack key, gives it. A click or the cursor still picks any cell.
- Checks: `PartyCheck` (`-Ponly=party`). Not tried in a window or with a controller.

## Songs for the last two floors (2026-12-28)

- Once the boss of floor 25 is dead their music fades, and a quiet song begins (`after_final_boss`). It loops without a gap. Floor 26 has
  a piano piece of its own (`last_floor_piano`). Both are under Better Music, at -28 LUFS: about half as loud as a boss's music.
- While they play there are no overlays, and no broken piano on the way down to floor 26. The silent ambience goes on (`Clip.song`, `Score`).
- They also play on the way back up with the Amulet. Not tried in a window.

## Every boss has their own music (2026-12-28)

- Goo has `boss_music_two`, Tengu `boss_music_four`, DM-300 `boss_music`, the Dwarf King `boss_music_five` and Yog-Dzewa `boss_music_three`
  (`Clip.boss`). There is no shuffle any more, so everyone in a network game hears the same.
- `boss_music_four` (200.3 s) and `boss_music_five` (81.8 s) are the recordings without the silence around them, 13.6 and 10 dB quieter,
  so that they sound as loud as the others: about -18.5 LUFS. The last hundredth of a second is laid over the first, against a click.
- Not heard in the game yet.

## Ambience out of the newer songs (2026-12-28)

- Six pieces each of `boss_music_four`, `boss_music_five`, `after_final_boss` and `last_floor_piano` are overlays too (`boss_four_piece_one`
  and so on), made with `corrupt.py piece` out of 3 to 4 s of the song each. Peaks of -12.3 dB, like the 18 there were.
- Of 63 overlays 42 are now such pieces. Each still comes once before any comes again, so the other sounds are heard less often than before.
- Not heard in the game yet.

## `main` into `brandon` again, 2026-12-28

- Quest rewards are those of `main` now, for every hero and always (brandoncamp16). The rule `rewards` is gone; a `server.txt` that still has it works.
- One set of controls: holding Back still opens the chat.
- Macs: the jar and `packaging/play` both start the game there. Splitscreen's windows come from `Child`, so they have the same mods.
- The network test waited for a player to be in the lobby, not in the dungeon, and failed when a computer was slow in between. `stairs` failed one time in
  six, because the test's own copy of a floor was read with the width of another floor. Both were only the tests.
- Checks: all headless parts. Not looked at in a window yet.

## Everyone's own loot, and pickaxes (2026-12-29)

- Every hero has loot of their own (`Loot`), and nothing grows in number with the party any more. Shared are keys and what players drop.
  `LootCheck` makes the first 25 floors for two heroes and compares what each finds, and tries drops, chests, bosses, grass, fire and a save.
- The blacksmith has a pickaxe for everyone, and his mine is done when the last one leaves it (`QuestRewards`, `MineEndsMixin`,
  `MineExitMixin`). Before, the first one out ended it, and only their own gold was paid for.
- Checks: `PartyCheck`, `LootCheck`, `NetCheck`. Not tried in a window.

## Hardcore, and extra lives told (2026-12-29)

- A third difficulty, as fast as Normal: nobody gets up at the stairs by themselves, and once everyone has fallen the run is over. It is saved
  with the run, and cannot be switched on or off in the middle of one. An ankh still works. The dedicated server knows it too.
- Whoever gets back up on Easy or Normal is told how many of their three extra lives are left.
- Checks: `fall`, `hardcore`. Not tried in a window.

## `main` into `brandon`, 2026-12-29

- Everyone's own loot, pickaxes and Hardcore are in. The potions and scrolls that grew with the party are gone (`PartyLoot`).
- Public dungeons had to fit: `Refill` counts and lays things for each hero, three in a wave, and a chest comes back for whoever opened it. A hero lost
  for good takes along what only they could find. In a Hardcore public dungeon nobody returns to the stairs, and the dungeon goes on.
- What fell onto a hero's own things was added to them, and nobody else saw it. That could take a friend's backpack when the Tengu's floor was put
  back. Own things move aside first now (`Loot.landing`).
- `net` and `fall` failed on `main` too, and only because of the checks: something shared lay where the enemy fell, and one hero's view of a floor was
  compared with nobody's.
- Checks: all headless parts. Not looked at in a window yet.

## The launcher updates everything, 2026-12-29 (branch `brandon`)

- The launcher, the game and each mod can be updated with a button, or all at once. With nothing new the game starts right away. `docs/08-updates.md`.
- `preview` is a normal release for now (brandoncamp16), and what launchers follow.
- Downloads from before this do not update themselves: they have to be replaced once.
- Checks: `UpdatesTest`, `CurrentTest`, and three builds updated one to the next with the real launcher window: one mod, the rest, all with the launcher itself,
  nothing new, offline, and a download that fails.

## Extra abilities on a controller (2026-12-29)

- The ability button is called "Ability" in the button settings, and "Extra ability (1)" below it has no button at first. Giving it one adds
  "Extra ability (2)", and so on up to 20 (`PadAction.EXTRAS`, `PadMap.shown`). Each works like the ability button: holding it asks for an item,
  and pressing it uses that (`AbilityChoice`). The item belongs to the extra ability and not to the button. A duelist can use them too.
- Before, every button that did nothing else worked like that by itself. That is gone: a button without anything to do does nothing.
- The row along the bottom shows them with their items. The list in the settings scrolls when it does not fit on the screen.
- Buttons that SDL knows no name for, such as some on the back, go by number from 100 on (`ExtraButtons`). "Show Controller" names one that is
  not in its picture, and the log says how many there are. Windows itself tells programs of 11 buttons on anything that it takes for an Xbox
  controller, so back buttons of those stay unseen, unless the controller can be switched to another mode.
- Checks: `ExtraAbilitiesTest`, `ExtraButtonsTest`, `TurnCheck`. Neither the longer list nor the numbered buttons are tried on a real controller.

## Releases come from `main`, 2026-12-29

- What builds on `main` replaces the release `preview`, and launchers offer it to players. It has the new jar and the apps of the
  one before, which update themselves. An app is built again only when the launcher's own code has changed or it is missing. The tests on each system come after that. A numbered release is made only once they pass. The branch `brandon` is no longer used.
- No app for Macs with an Intel chip any more: those take the jar.
- The items on free buttons came in from `main`. Checks: all headless parts. Not tried with a controller together with this branch.

## One list for all controller buttons (2026-12-29)

- _Controller Buttons_ is one list that scrolls, with "Move & cursor", "Buttons" and "More" as titles in it (`WndPadButtons`). Each row is one action
  with two places for a press, one for holding and one for double tapping. The titles of these columns stay in sight.
- An action goes by one of the three only (`PadAction.Kind`, `PadMap`): giving it a button in another column empties the rest. One button can still
  do different things when it is pressed, held and double tapped.
- What was built in before is on the list and can be changed: Auto / manual, Quick menu, Journal, Chat, resting, choosing the item to heal with, to
  throw or for an ability, and auto-aim, which is the second tap that fires. Each extra ability has rows of its own for these.
- Previous enemy, Next enemy and Class ability are gone. While something is aimed the left stick still goes from enemy to enemy.
- `PadReader` tells the three apart. A press waits until the button is let go if holding it does something at that moment (`PadDriver.live`), and
  0.3 s if a double tap does. It does not wait where the double tap goes on with the press, as auto-aim does.
- Directions, Select and Back can only be pressed. A direction cannot be held for something else either.
- What is held or double tapped on the button of its action moves along when that gets another button, unless the player has put it elsewhere.
- Settings of older versions are read as they were. Going back to an older version loses what was set for holding and double tapping.
- In the list the triggers or L1 and R1 go to the next title.
- Checks: `PadMapTest`, `PadReaderTest`, `ExtraAbilitiesTest`, and the window and the dungeon buttons driven without a screen. Not tried with a
  controller, nor seen.

## Fewer settings (2026-12-29)

- Gone from the settings: Timing Bars (as a _Turn List_), Flip Indicators, Refill Quick Slots From Bag, Step Speed, Item Wheel Only, Stay In Section
  and Auto-Select Similar Item. The last one is always on. The others are always off, or at the usual speed, whatever was chosen before.
- The bars, the refilling, the wheel in place of the quickslots and staying in a section are out of the code. The quick menu is still there.
- _Movement In Inventory_ is Off, D-Pad or Left Stick (`PadSettings.Movement`). Off: both move through the inventory. With one of the two only that
  does, and the other walks while the inventory is open. Whoever had D-Pad Only Inventory on has D-Pad.
- _Pointer Sensitivity_ is _Cursor Sensitivity_. _Long_ is the first choice for _Quick Slots_, and still the usual one.
- Hosts still tell of the damage that is dealt (`KIND_HIT`), as the protocol has not changed, but no window shows it.
- Checks: `TurnLogTest`, `PadReaderTest`, `PadSheetTest`. The settings have not been seen on a screen.

## Bugs from playing together (2026-12-29)

- The red flash and the low-health sounds go only to the player who was hurt (`Stage.privately`, `OwnPainMixin`).
- The altar: a window that took a slain, marked creature away ran the game's own end of its effects, which fed the window's
  copy of the sacrificial fire a second time. That copy was used up before the host's and laid down a prize that nobody could pick
  up. Windows now take effects off without their rules (`Carried.strip`). The host gives each hero a prize of their own.
- Creatures standing in the wrong place on one screen, three causes: a push still on the screen put its creature back after a
  teleport (`FxPlayer.flying`); one change that failed lost all others in the same message (`NetGame`); and nothing ever put it
  right. The host now repeats where everyone is every 80 beats, and `Astray` moves a sprite that stands still in another cell.
- An effect that was updated lost its hold on its own sparkles, so they stayed for ever (Aura of Protection). `Carried.copy`
  keeps what a window made itself.
- Lay on Hands is aimed like Bless, but only at who stands beside the cleric (`Friends.ask(l, true)`, `usable` is `[2]`).
- Mining takes 0.3 s (`hero.mine` in `balance.json`) instead of 1 s outside a fight, for as much food. Guardians of the crystal
  cavern that sleep or lie in pieces no longer count as a fight. In a fight mining is still a turn.
- **Knockback never happened on the host.** `WandOfBlastWave.throwChar` and the ethereal chains move a creature in the callback of
  `Pushing`, when its animation has ended, and the host has none. Every window showed the push, and the host left the creature
  where it was: Elastic, Repulsion, Blast Wave, geysers, the crossbow, spear and monk abilities, Heroic Leap, Combo's slam, the
  DM-300, guards' chains and more. `FxPushMixin` lands it at once, with the thrown hero or whoever threw it as the current hero.
- **A `Delayer` never ended on the host** (`Stage.Effects.finish` only told a listener, and these override `onComplete`). Mining
  beside a crystal held the hero for 3 s (`STUCK_AFTER`), Wild Magic fired one wand, and Feint's image did not strike.
- The gate behind the DM-300 looked shut on the screens after it had opened, and so did the way out behind Yog. The game paints
  these pictures again by its rules, which only run on the host. Windows do it now whenever the floor or who is on it changes
  (`Decor`), which also covers the wires and pylons of the DM-300.
- Frost picked a second potion or piece of meat to freeze in the window of whoever was frozen (`Carried.attach`).
- Gone through for the same faults and found right: bolts, thrown items, chains, lightning, jumps, the special attacks of all
  monsters, and creatures the rules move by themselves (teleports, summoning, warps).
- The blacksmith takes every hero's pickaxe when his quest ends, not only that of the last one out (`QuestRewards.takePickaxe`).
  Each is sold back to its owner at the game's price; for a party it was free before.
- Not tried in a real window: the push, the sprites put right and the sparkles.

## The cleric's spellbook, and help that finds friends (2026-12-29)

- The spellbook is sorted into Attacks, Buffs, Healing and Utility (`SpellKind`), each with a picture, and each spell says the level
  of the talents it came with (`SpellPages`, `SpellbookMixin`).
- In a network game the book was a list of words. The host now names the spells behind the buttons (`Spellbook`, after the words of
  the question), and the window shows the game's own book. Holding a spell makes it the quick one there too: the number of its button
  plus 1000.
- A single spell can be in a quickslot. Whoever puts the tome into one is asked which (`WndSpellSlot`). `SpellSlot` is an item that only
  the slots of this window know; `SpellSlots` keeps them in the settings for each hero of each run and puts them back after a load or
  news of the bag. The host gets a `UseItem` of the tome with the action `SPELL:` and the name.
- The book opens on four buttons, one for each kind, and each leads to a page with the spells of that kind only. Back goes to the four
  buttons, and from there out of the book (`SpellPages`). The question for a quickslot goes the same way.
- The button for the side of the book that explains the spells is gone. Their tooltips say it, and come up for the spell that a controller
  has marked too (`Tipped`, `Focus.tip`).
- A cleric sets out with Guiding Light, Holy Weapon and Holy Ward in the first three slots in place of the book (`SpellSlots.begin`).
- What helps allies locks on to them (`Friends.Aim`): the other players first, then allies, then the hero. Bless, Lay on Hands (within
  reach), Mnemonic Prayer, Hallowed Ground, the Power of Many, healing, holy, adrenaline and cleansing darts. The wand of transfusion
  goes to a friend who is hurt, else to an enemy. Where a thing also works on enemies, those come after the friends.
- Transfusion heals other players as well (`TransfuseMixin`), a dart that helps cannot be dodged by an ally (`KindDartMixin`), and Stasis
  cannot be cast on a player, whom it would take off the floor for good (`StasisSpellMixin`).
- The Power of Many summons an ally of light on an empty tile. A controller could hardly do that: with nobody in sight a press put the
  ability away. Now a free tile beside the hero is marked then, and the left stick goes to a friend that way, or else from tile to tile.
  A second press of its quickslot does the same with a mouse. The ally is sent at the enemy that is locked on, or back to the hero
  (`Friends.place`, `Aim.OTHERS_OR_PLACE`, `Aim.SEND`, `PadDriver.pickPlace`), and the question says what an empty tile is for.
- Checks: `PartyCheck`. The windows and the slots have not been seen on a screen.

## Hit and run, and the tile the hero walks to. Built 2026-12-29

- Hitting an enemy, stepping back, letting it follow and hitting it again kept a hero from ever being hit: the wind-up of a turn began
  anew after each of the enemy's steps. In a fight that goes by turns an enemy that has just walked up now strikes at its next turn, and
  one that is struck at answers in the same turn, both as in the original (`Combat.enemyAttack`, `Combat.provoked`, `AttackGate.provoke`).
  Whoever only walks off in time is still not hit.
- A wind-up is left for one case, which the original does not have: a hero who walks up to an enemy that stands still, and does not
  strike, has a turn before it strikes.
- A hero told to strike somebody in reach still does when hit before that (`HeroMixin.spdcoop$keepStep`). An enemy that strikes as it
  arrives would otherwise call the order off.
- The tile the player's hero is on the way to is light blue (`WalkMark`), for clicks, keys and sticks. It lies under items and creatures,
  tells nothing about tiles never seen, and goes when the hero arrives or stops. A window in a network game is not told when the hero
  stops, so there it goes after a moment without a step.
- An enemy the hero is sent at has the same mark under it, and so has whoever they strike or shoot at by themselves. It goes along with
  the enemy. "Blue Target Tile" in the Gameplay Settings switches all of it off, for each player alone.
- Checks: `TurnCheck.hitAndRun` and `marks`. The mark has not been seen on a screen.

## Extra lives are a choice of their own, also alone. Built 2026-12-29

- Hardcore is gone. There are Easy and Normal, and "Extra Lives" on or off, on the hero screen, in the settings and on the Host page. A
  game saved as Hardcore goes on as Normal without extra lives, and `hardcore` in a `server.txt` means the same (`lives = no`).
- The choice is made when a run begins and stays with it: in the settings for a run alone, in `RunSave` for one with friends. A run that
  is opened to friends takes along both the choice and the lives that are used up (`Lives.USED`, `SoloRun`).
- Alone they work as with friends: three times back at the stairs with half the health, with everything on Easy, and otherwise with weapon
  and armour while the rest waits in a backpack. Ankhs go first, and on a boss floor there are none (`Lives`, `WndFallen`). For the game
  it is the same as an ankh that asks what to keep, so the run is neither deleted nor ranked. The daily run has none.
- How many are left is told on joining, in the window for whoever falls alone, and after getting up: in the log, and for five seconds in
  large letters (`LivesNote`).
- Checks: part `lives`, and two in `AloneCheck`. The buttons, the window and the letters have not been seen on a screen.

## A beat for the shopkeeper (2026-12-29)

- A fight with a shopkeeper has music of its own, `shopkeeper_beat`: from when the hero first sees him angry until he is dead, then it
  fades in 3 s. After 12 s out of his sight it fades too, and comes back with him (`KeeperWatch`, `ShopFight`). It is under Better Music.
- The recording was replaced on 2026-12-30. It is one bar of 2.7333 s four times, and cut to exactly that, 0.03 s shorter than it was, to stay in
  time. Its first moment is taken from the second bar, where the hit before it still rings. Its peak is -1.5 dB and nothing is squashed.
- Checks: `ScoreTest`. Not heard in the game.

## Game rules, wells, ankhs and waiting. Done 2026-12-29

- The rules of a hosted game are called Game Rules, and Extra Lives are among them. Bosses can be as tough as alone, or 50% or 100% tougher
  for each hero past the first. The last is new (`bosses = double`).
- Every hero can use every magic well once. The host keeps the well full and shows the rules the floor of the hero they are about (`Wells`),
  as `Loot` does; each window hears of its own dry wells.
- Falling with an ankh while a friend stands on the floor asks "Do you want to use your Ankh?": Yes or Wait (`GameServer.holds`).
  Nobody loses an ankh any more by not saying what to keep.
- The Wait button only means AFK in a shared game. The host no longer takes an order to wait.
- Checks: `waits`, new; `floor`, `fall`, `ankhs` and `scaling`, changed; `RulesTest`, `ServerConfigTest`. Not seen in a window.

## Enemies stood still after an extra life. Fixed 2026-12-29

- Whoever fought the hero stopped attacking once they had got up again, a shopkeeper or any other. Getting up saves the game, saving sets the
  floor's clock back to about zero (`Actor.fixTime`), and an enemy's next attack (`AttackGate`) stayed at the old time. Saving in the middle of a
  fight did the same. `RealTime.resetClocks` now moves those times with the clock. Shared games never had this, since their clock is not set back.
- Checks: `lives` (a shopkeeper and a brute, after getting up and after a save; all four failed before), `AttackGateTest`.

## Two more ambience recordings, 2026-12-30

- `chord` and `chords` are overlays in the dungeon, which makes 65. Like most they are heard clean half of the time, and otherwise as one of three
  corrupted takes from `corrupt.py` (seeds 601 to 606). Cut are only the silence at the start and, of `chords`, the last quarter of a second,
  which is a note that breaks off.
- They are as loud as the others: -18 LUFS at the loudest moment, and -19 for the corrupted takes.
- Checks: `ScoreTest`. Not heard in the game.

## How a fight with a shopkeeper begins, 2026-12-30

- He throws a prison guard's chain at every hero he could hit with a spell and who is not beside him, all in the same moment (`Hook`). They are
  beside him at once, crippled for 4 turns like by a guard; the chain and the flight are only pictures. A friend in between is no cover.
- A turn later the shop's door goes up in smoke and is a wall (`ShopDoor`), until he is dead or no living hero is in the shop. That is also so
  when the last one gets out by magic, or the shop would stay closed for good. Nobody ends up in the wall: it waits for whoever is in the way.
- His first move is a summon, if his region has one: only the prison's has (floor 6). Then he fights as before.
- He can only be made angry where he stands when he sells, with no monster in the shop (`Guard.ready`), be it by the menu or by harm.
- The imp on floor 20 trades in an open hall with no door: chains only.
- When he has won he is a peaceful shopkeeper again (`AngryShopkeeper.calmDown`): he walks back to his spot, has all his health for the next
  fight, and still has the goods and what he was sold. He has won when no living hero is left in the closed shop. Where there is no door, when
  all the heroes he has seen in the fight are dead or gone.
- With every hero dead time stands still, so he gets no turn to open the door. `RealTime.tick` tells him then (`WhenAllFall`, api), and he is
  back in his spot at once. That is what the game over screen shows.
- The chain flies out first, and the hero is dragged once it has them, as with a guard. Players' windows wait for the chain too now, also for
  a guard's (`FxPlayer.dragged`); before, they showed both at once.
- A run saved in the middle of such a fight and then loaded without this mod keeps the wall.
- `Players` (api) are the heroes of the floor, for mods that do not know the server.
- Checks: `shop` with four players, new; `ShopkeeperCheck` +1. Not seen in a window.

## Always real time, and the spellbook counts, 2026-12-31

- The Real Time box is gone from the Gameplay Settings. With the real-time mod the game always runs in real time, also for who had it switched off:
  the old setting is not read any more. Auto and Manual attacks and Pause In Menus are as they were.
- Reading from the Unstable Spellbook counts as using the scroll it gives, also a stronger one it was given a scroll for (`SpellbookReadsMixin`).
  So Recall Inscription brings back the last one, for the usual charges and within the usual time. Every other talent about used scrolls goes by it too.
- Checks: `HolyCheck` +1, which fails without the change. The settings page was not seen in a window.

## Quest items, and a quest log (2026-12-31)

- Embers and the Rotberry seed are each hero's own: hand it in for a wand or keep it. Corpse dust and the candles are there once for the party.
  `QuestRewards.handed` has who was left one; the rot heart now leaves one for each (`OwnBossLootMixin`).
- `realtime/QuestLog` makes steps of what the game knows about its quests, for each hero. What the game forgets it keeps itself, in the save. The host
  sends the steps along with the hero (`Carried.self`), so older windows and hosts still go together.
- `ui/QuestLine`: the next step of the latest quest is left of the menu buttons with an empty box, alone and in a network game. When it is done it
  gets a green check for 2 s, fades for 2.5 s and makes room for the next (`QuestSteps`). It is under the health bar where the screen is narrow, and
  away while a boss has a health bar or when the quest's region is behind the hero.
- `ui/WndQuestNote`: whoever gave a quest tells its steps when clicked in the adventuring notes, below who they are (`NoteClickMixin`). The game takes
  them out of the notes when the quest is done; here they stay (`NotesListMixin`). A step that cannot be done any more, such as gold after the mine is
  closed, is dim with an empty box. A page in the hero window was there for a day.
- Checks: `party`, `offerings`, `QuestStepsTest`. Nobody has seen the line and the page in a real window yet.

## Held steps and stairs on the way (2026-12-31)

- A hit or an enemy coming into sight does not call off a single step onto open floor (`NextInput.stepping`). A longer walk by click still ends then.
- The original gives a held key's order for a cell once. If the hero forgot it, the key or stick had to be let go. Now it is asked for again
  after 0.1 s if nothing is in the way (`HeldWay.lost`), for keys and the stick, alone and in a network game.
- Stairs only take a hero who was sent to them. The way to anywhere else goes around them, or over them if there is no other way (`Stairs.around`).
- Checks: `turns` ("a held key goes on after a hit"), `qol` ("a walk to somewhere else never takes the stairs on the way").

## Class abilities with several players (2026-12-31)

The game has one hero, and asks "the hero" whose summon, spell or mark something is. On a host that is whoever's turn it is, or the hero nearest to a creature, so much of this went to the wrong player or to nobody.

- **Whose it is.** `Owners` remembers for each ally and each effect which hero made it. `Room.heroFor` goes by that: an ally follows its own hero and has that hero's talents, and what an effect does when it ends counts for whoever put it there. An ally is saved with its owner. If the owner is not on the floor or AFK, the ally goes with the nearest hero, as before.
- **One each.** Spirit hawk, shadow clone, ninja log, summoned elemental, earth guardian, prismatic image, a wand's wards and the ally with the Power of Many are looked for among the hero's own only (`Own...Mixin`). A creature can have the power of one cleric at a time.
- **Which spells help other players.** Those whose original description says allies: Cleanse, Divine Intervention, Aura of Protection, Hallowed Ground, Bless, Lay on Hands, Mnemonic Prayer, Life Link. Holy Weapon and Holy Ward do not any more. A lit enemy (Guiding Light) can still be hit by everybody, which its description says too.
- **Divine Intervention:** the shield lasts as long as the cleric who gave it is ascended and on the floor.
- **Aura of Protection:** counts for whoever stands in it, whoever's turn it is, with the paladin's glyph (`AuraMixin`).
- **Deathly Durability** and **Fear the Reaper** go by the rogue who set the mark.
- **Double Mark**, alone too: the second mark was cheaper only if no time passed, which nobody can do here. It now goes to the nearest unmarked enemy in sight by itself, if there is enough charge.
- **Feint:** the image is on the tile the duelist left. On a host it was on the one she went to.
- **Flurry**, alone too: once a turn. It had no limit in real time.
- **The dwarf monk** was measured too. He lands two blows a turn (0.375 s apart in a fight), never more, also after a stun and with two heroes, and parries once in 7 turns. That is the original's pace, so he is as he was.
- Abilities that need an empty tile were hard to aim with a controller. Smoke Bomb, Sneak and Feint are not any more (see _Walking to a place_ below); a monk's Dash still is.
- Checks: `ClassCheck`, two heroes on a host without a window. Not played with two people.

## Attack speeds (2026-12-31)

Measured over 60 turns of a fight, against what the original's rules say:

- **Heroes:** daggers, scimitars, gauntlets, sai, spears and glaives, each as they are and some with the speed or damage augment, with too little strength and with a ring of furor; thrown weapons; the spirit bow with each augment. In Auto, with attack held and with it tapped. All as in the original. One turn is 0.75 s in a fight, so a gauntlet strikes every 0.38 s and a glaive every 1.13 s.
- **Enemies:** nearly all of them, also with Adrenaline, Slow and Chill. Monks, thieves and ripper demons strike twice a turn, statues as fast as their weapon, everybody else once. On Easy it takes three times as long.
- **Fixed:** in a fight, an evil eye fired its ray after one turn of charging. It is two in the original. `Combat.enemyAttack` took every attack to last as long as a normal one. What takes longer now keeps its time, also Goo's charge with the Badder Bosses challenge.
- **Boss abilities**, next to the same fight run by the original's order of turns, 100 to 400 turns each: Yog's rays and summons in the first and last phase, DM-300's gas and rocks, Tengu's abilities, bombs (3 turns), fire and shocks, the six fists' bolts, the Dwarf King's summons in each phase, Goo's charge, necromancers' summons. As often, and with as much warning.
- **Fixed:** DM-300 used its abilities one turn too rarely from a distance, about every 8 turns instead of 7. They take it no time there, so it goes on at once, and the original counts that as a turn too (`TurnCounters`).
- **Dodging:** the ray of Yog, DM-300's rocks, a ripper demon's leap and the newborn elemental's bolt miss a hero who is told to step out of the way up to 0.6 s after the warning, standing, walking or fighting. An evil eye keeps aiming until it fires, as in the original: only getting out of its sight helps.
- Checks: `PaceCheck` +2. The one for the eye fails without the change.

## Class abilities, second round (2026-12-31)

Every ability and talent below was run four ways: friend far away, friend beside, and the hero with the ability first or second to join. The four must agree. `ClassCheck` keeps a check for each fix.

- **Enemies see past a hidden hero** (`Room.nearer`). An enemy looks for "the hero", which was the nearest one. If that one was invisible or behind a wall, it did not notice a friend in plain view. Now those it can see come first. This is about all enemies, not only class abilities.
- **Warp Beacon** could be placed but not used to go back: the host had no picture for its window (`Stage.blank`), and the player read "That went wrong on the host's side". A friend on the beacon is pushed aside, and Telefrag does not hurt them (`TelefragMixin`).
- **Soul Mark** (`SoulMarkMixin`, `SoulMarks`): a friend's blow on the marked enemy healed the friend. It counts as an ally's blow now, so it heals the warlock if they have Soul Siphon. Necromancer's Minions works on a friend's kill, and the wraith is the warlock's.
- **Endure** (`EndureMixin`): Shrug It Off counted only when the warrior was nearest to the attacker.
- **Silent Steps** (`SilentStepsMixin`): it worked for whoever was near the sleeper, or for nobody, by who was nearest.
- **Challenge** (`DuelEndsMixin`): the duelist gets Invigorating Victory and Elimination Match also if a friend strikes the last blow.
- **Ratmogrify** (`OwnRatMixin`): Ratsistance counts for everybody the rat bites, and an allied rat follows who won it over.
- **Nature's Aid** (`NaturesAidMixin`): also when a friend steps on the plant in view of the huntress.
- **Hallowed Ground** goes by its priest and not by the first player to join. **Beaming Ray** and **Life Link** on a friend with the Power of Many go by the cleric's talents.
- Found and left: two duels at the same time end each other, a monk's kick or a combo aimed at a friend hurts them, and two clerics who are ascended at once share one Divine Intervention on a friend, which ends with the first of them.

## Debug room (2026-12-31, to be removed again)

"Debug Room" at the top left of the title screen hosts or joins a game for trying things out. `docs/08-debug-room.md` says what is in it and what is worth trying. It is a server started with `spdcoop.debug`; nothing else about a game changes, and nothing is saved. To remove it, delete `DebugRoom`, `DebugLevel`, `DebugDummy`, `DebugMenuMixin`, `DebugCheck` and that page, and what then does not compile.

### Walking to a place, 2026-12-31 (branch `stop-and-walk`)

- **Smoke Bomb** and the duelist's **Sneak** lock on to nobody. Time stands still from the first press to the second (`StepAim`). In between the keys and the stick
  walk only the picture of the hero, through what they saw when it began, so nothing on the way happens to them. The same button again goes there, and so does a click on any place.
  Back cancels, at no cost.
- Smoke Bomb goes anywhere in view, not only 6 tiles (`SmokeBombMixin`). Sneak goes as far as the weapon says: 3 (assassin's blade), 4 (dirk), 5 (dagger).
- **Feint** locks on to nobody either, and the next tile beside her that she moves to, or clicks, is the one. Time goes on. The stick does not feint into traps and pits; a click does.
- In multiplayer time stops for the whole floor, as with the hourglass. With a friend there it is called off after 5 seconds, at no cost, and the prompt says so (`Questions`), so that nobody can hold up others for longer.
- A host says how something is aimed in `Question.usable`: 99 for Feint, and from 100 on the number of steps.
- **The duelist's ability button** can be changed like anybody's: hold it and pick an item, her second weapon too. It begins with the ability of the weapon in her hand, and picking that weapon goes back to it.
  Whoever has a subclass with an ability (freerunner, monk, gladiator and so on) is first asked whether the button is for that or for an item, on every ability button. So it can move to an extra one.
- Checks: `ClassCheck.places`, `TurnCheck.duelist` and `walks`. Not tried in a real window or with a controller.

### Duels in a place of their own, 2026-12-31 (branch `stop-and-walk`)

- In a game with a host the duelist's **Challenge** takes her and the enemy to a copy of the floor with nobody and nothing on it (`Room.copy`, `Lobby.apart`). To everybody else both have vanished.
  Nobody is frozen any more (`ChallengeMixin`), which held up friends, and lasted longer than the duel in their windows.
- It ends when the enemy or she falls, or after the 10 turns of the original (about 7 seconds), however far apart they are. Then each comes back to the tile they stood on, or the nearest free one, she first.
- The enemy's things come back with her. Friends on the floor get their share of loot and experience, as if it had died there (`Stage.sharers`).
- She falls: she lies on the real floor, where friends can help her up. She leaves the game or goes to another floor: the enemy is back at once. No stairs, locked doors or alchemy during a duel.
- Fought on the spot, without freezing anybody: bosses, their minions, whatever cannot move, every fifth floor, and the mines and other side branches.
- The run is not saved during a duel, but right after it.
- Alone, without a host, it is as in the original.
- Checks: `duel`, one in `debug`, and `TurnCheck.unfreezes`. Not tried in a real window.

### The gladiator's combo, 2026-12-31 (branch `stop-and-walk`)

- His button on the side stays when the combo is too short for a move: grey, with the hits so far (`ComboTag`). It opens the list of moves, each with the hits it takes, those out of reach greyed out.
  The controller's ability button opens the same.
- In a network game the list is the game's own window as well, no longer the host's plain one. The host is only told which move (`Order.COMBO`) and checks it.
- Each move can lie in a quickslot, and so can the ability of any subclass that has a button (`AbilitySlot`). They are kept like the cleric's spells (`SpellSlots`, `KitSlot`).
  A move shows its hits, as in 2/4, and is grey until it can be used. Used too early it says what is missing.
- To put one there: hold a quickslot as for an item and pick the ability button beside the bag, then the move in the list (see "What goes into a slot").
- Checks: `TurnCheck.comboSlots`, and one in `duel`. Not tried in a real window.

### The Trinity, reach, and moves held ready, 2026-12-31 (branch `stop-and-walk`)

- **Trinity:** its three forms are a group of their own in the spellbook, in the middle above the other four, for whoever has that ability. Picking one offers _Use_ and _Assign_, and only _Assign_ as long as nothing is (`Trinities`).
  From a quickslot it uses what is assigned at once, or asks to assign something. Using takes charge from the armor as before, so it works with an empty tome.
- **Flash** is aimed like a Smoke Bomb: time stands still, walk there and press again, or click. It goes as far as before.
- **Reach** (`Range`): what only goes so far locks on to nobody further away: a duelist's weapon abilities, Challenge, Smite, a gladiator's moves, an assassin's blink, a monk's kick, the thief's armband.
  A monk's Dash, which needs an empty tile, locks on to nobody. Lay on Hands went for friends right beside the cleric only already. A host sends numbers from 10000 on for it.
- **Held ready** (`Readied`): every ability of a duelist's weapon that hits somebody (lunge, spike, harvest, heavy blow, cleave, combo strike and the others) and a monk's flurry and kick are not aimed any more. Pressed, they wait for the first enemy who comes into reach and hit them,
  at once if there is somebody. A Combo Strike waits until she has hit somebody. She can walk and fight meanwhile. Pressed again it is called off, and it costs nothing until it hits.
- Whoever has pressed an ability in a quickslot that then asked for no target can use it again after 2 seconds; the crosshair used to stay.
- Gripping and flashing traps stay armed after they went off. That is how the original has them, and was not changed.
- Checks: `TurnCheck.readied` and `trinity`, `ClassCheck.places`. Not tried in a real window.

### Enemies that never struck again, and weapons in quickslots, 2026-12-31 (branch `stop-and-walk`)

- **Enemies who stand there for ever:** the time of an enemy's next blow became "not a number" when a floor ran for the first time (`RealTime.resetClocks`), so whoever was on it from the start could come close and never strike.
  It also hit enemies who changed floors. Their own times now go along with them (`Globals.take`, `arrived`).
- **A duelist's weapon in a quickslot** stands for whatever she holds in that hand, and a champion's second weapon has a slot of its own (`AbilitySlot`). With nothing there it cannot be used.
  A new duelist begins with it. An ability button that was given a weapon she holds follows the hand as well.
- Check `crowd`: every class with each subclass and hero ability, in a crowd with a friend, uses everything at random. Nobody may get stuck and no rule may break. `TurnCheck.weaponSlots`.

### More moves held ready, 2026-12-31 (branch `ready-moves`)

- **Smoke Bomb** goes 6 steps again, as in the original. How it is aimed stays.
- **A monk's Dash** is aimed like a Smoke Bomb: 4 tiles, or 8 with enough energy for the talent, in sight and in a straight line with nothing in the way (`StepAim.askLine`).
- **Smite** is held ready for the next enemy in reach.
- **A gladiator's** Clobber, Slam, Crush and Fury are held ready, and take the place of his next ordinary attack (`Readied.instead`). If the combo ends first, that is over as well, and he is told.
  Parry works at once as before. With three points in Enhanced Combo his moves leap at somebody further away, so then they are aimed as before.
- What is readied stays so. Pressing again does not call it off, and nothing else can be readied meanwhile. It ends when it is used, or when it cannot be: the weapon is put away or the combo is over.
- Two gladiators who aimed at the same time could get each other's move. A host remembers it for each of them now.
- Checks: `ClassCheck.places`, `TurnCheck.readied`, `duel`, `crowd`. Not tried in a real window.

## Extra lives and sentry rooms (2027-01-02)

- Only getting up at the stairs takes an extra life, as before. Being helped up by a friend or by an ankh never did, and now
  says nothing about lives either.
- After a life was used, the large letters show the number before, which fades out, and then the new one fades in.
- A sentry fires after as many steps in its sight as in the original, and once a turn from then on. It used to look once a
  turn, in which a hero in real time was already past it. It counts for each hero by themselves: it used to watch only one.
- Inside a sentry's room a step takes a turn, as in a fight. On Easy too.
- Nothing can hurt a sentry, so it has no health bar any more, over it or in its description.

## Easy goes by turns as well (2027-01-02)

- The combat pace is the same on every difficulty, and there is no way to turn it off. Easy was quick all the time before.
- Easy is still easier: enemies strike every third turn. Nothing else differs: who gets up at the stairs leaves a
  backpack on Easy as well, where they kept everything before.
- Between two strikes such an enemy looks again each turn, so it follows a hero who walks away (`Combat.enemyAttack`).

## Gas hits once a turn (2027-01-02)

- In a gas (toxic, corrosive, paralytic, confusion, stench, and the clouds of an Infernal and a Blizzard Brew) a step takes a
  turn, as in a fight. Before, a hero was five tiles further before it hit once. That goes for who is
  immune as well, or their immunity would take them much further than in the original (`Hazards`).
- The same goes for electricity, freezing clouds and fire on the floor, for whoever burns, or is covered in ooze, and for rooms
  of the Imp's vault with scanning sentries, lasers or flame traps, from the first step inside.
- Invisibility, haste, mind vision and levitation stay quick. What goes by turns instead are the two rooms with chests beyond a pit, which a
  potion of levitation is meant for: the secret one with four chests, and a traps room that has a pit instead of traps.
- Check: `TurnCheck.gas`.

## Time jumped with a Corrupting weapon (2027-01-02)

- Aiden's log: alone, with a Corrupting hand axe, "acted 200 times without time passing" after some kills. Each ally that the weapon made let
  hundreds of turns pass at once for everything but the hero's own actions: his weapon charges were always full again. The curse
  Multiplicity did the same. New enemies came by the dozen in that time, and the ally died of its corruption at once. With a host, the
  copies stood still instead. Both are mended (`MultiplicityMixin`, `CorruptedMixin`).
- A duelist's weapon ability is named above her when it has been done. What is held ready is named with the blow (`AbilityNameMixin`).
- What is held ready costs its charge when it is readied, and nothing with the blow, so the weapon recharges meanwhile. The charge comes back
  if the weapon is put away first, the blow cannot be made, or the game is saved and loaded (`Readied.pay`, `ReadyCostMixin`).
- Checks: `TurnCheck.copies`, `readied`.

## Blows of abilities that never landed (2027-01-02)

- Alone in a window, a readied Heavy Blow was shown but often did not land, so its name did not show either. It waited for the end of its
  swing, and the hero's next ordinary swing took its place by then. Such a blow lands at once now, like an ordinary one and as with a
  host (`CharSpriteMixin.lands`). The same went for every ability that swings: other weapons, a monk, a gladiator, Smite.
- The checks run without a window, where a swing takes no time, and could not see this. Not tried in a window yet.

## Lethal Haste (2027-01-02)

- The steps that a duelist gets for a kill took no time, as in the original, so she was three tiles further in one moment. She walks them
  at her usual speed now. Meanwhile time stands still for the enemies in sight, for friends who see them, and for who walks in, by the
  rules of the teleports (`Held`). It ends with the last step, after 5 seconds, or when she does anything else (`LethalHaste`).
- With no enemy in sight nothing is different, and no step is used up.
- Checks: `TurnCheck.lethalHaste`. Not tried in a window, nor with friends.

## Weapons, armor and rings in quickslots (2027-01-02)

- Every hero can put them there, and a press puts on what is not worn (`Gear`). What it takes the place of goes to the slot that was pressed.
  If that had a slot of its own, what is worn now is found there. The same when it is put on from the inventory.
- A duelist's slot for the ability of her weapon stands for whatever she holds, so it stays where it is. A champion is asked which hand.
- A mage's staff that is not in hand is put on by its slot as well, and so is the armor of a class.
- In a network game the host does all of this, and the window gets the slots with the bag.
- Check: `TurnCheck.gear`.

## What is left

- Phase 5: five people playing a run to its end. Playable monsters become a mod of their own, later.
- What has not been tried by hand is listed in `STATUS.md`.
- Phases 6 (macOS and Linux) and 7 (web) are not started.

## UI rework (branch `ui-rework`). Started 2026-12-23

### Hero timer, AUTO button and the list of moves

- The bar (default) or circle sits to the upper right of the hero and no longer covers them. Its
  opacity is a setting, 10 to 100 %, 90 % by default. A choice of circle or bar made before is kept.
- The AUTO button is 14 high instead of 17; the word and the bar are inside its frame.
- `TurnList` shows a fight as sentences: what was done, what happens now in white, and who is next.
  It is at the top left, below the friends' portraits. `TurnTrack`, the timing bars, is still there
  as a choice (`TurnView`), and so is none. Whoever had turned the bars off gets none.
- `Acts` notes what everyone does and `MoveLog` turns that into lines. An item counts once it takes
  time, since aiming can be called off. Only what the player can see gets into the list.
- Protocol 7: `Delta` kind 11 tells the clients what was done, a party member has an AFK flag, and
  there is an AFK order. **Everyone has to update together.**

### The inventory on a controller

- L2 and R2 go between the quick items, what is worn and the bag; L1 and R1 change the bag. The cursor
  comes back to where it was in each. `PaneFrame` draws the part and the slot in the gaps between slots.
- X puts an item in a quickslot or takes it out, on both the inventory and the row. With the row full,
  or with the wheel only, the player picks the slot. It is faded for what cannot go in one.
- The search button (L3) presses the toolbar's: once to examine, twice to search. R3 waits in the
  inventory and stays Auto / Manual in the dungeon. Holding Y opens the wheel; L4 does nothing.
- Buttons are only shown in the row at the bottom left, never on slots (`PadHints` is gone).
- Saved button layouts carry a version. An older one loses L4 for the wheel and R5 for swapping, but
  only where those were still as they came.
- The wheel opened by a controller is always ours (`ItemWheel`), also with the row on the screen.
- Checks: `PadMapTest`, `PadTipsTest`; seen in windows with keys in place of a controller
  (`SPDCOOP_KEYS_AS_PAD`), at interface sizes 0 and 2. Not tried with a real controller, nor with a full row.

### The settings window

- A new last tab, crossed swords, "Gameplay Settings". Alone: Real Time and Pause In Menus,
  Difficulty as two buttons (Easy, Normal), and under "In A Fight" the turn list, the hero
  timer's shape and its opacity. Hosting keeps Difficulty but not the real-time switches, since
  a network game is always real time. Joined players get a line that the host sets the game's
  rules, and only the display options. `GameRules` (api) says who decides what is shown.
- A difficulty change during a game reaches the host's server process: the client writes a
  `DIFFICULTY` line to its stdin, the server applies it and tells the party in chat.
- Every tab is tidied the same way: sliders above checkboxes, slider names small, Title Case,
  and the greyed-out second Vibration in Interface is gone on desktop. The window is as high
  as its fullest tab.
- Input is now "Control Settings": Key Bindings and Hold To Move Sensitivity, then a Controller
  section with Pointer Sensitivity, Stick Dead Zone (0 to 90 in steps of 5, so the stored
  default of 35 can still be chosen), Vibration, Button Hints and Item Wheel Only.
- Connectivity keeps only News, Game Updates and Beta Updates, under a "Check For" heading.
- Audio gains Master and Ambient Volume sliders. Master multiplies Music and SFX. Mute Music
  and Mute SFX sit side by side, and the soundtrack mod's line reads "Better Soundtrack".
- Tab pictures in every tabbed window (settings, hero, journal, bag, rankings, changes,
  multiplayer) use the window's own colour, and the icon is whole and centred.
- Checks: seen in two real windows, hosting and joined, at the title screen and in a game;
  clicking Easy on the host reached both windows' chat. Not checked at other interface sizes.
- TODO: Ambient Volume has nothing to adjust yet. The game has no ambient sounds; the
  soundtrack mod's silent_ambience and menu_ambience are played as music. Until ambience is
  its own channel the slider is shown faded.
### The mods list and update check

- Every mod gets its own line: Co-op Multiplayer (client, server and net grouped), Real Time
  Combat, Controller Support, Expanded Quick Slots, Better Soundtrack, Killable Shopkeeper,
  Drop Amount. The game itself, api and base are not listed.
- `Mods` reads each mod's fabric.mod.json for an `update_page` custom field; without one, the
  window says "No Update Page". Our own mods point at the GitHub repo; third-party mods can
  name any page.
- `UpdateCheck` runs in the background at the title screen (if "Check For Updates" is on) and
  looks at GitHub releases. A mod with a newer version out is shown in yellow on the title
  screen and in the Mods window. The repo has no releases yet, so nothing is out until one is
  published.
- The Mods window shows each mod's name, version, and status ("Up To Date" green, "vX.Y.Z Is
  Out" yellow). A "Get It" button opens the download page; nothing is installed. "Check Now"
  runs the check again.
- The title screen's bottom right now stacks: game version, "Co-op v0.3.0", then any mods with
  an update out (yellow), then "N Mods Installed" (clickable, opens the Mods window).
- Gameplay Settings tab has a "Mods" heading with [Mods And Versions] button and [Check For
  Updates] checkbox (setting `spdcoop_check_mod_updates`, default on).
- Checks: compile clean, all 11 headless parts green, `gradlew test repoRules`. Not seen in a
  window yet: the two-window test had the game auto-join a session instead of showing the
  title screen.

### The multiplayer window

- The window is a tabbed one now, Join and Host, like the concept pictures. The Join page remembers
  the games joined before (name, address, port, when last played, newest first, at most eight): one
  press joins them again, Edit renames, moves or forgets one. Below that, a new address to type in
  with Join and List Games.
- The Host page says who may join (This Computer, Anyone, Anyone, Listed), the difficulty (Easy,
  Normal), the port and the password, and shows where others can join. Continue Saved Game carries
  the saved run's names and depth ("Floor 4: Ann, Bob"); Start New Game begins again.
- Fields are typed into where they are shown (FieldBox), one at a time. A password is kept in memory
  only, never written down, and is asked for again when the host turns the player away for it.
- The lobby is titled Lobby, counts "N of 5 players" at the top right, has a Chat divider, names
  classes the way the game does (Title Case), and says Enter The Dungeon.
- A page that is not on screen takes no presses either: hidden means not drawn and not active.
- Checks: compile clean, all 11 headless parts green, `gradlew test repoRules`. Not seen in a window
  yet: the two-window test had the game auto-join a session instead of showing the title screen.


### Expanded Quick Slots, a mod of its own

- New module `quickslots`: twelve slots in two rows, 1 to 6 on top and 7 to 12 below. Keys 7, 8, 9 and 0;
  11 and 12 had none at first, as the game zooms with - and = (they have those keys now). The host needs
  the mod too: it drops slots past its own count.
- `QuickSlot.SIZE` is raised in the mod's entry point, before anything makes arrays of that size. The default
  keys go into the game's private map by reflection, as `SPDAction.getDefaults()` hands out a copy.
- Search, wait and inventory are as tall as both rows. `ButtonPiece` is the added background; it follows the
  button's place and colour. The toolbar grows upwards, so the enemy tag and the log move up by themselves.
- On the small interface the game numbers its slots from the right, and the second row does the same.
  Where the screen fits fewer than six columns, the slots below the missing ones are reached by key only.
- Controller: the wheel has twelve parts, the toolbar walk goes row by row, and with "Item Wheel Only" the
  toolbar keeps the game's height. The wheel's button spreads its items wider once a slot past 6 is filled.
- Fixed on the way: "N Mods Installed" on the title screen was drawn at the top left, not under the version.
- Checks: `gradlew test repoRules`, all 11 headless parts, and seen in a window at interface sizes 0 and 2
  and with the wheel; food put in slot 7 and eaten with key 7. The title screen and the Multiplayer window's
  two pages were seen too. Not tried: a real controller, a guest with the mod on a host without it.

### AFK, in a network game

- The Wait button goes away from the keyboard and back while no enemy is near. Next to one it does
  nothing and its clock, and the "Wait" hint of a controller, are faded; with Hold Fast or Patient Strike it still
  waits there. Alone it is always Wait. The button looks like Wait throughout.
- `RtHero.spdcoop$afk` is all the rules know of it. `Actor.findChar` and `Actor.chars` leave such a hero out, so
  enemies, gas, bolts and friends pass as if nobody stood there; damage to them is dropped. They count
  neither for loot nor for shared XP, hold no boss door, and are no friend who could help a fallen hero.
- Anything the hero is told to do ends it. If somebody stands on their cell by then, they get up beside it.
- "Bob is AFK." and "Bob is back." in the log, "AFK" over the head and beside the portrait's name.
- The key that waits or picks up only picks up when something lies there.

### The log and the chat

- `FadingLog` draws the game's log, alone as well: one message to a line, the turn list's size and line height,
  the newest three solid, two older ones fading as they slide up. On the large interface it keeps the same
  distance from the portrait as the turn list has from the friends'. Long messages keep it to about seven lines.
- In place of the long "Playing: ..." line: who joined, entered the dungeon, changed floor or left.
- Checks: `LogFadeTest`, six AFK checks in `NetCheck` over real sockets, `gradlew test repoRules`, all 11
  headless parts, and two players in real windows at interface sizes 0 and 2: AFK and back, and a fight.

### Every window held against its picture

- All pictures in `run/concepts` were compared with the build in real windows. Rebuilt to match: the Multiplayer
  window's two pages, Edit Game, the lobby (as high as its party) and the Mods window. They share the
  settings' width, title line, `Heading` and `Choice`; `Divider`, whose lines never showed, is gone.
- The Mods window had no Check Now button, cut names short and wrote its footer over the frame. Fabric Loader
  and MixinExtras are no longer counted as mods. "Up To Date" is only said of a page that answered.
- Mod updates: one question per page, and by itself only once a day; after that Check Now asks again. What was
  found is kept in the settings, so an update still shows after a restart. It was one per mod each time
  the title screen opened, which used up GitHub's 60 an hour.
- Title screen: the version lines are small, grey, and "N Mods Installed" is white.
- Smaller: the swords on the Gameplay tab, words on tabs in the middle, the wheel says "Pick a slot for it" and
  "Now: ..." while an item looks for a slot, X on an item in the bag is always "Quick slot on/off".
- Master Volume also reaches the soundtrack's steps, doors and item sounds, which take the volume the game plays its own at.
- Left different on purpose: the game's own window corners; Stick Dead Zone has steps of 5%, as its default is
  35%; X is faded on gear that cannot go in a quick slot; Continue Saved Game is faded when there is none.

### Quickslots after a fall

- Reported: every item greyed out when picking one for a quickslot, and a wheel that did not match the row.
  The hero had fallen: until the backpack is picked up only the weapon and armour can be used, and nothing said so.
- Picking an item for a slot then says where the things are, and does not open an inventory with nothing to pick.
- The wheel, and the small ring in place of the row, show the same slots as the row: an item that is used up or
  in the lost backpack stays, greyed out, with "(none left)" or "(in your backpack)". They showed it as empty.
- The slots are looked at again when the hero's lost things come back, also if that news comes after the bag.

### Moving in the inventory, the pick-up sound and the chat's place

- Moving never goes to the buttons of the bags, in the pane or the window: L1 and R1 change the bag.
- "Stay In Section" in Control Settings, off by default: the D-pad and the stick stay among the quick items, what is
  worn or the bag, and only L2 and R2 go to another. Also in the bag as a window.
- "D-Pad Only Inventory", off by default: the D-pad moves the cursor and the left stick walks while the inventory
  is open. Not while an item is being picked, nor in the bag as a window, as the game holds the hero then.
- With the better soundtrack on, picking an item up sounds like putting one on.
- The chat begins as far from the left edge as the turn list.

### The classic toolbar, quickslots on a controller, and food and healing for a party

- The toolbar is the game's own again, with six slots. "Extra Quick Slots" in Interface Settings adds up to six more, and
  "Quick Slots" says whether they are stacked or in one long row. What does not fit in a long row goes on in the next.
  `SlotBar` holds both choices; the wheel has as many parts. Items in slots that are not shown stay there.
- L1 and R1 mark a quickslot with the corners the inventory has, and go only through the quickslots. They went through
  search, wait and inventory as well: with two rows that was between slot 6 and slot 7, and on the small interface
  the second press was already the inventory, where Select opened the bag instead of aiming.
- Select on a wand or something to throw aims at the enemy picked, or the nearest; Select again fires, there or where the
  right stick has put the cursor. The slot is marked again afterwards. Two faults went with this: Select held for half a
  second asked for another item, and the next press put that in the slot; and a second press that came
  before the hero had finished a step called the shot off. It now counts, and fires as soon as aiming begins.
- The wheel uses the item on Select, or when its button is let go while the stick has pointed at something, however short that was.
- Loot: food did not grow with the party and healing potions grew slower than it did, so each hero found less than
  alone. Both now grow by one and a quarter for each hero after the first (`PartyLoot.NEED`), on floors and from enemies.
- `gradlew stage` keeps the logs in `run/game`.
- Checks: `SlotBarTest`; `rules` and `net` for the loot; in windows, on both interface sizes: wand and knife from the row,
  the wheel and the inventory, twice in a row while walking, aimed by hand, and from the second row.

### Waiting for players

- An empty server shows "Waiting For Players" instead of sending the first player straight down. The others press Ready,
  and the first player, usually the host, has Start Game, which works once all of them are. If they leave it goes to the next.
- Everyone goes down together, and the first floor is stocked for as many heroes as start. It was made for the first alone.
- It is the same for a saved game and for a server everybody had left. A game that is on is joined as before.
- The address for friends is in the chat there; it was only shown in the dungeon.
- Protocol 8: `Party` says whether the lobby waits and who is ready. Everyone has to update together.
- Checks: `WaitCheck` (part `wait`).

### Operators, the chat, and throwing without a break

- The host can send players away in the waiting screen and the lobby, or with `/kick NAME` in the chat at any time.
- A dedicated server has operators, as Minecraft does: `op NAME`, `deop NAME` and `ops` in its console, kept in `ops.txt`. They
  get the same buttons, and the console's commands in the chat, except `stop`. Protocol 9.
- The chat of the waiting screen is three lines higher where the screen allows, and the mouse wheel goes back in it. A new line
  does not move what is being read. "Chat History" in Interface Settings keeps 50 to 500 lines, 100 to begin with.
- "Auto-Select Similar Item" in Control Settings, on by default: when the item of the marked quickslot is used up, the next slot
  with the same item is marked, or else one of its kind (thrown weapons, bombs, potions, scrolls, stones, seeds, food).
- Select pressed again and again, less than a second apart, goes on throwing at the same enemy or spot, also with the next
  weapon. After a pause it aims first, as always. Wands always aim first, to save charges. What takes over and is
  not thrown is not used by the same burst of presses.
- Fixed: a quickslot key pressed while the last item was in the air opened the window to pick another item.
- Windows with tabs are one colour throughout: the darker rim inside them and the shadow on the tabs are gone.
- Checks: `NextSlotTest`; `console` and `wait` for operators and the host; in windows for the rest.

### Items without stopping to sort them

- "Chat History" in Interface Settings is now how many lines stay above the last one in the dungeon before they fade out: 1 to 6,
  3 to begin with. The lobby's chat always keeps 100 lines to scroll back through.
- A quickslot that runs out of weapons to throw, bombs or food takes others of the kind from the bag, unless another slot has
  some (`Refill`). When the first item is back it gets its slot again. Never potions, scrolls, raw meat, junk or
  what is known to be cursed. "Refill Quick Slots From Bag" in Interface Settings, off by default.
- What a hero threw comes back to them from the cells beside them too. Nobody else in the game can take it, and it looks faint to them.
  Dropping it gives it away, and what a player who has left threw is anyone's. The owner is in the item's own save
  (`Thrown`), so no message changed.
- A box by the portrait shows what Heal takes next, and pulses red below a third of the health. Holding Heal (V, or L2) opens a wheel
  of everything known to heal: Select or letting go uses it, Attack or a right click makes it the quick heal, Back cancels.
- The bag is sorted by kind, better things first. "JUNK" on an item marks it with a coin and puts it last; shopkeepers have "Sell All Junk".
- Fixed: a friend who got their backpack back after a fall was drawn without armour in the other windows (`Carried.merge`).
- Checks: `LogFadeTest`; `choices` for owners and junk with two players; `solo` for healing, order and armour; in windows for the rest.

### A button for everything that is thrown or shot

- R2, or B on the keyboard, takes the current ranged item in hand and locks on; pressed again it throws, as Select does. Pressed on quickly, thrown
  weapons and the bow go on at the same enemy. Held, it opens a wheel of everything ranged in the bag, in a quickslot or not:
  bow, thrown weapons, staff and wands, bombs, and the potions the game itself throws, once they are known (`Ranged`).
- The wheel never throws by itself: Select or letting go aims, Attack or a right click only makes it the current item, Back cancels.
- The hero cannot walk while aiming, and the stick only called the shot off. Now it goes to the next enemy that way (`TargetStep`), also
  for items from a quickslot. The first enemy is the nearest one the stick pointed at in the last second. The right stick
  still aims by hand. On the keyboard the movement keys pick the enemy, for the ranged button only.
- The enemy that would be hit has four gold corners and its name (`LockMark`). They are grey with "No Clear Shot" when something, or a friend,
  is in the way. The original's small crosshair is hidden meanwhile.
- A second box by the portrait shows the current item, faint with nobody in sight. When it runs out another thrown weapon or the bow
  takes over, never a wand, bomb or potion. Messages wrap before the boxes where they are side by side.
- Next enemy moved from R2 to R5, and Previous enemy has no button to begin with. Saved layouts follow only where both were still as they came.
- No change to the protocol.
- Checks: `TargetStepTest`, `PadMapTest`; `solo` for what is offered and what comes next; in windows on both interface sizes, alone and with
  two players, for the rest. Not yet with a real controller.

### Smoother controls

- All of this is the **Modern** preset. **Classic** is what everybody starts with, and there everything works as it did before: the same buttons, tips,
  pause menu, cursor and view (`Controls.modern`, "Preset" in Control Settings). Each preset keeps its own button layout; Modern begins as a copy
  of Classic's.
- With Modern the quick menu leaves the cursor on the slot only for what is aimed, so that Select does not use a second potion or scroll by accident.
- R3 in the dungeon uses the class ability. Menu (Start): a tap pauses, holding it switches Auto / Manual. View (Select): a tap opens the hero's window,
  holding it the journal, at the page that flashes if one does. All of it belongs to the actions that had those buttons, so saved layouts need no change. `TapHold` is the one
  place that tells a tap from holding; Heal, Ranged and Inventory use it too.
- An ability pressed while the hero is busy, on the keyboard as well, is kept and used when they are free (`QuickKeys.ABILITY`). A guest's goes to the
  host, which waits by itself.
- The view slides just far enough to show the enemy that is locked on when it is off the screen or behind the interface, and goes back a second after
  aiming ends (`Reveal`, `TargetView`). Not with the mouse, and not once the player has dragged the view.
- "Sticky Aiming Cursor": aiming by hand, the cursor goes at 45% of its speed over an enemy. It is never pulled anywhere. On by default.
- With Modern the cursor is only there for aiming and in the inventory. Elsewhere the stick has to be pushed for a second, so that pressing R3 does
  not bring it up, and it goes away after two seconds without moving.
- With Modern every menu screen shows at once which button is marked, and so does the title after the tutorial with either preset.
- With either preset the mouse's pointer is only there for whoever uses mouse or keyboard (`MousePointer`). Any button or stick of the controller
  hides it, and moving or clicking the mouse or pressing a key brings it back at once. The window hides it: a see-through picture is a black square on Windows.
- What the controller is on in menus and windows has white corners, as in the inventory (`Corners`), and no longer a yellow frame. The mouse has them too,
  on everything that can be clicked: menus, windows, links, and what lies over the dungeon (`Focus.hover`).
- The picture of the controller has both presets at the top: a click, or holding Select, switches and shows the other one at once. The tutorial begins
  with that picture, and no longer asks before it. The settings have it too, beside the preset button they already had.
- The items in the boxes for the quick heal and the ranged button are never faded, just like in the quickslots. With the full interface and enough
  room the first is right of the portrait's bars and the second left of the quickslots, like L2 and R2.
- While no ability is ready, the ability button of the Modern preset uses the item of the class (`ClassItem`): cloak, holy tome, staff or bow. A busy
  hero uses it as soon as they are free. Warriors and duelists have no such item.
- The tutorial and the guide say that things are picked up by walking over them in real time, and with the select button otherwise.
- New Game and Menu on the game over screen can be reached with the direction pad or stick and pressed with the select button (`GameOver`).
  With the Modern preset New Game is marked by itself, a second after it appears.
- The Gameplay tab is the first one in the settings, and the one they open with. Language is the last.
- The controller picture has Classic and Modern at the bottom in the middle, above "Hold A to swap".
- The attack mode is Auto or Manual. Off is gone; a saved Off, or one from a player with an older version, counts as Manual.
- Every game and the tutorial start with the full-size inventory closed (`InventoryClosedMixin`). Once open, it stays open from floor to floor.
- Quickslots 11 and 12 have the keys - and =. The game's zoom moves to [ and ], and to - and + on the number pad.
- The menus can be used with a controller again after a dungeon. The game's loading screen forgets every key listener, and `MenuNav` only registered once.
- The exit button on the title asks before it closes the game when a controller is in use (`Quit`). With the mouse it closes at once, as before.
- Vibration: a light tick when another enemy is locked on, two short ones for nothing to throw, an empty wand or no clear shot (`Feel`).
- "Step Speed": how fast a held stick or D-pad goes from one thing to the next. The middle is how it was.
- Checks: `TapHoldTest`, `RevealTest`, `PadReaderTest`, `PadTipsTest`; `engine` for the ability; in windows for the rest. Not yet with a real controller.

### The controller, with what each button does

- "Show Controller" in Control Settings: the player's own kind of controller, one of eight, with a line from
  every button to what it does. Pages for the dungeon, aiming, the inventory and the wheels. For both presets, and always the player's own layout: what
  they have changed is green, what does nothing is faded.
- Whatever is pressed lights up, so it also shows whether a button works. L1 and R1 change the page (the D-pad on a GameCube controller),
  holding Back closes it, and clicking a label changes its button.
- Smaller screens get the words in two columns below the controller, or alone.
- Drawn in code (`PadShapes`, `PadArt`), without the desktop classes of Java, which the game's own Java may not have. `PadWords` has the words,
  `PadSheet` the places.
- Checks: `PadSheetTest` for every controller, page and preset, and that the tips at the bottom of the screen name nothing that is missing here; in windows for the rest.

### Extra quickslots to begin with

- Whoever has never chosen gets one long row with as many extra slots as fit on their screen then, up to six (`SlotRoom`, `SlotBar.begin`). The number is
  kept, so that no item is lost from sight when the window gets smaller. A choice made before stays.
- Known, and older than this: `quest` fails about once in 25 runs, when the question at the ladder to the mine does not come.

### The tutorial

- Every mod teaches its own part: a class named under `spdcoop-tutorial` in its `fabric.mod.json`, which implements `TutorialPart` (`api/tutorial`). It has
  lessons, pages, tips, and perhaps a question to ask first. No mod knows another's, and one that is not installed is not mentioned.
- The title screen asks "Play The Tutorial?" if a mod that `asks()` has something new: real time, controller and co-op do. "Later" asks again the next time the
  game starts. Connecting a controller for the first time asks once more. Later on it is "Play Tutorial" in the Gameplay Settings, outside a game.
- With a controller connected, the first question is Classic or Modern. Lessons and texts go by the answer, by the player's own buttons, and by what was
  touched last, controller or keyboard (`Buttons`).
- The practice room (`Practice`, `PracticeLevel`) is a game that never happened: `NoTraceMixin` stops all writing of files but the key bindings, and badges and
  journal are read again afterwards. Nobody dies there. The box at the top says what to do; "Skip" is also in the pause menu.
- The journal's Guide has the pages of every mod below those of the game. They are not in the game's `Document`, which decides what lies in the dungeon.
- "Tips During Play": one line in the log the first time something is useful, once ever and at most one a minute. Whoever has done the lesson gets no tip.
- Checks: `CourseTest`; `tutorial` for every mod's part, and that all files are the same after practice; in windows both presets, the keyboard, and an
  installation with only some of the mods. Not yet with a real controller.

### The co-op part of the tutorial, with bots

- Two bots, Mira and Tobin, show what playing together is like, and then the player does it: the lobby, watching a friend, shared experience, loot, helping
  up, being helped up, AFK and the chat. "Play Tutorial" asks for everything or only co-op, and the Multiplayer window has a Tutorial button.
- It is a real game: the window starts its own server with `spdcoop.practice`, for this computer only, with a random password, on any free port and without a
  saved game. The bots (`server/practice/Bot`) join over the network and can do nothing that a player could not. No change to the protocol.
- `Director` runs the scenes between two beats: what is asked of the bots, and the rats and things put on the floor. The window writes `SCENE name` to the
  server and is told `SCENE STEP name n` and `SCENE DONE name`; `CoopLessons` has the words. Everything the bots do has a time limit (`Script`).
- If the server does not start, the two pages to read take their place. Its output is in `logs/practice.log`.
- Checks: `ScriptTest`; `coop` plays every scene, and skips each at four different moments; `tutorial` for the files. In windows: the
  lobby and every scene, with keyboard and mouse at both interface sizes and with a controller; the pages when the server is stopped as it starts;
  closing the window in the middle, which ends the server too; a run played alone afterwards.

### Fixes from playing together, 2026-12-24

- An item, throw or ability asked for in a network game waits for the hero in a place of its own (`Player.order`). A held stick asks for steps many times
  a second and used to take its place, so that a heal was lost. Walking now waits behind it.
- A hero who falls again before they have their backpack back leaves no second one, and the first stays where it lies. It used to move. Nothing goes into a
  bag until the backpack is found, so there is never anything more to lose.
- With attacks by hand, a click or the cursor on a friend within reach strikes them (`NetGame.strike`, sent as the target; an older host ignores it).
  Walking into them, a held attack and Auto never do. Throws and wands already hit a friend they are aimed right at.
- The game's own end screen came up whenever the dungeon screen was made anew with a fallen hero in it, as after a resize. Not in a network game any more.
- A fallen player goes from friend to friend with L1/R1, L2/R2, the D-pad or the left stick. The tips show L2 and R2.
- What a hero threw is not picked up from the cell beside if it lies in a door, which it may be holding open.
- Modern: the cursor shows after 0.1 s of its stick. The pause menu is the game's own again.
- A minimised window has no pixels, and the game made its texts in size 0: "No cap character found in font", and empty names later (`PixelScaleMixin`).
- A controller SDL doesn't know that was made for the first Switch counts Y, B, A, X, so A and Y were swapped (`PadNames.switchOrder`).
- Switch 2 controllers on a cable: SDL needs libusb for them, which the build takes from the pyOCD project's package, by its checksum (LGPL 2.1, unchanged).
  They do not work over Bluetooth. Not tried with a real one.
- A well of awareness broke the floor for everyone on it, as its effect was added to nothing on a host without a window. And what landed on a hosted floor
  pressed nothing: wells ignored it, traps stayed set and doors shut (`LandedMixin`). Both are as in the original now.
- The Tengu's fight stopped for good when he was half beaten: `PrisonBossLevel` clears the enemy marker of the screen, which a host has none of, so he was
  gone and the floor stayed shut. A saved run that is stuck there goes on in the hallway (`TenguFightMixin`). Whenever he rebuilds the floor, heroes who would be
  inside the rock join the one who set it off. The Dwarf King's door waits for everybody too (`KingDoorMixin`).
- `boss`, `bosses`: two heroes play all five boss fights to the end.
- The rot lashers of floor 7 heal, notice and strike as often as turn by turn: the original's own, meant to be gone round or burned.
- Checks: `net`, `fall`, `choices`, `solo` (`lasher`), `PadReaderTest`; in windows striking, falling, watching, a resize and a minimised window.

## Splitscreen. Done 2026-12-24, on branch `splitscreen`

- Multiplayer, Splitscreen: up to four players on one computer. Pressing A on a controller sits its player down; each has a name, a hero and a controller of
  their own. The first may use keyboard and mouse. Two players: above and below, or side by side.
- The game can only show one hero, so each further player is the same installation once more, with its own
  folder (`spd-coop-p2` to `p4`). They join over the usual connection, so the lobby, Ready, Kick and chat treat them like anybody else, in a game hosted here or elsewhere.
- The first window reads all controllers and tells the others what theirs does (`LocalPads`, `PadLine`). They end when its pipe closes. When one leaves, the rest share the room.
- On Windows all are parts of one window (`Frame`, `Win32`): dragged, resized, minimised, switched to and closed as one. Elsewhere, or with `SPDCOOP_SPLIT_APART=1`,
  each has a window without a frame beside the others. Fullscreen and sound can only be set by player 1.
- GLFW in another process crashes on player 1's window, so the others read their messages by themselves (`SplitPollMixin`).
- Only the first player has music and makes sounds. The others send theirs there, and what several of them hear is played once (`Ears`).
- A keyboard for controllers (`PadKeyboard`) opens for every text box: names, address, port, password, chat, item names.
- Moving a window inside a click brings new input into the list being read, which crashed the game. `SplitWindow` waits for the end of the frame.
- The lobby starts a controller on Ready or Start Game (`MainButton`), and goes back to it once it can be pressed.
- Joining later: in a hosted or joined game, its lobby, or a run played alone, the menu button on another controller joins; any other button says so.
  `WndJoin` then offers the characters last played here, those of this run first, or a new one.
- In the menus any controller will do. From the start of a game each belongs to its player, until they leave or are back at the menus. Only a player without
  one, or whose controller is gone, can be given another: A on it, after the hint. What a pretend Xbox copy repeats does not count (`Knock`).
- A character belongs to its name, not to the player's number (`People`, `Identity`): player 2 of last time can be player 4 now.
- A run played alone (`TogetherScene`, `SoloRun`): it is saved, copied to `before-coop`, and goes on in a server of its own. That keeps the slot up to date, so its player can
  go on alone afterwards; the others' heroes wait in `coop-gameN.dat`. Not for daily runs and challenges. If player 1 lies fallen when they leave, the slot is as it was before that.
- Developer keys: F9 goes on to the next of four pretended controllers; `SPDCOOP_SPLIT_SCREEN="x y width height"` is used as the screen.
- Checks: `split`, `alone`, `SplitTest`, `EarsTest`, `KnockTest`, `PeopleTest`, `KeyGridTest`; in windows two, three and four players, hosting, joining another host, playing, leaving, closing,
  joining later, coming back as another number, from a run alone and back to it, and fullscreen. In a hidden test window the first player's part stays white; on the screen it does not.

### Like Minecraft's console edition, 2026-12-24

- Two players have the upper and the lower half. "2 Player Split-Screen Vertical" in the first player's Display Settings puts them side by side, also during a game.
- Three have a quarter each, and the last quarter is black. Whoever joins takes the lowest free number, and the parts go by the numbers.
- The Splitscreen window has four fields where the parts of the window will be: A joins, A again goes on.
- Any button on a free controller shows "Press Start to join game" in a small panel, and Start then joins. So Start alone takes two presses.
- Everybody's name is at the upper right of their part. Players 2 to 4 have "Exit Game" in their pause menu, which closes their part.
- A small window grows for two players (`Panes.roomy`), and is as before afterwards, unless it was moved.
- Not known of the console edition, so left as it was: what it says when a controller is unplugged. Its two presses of Start are from one guide only.
- Splitscreen needs the controller mod. Without it the button, the setting and joining later are not there.
- Checks: `SplitTest`; in hidden windows the four fields, two and three players, leaving, and the switch during a game. The growing window only by its test.

### Together with main and the tutorial, 2026-12-24

- The branch has main's new sounds and the tutorial with its bots. The hints for the better soundtrack (`SoundCue`, `DropSound`) reach player 1's window from
  the others like any sound. From another floor the game's own sounds are kept, and the hints are left out.
- Nobody can join with another controller while the tutorial is on.
- On a narrow screen the boxes for healing and throwing lay over the upper row of quickslots. They end before it now.

Not checked: real controllers, vibration, sound by ear, slower computers with four players.

### Mods that need others, and Enhanced Audio, 2026-12-24

- Splitscreen is a mod of its own (`splitscreen/`). It needs the co-op mod and the controller mod. The co-op mod knows only `LocalPlayers`, which does nothing without it.
- `Requirements` in the loader reads every mod before Fabric does, and leaves out those that need one that is not there, also by way of another. The co-op mod needs real-time combat.
  The game says so once when it starts (`WndNeeds`), the list of mods has "Off. Needs ...", and the title screen counts them. A server prints it.
- Without `api` or `base` nothing of ours could say so in the game, so the loader does, and ends. A wrong version is still Fabric's to report.
- The names of the mods are in their `fabric.mod.json`. The loader has them too, for those that are not there; a test compares them.
- The better soundtrack is the Enhanced Audio mod, with "Better SFX", "Better Ambience" and "Better Music". Whoever had it on has all three on. The folder and the id are as before,
  the file is `enhanced-audio`. The hints about sounds (`SoundCue`, `DropSound`) stay in `realtime/`, because a host sends them.
- The dungeon's quiet and the drips are ambience; the menu, the pieces that come and go, the boss and the piano on the way down are music.
- "Ambient Volume" works, and is only there with that mod. It begins where the music's volume was, and Mute Music does not mute it.
- Test windows play to no sound device (`ALSOFT_DRIVERS=null`), whatever their settings say.
- Checks: `RequirementsTest`, `ModsTest`, all headless parts; in hidden windows without real time, controller, co-op and enhanced audio, three players, joining a run alone, and each switch. Not by ear.

### Multiplayer finished (branch `finish-multiplayer`), 2026-12-25

- `Rules`: what a host or `server.txt` can change. `Respawns`, `QuestRewards`, `BossHealth` and `Refill` carry them out. Every number is in
  `docs/07-multiplayer-scaling.md`. The Rules button is on the Host page; a chat line says what is not as usual.
- Two windows at the Ghost can no longer give the reward twice. Who has been rewarded is saved with the hero.
- The public dungeon makes a boss's floor anew once everybody has left it, rather than put a boss back among the heroes: their fights change the floor.
- A run won together is in each player's rankings and earns the badges for winning (`WonRun`). `Ended` brings the run's statistics.
- Order 11 and 12: a window covers the dungeon there, or no longer. The host stands still for a player who is there alone.
- Holding Back opens the chat with modern controls, with the keyboard for controllers. Classic is as before. "Chat" can be put on any button in both.
- The game's congratulations after a first win were behind our Multiplayer button.
- Protocol 10. **Everyone has to update together.**
- Checks: `RulesTest`, the headless parts `scaling` and `public`, more in `end` and `alone`; in hidden windows the rules, a run won and its badges, and
  the chat with a pretended controller. Not by hand: a public dungeon over a longer time, and whether the pace of enemies is right for a party.

### What the mods cost (branch `performance`), 2026-12-25

Measured in the same short run (title, standing, walking, ten rats, the bag) with the plain game, each mod alone and all of them. A frame at 60 a second has
16.7 ms. No mod came near that all the time, but two made single frames long.

| | plain game | all mods before | all mods now |
|---|---|---|---|
| the window's own work per frame, walking | 0.02 ms | 0.18 ms | 0.13 ms |
| whole frame, walking (median) | 0.5 ms | 0.75 ms | 0.70 ms |
| garbage per frame: standing / walking / bag | 1 / 2 / 2 KB | 22 / 48 / 38 KB | 7 / 12 / 7 KB |
| longest frame, walking | 0.9 ms | 12.6 ms | 3.5 ms |
| longest frame after the title, enhanced audio on | | 24 ms | 7 ms |

- Real time: the plain game has its rules on a second thread, here they run with the picture, so part of the difference is the rules themselves. `WarmUp` loads
  the classes of the first blow beforehand. `Glance`: who is in sight is looked up when somebody has moved, else once a turn and not five times. Key names,
  names in the list of moves and the places of texts are only worked out again when they change.
- Controller: nothing is copied any more to read the buttons. A mouse that rests on nothing looks ten times a second for something under it.
- Enhanced audio: `Unpacker` gets the short sounds ready beside the game, and the drips are cut there too. **A new short sound has to be named in it**; a test says so.
- Base, drop amount, quickslots, shopkeeper, server, client and splitscreen cost next to nothing. A server with players takes a few percent of one core.
- Not measured: a slow computer, and several players' windows at once.

### One jar for everyone (branch `brandon`), 2026-12-25

- `./gradlew releaseJar` packs the `lib` and `mods` jars unchanged into one jar. `launcher` (Java 8, so that an old Java can say it is too old) finds a newer Java if there is one,
  and unpacks into a folder named after the contents. A lock beside it says that it is in use, so an update never takes it from a running game.
- `Launch` asks (`Picker`, `StartWindow`) and starts the game as a second process. A Mac needs that: the game wants the first thread, Java's own windows want it free. Exit code 75 starts it again.
- `ModChoice` keeps what is **off** in `config/mods-off.txt`, so new mods start on. `api` and `base` cannot be off, or the original's saves would be used.
- Hosts and further players' windows are started by `Child`, with the mods this game runs with and not those chosen for the next start.
- The line with the number of mods is in `base` now (`ModsLineMixin`), since the co-op mod can be off.
- A run saved with all mods loads with none. Only a shopkeeper who is fighting is gone then; the list says so before.
- Found on the way: a run with an angry shopkeeper could not be opened to others, because `Region` asked a hero who was not there yet.
- Checks: `ModChoiceTest`, `UnpackTest`, `JavasTest`, `SdlLibraryTest`; headless parts `without` (each mod off, and all) and `sdl`; the jar under Java 8, 17, 21 and 25;
  in hidden windows the first start, switching by mouse and controller, Restart Now, saved runs, split-screen.
- Java does not draw its windows off the screen, and does not hear posted clicks there. The buttons of `Picker` were pressed from inside.

### The game can be downloaded, 2026-12-28 (branch `brandon`)

- `Picker` has Download beside Browse as long as there is no game (`Download`). It gets the one official jar from its maker's release page, only when asked to,
  and keeps it only if the SHA-256 is right. It goes beside the release jar, or into `game` in the launcher's folder where nobody may write there.
- `Picker` looks for the game again every 1.5 seconds. It used to look once, before a download by hand had finished. A jar that cannot be read no longer ends the search.
- Back on the title asks again on a controller. Esc still does nothing there.
- Checks: `DownloadTest`, `GameLocatorTest`; the picker off the screen with a real download, a game that is put there later, and closing it halfway;
  Back, Esc, Stay and Quit on the title in a hidden window. Not with a real controller.

### Apps with their own Java, 2026-12-28 (branch `brandon`)

- `./gradlew releaseApp` makes an app of the release jar with `jpackage`, as the original game does, for the system it runs on. GitHub makes all four
  and tries them, beside the jar, which is now called `-Java.jar`. `distWindows` is gone.
- Its Java keeps `bin/java`, unlike the original's: the launcher starts the game, hosts and split-screen with it.
- `Places`: an app looks for the game in its own folder and the one around it, and downloads it into the launcher's folder, so that a newer app finds it.
- The icon is drawn by `tools/Icon`, since the repo holds no pictures.
- Each push to `brandon` that passes replaces the pre-release `preview` on GitHub. `UpdateCheck` asks for the latest full release, so it never sees that one.
- The Mac's app is signed by nobody (`codesign --sign -`), but whole: a Mac calls it damaged otherwise. A Mac takes no version 0.x, so inside it is 1.0.

### The Tengu, ankhs and AFK, 2026-12-28 (branch `brandon`)

- The Tengu's traps are laid for the hero the rules are about, and that is the first of the floor when he jumps. If that one was AFK outside his cell,
  the floor broke and everybody on it was sent out. Only somebody inside counts now (`TenguTrapsMixin`).
- Who comes back from AFK and cannot walk to the boss any more is put beside a friend in the fight, or beside the boss if nobody is left there
  (`Room.fightWithout`). It holds for every boss floor that is sealed. Nobody is put onto a trap.
- Ankhs work at every stage of his fight, also when he rebuilds the floor while the window is open: `ankh` (alone) and `ankhs` (two heroes).
- `net` looked at the cells of a search before a window had heard of them, which failed once on GitHub.
- Checks: `afk`, `ankh`, `ankhs`.

### What goes into a slot, and the red place of a duel, 2026-12-31

- Nothing asks "an item or an ability" any more. A quickslot, and a controller's button, open the bag at once (`SlotPick`). The ability of the
  hero's subclass is in no bag, so its button stands at the right side of the window (`BesideBagMixin`, `PickTag`), or at the left
  side of the inventory at the bottom (`PanePick`). The one at the side of the screen is gone for as long. The controller goes there like to any slot.
- A gladiator's moves and a monk's abilities open the game's own list, with what each does (`WndAbilityPick`). The last entry is the whole list.
- Each of a monk's abilities can lie in a slot or on a button (`AbilitySlot.monk`, `MonkMoves`). The host is asked by name, as for a combo.
- A duelist's weapon goes there from the bag, and nothing else is offered for it. A champion's trade is not offered: she holds down the slot of
  her second weapon, and it is her first (`Trade`). Both stay in the slots where they were (`SpellSlots.trades`). A right click still opens the bag.
- "Use The ... Ability Now" crashed: it sent a key while the game went through the keys of that frame. Such a key waits for the next frame now
  (`GameKeys.busy`, `KeysInTurnMixin`).
- A Challenge puts a red filter over the duelist's whole screen until she returns (`DuelVeil`). Only her window
  has it. Whoever stays on the floor sees smoke where she and her enemy were.
- After a Smoke Bomb or any other jump, what was seen from the old place stayed lit in a player's window: `Dungeon.observe` only draws what is
  near anew. All of the fog is drawn again now when the hero did not just take a step (`NetGame.jumped`).
- The ability button of every subclass that has one is always there (`ComboTag`, before only a gladiator's): grey and with its number while there is
  nothing to use it for. In a network game it kept the last number instead of going to 0, since only the host's rules take it away (`Carried.readSelf`).
- A time bubble ends after 7 turns of 0.75 seconds, whatever the hero does (`TimeStop`). It went by their actions, so one who stood still froze everybody
  for good. The hourglass takes a turn for each 0.75 seconds of doing nothing while friends are on the floor.
- Death Mark locks on to enemies who have no mark yet, as long as one is in sight (`Range.unmarked`). It stayed on the last one before.
- Checks: `solo` (slots, trade, the red filter), `duel` (a monk's abilities by name, the smoke), `coop` parts of `ClassCheck` (the lists).
- Not seen in a real window yet: where the button beside the bag stands on small windows, and the red filter.

### One journal for everybody, 2026-12-31

- The Adventuring Notes belong to the run: the host keeps and saves them, and sends them with the bags. What anybody finds was shared already.
  What kind a floor is was not, since the game writes that down with the screen (`Room.feeling`).
- Notes that players write go to the host now (`Order.NOTE`, `CustomNotes`) and from there to all, who can change and delete them. Before, the next
  news of the bag wiped them. There is room for 20 instead of 5.

### Leaving the body, 2027-01-01

- While somebody picks a place by walking (Smoke Bomb, Sneak, Dash, Flash), their body stays where they stand, and what walks is as pale as somebody
  invisible (`StepAim.soul`). It is over when time goes on. Friends see only the body, as before.

### When a rule breaks on a host, 2027-01-01

- A creature whose turn ends in an error loses that turn, and the game goes on (`RealTime.skip`). Before, it ended for everybody on the floor.
- Any other error still puts the players of that floor out, but the floor is kept as it was. It was thrown away and made anew, so a crash in the imp's vault
  brought back all its enemies, beacons and loot. Only after the third time without a good minute in between is it made anew (`Room.breaks`), or nobody could go on there.

### A skeleton in the imp's vault ended the game, 2027-01-01

- An enemy of the vault that walks within 6 tiles of a hero and out of their sight leaves a shadow, which is a second picture of it. On a host the skeleton's
  divided by zero, and everybody was put out, again each time the run was opened. `MobPictureMixin` gives out a stand-in instead. The run itself is unharmed.

### The flail, 2027-01-01

- One press sets a flail spinning, and it goes from 1 to 3 by itself, a turn each, and stays there until it hits somebody or is put away (`FlailMixin`,
  `FlailSpinMixin`). In the original each spin was a press and all was lost 3 turns after the last. The number on the effect is the spins now, no longer the turns left.

### Readied moves, 2027-01-01

- Whatever is readied takes the place of the next attack: a duelist's weapon abilities, a monk's flurry and kick, Smite, and a gladiator's moves as before.
  Only Lunge and Spike still go to the first enemy in reach, as they need a tile in between (`Range.gap`).
- A first blow by a click was an ordinary one all the same (`HeroMixin`), for the gladiator too. A monk with a spear lost her kick on an enemy two tiles away.
  A lunge with no free tile to land on was lost. A greataxe's Retribution is not readied above half health, where it does nothing.

### What abilities say about themselves, 2027-01-01

- Every ability, talent and spell that works differently here is described as it is, in `realtime/.../spdcoop/words.properties` (`Words`, `WordsMixin`).
  A line can say something else with other players in the game. Whoever changes how an ability works changes its line there. English only.

### The debug room's menu, 2027-01-01

- A controller stays on what was pressed when a window of the menu comes back, also after Back (`WndQuestion.again`). The buttons no longer move with the text.
- Enemies are normal, attack (they stand still and attack), passive (they walk around and go after nobody, `DebugPassiveMixin`) or frozen. They begin as normal.

### Time stands still for the fight only, 2027-01-01

- While a hero picks a place for a Smoke Bomb, Sneak, Dash or Flash with friends on the floor, time stands still only for the hero, the enemies in
  their sight, and every friend who sees one of those (`Held`). Without an enemy in sight nobody waits. An enemy who walks into sight stops there.
  Whoever is held must not be hurt either, so enemies who see them, or whom they see, are held too, and so is a gas they stand in. Sleeping enemies count.
- What a friend asks for in the meantime waits as well. Before, one item could still be used. Alone on a floor everything stops as before.
- There are always 5 seconds (`StepAim.SECONDS`), also alone and in a game without others. It was two minutes alone, and a friend who came in then could have waited for that long.

### The pages of the title screen, 2027-01-01

- Support the Game, News, Changes and About are about Pixel Dungeon Together (`client/Pages`, where all of their words are). Support asks for support
  of Evan, with a button to his Patreon, as there is none for this project yet. News and Changes are empty. About names Aiden and Brandon above the
  game's own credits, which are all still there.

### The title, 2027-01-01

- The title screen says Pixel Dungeon Together (`client/Title`, `spdcoop/title.png`), drawn by Aiden from the letters of the game's own title. The
  tall one for narrow windows has the same letters in three lines, and is drawn smaller where it is wider than the window. There is no green glow, and no green fires. The app and the window are still called as before.
- `RepoRules` refuses pictures. It lets this one file through, by name, and still compares it with the game's files.

### The notes of every floor, 2027-01-01

- The page of Adventuring Notes only listed floors down to the deepest one of that player, so whoever stayed on floor 1 had the notes of all others
  but did not see them. The host says with the bag how deep anybody has been, and the page goes down to there (`QuestLog.deepest`).

### When the time in stopped time runs out, 2027-01-01

- With a friend on the floor there are 5 seconds to pick the place for a Smoke Bomb, Sneak, Dash or Flash, and alone two minutes. Then the hero goes
  where their picture stands (`StepAim.landing`), or to the last place before that if somebody is there. It was called off before. The window says
  where that is, so the host waits 1.5 seconds longer for it (`Questions.ARRIVES_MS`) and calls it off only then.
- What walks there hovers (`Hovers`, and the game's picture of one who levitates), over holes as well, also for a Dash. Nothing is shown among the
  effects. Whoever picks a hole falls into it, but running out of time over one puts them on the last ground they crossed.

### To try with a real controller

1. Inventory: L2 and R2 go between quick items, worn and bag; L1 and R1 change the bag.
2. X on a bag item: into the first free slot; on an item in a slot: out. With all of them full: pick one to replace.
3. The same with "Item Wheel Only": the wheel opens to pick a part, all can be reached with the stick.
4. L1 and R1 go through the quickslots only, the top row and then the lower one.
5. Hold Y: quick menu. L4: nothing, unless it was given something. R3 in the dungeon: the class ability.
6. L3 in the inventory: examine, again to search. R3 there: Wait, and in a network game AFK and back.
7. Next to an enemy in a network game the "Wait" hint is faded.
8. R2: tap to lock on, left stick from enemy to enemy, R2 or A to throw, B to cancel. Hold R2 for the wheel. How fast a held stick steps.
9. Hold View for the journal, hold Menu for Auto / Manual. How strong the ticks feel, the sticky cursor, and Step Speed.
