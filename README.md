# UQBA Game Engine

An original Android-first Windows game library and runtime-management project.

## Current development: v0.15.0 — SAF game staging and Android runtime source audit

This build provides:
- Original native Android Jetpack Compose interface.
- Storage Access Framework game-folder selection, recursive executable scanning, and private staging of complete game executable directories.
- Per-game saved preferences.
- Device diagnostics and native ARM64 Vulkan instance, physical-device, logical-device and graphics-queue probing.
- A bounded Android process supervisor for verified runtime-package entrypoints, with separate stdout/stderr capture, timeout and termination handling.
- Pinned Android Wine/Box64 engine source and native X-server/rendering integration, private rootfs installer, container creation and UQBA-owned game-display Activity.
- Secure runtime ZIP staging with manifest and SHA-256 validation.
- Android input-event transport for keyboard, gamepad axes, mouse/stylus and touch-control adapters.
- Android low-latency PCM audio output sink (48 kHz, stereo, signed 16-bit).
- GitHub Actions debug APK build for arm64-v8a.

## Runtime status — important

**UQBA still does not execute Windows applications.** The current branch adds a real SAF-to-private-filesystem staging path and a manifest-based Wine/Box64 launch adapter, The build now fetches and compiles the pinned LGPL-2.1 Winlator Android engine sources, native renderer/X-server libraries, resources and runtime assets while retaining UQBA's package ID and Compose launcher. However, UQBA does not yet install the rootfs, create a Wine container, or invoke the upstream X-server display lifecycle; audio and input are not yet connected end-to-end. The Play action remains disabled. GTA V compatibility has not been verified.

The target Tecno POVA 6 Neo / Helio G99 Ultimate / Mali-G57 MC2 previously passed Vulkan instance creation and physical-device enumeration. v0.10.0 adds logical-device/queue validation; Android surface presentation and rendered-frame testing remain outstanding.

## Documentation

- [Runtime porting plan](docs/RUNTIME_PORTING.md)
- [Runtime bundle format](docs/RUNTIME_BUNDLE_FORMAT.md)
- [Audio and input bridge](docs/AUDIO_INPUT_BRIDGE.md)
- [Target-device validation](docs/TARGET_DEVICE_VALIDATION.md)
- [Pinned Android runtime source audit](docs/ANDROID_RUNTIME_SOURCE_AUDIT.md)
- [SAF game-file staging](docs/SAF_GAME_STAGING.md)
- [Wine + Box64 integration boundary](docs/WINE_BOX64_INTEGRATION.md)
- [Third-party runtime licences and notices](docs/THIRD_PARTY_RUNTIME_NOTICES.md)

## Build debug APK with GitHub Actions

1. Open **Actions**.
2. Select **Build Android APK**.
3. Run the workflow on the desired branch, or push a commit.
4. Download the `uqba-game-engine-debug` artifact from the completed run.

Package: `com.uqbah.gameengine`

## Licences

UQBA's Android code is original. Future Wine, Box64, Mesa, DXVK and VKD3D integration must retain upstream licence notices, source and attribution obligations. Runtime assets are fetched from the pinned LGPL-2.1 upstream source revision during the Android build; retain all third-party notices and source references.
