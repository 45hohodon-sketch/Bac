package com.example.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoStories
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material.icons.outlined.AutoStories
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Timer
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.R
import com.example.auth.signOut
import com.example.data.BacRepository
import com.example.data.UiState
import com.example.ui.components.ErrorStateScreen
import com.example.ui.screens.AuthScreen
import com.example.ui.screens.FocusScreen
import com.example.ui.screens.HomeScreen
import com.example.ui.screens.ScheduleScreen
import com.example.ui.screens.SettingsSheet
import com.example.ui.screens.SubjectDetailScreen
import com.example.ui.screens.SubjectsScreen
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore

private enum class BacDestination(
    val labelRes: Int,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val tag: String,
) {
    HOME(R.string.nav_home, Icons.Filled.Home, Icons.Outlined.Home, "nav_home"),
    SUBJECTS(R.string.nav_subjects, Icons.Filled.AutoStories, Icons.Outlined.AutoStories, "nav_subjects"),
    SCHEDULE(R.string.nav_schedule, Icons.Filled.CalendarMonth, Icons.Outlined.CalendarMonth, "nav_schedule"),
    FOCUS(R.string.nav_focus, Icons.Filled.Timer, Icons.Outlined.Timer, "nav_focus"),
}

@Composable
fun BacApp(
    onDarkModeChanged: (Boolean) -> Unit,
) {
    var currentUser by remember { mutableStateOf(Firebase.auth.currentUser) }
    DisposableEffect(Unit) {
        val listener = FirebaseAuth.AuthStateListener { auth ->
            currentUser = auth.currentUser
        }
        Firebase.auth.addAuthStateListener(listener)
        onDispose { Firebase.auth.removeAuthStateListener(listener) }
    }

    val user = currentUser
    if (user == null) {
        AuthScreen(onAuthSuccess = { currentUser = Firebase.auth.currentUser })
    } else {
        key(user.uid) {
            AuthenticatedBacApp(
                currentUserId = user.uid,
                userDisplayName = user.displayName ?: "طالب البكالوريا",
                userEmail = user.email,
                onDarkModeChanged = onDarkModeChanged,
            )
        }
    }
}

@Composable
private fun AuthenticatedBacApp(
    currentUserId: String,
    userDisplayName: String,
    userEmail: String?,
    onDarkModeChanged: (Boolean) -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }

    val bacViewModel: BacViewModel = viewModel(
        key = currentUserId,
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY]) {
                    "APPLICATION_KEY missing from CreationExtras"
                }
                val databaseId = app.getString(R.string.firestore_database_id)
                val db = FirebaseFirestore.getInstance(databaseId)
                BacViewModel(
                    repository = BacRepository(db),
                    currentUserId = currentUserId,
                    initialDisplayName = userDisplayName,
                )
            }
        },
    )

    val dashboardUiState by bacViewModel.dashboardState.collectAsStateWithLifecycle()
    val timerState by bacViewModel.timerState.collectAsStateWithLifecycle()
    val isBusy by bacViewModel.isBusy.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }

    var currentDest by remember { mutableStateOf(BacDestination.HOME) }
    var selectedSubjectId by remember { mutableStateOf<String?>(null) }
    var showSettings by remember { mutableStateOf(false) }

    LaunchedEffect(bacViewModel) {
        bacViewModel.messages.collect { msg ->
            snackbarHostState.showSnackbar(msg)
        }
    }

    val currentData = (dashboardUiState as? UiState.Success)?.data
    LaunchedEffect(currentData?.profile?.darkMode) {
        currentData?.profile?.darkMode?.let(onDarkModeChanged)
    }

    val selectedSubject = remember(currentData?.subjects, selectedSubjectId) {
        selectedSubjectId?.let { id -> currentData?.subjects?.firstOrNull { it.id == id } }
    }

    if (selectedSubject != null && currentData != null) {
        val chapters = currentData.chaptersForSubject(selectedSubject.id)
        SubjectDetailScreen(
            subject = selectedSubject,
            chapters = chapters,
            onBack = { selectedSubjectId = null },
            onUpdateSubject = { name, coeff, color, target, expected ->
                bacViewModel.updateSubject(selectedSubject.id, name, coeff, color, target, expected)
            },
            onDeleteSubject = {
                bacViewModel.deleteSubject(selectedSubject.id, chapters.map { it.id })
                selectedSubjectId = null
            },
            onAddChapter = { title, note ->
                bacViewModel.addChapter(selectedSubject.id, title, note, chapters.size)
            },
            onCycleChapterStatus = { ch -> bacViewModel.cycleChapterStatus(ch) },
            onUpdateChapter = { id, title, status, note ->
                bacViewModel.updateChapterDetails(id, title, status, note)
            },
            onDeleteChapter = { id -> bacViewModel.deleteChapter(id) },
        )
        return
    }

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
    ) {
        val useRail = maxWidth >= 600.dp

        Scaffold(
            modifier = Modifier.fillMaxSize(),
            containerColor = MaterialTheme.colorScheme.background,
            contentWindowInsets = WindowInsets.safeDrawing,
            snackbarHost = { SnackbarHost(snackbarHostState) },
            bottomBar = {
                if (!useRail) {
                    NavigationBar(
                        containerColor = MaterialTheme.colorScheme.surface,
                        tonalElevation = 2.dp,
                    ) {
                        BacDestination.entries.forEach { dest ->
                            val selected = currentDest == dest
                            NavigationBarItem(
                                selected = selected,
                                onClick = { currentDest = dest },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) dest.selectedIcon else dest.unselectedIcon,
                                        contentDescription = stringResource(dest.labelRes),
                                    )
                                },
                                label = { Text(stringResource(dest.labelRes)) },
                                modifier = Modifier.testTag(dest.tag),
                            )
                        }
                    }
                }
            },
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding),
            ) {
                if (useRail) {
                    NavigationRail(
                        modifier = Modifier.fillMaxHeight(),
                        containerColor = MaterialTheme.colorScheme.surface,
                    ) {
                        BacDestination.entries.forEach { dest ->
                            val selected = currentDest == dest
                            NavigationRailItem(
                                selected = selected,
                                onClick = { currentDest = dest },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) dest.selectedIcon else dest.unselectedIcon,
                                        contentDescription = stringResource(dest.labelRes),
                                    )
                                },
                                label = { Text(stringResource(dest.labelRes)) },
                                modifier = Modifier.testTag(dest.tag),
                            )
                        }
                    }
                }

                Box(modifier = Modifier.weight(1f).fillMaxHeight()) {
                    when (val state = dashboardUiState) {
                        is UiState.Loading -> {
                            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                CircularProgressIndicator()
                            }
                        }
                        is UiState.Error -> {
                            ErrorStateScreen(
                                message = state.message,
                                onRetry = { bacViewModel.retryObserve() },
                            )
                        }
                        is UiState.Success -> {
                            val data = state.data
                            val today = bacViewModel.todayString()
                            when (currentDest) {
                                BacDestination.HOME -> HomeScreen(
                                    data = data,
                                    todayStr = today,
                                    isBusy = isBusy,
                                    onOpenSettings = { showSettings = true },
                                    onNavigateFocus = { currentDest = BacDestination.FOCUS },
                                    onNavigateSubjects = { currentDest = BacDestination.SUBJECTS },
                                    onNavigateSchedule = { currentDest = BacDestination.SCHEDULE },
                                    onToggleTask = { bacViewModel.toggleTask(it) },
                                    onSeedStream = {
                                        bacViewModel.seedStreamSubjects(
                                            data.profile?.streamEnum ?: com.example.data.BacStream.SCIENCES,
                                            data.subjects.size,
                                        )
                                    },
                                )
                                BacDestination.SUBJECTS -> SubjectsScreen(
                                    data = data,
                                    isBusy = isBusy,
                                    onSubjectClick = { selectedSubjectId = it.id },
                                    onAddSubject = { name, coeff, color, target, expected ->
                                        bacViewModel.addSubject(name, coeff, color, target, expected, data.subjects.size)
                                    },
                                    onSeedStream = {
                                        bacViewModel.seedStreamSubjects(
                                            data.profile?.streamEnum ?: com.example.data.BacStream.SCIENCES,
                                            data.subjects.size,
                                        )
                                    },
                                    onUpdateExpectedGrade = { subId, grade ->
                                        bacViewModel.updateExpectedGrade(subId, grade)
                                    },
                                )
                                BacDestination.SCHEDULE -> ScheduleScreen(
                                    data = data,
                                    todayStr = today,
                                    onAddTask = { title, subId, subName, priority, due ->
                                        bacViewModel.addTask(title, subId, subName, priority, due)
                                    },
                                    onToggleTask = { bacViewModel.toggleTask(it) },
                                    onDeleteTask = { bacViewModel.deleteTask(it) },
                                    onAddBlock = { day, start, end, subId, subName, type, color ->
                                        bacViewModel.addScheduleBlock(day, start, end, subId, subName, type, color)
                                    },
                                    onDeleteBlock = { bacViewModel.deleteScheduleBlock(it) },
                                )
                                BacDestination.FOCUS -> FocusScreen(
                                    data = data,
                                    timerState = timerState,
                                    todayStr = today,
                                    onSelectPreset = { bacViewModel.selectTimerPreset(it) },
                                    onSelectSubject = { id, name -> bacViewModel.selectTimerSubject(id, name) },
                                    onToggleTimer = { bacViewModel.toggleTimer() },
                                    onResetTimer = { bacViewModel.resetTimer() },
                                    onSaveProgress = { bacViewModel.saveCurrentFocusProgress() },
                                    onDeleteSession = { bacViewModel.deleteFocusSession(it) },
                                )
                            }

                            if (showSettings) {
                                SettingsSheet(
                                    profile = data.profile,
                                    userEmail = userEmail,
                                    onDismiss = { showSettings = false },
                                    onSave = { name, stream, examDate, goal, dark ->
                                        onDarkModeChanged(dark)
                                        bacViewModel.updateProfile(
                                            displayName = name,
                                            stream = stream,
                                            bacExamDate = examDate,
                                            dailyGoalMinutes = goal,
                                            darkMode = dark,
                                            successMsg = "تم حفظ إعدادات البكالوريا",
                                        )
                                    },
                                    onSeedStream = { stream ->
                                        bacViewModel.seedStreamSubjects(stream, data.subjects.size)
                                    },
                                    onSignOut = {
                                        signOut(credentialManager = credentialManager, scope = scope)
                                    },
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
