# Nexus Tuner

Android tuning starter app using Shizuku.

## Included
- Shizuku service detection and permission request.
- Device dashboard: manufacturer/model, Android/API level, available/total RAM, battery percentage, and display refresh rate.
- Animation profiles: Gaming/Low Animation (0.5x), Balanced (1.0x), and Fast UI (0x).
- Read-only diagnostics for animation settings, refresh-rate settings, and build properties.
- Shortcut to Android Developer Options.

## Build APK on GitHub
A GitHub Actions workflow builds a debug APK on every push to `main` or `master`, and can also be started manually.

1. Open the **Actions** tab in this repository.
2. Select **Build Nexus Tuner APK**.
3. Open the latest successful run.
4. Under **Artifacts**, download `nexus-tuner-debug-apk`.
5. Extract the ZIP and install `app-debug.apk` on your Android device. Allow installs from the browser or file manager if Android asks.

## Device setup
1. Install Shizuku from its official distribution source.
2. Start Shizuku (wireless debugging is common on non-rooted devices).
3. Open Nexus Tuner and grant Shizuku permission.
4. Apply an animation profile. Balanced restores the three animation scales to 1.0.

## Limitations and safety
This is an initial safe build, not a universal hardware overclocker. It does not change CPU/GPU frequencies, voltage, kernel parameters, thermal limits, or promise higher FPS. The profiles only change the three Android global animation scale settings. Refresh-rate settings are read-only. Device and ROM support varies.

The project is an original implementation inspired by the Android tuning-app category; it does not copy proprietary Magic Tuner source code, branding, or assets.
