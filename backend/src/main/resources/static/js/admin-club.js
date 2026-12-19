const clubForm = document.getElementById('club-form');
const clubAddressInput = document.getElementById('club-address');
const clubNotice = document.getElementById('club-notice');
const clubError = document.getElementById('club-error');
const clubCoords = document.getElementById('club-coords');
const savePointButton = document.getElementById('save-point');

const MANUAL_POINT_PROMPT = 'Адресът не беше намерен на картата. Моля, отбележете точката ръчно, като щракнете върху картата, и натиснете „Запази ръчно избраната точка“.';

let editableMap = null;
let currentClub = null;

function describeCoordinates(club) {
    if (clubHasCoordinates(club)) {
        clubCoords.textContent = `Запазена точка: ${club.latitude.toFixed(6)}, ${club.longitude.toFixed(6)}`;
    } else {
        clubCoords.textContent = 'Клубът все още няма запазена точка на картата.';
    }
}

function onManualMove(lat, lng) {
    savePointButton.disabled = false;
    clubCoords.textContent = `Ръчно избрана точка: ${lat.toFixed(6)}, ${lng.toFixed(6)}. Натиснете „Запази ръчно избраната точка“.`;
    showFormError(clubNotice, '');
}

function showClub(club) {
    currentClub = club;
    describeCoordinates(club);
    savePointButton.disabled = true;
    if (editableMap) {
        editableMap.show(club);
    }
}

async function saveLocation(body) {
    return apiRequest('/api/admin/club/location', {
        method: 'PUT',
        body,
        errors: { 400: 'Въведете адрес на клуба. Ако поставяте точка ръчно, тя трябва да е валидна.' }
    });
}

clubForm.addEventListener('submit', async event => {
    event.preventDefault();
    showFormError(clubError, '');
    showFormError(clubNotice, '');
    const address = clubAddressInput.value.trim();
    clubAddressInput.setAttribute('aria-invalid', String(!address));
    if (!address) {
        showFormError(clubError, 'Липсват задължителни данни: въведете адрес на клуба.');
        return;
    }
    const unchanged = Boolean(currentClub && currentClub.address === address);
    const submit = clubForm.querySelector('button[type="submit"]');
    const updated = await runAction(submit, () => saveLocation({ address }));
    if (updated === undefined) {
        return;
    }
    showClub(updated);
    if (unchanged && clubHasCoordinates(updated)) {
        showToast('Адресът не е променен. Запазената точка на картата остава същата.');
    } else if (clubHasCoordinates(updated)) {
        showToast('Адресът е запазен и местоположението е отбелязано на картата.');
    } else {
        showFormError(clubNotice, MANUAL_POINT_PROMPT);
    }
});

savePointButton.addEventListener('click', async () => {
    showFormError(clubError, '');
    const point = editableMap ? editableMap.position() : null;
    const address = clubAddressInput.value.trim() || (currentClub && currentClub.address) || '';
    if (!point) {
        showFormError(clubError, 'Първо отбележете точката на картата.');
        return;
    }
    if (!address) {
        showFormError(clubError, 'Липсват задължителни данни: въведете адрес на клуба.');
        return;
    }
    const updated = await runAction(savePointButton, () => saveLocation({
        address,
        latitude: point.latitude,
        longitude: point.longitude
    }), 'Ръчно избраната точка е запазена.');
    if (updated !== undefined) {
        clubAddressInput.value = updated.address || address;
        showClub(updated);
    }
});

async function startAdminClub() {
    const user = await initPage({ roles: ['admin'] });
    if (!user) {
        return;
    }
    const club = user.club || {};
    clubAddressInput.value = club.address || '';

    const mapNode = document.getElementById('club-map');
    if (typeof L === 'undefined') {
        mapNode.hidden = true;
        showFormError(clubError, 'Картата не може да бъде заредена. Проверете интернет връзката и презаредете страницата.');
    } else {
        editableMap = createEditableClubMap(mapNode, onManualMove);
    }
    showClub(club);
    if (editableMap && !clubHasCoordinates(club)) {
        showFormError(clubNotice, club.address ? MANUAL_POINT_PROMPT : 'Въведете адреса на клуба и натиснете „Намери по адреса“.');
    }
}

startAdminClub();
