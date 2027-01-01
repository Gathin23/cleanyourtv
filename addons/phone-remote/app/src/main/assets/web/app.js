'use strict';
const $ = id => document.getElementById(id);
const pages = ['remote', 'pair', 'install', 'offline'];
let stay = false, state = {}, source = 0;

function show(id) {
  if (id !== 'remote') document.querySelectorAll('dialog[open]').forEach(d => d.close());
  for (const p of pages) $(p).hidden = p !== id;
}

async function api(name, arg) {
  const stop = new AbortController(), t = setTimeout(() => stop.abort(), 20000);
  try {
    const r = await fetch('/api/' + name, arg === undefined ? {signal: stop.signal} : {
      method: 'POST', signal: stop.signal,
      headers: {'Content-Type': 'application/json'}, body: JSON.stringify(arg)});
    return {status: r.status, body: await r.json()};
  } catch {
    return {status: 0, body: {}};
  } finally {
    clearTimeout(t);
  }
}

// Presses go out one at a time, in order.
let line = Promise.resolve(), waiting = 0;
function send(name, arg) {
  waiting++;
  const job = line.then(() => api(name, arg));
  line = job.then(r => { waiting--; result(r); });
  return job;
}

let noteTimer;
function note(text) {
  $('note').textContent = text;
  clearTimeout(noteTimer);
  if (text) noteTimer = setTimeout(() => { $('note').textContent = ''; }, 4000);
}

function result(r) {
  if (r.status === 0) show('offline');
  else if (r.status === 401) refresh();
  else if (r.status === 409) note('הטלוויזיה לא ביצעה את הפעולה. אפשר לנסות שוב.');
}

async function refresh() {
  const r = await api('state');
  if (r.status === 0) return show('offline');
  if (!r.body.paired) {
    const ios = /iPhone|iPad/.test(navigator.userAgent);
    return show(ios && !navigator.standalone && !stay ? 'install' : 'pair');
  }
  state = r.body;
  show('remote');
  $('brightBox').hidden = state.backlight < 0;
  if (state.backlight >= 0 && !dragging) paint(Math.max(5, state.backlight));
  shareText();
  if ($('type').open) typeText();
}

// Buttons
function pick(n) {
  source = n;
  document.querySelectorAll('[data-source]').forEach(b => b.setAttribute('aria-checked', String(+b.dataset.source === n)));
}
document.querySelectorAll('[data-source]').forEach(b => b.onclick = async () => {
  const n = +b.dataset.source, before = source;
  pick(n);
  const r = await (n ? send('input', {hdmi: n}) : send('key', {key: 'home'}));
  if (r.status !== 200) pick(before);
});

document.querySelectorAll('[data-key]').forEach(b => {
  const key = b.dataset.key;
  let wait, every;
  const press = () => {
    send('key', {key});
    if (key === 'home') pick(0);
  };
  const up = () => { clearTimeout(wait); clearInterval(every); b.classList.remove('held'); };
  if (b.hasAttribute('data-repeat')) {
    b.addEventListener('pointerdown', e => {
      if (e.button) return;
      b.classList.add('held');
      press();
      wait = setTimeout(() => { every = setInterval(() => { if (waiting < 2) press(); }, 120); }, 420);
    });
    for (const e of ['pointerup', 'pointercancel', 'pointerleave']) b.addEventListener(e, up);
    window.addEventListener('blur', up);
    b.addEventListener('click', e => { if (e.detail === 0) press(); }); // keyboard and VoiceOver
  } else {
    b.addEventListener('click', press);
  }
});
document.addEventListener('contextmenu', e => { if (!e.target.closest('input,textarea')) e.preventDefault(); });

// Brightness: the waves on the pad dim with the TV
let dragging = false, want = null, busy = false;
function paint(v) {
  $('bright').value = v;
  $('brightOut').textContent = v + '%';
  $('bright').setAttribute('aria-valuetext', v + '%');
  $('waves').style.opacity = 0.15 + 0.8 * v / 100;
}
async function flushBright() {
  if (busy) return;
  busy = true;
  while (want !== null) {
    const v = want;
    want = null;
    result(await api('backlight', {value: v}));
  }
  busy = false;
}
$('bright').oninput = e => { dragging = true; want = +e.target.value; paint(want); flushBright(); };
$('bright').onchange = () => { dragging = false; };

// Pairing
$('code').oninput = () => { $('pairErr').textContent = ''; };
$('pairForm').onsubmit = async e => {
  e.preventDefault();
  const code = $('code').value.replace(/\D/g, '');
  if (code.length !== 6) { $('pairErr').textContent = 'הקוד הוא בן 6 ספרות'; return; }
  const r = await api('pair', {code});
  if (r.status === 0) return show('offline');
  if (r.status !== 200) { $('pairErr').textContent = 'הקוד שגוי או שפג תוקפו. הקוד העדכני מופיע בטלוויזיה.'; return; }
  $('code').value = '';
  $('code').blur();
  refresh();
};
$('stay').onclick = () => { stay = true; refresh(); };
$('retry').onclick = refresh;

// Typing: send only what changed since the last request
let sent = '', typing = false;
function typeText() {
  $('typeNote').textContent = state.field ? 'הטקסט לא נשמר בטלפון או בטלוויזיה' : 'צריך לבחור בטלוויזיה שדה טקסט';
}
async function flushText() {
  if (typing) return;
  typing = true;
  while ($('type').open && sent !== $('text').value) {
    const a = [...sent], b = [...$('text').value], now = $('text').value;
    let i = 0;
    while (i < a.length && i < b.length && a[i] === b[i]) i++;
    const r = await api('text', {del: a.length - i, ins: b.slice(i).join('').slice(0, 1000)});
    if (r.status !== 200) {
      if (r.status === 409) $('typeNote').textContent = 'הטקסט לא נכנס. צריך לבחור בטלוויזיה שדה טקסט.';
      else result(r);
      sent = now;
      break;
    }
    sent = now;
  }
  typing = false;
}
$('openType').onclick = () => {
  sent = $('text').value = '';
  $('typeNote').textContent = '';
  $('type').showModal();
  $('text').focus(); // inside the tap, or iOS keeps its keyboard closed
  send('typing', {on: true}).then(() => setTimeout(refresh, 700));
};
$('text').oninput = flushText;
$('text').onkeydown = e => { if (e.key === 'Enter') { e.preventDefault(); $('tEnter').click(); } };
$('tDel').onclick = () => {
  if ($('text').value) { $('text').value = [...$('text').value].slice(0, -1).join(''); flushText(); }
  else send('text', {del: 1, ins: ''});
};
$('tEnter').onclick = () => { send('enter', {}); sent = $('text').value = ''; };
$('type').addEventListener('close', () => { sent = $('text').value = ''; send('typing', {on: false}); });

// Sharing
function shareText() {
  $('tvName').textContent = state.name || '';
  $('shareNote').textContent = state.cut ? 'מכשיר אחר ניסה להתחבר, ולכן השיתוף נסגר. אפשר להפעיל אותו שוב.'
    : !state.sharing ? 'השיתוף כבוי, ואף מכשיר לא יכול לשדר לטלוויזיה.'
    : state.connected ? 'מסך הטלפון משותף עכשיו.' : 'הטלוויזיה מוכנה. השיתוף נסגר לבד אם לא מתחברים תוך 5 דקות.';
  $('shareToggle').textContent = state.sharing ? 'סיום השיתוף' : 'הפעלת השיתוף';
}
$('openShare').onclick = () => { shareText(); $('share-sheet').showModal(); };
$('shareToggle').onclick = async () => {
  const on = !state.sharing;
  $('shareNote').textContent = on ? 'מכין את הטלוויזיה…' : 'סוגר את השיתוף…';
  const r = await send('share', {on});
  if (r.status === 200) Object.assign(state, {sharing: on, connected: false, cut: false});
  shareText();
  if (r.status === 409) $('shareNote').textContent = 'הטלוויזיה לא הצליחה לשנות את השיתוף. אפשר לנסות שוב.';
};

document.querySelectorAll('[data-close]').forEach(b => b.onclick = () => b.closest('dialog').close());
document.addEventListener('visibilitychange', () => { if (!document.hidden) refresh(); });
setInterval(() => { if (!document.hidden && $('pair').hidden && $('install').hidden) refresh(); }, 8000);
refresh();
