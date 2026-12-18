async function getCurrentUser() {
    try {
        return await apiRequest('/api/users/me');
    } catch (error) {
        console.error('Could not load user:', error);
        window.location.href = 'login.html';
    }
}

async function logoutUser() {
    try {
        await apiRequest('/api/auth/logout', {
            method: 'POST'
        });

        window.location.href = 'login.html';

    } catch (error) {
        console.error('Logout error:', error);
        alert('Could not log out. Please try again.');
    }
}

const logoutButton = document.getElementById('logout-button');

if (logoutButton) {
    logoutButton.addEventListener('click', logoutUser);
}