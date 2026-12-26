package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Pause
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Timer
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.FocusSession
import com.example.ui.BacDashboardData
import com.example.ui.FocusTimerState
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.ProgressRing
import com.example.ui.components.WeeklyStudyBarChart
import java.util.Locale

@Composable
fun FocusScreen(
    data: BacDashboardData,
    timerState: FocusTimerState,
    todayStr: String,
    onSelectPreset: (Int) -> Unit,
    onSelectSubject: (String, String) -> Unit,
    onToggleTimer: () -> Unit,
    onResetTimer: () -> Unit,
    onSaveProgress: () -> Unit,
    onDeleteSession: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val mins = timerState.remainingSeconds / 60
    val secs = timerState.remainingSeconds % 60
    val formatted = String.format(Locale.US, "%02d:%02d", mins, secs)
    val todayTotal = data.todayFocusMinutes(todayStr)
    val dailyGoal = (data.profile?.dailyGoalMinutes ?: 180L).coerceAtLeast(15L)
    val weekBars = data.last7DaysMinutes()

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 96.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        item {
            Text(
                text = stringResource(R.string.focus_title),
                style = MaterialTheme.typography.headlineMedium,
            )
            Text(
                text = "تركيز اليوم: $todayTotal دقيقة من أصل $dailyGoal دقيقة",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }

        // Preset selector
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                listOf(15 to "15 د مراجعة", 25 to "25 د بومودورو", 50 to "50 د عميق").forEach { (preset, label) ->
                    FilterChip(
                        selected = timerState.presetMinutes == preset,
                        onClick = { onSelectPreset(preset) },
                        label = { Text(label) },
                        modifier = Modifier.weight(1f),
                    )
                }
            }
        }

        // Timer Ring Card
        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(28.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 28.dp, horizontal = 20.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    ProgressRing(
                        progress = timerState.progress,
                        size = 220.dp,
                        strokeWidth = 14.dp,
                        indicatorColor = if (timerState.running) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.primary,
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(
                                text = formatted,
                                style = MaterialTheme.typography.displayLarge,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                            Spacer(Modifier.height(4.dp))
                            Text(
                                text = timerState.selectedSubjectName,
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }

                    Spacer(Modifier.height(24.dp))

                    Row(
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        OutlinedButton(
                            onClick = onResetTimer,
                            modifier = Modifier.height(50.dp),
                            shape = RoundedCornerShape(14.dp),
                        ) {
                            Icon(Icons.Outlined.Refresh, contentDescription = stringResource(R.string.focus_reset))
                        }

                        Button(
                            onClick = onToggleTimer,
                            modifier = Modifier
                                .height(50.dp)
                                .width(150.dp)
                                .testTag("focus_toggle_button"),
                            shape = RoundedCornerShape(14.dp),
                        ) {
                            Icon(
                                imageVector = if (timerState.running) Icons.Outlined.Pause else Icons.Rounded.PlayArrow,
                                contentDescription = null,
                            )
                            Spacer(Modifier.width(6.dp))
                            Text(
                                text = if (timerState.running) stringResource(R.string.focus_pause) else stringResource(R.string.focus_start),
                                style = MaterialTheme.typography.labelLarge,
                            )
                        }

                        OutlinedButton(
                            onClick = onSaveProgress,
                            modifier = Modifier
                                .height(50.dp)
                                .testTag("focus_save_button"),
                            shape = RoundedCornerShape(14.dp),
                        ) {
                            Icon(Icons.Outlined.Check, contentDescription = stringResource(R.string.focus_save_session))
                        }
                    }
                }
            }
        }

        // Subject selector chips
        if (data.subjects.isNotEmpty()) {
            item {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("اربط الجلسة بمادة", style = MaterialTheme.typography.titleSmall)
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        item {
                            FilterChip(
                                selected = timerState.selectedSubjectId.isBlank(),
                                onClick = { onSelectSubject("", "تركيز عام") },
                                label = { Text("تركيز عام") },
                            )
                        }
                        items(data.subjects, key = { it.id }) { sub ->
                            FilterChip(
                                selected = timerState.selectedSubjectId == sub.id,
                                onClick = { onSelectSubject(sub.id, sub.name) },
                                label = { Text(sub.name) },
                            )
                        }
                    }
                }
            }
        }

        // Weekly Bar Chart Card
        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = MaterialTheme.shapes.large,
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            ) {
                Column(modifier = Modifier.padding(18.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = stringResource(R.string.focus_weekly_stats),
                            style = MaterialTheme.typography.titleMedium,
                        )
                        Text(
                            text = "${weekBars.sumOf { it.second }} دقيقة",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.primary,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                    Spacer(Modifier.height(14.dp))
                    WeeklyStudyBarChart(
                        data = weekBars,
                        dailyGoalMinutes = dailyGoal,
                    )
                }
            }
        }

        // Recent Sessions
        item {
            Text(
                text = stringResource(R.string.focus_recent_sessions),
                style = MaterialTheme.typography.titleLarge,
            )
        }

        if (data.sessions.isEmpty()) {
            item {
                EmptyStateCard(
                    icon = Icons.Outlined.Timer,
                    title = "لم تسجل أي جلسة بعد",
                    description = "اضغط ابدأ لخوض أول جلسة بومودورو وستُحفظ ساعاتك تلقائياً هنا.",
                )
            }
        } else {
            items(data.sessions.take(15), key = { it.id }) { session ->
                FocusSessionRow(session = session, onDelete = { onDeleteSession(session.id) })
            }
        }
    }
}

@Composable
private fun FocusSessionRow(
    session: FocusSession,
    onDelete: () -> Unit,
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.medium,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                imageVector = Icons.Outlined.Timer,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(20.dp),
            )
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = session.subjectName,
                    style = MaterialTheme.typography.titleSmall,
                )
                Text(
                    text = session.sessionDate,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Text(
                text = "${session.durationMinutes} د",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.secondary,
            )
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
