# Protocol 6

The wire format for multiplayer. Compact binary, one message per WebSocket **binary**
frame. WebSocket is the transport from the start because browsers can use it later;
this document describes only the bytes inside a frame. The message records live in
`spdcoop.net.Messages`; the encoder and decoder are `spdcoop.net.Codec`.

## 1. Primitives

Every multi-byte integer is a varint unless stated otherwise. No padding, no alignment,
no endianness beyond the varint rules.

- **u8** — one byte, 0 to 255.
- **bool** — one byte: `0` false, `1` true. Any other value is invalid on decode.
- **varint** — unsigned LEB128. Seven data bits per byte, least-significant group first;
  bit 7 set means another byte follows. The shortest form is canonical: `0` is `0x00`,
  `127` is `0x7F`, `128` is `0x80 0x01`, `300` is `0xAC 0x02`. A value uses at most ten
  bytes; the tenth byte may be `0x01` at most (it carries the 64th bit). An eleventh
  byte, or a tenth byte of `0x02` or more, is overflow and invalid. A varint encodes a
  `long` by its 64-bit pattern, so a negative long becomes a large varint; decode must
  restore the exact pattern.
- **zigzag** — a signed value mapped to unsigned first: `encode(n) = varint((n << 1) ^ (n >> 63))`
  for 64-bit, `(n << 1) ^ (n >> 31)` for 32-bit. So `0 → 0`, `-1 → 1`, `1 → 2`,
  `-2 → 3`, `Integer.MIN_VALUE → 4294967295`, `Long.MIN_VALUE` is the largest varint.
- **string** — varint byte length, then that many UTF-8 bytes. The length counts bytes,
  not characters.
- **bytes** — varint byte length, then that many raw bytes. Any content, including empty.

## 2. Envelope

```
[u8 type][payload]
```

The type byte's high bit gives the direction: clear for client-to-server (types
`0x01`–`0x0D`), set for server-to-client (types `0x81`–`0x90`). One `decode` call
serves both ends; anything else is an unknown type and invalid. Type `0x00`, the gaps
(`0x0E`–`0x7F`, `0x80`, `0x91` and above) and any byte not listed below are invalid.

## 3. Client to server

| Type | Message | Payload, in order |
|---|---|---|
| `0x01` | `Hello` | varint proto · string gameVer · string name · string password · string heroClass · string token |
| `0x02` | `Move` | zigzag dx · zigzag dy |
| `0x03` | `Attack` | bool pressed |
| `0x04` | `Target` | zigzag actorId (`-1` clears) |
| `0x05` | `Mode` | u8 mode: `0` AUTO, `1` MANUAL, `2` OFF |
| `0x06` | `UseItem` | zigzag itemId · string action · zigzag amount |
| `0x07` | `Choose` | zigzag questionId · zigzag choice (`-1` none or cancelled) |
| `0x08` | `Chat` | string text |
| `0x09` | `Ping` | varint clientTime (ms since the epoch) |
| `0x0A` | `Act` | zigzag x · zigzag y |
| `0x0B` | `Order` | u8 what · string name |
| `0x0C` | `Slot` | zigzag slot · zigzag itemId (`0` empties it) |
| `0x0D` | `Look` | bool all |

`Look` takes the place of `Hello` when a window only wants to know which games there are. The server answers
with `Games` and closes the connection. A private game is not in the list; `locked` ones want a password. With
`all` the server also asks the other games of the same installation, which are on ports of their own.

`Hello` is always the first message a joiner sends. `proto` is `Protocol.VERSION`.
`token` is a secret that each installation makes up once (at most 64 characters): the first to join under a name
owns that hero, and later joins under it need the same token. The host only keeps its SHA-256.
The codec stays dumb about limits (`Protocol.NAME_MAX`, `CHAT_MAX`): the server checks them.
`heroClass` is the name of the game's own class constant, such as `WARRIOR`; an unknown one is refused.
`name` is also what a hero is kept under: whoever joins under the name of a player who left gets that hero,
whatever `heroClass` says. Upper and lower case count as the same. A name in use is refused.

`Act` means "act on this cell", as a click on it would. The server decides whether that is
walking, attacking or opening a door.

`UseItem` names an item by the number `Bag` gave it, and an action by the game's own name for it
(`THROW`, `DRINK`). `amount` is how many of a stack to drop; it is `0` for everything else. The
server does it only if that hero carries the item and the item offers the action right now.

`Order.what`: `1` search, `2` wait a turn, `3` put a point in the talent called `name`, `4` use the
class ability whose action button is of class `name`, `5` this window now shows the floor of the last
`Snapshot`, `6` go down into the dungeon, `7` go away from the keyboard or come back,
`8` ready for the game to start, `9` not ready after all, `10` send the player called `name` away (in the lobby, and only
from somebody whose `op` is set), `11` a window covers the dungeon there and `12` no longer: the server stands still
in between as long as that player is the only one.
Order 7 is refused with a line of text while an enemy is in the hero's sight or after them; walking,
acting, attacking, using an item or any other order but a talent ends it too. `Member.afk` tells everyone. Any other value is invalid.

## 4. Server to client

| Type | Message | Payload, in order |
|---|---|---|
| `0x81` | `Welcome` | zigzag playerId · varint proto · zigzag heroId |
| `0x82` | `Refuse` | string reason |
| `0x83` | `Snapshot` | zigzag depth · varint timeMs · bytes floor · bytes hero |
| `0x84` | `Delta` | varint count · count × change |
| `0x85` | `Event` | u8 subtype · payload (section 5) |
| `0x86` | `Question` | zigzag questionId · u8 kind · string prompt · varint choiceCount · choiceCount × string · varint usableCount · usableCount × zigzag · varint timeoutMs |
| `0x87` | `Result` | zigzag questionId · zigzag choice |
| `0x88` | `Party` | bool waiting · varint count · count × member |
| `0x89` | `Respawn` | varint timerMs until a fallen hero gets up at the stairs (`0`: no countdown, so a friend has to help, or up again) |
| `0x8A` | `Pong` | varint serverTime · varint echo |
| `0x8B` | `ChatMessage` | zigzag playerId · string name · string text |
| `0x8C` | `Bag` | bytes save |
| `0x8D` | `Self` | bytes save |
| `0x8E` | `Floor` | bytes save |
| `0x8F` | `Ended` | string name of who won the run · bool surface (else the Amulet's own ending) · varint nextMs until the next run · bytes stats, the run's statistics as the game saves them, for the rankings |
| `0x90` | `Games` | varint count · count × (string name · zigzag port · zigzag players · zigzag most · bool locked) |

**Snapshot**: `floor` and `hero` are gzip-compressed saves in the game's own Bundle
format (about 2.6 KB and 0.7 KB). Only the ends that hold the game classes parse them;
the codec treats them as opaque bytes. `depth` is zigzag (a branch floor can be negative).

Another `Snapshot` later in the game means that the hero is on another floor. Everything after it is
about that floor, and `Floor`, `Bag` and `Self` arrive again in full. The client answers with `Order` 5
once it shows the floor; until then the server ignores `Move` and `Act`, which were meant for the old one.

**Delta change** — `[zigzag entityId][u8 kind][bytes payload]`, and the payload depends
on the kind:

| Kind | Meaning | Payload |
|---|---|---|
| `1` | moved | zigzag x then zigzag y, and nothing else |
| `2` | hit points | zigzag hp, and nothing else |
| `3` | status | one u8, exactly one byte. On a hero, bit `1` means that an enemy is in their line of sight or after them |
| `4` | removed | empty, exactly zero bytes |
| `5` | added | the actor as a gzip-compressed Bundle, at least one byte |
| `6` | foe's turn | on a hero: the enemy they face began a turn. Exactly two u8 in steps of 20 ms: how long the turn lasts, and how much of it is left, never more than the first. Two zeros: no enemy is awake |
| `7` | items on a cell | the heap as a gzip-compressed Bundle, or empty when nothing lies there. `entityId` is the cell, x + y × width |
| `8` | changed | as `5`. Its effects, armour or what it is up to are new; its place and hit points are not in question |
| `9` | turn | anyone who takes part in a fight began a turn. As `6`, but never zeros |
| `10` | hit | they dealt damage with an attack: zigzag how much, at least 1, and nothing else. Belongs to the turn they are taking |
| `11` | act | what they just did, for the list of moves: u8 what (the place in `spdcoop.realtime.logic.Move`; a client skips one it does not know) · zigzag target, an entity or 0 · varint damage · zigzag icon by the number, or -1 · string item, at most 40 characters |

For kinds 1 and 2 the payload is not a fixed length: it is *exactly* the canonical
varint encoding of those values, so validating means parsing the payload as varints in
its own right and requiring the whole payload to be consumed with none left over. A
two-byte `{0x04, 0x02}` is a valid kind 1 payload (x = 2, y = 1); a three-byte kind 1
payload, a one-byte kind 2 payload, or a kind 2 payload of two varints is invalid. Any
other kind byte is invalid too.

A snapshot holds the floor and the receiver's own hero. Every other hero follows as an `added`
change, and so does any creature that appears later. As with a snapshot, the codec treats the
save as opaque bytes.

**Question**: goes only to the player who has to answer. `timeoutMs` is how long they have; `0` means
no limit. The kind says what `Choose.choice` means:

| Kind | Asks for | `choice` | `choices` | `usable` |
|---|---|---|---|---|
| `1` | a cell | x + y × width | empty | empty |
| `2` | an item | an item number | empty | the items that qualify |
| `3` | a button | an index in `choices` | the button labels | the buttons that can be pressed |

Kind 3 is one of the game's own windows, which the server has open without drawing it: `prompt` is
its text, with a blank line between paragraphs. `choiceCount` may be `0` for a window that only
says something. A player has one open question at a time, and a new one replaces it. `Result` (always
choice `-1`) closes a question the player did not answer, because time ran out or the rules moved on.
A `Choose` for a question that is no longer open is ignored.

**Bag** and **Self** describe the receiver's own hero and go to nobody else, whenever they change. `Bag`
holds the items, quickslots, gold, energy, keys and what the party has identified. Each item in it
carries a number that stays the same for as long as the item exists. `Self` holds everything else:
level, strength, talents, buffs. Position and hit points are not in it; they come as `Delta`, for
every hero alike. Both are gzip-compressed Bundles, written and read by `spdcoop.server.Carried`.

**Floor** holds what changed about the floor itself since the last one: terrain, traps, plants, gas and
fire, decoration, whether a boss has locked it. A gzip-compressed Bundle, written and read by
`spdcoop.server.FloorNews`. It comes before the `Delta` of the same moment.

**Party member** — `[zigzag playerId][zigzag heroId][string name][string heroClass][zigzag armorTier][zigzag hp]
[zigzag hpMax][zigzag level][zigzag exp][zigzag expMax][zigzag depth][bool alive][bool afk][bool ready][bool op]`. `heroClass` is the name of
the game's hero class, as in `Hello`. Everyone hears of everyone, on every floor, at most five times a second.

## 5. Event payloads

| Subtype | Event | Payload |
|---|---|---|
| `1` | `Swing` | zigzag actorId · zigzag x · zigzag y |
| `2` | `Hit` | zigzag targetId · zigzag sourceId · zigzag dmg |
| `3` | `Bolt` | zigzag look (a bolt type of the game, or −1 minus the picture of a thrown item) · zigzag fromX · zigzag fromY · zigzag toX · zigzag toY |
| `4` | `Sound` | string name · zigzag volume · zigzag pitch, both in percent |
| `5` | `Text` | string text |
| `6` | `Status` | zigzag actorId · zigzag color · string text · zigzag icon (`-1` for none) |
| `7` | `Pose` | zigzag actorId · string name · varint argCount · argCount × zigzag |
| `8` | `Warning` | zigzag x · zigzag y · zigzag inMs |

`Status` floats up from a creature: damage, healing, "dodged". `Pose` names a method of the creature's
sprite in the game, such as `showAlert`, Goo's `pumpUp` or a hero's `read`; a client plays the ones it knows. A float
argument travels as the bits of a 32-bit float, a boolean as `0` or `1`. `Warning` marks a cell that
is about to be hit. A `Sound` goes to the player whose hero it is about and to those who can see
that hero; the other events go to everyone on the floor, and a client leaves out what its hero cannot see.

Any other subtype byte is invalid. Events are transient visuals and log lines; state
changes travel as `Delta`. Auto-attack runs on the server, so a laggy client still sees
every swing as an event.

## 6. Decode strictness

`Codec.decode(byte[])` accepts exactly one well-formed message and rejects everything
else with `ProtocolException`:

1. Empty input.
2. Unknown type byte (section 2).
3. Any truncated field: a missing byte of a varint, a string or bytes shorter than its
   length claims, a missing payload field.
4. Trailing bytes after the last field of the one message.
5. A bool byte other than `0` or `1`.
6. A varint that overflows: more than ten bytes, or a tenth byte of `0x02` or more.
7. A mode byte above `2`; a delta kind outside `1`–`11`; an order outside `1`–`10`; a question kind outside `1`–`3`; an event subtype outside `1`–`8`;
   a `proto` field whose varint does not fit in an `int`, so that `4294967297` cannot
   arrive looking like protocol `1`.
8. A delta payload that does not match its kind exactly (section 4).

The encoder never produces any of these, and always produces the canonical shortest
varint form, so the same message always encodes to the same bytes. A `null` field
(anywhere) is a `ProtocolException` on encode.

## 7. Flow, for context

```
joiner                                    host
Hello(proto, ver, name, password, class, token) -->
                       Party | Refuse    <--    (in the lobby: Chat and Ping work, and who is there is told)
Order(READY) -->                                (only while Party.waiting: nobody is in the dungeon)
Order(ENTER) -->                                (then only from the first member, and it brings everyone a Welcome)
                       Welcome | Refuse  <--
Snapshot(depth, time, floor, hero) <--          (right after Welcome, and on every new floor)
... Bag / Self / Delta / Event / Question / Result / Party / Respawn / Ended / ChatMessage / Pong ...
Act / Move / Attack / Target / Mode / UseItem / Order / Slot / Choose / Chat / Ping -->
```

The server decides everything; the client predicts only its own walking. `Pong.echo`
is the `Ping.clientTime` just received. Questions get an answer through `Choose`.

Phases beyond the first connection may add messages; they take new type bytes at the
end of each range and never change the meaning of existing ones. `Protocol.VERSION`
rises when the format changes incompatibly, and `Hello`/`Welcome` negotiate it.