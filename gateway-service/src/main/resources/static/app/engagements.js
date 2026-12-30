import { taskService } from './api.js';
import { byId, element, run } from './dom.js';
import { formatDateTime, PRIORITIES } from './format.js';

const PAGE_SIZE = 20;

const list = byId('engagements');
const more = byId('more-engagements');
const filters = [...byId('filter').children];
let onChange;
let status = 'OPEN';
let size = PAGE_SIZE;
let latest = 0;

export async function showEngagements(changed) {
    onChange = changed;
    filters.forEach(button => button.addEventListener('click', () => {
        filters.forEach(other => other.setAttribute('aria-pressed', other === button));
        status = button.value;
        size = PAGE_SIZE;
        run(button, refreshEngagements);
    }));
    more.addEventListener('click', () => {
        size += PAGE_SIZE;
        run(more, refreshEngagements);
    });
    await refreshEngagements();
}

export async function refreshEngagements() {
    const request = ++latest;
    const pages = await Promise.all(Array.from({ length: size / PAGE_SIZE }, (_, page) =>
        taskService.get(`/engagements?status=${status}&page=${page}&size=${PAGE_SIZE}`)));
    if (request !== latest) {
        return;
    }
    const items = pages.flatMap(page => page.items);
    list.replaceChildren(...items.map(row));
    if (items.length === 0) {
        list.append(element('li', { className: 'empty' },
            status === 'OPEN' ? 'Nothing to do for now.' : 'The tasks you complete appear here.'));
    }
    more.hidden = size >= pages[0].total;
}

function row(engagement) {
    const done = engagement.status === 'DONE';
    const late = new Date(done ? engagement.completedAt : Date.now()) > new Date(engagement.dueAt);
    const checkbox = element('input', { type: 'checkbox', checked: done });
    const remove = element('button', { className: 'quiet', 'aria-label': `Delete ${engagement.title}` }, 'Delete');

    checkbox.addEventListener('change', async () => {
        const action = done ? 'reopen' : 'complete';
        await run(checkbox, () => taskService.post(`/engagements/${engagement.id}/${action}`).then(onChange));
        checkbox.checked = done;
    });
    remove.addEventListener('click', () => {
        if (confirm(`Delete “${engagement.title}”?`)) {
            run(remove, () => taskService.remove(`/engagements/${engagement.id}`).then(onChange));
        }
    });

    return element('li', { className: late ? 'late' : '' },
        element('label', {}, checkbox,
            element('span', {},
                element('strong', {}, engagement.title),
                element('small', {}, `${formatDateTime(engagement.dueAt)} · ${PRIORITIES[engagement.priority]} priority`,
                    late ? element('span', { className: 'badge' }, done ? 'Done late' : 'Overdue') : null))),
        remove);
}
