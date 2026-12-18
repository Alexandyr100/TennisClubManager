const slotDate = document.getElementById('slot-date');
const slotCoach = document.getElementById('slot-coach');
const slotsList = document.getElementById('slots-list');
const slotsState = document.getElementById('slots-state');

let slotsUser = null;
let loadCounter = 0;

function coachLabel(slot) {
    return slot.coachName || 'Треньор от клуба';
}

function fillCoachSelect(slots) {
    const selected = slotCoach.value;
    const coaches = new Map();
    slots.forEach(slot => coaches.set(slot.coachId, coachLabel(slot)));
    const sorted = [...coaches.entries()].sort((a, b) => a[1].localeCompare(b[1], 'bg'));
    slotCoach.replaceChildren(
        el('option', { value: '', text: 'Всички треньори' }),
        ...sorted.map(([id, name]) => el('option', { value: id, text: name, selected: id === selected }))
    );
    if (selected && !coaches.has(selected)) {
        slotCoach.value = '';
    }
}

function slotCard(slot) {
    const actions = [];
    if (slotsUser.role === 'player') {
        const book = el('button', { class: 'btn btn--primary', type: 'button', text: 'Резервирай' });
        book.addEventListener('click', () => bookSlot(slot, book));
        actions.push(book);
    }
    return el('div', { class: 'slot' },
        el('span', { class: 'slot__time', text: `${formatTime(slot.startTime)}–${formatTime(slot.endTime)}` }),
        badge(SLOT_STATUS_LABELS.available, 'main'),
        actions
    );
}

function renderSlots(slots) {
    const groups = new Map();
    slots
        .filter(slot => slot.status === 'available' && isFuture(slot.scheduledDate, slot.startTime))
        .sort((a, b) => formatTime(a.startTime).localeCompare(formatTime(b.startTime)))
        .forEach(slot => {
            if (!groups.has(slot.coachId)) {
                groups.set(slot.coachId, { name: coachLabel(slot), slots: [] });
            }
            groups.get(slot.coachId).slots.push(slot);
        });

    slotsList.replaceChildren(...[...groups.values()].map(group =>
        el('div', { class: 'coach-block' },
            el('h3', { class: 'coach-block__name', text: group.name }),
            el('div', { class: 'slots', role: 'group', 'aria-label': `Свободни часове при ${group.name}` },
                group.slots.map(slotCard))
        )));

    slotsState.className = 'state';
    slotsState.hidden = groups.size > 0;
    slotsState.textContent = `Няма свободни часове за ${formatDate(slotDate.value)}. Изберете друга дата.`;
}

async function loadSlots() {
    const date = slotDate.value;
    if (!date) {
        slotsList.replaceChildren();
        slotsState.hidden = false;
        slotsState.textContent = 'Изберете дата.';
        return;
    }
    const requestId = ++loadCounter;
    slotsState.hidden = false;
    slotsState.className = 'state';
    slotsState.textContent = 'Зареждане...';
    try {
        const allSlots = await apiRequest(`/api/individual-trainings?date=${encodeURIComponent(date)}`) || [];
        if (requestId !== loadCounter) {
            return;
        }
        fillCoachSelect(allSlots);
        let slots = allSlots;
        if (slotCoach.value) {
            slots = await apiRequest(`/api/individual-trainings?date=${encodeURIComponent(date)}&coachId=${encodeURIComponent(slotCoach.value)}`) || [];
            if (requestId !== loadCounter) {
                return;
            }
        }
        renderSlots(slots);
    } catch (error) {
        if (requestId !== loadCounter) {
            return;
        }
        slotsList.replaceChildren();
        slotsState.hidden = false;
        slotsState.className = 'state state--error';
        slotsState.textContent = error.message;
    }
}

async function bookSlot(slot, button) {
    const confirmed = await askConfirm(
        `Да резервираме ли час при ${coachLabel(slot)} на ${formatInterval(slot.scheduledDate, slot.startTime, slot.endTime)}?`,
        'Резервирай'
    );
    if (!confirmed) {
        return;
    }
    await runAction(button, () => apiRequest(`/api/individual-trainings/${slot.id}/book`, {
        method: 'POST',
        errors: { 409: 'Часът вече е зает.' }
    }), 'Часът е резервиран. Ще го намерите в „Моите резервации“.');
    loadSlots();
}

async function startSlots() {
    slotsUser = await initPage();
    if (!slotsUser) {
        return;
    }
    if (slotsUser.role !== 'player') {
        document.getElementById('slots-lead').textContent = 'Преглед на свободните индивидуални часове в клуба. Резервирането е само за играчи.';
    }
    slotDate.min = todayIso();
    slotDate.value = todayIso();
    document.getElementById('slots-filter').addEventListener('submit', event => event.preventDefault());
    slotDate.addEventListener('change', loadSlots);
    slotCoach.addEventListener('change', loadSlots);
    loadSlots();
}

startSlots();
