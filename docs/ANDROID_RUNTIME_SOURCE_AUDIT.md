# Android runtime source audit and integration boundary

## Pinned upstream source inspected

- Project: [Winlator Android application](https://github.com/brunodev85/winlator-app)
- Source commit: \`d8a1a25084afa1530e76cf2739b8aa730624b7f3\`
- Licence: LGPL-2.1 (retain copyright notices, licence text, source availability and modifications as required).
- Android application module: \`app\`, package/namespace \`com.winlator\`.
- Native ABI configuration: \`arm64-v8a\`, Android NDK/CMake.
- The upstream source includes its own X server, container/root-filesystem installer, Wine installer, Box64 process launcher, input controls and audio server. UQBA must reuse the engine mechanisms, not its app identity or navigation UI.

## Runtime payloads confirmed in the pinned source tree

| Payload | Upstream asset | Compressed size |
|---|---|---:|
| Linux root filesystem, including the Wine installation | \`app/src/main/assets/rootfs.tzst\` | 65,254,618 bytes |
| Root filesystem compatibility patches | \`app/src/main/assets/rootfs_patches.tzst\` | 4,171,294 bytes |
| Box64 0.4.4 Android runtime package | \`app/src/main/assets/box64/box64-0.4.4.tzst\` | 4,540,371 bytes |
| PulseAudio runtime | \`app/src/main/assets/pulseaudio.tzst\` | 45,548 bytes |
| Wine container template | \`app/src/main/assets/container_pattern.tzst\` | 7,399,363 bytes |

These are real upstream assets and are now fetched into UQBA's Android build from the pinned source commit. They are packaged as application assets, but are not yet extracted into UQBA's private rootfs or activated. Their archive contents, hashes, executable permissions, licence notices and target-device behavior must be validated before enabling runtime installation.

## Correct upstream process environment

The inspected upstream \`GuestProgramLauncherComponent\` does not simply execute a desktop Wine binary. It launches Box64 with the rootfs environment configured, including:

- \`HOME\` under the private rootfs user directory.
- \`DISPLAY=:0\` for its X server.
- \`PATH\` pointing into the rootfs Wine and Linux executable directories.
- \`LD_LIBRARY_PATH\` pointing to Android-compatible rootfs libraries.
- \`BOX64_LD_LIBRARY_PATH\` pointing to the emulated x86-64 library directory.
- \`ANDROID_SYSVSHM_SERVER\` for the Android shared-memory bridge.
- Box64 dynarec and configuration variables.

The UQBA v0.14 launcher adapter is only a preliminary manifest-based process boundary. It is not yet a drop-in implementation of this rootfs, shared-memory, X server, audio-server or Wine-prefix lifecycle.

## Display and controls integration

The pinned upstream display path is not a simple Android Activity that can be launched in isolation. \`XServerDisplayActivity\` owns the X server, rootfs environment, container lifecycle, renderer, touch-control view, external controller handling and audio server. Its Java code depends on many upstream classes and resources, and native CMake builds several linked libraries.

Therefore UQBA must integrate the engine source and its native/resource dependencies as a coherent Android build component. Calling its non-exported Activity by intent, copying only the Activity source, or placing its APK beside UQBA would not constitute integration.

## UQBA integration now implemented in this branch

\`SafGameStager\` copies the selected executable's complete parent directory from the Storage Access Framework into UQBA private storage. This is necessary because arbitrary document-provider URIs are not ordinary Linux filesystem paths. It checks file names, limits traversal, checks available space, supports coroutine cancellation, writes to a temporary directory and atomically renames the completed copy.

The library exposes **Prepare game files** and **Launch with UQBA** actions. The launch path installs the pinned rootfs/Box64 assets on first use, creates an upstream Wine container, maps the staged game directory as a private F: drive, and starts an UQBA-owned Activity subclass of the upstream X-server display. The subclass forwards key, pointer and touch events to the upstream display while also recording normalized UQBA input packets.

## Remaining integration gates

1. Fetch the pinned upstream engine source into the Android build while keeping UQBA's Compose launcher and package identity. (Implemented in this branch.)
2. Merge upstream manifest declarations, Java resources, native libraries, CMake targets and required Gradle dependencies. (Implemented in this branch; CI build still pending.)
3. Rootfs installer and first-container creation are implemented with pinned assets and SHA-256 verification; verify extraction and rollback on device.
4. X-server display lifecycle is connected through the UQBA display Activity and staged F: drive mapping; verify window presentation on device.
5. Upstream touch/gamepad/key handling is active in the display Activity, with UQBA event capture; verify physical controller and touchscreen behavior.
6. The initial container uses the upstream ALSA Android audio server; verify audible output and pause/resume.
7. Complete CI build, then verify Wine prefix creation and a known lightweight Windows test program before testing larger games on the Tecno POVA 6 Neo.

Do not enable Play until these gates pass. GTA V remains unverified.
