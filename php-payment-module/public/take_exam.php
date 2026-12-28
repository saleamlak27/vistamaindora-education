<?php
declare(strict_types=1);

require_once __DIR__ . '/../src/Database.php';
require_once __DIR__ . '/../src/Security.php';
require_once __DIR__ . '/../src/ExamService.php';

$user = Security::requireAuth();
$pdo = Database::connection();
$examSvc = new ExamService($pdo);

$error = '';
$attempt = null;
$exam = null;
$questions = [];
$savedMap = [];

try {
    if (!empty($_GET['attempt_id'])) {
        $attempt = $examSvc->getAttemptOwnedByStudent((int) $_GET['attempt_id'], (int) $user['id']);
        if ((string) $attempt['status'] !== 'in_progress') {
            header('Location: /exam_result.php?attempt_id=' . (int) $attempt['id']);
            exit;
        }
        if ((int) $attempt['seconds_left'] <= 0) {
            $examSvc->finalizeAttempt((int) $attempt['id'], true);
            header('Location: /exam_result.php?attempt_id=' . (int) $attempt['id']);
            exit;
        }
        $exam = $examSvc->getExamById((int) $attempt['exam_id']);
    } elseif (!empty($_GET['exam_id'])) {
        $attempt = $examSvc->startOrResumeAttempt((int) $_GET['exam_id'], (int) $user['id']);
        $exam = $examSvc->getExamById((int) $attempt['exam_id']);
    } else {
        throw new RuntimeException('No examination specified.');
    }

    if (!$exam) {
        throw new RuntimeException('Examination not found.');
    }
    $questions = $examSvc->getExamQuestions((int) $exam['id'], false);
    if ((int) ($exam['shuffle_questions'] ?? 0) === 1) {
        // Deterministic shuffle per attempt so refresh preserves order
        mt_srand((int) $attempt['id']);
        shuffle($questions);
        mt_srand();
    }
    $savedMap = $examSvc->getAttemptAnswersMap((int) $attempt['id']);
} catch (Throwable $e) {
    $error = $e->getMessage();
}

$hideNavChrome = true;
$pageTitle = $exam ? ('Exam: ' . $exam['title']) : 'Examination';
require_once __DIR__ . '/includes/header.php';

if ($error !== '' || !$attempt || !$exam):
?>
<div class="max-w-lg mx-auto px-4 py-16 text-center">
  <div class="bg-white rounded-2xl border border-slate-200 p-8 shadow-sm">
    <h1 class="font-display text-2xl font-bold text-slate-900 mb-2">Unable to Open Examination</h1>
    <p class="text-sm text-rose-700 mb-6"><?= Security::e($error ?: 'Unknown error.') ?></p>
    <a href="/exams.php" class="inline-flex px-5 py-2.5 rounded-xl bg-brand-600 text-white text-sm font-semibold">Back to Examinations</a>
  </div>
</div>
<?php
require_once __DIR__ . '/includes/footer.php';
exit;
endif;

$payloadQuestions = [];
foreach ($questions as $q) {
    $qid = (int) $q['id'];
    $sRow = $savedMap[$qid] ?? null;
    $payloadQuestions[] = [
        'id' => $qid,
        'type' => (string) $q['question_type'],
        'text' => (string) $q['question_text'],
        'marks' => (float) $q['marks'],
        'difficulty' => (string) $q['difficulty'],
        'image_url' => !empty($q['image_path']) ? '/download.php?type=question_image&id=' . $qid : null,
        'options' => $q['options'] ?? [],
        'match_pool' => $q['match_pool'] ?? [],
        'saved_answer' => $sRow ? json_decode((string) $sRow['answer_json'], true) : null,
        'marked' => $sRow ? ((int) $sRow['marked_for_review'] === 1) : false,
    ];
}
?>
<!-- Distraction-free Exam Header -->
<div class="bg-white border-b border-slate-200 sticky top-0 z-30 shadow-sm">
  <div class="max-w-7xl mx-auto px-4 py-3 flex flex-wrap items-center justify-between gap-3">
    <div>
      <h1 class="font-display font-bold text-base sm:text-lg text-slate-900"><?= Security::e((string) $exam['title']) ?></h1>
      <div class="text-xs text-slate-500"><?= Security::e((string) $exam['course_title']) ?> &bull; Total Marks: <?= Security::e((string) $exam['total_marks']) ?> &bull; Attempt #<?= (int) $attempt['attempt_number'] ?></div>
    </div>
    <div class="flex items-center gap-3">
      <div id="syncStatus" class="text-xs font-medium text-emerald-700 bg-emerald-50 px-2.5 py-1 rounded-full">Synced</div>
      <div id="timerBox" class="px-4 py-2 rounded-xl bg-brand-900 text-white font-mono font-bold text-sm sm:text-base tracking-wider">
        --:--:--
      </div>
      <button type="button" id="openSubmitBtn" class="px-4 py-2 rounded-xl bg-emerald-600 hover:bg-emerald-700 text-white text-sm font-semibold transition">Submit Exam</button>
    </div>
  </div>
  <div class="h-1 bg-slate-100"><div id="progressBar" class="h-1 bg-brand-600 transition-all" style="width:0%"></div></div>
</div>

<div class="max-w-7xl mx-auto px-4 py-6 grid lg:grid-cols-12 gap-6">
  <!-- Main Question Workspace -->
  <div class="lg:col-span-8 space-y-4">
    <?php if (!empty($exam['instructions'])): ?>
      <div class="rounded-2xl bg-indigo-50 border border-indigo-200 p-4 text-xs sm:text-sm text-indigo-900">
        <strong>Instructions:</strong> <?= Security::e((string) $exam['instructions']) ?>
      </div>
    <?php endif; ?>

    <div id="questionCard" class="bg-white rounded-2xl border border-slate-200 p-6 shadow-sm min-h-[340px]">
      <!-- Rendered safely via DOM APIs below -->
    </div>

    <div class="flex flex-wrap items-center justify-between gap-3">
      <button type="button" id="prevBtn" class="px-4 py-2.5 rounded-xl border border-slate-300 bg-white hover:bg-slate-50 text-sm font-semibold disabled:opacity-40">&larr; Previous</button>
      <div class="flex flex-wrap items-center gap-2">
        <button type="button" id="saveNowBtn" class="px-4 py-2 rounded-xl border border-brand-300 bg-brand-50 hover:bg-brand-100 text-brand-700 text-sm font-semibold transition">Save Answer</button>
        <label class="inline-flex items-center gap-2 px-4 py-2 rounded-xl bg-amber-50 border border-amber-200 text-amber-900 text-sm font-medium cursor-pointer">
          <input type="checkbox" id="markReviewChk" class="rounded border-amber-400 text-amber-600">
          Mark for Review
        </label>
      </div>
      <button type="button" id="nextBtn" class="px-4 py-2.5 rounded-xl bg-brand-600 hover:bg-brand-700 text-white text-sm font-semibold disabled:opacity-40">Next &rarr;</button>
    </div>
  </div>

  <!-- Question Navigator -->
  <aside class="lg:col-span-4 space-y-4">
    <div class="bg-white rounded-2xl border border-slate-200 p-5 shadow-sm">
      <div class="flex items-center justify-between mb-3">
        <h2 class="font-display font-bold text-sm">Question Navigator</h2>
        <span id="progressLabel" class="text-xs font-semibold text-slate-500">0 / 0</span>
      </div>
      <div id="navGrid" class="grid grid-cols-5 sm:grid-cols-6 gap-2 mb-4"></div>
      <div class="grid grid-cols-3 gap-2 text-[11px] text-slate-600 pt-3 border-t border-slate-100">
        <div class="flex items-center gap-1.5"><span class="w-3 h-3 rounded bg-emerald-500 inline-block"></span>Answered</div>
        <div class="flex items-center gap-1.5"><span class="w-3 h-3 rounded bg-amber-400 inline-block"></span>Review</div>
        <div class="flex items-center gap-1.5"><span class="w-3 h-3 rounded bg-slate-200 inline-block"></span>Unanswered</div>
      </div>
    </div>
  </aside>
</div>

<!-- Confirmation Modal -->
<div id="confirmModal" class="hidden fixed inset-0 z-50 bg-slate-900/60 flex items-center justify-center p-4">
  <div class="bg-white rounded-2xl max-w-md w-full p-6 shadow-2xl space-y-4">
    <h2 class="font-display text-xl font-bold">Submit Examination?</h2>
    <p id="confirmSummary" class="text-sm text-slate-600"></p>
    <p class="text-xs text-amber-800 bg-amber-50 border border-amber-200 rounded-xl p-3">Once submitted, you cannot modify your answers for this attempt.</p>
    <div class="flex justify-end gap-2 pt-2">
      <button type="button" id="cancelSubmitBtn" class="px-4 py-2 rounded-xl border border-slate-300 text-sm font-semibold">Keep Working</button>
      <button type="button" id="confirmSubmitBtn" class="px-5 py-2 rounded-xl bg-emerald-600 hover:bg-emerald-700 text-white text-sm font-semibold">Confirm Submit</button>
    </div>
  </div>
</div>

<script>
(() => {
  const ATTEMPT_ID = <?= (int) $attempt['id'] ?>;
  const CSRF = <?= json_encode($__vmCsrf) ?>;
  const QUESTIONS = <?= json_encode($payloadQuestions, JSON_UNESCAPED_SLASHES | JSON_UNESCAPED_UNICODE) ?>;
  const OFFLINE_KEY = 'vm_exam_buffer_' + ATTEMPT_ID;
  let secondsLeft = <?= max(0, (int) $attempt['seconds_left']) ?>;
  let currentIdx = 0;
  let submitting = false;

  const state = {};
  QUESTIONS.forEach(q => {
    state[q.id] = { answer: q.saved_answer, marked: Boolean(q.marked) };
  });

  // Restore any unsynced offline buffer
  try {
    const raw = localStorage.getItem(OFFLINE_KEY);
    if (raw) {
      const buf = JSON.parse(raw);
      Object.keys(buf).forEach(k => {
        if (state[k]) state[k] = buf[k];
      });
    }
  } catch {}

  const card = document.getElementById('questionCard');
  const navGrid = document.getElementById('navGrid');
  const syncEl = document.getElementById('syncStatus');
  const timerBox = document.getElementById('timerBox');
  const progressBar = document.getElementById('progressBar');
  const progressLabel = document.getElementById('progressLabel');
  const prevBtn = document.getElementById('prevBtn');
  const nextBtn = document.getElementById('nextBtn');
  const markChk = document.getElementById('markReviewChk');

  function setSyncBadge(text, ok = true) {
    syncEl.textContent = text;
    syncEl.className = 'text-xs font-medium px-2.5 py-1 rounded-full ' + (ok ? 'text-emerald-700 bg-emerald-50' : 'text-amber-800 bg-amber-100');
  }

  function isAnswered(val) {
    if (val === null || val === undefined || val === '') return false;
    if (Array.isArray(val)) return val.length > 0;
    if (typeof val === 'object') return Object.values(val).some(v => String(v || '').trim() !== '');
    return true;
  }

  function saveOfflineBuffer(qid) {
    try {
      const raw = localStorage.getItem(OFFLINE_KEY);
      const buf = raw ? JSON.parse(raw) : {};
      buf[qid] = state[qid];
      localStorage.setItem(OFFLINE_KEY, JSON.stringify(buf));
    } catch {}
  }

  async function persistAnswer(qid) {
    setSyncBadge('Saving...', true);
    try {
      const res = await fetch('/api/exam_api.php', {
        method: 'POST',
        headers: { 'Content-Type': 'application/json', 'X-CSRF-Token': CSRF },
        body: JSON.stringify({
          action: 'save_answer',
          csrf_token: CSRF,
          attempt_id: ATTEMPT_ID,
          question_id: qid,
          answer: state[qid].answer,
          marked_for_review: state[qid].marked
        })
      });
      const data = await res.json();
      if (!data.ok) {
        if (String(data.error || '').toLowerCase().includes('expired')) {
          window.location.href = '/exam_result.php?attempt_id=' + ATTEMPT_ID;
          return;
        }
        throw new Error(data.error || 'Save failed');
      }
      secondsLeft = Number(data.seconds_left ?? secondsLeft);
      try {
        const buf = JSON.parse(localStorage.getItem(OFFLINE_KEY) || '{}');
        delete buf[qid];
        if (Object.keys(buf).length === 0) localStorage.removeItem(OFFLINE_KEY);
        else localStorage.setItem(OFFLINE_KEY, JSON.stringify(buf));
      } catch {}
      setSyncBadge('Synced', true);
    } catch {
      saveOfflineBuffer(qid);
      setSyncBadge('Offline — saved locally', false);
    }
  }

  async function flushOfflineBuffer() {
    let buf = null;
    try {
      const raw = localStorage.getItem(OFFLINE_KEY);
      if (raw) buf = JSON.parse(raw);
    } catch {}
    if (!buf || Object.keys(buf).length === 0) return;
    const items = Object.keys(buf).map(k => ({
      question_id: Number(k),
      answer: buf[k].answer,
      marked_for_review: Boolean(buf[k].marked)
    }));
    try {
      const res = await fetch('/api/exam_api.php', {
        method: 'POST',
        headers: { 'Content-Type': 'application/json', 'X-CSRF-Token': CSRF },
        body: JSON.stringify({ action: 'sync_answers', csrf_token: CSRF, attempt_id: ATTEMPT_ID, items })
      });
      const data = await res.json();
      if (data.ok) {
        localStorage.removeItem(OFFLINE_KEY);
        setSyncBadge('Reconnected & Synced', true);
      }
    } catch {}
  }

  window.addEventListener('online', flushOfflineBuffer);

  function renderNav() {
    navGrid.innerHTML = '';
    let answered = 0;
    QUESTIONS.forEach((q, i) => {
      const st = state[q.id];
      const hasAns = isAnswered(st.answer);
      if (hasAns) answered++;
      const btn = document.createElement('button');
      btn.type = 'button';
      btn.textContent = String(i + 1);
      let cls = 'h-10 rounded-lg text-xs font-bold transition border ';
      if (i === currentIdx) cls += 'ring-2 ring-brand-600 ring-offset-1 ';
      if (st.marked) cls += 'bg-amber-400 text-slate-900 border-amber-500';
      else if (hasAns) cls += 'bg-emerald-500 text-white border-emerald-600';
      else cls += 'bg-slate-100 text-slate-700 border-slate-200 hover:bg-slate-200';
      btn.className = cls;
      btn.addEventListener('click', () => { currentIdx = i; render(); });
      navGrid.appendChild(btn);
    });
    const total = QUESTIONS.length;
    progressLabel.textContent = `${answered} / ${total} answered`;
    progressBar.style.width = total > 0 ? `${Math.round((answered / total) * 100)}%` : '0%';
  }

  function render() {
    if (QUESTIONS.length === 0) {
      card.innerHTML = '<p class="text-sm text-slate-500">This examination has no questions yet.</p>';
      return;
    }
    const q = QUESTIONS[currentIdx];
    const st = state[q.id];
    card.innerHTML = '';

    const meta = document.createElement('div');
    meta.className = 'flex items-center justify-between gap-2 mb-3';
    const badge = document.createElement('span');
    badge.className = 'px-2.5 py-1 rounded-full bg-brand-50 text-brand-700 text-xs font-bold';
    badge.textContent = `Question ${currentIdx + 1} of ${QUESTIONS.length} • ${q.type.replace('_', ' ').toUpperCase()}`;
    const mk = document.createElement('span');
    mk.className = 'text-xs font-semibold text-slate-500';
    mk.textContent = `${q.marks} mark(s)`;
    meta.append(badge, mk);
    card.appendChild(meta);

    const title = document.createElement('h2');
    title.className = 'text-lg font-semibold text-slate-900 leading-relaxed mb-4 whitespace-pre-wrap';
    title.textContent = q.text;
    card.appendChild(title);

    if (q.image_url) {
      const img = document.createElement('img');
      img.src = q.image_url;
      img.alt = 'Question figure';
      img.className = 'max-h-64 rounded-xl border border-slate-200 mb-4 object-contain';
      card.appendChild(img);
    }

    const wrap = document.createElement('div');
    wrap.className = 'space-y-2.5';

    if (q.type === 'mcq') {
      q.options.forEach(opt => {
        const lbl = document.createElement('label');
        const selected = Number(st.answer) === Number(opt.id);
        lbl.className = 'flex items-center gap-3 p-3.5 rounded-xl border cursor-pointer transition ' + (selected ? 'border-brand-600 bg-brand-50' : 'border-slate-200 hover:bg-slate-50');
        const inp = document.createElement('input');
        inp.type = 'radio';
        inp.name = 'q_' + q.id;
        inp.checked = selected;
        inp.addEventListener('change', () => { state[q.id].answer = Number(opt.id); renderNav(); persistAnswer(q.id); render(); });
        const sp = document.createElement('span');
        sp.className = 'text-sm text-slate-800';
        sp.textContent = (opt.option_label ? opt.option_label + '. ' : '') + opt.option_text;
        lbl.append(inp, sp);
        wrap.appendChild(lbl);
      });
    } else if (q.type === 'multiple_select') {
      const arr = Array.isArray(st.answer) ? st.answer.map(Number) : [];
      q.options.forEach(opt => {
        const lbl = document.createElement('label');
        const checked = arr.includes(Number(opt.id));
        lbl.className = 'flex items-center gap-3 p-3.5 rounded-xl border cursor-pointer transition ' + (checked ? 'border-brand-600 bg-brand-50' : 'border-slate-200 hover:bg-slate-50');
        const inp = document.createElement('input');
        inp.type = 'checkbox';
        inp.checked = checked;
        inp.addEventListener('change', () => {
          const cur = new Set(Array.isArray(state[q.id].answer) ? state[q.id].answer.map(Number) : []);
          if (inp.checked) cur.add(Number(opt.id)); else cur.delete(Number(opt.id));
          state[q.id].answer = Array.from(cur);
          renderNav(); persistAnswer(q.id); render();
        });
        const sp = document.createElement('span');
        sp.className = 'text-sm text-slate-800';
        sp.textContent = (opt.option_label ? opt.option_label + '. ' : '') + opt.option_text;
        lbl.append(inp, sp);
        wrap.appendChild(lbl);
      });
    } else if (q.type === 'true_false') {
      ['true', 'false'].forEach(val => {
        const lbl = document.createElement('label');
        const selected = String(st.answer || '').toLowerCase() === val;
        lbl.className = 'flex items-center gap-3 p-3.5 rounded-xl border cursor-pointer transition ' + (selected ? 'border-brand-600 bg-brand-50' : 'border-slate-200 hover:bg-slate-50');
        const inp = document.createElement('input');
        inp.type = 'radio';
        inp.name = 'q_' + q.id;
        inp.checked = selected;
        inp.addEventListener('change', () => { state[q.id].answer = val; renderNav(); persistAnswer(q.id); render(); });
        const sp = document.createElement('span');
        sp.className = 'text-sm font-medium capitalize text-slate-800';
        sp.textContent = val;
        lbl.append(inp, sp);
        wrap.appendChild(lbl);
      });
    } else if (q.type === 'fill_blank') {
      const inp = document.createElement('input');
      inp.type = 'text';
      inp.value = typeof st.answer === 'string' ? st.answer : '';
      inp.placeholder = 'Type your answer...';
      inp.className = 'w-full rounded-xl border border-slate-300 px-4 py-3 text-sm vm-focus';
      let t = null;
      inp.addEventListener('input', () => {
        state[q.id].answer = inp.value;
        renderNav();
        clearTimeout(t);
        t = setTimeout(() => persistAnswer(q.id), 450);
      });
      wrap.appendChild(inp);
    } else if (q.type === 'short_answer' || q.type === 'essay') {
      const ta = document.createElement('textarea');
      ta.rows = q.type === 'essay' ? 8 : 4;
      ta.value = typeof st.answer === 'string' ? st.answer : '';
      ta.placeholder = q.type === 'essay' ? 'Write your detailed essay response...' : 'Write your short answer...';
      ta.className = 'w-full rounded-xl border border-slate-300 px-4 py-3 text-sm vm-focus';
      let t = null;
      ta.addEventListener('input', () => {
        state[q.id].answer = ta.value;
        renderNav();
        clearTimeout(t);
        t = setTimeout(() => persistAnswer(q.id), 600);
      });
      wrap.appendChild(ta);
    } else if (q.type === 'matching') {
      const curMap = (st.answer && typeof st.answer === 'object' && !Array.isArray(st.answer)) ? { ...st.answer } : {};
      q.options.forEach(opt => {
        const row = document.createElement('div');
        row.className = 'grid sm:grid-cols-2 gap-3 items-center p-3 rounded-xl border border-slate-200 bg-slate-50';
        const left = document.createElement('div');
        left.className = 'text-sm font-medium text-slate-800';
        left.textContent = opt.option_text;
        const sel = document.createElement('select');
        sel.className = 'rounded-lg border border-slate-300 bg-white px-3 py-2 text-sm vm-focus';
        const emptyOpt = document.createElement('option');
        emptyOpt.value = ''; emptyOpt.textContent = 'Select match...';
        sel.appendChild(emptyOpt);
        (q.match_pool || []).forEach(target => {
          const o = document.createElement('option');
          o.value = target; o.textContent = target;
          if (curMap[String(opt.id)] === target) o.selected = true;
          sel.appendChild(o);
        });
        sel.addEventListener('change', () => {
          curMap[String(opt.id)] = sel.value;
          state[q.id].answer = { ...curMap };
          renderNav(); persistAnswer(q.id);
        });
        row.append(left, sel);
        wrap.appendChild(row);
      });
    }

    card.appendChild(wrap);
    markChk.checked = Boolean(st.marked);
    prevBtn.disabled = currentIdx === 0;
    nextBtn.disabled = currentIdx === QUESTIONS.length - 1;
    renderNav();
  }

  prevBtn.addEventListener('click', () => { if (currentIdx > 0) { currentIdx--; render(); } });
  nextBtn.addEventListener('click', () => { if (currentIdx < QUESTIONS.length - 1) { currentIdx++; render(); } });
  document.getElementById('saveNowBtn')?.addEventListener('click', () => {
    const q = QUESTIONS[currentIdx];
    if (q) {
      renderNav();
      persistAnswer(q.id);
    }
  });
  markChk.addEventListener('change', () => {
    const q = QUESTIONS[currentIdx];
    state[q.id].marked = markChk.checked;
    renderNav();
    persistAnswer(q.id);
  });

  async function submitExam() {
    if (submitting) return;
    submitting = true;
    const items = QUESTIONS.map(q => ({
      question_id: q.id,
      answer: state[q.id].answer,
      marked_for_review: Boolean(state[q.id].marked)
    }));
    const res = await fetch('/api/exam_api.php', {
      method: 'POST',
      headers: { 'Content-Type': 'application/json', 'X-CSRF-Token': CSRF },
      body: JSON.stringify({ action: 'submit_attempt', csrf_token: CSRF, attempt_id: ATTEMPT_ID, items })
    });
    const data = await res.json();
    localStorage.removeItem(OFFLINE_KEY);
    if (data.ok && data.redirect) {
      window.location.href = data.redirect;
    } else {
      window.location.href = '/exam_result.php?attempt_id=' + ATTEMPT_ID;
    }
  }

  // Server-synced countdown timer
  function fmtTime(s) {
    const h = Math.floor(s / 3600);
    const m = Math.floor((s % 3600) / 60);
    const sec = s % 60;
    return [h, m, sec].map(v => String(v).padStart(2, '0')).join(':');
  }
  function tick() {
    timerBox.textContent = fmtTime(Math.max(0, secondsLeft));
    if (secondsLeft <= 300) {
      timerBox.className = 'px-4 py-2 rounded-xl bg-rose-600 text-white font-mono font-bold text-sm sm:text-base tracking-wider animate-pulse';
    }
    if (secondsLeft <= 0) {
      submitExam();
      return;
    }
    secondsLeft--;
  }
  tick();
  setInterval(tick, 1000);
  // Periodic server clock reconciliation every 30s
  setInterval(async () => {
    try {
      const r = await fetch(`/api/exam_api.php?action=time_remaining&attempt_id=${ATTEMPT_ID}`);
      const d = await r.json();
      if (d.ok) {
        secondsLeft = Number(d.seconds_left);
        if (d.status !== 'in_progress' || secondsLeft <= 0) submitExam();
      }
    } catch {}
  }, 30000);

  const modal = document.getElementById('confirmModal');
  document.getElementById('openSubmitBtn').addEventListener('click', () => {
    const answered = QUESTIONS.filter(q => isAnswered(state[q.id].answer)).length;
    const unanswered = QUESTIONS.length - answered;
    document.getElementById('confirmSummary').textContent = `You have answered ${answered} of ${QUESTIONS.length} questions (${unanswered} unanswered).`;
    modal.classList.remove('hidden');
  });
  document.getElementById('cancelSubmitBtn').addEventListener('click', () => modal.classList.add('hidden'));
  document.getElementById('confirmSubmitBtn').addEventListener('click', submitExam);

  render();
  flushOfflineBuffer();
})();
</script>
<?php require_once __DIR__ . '/includes/footer.php'; ?>
