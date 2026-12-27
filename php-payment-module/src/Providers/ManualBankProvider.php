<?php
declare(strict_types=1);

require_once __DIR__ . '/../../config/config.php';
require_once __DIR__ . '/../PaymentGatewayInterface.php';

final class ManualBankProvider implements PaymentGatewayInterface
{
    public function getCode(): string
    {
        return 'MANUAL_BANK';
    }

    public function getDisplayName(): string
    {
        return 'Manual Bank Transfer';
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
        return false;
    }

    public function initiatePayment(array $transaction, array $providerConfig): array
    {
        $details = trim((string) ($providerConfig['account_details'] ?? ''));
        if ($details === '' || str_contains($details, 'Set MANUAL_BANK_DETAILS')) {
            $details = Config::get('MANUAL_BANK_DETAILS', 'Configure MANUAL_BANK_DETAILS in server .env');
        }
        return [
            'mode' => 'manual_bank_transfer',
            'instructions' => (string) ($providerConfig['instructions']
                ?? 'Transfer the exact amount and enter your bank receipt reference. An administrator verifies payment before unlocking the course.'),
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
            'message' => 'Manual bank transfers require administrator reconciliation against bank statements.',
        ];
    }

    public function verifyWebhookSignature(string $rawBody, string $providedSignature): bool
    {
        return false;
    }
}
