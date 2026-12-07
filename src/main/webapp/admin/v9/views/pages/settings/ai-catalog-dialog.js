class AiCatalogDialog {
    constructor(table, kind) {
        this.table = table;
        this.kind = kind;
        this.catalog = new AiCatalog(kind);
        this.root = document.createElement('div');
        this.root.id = 'ai-catalog-modal';
        this.root.className = 'modal fade DTED';
        this.root.tabIndex = -1;
        this.root.setAttribute('aria-labelledby', 'ai-catalog-title');
        const text = key => WJ.escapeHtml(catalogText(key));
        const label = key => WJ.escapeHtml(WJ.translate(key));
        this.root.innerHTML = `<div class="modal-dialog modal-lg modal-dialog-scrollable"><div class="modal-content">
            <div class="DTE_Header modal-header pb-2">
                <div class="DTE_Header_Content">
                    <h2 id="ai-catalog-title" class="modal-title text-wrap">${text(kind)}</h2>
                    <div class="dialog-buttons">
                        <button type="button" class="btn btn-outline-secondary show-help" aria-label="${label('button.help')}" title="${label('button.help')}"><i class="ti ti-help" aria-hidden="true"></i></button>
                        <button type="button" class="btn btn-outline-secondary maximize" aria-label="${label('datatables.modal.maximize.js')}" title="${label('datatables.modal.maximize.js')}"><i class="ti ti-arrows-maximize" aria-hidden="true"></i></button>
                        <button type="button" class="btn btn-outline-secondary minimize" aria-label="${label('datatables.modal.minimize.js')}" title="${label('datatables.modal.minimize.js')}"><i class="ti ti-arrows-minimize" aria-hidden="true"></i></button>
                    </div>
                </div>
                <button type="button" class="btn btn-outline-secondary close" data-bs-dismiss="modal" aria-label="${label('datatables.modal.close.js')}" title="${label('datatables.modal.close.js')}"><i class="ti ti-x" aria-hidden="true"></i></button>
            </div>
            <div class="modal-body pt-3">
                <p>${text('intro')}</p>
                <p class="ai-catalog-status" role="status" aria-live="polite"></p>
                <div class="form-check mb-3"><input type="checkbox" class="form-check-input" id="ai-catalog-all" disabled>
                    <label class="form-check-label" for="ai-catalog-all">${text('selectAll')}</label></div>
                <div class="ai-catalog-entries"></div>
            </div>
            <div class="DTE_Footer modal-footer pt-2 row-gap-2">
                <div class="DTE_Form_Buttons">
                    <span class="buttons-footer-left"><button type="button" class="btn btn-outline-secondary ai-catalog-reload"><i class="ti ti-refresh" aria-hidden="true"></i> ${text('reload')}</button></span>
                    <button type="button" class="btn btn-outline-secondary" data-bs-dismiss="modal"><i class="ti ti-x" aria-hidden="true"></i> ${label('button.close')}</button>
                    <button type="button" class="btn btn-primary ai-catalog-save" disabled><i class="ti ti-check" aria-hidden="true"></i> ${text('save')}</button>
                </div>
            </div></div></div>`;
        document.body.append(this.root);
        this.modal = new bootstrap.Modal(this.root);
        this.root.querySelector('.show-help').addEventListener('click', () => WJ.showHelpWindow());
        this.root.querySelectorAll('.maximize, .minimize').forEach(button => button.addEventListener('click', () => {
            const fullscreen = this.root.querySelector('.modal-dialog').classList.toggle('modal-fullscreen');
            this.root.querySelector(fullscreen ? '.minimize' : '.maximize').focus();
        }));
        this.root.querySelector('.ai-catalog-save').addEventListener('click', () => this.save());
        this.root.querySelector('.ai-catalog-reload').addEventListener('click', () => this.load());
        this.root.querySelector('#ai-catalog-all').addEventListener('change', event => {
            this.checkboxes().filter(box => !box.disabled).forEach(box => { box.checked = event.target.checked; });
            this.updateButtons();
        });
        this.root.addEventListener('change', () => this.updateButtons());
        this.root.addEventListener('shown.bs.modal', () => {
            const tooltip = this.trigger && bootstrap.Tooltip.getInstance(this.trigger);
            tooltip?.disable();
            tooltip?.hide();
        });
        this.root.addEventListener('hide.bs.modal', event => {
            if (this.saving) event.preventDefault();
            else this.controller?.abort();
        });
        this.root.addEventListener('hidden.bs.modal', () => { if (this.trigger?.isConnected) WJ.focusWithoutTooltip(this.trigger); });
    }

    open(trigger) {
        this.trigger = trigger;
        this.modal.show();
        this.load();
    }

    checkboxes() { return [...this.root.querySelectorAll('.ai-catalog-choice')]; }

    status(message, error = false) {
        const status = this.root.querySelector('.ai-catalog-status');
        status.textContent = message;
        status.classList.toggle('text-danger', error);
    }

    updateButtons() {
        const available = this.checkboxes().filter(box => !box.disabled);
        const count = available.filter(box => box.checked).length;
        const all = this.root.querySelector('#ai-catalog-all');
        all.disabled = this.loading || this.saving || !available.length;
        all.checked = available.length > 0 && count === available.length;
        all.indeterminate = count > 0 && count < available.length;
        this.root.querySelector('.ai-catalog-save').disabled = this.loading || this.saving || !count;
        this.root.querySelector('.ai-catalog-reload').disabled = this.loading || this.saving;
        this.root.querySelectorAll('[data-bs-dismiss]').forEach(button => { button.disabled = Boolean(this.saving); });
    }

    async load() {
        this.controller?.abort();
        const controller = new AbortController();
        this.controller = controller;
        this.loading = true;
        this.entries = [];
        this.root.querySelector('.ai-catalog-entries').replaceChildren();
        this.status(catalogText('loading'));
        this.updateButtons();
        try {
            const entries = await this.catalog.load(controller.signal);
            if (controller.signal.aborted) return;
            this.entries = entries;
            entries.forEach((entry, index) => this.render(entry, index));
            this.status(catalogText(entries.length ? 'ready' : 'empty', entries.length));
        } catch (error) {
            if (!controller.signal.aborted) this.status(catalogText('loadError') + ' ' + error.message, true);
        } finally {
            if (this.controller === controller) { this.loading = false; this.updateButtons(); }
        }
    }

    render(entry, index) {
        const row = document.createElement('section');
        row.className = 'border rounded p-3 mb-3';
        row.dataset.catalogFile = entry.filename;
        row.dataset.state = entry.error ? 'error' : 'ready';
        row.innerHTML = `<div class="form-check"><input class="form-check-input ai-catalog-choice" type="checkbox" id="ai-catalog-item-${index}">
            <label class="form-check-label text-break" for="ai-catalog-item-${index}"></label></div>
            <p class="ai-catalog-result small mt-2 mb-0" role="status"></p>`;
        row.querySelector('label').textContent = entry.record?.name || entry.filename;
        const checkbox = row.querySelector('input');
        checkbox.disabled = Boolean(entry.error);
        checkbox.dataset.index = index;
        this.result(row, entry.error || catalogText(entry.current ? 'update' : 'create'), Boolean(entry.error));
        if (entry.markdown) {
            const details = document.createElement('details');
            details.className = 'mt-2';
            const summary = document.createElement('summary');
            summary.textContent = catalogText('preview');
            const pre = document.createElement('pre');
            pre.className = 'bg-light border rounded p-2 mt-2 mb-0 small';
            pre.style.whiteSpace = 'pre-wrap';
            pre.style.overflowWrap = 'anywhere';
            pre.style.maxHeight = '24rem';
            pre.textContent = entry.markdown;
            details.append(summary, pre);
            row.append(details);
        }
        this.root.querySelector('.ai-catalog-entries').append(row);
    }

    result(row, message, error = false) {
        const result = row.querySelector('.ai-catalog-result');
        result.textContent = message;
        result.classList.toggle('text-danger', error);
    }

    async save() {
        if (this.loading || this.saving) return;
        const selected = this.checkboxes().filter(box => box.checked && !box.disabled);
        if (!selected.length) return;
        this.saving = true;
        this.checkboxes().forEach(box => { box.disabled = true; });
        this.updateButtons();
        let succeeded = 0;
        for (const [index, box] of selected.entries()) {
            const row = box.closest('section');
            this.status(catalogText('progress', index + 1, selected.length));
            try {
                const { action, saved } = await this.catalog.save(this.entries[Number(box.dataset.index)]);
                row.dataset.state = 'success';
                this.result(row, catalogText(action === 'create' ? 'created' : 'updated', saved.id));
                box.checked = false;
                succeeded++;
            } catch (error) {
                row.dataset.state = 'error';
                this.result(row, error.message, true);
                box.checked = false;
            }
        }
        this.saving = false;
        this.checkboxes().forEach(box => {
            box.disabled = Boolean(this.entries[Number(box.dataset.index)].error) || box.closest('section').dataset.state === 'success';
        });
        this.status(catalogText('finished', succeeded, selected.length - succeeded));
        this.updateButtons();
        if (succeeded) this.table.ajax.reload(null, false);
    }
}
