const registerForm = document.getElementById('register-form');
const registerError = document.getElementById('register-error');
const clubSelect = document.getElementById('club');
const clubMapElement = document.getElementById('club-map');

let clubMap = null;
let clubMarker = null;

const clubsById = new Map();

async function loadClubs() {
    try {
        const clubs = await apiRequest('/api/clubs');

        clubs.forEach(club => {
            const option = document.createElement('option');

            option.value = club.id;
            option.textContent = club.name;

            clubSelect.appendChild(option);
            clubsById.set(String(club.id), club);
        });

    } catch (error) {
        console.error('Грешка при зареждане на клубовете:', error);
        showRegisterError(error.message);
    }
}

function showClubMap(club) {
    if (typeof L === 'undefined') {
        console.error('Leaflet не е зареден.');
        return;
    }

    if (
        !club ||
        club.latitude == null ||
        club.longitude == null ||
        !Number.isFinite(Number(club.latitude)) ||
        !Number.isFinite(Number(club.longitude))
    ) {
        clubMapElement.hidden = true;
        return;
    }

    const latitude = Number(club.latitude);
    const longitude = Number(club.longitude);

    clubMapElement.hidden = false;

    if (!clubMap) {
        clubMap = L.map('club-map').setView(
            [latitude, longitude],
            15
        );

        L.tileLayer('https://{s}.tile.openstreetmap.org/{z}/{x}/{y}.png', {
            attribution: '&copy; OpenStreetMap contributors'
        }).addTo(clubMap);
    } else {
        clubMap.setView([latitude, longitude], 15);
    }

    if (clubMarker) {
        clubMarker.setLatLng([latitude, longitude]);
    } else {
        clubMarker = L.marker([latitude, longitude]).addTo(clubMap);
    }

    clubMarker.bindPopup(club.name).openPopup();

    clubMap.invalidateSize();
}

clubSelect.addEventListener('change', () => {
    const selectedClub = clubsById.get(clubSelect.value);

    showClubMap(selectedClub);
});

registerForm.addEventListener('submit', async (event) => {
    event.preventDefault();

    registerError.hidden = true;

    const firstName = document.getElementById('first-name').value.trim();
    const lastName = document.getElementById('last-name').value.trim();
    const email = document.getElementById('email').value.trim();
    const clubId = clubSelect.value;
    const password = document.getElementById('password').value;
    const confirmPassword = document.getElementById('confirm-password').value;
    const privacy = document.getElementById('privacy').checked;

    if (!firstName || !lastName || !email || !clubId || !password || !confirmPassword) {
        showRegisterError('Моля, попълнете всички полета.');
        return;
    }

    if (password.length < 8) {
        showRegisterError('Паролата трябва да съдържа поне 8 символа.');
        return;
    }

    if (password !== confirmPassword) {
        showRegisterError('Паролите не съвпадат.');
        return;
    }

    if (!privacy) {
        showRegisterError('Трябва да се съгласите с правилата на клуба и политиката за поверителност.');
        return;
    }

    try {
        await apiRequest('/api/auth/register', {
            method: 'POST',
            body: JSON.stringify({
                firstName: firstName,
                lastName: lastName,
                email: email,
                password: password,
                clubId: clubId,
                privacyPolicyAccepted: privacy
            })
        });

        window.location.href = 'login.html';

    } catch (error) {
        console.error('Грешка при регистрация:', error);
        showRegisterError(error.message);
    }
});

function showRegisterError(message) {
    registerError.textContent = message;
    registerError.hidden = false;
}

loadClubs();