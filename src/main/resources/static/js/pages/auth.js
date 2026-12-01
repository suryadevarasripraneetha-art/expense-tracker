// Login, signup, forgot/reset password, email verification and the start page.
import { api, saveSession, refreshSession, safeNext } from '../api.js';
import { $, formData, showErrors, clearErrors } from '../ui.js';

const params = new URLSearchParams(location.search);
const pages = { index, login, signup, forgot, reset, verify };
(pages[document.body.dataset.page] || (() => {}))();

/** "/" : logged in (the refresh cookie still works) -> dashboard, otherwise -> login. */
async function index() {
  try {
    await refreshSession();
    location.replace('/dashboard.html');
  } catch {
    location.replace('/login.html');
  }
}

function submitting(form, busy) {
  form.querySelectorAll('button[type=submit]').forEach((b) => { b.disabled = busy; });
}

async function login() {
  const form = $('#login-form');
  if (params.get('reset') === '1') showOk(form, 'Password changed. Please log in with your new password.');
  if (params.get('verified') === '1') showOk(form, 'Email confirmed. You can log in now.');
  form.addEventListener('submit', async (e) => {
    e.preventDefault();
    clearErrors(form);
    submitting(form, true);
    try {
      const auth = await api('/api/auth/login', { method: 'POST', auth: false, body: formData(form) });
      saveSession(auth);
      location.href = safeNext(params.get('next'));
    } catch (err) {
      showErrors(form, err);
      submitting(form, false);
    }
  });
}

async function signup() {
  const form = $('#signup-form');
  form.addEventListener('submit', async (e) => {
    e.preventDefault();
    clearErrors(form);
    const data = formData(form);
    if (data.password !== data.confirmPassword) {
      showErrors(form, { message: 'Passwords do not match', errors: { confirmPassword: 'must match the password' } });
      return;
    }
    submitting(form, true);
    try {
      await api('/api/auth/signup', { method: 'POST', auth: false,
        body: { fullName: data.fullName, email: data.email, password: data.password } });
      // Log straight in; the dashboard reminds them to confirm their email.
      const auth = await api('/api/auth/login', { method: 'POST', auth: false,
        body: { email: data.email, password: data.password, rememberMe: false } });
      saveSession(auth);
      location.href = '/dashboard.html';
    } catch (err) {
      showErrors(form, err);
      submitting(form, false);
    }
  });
}

async function forgot() {
  const form = $('#forgot-form');
  form.addEventListener('submit', async (e) => {
    e.preventDefault();
    clearErrors(form);
    submitting(form, true);
    try {
      const res = await api('/api/auth/forgot-password', { method: 'POST', auth: false, body: formData(form) });
      showOk(form, res.message);
      form.reset();
    } catch (err) {
      showErrors(form, err);
    }
    submitting(form, false);
  });
}

async function reset() {
  const form = $('#reset-form');
  const token = params.get('token');
  if (!token) {
    showErrors(form, { message: 'This link is incomplete. Please use the link from the email again.' });
    submitting(form, true);
    return;
  }
  form.addEventListener('submit', async (e) => {
    e.preventDefault();
    clearErrors(form);
    const data = formData(form);
    if (data.newPassword !== data.confirmPassword) {
      showErrors(form, { message: 'Passwords do not match', errors: { confirmPassword: 'must match the new password' } });
      return;
    }
    submitting(form, true);
    try {
      await api('/api/auth/reset-password', { method: 'POST', auth: false, body: { token, newPassword: data.newPassword } });
      location.href = '/login.html?reset=1';
    } catch (err) {
      showErrors(form, err);
      submitting(form, false);
    }
  });
}

async function verify() {
  const status = $('#verify-status');
  const token = params.get('token');
  if (!token) {
    status.className = 'form-error';
    status.textContent = 'This link is incomplete. Please use the link from the email again.';
    return;
  }
  try {
    await api('/api/auth/verify-email', { method: 'POST', auth: false, body: { token } });
    status.className = 'form-ok';
    status.textContent = 'Your email address is confirmed. Thank you!';
    $('#verify-next').classList.remove('hidden');
  } catch (err) {
    status.className = 'form-error';
    status.textContent = err.message;
  }
}

function showOk(form, message) {
  let box = form.querySelector('.form-ok');
  if (!box) {
    box = document.createElement('div');
    box.className = 'form-ok';
    form.prepend(box);
  }
  box.textContent = message;
}
