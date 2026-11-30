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
import androidx.compose.ui.unit.dp
import com.animeshahilya.geminitts.R
import com.animeshahilya.geminitts.audio.ClarityPreset
import java.util.Locale
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue

@Composable
internal fun AudioSettingsPage(state: UiState, viewModel: MainScreenViewModel) {
    SectionTitle("Speed, pitch, volume & locks")
    FactorSlider("Base speed", state.baseSpeed, 0.5f..3.5f, step = 0.05f, defaultValue = 1f, onChange = viewModel::setBaseSpeed)
    SwitchRow("Lock speed", "Ignore speed requested by TalkBack or apps; always use your speed and style.", state.lockSpeed, viewModel::setLockSpeed)
    FactorSlider("Base pitch", state.basePitch, 0.5f..2f, step = 0.05f, defaultValue = 1f, onChange = viewModel::setBasePitch)
    SwitchRow("Lock pitch", "Ignore pitch changes requested by apps.", state.lockPitch, viewModel::setLockPitch)
    PercentSlider("Volume & boost", state.volumePercent, 25..200, step = 5, defaultPercent = 100, onChange = viewModel::setVolumePercent)
    SwitchRow("Lock volume", "Ignore caller volume ducking or scaling.", state.lockVolume, viewModel::setLockVolume)

    HorizontalDivider()
    SectionTitle("Clarity & silence")
    Text("Consonant presence boost with true-peak clip protection.", style = MaterialTheme.typography.bodySmall)
    RadioOptionGroup(
        options = ClarityPreset.entries,
        isSelected = { it == state.clarityPreset },
        onSelect = viewModel::setClarity,
        label = { it.label },
        summary = { it.summary }
    )
    SwitchRow("Loudness leveler", "Gently evens out quiet syllables in longer speech.", state.levelerEnabled, viewModel::setLeveler)
    SwitchRow("Trim leading silence", "Strips initial dead air on swipes and cached clips.", state.trimSilence, viewModel::setTrimSilence)

    HorizontalDivider()
    SectionTitle("Saved audio cache")
    SwitchRow(
        "Remember spoken phrases",
        "${state.cachedPhrases} phrases (${"%.1f".format(Locale.ROOT, state.cachedBytes / (1024f * 1024f))} MB cached, up to 64 MB).",
        state.cacheEnabled,
        viewModel::setCacheEnabled
    )
    OutlinedButton(
        onClick = viewModel::clearCache,
        enabled = state.cachedPhrases > 0,
        modifier = Modifier.defaultMinSize(minHeight = 48.dp)
    ) { Text("Clear saved audio") }
}
