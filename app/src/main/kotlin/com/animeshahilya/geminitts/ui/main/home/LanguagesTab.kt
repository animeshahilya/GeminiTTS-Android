package com.animeshahilya.geminitts.ui.main.home

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.animeshahilya.geminitts.R
import com.animeshahilya.geminitts.data.LanguageOverride
import com.animeshahilya.geminitts.data.ScriptDetection
import com.animeshahilya.geminitts.data.label
import com.animeshahilya.geminitts.ui.main.AppAlertDialog
import com.animeshahilya.geminitts.ui.main.DropdownSelector
import com.animeshahilya.geminitts.ui.main.ExpandableCard
import com.animeshahilya.geminitts.ui.main.MainScreenViewModel
import com.animeshahilya.geminitts.ui.main.ModelStatus
import com.animeshahilya.geminitts.ui.main.OverrideSliders
import com.animeshahilya.geminitts.ui.main.SectionTitle
import com.animeshahilya.geminitts.ui.main.SwitchRow
import com.animeshahilya.geminitts.ui.main.UiState
import com.animeshahilya.geminitts.ui.main.VoiceChoice
import com.animeshahilya.geminitts.ui.main.describeVoice
import com.animeshahilya.geminitts.ui.main.formatOverrideFactors
import java.util.Locale

@Composable
fun LanguagesTab(state: UiState, viewModel: MainScreenViewModel) {
    var editingLocale by rememberSaveable { mutableStateOf<Locale?>(null) }

    SectionTitle(stringResource(R.string.home_languages))
    Text(
        stringResource(R.string.home_languages_intro),
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant
    )
    SwitchRow(
        stringResource(R.string.home_auto_download_title),
        stringResource(R.string.home_auto_download_summary),
        state.autoDownload,
        viewModel::setAutoDownload
    )
    SwitchRow(
        stringResource(R.string.home_script_auto_switch_title),
        stringResource(R.string.home_script_auto_switch_summary),
        state.scriptAutoSwitch,
        viewModel::setScriptAutoSwitch
    )
    if (state.scriptAutoSwitch) {
        var scriptsExpanded by rememberSaveable { mutableStateOf(false) }
        val configuredCount = state.scriptLanguages.size
        val summary = if (configuredCount == 0) {
            stringResource(R.string.home_script_defaults_summary)
        } else {
            stringResource(R.string.home_script_defaults_configured, configuredCount)
        }
        ExpandableCard(
            title = stringResource(R.string.home_script_defaults_title),
            summary = summary,
            expanded = scriptsExpanded,
            onExpandedChange = { scriptsExpanded = it }
        ) {
            val autoLabel = stringResource(R.string.home_script_auto)
            ScriptDetection.SHARED_SCRIPTS.forEach { script ->
                val scriptTitle = when (script) {
                    ScriptDetection.SCRIPT_LATIN -> stringResource(R.string.home_script_latin)
                    ScriptDetection.SCRIPT_CYRILLIC -> stringResource(R.string.home_script_cyrillic)
                    ScriptDetection.SCRIPT_ARABIC -> stringResource(R.string.home_script_arabic)
                    ScriptDetection.SCRIPT_DEVANAGARI -> stringResource(R.string.home_script_devanagari)
                    ScriptDetection.SCRIPT_HAN -> stringResource(R.string.home_script_han)
                    ScriptDetection.SCRIPT_BENGALI -> stringResource(R.string.home_script_bengali)
                    else -> script
                }
                val matchingAvailable = state.languages
                    .map { it.locale }
                    .filter { ScriptDetection.localeUsesScript(it, script) }
                val extras = ScriptDetection.candidateTagsForScript(script)
                    .map(Locale::forLanguageTag)
                    .filter { cand ->
                        matchingAvailable.none { it.toLanguageTag().equals(cand.toLanguageTag(), true) }
                    }
                val options = listOf<Locale?>(null) + (matchingAvailable + extras).distinctBy { it.label() }
                val selectedTag = state.scriptLanguages[script]
                val selectedLabel = if (selectedTag.isNullOrBlank()) {
                    autoLabel
                } else {
                    Locale.forLanguageTag(selectedTag).label()
                }
                DropdownSelector(
                    label = stringResource(R.string.home_script_label, scriptTitle, selectedLabel),
                    options = options,
                    itemLabel = { it?.label() ?: autoLabel },
                    onSelect = { viewModel.setScriptLanguage(script, it?.toLanguageTag()) },
                    isSelected = { loc ->
                        if (loc == null) selectedTag.isNullOrBlank()
                        else loc.toLanguageTag().equals(selectedTag, true)
                    },
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }
    }
    if (state.loading) Text(stringResource(R.string.home_looking_for_languages))

    if (state.languages.isNotEmpty()) {
        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = MaterialTheme.shapes.medium,
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow)
        ) {
            Column {
                state.languages.forEachIndexed { idx, row ->
                    if (idx > 0) HorizontalDivider()
                    val name = row.locale.label()
                    val tag = row.locale.toLanguageTag()
                    val ov = state.languageOverrides[tag]
                    val status = when (val s = row.status) {
                        ModelStatus.Checking -> stringResource(R.string.home_status_checking)
                        ModelStatus.Ready -> stringResource(R.string.home_status_ready)
                        ModelStatus.NeedsDownload -> stringResource(R.string.home_status_not_downloaded)
                        is ModelStatus.Downloading -> if (s.bytes > 0) {
                            stringResource(R.string.home_status_downloading_mb, s.bytes / (1024 * 1024))
                        } else {
                            stringResource(R.string.home_status_downloading)
                        }
                        is ModelStatus.Unavailable -> s.reason
                    }
                    val overrideSummary = ov?.let {
                        val parts = listOfNotNull(it.voiceId) +
                            formatOverrideFactors(it.speed, it.pitch, it.volume) +
                            listOfNotNull(if (!it.enabled) stringResource(R.string.home_hidden) else null)
                        parts.joinToString(", ")
                    }.orEmpty()
                    val rowSubtitle = if (overrideSummary.isEmpty()) status else "$status • $overrideSummary"
                    val downloadDescription = stringResource(R.string.home_download_language, name)
                    val customizeDescription = stringResource(R.string.home_customize_language, name)
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .defaultMinSize(minHeight = 56.dp)
                            .padding(horizontal = 16.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .semantics(mergeDescendants = true) {
                                    if (row.status !is ModelStatus.Downloading) liveRegion = LiveRegionMode.Polite
                                }
                        ) {
                            Text(name, style = MaterialTheme.typography.bodyLarge)
                            Text(
                                rowSubtitle,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Spacer(Modifier.width(8.dp))
                        if (row.status == ModelStatus.NeedsDownload) {
                            FilledTonalButton(
                                onClick = { viewModel.download(row.locale) },
                                modifier = Modifier.defaultMinSize(minHeight = 48.dp)
                                    .semantics { contentDescription = downloadDescription }
                            ) { Text(stringResource(R.string.home_download), modifier = Modifier.clearAndSetSemantics {}) }
                            Spacer(Modifier.width(4.dp))
                        }
                        TextButton(
                            onClick = { editingLocale = row.locale },
                            modifier = Modifier.defaultMinSize(minHeight = 48.dp)
                                .semantics { contentDescription = customizeDescription }
                        ) { Text(stringResource(R.string.home_tune), modifier = Modifier.clearAndSetSemantics {}) }
                    }
                }
            }
        }
    }

    editingLocale?.let { locale ->
        LanguageOverrideDialog(
            locale = locale,
            initial = state.languageOverrides[locale.toLanguageTag()] ?: LanguageOverride(locale.toLanguageTag()),
            voices = viewModel.voicesInLocale(locale),
            onSave = { viewModel.setLanguageOverride(it); editingLocale = null },
            onDismiss = { editingLocale = null }
        )
    }
}

@Composable
internal fun LanguageOverrideDialog(
    locale: Locale,
    initial: LanguageOverride,
    voices: List<VoiceChoice>,
    onSave: (LanguageOverride) -> Unit,
    onDismiss: () -> Unit
) {
    var voiceId by rememberSaveable { mutableStateOf(initial.voiceId) }
    var speed by rememberSaveable { mutableFloatStateOf(initial.speed) }
    var pitch by rememberSaveable { mutableFloatStateOf(initial.pitch) }
    var volume by rememberSaveable { mutableFloatStateOf(initial.volume) }
    var enabled by rememberSaveable { mutableStateOf(initial.enabled) }
    val globalDefault = stringResource(R.string.home_global_default)
    val voiceLabel = stringResource(R.string.home_voice_label, voiceId ?: globalDefault)
    val languagePrefix = stringResource(R.string.home_language_prefix)

    AppAlertDialog(
        onDismissRequest = onDismiss,
        title = locale.label(),
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                DropdownSelector(
                    label = voiceLabel,
                    options = listOf<VoiceChoice?>(null) + voices,
                    itemLabel = { it?.let { v -> describeVoice(v.id, v.gender) } ?: globalDefault },
                    onSelect = { voiceId = it?.id },
                    isSelected = { it?.id == voiceId }
                )
                OverrideSliders(
                    prefix = languagePrefix,
                    speed = speed,
                    pitch = pitch,
                    volume = volume,
                    onSpeedChange = { speed = it },
                    onPitchChange = { pitch = it },
                    onVolumeChange = { volume = it }
                )
                SwitchRow(
                    stringResource(R.string.home_show_in_system_list),
                    stringResource(R.string.home_show_in_system_summary),
                    enabled
                ) { enabled = it }
            }
        },
        confirmButton = {
            Button(onClick = { onSave(LanguageOverride(locale.toLanguageTag(), voiceId, speed, pitch, volume, enabled)) }) {
                Text(stringResource(R.string.home_save))
            }
        },
        dismissButton = {
            Row {
                if (!initial.isDefault) {
                    TextButton(onClick = { onSave(LanguageOverride(locale.toLanguageTag())) }) {
                        Text(stringResource(R.string.home_reset))
                    }
                }
                TextButton(onClick = onDismiss) { Text(stringResource(R.string.home_cancel)) }
            }
        }
    )
}
