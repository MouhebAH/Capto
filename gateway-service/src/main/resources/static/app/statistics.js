import { captureService, taskService, timeZone } from './api.js';
import { byId, element } from './dom.js';

const day = new Intl.DateTimeFormat('en-GB', { day: 'numeric', month: 'short', timeZone: 'UTC' });

export async function refreshStatistics() {
    const [captures, engagements] = await Promise.all([
        captureService.get(`/statistics?timeZone=${encodeURIComponent(timeZone)}`),
        taskService.get('/statistics')
    ]);
    const { decided, acceptedUnchanged } = captures.suggestions;
    byId('statistics').replaceChildren(
        weekly(captures.weeks),
        share('Suggestions right the first time', acceptedUnchanged, decided,
            'accepted without correction', 'No suggestion accepted or ignored yet'),
        share('Deadlines met', engagements.onTime, engagements.settled,
            'done before the deadline', 'No task completed or overdue yet'));
}

function figure(label, value, detail, ...more) {
    return element('div', { className: 'figure' },
        element('h3', {}, label), element('p', { className: 'value' }, value), element('small', {}, detail), ...more);
}

/** A share of nothing is not 0%, so it is not shown as a number. */
function share(label, part, total, meaning, nothing) {
    return total === 0
        ? figure(label, '–', nothing)
        : figure(label, `${Math.round(100 * part / total)}%`, `${part} of ${total} ${meaning}`);
}

function weekly(weeks) {
    if (weeks.every(week => week.captures === 0)) {
        return figure('Messages this week', '–', 'No message in the last 8 weeks');
    }
    const highest = Math.max(...weeks.map(week => week.captures));
    const bars = weeks.map(week => {
        const text = `Week of ${day.format(new Date(week.start))}: ${week.captures}`;
        const bar = element('span', { className: 'bar' });
        bar.style.height = `${100 * week.captures / highest}%`;
        return element('li', { tabIndex: 0, 'aria-label': text, 'data-tooltip': text }, bar);
    });
    return figure('Messages this week', String(weeks.at(-1).captures), 'Last 8 weeks',
        element('ol', { className: 'bars', 'aria-label': 'Messages per week' }, ...bars));
}
