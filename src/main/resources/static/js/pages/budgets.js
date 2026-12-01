import { api, query } from '../api.js';
import { initPage, pageError } from '../layout.js';
import { el, $, money, percent, formatDate, formData, showErrors, clearErrors, toast, modal, confirmDialog,
  field, options, bar, levelClass, today } from '../ui.js';

const PERIODS = [{ id: 'MONTHLY', name: 'Monthly (calendar month)' }, { id: 'WEEKLY', name: 'Weekly (Mon–Sun)' }, { id: 'CUSTOM', name: 'Custom dates' }];
let categories = [];
let budgets = [];

(async function start() {
  try {
    await initPage('budgets');
    categories = await api('/api/categories');
    $('#status-date').value = today();
    $('#status-date').addEventListener('change', load);
    $('#add-budget').addEventListener('click', () => openForm());
    await load();
  } catch (e) {
    if (e.status !== 401) pageError(e);
  }
})();

async function load() {
  const [statuses, list] = await Promise.all([
    api(`/api/budgets/status${query({ date: $('#status-date').value })}`),
    api('/api/budgets'),
  ]);
  budgets = list;
  const box = $('#statuses');
  if (statuses.length === 0) {
    box.replaceChildren(el('p', { class: 'muted' }, 'No budgets yet. Create one to get alerts when you overspend.'));
    return;
  }
  box.replaceChildren(...statuses.map((s) => {
    const budget = budgets.find((b) => b.id === s.budgetId);
    return el('div', { class: 'progress-item' },
      el('div', { class: 'progress-head' },
        el('span', {}, el('strong', {}, s.name), ' ',
          el('span', { class: 'muted small' }, `${s.categoryName} · ${s.period.toLowerCase()} · ${formatDate(s.periodStart)} – ${formatDate(s.periodEnd)}`),
          budget && !budget.active ? el('span', { class: 'pill' }, ' paused') : null),
        el('span', { class: 'nowrap' },
          el('span', { class: `pill ${levelClass(s.level) || 'ok'}` }, s.level === 'OK' ? 'On track' : s.level === 'WARNING' ? 'Warning' : 'Exceeded'), ' ',
          el('button', { class: 'btn small', type: 'button', onclick: () => openForm(budget) }, 'Edit'), ' ',
          el('button', { class: 'btn small danger', type: 'button', onclick: () => remove(budget) }, 'Delete'))),
      el('div', { class: `progress ${levelClass(s.level)}` }, bar(s.percentUsed)),
      el('div', { class: 'muted small' }, `${money(s.spent)} of ${money(s.limit)} (${percent(s.percentUsed)}) · `,
        Number(s.remaining) >= 0 ? `${money(s.remaining)} left` : `${money(-s.remaining)} over the limit`));
  }));
}

function openForm(budget = {}) {
  const editing = Boolean(budget.id);
  const period = el('select', { id: 'b-period', name: 'period', required: true }, options(PERIODS, budget.period || 'MONTHLY'));
  const customDates = el('div', { class: 'row' },
    field('Start date', el('input', { id: 'b-start', name: 'startDate', type: 'date', value: budget.startDate || '' })),
    field('End date', el('input', { id: 'b-end', name: 'endDate', type: 'date', value: budget.endDate || '' })));
  const form = el('form', { novalidate: true },
    el('div', { class: 'form-error hidden', role: 'alert' }),
    field('Name', el('input', { id: 'b-name', name: 'name', maxlength: '100', required: true, value: budget.name || '', placeholder: 'e.g. Food budget' })),
    el('div', { class: 'row' },
      field('Limit', el('input', { id: 'b-amount', name: 'amount', type: 'number', step: '0.01', min: '0.01', required: true, value: budget.amount ?? '' })),
      field('Warn at (% of limit)', el('input', { id: 'b-threshold', name: 'alertThresholdPercent', type: 'number', min: '1', max: '100', value: budget.alertThresholdPercent ?? 80 }))),
    field('Category', el('select', { id: 'b-category', name: 'categoryId' }, options(categories, budget.categoryId, { empty: 'All spending' }))),
    field('Period', period),
    customDates,
    el('label', { class: 'check' }, el('input', { type: 'checkbox', name: 'active', checked: budget.active !== false }), 'Active (sends alerts)'));
  const toggleDates = () => customDates.classList.toggle('hidden', period.value !== 'CUSTOM');
  period.addEventListener('change', toggleDates);
  toggleDates();

  const save = el('button', { class: 'btn primary', type: 'submit' }, editing ? 'Save changes' : 'Create budget');
  form.append(el('div', { class: 'modal-foot' }, save));
  const { close } = modal(editing ? 'Edit budget' : 'New budget', form);
  form.addEventListener('submit', async (e) => {
    e.preventDefault();
    clearErrors(form);
    const data = formData(form);
    const custom = data.period === 'CUSTOM';
    const body = { ...data, categoryId: data.categoryId ? Number(data.categoryId) : null,
      startDate: custom ? data.startDate : null, endDate: custom ? data.endDate : null };
    save.disabled = true;
    try {
      await api(editing ? `/api/budgets/${budget.id}` : '/api/budgets', { method: editing ? 'PUT' : 'POST', body });
      close();
      toast(editing ? 'Budget updated' : 'Budget created', 'ok');
      load();
    } catch (err) {
      // The cross-field rule (CUSTOM needs dates) comes back as "periodDatesValid".
      if (err.errors && err.errors.periodDatesValid) err.errors.startDate = err.errors.periodDatesValid;
      showErrors(form, err);
      save.disabled = false;
    }
  });
}

async function remove(budget) {
  if (!budget || !(await confirmDialog(`Delete the budget "${budget.name}"?`))) return;
  try {
    await api(`/api/budgets/${budget.id}`, { method: 'DELETE' });
    toast('Budget deleted', 'ok');
    load();
  } catch (e) {
    toast(e.message, 'error');
  }
}
