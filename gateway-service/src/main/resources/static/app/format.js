export const PRIORITIES = { HIGH: 'High', MEDIUM: 'Medium', LOW: 'Low' };

const dateTime = new Intl.DateTimeFormat('en-GB', {
    weekday: 'short', day: 'numeric', month: 'short', year: 'numeric', hour: '2-digit', minute: '2-digit'
});

export const formatDateTime = instant => dateTime.format(new Date(instant));

/** Value of a datetime-local field, which has no time zone: it shows the local time of the user. */
export function toLocalInput(instant) {
    if (!instant) {
        return '';
    }
    const date = new Date(instant);
    return new Date(date.getTime() - date.getTimezoneOffset() * 60_000).toISOString().slice(0, 16);
}

export const fromLocalInput = value => new Date(value).toISOString();
