# UQBA Game Engine

An original Android-first Windows game library and runtime-management project.

## Current development: v0.8.0 — verified runtime package manager foundation

This build provides:
- Original native Android Jetpack Compose interface.
- Storage Access Framework folder selection with persisted access.
- Recursive Windows executable scanning and game-library search.
- Optional visibility for installers and utility executables.
- Per-game saved preferences for resolution, graphics preference, performance preset and input preference.
- Live OpenGL ES driver information using a temporary EGL context.
- Native ARM64 Vulkan loader probe: creates a Vulkan instance, enumerates physical devices, reports device/API/driver information, checks device extensions including VK_KHR_swapchain, and inspects graphics/compute queue families.
- Shareable diagnostic report and app-private uncaught-exception crash report.
- GitHub Actions build of the arm64-v8a APK, including the Android NDK native library.

## Target-device Vulkan validation

The owner tested v0.7.0 on a Tecno LI6 / Mali-G57 MC2. Vulkan instance creation and physical-device enumeration passed (Vulkan 1.1.177, VK_KHR_swapchain advertised, graphics and compute queues available). This is not a rendering or game-compatibility test. Details: [docs/TARGET_DEVICE_VALIDATION.md](docs/TARGET_DEVICE_VALIDATION.md).

## v0.8 runtime package manager foundation

Settings now includes an Android Storage Access Framework ZIP importer for runtime bundles. It validates the ARM64 target, Android API level, manifest metadata, upstream HTTPS source, licence declaration, file inventory and SHA-256 checksums before activating a package in app-private storage. Bundle format: [docs/RUNTIME_BUNDLE_FORMAT.md](docs/RUNTIME_BUNDLE_FORMAT.md).

This is package management only. No verified Android Wine + Box64 bundle is shipped, and no Windows process launcher/display/audio/input backend is integrated. The Play action remains disabled.

## Runtime status — important

**This build does not execute Windows applications.** Wine, Box64 and a Mali-compatible Windows graphics path are not integrated into UQBA. Detected executables are library entries only. GTA V compatibility has not been verified on the target device. The Play action remains disabled.

## Vulkan probe scope

The native probe runs inside the UQBA app process and uses Android's Vulkan loader. It verifies instance creation and physical-device enumeration, not full graphics rendering. It does not create a logical device or Android surface, create a swapchain, test shader compilation, or certify DXVK/VKD3D. A device advertising the Vulkan feature flag is not proof that the loader and driver work.

The native library currently targets arm64-v8a, matching the target Tecno POVA 6 Neo. Other ABIs are not packaged in this build.

## Target device

Tecno POVA 6 Neo, MediaTek Helio G99 Ultimate, Mali-G57 MC2, Android 15. Runtime performance and Windows-game compatibility require real-device testing.

## Build debug APK with GitHub Actions

1. Open **Actions**.
2. Select **Build Android APK**.
3. Run the workflow on the desired branch, or push a commit.
4. Download the uqba-game-engine-debug artifact from the completed run.

Package: com.uqbah.gameengine

## Licences and third-party components

UQBA's original Android code is maintained in this repository. The Vulkan probe links against Android NDK Vulkan headers and the platform Vulkan loader; it does not bundle a third-party Vulkan driver. Any future Wine, Box64, Mesa, DXVK or VKD3D integration must retain applicable upstream licences, notices and source-offer obligations. No third-party Windows runtime binaries are bundled in v0.8.0. The runtime ZIP importer validates package integrity and metadata only; it does not supply or execute Wine/Box64.

## Runtime integration roadmap

See docs/RUNTIME_PORTING.md for Android Wine/Box64 constraints, Mali-G57 driver investigation, package integrity requirements and acceptance tests. See docs/RUNTIME_BUNDLE_FORMAT.md for the v0.8 runtime ZIP format.
