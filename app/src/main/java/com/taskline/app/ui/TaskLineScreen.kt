package com.taskline.app.ui

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CheckCircleOutline
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.ScrollableTabRow
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRowDefaults
import androidx.compose.material3.TabRowDefaults.tabIndicatorOffset
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.taskline.app.model.TaskItem
import com.taskline.app.notifications.ReminderScheduler
import com.taskline.app.ui.components.QuickAddBar
import com.taskline.app.ui.components.TaskDetailSheet
import com.taskline.app.ui.components.TaskRow
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun TaskLineScreen(
    viewModel: TaskViewModel
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }

    val lists by viewModel.lists.collectAsState()
    val allTasks by viewModel.tasks.collectAsState()
    val selectedTab by viewModel.selectedTab.collectAsState()
    val searchQuery by viewModel.searchQuery.collectAsState()
    val isSearchActive by viewModel.isSearchActive.collectAsState()
    val editingTask by viewModel.editingTask.collectAsState()

    var completedExpanded by remember { mutableStateOf(false) }
    var showOverflowMenu by remember { mutableStateOf(false) }
    var showNewListDialog by remember { mutableStateOf(false) }
    var showRenameListDialog by remember { mutableStateOf(false) }
    var prefillText by remember { mutableStateOf<String?>(null) }

    // Permissions check (POST_NOTIFICATIONS on API 33+, Exact Alarms on API 31+)
    var hasNotificationPermission by remember {
        mutableStateOf(
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                ContextCompat.checkSelfPermission(
                    context,
                    Manifest.permission.POST_NOTIFICATIONS
                ) == PackageManager.PERMISSION_GRANTED
            } else {
                true
            }
        )
    }
    var canScheduleExact by remember {
        mutableStateOf(ReminderScheduler(context).canScheduleExactAlarms())
    }
    var exactBannerDismissed by remember { mutableStateOf(false) }

    val notifPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        hasNotificationPermission = granted
    }

    // Re-check permissions when returning from Android Settings
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    hasNotificationPermission = ContextCompat.checkSelfPermission(
                        context,
                        Manifest.permission.POST_NOTIFICATIONS
                    ) == PackageManager.PERMISSION_GRANTED
                }
                canScheduleExact = ReminderScheduler(context).canScheduleExactAlarms()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    // Automatically request POST_NOTIFICATIONS once on first launch on Android 13+
    LaunchedEffect(Unit) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && !hasNotificationPermission) {
            notifPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }

    // Filter tasks for current tab + search query
    val filteredTasks = remember(allTasks, selectedTab, searchQuery) {
        val tabFiltered = when (val tab = selectedTab) {
            SelectedTab.Starred -> allTasks.filter { it.isStarred }
            is SelectedTab.ListTab -> allTasks.filter { it.listId == tab.listId }
        }
        val q = searchQuery.trim()
        if (q.isEmpty()) {
            tabFiltered
        } else {
            tabFiltered.filter {
                it.title.contains(q, ignoreCase = true) || it.notes.contains(q, ignoreCase = true)
            }
        }
    }

    val activeTasks = remember(filteredTasks) { filteredTasks.filter { !it.isCompleted } }
    val completedTasks = remember(filteredTasks) {
        filteredTasks.filter { it.isCompleted }.sortedByDescending { it.completedAtMillis ?: 0L }
    }

    val groupedActive = remember(activeTasks) {
        val nowMillis = System.currentTimeMillis()
        val bySection = activeTasks.groupBy { DateFormatters.sectionFor(it.dueAtMillis, nowMillis) }
        DueSection.entries.mapNotNull { section ->
            val items = bySection[section]
            if (items.isNullOrEmpty()) null else section to items
        }
    }

    val currentList = remember(lists, selectedTab) {
        val id = (selectedTab as? SelectedTab.ListTab)?.listId
        lists.firstOrNull { it.id == id }
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            Column(modifier = Modifier.background(MaterialTheme.colorScheme.surface)) {
                TopAppBar(
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = MaterialTheme.colorScheme.surface,
                        titleContentColor = MaterialTheme.colorScheme.onSurface
                    ),
                    title = {
                        if (isSearchActive) {
                            OutlinedTextField(
                                value = searchQuery,
                                onValueChange = viewModel::updateSearchQuery,
                                placeholder = { Text("Search reminders...") },
                                singleLine = true,
                                shape = RoundedCornerShape(24.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(end = 8.dp)
                            )
                        } else {
                            Text(
                                text = "TaskLine",
                                style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.SemiBold)
                            )
                        }
                    },
                    actions = {
                        IconButton(onClick = { viewModel.setSearchActive(!isSearchActive) }) {
                            Icon(
                                imageVector = if (isSearchActive) Icons.Rounded.Close else Icons.Rounded.Search,
                                contentDescription = if (isSearchActive) "Close search" else "Search"
                            )
                        }
                        Box {
                            IconButton(onClick = { showOverflowMenu = true }) {
                                Icon(
                                    imageVector = Icons.Rounded.MoreVert,
                                    contentDescription = "More options"
                                )
                            }
                            DropdownMenu(
                                expanded = showOverflowMenu,
                                onDismissRequest = { showOverflowMenu = false }
                            ) {
                                DropdownMenuItem(
                                    text = { Text("New list") },
                                    onClick = {
                                        showOverflowMenu = false
                                        showNewListDialog = true
                                    }
                                )
                                if (currentList != null) {
                                    DropdownMenuItem(
                                        text = { Text("Rename list") },
                                        onClick = {
                                            showOverflowMenu = false
                                            showRenameListDialog = true
                                        }
                                    )
                                    if (lists.size > 1) {
                                        DropdownMenuItem(
                                            text = { Text("Delete list") },
                                            onClick = {
                                                showOverflowMenu = false
                                                viewModel.deleteCurrentList()
                                            }
                                        )
                                    }
                                }
                                if (completedTasks.isNotEmpty()) {
                                    DropdownMenuItem(
                                        text = { Text("Delete all completed") },
                                        onClick = {
                                            showOverflowMenu = false
                                            viewModel.clearCompletedInCurrentTab()
                                        }
                                    )
                                }
                                DropdownMenuItem(
                                    text = { Text("Notification settings") },
                                    onClick = {
                                        showOverflowMenu = false
                                        val intent = Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).apply {
                                            putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
                                        }
                                        context.startActivity(intent)
                                    }
                                )
                            }
                        }
                    }
                )

                // Google Tasks-style horizontal list tabs: [★] [My Tasks] [...] [+ New list]
                val selectedTabIndex = when (val tab = selectedTab) {
                    SelectedTab.Starred -> 0
                    is SelectedTab.ListTab -> {
                        val idx = lists.indexOfFirst { it.id == tab.listId }
                        if (idx >= 0) idx + 1 else 1
                    }
                }.coerceIn(0, lists.size)

                ScrollableTabRow(
                    selectedTabIndex = selectedTabIndex,
                    edgePadding = 12.dp,
                    containerColor = MaterialTheme.colorScheme.surface,
                    contentColor = MaterialTheme.colorScheme.primary,
                    divider = { HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant) },
                    indicator = { tabPositions ->
                        if (selectedTabIndex < tabPositions.size) {
                            TabRowDefaults.PrimaryIndicator(
                                modifier = Modifier.tabIndicatorOffset(tabPositions[selectedTabIndex]),
                                height = 3.dp,
                                shape = RoundedCornerShape(topStart = 3.dp, topEnd = 3.dp)
                            )
                        }
                    }
                ) {
                    Tab(
                        selected = selectedTab is SelectedTab.Starred,
                        onClick = { viewModel.selectTab(SelectedTab.Starred) },
                        icon = {
                            Icon(
                                imageVector = Icons.Rounded.Star,
                                contentDescription = "Starred",
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    )

                    lists.forEach { list ->
                        val isSelected = selectedTab is SelectedTab.ListTab &&
                            (selectedTab as SelectedTab.ListTab).listId == list.id
                        Tab(
                            selected = isSelected,
                            onClick = { viewModel.selectTab(SelectedTab.ListTab(list.id)) },
                            text = {
                                Text(
                                    text = list.name,
                                    fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium
                                )
                            }
                        )
                    }

                    Tab(
                        selected = false,
                        onClick = { showNewListDialog = true },
                        text = {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    imageVector = Icons.Rounded.Add,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(Modifier.width(4.dp))
                                Text("New list")
                            }
                        },
                        unselectedContentColor = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        },
        bottomBar = {
            QuickAddBar(
                externalPrefill = prefillText,
                onPrefillConsumed = { prefillText = null },
                onAddTask = { title, notes, dueMillis, explicitTime, recurrence, starred ->
                    val added = viewModel.addTask(
                        title = title,
                        notes = notes,
                        dueAtMillis = dueMillis,
                        hasExplicitTime = explicitTime,
                        recurrence = recurrence,
                        isStarred = starred
                    )
                    if (added != null && added.dueAtMillis != null) {
                        scope.launch {
                            snackbarHostState.currentSnackbarData?.dismiss()
                            snackbarHostState.showSnackbar(
                                message = "Reminder set for ${DateFormatters.formatDue(added.dueAtMillis, added.hasExplicitTime)}",
                                duration = SnackbarDuration.Short
                            )
                        }
                    }
                }
            )
        }
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Notification permission banner if denied on Android 13+
            if (!hasNotificationPermission && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                item(key = "notif_banner") {
                    PermissionBanner(
                        title = "Enable notifications",
                        subtitle = "Allow notifications so TaskLine can alert you when reminders are due.",
                        actionLabel = "Allow",
                        onAction = { notifPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS) }
                    )
                }
            } else if (!canScheduleExact && !exactBannerDismissed && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                item(key = "exact_alarm_banner") {
                    PermissionBanner(
                        title = "Allow exact reminder times",
                        subtitle = "Grant exact alarms so reminders fire right on the minute.",
                        actionLabel = "Settings",
                        onDismiss = { exactBannerDismissed = true },
                        onAction = {
                            val intent = Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM).apply {
                                data = Uri.parse("package:${context.packageName}")
                            }
                            try {
                                context.startActivity(intent)
                            } catch (_: Exception) {
                            }
                        }
                    )
                }
            }

            if (activeTasks.isEmpty() && completedTasks.isEmpty()) {
                item(key = "empty_state") {
                    EmptyTasksView(
                        isStarredTab = selectedTab is SelectedTab.Starred,
                        isSearching = searchQuery.isNotBlank(),
                        onExampleClick = { example -> prefillText = example }
                    )
                }
            } else {
                // Active tasks grouped by section in Google Tasks-style elevated cards
                groupedActive.forEach { (section, sectionTasks) ->
                    item(key = "card_${section.name}") {
                        Surface(
                            shape = RoundedCornerShape(18.dp),
                            color = MaterialTheme.colorScheme.surface,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.fillMaxWidth()) {
                                val headerColor = when (section) {
                                    DueSection.OVERDUE -> MaterialTheme.colorScheme.error
                                    DueSection.TODAY -> MaterialTheme.colorScheme.primary
                                    else -> MaterialTheme.colorScheme.onSurfaceVariant
                                }
                                Text(
                                    text = section.label,
                                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                                    color = headerColor,
                                    modifier = Modifier.padding(start = 16.dp, top = 12.dp, bottom = 4.dp)
                                )
                                sectionTasks.forEachIndexed { idx, task ->
                                    TaskRow(
                                        task = task,
                                        onToggleComplete = {
                                            val nextMillis = viewModel.toggleComplete(task.id)
                                            scope.launch {
                                                snackbarHostState.currentSnackbarData?.dismiss()
                                                if (nextMillis != null) {
                                                    snackbarHostState.showSnackbar(
                                                        message = "Completed · Next: ${DateFormatters.formatDue(nextMillis, task.hasExplicitTime)}",
                                                        duration = SnackbarDuration.Short
                                                    )
                                                } else {
                                                    val res = snackbarHostState.showSnackbar(
                                                        message = "Task completed",
                                                        actionLabel = "Undo",
                                                        duration = SnackbarDuration.Short
                                                    )
                                                    if (res == SnackbarResult.ActionPerformed) {
                                                        viewModel.toggleComplete(task.id)
                                                    }
                                                }
                                            }
                                        },
                                        onToggleStar = { viewModel.toggleStar(task.id) },
                                        onClick = { viewModel.openEditor(task) },
                                        onDelete = {
                                            viewModel.deleteTask(task.id)
                                            scope.launch {
                                                snackbarHostState.currentSnackbarData?.dismiss()
                                                val res = snackbarHostState.showSnackbar(
                                                    message = "Reminder deleted",
                                                    actionLabel = "Undo",
                                                    duration = SnackbarDuration.Short
                                                )
                                                if (res == SnackbarResult.ActionPerformed) {
                                                    viewModel.restoreTask(task)
                                                }
                                            }
                                        }
                                    )
                                    if (idx < sectionTasks.lastIndex) {
                                        HorizontalDivider(
                                            color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f),
                                            modifier = Modifier.padding(start = 54.dp, end = 16.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                // Collapsible Completed section
                if (completedTasks.isNotEmpty()) {
                    item(key = "completed_card") {
                        Surface(
                            shape = RoundedCornerShape(18.dp),
                            color = MaterialTheme.colorScheme.surface,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.fillMaxWidth()) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable { completedExpanded = !completedExpanded }
                                        .padding(horizontal = 16.dp, vertical = 14.dp)
                                ) {
                                    Text(
                                        text = "Completed (${completedTasks.size})",
                                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Medium),
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.weight(1f)
                                    )
                                    Icon(
                                        imageVector = if (completedExpanded) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                                        contentDescription = if (completedExpanded) "Collapse completed" else "Expand completed",
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }

                                AnimatedVisibility(visible = completedExpanded) {
                                    Column(modifier = Modifier.fillMaxWidth()) {
                                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                                        completedTasks.forEachIndexed { idx, task ->
                                            TaskRow(
                                                task = task,
                                                onToggleComplete = { viewModel.toggleComplete(task.id) },
                                                onToggleStar = { viewModel.toggleStar(task.id) },
                                                onClick = { viewModel.openEditor(task) },
                                                onDelete = {
                                                    viewModel.deleteTask(task.id)
                                                    scope.launch {
                                                        snackbarHostState.currentSnackbarData?.dismiss()
                                                        val res = snackbarHostState.showSnackbar(
                                                            message = "Deleted",
                                                            actionLabel = "Undo",
                                                            duration = SnackbarDuration.Short
                                                        )
                                                        if (res == SnackbarResult.ActionPerformed) {
                                                            viewModel.restoreTask(task)
                                                        }
                                                    }
                                                }
                                            )
                                            if (idx < completedTasks.lastIndex) {
                                                HorizontalDivider(
                                                    color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f),
                                                    modifier = Modifier.padding(start = 54.dp, end = 16.dp)
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            item { Spacer(Modifier.height(16.dp)) }
        }
    }

    // Edit task modal bottom sheet
    editingTask?.let { task ->
        TaskDetailSheet(
            task = task,
            lists = lists,
            onDismiss = viewModel::closeEditor,
            onSave = viewModel::saveEditedTask,
            onDelete = { deleted ->
                viewModel.deleteTask(deleted.id)
                scope.launch {
                    snackbarHostState.currentSnackbarData?.dismiss()
                    val res = snackbarHostState.showSnackbar(
                        message = "Reminder deleted",
                        actionLabel = "Undo",
                        duration = SnackbarDuration.Short
                    )
                    if (res == SnackbarResult.ActionPerformed) {
                        viewModel.restoreTask(deleted)
                    }
                }
            },
            onSnooze = { id, mins ->
                val snoozed = viewModel.snoozeTask(id, mins)
                if (snoozed?.dueAtMillis != null) {
                    scope.launch {
                        snackbarHostState.currentSnackbarData?.dismiss()
                        snackbarHostState.showSnackbar(
                            message = "Snoozed to ${DateFormatters.formatDue(snoozed.dueAtMillis, true)}",
                            duration = SnackbarDuration.Short
                        )
                    }
                }
            }
        )
    }

    if (showNewListDialog) {
        ListNameDialog(
            title = "Create new list",
            initialName = "",
            confirmLabel = "Create",
            onDismiss = { showNewListDialog = false },
            onConfirm = { name ->
                viewModel.createList(name)
                showNewListDialog = false
            }
        )
    }

    if (showRenameListDialog && currentList != null) {
        ListNameDialog(
            title = "Rename list",
            initialName = currentList.name,
            confirmLabel = "Save",
            onDismiss = { showRenameListDialog = false },
            onConfirm = { name ->
                viewModel.renameCurrentList(name)
                showRenameListDialog = false
            }
        )
    }
}

@Composable
private fun PermissionBanner(
    title: String,
    subtitle: String,
    actionLabel: String,
    onAction: () -> Unit,
    onDismiss: (() -> Unit)? = null
) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.secondaryContainer,
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp)
        ) {
            Icon(
                imageVector = Icons.Rounded.NotificationsActive,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(22.dp)
            )
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                    color = MaterialTheme.colorScheme.onSecondaryContainer
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSecondaryContainer.copy(alpha = 0.85f)
                )
            }
            TextButton(onClick = onAction) {
                Text(actionLabel)
            }
            if (onDismiss != null) {
                IconButton(onClick = onDismiss, modifier = Modifier.size(28.dp)) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = "Dismiss",
                        modifier = Modifier.size(16.dp)
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun EmptyTasksView(
    isStarredTab: Boolean,
    isSearching: Boolean,
    onExampleClick: (String) -> Unit
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp, vertical = 36.dp)
    ) {
        Icon(
            imageVector = if (isStarredTab) Icons.Rounded.Star else Icons.Rounded.CheckCircleOutline,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary.copy(alpha = 0.7f),
            modifier = Modifier.size(56.dp)
        )
        Spacer(Modifier.height(14.dp))
        Text(
            text = when {
                isSearching -> "No matching reminders"
                isStarredTab -> "No starred tasks yet"
                else -> "Just type a reminder in one line"
            },
            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
            color = MaterialTheme.colorScheme.onBackground,
            textAlign = TextAlign.Center
        )
        Spacer(Modifier.height(6.dp))
        Text(
            text = when {
                isSearching -> "Try another search term."
                isStarredTab -> "Star important reminders to keep them right here."
                else -> "Dates, times, and repeats are detected automatically as you type. Tap an example to try:"
            },
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center
        )

        if (!isSearching && !isStarredTab) {
            Spacer(Modifier.height(18.dp))
            val examples = listOf(
                "buy gift for mum tomorrow 7am",
                "call dentist Friday 2:30pm",
                "take meds in 30 mins",
                "standup every weekday 9:30am"
            )
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
                verticalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                examples.forEach { example ->
                    Surface(
                        shape = RoundedCornerShape(50),
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        modifier = Modifier.clickable { onExampleClick(example) }
                    ) {
                        Text(
                            text = example,
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ListNameDialog(
    title: String,
    initialName: String,
    confirmLabel: String,
    onDismiss: () -> Unit,
    onConfirm: (String) -> Unit
) {
    var name by remember { mutableStateOf(initialName) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            OutlinedTextField(
                value = name,
                onValueChange = { name = it },
                placeholder = { Text("List name") },
                singleLine = true,
                shape = RoundedCornerShape(12.dp)
            )
        },
        confirmButton = {
            TextButton(
                enabled = name.isNotBlank(),
                onClick = { onConfirm(name.trim()) }
            ) {
                Text(confirmLabel)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel")
            }
        }
    )
}
