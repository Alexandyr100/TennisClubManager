const LEVELS = ['Начинаещи', 'Средно', 'Напреднали'];

const ROLE_LABELS = {
    player: 'Играч',
    coach: 'Треньор',
    admin: 'Администратор'
};

const MATCH_STATUS_LABELS = {
    open: 'Отворена покана',
    accepted: 'Приет',
    pending_confirmation: 'Чака потвърждение',
    completed: 'Потвърден',
    cancelled: 'Отменен'
};

const SLOT_STATUS_LABELS = {
    available: 'Свободен',
    booked: 'Резервиран',
    cancelled: 'Премахнат'
};

const MAIN_PLACES = 4;
const RESERVE_PLACES = 4;

function el(tag, attrs, ...children) {
    const node = document.createElement(tag);
    if (attrs) {
        Object.entries(attrs).forEach(([key, value]) => {
            if (value === undefined || value === null || value === false) {
                return;
            }
            if (key === 'class') {
                node.className = value;
            } else if (key === 'text') {
                node.textContent = value;
            } else if (key.startsWith('on') && typeof value === 'function') {
                node.addEventListener(key.slice(2), value);
            } else if (value === true) {
                node.setAttribute(key, '');
            } else {
                node.setAttribute(key, value);
            }
        });
    }
    children.flat().forEach(child => {
        if (child === undefined || child === null || child === false) {
            return;
        }
        node.append(child instanceof Node ? child : document.createTextNode(String(child)));
    });
    return node;
}

function pad2(value) {
    return String(value).padStart(2, '0');
}

function toIsoDate(date) {
    return `${date.getFullYear()}-${pad2(date.getMonth() + 1)}-${pad2(date.getDate())}`;
}

function todayIso() {
    return toIsoDate(new Date());
}

function parseIsoDate(value) {
    const [year, month, day] = String(value).slice(0, 10).split('-').map(Number);
    return new Date(year, month - 1, day);
}

function formatDate(value) {
    if (!value) {
        return '';
    }
    return parseIsoDate(value).toLocaleDateString('bg-BG', {
        weekday: 'short',
        day: 'numeric',
        month: 'long'
    });
}

function formatTime(value) {
    return value ? String(value).slice(0, 5) : '';
}

function formatDateTime(date, time) {
    const datePart = formatDate(date);
    const timePart = formatTime(time);
    return timePart ? `${datePart}, ${timePart} ч.` : datePart;
}

function formatInterval(date, start, end) {
    return `${formatDate(date)}, ${formatTime(start)}–${formatTime(end)} ч.`;
}

function formatTimestamp(value) {
    if (!value) {
        return '';
    }
    const parts = String(value).match(/^(\d{4})-(\d{2})-(\d{2})[T ](\d{2}):(\d{2})/);
    if (!parts) {
        return String(value);
    }
    const [, year, month, day, hour, minute] = parts.map(Number);
    const date = new Date(year, month - 1, day, hour, minute);
    return date.toLocaleString('bg-BG', {
        day: 'numeric',
        month: 'long',
        year: 'numeric',
        hour: '2-digit',
        minute: '2-digit'
    });
}

function sortKey(date, time) {
    return `${String(date || '').slice(0, 10)}T${formatTime(time) || '00:00'}`;
}

function isFuture(date, time) {
    const now = new Date();
    const nowKey = `${toIsoDate(now)}T${pad2(now.getHours())}:${pad2(now.getMinutes())}`;
    return sortKey(date, time) >= nowKey;
}

function fullName(person) {
    if (!person) {
        return '';
    }
    return [person.firstName, person.lastName].filter(Boolean).join(' ');
}

function enrollmentLabel(status, queuePosition) {
    if (status === 'main') {
        return 'Потвърден участник';
    }
    if (status === 'reserve') {
        return queuePosition ? `Резерва № ${queuePosition}` : 'Резерва';
    }
    return 'Отписан';
}

function badge(text, variant) {
    return el('span', { class: `badge badge--${variant || 'main'}`, text });
}

function setState(container, message, isError) {
    container.replaceChildren(el('p', {
        class: isError ? 'state state--error' : 'state',
        role: isError ? 'alert' : null,
        text: message
    }));
}

function showToast(message, isError) {
    let holder = document.getElementById('toasts');
    if (!holder) {
        holder = el('div', { id: 'toasts', class: 'toasts', 'aria-live': 'polite' });
        document.body.append(holder);
    }
    const toast = el('p', {
        class: isError ? 'toast toast--error' : 'toast',
        role: isError ? 'alert' : 'status',
        text: message
    });
    holder.append(toast);
    setTimeout(() => toast.remove(), isError ? 7000 : 4500);
}

function showFormError(node, message) {
    node.textContent = message;
    node.hidden = !message;
}

function askConfirm(text, confirmLabel) {
    return new Promise(resolve => {
        const dialog = el('dialog', { class: 'dialog', 'aria-labelledby': 'confirm-title' });
        const done = value => {
            dialog.close();
            dialog.remove();
            resolve(value);
        };
        dialog.append(
            el('div', { class: 'dialog__form' },
                el('h2', { class: 'dialog__title', id: 'confirm-title', text: 'Потвърждение' }),
                el('p', { class: 'dialog__text', text }),
                el('div', { class: 'dialog__actions' },
                    el('button', { class: 'btn btn--outline', type: 'button', text: 'Назад', onclick: () => done(false) }),
                    el('button', { class: 'btn btn--primary', type: 'button', text: confirmLabel || 'Потвърди', onclick: () => done(true) })
                )
            )
        );
        dialog.addEventListener('cancel', event => {
            event.preventDefault();
            done(false);
        });
        document.body.append(dialog);
        dialog.showModal();
    });
}

let dialogCounter = 0;

function buildDialogField(field, idPrefix) {
    const id = `${idPrefix}-${field.name}`;
    let input;
    if (field.type === 'select') {
        input = el('select', { class: 'field__input field__select', id, name: field.name, required: field.required !== false });
        (field.options || []).forEach(option => {
            input.append(el('option', {
                value: option.value,
                text: option.label,
                selected: String(option.value) === String(field.value ?? '')
            }));
        });
    } else {
        input = el('input', {
            class: 'field__input',
            id,
            name: field.name,
            type: field.type || 'text',
            value: field.value ?? '',
            min: field.min,
            maxlength: field.maxlength,
            placeholder: field.placeholder,
            required: field.required !== false,
            autocomplete: 'off'
        });
    }
    return el('div', { class: 'field' },
        el('label', { class: 'field__label', for: id, text: field.label }),
        input,
        field.hint ? el('p', { class: 'field__hint', text: field.hint }) : null
    );
}

function openFormDialog(config) {
    dialogCounter += 1;
    const idPrefix = `dlg${dialogCounter}`;
    const errorNode = el('p', { class: 'form__error', role: 'alert', hidden: true });
    const submit = el('button', { class: 'btn btn--primary', type: 'submit', text: config.submitLabel || 'Запази' });
    const form = el('form', { class: 'dialog__form', novalidate: true },
        el('h2', { class: 'dialog__title', id: `${idPrefix}-title`, text: config.title }),
        config.text ? el('p', { class: 'dialog__text', text: config.text }) : null,
        errorNode,
        config.fields.map(field => buildDialogField(field, idPrefix)),
        el('div', { class: 'dialog__actions' },
            el('button', { class: 'btn btn--outline', type: 'button', text: 'Затвори', onclick: () => close() }),
            submit
        )
    );
    const dialog = el('dialog', { class: 'dialog', 'aria-labelledby': `${idPrefix}-title` }, form);

    function close() {
        dialog.close();
        dialog.remove();
    }

    dialog.addEventListener('cancel', event => {
        event.preventDefault();
        close();
    });

    form.addEventListener('submit', async event => {
        event.preventDefault();
        showFormError(errorNode, '');
        const values = {};
        let missing = false;
        config.fields.forEach(field => {
            const input = form.elements[field.name];
            const value = input.value.trim();
            values[field.name] = value;
            const invalid = field.required !== false && !value;
            input.setAttribute('aria-invalid', String(invalid));
            missing = missing || invalid;
        });
        if (missing) {
            showFormError(errorNode, 'Липсват задължителни данни.');
            return;
        }
        const problem = config.validate ? config.validate(values) : '';
        if (problem) {
            showFormError(errorNode, problem);
            return;
        }
        submit.disabled = true;
        try {
            await config.onSubmit(values);
            close();
        } catch (error) {
            showFormError(errorNode, error.message);
            submit.disabled = false;
        }
    });

    document.body.append(dialog);
    dialog.showModal();
    return dialog;
}

function validateFutureInterval(date, start, end) {
    if (end !== undefined && end <= start) {
        return 'Крайният час трябва да е след началния.';
    }
    if (!isFuture(date, start)) {
        return 'Изберете бъдеща дата и час.';
    }
    return '';
}

async function runAction(button, action, successMessage) {
    if (button) {
        button.disabled = true;
    }
    try {
        const result = await action();
        if (successMessage) {
            showToast(successMessage);
        }
        return result;
    } catch (error) {
        showToast(error.message, true);
        return undefined;
    } finally {
        if (button && button.isConnected) {
            button.disabled = false;
        }
    }
}

function fillLevelSelect(select, selected) {
    select.replaceChildren(el('option', { value: '', text: 'Изберете ниво' }));
    LEVELS.forEach(level => {
        select.append(el('option', { value: level, text: level, selected: level === selected }));
    });
    if (selected && !LEVELS.includes(selected)) {
        select.append(el('option', { value: selected, text: selected, selected: true }));
    }
}

const GROUP_TRAINING_DAYS = 28;

function nextDates(days) {
    const today = new Date();
    return Array.from({ length: days }, (_, index) =>
        toIsoDate(new Date(today.getFullYear(), today.getMonth(), today.getDate() + index)));
}

async function fetchUpcomingGroupTrainings() {
    const lists = await Promise.all(nextDates(GROUP_TRAINING_DAYS)
        .map(date => apiRequest(`/api/group-trainings?date=${date}`)));
    return lists
        .flat()
        .filter(training => training && (!training.status || training.status === 'scheduled'))
        .filter(training => isFuture(training.scheduledDate, training.startTime))
        .sort((a, b) => sortKey(a.scheduledDate, a.startTime).localeCompare(sortKey(b.scheduledDate, b.startTime)));
}

async function loadParticipants(trainingId) {
    const data = await apiRequest(`/api/group-trainings/${trainingId}/participants`);
    return {
        main: data && Array.isArray(data.mainPlayers) ? data.mainPlayers : [],
        reserves: data && Array.isArray(data.reserves) ? data.reserves : []
    };
}

function profileMatchOpponent(match, user) {
    const me = fullName(user);
    if (match.creator && match.creator !== me) {
        return match.creator;
    }
    return match.opponent || '';
}

function upcomingParticipations(user) {
    const items = [];
    (user.upcomingGroupTrainings || []).forEach(training => {
        items.push({
            kind: 'group',
            id: training.trainingId,
            date: training.scheduledDate,
            start: training.startTime,
            end: training.endTime,
            title: `Групова тренировка · ${training.level}`,
            sub: training.coach ? `Треньор: ${training.coach}` : '',
            badgeText: enrollmentLabel(training.enrollmentStatus, training.queuePosition),
            badgeVariant: training.enrollmentStatus === 'main' ? 'main' : 'reserve'
        });
    });
    (user.upcomingIndividualTrainings || []).forEach(training => {
        items.push({
            kind: 'individual',
            id: training.slotId,
            date: training.scheduledDate,
            start: training.startTime,
            end: training.endTime,
            title: 'Индивидуален час',
            sub: training.coach ? `Треньор: ${training.coach}` : '',
            badgeText: SLOT_STATUS_LABELS.booked,
            badgeVariant: 'main'
        });
    });
    (user.upcomingMatches || []).forEach(match => {
        const opponent = profileMatchOpponent(match, user);
        items.push({
            kind: 'match',
            id: match.id,
            date: match.scheduledDate,
            start: match.scheduledTime,
            end: null,
            title: match.status === 'open' || !opponent ? 'Покана за мач · чака противник' : `Мач срещу ${opponent}`,
            sub: match.level ? `Ниво: ${match.level}` : '',
            badgeText: MATCH_STATUS_LABELS[match.status] || '',
            badgeVariant: match.status === 'open' ? 'muted' : 'main'
        });
    });
    return items.sort((a, b) => sortKey(a.date, a.start).localeCompare(sortKey(b.date, b.start)));
}

function participationWhen(item) {
    return item.end ? formatInterval(item.date, item.start, item.end) : formatDateTime(item.date, item.start);
}

function participationRow(item, actions) {
    return el('li', { class: 'rows__item' },
        el('span', { class: 'rows__when', text: participationWhen(item) }),
        el('span', { class: 'rows__what' },
            item.title,
            item.sub ? el('span', { class: 'rows__sub', text: item.sub }) : null
        ),
        item.badgeText ? badge(item.badgeText, item.badgeVariant) : null,
        actions && actions.length ? el('div', { class: 'rows__actions' }, actions) : null
    );
}

function trainingCoachName(training, names) {
    if (training.coachName) {
        return training.coachName;
    }
    if (names && names.get(training.coachId)) {
        return names.get(training.coachId);
    }
    return 'треньор от клуба';
}
