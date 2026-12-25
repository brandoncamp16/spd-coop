package spdcoop.soundtrack;

import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.IntBuffer;
import java.nio.ShortBuffer;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import org.lwjgl.stb.STBVorbis;
import org.lwjgl.system.MemoryStack;
import org.lwjgl.system.MemoryUtil;
import org.lwjgl.system.libc.LibCStdlib;

/**
 * Gets short sounds ready beside the game, as soon as it is known that they will be needed. To unpack one takes up to
 * a whole frame, and the game would stand still for that when it is first heard.
 */
final class Unpacker {
	static final String CAVE = "cave_dripping.ogg";
	/** All that better sounds can play. */
	static final List<String> SOUNDS = List.of("button_press.ogg", "chest_open.ogg", "dew_pickup.ogg", "door_open.ogg", "door_shut.ogg", "door_unlock.ogg",
			"drinking.ogg", "drop_metal.ogg", "drop_potion.ogg", "drop_scroll.ogg", "drop_seed.ogg", "drop_thud.ogg", "eating.ogg", "fall_damage.ogg",
			"hit_blunt.ogg", "hit_dagger_sneak.ogg", "hit_puncture.ogg", "item_pickup.ogg", "key_pickup.ogg", "scroll.ogg", "search_noise.ogg",
			"seed_blooming.ogg", "wet_footsteps.ogg");
	static final List<String> DRIPS = List.of(CAVE);

	private final Set<List<String>> asked = new HashSet<>();
	/** As plain wav files. */
	private final Map<String, byte[]> ready = new ConcurrentHashMap<>();

	/** Called every frame while these may be heard. */
	void need(List<String> files) {
		if (!asked.add(files)) return;
		Thread t = new Thread(() -> {
			for (String f : files) try {
				ready.put(f, unpack(new Speakers.Recording(f).readBytes()));
			} catch (RuntimeException | LinkageError e) {
				System.err.println("Enhanced Audio: " + f + " is not ready ahead of time (" + e + ")"); // whoever plays it tries again, and reports it
			}
		}, "Enhanced Audio");
		t.setDaemon(true);
		t.setPriority(Thread.MIN_PRIORITY);
		t.start();
	}

	/** One that is ready and that nobody has taken yet, or null. */
	String any() { return ready.isEmpty() ? null : ready.keySet().iterator().next(); }

	/** The wav file, only once, or null if it is not ready. */
	byte[] take(String file) { return ready.remove(file); }

	/** The same way the game's own library does it. */
	private static byte[] unpack(byte[] ogg) {
		ByteBuffer in = MemoryUtil.memAlloc(ogg.length);
		ShortBuffer out = null;
		try (MemoryStack stack = MemoryStack.stackPush()) {
			in.put(ogg).flip();
			IntBuffer channels = stack.mallocInt(1), rate = stack.mallocInt(1);
			out = STBVorbis.stb_vorbis_decode_memory(in, channels, rate);
			if (out == null) throw new IllegalStateException("no ogg file");
			short[] samples = new short[out.remaining()];
			out.get(samples).rewind();
			return wav(samples, channels.get(0), rate.get(0));
		} finally {
			if (out != null) LibCStdlib.free(out);
			MemoryUtil.memFree(in);
		}
	}

	static byte[] wav(short[] samples, int channels, int rate) {
		int bytes = 2 * samples.length;
		ByteBuffer w = ByteBuffer.allocate(44 + bytes).order(ByteOrder.LITTLE_ENDIAN);
		w.putInt(0x46464952).putInt(36 + bytes).putInt(0x45564157); // RIFF, WAVE
		w.putInt(0x20746d66).putInt(16).putShort((short) 1).putShort((short) channels).putInt(rate).putInt(rate * channels * 2).putShort((short) (channels * 2)).putShort((short) 16); // fmt
		w.putInt(0x61746164).putInt(bytes); // data
		for (short s : samples) w.putShort(s);
		return w.array();
	}
}
