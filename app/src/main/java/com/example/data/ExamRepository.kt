package com.example.data

import android.content.Context
import com.example.R
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import kotlin.math.round

class ExamRepository(private val db: FirebaseFirestore) {

    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private val auth = Firebase.auth

    private fun requireUid(): String =
        auth.currentUser?.uid ?: throw IllegalStateException("Please sign in to access Exams.")

    private fun displayName(): String =
        auth.currentUser?.displayName?.takeIf { it.isNotBlank() }
            ?: auth.currentUser?.email?.substringBefore("@")
            ?: "Learner"

    fun observeExams(isStaff: Boolean): Flow<List<ExamItem>> = flow {
        val base = db.collection("exams")
        val query = if (isStaff) {
            base
        } else {
            base.whereIn("status", listOf("SCHEDULED", "PUBLISHED", "CLOSED"))
        }
        emitAll(
            query.snapshots()
                .map { snap ->
                    snap.documents
                        .mapNotNull { it.toExamItem() }
                        .sortedByDescending { it.updatedAtMs }
                }
                .catch { e ->
                    if (e is CancellationException) throw e
                    emit(emptyList())
                }
        )
    }

    fun observeAttempts(isStaff: Boolean): Flow<List<ExamAttempt>> = flow {
        val uid = auth.currentUser?.uid ?: run {
            emit(emptyList())
            return@flow
        }
        val query = if (isStaff) {
            db.collection("exam_attempts")
        } else {
            db.collection("exam_attempts").whereEqualTo("studentId", uid)
        }
        emitAll(
            query.snapshots()
                .map { snap ->
                    snap.documents
                        .mapNotNull { it.toExamAttempt() }
                        .sortedByDescending { it.updatedAtMs }
                }
                .catch { e ->
                    if (e is CancellationException) throw e
                    emit(emptyList())
                }
        )
    }

    fun observeQuestions(examId: String): Flow<List<ExamQuestion>> = flow {
        if (examId.isBlank()) {
            emit(emptyList())
            return@flow
        }
        emitAll(
            db.collection("exams").document(examId).collection("questions")
                .snapshots()
                .map { snap ->
                    snap.documents
                        .mapNotNull { it.toExamQuestion() }
                        .sortedBy { it.sortOrder }
                }
                .catch { e ->
                    if (e is CancellationException) throw e
                    emit(emptyList())
                }
        )
    }

    suspend fun createExam(
        title: String,
        courseId: String,
        courseTitle: String,
        instructions: String,
        durationMinutes: Int,
        passMark: Double,
        maxAttempts: Int,
        autoPublish: Boolean,
        publishNow: Boolean
    ): Result<String> = runCatching {
        val uid = requireUid()
        val cleanTitle = title.trim()
        require(cleanTitle.length >= 3) { "Exam title must be at least 3 characters." }

        val ref = db.collection("exams").document()
        val data = hashMapOf(
            "title" to cleanTitle.take(140),
            "courseId" to courseId.trim().take(128),
            "courseTitle" to courseTitle.trim().ifBlank { "General" }.take(120),
            "instructorName" to displayName().take(80),
            "instructions" to instructions.trim().take(1000),
            "durationMinutes" to durationMinutes.coerceIn(1, 600),
            "totalMarks" to 0.0,
            "passMark" to passMark.coerceIn(0.0, 10000.0),
            "maxAttempts" to maxAttempts.coerceIn(1, 20),
            "questionCount" to 0,
            "status" to if (publishNow) ExamStatus.PUBLISHED.raw else ExamStatus.DRAFT.raw,
            "autoPublishResults" to autoPublish,
            "createdByUid" to uid,
            "createdAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp()
        )
        ref.set(data).await()
        ref.id
    }

    suspend fun updateExamStatus(exam: ExamItem, status: ExamStatus): Result<Unit> = runCatching {
        requireUid()
        db.collection("exams").document(exam.id).update(
            mapOf(
                "status" to status.raw,
                "updatedAt" to FieldValue.serverTimestamp()
            )
        ).await()
    }

    suspend fun deleteExam(examId: String): Result<Unit> = runCatching {
        requireUid()
        db.collection("exams").document(examId).delete().await()
    }

    suspend fun addQuestion(
        exam: ExamItem,
        type: ExamQuestionType,
        prompt: String,
        options: List<String>,
        correctAnswer: String,
        marks: Double
    ): Result<Unit> = runCatching {
        requireUid()
        val cleanPrompt = prompt.trim()
        require(cleanPrompt.length >= 3) { "Question prompt must be at least 3 characters." }
        val cleanMarks = marks.coerceIn(0.25, 1000.0)
        val cleanOptions = options.map { it.trim() }.filter { it.isNotBlank() }.take(8)
        val cleanCorrect = when (type) {
            ExamQuestionType.TRUE_FALSE -> if (correctAnswer.equals("false", ignoreCase = true)) "False" else "True"
            else -> correctAnswer.trim().take(500)
        }

        val qRef = db.collection("exams").document(exam.id).collection("questions").document()
        val qData = hashMapOf(
            "examId" to exam.id,
            "type" to type.raw,
            "prompt" to cleanPrompt.take(1500),
            "options" to if (type == ExamQuestionType.MCQ) cleanOptions else emptyList(),
            "correctAnswer" to cleanCorrect,
            "marks" to cleanMarks,
            "sortOrder" to (exam.questionCount + 1).coerceAtMost(1000),
            "createdAt" to FieldValue.serverTimestamp()
        )
        qRef.set(qData).await()
        recalcExamTotals(exam.id)
    }

    suspend fun deleteQuestion(examId: String, questionId: String): Result<Unit> = runCatching {
        requireUid()
        db.collection("exams").document(examId).collection("questions").document(questionId).delete().await()
        recalcExamTotals(examId)
    }

    private suspend fun recalcExamTotals(examId: String) {
        val snap = db.collection("exams").document(examId).collection("questions").get().await()
        val total = snap.documents.sumOf { it.getDouble("marks") ?: 0.0 }
        db.collection("exams").document(examId).update(
            mapOf(
                "questionCount" to snap.size(),
                "totalMarks" to total,
                "updatedAt" to FieldValue.serverTimestamp()
            )
        ).await()
    }

    suspend fun startOrResumeAttempt(
        exam: ExamItem,
        existingAttempts: List<ExamAttempt>
    ): Result<ExamAttempt> = runCatching {
        val uid = requireUid()
        val active = existingAttempts.firstOrNull {
            it.examId == exam.id && it.studentId == uid && it.status == AttemptStatus.IN_PROGRESS.raw
        }
        if (active != null) {
            return@runCatching active
        }
        require(exam.status == ExamStatus.PUBLISHED.raw) { "This exam is not open for attempts." }
        val used = existingAttempts.count { it.examId == exam.id && it.studentId == uid }
        require(used < exam.maxAttempts) { "You have used all attempts for this exam." }

        val now = System.currentTimeMillis()
        val expires = now + (exam.durationMinutes.coerceAtLeast(1) * 60_000L)
        val ref = db.collection("exam_attempts").document()
        val data = hashMapOf(
            "examId" to exam.id,
            "examTitle" to exam.title.take(140),
            "studentId" to uid,
            "studentName" to displayName().take(80),
            "answers" to emptyMap<String, String>(),
            "status" to AttemptStatus.IN_PROGRESS.raw,
            "obtainedMarks" to 0.0,
            "totalMarks" to exam.totalMarks,
            "percentage" to 0.0,
            "passed" to false,
            "feedback" to "",
            "startedAtMs" to now,
            "expiresAtMs" to expires,
            "updatedAt" to FieldValue.serverTimestamp()
        )
        ref.set(data).await()
        ExamAttempt(
            id = ref.id,
            examId = exam.id,
            examTitle = exam.title,
            studentId = uid,
            studentName = displayName(),
            answers = emptyMap(),
            status = AttemptStatus.IN_PROGRESS.raw,
            totalMarks = exam.totalMarks,
            startedAtMs = now,
            expiresAtMs = expires,
            updatedAtMs = now
        )
    }

    suspend fun saveAttemptProgress(attemptId: String, answers: Map<String, String>): Result<Unit> = runCatching {
        requireUid()
        db.collection("exam_attempts").document(attemptId).update(
            mapOf(
                "answers" to answers,
                "updatedAt" to FieldValue.serverTimestamp()
            )
        ).await()
    }

    suspend fun submitAttempt(
        attempt: ExamAttempt,
        exam: ExamItem,
        questions: List<ExamQuestion>,
        answers: Map<String, String>
    ): Result<ExamAttempt> = runCatching {
        requireUid()
        var total = 0.0
        var obtained = 0.0
        var needsManual = false

        questions.forEach { q ->
            total += q.marks
            val given = answers[q.id].orEmpty().trim()
            val qType = ExamQuestionType.fromRaw(q.type)
            if (qType == ExamQuestionType.MCQ || qType == ExamQuestionType.TRUE_FALSE) {
                if (q.correctAnswer.isNotBlank() && given.equals(q.correctAnswer.trim(), ignoreCase = true)) {
                    obtained += q.marks
                }
            } else {
                needsManual = true
            }
        }
        val pct = if (total > 0) round((obtained / total) * 1000.0) / 10.0 else 0.0
        val passThreshold = if (exam.passMark <= total) exam.passMark else (total * (exam.passMark / 100.0))
        val passed = obtained >= passThreshold
        val finalStatus = if (!needsManual && exam.autoPublishResults) {
            AttemptStatus.PUBLISHED.raw
        } else {
            AttemptStatus.SUBMITTED.raw
        }

        db.collection("exam_attempts").document(attempt.id).update(
            mapOf(
                "answers" to answers,
                "status" to finalStatus,
                "obtainedMarks" to obtained,
                "totalMarks" to total,
                "percentage" to pct,
                "passed" to passed,
                "updatedAt" to FieldValue.serverTimestamp()
            )
        ).await()

        attempt.copy(
            answers = answers,
            status = finalStatus,
            obtainedMarks = obtained,
            totalMarks = total,
            percentage = pct,
            passed = passed
        )
    }

    suspend fun gradeAndPublishAttempt(
        attempt: ExamAttempt,
        obtainedMarks: Double,
        feedback: String,
        passMark: Double,
        publishNow: Boolean
    ): Result<Unit> = runCatching {
        requireUid()
        val safeObtained = obtainedMarks.coerceIn(0.0, attempt.totalMarks.coerceAtLeast(obtainedMarks))
        val pct = if (attempt.totalMarks > 0) round((safeObtained / attempt.totalMarks) * 1000.0) / 10.0 else 0.0
        val threshold = if (passMark <= attempt.totalMarks) passMark else (attempt.totalMarks * (passMark / 100.0))
        val passed = safeObtained >= threshold

        db.collection("exam_attempts").document(attempt.id).update(
            mapOf(
                "obtainedMarks" to safeObtained,
                "percentage" to pct,
                "passed" to passed,
                "feedback" to feedback.trim().take(1000),
                "status" to if (publishNow) AttemptStatus.PUBLISHED.raw else AttemptStatus.GRADED.raw,
                "updatedAt" to FieldValue.serverTimestamp()
            )
        ).await()
    }

    private fun DocumentSnapshot.toExamItem(): ExamItem? {
        val title = getString("title") ?: return null
        return ExamItem(
            id = id,
            title = title,
            courseId = getString("courseId").orEmpty(),
            courseTitle = getString("courseTitle").orEmpty(),
            instructorName = getString("instructorName").orEmpty(),
            instructions = getString("instructions").orEmpty(),
            durationMinutes = (getLong("durationMinutes") ?: 30L).toInt(),
            totalMarks = getDouble("totalMarks") ?: 0.0,
            passMark = getDouble("passMark") ?: 50.0,
            maxAttempts = (getLong("maxAttempts") ?: 1L).toInt(),
            questionCount = (getLong("questionCount") ?: 0L).toInt(),
            status = getString("status") ?: ExamStatus.DRAFT.raw,
            autoPublishResults = getBoolean("autoPublishResults") ?: true,
            createdByUid = getString("createdByUid").orEmpty(),
            createdAtMs = getTimestamp("createdAt")?.toDate()?.time ?: 0L,
            updatedAtMs = getTimestamp("updatedAt")?.toDate()?.time ?: 0L
        )
    }

    private fun DocumentSnapshot.toExamQuestion(): ExamQuestion? {
        val prompt = getString("prompt") ?: return null
        @Suppress("UNCHECKED_CAST")
        val opts = (get("options") as? List<*>)?.mapNotNull { it?.toString() } ?: emptyList()
        return ExamQuestion(
            id = id,
            examId = getString("examId").orEmpty(),
            type = getString("type") ?: ExamQuestionType.MCQ.raw,
            prompt = prompt,
            options = opts,
            correctAnswer = getString("correctAnswer").orEmpty(),
            marks = getDouble("marks") ?: 1.0,
            sortOrder = (getLong("sortOrder") ?: 0L).toInt(),
            createdAtMs = getTimestamp("createdAt")?.toDate()?.time ?: 0L
        )
    }

    private fun DocumentSnapshot.toExamAttempt(): ExamAttempt? {
        val examId = getString("examId") ?: return null
        @Suppress("UNCHECKED_CAST")
        val ansRaw = get("answers") as? Map<String, *>
        val ansMap = ansRaw?.entries?.associate { it.key to (it.value?.toString().orEmpty()) } ?: emptyMap()
        return ExamAttempt(
            id = id,
            examId = examId,
            examTitle = getString("examTitle").orEmpty(),
            studentId = getString("studentId").orEmpty(),
            studentName = getString("studentName").orEmpty(),
            answers = ansMap,
            status = getString("status") ?: AttemptStatus.SUBMITTED.raw,
            obtainedMarks = getDouble("obtainedMarks") ?: 0.0,
            totalMarks = getDouble("totalMarks") ?: 0.0,
            percentage = getDouble("percentage") ?: 0.0,
            passed = getBoolean("passed") ?: false,
            feedback = getString("feedback").orEmpty(),
            startedAtMs = getLong("startedAtMs") ?: 0L,
            expiresAtMs = getLong("expiresAtMs") ?: 0L,
            updatedAtMs = getTimestamp("updatedAt")?.toDate()?.time ?: 0L
        )
    }
}
