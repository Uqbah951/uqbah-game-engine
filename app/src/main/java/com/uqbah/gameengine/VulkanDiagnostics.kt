package com.uqbah.gameengine

/**
 * Performs a real Vulkan loader/instance/physical-device probe in this app process.
 * It deliberately does not claim surface, swapchain, DXVK or game compatibility.
 */
internal object VulkanDiagnostics {
    private val libraryLoaded: Boolean = try {
        System.loadLibrary("uqba_vulkan_probe")
        true
    } catch (_: UnsatisfiedLinkError) {
        false
    } catch (_: SecurityException) {
        false
    }

    fun report(): String {
        if (!libraryLoaded) {
            return "Vulkan native probe: unavailable (native library could not be loaded for this ABI)."
        }
        return try {
            probe()
        } catch (error: Throwable) {
            "Vulkan native probe failed: ${error.javaClass.simpleName}: ${error.message ?: "unknown error"}"
        }
    }

    private external fun probe(): String
}
