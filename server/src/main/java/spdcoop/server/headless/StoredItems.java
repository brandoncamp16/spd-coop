package spdcoop.server.headless;

import com.shatteredpixel.shatteredpixeldungeon.items.Item;
import java.util.List;

/** A floor that puts away what lies on it while a boss rebuilds it, and brings it back afterwards. */
public interface StoredItems {
	List<Item> spdcoop$stored();
}
