<?php
declare(strict_types=1);

require_once __DIR__ . '/../../config/config.php';
require_once __DIR__ . '/../../src/Database.php';
require_once __DIR__ . '/../../src/Security.php';
require_once __DIR__ . '/../../src/ChatService.php';
require_once __DIR__ . '/../../src/TelegramService.php';

Security::sendSecurityHeaders();
Security::startSession();

$__vmUser = Security::currentUser();
$__vmUnreadChat = 0;
$__vmUnreadNotif = 0;
$__vmCommunity = [
    'telegram_contact_url' => TelegramService::DEFAULT_CONTACT_URL,
    'telegram_contact_username' => TelegramService::DEFAULT_CONTACT_USERNAME,
    'telegram_community_url' => TelegramService::DEFAULT_COMMUNITY_URL,
    'telegram_community_username' => TelegramService::DEFAULT_COMMUNITY_USERNAME,
    'brand_name' => 'VistaMindora Education',
    'tagline' => 'Learn. Discover. Inspire.',
    'support_email' => 'smdy12212722@gmail.com',
];

try {
    $__vmPdo = Database::connection();
    $__vmCommunity = (new TelegramService($__vmPdo))->getCommunitySettings();
    if ($__vmUser !== null) {
        $__vmChatSvc = new ChatService($__vmPdo);
        $__vmChatSvc->heartbeat((int) $__vmUser['id']);
        $__counts = $__vmChatSvc->getUnreadCounts((int) $__vmUser['id']);
        $__vmUnreadChat = $__counts['unread_messages'];
        $__vmUnreadNotif = $__counts['unread_notifications'];
    }
} catch (Throwable) {
    // Allow public pages to render gracefully even before DB import
}

$__vmTitle = isset($pageTitle) && $pageTitle !== ''
    ? $pageTitle . ' — VistaMindora Education'
    : 'VistaMindora Education — Learn. Discover. Inspire.';
$__vmActive = $activeNav ?? '';
$__vmHideChrome = !empty($hideNavChrome);
$__vmCsrf = Security::csrfToken();
$__vmNavLinks = [
    ['id' => 'home', 'label' => 'Home', 'href' => '/index.php'],
    ['id' => 'courses', 'label' => 'Courses', 'href' => '/courses.php'],
    ['id' => 'exams', 'label' => 'Exams', 'href' => '/exams.php'],
    ['id' => 'learning', 'label' => 'My Learning', 'href' => '/my_learning.php'],
    ['id' => 'chat', 'label' => 'VistaMindora Chat', 'href' => '/chat.php', 'badge' => $__vmUnreadChat],
    ['id' => 'community', 'label' => 'Community', 'href' => '/community.php'],
    ['id' => 'about', 'label' => 'About', 'href' => '/about.php'],
    ['id' => 'contact', 'label' => 'Contact', 'href' => '/contact.php'],
];
?>
<!doctype html>
<html lang="en">
<head>
  <meta charset="utf-8">
  <meta name="viewport" content="width=device-width, initial-scale=1">
  <meta name="csrf-token" content="<?= Security::e($__vmCsrf) ?>">
  <title><?= Security::e($__vmTitle) ?></title>
  <script src="https://cdn.tailwindcss.com"></script>
  <script>
    tailwind.config = {
      theme: {
        extend: {
          colors: {
            brand: {
              50: '#F4F1FF',
              100: '#E8E2FE',
              500: '#6D4AFF',
              600: '#532ED4',
              700: '#4222B5',
              900: '#21115C',
            }
          },
          fontFamily: {
            sans: ['"Plus Jakarta Sans"', 'ui-sans-serif', 'system-ui', 'sans-serif'],
            display: ['"Space Grotesk"', '"Plus Jakarta Sans"', 'sans-serif']
          }
        }
      }
    }
  </script>
  <link rel="preconnect" href="https://fonts.googleapis.com">
  <link rel="preconnect" href="https://fonts.gstatic.com" crossorigin>
  <link href="https://fonts.googleapis.com/css2?family=Plus+Jakarta+Sans:wght@400;500;600;700;800&family=Space+Grotesk:wght@600;700&display=swap" rel="stylesheet">
  <style>
    body { font-family: 'Plus Jakarta Sans', system-ui, sans-serif; }
    .vm-focus:focus-visible { outline: 2px solid #532ED4; outline-offset: 2px; }
    @media print { .no-print { display: none !important; } }
  </style>
</head>
<body class="bg-slate-50 text-slate-900 min-h-screen flex flex-col">
<?php if (!$__vmHideChrome): ?>
<header class="bg-white/95 backdrop-blur border-b border-slate-200 sticky top-0 z-40 no-print">
  <div class="max-w-7xl mx-auto px-4 sm:px-6 lg:px-8">
    <div class="flex items-center justify-between h-16 gap-3">
      <a href="/index.php" class="flex items-center gap-2.5 shrink-0 vm-focus rounded-lg">
        <div class="w-9 h-9 rounded-xl bg-gradient-to-br from-brand-600 to-brand-500 text-white flex items-center justify-center font-display font-bold text-lg shadow-sm">V</div>
        <div class="leading-tight">
          <div class="font-display font-bold text-slate-900 text-sm sm:text-base tracking-tight">VistaMindora Education</div>
          <div class="text-[10px] font-semibold uppercase tracking-wider text-brand-600">Learn. Discover. Inspire.</div>
        </div>
      </a>

      <nav aria-label="Main navigation" class="hidden xl:flex items-center gap-1">
        <?php foreach ($__vmNavLinks as $item): ?>
          <?php $isActive = $__vmActive === $item['id']; ?>
          <a href="<?= Security::e($item['href']) ?>"
             class="px-3 py-2 rounded-lg text-sm font-medium transition vm-focus inline-flex items-center gap-1.5 <?= $isActive ? 'bg-brand-50 text-brand-700 font-semibold' : 'text-slate-600 hover:bg-slate-100 hover:text-slate-900' ?>">
            <?= Security::e($item['label']) ?>
            <?php if (!empty($item['badge']) && (int) $item['badge'] > 0): ?>
              <span class="bg-rose-500 text-white text-[11px] font-bold px-1.5 py-0.5 rounded-full leading-none"><?= (int) $item['badge'] ?></span>
            <?php endif; ?>
          </a>
        <?php endforeach; ?>
      </nav>

      <div class="flex items-center gap-2 shrink-0">
        <?php if ($__vmUser !== null): ?>
          <a href="/notifications.php" aria-label="Notifications"
             class="relative w-10 h-10 rounded-full hover:bg-slate-100 flex items-center justify-center text-slate-600 vm-focus">
            <svg class="w-5 h-5" fill="none" stroke="currentColor" stroke-width="2" viewBox="0 0 24 24">
              <path stroke-linecap="round" stroke-linejoin="round" d="M15 17h5l-1.405-1.405A2.032 2.032 0 0118 14.158V11a6 6 0 10-12 0v3.159c0 .538-.214 1.055-.595 1.436L4 17h5m6 0v1a3 3 0 11-6 0v-1m6 0H9"/>
            </svg>
            <?php if ($__vmUnreadNotif > 0): ?>
              <span class="absolute top-1 right-1 bg-rose-500 text-white text-[10px] font-bold min-w-[16px] h-4 px-1 rounded-full flex items-center justify-center"><?= $__vmUnreadNotif ?></span>
            <?php endif; ?>
          </a>
          <?php if (Security::isAdmin($__vmUser)): ?>
            <a href="/admin/dashboard.php" class="hidden sm:inline-flex px-3 py-1.5 rounded-lg text-xs font-semibold bg-amber-100 text-amber-800 hover:bg-amber-200 transition">Admin</a>
          <?php elseif (Security::isInstructor($__vmUser)): ?>
            <a href="/instructor/dashboard.php" class="hidden sm:inline-flex px-3 py-1.5 rounded-lg text-xs font-semibold bg-indigo-100 text-indigo-800 hover:bg-indigo-200 transition">Instructor</a>
          <?php endif; ?>
          <a href="/my_learning.php" class="hidden md:inline-flex items-center gap-2 pl-1 pr-2.5 py-1 rounded-full border border-slate-200 hover:bg-slate-50 transition">
            <?php if (!empty($__vmUser['avatar_url'])): ?>
              <img src="<?= Security::e(Security::safeUrl($__vmUser['avatar_url'])) ?>" alt="" class="w-7 h-7 rounded-full object-cover">
            <?php else: ?>
              <span class="w-7 h-7 rounded-full bg-brand-600 text-white text-xs font-bold flex items-center justify-center"><?= Security::e(strtoupper(substr($__vmUser['full_name'], 0, 1))) ?></span>
            <?php endif; ?>
            <span class="text-xs font-semibold text-slate-800 max-w-[100px] truncate"><?= Security::e($__vmUser['full_name']) ?></span>
          </a>
          <a href="/logout.php" class="hidden sm:inline-flex text-xs font-semibold text-slate-500 hover:text-rose-600 px-2 py-2">Logout</a>
        <?php else: ?>
          <a href="/login.php" class="px-3 py-2 text-sm font-semibold text-slate-700 hover:text-brand-600 transition">Login</a>
          <a href="/register.php" class="px-3.5 py-2 rounded-xl bg-brand-600 text-white text-sm font-semibold hover:bg-brand-700 shadow-sm transition">Register</a>
        <?php endif; ?>

        <button type="button" id="vmMobileMenuBtn" aria-label="Toggle navigation menu" aria-expanded="false"
                class="xl:hidden w-10 h-10 rounded-lg border border-slate-200 flex items-center justify-center text-slate-700 hover:bg-slate-100 vm-focus">
          <svg class="w-5 h-5" fill="none" stroke="currentColor" stroke-width="2" viewBox="0 0 24 24">
            <path stroke-linecap="round" stroke-linejoin="round" d="M4 6h16M4 12h16M4 18h16"/>
          </svg>
        </button>
      </div>
    </div>
  </div>

  <div id="vmMobileMenu" class="hidden xl:hidden border-t border-slate-200 bg-white px-4 py-3 space-y-1 shadow-lg">
    <?php foreach ($__vmNavLinks as $item): ?>
      <?php $isActive = $__vmActive === $item['id']; ?>
      <a href="<?= Security::e($item['href']) ?>"
         class="flex items-center justify-between px-3 py-2.5 rounded-lg text-sm font-medium <?= $isActive ? 'bg-brand-50 text-brand-700 font-semibold' : 'text-slate-700 hover:bg-slate-100' ?>">
        <span><?= Security::e($item['label']) ?></span>
        <?php if (!empty($item['badge']) && (int) $item['badge'] > 0): ?>
          <span class="bg-rose-500 text-white text-xs font-bold px-2 py-0.5 rounded-full"><?= (int) $item['badge'] ?></span>
        <?php endif; ?>
      </a>
    <?php endforeach; ?>
    <?php if ($__vmUser !== null): ?>
      <div class="pt-2 mt-2 border-t border-slate-200 flex flex-wrap gap-2">
        <?php if (Security::isAdmin($__vmUser)): ?>
          <a href="/admin/dashboard.php" class="px-3 py-2 rounded-lg text-xs font-semibold bg-amber-100 text-amber-800">Admin Dashboard</a>
        <?php endif; ?>
        <?php if (Security::isInstructor($__vmUser) || Security::isAdmin($__vmUser)): ?>
          <a href="/instructor/dashboard.php" class="px-3 py-2 rounded-lg text-xs font-semibold bg-indigo-100 text-indigo-800">Instructor Dashboard</a>
        <?php endif; ?>
        <a href="/notifications.php" class="px-3 py-2 rounded-lg text-xs font-semibold bg-slate-100 text-slate-700">Notifications (<?= $__vmUnreadNotif ?>)</a>
        <a href="/transactions.php" class="px-3 py-2 rounded-lg text-xs font-semibold bg-slate-100 text-slate-700">Transactions</a>
        <a href="/logout.php" class="px-3 py-2 rounded-lg text-xs font-semibold bg-rose-50 text-rose-700">Logout</a>
      </div>
    <?php endif; ?>
  </div>
</header>
<?php endif; ?>
<main class="flex-1">
