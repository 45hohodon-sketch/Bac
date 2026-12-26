package com.example.data

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}

enum class BacStream(val labelAr: String) {
    SCIENCES("علوم تجريبية"),
    MATH("رياضيات"),
    TECH_MATH("تقني رياضي"),
    ECONOMICS("تسيير واقتصاد"),
    LITERATURE("آداب وفلسفة"),
    LANGUAGES("لغات أجنبية");

    companion object {
        fun fromRaw(raw: String): BacStream =
            entries.firstOrNull { it.name == raw } ?: SCIENCES
    }
}

enum class ChapterStatus(val labelAr: String) {
    TODO("لم يبدأ"),
    REVIEW("قيد المراجعة"),
    DONE("متقن");

    fun next(): ChapterStatus = when (this) {
        TODO -> REVIEW
        REVIEW -> DONE
        DONE -> TODO
    }

    companion object {
        fun fromRaw(raw: String): ChapterStatus =
            entries.firstOrNull { it.name == raw } ?: TODO
    }
}

enum class TaskPriority(val labelAr: String) {
    LOW("عادية"),
    MEDIUM("متوسطة"),
    HIGH("عاجلة");

    companion object {
        fun fromRaw(raw: String): TaskPriority =
            entries.firstOrNull { it.name == raw } ?: MEDIUM
    }
}

enum class SessionType(val labelAr: String) {
    MEMORIZE("حفظ وتلخيص"),
    EXERCISES("حل تمارين"),
    EXAMS("مواضيع وحوليات"),
    REVIEW("مراجعة عامة");

    companion object {
        fun fromRaw(raw: String): SessionType =
            entries.firstOrNull { it.name == raw } ?: REVIEW
    }
}

@Keep
@IgnoreExtraProperties
data class UserProfile(
    @DocumentId val id: String = "",
    val displayName: String = "",
    val stream: String = BacStream.SCIENCES.name,
    val bacExamDate: String = "2027-06-14",
    val dailyGoalMinutes: Long = 180L,
    val darkMode: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
) {
    val streamEnum: BacStream get() = BacStream.fromRaw(stream)
}

@Keep
@IgnoreExtraProperties
data class BacSubject(
    @DocumentId val id: String = "",
    val name: String = "",
    val coefficient: Long = 1L,
    val colorHex: String = "#0F5C4D",
    val targetGrade: Double = 16.0,
    val expectedGrade: Double = 12.0,
    val sortOrder: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class SubjectChapter(
    @DocumentId val id: String = "",
    val subjectId: String = "",
    val title: String = "",
    val status: String = ChapterStatus.TODO.name,
    val note: String = "",
    val sortOrder: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
) {
    val statusEnum: ChapterStatus get() = ChapterStatus.fromRaw(status)
}

@Keep
@IgnoreExtraProperties
data class StudyTask(
    @DocumentId val id: String = "",
    val title: String = "",
    val subjectId: String = "",
    val subjectName: String = "",
    val priority: String = TaskPriority.MEDIUM.name,
    val dueDate: String = "",
    val completed: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
) {
    val priorityEnum: TaskPriority get() = TaskPriority.fromRaw(priority)
}

@Keep
@IgnoreExtraProperties
data class ScheduleBlock(
    @DocumentId val id: String = "",
    val dayOfWeek: Long = 1L,
    val startTime: String = "08:00",
    val endTime: String = "09:30",
    val subjectId: String = "",
    val subjectName: String = "",
    val sessionType: String = SessionType.REVIEW.name,
    val colorHex: String = "#0F5C4D",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
) {
    val sessionTypeEnum: SessionType get() = SessionType.fromRaw(sessionType)
}

@Keep
@IgnoreExtraProperties
data class FocusSession(
    @DocumentId val id: String = "",
    val subjectId: String = "",
    val subjectName: String = "",
    val durationMinutes: Long = 25L,
    val sessionDate: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
)

val ARABIC_WEEK_DAYS: List<Pair<Int, String>> = listOf(
    1 to "السبت",
    2 to "الأحد",
    3 to "الإثنين",
    4 to "الثلاثاء",
    5 to "الأربعاء",
    6 to "الخميس",
    7 to "الجمعة",
)

val SUBJECT_COLOR_PALETTE: List<String> = listOf(
    "#0F5C4D",
    "#C47F17",
    "#B8503C",
    "#2A6F97",
    "#5E548E",
    "#3A7D44",
    "#9C6644",
    "#0077B6",
)
