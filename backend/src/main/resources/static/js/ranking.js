async function startRanking() {
    const user = await initPage();
    if (!user) {
        return;
    }
    const body = document.getElementById('ranking-body');
    const state = document.getElementById('ranking-state');
    try {
        const rankings = await apiRequest('/api/rankings') || [];
        body.replaceChildren(...rankings.map(player => {
            const isMe = player.playerId === user.id;
            return el('tr', { class: isMe ? 'table__row--me' : null },
                el('td', { 'data-label': 'Място', text: player.rank }),
                el('td', { 'data-label': 'Играч' },
                    fullName(player),
                    isMe ? ' ' : null,
                    isMe ? badge('Вие', 'main') : null
                ),
                el('td', { 'data-label': 'Elo точки', text: player.eloRating })
            );
        }));
        state.hidden = rankings.length > 0;
        state.textContent = 'В клуба все още няма играчи в ранглистата.';
    } catch (error) {
        state.className = 'state state--error';
        state.textContent = error.message;
    }
}

startRanking();
