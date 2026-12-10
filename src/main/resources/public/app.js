'use strict';

// Must match Bracket.MIN_SIZE anf MAX_SIZE on the backend.
const MIN_SIZE = 2;
const MAX_SIZE = 64;

// The bracket as last returned by the server, or null if none exists.
let bracket = null;

// Looks up an element by id.
const $ = (id) => document.getElementById(id);

// validation (same rules and messages as the backend)

// Checks the typed size; returns either its value or an error message.
function validateSize(raw) {
  const s = raw.trim();
  if (s === '') return { ok: false, message: 'Size is required' };
  if (!/^\d+$/.test(s)) return { ok: false, message: 'Size must be a whole number' };
  const n = Number(s);
  if (n < MIN_SIZE || n > MAX_SIZE) {
    return { ok: false, message: `Size must be between ${MIN_SIZE} and ${MAX_SIZE}` };
  }
  if ((n & (n - 1)) !== 0) return { ok: false, message: 'Size must be a power of 2' };
  return { ok: true, value: n };
}

// Splits text into trimmed names, one per line, skipping blank lines.
function parseNames(raw) {
  return raw.split(/\r\n|\r|\n/).map((s) => s.trim()).filter((s) => s !== '');//account for all types of line break
}

// call sever

// Sends a request and returns the status and parsed JSON body.
async function api(method, path, params) {
  const opts = { method };
  if (params) opts.body = new URLSearchParams(params);
  const res = await fetch(path, opts);
  return { status: res.status, data: await res.json() };
}

// POSTs a change, then shows the updated bracket or an error.
async function update(path, params) {
  try {
    const { status, data } = await api('POST', path, params);
    if (status === 200) {
      bracket = data;
      showError('');
      render();
    } else {
      showError(data.error);
    }
  } catch {
    showError('Could not reach the server');
  }
}

// event handlers

// Validates the size as the user types.
function onSizeInput() {
  const raw = $('size').value;
  const v = validateSize(raw);
  const msg = $('size-msg');
  const showProblem = !v.ok && raw.trim() !== '';
  $('create').disabled = !v.ok;
  msg.textContent = showProblem ? v.message : 'Power of 2 between 2 and 64';
  msg.className = 'mt-1 text-xs ' + (showProblem ? 'text-red-600' : 'text-gray-500');
  $('size').classList.toggle('border-red-500', showProblem);
}

// Creates a bracket of the typed size.
function onCreate(event) {
  event.preventDefault();
  const v = validateSize($('size').value);
  if (!v.ok) {
    showError(v.message);
    return;
  }
  update('/bracket/create', { size: String(v.value) });
}

// Updates the entrant count and whether Populate is enabled.
function onNamesInput() {
  if (!bracket) return;
  const count = parseNames($('names').value).length;
  const min = bracket.size / 2 + 1;
  const max = bracket.size;
  const ok = count >= min && count <= max;
  $('populate').disabled = !ok;
  $('names-msg').textContent = `${count} entrant${count === 1 ? '' : 's'}` +
      (ok ? '' : ` (need ${min} to ${max})`);
  $('names-msg').className = 'text-xs ' + (ok || count === 0 ? 'text-gray-500' : 'text-red-600');
}

// Places the typed names in the bracket.
function onPopulate() {
  update('/bracket/populate', { names: $('names').value });
}

// Marks the entrant with this id as the winner of their current match.
function onWinner(id) {
  update('/bracket/winner', { participantId: String(id) });
}

// Removes the bracket and clears the page.
async function onReset() {
  try {
    await api('POST', '/bracket/reset');
  } catch {
    showError('Could not reach the server');
    return;
  }
  bracket = null;
  $('size').value = '';
  $('names').value = '';
  showError('');
  onSizeInput();
  render();
}

// Shows an error message, or hides it if the message is empty.
function showError(message) {
  $('error').textContent = message;
  $('error').classList.toggle('hidden', message === '');
}

//rendering

// Updates page to match bracket
function render() {
  $('reset').classList.toggle('hidden', !bracket);
  $('create-section').classList.toggle('hidden', !!bracket);
  $('populate-section').classList.toggle('hidden', !bracket || bracket.started);
  $('bracket').classList.toggle('hidden', !bracket || !bracket.populated);
  if (!bracket) return;

  $('names-label').textContent =
      `Entrants for a bracket of ${bracket.size} (${bracket.size / 2 + 1} to ${bracket.size}, one per line)`;
  onNamesInput();
  if (bracket.populated) renderBracket();
}

// Returns the heading for round r, where 0 is the first round.
function roundTitle(r, rounds) {
  if (r === rounds - 1) return 'Final';
  if (r === rounds - 2) return 'Semifinals';
  return `Round ${r + 1}`;
}

// Draws a column of matches per round, then the champion.
function renderBracket() {
  const root = $('bracket');
  root.replaceChildren();
  const grid = el('div', 'flex gap-6 min-h-full');
  const rounds = bracket.rounds.length;

  bracket.rounds.forEach((matches, r) => {
    const col = el('div', 'flex flex-col');
    col.append(el('h2', 'text-xs uppercase tracking-wide text-gray-500 mb-2', roundTitle(r, rounds)));
    const list = el('div', 'flex flex-col justify-around flex-1 gap-3');
    matches.forEach((m) => list.append(renderMatch(m, r)));
    col.append(list);
    grid.append(col);
  });

  const champCol = el('div', 'flex flex-col');
  champCol.append(el('h2', 'text-xs uppercase tracking-wide text-gray-500 mb-2', 'Champion'));
  const champBox = el('div', 'flex flex-col justify-around flex-1');
  champBox.append(bracket.champion
    ? el('div', 'w-44 px-3 py-2 rounded border border-amber-300 bg-amber-50 font-semibold', bracket.champion.name)
    : el('div', 'w-44 px-3 py-2 rounded border border-dashed border-gray-300 text-gray-400', 'TBD'));
  champCol.append(champBox);
  grid.append(champCol);

  root.append(grid);
}

// Builds the card for one match, with clickable entrants if it can be decided.
function renderMatch(match, round) {
  const card = el('div', 'w-44 rounded border border-gray-200 bg-white divide-y divide-gray-100 text-sm');
  const decided = match.winner !== null;
  const playable = match.a && match.b && !decided;
  for (const slot of [match.a, match.b]) {
    if (!slot) {
      // an empty first-round slot is a bye; an empty later slot is waiting on a match
      card.append(el('div', 'px-3 py-1.5 italic text-gray-400', round === 0 ? 'bye' : 'TBD'));
    } else if (playable) {
      const btn = el('button', 'block w-full text-left px-3 py-1.5 hover:bg-gray-100 cursor-pointer', slot.name);
      btn.type = 'button';
      btn.title = `Mark ${slot.name} as the winner`;
      btn.addEventListener('click', () => onWinner(slot.id));
      card.append(btn);
    } else {
      const won = decided && slot.id === match.winner;
      const lost = decided && !won;
      card.append(el('div',
        'px-3 py-1.5 ' + (won ? 'font-semibold' : lost ? 'line-through text-gray-400' : ''),
        slot.name));
    }
  }
  return card;
}

// Creates an element with classes and (safe, escaped) text.
function el(tag, className, text) {
  const node = document.createElement(tag);
  node.className = className;
  if (text !== undefined) node.textContent = text;
  return node;
}

//startup

$('size').addEventListener('input', onSizeInput);
$('create-form').addEventListener('submit', onCreate);
$('names').addEventListener('input', onNamesInput);
$('populate').addEventListener('click', onPopulate);
$('reset').addEventListener('click', onReset);

// Loads any existing bracket at startup.
(async function load() {
  try {
    const { status, data } = await api('GET', '/bracket');
    bracket = status === 200 ? data : null;
  } catch {
    showError('Could not reach the server');
  }
  render();
})();
