import { token } from './session.js';

export const timeZone = Intl.DateTimeFormat().resolvedOptions().timeZone;

export class ApiError extends Error {
    constructor(message, status) {
        super(message);
        this.status = status;
    }
}

async function call(service, method, path, body) {
    const headers = { Authorization: `Bearer ${await token()}` };
    if (body) {
        headers['Content-Type'] = 'application/json';
    }
    let response;
    try {
        response = await fetch(`/api/${service}${path}`, { method, headers, body: body && JSON.stringify(body) });
    } catch {
        throw new ApiError('Capto cannot be reached. Check your connection and try again.');
    }
    if (!response.ok) {
        const problem = await response.json().catch(() => ({}));
        throw new ApiError(problem.detail ?? 'Something went wrong, try again.', response.status);
    }
    return response.status === 204 ? null : response.json();
}

const client = service => ({
    get: path => call(service, 'GET', path),
    post: (path, body) => call(service, 'POST', path, body),
    remove: path => call(service, 'DELETE', path)
});

export const captureService = client('capture-service');
export const taskService = client('task-service');
