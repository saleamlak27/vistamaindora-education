<?php
declare(strict_types=1);

require_once __DIR__ . '/../../src/Database.php';
require_once __DIR__ . '/../../src/Security.php';

$actor = Security::requireInstructorOrAdmin();
$isAdmin = Security::isAdmin($actor);
$pageTitle = 'Instructor Dashboard';
$activeNav = '';
require_once __DIR__ . '/../includes/header.php';

$stats = [
    'my_exams' => 0,
    'active_exams' => 0,
    'questions' => 0,
    'submissions' => 0,
    'pending_grading' => 0,
    'unread_messages' => 0,
];

try {
    $pdo = Database::connection();
    if ($isAdmin) {
        $stats['my_exams'] = (int) $pdo->query('SELECT COUNT(*) FROM exams')->fetchColumn();
        $stats['active_exams'] = (int) $pdo->query("SELECT COUNT(*) FROM exams WHERE status = 'published'")->fetchColumn();
        $stats['questions'] = (int) $pdo->query('SELECT COUNT(*) FROM exam_questions')->fetchColumn();
        $stats['submissions'] = (int) $pdo->query('SELECT COUNT(*) FROM exam_results')->fetchColumn();
        $stats['pending_grading'] = (int) $pdo->query("SELECT COUNT(*) FROM exam_results WHERE grading_status = 'pending_review'")->fetchColumn();
    } else {
        $uid = (int) $actor['id'];
        $s1 = $pdo->prepare('SELECT COUNT(*) FROM exams WHERE instructor_id = ?');
        $s1->execute([$uid]); $stats['my_exams'] = (int) $s1->fetchColumn();

        $s2 = $pdo->prepare("SELECT COUNT(*) FROM exams WHERE instructor_id = ? AND status = 'published'");
        $s2->execute([$uid]); $stats['active_exams'] = (int) $s2->fetchColumn();

        $s3 = $pdo->prepare('SELECT COUNT(*) FROM exam_questions q JOIN exams e ON e.id = q.exam_id WHERE e.instructor_id = ?');
        $s3->execute([$uid]); $stats['questions'] = (int) $s3->fetchColumn();

        $s4 = $pdo->prepare('SELECT COUNT(*) FROM exam_results r JOIN exams e ON e.id = r.exam_id WHERE e.instructor_id = ?');
        $s4->execute([$uid]); $stats['submissions'] = (int) $s4->fetchColumn();

        $s5 = $pdo->prepare("SELECT COUNT(*) FROM exam_results r JOIN exams e ON e.id = r.exam_id WHERE e.instructor_id = ? AND r.grading_status = 'pending_review'");
        $s5->execute([$uid]); $stats['pending_grading'] = (int) $s5->fetchColumn();
    }
    $s6 = $pdo->prepare('SELECT COALESCE(SUM(unread_count), 0) FROM conversation_participants WHERE user_id = ?');
    $s6->execute([(int) $actor['id']]);
    $stats['unread_messages'] = (int) $s6->fetchColumn();
} catch (Throwable) {}
?>
<div class="max-w-7xl mx-auto px-4 sm:px-6 lg:px-8 py-10 space-y-8">
  <div class="flex flex-wrap items-center justify-between gap-4">
    <div>
      <span class="text-xs font-bold uppercase tracking-wider text-indigo-600">Instructor Workspace</span>
      <h1 class="font-display text-3xl font-bold mt-1">Welcome, <?= Security::e($actor['full_name']) ?></h1>
      <p class="text-sm text-slate-600 mt-1">Manage your assigned courses, examinations, grading queue, and student messages.</p>
    </div>
    <a href="/instructor/exams.php?tab=exams" class="px-5 py-2.5 rounded-xl bg-brand-600 hover:bg-brand-700 text-white text-sm font-semibold">+ Create Examination</a>
  </div>

  <div class="grid grid-cols-2 md:grid-cols-3 lg:grid-cols-6 gap-4">
    <div class="bg-white rounded-2xl border border-slate-200 p-4 shadow-sm"><div class="text-xs text-slate-500">My Examinations</div><div class="text-2xl font-display font-bold text-slate-900 mt-1"><?= $stats['my_exams'] ?></div></div>
    <div class="bg-white rounded-2xl border border-slate-200 p-4 shadow-sm"><div class="text-xs text-slate-500">Active Exams</div><div class="text-2xl font-display font-bold text-brand-600 mt-1"><?= $stats['active_exams'] ?></div></div>
    <div class="bg-white rounded-2xl border border-slate-200 p-4 shadow-sm"><div class="text-xs text-slate-500">Question Bank</div><div class="text-2xl font-display font-bold text-indigo-600 mt-1"><?= $stats['questions'] ?></div></div>
    <div class="bg-white rounded-2xl border border-slate-200 p-4 shadow-sm"><div class="text-xs text-slate-500">Submissions</div><div class="text-2xl font-display font-bold text-slate-700 mt-1"><?= $stats['submissions'] ?></div></div>
    <div class="bg-white rounded-2xl border border-slate-200 p-4 shadow-sm"><div class="text-xs text-slate-500">Pending Grading</div><div class="text-2xl font-display font-bold text-amber-600 mt-1"><?= $stats['pending_grading'] ?></div></div>
    <div class="bg-white rounded-2xl border border-slate-200 p-4 shadow-sm"><div class="text-xs text-slate-500">Unread Messages</div><div class="text-2xl font-display font-bold text-sky-600 mt-1"><?= $stats['unread_messages'] ?></div></div>
  </div>

  <div class="grid sm:grid-cols-2 lg:grid-cols-3 gap-5">
    <a href="/instructor/exams.php?tab=exams" class="bg-white rounded-2xl border border-slate-200 p-6 hover:border-brand-500 shadow-sm transition">
      <h2 class="font-display font-bold text-lg mb-1">My Examinations</h2>
      <p class="text-sm text-slate-600">View, edit, schedule, publish, and export reports for your assigned examinations.</p>
    </a>
    <a href="/instructor/exams.php?tab=exams" class="bg-white rounded-2xl border border-slate-200 p-6 hover:border-brand-500 shadow-sm transition">
      <h2 class="font-display font-bold text-lg mb-1">Create Examination</h2>
      <p class="text-sm text-slate-600">Set exam duration, pass mark, schedule windows, instructions, and attempt limits.</p>
    </a>
    <a href="/instructor/exams.php?tab=questions" class="bg-white rounded-2xl border border-slate-200 p-6 hover:border-brand-500 shadow-sm transition">
      <h2 class="font-display font-bold text-lg mb-1">Question Bank</h2>
      <p class="text-sm text-slate-600">Author all 7 question types manually, add categories, or bulk import via CSV.</p>
    </a>
    <a href="/instructor/exams.php?tab=submissions" class="bg-white rounded-2xl border border-slate-200 p-6 hover:border-brand-500 shadow-sm transition">
      <h2 class="font-display font-bold text-lg mb-1">Student Submissions</h2>
      <p class="text-sm text-slate-600">Monitor incoming attempts and publish verified student scores.</p>
    </a>
    <a href="/instructor/exams.php?tab=submissions" class="bg-white rounded-2xl border border-slate-200 p-6 hover:border-brand-500 shadow-sm transition">
      <h2 class="font-display font-bold text-lg mb-1">Grade Examination</h2>
      <p class="text-sm text-slate-600">Manually grade short-answer and essay questions with written feedback.</p>
    </a>
    <a href="/chat.php" class="bg-white rounded-2xl border border-slate-200 p-6 hover:border-brand-500 shadow-sm transition">
      <h2 class="font-display font-bold text-lg mb-1">Student Messages</h2>
      <p class="text-sm text-slate-600">Reply privately to students and administrators inside VistaMindora Chat.</p>
    </a>
  </div>
</div>
<?php require_once __DIR__ . '/../includes/footer.php'; ?>
