'use strict';

/* ============================================================================
 * NgodeAI chat UI — offline penuh (file://), berbicara dengan native via
 * window.NgodeAI (JavascriptInterface). Tanpa bridge (mis. dibuka di browser
 * desktop), modul mock di bawah yang menjawab — berguna untuk pengembangan UI.
 * ========================================================================== */

const $ = (sel) => document.querySelector(sel);

/* ---------------- bridge ---------------- */

const Native = {
  available: typeof window.NgodeAI !== 'undefined' && !!window.NgodeAI.sendPrompt,

  call(method, ...args) {
    if (!this.available) return null;
    try {
      return window.NgodeAI[method](...args);
      // Android mengevaluasi argumen via Java bridge; string JSON masuk apa adanya.
    } catch (e) {
      console.error('bridge error', method, e);
      return null;
    }
  },

  json(method, ...args) {
    const raw = this.call(method, ...args);
    if (!raw) return null;
    try { return JSON.parse(raw); } catch { return { ok: false, error: 'respons bridge tak valid' }; }
  },
};

/* ---------------- status runtime ---------------- */

function refreshRuntimeBadge() {
  const badge = $('#runtime-badge');
  const note = $('#welcome-note');
  const st = Native.json('isBootstrapped');
  if (!st) {
    badge.textContent = 'mode mock';
    note.textContent = 'Bridge native tidak tersedia — balasan dari mock lokal.';
    return;
  }
  badge.textContent = st.ready ? 'runtime siap' : (st.message || 'runtime belum terpasang');
}

/* ---------------- render chat ---------------- */

const chatEl = $('#chat');
const messagesEl = $('#messages');

function addMsg(role, text, cls = '') {
  const wrap = document.createElement('div');
  wrap.className = `msg ${role} ${cls}`.trim();
  const who = document.createElement('div');
  who.className = 'who';
  who.textContent = role === 'user' ? 'Anda' : role === 'error' ? 'Galat' : 'NgodeAI';
  const bubble = document.createElement('div');
  bubble.className = 'bubble';
  bubble.innerHTML = renderMarkdown(text);
  wrap.append(who, bubble);
  messagesEl.appendChild(wrap);
  chatEl.scrollTop = chatEl.scrollHeight;
  return bubble;
}

/* ---------------- markdown-lite ---------------- */

function escapeHtml(s) {
  return s.replace(/[&<>"']/g, (c) => ({ '&': '&amp;', '<': '&lt;', '>': '&gt;', '"': '&quot;', "'": '&#39;' }[c]));
}

function renderMarkdown(src) {
  let html = escapeHtml(src);

  // blok kode ```lang … ``` (termasuk ~~~) — proses duluan, sisakan placeholder
  const blocks = [];
  html = html.replace(/```([\w+-]*)\n([\s\S]*?)```/g, (_, lang, code) => {
    blocks.push({ lang, code });
    return `\x00B${blocks.length - 1}\x00`;
  });

  // inline code dulu sebelum format lain
  html = html.replace(/`([^`\n]+)`/g, '<code>$1</code>');

  // heading, bold, italic, list sederhana
  html = html.replace(/^### (.*)$/gm, '<h3>$1</h3>')
             .replace(/^## (.*)$/gm, '<h2>$1</h2>')
             .replace(/^# (.*)$/gm, '<h1>$1</h1>')
             .replace(/\*\*([^*\n]+)\*\*/g, '<strong>$1</strong>')
             .replace(/(^|\s)\*([^*\n]+)\*(?=\s|$)/g, '$1<em>$2</em>')
             .replace(/^\s*[-*] (.*)$/gm, '<li>$1</li>')
             .replace(/^\s*\d+\. (.*)$/gm, '<li>$1</li>');

  // paragraf: baris kosong memisahkan blok
  html = html.split(/\n{2,}/).map((p) =>
    /^<(h\d|li|pre|blockquote)/.test(p.trim()) ? p : `<p>${p.trim()}</p>`
  ).join('\n');

  // li menggantung dibungkus ul
  html = html.replace(/(<li>[\s\S]*?<\/li>)(?!\s*<li>)/g, '<ul>$1</ul>');

  // kembalikan blok kode dengan tombol salin
  html = html.replace(/\x00B(\d+)\x00/g, (_, i) => {
    const { lang, code } = blocks[Number(i)];
    const btn = `<button class="codecopy" data-code="${encodeURIComponent(code)}">salin</button>`;
    const label = lang ? `<div class="codelang">${escapeHtml(lang)}</div>` : '';
    return `${label}<pre><code>${code}</code></pre>${btn}`;
  });

  return html;
}

// delegasi klik tombol salin blok kode
document.addEventListener('click', (e) => {
  const btn = e.target.closest('.codecopy');
  if (!btn) return;
  const code = decodeURIComponent(btn.dataset.code || '');
  (navigator.clipboard ? navigator.clipboard.writeText(code) : Promise.reject())
    .then(() => { btn.textContent = 'tersalin ✓'; })
    .catch(() => {
      // fallback clipboard WebView
      const ta = document.createElement('textarea');
      ta.value = code; document.body.appendChild(ta); ta.select();
      try { document.execCommand('copy'); btn.textContent = 'tersalin ✓'; }
      catch { btn.textContent = 'gagal'; }
      ta.remove();
    });
  setTimeout(() => { btn.textContent = 'salin'; }, 1800);
});

/* ---------------- kirim prompt ---------------- */

let busy = false;

function setBusy(on) {
  busy = on;
  $('#btn-send').disabled = on;
  $('#btn-cancel').classList.toggle('hidden', !on);
}

function send(text) {
  const prompt = text.trim();
  if (!prompt || busy) return;

  addMsg('user', prompt);
  $('#input').value = '';
  $('#input').style.height = 'auto';
  setBusy(true);

  const pending = addMsg('assistant', 'mengetik…', 'pending');

  if (!Native.available) {
    // ---- mode mock (tanpa bridge) ----
    setTimeout(() => {
      pending.innerHTML = renderMarkdown(
        `**[mock]** Kamu berkata: "${prompt}"\n\n` +
        'Di APK asli, prompt ini diteruskan ke `ngodeai -p` di dalam Ubuntu proot.\n\n' +
        '```js\n// contoh blok kode\nconst salam = () => "halo";\n```'
      );
      pending.closest('.msg').classList.remove('pending');
      setBusy(false);
    }, 450);
    return;
  }

  Native.call('sendPrompt', JSON.stringify({ prompt, projectDir: state.projectDir }));

  // balasan datang via event DOM 'ngodeai:response' (di-dispatch native)
  currentPending = pending;
}

let currentPending = null;

window.addEventListener('ngodeai:response', (ev) => {
  const d = ev.detail || {};
  const bubble = currentPending;
  if (bubble) {
    bubble.innerHTML = renderMarkdown(d.ok ? (d.output || '(tanpa keluaran)') : `Galat: ${d.error}`);
    bubble.closest('.msg').classList.remove('pending');
    if (!d.ok) bubble.closest('.msg').classList.add('error');
    currentPending = null;
  }
  setBusy(false);
  refreshRuntimeBadge();
});

/* ---------------- composer ---------------- */

const inputEl = $('#input');
inputEl.addEventListener('input', () => {
  inputEl.style.height = 'auto';
  inputEl.style.height = Math.min(inputEl.scrollHeight, 140) + 'px';
});
inputEl.addEventListener('keydown', (e) => {
  if (e.key === 'Enter' && !e.shiftKey) { e.preventDefault(); send(inputEl.value); }
});
$('#btn-send').addEventListener('click', () => send(inputEl.value));
$('#btn-cancel').addEventListener('click', () => {
  Native.call('cancel');
  if (currentPending) {
    currentPending.innerHTML = renderMarkdown('_(dihentikan)_');
    currentPending.closest('.msg').classList.remove('pending');
    currentPending = null;
  }
  setBusy(false);
});

document.querySelectorAll('.hint').forEach((b) =>
  b.addEventListener('click', () => send(b.dataset.fill)));

$('#btn-clear').addEventListener('click', () => {
  messagesEl.innerHTML = '';
  $('#welcome').style.display = '';
});

/* ---------------- pengaturan ---------------- */

const state = { provider: 'anthropic', model: '', projectDir: '/sdcard' };

function openSettings() {
  $('#set-provider').value = state.provider;
  $('#set-model').value = state.model;
  $('#set-projectdir').value = state.projectDir;
  const st = Native.json('loadSettings');
  if (st && st.ok) {
    const keyMap = {
      anthropic: 'ANTHROPIC_API_KEY', openai: 'OPENAI_API_KEY', gemini: 'GEMINI_API_KEY',
    };
    $('#set-key').value = st.settings[keyMap[state.provider]] || '';
  }
  $('#settings-modal').classList.remove('hidden');
}

function saveSettings() {
  state.provider = $('#set-provider').value;
  state.model = $('#set-model').value;
  state.projectDir = $('#set-projectdir').value.trim() || '/sdcard';
  const keyMap = {
    anthropic: 'ANTHROPIC_API_KEY', openai: 'OPENAI_API_KEY', gemini: 'GEMINI_API_KEY',
  };
  const payload = {
    provider: state.provider,
    model: state.model,
    projectDir: state.projectDir,
    [keyMap[state.provider]]: $('#set-key').value.trim(),
  };
  Native.json('saveSettings', JSON.stringify(payload));

  // model dikirim sebagai env MODEL (CLI membaca config sendiri bila kosong)
  $('#settings-modal').classList.add('hidden');
  addMsg('system', 'Pengaturan disimpan.');
}

$('#btn-settings').addEventListener('click', openSettings);
$('#btn-settings-cancel').addEventListener('click', () => $('#settings-modal').classList.add('hidden'));
$('#btn-settings-save').addEventListener('click', saveSettings);

/* ---------------- init ---------------- */

refreshRuntimeBadge();
{
  const st = Native.json('loadSettings');
  if (st && st.ok) {
    state.provider = st.settings.provider || state.provider;
    state.model = st.settings.model || '';
    state.projectDir = st.settings.projectDir || state.projectDir;
  }
}
