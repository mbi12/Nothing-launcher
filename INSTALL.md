# Build and installation

## 1. Prerequisites

- Android Studio (a current stable release) with Android SDK Platform 34 and Android SDK Build-Tools installed
- JDK 17 (Android Studio's embedded JDK is suitable)
- Internet access for the first Gradle dependency download
- An Android 8.0+ device for installation; Android 10 / EMUI 12 is the intended Huawei P40 target

No Google account, Play Services, root, or special Huawei developer account is required.

## 2. Open and build

1. Open the repository root in Android Studio and let the Gradle sync finish.
2. If asked, accept the SDK 34 / Build-Tools installation.
3. Select the `app` run configuration and a device, or use Build > Build Bundle(s)/APK(s) > Build APK(s).
4. Equivalent command line:

   ```bash
   ./gradlew :app:assembleDebug
   ```

5. The debug APK should be written to:

   ```text
   app/build/outputs/apk/debug/app-debug.apk
   ```

The debug variant has the application ID `com.nothing.launcher.debug`. The release variant uses `com.nothing.launcher`.

### Prebuilt debug artifact from CI

App-source commit `82dd968cdde558e0a73c4f2c576c0d747146e888` passed [Actions run `51920593488`](https://github.com/mbi12/Nothing-launcher/actions/runs/51920593488). Download [`Nothing-Launcher-debug` artifact `17901466078`](https://github.com/mbi12/Nothing-launcher/actions/runs/51920593488/artifacts/17901466078), which contains the APK plus `apk-badging.txt` and `apk-sha256.txt`. CI verified **23 JVM tests**, the debug signature, and launchable badging. Later documentation-only commits do not change the app sources; choose the artifact for the source commit you intend to install. This does not replace reviewing the hash, installing it yourself, or testing on your device. The sandbox could not download signed artifact blobs, so no installation claim is made here.

### Command-line installation

Enable Developer options and USB debugging on the phone, then run:

```bash
adb install -r app/build/outputs/apk/debug/app-debug.apk
```

On a Huawei device, confirm any EMUI installation warning only if you trust this locally built APK. Do not install an APK from an untrusted source.

## 3. Select Nothing Launcher as the default home app

1. Tap the **Nothing Launcher** icon once. The first-run screen explains the setup.
2. Tap **Set as default home app** and confirm Android's role/home-app prompt.
3. Press the system Home button. Nothing Launcher should appear.

If EMUI does not show the prompt, open the system settings manually. The exact labels vary by EMUI version:

```text
Settings > Apps > Default apps > Home app / Launcher > Nothing Launcher
```

On some EMUI versions the path is `Settings > Apps > Default app settings > Launcher`. You can also use the launcher's **Settings > Advanced > Set as default home app** action.

To return to the previous launcher, choose it in the same system setting. Nothing Launcher does not prevent the user from changing home apps.

## 4. Optional features and permissions

The launcher works without granting any dangerous permission. These are opt-in only:

| Feature | Required user action |
|---|---|
| Weather line/widget | Allow approximate or precise location when prompted. Weather uses the keyless Open-Meteo HTTPS API and the last known Android location; it needs network access and may be unavailable offline. |
| Screen Time widget | Open **Usage Access** from the widget or Settings and allow Nothing Launcher. |
| Music widget controls | Enable Nothing Launcher under **Notification access**, then play media in another app. Android/EMUI may restrict which sessions are exposed. |
| Swipe-down notifications | Enable **Nothing Launcher Gestures** in Accessibility settings, then enable the gesture in launcher Settings. |
| Double-tap lock | Enable the same Accessibility service. Android 8.0/8.1 cannot perform the lock global action; Android 9+ is required. |
| Custom wallpaper | Choose an image through Android's document picker. The launcher requests only read access to that URI. |

Accessibility and notification-listener services are optional and are not needed for app discovery, drawing, searching, launching, pages, dock editing, or setting the launcher as default.

## 5. Build tests

```bash
./gradlew :app:testDebugUnitTest
./gradlew :app:assembleDebugAndroidTest     # compile instrumentation tests without a device
./gradlew :app:connectedDebugAndroidTest   # execute them with a device/emulator connected
```

See `TESTING.md` for the manual EMUI and functional checklist. Do not treat a successful compile as evidence of physical-device testing.
