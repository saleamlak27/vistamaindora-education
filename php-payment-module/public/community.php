<?php
declare(strict_types=1);

$pageTitle = 'VistaMindora Education Community';
$activeNav = 'community';
require_once __DIR__ . '/includes/header.php';

$tgService = null;
$userLink = null;
$flash = '';
$flashType = 'success';

try {
    $pdo = Database::connection();
    $tgService = new TelegramService($pdo);
    if ($_SERVER['REQUEST_METHOD'] === 'POST' && $__vmUser !== null) {
        Security::verifyCsrf($_POST['csrf_token'] ?? null);
        $tgUser = trim((string) ($_POST['telegram_username'] ?? ''));
        $optIn = isset($_POST['opt_in_notifications']);
        $tgService->saveUserConsent((int) $__vmUser['id'], $tgUser, $optIn);
        $flash = 'Your Telegram notification preferences have been saved.';
    }
    if ($__vmUser !== null) {
        $userLink = $tgService->getUserTelegramLink((int) $__vmUser['id']);
    }
} catch (Throwable $e) {
    $flash = $e->getMessage();
    $flashType = 'danger';
}

$guidelines = array_filter(array_map('trim', explode("\n", (string) ($__vmCommunity['community_guidelines'] ?? ''))));
?>

<section class="bg-gradient-to-br from-brand-900 to-brand-600 text-white py-14">
  <div class="max-w-5xl mx-auto px-4 sm:px-6 lg:px-8 text-center">
    <span class="inline-flex px-3 py-1 rounded-full bg-white/15 text-xs font-semibold uppercase tracking-wide mb-4">Official Community</span>
    <h1 class="font-display text-3xl sm:text-5xl font-bold mb-4">VistaMindora Education Community</h1>
    <p class="text-indigo-100 text-base sm:text-lg max-w-2xl mx-auto mb-8">
      <?= Security::e($__vmCommunity['community_description'] ?? 'Connect with fellow learners, receive educational updates, discover learning opportunities, and grow together with VistaMindora Education.') ?>
    </p>
    <div class="flex flex-wrap justify-center gap-3">
      <a href="<?= Security::e($__vmCommunity['telegram_community_url']) ?>" target="_blank" rel="noopener noreferrer"
         class="px-6 py-3 rounded-xl bg-[#229ED9] hover:bg-[#1b8cc2] font-bold text-sm shadow-lg transition">Join Telegram Community</a>
      <a href="/contact.php"
         class="px-6 py-3 rounded-xl bg-white text-brand-700 hover:bg-indigo-50 font-bold text-sm shadow-lg transition">Contact Administrator</a>
    </div>
  </div>
</section>

<div class="max-w-5xl mx-auto px-4 sm:px-6 lg:px-8 py-12 space-y-10">
  <?php if ($flash !== ''): ?>
    <div class="rounded-xl p-4 text-sm font-medium <?= $flashType === 'success' ? 'bg-emerald-50 text-emerald-800 border border-emerald-200' : 'bg-rose-50 text-rose-800 border border-rose-200' ?>">
      <?= Security::e($flash) ?>
    </div>
  <?php endif; ?>

  <!-- Official Telegram Cards -->
  <div class="grid md:grid-cols-2 gap-6">
    <div class="bg-white rounded-2xl border border-slate-200 p-6 shadow-sm flex flex-col">
      <div class="w-12 h-12 rounded-2xl bg-sky-50 text-[#229ED9] flex items-center justify-center mb-4">
        <svg class="w-6 h-6" viewBox="0 0 24 24" fill="currentColor"><path d="M9.78 18.65l.28-4.23 7.68-6.92c.34-.31-.07-.46-.52-.19L7.74 13.3 3.64 12c-.88-.25-.89-.86.2-1.3l15.97-6.16c.73-.33 1.43.18 1.15 1.3l-2.72 12.81c-.19.91-.74 1.13-1.5.71L12.6 16.3l-1.99 1.93c-.23.23-.42.42-.83.42z"/></svg>
      </div>
      <h2 class="font-display text-xl font-bold mb-1">Official Telegram Contact</h2>
      <div class="text-sm font-mono text-sky-700 mb-3"><?= Security::e($__vmCommunity['telegram_contact_username']) ?></div>
      <p class="text-sm text-slate-600 mb-5 flex-1">Direct communication for student questions, learning support, general inquiries, and collaboration.</p>
      <a href="<?= Security::e($__vmCommunity['telegram_contact_url']) ?>" target="_blank" rel="noopener noreferrer"
         class="inline-flex justify-center items-center gap-2 px-4 py-2.5 rounded-xl bg-[#229ED9] hover:bg-[#1b8cc2] text-white font-semibold text-sm transition">
        Chat with VistaMindora
      </a>
    </div>

    <div class="bg-white rounded-2xl border border-slate-200 p-6 shadow-sm flex flex-col">
      <div class="w-12 h-12 rounded-2xl bg-brand-50 text-brand-600 flex items-center justify-center mb-4">
        <svg class="w-6 h-6" viewBox="0 0 24 24" fill="currentColor"><path d="M9.78 18.65l.28-4.23 7.68-6.92c.34-.31-.07-.46-.52-.19L7.74 13.3 3.64 12c-.88-.25-.89-.86.2-1.3l15.97-6.16c.73-.33 1.43.18 1.15 1.3l-2.72 12.81c-.19.91-.74 1.13-1.5.71L12.6 16.3l-1.99 1.93c-.23.23-.42.42-.83.42z"/></svg>
      </div>
      <h2 class="font-display text-xl font-bold mb-1">Education Community Channel</h2>
      <div class="text-sm font-mono text-brand-700 mb-3"><?= Security::e($__vmCommunity['telegram_community_username']) ?></div>
      <p class="text-sm text-slate-600 mb-5 flex-1">Learning discussions, course announcements, study resources, student engagement, and educational updates.</p>
      <a href="<?= Security::e($__vmCommunity['telegram_community_url']) ?>" target="_blank" rel="noopener noreferrer"
         class="inline-flex justify-center items-center gap-2 px-4 py-2.5 rounded-xl bg-brand-600 hover:bg-brand-700 text-white font-semibold text-sm transition">
        Join Education Community
      </a>
    </div>
  </div>

  <!-- Benefits & Guidelines -->
  <div class="grid md:grid-cols-2 gap-6">
    <div class="bg-white rounded-2xl border border-slate-200 p-6 shadow-sm">
      <h2 class="font-display text-lg font-bold mb-4">Community Benefits</h2>
      <ul class="space-y-3 text-sm text-slate-700">
        <li class="flex gap-2.5"><span class="text-emerald-600 font-bold">&#10003;</span><span>Instant course updates and examination schedules</span></li>
        <li class="flex gap-2.5"><span class="text-emerald-600 font-bold">&#10003;</span><span>Study guides, peer Q&amp;A, and curated learning resources</span></li>
        <li class="flex gap-2.5"><span class="text-emerald-600 font-bold">&#10003;</span><span>Direct support channel with VistaMindora educators</span></li>
        <li class="flex gap-2.5"><span class="text-emerald-600 font-bold">&#10003;</span><span>Exclusive community workshops and announcements</span></li>
      </ul>
    </div>

    <div class="bg-white rounded-2xl border border-slate-200 p-6 shadow-sm">
      <h2 class="font-display text-lg font-bold mb-4">Community Guidelines</h2>
      <ul class="space-y-2.5 text-sm text-slate-700">
        <?php foreach ($guidelines as $line): ?>
          <li class="leading-relaxed"><?= Security::e($line) ?></li>
        <?php endforeach; ?>
      </ul>
    </div>
  </div>

  <!-- Optional Telegram Bot Opt-In Reminder Card -->
  <div class="bg-white rounded-2xl border border-slate-200 p-6 shadow-sm">
    <div class="flex flex-wrap items-center justify-between gap-2 mb-3">
      <h2 class="font-display text-lg font-bold">Optional Telegram Bot Reminders</h2>
      <span class="px-2.5 py-1 rounded-full text-xs font-semibold <?= TelegramService::isBotConfigured() ? 'bg-emerald-100 text-emerald-800' : 'bg-amber-100 text-amber-800' ?>">
        <?= TelegramService::isBotConfigured() ? 'Bot API Connected' : 'Direct Links Active (Bot Optional)' ?>
      </span>
    </div>
    <p class="text-sm text-slate-600 mb-4">
      The official Telegram links above always work independently. When an administrator enables an official Telegram Bot in server settings, opted-in learners can receive welcome messages, exam reminders, and academic notices. Private Telegram messages are not automatically mirrored into this website.
    </p>
    <?php if ($__vmUser !== null): ?>
      <form method="post" class="flex flex-col sm:flex-row gap-3 items-start sm:items-end">
        <input type="hidden" name="csrf_token" value="<?= Security::e($__vmCsrf) ?>">
        <div class="w-full sm:w-64">
          <label for="tg_user" class="block text-xs font-semibold text-slate-600 mb-1">Your Telegram Username (optional)</label>
          <input id="tg_user" name="telegram_username" type="text" maxlength="80"
                 value="<?= Security::e((string) ($userLink['telegram_username'] ?? '')) ?>"
                 placeholder="@yourhandle"
                 class="w-full rounded-xl border border-slate-300 px-3 py-2 text-sm vm-focus">
        </div>
        <label class="inline-flex items-center gap-2 text-sm text-slate-700 py-2">
          <input type="checkbox" name="opt_in_notifications" class="rounded border-slate-300 text-brand-600"
                 <?= !empty($userLink['opt_in_notifications']) ? 'checked' : '' ?>>
          I consent to academic reminders via Telegram Bot
        </label>
        <button type="submit" class="px-4 py-2 rounded-xl bg-brand-600 hover:bg-brand-700 text-white text-sm font-semibold transition">Save Preference</button>
      </form>
    <?php else: ?>
      <a href="/login.php?next=/community.php" class="inline-flex text-sm font-semibold text-brand-600 hover:underline">Sign in to manage notification preferences &rarr;</a>
    <?php endif; ?>
  </div>
</div>

<?php require_once __DIR__ . '/includes/footer.php'; ?>
