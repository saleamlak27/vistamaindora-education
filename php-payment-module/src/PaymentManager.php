<?php
declare(strict_types=1);

require_once __DIR__ . '/Database.php';
require_once __DIR__ . '/Security.php';
require_once __DIR__ . '/PaymentGatewayInterface.php';
require_once __DIR__ . '/Providers/GreyProvider.php';
require_once __DIR__ . '/Providers/TelebirrProvider.php';
require_once __DIR__ . '/Providers/CbeBirrProvider.php';
require_once __DIR__ . '/Providers/ManualBankProvider.php';

/**
 * Centralized payment manager handling unique references, duplicate enrollment protection,
 * server-side price lookup, 6-status transitions, atomic course unlocking, and audit trails.
 */
final class PaymentManager
{
    public const STATUSES = ['Pending', 'Processing', 'Paid', 'Failed', 'Rejected', 'Refunded'];

    private PDO $pdo;
    /** @var array<string,PaymentGatewayInterface> */
    private array $providers = [];

    public function __construct(?PDO $pdo = null)
    {
        $this->pdo = $pdo ?? Database::connection();
        $this->registerProvider(new GreyProvider());
        $this->registerProvider(new TelebirrProvider());
        $this->registerProvider(new CbeBirrProvider());
        $this->registerProvider(new ManualBankProvider());
    }

    public function registerProvider(PaymentGatewayInterface $provider): void
    {
        $this->providers[$provider->getCode()] = $provider;
    }

    public function getProvider(string $code): ?PaymentGatewayInterface
    {
        return $this->providers[$code] ?? null;
    }

    /** @return array<int,array<string,mixed>> */
    public function getEnabledProviders(): array
    {
        $stmt = $this->pdo->query(
            'SELECT code, display_name, mode, currency, enabled, instructions, account_details, supports_webhook, updated_at
             FROM payment_providers WHERE enabled = 1 ORDER BY FIELD(code, "GREY_USA", "TELEBIRR", "CBE_BIRR", "MANUAL_BANK")'
        );
        return $stmt->fetchAll();
    }

    /** @return array<int,array<string,mixed>> */
    public function getAllProviders(): array
    {
        $stmt = $this->pdo->query(
            'SELECT code, display_name, mode, currency, enabled, instructions, account_details, supports_webhook, updated_at
             FROM payment_providers ORDER BY FIELD(code, "GREY_USA", "TELEBIRR", "CBE_BIRR", "MANUAL_BANK")'
        );
        return $stmt->fetchAll();
    }

    public function generateUniqueReference(string $providerCode): string
    {
        $prefix = match ($providerCode) {
            'GREY_USA' => 'GREY',
            'TELEBIRR' => 'TBR',
            'CBE_BIRR' => 'CBE',
            default => 'BANK',
        };
        return sprintf('VM-%s-%s-%s', $prefix, date('Ymd'), strtoupper(bin2hex(random_bytes(4))));
    }

    /**
     * Creates a Pending transaction using strictly server-side course pricing (never trusts client amounts).
     * Blocks duplicate active enrollments and duplicate Pending/Processing orders for the same course.
     *
     * @return array<string,mixed>
     */
    public function createTransaction(
        int $studentId,
        string $studentEmail,
        int $courseId,
        string $providerCode,
        string $studentReceiptRef = ''
    ): array {
        $provider = $this->getProvider($providerCode);
        if ($provider === null) {
            throw new InvalidArgumentException('Unsupported payment provider.');
        }

        // Verify provider enabled in DB
        $pStmt = $this->pdo->prepare('SELECT * FROM payment_providers WHERE code = ? AND enabled = 1 LIMIT 1');
        $pStmt->execute([$providerCode]);
        $providerConfig = $pStmt->fetch();
        if (!$providerConfig) {
            throw new RuntimeException('Selected payment provider is currently disabled.');
        }

        // Fetch authoritative course price from MySQL
        $cStmt = $this->pdo->prepare('SELECT id, title, price_usd, price_etb FROM courses WHERE id = ? AND published = 1 LIMIT 1');
        $cStmt->execute([$courseId]);
        $course = $cStmt->fetch();
        if (!$course) {
            throw new RuntimeException('Course not found or not published.');
        }

        // Prevent duplicate active enrollment
        $eStmt = $this->pdo->prepare('SELECT id FROM enrollments WHERE user_id = ? AND course_id = ? AND access_status = "active" LIMIT 1');
        $eStmt->execute([$studentId, $courseId]);
        if ($eStmt->fetch()) {
            throw new RuntimeException('You are already enrolled in this course.');
        }

        // Prevent duplicate Pending/Processing/Paid transactions for the same course
        $dStmt = $this->pdo->prepare(
            'SELECT reference, status FROM payment_transactions
             WHERE student_id = ? AND course_id = ? AND status IN ("Pending", "Processing", "Paid")
             LIMIT 1'
        );
        $dStmt->execute([$studentId, $courseId]);
        $existing = $dStmt->fetch();
        if ($existing) {
            throw new RuntimeException(
                sprintf('An active order (%s - %s) already exists for this course.', $existing['reference'], $existing['status'])
            );
        }

        $currency = $provider->getCurrency();
        $amount = $currency === 'ETB' ? (float) $course['price_etb'] : (float) $course['price_usd'];
        $cleanReceipt = substr(trim($studentReceiptRef), 0, 120);
        $reference = $this->generateUniqueReference($providerCode);

        $this->pdo->beginTransaction();
        try {
            $insert = $this->pdo->prepare(
                'INSERT INTO payment_transactions
                 (reference, provider_code, student_id, course_id, amount, currency, student_receipt_ref, status)
                 VALUES (?, ?, ?, ?, ?, ?, ?, "Pending")'
            );
            $insert->execute([
                $reference,
                $providerCode,
                $studentId,
                $courseId,
                $amount,
                $currency,
                $cleanReceipt !== '' ? $cleanReceipt : null,
            ]);
            $txId = (int) $this->pdo->lastInsertId();

            $this->writeAuditLog(
                $txId,
                $studentId,
                $studentEmail,
                null,
                'Pending',
                $cleanReceipt !== ''
                    ? 'Manual transfer submitted with receipt ref: ' . $cleanReceipt
                    : 'Payment order initialized'
            );

            $this->pdo->commit();
        } catch (Throwable $e) {
            $this->pdo->rollBack();
            throw $e;
        }

        $txStmt = $this->pdo->prepare('SELECT * FROM payment_transactions WHERE id = ? LIMIT 1');
        $txStmt->execute([$txId]);
        $transaction = $txStmt->fetch() ?: [];
        $instructions = $provider->initiatePayment($transaction, $providerConfig);

        return ['transaction' => $transaction, 'instructions' => $instructions];
    }

    /**
     * Atomically transitions a transaction status, updates course enrollment ONLY when Paid
     * (and revokes when Refunded), and appends an immutable audit log entry.
     */
    public function transitionStatus(
        int $transactionId,
        string $newStatus,
        ?int $actorId,
        string $actorLabel,
        string $note = '',
        ?string $providerTxId = null
    ): void {
        if (!in_array($newStatus, self::STATUSES, true)) {
            throw new InvalidArgumentException('Invalid payment status.');
        }

        $this->pdo->beginTransaction();
        try {
            $stmt = $this->pdo->prepare('SELECT * FROM payment_transactions WHERE id = ? FOR UPDATE');
            $stmt->execute([$transactionId]);
            $tx = $stmt->fetch();
            if (!$tx) {
                throw new RuntimeException('Transaction not found.');
            }

            $prevStatus = (string) $tx['status'];
            if ($prevStatus === $newStatus && $note === '') {
                $this->pdo->commit();
                return;
            }

            $cleanNote = substr(trim($note), 0, 500);
            $verifiedBy = in_array($newStatus, ['Paid', 'Rejected', 'Refunded'], true) ? $actorId : $tx['verified_by'];
            $verifiedAt = $newStatus === 'Paid' ? date('Y-m-d H:i:s') : $tx['verified_at'];

            $upd = $this->pdo->prepare(
                'UPDATE payment_transactions
                 SET status = ?, admin_note = ?, provider_tx_id = COALESCE(?, provider_tx_id),
                     verified_by = ?, verified_at = ?
                 WHERE id = ?'
            );
            $upd->execute([
                $newStatus,
                $cleanNote !== '' ? $cleanNote : $tx['admin_note'],
                $providerTxId,
                $verifiedBy,
                $verifiedAt,
                $transactionId,
            ]);

            if ($newStatus === 'Paid') {
                // Prevent duplicate enrollment using UNIQUE(user_id, course_id)
                $enr = $this->pdo->prepare(
                    'INSERT INTO enrollments (user_id, course_id, transaction_id, access_status)
                     VALUES (?, ?, ?, "active")
                     ON DUPLICATE KEY UPDATE transaction_id = VALUES(transaction_id), access_status = "active"'
                );
                $enr->execute([(int) $tx['student_id'], (int) $tx['course_id'], $transactionId]);
            } elseif ($newStatus === 'Refunded') {
                $rev = $this->pdo->prepare(
                    'UPDATE enrollments SET access_status = "revoked"
                     WHERE user_id = ? AND course_id = ? AND transaction_id = ?'
                );
                $rev->execute([(int) $tx['student_id'], (int) $tx['course_id'], $transactionId]);
            }

            $this->writeAuditLog($transactionId, $actorId, $actorLabel, $prevStatus, $newStatus, $cleanNote);
            $this->pdo->commit();
        } catch (Throwable $e) {
            $this->pdo->rollBack();
            throw $e;
        }
    }

    /** @return array<int,array<string,mixed>> */
    public function getStudentTransactions(int $studentId): array
    {
        $stmt = $this->pdo->prepare(
            'SELECT t.*, c.title AS course_title, p.display_name AS provider_name
             FROM payment_transactions t
             INNER JOIN courses c ON c.id = t.course_id
             INNER JOIN payment_providers p ON p.code = t.provider_code
             WHERE t.student_id = ?
             ORDER BY t.payment_date DESC'
        );
        $stmt->execute([$studentId]);
        return $stmt->fetchAll();
    }

    /** @return array<int,array<string,mixed>> */
    public function getAdminTransactions(?string $status = null, ?string $providerCode = null): array
    {
        $clauses = [];
        $params = [];
        if ($status !== null && in_array($status, self::STATUSES, true)) {
            $clauses[] = 't.status = ?';
            $params[] = $status;
        }
        if ($providerCode !== null && $providerCode !== '' && $providerCode !== 'ALL') {
            $clauses[] = 't.provider_code = ?';
            $params[] = $providerCode;
        }

        $where = count($clauses) > 0 ? 'WHERE ' . implode(' AND ', $clauses) : '';
        $sql = "SELECT t.*, c.title AS course_title, u.email AS student_email, p.display_name AS provider_name
                FROM payment_transactions t
                INNER JOIN courses c ON c.id = t.course_id
                INNER JOIN users u ON u.id = t.student_id
                INNER JOIN payment_providers p ON p.code = t.provider_code
                {$where}
                ORDER BY t.payment_date DESC";

        $stmt = $this->pdo->prepare($sql);
        $stmt->execute($params);
        return $stmt->fetchAll();
    }

    /** @return array<int,array<string,mixed>> */
    public function getAuditLogs(int $transactionId): array
    {
        $stmt = $this->pdo->prepare(
            'SELECT * FROM payment_audit_logs WHERE transaction_id = ? ORDER BY created_at DESC'
        );
        $stmt->execute([$transactionId]);
        return $stmt->fetchAll();
    }

    private function writeAuditLog(
        int $txId,
        ?int $actorId,
        string $actorLabel,
        ?string $previousStatus,
        string $newStatus,
        string $note
    ): void {
        $stmt = $this->pdo->prepare(
            'INSERT INTO payment_audit_logs
             (transaction_id, actor_id, actor_label, previous_status, new_status, note, ip_address)
             VALUES (?, ?, ?, ?, ?, ?, ?)'
        );
        $stmt->execute([
            $txId,
            $actorId,
            substr($actorLabel, 0, 120),
            $previousStatus,
            $newStatus,
            substr($note, 0, 500),
            Security::clientIp(),
        ]);
    }
}
