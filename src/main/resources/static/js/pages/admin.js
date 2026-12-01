import { api, query } from '../api.js';
import { initPage, pageError } from '../layout.js';
import { el, $, money, formData, toast, confirmDialog, formatDateTime, emptyRow, pager, today } from '../ui.js';

let me;
let userPage = 0;
let auditPage = 0;

(async function start() {
  try {
    me = await initPage('admin');
    if (me.role !== 'ADMIN') {           // the API would answer 403 anyway; this is just friendlier
      $('main').replaceChildren(el('div', { class: 'card' }, el('p', {}, 'This page is for administrators.')));
      return;
    }
    $('#job-date').value = today();
    const last = new Date(new Date().getFullYear(), new Date().getMonth() - 1, 1);
    $('#job-month').value = `${last.getFullYear()}-${String(last.getMonth() + 1).padStart(2, '0')}`;
    $('#audit-filter').addEventListener('submit', (e) => { e.preventDefault(); auditPage = 0; loadAudit(); });
    $('#job-recurring').addEventListener('submit', runRecurring);
    $('#job-monthly').addEventListener('submit', runMonthly);
    await Promise.all([loadStats(), loadUsers(), loadAudit()]);
  } catch (e) {
    if (e.status !== 401) pageError(e);
  }
})();

async function loadStats() {
  try {
    const s = await api('/api/admin/stats');
    $('#stats').replaceChildren(
      stat('Users', s.totalUsers, `${s.enabledUsers} active · ${s.verifiedUsers} verified`),
      stat('New users (30 days)', s.newUsersLast30Days, ''),
      stat('Expenses recorded', s.totalExpenses, `${money(s.expensesThisMonthTotal)} this month`),
      stat('Budgets / goals', `${s.totalBudgets} / ${s.totalSavingsGoals}`, `${s.activeRecurringExpenses} recurring active`));
  } catch {
    $('#stats').replaceChildren();   // stats endpoint unavailable: just hide the cards
  }
}

function stat(label, value, hint) {
  return el('div', { class: 'card stat' }, el('div', { class: 'label' }, label), el('div', { class: 'value' }, String(value)),
    hint ? el('div', { class: 'hint' }, hint) : null);
}

async function loadUsers() {
  const page = await api(`/api/admin/users${query({ page: userPage, size: 20 })}`);
  $('#user-rows').replaceChildren(...page.content.map((u) => el('tr', {},
    el('td', {}, u.fullName, el('div', { class: 'muted small' }, `#${u.id}`)),
    el('td', {}, u.email),
    el('td', {}, el('span', { class: `pill ${u.role === 'ADMIN' ? 'warn' : ''}` }, u.role)),
    el('td', {}, u.emailVerified ? '✔' : '–'),
    el('td', {}, el('span', { class: `pill ${u.enabled ? 'ok' : 'danger'}` }, u.enabled ? 'Active' : 'Disabled')),
    el('td', { class: 'actions' }, u.id === me.id ? el('span', { class: 'muted small' }, 'you') :
      el('button', { class: `btn small ${u.enabled ? 'danger' : ''}`, type: 'button', onclick: () => toggle(u) }, u.enabled ? 'Disable' : 'Enable')))));
  $('#user-pager').replaceChildren(pager(page, (p) => { userPage = p; loadUsers(); }));
}

async function toggle(user) {
  const disabling = user.enabled;
  if (disabling && !(await confirmDialog(`Disable ${user.email}? They'll be logged out everywhere.`, { okLabel: 'Disable' }))) return;
  try {
    await api(`/api/admin/users/${user.id}/status`, { method: 'PATCH', body: { enabled: !disabling } });
    toast(disabling ? 'User disabled' : 'User enabled', 'ok');
    loadUsers();
    loadAudit();
  } catch (e) { toast(e.message, 'error'); }
}

async function loadAudit() {
  const f = formData($('#audit-filter'));
  const page = await api(`/api/admin/audit${query({ userId: f.userId, page: auditPage, size: 25 })}`);
  $('#audit-rows').replaceChildren(...(page.content.length === 0 ? [emptyRow(5, 'No events')] : page.content.map((a) => el('tr', {},
    el('td', { class: 'nowrap' }, formatDateTime(a.timestamp)),
    el('td', {}, a.email || '–', a.userId ? el('span', { class: 'muted small' }, ` #${a.userId}`) : null),
    el('td', {}, a.action),
    el('td', { class: 'muted' }, a.ipAddress || '–'),
    el('td', { class: 'muted small' }, a.details || '')))));
  $('#audit-pager').replaceChildren(pager(page, (p) => { auditPage = p; loadAudit(); }));
}

async function runRecurring(e) {
  e.preventDefault();
  try {
    const r = await api(`/api/admin/jobs/recurring-expenses${query(formData(e.target))}`, { method: 'POST' });
    $('#job-result').textContent = `Recurring job for ${r.date}: ${r.expensesCreated} expense(s) created.`;
    loadStats();
  } catch (err) { toast(err.message, 'error'); }
}

async function runMonthly(e) {
  e.preventDefault();
  try {
    const r = await api(`/api/admin/jobs/monthly-reports${query(formData(e.target))}`, { method: 'POST' });
    $('#job-result').textContent = `Monthly reports for ${r.month}: ${r.reportsCreated} created, ${r.emailsSent} emailed (${r.usersChecked} users checked).`;
  } catch (err) { toast(err.message, 'error'); }
}
