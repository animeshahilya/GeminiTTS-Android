package com.animeshahilya.geminitts.ui.main.settings

import com.animeshahilya.geminitts.ui.main.IntSlider
import com.animeshahilya.geminitts.ui.main.RadioOptionGroup
import com.animeshahilya.geminitts.ui.main.SectionTitle
import com.animeshahilya.geminitts.ui.main.SwitchRow
import com.animeshahilya.geminitts.ui.main.MainScreenViewModel
import com.animeshahilya.geminitts.ui.main.UiState
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.animeshahilya.geminitts.R
import com.animeshahilya.geminitts.data.DigitGroupingMode
import com.animeshahilya.geminitts.data.PunctuationMode
import com.animeshahilya.geminitts.data.TextOptions
import java.util.Locale
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue

/** Fixed demo fixture: its markdown, URL, camelCase, digits and emoji exercise the text rules. */
private const val DEFAULT_TEST_INPUT = "**OTP** 482910 for getUserName at https://example.com?id=1234567890 😂😂😂😂"

@Composable
internal fun TextSettingsPage(state: UiState, viewModel: MainScreenViewModel) {
    val opts = state.textOptions

    SectionTitle(stringResource(R.string.settings_text_section_numbers))
    SwitchRow(
        stringResource(R.string.settings_text_read_codes),
        stringResource(R.string.settings_text_read_codes_summary),
        opts.readCodesDigits
    ) { v ->
        viewModel.updateTextOptions { it.copy(readCodesDigits = v) }
    }
    SwitchRow(
        stringResource(R.string.settings_text_preserve_zeros),
        stringResource(R.string.settings_text_preserve_zeros_summary),
        opts.preserveLeadingZeros
    ) { v ->
        viewModel.updateTextOptions { it.copy(preserveLeadingZeros = v) }
    }
    SwitchRow(
        stringResource(R.string.settings_text_indian_numbering),
        stringResource(R.string.settings_text_indian_numbering_summary),
        opts.indianNumbering
    ) { v ->
        viewModel.updateTextOptions { it.copy(indianNumbering = v) }
    }
    Text(stringResource(R.string.settings_text_digit_grouping), style = MaterialTheme.typography.titleSmall)
    RadioOptionGroup(
        options = DigitGroupingMode.entries,
        isSelected = { it == opts.digitGrouping },
        onSelect = { mode -> viewModel.updateTextOptions { it.copy(digitGrouping = mode) } },
        label = { it.label },
        summary = { it.summary }
    )
    if (opts.digitGrouping != DigitGroupingMode.OFF) {
        IntSlider(
            label = stringResource(R.string.settings_text_min_digits),
            value = opts.digitGroupMinLen,
            range = 2..10,
            unit = stringResource(R.string.settings_text_digits_unit),
            defaultValue = 5
        ) { len ->
            viewModel.updateTextOptions { it.copy(digitGroupMinLen = len) }
        }
    }

    HorizontalDivider()
    SectionTitle(stringResource(R.string.settings_text_section_chat))
    SwitchRow(
        stringResource(R.string.settings_text_fancy_unicode),
        stringResource(R.string.settings_text_fancy_unicode_summary),
        opts.normalizeFancyUnicode
    ) { v ->
        viewModel.updateTextOptions { it.copy(normalizeFancyUnicode = v) }
    }
    SwitchRow(
        stringResource(R.string.settings_text_collapse_repeats),
        stringResource(R.string.settings_text_collapse_repeats_summary),
        opts.collapseRepeats
    ) { v ->
        viewModel.updateTextOptions { it.copy(collapseRepeats = v) }
    }
    SwitchRow(
        stringResource(R.string.settings_text_clean_markdown),
        stringResource(R.string.settings_text_clean_markdown_summary),
        opts.cleanMarkdown
    ) { v ->
        viewModel.updateTextOptions { it.copy(cleanMarkdown = v) }
    }
    SwitchRow(
        stringResource(R.string.settings_text_silence_symbols),
        stringResource(R.string.settings_text_silence_symbols_summary),
        opts.silenceSymbols
    ) { v ->
        viewModel.updateTextOptions { it.copy(silenceSymbols = v) }
    }
    if (opts.silenceSymbols) {
        OutlinedTextField(
            value = opts.silencedSymbols,
            onValueChange = { s -> viewModel.updateTextOptions { it.copy(silencedSymbols = s.take(TextOptions.MAX_SILENCED_SYMBOLS)) } },
            label = { Text(stringResource(R.string.settings_text_silenced_symbols_label)) },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )
        Row(
            Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            OutlinedButton(
                onClick = { viewModel.updateTextOptions { it.copy(silencedSymbols = (it.silencedSymbols + TextOptions.MARKDOWN_SYMBOLS).toSet().joinToString("")) } },
                modifier = Modifier.defaultMinSize(minHeight = 48.dp)
            ) { Text(stringResource(R.string.settings_text_add_markdown)) }
            OutlinedButton(
                onClick = { viewModel.updateTextOptions { it.copy(silencedSymbols = (it.silencedSymbols + TextOptions.CODE_SYMBOLS).toSet().joinToString("")) } },
                modifier = Modifier.defaultMinSize(minHeight = 48.dp)
            ) { Text(stringResource(R.string.settings_text_add_formatting)) }
            OutlinedButton(
                onClick = { viewModel.updateTextOptions { it.copy(silencedSymbols = (it.silencedSymbols + TextOptions.BULLET_SYMBOLS).toSet().joinToString("")) } },
                modifier = Modifier.defaultMinSize(minHeight = 48.dp)
            ) { Text(stringResource(R.string.settings_text_add_bullets)) }
            OutlinedButton(
                onClick = { viewModel.updateTextOptions { it.copy(silencedSymbols = TextOptions.DEFAULT_SILENCED_SYMBOLS) } },
                modifier = Modifier.defaultMinSize(minHeight = 48.dp)
            ) { Text(stringResource(R.string.settings_text_reset)) }
        }
    }
    SwitchRow(
        stringResource(R.string.settings_text_split_case),
        stringResource(R.string.settings_text_split_case_summary),
        opts.splitCamelCase
    ) { v ->
        viewModel.updateTextOptions { it.copy(splitCamelCase = v) }
    }
    SwitchRow(
        stringResource(R.string.settings_text_short_urls),
        stringResource(R.string.settings_text_short_urls_summary),
        opts.shortenUrls
    ) { v ->
        viewModel.updateTextOptions { it.copy(shortenUrls = v) }
    }
    SwitchRow(
        stringResource(R.string.settings_text_tech_words),
        stringResource(R.string.settings_text_tech_words_summary),
        opts.normalizeTechWords
    ) { v ->
        viewModel.updateTextOptions { it.copy(normalizeTechWords = v) }
    }
    Text(stringResource(R.string.settings_text_punctuation_mode), style = MaterialTheme.typography.titleSmall)
    RadioOptionGroup(
        options = PunctuationMode.entries,
        isSelected = { it == opts.punctuationMode },
        onSelect = { mode -> viewModel.updateTextOptions { it.copy(punctuationMode = mode) } },
        label = { it.label },
        summary = { it.summary }
    )
    SwitchRow(
        stringResource(R.string.settings_text_interpret_ssml),
        stringResource(R.string.settings_text_interpret_ssml_summary),
        opts.interpretSsml
    ) { v ->
        viewModel.updateTextOptions { it.copy(interpretSsml = v) }
    }

    HorizontalDivider()
    SectionTitle(stringResource(R.string.settings_text_section_chunking))
    SwitchRow(
        stringResource(R.string.settings_text_chunk_line_breaks),
        stringResource(R.string.settings_text_chunk_line_breaks_summary),
        opts.chunkLineBreaks
    ) { v ->
        viewModel.updateTextOptions { it.copy(chunkLineBreaks = v) }
    }
    SwitchRow(
        stringResource(R.string.settings_text_chunk_sentences),
        stringResource(R.string.settings_text_chunk_sentences_summary),
        opts.chunkSentences
    ) { v ->
        viewModel.updateTextOptions { it.copy(chunkSentences = v) }
    }
    SwitchRow(
        stringResource(R.string.settings_text_short_chunks),
        stringResource(R.string.settings_text_short_chunks_summary),
        opts.shortChunks
    ) { v ->
        viewModel.updateTextOptions { it.copy(shortChunks = v) }
    }

    HorizontalDivider()
    var testInput by rememberSaveable { mutableStateOf(DEFAULT_TEST_INPUT) }
    OutlinedTextField(
        value = testInput,
        onValueChange = { testInput = it },
        label = { Text(stringResource(R.string.settings_text_test_label)) },
        modifier = Modifier.fillMaxWidth()
    )
    val processed = remember(testInput, opts, state.rules, state.testLocale) { viewModel.previewTextTransform(testInput) }
    val outputText = stringResource(R.string.settings_text_output, processed)
    Text(
        outputText,
        style = MaterialTheme.typography.bodySmall,
        modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite }
    )
}
