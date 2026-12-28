<?php
declare(strict_types=1);

require_once __DIR__ . '/../config/config.php';
require_once __DIR__ . '/Security.php';

/**
 * VistaMindora Education — Official Telegram Links & Optional Bot API Service.
 *
 * IMPORTANT:
 * - Official Telegram contact (@VistaMindora) and community (@VistaMindoraEducation) work
 *   directly via HTTPS links independently of any bot.
 * - Optional Bot API features require TELEGRAM_BOT_TOKEN in server .env and explicit user consent.
 * - Never exposes bot tokens in frontend code or pretends private Telegram messages auto-sync.
 */
final class TelegramService
{
    public const DEFAULT_CONTACT_URL = 'https://t.me/VistaMindora';
    public const DEFAULT_CONTACT_USERNAME = '@VistaMindora';
    public const DEFAULT_COMMUNITY_URL = 'https://t.me/VistaMindoraEducation';
    public const DEFAULT_COMMUNITY_USERNAME = '@VistaMindoraEducation';

    public function __construct(private PDO $pdo) {}

    public static function isBotConfigured(): bool
    {
        return Config::has('TELEGRAM_BOT_TOKEN');
    }

    /** @return array<string, string> */
    public function getCommunitySettings(): array
    {
        $defaults = [
            'brand_name' => 'VistaMindora Education',
            'tagline' => 'Learn. Discover. Inspire.',
            'telegram_contact_url' => self::DEFAULT_CONTACT_URL,
            'telegram_contact_username' => self::DEFAULT_CONTACT_USERNAME,
            'telegram_community_url' => self::DEFAULT_COMMUNITY_URL,
            'telegram_community_username' => self::DEFAULT_COMMUNITY_USERNAME,
            'community_heading' => 'Join the VistaMindora Learning Community',
            'community_description' => 'Connect with fellow learners, receive educational updates, discover learning opportunities, and grow together with VistaMindora Education.',
            'community_guidelines' => "1. Be respectful and supportive to every learner and instructor.\n2. Share verified study resources and ask thoughtful questions.\n3. No spam, unauthorized promotions, or exam dishonesty.\n4. Protect personal privacy—never post passwords or payment receipts publicly.",
            'support_email' => 'smdy12212722@gmail.com',
        ];
        try {
            $rows = $this->pdo->query('SELECT setting_key, setting_value FROM community_settings')->fetchAll();
            foreach ($rows as $row) {
                $k = (string) $row['setting_key'];
                $v = (string) $row['setting_value'];
                if ($v !== '') {
                    $defaults[$k] = $v;
                }
            }
        } catch (Throwable) {
            // Gracefully return defaults if migration hasn't run yet
        }
        $defaults['telegram_contact_url'] = Security::safeUrl($defaults['telegram_contact_url'], self::DEFAULT_CONTACT_URL);
        $defaults['telegram_community_url'] = Security::safeUrl($defaults['telegram_community_url'], self::DEFAULT_COMMUNITY_URL);
        return $defaults;
    }

    /** @param array<string, string> $updates */
    public function saveCommunitySettings(array $updates, int $adminId): void
    {
        $allowedKeys = [
            'telegram_contact_url', 'telegram_contact_username',
            'telegram_community_url', 'telegram_community_username',
            'community_heading', 'community_description',
            'community_guidelines', 'support_email',
        ];
        $stmt = $this->pdo->prepare(
            'INSERT INTO community_settings (setting_key, setting_value, updated_by) VALUES (?, ?, ?)
             ON DUPLICATE KEY UPDATE setting_value = VALUES(setting_value), updated_by = VALUES(updated_by)'
        );
        foreach ($allowedKeys as $key) {
            if (!array_key_exists($key, $updates)) {
                continue;
            }
            $val = trim((string) $updates[$key]);
            if (str_ends_with($key, '_url') && $val !== '') {
                $safe = Security::safeUrl($val, '');
                if ($safe === '') {
                    throw new RuntimeException("Invalid URL for {$key}. Only https:// or http:// URLs are allowed.");
                }
                $val = $safe;
            }
            $stmt->execute([$key, $val, $adminId]);
        }
    }

    public function verifyWebhookSecret(?string $headerValue): bool
    {
        $expected = Config::get('TELEGRAM_WEBHOOK_SECRET');
        if ($expected === '' || !is_string($headerValue) || $headerValue === '') {
            return false;
        }
        return hash_equals($expected, $headerValue);
    }

    /**
     * Sends a message via the official Telegram Bot API only when configured and consented.
     */
    public function sendBotMessage(string $chatId, string $text): bool
    {
        $token = Config::get('TELEGRAM_BOT_TOKEN');
        if ($token === '' || trim($chatId) === '' || trim($text) === '') {
            return false;
        }
        $endpoint = "https://api.telegram.org/bot{$token}/sendMessage";
        $ch = curl_init($endpoint);
        curl_setopt_array($ch, [
            CURLOPT_POST => true,
            CURLOPT_POSTFIELDS => http_build_query([
                'chat_id' => $chatId,
                'text' => substr($text, 0, 4000),
                'disable_web_page_preview' => 'true',
            ]),
            CURLOPT_RETURNTRANSFER => true,
            CURLOPT_TIMEOUT => 10,
        ]);
        $raw = curl_exec($ch);
        $code = (int) curl_getinfo($ch, CURLINFO_HTTP_CODE);
        curl_close($ch);
        return is_string($raw) && $code >= 200 && $code < 300;
    }

    /** @return array<string, mixed>|null */
    public function getUserTelegramLink(int $userId): ?array
    {
        try {
            $stmt = $this->pdo->prepare('SELECT * FROM telegram_user_links WHERE user_id = ? LIMIT 1');
            $stmt->execute([$userId]);
            $row = $stmt->fetch();
            return $row ?: null;
        } catch (Throwable) {
            return null;
        }
    }

    public function saveUserConsent(int $userId, string $telegramUsername, bool $optIn): void
    {
        $cleanUser = ltrim(trim($telegramUsername), '@');
        $cleanUser = preg_replace('/[^a-zA-Z0-9_]/', '', $cleanUser) ?? '';
        $this->pdo->prepare(
            'INSERT INTO telegram_user_links (user_id, telegram_username, opt_in_notifications)
             VALUES (?, ?, ?)
             ON DUPLICATE KEY UPDATE telegram_username = VALUES(telegram_username), opt_in_notifications = VALUES(opt_in_notifications)'
        )->execute([$userId, $cleanUser !== '' ? '@' . $cleanUser : null, $optIn ? 1 : 0]);
    }
}
