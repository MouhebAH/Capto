import { captureService, taskService, timeZone } from './api.js';
import { byId, element, notify, run } from './dom.js';
import { formatDateTime, fromLocalInput, PRIORITIES, toLocalInput } from './format.js';

const PAGE_SIZE = 5;

const list = byId('captures');
const more = byId('more-captures');
let onChange;
let page;

export async function showCaptures(changed) {
    onChange = changed;
    byId('paste').addEventListener('submit', event => {
        event.preventDefault();
        run(byId('analyze'), submit);
    });
    more.addEventListener('click', () => run(more, () => load(page + 1)));
    await load(0);
}

async function load(number) {
    const result = await captureService.get(`/captures?page=${number}&size=${PAGE_SIZE}`);
    page = number;
    if (page === 0) {
        list.replaceChildren();
    }
    // A message pasted since the last page moved the others: those already shown are skipped.
    list.append(...result.items.filter(capture => !byId(capture.id)).map(card));
    more.hidden = (page + 1) * PAGE_SIZE >= result.total;
    showWhetherEmpty();
}

function showWhetherEmpty() {
    if (list.childElementCount === 0) {
        list.append(element('p', { className: 'empty' }, 'The messages you paste appear here, with their tasks.'));
    }
}

async function submit() {
    const button = byId('analyze');
    button.textContent = 'Reading your message…';
    try {
        const capture = await captureService.post('/captures',
            { text: byId('text').value, source: byId('source').value, timeZone });
        byId('text').value = '';
        list.querySelector('.empty')?.remove();
        const added = card(capture);
        list.prepend(added);
        added.scrollIntoView({ behavior: 'smooth', block: 'nearest' });
        onChange();
    } finally {
        button.textContent = 'Find my tasks';
    }
}

function card(capture) {
    const remove = element('button', { className: 'quiet' }, 'Delete');
    const node = element('article', { id: capture.id, className: 'panel capture' },
        element('div', { className: 'heading' },
            element('time', { dateTime: capture.createdAt }, formatDateTime(capture.createdAt)), remove),
        element('blockquote', {}, capture.text),
        ...content(capture));
    remove.addEventListener('click', () => {
        if (confirm('Delete this message? The tasks already added are kept.')) {
            run(remove, async () => {
                await captureService.remove(`/captures/${capture.id}`);
                node.remove();
                showWhetherEmpty();
                onChange();
            });
        }
    });
    return node;
}

function content(capture) {
    if (capture.status !== 'ANALYZED') {
        return [retry(capture)];
    }
    if (capture.suggestions.length === 0) {
        return [element('p', { className: 'hint' }, 'Nothing to do in this message.')];
    }
    return [
        capture.duplicatesChecked ? null : element('p', { className: 'hint' },
            'Your tasks could not be read, so duplicates were not checked.'),
        element('ul', { className: 'suggestions' }, ...capture.suggestions.map(item => suggestion(capture, item)))
    ].filter(Boolean);
}

function retry(capture) {
    const button = element('button', { className: 'secondary' }, 'Try again');
    button.addEventListener('click', () => run(button, async () => {
        const updated = await captureService.post(`/captures/${capture.id}/analysis`);
        byId(capture.id).replaceWith(card(updated));
        if (updated.status === 'FAILED') {
            notify('The message still could not be read. Try again in a few minutes.', true);
        }
    }));
    return element('div', { className: 'failure' },
        element('p', {}, 'Your message is saved, but it could not be read.'), button);
}

function suggestion(capture, item) {
    if (item.status !== 'PENDING') {
        const accepted = item.status === 'ACCEPTED';
        return element('li', { className: `decided ${accepted ? 'accepted' : 'rejected'}` },
            element('span', {}, item.title), element('span', { className: 'badge' }, accepted ? 'Added' : 'Ignored'));
    }
    const node = element('li', {}, item.duplicateOf ? duplicate(item.duplicateOf) : null);
    // Only this suggestion is replaced, to keep what the user is typing in the others.
    node.append(decision(capture, item, decided => node.replaceWith(suggestion(capture, decided))));
    return node;
}

function duplicate(engagementId) {
    const text = element('p', { className: 'warning' }, 'You may already have this task.');
    taskService.get(`/engagements/${engagementId}`)
        .then(engagement => text.textContent = `You may already have this task: “${engagement.title}”.`)
        .catch(() => { /* The task was deleted since, the general text is enough. */ });
    return text;
}

function decision(capture, item, onDecided) {
    const title = element('input', { value: item.title, maxLength: 200, required: true });
    const dueAt = element('input', { type: 'datetime-local', value: toLocalInput(item.dueAt), required: true });
    const priority = element('select', {}, ...Object.entries(PRIORITIES).map(([value, label]) =>
        element('option', { value, selected: value === item.priority }, label)));
    const accept = element('button', {}, 'Add to my tasks');
    const reject = element('button', { type: 'button', className: 'secondary' }, 'Ignore');
    const form = element('form', { className: 'suggestion' },
        element('label', { className: 'wide' }, 'Task', title),
        element('label', {}, 'Deadline', dueAt),
        element('label', {}, 'Priority', priority),
        item.dueAt ? null : element('p', { className: 'hint wide' }, 'The message gives no deadline. Choose one.'),
        element('div', { className: 'actions wide' }, accept, reject));

    const decide = (control, action, body) => run(control, async () => {
        const updated = await captureService.post(
            `/captures/${capture.id}/suggestions/${item.id}/${action}`, body);
        onDecided(updated.suggestions.find(other => other.id === item.id));
        onChange();
    });
    form.addEventListener('submit', event => {
        event.preventDefault();
        // An untouched deadline is sent as it was suggested, otherwise it would count as a correction.
        const untouched = dueAt.value === toLocalInput(item.dueAt);
        decide(accept, 'accept', {
            title: title.value,
            dueAt: untouched ? item.dueAt : fromLocalInput(dueAt.value),
            priority: priority.value
        });
    });
    reject.addEventListener('click', () => decide(reject, 'reject'));
    return form;
}
