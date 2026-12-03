package com.animeshahilya.geminitts.ui.main.home

import androidx.compose.animation.AnimatedVisibility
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
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.dp
import com.animeshahilya.geminitts.R
import com.animeshahilya.geminitts.data.ReadingStyle
import com.animeshahilya.geminitts.data.TestPassages
import com.animeshahilya.geminitts.data.label
import com.animeshahilya.geminitts.ui.main.DropdownSelector
import com.animeshahilya.geminitts.ui.main.ExpandableCard
import com.animeshahilya.geminitts.ui.main.FactorSlider
import com.animeshahilya.geminitts.ui.main.MainScreenViewModel
import com.animeshahilya.geminitts.ui.main.PauseSlider
import com.animeshahilya.geminitts.ui.main.PreferenceRow
import com.animeshahilya.geminitts.ui.main.PresetChipPicker
import com.animeshahilya.geminitts.ui.main.SectionTitle
import com.animeshahilya.geminitts.ui.main.UiState
import com.animeshahilya.geminitts.ui.main.describeVoice
import com.animeshahilya.geminitts.ui.main.openTtsSettings
import java.util.Locale

@Composable
fun VoiceTab(state: UiState, viewModel: MainScreenViewModel, onOpenSettings: () -> Unit) {
    val context = LocalContext.current
    val haptic = LocalHapticFeedback.current
    var tryExpanded by rememberSaveable { mutableStateOf(false) }

    if (!state.isDefaultEngine) {
        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = MaterialTheme.shapes.medium,
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer)
        ) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    stringResource(R.string.home_not_default_engine_message),
                    color = MaterialTheme.colorScheme.onSecondaryContainer
                )
                Button(
                    onClick = { openTtsSettings(context) },
                    modifier = Modifier.defaultMinSize(minHeight = 48.dp)
                ) { Text(stringResource(R.string.home_open_tts_settings)) }
            }
        }
    }

    if (state.presets.isNotEmpty()) {
        SectionTitle(stringResource(R.string.home_presets))
        val selectedPreset = state.presets.firstOrNull { it.name == state.activePresetName }
        PresetChipPicker(
            options = state.presets,
            selected = selectedPreset ?: state.presets.first(),
            label = { it.name },
            description = { "" },
            onSelect = { viewModel.applyPreset(it) }
        )
    }

    SectionTitle(stringResource(R.string.home_voice))
    if (state.loading) Text(stringResource(R.string.home_looking_for_voices))
    state.error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
    if (state.voices.isNotEmpty()) {
        Text(
            stringResource(R.string.home_default_voice_hint),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = MaterialTheme.shapes.medium,
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow)
        ) {
            Column(Modifier.selectableGroup()) {
                state.voices.forEachIndexed { index, voice ->
                    if (index > 0) HorizontalDivider()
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
                        Modifier
                            .fillMaxWidth()
                            .defaultMinSize(minHeight = 52.dp)
                            .padding(horizontal = 12.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            Modifier
                                .weight(1f)
                                .selectable(
                                    selected = voice.id == state.selectedVoice,
                                    onClick = {
                                        haptic.performHapticFeedback(HapticFeedbackType.Confirm)
                                        viewModel.selectVoice(voice.id)
                                    },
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
                            Text(desc, style = MaterialTheme.typography.bodyLarge)
                        }
                        if (isPreviewing) {
                            FilledTonalButton(
                                onClick = { viewModel.previewVoice(voice.id) },
                                modifier = Modifier.defaultMinSize(minHeight = 48.dp)
                                    .semantics {
                                        contentDescription = previewContentDescription
                                        stateDescription = previewStateDescription
                                    }
                            ) { Text(previewButtonLabel, modifier = Modifier.clearAndSetSemantics {}) }
                        } else {
                            TextButton(
                                onClick = { viewModel.previewVoice(voice.id) },
                                modifier = Modifier.defaultMinSize(minHeight = 48.dp)
                                    .semantics {
                                        contentDescription = previewContentDescription
                                        stateDescription = previewStateDescription
                                    }
                            ) { Text(previewButtonLabel, modifier = Modifier.clearAndSetSemantics {}) }
                        }
                    }
                }
            }
        }
    }

    SectionTitle(stringResource(R.string.home_reading_style))
    Text(
        stringResource(R.string.home_reading_style_hint),
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant
    )
    val allStyles = ReadingStyle.all(state.customStyle)
    val selectedStyle = ReadingStyle.resolve(state.styleId, state.customStyle)
    PresetChipPicker(
        options = allStyles,
        selected = selectedStyle,
        label = { it.name },
        description = { it.description },
        onSelect = { viewModel.setStyle(it.id) }
    )
    AnimatedVisibility(visible = state.styleId == ReadingStyle.CUSTOM) {
        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = MaterialTheme.shapes.medium,
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow)
        ) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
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
        }
    }

    val trySummary = stringResource(R.string.home_test_setup_summary, state.testLocale.label())
    ExpandableCard(
        title = stringResource(R.string.home_try_current_setup),
        summary = trySummary,
        expanded = tryExpanded,
        onExpandedChange = { tryExpanded = it }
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
                isSelected = { it.locale == state.testLocale },
                modifier = Modifier.fillMaxWidth()
            )
        }
        Row(
            Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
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
            Text(
                timing,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite }
            )
        }
    }

    PreferenceRow(
        title = stringResource(R.string.settings_title_hub),
        summary = stringResource(R.string.home_settings_link_label),
        onClick = onOpenSettings
    )
}
