<?php
declare(strict_types=1);

require_once __DIR__ . '/../src/Database.php';
require_once __DIR__ . '/../src/Security.php';
require_once __DIR__ . '/../src/PaymentManager.php';

$user = Security::requireAuth();
$manager = new PaymentManager(Database::connection());
$transactions = $manager->getStudentTransactions((int) $user['id']);

function badgeClass(string $status): string
{
    return match ($status) {
        'Paid' => 'bg-success',
        'Processing' => 'bg-info text-dark',
        'Pending' => 'bg-warning text-dark',
        'Failed', 'Rejected' => 'bg-danger',
        'Refunded' => 'bg-secondary',
        default => 'bg-light text-dark',
    };
}
?>
<!doctype html>
<html lang="en">
<head>
  <meta charset="utf-8">
  <meta name="viewport" content="width=device-width, initial-scale=1">
  <title>Transactions &amp; Receipts — VistaMindora Education</title>
  <link href="https://cdn.jsdelivr.net/npm/bootstrap@5.3.3/dist/css/bootstrap.min.css" rel="stylesheet">
  <style>
    @media print { .no-print { display: none !important; } }
  </style>
</head>
<body class="bg-light">
<div class="container py-4">
  <div class="d-flex justify-content-between align-items-center mb-4">
    <h1 class="h3 mb-0">My Transactions &amp; Receipts</h1>
    <button class="btn btn-outline-primary btn-sm no-print" onclick="window.print()">Print Receipts</button>
  </div>

  <?php if (count($transactions) === 0): ?>
    <div class="alert alert-info">You have no payment transactions yet.</div>
  <?php else: ?>
    <div class="table-responsive shadow-sm rounded bg-white">
      <table class="table table-hover align-middle mb-0">
        <thead class="table-light">
          <tr>
            <th>Reference</th>
            <th>Course</th>
            <th>Provider</th>
            <th>Amount</th>
            <th>Status</th>
            <th>Date</th>
            <th>Receipt Ref</th>
          </tr>
        </thead>
        <tbody>
          <?php foreach ($transactions as $tx): ?>
            <tr>
              <td class="font-monospace small"><?= Security::e((string) $tx['reference']) ?></td>
              <td><?= Security::e((string) $tx['course_title']) ?></td>
              <td><?= Security::e((string) $tx['provider_name']) ?></td>
              <td><?= Security::e(number_format((float) $tx['amount'], 2) . ' ' . $tx['currency']) ?></td>
              <td><span class="badge <?= badgeClass((string) $tx['status']) ?>"><?= Security::e((string) $tx['status']) ?></span></td>
              <td class="small"><?= Security::e((string) $tx['payment_date']) ?></td>
              <td class="small"><?= Security::e((string) ($tx['student_receipt_ref'] ?? '-')) ?></td>
            </tr>
          <?php endforeach; ?>
        </tbody>
      </table>
    </div>
  <?php endif; ?>
</div>
</body>
</html>
