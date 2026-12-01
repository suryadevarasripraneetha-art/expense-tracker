import { api, query } from '../api.js';
import { initPage, pageError } from '../layout.js';
import { el, $, money, formatDate, formData, showErrors, clearErrors, showBudgetAlerts, toast, modal,
  confirmDialog, options, emptyRow, pager, colorDot } from '../ui.js';
import { expenseFields, expenseBody, paymentLabel, PAYMENT_METHODS } from '../forms.js';

let categories = [];
let page = 0;

(async function start() {
  try {
    await initPage('expenses');
    categories = await api('/api/categories');
    $('#f-category').replaceChildren(...options(categories, '', { empty: 'All categories' }));
    $('#f-payment').replaceChildren(...options(PAYMENT_METHODS, '', { empty: 'Any' }));
    $('#filters').addEventListener('submit', (e) => { e.preventDefault(); page = 0; load(); });
    $('#filters').addEventListener('reset', () => setTimeout(() => { page = 0; load(); }));
    $('#add-expense').addEventListener('click', () => openForm());
    $('#export-csv').addEventListener('click', exportCsv);
    await load();
  } catch (e) {
    if (e.status !== 401) pageError(e);
  }
})();

function filterParams() {
  const f = formData($('#filters'));
  return { from: f.from, to: f.to, categoryId: f.categoryId, minAmount: f.minAmount, maxAmount: f.maxAmount,
    paymentMethod: f.paymentMethod, q: f.q, sort: f.sort };
}

async function load() {
  try {
    const result = await api(`/api/expenses${query({ ...filterParams(), page, size: 20 })}`);
    const body = $('#rows');
    body.replaceChildren(...(result.content.length === 0 ? [emptyRow(6, 'No expenses match these filters')]
      : result.content.map(row)));
    $('#pager').replaceChildren(pager(result, (p) => { page = p; load(); }));
  } catch (e) {
    toast(e.message, 'error');
  }
}

function row(x) {
  return el('tr', {},
    el('td', { class: 'nowrap' }, formatDate(x.spentOn)),
    el('td', {}, x.description),
    el('td', {}, colorDot(x.categoryColor), x.categoryName),
    el('td', {}, paymentLabel(x.paymentMethod)),
    el('td', { class: 'right nowrap' }, money(x.amount)),
    el('td', { class: 'actions' },
      el('button', { class: 'btn small', type: 'button', onclick: () => openForm(x) }, 'Edit'), ' ',
      el('button', { class: 'btn small danger', type: 'button', onclick: () => remove(x) }, 'Delete')));
}

function openForm(expense) {
  const form = el('form', { novalidate: true }, el('div', { class: 'form-error hidden', role: 'alert' }), ...expenseFields(categories, expense || {}));
  const save = el('button', { class: 'btn primary', type: 'submit' }, expense ? 'Save changes' : 'Add expense');
  form.append(el('div', { class: 'modal-foot' }, save));
  const { close } = modal(expense ? 'Edit expense' : 'Add expense', form);
  form.addEventListener('submit', async (e) => {
    e.preventDefault();
    clearErrors(form);
    save.disabled = true;
    try {
      const saved = await api(expense ? `/api/expenses/${expense.id}` : '/api/expenses',
        { method: expense ? 'PUT' : 'POST', body: expenseBody(formData(form)) });
      close();
      toast(expense ? 'Expense updated' : 'Expense added', 'ok');
      showBudgetAlerts(saved.alerts);
      load();
    } catch (err) {
      showErrors(form, err);
      save.disabled = false;
    }
  });
}

async function remove(expense) {
  if (!(await confirmDialog(`Delete "${expense.description}" (${money(expense.amount)})?`))) return;
  try {
    await api(`/api/expenses/${expense.id}`, { method: 'DELETE' });
    toast('Expense deleted', 'ok');
    load();
  } catch (e) {
    toast(e.message, 'error');
  }
}

/**
 * CSV download (phase 8 endpoint). It needs the access token, so we can't use a plain
 * link: fetch the file, then hand the browser a temporary blob: URL to save.
 */
async function exportCsv() {
  try {
    const { sort, ...filters } = filterParams();
    const res = await api(`/api/expenses/export.csv${query(filters)}`, { raw: true });
    if (!res.ok) throw new Error(`Export failed (${res.status})`);
    const url = URL.createObjectURL(await res.blob());
    const link = el('a', { href: url, download: `expenses-${new Date().toISOString().slice(0, 10)}.csv` });
    document.body.append(link);
    link.click();
    link.remove();
    URL.revokeObjectURL(url);
  } catch (e) {
    toast(e.message, 'error');
  }
}
