<?php
declare(strict_types=1);

require_once __DIR__ . '/../../config/config.php';
require_once __DIR__ . '/../PaymentGatewayInterface.php';

/**
 * CBE Birr / Commercial Bank of Ethiopia module operating in manual verification mode.
 */
final class CbeBirrProvider implements PaymentGatewayInterface
{
    public function getCode(): string
    {
        return 'CBE_BIRR';
    }

    public function getDisplayName(): string
    {
        return 'CBE Birr / Bank';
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
        if ($details === '' || str_contains($details, 'Set CBE_ACCOUNT_DETAILS')) {
            $details = Config::get('CBE_ACCOUNT_DETAILS', 'Configure CBE_ACCOUNT_DETAILS in server .env');
        }
        return [
            'mode' => 'manual_bank_transfer',
            'instructions' => (string) ($providerConfig['instructions']
                ?? 'Transfer the exact ETB amount to our CBE account and submit your FT receipt ID. Course access unlocks only after bank verification.'),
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
            'message' => 'CBE Birr automated API verification is not enabled; reconcile manually against bank statements.',
        ];
    }

    public function verifyWebhookSignature(string $rawBody, string $providedSignature): bool
    {
        return false;
    }
}
