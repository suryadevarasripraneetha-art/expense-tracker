import { api, clearSession } from '../api.js';
import { initPage, pageError } from '../layout.js';
import { el, $, formData, showErrors, clearErrors, toast, confirmDialog, formatDateTime, emptyRow, colorDot } from '../ui.js';

const ACTIONS = {
  SIGNUP: 'Account created', LOGIN_SUCCESS: 'Logged in', LOGIN_FAILED: 'Failed login', ACCOUNT_LOCKED: 'Account locked',
  LOGOUT: 'Logged out', LOGOUT_ALL: 'Logged out everywhere', REFRESH_TOKEN_REUSE: 'Suspicious session reuse',
  EMAIL_VERIFIED: 'Email confirmed', PASSWORD_CHANGED: 'Password changed', PASSWORD_RESET_REQUESTED: 'Password reset requested',
  PASSWORD_RESET: 'Password reset', ACCOUNT_DISABLED: 'Disabled by admin', ACCOUNT_ENABLED: 'Enabled by admin',
};

(async function start() {
  try {
    const me = await initPage('settings');
    $('#account-email').textContent = me.email;
    $('#fullName').value = me.fullName;
    $('#monthly-email').checked = me.monthlyReportEmail;
    wireProfile();
    wirePassword();
    wireCategories();
    $('#monthly-email').addEventListener('change', async (e) => {
      try {
        await api('/api/users/me/preferences', { method: 'PUT', body: { monthlyReportEmail: e.target.checked } });
        toast(e.target.checked ? 'Monthly summary turned on' : 'Monthly summary turned off', 'ok');
      } catch (err) { toast(err.message, 'error'); e.target.checked = !e.target.checked; }
    });
    $('#logout-all').addEventListener('click', logoutAll);
    await Promise.all([loadCategories(), loadActivity()]);
  } catch (e) {
    if (e.status !== 401) pageError(e);
  }
})();

function wireProfile() {
  const form = $('#profile-form');
  form.addEventListener('submit', async (e) => {
    e.preventDefault();
    clearErrors(form);
    try {
      await api('/api/users/me', { method: 'PUT', body: formData(form) });
      toast('Profile saved', 'ok');
    } catch (err) { showErrors(form, err); }
  });
}

function wirePassword() {
  const form = $('#password-form');
  form.addEventListener('submit', async (e) => {
    e.preventDefault();
    clearErrors(form);
    try {
      await api('/api/users/me/password', { method: 'PUT', body: formData(form) });
      clearSession();
      location.href = '/login.html?reset=1';
    } catch (err) { showErrors(form, err); }
  });
}

function wireCategories() {
  const form = $('#category-form');
  form.addEventListener('submit', async (e) => {
    e.preventDefault();
    try {
      await api('/api/categories', { method: 'POST', body: formData(form) });
      form.reset();
      toast('Category added', 'ok');
      loadCategories();
    } catch (err) { toast(err.message, 'error'); }
  });
}

async function loadCategories() {
  const categories = await api('/api/categories');
  $('#category-rows').replaceChildren(...categories.map((c) => el('tr', {},
    el('td', {}, colorDot(c.color), c.name),
    el('td', { class: 'muted' }, c.isDefault ? 'Default' : 'Mine'),
    el('td', { class: 'actions' }, c.isDefault ? null :
      el('button', { class: 'btn small danger', type: 'button', onclick: () => removeCategory(c) }, 'Delete')))));
}

async function removeCategory(category) {
  if (!(await confirmDialog(`Delete the category "${category.name}"?`))) return;
  try {
    await api(`/api/categories/${category.id}`, { method: 'DELETE' });
    toast('Category deleted', 'ok');
    loadCategories();
  } catch (err) { toast(err.message, 'error'); }   // e.g. "Category is used by 3 expense(s)…"
}

async function loadActivity() {
  const page = await api('/api/users/me/activity?size=20');
  $('#activity-rows').replaceChildren(...(page.content.length === 0 ? [emptyRow(4, 'No activity yet')] : page.content.map((a) => el('tr', {},
    el('td', { class: 'nowrap' }, formatDateTime(a.timestamp)),
    el('td', { class: a.action === 'LOGIN_FAILED' || a.action === 'REFRESH_TOKEN_REUSE' || a.action === 'ACCOUNT_LOCKED' ? 'negative' : '' }, ACTIONS[a.action] || a.action),
    el('td', { class: 'muted' }, a.ipAddress || '–'),
    el('td', { class: 'muted small' }, browserName(a.userAgent))))));
}

function browserName(agent) {
  if (!agent) return '–';
  if (agent.includes('Edg/')) return 'Edge';
  if (agent.includes('Chrome/')) return 'Chrome';
  if (agent.includes('Firefox/')) return 'Firefox';
  if (agent.includes('Safari/')) return 'Safari';
  return agent.slice(0, 40);
}

async function logoutAll() {
  if (!(await confirmDialog('Log out of every device, including this one?', { okLabel: 'Log out everywhere' }))) return;
  try {
    await api('/api/auth/logout-all', { method: 'POST' });
  } finally {
    clearSession();
    location.href = '/login.html';
  }
}
