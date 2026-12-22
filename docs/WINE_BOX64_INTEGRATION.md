# Android Wine + Box64 runtime integration

The original manifest-based `WineBox64Launcher` remains a lower-level adapter for optional custom bundles. The primary built-in launch path now uses the pinned Android engine source described below; it is experimental and not yet target-device verified.

## Built-in engine path

The Gradle build fetches the pinned Winlator Android source revision and includes its Java/resources/native X-server and renderer code. The build includes the ARM64 Wine rootfs and Box64 0.4.4 assets and generates SHA-256 checksums for the critical payloads. On first launch, `UqbaRootFsInstaller` verifies and extracts the rootfs and Box64 package into app-private storage. `UqbaWinlatorEngine` creates a Wine container, maps the staged game directory to F:, and opens `UqbaGameDisplayActivity`, a UQBA-owned subclass of the upstream X-server display. The display uses the upstream touch/gamepad controls and ALSA audio path; UQBA records normalized input events alongside forwarding them to the inherited display.

## Required runtime manifest additions

Keep the existing schema fields and SHA-256 map. A compatible bundle additionally declares:

```json
{
  "runtimeKind": "android-wine-box64",
  "abi": "arm64-v8a",
  "box64Entrypoint": "runtime/bin/box64",
  "wineEntrypoint": "runtime/wine/bin/wine",
  "winebootEntrypoint": "runtime/wine/bin/wineboot",
  "libraryDirectory": "runtime/lib",
  "winePrefix": "prefix"
}
```

All executable and library files must be included in the existing `files` SHA-256 map. Preserve upstream source, notices and licence texts. The runtime must be built for Android/Bionic and the target ABI; do not package a generic desktop glibc Wine binary.

## Launch sequence

1. Import a trusted bundle with RuntimePackageManager; it validates paths and hashes.
2. Call `WineBox64Launcher.inspect()` to reject a non-Wine/Box64 bundle and unsafe component paths.
3. Call `preparePrefix()` once for a new prefix from a background dispatcher. It runs `box64 wineboot -u`.
4. Call `launch()` with a real filesystem path to a Windows EXE, then drain both process streams and manage lifecycle using the supervisor/session layer.
5. Connect the runtime display, input and audio bridges before declaring interactive game support.

## Current limitations

- The built-in Wine/Box64 payloads are included as pinned upstream assets during the Android build; they are not committed as raw binaries in the UQBA Git tree.
- No compatible runtime bundle is published by UQBA yet.
- The library now stages the selected executable's complete parent directory into private filesystem storage; the upstream container still needs a drive mapping for that staged path.
- The built-in engine path is connected to the app UI, but the APK must pass CI and first-launch rootfs/container/display behavior must be tested on the Tecno before claiming compatibility.
- Android surface presentation, Mali rendering, audio/input behavior and an end-to-end Windows executable test remain unverified on the target device.

The upstream Winlator project demonstrates a complete Android Wine + Box64 stack and is licensed LGPL-2.1; UQBA must retain required notices and corresponding source if code is adapted. Box64's own Termux documentation calls its native Termux mode experimental and notes it does not run Linux binaries in that configuration. A proper runtime therefore needs a reviewed Android-specific build and dependency set, not just the Box64 executable copied into an APK.
