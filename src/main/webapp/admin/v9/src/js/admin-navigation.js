import { AdminPage } from './admin-page';

const fragmentHeader = 'X-WebJET-Fragment';
const indexKey = 'wjAdminIndex';
const libraries = new Set();
const initialTitle = document.title;
let moduleNumber = 0;

// This bundle runs in the head, before the document's page-specific libraries load.
document.addEventListener('load', event => {
    const script = event.target;
    if (script instanceof HTMLScriptElement && script.hasAttribute('data-wj-library')) libraries.add(script.src);
}, true);

// Preserve the history position when a tree or an editor changes the URL of the mounted page.
export function pushPageState(state, url) {
    const index = history.state?.[indexKey] == null ? null : historyPosition();
    history.pushState(index == null ? state : { ...state, [indexKey]: index + 1 }, '', url);
    window.WJ?.adminPageUrlChanged?.();
}

function historyPosition() {
    // Includes native anchor entries and entries created by legacy widgets such as elFinder.
    return window.navigation?.currentEntry?.index ?? history.state?.[indexKey];
}

function sameDocument(left, right) {
    return left.pathname === right.pathname && left.search === right.search;
}

function readFragment(html) {
    const template = document.createElement('template');
    template.innerHTML = html;
    const main = template.content.firstElementChild;
    if (template.content.childElementCount !== 1 || !main?.matches('main#main-content[data-wj-fragment="main"]')) {
        throw new Error('Invalid admin page fragment');
    }
    return main;
}

async function activateScript(source, placeholder) {
    const script = document.createElement('script');
    for (const attr of source.attributes) script.setAttribute(attr.name, attr.value);
    script.textContent = source.textContent;
    script.async = false;
    if (!script.src && script.type === 'module') {
        // Inline modules do not emit a script load event. Wait until their imports and registration finish.
        const ready = 'wj-admin-module-' + (++moduleNumber);
        const listeners = new AbortController();
        script.textContent += '\nglobalThis.dispatchEvent(new Event(' + JSON.stringify(ready) + '));';
        try {
            await new Promise((resolve, reject) => {
                window.addEventListener(ready, resolve, { once: true, signal: listeners.signal });
                window.addEventListener('error', event => reject(event.error || new Error(event.message)), { signal: listeners.signal });
                script.onerror = () => reject(new Error('Could not load inline admin module'));
                placeholder.replaceWith(script);
            });
        } finally {
            listeners.abort();
        }
    } else if (script.src) {
        await new Promise((resolve, reject) => {
            script.onload = resolve;
            script.onerror = () => reject(new Error('Could not load admin page script: ' + script.src));
            placeholder.replaceWith(script);
        });
    } else {
        let activationError;
        const onError = event => { activationError = event.error || new Error(event.message); };
        window.addEventListener('error', onError);
        try {
            placeholder.replaceWith(script);
        } finally {
            window.removeEventListener('error', onError);
        }
        if (activationError) throw activationError;
    }
}

async function mount(main, fragment) {
    const WJ = window.WJ;
    WJ.disposeAdminPage();
    WJ.adminPage.dispose();
    delete window.appModule;
    document.title = initialTitle;
    WJ.adminPage = new AdminPage();
    WJ.initAdminPage();
    WJ.isAdminPageNavigation = true;
    try {
        // Scripts parsed in a template are inert. Activate only page scripts, in dependency order.
        const scripts = Array.from(fragment.querySelectorAll('script'));
        const placeholders = scripts.map(script => {
            const placeholder = document.createComment('page script');
            script.replaceWith(placeholder);
            return placeholder;
        });
        main.replaceChildren(...fragment.childNodes);
        for (const [index, script] of scripts.entries()) {
            const placeholder = placeholders[index];
            const library = script.hasAttribute('data-wj-library') && new URL(script.getAttribute('src'), location.href).href;
            if (library && libraries.has(library)) continue;
            const appModule = script.dataset.wjAppModule;
            if (appModule) {
                const url = new URL(appModule, location.href);
                if (url.origin !== location.origin) throw new Error('Invalid admin module URL');
                window.appModule = await import(/* webpackIgnore: true */ url.href);
                continue;
            }
            const entry = script.dataset.wjPageScript;
            if (entry && WJ.adminPageInitializers?.[entry]) {
                WJ.adminPageInitializers[entry]();
                continue;
            }
            await activateScript(script, placeholder);
            if (library) libraries.add(library);
            if (entry) WJ.adminPageInitializers[entry]();
        }
        window.domReady.fire();
    } finally {
        WJ.isAdminPageNavigation = false;
    }
}

export function initAdminNavigation() {
    const main = document.querySelector('main#main-content[data-wj-fragment="main"]');
    if (!main || window !== window.top || !Array.isArray(window.adminFragmentRoutes)) return;
    if (window.WJ.adminPageUrlChanged) return;

    const WJ = window.WJ;
    const routes = new Set(window.adminFragmentRoutes);
    let request;
    let pendingMount = Promise.resolve();
    let restoring = false;
    let url = new URL(location.href);
    if (!supports(url)) return;
    let index = historyPosition() ?? 0;
    history.replaceState({ ...history.state, [indexKey]: index }, '');
    WJ.adminPageUrlChanged = () => {
        url = new URL(location.href);
        index = historyPosition() ?? index;
    };

    function restoreHistory() {
        const destination = historyPosition();
        if (destination != null && destination !== index) {
            restoring = true;
            history.go(index - destination);
        } else {
            history.replaceState({ ...history.state, [indexKey]: index }, '', url);
        }
    }

    function confirmDiscard() {
        const dashboard = main.querySelector('webjet-overview-dashboard')?.dashboardController?.editor;
        const key = dashboard?.dirty ? 'admin.dashboard.discardConfirm.js' : 'admin.confirmExitMessage.js';
        return window.confirm(WJ.translate(key));
    }

    function focusContent(target) {
        const id = target.hash.slice(1);
        let anchor;
        if (id) {
            let name = id;
            try { name = decodeURIComponent(id); } catch { /* Use the literal anchor. */ }
            anchor = document.getElementById(name) || document.getElementsByName(name)[0];
        }
        if (anchor) {
            window.scrollbarMain?.scrollIntoView(anchor);
            if (anchor.tabIndex < 0 && !anchor.hasAttribute('tabindex')) anchor.tabIndex = -1;
            anchor.focus({ preventScroll: true });
        } else {
            window.scrollbarMain?.setPosition(0, 0);
            main.focus({ preventScroll: true });
        }
    }

    async function navigate(target, fromHistory) {
        request?.abort();
        const hadChanges = WJ.hasUnsavedAdminChanges();
        if (hadChanges && !confirmDiscard()) {
            if (fromHistory) restoreHistory();
            return;
        }
        const controller = new AbortController();
        request = controller;
        main.setAttribute('aria-busy', 'true');
        try {
            const response = await fetch(target, {
                credentials: 'same-origin',
                headers: { [fragmentHeader]: 'main' },
                signal: controller.signal
            });
            if (controller.signal.aborted) return;
            if (response.status >= 500) throw new Error('Admin page request failed: ' + response.status);
            if (response.redirected || !response.ok || response.headers.get(fragmentHeader) !== 'main') {
                const destination = response.redirected ? response.url : target.href;
                if (fromHistory) location.replace(destination);
                else location.assign(destination);
                return;
            }
            const fragment = readFragment(await response.text());
            await pendingMount;
            if (controller.signal.aborted) return;
            if (main.dataset.wjDomain !== fragment.dataset.wjDomain || main.dataset.wjLanguage !== fragment.dataset.wjLanguage) {
                if (fromHistory) location.replace(target.href);
                else location.assign(target.href);
                return;
            }
            // The outgoing page is still usable during a slow request.
            if (!hadChanges && WJ.hasUnsavedAdminChanges() && !confirmDiscard()) {
                if (fromHistory) restoreHistory();
                return;
            }
            const closed = await WJ.closeAdminPageDialogs();
            if (controller.signal.aborted) return;
            if (!closed) {
                if (fromHistory) restoreHistory();
                return;
            }
            if (!fromHistory) pushPageState({}, target);
            WJ.adminPageUrlChanged();
            pendingMount = mount(main, fragment);
            try {
                await pendingMount;
            } catch (error) {
                // A failed page initializer can leave partially mounted controls. Recover at its canonical URL.
                console.error(error);
                location.replace(target.href);
                return;
            } finally {
                pendingMount = Promise.resolve();
            }
            if (!controller.signal.aborted) focusContent(target);
        } catch (error) {
            if (controller.signal.aborted) return;
            if (fromHistory) restoreHistory();
            WJ.notifyError(WJ.translate('admin.navigation.loadFailed.js'));
            console.error(error);
        } finally {
            if (request === controller) main.removeAttribute('aria-busy');
        }
    }

    function supports(target) {
        return target.origin === location.origin && routes.has(target.pathname) &&
            !target.searchParams.has('showOnlyEditor') && !target.searchParams.has('userlngr') &&
            !target.searchParams.has('removePerm') && target.searchParams.get('act') !== 'adminScript';
    }

    document.addEventListener('click', event => {
        if (event.defaultPrevented || event.button !== 0 || event.ctrlKey || event.metaKey || event.shiftKey || event.altKey) return;
        const link = event.target.closest?.('a[href]');
        if (!(link instanceof HTMLAnchorElement) || link.getAttribute('href').trim().startsWith('#')) return;
        if (link.hasAttribute('download') || (link.target && link.target !== '_self')) return;
        const target = new URL(link.href, location.href);
        if (!supports(target) || (target.hash && sameDocument(url, target))) return;
        event.preventDefault();
        navigate(target, false);
    });

    window.addEventListener('popstate', () => {
        request?.abort();
        const target = new URL(location.href);
        if (restoring && historyPosition() === index) {
            restoring = false;
            WJ.adminPageUrlChanged();
            return;
        }
        if (sameDocument(url, target) && url.hash !== target.hash) {
            // The browser creates an unnumbered entry on native anchor navigation.
            if (history.state?.[indexKey] == null) history.replaceState({ ...history.state, [indexKey]: index + 1 }, '');
            WJ.adminPageUrlChanged();
            return;
        }
        if (supports(target)) navigate(target, true);
        else location.replace(target.href);
    });
}
