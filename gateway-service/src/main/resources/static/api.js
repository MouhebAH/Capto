import Keycloak from './webjars/keycloak-js/lib/keycloak.js';

const { issuer } = await (await fetch('settings')).json();

export const account = new Keycloak({ oidcProvider: issuer, clientId: 'capto-web' });

/** Calls a service through the gateway with a fresh token, and explains the errors it returns. */
export async function call(method, path, body) {
  try {
    await account.updateToken(30);
  } catch {
    await account.login();
  }

  let response;
  try {
    response = await fetch(`api/${path}`, {
      method,
      headers: {
        Authorization: `Bearer ${account.token}`,
        ...(body && { 'Content-Type': 'application/json' }),
      },
      body: body && JSON.stringify(body),
    });
  } catch {
    throw new Error('Capto cannot be reached. Check your connection and try again.');
  }

  const isJson = response.headers.get('Content-Type')?.includes('json');
  const content = isJson ? await response.json() : null;
  if (!response.ok) {
    throw new Error(content?.detail ?? 'Something went wrong. Try again in a moment.');
  }
  return content;
}
