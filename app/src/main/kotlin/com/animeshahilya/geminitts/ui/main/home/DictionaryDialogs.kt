package com.animeshahilya.geminitts.ui.main.home

import com.animeshahilya.geminitts.ui.main.AppAlertDialog
import com.animeshahilya.geminitts.ui.main.CheckboxRow
import com.animeshahilya.geminitts.ui.main.DropdownSelector
import com.animeshahilya.geminitts.ui.main.LanguageRow
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import com.animeshahilya.geminitts.data.DictionaryRule
import com.animeshahilya.geminitts.data.label
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue

@Composable
internal fun RuleEditorDialog(
    isEdit: Boolean,
    initial: DictionaryRule,
    languages: List<LanguageRow>,
    onSave: (DictionaryRule) -> String?,
    onDismiss: () -> Unit
) {
    var pattern by rememberSaveable { mutableStateOf(initial.pattern) }
    var replacement by rememberSaveable { mutableStateOf(initial.replacement) }
    var isRegex by rememberSaveable { mutableStateOf(initial.isRegex) }
    var wholeWord by rememberSaveable { mutableStateOf(initial.wholeWord) }
    var caseSensitive by rememberSaveable { mutableStateOf(initial.caseSensitive) }
    var isCharacter by rememberSaveable { mutableStateOf(initial.isCharacter) }
    var language by rememberSaveable { mutableStateOf(initial.language) }
    var error by rememberSaveable { mutableStateOf<String?>(null) }
    val focusManager = LocalFocusManager.current
    val keyboardController = LocalSoftwareKeyboardController.current

    AppAlertDialog(
        onDismissRequest = onDismiss,
        title = if (isEdit) "Edit pronunciation" else "Add pronunciation",
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = pattern,
                    onValueChange = { pattern = it; error = null },
                    label = { Text("Word or pattern") },
                    isError = error != null,
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next),
                    keyboardActions = KeyboardActions(onNext = { focusManager.moveFocus(FocusDirection.Down) }),
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = replacement,
                    onValueChange = { replacement = it; error = null },
                    label = { Text("Say it as") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                    keyboardActions = KeyboardActions(onDone = {
                        focusManager.clearFocus()
                        keyboardController?.hide()
                    }),
                    modifier = Modifier.fillMaxWidth()
                )
                error?.let {
                    Text(it, color = MaterialTheme.colorScheme.error, modifier = Modifier.semantics { liveRegion = LiveRegionMode.Assertive })
                }
                CheckboxRow("Regular expression", isRegex) { isRegex = it; error = null }
                if (!isRegex && !isCharacter) {
                    CheckboxRow("Whole words only", wholeWord) { wholeWord = it }
                }
                CheckboxRow("Case sensitive", caseSensitive) { caseSensitive = it }
                CheckboxRow("Single character / spelling only", isCharacter) { isCharacter = it }
                DropdownSelector(
                    label = "Language: ${if (language.isEmpty()) "All languages" else language}",
                    options = listOf<LanguageRow?>(null) + languages,
                    itemLabel = { row -> row?.let { "${it.locale.label()} (${it.locale.toLanguageTag()})" } ?: "All languages" },
                    onSelect = { row -> language = row?.locale?.toLanguageTag().orEmpty() },
                    isSelected = { it?.locale?.toLanguageTag().orEmpty() == language }
                )
            }
        },
        confirmButton = {
            Button(onClick = {
                val err = onSave(DictionaryRule(pattern, replacement, isRegex, wholeWord, caseSensitive, language, isCharacter))
                if (err == null) onDismiss() else error = err
            }) { Text(if (isEdit) "Save" else "Add") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}
