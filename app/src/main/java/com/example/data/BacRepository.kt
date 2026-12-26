package com.example.data

import android.content.Context
import com.example.R
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class BacRepository(private val db: FirebaseFirestore) {
    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private val auth = Firebase.auth

    private fun requireUserId(): String =
        auth.currentUser?.uid
            ?: throw IllegalStateException("User must be signed in with Google before accessing Firestore.")

    private fun todayDateString(): String =
        SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())

    private fun userDoc(uid: String) = db.collection("users").document(uid)

    private fun handleStreamError(uid: String, path: String, op: OperationType, error: Throwable) {
        val firestoreError = generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
        if (firestoreError == null && error is CancellationException) throw error
        val exceptionToLog = firestoreError ?: (error as? Exception)
        if (exceptionToLog != null && auth.currentUser?.uid == uid) {
            handleFirestoreError(exceptionToLog, op, path)
        }
    }

    // --- Real-time Observers ---

    fun observeProfile(uid: String): Flow<UserProfile?> = flow {
        val path = "users/$uid"
        emitAll(
            userDoc(uid)
                .snapshots()
                .map { snapshot ->
                    if (snapshot.exists()) {
                        snapshot.toObject(UserProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    } else null
                }
                .catch { error ->
                    handleStreamError(uid, path, OperationType.GET, error)
                    throw error
                }
        )
    }

    fun observeSubjects(uid: String): Flow<List<BacSubject>> = flow {
        val path = "users/$uid/subjects"
        emitAll(
            userDoc(uid).collection("subjects")
                .snapshots()
                .map { snap ->
                    snap.toObjects(BacSubject::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedWith(compareBy<BacSubject> { it.sortOrder }.thenBy { it.name })
                }
                .catch { error ->
                    handleStreamError(uid, path, OperationType.LIST, error)
                    throw error
                }
        )
    }

    fun observeChapters(uid: String): Flow<List<SubjectChapter>> = flow {
        val path = "users/$uid/chapters"
        emitAll(
            userDoc(uid).collection("chapters")
                .snapshots()
                .map { snap ->
                    snap.toObjects(SubjectChapter::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedWith(compareBy<SubjectChapter> { it.sortOrder }.thenBy { it.title })
                }
                .catch { error ->
                    handleStreamError(uid, path, OperationType.LIST, error)
                    throw error
                }
        )
    }

    fun observeTasks(uid: String): Flow<List<StudyTask>> = flow {
        val path = "users/$uid/tasks"
        emitAll(
            userDoc(uid).collection("tasks")
                .snapshots()
                .map { snap ->
                    snap.toObjects(StudyTask::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedWith(
                            compareBy<StudyTask> { it.completed }
                                .thenBy {
                                    when (it.priorityEnum) {
                                        TaskPriority.HIGH -> 0
                                        TaskPriority.MEDIUM -> 1
                                        TaskPriority.LOW -> 2
                                    }
                                }
                                .thenBy { it.dueDate.ifBlank { "9999-99-99" } }
                        )
                }
                .catch { error ->
                    handleStreamError(uid, path, OperationType.LIST, error)
                    throw error
                }
        )
    }

    fun observeSchedule(uid: String): Flow<List<ScheduleBlock>> = flow {
        val path = "users/$uid/timetable"
        emitAll(
            userDoc(uid).collection("timetable")
                .snapshots()
                .map { snap ->
                    snap.toObjects(ScheduleBlock::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedWith(compareBy<ScheduleBlock> { it.dayOfWeek }.thenBy { it.startTime })
                }
                .catch { error ->
                    handleStreamError(uid, path, OperationType.LIST, error)
                    throw error
                }
        )
    }

    fun observeSessions(uid: String): Flow<List<FocusSession>> = flow {
        val path = "users/$uid/sessions"
        emitAll(
            userDoc(uid).collection("sessions")
                .snapshots()
                .map { snap ->
                    snap.toObjects(FocusSession::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt?.seconds ?: 0L }
                }
                .catch { error ->
                    handleStreamError(uid, path, OperationType.LIST, error)
                    throw error
                }
        )
    }

    // --- Profile Mutations ---

    suspend fun ensureProfileExists(displayNameHint: String): Result<Unit> {
        var path = "users/${auth.currentUser?.uid ?: "unauthenticated"}"
        return try {
            val uid = requireUserId()
            val ref = userDoc(uid)
            path = ref.path
            val snap = ref.get().await()
            if (!snap.exists()) {
                val safeName = displayNameHint.trim().ifBlank { "طالب البكالوريا" }.take(80)
                val payload = mapOf(
                    "displayName" to safeName,
                    "stream" to BacStream.SCIENCES.name,
                    "bacExamDate" to "2027-06-14",
                    "dailyGoalMinutes" to 180L,
                    "darkMode" to false,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
                ref.set(payload).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun updateProfile(
        displayName: String? = null,
        stream: BacStream? = null,
        bacExamDate: String? = null,
        dailyGoalMinutes: Long? = null,
        darkMode: Boolean? = null,
    ): Result<Unit> {
        var path = "users/${auth.currentUser?.uid ?: "unauthenticated"}"
        return try {
            val uid = requireUserId()
            val ref = userDoc(uid)
            path = ref.path
            val updates = mutableMapOf<String, Any>(
                "updatedAt" to FieldValue.serverTimestamp()
            )
            displayName?.let {
                val clean = it.trim().ifBlank { "طالب البكالوريا" }.take(80)
                updates["displayName"] = clean
            }
            stream?.let { updates["stream"] = it.name }
            bacExamDate?.let {
                require(Regex("^[0-9]{4}-[0-9]{2}-[0-9]{2}$").matches(it)) { "صيغة التاريخ غير صالحة" }
                updates["bacExamDate"] = it
            }
            dailyGoalMinutes?.let {
                updates["dailyGoalMinutes"] = it.coerceIn(15L, 720L)
            }
            darkMode?.let { updates["darkMode"] = it }
            ref.update(updates).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    // --- Seed Official Stream Subjects & Chapters ---

    suspend fun seedStreamSubjects(stream: BacStream, existingSubjectsCount: Int): Result<Unit> {
        var path = "users/${auth.currentUser?.uid ?: "unauthenticated"}/subjects"
        return try {
            val uid = requireUserId()
            val presets = BacStreamPresets.subjectsFor(stream)
            val batch = db.batch()
            val subjectsCol = userDoc(uid).collection("subjects")
            val chaptersCol = userDoc(uid).collection("chapters")
            path = subjectsCol.path

            presets.forEachIndexed { sIdx, preset ->
                val subjectRef = subjectsCol.document()
                val subjectPayload = mapOf(
                    "name" to preset.name.take(60),
                    "coefficient" to preset.coefficient.coerceIn(1, 15).toLong(),
                    "colorHex" to preset.colorHex,
                    "targetGrade" to 16.0,
                    "expectedGrade" to 12.0,
                    "sortOrder" to (existingSubjectsCount + sIdx).coerceIn(0, 100).toLong(),
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
                batch.set(subjectRef, subjectPayload)

                preset.chapters.forEachIndexed { cIdx, title ->
                    val chapterRef = chaptersCol.document()
                    val chapterPayload = mapOf(
                        "subjectId" to subjectRef.id,
                        "title" to title.take(120),
                        "status" to ChapterStatus.TODO.name,
                        "note" to "",
                        "sortOrder" to cIdx.coerceIn(0, 500).toLong(),
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp(),
                    )
                    batch.set(chapterRef, chapterPayload)
                }
            }
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    // --- Subjects CRUD ---

    suspend fun addSubject(
        name: String,
        coefficient: Int,
        colorHex: String,
        targetGrade: Double,
        expectedGrade: Double,
        sortOrder: Int,
    ): Result<Unit> {
        var path = "users/${auth.currentUser?.uid ?: "unauthenticated"}/subjects"
        return try {
            val uid = requireUserId()
            val cleanName = name.trim().take(60)
            require(cleanName.isNotEmpty()) { "يرجى إدخال اسم المادة" }
            val ref = userDoc(uid).collection("subjects").document()
            path = ref.path
            val payload = mapOf(
                "name" to cleanName,
                "coefficient" to coefficient.coerceIn(1, 15).toLong(),
                "colorHex" to if (Regex("^#[0-9A-Fa-f]{6}$").matches(colorHex)) colorHex else "#0F5C4D",
                "targetGrade" to targetGrade.coerceIn(0.0, 20.0),
                "expectedGrade" to expectedGrade.coerceIn(0.0, 20.0),
                "sortOrder" to sortOrder.coerceIn(0, 100).toLong(),
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp(),
            )
            ref.set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun updateSubject(
        subjectId: String,
        name: String,
        coefficient: Int,
        colorHex: String,
        targetGrade: Double,
        expectedGrade: Double,
    ): Result<Unit> {
        var path = "users/${auth.currentUser?.uid ?: "unauthenticated"}/subjects/$subjectId"
        return try {
            val uid = requireUserId()
            require(subjectId.isNotBlank())
            val cleanName = name.trim().take(60)
            require(cleanName.isNotEmpty()) { "يرجى إدخال اسم المادة" }
            val ref = userDoc(uid).collection("subjects").document(subjectId)
            path = ref.path
            ref.update(
                mapOf(
                    "name" to cleanName,
                    "coefficient" to coefficient.coerceIn(1, 15).toLong(),
                    "colorHex" to if (Regex("^#[0-9A-Fa-f]{6}$").matches(colorHex)) colorHex else "#0F5C4D",
                    "targetGrade" to targetGrade.coerceIn(0.0, 20.0),
                    "expectedGrade" to expectedGrade.coerceIn(0.0, 20.0),
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun updateSubjectExpectedGrade(subjectId: String, expectedGrade: Double): Result<Unit> {
        var path = "users/${auth.currentUser?.uid ?: "unauthenticated"}/subjects/$subjectId"
        return try {
            val uid = requireUserId()
            require(subjectId.isNotBlank())
            val ref = userDoc(uid).collection("subjects").document(subjectId)
            path = ref.path
            ref.update(
                mapOf(
                    "expectedGrade" to expectedGrade.coerceIn(0.0, 20.0),
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteSubject(subjectId: String, chapterIds: List<String>): Result<Unit> {
        var path = "users/${auth.currentUser?.uid ?: "unauthenticated"}/subjects/$subjectId"
        return try {
            val uid = requireUserId()
            require(subjectId.isNotBlank())
            val batch = db.batch()
            val subjectRef = userDoc(uid).collection("subjects").document(subjectId)
            path = subjectRef.path
            batch.delete(subjectRef)
            chapterIds.forEach { cid ->
                if (cid.isNotBlank()) {
                    batch.delete(userDoc(uid).collection("chapters").document(cid))
                }
            }
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    // --- Chapters CRUD ---

    suspend fun addChapter(subjectId: String, title: String, note: String, sortOrder: Int): Result<Unit> {
        var path = "users/${auth.currentUser?.uid ?: "unauthenticated"}/chapters"
        return try {
            val uid = requireUserId()
            require(subjectId.isNotBlank())
            val cleanTitle = title.trim().take(120)
            require(cleanTitle.isNotEmpty()) { "يرجى إدخال عنوان الدرس" }
            val ref = userDoc(uid).collection("chapters").document()
            path = ref.path
            val payload = mapOf(
                "subjectId" to subjectId,
                "title" to cleanTitle,
                "status" to ChapterStatus.TODO.name,
                "note" to note.trim().take(500),
                "sortOrder" to sortOrder.coerceIn(0, 500).toLong(),
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp(),
            )
            ref.set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun updateChapter(chapterId: String, title: String? = null, status: ChapterStatus? = null, note: String? = null): Result<Unit> {
        var path = "users/${auth.currentUser?.uid ?: "unauthenticated"}/chapters/$chapterId"
        return try {
            val uid = requireUserId()
            require(chapterId.isNotBlank())
            val ref = userDoc(uid).collection("chapters").document(chapterId)
            path = ref.path
            val updates = mutableMapOf<String, Any>(
                "updatedAt" to FieldValue.serverTimestamp()
            )
            title?.let {
                val clean = it.trim().take(120)
                require(clean.isNotEmpty()) { "عنوان الدرس لا يمكن أن يكون فارغاً" }
                updates["title"] = clean
            }
            status?.let { updates["status"] = it.name }
            note?.let { updates["note"] = it.trim().take(500) }
            ref.update(updates).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteChapter(chapterId: String): Result<Unit> {
        var path = "users/${auth.currentUser?.uid ?: "unauthenticated"}/chapters/$chapterId"
        return try {
            val uid = requireUserId()
            require(chapterId.isNotBlank())
            val ref = userDoc(uid).collection("chapters").document(chapterId)
            path = ref.path
            ref.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    // --- Tasks CRUD ---

    suspend fun addTask(
        title: String,
        subjectId: String,
        subjectName: String,
        priority: TaskPriority,
        dueDate: String,
    ): Result<Unit> {
        var path = "users/${auth.currentUser?.uid ?: "unauthenticated"}/tasks"
        return try {
            val uid = requireUserId()
            val cleanTitle = title.trim().take(140)
            require(cleanTitle.isNotEmpty()) { "يرجى إدخال عنوان المهمة" }
            val safeDueDate = if (Regex("^[0-9]{4}-[0-9]{2}-[0-9]{2}$").matches(dueDate.trim())) dueDate.trim() else ""
            val ref = userDoc(uid).collection("tasks").document()
            path = ref.path
            val payload = mapOf(
                "title" to cleanTitle,
                "subjectId" to subjectId.take(128),
                "subjectName" to subjectName.trim().take(60),
                "priority" to priority.name,
                "dueDate" to safeDueDate,
                "completed" to false,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp(),
            )
            ref.set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun toggleTaskCompleted(taskId: String, completed: Boolean): Result<Unit> {
        var path = "users/${auth.currentUser?.uid ?: "unauthenticated"}/tasks/$taskId"
        return try {
            val uid = requireUserId()
            require(taskId.isNotBlank())
            val ref = userDoc(uid).collection("tasks").document(taskId)
            path = ref.path
            ref.update(
                mapOf(
                    "completed" to completed,
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteTask(taskId: String): Result<Unit> {
        var path = "users/${auth.currentUser?.uid ?: "unauthenticated"}/tasks/$taskId"
        return try {
            val uid = requireUserId()
            require(taskId.isNotBlank())
            val ref = userDoc(uid).collection("tasks").document(taskId)
            path = ref.path
            ref.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    // --- Weekly Timetable CRUD ---

    suspend fun addScheduleBlock(
        dayOfWeek: Int,
        startTime: String,
        endTime: String,
        subjectId: String,
        subjectName: String,
        sessionType: SessionType,
        colorHex: String,
    ): Result<Unit> {
        var path = "users/${auth.currentUser?.uid ?: "unauthenticated"}/timetable"
        return try {
            val uid = requireUserId()
            val cleanSubjectName = subjectName.trim().take(60)
            require(cleanSubjectName.isNotEmpty()) { "يرجى اختيار أو كتابة اسم المادة" }
            val timeRegex = Regex("^([01][0-9]|2[0-3]):[0-5][0-9]$")
            require(timeRegex.matches(startTime) && timeRegex.matches(endTime)) { "صيغة الوقت غير صالحة (HH:mm)" }
            val ref = userDoc(uid).collection("timetable").document()
            path = ref.path
            val payload = mapOf(
                "dayOfWeek" to dayOfWeek.coerceIn(1, 7).toLong(),
                "startTime" to startTime,
                "endTime" to endTime,
                "subjectId" to subjectId.take(128),
                "subjectName" to cleanSubjectName,
                "sessionType" to sessionType.name,
                "colorHex" to if (Regex("^#[0-9A-Fa-f]{6}$").matches(colorHex)) colorHex else "#0F5C4D",
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp(),
            )
            ref.set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteScheduleBlock(blockId: String): Result<Unit> {
        var path = "users/${auth.currentUser?.uid ?: "unauthenticated"}/timetable/$blockId"
        return try {
            val uid = requireUserId()
            require(blockId.isNotBlank())
            val ref = userDoc(uid).collection("timetable").document(blockId)
            path = ref.path
            ref.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    // --- Focus Sessions ---

    suspend fun logFocusSession(
        subjectId: String,
        subjectName: String,
        durationMinutes: Int,
        sessionDate: String = todayDateString(),
    ): Result<Unit> {
        var path = "users/${auth.currentUser?.uid ?: "unauthenticated"}/sessions"
        return try {
            val uid = requireUserId()
            val ref = userDoc(uid).collection("sessions").document()
            path = ref.path
            val safeName = subjectName.trim().ifBlank { "تركيز عام" }.take(60)
            val safeDate = if (Regex("^[0-9]{4}-[0-9]{2}-[0-9]{2}$").matches(sessionDate)) sessionDate else todayDateString()
            val payload = mapOf(
                "subjectId" to subjectId.take(128),
                "subjectName" to safeName,
                "durationMinutes" to durationMinutes.coerceIn(1, 240).toLong(),
                "sessionDate" to safeDate,
                "createdAt" to FieldValue.serverTimestamp(),
            )
            ref.set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteFocusSession(sessionId: String): Result<Unit> {
        var path = "users/${auth.currentUser?.uid ?: "unauthenticated"}/sessions/$sessionId"
        return try {
            val uid = requireUserId()
            require(sessionId.isNotBlank())
            val ref = userDoc(uid).collection("sessions").document(sessionId)
            path = ref.path
            ref.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }
}
