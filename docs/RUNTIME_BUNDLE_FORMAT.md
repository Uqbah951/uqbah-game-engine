# UQBA runtime bundle format (v0.8)

UQBA v0.8 adds a local ZIP importer and verifier. It does **not** distribute Wine or Box64 and does not enable Windows execution. Only import a bundle built from a trusted, reviewed upstream source.

## ZIP layout

The archive root must contain `uqba-runtime.json`. The manifest format is:

```json
{
  "schemaVersion": 1,
  "id": "wine-box64-arm64",
  "version": "0.1.0",
  "component": "wine-box64-runtime",
  "abi": "arm64-v8a",
  "minAndroidApi": 26,
  "entrypoint": "runtime/bin/uqba-runtime",
  "license": "LGPL-2.1-or-later",
  "sourceUrl": "https://example.org/release/source-and-build-record",
  "files": {
    "runtime/bin/uqba-runtime": "REPLACE_WITH_64_HEX_SHA256",
    "runtime/lib/libexample.so": "REPLACE_WITH_64_HEX_SHA256"
  }
}
```

The hashes above are explanatory placeholders, not usable checksums. Every regular file that is part of the runtime payload must be listed with its actual lowercase SHA-256. The declared entrypoint must exist and be included in the checksum map. Keep complete licence texts, notices and corresponding-source offers in the archive and list them in the release documentation.

## Installer behaviour

- Imports through Android's Storage Access Framework; no broad storage permission or root is requested.
- Extracts into UQBA app-private storage.
- Rejects absolute paths, parent-directory traversal, drive-letter paths, excessive entry counts and expanded archives above 4 GiB.
- Requires the `arm64-v8a` ABI, Android API compatibility, component identifier, source URL and licence metadata.
- Verifies every declared SHA-256 before switching the active-package pointer.
- Keeps versioned package directories and activates via a small pointer file, avoiding a second full copy of a multi-gigabyte runtime.
- SHA-256 detects corruption or accidental substitution; it does not authenticate a publisher. Only install packages obtained from a trusted release and independently reviewed.

## Not yet implemented

The importer is a package-management foundation, not a Windows runtime. The v0.11 process supervisor can start the declared entrypoint directly and collect bounded stdout/stderr logs with a timeout, but this is not a Wine/Box64 compatibility layer and does not configure a Wine prefix or display. The repository does not currently publish a validated Android-targeted Wine + Box64 bundle. UQBA still needs the Android process launcher, Wine prefix setup, Android-compatible runtime libraries, display/surface integration, audio, input forwarding, process lifecycle handling and a real Windows test executable. The Play action therefore remains disabled. Do not use an ordinary desktop Linux Wine package or an arbitrary Box64 binary as a substitute.
