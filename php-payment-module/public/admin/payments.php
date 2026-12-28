<?php
declare(strict_types=1);

require_once __DIR__ . '/../../src/Database.php';
require_once __DIR__ . '/../../src/Security.php';
require_once __DIR__ . '/../../src/PaymentManager.php';

$admin = Security::requireAdmin();
$manager = new PaymentManager(Database::connection());

$flash = '';
$flashType = 'success';

if ($_SERVER['REQUEST_METHOD'] === 'POST') {
    Security::verifyCsrf($_POST['csrf_token'] ?? null);
    $txId = (int) ($_POST['transaction_id'] ?? 0);
    $action = (string) ($_POST['action'] ?? '');
    $note = trim((string) ($_POST['admin_note'] ?? ''));

    try {
        if ($action === 'verify_grey_api') {
            $stmt = Database::connection()->prepare('SELECT * FROM payment_transactions WHERE id = ? LIMIT 1');
            $stmt->execute([$txId]);
            $tx = $stmt->fetch();
            $provider = $tx ? $manager->getProvider((string) $tx['provider_code']) : null;
            if (!$tx || !$provider) {
                throw new RuntimeException('Transaction or provider not found.');
            }
            $res = $provider->verifyTransaction((string) $tx['reference'], (float) $tx['amount'], (string) $tx['currency']);
            if ($res['verified']) {
                $manager->transitionStatus($txId, 'Paid', (int) $admin['id'], (string) $admin['email'], $res['message'], $res['provider_tx_id']);
            }
            $flash = $res['message'];
            $flashType = $res['verified'] ? 'success' : 'warning';
        } elseif (in_array($action, PaymentManager::STATUSES, true)) {
            $manager->transitionStatus($txId, $action, (int) $admin['id'], (string) $admin['email'], $note);
            $flash = "Transaction #{$txId} updated to {$action}.";
        }
    } catch (Throwable $e) {
        $flash = $e->getMessage();
        $flashType = 'danger';
    }
}

$statusFilter = isset($_GET['status']) ? (string) $_GET['status'] : '';
$providerFilter = isset($_GET['provider']) ? (string) $_GET['provider'] : 'ALL';
$transactions = $manager->getAdminTransactions($statusFilter !== '' ? $statusFilter : null, $providerFilter);
$providers = $manager->getAllProviders();

$paidUsd = 0.0;
$paidEtb = 0.0;
$pendingCount = 0;
$refundedCount = 0;
foreach ($manager->getAdminTransactions() as $row) {
    if ($row['status'] === 'Paid') {
        if ($row['currency'] === 'USD') $paidUsd += (float) $row['amount'];
        else $paidEtb += (float) $row['amount'];
    } elseif (in_array($row['status'], ['Pending', 'Processing'], true)) {
        $pendingCount++;
    } elseif ($row['status'] === 'Refunded') {
        $refundedCount++;
    }
}

$auditTxId = isset($_GET['audit_id']) ? (int) $_GET['audit_id'] : 0;
$auditLogs = $auditTxId > 0 ? $manager->getAuditLogs($auditTxId) : [];
$csrf = Security::csrfToken();
?>
<!doctype html>
<html lang="en">
<head>
  <meta charset="utf-8">
  <meta name="viewport" content="width=device-width, initial-scale=1">
  <title>Admin Payment Reports &amp; Reconciliation — VistaMindora Education</title>
  <link href="https://cdn.jsdelivr.net/npm/bootstrap@5.3.3/dist/css/bootstrap.min.css" rel="stylesheet">
</head>
<body class="bg-light">
<div class="container py-4">
  <div class="d-flex justify-content-between align-items-center mb-4">
    <h1 class="h3 mb-0">Payment Reports &amp; Reconciliation</h1>
    <div class="d-flex gap-2">
      <a class="btn btn-outline-secondary btn-sm" href="dashboard.php">Admin Dashboard</a>
      <a class="btn btn-outline-primary btn-sm" href="providers.php">Provider Settings</a>
    </div>
  </div>

  <?php if ($flash !== ''): ?>
    <div class="alert alert-<?= Security::e($flashType) ?>"><?= Security::e($flash) ?></div>
  <?php endif; ?>

  <div class="row g-3 mb-4">
    <div class="col-6 col-md-3"><div class="card shadow-sm"><div class="card-body"><div class="small text-muted">Paid USD</div><div class="h4 text-success mb-0">$<?= number_format($paidUsd, 2) ?></div></div></div></div>
    <div class="col-6 col-md-3"><div class="card shadow-sm"><div class="card-body"><div class="small text-muted">Paid ETB</div><div class="h4 text-success mb-0"><?= number_format($paidEtb, 0) ?></div></div></div></div>
    <div class="col-6 col-md-3"><div class="card shadow-sm"><div class="card-body"><div class="small text-muted">Pending / Processing</div><div class="h4 text-warning mb-0"><?= $pendingCount ?></div></div></div></div>
    <div class="col-6 col-md-3"><div class="card shadow-sm"><div class="card-body"><div class="small text-muted">Refunded</div><div class="h4 text-secondary mb-0"><?= $refundedCount ?></div></div></div></div>
  </div>

  <form method="get" class="row g-2 mb-3">
    <div class="col-md-4">
      <select name="status" class="form-select">
        <option value="">All Statuses</option>
        <?php foreach (PaymentManager::STATUSES as $st): ?>
          <option value="<?= Security::e($st) ?>" <?= $statusFilter === $st ? 'selected' : '' ?>><?= Security::e($st) ?></option>
        <?php endforeach; ?>
      </select>
    </div>
    <div class="col-md-4">
      <select name="provider" class="form-select">
        <option value="ALL">All Providers</option>
        <?php foreach ($providers as $p): ?>
          <option value="<?= Security::e((string) $p['code']) ?>" <?= $providerFilter === $p['code'] ? 'selected' : '' ?>><?= Security::e((string) $p['display_name']) ?></option>
        <?php endforeach; ?>
      </select>
    </div>
    <div class="col-md-4 d-flex gap-2">
      <button type="submit" class="btn btn-primary">Filter</button>
      <a href="payments.php" class="btn btn-outline-secondary">Reset</a>
    </div>
  </form>

  <div class="table-responsive shadow-sm rounded bg-white mb-4">
    <table class="table table-hover align-middle mb-0">
      <thead class="table-light">
        <tr>
          <th>Ref</th>
          <th>Student</th>
          <th>Course</th>
          <th>Provider</th>
          <th>Amount</th>
          <th>Status</th>
          <th>Actions</th>
        </tr>
      </thead>
      <tbody>
        <?php foreach ($transactions as $tx): ?>
          <tr>
            <td class="font-monospace small"><?= Security::e((string) $tx['reference']) ?></td>
            <td class="small"><?= Security::e((string) $tx['student_email']) ?></td>
            <td class="small"><?= Security::e((string) $tx['course_title']) ?></td>
            <td class="small"><?= Security::e((string) $tx['provider_name']) ?></td>
            <td class="small"><?= Security::e(number_format((float) $tx['amount'], 2) . ' ' . $tx['currency']) ?></td>
            <td><span class="badge bg-secondary"><?= Security::e((string) $tx['status']) ?></span></td>
            <td>
              <form method="post" class="d-flex flex-wrap gap-1">
                <input type="hidden" name="csrf_token" value="<?= Security::e($csrf) ?>">
                <input type="hidden" name="transaction_id" value="<?= (int) $tx['id'] ?>">
                <input type="text" name="admin_note" class="form-control form-control-sm" style="max-width:140px;" placeholder="Note">
                <?php if ($tx['provider_code'] === 'GREY_USA' && $tx['status'] !== 'Paid'): ?>
                  <button name="action" value="verify_grey_api" class="btn btn-sm btn-outline-primary">Check API</button>
                <?php endif; ?>
                <?php if ($tx['status'] !== 'Paid'): ?>
                  <button name="action" value="Paid" class="btn btn-sm btn-success">Mark Paid</button>
                <?php endif; ?>
                <?php if (in_array($tx['status'], ['Pending', 'Processing'], true)): ?>
                  <button name="action" value="Rejected" class="btn btn-sm btn-outline-danger">Reject</button>
                <?php endif; ?>
                <?php if ($tx['status'] === 'Paid'): ?>
                  <button name="action" value="Refunded" class="btn btn-sm btn-outline-warning">Refund</button>
                <?php endif; ?>
                <a href="payments.php?audit_id=<?= (int) $tx['id'] ?>" class="btn btn-sm btn-outline-secondary">Audit</a>
              </form>
            </td>
          </tr>
        <?php endforeach; ?>
      </tbody>
    </table>
  </div>

  <?php if ($auditTxId > 0): ?>
    <div class="card shadow-sm">
      <div class="card-header d-flex justify-content-between align-items-center">
        <strong>Immutable Audit Trail — Transaction #<?= $auditTxId ?></strong>
        <a href="payments.php" class="btn btn-sm btn-outline-secondary">Close</a>
      </div>
      <div class="card-body">
        <?php if (count($auditLogs) === 0): ?>
          <p class="text-muted mb-0">No audit entries found.</p>
        <?php else: ?>
          <ul class="list-group list-group-flush">
            <?php foreach ($auditLogs as $log): ?>
              <li class="list-group-item">
                <strong><?= Security::e((string) ($log['previous_status'] ?: 'NEW')) ?> &rarr; <?= Security::e((string) $log['new_status']) ?></strong>
                <span class="text-muted small ms-2"><?= Security::e((string) $log['actor_label']) ?> &bull; <?= Security::e((string) $log['created_at']) ?></span>
                <?php if (!empty($log['note'])): ?>
                  <div class="small mt-1"><?= Security::e((string) $log['note']) ?></div>
                <?php endif; ?>
              </li>
            <?php endforeach; ?>
          </ul>
        <?php endif; ?>
      </div>
    </div>
  <?php endif; ?>
</div>
</body>
</html>
