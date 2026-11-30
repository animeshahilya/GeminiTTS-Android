package com.animeshahilya.geminitts.ui.main.settings

import com.animeshahilya.geminitts.ui.main.AppAlertDialog
import com.animeshahilya.geminitts.ui.main.formatFactor
import com.animeshahilya.geminitts.ui.main.MainScreenViewModel
import com.animeshahilya.geminitts.ui.main.UiState
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import com.animeshahilya.geminitts.R
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue

@Composable
internal fun PresetsSettingsPage(state: UiState, viewModel: MainScreenViewModel) {
    var showSavePreset by rememberSaveable { mutableStateOf(false) }

    Text(
        "Save your active voice, style, speed, pitch, volume, clarity and text rules to switch in one tap or via the Voice preset Quick Settings tile.",
        style = MaterialTheme.typography.bodySmall
    )
    Button(onClick = { showSavePreset = true }, modifier = Modifier.defaultMinSize(minHeight = 48.dp)) {
        Text("Save current setup as preset")
    }
    if (state.presets.isEmpty()) {
        Text("No presets saved yet.", style = MaterialTheme.typography.bodySmall)
    }
    state.presets.forEach { preset ->
        Row(
            Modifier.fillMaxWidth().defaultMinSize(minHeight = 52.dp).padding(vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(Modifier.weight(1f)) {
                Text(preset.name + if (preset.name == state.activePresetName) " (in use)" else "")
                Text(
                    "${preset.voiceId ?: "default"} • ${formatFactor(preset.baseSpeed)} • ${preset.volumePercent}%",
                    style = MaterialTheme.typography.bodySmall
                )
            }
            TextButton(
                onClick = { viewModel.applyPreset(preset) },
                modifier = Modifier.defaultMinSize(minHeight = 48.dp)
                    .semantics { contentDescription = "Apply preset ${preset.name}" }
            ) { Text("Apply") }
            TextButton(
                onClick = { viewModel.deletePreset(preset.name) },
                modifier = Modifier.defaultMinSize(minHeight = 48.dp)
                    .semantics { contentDescription = "Delete preset ${preset.name}" }
            ) { Text("Delete") }
        }
        HorizontalDivider()
    }

    if (showSavePreset) {
        var name by rememberSaveable { mutableStateOf("") }
        val keyboardController = LocalSoftwareKeyboardController.current
        AppAlertDialog(
            onDismissRequest = { showSavePreset = false },
            title = "Save preset",
            text = {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Preset name (e.g. Fast Navigation)") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                    keyboardActions = KeyboardActions(onDone = {
                        if (name.isNotBlank()) {
                            viewModel.savePreset(name)
                            showSavePreset = false
                        } else {
                            keyboardController?.hide()
                        }
                    }),
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                Button(
                    onClick = { viewModel.savePreset(name); showSavePreset = false },
                    enabled = name.isNotBlank()
                ) { Text("Save") }
            },
            dismissButton = { TextButton(onClick = { showSavePreset = false }) { Text("Cancel") } }
        )
    }
}
