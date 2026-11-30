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

    SectionTitle(stringResource(R.string.settings_backup_title))
    Text(
        stringResource(R.string.settings_backup_description),
        style = MaterialTheme.typography.bodySmall
    )
    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Button(onClick = onExportBackup, modifier = Modifier.defaultMinSize(minHeight = 48.dp)) { Text(stringResource(R.string.settings_backup_export)) }
        OutlinedButton(onClick = onImportBackup, modifier = Modifier.defaultMinSize(minHeight = 48.dp)) { Text(stringResource(R.string.settings_backup_import)) }
    }

    HorizontalDivider()
    val version = remember {
        runCatching { context.packageManager.getPackageInfo(context.packageName, 0).versionName }.getOrNull().orEmpty()
    }
    val appName = stringResource(R.string.app_name)
    SectionTitle(stringResource(R.string.settings_about_title, appName, version))
    Text(stringResource(R.string.settings_about_description))
    Text(stringResource(R.string.settings_about_affiliation), style = MaterialTheme.typography.bodySmall)
    Button(onClick = {
        runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, FEEDBACK_LINK.toUri())) }
    }, modifier = Modifier.defaultMinSize(minHeight = 48.dp)) {
        Text(stringResource(R.string.settings_about_feedback))
    }
}
