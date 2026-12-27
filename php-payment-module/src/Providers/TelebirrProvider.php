<?php
declare(strict_types=1);

require_once __DIR__ . '/../../config/config.php';
require_once __DIR__ . '/../PaymentGatewayInterface.php';

/**
 * Telebirr module operating in manual transfer verification mode until an officially
 * authorized merchant API integration is added independently here.
 */
final class TelebirrProvider implements PaymentGatewayInterface
{
    public function getCode(): string
    {
        return 'TELEBIRR';
    }

    public function getDisplayName(): string
    {
        return 'Telebirr';
    }

    public function getCurrency(): string
    {
        return 'ETB';
    }

    public function supportsAutomatedCheckout(): bool
    {
        return false;
    }

    public function supportsWebhook(): bool
    {
        return false;
    }

    public function initiatePayment(array $transaction, array $providerConfig): array
    {
        $details = trim((string) ($providerConfig['account_details'] ?? ''));
        if ($details === '' || str_contains($details, 'Set TELEBIRR_ACCOUNT_DETAILS')) {
            $details = Config::get('TELEBIRR_ACCOUNT_DETAILS', 'Configure TELEBIRR_ACCOUNT_DETAILS in server .env');
        }
        return [
            'mode' => 'manual_bank_transfer',
            'instructions' => (string) ($providerConfig['instructions']
                ?? 'Transfer the exact ETB amount via Telebirr and submit your transaction reference. Admin approval is required before unlocking.'),
            'account_details' => $details,
            'reference' => (string) $transaction['reference'],
        ];
    }

    public function verifyTransaction(string $reference, float $expectedAmount, string $expectedCurrency): array
    {
        return [
            'supported' => false,
            'verified' => false,
            'status' => 'Pending',
            'provider_tx_id' => null,
            'amount' => null,
            'currency' => null,
            'message' => 'Automated Telebirr API verification is not enabled; reconcile manually in Admin Payments.',
        ];
    }

    public function verifyWebhookSignature(string $rawBody, string $providedSignature): bool
    {
        return false;
    }
}
