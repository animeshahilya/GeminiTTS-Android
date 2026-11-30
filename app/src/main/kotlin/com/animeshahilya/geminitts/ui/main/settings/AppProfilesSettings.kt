package com.animeshahilya.geminitts.ui.main.settings

import com.animeshahilya.geminitts.ui.main.formatOverrideFactors
import com.animeshahilya.geminitts.ui.main.AppEntry
import com.animeshahilya.geminitts.ui.main.MainScreenViewModel
import com.animeshahilya.geminitts.ui.main.UiState
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.animeshahilya.geminitts.R
import com.animeshahilya.geminitts.data.AppProfile
import com.animeshahilya.geminitts.data.ReadingStyle
import com.animeshahilya.geminitts.data.TextPreset
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue

@Composable
internal fun AppProfilesSettingsPage(state: UiState, viewModel: MainScreenViewModel) {
    var editingAppPkg by rememberSaveable { mutableStateOf<String?>(null) }
    val editingApp = remember(editingAppPkg, state.knownApps) {
        editingAppPkg?.let { pkg ->
            state.knownApps.firstOrNull { it.packageName == pkg } ?: AppEntry(pkg, pkg, false)
        }
    }
    var showAppPicker by rememberSaveable { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        if (state.knownApps.isEmpty()) viewModel.refreshApps()
    }

    Text(
        stringResource(R.string.settings_apps_description),
        style = MaterialTheme.typography.bodySmall
    )
    Button(
        onClick = { viewModel.refreshApps(); showAppPicker = true },
        modifier = Modifier.defaultMinSize(minHeight = 48.dp)
    ) { Text(stringResource(R.string.settings_apps_add_or_pick)) }

    val configuredEntries = state.appProfiles.keys.map { pkg ->
        state.knownApps.firstOrNull { it.packageName == pkg } ?: AppEntry(pkg, pkg, false)
    }
    if (configuredEntries.isEmpty()) {
        Text(stringResource(R.string.settings_apps_none), style = MaterialTheme.typography.bodySmall)
    }
    configuredEntries.forEach { app ->
        val profile = state.appProfiles[app.packageName]
        val parts = if (profile != null) {
            (listOfNotNull(
                profile.voiceId,
                profile.styleId?.let { s -> ReadingStyle.resolve(s, state.customStyle).name }
            ) + formatOverrideFactors(profile.speed, profile.pitch, profile.volume) + listOfNotNull(
                profile.textPreset.takeIf { it != TextPreset.INHERIT }?.label
            )).joinToString(", ")
        } else ""
        Row(
            Modifier.fillMaxWidth().defaultMinSize(minHeight = 52.dp).padding(vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(Modifier.weight(1f)) {
                Text(app.label + if (app.isScreenReader) stringResource(R.string.settings_screen_reader_suffix) else "")
                Text(parts.ifEmpty { stringResource(R.string.settings_apps_default) }, style = MaterialTheme.typography.bodySmall)
            }
            TextButton(onClick = { editingAppPkg = app.packageName }, modifier = Modifier.defaultMinSize(minHeight = 48.dp)) { Text(stringResource(R.string.settings_apps_edit)) }
            TextButton(
                onClick = { viewModel.setAppProfile(AppProfile(app.packageName)) },
                modifier = Modifier.defaultMinSize(minHeight = 48.dp)
            ) { Text(stringResource(R.string.settings_apps_remove)) }
        }
        HorizontalDivider()
    }

    if (showAppPicker) {
        AppPickerDialog(
            apps = state.knownApps,
            onPick = { showAppPicker = false; editingAppPkg = it.packageName },
            onDismiss = { showAppPicker = false }
        )
    }

    editingApp?.let { app ->
        AppProfileDialog(
            app = app,
            initial = state.appProfiles[app.packageName] ?: AppProfile(app.packageName),
            voices = state.voices,
            customStyle = state.customStyle,
            onSave = { viewModel.setAppProfile(it); editingAppPkg = null },
            onDismiss = { editingAppPkg = null }
        )
    }
}
