<?php
declare(strict_types=1);

require_once __DIR__ . '/../../src/Database.php';
require_once __DIR__ . '/../../src/Security.php';

$admin = Security::requireAdmin();
$pageTitle = 'Admin Dashboard';
$activeNav = '';
require_once __DIR__ . '/../includes/header.php';

$stats = [
    'total_exams' => 0,
    'active_exams' => 0,
    'completed_exams' => 0,
    'total_attempts' => 0,
    'pending_grading' => 0,
    'published_results' => 0,
    'total_messages' => 0,
    'unread_support' => 0,
    'pending_payments' => 0,
    'new_inquiries' => 0,
];

try {
    $pdo = Database::connection();
    $stats['total_exams'] = (int) $pdo->query('SELECT COUNT(*) FROM exams')->fetchColumn();
    $stats['active_exams'] = (int) $pdo->query("SELECT COUNT(*) FROM exams WHERE status = 'published'")->fetchColumn();
    $stats['completed_exams'] = (int) $pdo->query("SELECT COUNT(*) FROM exams WHERE status = 'closed'")->fetchColumn();
    $stats['total_attempts'] = (int) $pdo->query('SELECT COUNT(*) FROM exam_attempts')->fetchColumn();
    $stats['pending_grading'] = (int) $pdo->query("SELECT COUNT(*) FROM exam_results WHERE grading_status = 'pending_review'")->fetchColumn();
    $stats['published_results'] = (int) $pdo->query("SELECT COUNT(*) FROM exam_results WHERE grading_status = 'published'")->fetchColumn();
    $stats['total_messages'] = (int) $pdo->query('SELECT COUNT(*) FROM messages')->fetchColumn();
    $stats['unread_support'] = (int) $pdo->query(
        "SELECT COALESCE(SUM(cp.unread_count), 0) FROM conversation_participants cp
         JOIN users u ON u.id = cp.user_id
         WHERE u.role IN ('admin','super_admin','administrator')"
    )->fetchColumn();
    $stats['pending_payments'] = (int) $pdo->query("SELECT COUNT(*) FROM payment_transactions WHERE status IN ('Pending','Processing')")->fetchColumn();
    $stats['new_inquiries'] = (int) $pdo->query("SELECT COUNT(*) FROM contact_messages WHERE status = 'new'")->fetchColumn();
} catch (Throwable) {}
?>
<div class="max-w-7xl mx-auto px-4 sm:px-6 lg:px-8 py-10 space-y-8">
  <div class="flex flex-wrap items-center justify-between gap-4">
    <div>
      <span class="text-xs font-bold uppercase tracking-wider text-amber-700">Administrator Console</span>
      <h1 class="font-display text-3xl font-bold mt-1">VistaMindora Admin Dashboard</h1>
      <p class="text-sm text-slate-600 mt-1">Real-time MySQL statistics across examinations, messaging, community, and payments.</p>
    </div>
    <a href="/admin/payments.php" class="px-4 py-2 rounded-xl bg-brand-600 hover:bg-brand-700 text-white text-sm font-semibold">Payment Reports (<?= $stats['pending_payments'] ?> pending)</a>
  </div>

  <!-- 8 Required Real MySQL Stats -->
  <div class="grid grid-cols-2 md:grid-cols-4 gap-4">
    <div class="bg-white rounded-2xl border border-slate-200 p-5 shadow-sm"><div class="text-xs text-slate-500">Total Examinations</div><div class="text-3xl font-display font-bold text-slate-900 mt-1"><?= $stats['total_exams'] ?></div></div>
    <div class="bg-white rounded-2xl border border-slate-200 p-5 shadow-sm"><div class="text-xs text-slate-500">Active Examinations</div><div class="text-3xl font-display font-bold text-brand-600 mt-1"><?= $stats['active_exams'] ?></div></div>
    <div class="bg-white rounded-2xl border border-slate-200 p-5 shadow-sm"><div class="text-xs text-slate-500">Completed Examinations</div><div class="text-3xl font-display font-bold text-slate-700 mt-1"><?= $stats['completed_exams'] ?></div></div>
    <div class="bg-white rounded-2xl border border-slate-200 p-5 shadow-sm"><div class="text-xs text-slate-500">Total Attempts</div><div class="text-3xl font-display font-bold text-indigo-600 mt-1"><?= $stats['total_attempts'] ?></div></div>
    <div class="bg-white rounded-2xl border border-slate-200 p-5 shadow-sm"><div class="text-xs text-slate-500">Pending Grading</div><div class="text-3xl font-display font-bold text-amber-600 mt-1"><?= $stats['pending_grading'] ?></div></div>
    <div class="bg-white rounded-2xl border border-slate-200 p-5 shadow-sm"><div class="text-xs text-slate-500">Published Results</div><div class="text-3xl font-display font-bold text-emerald-600 mt-1"><?= $stats['published_results'] ?></div></div>
    <div class="bg-white rounded-2xl border border-slate-200 p-5 shadow-sm"><div class="text-xs text-slate-500">Total Messages</div><div class="text-3xl font-display font-bold text-sky-600 mt-1"><?= $stats['total_messages'] ?></div></div>
    <div class="bg-white rounded-2xl border border-slate-200 p-5 shadow-sm"><div class="text-xs text-slate-500">Unread Support Messages</div><div class="text-3xl font-display font-bold text-rose-600 mt-1"><?= $stats['unread_support'] ?></div></div>
  </div>

  <!-- Admin Module Cards -->
  <div class="grid sm:grid-cols-2 lg:grid-cols-3 gap-5">
    <a href="/admin/exams.php?tab=exams" class="bg-white rounded-2xl border border-slate-200 p-6 hover:border-brand-500 shadow-sm transition">
      <h2 class="font-display font-bold text-lg mb-1">1. Examination Management</h2>
      <p class="text-sm text-slate-600">Create, edit, schedule, publish, delete exams, set durations, marks, and attempt limits.</p>
    </a>
    <a href="/admin/exams.php?tab=questions" class="bg-white rounded-2xl border border-slate-200 p-6 hover:border-brand-500 shadow-sm transition">
      <h2 class="font-display font-bold text-lg mb-1">2. Question Bank &amp; CSV Import</h2>
      <p class="text-sm text-slate-600">Manage all 7 question types, categories, images, and bulk CSV imports.</p>
    </a>
    <a href="/admin/exams.php?tab=submissions" class="bg-white rounded-2xl border border-slate-200 p-6 hover:border-brand-500 shadow-sm transition">
      <h2 class="font-display font-bold text-lg mb-1">3. Submissions &amp; Results</h2>
      <p class="text-sm text-slate-600">Review attempts, manually grade short answers/essays, publish results, and export CSV.</p>
    </a>
    <a href="/admin/chat.php" class="bg-white rounded-2xl border border-slate-200 p-6 hover:border-brand-500 shadow-sm transition">
      <h2 class="font-display font-bold text-lg mb-1">4. Chat &amp; Inquiries</h2>
      <p class="text-sm text-slate-600">Monitor communication, broadcast announcements, and handle <?= $stats['new_inquiries'] ?> new inquiry(ies).</p>
    </a>
    <a href="/admin/community.php" class="bg-white rounded-2xl border border-slate-200 p-6 hover:border-brand-500 shadow-sm transition">
      <h2 class="font-display font-bold text-lg mb-1">5. Community &amp; Telegram</h2>
      <p class="text-sm text-slate-600">Configure @VistaMindora, @VistaMindoraEducation, guidelines, and optional Bot API status.</p>
    </a>
    <a href="/admin/payments.php" class="bg-white rounded-2xl border border-slate-200 p-6 hover:border-brand-500 shadow-sm transition">
      <h2 class="font-display font-bold text-lg mb-1">6. Payment Reports</h2>
      <p class="text-sm text-slate-600">Reconcile Grey USA, Telebirr, CBE Birr, manual transfers, refunds, and audit logs.</p>
    </a>
    <a href="/admin/providers.php" class="bg-white rounded-2xl border border-slate-200 p-6 hover:border-brand-500 shadow-sm transition">
      <h2 class="font-display font-bold text-lg mb-1">7. Payment Providers</h2>
      <p class="text-sm text-slate-600">Enable/disable payment methods and manage instructions while keeping secrets in .env.</p>
    </a>
  </div>
</div>
<?php require_once __DIR__ . '/../includes/footer.php'; ?>
