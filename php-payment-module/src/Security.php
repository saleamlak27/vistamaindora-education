<?php
declare(strict_types=1);

require_once __DIR__ . '/../config/config.php';

final class Security
{
    public const ADMIN_ROLES = ['admin', 'super_admin', 'administrator'];
    public const INSTRUCTOR_ROLES = ['teacher', 'instructor'];
    public const STAFF_ROLES = ['admin', 'super_admin', 'administrator', 'teacher', 'instructor', 'registrar', 'finance_officer'];
    public const ALL_ROLES = ['super_admin', 'administrator', 'teacher', 'student', 'registrar', 'finance_officer', 'admin'];

    public static function startSession(): void
    {
        if (session_status() === PHP_SESSION_ACTIVE) {
            return;
        }
        $isHttps = (!empty($_SERVER['HTTPS']) && $_SERVER['HTTPS'] !== 'off')
            || (($_SERVER['SERVER_PORT'] ?? '') === '443')
            || (strtolower((string) ($_SERVER['HTTP_X_FORWARDED_PROTO'] ?? '')) === 'https');

        session_set_cookie_params([
            'lifetime' => 0,
            'path' => '/',
            'secure' => $isHttps,
            'httponly' => true,
            'samesite' => 'Lax',
        ]);
        session_start();
    }

    public static function sendSecurityHeaders(): void
    {
        if (headers_sent()) {
            return;
        }
        header('X-Content-Type-Options: nosniff');
        header('X-Frame-Options: SAMEORIGIN');
        header('Referrer-Policy: strict-origin-when-cross-origin');
        header('Permissions-Policy: camera=(), microphone=(), geolocation=()');
    }

    public static function csrfToken(): string
    {
        self::startSession();
        if (empty($_SESSION['csrf_token']) || !is_string($_SESSION['csrf_token'])) {
            $_SESSION['csrf_token'] = bin2hex(random_bytes(32));
        }
        return $_SESSION['csrf_token'];
    }

    public static function verifyCsrf(?string $submittedToken): void
    {
        self::startSession();
        $expected = $_SESSION['csrf_token'] ?? '';
        if (!is_string($submittedToken) || $expected === '' || !hash_equals($expected, $submittedToken)) {
            if (self::wantsJson()) {
                self::jsonError('Invalid CSRF token. Please refresh the page and try again.', 403);
            }
            http_response_code(403);
            exit('Invalid CSRF token. Please refresh the page and try again.');
        }
    }

    public static function verifyCsrfFromRequest(): void
    {
        $token = $_POST['csrf_token']
            ?? $_SERVER['HTTP_X_CSRF_TOKEN']
            ?? null;
        if (!is_string($token) || $token === '') {
            $raw = file_get_contents('php://input');
            if (is_string($raw) && $raw !== '') {
                $decoded = json_decode($raw, true);
                if (is_array($decoded) && isset($decoded['csrf_token']) && is_string($decoded['csrf_token'])) {
                    $token = $decoded['csrf_token'];
                }
            }
        }
        self::verifyCsrf(is_string($token) ? $token : null);
    }

    public static function e(?string $value): string
    {
        return htmlspecialchars((string) $value, ENT_QUOTES | ENT_SUBSTITUTE, 'UTF-8');
    }

    public static function safeUrl(?string $url, string $fallback = '#'): string
    {
        $trimmed = trim((string) $url);
        if ($trimmed === '') {
            return $fallback;
        }
        if (str_starts_with($trimmed, '/') && !str_starts_with($trimmed, '//')) {
            return $trimmed;
        }
        $parts = parse_url($trimmed);
        if ($parts === false || empty($parts['scheme'])) {
            return $fallback;
        }
        $scheme = strtolower($parts['scheme']);
        if (!in_array($scheme, ['http', 'https'], true)) {
            return $fallback;
        }
        if (preg_match('/[\s<>"]/', $trimmed)) {
            return $fallback;
        }
        return $trimmed;
    }

    /** @param array<string, mixed> $userRow */
    public static function loginUser(array $userRow): void
    {
        self::startSession();
        session_regenerate_id(true);
        $_SESSION['user'] = [
            'id' => (int) $userRow['id'],
            'email' => (string) $userRow['email'],
            'full_name' => (string) $userRow['full_name'],
            'role' => self::normalizeRole((string) ($userRow['role'] ?? 'student')),
            'avatar_url' => (string) ($userRow['avatar_url'] ?? ''),
        ];
        $_SESSION['csrf_token'] = bin2hex(random_bytes(32));
    }

    public static function logoutUser(): void
    {
        self::startSession();
        $_SESSION = [];
        if (ini_get('session.use_cookies')) {
            $params = session_get_cookie_params();
            setcookie(
                session_name(),
                '',
                time() - 42000,
                $params['path'],
                $params['domain'],
                (bool) $params['secure'],
                (bool) $params['httponly']
            );
        }
        session_destroy();
    }

    public static function normalizeRole(string $role): string
    {
        $r = strtolower(trim($role));
        return match ($r) {
            'admin' => 'administrator',
            'instructor' => 'teacher',
            'super_admin', 'administrator', 'teacher', 'student', 'registrar', 'finance_officer' => $r,
            default => 'student',
        };
    }

    public static function roleLabel(string $role): string
    {
        return match (self::normalizeRole($role)) {
            'super_admin' => 'Super Admin',
            'administrator' => 'Administrator',
            'teacher' => 'Instructor',
            'registrar' => 'Registrar',
            'finance_officer' => 'Finance Officer',
            default => 'Student',
        };
    }

    public static function isAdmin(?array $user): bool
    {
        if ($user === null) {
            return false;
        }
        return in_array(strtolower((string) ($user['role'] ?? '')), self::ADMIN_ROLES, true);
    }

    public static function isInstructor(?array $user): bool
    {
        if ($user === null) {
            return false;
        }
        return in_array(strtolower((string) ($user['role'] ?? '')), self::INSTRUCTOR_ROLES, true);
    }

    public static function isStaff(?array $user): bool
    {
        if ($user === null) {
            return false;
        }
        return in_array(strtolower((string) ($user['role'] ?? '')), self::STAFF_ROLES, true);
    }

    /** @return array{id:int,email:string,full_name:string,role:string,avatar_url?:string}|null */
    public static function currentUser(): ?array
    {
        self::startSession();
        $user = $_SESSION['user'] ?? null;
        return is_array($user) ? $user : null;
    }

    /** @return array{id:int,email:string,full_name:string,role:string,avatar_url?:string} */
    public static function requireAuth(): array
    {
        $user = self::currentUser();
        if ($user === null) {
            if (self::wantsJson()) {
                self::jsonError('Authentication required.', 401);
            }
            $next = rawurlencode((string) ($_SERVER['REQUEST_URI'] ?? '/'));
            header("Location: /login.php?next={$next}");
            exit;
        }
        return $user;
    }

    /** @return array{id:int,email:string,full_name:string,role:string,avatar_url?:string} */
    public static function requireAdmin(): array
    {
        $user = self::requireAuth();
        if (!self::isAdmin($user)) {
            if (self::wantsJson()) {
                self::jsonError('Forbidden: administrator access is required.', 403);
            }
            http_response_code(403);
            exit('Forbidden: administrator access is required.');
        }
        return $user;
    }

    /** @return array{id:int,email:string,full_name:string,role:string,avatar_url?:string} */
    public static function requireInstructorOrAdmin(): array
    {
        $user = self::requireAuth();
        if (!self::isAdmin($user) && !self::isInstructor($user)) {
            if (self::wantsJson()) {
                self::jsonError('Forbidden: instructor or administrator access is required.', 403);
            }
            http_response_code(403);
            exit('Forbidden: instructor or administrator access is required.');
        }
        return $user;
    }

    public static function clientIp(): string
    {
        return substr((string) ($_SERVER['REMOTE_ADDR'] ?? 'unknown'), 0, 64);
    }

    public static function wantsJson(): bool
    {
        $accept = strtolower((string) ($_SERVER['HTTP_ACCEPT'] ?? ''));
        $script = strtolower((string) ($_SERVER['SCRIPT_NAME'] ?? ''));
        return str_contains($accept, 'application/json') || str_contains($script, '/api/');
    }

    /** @param array<string, mixed> $payload */
    public static function jsonResponse(array $payload, int $status = 200): never
    {
        self::sendSecurityHeaders();
        http_response_code($status);
        header('Content-Type: application/json; charset=utf-8');
        header('Cache-Control: no-store');
        echo json_encode($payload, JSON_UNESCAPED_SLASHES | JSON_UNESCAPED_UNICODE);
        exit;
    }

    public static function jsonError(string $message, int $status = 400): never
    {
        self::jsonResponse(['ok' => false, 'error' => $message], $status);
    }

    /**
     * Database-backed sliding-window rate limiter.
     */
    public static function enforceRateLimit(PDO $pdo, string $bucket, int $maxHits, int $windowSeconds): bool
    {
        $key = substr(hash('sha256', $bucket . '|' . self::clientIp()), 0, 128);
        try {
            $stmt = $pdo->prepare('SELECT hit_count, TIMESTAMPDIFF(SECOND, window_start, NOW()) AS elapsed FROM rate_limits WHERE rate_key = ? LIMIT 1');
            $stmt->execute([$key]);
            $row = $stmt->fetch();

            if (!$row || (int) $row['elapsed'] >= $windowSeconds) {
                $up = $pdo->prepare(
                    'INSERT INTO rate_limits (rate_key, hit_count, window_start) VALUES (?, 1, NOW())
                     ON DUPLICATE KEY UPDATE hit_count = 1, window_start = NOW()'
                );
                $up->execute([$key]);
                return true;
            }

            if ((int) $row['hit_count'] >= $maxHits) {
                return false;
            }

            $inc = $pdo->prepare('UPDATE rate_limits SET hit_count = hit_count + 1 WHERE rate_key = ?');
            $inc->execute([$key]);
            return true;
        } catch (Throwable) {
            return true;
        }
    }

    /**
     * Validates and securely stores an uploaded file inside storage/uploads/{subdir}/
     * with MIME inspection, extension allowlist, size limit, and random filename.
     *
     * @param array<string, mixed> $file
     * @param array<string, list<string>> $allowedExtMimeMap
     * @return array{file_name:string,storage_path:string,mime_type:string,size_bytes:int}
     */
    public static function validateAndStoreUpload(
        array $file,
        string $subdir,
        array $allowedExtMimeMap,
        ?int $maxBytes = null
    ): array {
        if (!isset($file['error']) || is_array($file['error'])) {
            throw new RuntimeException('Invalid upload payload.');
        }
        $err = (int) $file['error'];
        if ($err !== UPLOAD_ERR_OK) {
            throw new RuntimeException('File upload failed (error code ' . $err . ').');
        }
        $tmpPath = (string) ($file['tmp_name'] ?? '');
        if ($tmpPath === '' || !is_uploaded_file($tmpPath)) {
            throw new RuntimeException('Invalid uploaded file source.');
        }

        $maxMb = max(1, min(25, (int) Config::get('MAX_UPLOAD_MB', '5')));
        $limit = $maxBytes ?? ($maxMb * 1024 * 1024);
        $size = (int) ($file['size'] ?? 0);
        if ($size <= 0 || $size > $limit) {
            throw new RuntimeException('File exceeds maximum allowed size (' . round($limit / 1048576, 1) . ' MB).');
        }

        $originalName = basename((string) ($file['name'] ?? 'upload'));
        $originalName = preg_replace('/[^a-zA-Z0-9._-]/', '_', $originalName) ?? 'file';
        $ext = strtolower(pathinfo($originalName, PATHINFO_EXTENSION));
        if (!array_key_exists($ext, $allowedExtMimeMap)) {
            throw new RuntimeException('File type .' . $ext . ' is not permitted.');
        }

        $finfo = new finfo(FILEINFO_MIME_TYPE);
        $detectedMime = (string) $finfo->file($tmpPath);
        if (!in_array($detectedMime, $allowedExtMimeMap[$ext], true)) {
            throw new RuntimeException('File content does not match the allowed MIME type.');
        }

        $safeSubdir = preg_replace('/[^a-z0-9_-]/i', '', $subdir) ?: 'general';
        $baseDir = realpath(__DIR__ . '/../storage');
        if ($baseDir === false) {
            $baseDir = __DIR__ . '/../storage';
            if (!is_dir($baseDir) && !mkdir($baseDir, 0750, true) && !is_dir($baseDir)) {
                throw new RuntimeException('Unable to initialize storage directory.');
            }
            $baseDir = realpath($baseDir) ?: $baseDir;
        }
        $targetDir = $baseDir . DIRECTORY_SEPARATOR . 'uploads' . DIRECTORY_SEPARATOR . $safeSubdir;
        if (!is_dir($targetDir) && !mkdir($targetDir, 0750, true) && !is_dir($targetDir)) {
            throw new RuntimeException('Unable to initialize upload directory.');
        }

        $storedName = bin2hex(random_bytes(16)) . '.' . $ext;
        $fullPath = $targetDir . DIRECTORY_SEPARATOR . $storedName;

        // Verify path confinement strictly inside storage/
        $resolvedTargetDir = realpath($targetDir);
        if ($resolvedTargetDir === false || !str_starts_with($resolvedTargetDir, $baseDir . DIRECTORY_SEPARATOR)) {
            throw new RuntimeException('Invalid storage destination.');
        }

        if (!move_uploaded_file($tmpPath, $fullPath)) {
            throw new RuntimeException('Failed to save uploaded file.');
        }
        @chmod($fullPath, 0640);

        return [
            'file_name' => substr($originalName, 0, 160),
            'storage_path' => 'uploads/' . $safeSubdir . '/' . $storedName,
            'mime_type' => $detectedMime,
            'size_bytes' => $size,
        ];
    }

    /**
     * Prevents CSV formula injection when exporting reports opened in Excel/Sheets.
     */
    public static function sanitizeCsvCell(string $value): string
    {
        if ($value !== '' && in_array($value[0], ['=', '+', '-', '@', "\t", "\r"], true)) {
            return "'" . $value;
        }
        return $value;
    }

    /** @return array<string, list<string>> */
    public static function allowedChatAttachmentTypes(): array
    {
        return [
            'jpg' => ['image/jpeg'],
            'jpeg' => ['image/jpeg'],
            'png' => ['image/png'],
            'webp' => ['image/webp'],
            'gif' => ['image/gif'],
            'pdf' => ['application/pdf'],
            'txt' => ['text/plain'],
            'doc' => ['application/msword', 'application/octet-stream'],
            'docx' => ['application/vnd.openxmlformats-officedocument.wordprocessingml.document', 'application/zip'],
            'zip' => ['application/zip', 'application/x-zip-compressed'],
        ];
    }

    /** @return array<string, list<string>> */
    public static function allowedImageTypes(): array
    {
        return [
            'jpg' => ['image/jpeg'],
            'jpeg' => ['image/jpeg'],
            'png' => ['image/png'],
            'webp' => ['image/webp'],
        ];
    }
}
