# CarPeek Cam

**See any side of your car from the driver's seat.** CarPeek Cam shows your phone's back camera live on the Android Auto screen while you park.

[![Latest release](https://img.shields.io/github/v/release/umesh-here/carpeek-cam?label=version&color=0D9488)](https://github.com/umesh-here/carpeek-cam/releases/latest)
[![Build](https://github.com/umesh-here/carpeek-cam/actions/workflows/build.yml/badge.svg?branch=main)](https://github.com/umesh-here/carpeek-cam/actions/workflows/build.yml)
![Android 11 or newer](https://img.shields.io/badge/Android-11%20or%20newer-0D9488)
[![MIT licence](https://img.shields.io/badge/licence-MIT-0D9488)](LICENSE)

[![Download the APK](.github/images/download-button.svg)](https://github.com/umesh-here/carpeek-cam/releases/latest/download/carpeek-cam.apk)

Free, open source, no ads and no account. Follow the [install steps](#install-it-on-a-phone-and-use-it-in-a-car) after downloading.

https://github.com/user-attachments/assets/447b4e8f-db7d-4cd8-ba91-10b183a58ff2

*Animated demo, 35 seconds, no sound.*

> **Status:** version 1.0, tested live in a real car and on multiple phones. It's made for any car with Android Auto, but it [may not appear on every phone](#known-limits).

**Contents:** [What it's for](#what-its-for) · [Features](#features) · [Safety](#safety) · [Install](#install-it-on-a-phone-and-use-it-in-a-car) · [Use](#how-to-use-it) · [Settings](#settings) · [Problems](#if-something-doesnt-work) · [Privacy](#privacy-and-permissions) · [Known limits](#known-limits) · [For developers](#for-developers)

## What it's for

- **Tight parking:** a friend stands outside and points the phone at the corner you can't see. You watch the gap on the car screen.
- **Any side of the car:** front, rear, wheels, kerb or doors. Just move the phone.
- **On your own:** put the phone in a mount inside the car and see what its camera sees.

![Example: a passenger points the phone at a wheel, and the driver sees it live on the car screen](.github/images/how-it-works.svg)

It's a live view only. It isn't a dash cam, because it doesn't record, and it isn't made to be fixed to the outside of the car.

## Features

- **Live on both screens:** the phone and the car show the camera at the same time.
- **Pop-up in the car:** when the camera starts, tap the pop-up on the car screen to open the view.
- **Hides when you drive:** the picture disappears from the car screen above 10 km/h. You can change the limit.
- **Stops by itself:** the camera turns off after 3 minutes. You can change this too.
- **Stays upright:** the picture turns with the phone, however it's held.
- **Torch and wide lens:** switch them on the phone, or add buttons for them to the car screen. The wide lens needs a phone that has one.

![The picture shows while the app is open, hides on the car screen above 10 km/h, and turns off when the app is closed](.github/images/when-it-shows.svg)

## Safety

- **Use it only for parking or at crawling speed.** The driver is always responsible for checking around the car.
- **The person holding the phone must stand to the side,** clear of the wheels and never in the car's path. Stop the car if you can't see them.
- **The speed limit needs GPS.** Without a GPS speed, for example in a basement, or without precise location permission, the picture stays visible at any speed. Turn on **Show technical details** in the settings to see whether the app has a speed reading.

## Install it on a phone and use it in a car

You need a phone with Android 11 or newer and a car with Android Auto. You don't need a computer.

**1. Install the app**

1. On the phone, [download the APK](https://github.com/umesh-here/carpeek-cam/releases/latest/download/carpeek-cam.apk) and open it.
2. If Android asks, allow your browser or file app to install unknown apps.
3. **Samsung phones:** if the install is blocked, turn off **Auto Blocker** in the phone's security settings, install the app, then turn it back on.

**2. Let Android Auto show it**

1. Open the phone's **Android Auto** settings, scroll down and tap **Version** about 10 times to turn on developer mode.
2. Open the **⋮** menu, choose **Developer settings** and turn on **Unknown sources**.
3. Disconnect the phone from the car and connect it again.

CarPeek Cam should now be in the car's app list. If it isn't, see [If something doesn't work](#if-something-doesnt-work).

Only install an APK that you got from this repository or built yourself.

## How to use it

1. Connect the phone to Android Auto.
2. Open **CarPeek Cam** on the phone. The first time, allow camera, precise location and notifications.
3. On the car screen, tap the pop-up, or open CarPeek Cam from the app list.
4. Point the phone at the part of the car you want to see, or put it in a mount.
5. Press **STOP**, or leave the app, to turn the camera off.

Keep the app open on the phone while you use it. Switching to another app or locking the phone turns the camera off.

## Settings

Open **Settings** on the phone screen. This stops the camera, and your changes apply when you go back.

| Setting | Default | Choices |
|---|---|---|
| **Picture** | | |
| Frame rate | 15 fps | 10, 15, 24, 30 |
| Picture quality | Medium (1280 x 720) | Low (640 x 480), Medium (1280 x 720), High (1920 x 1080) |
| Fill the car screen | On | On (crops the edges), Off (black bars) |
| Rotation on the car screen | Automatic | Automatic, 0°, 90°, 180°, 270° |
| Start with the wide lens | Off | On, Off |
| **Battery and safety** | | |
| Stop automatically after | 3 minutes | 1, 3, 5, 10 minutes, Never |
| Hide the feed on the car screen above | 10 km/h | 5, 10, 15, 20 km/h |
| **Car screen** | | |
| Pop-up when live | On | On, Off |
| Buttons on the car screen (Torch and Wide) | Off | On, Off |
| Show technical details | Off | On, Off |

## If something doesn't work

| What you see | What to do |
|---|---|
| The app isn't in the car's app list | Check that **Unknown sources** is on, then reconnect the phone. Also look in Android Auto settings under **Customise launcher**. |
| No pop-up in the car | Allow notifications for the app. On Android 11 and 12 the pop-up doesn't appear, so open the app from the car's app list. |
| "Open CarPeek Cam on the phone to start" | The camera is off. Open the app on the phone and keep it open. |
| "Hidden above 10 km/h" | This is normal. The picture comes back when you slow down to about 8 km/h. |
| The picture stays on while driving | The app has no GPS speed. Allow precise location, and see [Safety](#safety). |
| The picture is sideways | Change **Rotation on the car screen** in the settings. |
| "Torch only works with the normal lens on this phone" | Switch back to the normal lens to use the torch. |
| Android Auto freezes after you update the app | Disconnect the phone and connect it again. |

Still stuck? [Open an issue](https://github.com/umesh-here/carpeek-cam/issues/new) with your phone, Android version and car or head unit. Reports that it works are welcome too.

## Privacy and permissions

The camera runs only while the app is open on the phone. The app doesn't record, save or upload anything, and it doesn't ask for internet access.

| Permission | Why the app asks | If you say no |
|---|---|---|
| Camera | To show the live picture | The app can't work |
| Precise location | To read your speed from GPS and hide the picture | The picture is never hidden while driving |
| Notifications | To show the pop-up in the car | Open the app from the car's app list instead |

## Known limits

- **It needs developer mode in Android Auto.** By default, Google doesn't let Android Auto show apps from outside the Play Store. This is separate from the phone's own developer options.
- **It may not appear on every phone.** Google says "Unknown sources" [doesn't cover this type of app](https://developer.android.com/training/cars/testing). It has worked on multiple phones, but an Android Auto update could stop it.
- **Installing may get harder from 2027.** Google plans to [block apps from unregistered developers](https://developer.android.com/developer-verification) on most Android phones. Unless CarPeek Cam is registered by then, you would have to turn on the phone's developer options and go through a one-time setup with a restart and a 24-hour wait. Installing from a computer with `adb` isn't affected.
- **It isn't on the Play Store.** Google's [car app quality rules](https://developer.android.com/docs/quality-guidelines/car-app-quality) don't allow video on the car screen for this type of app.
- **High quality may be less smooth.** At 1920 x 1080 the test phone reached 16 to 28 fps, not 30.

## For developers

Everything runs on the phone. The car only displays what Android Auto sends it.

```text
Phone camera ──► CameraFeed ──► WheelCamActivity ──► FrameHub ──┬──► phone screen
                                 (speed limit,                  └──► WheelCamScreen (car)
                                  rotation, timer)
```

The app is written in Java with Camera2 and the Android for Cars App Library. The code is in [`src/main/java/dev/umesh/wheelcam/`](src/main/java/dev/umesh/wheelcam). The app used to be called Wheel Cam, so the code keeps that name.

| File | What it does |
|---|---|
| `WheelCamActivity` | Phone screen: permissions, timer, GPS speed, rotation, pop-up |
| `CameraFeed` | Opens and closes the camera, reads frames, controls torch and lens |
| `FrameHub` | Passes each frame from the phone side to the car side |
| `WheelCamScreen` | Draws the picture on the car screen |
| `WheelCamService` | Connects the app to Android Auto |
| `SpeedGate` | Decides when to hide the picture because of speed |
| `Settings`, `SettingsActivity` | Saved choices and the settings screen |

### Build it yourself

You need JDK 17 or newer, the Android SDK with platform 36, and a phone with Android 11 or newer. The car side needs Car API level 7 or newer.

Tell Gradle where the Android SDK is, either with the `ANDROID_HOME` environment variable or with a `local.properties` file in the project folder:

```properties
sdk.dir=/path/to/android-sdk
```

Then build and install:

```bash
./gradlew assembleDebug
adb install -r build/outputs/apk/debug/carpeek-cam-debug.apk
```

On Windows, use `gradlew.bat assembleDebug`. If the app from the Releases page is already on the phone, uninstall it first, because your build has a different signature.

Close the app on the car screen before you reinstall, or Android Auto can freeze until you reconnect.

GitHub Actions also builds an APK for every code change. See [`build.yml`](.github/workflows/build.yml).

### Tests and logs

Check the speed limit logic (no phone needed):

```bash
java src/main/java/dev/umesh/wheelcam/SpeedGate.java
```

Watch the app's log on a connected phone:

```bash
adb logcat -s WheelCam
```

### Contributing

Bug reports and pull requests are welcome. For a bigger change, please open an issue first. The app targets Android 14 (API 34).

## Credits

The demo video uses these 3D models:

- Car: ["Suzuki Swift"](https://sketchfab.com/3d-models/suzuki-swift-218c3c0c6afd4d0eb343bd50d8868fd0) by Casacade Models, [CC BY 4.0](https://creativecommons.org/licenses/by/4.0/), modified (badges removed, colours changed)
- People: [Microsoft Rocketbox](https://github.com/microsoft/Microsoft-Rocketbox), MIT licence

CarPeek Cam isn't connected with Suzuki, Google or Microsoft.

## Licence

The app is free to use, change and share under the [MIT licence](LICENSE).
