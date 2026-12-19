const GROUP_CONFLICT = 'Треньорът или записан играч има друг ангажимент в същия час.';

const trainingsBody = document.getElementById('trainings-body');
const adminTrainingsState = document.getElementById('trainings-state');

let clubUsers = [];
let userNames = new Map();

function coachOptions() {
    const coaches = clubUsers
        .filter(user => user.role === 'coach')
        .sort((a, b) => fullName(a).localeCompare(fullName(b), 'bg'));
    return [
        { value: '', label: coaches.length ? 'Изберете треньор' : 'В клуба няма треньори' },
        ...coaches.map(coach => ({ value: coach.id, label: fullName(coach) }))
    ];
}

function trainingDialog(training) {
    const editing = Boolean(training);
    openFormDialog({
        title: editing ? 'Промяна на групова тренировка' : 'Нова групова тренировка',
        text: editing
            ? 'Основните участници, резервите и треньорът ще бъдат уведомени за промяната.'
            : 'Тренировката има 4 основни места и 4 места за резерви.',
        submitLabel: editing ? 'Запази промяната' : 'Създай тренировката',
        fields: [
            { name: 'coachId', label: 'Треньор', type: 'select', options: coachOptions(), value: editing ? training.coachId : '' },
            { name: 'scheduledDate', label: 'Дата', type: 'date', min: todayIso(), value: editing ? training.scheduledDate : '' },
            { name: 'startTime', label: 'Начален час', type: 'time', value: editing ? formatTime(training.startTime) : '' },
            { name: 'endTime', label: 'Краен час', type: 'time', value: editing ? formatTime(training.endTime) : '' },
            {
                name: 'level',
                label: 'Ниво',
                type: 'select',
                value: editing ? training.level : '',
                options: [{ value: '', label: 'Изберете ниво' }, ...LEVELS.map(level => ({ value: level, label: level }))]
                    .concat(editing && !LEVELS.includes(training.level) ? [{ value: training.level, label: training.level }] : [])
            }
        ],
        validate: values => validateFutureInterval(values.scheduledDate, values.startTime, values.endTime),
        onSubmit: async values => {
            if (editing) {
                await apiRequest(`/api/group-trainings/${training.id}`, {
                    method: 'PUT',
                    body: values,
                    errors: { 409: GROUP_CONFLICT }
                });
                showToast('Тренировката е променена. Участниците ще бъдат уведомени.');
            } else {
                await apiRequest('/api/group-trainings', {
                    method: 'POST',
                    body: values,
                    errors: { 409: GROUP_CONFLICT }
                });
                showToast('Груповата тренировка е създадена.');
            }
            loadAdminTrainings();
        }
    });
}

async function cancelTraining(training, button) {
    const confirmed = await askConfirm(
        `Да отменим ли груповата тренировка на ${formatInterval(training.scheduledDate, training.startTime, training.endTime)}? Всички записани и треньорът ще бъдат уведомени.`,
        'Отмени тренировката'
    );
    if (!confirmed) {
        return;
    }
    const result = await runAction(button, () => apiRequest(`/api/group-trainings/${training.id}`, {
        method: 'DELETE',
        errors: { 409: 'Тренировката вече е отменена или е започнала.' }
    }), 'Тренировката е отменена.');
    if (result !== undefined) {
        loadAdminTrainings();
    }
}

function participantsRow(participants) {
    const name = item => userNames.get(item.playerId) || 'Играч от клуба';
    const mainList = participants.main.length
        ? el('ol', { class: 'people' }, participants.main.map(item => el('li', { text: name(item) })))
        : el('p', { class: 'rows__sub', text: 'Няма записани основни участници.' });
    const reserveList = participants.reserves.length
        ? el('ul', { class: 'people' }, [...participants.reserves]
            .sort((a, b) => (a.queuePosition || 0) - (b.queuePosition || 0))
            .map(item => el('li', { text: `Резерва № ${item.queuePosition}: ${name(item)}` })))
        : el('p', { class: 'rows__sub', text: 'Няма резерви.' });

    return el('tr', { class: 'table__extra', hidden: true },
        el('td', { colspan: '6' },
            el('div', { class: 'panels' },
                el('div', null, el('h3', { class: 'panel__title', text: 'Основни участници' }), mainList),
                el('div', null, el('h3', { class: 'panel__title', text: 'Резерви' }), reserveList)
            )
        )
    );
}

function trainingRows(training, participants) {
    const details = participantsRow(participants);
    const toggle = el('button', {
        class: 'btn btn--outline btn--small',
        type: 'button',
        'aria-expanded': 'false',
        text: 'Участници'
    });
    toggle.addEventListener('click', () => {
        details.hidden = !details.hidden;
        toggle.setAttribute('aria-expanded', String(!details.hidden));
    });
    const edit = el('button', { class: 'btn btn--outline btn--small', type: 'button', text: 'Промени' });
    edit.addEventListener('click', () => trainingDialog(training));
    const cancel = el('button', { class: 'btn btn--danger btn--small', type: 'button', text: 'Отмени' });
    cancel.addEventListener('click', () => cancelTraining(training, cancel));

    const row = el('tr', null,
        el('td', { 'data-label': 'Дата и час', text: formatInterval(training.scheduledDate, training.startTime, training.endTime) }),
        el('td', { 'data-label': 'Треньор', text: trainingCoachName(training, userNames) }),
        el('td', { 'data-label': 'Ниво', text: training.level }),
        el('td', { 'data-label': 'Основни', text: `${participants.main.length} от ${MAIN_PLACES}` }),
        el('td', { 'data-label': 'Резерви', text: `${participants.reserves.length} от ${RESERVE_PLACES}` }),
        el('td', null, el('div', { class: 'table__actions' }, toggle, edit, cancel))
    );
    return [row, details];
}

async function loadAdminTrainings() {
    try {
        const trainings = await fetchUpcomingGroupTrainings();
        const participants = await Promise.all(trainings.map(training => loadParticipants(training.id)));
        trainingsBody.replaceChildren(...trainings.flatMap((training, index) => trainingRows(training, participants[index])));
        adminTrainingsState.className = 'state';
        adminTrainingsState.hidden = trainings.length > 0;
        adminTrainingsState.textContent = 'Няма планирани групови тренировки за следващите четири седмици.';
    } catch (error) {
        trainingsBody.replaceChildren();
        adminTrainingsState.hidden = false;
        adminTrainingsState.className = 'state state--error';
        adminTrainingsState.textContent = error.message;
    }
}

async function startAdminTrainings() {
    const user = await initPage({ roles: ['admin'] });
    if (!user) {
        return;
    }
    try {
        clubUsers = await apiRequest('/api/admin/users') || [];
        userNames = new Map(clubUsers.map(item => [item.id, fullName(item)]));
    } catch (error) {
        showToast(error.message, true);
    }
    document.getElementById('new-training').addEventListener('click', () => trainingDialog(null));
    loadAdminTrainings();
}

startAdminTrainings();
