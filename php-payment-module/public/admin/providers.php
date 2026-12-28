<?php
declare(strict_types=1);

require_once __DIR__ . '/../../config/config.php';
require_once __DIR__ . '/../../src/Database.php';
require_once __DIR__ . '/../../src/Security.php';
require_once __DIR__ . '/../../src/PaymentManager.php';

$admin = Security::requireAdmin();
$pdo = Database::connection();
$flash = '';

if ($_SERVER['REQUEST_METHOD'] === 'POST') {
    Security::verifyCsrf($_POST['csrf_token'] ?? null);
    $code = (string) ($_POST['code'] ?? '');
    $enabled = isset($_POST['enabled']) ? 1 : 0;
    $instructions = trim((string) ($_POST['instructions'] ?? ''));
    $accountDetails = trim((string) ($_POST['account_details'] ?? ''));

    $stmt = $pdo->prepare(
        'UPDATE payment_providers SET enabled = ?, instructions = ?, account_details = ? WHERE code = ?'
    );
    $stmt->execute([$enabled, $instructions, $accountDetails, $code]);
    $flash = "Updated configuration for {$code}. API secrets remain strictly in server .env.";
}

$providers = (new PaymentManager($pdo))->getAllProviders();
$csrf = Security::csrfToken();
$webhookUrl = rtrim(Config::get('APP_URL', 'https://yourdomain.example'), '/') . '/webhook_grey.php';
?>
<!doctype html>
<html lang="en">
<head>
  <meta charset="utf-8">
  <meta name="viewport" content="width=device-width, initial-scale=1">
  <title>Payment Provider Configuration — VistaMindora Education</title>
  <link href="https://cdn.jsdelivr.net/npm/bootstrap@5.3.3/dist/css/bootstrap.min.css" rel="stylesheet">
</head>
<body class="bg-light">
<div class="container py-4">
  <div class="d-flex justify-content-between align-items-center mb-4">
    <h1 class="h3 mb-0">Payment Provider Configuration</h1>
    <div class="d-flex gap-2">
      <a class="btn btn-outline-secondary btn-sm" href="dashboard.php">Admin Dashboard</a>
      <a class="btn btn-outline-primary btn-sm" href="payments.php">Back to Payments</a>
    </div>
  </div>

  <?php if ($flash !== ''): ?>
    <div class="alert alert-success"><?= Security::e($flash) ?></div>
  <?php endif; ?>

  <div class="card shadow-sm mb-4">
    <div class="card-body">
      <h2 class="h6">Server-Side API Secret Status (never editable or exposed in browser JS)</h2>
      <div class="d-flex flex-wrap gap-2 mt-2">
        <span class="badge <?= Config::has('GREY_PUBLIC_KEY') ? 'bg-success' : 'bg-warning text-dark' ?>">GREY_PUBLIC_KEY: <?= Config::has('GREY_PUBLIC_KEY') ? 'Configured' : 'Missing' ?></span>
        <span class="badge <?= Config::has('GREY_SECRET_KEY') ? 'bg-success' : 'bg-warning text-dark' ?>">GREY_SECRET_KEY: <?= Config::has('GREY_SECRET_KEY') ? 'Configured' : 'Missing' ?></span>
        <span class="badge <?= Config::has('GREY_WEBHOOK_SECRET') ? 'bg-success' : 'bg-warning text-dark' ?>">GREY_WEBHOOK_SECRET: <?= Config::has('GREY_WEBHOOK_SECRET') ? 'Configured' : 'Missing' ?></span>
        <span class="badge bg-info text-dark">GREY_ENV: <?= Security::e(Config::get('GREY_ENV', 'sandbox')) ?></span>
      </div>
      <div class="small text-muted mt-2">Grey Webhook Endpoint: <code><?= Security::e($webhookUrl) ?></code></div>
    </div>
  </div>

  <div class="vstack gap-3">
    <?php foreach ($providers as $p): ?>
      <form method="post" class="card shadow-sm">
        <div class="card-body">
          <input type="hidden" name="csrf_token" value="<?= Security::e($csrf) ?>">
          <input type="hidden" name="code" value="<?= Security::e((string) $p['code']) ?>">
          <div class="d-flex justify-content-between align-items-center mb-2">
            <h3 class="h6 mb-0"><?= Security::e((string) $p['display_name']) ?> (<?= Security::e((string) $p['currency']) ?>)</h3>
            <div class="form-check form-switch">
              <input class="form-check-input" type="checkbox" name="enabled" id="en_<?= Security::e((string) $p['code']) ?>" <?= (int) $p['enabled'] === 1 ? 'checked' : '' ?>>
              <label class="form-check-label" for="en_<?= Security::e((string) $p['code']) ?>">Enabled</label>
            </div>
          </div>
          <div class="mb-2">
            <label class="form-label small">Account / Receiving Details</label>
            <input type="text" class="form-control form-control-sm" name="account_details" value="<?= Security::e((string) $p['account_details']) ?>">
          </div>
          <div class="mb-2">
            <label class="form-label small">Student Instructions</label>
            <textarea class="form-control form-control-sm" rows="2" name="instructions"><?= Security::e((string) $p['instructions']) ?></textarea>
          </div>
          <button type="submit" class="btn btn-sm btn-primary">Save Provider Settings</button>
        </div>
      </form>
    <?php endforeach; ?>
  </div>
</div>
</body>
</html>
