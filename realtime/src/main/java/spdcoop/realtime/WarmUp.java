package spdcoop.realtime;

import com.shatteredpixel.shatteredpixeldungeon.actors.Char;
import com.shatteredpixel.shatteredpixeldungeon.actors.hero.Hero;
import com.shatteredpixel.shatteredpixeldungeon.actors.mobs.Mob;
import com.shatteredpixel.shatteredpixeldungeon.items.armor.glyphs.AntiMagic;
import com.shatteredpixel.shatteredpixeldungeon.items.rings.RingOfElements;
import java.io.DataInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.List;

/**
 * Loads what a fight needs before there is one. The first blow asks for some eighty classes of the game, for every buff that
 * might change it. The original does that beside the picture; here the rules run with it, and it would stand still.
 */
public final class WarmUp {
	private static final String GAME = "com/shatteredpixel/";
	private static final Class<?>[] FIGHT = {Char.class, Hero.class, Mob.class, RingOfElements.class, AntiMagic.class};
	private static boolean begun;

	private WarmUp() {}

	/** Called when a dungeon is shown. Does it once, and never holds anything up. */
	public static void begin() {
		if (begun) return;
		begun = true;
		Thread t = new Thread(() -> {
			for (Class<?> c : FIGHT) try (InputStream in = c.getResourceAsStream("/" + c.getName().replace('.', '/') + ".class")) {
				if (in != null) for (String name : mentioned(new DataInputStream(in))) if (name.startsWith(GAME)) load(name.replace('/', '.'));
			} catch (IOException e) {
				return; // then they are loaded when they are needed
			}
		}, "Warm-up");
		t.setDaemon(true);
		t.setPriority(Thread.MIN_PRIORITY);
		t.start();
	}

	private static void load(String name) {
		try {
			Class.forName(name, false, WarmUp.class.getClassLoader()); // nothing in it runs yet
		} catch (ClassNotFoundException | LinkageError e) {
			// whoever needs it will say so
		}
	}

	/** The names of all the classes that a class file mentions. */
	static List<String> mentioned(DataInputStream in) throws IOException {
		in.readFully(new byte[8]);
		int n = in.readUnsignedShort();
		String[] texts = new String[n];
		List<Integer> classes = new ArrayList<>();
		for (int i = 1; i < n; i++) {
			int kind = in.readUnsignedByte();
			switch (kind) {
				case 1 -> texts[i] = in.readUTF();
				case 7 -> classes.add(in.readUnsignedShort());
				case 8, 16, 19, 20 -> in.readUnsignedShort();
				case 15 -> in.readFully(new byte[3]);
				case 3, 4, 9, 10, 11, 12, 17, 18 -> in.readInt();
				case 5, 6 -> { // these count as two
					in.readLong();
					i++;
				}
				default -> throw new IOException("unknown kind " + kind);
			}
		}
		List<String> out = new ArrayList<>();
		for (int c : classes) if (!texts[c].startsWith("[")) out.add(texts[c]);
		return out;
	}
}
