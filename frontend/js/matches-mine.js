const myMatchesList = document.getElementById('my-matches-list');
const myMatchesMessage = document.getElementById('my-matches-message');

function formatMatchDate(dateString) {
    return new Date(`${dateString}T00:00:00`).toLocaleDateString('bg-BG', {
        weekday: 'short',
        day: 'numeric',
        month: 'short'
    });
}

function renderMyMatches() {
    myMatchesList.replaceChildren();

    const myMatches = mockMatches.filter(match =>
        match.creatorId === mockCurrentUser.id ||
        match.opponentId === mockCurrentUser.id
    );

    if (myMatches.length === 0) {
        myMatchesMessage.textContent = 'Все още нямате покани или приети мачове.';
        myMatchesMessage.hidden = false;
        return;
    }

    myMatchesMessage.hidden = true;

    myMatches.forEach(match => {
        const item = document.createElement('li');
        item.className = 'rows__item';

        const info = document.createElement('div');

        const title = document.createElement('strong');

        const isCreator = match.creatorId === mockCurrentUser.id;

        title.textContent = isCreator
            ? 'Твоята покана'
            : `срещу ${match.creatorName}`;

        const details = document.createElement('p');
        details.className = 'rows__sub';

        const opponent = isCreator
            ? (match.opponentName || 'Очаква се противник')
            : match.creatorName;

        details.textContent =
            `${opponent} · ${formatMatchDate(match.scheduledDate)} · ${match.scheduledTime} · ${match.level}`;

        const status = document.createElement('span');

        const statusTranslations = {
            open: 'Отворена',
            accepted: 'Приета',
            pending_confirmation: 'Очаква потвърждение',
            completed: 'Завършен',
            cancelled: 'Отменен'
        };

        status.textContent = statusTranslations[match.status] || match.status.replaceAll('_', ' ');
        status.className = 'rows__sub';

        info.append(title, details, status);
        item.appendChild(info);

        myMatchesList.appendChild(item);
    });
}

renderMyMatches();