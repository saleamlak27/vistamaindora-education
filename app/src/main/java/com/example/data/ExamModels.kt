package com.example.data

enum class ExamStatus(val raw: String, val label: String) {
    DRAFT("DRAFT", "Draft"),
    SCHEDULED("SCHEDULED", "Scheduled"),
    PUBLISHED("PUBLISHED", "Available"),
    CLOSED("CLOSED", "Closed");

    companion object {
        fun fromRaw(raw: String): ExamStatus =
            entries.firstOrNull { it.raw.equals(raw, ignoreCase = true) } ?: DRAFT
    }
}

enum class ExamQuestionType(val raw: String, val label: String) {
    MCQ("MCQ", "Multiple Choice"),
    TRUE_FALSE("TRUE_FALSE", "True / False"),
    SHORT_ANSWER("SHORT_ANSWER", "Short Answer"),
    ESSAY("ESSAY", "Essay");

    companion object {
        fun fromRaw(raw: String): ExamQuestionType =
            entries.firstOrNull { it.raw.equals(raw, ignoreCase = true) } ?: MCQ
    }
}

enum class AttemptStatus(val raw: String, val label: String) {
    IN_PROGRESS("IN_PROGRESS", "In Progress"),
    SUBMITTED("SUBMITTED", "Pending Review"),
    GRADED("GRADED", "Graded"),
    PUBLISHED("PUBLISHED", "Published");

    companion object {
        fun fromRaw(raw: String): AttemptStatus =
            entries.firstOrNull { it.raw.equals(raw, ignoreCase = true) } ?: SUBMITTED
    }
}

data class ExamItem(
    val id: String = "",
    val title: String = "",
    val courseId: String = "",
    val courseTitle: String = "",
    val instructorName: String = "",
    val instructions: String = "",
    val durationMinutes: Int = 30,
    val totalMarks: Double = 0.0,
    val passMark: Double = 50.0,
    val maxAttempts: Int = 1,
    val questionCount: Int = 0,
    val status: String = ExamStatus.DRAFT.raw,
    val autoPublishResults: Boolean = true,
    val createdByUid: String = "",
    val createdAtMs: Long = 0L,
    val updatedAtMs: Long = 0L
)

data class ExamQuestion(
    val id: String = "",
    val examId: String = "",
    val type: String = ExamQuestionType.MCQ.raw,
    val prompt: String = "",
    val options: List<String> = emptyList(),
    val correctAnswer: String = "",
    val marks: Double = 1.0,
    val sortOrder: Int = 0,
    val createdAtMs: Long = 0L
)

data class ExamAttempt(
    val id: String = "",
    val examId: String = "",
    val examTitle: String = "",
    val studentId: String = "",
    val studentName: String = "",
    val answers: Map<String, String> = emptyMap(),
    val status: String = AttemptStatus.IN_PROGRESS.raw,
    val obtainedMarks: Double = 0.0,
    val totalMarks: Double = 0.0,
    val percentage: Double = 0.0,
    val passed: Boolean = false,
    val feedback: String = "",
    val startedAtMs: Long = 0L,
    val expiresAtMs: Long = 0L,
    val updatedAtMs: Long = 0L
)
