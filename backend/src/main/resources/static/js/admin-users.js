const usersBody = document.getElementById('users-body');
const usersState = document.getElementById('users-state');
const userSearch = document.getElementById('user-search');

let adminUser = null;
let allUsers = [];

function roleSelect(user, disabled) {
    const select = el('select', {
        class: 'field__input field__select table__select',
        'aria-label': `Роля на ${fullName(user)}`,
        disabled
    });
    Object.entries(ROLE_LABELS).forEach(([value, label]) => {
        select.append(el('option', { value, text: label, selected: value === user.role }));
    });
    return select;
}

function userRow(user) {
    const isMe = user.id === adminUser.id;
    const select = roleSelect(user, isMe);
    const save = el('button', { class: 'btn btn--primary btn--small', type: 'button', text: 'Запази', disabled: true });

    select.addEventListener('change', () => {
        save.disabled = select.value === user.role;
    });
    save.addEventListener('click', () => changeRole(user, select.value, save));

    return el('tr', { class: isMe ? 'table__row--me' : null },
        el('td', { 'data-label': 'Име' }, fullName(user), isMe ? ' ' : null, isMe ? badge('Вие', 'main') : null),
        el('td', { 'data-label': 'Имейл', text: user.email || '' }),
        el('td', { 'data-label': 'Роля' }, select),
        el('td', null, isMe
            ? el('span', { class: 'rows__sub', text: 'Не можете да промените собствената си роля.' })
            : el('div', { class: 'table__actions' }, save))
    );
}

function renderUsers() {
    const query = userSearch.value.trim().toLocaleLowerCase('bg');
    const visible = allUsers
        .filter(user => !query || fullName(user).toLocaleLowerCase('bg').includes(query))
        .sort((a, b) => fullName(a).localeCompare(fullName(b), 'bg'));
    usersBody.replaceChildren(...visible.map(userRow));
    usersState.className = 'state';
    usersState.hidden = visible.length > 0;
    usersState.textContent = query ? 'Няма потребители с това име.' : 'В клуба няма регистрирани потребители.';
}

async function changeRole(user, role, button) {
    const confirmed = await askConfirm(
        `Да сменим ли ролята на ${fullName(user)} от „${ROLE_LABELS[user.role]}“ на „${ROLE_LABELS[role]}“?`,
        'Смени ролята'
    );
    if (!confirmed) {
        return;
    }
    const updated = await runAction(button, () => apiRequest(`/api/admin/users/${user.id}/role`, {
        method: 'PATCH',
        body: { role }
    }), `Ролята на ${fullName(user)} е променена на „${ROLE_LABELS[role]}“.`);
    if (updated !== undefined) {
        allUsers = allUsers.map(item => item.id === user.id ? { ...item, role: updated && updated.role ? updated.role : role } : item);
        renderUsers();
    }
}

async function startAdminUsers() {
    adminUser = await initPage({ roles: ['admin'] });
    if (!adminUser) {
        return;
    }
    userSearch.addEventListener('input', renderUsers);
    try {
        allUsers = await apiRequest('/api/admin/users') || [];
        renderUsers();
    } catch (error) {
        usersState.className = 'state state--error';
        usersState.textContent = error.message;
    }
}

startAdminUsers();
