package com.animeshahilya.geminitts.ui.main.settings

import com.animeshahilya.geminitts.ui.main.PreferenceRow
import com.animeshahilya.geminitts.ui.main.formatFactor
import com.animeshahilya.geminitts.ui.main.UiState
import com.animeshahilya.geminitts.ui.main.MainScreenViewModel
import androidx.compose.foundation.layout.Row
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import com.animeshahilya.geminitts.R
import com.animeshahilya.geminitts.data.DigitGroupingMode
import com.animeshahilya.geminitts.data.PunctuationMode
import kotlinx.coroutines.delay

@Composable
internal fun SettingsHub(state: UiState, viewModel: MainScreenViewModel, onNavigate: (SettingsPage) -> Unit) {
    val lockLabels = listOfNotNull(
        if (state.unlockHigherRate) stringResource(R.string.settings_hub_turbo) else null,
        if (state.boostCallerRateScale) stringResource(R.string.settings_hub_boosted_rate) else null,
        if (state.lockSpeed) stringResource(R.string.settings_hub_speed_locked) else null,
        if (state.lockPitch) stringResource(R.string.settings_hub_pitch_locked) else null,
        if (state.lockVolume) stringResource(R.string.settings_hub_volume_locked) else null
    )
    val audioSummaryBase = stringResource(
        R.string.settings_hub_audio_summary,
        formatFactor(state.baseSpeed),
        state.volumePercent,
        state.clarityPreset.label
    )
    val lockSuffix = if (lockLabels.isNotEmpty()) {
        stringResource(R.string.settings_hub_locked_suffix, lockLabels.joinToString(", "))
    } else ""
    val audioSummary = audioSummaryBase + lockSuffix

    val opts = state.textOptions
    val textFeatures = listOfNotNull(
        if (opts.readCodesDigits) stringResource(R.string.settings_hub_feature_otp_digits) else null,
        if (opts.indianNumbering) stringResource(R.string.settings_hub_feature_indian_numbering) else null,
        if (opts.digitGrouping != DigitGroupingMode.OFF) opts.digitGrouping.label else null,
        if (opts.cleanMarkdown) stringResource(R.string.settings_hub_feature_markdown) else null,
        if (opts.silenceSymbols) stringResource(R.string.settings_hub_feature_silenced_symbols) else null,
        if (opts.splitCamelCase) stringResource(R.string.settings_hub_feature_code_split) else null,
        if (opts.shortenUrls) stringResource(R.string.settings_hub_feature_short_urls) else null,
        if (opts.normalizeTechWords) stringResource(R.string.settings_hub_feature_tech_words) else null,
        if (opts.punctuationMode == PunctuationMode.SPEAK_ALL) stringResource(R.string.settings_hub_feature_punctuation_all) else null,
        if (!opts.interpretSsml) stringResource(R.string.settings_hub_feature_literal_ssml) else null,
        if (opts.chunkLineBreaks || opts.chunkSentences || opts.shortChunks) stringResource(R.string.settings_hub_feature_chunking) else null
    )
    val textSummary = if (textFeatures.isEmpty()) {
        stringResource(R.string.settings_hub_text_standard)
    } else {
        textFeatures.joinToString(", ")
    }

    val appSummary = if (state.appProfiles.isEmpty()) {
        stringResource(R.string.settings_hub_apps_none)
    } else {
        pluralStringResource(R.plurals.settings_hub_apps_count, state.appProfiles.size, state.appProfiles.size)
    }
    val activePresetName = state.activePresetName
    val presetSummary = if (activePresetName != null) {
        stringResource(R.string.settings_hub_preset_active, activePresetName)
    } else if (state.presets.isEmpty()) {
        stringResource(R.string.settings_hub_preset_none)
    } else {
        pluralStringResource(R.plurals.settings_hub_preset_count, state.presets.size, state.presets.size)
    }
    // Tick while a timer is armed so the hub doesn't keep claiming "armed" after it expires.
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(state.sleepStopAtMs) {
        while (state.sleepStopAtMs > 0L && now < state.sleepStopAtMs) {
            delay(15_000L)
            now = System.currentTimeMillis()
        }
        // TtsPrefs expires the timer on its own clock; pull that change into UiState once.
        if (state.sleepStopAtMs > 0L && now >= state.sleepStopAtMs) viewModel.refreshEngineCheck()
    }
    val sleepSummary = stringResource(
        when {
            state.sleepStopAtMs <= 0L -> R.string.settings_hub_sleep_off
            now >= state.sleepStopAtMs -> R.string.settings_hub_sleep_active
            else -> R.string.settings_hub_sleep_armed
        }
    )
    val recentSummary = if (state.recentSpeechEnabled) {
        stringResource(R.string.settings_hub_recent_on, state.recentSpeechCount)
    } else {
        stringResource(R.string.settings_hub_recent_off)
    }
    val utilSummary = stringResource(R.string.settings_hub_utilities_summary, sleepSummary, recentSummary)

    PreferenceRow(stringResource(SettingsPage.AUDIO.titleRes), audioSummary) { onNavigate(SettingsPage.AUDIO) }
    PreferenceRow(stringResource(SettingsPage.TEXT.titleRes), textSummary) { onNavigate(SettingsPage.TEXT) }
    PreferenceRow(stringResource(SettingsPage.APPS.titleRes), appSummary) { onNavigate(SettingsPage.APPS) }
    PreferenceRow(stringResource(SettingsPage.PRESETS.titleRes), presetSummary) { onNavigate(SettingsPage.PRESETS) }
    PreferenceRow(stringResource(SettingsPage.UTILITIES.titleRes), utilSummary) { onNavigate(SettingsPage.UTILITIES) }
    PreferenceRow(
        stringResource(SettingsPage.BACKUP_ABOUT.titleRes),
        stringResource(R.string.settings_hub_backup_summary)
    ) { onNavigate(SettingsPage.BACKUP_ABOUT) }
}
