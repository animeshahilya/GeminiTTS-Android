package com.animeshahilya.geminitts.ui.main.home

import com.animeshahilya.geminitts.ui.main.DropdownSelector
import com.animeshahilya.geminitts.ui.main.FactorSlider
import com.animeshahilya.geminitts.ui.main.PauseSlider
import com.animeshahilya.geminitts.ui.main.RadioOptionGroup
import com.animeshahilya.geminitts.ui.main.SectionTitle
import com.animeshahilya.geminitts.ui.main.describeVoice
import com.animeshahilya.geminitts.ui.main.openTtsSettings
import com.animeshahilya.geminitts.ui.main.MainScreenViewModel
import com.animeshahilya.geminitts.ui.main.UiState
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.animeshahilya.geminitts.R
import com.animeshahilya.geminitts.data.ReadingStyle
import com.animeshahilya.geminitts.data.TestPassages
import com.animeshahilya.geminitts.data.label
import java.util.Locale
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue

@Composable
fun VoiceTab(state: UiState, viewModel: MainScreenViewModel, onOpenSettings: () -> Unit) {
    val context = LocalContext.current
    var tryExpanded by rememberSaveable { mutableStateOf(false) }

    if (!state.isDefaultEngine) {
        Card(Modifier.fillMaxWidth()) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(stringResource(R.string.home_not_default_engine_message))
                Button(onClick = { openTtsSettings(context) }) { Text(stringResource(R.string.home_open_tts_settings)) }
            }
        }
    }

    if (state.presets.isNotEmpty()) {
        SectionTitle(stringResource(R.string.home_presets))
        Row(
            Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            state.presets.forEach { preset ->
                FilterChip(
                    selected = preset.name == state.activePresetName,
                    onClick = { viewModel.applyPreset(preset) },
                    label = { Text(preset.name) },
                    modifier = Modifier.defaultMinSize(minHeight = 48.dp)
                )
            }
        }
    }

    SectionTitle(stringResource(R.string.home_voice))
    if (state.loading) Text(stringResource(R.string.home_looking_for_voices))
    state.error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
    if (state.voices.isNotEmpty()) {
        Text(stringResource(R.string.home_default_voice_hint), style = MaterialTheme.typography.bodySmall)
        Column(Modifier.selectableGroup()) {
            state.voices.forEach { voice ->
                val desc = describeVoice(voice.id, voice.gender)
                val isPreviewing = state.previewingVoiceId == voice.id
                val previewContentDescription = if (isPreviewing) {
                    stringResource(R.string.home_stop_preview_of, voice.id)
                } else {
                    stringResource(R.string.home_preview_voice, voice.id)
                }
                val previewStateDescription = if (isPreviewing) {
                    stringResource(R.string.home_speaking)
                } else {
                    stringResource(R.string.home_idle)
                }
                val previewButtonLabel = if (isPreviewing) {
                    stringResource(R.string.home_stop)
                } else {
                    stringResource(R.string.home_preview)
                }
                Row(
                    Modifier.fillMaxWidth().defaultMinSize(minHeight = 48.dp).padding(vertical = 2.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        Modifier
                            .weight(1f)
                            .selectable(
                                selected = voice.id == state.selectedVoice,
                                onClick = { viewModel.selectVoice(voice.id) },
                                role = Role.RadioButton
                            )
                            .semantics(mergeDescendants = true) {}
                            .padding(vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        RadioButton(
                            selected = voice.id == state.selectedVoice,
                            onClick = null,
                            modifier = Modifier.clearAndSetSemantics {}
                        )
                        Spacer(Modifier.width(12.dp))
                        Text(desc)
                    }
                    TextButton(
                        onClick = { viewModel.previewVoice(voice.id) },
                        modifier = Modifier.defaultMinSize(minHeight = 48.dp)
                            .semantics {
                                contentDescription = previewContentDescription
                                stateDescription = previewStateDescription
                            }
                    ) {
                        Text(previewButtonLabel)
                    }
                }
            }
        }
    }

    SectionTitle(stringResource(R.string.home_reading_style))
    Text(stringResource(R.string.home_reading_style_hint), style = MaterialTheme.typography.bodySmall)
    RadioOptionGroup(
        options = ReadingStyle.all(state.customStyle),
        isSelected = { it.id == state.styleId },
        onSelect = { viewModel.setStyle(it.id) },
        label = { it.name },
        summary = { it.description }
    )
    if (state.styleId == ReadingStyle.CUSTOM) {
        val c = state.customStyle
        FactorSlider(stringResource(R.string.home_style_speed), c.speed, 0.5f..3f, step = 0.05f, defaultValue = 1f) {
            viewModel.setCustomStyle(c.copy(speed = it))
        }
        FactorSlider(stringResource(R.string.home_style_pitch), c.pitch, 0.5f..2f, step = 0.05f, defaultValue = 1f) {
            viewModel.setCustomStyle(c.copy(pitch = it))
        }
        PauseSlider(stringResource(R.string.home_pause_after_sentences), c.sentencePauseMs, 1500) {
            viewModel.setCustomStyle(c.copy(sentencePauseMs = it))
        }
        PauseSlider(stringResource(R.string.home_pause_after_paragraphs), c.paragraphPauseMs, 3000) {
            viewModel.setCustomStyle(c.copy(paragraphPauseMs = it))
        }
    }

    val tryStateDescription = if (tryExpanded) stringResource(R.string.tts_state_expanded) else stringResource(R.string.tts_state_collapsed)
    val tryContentDescription = stringResource(R.string.home_try_setup_description, state.testLocale.label())
    val trySummary = stringResource(R.string.home_test_setup_summary, state.testLocale.label())
    val showHideLabel = if (tryExpanded) stringResource(R.string.home_hide) else stringResource(R.string.home_show)
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow)
    ) {
        Column(Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .defaultMinSize(minHeight = 52.dp)
                    .clickable { tryExpanded = !tryExpanded }
                    .semantics(mergeDescendants = true) {
                        role = Role.Button
                        stateDescription = tryStateDescription
                        contentDescription = tryContentDescription
                    }
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(Modifier.weight(1f)) {
                    Text(stringResource(R.string.home_try_current_setup), style = MaterialTheme.typography.titleSmall)
                    Text(trySummary, style = MaterialTheme.typography.bodySmall)
                }
                Text(showHideLabel, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
            }
            if (tryExpanded) {
                Column(
                    Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, bottom = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    var sampleIndex by rememberSaveable { mutableIntStateOf(0) }
                    var text by rememberSaveable { mutableStateOf(TestPassages.sampleFor(state.testLocale, 0)) }
                    LaunchedEffect(state.testLocale) {
                        if (TestPassages.isBuiltInSample(text)) {
                            sampleIndex = 0
                            text = TestPassages.sampleFor(state.testLocale, 0)
                        }
                    }
                    OutlinedTextField(
                        value = text,
                        onValueChange = { text = it },
                        label = { Text(stringResource(R.string.home_text_to_speak)) },
                        modifier = Modifier.fillMaxWidth()
                    )
                    if (state.languages.isNotEmpty()) {
                        DropdownSelector(
                            label = stringResource(R.string.home_language_label, state.testLocale.label()),
                            options = state.languages,
                            itemLabel = { it.locale.label() },
                            onSelect = { viewModel.setTestLocale(it.locale) },
                            isSelected = { it.locale == state.testLocale }
                        )
                    }
                    Row(
                        Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Button(
                            onClick = { viewModel.speak(text) },
                            enabled = text.isNotBlank(),
                            modifier = Modifier.defaultMinSize(minHeight = 48.dp)
                        ) { Text(stringResource(R.string.home_speak)) }
                        OutlinedButton(
                            onClick = viewModel::stop,
                            enabled = state.speaking,
                            modifier = Modifier.defaultMinSize(minHeight = 48.dp)
                        ) { Text(stringResource(R.string.home_stop)) }
                        OutlinedButton(
                            onClick = {
                                val count = TestPassages.passagesFor(state.testLocale).size
                                val nextIdx = (sampleIndex + 1) % count
                                sampleIndex = nextIdx
                                text = TestPassages.sampleFor(state.testLocale, nextIdx)
                            },
                            modifier = Modifier.defaultMinSize(minHeight = 48.dp)
                        ) { Text(stringResource(R.string.home_next_sample)) }
                    }
                    val firstSoundText = state.firstAudioMs?.let {
                        stringResource(R.string.home_first_sound_ms, it)
                    }
                    val finishedText = state.totalMs?.let {
                        stringResource(R.string.home_finished_in_s, "%.1f".format(Locale.ROOT, it / 1000f))
                    }
                    val timing = listOfNotNull(firstSoundText, finishedText).joinToString(", ")
                    if (timing.isNotEmpty()) {
                        Text(timing, modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite })
                    }
                }
            }
        }
    }

    TextButton(onClick = onOpenSettings, modifier = Modifier.defaultMinSize(minHeight = 48.dp)) {
        Text(stringResource(R.string.home_settings_link_label))
    }
}
