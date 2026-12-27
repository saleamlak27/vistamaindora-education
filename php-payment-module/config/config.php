<?php
declare(strict_types=1);

/**
 * Loads server-side environment variables from config/.env without external dependencies.
 * Secrets stay strictly on the PHP backend and are never echoed to frontend JavaScript.
 */
final class Config
{
    private static bool $loaded = false;
    /** @var array<string, string> */
    private static array $values = [];

    public static function load(?string $envPath = null): void
    {
        if (self::$loaded) {
            return;
        }
        $path = $envPath ?? __DIR__ . '/.env';
        if (is_file($path) && is_readable($path)) {
            $lines = file($path, FILE_IGNORE_NEW_LINES | FILE_SKIP_EMPTY_LINES);
            if ($lines !== false) {
                foreach ($lines as $line) {
                    $trimmed = trim($line);
                    if ($trimmed === '' || str_starts_with($trimmed, '#')) {
                        continue;
                    }
                    $eqPos = strpos($trimmed, '=');
                    if ($eqPos === false) {
                        continue;
                    }
                    $key = trim(substr($trimmed, 0, $eqPos));
                    $val = trim(substr($trimmed, $eqPos + 1));
                    if (
                        strlen($val) >= 2 &&
                        (($val[0] === '"' && $val[strlen($val) - 1] === '"') ||
                         ($val[0] === "'" && $val[strlen($val) - 1] === "'"))
                    ) {
                        $val = substr($val, 1, -1);
                    }
                    if ($key !== '') {
                        self::$values[$key] = $val;
                    }
                }
            }
        }
        self::$loaded = true;
    }

    public static function get(string $key, string $default = ''): string
    {
        self::load();
        $env = getenv($key);
        if ($env !== false && $env !== '') {
            return (string) $env;
        }
        return self::$values[$key] ?? $default;
    }

    public static function has(string $key): bool
    {
        return trim(self::get($key)) !== '';
    }
}
