'use strict';

/* NgodeAI chat UI — provider utama ngodeai.net, model selector (fetch +
 * filter free/paid), dot status real-time (latensi), kecepatan respons. */

const $ = (sel) => document.querySelector(sel);

const Native = {
  available: typeof window.NgodeAI !== 'undefined' && !!window.NgodeAI.sendPrompt,
  call(method, ...args) {
    if (!this.available) return null;
    try { return window.NgodeAI[method](...args); } catch (e) { return null; }
  },
  json(method, ...args) {
    const raw = this.call(method, ...args);
    if (!raw) return null;
    try { return JSON.parse(raw); } catch (e) { return { ok: false, error: 'respons bridge tak valid' }; }
  },
};

const state = {
  provider: 'ngodeai',
  model: 'ngodeai/deepseek-v4-pro',
  projectDir: '/sdcard',
  models: [],
  filter: 'all',
  latency: null,
  lastOk: false,
};

const chatEl = $('#chat');
const messagesEl = $('#messages');

function setDot(el, ok) {
  if (!el) return;
  el.classList.remove('green', 'red');
  el.classList.add(ok ? 'green' : 'red');
}

function setStatusText(text, ok) {
  $('#status-text').textContent = text;
  setDot($('#status-dot'), ok);
}

let pingTimer = null;

function pingNow() {
  if (!Native.available) { setStatusText('mode mock', false); return; }
  const st = Native.json('pingProvider');
  state.lastOk = !!(st && st.ok);
  state.latency = st && st.ok ? st.ms : null;
  const t = $('#latency-text');
  if (t) {
    t.textContent = state.lastOk ? (state.latency + ' ms') : ((st && st.error) || 'gagal');
    setDot($('#dot-settings'), state.lastOk);
  }
  setStatusText(state.lastOk ? ('ngodeai.net \u00b7 ' + state.latency + ' ms') : 'ngodeai.net \u00b7 offline', state.lastOk);
  renderModelHint();
}

function startPingLoop() {
  if (pingTimer) clearInterval(pingTimer);
  pingNow();
  pingTimer = setInterval(pingNow, 30000);
}

function fillModelSelect(keepSelected) {
  const sel = $('#set-model');
  if (!sel) return;
  const keep = keepSelected || state.model;
  sel.innerHTML = '';
  const list = state.models.filter(function (m) {
    if (state.filter === 'all') return true;
    return state.filter === 'free' ? m.free : !m.free;
  });
  for (const m of list) {
    const o = document.createElement('option');
    o.value = m.id;
    const badge = m.free ? ' [free]' : (' [$' + Number(m.costIn).toFixed(2) + '/M]');
    o.textContent = m.name + ' \u00b7 ' + m.plan + badge;
    sel.appendChild(o);
  }
  if (keep && Array.prototype.some.call(sel.options, function (o) { return o.value === keep; })) {
    sel.value = keep;
  }
}

function renderModelHint() {
  const nameEl = $('#model-hint-name');
  const metaEl = $('#model-hint-meta');
  if (!nameEl || !metaEl) return;
  const m = state.models.find(function (x) { return x.id === state.model; });
  nameEl.textContent = m ? m.name : state.model;
  metaEl.textContent = m
    ? (m.plan + ' \u00b7 ' + (m.free ? 'free' : ('$' + Number(m.costIn).toFixed(2) + '/M in')) + ' \u00b7 ctx ' + Math.round(m.ctx / 1024) + 'k')
    : 'isi API key di \u2699\ufe0f untuk memuat model';
  setDot($('#model-dot'), state.lastOk);
}

function bridgeCallAsync(method) {
  return new Promise(function (resolve) {
    setTimeout(function () {
      try {
        const raw = Native.call(method);
        resolve(raw ? JSON.parse(raw) : { ok: false, error: 'bridge tidak tersedia' });
      } catch (e) { resolve({ ok: false, error: String(e) }); }
    }, 30);
  });
}

async function loadModels() {
  const btn = $('#btn-reload-models');
  if (btn) btn.classList.add('spin');
  try {
    const res = await bridgeCallAsync('fetchModels');
    if (res && res.ok && Array.isArray(res.models)) {
      state.models = res.models.filter(function (m) { return m.active; })
        .sort(function (a, b) {
          if (a.free !== b.free) return a.free ? -1 : 1;
          return a.name.localeCompare(b.name);
        });
      fillModelSelect();
      renderModelHint();
      const t = $('#latency-text');
      if (t && state.models.length) t.textContent = state.models.length + ' model dimuat';
    } else {
      const t = $('#latency-text');
      if (t) t.textContent = (res && res.error) || 'gagal memuat model';
    }
  } finally {
    if (btn) btn.classList.remove('spin');
  }
}

function escapeHtml(s) {
  return s.replace(/[&<>"']/g, function (c) {
    return { '&': '&amp;', '<': '&lt;', '>': '&gt;', '"': '&quot;', "'": '&#39;' }[c];
  });
}

function renderMarkdown(src) {
  let html = escapeHtml(src);
  const blocks = [];
  html = html.replace(/```([\w+-]*)\n?([\s\S]*?)```/g, function (_, lang, code) {
    blocks.push({ lang: lang, code: code });
    return '\u0000B' + (blocks.length - 1) + '\u0000';
  });
  html = html.replace(/`([^`\n]+)`/g, '<code>$1</code>');
  html = html.replace(/^### (.*)$/gm, '<h3>$1</h3>')
    .replace(/^## (.*)$/gm, '<h2>$1</h2>')
    .replace(/^# (.*)$/gm, '<h1>$1</h1>')
    .replace(/\*\*([^*\n]+)\*\*/g, '<strong>$1</strong>')
    .replace(/(^|\s)\*([^*\n]+)\*(?=\s|$)/g, '$1<em>$2</em>')
    .replace(/^\s*[-*] (.*)$/gm, '<li>$1</li>')
    .replace(/^\s*\d+\. (.*)$/gm, '<li>$1</li>');
  html = html.split(/\n{2,}/).map(function (p) {
    return /^<(h\d|li|ul|blockquote)/.test(p.trim()) ? p : '<p>' + p.trim() + '</p>';
  }).join('\n');
  html = html.replace(/(<li>[\s\S]*?<\/li>)(?!\s*<li>)/g, '<ul>$1</ul>');
  html = html.replace(/\u0000B(\d+)\u0000/g, function (_, i) {
    const b = blocks[Number(i)];
    const btn = '<button class="codecopy" data-code="' + encodeURIComponent(b.code) + '">salin</button>';
    return '<pre><code>' + b.code + '</code></pre>' + btn;
  });
  return html;
}

function addMsg(role, text, cls) {
  const wrap = document.createElement('div');
  wrap.className = ('msg ' + role + ' ' + (cls || '')).trim();
  const who = document.createElement('div');
  who.className = 'who';
  who.textContent = role === 'user' ? 'Anda' : (role === 'error' ? 'Galat' : 'NgodeAI');
  const bubble = document.createElement('div');
  bubble.className = 'bubble';
  bubble.innerHTML = renderMarkdown(text);
  const foot = document.createElement('div');
  foot.className = 'msg-foot';
  wrap.append(who, bubble, foot);
  messagesEl.appendChild(wrap);
  chatEl.scrollTop = chatEl.scrollHeight;
  return bubble;
}

let busy = false;
let currentPending = null;

function setBusy(on) {
  busy = on;
  $('#btn-send').disabled = on;
  $('#btn-cancel').classList.toggle('hidden', !on);
}

function send(text) {
  const prompt = text.trim();
  if (!prompt || busy) return;
  addMsg('user', prompt);
  const inputEl = $('#input');
  inputEl.value = '';
  inputEl.style.height = 'auto';
  setBusy(true);
  const pending = addMsg('assistant', 'mengetik\u2026', 'pending');
  if (!Native.available) {
    setTimeout(function () {
      pending.innerHTML = renderMarkdown('**[mock]** Kamu berkata: "' + prompt + '"');
      pending.closest('.msg').classList.remove('pending');
      setBusy(false);
    }, 400);
    return;
  }
  Native.call('sendPrompt', JSON.stringify({ prompt: prompt, projectDir: state.projectDir }));
  currentPending = pending;
}

window.addEventListener('ngodeai:response', function (ev) {
  const d = ev.detail || {};
  const bubble = currentPending;
  if (bubble) {
    if (d.ok) {
      bubble.innerHTML = renderMarkdown(d.output || '(tanpa keluaran)');
      const foot = bubble.parentElement && bubble.parentElement.querySelector('.msg-foot');
      if (foot && d.ms) {
        const secs = d.ms / 1000;
        const cps = secs > 0 ? (d.output || '').length / secs : 0;
        foot.textContent = '\u23f1 ' + secs.toFixed(1) + ' s \u00b7 ' + cps.toFixed(1) + ' ch/s';
      }
    } else {
      bubble.innerHTML = renderMarkdown('Galat: ' + (d.error || '?'));
      bubble.closest('.msg').classList.add('error');
    }
    bubble.closest('.msg').classList.remove('pending');
    currentPending = null;
  }
  setBusy(false);
  pingNow();
});

const inputEl2 = $('#input');
inputEl2.addEventListener('input', function () {
  inputEl2.style.height = 'auto';
  inputEl2.style.height = Math.min(inputEl2.scrollHeight, 140) + 'px';
});
inputEl2.addEventListener('keydown', function (e) {
  if (e.key === 'Enter' && !e.shiftKey) { e.preventDefault(); send(inputEl2.value); }
});
$('#btn-send').addEventListener('click', function () { send(inputEl2.value); });
$('#btn-cancel').addEventListener('click', function () {
  Native.call('cancel');
  if (currentPending) {
    currentPending.innerHTML = renderMarkdown('_(dihentikan)_');
    currentPending.closest('.msg').classList.remove('pending');
    currentPending = null;
  }
  setBusy(false);
});

document.querySelectorAll('.hint[data-fill]').forEach(function (b) {
  b.addEventListener('click', function () { send(b.dataset.fill); });
});
$('#model-hint').addEventListener('click', function () { openSettings(); });
$('#btn-clear').addEventListener('click', function () {
  messagesEl.innerHTML = '';
  $('#welcome').style.display = '';
});

const KEY_FIELDS = {
  ngodeai: 'NGODEAI_API_KEY',
  anthropic: 'ANTHROPIC_API_KEY',
  openai: 'OPENAI_API_KEY',
  gemini: 'GEMINI_API_KEY',
  custom: 'CUSTOM_API_KEY',
};

function openSettings() {
  $('#set-provider').value = state.provider;
  $('#set-model').value = state.model;
  $('#set-projectdir').value = state.projectDir;
  const st = Native.json('loadSettings');
  if (st && st.ok) {
    $('#set-key').value = st.settings[KEY_FIELDS[state.provider]] || '';
  }
  $('#settings-modal').classList.remove('hidden');
  pingNow();
}

function saveSettings() {
  state.provider = $('#set-provider').value;
  state.model = $('#set-model').value;
  state.projectDir = $('#set-projectdir').value.trim() || '/sdcard';
  const payload = {
    provider: state.provider,
    model: state.model,
    projectDir: state.projectDir,
  };
  payload[KEY_FIELDS[state.provider]] = $('#set-key').value.trim();
  if (state.provider === 'ngodeai') {
    payload.NGODEAI_BASE_URL = 'https://llm.ngodeai.net/v1';
  }
  Native.json('saveSettings', JSON.stringify(payload));
  $('#settings-modal').classList.add('hidden');
  addMsg('system', 'Pengaturan disimpan.');
  startPingLoop();
  loadModels();
}

$('#btn-settings').addEventListener('click', openSettings);
$('#btn-settings-cancel').addEventListener('click', function () {
  $('#settings-modal').classList.add('hidden');
});
$('#btn-settings-save').addEventListener('click', saveSettings);
$('#btn-ping').addEventListener('click', pingNow);
$('#btn-reload-models').addEventListener('click', loadModels);
document.querySelectorAll('.chip').forEach(function (c) {
  c.addEventListener('click', function () {
    document.querySelectorAll('.chip').forEach(function (x) { x.classList.remove('active'); });
    c.classList.add('active');
    state.filter = c.dataset.filter;
    fillModelSelect();
  });
});
$('#set-provider').addEventListener('change', function () {
  const st = Native.json('loadSettings');
  const p = $('#set-provider').value;
  if (st && st.ok) $('#set-key').value = st.settings[KEY_FIELDS[p]] || '';
});

(function init() {
  const st = Native.json('loadSettings');
  if (st && st.ok) {
    state.provider = st.settings.provider || state.provider;
    state.model = st.settings.model || state.model;
    state.projectDir = st.settings.projectDir || state.projectDir;
  }
  fillModelSelect();
  renderModelHint();
  loadModels();
  startPingLoop();
})();
