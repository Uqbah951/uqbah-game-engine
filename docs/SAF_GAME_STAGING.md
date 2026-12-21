# SAF game-file staging

The game library scans documents through Android's Storage Access Framework (SAF). A returned \`content://\` URI is not a filesystem path that Box64/Wine can necessarily open.

\`SafGameStager.stageExecutable()\` therefore:

1. Resolves the selected executable inside the persisted game-folder tree.
2. Copies the executable's complete parent directory, including subfolders and adjacent game data.
3. Rejects unsafe path components and limits traversal to 100,000 directory entries.
4. Checks reported size against a 40 GiB default cap and reserves 256 MiB of internal storage.
5. Copies in 128 KiB blocks, reports progress, and honors coroutine cancellation.
6. Writes into a temporary private directory and renames it after the executable is present.
7. Reuses an already staged copy when all expected files exist.

The staged path is private to UQBA under \`files/staged-games/\`. It is not a public export and should be removed through a future game-management action when the user removes the game.

## Important

- Some document providers report unknown file lengths. In that case the running copy is still capped, but the initial free-space estimate cannot be exact.
- Copying a large game can take time and consumes internal storage. Keep the original game folder until a later runtime launch has been tested.
- The stager does not change the source game files.
- Staging is not itself execution. The Play action now stages files and passes the private executable path to the integrated Wine/Box64 container and UQBA display host. Actual game execution and graphics/audio/input behavior remain unverified on the target phone.
