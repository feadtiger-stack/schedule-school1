// ============================================================
// Универсальный виджет расписания для iPhone (Scriptable)
// Установка: скачай бесплатный Scriptable из App Store -> "+" -> вставь код.
// - Нажми на скрипт (или на сам виджет) — откроется меню редактирования
//   своего класса, уроков, звонков и вставки кода класса!
// - Добавь виджет Scriptable (Small или Medium) на экран Домой и выбери этот скрипт.
// ============================================================

const FM = FileManager.local();
const CFG_PATH = FM.joinPath(FM.documentsDirectory(), "schedule_universal_v4.json");
const DAY_SHORT = { 1: "Пн", 2: "Вт", 3: "Ср", 4: "Чт", 5: "Пт", 6: "Сб", 0: "Вс" };
const DAY_FULL = { 1: "Понедельник", 2: "Вторник", 3: "Среда", 4: "Четверг", 5: "Пятница", 6: "Суббота", 0: "Воскресенье" };
const DAY_ORDER = [1, 2, 3, 4, 5, 6, 0];

function fmt(mins) {
  return String(Math.floor(mins / 60)).padStart(2, "0") + ":" + String(mins % 60).padStart(2, "0");
}
function parseMin(str) {
  const p = String(str || "").trim().split(":");
  if (p.length !== 2) return null;
  const h = Number(p[0]), m = Number(p[1]);
  if (isNaN(h) || isNaN(m) || h < 0 || h > 23 || m < 0 || m > 59) return null;
  return h * 60 + m;
}
function buildPresetBells(preset) {
  const arr = [];
  let cur = 8 * 60;
  for (let n = 1; n <= 10; n++) {
    let dur = 40;
    if (n === 1 && preset === "mon_thu") dur = 30;
    if (n === 1 && preset === "wed") dur = 20;
    const st = cur, en = st + dur;
    arr.push({ n, st, en });
    const brk = (preset === "mon_thu" || preset === "wed")
      ? ((n === 3 || n === 4) ? 20 : 10)
      : ((n === 2 || n === 3) ? 20 : 10);
    cur = en + brk;
  }
  return arr;
}
function emptyConfig() {
  return {
    className: "Мой класс",
    lessons: { 1: [], 2: [], 3: [], 4: [], 5: [], 6: [], 0: [] },
    bells: {
      1: buildPresetBells("mon_thu"), 2: buildPresetBells("standard"),
      3: buildPresetBells("wed"), 4: buildPresetBells("mon_thu"),
      5: buildPresetBells("standard"), 6: buildPresetBells("standard"),
      0: buildPresetBells("standard")
    }
  };
}
function loadConfig() {
  try {
    if (FM.fileExists(CFG_PATH)) return JSON.parse(FM.readString(CFG_PATH));
  } catch (e) {}
  return emptyConfig();
}
function saveConfig(cfg) {
  FM.writeString(CFG_PATH, JSON.stringify(cfg));
}

function getSlots(cfg, dow) {
  const bMap = {};
  (cfg.bells[dow] || buildPresetBells("standard")).forEach(b => bMap[b.n] = b);
  return (cfg.lessons[dow] || [])
    .slice().sort((a, b) => a.n - b.n)
    .filter(x => bMap[x.n])
    .map(x => ({
      n: x.n,
      title: x.r ? `${x.s} (${x.r})` : x.s,
      start: bMap[x.n].st,
      end: bMap[x.n].en
    }));
}

function createWidget(cfg) {
  const now = new Date();
  const dow = now.getDay();
  const nowMin = now.getHours() * 60 + now.getMinutes();
  const slots = getSlots(cfg, dow);

  const w = new ListWidget();
  const grad = new LinearGradient();
  grad.locations = [0, 1];
  grad.colors = [new Color("#10141E"), new Color("#161D2E")];
  w.backgroundGradient = grad;
  w.setPadding(12, 14, 12, 14);

  const hdr = w.addStack();
  const dayTxt = hdr.addText(`${cfg.className || "Класс"} • ${DAY_SHORT[dow]}`);
  dayTxt.font = Font.boldSystemFont(11);
  dayTxt.textColor = new Color("#8EA8DC");
  hdr.addSpacer();

  const active = slots.find(s => nowMin >= s.start && nowMin < s.end);
  const upcoming = slots.find(s => s.start > nowMin);

  if (active) {
    const rem = active.end - nowMin;
    const pill = hdr.addText(`${active.n} ур. • ${rem}м`);
    pill.font = Font.boldSystemFont(11);
    pill.textColor = new Color("#7DA6FF");

    w.addSpacer(6);
    const curBox = w.addStack();
    curBox.layoutVertically();
    curBox.backgroundColor = new Color("#1E3563");
    curBox.cornerRadius = 12;
    curBox.setPadding(8, 10, 8, 10);

    const lbl = curBox.addText("СЕЙЧАС ИДЁТ");
    lbl.font = Font.boldSystemFont(9);
    lbl.textColor = new Color("#9BC0FF");

    const subj = curBox.addText(active.title);
    subj.font = Font.boldSystemFont(16);
    subj.textColor = Color.white();
    subj.lineLimit = 1;

    const tm = curBox.addText(`${fmt(active.start)}–${fmt(active.end)} • ещё ${rem} мин`);
    tm.font = Font.systemFont(11);
    tm.textColor = new Color("#DCE8FF");

    const nextToday = slots.find(s => s.start >= active.end);
    w.addSpacer(6);
    const nRow = w.addStack();
    const nTxt = nRow.addText(nextToday ? `Далее: ${nextToday.title}` : "После этого домой");
    nTxt.font = Font.mediumSystemFont(11);
    nTxt.textColor = new Color("#B4C2DC");
    nTxt.lineLimit = 1;
    nRow.addSpacer();
    const nTm = nRow.addText(nextToday ? fmt(nextToday.start) : fmt(active.end));
    nTm.font = Font.boldSystemFont(11);
    nTm.textColor = new Color("#9BC0FF");
  } else if (upcoming) {
    const wait = upcoming.start - nowMin;
    const pill = hdr.addText(`через ${wait}м`);
    pill.font = Font.boldSystemFont(11);
    pill.textColor = new Color("#7DA6FF");

    w.addSpacer(8);
    const lbl = w.addText(`СЛЕДУЮЩИЙ (${upcoming.n} УРОК)`);
    lbl.font = Font.boldSystemFont(10);
    lbl.textColor = new Color("#8C99B2");

    w.addSpacer(3);
    const subj = w.addText(upcoming.title);
    subj.font = Font.boldSystemFont(17);
    subj.textColor = Color.white();
    subj.lineLimit = 2;

    w.addSpacer(4);
    const tm = w.addText(`${fmt(upcoming.start)} – ${fmt(upcoming.end)}`);
    tm.font = Font.boldSystemFont(13);
    tm.textColor = new Color("#9BC0FF");
  } else {
    const pill = hdr.addText(dow === 0 ? "Выходной" : "Готово");
    pill.font = Font.boldSystemFont(11);
    pill.textColor = new Color("#8C99B2");

    let next = null;
    for (let off = 1; off <= 7; off++) {
      const d = (dow + off) % 7;
      const ds = getSlots(cfg, d);
      if (ds.length) { next = { d, first: ds[0], off }; break; }
    }
    w.addSpacer(8);
    const lbl = w.addText(next ? (next.off === 1 ? `ЗАВТРА (${DAY_SHORT[next.d]})` : `ДАЛЕЕ (${DAY_SHORT[next.d]})`) : "РАСПИСАНИЕ");
    lbl.font = Font.boldSystemFont(10);
    lbl.textColor = new Color("#8C99B2");

    w.addSpacer(3);
    const subj = w.addText(next ? `${next.first.n}. ${next.first.title}` : "Нажми, чтобы вставить код класса");
    subj.font = Font.boldSystemFont(15);
    subj.textColor = Color.white();
    subj.lineLimit = 2;

    if (next) {
      w.addSpacer(4);
      const tm = w.addText(fmt(next.first.start));
      tm.font = Font.boldSystemFont(13);
      tm.textColor = new Color("#9BC0FF");
    }
  }

  w.refreshAfterDate = new Date(Date.now() + 60 * 1000);
  return w;
}

async function pickDay(title) {
  const a = new Alert();
  a.title = title;
  for (const d of DAY_ORDER) a.addAction(DAY_FULL[d]);
  a.addCancelAction("Назад");
  const idx = await a.presentSheet();
  return idx === -1 ? null : DAY_ORDER[idx];
}

async function editLessonsFlow(cfg) {
  const dow = await pickDay("Выбери день для уроков");
  if (dow === null) return;
  const map = {};
  (cfg.lessons[dow] || []).forEach(x => map[x.n] = x);

  const a = new Alert();
  a.title = `Уроки • ${DAY_FULL[dow]}`;
  a.message = "Впиши предметы (кабинет через «;», например: Физика; 305). Пусто = окно.";
  for (let n = 1; n <= 9; n++) {
    const val = map[n] ? (map[n].r ? `${map[n].s}; ${map[n].r}` : map[n].s) : "";
    a.addTextField(`${n} урок`, val);
  }
  a.addAction("Сохранить");
  a.addDestructiveAction("Очистить этот день");
  a.addCancelAction("Отмена");
  const res = await a.presentAlert();
  if (res === 0) {
    const arr = [];
    for (let n = 1; n <= 9; n++) {
      const raw = a.textFieldValue(n - 1).trim();
      if (raw) {
        const parts = raw.split(";");
        arr.push({ n, s: parts[0].trim(), r: (parts[1] || "").trim() });
      }
    }
    cfg.lessons[dow] = arr;
    saveConfig(cfg);
  } else if (res === 1) {
    cfg.lessons[dow] = [];
    saveConfig(cfg);
  }
}

async function editBellsFlow(cfg) {
  const dow = await pickDay("Звонки для какого дня?");
  if (dow === null) return;
  const p = new Alert();
  p.title = `Звонки • ${DAY_FULL[dow]}`;
  p.addAction("Шаблон: 40 мин (стандарт)");
  p.addAction("Шаблон: 1-й урок 30 мин");
  p.addAction("Шаблон: 1-й урок 20 мин");
  p.addAction("Ввести вручную");
  p.addCancelAction("Назад");
  const choice = await p.presentSheet();
  if (choice === 0) { cfg.bells[dow] = buildPresetBells("standard"); saveConfig(cfg); return; }
  if (choice === 1) { cfg.bells[dow] = buildPresetBells("mon_thu"); saveConfig(cfg); return; }
  if (choice === 2) { cfg.bells[dow] = buildPresetBells("wed"); saveConfig(cfg); return; }
  if (choice === 3) {
    const cur = cfg.bells[dow] || buildPresetBells("standard");
    const a = new Alert();
    a.title = `Звонки вручную • ${DAY_FULL[dow]}`;
    a.message = "Формат: 08:00-08:40";
    for (let n = 1; n <= 9; n++) {
      const b = cur.find(x => x.n === n) || { st: 480 + (n - 1) * 50, en: 520 + (n - 1) * 50 };
      a.addTextField(`Урок ${n}`, `${fmt(b.st)}-${fmt(b.en)}`);
    }
    a.addAction("Сохранить");
    a.addCancelAction("Отмена");
    if ((await a.presentAlert()) === 0) {
      const arr = [];
      for (let n = 1; n <= 9; n++) {
        const parts = a.textFieldValue(n - 1).split("-");
        const st = parseMin(parts[0]), en = parseMin(parts[1]);
        if (st !== null && en !== null && en > st) arr.push({ n, st, en });
      }
      if (arr.length) { cfg.bells[dow] = arr; saveConfig(cfg); }
    }
  }
}

async function runEditorMenu(cfg) {
  while (true) {
    const m = new Alert();
    m.title = `Расписание • ${cfg.className || "Мой класс"}`;
    m.message = "Вставь готовый код класса или настрой уроки вручную.";
    m.addAction("📥 Вставить код класса");
    m.addAction("✏️ Редактировать уроки");
    m.addAction("🔔 Настроить звонки");
    m.addAction("🏫 Изменить название класса");
    m.addAction("📋 Скопировать код класса");
    m.addAction("👀 Превью виджета");
    m.addDestructiveAction("🧹 Очистить всё");
    m.addCancelAction("Готово");
    const idx = await m.presentSheet();
    if (idx === -1) break;
    if (idx === 0) {
      const a = new Alert();
      a.title = "Вставить код класса";
      a.addTextField("JSON-код", Pasteboard.paste() || "");
      a.addAction("Загрузить");
      a.addCancelAction("Отмена");
      if ((await a.presentAlert()) === 0) {
        try {
          const parsed = JSON.parse(a.textFieldValue(0).trim());
          if (parsed && parsed.lessons && parsed.bells) {
            cfg = parsed;
            saveConfig(cfg);
          }
        } catch (e) {}
      }
    } else if (idx === 1) await editLessonsFlow(cfg);
    else if (idx === 2) await editBellsFlow(cfg);
    else if (idx === 3) {
      const a = new Alert();
      a.title = "Название класса";
      a.addTextField("Например, 8В или 7А", cfg.className || "");
      a.addAction("Сохранить");
      a.addCancelAction("Отмена");
      if ((await a.presentAlert()) === 0) {
        cfg.className = a.textFieldValue(0).trim() || "Мой класс";
        saveConfig(cfg);
      }
    } else if (idx === 4) {
      Pasteboard.copy(JSON.stringify(cfg));
    } else if (idx === 5) {
      const w = createWidget(cfg);
      await w.presentMedium();
    } else if (idx === 6) {
      cfg = emptyConfig();
      saveConfig(cfg);
    }
  }
}

const cfg = loadConfig();
if (config.runsInWidget) {
  Script.setWidget(createWidget(cfg));
  Script.complete();
} else {
  await runEditorMenu(cfg);
  Script.complete();
}
