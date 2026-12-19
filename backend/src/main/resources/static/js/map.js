const MAP_TILE_URL = 'https://tile.openstreetmap.org/{z}/{x}/{y}.png';
const MAP_ATTRIBUTION = '&copy; <a href="https://www.openstreetmap.org/copyright">OpenStreetMap</a>';
const MAP_DEFAULT_CENTER = [42.6977, 23.3219];
const MAP_DEFAULT_ZOOM = 12;
const MAP_CLUB_ZOOM = 16;

function clubHasCoordinates(club) {
    return Boolean(club)
        && typeof club.latitude === 'number'
        && typeof club.longitude === 'number';
}

function createBaseMap(container) {
    const map = L.map(container, { zoomControl: false, scrollWheelZoom: false });
    L.control.zoom({ zoomInTitle: 'Приближи', zoomOutTitle: 'Отдалечи' }).addTo(map);
    map.attributionControl.setPrefix('<a href="https://leafletjs.com">Leaflet</a>');
    L.tileLayer(MAP_TILE_URL, { maxZoom: 19, attribution: MAP_ATTRIBUTION }).addTo(map);
    map.setView(MAP_DEFAULT_CENTER, MAP_DEFAULT_ZOOM);
    return map;
}

function clubPopup(club) {
    return el('div', null,
        el('strong', { text: club.name || 'Клуб' }),
        club.address ? el('br') : null,
        club.address || null
    );
}

function createClubMap(container) {
    const map = createBaseMap(container);
    let marker = null;

    return {
        show(club) {
            map.invalidateSize();
            if (marker) {
                marker.remove();
                marker = null;
            }
            if (!clubHasCoordinates(club)) {
                map.setView(MAP_DEFAULT_CENTER, MAP_DEFAULT_ZOOM);
                return false;
            }
            const position = [club.latitude, club.longitude];
            marker = L.marker(position, { alt: 'Местоположение на клуба' }).addTo(map);
            marker.bindPopup(clubPopup(club));
            map.setView(position, MAP_CLUB_ZOOM);
            return true;
        },
        refresh() {
            map.invalidateSize();
        }
    };
}

function createEditableClubMap(container, onManualMove) {
    const map = createBaseMap(container);
    let marker = null;

    function place(lat, lng) {
        if (marker) {
            marker.setLatLng([lat, lng]);
            return;
        }
        marker = L.marker([lat, lng], { draggable: true, alt: 'Местоположение на клуба' }).addTo(map);
        marker.on('dragend', () => {
            const point = marker.getLatLng();
            onManualMove(point.lat, point.lng);
        });
    }

    map.on('click', event => {
        place(event.latlng.lat, event.latlng.lng);
        onManualMove(event.latlng.lat, event.latlng.lng);
    });

    return {
        show(club) {
            map.invalidateSize();
            if (!clubHasCoordinates(club)) {
                if (marker) {
                    marker.remove();
                    marker = null;
                }
                map.setView(MAP_DEFAULT_CENTER, MAP_DEFAULT_ZOOM);
                return false;
            }
            place(club.latitude, club.longitude);
            map.setView([club.latitude, club.longitude], MAP_CLUB_ZOOM);
            return true;
        },
        position() {
            if (!marker) {
                return null;
            }
            const point = marker.getLatLng();
            return {
                latitude: Number(point.lat.toFixed(6)),
                longitude: Number(point.lng.toFixed(6))
            };
        }
    };
}
