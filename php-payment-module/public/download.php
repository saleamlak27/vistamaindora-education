<?php
declare(strict_types=1);

require_once __DIR__ . '/../src/Database.php';
require_once __DIR__ . '/../src/Security.php';
require_once __DIR__ . '/../src/ChatService.php';
require_once __DIR__ . '/../src/ExamService.php';

$user = Security::requireAuth();
$pdo = Database::connection();
$type = (string) ($_GET['type'] ?? '');
$id = (int) ($_GET['id'] ?? 0);

if ($id <= 0 || !in_array($type, ['chat', 'question_image'], true)) {
    http_response_code(400);
    exit('Invalid download request.');
}

$storageRoot = realpath(__DIR__ . '/../storage');
if ($storageRoot === false) {
    http_response_code(404);
    exit('Storage unavailable.');
}

$relPath = '';
$downloadName = 'file';
$mime = 'application/octet-stream';
$inline = false;

if ($type === 'chat') {
    $stmt = $pdo->prepare(
        'SELECT ma.*, m.conversation_id
         FROM message_attachments ma
         JOIN messages m ON m.id = ma.message_id
         WHERE ma.id = ? LIMIT 1'
    );
    $stmt->execute([$id]);
    $att = $stmt->fetch();
    if (!$att) {
        http_response_code(404);
        exit('Attachment not found.');
    }
    (new ChatService($pdo))->assertParticipant((int) $att['conversation_id'], (int) $user['id'], true, $user);
    $relPath = (string) $att['storage_path'];
    $downloadName = (string) $att['file_name'];
    $mime = (string) $att['mime_type'];
    $inline = str_starts_with($mime, 'image/');
} elseif ($type === 'question_image') {
    $stmt = $pdo->prepare('SELECT id, exam_id, image_path FROM exam_questions WHERE id = ? LIMIT 1');
    $stmt->execute([$id]);
    $q = $stmt->fetch();
    if (!$q || empty($q['image_path'])) {
        http_response_code(404);
        exit('Image not found.');
    }
    if (!Security::isAdmin($user) && !Security::isInstructor($user)) {
        $examSvc = new ExamService($pdo);
        $exam = $examSvc->getExamById((int) $q['exam_id']);
        if (!$exam || !$examSvc->canStudentAccessExam((int) $user['id'], $exam)) {
            http_response_code(403);
            exit('Access denied.');
        }
    }
    $relPath = (string) $q['image_path'];
    $downloadName = basename($relPath);
    $ext = strtolower(pathinfo($relPath, PATHINFO_EXTENSION));
    $mime = match ($ext) {
        'png' => 'image/png',
        'webp' => 'image/webp',
        default => 'image/jpeg',
    };
    $inline = true;
}

$fullPath = realpath($storageRoot . DIRECTORY_SEPARATOR . ltrim($relPath, '/\\'));
if ($fullPath === false || !str_starts_with($fullPath, $storageRoot . DIRECTORY_SEPARATOR) || !is_file($fullPath)) {
    http_response_code(404);
    exit('File not found.');
}

Security::sendSecurityHeaders();
header('Content-Type: ' . $mime);
header('Content-Length: ' . (string) filesize($fullPath));
$disposition = $inline ? 'inline' : 'attachment';
$safeName = preg_replace('/[^a-zA-Z0-9._-]/', '_', $downloadName) ?: 'download';
header("Content-Disposition: {$disposition}; filename=\"{$safeName}\"");
header('Cache-Control: private, max-age=300');
readfile($fullPath);
exit;
