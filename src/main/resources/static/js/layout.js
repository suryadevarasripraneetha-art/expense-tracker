// Header, navigation, notification bell and logout, shared by every logged-in page.
import { api, clearSession } from './api.js';
import { el, $, formatDateTime, toast } from './ui.js';

const PAGES = [
  ['dashboard', 'Dashboard', '/dashboard.html'],
  ['expenses', 'Expenses', '/expenses.html'],
  ['income', 'Income', '/income.html'],
  ['budgets', 'Budgets', '/budgets.html'],
  ['savings', 'Savings', '/savings.html'],
  ['recurring', 'Recurring', '/recurring.html'],
  ['analysis', 'Analysis', '/analysis.html'],
  ['settings', 'Settings', '/settings.html'],
];

/**
 * Call first on every protected page: checks the login (refreshing the token via the
 * cookie if needed; redirects to login otherwise), draws the header, returns the user.
 */
export async function initPage(active) {
  const me = await api('/api/users/me');
  renderHeader(me, active);
  if (!me.emailVerified) renderVerifyBanner();
  return me;
}

function renderHeader(me, active) {
  const pages = me.role === 'ADMIN' ? [...PAGES, ['admin', 'Admin', '/admin.html']] : PAGES;
  const nav = el('nav', { class: 'nav', 'aria-label': 'Main' },
    pages.map(([key, label, href]) => el('a', { href, class: key === active ? 'active' : '', 'aria-current': key === active ? 'page' : undefined }, label)));

  const badge = el('span', { class: 'bell-badge hidden' });
  const panel = el('div', { class: 'bell-panel hidden' });
  const bellButton = el('button', { class: 'btn icon', type: 'button', 'aria-label': 'Notifications', title: 'Notifications' }, '🔔', badge);
  const bell = el('div', { class: 'bell' }, bellButton, panel);
  bellButton.addEventListener('click', () => togglePanel(panel, badge));
  document.addEventListener('click', (e) => { if (!bell.contains(e.target)) panel.classList.add('hidden'); });

  const header = el('div', { class: 'app-header' },
    el('div', { class: 'bar' },
      el('a', { class: 'brand', href: '/dashboard.html' }, 'Expense Tracker'),
      nav,
      el('div', { class: 'header-actions' },
        el('span', { class: 'user-name', title: me.email }, me.fullName),
        bell,
        el('button', { class: 'btn small', type: 'button', onclick: logout }, 'Log out'))));
  const slot = $('#app-header');
  slot.replaceChildren(header);

  refreshBadge(badge);
  setInterval(() => refreshBadge(badge), 60000); // poll once a minute
}

async function refreshBadge(badge) {
  try {
    const { count } = await api('/api/notifications/unread-count');
    badge.textContent = count > 99 ? '99+' : String(count);
    badge.classList.toggle('hidden', count === 0);
  } catch { /* the page shows its own errors */ }
}

async function togglePanel(panel, badge) {
  if (!panel.classList.contains('hidden')) { panel.classList.add('hidden'); return; }
  panel.classList.remove('hidden');
  panel.replaceChildren(el('div', { class: 'notice muted' }, 'Loading…'));
  const page = await api('/api/notifications?size=15');
  const markAll = el('button', { class: 'btn small', type: 'button' }, 'Mark all read');
  markAll.addEventListener('click', async () => {
    await api('/api/notifications/read-all', { method: 'POST' });
    panel.querySelectorAll('.notice.unread').forEach((n) => n.classList.remove('unread'));
    refreshBadge(badge);
  });
  const items = page.content.length === 0
    ? [el('div', { class: 'notice muted' }, 'No notifications yet')]
    : page.content.map((n) => {
      const item = el('div', { class: `notice ${n.read ? '' : 'unread'}`, tabindex: '0' },
        el('div', { class: 'title' }, n.title),
        el('div', { class: 'msg' }, n.message),
        el('div', { class: 'time' }, formatDateTime(n.createdAt)));
      item.addEventListener('click', async () => {
        if (!n.read) {
          await api(`/api/notifications/${encodeURIComponent(n.id)}/read`, { method: 'POST' });
          n.read = true;
          item.classList.remove('unread');
          refreshBadge(badge);
        }
      });
      return item;
    });
  panel.replaceChildren(el('div', { class: 'head' }, el('strong', {}, 'Notifications'), markAll), ...items);
}

function renderVerifyBanner() {
  const resend = el('button', { class: 'btn small', type: 'button' }, 'Resend email');
  resend.addEventListener('click', async () => {
    resend.disabled = true;
    try {
      await api('/api/auth/resend-verification', { method: 'POST' });
      toast('Verification email sent. Check your inbox.', 'ok');
    } catch (e) {
      toast(e.message, 'error');
      resend.disabled = false;
    }
  });
  const banner = el('div', { class: 'banner', role: 'status' },
    el('span', {}, 'Please confirm your email address. We sent you a link when you signed up.'), resend);
  $('#app-header').after(banner);
}

async function logout() {
  try { await api('/api/auth/logout', { method: 'POST', auth: false }); } catch { /* logging out anyway */ }
  clearSession();
  location.href = '/login.html';
}

/** Shows a fatal error in the page body (e.g. API unreachable). */
export function pageError(error) {
  const main = $('main');
  if (main) main.prepend(el('div', { class: 'form-error' }, error.message || 'Something went wrong'));
}
