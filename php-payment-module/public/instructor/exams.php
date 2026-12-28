<?php
declare(strict_types=1);

require_once __DIR__ . '/../../src/Security.php';
Security::requireInstructorOrAdmin();

// Instructors reuse the shared RBAC-protected examination manager scoped strictly to their assigned courses.
require_once __DIR__ . '/../admin/exams.php';
