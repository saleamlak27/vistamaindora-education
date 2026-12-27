<?php
declare(strict_types=1);

/**
 * Grey Business API Webhook Receiver (transaction.received / transaction.failed / etc.)
 * Configure in Grey Business Dashboard -> Integrations -> Webhook.
 *
 * Security controls:
 * - Verifies HMAC-SHA256 signature on the raw request body using hash_equals().
 * - Rejects duplicates via webhook_events UNIQUE(provider_code, event_id).
 * - Verifies exact transaction amount & currency against MySQL before unlocking course access.
 */

require_once __DIR__ . '/../config/config.php';
require_once __DIR__ . '/../src/Database.php';
require_once __DIR__ . '/../src/PaymentManager.php';
require_once __DIR__ . '/../src/Providers/GreyProvider.php';

header('Content-Type: application/json; charset=utf-8');

if ($_SERVER['REQUEST_METHOD'] !== 'POST') {
    http_response_code(405);
    echo json_encode(['error' => 'Method Not Allowed']);
    exit;
}

$rawBody = file_get_contents('php://input');
if ($rawBody === false || $rawBody === '') {
    http_response_code(400);
    echo json_encode(['error' => 'Empty webhook payload']);
    exit;
}

$headerName = Config::get('GREY_WEBHOOK_HEADER', 'X-Grey-Signature');
$serverHeaderKey = 'HTTP_' . strtoupper(str_replace('-', '_', $headerName));
$signature = (string) ($_SERVER[$serverHeaderKey] ?? '');

$grey = new GreyProvider();
if (!$grey->verifyWebhookSignature($rawBody, $signature)) {
    http_response_code(401);
    echo json_encode(['error' => 'Invalid webhook signature']);
    exit;
}

$payload = json_decode($rawBody, true);
if (!is_array($payload)) {
    http_response_code(400);
    echo json_encode(['error' => 'Invalid JSON']);
    exit;
}

$eventType = (string) ($payload['event'] ?? $payload['type'] ?? '');
$data = is_array($payload['data'] ?? null) ? $payload['data'] : $payload;
$eventId = (string) ($payload['id'] ?? $data['id'] ?? hash('sha256', $rawBody));
$reference = trim((string) ($data['client_reference'] ?? $data['reference'] ?? ''));
$providerTxId = isset($data['id']) ? (string) $data['id'] : null;
$amount = isset($data['amount']) ? (float) $data['amount'] : 0.0;
$currency = strtoupper((string) ($data['currency'] ?? ''));

$pdo = Database::connection();

// Idempotency guard against duplicate webhook deliveries
try {
    $evInsert = $pdo->prepare(
        'INSERT INTO webhook_events (provider_code, event_id, event_type, signature_valid, payload_hash)
         VALUES ("GREY_USA", ?, ?, 1, ?)'
    );
    $evInsert->execute([$eventId, $eventType ?: 'unknown', hash('sha256', $rawBody)]);
} catch (PDOException $e) {
    if ((string) $e->getCode() === '23000') {
        http_response_code(200);
        echo json_encode(['status' => 'duplicate_ignored']);
        exit;
    }
    throw $e;
}

if ($reference === '') {
    http_response_code(200);
    echo json_encode(['status' => 'ignored_no_reference']);
    exit;
}

$stmt = $pdo->prepare('SELECT * FROM payment_transactions WHERE reference = ? AND provider_code = "GREY_USA" LIMIT 1');
$stmt->execute([$reference]);
$tx = $stmt->fetch();
if (!$tx) {
    http_response_code(200);
    echo json_encode(['status' => 'transaction_not_found']);
    exit;
}

$manager = new PaymentManager($pdo);
$expectedAmount = (float) $tx['amount'];
$expectedCurrency = strtoupper((string) $tx['currency']);

if ($eventType === 'transaction.received' || $eventType === 'transaction.success') {
    if ($currency !== $expectedCurrency || abs($amount - $expectedAmount) > 0.01) {
        $manager->transitionStatus(
            (int) $tx['id'],
            'Processing',
            null,
            'grey-webhook',
            "Amount/currency mismatch: received {$amount} {$currency}, expected {$expectedAmount} {$expectedCurrency}",
            $providerTxId
        );
        http_response_code(200);
        echo json_encode(['status' => 'mismatch_flagged']);
        exit;
    }

    $manager->transitionStatus(
        (int) $tx['id'],
        'Paid',
        null,
        'grey-webhook',
        "Verified via signed Grey webhook ({$eventType})",
        $providerTxId
    );
} elseif ($eventType === 'transaction.failed') {
    $manager->transitionStatus(
        (int) $tx['id'],
        'Failed',
        null,
        'grey-webhook',
        "Reported failed via signed Grey webhook ({$eventType})",
        $providerTxId
    );
}

http_response_code(200);
echo json_encode(['status' => 'ok']);
