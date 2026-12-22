/*
 * Keeps browsers and password managers away from every input and textarea, unless the field asks for them.
 *
 * Only the login form is about the person at the keyboard. All other fields describe other people and devices: RADIUS
 * users, NAS secrets, attribute values, new system users. A field asks to be filled with an autocomplete value such as
 * "username" or "current-password". Everything else is marked, also what is added later.
 *
 * The inputs are in the shadow roots of the Vaadin components, which style sheets and querySelector do not reach. So this
 * script has to run before any shadow root exists, and watches all of them. It is put into the page as it is, without
 * being transpiled, and therefore has to be ES5.
 */
(function () {
    'use strict';

    var MARKS = {
        // Bitwarden reads this only if its user has switched that on, so it also gets the name below.
        'data-bwignore': '',
        'data-1p-ignore': '',
        'data-lpignore': 'true',
        // Dashlane
        'data-form-type': 'other'
    };
    // A name on Bitwarden's own list of fields to leave alone: its menu offers nothing in such a field, and it does not
    // take it for a password. A fill that the user orders can still put a user name into a field labelled "Username";
    // only data-bwignore prevents that. The value has to be exactly this. No form of RadMan submits these inputs, so
    // the name has no other use.
    var NAME = 'findanything';

    function set(element, attribute, value) {
        // Writing an unchanged value would be observed again, without end.
        if (element.getAttribute(attribute) !== value) {
            element.setAttribute(attribute, value);
        }
    }

    function mark(input) {
        var autocomplete = input.getAttribute('autocomplete');
        if (autocomplete && autocomplete !== 'off' && autocomplete !== 'new-password') {
            Object.keys(MARKS).forEach(function (attribute) {
                input.removeAttribute(attribute);
            });
            if (input.getAttribute('name') === NAME) {
                input.removeAttribute('name');
            }
            return;
        }
        // Browsers ignore "off" on password fields, but do not fill a saved password into a "new-password" one. It stays
        // when the password is revealed, which turns the field into a text field.
        var password = input.getAttribute('type') === 'password' || autocomplete === 'new-password';
        set(input, 'autocomplete', password ? 'new-password' : 'off');
        set(input, 'name', NAME);
        Object.keys(MARKS).forEach(function (attribute) {
            set(input, attribute, MARKS[attribute]);
        });
    }

    function isInput(node) {
        return node.nodeName === 'INPUT' || node.nodeName === 'TEXTAREA';
    }

    function markAll(node) {
        if (isInput(node)) {
            mark(node);
        } else if (node.querySelectorAll) {
            Array.prototype.forEach.call(node.querySelectorAll('input, textarea'), mark);
        }
    }

    var observer = new MutationObserver(function (mutations) {
        mutations.forEach(function (mutation) {
            if (mutation.type === 'childList') {
                Array.prototype.forEach.call(mutation.addedNodes, markAll);
            } else if (isInput(mutation.target)) {
                // Vaadin sets and removes these attributes again when a property of the field changes.
                mark(mutation.target);
            }
        });
    });

    function watch(root) {
        observer.observe(root, {
            childList: true,
            subtree: true,
            attributes: true,
            attributeFilter: ['autocomplete', 'name', 'type']
        });
    }

    watch(document);

    // Missing in browsers without shadow DOM; there the polyfill keeps everything in the document.
    var attachShadow = Element.prototype.attachShadow;
    if (attachShadow) {
        Element.prototype.attachShadow = function (options) {
            var root = attachShadow.call(this, options);
            watch(root);
            return root;
        };
    }
})();
