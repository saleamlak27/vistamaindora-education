<?php
declare(strict_types=1);

require_once __DIR__ . '/../../src/Database.php';
require_once __DIR__ . '/../../src/Security.php';
require_once __DIR__ . '/../../src/ExamService.php';

$actor = Security::requireInstructorOrAdmin();
$isAdmin = Security::isAdmin($actor);
$pdo = Database::connection();
$examSvc = new ExamService($pdo);

// Handle CSV Export & Template Download before sending HTML headers
if (isset($_GET['export_csv']) && (int) $_GET['export_csv'] > 0) {
    $examSvc->exportExamResultsCsv((int) $_GET['export_csv'], $actor);
}
if (isset($_GET['download_csv_template'])) {
    header('Content-Type: text/csv; charset=utf-8');
    header('Content-Disposition: attachment; filename="vistamindora-questions-template.csv"');
    $out = fopen('php://output', 'wb');
    if ($out !== false) {
        fputcsv($out, ['question_type', 'question_text', 'marks', 'difficulty', 'explanation', 'options_pipe', 'correct_answers_pipe', 'match_targets_pipe']);
        fputcsv($out, ['mcq', 'Which HTTP method is idempotent?', '2', 'easy', 'GET retrieves resources without side effects.', 'POST|GET|CONNECT', 'GET', '']);
        fputcsv($out, ['true_false', 'Prepared statements prevent SQL injection.', '1', 'easy', 'Parameters are separated from SQL syntax.', '', 'true', '']);
        fputcsv($out, ['fill_blank', 'PHP stands for Hypertext ____.', '2', 'medium', 'Standard acronym.', '', 'Preprocessor', '']);
        fclose($out);
    }
    exit;
}

$flash = '';
$flashType = 'success';
$tab = (string) ($_GET['tab'] ?? 'exams');
$selectedExamId = (int) ($_GET['exam_id'] ?? 0);
$editExamId = (int) ($_GET['edit_exam'] ?? 0);
$gradeAttemptId = (int) ($_GET['grade_attempt'] ?? 0);

if ($_SERVER['REQUEST_METHOD'] === 'POST') {
    Security::verifyCsrf($_POST['csrf_token'] ?? null);
    $action = (string) ($_POST['action'] ?? '');

    try {
        if ($action === 'create_exam') {
            $newId = $examSvc->createExam($_POST, $actor);
            $flash = "Examination #{$newId} created successfully.";
            $selectedExamId = $newId;
            $tab = 'questions';
        } elseif ($action === 'update_exam') {
            $examSvc->updateExam((int) $_POST['exam_id'], $_POST, $actor);
            $flash = 'Examination updated successfully.';
        } elseif ($action === 'delete_exam') {
            $examSvc->deleteExam((int) $_POST['exam_id'], $actor);
            $flash = 'Examination deleted.';
        } elseif ($action === 'add_category') {
            $name = trim((string) ($_POST['category_name'] ?? ''));
            if ($name === '') throw new RuntimeException('Category name is required.');
            $pdo->prepare('INSERT INTO question_categories (name, description, created_by) VALUES (?, ?, ?)')
                ->execute([substr($name, 0, 100), trim((string) ($_POST['category_desc'] ?? '')) ?: null, (int) $actor['id']]);
            $flash = 'Question category added.';
            $tab = 'questions';
        } elseif ($action === 'add_question') {
            $qType = (string) ($_POST['question_type'] ?? 'mcq');
            $options = [];
            $optTexts = $_POST['opt_text'] ?? [];
            $optTargets = $_POST['opt_target'] ?? [];
            $optCorrect = $_POST['opt_correct'] ?? [];
            if (is_array($optTexts)) {
                foreach ($optTexts as $idx => $txt) {
                    $t = trim((string) $txt);
                    if ($t === '') continue;
                    $options[] = [
                        'label' => chr(65 + min((int) $idx, 25)),
                        'text' => $t,
                        'match_target' => trim((string) ($optTargets[$idx] ?? '')),
                        'is_correct' => in_array((string) $idx, (array) $optCorrect, true) || $qType === 'matching',
                    ];
                }
            }
            $imagePath = null;
            if (!empty($_FILES['question_image']['name']) && (int) ($_FILES['question_image']['error'] ?? 4) === UPLOAD_ERR_OK) {
                $up = Security::validateAndStoreUpload($_FILES['question_image'], 'exam_images', Security::allowedImageTypes(), 3 * 1024 * 1024);
                $imagePath = $up['storage_path'];
            }
            $_POST['image_path'] = $imagePath;
            $examSvc->addQuestion($_POST, $options, $actor);
            $flash = 'Question added successfully.';
            $selectedExamId = (int) ($_POST['exam_id'] ?? 0);
            $tab = 'questions';
        } elseif ($action === 'import_csv') {
            $eid = (int) ($_POST['exam_id'] ?? 0);
            if ($eid <= 0 || empty($_FILES['csv_file']['tmp_name'])) {
                throw new RuntimeException('Please select an exam and upload a CSV file.');
            }
            $ext = strtolower(pathinfo((string) ($_FILES['csv_file']['name'] ?? ''), PATHINFO_EXTENSION));
            if ($ext !== 'csv') {
                throw new RuntimeException('Only .csv files are supported for bulk import.');
            }
            $count = $examSvc->importQuestionsFromCsv($eid, (string) $_FILES['csv_file']['tmp_name'], $actor, !empty($_POST['category_id']) ? (int) $_POST['category_id'] : null);
            $flash = "Imported {$count} question(s) from CSV.";
            $selectedExamId = $eid;
            $tab = 'questions';
        } elseif ($action === 'save_grades') {
            $aid = (int) ($_POST['attempt_id'] ?? 0);
            $marks = $_POST['marks'] ?? [];
            $fbs = $_POST['feedback'] ?? [];
            $overall = (string) ($_POST['overall_feedback'] ?? '');
            $publish = isset($_POST['publish_now']);
            $examSvc->saveManualGrades($aid, is_array($marks) ? $marks : [], is_array($fbs) ? $fbs : [], $overall, $publish, $actor);
            $flash = $publish ? 'Grades saved and published to the student.' : 'Grades saved as draft.';
            $gradeAttemptId = 0;
            $tab = 'submissions';
        } elseif ($action === 'publish_result') {
            $aid = (int) ($_POST['attempt_id'] ?? 0);
            $check = $pdo->prepare('SELECT exam_id FROM exam_attempts WHERE id = ? LIMIT 1');
            $check->execute([$aid]);
            $ex = $examSvc->getExamById((int) $check->fetchColumn());
            if (!$ex || !$examSvc->canManageExam($actor, $ex)) {
                throw new RuntimeException('Unauthorized to publish this result.');
            }
            $pdo->prepare("UPDATE exam_results SET grading_status = 'published', published_at = COALESCE(published_at, NOW()) WHERE attempt_id = ?")
                ->execute([$aid]);
            $flash = 'Result published successfully.';
            $tab = 'submissions';
        } elseif ($action === 'delete_question') {
            $qid = (int) ($_POST['question_id'] ?? 0);
            $qStmt = $pdo->prepare('SELECT exam_id FROM exam_questions WHERE id = ? LIMIT 1');
            $qStmt->execute([$qid]);
            $qExamId = (int) $qStmt->fetchColumn();
            if ($qExamId > 0) {
                $ex = $examSvc->getExamById($qExamId);
                if (!$ex || !$examSvc->canManageExam($actor, $ex)) {
                    throw new RuntimeException('Unauthorized to delete this question.');
                }
                $pdo->prepare('DELETE FROM exam_questions WHERE id = ?')->execute([$qid]);
                $examSvc->recalculateExamTotalMarks($qExamId);
                $selectedExamId = $qExamId;
                $flash = 'Question deleted and total marks updated.';
            }
            $tab = 'questions';
        } elseif ($action === 'assign_student') {
            $eid = (int) ($_POST['exam_id'] ?? 0);
            $email = strtolower(trim((string) ($_POST['student_email'] ?? '')));
            $ex = $examSvc->getExamById($eid);
            if (!$ex || !$examSvc->canManageExam($actor, $ex)) {
                throw new RuntimeException('Unauthorized to assign students to this examination.');
            }
            $uStmt = $pdo->prepare('SELECT id FROM users WHERE email = ? LIMIT 1');
            $uStmt->execute([$email]);
            $studentId = (int) $uStmt->fetchColumn();
            if ($studentId <= 0) {
                throw new RuntimeException('No user found with that email address.');
            }
            $pdo->prepare('INSERT IGNORE INTO exam_assignments (exam_id, user_id, assigned_by) VALUES (?, ?, ?)')
                ->execute([$eid, $studentId, (int) $actor['id']]);
            $flash = "Assigned {$email} to {$ex['title']}.";
            $tab = 'exams';
        }
    } catch (Throwable $e) {
        $flash = $e->getMessage();
        $flashType = 'danger';
    }
}

$courses = $examSvc->getCoursesForActor($actor);
$instructors = $isAdmin ? $examSvc->getInstructors() : [];
$categories = $examSvc->getCategories();

$examQuery = $isAdmin
    ? $pdo->query('SELECT e.*, c.title AS course_title, u.full_name AS instructor_name,
                          (SELECT COUNT(*) FROM exam_questions q WHERE q.exam_id = e.id) AS q_count,
                          (SELECT COUNT(*) FROM exam_attempts a WHERE a.exam_id = e.id) AS attempt_count
                   FROM exams e JOIN courses c ON c.id = e.course_id JOIN users u ON u.id = e.instructor_id ORDER BY e.id DESC')
    : $pdo->prepare('SELECT e.*, c.title AS course_title, u.full_name AS instructor_name,
                            (SELECT COUNT(*) FROM exam_questions q WHERE q.exam_id = e.id) AS q_count,
                            (SELECT COUNT(*) FROM exam_attempts a WHERE a.exam_id = e.id) AS attempt_count
                     FROM exams e JOIN courses c ON c.id = e.course_id JOIN users u ON u.id = e.instructor_id
                     WHERE e.instructor_id = ? ORDER BY e.id DESC');
if (!$isAdmin) {
    $examQuery->execute([(int) $actor['id']]);
}
$exams = $examQuery->fetchAll();

if ($selectedExamId <= 0 && count($exams) > 0) {
    $selectedExamId = (int) $exams[0]['id'];
}
$selectedExam = $selectedExamId > 0 ? $examSvc->getExamById($selectedExamId) : null;
if ($selectedExam && !$examSvc->canManageExam($actor, $selectedExam)) {
    $selectedExam = null;
}
$selectedQuestions = $selectedExam ? $examSvc->getExamQuestions((int) $selectedExam['id'], true) : [];

$subSql = 'SELECT r.*, a.submitted_at, a.status AS attempt_status, a.attempt_number,
                  e.title AS exam_title, e.instructor_id, u.full_name AS student_name, u.email AS student_email
           FROM exam_results r
           JOIN exam_attempts a ON a.id = r.attempt_id
           JOIN exams e ON e.id = r.exam_id
           JOIN users u ON u.id = r.student_id';
$subStmt = $isAdmin
    ? $pdo->query($subSql . ' ORDER BY r.id DESC LIMIT 100')
    : $pdo->prepare($subSql . ' WHERE e.instructor_id = ? ORDER BY r.id DESC LIMIT 100');
if (!$isAdmin) {
    $subStmt->execute([(int) $actor['id']]);
}
$submissions = $subStmt->fetchAll();

$gradingRows = [];
$gradingMeta = null;
if ($gradeAttemptId > 0) {
    $gm = $pdo->prepare(
        'SELECT a.*, e.title AS exam_title, e.instructor_id, e.total_marks, u.full_name AS student_name, r.instructor_feedback AS overall_feedback
         FROM exam_attempts a JOIN exams e ON e.id = a.exam_id JOIN users u ON u.id = a.student_id
         LEFT JOIN exam_results r ON r.attempt_id = a.id WHERE a.id = ? LIMIT 1'
    );
    $gm->execute([$gradeAttemptId]);
    $gradingMeta = $gm->fetch();
    if ($gradingMeta && $examSvc->canManageExam($actor, $gradingMeta)) {
        $gr = $pdo->prepare(
            'SELECT ans.*, q.question_text, q.question_type, q.marks AS max_marks, q.correct_answer_json
             FROM exam_answers ans JOIN exam_questions q ON q.id = ans.question_id
             WHERE ans.attempt_id = ? ORDER BY q.sort_order ASC, q.id ASC'
        );
        $gr->execute([$gradeAttemptId]);
        $gradingRows = $gr->fetchAll();
    } else {
        $gradingMeta = null;
    }
}

$pageTitle = $isAdmin ? 'Admin Examination Management' : 'Instructor Examination Dashboard';
require_once __DIR__ . '/../includes/header.php';
?>
<div class="max-w-7xl mx-auto px-4 sm:px-6 lg:px-8 py-8 space-y-6">
  <div class="flex flex-wrap items-center justify-between gap-4">
    <div>
      <span class="text-xs font-bold uppercase tracking-wider text-brand-600"><?= $isAdmin ? 'Admin Management' : 'Instructor Workspace' ?></span>
      <h1 class="font-display text-3xl font-bold mt-1"><?= Security::e($pageTitle) ?></h1>
    </div>
    <?php if ($isAdmin): ?>
      <a href="/admin/dashboard.php" class="px-4 py-2 rounded-xl border border-slate-300 bg-white text-sm font-semibold">&larr; Admin Dashboard</a>
    <?php endif; ?>
  </div>

  <?php if ($flash !== ''): ?>
    <div class="rounded-xl p-3.5 text-sm font-medium <?= $flashType === 'success' ? 'bg-emerald-50 text-emerald-800 border border-emerald-200' : 'bg-rose-50 text-rose-800 border border-rose-200' ?>">
      <?= Security::e($flash) ?>
    </div>
  <?php endif; ?>

  <div class="flex flex-wrap gap-2 border-b border-slate-200 pb-3">
    <?php foreach (['exams' => 'Examinations', 'questions' => 'Question Bank & CSV Import', 'submissions' => 'Submissions & Grading'] as $k => $lbl): ?>
      <a href="?tab=<?= $k ?>&exam_id=<?= $selectedExamId ?>" class="px-4 py-2 rounded-xl text-sm font-semibold <?= $tab === $k ? 'bg-brand-600 text-white' : 'bg-white border border-slate-200 text-slate-700' ?>">
        <?= Security::e($lbl) ?>
      </a>
    <?php endforeach; ?>
  </div>

  <?php if ($tab === 'exams'): ?>
    <?php
    $editingExam = null;
    if ($editExamId > 0) {
        $cand = $examSvc->getExamById($editExamId);
        if ($cand && $examSvc->canManageExam($actor, $cand)) {
            $editingExam = $cand;
        }
    }
    $fmtDtLocal = fn(?string $dt): string => ($dt && strtotime($dt) !== false) ? date('Y-m-d\TH:i', strtotime($dt)) : '';
    ?>
    <!-- Create / Edit Exam Form -->
    <form method="post" class="bg-white rounded-2xl border <?= $editingExam ? 'border-brand-500 ring-1 ring-brand-200' : 'border-slate-200' ?> p-6 shadow-sm space-y-4">
      <input type="hidden" name="csrf_token" value="<?= Security::e($__vmCsrf) ?>">
      <input type="hidden" name="action" value="<?= $editingExam ? 'update_exam' : 'create_exam' ?>">
      <?php if ($editingExam): ?>
        <input type="hidden" name="exam_id" value="<?= (int) $editingExam['id'] ?>">
      <?php endif; ?>
      <div class="flex items-center justify-between">
        <h2 class="font-display text-lg font-bold"><?= $editingExam ? ('Edit Examination: ' . Security::e((string) $editingExam['title'])) : 'Create New Examination' ?></h2>
        <?php if ($editingExam): ?>
          <a href="?tab=exams" class="text-xs font-semibold text-slate-500 hover:underline">Cancel Edit</a>
        <?php endif; ?>
      </div>
      <div class="grid sm:grid-cols-2 lg:grid-cols-3 gap-4">
        <div>
          <label class="block text-xs font-semibold text-slate-600 mb-1">Exam Title</label>
          <input name="title" required maxlength="180" value="<?= Security::e((string) ($editingExam['title'] ?? '')) ?>" class="w-full rounded-xl border border-slate-300 px-3 py-2 text-sm vm-focus">
        </div>
        <div>
          <label class="block text-xs font-semibold text-slate-600 mb-1">Course</label>
          <select name="course_id" required class="w-full rounded-xl border border-slate-300 px-3 py-2 text-sm vm-focus">
            <?php foreach ($courses as $c): ?>
              <option value="<?= (int) $c['id'] ?>" <?= ((int) ($editingExam['course_id'] ?? 0) === (int) $c['id']) ? 'selected' : '' ?>><?= Security::e((string) $c['title']) ?></option>
            <?php endforeach; ?>
          </select>
        </div>
        <?php if ($isAdmin): ?>
          <div>
            <label class="block text-xs font-semibold text-slate-600 mb-1">Assigned Instructor</label>
            <select name="instructor_id" class="w-full rounded-xl border border-slate-300 px-3 py-2 text-sm vm-focus">
              <?php foreach ($instructors as $inst): ?>
                <option value="<?= (int) $inst['id'] ?>" <?= ((int) ($editingExam['instructor_id'] ?? 0) === (int) $inst['id']) ? 'selected' : '' ?>><?= Security::e((string) $inst['full_name']) ?> (<?= Security::e(Security::roleLabel((string) $inst['role'])) ?>)</option>
              <?php endforeach; ?>
            </select>
          </div>
        <?php endif; ?>
        <div>
          <label class="block text-xs font-semibold text-slate-600 mb-1">Subject</label>
          <input name="subject" maxlength="120" value="<?= Security::e((string) ($editingExam['subject'] ?? '')) ?>" class="w-full rounded-xl border border-slate-300 px-3 py-2 text-sm vm-focus">
        </div>
        <div>
          <label class="block text-xs font-semibold text-slate-600 mb-1">Duration (minutes)</label>
          <input name="duration_minutes" type="number" min="1" max="600" value="<?= (int) ($editingExam['duration_minutes'] ?? 45) ?>" class="w-full rounded-xl border border-slate-300 px-3 py-2 text-sm vm-focus">
        </div>
        <div>
          <label class="block text-xs font-semibold text-slate-600 mb-1">Pass Mark</label>
          <input name="pass_mark" type="number" step="0.5" min="0" value="<?= Security::e((string) ($editingExam['pass_mark'] ?? '50')) ?>" class="w-full rounded-xl border border-slate-300 px-3 py-2 text-sm vm-focus">
        </div>
        <div>
          <label class="block text-xs font-semibold text-slate-600 mb-1">Exam Date</label>
          <input name="exam_date" type="date" value="<?= Security::e((string) ($editingExam['exam_date'] ?? '')) ?>" class="w-full rounded-xl border border-slate-300 px-3 py-2 text-sm vm-focus">
        </div>
        <div>
          <label class="block text-xs font-semibold text-slate-600 mb-1">Start Window</label>
          <input name="start_time" type="datetime-local" value="<?= Security::e($fmtDtLocal($editingExam['start_time'] ?? null)) ?>" class="w-full rounded-xl border border-slate-300 px-3 py-2 text-sm vm-focus">
        </div>
        <div>
          <label class="block text-xs font-semibold text-slate-600 mb-1">End Window / Deadline</label>
          <input name="end_time" type="datetime-local" value="<?= Security::e($fmtDtLocal($editingExam['end_time'] ?? null)) ?>" class="w-full rounded-xl border border-slate-300 px-3 py-2 text-sm vm-focus">
        </div>
        <div>
          <label class="block text-xs font-semibold text-slate-600 mb-1">Attempt Limit</label>
          <input name="max_attempts" type="number" min="1" max="20" value="<?= (int) ($editingExam['max_attempts'] ?? 1) ?>" class="w-full rounded-xl border border-slate-300 px-3 py-2 text-sm vm-focus">
        </div>
        <div>
          <label class="block text-xs font-semibold text-slate-600 mb-1">Status</label>
          <select name="status" class="w-full rounded-xl border border-slate-300 px-3 py-2 text-sm vm-focus">
            <?php foreach (['draft' => 'Draft', 'scheduled' => 'Scheduled', 'published' => 'Published (Open)', 'closed' => 'Closed'] as $sk => $sl): ?>
              <option value="<?= $sk ?>" <?= (($editingExam['status'] ?? 'draft') === $sk) ? 'selected' : '' ?>><?= $sl ?></option>
            <?php endforeach; ?>
          </select>
        </div>
        <div>
          <label class="block text-xs font-semibold text-slate-600 mb-1">Result Publication</label>
          <select name="result_publish_mode" class="w-full rounded-xl border border-slate-300 px-3 py-2 text-sm vm-focus">
            <option value="manual" <?= (($editingExam['result_publish_mode'] ?? 'manual') === 'manual') ? 'selected' : '' ?>>Manual Instructor Approval</option>
            <option value="immediate" <?= (($editingExam['result_publish_mode'] ?? '') === 'immediate') ? 'selected' : '' ?>>Immediate (auto-graded only)</option>
          </select>
        </div>
      </div>
      <div>
        <label class="block text-xs font-semibold text-slate-600 mb-1">Instructions for Students</label>
        <textarea name="instructions" rows="2" class="w-full rounded-xl border border-slate-300 px-3 py-2 text-sm vm-focus"><?= Security::e((string) ($editingExam['instructions'] ?? '')) ?></textarea>
      </div>
      <div class="flex flex-wrap items-center gap-6 text-xs text-slate-700">
        <label class="inline-flex items-center gap-2"><input type="checkbox" name="show_answers_after_publish" <?= (!$editingExam || (int) ($editingExam['show_answers_after_publish'] ?? 1) === 1) ? 'checked' : '' ?> class="rounded"> Disclose correct answers after publication</label>
        <label class="inline-flex items-center gap-2"><input type="checkbox" name="shuffle_questions" <?= ((int) ($editingExam['shuffle_questions'] ?? 0) === 1) ? 'checked' : '' ?> class="rounded"> Shuffle question order per attempt</label>
      </div>
      <button type="submit" class="px-5 py-2.5 rounded-xl bg-brand-600 hover:bg-brand-700 text-white text-sm font-semibold"><?= $editingExam ? 'Save Changes' : 'Create Examination' ?></button>
    </form>

    <!-- Assign Student to Examination -->
    <form method="post" class="bg-white rounded-2xl border border-slate-200 p-5 shadow-sm flex flex-wrap items-end gap-3">
      <input type="hidden" name="csrf_token" value="<?= Security::e($__vmCsrf) ?>">
      <input type="hidden" name="action" value="assign_student">
      <div class="flex-1 min-w-[200px]">
        <label class="block text-xs font-semibold text-slate-600 mb-1">Assign Student to Exam (optional override for enrolled check)</label>
        <select name="exam_id" required class="w-full rounded-xl border border-slate-300 px-3 py-2 text-sm">
          <?php foreach ($exams as $ex): ?>
            <option value="<?= (int) $ex['id'] ?>"><?= Security::e((string) $ex['title']) ?></option>
          <?php endforeach; ?>
        </select>
      </div>
      <div class="flex-1 min-w-[220px]">
        <label class="block text-xs font-semibold text-slate-600 mb-1">Student Email</label>
        <input name="student_email" type="email" required placeholder="student@example.com" class="w-full rounded-xl border border-slate-300 px-3 py-2 text-sm">
      </div>
      <button type="submit" class="px-4 py-2 rounded-xl bg-slate-900 hover:bg-slate-800 text-white text-sm font-semibold">Assign Student</button>
    </form>

    <!-- Existing Exams Table -->
    <div class="bg-white rounded-2xl border border-slate-200 shadow-sm overflow-x-auto">
      <table class="w-full text-sm text-left">
        <thead class="bg-slate-50 text-xs uppercase text-slate-500 border-b border-slate-200">
          <tr>
            <th class="px-4 py-3">Title</th>
            <th class="px-4 py-3">Course / Instructor</th>
            <th class="px-4 py-3">Duration</th>
            <th class="px-4 py-3">Questions / Marks</th>
            <th class="px-4 py-3">Status</th>
            <th class="px-4 py-3">Actions</th>
          </tr>
        </thead>
        <tbody class="divide-y divide-slate-100">
          <?php foreach ($exams as $ex): ?>
            <tr>
              <td class="px-4 py-3 font-semibold"><?= Security::e((string) $ex['title']) ?></td>
              <td class="px-4 py-3 text-xs text-slate-600"><?= Security::e((string) $ex['course_title']) ?><br><span class="text-slate-400"><?= Security::e((string) $ex['instructor_name']) ?></span></td>
              <td class="px-4 py-3 text-xs"><?= (int) $ex['duration_minutes'] ?> min</td>
              <td class="px-4 py-3 text-xs"><?= (int) $ex['q_count'] ?> Qs / <?= Security::e((string) $ex['total_marks']) ?> pts</td>
              <td class="px-4 py-3"><span class="px-2 py-0.5 rounded-full text-xs font-semibold bg-slate-100"><?= Security::e((string) $ex['status']) ?></span></td>
              <td class="px-4 py-3 flex flex-wrap gap-1.5">
                <a href="?tab=exams&edit_exam=<?= (int) $ex['id'] ?>" class="px-2.5 py-1 rounded-lg bg-amber-50 text-amber-800 text-xs font-semibold">Edit</a>
                <a href="?tab=questions&exam_id=<?= (int) $ex['id'] ?>" class="px-2.5 py-1 rounded-lg bg-brand-50 text-brand-700 text-xs font-semibold">Questions</a>
                <a href="?export_csv=<?= (int) $ex['id'] ?>" class="px-2.5 py-1 rounded-lg bg-emerald-50 text-emerald-700 text-xs font-semibold">Export CSV</a>
                <form method="post" onsubmit="return confirm('Delete this examination and all its questions?');">
                  <input type="hidden" name="csrf_token" value="<?= Security::e($__vmCsrf) ?>">
                  <input type="hidden" name="action" value="delete_exam">
                  <input type="hidden" name="exam_id" value="<?= (int) $ex['id'] ?>">
                  <button class="px-2.5 py-1 rounded-lg bg-rose-50 text-rose-700 text-xs font-semibold">Delete</button>
                </form>
              </td>
            </tr>
          <?php endforeach; ?>
        </tbody>
      </table>
    </div>

  <?php elseif ($tab === 'questions'): ?>
    <div class="grid lg:grid-cols-12 gap-6">
      <div class="lg:col-span-7 space-y-6">
        <form method="post" enctype="multipart/form-data" class="bg-white rounded-2xl border border-slate-200 p-6 shadow-sm space-y-4">
          <input type="hidden" name="csrf_token" value="<?= Security::e($__vmCsrf) ?>">
          <input type="hidden" name="action" value="add_question">
          <h2 class="font-display text-lg font-bold">Add Question Manually</h2>
          <div class="grid sm:grid-cols-2 gap-3">
            <div>
              <label class="block text-xs font-semibold text-slate-600 mb-1">Exam (optional for bank)</label>
              <select name="exam_id" class="w-full rounded-xl border border-slate-300 px-3 py-2 text-sm">
                <?php foreach ($exams as $ex): ?>
                  <option value="<?= (int) $ex['id'] ?>" <?= (int) $ex['id'] === $selectedExamId ? 'selected' : '' ?>><?= Security::e((string) $ex['title']) ?></option>
                <?php endforeach; ?>
              </select>
            </div>
            <div>
              <label class="block text-xs font-semibold text-slate-600 mb-1">Question Type</label>
              <select name="question_type" id="qTypeSelect" class="w-full rounded-xl border border-slate-300 px-3 py-2 text-sm">
                <?php foreach (ExamService::QUESTION_TYPES as $k => $lbl): ?>
                  <option value="<?= Security::e($k) ?>"><?= Security::e($lbl) ?></option>
                <?php endforeach; ?>
              </select>
            </div>
            <div>
              <label class="block text-xs font-semibold text-slate-600 mb-1">Category</label>
              <select name="category_id" class="w-full rounded-xl border border-slate-300 px-3 py-2 text-sm">
                <option value="">Uncategorized</option>
                <?php foreach ($categories as $cat): ?>
                  <option value="<?= (int) $cat['id'] ?>"><?= Security::e((string) $cat['name']) ?></option>
                <?php endforeach; ?>
              </select>
            </div>
            <div class="grid grid-cols-2 gap-2">
              <div>
                <label class="block text-xs font-semibold text-slate-600 mb-1">Marks</label>
                <input name="marks" type="number" step="0.25" min="0.25" value="2" class="w-full rounded-xl border border-slate-300 px-3 py-2 text-sm">
              </div>
              <div>
                <label class="block text-xs font-semibold text-slate-600 mb-1">Difficulty</label>
                <select name="difficulty" class="w-full rounded-xl border border-slate-300 px-3 py-2 text-sm">
                  <option value="easy">Easy</option>
                  <option value="medium" selected>Medium</option>
                  <option value="hard">Hard</option>
                </select>
              </div>
            </div>
          </div>
          <div>
            <label class="block text-xs font-semibold text-slate-600 mb-1">Question Text</label>
            <textarea name="question_text" required rows="3" class="w-full rounded-xl border border-slate-300 px-3 py-2 text-sm"></textarea>
          </div>
          <div>
            <label class="block text-xs font-semibold text-slate-600 mb-1">Optional Image (JPG/PNG/WebP, max 3 MB)</label>
            <input name="question_image" type="file" accept=".jpg,.jpeg,.png,.webp" class="text-xs">
          </div>
          <div id="optionsBox" class="space-y-2 border border-slate-200 rounded-xl p-3 bg-slate-50">
            <div class="text-xs font-semibold text-slate-600">Options (for MCQ, Multiple Select, Matching)</div>
            <?php for ($i = 0; $i < 4; $i++): ?>
              <div class="flex items-center gap-2">
                <input type="checkbox" name="opt_correct[]" value="<?= $i ?>" title="Correct answer" class="rounded">
                <input name="opt_text[]" placeholder="Option <?= chr(65 + $i) ?> / Match prompt" class="flex-1 rounded-lg border border-slate-300 px-2.5 py-1.5 text-xs bg-white">
                <input name="opt_target[]" placeholder="Match target (Matching only)" class="w-40 rounded-lg border border-slate-300 px-2.5 py-1.5 text-xs bg-white">
              </div>
            <?php endfor; ?>
          </div>
          <div>
            <label class="block text-xs font-semibold text-slate-600 mb-1">Correct Answer (True/False: true|false &bull; Fill-Blank: separate accepted answers with | &bull; Short/Essay: rubric note)</label>
            <input name="correct_answer" class="w-full rounded-xl border border-slate-300 px-3 py-2 text-sm">
          </div>
          <div>
            <label class="block text-xs font-semibold text-slate-600 mb-1">Explanation (shown after publication if enabled)</label>
            <textarea name="explanation" rows="2" class="w-full rounded-xl border border-slate-300 px-3 py-2 text-sm"></textarea>
          </div>
          <button type="submit" class="px-5 py-2.5 rounded-xl bg-brand-600 hover:bg-brand-700 text-white text-sm font-semibold">Add Question</button>
        </form>
      </div>

      <div class="lg:col-span-5 space-y-6">
        <form method="post" enctype="multipart/form-data" class="bg-white rounded-2xl border border-slate-200 p-5 shadow-sm space-y-3">
          <input type="hidden" name="csrf_token" value="<?= Security::e($__vmCsrf) ?>">
          <input type="hidden" name="action" value="import_csv">
          <div class="flex items-center justify-between gap-2">
            <h2 class="font-display text-base font-bold">Bulk CSV Question Import</h2>
            <a href="?download_csv_template=1" class="text-[11px] font-semibold text-brand-600 hover:underline">Download Template</a>
          </div>
          <p class="text-[11px] text-slate-500">Header: <code>question_type,question_text,marks,difficulty,explanation,options_pipe,correct_answers_pipe,match_targets_pipe</code></p>
          <select name="exam_id" required class="w-full rounded-xl border border-slate-300 px-3 py-2 text-xs">
            <?php foreach ($exams as $ex): ?>
              <option value="<?= (int) $ex['id'] ?>" <?= (int) $ex['id'] === $selectedExamId ? 'selected' : '' ?>><?= Security::e((string) $ex['title']) ?></option>
            <?php endforeach; ?>
          </select>
          <input type="file" name="csv_file" accept=".csv" required class="text-xs">
          <button type="submit" class="w-full py-2 rounded-xl bg-slate-900 text-white text-xs font-semibold">Import CSV Questions</button>
        </form>

        <form method="post" class="bg-white rounded-2xl border border-slate-200 p-5 shadow-sm space-y-2.5">
          <input type="hidden" name="csrf_token" value="<?= Security::e($__vmCsrf) ?>">
          <input type="hidden" name="action" value="add_category">
          <h2 class="font-display text-base font-bold">Add Question Category</h2>
          <input name="category_name" required maxlength="100" placeholder="Category name (e.g. Algorithms)" class="w-full rounded-xl border border-slate-300 px-3 py-1.5 text-xs">
          <input name="category_desc" maxlength="300" placeholder="Short description (optional)" class="w-full rounded-xl border border-slate-300 px-3 py-1.5 text-xs">
          <button type="submit" class="w-full py-1.5 rounded-xl bg-brand-50 text-brand-700 hover:bg-brand-100 text-xs font-semibold">Add Category</button>
        </form>

        <div class="bg-white rounded-2xl border border-slate-200 p-5 shadow-sm space-y-3">
          <h2 class="font-display text-base font-bold">Questions in Selected Exam (<?= count($selectedQuestions) ?>)</h2>
          <div class="space-y-2 max-h-96 overflow-y-auto">
            <?php foreach ($selectedQuestions as $i => $sq): ?>
              <div class="border border-slate-200 rounded-xl p-3 text-xs space-y-1.5">
                <div class="flex items-center justify-between font-bold text-slate-500">
                  <span>Q<?= $i + 1 ?> &bull; <?= Security::e(strtoupper((string) $sq['question_type'])) ?></span>
                  <div class="flex items-center gap-2">
                    <span><?= Security::e((string) $sq['marks']) ?> pts</span>
                    <form method="post" onsubmit="return confirm('Delete this question?');">
                      <input type="hidden" name="csrf_token" value="<?= Security::e($__vmCsrf) ?>">
                      <input type="hidden" name="action" value="delete_question">
                      <input type="hidden" name="question_id" value="<?= (int) $sq['id'] ?>">
                      <button class="text-rose-600 hover:underline font-semibold">Delete</button>
                    </form>
                  </div>
                </div>
                <div class="text-slate-800"><?= Security::e((string) $sq['question_text']) ?></div>
              </div>
            <?php endforeach; ?>
          </div>
        </div>
      </div>
    </div>

  <?php elseif ($tab === 'submissions'): ?>
    <?php if ($gradingMeta): ?>
      <form method="post" class="bg-white rounded-2xl border border-brand-400 p-6 shadow-sm space-y-4">
        <input type="hidden" name="csrf_token" value="<?= Security::e($__vmCsrf) ?>">
        <input type="hidden" name="action" value="save_grades">
        <input type="hidden" name="attempt_id" value="<?= (int) $gradingMeta['id'] ?>">
        <div class="flex justify-between items-center">
          <div>
            <h2 class="font-display text-xl font-bold">Grading: <?= Security::e((string) $gradingMeta['student_name']) ?></h2>
            <p class="text-xs text-slate-500"><?= Security::e((string) $gradingMeta['exam_title']) ?> &bull; Attempt #<?= (int) $gradingMeta['attempt_number'] ?></p>
          </div>
          <a href="?tab=submissions" class="text-xs font-semibold text-slate-500 hover:underline">Cancel</a>
        </div>
        <div class="space-y-3">
          <?php foreach ($gradingRows as $gr): ?>
            <div class="rounded-xl border border-slate-200 p-4 space-y-2 bg-slate-50">
              <div class="flex justify-between text-xs font-bold">
                <span><?= Security::e(strtoupper((string) $gr['question_type'])) ?></span>
                <span>Max: <?= Security::e((string) $gr['max_marks']) ?></span>
              </div>
              <p class="text-sm font-medium text-slate-900"><?= Security::e((string) $gr['question_text']) ?></p>
              <div class="text-xs bg-white border border-slate-200 rounded-lg p-2.5"><strong>Student Answer:</strong> <?= Security::e((string) $gr['answer_json']) ?></div>
              <div class="grid sm:grid-cols-4 gap-2">
                <input type="number" step="0.25" min="0" max="<?= Security::e((string) $gr['max_marks']) ?>"
                       name="marks[<?= (int) $gr['id'] ?>]" value="<?= Security::e((string) $gr['awarded_marks']) ?>"
                       class="rounded-lg border border-slate-300 px-2.5 py-1.5 text-xs bg-white">
                <input type="text" name="feedback[<?= (int) $gr['id'] ?>]" value="<?= Security::e((string) ($gr['instructor_feedback'] ?? '')) ?>"
                       placeholder="Per-question feedback" class="sm:col-span-3 rounded-lg border border-slate-300 px-2.5 py-1.5 text-xs bg-white">
              </div>
            </div>
          <?php endforeach; ?>
        </div>
        <div>
          <label class="block text-xs font-semibold text-slate-600 mb-1">Overall Instructor Feedback</label>
          <textarea name="overall_feedback" rows="2" class="w-full rounded-xl border border-slate-300 px-3 py-2 text-sm"><?= Security::e((string) ($gradingMeta['overall_feedback'] ?? '')) ?></textarea>
        </div>
        <div class="flex flex-wrap items-center gap-4">
          <label class="inline-flex items-center gap-2 text-sm"><input type="checkbox" name="publish_now" checked class="rounded"> Publish result to student immediately</label>
          <button type="submit" class="px-5 py-2 rounded-xl bg-emerald-600 hover:bg-emerald-700 text-white text-sm font-semibold">Save Grades</button>
        </div>
      </form>
    <?php endif; ?>

    <div class="bg-white rounded-2xl border border-slate-200 shadow-sm overflow-x-auto">
      <table class="w-full text-sm text-left">
        <thead class="bg-slate-50 text-xs uppercase text-slate-500 border-b border-slate-200">
          <tr>
            <th class="px-4 py-3">Student</th>
            <th class="px-4 py-3">Examination</th>
            <th class="px-4 py-3">Score</th>
            <th class="px-4 py-3">Status</th>
            <th class="px-4 py-3">Actions</th>
          </tr>
        </thead>
        <tbody class="divide-y divide-slate-100">
          <?php foreach ($submissions as $s): ?>
            <tr>
              <td class="px-4 py-3"><div class="font-semibold"><?= Security::e((string) $s['student_name']) ?></div><div class="text-xs text-slate-400"><?= Security::e((string) $s['student_email']) ?></div></td>
              <td class="px-4 py-3 text-xs"><?= Security::e((string) $s['exam_title']) ?></td>
              <td class="px-4 py-3 text-xs font-bold"><?= Security::e((string) $s['obtained_marks']) ?> / <?= Security::e((string) $s['total_marks']) ?> (<?= Security::e((string) $s['percentage']) ?>%)</td>
              <td class="px-4 py-3"><span class="px-2 py-0.5 rounded-full text-xs font-semibold <?= $s['grading_status'] === 'published' ? 'bg-emerald-100 text-emerald-700' : 'bg-amber-100 text-amber-800' ?>"><?= Security::e((string) $s['grading_status']) ?></span></td>
              <td class="px-4 py-3 flex gap-1.5">
                <a href="?tab=submissions&grade_attempt=<?= (int) $s['attempt_id'] ?>" class="px-2.5 py-1 rounded-lg bg-brand-50 text-brand-700 text-xs font-semibold">Grade / Review</a>
                <?php if ($s['grading_status'] !== 'published'): ?>
                  <form method="post">
                    <input type="hidden" name="csrf_token" value="<?= Security::e($__vmCsrf) ?>">
                    <input type="hidden" name="action" value="publish_result">
                    <input type="hidden" name="attempt_id" value="<?= (int) $s['attempt_id'] ?>">
                    <button class="px-2.5 py-1 rounded-lg bg-emerald-50 text-emerald-700 text-xs font-semibold">Publish</button>
                  </form>
                <?php endif; ?>
              </td>
            </tr>
          <?php endforeach; ?>
        </tbody>
      </table>
    </div>
  <?php endif; ?>
</div>
<?php require_once __DIR__ . '/../includes/footer.php'; ?>
