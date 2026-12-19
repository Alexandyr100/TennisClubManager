const SLOT_CONFLICT = 'Часът се застъпва с друг ваш ангажимент.';

let coachUser = null;

function setListState(stateId, count, emptyText) {
    const state = document.getElementById(stateId);
    state.className = 'state';
    state.hidden = count > 0;
    state.textContent = emptyText;
}

function setListError(listId, stateId, message) {
    document.getElementById(listId).replaceChildren();
    const state = document.getElementById(stateId);
    state.hidden = false;
    state.className = 'state state--error';
    state.textContent = message;
}

function smallButton(label, variant, handler) {
    const button = el('button', { class: `btn btn--small ${variant}`, type: 'button', text: label });
    button.addEventListener('click', () => handler(button));
    return button;
}

function slotRow(slot, actions, sub) {
    return el('li', { class: 'rows__item' },
        el('span', { class: 'rows__when', text: formatInterval(slot.scheduledDate, slot.startTime, slot.endTime) }),
        el('span', { class: 'rows__what' },
            slot.status === 'booked' ? (slot.playerName || 'Играч от клуба') : 'Очаква резервация',
            sub ? el('span', { class: 'rows__sub', text: sub }) : null
        ),
        badge(SLOT_STATUS_LABELS[slot.status] || '', slot.status === 'booked' ? 'reserve' : 'main'),
        el('div', { class: 'rows__actions' }, actions)
    );
}

async function loadSlots() {
    try {
        const slots = (await apiRequest('/api/individual-trainings/mine') || [])
            .sort((a, b) => sortKey(a.scheduledDate, a.startTime).localeCompare(sortKey(b.scheduledDate, b.startTime)));
        const free = slots.filter(slot => slot.status === 'available');
        const booked = slots.filter(slot => slot.status === 'booked');

        document.getElementById('free-list').replaceChildren(...free.map(slot => slotRow(slot, [
            smallButton('Промени', 'btn--outline', () => editSlot(slot)),
            smallButton('Премахни', 'btn--danger', button => removeSlot(slot, button))
        ])));
        setListState('free-state', free.length, 'Нямате публикувани свободни часове.');

        document.getElementById('booked-list').replaceChildren(...booked.map(slot => slotRow(slot, [
            smallButton('Откажи резервацията', 'btn--danger', button => cancelBooking(slot, button))
        ], 'Индивидуална тренировка')));
        setListState('booked-state', booked.length, 'Все още няма резервирани часове при вас.');
    } catch (error) {
        setListError('free-list', 'free-state', error.message);
        setListError('booked-list', 'booked-state', error.message);
    }
}

async function loadGroupTrainings() {
    try {
        const trainings = (await fetchUpcomingGroupTrainings())
            .filter(training => training.coachId === coachUser.id);
        const participants = await Promise.all(trainings.map(training => loadParticipants(training.id)));
        document.getElementById('group-list').replaceChildren(...trainings.map((training, index) =>
            el('li', { class: 'rows__item' },
                el('span', { class: 'rows__when', text: formatInterval(training.scheduledDate, training.startTime, training.endTime) }),
                el('span', { class: 'rows__what' },
                    `Групова тренировка · ${training.level}`,
                    el('span', {
                        class: 'rows__sub',
                        text: `Основни места: ${participants[index].main.length} от ${MAIN_PLACES} · Резерви: ${participants[index].reserves.length} от ${RESERVE_PLACES}`
                    })
                ),
                badge('Планирана', 'main')
            )));
        setListState('group-state', trainings.length, 'Нямате групови тренировки през следващите две седмици.');
    } catch (error) {
        setListError('group-list', 'group-state', error.message);
    }
}

function editSlot(slot) {
    openFormDialog({
        title: 'Промяна на свободен час',
        text: 'Може да се променя само час, който още не е резервиран.',
        submitLabel: 'Запази промяната',
        fields: [
            { name: 'scheduledDate', label: 'Дата', type: 'date', min: todayIso(), value: slot.scheduledDate },
            { name: 'startTime', label: 'Начален час', type: 'time', value: formatTime(slot.startTime) },
            { name: 'endTime', label: 'Краен час', type: 'time', value: formatTime(slot.endTime) }
        ],
        validate: values => validateFutureInterval(values.scheduledDate, values.startTime, values.endTime),
        onSubmit: async values => {
            await apiRequest(`/api/individual-trainings/${slot.id}`, {
                method: 'PUT',
                body: values,
                errors: { 409: SLOT_CONFLICT }
            });
            showToast('Часът е променен.');
            loadSlots();
        }
    });
}

async function removeSlot(slot, button) {
    const confirmed = await askConfirm(
        `Да премахнем ли свободния час на ${formatInterval(slot.scheduledDate, slot.startTime, slot.endTime)}?`,
        'Премахни'
    );
    if (!confirmed) {
        return;
    }
    const result = await runAction(button, () => apiRequest(`/api/individual-trainings/${slot.id}`, {
        method: 'DELETE',
        errors: { 409: 'Часът вече е резервиран и не може да бъде премахнат.' }
    }), 'Часът е премахнат.');
    if (result !== undefined) {
        loadSlots();
    }
}

async function cancelBooking(slot, button) {
    const confirmed = await askConfirm(
        `Да откажем ли резервацията на ${slot.playerName || 'играча'} за ${formatInterval(slot.scheduledDate, slot.startTime, slot.endTime)}? Играчът ще бъде уведомен, а часът отново ще е свободен.`,
        'Откажи резервацията'
    );
    if (!confirmed) {
        return;
    }
    const result = await runAction(button, () => apiRequest(`/api/individual-trainings/${slot.id}/cancel`, {
        method: 'POST'
    }), 'Резервацията е отказана. Часът отново е свободен.');
    if (result !== undefined) {
        loadSlots();
    }
}

function setupSlotForm() {
    const form = document.getElementById('slot-form');
    const error = document.getElementById('slot-error');
    const date = document.getElementById('slot-date');
    date.min = todayIso();

    form.addEventListener('submit', async event => {
        event.preventDefault();
        showFormError(error, '');
        const values = {
            scheduledDate: date.value,
            startTime: document.getElementById('slot-start').value,
            endTime: document.getElementById('slot-end').value
        };
        const missing = Object.values(values).some(value => !value);
        form.querySelectorAll('.field__input').forEach(input => {
            input.setAttribute('aria-invalid', String(!input.value));
        });
        if (missing) {
            showFormError(error, 'Липсват задължителни данни.');
            return;
        }
        const problem = validateFutureInterval(values.scheduledDate, values.startTime, values.endTime);
        if (problem) {
            showFormError(error, problem);
            return;
        }
        const submit = form.querySelector('button[type="submit"]');
        const result = await runAction(submit, () => apiRequest('/api/individual-trainings/slots', {
            method: 'POST',
            body: values,
            errors: { 409: SLOT_CONFLICT }
        }), 'Свободният час е публикуван.');
        if (result !== undefined) {
            form.reset();
            date.min = todayIso();
            loadSlots();
        }
    });
}

async function startCoach() {
    coachUser = await initPage({ roles: ['coach'] });
    if (!coachUser) {
        return;
    }
    setupSlotForm();
    loadSlots();
    loadGroupTrainings();
}

startCoach();
