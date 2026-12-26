package com.example.ui

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.BacRepository
import com.example.data.BacStream
import com.example.data.BacSubject
import com.example.data.ChapterStatus
import com.example.data.FocusSession
import com.example.data.ScheduleBlock
import com.example.data.SessionType
import com.example.data.StudyTask
import com.example.data.SubjectChapter
import com.example.data.TaskPriority
import com.example.data.UiState
import com.example.data.UserProfile
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

data class BacDashboardData(
    val profile: UserProfile?,
    val subjects: List<BacSubject>,
    val chapters: List<SubjectChapter>,
    val tasks: List<StudyTask>,
    val schedule: List<ScheduleBlock>,
    val sessions: List<FocusSession>,
) {
    val totalChapters: Int get() = chapters.size
    val doneChapters: Int get() = chapters.count { it.statusEnum == ChapterStatus.DONE }
    val overallProgress: Float get() = if (totalChapters == 0) 0f else doneChapters.toFloat() / totalChapters

    val totalCoefficient: Long get() = subjects.sumOf { it.coefficient }
    val expectedAverage: Double
        get() {
            val totalCoeff = totalCoefficient
            if (totalCoeff <= 0L) return 0.0
            return subjects.sumOf { it.expectedGrade * it.coefficient } / totalCoeff
        }

    val pendingTasksCount: Int get() = tasks.count { !it.completed }
    val completedTasksCount: Int get() = tasks.count { it.completed }

    fun chaptersForSubject(subjectId: String): List<SubjectChapter> =
        chapters.filter { it.subjectId == subjectId }

    fun todayFocusMinutes(todayStr: String): Long =
        sessions.filter { it.sessionDate == todayStr }.sumOf { it.durationMinutes }

    fun last7DaysMinutes(): List<Pair<String, Long>> {
        val sdf = SimpleDateFormat("yyyy-MM-dd", Locale.US)
        val dayLabels = listOf("أح", "إث", "ث", "أر", "خ", "ج", "س")
        val cal = Calendar.getInstance()
        val result = mutableListOf<Pair<String, Long>>()
        for (i in 6 downTo 0) {
            val c = cal.clone() as Calendar
            c.add(Calendar.DAY_OF_YEAR, -i)
            val dateStr = sdf.format(c.time)
            val labelIdx = (c.get(Calendar.DAY_OF_WEEK) - 1).coerceIn(0, 6)
            val mins = sessions.filter { it.sessionDate == dateStr }.sumOf { it.durationMinutes }
            result.add(dayLabels[labelIdx] to mins)
        }
        return result
    }

    fun daysUntilBac(): Long {
        val targetDate = profile?.bacExamDate ?: "2027-06-14"
        return try {
            val sdf = SimpleDateFormat("yyyy-MM-dd", Locale.US)
            val nowCal = Calendar.getInstance().apply {
                set(Calendar.HOUR_OF_DAY, 0)
                set(Calendar.MINUTE, 0)
                set(Calendar.SECOND, 0)
                set(Calendar.MILLISECOND, 0)
            }
            val parsed = sdf.parse(targetDate) ?: return 0L
            val diffMs = parsed.time - nowCal.timeInMillis
            (diffMs / (1000L * 60L * 60L * 24L)).coerceAtLeast(0L)
        } catch (_: Exception) {
            0L
        }
    }
}

data class FocusTimerState(
    val presetMinutes: Int = 25,
    val remainingSeconds: Int = 25 * 60,
    val running: Boolean = false,
    val selectedSubjectId: String = "",
    val selectedSubjectName: String = "تركيز عام",
) {
    val progress: Float
        get() {
            val total = (presetMinutes * 60).coerceAtLeast(1)
            return 1f - (remainingSeconds.toFloat() / total)
        }
    val elapsedMinutes: Int
        get() = ((presetMinutes * 60 - remainingSeconds) / 60).coerceAtLeast(0)
}

class BacViewModel(
    private val repository: BacRepository,
    private val currentUserId: String,
    private val initialDisplayName: String,
) : ViewModel() {

    private val _messages = MutableSharedFlow<String>(extraBufferCapacity = 4)
    val messages: SharedFlow<String> = _messages.asSharedFlow()

    private val _isBusy = MutableStateFlow(false)
    val isBusy: StateFlow<Boolean> = _isBusy.asStateFlow()

    private val _timerState = MutableStateFlow(FocusTimerState())
    val timerState: StateFlow<FocusTimerState> = _timerState.asStateFlow()

    private var timerJob: Job? = null

    private val retryTrigger = MutableStateFlow(0)

    init {
        viewModelScope.launch {
            repository.ensureProfileExists(initialDisplayName)
        }
    }

    fun retryObserve() {
        retryTrigger.value += 1
    }

    @OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
    val dashboardState: StateFlow<UiState<BacDashboardData>> = retryTrigger
        .flatMapLatest {
            val partA = combine(
                    repository.observeProfile(currentUserId),
                    repository.observeSubjects(currentUserId),
                    repository.observeChapters(currentUserId),
                ) { profile, subjects, chapters -> Triple(profile, subjects, chapters) }
                val partB = combine(
                    repository.observeTasks(currentUserId),
                    repository.observeSchedule(currentUserId),
                    repository.observeSessions(currentUserId),
                ) { tasks, schedule, sessions -> Triple(tasks, schedule, sessions) }
                combine(partA, partB) { (profile, subjects, chapters), (tasks, schedule, sessions) ->
                    BacDashboardData(
                        profile = profile,
                        subjects = subjects,
                        chapters = chapters,
                        tasks = tasks,
                        schedule = schedule,
                        sessions = sessions,
                    )
                }
                    .map<BacDashboardData, UiState<BacDashboardData>> { UiState.Success(it) }
                    .catch { error ->
                        val firestoreError = generateSequence(error) { it.cause }
                            .filterIsInstance<FirebaseFirestoreException>()
                            .firstOrNull()
                        if (firestoreError == null && error is CancellationException) throw error
                        val rootError = firestoreError ?: error
                        Log.w(TAG, "Error observing Bac data", rootError)
                        emit(UiState.Error(rootError.localizedMessage ?: "تعذر تحميل البيانات من السحابة"))
                    }
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000L),
            initialValue = UiState.Loading,
        )

    fun todayString(): String = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())

    // --- Profile Actions ---

    fun updateProfile(
        displayName: String? = null,
        stream: BacStream? = null,
        bacExamDate: String? = null,
        dailyGoalMinutes: Long? = null,
        darkMode: Boolean? = null,
        successMsg: String? = null,
    ) {
        viewModelScope.launch {
            val res = repository.updateProfile(displayName, stream, bacExamDate, dailyGoalMinutes, darkMode)
            if (res.isSuccess) {
                successMsg?.let { _messages.tryEmit(it) }
            } else {
                _messages.tryEmit("تعذر حفظ الإعدادات، يرجى المحاولة مرة أخرى.")
            }
        }
    }

    fun seedStreamSubjects(stream: BacStream, existingCount: Int) {
        viewModelScope.launch {
            _isBusy.value = true
            val res = repository.seedStreamSubjects(stream, existingCount)
            _isBusy.value = false
            if (res.isSuccess) {
                _messages.tryEmit("تم تحميل مواد شعبة ${stream.labelAr} بنجاح!")
            } else {
                _messages.tryEmit("تعذر تحميل المواد، تحقق من اتصالك وحاول مجدداً.")
            }
        }
    }

    // --- Subjects & Chapters Actions ---

    fun addSubject(name: String, coefficient: Int, colorHex: String, targetGrade: Double, expectedGrade: Double, sortOrder: Int) {
        viewModelScope.launch {
            val res = repository.addSubject(name, coefficient, colorHex, targetGrade, expectedGrade, sortOrder)
            if (res.isSuccess) _messages.tryEmit("تمت إضافة مادة $name")
            else _messages.tryEmit("تعذر إضافة المادة، تأكد من إدخال الاسم بشكل صحيح.")
        }
    }

    fun updateSubject(subjectId: String, name: String, coefficient: Int, colorHex: String, targetGrade: Double, expectedGrade: Double) {
        viewModelScope.launch {
            val res = repository.updateSubject(subjectId, name, coefficient, colorHex, targetGrade, expectedGrade)
            if (res.isSuccess) _messages.tryEmit("تم تحديث المادة")
            else _messages.tryEmit("تعذر تحديث المادة.")
        }
    }

    fun updateExpectedGrade(subjectId: String, grade: Double) {
        viewModelScope.launch {
            repository.updateSubjectExpectedGrade(subjectId, grade)
        }
    }

    fun deleteSubject(subjectId: String, chapterIds: List<String>) {
        viewModelScope.launch {
            val res = repository.deleteSubject(subjectId, chapterIds)
            if (res.isSuccess) _messages.tryEmit("تم حذف المادة ودروسها")
            else _messages.tryEmit("تعذر حذف المادة.")
        }
    }

    fun addChapter(subjectId: String, title: String, note: String, sortOrder: Int) {
        viewModelScope.launch {
            val res = repository.addChapter(subjectId, title, note, sortOrder)
            if (res.isSuccess) _messages.tryEmit("تمت إضافة الدرس")
            else _messages.tryEmit("تعذر إضافة الدرس.")
        }
    }

    fun cycleChapterStatus(chapter: SubjectChapter) {
        viewModelScope.launch {
            repository.updateChapter(chapter.id, status = chapter.statusEnum.next())
        }
    }

    fun updateChapterDetails(chapterId: String, title: String, status: ChapterStatus, note: String) {
        viewModelScope.launch {
            val res = repository.updateChapter(chapterId, title = title, status = status, note = note)
            if (res.isSuccess) _messages.tryEmit("تم حفظ تعديلات الدرس")
            else _messages.tryEmit("تعذر حفظ الدرس.")
        }
    }

    fun deleteChapter(chapterId: String) {
        viewModelScope.launch {
            val res = repository.deleteChapter(chapterId)
            if (res.isSuccess) _messages.tryEmit("تم حذف الدرس")
        }
    }

    // --- Tasks Actions ---

    fun addTask(title: String, subjectId: String, subjectName: String, priority: TaskPriority, dueDate: String) {
        viewModelScope.launch {
            val res = repository.addTask(title, subjectId, subjectName, priority, dueDate)
            if (res.isSuccess) _messages.tryEmit("تمت إضافة المهمة")
            else _messages.tryEmit("تعذر إضافة المهمة.")
        }
    }

    fun toggleTask(task: StudyTask) {
        viewModelScope.launch {
            repository.toggleTaskCompleted(task.id, !task.completed)
        }
    }

    fun deleteTask(taskId: String) {
        viewModelScope.launch {
            val res = repository.deleteTask(taskId)
            if (res.isSuccess) _messages.tryEmit("تم حذف المهمة")
        }
    }

    // --- Timetable Actions ---

    fun addScheduleBlock(
        dayOfWeek: Int,
        startTime: String,
        endTime: String,
        subjectId: String,
        subjectName: String,
        sessionType: SessionType,
        colorHex: String,
    ) {
        viewModelScope.launch {
            val res = repository.addScheduleBlock(dayOfWeek, startTime, endTime, subjectId, subjectName, sessionType, colorHex)
            if (res.isSuccess) _messages.tryEmit("تمت إضافة الحصة للبرنامج الأسبوعي")
            else _messages.tryEmit("تعذر إضافة الحصة، تحقق من صيغة الوقت (HH:mm).")
        }
    }

    fun deleteScheduleBlock(blockId: String) {
        viewModelScope.launch {
            val res = repository.deleteScheduleBlock(blockId)
            if (res.isSuccess) _messages.tryEmit("تم حذف الحصة")
        }
    }

    // --- Pomodoro Timer Actions ---

    fun selectTimerPreset(minutes: Int) {
        timerJob?.cancel()
        _timerState.value = _timerState.value.copy(
            presetMinutes = minutes,
            remainingSeconds = minutes * 60,
            running = false,
        )
    }

    fun selectTimerSubject(subjectId: String, subjectName: String) {
        _timerState.value = _timerState.value.copy(
            selectedSubjectId = subjectId,
            selectedSubjectName = subjectName.ifBlank { "تركيز عام" },
        )
    }

    fun toggleTimer() {
        val current = _timerState.value
        if (current.running) {
            timerJob?.cancel()
            _timerState.value = current.copy(running = false)
        } else {
            if (current.remainingSeconds <= 0) {
                _timerState.value = current.copy(remainingSeconds = current.presetMinutes * 60)
            }
            _timerState.value = _timerState.value.copy(running = true)
            timerJob?.cancel()
            timerJob = viewModelScope.launch {
                while (_timerState.value.remainingSeconds > 0 && _timerState.value.running) {
                    delay(1000L)
                    val nextSec = (_timerState.value.remainingSeconds - 1).coerceAtLeast(0)
                    _timerState.value = _timerState.value.copy(remainingSeconds = nextSec)
                }
                if (_timerState.value.remainingSeconds == 0 && _timerState.value.running) {
                    val finished = _timerState.value
                    _timerState.value = finished.copy(running = false, remainingSeconds = finished.presetMinutes * 60)
                    saveFocusSession(finished.selectedSubjectId, finished.selectedSubjectName, finished.presetMinutes)
                }
            }
        }
    }

    fun resetTimer() {
        timerJob?.cancel()
        val current = _timerState.value
        _timerState.value = current.copy(
            remainingSeconds = current.presetMinutes * 60,
            running = false,
        )
    }

    fun saveCurrentFocusProgress() {
        val state = _timerState.value
        val mins = state.elapsedMinutes.coerceAtLeast(1)
        timerJob?.cancel()
        _timerState.value = state.copy(remainingSeconds = state.presetMinutes * 60, running = false)
        saveFocusSession(state.selectedSubjectId, state.selectedSubjectName, mins)
    }

    fun saveFocusSession(subjectId: String, subjectName: String, minutes: Int) {
        viewModelScope.launch {
            val res = repository.logFocusSession(subjectId, subjectName, minutes, todayString())
            if (res.isSuccess) {
                _messages.tryEmit("أحسنت! تم تسجيل جلسة تركيز لمدة $minutes دقيقة.")
            } else {
                _messages.tryEmit("تعذر تسجيل جلسة التركيز.")
            }
        }
    }

    fun deleteFocusSession(sessionId: String) {
        viewModelScope.launch {
            repository.deleteFocusSession(sessionId)
        }
    }

    override fun onCleared() {
        super.onCleared()
        timerJob?.cancel()
    }

    private companion object {
        const val TAG = "BacViewModel"
    }
}
