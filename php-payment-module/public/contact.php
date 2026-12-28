<?php
declare(strict_types=1);

$pageTitle = 'Contact';
$activeNav = 'contact';
require_once __DIR__ . '/includes/header.php';

$flash = '';
$flashType = 'success';

if ($_SERVER['REQUEST_METHOD'] === 'POST') {
    Security::verifyCsrf($_POST['csrf_token'] ?? null);
    try {
        $pdo = Database::connection();
        if (!Security::enforceRateLimit($pdo, 'contact_form', 5, 300)) {
            throw new RuntimeException('Too many submissions. Please wait a few minutes and try again.');
        }
        $name = trim((string) ($_POST['full_name'] ?? ''));
        $email = trim((string) ($_POST['email'] ?? ''));
        $subject = trim((string) ($_POST['subject'] ?? ''));
        $message = trim((string) ($_POST['message'] ?? ''));
        if ($name === '' || !filter_var($email, FILTER_VALIDATE_EMAIL) || $subject === '' || strlen($message) < 10) {
            throw new RuntimeException('Please complete all fields with a valid email and detailed message.');
        }
        $pdo->prepare(
            'INSERT INTO contact_messages (user_id, full_name, email, subject, message) VALUES (?, ?, ?, ?, ?)'
        )->execute([$__vmUser ? (int) $__vmUser['id'] : null, substr($name, 0, 120), substr($email, 0, 160), substr($subject, 0, 160), substr($message, 0, 3000)]);
        $flash = 'Your message has been sent to the VistaMindora Education team.';
    } catch (Throwable $e) {
        $flash = $e->getMessage();
        $flashType = 'danger';
    }
}
?>
<div class="max-w-5xl mx-auto px-4 sm:px-6 lg:px-8 py-12 grid md:grid-cols-5 gap-8">
  <div class="md:col-span-2 space-y-5">
    <h1 class="font-display text-3xl font-bold">Contact Us</h1>
    <p class="text-sm text-slate-600 leading-relaxed">Have questions about courses, examinations, payments, or technical support? Reach us directly on Telegram or send a message using the form.</p>
    <div class="bg-white rounded-2xl border border-slate-200 p-5 space-y-3 shadow-sm">
      <a href="<?= Security::e($__vmCommunity['telegram_contact_url']) ?>" target="_blank" rel="noopener noreferrer"
         class="flex items-center justify-center gap-2 w-full py-2.5 rounded-xl bg-[#229ED9] hover:bg-[#1b8cc2] text-white text-sm font-semibold transition">
        Chat on Telegram (<?= Security::e($__vmCommunity['telegram_contact_username']) ?>)
      </a>
      <a href="<?= Security::e($__vmCommunity['telegram_community_url']) ?>" target="_blank" rel="noopener noreferrer"
         class="flex items-center justify-center gap-2 w-full py-2.5 rounded-xl bg-brand-50 hover:bg-brand-100 text-brand-700 text-sm font-semibold transition">
        Join <?= Security::e($__vmCommunity['telegram_community_username']) ?>
      </a>
      <a href="/chat.php" class="flex items-center justify-center gap-2 w-full py-2.5 rounded-xl border border-slate-200 hover:bg-slate-50 text-sm font-semibold">
        Open VistaMindora Chat
      </a>
    </div>
  </div>

  <form method="post" class="md:col-span-3 bg-white rounded-2xl border border-slate-200 p-6 shadow-sm space-y-4">
    <input type="hidden" name="csrf_token" value="<?= Security::e($__vmCsrf) ?>">
    <h2 class="font-display text-xl font-bold">Send a Message</h2>
    <?php if ($flash !== ''): ?>
      <div class="rounded-xl p-3 text-sm font-medium <?= $flashType === 'success' ? 'bg-emerald-50 text-emerald-800 border border-emerald-200' : 'bg-rose-50 text-rose-800 border border-rose-200' ?>">
        <?= Security::e($flash) ?>
      </div>
    <?php endif; ?>
    <div class="grid sm:grid-cols-2 gap-4">
      <div>
        <label for="c_name" class="block text-xs font-semibold text-slate-600 mb-1">Full Name</label>
        <input id="c_name" name="full_name" required maxlength="120" value="<?= Security::e((string) ($__vmUser['full_name'] ?? '')) ?>" class="w-full rounded-xl border border-slate-300 px-3 py-2 text-sm vm-focus">
      </div>
      <div>
        <label for="c_email" class="block text-xs font-semibold text-slate-600 mb-1">Email</label>
        <input id="c_email" name="email" type="email" required maxlength="160" value="<?= Security::e((string) ($__vmUser['email'] ?? '')) ?>" class="w-full rounded-xl border border-slate-300 px-3 py-2 text-sm vm-focus">
      </div>
    </div>
    <div>
      <label for="c_subject" class="block text-xs font-semibold text-slate-600 mb-1">Subject</label>
      <input id="c_subject" name="subject" required maxlength="160" class="w-full rounded-xl border border-slate-300 px-3 py-2 text-sm vm-focus">
    </div>
    <div>
      <label for="c_msg" class="block text-xs font-semibold text-slate-600 mb-1">Message</label>
      <textarea id="c_msg" name="message" rows="5" required maxlength="3000" class="w-full rounded-xl border border-slate-300 px-3 py-2 text-sm vm-focus"></textarea>
    </div>
    <button type="submit" class="px-6 py-2.5 rounded-xl bg-brand-600 hover:bg-brand-700 text-white text-sm font-semibold transition">Send Message</button>
  </form>
</div>
<?php require_once __DIR__ . '/includes/footer.php'; ?>
