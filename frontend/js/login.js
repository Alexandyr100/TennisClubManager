
const loginForm = document.getElementById('login-form');
const loginError = document.getElementById('login-error');

loginForm.addEventListener('submit', async (event) => {
    event.preventDefault();

    loginError.hidden = true;

    const email = document.getElementById('email').value.trim();
    const password = document.getElementById('password').value;

    if (!email || !password) {
        showLoginError('Please fill in all fields.');
        return;
    }

    try {
        // Backend integration here?
        //endpoint?

        console.log('Login form validated:', email);

        showLoginError('Login API integration is not connected yet.');

    } catch (error) {
        showLoginError(error.message);
    }
});

function showLoginError(message) {
    loginError.textContent = message;
    loginError.hidden = false;
}
