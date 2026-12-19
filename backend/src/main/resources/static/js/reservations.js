function renderReservationList(listId, stateId, items, emptyText, cancelHandler) {
    const list = document.getElementById(listId);
    const state = document.getElementById(stateId);
    list.replaceChildren(...items.map(item => {
        const cancel = el('button', { class: 'btn btn--danger btn--small', type: 'button', text: 'Откажи' });
        cancel.addEventListener('click', () => cancelHandler(item, cancel));
        return participationRow(item, [cancel]);
    }));
    state.className = 'state';
    state.hidden = items.length > 0;
    state.textContent = emptyText;
}

function renderReservations(user) {
    const items = upcomingParticipations(user);
    renderReservationList('group-list', 'group-state',
        items.filter(item => item.kind === 'group'),
        'Нямате записвания за групови тренировки.',
        cancelGroup);
    renderReservationList('individual-list', 'individual-state',
        items.filter(item => item.kind === 'individual'),
        'Нямате резервирани индивидуални часове.',
        cancelIndividual);
}

async function reloadReservations() {
    try {
        const user = await getCurrentUser();
        if (user) {
            renderReservations(user);
        }
    } catch (error) {
        showToast(error.message, true);
    }
}

async function cancelGroup(item, button) {
    const confirmed = await askConfirm(
        `Да ви отпишем ли от груповата тренировка на ${participationWhen(item)}? Ако сте основен участник, мястото ви ще заеме първата резерва.`,
        'Отпиши ме'
    );
    if (!confirmed) {
        return;
    }
    const result = await runAction(button, () => apiRequest(`/api/group-trainings/${item.id}/cancel-enrollment`, {
        method: 'POST'
    }), 'Отписахте се от тренировката.');
    if (result !== undefined) {
        reloadReservations();
    }
}

async function cancelIndividual(item, button) {
    const confirmed = await askConfirm(
        `Да откажем ли индивидуалния час на ${participationWhen(item)}? Треньорът ще бъде уведомен.`,
        'Откажи часа'
    );
    if (!confirmed) {
        return;
    }
    const result = await runAction(button, () => apiRequest(`/api/individual-trainings/${item.id}/cancel`, {
        method: 'POST'
    }), 'Резервацията е отказана.');
    if (result !== undefined) {
        reloadReservations();
    }
}

async function startReservations() {
    const user = await initPage();
    if (user) {
        renderReservations(user);
    }
}

startReservations();
