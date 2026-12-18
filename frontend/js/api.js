
const API_BASE_URL = 'http://localhost:8080';

const ERROR_MESSAGES = {
    400: 'Невалидна заявка. Проверете въведените данни.',
    401: 'Трябва да влезете в профила си.',
    403: 'Нямате права за извършване на това действие.',
    404: 'Търсената информация не е намерена.',
    405: 'Това действие не е позволено.',
    409: 'Възникна конфликт. Възможно е информацията вече да е променена.',
    422: 'Въведените данни не могат да бъдат обработени.',
    429: 'Твърде много заявки. Опитайте отново след малко.',
    500: 'Възникна вътрешна грешка. Опитайте отново по-късно.',
    502: 'Сървърът временно не отговаря.',
    503: 'Услугата временно не е достъпна.'
};

async function apiRequest(endpoint, options = {}) {
    let response;

    try {
        response = await fetch(`${API_BASE_URL}${endpoint}`, {
            ...options,
            credentials: 'include',
            headers: {
                'Content-Type': 'application/json',
                ...options.headers
            }
        });
    } catch (error) {
        const networkError = new Error(
            'Не може да се осъществи връзка със сървъра. Проверете връзката си и опитайте отново.'
        );

        networkError.status = 0;
        throw networkError;
    }

    const data = await response.json().catch(() => null);

    if (!response.ok) {
        const error = new Error(
            ERROR_MESSAGES[response.status] ||
            'Възникна неочаквана грешка. Опитайте отново.'
        );

        error.status = response.status;
        throw error;
    }

    return data;
}
