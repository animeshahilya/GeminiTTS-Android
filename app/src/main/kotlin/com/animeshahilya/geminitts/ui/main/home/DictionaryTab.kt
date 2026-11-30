package com.animeshahilya.geminitts.ui.main.home

import com.animeshahilya.geminitts.ui.main.SectionTitle
import com.animeshahilya.geminitts.ui.main.MainScreenViewModel
import com.animeshahilya.geminitts.ui.main.UiState
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.animeshahilya.geminitts.data.DictionaryRule
import com.animeshahilya.geminitts.data.label
import java.util.Locale
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue

@Composable
fun DictionaryTab(
    state: UiState,
    viewModel: MainScreenViewModel,
    onImportDic: () -> Unit,
    onExportDic: () -> Unit,
    modifier: Modifier = Modifier
) {
    var search by rememberSaveable { mutableStateOf("") }
    var filterMode by rememberSaveable { mutableIntStateOf(0) }
    var editingRule by remember { mutableStateOf<Pair<DictionaryRule?, DictionaryRule>?>(null) }
    var showTester by rememberSaveable { mutableStateOf(false) }
    var testPhrase by rememberSaveable { mutableStateOf("") }

    val visible = remember(state.rules, search, filterMode) {
        val q = search.trim().lowercase()
        state.rules.filter { r ->
            val matchFilter = when (filterMode) {
                1 -> !r.isCharacter
                2 -> r.isCharacter
                else -> true
            }
            val matchQuery = q.isEmpty() || r.pattern.lowercase().contains(q) || r.replacement.lowercase().contains(q)
            matchFilter && matchQuery
        }
    }

    LazyColumn(
        modifier = modifier,
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item(key = "actions") {
            Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(
                    onClick = { editingRule = null to DictionaryRule("", "") },
                    modifier = Modifier.defaultMinSize(minHeight = 48.dp)
                ) { Text("Add rule") }
                OutlinedButton(onClick = onImportDic, modifier = Modifier.defaultMinSize(minHeight = 48.dp)) { Text("Import .dic") }
                OutlinedButton(onClick = onExportDic, enabled = state.rules.isNotEmpty(), modifier = Modifier.defaultMinSize(minHeight = 48.dp)) {
                    Text("Export .dic")
                }
            }
        }

        if (state.rules.isNotEmpty()) {
            item(key = "search") {
                OutlinedTextField(
                    value = search,
                    onValueChange = { search = it },
                    label = { Text("Search rules") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
            item(key = "filters") {
                Row(
                    Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    listOf("All", "Words", "Single char").forEachIndexed { idx, label ->
                        FilterChip(
                            selected = filterMode == idx,
                            onClick = { filterMode = idx },
                            label = { Text(label) },
                            modifier = Modifier.defaultMinSize(minHeight = 48.dp)
                        )
                    }
                    TextButton(
                        onClick = { showTester = !showTester },
                        modifier = Modifier.defaultMinSize(minHeight = 48.dp)
                    ) { Text(if (showTester) "Hide test" else "Test") }
                }
            }
            if (showTester) {
                item(key = "tester") {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = testPhrase,
                            onValueChange = { testPhrase = it },
                            label = { Text("Test dictionary on phrase") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                        if (testPhrase.isNotBlank()) {
                            val out = remember(testPhrase, state.rules, state.testLocale) {
                                viewModel.previewTextTransform(testPhrase, useDictionaryOnly = true)
                            }
                            Text("Result: $out", style = MaterialTheme.typography.bodySmall, modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite })
                        }
                    }
                }
            }
        }

        item(key = "heading") {
            SectionTitle("Your pronunciations (${state.rules.size})")
        }

        if (visible.isEmpty()) {
            item(key = "empty") {
                Text(
                    if (state.rules.isEmpty()) "No pronunciation rules yet. Tap Add rule or import an NVDA .dic file." else "No rules match your filter.",
                    style = MaterialTheme.typography.bodySmall
                )
            }
        } else {
            itemsIndexed(
                items = visible,
                key = { index, rule -> "$index|${rule.pattern}|${rule.language}|${rule.isCharacter}" }
            ) { _, rule ->
                Column {
                    RuleRow(
                        rule = rule,
                        onEdit = { editingRule = rule to rule },
                        onDelete = { viewModel.removeRule(rule) }
                    )
                    HorizontalDivider()
                }
            }
        }
    }

    editingRule?.let { (existing, draft) ->
        RuleEditorDialog(
            isEdit = existing != null,
            initial = draft,
            languages = state.languages,
            onSave = { updated -> viewModel.saveRule(existing, updated) },
            onDismiss = { editingRule = null }
        )
    }
}
@Composable
internal fun RuleRow(rule: DictionaryRule, onEdit: () -> Unit, onDelete: () -> Unit) {
    val said = rule.replacement.ifEmpty { "nothing" }
    val flags = listOfNotNull(
        if (rule.isRegex) "regex" else if (rule.wholeWord) null else "substring",
        if (rule.caseSensitive) "case" else null,
        if (rule.isCharacter) "single char" else null,
        rule.language.takeIf { it.isNotEmpty() }
    )
    val flagSuffix = if (flags.isEmpty()) "" else " (${flags.joinToString(", ")})"
    Row(
        Modifier.fillMaxWidth().defaultMinSize(minHeight = 48.dp).padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            "${rule.pattern} → $said$flagSuffix",
            modifier = Modifier.weight(1f).clearAndSetSemantics {
                contentDescription = "${rule.pattern}, said as $said$flagSuffix"
            }
        )
        TextButton(
            onClick = onEdit,
            modifier = Modifier.defaultMinSize(minHeight = 48.dp)
                .semantics { contentDescription = "Edit ${rule.pattern}" }
        ) { Text("Edit") }
        TextButton(
            onClick = onDelete,
            modifier = Modifier.defaultMinSize(minHeight = 48.dp)
                .semantics { contentDescription = "Delete ${rule.pattern}" }
        ) { Text("Delete") }
    }
}
