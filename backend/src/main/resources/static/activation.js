// Page ouverte par le lien de l'email d'activation (M1).
const field = (id) => document.getElementById(id);
const form = field('form'), message = field('message'), submit = field('submit');

const link = new URLSearchParams(location.hash.slice(1));
field('identifier').value = link.get('identifier') || '';
field('code').value = link.get('code') || '';
// Le code ne reste ni dans la barre d'adresse ni dans l'historique.
history.replaceState(null, '', location.pathname);

const post = (path, body) =>
  fetch('/api/v1/auth/' + path, {
    method: 'POST',
    headers: { 'Content-Type': 'application/json' },
    body: JSON.stringify(body),
  });

function show(text, error) {
  message.textContent = text;
  message.className = error ? 'error' : '';
}

form.addEventListener('submit', async (event) => {
  event.preventDefault();
  submit.disabled = true;
  show('Activation en cours…', false);
  try {
    const response = await post('activate', {
      identifier: field('identifier').value.trim(),
      code: field('code').value.trim(),
      password: field('password').value,
    });
    const body = await response.json().catch(() => ({}));
    if (!response.ok) {
      show(body.message || 'Activation impossible pour le moment.', true);
      return;
    }
    // L'élève se connectera dans l'application : la session ouverte ici est refermée.
    await post('logout', { refreshToken: body.refreshToken }).catch(() => {});
    form.hidden = true;
    show("Compte activé ! Connectez-vous dans l'application.", false);
  } catch (networkError) {
    show('Connexion impossible. Vérifiez le réseau puis réessayez.', true);
  } finally {
    submit.disabled = false;
  }
});
