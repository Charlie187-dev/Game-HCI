package com.scrappers.superiorExtendedEngine.vehicles;

/**
 * Turns raw analog stick axes into driver inputs: speed-sensitive steering with
 * rate limiting and a throttle / brake / reverse state machine.
 * <p>
 * Pure Java (no Android dependencies) so it can be unit tested on the JVM and
 * driven from any input source (touch stick, physical gamepad, keyboard).
 * <p>
 * Axis convention: {@code steerAxis} in [-1, 1] (+1 = right), {@code throttleAxis}
 * in [-1, 1] (+1 = accelerate, -1 = brake / reverse).
 */
public final class VehicleInputModel {

    /** Tunable parameters. Defaults are conservative and internally consistent. */
    public static final class Config {
        /** Normalized steering lock at standstill. */
        public float maxSteer = 1f;
        /** Fraction of {@link #maxSteer} still available at {@link #speedSteerReference} and above. */
        public float highSpeedSteerLimit = 0.35f;
        /** Forward speed (game units, m/s) at which steering is fully reduced. */
        public float speedSteerReference = 30f;
        /** Steering units per second while turning into the input. */
        public float steerAttackRate = 4f;
        /** Steering units per second while returning toward center or counter-steering. */
        public float steerReleaseRate = 8f;
        /** Response curve exponent; values above 1 give finer control near center. */
        public float steerCurveExponent = 1.6f;
        /** How long reverse must be held with the car nearly stopped before reverse engages. */
        public float reverseDelaySeconds = 0.35f;
        /** Forward speed below which reverse may engage. */
        public float maxReverseSpeed = 3f;
        /** Reverse throttle cap as a fraction of full input. */
        public float maxReverse = 0.6f;
    }

    private final Config config;

    private float steer;
    private float throttle;
    private float brake;
    private float reverse;
    private float reverseHoldTime;
    private boolean reversing;

    public VehicleInputModel() {
        this(new Config());
    }

    public VehicleInputModel(Config config) {
        if (config == null) {
            throw new IllegalArgumentException("config must not be null");
        }
        this.config = config;
    }

    public Config getConfig() {
        return config;
    }

    /**
     * Advances the model by {@code dt} seconds.
     *
     * @param dt           frame delta in seconds; values are clamped to [0, 0.1]
     * @param steerAxis    horizontal axis, right positive
     * @param throttleAxis vertical axis, up (accelerate) positive
     * @param forwardSpeed current forward speed in game units (negative = reversing)
     */
    public void update(float dt, float steerAxis, float throttleAxis, float forwardSpeed) {
        float step = clamp(dt, 0f, 0.1f);
        updateSteering(step, clamp(steerAxis, -1f, 1f), forwardSpeed);
        updateThrottle(step, clamp(throttleAxis, -1f, 1f), forwardSpeed);
    }

    private void updateSteering(float dt, float steerAxis, float forwardSpeed) {
        float speedRatio = clamp(Math.abs(forwardSpeed) / Math.max(0.001f, config.speedSteerReference), 0f, 1f);
        float limit = config.maxSteer * lerp(1f, config.highSpeedSteerLimit, speedRatio);
        float curved = applyCurve(steerAxis, config.steerCurveExponent);
        float target = curved * limit;

        boolean returningToCenter = Math.abs(target) < Math.abs(steer) && (target == 0f || (target > 0f) == (steer > 0f));
        float rate = returningToCenter ? config.steerReleaseRate : config.steerAttackRate;
        steer = moveToward(steer, target, rate * dt);
    }

    private void updateThrottle(float dt, float throttleAxis, float forwardSpeed) {
        if (throttleAxis > 0f) {
            throttle = throttleAxis;
            brake = 0f;
            reverse = 0f;
            reverseHoldTime = 0f;
            reversing = false;
        } else if (throttleAxis < 0f) {
            float amount = -throttleAxis;
            throttle = 0f;
            if (forwardSpeed > config.maxReverseSpeed) {
                brake = amount;
                reverse = 0f;
                reverseHoldTime = 0f;
                reversing = false;
            } else {
                reverseHoldTime += dt;
                if (reversing || reverseHoldTime >= config.reverseDelaySeconds) {
                    reversing = true;
                    brake = 0f;
                    reverse = amount * config.maxReverse;
                } else {
                    brake = amount;
                    reverse = 0f;
                }
            }
        } else {
            throttle = 0f;
            brake = 0f;
            reverse = 0f;
            reverseHoldTime = 0f;
            reversing = false;
        }
    }

    /** Resets all outputs and timers, e.g. when the app is paused or input is lost. */
    public void reset() {
        steer = 0f;
        throttle = 0f;
        brake = 0f;
        reverse = 0f;
        reverseHoldTime = 0f;
        reversing = false;
    }

    /** Current steering input in [-maxSteer, maxSteer], right positive. */
    public float getSteer() {
        return steer;
    }

    /** Current forward throttle in [0, 1]. */
    public float getThrottle() {
        return throttle;
    }

    /** Current brake input in [0, 1]. */
    public float getBrake() {
        return brake;
    }

    /** Current reverse throttle in [0, maxReverse]. */
    public float getReverse() {
        return reverse;
    }

    /** True while reverse gear is engaged. */
    public boolean isReversing() {
        return reversing;
    }

    private static float applyCurve(float value, float exponent) {
        if (exponent <= 0f || value == 0f) {
            return value;
        }
        float magnitude = (float) Math.pow(Math.abs(value), exponent);
        return Math.copySign(magnitude, value);
    }

    private static float moveToward(float current, float target, float maxDelta) {
        float delta = target - current;
        if (Math.abs(delta) <= maxDelta) {
            return target;
        }
        return current + Math.copySign(maxDelta, delta);
    }

    private static float lerp(float a, float b, float t) {
        return a + (b - a) * t;
    }

    private static float clamp(float value, float min, float max) {
        return value < min ? min : Math.min(value, max);
    }
}
