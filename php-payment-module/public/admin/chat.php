<?php
declare(strict_types=1);

require_once __DIR__ . '/../../src/Database.php';
require_once __DIR__ . '/../../src/Security.php';

$admin = Security::requireAdmin();
$pdo = Database::connection();
$flash = '';

if ($_SERVER['REQUEST_METHOD'] === 'POST') {
    Security::verifyCsrf($_POST['csrf_token'] ?? null);
    $action = (string) ($_POST['action'] ?? '');
    if ($action === 'broadcast') {
        $title = trim((string) ($_POST['title'] ?? ''));
        $msg = trim((string) ($_POST['message'] ?? ''));
        $roleFilter = (string) ($_POST['target_role'] ?? 'all');
        if ($title !== '' && $msg !== '') {
            $uSql = $roleFilter === 'all' ? 'SELECT id FROM users WHERE blocked = 0' : 'SELECT id FROM users WHERE blocked = 0 AND role = ?';
            $uStmt = $pdo->prepare($uSql);
            $uStmt->execute($roleFilter === 'all' ? [] : [$roleFilter]);
            $ids = $uStmt->fetchAll(PDO::FETCH_COLUMN);
            $ins = $pdo->prepare("INSERT INTO notifications (user_id, category, title, message) VALUES (?, 'announcement', ?, ?)");
            foreach ($ids as $uid) {
                $ins->execute([(int) $uid, substr($title, 0, 120), substr($msg, 0, 400)]);
            }
            $flash = 'Announcement sent to ' . count($ids) . ' user(s).';
        }
    } elseif ($action === 'resolve_inquiry' && !empty($_POST['id'])) {
        $pdo->prepare("UPDATE contact_messages SET status = 'resolved' WHERE id = ?")->execute([(int) $_POST['id']]);
        $flash = 'Inquiry marked as resolved.';
    }
}

$inquiries = $pdo->query('SELECT * FROM contact_messages ORDER BY id DESC LIMIT 50')->fetchAll();
$recentConvs = $pdo->query(
    'SELECT c.id, c.topic, c.last_message_at,
            (SELECT COUNT(*) FROM messages m WHERE m.conversation_id = c.id) AS msg_count
     FROM conversations c ORDER BY COALESCE(c.last_message_at, c.created_at) DESC LIMIT 30'
)->fetchAll();

$pageTitle = 'Admin Chat Management';
require_once __DIR__ . '/../includes/header.php';
?>
<div class="max-w-6xl mx-auto px-4 sm:px-6 lg:px-8 py-10 space-y-8">
  <div class="flex flex-wrap items-center justify-between gap-4">
    <div>
      <h1 class="font-display text-3xl font-bold">Chat Management &amp; Announcements</h1>
      <p class="text-sm text-slate-600">Send announcements, monitor conversation volume, and handle contact inquiries.</p>
    </div>
    <a href="/admin/dashboard.php" class="px-4 py-2 rounded-xl border border-slate-300 bg-white text-sm font-semibold">&larr; Dashboard</a>
  </div>

  <?php if ($flash !== ''): ?>
    <div class="rounded-xl p-3.5 text-sm font-medium bg-emerald-50 text-emerald-800 border border-emerald-200"><?= Security::e($flash) ?></div>
  <?php endif; ?>

  <div class="grid lg:grid-cols-2 gap-6">
    <form method="post" class="bg-white rounded-2xl border border-slate-200 p-6 shadow-sm space-y-3">
      <input type="hidden" name="csrf_token" value="<?= Security::e($__vmCsrf) ?>">
      <input type="hidden" name="action" value="broadcast">
      <h2 class="font-display text-lg font-bold">Broadcast Announcement</h2>
      <input name="title" required maxlength="120" placeholder="Announcement title" class="w-full rounded-xl border border-slate-300 px-3 py-2 text-sm">
      <select name="target_role" class="w-full rounded-xl border border-slate-300 px-3 py-2 text-sm">
        <option value="all">All Active Users</option>
        <option value="student">Students Only</option>
        <option value="teacher">Instructors Only</option>
        <option value="administrator">Administrators Only</option>
      </select>
      <textarea name="message" required rows="3" maxlength="400" placeholder="Announcement message..." class="w-full rounded-xl border border-slate-300 px-3 py-2 text-sm"></textarea>
      <button type="submit" class="px-5 py-2 rounded-xl bg-brand-600 hover:bg-brand-700 text-white text-sm font-semibold">Send Broadcast</button>
    </form>

    <div class="bg-white rounded-2xl border border-slate-200 p-6 shadow-sm">
      <h2 class="font-display text-lg font-bold mb-3">Recent Conversations</h2>
      <div class="divide-y divide-slate-100 max-h-64 overflow-y-auto text-sm">
        <?php foreach ($recentConvs as $rc): ?>
          <div class="py-2.5 flex justify-between items-center">
            <div>
              <div class="font-semibold text-slate-800"><?= Security::e((string) $rc['topic']) ?></div>
              <div class="text-xs text-slate-400">Last activity: <?= Security::e((string) ($rc['last_message_at'] ?: 'New')) ?></div>
            </div>
            <span class="px-2 py-0.5 rounded-full bg-slate-100 text-xs font-semibold"><?= (int) $rc['msg_count'] ?> msgs</span>
          </div>
        <?php endforeach; ?>
      </div>
    </div>
  </div>

  <div class="bg-white rounded-2xl border border-slate-200 p-6 shadow-sm">
    <h2 class="font-display text-lg font-bold mb-4">Contact Page Inquiries</h2>
    <div class="overflow-x-auto">
      <table class="w-full text-sm text-left">
        <thead class="text-xs uppercase text-slate-500 border-b border-slate-200">
          <tr><th class="py-2 pr-4">From</th><th class="py-2 pr-4">Subject / Message</th><th class="py-2 pr-4">Status</th><th class="py-2">Action</th></tr>
        </thead>
        <tbody class="divide-y divide-slate-100">
          <?php foreach ($inquiries as $inq): ?>
            <tr>
              <td class="py-3 pr-4 align-top"><div class="font-semibold"><?= Security::e((string) $inq['full_name']) ?></div><div class="text-xs text-slate-400"><?= Security::e((string) $inq['email']) ?></div></td>
              <td class="py-3 pr-4 align-top"><div class="font-semibold"><?= Security::e((string) $inq['subject']) ?></div><div class="text-xs text-slate-600 mt-0.5"><?= Security::e((string) $inq['message']) ?></div></td>
              <td class="py-3 pr-4 align-top"><span class="px-2 py-0.5 rounded-full text-xs font-semibold bg-slate-100"><?= Security::e((string) $inq['status']) ?></span></td>
              <td class="py-3 align-top">
                <?php if ($inq['status'] !== 'resolved'): ?>
                  <form method="post">
                    <input type="hidden" name="csrf_token" value="<?= Security::e($__vmCsrf) ?>">
                    <input type="hidden" name="action" value="resolve_inquiry">
                    <input type="hidden" name="id" value="<?= (int) $inq['id'] ?>">
                    <button class="px-3 py-1 rounded-lg bg-emerald-50 text-emerald-700 text-xs font-semibold">Resolve</button>
                  </form>
                <?php endif; ?>
              </td>
            </tr>
          <?php endforeach; ?>
        </tbody>
      </table>
    </div>
  </div>
</div>
<?php require_once __DIR__ . '/../includes/footer.php'; ?>
