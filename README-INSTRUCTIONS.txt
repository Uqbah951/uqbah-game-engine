UQBA Game Engine scanner update (v0.2.0)

Replace these two files in your GitHub repository, preserving their paths:
1. app/src/main/java/com/uqbah/gameengine/MainActivity.kt
2. app/build.gradle.kts

Then commit the changes. GitHub Actions should start a new APK build.

What this update does:
- Remembers the selected game folder.
- Scans selected folders and subfolders for .exe files.
- Recognizes GTA5.exe as Grand Theft Auto V.
- Shows detected executables in the game library.
- Keeps the Play button disabled because Wine/Box64 execution is not integrated yet.

For GTA V, select the folder that contains GTA5.exe directly, or a parent folder containing the gta-data subfolder.
