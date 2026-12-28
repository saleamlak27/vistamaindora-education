<?php
declare(strict_types=1);

require_once __DIR__ . '/../../src/Database.php';
require_once __DIR__ . '/../../src/Security.php';
require_once __DIR__ . '/../../src/ExamService.php';

$user = Security::requireAuth();
$pdo = Database::connection();
$examSvc = new ExamService($pdo);

$action = (string) ($_GET['action'] ?? $_POST['action'] ?? '');
$raw = file_get_contents('php://input');
$jsonBody = (is_string($raw) && $raw !== '') ? (json_decode($raw, true) ?: []) : [];
if ($action === '' && isset($jsonBody['action'])) {
    $action = (string) $jsonBody['action'];
}

try {
    if ($action === 'time_remaining') {
        $attemptId = (int) ($_GET['attempt_id'] ?? $jsonBody['attempt_id'] ?? 0);
        $attempt = $examSvc->getAttemptOwnedByStudent($attemptId, (int) $user['id']);
        $seconds = max(0, (int) $attempt['seconds_left']);
        if ($seconds <= 0 && (string) $attempt['status'] === 'in_progress') {
            $examSvc->finalizeAttempt($attemptId, true);
            Security::jsonResponse(['ok' => true, 'seconds_left' => 0, 'status' => 'auto_submitted']);
        }
        Security::jsonResponse(['ok' => true, 'seconds_left' => $seconds, 'status' => (string) $attempt['status']]);
    }

    if ($_SERVER['REQUEST_METHOD'] !== 'POST') {
        Security::jsonError('POST method required.', 405);
    }
    Security::verifyCsrfFromRequest();

    if (!Security::enforceRateLimit($pdo, 'exam_api_' . $user['id'], 120, 60)) {
        Security::jsonError('Too many save requests. Slow down slightly.', 429);
    }

    if ($action === 'save_answer') {
        $attemptId = (int) ($jsonBody['attempt_id'] ?? $_POST['attempt_id'] ?? 0);
        $questionId = (int) ($jsonBody['question_id'] ?? $_POST['question_id'] ?? 0);
        $answer = $jsonBody['answer'] ?? null;
        $marked = !empty($jsonBody['marked_for_review']);
        $examSvc->saveAnswer($attemptId, (int) $user['id'], $questionId, $answer, $marked);
        $attempt = $examSvc->getAttemptOwnedByStudent($attemptId, (int) $user['id']);
        Security::jsonResponse(['ok' => true, 'saved' => true, 'seconds_left' => max(0, (int) $attempt['seconds_left'])]);
    }

    if ($action === 'sync_answers') {
        $attemptId = (int) ($jsonBody['attempt_id'] ?? 0);
        $items = $jsonBody['items'] ?? [];
        if (!is_array($items)) {
            Security::jsonError('Invalid sync payload.', 400);
        }
        $synced = 0;
        foreach ($items as $item) {
            if (!is_array($item) || empty($item['question_id'])) {
                continue;
            }
            $examSvc->saveAnswer(
                $attemptId,
                (int) $user['id'],
                (int) $item['question_id'],
                $item['answer'] ?? null,
                !empty($item['marked_for_review'])
            );
            $synced++;
        }
        $attempt = $examSvc->getAttemptOwnedByStudent($attemptId, (int) $user['id']);
        Security::jsonResponse(['ok' => true, 'synced' => $synced, 'seconds_left' => max(0, (int) $attempt['seconds_left'])]);
    }

    if ($action === 'submit_attempt') {
        $attemptId = (int) ($jsonBody['attempt_id'] ?? $_POST['attempt_id'] ?? 0);
        // Save any final buffered items before finalizing
        if (isset($jsonBody['items']) && is_array($jsonBody['items'])) {
            foreach ($jsonBody['items'] as $item) {
                if (!is_array($item) || empty($item['question_id'])) {
                    continue;
                }
                try {
                    $examSvc->saveAnswer(
                        $attemptId,
                        (int) $user['id'],
                        (int) $item['question_id'],
                        $item['answer'] ?? null,
                        !empty($item['marked_for_review'])
                    );
                } catch (Throwable) {
                    // Proceed to finalize if already expired
                }
            }
        }
        $attempt = $examSvc->getAttemptOwnedByStudent($attemptId, (int) $user['id']);
        $auto = (int) $attempt['seconds_left'] <= 0;
        $examSvc->finalizeAttempt($attemptId, $auto);
        Security::jsonResponse(['ok' => true, 'redirect' => '/exam_result.php?attempt_id=' . $attemptId]);
    }

    Security::jsonError('Unknown action.', 400);
} catch (Throwable $e) {
    Security::jsonError($e->getMessage(), 400);
}
