<?php
declare(strict_types=1);

require_once __DIR__ . '/../src/Database.php';
require_once __DIR__ . '/../src/Security.php';
require_once __DIR__ . '/../src/ExamService.php';

$user = Security::requireAuth();
$pdo = Database::connection();
$examSvc = new ExamService($pdo);

$attemptId = (int) ($_GET['attempt_id'] ?? 0);
$examId = (int) ($_GET['exam_id'] ?? 0);

if ($attemptId <= 0 && $examId > 0) {
    $find = $pdo->prepare('SELECT id FROM exam_attempts WHERE exam_id = ? AND student_id = ? ORDER BY id DESC LIMIT 1');
    $find->execute([$examId, (int) $user['id']]);
    $attemptId = (int) $find->fetchColumn();
}

$stmt = $pdo->prepare(
    'SELECT r.*, a.submitted_at, a.attempt_number, a.status AS attempt_status,
            e.title AS exam_title, e.pass_mark, e.show_answers_after_publish,
            u.full_name AS student_name, c.title AS course_title
     FROM exam_attempts a
     JOIN exams e ON e.id = a.exam_id
     JOIN courses c ON c.id = e.course_id
     JOIN users u ON u.id = a.student_id
     LEFT JOIN exam_results r ON r.attempt_id = a.id
     WHERE a.id = ? LIMIT 1'
);
$stmt->execute([$attemptId]);
$res = $stmt->fetch();

if (!$res) {
    http_response_code(404);
    exit('Result not found.');
}
$isOwner = (int) $res['student_id'] === (int) $user['id'];
if (!$isOwner && !Security::isAdmin($user) && !Security::isInstructor($user)) {
    http_response_code(403);
    exit('Forbidden.');
}

$isPublished = ($res['grading_status'] ?? '') === 'published';
$showAnswers = $isPublished && (int) $res['show_answers_after_publish'] === 1;
$breakdown = [];
if ($showAnswers) {
    $questions = $examSvc->getExamQuestions((int) $res['exam_id'], true);
    $answersMap = $examSvc->getAttemptAnswersMap($attemptId);
    foreach ($questions as $q) {
        $breakdown[] = ['q' => $q, 'ans' => $answersMap[(int) $q['id']] ?? null];
    }
}

$pageTitle = 'Exam Result';
$activeNav = 'exams';
require_once __DIR__ . '/includes/header.php';
?>
<div class="max-w-4xl mx-auto px-4 sm:px-6 lg:px-8 py-10 space-y-6">
  <div class="flex flex-wrap items-center justify-between gap-3">
    <a href="/exams.php" class="text-sm font-semibold text-brand-600 hover:underline">&larr; Back to Examinations</a>
    <?php if ($isPublished): ?>
      <button onclick="window.print()" class="px-4 py-2 rounded-xl border border-slate-300 bg-white text-xs font-semibold no-print">Print Result</button>
    <?php endif; ?>
  </div>

  <div class="bg-white rounded-2xl border border-slate-200 p-8 shadow-sm">
    <div class="flex flex-wrap items-start justify-between gap-4 mb-6">
      <div>
        <div class="text-xs font-bold uppercase tracking-wider text-brand-600"><?= Security::e((string) $res['course_title']) ?></div>
        <h1 class="font-display text-2xl sm:text-3xl font-bold mt-1"><?= Security::e((string) $res['exam_title']) ?></h1>
        <p class="text-sm text-slate-500 mt-1">Student: <?= Security::e((string) $res['student_name']) ?> &bull; Submitted: <?= Security::e((string) ($res['submitted_at'] ?: 'Pending')) ?></p>
      </div>
      <?php if ($isPublished): ?>
        <span class="px-4 py-1.5 rounded-full text-sm font-bold <?= (int) $res['passed'] === 1 ? 'bg-emerald-100 text-emerald-800' : 'bg-rose-100 text-rose-800' ?>">
          <?= (int) $res['passed'] === 1 ? 'PASS' : 'FAIL' ?>
        </span>
      <?php else: ?>
        <span class="px-4 py-1.5 rounded-full text-sm font-bold bg-amber-100 text-amber-800">Awaiting Publication</span>
      <?php endif; ?>
    </div>

    <?php if ($isPublished): ?>
      <div class="grid grid-cols-3 gap-4 mb-6">
        <div class="rounded-xl bg-slate-50 border border-slate-200 p-4 text-center">
          <div class="text-xs text-slate-500">Obtained Marks</div>
          <div class="text-2xl font-display font-bold text-slate-900 mt-1"><?= Security::e((string) $res['obtained_marks']) ?> / <?= Security::e((string) $res['total_marks']) ?></div>
        </div>
        <div class="rounded-xl bg-slate-50 border border-slate-200 p-4 text-center">
          <div class="text-xs text-slate-500">Percentage</div>
          <div class="text-2xl font-display font-bold text-brand-600 mt-1"><?= Security::e((string) $res['percentage']) ?>%</div>
        </div>
        <div class="rounded-xl bg-slate-50 border border-slate-200 p-4 text-center">
          <div class="text-xs text-slate-500">Pass Mark</div>
          <div class="text-2xl font-display font-bold text-slate-700 mt-1"><?= Security::e((string) $res['pass_mark']) ?></div>
        </div>
      </div>

      <?php if (!empty($res['instructor_feedback'])): ?>
        <div class="rounded-xl bg-indigo-50 border border-indigo-200 p-4 text-sm text-indigo-900">
          <strong>Instructor Feedback:</strong> <?= Security::e((string) $res['instructor_feedback']) ?>
        </div>
      <?php endif; ?>
    <?php else: ?>
      <div class="rounded-xl bg-amber-50 border border-amber-200 p-5 text-sm text-amber-900">
        Your examination submission has been securely recorded. Scores and answer keys remain hidden until your instructor completes grading and publishes the results.
      </div>
    <?php endif; ?>
  </div>

  <?php if ($showAnswers && count($breakdown) > 0): ?>
    <div class="bg-white rounded-2xl border border-slate-200 p-6 shadow-sm space-y-5">
      <h2 class="font-display text-xl font-bold">Answer Review</h2>
      <?php foreach ($breakdown as $i => $row): $q = $row['q']; $a = $row['ans']; ?>
        <div class="border border-slate-200 rounded-xl p-4 space-y-2">
          <div class="flex items-center justify-between gap-2 text-xs">
            <span class="font-bold text-slate-500">Q<?= $i + 1 ?> &bull; <?= Security::e(strtoupper((string) $q['question_type'])) ?></span>
            <span class="font-bold <?= ((int) ($a['is_correct'] ?? 0) === 1) ? 'text-emerald-700' : 'text-rose-700' ?>">
              <?= Security::e((string) ($a['awarded_marks'] ?? 0)) ?> / <?= Security::e((string) $q['marks']) ?> marks
            </span>
          </div>
          <p class="font-medium text-sm text-slate-900"><?= Security::e((string) $q['question_text']) ?></p>
          <?php if (!empty($q['explanation'])): ?>
            <p class="text-xs text-slate-600 bg-slate-50 p-2.5 rounded-lg"><strong>Explanation:</strong> <?= Security::e((string) $q['explanation']) ?></p>
          <?php endif; ?>
          <?php if (!empty($a['instructor_feedback'])): ?>
            <p class="text-xs text-indigo-800 bg-indigo-50 p-2.5 rounded-lg"><strong>Feedback:</strong> <?= Security::e((string) $a['instructor_feedback']) ?></p>
          <?php endif; ?>
        </div>
      <?php endforeach; ?>
    </div>
  <?php endif; ?>
</div>
<?php require_once __DIR__ . '/includes/footer.php'; ?>
