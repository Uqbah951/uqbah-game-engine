package com.uqbah.gameengine

import android.content.Context
import java.io.File

/**
 * Android ARM64 Wine + Box64 launch adapter.
 *
 * The runtime bundle must provide an Android/Bionic Box64 build and an Android
 * ARM64 Wine build. A generic glibc desktop Wine distribution is not supported.
 * Call preparePrefix() on Dispatchers.IO before launch().
 */
internal object WineBox64Launcher {
    data class RuntimeLayout(
        val root: File,
        val box64: File,
        val wine: File,
        val wineboot: File,
        val libraryDirectory: File,
        val prefix: File
    )

    data class BootstrapResult(val exitCode: Int, val output: String, val error: String)

    fun inspect(context: Context, runtime: RuntimePackageManager.InstalledRuntime): RuntimeLayout {
        val root = runtime.directory.canonicalFile
        val manifestFile = File(root, "uqba-runtime.json")
        require(manifestFile.isFile) { "Runtime manifest is missing." }
        val manifest = org.json.JSONObject(manifestFile.readText())
        require(manifest.optString("runtimeKind") == "android-wine-box64") {
            "This package is not an Android Wine + Box64 runtime."
        }
        require(manifest.optString("abi") == "arm64-v8a") {
            "Wine/Box64 runtime must target arm64-v8a."
        }

        fun child(key: String): File {
            val relative = manifest.getString(key)
            require(relative.isNotBlank() && !relative.startsWith("/") &&
                relative.split('/').none { it == ".." } && !relative.contains(':')) {
                "Unsafe runtime path in $key."
            }
            val file = File(root, relative).canonicalFile
            require(file.path.startsWith(root.path.trimEnd(File.separatorChar) + File.separator)) {
                "Runtime path escapes package root: $key."
            }
            require(file.isFile) { "Runtime component is missing: $relative" }
            require(file.setExecutable(true, true) || file.canExecute()) {
                "Cannot execute runtime component: $relative"
            }
            return file
        }

        val box64 = child("box64Entrypoint")
        val wine = child("wineEntrypoint")
        val wineboot = child("winebootEntrypoint")
        val libraries = File(root, manifest.optString("libraryDirectory", "runtime/lib")).canonicalFile
        require(libraries.isDirectory && libraries.path.startsWith(root.path + File.separator)) {
            "Runtime library directory is missing or unsafe."
        }
        val prefixRelative = manifest.optString("winePrefix", "prefix")
        require(prefixRelative.isNotBlank() && !prefixRelative.startsWith("/") &&
            prefixRelative.split('/').none { it == ".." }) { "Unsafe Wine prefix path." }
        val prefix = File(context.filesDir, "wine-prefixes/${runtime.id}/$prefixRelative").canonicalFile
        val prefixRoot = File(context.filesDir, "wine-prefixes/${runtime.id}").canonicalFile
        require(prefix.path.startsWith(prefixRoot.path + File.separator)) { "Wine prefix escapes its private directory." }
        require(prefix.mkdirs() || prefix.isDirectory) { "Cannot create private Wine prefix directory." }
        return RuntimeLayout(root, box64, wine, wineboot, libraries, prefix)
    }

    /** Run once for a new prefix; Wine creates/configures the prefix using its own wineboot. */
    fun preparePrefix(context: Context, runtime: RuntimePackageManager.InstalledRuntime): BootstrapResult {
        val layout = inspect(context, runtime)
        val process = command(layout, layout.wineboot.absolutePath, listOf("-u")).start()
        val stdout = process.inputStream.bufferedReader().use { it.readText() }
        val stderr = process.errorStream.bufferedReader().use { it.readText() }
        val exit = process.waitFor()
        return BootstrapResult(exit, stdout, stderr)
    }

    /** Starts the selected Windows executable. Run from a background dispatcher. */
    fun launch(
        context: Context,
        runtime: RuntimePackageManager.InstalledRuntime,
        executable: File,
        arguments: List<String> = emptyList()
    ): Process {
        val layout = inspect(context, runtime)
        val game = executable.canonicalFile
        require(game.isFile && game.extension.equals("exe", ignoreCase = true)) {
            "Select an existing Windows .exe file."
        }
        require(arguments.none { it.indexOf(0.toChar()) >= 0 }) { "Arguments cannot contain NUL." }
        val process = command(layout, layout.wine.absolutePath, listOf(game.absolutePath) + arguments).start()
        return process
    }

    private fun command(layout: RuntimeLayout, wineCommand: String, args: List<String>): ProcessBuilder {
        return ProcessBuilder(listOf(layout.box64.absolutePath, wineCommand) + args)
            .directory(layout.root)
            .redirectErrorStream(false)
            .apply {
                environment().apply {
                    put("HOME", layout.prefix.parentFile?.absolutePath ?: layout.prefix.absolutePath)
                    put("WINEPREFIX", layout.prefix.absolutePath)
                    put("WINELOADER", wineCommand)
                    put("LD_LIBRARY_PATH", layout.libraryDirectory.absolutePath)
                    put("BOX64_LD_LIBRARY_PATH", layout.libraryDirectory.absolutePath)
                    put("TMPDIR", File(layout.prefix, "tmp").apply { mkdirs() }.absolutePath)
                }
            }
    }
}
