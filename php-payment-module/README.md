# VistaMindora Education — PHP 8.2+ / MySQL LMS, Examination, Chat, Payments & Telegram

Standalone Apache / XAMPP / production PHP 8.2+ website module kept cleanly separate from the Android Gradle build (`app/`).

Brand: **VistaMindora Education** — *Learn. Discover. Inspire.*

## Official Telegram Links
- **Official Telegram Contact**: https://t.me/VistaMindora (`@VistaMindora`)
- **Official Telegram Education Community**: https://t.me/VistaMindoraEducation (`@VistaMindoraEducation`)

## Database Setup Order (MySQL 8+ / MariaDB 10.6+)
Run these additive migrations in order so all existing users, courses, enrollments, and payment records are preserved:
1. `sql/schema.sql` — Core tables (`users`, `courses`, `payment_providers`, `payment_transactions`, `enrollments`, `payment_audit_logs`, `webhook_events`)
2. `sql/communication_schema.sql` — 6-role RBAC + `conversations`, `conversation_participants`, `messages`, `message_attachments`, `course_discussions`, `discussion_replies`, `notifications`, `social_media_links`, `message_reports`
3. `sql/exams_and_telegram_schema.sql` — Examination tables (`question_categories`, `exams`, `exam_assignments`, `exam_questions`, `exam_options`, `exam_attempts`, `exam_answers`, `exam_results`), `message_reads`, `community_settings`, `telegram_integrations`, `telegram_user_links`, `rate_limits`, `contact_messages`

## Environment Setup
1. Copy `config/.env.example` to `config/.env` (keep outside web root or protected by Apache `.htaccess`).
2. Configure `DB_*`, `APP_URL`, `APP_SECRET`.
3. Optional integrations (never exposed to browser JS):
   - **Google OAuth 2.0**: `GOOGLE_CLIENT_ID`, `GOOGLE_CLIENT_SECRET`, `GOOGLE_REDIRECT_URI`
   - **Telegram Bot API**: `TELEGRAM_BOT_TOKEN`, `TELEGRAM_WEBHOOK_SECRET`, `TELEGRAM_BOT_USERNAME` (webhook endpoint: `public/webhook_telegram.php`). Direct `t.me` links work independently without a bot.
   - **Grey Business API**: `GREY_ENV`, `GREY_PUBLIC_KEY`, `GREY_SECRET_KEY`, `GREY_WEBHOOK_SECRET` (webhook endpoint: `public/webhook_grey.php`)
4. Point Apache `DocumentRoot` to `php-payment-module/public/`. Ensure `storage/` is writable by PHP and NOT web-accessible (`storage/.htaccess` blocks direct access; files are served via authenticated `public/download.php`).

## Key Modules & Routes
- **Public & Learning**: `/index.php`, `/courses.php`, `/my_learning.php`, `/about.php`, `/contact.php`, `/community` (`community.php`), `/notifications.php`, `/login.php`, `/register.php`, `/logout.php`, `/google_callback.php`
- **Online Examinations**: `/exams.php` (`/examinations`), `/take_exam.php`, `/exam_result.php`, `/api/exam_api.php`
- **VistaMindora Chat**: `/chat.php` (`/chat`), `/api/chat_api.php`, `/download.php`
- **Payments (Preserved)**: `/checkout.php`, `/transactions.php`, `/webhook_grey.php`
- **Instructor Portal**: `/instructor/dashboard.php`, `/instructor/exams.php` (strictly scoped to assigned courses)
- **Admin Dashboard**: `/admin/dashboard.php`, `/admin/exams.php`, `/admin/chat.php`, `/admin/community.php`, `/admin/payments.php`, `/admin/providers.php`

## Security Safeguards
- Prepared PDO SQL statements (`ATTR_EMULATE_PREPARES => false`)
- Server-side CSRF verification (`hash_equals`) on POST & API mutations
- 6-role RBAC + strict exam ownership & chat participant isolation
- Server-controlled exam deadline (`expires_at`) and backend-only automatic/manual grading
- Validated uploads (extension + real MIME `finfo` + size cap + randomized filenames outside public web root)
- Safe URL sanitization (blocks `javascript:` / `data:`) and XSS-escaped output (`Security::e`)
- CSV formula-injection neutralization on report exports
- DB-backed rate limiting on login, registration, contact, exam API, and chat sends
- Telegram Bot webhook verification via `X-Telegram-Bot-Api-Secret-Token`
- Google OAuth 2.0 state nonce validation + verified email check for `SUPER_ADMIN_EMAIL`
