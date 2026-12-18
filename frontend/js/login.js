const loginForm = document.getElementById('login-form');
const loginError = document.getElementById('login-error');
const loginButton = loginForm.querySelector('button[type="submit"]');

loginForm.addEventListener('submit', async (event) => {
    event.preventDefault();

    loginError.hidden = true;

    const email = document.getElementById('email').value.trim();
    const password = document.getElementById('password').value;

    if (!email || !password) {
        showLoginError('Моля, попълнете всички полета.');
        return;
    }

    loginButton.disabled = true;
    loginButton.textContent = 'Влизане...';

    try {
        await apiRequest('/api/auth/login', {
            method: 'POST',
            body: JSON.stringify({
                email: email,
                password: password
            })
        });

        window.location.href = 'dashboard.html';

    } catch (error) {
        showLoginError(error.message);
    } finally {
        loginButton.disabled = false;
        loginButton.textContent = 'Вход';
    }
});

function showLoginError(message) {
    loginError.textContent = message;
    loginError.hidden = false;
}
