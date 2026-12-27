# VistaMindora Education — Modular PHP 8.2 + MySQL Payment Gateway Module

Standalone, Apache/XAMPP-compatible payment management module kept completely separate from the Android Gradle build (`app/`).

## Official Grey Business API Notes
- Documentation: https://businessapi.grey.co/docs
- Production Base URL: `https://businessapi.grey.co`
- Sandbox Base URL: `https://businessapi-sandbox.grey.co`
- Authentication: `Authorization: Bearer gbsk_...` (from KYB-verified Grey Business account)
- **Important scope fact**: Grey does **not** expose a hosted student checkout redirect page for incoming course purchases. Incoming USD deposits (ACH / Wire) are matched by `client_reference` via:
  1. Signed `transaction.received` webhooks (`public/webhook_grey.php`), and/or
  2. Server-side lookup `GET /api/v1/transactions?client_reference=...` (`src/Providers/GreyProvider.php`).
- When automated API credentials are not configured, the module honestly falls back to **Manual Bank Transfer** (`Pending` until verified by an authorized administrator).

## Setup (XAMPP / Apache / Production PHP 8.2)
1. Import `sql/schema.sql` into MySQL 8+ or MariaDB 10.6+.
2. Copy `config/.env.example` to `config/.env` (keep outside web root or block via Apache `.htaccess`) and fill in database credentials and optional Grey Business API keys.
3. Point Apache's `DocumentRoot` (or vhost alias) to `php-payment-module/public/`.
4. Integrate your existing login session by populating `$_SESSION['user'] = ['id' => ..., 'email' => ..., 'full_name' => ..., 'role' => 'student'|'admin']`.
5. In the Grey Business Dashboard → Integrations → Webhook, configure `https://yourdomain/webhook_grey.php` with your `GREY_WEBHOOK_SECRET`.

## Security Checklist
- Prepared PDO SQL statements (`ATTR_EMULATE_PREPARES => false`)
- CSRF tokens verified with `hash_equals()` on every POST action
- Strict server-side course pricing lookup (never trusts client-submitted amounts)
- Webhook HMAC-SHA256 verification + `webhook_events` idempotency guard
- `UNIQUE(user_id, course_id)` prevents duplicate enrollments
- Course access unlocked **only** when transaction status becomes `Paid`
- Immutable `payment_audit_logs` records every status transition
