package spdcoop.soundtrack;

import static org.junit.jupiter.api.Assertions.*;

import java.io.File;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.util.Set;
import java.util.TreeSet;
import org.junit.jupiter.api.Test;

class UnpackerTest {
	/** Whoever adds a sound has to name it there as well, or it makes the game stutter when it is first heard. */
	@Test void everyShortSoundIsGotReady() throws Exception {
		Set<String> there = new TreeSet<>();
		for (File f : new File(getClass().getResource("/spdcoop/soundtrack/scroll.ogg").toURI()).getParentFile().listFiles()) there.add(f.getName());
		for (Clip c : Clip.values()) for (int take = c.neverClean() ? 1 : 0; take <= c.corrupted; take++) assertTrue(there.remove(c.file(take)), c.file(take));
		assertTrue(there.remove("water_dripping.wav")); // cut anew each time
		Set<String> named = new TreeSet<>(Unpacker.SOUNDS);
		named.addAll(Unpacker.DRIPS);
		assertEquals(there, named);
	}

	@Test void aWavFileThatCanBeCut() {
		short[] samples = new short[1000];
		for (int i = 0; i < samples.length; i++) samples[i] = (short) (i * 7);
		ByteBuffer cut = ByteBuffer.wrap(Wave.cut(Unpacker.wav(samples, 1, 100), 0, 5, 0, 1)).order(ByteOrder.LITTLE_ENDIAN);
		assertEquals(44 + 1000, cut.capacity());
		assertEquals(700, cut.getShort(44 + 200));
	}
}
