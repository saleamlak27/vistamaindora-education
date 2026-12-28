<?php
declare(strict_types=1);

require_once __DIR__ . '/../src/Security.php';
$user = Security::requireAuth();

$pageTitle = 'My Learning';
$activeNav = 'learning';
require_once __DIR__ . '/includes/header.php';

$enrolled = [];
$recentResults = [];
try {
    $pdo = Database::connection();
    $eStmt = $pdo->prepare(
        "SELECT c.id, c.title, c.category, c.level, en.unlocked_at,
                (SELECT COUNT(*) FROM exams ex WHERE ex.course_id = c.id AND ex.status = 'published') AS open_exams
         FROM enrollments en
         JOIN courses c ON c.id = en.course_id
         WHERE en.user_id = ? AND en.access_status = 'active'
         ORDER BY en.unlocked_at DESC"
    );
    $eStmt->execute([(int) $user['id']]);
    $enrolled = $eStmt->fetchAll();

    $rStmt = $pdo->prepare(
        "SELECT r.attempt_id, r.obtained_marks, r.total_marks, r.percentage, r.passed, r.grading_status, r.published_at,
                ex.title AS exam_title
         FROM exam_results r
         JOIN exams ex ON ex.id = r.exam_id
         WHERE r.student_id = ?
         ORDER BY r.created_at DESC LIMIT 6"
    );
    $rStmt->execute([(int) $user['id']]);
    $recentResults = $rStmt->fetchAll();
} catch (Throwable) {}
?>
<div class="max-w-7xl mx-auto px-4 sm:px-6 lg:px-8 py-10 space-y-8">
  <div class="flex flex-wrap items-center justify-between gap-4">
    <div>
      <h1 class="font-display text-3xl font-bold">Welcome back, <?= Security::e($user['full_name']) ?></h1>
      <p class="text-sm text-slate-600 mt-1">Role: <?= Security::e(Security::roleLabel($user['role'])) ?> &bull; Track courses, examinations, results, and receipts.</p>
    </div>
    <div class="flex flex-wrap gap-2">
      <a href="/exams.php" class="px-4 py-2 rounded-xl bg-brand-600 hover:bg-brand-700 text-white text-sm font-semibold">Examinations</a>
      <a href="/chat.php" class="px-4 py-2 rounded-xl border border-slate-300 bg-white hover:bg-slate-50 text-sm font-semibold">VistaMindora Chat</a>
      <a href="/transactions.php" class="px-4 py-2 rounded-xl border border-slate-300 bg-white hover:bg-slate-50 text-sm font-semibold">Receipts</a>
    </div>
  </div>

  <div class="grid grid-cols-2 sm:grid-cols-3 lg:grid-cols-5 gap-3">
    <a href="/exams.php" class="bg-white rounded-2xl border border-slate-200 hover:border-brand-500 p-4 shadow-sm transition">
      <div class="text-xs font-bold uppercase tracking-wider text-brand-600">Exams</div>
      <div class="font-semibold text-sm text-slate-900 mt-1">My Examinations</div>
    </a>
    <a href="/exams.php?tab=published" class="bg-white rounded-2xl border border-slate-200 hover:border-brand-500 p-4 shadow-sm transition">
      <div class="text-xs font-bold uppercase tracking-wider text-emerald-600">Scores</div>
      <div class="font-semibold text-sm text-slate-900 mt-1">Examination Results</div>
    </a>
    <a href="/chat.php" class="bg-white rounded-2xl border border-slate-200 hover:border-brand-500 p-4 shadow-sm transition">
      <div class="text-xs font-bold uppercase tracking-wider text-sky-600">Chat</div>
      <div class="font-semibold text-sm text-slate-900 mt-1">VistaMindora Chat</div>
    </a>
    <a href="/community.php" class="bg-white rounded-2xl border border-slate-200 hover:border-brand-500 p-4 shadow-sm transition">
      <div class="text-xs font-bold uppercase tracking-wider text-indigo-600">Telegram</div>
      <div class="font-semibold text-sm text-slate-900 mt-1">Community</div>
    </a>
    <a href="/notifications.php" class="bg-white rounded-2xl border border-slate-200 hover:border-brand-500 p-4 shadow-sm transition">
      <div class="text-xs font-bold uppercase tracking-wider text-amber-600">Alerts</div>
      <div class="font-semibold text-sm text-slate-900 mt-1">Notifications</div>
    </a>
  </div>

  <div class="grid lg:grid-cols-3 gap-6">
    <section class="lg:col-span-2 bg-white rounded-2xl border border-slate-200 p-6 shadow-sm">
      <h2 class="font-display text-xl font-bold mb-4">Enrolled Courses (<?= count($enrolled) ?>)</h2>
      <?php if (count($enrolled) === 0): ?>
        <p class="text-sm text-slate-500">You don&apos;t have active course enrollments yet. <a href="/courses.php" class="text-brand-600 font-semibold hover:underline">Browse courses &rarr;</a></p>
      <?php else: ?>
        <div class="divide-y divide-slate-100">
          <?php foreach ($enrolled as $c): ?>
            <div class="py-4 flex flex-wrap items-center justify-between gap-3">
              <div>
                <h3 class="font-semibold text-slate-900"><?= Security::e((string) $c['title']) ?></h3>
                <p class="text-xs text-slate-500"><?= Security::e((string) ($c['category'] ?? 'General')) ?> &bull; <?= Security::e((string) ($c['level'] ?? 'Beginner')) ?> &bull; Unlocked <?= Security::e((string) $c['unlocked_at']) ?></p>
              </div>
              <a href="/exams.php" class="px-3 py-1.5 rounded-lg bg-brand-50 text-brand-700 text-xs font-semibold hover:bg-brand-100">
                <?= (int) $c['open_exams'] ?> Open Exam(s)
              </a>
            </div>
          <?php endforeach; ?>
        </div>
      <?php endif; ?>
    </section>

    <section class="bg-white rounded-2xl border border-slate-200 p-6 shadow-sm">
      <h2 class="font-display text-xl font-bold mb-4">Recent Exam Results</h2>
      <?php if (count($recentResults) === 0): ?>
        <p class="text-sm text-slate-500">No examination attempts recorded yet.</p>
      <?php else: ?>
        <div class="space-y-3">
          <?php foreach ($recentResults as $r): ?>
            <a href="/exam_result.php?attempt_id=<?= (int) $r['attempt_id'] ?>" class="block rounded-xl border border-slate-200 p-3 hover:border-brand-500 transition">
              <div class="font-semibold text-sm text-slate-900"><?= Security::e((string) $r['exam_title']) ?></div>
              <?php if ($r['grading_status'] === 'published'): ?>
                <div class="flex items-center justify-between text-xs mt-1">
                  <span class="font-bold text-slate-700"><?= Security::e((string) $r['obtained_marks']) ?> / <?= Security::e((string) $r['total_marks']) ?> (<?= Security::e((string) $r['percentage']) ?>%)</span>
                  <span class="px-2 py-0.5 rounded-full font-semibold <?= (int) $r['passed'] === 1 ? 'bg-emerald-100 text-emerald-700' : 'bg-rose-100 text-rose-700' ?>">
                    <?= (int) $r['passed'] === 1 ? 'Pass' : 'Fail' ?>
                  </span>
                </div>
              <?php else: ?>
                <div class="text-xs text-amber-700 mt-1 font-medium">Pending publication</div>
              <?php endif; ?>
            </a>
          <?php endforeach; ?>
        </div>
      <?php endif; ?>
    </section>
  </div>
</div>
<?php require_once __DIR__ . '/includes/footer.php'; ?>
