# CarPeek Cam

See any side of your car from the driver's seat. CarPeek Cam shows your phone's back camera live on the Android Auto screen while you park.

[![Download the APK](.github/images/download-button.svg)](https://github.com/umesh-here/carpeek-cam/releases/latest/download/carpeek-cam.apk)

For Android 11 or newer. After downloading, follow the [install steps](#install-it-on-a-phone-and-use-it-in-a-car). All versions are on the [Releases page](https://github.com/umesh-here/carpeek-cam/releases).

https://github.com/user-attachments/assets/447b4e8f-db7d-4cd8-ba91-10b183a58ff2

*Animated demo, 35 seconds, no sound.*

## What you can use it for

- **Tight parking:** a friend stands outside and points the phone at the corner you can't see. You watch the gap on the car screen.
- **Any side of the car:** front, rear, wheels, kerb or doors. Just move the phone.
- **On your own:** put the phone in a mount and see what its camera sees. It's a live view only, not a dash cam, because the app doesn't record.

A person or a phone mount inside the car holds the phone. It isn't fixed to the outside of the car.

![Example: a passenger points the phone at a wheel, and the driver sees it live on the car screen](.github/images/how-it-works.svg)

> **Status:** version 1.0, tested live in a real car and on multiple phones. It should work in any car with Android Auto.

## Features

- **Live view** on the phone and the car screen at the same time
- **Torch and wide lens**, switched from the phone or, if you turn it on, from the car screen
- **Automatic rotation**, so the picture stays upright however the phone is held
- **Speed limit:** hides the picture on the car screen above 10 km/h (adjustable)
- **Auto-stop** after 3 minutes (adjustable)
- **Car pop-up** when the camera goes live; tap it to open the view
- **Private by design:** the camera runs only while the app is open on the phone. The app doesn't save or upload video, and it doesn't ask for internet access.

![The picture shows while the app is open, hides on the car screen above 10 km/h, and turns off when the app is closed](.github/images/when-it-shows.svg)

## Safety

- Use it only for parking or at crawling speed. The driver is always responsible for checking around the car.
- The person holding the phone must stand to the side, clear of the wheels, and never in the car's path. Stop the car if you can't see them.
- **The speed limit needs GPS.** With no GPS speed (for example in a basement), or without precise location permission, the picture stays visible at any speed. Turn on "Show technical details" to see whether the app has a speed reading.

## How to use it

1. Connect the phone to Android Auto.
2. Open **CarPeek Cam** on the phone and allow camera, precise location and notifications.
3. On the car screen, tap the pop-up or open CarPeek Cam from the app list.
4. Point the phone at the part of the car you want to see, or put it in a mount.
5. Press **STOP**, or leave the app, to turn the camera off.

## Build and install

You need:

- JDK 17 or newer
- Android SDK with platform 36
- A phone with Android 11 or newer and Android Auto (Car API level 7 or newer)

Tell Gradle where the Android SDK is, either with the `ANDROID_HOME` environment variable or with a `local.properties` file in the project folder:

```properties
sdk.dir=/path/to/android-sdk
```

Then build and install:

```bash
./gradlew assembleDebug
adb install -r build/outputs/apk/debug/carpeek-cam-debug.apk
```

On Windows, use `gradlew.bat assembleDebug`.

Don't reinstall while the app is open on the car screen, because Android Auto can freeze until you reconnect.

### Install it on a phone and use it in a car

You don't need a computer for this part, only the APK file.

1. On the phone, [download the APK](https://github.com/umesh-here/carpeek-cam/releases/latest/download/carpeek-cam.apk) and open it. If Android asks, allow your browser or file app to install unknown apps.
2. **Samsung phones:** if the install is blocked, turn off **Auto Blocker** in the phone's security settings, install the app, then turn it back on.
3. Open the phone's **Android Auto** settings, scroll down and tap **Version** about 10 times to turn on developer mode.
4. Open the **⋮** menu, choose **Developer settings** and turn on **Unknown sources**.
5. Disconnect the phone from the car and connect it again. CarPeek Cam should be in the car's app list. If it isn't, look in Android Auto settings under **Customise launcher**.

This has worked on multiple phones, but it isn't guaranteed. Google says "Unknown sources" [doesn't cover this type of app](https://developer.android.com/training/cars/testing), so it may not appear on every phone, and an Android Auto update could stop it working.

Only install an APK that you built yourself or got from this repository.

## Settings

| Setting | Default | Choices |
|---|---|---|
| Frame rate | 15 fps | 10, 15, 24, 30 |
| Picture quality | 1280 x 720 | 640 x 480, 1280 x 720, 1920 x 1080 |
| Fill the car screen | On | On (crops edges), Off (black bars) |
| Rotation on the car screen | Automatic | Automatic, 0°, 90°, 180°, 270° |
| Start with the wide lens | Off | On, Off |
| Stop automatically after | 3 minutes | 1, 3, 5, 10 minutes, Never |
| Hide the feed on the car screen above | 10 km/h | 5, 10, 15, 20 km/h |
| Pop-up when live | On | On, Off |
| Buttons on the car screen | Off | On, Off |
| Show technical details | Off | On, Off |

Opening Settings stops the camera. Changes apply when you go back.

## How it works

Everything runs on the phone. The car only displays what Android Auto sends it.

```text
Phone camera ──► CameraFeed ──► WheelCamActivity ──► FrameHub ──┬──► phone screen
                                 (speed limit,                  └──► WheelCamScreen (car)
                                  rotation, timer)
```

The code is in `src/main/java/dev/umesh/wheelcam/`. The app used to be called Wheel Cam, so the code keeps that name.

| File | What it does |
|---|---|
| `WheelCamActivity` | Phone screen: permissions, timer, GPS speed, rotation, pop-up |
| `CameraFeed` | Opens and closes the camera, reads frames, controls torch and lens |
| `FrameHub` | Passes each frame from the phone side to the car side |
| `WheelCamScreen` | Draws the picture on the car screen |
| `WheelCamService` | Connects the app to Android Auto |
| `SpeedGate` | Decides when to hide the picture because of speed |
| `Settings`, `SettingsActivity` | Saved choices and the settings screen |

### Tests and logs

Check the speed limit logic (no phone needed):

```bash
java src/main/java/dev/umesh/wheelcam/SpeedGate.java
```

Watch the app's log on a connected phone:

```bash
adb logcat -s WheelCam
```

## Known limits

- **It needs developer mode in Android Auto.** By default, Google doesn't let Android Auto show apps installed from outside the Play Store. The APK can install with developer mode off, but the app normally won't appear on the car screen until you turn on developer mode and **Unknown sources** in Android Auto's settings ([steps 3 and 4](#install-it-on-a-phone-and-use-it-in-a-car)). This is separate from the phone's own developer options.
- **Installing may get harder from 2027.** Google plans to [block apps from unregistered developers](https://developer.android.com/developer-verification) on most Android phones. Unless CarPeek Cam is registered with Google by then, you would have to turn on the phone's developer options and go through a one-time setup with a restart and a 24-hour wait. Installing from a computer with `adb` isn't affected.
- **Some phones block the install at first.** Android asks you to allow unknown apps, and Samsung's Auto Blocker may need to be turned off during the install.
- **Not suitable for a public Play Store release as it is.** Google's [car app quality rules](https://developer.android.com/docs/quality-guidelines/car-app-quality) don't allow video on the car screen for this type of app.
- On Android 11 and 12, the car pop-up doesn't appear.
- 1920 x 1080 may not reach 30 fps. The test phone measured 16 to 28 fps.
- The app targets Android 14 (API 34) and needs updating before it can be uploaded to Google Play.

## Credits

The demo video uses these 3D models:

- Car: ["Suzuki Swift"](https://sketchfab.com/3d-models/suzuki-swift-218c3c0c6afd4d0eb343bd50d8868fd0) by Casacade Models, [CC BY 4.0](https://creativecommons.org/licenses/by/4.0/), modified (badges removed, colours changed)
- People: [Microsoft Rocketbox](https://github.com/microsoft/Microsoft-Rocketbox), MIT licence

CarPeek Cam isn't connected with Suzuki, Google or Microsoft.

## Licence

The app is free to use, change and share under the [MIT licence](LICENSE).
