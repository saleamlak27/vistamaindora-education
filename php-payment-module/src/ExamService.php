<?php
declare(strict_types=1);

require_once __DIR__ . '/Security.php';

/**
 * VistaMindora Education — Online Examination & Assessment Engine.
 * Server-controlled timing, RBAC, 7 question types, CSV import, auto & manual grading.
 */
final class ExamService
{
    public const QUESTION_TYPES = [
        'mcq' => 'Multiple Choice (Single)',
        'multiple_select' => 'Multiple Select',
        'true_false' => 'True / False',
        'fill_blank' => 'Fill in the Blank',
        'short_answer' => 'Short Answer',
        'essay' => 'Essay Question',
        'matching' => 'Matching Question',
    ];

    public const AUTO_GRADABLE_TYPES = ['mcq', 'multiple_select', 'true_false', 'fill_blank', 'matching'];

    public function __construct(private PDO $pdo) {}

    /** @return array<int, array<string, mixed>> */
    public function getCategories(): array
    {
        return $this->pdo->query('SELECT id, name, description FROM question_categories ORDER BY name ASC')->fetchAll();
    }

    /** @return array<int, array<string, mixed>> */
    public function getCoursesForActor(array $user): array
    {
        if (Security::isAdmin($user)) {
            return $this->pdo->query('SELECT id, title, instructor_id FROM courses ORDER BY title ASC')->fetchAll();
        }
        $stmt = $this->pdo->prepare('SELECT id, title, instructor_id FROM courses WHERE instructor_id = ? ORDER BY title ASC');
        $stmt->execute([(int) $user['id']]);
        return $stmt->fetchAll();
    }

    /** @return array<int, array<string, mixed>> */
    public function getInstructors(): array
    {
        return $this->pdo->query(
            "SELECT id, full_name, email, role FROM users
             WHERE role IN ('teacher', 'administrator', 'super_admin', 'admin')
             ORDER BY full_name ASC"
        )->fetchAll();
    }

    public function canManageExam(array $user, array $exam): bool
    {
        if (Security::isAdmin($user)) {
            return true;
        }
        return Security::isInstructor($user) && (int) $exam['instructor_id'] === (int) $user['id'];
    }

    /** @return array<string, mixed>|null */
    public function getExamById(int $examId): ?array
    {
        $stmt = $this->pdo->prepare(
            'SELECT e.*, c.title AS course_title, u.full_name AS instructor_name,
                    (SELECT COUNT(*) FROM exam_questions q WHERE q.exam_id = e.id) AS question_count
             FROM exams e
             JOIN courses c ON c.id = e.course_id
             JOIN users u ON u.id = e.instructor_id
             WHERE e.id = ? LIMIT 1'
        );
        $stmt->execute([$examId]);
        $row = $stmt->fetch();
        return $row ?: null;
    }

    /** @param array<string, mixed> $data */
    public function createExam(array $data, array $actor): int
    {
        $courseId = (int) ($data['course_id'] ?? 0);
        $instructorId = Security::isAdmin($actor)
            ? (int) ($data['instructor_id'] ?? $actor['id'])
            : (int) $actor['id'];

        $title = trim((string) ($data['title'] ?? ''));
        if ($title === '' || $courseId <= 0) {
            throw new RuntimeException('Examination title and course are required.');
        }

        // Verify instructor owns the course when non-admin
        if (!Security::isAdmin($actor)) {
            $cCheck = $this->pdo->prepare('SELECT instructor_id FROM courses WHERE id = ? LIMIT 1');
            $cCheck->execute([$courseId]);
            $cRow = $cCheck->fetch();
            if (!$cRow || (int) $cRow['instructor_id'] !== (int) $actor['id']) {
                throw new RuntimeException('You can only create examinations for your assigned courses.');
            }
        }

        $status = in_array((string) ($data['status'] ?? 'draft'), ['draft', 'scheduled', 'published', 'closed'], true)
            ? (string) $data['status'] : 'draft';
        $pubMode = in_array((string) ($data['result_publish_mode'] ?? 'manual'), ['immediate', 'manual'], true)
            ? (string) $data['result_publish_mode'] : 'manual';

        $stmt = $this->pdo->prepare(
            'INSERT INTO exams (
                course_id, instructor_id, title, subject, description, instructions,
                exam_date, start_time, end_time, duration_minutes, total_marks, pass_mark,
                max_attempts, status, result_publish_mode, show_answers_after_publish, shuffle_questions
             ) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)'
        );
        $stmt->execute([
            $courseId,
            $instructorId,
            substr($title, 0, 180),
            substr(trim((string) ($data['subject'] ?? '')), 0, 120) ?: null,
            trim((string) ($data['description'] ?? '')) ?: null,
            trim((string) ($data['instructions'] ?? '')) ?: null,
            trim((string) ($data['exam_date'] ?? '')) ?: null,
            self::normalizeDateTime((string) ($data['start_time'] ?? '')),
            self::normalizeDateTime((string) ($data['end_time'] ?? '')),
            max(1, min(600, (int) ($data['duration_minutes'] ?? 30))),
            max(0.0, (float) ($data['total_marks'] ?? 0)),
            max(0.0, (float) ($data['pass_mark'] ?? 50)),
            max(1, min(20, (int) ($data['max_attempts'] ?? 1))),
            $status,
            $pubMode,
            !empty($data['show_answers_after_publish']) ? 1 : 0,
            !empty($data['shuffle_questions']) ? 1 : 0,
        ]);
        return (int) $this->pdo->lastInsertId();
    }

    /** @param array<string, mixed> $data */
    public function updateExam(int $examId, array $data, array $actor): void
    {
        $exam = $this->getExamById($examId);
        if (!$exam || !$this->canManageExam($actor, $exam)) {
            throw new RuntimeException('You are not authorized to edit this examination.');
        }

        $instructorId = Security::isAdmin($actor)
            ? (int) ($data['instructor_id'] ?? $exam['instructor_id'])
            : (int) $exam['instructor_id'];
        $courseId = Security::isAdmin($actor)
            ? (int) ($data['course_id'] ?? $exam['course_id'])
            : (int) $exam['course_id'];
        $status = in_array((string) ($data['status'] ?? $exam['status']), ['draft', 'scheduled', 'published', 'closed'], true)
            ? (string) ($data['status'] ?? $exam['status']) : (string) $exam['status'];
        $pubMode = in_array((string) ($data['result_publish_mode'] ?? $exam['result_publish_mode']), ['immediate', 'manual'], true)
            ? (string) ($data['result_publish_mode'] ?? $exam['result_publish_mode']) : (string) $exam['result_publish_mode'];

        $stmt = $this->pdo->prepare(
            'UPDATE exams SET
                course_id = ?, instructor_id = ?, title = ?, subject = ?, description = ?, instructions = ?,
                exam_date = ?, start_time = ?, end_time = ?, duration_minutes = ?, pass_mark = ?,
                max_attempts = ?, status = ?, result_publish_mode = ?, show_answers_after_publish = ?, shuffle_questions = ?
             WHERE id = ?'
        );
        $stmt->execute([
            $courseId,
            $instructorId,
            substr(trim((string) ($data['title'] ?? $exam['title'])), 0, 180),
            substr(trim((string) ($data['subject'] ?? $exam['subject'] ?? '')), 0, 120) ?: null,
            trim((string) ($data['description'] ?? $exam['description'] ?? '')) ?: null,
            trim((string) ($data['instructions'] ?? $exam['instructions'] ?? '')) ?: null,
            trim((string) ($data['exam_date'] ?? $exam['exam_date'] ?? '')) ?: null,
            self::normalizeDateTime((string) ($data['start_time'] ?? $exam['start_time'] ?? '')),
            self::normalizeDateTime((string) ($data['end_time'] ?? $exam['end_time'] ?? '')),
            max(1, min(600, (int) ($data['duration_minutes'] ?? $exam['duration_minutes']))),
            max(0.0, (float) ($data['pass_mark'] ?? $exam['pass_mark'])),
            max(1, min(20, (int) ($data['max_attempts'] ?? $exam['max_attempts']))),
            $status,
            $pubMode,
            !empty($data['show_answers_after_publish']) ? 1 : 0,
            !empty($data['shuffle_questions']) ? 1 : 0,
            $examId,
        ]);
        $this->recalculateExamTotalMarks($examId);
    }

    public function deleteExam(int $examId, array $actor): void
    {
        $exam = $this->getExamById($examId);
        if (!$exam || !$this->canManageExam($actor, $exam)) {
            throw new RuntimeException('You are not authorized to delete this examination.');
        }
        $stmt = $this->pdo->prepare('DELETE FROM exams WHERE id = ?');
        $stmt->execute([$examId]);
    }

    public function recalculateExamTotalMarks(int $examId): float
    {
        $stmt = $this->pdo->prepare('SELECT COALESCE(SUM(marks), 0) FROM exam_questions WHERE exam_id = ?');
        $stmt->execute([$examId]);
        $total = (float) $stmt->fetchColumn();
        $upd = $this->pdo->prepare('UPDATE exams SET total_marks = ? WHERE id = ?');
        $upd->execute([$total, $examId]);
        return $total;
    }

    /**
     * @param array<string, mixed> $data
     * @param array<int, array{label?:string,text:string,match_target?:string,is_correct:bool}> $options
     */
    public function addQuestion(array $data, array $options, array $actor): int
    {
        $examId = !empty($data['exam_id']) ? (int) $data['exam_id'] : null;
        if ($examId !== null) {
            $exam = $this->getExamById($examId);
            if (!$exam || !$this->canManageExam($actor, $exam)) {
                throw new RuntimeException('Not authorized to add questions to this exam.');
            }
        } elseif (!Security::isAdmin($actor) && !Security::isInstructor($actor)) {
            throw new RuntimeException('Not authorized to add questions to the question bank.');
        }

        $qType = (string) ($data['question_type'] ?? 'mcq');
        if (!array_key_exists($qType, self::QUESTION_TYPES)) {
            throw new RuntimeException('Unsupported question type.');
        }
        $qText = trim((string) ($data['question_text'] ?? ''));
        if ($qText === '') {
            throw new RuntimeException('Question text is required.');
        }
        $marks = max(0.25, (float) ($data['marks'] ?? 1.0));
        $difficulty = in_array((string) ($data['difficulty'] ?? 'medium'), ['easy', 'medium', 'hard'], true)
            ? (string) $data['difficulty'] : 'medium';

        $correctJson = null;
        if ($qType === 'true_false') {
            $tf = strtolower(trim((string) ($data['correct_answer'] ?? 'true')));
            $correctJson = json_encode($tf === 'false' ? 'false' : 'true');
        } elseif ($qType === 'fill_blank') {
            $rawAccepted = (string) ($data['correct_answer'] ?? '');
            $accepted = array_values(array_filter(array_map('trim', explode('|', $rawAccepted)), fn($s) => $s !== ''));
            $correctJson = json_encode($accepted);
        } elseif (in_array($qType, ['short_answer', 'essay'], true)) {
            $ref = trim((string) ($data['correct_answer'] ?? ''));
            $correctJson = $ref !== '' ? json_encode($ref) : null;
        }

        $orderStmt = $this->pdo->prepare('SELECT COALESCE(MAX(sort_order), 0) + 1 FROM exam_questions WHERE exam_id <=> ?');
        $orderStmt->execute([$examId]);
        $sortOrder = (int) $orderStmt->fetchColumn();

        $this->pdo->beginTransaction();
        try {
            $stmt = $this->pdo->prepare(
                'INSERT INTO exam_questions (
                    exam_id, category_id, created_by, question_type, question_text, image_path,
                    correct_answer_json, marks, explanation, difficulty, sort_order
                 ) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)'
            );
            $stmt->execute([
                $examId,
                !empty($data['category_id']) ? (int) $data['category_id'] : null,
                (int) $actor['id'],
                $qType,
                $qText,
                !empty($data['image_path']) ? (string) $data['image_path'] : null,
                $correctJson,
                $marks,
                trim((string) ($data['explanation'] ?? '')) ?: null,
                $difficulty,
                $sortOrder,
            ]);
            $qId = (int) $this->pdo->lastInsertId();

            if (in_array($qType, ['mcq', 'multiple_select', 'matching'], true) && count($options) > 0) {
                $optStmt = $this->pdo->prepare(
                    'INSERT INTO exam_options (question_id, option_label, option_text, match_target, is_correct, sort_order)
                     VALUES (?, ?, ?, ?, ?, ?)'
                );
                $idx = 1;
                foreach ($options as $opt) {
                    $text = trim((string) ($opt['text'] ?? ''));
                    if ($text === '') {
                        continue;
                    }
                    $label = trim((string) ($opt['label'] ?? chr(64 + min($idx, 26))));
                    $target = trim((string) ($opt['match_target'] ?? '')) ?: null;
                    $isCorrect = !empty($opt['is_correct']) ? 1 : 0;
                    $optStmt->execute([$qId, substr($label, 0, 16), $text, $target, $isCorrect, $idx]);
                    $idx++;
                }
            }

            if ($examId !== null) {
                $this->recalculateExamTotalMarks($examId);
            }
            $this->pdo->commit();
            return $qId;
        } catch (Throwable $e) {
            $this->pdo->rollBack();
            throw $e;
        }
    }

    /**
     * Bulk imports questions from a validated CSV file.
     * Columns: question_type,question_text,marks,difficulty,explanation,options_pipe,correct_answers_pipe,match_targets_pipe
     */
    public function importQuestionsFromCsv(int $examId, string $csvPath, array $actor, ?int $categoryId = null): int
    {
        $exam = $this->getExamById($examId);
        if (!$exam || !$this->canManageExam($actor, $exam)) {
            throw new RuntimeException('Not authorized to import questions into this examination.');
        }
        $handle = fopen($csvPath, 'rb');
        if ($handle === false) {
            throw new RuntimeException('Unable to read uploaded CSV file.');
        }

        $header = fgetcsv($handle, 0, ',', '"', '\\');
        if (!is_array($header) || count($header) < 3) {
            fclose($handle);
            throw new RuntimeException('Invalid CSV header. Expected: question_type,question_text,marks,difficulty,explanation,options_pipe,correct_answers_pipe,match_targets_pipe');
        }
        $normalizedHeader = array_map(fn($h) => strtolower(trim((string) $h)), $header);
        $idxMap = array_flip($normalizedHeader);
        if (!isset($idxMap['question_type'], $idxMap['question_text'])) {
            fclose($handle);
            throw new RuntimeException('CSV must contain question_type and question_text columns.');
        }

        $imported = 0;
        while (($row = fgetcsv($handle, 0, ',', '"', '\\')) !== false) {
            if ($imported >= 250) {
                break;
            }
            $type = strtolower(trim((string) ($row[$idxMap['question_type']] ?? '')));
            $text = trim((string) ($row[$idxMap['question_text']] ?? ''));
            if ($text === '' || !array_key_exists($type, self::QUESTION_TYPES)) {
                continue;
            }
            $marks = isset($idxMap['marks']) ? max(0.25, (float) ($row[$idxMap['marks']] ?? 1)) : 1.0;
            $diff = isset($idxMap['difficulty']) ? strtolower(trim((string) ($row[$idxMap['difficulty']] ?? 'medium'))) : 'medium';
            $expl = isset($idxMap['explanation']) ? trim((string) ($row[$idxMap['explanation']] ?? '')) : '';
            $optRaw = isset($idxMap['options_pipe']) ? (string) ($row[$idxMap['options_pipe']] ?? '') : '';
            $corrRaw = isset($idxMap['correct_answers_pipe']) ? (string) ($row[$idxMap['correct_answers_pipe']] ?? '') : '';
            $matchRaw = isset($idxMap['match_targets_pipe']) ? (string) ($row[$idxMap['match_targets_pipe']] ?? '') : '';

            $options = [];
            $corrList = array_values(array_filter(array_map('trim', explode('|', $corrRaw)), fn($s) => $s !== ''));
            $corrLower = array_map('strtolower', $corrList);

            if (in_array($type, ['mcq', 'multiple_select'], true)) {
                $opts = array_values(array_filter(array_map('trim', explode('|', $optRaw)), fn($s) => $s !== ''));
                foreach ($opts as $i => $optText) {
                    $label = chr(65 + min($i, 25));
                    $isCorrect = in_array(strtolower($optText), $corrLower, true)
                        || in_array(strtolower($label), $corrLower, true)
                        || in_array((string) ($i + 1), $corrLower, true);
                    $options[] = ['label' => $label, 'text' => $optText, 'is_correct' => $isCorrect];
                }
            } elseif ($type === 'matching') {
                $lefts = array_values(array_filter(array_map('trim', explode('|', $optRaw)), fn($s) => $s !== ''));
                $rights = array_values(array_filter(array_map('trim', explode('|', $matchRaw)), fn($s) => $s !== ''));
                foreach ($lefts as $i => $left) {
                    $options[] = [
                        'label' => (string) ($i + 1),
                        'text' => $left,
                        'match_target' => $rights[$i] ?? ($corrList[$i] ?? ''),
                        'is_correct' => true,
                    ];
                }
            }

            $this->addQuestion([
                'exam_id' => $examId,
                'category_id' => $categoryId,
                'question_type' => $type,
                'question_text' => $text,
                'marks' => $marks,
                'difficulty' => $diff,
                'explanation' => $expl,
                'correct_answer' => $corrRaw,
            ], $options, $actor);
            $imported++;
        }
        fclose($handle);
        return $imported;
    }

    /** @return array<int, array<string, mixed>> */
    public function getExamQuestions(int $examId, bool $includeAnswers = false): array
    {
        $cols = $includeAnswers
            ? 'id, exam_id, category_id, question_type, question_text, image_path, correct_answer_json, marks, explanation, difficulty, sort_order'
            : 'id, exam_id, category_id, question_type, question_text, image_path, marks, difficulty, sort_order';

        $stmt = $this->pdo->prepare("SELECT {$cols} FROM exam_questions WHERE exam_id = ? ORDER BY sort_order ASC, id ASC");
        $stmt->execute([$examId]);
        $questions = $stmt->fetchAll();

        if (!$questions) {
            return [];
        }
        $qIds = array_map(fn($q) => (int) $q['id'], $questions);
        $ph = implode(',', array_fill(0, count($qIds), '?'));
        $optCols = $includeAnswers
            ? 'id, question_id, option_label, option_text, match_target, is_correct, sort_order'
            : 'id, question_id, option_label, option_text, match_target, sort_order';

        $oStmt = $this->pdo->prepare("SELECT {$optCols} FROM exam_options WHERE question_id IN ({$ph}) ORDER BY sort_order ASC, id ASC");
        $oStmt->execute($qIds);
        $byQ = [];
        foreach ($oStmt->fetchAll() as $o) {
            $byQ[(int) $o['question_id']][] = $o;
        }
        foreach ($questions as &$q) {
            $q['options'] = $byQ[(int) $q['id']] ?? [];
            if ($q['question_type'] === 'matching' && !$includeAnswers) {
                $targets = array_values(array_filter(array_map(fn($o) => (string) ($o['match_target'] ?? ''), $q['options'])));
                sort($targets);
                $q['match_pool'] = $targets;
                // Hide pair mapping from student client
                foreach ($q['options'] as &$opt) {
                    unset($opt['match_target']);
                }
            }
        }
        return $questions;
    }

    /** @return array<int, array<string, mixed>> */
    public function getStudentExams(int $studentId): array
    {
        $stmt = $this->pdo->prepare(
            "SELECT e.*, c.title AS course_title, u.full_name AS instructor_name,
                    (SELECT COUNT(*) FROM exam_questions q WHERE q.exam_id = e.id) AS question_count,
                    (SELECT COUNT(*) FROM exam_attempts a WHERE a.exam_id = e.id AND a.student_id = ?) AS attempts_used,
                    (SELECT a2.id FROM exam_attempts a2 WHERE a2.exam_id = e.id AND a2.student_id = ? AND a2.status = 'in_progress' ORDER BY a2.id DESC LIMIT 1) AS active_attempt_id,
                    (SELECT r.id FROM exam_results r WHERE r.exam_id = e.id AND r.student_id = ? ORDER BY r.id DESC LIMIT 1) AS latest_result_id,
                    (SELECT r.grading_status FROM exam_results r WHERE r.exam_id = e.id AND r.student_id = ? ORDER BY r.id DESC LIMIT 1) AS latest_result_status,
                    (SELECT r.percentage FROM exam_results r WHERE r.exam_id = e.id AND r.student_id = ? AND r.grading_status = 'published' ORDER BY r.id DESC LIMIT 1) AS latest_percentage,
                    (SELECT r.passed FROM exam_results r WHERE r.exam_id = e.id AND r.student_id = ? AND r.grading_status = 'published' ORDER BY r.id DESC LIMIT 1) AS latest_passed
             FROM exams e
             JOIN courses c ON c.id = e.course_id
             JOIN users u ON u.id = e.instructor_id
             WHERE e.status IN ('scheduled', 'published', 'closed')
               AND (
                 EXISTS (SELECT 1 FROM enrollments en WHERE en.course_id = e.course_id AND en.user_id = ? AND en.access_status = 'active')
                 OR EXISTS (SELECT 1 FROM exam_assignments ea WHERE ea.exam_id = e.id AND ea.user_id = ?)
                 OR (c.price_usd = 0 AND c.price_etb = 0)
               )
             ORDER BY COALESCE(e.start_time, e.created_at) DESC"
        );
        $stmt->execute([$studentId, $studentId, $studentId, $studentId, $studentId, $studentId, $studentId, $studentId]);
        return $stmt->fetchAll();
    }

    public function canStudentAccessExam(int $studentId, array $exam): bool
    {
        if (!in_array($exam['status'], ['published', 'scheduled'], true)) {
            return false;
        }
        $stmt = $this->pdo->prepare(
            "SELECT 1 WHERE
               EXISTS (SELECT 1 FROM enrollments WHERE course_id = ? AND user_id = ? AND access_status = 'active')
               OR EXISTS (SELECT 1 FROM exam_assignments WHERE exam_id = ? AND user_id = ?)
               OR EXISTS (SELECT 1 FROM courses WHERE id = ? AND price_usd = 0 AND price_etb = 0)"
        );
        $stmt->execute([(int) $exam['course_id'], $studentId, (int) $exam['id'], $studentId, (int) $exam['course_id']]);
        return (bool) $stmt->fetchColumn();
    }

    /**
     * Starts a new server-controlled attempt OR resumes an existing valid in-progress attempt.
     * Auto-submits any expired in-progress attempt before deciding eligibility.
     *
     * @return array<string, mixed>
     */
    public function startOrResumeAttempt(int $examId, int $studentId): array
    {
        $exam = $this->getExamById($examId);
        if (!$exam) {
            throw new RuntimeException('Examination not found.');
        }
        if (!$this->canStudentAccessExam($studentId, $exam)) {
            throw new RuntimeException('You are not enrolled in or assigned to this examination.');
        }

        // Check active attempt first
        $activeStmt = $this->pdo->prepare(
            "SELECT *, TIMESTAMPDIFF(SECOND, NOW(), expires_at) AS seconds_left
             FROM exam_attempts
             WHERE exam_id = ? AND student_id = ? AND status = 'in_progress'
             ORDER BY id DESC LIMIT 1"
        );
        $activeStmt->execute([$examId, $studentId]);
        $active = $activeStmt->fetch();

        if ($active) {
            if ((int) $active['seconds_left'] <= 0) {
                $this->finalizeAttempt((int) $active['id'], true);
                throw new RuntimeException('Your previous exam session has expired and was automatically submitted.');
            }
            return $active;
        }

        // Validate schedule window
        $now = time();
        if (!empty($exam['start_time']) && strtotime((string) $exam['start_time']) > $now) {
            throw new RuntimeException('This examination has not started yet.');
        }
        if (!empty($exam['end_time']) && strtotime((string) $exam['end_time']) <= $now) {
            throw new RuntimeException('This examination deadline has already passed.');
        }
        if ((string) $exam['status'] !== 'published') {
            throw new RuntimeException('This examination is not currently open for attempts.');
        }

        // Check attempt limit
        $cntStmt = $this->pdo->prepare('SELECT COUNT(*) FROM exam_attempts WHERE exam_id = ? AND student_id = ?');
        $cntStmt->execute([$examId, $studentId]);
        $used = (int) $cntStmt->fetchColumn();
        if ($used >= (int) $exam['max_attempts']) {
            throw new RuntimeException('You have reached the maximum number of attempts for this examination.');
        }

        $durationSeconds = max(60, (int) $exam['duration_minutes'] * 60);
        $expiresAtTs = $now + $durationSeconds;
        if (!empty($exam['end_time'])) {
            $examEndTs = strtotime((string) $exam['end_time']);
            if ($examEndTs !== false && $examEndTs < $expiresAtTs) {
                $expiresAtTs = $examEndTs;
            }
        }
        $expiresAt = date('Y-m-d H:i:s', $expiresAtTs);

        $ins = $this->pdo->prepare(
            "INSERT INTO exam_attempts (exam_id, student_id, attempt_number, started_at, expires_at, status, client_ip)
             VALUES (?, ?, ?, NOW(), ?, 'in_progress', ?)"
        );
        $ins->execute([$examId, $studentId, $used + 1, $expiresAt, Security::clientIp()]);
        $attemptId = (int) $this->pdo->lastInsertId();

        $fetch = $this->pdo->prepare('SELECT *, TIMESTAMPDIFF(SECOND, NOW(), expires_at) AS seconds_left FROM exam_attempts WHERE id = ?');
        $fetch->execute([$attemptId]);
        return $fetch->fetch();
    }

    /** @return array<string, mixed> */
    public function getAttemptOwnedByStudent(int $attemptId, int $studentId): array
    {
        $stmt = $this->pdo->prepare(
            'SELECT a.*, TIMESTAMPDIFF(SECOND, NOW(), a.expires_at) AS seconds_left
             FROM exam_attempts a
             WHERE a.id = ? AND a.student_id = ? LIMIT 1'
        );
        $stmt->execute([$attemptId, $studentId]);
        $attempt = $stmt->fetch();
        if (!$attempt) {
            throw new RuntimeException('Exam attempt not found or unauthorized.');
        }
        return $attempt;
    }

    /**
     * Saves a student answer strictly within the server-controlled deadline.
     */
    public function saveAnswer(int $attemptId, int $studentId, int $questionId, mixed $answerPayload, bool $markedForReview = false): void
    {
        $attempt = $this->getAttemptOwnedByStudent($attemptId, $studentId);
        if ((string) $attempt['status'] !== 'in_progress') {
            throw new RuntimeException('This examination attempt is already closed.');
        }
        if ((int) $attempt['seconds_left'] <= 0) {
            $this->finalizeAttempt($attemptId, true);
            throw new RuntimeException('Time has expired. Your examination has been automatically submitted.');
        }

        // Verify question belongs to this attempt's exam
        $qCheck = $this->pdo->prepare('SELECT id FROM exam_questions WHERE id = ? AND exam_id = ? LIMIT 1');
        $qCheck->execute([$questionId, (int) $attempt['exam_id']]);
        if (!$qCheck->fetchColumn()) {
            throw new RuntimeException('Invalid question for this examination.');
        }

        $json = json_encode($answerPayload, JSON_UNESCAPED_UNICODE);
        $stmt = $this->pdo->prepare(
            'INSERT INTO exam_answers (attempt_id, question_id, answer_json, marked_for_review, saved_at)
             VALUES (?, ?, ?, ?, NOW())
             ON DUPLICATE KEY UPDATE answer_json = VALUES(answer_json), marked_for_review = VALUES(marked_for_review), saved_at = NOW()'
        );
        $stmt->execute([$attemptId, $questionId, $json, $markedForReview ? 1 : 0]);
    }

    /** @return array<int, array<string, mixed>> */
    public function getAttemptAnswersMap(int $attemptId): array
    {
        $stmt = $this->pdo->prepare('SELECT * FROM exam_answers WHERE attempt_id = ?');
        $stmt->execute([$attemptId]);
        $map = [];
        foreach ($stmt->fetchAll() as $row) {
            $map[(int) $row['question_id']] = $row;
        }
        return $map;
    }

    /**
     * Submits an attempt and runs backend-only automatic grading.
     * Never trusts scores supplied by the browser.
     *
     * @return array<string, mixed>
     */
    public function finalizeAttempt(int $attemptId, bool $isAutoSubmit = false): array
    {
        $this->pdo->beginTransaction();
        try {
            $aStmt = $this->pdo->prepare('SELECT * FROM exam_attempts WHERE id = ? FOR UPDATE');
            $aStmt->execute([$attemptId]);
            $attempt = $aStmt->fetch();
            if (!$attempt) {
                throw new RuntimeException('Attempt not found.');
            }
            if ((string) $attempt['status'] !== 'in_progress') {
                $this->pdo->commit();
                $rStmt = $this->pdo->prepare('SELECT * FROM exam_results WHERE attempt_id = ? LIMIT 1');
                $rStmt->execute([$attemptId]);
                return $rStmt->fetch() ?: [];
            }

            $examId = (int) $attempt['exam_id'];
            $exam = $this->getExamById($examId);
            if (!$exam) {
                throw new RuntimeException('Exam missing.');
            }

            $questions = $this->getExamQuestions($examId, true);
            $answersMap = $this->getAttemptAnswersMap($attemptId);

            $totalMarks = 0.0;
            $autoScore = 0.0;
            $needsManualCount = 0;

            $updAns = $this->pdo->prepare(
                'INSERT INTO exam_answers (attempt_id, question_id, answer_json, is_correct, awarded_marks, needs_manual_grading)
                 VALUES (?, ?, ?, ?, ?, ?)
                 ON DUPLICATE KEY UPDATE is_correct = VALUES(is_correct), awarded_marks = VALUES(awarded_marks), needs_manual_grading = VALUES(needs_manual_grading)'
            );

            foreach ($questions as $q) {
                $qId = (int) $q['id'];
                $qMarks = (float) $q['marks'];
                $totalMarks += $qMarks;
                $qType = (string) $q['question_type'];
                $ansRow = $answersMap[$qId] ?? null;
                $submittedRaw = $ansRow ? json_decode((string) $ansRow['answer_json'], true) : null;

                if (in_array($qType, ['short_answer', 'essay'], true)) {
                    $needsManualCount++;
                    $updAns->execute([$attemptId, $qId, $ansRow ? $ansRow['answer_json'] : json_encode(''), null, 0.0, 1]);
                    continue;
                }

                $isCorrect = $this->gradeObjectiveQuestion($q, $submittedRaw);
                $awarded = $isCorrect ? $qMarks : 0.0;
                $autoScore += $awarded;
                $updAns->execute([$attemptId, $qId, $ansRow ? $ansRow['answer_json'] : json_encode(null), $isCorrect ? 1 : 0, $awarded, 0]);
            }

            $percentage = $totalMarks > 0 ? round(($autoScore / $totalMarks) * 100, 2) : 0.0;
            $passed = ($autoScore >= (float) $exam['pass_mark'] || ($exam['pass_mark'] <= 100 && $totalMarks > 0 && $autoScore >= ($totalMarks * ((float) $exam['pass_mark'] / 100))))
                ? 1 : 0;
            // Use explicit marks comparison if total_marks matches pass_mark scale
            if ((float) $exam['pass_mark'] <= $totalMarks) {
                $passed = $autoScore >= (float) $exam['pass_mark'] ? 1 : 0;
            }

            $allGraded = $needsManualCount === 0;
            $publishNow = $allGraded && (string) $exam['result_publish_mode'] === 'immediate';
            $gradingStatus = $publishNow ? 'published' : ($allGraded ? 'graded' : 'pending_review');
            $attemptStatus = $isAutoSubmit ? 'auto_submitted' : ($allGraded && $publishNow ? 'graded' : 'submitted');

            $uAtt = $this->pdo->prepare(
                'UPDATE exam_attempts SET submitted_at = NOW(), status = ?, auto_score = ?, total_score = ? WHERE id = ?'
            );
            $uAtt->execute([$attemptStatus, $autoScore, $autoScore, $attemptId]);

            $rIns = $this->pdo->prepare(
                'INSERT INTO exam_results (attempt_id, exam_id, student_id, total_marks, obtained_marks, percentage, passed, grading_status, published_at)
                 VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?)
                 ON DUPLICATE KEY UPDATE
                   total_marks = VALUES(total_marks), obtained_marks = VALUES(obtained_marks),
                   percentage = VALUES(percentage), passed = VALUES(passed), grading_status = VALUES(grading_status),
                   published_at = VALUES(published_at)'
            );
            $rIns->execute([
                $attemptId,
                $examId,
                (int) $attempt['student_id'],
                $totalMarks,
                $autoScore,
                $percentage,
                $passed,
                $gradingStatus,
                $publishNow ? date('Y-m-d H:i:s') : null,
            ]);

            // Create in-app notification
            $notifTitle = $publishNow ? 'Exam Result Published' : 'Examination Submitted';
            $notifBody = $publishNow
                ? "Your result for {$exam['title']} is ready ({$autoScore}/{$totalMarks})."
                : "Your attempt for {$exam['title']} was submitted successfully and is awaiting review.";
            $this->pdo->prepare(
                "INSERT INTO notifications (user_id, category, title, message, target_id) VALUES (?, 'system', ?, ?, ?)"
            )->execute([(int) $attempt['student_id'], $notifTitle, $notifBody, (string) $attemptId]);

            $this->pdo->commit();

            $rStmt = $this->pdo->prepare('SELECT * FROM exam_results WHERE attempt_id = ? LIMIT 1');
            $rStmt->execute([$attemptId]);
            return $rStmt->fetch() ?: [];
        } catch (Throwable $e) {
            $this->pdo->rollBack();
            throw $e;
        }
    }

    /** @param array<string, mixed> $question */
    private function gradeObjectiveQuestion(array $question, mixed $submitted): bool
    {
        $type = (string) $question['question_type'];
        $options = $question['options'] ?? [];

        if ($type === 'mcq') {
            if ($submitted === null || $submitted === '') {
                return false;
            }
            $pickedId = (int) $submitted;
            foreach ($options as $o) {
                if ((int) $o['id'] === $pickedId && (int) $o['is_correct'] === 1) {
                    return true;
                }
            }
            return false;
        }

        if ($type === 'multiple_select') {
            if (!is_array($submitted) || count($submitted) === 0) {
                return false;
            }
            $expected = [];
            foreach ($options as $o) {
                if ((int) $o['is_correct'] === 1) {
                    $expected[] = (int) $o['id'];
                }
            }
            $picked = array_values(array_unique(array_map('intval', $submitted)));
            sort($expected);
            sort($picked);
            return count($expected) > 0 && $expected === $picked;
        }

        if ($type === 'true_false') {
            $expected = strtolower(trim((string) json_decode((string) ($question['correct_answer_json'] ?? '""'), true)));
            $actual = strtolower(trim((string) ($submitted ?? '')));
            return $expected !== '' && $expected === $actual;
        }

        if ($type === 'fill_blank') {
            $accepted = json_decode((string) ($question['correct_answer_json'] ?? '[]'), true);
            if (!is_array($accepted)) {
                return false;
            }
            $actual = strtolower(trim((string) ($submitted ?? '')));
            if ($actual === '') {
                return false;
            }
            foreach ($accepted as $cand) {
                if (strtolower(trim((string) $cand)) === $actual) {
                    return true;
                }
            }
            return false;
        }

        if ($type === 'matching') {
            if (!is_array($submitted) || count($options) === 0) {
                return false;
            }
            foreach ($options as $o) {
                $oid = (string) $o['id'];
                $expected = strtolower(trim((string) ($o['match_target'] ?? '')));
                $actual = strtolower(trim((string) ($submitted[$oid] ?? '')));
                if ($expected === '' || $expected !== $actual) {
                    return false;
                }
            }
            return true;
        }

        return false;
    }

    /**
     * Manual grading of subjective answers + total score recalculation.
     *
     * @param array<int, float> $marksByAnswerId
     * @param array<int, string> $feedbackByAnswerId
     */
    public function saveManualGrades(
        int $attemptId,
        array $marksByAnswerId,
        array $feedbackByAnswerId,
        string $overallFeedback,
        bool $publish,
        array $actor
    ): void {
        $stmt = $this->pdo->prepare('SELECT * FROM exam_attempts WHERE id = ? LIMIT 1');
        $stmt->execute([$attemptId]);
        $attempt = $stmt->fetch();
        if (!$attempt) {
            throw new RuntimeException('Attempt not found.');
        }
        $exam = $this->getExamById((int) $attempt['exam_id']);
        if (!$exam || !$this->canManageExam($actor, $exam)) {
            throw new RuntimeException('You are not authorized to grade this submission.');
        }

        $this->pdo->beginTransaction();
        try {
            $aRows = $this->pdo->prepare(
                'SELECT a.id, q.marks AS max_marks
                 FROM exam_answers a
                 JOIN exam_questions q ON q.id = a.question_id
                 WHERE a.attempt_id = ?'
            );
            $aRows->execute([$attemptId]);
            $maxMap = [];
            foreach ($aRows->fetchAll() as $r) {
                $maxMap[(int) $r['id']] = (float) $r['max_marks'];
            }

            $updAns = $this->pdo->prepare(
                'UPDATE exam_answers SET awarded_marks = ?, instructor_feedback = ?, needs_manual_grading = 0, is_correct = ?
                 WHERE id = ? AND attempt_id = ?'
            );
            foreach ($marksByAnswerId as $ansId => $marks) {
                $aid = (int) $ansId;
                if (!isset($maxMap[$aid])) {
                    continue;
                }
                $clamped = max(0.0, min($maxMap[$aid], (float) $marks));
                $fb = substr(trim((string) ($feedbackByAnswerId[$aid] ?? '')), 0, 500) ?: null;
                $updAns->execute([$clamped, $fb, $clamped >= $maxMap[$aid] ? 1 : 0, $aid, $attemptId]);
            }

            $sumStmt = $this->pdo->prepare(
                'SELECT COALESCE(SUM(a.awarded_marks), 0) AS obtained,
                        COALESCE(SUM(CASE WHEN a.needs_manual_grading = 1 THEN 1 ELSE 0 END), 0) AS pending
                 FROM exam_answers a WHERE a.attempt_id = ?'
            );
            $sumStmt->execute([$attemptId]);
            $totals = $sumStmt->fetch();
            $obtained = (float) $totals['obtained'];
            $pending = (int) $totals['pending'];

            $totalMarksStmt = $this->pdo->prepare('SELECT COALESCE(SUM(marks), 0) FROM exam_questions WHERE exam_id = ?');
            $totalMarksStmt->execute([(int) $exam['id']]);
            $totalMarks = (float) $totalMarksStmt->fetchColumn();

            $percentage = $totalMarks > 0 ? round(($obtained / $totalMarks) * 100, 2) : 0.0;
            $passed = $obtained >= (float) $exam['pass_mark'] ? 1 : 0;
            $gradingStatus = $publish ? 'published' : ($pending === 0 ? 'graded' : 'pending_review');

            $this->pdo->prepare('UPDATE exam_attempts SET total_score = ?, manual_score = GREATEST(0, ? - auto_score), status = ? WHERE id = ?')
                ->execute([$obtained, $obtained, $publish ? 'graded' : 'submitted', $attemptId]);

            $this->pdo->prepare(
                'UPDATE exam_results SET
                   total_marks = ?, obtained_marks = ?, percentage = ?, passed = ?,
                   grading_status = ?, instructor_feedback = ?, graded_by = ?, graded_at = NOW(),
                   published_at = CASE WHEN ? = 1 THEN COALESCE(published_at, NOW()) ELSE published_at END
                 WHERE attempt_id = ?'
            )->execute([
                $totalMarks,
                $obtained,
                $percentage,
                $passed,
                $gradingStatus,
                trim($overallFeedback) ?: null,
                (int) $actor['id'],
                $publish ? 1 : 0,
                $attemptId,
            ]);

            if ($publish) {
                $this->pdo->prepare(
                    "INSERT INTO notifications (user_id, category, title, message, target_id) VALUES (?, 'system', ?, ?, ?)"
                )->execute([
                    (int) $attempt['student_id'],
                    'Exam Result Published',
                    "Your graded result for {$exam['title']} has been published ({$obtained}/{$totalMarks}).",
                    (string) $attemptId,
                ]);
            }

            $this->pdo->commit();
        } catch (Throwable $e) {
            $this->pdo->rollBack();
            throw $e;
        }
    }

    public function exportExamResultsCsv(int $examId, array $actor): void
    {
        $exam = $this->getExamById($examId);
        if (!$exam || !$this->canManageExam($actor, $exam)) {
            throw new RuntimeException('Not authorized to export this examination report.');
        }

        $stmt = $this->pdo->prepare(
            'SELECT u.full_name, u.email, a.attempt_number, a.submitted_at,
                    r.obtained_marks, r.total_marks, r.percentage, r.passed, r.grading_status, r.instructor_feedback
             FROM exam_results r
             JOIN exam_attempts a ON a.id = r.attempt_id
             JOIN users u ON u.id = r.student_id
             WHERE r.exam_id = ?
             ORDER BY r.submitted_at DESC, r.id DESC'
        );
        $stmt->execute([$examId]);
        $rows = $stmt->fetchAll();

        $filename = 'vistamindora-exam-' . $examId . '-results.csv';
        header('Content-Type: text/csv; charset=utf-8');
        header('Content-Disposition: attachment; filename="' . $filename . '"');
        $out = fopen('php://output', 'wb');
        if ($out === false) {
            exit;
        }
        fputcsv($out, ['Student', 'Email', 'Attempt', 'Submitted At', 'Obtained', 'Total', 'Percentage', 'Result', 'Status', 'Feedback']);
        foreach ($rows as $r) {
            fputcsv($out, [
                Security::sanitizeCsvCell((string) $r['full_name']),
                Security::sanitizeCsvCell((string) $r['email']),
                (string) $r['attempt_number'],
                (string) $r['submitted_at'],
                (string) $r['obtained_marks'],
                (string) $r['total_marks'],
                (string) $r['percentage'] . '%',
                (int) $r['passed'] === 1 ? 'Pass' : 'Fail',
                (string) $r['grading_status'],
                Security::sanitizeCsvCell((string) ($r['instructor_feedback'] ?? '')),
            ]);
        }
        fclose($out);
        exit;
    }

    private static function normalizeDateTime(string $raw): ?string
    {
        $trimmed = trim($raw);
        if ($trimmed === '') {
            return null;
        }
        $ts = strtotime($trimmed);
        return $ts === false ? null : date('Y-m-d H:i:s', $ts);
    }
}
