const MENU_GUEST = [
    { href: 'mainPage.html', label: 'Начало', pages: ['mainPage.html', ''] },
    { href: 'auth.html', label: 'Вход', pages: ['auth.html'], hash: '' },
    { href: 'auth.html#register', label: 'Регистрация', pages: ['auth.html'], hash: '#register' }
];

const MENU_PLAYER = [
    { href: 'dashboard.html', label: 'Табло', pages: ['dashboard.html'] },
    { href: 'matches.html', label: 'Мачове', pages: ['matches.html', 'matches-mine.html', 'matches-history.html'] },
    { href: 'ranking.html', label: 'Ранглиста', pages: ['ranking.html'] },
    { href: 'trainings.html', label: 'Тренировки', pages: ['trainings.html', 'trainings-individual.html'] },
    { href: 'reservations.html', label: 'Моите резервации', pages: ['reservations.html'] },
    { href: 'profile.html', label: 'Профил', pages: ['profile.html'] }
];

const MENU_COACH_EXTRA = {
    href: 'coach.html',
    label: 'Свободни часове и ангажименти',
    pages: ['coach.html']
};

const MENU_ADMIN_EXTRA = {
    href: 'admin-panel.html',
    label: 'Управление',
    pages: ['admin-panel.html', 'admin-users.html', 'admin-results.html', 'admin-club.html']
};

const SIGNED_IN_HINT = 'tennisClubSignedIn';

let currentUser = null;

function rememberSignedIn(signedIn) {
    try {
        if (signedIn) {
            window.localStorage.setItem(SIGNED_IN_HINT, '1');
        } else {
            window.localStorage.removeItem(SIGNED_IN_HINT);
        }
    } catch (error) {
        return;
    }
}

function probablySignedIn() {
    try {
        return window.localStorage.getItem(SIGNED_IN_HINT) === '1';
    } catch (error) {
        return true;
    }
}

function currentPageName() {
    return window.location.pathname.split('/').pop();
}

function menuForRole(role) {
    if (role === 'coach') {
        return [...MENU_PLAYER, MENU_COACH_EXTRA];
    }
    if (role === 'admin') {
        return [...MENU_PLAYER, MENU_ADMIN_EXTRA];
    }
    if (role === 'player') {
        return MENU_PLAYER;
    }
    return MENU_GUEST;
}

function isMenuItemActive(item) {
    const page = currentPageName();
    if (!item.pages.includes(page)) {
        return false;
    }
    if (item.hash === undefined) {
        return true;
    }
    const hash = window.location.hash === '#register' ? '#register' : '';
    return item.hash === hash;
}

async function getCurrentUser() {
    try {
        currentUser = await apiRequest('/api/users/me');
        rememberSignedIn(true);
    } catch (error) {
        if (error.status === 401) {
            currentUser = null;
            rememberSignedIn(false);
        } else {
            throw error;
        }
    }
    return currentUser;
}

async function logoutUser(event) {
    const button = event && event.currentTarget;
    if (button) {
        button.disabled = true;
    }
    try {
        await apiRequest('/api/auth/logout', { method: 'POST' });
        currentUser = null;
        rememberSignedIn(false);
        window.location.href = 'mainPage.html';
    } catch (error) {
        showToast(error.message, true);
        if (button) {
            button.disabled = false;
        }
    }
}

function renderMenuLinks(container, items, linkClass) {
    container.replaceChildren(...items.map(item => el('a', {
        class: linkClass,
        href: item.href,
        'aria-current': isMenuItemActive(item) ? 'page' : null,
        text: item.label
    })));
}

function renderSidebar(user) {
    const sidebar = document.getElementById('sidebar');
    if (!sidebar) {
        return;
    }
    const menu = el('nav', { class: 'menu', 'aria-label': 'Основно меню' });
    renderMenuLinks(menu, menuForRole(user.role), 'menu__link');

    sidebar.replaceChildren(
        el('div', { class: 'sidebar__top' },
            el('a', { class: 'logo', href: 'dashboard.html', text: user.club && user.club.name ? user.club.name : 'Тенис клуб' }),
            menu
        ),
        el('div', { class: 'sidebar__user' },
            el('p', { class: 'sidebar__name', text: fullName(user) }),
            el('p', { class: 'sidebar__meta', text: ROLE_LABELS[user.role] || '' }),
            el('button', { class: 'link-btn sidebar__logout', type: 'button', text: 'Изход', onclick: logoutUser })
        )
    );
}

function renderSiteNav(user) {
    const nav = document.getElementById('site-nav');
    if (!nav) {
        return;
    }
    if (user) {
        renderMenuLinks(nav, menuForRole(user.role), 'nav__link');
        nav.append(el('button', { class: 'btn btn--outline btn--small', type: 'button', text: 'Изход', onclick: logoutUser }));
        return;
    }
    const [home, login, register] = MENU_GUEST;
    nav.replaceChildren(
        el('a', { class: 'nav__link', href: home.href, 'aria-current': isMenuItemActive(home) ? 'page' : null, text: home.label }),
        el('a', { class: 'btn btn--outline btn--small', href: login.href, 'aria-current': isMenuItemActive(login) ? 'page' : null, text: login.label }),
        el('a', { class: 'btn btn--primary btn--small', href: register.href, 'aria-current': isMenuItemActive(register) ? 'page' : null, text: register.label })
    );
}

function renderAccessDenied(allowedRoles) {
    const main = document.getElementById('app');
    if (!main) {
        return;
    }
    const roles = allowedRoles.map(role => ROLE_LABELS[role]).join(', ');
    main.replaceChildren(
        el('header', { class: 'page-head' },
            el('div', null,
                el('h1', { class: 'page-head__title', text: 'Нямате достъп' }),
                el('p', { class: 'page-head__lead', text: `Тази страница е достъпна само за роля: ${roles}.` })
            )
        ),
        el('div', null, el('a', { class: 'btn btn--primary', href: 'dashboard.html', text: 'Към таблото' }))
    );
}

async function initPage(options = {}) {
    let user;
    try {
        user = await getCurrentUser();
    } catch (error) {
        const main = document.getElementById('app');
        if (main) {
            setState(main, error.message, true);
        }
        return null;
    }
    if (!user) {
        window.location.replace('auth.html');
        return null;
    }
    renderSidebar(user);
    if (options.roles && !options.roles.includes(user.role)) {
        renderAccessDenied(options.roles);
        return null;
    }
    return user;
}

async function initPublicPage() {
    let user = null;
    if (probablySignedIn()) {
        try {
            user = await getCurrentUser();
        } catch (error) {
            user = null;
        }
    }
    renderSiteNav(user);
    window.addEventListener('hashchange', () => renderSiteNav(currentUser));
    return user;
}
