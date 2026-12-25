package spdcoop.loader;

import java.awt.Color;
import java.awt.Font;
import java.awt.event.KeyAdapter;
import java.awt.event.KeyEvent;
import javax.swing.BorderFactory;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.SwingConstants;
import javax.swing.SwingUtilities;

/** Shows that something is happening until the game's own window is there, and how to get to the mods. */
final class StartWindow {
	private final JFrame frame = new JFrame("spd-coop");
	private final JLabel words = new JLabel("Starting... Hold Shift to choose mods.", SwingConstants.CENTER);
	private volatile boolean shift;

	/** Only on Swing's thread. */
	StartWindow() {
		words.setFont(words.getFont().deriveFont(Font.PLAIN, 15f));
		words.setForeground(new Color(0xE0E0D8));
		words.setBorder(BorderFactory.createEmptyBorder(22, 34, 22, 34));
		frame.getContentPane().setBackground(new Color(0x26282A));
		frame.add(words);
		frame.setUndecorated(true);
		frame.addKeyListener(new KeyAdapter() {
			@Override public void keyPressed(KeyEvent e) { if (e.getKeyCode() == KeyEvent.VK_SHIFT) shift = true; }
		});
		frame.pack();
		frame.setLocationRelativeTo(null);
		frame.setVisible(true);
	}

	boolean heardShift() { return shift; }

	/** Too late for Shift: the game is on its way. */
	void starting() { SwingUtilities.invokeLater(() -> words.setText("Starting...")); }

	void close() { SwingUtilities.invokeLater(frame::dispose); }
}
