const form = document.querySelector('#demo-login');
const error = document.querySelector('#form-error');

function createDemoToken() {
  const bytes = new Uint8Array(24);
  crypto.getRandomValues(bytes);
  return 'demo_' + Array.from(bytes, byte => byte.toString(16).padStart(2, '0')).join('');
}

form.addEventListener('submit', event => {
  event.preventDefault();
  const values = new FormData(form);
  const email = String(values.get('email') || '').trim();
  const password = String(values.get('password') || '');

  if (!email || !password) {
    error.hidden = false;
    return;
  }

  const url = new URL('/account/autologin/', window.location.origin);
  url.searchParams.set('binding_key', createDemoToken());
  url.searchParams.set('flow_type', 'demo_login');
  window.location.assign(url);
});
