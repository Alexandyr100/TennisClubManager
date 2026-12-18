const defaultMockMatches = [
    {
        id: 1,
        creatorName: 'Даниел Петров',
        creatorId: 'player-1',
        opponentName: null,
        opponentId: null,
        scheduledDate: '2026-12-18',
        scheduledTime: '16:00',
        level: 'Intermediate',
        status: 'open'
    },
    {
        id: 2,
        creatorName: 'Мартин Иванов',
        creatorId: 'player-2',
        opponentName: null,
        opponentId: null,
        scheduledDate: '2026-12-19',
        scheduledTime: '11:30',
        level: 'Advanced',
        status: 'open'
    }
];

// Зареждане на запазените мачове или използване на примерните данни.
let mockMatches;

try {
    const savedMatches = localStorage.getItem('mockMatches');
    mockMatches = savedMatches
        ? JSON.parse(savedMatches)
        : defaultMockMatches;
} catch {
    mockMatches = defaultMockMatches;
}

const mockCurrentUser = {
    id: 'you',
    name: 'Ти'
};

let nextMatchId = Math.max(
    2,
    ...mockMatches.map(match => Number(match.id) || 0)
) + 1;

// Запазване на мачовете между посещенията на страницата.
function saveMockMatches() {
    localStorage.setItem('mockMatches', JSON.stringify(mockMatches));
}