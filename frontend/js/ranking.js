async function loadRankings() {
    const rankingBody = document.getElementById('ranking-body');

    try {
        const rankings = await apiRequest('/api/rankings');

        rankingBody.innerHTML = '';

        rankings.forEach(player => {
            const row = document.createElement('tr');

            const values = [
                player.rank,
                `${player.firstName} ${player.lastName}`,
                player.eloRating,
                '-',
                '-'
            ];

            values.forEach(value => {
                const cell = document.createElement('td');
                cell.textContent = value;
                row.appendChild(cell);
            });

            rankingBody.appendChild(row);
        });

    } catch (error) {
        console.error('Ranking error:', error);

        rankingBody.innerHTML = `
            <tr>
                <td colspan="5">
                    Could not load rankings.
                </td>
            </tr>
        `;
    }
}

document.addEventListener('DOMContentLoaded', loadRankings);
