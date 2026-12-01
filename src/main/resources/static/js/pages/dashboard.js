import { api, query } from '../api.js';
import { initPage, pageError } from '../layout.js';
import { el, $, money, percent, formatDate, thisMonth, monthRange, formData, showErrors, clearErrors,
  showBudgetAlerts, toast, bar, levelClass, emptyRow, chartTheme, colorDot } from '../ui.js';
import { expenseFields, expenseBody } from '../forms.js';

let categoryChart;

(async function start() {
  try {
    const me = await initPage('dashboard');
    $('#greeting').textContent = `Hello, ${me.fullName.split(' ')[0]}`;
    $('#month-label').textContent = new Date().toLocaleDateString('en-IN', { month: 'long', year: 'numeric' });
    const categories = await api('/api/categories');
    setUpQuickAdd(categories);
    await refresh();
  } catch (e) {
    if (e.status !== 401) pageError(e);
  }
})();

async function refresh() {
  const { from, to } = monthRange(thisMonth());
  const [summary, byCategory, budgets, recent, goals] = await Promise.all([
    api(`/api/analysis/summary${query({ from, to })}`),
    api(`/api/analysis/by-category${query({ from, to })}`),
    api('/api/budgets/status'),
    api('/api/expenses?size=5'),
    api('/api/savings-goals'),
  ]);
  renderStats(summary);
  renderCategoryChart(byCategory);
  renderBudgets(budgets);
  renderRecent(recent.content);
  renderGoals(goals);
}

function renderStats(s) {
  $('#stat-income').textContent = money(s.totalIncome);
  $('#stat-expenses').textContent = money(s.totalExpenses);
  $('#stat-expenses-hint').textContent = `≈ ${money(s.averageDailySpend)} per day`;
  const net = $('#stat-net');
  net.textContent = money(s.netSavings);
  net.className = `value ${Number(s.netSavings) < 0 ? 'negative' : 'positive'}`;
  $('#stat-rate').textContent = percent(s.savingsRatePercent);
}

function renderCategoryChart(rows) {
  $('#category-empty').classList.toggle('hidden', rows.length > 0);
  if (!window.Chart) return;
  const theme = chartTheme();
  if (categoryChart) categoryChart.destroy();
  categoryChart = new window.Chart($('#category-chart'), {
    type: 'doughnut',
    data: {
      labels: rows.map((r) => r.name),
      datasets: [{ data: rows.map((r) => Number(r.total)), backgroundColor: rows.map((r) => r.color), borderWidth: 0 }],
    },
    options: {
      maintainAspectRatio: false,
      plugins: {
        legend: { position: 'right', labels: { color: theme.text } },
        tooltip: { callbacks: { label: (ctx) => ` ${ctx.label}: ${money(ctx.raw)} (${percent(rows[ctx.dataIndex].percentOfSpending)})` } },
      },
    },
  });
}

function renderBudgets(statuses) {
  const box = $('#budgets');
  if (statuses.length === 0) {
    box.replaceChildren(el('p', { class: 'muted' }, 'No budgets yet. ', el('a', { href: '/budgets.html' }, 'Set a spending limit →')));
    return;
  }
  box.replaceChildren(...statuses.map((s) => el('div', { class: 'progress-item' },
    el('div', { class: 'progress-head' },
      el('span', {}, el('strong', {}, s.name), ' ', el('span', { class: 'muted small' }, s.period.toLowerCase())),
      el('span', { class: 'nowrap' }, `${money(s.spent)} / ${money(s.limit)}`)),
    el('div', { class: `progress ${levelClass(s.level)}` }, bar(s.percentUsed)),
    el('div', { class: 'muted small' }, Number(s.remaining) >= 0 ? `${money(s.remaining)} left` : `${money(-s.remaining)} over the limit`))));
}

function renderRecent(expenses) {
  const body = $('#recent');
  if (expenses.length === 0) { body.replaceChildren(emptyRow(4, 'No expenses yet')); return; }
  body.replaceChildren(...expenses.map((x) => el('tr', {},
    el('td', { class: 'nowrap' }, formatDate(x.spentOn)),
    el('td', {}, x.description),
    el('td', {}, colorDot(x.categoryColor), x.categoryName),
    el('td', { class: 'right nowrap' }, money(x.amount)))));
}

function renderGoals(goals) {
  const box = $('#goals');
  if (goals.length === 0) {
    box.replaceChildren(el('p', { class: 'muted' }, 'No savings goals yet. ', el('a', { href: '/savings.html' }, 'Create one →')));
    return;
  }
  box.replaceChildren(el('div', { class: 'grid grid-3' }, goals.slice(0, 3).map((g) => el('div', { class: 'progress-item' },
    el('div', { class: 'progress-head' }, el('strong', {}, g.name), el('span', {}, percent(g.progressPercent))),
    el('div', { class: 'progress' }, bar(g.progressPercent)),
    el('div', { class: 'muted small' }, `${money(g.savedAmount)} of ${money(g.targetAmount)}`)))));
}

function setUpQuickAdd(categories) {
  const form = $('#quick-expense');
  $('#quick-fields').replaceChildren(...expenseFields(categories, {}, 'quick'));
  form.addEventListener('submit', async (e) => {
    e.preventDefault();
    clearErrors(form);
    try {
      const saved = await api('/api/expenses', { method: 'POST', body: expenseBody(formData(form)) });
      toast('Expense added', 'ok');
      form.elements.amount.value = '';
      form.elements.description.value = '';
      showBudgetAlerts(saved.alerts);   // the "Expenditure exceeded!" popup
      await refresh();
    } catch (err) {
      showErrors(form, err);
    }
  });
}
