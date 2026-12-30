import { showCaptures } from './captures.js';
import { byId, notify } from './dom.js';
import { refreshEngagements, showEngagements } from './engagements.js';
import { signIn, signOut, signUp, start, user } from './session.js';
import { refreshStatistics } from './statistics.js';

const tellFailure = error => notify(error.message, true);

function refresh() {
    refreshEngagements().catch(tellFailure);
    refreshStatistics().catch(tellFailure);
}

async function main() {
    let signedIn;
    try {
        signedIn = await start();
    } catch {
        notify('Signing in is not possible at the moment. Reload the page in a few minutes.', true);
        return;
    }
    if (!signedIn) {
        byId('sign-in').addEventListener('click', signIn);
        byId('sign-up').addEventListener('click', signUp);
        byId('welcome').hidden = false;
        return;
    }

    const { name, accountUrl } = user();
    byId('profile').textContent = name;
    byId('profile').href = accountUrl;
    byId('sign-out').addEventListener('click', signOut);
    byId('account').hidden = false;
    byId('app').hidden = false;

    // Each part loads on its own, so the page stays usable when one service is down.
    showCaptures(refresh).catch(tellFailure);
    showEngagements(refresh).catch(tellFailure);
    refreshStatistics().catch(tellFailure);
}

main();
