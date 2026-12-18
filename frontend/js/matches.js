const matchList = document.getElementById('open-invitations-list');

const createButton = document.getElementById('create-match-button');
const createDialog = document.getElementById('create-match-dialog');
const closeButton = document.getElementById('close-match-dialog');
const createForm = document.getElementById('create-match-form');

const matchError = document.getElementById('create-match-error');
const matchesMessage = document.getElementById('matches-message');

const dateInput = document.getElementById('match-date');
const timeInput = document.getElementById('match-time');
const levelInput = document.getElementById('match-level');

// Задаване на днешната дата като най-ранна възможна дата за избор.
function getToday() {
    const today = new Date();
    const year = today.getFullYear();
    const month = String(today.getMonth() + 1).padStart(2, '0');
    const day = String(today.getDate()).padStart(2, '0');

    return `${year}-${month}-${day}`;
}

dateInput.min = getToday();

// Отваряне и затваряне на прозореца за покана.
createButton.addEventListener('click', () => {
    matchError.hidden = true;
    createDialog.showModal();
});

closeButton.addEventListener('click', () => {
    createDialog.close();
});

// Показване на съобщения.
function showMessage(message) {
    matchesMessage.textContent = message;
    matchesMessage.hidden = false;
}

function showError(message) {
    matchError.textContent = message;
    matchError.hidden = false;
}

// Форматиране на датата за показване.
function formatMatchDate(dateString) {
    return new Date(`${dateString}T00:00:00`).toLocaleDateString('bg-BG', {
        weekday: 'short',
        day: 'numeric',
        month: 'short'
    });
}

// Създаване на HTML елемент за една покана.
function createMatchElement(match) {
    const item = document.createElement('article');
    item.className = 'rows__item';

    const information = document.createElement('div');

    const title = document.createElement('strong');
    title.textContent = match.creatorName;

    const details = document.createElement('p');
    details.className = 'rows__sub';
    details.textContent =
        `${formatMatchDate(match.scheduledDate)} · ${match.scheduledTime} · ${match.level}`;

    information.append(title, details);

    const acceptButton = document.createElement('button');
    acceptButton.className = 'btn btn--primary';

    if (match.status === 'accepted') {
        acceptButton.textContent = 'Приета';
        acceptButton.disabled = true;
    } else {
        acceptButton.textContent = 'Приеми';

        acceptButton.addEventListener('click', () => {
            match.status = 'accepted';
            match.opponentId = mockCurrentUser.id;
            match.opponentName = mockCurrentUser.name;

            saveMockMatches();

            renderMatches();
            showMessage('Тестовата покана е приета успешно!');
        });
    }

    item.append(information, acceptButton);

    return item;
}

// Показване на всички отворени покани.
function renderMatches() {
    matchList.replaceChildren();

    const openMatches = mockMatches.filter(match => match.status === 'open');

    if (openMatches.length === 0) {
        showMessage('В момента няма отворени покани.');
        return;
    }

    matchesMessage.hidden = true;

    openMatches.forEach(match => {
        matchList.appendChild(createMatchElement(match));
    });
}

// Създаване на тестова покана.
createForm.addEventListener('submit', event => {
    event.preventDefault();

    matchError.hidden = true;

    const scheduledDate = dateInput.value;
    const scheduledTime = timeInput.value;
    const level = levelInput.value;

    if (!scheduledDate || !scheduledTime || !level) {
        showError('Моля, попълнете всички полета.');
        return;
    }

    if (scheduledDate < getToday()) {
        showError('Моля, изберете бъдеща дата.');
        return;
    }

    const newMatch = {
        id: nextMatchId++,
        creatorName: mockCurrentUser.name,
        creatorId: mockCurrentUser.id,
        opponentName: null,
        opponentId: null,
        scheduledDate,
        scheduledTime,
        level,
        status: 'open'
    };

    mockMatches.unshift(newMatch);
    saveMockMatches();

    createForm.reset();
    dateInput.min = getToday();
    createDialog.close();

    renderMatches();
    showMessage('Тестовата покана е създадена успешно!');
});

// Първоначално показване на мачовете.
renderMatches();