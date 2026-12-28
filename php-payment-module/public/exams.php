<?php
declare(strict_types=1);

require_once __DIR__ . '/../src/Security.php';
$user = Security::requireAuth();

$pageTitle = 'Examinations';
$activeNav = 'exams';
require_once __DIR__ . '/includes/header.php';
require_once __DIR__ . '/../src/ExamService.php';

$pdo = Database::connection();
$examSvc = new ExamService($pdo);
$allExams = [];
$history = [];

try {
    $allExams = $examSvc->getStudentExams((int) $user['id']);
    $hStmt = $pdo->prepare(
        'SELECT a.id AS attempt_id, a.attempt_number, a.submitted_at, a.status AS attempt_status,
                e.title AS exam_title, c.title AS course_title,
                r.obtained_marks, r.total_marks, r.percentage, r.passed, r.grading_status
         FROM exam_attempts a
         JOIN exams e ON e.id = a.exam_id
         JOIN courses c ON c.id = e.course_id
         LEFT JOIN exam_results r ON r.attempt_id = a.id
         WHERE a.student_id = ?
         ORDER BY a.id DESC'
    );
    $hStmt->execute([(int) $user['id']]);
    $history = $hStmt->fetchAll();
} catch (Throwable) {}

$now = time();
$upcoming = [];
$active = [];
$available = [];
$completed = [];
$pendingResults = [];
$publishedResults = [];

foreach ($allExams as $ex) {
    $startTs = !empty($ex['start_time']) ? strtotime((string) $ex['start_time']) : null;
    $endTs = !empty($ex['end_time']) ? strtotime((string) $ex['end_time']) : null;
    if (!empty($ex['active_attempt_id'])) {
        $active[] = $ex;
    } elseif ($ex['status'] === 'scheduled' || ($startTs !== null && $startTs > $now)) {
        $upcoming[] = $ex;
    } elseif ($ex['status'] === 'published' && ($endTs === null || $endTs > $now) && (int) $ex['attempts_used'] < (int) $ex['max_attempts']) {
        $available[] = $ex;
    } elseif ((int) $ex['attempts_used'] > 0 || $ex['status'] === 'closed') {
        $completed[] = $ex;
    }
}
foreach ($history as $h) {
    if ($h['grading_status'] === 'published') {
        $publishedResults[] = $h;
    } elseif (in_array($h['grading_status'], ['pending_review', 'graded'], true)) {
        $pendingResults[] = $h;
    }
}

$tab = (string) ($_GET['tab'] ?? 'all');
$tabs = [
    'all' => 'Available & Active (' . (count($active) + count($available)) . ')',
    'upcoming' => 'Upcoming (' . count($upcoming) . ')',
    'completed' => 'Completed (' . count($completed) . ')',
    'pending' => 'Pending Results (' . count($pendingResults) . ')',
    'published' => 'Published Results (' . count($publishedResults) . ')',
    'history' => 'History (' . count($history) . ')',
];

function renderExamCard(array $ex, string $csrf): void
{
    $isResume = !empty($ex['active_attempt_id']);
    $canStart = $ex['status'] === 'published' && (int) $ex['attempts_used'] < (int) $ex['max_attempts'];
    $statusBadge = match (true) {
        $isResume => ['In Progress', 'bg-amber-100 text-amber-800'],
        $ex['status'] === 'scheduled' => ['Upcoming', 'bg-sky-100 text-sky-800'],
        $ex['status'] === 'closed' => ['Closed', 'bg-slate-200 text-slate-700'],
        (int) $ex['attempts_used'] >= (int) $ex['max_attempts'] => ['Completed', 'bg-emerald-100 text-emerald-800'],
        default => ['Available', 'bg-brand-50 text-brand-700'],
    };
    ?>
    <article class="bg-white rounded-2xl border border-slate-200 p-5 shadow-sm flex flex-col">
      <div class="flex items-start justify-between gap-2 mb-3">
        <span class="px-2.5 py-1 rounded-full text-xs font-semibold <?= $statusBadge[1] ?>"><?= Security::e($statusBadge[0]) ?></span>
        <span class="text-xs font-semibold text-slate-500"><?= (int) $ex['duration_minutes'] ?> min</span>
      </div>
      <h3 class="font-display font-bold text-lg text-slate-900 mb-1"><?= Security::e((string) $ex['title']) ?></h3>
      <p class="text-xs text-slate-500 mb-4"><?= Security::e((string) ($ex['subject'] ?: $ex['course_title'])) ?> &bull; Instructor: <?= Security::e((string) $ex['instructor_name']) ?></p>

      <dl class="grid grid-cols-2 gap-y-2 text-xs text-slate-600 mb-5 flex-1">
        <div><dt class="text-slate-400">Exam Date</dt><dd class="font-semibold text-slate-800"><?= Security::e((string) ($ex['exam_date'] ?: 'Flexible')) ?></dd></div>
        <div><dt class="text-slate-400">Start Time</dt><dd class="font-semibold text-slate-800"><?= !empty($ex['start_time']) ? Security::e(date('M j, H:i', strtotime((string) $ex['start_time']))) : 'Open Now' ?></dd></div>
        <div><dt class="text-slate-400">Questions</dt><dd class="font-semibold text-slate-800"><?= (int) $ex['question_count'] ?></dd></div>
        <div><dt class="text-slate-400">Total / Pass</dt><dd class="font-semibold text-slate-800"><?= Security::e((string) $ex['total_marks']) ?> / <?= Security::e((string) $ex['pass_mark']) ?></dd></div>
        <div><dt class="text-slate-400">Attempts</dt><dd class="font-semibold text-slate-800"><?= (int) $ex['attempts_used'] ?> / <?= (int) $ex['max_attempts'] ?></dd></div>
      </dl>

      <div class="pt-3 border-t border-slate-100 flex items-center gap-2">
        <?php if ($isResume || $canStart): ?>
          <a href="/take_exam.php?exam_id=<?= (int) $ex['id'] ?>"
             class="flex-1 text-center py-2.5 px-4 rounded-xl bg-brand-600 hover:bg-brand-700 text-white text-sm font-semibold transition">
            <?= $isResume ? 'Resume Exam' : 'Start Exam' ?>
          </a>
        <?php elseif (!empty($ex['latest_result_id'])): ?>
          <a href="/exam_result.php?exam_id=<?= (int) $ex['id'] ?>"
             class="flex-1 text-center py-2.5 px-4 rounded-xl bg-slate-100 hover:bg-slate-200 text-slate-800 text-sm font-semibold transition">
            View Result
          </a>
        <?php else: ?>
          <span class="flex-1 text-center py-2.5 px-4 rounded-xl bg-slate-100 text-slate-500 text-sm font-medium">Not Open</span>
        <?php endif; ?>
      </div>
    </article>
    <?php
}
?>
<div class="max-w-7xl mx-auto px-4 sm:px-6 lg:px-8 py-10 space-y-6">
  <div class="flex flex-wrap items-end justify-between gap-4">
    <div>
      <h1 class="font-display text-3xl font-bold">Examinations</h1>
      <p class="text-sm text-slate-600 mt-1">Server-timed assessments, pending reviews, and published results.</p>
    </div>
    <?php if (Security::isAdmin($user)): ?>
      <a href="/admin/exams.php" class="px-4 py-2 rounded-xl bg-amber-100 hover:bg-amber-200 text-amber-900 text-sm font-semibold">Manage Exams (Admin)</a>
    <?php elseif (Security::isInstructor($user)): ?>
      <a href="/instructor/dashboard.php" class="px-4 py-2 rounded-xl bg-indigo-100 hover:bg-indigo-200 text-indigo-900 text-sm font-semibold">Instructor Dashboard</a>
    <?php endif; ?>
  </div>

  <!-- Summary Cards -->
  <div class="grid grid-cols-2 md:grid-cols-4 gap-4">
    <div class="bg-white rounded-2xl border border-slate-200 p-4 shadow-sm"><div class="text-xs text-slate-500">Available / Active</div><div class="text-2xl font-display font-bold text-brand-600 mt-1"><?= count($active) + count($available) ?></div></div>
    <div class="bg-white rounded-2xl border border-slate-200 p-4 shadow-sm"><div class="text-xs text-slate-500">Upcoming</div><div class="text-2xl font-display font-bold text-sky-600 mt-1"><?= count($upcoming) ?></div></div>
    <div class="bg-white rounded-2xl border border-slate-200 p-4 shadow-sm"><div class="text-xs text-slate-500">Pending Results</div><div class="text-2xl font-display font-bold text-amber-600 mt-1"><?= count($pendingResults) ?></div></div>
    <div class="bg-white rounded-2xl border border-slate-200 p-4 shadow-sm"><div class="text-xs text-slate-500">Published Results</div><div class="text-2xl font-display font-bold text-emerald-600 mt-1"><?= count($publishedResults) ?></div></div>
  </div>

  <!-- Filter Tabs -->
  <div class="flex flex-wrap gap-2 border-b border-slate-200 pb-3">
    <?php foreach ($tabs as $key => $label): ?>
      <a href="/exams.php?tab=<?= Security::e($key) ?>"
         class="px-3.5 py-2 rounded-xl text-xs sm:text-sm font-semibold transition <?= $tab === $key ? 'bg-brand-600 text-white' : 'bg-white border border-slate-200 text-slate-700 hover:bg-slate-50' ?>">
        <?= Security::e($label) ?>
      </a>
    <?php endforeach; ?>
  </div>

  <?php if (in_array($tab, ['all', 'upcoming', 'completed'], true)): ?>
    <?php $list = $tab === 'upcoming' ? $upcoming : ($tab === 'completed' ? $completed : array_merge($active, $available)); ?>
    <?php if (count($list) === 0): ?>
      <div class="bg-white rounded-2xl border border-dashed border-slate-300 p-12 text-center text-sm text-slate-500">
        No examinations in this category yet. Enroll in a course or ask your instructor to assign an examination.
      </div>
    <?php else: ?>
      <div class="grid sm:grid-cols-2 lg:grid-cols-3 gap-6">
        <?php foreach ($list as $ex): renderExamCard($ex, $__vmCsrf); endforeach; ?>
      </div>
    <?php endif; ?>
  <?php else: ?>
    <?php $rows = $tab === 'pending' ? $pendingResults : ($tab === 'published' ? $publishedResults : $history); ?>
    <?php if (count($rows) === 0): ?>
      <div class="bg-white rounded-2xl border border-dashed border-slate-300 p-12 text-center text-sm text-slate-500">No records yet.</div>
    <?php else: ?>
      <div class="bg-white rounded-2xl border border-slate-200 shadow-sm overflow-x-auto">
        <table class="w-full text-sm text-left">
          <thead class="bg-slate-50 text-xs uppercase text-slate-500 border-b border-slate-200">
            <tr>
              <th class="px-4 py-3">Examination</th>
              <th class="px-4 py-3">Course</th>
              <th class="px-4 py-3">Attempt</th>
              <th class="px-4 py-3">Submitted</th>
              <th class="px-4 py-3">Score</th>
              <th class="px-4 py-3">Status</th>
              <th class="px-4 py-3">Action</th>
            </tr>
          </thead>
          <tbody class="divide-y divide-slate-100">
            <?php foreach ($rows as $r): ?>
              <tr>
                <td class="px-4 py-3 font-semibold text-slate-900"><?= Security::e((string) $r['exam_title']) ?></td>
                <td class="px-4 py-3 text-slate-600"><?= Security::e((string) $r['course_title']) ?></td>
                <td class="px-4 py-3">#<?= (int) $r['attempt_number'] ?></td>
                <td class="px-4 py-3 text-slate-500 text-xs"><?= Security::e((string) ($r['submitted_at'] ?: 'In Progress')) ?></td>
                <td class="px-4 py-3 font-semibold">
                  <?php if ($r['grading_status'] === 'published'): ?>
                    <?= Security::e((string) $r['obtained_marks']) ?> / <?= Security::e((string) $r['total_marks']) ?> (<?= Security::e((string) $r['percentage']) ?>%)
                  <?php else: ?>
                    <span class="text-slate-400">Hidden</span>
                  <?php endif; ?>
                </td>
                <td class="px-4 py-3">
                  <?php if ($r['grading_status'] === 'published'): ?>
                    <span class="px-2.5 py-1 rounded-full text-xs font-semibold <?= (int) $r['passed'] === 1 ? 'bg-emerald-100 text-emerald-700' : 'bg-rose-100 text-rose-700' ?>">
                      <?= (int) $r['passed'] === 1 ? 'Pass' : 'Fail' ?>
                    </span>
                  <?php elseif ($r['attempt_status'] === 'in_progress'): ?>
                    <span class="px-2.5 py-1 rounded-full text-xs font-semibold bg-amber-100 text-amber-800">In Progress</span>
                  <?php else: ?>
                    <span class="px-2.5 py-1 rounded-full text-xs font-semibold bg-slate-100 text-slate-700">Pending Review</span>
                  <?php endif; ?>
                </td>
                <td class="px-4 py-3">
                  <?php if ($r['attempt_status'] === 'in_progress'): ?>
                    <a href="/take_exam.php?attempt_id=<?= (int) $r['attempt_id'] ?>" class="text-xs font-semibold text-brand-600 hover:underline">Resume</a>
                  <?php else: ?>
                    <a href="/exam_result.php?attempt_id=<?= (int) $r['attempt_id'] ?>" class="text-xs font-semibold text-brand-600 hover:underline">View</a>
                  <?php endif; ?>
                </td>
              </tr>
            <?php endforeach; ?>
          </tbody>
        </table>
      </div>
    <?php endif; ?>
  <?php endif; ?>
</div>
<?php require_once __DIR__ . '/includes/footer.php'; ?>
