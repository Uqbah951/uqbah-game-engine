# UQBA Game Engine

An original Android-first Windows game library and runtime-management project.

## Current development: v0.5.0 — diagnostics and crash reports

This build provides:
- Native Android Jetpack Compose interface.
- Storage Access Framework folder selection with persisted access.
- Recursive Windows executable scanning.
- Game-library search.
- Optional visibility for installers and utility executables.
- Device diagnostics: manufacturer, model, Android version, ABI, live OpenGL ES vendor/renderer/version and Vulkan feature advertisement.
- Shareable diagnostic report including the latest captured application crash stack trace.
- Uncaught-exception crash report capture to app-private storage.
- Per-game saved configuration profiles: resolution, graphics preference, performance preset and input preference.
- GitHub Actions debug APK workflow.

## Runtime status — important

**This build does not execute Windows applications.** The runtime status screen reports that Wine, Box64 and a Mali-compatible graphics stack are not integrated into UQBA yet. Detected executables are library entries only. GTA V compatibility has not been verified on the target device.

The next engineering milestone is a legally compatible, separately managed ARM64 runtime with explicit licensing, architecture and GPU compatibility checks. The target Mali-G57 must not be treated as an Adreno GPU; Adreno-only Turnip drivers are not a valid default.

## Target device

Tecno POVA 6 Neo, MediaTek Helio G99 Ultimate, Mali-G57 MC2, Android 15. Runtime performance and Windows-game compatibility remain subject to real-device testing.

## Build debug APK with GitHub Actions

1. Open **Actions**.
2. Select **Build Android APK**.
3. Run the workflow on the desired branch, or push a commit.
4. Download the `uqba-game-engine-debug` artifact from the completed run.

Package: `com.uqbah.gameengine`

## Licences and third-party components

UQBA's original Android code is maintained in this repository. Any future Wine, Box64, Mesa, DXVK or VKD3D integration must retain the applicable upstream licences, notices and source-offer obligations. No third-party runtime binaries are bundled in v0.5.0.


## Diagnostics limitations

The OpenGL ES probe creates a temporary EGL context and reports the driver strings returned by Android. Vulkan reporting only checks the Android package feature flag; it does not establish Vulkan API version, driver conformance, or DXVK/VKD3D support. Crash reports are stored in the app's private files directory and are included only when the user chooses to share diagnostics.

<!-- CI validation refresh -->
