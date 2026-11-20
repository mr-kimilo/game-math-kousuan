/**
 * 口算小达人 · 网页版
 * 逻辑移植自 Android 版（QuestionGenerator.kt / GameViewModel.kt）：
 * - 加减法：参与运算的数字与结果都不超过范围，减法不为负
 * - 乘除法：因数控制在 2..9（口诀范围），范围小时自动收窄
 * - 相邻题目不重复；每题限时，超时自动下一题
 * - 语音：speechSynthesis 朗读题目与结果；剩余 3/2/1 秒蜂鸣
 */

(() => {
  'use strict';

  const OPS = {
    ADD: { symbol: '+', label: '加法', read: '加' },
    SUB: { symbol: '−', label: '减法', read: '减' },
    MUL: { symbol: '×', label: '乘法', read: '乘' },
    DIV: { symbol: '÷', label: '除法', read: '除以' },
  };
  const OP_ORDER = ['ADD', 'SUB', 'MUL', 'DIV'];

  const SETTINGS_KEY = 'mq.settings';
  const RECORDS_KEY = 'mq.records';
  const FEEDBACK_MS = 900;

  const $ = (id) => document.getElementById(id);

  // ---------------------------------------------------------------- 状态

  const state = {
    settings: { operations: ['ADD', 'SUB'], range: 20, count: 10, seconds: 10, voice: true },
    questions: [],
    index: 0,
    input: '',
    streak: 0,
    bestStreak: 0,
    results: [],           // { correct, timedOut, elapsedMs }
    questionStart: 0,
    timerId: null,
    remainingMs: 0,
    lastBeepSec: null,
    locked: false,         // 反馈期间锁输入
  };

  // ---------------------------------------------------------------- 设置持久化

  function loadSettings() {
    try {
      const s = JSON.parse(localStorage.getItem(SETTINGS_KEY));
      if (s) Object.assign(state.settings, s);
    } catch { /* 忽略损坏数据 */ }
    if (!state.settings.operations.length) state.settings.operations = ['ADD'];
  }

  function saveSettings() {
    localStorage.setItem(SETTINGS_KEY, JSON.stringify(state.settings));
  }

  // ---------------------------------------------------------------- 出题（与安卓版 QuestionGenerator 一致）

  function randInt(min, maxIncl) {
    return min + Math.floor(Math.random() * (maxIncl - min + 1));
  }

  function nextQuestion(ops, range) {
    const op = ops[randInt(0, ops.length - 1)];
    const r = Math.max(2, range);
    switch (op) {
      case 'ADD': {
        const a = randInt(1, r - 1);
        const b = randInt(1, r - a);
        return { a, b, op };
      }
      case 'SUB': {
        const a = randInt(2, r);
        const b = randInt(1, a - 1);
        return { a, b, op };
      }
      case 'MUL': {
        const max = Math.max(2, Math.min(9, r));
        return { a: randInt(2, max), b: randInt(2, max), op };
      }
      case 'DIV': {
        const max = Math.max(2, Math.min(9, r));
        const divisor = randInt(2, max);
        const quotient = randInt(1, max);
        return { a: divisor * quotient, b: divisor, op };
      }
    }
  }

  function answerOf(q) {
    switch (q.op) {
      case 'ADD': return q.a + q.b;
      case 'SUB': return q.a - q.b;
      case 'MUL': return q.a * q.b;
      case 'DIV': return q.a / q.b;
    }
  }

  const questionText = (q) => `${q.a} ${OPS[q.op].symbol} ${q.b}`;
  const questionRead = (q) => `${q.a} ${OPS[q.op].read} ${q.b}`;

  function generateQuestions() {
    const { operations, range, count } = state.settings;
    const list = [];
    let prevText = null;
    for (let i = 0; i < count; i++) {
      let q = nextQuestion(operations, range);
      let guard = 0;
      while (prevText !== null && questionText(q) === prevText && guard < 12) {
        q = nextQuestion(operations, range);
        guard++;
      }
      prevText = questionText(q);
      list.push(q);
    }
    return list;
  }

  // ---------------------------------------------------------------- 语音 / 音效

  function speak(text) {
    if (!state.settings.voice || !('speechSynthesis' in window)) return;
    speechSynthesis.cancel();
    const u = new SpeechSynthesisUtterance(text);
    u.lang = 'zh-CN';
    u.rate = 1.0;
    speechSynthesis.speak(u);
  }

  let audioCtx = null;
  function beep(freq = 880, dur = 0.12) {
    try {
      audioCtx = audioCtx || new (window.AudioContext || window.webkitAudioContext)();
      const osc = audioCtx.createOscillator();
      const gain = audioCtx.createGain();
      osc.frequency.value = freq;
      gain.gain.setValueAtTime(0.15, audioCtx.currentTime);
      gain.gain.exponentialRampToValueAtTime(0.001, audioCtx.currentTime + dur);
      osc.connect(gain).connect(audioCtx.destination);
      osc.start();
      osc.stop(audioCtx.currentTime + dur);
    } catch { /* 音频不可用时静默 */ }
  }

  // ---------------------------------------------------------------- 界面切换

  function show(id) {
    for (const s of ['screen-setup', 'screen-play', 'screen-result']) {
      $(s).hidden = s !== id;
    }
  }

  // ---------------------------------------------------------------- 设置页

  function bindChips(containerId, attr, { multi = false, onChange } = {}) {
    const box = $(containerId);
    box.addEventListener('click', (e) => {
      const btn = e.target.closest('.chip');
      if (!btn) return;
      const val = btn.dataset[attr];
      if (multi) {
        btn.classList.toggle('on');
        const selected = [...box.querySelectorAll('.chip.on')].map((b) => b.dataset[attr]);
        // 至少保留一项
        if (selected.length === 0) {
          btn.classList.add('on');
          selected.push(val);
        }
        state.settings.operations = OP_ORDER.filter((op) => selected.includes(op));
      } else {
        box.querySelectorAll('.chip').forEach((b) => b.classList.toggle('on', b === btn));
        onChange(Number(val));
      }
      saveSettings();
    });
  }

  function syncSetupUI() {
    const s = state.settings;
    $('ops').querySelectorAll('.chip').forEach((b) => b.classList.toggle('on', s.operations.includes(b.dataset.op)));
    $('ranges').querySelectorAll('.chip').forEach((b) => b.classList.toggle('on', Number(b.dataset.range) === s.range));
    $('counts').querySelectorAll('.chip').forEach((b) => b.classList.toggle('on', Number(b.dataset.count) === s.count));
    $('seconds').querySelectorAll('.chip').forEach((b) => b.classList.toggle('on', Number(b.dataset.sec) === s.seconds));
    $('voice-on').checked = s.voice;
  }

  // ---------------------------------------------------------------- 游戏流程

  function startGame() {
    state.questions = generateQuestions();
    state.index = 0;
    state.results = [];
    state.streak = 0;
    state.bestStreak = 0;
    show('screen-play');
    askQuestion();
  }

  function askQuestion() {
    const q = state.questions[state.index];
    const s = state.settings;
    state.input = '';
    state.locked = false;
    state.questionStart = performance.now();
    state.remainingMs = s.seconds * 1000;
    state.lastBeepSec = null;

    $('play-progress').textContent = `第 ${state.index + 1}/${state.questions.length} 题`;
    $('play-streak').textContent = `🔥 连对 ${state.streak}`;
    $('question').textContent = `${questionText(q)} =`;
    $('answer').textContent = '?';
    $('feedback').textContent = '';
    $('feedback').className = 'feedback';

    const fill = $('timer-fill');
    fill.classList.remove('danger');
    fill.style.width = '100%';

    clearInterval(state.timerId);
    state.timerId = setInterval(tick, 100);
    speak(`${questionRead(q)} 等于几`);
  }

  function tick() {
    const s = state.settings;
    state.remainingMs -= 100;
    const totalMs = s.seconds * 1000;
    const frac = Math.max(0, state.remainingMs / totalMs);
    const fill = $('timer-fill');
    fill.style.width = `${frac * 100}%`;
    fill.classList.toggle('danger', frac <= 0.3);

    const secLeft = Math.ceil(state.remainingMs / 1000);
    if (secLeft <= 3 && secLeft >= 1 && state.lastBeepSec !== secLeft) {
      state.lastBeepSec = secLeft;
      beep();
    }
    if (state.remainingMs <= 0) finishQuestion(null, true);
  }

  function finishQuestion(inputValue, timedOut) {
    if (state.locked) return;
    state.locked = true;
    clearInterval(state.timerId);

    const q = state.questions[state.index];
    const elapsedMs = Math.round(performance.now() - state.questionStart);
    const correct = !timedOut && Number(state.input) === answerOf(q);
    state.results.push({ correct, timedOut, elapsedMs });

    if (correct) {
      state.streak += 1;
      state.bestStreak = Math.max(state.bestStreak, state.streak);
    } else {
      state.streak = 0;
    }

    const fb = $('feedback');
    if (timedOut) {
      fb.textContent = `⏰ 时间到，答案 ${answerOf(q)}`;
      fb.className = 'feedback bad';
      speak('时间到');
      beep(220, 0.3);
    } else if (correct) {
      fb.textContent = '✅ 正确';
      fb.className = 'feedback ok';
      speak('正确');
      beep(1320, 0.12);
    } else {
      fb.textContent = `❌ 错误，答案 ${answerOf(q)}`;
      fb.className = 'feedback bad';
      speak('错误');
      beep(220, 0.25);
    }

    setTimeout(() => {
      state.index += 1;
      if (state.index < state.questions.length) askQuestion();
      else finishGame();
    }, FEEDBACK_MS);
  }

  function submit() {
    if (state.locked || state.input === '') return;
    finishQuestion(Number(state.input), false);
  }

  // ---------------------------------------------------------------- 结算 / 记录

  function finishGame() {
    show('screen-result');
    const total = state.results.length;
    const correct = state.results.filter((r) => r.correct).length;
    const timeout = state.results.filter((r) => r.timedOut).length;
    const wrong = total - correct - timeout;
    const totalMs = state.results.reduce((s, r) => s + r.elapsedMs, 0);

    $('result-emoji').textContent = correct === total ? '🏆' : correct >= total * 0.6 ? '🎉' : '💪';
    $('r-correct').textContent = correct;
    $('r-wrong').textContent = wrong;
    $('r-timeout').textContent = timeout;
    $('r-accuracy').textContent = `${total ? Math.round((correct * 100) / total) : 0}%`;
    $('r-total-time').textContent = `${(totalMs / 1000).toFixed(1)}s`;
    $('r-avg').textContent = `${total ? (totalMs / total / 1000).toFixed(1) : 0}s`;
    $('r-streak').textContent = state.bestStreak;

    const s = state.settings;
    const opsLabel = OP_ORDER.filter((op) => s.operations.includes(op)).map((op) => OPS[op].label).join('');
    const record = {
      timestamp: Date.now(),
      configLabel: `${opsLabel} · ${s.range}以内 · ${s.count}题 · ${s.seconds}秒`,
      correct, total, timeoutCount: timeout, wrongCount: wrong,
      totalMs, bestStreak: state.bestStreak,
    };
    const records = loadRecords();
    records.unshift(record);
    localStorage.setItem(RECORDS_KEY, JSON.stringify(records.slice(0, 50)));

    speak(`挑战结束，答对 ${correct} 题，答错 ${wrong + timeout} 题，再接再厉`);
  }

  function loadRecords() {
    try {
      return JSON.parse(localStorage.getItem(RECORDS_KEY)) || [];
    } catch {
      return [];
    }
  }

  function renderRecords() {
    const list = $('records-list');
    const records = loadRecords();
    if (!records.length) {
      list.innerHTML = '<div class="records-empty">还没有成绩，来一局吧</div>';
      return;
    }
    list.innerHTML = records.map((r) => {
      const d = new Date(r.timestamp);
      const date = `${d.getMonth() + 1}/${d.getDate()} ${String(d.getHours()).padStart(2, '0')}:${String(d.getMinutes()).padStart(2, '0')}`;
      const acc = r.total ? Math.round((r.correct * 100) / r.total) : 0;
      return `<div class="record-item">
        <span>${date} <span class="dim">${r.configLabel}</span></span>
        <span><b class="ok">${r.correct}</b>/${r.total} · ${acc}% · ${(r.totalMs / 1000).toFixed(0)}s</span>
      </div>`;
    }).join('');
  }

  // ---------------------------------------------------------------- 输入

  function pressKey(key) {
    if (state.locked) return;
    if (key === 'ok') { submit(); return; }
    if (key === 'del') {
      state.input = state.input.slice(0, -1);
    } else if (state.input.length < 4) {
      state.input += key;
    }
    $('answer').textContent = state.input === '' ? '?' : state.input;
  }

  $('keypad').addEventListener('click', (e) => {
    const btn = e.target.closest('button');
    if (btn) pressKey(btn.dataset.key);
  });

  document.addEventListener('keydown', (e) => {
    if ($('screen-play').hidden) return;
    if (/^[0-9]$/.test(e.key)) pressKey(e.key);
    else if (e.key === 'Backspace') pressKey('del');
    else if (e.key === 'Enter') pressKey('ok');
  });

  // ---------------------------------------------------------------- 事件绑定

  $('btn-start').addEventListener('click', startGame);
  $('btn-again').addEventListener('click', startGame);
  $('btn-home').addEventListener('click', () => show('screen-setup'));
  $('btn-records').addEventListener('click', () => {
    renderRecords();
    $('records-mask').hidden = false;
  });
  $('btn-records-close').addEventListener('click', () => { $('records-mask').hidden = true; });
  $('records-mask').addEventListener('click', (e) => {
    if (e.target === $('records-mask')) $('records-mask').hidden = true;
  });
  $('voice-on').addEventListener('change', (e) => {
    state.settings.voice = e.target.checked;
    if (!e.target.checked) speechSynthesis?.cancel();
    saveSettings();
  });

  bindChips('ops', 'op', { multi: true });
  bindChips('ranges', 'range', { onChange: (v) => { state.settings.range = v; } });
  bindChips('counts', 'count', { onChange: (v) => { state.settings.count = v; } });
  bindChips('seconds', 'sec', { onChange: (v) => { state.settings.seconds = v; } });

  // ---------------------------------------------------------------- 启动

  loadSettings();
  syncSetupUI();
})();
