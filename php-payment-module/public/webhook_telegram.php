<?php
declare(strict_types=1);

require_once __DIR__ . '/../config/config.php';
require_once __DIR__ . '/../src/Database.php';
require_once __DIR__ . '/../src/TelegramService.php';

header('Content-Type: application/json; charset=utf-8');

if ($_SERVER['REQUEST_METHOD'] !== 'POST') {
    http_response_code(405);
    echo json_encode(['ok' => false, 'error' => 'Method not allowed']);
    exit;
}

$pdo = Database::connection();
$tg = new TelegramService($pdo);

if (!TelegramService::isBotConfigured()) {
    http_response_code(503);
    echo json_encode(['ok' => false, 'error' => 'Telegram Bot Token is not configured on this server.']);
    exit;
}

$secretHeader = $_SERVER['HTTP_X_TELEGRAM_BOT_API_SECRET_TOKEN'] ?? null;
if (!$tg->verifyWebhookSecret(is_string($secretHeader) ? $secretHeader : null)) {
    http_response_code(401);
    echo json_encode(['ok' => false, 'error' => 'Invalid Telegram webhook secret token.']);
    exit;
}

$raw = file_get_contents('php://input');
$update = is_string($raw) ? json_decode($raw, true) : null;
if (!is_array($update)) {
    http_response_code(400);
    echo json_encode(['ok' => false, 'error' => 'Invalid JSON payload']);
    exit;
}

$message = $update['message'] ?? null;
if (is_array($message) && isset($message['chat']['id'])) {
    $chatId = (string) $message['chat']['id'];
    $text = trim((string) ($message['text'] ?? ''));
    $settings = $tg->getCommunitySettings();

    if ($text === '/start' || str_starts_with($text, '/start ')) {
        $tg->sendBotMessage(
            $chatId,
            "Welcome to {$settings['brand_name']}!\n{$settings['tagline']}\n\n"
            . "Official Support: {$settings['telegram_contact_url']}\n"
            . "Education Community: {$settings['telegram_community_url']}\n"
            . "Send /help anytime for quick links."
        );
    } elseif ($text === '/help') {
        $tg->sendBotMessage(
            $chatId,
            "VistaMindora Education Links:\n"
            . "• Direct Contact: {$settings['telegram_contact_url']}\n"
            . "• Community: {$settings['telegram_community_url']}\n"
            . "• Website: " . Config::get('APP_URL', 'https://yourdomain.example')
        );
    }
}

echo json_encode(['ok' => true]);
