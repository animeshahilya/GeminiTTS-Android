package com.animeshahilya.geminitts.ui.main.settings

import com.animeshahilya.geminitts.ui.main.FactorSlider
import com.animeshahilya.geminitts.ui.main.PercentSlider
import com.animeshahilya.geminitts.ui.main.RadioOptionGroup
import com.animeshahilya.geminitts.ui.main.SectionTitle
import com.animeshahilya.geminitts.ui.main.SwitchRow
import com.animeshahilya.geminitts.ui.main.MainScreenViewModel
import com.animeshahilya.geminitts.ui.main.UiState
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.animeshahilya.geminitts.R
import com.animeshahilya.geminitts.audio.ClarityPreset
import com.animeshahilya.geminitts.data.TtsPrefs
import java.util.Locale
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue

@Composable
internal fun AudioSettingsPage(state: UiState, viewModel: MainScreenViewModel) {
    SectionTitle(stringResource(R.string.settings_audio_section_speed))
    val maxSpeed = if (state.unlockHigherRate) TtsPrefs.TURBO_BASE_SPEED_MAX else TtsPrefs.STANDARD_BASE_SPEED_MAX
    FactorSlider(stringResource(R.string.settings_audio_base_speed), state.baseSpeed, 0.5f..maxSpeed, step = 0.05f, defaultValue = 1f, onChange = viewModel::setBaseSpeed)
    SwitchRow(
        stringResource(R.string.settings_audio_unlock_higher_rate),
        stringResource(R.string.settings_audio_unlock_higher_rate_summary),
        state.unlockHigherRate,
        viewModel::setUnlockHigherRate
    )
    SwitchRow(
        stringResource(R.string.settings_audio_boost_caller_scale),
        stringResource(R.string.settings_audio_boost_caller_scale_summary),
        state.boostCallerRateScale,
        viewModel::setBoostCallerRateScale
    )
    SwitchRow(
        stringResource(R.string.settings_audio_lock_speed),
        stringResource(R.string.settings_audio_lock_speed_summary),
        state.lockSpeed,
        viewModel::setLockSpeed
    )
    FactorSlider(stringResource(R.string.settings_audio_base_pitch), state.basePitch, 0.5f..2f, step = 0.05f, defaultValue = 1f, onChange = viewModel::setBasePitch)
    SwitchRow(
        stringResource(R.string.settings_audio_lock_pitch),
        stringResource(R.string.settings_audio_lock_pitch_summary),
        state.lockPitch,
        viewModel::setLockPitch
    )
    PercentSlider(stringResource(R.string.settings_audio_volume_boost), state.volumePercent, 25..200, step = 5, defaultPercent = 100, onChange = viewModel::setVolumePercent)
    SwitchRow(
        stringResource(R.string.settings_audio_lock_volume),
        stringResource(R.string.settings_audio_lock_volume_summary),
        state.lockVolume,
        viewModel::setLockVolume
    )

    HorizontalDivider()
    SectionTitle(stringResource(R.string.settings_audio_section_clarity))
    Text(stringResource(R.string.settings_audio_clarity_description), style = MaterialTheme.typography.bodySmall)
    RadioOptionGroup(
        options = ClarityPreset.entries,
        isSelected = { it == state.clarityPreset },
        onSelect = viewModel::setClarity,
        label = { it.label },
        summary = { it.summary }
    )
    SwitchRow(
        stringResource(R.string.settings_audio_leveler),
        stringResource(R.string.settings_audio_leveler_summary),
        state.levelerEnabled,
        viewModel::setLeveler
    )
    SwitchRow(
        stringResource(R.string.settings_audio_trim_silence),
        stringResource(R.string.settings_audio_trim_silence_summary),
        state.trimSilence,
        viewModel::setTrimSilence
    )

    HorizontalDivider()
    SectionTitle(stringResource(R.string.settings_audio_section_cache))
    val cachedMb = "%.1f".format(Locale.ROOT, state.cachedBytes / (1024f * 1024f))
    SwitchRow(
        stringResource(R.string.settings_audio_remember_phrases),
        pluralStringResource(R.plurals.settings_audio_cache_summary, state.cachedPhrases, state.cachedPhrases, cachedMb),
        state.cacheEnabled,
        viewModel::setCacheEnabled
    )
    OutlinedButton(
        onClick = viewModel::clearCache,
        enabled = state.cachedPhrases > 0,
        modifier = Modifier.defaultMinSize(minHeight = 48.dp)
    ) { Text(stringResource(R.string.settings_audio_clear_cache)) }
}
