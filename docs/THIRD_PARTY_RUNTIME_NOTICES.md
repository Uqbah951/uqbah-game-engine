# Third-party runtime notices

UQBA's launcher, library and game-management UI are original. The experimental Windows runtime uses separately licensed upstream engine code and binary assets.

## Winlator Android engine

- Project: https://github.com/brunodev85/winlator-app
- Pinned source commit: \`d8a1a25084afa1530e76cf2739b8aa730624b7f3\`
- Licence: GNU Lesser General Public License 2.1 (LGPL-2.1).
- The Android build fetches this exact source revision and compiles its Java/resources/native engine components into the UQBA APK.
- The build also copies the upstream \`LICENSE\` file into the APK assets at \`third-party/WINLATOR-LICENSE.txt\`.
- Preserve the corresponding source and all notices when distributing builds. Review LGPL requirements for the combined APK, native linking, relinking, modifications and any future binary distribution.

## Wine

- Project: https://www.winehq.org/
- Wine is LGPL-licensed. The Wine build and rootfs payload are supplied by the pinned Winlator Android source assets.
- The current rootfs asset is \`rootfs.tzst\`; its source/package build provenance must remain traceable to the pinned upstream revision.
- Do not replace this with an arbitrary desktop glibc Wine build.

## Box64

- Project: https://github.com/ptitSeb/box64
- Runtime asset: \`box64/box64-0.4.4.tzst\` from the pinned Winlator Android source revision.
- Licence: MIT.
- A copy of the Box64 MIT licence is included at \`app/src/main/assets/third-party/BOX64-LICENSE.txt\`.
- The source project is available at the URL above. Keep the copyright and permission notice with redistributions.

## Other dependencies

The engine source includes native renderer, X-server, shared-memory, audio and supporting code from multiple upstream projects. The build also uses AndroidX, Material Components, zstd-jni, XZ, Apache Commons Compress and ZXing. Their individual licences and notices must be retained from their respective upstream packages. The source archive's licence file alone is not a substitute for auditing every transitive/native dependency.

## Runtime asset integrity

The Gradle source-fetch task generates \`uqba-runtime-checksums.json\` from the exact pinned source archive for the rootfs, Box64 archive, Box64 config, Wine container template and common DLL manifest. UQBA verifies these SHA-256 values before installing the rootfs or creating the runtime container.

## Distribution checklist

Before publishing a release:
1. Keep the exact source commit and dependency versions pinned.
2. Include all applicable licence and copyright notices in the APK and release source.
3. Make the corresponding LGPL source and any UQBA modifications available to recipients.
4. Preserve the ability to relink LGPL components as required by the licence.
5. Audit every included asset, native library and transitive dependency, including its own licence and redistribution conditions.
6. Do not advertise the runtime as tested or compatible with a game until it has been executed on the stated device.
