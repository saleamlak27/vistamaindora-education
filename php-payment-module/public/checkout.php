<?php
declare(strict_types=1);

require_once __DIR__ . '/../src/Database.php';
require_once __DIR__ . '/../src/Security.php';
require_once __DIR__ . '/../src/PaymentManager.php';

$user = Security::requireAuth();
$pdo = Database::connection();
$manager = new PaymentManager($pdo);
$providers = $manager->getEnabledProviders();

$courseId = isset($_GET['course_id']) ? (int) $_GET['course_id'] : (int) ($_POST['course_id'] ?? 0);
$cStmt = $pdo->prepare('SELECT id, title, description, price_usd, price_etb FROM courses WHERE id = ? AND published = 1 LIMIT 1');
$cStmt->execute([$courseId]);
$course = $cStmt->fetch();

$error = '';
$result = null;

if ($_SERVER['REQUEST_METHOD'] === 'POST' && $course) {
    Security::verifyCsrf($_POST['csrf_token'] ?? null);
    $providerCode = (string) ($_POST['provider_code'] ?? '');
    $receiptRef = trim((string) ($_POST['student_receipt_ref'] ?? ''));

    try {
        $result = $manager->createTransaction(
            (int) $user['id'],
            (string) $user['email'],
            (int) $course['id'],
            $providerCode,
            $receiptRef
        );
    } catch (Throwable $e) {
        $error = $e->getMessage();
    }
}

$csrf = Security::csrfToken();
?>
<!doctype html>
<html lang="en">
<head>
  <meta charset="utf-8">
  <meta name="viewport" content="width=device-width, initial-scale=1">
  <title>Checkout — VistaMindora Education</title>
  <link href="https://cdn.jsdelivr.net/npm/bootstrap@5.3.3/dist/css/bootstrap.min.css" rel="stylesheet">
</head>
<body class="bg-light">
<div class="container py-4" style="max-width: 760px;">
  <div class="d-flex justify-content-between align-items-center mb-4">
    <h1 class="h3 mb-0">Course Checkout</h1>
    <a class="btn btn-outline-secondary btn-sm" href="transactions.php">My Transactions</a>
  </div>

  <?php if (!$course): ?>
    <div class="alert alert-warning">Course not found or unavailable.</div>
  <?php else: ?>
    <div class="card shadow-sm mb-4">
      <div class="card-body">
        <h2 class="h5"><?= Security::e((string) $course['title']) ?></h2>
        <p class="text-muted small mb-2"><?= Security::e((string) $course['description']) ?></p>
        <div class="fw-bold text-primary">
          $<?= number_format((float) $course['price_usd'], 2) ?> USD
          <span class="text-muted fw-normal mx-1">|</span>
          <?= number_format((float) $course['price_etb'], 0) ?> ETB
        </div>
      </div>
    </div>

    <?php if ($error !== ''): ?>
      <div class="alert alert-danger"><?= Security::e($error) ?></div>
    <?php endif; ?>

    <?php if ($result !== null): ?>
      <?php $tx = $result['transaction']; $inst = $result['instructions']; ?>
      <div class="card border-warning shadow-sm mb-4">
        <div class="card-body">
          <h3 class="h5 text-warning-emphasis">Order Submitted — Status: <?= Security::e((string) $tx['status']) ?></h3>
          <p class="small mb-2">Course materials remain locked until payment is verified on the server (webhook or authorized admin approval).</p>
          <ul class="list-group list-group-flush mb-3">
            <li class="list-group-item d-flex justify-content-between"><span>Payment Reference</span><strong><?= Security::e((string) $tx['reference']) ?></strong></li>
            <li class="list-group-item d-flex justify-content-between"><span>Amount Due</span><strong><?= Security::e(number_format((float) $tx['amount'], 2) . ' ' . $tx['currency']) ?></strong></li>
            <li class="list-group-item"><strong>Account Details:</strong> <?= Security::e((string) $inst['account_details']) ?></li>
            <li class="list-group-item small text-muted"><?= Security::e((string) $inst['instructions']) ?></li>
          </ul>
          <a href="transactions.php" class="btn btn-primary">View Transaction History &amp; Receipt</a>
        </div>
      </div>
    <?php else: ?>
      <form method="post" class="card shadow-sm">
        <div class="card-body">
          <input type="hidden" name="csrf_token" value="<?= Security::e($csrf) ?>">
          <input type="hidden" name="course_id" value="<?= (int) $course['id'] ?>">

          <h3 class="h6 mb-3">Select Payment Provider</h3>
          <div class="vstack gap-2 mb-3">
            <?php foreach ($providers as $i => $p): ?>
              <label class="border rounded p-3 d-flex align-items-start gap-2 bg-white">
                <input class="form-check-input mt-1" type="radio" name="provider_code"
                       value="<?= Security::e((string) $p['code']) ?>" <?= $i === 0 ? 'checked' : '' ?> required>
                <span class="flex-grow-1">
                  <strong><?= Security::e((string) $p['display_name']) ?></strong>
                  <span class="badge bg-secondary ms-1"><?= Security::e((string) $p['currency']) ?></span>
                  <span class="badge bg-warning text-dark ms-1"><?= $p['mode'] === 'api_hybrid' ? 'Webhook / Manual' : 'Manual' ?></span>
                  <div class="small text-muted mt-1"><?= Security::e((string) $p['instructions']) ?></div>
                  <div class="small mt-1"><strong>Account:</strong> <?= Security::e((string) $p['account_details']) ?></div>
                </span>
              </label>
            <?php endforeach; ?>
          </div>

          <div class="mb-3">
            <label for="student_receipt_ref" class="form-label">Transfer / Receipt Reference (optional at checkout)</label>
            <input type="text" class="form-control" id="student_receipt_ref" name="student_receipt_ref"
                   maxlength="120" placeholder="Enter ACH trace, FT receipt, or Telebirr ID">
            <div class="form-text">Screenshots are never accepted as proof of payment. All transactions are verified server-side.</div>
          </div>

          <button type="submit" class="btn btn-primary w-100">Create Payment Order</button>
        </div>
      </form>
    <?php endif; ?>
  <?php endif; ?>
</div>
</body>
</html>
