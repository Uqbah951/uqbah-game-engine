package com.uqbah.gameengine

import android.content.Context
import android.net.Uri
import org.json.JSONObject
import java.io.File
import java.security.MessageDigest
import java.util.zip.ZipInputStream

/**
 * Installs a checksum-verified Android ARM64 runtime bundle into app-private storage.
 * This validates and stages components; it does not itself provide Wine or Box64.
 */
internal object RuntimePackageManager {
    data class InstalledRuntime(
        val id: String,
        val version: String,
        val component: String,
        val entrypoint: String,
        val directory: File
    )

    data class Result(val success: Boolean, val message: String, val runtime: InstalledRuntime? = null)

    private const val MANIFEST = "uqba-runtime.json"
    private const val MAX_ARCHIVE_BYTES = 2L * 1024 * 1024 * 1024
    private const val MAX_ENTRIES = 30000
    private const val MAX_EXPANDED_BYTES = 4L * 1024 * 1024 * 1024

    fun installed(context: Context): InstalledRuntime? {
        val runtimeRoot = File(context.filesDir, "runtimes")
        val activeId = File(runtimeRoot, "active.txt").takeIf { it.isFile }?.readText()?.trim() ?: return null
        if (!activeId.matches(Regex("[A-Za-z0-9._-]{1,64}"))) return null
        val root = File(runtimeRoot, activeId)
        val manifest = File(root, MANIFEST)
        if (!manifest.isFile) return null
        return runCatching {
            val json = JSONObject(manifest.readText())
            InstalledRuntime(
                id = json.getString("id"),
                version = json.getString("version"),
                component = json.getString("component"),
                entrypoint = json.getString("entrypoint"),
                directory = root
            )
        }.getOrNull()
    }

    fun importBundle(context: Context, uri: Uri): Result {
        val runtimeRoot = File(context.filesDir, "runtimes")
        val staging = File(runtimeRoot, "staging-${System.currentTimeMillis()}")
        return try {
            runtimeRoot.mkdirs()
            staging.mkdirs()
            val resolver = context.contentResolver
            val archiveSize = resolver.openFileDescriptor(uri, "r")?.use { it.statSize } ?: -1L
            if (archiveSize > MAX_ARCHIVE_BYTES) throw IllegalArgumentException("Runtime ZIP exceeds the 2 GiB archive limit.")
            val input = resolver.openInputStream(uri) ?: return fail(staging, "Cannot read selected ZIP file.")
            var expanded = 0L
            var entries = 0
            input.use { raw ->
                ZipInputStream(raw.buffered()).use { zip ->
                    while (true) {
                        val entry = zip.nextEntry ?: break
                        entries++
                        if (entries > MAX_ENTRIES) throw IllegalArgumentException("Archive contains too many files.")
                        val name = entry.name.replace('\\', '/')
                        if (name.startsWith("/") || name.split('/').any { it == ".." } || name.contains(':')) {
                            throw IllegalArgumentException("Unsafe archive path: $name")
                        }
                        if (entry.isDirectory) {
                            File(staging, name).mkdirs()
                        } else {
                            val out = File(staging, name)
                            out.parentFile?.mkdirs()
                            out.outputStream().buffered().use { sink ->
                                val buffer = ByteArray(64 * 1024)
                                while (true) {
                                    val count = zip.read(buffer)
                                    if (count < 0) break
                                    expanded += count
                                    if (expanded > MAX_EXPANDED_BYTES) throw IllegalArgumentException("Expanded runtime exceeds the 4 GiB safety limit.")
                                    sink.write(buffer, 0, count)
                                }
                            }
                        }
                        zip.closeEntry()
                    }
                }
            }
            val manifest = File(staging, MANIFEST)
            if (!manifest.isFile) throw IllegalArgumentException("Missing $MANIFEST at the ZIP root.")
            val json = JSONObject(manifest.readText())
            val id = json.getString("id")
            val version = json.getString("version")
            val component = json.getString("component")
            val abi = json.getString("abi")
            val minApi = json.getInt("minAndroidApi")
            val entrypoint = json.getString("entrypoint")
            if (!id.matches(Regex("[A-Za-z0-9._-]{1,64}"))) throw IllegalArgumentException("Invalid runtime id.")
            if (component != "wine-box64-runtime") throw IllegalArgumentException("Unsupported component: $component")
            if (abi != "arm64-v8a") throw IllegalArgumentException("This device build requires arm64-v8a; bundle targets $abi.")
            if (minApi > android.os.Build.VERSION.SDK_INT) throw IllegalArgumentException("Runtime requires Android API $minApi.")
            if (entrypoint.startsWith("/") || entrypoint.split('/').any { it == ".." }) throw IllegalArgumentException("Invalid entrypoint path.")
            val entryFile = File(staging, entrypoint)
            if (!entryFile.isFile) throw IllegalArgumentException("Declared runtime entrypoint is missing.")
            if (json.optInt("schemaVersion", -1) != 1) throw IllegalArgumentException("Unsupported runtime manifest schema.")
            val files = json.getJSONObject("files")
            if (!files.has(entrypoint)) throw IllegalArgumentException("Entrypoint must be covered by the SHA-256 file map.")
            val iterator = files.keys()
            var verified = 0
            while (iterator.hasNext()) {
                val path = iterator.next()
                if (path.startsWith("/") || path.split('/').any { it == ".." }) throw IllegalArgumentException("Unsafe manifest file path.")
                val file = File(staging, path)
                if (!file.isFile) throw IllegalArgumentException("Manifest file is missing: $path")
                val expected = files.getString(path).lowercase()
                if (!expected.matches(Regex("[a-f0-9]{64}"))) throw IllegalArgumentException("Invalid SHA-256 for $path.")
                if (sha256(file) != expected) throw IllegalArgumentException("SHA-256 mismatch: $path")
                verified++
            }
            if (verified == 0) throw IllegalArgumentException("Manifest contains no SHA-256 file checksums.")
            val licence = json.optString("license").trim()
            val source = json.optString("sourceUrl").trim()
            if (licence.isEmpty() || !source.startsWith("https://")) throw IllegalArgumentException("Manifest must declare a licence and HTTPS upstream source URL.")
            val destination = File(runtimeRoot, id)
            if (destination.exists()) destination.deleteRecursively()
            if (!staging.renameTo(destination)) throw IllegalStateException("Could not activate validated runtime package.")
            val pointerTemp = File(runtimeRoot, "active.txt.tmp")
            pointerTemp.writeText(id)
            val pointer = File(runtimeRoot, "active.txt")
            if (pointer.exists() && !pointer.delete()) throw IllegalStateException("Could not replace active runtime pointer.")
            if (!pointerTemp.renameTo(pointer)) throw IllegalStateException("Could not activate runtime package.")
            Result(true, "Runtime bundle validated: $id $version ($verified files). This package is installed, but execution remains unavailable until UQBA's Wine/Box64 process backend is integrated.", InstalledRuntime(id, version, component, entrypoint, destination))
        } catch (error: Exception) {
            fail(staging, error.message ?: error.javaClass.simpleName)
        }
    }

    private fun sha256(file: File): String {
        val digest = MessageDigest.getInstance("SHA-256")
        file.inputStream().buffered().use { input ->
            val buffer = ByteArray(64 * 1024)
            while (true) {
                val count = input.read(buffer)
                if (count < 0) break
                digest.update(buffer, 0, count)
            }
        }
        return digest.digest().joinToString("") { "%02x".format(it) }
    }

    private fun fail(staging: File, message: String): Result {
        staging.deleteRecursively()
        return Result(false, message)
    }
}
