let autocompleteAssetsPromise;

/** A custom heading can itself contain a label for the checkbox. */
function choiceLabel(input, heading) {
    return Array.from(input.labels || []).find(label => !heading?.contains(label)) || input.parentElement;
}

function placeChoiceMark(mark, input, heading) {
    const label = choiceLabel(input, heading);
    if (mark.parentElement !== label) label.appendChild(mark);
}

/** Group choices within one step and move shared headings' required marks to the individual options. */
function initChoiceGroups(root) {
    const groups = [];
    const checkboxesByHeading = new Map();
    for (const element of root.querySelectorAll('[data-mf-heading]')) {
        const name = CSS.escape(element.dataset.mfHeading);
        const inputs = Array.from(root.querySelectorAll(`input:is([type="checkbox"], [type="radio"])[name="${name}"]`));
        const heading = element.tagName === 'TEMPLATE' ? null : element;
        const mark = (heading || element.content).querySelector('[data-mf-mark]');
        if (!inputs.length || !mark) continue;

        const group = { heading, inputs, mark };
        groups.push(group);
        const label = heading?.dataset.mfCheckboxLabel;
        const checkbox = label && inputs.find(input => input.type === 'checkbox');
        if (!checkbox) continue;

        group.checkbox = checkbox;
        // The plain label omits links. Ignore inline formatting and attribute order when comparing them.
        const links = Array.from(heading.querySelectorAll('a'), link => {
            const attributes = link.getAttributeNames().sort().map(attr => [attr, link.getAttribute(attr)]);
            return [link.textContent, attributes];
        });
        const key = JSON.stringify([label, links]);
        if (!checkboxesByHeading.has(key)) checkboxesByHeading.set(key, []);
        checkboxesByHeading.get(key).push(group);
    }

    const sharedHeadings = Array.from(checkboxesByHeading.values()).filter(peers => peers.length > 1);
    for (const peers of sharedHeadings) {
        for (const group of peers) {
            group.checkboxPeers = peers;
            placeChoiceMark(group.mark, group.checkbox, group.heading);
        }
    }
    return { groups, sharedHeadings };
}

/** The read-only step preview uses the required state rendered by the server. */
export function initPreviewChoiceMarks(root) {
    const { groups, sharedHeadings } = initChoiceGroups(root);
    for (const { heading, inputs, mark } of groups) {
        if (heading || mark.hidden) continue;
        const firstVisible = inputs.find(input => choiceLabel(input).getClientRects().length > 0);
        if (firstVisible) placeChoiceMark(mark, firstVisible);
    }
    for (const peers of sharedHeadings) {
        const first = peers.find(group => choiceLabel(group.checkbox, group.heading).getClientRects().length > 0);
        for (const group of peers) group.heading.hidden = group !== first;
    }
}

/**
 * Details emitted with the `WJ.multistepForm.stepShown` window event.
 *
 * @typedef {Object} MultistepFormStepShownDetail
 * @property {HTMLElement} wrapper - Root element of the multistep form instance.
 * @property {HTMLElement} stepElement - Element containing the rendered step.
 * @property {HTMLFormElement|null} form - Form element rendered for the step.
 * @property {string} formName - Backend form identifier.
 * @property {string|number} stepId - Identifier of the rendered step.
 * @property {string} language - Language used to render the step.
 * @property {string} domIdPrefix - Instance-specific prefix used by form controls.
 * @property {boolean} isInitialStep - Whether this is the first step shown by the controller instance.
 */

/**
 * A field comparison shared by visibility and requirement rules.
 *
 * @typedef {Object} MultistepFormCondition
 * @property {string} fieldId - Logical identifier of the field whose value is compared.
 * @property {string} [operator="equals"] - Comparison operator accepted by `_evaluateOperator`.
 * @property {string} [value=""] - Value to compare against.
 * @property {boolean} [caseInsensitive=false] - Whether text comparison ignores case.
 * @property {string} [joinOperator="AND"] - Connects this result to the next condition; `OR` selects disjunction.
 */

/**
 * Multistep Form application controller.
 *
 * Renders the shell, loads individual steps from server, submits data,
 * and handles success/error UI states. After rendering each step it dispatches
 * `WJ.multistepForm.stepShown` as a non-bubbling, non-cancelable `CustomEvent` on `window`,
 * with a {@link MultistepFormStepShownDetail} object in `detail`.
 */
export class MultistepForm {

    /**
     * Initialize form state and append alerts and a step holder to the existing CSRF-specific wrapper.
     * The page must contain an element with ID `multistep-form-wrapper-` followed by the CSRF token.
     * @param {Object} [options={}] - Initialization options.
     * @param {string} [options.container] - Legacy selector stored as `mountSelector`; does not select the wrapper.
     * @param {string} [options.mountSelector] - Alternative stored selector when `container` is empty.
     * @param {string} [options.formName] - Form identifier used by the backend.
     * @param {string|number} [options.stepId] - Initial step identifier to load.
     * @param {string} [options.csrf] - CSRF token added to POST requests.
     * @param {string} [options.language] - Language code appended to backend requests.
     * @param {string} [options.successMessage] - Success message; defaults to "Operation completed successfully." when empty.
     * @param {string} [options.errorMessage] - Error message; defaults to "An error occurred while saving the step." when empty.
     */
    constructor(options = {}) {
        // Preferred container selector; defaults to body > article > div.container
        this.mountSelector = options.container || options.mountSelector || 'body > article > div.container';

        this.formName = options.formName || '';
        this.stepId = options.stepId || '';
        this.csrf = options.csrf || '';
        this.language = options.language || '';

        // Localized messages provided by the page (preferred), with safe fallbacks
        this.successMessage = options.successMessage || 'Operation completed successfully.';
        this.errorMessage = options.errorMessage || 'An error occurred while saving the step.';

        // Store submitted field values from previous steps for cross-step visibility conditions
        this.submittedValues = {};
        this.trimFieldIds = new Set();

        // Maps logical form item IDs used by metadata/data to instance-specific DOM IDs.
        this.domIdPrefix = '';

        this._hasShownStep = false;
        this._isNavigating = false;
        this._fieldValidationRequests = new Map();
        this._invalidFields = new Set();
        this._fieldErrorDetails = new Map();

        // Map each wrapper to its logical field ID and visibility conditions.
        this.visibilityConditions = new Map();
        this.choiceGroups = new Map();

        // One update per logical field, even when several radios have their own rules.
        this.requirementUpdates = new Map();

        //console.log('MultistepForm initialized with options: ', options);

        this._renderShell();
    }

    /**
     * Start the flow by loading the configured form and step.
     */
    start() { this._runNavigation(() => this.loadStep(this.formName, this.stepId)); }

    /**
     * Run one navigation or submission at a time, including any subsequent step load.
     * @param {() => Promise<void>} action - Navigation or submission to perform.
     * @returns {Promise<void>} Resolves when finished, or immediately if another action is running.
     */
    async _runNavigation(action) {
        if (this._isNavigating) return;
        this._isNavigating = true;
        this._cancelFieldValidation();
        const buttons = this.wrapper.querySelectorAll('button[type="submit"]:enabled, input[type="submit"]:enabled, [data-multistep-back-step]:enabled');
        buttons.forEach(button => { button.disabled = true; });
        try {
            await action();
        } finally {
            buttons.forEach(button => { button.disabled = false; });
            this._isNavigating = false;
        }
    }

    /**
     * Append alerts and a content holder to the existing CSRF-specific wrapper.
     * Creates `this.wrapper` for subsequent DOM operations.
     */
    _renderShell() {
        // Create wrapper that holds everything
        const wrapper = document.getElementById('multistep-form-wrapper-' + this.csrf);
        wrapper.className = 'multistep-form-app';

        // success alert
        const success = document.createElement('div');
        success.className = 'alert alert-success';
        success.style.display = 'none';
        const succP = document.createElement('p');
        // Use provided localized success message
        succP.textContent = this.successMessage;
        success.appendChild(succP);

        // error alert
        const danger = document.createElement('div');
        danger.className = 'alert alert-danger';
        danger.style.display = 'none';
        const errP = document.createElement('p');
        // Use provided localized error message
        errP.textContent = this.errorMessage;
        const errUl = document.createElement('ul');
        errUl.style.margin = '0px';
        danger.appendChild(errP);
        danger.appendChild(errUl);

        // content holder
        const content = document.createElement('div');
        content.className = 'multistepStepContent';

        wrapper.appendChild(success);
        wrapper.appendChild(danger);
        wrapper.appendChild(content);

        this.wrapper = wrapper;
    }

    /**
     * Load and render a step's HTML from the backend.
     * @param {string} formName - The form name to query.
     * @param {string|number} stepId - The step identifier to load.
     * @param {boolean} [scrollToForm=false] - Whether to scroll to the newly rendered form.
     * @returns {Promise<void>} Resolves after rendering and dispatching the step-shown event, reporting a load error,
     * or skipping a load with a missing form name or step ID. Widget initialization may finish later.
     */
    async loadStep(formName, stepId, scrollToForm = false) {
        if (!formName || !stepId) {
            console.warn('Missing formName or stepId; skipping load.');
            return;
        }
        this._cancelFieldValidation();
        const url = `/rest/v1/multistep-form/get-step?form-name=${encodeURIComponent(formName)}&step-id=${encodeURIComponent(stepId)}&language=${encodeURIComponent(this.language || '')}`;
        try {
            const r = await fetch(url, { method: 'GET', headers: { 'Accept': 'application/json', "X-CSRF-Token": this.csrf } });
            if (!r.ok) {
                const raw = await r.text();
                try {
                    let parsed;
                    try { parsed = JSON.parse(raw); } catch (_) { parsed = { raw }; }
                    await this.showGlobalErr(parsed);
                } catch (e) { /* ignore */ }
                return;
            }
            const json = await r.json();
            const html = json.html || '';
            this.domIdPrefix = typeof json.domIdPrefix === 'string' ? json.domIdPrefix : '';
            this.lastStep = json.lastStep;
            this.trimFieldIds = new Set(json.trimFieldIds || []);
            const visibilityConditions = json.visibilityConditions || {};
            const requirementConditions = json.requirementConditions || {};
            const savedValues = json.savedValues || {};
            const savedFiles = json.savedFiles || {};
            const draftValues = json.draftValues || {};
            const draftFiles = json.draftFiles || {};

            // hide previous errors
            this.hideErrors();

            // inject HTML (exec any inline scripts) using jQuery when available
            const holder = this.wrapper.querySelector('.multistepStepContent');
            if (holder) {
                this._disposeStep(holder);
                if (window.$) {
                    $(holder).html(html);
                } else {
                    holder.innerHTML = html;
                }

                formTooltip.init(holder);
            }

            // attach submit
            const form = this.wrapper.querySelector('.multistepStepContent > form');
            if (form) {
                this._restoreStepValues(form, { ...savedValues, ...draftValues }, { ...savedFiles, ...draftFiles });
                this._initFieldErrors(form);
                Object.assign(this.submittedValues, savedValues);

                form.addEventListener('submit', async (event) => {
                    event.preventDefault();
                    await this._runNavigation(() => this.doValidationAndSave(event));
                });

                const backButton = form.querySelector('[data-multistep-back-step]');
                if (backButton) {
                    backButton.addEventListener('click', async () => {
                        const previousStepId = backButton.dataset.multistepBackStep;
                        if (previousStepId) await this._runNavigation(async () => {
                            if (await this._saveStepDraft(form)) await this.loadStep(formName, previousStepId, true);
                        });
                    });
                }
            }

            // Initialize remote autocomplete inputs rendered in this step
            this._initAutocompleteFields();

            // Initialize conditional field visibility from server-provided map
            this._initConditionalVisibility(visibilityConditions);
            this._initChoiceHeadings();

            // Initialize conditional field requirement from server-provided map
            this._initConditionalRequirement(requirementConditions);

            const isInitialStep = this._hasShownStep === false;
            this.formName = formName;
            this.stepId = stepId;
            this._hasShownStep = true;
            if (form) this._initFieldValidation(form, json.validateOnBlur === true);
            if (holder) this._dispatchStepShown(holder, form, isInitialStep);

            if (scrollToForm && form) this._focusStep(form);

            // init cleditor if needed
            window.setTimeout(() => {
                if (window.$ && $.fn?.cleditor) {
                    $(this.wrapper).find("textarea.formsimple-wysiwyg").cleditor({
                        width: '100%',
                        controls: 'bold italic underline bullets numbering outdent indent image link icon size color highlight pastetext',
                        bodyStyle: 'font: 11px  Arial, Helvetica, sans-serif;'
                    });
                }
            }, 100);
        } catch (err) {
            console.warn('Failed to load step:', err);
            await this.showGlobalErr({});
        }
    }

    /**
     * Dispose widgets before removing a step, including Dropzone inputs appended to the document body.
     * @param {HTMLElement} holder - Container of the step being removed.
     */
    _disposeStep(holder) {
        this._cancelFieldValidation();
        this._invalidFields.clear();
        this._fieldErrorDetails.clear();
        this.visibilityConditions.clear();
        this.choiceGroups.clear();
        this.requirementUpdates.clear();
        formTooltip.dispose(holder);
        holder.querySelectorAll('.wjdropzone').forEach(element => {
            const dropzone = element.dropzone;
            if (!dropzone) return;

            // Teardown must not run file-removal callbacks or alter saved upload metadata.
            dropzone.off();
            dropzone.destroy();
        });
    }

    /**
     * Focus and reveal a newly rendered step after navigation.
     * The step header is preferred so assistive technology announces the new context.
     * @param {HTMLFormElement} form - Newly rendered step form.
     */
    _focusStep(form) {
        const firstControl = form.querySelector('input:not([type="hidden"]):not([disabled]), select:not([disabled]), textarea:not([disabled]), button:not([disabled]), a[href]');
        const focusTarget = form.querySelector('.step-header') || firstControl || form;
        const needsTemporaryTabIndex = focusTarget.matches('input, select, textarea, button, a[href], [tabindex]') === false;

        if (needsTemporaryTabIndex) focusTarget.setAttribute('tabindex', '-1');
        focusTarget.focus({ preventScroll: true });
        if (needsTemporaryTabIndex) {
            focusTarget.addEventListener('blur', () => focusTarget.removeAttribute('tabindex'), { once: true });
        }

        form.scrollIntoView({ behavior: this._prefersReducedMotion() ? 'auto' : 'smooth', block: 'start' });
    }

    /** @returns {boolean} true when the user requested reduced motion. */
    _prefersReducedMotion() {
        return typeof window.matchMedia === 'function' && window.matchMedia('(prefers-reduced-motion: reduce)').matches;
    }

    /**
     * Restore confirmed or draft values for this step, including explicit empty selections.
     * @param {HTMLFormElement} form - Currently rendered step form.
     * @param {Object<string,string|string[]>} savedValues - Scalar values or selected options keyed by logical field ID.
     * @param {Object<string,Object>} savedFiles - Dropzone metadata keyed by logical field ID.
     */
    _restoreStepValues(form, savedValues, savedFiles) {
        const controls = Array.from(form.querySelectorAll('input, textarea, select'));

        Object.entries(savedValues).forEach(([fieldId, rawValue]) => {
            const matchingControls = controls.filter(control => {
                const grouped = control.type === 'checkbox' || control.type === 'radio';
                const domKey = grouped ? (control.name || control.id) : (control.id || control.name);
                return domKey && this._toLogicalFieldId(domKey) === fieldId;
            });

            const groupedControls = matchingControls.filter(control => control.type === 'checkbox' || control.type === 'radio');
            if (groupedControls.length > 0) {
                const selectedValues = this._getSavedGroupValues(rawValue, groupedControls);
                groupedControls.forEach(control => { control.checked = selectedValues.includes(control.value); });
                return;
            }

            matchingControls.forEach(control => {
                if (control.type === 'select-multiple' && Array.isArray(rawValue)) {
                    const selectedValues = new Set(rawValue);
                    for (const option of control.options) option.selected = selectedValues.has(option.value);
                } else if (control.type !== 'file') {
                    control.value = rawValue == null ? '' : String(rawValue);
                }
            });
        });

        Object.entries(savedFiles).forEach(([fieldId, fileMetadata]) => {
            const dropzoneId = this._toDomFieldId(fieldId) + '-dropzone';
            const dropzone = Array.from(form.querySelectorAll('.wjdropzone')).find(element => element.id === dropzoneId);
            if (!dropzone) return;

            const uploadedObjectsInfo = dropzone.querySelector('input.uploadedObjectsInfo');
            if (uploadedObjectsInfo) uploadedObjectsInfo.value = JSON.stringify(fileMetadata);
        });
    }

    /**
     * Convert the session representation of a radio/checkbox value back to selected options.
     * @param {string|string[]|null|undefined} rawValue - Saved scalar value or exact selected options.
     * @param {HTMLInputElement[]} controls - Controls belonging to the group.
     * @returns {string[]} selected option values.
     */
    _getSavedGroupValues(rawValue, controls) {
        if (Array.isArray(rawValue)) return rawValue.map(value => String(value));

        const value = rawValue == null ? '' : String(rawValue);
        if (value === '') return [];
        if (controls.some(control => control.value === value)) return [value];
        return value.split(',');
    }

    /** Notify public-page integrations that a form step is available in the DOM.
     *
     * @param {HTMLElement} stepElement - Element containing the rendered step.
     * @param {HTMLFormElement|null} form - Form element rendered for the step.
     * @param {boolean} isInitialStep - Whether this is the first rendered step.
     */
    _dispatchStepShown(stepElement, form, isInitialStep) {
        const detail = {
            wrapper: this.wrapper,
            stepElement,
            form,
            formName: this.formName,
            stepId: this.stepId,
            language: this.language,
            domIdPrefix: this.domIdPrefix,
            isInitialStep
        };

        window.dispatchEvent(new CustomEvent('WJ.multistepForm.stepShown', { detail }));
    }

    /**
     * Bind remote autocomplete inputs using the standard data-ac-* attributes.
     * The jQuery UI JavaScript dependency is loaded only when the current step contains such a field.
     * @returns {Promise<void>} Resolves after initialization, or after skipping absent inputs or a failed dependency load.
     */
    async _initAutocompleteFields() {
        const inputs = Array.from(this.wrapper.querySelectorAll('input.form-control[data-ac-url]'));
        if (inputs.length === 0) return;

        try {
            await this._ensureAutocompleteAssets();
        } catch (error) {
            console.warn('Failed to initialize autocomplete:', error);
            return;
        }

        inputs.forEach(input => {
            if (input.dataset.acInitialized === 'true' || input.isConnected === false || this.wrapper.contains(input) === false) return;

            const $input = $(input);
            const minLength = Number.parseInt(input.dataset.acMinLength || '1', 10);
            const maxRows = Number.parseInt(input.dataset.acMaxRows || '30', 10);
            const openOnFocus = input.dataset.acSelect === 'true';
            const sourceUrl = input.dataset.acUrl;

            $input.autocomplete({
                appendTo: this.wrapper,
                source: (request, response) => {
                    const url = new URL(sourceUrl, window.location.origin);
                    url.searchParams.set('form-name', this.formName);
                    url.searchParams.set('term', request.term === '*' ? '%' : request.term);

                    fetch(url.toString(), {
                        method: 'GET',
                        headers: {
                            'Accept': 'application/json',
                            'X-CSRF-Token': this.csrf
                        }
                    })
                    .then(result => result.ok ? result.json() : [])
                    .then(options => response(Array.isArray(options) ? options.slice(0, maxRows) : []))
                    .catch(() => response([]));
                },
                delay: 800,
                minLength: Number.isNaN(minLength) ? 1 : minLength,
                select: (event, ui) => {
                    if (event.isDefaultPrevented() || !this.wrapper.contains(input)) return;
                    // jQuery UI assigns the value silently. Notify dependent conditions of the actual choice.
                    const fieldId = this._controlFieldId(input);
                    input.value = ui.item.value;
                    input.dispatchEvent(new Event('change', { bubbles: true }));
                    if (!this._isControlUnavailable(input) && this._hasValue(input.value)) this._resolveFieldError(fieldId, 'suggestion');
                    return false;
                },
                open: () => $input.autocomplete('widget').outerWidth($input.outerWidth()),
                position: { my: 'left top+2', at: 'left bottom', collision: 'flipfit' }
            });

            const autocompleteInstance = $input.autocomplete('instance');
            autocompleteInstance.liveRegion.appendTo(this.wrapper);

            input.dataset.acInitialized = 'true';

            if (openOnFocus) {
                $input.on('focus.multistepAutocomplete', () => {
                    window.setTimeout(() => $input.autocomplete('search', '*'), 50);
                });
            }
        });
    }

    /**
     * Load jQuery UI autocomplete once per page.
     * @returns {Promise<void>} Resolves when autocomplete is available; rejects when jQuery is missing or loading fails.
     */
    _ensureAutocompleteAssets() {
        if (window.$ && typeof $.fn?.autocomplete === 'function') return Promise.resolve();
        if (!window.$) return Promise.reject(new Error('jQuery is not available.'));

        if (!autocompleteAssetsPromise) {
            autocompleteAssetsPromise = new Promise((resolve, reject) => {
                const script = document.createElement('script');
                script.src = '/components/_common/javascript/jqui/jquery-ui-core.min.js';
                script.dataset.multistepAutocomplete = 'true';
                script.onload = () => typeof $.fn?.autocomplete === 'function' ? resolve() : reject(new Error('Autocomplete is not available.'));
                script.onerror = () => reject(new Error('Could not load autocomplete assets.'));
                document.head.appendChild(script);
            });
        }

        return autocompleteAssetsPromise;
    }

    /**
     * Resolve missing choices locally, independently of optional text validation.
     * @param {HTMLFormElement} form - Currently rendered step form.
     * @param {boolean} validateOnBlur - Enable server checks for text controls.
     */
    _initFieldValidation(form, validateOnBlur) {
        form.addEventListener('change', event => {
            const input = event.target;
            const fieldId = this._controlFieldId(input);
            this._cancelFieldValidation(fieldId);
            if (!input.matches('select, input[type="checkbox"], input[type="radio"]') || this._isControlUnavailable(input)) return;
            this._resolveSelectionError(fieldId, input.selectedOptions);
        });
        if (!validateOnBlur) return;
        form.addEventListener('input', event => this._cancelFieldValidation(this._controlFieldId(event.target)));
        form.addEventListener('focusout', event => {
            const input = event.target;
            if (!input.matches('input, textarea') || input.matches(':disabled') || input.readOnly) return;
            if (!['text', 'search', 'email', 'url', 'tel', 'password', 'number', 'date', 'datetime-local', 'month', 'week', 'time', 'textarea'].includes(input.type)) return;
            if (input.matches('.formsimple-wysiwyg, .captcha, [name="wjcaptcha"], [name="g-recaptcha-response"]')) return;
            if (input.closest('.wjdropzone, .form-group-captcha, .g-recaptcha, .cleditorMain')) return;
            if (input.getClientRects().length === 0 || this._isFieldHidden(input.closest('.form-group') || input.parentElement)) return;
            this._validateFieldOnBlur(form, input);
        });
    }

    /** Cancel requests whose values or step context are no longer current. */
    _cancelFieldValidation(fieldId) {
        if (fieldId !== undefined) {
            this._fieldValidationRequests.get(fieldId)?.abort();
            this._fieldValidationRequests.delete(fieldId);
            return;
        }
        this._fieldValidationRequests.forEach(controller => controller.abort());
        this._fieldValidationRequests.clear();
    }

    /**
     * Validate one field without changing saved values, focus, or navigation.
     * @param {HTMLFormElement} form - Form containing the field.
     * @param {HTMLInputElement|HTMLTextAreaElement} input - Control that lost focus.
     * @returns {Promise<void>} Resolves after displaying a current response or ignoring a stale one.
     */
    async _validateFieldOnBlur(form, input) {
        if (this._isNavigating) return;
        const fieldId = this._toLogicalFieldId(input.id || input.name);
        if (!fieldId) return;

        this._cancelFieldValidation(fieldId);
        const controller = new AbortController();
        this._fieldValidationRequests.set(fieldId, controller);
        const value = input.value;
        const url = new URL('/rest/v1/multistep-form/validate-field', window.location.origin);
        url.searchParams.set('form-name', this.formName);
        url.searchParams.set('step-id', this.stepId);
        url.searchParams.set('field-id', fieldId);
        url.searchParams.set('language', this.language || '');

        try {
            const response = await fetch(url.toString(), {
                method: 'POST',
                headers: {
                    'Content-Type': 'application/json',
                    'Accept': 'application/json',
                    'X-Requested-With': 'XMLHttpRequest',
                    'X-CSRF-Token': this.csrf
                },
                body: JSON.stringify({ [fieldId]: value }),
                signal: controller.signal
            });
            const result = await response.json();
            if (controller.signal.aborted || this._isNavigating || !this.wrapper.contains(form)) return;
            if (value !== input.value || !form.contains(input)) return;
            if (response.ok && result.fieldErrors) {
                this._showFieldError(fieldId, result.fieldErrors[fieldId] || '', result.fieldErrorDetails?.[fieldId]);
            } else if (response.status === 400 && result.err_msg) {
                this._showFieldError(fieldId, result.err_msg);
            }
        } catch (error) {
            if (error.name !== 'AbortError') console.warn('Failed to validate form field:', error);
        } finally {
            if (this._fieldValidationRequests.get(fieldId) === controller) this._fieldValidationRequests.delete(fieldId);
        }
    }

    /**
     * Prepare empty live regions before asynchronous validation can update them.
     * @param {HTMLFormElement} form - Currently rendered step form.
     */
    _initFieldErrors(form) {
        form.querySelectorAll('.cs-error').forEach((container, index) => {
            if (!container.id) container.id = `${this.wrapper.id}-error-${index}`;
            container.setAttribute('aria-live', 'polite');
            container.setAttribute('aria-atomic', 'true');
        });
    }

    /** A restored radio must meet the same conditions as a direct selection. */
    _resolveSelectionError(fieldId, choices) {
        if (!this._fieldErrorDetails.has(fieldId)) return;
        const filled = Array.from(choices || this._getFieldElements(fieldId)).some(option => (option.selected || option.checked)
            && !option.closest('[hidden]') && !this._isControlUnavailable(option) && this._hasValue(option.value));
        if (filled) this._resolveFieldError(fieldId, 'selection');
    }

    /** A local choice proves presence. Only a fresh autocomplete suggestion confirms membership. */
    _resolveFieldError(fieldId, reason) {
        const detail = this._fieldErrorDetails.get(fieldId);
        if (!detail) return;
        if (detail.type === 'invalidOption' && reason === 'suggestion') {
            this._showFieldError(fieldId, '');
        } else if (reason === 'optional' && ['required', 'format'].includes(detail.type) && !this._hasValue(this._getFieldValue(fieldId))) {
            // The server skips format rules for empty optional fields.
            this._showFieldError(fieldId, '');
        } else if (detail.type === 'required') {
            this._showFieldError(fieldId, detail.remaining || '', { type: 'format' });
        }
    }

    /**
     * Render or clear field errors and update the associated controls' accessible state.
     * @param {string} fieldId - Logical field identifier.
     * @param {string} errorMessage - Localized messages separated by newlines, or empty to clear.
     * @param {{type: string, remaining?: string}} [detail] - Server reason and any independent format errors.
     */
    _showFieldError(fieldId, errorMessage, detail) {
        const inputs = this._getFieldElements(fieldId);
        const group = this.choiceGroups.get(inputs[0]);
        if (group && group.lastVisibleIndex < 0) errorMessage = '';
        if (errorMessage && detail) this._fieldErrorDetails.set(fieldId, detail);
        else this._fieldErrorDetails.delete(fieldId);
        const containers = this.wrapper.getElementsByClassName('cs-error-' + this._toDomFieldId(fieldId));
        if (group) this._placeRadioError(group, errorMessage ? containers : null);
        inputs.forEach(input => {
            if (!group && containers[0]) this._replaceDescription(input, containers[0].id);
            input.setAttribute('aria-invalid', errorMessage ? 'true' : 'false');
            if (errorMessage) this._invalidFields.add(input);
            else this._invalidFields.delete(input);
        });
        for (const container of containers) {
            if (group && container !== group.activeError) continue;
            container.innerHTML = errorMessage
                ? `<ul class="mf-error-list">${String(errorMessage).split('\n').map(message => `<li>${message}</li>`).join('')}</ul>`
                : '';
        }
    }

    /** Replace one description, preserving the field's other hints, headings and errors. */
    _replaceDescription(input, descriptionId, previousId) {
        const descriptions = new Set((input.getAttribute('aria-describedby') || '').split(/\s+/).filter(Boolean));
        descriptions.delete(previousId);
        if (descriptionId) descriptions.add(descriptionId);
        if (descriptions.size) input.setAttribute('aria-describedby', [...descriptions].join(' '));
        else input.removeAttribute('aria-describedby');
    }

    /** Standalone radios have one error slot per option. A custom template may share a single slot. */
    _placeRadioError(group, containers) {
        const previous = group.activeError;
        const index = containers?.length === 1 ? 0 : group.lastVisibleIndex;
        const target = containers?.[index];
        if (previous === target) return;
        if (previous) {
            if (target) target.replaceChildren(...previous.childNodes);
            else previous.replaceChildren();
        }
        group.inputs.forEach(input => this._replaceDescription(input, target?.id, previous?.id));
        group.activeError = target;
    }

    /** Focus and reveal the first visible error in this form's document order after submission. */
    _focusFirstError() {
        const firstError = Array.from(this.wrapper.querySelectorAll('.alert-danger, .cs-error'))
            .find(element => element.textContent.trim() && element.getClientRects().length > 0
                && window.getComputedStyle(element).visibility !== 'hidden');
        if (!firstError) return;

        if (!firstError.hasAttribute('tabindex')) firstError.setAttribute('tabindex', '-1');
        firstError.focus({ preventScroll: true });
        firstError.scrollIntoView({ behavior: this._prefersReducedMotion() ? 'auto' : 'smooth', block: 'start' });
    }

    /**
     * Collect step values, synchronizing rich text and retaining empty draft selections.
     * @param {HTMLFormElement} form - Current step form.
     * @param {boolean} [includeHidden=false] - Preserve hidden fields and disabled choices in drafts.
     * @returns {{result: Object<string, string|string[]>, draftValues: Object<string, string|string[]>, stepFieldIds: Set<string>}} Answers (or a full Back draft), hidden edits and all current-step identifiers.
     */
    _collectStepValues(form, includeHidden = false) {
        form.querySelectorAll('textarea.formsimple-wysiwyg').forEach(area => {
            const editor = window.$ ? $(area).data('cleditor') : null;
            if (editor && !editor.sourceMode()) editor.updateTextArea();
        });
        const result = {};
        const draftValues = {};
        const stepFieldIds = new Set();
        form.querySelectorAll('input, textarea, select').forEach(el => {
            if (el.type === 'file' || el.classList.contains('uploadedObjectsInfo')) return;
            const conditional = el.closest('.mf-visibility-animated');
            const draft = includeHidden || (conditional !== null && this._isFieldHidden(conditional));
            if (draft && (el.matches('.captcha, [name="wjcaptcha"], [name="wjcaptcha1"], [name="g-recaptcha-response"]') || el.closest('.form-group-captcha, .g-recaptcha'))) return;

            // Checkbox/radio options of a group share one name but have unique ids
            // (id="${id}-${value}"), so collect them by name to keep grouped values
            // together. Other fields are matched by id after the NAME->ID change, with
            // a name fallback for id-less elements (e.g. the multiupload dropzone inputs).
            const isGrouped = el.type === 'checkbox' || el.type === 'radio';
            const key = this._controlFieldId(el);
            if (!key) return;
            stepFieldIds.add(key);
            if (!draft && this._isControlUnavailable(el)) return;
            const values = draft && !includeHidden ? draftValues : result;
            if (el.type === 'select-multiple') {
                values[key] = this._getMultiSelectValues(el, draft);
                return;
            }
            if (isGrouped) {
                if (draft && !Object.hasOwn(values, key)) values[key] = [];
                if (!el.checked) return;
            }
            const value = draft ? el.value : this._trimFieldValue(key, el.value);
            if (Object.hasOwn(values, key)) {
                if (Array.isArray(values[key])) {
                    values[key].push(value);
                } else {
                    values[key] = [values[key], value];
                }
            } else {
                values[key] = value;
            }
        });
        // A visible radio selection takes precedence over hidden siblings with the same name.
        for (const key of Object.keys(draftValues)) {
            if (Object.hasOwn(result, key)) delete draftValues[key];
        }
        return { result, draftValues, stepFieldIds };
    }

    /**
     * Save all current values before navigating back, without triggering field validation or CAPTCHA.
     * @param {HTMLFormElement} form - Current step form.
     * @returns {Promise<boolean>} Whether the draft was saved and navigation may continue.
     */
    async _saveStepDraft(form) {
        const url = new URL('/rest/v1/multistep-form/save-draft', window.location.origin);
        url.searchParams.set('form-name', this.formName);
        url.searchParams.set('step-id', this.stepId);
        url.searchParams.set('language', this.language || '');
        try {
            const response = await fetch(url.toString(), {
                method: 'POST',
                headers: {
                    'Content-Type': 'application/json',
                    'Accept': 'application/json',
                    'X-Requested-With': 'XMLHttpRequest',
                    'X-CSRF-Token': this.csrf
                },
                body: JSON.stringify(this._collectStepValues(form, true).result)
            });
            const result = await response.json();
            if (response.ok && result.success === true) return true;
            await this.showGlobalErr(result);
        } catch (error) {
            console.warn('Failed to save step draft:', error);
            await this.showGlobalErr({});
        }
        return false;
    }

    /**
     * Validates and submits visible values using the existing form action.
     * @param {SubmitEvent} event - The submit event from the step form.
     * @returns {Promise<void>} Resolves after handling submission and any subsequent navigation.
     */
    async doValidationAndSave(event) {
        event.preventDefault();
        this._cancelFieldValidation();
        const form = event.currentTarget;

        // Generate reCaptcha V3 token only for an actual submission.
        const recaptchaInput = form.querySelector('input[name="g-recaptcha-response"][data-type="V3"]');
        if (recaptchaInput && window.grecaptcha && typeof window.wjFormSubmit === 'function') {
            await new Promise((resolve) => {
                window.wjFormSubmit(form, resolve, recaptchaInput);
            });
        }

        const url = new URL(form.getAttribute('action'), window.location.origin);
        url.searchParams.set('language', this.language || '');
        const { result, draftValues, stepFieldIds } = this._collectStepValues(form);
        // Only a server that identifies a non-final step needs the hidden edits for a later return.
        const sendDraft = this.lastStep === false && Object.keys(draftValues).length > 0;

        try {
            const resp = await fetch(url.toString(), {
                method: 'POST',
                headers: {
                    'Content-Type': 'application/json',
                    'Accept': 'application/json',
                    'X-Requested-With': 'XMLHttpRequest',
                    'X-CSRF-Token': this.csrf
                },
                body: JSON.stringify(sendDraft ? { ...result, draftValues } : result)
            });

            const text = await resp.text();
            let parsed;
            try { parsed = JSON.parse(text); } catch (_) { parsed = { raw: text }; }

            if (parsed.errorStepId && String(parsed.errorStepId) !== String(this.stepId)) {
                if (!await this._saveStepDraft(form)) return;
                await this.loadStep(this.formName, parsed.errorStepId);
                if (String(this.stepId) !== String(parsed.errorStepId)) return;
            }
            if (resp.ok === true) {
                if (!parsed.fieldErrors || Object.keys(parsed.fieldErrors).length === 0) {
                    // Replace this step's cache, including fields cleared or hidden after going back.
                    stepFieldIds.forEach(key => { delete this.submittedValues[key]; });
                    Object.assign(this.submittedValues, result);
                }
                await this.postSaveAction(parsed);
            } else {
                if (this._showForwardContent(parsed.errorHtml, 'multistep-error-container')) return;
                const errRedirect = parsed.err_redirect || null;
                if (errRedirect) {
                    window.location.href = errRedirect;
                    return;
                }
                if (parsed.end_try === true) {
                    const holder = this.wrapper.querySelector('.multistepStepContent');
                    if (holder) {
                        this._disposeStep(holder);
                        holder.replaceChildren();
                    }
                }
                await this.showGlobalErr(parsed);
            }
        } catch (err) {
            console.error('Network/JS error submitting form', err);
            await this.showGlobalErr({});
        }
    }

    /**
     * Show a global success alert with a message.
     * @param {string} [message] - Message to display as HTML; defaults to the configured success message when empty.
     * @returns {Promise<void>} Resolves after the UI is updated.
     */
    async showGlobalSuccess(message) {
        const successMsg = message || this.successMessage;
        const success = this.wrapper.querySelector('div.alert.alert-success');
        if (!success) return;
        success.style.display = '';
        const p = success.querySelector('p');
        if (p) p.innerHTML = `<span>${successMsg}</span>`;
    }

    /**
     * Show a global error alert using a structured response.
     * @param {Object} response - Server response containing error details.
     * @param {string} [response.err_msg] - Human-readable error message.
     * @returns {Promise<void>} Resolves after the UI is updated.
     */
    async showGlobalErr(response) {
        const errorMsg = response.err_msg || this.errorMessage;
        const danger = this.wrapper.querySelector('div.alert.alert-danger');
        if (!danger) return;
        danger.style.display = '';
        const p = danger.querySelector('p');
        if (p) p.textContent = this.errorMessage;
        const ul = danger.querySelector('ul');
        if (ul) ul.innerHTML = `<li><span>${errorMsg}</span></li>`;
        this._focusFirstError();
    }

    /**
     * Hide and clear any field/global error messages in the UI.
     */
    hideErrors() {
        this._fieldErrorDetails.clear();
        this.wrapper.querySelectorAll('div.cs-error').forEach(container => { container.textContent = ''; });
        this._invalidFields.forEach(input => {
            const group = this.choiceGroups.get(input);
            if (group?.activeError) this._placeRadioError(group, null);
            input.setAttribute('aria-invalid', 'false');
        });
        this._invalidFields.clear();
        const danger = this.wrapper.querySelector('div.alert.alert-danger');
        if (danger) {
            const ul = danger.querySelector('ul');
            if (ul) ul.innerHTML = '';
            danger.style.display = 'none';
        }
    }

    /** Grouped options have a shared name and distinct DOM IDs. */
    _controlFieldId(control) {
        const useName = control.type === 'checkbox' || control.type === 'radio' || control.name === 'g-recaptcha-response';
        return this._toLogicalFieldId(useName ? (control.name || control.id) : (control.id || control.name));
    }

    /**
     * Map a logical form item ID to the ID/name rendered for this form instance.
     * @param {string} logicalId - Unprefixed form item identifier.
     * @returns {string} Instance-specific DOM identifier.
     */
    _toDomFieldId(logicalId) {
        if (!logicalId || !this.domIdPrefix) return logicalId;
        return this.domIdPrefix + logicalId;
    }

    /**
     * Map an instance-specific DOM ID/name back to its logical form item ID.
     * @param {string} domId - Rendered form item identifier.
     * @returns {string} Unprefixed logical identifier.
     */
    _toLogicalFieldId(domId) {
        if (!domId || !this.domIdPrefix || !domId.startsWith(this.domIdPrefix)) return domId;
        return domId.substring(this.domIdPrefix.length);
    }

    /**
     * Find DOM elements belonging to a logical form item ID.
     * @param {string} logicalId - Unprefixed form item identifier.
     * @returns {NodeListOf<Element>} Matching form controls.
     */
    _getFieldElements(logicalId) {
        const domId = this._toDomFieldId(logicalId);
        return this.wrapper.querySelectorAll(`[name="${domId}"], [id="${domId}"]`);
    }

    /** Link standalone options by name, including radios separated by other fields or columns. */
    _initChoiceHeadings() {
        const { groups, sharedHeadings } = initChoiceGroups(this.wrapper);
        for (const group of groups) {
            const { heading, inputs, mark } = group;
            group.defaultRequired = !mark.hidden;
            group.requirements = new Array(inputs.length);
            if (heading) {
                heading.id = `mf-heading-${heading.dataset.mfHeading}`;
                heading.classList.add('mf-visibility-animated');
                if (group.checkboxPeers) group.descriptionId = heading.id;
            }
            inputs.forEach(input => {
                this.choiceGroups.set(this._controlWrapper(input), group);
                if (input.type === 'radio') this.choiceGroups.set(input, group);
                if (heading) {
                    const hint = input.getAttribute('aria-describedby') || '';
                    input.setAttribute('aria-describedby', `${heading.id} ${hint}`.trim());
                }
            });
            this._syncChoiceGroup(group, false);
        }
        for (const peers of sharedHeadings) this._syncCheckboxHeadings(peers);
    }

    /** Checkboxes with matching text and links share the first visible heading but keep their own required marks. */
    _syncCheckboxHeadings(peers) {
        const first = peers.find(group => !this._isFieldHidden(this._controlWrapper(group.checkbox)));
        const descriptionId = first?.heading.id;
        for (const group of peers) {
            this._setFieldVisibility(group.heading, group === first, false);
            if (group.descriptionId !== descriptionId) {
                group.inputs.forEach(input => this._replaceDescription(input, descriptionId, group.descriptionId));
                group.descriptionId = descriptionId;
            }
        }
    }

    /** Keep the marker on the heading or first visible option and the error on the last visible one. */
    _syncChoiceGroup(group, animate) {
        const { inputs, heading, mark } = group;
        // Evaluate all visible options together before releasing a shared error.
        const visible = inputs.map(input => !this._isFieldHidden(this._controlWrapper(input)));
        const groupRequired = visible.some((isVisible, index) => {
            if (!isVisible) return false;
            const conditions = group.requirements[index];
            return conditions ? this._conditionsMet(conditions) : group.defaultRequired;
        });
        if (!mark.hidden && !groupRequired) this._releaseRequirement(inputs[0]);
        mark.hidden = !groupRequired;

        const firstVisible = inputs[visible.indexOf(true)];
        group.lastVisibleIndex = visible.lastIndexOf(true);
        inputs.forEach((input, index) => {
            const required = groupRequired && visible[index];
            if (required) input.dataset.requirementRequired = 'true';
            else delete input.dataset.requirementRequired;
            if (input.type === 'checkbox' || input.hasAttribute('aria-required')) {
                input.setAttribute('aria-required', String(required));
            }
        });

        if (group.activeError && firstVisible) {
            this._placeRadioError(group, this.wrapper.getElementsByClassName('cs-error-' + firstVisible.name));
        }
        if (group.checkboxPeers) return;
        if (heading) {
            this._setFieldVisibility(heading, Boolean(firstVisible), animate);
        } else if (firstVisible) {
            placeChoiceMark(mark, firstVisible);
        }
    }

    /**
     * Resolve a field wrapper (.form-group) by itemFormId.
     * Supports standard inputs as well as label-only rows rendered without inputs.
     * @param {string} target - Form item identifier, optionally followed by the individual radio's :index.
     * @returns {HTMLElement|null} Matched field wrapper or null.
     */
    _resolveFieldWrapper(target) {
        if (!target) return null;

        const [itemFormId, radioIndex] = target.split(':');
        const domId = this._toDomFieldId(itemFormId);
        if (radioIndex !== undefined) {
            const radio = this.wrapper.querySelectorAll(`input[type="radio"][name="${domId}"]`)[radioIndex];
            return radio ? radio.closest('.form-check, .form-group') || radio.parentElement : null;
        }
        const input = this.wrapper.querySelector(`[name="${domId}"], [id="${domId}"]`);
        if (input) return this._controlWrapper(input);

        const label = this.wrapper.querySelector(`label[for="${domId}"]`);
        if (label) return label.closest('.form-group') || label.parentElement;

        return null;
    }

    /** Observe same-step answers used by either kind of condition. */
    _onConditionChange(fieldId, update) {
        this._getFieldElements(fieldId).forEach(el => {
            const eventType = (el.type === 'checkbox' || el.type === 'radio') ? 'change' : 'input';
            el.addEventListener(eventType, update);
            if (el.matches('select, input[data-ac-url]')) el.addEventListener('change', update);
        });
    }

    /**
     * Initialize conditional visibility for fields in the current step.
     * Individual radio targets include the option index within their shared field name.
     * Attaches change listeners to referenced fields on the same step.
     * Conditions are evaluated in order using the preceding condition's AND/OR join operator.
     * @param {Object<string, {conditions: MultistepFormCondition[], hidden: boolean}>} visibilityConditionsMap - Conditions and initial hidden state keyed by target.
     */
    _initConditionalVisibility(visibilityConditionsMap) {
        // Clear conditions from any previous step
        this.visibilityConditions.clear();

        if (!visibilityConditionsMap || Object.keys(visibilityConditionsMap).length === 0) return;

        // One change may hide one option and reveal another in the same group.
        const dependents = new Map();
        for (const [itemFormId, entry] of Object.entries(visibilityConditionsMap)) {
            const conditions = entry.conditions;
            if (!Array.isArray(conditions) || conditions.length === 0) continue;

            const field = this._resolveFieldWrapper(itemFormId);
            if (!field) continue;

            // Mark as animation-capable for CSS transitions
            field.classList.add('mf-visibility-animated');

            // Apply server-side hidden state for cross-step conditions
            if (entry.hidden) {
                this._setFieldVisibility(field, false, false);
            }

            this.visibilityConditions.set(field, { fieldId: itemFormId.split(':')[0], conditions });
            conditions.forEach(({ fieldId }) => {
                if (!fieldId) return;
                if (!dependents.has(fieldId)) dependents.set(fieldId, new Set());
                dependents.get(fieldId).add(field);
            });
        }
        dependents.forEach((fields, fieldId) => this._onConditionChange(fieldId, () => this._updateVisibility(fields)));
        this._updateVisibility(this.visibilityConditions.keys());
    }

    /** Reconcile group errors only after all options affected by the same input have settled. */
    _updateVisibility(fields) {
        const changed = new Map();
        for (const field of fields) this._evaluateConditions(field, changed);
        for (const [fieldId, field] of changed) {
            const group = this.choiceGroups.get(field);
            if (group) {
                this._syncChoiceGroup(group, true);
                if (group.checkboxPeers) this._syncCheckboxHeadings(group.checkboxPeers);
                // Revealing a checked radio does not fire a change event on it.
                if (group.inputs[0].type === 'radio') this._resolveSelectionError(fieldId, group.inputs);
            }
            if (!this._isFieldHidden(field)) continue;
            const controls = Array.from(this._getFieldElements(fieldId));
            if (controls.every(control => this._isFieldHidden(this._controlWrapper(control)))) {
                this._cancelFieldValidation(fieldId);
                if (controls.some(control => this._invalidFields.has(control))) this._showFieldError(fieldId, '');
            }
        }
        if (changed.size) this.requirementUpdates.forEach(update => update());
    }

    /**
     * Evaluate all conditions for a conditional field and show/hide it.
     * @param {HTMLElement} field - The field wrapper element controlled by the conditions.
     * @param {Map<string, HTMLElement>} changed - One changed wrapper per logical field.
     * @param {Set<HTMLElement>} [active] - Wrappers already being evaluated in this dependency chain.
     */
    _evaluateConditions(field, changed, active = new Set()) {
        const { fieldId: targetId, conditions } = this.visibilityConditions.get(field);
        const allMet = this._conditionsMet(conditions);
        const wasVisible = !this._isFieldHidden(field);
        this._setFieldVisibility(field, allMet, true);

        // Visibility can change the effective answer without firing an input or change event.
        if (wasVisible !== allMet) {
            changed.set(targetId, field);
            active.add(field);
            this.visibilityConditions.forEach(({ conditions: rules }, target) => {
                if (!active.has(target) && rules.some(rule => rule.fieldId === targetId)) {
                    this._evaluateConditions(target, changed, active);
                }
            });
            active.delete(field);
        }
    }

    /**
     * Initialize conditional requirement for fields in the current step.
     * @param {Object<string, {conditions: MultistepFormCondition[], required: boolean}>} requirementConditionsMap - Rules keyed by field ID or field ID:index for individual radios.
     */
    _initConditionalRequirement(requirementConditionsMap) {
        for (const [target, { conditions }] of Object.entries(requirementConditionsMap)) {
            if (!Array.isArray(conditions) || conditions.length === 0) continue;

            const [itemFormId, index] = target.split(':');
            const field = this._resolveFieldWrapper(itemFormId);
            if (!field) continue;

            const group = this.choiceGroups.get(field);
            if (group) {
                // Checkboxes and older step responses have one rule for the whole field.
                if (index === undefined) group.requirements.fill(conditions);
                else group.requirements[index] = conditions;
            }

            if (!this.requirementUpdates.has(itemFormId)) {
                this.requirementUpdates.set(itemFormId, group
                    ? () => this._syncChoiceGroup(group, false)
                    : () => this._setFieldRequired(field, this._conditionsMet(conditions)));
            }
            const update = this.requirementUpdates.get(itemFormId);
            for (const { fieldId } of conditions) {
                if (fieldId) this._onConditionChange(fieldId, update);
            }
        }
        this.requirementUpdates.forEach(update => update());
    }

    /**
     * Evaluate visibility and requirement rules in the same order as the server.
     * @param {MultistepFormCondition[]} conditions - Ordered comparisons joined by the preceding condition's AND/OR operator.
     * @returns {boolean} Whether the combined condition is met.
     */
    _conditionsMet(conditions) {
        let combinedResult = null;
        let prevJoinOperator = 'AND';

        for (const cond of conditions) {
            const fieldId = cond.fieldId;
            const operator = cond.operator || 'equals';
            const requiredValue = cond.value || '';
            const caseInsensitive = cond.caseInsensitive === true;
            if (!fieldId) continue;

            const currentValue = this._getFieldValue(fieldId);
            const met = this._evaluateOperator(operator, currentValue, requiredValue, caseInsensitive);

            if (combinedResult === null) {
                combinedResult = met;
            } else if (prevJoinOperator === 'OR') {
                // Use joinOperator from the PREVIOUS condition (postfix operator)
                combinedResult = combinedResult || met;
            } else {
                combinedResult = combinedResult && met;
            }
            prevJoinOperator = cond.joinOperator || 'AND';
        }

        return combinedResult ?? true;
    }

    /**
     * Set field visibility with optional fade/scale animation.
     * Hidden fields are marked so they are skipped during submit.
     * @param {HTMLElement} field - The field wrapper element (.form-group).
     * @param {boolean} visible - Whether the field should be visible.
     * @param {boolean} [animate=true] - Whether to animate the transition.
     */
    _setFieldVisibility(field, visible, animate = true) {
        if (!field) return;

        const transitionDurationMs = 260;
        const shouldAnimate = animate && this._prefersReducedMotion() === false;
        const currentlyHidden = this._isFieldHidden(field);
        const fieldColumn = field.parentElement?.classList.contains('col') ? field.parentElement : null;
        const hideColumn = () => {
            // The first option may share its column with a still-visible heading.
            if (fieldColumn && Array.from(fieldColumn.children).every(child => child.tagName === 'TEMPLATE' || this._isFieldHidden(child))) {
                fieldColumn.classList.add('mf-field-column-hidden');
            }
        };

        // Avoid replaying animations when visibility state has not changed.
        if (visible && !currentlyHidden) {
            fieldColumn?.classList.remove('mf-field-column-hidden');
            return;
        }
        if (!visible && currentlyHidden) {
            hideColumn();
            return;
        }

        if (field._visibilityTimeoutId) {
            window.clearTimeout(field._visibilityTimeoutId);
            field._visibilityTimeoutId = null;
        }

        if (visible) {
            fieldColumn?.classList.remove('mf-field-column-hidden');
            field.style.display = '';
            field.classList.remove('mf-hide', 'mf-collapsed', 'mf-hidden');

            if (!shouldAnimate) {
                field.classList.remove('mf-enter', 'mf-collapsed');
                field.style.maxHeight = '';
                return;
            }

            // Start from collapsed state and smoothly expand to content height.
            field.classList.add('mf-collapsed', 'mf-enter');
            field.style.maxHeight = '0px';
            field.getBoundingClientRect();

            const targetHeight = field.scrollHeight;
            field.style.maxHeight = `${targetHeight}px`;

            window.requestAnimationFrame(() => {
                field.classList.remove('mf-collapsed', 'mf-enter');
            });

            field._visibilityTimeoutId = window.setTimeout(() => {
                field.style.maxHeight = '';
                if (field._visibilityTimeoutId) {
                    window.clearTimeout(field._visibilityTimeoutId);
                    field._visibilityTimeoutId = null;
                }
            }, transitionDurationMs);

            return;
        }

        if (!shouldAnimate || field.style.display === 'none') {
            field.style.display = 'none';
            field.classList.remove('mf-hide', 'mf-enter');
            field.classList.add('mf-collapsed');
            field.style.maxHeight = '0px';
            hideColumn();
            return;
        }

        // Animate collapse so following fields move up smoothly.
        const currentHeight = field.scrollHeight;
        field.style.maxHeight = `${currentHeight}px`;
        field.getBoundingClientRect();

        field.classList.remove('mf-enter');
        field.classList.add('mf-hide', 'mf-collapsed');
        field.style.maxHeight = '0px';

        const finishHide = () => {
            field.style.display = 'none';
            field.classList.remove('mf-hide');
            field.classList.add('mf-hidden');
            field.style.maxHeight = '0px';
            hideColumn();
            if (field._visibilityTimeoutId) {
                window.clearTimeout(field._visibilityTimeoutId);
                field._visibilityTimeoutId = null;
            }
        };

        field._visibilityTimeoutId = window.setTimeout(finishHide, transitionDurationMs);
    }

    /** A radio option can have its own visibility wrapper inside the group. */
    _controlWrapper(control) {
        return control.closest('.mf-visibility-animated, .form-group') || control.parentElement;
    }

    /** Submission and conditions ignore hidden controls and disabled selections. */
    _isControlUnavailable(control) {
        if (control.matches(':disabled')) return true;
        if (control.type === 'select-one' && control.selectedOptions[0]?.matches(':disabled')) return true;
        return this._isFieldHidden(this._controlWrapper(control));
    }

    /** Drafts retain selected options even when the option or its optgroup is disabled. */
    _getMultiSelectValues(select, includeDisabled = false) {
        return Array.from(select.selectedOptions)
            .filter(option => includeDisabled || !option.matches(':disabled'))
            .map(option => option.value);
    }

    /**
     * Determine whether a field should be treated as hidden.
     * @param {HTMLElement|null} field - The field wrapper element, if present.
     * @returns {boolean} true if missing, hidden, or in a collapsed transition state.
     */
    _isFieldHidden(field) {
        if (!field) return true;
        return field.style.display === 'none' || field.classList.contains('mf-hide')
            || (field.classList.contains('mf-collapsed') && !field.classList.contains('mf-enter'));
    }

    /** Clear obsolete validation only when the entire field becomes optional. */
    _releaseRequirement(control) {
        const fieldId = this._controlFieldId(control);
        if (!this._hasValue(this._getFieldValue(fieldId))) {
            this._cancelFieldValidation(fieldId);
        }
        this._resolveFieldError(fieldId, 'optional');
    }

    /**
     * Set or remove the required state on a field's inputs and update the label.
     * @param {HTMLElement} field - The field wrapper element (.form-group).
     * @param {boolean} required - Whether the field should be required.
     */
    _setFieldRequired(field, required) {
        const inputs = field.querySelectorAll('input, select, textarea');
        if (!required && inputs[0]?.dataset.requirementRequired === 'true') this._releaseRequirement(inputs[0]);
        if (this._isFieldHidden(field)) required = false;
        const label = field.querySelector('label');

        inputs.forEach(input => {
            if (required) {
                input.setAttribute('data-requirement-required', 'true'); //NOSONAR
            } else {
                input.removeAttribute('data-requirement-required'); //NOSONAR
            }
        });

        // Update visual indicator on label
        if (label) {
            const existingMark = label.querySelector('.requirement-mark');
            if (required) {
                const mark = existingMark || document.createElement('span');
                mark.className = 'requirement-mark';
                mark.textContent = ' * ';
                mark.style.color = 'red';
                if (!existingMark) {
                    label.appendChild(mark);
                } else if (label.lastChild !== mark) {
                    label.appendChild(mark);
                }
            } else if (existingMark) {
                existingMark.remove();
            }
        }
    }

    /**
     * Evaluate a single condition operator.
     * @param {string} operator - The operator (equals, not_equals, contains, not_contains, empty, not_empty, starts_with, ends_with).
     * @param {string} actualValue - The actual field value.
     * @param {string} requiredValue - The expected/required value.
     * @param {boolean} [caseInsensitive=false] - Whether text comparison should ignore case.
     * @returns {boolean} true if the condition is met.
     */
    _evaluateOperator(operator, actualValue, requiredValue, caseInsensitive = false) {
        if (actualValue == null) actualValue = '';
        if (requiredValue == null) requiredValue = '';

        if (caseInsensitive) {
            actualValue = String(actualValue).toLowerCase();
            requiredValue = String(requiredValue).toLowerCase();
        }

        switch (operator) {
            case 'not_equals':
                return actualValue !== requiredValue;
            case 'contains':
                return actualValue.includes(requiredValue);
            case 'not_contains':
                return !actualValue.includes(requiredValue);
            case 'empty':
                return actualValue === '';
            case 'not_empty':
                return actualValue !== '';
            case 'starts_with':
                return actualValue.startsWith(requiredValue)
            case 'ends_with':
                return actualValue.endsWith(requiredValue)
            case 'equals':
            default:
                return actualValue === requiredValue;
        }
    }

    /** Match Java String.trim(), which removes only characters up to U+0020. */
    _trimFieldValue(fieldId, value) {
        if (!this.trimFieldIds.has(fieldId)) return value;
        let start = 0;
        let end = value.length;
        while (start < end && value.charCodeAt(start) <= 32) start++;
        while (end > start && value.charCodeAt(end - 1) <= 32) end--;
        return value.slice(start, end);
    }

    /** Java Character.isWhitespace includes control separators and excludes non-breaking spaces. */
    _hasValue(value) {
        return /[^\p{Separator}\t-\r\u001C-\u001F]|[\u00A0\u2007\u202F]/u.test(value ?? '');
    }

    /** Skip blank choices just as MultistepFormsService.asArray does for conditions. */
    _joinConditionValues(values) {
        return values.filter(value => this._hasValue(value)).join(',');
    }

    /**
     * Get the current value of a form field by its name/id.
     * Handles radio buttons, checkboxes, and standard inputs.
     * @param {string} fieldId - The name or id of the field.
     * @returns {string} The current value of the field.
     */
    _getFieldValue(fieldId) {
        const domId = this._toDomFieldId(fieldId);

        // Check radio buttons first (radios share name, IDs are unique per option)
        const radios = this.wrapper.querySelectorAll(`input[type="radio"][name="${domId}"]`);
        if (radios.length > 0) {
            for (const radio of radios) {
                if (radio.checked && !this._isControlUnavailable(radio)) return radio.value;
            }
            return '';
        }

        // Check checkboxes (checkboxes share name, IDs are unique per option)
        const checkboxes = this.wrapper.querySelectorAll(`input[type="checkbox"][name="${domId}"]`);
        if (checkboxes.length > 0) {
            const checked = [];
            checkboxes.forEach(cb => { if (cb.checked && !this._isControlUnavailable(cb)) checked.push(cb.value); });
            return this._joinConditionValues(checked);
        }

        // Standard input/select/textarea
        const el = this.wrapper.querySelector(`[name="${domId}"], [id="${domId}"]`);
        if (el && this._isControlUnavailable(el)) return '';
        if (el?.type === 'select-multiple') return this._joinConditionValues(this._getMultiSelectValues(el));
        if (el) return this._trimFieldValue(fieldId, el.value || '');

        // Fallback to stored values from previous steps
        if (Object.hasOwn(this.submittedValues, fieldId)) {
            const val = this.submittedValues[fieldId];
            return Array.isArray(val) ? this._joinConditionValues(val) : (val || '');
        }
        return '';
    }

    /**
     * Replace the form with a managed result page and move focus to its content.
     * Embedded scripts run when jQuery is available.
     * @param {string|undefined} html - Rendered success or error page body.
     * @param {string} className - CSS class for the result container.
     * @returns {boolean} Whether non-blank content was displayed.
     */
    _showForwardContent(html, className) {
        if (typeof html !== 'string' || html.trim() === '') return false;
        this.hideErrors();
        const holder = this.wrapper.querySelector('.multistepStepContent');
        if (holder) {
            this._disposeStep(holder);
            holder.remove();
        }
        const content = document.createElement('div');
        content.className = className;
        content.tabIndex = -1;
        // jQuery executes embedded scripts only after the container is attached.
        this.wrapper.appendChild(content);
        if (window.$) {
            $(content).html(html);
        } else {
            content.innerHTML = html;
        }
        content.focus({ preventScroll: true });
        content.scrollIntoView({ behavior: this._prefersReducedMotion() ? 'auto' : 'smooth', block: 'start' });
        return true;
    }

    /**
     * Handle server response after a successful POST.
     * Redirects, displays field errors, loads the next step, or replaces the completed form with confirmation content.
     * Inline confirmation content receives focus and is scrolled into view; embedded scripts run when jQuery is available.
     * Missing or blank confirmation content uses the configured success message.
     * @param {Object} response - Parsed JSON from the server.
     * @param {string} [response.forward] - URL to redirect to on success.
     * @param {string} [response.thankYouHtml] - Managed page content to display when the form is complete.
     * @param {Object<string,string>} [response.fieldErrors] - Map of fieldName to error message(s).
     * @param {string} [response['form-name']] - Current form name.
     * @param {string|number} [response['step-id']] - Next step id; -1 means finished.
     * @returns {Promise<void>} Resolves after performing the required action.
     */
    async postSaveAction(response) {
        this.hideErrors();

        const forwardUrl = response.forward;
        if (forwardUrl) {
            window.location.href = forwardUrl;
            return;
        }

        const fieldErrors = response.fieldErrors || {};
        if (fieldErrors && Object.keys(fieldErrors).length > 0) {
            for (const [fieldName, errorMsg] of Object.entries(fieldErrors)) {
                this._showFieldError(fieldName, errorMsg, response.fieldErrorDetails?.[fieldName]);
            }
            this._focusFirstError();
            return;
        }

        const formName = response['form-name'];
        const stepId = response['step-id'];
        if (formName && (stepId !== undefined && stepId !== null)) {
            if (stepId === -1 || stepId === '-1') {
                if (this._showForwardContent(response.thankYouHtml, 'multistep-thankyou-container')) return;
                const holder = this.wrapper.querySelector('.multistepStepContent');
                if (holder) {
                    this._disposeStep(holder);
                    holder.remove();
                }
                await this.showGlobalSuccess();
            } else {
                const danger = this.wrapper.querySelector('div.alert.alert-danger');
                if (danger) danger.style.display = 'none';
                await this.loadStep(formName, stepId, true);
            }
        }
    }
}


/**
 * Manages accessible Bootstrap tooltips rendered by multistep forms.
 */
export class FormTooltip {

    static EVENT_NAMESPACE = '.wjFormTooltip';
    static INITIALIZED_ATTRIBUTE = 'data-wj-form-tooltip-initialized';
    static DESCRIPTION_ID_ATTRIBUTE = 'data-wj-form-tooltip-description-id';
    static TRIGGER_SELECTOR = ".popover-link[data-toggle='tooltip'], .popover-link[data-bs-toggle='tooltip']";
    static CONFIG = {
        trigger: 'hover focus',
        html: true,
        delay: { show: 0, hide: 150 }
    };

    /**
     * Initialize per-trigger tooltip state and bind the instance's Escape-key handler for later registration.
     */
    constructor() {
        this.adapters = new WeakMap();
        this.tooltipElements = new WeakMap();
        this.activationBindings = new WeakSet();
        this.nativeLifecycleBindings = new WeakSet();
        this.hoverBindings = new WeakSet();
        this.forcedHideTriggers = new WeakSet();
        this.escapeHandlerBound = false;
        this._hideActiveTooltips = this._hideActiveTooltips.bind(this);
    }

    /**
     * Return the native Bootstrap Tooltip class when available.
     * @returns {Function|null} Bootstrap Tooltip class.
     */
    _getNativeTooltipClass() {
        const Tooltip = window.bootstrap?.Tooltip;
        return typeof Tooltip === 'function' ? Tooltip : null;
    }

    /**
     * Return jQuery when its Bootstrap tooltip plugin is available.
     * @returns {Function|null} jQuery factory function, or null when the legacy plugin is unavailable.
     */
    _getLegacyTooltipJQuery() {
        const jQueryInstance = window.jQuery || window.$;
        if (!jQueryInstance || !jQueryInstance.fn || typeof jQueryInstance.fn.tooltip !== 'function') return null;
        return jQueryInstance;
    }

    /**
     * Resolve the Bootstrap tooltip currently associated with a trigger.
     * @param {HTMLElement} trigger - Tooltip trigger element.
     * @returns {HTMLElement|null} Generated tooltip element.
     */
    _getTooltipElement(trigger) {
        const rememberedTooltip = this.tooltipElements.get(trigger);
        if (rememberedTooltip?.isConnected) return rememberedTooltip;
        this.tooltipElements.delete(trigger);

        const stableDescriptionId = trigger.getAttribute(FormTooltip.DESCRIPTION_ID_ATTRIBUTE);
        const tooltipIds = (trigger.getAttribute('aria-describedby') || '').trim().split(/\s+/).filter(Boolean);
        for (const tooltipId of tooltipIds) {
            const tooltip = trigger.ownerDocument.getElementById(tooltipId);
            if (tooltipId !== stableDescriptionId && tooltip?.matches('.tooltip[role="tooltip"]')) return tooltip;
        }
        return null;
    }

    /**
     * Restore the field-specific description that must remain available before and after display.
     * @param {HTMLElement} trigger - Tooltip trigger element.
     */
    _restoreDescription(trigger) {
        const descriptionId = trigger.getAttribute(FormTooltip.DESCRIPTION_ID_ATTRIBUTE);
        if (descriptionId && trigger.ownerDocument.getElementById(descriptionId)) {
            trigger.setAttribute('aria-describedby', descriptionId);
        }
    }

    /**
     * Remember Bootstrap's generated visual tooltip before restoring the stable description relation.
     * @param {HTMLElement} trigger - Tooltip trigger element.
     */
    _captureTooltipElement(trigger) {
        const descriptionId = trigger.getAttribute(FormTooltip.DESCRIPTION_ID_ATTRIBUTE);
        const tooltipIds = (trigger.getAttribute('aria-describedby') || '').trim().split(/\s+/).filter(Boolean);
        for (const tooltipId of tooltipIds) {
            const tooltip = trigger.ownerDocument.getElementById(tooltipId);
            if (tooltipId !== descriptionId && tooltip?.matches('.tooltip[role="tooltip"]')) {
                this.tooltipElements.set(trigger, tooltip);
                break;
            }
        }
        this._restoreDescription(trigger);
    }

    /**
     * Check whether Bootstrap's generated tooltip is currently visible.
     * @param {HTMLElement|null} tooltip - Generated tooltip element.
     * @returns {boolean} True when the tooltip is rendered and visible.
     */
    _isTooltipVisible(tooltip) {
        if (!tooltip?.isConnected) return false;
        const style = tooltip.ownerDocument.defaultView.getComputedStyle(tooltip);
        return style.display !== 'none' && style.visibility !== 'hidden' && parseFloat(style.opacity || '1') > 0;
    }

    /**
     * Dispatch a native mouse transition consumed by both older and newer Bootstrap versions.
     * @param {HTMLElement} trigger - Tooltip trigger element.
     * @param {string} type - Mouse event type.
     * @param {EventTarget|null} relatedTarget - Element related to the transition.
     */
    _dispatchMouseTransition(trigger, type, relatedTarget) {
        const ownerDocument = trigger.ownerDocument;
        const view = ownerDocument.defaultView || window;
        let event;

        try {
            event = new view.MouseEvent(type, {
                bubbles: true,
                cancelable: true,
                relatedTarget
            });
        } catch (error) {
            event = ownerDocument.createEvent('MouseEvents');
            event.initMouseEvent(type, true, true, view, 0, 0, 0, 0, 0, false, false, false, false, 0, relatedTarget);
        }

        trigger.dispatchEvent(event);
    }

    /**
     * Keep an open tooltip visible while the pointer moves from its trigger to its content.
     * @param {HTMLElement} trigger - Tooltip trigger element.
     */
    _makeTooltipHoverable(trigger) {
        const tooltip = this._getTooltipElement(trigger);
        if (!tooltip) return;

        tooltip.classList.add('wj-form-tooltip-hoverable');
        tooltip.style.pointerEvents = 'auto';

        if (this.hoverBindings.has(tooltip)) return;

        tooltip.addEventListener('mouseenter', () => {
            this._dispatchMouseTransition(trigger, 'mouseover', tooltip);
        });
        tooltip.addEventListener('mouseleave', event => {
            this._dispatchMouseTransition(trigger, 'mouseout', event.relatedTarget || tooltip);
        });
        this.hoverBindings.add(tooltip);
    }

    /**
     * Prevent Bootstrap's delayed hide while the pointer is over the tooltip content.
     * @param {Event|jQuery.Event} event - Bootstrap hide event.
     * @param {HTMLElement} trigger - Tooltip trigger element.
     */
    _keepHoveredTooltipVisible(event, trigger) {
        if (this.forcedHideTriggers.has(trigger)) return;

        const tooltip = this._getTooltipElement(trigger);
        if (tooltip?.matches(':hover')) event.preventDefault();
    }

    /**
     * Check whether a key event should activate a non-native button.
     * @param {KeyboardEvent|jQuery.Event} event - Keyboard event.
     * @returns {boolean} True for Enter and Space.
     */
    _isActivationKey(event) {
        return event.key === 'Enter' || event.key === ' ' || event.key === 'Spacebar' || event.which === 13 || event.which === 32;
    }

    /**
     * Create a common adapter for native Bootstrap 5 and legacy jQuery tooltips.
     * @param {HTMLElement} trigger - Tooltip trigger element.
     * @returns {Object|null} Tooltip adapter or null when neither API is available.
     */
    _createAdapter(trigger) {
        const Tooltip = this._getNativeTooltipClass();
        if (Tooltip) {
            const instance = typeof Tooltip.getOrCreateInstance === 'function'
                ? Tooltip.getOrCreateInstance(trigger, FormTooltip.CONFIG)
                : (typeof Tooltip.getInstance === 'function' && Tooltip.getInstance(trigger)) || new Tooltip(trigger, FormTooltip.CONFIG);
            return {
                kind: 'native',
                show: () => instance.show(),
                hide: () => instance.hide(),
                dispose: () => instance.dispose()
            };
        }

        const jQueryInstance = this._getLegacyTooltipJQuery();
        if (!jQueryInstance) return null;

        const $trigger = jQueryInstance(trigger);
        $trigger.tooltip(FormTooltip.CONFIG);
        return {
            kind: 'jquery',
            $trigger,
            show: () => $trigger.tooltip('show'),
            hide: () => $trigger.tooltip('hide'),
            dispose: () => {
                try {
                    $trigger.tooltip('dispose');
                } catch (error) {
                    $trigger.tooltip('destroy');
                }
            }
        };
    }

    /**
     * Activate a tooltip through a non-native key press or a keyboard-generated native button click.
     * @param {KeyboardEvent|MouseEvent} event - Activation event.
     * @param {HTMLElement} trigger - Tooltip trigger element.
     */
    _activate(event, trigger) {
        const isNativeButton = trigger.tagName.toLowerCase() === 'button';
        const tooltip = this._getTooltipElement(trigger);

        if (isNativeButton) {
            if (event.type !== 'click' || event.detail !== 0 || this._isTooltipVisible(tooltip)) return;
            event.preventDefault();
            this.adapters.get(trigger)?.show();
            return;
        }

        if (trigger.getAttribute('role') !== 'button' || !this._isActivationKey(event)) return;

        event.preventDefault();
        if (!this._isTooltipVisible(tooltip)) this.adapters.get(trigger)?.show();
    }

    /**
     * Bind tooltip lifecycle events for either the native or jQuery Bootstrap API.
     * @param {HTMLElement} trigger - Tooltip trigger element.
     * @param {Object} adapter - Tooltip API adapter.
     */
    _bindLifecycle(trigger, adapter) {
        if (!this.activationBindings.has(trigger)) {
            trigger.addEventListener('keydown', event => this._activate(event, trigger));
            if (trigger.tagName.toLowerCase() === 'button') {
                trigger.addEventListener('click', event => this._activate(event, trigger));
            }
            this.activationBindings.add(trigger);
        }

        if (adapter.kind === 'native') {
            if (this.nativeLifecycleBindings.has(trigger)) return;
            const captureAndMakeHoverable = () => {
                this._captureTooltipElement(trigger);
                this._makeTooltipHoverable(trigger);
            };
            const restoreDescription = () => {
                this.tooltipElements.delete(trigger);
                this._restoreDescription(trigger);
            };
            trigger.addEventListener('inserted.bs.tooltip', captureAndMakeHoverable);
            trigger.addEventListener('shown.bs.tooltip', captureAndMakeHoverable);
            trigger.addEventListener('hide.bs.tooltip', event => this._keepHoveredTooltipVisible(event, trigger));
            trigger.addEventListener('hidden.bs.tooltip', restoreDescription);
            this.nativeLifecycleBindings.add(trigger);
            return;
        }

        adapter.$trigger.off(FormTooltip.EVENT_NAMESPACE)
            .on(`inserted.bs.tooltip${FormTooltip.EVENT_NAMESPACE} shown.bs.tooltip${FormTooltip.EVENT_NAMESPACE}`, () => {
                this._captureTooltipElement(trigger);
                this._makeTooltipHoverable(trigger);
            })
            .on(`hide.bs.tooltip${FormTooltip.EVENT_NAMESPACE}`, event => this._keepHoveredTooltipVisible(event, trigger))
            .on(`hidden.bs.tooltip${FormTooltip.EVENT_NAMESPACE}`, () => {
                this.tooltipElements.delete(trigger);
                this._restoreDescription(trigger);
            });
    }

    /**
     * Initialize one form tooltip trigger.
     * @param {HTMLElement} trigger - Tooltip trigger element.
     * @returns {boolean} True when a supported Bootstrap tooltip API is available.
     */
    _initializeTrigger(trigger) {
        this._restoreDescription(trigger);
        const adapter = this._createAdapter(trigger);
        if (!adapter) return false;

        this.adapters.set(trigger, adapter);
        trigger.setAttribute(FormTooltip.INITIALIZED_ATTRIBUTE, 'true');
        trigger.classList.add('wj-form-tooltip-trigger');
        this._bindLifecycle(trigger, adapter);
        this._makeTooltipHoverable(trigger);
        return true;
    }

    /**
     * Dismiss every visible initialized form tooltip when Escape is pressed.
     * @param {KeyboardEvent} event - Captured keyboard event.
     */
    _hideActiveTooltips(event) {
        const isEscape = event.key === 'Escape' || event.key === 'Esc' || event.which === 27;
        if (!isEscape) return;

        const activeTriggers = [];
        document.querySelectorAll(FormTooltip.TRIGGER_SELECTOR).forEach(trigger => {
            if (trigger.getAttribute(FormTooltip.INITIALIZED_ATTRIBUTE) !== 'true') return;
            const tooltip = this._getTooltipElement(trigger);
            if (tooltip?.getAttribute('role') === 'tooltip' && this._isTooltipVisible(tooltip)) activeTriggers.push(trigger);
        });

        if (activeTriggers.length === 0) return;

        event.preventDefault();
        event.stopPropagation();
        activeTriggers.forEach(trigger => {
            this.forcedHideTriggers.add(trigger);
            try {
                this.adapters.get(trigger)?.hide();
            } catch (error) {
                console.warn('Failed to hide form tooltip:', error);
            } finally {
                this.forcedHideTriggers.delete(trigger);
            }
        });
    }

    /**
     * Initialize accessible Bootstrap tooltips below the supplied root.
     * @param {Document|Element|jQuery} [root=document] - Root to scan.
     * @returns {boolean} True when the Bootstrap tooltip plugin is available.
     */
    init(root = document) {
        const rootElement = root?.jquery ? root[0] : root;
        if (!rootElement) return false;

        const triggers = [];
        if (rootElement.matches?.(FormTooltip.TRIGGER_SELECTOR)) triggers.push(rootElement);
        triggers.push(...rootElement.querySelectorAll(FormTooltip.TRIGGER_SELECTOR));

        let tooltipApiAvailable = Boolean(this._getNativeTooltipClass() || this._getLegacyTooltipJQuery());
        triggers.forEach(trigger => {
            try {
                tooltipApiAvailable = this._initializeTrigger(trigger) || tooltipApiAvailable;
            } catch (error) {
                console.warn('Failed to initialize form tooltip:', error);
            }
        });

        if (tooltipApiAvailable && !this.escapeHandlerBound) {
            document.addEventListener('keydown', this._hideActiveTooltips, true);
            this.escapeHandlerBound = true;
        }

        return tooltipApiAvailable;
    }

    /**
     * Dispose initialized Bootstrap tooltip instances below the supplied root before its DOM is replaced.
     * @param {Document|Element|jQuery} [root=document] - Root containing tooltip triggers.
     */
    dispose(root = document) {
        const rootElement = root?.jquery ? root[0] : root;
        if (!rootElement) return;

        const triggers = [];
        if (rootElement.matches?.(FormTooltip.TRIGGER_SELECTOR)) triggers.push(rootElement);
        triggers.push(...rootElement.querySelectorAll(FormTooltip.TRIGGER_SELECTOR));

        triggers.forEach(trigger => {
            const adapter = this.adapters.get(trigger);
            try {
                adapter?.dispose?.();
            } catch (error) {
                console.warn('Failed to dispose form tooltip:', error);
            }
            this.adapters.delete(trigger);
            this.tooltipElements.delete(trigger);
        });
    }
}

export const formTooltip = new FormTooltip();

window.WebJETFormTooltip = window.WebJETFormTooltip || {};
window.WebJETFormTooltip.init = root => formTooltip.init(root);
window.WebJETFormTooltip.dispose = root => formTooltip.dispose(root);
