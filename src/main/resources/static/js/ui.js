// Small UI helpers shared by every page.
//
// XSS rule for this whole frontend: user data is ALWAYS inserted with textContent
// (via el()), never with innerHTML. A description like "<img src=x onerror=...>"
// is then shown as plain text instead of being run as code.

/** Creates an element: el('td', {class: 'right'}, 'text', childNode, ...) */
export function el(tag, props = {}, ...children) {
  const node = document.createElement(tag);
  for (const [key, value] of Object.entries(props || {})) {
    if (value === undefined || value === null || value === false) continue;
    if (key === 'class') node.className = value;
    else if (key === 'dataset') Object.assign(node.dataset, value);
    else if (key.startsWith('on') && typeof value === 'function') node.addEventListener(key.slice(2), value);
    else if (key === 'value') node.value = value;
    else if (value === true) node.setAttribute(key, '');
    else node.setAttribute(key, value);
  }
  for (const child of children.flat()) {
    if (child === null || child === undefined || child === false) continue;
    node.append(child instanceof Node ? child : document.createTextNode(String(child)));
  }
  return node;
}

export const $ = (selector, root = document) => root.querySelector(selector);

// Indian digit grouping: 1,00,000.00
const moneyFormat = new Intl.NumberFormat('en-IN', { minimumFractionDigits: 2, maximumFractionDigits: 2 });
export const money = (value) => moneyFormat.format(Number(value || 0));

export function percent(value) {
  return value === null || value === undefined ? '–' : `${Number(value).toFixed(1)}%`;
}

const dateFormat = new Intl.DateTimeFormat('en-IN', { day: '2-digit', month: 'short', year: 'numeric' });
export function formatDate(iso) {
  if (!iso) return '';
  const [y, m, d] = iso.slice(0, 10).split('-').map(Number);
  return dateFormat.format(new Date(y, m - 1, d));
}
export function formatDateTime(iso) {
  return iso ? new Date(iso).toLocaleString('en-IN', { dateStyle: 'medium', timeStyle: 'short' }) : '';
}

/**
 * Today as YYYY-MM-DD in the USER'S time zone.
 * (new Date().toISOString() would give the UTC date: wrong between 00:00 and 05:30 in India.)
 */
export function today() {
  const d = new Date();
  return `${d.getFullYear()}-${String(d.getMonth() + 1).padStart(2, '0')}-${String(d.getDate()).padStart(2, '0')}`;
}
export function thisMonth() {
  return today().slice(0, 7);
}
export function monthRange(yyyyMm) {
  const [y, m] = yyyyMm.split('-').map(Number);
  const last = new Date(y, m, 0).getDate();
  return { from: `${yyyyMm}-01`, to: `${yyyyMm}-${String(last).padStart(2, '0')}` };
}

export function toast(message, type = '') {
  const root = document.getElementById('toast-root') || document.body.appendChild(el('div', { id: 'toast-root' }));
  const node = el('div', { class: `toast ${type}`, role: 'status' }, message);
  root.append(node);
  setTimeout(() => node.remove(), 4000);
}

/** Form fields -> plain object; empty strings become null, number inputs become numbers. */
export function formData(form) {
  const data = {};
  for (const input of form.elements) {
    if (!input.name || input.disabled) continue;
    if (input.type === 'checkbox') data[input.name] = input.checked;
    else if (input.value === '') data[input.name] = null;
    else if (input.type === 'number') data[input.name] = Number(input.value);
    else data[input.name] = input.value.trim();
  }
  return data;
}

/** Shows the server's validation errors next to the matching fields, and the general message on top. */
export function showErrors(form, error) {
  clearErrors(form);
  const box = form.querySelector('.form-error');
  for (const [field, message] of Object.entries(error.errors || {})) {
    const input = form.elements[field];
    if (input && input.closest('.field')) {
      const wrapper = input.closest('.field');
      wrapper.classList.add('invalid');
      wrapper.append(el('span', { class: 'error' }, message));
    }
  }
  if (box) {
    box.textContent = error.message || 'Something went wrong';
    box.classList.remove('hidden');
  } else {
    toast(error.message || 'Something went wrong', 'error');
  }
}

export function clearErrors(form) {
  form.querySelectorAll('.field.invalid').forEach((f) => f.classList.remove('invalid'));
  form.querySelectorAll('.field .error').forEach((e) => e.remove());
  const box = form.querySelector('.form-error');
  if (box) { box.textContent = ''; box.classList.add('hidden'); }
}

/** A labelled input/select for forms built in JS. */
export function field(label, input, hint) {
  return el('div', { class: 'field' }, el('label', { for: input.id || undefined }, label), input,
    hint ? el('span', { class: 'muted small' }, hint) : null);
}

export function options(items, selected, { value = (i) => i.id, label = (i) => i.name, empty } = {}) {
  const list = [];
  if (empty !== undefined) list.push(el('option', { value: '' }, empty));
  for (const item of items) {
    const v = String(value(item));
    list.push(el('option', { value: v, selected: String(selected ?? '') === v }, label(item)));
  }
  return list;
}

/** Opens a modal. Returns {close, body}. The content is built by the caller. */
export function modal(title, content, { footer, className = '' } = {}) {
  const backdrop = el('div', { class: 'modal-backdrop' });
  const close = () => { backdrop.remove(); document.removeEventListener('keydown', onKey); };
  const onKey = (e) => { if (e.key === 'Escape') close(); };
  const box = el('div', { class: `modal ${className}`, role: 'dialog', 'aria-modal': 'true', 'aria-label': title },
    el('div', { class: 'modal-head' }, el('h2', {}, title), el('button', { class: 'btn icon', type: 'button', 'aria-label': 'Close', onclick: close }, '✕')),
    el('div', { class: 'modal-body' }, content),
    footer ? el('div', { class: 'modal-foot' }, footer) : null);
  backdrop.append(box);
  backdrop.addEventListener('click', (e) => { if (e.target === backdrop) close(); });
  document.addEventListener('keydown', onKey);
  document.body.append(backdrop);
  const first = box.querySelector('input, select, textarea');
  if (first) first.focus();
  return { close, box };
}

/**
 * The budget popup: "Expenditure exceeded!" (red) or a warning (amber),
 * using the alerts the API returns when an expense is saved.
 */
export function showBudgetAlerts(alerts) {
  if (!alerts || alerts.length === 0) return;
  const exceeded = alerts.some((a) => a.level === 'EXCEEDED');
  const items = alerts.map((a) => el('div', { class: 'alert-item' },
    el('div', {}, el('span', { class: `pill ${a.level === 'EXCEEDED' ? 'danger' : 'warn'}` }, a.level === 'EXCEEDED' ? 'Exceeded' : 'Warning'),
      ' ', el('strong', {}, a.budgetName)),
    el('p', {}, a.message),
    el('div', { class: 'progress ' + (a.level === 'EXCEEDED' ? 'danger' : 'warn') }, bar(a.percentUsed))));
  const { close } = modal(exceeded ? 'Expenditure exceeded!' : 'Budget warning', items, {
    className: `alert-modal ${exceeded ? 'exceeded' : 'warning'}`,
    footer: [el('a', { class: 'btn', href: '/budgets.html' }, 'View budgets'), el('button', { class: 'btn primary', type: 'button', onclick: () => close() }, 'OK')],
  });
}

/** <span> filling a .progress bar; width set through the DOM (allowed by our CSP, unlike style="..."). */
export function bar(percentValue) {
  const span = el('span');
  span.style.width = `${Math.max(0, Math.min(100, Number(percentValue || 0)))}%`;
  return span;
}

/** Small coloured square for a category; colour set through the DOM (CSP-friendly). */
export function colorDot(color) {
  const dot = el('span', { class: 'dot', 'aria-hidden': 'true' });
  if (/^#[0-9a-fA-F]{6}$/.test(color || '')) dot.style.background = color;
  return dot;
}

export function levelClass(level) {
  return level === 'EXCEEDED' ? 'danger' : level === 'WARNING' ? 'warn' : '';
}

export function confirmDialog(message, { okLabel = 'Delete', danger = true } = {}) {
  return new Promise((resolve) => {
    let done = false;
    const finish = (value) => { if (!done) { done = true; resolve(value); } handle.close(); };
    const handle = modal('Please confirm', el('p', {}, message), {
      footer: [el('button', { class: 'btn', type: 'button', onclick: () => finish(false) }, 'Cancel'),
        el('button', { class: `btn ${danger ? 'danger' : 'primary'}`, type: 'button', onclick: () => finish(true) }, okLabel)],
    });
  });
}

export function emptyRow(columns, text) {
  return el('tr', {}, el('td', { class: 'empty', colspan: String(columns) }, text));
}

/** Previous / next buttons for a PageResponse. */
export function pager(page, onChange) {
  return el('div', { class: 'pager' },
    el('span', { class: 'muted small' }, page.totalElements === 0 ? 'No results' :
      `Page ${page.page + 1} of ${Math.max(page.totalPages, 1)} · ${page.totalElements} total`),
    el('div', {},
      el('button', { class: 'btn small', type: 'button', disabled: page.page <= 0, onclick: () => onChange(page.page - 1) }, '← Previous'), ' ',
      el('button', { class: 'btn small', type: 'button', disabled: page.page + 1 >= page.totalPages, onclick: () => onChange(page.page + 1) }, 'Next →')));
}

/** Chart.js colours that also work in dark mode. */
export function chartTheme() {
  const css = getComputedStyle(document.documentElement);
  return { text: css.getPropertyValue('--muted').trim(), grid: css.getPropertyValue('--border').trim(),
    ok: css.getPropertyValue('--ok').trim(), danger: css.getPropertyValue('--danger').trim(), primary: css.getPropertyValue('--primary').trim() };
}
