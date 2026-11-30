package com.animeshahilya.geminitts.ui.main.settings

import com.animeshahilya.geminitts.ui.main.PreferenceRow
import com.animeshahilya.geminitts.ui.main.formatFactor
import com.animeshahilya.geminitts.ui.main.UiState
import androidx.compose.foundation.layout.Row
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.res.stringResource
import com.animeshahilya.geminitts.R
import com.animeshahilya.geminitts.data.DigitGroupingMode
import kotlinx.coroutines.delay

@Composable
internal fun SettingsHub(state: UiState, onNavigate: (SettingsPage) -> Unit) {
    val lockLabels = listOfNotNull(
        if (state.lockSpeed) "speed locked" else null,
        if (state.lockPitch) "pitch locked" else null,
        if (state.lockVolume) "vol locked" else null
    )
    val audioSummary = buildString {
        append("${formatFactor(state.baseSpeed)} • ${state.volumePercent}% vol • ${state.clarityPreset.label}")
        if (lockLabels.isNotEmpty()) append(" (${lockLabels.joinToString(", ")})")
    }

    val opts = state.textOptions
    val textFeatures = listOfNotNull(
        if (opts.readCodesDigits) "OTP digits" else null,
        if (opts.indianNumbering) "Indian numbering" else null,
        if (opts.digitGrouping != DigitGroupingMode.OFF) opts.digitGrouping.label else null,
        if (opts.cleanMarkdown) "Markdown" else null,
        if (opts.silenceSymbols) "Silenced symbols" else null,
        if (opts.splitCamelCase) "Code split" else null,
        if (opts.shortenUrls) "Short URLs" else null,
        if (opts.normalizeTechWords) "Tech words" else null
    )
    val textSummary = if (textFeatures.isEmpty()) "Standard Unicode & repeat cleaning" else textFeatures.joinToString(", ")

    val appSummary = if (state.appProfiles.isEmpty()) "No app overrides yet" else "${state.appProfiles.size} app(s) customized"
    val presetSummary = state.activePresetName?.let { "Active: $it" }
        ?: if (state.presets.isEmpty()) "Save setups for one-tap switching" else "${state.presets.size} saved"
    // Tick while a timer is armed so the hub doesn't keep claiming "armed" after it expires.
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(state.sleepStopAtMs) {
        while (state.sleepStopAtMs > 0L) {
            delay(15_000L)
            now = System.currentTimeMillis()
        }
    }
    val utilSummary = buildString {
        append(
            when {
                state.sleepStopAtMs <= 0L -> "Sleep timer off"
                now >= state.sleepStopAtMs -> "Sleep timer active"
                else -> "Sleep timer armed"
            }
        )
        append(" • ")
        append(if (state.recentSpeechEnabled) "Recent speech on (${state.recentSpeechCount})" else "Recent speech off")
    }

    PreferenceRow(stringResource(SettingsPage.AUDIO.titleRes), audioSummary) { onNavigate(SettingsPage.AUDIO) }
    PreferenceRow(stringResource(SettingsPage.TEXT.titleRes), textSummary) { onNavigate(SettingsPage.TEXT) }
    PreferenceRow(stringResource(SettingsPage.APPS.titleRes), appSummary) { onNavigate(SettingsPage.APPS) }
    PreferenceRow(stringResource(SettingsPage.PRESETS.titleRes), presetSummary) { onNavigate(SettingsPage.PRESETS) }
    PreferenceRow(stringResource(SettingsPage.UTILITIES.titleRes), utilSummary) { onNavigate(SettingsPage.UTILITIES) }
    PreferenceRow(stringResource(SettingsPage.BACKUP_ABOUT.titleRes), "Export or import JSON settings and dictionary") { onNavigate(SettingsPage.BACKUP_ABOUT) }
}
