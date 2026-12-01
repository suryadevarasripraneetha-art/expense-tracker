import { api, query } from '../api.js';
import { initPage, pageError } from '../layout.js';
import { el, $, money, percent, thisMonth, monthRange, formData, bar, levelClass, emptyRow, chartTheme, colorDot } from '../ui.js';

const charts = {};

(async function start() {
  try {
    await initPage('analysis');
    const requested = new URLSearchParams(location.search).get('month');
    const month = /^\d{4}-\d{2}$/.test(requested || '') ? requested : thisMonth();
    $('#month').value = month;
    $('#month').addEventListener('change', () => {
      history.replaceState(null, '', `?month=${$('#month').value}`);
      loadMonth($('#month').value);
    });
    const { from, to } = monthRange(month);
    $('#c-from').value = from;
    $('#c-to').value = to;
    $('#custom').addEventListener('submit', (e) => { e.preventDefault(); loadCustom(); });
    await Promise.all([loadMonth(month), loadYear(), loadCustom()]);
  } catch (e) {
    if (e.status !== 401) pageError(e);
  }
})();

function draw(id, config) {
  if (!window.Chart) return;
  if (charts[id]) charts[id].destroy();
  const theme = chartTheme();
  config.options = {
    maintainAspectRatio: false,
    plugins: { legend: { labels: { color: theme.text } }, tooltip: { callbacks: { label: (c) => ` ${c.dataset.label || c.label}: ${money(c.raw)}` } } },
    scales: config.type === 'doughnut' ? undefined : {
      x: { ticks: { color: theme.text }, grid: { color: theme.grid } },
      y: { ticks: { color: theme.text, callback: (v) => money(v) }, grid: { color: theme.grid } },
    },
    ...config.options,
  };
  charts[id] = new window.Chart(document.getElementById(id), config);
}

function change(value, invert) {
  if (value === null || value === undefined) return '';
  const up = Number(value) > 0;
  const good = invert ? !up : up;
  return el('span', { class: Number(value) === 0 ? '' : good ? 'positive' : 'negative' },
    `${up ? '▲' : Number(value) < 0 ? '▼' : '='} ${Math.abs(Number(value)).toFixed(1)}% vs last month`);
}

async function loadMonth(month) {
  const report = await api(`/api/analysis/monthly-report${query({ month })}`);
  const s = report.summary;
  const [y, m] = month.split('-').map(Number);
  $('#report-title').textContent = new Date(y, m - 1, 1).toLocaleDateString('en-IN', { month: 'long', year: 'numeric' });

  $('#s-income').textContent = money(s.totalIncome);
  $('#s-income-change').replaceChildren(change(s.previousPeriod.incomeChangePercent, false));
  $('#s-expenses').textContent = money(s.totalExpenses);
  $('#s-expenses-change').replaceChildren(change(s.previousPeriod.expensesChangePercent, true));
  $('#s-net').textContent = money(s.netSavings);
  $('#s-net').className = `value ${Number(s.netSavings) < 0 ? 'negative' : 'positive'}`;
  $('#s-rate').textContent = percent(s.savingsRatePercent);
  $('#s-daily').textContent = `${money(s.averageDailySpend)} spent per day on average`;

  $('#highlights').replaceChildren(...report.highlights.map((h) => el('li', {}, h)));

  const cats = report.byCategory;
  $('#category-rows').replaceChildren(...(cats.length === 0 ? [emptyRow(3, 'No expenses this month')] : cats.map((c) => el('tr', {},
    el('td', {}, colorDot(c.color), c.name, el('span', { class: 'muted small' }, ` (${c.expenseCount})`)),
    el('td', { class: 'right nowrap' }, money(c.total)),
    el('td', { class: 'right' }, percent(c.percentOfSpending))))));
  draw('chart-category', {
    type: 'doughnut',
    data: { labels: cats.map((c) => c.name), datasets: [{ data: cats.map((c) => Number(c.total)), backgroundColor: cats.map((c) => c.color), borderWidth: 0 }] },
    options: { plugins: { legend: { position: 'right', labels: { color: chartTheme().text } } } },
  });

  const theme = chartTheme();
  draw('chart-weekly', {
    type: 'bar',
    data: {
      labels: report.weekly.map((w) => w.label.replace('Week of ', '')),
      datasets: [
        { label: 'Income', data: report.weekly.map((w) => Number(w.income)), backgroundColor: theme.ok },
        { label: 'Expenses', data: report.weekly.map((w) => Number(w.expenses)), backgroundColor: theme.danger },
      ],
    },
  });

  $('#budgets').replaceChildren(...(report.budgets.length === 0 ? [el('p', { class: 'muted' }, 'No budgets.')] : report.budgets.map((b) => el('div', { class: 'progress-item' },
    el('div', { class: 'progress-head' }, el('strong', {}, b.name), el('span', {}, `${money(b.spent)} / ${money(b.limit)}`)),
    el('div', { class: `progress ${levelClass(b.level)}` }, bar(b.percentUsed))))));
}

async function loadYear() {
  const now = new Date();
  const start = new Date(now.getFullYear(), now.getMonth() - 11, 1);
  const from = `${start.getFullYear()}-${String(start.getMonth() + 1).padStart(2, '0')}-01`;
  const { to } = monthRange(thisMonth());
  const points = await api(`/api/analysis/trend${query({ from, to, granularity: 'MONTH' })}`);
  const theme = chartTheme();
  draw('chart-year', {
    type: 'line',
    data: {
      labels: points.map((p) => p.label),
      datasets: [
        { label: 'Income', data: points.map((p) => Number(p.income)), borderColor: theme.ok, backgroundColor: theme.ok, tension: 0.25 },
        { label: 'Expenses', data: points.map((p) => Number(p.expenses)), borderColor: theme.danger, backgroundColor: theme.danger, tension: 0.25 },
        { label: 'Net', data: points.map((p) => Number(p.net)), borderColor: theme.primary, backgroundColor: theme.primary, borderDash: [6, 4], tension: 0.25 },
      ],
    },
  });
}

async function loadCustom() {
  const errorBox = $('#custom-error');
  errorBox.classList.add('hidden');
  const f = formData($('#custom'));
  try {
    const [summary, points] = await Promise.all([
      api(`/api/analysis/summary${query({ from: f.from, to: f.to })}`),
      api(`/api/analysis/trend${query({ from: f.from, to: f.to, granularity: f.granularity })}`),
    ]);
    $('#custom-stats').replaceChildren(
      stat('Income', money(summary.totalIncome)), stat('Expenses', money(summary.totalExpenses)),
      stat('Net savings', money(summary.netSavings)), stat('Days', String(summary.days)));
    const theme = chartTheme();
    draw('chart-custom', {
      type: 'bar',
      data: {
        labels: points.map((p) => p.label.replace('Week of ', '')),
        datasets: [
          { label: 'Income', data: points.map((p) => Number(p.income)), backgroundColor: theme.ok },
          { label: 'Expenses', data: points.map((p) => Number(p.expenses)), backgroundColor: theme.danger },
        ],
      },
    });
  } catch (e) {
    errorBox.textContent = e.message;
    errorBox.classList.remove('hidden');
  }
}

function stat(label, value) {
  return el('div', { class: 'card stat' }, el('div', { class: 'label' }, label), el('div', { class: 'value' }, value));
}
