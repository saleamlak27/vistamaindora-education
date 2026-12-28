<?php
declare(strict_types=1);

require_once __DIR__ . '/../config/config.php';
require_once __DIR__ . '/Security.php';

/**
 * Standard Google OAuth 2.0 Authorization Code flow for VistaMindora Education.
 * Secrets stay exclusively on the PHP backend via config/.env.
 */
final class GoogleOAuth
{
    public static function isConfigured(): bool
    {
        return Config::has('GOOGLE_CLIENT_ID')
            && Config::has('GOOGLE_CLIENT_SECRET')
            && Config::has('GOOGLE_REDIRECT_URI');
    }

    public static function authorizationUrl(): string
    {
        Security::startSession();
        $state = bin2hex(random_bytes(24));
        $_SESSION['google_oauth_state'] = $state;

        $params = [
            'client_id' => Config::get('GOOGLE_CLIENT_ID'),
            'redirect_uri' => Config::get('GOOGLE_REDIRECT_URI'),
            'response_type' => 'code',
            'scope' => 'openid email profile',
            'state' => $state,
            'prompt' => 'select_account',
            'access_type' => 'online',
        ];
        return 'https://accounts.google.com/o/oauth2/v2/auth?' . http_build_query($params);
    }

    /** @return array{sub:string,email:string,email_verified:bool,name:string,picture:string} */
    public static function handleCallback(string $code, string $state): array
    {
        Security::startSession();
        $expectedState = (string) ($_SESSION['google_oauth_state'] ?? '');
        unset($_SESSION['google_oauth_state']);

        if ($expectedState === '' || !hash_equals($expectedState, $state)) {
            throw new RuntimeException('Invalid Google OAuth state token. Please try signing in again.');
        }

        if (!self::isConfigured()) {
            throw new RuntimeException('Google OAuth 2.0 is not yet configured in server .env.');
        }

        $tokenResponse = self::postForm('https://oauth2.googleapis.com/token', [
            'code' => $code,
            'client_id' => Config::get('GOOGLE_CLIENT_ID'),
            'client_secret' => Config::get('GOOGLE_CLIENT_SECRET'),
            'redirect_uri' => Config::get('GOOGLE_REDIRECT_URI'),
            'grant_type' => 'authorization_code',
        ]);

        $accessToken = (string) ($tokenResponse['access_token'] ?? '');
        if ($accessToken === '') {
            throw new RuntimeException('Google token exchange failed.');
        }

        $profile = self::getJson('https://openidconnect.googleapis.com/v1/userinfo', $accessToken);
        $email = strtolower(trim((string) ($profile['email'] ?? '')));
        $verified = filter_var($profile['email_verified'] ?? false, FILTER_VALIDATE_BOOLEAN);
        if ($email === '' || !$verified) {
            throw new RuntimeException('Google account email must be verified.');
        }

        return [
            'sub' => (string) ($profile['sub'] ?? ''),
            'email' => $email,
            'email_verified' => true,
            'name' => trim((string) ($profile['name'] ?? explode('@', $email)[0])),
            'picture' => Security::safeUrl((string) ($profile['picture'] ?? ''), ''),
        ];
    }

    /** @return array<string, mixed> */
    public static function upsertGoogleUser(PDO $pdo, array $profile): array
    {
        $superAdminEmail = strtolower(trim(Config::get('SUPER_ADMIN_EMAIL', 'smdy12212722@gmail.com')));
        $isSuperAdmin = $profile['email_verified'] && $superAdminEmail !== '' && hash_equals($superAdminEmail, $profile['email']);

        $stmt = $pdo->prepare('SELECT * FROM users WHERE email = ? OR (google_sub IS NOT NULL AND google_sub = ?) LIMIT 1');
        $stmt->execute([$profile['email'], $profile['sub']]);
        $existing = $stmt->fetch();

        if ($existing) {
            $newRole = $isSuperAdmin ? 'super_admin' : (string) $existing['role'];
            $upd = $pdo->prepare(
                'UPDATE users SET google_sub = ?, avatar_url = ?, role = ?, online_at = NOW() WHERE id = ?'
            );
            $upd->execute([
                $profile['sub'] !== '' ? $profile['sub'] : $existing['google_sub'],
                $profile['picture'] !== '' ? $profile['picture'] : $existing['avatar_url'],
                $newRole,
                (int) $existing['id'],
            ]);
            if ((int) ($existing['blocked'] ?? 0) === 1) {
                throw new RuntimeException('This account has been suspended. Please contact VistaMindora support.');
            }
            $existing['role'] = $newRole;
            $existing['avatar_url'] = $profile['picture'] !== '' ? $profile['picture'] : $existing['avatar_url'];
            return $existing;
        }

        $role = $isSuperAdmin ? 'super_admin' : 'student';
        // Unusable random hash for OAuth-only accounts
        $placeholderHash = password_hash(bin2hex(random_bytes(32)), PASSWORD_DEFAULT);
        $ins = $pdo->prepare(
            'INSERT INTO users (full_name, email, password_hash, role, google_sub, avatar_url, online_at)
             VALUES (?, ?, ?, ?, ?, ?, NOW())'
        );
        $ins->execute([
            $profile['name'],
            $profile['email'],
            $placeholderHash,
            $role,
            $profile['sub'] !== '' ? $profile['sub'] : null,
            $profile['picture'] !== '' ? $profile['picture'] : null,
        ]);

        return [
            'id' => (int) $pdo->lastInsertId(),
            'full_name' => $profile['name'],
            'email' => $profile['email'],
            'role' => $role,
            'avatar_url' => $profile['picture'],
        ];
    }

    /** @param array<string, string> $fields @return array<string, mixed> */
    private static function postForm(string $url, array $fields): array
    {
        $ch = curl_init($url);
        curl_setopt_array($ch, [
            CURLOPT_POST => true,
            CURLOPT_POSTFIELDS => http_build_query($fields),
            CURLOPT_RETURNTRANSFER => true,
            CURLOPT_TIMEOUT => 15,
            CURLOPT_HTTPHEADER => ['Accept: application/json'],
        ]);
        $raw = curl_exec($ch);
        $code = (int) curl_getinfo($ch, CURLINFO_HTTP_CODE);
        curl_close($ch);
        if (!is_string($raw) || $code >= 400) {
            throw new RuntimeException('Google OAuth request failed (HTTP ' . $code . ').');
        }
        $decoded = json_decode($raw, true);
        return is_array($decoded) ? $decoded : [];
    }

    /** @return array<string, mixed> */
    private static function getJson(string $url, string $bearerToken): array
    {
        $ch = curl_init($url);
        curl_setopt_array($ch, [
            CURLOPT_RETURNTRANSFER => true,
            CURLOPT_TIMEOUT => 15,
            CURLOPT_HTTPHEADER => [
                'Accept: application/json',
                'Authorization: Bearer ' . $bearerToken,
            ],
        ]);
        $raw = curl_exec($ch);
        $code = (int) curl_getinfo($ch, CURLINFO_HTTP_CODE);
        curl_close($ch);
        if (!is_string($raw) || $code >= 400) {
            throw new RuntimeException('Google profile lookup failed (HTTP ' . $code . ').');
        }
        $decoded = json_decode($raw, true);
        return is_array($decoded) ? $decoded : [];
    }
}
