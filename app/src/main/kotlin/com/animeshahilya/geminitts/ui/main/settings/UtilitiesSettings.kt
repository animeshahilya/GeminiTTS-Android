package com.animeshahilya.geminitts.ui.main.settings

import com.animeshahilya.geminitts.ui.main.SectionTitle
import com.animeshahilya.geminitts.ui.main.SwitchRow
import com.animeshahilya.geminitts.ui.main.MainScreenViewModel
import com.animeshahilya.geminitts.ui.main.UiState
import android.content.Intent
import android.text.format.DateUtils
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.animeshahilya.geminitts.R
import com.animeshahilya.geminitts.ui.RecentSpeechActivity
import kotlinx.coroutines.delay
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue

@Composable
internal fun UtilitiesSettingsPage(state: UiState, viewModel: MainScreenViewModel) {
    val context = LocalContext.current
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(Unit) {
        viewModel.refreshRecentSpeechCount()
    }
    LaunchedEffect(state.sleepStopAtMs) {
        now = System.currentTimeMillis()
        while (state.sleepStopAtMs > 0L) {
            delay(15_000L)
            now = System.currentTimeMillis()
        }
    }

    SectionTitle("Sleep timer")
    val sleepStatus = when {
        state.sleepStopAtMs <= 0L -> "Off."
        now >= state.sleepStopAtMs -> "Active: reading apps are paused (TalkBack still speaks)."
        else -> "Pausing reading apps ${DateUtils.getRelativeTimeSpanString(state.sleepStopAtMs, now, DateUtils.MINUTE_IN_MILLIS)} (TalkBack never pauses)."
    }
    Text(sleepStatus, style = MaterialTheme.typography.bodySmall)
    Row(
        Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        OutlinedButton(
            onClick = { viewModel.armSleepTimer(0) },
            enabled = state.sleepStopAtMs > 0L,
            modifier = Modifier.defaultMinSize(minHeight = 48.dp)
                .semantics { contentDescription = "Turn off sleep timer" }
        ) { Text("Off") }
        listOf(15, 30, 45, 60).forEach { mins ->
            FilledTonalButton(
                onClick = { viewModel.armSleepTimer(mins) },
                modifier = Modifier.defaultMinSize(minHeight = 48.dp)
                    .semantics { contentDescription = "$mins minutes" }
            ) { Text("${mins}m") }
        }
    }

    HorizontalDivider()
    SectionTitle("Recent speech")
    SwitchRow(
        "Capture recent speech in memory",
        "Keeps the last 15 spoken utterances for 5 minutes (never saved to disk). Also controlled by the Recent speech Quick Settings tile.",
        state.recentSpeechEnabled,
        viewModel::setRecentSpeechEnabled
    )
    OutlinedButton(
        onClick = {
            // Same cutoff as the Quick Settings tile: only speech after this instant is shown.
            val intent = Intent(context, RecentSpeechActivity::class.java)
                .putExtra(RecentSpeechActivity.EXTRA_OPENED_AT_MS, System.currentTimeMillis())
            context.startActivity(intent)
        },
        modifier = Modifier.defaultMinSize(minHeight = 48.dp)
    ) { Text("Open recent speech (${state.recentSpeechCount})") }
}
