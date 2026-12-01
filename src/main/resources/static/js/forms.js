// Form builders reused on several pages.
import { el, field, options, today } from './ui.js';

export const PAYMENT_METHODS = [
  { id: 'UPI', name: 'UPI' }, { id: 'CARD', name: 'Card' }, { id: 'CASH', name: 'Cash' },
  { id: 'BANK_TRANSFER', name: 'Bank transfer' }, { id: 'OTHER', name: 'Other' },
];

/** Fields for an expense (create or edit). values = existing expense or {}. */
export function expenseFields(categories, values = {}, idPrefix = 'exp') {
  return [
    el('div', { class: 'row' },
      field('Amount', el('input', { id: `${idPrefix}-amount`, name: 'amount', type: 'number', step: '0.01', min: '0.01', required: true, value: values.amount ?? '' })),
      field('Date', el('input', { id: `${idPrefix}-date`, name: 'spentOn', type: 'date', required: true, value: values.spentOn || today() }))),
    field('Category', el('select', { id: `${idPrefix}-category`, name: 'categoryId', required: true },
      options(categories, values.categoryId, { empty: 'Choose a category…' }))),
    field('Description', el('input', { id: `${idPrefix}-description`, name: 'description', maxlength: '255', required: true, value: values.description || '', placeholder: 'e.g. Groceries' })),
    field('Payment method', el('select', { id: `${idPrefix}-payment`, name: 'paymentMethod' },
      options(PAYMENT_METHODS, values.paymentMethod, { empty: '—' }))),
  ];
}

export function paymentLabel(id) {
  return (PAYMENT_METHODS.find((p) => p.id === id) || { name: '' }).name;
}

/** Converts the form object to the API's types (ids and amounts as numbers). */
export function expenseBody(data) {
  return {
    amount: data.amount,
    categoryId: data.categoryId ? Number(data.categoryId) : null,
    spentOn: data.spentOn,
    description: data.description,
    paymentMethod: data.paymentMethod,
  };
}
