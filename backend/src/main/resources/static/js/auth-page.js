const EMAIL_PATTERN = /^[^\s@]+@[^\s@]+\.[^\s@]+$/;

const screens = {
    login: {
        tab: document.getElementById('tab-login'),
        panel: document.getElementById('login-screen')
    },
    register: {
        tab: document.getElementById('tab-register'),
        panel: document.getElementById('register-screen')
    }
};

const loginForm = document.getElementById('login-form');
const loginError = document.getElementById('login-error');
const registerForm = document.getElementById('register-form');
const registerError = document.getElementById('register-error');
const clubSelect = document.getElementById('club');
const clubPreview = document.getElementById('club-preview');
const clubAddress = document.getElementById('club-address');
const clubMapNode = document.getElementById('club-map');

let clubs = [];
let clubMap = null;

function screenFromHash() {
    return window.location.hash === '#register' ? 'register' : 'login';
}

function showScreen(name) {
    Object.entries(screens).forEach(([key, screen]) => {
        const active = key === name;
        screen.tab.setAttribute('aria-selected', String(active));
        screen.panel.hidden = !active;
    });
    if (name === 'register' && clubMap) {
        clubMap.refresh();
    }
}

screens.login.tab.addEventListener('click', () => {
    window.location.hash = '#login';
});

screens.register.tab.addEventListener('click', () => {
    window.location.hash = '#register';
});

window.addEventListener('hashchange', () => showScreen(screenFromHash()));

function createField(input, errorNode, rule) {
    let touched = false;
    const field = {
        validate(forceShow) {
            if (forceShow) {
                touched = true;
            }
            const message = rule(input);
            const show = touched && Boolean(message);
            input.setAttribute('aria-invalid', String(show));
            errorNode.textContent = show ? message : '';
            errorNode.hidden = !show;
            return !message;
        }
    };
    const eventName = input.type === 'checkbox' || input.tagName === 'SELECT' ? 'change' : 'input';
    input.addEventListener(eventName, () => {
        touched = true;
        field.validate();
    });
    input.addEventListener('blur', () => {
        if (input.value !== '' || input.type === 'checkbox') {
            touched = true;
        }
        field.validate();
    });
    return field;
}

function byId(id) {
    return document.getElementById(id);
}

function emailRule(input) {
    const value = input.value.trim();
    if (!value) {
        return 'Въведете имейл адрес.';
    }
    return EMAIL_PATTERN.test(value) ? '' : 'Въведете валиден имейл адрес.';
}

const loginFields = [
    createField(byId('login-email'), byId('login-email-error'), emailRule),
    createField(byId('login-password'), byId('login-password-error'),
        input => input.value ? '' : 'Въведете парола.')
];

const registerFields = [
    createField(byId('first-name'), byId('first-name-error'),
        input => input.value.trim() ? '' : 'Въведете име.'),
    createField(byId('last-name'), byId('last-name-error'),
        input => input.value.trim() ? '' : 'Въведете фамилия.'),
    createField(byId('register-email'), byId('register-email-error'), emailRule),
    createField(byId('register-password'), byId('register-password-error'),
        input => input.value.length >= 8 ? '' : 'Паролата трябва да е поне 8 символа.'),
    createField(clubSelect, byId('club-error'),
        input => input.value ? '' : 'Изберете клуб.'),
    createField(byId('privacy'), byId('privacy-error'),
        input => input.checked ? '' : 'Необходимо е съгласие с политиката за защита на личните данни.')
];

function validateAll(fields) {
    return fields.map(field => field.validate(true)).every(Boolean);
}

function setBusy(form, busy) {
    form.querySelectorAll('button[type="submit"]').forEach(button => {
        button.disabled = busy;
    });
}

async function login(email, password) {
    await apiRequest('/api/auth/login', {
        method: 'POST',
        body: { email, password },
        errors: { 401: 'Грешен имейл или парола.' }
    });
    window.location.href = 'dashboard.html';
}

loginForm.addEventListener('submit', async event => {
    event.preventDefault();
    showFormError(loginError, '');
    if (!validateAll(loginFields)) {
        showFormError(loginError, 'Липсват задължителни данни.');
        return;
    }
    setBusy(loginForm, true);
    try {
        await login(byId('login-email').value.trim(), byId('login-password').value);
    } catch (error) {
        showFormError(loginError, error.message);
        setBusy(loginForm, false);
    }
});

registerForm.addEventListener('submit', async event => {
    event.preventDefault();
    showFormError(registerError, '');
    if (!validateAll(registerFields)) {
        showFormError(registerError, 'Липсват задължителни данни. Проверете отбелязаните полета.');
        return;
    }
    const email = byId('register-email').value.trim();
    const password = byId('register-password').value;
    setBusy(registerForm, true);
    try {
        await apiRequest('/api/auth/register', {
            method: 'POST',
            body: {
                firstName: byId('first-name').value.trim(),
                lastName: byId('last-name').value.trim(),
                email,
                password,
                clubId: clubSelect.value,
                privacyPolicyAccepted: byId('privacy').checked
            },
            errors: {
                400: 'Липсват задължителни данни или съгласие с политиката за защита на личните данни.',
                409: 'Този имейл вече е регистриран.'
            }
        });
    } catch (error) {
        showFormError(registerError, error.message);
        setBusy(registerForm, false);
        return;
    }
    try {
        await login(email, password);
    } catch (error) {
        setBusy(registerForm, false);
        window.location.hash = '#login';
        byId('login-email').value = email;
        showFormError(loginError, 'Профилът е създаден. Моля, влезте с имейла и паролата си.');
    }
});

function showClub(clubId) {
    const club = clubs.find(item => item.id === clubId);
    if (!club) {
        clubPreview.hidden = true;
        return;
    }
    clubPreview.hidden = false;
    clubAddress.textContent = club.address ? `Адрес: ${club.address}` : 'Клубът все още няма въведен адрес.';

    const canShowMap = typeof L !== 'undefined' && clubHasCoordinates(club);
    clubMapNode.hidden = !canShowMap;
    if (!canShowMap) {
        if (club.address) {
            clubAddress.textContent += ' Местоположението все още не е отбелязано на картата.';
        }
        return;
    }
    if (!clubMap) {
        clubMap = createClubMap(clubMapNode);
    }
    clubMap.show(club);
}

clubSelect.addEventListener('change', () => showClub(clubSelect.value));

async function loadClubs() {
    try {
        clubs = await apiRequest('/api/clubs') || [];
        clubSelect.replaceChildren(
            el('option', { value: '', text: clubs.length ? 'Изберете клуб' : 'Няма налични клубове' }),
            ...clubs.map(club => el('option', { value: club.id, text: club.name }))
        );
    } catch (error) {
        clubSelect.replaceChildren(el('option', { value: '', text: 'Клубовете не могат да бъдат заредени' }));
        showFormError(registerError, error.message);
    }
}

async function startAuthPage() {
    showScreen(screenFromHash());
    const user = await initPublicPage();
    if (user) {
        window.location.replace('dashboard.html');
        return;
    }
    loadClubs();
}

startAuthPage();
