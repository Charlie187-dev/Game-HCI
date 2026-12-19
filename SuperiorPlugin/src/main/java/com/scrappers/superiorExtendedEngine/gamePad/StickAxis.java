package com.scrappers.superiorExtendedEngine.gamePad;

/**
 * Pure math helpers for analog stick input.
 * <p>
 * Input axes are expected in [-1, 1] with +X pointing right and +Y pointing up.
 * All methods are allocation-free so they can be called from touch handlers.
 */
public final class StickAxis {

    public static final float DEFAULT_DEADZONE = 0.08f;

    private StickAxis() {
    }

    /**
     * Applies a radial deadzone and rescales the remaining travel so output is
     * continuous at the deadzone edge. The result is clamped to the unit circle.
     *
     * @param x        raw X axis, right positive
     * @param y        raw Y axis, up positive
     * @param deadzone deadzone radius in [0, 0.95]
     * @param out      two-element array receiving the filtered {x, y}
     */
    public static void applyDeadzone(float x, float y, float deadzone, float[] out) {
        if (out == null || out.length < 2) {
            throw new IllegalArgumentException("out must have at least 2 elements");
        }
        float dz = clamp(deadzone, 0f, 0.95f);
        float magnitude = (float) Math.sqrt(x * x + y * y);
        if (magnitude <= dz || magnitude == 0f) {
            out[0] = 0f;
            out[1] = 0f;
            return;
        }
        float scaled = Math.min(1f, (magnitude - dz) / (1f - dz)) / magnitude;
        out[0] = clamp(x * scaled, -1f, 1f);
        out[1] = clamp(y * scaled, -1f, 1f);
    }

    /**
     * Clamps a raw displacement to a circle of the given radius.
     *
     * @param dx     displacement X in pixels
     * @param dy     displacement Y in pixels
     * @param radius maximum allowed displacement; values {@code <= 0} clamp to zero
     * @param out    two-element array receiving the clamped {x, y}
     */
    public static void clampToCircle(float dx, float dy, float radius, float[] out) {
        if (out == null || out.length < 2) {
            throw new IllegalArgumentException("out must have at least 2 elements");
        }
        if (radius <= 0f) {
            out[0] = 0f;
            out[1] = 0f;
            return;
        }
        float magnitude = (float) Math.sqrt(dx * dx + dy * dy);
        if (magnitude <= radius || magnitude == 0f) {
            out[0] = dx;
            out[1] = dy;
            return;
        }
        float scale = radius / magnitude;
        out[0] = dx * scale;
        out[1] = dy * scale;
    }

    public static float clamp(float value, float min, float max) {
        return value < min ? min : Math.min(value, max);
    }
}
