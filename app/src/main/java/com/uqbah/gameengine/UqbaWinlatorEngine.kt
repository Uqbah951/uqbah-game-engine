package com.uqbah.gameengine

import android.app.Activity
import android.content.Intent
import com.winlator.box64.Box64Preset
import com.winlator.container.AudioDrivers
import com.winlator.container.Container
import com.winlator.container.ContainerManager
import com.winlator.container.GraphicsDrivers
import com.winlator.XServerDisplayActivity
import org.json.JSONObject
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import java.io.File
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

/**
 * UQBA-owned launch bridge into the pinned Android Wine/Box64 engine.
 * The upstream engine owns its X server, renderer, touch controls and audio
 * servers; UQBA owns library, game-file staging and launch selection.
 */
internal object UqbaWinlatorEngine {
    private const val CONTAINER_NAME = "UQBA Game Runtime"

    suspend fun launch(activity: Activity, stagedExecutable: File, gameTitle: String) {
        val executable = stagedExecutable.canonicalFile
        val stagedRoot = File(activity.filesDir, "staged-games").canonicalFile
        require(executable.isFile && executable.extension.equals("exe", true)) {
            "The staged Windows executable is missing."
        }
        require(executable.path.startsWith(stagedRoot.path + File.separator)) {
            "UQBA can only launch games staged in its private game directory."
        }
        val gameDirectory = executable.parentFile
            ?: throw IllegalArgumentException("The staged executable has no parent directory.")

        withContext(Dispatchers.IO) {
            UqbaRootFsInstaller.install(activity.applicationContext)
        }

        val manager = ContainerManager(activity)
        val container = manager.containers.firstOrNull { it.name == CONTAINER_NAME }
            ?: createDefaultContainer(activity, manager, gameDirectory)
        container.setName(CONTAINER_NAME)
        container.setDrives(Container.DEFAULT_DRIVES + "F:" + gameDirectory.absolutePath)
        container.saveData()

        withContext(Dispatchers.Main) {
            val intent = Intent(activity, XServerDisplayActivity::class.java).apply {
                putExtra("container_id", container.id)
                putExtra("exec_path", executable.absolutePath)
            }
            activity.startActivity(intent)
        }
    }

    private suspend fun createDefaultContainer(
        activity: Activity,
        manager: ContainerManager,
        gameDirectory: File
    ): Container = suspendCancellableCoroutine { continuation ->
        val data = JSONObject()
            .put("name", CONTAINER_NAME)
            .put("screenSize", Container.DEFAULT_SCREEN_SIZE)
            .put("graphicsDriver", GraphicsDrivers.getDefaultDriver(activity))
            .put("audioDriver", AudioDrivers.ALSA)
            .put("box64Preset", Box64Preset.CONSERVATIVE)
            .put("drives", Container.DEFAULT_DRIVES + "F:" + gameDirectory.absolutePath)

        manager.createContainerAsync(data) { created ->
            if (!continuation.isActive) return@createContainerAsync
            if (created == null) {
                continuation.resumeWithException(IllegalStateException("Could not create the UQBA Wine container from the upstream template."))
            } else {
                continuation.resume(created)
            }
        }
    }
}
