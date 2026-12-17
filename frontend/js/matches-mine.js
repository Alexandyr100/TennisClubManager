
const myMatchesList = document.getElementById('my-matches-list');
const myMatchesMessage = document.getElementById('my-matches-message');

function formatMatchDate(dateString) {
    return new Date(`${dateString}T00:00:00`).toLocaleDateString('en-GB', {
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
        myMatchesMessage.textContent = 'You have no invitations or accepted matches yet.';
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
            ? `Your invitation`
            : `vs. ${match.creatorName}`;

        const details = document.createElement('p');
        details.className = 'rows__sub';

        const opponent = isCreator
            ? (match.opponentName || 'Waiting for opponent')
            : match.creatorName;

        details.textContent =
            `${opponent} · ${formatMatchDate(match.scheduledDate)} · ${match.scheduledTime} · ${match.level}`;

        const status = document.createElement('span');
        status.textContent = match.status.replaceAll('_', ' ');
        status.className = 'rows__sub';

        info.append(title, details, status);
        item.appendChild(info);

        myMatchesList.appendChild(item);
    });
}

renderMyMatches();
