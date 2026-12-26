package com.example.ui.screens

import androidx.activity.compose.BackHandler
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowForward
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.MenuBook
import androidx.compose.material3.AlertDialog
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
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.BacSubject
import com.example.data.ChapterStatus
import com.example.data.SubjectChapter
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.ProgressRing
import com.example.ui.components.StatusBadge
import com.example.ui.components.parseHexColor
import com.example.ui.theme.StatusDone
import com.example.ui.theme.StatusReview
import com.example.ui.theme.StatusTodo
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SubjectDetailScreen(
    subject: BacSubject,
    chapters: List<SubjectChapter>,
    onBack: () -> Unit,
    onUpdateSubject: (String, Int, String, Double, Double) -> Unit,
    onDeleteSubject: () -> Unit,
    onAddChapter: (String, String) -> Unit,
    onCycleChapterStatus: (SubjectChapter) -> Unit,
    onUpdateChapter: (String, String, ChapterStatus, String) -> Unit,
    onDeleteChapter: (String) -> Unit,
) {
    BackHandler(onBack = onBack)

    var showEditSubject by remember { mutableStateOf(false) }
    var showDeleteConfirm by remember { mutableStateOf(false) }
    var showAddChapter by remember { mutableStateOf(false) }
    var editingChapter by remember { mutableStateOf<SubjectChapter?>(null) }

    val accent = parseHexColor(subject.colorHex, MaterialTheme.colorScheme.primary)
    val doneCount = chapters.count { it.statusEnum == ChapterStatus.DONE }
    val reviewCount = chapters.count { it.statusEnum == ChapterStatus.REVIEW }
    val progress = if (chapters.isEmpty()) 0f else doneCount.toFloat() / chapters.size

    Scaffold(
        modifier = Modifier.fillMaxSize(),
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                title = { Text(subject.name, maxLines = 1) },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background,
                ),
                navigationIcon = {
                    IconButton(onClick = onBack, modifier = Modifier.testTag("subject_back_button")) {
                        Icon(Icons.AutoMirrored.Outlined.ArrowForward, contentDescription = "رجوع")
                    }
                },
                actions = {
                    IconButton(onClick = { showEditSubject = true }) {
                        Icon(Icons.Outlined.Edit, contentDescription = stringResource(R.string.edit))
                    }
                    IconButton(onClick = { showDeleteConfirm = true }) {
                        Icon(
                            Icons.Outlined.DeleteOutline,
                            contentDescription = stringResource(R.string.delete),
                            tint = MaterialTheme.colorScheme.error,
                        )
                    }
                },
            )
        },
        floatingActionButton = {
            FloatingActionButton(
                onClick = { showAddChapter = true },
                containerColor = accent,
                contentColor = Color.White,
                modifier = Modifier.testTag("add_chapter_fab"),
            ) {
                Icon(Icons.Outlined.Add, contentDescription = stringResource(R.string.chapter_add))
            }
        },
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 96.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = MaterialTheme.shapes.large,
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(18.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(16.dp),
                    ) {
                        ProgressRing(
                            progress = progress,
                            size = 78.dp,
                            strokeWidth = 8.dp,
                            indicatorColor = accent,
                        ) {
                            Text(
                                text = "${(progress * 100).toInt()}%",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = accent,
                            )
                        }
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            Text(
                                text = "معامل ${subject.coefficient} • الهدف ${String.format(Locale.US, "%.1f", subject.targetGrade)}/20",
                                style = MaterialTheme.typography.titleSmall,
                                color = accent,
                            )
                            Text(
                                text = "العلامة المتوقعة حالياً: ${String.format(Locale.US, "%.1f", subject.expectedGrade)}/20",
                                style = MaterialTheme.typography.bodyMedium,
                            )
                            Text(
                                text = "متقن: $doneCount • قيد المراجعة: $reviewCount • الكل: ${chapters.size}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            }

            item {
                Text(
                    text = stringResource(R.string.subject_chapters_title),
                    style = MaterialTheme.typography.titleLarge,
                    modifier = Modifier.padding(top = 4.dp),
                )
                Text(
                    text = "اضغط على حالة الدرس لتغييرها بين: لم يبدأ ← قيد المراجعة ← متقن",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            if (chapters.isEmpty()) {
                item {
                    EmptyStateCard(
                        icon = Icons.Outlined.MenuBook,
                        title = "لا توجد دروس مضافة بعد",
                        description = "أضف وحدات ودروس هذه المادة لمتابعة تقدمك وملاحظاتك.",
                        actionLabel = stringResource(R.string.chapter_add),
                        onAction = { showAddChapter = true },
                    )
                }
            } else {
                items(chapters, key = { it.id }) { chapter ->
                    val statusColor = when (chapter.statusEnum) {
                        ChapterStatus.DONE -> StatusDone
                        ChapterStatus.REVIEW -> StatusReview
                        ChapterStatus.TODO -> StatusTodo
                    }
                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { editingChapter = chapter },
                        shape = MaterialTheme.shapes.medium,
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = chapter.title,
                                    style = MaterialTheme.typography.titleSmall,
                                    color = MaterialTheme.colorScheme.onSurface,
                                )
                                if (chapter.note.isNotBlank()) {
                                    Spacer(Modifier.height(4.dp))
                                    Text(
                                        text = chapter.note,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 2,
                                    )
                                }
                            }
                            Spacer(Modifier.width(8.dp))
                            Surface(
                                onClick = { onCycleChapterStatus(chapter) },
                                color = Color.Transparent,
                                shape = RoundedCornerShape(999.dp),
                            ) {
                                Box(
                                    modifier = Modifier.padding(vertical = 10.dp, horizontal = 4.dp),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    StatusBadge(
                                        text = chapter.statusEnum.labelAr,
                                        containerColor = statusColor.copy(alpha = 0.14f),
                                        contentColor = statusColor,
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showEditSubject) {
        SubjectEditorSheet(
            title = "تعديل المادة",
            initialName = subject.name,
            initialCoeff = subject.coefficient.toInt(),
            initialColor = subject.colorHex,
            initialTarget = subject.targetGrade,
            initialExpected = subject.expectedGrade,
            onDismiss = { showEditSubject = false },
            onSave = { name, coeff, color, target, expected ->
                onUpdateSubject(name, coeff, color, target, expected)
                showEditSubject = false
            },
        )
    }

    if (showDeleteConfirm) {
        AlertDialog(
            onDismissRequest = { showDeleteConfirm = false },
            title = { Text("حذف مادة ${subject.name}؟") },
            text = { Text("سيتم حذف هذه المادة وجميع الدروس المرتبطة بها نهائياً.") },
            confirmButton = {
                TextButton(
                    onClick = {
                        showDeleteConfirm = false
                        onDeleteSubject()
                    },
                ) {
                    Text(stringResource(R.string.delete), color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteConfirm = false }) {
                    Text(stringResource(R.string.cancel))
                }
            },
        )
    }

    if (showAddChapter) {
        ChapterEditorSheet(
            title = "إضافة درس جديد",
            initialTitle = "",
            initialStatus = ChapterStatus.TODO,
            initialNote = "",
            showStatus = false,
            onDismiss = { showAddChapter = false },
            onDelete = null,
            onSave = { title, _, note ->
                onAddChapter(title, note)
                showAddChapter = false
            },
        )
    }

    editingChapter?.let { ch ->
        ChapterEditorSheet(
            title = "تعديل الدرس",
            initialTitle = ch.title,
            initialStatus = ch.statusEnum,
            initialNote = ch.note,
            showStatus = true,
            onDismiss = { editingChapter = null },
            onDelete = {
                onDeleteChapter(ch.id)
                editingChapter = null
            },
            onSave = { title, status, note ->
                onUpdateChapter(ch.id, title, status, note)
                editingChapter = null
            },
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ChapterEditorSheet(
    title: String,
    initialTitle: String,
    initialStatus: ChapterStatus,
    initialNote: String,
    showStatus: Boolean,
    onDismiss: () -> Unit,
    onDelete: (() -> Unit)?,
    onSave: (String, ChapterStatus, String) -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var chapterTitle by remember { mutableStateOf(initialTitle) }
    var status by remember { mutableStateOf(initialStatus) }
    var note by remember { mutableStateOf(initialNote) }

    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = sheetState) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 20.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(title, style = MaterialTheme.typography.headlineMedium)
                if (onDelete != null) {
                    IconButton(onClick = onDelete) {
                        Icon(
                            Icons.Outlined.DeleteOutline,
                            contentDescription = stringResource(R.string.delete),
                            tint = MaterialTheme.colorScheme.error,
                        )
                    }
                }
            }
            OutlinedTextField(
                value = chapterTitle,
                onValueChange = { if (it.length <= 120) chapterTitle = it },
                label = { Text("عنوان الدرس أو الوحدة") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )
            if (showStatus) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    ChapterStatus.entries.forEach { st ->
                        FilterChip(
                            selected = status == st,
                            onClick = { status = st },
                            label = { Text(st.labelAr) },
                        )
                    }
                }
            }
            OutlinedTextField(
                value = note,
                onValueChange = { if (it.length <= 500) note = it },
                label = { Text("ملاحظات ومصادر المراجعة (اختياري)") },
                minLines = 2,
                maxLines = 4,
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
                    onClick = { if (chapterTitle.trim().isNotEmpty()) onSave(chapterTitle.trim(), status, note.trim()) },
                    enabled = chapterTitle.trim().isNotEmpty(),
                    modifier = Modifier.weight(1f),
                ) {
                    Text(stringResource(R.string.save))
                }
            }
            Spacer(Modifier.height(12.dp))
        }
    }
}
