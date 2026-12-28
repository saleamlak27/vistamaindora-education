<?php
declare(strict_types=1);

require_once __DIR__ . '/../src/Database.php';
require_once __DIR__ . '/../src/Security.php';
require_once __DIR__ . '/../src/GoogleOAuth.php';

Security::startSession();
$error = '';

if ($_SERVER['REQUEST_METHOD'] === 'POST') {
    Security::verifyCsrf($_POST['csrf_token'] ?? null);
    try {
        $pdo = Database::connection();
        if (!Security::enforceRateLimit($pdo, 'register', 5, 600)) {
            throw new RuntimeException('Too many registration attempts. Please try again later.');
        }
        $name = trim((string) ($_POST['full_name'] ?? ''));
        $email = strtolower(trim((string) ($_POST['email'] ?? '')));
        $password = (string) ($_POST['password'] ?? '');
        $confirm = (string) ($_POST['password_confirm'] ?? '');

        if ($name === '' || !filter_var($email, FILTER_VALIDATE_EMAIL)) {
            throw new RuntimeException('Please enter a valid name and email address.');
        }
        if (strlen($password) < 8) {
            throw new RuntimeException('Password must be at least 8 characters long.');
        }
        if ($password !== $confirm) {
            throw new RuntimeException('Passwords do not match.');
        }

        $chk = $pdo->prepare('SELECT id FROM users WHERE email = ? LIMIT 1');
        $chk->execute([$email]);
        if ($chk->fetchColumn()) {
            throw new RuntimeException('An account with this email already exists.');
        }

        $hash = password_hash($password, PASSWORD_DEFAULT);
        $ins = $pdo->prepare("INSERT INTO users (full_name, email, password_hash, role, online_at) VALUES (?, ?, ?, 'student', NOW())");
        $ins->execute([substr($name, 0, 120), $email, $hash]);
        $userId = (int) $pdo->lastInsertId();

        Security::loginUser([
            'id' => $userId,
            'full_name' => substr($name, 0, 120),
            'email' => $email,
            'role' => 'student',
            'avatar_url' => '',
        ]);
        header('Location: /my_learning.php');
        exit;
    } catch (Throwable $e) {
        $error = $e->getMessage();
    }
}

$pageTitle = 'Register';
require_once __DIR__ . '/includes/header.php';
?>
<div class="max-w-md mx-auto px-4 py-14">
  <div class="bg-white rounded-2xl border border-slate-200 p-8 shadow-sm">
    <h1 class="font-display text-2xl font-bold text-center mb-1">Create Account</h1>
    <p class="text-sm text-slate-500 text-center mb-6">Start learning on VistaMindora Education</p>

    <?php if ($error !== ''): ?>
      <div class="mb-4 rounded-xl bg-rose-50 border border-rose-200 text-rose-800 text-sm p-3"><?= Security::e($error) ?></div>
    <?php endif; ?>

    <?php if (GoogleOAuth::isConfigured()): ?>
      <a href="<?= Security::e(GoogleOAuth::authorizationUrl()) ?>"
         class="w-full mb-5 inline-flex items-center justify-center gap-2.5 px-4 py-2.5 rounded-xl border border-slate-300 bg-white hover:bg-slate-50 text-sm font-semibold text-slate-800 transition">
        Sign up with Google
      </a>
    <?php endif; ?>

    <form method="post" class="space-y-4">
      <input type="hidden" name="csrf_token" value="<?= Security::e($__vmCsrf) ?>">
      <div>
        <label for="full_name" class="block text-xs font-semibold text-slate-600 mb-1">Full Name</label>
        <input id="full_name" name="full_name" required maxlength="120" class="w-full rounded-xl border border-slate-300 px-3.5 py-2.5 text-sm vm-focus">
      </div>
      <div>
        <label for="email" class="block text-xs font-semibold text-slate-600 mb-1">Email Address</label>
        <input id="email" name="email" type="email" required maxlength="160" class="w-full rounded-xl border border-slate-300 px-3.5 py-2.5 text-sm vm-focus">
      </div>
      <div>
        <label for="password" class="block text-xs font-semibold text-slate-600 mb-1">Password (min 8 characters)</label>
        <input id="password" name="password" type="password" required minlength="8" class="w-full rounded-xl border border-slate-300 px-3.5 py-2.5 text-sm vm-focus">
      </div>
      <div>
        <label for="password_confirm" class="block text-xs font-semibold text-slate-600 mb-1">Confirm Password</label>
        <input id="password_confirm" name="password_confirm" type="password" required minlength="8" class="w-full rounded-xl border border-slate-300 px-3.5 py-2.5 text-sm vm-focus">
      </div>
      <button type="submit" class="w-full py-2.5 rounded-xl bg-brand-600 hover:bg-brand-700 text-white font-semibold text-sm transition">Create Account</button>
    </form>

    <p class="text-xs text-slate-500 text-center mt-5">
      Already have an account? <a href="/login.php" class="text-brand-600 font-semibold hover:underline">Sign in</a>
    </p>
  </div>
</div>
<?php require_once __DIR__ . '/includes/footer.php'; ?>
