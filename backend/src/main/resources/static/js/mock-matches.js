const defaultMockMatches = [
    {
        id: 1,
        creatorName: 'Daniel Petrov',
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
        creatorName: 'Martin Ivanov',
        creatorId: 'player-2',
        opponentName: null,
        opponentId: null,
        scheduledDate: '2026-12-19',
        scheduledTime: '11:30',
        level: 'Advanced',
        status: 'open'
    }
];

// Load saved matches, or use the defaults.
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
    name: 'You'
};

let nextMatchId = Math.max(
    2,
    ...mockMatches.map(match => Number(match.id) || 0)
) + 1;

// Save matches between page visits.
function saveMockMatches() {
    localStorage.setItem('mockMatches', JSON.stringify(mockMatches));
}