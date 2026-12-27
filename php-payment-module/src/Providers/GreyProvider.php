<?php
declare(strict_types=1);

require_once __DIR__ . '/../../config/config.php';
require_once __DIR__ . '/../PaymentGatewayInterface.php';

/**
 * Grey Business API provider (official docs: https://businessapi.grey.co/docs).
 *
 * Important verified API scope:
 * - Grey does NOT expose a hosted student checkout redirect for incoming course payments.
 * - Incoming USD bank deposits (ACH / Wire) are reconciled via signed `transaction.received`
 *   webhooks or server-side lookup: GET /api/v1/transactions?client_reference=...
 * - Never invents unsupported Grey endpoints or simulates Paid status.
 */
final class GreyProvider implements PaymentGatewayInterface
{
    public function getCode(): string
    {
        return 'GREY_USA';
    }

    public function getDisplayName(): string
    {
        return 'Grey USA Bank (ACH / Wire)';
    }

    public function getCurrency(): string
    {
        return 'USD';
    }

    public function supportsAutomatedCheckout(): bool
    {
        return false;
    }

    public function supportsWebhook(): bool
    {
        return true;
    }

    private function baseUrl(): string
    {
        return strtolower(Config::get('GREY_ENV', 'sandbox')) === 'production'
            ? 'https://businessapi.grey.co'
            : 'https://businessapi-sandbox.grey.co';
    }

    public function initiatePayment(array $transaction, array $providerConfig): array
    {
        $details = trim((string) ($providerConfig['account_details'] ?? ''));
        if ($details === '' || str_contains($details, 'Set GREY_BANK_DETAILS')) {
            $details = Config::get('GREY_BANK_DETAILS', 'Configure GREY_BANK_DETAILS in server .env');
        }

        $instructions = (string) ($providerConfig['instructions']
            ?? 'Send the exact USD amount via ACH/Wire and include the unique payment reference as the transfer memo.');

        return [
            'mode' => 'manual_bank_transfer',
            'instructions' => $instructions,
            'account_details' => $details,
            'reference' => (string) $transaction['reference'],
        ];
    }

    public function verifyTransaction(string $reference, float $expectedAmount, string $expectedCurrency): array
    {
        $secretKey = Config::get('GREY_SECRET_KEY', '');
        if ($secretKey === '') {
            return [
                'supported' => false,
                'verified' => false,
                'status' => 'Pending',
                'provider_tx_id' => null,
                'amount' => null,
                'currency' => null,
                'message' => 'GREY_SECRET_KEY is not configured. Use manual admin reconciliation after confirming bank inflow.',
            ];
        }

        $url = $this->baseUrl() . '/api/v1/transactions?client_reference=' . rawurlencode($reference);
        $ch = curl_init($url);
        if ($ch === false) {
            return [
                'supported' => true,
                'verified' => false,
                'status' => 'Pending',
                'provider_tx_id' => null,
                'amount' => null,
                'currency' => null,
                'message' => 'Could not initialize HTTP client for Grey Business API.',
            ];
        }

        curl_setopt_array($ch, [
            CURLOPT_RETURNTRANSFER => true,
            CURLOPT_TIMEOUT => 20,
            CURLOPT_HTTPHEADER => [
                'Accept: application/json',
                'Authorization: Bearer ' . $secretKey,
            ],
        ]);

        $raw = curl_exec($ch);
        $httpCode = (int) curl_getinfo($ch, CURLINFO_HTTP_CODE);
        $curlError = curl_error($ch);
        curl_close($ch);

        if ($raw === false || $curlError !== '') {
            return [
                'supported' => true,
                'verified' => false,
                'status' => 'Processing',
                'provider_tx_id' => null,
                'amount' => null,
                'currency' => null,
                'message' => 'Network error contacting Grey Business API: ' . $curlError,
            ];
        }

        if ($httpCode < 200 || $httpCode >= 300) {
            return [
                'supported' => true,
                'verified' => false,
                'status' => 'Pending',
                'provider_tx_id' => null,
                'amount' => null,
                'currency' => null,
                'message' => "Grey API returned HTTP {$httpCode}. Verify manually or wait for webhook.",
            ];
        }

        $decoded = json_decode($raw, true);
        if (!is_array($decoded)) {
            return [
                'supported' => true,
                'verified' => false,
                'status' => 'Pending',
                'provider_tx_id' => null,
                'amount' => null,
                'currency' => null,
                'message' => 'Invalid JSON returned by Grey Business API.',
            ];
        }

        $items = $decoded['data'] ?? $decoded['transactions'] ?? [];
        if (is_array($items) && isset($items[0]) && is_array($items[0])) {
            $tx = $items[0];
        } elseif (isset($decoded['data']) && is_array($decoded['data']) && isset($decoded['data']['amount'])) {
            $tx = $decoded['data'];
        } else {
            return [
                'supported' => true,
                'verified' => false,
                'status' => 'Pending',
                'provider_tx_id' => null,
                'amount' => null,
                'currency' => null,
                'message' => 'No matching Grey inflow found yet for reference ' . $reference,
            ];
        }

        $txStatus = strtolower((string) ($tx['status'] ?? ''));
        $txAmount = isset($tx['amount']) ? (float) $tx['amount'] : 0.0;
        $txCurrency = strtoupper((string) ($tx['currency'] ?? ''));
        $txId = isset($tx['id']) ? (string) $tx['id'] : null;

        if ($txCurrency !== strtoupper($expectedCurrency) || abs($txAmount - $expectedAmount) > 0.01) {
            return [
                'supported' => true,
                'verified' => false,
                'status' => 'Processing',
                'provider_tx_id' => $txId,
                'amount' => $txAmount,
                'currency' => $txCurrency,
                'message' => 'Amount or currency mismatch detected during server-side verification.',
            ];
        }

        if (in_array($txStatus, ['success', 'succeeded', 'completed', 'received', 'settled'], true)) {
            return [
                'supported' => true,
                'verified' => true,
                'status' => 'Paid',
                'provider_tx_id' => $txId,
                'amount' => $txAmount,
                'currency' => $txCurrency,
                'message' => 'Verified incoming Grey bank deposit.',
            ];
        }

        if (in_array($txStatus, ['failed', 'reversed', 'cancelled'], true)) {
            return [
                'supported' => true,
                'verified' => false,
                'status' => 'Failed',
                'provider_tx_id' => $txId,
                'amount' => $txAmount,
                'currency' => $txCurrency,
                'message' => 'Grey reported transaction status: ' . $txStatus,
            ];
        }

        return [
            'supported' => true,
            'verified' => false,
            'status' => 'Processing',
            'provider_tx_id' => $txId,
            'amount' => $txAmount,
            'currency' => $txCurrency,
            'message' => 'Grey transaction is still settling (' . ($txStatus ?: 'pending') . ').',
        ];
    }

    public function verifyWebhookSignature(string $rawBody, string $providedSignature): bool
    {
        $secret = Config::get('GREY_WEBHOOK_SECRET', '');
        if ($secret === '' || $providedSignature === '') {
            return false;
        }
        $normalized = preg_replace('/^sha256=/i', '', trim($providedSignature)) ?? '';
        $computed = hash_hmac('sha256', $rawBody, $secret);
        return hash_equals($computed, $normalized);
    }
}
