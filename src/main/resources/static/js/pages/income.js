import { api, query } from '../api.js';
import { initPage, pageError } from '../layout.js';
import { el, $, money, formatDate, formData, showErrors, clearErrors, toast, modal, confirmDialog,
  field, emptyRow, pager, today } from '../ui.js';

let page = 0;

(async function start() {
  try {
    await initPage('income');
    $('#filters').addEventListener('submit', (e) => { e.preventDefault(); page = 0; load(); });
    $('#filters').addEventListener('reset', () => setTimeout(() => { page = 0; load(); }));
    $('#add-income').addEventListener('click', () => openForm());
    await load();
  } catch (e) {
    if (e.status !== 401) pageError(e);
  }
})();

async function load() {
  try {
    const f = formData($('#filters'));
    const result = await api(`/api/incomes${query({ from: f.from, to: f.to, page, size: 20 })}`);
    $('#rows').replaceChildren(...(result.content.length === 0 ? [emptyRow(5, 'No income recorded yet')] : result.content.map((x) => el('tr', {},
      el('td', { class: 'nowrap' }, formatDate(x.receivedOn)),
      el('td', {}, x.source),
      el('td', { class: 'muted' }, x.note || ''),
      el('td', { class: 'right nowrap positive' }, money(x.amount)),
      el('td', { class: 'actions' },
        el('button', { class: 'btn small', type: 'button', onclick: () => openForm(x) }, 'Edit'), ' ',
        el('button', { class: 'btn small danger', type: 'button', onclick: () => remove(x) }, 'Delete'))))));
    $('#pager').replaceChildren(pager(result, (p) => { page = p; load(); }));
  } catch (e) {
    toast(e.message, 'error');
  }
}

function openForm(income = {}) {
  const editing = Boolean(income.id);
  const form = el('form', { novalidate: true },
    el('div', { class: 'form-error hidden', role: 'alert' }),
    el('div', { class: 'row' },
      field('Amount', el('input', { id: 'i-amount', name: 'amount', type: 'number', step: '0.01', min: '0.01', required: true, value: income.amount ?? '' })),
      field('Date received', el('input', { id: 'i-date', name: 'receivedOn', type: 'date', required: true, value: income.receivedOn || today() }))),
    field('Source', el('input', { id: 'i-source', name: 'source', maxlength: '100', required: true, value: income.source || '', placeholder: 'e.g. Salary' })),
    field('Note (optional)', el('input', { id: 'i-note', name: 'note', maxlength: '255', value: income.note || '' })));
  const save = el('button', { class: 'btn primary', type: 'submit' }, editing ? 'Save changes' : 'Add income');
  form.append(el('div', { class: 'modal-foot' }, save));
  const { close } = modal(editing ? 'Edit income' : 'Add income', form);
  form.addEventListener('submit', async (e) => {
    e.preventDefault();
    clearErrors(form);
    save.disabled = true;
    try {
      await api(editing ? `/api/incomes/${income.id}` : '/api/incomes', { method: editing ? 'PUT' : 'POST', body: formData(form) });
      close();
      toast(editing ? 'Income updated' : 'Income added', 'ok');
      load();
    } catch (err) {
      showErrors(form, err);
      save.disabled = false;
    }
  });
}

async function remove(income) {
  if (!(await confirmDialog(`Delete "${income.source}" (${money(income.amount)})?`))) return;
  try {
    await api(`/api/incomes/${income.id}`, { method: 'DELETE' });
    toast('Income deleted', 'ok');
    load();
  } catch (e) {
    toast(e.message, 'error');
  }
}
