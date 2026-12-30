import Keycloak from '/webjars/keycloak-js/lib/keycloak.js';

const MIN_VALIDITY_SECONDS = 30;

let keycloak;

/** The tokens stay in memory. After a reload, Keycloak recognizes the user with its own cookie. */
export async function start() {
    const { keycloakUrl, realm, clientId } = await (await fetch('/web-configuration')).json();
    keycloak = new Keycloak({ url: keycloakUrl, realm, clientId });
    return keycloak.init({ onLoad: 'check-sso', pkceMethod: 'S256', checkLoginIframe: false });
}

export const signIn = () => keycloak.login();
export const signUp = () => keycloak.register();
export const signOut = () => keycloak.logout({ redirectUri: location.origin + '/' });

export function user() {
    const { name, email } = keycloak.tokenParsed;
    return { name: name || email, accountUrl: keycloak.createAccountUrl() };
}

/** A token lasts a few minutes: it is renewed when needed, or the user signs in again. */
export async function token() {
    try {
        await keycloak.updateToken(MIN_VALIDITY_SECONDS);
    } catch {
        await signIn();
    }
    return keycloak.token;
}
