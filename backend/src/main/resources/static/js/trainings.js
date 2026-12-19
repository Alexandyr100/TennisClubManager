const trainingsList = document.getElementById('trainings-list');
const trainingsState = document.getElementById('trainings-state');

let trainingsUser = null;
const knownCoachNames = new Map();

function coachNamesFor(trainings, user) {
    const names = knownCoachNames;
    if (user.role === 'coach') {
        names.set(user.id, fullName(user));
    }
    const byTraining = new Map((user.upcomingGroupTrainings || []).map(item => [item.trainingId, item.coach]));
    trainings.forEach(training => {
        const name = training.coachName || byTraining.get(training.id);
        if (name && !names.has(training.coachId)) {
            names.set(training.coachId, name);
        }
    });
    return names;
}

function myPlacement(participants, userId) {
    if (participants.main.some(item => item.playerId === userId)) {
        return { status: 'main', queuePosition: null };
    }
    const reserve = participants.reserves.find(item => item.playerId === userId);
    return reserve ? { status: 'reserve', queuePosition: reserve.queuePosition } : null;
}

function placeBox(label, taken, total) {
    return el('div', { class: 'tcard__place' },
        el('span', { class: 'tcard__place-label', text: label }),
        el('span', { class: 'tcard__place-value', text: `${taken} от ${total}` })
    );
}

function availabilityText(mainTaken, reserveTaken) {
    if (mainTaken < MAIN_PLACES) {
        const free = MAIN_PLACES - mainTaken;
        return free === 1 ? 'Остава 1 основно място.' : `Остават ${free} основни места.`;
    }
    if (reserveTaken < RESERVE_PLACES) {
        return 'Основните места са заети. Можете да се запишете като резерва.';
    }
    return 'Няма свободни места.';
}

function trainingCard(training, participants, names) {
    const mine = myPlacement(participants, trainingsUser.id);
    const mainTaken = participants.main.length;
    const reserveTaken = participants.reserves.length;
    const actions = [];

    if (trainingsUser.role === 'player') {
        if (mine) {
            const leave = el('button', { class: 'btn btn--outline', type: 'button', text: 'Отпиши се' });
            leave.addEventListener('click', () => leaveTraining(training, leave));
            actions.push(leave);
        } else if (mainTaken < MAIN_PLACES || reserveTaken < RESERVE_PLACES) {
            const label = mainTaken < MAIN_PLACES ? 'Запиши се' : 'Запиши се като резерва';
            const join = el('button', { class: 'btn btn--primary', type: 'button', text: label });
            join.addEventListener('click', () => joinTraining(training, join));
            actions.push(join);
        } else {
            actions.push(el('button', { class: 'btn btn--outline', type: 'button', disabled: true, text: 'Няма свободни места' }));
        }
    }

    return el('article', { class: mine && mine.status === 'reserve' ? 'tcard tcard--clay' : 'tcard' },
        el('h3', { class: 'tcard__title', text: formatDate(training.scheduledDate) }),
        el('p', { class: 'tcard__meta', text: `${formatTime(training.startTime)}–${formatTime(training.endTime)} ч. · ${training.level}` }),
        el('p', { class: 'tcard__meta', text: `Треньор: ${trainingCoachName(training, names)}` }),
        el('div', { class: 'tcard__places' },
            placeBox('ОСНОВНИ МЕСТА', mainTaken, MAIN_PLACES),
            placeBox('РЕЗЕРВИ', reserveTaken, RESERVE_PLACES)
        ),
        mine
            ? badge(enrollmentLabel(mine.status, mine.queuePosition), mine.status === 'main' ? 'main' : 'reserve')
            : el('p', { class: 'tcard__meta', text: availabilityText(mainTaken, reserveTaken) }),
        actions.length ? el('div', { class: 'tcard__actions' }, actions) : null
    );
}

async function loadTrainings() {
    try {
        const trainings = await fetchUpcomingGroupTrainings();
        const participants = await Promise.all(trainings.map(training => loadParticipants(training.id)));
        const names = coachNamesFor(trainings, trainingsUser);
        trainingsList.replaceChildren(...trainings.map((training, index) =>
            trainingCard(training, participants[index], names)));
        trainingsState.className = 'state';
        trainingsState.hidden = trainings.length > 0;
        trainingsState.textContent = 'Няма планирани групови тренировки за следващите две седмици.';
    } catch (error) {
        trainingsList.replaceChildren();
        trainingsState.hidden = false;
        trainingsState.className = 'state state--error';
        trainingsState.textContent = error.message;
    }
}

async function refreshProfile() {
    try {
        trainingsUser = await getCurrentUser() || trainingsUser;
    } catch (error) {
        trainingsUser = trainingsUser || null;
    }
}

async function joinTraining(training, button) {
    const enrollment = await runAction(button, () => apiRequest(`/api/group-trainings/${training.id}/enroll`, {
        method: 'POST',
        errors: { 409: 'Няма свободни места.' }
    }));
    if (enrollment === undefined) {
        loadTrainings();
        return;
    }
    if (enrollment && enrollment.status === 'reserve') {
        showToast(`Записахте се като резерва № ${enrollment.queuePosition}.`);
    } else {
        showToast('Записахте се като основен участник.');
    }
    await refreshProfile();
    loadTrainings();
}

async function leaveTraining(training, button) {
    const confirmed = await askConfirm(
        `Да ви отпишем ли от тренировката на ${formatInterval(training.scheduledDate, training.startTime, training.endTime)}?`,
        'Отпиши ме'
    );
    if (!confirmed) {
        return;
    }
    const result = await runAction(button, () => apiRequest(`/api/group-trainings/${training.id}/cancel-enrollment`, {
        method: 'POST'
    }), 'Отписахте се от тренировката.');
    if (result !== undefined) {
        await refreshProfile();
        loadTrainings();
    }
}

async function startTrainings() {
    trainingsUser = await initPage();
    if (!trainingsUser) {
        return;
    }
    if (trainingsUser.role !== 'player') {
        document.getElementById('trainings-lead').textContent = 'Преглед на груповите тренировки в клуба. Записването е само за играчи.';
    }
    loadTrainings();
}

startTrainings();
