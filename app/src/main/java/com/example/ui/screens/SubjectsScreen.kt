package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowLeft
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.AutoStories
import androidx.compose.material.icons.outlined.Calculate
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableDoubleStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.BacSubject
import com.example.data.ChapterStatus
import com.example.data.SUBJECT_COLOR_PALETTE
import com.example.ui.BacDashboardData
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.StatusBadge
import com.example.ui.components.parseHexColor
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SubjectsScreen(
    data: BacDashboardData,
    isBusy: Boolean,
    onSubjectClick: (BacSubject) -> Unit,
    onAddSubject: (String, Int, String, Double, Double) -> Unit,
    onSeedStream: () -> Unit,
    onUpdateExpectedGrade: (String, Double) -> Unit,
    modifier: Modifier = Modifier,
) {
    var showAddSheet by remember { mutableStateOf(false) }
    var showGpaSheet by remember { mutableStateOf(false) }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = MaterialTheme.colorScheme.background,
        floatingActionButton = {
            FloatingActionButton(
                onClick = { showAddSheet = true },
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary,
                modifier = Modifier.testTag("add_subject_fab"),
            ) {
                Icon(Icons.Outlined.Add, contentDescription = stringResource(R.string.subjects_add))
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
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column {
                        Text(
                            text = stringResource(R.string.subjects_title),
                            style = MaterialTheme.typography.headlineMedium,
                        )
                        Text(
                            text = "${data.subjects.size} مادة • مجموع المعاملات: ${data.totalCoefficient}",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    FilledTonalIconButton(
                        onClick = { showGpaSheet = true },
                        modifier = Modifier.testTag("open_gpa_calculator_button"),
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Calculate,
                            contentDescription = stringResource(R.string.subjects_gpa_calc),
                        )
                    }
                }
            }

            if (data.subjects.isNotEmpty()) {
                item {
                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { showGpaSheet = true },
                        shape = MaterialTheme.shapes.large,
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer),
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 18.dp, vertical = 14.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column {
                                Text(
                                    text = stringResource(R.string.gpa_expected_average),
                                    style = MaterialTheme.typography.labelLarge,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                                )
                                Text(
                                    text = distinctionLabel(data.expectedAverage),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.8f),
                                )
                            }
                            Text(
                                text = String.format(Locale.US, "%.2f", data.expectedAverage),
                                style = MaterialTheme.typography.displayMedium,
                                color = MaterialTheme.colorScheme.primary,
                            )
                        }
                    }
                }
            }

            if (data.subjects.isEmpty()) {
                item {
                    EmptyStateCard(
                        icon = Icons.Outlined.AutoStories,
                        title = stringResource(R.string.subjects_empty_title),
                        description = stringResource(R.string.subjects_empty_desc),
                        actionLabel = if (isBusy) "جارٍ التحميل…" else stringResource(R.string.subjects_seed_stream),
                        onAction = { if (!isBusy) onSeedStream() },
                    )
                }
            } else {
                items(data.subjects, key = { it.id }) { subject ->
                    val chapters = data.chaptersForSubject(subject.id)
                    val done = chapters.count { it.statusEnum == ChapterStatus.DONE }
                    val progress = if (chapters.isEmpty()) 0f else done.toFloat() / chapters.size
                    val accent = parseHexColor(subject.colorHex, MaterialTheme.colorScheme.primary)

                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onSubjectClick(subject) }
                            .testTag("subject_card_${subject.id}"),
                        shape = MaterialTheme.shapes.large,
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Box(
                                modifier = Modifier
                                    .width(6.dp)
                                    .height(54.dp)
                                    .clip(RoundedCornerShape(99.dp))
                                    .background(accent),
                            )
                            Spacer(Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    Text(
                                        text = subject.name,
                                        style = MaterialTheme.typography.titleMedium,
                                        modifier = Modifier.weight(1f, fill = false),
                                    )
                                    StatusBadge(
                                        text = "معامل ${subject.coefficient}",
                                        containerColor = accent.copy(alpha = 0.14f),
                                        contentColor = accent,
                                    )
                                }
                                Spacer(Modifier.height(6.dp))
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                ) {
                                    Text(
                                        text = "$done / ${chapters.size} دروس متقنة",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                    Text(
                                        text = "المتوقع: ${String.format(Locale.US, "%.1f", subject.expectedGrade)}/20",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                                Spacer(Modifier.height(6.dp))
                                LinearProgressIndicator(
                                    progress = { progress },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(6.dp)
                                        .clip(RoundedCornerShape(99.dp)),
                                    strokeCap = StrokeCap.Round,
                                    color = accent,
                                    trackColor = MaterialTheme.colorScheme.surfaceVariant,
                                )
                            }
                            Spacer(Modifier.width(6.dp))
                            Icon(
                                imageVector = Icons.AutoMirrored.Outlined.KeyboardArrowLeft,
                                contentDescription = "فتح الدروس",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }

                item {
                    OutlinedButton(
                        onClick = onSeedStream,
                        enabled = !isBusy,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Icon(Icons.Outlined.Download, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("إضافة مواد شعبة ${data.profile?.streamEnum?.labelAr ?: "علوم تجريبية"}")
                    }
                }
            }
        }
    }

    if (showAddSheet) {
        SubjectEditorSheet(
            title = "إضافة مادة جديدة",
            initialName = "",
            initialCoeff = 2,
            initialColor = SUBJECT_COLOR_PALETTE.first(),
            initialTarget = 16.0,
            initialExpected = 12.0,
            onDismiss = { showAddSheet = false },
            onSave = { name, coeff, color, target, expected ->
                onAddSubject(name, coeff, color, target, expected)
                showAddSheet = false
            },
        )
    }

    if (showGpaSheet) {
        GpaCalculatorSheet(
            data = data,
            onUpdateExpectedGrade = onUpdateExpectedGrade,
            onDismiss = { showGpaSheet = false },
        )
    }
}

private fun distinctionLabel(avg: Double): String = when {
    avg >= 18.0 -> "ملاحظة: ممتاز"
    avg >= 16.0 -> "ملاحظة: جيد جداً"
    avg >= 14.0 -> "ملاحظة: جيد"
    avg >= 12.0 -> "ملاحظة: قريب من الجيد"
    avg >= 10.0 -> "ملاحظة: مقبول"
    else -> "واصل المراجعة لتحقيق النجاح"
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SubjectEditorSheet(
    title: String,
    initialName: String,
    initialCoeff: Int,
    initialColor: String,
    initialTarget: Double,
    initialExpected: Double,
    onDismiss: () -> Unit,
    onSave: (String, Int, String, Double, Double) -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var name by remember { mutableStateOf(initialName) }
    var coeff by remember { mutableIntStateOf(initialCoeff) }
    var colorHex by remember { mutableStateOf(initialColor) }
    var targetGrade by remember { mutableDoubleStateOf(initialTarget) }
    var expectedGrade by remember { mutableDoubleStateOf(initialExpected) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Text(text = title, style = MaterialTheme.typography.headlineMedium)

            OutlinedTextField(
                value = name,
                onValueChange = { if (it.length <= 60) name = it },
                label = { Text("اسم المادة") },
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("subject_name_input"),
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text("المعامل الرسمي", style = MaterialTheme.typography.titleSmall)
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    OutlinedButton(
                        onClick = { if (coeff > 1) coeff-- },
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                    ) { Text("-") }
                    Text("$coeff", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    OutlinedButton(
                        onClick = { if (coeff < 15) coeff++ },
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                    ) { Text("+") }
                }
            }

            Column {
                Text("لون المادة", style = MaterialTheme.typography.titleSmall)
                Spacer(Modifier.height(8.dp))
                LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    items(SUBJECT_COLOR_PALETTE) { hex ->
                        val c = parseHexColor(hex)
                        val selected = hex.equals(colorHex, ignoreCase = true)
                        Box(
                            modifier = Modifier
                                .size(48.dp)
                                .clip(CircleShape)
                                .clickable { colorHex = hex },
                            contentAlignment = Alignment.Center,
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(if (selected) 36.dp else 30.dp)
                                    .clip(CircleShape)
                                    .background(c)
                                    .then(
                                        if (selected) Modifier.border(3.dp, MaterialTheme.colorScheme.onSurface, CircleShape)
                                        else Modifier
                                    )
                            )
                        }
                    }
                }
            }

            Column {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("العلامة المتوقعة حالياً", style = MaterialTheme.typography.titleSmall)
                    Text("${String.format(Locale.US, "%.1f", expectedGrade)} / 20", style = MaterialTheme.typography.labelLarge)
                }
                Slider(
                    value = expectedGrade.toFloat(),
                    onValueChange = { expectedGrade = (Math.round(it * 2) / 2.0) },
                    valueRange = 0f..20f,
                )
            }

            Column {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("الهدف الطموح", style = MaterialTheme.typography.titleSmall)
                    Text("${String.format(Locale.US, "%.1f", targetGrade)} / 20", style = MaterialTheme.typography.labelLarge)
                }
                Slider(
                    value = targetGrade.toFloat(),
                    onValueChange = { targetGrade = (Math.round(it * 2) / 2.0) },
                    valueRange = 0f..20f,
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                OutlinedButton(
                    onClick = onDismiss,
                    modifier = Modifier.weight(1f),
                ) { Text(stringResource(R.string.cancel)) }
                Button(
                    onClick = {
                        if (name.trim().isNotEmpty()) {
                            onSave(name.trim(), coeff, colorHex, targetGrade, expectedGrade)
                        }
                    },
                    enabled = name.trim().isNotEmpty(),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("save_subject_button"),
                ) { Text(stringResource(R.string.save)) }
            }
            Spacer(Modifier.height(12.dp))
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun GpaCalculatorSheet(
    data: BacDashboardData,
    onUpdateExpectedGrade: (String, Double) -> Unit,
    onDismiss: () -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .fillMaxHeight(0.85f)
                .navigationBarsPadding()
                .padding(horizontal = 20.dp),
        ) {
            Text(
                text = stringResource(R.string.gpa_title),
                style = MaterialTheme.typography.headlineMedium,
            )
            Text(
                text = stringResource(R.string.gpa_formula_note),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(Modifier.height(14.dp))
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = MaterialTheme.shapes.large,
                color = MaterialTheme.colorScheme.primary,
            ) {
                Row(
                    modifier = Modifier.padding(18.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column {
                        Text(
                            text = distinctionLabel(data.expectedAverage),
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onPrimary,
                        )
                        Text(
                            text = "${stringResource(R.string.gpa_total_coeff)}: ${data.totalCoefficient}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.85f),
                        )
                    }
                    Text(
                        text = "${String.format(Locale.US, "%.2f", data.expectedAverage)} / 20",
                        style = MaterialTheme.typography.headlineLarge,
                        color = MaterialTheme.colorScheme.onPrimary,
                    )
                }
            }
            Spacer(Modifier.height(12.dp))
            LazyColumn(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(8.dp),
                contentPadding = PaddingValues(bottom = 24.dp),
            ) {
                items(data.subjects, key = { it.id }) { subject ->
                    var localGrade by remember(subject.id, subject.expectedGrade) {
                        mutableDoubleStateOf(subject.expectedGrade)
                    }
                    Column(modifier = Modifier.fillMaxWidth()) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = "${subject.name} (×${subject.coefficient})",
                                style = MaterialTheme.typography.titleSmall,
                            )
                            Text(
                                text = String.format(Locale.US, "%.1f", localGrade),
                                style = MaterialTheme.typography.titleSmall,
                                color = parseHexColor(subject.colorHex, MaterialTheme.colorScheme.primary),
                                fontWeight = FontWeight.Bold,
                            )
                        }
                        Slider(
                            value = localGrade.toFloat(),
                            onValueChange = { localGrade = Math.round(it * 2) / 2.0 },
                            onValueChangeFinished = {
                                onUpdateExpectedGrade(subject.id, localGrade)
                            },
                            valueRange = 0f..20f,
                        )
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    }
                }
            }
        }
    }
}
