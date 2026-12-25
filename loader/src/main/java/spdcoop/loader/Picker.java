package spdcoop.loader;

import java.awt.BorderLayout;
import java.awt.Component;
import java.awt.Desktop;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.event.WindowAdapter;
import java.awt.event.WindowEvent;
import java.io.IOException;
import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import javax.swing.BorderFactory;
import javax.swing.BoxLayout;
import javax.swing.JButton;
import javax.swing.JCheckBox;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.SwingUtilities;

/** Where the game is and which mods to play with. Comes up on the first start, and with Shift held on any other. */
final class Picker {
	private static final int EDGE = 14, TALLEST = 520;

	private final JFrame frame = new JFrame("spd-coop");
	private final JLabel where = new JLabel();
	private final JButton play = new JButton("Play");
	private final Map<String, JCheckBox> ticks = new LinkedHashMap<>();
	private final ModChoice choice;
	private final CompletableFuture<GameLocator.Game> done = new CompletableFuture<>();
	private GameLocator.Game game;

	private Picker(GameLocator.Game found, ModChoice choice, Path mods) {
		this.choice = choice;
		JPanel all = new JPanel(new BorderLayout(0, EDGE));
		all.setBorder(BorderFactory.createEmptyBorder(EDGE, EDGE, EDGE, EDGE));

		JPanel top = new JPanel(new BorderLayout(EDGE, 2));
		top.add(heading("Shattered Pixel Dungeon"), BorderLayout.NORTH);
		top.add(where, BorderLayout.CENTER);
		JButton choose = new JButton("Choose...");
		choose.addActionListener(e -> choose());
		top.add(choose, BorderLayout.EAST);
		all.add(top, BorderLayout.NORTH);

		JPanel list = new JPanel();
		list.setLayout(new BoxLayout(list, BoxLayout.Y_AXIS));
		for (Requirements.Mod m : choice.shown()) {
			JCheckBox tick = new JCheckBox(m.name());
			tick.setFont(tick.getFont().deriveFont(Font.BOLD));
			tick.addActionListener(e -> {
				choice.set(m.id(), tick.isSelected());
				show();
			});
			ticks.put(m.id(), tick);
			list.add(left(tick));
			JLabel about = new JLabel(text(m.about(), 430));
			about.setBorder(BorderFactory.createEmptyBorder(0, 26, 8, 0));
			list.add(left(about));
		}
		JScrollPane scroll = new JScrollPane(list);
		scroll.setBorder(BorderFactory.createEmptyBorder());
		scroll.getVerticalScrollBar().setUnitIncrement(16);
		JPanel middle = new JPanel(new BorderLayout(0, 6));
		middle.add(heading("Mods"), BorderLayout.NORTH);
		middle.add(scroll, BorderLayout.CENTER);
		middle.add(new JLabel("Hold Shift while starting to come back here."), BorderLayout.SOUTH);
		all.add(middle, BorderLayout.CENTER);

		JPanel bottom = new JPanel(new BorderLayout());
		JButton folder = new JButton("Open Mods Folder");
		folder.setToolTipText("For mods made by others");
		folder.addActionListener(e -> open(mods));
		bottom.add(flow(FlowLayout.LEFT, folder), BorderLayout.WEST);
		play.addActionListener(e -> {
			choice.save();
			done.complete(game);
			frame.dispose();
		});
		bottom.add(flow(FlowLayout.RIGHT, play), BorderLayout.EAST);
		all.add(bottom, BorderLayout.SOUTH);

		frame.setContentPane(all);
		frame.getRootPane().setDefaultButton(play);
		frame.addWindowListener(new WindowAdapter() {
			@Override public void windowClosed(WindowEvent e) { done.complete(null); }
		});
		frame.setDefaultCloseOperation(JFrame.DISPOSE_ON_CLOSE);
		game(found);
		show();
		frame.pack();
		Dimension d = frame.getSize();
		frame.setSize(d.width + 20, Math.min(d.height, TALLEST + 100));
		frame.setLocationRelativeTo(null);
		frame.setVisible(true);
		frame.toFront();
		play.requestFocusInWindow();
	}

	/** Waits for the player. Null if they closed the window. */
	static GameLocator.Game ask(GameLocator.Game found, ModChoice choice, Path mods) {
		CompletableFuture<Picker> open = new CompletableFuture<>();
		SwingUtilities.invokeLater(() -> {
			try {
				open.complete(new Picker(found, choice, mods));
			} catch (RuntimeException | Error e) {
				open.completeExceptionally(e);
			}
		});
		return open.join().done.join();
	}

	private void game(GameLocator.Game g) {
		game = g;
		where.setText(g == null ? text("Not found. Choose the folder or the jar of version " + GameLocator.versions() + ".", 340) : text(g.jar().toString(), 340));
		play.setEnabled(g != null);
	}

	private void choose() {
		try {
			game(GameLocator.ask(frame));
		} catch (GameLocator.NotFound e) {
			if (!e.nothingChosen) GameLocator.showError(e.getMessage());
		}
	}

	private void show() { ticks.forEach((id, tick) -> tick.setSelected(choice.on(id))); }

	private static void open(Path folder) {
		try {
			Desktop.getDesktop().open(folder.toFile());
		} catch (IOException | RuntimeException e) {
			GameLocator.showError("The folder is " + folder);
		}
	}

	private static JLabel heading(String words) {
		JLabel l = new JLabel(words);
		l.setFont(l.getFont().deriveFont(Font.BOLD, l.getFont().getSize() + 3f));
		return l;
	}

	/** Goes on in the next line where it is too long. */
	private static String text(String words, int width) {
		String safe = words.replace("&", "&amp;").replace("<", "&lt;");
		return "<html><div style='width:" + width * 3 / 4 + "px'>" + safe + "</div></html>";
	}

	private static Component left(JLabel c) { c.setAlignmentX(Component.LEFT_ALIGNMENT); return c; }
	private static Component left(JCheckBox c) { c.setAlignmentX(Component.LEFT_ALIGNMENT); return c; }

	private static JPanel flow(int side, JButton b) {
		JPanel p = new JPanel(new FlowLayout(side, 0, 0));
		p.add(b);
		return p;
	}
}
