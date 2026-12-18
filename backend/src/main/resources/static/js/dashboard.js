function renderNextTraining(items) {
    const next = items.find(item => item.kind !== 'match');
    const value = document.getElementById('next-training');
    const info = document.getElementById('next-training-info');
    const badgeHolder = document.getElementById('next-training-badge');
    if (!next) {
        value.textContent = 'Няма записване';
        info.textContent = 'Запишете се за групова тренировка или резервирайте индивидуален час.';
        badgeHolder.replaceChildren();
        return;
    }
    value.textContent = participationWhen(next);
    info.textContent = [next.title, next.sub].filter(Boolean).join(' · ');
    badgeHolder.replaceChildren(badge(next.badgeText, next.badgeVariant));
}

function renderNextMatch(items) {
    const next = items.find(item => item.kind === 'match');
    const value = document.getElementById('next-match');
    const info = document.getElementById('next-match-info');
    const badgeHolder = document.getElementById('next-match-badge');
    if (!next) {
        value.textContent = 'Няма мач';
        info.textContent = 'Публикувайте покана или приемете покана от друг играч.';
        badgeHolder.replaceChildren();
        return;
    }
    value.textContent = formatDateTime(next.date, next.start);
    info.textContent = [next.title, next.sub].filter(Boolean).join(' · ');
    badgeHolder.replaceChildren(badge(next.badgeText, next.badgeVariant));
}

function renderUpcoming(items) {
    const list = document.getElementById('upcoming-list');
    const state = document.getElementById('upcoming-state');
    list.replaceChildren(...items.slice(0, 6).map(item => participationRow(item)));
    state.hidden = items.length > 0;
    state.textContent = 'Нямате предстоящи участия.';
}

async function loadRank(user) {
    const rank = document.getElementById('rank');
    try {
        const rankings = await apiRequest('/api/rankings') || [];
        const mine = rankings.find(row => row.playerId === user.id);
        rank.textContent = mine
            ? `Място в клубната ранглиста: ${mine.rank} от ${rankings.length}`
            : 'Не участвате в ранглистата на играчите.';
    } catch (error) {
        rank.textContent = error.message;
    }
}

function opponentOf(match, user) {
    return match.creatorId === user.id ? match.opponentName : match.creatorName;
}

function renderRecent(matches, user) {
    const list = document.getElementById('recent-list');
    const state = document.getElementById('recent-state');
    const recent = matches
        .filter(match => match.status === 'completed' || match.status === 'cancelled')
        .sort((a, b) => sortKey(b.scheduledDate, b.scheduledTime).localeCompare(sortKey(a.scheduledDate, a.scheduledTime)))
        .slice(0, 5);

    list.replaceChildren(...recent.map(match => {
        const opponent = opponentOf(match, user);
        let sub = match.score ? `Резултат: ${match.score}` : '';
        if (match.status === 'completed' && match.winnerId) {
            sub = `${match.winnerId === user.id ? 'Победа' : 'Загуба'}${sub ? ' · ' + sub : ''}`;
        }
        return el('li', { class: 'rows__item' },
            el('span', { class: 'rows__when', text: formatDate(match.scheduledDate) }),
            el('span', { class: 'rows__what' },
                opponent ? `срещу ${opponent}` : 'Покана без противник',
                sub ? el('span', { class: 'rows__sub', text: sub }) : null
            ),
            badge(MATCH_STATUS_LABELS[match.status], match.status === 'completed' ? 'main' : 'muted')
        );
    }));
    state.hidden = recent.length > 0;
    state.textContent = 'Все още нямате изиграни мачове.';
}

function renderPending(matches, user) {
    const count = document.getElementById('pending-count');
    const info = document.getElementById('pending-info');
    const link = document.getElementById('pending-link');
    const pending = matches.filter(match => match.status === 'pending_confirmation');

    if (user.role === 'admin') {
        count.textContent = `${pending.length} ${pending.length === 1 ? 'резултат' : 'резултата'}`;
        info.textContent = 'Резултати от мачове в клуба, които чакат вашето потвърждение.';
        link.href = 'admin-results.html';
        link.textContent = 'Към потвърждаването';
        link.hidden = false;
        return;
    }
    const mine = pending.filter(match => match.creatorId === user.id || match.opponentId === user.id);
    count.textContent = `${mine.length} ${mine.length === 1 ? 'мач' : 'мача'}`;
    info.textContent = 'Резултатът чака потвърждение от администратора на клуба.';
    link.hidden = mine.length === 0;
}

async function loadMatches(user) {
    try {
        const matches = await apiRequest('/api/matches') || [];
        const mine = matches.filter(match => match.creatorId === user.id || match.opponentId === user.id);
        renderRecent(mine, user);
        renderPending(matches, user);
    } catch (error) {
        const state = document.getElementById('recent-state');
        state.hidden = false;
        state.textContent = error.message;
        document.getElementById('pending-info').textContent = error.message;
    }
}

async function startDashboard() {
    const user = await initPage();
    if (!user) {
        return;
    }
    document.getElementById('welcome').textContent = `Здравейте, ${user.firstName}!`;
    document.getElementById('rating').textContent = user.eloRating;

    const items = upcomingParticipations(user);
    renderNextTraining(items);
    renderNextMatch(items);
    renderUpcoming(items);

    loadRank(user);
    loadMatches(user);
}

startDashboard();
