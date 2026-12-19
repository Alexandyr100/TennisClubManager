const API_BASE_URL = '';

const API_DEFAULT_MESSAGES = {
    400: 'Липсват задължителни данни или са въведени неправилно.',
    401: 'Моля, влезте в профила си.',
    403: 'Нямате права за това действие.',
    404: 'Записът не е намерен.',
    409: 'Действието не може да бъде изпълнено в момента.'
};

const API_SERVER_ERROR = 'Възникна проблем при обработката на заявката. Опитайте отново по-късно.';
const API_NETWORK_ERROR = 'Няма връзка със сървъра. Проверете интернет връзката и опитайте отново.';

const API_KNOWN_MESSAGES = {
    'Invalid email or password': 'Грешен имейл или парола.',
    'Email is already in use': 'Този имейл вече е регистриран.',
    'Club not found': 'Избраният клуб не съществува.',
    'User does not belong to your club': 'Нямате права за това действие.',
    'Authentication required': 'Моля, влезте в профила си.',
    'Access denied': 'Нямате права за това действие.',
    'Insufficient permissions': 'Нямате права за това действие.',
    'Administrator role required': 'Нямате права за това действие.',
    'Player role required': 'Само играчи могат да извършат това действие.',
    'Validation failed': 'Липсват задължителни данни или са въведени неправилно.',
    'Training is full': 'Няма свободни места.',
    'Player is already enrolled': 'Вече сте записани за тази тренировка.',
    'Player already has an overlapping group training': 'Имате друга тренировка в същия час.',
    'Player already has an overlapping individual training': 'Имате друга тренировка в същия час.',
    'Enrolled player has an overlapping group training': 'Записан играч има друга тренировка в същия час.',
    'Enrolled player has an overlapping individual training': 'Записан играч има друга тренировка в същия час.',
    'Coach already has an overlapping group training': 'Треньорът има друг ангажимент в същия час.',
    'Coach already has an overlapping individual training slot': 'Треньорът има друг ангажимент в същия час.',
    'Coach has an overlapping group training': 'Треньорът има друг ангажимент в същия час.',
    'Coach has an overlapping individual training slot': 'Треньорът има друг ангажимент в същия час.',
    'Training slot is not available': 'Часът вече е зает.',
    'Training slot has an active booking': 'Часът има активна резервация.',
    'Only available training slots can be edited': 'Може да се променя само свободен час.',
    'Only available training slots can be cancelled': 'Може да се премахне само свободен час.',
    'Training slot has already started': 'Часът вече е започнал.',
    'Training slot is not booked': 'Часът не е резервиран.',
    'Training slot not found': 'Часът не е намерен.',
    'Active booking not found for this user': 'Нямате активна резервация за този час.',
    'Training has already started': 'Тренировката вече е започнала.',
    'Training must be in the future': 'Изберете бъдеща дата и час.',
    'Training slot must be in the future': 'Изберете бъдеща дата и час.',
    'You must accept the privacy policy': 'Необходимо е съгласие с политиката за защита на личните данни.',
    'Privacy policy consent is mandatory': 'Необходимо е съгласие с политиката за защита на личните данни.',
    'Invalid email format': 'Въведете валиден имейл адрес.',
    'First name is mandatory': 'Името е задължително.',
    'Last name is mandatory': 'Фамилията е задължителна.',
    'Email is mandatory': 'Имейлът е задължителен.',
    'Password is mandatory': 'Паролата е задължителна.',
    'Tennis club ID is mandatory': 'Изберете клуб.',
    'Role is mandatory': 'Изберете роля.',
    'The request conflicts with existing data': 'Действието противоречи на вече съществуващи данни.',
    'End time must be after start time': 'Крайният час трябва да е след началния.',
    'Training is cancelled': 'Тренировката е отменена.',
    'Training is already cancelled': 'Тренировката вече е отменена.',
    'Cancelled training cannot be edited': 'Отменена тренировка не може да се променя.',
    'Training not found': 'Тренировката не е намерена.',
    'Active enrollment not found': 'Нямате активно записване за тази тренировка.',
    'Enrollment is already cancelled': 'Вече сте се отписали от тази тренировка.',
    'Training level cannot be blank': 'Нивото е задължително.',
    'Cannot cancel a training that has already started': 'Започнала тренировка не може да бъде отменена.',
    'Cannot cancel enrollment for a training that has already started': 'Не можете да се отпишете от започнала тренировка.',
    'Coach not found in this club': 'Треньорът не е намерен в този клуб.',
    'Training coach not found in this club': 'Треньорът не е намерен в този клуб.',
    'Selected user is not a coach': 'Избраният потребител не е треньор.',
    'End date must not be before start date': 'Крайната дата не може да е преди началната.',
    'Authentication is required': 'Моля, влезте в профила си.',
    'Invalid or expired user session': 'Сесията е изтекла. Моля, влезте отново.',
    'Only a user with the player role can perform this action': 'Само играчи могат да извършат това действие.',
    'Player not found in this club': 'Играчът не е намерен в този клуб.',
    'Player not found in the club': 'Играчът не е намерен в този клуб.',
    'Match not found in this club': 'Мачът не е намерен.',
    'Missing data for creating a match': 'Липсват данни за създаване на мач.',
    'Match date and time are required': 'Датата и часът на мача са задължителни.',
    'Match level is required': 'Нивото на мача е задължително.',
    'This match is already accepted or not open for joining': 'Този мач вече е приет или не е отворен за записване.',
    'You cannot accept your own match invitation': 'Не можете да приемете собствената си покана за мач.',
    'Missing new date and time': 'Липсват новата дата и час.',
    'Only the match creator can change the date and time': 'Само създателят на мача може да променя датата и часа.',
    'Date and time can only be updated for matches with status open or accepted': 'Датата и часът могат да се променят само за отворена покана или приет мач.',
    'Missing match result data': 'Липсват данни за резултата от мача.',
    'Winner and score are required': 'Победителят и резултатът са задължителни.',
    'Only a match participant can submit the result': 'Само участник в мача може да въведе резултат.',
    'A result can only be submitted for an accepted match': 'Резултат може да се въведе само за приет мач.',
    'The winner must be one of the two match participants': 'Победителят трябва да е един от двамата участници в мача.',
    'Only a club administrator can confirm results': 'Само администратор на клуба може да потвърждава резултати.',
    'The match is not pending confirmation or the result has already been confirmed': 'Мачът не чака потвърждение или резултатът вече е потвърден.',
    'Missing opponent or winner for confirmation': 'Липсва противник или победител за потвърждение.',
    'Only a match participant or an administrator can cancel it': 'Само участник в мача или администратор може да го отмени.',
    'A completed or already cancelled match cannot be cancelled': 'Завършен или вече отменен мач не може да бъде отменен.'
};

class ApiError extends Error {
    constructor(status, message) {
        super(message);
        this.name = 'ApiError';
        this.status = status;
    }
}

function apiIsBulgarian(text) {
    return typeof text === 'string' && /[Ѐ-ӿ]/.test(text);
}

function apiTranslate(text) {
    const trimmed = String(text || '').trim();
    if (apiIsBulgarian(trimmed)) {
        return trimmed;
    }
    return API_KNOWN_MESSAGES[trimmed.replace(/\.$/, '')] || '';
}

function apiErrorMessage(status, data, overrides) {
    if (status >= 500) {
        return API_SERVER_ERROR;
    }

    const isObject = data && typeof data === 'object';
    if (isObject && data.errors && typeof data.errors === 'object') {
        const fieldMessage = Object.values(data.errors).map(apiTranslate).find(Boolean);
        if (fieldMessage) {
            return fieldMessage;
        }
    }

    const serverText = isObject ? (data.message || data.error || '') : '';
    const translated = apiTranslate(serverText);
    if (translated) {
        return translated;
    }

    if (overrides && overrides[status]) {
        return overrides[status];
    }

    return API_DEFAULT_MESSAGES[status] || API_SERVER_ERROR;
}

async function apiRequest(endpoint, options = {}) {
    const { method = 'GET', body, errors } = options;
    const init = {
        method,
        credentials: 'include',
        headers: { Accept: 'application/json' }
    };

    if (body !== undefined) {
        init.headers['Content-Type'] = 'application/json';
        init.body = JSON.stringify(body);
    }

    let response;
    try {
        response = await fetch(`${API_BASE_URL}${endpoint}`, init);
    } catch (networkError) {
        throw new ApiError(0, API_NETWORK_ERROR);
    }

    const text = await response.text();
    let data = null;
    if (text) {
        try {
            data = JSON.parse(text);
        } catch (parseError) {
            data = null;
        }
    }

    if (!response.ok) {
        throw new ApiError(response.status, apiErrorMessage(response.status, data, errors));
    }

    return data;
}
