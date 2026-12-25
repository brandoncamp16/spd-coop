package spdcoop.net;

import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import spdcoop.api.AttackMode;

/** Compact binary wire codec: one {@link Message} per byte array, both directions. */
public final class Codec {
    private Codec() {
    }

    public static byte[] encode(Message message) {
        try {
            return encode0(message);
        } catch (ProtocolException e) {
            throw e;
        } catch (RuntimeException e) {
            throw new ProtocolException("cannot encode message");
        }
    }

    public static Message decode(byte[] data) {
        try {
            return decode0(data);
        } catch (ProtocolException e) {
            throw e;
        } catch (RuntimeException e) {
            throw new ProtocolException("malformed message");
        }
    }

    private static byte[] encode0(Message m) {
        if (m == null) {
            throw new ProtocolException("null message");
        }
        W w = new W(32);
        if (m instanceof Messages.Hello x) {
            w.u8(Messages.Hello.TYPE);
            w.varint(x.proto());
            w.string(x.gameVer());
            w.string(x.name());
            w.string(x.password());
            w.string(x.heroClass());
            w.string(x.token());
        } else if (m instanceof Messages.Move x) {
            w.u8(Messages.Move.TYPE);
            w.zig(x.dx());
            w.zig(x.dy());
        } else if (m instanceof Messages.Attack x) {
            w.u8(Messages.Attack.TYPE);
            w.bool(x.pressed());
        } else if (m instanceof Messages.Target x) {
            w.u8(Messages.Target.TYPE);
            w.zig(x.actorId());
        } else if (m instanceof Messages.Mode x) {
            w.u8(Messages.Mode.TYPE);
            w.u8(mode(x.mode()));
        } else if (m instanceof Messages.UseItem x) {
            w.u8(Messages.UseItem.TYPE);
            w.zig(x.itemId());
            w.string(x.action());
            w.zig(x.amount());
        } else if (m instanceof Messages.Choose x) {
            w.u8(Messages.Choose.TYPE);
            w.zig(x.questionId());
            w.zig(x.choice());
        } else if (m instanceof Messages.Chat x) {
            w.u8(Messages.Chat.TYPE);
            w.string(x.text());
        } else if (m instanceof Messages.Ping x) {
            w.u8(Messages.Ping.TYPE);
            w.varint(x.clientTime());
        } else if (m instanceof Messages.Act x) {
            w.u8(Messages.Act.TYPE);
            w.zig(x.x());
            w.zig(x.y());
        } else if (m instanceof Messages.Order x) {
            w.u8(Messages.Order.TYPE);
            w.u8(order(x.what()));
            w.string(x.name());
        } else if (m instanceof Messages.Slot x) {
            w.u8(Messages.Slot.TYPE);
            w.zig(x.slot());
            w.zig(x.itemId());
        } else if (m instanceof Messages.Welcome x) {
            w.u8(Messages.Welcome.TYPE);
            w.zig(x.playerId());
            w.varint(x.proto());
            w.zig(x.heroId());
        } else if (m instanceof Messages.Refuse x) {
            w.u8(Messages.Refuse.TYPE);
            w.string(x.reason());
        } else if (m instanceof Messages.Snapshot x) {
            w.u8(Messages.Snapshot.TYPE);
            w.zig(x.depth());
            w.varint(x.timeMs());
            w.bytes(x.floor());
            w.bytes(x.hero());
        } else if (m instanceof Messages.Delta x) {
            w.u8(Messages.Delta.TYPE);
            List<Messages.Delta.Change> cs = list(x.changes());
            w.varint(cs.size());
            for (Messages.Delta.Change c : cs) {
                if (c == null) {
                    throw new ProtocolException("null change");
                }
                w.zig(c.entityId());
                w.u8(c.kind());
                w.bytes(c.payload());
            }
        } else if (m instanceof Messages.Event x) {
            w.u8(Messages.Event.TYPE);
            event(w, x.event());
        } else if (m instanceof Messages.Question x) {
            w.u8(Messages.Question.TYPE);
            w.zig(x.questionId());
            w.u8(question(x.kind()));
            w.string(x.prompt());
            List<String> ch = list(x.choices());
            w.varint(ch.size());
            for (String s : ch) {
                w.string(s);
            }
            List<Integer> us = list(x.usable());
            w.varint(us.size());
            for (int u : us) {
                w.zig(u);
            }
            w.varint(x.timeoutMs());
        } else if (m instanceof Messages.Result x) {
            w.u8(Messages.Result.TYPE);
            w.zig(x.questionId());
            w.zig(x.choice());
        } else if (m instanceof Messages.Party x) {
            w.u8(Messages.Party.TYPE);
            w.bool(x.waiting());
            List<Messages.Party.Member> ms = list(x.members());
            w.varint(ms.size());
            for (Messages.Party.Member p : ms) {
                if (p == null) {
                    throw new ProtocolException("null member");
                }
                w.zig(p.playerId());
                w.zig(p.heroId());
                w.string(p.name());
                w.string(p.heroClass());
                w.zig(p.armorTier());
                w.zig(p.hp());
                w.zig(p.hpMax());
                w.zig(p.level());
                w.zig(p.exp());
                w.zig(p.expMax());
                w.zig(p.depth());
                w.bool(p.alive());
                w.bool(p.afk());
                w.bool(p.ready());
                w.bool(p.op());
            }
        } else if (m instanceof Messages.Respawn x) {
            w.u8(Messages.Respawn.TYPE);
            w.varint(x.timerMs());
        } else if (m instanceof Messages.Look x) {
            w.u8(Messages.Look.TYPE);
            w.bool(x.all());
        } else if (m instanceof Messages.Games x) {
            w.u8(Messages.Games.TYPE);
            List<Messages.Games.Game> gs = list(x.games());
            w.varint(gs.size());
            for (Messages.Games.Game g : gs) {
                if (g == null) {
                    throw new ProtocolException("null game");
                }
                w.string(g.name());
                w.zig(g.port());
                w.zig(g.players());
                w.zig(g.most());
                w.bool(g.locked());
            }
        } else if (m instanceof Messages.Ended x) {
            w.u8(Messages.Ended.TYPE);
            w.string(x.name());
            w.bool(x.surface());
            w.varint(x.nextMs());
            w.bytes(x.stats());
        } else if (m instanceof Messages.Pong x) {
            w.u8(Messages.Pong.TYPE);
            w.varint(x.serverTime());
            w.varint(x.echo());
        } else if (m instanceof Messages.ChatMessage x) {
            w.u8(Messages.ChatMessage.TYPE);
            w.zig(x.playerId());
            w.string(x.name());
            w.string(x.text());
        } else if (m instanceof Messages.Bag x) {
            w.u8(Messages.Bag.TYPE);
            w.bytes(x.save());
        } else if (m instanceof Messages.Self x) {
            w.u8(Messages.Self.TYPE);
            w.bytes(x.save());
        } else if (m instanceof Messages.Floor x) {
            w.u8(Messages.Floor.TYPE);
            w.bytes(x.save());
        } else {
            throw new ProtocolException("unsupported message");
        }
        return w.out();
    }

    private static Message decode0(byte[] data) {
        if (data == null) {
            throw new ProtocolException("null data");
        }
        if (data.length == 0) {
            throw new ProtocolException("rule 1: empty input");
        }
        R r = new R(data);
        int type = r.u8();
        Message m = switch (type) {
            case 0x01 -> new Messages.Hello(r.proto(), r.string(), r.string(), r.string(), r.string(), r.string());
            case 0x02 -> new Messages.Move(r.zig(), r.zig());
            case 0x03 -> new Messages.Attack(r.bool());
            case 0x04 -> new Messages.Target(r.zig());
            case 0x05 -> new Messages.Mode(mode(r.u8()));
            case 0x06 -> new Messages.UseItem(r.zig(), r.string(), r.zig());
            case 0x07 -> new Messages.Choose(r.zig(), r.zig());
            case 0x08 -> new Messages.Chat(r.string());
            case 0x09 -> new Messages.Ping(r.varint());
            case 0x0A -> new Messages.Act(r.zig(), r.zig());
            case 0x0B -> new Messages.Order(order(r.u8()), r.string());
            case 0x0C -> new Messages.Slot(r.zig(), r.zig());
            case 0x0D -> new Messages.Look(r.bool());
            case 0x81 -> new Messages.Welcome(r.zig(), r.proto(), r.zig());
            case 0x82 -> new Messages.Refuse(r.string());
            case 0x83 -> new Messages.Snapshot(r.zig(), r.varint(), r.bytes(), r.bytes());
            case 0x84 -> r.delta();
            case 0x85 -> new Messages.Event(r.event());
            case 0x86 -> r.question();
            case 0x87 -> new Messages.Result(r.zig(), r.zig());
            case 0x88 -> r.party();
            case 0x89 -> new Messages.Respawn(r.varint());
            case 0x8A -> new Messages.Pong(r.varint(), r.varint());
            case 0x8B -> new Messages.ChatMessage(r.zig(), r.string(), r.string());
            case 0x8C -> new Messages.Bag(r.bytes());
            case 0x8D -> new Messages.Self(r.bytes());
            case 0x8E -> new Messages.Floor(r.bytes());
            case 0x8F -> new Messages.Ended(r.string(), r.bool(), r.varint(), r.bytes());
            case 0x90 -> r.games();
            default -> throw new ProtocolException("rule 2: unknown type 0x" + Integer.toHexString(type));
        };
        if (r.i != data.length) {
            throw new ProtocolException("rule 4: trailing bytes");
        }
        return m;
    }

    private static void event(W w, Messages.GameEvent e) {
        if (e == null) {
            throw new ProtocolException("null event");
        }
        if (e instanceof Messages.Swing x) {
            w.u8(Messages.Swing.SUBTYPE);
            w.zig(x.actorId());
            w.zig(x.x());
            w.zig(x.y());
        } else if (e instanceof Messages.Hit x) {
            w.u8(Messages.Hit.SUBTYPE);
            w.zig(x.targetId());
            w.zig(x.sourceId());
            w.zig(x.dmg());
        } else if (e instanceof Messages.Bolt x) {
            w.u8(Messages.Bolt.SUBTYPE);
            w.zig(x.look());
            w.zig(x.fromX());
            w.zig(x.fromY());
            w.zig(x.toX());
            w.zig(x.toY());
        } else if (e instanceof Messages.Sound x) {
            w.u8(Messages.Sound.SUBTYPE);
            w.string(x.name());
            w.zig(x.volume());
            w.zig(x.pitch());
        } else if (e instanceof Messages.Text x) {
            w.u8(Messages.Text.SUBTYPE);
            w.string(x.text());
        } else if (e instanceof Messages.Status x) {
            w.u8(Messages.Status.SUBTYPE);
            w.zig(x.actorId());
            w.zig(x.color());
            w.string(x.text());
            w.zig(x.icon());
        } else if (e instanceof Messages.Pose x) {
            w.u8(Messages.Pose.SUBTYPE);
            w.zig(x.actorId());
            w.string(x.name());
            w.varint(x.args().size());
            for (int a : x.args()) {
                w.zig(a);
            }
        } else if (e instanceof Messages.Warning x) {
            w.u8(Messages.Warning.SUBTYPE);
            w.zig(x.x());
            w.zig(x.y());
            w.zig(x.inMs());
        } else {
            throw new ProtocolException("unsupported event");
        }
    }

    private static int mode(AttackMode m) {
        if (m == null) {
            throw new ProtocolException("null mode");
        }
        return m.ordinal();
    }

    private static AttackMode mode(int v) {
        if (v > 2) {
            throw new ProtocolException("rule 7: mode above 2");
        }
        return v == 0 ? AttackMode.AUTO : AttackMode.MANUAL; // 2 was Off, which older versions still have
    }

    private static int order(int v) {
        if (v < Messages.Order.SEARCH || v > Messages.Order.GO_ON) {
            throw new ProtocolException("rule 7: bad order");
        }
        return v;
    }

    private static int question(int v) {
        if (v < Messages.Question.KIND_CELL || v > Messages.Question.KIND_BUTTON) {
            throw new ProtocolException("rule 7: bad question kind");
        }
        return v;
    }

    private static <T> List<T> list(List<T> in) {
        if (in == null) {
            throw new ProtocolException("null list");
        }
        return in;
    }

    // Package-private, not private: Deltas builds a change's payload with this exact writer, so
    // the host and the codec can never drift apart on the varint encoding.
    static final class W {
        private byte[] b;
        private int n;

        W(int cap) {
            b = new byte[cap];
        }

        void u8(int v) {
            need(1);
            b[n++] = (byte) v;
        }

        void varint(long v) {
            long x = v;
            while (true) {
                int part = (int) (x & 0x7FL);
                x >>>= 7;
                if (x != 0) {
                    part |= 0x80;
                }
                u8(part);
                if (x == 0) {
                    return;
                }
            }
        }

        void zig(int v) {
            varint(((long) ((v << 1) ^ (v >> 31))) & 0xFFFFFFFFL);
        }

        void bool(boolean v) {
            u8(v ? 1 : 0);
        }

        void bytes(byte[] v) {
            if (v == null) {
                throw new ProtocolException("null bytes");
            }
            varint(v.length);
            need(v.length);
            System.arraycopy(v, 0, b, n, v.length);
            n += v.length;
        }

        void string(String s) {
            if (s == null) {
                throw new ProtocolException("null string");
            }
            byte[] u = s.getBytes(StandardCharsets.UTF_8);
            varint(u.length);
            need(u.length);
            System.arraycopy(u, 0, b, n, u.length);
            n += u.length;
        }

        private void need(int k) {
            if (n + k > b.length) {
                byte[] big = new byte[Math.max(b.length * 2, n + k)];
                System.arraycopy(b, 0, big, 0, n);
                b = big;
            }
        }

        byte[] out() {
            byte[] r = new byte[n];
            System.arraycopy(b, 0, r, 0, n);
            return r;
        }
    }

    static final class R {
        private final byte[] d;
        private int i;

        R(byte[] d) {
            this.d = d;
        }

        int u8() {
            if (i >= d.length) {
                throw new ProtocolException("rule 3: truncated");
            }
            return d[i++] & 0xFF;
        }

        boolean bool() {
            int v = u8();
            if (v > 1) {
                throw new ProtocolException("rule 5: bad bool");
            }
            return v == 1;
        }

        long varint() {
            long v = 0L;
            for (int k = 0; k < 10; k++) {
                int b = u8();
                if (k == 9) {
                    if (b > 1) {
                        throw new ProtocolException("rule 6: varint overflow");
                    }
                    return v | ((long) b << 63);
                }
                v |= (long) (b & 0x7F) << (7 * k);
                if ((b & 0x80) == 0) {
                    return v;
                }
            }
            throw new ProtocolException("rule 6: varint overflow");
        }

        int zig() {
            long v = varint();
            return (int) ((v >>> 1) ^ -(v & 1L));
        }

        // True once every byte has been read, so a caller can reject trailing bytes.
        boolean done() {
            return i >= d.length;
        }

        int proto() {
            long v = varint();
            if (v > 0x7FFFFFFFL) {
                throw new ProtocolException("rule 7: protocol number out of range");
            }
            return (int) v;
        }

        byte[] bytes() {
            long n = varint();
            if (n < 0L || n > d.length - i) {
                throw new ProtocolException("rule 3: truncated bytes");
            }
            byte[] out = new byte[(int) n];
            System.arraycopy(d, i, out, 0, out.length);
            i += out.length;
            return out;
        }

        String string() {
            return new String(bytes(), StandardCharsets.UTF_8);
        }

        Messages.Delta delta() {
            long n = varint();
            if (n < 0L || n > (d.length - i) / 3L) {
                throw new ProtocolException("rule 3: truncated changes");
            }
            List<Messages.Delta.Change> out = new ArrayList<>((int) n);
            for (long k = 0; k < n; k++) {
                int id = zig();
                int kind = u8();
                byte[] payload = bytes();
                check(kind, payload);
                out.add(new Messages.Delta.Change(id, kind, payload));
            }
            return new Messages.Delta(out);
        }

        Messages.Question question() {
            int qid = zig();
            int kind = Codec.question(u8());
            String prompt = string();
            long n = varint();
            if (n < 0L || n > d.length - i) {
                throw new ProtocolException("rule 3: truncated choices");
            }
            List<String> out = new ArrayList<>((int) n);
            for (long k = 0; k < n; k++) {
                out.add(string());
            }
            long k = varint();
            if (k < 0L || k > d.length - i) {
                throw new ProtocolException("rule 3: truncated usable list");
            }
            List<Integer> usable = new ArrayList<>((int) k);
            for (long j = 0; j < k; j++) {
                usable.add(zig());
            }
            return new Messages.Question(qid, kind, prompt, out, usable, varint());
        }

        Messages.Party party() {
            boolean waiting = bool();
            long n = varint();
            if (n < 0L || n > (d.length - i) / 15L) {
                throw new ProtocolException("rule 3: truncated members");
            }
            List<Messages.Party.Member> out = new ArrayList<>((int) n);
            for (long k = 0; k < n; k++) {
                out.add(new Messages.Party.Member(zig(), zig(), string(), string(), zig(), zig(), zig(), zig(), zig(), zig(), zig(), bool(), bool(), bool(), bool()));
            }
            return new Messages.Party(waiting, out);
        }

        Messages.Games games() {
            long n = varint();
            if (n < 0L || n > (d.length - i) / 5L) {
                throw new ProtocolException("rule 3: truncated games");
            }
            List<Messages.Games.Game> out = new ArrayList<>((int) n);
            for (long k = 0; k < n; k++) {
                out.add(new Messages.Games.Game(string(), zig(), zig(), zig(), bool()));
            }
            return new Messages.Games(out);
        }

        Messages.GameEvent event() {
            int sub = u8();
            if (sub == Messages.Swing.SUBTYPE) {
                return new Messages.Swing(zig(), zig(), zig());
            }
            if (sub == Messages.Hit.SUBTYPE) {
                return new Messages.Hit(zig(), zig(), zig());
            }
            if (sub == Messages.Bolt.SUBTYPE) {
                return new Messages.Bolt(zig(), zig(), zig(), zig(), zig());
            }
            if (sub == Messages.Sound.SUBTYPE) {
                return new Messages.Sound(string(), zig(), zig());
            }
            if (sub == Messages.Text.SUBTYPE) {
                return new Messages.Text(string());
            }
            if (sub == Messages.Status.SUBTYPE) {
                return new Messages.Status(zig(), zig(), string(), zig());
            }
            if (sub == Messages.Pose.SUBTYPE) {
                int who = zig();
                String name = string();
                long n = varint();
                if (n < 0L || n > d.length - i) {
                    throw new ProtocolException("rule 3: truncated pose");
                }
                List<Integer> args = new ArrayList<>((int) n);
                for (long k = 0; k < n; k++) {
                    args.add(zig());
                }
                return new Messages.Pose(who, name, args);
            }
            if (sub == Messages.Warning.SUBTYPE) {
                return new Messages.Warning(zig(), zig(), zig());
            }
            throw new ProtocolException("rule 7: bad event subtype");
        }

        private static void check(int kind, byte[] p) {
            if (kind == Messages.Delta.KIND_MOVE) {
                R q = new R(p);
                q.varint();
                q.varint();
                if (q.i != p.length) {
                    throw new ProtocolException("rule 8: bad move payload");
                }
            } else if (kind == Messages.Delta.KIND_HP) {
                R q = new R(p);
                q.varint();
                if (q.i != p.length) {
                    throw new ProtocolException("rule 8: bad hp payload");
                }
            } else if (kind == Messages.Delta.KIND_HIT) {
                R q = new R(p);
                if (q.zig() < 1 || q.i != p.length) {
                    throw new ProtocolException("rule 8: bad hit payload");
                }
            } else if (kind == Messages.Delta.KIND_ACT) {
                Deltas.readAct(p);
            } else if (kind == Messages.Delta.KIND_STATE) {
                if (p.length != 1) {
                    throw new ProtocolException("rule 8: bad state payload");
                }
            } else if (kind == Messages.Delta.KIND_REMOVE) {
                if (p.length != 0) {
                    throw new ProtocolException("rule 8: bad remove payload");
                }
            } else if (kind == Messages.Delta.KIND_FOE_TURN || kind == Messages.Delta.KIND_TURN) {
                if (p.length != 2 || (p[1] & 0xFF) > (p[0] & 0xFF) || kind == Messages.Delta.KIND_TURN && p[0] == 0) {
                    throw new ProtocolException("rule 8: bad turn payload");
                }
            } else if (kind == Messages.Delta.KIND_ADD || kind == Messages.Delta.KIND_CHANGED) {
                if (p.length == 0) {
                    throw new ProtocolException("rule 8: empty creature payload");
                }
            } else if (kind != Messages.Delta.KIND_HEAP) {
                throw new ProtocolException("rule 7: bad delta kind");
            }
        }
    }
}
