package com.uqbah.gameengine

import android.content.SharedPreferences
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp

@Composable
internal fun GameProfileDialog(
    gameTitle: String,
    executableName: String,
    preferences: SharedPreferences,
    onDismiss: () -> Unit
) {
    val key = remember(executableName) { "profile_${executableName.lowercase()}" }
    var resolution by remember(key) { mutableStateOf(preferences.getString("${key}_resolution", "960x540") ?: "960x540") }
    var graphics by remember(key) { mutableStateOf(preferences.getString("${key}_graphics", "Auto") ?: "Auto") }
    var performance by remember(key) { mutableStateOf(preferences.getString("${key}_performance", "Balanced") ?: "Balanced") }
    var input by remember(key) { mutableStateOf(preferences.getString("${key}_input", "Touchscreen") ?: "Touchscreen") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("$gameTitle profile") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("Resolution")
                ProfileChoices(listOf("800x600", "960x540", "1280x720"), resolution) { resolution = it }
                Text("Graphics preference")
                ProfileChoices(listOf("Auto", "Vulkan", "OpenGL"), graphics) { graphics = it }
                Text("Performance preset")
                ProfileChoices(listOf("Battery saver", "Balanced", "Performance"), performance) { performance = it }
                Text("Input preference")
                ProfileChoices(listOf("Touchscreen", "Keyboard + mouse", "Gamepad"), input) { input = it }
                Text("Saved locally in UQBA. These settings become active only when a compatible runtime is integrated.")
            }
        },
        confirmButton = {
            TextButton(onClick = {
                preferences.edit()
                    .putString("${key}_resolution", resolution)
                    .putString("${key}_graphics", graphics)
                    .putString("${key}_performance", performance)
                    .putString("${key}_input", input)
                    .apply()
                onDismiss()
            }) { Text("Save profile") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}

@Composable
private fun ProfileChoices(options: List<String>, selected: String, onSelected: (String) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(0.dp)) {
        options.forEach { option ->
            Row(
                modifier = Modifier.fillMaxWidth().padding(vertical = 1.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                RadioButton(selected = selected == option, onClick = { onSelected(option) })
                Text(option)
            }
        }
    }
}
