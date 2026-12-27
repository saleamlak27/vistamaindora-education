<?php
declare(strict_types=1);

interface PaymentGatewayInterface
{
    public function getCode(): string;

    public function getDisplayName(): string;

    public function getCurrency(): string;

    /**
     * Returns true ONLY if the provider's official API supports hosted automated checkout redirects.
     */
    public function supportsAutomatedCheckout(): bool;

    public function supportsWebhook(): bool;

    /**
     * Prepares checkout instructions or API payload without fabricating unsupported endpoints.
     *
     * @param array<string,mixed> $transaction
     * @param array<string,mixed> $providerConfig
     * @return array{mode:string,instructions:string,account_details:string,reference:string}
     */
    public function initiatePayment(array $transaction, array $providerConfig): array;

    /**
     * Verifies a transaction server-side against the provider's official API when supported.
     *
     * @return array{supported:bool,verified:bool,status:string,provider_tx_id:?string,amount:?float,currency:?string,message:string}
     */
    public function verifyTransaction(string $reference, float $expectedAmount, string $expectedCurrency): array;

    /**
     * Verifies an incoming webhook signature using constant-time HMAC comparison.
     */
    public function verifyWebhookSignature(string $rawBody, string $providedSignature): bool;
}
