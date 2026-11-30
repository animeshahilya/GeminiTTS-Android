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
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.animeshahilya.geminitts.R
import com.animeshahilya.geminitts.data.DigitGroupingMode
import com.animeshahilya.geminitts.data.TextOptions
import java.util.Locale
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue

@Composable
internal fun TextSettingsPage(state: UiState, viewModel: MainScreenViewModel) {
    val opts = state.textOptions

    SectionTitle("Numbers & OTP codes")
    SwitchRow("Read OTP & PIN codes digit by digit", "Detects codes near keywords like OTP, PIN, account, password.", opts.readCodesDigits) { v ->
        viewModel.updateTextOptions { it.copy(readCodesDigits = v) }
    }
    SwitchRow("Preserve leading zeros", "Reads 007 as 0 0 7 while leaving times and dates intact.", opts.preserveLeadingZeros) { v ->
        viewModel.updateTextOptions { it.copy(preserveLeadingZeros = v) }
    }
    SwitchRow("Indian numbering", "Reads 10,00,000, ₹5L and 2cr in lakh and crore.", opts.indianNumbering) { v ->
        viewModel.updateTextOptions { it.copy(indianNumbering = v) }
    }
    Text("Digit grouping for long numbers", style = MaterialTheme.typography.titleSmall)
    RadioOptionGroup(
        options = DigitGroupingMode.entries,
        isSelected = { it == opts.digitGrouping },
        onSelect = { mode -> viewModel.updateTextOptions { it.copy(digitGrouping = mode) } },
        label = { it.label },
        summary = { it.summary }
    )
    if (opts.digitGrouping != DigitGroupingMode.OFF) {
        IntSlider(
            label = "Minimum digits",
            value = opts.digitGroupMinLen,
            range = 2..10,
            unit = "digits",
            defaultValue = 5
        ) { len ->
            viewModel.updateTextOptions { it.copy(digitGroupMinLen = len) }
        }
    }

    HorizontalDivider()
    SectionTitle("Chat, Markdown & symbols")
    SwitchRow("Normalize fancy Unicode fonts", "Reads styled letters like 𝐇𝐞𝐥𝐥𝐨 as normal words.", opts.normalizeFancyUnicode) { v ->
        viewModel.updateTextOptions { it.copy(normalizeFancyUnicode = v) }
    }
    SwitchRow("Collapse repeated emojis & symbols", "Turns 😂😂😂😂 into 😂, 4 and ----- into a brief pause.", opts.collapseRepeats) { v ->
        viewModel.updateTextOptions { it.copy(collapseRepeats = v) }
    }
    SwitchRow("Clean Markdown formatting", "Strips **bold**, `code`, # headings, and keeps [link](url) text.", opts.cleanMarkdown) { v ->
        viewModel.updateTextOptions { it.copy(cleanMarkdown = v) }
    }
    SwitchRow("Silence formatting symbols", "Mutes decorative symbols while keeping -5, 3.14 and emails intact.", opts.silenceSymbols) { v ->
        viewModel.updateTextOptions { it.copy(silenceSymbols = v) }
    }
    if (opts.silenceSymbols) {
        OutlinedTextField(
            value = opts.silencedSymbols,
            onValueChange = { s -> viewModel.updateTextOptions { it.copy(silencedSymbols = s) } },
            label = { Text("Silenced symbols") },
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
            ) { Text("+ Markdown") }
            OutlinedButton(
                onClick = { viewModel.updateTextOptions { it.copy(silencedSymbols = (it.silencedSymbols + TextOptions.CODE_SYMBOLS).toSet().joinToString("")) } },
                modifier = Modifier.defaultMinSize(minHeight = 48.dp)
            ) { Text("+ Formatting") }
            OutlinedButton(
                onClick = { viewModel.updateTextOptions { it.copy(silencedSymbols = (it.silencedSymbols + TextOptions.BULLET_SYMBOLS).toSet().joinToString("")) } },
                modifier = Modifier.defaultMinSize(minHeight = 48.dp)
            ) { Text("+ Bullets") }
            OutlinedButton(
                onClick = { viewModel.updateTextOptions { it.copy(silencedSymbols = TextOptions.DEFAULT_SILENCED_SYMBOLS) } },
                modifier = Modifier.defaultMinSize(minHeight = 48.dp)
            ) { Text("Reset") }
        }
    }
    SwitchRow("Split CamelCase & snake_case", "Reads getUserName as get User Name and user_id as user id.", opts.splitCamelCase) { v ->
        viewModel.updateTextOptions { it.copy(splitCamelCase = v) }
    }
    SwitchRow("Shorten web links", "Reads domain and path without https://www. or tracking parameters.", opts.shortenUrls) { v ->
        viewModel.updateTextOptions { it.copy(shortenUrls = v) }
    }
    SwitchRow("Tech words & acronyms", "Pronounces ChatGPT, UPI, OTP, GPay, JSON and similar terms clearly.", opts.normalizeTechWords) { v ->
        viewModel.updateTextOptions { it.copy(normalizeTechWords = v) }
    }

    HorizontalDivider()
    var testInput by rememberSaveable { mutableStateOf("**OTP** 482910 for getUserName at https://example.com?id=1234567890 😂😂😂😂") }
    OutlinedTextField(
        value = testInput,
        onValueChange = { testInput = it },
        label = { Text("Test text processing") },
        modifier = Modifier.fillMaxWidth()
    )
    val processed = remember(testInput, opts, state.rules, state.testLocale) { viewModel.previewTextTransform(testInput) }
    Text(
        "Output: $processed",
        style = MaterialTheme.typography.bodySmall,
        modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite }
    )
}
