
const mapElement = document.getElementById('club-map');
const addressInput = document.getElementById('club-address');
const searchButton = document.getElementById('search-location');
const saveButton = document.getElementById('save-location');
const clubError = document.getElementById('club-error');

let currentAddress = '';
let currentLocation = [42.6977, 23.3219];

const clubMap = L.map(mapElement).setView(currentLocation, 15);

L.tileLayer('https://{s}.tile.openstreetmap.org/{z}/{x}/{y}.png', {
    attribution: '&copy; OpenStreetMap contributors'
}).addTo(clubMap);

const clubMarker = L.marker(currentLocation, {
    draggable: true
}).addTo(clubMap);

clubMarker.bindPopup('Тестово местоположение').openPopup();

function showClubMessage(message) {
    clubError.textContent = message;
    clubError.hidden = false;
}

function hideClubMessage() {
    clubError.textContent = '';
    clubError.hidden = true;
}

async function searchLocation() {
    const address = addressInput.value.trim();

    if (!address) {
        showClubMessage('Моля, въведете адрес.');
        return;
    }

    hideClubMessage();
    searchButton.disabled = true;
    searchButton.textContent = 'Търсене...';

    try {
        const url = `https://nominatim.openstreetmap.org/search?format=jsonv2&limit=1&q=${encodeURIComponent(address)}`;

        const response = await fetch(url);

        if (!response.ok) {
            throw new Error('Грешка при търсенето на адреса.');
        }

        const results = await response.json();

        if (results.length === 0) {
            showClubMessage('Не е намерен адрес. Опитайте с друго търсене.');
            return;
        }

        const result = results[0];

        const latitude = Number(result.lat);
        const longitude = Number(result.lon);

        currentLocation = [latitude, longitude];
        currentAddress = result.display_name;

        clubMap.setView(currentLocation, 16);
        clubMarker.setLatLng(currentLocation);
        clubMarker.bindPopup(currentAddress).openPopup();

        addressInput.value = currentAddress;

    } catch (error) {
        console.error('Address search error:', error);
        showClubMessage('Търсенето не беше успешно. Опитайте отново.');
    } finally {
        searchButton.disabled = false;
        searchButton.textContent = 'Търси';
    }
}

clubMarker.on('dragend', async () => {
    const position = clubMarker.getLatLng();

    currentLocation = [position.lat, position.lng];

    hideClubMessage();

    try {
        const url = `https://nominatim.openstreetmap.org/reverse?format=jsonv2&lat=${position.lat}&lon=${position.lng}`;

        const response = await fetch(url);

        if (!response.ok) {
            throw new Error('Reverse geocoding failed.');
        }

        const result = await response.json();

        if (result.display_name) {
            currentAddress = result.display_name;
            addressInput.value = currentAddress;
            clubMarker.bindPopup(currentAddress).openPopup();
        }

    } catch (error) {
        console.error('Address lookup error:', error);
        showClubMessage('Адресът не можа да бъде определен. Можете да го въведете ръчно.');
    }
});

searchButton.addEventListener('click', searchLocation);

addressInput.addEventListener('keydown', (event) => {
    if (event.key === 'Enter') {
        event.preventDefault();
        searchLocation();
    }
});

saveButton.addEventListener('click', async () => {
    const address = addressInput.value.trim();

    if (!address) {
        showClubMessage('Моля, въведете адрес.');
        return;
    }

    hideClubMessage();

    saveButton.disabled = true;
    saveButton.textContent = 'Запазване...';

    try {
        await apiRequest('/api/admin/club/location', {
            method: 'PUT',
            body: JSON.stringify({
                address: address,
                latitude: currentLocation[0],
                longitude: currentLocation[1]
            })
        });

        showClubMessage('Местоположението на клуба е запазено успешно.');

    } catch (error) {
        console.error('Location saving error:', error);
        showClubMessage(error.message);
    } finally {
        saveButton.disabled = false;
        saveButton.textContent = 'Запази местоположението';
    }
});

setTimeout(() => {
    clubMap.invalidateSize();
}, 100);
