package com.scrappers.superiorExtendedEngine.gamePad;

import android.annotation.SuppressLint;
import android.content.Context;
import android.content.pm.ActivityInfo;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.hardware.Sensor;
import android.hardware.SensorEvent;
import android.hardware.SensorEventListener;
import android.hardware.SensorManager;
import android.os.Looper;
import android.util.AttributeSet;
import android.view.MotionEvent;
import android.view.View;
import android.widget.ImageView;
import android.widget.Toast;

import com.jme3.app.SimpleApplication;
import com.jme3.bullet.control.VehicleControl;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AppCompatActivity;
import androidx.cardview.widget.CardView;
import androidx.core.content.ContextCompat;

public class GameStickView extends CardView implements SensorEventListener, View.OnTouchListener {

    private static final int INVALID_POINTER = -1;
    /** Multiplier that keeps the legacy pulse callbacks in a similar range to the original pixel-based scale. */
    private static final float LEGACY_PULSE_SCALE = 6f;

    private ImageView stick;
    private Path stickPath;
    private Paint stickBrush;
    private boolean stickPathEnabled;

    // Geometry of the stick inside this view (in pixels).
    private int stickSize;
    private float restX;
    private float restY;
    private float centerX;
    private float centerY;
    private float travelRadius;
    private boolean geometryReady;

    // Touch state: only the first finger down controls the stick.
    private int activePointerId = INVALID_POINTER;
    private boolean touching;
    private float lastTouchX;
    private float lastTouchY;
    private final float[] displacement = new float[2];
    private final float[] axis = new float[2];

    private SensorManager sensorManager;
    private boolean sensorsRegistered;
    private boolean hasAccelerometerValues;
    private boolean hasMagneticValues;
    private final float[] rotationMatrix = new float[9];
    private final float[] accelerometerValues = new float[3];
    private final float[] magneticFieldValues = new float[3];
    private final float[] orientationResults = new float[3];
    private float xTolerance = 150f;
    private float yTolerance = 150f;
    private float deadzone = StickAxis.DEFAULT_DEADZONE;
    private GameStickListeners gameStickListeners;
    private AnalogStickListener analogStickListener;

    public GameStickView(Context context) {
        super(context);
    }

    public GameStickView(@NonNull Context context, @Nullable AttributeSet attrs) {
        super(context, attrs);
    }

    public GameStickView(@NonNull Context context, @Nullable AttributeSet attrs, int defStyleAttr) {
        super(context, attrs, defStyleAttr);
    }

    /**
     * initializes game Stick holder
     *
     * @param stickViewBackground background drawable
     */
    public void initializeGameStickHolder(int stickViewBackground) {
        runOnUi(() -> {
            /*setting the background of the gameStickView ,elevation,focus behaviour */
            this.setBackground(ContextCompat.getDrawable(getContext(), stickViewBackground));
            this.setElevation(40.20f);
        });
    }

    /**
     * Initializes the gameStick view that would move the vehicle along the way
     * this is a brief way of calculations (for the illustrations) only :->
     *
     * @param stickBackground background drawable for the game Stick
     * @param stickImage      the game Stick image
     * @param stickSize       the stick size ( preferred : 100 , 150 , 200 ); in px
     * @apiNote <img src='image.png' width=300 height=200/>
     */
    @SuppressLint("ClickableViewAccessibility")
    public void initializeGameStick(int stickBackground, int stickImage, int stickSize) {
        runOnUi(() -> {
            this.stickSize = stickSize;
            this.setTag(this.getClass().getName());
            this.setOnTouchListener(this);

            stick = new ImageView(getContext());
            stick.setBackground(ContextCompat.getDrawable(getContext(), stickBackground));
            stick.setImageDrawable(ContextCompat.getDrawable(getContext(), stickImage));
            stick.setClipToOutline(true);
            stick.setFocusable(false);
            LayoutParams stickDimensionalAttrs = new LayoutParams(stickSize, stickSize);
            stick.setLayoutParams(stickDimensionalAttrs);

            /* add the stick to the stickView CardView, then center it */
            this.addView(stick);
            this.computeGeometry(getMeasuredWidth(), getMeasuredHeight());
            this.neutralizeStickInternal();
        });
    }

    /**
     * initializes a drawing pen for the moving stick
     */
    public void initializeStickPath() {
        /*Define the stickPath & stickBrush */
        stickPath = new Path();
        stickBrush = new Paint();
        stickBrush.setAntiAlias(true);
        stickBrush.setDither(true);
        stickBrush.setStyle(Paint.Style.STROKE);
        stickBrush.setStrokeJoin(Paint.Join.ROUND);
        stickBrush.setStrokeCap(Paint.Cap.ROUND);
        stickBrush.setXfermode(null);
        stickBrush.setAlpha(0xff);
    }

    /**
     * @apiNote Internal use only , don't use it in your game context
     */
    public void setMotionPathStrokeWidth(int width) {
        ensurePath();
        stickBrush.setStrokeWidth(width);
    }

    /**
     * @apiNote Internal use only , don't use it in your game context
     */
    public void setMotionPathColor(int color) {
        ensurePath();
        stickBrush.setColor(color);
    }

    /**
     * @apiNote Internal use only , don't use it in your game context
     */
    public void setStickPathEnabled(boolean stickPathEnabled) {
        this.stickPathEnabled = stickPathEnabled;
    }

    private boolean isStickPathEnabled() {
        return stickPathEnabled && stickPath != null && stickBrush != null;
    }

    private void ensurePath() {
        if (stickBrush == null) {
            initializeStickPath();
        }
    }

    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        if (stickPath != null && stickBrush != null) {
            canvas.drawPath(stickPath, stickBrush);
        }
    }

    @Override
    protected void onSizeChanged(int w, int h, int oldw, int oldh) {
        super.onSizeChanged(w, h, oldw, oldh);
        computeGeometry(w, h);
        if (!touching) {
            neutralizeStickInternal();
        }
    }

    @Override
    protected void onDetachedFromWindow() {
        super.onDetachedFromWindow();
        deInitializeSensors();
    }

    /**
     * Creates a Vehicle~GameStick~Speedometer linkage of data & remote method invocations.
     *
     * @param speedometer        speedometer instance
     * @param game               jmeGame instance
     * @param vehicleControl     your vehicle control instance defined in a jme game
     * @param inertialThreshold  is basically an float number , multiply this number
     *                           by the Linear velocity of the vehicle in the direction of Z-axis, so as the result is the virtual speed displayed on the speedometer
     *                           calculated from the linear velocity of the car in the direction of Z axis (front of the car/back of the car).
     */
    public void createSpeedometerLink(Speedometer speedometer, SimpleApplication game, VehicleControl vehicleControl, float inertialThreshold) {
        /*for more thread safety*/
        Speedometer.InertialListener inertialListener = new Speedometer.InertialListener(speedometer, (AppCompatActivity) getContext(), vehicleControl);
        inertialListener.setScaleFactor(inertialThreshold);
        game.enqueue(() -> game.getStateManager().attach(inertialListener));
    }

    /**
     * Computes the rest position, center and travel radius from the view size.
     * Uses measured dimensions when available, falling back to layout params.
     */
    private void computeGeometry(int width, int height) {
        int w = width;
        int h = height;
        if (w <= 0 && getLayoutParams() != null && getLayoutParams().width > 0) {
            w = getLayoutParams().width;
        }
        if (h <= 0 && getLayoutParams() != null && getLayoutParams().height > 0) {
            h = getLayoutParams().height;
        }
        if (w <= 0 || h <= 0 || stickSize <= 0) {
            geometryReady = false;
            return;
        }
        centerX = w / 2f;
        centerY = h / 2f;
        /* max distance the stick center may travel from the view center */
        travelRadius = Math.max(0f, Math.min(centerX, centerY) - stickSize / 2f);
        restX = centerX - stickSize / 2f;
        restY = centerY - stickSize / 2f;
        geometryReady = true;
    }

    private void neutralizeStickInternal() {
        if (stickPath != null) {
            stickPath.reset();
        }
        if (stick != null) {
            stick.setX(restX);
            stick.setY(restY);
        }
    }

    private void moveStick(float x, float y) {
        if (stick != null) {
            stick.setX(x);
            stick.setY(y);
        }
    }

    /**
     * updatable via the device sensors
     *
     * @param pulse angle of rotation in degrees converted to pulses
     */
    private void steerUsingDeviceOrientation(float pulse) {
        /* doing interval(threshold) to start steering from ; ie ]-12,12[ are kept spare of steer listeners
        note : there are no mathematical formula fo these values , they are captured from physical testing & personal conclusions*/
        if (pulse < -12) {
            if (gameStickListeners != null) {
                gameStickListeners.steerRT(pulse / 10);
            }
        } else if (pulse > 12) {
            if (gameStickListeners != null) {
                gameStickListeners.steerLT(pulse / 10);
            }
        }
    }

    @Override
    public void onSensorChanged(SensorEvent sensorEvent) {
        if (sensorEvent == null || sensorEvent.sensor == null) {
            return;
        }
        int type = sensorEvent.sensor.getType();
        if (type == Sensor.TYPE_ACCELEROMETER) {
            System.arraycopy(sensorEvent.values, 0, accelerometerValues, 0, Math.min(3, sensorEvent.values.length));
            hasAccelerometerValues = true;
        } else if (type == Sensor.TYPE_MAGNETIC_FIELD) {
            System.arraycopy(sensorEvent.values, 0, magneticFieldValues, 0, Math.min(3, sensorEvent.values.length));
            hasMagneticValues = true;
        } else {
            return;
        }
        if (!hasAccelerometerValues || !hasMagneticValues) {
            return;
        }
        /* Computes the inclination matrix(I) , as well as the rotation matrix(R)
         * transforming a vector from the device coordinate system to the
         * world's coordinate system which is defined as a direct orthonormal basis
         * the result is stored in #{rotationMatrix} in 3(columns)*3(rows) matrix & #{inclinationMatrix}if exists*/
        if (!SensorManager.getRotationMatrix(rotationMatrix, null, accelerometerValues, magneticFieldValues)) {
            return;
        }
        /* get the device orientation angles in Radian & stores the result in orientationResults 3(columns)*1(rows) matrix*/
        SensorManager.getOrientation(rotationMatrix, orientationResults);
        /*validate the values to the steeringUsingDeviceOrientationListener*/
        steerUsingDeviceOrientation((float) Math.toDegrees(orientationResults[1]));
    }

    @Override
    public void onAccuracyChanged(Sensor sensor, int i) {
    }

    /**
     * initializes Game sensors for steering RT & LT currently , supports only {@link ActivityInfo#SCREEN_ORIENTATION_LANDSCAPE} no ReverseLandscape
     */
    public void initializeRotationSensor() {
        if (sensorsRegistered) {
            return;
        }
        try {
            SensorManager manager = (SensorManager) getContext().getSystemService(Context.SENSOR_SERVICE);
            if (manager == null) {
                Toast.makeText(getContext(), "Please ensure your device is supported !", Toast.LENGTH_LONG).show();
                return;
            }
            Sensor accelerometerSensor = manager.getDefaultSensor(Sensor.TYPE_ACCELEROMETER);
            Sensor magneticFieldSensor = manager.getDefaultSensor(Sensor.TYPE_MAGNETIC_FIELD);
            if (accelerometerSensor == null || magneticFieldSensor == null) {
                Toast.makeText(getContext(), "Please ensure your device is supported !", Toast.LENGTH_LONG).show();
                return;
            }
            boolean accelerometerOk = manager.registerListener(this, accelerometerSensor, SensorManager.SENSOR_DELAY_NORMAL);
            boolean magneticOk = manager.registerListener(this, magneticFieldSensor, SensorManager.SENSOR_DELAY_NORMAL);
            if (!accelerometerOk || !magneticOk) {
                manager.unregisterListener(this);
                return;
            }
            sensorManager = manager;
            sensorsRegistered = true;
        } catch (Exception error) {
            deInitializeSensors();
            error.printStackTrace();
        }
    }

    /**
     * Unregisters the rotation sensors. Safe to call multiple times or before
     * {@link #initializeRotationSensor()}.
     */
    public void deInitializeSensors() {
        if (sensorManager != null) {
            try {
                sensorManager.unregisterListener(this);
            } catch (Exception ignored) {
                // The sensor service may already be gone during teardown.
            }
        }
        sensorManager = null;
        sensorsRegistered = false;
        hasAccelerometerValues = false;
        hasMagneticValues = false;
    }

    public SensorManager getSensorManager() {
        return sensorManager;
    }

    @SuppressLint("ClickableViewAccessibility")
    @Override
    public boolean onTouch(View v, MotionEvent event) {
        if (v.getTag() == null || !String.valueOf(v.getTag()).equals(this.getClass().getName())) {
            return false;
        }
        if (!geometryReady) {
            computeGeometry(getWidth(), getHeight());
            if (!geometryReady) {
                computeGeometry(getMeasuredWidth(), getMeasuredHeight());
            }
            if (!geometryReady) {
                return true;
            }
        }
        switch (event.getActionMasked()) {
            case MotionEvent.ACTION_DOWN:
                activePointerId = event.getPointerId(0);
                touching = true;
                if (isStickPathEnabled()) {
                    stickPath.reset();
                    stickPath.moveTo(event.getX(), event.getY());
                }
                lastTouchX = event.getX();
                lastTouchY = event.getY();
                updateFromTouch(event.getX(), event.getY());
                invalidate();
                return true;

            case MotionEvent.ACTION_POINTER_DOWN:
                /* Keep the first finger in control; extra fingers (e.g. a button press) are ignored here. */
                return true;

            case MotionEvent.ACTION_MOVE: {
                int index = event.findPointerIndex(activePointerId);
                if (index < 0) {
                    releaseStick();
                    return true;
                }
                float tx = event.getX(index);
                float ty = event.getY(index);
                if (isStickPathEnabled()) {
                    stickPath.quadTo(lastTouchX, lastTouchY, tx, ty);
                }
                lastTouchX = tx;
                lastTouchY = ty;
                updateFromTouch(tx, ty);
                invalidate();
                return true;
            }

            case MotionEvent.ACTION_POINTER_UP: {
                int pointerIndex = event.getActionIndex();
                if (event.getPointerId(pointerIndex) == activePointerId) {
                    /* The controlling finger lifted; hand control to another finger that is still down. */
                    int replacementIndex = pointerIndex == 0 ? 1 : 0;
                    if (replacementIndex < event.getPointerCount()) {
                        activePointerId = event.getPointerId(replacementIndex);
                        lastTouchX = event.getX(replacementIndex);
                        lastTouchY = event.getY(replacementIndex);
                        updateFromTouch(lastTouchX, lastTouchY);
                    } else {
                        releaseStick();
                    }
                }
                return true;
            }

            case MotionEvent.ACTION_UP:
            case MotionEvent.ACTION_CANCEL:
                releaseStick();
                return true;

            default:
                return true;
        }
    }

    /**
     * Converts a touch position into stick position and normalized axes.
     */
    private void updateFromTouch(float touchX, float touchY) {
        float dx = touchX - centerX;
        float dy = touchY - centerY;
        StickAxis.clampToCircle(dx, dy, travelRadius, displacement);
        moveStick(restX + displacement[0], restY + displacement[1]);

        float normX = travelRadius > 0f ? displacement[0] / travelRadius : 0f;
        float screenNormY = travelRadius > 0f ? displacement[1] / travelRadius : 0f;
        /* screen Y grows downward; report Y up-positive */
        StickAxis.applyDeadzone(normX, -screenNormY, deadzone, axis);

        if (analogStickListener != null) {
            analogStickListener.onStickMoved(axis[0], axis[1]);
        }
        dispatchLegacyListeners(axis[0], axis[1]);
    }

    private void dispatchLegacyListeners(float x, float y) {
        if (gameStickListeners == null) {
            return;
        }
        float toleranceX = travelRadius > 0f ? xTolerance / travelRadius : 1f;
        float toleranceY = travelRadius > 0f ? yTolerance / travelRadius : 1f;
        if (y > toleranceY) {
            gameStickListeners.accelerate(y * LEGACY_PULSE_SCALE);
        } else if (y < -toleranceY) {
            gameStickListeners.reverseTwitch(-y * LEGACY_PULSE_SCALE);
        }
        if (x > toleranceX) {
            gameStickListeners.steerRT(-x * LEGACY_PULSE_SCALE);
        } else if (x < -toleranceX) {
            gameStickListeners.steerLT(-x * LEGACY_PULSE_SCALE);
        }
    }

    private void releaseStick() {
        if (!touching) {
            return;
        }
        touching = false;
        activePointerId = INVALID_POINTER;
        neutralizeStickInternal();
        if (analogStickListener != null) {
            analogStickListener.onStickReleased();
        }
        if (gameStickListeners != null) {
            gameStickListeners.neutralizeState(restX / 100f, restY / 100f);
        }
        invalidate();
    }

    private void runOnUi(Runnable action) {
        if (Looper.myLooper() == Looper.getMainLooper()) {
            action.run();
        } else {
            post(action);
        }
    }

    /**
     * Legacy threshold in pixels, relative to the stick center, before the
     * {@link GameStickListeners} callbacks fire. The analog listener is unaffected.
     */
    public void setxTolerance(float xTolerance) {
        this.xTolerance = xTolerance;
    }

    /**
     * Legacy threshold in pixels, relative to the stick center, before the
     * {@link GameStickListeners} callbacks fire. The analog listener is unaffected.
     */
    public void setyTolerance(float yTolerance) {
        this.yTolerance = yTolerance;
    }

    /**
     * Radial deadzone in [0, 0.95] applied to the {@link AnalogStickListener}
     * axes and to the legacy callbacks. Defaults to {@link StickAxis#DEFAULT_DEADZONE}.
     */
    public void setDeadzone(float deadzone) {
        this.deadzone = StickAxis.clamp(deadzone, 0f, 0.95f);
    }

    public float getDeadzone() {
        return deadzone;
    }

    /** True while a finger is actively controlling the stick. */
    public boolean isTouching() {
        return touching;
    }

    /**
     * Legacy pulse-based listener kept for compatibility with existing games.
     * Prefer {@link AnalogStickListener}.
     */
    public interface GameStickListeners {
        void accelerate(float pulse);

        void reverseTwitch(float pulse);

        void steerRT(float pulse);

        void steerLT(float pulse);

        void neutralizeState(float pulseX, float pulseY);
    }

    public void setGameStickListeners(GameStickListeners gameStickListeners) {
        this.gameStickListeners = gameStickListeners;
    }

    /**
     * Normalized analog output: {@code x} is right-positive and {@code y} is
     * up-positive, both in [-1, 1] after the deadzone and clamped to the unit circle.
     */
    public interface AnalogStickListener {
        void onStickMoved(float x, float y);

        void onStickReleased();
    }

    public void setAnalogStickListener(AnalogStickListener analogStickListener) {
        this.analogStickListener = analogStickListener;
    }
}
