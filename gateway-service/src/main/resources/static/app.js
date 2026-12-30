import { account, call } from './api.js';

const CAPTURES = 'capture-service/captures';
const ENGAGEMENTS = 'task-service/engagements';
const TIME_ZONE = Intl.DateTimeFormat().resolvedOptions().timeZone;
const DATE = new Intl.DateTimeFormat('en-GB', { dateStyle: 'full', timeStyle: 'short' });
const PRIORITIES = { HIGH: 'High', MEDIUM: 'Medium', LOW: 'Low' };

const element = id => document.getElementById(id);
const copy = id => element(id).content.firstElementChild.cloneNode(true);

element('sign-in').onclick = () => account.login();
element('sign-up').onclick = () => account.login({ prompt: 'create' });
element('sign-out').onclick = () => account.logout({ redirectUri: location.origin });
element('paste').onsubmit = event => {
  event.preventDefault();
  const form = event.target;
  run(form, submitMessage(form));
};

start();

async function start() {
  let signedIn;
  try {
    signedIn = await account.init({ onLoad: 'check-sso', checkLoginIframe: false });
  } catch {
    notify('The sign in page cannot be reached. Reload in a moment.', true);
    return;
  }
  element('welcome').hidden = signedIn;
  element('workspace').hidden = !signedIn;
  element('sign-out').hidden = !signedIn;
  if (signedIn) {
    element('user').textContent = account.tokenParsed.name ?? account.tokenParsed.email;
    element('user').hidden = false;
    await run(element('workspace'), async () => {});
  }
}

function submitMessage(form) {
  return async () => {
    const capture = await call('POST', CAPTURES, {
      text: form.text.value,
      source: form.source.value,
      timeZone: TIME_ZONE,
    });
    form.text.value = '';
    if (capture.status === 'ANALYZED' && capture.suggestions.length === 0) {
      return 'No task found in this message.';
    }
  };
}

/** Blocks the buttons during an action, then shows its result and the new state. */
async function run(container, action) {
  const buttons = container.querySelectorAll('button');
  buttons.forEach(button => { button.disabled = true; });
  notify();
  try {
    const message = await action();
    await refresh();
    notify(message);
  } catch (error) {
    notify(error.message, true);
  } finally {
    buttons.forEach(button => { button.disabled = false; });
  }
}

function notify(message, isError = false) {
  const notice = element('notice');
  notice.hidden = !message;
  notice.textContent = message ?? '';
  notice.classList.toggle('error', isError);
}

async function refresh() {
  const [captures, open, done, messages, tasks] = await Promise.all([
    call('GET', `${CAPTURES}?size=50`),
    call('GET', `${ENGAGEMENTS}?status=OPEN&size=100`),
    call('GET', `${ENGAGEMENTS}?status=DONE&size=100`),
    call('GET', `capture-service/statistics?timeZone=${encodeURIComponent(TIME_ZONE)}`),
    call('GET', 'task-service/statistics'),
  ]);
  showCaptures(captures.items, open.items);
  showEngagements('open', open.items);
  showEngagements('done', done.items);
  element('open-empty').hidden = open.total > 0;
  element('done-section').hidden = done.total === 0;
  showFigures(messages, tasks);
}

function showCaptures(captures, engagements) {
  const undecided = captures.filter(capture => capture.status !== 'ANALYZED'
    || capture.suggestions.some(suggestion => suggestion.status === 'PENDING'));
  element('decide').hidden = undecided.length === 0;
  element('captures').replaceChildren(...undecided.map(capture => captureCard(capture, engagements)));
}

function captureCard(capture, engagements) {
  const card = copy('capture-template');
  const uri = `${CAPTURES}/${capture.id}`;
  const warning = card.querySelector('[data-part=warning]');
  card.querySelector('blockquote').textContent = capture.text;

  if (capture.status !== 'ANALYZED') {
    warning.textContent = 'This message could not be analyzed. It is saved, you can try again.';
    warning.hidden = false;
    card.querySelector('[data-part=failed]').hidden = false;
    card.querySelector('[data-action=retry]').onclick = () => run(card, async () => {
      const { status } = await call('POST', `${uri}/analysis`);
      return status === 'FAILED' ? 'The analysis failed again. Try later.' : undefined;
    });
    card.querySelector('[data-action=delete]').onclick = () => run(card, () => call('DELETE', uri).then(() => {}));
    return card;
  }

  if (!capture.duplicatesChecked) {
    warning.textContent = 'Duplicates could not be checked.';
    warning.hidden = false;
  }
  card.querySelector('[data-part=suggestions]').append(...capture.suggestions
    .filter(suggestion => suggestion.status === 'PENDING')
    .map(suggestion => suggestionForm(uri, suggestion, engagements)));
  return card;
}

function suggestionForm(captureUri, suggestion, engagements) {
  const form = copy('suggestion-template');
  const uri = `${captureUri}/suggestions/${suggestion.id}`;
  const suggestedDate = toInput(suggestion.dueAt);
  form.title.value = suggestion.title;
  form.dueAt.value = suggestedDate;
  form.priority.value = suggestion.priority;

  if (suggestion.duplicateOf) {
    const existing = engagements.find(engagement => engagement.id === suggestion.duplicateOf);
    const duplicate = form.querySelector('.duplicate');
    duplicate.textContent = existing ? `Possible duplicate of “${existing.title}”` : 'Possible duplicate';
    duplicate.hidden = false;
  }

  form.onsubmit = event => {
    event.preventDefault();
    run(form, async () => {
      await call('POST', `${uri}/accept`, {
        title: form.title.value,
        // The field has no seconds: an unchanged date is sent back as it was, to not count as a correction.
        dueAt: form.dueAt.value === suggestedDate ? suggestion.dueAt : new Date(form.dueAt.value).toISOString(),
        priority: form.priority.value,
      });
    });
  };
  form.querySelector('[data-action=reject]').onclick = () =>
    run(form, async () => { await call('POST', `${uri}/reject`); });
  return form;
}

function showEngagements(status, engagements) {
  element(status).replaceChildren(...engagements.map(engagement => {
    const item = copy('engagement-template');
    const time = item.querySelector('time');
    const priority = item.querySelector('.priority');
    const button = item.querySelector('button');
    const isOpen = status === 'open';
    const isOverdue = isOpen && new Date(engagement.dueAt) < new Date();
    item.querySelector('[data-part=title]').textContent = engagement.title;
    time.dateTime = engagement.dueAt;
    time.textContent = (isOverdue ? 'Overdue: ' : '') + DATE.format(new Date(engagement.dueAt));
    time.classList.toggle('overdue', isOverdue);
    priority.textContent = PRIORITIES[engagement.priority];
    priority.classList.toggle('high', engagement.priority === 'HIGH');
    button.textContent = isOpen ? 'Done' : 'Reopen';
    button.setAttribute('aria-label', `${button.textContent}: ${engagement.title}`);
    button.onclick = () => run(item, async () => {
      await call('POST', `${ENGAGEMENTS}/${engagement.id}/${isOpen ? 'complete' : 'reopen'}`);
    });
    return item;
  }));
}

function showFigures(messages, tasks) {
  element('messages').textContent = messages.messagesThisWeek;
  element('messages-detail').textContent = `${messages.messagesLastWeek} last week`;
  showShare('accuracy', messages.acceptedUnchanged, messages.decided, 'suggestions accepted as they were');
  showShare('punctuality', tasks.onTime, tasks.due, 'tasks completed or due');
}

function showShare(id, part, total, unit) {
  element(id).textContent = total === 0 ? '–' : `${Math.round(100 * part / total)}%`;
  element(`${id}-detail`).textContent = total === 0 ? 'No data yet' : `${part} of ${total} ${unit}`;
}

/** Converts an instant to the local date and time expected by the field. */
function toInput(instant) {
  if (!instant) {
    return '';
  }
  const date = new Date(instant);
  return new Date(date - date.getTimezoneOffset() * 60_000).toISOString().slice(0, 16);
}
