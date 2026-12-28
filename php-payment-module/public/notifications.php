<?php
declare(strict_types=1);

require_once __DIR__ . '/../src/Security.php';
$user = Security::requireAuth();

$pageTitle = 'Notifications';
$activeNav = '';
require_once __DIR__ . '/includes/header.php';

$pdo = Database::connection();
if ($_SERVER['REQUEST_METHOD'] === 'POST') {
    Security::verifyCsrf($_POST['csrf_token'] ?? null);
    $action = (string) ($_POST['action'] ?? '');
    if ($action === 'mark_all') {
        $pdo->prepare('UPDATE notifications SET is_read = 1 WHERE user_id = ?')->execute([(int) $user['id']]);
    } elseif ($action === 'mark_one' && !empty($_POST['id'])) {
        $pdo->prepare('UPDATE notifications SET is_read = 1 WHERE id = ? AND user_id = ?')->execute([(int) $_POST['id'], (int) $user['id']]);
    }
    header('Location: /notifications.php');
    exit;
}

$filter = (string) ($_GET['filter'] ?? 'all');
$sql = 'SELECT * FROM notifications WHERE user_id = ?';
if ($filter === 'unread') {
    $sql .= ' AND is_read = 0';
}
$sql .= ' ORDER BY id DESC LIMIT 100';
$stmt = $pdo->prepare($sql);
$stmt->execute([(int) $user['id']]);
$items = $stmt->fetchAll();
?>
<div class="max-w-4xl mx-auto px-4 sm:px-6 lg:px-8 py-10">
  <div class="flex flex-wrap items-center justify-between gap-4 mb-6">
    <div>
      <h1 class="font-display text-3xl font-bold">Notifications</h1>
      <p class="text-sm text-slate-600 mt-1">New messages, instructor replies, exam alerts, and announcements.</p>
    </div>
    <div class="flex gap-2">
      <a href="/notifications.php?filter=all" class="px-3 py-1.5 rounded-lg text-xs font-semibold <?= $filter !== 'unread' ? 'bg-brand-600 text-white' : 'bg-white border border-slate-200 text-slate-700' ?>">All</a>
      <a href="/notifications.php?filter=unread" class="px-3 py-1.5 rounded-lg text-xs font-semibold <?= $filter === 'unread' ? 'bg-brand-600 text-white' : 'bg-white border border-slate-200 text-slate-700' ?>">Unread</a>
      <form method="post">
        <input type="hidden" name="csrf_token" value="<?= Security::e($__vmCsrf) ?>">
        <button name="action" value="mark_all" class="px-3 py-1.5 rounded-lg text-xs font-semibold bg-slate-200 hover:bg-slate-300 text-slate-800">Mark All Read</button>
      </form>
    </div>
  </div>

  <?php if (count($items) === 0): ?>
    <div class="bg-white rounded-2xl border border-dashed border-slate-300 p-10 text-center text-sm text-slate-500">No notifications found.</div>
  <?php else: ?>
    <div class="space-y-3">
      <?php foreach ($items as $n): ?>
        <div class="bg-white rounded-2xl border <?= (int) $n['is_read'] === 0 ? 'border-brand-400 bg-brand-50/30' : 'border-slate-200' ?> p-4 flex items-start justify-between gap-4 shadow-sm">
          <div>
            <div class="flex items-center gap-2 mb-1">
              <span class="px-2 py-0.5 rounded-full text-[10px] font-bold uppercase bg-slate-100 text-slate-600"><?= Security::e((string) $n['category']) ?></span>
              <?php if ((int) $n['is_read'] === 0): ?>
                <span class="w-2 h-2 rounded-full bg-brand-600"></span>
              <?php endif; ?>
              <span class="text-xs text-slate-400"><?= Security::e((string) $n['created_at']) ?></span>
            </div>
            <h2 class="font-semibold text-sm text-slate-900"><?= Security::e((string) $n['title']) ?></h2>
            <p class="text-sm text-slate-600 mt-0.5"><?= Security::e((string) $n['message']) ?></p>
          </div>
          <?php if ((int) $n['is_read'] === 0): ?>
            <form method="post">
              <input type="hidden" name="csrf_token" value="<?= Security::e($__vmCsrf) ?>">
              <input type="hidden" name="id" value="<?= (int) $n['id'] ?>">
              <button name="action" value="mark_one" class="text-xs font-semibold text-brand-600 hover:underline whitespace-nowrap">Mark Read</button>
            </form>
          <?php endif; ?>
        </div>
      <?php endforeach; ?>
    </div>
  <?php endif; ?>
</div>
<?php require_once __DIR__ . '/includes/footer.php'; ?>
