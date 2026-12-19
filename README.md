 # Game-HCI
> Formerly known as "JmeGamepad" and "Superior-Extended-Engine" or "SEE".
>
> Fork of [Scrappers-glitch/Superior-Extended-Engine](https://github.com/Scrappers-glitch/Superior-Extended-Engine),
> modernized for current Android Gradle Plugin / SDK / jMonkeyEngine versions and extended with
> analog controls and vehicle input logic.

## Fork additions

### Controls (`gamePad.GameStickView`)
- **Multi-touch safe:** only the first finger down controls the stick; extra fingers (button presses) no longer reset it, and lifting the controlling finger hands over to another finger that is still down.
- **Analog output:** `setAnalogStickListener(AnalogStickListener)` delivers normalized axes in `[-1, 1]` (`x` right-positive, `y` up-positive), clamped to the unit circle.
- **Radial deadzone:** `setDeadzone(float)` (default `0.08`) with continuous rescaling at the edge. Math lives in `gamePad.StickAxis` and is unit tested.
- **Fixed stick geometry:** the stick now follows the finger around the view center instead of using the old off-center pixel formula; geometry is recomputed on size changes.
- **Sensor lifecycle:** `initializeRotationSensor()` is idempotent, `deInitializeSensors()` is null-safe, sensors auto-unregister in `onDetachedFromWindow()`, and orientation updates stop until both sensor values are valid.
- **Path safety:** motion path setters lazily initialize the path/brush instead of throwing.
- The legacy `GameStickListeners` pulse API still works (pulses are now derived from the normalized axes).

```java
gameStick.setDeadzone(0.08f);
gameStick.setAnalogStickListener(new GameStickView.AnalogStickListener() {
    @Override public void onStickMoved(float x, float y) { /* -1..1, y up-positive */ }
    @Override public void onStickReleased() { /* center / coast */ }
});
```

### Vehicle input (`vehicles.VehicleInputModel`)
Pure-Java model (no Android dependencies) that converts stick axes into:
- speed-sensitive steering with a response curve and separate attack / return-to-center rates;
- throttle, brake, and a brake → hold → reverse state machine with a configurable delay.

```java
VehicleInputModel input = new VehicleInputModel();
// axisX / axisY are the latest values received from AnalogStickListener#onStickMoved()
// once per frame:
input.update(dtSeconds, axisX, axisY, forwardSpeed);
float steer = input.getSteer();     // right-positive
float throttle = input.getThrottle();
float brake = input.getBrake();
float reverse = input.getReverse();
```

### Build
- Gradle 8.13 wrapper, Android Gradle Plugin 8.9.2, `compileSdk 35`, Java 17.
- `jcenter()` removed (Maven Central + Google + JitPack only), AndroidX dependencies and jMonkeyEngine (`3.6.1-stable`) / Minie (`7.8.1`) updated.
- `local.properties` is ignored instead of tracked; manifests updated for AGP 8 namespaces, `android:exported`, and Android 12+ Bluetooth permissions.
- Library/API fixes needed by modern tooling: explicit `androidx.appcompat` style reference in `Speedometer`, and `CompatHarness.getSplashScreen()` renamed to `getSplashScreenView()` (it clashed with `Activity.getSplashScreen()`, which is final since API 31).

```bash
./gradlew :SuperiorPlugin:testDebugUnitTest    # unit tests
./gradlew :SuperiorPlugin:assembleDebug        # library AAR
./gradlew :demoApp:assembleDebug               # sample app
```

For this fork, the JitPack coordinate is
`implementation 'com.github.Charlie187-dev:Game-HCI:<tag-or-commit>'` (once JitPack has built that revision).

## [Demonstration of the library's capabilities.](https://www.youtube.com/watch?v=Gp2JJ-PCI8c) ##

##### How to implement it into your Android project :

Step 1. Add it in your root build.gradle at the end of repositories :
```gradle
	allprojects {
		repositories {
			...
			maven { url 'https://jitpack.io' }
		}
	}
  ```

Step 2. Add the dependency :
```gradle
	dependencies {
	        implementation 'com.github.Scrappers-glitch:Superior-Extended-Engine:1.x.x'
	        // Fork build (after JitPack has built the revision):
	        // implementation 'com.github.Charlie187-dev:Game-HCI:<tag-or-commit>'
	}
```

![](https://github.com/Scrappers-glitch/Superior-Extended-Engine/blob/master/SuperiorPlugin/src/main/java/com/scrappers/superiorExtendedEngine/attachments/imageSEEDemo1.png)

![](https://github.com/Scrappers-glitch/Superior-Extended-Engine/blob/master/SuperiorPlugin/src/main/java/com/scrappers/superiorExtendedEngine/attachments/imageSEEDemo2.png)

![](https://github.com/Scrappers-glitch/Superior-Extended-Engine/blob/master/SuperiorPlugin/src/main/java/com/scrappers/superiorExtendedEngine/attachments/imageSEEDemo3.png)

## Useful Tags/Code snippets: 

1) `Constraining the game pad stick using a scale factor to the coordinates calculated from the similarity of parallel triangles` : 
        <br/>
	<br/>
	Code : https://github.com/Scrappers-glitch/Superior-Extended-Engine/blob/27c6dbb65e07eb2b3096b0dd07af575cc43c54f0/SuperiorPlugin/src/main/java/com/scrappers/superiorExtendedEngine/gamePad/GameStickView.java#L335 
	<br/>
	https://www.instructables.com/A-Simple-Android-UI-Joystick/
	<br/>
	<b> Linear Interpolation : <b/>
	https://www.mathsisfun.com/data/scatter-xy-plots.html

2) `Converting vector/rectangular coordinates (vector2d) to polar coordinates (angles) :` => Used by `DrivingWheel`
	<br/>
	<br/>
	Code : https://github.com/Scrappers-glitch/Superior-Extended-Engine/blob/27c6dbb65e07eb2b3096b0dd07af575cc43c54f0/SuperiorPlugin/src/main/java/com/scrappers/superiorExtendedEngine/vehicles/DrivingWheelView.java#L213
	<br/>
 	[Trigonometry.pdf](https://github.com/Scrappers-glitch/Superior-Extended-Engine/files/7531994/Trigonometry.pdf)
	<br/>
	Arc of trig functions : https://www.mathsisfun.com/algebra/trig-inverse-sin-cos-tan.html 
	<br/>
	Java atan2 docs : https://developer.android.com/reference/java/lang/Math#atan2(double,%20double)


3) `Using the game rotation vector software sensor (Geomagnetic sensor + Gyroscope) :` => Used by `GameDrivingMatrix`
	<br/>
	<br/>
	Code : https://github.com/Scrappers-glitch/Superior-Extended-Engine/blob/27c6dbb65e07eb2b3096b0dd07af575cc43c54f0/SuperiorPlugin/src/main/java/com/scrappers/superiorExtendedEngine/gamePad/GameStickView.java#L231 
	<br/>
	https://developer.android.com/guide/topics/sensors/sensors_position#java
