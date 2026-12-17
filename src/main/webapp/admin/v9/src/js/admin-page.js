// Resources owned by the mounted screen. The header, sidebar and session timer live for the document.
export class AdminPage {
    constructor() {
        this.controller = new AbortController();
        this.timeouts = new Set();
        this.intervals = new Set();
        this.cleanups = [];
        this.requests = new Set();
        this.globals = new Set();
    }

    get signal() {
        return this.controller.signal;
    }

    on(target, type, listener, options) {
        if (this.signal.aborted) return;
        target.addEventListener(type, listener, options);
        this.onDispose(() => target.removeEventListener(type, listener, options));
    }

    onDispose(cleanup) {
        if (this.signal.aborted) cleanup();
        else this.cleanups.push(cleanup);
    }

    setTimeout(callback, delay, ...args) {
        if (this.signal.aborted) return;
        const id = window.setTimeout(() => {
            this.timeouts.delete(id);
            callback(...args);
        }, delay);
        this.timeouts.add(id);
        return id;
    }

    setInterval(callback, delay, ...args) {
        if (this.signal.aborted) return;
        const id = window.setInterval(callback, delay, ...args);
        this.intervals.add(id);
        return id;
    }

    // Stop pending page reads before their success handlers can update the next screen.
    trackRequest(xhr) {
        this.requests.add(xhr);
        xhr.always(() => this.requests.delete(xhr));
        if (this.signal.aborted) xhr.abort();
        return xhr;
    }

    fetch(input, options = {}) {
        const signal = options.signal ? AbortSignal.any([options.signal, this.signal]) : this.signal;
        return window.fetch(input, { ...options, signal });
    }

    // Classic page scripts expose callbacks and data to inline controls and other scripts on that page.
    ownGlobals(...names) {
        for (const name of names) this.globals.add(name);
    }

    dispose() {
        if (this.signal.aborted) return;
        this.controller.abort();
        for (const xhr of this.requests) xhr.abort();
        for (const id of this.intervals) window.clearInterval(id);
        for (const id of this.timeouts) window.clearTimeout(id);
        this.intervals.clear();
        this.timeouts.clear();
        this.requests.clear();
        for (const cleanup of this.cleanups.splice(0).reverse()) {
            try {
                cleanup();
            } catch (error) {
                console.error('Unable to dispose an admin page resource', error);
            }
        }
        for (const name of this.globals) {
            // A classic script's top-level var and function declarations are non-configurable.
            if (!Reflect.deleteProperty(window, name)) window[name] = undefined;
        }
        this.globals.clear();
    }
}
