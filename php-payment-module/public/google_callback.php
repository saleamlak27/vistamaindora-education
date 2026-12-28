<?php
declare(strict_types=1);

require_once __DIR__ . '/../src/Database.php';
require_once __DIR__ . '/../src/Security.php';
require_once __DIR__ . '/../src/GoogleOAuth.php';

$code = (string) ($_GET['code'] ?? '');
$state = (string) ($_GET['state'] ?? '');

if ($code === '' || $state === '') {
    http_response_code(400);
    exit('Missing Google OAuth response parameters.');
}

try {
    $profile = GoogleOAuth::handleCallback($code, $state);
    $user = GoogleOAuth::upsertGoogleUser(Database::connection(), $profile);
    Security::loginUser($user);
    header('Location: /my_learning.php');
    exit;
} catch (Throwable $e) {
    http_response_code(401);
    echo 'Google sign-in failed: ' . Security::e($e->getMessage());
}
