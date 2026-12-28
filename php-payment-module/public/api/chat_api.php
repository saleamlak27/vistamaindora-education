<?php
declare(strict_types=1);

require_once __DIR__ . '/../../src/Database.php';
require_once __DIR__ . '/../../src/Security.php';
require_once __DIR__ . '/../../src/ChatService.php';

$user = Security::requireAuth();
$pdo = Database::connection();
$chat = new ChatService($pdo);
$chat->heartbeat((int) $user['id']);

$action = (string) ($_GET['action'] ?? $_POST['action'] ?? '');

try {
    if ($action === 'list_conversations') {
        $search = (string) ($_GET['q'] ?? '');
        Security::jsonResponse([
            'ok' => true,
            'conversations' => $chat->listConversations((int) $user['id'], $search),
            'counts' => $chat->getUnreadCounts((int) $user['id']),
        ]);
    }

    if ($action === 'list_messages') {
        $convId = (int) ($_GET['conversation_id'] ?? 0);
        $afterId = (int) ($_GET['after_id'] ?? 0);
        $beforeId = (int) ($_GET['before_id'] ?? 0);
        $messages = $chat->listMessages($convId, (int) $user['id'], $afterId, $beforeId, 40);
        Security::jsonResponse(['ok' => true, 'messages' => $messages]);
    }

    if ($action === 'list_users') {
        $search = (string) ($_GET['q'] ?? '');
        Security::jsonResponse([
            'ok' => true,
            'users' => $chat->listDirectoryUsers((int) $user['id'], $search),
        ]);
    }

    if ($action === 'search_messages') {
        $q = (string) ($_GET['q'] ?? '');
        Security::jsonResponse([
            'ok' => true,
            'results' => $chat->searchMessages((int) $user['id'], $q),
        ]);
    }

    if ($action === 'unread_counts') {
        Security::jsonResponse(['ok' => true, 'counts' => $chat->getUnreadCounts((int) $user['id'])]);
    }

    if ($_SERVER['REQUEST_METHOD'] !== 'POST') {
        Security::jsonError('POST method required.', 405);
    }
    Security::verifyCsrfFromRequest();

    if ($action === 'start_conversation') {
        $raw = file_get_contents('php://input');
        $body = is_string($raw) ? (json_decode($raw, true) ?: $_POST) : $_POST;
        $peerId = (int) ($body['peer_id'] ?? 0);
        $topic = (string) ($body['topic'] ?? 'Direct Message');
        $convId = $chat->startDirectConversation((int) $user['id'], $peerId, $topic);
        Security::jsonResponse(['ok' => true, 'conversation_id' => $convId]);
    }

    if ($action === 'send_message') {
        if (!Security::enforceRateLimit($pdo, 'chat_send_' . $user['id'], 30, 60)) {
            Security::jsonError('You are sending messages too quickly. Please pause a moment.', 429);
        }
        $convId = (int) ($_POST['conversation_id'] ?? 0);
        $text = (string) ($_POST['body'] ?? '');
        $file = isset($_FILES['attachment']) && is_array($_FILES['attachment']) ? $_FILES['attachment'] : null;
        $msg = $chat->sendMessage($convId, $user, $text, $file);
        Security::jsonResponse(['ok' => true, 'message' => $msg]);
    }

    if ($action === 'mark_read') {
        $raw = file_get_contents('php://input');
        $body = is_string($raw) ? (json_decode($raw, true) ?: $_POST) : $_POST;
        $convId = (int) ($body['conversation_id'] ?? 0);
        $chat->markConversationRead($convId, (int) $user['id']);
        Security::jsonResponse(['ok' => true]);
    }

    Security::jsonError('Unknown chat action.', 400);
} catch (Throwable $e) {
    $code = str_contains(strtolower($e->getMessage()), 'access denied') ? 403 : 400;
    Security::jsonError($e->getMessage(), $code);
}
