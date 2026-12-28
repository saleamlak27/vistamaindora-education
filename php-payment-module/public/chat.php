<?php
declare(strict_types=1);

require_once __DIR__ . '/../src/Security.php';
$user = Security::requireAuth();

$pageTitle = 'VistaMindora Chat';
$activeNav = 'chat';
require_once __DIR__ . '/includes/header.php';
?>
<div class="max-w-7xl mx-auto px-2 sm:px-6 lg:px-8 py-4 sm:py-6">
  <div class="bg-white rounded-2xl border border-slate-200 shadow-sm overflow-hidden grid md:grid-cols-12 h-[calc(100vh-140px)] min-h-[540px]">
    <!-- Sidebar: Conversations -->
    <aside id="convPane" class="md:col-span-4 border-r border-slate-200 flex flex-col bg-slate-50/60">
      <div class="p-3.5 border-b border-slate-200 bg-white space-y-2.5">
        <div class="flex items-center justify-between">
          <h1 class="font-display font-bold text-lg text-slate-900">VistaMindora Chat</h1>
          <button type="button" id="newChatBtn" class="px-3 py-1.5 rounded-xl bg-brand-600 hover:bg-brand-700 text-white text-xs font-semibold transition">+ New Chat</button>
        </div>
        <input id="convSearch" type="search" placeholder="Search conversations, users, or messages..."
               class="w-full rounded-xl border border-slate-300 bg-slate-50 px-3 py-2 text-xs vm-focus">
      </div>
      <div id="convList" class="flex-1 overflow-y-auto divide-y divide-slate-100">
        <div class="p-6 text-center text-xs text-slate-400">Loading conversations...</div>
      </div>
      <div id="msgSearchResults" class="hidden border-t border-slate-200 bg-white max-h-48 overflow-y-auto divide-y divide-slate-100"></div>
    </aside>

    <!-- Active Thread -->
    <section id="chatPane" class="hidden md:flex md:col-span-8 flex-col bg-[#f5f7fb]">
      <div id="chatHeader" class="h-16 px-4 border-b border-slate-200 bg-white flex items-center justify-between gap-3">
        <div class="flex items-center gap-3 min-w-0">
          <button type="button" id="mobileBackBtn" class="md:hidden px-2 py-1 rounded-lg bg-slate-100 text-xs font-semibold">&larr;</button>
          <div id="peerAvatar" class="w-9 h-9 rounded-full bg-brand-600 text-white text-xs font-bold flex items-center justify-center shrink-0">V</div>
          <div class="min-w-0">
            <div id="peerName" class="font-semibold text-sm text-slate-900 truncate">Select a conversation</div>
            <div id="peerStatus" class="text-[11px] text-slate-500">Private encrypted-in-transit messaging</div>
          </div>
        </div>
        <a href="<?= Security::e($__vmCommunity['telegram_contact_url']) ?>" target="_blank" rel="noopener noreferrer"
           class="hidden sm:inline-flex items-center gap-1.5 px-3 py-1.5 rounded-lg bg-sky-50 text-sky-700 text-xs font-semibold hover:bg-sky-100">
          Telegram <?= Security::e($__vmCommunity['telegram_contact_username']) ?>
        </a>
      </div>

      <div id="msgScroll" class="flex-1 overflow-y-auto p-4 space-y-2.5">
        <div class="text-center">
          <button type="button" id="loadOlderBtn" class="hidden px-3 py-1 rounded-full bg-white border border-slate-200 text-xs font-medium text-slate-600 hover:bg-slate-50 mb-2">Load older messages</button>
        </div>
        <div id="msgList" class="space-y-2.5">
          <div class="h-full flex items-center justify-center text-sm text-slate-400 py-16">Select or start a conversation to begin messaging.</div>
        </div>
      </div>

      <form id="sendForm" class="p-3 border-t border-slate-200 bg-white space-y-2" enctype="multipart/form-data">
        <div id="attachmentPreview" class="hidden text-xs bg-brand-50 text-brand-700 px-3 py-1.5 rounded-lg flex items-center justify-between">
          <span id="attachmentName"></span>
          <button type="button" id="clearAttBtn" class="font-bold hover:text-rose-600">&times;</button>
        </div>
        <div id="chatError" class="hidden text-xs text-rose-700 bg-rose-50 px-3 py-1.5 rounded-lg"></div>
        <div class="flex items-end gap-2">
          <label for="attInput" aria-label="Attach image, PDF, or file"
                 class="w-10 h-10 rounded-xl border border-slate-300 bg-slate-50 hover:bg-slate-100 flex items-center justify-center text-slate-600 cursor-pointer shrink-0">
            <svg class="w-5 h-5" fill="none" stroke="currentColor" stroke-width="2" viewBox="0 0 24 24"><path stroke-linecap="round" stroke-linejoin="round" d="M15.172 7l-6.586 6.586a2 2 0 102.828 2.828l6.414-6.586a4 4 0 00-5.656-5.656l-6.415 6.585a6 6 0 108.486 8.486L20.5 13"/></svg>
          </label>
          <input id="attInput" name="attachment" type="file" accept=".jpg,.jpeg,.png,.webp,.gif,.pdf,.txt,.doc,.docx,.zip" class="hidden">
          <textarea id="msgInput" rows="1" placeholder="Write a message..." disabled
                    class="flex-1 rounded-xl border border-slate-300 px-3.5 py-2.5 text-sm resize-none max-h-28 vm-focus disabled:bg-slate-100"></textarea>
          <button id="sendBtn" type="submit" disabled
                  class="px-5 h-10 rounded-xl bg-brand-600 hover:bg-brand-700 text-white text-sm font-semibold disabled:opacity-40 transition shrink-0">Send</button>
        </div>
      </form>
    </section>
  </div>
</div>

<!-- New Conversation Modal -->
<div id="newChatModal" class="hidden fixed inset-0 z-50 bg-slate-900/50 flex items-center justify-center p-4">
  <div class="bg-white rounded-2xl max-w-md w-full p-5 shadow-2xl space-y-3">
    <div class="flex items-center justify-between">
      <h2 class="font-display font-bold text-lg">Start New Conversation</h2>
      <button type="button" id="closeModalBtn" class="text-slate-400 hover:text-slate-700 text-xl font-bold">&times;</button>
    </div>
    <input id="userSearch" type="search" placeholder="Search instructors, admins, or peers..."
           class="w-full rounded-xl border border-slate-300 px-3 py-2 text-sm vm-focus">
    <div id="userList" class="max-h-64 overflow-y-auto divide-y divide-slate-100 border border-slate-100 rounded-xl"></div>
  </div>
</div>

<script>
(() => {
  const ME_ID = <?= (int) $user['id'] ?>;
  const CSRF = <?= json_encode($__vmCsrf) ?>;
  let activeConvId = 0;
  let maxMsgId = 0;
  let minMsgId = 0;

  const convPane = document.getElementById('convPane');
  const chatPane = document.getElementById('chatPane');
  const convList = document.getElementById('convList');
  const msgList = document.getElementById('msgList');
  const msgScroll = document.getElementById('msgScroll');
  const loadOlderBtn = document.getElementById('loadOlderBtn');
  const msgInput = document.getElementById('msgInput');
  const sendBtn = document.getElementById('sendBtn');
  const attInput = document.getElementById('attInput');
  const chatError = document.getElementById('chatError');

  function showError(msg) {
    chatError.textContent = msg;
    chatError.classList.toggle('hidden', !msg);
  }

  function makeRoleLabel(role) {
    const map = { super_admin: 'Super Admin', administrator: 'Admin', teacher: 'Instructor', registrar: 'Registrar', finance_officer: 'Finance', student: 'Student' };
    return map[String(role || '').toLowerCase()] || 'User';
  }

  function buildMessageBubble(m) {
    const mine = Number(m.sender_id) === ME_ID;
    const row = document.createElement('div');
    row.className = 'flex ' + (mine ? 'justify-end' : 'justify-start');
    row.dataset.msgId = m.id;

    const bubble = document.createElement('div');
    bubble.className = 'max-w-[78%] rounded-2xl px-3.5 py-2.5 shadow-sm text-sm ' + (mine ? 'bg-brand-600 text-white rounded-br-sm' : 'bg-white text-slate-900 border border-slate-200 rounded-bl-sm');

    if (!mine) {
      const sender = document.createElement('div');
      sender.className = 'text-[11px] font-bold text-brand-600 mb-0.5';
      sender.textContent = `${m.sender_name} • ${makeRoleLabel(m.sender_role)}`;
      bubble.appendChild(sender);
    }

    const body = document.createElement('div');
    body.className = 'whitespace-pre-wrap break-words';
    body.textContent = m.body;
    bubble.appendChild(body);

    (m.attachments || []).forEach(att => {
      const link = document.createElement('a');
      link.href = `/download.php?type=chat&id=${encodeURIComponent(att.id)}`;
      link.target = '_blank';
      link.rel = 'noopener noreferrer';
      link.className = 'mt-2 inline-flex items-center gap-1.5 text-xs underline px-2.5 py-1.5 rounded-lg ' + (mine ? 'bg-white/15 text-white' : 'bg-slate-100 text-slate-800');
      link.textContent = `📎 ${att.file_name} (${Math.max(1, Math.round(Number(att.size_bytes) / 1024))} KB)`;
      bubble.appendChild(link);
    });

    const meta = document.createElement('div');
    meta.className = 'text-[10px] mt-1 flex items-center justify-end gap-1 ' + (mine ? 'text-indigo-200' : 'text-slate-400');
    const timeText = String(m.created_at || '').slice(11, 16) || '';
    meta.textContent = timeText + (mine ? (Number(m.read_by_peer) > 0 ? ' ✓✓' : ' ✓') : '');
    bubble.appendChild(meta);

    row.appendChild(bubble);
    return row;
  }

  async function loadConversations() {
    const q = document.getElementById('convSearch').value.trim();
    const res = await fetch(`/api/chat_api.php?action=list_conversations&q=${encodeURIComponent(q)}`);
    const data = await res.json();
    if (!data.ok) return;
    convList.innerHTML = '';
    if (data.conversations.length === 0) {
      convList.innerHTML = '<div class="p-6 text-center text-xs text-slate-400">No conversations yet. Click + New Chat to message an instructor or admin.</div>';
      return;
    }
    data.conversations.forEach(c => {
      const btn = document.createElement('button');
      btn.type = 'button';
      btn.className = 'w-full text-left p-3.5 hover:bg-white transition flex items-center gap-3 ' + (Number(c.id) === activeConvId ? 'bg-brand-50 border-l-4 border-brand-600' : '');
      const av = document.createElement('div');
      av.className = 'relative w-10 h-10 rounded-full bg-brand-600 text-white text-sm font-bold flex items-center justify-center shrink-0';
      av.textContent = String(c.peer_name || c.topic || 'V').charAt(0).toUpperCase();
      if (Number(c.peer_online) === 1) {
        const dot = document.createElement('span');
        dot.className = 'absolute bottom-0 right-0 w-3 h-3 rounded-full bg-emerald-500 ring-2 ring-white';
        av.appendChild(dot);
      }
      const info = document.createElement('div');
      info.className = 'min-w-0 flex-1';
      const top = document.createElement('div');
      top.className = 'flex items-center justify-between gap-2';
      const nm = document.createElement('span');
      nm.className = 'font-semibold text-sm text-slate-900 truncate';
      nm.textContent = c.peer_name || c.topic;
      const badge = document.createElement('span');
      if (Number(c.unread_count) > 0) {
        badge.className = 'bg-brand-600 text-white text-[10px] font-bold px-1.5 py-0.5 rounded-full';
        badge.textContent = String(c.unread_count);
      }
      top.append(nm, badge);
      const sub = document.createElement('div');
      sub.className = 'text-xs text-slate-500 truncate';
      sub.textContent = c.last_message || makeRoleLabel(c.peer_role);
      info.append(top, sub);
      btn.append(av, info);
      btn.addEventListener('click', () => openConversation(c));
      convList.appendChild(btn);
    });
  }

  async function openConversation(c) {
    activeConvId = Number(c.id);
    maxMsgId = 0; minMsgId = 0;
    document.getElementById('peerAvatar').textContent = String(c.peer_name || c.topic || 'V').charAt(0).toUpperCase();
    document.getElementById('peerName').textContent = c.peer_name || c.topic;
    document.getElementById('peerStatus').textContent = (Number(c.peer_online) === 1 ? 'Online • ' : 'Offline • ') + makeRoleLabel(c.peer_role);
    msgInput.disabled = false; sendBtn.disabled = false;
    convPane.classList.add('hidden', 'md:flex');
    chatPane.classList.remove('hidden');
    chatPane.classList.add('flex');

    const res = await fetch(`/api/chat_api.php?action=list_messages&conversation_id=${activeConvId}`);
    const data = await res.json();
    msgList.innerHTML = '';
    if (data.ok && data.messages.length > 0) {
      minMsgId = Number(data.messages[0].id);
      maxMsgId = Number(data.messages[data.messages.length - 1].id);
      data.messages.forEach(m => msgList.appendChild(buildMessageBubble(m)));
      loadOlderBtn.classList.toggle('hidden', data.messages.length < 40);
      msgScroll.scrollTop = msgScroll.scrollHeight;
    } else {
      loadOlderBtn.classList.add('hidden');
    }
    await fetch('/api/chat_api.php?action=mark_read', {
      method: 'POST',
      headers: { 'Content-Type': 'application/json', 'X-CSRF-Token': CSRF },
      body: JSON.stringify({ csrf_token: CSRF, conversation_id: activeConvId })
    });
    loadConversations();
  }

  async function pollNewMessages() {
    if (activeConvId <= 0) return;
    const res = await fetch(`/api/chat_api.php?action=list_messages&conversation_id=${activeConvId}&after_id=${maxMsgId}`);
    const data = await res.json();
    if (data.ok && data.messages.length > 0) {
      data.messages.forEach(m => {
        if (!msgList.querySelector(`[data-msg-id="${m.id}"]`)) {
          msgList.appendChild(buildMessageBubble(m));
          maxMsgId = Math.max(maxMsgId, Number(m.id));
        }
      });
      msgScroll.scrollTop = msgScroll.scrollHeight;
      fetch('/api/chat_api.php?action=mark_read', {
        method: 'POST',
        headers: { 'Content-Type': 'application/json', 'X-CSRF-Token': CSRF },
        body: JSON.stringify({ csrf_token: CSRF, conversation_id: activeConvId })
      });
    }
  }

  loadOlderBtn.addEventListener('click', async () => {
    if (activeConvId <= 0 || minMsgId <= 0) return;
    const res = await fetch(`/api/chat_api.php?action=list_messages&conversation_id=${activeConvId}&before_id=${minMsgId}`);
    const data = await res.json();
    if (data.ok && data.messages.length > 0) {
      const first = msgList.firstChild;
      data.messages.forEach(m => msgList.insertBefore(buildMessageBubble(m), first));
      minMsgId = Number(data.messages[0].id);
      loadOlderBtn.classList.toggle('hidden', data.messages.length < 40);
    } else {
      loadOlderBtn.classList.add('hidden');
    }
  });

  document.getElementById('sendForm').addEventListener('submit', async (e) => {
    e.preventDefault();
    if (activeConvId <= 0) return;
    showError('');
    const fd = new FormData();
    fd.append('action', 'send_message');
    fd.append('csrf_token', CSRF);
    fd.append('conversation_id', String(activeConvId));
    fd.append('body', msgInput.value);
    if (attInput.files && attInput.files[0]) {
      fd.append('attachment', attInput.files[0]);
    }
    sendBtn.disabled = true;
    try {
      const res = await fetch('/api/chat_api.php', { method: 'POST', body: fd });
      const data = await res.json();
      if (!data.ok) {
        showError(data.error || 'Could not send message.');
        return;
      }
      msgInput.value = '';
      attInput.value = '';
      document.getElementById('attachmentPreview').classList.add('hidden');
      if (data.message && !msgList.querySelector(`[data-msg-id="${data.message.id}"]`)) {
        msgList.appendChild(buildMessageBubble(data.message));
        maxMsgId = Math.max(maxMsgId, Number(data.message.id));
        msgScroll.scrollTop = msgScroll.scrollHeight;
      }
      loadConversations();
    } catch {
      showError('Network error while sending message.');
    } finally {
      sendBtn.disabled = false;
    }
  });

  attInput.addEventListener('change', () => {
    const file = attInput.files && attInput.files[0];
    document.getElementById('attachmentPreview').classList.toggle('hidden', !file);
    if (file) document.getElementById('attachmentName').textContent = file.name;
  });
  document.getElementById('clearAttBtn').addEventListener('click', () => {
    attInput.value = '';
    document.getElementById('attachmentPreview').classList.add('hidden');
  });
  document.getElementById('mobileBackBtn').addEventListener('click', () => {
    convPane.classList.remove('hidden');
    chatPane.classList.add('hidden');
  });
  let searchTimer = null;
  document.getElementById('convSearch').addEventListener('input', () => {
    clearTimeout(searchTimer);
    searchTimer = setTimeout(async () => {
      await loadConversations();
      const q = document.getElementById('convSearch').value.trim();
      const box = document.getElementById('msgSearchResults');
      if (q.length < 2) {
        box.classList.add('hidden');
        box.innerHTML = '';
        return;
      }
      const res = await fetch(`/api/chat_api.php?action=search_messages&q=${encodeURIComponent(q)}`);
      const data = await res.json();
      box.innerHTML = '';
      if (!data.ok || !data.results || data.results.length === 0) {
        box.classList.add('hidden');
        return;
      }
      const hdr = document.createElement('div');
      hdr.className = 'px-3 py-1.5 text-[10px] font-bold uppercase tracking-wider text-slate-400 bg-slate-50';
      hdr.textContent = `Matching Messages (${data.results.length})`;
      box.appendChild(hdr);
      data.results.forEach(r => {
        const b = document.createElement('button');
        b.type = 'button';
        b.className = 'w-full text-left px-3 py-2 hover:bg-brand-50 text-xs';
        const t = document.createElement('div');
        t.className = 'font-semibold text-slate-800 truncate';
        t.textContent = `${r.sender_name} • ${r.topic}`;
        const p = document.createElement('div');
        p.className = 'text-slate-500 truncate';
        p.textContent = r.body;
        b.append(t, p);
        b.addEventListener('click', () => openConversation({ id: r.conversation_id, peer_name: r.topic, peer_role: '', peer_online: 0 }));
        box.appendChild(b);
      });
      box.classList.remove('hidden');
    }, 250);
  });

  // New chat modal
  const modal = document.getElementById('newChatModal');
  async function loadUsers() {
    const q = document.getElementById('userSearch').value.trim();
    const res = await fetch(`/api/chat_api.php?action=list_users&q=${encodeURIComponent(q)}`);
    const data = await res.json();
    const ul = document.getElementById('userList');
    ul.innerHTML = '';
    (data.users || []).forEach(u => {
      const btn = document.createElement('button');
      btn.type = 'button';
      btn.className = 'w-full text-left px-3.5 py-2.5 hover:bg-slate-50 flex items-center justify-between text-sm';
      const left = document.createElement('span');
      left.textContent = u.full_name;
      left.className = 'font-medium text-slate-900';
      const right = document.createElement('span');
      right.className = 'text-xs text-slate-500';
      right.textContent = makeRoleLabel(u.role) + (Number(u.is_online) === 1 ? ' • Online' : '');
      btn.append(left, right);
      btn.addEventListener('click', async () => {
        const sr = await fetch('/api/chat_api.php?action=start_conversation', {
          method: 'POST',
          headers: { 'Content-Type': 'application/json', 'X-CSRF-Token': CSRF },
          body: JSON.stringify({ csrf_token: CSRF, peer_id: Number(u.id), topic: u.full_name })
        });
        const sd = await sr.json();
        if (sd.ok) {
          modal.classList.add('hidden');
          await loadConversations();
          openConversation({ id: sd.conversation_id, peer_name: u.full_name, peer_role: u.role, peer_online: u.is_online });
        }
      });
      ul.appendChild(btn);
    });
  }
  document.getElementById('newChatBtn').addEventListener('click', () => { modal.classList.remove('hidden'); loadUsers(); });
  document.getElementById('closeModalBtn').addEventListener('click', () => modal.classList.add('hidden'));
  document.getElementById('userSearch').addEventListener('input', loadUsers);

  loadConversations();
  setInterval(pollNewMessages, 3000);
  setInterval(loadConversations, 10000);
})();
</script>
<?php require_once __DIR__ . '/includes/footer.php'; ?>
