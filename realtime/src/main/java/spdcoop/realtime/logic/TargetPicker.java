package spdcoop.realtime.logic;

import java.util.List;

/** Chooses which enemy a hero strikes. Drafted by the local model; see docs/progress.md. */
public final class TargetPicker {
  public record Foe(int id, int distance, int hp, boolean hostile, boolean awake, boolean visible, boolean invulnerable, boolean avoid) {}
  public enum Mode { AUTO, MANUAL }

  private TargetPicker() {}

  /** Returns the id of the foe to strike now, or -1 for none. */
  public static int pick(List<Foe> foes, int reach, Mode mode, int tappedId, int currentId, boolean heroInvisible, boolean attackPressed) {
    if (mode == null) {
      return -1;
    }
    if (foes == null || foes.isEmpty()) {
      return -1;
    }

    if (mode == Mode.MANUAL) {
      if (!attackPressed) {
        return -1;
      }
      Foe tapped = findStrikeable(foes, reach, tappedId);
      if (tapped != null) {
        return tapped.id();
      }
      Foe best = bestAutoTarget(foes, reach);
      return best == null ? -1 : best.id();
    }

    // AUTO
    Foe tapped = findStrikeable(foes, reach, tappedId);
    if (tapped != null) {
      return tapped.id();
    }
    if (heroInvisible) {
      return -1;
    }
    Foe current = findAutoTarget(foes, reach, currentId);
    if (current != null) {
      return current.id();
    }
    Foe best = bestAutoTarget(foes, reach);
    return best == null ? -1 : best.id();
  }

  private static Foe findStrikeable(List<Foe> foes, int reach, int id) {
    if (id == -1) {
      return null;
    }
    for (Foe f : foes) {
      if (f != null && f.id() == id && strikeable(f, reach)) {
        return f;
      }
    }
    return null;
  }

  private static Foe findAutoTarget(List<Foe> foes, int reach, int id) {
    if (id == -1) {
      return null;
    }
    for (Foe f : foes) {
      if (f != null && f.id() == id && autoTarget(f, reach)) {
        return f;
      }
    }
    return null;
  }

  private static Foe bestAutoTarget(List<Foe> foes, int reach) {
    Foe best = null;
    for (Foe f : foes) {
      if (f == null || !autoTarget(f, reach)) {
        continue;
      }
      if (best == null || better(f, best)) {
        best = f;
      }
    }
    return best;
  }

  private static boolean strikeable(Foe f, int reach) {
    return f.hostile() && f.visible() && !f.invulnerable() && f.distance() >= 1 && f.distance() <= reach;
  }

  private static boolean autoTarget(Foe f, int reach) {
    return strikeable(f, reach) && f.awake() && !f.avoid();
  }

  private static boolean better(Foe a, Foe b) {
    if (a.distance() != b.distance()) {
      return a.distance() < b.distance();
    }
    if (a.hp() != b.hp()) {
      return a.hp() < b.hp();
    }
    return a.id() < b.id();
  }
}
