package com.example.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.ExamAttempt
import com.example.data.ExamItem
import com.example.data.ExamQuestion
import com.example.data.ExamQuestionType
import com.example.data.ExamRepository
import com.example.data.ExamStatus
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

@OptIn(ExperimentalCoroutinesApi::class)
class ExamViewModel(
    private val repo: ExamRepository,
    isStaff: Boolean
) : ViewModel() {

    private val _isStaff = MutableStateFlow(isStaff)

    val exams: StateFlow<List<ExamItem>> = _isStaff
        .flatMapLatest { repo.observeExams(it) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val attempts: StateFlow<List<ExamAttempt>> = _isStaff
        .flatMapLatest { repo.observeAttempts(it) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private val _selectedExamId = MutableStateFlow("")
    val selectedExamId: StateFlow<String> = _selectedExamId.asStateFlow()

    val selectedQuestions: StateFlow<List<ExamQuestion>> = _selectedExamId
        .flatMapLatest { id -> if (id.isBlank()) flowOf(emptyList()) else repo.observeQuestions(id) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private val _activeAttempt = MutableStateFlow<ExamAttempt?>(null)
    val activeAttempt: StateFlow<ExamAttempt?> = _activeAttempt.asStateFlow()

    private val _activeResult = MutableStateFlow<ExamAttempt?>(null)
    val activeResult: StateFlow<ExamAttempt?> = _activeResult.asStateFlow()

    private val _events = MutableSharedFlow<String>(extraBufferCapacity = 10)
    val events: SharedFlow<String> = _events.asSharedFlow()

    fun updateStaffAccess(isStaff: Boolean) {
        if (_isStaff.value != isStaff) {
            _isStaff.value = isStaff
        }
    }

    fun selectExamForQuestions(examId: String) {
        _selectedExamId.value = examId
    }

    fun clearActiveSession() {
        _activeAttempt.value = null
        _activeResult.value = null
    }

    fun openResult(attempt: ExamAttempt) {
        _activeResult.value = attempt
    }

    fun startOrResumeExam(exam: ExamItem) {
        viewModelScope.launch {
            _selectedExamId.value = exam.id
            repo.startOrResumeAttempt(exam, attempts.value)
                .onSuccess { attempt -> _activeAttempt.value = attempt }
                .onFailure { _events.tryEmit(it.message ?: "Unable to start exam.") }
        }
    }

    fun saveProgress(attemptId: String, answers: Map<String, String>) {
        viewModelScope.launch {
            repo.saveAttemptProgress(attemptId, answers)
                .onSuccess { _events.tryEmit("Answers saved.") }
                .onFailure { _events.tryEmit(it.message ?: "Failed to save progress.") }
        }
    }

    fun submitExam(attempt: ExamAttempt, exam: ExamItem, answers: Map<String, String>) {
        viewModelScope.launch {
            repo.submitAttempt(attempt, exam, selectedQuestions.value, answers)
                .onSuccess { submitted ->
                    _activeAttempt.value = null
                    _activeResult.value = submitted
                    _events.tryEmit("Exam submitted successfully.")
                }
                .onFailure { _events.tryEmit(it.message ?: "Submission failed.") }
        }
    }

    fun createExam(
        title: String,
        courseId: String,
        courseTitle: String,
        instructions: String,
        durationMinutes: Int,
        passMark: Double,
        maxAttempts: Int,
        autoPublish: Boolean,
        publishNow: Boolean
    ) {
        viewModelScope.launch {
            repo.createExam(title, courseId, courseTitle, instructions, durationMinutes, passMark, maxAttempts, autoPublish, publishNow)
                .onSuccess { newId ->
                    _selectedExamId.value = newId
                    _events.tryEmit("Exam created.")
                }
                .onFailure { _events.tryEmit(it.message ?: "Could not create exam.") }
        }
    }

    fun updateExamStatus(exam: ExamItem, status: ExamStatus) {
        viewModelScope.launch {
            repo.updateExamStatus(exam, status)
                .onSuccess { _events.tryEmit("Exam status updated to ${status.label}.") }
                .onFailure { _events.tryEmit(it.message ?: "Status update failed.") }
        }
    }

    fun deleteExam(examId: String) {
        viewModelScope.launch {
            repo.deleteExam(examId)
                .onSuccess {
                    if (_selectedExamId.value == examId) _selectedExamId.value = ""
                    _events.tryEmit("Exam deleted.")
                }
                .onFailure { _events.tryEmit(it.message ?: "Delete failed.") }
        }
    }

    fun addQuestion(
        exam: ExamItem,
        type: ExamQuestionType,
        prompt: String,
        options: List<String>,
        correctAnswer: String,
        marks: Double
    ) {
        viewModelScope.launch {
            repo.addQuestion(exam, type, prompt, options, correctAnswer, marks)
                .onSuccess { _events.tryEmit("Question added.") }
                .onFailure { _events.tryEmit(it.message ?: "Could not add question.") }
        }
    }

    fun deleteQuestion(examId: String, questionId: String) {
        viewModelScope.launch {
            repo.deleteQuestion(examId, questionId)
                .onSuccess { _events.tryEmit("Question removed.") }
                .onFailure { _events.tryEmit(it.message ?: "Could not delete question.") }
        }
    }

    fun gradeAttempt(attempt: ExamAttempt, obtainedMarks: Double, feedback: String, publishNow: Boolean) {
        viewModelScope.launch {
            val examPass = exams.value.firstOrNull { it.id == attempt.examId }?.passMark ?: 50.0
            repo.gradeAndPublishAttempt(attempt, obtainedMarks, feedback, examPass, publishNow)
                .onSuccess { _events.tryEmit(if (publishNow) "Result published." else "Grade saved.") }
                .onFailure { _events.tryEmit(it.message ?: "Grading failed.") }
        }
    }
}
