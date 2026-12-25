package spdcoop.net;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import org.junit.jupiter.api.Test;
import spdcoop.api.AttackMode;

/** Wire-format tests for {@link Codec}: pinned bytes, round trips and rejection of malformed input. */
public final class CodecTest {
    private static final List<byte[]> BAD = new ArrayList<>();
    private static final List<String> BAD_RULES = new ArrayList<>();
    static {
        add("rule 1", new byte[0]);
        add("rule 2", new byte[] {0x00, 0x00});
        add("rule 2", new byte[] {0x0B, 0x00});
        add("rule 2", new byte[] {0x7F, 0x00});
        add("rule 2", new byte[] {(byte) 0x80, 0x00});
        add("rule 2", new byte[] {(byte) 0x8F, 0x00});
        add("rule 2", new byte[] {(byte) 0xFF, 0x00});
        add("rule 5", new byte[] {0x03, 0x02});
        add("rule 5", new byte[] {0x03, (byte) 0xFF});
        add("rule 7", new byte[] {0x05, 0x03});
        add("rule 6", concat(new byte[] {0x09}, repeat((byte) 0x80, 10), new byte[] {0x01}));
        add("rule 6", concat(new byte[] {0x09}, repeat((byte) 0x80, 9), new byte[] {0x02}));
        add("rule 3", new byte[] {0x08, 0x64, 'h', 'i'});
        add("rule 3", new byte[] {(byte) 0x83, 0x00, 0x00, 0x64});
        add("rule 7", new byte[] {(byte) 0x84, 0x01, 0x05, 0x00, 0x00});
        add("rule 7", new byte[] {(byte) 0x84, 0x01, 0x05, 0x7F, 0x00});
        add("rule 8", new byte[] {(byte) 0x84, 0x01, 0x05, 0x06, 0x02, 0x01, 0x02});
        add("rule 8", new byte[] {(byte) 0x84, 0x01, 0x05, 0x05, 0x00});
        add("rule 3", new byte[] {0x0A, 0x00});
        add("rule 7", new byte[] {0x0B, 0x00, 0x00});
        add("rule 7", new byte[] {0x0B, 0x0D, 0x00});
        add("rule 7", new byte[] {(byte) 0x86, 0x02, 0x04, 0x00, 0x00, 0x00, 0x00});
        add("rule 3", new byte[] {(byte) 0x86, 0x02, 0x01, 0x00, 0x00, 0x64, 0x00});
        add("rule 8", new byte[] {(byte) 0x84, 0x01, 0x05, 0x01, 0x01, 0x02});
        add("rule 8", new byte[] {(byte) 0x84, 0x01, 0x05, 0x01, 0x03, 0x02, 0x02, 0x04});
        add("rule 8", new byte[] {(byte) 0x84, 0x01, 0x05, 0x02, 0x00});
        add("rule 8", new byte[] {(byte) 0x84, 0x01, 0x05, 0x02, 0x02, 0x04});
        add("rule 8", new byte[] {(byte) 0x84, 0x01, 0x05, 0x03, 0x02, (byte) 0xFF, 0x00});
        add("rule 8", new byte[] {(byte) 0x84, 0x01, 0x05, 0x04, 0x01, 0x00});
        add("rule 3", new byte[] {(byte) 0x84, 0x03, 0x05, 0x01, 0x02, 0x00});
        add("rule 7", new byte[] {(byte) 0x85, 0x00, 0x01, 0x02, 0x03});
        add("rule 7", new byte[] {(byte) 0x85, 0x06, 0x01, 0x02, 0x03});
        add("rule 7", new byte[] {0x01, (byte) 0xFF, (byte) 0xFF, (byte) 0xFF, (byte) 0xFF, 0x0F});
        add("rule 3", new byte[] {(byte) 0x85, 0x01, 0x03});
        add("rule 3", new byte[] {0x02, 0x00});
        add("rule 4", concat(Codec.encode(new Messages.Move(0, 0)), new byte[] {0x00}));
        add("rule 4", concat(Codec.encode(new Messages.Chat("hi")), new byte[] {0x00}));
        add("rule 4", concat(Codec.encode(new Messages.Snapshot(-2, 1703123456789L, new byte[] {1, 2, 3}, new byte[] {4})), new byte[] {0x00}));
    }
    private static void add(String rule, byte[] data) {
        BAD_RULES.add(rule);
        BAD.add(data);
    }
    static List<byte[]> invalid() {
        return BAD;
    }
    static List<Message> fixtures() {
        List<Message> f = new ArrayList<>();
        f.add(new Messages.Hello(1, "4.0.4", "Ada", "secret", "MAGE", "c0ffee"));
        f.add(new Messages.Hello(1, "4.0.4", "", "", "", ""));
        f.add(new Messages.Move(0, 0));
        f.add(new Messages.Move(-1, 1));
        f.add(new Messages.Move(1, -1));
        f.add(new Messages.Act(0, 0));
        f.add(new Messages.Act(31, 17));
        f.add(new Messages.Act(-1, Integer.MIN_VALUE));
        f.add(new Messages.Attack(true));
        f.add(new Messages.Attack(false));
        f.add(new Messages.Target(-1));
        f.add(new Messages.Target(42));
        f.add(new Messages.Target(Integer.MAX_VALUE));
        f.add(new Messages.Target(Integer.MIN_VALUE));
        f.add(new Messages.Mode(AttackMode.AUTO));
        f.add(new Messages.Mode(AttackMode.MANUAL));
        f.add(new Messages.UseItem(3, "THROW", 0));
        f.add(new Messages.UseItem(-1, "", 7));
        f.add(new Messages.Order(Messages.Order.SEARCH, ""));
        f.add(new Messages.Order(Messages.Order.ABILITY, "Combo"));
        f.add(new Messages.Order(Messages.Order.ARRIVED, ""));
        f.add(new Messages.Order(Messages.Order.ENTER, ""));
        f.add(new Messages.Order(Messages.Order.AFK, ""));
        f.add(new Messages.Order(Messages.Order.READY, ""));
        f.add(new Messages.Order(Messages.Order.NOT_READY, ""));
        f.add(new Messages.Order(Messages.Order.KICK, "Bo"));
        f.add(new Messages.Order(Messages.Order.PAUSE, ""));
        f.add(new Messages.Order(Messages.Order.GO_ON, ""));
        f.add(new Messages.Slot(5, 0));
        f.add(new Messages.Bag(new byte[] {1, 2}));
        f.add(new Messages.Self(new byte[0]));
        f.add(new Messages.Floor(new byte[] {3}));
        f.add(new Messages.Choose(9, -1));
        f.add(new Messages.Choose(9, 2));
        f.add(new Messages.Chat("hello"));
        f.add(new Messages.Chat(""));
        for (long p : new long[] {0L, 1L, 127L, 128L, 16383L, 16384L, 2147483647L, 4294967296L, Long.MAX_VALUE, -1L, Long.MIN_VALUE}) {
            f.add(new Messages.Ping(p));
        }
        f.add(new Messages.Welcome(7, 1, 12));
        f.add(new Messages.Refuse("wrong password"));
        f.add(new Messages.Snapshot(-2, 1703123456789L, new byte[] {1, 2, 3}, new byte[0]));
        f.add(new Messages.Snapshot(0, 0L, new byte[300], new byte[300]));
        f.add(new Messages.Delta(List.of()));
        f.add(new Messages.Delta(List.of(new Messages.Delta.Change(5, Messages.Delta.KIND_MOVE, new byte[] {4, 2}))));
        f.add(new Messages.Delta(List.of(new Messages.Delta.Change(6, Messages.Delta.KIND_HP, new byte[] {0x1E}))));
        f.add(new Messages.Delta(List.of(new Messages.Delta.Change(7, Messages.Delta.KIND_HP, new byte[] {(byte) 0xAC, 0x02}))));
        f.add(new Messages.Delta(List.of(new Messages.Delta.Change(8, Messages.Delta.KIND_STATE, new byte[] {(byte) 0xFF}))));
        f.add(new Messages.Delta(List.of(new Messages.Delta.Change(9, Messages.Delta.KIND_REMOVE, new byte[0]))));
        f.add(new Messages.Delta(List.of(new Messages.Delta.Change(10, Messages.Delta.KIND_ADD, new byte[] {0x1F, (byte) 0x8B, 0}))));
        f.add(new Messages.Delta(List.of(new Messages.Delta.Change(10, Messages.Delta.KIND_CHANGED, new byte[] {0x1F, (byte) 0x8B, 0}))));
        f.add(new Messages.Delta(List.of(new Messages.Delta.Change(11, Messages.Delta.KIND_HEAP, new byte[0]))));
        f.add(threeChanges());
        f.add(new Messages.Event(new Messages.Swing(3, 4, 5)));
        f.add(new Messages.Event(new Messages.Hit(4, 3, 9)));
        f.add(new Messages.Event(new Messages.Bolt(-7, 0, 0, 5, 5)));
        f.add(new Messages.Event(new Messages.Sound("sword1", 80, 120)));
        f.add(new Messages.Event(new Messages.Text("The rat misses.")));
        f.add(new Messages.Event(new Messages.Status(4, 0xFF0000, "7", -1)));
        f.add(new Messages.Event(new Messages.Pose(4, "pumpUp", List.of(-2, 70000))));
        f.add(new Messages.Event(new Messages.Pose(4, "showAlert", List.of())));
        f.add(new Messages.Event(new Messages.Warning(4, 5, 1000)));
        f.add(new Messages.Question(4, Messages.Question.KIND_BUTTON, "Hit what?", List.of("rat", "snake"), List.of(0, 1), 5000L));
        f.add(new Messages.Question(5, Messages.Question.KIND_CELL, "Where?", List.of(), List.of(), 0L));
        f.add(new Messages.Result(4, 0));
        f.add(new Messages.Result(4, -1));
        f.add(new Messages.Party(true, List.of()));
        f.add(twoMembers());
        f.add(new Messages.Respawn(0L));
        f.add(new Messages.Respawn(15000L));
        f.add(new Messages.Ended("Ada", true, 30000L, new byte[] {1, 2, 3}));
        f.add(new Messages.Ended("Ada", false, 0L, new byte[0]));
        f.add(new Messages.Look(true));
        f.add(new Messages.Look(false));
        f.add(new Messages.Games(List.of()));
        f.add(new Messages.Games(List.of(new Messages.Games.Game("Ada's game", 25570, 1, 5, true), new Messages.Games.Game("", 25571, 0, 5, false))));
        f.add(new Messages.Pong(1703123456790L, 1703123456789L));
        f.add(new Messages.ChatMessage(1, "Ada", "hi all"));
        f.add(new Messages.Chat(mixedText()));
        f.add(new Messages.Chat(asciiText()));
        return f;
    }
    private static Messages.Delta threeChanges() {
        return new Messages.Delta(List.of(new Messages.Delta.Change(1, Messages.Delta.KIND_MOVE, new byte[] {4, 2}),
                new Messages.Delta.Change(2, Messages.Delta.KIND_HP, new byte[] {0x1E}),
                new Messages.Delta.Change(3, Messages.Delta.KIND_REMOVE, new byte[0])));
    }
    private static Messages.Party twoMembers() {
        return new Messages.Party(true, List.of(new Messages.Party.Member(1, 11, "Ada", "MAGE", 1, 10, 20, 3, 4, 25, -1, false, false, true, false),
                new Messages.Party.Member(2, 12, "Bo", "ROGUE", 0, 20, 20, 1, 0, 10, 3, true, true, false, true)));
    }
    private static String mixedText() {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < 1000; i++) {
            sb.append(i % 2 == 0 ? "\u5730" : "\uD83D\uDE00");
        }
        return sb.toString();
    }
    private static String asciiText() {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < 200; i++) {
            sb.append('a');
        }
        return sb.toString();
    }
    private static byte[] repeat(byte value, int count) {
        byte[] r = new byte[count];
        Arrays.fill(r, value);
        return r;
    }
    private static byte[] concat(byte[]... parts) {
        int n = 0;
        for (byte[] p : parts) {
            n += p.length;
        }
        byte[] r = new byte[n];
        int pos = 0;
        for (byte[] p : parts) {
            System.arraycopy(p, 0, r, pos, p.length);
            pos += p.length;
        }
        return r;
    }
    private static byte[] varint(long value) {
        List<Byte> out = new ArrayList<>();
        long v = value;
        while (v >= 0x80L) {
            out.add((byte) ((v & 0x7FL) | 0x80L));
            v >>>= 7;
        }
        out.add((byte) v);
        byte[] r = new byte[out.size()];
        for (int i = 0; i < r.length; i++) {
            r[i] = out.get(i);
        }
        return r;
    }
    @Test
    void roundTrip() {
        for (Message m : fixtures()) {
            byte[] enc = Codec.encode(m);
            assertTrue(enc.length > 0, "encoding must not be empty");
            Message back = Codec.decode(enc);
            assertNotNull(back);
            assertMessageEquals(m, back);
        }
    }
    @Test
    void reencodeIsIdempotent() {
        for (Message m : fixtures()) {
            byte[] first = Codec.encode(m);
            byte[] second = Codec.encode(Codec.decode(first));
            assertArrayEquals(first, second, "re-encoding differs for " + m.getClass().getSimpleName());
        }
    }
    @Test
    void rejects() {
        List<byte[]> bad = invalid();
        List<String> rules = BAD_RULES;
        assertEquals(bad.size(), rules.size());
        assertTrue(bad.size() >= 30, "expected every listed invalid input");
        for (int i = 0; i < bad.size(); i++) {
            byte[] data = bad.get(i);
            String rule = rules.get(i);
            assertThrows(ProtocolException.class, () -> Codec.decode(data), rule + " for " + Arrays.toString(data));
        }
    }
    @Test
    void pinnedEncodings() {
        assertArrayEquals(new byte[] {0x01, 0x01, 0x05, 0x34, 0x2E, 0x30, 0x2E, 0x34, 0x00, 0x00, 0x00, 0x00}, Codec.encode(new Messages.Hello(1, "4.0.4", "", "", "", "")));
        assertArrayEquals(new byte[] {0x02, 0x00, 0x00}, Codec.encode(new Messages.Move(0, 0)));
        assertArrayEquals(new byte[] {0x02, 0x01, 0x02}, Codec.encode(new Messages.Move(-1, 1)));
        assertArrayEquals(new byte[] {0x0A, 0x04, 0x06}, Codec.encode(new Messages.Act(2, 3)));
        assertArrayEquals(new byte[] {0x03, 0x01}, Codec.encode(new Messages.Attack(true)));
        assertArrayEquals(new byte[] {0x03, 0x00}, Codec.encode(new Messages.Attack(false)));
        assertArrayEquals(new byte[] {0x09, 0x01}, Codec.encode(new Messages.Ping(1L)));
        assertArrayEquals(new byte[] {0x09, (byte) 0x80, 0x01}, Codec.encode(new Messages.Ping(128L)));
        assertArrayEquals(new byte[] {0x09, (byte) 0xAC, 0x02}, Codec.encode(new Messages.Ping(300L)));
        assertArrayEquals(new byte[] {0x05, 0x00}, Codec.encode(new Messages.Mode(AttackMode.AUTO)));
        assertArrayEquals(new byte[] {0x05, 0x01}, Codec.encode(new Messages.Mode(AttackMode.MANUAL)));
        assertArrayEquals(new byte[] {(byte) 0x84, 0x00}, Codec.encode(new Messages.Delta(List.of())));
        assertArrayEquals(new byte[] {(byte) 0x89, 0x00}, Codec.encode(new Messages.Respawn(0L)));
    }
    @Test
    void varintAndZigzagBoundaries() {
        assertArrayEquals(new byte[] {0x09, 0x00}, Codec.encode(new Messages.Ping(0L)));
        assertArrayEquals(new byte[] {0x09, 0x7F}, Codec.encode(new Messages.Ping(127L)));
        assertArrayEquals(new byte[] {0x09, (byte) 0x80, 0x01}, Codec.encode(new Messages.Ping(128L)));
        assertArrayEquals(new byte[] {0x09, (byte) 0xFF, 0x7F}, Codec.encode(new Messages.Ping(16383L)));
        assertArrayEquals(new byte[] {0x09, (byte) 0x80, (byte) 0x80, 0x01}, Codec.encode(new Messages.Ping(16384L)));
        assertArrayEquals(new byte[] {0x09, (byte) 0xFF, (byte) 0xFF, (byte) 0xFF, (byte) 0xFF, 0x07}, Codec.encode(new Messages.Ping(2147483647L)));
        assertArrayEquals(new byte[] {0x09, (byte) 0x80, (byte) 0x80, (byte) 0x80, (byte) 0x80, 0x10}, Codec.encode(new Messages.Ping(4294967296L)));
        // 63 set bits, so nine seven-bit groups: eight continuation bytes then 0x7F.
        assertArrayEquals(new byte[] {0x09, (byte) 0xFF, (byte) 0xFF, (byte) 0xFF, (byte) 0xFF, (byte) 0xFF, (byte) 0xFF, (byte) 0xFF, (byte) 0xFF, 0x7F}, Codec.encode(new Messages.Ping(Long.MAX_VALUE)));
        // Only bit 63 set, so nine zero groups then a final byte of 0x01.
        assertArrayEquals(new byte[] {0x09, (byte) 0x80, (byte) 0x80, (byte) 0x80, (byte) 0x80, (byte) 0x80, (byte) 0x80, (byte) 0x80, (byte) 0x80, (byte) 0x80, 0x01}, Codec.encode(new Messages.Ping(Long.MIN_VALUE)));
        // All 64 bits set: nine 0xFF groups then 0x01, the same length as MIN_VALUE but different bytes.
        assertArrayEquals(new byte[] {0x09, (byte) 0xFF, (byte) 0xFF, (byte) 0xFF, (byte) 0xFF, (byte) 0xFF, (byte) 0xFF, (byte) 0xFF, (byte) 0xFF, (byte) 0xFF, 0x01}, Codec.encode(new Messages.Ping(-1L)));
        assertArrayEquals(new byte[] {0x04, 0x01}, Codec.encode(new Messages.Target(-1)));
        assertArrayEquals(new byte[] {0x04, 0x02}, Codec.encode(new Messages.Target(1)));
        assertArrayEquals(new byte[] {0x04, 0x03}, Codec.encode(new Messages.Target(-2)));
        assertArrayEquals(new byte[] {0x04, 0x04}, Codec.encode(new Messages.Target(2)));
        assertArrayEquals(new byte[] {0x02, 0x01, 0x01}, Codec.encode(new Messages.Move(-1, -1)));
        assertArrayEquals(new byte[] {0x02, 0x02, 0x01}, Codec.encode(new Messages.Move(1, -1)));
        List<Message> extremes = List.of(new Messages.Target(Integer.MIN_VALUE), new Messages.Target(Integer.MAX_VALUE), new Messages.Ping(Long.MIN_VALUE), new Messages.Ping(Long.MAX_VALUE));
        for (Message m : extremes) {
            assertMessageEquals(m, Codec.decode(Codec.encode(m)));
        }
    }
    @Test
    void longStringAndLongByteArray() {
        String mixed = mixedText();
        byte[] utf8 = mixed.getBytes(StandardCharsets.UTF_8);
        // 1000 code points alternating 地 (one char, three bytes) and 😀 (a surrogate pair,
        // two chars, four bytes): 1500 chars on the JVM, 3500 bytes on the wire.
        assertEquals(1500, mixed.length());
        assertEquals(3500, utf8.length);
        byte[] enc = Codec.encode(new Messages.Chat(mixed));
        assertEquals((byte) 0x08, enc[0]);
        assertArrayEquals(concat(varint(utf8.length), utf8), Arrays.copyOfRange(enc, 1, enc.length));
        byte[] ascii = Codec.encode(new Messages.Chat(asciiText()));
        assertEquals((byte) 0x08, ascii[0]);
        assertEquals((byte) 0xC8, ascii[1]);
        assertEquals((byte) 0x01, ascii[2]);
        assertEquals(203, ascii.length);
        byte[] floor = new byte[300];
        byte[] hero = new byte[300];
        for (int i = 0; i < 300; i++) {
            floor[i] = (byte) i;
            hero[i] = (byte) (i + 1);
        }
        byte[] head = new byte[] {(byte) 0x83, 0x00, 0x00, (byte) 0xAC, 0x02};
        byte[] expected = concat(concat(head, floor), concat(new byte[] {(byte) 0xAC, 0x02}, hero));
        assertArrayEquals(expected, Codec.encode(new Messages.Snapshot(0, 0L, floor, hero)));
    }
    @Test
    void listImplementationDoesNotAffectEncoding() {
        Messages.Hello hello = new Messages.Hello(1, "4.0.4", "Ada", "secret", "MAGE", "c0ffee");
        assertArrayEquals(Codec.encode(hello), Codec.encode(hello));
        assertArrayEquals(Codec.encode(new Messages.Delta(List.of())), Codec.encode(new Messages.Delta(new ArrayList<>())));
        List<Messages.Delta.Change> one = List.of(new Messages.Delta.Change(1, Messages.Delta.KIND_STATE, new byte[] {7}));
        assertArrayEquals(Codec.encode(new Messages.Delta(one)), Codec.encode(new Messages.Delta(new ArrayList<>(one))));
        List<Messages.Party.Member> members = List.of(new Messages.Party.Member(1, 11, "Ada", "MAGE", 1, 10, 20, 3, 4, 25, -1, false, false, true, false));
        assertArrayEquals(Codec.encode(new Messages.Party(true, members)), Codec.encode(new Messages.Party(true, new ArrayList<>(members))));
        List<String> choices = List.of("a", "bb");
        assertArrayEquals(Codec.encode(new Messages.Question(1, 3, "p", choices, List.of(), 5L)), Codec.encode(new Messages.Question(1, 3, "p", new ArrayList<>(choices), List.of(), 5L)));
    }
    @Test
    void everyProperPrefixIsRejected() {
        List<byte[]> encodings = new ArrayList<>();
        encodings.add(Codec.encode(new Messages.Hello(1, "4.0.4", "Ada", "secret", "MAGE", "c0ffee")));
        encodings.add(Codec.encode(new Messages.Snapshot(-2, 1703123456789L, new byte[] {1, 2, 3}, new byte[] {4, 5})));
        encodings.add(Codec.encode(threeChanges()));
        encodings.add(Codec.encode(new Messages.Question(4, Messages.Question.KIND_BUTTON, "Hit what?", List.of("rat", "snake"), List.of(0, 1), 5000L)));
        encodings.add(Codec.encode(twoMembers()));
        encodings.add(Codec.encode(new Messages.Event(new Messages.Pose(4, "pumpUp", List.of(-2, 70000)))));
        for (byte[] full : encodings) {
            for (int i = 1; i < full.length; i++) {
                byte[] prefix = Arrays.copyOf(full, i);
                assertThrows(ProtocolException.class, () -> Codec.decode(prefix), "prefix of length " + i + " of " + Arrays.toString(full));
            }
        }
    }
    @Test
    void encodeRejectsNulls() {
        assertThrows(ProtocolException.class, () -> Codec.encode(null));
        assertThrows(ProtocolException.class, () -> Codec.encode(new Messages.Hello(1, null, "a", "b", "c", "t")));
        assertThrows(ProtocolException.class, () -> Codec.encode(new Messages.Hello(1, "a", null, "b", "c", "t")));
        assertThrows(ProtocolException.class, () -> Codec.encode(new Messages.Hello(1, "a", "b", null, "c", "t")));
        assertThrows(ProtocolException.class, () -> Codec.encode(new Messages.Hello(1, "a", "b", "c", null, "t")));
        assertThrows(ProtocolException.class, () -> Codec.encode(new Messages.Hello(1, "a", "b", "c", "d", null)));
        assertThrows(ProtocolException.class, () -> Codec.encode(new Messages.Chat(null)));
        assertThrows(ProtocolException.class, () -> Codec.encode(new Messages.Refuse(null)));
        assertThrows(ProtocolException.class, () -> Codec.encode(new Messages.ChatMessage(1, null, "x")));
        assertThrows(ProtocolException.class, () -> Codec.encode(new Messages.ChatMessage(1, "n", null)));
        assertThrows(ProtocolException.class, () -> Codec.encode(new Messages.Question(1, 3, null, List.of("a"), List.of(), 1L)));
        assertThrows(ProtocolException.class, () -> Codec.encode(new Messages.Question(1, 3, "p", null, List.of(), 1L)));
        assertThrows(ProtocolException.class, () -> Codec.encode(new Messages.Snapshot(0, 0L, null, new byte[0])));
        assertThrows(ProtocolException.class, () -> Codec.encode(new Messages.Snapshot(0, 0L, new byte[0], null)));
        assertThrows(ProtocolException.class, () -> Codec.encode(new Messages.Delta(null)));
        assertThrows(ProtocolException.class, () -> Codec.encode(new Messages.Delta(List.of(new Messages.Delta.Change(1, Messages.Delta.KIND_STATE, null)))));
        assertThrows(ProtocolException.class, () -> Codec.encode(new Messages.Party(true, null)));
        assertThrows(ProtocolException.class, () -> Codec.encode(new Messages.Party(true, List.of(new Messages.Party.Member(1, 2, null, "MAGE", 1, 1, 2, 1, 0, 10, 3, true, true, false, true)))));
        assertThrows(ProtocolException.class, () -> Codec.encode(new Messages.Event(null)));
        assertThrows(ProtocolException.class, () -> Codec.encode(new Messages.Mode(null)));
    }
    private static void assertMessageEquals(Message expected, Message actual) {
        assertNotNull(actual, "decoded message was null");
        assertEquals(expected.getClass(), actual.getClass(), "message type mismatch");
        if (expected instanceof Messages.Hello m) {
            Messages.Hello a = (Messages.Hello) actual;
            assertEquals(m.proto(), a.proto());
            assertEquals(m.gameVer(), a.gameVer());
            assertEquals(m.name(), a.name());
            assertEquals(m.password(), a.password());
            assertEquals(m.heroClass(), a.heroClass());
        } else if (expected instanceof Messages.Move m) {
            Messages.Move a = (Messages.Move) actual;
            assertEquals(m.dx(), a.dx());
            assertEquals(m.dy(), a.dy());
        } else if (expected instanceof Messages.Act m) {
            Messages.Act a = (Messages.Act) actual;
            assertEquals(m.x(), a.x());
            assertEquals(m.y(), a.y());
        } else if (expected instanceof Messages.Attack m) {
            assertEquals(m.pressed(), ((Messages.Attack) actual).pressed());
        } else if (expected instanceof Messages.Target m) {
            assertEquals(m.actorId(), ((Messages.Target) actual).actorId());
        } else if (expected instanceof Messages.Mode m) {
            assertEquals(m.mode(), ((Messages.Mode) actual).mode());
        } else if (expected instanceof Messages.UseItem m) {
            Messages.UseItem a = (Messages.UseItem) actual;
            assertEquals(m, a);
        } else if (expected instanceof Messages.Order || expected instanceof Messages.Slot) {
            assertEquals(expected, actual);
        } else if (expected instanceof Messages.Bag m) {
            assertTrue(Arrays.equals(m.save(), ((Messages.Bag) actual).save()), "bag bytes differ");
        } else if (expected instanceof Messages.Self m) {
            assertTrue(Arrays.equals(m.save(), ((Messages.Self) actual).save()), "self bytes differ");
        } else if (expected instanceof Messages.Floor m) {
            assertTrue(Arrays.equals(m.save(), ((Messages.Floor) actual).save()), "floor bytes differ");
        } else if (expected instanceof Messages.Choose m) {
            assertEquals(m.questionId(), ((Messages.Choose) actual).questionId());
            assertEquals(m.choice(), ((Messages.Choose) actual).choice());
        } else if (expected instanceof Messages.Chat m) {
            assertEquals(m.text(), ((Messages.Chat) actual).text());
        } else if (expected instanceof Messages.Ping m) {
            assertEquals(m.clientTime(), ((Messages.Ping) actual).clientTime());
        } else if (expected instanceof Messages.Welcome m) {
            Messages.Welcome a = (Messages.Welcome) actual;
            assertEquals(m.playerId(), a.playerId());
            assertEquals(m.proto(), a.proto());
            assertEquals(m.heroId(), a.heroId());
        } else if (expected instanceof Messages.Refuse m) {
            assertEquals(m.reason(), ((Messages.Refuse) actual).reason());
        } else if (expected instanceof Messages.Snapshot m) {
            Messages.Snapshot a = (Messages.Snapshot) actual;
            assertEquals(m.depth(), a.depth());
            assertEquals(m.timeMs(), a.timeMs());
            assertTrue(Arrays.equals(m.floor(), a.floor()), "floor bytes differ");
            assertTrue(Arrays.equals(m.hero(), a.hero()), "hero bytes differ");
        } else if (expected instanceof Messages.Delta m) {
            Messages.Delta a = (Messages.Delta) actual;
            assertEquals(m.changes().size(), a.changes().size(), "delta change count differs");
            for (int i = 0; i < m.changes().size(); i++) {
                Messages.Delta.Change c = m.changes().get(i);
                Messages.Delta.Change d = a.changes().get(i);
                assertEquals(c.entityId(), d.entityId());
                assertEquals(c.kind(), d.kind());
                assertTrue(Arrays.equals(c.payload(), d.payload()), "delta payload differs at index " + i);
            }
        } else if (expected instanceof Messages.Event m) {
            assertEventEquals(m.event(), ((Messages.Event) actual).event());
        } else if (expected instanceof Messages.Question m) {
            Messages.Question a = (Messages.Question) actual;
            assertEquals(m, a);
        } else if (expected instanceof Messages.Result m) {
            assertEquals(m.questionId(), ((Messages.Result) actual).questionId());
            assertEquals(m.choice(), ((Messages.Result) actual).choice());
        } else if (expected instanceof Messages.Party m) {
            Messages.Party a = (Messages.Party) actual;
            assertEquals(m.waiting(), a.waiting());
            assertEquals(m.members().size(), a.members().size(), "party member count differs");
            for (int i = 0; i < m.members().size(); i++) {
                assertEquals(m.members().get(i), a.members().get(i));
            }
        } else if (expected instanceof Messages.Respawn m) {
            assertEquals(m.timerMs(), ((Messages.Respawn) actual).timerMs());
        } else if (expected instanceof Messages.Ended m) {
            Messages.Ended a = (Messages.Ended) actual;
            assertEquals(m.name(), a.name());
            assertEquals(m.surface(), a.surface());
            assertEquals(m.nextMs(), a.nextMs());
            assertTrue(Arrays.equals(m.stats(), a.stats()), "statistics differ");
        } else if (expected instanceof Messages.Look || expected instanceof Messages.Games) {
            assertEquals(expected, actual);
        } else if (expected instanceof Messages.Pong m) {
            Messages.Pong a = (Messages.Pong) actual;
            assertEquals(m.serverTime(), a.serverTime());
            assertEquals(m.echo(), a.echo());
        } else if (expected instanceof Messages.ChatMessage m) {
            Messages.ChatMessage a = (Messages.ChatMessage) actual;
            assertEquals(m.playerId(), a.playerId());
            assertEquals(m.name(), a.name());
            assertEquals(m.text(), a.text());
        } else {
            throw new AssertionError("unhandled message type " + expected.getClass());
        }
    }
    private static void assertEventEquals(Messages.GameEvent expected, Messages.GameEvent actual) {
        assertNotNull(actual, "decoded event was null");
        assertEquals(expected.getClass(), actual.getClass(), "event type mismatch");
        if (expected instanceof Messages.Swing m) {
            Messages.Swing a = (Messages.Swing) actual;
            assertEquals(m.actorId(), a.actorId());
            assertEquals(m.x(), a.x());
            assertEquals(m.y(), a.y());
        } else if (expected instanceof Messages.Hit m) {
            Messages.Hit a = (Messages.Hit) actual;
            assertEquals(m.targetId(), a.targetId());
            assertEquals(m.sourceId(), a.sourceId());
            assertEquals(m.dmg(), a.dmg());
        } else if (expected instanceof Messages.Bolt m) {
            Messages.Bolt a = (Messages.Bolt) actual;
            assertEquals(m.look(), a.look());
            assertEquals(m.fromX(), a.fromX());
            assertEquals(m.fromY(), a.fromY());
            assertEquals(m.toX(), a.toX());
            assertEquals(m.toY(), a.toY());
        } else if (expected instanceof Messages.Sound m) {
            assertEquals(m, actual);
        } else if (expected instanceof Messages.Text m) {
            assertEquals(m.text(), ((Messages.Text) actual).text());
        } else if (expected instanceof Messages.Status || expected instanceof Messages.Pose || expected instanceof Messages.Warning) {
            assertEquals(expected, actual);
        } else {
            throw new AssertionError("unhandled event " + expected);
        }
    }
}
