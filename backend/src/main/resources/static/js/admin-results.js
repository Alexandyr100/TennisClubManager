const resultsList = document.getElementById('results-list');
const resultsState = document.getElementById('results-state');

function resultWinner(match) {
    if (match.winnerId === match.creatorId) {
        return match.creatorName;
    }
    if (match.winnerId === match.opponentId) {
        return match.opponentName;
    }
    return '';
}

function resultRow(match) {
    const confirm = el('button', { class: 'btn btn--primary btn--small', type: 'button', text: 'Потвърди резултата' });
    confirm.addEventListener('click', () => confirmResult(match, confirm));
    const reject = el('button', { class: 'btn btn--danger btn--small', type: 'button', text: 'Отхвърли' });
    reject.addEventListener('click', () => rejectResult(match, reject));
    const winner = resultWinner(match);
    const details = [
        match.score ? `Резултат: ${match.score}` : '',
        winner ? `Победител: ${winner}` : '',
        match.level ? `Ниво: ${match.level}` : ''
    ].filter(Boolean).join(' · ');

    return el('li', { class: 'rows__item' },
        el('span', { class: 'rows__when', text: formatDateTime(match.scheduledDate, match.scheduledTime) }),
        el('span', { class: 'rows__what' },
            `${match.creatorName} срещу ${match.opponentName || ''}`,
            details ? el('span', { class: 'rows__sub', text: details }) : null
        ),
        badge(MATCH_STATUS_LABELS.pending_confirmation, 'reserve'),
        el('div', { class: 'rows__actions' }, confirm, reject)
    );
}

async function loadResults() {
    try {
        const matches = (await apiRequest('/api/matches?status=pending_confirmation') || [])
            .filter(match => match.status === 'pending_confirmation');
        resultsList.replaceChildren(...matches.map(resultRow));
        resultsState.className = 'state';
        resultsState.hidden = matches.length > 0;
        resultsState.textContent = 'Няма резултати, които чакат потвърждение.';
    } catch (error) {
        resultsList.replaceChildren();
        resultsState.hidden = false;
        resultsState.className = 'state state--error';
        resultsState.textContent = error.message;
    }
}

async function confirmResult(match, button) {
    const winner = resultWinner(match);
    const confirmed = await askConfirm(
        `Да потвърдим ли резултата ${match.score || ''} от мача ${match.creatorName} срещу ${match.opponentName}${winner ? ` с победител ${winner}` : ''}? Рейтингът ще бъде обновен.`,
        'Потвърди'
    );
    if (!confirmed) {
        return;
    }
    const result = await runAction(button, () => apiRequest(`/api/matches/${match.id}/confirm-result`, {
        method: 'POST',
        errors: { 409: 'Резултатът вече е потвърден или мачът не чака потвърждение.' }
    }), 'Резултатът е потвърден и ранглистата е обновена.');
    if (result !== undefined) {
        loadResults();
    }
}

async function rejectResult(match, button) {
    const confirmed = await askConfirm(
        `Да отхвърлим ли резултата ${match.score || ''} от мача ${match.creatorName} срещу ${match.opponentName}? Мачът ще бъде отменен, а рейтингът няма да се промени.`,
        'Отхвърли'
    );
    if (!confirmed) {
        return;
    }
    const result = await runAction(button, () => apiRequest(`/api/matches/${match.id}/cancel`, {
        method: 'POST',
        errors: { 409: 'Резултатът вече е потвърден или мачът е отменен.' }
    }), 'Резултатът е отхвърлен и мачът е отменен.');
    if (result !== undefined) {
        loadResults();
    }
}

async function startAdminResults() {
    const user = await initPage({ roles: ['admin'] });
    if (user) {
        loadResults();
    }
}

startAdminResults();
