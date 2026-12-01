import { api } from '../api.js';
import { initPage, pageError } from '../layout.js';
import { el, $, money, percent, formatDate, formData, showErrors, clearErrors, toast, modal, confirmDialog,
  field, bar } from '../ui.js';

(async function start() {
  try {
    await initPage('savings');
    $('#add-goal').addEventListener('click', () => openForm());
    await load();
  } catch (e) {
    if (e.status !== 401) pageError(e);
  }
})();

async function load() {
  const goals = await api('/api/savings-goals');
  const box = $('#goals');
  if (goals.length === 0) {
    box.replaceChildren(el('div', { class: 'card' }, el('p', { class: 'muted' }, 'No goals yet. An emergency fund is a great first one.')));
    return;
  }
  box.replaceChildren(...goals.map((g) => el('section', { class: 'card' },
    el('div', { class: 'progress-head' },
      el('h2', {}, g.name),
      g.completed ? el('span', { class: 'pill ok' }, 'Reached!') : g.overdue ? el('span', { class: 'pill danger' }, 'Past target date') : null),
    el('div', { class: 'stat' }, el('div', { class: 'value' }, money(g.savedAmount)),
      el('div', { class: 'hint' }, `of ${money(g.targetAmount)} · ${percent(g.progressPercent)}`)),
    el('div', { class: 'progress' }, bar(g.progressPercent)),
    el('p', { class: 'muted small' },
      g.targetDate ? `Target date: ${formatDate(g.targetDate)}` : 'No target date',
      g.monthlyNeeded ? ` · save ${money(g.monthlyNeeded)} per month for ${g.monthsLeft} month(s) to make it` : ''),
    el('div', {},
      el('button', { class: 'btn small primary', type: 'button', onclick: () => contribute(g, 1) }, '+ Add money'), ' ',
      el('button', { class: 'btn small', type: 'button', onclick: () => contribute(g, -1), disabled: Number(g.savedAmount) <= 0 }, '− Withdraw'), ' ',
      el('button', { class: 'btn small', type: 'button', onclick: () => openForm(g) }, 'Edit'), ' ',
      el('button', { class: 'btn small danger', type: 'button', onclick: () => remove(g) }, 'Delete')))));
}

function contribute(goal, sign) {
  const form = el('form', { novalidate: true },
    el('div', { class: 'form-error hidden', role: 'alert' }),
    field(sign > 0 ? 'Amount to add' : 'Amount to withdraw',
      el('input', { id: 'c-amount', name: 'amount', type: 'number', step: '0.01', min: '0.01', required: true })));
  const save = el('button', { class: 'btn primary', type: 'submit' }, sign > 0 ? 'Add' : 'Withdraw');
  form.append(el('div', { class: 'modal-foot' }, save));
  const { close } = modal(`${goal.name}: ${sign > 0 ? 'add money' : 'withdraw'}`, form);
  form.addEventListener('submit', async (e) => {
    e.preventDefault();
    clearErrors(form);
    const amount = formData(form).amount;
    if (!amount || amount <= 0) { showErrors(form, { message: 'Enter an amount above 0' }); return; }
    save.disabled = true;
    try {
      const updated = await api(`/api/savings-goals/${goal.id}/contributions`, { method: 'POST', body: { amount: sign * amount } });
      close();
      toast(updated.completed ? `Goal reached: ${goal.name}! 🎉` : 'Saved', 'ok');
      load();
    } catch (err) {
      showErrors(form, err);
      save.disabled = false;
    }
  });
}

function openForm(goal = {}) {
  const editing = Boolean(goal.id);
  const form = el('form', { novalidate: true },
    el('div', { class: 'form-error hidden', role: 'alert' }),
    field('Name', el('input', { id: 'g-name', name: 'name', maxlength: '100', required: true, value: goal.name || '', placeholder: 'e.g. Emergency fund' })),
    el('div', { class: 'row' },
      field('Target amount', el('input', { id: 'g-target', name: 'targetAmount', type: 'number', step: '0.01', min: '0.01', required: true, value: goal.targetAmount ?? '' })),
      field('Target date (optional)', el('input', { id: 'g-date', name: 'targetDate', type: 'date', value: goal.targetDate || '' }))));
  const save = el('button', { class: 'btn primary', type: 'submit' }, editing ? 'Save changes' : 'Create goal');
  form.append(el('div', { class: 'modal-foot' }, save));
  const { close } = modal(editing ? 'Edit goal' : 'New savings goal', form);
  form.addEventListener('submit', async (e) => {
    e.preventDefault();
    clearErrors(form);
    save.disabled = true;
    try {
      await api(editing ? `/api/savings-goals/${goal.id}` : '/api/savings-goals', { method: editing ? 'PUT' : 'POST', body: formData(form) });
      close();
      toast(editing ? 'Goal updated' : 'Goal created', 'ok');
      load();
    } catch (err) {
      showErrors(form, err);
      save.disabled = false;
    }
  });
}

async function remove(goal) {
  if (!(await confirmDialog(`Delete the goal "${goal.name}"?`))) return;
  try {
    await api(`/api/savings-goals/${goal.id}`, { method: 'DELETE' });
    toast('Goal deleted', 'ok');
    load();
  } catch (e) {
    toast(e.message, 'error');
  }
}
