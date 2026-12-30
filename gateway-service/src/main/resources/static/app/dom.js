export const byId = id => document.getElementById(id);

/** Texts are always added as text and never as HTML, because messages can come from anyone. */
export function element(tag, properties = {}, ...children) {
    const node = document.createElement(tag);
    for (const [name, value] of Object.entries(properties)) {
        if (name in node) {
            node[name] = value;
        } else {
            node.setAttribute(name, value);
        }
    }
    node.append(...children.filter(child => child !== null));
    return node;
}

let hiding;

export function notify(message, isError = false) {
    const notice = byId('notice');
    clearTimeout(hiding);
    notice.textContent = message;
    notice.classList.toggle('error', isError);
    notice.hidden = false;
    hiding = setTimeout(() => notice.hidden = true, isError ? 8000 : 4000);
}

/** Disables the control while the action runs, and tells the user when it fails. */
export async function run(control, action) {
    control.disabled = true;
    try {
        await action();
    } catch (error) {
        notify(error.message, true);
    } finally {
        control.disabled = false;
    }
}
