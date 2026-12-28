package com.example.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.ListAlt
import androidx.compose.material.icons.filled.Publish
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.data.AttemptStatus
import com.example.data.Course
import com.example.data.ExamAttempt
import com.example.data.ExamItem
import com.example.data.ExamQuestion
import com.example.data.ExamQuestionType
import com.example.data.ExamStatus
import com.example.ui.theme.AccentAmber
import com.example.ui.theme.AccentEmerald
import com.example.ui.theme.AccentRose
import com.example.ui.theme.VioletPrimary
import java.util.Locale

@Composable
internal fun ManageExamsContent(
    exams: List<ExamItem>,
    attempts: List<ExamAttempt>,
    courses: List<Course>,
    selectedQuestions: List<ExamQuestion>,
    onSelectExamForQuestions: (String) -> Unit,
    onCreateExam: (
        title: String,
        courseId: String,
        courseTitle: String,
        instructions: String,
        durationMinutes: Int,
        passMark: Double,
        maxAttempts: Int,
        autoPublish: Boolean,
        publishNow: Boolean
    ) -> Unit,
    onUpdateExamStatus: (ExamItem, ExamStatus) -> Unit,
    onDeleteExam: (String) -> Unit,
    onAddQuestion: (
        exam: ExamItem,
        type: ExamQuestionType,
        prompt: String,
        options: List<String>,
        correctAnswer: String,
        marks: Double
    ) -> Unit,
    onDeleteQuestion: (examId: String, questionId: String) -> Unit,
    onGradeAttempt: (ExamAttempt, Double, String, Boolean) -> Unit
) {
    var showCreateDialog by remember { mutableStateOf(false) }
    var managingExam by remember { mutableStateOf<ExamItem?>(null) }
    var deleteCandidate by remember { mutableStateOf<ExamItem?>(null) }
    var gradingAttempt by remember { mutableStateOf<ExamAttempt?>(null) }

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text("Exam Management", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                Text(
                    "${exams.size} exams • ${attempts.count { it.status == AttemptStatus.SUBMITTED.raw }} pending review",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Button(
                onClick = { showCreateDialog = true },
                modifier = Modifier.testTag("create_exam_button")
            ) {
                Icon(Icons.Filled.Add, contentDescription = null)
                Spacer(Modifier.width(6.dp))
                Text("New Exam")
            }
        }

        if (exams.isEmpty()) {
            EmptyExamState(
                title = "No exams created yet",
                subtitle = "Create an exam, add questions, and publish it for your students."
            )
        } else {
            exams.forEach { exam ->
                val status = ExamStatus.fromRaw(exam.status)
                Card(
                    modifier = Modifier.fillMaxWidth().testTag("manage_exam_${exam.id}"),
                    shape = RoundedCornerShape(18.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(exam.title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                                Text(
                                    "${exam.courseTitle.ifBlank { "General" }} • ${exam.durationMinutes} min • ${exam.questionCount} Qs • ${formatMarks(exam.totalMarks)} pts",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            ExamStatusPill(
                                label = status.label,
                                color = when (status) {
                                    ExamStatus.PUBLISHED -> AccentEmerald
                                    ExamStatus.SCHEDULED -> VioletPrimary
                                    ExamStatus.CLOSED -> AccentRose
                                    ExamStatus.DRAFT -> AccentAmber
                                }
                            )
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            OutlinedButton(
                                onClick = {
                                    onSelectExamForQuestions(exam.id)
                                    managingExam = exam
                                },
                                modifier = Modifier.testTag("manage_questions_${exam.id}")
                            ) {
                                Icon(Icons.Filled.ListAlt, contentDescription = null)
                                Spacer(Modifier.width(4.dp))
                                Text("Questions")
                            }
                            if (status != ExamStatus.PUBLISHED) {
                                Button(
                                    onClick = { onUpdateExamStatus(exam, ExamStatus.PUBLISHED) },
                                    modifier = Modifier.testTag("publish_exam_${exam.id}")
                                ) {
                                    Icon(Icons.Filled.Publish, contentDescription = null)
                                    Spacer(Modifier.width(4.dp))
                                    Text("Publish")
                                }
                            } else {
                                OutlinedButton(
                                    onClick = { onUpdateExamStatus(exam, ExamStatus.CLOSED) },
                                    modifier = Modifier.testTag("close_exam_${exam.id}")
                                ) {
                                    Text("Close")
                                }
                            }
                            Spacer(Modifier.weight(1f))
                            IconButton(
                                onClick = { deleteCandidate = exam },
                                modifier = Modifier.testTag("delete_exam_${exam.id}")
                            ) {
                                Icon(Icons.Filled.Delete, contentDescription = "Delete exam", tint = AccentRose)
                            }
                        }
                    }
                }
            }
        }

        Spacer(Modifier.height(8.dp))
        HorizontalDivider()
        Spacer(Modifier.height(4.dp))

        Text("Student Submissions", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
        val reviewable = attempts.filter { it.status != AttemptStatus.IN_PROGRESS.raw }
        if (reviewable.isEmpty()) {
            Text(
                "No submitted attempts yet.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        } else {
            reviewable.forEach { attempt ->
                val aStatus = AttemptStatus.fromRaw(attempt.status)
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(attempt.examTitle, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                            Text(
                                "${attempt.studentName.ifBlank { "Student" }} • ${formatMarks(attempt.obtainedMarks)}/${formatMarks(attempt.totalMarks)} pts",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                aStatus.label,
                                style = MaterialTheme.typography.labelSmall,
                                color = if (aStatus == AttemptStatus.PUBLISHED) AccentEmerald else AccentAmber
                            )
                        }
                        OutlinedButton(
                            onClick = { gradingAttempt = attempt },
                            modifier = Modifier.testTag("grade_attempt_${attempt.id}")
                        ) {
                            Icon(Icons.Filled.Edit, contentDescription = null)
                            Spacer(Modifier.width(4.dp))
                            Text(if (aStatus == AttemptStatus.PUBLISHED) "Update" else "Grade")
                        }
                    }
                }
            }
        }
    }

    if (showCreateDialog) {
        CreateExamDialog(
            courses = courses,
            onDismiss = { showCreateDialog = false },
            onConfirm = { title, courseId, courseTitle, instructions, duration, passMark, maxAttempts, autoPublish, publishNow ->
                onCreateExam(title, courseId, courseTitle, instructions, duration, passMark, maxAttempts, autoPublish, publishNow)
                showCreateDialog = false
            }
        )
    }

    managingExam?.let { currentExam ->
        val freshExam = exams.firstOrNull { it.id == currentExam.id } ?: currentExam
        ManageQuestionsDialog(
            exam = freshExam,
            questions = selectedQuestions,
            onDismiss = { managingExam = null },
            onAddQuestion = { type, prompt, opts, correct, marks ->
                onAddQuestion(freshExam, type, prompt, opts, correct, marks)
            },
            onDeleteQuestion = { qId -> onDeleteQuestion(freshExam.id, qId) }
        )
    }

    deleteCandidate?.let { exam ->
        AlertDialog(
            onDismissRequest = { deleteCandidate = null },
            title = { Text("Delete Exam?") },
            text = { Text("Remove \"${exam.title}\" from VistaMindora Exams?") },
            confirmButton = {
                Button(
                    onClick = {
                        onDeleteExam(exam.id)
                        deleteCandidate = null
                    },
                    modifier = Modifier.testTag("confirm_delete_exam")
                ) { Text("Delete") }
            },
            dismissButton = {
                TextButton(onClick = { deleteCandidate = null }) { Text("Cancel") }
            }
        )
    }

    gradingAttempt?.let { attempt ->
        GradeAttemptDialog(
            attempt = attempt,
            onDismiss = { gradingAttempt = null },
            onSave = { marks, feedback, publishNow ->
                onGradeAttempt(attempt, marks, feedback, publishNow)
                gradingAttempt = null
            }
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun CreateExamDialog(
    courses: List<Course>,
    onDismiss: () -> Unit,
    onConfirm: (String, String, String, String, Int, Double, Int, Boolean, Boolean) -> Unit
) {
    var title by remember { mutableStateOf("") }
    var selectedCourseId by remember { mutableStateOf("") }
    var selectedCourseTitle by remember { mutableStateOf("General") }
    var courseDropdownOpen by remember { mutableStateOf(false) }
    var instructions by remember { mutableStateOf("") }
    var durationText by remember { mutableStateOf("30") }
    var passMarkText by remember { mutableStateOf("50") }
    var maxAttemptsText by remember { mutableStateOf("1") }
    var autoPublish by remember { mutableStateOf(true) }
    var publishNow by remember { mutableStateOf(true) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Create New Exam") },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 440.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text("Exam Title") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("exam_title_input")
                )
                ExposedDropdownMenuBox(
                    expanded = courseDropdownOpen,
                    onExpandedChange = { courseDropdownOpen = !courseDropdownOpen }
                ) {
                    OutlinedTextField(
                        value = selectedCourseTitle,
                        onValueChange = {},
                        readOnly = true,
                        label = { Text("Course") },
                        trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = courseDropdownOpen) },
                        modifier = Modifier.menuAnchor().fillMaxWidth()
                    )
                    ExposedDropdownMenu(
                        expanded = courseDropdownOpen,
                        onDismissRequest = { courseDropdownOpen = false }
                    ) {
                        DropdownMenuItem(
                            text = { Text("General") },
                            onClick = {
                                selectedCourseId = ""
                                selectedCourseTitle = "General"
                                courseDropdownOpen = false
                            }
                        )
                        courses.forEach { c ->
                            DropdownMenuItem(
                                text = { Text(c.title) },
                                onClick = {
                                    selectedCourseId = c.id
                                    selectedCourseTitle = c.title
                                    courseDropdownOpen = false
                                }
                            )
                        }
                    }
                }
                OutlinedTextField(
                    value = instructions,
                    onValueChange = { instructions = it },
                    label = { Text("Instructions") },
                    maxLines = 3,
                    modifier = Modifier.fillMaxWidth()
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = durationText,
                        onValueChange = { durationText = it.filter(Char::isDigit) },
                        label = { Text("Min") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = passMarkText,
                        onValueChange = { passMarkText = it },
                        label = { Text("Pass") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = maxAttemptsText,
                        onValueChange = { maxAttemptsText = it.filter(Char::isDigit) },
                        label = { Text("Tries") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Auto-publish objective grades", style = MaterialTheme.typography.bodySmall)
                    Switch(checked = autoPublish, onCheckedChange = { autoPublish = it })
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Publish immediately", style = MaterialTheme.typography.bodySmall)
                    Switch(checked = publishNow, onCheckedChange = { publishNow = it })
                }
            }
        },
        confirmButton = {
            Button(
                enabled = title.trim().length >= 3,
                onClick = {
                    onConfirm(
                        title.trim(),
                        selectedCourseId,
                        selectedCourseTitle,
                        instructions.trim(),
                        durationText.toIntOrNull()?.coerceIn(1, 600) ?: 30,
                        passMarkText.toDoubleOrNull()?.coerceAtLeast(0.0) ?: 50.0,
                        maxAttemptsText.toIntOrNull()?.coerceIn(1, 20) ?: 1,
                        autoPublish,
                        publishNow
                    )
                },
                modifier = Modifier.testTag("save_exam_button")
            ) { Text("Create") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ManageQuestionsDialog(
    exam: ExamItem,
    questions: List<ExamQuestion>,
    onDismiss: () -> Unit,
    onAddQuestion: (ExamQuestionType, String, List<String>, String, Double) -> Unit,
    onDeleteQuestion: (String) -> Unit
) {
    var type by remember { mutableStateOf(ExamQuestionType.MCQ) }
    var prompt by remember { mutableStateOf("") }
    var optionsRaw by remember { mutableStateOf("") }
    var correctAnswer by remember { mutableStateOf("") }
    var marksText by remember { mutableStateOf("1") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Questions: ${exam.title}") },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 460.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    "${questions.size} questions • Total ${formatMarks(exam.totalMarks)} pts",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                questions.forEachIndexed { idx, q ->
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    "${idx + 1}. ${q.prompt}",
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.Medium
                                )
                                Text(
                                    "${ExamQuestionType.fromRaw(q.type).label} • ${formatMarks(q.marks)} pts",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            IconButton(onClick = { onDeleteQuestion(q.id) }) {
                                Icon(Icons.Filled.Delete, contentDescription = "Remove question", tint = AccentRose)
                            }
                        }
                    }
                }

                HorizontalDivider()
                Text("Add Question", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    ExamQuestionType.entries.forEach { qt ->
                        FilterChip(
                            selected = type == qt,
                            onClick = { type = qt },
                            label = { Text(qt.label) }
                        )
                    }
                }
                OutlinedTextField(
                    value = prompt,
                    onValueChange = { prompt = it },
                    label = { Text("Question Prompt") },
                    maxLines = 3,
                    modifier = Modifier.fillMaxWidth().testTag("question_prompt_input")
                )
                if (type == ExamQuestionType.MCQ) {
                    OutlinedTextField(
                        value = optionsRaw,
                        onValueChange = { optionsRaw = it },
                        label = { Text("Options (one per line)") },
                        minLines = 3,
                        maxLines = 5,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
                if (type == ExamQuestionType.TRUE_FALSE) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(
                            selected = !correctAnswer.equals("False", ignoreCase = true),
                            onClick = { correctAnswer = "True" },
                            label = { Text("Correct: True") }
                        )
                        FilterChip(
                            selected = correctAnswer.equals("False", ignoreCase = true),
                            onClick = { correctAnswer = "False" },
                            label = { Text("Correct: False") }
                        )
                    }
                } else if (type == ExamQuestionType.MCQ) {
                    OutlinedTextField(
                        value = correctAnswer,
                        onValueChange = { correctAnswer = it },
                        label = { Text("Exact Correct Option") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
                OutlinedTextField(
                    value = marksText,
                    onValueChange = { marksText = it },
                    label = { Text("Marks") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Button(
                    enabled = prompt.trim().length >= 3,
                    onClick = {
                        val opts = optionsRaw.lines().map { it.trim() }.filter { it.isNotBlank() }
                        val ans = if (type == ExamQuestionType.TRUE_FALSE && correctAnswer.isBlank()) "True" else correctAnswer
                        onAddQuestion(type, prompt, opts, ans, marksText.toDoubleOrNull() ?: 1.0)
                        prompt = ""
                        optionsRaw = ""
                        correctAnswer = ""
                    },
                    modifier = Modifier.fillMaxWidth().testTag("add_question_button")
                ) {
                    Icon(Icons.Filled.Add, contentDescription = null)
                    Spacer(Modifier.width(6.dp))
                    Text("Add Question")
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Done") } }
    )
}

@Composable
private fun GradeAttemptDialog(
    attempt: ExamAttempt,
    onDismiss: () -> Unit,
    onSave: (Double, String, Boolean) -> Unit
) {
    var marksText by remember { mutableStateOf(formatMarks(attempt.obtainedMarks)) }
    var feedback by remember { mutableStateOf(attempt.feedback) }
    var publishNow by remember { mutableStateOf(true) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Grade Submission") },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 420.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text("${attempt.examTitle}\nStudent: ${attempt.studentName.ifBlank { "Student" }}", style = MaterialTheme.typography.bodySmall)
                if (attempt.answers.isNotEmpty()) {
                    Text("Submitted Answers (${attempt.answers.size}):", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold)
                    attempt.answers.entries.take(8).forEachIndexed { i, (_, value) ->
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                "Q${i + 1}: ${value.ifBlank { "(blank)" }}",
                                style = MaterialTheme.typography.bodySmall,
                                modifier = Modifier.padding(8.dp)
                            )
                        }
                    }
                }
                OutlinedTextField(
                    value = marksText,
                    onValueChange = { marksText = it },
                    label = { Text("Obtained Marks (out of ${formatMarks(attempt.totalMarks)})") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = feedback,
                    onValueChange = { feedback = it },
                    label = { Text("Instructor Feedback") },
                    maxLines = 4,
                    modifier = Modifier.fillMaxWidth()
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Publish result to student", style = MaterialTheme.typography.bodySmall)
                    Switch(checked = publishNow, onCheckedChange = { publishNow = it })
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onSave(marksText.toDoubleOrNull() ?: attempt.obtainedMarks, feedback, publishNow)
                },
                modifier = Modifier.testTag("save_grade_button")
            ) { Text(if (publishNow) "Publish Grade" else "Save Draft") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}

internal fun formatMarks(value: Double): String =
    if (value % 1.0 == 0.0) value.toInt().toString() else String.format(Locale.US, "%.1f", value)
