const mockDashboard = {
    user: {
        firstName: 'Test',
        lastName: 'Player',
        club: 'Sample Club',
        role: 'Club admin'
    },

    nextTraining: {
        date: 'Sat 19 Dec, 18:00',
        info: 'Group training · Coach Sample'
    },

    nextMatch: {
        date: 'Tue 22 Dec, 10:00',
        info: 'vs Maria Sample'
    },

    rating: 1016,
    rank: 3,
    waitingMatches: 1,

    upcoming: [
        {
            date: 'Sat 19 Dec, 18:00',
            description: 'Group training · Coach Sample',
            status: 'Main participant'
        },
        {
            date: 'Mon 21 Dec, 18:00',
            description: 'Individual session · Coach Sample',
            status: 'Confirmed'
        }
    ],

    recentMatches: [
        {
            date: '01/12/2026',
            opponent: 'Alex Sample',
            status: 'Confirmed'
        },
        {
            date: '24/11/2026',
            opponent: 'Maria Sample',
            status: 'Confirmed'
        },
        {
            date: '17/11/2026',
            opponent: 'Ivan Sample',
            status: 'Cancelled'
        }
    ]
};


// Update text
function loadDashboard(data) {
    document.getElementById('welcome-message').textContent =
        `Welcome back, ${data.user.firstName}`;

    document.getElementById('sidebar-name').textContent =
        `${data.user.firstName} ${data.user.lastName}`;

    document.getElementById('sidebar-meta').textContent =
        `${data.user.club} · ${data.user.role}`;
    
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
        `Place in the club ranking: ${data.rank}`;

    document.getElementById('waiting-count').textContent =
        `${data.waitingMatches} match${data.waitingMatches !== 1 ? 'es' : ''}`;

    renderUpcoming(data.upcoming);
    renderRecentMatches(data.recentMatches);
}


// Render upcoming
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
        badge.textContent = item.status;

        li.append(date, description, badge);
        list.appendChild(li);
    });
}


// Render recent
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
        opponent.textContent = `vs ${match.opponent}`;

        const badge = document.createElement('span');
        badge.className = match.status === 'Cancelled'
            ? 'badge badge--cancelled'
            : 'badge badge--main';

        badge.textContent = match.status;

        li.append(date, opponent, badge);
        list.appendChild(li);
    });
}


// Initialize
document.addEventListener('DOMContentLoaded', () => {
    loadDashboard(mockDashboard);

    const logoutButton = document.getElementById('logout-button');

    logoutButton.addEventListener('click', logoutUser);
});
