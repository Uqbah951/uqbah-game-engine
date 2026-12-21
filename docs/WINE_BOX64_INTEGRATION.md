# Android Wine + Box64 runtime integration

This adapter is the UQBA-owned launch boundary for an independently built runtime bundle. It does not include third-party binaries and must not be mistaken for a bundled or tested runtime.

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

- No Android Wine/Box64 binaries are included in this repository.
- No compatible runtime bundle is published by UQBA yet.
- The library now stages the selected executable's complete parent directory into private filesystem storage; the upstream container still needs a drive mapping for that staged path.
- The current app UI does not call this adapter yet. The pinned upstream engine source is now fetched and compiled by the Android build, but its rootfs/container/display lifecycle is not yet invoked from UQBA.
- Android surface presentation, Mali rendering, audio/input consumption and an end-to-end Windows executable test remain outstanding.

The upstream Winlator project demonstrates a complete Android Wine + Box64 stack and is licensed LGPL-2.1; UQBA must retain required notices and corresponding source if code is adapted. Box64's own Termux documentation calls its native Termux mode experimental and notes it does not run Linux binaries in that configuration. A proper runtime therefore needs a reviewed Android-specific build and dependency set, not just the Box64 executable copied into an APK.
