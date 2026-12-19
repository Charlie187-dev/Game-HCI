package com.scrappers.superiorExtendedEngine.gamePad;

import static org.junit.Assert.assertEquals;

import org.junit.Test;

public class StickAxisTest {

    private static final float EPS = 0.0001f;

    @Test
    public void insideDeadzoneReturnsZero() {
        float[] out = new float[2];
        StickAxis.applyDeadzone(0.05f, -0.04f, 0.1f, out);
        assertEquals(0f, out[0], EPS);
        assertEquals(0f, out[1], EPS);
    }

    @Test
    public void outsideDeadzoneIsRescaledContinuously() {
        float[] out = new float[2];
        StickAxis.applyDeadzone(0.5f, 0f, 0.1f, out);
        assertEquals((0.5f - 0.1f) / 0.9f, out[0], EPS);
        assertEquals(0f, out[1], EPS);
    }

    @Test
    public void diagonalInputIsClampedToUnitCircle() {
        float[] out = new float[2];
        StickAxis.applyDeadzone(1f, 1f, 0f, out);
        float magnitude = (float) Math.sqrt(out[0] * out[0] + out[1] * out[1]);
        assertEquals(1f, magnitude, EPS);
        assertEquals(out[0], out[1], EPS);
    }

    @Test
    public void clampToCircleScalesDisplacement() {
        float[] out = new float[2];
        StickAxis.clampToCircle(300f, 400f, 250f, out);
        assertEquals(150f, out[0], EPS);
        assertEquals(200f, out[1], EPS);
    }

    @Test
    public void clampToCircleWithZeroRadiusReturnsZero() {
        float[] out = new float[]{9f, 9f};
        StickAxis.clampToCircle(30f, 40f, 0f, out);
        assertEquals(0f, out[0], EPS);
        assertEquals(0f, out[1], EPS);
    }
}
