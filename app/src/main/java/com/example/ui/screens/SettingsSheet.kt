package com.example.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Logout
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.BacStream
import com.example.data.UserProfile

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsSheet(
    profile: UserProfile?,
    userEmail: String?,
    onDismiss: () -> Unit,
    onSave: (String, BacStream, String, Long, Boolean) -> Unit,
    onSeedStream: (BacStream) -> Unit,
    onSignOut: () -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var displayName by remember { mutableStateOf(profile?.displayName ?: "") }
    var stream by remember { mutableStateOf(profile?.streamEnum ?: BacStream.SCIENCES) }
    var examDate by remember { mutableStateOf(profile?.bacExamDate ?: "2027-06-14") }
    var dailyGoal by remember { mutableLongStateOf(profile?.dailyGoalMinutes ?: 180L) }
    var darkMode by remember { mutableStateOf(profile?.darkMode ?: false) }

    val dateValid = remember(examDate) {
        Regex("^[0-9]{4}-[0-9]{2}-[0-9]{2}$").matches(examDate.trim())
    }

    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = sheetState) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Text(stringResource(R.string.settings_title), style = MaterialTheme.typography.headlineMedium)

            if (!userEmail.isNullOrBlank()) {
                Text(
                    text = userEmail,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            OutlinedTextField(
                value = displayName,
                onValueChange = { if (it.length <= 80) displayName = it },
                label = { Text("الاسم") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )

            Text("شعبة البكالوريا", style = MaterialTheme.typography.titleSmall)
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(BacStream.entries) { item ->
                    FilterChip(
                        selected = stream == item,
                        onClick = { stream = item },
                        label = { Text(item.labelAr) },
                    )
                }
            }

            OutlinedTextField(
                value = examDate,
                onValueChange = { if (it.length <= 10) examDate = it },
                label = { Text("موعد الامتحان (YYYY-MM-DD)") },
                isError = !dateValid,
                supportingText = if (!dateValid) {
                    { Text("أدخل التاريخ بالصيغة: 2027-06-14") }
                } else null,
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )

            Column {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text("هدف الدراسة اليومي", style = MaterialTheme.typography.titleSmall)
                    Text("$dailyGoal دقيقة", style = MaterialTheme.typography.labelLarge)
                }
                Slider(
                    value = dailyGoal.toFloat(),
                    onValueChange = { dailyGoal = (Math.round(it / 15f) * 15L).coerceIn(15L, 720L) },
                    valueRange = 30f..480f,
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text("الوضع الليلي المريح للعين", style = MaterialTheme.typography.titleSmall)
                Switch(
                    checked = darkMode,
                    onCheckedChange = { darkMode = it },
                    modifier = Modifier.testTag("dark_mode_switch"),
                )
            }

            OutlinedButton(
                onClick = {
                    onSeedStream(stream)
                    onDismiss()
                },
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text("إضافة مواد شعبة ${stream.labelAr}")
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
                        onSave(displayName.trim(), stream, examDate.trim(), dailyGoal, darkMode)
                        onDismiss()
                    },
                    enabled = dateValid,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("save_settings_button"),
                ) {
                    Text(stringResource(R.string.save))
                }
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

            TextButton(
                onClick = {
                    onDismiss()
                    onSignOut()
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("sign_out_button"),
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Outlined.Logout,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.error,
                )
                Spacer(Modifier.padding(horizontal = 4.dp))
                Text(
                    text = stringResource(R.string.auth_sign_out),
                    color = MaterialTheme.colorScheme.error,
                )
            }
            Spacer(Modifier.height(8.dp))
        }
    }
}
