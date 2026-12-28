<?php
declare(strict_types=1);

$pageTitle = 'Courses';
$activeNav = 'courses';
require_once __DIR__ . '/includes/header.php';

$q = trim((string) ($_GET['q'] ?? ''));
$courses = [];
try {
    $pdo = Database::connection();
    if ($q !== '') {
        $stmt = $pdo->prepare('SELECT id, title, description, price_usd, price_etb, category, level, duration_label FROM courses WHERE published = 1 AND (title LIKE ? OR description LIKE ? OR category LIKE ?) ORDER BY created_at DESC');
        $like = '%' . $q . '%';
        $stmt->execute([$like, $like, $like]);
        $courses = $stmt->fetchAll();
    } else {
        $courses = $pdo->query('SELECT id, title, description, price_usd, price_etb, category, level, duration_label FROM courses WHERE published = 1 ORDER BY created_at DESC')->fetchAll();
    }
} catch (Throwable) {}
?>
<div class="max-w-7xl mx-auto px-4 sm:px-6 lg:px-8 py-10">
  <div class="flex flex-col sm:flex-row sm:items-end justify-between gap-4 mb-8">
    <div>
      <h1 class="font-display text-3xl font-bold">Course Marketplace</h1>
      <p class="text-sm text-slate-600 mt-1">Browse courses published on VistaMindora Education.</p>
    </div>
    <form method="get" class="flex gap-2">
      <input type="search" name="q" value="<?= Security::e($q) ?>" placeholder="Search courses..."
             class="rounded-xl border border-slate-300 bg-white px-4 py-2 text-sm w-56 sm:w-72 vm-focus">
      <button type="submit" class="px-4 py-2 rounded-xl bg-brand-600 hover:bg-brand-700 text-white text-sm font-semibold">Search</button>
    </form>
  </div>

  <?php if (count($courses) === 0): ?>
    <div class="bg-white rounded-2xl border border-dashed border-slate-300 p-12 text-center text-slate-500 text-sm">
      No matching courses found.
    </div>
  <?php else: ?>
    <div class="grid sm:grid-cols-2 lg:grid-cols-3 gap-6">
      <?php foreach ($courses as $course): ?>
        <article class="bg-white rounded-2xl border border-slate-200 shadow-sm overflow-hidden flex flex-col">
          <div class="h-32 bg-gradient-to-br from-brand-700 to-brand-500 p-5 flex flex-col justify-between text-white">
            <span class="self-start text-[11px] font-semibold bg-white/20 px-2.5 py-1 rounded-full"><?= Security::e((string) ($course['category'] ?? 'General')) ?></span>
            <span class="text-xs text-indigo-100"><?= Security::e((string) ($course['level'] ?? 'Beginner')) ?> &bull; <?= Security::e((string) ($course['duration_label'] ?? 'Self-paced')) ?></span>
          </div>
          <div class="p-5 flex-1 flex flex-col">
            <h2 class="font-display font-bold text-lg mb-2"><?= Security::e((string) $course['title']) ?></h2>
            <p class="text-sm text-slate-600 mb-5 flex-1"><?= Security::e((string) $course['description']) ?></p>
            <div class="flex items-center justify-between pt-3 border-t border-slate-100">
              <div class="text-sm font-bold text-slate-900">
                $<?= number_format((float) $course['price_usd'], 2) ?>
                <span class="text-xs font-normal text-slate-500">| <?= number_format((float) $course['price_etb'], 0) ?> ETB</span>
              </div>
              <a href="/checkout.php?course_id=<?= (int) $course['id'] ?>" class="px-4 py-2 rounded-xl bg-brand-600 hover:bg-brand-700 text-white text-xs font-semibold">Enroll Now</a>
            </div>
          </div>
        </article>
      <?php endforeach; ?>
    </div>
  <?php endif; ?>
</div>
<?php require_once __DIR__ . '/includes/footer.php'; ?>
