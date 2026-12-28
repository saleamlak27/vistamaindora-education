<?php
declare(strict_types=1);

require_once __DIR__ . '/../src/Database.php';
require_once __DIR__ . '/../src/Security.php';
require_once __DIR__ . '/../src/GoogleOAuth.php';

Security::startSession();
$error = '';
$next = Security::safeUrl((string) ($_GET['next'] ?? $_POST['next'] ?? '/my_learning.php'), '/my_learning.php');
if (!str_starts_with($next, '/')) {
    $next = '/my_learning.php';
}

if ($_SERVER['REQUEST_METHOD'] === 'POST') {
    Security::verifyCsrf($_POST['csrf_token'] ?? null);
    try {
        $pdo = Database::connection();
        if (!Security::enforceRateLimit($pdo, 'login', 10, 300)) {
            throw new RuntimeException('Too many login attempts. Please wait 5 minutes.');
        }
        $email = strtolower(trim((string) ($_POST['email'] ?? '')));
        $password = (string) ($_POST['password'] ?? '');
        if ($email === '' || $password === '') {
            throw new RuntimeException('Please enter both email and password.');
        }
        $stmt = $pdo->prepare('SELECT * FROM users WHERE email = ? LIMIT 1');
        $stmt->execute([$email]);
        $user = $stmt->fetch();
        if (!$user || !password_verify($password, (string) $user['password_hash'])) {
            throw new RuntimeException('Invalid email or password.');
        }
        if ((int) ($user['blocked'] ?? 0) === 1) {
            throw new RuntimeException('Your account has been suspended. Please contact support.');
        }
        Security::loginUser($user);
        $pdo->prepare('UPDATE users SET online_at = NOW(), last_seen_at = NOW() WHERE id = ?')->execute([(int) $user['id']]);
        header("Location: {$next}");
        exit;
    } catch (Throwable $e) {
        $error = $e->getMessage();
    }
}

$pageTitle = 'Login';
require_once __DIR__ . '/includes/header.php';
?>
<div class="max-w-md mx-auto px-4 py-14">
  <div class="bg-white rounded-2xl border border-slate-200 p-8 shadow-sm">
    <h1 class="font-display text-2xl font-bold text-center mb-1">Welcome Back</h1>
    <p class="text-sm text-slate-500 text-center mb-6">Sign in to VistaMindora Education</p>

    <?php if ($error !== ''): ?>
      <div class="mb-4 rounded-xl bg-rose-50 border border-rose-200 text-rose-800 text-sm p-3"><?= Security::e($error) ?></div>
    <?php endif; ?>

    <?php if (GoogleOAuth::isConfigured()): ?>
      <a href="<?= Security::e(GoogleOAuth::authorizationUrl()) ?>"
         class="w-full mb-5 inline-flex items-center justify-center gap-2.5 px-4 py-2.5 rounded-xl border border-slate-300 bg-white hover:bg-slate-50 text-sm font-semibold text-slate-800 transition">
        <svg class="w-5 h-5" viewBox="0 0 24 24"><path fill="#4285F4" d="M23.5 12.3c0-.8-.1-1.6-.2-2.3H12v4.5h6.5c-.3 1.5-1.1 2.8-2.4 3.6v3h3.9c2.3-2.1 3.5-5.2 3.5-8.8z"/><path fill="#34A853" d="M12 24c3.2 0 6-1.1 8-2.9l-3.9-3c-1.1.7-2.5 1.2-4.1 1.2-3.2 0-5.9-2.1-6.8-5H1.2v3.1C3.2 21.3 7.3 24 12 24z"/><path fill="#FBBC05" d="M5.2 14.3c-.2-.7-.4-1.5-.4-2.3s.2-1.6.4-2.3V6.6H1.2C.4 8.2 0 10.1 0 12s.4 3.8 1.2 5.4l4-3.1z"/><path fill="#EA4335" d="M12 4.8c1.8 0 3.4.6 4.6 1.8l3.5-3.5C18 1.1 15.2 0 12 0 7.3 0 3.2 2.7 1.2 6.6l4 3.1c.9-2.9 3.6-4.9 6.8-4.9z"/></svg>
        Continue with Google
      </a>
      <div class="relative mb-5"><div class="border-t border-slate-200"></div><span class="absolute left-1/2 -translate-x-1/2 -top-2.5 bg-white px-2 text-xs text-slate-400">or email</span></div>
    <?php else: ?>
      <div class="mb-5 rounded-xl bg-amber-50 border border-amber-200 text-amber-800 text-xs p-3">
        Google OAuth 2.0 is ready to activate once <code>GOOGLE_CLIENT_ID</code>, <code>GOOGLE_CLIENT_SECRET</code>, and <code>GOOGLE_REDIRECT_URI</code> are configured in server <code>.env</code>.
      </div>
    <?php endif; ?>

    <form method="post" class="space-y-4">
      <input type="hidden" name="csrf_token" value="<?= Security::e($__vmCsrf) ?>">
      <input type="hidden" name="next" value="<?= Security::e($next) ?>">
      <div>
        <label for="email" class="block text-xs font-semibold text-slate-600 mb-1">Email Address</label>
        <input id="email" name="email" type="email" required autocomplete="email" class="w-full rounded-xl border border-slate-300 px-3.5 py-2.5 text-sm vm-focus">
      </div>
      <div>
        <label for="password" class="block text-xs font-semibold text-slate-600 mb-1">Password</label>
        <input id="password" name="password" type="password" required autocomplete="current-password" class="w-full rounded-xl border border-slate-300 px-3.5 py-2.5 text-sm vm-focus">
      </div>
      <button type="submit" class="w-full py-2.5 rounded-xl bg-brand-600 hover:bg-brand-700 text-white font-semibold text-sm transition">Sign In</button>
    </form>

    <p class="text-xs text-slate-500 text-center mt-5">
      New to VistaMindora? <a href="/register.php" class="text-brand-600 font-semibold hover:underline">Create an account</a>
    </p>
  </div>
</div>
<?php require_once __DIR__ . '/includes/footer.php'; ?>
