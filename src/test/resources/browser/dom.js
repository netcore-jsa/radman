// Functions available to every script run by software.netcore.radman.browser.support.Browser.
// Selenium 3 cannot look into shadow roots, so everything that needs them is done here.

const text = element => element.textContent.replace(/\s+/g, ' ').trim();

const shown = element => element.getClientRects().length > 0;

const deepAll = (root, selector, found = []) => {
    found.push(...root.querySelectorAll(selector));
    root.querySelectorAll('*').forEach(e => e.shadowRoot && deepAll(e.shadowRoot, selector, found));
    return found;
};

// The part of the page around a heading: the closest ancestor that also holds a grid. Without a heading, the first one.
// A dialog comes last in the document, so if it has the same heading as the page, the one in the dialog is found.
const section = heading => {
    const headings = [...document.querySelectorAll(heading === null ? 'h3' : 'h3, h4')].filter(shown);
    let node = (heading === null ? headings[0] : headings.reverse().find(h => text(h) === heading)) || null;
    while (node && !node.querySelector('vaadin-grid')) {
        node = node.parentElement;
    }
    return node;
};

// All dialogs with the given title, also while they are opening or closing.
const dialogs = title => [...document.querySelectorAll('vaadin-dialog-overlay')]
    .filter(o => [...o.querySelectorAll('h3')].some(h => text(h) === title));

// The open dialog with the given title. While it is still opening, it can take the mouse away from other overlays.
const dialog = title => dialogs(title)
    .find(o => o.opened && !o.hasAttribute('opening') && !o.hasAttribute('closing')) || null;

const button = (root, caption) => [...root.querySelectorAll('vaadin-button')]
    .find(b => shown(b) && text(b) === caption) || null;

const checkbox = (root, caption) => [...root.querySelectorAll('vaadin-checkbox')]
    .find(c => shown(c) && text(c) === caption) || null;

const radioButton = (root, caption) => [...root.querySelectorAll('vaadin-radio-button')]
    .find(r => shown(r) && text(r) === caption) || null;

const fields = root => [...root.querySelectorAll('*')].filter(e => e.label && 'invalid' in e && shown(e));

const field = (root, label) => {
    const found = fields(root).find(f => f.label === label);
    if (!found) {
        throw new Error(`No field '${label}', only: ${fields(root).map(f => f.label).join()}`);
    }
    return found;
};

const fieldInput = f => f.inputElement || f.focusElement;

const isSelect = f => f.localName === 'vaadin-select';

// What the user sees in the field.
const fieldText = f => isSelect(f) ? text(f.focusElement) : fieldInput(f).value;

// The entries of the open combo box or select. The empty entry of a select is called '(empty)'.
const options = () => [
    ...deepAll(document, 'vaadin-combo-box-item').filter(shown).map(e => ({element: e, label: e.label})),
    ...[...document.querySelectorAll('vaadin-select-overlay vaadin-item')].filter(shown)
        .map(e => ({element: e, label: text(e) || '(empty)'}))
];

const gridHeaders = grid => {
    const row = [...grid.$.header.children].find(r => !r.hidden);
    return [...row.children].filter(c => !c.hidden && c._content).map(c => text(c._content));
};

const gridRows = grid => [...grid.$.items.children]
    .filter(r => !r.hidden && r.index < grid.size)
    .sort((a, b) => a.index - b.index);

const gridCells = row => [...row.children].filter(c => !c.hidden && c._content).map(c => text(c._content));

const flowIsIdle = () => document.readyState === 'complete' && !!window.Vaadin && !!window.Vaadin.Flow
    && !!window.Vaadin.Flow.clients
    && Object.values(window.Vaadin.Flow.clients).every(c => !c.isActive || !c.isActive());
