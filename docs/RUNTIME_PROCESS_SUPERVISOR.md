# Android runtime process supervisor (v0.11)

## Purpose

`RuntimeProcessSupervisor` is the process boundary for a future Android-targeted compatibility runtime. It starts only the entrypoint declared by the currently installed, checksum-validated UQBA runtime package. Arguments are passed as an argument vector directly to `ProcessBuilder`; no shell command is interpolated.

## Implemented safeguards

- Canonical-path validation prevents the declared entrypoint from escaping the installed package directory.
- The entrypoint must exist and be executable; UQBA attempts to set its owner execute bit.
- Runtime HOME and temporary directories are isolated under the app's private files/cache directories.
- Optional environment-variable names and values are validated; NUL bytes are rejected.
- UQBA-managed `HOME`, `TMPDIR`, `TMP`, `TEMP` and `LD_LIBRARY_PATH` variables cannot be overridden by callers, preserving the private working directories and runtime library search path.
- stdout and stderr are drained independently to prevent a full pipe from blocking the child.
- Each output stream is bounded to 128 KiB; excess output is marked as truncated.
- The caller must choose a timeout between 1 second and 30 minutes. Timeout triggers graceful termination followed by forced termination if needed.
- Closing a session terminates the child process.

## Explicit limitations

This component does not:
- convert a Linux/glibc executable into an Android executable;
- supply Wine, Box64, Windows DLLs, a Wine prefix, or a Windows loader;
- guarantee that Android's linker can resolve every runtime library;
- create an Android display surface, swapchain, or game window;
- connect the existing input queue or PCM audio sink to a runtime;
- claim that a Windows executable can be launched.

The process supervisor is not yet called by the game's Play action. Play remains disabled until a reviewed Android Wine + Box64 build is installed, its process/prefix/display/audio/input lifecycle is integrated, and a redistributable Windows test executable is verified on the target device.

## Next acceptance milestone

1. Select a reproducible Android-targeted Wine + Box64 build with pinned source commits, toolchain, licences and notices.
2. Package it with the v0.8 manifest and verify all file hashes.
3. Start a runtime-native diagnostic command through this supervisor and record exit status and logs.
4. Initialize an isolated Wine prefix and run Wine's own diagnostic executable.
5. Add a real Android surface/window backend and test a small Windows GUI test program.
