# UQBA Runtime Integration Engineering Record

Status: runtime research and integration plan; v0.11 adds a bounded Android process supervisor, but no Wine/Box64 runtime is bundled or launched. This document does not claim that a Windows runtime is included or that Windows applications launch.

## Target architecture

UQBA must remain an original Android application. The Android UI and game-library code are UQBA-owned. Compatibility components are separate, versioned runtime packages with their own upstream notices and source obligations.

A viable ARM64 Android stack requires:
1. An Android-compatible Wine build, not ordinary Linux/glibc Wine.
2. Box64 built for Android ARM64 to translate x86_64 user-mode instructions.
3. A compatible Windows API/runtime filesystem and loader configuration.
4. A graphics path loadable by the Android app process and compatible with the device kernel driver.
5. Audio, input, window/presentation, filesystem and process lifecycle integration.
6. Per-component licence manifests, checksums, provenance and update/rollback support.

### Critical Box64/Wine constraint

Box64's Android build is not a general x86_64 Linux/glibc emulator. Its Android configuration expects a Wine build targeting the Android environment. A stock Linux Wine distribution will not become compatible merely by placing it beside Android Box64. See https://github.com/ptitSeb/box64/issues/2018.

Do not download an arbitrary Linux Wine tarball and label it an Android runtime. The selected Wine build must be sourced from a compatible Android build pipeline or built for Android with reproducible toolchains.

### Android Box64 integration risks

The upstream Box64 maintainer explicitly distinguishes its Android build from a general x86_64 Linux emulator: it emulates an x86_64 Android userspace, so the Wine build must target Android rather than ordinary Linux/glibc. See https://github.com/ptitSeb/box64/issues/2018.

There is also a documented Android Box64 dependency edge around `libandroid-spawn.so`: an upstream issue reports that the Android Box64 build did not wrap this library and discusses supplying its x86_64 counterpart or statically linking it into Wine. This must be resolved and recorded in the exact pinned build recipe; copying an arbitrary library into a bundle is not an acceptable fix. See https://github.com/ptitSeb/box64/issues/2492.

The WineBox64 Winlator fork describes Vortek as an experimental driver for devices incompatible with Turnip, but its published minimum requirements still list Adreno 610 or higher. That is not evidence of a validated Mali-G57 path. UQBA will not import the fork's binaries or claim Mali support without reviewing source, licences, ABI/dependency requirements and target-device rendering tests. See https://github.com/winebox64/winlator.

## Mali-G57 graphics path

Do not select Qualcomm Turnip as the default: it targets Adreno GPUs.

A promising candidate is JimVulkan's MIT-licensed PanVK port for stock Android: https://github.com/JimVulkan/mali-panvk. Its current r11 release is based on Mesa 27.0.0-devel and advertises Vulkan 1.4 for Mali-G57. Upstream lists Galaxy A15 and Tab A11 devices using Mali-G57 with MediaTek Helio G99 among its tested devices. However, a December 2026 upstream issue reports severe rendering corruption in GTA V on a Mali-G57 MC2 / Helio G99 phone using r10: the game reached the scene but rendered a grey frame with artifacts. That report is not a test on the Tecno POVA 6 Neo, but it is a direct warning that a driver passing Vulkan version checks does not guarantee GTA V rendering. PanVK's published ZIP is intended for emulators and launchers that load custom driver ZIPs; it is not automatically loadable by a normal Android app. Treat it as an experimental candidate, not an integration-ready dependency. See https://github.com/JimVulkan/mali-panvk/releases and https://github.com/JimVulkan/mali-panvk/issues/36.

### Vulkan diagnostic status

v0.7.0 adds a native ARM64 probe that calls Android's Vulkan loader from the UQBA process. It attempts vkCreateInstance, enumerates physical devices, reports device/API/driver details, checks device extension availability including VK_KHR_swapchain, and checks graphics/compute queue families.

This is stronger than checking FEATURE_VULKAN_HARDWARE_LEVEL, but it is not a renderer test. It does not create a logical device, Android surface or swapchain, import memory, compile shaders, or test device-loss recovery. It also does not load PanVK. The device owner tested v0.7.0 on the target Tecno LI6. Vulkan instance creation and Mali-G57 physical-device enumeration passed; Vulkan 1.1.177, 69 device extensions, VK_KHR_swapchain, graphics queue and compute queue were reported. This still does not establish surface/swapchain rendering or game compatibility. See [TARGET_DEVICE_VALIDATION.md](TARGET_DEVICE_VALIDATION.md).

### Required PanVK validation before integration

- Pin and review an upstream commit/release; retain the complete NOTICE and licence payload. The current upstream build instructions require Android NDK r29 or newer, so the app's r27 diagnostic NDK is not suitable for building PanVK.
- Inspect generated package ABI, ELF dependencies and Android API requirements.
- Determine a supported, non-root mechanism for loading the driver from UQBA's own process. Do not assume a launcher-specific driver ZIP loader can be reused by an ordinary Android app.
- Test surface presentation, swapchain, memory import/export, shader compilation, device loss and app restart on the Tecno POVA 6 Neo.
- Only then enable DXVK experiments.

Upstream reference: https://github.com/JimVulkan/mali-panvk. Recheck upstream documentation and notices at the exact commit selected for distribution.

## Runtime package and security design

Runtime packages must be fetched only from pinned, allow-listed HTTPS release sources. Each manifest should record component name, upstream URL, immutable version/tag and commit, target ABI and minimum Android API, SHA-256 digest and package size, licence identifier and notices, source-offer URL where applicable, installation path, required environment variables and known incompatibilities.

Install into an app-private versioned directory using a temporary staging directory. Verify the digest before extraction, reject path traversal and symlinks escaping the destination, validate expected files, then atomically activate the package. Keep the previous known-good runtime for rollback. Never request root access.

Do not bundle Wine, Box64, Mesa, DXVK or VKD3D binaries until their provenance, licences, Android compatibility and redistribution terms have been checked.

## Milestones and acceptance tests

### R1 — Native runtime foundation
- Build or obtain an Android-targeted Box64 and Android-targeted Wine pair.
- Start Wine's own diagnostic executable from UQBA's process.
- Capture stdout/stderr, exit code, timeout and crash information.
- Acceptance: a small, redistributable Windows test executable displays a window and exits cleanly on the target phone.

### R2 — Graphics
- Validate the system Vulkan driver first, then evaluate PanVK as a separate optional driver.
- Validate OpenGL via the system GLES driver and evaluate WineD3D where appropriate.
- Acceptance: a known graphics test renders correctly, survives repeated launches and does not trigger device loss.

### R3 — Input and lifecycle
- Route touch, physical keyboard and gamepad input into the runtime.
- Implement pause/resume, process termination, display rotation and foreground/background handling.
- Acceptance: repeated sessions do not leave orphan processes or corrupt the runtime prefix.

### R4 — Compatibility profiles
- Connect saved per-game settings to actual Wine/Box64/graphics environment variables and runtime arguments.
- Do not display settings as active until the selected backend confirms that it accepted them.

### R5 — Game validation
- Test legally obtained, user-supplied applications individually.
- Publish a compatibility matrix with device, runtime versions, graphics backend, settings, observed result and logs.
- GTA V remains unverified until a full launch and sustained gameplay session is observed on the target device.

## Current verified project state

The UQBA Android app provides the library scanner, search, saved per-game preferences, OpenGL diagnostics, native Vulkan instance/device enumeration, and crash-report export. The v0.7.0 native Vulkan probe has passed on the target Tecno LI6 at instance/device-enumeration level. No logical device, surface, swapchain or Windows app execution has yet been tested. The app still does not bundle or install Wine/Box64, does not load PanVK, and does not execute Windows programs.
