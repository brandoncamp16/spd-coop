package spdcoop.controller.logic;

/**
 * Converts a screen-style stick position (x right-positive, y down-positive, both in [-1, 1])
 * into a walk magnitude with dead-zone scaling and an 8-way direction with hysteresis.
 */
public final class StickMath {

    /** Half sector (22.5) plus hysteresis band (8) in degrees. */
    private static final double HOLD = 30.5;

    private StickMath() {
    }

    /** How far to push the cursor over an enemy, so that it goes at 45% of its speed. The game ignores anything under 0.2. */
    public static float sticky(float push) {
        return Math.max(0.21f, push * 0.587f);
    }

    /** Radius after clamping, with the dead zone removed and rescaled to [0, 1]. */
    public static float magnitude(float x, float y, float deadZone) {
        float dz = clampDeadZone(deadZone);
        float r = (float) Math.sqrt((double) x * x + (double) y * y);
        if (r > 1.0f) {
            r = 1.0f;
        }
        if (r <= dz) {
            return 0.0f;
        }
        return (r - dz) / (1.0f - dz);
    }

    /** Clockwise sector 0=N .. 7=NW, or -1 when the stick is inside the dead zone. */
    public static int direction(float x, float y, float deadZone, int previous) {
        if (magnitude(x, y, deadZone) == 0.0f) {
            return -1;
        }
        double angle = Math.toDegrees(Math.atan2(x, -y));
        angle = ((angle % 360.0) + 360.0) % 360.0;
        int plain = (int) Math.round(angle / 45.0) % 8;
        if (previous >= 0 && previous <= 7) {
            double diff = Math.abs(angle - previous * 45.0) % 360.0;
            if (diff > 180.0) {
                diff = 360.0 - diff;
            }
            if (diff <= HOLD) {
                return previous;
            }
        }
        return plain;
    }

    private static float clampDeadZone(float deadZone) {
        if (deadZone < 0.0f) {
            return 0.0f;
        }
        return deadZone > 0.95f ? 0.95f : deadZone;
    }
}
