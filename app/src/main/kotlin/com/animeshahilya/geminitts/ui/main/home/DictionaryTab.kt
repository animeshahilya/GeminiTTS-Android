package com.animeshahilya.geminitts.ui.main.home

import com.animeshahilya.geminitts.ui.main.ClearableSearchField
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
import androidx.compose.runtime.key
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
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.animeshahilya.geminitts.R
import com.animeshahilya.geminitts.data.DictionaryRule
import com.animeshahilya.geminitts.data.label
import java.util.Locale
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue

private const val NEW_RULE_INDEX = -1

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
    // Store identity, not pattern text: duplicate patterns in different scopes are distinct rules.
    var editingIndex by rememberSaveable { mutableStateOf<Int?>(null) }
    val editingRule = remember(editingIndex, state.rules) {
        when (val index = editingIndex) {
            null -> null
            NEW_RULE_INDEX -> null to DictionaryRule("", "")
            else -> state.rules.getOrNull(index)?.let { it to it }
        }
    }
    var showTester by rememberSaveable { mutableStateOf(false) }
    var testPhrase by rememberSaveable { mutableStateOf("") }

    val filterLabels = listOf(
        stringResource(R.string.home_filter_all),
        stringResource(R.string.home_filter_words),
        stringResource(R.string.home_filter_single_char)
    )
    val testerToggleLabel = if (showTester) stringResource(R.string.home_hide_test) else stringResource(R.string.home_test)
    val emptyMessage = if (state.rules.isEmpty()) {
        stringResource(R.string.home_empty_rules)
    } else {
        stringResource(R.string.home_no_matching_rules)
    }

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
                    onClick = { editingIndex = NEW_RULE_INDEX },
                    modifier = Modifier.defaultMinSize(minHeight = 48.dp)
                ) { Text(stringResource(R.string.home_add_rule)) }
                OutlinedButton(onClick = onImportDic, modifier = Modifier.defaultMinSize(minHeight = 48.dp)) { Text(stringResource(R.string.home_import_dic)) }
                OutlinedButton(onClick = onExportDic, enabled = state.rules.isNotEmpty(), modifier = Modifier.defaultMinSize(minHeight = 48.dp)) {
                    Text(stringResource(R.string.home_export_dic))
                }
            }
        }

        if (state.rules.isNotEmpty()) {
            item(key = "search") {
                ClearableSearchField(
                    query = search,
                    onQueryChange = { search = it },
                    label = stringResource(R.string.home_search_rules),
                    modifier = Modifier.fillMaxWidth()
                )
            }
            item(key = "filters") {
                Row(
                    Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    filterLabels.forEachIndexed { idx, label ->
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
                    ) { Text(testerToggleLabel) }
                }
            }
            if (showTester) {
                item(key = "tester") {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = testPhrase,
                            onValueChange = { testPhrase = it },
                            label = { Text(stringResource(R.string.home_test_dictionary_phrase)) },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                        if (testPhrase.isNotBlank()) {
                            val out = remember(testPhrase, state.rules, state.testLocale) {
                                viewModel.previewTextTransform(testPhrase, useDictionaryOnly = true)
                            }
                            Text(
                                stringResource(R.string.home_test_result, out),
                                style = MaterialTheme.typography.bodySmall,
                                modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite }
                            )
                        }
                    }
                }
            }
        }

        item(key = "heading") {
            SectionTitle(stringResource(R.string.home_your_pronunciations, state.rules.size))
        }

        if (visible.isEmpty()) {
            item(key = "empty") {
                Text(
                    emptyMessage,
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
                        onEdit = { editingIndex = state.rules.indexOfFirst { it === rule }.takeIf { it >= 0 } },
                        onDelete = { viewModel.removeRule(rule) }
                    )
                    HorizontalDivider()
                }
            }
        }
    }

    editingRule?.let { (existing, draft) ->
        key(editingIndex) {
            RuleEditorDialog(
                isEdit = existing != null,
                initial = draft,
                languages = state.languages,
                onSave = { updated -> viewModel.saveRule(existing, updated) },
                onDismiss = { editingIndex = null }
            )
        }
    }
}
@Composable
internal fun RuleRow(rule: DictionaryRule, onEdit: () -> Unit, onDelete: () -> Unit) {
    val said = rule.replacement.ifEmpty { stringResource(R.string.home_nothing) }
    val flags = listOfNotNull(
        if (rule.isRegex) stringResource(R.string.home_flag_regex) else if (rule.wholeWord) null else stringResource(R.string.home_flag_substring),
        if (rule.caseSensitive) stringResource(R.string.home_flag_case) else null,
        if (rule.isCharacter) stringResource(R.string.home_flag_single_char) else null,
        rule.language.takeIf { it.isNotEmpty() }
    )
    val flagSuffix = if (flags.isEmpty()) "" else stringResource(R.string.home_flag_suffix, flags.joinToString(", "))
    val ruleText = stringResource(R.string.home_rule_display, rule.pattern, said, flagSuffix)
    val ruleDescription = stringResource(R.string.home_rule_description, rule.pattern, said, flagSuffix)
    val editDescription = stringResource(R.string.home_edit_rule, rule.pattern)
    val deleteDescription = stringResource(R.string.home_delete_rule, rule.pattern)
    Row(
        Modifier
            .fillMaxWidth()
            .defaultMinSize(minHeight = 48.dp)
            .padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            ruleText,
            modifier = Modifier
                .weight(1f)
                .clearAndSetSemantics {
                    contentDescription = ruleDescription
                }
        )
        TextButton(
            onClick = onEdit,
            modifier = Modifier
                .defaultMinSize(minHeight = 48.dp)
                .semantics { contentDescription = editDescription }
        ) {
            Text(
                stringResource(R.string.home_edit),
                modifier = Modifier.clearAndSetSemantics {}
            )
        }
        TextButton(
            onClick = onDelete,
            modifier = Modifier
                .defaultMinSize(minHeight = 48.dp)
                .semantics { contentDescription = deleteDescription }
        ) {
            Text(
                stringResource(R.string.home_delete),
                modifier = Modifier.clearAndSetSemantics {}
            )
        }
    }
}
