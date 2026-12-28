package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.Assignment
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Flag
import androidx.compose.material.icons.filled.HourglassTop
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Quiz
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.School
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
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
import com.example.ui.theme.AccentSky
import com.example.ui.theme.VioletContainer
import com.example.ui.theme.VioletPrimary
import kotlinx.coroutines.delay
import java.util.Locale

private enum class ExamTabFilter(val label: String, val tag: String) {
    AVAILABLE("Available", "exam_tab_available"),
    COMPLETED("Completed", "exam_tab_completed"),
    RESULTS("Results", "exam_tab_results"),
    MANAGE("Manage", "exam_tab_manage")
}

@Composable
fun ExamsScreen(
    myUid: String,
    isStaff: Boolean,
    courses: List<Course>,
    exams: List<ExamItem>,
    attempts: List<ExamAttempt>,
    selectedQuestions: List<ExamQuestion>,
    activeAttempt: ExamAttempt?,
    activeResult: ExamAttempt?,
    onStartOrResume: (ExamItem) -> Unit,
    onSelectExamForQuestions: (String) -> Unit,
    onSaveProgress: (attemptId: String, answers: Map<String, String>) -> Unit,
    onSubmitExam: (attempt: ExamAttempt, exam: ExamItem, answers: Map<String, String>) -> Unit,
    onOpenResult: (ExamAttempt) -> Unit,
    onCloseSession: () -> Unit,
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
    if (activeAttempt != null) {
        val exam = exams.firstOrNull { it.id == activeAttempt.examId }
            ?: ExamItem(id = activeAttempt.examId, title = activeAttempt.examTitle, totalMarks = activeAttempt.totalMarks)
        TakeExamView(
            attempt = activeAttempt,
            exam = exam,
            questions = selectedQuestions,
            onBack = onCloseSession,
            onSaveProgress = { ans -> onSaveProgress(activeAttempt.id, ans) },
            onSubmit = { ans -> onSubmitExam(activeAttempt, exam, ans) }
        )
        return
    }

    if (activeResult != null) {
        ExamResultView(
            attempt = activeResult,
            onBack = onCloseSession
        )
        return
    }

    var filter by remember { mutableStateOf(ExamTabFilter.AVAILABLE) }
    val myAttempts = remember(attempts, myUid) { attempts.filter { it.studentId == myUid } }
    val availableExams = remember(exams) {
        exams.filter { it.status in setOf(ExamStatus.PUBLISHED.raw, ExamStatus.SCHEDULED.raw, ExamStatus.CLOSED.raw) }
    }
    val completedExamIds = remember(myAttempts) {
        myAttempts.filter { it.status != AttemptStatus.IN_PROGRESS.raw }.map { it.examId }.toSet()
    }
    val completedExams = remember(exams, completedExamIds) {
        exams.filter { it.id in completedExamIds }
    }
    val filters = remember(isStaff) {
        buildList {
            add(ExamTabFilter.AVAILABLE)
            add(ExamTabFilter.COMPLETED)
            add(ExamTabFilter.RESULTS)
            if (isStaff) add(ExamTabFilter.MANAGE)
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .widthIn(max = 920.dp)
            .padding(horizontal = 16.dp)
    ) {
        Spacer(Modifier.height(12.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text("Exams", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                Text(
                    "Take timed assessments, track submissions, and view results.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(VioletContainer),
                contentAlignment = Alignment.Center
            ) {
                Icon(Icons.Filled.Quiz, contentDescription = null, tint = VioletPrimary)
            }
        }

        Spacer(Modifier.height(12.dp))
        ExamsSummaryStrip(
            availableCount = availableExams.count { it.status == ExamStatus.PUBLISHED.raw },
            completedCount = completedExams.size,
            publishedResultsCount = myAttempts.count { it.status == AttemptStatus.PUBLISHED.raw }
        )

        Spacer(Modifier.height(12.dp))
        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            items(filters) { tab ->
                FilterChip(
                    selected = filter == tab,
                    onClick = { filter = tab },
                    label = { Text(tab.label) },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = VioletContainer,
                        selectedLabelColor = VioletPrimary
                    ),
                    modifier = Modifier.testTag(tab.tag)
                )
            }
        }

        Spacer(Modifier.height(12.dp))
        LazyColumn(
            modifier = Modifier.weight(1f).fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            contentPadding = PaddingValues(bottom = 24.dp)
        ) {
            when (filter) {
                ExamTabFilter.AVAILABLE -> {
                    if (availableExams.isEmpty()) {
                        item {
                            EmptyExamState(
                                title = "No exams available right now",
                                subtitle = if (isStaff) {
                                    "Switch to the Manage tab to create and publish your first exam."
                                } else {
                                    "Your instructors will publish upcoming exams here."
                                }
                            )
                        }
                    } else {
                        items(availableExams, key = { it.id }) { exam ->
                            ExamOverviewCard(
                                exam = exam,
                                attemptsForExam = myAttempts.filter { it.examId == exam.id },
                                onStartOrResume = { onStartOrResume(exam) },
                                onViewResult = onOpenResult
                            )
                        }
                    }
                }

                ExamTabFilter.COMPLETED -> {
                    if (completedExams.isEmpty()) {
                        item {
                            EmptyExamState(
                                title = "No completed exams yet",
                                subtitle = "Finished exams will appear here for quick reference."
                            )
                        }
                    } else {
                        items(completedExams, key = { it.id }) { exam ->
                            ExamOverviewCard(
                                exam = exam,
                                attemptsForExam = myAttempts.filter { it.examId == exam.id },
                                onStartOrResume = { onStartOrResume(exam) },
                                onViewResult = onOpenResult
                            )
                        }
                    }
                }

                ExamTabFilter.RESULTS -> {
                    val submitted = myAttempts.filter { it.status != AttemptStatus.IN_PROGRESS.raw }
                    if (submitted.isEmpty()) {
                        item {
                            EmptyExamState(
                                title = "No results yet",
                                subtitle = "Submit an exam to view auto-graded or instructor-published results."
                            )
                        }
                    } else {
                        items(submitted, key = { it.id }) { attempt ->
                            ResultSummaryCard(attempt = attempt, onClick = { onOpenResult(attempt) })
                        }
                    }
                }

                ExamTabFilter.MANAGE -> {
                    item {
                        ManageExamsContent(
                            exams = exams,
                            attempts = attempts,
                            courses = courses,
                            selectedQuestions = selectedQuestions,
                            onSelectExamForQuestions = onSelectExamForQuestions,
                            onCreateExam = onCreateExam,
                            onUpdateExamStatus = onUpdateExamStatus,
                            onDeleteExam = onDeleteExam,
                            onAddQuestion = onAddQuestion,
                            onDeleteQuestion = onDeleteQuestion,
                            onGradeAttempt = onGradeAttempt
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ExamsSummaryStrip(
    availableCount: Int,
    completedCount: Int,
    publishedResultsCount: Int
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        ExamMetricTile("Open", "$availableCount", VioletPrimary, Modifier.weight(1f))
        ExamMetricTile("Completed", "$completedCount", AccentSky, Modifier.weight(1f))
        ExamMetricTile("Results", "$publishedResultsCount", AccentEmerald, Modifier.weight(1f))
    }
}

@Composable
private fun ExamMetricTile(
    label: String,
    value: String,
    accent: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 1.dp,
        border = BorderStroke(1.dp, accent.copy(alpha = 0.18f))
    ) {
        Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)) {
            Text(value, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, color = accent)
            Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun ExamOverviewCard(
    exam: ExamItem,
    attemptsForExam: List<ExamAttempt>,
    onStartOrResume: () -> Unit,
    onViewResult: (ExamAttempt) -> Unit
) {
    val status = ExamStatus.fromRaw(exam.status)
    val inProgress = attemptsForExam.firstOrNull { it.status == AttemptStatus.IN_PROGRESS.raw }
    val latestDone = attemptsForExam.firstOrNull { it.status != AttemptStatus.IN_PROGRESS.raw }
    val usedAttempts = attemptsForExam.size
    val canStart = status == ExamStatus.PUBLISHED && (inProgress != null || usedAttempts < exam.maxAttempts)

    Card(
        modifier = Modifier.fillMaxWidth().testTag("exam_card_${exam.id}"),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    exam.courseTitle.ifBlank { "General" },
                    style = MaterialTheme.typography.labelMedium,
                    color = VioletPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                ExamStatusPill(
                    label = when {
                        inProgress != null -> "In Progress"
                        else -> status.label
                    },
                    color = when {
                        inProgress != null -> AccentAmber
                        status == ExamStatus.PUBLISHED -> AccentEmerald
                        status == ExamStatus.SCHEDULED -> AccentSky
                        else -> AccentRose
                    }
                )
            }

            Text(exam.title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            if (exam.instructorName.isNotBlank()) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Filled.School, contentDescription = null, modifier = Modifier.size(16.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
                    Spacer(Modifier.width(6.dp))
                    Text(exam.instructorName, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                MetaChip(Icons.Filled.Timer, "${exam.durationMinutes} min")
                MetaChip(Icons.Filled.Assignment, "${exam.questionCount} Qs")
                Text(
                    "Pass ${formatMarks(exam.passMark)} • ${usedAttempts}/${exam.maxAttempts} tries",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.align(Alignment.CenterVertically)
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (canStart) {
                    Button(
                        onClick = onStartOrResume,
                        modifier = Modifier.weight(1f).testTag("start_exam_${exam.id}")
                    ) {
                        Icon(Icons.Filled.PlayArrow, contentDescription = null)
                        Spacer(Modifier.width(6.dp))
                        Text(if (inProgress != null) "Resume Exam" else "Start Exam")
                    }
                }
                if (latestDone != null) {
                    OutlinedButton(
                        onClick = { onViewResult(latestDone) },
                        modifier = Modifier.weight(1f).testTag("view_result_${exam.id}")
                    ) {
                        Text(if (latestDone.status == AttemptStatus.PUBLISHED.raw) "View Result" else "Pending Review")
                    }
                }
                if (!canStart && latestDone == null) {
                    Text(
                        if (status == ExamStatus.CLOSED) "This exam is closed." else "No attempts remaining.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}

@Composable
private fun ResultSummaryCard(attempt: ExamAttempt, onClick: () -> Unit) {
    val status = AttemptStatus.fromRaw(attempt.status)
    val published = status == AttemptStatus.PUBLISHED
    Card(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth().testTag("result_card_${attempt.id}"),
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(modifier = Modifier.weight(1f), verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .clip(CircleShape)
                        .background(
                            when {
                                !published -> AccentAmber.copy(alpha = 0.14f)
                                attempt.passed -> AccentEmerald.copy(alpha = 0.14f)
                                else -> AccentRose.copy(alpha = 0.14f)
                            }
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = if (published) Icons.Filled.CheckCircle else Icons.Filled.HourglassTop,
                        contentDescription = null,
                        tint = when {
                            !published -> AccentAmber
                            attempt.passed -> AccentEmerald
                            else -> AccentRose
                        }
                    )
                }
                Spacer(Modifier.width(12.dp))
                Column {
                    Text(attempt.examTitle, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                    Text(
                        if (published) "${formatMarks(attempt.obtainedMarks)} / ${formatMarks(attempt.totalMarks)} pts (${attempt.percentage}%)"
                        else "Submitted — awaiting instructor review",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            ExamStatusPill(
                label = if (published) (if (attempt.passed) "Passed" else "Failed") else "Pending",
                color = when {
                    !published -> AccentAmber
                    attempt.passed -> AccentEmerald
                    else -> AccentRose
                }
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun TakeExamView(
    attempt: ExamAttempt,
    exam: ExamItem,
    questions: List<ExamQuestion>,
    onBack: () -> Unit,
    onSaveProgress: (Map<String, String>) -> Unit,
    onSubmit: (Map<String, String>) -> Unit
) {
    BackHandler(onBack = onBack)

    val answers = remember(attempt.id) {
        mutableStateMapOf<String, String>().apply { putAll(attempt.answers) }
    }
    val flagged = remember(attempt.id) { mutableStateMapOf<String, Boolean>() }
    var currentIndex by remember(attempt.id) { mutableIntStateOf(0) }
    var showSubmitConfirm by remember { mutableStateOf(false) }
    var submittedByTimer by remember(attempt.id) { mutableStateOf(false) }
    var remainingMs by remember(attempt.id) {
        mutableLongStateOf((attempt.expiresAtMs - System.currentTimeMillis()).coerceAtLeast(0L))
    }

    LaunchedEffect(attempt.id, attempt.expiresAtMs) {
        if (attempt.expiresAtMs <= 0L) return@LaunchedEffect
        while (remainingMs > 0L) {
            delay(1000L)
            remainingMs = (attempt.expiresAtMs - System.currentTimeMillis()).coerceAtLeast(0L)
        }
        if (!submittedByTimer && questions.isNotEmpty()) {
            submittedByTimer = true
            onSubmit(answers.toMap())
        }
    }

    val safeIndex = currentIndex.coerceIn(0, (questions.size - 1).coerceAtLeast(0))
    val currentQuestion = questions.getOrNull(safeIndex)
    val answeredCount = questions.count { !answers[it.id].isNullOrBlank() }
    val lowTime = remainingMs in 1..60_000L

    Column(
        modifier = Modifier
            .fillMaxSize()
            .widthIn(max = 920.dp)
            .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            IconButton(onClick = onBack, modifier = Modifier.testTag("exit_exam_button")) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back to exams")
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(exam.title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text("$answeredCount of ${questions.size} answered", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = (if (lowTime) AccentRose else VioletPrimary).copy(alpha = 0.14f)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.Filled.Timer, contentDescription = "Remaining time", tint = if (lowTime) AccentRose else VioletPrimary, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text(
                        formatCountdown(remainingMs),
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                        color = if (lowTime) AccentRose else VioletPrimary
                    )
                }
            }
        }

        if (questions.isNotEmpty()) {
            LinearProgressIndicator(
                progress = { answeredCount.toFloat() / questions.size.toFloat() },
                modifier = Modifier.fillMaxWidth().height(6.dp).clip(RoundedCornerShape(4.dp)),
                color = VioletPrimary
            )
            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                itemsIndexed(questions) { idx, q ->
                    val isCurrent = idx == safeIndex
                    val isAnswered = !answers[q.id].isNullOrBlank()
                    val isFlagged = flagged[q.id] == true
                    Surface(
                        onClick = { currentIndex = idx },
                        shape = RoundedCornerShape(10.dp),
                        color = when {
                            isCurrent -> VioletPrimary
                            isFlagged -> AccentAmber.copy(alpha = 0.25f)
                            isAnswered -> AccentEmerald.copy(alpha = 0.2f)
                            else -> MaterialTheme.colorScheme.surfaceVariant
                        },
                        modifier = Modifier.size(48.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Text(
                                "${idx + 1}",
                                fontWeight = FontWeight.SemiBold,
                                color = if (isCurrent) Color.White else MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                }
            }
        }

        if (exam.instructions.isNotBlank()) {
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = VioletContainer.copy(alpha = 0.55f),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    exam.instructions,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.padding(10.dp)
                )
            }
        }

        if (currentQuestion == null) {
            Box(modifier = Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                EmptyExamState(
                    title = "No questions available yet",
                    subtitle = "Ask your instructor to add questions to this exam before submitting."
                )
            }
        } else {
            LazyColumn(
                modifier = Modifier.weight(1f).fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                item {
                    val qType = ExamQuestionType.fromRaw(currentQuestion.type)
                    Card(
                        shape = RoundedCornerShape(20.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(18.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text("Question ${safeIndex + 1} • ${qType.label}", style = MaterialTheme.typography.labelMedium, color = VioletPrimary)
                                ExamStatusPill("${formatMarks(currentQuestion.marks)} pts", VioletPrimary)
                            }
                            Text(currentQuestion.prompt, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)

                            when (qType) {
                                ExamQuestionType.MCQ -> {
                                    currentQuestion.options.forEach { option ->
                                        val selected = answers[currentQuestion.id] == option
                                        OptionChoiceRow(
                                            label = option,
                                            selected = selected,
                                            onClick = { answers[currentQuestion.id] = option }
                                        )
                                    }
                                }

                                ExamQuestionType.TRUE_FALSE -> {
                                    listOf("True", "False").forEach { option ->
                                        val selected = answers[currentQuestion.id] == option
                                        OptionChoiceRow(
                                            label = option,
                                            selected = selected,
                                            onClick = { answers[currentQuestion.id] = option }
                                        )
                                    }
                                }

                                ExamQuestionType.SHORT_ANSWER -> {
                                    OutlinedTextField(
                                        value = answers[currentQuestion.id].orEmpty(),
                                        onValueChange = { answers[currentQuestion.id] = it },
                                        label = { Text("Your short answer") },
                                        minLines = 2,
                                        maxLines = 4,
                                        modifier = Modifier.fillMaxWidth().testTag("short_answer_input")
                                    )
                                }

                                ExamQuestionType.ESSAY -> {
                                    OutlinedTextField(
                                        value = answers[currentQuestion.id].orEmpty(),
                                        onValueChange = { answers[currentQuestion.id] = it },
                                        label = { Text("Write your essay response") },
                                        minLines = 5,
                                        maxLines = 10,
                                        modifier = Modifier.fillMaxWidth().testTag("essay_answer_input")
                                    )
                                }
                            }
                        }
                    }
                }
            }

            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedButton(
                    onClick = {
                        val prev = flagged[currentQuestion.id] == true
                        flagged[currentQuestion.id] = !prev
                    },
                    modifier = Modifier.testTag("flag_question_button")
                ) {
                    Icon(
                        Icons.Filled.Flag,
                        contentDescription = null,
                        tint = if (flagged[currentQuestion.id] == true) AccentAmber else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(Modifier.width(4.dp))
                    Text(if (flagged[currentQuestion.id] == true) "Flagged" else "Flag")
                }
                OutlinedButton(
                    onClick = { onSaveProgress(answers.toMap()) },
                    modifier = Modifier.testTag("save_answer_button")
                ) {
                    Icon(Icons.Filled.Save, contentDescription = null)
                    Spacer(Modifier.width(4.dp))
                    Text("Save Answer")
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedButton(
                    enabled = safeIndex > 0,
                    onClick = { currentIndex = safeIndex - 1 },
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = null)
                    Spacer(Modifier.width(4.dp))
                    Text("Prev")
                }
                if (safeIndex < questions.lastIndex) {
                    Button(
                        onClick = { currentIndex = safeIndex + 1 },
                        modifier = Modifier.weight(1f).testTag("next_question_button")
                    ) {
                        Text("Next")
                        Spacer(Modifier.width(4.dp))
                        Icon(Icons.AutoMirrored.Filled.ArrowForward, contentDescription = null)
                    }
                } else {
                    Button(
                        onClick = { showSubmitConfirm = true },
                        modifier = Modifier.weight(1f).testTag("submit_exam_button")
                    ) {
                        Text("Submit Exam")
                    }
                }
            }
        }
    }

    if (showSubmitConfirm) {
        AlertDialog(
            onDismissRequest = { showSubmitConfirm = false },
            title = { Text("Submit Exam?") },
            text = { Text("You answered $answeredCount of ${questions.size} questions. Ready to submit?") },
            confirmButton = {
                Button(
                    onClick = {
                        showSubmitConfirm = false
                        onSubmit(answers.toMap())
                    },
                    modifier = Modifier.testTag("confirm_submit_exam")
                ) { Text("Submit") }
            },
            dismissButton = { TextButton(onClick = { showSubmitConfirm = false }) { Text("Review") } }
        )
    }
}

@Composable
private fun OptionChoiceRow(label: String, selected: Boolean, onClick: () -> Unit) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(14.dp),
        color = if (selected) VioletContainer.copy(alpha = 0.65f) else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f),
        border = BorderStroke(1.dp, if (selected) VioletPrimary else Color.Transparent),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            RadioButton(selected = selected, onClick = onClick)
            Spacer(Modifier.width(6.dp))
            Text(label, style = MaterialTheme.typography.bodyMedium)
        }
    }
}

@Composable
private fun ExamResultView(attempt: ExamAttempt, onBack: () -> Unit) {
    BackHandler(onBack = onBack)
    val published = attempt.status == AttemptStatus.PUBLISHED.raw
    val accent = when {
        !published -> AccentAmber
        attempt.passed -> AccentEmerald
        else -> AccentRose
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .widthIn(max = 720.dp)
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack, modifier = Modifier.testTag("result_back_button")) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back to exams")
            }
            Text("Exam Result", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
        }

        Card(
            shape = RoundedCornerShape(22.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(22.dp).fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Box(
                    modifier = Modifier.size(64.dp).clip(CircleShape).background(accent.copy(alpha = 0.14f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = if (published) Icons.Filled.CheckCircle else Icons.Filled.HourglassTop,
                        contentDescription = null,
                        tint = accent,
                        modifier = Modifier.size(34.dp)
                    )
                }
                Text(attempt.examTitle, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                ExamStatusPill(
                    label = when {
                        !published -> "Pending Review"
                        attempt.passed -> "Passed"
                        else -> "Not Passed"
                    },
                    color = accent
                )
                if (published) {
                    Text(
                        "${formatMarks(attempt.obtainedMarks)} / ${formatMarks(attempt.totalMarks)}",
                        style = MaterialTheme.typography.displaySmall,
                        fontWeight = FontWeight.ExtraBold,
                        color = accent
                    )
                    Text("${attempt.percentage}% score", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                } else {
                    Text(
                        "Your submission is saved. An instructor will review written responses and publish your final grade.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        if (attempt.feedback.isNotBlank()) {
            Card(
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = VioletContainer.copy(alpha = 0.5f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("Instructor Feedback", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold, color = VioletPrimary)
                    Text(attempt.feedback, style = MaterialTheme.typography.bodyMedium)
                }
            }
        }

        Button(
            onClick = onBack,
            modifier = Modifier.fillMaxWidth().testTag("done_result_button")
        ) {
            Text("Back to Exams")
        }
    }
}

@Composable
internal fun ExamStatusPill(label: String, color: Color) {
    Surface(
        shape = RoundedCornerShape(999.dp),
        color = color.copy(alpha = 0.14f)
    ) {
        Text(
            label,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.SemiBold,
            color = color,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
        )
    }
}

@Composable
private fun MetaChip(icon: androidx.compose.ui.graphics.vector.ImageVector, text: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Icon(icon, contentDescription = null, modifier = Modifier.size(15.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
        Spacer(Modifier.width(4.dp))
        Text(text, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
internal fun EmptyExamState(title: String, subtitle: String) {
    Surface(
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Icon(Icons.Filled.Quiz, contentDescription = null, tint = VioletPrimary, modifier = Modifier.size(36.dp))
            Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

private fun formatCountdown(ms: Long): String {
    val totalSec = (ms / 1000L).coerceAtLeast(0L)
    val hrs = totalSec / 3600L
    val mins = (totalSec % 3600L) / 60L
    val secs = totalSec % 60L
    return if (hrs > 0) String.format(Locale.US, "%d:%02d:%02d", hrs, mins, secs)
    else String.format(Locale.US, "%02d:%02d", mins, secs)
}
