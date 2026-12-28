<?php
declare(strict_types=1);

require_once __DIR__ . '/../src/Security.php';

Security::logoutUser();
header('Location: /index.php');
exit;
