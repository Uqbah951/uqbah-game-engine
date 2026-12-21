# UQBA Runtime Integration Engineering Record

Status: research and integration plan. This document does not claim that a Windows runtime is included or that Windows applications launch.

## Target architecture

UQBA must remain an original Android application. The Android UI and game-library code are UQBA-owned. Compatibility components are separate, versioned runtime packages with their own upstream notices and source obligations.

A viable ARM64 Android stack requires all of the following:

1. An Android-compatible Wine build (not an ordinary Linux/glibc Wine distribution).
2. Box64 built for Android ARM64 to translate x86_64 user-mode instructions.
3. A compatible Windows API/runtime filesystem and loader configuration.
4. A graphics path that is actually loadable by the Android app process and works with the device kernel driver.
5. Audio, input, window/presentation, filesystem and process lifecycle integration.
6. Per-component licence manifests, checksums, provenance and update/rollback support.

### Critical Box64/Wine constraint

Box64's Android build is not a general x86_64 Linux/glibc emulator. Its Android configuration expects a Wine build targeting the Android environment. A stock Linux Wine distribution will not become compatible merely by placing it beside Android Box64. See the upstream Box64 discussion: https://github.com/ptitSeb/box64/issues/2018.

UQBA must therefore not download an arbitrary Linux Wine tarball and label it an Android runtime. The selected Wine build must be sourced from a compatible Android build pipeline or built for Android with reproducible toolchains.

## Mali-G57 graphics path

Do not select Qualcomm Turnip as the default: it targets Adreno GPUs.

A promising candidate is JimVulkan's MIT-licensed PanVK port for stock Android: https://github.com/JimVulkan/mali-panvk. Its upstream documentation lists Mali-G57 among supported Valhall GPUs and specifically lists devices using Mali-G57 with MediaTek Helio G99 among its test devices. It describes a no-root approach using the existing Arm kbase kernel interface.

The project documents an Android NDK r29+ build, API 31 AArch64 target, Meson, Ninja, Python packages, glslang, and LLVM/Clang 21 host tools. The build emits a package containing `libvulkan_panfrost.so`, metadata and notices. This is a driver candidate, not proof that UQBA can load it inside its own process.

### Required PanVK validation before integration

- Build the driver from a pinned upstream commit in CI; retain the complete NOTICE and licence payload.
- Inspect the generated package and verify ABI, ELF dependencies and Android API requirements.
- Determine a supported, non-root mechanism for loading the driver from UQBA's own process. Do not assume a launcher-specific driver ZIP loader can be reused by an ordinary Android app.
- Add a Vulkan diagnostic that enumerates physical devices and required extensions through the actual app process.
- Test surface presentation, swapchain, memory import/export, shader compilation, device loss and app restart on the Tecno POVA 6 Neo.
- Only then enable DXVK experiments. PanVK upstream reports support for extensions relevant to DXVK, but that does not prove Wine/DXVK integration or game compatibility in UQBA.

Upstream reference: https://github.com/JimVulkan/mali-panvk#readme. Upstream documentation and notices must be rechecked at the exact commit selected for distribution.

## Runtime package and security design

Runtime packages must be fetched only from pinned, allow-listed release sources over HTTPS. Each package manifest should record:

- component name, upstream URL, immutable version/tag and commit;
- target ABI and minimum Android API;
- SHA-256 digest and package size;
- licence identifier, bundled notices and source-offer URL where applicable;
- installation path, required environment variables and known incompatibilities.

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

The UQBA Android app currently provides the library scanner, search, saved per-game preferences, device diagnostics and crash-report export. The app does not yet bundle or install Wine/Box64, does not load PanVK, and does not execute Windows programs. The Play action must remain unavailable until R1 and the relevant launch path are implemented and tested.
