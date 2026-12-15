class AiCatalogDialog {
    static addButton(table, kind) {
        const title = catalogText('open');
        let dialog;
        table.button().add(null, {
            text: '<i class="ti ti-brand-github" aria-hidden="true"></i>',
            className: 'btn btn-outline-secondary buttons-ai-catalog buttons-right buttons-divider',
            attr: { title, 'aria-label': title, 'data-toggle': 'tooltip' },
            action(event, dt, node) {
                dialog ||= new AiCatalogDialog(table, kind);
                dialog.open(node[0]);
            }
        });
    }

    constructor(table, kind) {
        this.table = table;
        this.catalog = new AiCatalog(kind);
        this.root = document.createElement('div');
        this.root.id = 'ai-catalog-modal';
        this.root.className = 'modal fade DTED';
        this.root.tabIndex = -1;
        this.root.setAttribute('aria-labelledby', 'ai-catalog-title');
        const text = key => WJ.escapeHtml(catalogText(key));
        const label = key => WJ.escapeHtml(WJ.translate(key));
        this.root.innerHTML = `<div class="modal-dialog modal-lg modal-dialog-scrollable"><div class="modal-content">
            <div class="modal-header d-flex align-items-center gap-2 py-2">
                <span class="ai-catalog-brand" aria-hidden="true"><i class="ti ti-brand-github"></i></span>
                <div class="ai-catalog-heading">
                    <h2 id="ai-catalog-title" class="modal-title text-wrap fw-bold m-0">${text(kind)}</h2>
                    <small class="ai-catalog-source text-muted"></small>
                </div>
                <div class="dialog-buttons d-flex">
                    <button type="button" class="btn btn-outline-secondary show-help" aria-label="${label('button.help')}" title="${label('button.help')}"><i class="ti ti-help" aria-hidden="true"></i></button>
                    <button type="button" class="btn btn-outline-secondary maximize" aria-label="${label('datatables.modal.maximize.js')}" title="${label('datatables.modal.maximize.js')}"><i class="ti ti-arrows-maximize" aria-hidden="true"></i></button>
                    <button type="button" class="btn btn-outline-secondary minimize" aria-label="${label('datatables.modal.minimize.js')}" title="${label('datatables.modal.minimize.js')}"><i class="ti ti-arrows-minimize" aria-hidden="true"></i></button>
                </div>
                <button type="button" class="btn btn-outline-secondary close" data-bs-dismiss="modal" aria-label="${label('datatables.modal.close.js')}" title="${label('datatables.modal.close.js')}"><i class="ti ti-x" aria-hidden="true"></i></button>
            </div>
            <div class="modal-body pt-3">
                <div class="d-flex flex-wrap align-items-center justify-content-between gap-2">
                    <h3 id="ai-catalog-list-title" class="h6 fw-bold m-0">${text(kind + 'Available')} <span class="ai-catalog-count badge ms-1" hidden></span></h3>
                    <div class="form-check mb-0"><input type="checkbox" class="form-check-input" id="ai-catalog-all" disabled>
                        <label class="form-check-label" for="ai-catalog-all">${text('selectAll')}</label></div>
                </div>
                <p class="ai-catalog-status mt-2 mb-0" role="status"></p>
                <div class="ai-catalog-list border rounded mt-3 overflow-hidden" hidden>
                    <table class="ai-catalog-entries w-100" aria-labelledby="ai-catalog-list-title">
                        <thead><tr><th scope="col">${text(kind + 'Name')}</th><th scope="col">${text('importType')}</th>
                            <th scope="col"><span class="visually-hidden">${text('preview')}</span></th></tr></thead>
                    </table>
                </div>
                <p class="ai-catalog-warning rounded small mt-3 mb-0" hidden><i class="ti ti-info-circle" aria-hidden="true"></i> ${text('intro')}</p>
            </div>
            <div class="DTE_Footer modal-footer pt-2 row-gap-2">
                <div class="DTE_Form_Buttons flex-wrap justify-content-end row-gap-2">
                    <span class="buttons-footer-left"><button type="button" class="btn btn-outline-secondary ai-catalog-reload" title="${text('reload')}" aria-label="${text('reload')}"><i class="ti ti-refresh" aria-hidden="true"></i> <span>${text('reload')}</span></button></span>
                    <button type="button" class="btn btn-outline-secondary" data-bs-dismiss="modal"><i class="ti ti-x" aria-hidden="true"></i> ${label('button.close')}</button>
                    <button type="button" class="btn btn-primary ai-catalog-save" disabled><i class="ti ti-check" aria-hidden="true"></i> <span></span></button>
                </div>
            </div>
        </div></div>`;
        this.root.querySelector('.ai-catalog-source').textContent = new URL(githubUrl(kind)).pathname.slice('/repos/'.length).replace('/contents/', ' · ');
        document.body.append(this.root);
        this.modal = new bootstrap.Modal(this.root);
        this.root.querySelector('.show-help').addEventListener('click', () => WJ.showHelpWindow('/redactor/ai/github/README'));
        this.root.querySelectorAll('.maximize, .minimize').forEach(button => button.addEventListener('click', () => {
            const fullscreen = this.root.querySelector('.modal-dialog').classList.toggle('modal-fullscreen');
            this.root.querySelector(fullscreen ? '.minimize' : '.maximize').focus();
        }));
        this.root.querySelector('.ai-catalog-save').addEventListener('click', () => this.save());
        this.root.querySelector('.ai-catalog-reload').addEventListener('click', () => this.load());
        this.root.querySelector('#ai-catalog-all').addEventListener('change', event => {
            this.checkboxes().filter(box => !box.disabled).forEach(box => { box.checked = event.target.checked; });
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

    status(message, error = false, announcedOnly = false) {
        const status = this.root.querySelector('.ai-catalog-status');
        status.textContent = message;
        status.classList.toggle('visually-hidden', announcedOnly);
        status.classList.toggle('text-danger', error);
    }

    setSelectedCount(count) {
        this.root.querySelector('.ai-catalog-save span').textContent = catalogText('save', count);
    }

    updateButtons() {
        const boxes = this.checkboxes();
        const available = boxes.filter(box => !box.disabled);
        const count = available.filter(box => box.checked).length;
        const all = this.root.querySelector('#ai-catalog-all');
        all.disabled = this.loading || this.saving || !available.length;
        all.checked = available.length > 0 && count === available.length;
        all.indeterminate = count > 0 && count < available.length;
        this.setSelectedCount(boxes.filter(box => box.checked).length);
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
        this.root.querySelectorAll('.ai-catalog-entries tbody').forEach(row => row.remove());
        const list = this.root.querySelector('.ai-catalog-list');
        const badge = this.root.querySelector('.ai-catalog-count');
        const warning = this.root.querySelector('.ai-catalog-warning');
        list.hidden = badge.hidden = warning.hidden = true;
        this.status(catalogText('loading'));
        this.updateButtons();
        try {
            const entries = await this.catalog.load(controller.signal);
            if (controller.signal.aborted) return;
            this.entries = entries;
            entries.forEach((entry, index) => this.render(entry, index));
            badge.textContent = entries.length;
            badge.hidden = false;
            list.hidden = warning.hidden = !entries.length;
            this.status(catalogText(entries.length ? 'ready' : 'empty', entries.length), false, entries.length > 0);
        } catch (error) {
            if (!controller.signal.aborted) this.status(catalogText('loadError') + ' ' + error.message, true);
        } finally {
            if (this.controller === controller) { this.loading = false; this.updateButtons(); }
        }
    }

    render(entry, index) {
        const row = this.root.querySelector('.ai-catalog-entries').createTBody();
        row.dataset.catalogFile = entry.filename;
        row.dataset.state = entry.error ? 'error' : 'ready';
        row.innerHTML = `<tr class="ai-catalog-entry">
            <th scope="row"><div class="form-check mb-0"><input class="form-check-input ai-catalog-choice" type="checkbox" id="ai-catalog-item-${index}">
                <label class="form-check-label fw-bold" for="ai-catalog-item-${index}"></label></div></th>
            <td><span class="ai-catalog-result small" role="status"><i class="ti" aria-hidden="true"></i> <span></span></span></td>
            <td class="text-end"></td></tr>`;
        row.querySelector('label').textContent = entry.record?.name || entry.filename;
        const checkbox = row.querySelector('input');
        checkbox.disabled = Boolean(entry.error);
        checkbox.dataset.index = index;
        this.result(row, entry.error || catalogText(entry.current ? 'update' : 'create'), entry.current ? 'ti-refresh' : 'ti-plus');
        if (entry.markdown) {
            const preview = row.insertRow();
            preview.id = 'ai-catalog-preview-' + index;
            preview.hidden = true;
            const cell = preview.insertCell();
            cell.colSpan = 3;
            cell.className = 'ai-catalog-file';
            const name = document.createElement('strong');
            name.textContent = entry.filename;
            const pre = document.createElement('pre');
            pre.textContent = entry.markdown;
            cell.append(name, pre);

            const button = document.createElement('button');
            button.type = 'button';
            button.className = 'btn btn-link btn-sm p-1 ai-catalog-preview';
            button.innerHTML = '<i class="ti ti-eye" aria-hidden="true"></i> ' + WJ.escapeHtml(catalogText('preview'));
            button.setAttribute('aria-label', catalogText('preview') + ' – ' + entry.filename);
            button.setAttribute('aria-controls', preview.id);
            button.setAttribute('aria-expanded', 'false');
            button.addEventListener('click', () => {
                preview.hidden = !preview.hidden;
                button.setAttribute('aria-expanded', String(!preview.hidden));
            });
            row.rows[0].cells[2].append(button);
        }
    }

    result(row, message, icon) {
        const result = row.querySelector('.ai-catalog-result');
        result.querySelector('i').className = 'ti ' + (row.dataset.state === 'error' ? 'ti-alert-circle' : icon);
        result.querySelector('span').textContent = message;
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
            const row = box.closest('tbody');
            this.status(catalogText('progress', index + 1, selected.length));
            try {
                const { action, saved } = await this.catalog.save(this.entries[Number(box.dataset.index)]);
                row.dataset.state = 'success';
                this.result(row, catalogText(action === 'create' ? 'created' : 'updated', saved.id), 'ti-check');
                succeeded++;
            } catch (error) {
                row.dataset.state = 'error';
                this.result(row, error.message);
            }
            box.checked = false;
            this.setSelectedCount(selected.length - index - 1);
        }
        this.saving = false;
        this.checkboxes().forEach(box => {
            box.disabled = Boolean(this.entries[Number(box.dataset.index)].error) || box.closest('tbody').dataset.state === 'success';
        });
        this.status(catalogText('finished', succeeded, selected.length - succeeded));
        this.updateButtons();
        if (succeeded) this.table.ajax.reload(null, false);
    }
}
