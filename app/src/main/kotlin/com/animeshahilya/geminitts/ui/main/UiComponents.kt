package com.animeshahilya.geminitts.ui.main

import android.content.Context
import android.content.Intent
import android.provider.Settings
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.disabled
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.paneTitle
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.DialogProperties
import com.animeshahilya.geminitts.R
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToInt

fun openTtsSettings(context: Context) {
    val openedTtsSettings = runCatching {
        context.startActivity(
            Intent("com.android.settings.TTS_SETTINGS").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        )
    }.isSuccess
    if (!openedTtsSettings) {
        runCatching {
            context.startActivity(Intent(Settings.ACTION_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        }
    }
}

@Composable
fun SectionTitle(text: String, modifier: Modifier = Modifier) {
    Text(
        text,
        style = MaterialTheme.typography.labelLarge,
        color = MaterialTheme.colorScheme.primary,
        modifier = modifier
            .padding(top = 4.dp)
            .semantics { heading() }
    )
}

/**
 * AlertDialog configured to announce its pane title to TalkBack and keep inputs, validation text,
 * and actions above system bars and the software keyboard.
 */
@Composable
fun AppAlertDialog(
    onDismissRequest: () -> Unit,
    title: String,
    confirmButton: @Composable () -> Unit,
    modifier: Modifier = Modifier,
    dismissButton: (@Composable () -> Unit)? = null,
    text: @Composable () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismissRequest,
        properties = DialogProperties(decorFitsSystemWindows = false),
        modifier = modifier
            .systemBarsPadding()
            .imePadding()
            .semantics { paneTitle = title },
        title = { Text(title, modifier = Modifier.semantics { heading() }) },
        text = text,
        confirmButton = confirmButton,
        dismissButton = dismissButton
    )
}

/**
 * Navigation row following Tarang's SettingsClickableRow conventions: child texts merge naturally
 * so TalkBack speaks the row once with its native Button role and "open" action label.
 */
@Composable
fun PreferenceRow(title: String, summary: String, onClick: () -> Unit) {
    val haptic = LocalHapticFeedback.current
    Column(Modifier.fillMaxWidth()) {
        Row(
            Modifier
                .fillMaxWidth()
                .defaultMinSize(minHeight = 64.dp)
                .clickable(
                    onClickLabel = stringResource(R.string.open)
                ) {
                    haptic.performHapticFeedback(HapticFeedbackType.Confirm)
                    onClick()
                }
                .semantics(mergeDescendants = true) { role = Role.Button }
                .padding(vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(title, style = MaterialTheme.typography.titleSmall)
                Text(summary, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Spacer(Modifier.width(12.dp))
            Icon(
                imageVector = AppIcons.ChevronRight,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        HorizontalDivider()
    }
}

/**
 * Toggle row aligned with Tarang's SettingsSwitchRow: uses native [Role.Switch] state without
 * duplicating labels in `contentDescription` so TalkBack speaks each switch cleanly once.
 */
@Composable
fun SwitchRow(
    title: String,
    summary: String,
    checked: Boolean,
    onChange: (Boolean) -> Unit
) {
    val haptic = LocalHapticFeedback.current
    Row(
        Modifier
            .fillMaxWidth()
            .defaultMinSize(minHeight = 52.dp)
            .toggleable(
                value = checked,
                role = Role.Switch,
                onValueChange = {
                    haptic.performHapticFeedback(HapticFeedbackType.Confirm)
                    onChange(it)
                }
            )
            .semantics(mergeDescendants = true) {}
            .padding(vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.bodyLarge)
            if (summary.isNotEmpty()) {
                Spacer(Modifier.height(2.dp))
                Text(summary, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        Spacer(Modifier.width(16.dp))
        Switch(
            checked = checked,
            onCheckedChange = null,
            modifier = Modifier.clearAndSetSemantics {}
        )
    }
}

@Composable
fun CheckboxRow(label: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    val haptic = LocalHapticFeedback.current
    Row(
        Modifier
            .fillMaxWidth()
            .defaultMinSize(minHeight = 48.dp)
            .toggleable(
                value = checked,
                role = Role.Checkbox,
                onValueChange = {
                    haptic.performHapticFeedback(HapticFeedbackType.Confirm)
                    onChange(it)
                }
            )
            .semantics(mergeDescendants = true) {},
        verticalAlignment = Alignment.CenterVertically
    ) {
        Checkbox(checked = checked, onCheckedChange = null, modifier = Modifier.clearAndSetSemantics {})
        Spacer(Modifier.width(8.dp))
        Text(label, style = MaterialTheme.typography.bodyMedium)
    }
}

@Composable
fun <T> RadioOptionGroup(
    options: List<T>,
    isSelected: (T) -> Boolean,
    onSelect: (T) -> Unit,
    label: (T) -> String,
    summary: (T) -> String,
    modifier: Modifier = Modifier
) {
    val haptic = LocalHapticFeedback.current
    Column(modifier.selectableGroup()) {
        options.forEach { item ->
            val selected = isSelected(item)
            Row(
                Modifier
                    .fillMaxWidth()
                    .defaultMinSize(minHeight = 48.dp)
                    .selectable(
                        selected = selected,
                        onClick = {
                            haptic.performHapticFeedback(HapticFeedbackType.Confirm)
                            onSelect(item)
                        },
                        role = Role.RadioButton
                    )
                    .semantics(mergeDescendants = true) {}
                    .padding(vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                RadioButton(selected = selected, onClick = null, modifier = Modifier.clearAndSetSemantics {})
                Spacer(Modifier.width(12.dp))
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(label(item), style = MaterialTheme.typography.bodyLarge)
                    Text(summary(item), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
    }
}

/** Compact segmented choice control following Tarang's SettingsChoiceRow pattern. */
@Composable
fun <T> SegmentedChoiceRow(
    title: String,
    options: List<T>,
    selected: T,
    label: (T) -> String,
    caption: String? = null,
    onSelect: (T) -> Unit,
    modifier: Modifier = Modifier
) {
    val haptic = LocalHapticFeedback.current
    Column(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(title, style = MaterialTheme.typography.bodyLarge)
        SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
            options.forEachIndexed { index, option ->
                SegmentedButton(
                    selected = option == selected,
                    onClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.Confirm)
                        onSelect(option)
                    },
                    shape = SegmentedButtonDefaults.itemShape(index, options.size),
                    modifier = Modifier.defaultMinSize(minHeight = 48.dp)
                ) {
                    Text(label(option), maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
        }
        if (!caption.isNullOrBlank()) {
            Text(
                caption,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite }
            )
        }
    }
}

/**
 * Horizontal preset chip strip with a polite live summary caption below, matching Tarang's
 * SoundZone preset selector.
 */
@Composable
fun <T> PresetChipPicker(
    options: List<T>,
    selected: T,
    label: (T) -> String,
    description: (T) -> String,
    onSelect: (T) -> Unit,
    modifier: Modifier = Modifier
) {
    val haptic = LocalHapticFeedback.current
    Column(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row(
            Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            options.forEach { option ->
                val isSelected = option == selected
                FilterChip(
                    selected = isSelected,
                    onClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.Confirm)
                        onSelect(option)
                    },
                    label = { Text(label(option), maxLines = 1, overflow = TextOverflow.Ellipsis) },
                    leadingIcon = if (isSelected) {
                        {
                            Icon(
                                imageVector = AppIcons.Check,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    } else null,
                    modifier = Modifier.defaultMinSize(minHeight = 48.dp)
                )
            }
        }
        val activeDesc = description(selected)
        if (activeDesc.isNotBlank()) {
            Text(
                activeDesc,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite }
            )
        }
    }
}

/** Dropdown selector with Tarang-style radio semantics and trailing checkmark indicator. */
@Composable
fun <T> DropdownSelector(
    label: String,
    options: List<T>,
    itemLabel: (T) -> String,
    onSelect: (T) -> Unit,
    modifier: Modifier = Modifier,
    isSelected: (T) -> Boolean = { false }
) {
    val haptic = LocalHapticFeedback.current
    var open by remember { mutableStateOf(false) }
    Box(modifier) {
        OutlinedButton(
            onClick = { open = true },
            modifier = Modifier.defaultMinSize(minHeight = 48.dp)
        ) {
            Text(label, modifier = Modifier.weight(1f, fill = false), maxLines = 1, overflow = TextOverflow.Ellipsis)
            Spacer(Modifier.width(6.dp))
            Icon(imageVector = AppIcons.ExpandMore, contentDescription = null, modifier = Modifier.size(18.dp))
        }
        DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
            options.forEach { option ->
                val selected = isSelected(option)
                DropdownMenuItem(
                    text = { Text(itemLabel(option)) },
                    trailingIcon = if (selected) {
                        {
                            Icon(
                                imageVector = AppIcons.Check,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary
                            )
                        }
                    } else null,
                    modifier = Modifier.semantics {
                        role = Role.RadioButton
                        this.selected = selected
                    },
                    onClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.Confirm)
                        onSelect(option)
                        open = false
                    }
                )
            }
        }
    }
}

/**
 * Collapsible Material card patterned after Tarang's ExpandableSection: animates chevron rotation
 * and spring expansion while keeping TalkBack header/state semantics concise and non-redundant.
 */
@Composable
fun ExpandableCard(
    title: String,
    summary: String,
    expanded: Boolean,
    onExpandedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit
) {
    val haptic = LocalHapticFeedback.current
    val stateDesc = if (expanded) stringResource(R.string.tts_state_expanded) else stringResource(R.string.tts_state_collapsed)
    val clickActionLabel = if (expanded) stringResource(R.string.action_collapse) else stringResource(R.string.action_expand)
    val chevronRotation by animateFloatAsState(targetValue = if (expanded) 180f else 0f, label = "cardChevron")
    Card(
        modifier = modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.medium,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow)
    ) {
        Column(Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .defaultMinSize(minHeight = 56.dp)
                    .clickable(role = Role.Button, onClickLabel = clickActionLabel) {
                        haptic.performHapticFeedback(HapticFeedbackType.Confirm)
                        onExpandedChange(!expanded)
                    }
                    .semantics(mergeDescendants = true) {
                        role = Role.Button
                        stateDescription = stateDesc
                    }
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        title,
                        style = MaterialTheme.typography.titleSmall,
                        modifier = Modifier.semantics { heading() }
                    )
                    Text(
                        summary,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Spacer(Modifier.width(12.dp))
                Icon(
                    imageVector = AppIcons.ExpandMore,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.rotate(chevronRotation)
                )
            }
            AnimatedVisibility(
                visible = expanded,
                enter = expandVertically(
                    animationSpec = spring(dampingRatio = Spring.DampingRatioLowBouncy, stiffness = Spring.StiffnessMediumLow),
                    expandFrom = Alignment.Top
                ) + fadeIn(),
                exit = shrinkVertically(
                    animationSpec = spring(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = Spring.StiffnessMedium),
                    shrinkTowards = Alignment.Top
                ) + fadeOut()
            ) {
                Column(
                    Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, bottom = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    content = content
                )
            }
        }
    }
}

/** Rounded search input with trailing Clear action, leaving typed text accessible to TalkBack. */
@Composable
fun ClearableSearchField(
    query: String,
    onQueryChange: (String) -> Unit,
    label: String,
    modifier: Modifier = Modifier
) {
    val focusManager = LocalFocusManager.current
    val keyboardController = LocalSoftwareKeyboardController.current
    val clearLabel = stringResource(R.string.clear_search)
    OutlinedTextField(
        value = query,
        onValueChange = onQueryChange,
        label = { Text(label) },
        leadingIcon = { Icon(imageVector = AppIcons.Search, contentDescription = null) },
        trailingIcon = if (query.isNotEmpty()) {
            {
                IconButton(
                    onClick = { onQueryChange("") },
                    modifier = Modifier.semantics { contentDescription = clearLabel }
                ) {
                    Icon(imageVector = AppIcons.Close, contentDescription = null)
                }
            }
        } else null,
        singleLine = true,
        shape = RoundedCornerShape(28.dp),
        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
        keyboardActions = KeyboardActions(onSearch = {
            focusManager.clearFocus()
            keyboardController?.hide()
        }),
        modifier = modifier.fillMaxWidth()
    )
}

@Composable
fun OverrideSliders(
    prefix: String,
    speed: Float,
    pitch: Float,
    volume: Float,
    onSpeedChange: (Float) -> Unit,
    onPitchChange: (Float) -> Unit,
    onVolumeChange: (Float) -> Unit
) {
    FactorSlider("$prefix speed", speed, 0.5f..2.5f, step = 0.05f, defaultValue = 1f, onChange = onSpeedChange)
    FactorSlider("$prefix pitch", pitch, 0.5f..2f, step = 0.05f, defaultValue = 1f, onChange = onPitchChange)
    PercentSlider("$prefix volume", (volume * 100).roundToInt(), 25..200, step = 5, defaultPercent = 100) {
        onVolumeChange(it / 100f)
    }
}

fun formatFactor(factor: Float): String = "%.2fx".format(Locale.ROOT, factor)

fun formatOverrideFactors(speed: Float, pitch: Float, volume: Float): List<String> = listOfNotNull(
    if (speed != 1f) "${formatFactor(speed)} speed" else null,
    if (pitch != 1f) "${formatFactor(pitch)} pitch" else null,
    if (volume != 1f) "${(volume * 100).roundToInt()}% vol" else null
)

@Composable
fun FactorSlider(
    label: String,
    value: Float,
    range: ClosedFloatingPointRange<Float>,
    step: Float = 0.05f,
    defaultValue: Float = 1f,
    onChange: (Float) -> Unit
) {
    val clamped = value.coerceIn(range.start, range.endInclusive)
    val shown = formatFactor(clamped)
    fun snap(v: Float): Float {
        val stepped = ((v / step).roundToInt() * step).coerceIn(range.start, range.endInclusive)
        return (stepped * 1000f).roundToInt() / 1000f
    }
    var openExactDialog by rememberSaveable { mutableStateOf(false) }
    val stepCount = ((range.endInclusive - range.start) / step).roundToInt()
    StepSliderRow(
        label = label,
        shown = shown,
        value = clamped,
        range = range,
        steps = if (stepCount in 2..60) stepCount - 1 else 0,
        canDecrease = clamped > range.start + 0.001f,
        canIncrease = clamped < range.endInclusive - 0.001f,
        onDecrease = { onChange(snap(clamped - step)) },
        onIncrease = { onChange(snap(clamped + step)) },
        onSlide = { raw -> onChange(snap(raw)) },
        onEditExact = { openExactDialog = true },
        onReset = if (abs(clamped - defaultValue) > 0.004f) { { onChange(defaultValue) } } else null
    )
    if (openExactDialog) {
        val minPct = (range.start * 100f).roundToInt()
        val maxPct = (range.endInclusive * 100f).roundToInt()
        ExactNumberDialog(
            label = label,
            initialText = PercentageInput.formatPercent(clamped),
            hint = stringResource(
                R.string.slider_exact_factor_hint,
                minPct,
                maxPct,
                formatFactor(range.start),
                formatFactor(range.endInclusive)
            ),
            errorText = stringResource(
                R.string.slider_exact_factor_error,
                minPct,
                maxPct,
                formatFactor(range.start),
                formatFactor(range.endInclusive)
            ),
            parse = { raw -> PercentageInput.parseFactor(raw, range.start, range.endInclusive) },
            onApply = { parsed -> onChange(parsed); openExactDialog = false },
            onDismiss = { openExactDialog = false }
        )
    }
}

@Composable
fun PercentSlider(
    label: String,
    valuePercent: Int,
    range: IntRange = 25..200,
    step: Int = 5,
    defaultPercent: Int = 100,
    onChange: (Int) -> Unit
) {
    val clamped = valuePercent.coerceIn(range.first, range.last)
    var openExactDialog by rememberSaveable { mutableStateOf(false) }
    StepSliderRow(
        label = label,
        shown = "$clamped%",
        value = clamped.toFloat(),
        range = range.first.toFloat()..range.last.toFloat(),
        steps = ((range.last - range.first) / step - 1).coerceAtLeast(0),
        canDecrease = clamped > range.first,
        canIncrease = clamped < range.last,
        onDecrease = { onChange((clamped - step).coerceIn(range.first, range.last)) },
        onIncrease = { onChange((clamped + step).coerceIn(range.first, range.last)) },
        onSlide = { raw -> onChange(((raw / step).roundToInt() * step).coerceIn(range.first, range.last)) },
        onEditExact = { openExactDialog = true },
        onReset = if (clamped != defaultPercent) { { onChange(defaultPercent) } } else null
    )
    if (openExactDialog) {
        ExactNumberDialog(
            label = label,
            initialText = "$clamped%",
            hint = stringResource(R.string.slider_exact_percent_hint, range.first, range.last),
            errorText = stringResource(R.string.slider_exact_percent_error, range.first, range.last),
            parse = { raw -> PercentageInput.parsePercent(raw, range.first, range.last) },
            onApply = { parsed -> onChange(parsed); openExactDialog = false },
            onDismiss = { openExactDialog = false }
        )
    }
}

@Composable
fun IntSlider(
    label: String,
    value: Int,
    range: IntRange,
    unit: String,
    defaultValue: Int,
    onChange: (Int) -> Unit
) {
    val clamped = value.coerceIn(range.first, range.last)
    StepSliderRow(
        label = label,
        shown = "$clamped $unit",
        value = clamped.toFloat(),
        range = range.first.toFloat()..range.last.toFloat(),
        steps = (range.last - range.first - 1).coerceAtLeast(0),
        canDecrease = clamped > range.first,
        canIncrease = clamped < range.last,
        onDecrease = { onChange((clamped - 1).coerceIn(range.first, range.last)) },
        onIncrease = { onChange((clamped + 1).coerceIn(range.first, range.last)) },
        onSlide = { raw -> onChange(raw.roundToInt().coerceIn(range.first, range.last)) },
        onReset = if (clamped != defaultValue) { { onChange(defaultValue) } } else null
    )
}

@Composable
fun PauseSlider(label: String, valueMs: Int, maxMs: Int, onChange: (Int) -> Unit) {
    val clamped = valueMs.coerceIn(0, maxMs)
    val shown = if (clamped == 0) "none" else "${"%.2f".format(Locale.ROOT, clamped / 1000f)} seconds"
    StepSliderRow(
        label = label,
        shown = shown,
        value = clamped.toFloat(),
        range = 0f..maxMs.toFloat(),
        steps = (maxMs / 50 - 1).coerceAtLeast(0),
        canDecrease = clamped > 0,
        canIncrease = clamped < maxMs,
        onDecrease = { onChange((clamped - 50).coerceIn(0, maxMs)) },
        onIncrease = { onChange((clamped + 50).coerceIn(0, maxMs)) },
        onSlide = { raw -> onChange(((raw / 50).roundToInt() * 50).coerceIn(0, maxMs)) },
        onReset = null
    )
}

@Suppress("DEPRECATION")
@Composable
private fun StepSliderRow(
    label: String,
    shown: String,
    value: Float,
    range: ClosedFloatingPointRange<Float>,
    steps: Int,
    canDecrease: Boolean,
    canIncrease: Boolean,
    onDecrease: () -> Unit,
    onIncrease: () -> Unit,
    onSlide: (Float) -> Unit,
    onEditExact: (() -> Unit)? = null,
    onReset: (() -> Unit)?
) {
    val resetDescription = stringResource(R.string.slider_reset_description, label)
    val editDescription = stringResource(R.string.slider_edit_description, label)
    val decreaseDescription = stringResource(R.string.slider_decrease_description, label)
    val increaseDescription = stringResource(R.string.slider_increase_description, label)
    val sliderActions = buildList {
        if (canIncrease) add(CustomAccessibilityAction(increaseDescription) { onIncrease(); true })
        if (canDecrease) add(CustomAccessibilityAction(decreaseDescription) { onDecrease(); true })
        if (onEditExact != null) add(CustomAccessibilityAction(editDescription) { onEditExact(); true })
        if (onReset != null) add(CustomAccessibilityAction(resetDescription) { onReset(); true })
    }
    Column {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Row(
                Modifier.weight(1f).clearAndSetSemantics {},
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(label, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
                Spacer(Modifier.width(8.dp))
                Text(shown, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.primary)
            }
            if (onEditExact != null) {
                TextButton(
                    onClick = onEditExact,
                    modifier = Modifier.defaultMinSize(minHeight = 48.dp)
                        .semantics { contentDescription = editDescription }
                ) { Text(stringResource(R.string.slider_edit), modifier = Modifier.clearAndSetSemantics {}) }
            }
            if (onReset != null) {
                TextButton(
                    onClick = onReset,
                    modifier = Modifier.defaultMinSize(minHeight = 48.dp)
                        .semantics { contentDescription = resetDescription }
                ) { Text(stringResource(R.string.slider_reset), modifier = Modifier.clearAndSetSemantics {}) }
            }
        }
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            OutlinedButton(
                onClick = onDecrease,
                enabled = canDecrease,
                modifier = Modifier.defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                    .semantics { contentDescription = decreaseDescription }
            ) { Text("−", modifier = Modifier.clearAndSetSemantics {}) }
            Slider(
                value = value,
                onValueChange = onSlide,
                valueRange = range,
                steps = steps,
                modifier = Modifier.weight(1f).semantics {
                    contentDescription = label
                    stateDescription = shown
                    customActions = sliderActions
                }
            )
            OutlinedButton(
                onClick = onIncrease,
                enabled = canIncrease,
                modifier = Modifier.defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                    .semantics { contentDescription = increaseDescription }
            ) { Text("+", modifier = Modifier.clearAndSetSemantics {}) }
        }
    }
}

@Composable
private fun <T> ExactNumberDialog(
    label: String,
    initialText: String,
    hint: String,
    errorText: String,
    parse: (String) -> T?,
    onApply: (T) -> Unit,
    onDismiss: () -> Unit
) {
    var text by rememberSaveable(initialText) { mutableStateOf(initialText) }
    var submittedInvalid by rememberSaveable(initialText) { mutableStateOf(false) }
    val parsed = parse(text)
    val submit = {
        val value = parse(text)
        if (value != null) onApply(value) else submittedInvalid = true
    }
    AppAlertDialog(
        onDismissRequest = onDismiss,
        title = label,
        confirmButton = {
            TextButton(onClick = submit, enabled = parsed != null) {
                Text(stringResource(R.string.slider_apply))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.cancel))
            }
        }
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(hint, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            OutlinedTextField(
                value = text,
                onValueChange = { text = it; submittedInvalid = false },
                singleLine = true,
                isError = (submittedInvalid || text.isNotBlank()) && parsed == null,
                supportingText = if ((submittedInvalid || text.isNotBlank()) && parsed == null) {
                    { Text(errorText) }
                } else null,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal, imeAction = ImeAction.Done),
                keyboardActions = KeyboardActions(onDone = { submit() }),
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}

/** Friendly voice descriptions for known Google GenAI star voices, falling back cleanly for new IDs. */
fun describeVoice(id: String, gender: String): String {
    val hint = when (id.lowercase()) {
        "star02" -> "female, medium pitch"
        "star04" -> "male, medium-high pitch"
        "star05" -> "male, low pitch"
        "star08" -> "female, low pitch"
        "star11" -> "male, medium pitch"
        "star12" -> "female, medium-high pitch"
        "star13" -> "male, deep medium"
        "star16" -> "female, medium-low"
        else -> if (gender == "unknown" || gender.isBlank()) "" else gender
    }
    return if (hint.isEmpty()) id else "$id, $hint"
}
