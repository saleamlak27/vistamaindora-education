<?php
declare(strict_types=1);

require_once __DIR__ . '/../config/config.php';
require_once __DIR__ . '/Security.php';

/**
 * VistaMindora Chat — MySQL-backed internal messaging & notification service.
 * Enforces strict participant-only access, attachment validation, read receipts, and unread counters.
 */
final class ChatService
{
    public function __construct(private PDO $pdo) {}

    public function heartbeat(int $userId): void
    {
        $this->pdo->prepare('UPDATE users SET online_at = NOW(), last_seen_at = NOW() WHERE id = ?')->execute([$userId]);
    }

    /** @return array<int, array<string, mixed>> */
    public function listConversations(int $userId, string $search = ''): array
    {
        $sql = "SELECT c.id, c.topic, c.last_message_at, c.created_at, cp.unread_count,
                       (SELECT m.body FROM messages m WHERE m.conversation_id = c.id ORDER BY m.id DESC LIMIT 1) AS last_message,
                       (SELECT m.created_at FROM messages m WHERE m.conversation_id = c.id ORDER BY m.id DESC LIMIT 1) AS last_msg_time,
                       (SELECT m.sender_id FROM messages m WHERE m.conversation_id = c.id ORDER BY m.id DESC LIMIT 1) AS last_sender_id,
                       u.id AS peer_id, u.full_name AS peer_name, u.role AS peer_role, u.avatar_url AS peer_avatar,
                       (CASE WHEN u.online_at IS NOT NULL AND TIMESTAMPDIFF(SECOND, u.online_at, NOW()) < 120 THEN 1 ELSE 0 END) AS peer_online
                FROM conversation_participants cp
                JOIN conversations c ON c.id = cp.conversation_id
                LEFT JOIN conversation_participants cp_peer
                  ON cp_peer.conversation_id = c.id AND cp_peer.user_id <> cp.user_id
                LEFT JOIN users u ON u.id = cp_peer.user_id
                WHERE cp.user_id = ?";
        $params = [$userId];
        if (trim($search) !== '') {
            $sql .= ' AND (c.topic LIKE ? OR u.full_name LIKE ? OR EXISTS (SELECT 1 FROM messages ms WHERE ms.conversation_id = c.id AND ms.body LIKE ?))';
            $like = '%' . trim($search) . '%';
            $params[] = $like;
            $params[] = $like;
            $params[] = $like;
        }
        $sql .= ' ORDER BY COALESCE(c.last_message_at, c.created_at) DESC';
        $stmt = $this->pdo->prepare($sql);
        $stmt->execute($params);
        return $stmt->fetchAll();
    }

    /**
     * Searches message content strictly inside conversations the user participates in.
     * @return array<int, array<string, mixed>>
     */
    public function searchMessages(int $userId, string $query, int $limit = 30): array
    {
        $trimmed = trim($query);
        if (strlen($trimmed) < 2) {
            return [];
        }
        $limit = max(1, min(50, $limit));
        $like = '%' . $trimmed . '%';
        $stmt = $this->pdo->prepare(
            "SELECT m.id, m.conversation_id, m.body, m.created_at,
                    u.full_name AS sender_name, c.topic
             FROM messages m
             JOIN conversation_participants cp ON cp.conversation_id = m.conversation_id AND cp.user_id = ?
             JOIN conversations c ON c.id = m.conversation_id
             JOIN users u ON u.id = m.sender_id
             WHERE m.body LIKE ?
             ORDER BY m.id DESC
             LIMIT {$limit}"
        );
        $stmt->execute([$userId, $like]);
        return $stmt->fetchAll();
    }

    /**
     * Finds or creates a private 1:1 conversation between two users.
     */
    public function startDirectConversation(int $actorId, int $peerId, string $topic = 'Direct Message'): int
    {
        if ($peerId <= 0 || $peerId === $actorId) {
            throw new RuntimeException('Please select a valid recipient.');
        }
        $pCheck = $this->pdo->prepare('SELECT id, blocked FROM users WHERE id = ? LIMIT 1');
        $pCheck->execute([$peerId]);
        $peer = $pCheck->fetch();
        if (!$peer || (int) ($peer['blocked'] ?? 0) === 1) {
            throw new RuntimeException('Recipient is unavailable.');
        }

        // Reuse existing 1:1 conversation if found
        $find = $this->pdo->prepare(
            'SELECT cp1.conversation_id
             FROM conversation_participants cp1
             JOIN conversation_participants cp2 ON cp1.conversation_id = cp2.conversation_id
             WHERE cp1.user_id = ? AND cp2.user_id = ?
               AND (SELECT COUNT(*) FROM conversation_participants cp3 WHERE cp3.conversation_id = cp1.conversation_id) = 2
             LIMIT 1'
        );
        $find->execute([$actorId, $peerId]);
        $existingId = $find->fetchColumn();
        if ($existingId !== false) {
            return (int) $existingId;
        }

        $this->pdo->beginTransaction();
        try {
            $ins = $this->pdo->prepare('INSERT INTO conversations (topic, created_by, last_message_at) VALUES (?, ?, NOW())');
            $ins->execute([substr(trim($topic) ?: 'Direct Message', 0, 120), $actorId]);
            $convId = (int) $this->pdo->lastInsertId();

            $cp = $this->pdo->prepare('INSERT INTO conversation_participants (conversation_id, user_id, unread_count) VALUES (?, ?, 0)');
            $cp->execute([$convId, $actorId]);
            $cp->execute([$convId, $peerId]);
            $this->pdo->commit();
            return $convId;
        } catch (Throwable $e) {
            $this->pdo->rollBack();
            throw $e;
        }
    }

    public function assertParticipant(int $conversationId, int $userId, bool $allowAdminRead = false, ?array $user = null): void
    {
        $stmt = $this->pdo->prepare('SELECT 1 FROM conversation_participants WHERE conversation_id = ? AND user_id = ? LIMIT 1');
        $stmt->execute([$conversationId, $userId]);
        if ($stmt->fetchColumn()) {
            return;
        }
        if ($allowAdminRead && $user !== null && Security::isAdmin($user)) {
            return;
        }
        throw new RuntimeException('Access denied: you are not a participant in this conversation.');
    }

    /**
     * Fetches messages with incremental polling (afterId) or history pagination (beforeId).
     *
     * @return array<int, array<string, mixed>>
     */
    public function listMessages(int $conversationId, int $userId, int $afterId = 0, int $beforeId = 0, int $limit = 40): array
    {
        $this->assertParticipant($conversationId, $userId);
        $limit = max(1, min(100, $limit));

        $where = 'm.conversation_id = ?';
        $params = [$conversationId];
        $order = 'DESC';

        if ($afterId > 0) {
            $where .= ' AND m.id > ?';
            $params[] = $afterId;
            $order = 'ASC';
        } elseif ($beforeId > 0) {
            $where .= ' AND m.id < ?';
            $params[] = $beforeId;
            $order = 'DESC';
        }

        $sql = "SELECT m.id, m.conversation_id, m.sender_id, m.body, m.created_at,
                       u.full_name AS sender_name, u.role AS sender_role, u.avatar_url AS sender_avatar,
                       (SELECT COUNT(*) FROM message_reads mr WHERE mr.message_id = m.id AND mr.user_id <> m.sender_id) AS read_by_peer
                FROM messages m
                JOIN users u ON u.id = m.sender_id
                WHERE {$where}
                ORDER BY m.id {$order}
                LIMIT {$limit}";
        $stmt = $this->pdo->prepare($sql);
        $stmt->execute($params);
        $rows = $stmt->fetchAll();

        if ($order === 'DESC') {
            $rows = array_reverse($rows);
        }

        if (count($rows) > 0) {
            $msgIds = array_map(fn($r) => (int) $r['id'], $rows);
            $ph = implode(',', array_fill(0, count($msgIds), '?'));
            $attStmt = $this->pdo->prepare(
                "SELECT id, message_id, file_name, mime_type, size_bytes FROM message_attachments WHERE message_id IN ({$ph})"
            );
            $attStmt->execute($msgIds);
            $byMsg = [];
            foreach ($attStmt->fetchAll() as $a) {
                $byMsg[(int) $a['message_id']][] = $a;
            }
            foreach ($rows as &$r) {
                $r['attachments'] = $byMsg[(int) $r['id']] ?? [];
            }
        }
        return $rows;
    }

    /**
     * @param array<string, mixed>|null $uploadedFile $_FILES['attachment']
     * @return array<string, mixed>
     */
    public function sendMessage(int $conversationId, array $sender, string $body, ?array $uploadedFile = null): array
    {
        $senderId = (int) $sender['id'];
        $this->assertParticipant($conversationId, $senderId);

        $trimmed = trim($body);
        $hasFile = $uploadedFile !== null && isset($uploadedFile['error']) && (int) $uploadedFile['error'] === UPLOAD_ERR_OK;
        if ($trimmed === '' && !$hasFile) {
            throw new RuntimeException('Message cannot be empty.');
        }
        if (strlen($trimmed) > 4000) {
            throw new RuntimeException('Message is too long (max 4,000 characters).');
        }

        $attachmentMeta = null;
        if ($hasFile) {
            $attachmentMeta = Security::validateAndStoreUpload(
                $uploadedFile,
                'chat',
                Security::allowedChatAttachmentTypes()
            );
        }

        $this->pdo->beginTransaction();
        try {
            $ins = $this->pdo->prepare('INSERT INTO messages (conversation_id, sender_id, body, created_at) VALUES (?, ?, ?, NOW())');
            $ins->execute([$conversationId, $senderId, $trimmed !== '' ? $trimmed : ('Attachment: ' . ($attachmentMeta['file_name'] ?? 'file'))]);
            $messageId = (int) $this->pdo->lastInsertId();

            if ($attachmentMeta !== null) {
                $aIns = $this->pdo->prepare(
                    'INSERT INTO message_attachments (message_id, file_name, storage_path, mime_type, size_bytes)
                     VALUES (?, ?, ?, ?, ?)'
                );
                $aIns->execute([
                    $messageId,
                    $attachmentMeta['file_name'],
                    $attachmentMeta['storage_path'],
                    $attachmentMeta['mime_type'],
                    $attachmentMeta['size_bytes'],
                ]);
            }

            $this->pdo->prepare('UPDATE conversations SET last_message_at = NOW() WHERE id = ?')->execute([$conversationId]);
            $this->pdo->prepare(
                'UPDATE conversation_participants SET unread_count = unread_count + 1 WHERE conversation_id = ? AND user_id <> ?'
            )->execute([$conversationId, $senderId]);
            $this->pdo->prepare(
                'INSERT IGNORE INTO message_reads (message_id, user_id, read_at) VALUES (?, ?, NOW())'
            )->execute([$messageId, $senderId]);

            // Notify other participants
            $recStmt = $this->pdo->prepare(
                'SELECT u.id, u.email, u.full_name, u.email_notifications
                 FROM conversation_participants cp
                 JOIN users u ON u.id = cp.user_id
                 WHERE cp.conversation_id = ? AND cp.user_id <> ?'
            );
            $recStmt->execute([$conversationId, $senderId]);
            $recipients = $recStmt->fetchAll();

            $category = Security::isInstructor($sender) ? 'message' : (Security::isAdmin($sender) ? 'announcement' : 'message');
            $title = 'New message from ' . (string) $sender['full_name'];
            $preview = substr($trimmed !== '' ? $trimmed : 'Sent an attachment', 0, 140);
            $nIns = $this->pdo->prepare(
                'INSERT INTO notifications (user_id, category, title, message, target_id) VALUES (?, ?, ?, ?, ?)'
            );
            foreach ($recipients as $rec) {
                $nIns->execute([(int) $rec['id'], $category, $title, $preview, (string) $conversationId]);
            }

            $this->pdo->commit();

            // Optional email notification outside DB transaction
            foreach ($recipients as $rec) {
                if ((int) ($rec['email_notifications'] ?? 0) === 1) {
                    $this->sendEmailNotification((string) $rec['email'], $title, $preview);
                }
            }

            $rows = $this->listMessages($conversationId, $senderId, $messageId - 1, 0, 1);
            return $rows[0] ?? ['id' => $messageId, 'body' => $trimmed];
        } catch (Throwable $e) {
            $this->pdo->rollBack();
            throw $e;
        }
    }

    public function markConversationRead(int $conversationId, int $userId): void
    {
        $this->assertParticipant($conversationId, $userId);
        $this->pdo->prepare(
            'UPDATE conversation_participants SET unread_count = 0, last_read_at = NOW() WHERE conversation_id = ? AND user_id = ?'
        )->execute([$conversationId, $userId]);
        $this->pdo->prepare(
            'INSERT IGNORE INTO message_reads (message_id, user_id, read_at)
             SELECT m.id, ?, NOW() FROM messages m
             WHERE m.conversation_id = ? AND m.sender_id <> ?'
        )->execute([$userId, $conversationId, $userId]);
    }

    /** @return array{unread_messages:int,unread_notifications:int} */
    public function getUnreadCounts(int $userId): array
    {
        $m = $this->pdo->prepare('SELECT COALESCE(SUM(unread_count), 0) FROM conversation_participants WHERE user_id = ?');
        $m->execute([$userId]);
        $n = $this->pdo->prepare('SELECT COUNT(*) FROM notifications WHERE user_id = ? AND is_read = 0');
        $n->execute([$userId]);
        return [
            'unread_messages' => (int) $m->fetchColumn(),
            'unread_notifications' => (int) $n->fetchColumn(),
        ];
    }

    /** @return array<int, array<string, mixed>> */
    public function listDirectoryUsers(int $excludeUserId, string $search = ''): array
    {
        $sql = 'SELECT id, full_name, role, avatar_url,
                       (CASE WHEN online_at IS NOT NULL AND TIMESTAMPDIFF(SECOND, online_at, NOW()) < 120 THEN 1 ELSE 0 END) AS is_online
                FROM users WHERE id <> ? AND blocked = 0';
        $params = [$excludeUserId];
        if (trim($search) !== '') {
            $sql .= ' AND full_name LIKE ?';
            $params[] = '%' . trim($search) . '%';
        }
        $sql .= ' ORDER BY is_online DESC, role ASC, full_name ASC LIMIT 60';
        $stmt = $this->pdo->prepare($sql);
        $stmt->execute($params);
        return $stmt->fetchAll();
    }

    private function sendEmailNotification(string $toEmail, string $subject, string $body): void
    {
        $enabled = strtolower(Config::get('MAIL_ENABLED', 'false')) === 'true';
        if (!$enabled || !filter_var($toEmail, FILTER_VALIDATE_EMAIL)) {
            return;
        }
        $from = Config::get('MAIL_FROM', 'no-reply@vistamindora.example');
        $headers = "From: VistaMindora Education <{$from}>\r\nContent-Type: text/plain; charset=UTF-8\r\n";
        @mail($toEmail, '[VistaMindora] ' . $subject, $body, $headers);
    }
}
