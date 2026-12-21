package com.uqbah.gameengine

import android.content.Context
import java.io.File
import java.io.InputStream
import java.io.InputStreamReader
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean

/**
 * Starts a verified runtime package entrypoint directly (never through a shell).
 *
 * This is only the Android process boundary. It does not make a Linux/glibc Wine
 * build Android-compatible and it does not configure a Wine prefix or display.
 */
internal object RuntimeProcessSupervisor {
    private const val MAX_LOG_CHARS = 128 * 1024
    private const val MIN_TIMEOUT_MS = 1_000L
    private const val MAX_TIMEOUT_MS = 30 * 60 * 1_000L

    data class Result(
        val exitCode: Int?,
        val timedOut: Boolean,
        val stdout: String,
        val stderr: String
    )

    class Session internal constructor(private val process: Process) : AutoCloseable {
        private val finished = AtomicBoolean(false)
        private val stdoutLog = RuntimeProcessSupervisor.BoundedLog(RuntimeProcessSupervisor.MAX_LOG_CHARS)
        private val stderrLog = RuntimeProcessSupervisor.BoundedLog(RuntimeProcessSupervisor.MAX_LOG_CHARS)
        private val stdoutThread = drain(process.inputStream, stdoutLog, "uqba-runtime-stdout")
        private val stderrThread = drain(process.errorStream, stderrLog, "uqba-runtime-stderr")

        fun isAlive(): Boolean = process.isAlive

        /** Waits for completion; forcibly terminates a process that exceeds the supplied limit. */
        fun await(timeoutMs: Long): Result {
            require(timeoutMs in RuntimeProcessSupervisor.MIN_TIMEOUT_MS..RuntimeProcessSupervisor.MAX_TIMEOUT_MS) {
                "Runtime timeout must be between 1 second and 30 minutes."
            }
            val completed = process.waitFor(timeoutMs, TimeUnit.MILLISECONDS)
            if (!completed) {
                process.destroy()
                if (!process.waitFor(1_500, TimeUnit.MILLISECONDS)) {
                    process.destroyForcibly()
                    process.waitFor(1_500, TimeUnit.MILLISECONDS)
                }
            }
            stdoutThread.join(1_000)
            stderrThread.join(1_000)
            finished.set(true)
            return Result(
                exitCode = if (process.isAlive) null else process.exitValue(),
                timedOut = !completed,
                stdout = stdoutLog.snapshot(),
                stderr = stderrLog.snapshot()
            )
        }

        /** Stops the child process when the owning activity/session is closed. */
        override fun close() {
            if (finished.compareAndSet(false, true) && process.isAlive) {
                process.destroy()
                if (!process.waitFor(1_000, TimeUnit.MILLISECONDS)) process.destroyForcibly()
            }
        }

        private fun drain(stream: InputStream, target: BoundedLog, name: String): Thread {
            return Thread({
                runCatching {
                    InputStreamReader(stream, Charsets.UTF_8).buffered().use { reader ->
                        val buffer = CharArray(4_096)
                        while (true) {
                            val count = reader.read(buffer)
                            if (count < 0) break
                            target.append(buffer, count)
                        }
                    }
                }
            }, name).apply {
                isDaemon = true
                start()
            }
        }
    }

    fun start(
        context: Context,
        runtime: RuntimePackageManager.InstalledRuntime,
        arguments: List<String> = emptyList(),
        environment: Map<String, String> = emptyMap()
    ): Session {
        require(arguments.none { it.indexOf(0.toChar()) >= 0 }) { "Runtime arguments cannot contain NUL characters." }
        val root = runtime.directory.canonicalFile
        val entrypoint = File(root, runtime.entrypoint).canonicalFile
        val rootPrefix = root.path.trimEnd(File.separatorChar) + File.separator
        require(entrypoint.path.startsWith(rootPrefix)) {
            "Runtime entrypoint escapes the installed package directory."
        }
        require(entrypoint.isFile) { "Runtime entrypoint is missing." }
        require(entrypoint.setExecutable(true, true) || entrypoint.canExecute()) {
            "Runtime entrypoint could not be marked executable."
        }
        val protectedEnvironment = setOf("HOME", "TMPDIR", "TMP", "TEMP", "LD_LIBRARY_PATH")
        require(environment.keys.all { it.matches(Regex("[A-Z_][A-Z0-9_]*")) && it !in protectedEnvironment }) {
            "Runtime environment contains an invalid or UQBA-managed variable name."
        }
        require(environment.values.none { it.indexOf(0.toChar()) >= 0 }) {
            "Runtime environment values cannot contain NUL characters."
        }

        val home = File(context.filesDir, "runtime-home").apply { mkdirs() }
        val temp = File(context.cacheDir, "runtime-tmp").apply { mkdirs() }
        require(home.isDirectory && temp.isDirectory) { "Runtime HOME/TMP directories could not be prepared." }
        val builder = ProcessBuilder(listOf(entrypoint.absolutePath) + arguments)
            .directory(root)
            .redirectErrorStream(false)

        builder.environment().apply {
            put("HOME", home.absolutePath)
            put("TMPDIR", temp.absolutePath)
            put("TMP", temp.absolutePath)
            put("TEMP", temp.absolutePath)
            val runtimeLibs = listOf(File(root, "runtime/lib"), File(root, "runtime/lib64"))
                .filter { it.isDirectory }
                .joinToString(File.pathSeparator) { it.absolutePath }
            if (runtimeLibs.isNotEmpty()) {
                val inherited = get("LD_LIBRARY_PATH").orEmpty()
                put("LD_LIBRARY_PATH", listOf(runtimeLibs, inherited).filter { it.isNotBlank() }.joinToString(File.pathSeparator))
            }
            putAll(environment)
        }

        return Session(builder.start())
    }

    private class BoundedLog(private val limit: Int) {
        private val content = StringBuilder()
        private var truncated = false

        @Synchronized
        fun append(chars: CharArray, count: Int) {
            val remaining = limit - content.length
            if (remaining > 0) content.append(chars, 0, minOf(count, remaining))
            if (count > remaining) truncated = true
        }

        @Synchronized
        fun snapshot(): String = content.toString() + if (truncated) "\n[UQBA: output truncated]" else ""
    }
}
