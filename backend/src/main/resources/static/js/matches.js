const matchesView = document.body.dataset.view;
const matchesList = document.getElementById('matches-list');
const matchesState = document.getElementById('matches-state');
const createMatchButton = document.getElementById('create-match');

let matchesUser = null;
let allMatches = [];

const ACTIVE_STATUSES = ['open', 'accepted', 'pending_confirmation'];
const FINISHED_STATUSES = ['completed', 'cancelled'];

function isParticipant(match) {
    return match.creatorId === matchesUser.id || match.opponentId === matchesUser.id;
}

function isCreator(match) {
    return match.creatorId === matchesUser.id;
}

function otherPlayerName(match) {
    return isCreator(match) ? match.opponentName : match.creatorName;
}

function winnerName(match) {
    if (!match.winnerId) {
        return '';
    }
    return match.winnerId === match.creatorId ? match.creatorName : match.opponentName;
}

function matchesForView() {
    if (matchesView === 'open') {
        return allMatches.filter(match => match.status === 'open' && isFuture(match.scheduledDate, match.scheduledTime));
    }
    if (matchesView === 'mine') {
        return allMatches.filter(match => isParticipant(match) && ACTIVE_STATUSES.includes(match.status));
    }
    return allMatches
        .filter(match => isParticipant(match) && FINISHED_STATUSES.includes(match.status))
        .sort((a, b) => sortKey(b.scheduledDate, b.scheduledTime).localeCompare(sortKey(a.scheduledDate, a.scheduledTime)));
}

function matchTitle(match) {
    if (matchesView === 'open') {
        return isCreator(match) ? 'Вашата покана' : `Покана от ${match.creatorName}`;
    }
    const other = otherPlayerName(match);
    return other ? `срещу ${other}` : 'Чака противник';
}

function matchDetails(match) {
    const parts = [];
    if (match.level) {
        parts.push(`Ниво: ${match.level}`);
    }
    if (match.score) {
        parts.push(`Резултат: ${match.score}`);
    }
    const winner = winnerName(match);
    if (winner) {
        parts.push(`Победител: ${winner}`);
    }
    if (match.status === 'pending_confirmation') {
        parts.push('Чака потвърждение от администратора');
    }
    return parts.join(' · ');
}

function matchBadgeVariant(status) {
    if (status === 'pending_confirmation') {
        return 'reserve';
    }
    if (status === 'open' || status === 'cancelled') {
        return 'muted';
    }
    return 'main';
}

function actionButton(label, handler, variant) {
    const button = el('button', {
        class: `btn btn--small ${variant || 'btn--outline'}`,
        type: 'button',
        text: label
    });
    button.addEventListener('click', () => handler(button));
    return button;
}

function matchActions(match) {
    const actions = [];
    const isPlayer = matchesUser.role === 'player';
    const participant = isParticipant(match);

    if (match.status === 'open' && !isCreator(match) && isPlayer) {
        actions.push(actionButton('Приеми', button => acceptMatch(match, button), 'btn--primary'));
    }
    if (isCreator(match) && (match.status === 'open' || match.status === 'accepted')) {
        actions.push(actionButton('Промени дата и час', () => openScheduleDialog(match)));
    }
    if (participant && match.status === 'accepted') {
        actions.push(actionButton('Въведи резултат', () => openResultDialog(match), 'btn--primary'));
    }
    if ((participant || matchesUser.role === 'admin') && ACTIVE_STATUSES.includes(match.status)) {
        actions.push(actionButton('Отмени', button => cancelMatch(match, button), 'btn--danger'));
    }
    return actions;
}

function renderMatches() {
    const visible = matchesForView();
    matchesList.replaceChildren(...visible.map(match => {
        const actions = matchActions(match);
        const details = matchDetails(match);
        return el('li', { class: 'rows__item' },
            el('span', { class: 'rows__when', text: formatDateTime(match.scheduledDate, match.scheduledTime) }),
            el('span', { class: 'rows__what' },
                matchTitle(match),
                details ? el('span', { class: 'rows__sub', text: details }) : null
            ),
            badge(MATCH_STATUS_LABELS[match.status] || '', matchBadgeVariant(match.status)),
            actions.length ? el('div', { class: 'rows__actions' }, actions) : null
        );
    }));

    const emptyMessages = {
        open: 'В момента няма отворени покани.',
        mine: 'Нямате предстоящи мачове или покани.',
        history: 'Все още нямате потвърдени или отменени мачове.'
    };
    matchesState.hidden = visible.length > 0;
    matchesState.textContent = emptyMessages[matchesView];
    matchesState.className = 'state';
}

async function loadMatches() {
    try {
        allMatches = await apiRequest('/api/matches') || [];
        renderMatches();
    } catch (error) {
        matchesList.replaceChildren();
        matchesState.hidden = false;
        matchesState.className = 'state state--error';
        matchesState.textContent = error.message;
    }
}

async function acceptMatch(match, button) {
    const result = await runAction(button, () => apiRequest(`/api/matches/${match.id}/accept`, {
        method: 'POST',
        errors: { 409: 'Поканата вече е приета от друг играч или не е свободна.' }
    }), 'Поканата е приета. Мачът е във „Моите мачове“.');
    if (result !== undefined) {
        loadMatches();
    }
}

async function cancelMatch(match, button) {
    const confirmed = await askConfirm('Сигурни ли сте, че искате да отмените този мач? Другият играч ще бъде уведомен.', 'Отмени мача');
    if (!confirmed) {
        return;
    }
    const result = await runAction(button, () => apiRequest(`/api/matches/${match.id}/cancel`, {
        method: 'POST',
        errors: { 409: 'Мачът вече е потвърден или отменен.' }
    }), 'Мачът е отменен.');
    if (result !== undefined) {
        loadMatches();
    }
}

function openCreateDialog() {
    openFormDialog({
        title: 'Нова покана за мач',
        text: 'Изберете кога искате да играете и нивото на игра. Поканата се вижда само от играчите във вашия клуб.',
        submitLabel: 'Публикувай поканата',
        fields: [
            { name: 'scheduledDate', label: 'Дата', type: 'date', min: todayIso() },
            { name: 'scheduledTime', label: 'Начален час', type: 'time' },
            {
                name: 'level',
                label: 'Ниво на игра',
                type: 'select',
                options: [{ value: '', label: 'Изберете ниво' }, ...LEVELS.map(level => ({ value: level, label: level }))]
            }
        ],
        validate: values => validateFutureInterval(values.scheduledDate, values.scheduledTime),
        onSubmit: async values => {
            await apiRequest('/api/matches', { method: 'POST', body: values });
            showToast('Поканата е публикувана.');
            loadMatches();
        }
    });
}

function openScheduleDialog(match) {
    openFormDialog({
        title: 'Промяна на дата и час',
        text: match.opponentName ? `Противникът ${match.opponentName} ще бъде уведомен за промяната.` : 'Поканата ще се покаже с новата дата и час.',
        submitLabel: 'Запази промяната',
        fields: [
            { name: 'scheduledDate', label: 'Дата', type: 'date', min: todayIso(), value: match.scheduledDate },
            { name: 'scheduledTime', label: 'Начален час', type: 'time', value: formatTime(match.scheduledTime) }
        ],
        validate: values => validateFutureInterval(values.scheduledDate, values.scheduledTime),
        onSubmit: async values => {
            await apiRequest(`/api/matches/${match.id}`, {
                method: 'PATCH',
                body: values,
                errors: { 409: 'Датата и часът могат да се променят само преди въвеждане на резултат.' }
            });
            showToast('Датата и часът са променени.');
            loadMatches();
        }
    });
}

function openResultDialog(match) {
    openFormDialog({
        title: 'Въвеждане на резултат',
        text: 'Резултатът ще промени ранглистата едва след потвърждение от администратора на клуба.',
        submitLabel: 'Изпрати резултата',
        fields: [
            {
                name: 'winnerId',
                label: 'Победител',
                type: 'select',
                options: [
                    { value: '', label: 'Изберете победител' },
                    { value: match.creatorId, label: match.creatorName },
                    { value: match.opponentId, label: match.opponentName }
                ]
            },
            { name: 'score', label: 'Резултат', type: 'text', maxlength: 50, placeholder: 'напр. 6:4, 6:3' }
        ],
        onSubmit: async values => {
            await apiRequest(`/api/matches/${match.id}/result`, {
                method: 'POST',
                body: values,
                errors: { 409: 'Резултатът за този мач вече е въведен.' }
            });
            showToast('Резултатът е изпратен за потвърждение.');
            loadMatches();
        }
    });
}

async function startMatches() {
    matchesUser = await initPage();
    if (!matchesUser) {
        return;
    }
    if (matchesUser.role === 'player') {
        createMatchButton.hidden = false;
        createMatchButton.addEventListener('click', openCreateDialog);
    } else if (matchesView === 'open') {
        document.getElementById('matches-lead').textContent = 'Поканите се публикуват и приемат от играчите в клуба.';
    }
    loadMatches();
}

startMatches();
