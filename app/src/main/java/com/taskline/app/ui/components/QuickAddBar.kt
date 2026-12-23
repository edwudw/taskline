package com.taskline.app.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Notes
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Alarm
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Event
import androidx.compose.material.icons.rounded.Repeat
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.StarBorder
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.OffsetMapping
import androidx.compose.ui.text.input.TransformedText
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.taskline.app.model.RecurrenceRule
import com.taskline.app.parser.NaturalDateParser
import com.taskline.app.ui.DateFormatters
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun QuickAddBar(
    externalPrefill: String?,
    onPrefillConsumed: () -> Unit,
    onAddTask: (
        title: String,
        notes: String,
        dueAtMillis: Long?,
        hasExplicitTime: Boolean,
        recurrence: RecurrenceRule,
        isStarred: Boolean
    ) -> Unit,
    modifier: Modifier = Modifier
) {
    var rawText by remember { mutableStateOf("") }
    var notesText by remember { mutableStateOf("") }
    var showNotes by remember { mutableStateOf(false) }
    var isStarred by remember { mutableStateOf(false) }
    var ignoreParsedDate by remember { mutableStateOf(false) }
    var manualDateTime by remember { mutableStateOf<LocalDateTime?>(null) }

    var showDatePicker by remember { mutableStateOf(false) }
    var pendingPickedDate by remember { mutableStateOf<LocalDate?>(null) }
    var showTimePicker by remember { mutableStateOf(false) }

    val focusRequester = remember { FocusRequester() }

    LaunchedEffect(externalPrefill) {
        if (!externalPrefill.isNullOrBlank()) {
            rawText = externalPrefill
            ignoreParsedDate = false
            manualDateTime = null
            onPrefillConsumed()
            try {
                focusRequester.requestFocus()
            } catch (_: Exception) {
            }
        }
    }

    val parsed = remember(rawText) {
        NaturalDateParser.parse(rawText, now = LocalDateTime.now())
    }

    // Reset ignore flag when user clears input
    LaunchedEffect(rawText) {
        if (rawText.isBlank()) {
            ignoreParsedDate = false
            manualDateTime = null
            showNotes = false
            notesText = ""
            isStarred = false
        }
    }

    val effectiveDueDateTime: LocalDateTime? = when {
        manualDateTime != null -> manualDateTime
        ignoreParsedDate -> null
        else -> parsed.dueDateTime
    }

    val effectiveRecurrence: RecurrenceRule =
        if (ignoreParsedDate) RecurrenceRule() else parsed.recurrence

    val effectiveTitle: String = when {
        ignoreParsedDate || (manualDateTime != null && parsed.matchedRanges.isEmpty()) -> rawText.trim()
        parsed.cleanTitle.isNotBlank() -> parsed.cleanTitle
        else -> rawText.trim()
    }

    val highlightRanges = if (ignoreParsedDate || manualDateTime != null) {
        emptyList()
    } else {
        parsed.matchedRanges
    }

    val highlightTextColor = MaterialTheme.colorScheme.primary
    val highlightBgColor = MaterialTheme.colorScheme.secondaryContainer

    val visualTransformation = remember(highlightRanges, highlightTextColor, highlightBgColor) {
        DateHighlightVisualTransformation(
            ranges = highlightRanges,
            textColor = highlightTextColor,
            backgroundColor = highlightBgColor
        )
    }

    fun submit() {
        val finalTitle = effectiveTitle.trim()
        if (finalTitle.isEmpty()) return
        val dueMillis = effectiveDueDateTime
            ?.atZone(ZoneId.systemDefault())
            ?.toInstant()
            ?.toEpochMilli()
        val explicitTime = manualDateTime != null || parsed.hasExplicitTime
        onAddTask(
            finalTitle,
            notesText.trim(),
            dueMillis,
            explicitTime,
            effectiveRecurrence,
            isStarred
        )
        rawText = ""
        notesText = ""
        showNotes = false
        isStarred = false
        ignoreParsedDate = false
        manualDateTime = null
    }

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .imePadding()
            .navigationBarsPadding(),
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 3.dp,
        shadowElevation = 8.dp,
        shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 12.dp)
        ) {
            // Live smart-parse preview strip
            AnimatedVisibility(
                visible = rawText.isNotBlank() && (effectiveDueDateTime != null || effectiveRecurrence.isRecurring),
                enter = expandVertically() + fadeIn(),
                exit = shrinkVertically() + fadeOut()
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 8.dp)
                ) {
                    if (effectiveTitle.isNotBlank() && effectiveTitle.lowercase() != rawText.trim().lowercase()) {
                        Text(
                            text = "Task: $effectiveTitle",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.padding(start = 4.dp, bottom = 6.dp)
                        )
                    }
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        if (effectiveDueDateTime != null) {
                            Surface(
                                shape = RoundedCornerShape(50),
                                color = MaterialTheme.colorScheme.secondaryContainer,
                                modifier = Modifier.clickable { showDatePicker = true }
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.padding(start = 10.dp, end = 6.dp, top = 5.dp, bottom = 5.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Alarm,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Spacer(Modifier.width(6.dp))
                                    Text(
                                        text = DateFormatters.formatDueDateTime(
                                            effectiveDueDateTime,
                                            hasExplicitTime = manualDateTime != null || parsed.hasExplicitTime
                                        ),
                                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Medium),
                                        color = MaterialTheme.colorScheme.onSecondaryContainer
                                    )
                                    Spacer(Modifier.width(4.dp))
                                    Icon(
                                        imageVector = Icons.Rounded.Close,
                                        contentDescription = "Clear detected reminder",
                                        tint = MaterialTheme.colorScheme.onSecondaryContainer,
                                        modifier = Modifier
                                            .size(18.dp)
                                            .clip(CircleShape)
                                            .clickable {
                                                manualDateTime = null
                                                ignoreParsedDate = true
                                            }
                                            .padding(2.dp)
                                    )
                                }
                            }
                        }

                        if (effectiveRecurrence.isRecurring) {
                            Surface(
                                shape = RoundedCornerShape(50),
                                color = MaterialTheme.colorScheme.surfaceVariant
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Repeat,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.size(15.dp)
                                    )
                                    Spacer(Modifier.width(5.dp))
                                    Text(
                                        text = effectiveRecurrence.displayLabel(),
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Main single-line input pill
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(28.dp))
                    .background(MaterialTheme.colorScheme.surfaceVariant)
                    .padding(start = 16.dp, end = 6.dp, top = 6.dp, bottom = 6.dp)
            ) {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .padding(vertical = 8.dp),
                    contentAlignment = Alignment.CenterStart
                ) {
                    if (rawText.isEmpty()) {
                        Text(
                            text = "Add reminder (e.g. buy gift tomorrow 7am)",
                            style = MaterialTheme.typography.bodyLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    BasicTextField(
                        value = rawText,
                        onValueChange = {
                            rawText = it
                            if (ignoreParsedDate && it.isEmpty()) ignoreParsedDate = false
                        },
                        singleLine = true,
                        textStyle = TextStyle(
                            color = MaterialTheme.colorScheme.onSurface,
                            fontSize = MaterialTheme.typography.bodyLarge.fontSize,
                            lineHeight = MaterialTheme.typography.bodyLarge.lineHeight
                        ),
                        cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                        visualTransformation = visualTransformation,
                        keyboardOptions = KeyboardOptions(
                            capitalization = KeyboardCapitalization.Sentences,
                            imeAction = ImeAction.Done
                        ),
                        keyboardActions = KeyboardActions(onDone = { submit() }),
                        modifier = Modifier
                            .fillMaxWidth()
                            .focusRequester(focusRequester)
                    )
                }

                Spacer(Modifier.width(6.dp))

                val canSubmit = effectiveTitle.isNotBlank()
                Surface(
                    onClick = { submit() },
                    enabled = canSubmit,
                    shape = CircleShape,
                    color = if (canSubmit) {
                        MaterialTheme.colorScheme.primary
                    } else {
                        MaterialTheme.colorScheme.outline.copy(alpha = 0.35f)
                    },
                    modifier = Modifier.size(40.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = if (canSubmit) Icons.Rounded.ArrowUpward else Icons.Rounded.Add,
                            contentDescription = "Add task",
                            tint = if (canSubmit) {
                                MaterialTheme.colorScheme.onPrimary
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            },
                            modifier = Modifier.size(22.dp)
                        )
                    }
                }
            }

            // Expandable quick options row when typing
            AnimatedVisibility(
                visible = rawText.isNotBlank(),
                enter = expandVertically() + fadeIn(),
                exit = shrinkVertically() + fadeOut()
            ) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    AnimatedVisibility(visible = showNotes) {
                        BasicTextField(
                            value = notesText,
                            onValueChange = { notesText = it },
                            textStyle = TextStyle(
                                color = MaterialTheme.colorScheme.onSurface,
                                fontSize = MaterialTheme.typography.bodyMedium.fontSize
                            ),
                            cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                            decorationBox = { inner ->
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(top = 8.dp, start = 8.dp, end = 8.dp)
                                        .clip(RoundedCornerShape(12.dp))
                                        .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f))
                                        .padding(horizontal = 12.dp, vertical = 10.dp)
                                ) {
                                    if (notesText.isEmpty()) {
                                        Text(
                                            text = "Add details / notes...",
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    inner()
                                }
                            }
                        )
                    }

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 4.dp)
                    ) {
                        IconButton(
                            onClick = { showDatePicker = true },
                            modifier = Modifier.size(36.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Event,
                                contentDescription = "Pick date and time",
                                tint = if (effectiveDueDateTime != null) {
                                    MaterialTheme.colorScheme.primary
                                } else {
                                    MaterialTheme.colorScheme.onSurfaceVariant
                                },
                                modifier = Modifier.size(20.dp)
                            )
                        }
                        IconButton(
                            onClick = { showNotes = !showNotes },
                            modifier = Modifier.size(36.dp)
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.Notes,
                                contentDescription = "Add notes",
                                tint = if (showNotes || notesText.isNotBlank()) {
                                    MaterialTheme.colorScheme.primary
                                } else {
                                    MaterialTheme.colorScheme.onSurfaceVariant
                                },
                                modifier = Modifier.size(20.dp)
                            )
                        }
                        IconButton(
                            onClick = { isStarred = !isStarred },
                            modifier = Modifier.size(36.dp)
                        ) {
                            Icon(
                                imageVector = if (isStarred) Icons.Rounded.Star else Icons.Rounded.StarBorder,
                                contentDescription = "Star task",
                                tint = if (isStarred) {
                                    MaterialTheme.colorScheme.primary
                                } else {
                                    MaterialTheme.colorScheme.onSurfaceVariant
                                },
                                modifier = Modifier.size(20.dp)
                            )
                        }
                        Spacer(Modifier.weight(1f))
                        if (ignoreParsedDate && parsed.dueDateTime != null) {
                            Text(
                                text = "Use detected time",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.primary,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(8.dp))
                                    .clickable { ignoreParsedDate = false }
                                    .padding(horizontal = 8.dp, vertical = 4.dp)
                            )
                        }
                    }
                }
            }
        }
    }

    if (showDatePicker) {
        TaskDatePickerDialog(
            initialDate = effectiveDueDateTime?.toLocalDate() ?: LocalDate.now(),
            onDismiss = { showDatePicker = false },
            onDateSelected = { pickedDate ->
                pendingPickedDate = pickedDate
                showDatePicker = false
                showTimePicker = true
            }
        )
    }

    if (showTimePicker) {
        val baseTime = effectiveDueDateTime?.toLocalTime() ?: LocalTime.of(9, 0)
        TaskTimePickerDialog(
            initialTime = baseTime,
            onDismiss = { showTimePicker = false },
            onTimeSelected = { pickedTime ->
                val date = pendingPickedDate ?: effectiveDueDateTime?.toLocalDate() ?: LocalDate.now()
                manualDateTime = LocalDateTime.of(date, pickedTime)
                ignoreParsedDate = false
                showTimePicker = false
            }
        )
    }
}

private class DateHighlightVisualTransformation(
    private val ranges: List<IntRange>,
    private val textColor: Color,
    private val backgroundColor: Color
) : VisualTransformation {
    override fun filter(text: AnnotatedString): TransformedText {
        if (ranges.isEmpty() || text.isEmpty()) {
            return TransformedText(text, OffsetMapping.Identity)
        }
        val annotated = buildAnnotatedString {
            append(text.text)
            for (range in ranges) {
                val start = range.first.coerceIn(0, text.length)
                val end = (range.last + 1).coerceIn(start, text.length)
                if (end > start) {
                    addStyle(
                        style = SpanStyle(
                            color = textColor,
                            background = backgroundColor,
                            fontWeight = FontWeight.Medium
                        ),
                        start = start,
                        end = end
                    )
                }
            }
        }
        return TransformedText(annotated, OffsetMapping.Identity)
    }
}
