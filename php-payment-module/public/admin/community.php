<?php
declare(strict_types=1);

require_once __DIR__ . '/../../config/config.php';
require_once __DIR__ . '/../../src/Database.php';
require_once __DIR__ . '/../../src/Security.php';
require_once __DIR__ . '/../../src/TelegramService.php';

$admin = Security::requireAdmin();
$pdo = Database::connection();
$tg = new TelegramService($pdo);
$flash = '';
$flashType = 'success';

if ($_SERVER['REQUEST_METHOD'] === 'POST') {
    Security::verifyCsrf($_POST['csrf_token'] ?? null);
    try {
        $tg->saveCommunitySettings($_POST, (int) $admin['id']);
        $flash = 'Community and Telegram settings updated successfully.';
    } catch (Throwable $e) {
        $flash = $e->getMessage();
        $flashType = 'danger';
    }
}

$settings = $tg->getCommunitySettings();
$webhookUrl = rtrim(Config::get('APP_URL', 'https://yourdomain.example'), '/') . '/webhook_telegram.php';
$pageTitle = 'Community & Telegram Settings';
require_once __DIR__ . '/../includes/header.php';
?>
<div class="max-w-4xl mx-auto px-4 sm:px-6 lg:px-8 py-10 space-y-6">
  <div class="flex flex-wrap items-center justify-between gap-4">
    <div>
      <h1 class="font-display text-3xl font-bold">Community &amp; Telegram Integration</h1>
      <p class="text-sm text-slate-600">Manage official Telegram links, community copy, and monitor optional Bot API configuration.</p>
    </div>
    <a href="/admin/dashboard.php" class="px-4 py-2 rounded-xl border border-slate-300 bg-white text-sm font-semibold">&larr; Dashboard</a>
  </div>

  <?php if ($flash !== ''): ?>
    <div class="rounded-xl p-3.5 text-sm font-medium <?= $flashType === 'success' ? 'bg-emerald-50 text-emerald-800 border border-emerald-200' : 'bg-rose-50 text-rose-800 border border-rose-200' ?>">
      <?= Security::e($flash) ?>
    </div>
  <?php endif; ?>

  <div class="bg-white rounded-2xl border border-slate-200 p-6 shadow-sm space-y-2">
    <h2 class="font-display text-base font-bold">Telegram Bot API Environment Status (secrets stay strictly in server .env)</h2>
    <div class="flex flex-wrap gap-2 text-xs">
      <span class="px-2.5 py-1 rounded-full font-semibold <?= Config::has('TELEGRAM_BOT_TOKEN') ? 'bg-emerald-100 text-emerald-800' : 'bg-amber-100 text-amber-800' ?>">
        TELEGRAM_BOT_TOKEN: <?= Config::has('TELEGRAM_BOT_TOKEN') ? 'Configured' : 'Not Configured' ?>
      </span>
      <span class="px-2.5 py-1 rounded-full font-semibold <?= Config::has('TELEGRAM_WEBHOOK_SECRET') ? 'bg-emerald-100 text-emerald-800' : 'bg-amber-100 text-amber-800' ?>">
        TELEGRAM_WEBHOOK_SECRET: <?= Config::has('TELEGRAM_WEBHOOK_SECRET') ? 'Configured' : 'Not Configured' ?>
      </span>
    </div>
    <p class="text-xs text-slate-500 pt-1">Webhook endpoint: <code><?= Security::e($webhookUrl) ?></code>. Direct Telegram links work independently without a bot.</p>
  </div>

  <form method="post" class="bg-white rounded-2xl border border-slate-200 p-6 shadow-sm space-y-4">
    <input type="hidden" name="csrf_token" value="<?= Security::e($__vmCsrf) ?>">
    <div class="grid sm:grid-cols-2 gap-4">
      <div>
        <label class="block text-xs font-semibold text-slate-600 mb-1">Official Contact URL</label>
        <input name="telegram_contact_url" type="url" required value="<?= Security::e($settings['telegram_contact_url']) ?>" class="w-full rounded-xl border border-slate-300 px-3 py-2 text-sm">
      </div>
      <div>
        <label class="block text-xs font-semibold text-slate-600 mb-1">Official Contact Username</label>
        <input name="telegram_contact_username" required value="<?= Security::e($settings['telegram_contact_username']) ?>" class="w-full rounded-xl border border-slate-300 px-3 py-2 text-sm">
      </div>
      <div>
        <label class="block text-xs font-semibold text-slate-600 mb-1">Education Community URL</label>
        <input name="telegram_community_url" type="url" required value="<?= Security::e($settings['telegram_community_url']) ?>" class="w-full rounded-xl border border-slate-300 px-3 py-2 text-sm">
      </div>
      <div>
        <label class="block text-xs font-semibold text-slate-600 mb-1">Education Community Username</label>
        <input name="telegram_community_username" required value="<?= Security::e($settings['telegram_community_username']) ?>" class="w-full rounded-xl border border-slate-300 px-3 py-2 text-sm">
      </div>
    </div>
    <div>
      <label class="block text-xs font-semibold text-slate-600 mb-1">Homepage Community Heading</label>
      <input name="community_heading" required value="<?= Security::e($settings['community_heading']) ?>" class="w-full rounded-xl border border-slate-300 px-3 py-2 text-sm">
    </div>
    <div>
      <label class="block text-xs font-semibold text-slate-600 mb-1">Community Description</label>
      <textarea name="community_description" rows="2" class="w-full rounded-xl border border-slate-300 px-3 py-2 text-sm"><?= Security::e($settings['community_description']) ?></textarea>
    </div>
    <div>
      <label class="block text-xs font-semibold text-slate-600 mb-1">Community Guidelines (one per line)</label>
      <textarea name="community_guidelines" rows="5" class="w-full rounded-xl border border-slate-300 px-3 py-2 text-sm"><?= Security::e($settings['community_guidelines']) ?></textarea>
    </div>
    <button type="submit" class="px-5 py-2.5 rounded-xl bg-brand-600 hover:bg-brand-700 text-white text-sm font-semibold">Save Community Settings</button>
  </form>
</div>
<?php require_once __DIR__ . '/../includes/footer.php'; ?>
