const mockDashboard = {
    user: {
        firstName: 'Тест',
        lastName: 'Играч',
        club: 'Примерен клуб',
        role: 'Club coach'
    },

    nextTraining: {
        date: 'Съб, 19 дек., 18:00',
        info: 'Групова тренировка · Примерен треньор'
    },

    nextMatch: {
        date: 'Вт, 22 дек., 10:00',
        info: 'срещу Мария Примерова'
    },

    rating: 1016,
    rank: 3,
    waitingMatches: 1,

    upcoming: [
        {
            date: 'Съб, 19 дек., 18:00',
            description: 'Групова тренировка · Примерен треньор',
            status: 'Main participant'
        },
        {
            date: 'Пон, 21 дек., 18:00',
            description: 'Индивидуална тренировка · Примерен треньор',
            status: 'Confirmed'
        }
    ],

    recentMatches: [
        {
            date: '01/12/2026',
            opponent: 'Алекс Примеров',
            status: 'Confirmed'
        },
        {
            date: '24/11/2026',
            opponent: 'Мария Примерова',
            status: 'Confirmed'
        },
        {
            date: '17/11/2026',
            opponent: 'Иван Примеров',
            status: 'Cancelled'
        }
    ]
};


// Превод на ролите и статусите за визуализация.
function translateRole(role) {
    const translations = {
        'Club coach': 'Треньор на клуба',
        'Club admin': 'Администратор на клуба',
        'Player': 'Играч'
    };

    return translations[role] || role;
}

function translateStatus(status) {
    const translations = {
        'Main participant': 'Основен участник',
        'Confirmed': 'Потвърден',
        'Cancelled': 'Отменен'
    };

    return translations[status] || status;
}


// Обновяване на информацията в таблото.
function loadDashboard(data) {
    document.getElementById('welcome-message').textContent =
        `Добре дошъл/дошла отново, ${data.user.firstName}`;

    document.getElementById('sidebar-name').textContent =
        `${data.user.firstName} ${data.user.lastName}`;

    document.getElementById('sidebar-meta').textContent =
        `${data.user.club} · ${translateRole(data.user.role)}`;

    const adminTools = document.getElementById('admin-tools');

    const isAdmin = String(data.user.role || '')
        .toLowerCase()
        .includes('admin');

    adminTools.hidden = !isAdmin;

    document.getElementById('next-training-date').textContent =
        data.nextTraining.date;

    document.getElementById('next-training-info').textContent =
        data.nextTraining.info;

    document.getElementById('next-match-date').textContent =
        data.nextMatch.date;

    document.getElementById('next-match-info').textContent =
        data.nextMatch.info;

    document.getElementById('player-rating').textContent =
        data.rating;

    document.getElementById('player-rank').textContent =
        `Място в класирането на клуба: ${data.rank}`;

    document.getElementById('waiting-count').textContent =
        `${data.waitingMatches} ${data.waitingMatches !== 1 ? 'мачa' : 'мач'}`;

    renderUpcoming(data.upcoming);
    renderRecentMatches(data.recentMatches);
}


// Показване на предстоящите събития.
function renderUpcoming(items) {
    const list = document.getElementById('upcoming-list');

    list.innerHTML = '';

    items.forEach(item => {
        const li = document.createElement('li');
        li.className = 'rows__item';

        const date = document.createElement('span');
        date.className = 'rows__when';
        date.textContent = item.date;

        const description = document.createElement('span');
        description.className = 'rows__what';
        description.textContent = item.description;

        const badge = document.createElement('span');
        badge.className = 'badge badge--main';
        badge.textContent = translateStatus(item.status);

        li.append(date, description, badge);
        list.appendChild(li);
    });
}


// Показване на последните мачове.
function renderRecentMatches(matches) {
    const list = document.getElementById('recent-matches-list');

    list.innerHTML = '';

    matches.forEach(match => {
        const li = document.createElement('li');
        li.className = 'rows__item';

        const date = document.createElement('span');
        date.className = 'rows__when';
        date.textContent = match.date;

        const opponent = document.createElement('span');
        opponent.className = 'rows__what';
        opponent.textContent = `срещу ${match.opponent}`;

        const badge = document.createElement('span');
        badge.className = match.status === 'Cancelled'
            ? 'badge badge--cancelled'
            : 'badge badge--main';

        badge.textContent = translateStatus(match.status);

        li.append(date, opponent, badge);
        list.appendChild(li);
    });
}


// Инициализация.
document.addEventListener('DOMContentLoaded', () => {
    loadDashboard(mockDashboard);
});