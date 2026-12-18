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
        console.error('Грешка при зареждане на класирането:', error);

        rankingBody.innerHTML = `
            <tr>
                <td colspan="5">
                    Класирането не може да бъде заредено.
                </td>
            </tr>
        `;
    }
}

document.addEventListener('DOMContentLoaded', loadRankings);