package com.uqbah.gameengine

import android.content.Context
import com.winlator.core.FileUtils
import com.winlator.core.TarCompressorUtils
import com.winlator.xenvironment.RootFS
import java.io.File

/** Installs the pinned upstream Android rootfs/Wine and Box64 assets atomically. */
internal object UqbaRootFsInstaller {
    private const val ROOTFS_VERSION = 24

    data class Result(val rootDirectory: File, val alreadyInstalled: Boolean)

    fun install(context: Context): Result {
        val current = RootFS.find(context)
        val root = current.rootDir
        val box64 = File(root, "usr/local/bin/box64")
        val wine = File(root, "opt/wine/bin/wine")
        if (current.isValid && box64.isFile && wine.isFile) {
            return Result(root, true)
        }

        val staging = File(context.filesDir, "rootfs-installing")
        val backup = File(context.filesDir, "rootfs-backup")
        staging.deleteRecursively()
        backup.deleteRecursively()
        require(staging.mkdirs()) { "Cannot create temporary runtime rootfs directory." }

        try {
            require(TarCompressorUtils.extract(TarCompressorUtils.Type.ZSTD, context, "rootfs.tzst", staging)) {
                "Could not extract the pinned Android runtime root filesystem."
            }
            require(TarCompressorUtils.extract(TarCompressorUtils.Type.ZSTD, context, "box64/box64-0.4.4.tzst", staging)) {
                "Could not extract the Android ARM64 Box64 runtime."
            }

            val stagedBox64 = File(staging, "usr/local/bin/box64")
            val stagedWine = File(staging, "opt/wine/bin/wine")
            require(stagedBox64.isFile) { "The upstream Box64 archive did not provide usr/local/bin/box64." }
            require(stagedWine.isFile) { "The upstream rootfs did not provide opt/wine/bin/wine." }

            val config = File(staging, "etc/config.box64rc")
            config.parentFile?.mkdirs()
            require(FileUtils.copy(context, "box64/default.box64rc", config)) {
                "Could not install the default Box64 configuration."
            }
            File(staging, "home").mkdirs()
            File(staging, "tmp").mkdirs()
            File(staging, "home/xuser").mkdirs()
            FileUtils.chmod(stagedBox64, 0771)
            FileUtils.chmod(stagedWine, 0771)
            FileUtils.chmod(File(staging, "tmp"), 0771)

            if (root.exists()) {
                require(root.renameTo(backup)) { "Could not move the previous rootfs aside safely." }
            }
            if (!staging.renameTo(root)) {
                if (backup.exists()) backup.renameTo(root)
                throw IllegalStateException("Could not activate the extracted Android runtime rootfs.")
            }

            RootFS.find(context).createRFSVersionFile(ROOTFS_VERSION)
            backup.deleteRecursively()
            return Result(root, false)
        } catch (error: Exception) {
            staging.deleteRecursively()
            if (!root.exists() && backup.exists()) backup.renameTo(root)
            throw error
        }
    }
}
