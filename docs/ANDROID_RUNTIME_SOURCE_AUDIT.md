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

## UQBA-specific bridge added in this branch

\`SafGameStager\` copies the selected executable's complete parent directory from the Storage Access Framework into UQBA private storage. This is necessary because arbitrary document-provider URIs are not ordinary Linux filesystem paths. It checks file names, limits traversal, checks available space, supports coroutine cancellation, writes to a temporary directory and atomically renames the completed copy.

The library now exposes a real **Prepare game files** action. This prepares files for a future runtime; it does not launch the executable.

## Remaining integration gates

1. Fetch the pinned upstream engine source into the Android build while keeping UQBA's Compose launcher and package identity. (Implemented in this branch.)
2. Merge upstream manifest declarations, Java resources, native libraries, CMake targets and required Gradle dependencies. (Implemented in this branch; CI build still pending.)
3. Implement a UQBA-owned rootfs installer with safe tar/zstd extraction, symlink handling, checksum verification and versioned rollback.
4. Adapt the X server display lifecycle to UQBA game profiles and the staged game path.
5. Connect the input queue to the X server's keyboard, pointer and controller injection APIs.
6. Connect ALSA/PulseAudio output to Android audio and handle pause/resume.
7. Build arm64 APKs in CI, then verify Wine prefix creation, a known lightweight Windows test program, graphics presentation, audio and controls on the Tecno POVA 6 Neo.

Do not enable Play until these gates pass. GTA V remains unverified.
