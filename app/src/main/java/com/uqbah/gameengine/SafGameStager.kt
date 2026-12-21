package com.uqbah.gameengine

import android.content.Context
import android.net.Uri
import android.os.StatFs
import androidx.documentfile.provider.DocumentFile
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import java.io.File
import java.security.MessageDigest

/** Copies a SAF-selected game's executable directory into app-private filesystem storage. */
internal object SafGameStager {
    data class Result(val executable: File, val gameDirectory: File, val copiedBytes: Long, val reused: Boolean)

    private const val MAX_TREE_ENTRIES = 100_000
    private const val DEFAULT_MAX_BYTES = 40L * 1024L * 1024L * 1024L

    suspend fun stageExecutable(
        context: Context,
        selectedTree: Uri,
        executableUri: Uri,
        maxBytes: Long = DEFAULT_MAX_BYTES,
        onProgress: (copied: Long, total: Long) -> Unit = { _, _ -> }
    ): Result {
        require(maxBytes > 0) { "Maximum staging size must be positive." }
        val root = DocumentFile.fromTreeUri(context, selectedTree)
            ?: throw IllegalArgumentException("The selected game folder is no longer accessible.")

        var visited = 0
        var gameFolder: DocumentFile? = null
        val pending = ArrayDeque<DocumentFile>()
        pending.add(root)
        while (pending.isNotEmpty()) {
            currentCoroutineContext().ensureActive()
            val folder = pending.removeLast()
            if (++visited > MAX_TREE_ENTRIES) throw IllegalArgumentException("Too many entries to locate this executable.")
            for (child in folder.listFiles()) {
                if (child.uri == executableUri) {
                    if (!child.isFile || !child.name.orEmpty().endsWith(".exe", true)) {
                        throw IllegalArgumentException("The selected document is not a Windows executable.")
                    }
                    gameFolder = folder
                    break
                }
                if (child.isDirectory) pending.add(child)
            }
            if (gameFolder != null) break
        }
        val sourceFolder = gameFolder
            ?: throw IllegalArgumentException("The executable is no longer inside the selected game folder.")

        val files = mutableListOf<Pair<DocumentFile, String>>()
        val folders = ArrayDeque<Pair<DocumentFile, String>>()
        folders.add(sourceFolder to "")
        var totalBytes = 0L
        visited = 0
        while (folders.isNotEmpty()) {
            currentCoroutineContext().ensureActive()
            val (folder, relative) = folders.removeFirst()
            if (++visited > MAX_TREE_ENTRIES) throw IllegalArgumentException("Game folder exceeds the safe file-count limit.")
            for (child in folder.listFiles()) {
                val name = safeName(child.name ?: throw IllegalArgumentException("A game file has no usable name."))
                val childPath = if (relative.isEmpty()) name else "$relative/$name"
                if (child.isDirectory) folders.add(child to childPath)
                else if (child.isFile) {
                    val size = child.length().coerceAtLeast(0L)
                    if (size > 0 && totalBytes > maxBytes - size) throw IllegalArgumentException("Game files exceed the staging size limit.")
                    totalBytes += size
                    files.add(child to childPath)
                }
            }
        }

        val key = digest(selectedTree.toString() + "|" + sourceFolder.uri.toString()).take(24)
        val rootDir = File(context.filesDir, "staged-games")
        val destination = File(rootDir, "$key-" + safeName(sourceFolder.name ?: "game"))
        val executableRelative = files.firstOrNull { it.first.uri == executableUri }?.second
            ?: throw IllegalArgumentException("Executable was not found in its parent directory.")
        val stagedExe = File(destination, executableRelative)
        if (stagedExe.isFile && files.all { (_, relative) -> File(destination, relative).isFile }) {
            return Result(stagedExe, destination, destination.walkTopDown().filter { it.isFile }.sumOf { it.length() }, true)
        }

        val available = StatFs(context.filesDir.absolutePath).availableBytes
        if (totalBytes > 0 && totalBytes > available - 256L * 1024L * 1024L) {
            throw IllegalStateException("Not enough internal storage for the game copy plus a 256 MiB reserve.")
        }
        rootDir.mkdirs()
        if (destination.exists()) destination.deleteRecursively()
        val temporary = File(rootDir, ".$key-" + System.nanoTime() + ".partial")
        require(temporary.mkdirs()) { "Could not create private game staging directory." }

        var copied = 0L
        try {
            for ((document, relative) in files) {
                currentCoroutineContext().ensureActive()
                val output = File(temporary, relative)
                require(output.canonicalPath.startsWith(temporary.canonicalPath + File.separator)) {
                    "Game file path escaped the staging directory."
                }
                output.parentFile?.mkdirs()
                val input = context.contentResolver.openInputStream(document.uri)
                    ?: throw IllegalStateException("Cannot read game file: $relative")
                input.use { source ->
                    output.outputStream().buffered().use { sink ->
                        val buffer = ByteArray(128 * 1024)
                        while (true) {
                            currentCoroutineContext().ensureActive()
                            val count = source.read(buffer)
                            if (count < 0) break
                            copied += count
                            if (copied > maxBytes) throw IllegalArgumentException("Game data exceeded the staging limit while copying.")
                            sink.write(buffer, 0, count)
                            onProgress(copied, totalBytes)
                        }
                    }
                }
            }
            require(File(temporary, executableRelative).isFile) { "Staged executable is missing." }
            require(temporary.renameTo(destination)) { "Could not finalize staged game files." }
            return Result(File(destination, executableRelative), destination, copied, false)
        } catch (error: Exception) {
            temporary.deleteRecursively()
            throw error
        }
    }

    private fun safeName(value: String): String {
        require(value.isNotBlank() && value != "." && value != ".." &&
            value.none { it == '/' || it == '\\' || it == '\u0000' } && !value.contains(':')) {
            "Unsafe game file name."
        }
        return value
    }

    private fun digest(value: String): String {
        val bytes = MessageDigest.getInstance("SHA-256").digest(value.toByteArray(Charsets.UTF_8))
        return bytes.joinToString("") { "%02x".format(it) }
    }
}
