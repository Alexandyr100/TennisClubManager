const registerForm = document.getElementById('register-form');
const registerError = document.getElementById('register-error');
const clubSelect = document.getElementById('club');

async function loadClubs() {
    try {
        const clubs = await apiRequest('/api/clubs');

        clubs.forEach(club => {
            const option = document.createElement('option');

            option.value = club.id;
            option.textContent = club.name;

            clubSelect.appendChild(option);
        });

    } catch (error) {
        console.error('Club loading error:', error);
        showRegisterError('Could not load clubs. Please try again later.');
    }
}

registerForm.addEventListener('submit', (event) => {
    event.preventDefault();

    registerError.hidden = true;

    const firstName = document.getElementById('first-name').value.trim();
    const lastName = document.getElementById('last-name').value.trim();
    const email = document.getElementById('email').value.trim();
    const club = clubSelect.value;
    const password = document.getElementById('password').value;
    const confirmPassword = document.getElementById('confirm-password').value;
    const privacy = document.getElementById('privacy').checked;

    if (!firstName || !lastName || !email || !club || !password || !confirmPassword) {
        showRegisterError('Please fill in all fields.');
        return;
    }

    if (password !== confirmPassword) {
        showRegisterError('Passwords do not match.');
        return;
    }

    if (!privacy) {
        showRegisterError('You must agree to the club rules and privacy policy.');
        return;
    }

    showRegisterError('Registration API integration is not connected yet.');
});

function showRegisterError(message) {
    registerError.textContent = message;
    registerError.hidden = false;
}

loadClubs();
