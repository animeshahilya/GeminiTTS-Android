package com.animeshahilya.geminitts.ui.main.settings

import com.animeshahilya.geminitts.ui.main.AppAlertDialog
import com.animeshahilya.geminitts.ui.main.DropdownSelector
import com.animeshahilya.geminitts.ui.main.OverrideSliders
import com.animeshahilya.geminitts.ui.main.describeVoice
import com.animeshahilya.geminitts.ui.main.AppEntry
import com.animeshahilya.geminitts.ui.main.VoiceChoice
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import com.animeshahilya.geminitts.R
import com.animeshahilya.geminitts.data.AppProfile
import com.animeshahilya.geminitts.data.ReadingStyle
import com.animeshahilya.geminitts.data.TextPreset
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue

@Composable
internal fun AppPickerDialog(apps: List<AppEntry>, onPick: (AppEntry) -> Unit, onDismiss: () -> Unit) {
    var query by rememberSaveable { mutableStateOf("") }
    val focusManager = LocalFocusManager.current
    val keyboardController = LocalSoftwareKeyboardController.current
    val filtered = remember(apps, query) {
        val q = query.trim().lowercase()
        if (q.isEmpty()) apps else apps.filter { it.label.lowercase().contains(q) || it.packageName.lowercase().contains(q) }
    }
    AppAlertDialog(
        onDismissRequest = onDismiss,
        title = "Choose app",
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    label = { Text("Search apps") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                    keyboardActions = KeyboardActions(onSearch = {
                        focusManager.clearFocus()
                        keyboardController?.hide()
                    }),
                    modifier = Modifier.fillMaxWidth()
                )
                LazyColumn(Modifier.weight(1f, fill = false).heightIn(max = 320.dp)) {
                    items(filtered, key = { it.packageName }) { entry ->
                        Column(
                            Modifier.fillMaxWidth().clickable { onPick(entry) }.padding(vertical = 10.dp)
                        ) {
                            Text(entry.label + if (entry.isScreenReader) " (Screen reader)" else "")
                            Text(entry.packageName, style = MaterialTheme.typography.bodySmall)
                        }
                        HorizontalDivider()
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Close") } }
    )
}

@Composable
internal fun AppProfileDialog(
    app: AppEntry,
    initial: AppProfile,
    voices: List<VoiceChoice>,
    customStyle: ReadingStyle,
    onSave: (AppProfile) -> Unit,
    onDismiss: () -> Unit
) {
    var voiceId by rememberSaveable { mutableStateOf(initial.voiceId) }
    var styleId by rememberSaveable { mutableStateOf(initial.styleId) }
    var speed by rememberSaveable { mutableFloatStateOf(initial.speed) }
    var pitch by rememberSaveable { mutableFloatStateOf(initial.pitch) }
    var volume by rememberSaveable { mutableFloatStateOf(initial.volume) }
    var textPreset by rememberSaveable { mutableStateOf(initial.textPreset) }

    AppAlertDialog(
        onDismissRequest = onDismiss,
        title = app.label,
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                DropdownSelector(
                    label = "Voice: ${voiceId ?: "Global default"}",
                    options = listOf<VoiceChoice?>(null) + voices,
                    itemLabel = { it?.let { v -> describeVoice(v.id, v.gender) } ?: "Global default" },
                    onSelect = { voiceId = it?.id },
                    isSelected = { it?.id == voiceId }
                )
                val styleName = styleId?.let { id -> ReadingStyle.resolve(id, customStyle).name } ?: "Global style"
                DropdownSelector(
                    label = "Style: $styleName",
                    options = listOf<ReadingStyle?>(null) + ReadingStyle.all(customStyle),
                    itemLabel = { it?.name ?: "Global style" },
                    onSelect = { styleId = it?.id },
                    isSelected = { it?.id == styleId }
                )
                DropdownSelector(
                    label = "Text rules: ${textPreset.label}",
                    options = TextPreset.entries,
                    itemLabel = { it.label },
                    onSelect = { textPreset = it },
                    isSelected = { it == textPreset }
                )
                OverrideSliders(
                    prefix = "App",
                    speed = speed,
                    pitch = pitch,
                    volume = volume,
                    onSpeedChange = { speed = it },
                    onPitchChange = { pitch = it },
                    onVolumeChange = { volume = it }
                )
            }
        },
        confirmButton = {
            Button(onClick = { onSave(AppProfile(app.packageName, voiceId, styleId, speed, pitch, volume, textPreset)) }) {
                Text("Save")
            }
        },
        dismissButton = {
            Row {
                if (!initial.isDefault) {
                    TextButton(onClick = { onSave(AppProfile(app.packageName)) }) { Text("Clear") }
                }
                TextButton(onClick = onDismiss) { Text("Cancel") }
            }
        }
    )
}
