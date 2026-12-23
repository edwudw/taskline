package com.taskline.app.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Alarm
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Repeat
import androidx.compose.material.icons.rounded.Snooze
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.StarBorder
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.taskline.app.model.RecurrenceRule
import com.taskline.app.model.RecurrenceType
import com.taskline.app.model.TaskItem
import com.taskline.app.model.TaskList
import com.taskline.app.ui.DateFormatters
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun TaskDetailSheet(
    task: TaskItem,
    lists: List<TaskList>,
    onDismiss: () -> Unit,
    onSave: (TaskItem) -> Unit,
    onDelete: (TaskItem) -> Unit,
    onSnooze: (Long, Long) -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    var title by remember(task.id) { mutableStateOf(task.title) }
    var notes by remember(task.id) { mutableStateOf(task.notes) }
    var listId by remember(task.id) { mutableStateOf(task.listId) }
    var isStarred by remember(task.id) { mutableStateOf(task.isStarred) }
    var dueAtMillis by remember(task.id) { mutableStateOf(task.dueAtMillis) }
    var hasExplicitTime by remember(task.id) { mutableStateOf(task.hasExplicitTime) }
    var recurrence by remember(task.id) { mutableStateOf(task.recurrence) }

    var showDatePicker by remember { mutableStateOf(false) }
    var pendingDate by remember { mutableStateOf<LocalDate?>(null) }
    var showTimePicker by remember { mutableStateOf(false) }

    val zoneId = ZoneId.systemDefault()
    val currentDueDateTime = dueAtMillis?.let {
        LocalDateTime.ofInstant(Instant.ofEpochMilli(it), zoneId)
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 24.dp)
                .navigationBarsPadding()
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = "Edit reminder",
                    style = MaterialTheme.typography.titleMedium,
                    modifier = Modifier.weight(1f)
                )
                IconButton(onClick = { isStarred = !isStarred }) {
                    Icon(
                        imageVector = if (isStarred) Icons.Rounded.Star else Icons.Rounded.StarBorder,
                        contentDescription = "Star",
                        tint = if (isStarred) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                IconButton(onClick = { onDelete(task); onDismiss() }) {
                    Icon(
                        imageVector = Icons.Rounded.DeleteOutline,
                        contentDescription = "Delete",
                        tint = MaterialTheme.colorScheme.error
                    )
                }
            }

            Spacer(Modifier.height(8.dp))

            OutlinedTextField(
                value = title,
                onValueChange = { title = it },
                label = { Text("Task") },
                singleLine = false,
                maxLines = 3,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth()
            )

            Spacer(Modifier.height(12.dp))

            OutlinedTextField(
                value = notes,
                onValueChange = { notes = it },
                label = { Text("Notes") },
                singleLine = false,
                minLines = 2,
                maxLines = 4,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth()
            )

            Spacer(Modifier.height(16.dp))

            // Reminder Date & Time section
            Text(
                text = "Reminder",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(Modifier.height(8.dp))

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                AssistChip(
                    onClick = { showDatePicker = true },
                    label = {
                        Text(
                            text = if (dueAtMillis != null) {
                                DateFormatters.formatDue(dueAtMillis!!, hasExplicitTime)
                            } else {
                                "Add date & time"
                            }
                        )
                    },
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Rounded.Alarm,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                )

                if (dueAtMillis != null) {
                    IconButton(
                        onClick = {
                            dueAtMillis = null
                            recurrence = RecurrenceRule()
                        },
                        modifier = Modifier.size(32.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = "Clear reminder",
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }

            // Quick snooze row for active tasks
            if (!task.isCompleted) {
                Spacer(Modifier.height(6.dp))
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    listOf(
                        "In 15m" to 15L,
                        "In 1h" to 60L,
                        "In 3h" to 180L
                    ).forEach { (label, mins) ->
                        AssistChip(
                            onClick = {
                                onSnooze(task.id, mins)
                                onDismiss()
                            },
                            label = { Text(label) },
                            leadingIcon = {
                                Icon(
                                    imageVector = Icons.Rounded.Snooze,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        )
                    }
                }
            }

            Spacer(Modifier.height(14.dp))

            // Recurrence selector
            Text(
                text = "Repeat",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(Modifier.height(6.dp))

            val recurrenceOptions = listOf(
                RecurrenceRule(RecurrenceType.NONE) to "None",
                RecurrenceRule(RecurrenceType.DAILY) to "Daily",
                RecurrenceRule(RecurrenceType.WEEKDAYS) to "Weekdays",
                RecurrenceRule(RecurrenceType.WEEKLY) to "Weekly",
                RecurrenceRule(RecurrenceType.MONTHLY) to "Monthly"
            )
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                recurrenceOptions.forEach { (rule, label) ->
                    val selected = recurrence.type == rule.type && (rule.type == RecurrenceType.NONE || recurrence.interval == 1)
                    FilterChip(
                        selected = selected,
                        onClick = {
                            recurrence = rule
                            if (rule.isRecurring && dueAtMillis == null) {
                                dueAtMillis = LocalDateTime.now().plusHours(1).withMinute(0).withSecond(0)
                                    .atZone(zoneId).toInstant().toEpochMilli()
                            }
                        },
                        label = { Text(label) },
                        leadingIcon = if (selected && rule.isRecurring) {
                            {
                                Icon(
                                    imageVector = Icons.Rounded.Repeat,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        } else null
                    )
                }
            }

            if (lists.size > 1) {
                Spacer(Modifier.height(14.dp))
                Text(
                    text = "List",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(6.dp))
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    lists.forEach { list ->
                        FilterChip(
                            selected = listId == list.id,
                            onClick = { listId = list.id },
                            label = { Text(list.name) }
                        )
                    }
                }
            }

            Spacer(Modifier.height(18.dp))
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            Spacer(Modifier.height(14.dp))

            Row(
                horizontalArrangement = Arrangement.End,
                modifier = Modifier.fillMaxWidth()
            ) {
                TextButton(onClick = onDismiss) {
                    Text("Cancel")
                }
                Spacer(Modifier.width(8.dp))
                Button(
                    enabled = title.isNotBlank(),
                    onClick = {
                        onSave(
                            task.copy(
                                title = title.trim(),
                                notes = notes.trim(),
                                listId = listId,
                                dueAtMillis = dueAtMillis,
                                hasExplicitTime = hasExplicitTime,
                                recurrence = recurrence,
                                isStarred = isStarred
                            )
                        )
                    }
                ) {
                    Text("Save")
                }
            }
        }
    }

    if (showDatePicker) {
        TaskDatePickerDialog(
            initialDate = currentDueDateTime?.toLocalDate() ?: LocalDate.now(),
            onDismiss = { showDatePicker = false },
            onDateSelected = { pickedDate ->
                pendingDate = pickedDate
                showDatePicker = false
                showTimePicker = true
            }
        )
    }

    if (showTimePicker) {
        TaskTimePickerDialog(
            initialTime = currentDueDateTime?.toLocalTime() ?: LocalTime.of(9, 0),
            onDismiss = { showTimePicker = false },
            onTimeSelected = { pickedTime ->
                val date = pendingDate ?: currentDueDateTime?.toLocalDate() ?: LocalDate.now()
                dueAtMillis = LocalDateTime.of(date, pickedTime).atZone(zoneId).toInstant().toEpochMilli()
                hasExplicitTime = true
                showTimePicker = false
            }
        )
    }
}
