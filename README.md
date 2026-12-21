# UQBA Game Engine

An original Android-first Windows game library and runtime-management project.

## Current development: v0.11.0 — Android runtime process boundary

This build provides:
- Original native Android Jetpack Compose interface.
- Storage Access Framework game-folder selection and recursive executable scanning.
- Per-game saved preferences.
- Device diagnostics and native ARM64 Vulkan instance, physical-device, logical-device and graphics-queue probing.
- A bounded Android process supervisor for verified runtime-package entrypoints, with separate stdout/stderr capture, timeout and termination handling.
- Secure runtime ZIP staging with manifest and SHA-256 validation.
- Android input-event transport for keyboard, gamepad axes, mouse/stylus and touch-control adapters.
- Android low-latency PCM audio output sink (48 kHz, stereo, signed 16-bit).
- GitHub Actions debug APK build for arm64-v8a.

## Runtime status — important

**UQBA still does not execute Windows applications.** The v0.9 audio and input classes are Android-side integration interfaces; Wine/Box64 are not yet ported, and no runtime currently feeds PCM audio or consumes the input queue. The Play action remains disabled. The process supervisor is a low-level execution boundary only; it does not turn generic Linux binaries into Android executables. UQBA has not yet integrated an Android-targeted Wine + Box64 runtime, Wine prefix/display lifecycle, or a Windows launch adapter. GTA V compatibility has not been verified.

The target Tecno POVA 6 Neo / Helio G99 Ultimate / Mali-G57 MC2 previously passed Vulkan instance creation and physical-device enumeration. v0.10.0 adds logical-device/queue validation; Android surface presentation and rendered-frame testing remain outstanding.

## Documentation

- [Runtime porting plan](docs/RUNTIME_PORTING.md)
- [Runtime bundle format](docs/RUNTIME_BUNDLE_FORMAT.md)
- [Audio and input bridge](docs/AUDIO_INPUT_BRIDGE.md)
- [Target-device validation](docs/TARGET_DEVICE_VALIDATION.md)

## Build debug APK with GitHub Actions

1. Open **Actions**.
2. Select **Build Android APK**.
3. Run the workflow on the desired branch, or push a commit.
4. Download the `uqba-game-engine-debug` artifact from the completed run.

Package: `com.uqbah.gameengine`

## Licences

UQBA's Android code is original. Future Wine, Box64, Mesa, DXVK and VKD3D integration must retain upstream licence notices, source and attribution obligations. No third-party Windows runtime binaries are bundled in v0.11.0.
