package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.RadioButtonUnchecked
import androidx.compose.material.icons.outlined.TaskAlt
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.ARABIC_WEEK_DAYS
import com.example.data.BacSubject
import com.example.data.ScheduleBlock
import com.example.data.SessionType
import com.example.data.StudyTask
import com.example.data.TaskPriority
import com.example.ui.BacDashboardData
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.StatusBadge
import com.example.ui.components.parseHexColor

@Composable
fun ScheduleScreen(
    data: BacDashboardData,
    todayStr: String,
    onAddTask: (String, String, String, TaskPriority, String) -> Unit,
    onToggleTask: (StudyTask) -> Unit,
    onDeleteTask: (String) -> Unit,
    onAddBlock: (Int, String, String, String, String, SessionType, String) -> Unit,
    onDeleteBlock: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    var selectedTab by remember { mutableIntStateOf(0) } // 0 = Tasks, 1 = Timetable
    var taskFilter by remember { mutableIntStateOf(0) } // 0 = All, 1 = Pending, 2 = Done
    var selectedDay by remember { mutableIntStateOf(1) }
    var showAddTask by remember { mutableStateOf(false) }
    var showAddBlock by remember { mutableStateOf(false) }

    val filteredTasks = remember(data.tasks, taskFilter) {
        when (taskFilter) {
            1 -> data.tasks.filter { !it.completed }
            2 -> data.tasks.filter { it.completed }
            else -> data.tasks
        }
    }
    val dayBlocks = remember(data.schedule, selectedDay) {
        data.schedule.filter { it.dayOfWeek.toInt() == selectedDay }
    }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = MaterialTheme.colorScheme.background,
        floatingActionButton = {
            FloatingActionButton(
                onClick = { if (selectedTab == 0) showAddTask = true else showAddBlock = true },
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary,
                modifier = Modifier.testTag("schedule_add_fab"),
            ) {
                Icon(
                    Icons.Outlined.Add,
                    contentDescription = if (selectedTab == 0) stringResource(R.string.task_add) else stringResource(R.string.block_add),
                )
            }
        },
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 96.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item {
                Text(
                    text = stringResource(R.string.schedule_title),
                    style = MaterialTheme.typography.headlineMedium,
                )
                Spacer(Modifier.height(10.dp))
                SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                    SegmentedButton(
                        selected = selectedTab == 0,
                        onClick = { selectedTab = 0 },
                        shape = SegmentedButtonDefaults.itemShape(index = 0, count = 2),
                        modifier = Modifier.testTag("tab_tasks_button"),
                    ) { Text(stringResource(R.string.tab_tasks)) }
                    SegmentedButton(
                        selected = selectedTab == 1,
                        onClick = { selectedTab = 1 },
                        shape = SegmentedButtonDefaults.itemShape(index = 1, count = 2),
                        modifier = Modifier.testTag("tab_timetable_button"),
                    ) { Text(stringResource(R.string.tab_timetable)) }
                }
            }

            if (selectedTab == 0) {
                item {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(
                            selected = taskFilter == 0,
                            onClick = { taskFilter = 0 },
                            label = { Text("الكل (${data.tasks.size})") },
                        )
                        FilterChip(
                            selected = taskFilter == 1,
                            onClick = { taskFilter = 1 },
                            label = { Text("المتبقية (${data.pendingTasksCount})") },
                        )
                        FilterChip(
                            selected = taskFilter == 2,
                            onClick = { taskFilter = 2 },
                            label = { Text("المكتملة (${data.completedTasksCount})") },
                        )
                    }
                }

                if (filteredTasks.isEmpty()) {
                    item {
                        EmptyStateCard(
                            icon = Icons.Outlined.TaskAlt,
                            title = "لا توجد مهام في هذه القائمة",
                            description = "أضف مهام مراجعة واضحة ومحددة (مثل: حل تمرينين في المتتاليات).",
                            actionLabel = stringResource(R.string.task_add),
                            onAction = { showAddTask = true },
                        )
                    }
                } else {
                    items(filteredTasks, key = { it.id }) { task ->
                        TaskCard(
                            task = task,
                            onToggle = { onToggleTask(task) },
                            onDelete = { onDeleteTask(task.id) },
                        )
                    }
                }
            } else {
                item {
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(ARABIC_WEEK_DAYS) { (dayNum, label) ->
                            val count = data.schedule.count { it.dayOfWeek.toInt() == dayNum }
                            FilterChip(
                                selected = selectedDay == dayNum,
                                onClick = { selectedDay = dayNum },
                                label = { Text(if (count > 0) "$label ($count)" else label) },
                            )
                        }
                    }
                }

                if (dayBlocks.isEmpty()) {
                    val dayName = ARABIC_WEEK_DAYS.firstOrNull { it.first == selectedDay }?.second ?: ""
                    item {
                        EmptyStateCard(
                            icon = Icons.Outlined.CalendarMonth,
                            title = "لا توجد حصص ليوم $dayName",
                            description = "خطط لحصص الحفظ وحل التمارين لتنظيم أسبوعك الدراسي بثبات.",
                            actionLabel = stringResource(R.string.block_add),
                            onAction = { showAddBlock = true },
                        )
                    }
                } else {
                    items(dayBlocks, key = { it.id }) { block ->
                        ScheduleBlockCard(
                            block = block,
                            onDelete = { onDeleteBlock(block.id) },
                        )
                    }
                }
            }
        }
    }

    if (showAddTask) {
        AddTaskSheet(
            subjects = data.subjects,
            defaultDueDate = todayStr,
            onDismiss = { showAddTask = false },
            onSave = { title, subId, subName, priority, due ->
                onAddTask(title, subId, subName, priority, due)
                showAddTask = false
            },
        )
    }

    if (showAddBlock) {
        AddScheduleBlockSheet(
            subjects = data.subjects,
            defaultDay = selectedDay,
            onDismiss = { showAddBlock = false },
            onSave = { day, start, end, subId, subName, type, color ->
                selectedDay = day
                onAddBlock(day, start, end, subId, subName, type, color)
                showAddBlock = false
            },
        )
    }
}

@Composable
private fun TaskCard(
    task: StudyTask,
    onToggle: () -> Unit,
    onDelete: () -> Unit,
) {
    val (badgeBg, badgeFg) = when (task.priorityEnum) {
        TaskPriority.HIGH -> MaterialTheme.colorScheme.tertiaryContainer to MaterialTheme.colorScheme.onTertiaryContainer
        TaskPriority.MEDIUM -> MaterialTheme.colorScheme.secondaryContainer to MaterialTheme.colorScheme.onSecondaryContainer
        TaskPriority.LOW -> MaterialTheme.colorScheme.primaryContainer to MaterialTheme.colorScheme.onPrimaryContainer
    }
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onToggle),
        shape = MaterialTheme.shapes.medium,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(onClick = onToggle) {
                Icon(
                    imageVector = if (task.completed) Icons.Outlined.CheckCircle else Icons.Outlined.RadioButtonUnchecked,
                    contentDescription = if (task.completed) "مكتملة" else "غير مكتملة",
                    tint = if (task.completed) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = task.title,
                    style = MaterialTheme.typography.bodyLarge,
                    textDecoration = if (task.completed) TextDecoration.LineThrough else TextDecoration.None,
                    color = if (task.completed) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurface,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(Modifier.height(4.dp))
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    StatusBadge(
                        text = task.priorityEnum.labelAr,
                        containerColor = badgeBg,
                        contentColor = badgeFg,
                    )
                    if (task.subjectName.isNotBlank()) {
                        Text(
                            text = task.subjectName,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    if (task.dueDate.isNotBlank()) {
                        Text(
                            text = task.dueDate,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
            IconButton(onClick = onDelete) {
                Icon(
                    imageVector = Icons.Outlined.DeleteOutline,
                    contentDescription = stringResource(R.string.delete),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
private fun ScheduleBlockCard(
    block: ScheduleBlock,
    onDelete: () -> Unit,
) {
    val accent = parseHexColor(block.colorHex, MaterialTheme.colorScheme.primary)
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .width(6.dp)
                    .height(50.dp)
                    .clip(RoundedCornerShape(99.dp))
                    .background(accent),
            )
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = block.subjectName,
                    style = MaterialTheme.typography.titleMedium,
                )
                Spacer(Modifier.height(4.dp))
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text(
                        text = "${block.startTime} – ${block.endTime}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    StatusBadge(
                        text = block.sessionTypeEnum.labelAr,
                        containerColor = accent.copy(alpha = 0.14f),
                        contentColor = accent,
                    )
                }
            }
            IconButton(onClick = onDelete) {
                Icon(
                    imageVector = Icons.Outlined.DeleteOutline,
                    contentDescription = stringResource(R.string.delete),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AddTaskSheet(
    subjects: List<BacSubject>,
    defaultDueDate: String,
    onDismiss: () -> Unit,
    onSave: (String, String, String, TaskPriority, String) -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var title by remember { mutableStateOf("") }
    var selectedSubject by remember { mutableStateOf<BacSubject?>(null) }
    var priority by remember { mutableStateOf(TaskPriority.MEDIUM) }
    var dueDate by remember { mutableStateOf(defaultDueDate) }

    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = sheetState) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(stringResource(R.string.task_add), style = MaterialTheme.typography.headlineMedium)

            OutlinedTextField(
                value = title,
                onValueChange = { if (it.length <= 140) title = it },
                label = { Text("عنوان المهمة") },
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("task_title_input"),
            )

            Text("الأولوية", style = MaterialTheme.typography.titleSmall)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                TaskPriority.entries.forEach { p ->
                    FilterChip(
                        selected = priority == p,
                        onClick = { priority = p },
                        label = { Text(p.labelAr) },
                    )
                }
            }

            if (subjects.isNotEmpty()) {
                Text("المادة (اختياري)", style = MaterialTheme.typography.titleSmall)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    item {
                        FilterChip(
                            selected = selectedSubject == null,
                            onClick = { selectedSubject = null },
                            label = { Text("عام") },
                        )
                    }
                    items(subjects, key = { it.id }) { sub ->
                        FilterChip(
                            selected = selectedSubject?.id == sub.id,
                            onClick = { selectedSubject = sub },
                            label = { Text(sub.name) },
                        )
                    }
                }
            }

            OutlinedTextField(
                value = dueDate,
                onValueChange = { if (it.length <= 10) dueDate = it },
                label = { Text("تاريخ الإنجاز (YYYY-MM-DD)") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                OutlinedButton(onClick = onDismiss, modifier = Modifier.weight(1f)) {
                    Text(stringResource(R.string.cancel))
                }
                Button(
                    onClick = {
                        if (title.trim().isNotEmpty()) {
                            onSave(
                                title.trim(),
                                selectedSubject?.id ?: "",
                                selectedSubject?.name ?: "",
                                priority,
                                dueDate.trim(),
                            )
                        }
                    },
                    enabled = title.trim().isNotEmpty(),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("save_task_button"),
                ) { Text(stringResource(R.string.save)) }
            }
            Spacer(Modifier.height(12.dp))
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AddScheduleBlockSheet(
    subjects: List<BacSubject>,
    defaultDay: Int,
    onDismiss: () -> Unit,
    onSave: (Int, String, String, String, String, SessionType, String) -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var day by remember { mutableIntStateOf(defaultDay) }
    var selectedSubject by remember { mutableStateOf(subjects.firstOrNull()) }
    var customSubjectName by remember { mutableStateOf(subjects.firstOrNull()?.name ?: "") }
    var startTime by remember { mutableStateOf("08:00") }
    var endTime by remember { mutableStateOf("09:30") }
    var sessionType by remember { mutableStateOf(SessionType.REVIEW) }

    val timeRegex = remember { Regex("^([01][0-9]|2[0-3]):[0-5][0-9]$") }
    val valid = customSubjectName.trim().isNotEmpty() && timeRegex.matches(startTime) && timeRegex.matches(endTime)

    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = sheetState) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text("إضافة حصة للجدول الأسبوعي", style = MaterialTheme.typography.headlineMedium)

            Text("اليوم", style = MaterialTheme.typography.titleSmall)
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(ARABIC_WEEK_DAYS) { (d, label) ->
                    FilterChip(
                        selected = day == d,
                        onClick = { day = d },
                        label = { Text(label) },
                    )
                }
            }

            if (subjects.isNotEmpty()) {
                Text("اختر المادة", style = MaterialTheme.typography.titleSmall)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(subjects, key = { it.id }) { sub ->
                        FilterChip(
                            selected = selectedSubject?.id == sub.id,
                            onClick = {
                                selectedSubject = sub
                                customSubjectName = sub.name
                            },
                            label = { Text(sub.name) },
                        )
                    }
                }
            }

            OutlinedTextField(
                value = customSubjectName,
                onValueChange = { if (it.length <= 60) customSubjectName = it },
                label = { Text("اسم المادة") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                OutlinedTextField(
                    value = startTime,
                    onValueChange = { if (it.length <= 5) startTime = it },
                    label = { Text("من (HH:mm)") },
                    singleLine = true,
                    modifier = Modifier.weight(1f),
                )
                OutlinedTextField(
                    value = endTime,
                    onValueChange = { if (it.length <= 5) endTime = it },
                    label = { Text("إلى (HH:mm)") },
                    singleLine = true,
                    modifier = Modifier.weight(1f),
                )
            }

            Text("نوع الحصة", style = MaterialTheme.typography.titleSmall)
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(SessionType.entries) { type ->
                    FilterChip(
                        selected = sessionType == type,
                        onClick = { sessionType = type },
                        label = { Text(type.labelAr) },
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                OutlinedButton(onClick = onDismiss, modifier = Modifier.weight(1f)) {
                    Text(stringResource(R.string.cancel))
                }
                Button(
                    onClick = {
                        onSave(
                            day,
                            startTime,
                            endTime,
                            selectedSubject?.id ?: "",
                            customSubjectName.trim(),
                            sessionType,
                            selectedSubject?.colorHex ?: "#0F5C4D",
                        )
                    },
                    enabled = valid,
                    modifier = Modifier.weight(1f),
                ) { Text(stringResource(R.string.save)) }
            }
            Spacer(Modifier.height(12.dp))
        }
    }
}
