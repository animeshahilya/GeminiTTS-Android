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
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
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
        while (state.sleepStopAtMs > 0L && now < state.sleepStopAtMs) {
            delay(15_000L)
            now = System.currentTimeMillis()
        }
        if (state.sleepStopAtMs > 0L && now >= state.sleepStopAtMs) viewModel.refreshEngineCheck()
    }

    SectionTitle(stringResource(R.string.settings_utilities_sleep_title))
    val sleepStatus = when {
        state.sleepStopAtMs <= 0L -> stringResource(R.string.settings_utilities_sleep_off_status)
        now >= state.sleepStopAtMs -> stringResource(R.string.settings_utilities_sleep_active_status)
        else -> stringResource(
            R.string.settings_utilities_sleep_pausing_status,
            DateUtils.getRelativeTimeSpanString(state.sleepStopAtMs, now, DateUtils.MINUTE_IN_MILLIS).toString()
        )
    }
    Text(sleepStatus, style = MaterialTheme.typography.bodySmall)
    val sleepOffDescription = stringResource(R.string.settings_utilities_sleep_off_description)
    Row(
        Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        OutlinedButton(
            onClick = { viewModel.armSleepTimer(0) },
            enabled = state.sleepStopAtMs > 0L,
            modifier = Modifier.defaultMinSize(minHeight = 48.dp)
                .semantics { contentDescription = sleepOffDescription }
        ) { Text(stringResource(R.string.settings_utilities_sleep_off_label)) }
        listOf(15, 30, 45, 60).forEach { mins ->
            val minutesDescription = pluralStringResource(R.plurals.settings_utilities_minutes_description, mins, mins)
            val minutesLabel = stringResource(R.string.settings_utilities_minutes_short, mins)
            FilledTonalButton(
                onClick = { viewModel.armSleepTimer(mins) },
                modifier = Modifier.defaultMinSize(minHeight = 48.dp)
                    .semantics { contentDescription = minutesDescription }
            ) { Text(minutesLabel) }
        }
    }

    HorizontalDivider()
    SectionTitle(stringResource(R.string.settings_utilities_recent_title))
    SwitchRow(
        stringResource(R.string.settings_utilities_capture_recent),
        stringResource(R.string.settings_utilities_capture_recent_summary),
        state.recentSpeechEnabled,
        viewModel::setRecentSpeechEnabled
    )
    val openRecentLabel = stringResource(R.string.settings_utilities_open_recent, state.recentSpeechCount)
    OutlinedButton(
        onClick = {
            // Same cutoff as the Quick Settings tile: only speech after this instant is shown.
            val intent = Intent(context, RecentSpeechActivity::class.java)
                .putExtra(RecentSpeechActivity.EXTRA_OPENED_AT_MS, System.currentTimeMillis())
            context.startActivity(intent)
        },
        modifier = Modifier.defaultMinSize(minHeight = 48.dp)
    ) { Text(openRecentLabel) }
}
