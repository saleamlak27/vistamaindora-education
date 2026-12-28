<?php
declare(strict_types=1);

$pageTitle = 'About';
$activeNav = 'about';
require_once __DIR__ . '/includes/header.php';
?>
<div class="max-w-5xl mx-auto px-4 sm:px-6 lg:px-8 py-14 space-y-10">
  <div class="text-center max-w-2xl mx-auto">
    <span class="text-xs font-bold uppercase tracking-wider text-brand-600">Learn. Discover. Inspire.</span>
    <h1 class="font-display text-4xl font-bold mt-2 mb-4">About VistaMindora Education</h1>
    <p class="text-slate-600 text-lg leading-relaxed">
      VistaMindora Education empowers learners worldwide with practical courses, reliable online examinations, direct educator communication, and a supportive academic community.
    </p>
  </div>
  <div class="grid md:grid-cols-3 gap-6">
    <div class="bg-white rounded-2xl border border-slate-200 p-6 shadow-sm">
      <h2 class="font-display font-bold text-lg mb-2">Verified Learning</h2>
      <p class="text-sm text-slate-600">Structured courses unlocked through transparent, backend-verified payments and digital receipts.</p>
    </div>
    <div class="bg-white rounded-2xl border border-slate-200 p-6 shadow-sm">
      <h2 class="font-display font-bold text-lg mb-2">Fair Assessments</h2>
      <p class="text-sm text-slate-600">Server-controlled timers, 7 question formats, auto-grading, and instructor review ensure credible results.</p>
    </div>
    <div class="bg-white rounded-2xl border border-slate-200 p-6 shadow-sm">
      <h2 class="font-display font-bold text-lg mb-2">Connected Community</h2>
      <p class="text-sm text-slate-600">Private VistaMindora Chat plus official Telegram channels keep learners and instructors connected.</p>
    </div>
  </div>
</div>
<?php require_once __DIR__ . '/includes/footer.php'; ?>
