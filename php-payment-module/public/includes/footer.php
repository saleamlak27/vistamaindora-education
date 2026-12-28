</main>
<?php if (empty($hideNavChrome)): ?>
<footer class="bg-slate-900 text-slate-300 mt-16 no-print">
  <div class="max-w-7xl mx-auto px-4 sm:px-6 lg:px-8 py-12 grid grid-cols-1 md:grid-cols-4 gap-8">
    <div class="md:col-span-2">
      <div class="flex items-center gap-2.5 mb-3">
        <div class="w-9 h-9 rounded-xl bg-brand-600 text-white flex items-center justify-center font-display font-bold text-lg">V</div>
        <div>
          <div class="font-display font-bold text-white text-base">VistaMindora Education</div>
          <div class="text-[11px] uppercase tracking-wider text-brand-500 font-semibold">Learn. Discover. Inspire.</div>
        </div>
      </div>
      <p class="text-sm text-slate-400 max-w-md leading-relaxed">
        Modern online courses, server-timed examinations, direct messaging, and a supportive learning community built for real learners, instructors, and academic growth.
      </p>
      <div class="flex flex-wrap gap-2 mt-4">
        <a href="<?= Security::e($__vmCommunity['telegram_contact_url'] ?? 'https://t.me/VistaMindora') ?>"
           target="_blank" rel="noopener noreferrer"
           class="inline-flex items-center gap-2 px-3.5 py-2 rounded-xl bg-[#229ED9]/15 text-[#7DD3FC] hover:bg-[#229ED9]/25 text-xs font-semibold transition">
          <svg class="w-4 h-4" viewBox="0 0 24 24" fill="currentColor"><path d="M9.78 18.65l.28-4.23 7.68-6.92c.34-.31-.07-.46-.52-.19L7.74 13.3 3.64 12c-.88-.25-.89-.86.2-1.3l15.97-6.16c.73-.33 1.43.18 1.15 1.3l-2.72 12.81c-.19.91-.74 1.13-1.5.71L12.6 16.3l-1.99 1.93c-.23.23-.42.42-.83.42z"/></svg>
          <?= Security::e($__vmCommunity['telegram_contact_username'] ?? '@VistaMindora') ?>
        </a>
        <a href="<?= Security::e($__vmCommunity['telegram_community_url'] ?? 'https://t.me/VistaMindoraEducation') ?>"
           target="_blank" rel="noopener noreferrer"
           class="inline-flex items-center gap-2 px-3.5 py-2 rounded-xl bg-brand-600/25 text-indigo-200 hover:bg-brand-600/40 text-xs font-semibold transition">
          <svg class="w-4 h-4" viewBox="0 0 24 24" fill="currentColor"><path d="M9.78 18.65l.28-4.23 7.68-6.92c.34-.31-.07-.46-.52-.19L7.74 13.3 3.64 12c-.88-.25-.89-.86.2-1.3l15.97-6.16c.73-.33 1.43.18 1.15 1.3l-2.72 12.81c-.19.91-.74 1.13-1.5.71L12.6 16.3l-1.99 1.93c-.23.23-.42.42-.83.42z"/></svg>
          <?= Security::e($__vmCommunity['telegram_community_username'] ?? '@VistaMindoraEducation') ?>
        </a>
      </div>
    </div>

    <div>
      <h3 class="text-xs font-bold uppercase tracking-wider text-slate-400 mb-3">Platform</h3>
      <ul class="space-y-2 text-sm">
        <li><a href="/courses.php" class="hover:text-white transition">Courses</a></li>
        <li><a href="/exams.php" class="hover:text-white transition">Exams</a></li>
        <li><a href="/my_learning.php" class="hover:text-white transition">My Learning</a></li>
        <li><a href="/chat.php" class="hover:text-white transition">VistaMindora Chat</a></li>
        <li><a href="/community.php" class="hover:text-white transition">Community</a></li>
      </ul>
    </div>

    <div>
      <h3 class="text-xs font-bold uppercase tracking-wider text-slate-400 mb-3">Support</h3>
      <ul class="space-y-2 text-sm">
        <li><a href="/about.php" class="hover:text-white transition">About Us</a></li>
        <li><a href="/contact.php" class="hover:text-white transition">Contact</a></li>
        <li><a href="/transactions.php" class="hover:text-white transition">Payment Receipts</a></li>
        <li><a href="/notifications.php" class="hover:text-white transition">Notifications</a></li>
        <li><a href="<?= Security::e($__vmCommunity['telegram_contact_url'] ?? 'https://t.me/VistaMindora') ?>" target="_blank" rel="noopener noreferrer" class="hover:text-white transition">Telegram Support</a></li>
      </ul>
    </div>
  </div>
  <div class="border-t border-slate-800 py-4 text-center text-xs text-slate-500">
    &copy; <?= date('Y') ?> VistaMindora Education &bull; Learn. Discover. Inspire.
  </div>
</footer>

<!-- Floating Accessible Telegram Contact Button -->
<a href="<?= Security::e($__vmCommunity['telegram_contact_url'] ?? 'https://t.me/VistaMindora') ?>"
   target="_blank"
   rel="noopener noreferrer"
   aria-label="Chat with VistaMindora on Telegram"
   title="Chat with VistaMindora (@VistaMindora)"
   class="fixed bottom-5 right-5 z-50 w-14 h-14 rounded-full bg-[#229ED9] hover:bg-[#1b8cc2] text-white shadow-xl flex items-center justify-center transition transform hover:scale-105 vm-focus no-print">
  <svg class="w-7 h-7" viewBox="0 0 24 24" fill="currentColor" aria-hidden="true">
    <path d="M9.78 18.65l.28-4.23 7.68-6.92c.34-.31-.07-.46-.52-.19L7.74 13.3 3.64 12c-.88-.25-.89-.86.2-1.3l15.97-6.16c.73-.33 1.43.18 1.15 1.3l-2.72 12.81c-.19.91-.74 1.13-1.5.71L12.6 16.3l-1.99 1.93c-.23.23-.42.42-.83.42z"/>
  </svg>
</a>
<?php endif; ?>
<script>
  document.getElementById('vmMobileMenuBtn')?.addEventListener('click', function () {
    const menu = document.getElementById('vmMobileMenu');
    if (!menu) return;
    const expanded = this.getAttribute('aria-expanded') === 'true';
    this.setAttribute('aria-expanded', String(!expanded));
    menu.classList.toggle('hidden');
  });
</script>
</body>
</html>
