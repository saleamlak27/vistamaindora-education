<?php
declare(strict_types=1);

$pageTitle = 'Home';
$activeNav = 'home';
require_once __DIR__ . '/includes/header.php';

$courses = [];
$stats = ['courses' => 0, 'exams' => 0, 'students' => 0];
try {
    $pdo = Database::connection();
    $courses = $pdo->query('SELECT id, title, description, price_usd, price_etb, category, level, duration_label FROM courses WHERE published = 1 ORDER BY created_at DESC LIMIT 6')->fetchAll();
    $stats['courses'] = (int) $pdo->query('SELECT COUNT(*) FROM courses WHERE published = 1')->fetchColumn();
    $stats['exams'] = (int) $pdo->query("SELECT COUNT(*) FROM exams WHERE status IN ('scheduled','published')")->fetchColumn();
    $stats['students'] = (int) $pdo->query("SELECT COUNT(*) FROM users WHERE role = 'student'")->fetchColumn();
} catch (Throwable) {
    // Graceful empty state before migration
}
?>

<!-- Hero -->
<section class="relative overflow-hidden bg-gradient-to-br from-brand-900 via-brand-700 to-brand-500 text-white">
  <div class="max-w-7xl mx-auto px-4 sm:px-6 lg:px-8 py-16 lg:py-24 grid lg:grid-cols-12 gap-10 items-center">
    <div class="lg:col-span-7">
      <span class="inline-flex items-center gap-2 px-3 py-1 rounded-full bg-white/15 text-xs font-semibold tracking-wide uppercase mb-5">
        VistaMindora Education &bull; Learn. Discover. Inspire.
      </span>
      <h1 class="font-display text-3xl sm:text-5xl font-bold leading-tight mb-5">
        Master Skills With Guided Courses, Live Chat &amp; Online Examinations
      </h1>
      <p class="text-indigo-100 text-base sm:text-lg max-w-2xl mb-8 leading-relaxed">
        Enroll in verified courses, take server-timed academic assessments with automatic and instructor grading, message educators directly in VistaMindora Chat, and learn with our global Telegram community.
      </p>
      <div class="flex flex-wrap gap-3">
        <a href="/courses.php" class="px-6 py-3 rounded-xl bg-white text-brand-700 font-bold text-sm hover:bg-indigo-50 shadow-lg transition">Explore Courses</a>
        <a href="/exams.php" class="px-6 py-3 rounded-xl bg-white/15 hover:bg-white/25 text-white font-semibold text-sm border border-white/25 transition">Examinations Portal</a>
        <a href="/chat.php" class="px-6 py-3 rounded-xl bg-indigo-950/50 hover:bg-indigo-950/70 text-white font-semibold text-sm transition">VistaMindora Chat</a>
      </div>
    </div>

    <div class="lg:col-span-5 grid grid-cols-2 gap-4">
      <div class="rounded-2xl bg-white/10 backdrop-blur border border-white/15 p-5">
        <div class="text-3xl font-display font-bold"><?= $stats['courses'] ?></div>
        <div class="text-xs text-indigo-100 mt-1">Published Courses</div>
      </div>
      <div class="rounded-2xl bg-white/10 backdrop-blur border border-white/15 p-5">
        <div class="text-3xl font-display font-bold"><?= $stats['exams'] ?></div>
        <div class="text-xs text-indigo-100 mt-1">Active &amp; Scheduled Exams</div>
      </div>
      <div class="rounded-2xl bg-white/10 backdrop-blur border border-white/15 p-5">
        <div class="text-3xl font-display font-bold"><?= $stats['students'] ?></div>
        <div class="text-xs text-indigo-100 mt-1">Registered Learners</div>
      </div>
      <div class="rounded-2xl bg-white/10 backdrop-blur border border-white/15 p-5">
        <div class="text-3xl font-display font-bold">7</div>
        <div class="text-xs text-indigo-100 mt-1">Question Formats</div>
      </div>
    </div>
  </div>
</section>

<!-- Feature Highlights -->
<section class="max-w-7xl mx-auto px-4 sm:px-6 lg:px-8 py-14">
  <div class="grid md:grid-cols-3 gap-6">
    <div class="bg-white rounded-2xl p-6 border border-slate-200 shadow-sm">
      <div class="w-11 h-11 rounded-xl bg-brand-50 text-brand-600 flex items-center justify-center mb-4 font-bold">EX</div>
      <h2 class="font-display text-lg font-bold mb-2">Online Examination System</h2>
      <p class="text-sm text-slate-600 leading-relaxed mb-4">MCQ, Multiple Select, True/False, Fill in the Blank, Short Answer, Essay, and Matching questions with server-controlled timers and auto/manual grading.</p>
      <a href="/exams.php" class="text-sm font-semibold text-brand-600 hover:underline">Open Examinations &rarr;</a>
    </div>
    <div class="bg-white rounded-2xl p-6 border border-slate-200 shadow-sm">
      <div class="w-11 h-11 rounded-xl bg-sky-50 text-sky-600 flex items-center justify-center mb-4 font-bold">CH</div>
      <h2 class="font-display text-lg font-bold mb-2">VistaMindora Chat</h2>
      <p class="text-sm text-slate-600 leading-relaxed mb-4">Direct student-to-instructor and support messaging backed by MySQL with read receipts, unread badges, online status, and validated file attachments.</p>
      <a href="/chat.php" class="text-sm font-semibold text-brand-600 hover:underline">Open Messaging &rarr;</a>
    </div>
    <div class="bg-white rounded-2xl p-6 border border-slate-200 shadow-sm">
      <div class="w-11 h-11 rounded-xl bg-emerald-50 text-emerald-600 flex items-center justify-center mb-4 font-bold">TG</div>
      <h2 class="font-display text-lg font-bold mb-2">Verified Payments &amp; Telegram</h2>
      <p class="text-sm text-slate-600 leading-relaxed mb-4">Secure modular payments (Grey USA, Telebirr, CBE Birr, manual transfer) with receipts and direct access to official VistaMindora Telegram channels.</p>
      <a href="/community.php" class="text-sm font-semibold text-brand-600 hover:underline">Visit Community &rarr;</a>
    </div>
  </div>
</section>

<!-- Courses Preview -->
<section class="max-w-7xl mx-auto px-4 sm:px-6 lg:px-8 pb-14">
  <div class="flex items-end justify-between mb-6">
    <div>
      <h2 class="font-display text-2xl font-bold">Featured Courses</h2>
      <p class="text-sm text-slate-500 mt-1">Real courses loaded directly from your MySQL catalog.</p>
    </div>
    <a href="/courses.php" class="text-sm font-semibold text-brand-600 hover:underline">View All &rarr;</a>
  </div>
  <?php if (count($courses) === 0): ?>
    <div class="bg-white rounded-2xl border border-dashed border-slate-300 p-10 text-center text-slate-500 text-sm">
      No courses published yet. Add courses in your MySQL database to display them here.
    </div>
  <?php else: ?>
    <div class="grid sm:grid-cols-2 lg:grid-cols-3 gap-6">
      <?php foreach ($courses as $course): ?>
        <article class="bg-white rounded-2xl border border-slate-200 shadow-sm overflow-hidden flex flex-col">
          <div class="h-32 bg-gradient-to-br from-brand-600 to-indigo-500 p-5 flex flex-col justify-between text-white">
            <span class="self-start text-[11px] font-semibold bg-white/20 px-2.5 py-1 rounded-full"><?= Security::e((string) ($course['category'] ?? 'General')) ?></span>
            <span class="text-xs text-indigo-100"><?= Security::e((string) ($course['level'] ?? 'Beginner')) ?> &bull; <?= Security::e((string) ($course['duration_label'] ?? 'Self-paced')) ?></span>
          </div>
          <div class="p-5 flex-1 flex flex-col">
            <h3 class="font-display font-bold text-base mb-2"><?= Security::e((string) $course['title']) ?></h3>
            <p class="text-sm text-slate-600 line-clamp-2 mb-4 flex-1"><?= Security::e((string) $course['description']) ?></p>
            <div class="flex items-center justify-between pt-3 border-t border-slate-100">
              <div class="text-sm font-bold text-slate-900">
                $<?= number_format((float) $course['price_usd'], 2) ?>
                <span class="text-xs font-normal text-slate-500">/ <?= number_format((float) $course['price_etb'], 0) ?> ETB</span>
              </div>
              <a href="/checkout.php?course_id=<?= (int) $course['id'] ?>" class="px-3.5 py-2 rounded-xl bg-brand-600 hover:bg-brand-700 text-white text-xs font-semibold transition">Enroll</a>
            </div>
          </div>
        </article>
      <?php endforeach; ?>
    </div>
  <?php endif; ?>
</section>

<!-- Required Official Telegram Community Section -->
<section class="max-w-7xl mx-auto px-4 sm:px-6 lg:px-8 pb-6">
  <div class="rounded-3xl bg-gradient-to-r from-[#0f172a] via-[#1e293b] to-[#1e1b4b] text-white p-8 sm:p-12 shadow-xl relative overflow-hidden">
    <div class="max-w-3xl relative z-10">
      <div class="inline-flex items-center gap-2 px-3 py-1 rounded-full bg-[#229ED9]/20 text-[#7DD3FC] text-xs font-semibold mb-4">
        <svg class="w-4 h-4" viewBox="0 0 24 24" fill="currentColor"><path d="M9.78 18.65l.28-4.23 7.68-6.92c.34-.31-.07-.46-.52-.19L7.74 13.3 3.64 12c-.88-.25-.89-.86.2-1.3l15.97-6.16c.73-.33 1.43.18 1.15 1.3l-2.72 12.81c-.19.91-.74 1.13-1.5.71L12.6 16.3l-1.99 1.93c-.23.23-.42.42-.83.42z"/></svg>
        Official Telegram Channels
      </div>
      <h2 class="font-display text-2xl sm:text-4xl font-bold mb-4">
        <?= Security::e($__vmCommunity['community_heading'] ?? 'Join the VistaMindora Learning Community') ?>
      </h2>
      <p class="text-slate-300 text-base sm:text-lg leading-relaxed mb-6">
        <?= Security::e($__vmCommunity['community_description'] ?? 'Connect with learners, discover educational opportunities, receive learning updates, and grow together with VistaMindora Education.') ?>
      </p>
      <div class="flex flex-wrap gap-2 mb-8 text-xs text-slate-200">
        <span class="px-3 py-1 rounded-full bg-white/10">Student community</span>
        <span class="px-3 py-1 rounded-full bg-white/10">Course announcements</span>
        <span class="px-3 py-1 rounded-full bg-white/10">Educational resources</span>
        <span class="px-3 py-1 rounded-full bg-white/10">Learning discussions</span>
        <span class="px-3 py-1 rounded-full bg-white/10">Academic updates</span>
      </div>
      <div class="flex flex-wrap gap-3">
        <a href="<?= Security::e($__vmCommunity['telegram_contact_url'] ?? 'https://t.me/VistaMindora') ?>"
           target="_blank" rel="noopener noreferrer"
           aria-label="Chat with VistaMindora on Telegram (@VistaMindora)"
           class="inline-flex items-center gap-2 px-6 py-3 rounded-xl bg-[#229ED9] hover:bg-[#1b8cc2] text-white font-bold text-sm shadow-lg transition">
          <svg class="w-5 h-5" viewBox="0 0 24 24" fill="currentColor" aria-hidden="true"><path d="M9.78 18.65l.28-4.23 7.68-6.92c.34-.31-.07-.46-.52-.19L7.74 13.3 3.64 12c-.88-.25-.89-.86.2-1.3l15.97-6.16c.73-.33 1.43.18 1.15 1.3l-2.72 12.81c-.19.91-.74 1.13-1.5.71L12.6 16.3l-1.99 1.93c-.23.23-.42.42-.83.42z"/></svg>
          Chat with VistaMindora
        </a>
        <a href="<?= Security::e($__vmCommunity['telegram_community_url'] ?? 'https://t.me/VistaMindoraEducation') ?>"
           target="_blank" rel="noopener noreferrer"
           aria-label="Join VistaMindora Education Community on Telegram (@VistaMindoraEducation)"
           class="inline-flex items-center gap-2 px-6 py-3 rounded-xl bg-white text-slate-900 hover:bg-slate-100 font-bold text-sm shadow-lg transition">
          <svg class="w-5 h-5 text-brand-600" viewBox="0 0 24 24" fill="currentColor" aria-hidden="true"><path d="M9.78 18.65l.28-4.23 7.68-6.92c.34-.31-.07-.46-.52-.19L7.74 13.3 3.64 12c-.88-.25-.89-.86.2-1.3l15.97-6.16c.73-.33 1.43.18 1.15 1.3l-2.72 12.81c-.19.91-.74 1.13-1.5.71L12.6 16.3l-1.99 1.93c-.23.23-.42.42-.83.42z"/></svg>
          Join Education Community
        </a>
      </div>
    </div>
  </div>
</section>

<?php require_once __DIR__ . '/includes/footer.php'; ?>
