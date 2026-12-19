package com.scrappers.superiorExtendedEngine.vehicles;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public class VehicleInputModelTest {

    private static final float EPS = 0.0001f;

    @Test
    public void steeringReachesFullLockAtStandstill() {
        VehicleInputModel model = new VehicleInputModel();
        model.update(0.025f, 1f, 0f, 0f);
        assertEquals(0.1f, model.getSteer(), EPS);
        for (int i = 0; i < 20; i++) {
            model.update(0.025f, 1f, 0f, 0f);
        }
        assertEquals(1f, model.getSteer(), EPS);
    }

    @Test
    public void steeringReducesAtHighSpeed() {
        VehicleInputModel.Config config = new VehicleInputModel.Config();
        VehicleInputModel model = new VehicleInputModel(config);
        for (int i = 0; i < 40; i++) {
            model.update(0.05f, 1f, 0f, config.speedSteerReference);
        }
        assertEquals(config.maxSteer * config.highSpeedSteerLimit, model.getSteer(), EPS);
    }

    @Test
    public void steeringReturnsToCenterAfterRelease() {
        VehicleInputModel model = new VehicleInputModel();
        model.update(0.1f, 1f, 0f, 0f);
        model.update(0.1f, 1f, 0f, 0f);
        assertTrue(model.getSteer() > 0f);
        model.update(0.1f, 0f, 0f, 0f);
        /* release rate is 8 units/s, so 0.1s removes 0.8 which is more than the current steer */
        assertEquals(0f, model.getSteer(), EPS);
    }

    @Test
    public void positiveThrottleAcceleratesWithoutBraking() {
        VehicleInputModel model = new VehicleInputModel();
        model.update(0.016f, 0f, 0.7f, 10f);
        assertEquals(0.7f, model.getThrottle(), EPS);
        assertEquals(0f, model.getBrake(), EPS);
        assertEquals(0f, model.getReverse(), EPS);
    }

    @Test
    public void pullingBackAtSpeedBrakesInsteadOfReversing() {
        VehicleInputModel model = new VehicleInputModel();
        for (int i = 0; i < 40; i++) {
            model.update(0.05f, 0f, -1f, 20f);
        }
        assertEquals(1f, model.getBrake(), EPS);
        assertEquals(0f, model.getReverse(), EPS);
        assertFalse(model.isReversing());
    }

    @Test
    public void reverseNeedsHoldDelayWhenNearlyStopped() {
        VehicleInputModel model = new VehicleInputModel();
        model.update(0.1f, 0f, -1f, 0f);
        model.update(0.1f, 0f, -1f, 0f);
        assertEquals(0f, model.getReverse(), EPS);
        assertEquals(1f, model.getBrake(), EPS);

        for (int i = 0; i < 4; i++) {
            model.update(0.1f, 0f, -1f, 0f);
        }
        assertTrue(model.isReversing());
        assertEquals(model.getConfig().maxReverse, model.getReverse(), EPS);
        assertEquals(0f, model.getBrake(), EPS);
    }

    @Test
    public void resetClearsState() {
        VehicleInputModel model = new VehicleInputModel();
        model.update(0.1f, 1f, 1f, 0f);
        model.reset();
        assertEquals(0f, model.getSteer(), EPS);
        assertEquals(0f, model.getThrottle(), EPS);
        assertEquals(0f, model.getBrake(), EPS);
        assertEquals(0f, model.getReverse(), EPS);
        assertFalse(model.isReversing());
    }
}
