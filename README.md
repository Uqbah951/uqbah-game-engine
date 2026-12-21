# UQBA Game Engine

An Android-first launcher project for managing compatible Windows PC game installations.

## Current status: prototype launcher (v0.1.0)

This first build provides:
- A native Android launcher interface.
- A Storage Access Framework folder picker.
- A basic Library and Settings screen.
- GitHub Actions workflow to build a debug APK.

**Important:** This prototype does not yet run Windows games. A launcher cannot execute a Windows `.exe` by itself. Future milestones must integrate and validate a compatible Windows runtime, ARM64 CPU translation, and graphics translation stack. Performance and GTA V compatibility are not guaranteed, especially on Mali GPUs.

## Build with GitHub Actions

1. Upload the project files to the repository's `main` branch.
2. Open the repository's **Actions** tab.
3. Select **Build Android APK**.
4. Tap **Run workflow** (or push a commit to trigger it).
5. Open the completed workflow run and download the `uqba-game-engine-debug` artifact.

## Package
`com.uqbah.gameengine`
