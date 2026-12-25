package spdcoop.api.tutorial;

/** One thing to do in the practice room. */
public abstract class Lesson {
	public final String id, title;
	/** Lessons with a lower number come first. */
	public final int order;

	protected Lesson(int order, String id, String title) {
		this.order = order;
		this.id = id;
		this.title = title;
	}

	/** Whether it makes sense with the settings and the controls the player has now. */
	public boolean offered() { return true; }

	/** What to do. Asked for all the time, so it can change as the player goes along. */
	public abstract String text();

	/** Puts what is needed in the room. */
	public void begin(Room room) {}

	/** Called every frame until it is done. */
	public void frame(Room room) {}

	/** Only something to read. The player says when they are done. */
	public boolean reads() { return false; }

	public abstract boolean done(Room room);

	/** What is on the screen is not the practice room but a place of the lesson's own, where nothing is to be cleared away. */
	public boolean elsewhere() { return false; }

	/** Done or skipped. */
	public void end() {}

	/** Only something to read. */
	public static Lesson read(int order, String id, String title, java.util.function.Supplier<String> text) {
		return new Lesson(order, id, title) {
			@Override public String text() { return text.get(); }
			@Override public boolean reads() { return true; }
			@Override public boolean done(Room room) { return false; }
		};
	}
}
