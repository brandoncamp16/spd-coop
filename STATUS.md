# Status

Where the project stands: **the phase 5 screens and systems are built**, and of the co-op rules of
`docs/01-gameplay.md` shared XP and loot scaling are too. The faster respawns and the reward and boss
settings are not yet, and playable monsters are deferred to a batch of their own. Up to five players share a
whole run: many floors, falling and rejoining, saves, the ending, a lobby and a chat, a list of games
and a dedicated server for Windows. It has been played by scripts and bots only, so before Release 3
the other co-op rules come first, then people playing it; see the unchecked items below.

- Version 0.3.0 in the build, but **nothing has been published yet**: no tag and no GitHub release
  exists. The releases 1 (0.2.0) and 2 (0.3.0) named in the phase table are plan labels, not
  published downloads. The first published release is planned at Release 3.
- The plan lives in `docs/03-java-mod-plan.md` §8; the per-phase log of what was checked and
  what was learned is `docs/progress.md`. This file is the summary and the to-do list.
- Last updated 2026-12-23, with the reworked interface, quickslots and AFK.

## Plan and status of each phase

| Phase | Part | What it is | Done when | Status |
|---|---|---|---|---|
| 0 | — | Foundation: loader, api, headless testkit, repo rules, balance.json | The Windows game starts through the loader and plays as normal | Done 2026-12-20 |
| 1 | 1 real-time | Real-time core: clock, walking, attack modes, enemy timings | Floors 1 to 5 play in Auto and Manual | Done 2026-12-20 |
| 2 | 1 real-time | Real-time complete: per-second enemy counters, bosses, item timing | Bots finish runs with every class | Done 2026-12-20; the 0.2.0 release was never cut |
| 3 | 2 controller | Pad-only menus and windows, stick click as the Auto/Manual switch, highlight nav | A full run needs no mouse in all three modes | Done; the 0.3.0 release was never cut |
| 4 | 3 multiplayer | First connection: protocol, codec, transport, rooms, lobby, replica | **Two Windows players fight on one floor** | Done 2026-12-22; not released on its own |
| 5 | 3 multiplayer | Full multiplayer: many floors, rejoin, saves, command checks, public dungeon, playable monsters, lobby/chat/party screens | Five players split up, drop, rejoin and finish | Screens and systems built, and of the co-op rules of `docs/01-gameplay.md` shared XP and loot scaling. Respawns and the reward and boss settings are not built, and playable monsters are deferred. Five players finishing a run has not been played — **Release 3** planned here (multiplayer + dedicated server, Windows) |
| 6 | — | macOS and Linux: launch and runtime differences, controller drivers, packaging | All three systems share a room | One jar for all systems, with SDL for Macs, tried on GitHub's machines. Not yet played by a person on a Mac or Linux |
| 7 | 4 web | TeaVM build, browser graphics and sound, touch layout | A phone, a browser and a desktop finish a floor together | Not started — **Release 4** planned here |

## Phase 4, part by part

- **Part 1 — net module** (commit `89af31c`): protocol 1 per `docs/04-protocol.md`, 20 message
  records, and the strict wire codec (`Codec`). Done.
- **Part 2 — server module** (commit `03a9da2`): the room runtime per `docs/05-room-runtime.md` —
  `Server`, `Room`, `Globals` (swapping the game's statics), `Stands` (drawing stand-ins), plus
  the two-room headless check. Done.
- **Part 3 — players and transport** (commit `110ad43`, design in `docs/06-multiplayer.md`):
  - `net/WsFrame` — RFC 6455 framing, incremental parser, 14 tests.
  - `net/WsHandshake` — the HTTP upgrade, tested against the RFC's worked example, 14 tests.
  - `net/Deltas` — move/hp payload helpers reusing the codec's own varint writer, 8 tests.
  - `server/ws/WsConnection`, `server/ws/WsServer` — one socket and reader thread per player;
    accept and handshake, 27 tests.
  - `server/Session`, `server/Lobby` — one player's id/name/socket/inbox; join by name into a
    slot of at most 5, drop closes an empty floor, 7 tests.
- **Part 4 — protocol 2**: arrivals (`Delta` ADD), `Act` on a cell, the hero class in `Hello`.
- **Part 5 — rooms on the real-time engine**: every room has its own clock, and every player
  their own attack mode and attack button.
- **Part 6 — `GameServer`**: the host loop, joining and leaving, and `Broadcaster`, which sends
  what changed after each step. `ServerMain` runs it as a program of its own.
- **Part 7 — `client`**: the Multiplayer button and window, the replica of the host's floor, and
  `HostProcess`, which starts the server for "Host game".

### What works, and what does not yet

Works: up to five players on floor 1, walking, fighting in each player's own attack mode,
doors and grass, dying, leaving, passwords, and a clear message when the host closes the game.
Solo saves, the journal and badges are not touched by a network game.

Since then, in phase 5: items, searching, resting, talents, shops and quests, levels, and everything
that changes about the floor or shows on a creature, and every way from one floor to another. A fallen
hero gets up again, players who leave get their hero back, and the run is saved.

The run can be won together, with the Amulet's ending or by carrying it out. Friends have portraits with
health, experience and a compass, and can be watched. A hero belongs to the player who first took the name.
What one player can ask of the server is limited, and joining goes through a lobby with a chat. A kill's
experience is shared with the heroes on the floor, and potions, scrolls and food grow in number with the party.

Enemies come back within seconds once two play. The host or `server.txt` can have quest rewards, masks and crowns for each
hero, bosses that grow with the party, and a public dungeon where items, chests and bosses come back. A run won together is in
everybody's rankings. `docs/07-multiplayer-scaling.md` has every rule and number.

Not yet: a run played to its end by several people. Playing as a monster will be a mod of its own.

## After phase 4

- **Phase 5** (Release 3): a run played by hand with several people. Playable monsters come later, as a mod of their own.
- **Phase 6**: macOS and Linux launch and runtime differences, controller drivers, packaging
  scripts, Docker file, install guide.
- **Phase 7** (Release 4): TeaVM build, browser graphics and sound, speed; touch layout,
  loading page, browser test scripts. The browser-safe check on `api` and `net` (enforced by
  `RepoRules`) is what keeps the web client from forking the protocol.

## Modules

| Module | What is in it | State |
|---|---|---|
| `launcher/` | First part of the release jar: Java check, unpacking | Done |
| `loader/` | Finds and checks the game, teaches Fabric Loader to start it, leaves out mods whose requirements are missing (`Requirements`), and runs the games of a dedicated server (`Dedicated`) | Done |
| `api/` | Interfaces shared by the mods, incl. `HeroControl`; browser-safe | Done; grows with parts 3–4 |
| `dropamount/` | Dropping a stack asks how many. `DropAmount.drop` needs no window, for the server to call. Checked headless in `DropCheck` | Rules done; the window has not been seen on screen, and the protocol has no drop message yet |
| `base/` | Keeps modded saves apart from the original's | Done (phase 0) |
| `realtime/` | The 40-steps-a-second clock, walking, attack modes | Done (phases 1–2) |
| `controller/` | SDL 3 input, a button map the player can change, quickslots, bags, pad-only menus and windows | Done, not tried with a real controller yet. Since then button hints at the bottom of the screen and a wheel in place of the quickslots |
| `shopkeeper/` | Shopkeepers throw monsters out of the shop, and can be fought: stats and spells drawn from the region's own creatures. Checked headless in `ShopkeeperCheck` | Rules done; the menu button, sprites and spell effects have not been watched in a window |
| `splitscreen/` | Further players on this computer: their windows in one, their controllers, names and characters. Fills in the co-op mod's `LocalPlayers` | Done, not tried with real controllers |
| `soundtrack/` | The Enhanced Audio mod: better sounds, ambience and music, each with its own switch in the settings Audio tab, off by default. `Score` decides what plays, `BossWatch` follows a boss from what the window sees, `Speakers` plays several recordings at once | Rules unit-tested; not yet heard in the game |
| `quickslots/` | Up to twelve quickslots, stacked or in one long row, six to begin with; a mod of its own; the host needs it too | Done, not tried with a real controller |
| `net/` | Protocol 7, message records, wire codec, WebSocket frame layer and handshake, delta payloads; browser-safe | Done for phase 5 |
| `server/` | Room runtime, WebSocket transport (`ws/`), `Session`, `Lobby`, `GameServer`, `ServerMain`, the operator's `Console` and `Bans`, the no-window patches (`headless/`) | Done for phase 5, without playable monsters |
| `client/` | Multiplayer window, list of games, lobby, chat, hosting, portraits, watching a friend, and the picture of the host's floor | Done for phase 5 |
| `testkit/` | Headless game with bots; not shipped | Done; two players over real sockets added in part 6 |
| `tools/` | Repo rules checker, Windows launch test, local-model scripts and task specs | Ongoing |

## Carried-over unchecked items

From `docs/progress.md`, still open:

- A full run played by hand has never been watched; everything is covered headless or by
  scripted window runs. Live combat has not been watched in the window either.
- Bosses are checked for errors and stuck turns, not tuned or played by hand.
- Real-time difficulty (picked beside Start on the hero screen and kept with each saved game; also
  in Settings, Input tab): Normal, the default, slows down to turns of 0.75 s
  in a fight, one for one. Easy is always quick, has slower enemies and gives the hero three swings
  to each enemy attack. None of this has been watched in a window.
- Enemy item use: off by default per the plan, and not built. The original's enemies do not use
  items, so "off" is the current behaviour.
- Phase 3: the gamepad tab in Settings shows, but its rows were not exercised by hand; option
  sliders stay mouse-only, so the dead zone row needs a mouse or keyboard.
- Multiplayer has been played by script in two windows on one computer. Two computers and the
  Windows firewall prompt have not been tried, neither for hosting nor for the dedicated server. The
  windows work by pad, but typing a name, password, address or chat line needs a keyboard.
- The reworked interface has a list of things to try with a real controller at the end of `docs/progress.md`.
- The button hints, the wheel and the healing button have been seen with a keyboard standing in for a
  controller, never with a real one.
- Winning together is checked headless and its window was seen; nobody has carried the Amulet up through a whole dungeon.
- The dedicated server's first start, which asks for the game's folder, and closing its window have not been tried.
- macOS and Linux have only run on GitHub's machines. Sound, controllers, split-screen and the warning about an unsigned jar need a person with a Mac.
- Holding Shift at the start has not been tried with a real keyboard by a person.

## Gates

| Command | What it checks |
|---|---|
| `./gradlew verify` | Unit tests of every module, the headless play gate, and the no-game-files repo rules |
| `./gradlew headlessCheck` | Bots play the real rules with no window (deeper soak: `-Pdeep=10`) |
| `./gradlew runGame` | Starts the game with the mods |
| `./gradlew distWindows` | Builds the player download in `dist/` |
| `./gradlew distWindowsServer` | Builds the dedicated server's download |
| `tools/try-windows.ps1 -Game <folder>` | Starts the player download and checks the window |
| `tools/try-server.ps1 -Game <folder>` | Starts the server download with two games and types at it |
| `tools/two-windows.ps1 -Game <jar> -Steps "..."` | Plays host and joiner in two real windows, with pictures |

`./gradlew headlessCheck -Ponly=<part>` runs one part: `rules`, `net`, `floor`, `choices`,
`end`, `console`, `stairs`, `fall`, `gear`, `solo` or `engine`.
For a repeatable floor in a window check, set `JAVA_TOOL_OPTIONS=-Dspdcoop.seed=4242` first.
