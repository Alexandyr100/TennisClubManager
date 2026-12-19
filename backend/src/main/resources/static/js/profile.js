function detailRow(label, value) {
    return el('div', { class: 'details__row' },
        el('dt', { text: label }),
        el('dd', { text: value })
    );
}

function renderPersonal(user) {
    const rows = [
        detailRow('Име', fullName(user)),
        detailRow('Имейл', user.email || ''),
        user.phone ? detailRow('Телефон', user.phone) : null,
        detailRow('Роля', ROLE_LABELS[user.role] || ''),
        detailRow('Elo рейтинг', String(user.eloRating ?? '')),
        detailRow('Клуб', user.club && user.club.name ? user.club.name : ''),
        user.createdAt ? detailRow('Профил от', formatTimestamp(user.createdAt)) : null,
        user.privacyConsentAt ? detailRow('Съгласие с политиката', formatTimestamp(user.privacyConsentAt)) : null
    ].filter(Boolean);
    document.getElementById('personal-details').replaceChildren(...rows);
}

function renderClub(user) {
    const club = user.club || {};
    const info = document.getElementById('club-info');
    const mapNode = document.getElementById('club-map');
    info.textContent = club.address ? `${club.name}, ${club.address}` : (club.name || '');

    if (typeof L === 'undefined' || !clubHasCoordinates(club)) {
        mapNode.hidden = true;
        info.textContent += club.address
            ? '. Местоположението все още не е отбелязано на картата.'
            : ' Клубът все още няма въведен адрес.';
        return;
    }
    createClubMap(mapNode).show(club);
}

function renderUpcoming(user) {
    const items = upcomingParticipations(user);
    document.getElementById('upcoming-list').replaceChildren(...items.map(item => participationRow(item)));
    const state = document.getElementById('upcoming-state');
    state.hidden = items.length > 0;
    state.textContent = 'Нямате предстоящи тренировки или мачове.';
}

async function downloadMyData(event) {
    const button = event.currentTarget;
    await runAction(button, async () => {
        const data = await apiRequest('/api/users/me/export');
        const blob = new Blob([JSON.stringify(data, null, 2)], { type: 'application/json' });
        const url = URL.createObjectURL(blob);
        const link = el('a', { href: url, download: 'my-tennis-data.json' });
        document.body.append(link);
        link.click();
        link.remove();
        setTimeout(() => URL.revokeObjectURL(url), 1000);
    }, 'Файлът с вашите данни е изтеглен.');
}

async function startProfile() {
    const user = await initPage();
    if (!user) {
        return;
    }
    renderPersonal(user);
    renderClub(user);
    renderUpcoming(user);
    document.getElementById('download-data').addEventListener('click', downloadMyData);
}

startProfile();
