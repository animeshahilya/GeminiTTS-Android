package com.animeshahilya.geminitts.ui.main.settings

import com.animeshahilya.geminitts.ui.main.SectionTitle
import android.content.Intent
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.core.net.toUri
import com.animeshahilya.geminitts.R
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue

private const val FEEDBACK_LINK = "https://chat.whatsapp.com/HKVrT3hFRsjER9mE2Jogax"

@Composable
internal fun BackupAboutSettingsPage(onExportBackup: () -> Unit, onImportBackup: () -> Unit) {
    val context = LocalContext.current

    SectionTitle("Backup & restore")
    Text(
        "Export or restore all settings, per-language overrides, per-app profiles, presets and dictionary rules as one JSON file.",
        style = MaterialTheme.typography.bodySmall
    )
    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Button(onClick = onExportBackup, modifier = Modifier.defaultMinSize(minHeight = 48.dp)) { Text("Export JSON") }
        OutlinedButton(onClick = onImportBackup, modifier = Modifier.defaultMinSize(minHeight = 48.dp)) { Text("Import JSON") }
    }

    HorizontalDivider()
    val version = remember {
        runCatching { context.packageManager.getPackageInfo(context.packageName, 0).versionName }.getOrNull().orEmpty()
    }
    SectionTitle("${stringResource(R.string.app_name)} $version")
    Text(
        "A text-to-speech engine for TalkBack and other apps using the on-device GenAI voices in Google's Speech Services. Speech is made on the phone; nothing leaves your device."
    )
    Text("Not made by or affiliated with Google.", style = MaterialTheme.typography.bodySmall)
    Button(onClick = {
        runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, FEEDBACK_LINK.toUri())) }
    }, modifier = Modifier.defaultMinSize(minHeight = 48.dp)) {
        Text("Join adev ally on WhatsApp")
    }
}
