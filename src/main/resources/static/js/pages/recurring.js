import { api } from '../api.js';
import { initPage, pageError } from '../layout.js';
import { el, $, money, formatDate, formData, showErrors, clearErrors, toast, modal, confirmDialog,
  field, options, emptyRow, today, colorDot } from '../ui.js';
import { PAYMENT_METHODS } from '../forms.js';

const FREQUENCIES = [{ id: 'MONTHLY', name: 'Monthly' }, { id: 'WEEKLY', name: 'Weekly' }, { id: 'YEARLY', name: 'Yearly' }];
let categories = [];

(async function start() {
  try {
    await initPage('recurring');
    categories = await api('/api/categories');
    $('#add-recurring').addEventListener('click', () => openForm());
    await load();
  } catch (e) {
    if (e.status !== 401) pageError(e);
  }
})();

async function load() {
  const items = await api('/api/recurring-expenses');
  $('#rows').replaceChildren(...(items.length === 0 ? [emptyRow(6, 'Nothing recurring yet. Rent is a good one to add.')] : items.map((r) => {
    const color = (categories.find((c) => c.id === r.categoryId) || {}).color;
    return el('tr', {},
      el('td', {}, r.description, r.active ? null : el('span', { class: 'pill' }, ' finished/paused')),
      el('td', {}, colorDot(color), r.categoryName),
      el('td', {}, r.frequency.toLowerCase(), el('div', { class: 'muted small' }, `since ${formatDate(r.startDate)}${r.endDate ? ` until ${formatDate(r.endDate)}` : ''}`)),
      el('td', { class: 'nowrap' }, r.active ? formatDate(r.nextRunDate) : '–'),
      el('td', { class: 'right nowrap' }, money(r.amount)),
      el('td', { class: 'actions' },
        el('button', { class: 'btn small', type: 'button', onclick: () => openForm(r) }, 'Edit'), ' ',
        el('button', { class: 'btn small danger', type: 'button', onclick: () => remove(r) }, 'Delete')));
  })));
}

function openForm(r = {}) {
  const editing = Boolean(r.id);
  const form = el('form', { novalidate: true },
    el('div', { class: 'form-error hidden', role: 'alert' }),
    field('Description', el('input', { id: 'r-desc', name: 'description', maxlength: '255', required: true, value: r.description || '', placeholder: 'e.g. Rent' })),
    el('div', { class: 'row' },
      field('Amount', el('input', { id: 'r-amount', name: 'amount', type: 'number', step: '0.01', min: '0.01', required: true, value: r.amount ?? '' })),
      field('Repeats', el('select', { id: 'r-frequency', name: 'frequency' }, options(FREQUENCIES, r.frequency || 'MONTHLY')))),
    el('div', { class: 'row' },
      field('Category', el('select', { id: 'r-category', name: 'categoryId', required: true }, options(categories, r.categoryId, { empty: 'Choose…' }))),
      field('Payment method', el('select', { id: 'r-payment', name: 'paymentMethod' }, options(PAYMENT_METHODS, r.paymentMethod, { empty: '—' })))),
    el('div', { class: 'row' },
      field('First date', el('input', { id: 'r-start', name: 'startDate', type: 'date', required: true, value: r.startDate || today() })),
      field('Last date (optional)', el('input', { id: 'r-end', name: 'endDate', type: 'date', value: r.endDate || '' }))),
    el('label', { class: 'check' }, el('input', { type: 'checkbox', name: 'active', checked: r.active !== false }), 'Active'));
  const save = el('button', { class: 'btn primary', type: 'submit' }, editing ? 'Save changes' : 'Create');
  form.append(el('div', { class: 'modal-foot' }, save));
  const { close } = modal(editing ? 'Edit recurring expense' : 'New recurring expense', form);
  form.addEventListener('submit', async (e) => {
    e.preventDefault();
    clearErrors(form);
    const data = formData(form);
    save.disabled = true;
    try {
      const saved = await api(editing ? `/api/recurring-expenses/${r.id}` : '/api/recurring-expenses',
        { method: editing ? 'PUT' : 'POST', body: { ...data, categoryId: data.categoryId ? Number(data.categoryId) : null } });
      close();
      toast(saved.occurrencesGenerated > (r.occurrencesGenerated || 0) ? 'Saved. Today\'s expense was added too.' : 'Saved', 'ok');
      load();
    } catch (err) {
      if (err.errors && err.errors.datesValid) err.errors.endDate = err.errors.datesValid;
      showErrors(form, err);
      save.disabled = false;
    }
  });
}

async function remove(r) {
  if (!(await confirmDialog(`Stop and delete "${r.description}"? Expenses already added are kept.`))) return;
  try {
    await api(`/api/recurring-expenses/${r.id}`, { method: 'DELETE' });
    toast('Deleted', 'ok');
    load();
  } catch (e) {
    toast(e.message, 'error');
  }
}
