package com.uqbah.gameengine

import android.content.Context
import android.content.Intent
import android.opengl.EGL14
import android.opengl.EGLConfig
import android.opengl.EGLContext
import android.opengl.EGLDisplay
import android.opengl.EGLSurface
import android.opengl.GLES20
import android.content.pm.PackageManager
import android.os.Build
import com.winlator.xenvironment.RootFS
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

internal object DeviceDiagnostics {
    private const val CRASH_FILE = "uqba-crash-latest.txt"
    private const val RUNTIME_LOG_FILE = "uqba-runtime-startup.log"

    fun installCrashHandler(context: Context) {
        val previous = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { thread, error ->
            try {
                File(context.filesDir, CRASH_FILE).writeText(buildString {
                    appendLine("UQBA Game Engine crash report")
                    appendLine("Time: ${timestamp()}")
                    appendLine("Thread: ${thread.name}")
                    appendLine("Device: ${Build.MANUFACTURER} ${Build.MODEL}")
                    appendLine("Android: ${Build.VERSION.RELEASE} (API ${Build.VERSION.SDK_INT})")
                    appendLine()
                    appendLine(error.stackTraceToString())
                })
            } catch (_: Exception) { }
            previous?.uncaughtException(thread, error)
        }
    }

    fun report(context: Context, detectedCount: Int, folderName: String): String {
        val gl = probeOpenGl()
        val vulkanAdvertised = Build.VERSION.SDK_INT >= 29 &&
            context.packageManager.hasSystemFeature(PackageManager.FEATURE_VULKAN_HARDWARE_LEVEL)
        val vulkanProbe = VulkanDiagnostics.report()
        val crash = File(context.filesDir, CRASH_FILE)
        val runtimeLog = File(context.filesDir, RUNTIME_LOG_FILE)
        val rootfs = RootFS.find(context).rootDir
        val runtimeInstalled = RootFS.find(context).isValid &&
            File(rootfs, "usr/local/bin/box64").isFile &&
            File(rootfs, "opt/wine/bin/wine").isFile
        return buildString {
            appendLine("UQBA GAME ENGINE — DEVICE REPORT")
            appendLine("Generated: ${timestamp()}")
            appendLine("App version: 0.15.0")
            appendLine("Manufacturer: ${Build.MANUFACTURER}")
            appendLine("Model: ${Build.MODEL}")
            appendLine("Device: ${Build.DEVICE}")
            appendLine("Android: ${Build.VERSION.RELEASE} (API ${Build.VERSION.SDK_INT})")
            appendLine("ABIs: ${Build.SUPPORTED_ABIS.joinToString()}")
            appendLine("OpenGL ES vendor: ${gl.vendor}")
            appendLine("OpenGL ES renderer: ${gl.renderer}")
            appendLine("OpenGL ES version: ${gl.version}")
            appendLine("Vulkan hardware feature advertised: ${if (vulkanAdvertised) "yes" else "no / not reported"}")
            appendLine("Vulkan API probe:")
            appendLine(vulkanProbe)
            appendLine("Detected EXE files: $detectedCount")
            appendLine("Selected game folder: $folderName")
            appendLine("Windows runtime bundle: ${RuntimePackageManager.installed(context)?.let { "BUNDLE ${it.id} ${it.version} (not execution-tested)" } ?: "No optional imported bundle"}")
            appendLine("Android Wine/Box64 rootfs: ${if (runtimeInstalled) "INSTALLED (execution not verified)" else "NOT INSTALLED OR INCOMPLETE"}")
            appendLine("Rootfs directory exists: ${rootfs.isDirectory}")
            appendLine("Box64 binary exists: ${File(rootfs, "usr/local/bin/box64").isFile}")
            appendLine("Wine binary exists: ${File(rootfs, "opt/wine/bin/wine").isFile}")
            appendLine("Runtime startup log available: ${runtimeLog.exists()}")
            if (runtimeLog.exists()) {
                appendLine("\n----- LAST RUNTIME STARTUP FAILURE -----")
                appendLine(runCatching { runtimeLog.readText() }.getOrDefault("Unable to read runtime startup log"))
            }
            appendLine("Crash report available: ${crash.exists()}")
            if (crash.exists()) {
                appendLine("\n----- LAST CRASH -----")
                appendLine(runCatching { crash.readText() }.getOrDefault("Unable to read crash report"))
            }
            appendLine("\nVulkan instance/device enumeration does not certify surface presentation, swapchain, DXVK, Wine, Box64 or game compatibility.")
        }
    }

    fun share(context: Context, report: String) {
        val send = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_SUBJECT, "UQBA Game Engine diagnostics")
            putExtra(Intent.EXTRA_TEXT, report)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(Intent.createChooser(send, "Share UQBA diagnostics").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    }

    private data class GlInfo(val vendor: String, val renderer: String, val version: String)

    private fun probeOpenGl(): GlInfo {
        var display: EGLDisplay = EGL14.EGL_NO_DISPLAY
        var surface: EGLSurface = EGL14.EGL_NO_SURFACE
        var glContext: EGLContext = EGL14.EGL_NO_CONTEXT
        try {
            display = EGL14.eglGetDisplay(EGL14.EGL_DEFAULT_DISPLAY)
            if (display == EGL14.EGL_NO_DISPLAY) return GlInfo("Unavailable", "Unavailable", "No EGL display")
            val versions = IntArray(2)
            if (!EGL14.eglInitialize(display, versions, 0, versions, 1)) return GlInfo("Unavailable", "Unavailable", "EGL initialization failed")
            val configAttrs = intArrayOf(EGL14.EGL_RENDERABLE_TYPE, EGL14.EGL_OPENGL_ES2_BIT, EGL14.EGL_SURFACE_TYPE, EGL14.EGL_PBUFFER_BIT, EGL14.EGL_RED_SIZE, 8, EGL14.EGL_GREEN_SIZE, 8, EGL14.EGL_BLUE_SIZE, 8, EGL14.EGL_NONE)
            val configs = arrayOfNulls<EGLConfig>(1)
            val count = IntArray(1)
            if (!EGL14.eglChooseConfig(display, configAttrs, 0, configs, 0, 1, count, 0) || count[0] == 0) return GlInfo("Unavailable", "Unavailable", "No EGL ES2 config")
            glContext = EGL14.eglCreateContext(display, configs[0], EGL14.EGL_NO_CONTEXT, intArrayOf(EGL14.EGL_CONTEXT_CLIENT_VERSION, 2, EGL14.EGL_NONE), 0)
            surface = EGL14.eglCreatePbufferSurface(display, configs[0], intArrayOf(EGL14.EGL_WIDTH, 1, EGL14.EGL_HEIGHT, 1, EGL14.EGL_NONE), 0)
            if (glContext == EGL14.EGL_NO_CONTEXT || surface == EGL14.EGL_NO_SURFACE || !EGL14.eglMakeCurrent(display, surface, surface, glContext)) return GlInfo("Unavailable", "Unavailable", "Unable to create GLES context")
            return GlInfo(GLES20.glGetString(GLES20.GL_VENDOR) ?: "Unknown", GLES20.glGetString(GLES20.GL_RENDERER) ?: "Unknown", GLES20.glGetString(GLES20.GL_VERSION) ?: "Unknown")
        } catch (e: Exception) {
            return GlInfo("Probe error", e.javaClass.simpleName, e.message ?: "Unknown error")
        } finally {
            if (display != EGL14.EGL_NO_DISPLAY) {
                if (surface != EGL14.EGL_NO_SURFACE) EGL14.eglDestroySurface(display, surface)
                if (glContext != EGL14.EGL_NO_CONTEXT) EGL14.eglDestroyContext(display, glContext)
                EGL14.eglTerminate(display)
            }
        }
    }

    private fun timestamp(): String = SimpleDateFormat("yyyy-MM-dd HH:mm:ss z", Locale.US).format(Date())
}
