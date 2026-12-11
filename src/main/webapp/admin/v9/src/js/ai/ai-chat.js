import $ from 'jquery';
import { initChatReferences } from './chat-references';
import { emptyTokenUsage, sumTokenUsage } from './ai-token-usage';
import { AiChatTransport } from './ai-chat-transport';
import { createdEntityLinks, formatWriteOutcome } from './ai-tool-transport';
import { splitChatResponse } from './ai-response-parser';
import { HtmlPreview } from './html-preview';
import { chatRequestId, chatAttachmentUrl, fetchChatAttachment, historyText } from './chat-history-api';
import { setChatTooltip, initChatTooltips, disposeChatTooltips } from './chat-tooltips';

/**
 * A reusable AI conversation that keeps its history while its view is unmounted.
 * Hosts can supply request context, composer controls and additional answer or toolbar actions.
 */
export class AiChat {

    constructor(options) {
        this.options = options || {};
        this.assistant = this.options.assistant;
        this.state = this._initialState();
        this.messageViews = new Map();
        this.toolbarView = {};
        this.toolbarEndView = {};
        this.mounted = false;
        this._build();
    }

    _initialState() {
        return {
            messages: [], usage: emptyTokenUsage, draft: "", attachments: [], conversationId: null, pending: null, needsNewChat: false,
            threadId: null, revision: null, serverBusy: false, readOnlyReason: null,
            scrollTop: 0, followLatest: true, notice: null, confirmation: null, disposed: false
        };
    }

    _build() {
        this.$root = $('<div class="ai-chat"></div>');
        this.element = this.$root[0];
        this.$toolbar = $('<div class="ai-chat-toolbar"></div>');
        this.$toolbarActions = $('<div class="ai-chat-toolbar-actions"></div>');
        this.$toolbarTitle = $('<strong class="ai-chat-toolbar-title" hidden></strong>');
        this.$toolbarEndActions = $('<div class="ai-chat-toolbar-end-actions"></div>');
        this.$toolbar.append(this.$toolbarActions, this.$toolbarTitle, this.$toolbarEndActions);
        this.$history = $('<div class="ai-chat-history" role="log" aria-live="polite" aria-relevant="additions text" tabindex="0"></div>')
            .attr("aria-label", this._text("conversation"));
        this.$empty = $('<div class="ai-chat-empty"></div>').text(this._text("empty"));
        this.$history.append(this.$empty).on("scroll", () => this._saveScroll());

        const $composer = $('<div class="ai-chat-composer"></div>');
        const $composerPanel = $('<div class="ai-chat-composer-panel"></div>');
        this.$attachments = $('<div class="ai-chat-attachments" role="list"></div>').hide();
        this.attachmentUrls = new Map();
        this.attachmentRequests = new Map();
        this.$notice = $('<div class="ai-chat-notice" role="status"></div>');
        this.$confirmation = $('<div class="ai-chat-confirmation" role="group"></div>').hide();
        this.renderedConfirmation = null;
        this.$input = $('<textarea class="form-control ai-chat-input" rows="2"></textarea>')
            .attr({ "aria-label": this._text("message"), placeholder: this._text("placeholder") });
        this.$input.on("input", () => {
            this.state.draft = this.$input.val();
            this._resizeInput();
            this._updateSendButton();
        });
        this.highlights = $('<div class="ai-chat-highlights" aria-hidden="true"></div>')[0];
        this.references = initChatReferences(this.$input[0], this.highlights, $composerPanel[0], this.assistant.assistantId, this._text.bind(this));
        this.$input.on("keydown", event => {
            if (event.key === "Enter" && !event.shiftKey && !event.originalEvent?.isComposing && event.keyCode !== 229) {
                event.preventDefault();
                this._sendDraft();
            }
        });
        const $composerActions = $('<div class="ai-chat-composer-actions"></div>');
        if (this.options.showAttachment) {
            this.$fileInput = $('<input type="file" multiple hidden>')
                .attr('accept', '.png,.jpg,.jpeg,.webp,.pdf,.docx,.xlsx,.pptx,.txt,.md,.csv,.tsv,.json,.xml,.html,.htm,.css,.js,.java,.sql,.yaml,.yml,.log')
                .on('change', () => {
                    this._addAttachments(this.$fileInput[0].files);
                    this.$fileInput.val('');
                });
            this.$attachmentButton = this._iconButton(WJ.translate("datatables.upload.uploadFile.js"), "plus", "btn-ai-chat-attach")
                .on('click', () => this.$fileInput[0].click());
            $composerActions.append(this.$attachmentButton, this.$fileInput);
            this.$input.on('paste', event => {
                const files = event.originalEvent?.clipboardData?.files;
                if (files?.length && this._canAttach()) {
                    event.preventDefault();
                    this._addAttachments(files);
                }
            });
        }
        this.$tokenUsage = this._iconButton(this._text("tokenUsageTitle"), "gauge", "btn-outline-secondary ai-chat-token-usage")
            .attr("data-bs-animation", "false")
            .on("inserted.bs.tooltip", () => this._renderTokenPreview())
            .on("click", event => {
                event.currentTarget.focus();
                window.bootstrap.Tooltip.getInstance(event.currentTarget)?.show();
            });
        $composerActions.append(this.$tokenUsage);
        this.$composerControls = $('<div class="ai-chat-composer-controls"></div>');
        this.$send = this._iconButton(this._text("send"), "arrow-up", "btn-primary")
            .addClass("btn-ai-chat-send").on("click", () => this._sendDraft());
        this.$stop = this._iconButton(this._text("stop"), "player-stop-filled", "btn-primary")
            .addClass("btn-ai-chat-stop").on("click", () => {
                this.stop();
                this.$input[0].focus({ preventScroll: true });
            });
        $composerActions.append(this.$composerControls, this.$stop, this.$send);
        this.$input.on('scroll', () => { this.highlights.scrollTop = this.$input[0].scrollTop; });
        const $draft = $('<div class="ai-chat-draft"></div>').append(this.highlights, this.$input);
        $composerPanel.append(this.$attachments, $draft, $composerActions);
        if (this.options.showAttachment) {
            $composerPanel.append('<div class="ai-chat-drop-overlay" aria-hidden="true"><i class="ti ti-upload"></i></div>');
        }
        $composer.append(this.$notice, this.$confirmation);
        if (this.options.getInputLabel) {
            this.$source = $('<details class="ai-chat-source small mb-1"><summary></summary><pre></pre></details>')
                .on('toggle', () => this._updateInputSource(true));
            $composer.append(this.$source).on('focusout', event => {
                if (!event.currentTarget.contains(event.relatedTarget)) this.$source.prop('open', false);
            });
        }
        this.$noSource = $('<div class="small mb-1"></div>').text(this._text("sourceNone"));
        $composer.append(this.$noSource, $composerPanel);
        // The transcript is aria-busy during generation. Announce the current step outside it.
        this.$planProgress = $('<span class="visually-hidden" role="status"></span>');
        this.$root.append(this.$toolbar, this.$history, this.$planProgress, $composer);
    }

    isPending() {
        return this.state.pending != null;
    }

    /**
     * Restores saved messages while preserving a newer draft and files from a rejected delivery.
     * The host validates the field context before passing history to this conversation.
     * @param {object} detail Server thread metadata and ordered messages.
     * @returns {boolean} Whether history was applied; an active or disposed conversation is left unchanged.
     */
    restoreHistory(detail) {
        const state = this.state;
        if (state.pending || state.disposed) return false;

        // A rejected request is absent from server history. Keep its input available for correction or resending.
        const unsaved = state.messages.at(-1);
        const rejected = unsaved?.inputData?.requestId && !detail.messages.some(message => message.requestId === unsaved.inputData.requestId);
        if (rejected && !state.draft.trim()) state.draft = unsaved.userPrompt || '';
        if (rejected && !state.attachments.length) {
            state.attachments = (unsaved.inputData.files || []).map(file => ({ file, name: file.name, size: file.size, mediaType: file.type }));
        }

        this.threadInfo = detail.thread;
        state.threadId = detail.thread.id;
        state.revision = detail.thread.revision;
        state.serverBusy = detail.thread.busy;
        state.readOnlyReason = null;
        if (this.deletionRequested) state.readOnlyReason = historyText('deletePending');
        else if (!detail.thread.canContinue) state.readOnlyReason = historyText(detail.thread.unavailableReason);
        state.notice = rejected ? unsaved.error : null;
        if (detail.thread.deletionError) state.notice = historyText(detail.thread.deletionError);

        // Saved attempts use server IDs and retry metadata; local request snapshots are no longer needed.
        const questions = new Map(detail.messages.filter(message => message.role === 'user').map(message => [message.id, message.text]));
        state.usage = detail.messages.filter(message => message.role === 'assistant').reduce(sumTokenUsage, emptyTokenUsage);
        // Only the latest reply can be retried, so attempts for a turn are consecutive.
        state.messages = detail.messages.filter((message, index, messages) => message.role !== 'assistant'
            || !message.turnId || message.turnId !== messages[index + 1]?.turnId).map(message => {
            let error = null;
            if (message.status === 'error') {
                if (message.errorCategory === 'TOKEN_LIMIT_REACHED') error = WJ.translate('components.ai_assistants.token_limit.reached.js');
                else if (message.errorCategory === 'TOOL_LIMIT_REACHED') error = WJ.translate('components.ai.tools.limit.js');
                else if (message.errorCategory === 'INVALID_TOOL_STEP') error = WJ.translate('components.ai.tools.invalidStep.js');
                else if (message.errorCategory === 'PROMPT_INJECTION_BLOCKED') error = historyText('promptInjectionBlocked');
                else error = historyText(message.errorCategory === 'ATTACHMENT_INVALID' ? 'attachmentUnreadable' : 'generationFailed');
            }
            const restored = { ...message, confirmed: true,
                toolWriteStatus: message.writeOutcomes?.map(formatWriteOutcome).join('\n'),
                userPrompt: questions.get(message.turnId),
                error,
                retryable: message.retryable ?? (message.errorCategory === 'ATTACHMENT_INVALID' ? false : null)
            };
            // Keep the user's tree selection if a history refresh returns the same pending folder question.
            if (this.folderPicker?.message.id && this.folderPicker.message.id === message.id) {
                return Object.assign(this.folderPicker.message, restored);
            }
            return restored;
        });
        this.refresh();
        return true;
    }

    /** Mounts this conversation in a host element and restores its draft and scroll position. */
    mount(container) {
        if (this.state.disposed) return;
        if (container?.nodeType !== 1) throw new TypeError("AI chat requires a container element.");
        this.unmount();
        container.appendChild(this.element);
        if (this.options.composerControls) this.$composerControls.append(this.options.composerControls);
        this.mounted = true;
        if (this.options.showAttachment) {
            let dragDepth = 0;
            const resetDrag = () => {
                dragDepth = 0;
                this.$root.removeClass('ai-chat-drop-active');
            };
            this.$dropTarget = $(this.options.dropTarget || this.element);
            this.$dropTarget.on('dragenter.aiChatAttachments dragover.aiChatAttachments', event => {
                const transfer = event.originalEvent?.dataTransfer;
                if (!this._canAttach() || !Array.from(transfer?.types || []).includes('Files')) return;
                event.preventDefault();
                transfer.dropEffect = 'copy';
                if (event.type === 'dragenter') dragDepth++;
                this.$root.addClass('ai-chat-drop-active');
            }).on('dragleave.aiChatAttachments', () => {
                dragDepth = Math.max(0, dragDepth - 1);
                if (dragDepth === 0) resetDrag();
            }).on('dragend.aiChatAttachments', resetDrag).on('drop.aiChatAttachments', event => {
                resetDrag();
                if (!event.originalEvent?.dataTransfer?.files?.length) return;
                event.preventDefault();
                this._addAttachments(event.originalEvent.dataTransfer.files);
            });
        }
        this.refresh();
        this._resizeInput();
        this.$input[0].focus({ preventScroll: true });
    }

    /** Removes only this component's view; an unfinished response continues into its state. */
    unmount() {
        this.references.unmount();
        for (const view of this.messageViews.values()) view.parts.forEach(part => part.preview?.suspend());
        if (this.mounted) {
            this.state.draft = this.$input.val();
            this._saveScroll();
        }
        this._closeFolderPicker();
        this.$source?.prop('open', false);
        this.mounted = false;
        this.$dropTarget?.off('.aiChatAttachments');
        this.$dropTarget = null;
        this.$root.removeClass('ai-chat-drop-active');
        disposeChatTooltips(this.element);
        this.$root.detach();
    }

    /** Reflects state and host-supplied actions without notifying the host of a state change. */
    refresh() {
        if (!this.mounted || this.state.disposed) return;
        const state = this.state;
        const lastMessage = state.messages.at(-1);

        const toolbarActions = this.options.getToolbarActions?.() || [];
        this._renderActions(this.$toolbarActions, this.toolbarView, [
            ...toolbarActions.filter(action => action.position === "start"),
            { id: "new", label: this._text("new"), icon: "plus", run: () => this.newChat() },
            ...toolbarActions.filter(action => action.position !== "start" && action.position !== "end")
        ]);
        this._renderActions(this.$toolbarEndActions, this.toolbarEndView, toolbarActions.filter(action => action.position === "end"));
        const title = this.options.getTitle?.();
        this.$toolbarTitle.text(title || "").prop("hidden", !title);
        setChatTooltip(this.$toolbarTitle[0], title);
        this.$empty.toggle(state.messages.length === 0);
        if (this.folderPicker && this.folderPicker.message !== lastMessage) this._closeFolderPicker();
        for (const [message, view] of this.messageViews) {
            if (!state.messages.includes(message)) {
                view.parts.forEach(part => part.preview?.destroy());
                disposeChatTooltips(view.$article);
                view.$article.remove();
                this.messageViews.delete(message);
            }
        }
        let previousArticle = this.$empty[0];
        for (const message of state.messages) {
            let view = this.messageViews.get(message);
            if (view == null) {
                view = this._createMessage(message);
                this.messageViews.set(message, view);
            }
            const article = view.$article[0];
            if (previousArticle.nextElementSibling !== article) previousArticle.after(article);
            previousArticle = article;
            view.$label.text(message.role === "user" ? this._text("you") : this.assistant?.providerTitle || this.assistant?.description || "");
            this._updateMessageTime(message, view);
            this._renderMessageText(message, view);
            view.parts.forEach(part => part.preview?.resume());
            this._renderAttachments(view.$attachments, message.attachments || [], false);
            if (message.role === "assistant") this._updateAssistant(message, view, message === lastMessage);
        }
        this.$history.attr("aria-busy", state.pending != null ? "true" : "false");
        if (!state.pending) this.$planProgress.empty();
        const notice = state.notice || state.readOnlyReason || this.options.notice;
        this.$notice.text(notice || "").toggle(Boolean(notice));
        this._updateInputSource();
        this.$input.prop('disabled', Boolean(state.readOnlyReason));
        this._updateConfirmation();
        if (this.$input.val() !== state.draft) {
            this.$input.val(state.draft);
            this._resizeInput();
        }
        const usage = this._text("conversationTokens", this._formatTokens(state.usage.totalTokens));
        if (this.previewUsage !== state.usage) {
            this.$tokenUsage.attr("aria-label", usage);
            this.previewUsage = state.usage;
            this._renderTokenPreview();
        }
        this._updateSendButton();
        this._renderAttachments(this.$attachments, state.attachments, true);
        this._releaseAttachmentUrls();
        initChatTooltips(this.element);
        this._restoreScroll();
    }

    /** Reads the editor content only when the user expands its source. */
    _updateInputSource(readPreview = false) {
        const label = this.options.getInputLabel?.();
        this.$noSource.prop('hidden', Boolean(label || this.state.readOnlyReason));
        if (!this.$source) return;
        this.$source.prop('hidden', !label || Boolean(this.state.readOnlyReason));
        if (!label || this.state.readOnlyReason) return;
        this.$source.children('summary').text(label);
        if (!readPreview || !this.$source.prop('open')) return;
        let preview;
        try {
            const value = this.options.getInputData().inputValue ?? "";
            preview = typeof value === "string" ? value : JSON.stringify(value);
        } catch (error) {
            preview = error.message;
        }
        this.$source.children('pre').text(preview || this._text("sourceNone"));
    }

    /** Sends a new prompt, or retries the last failed/stopped answer with its original input. */
    async send(prompt, retryMessage = null, keepDraft = false) {
        const state = this.state;
        if (state.disposed || state.pending != null || state.needsNewChat || state.serverBusy || state.readOnlyReason
            || typeof prompt !== "string" || (!prompt.trim() && !state.attachments.length)) return;
        const attachments = keepDraft ? [] : state.attachments;
        if (!prompt.trim()) prompt = this._text('attachmentPrompt');
        if (retryMessage != null && (state.messages.at(-1) !== retryMessage || !this._canRetry(retryMessage))) return;

        // Capture editor input once. Retrying a local attempt must reuse what was sent, even if the field changed.
        let inputData;
        try {
            inputData = retryMessage ? { ...retryMessage.inputData } : {
                inputValue: "", inputValueType: "text", outputValueType: "text",
                ...this.options.getInputData?.(prompt), userPrompt: prompt,
                ...(attachments.length ? { files: attachments.map(item => item.file) } : {})
            };
        } catch (error) {
            state.notice = error.message || this._text("unavailable");
            this._changed();
            return;
        }
        if (state.conversationId) inputData.conversationId = state.conversationId;
        else delete inputData.conversationId;
        if (this.options.persistent) {
            // An unconfirmed delivery keeps its request ID for deduplication. Retrying a saved failure uses a new ID
            // and refers to the previous answer; the server restores that question's original input and attachments.
            inputData = retryMessage?.inputData?.persistentChat && !retryMessage.confirmed
                ? { ...retryMessage.inputData }
                : { persistentChat: true, threadId: state.threadId, revision: state.revision,
                    requestId: chatRequestId(), userPrompt: prompt, retryMessageId: retryMessage?.id || null,
                    ...(this.options.context ? { context: this.options.context, inputValue: inputData.inputValue,
                        inputIsSelectedTextInEditor: inputData.inputIsSelectedTextInEditor === true } : {}),
                    ...(retryMessage == null && attachments.length ? { files: attachments.map(item => item.file) } : {}) };
            state.threadId ||= inputData.requestId;
        }

        // A retry has its own delivery ID but occupies the same reply in the conversation.
        let message = retryMessage;
        if (message && this.options.persistent && message.confirmed) {
            message = { role: 'assistant', turnId: retryMessage.turnId, userPrompt: prompt };
            state.messages[state.messages.length - 1] = message;
        }
        if (message == null) {
            state.messages.push({ role: "user", text: prompt, created: Date.now(), attachments: [...attachments] });
            message = { role: "assistant", userPrompt: prompt };
            state.messages.push(message);
        }
        Object.assign(message, {
            text: "", status: "pending", created: Date.now(), totalTokens: null, error: null,
            errorCategory: null, providerStatusCode: null, retryable: null, toolWriteStatus: null, toolMayHaveSaved: false,
            toolCalls: [], writeOutcomes: [], activeTool: null, plan: null,
            inputData: { ...inputData }
        });
        if (retryMessage == null && !keepDraft) {
            state.draft = "";
            state.attachments = [];
        }
        state.notice = null;
        state.followLatest = true;

        const request = { message, transport: null };
        state.pending = request;
        // Late callbacks from a stopped or replaced request must not overwrite the current conversation state.
        const current = () => !state.disposed && state.pending === request;
        this._changed();
        if (!current()) return;
        try {
            request.transport = new AiChatTransport();
            const result = await request.transport.execute(this.assistant, inputData, {
                onUpdate: text => {
                    if (!current()) return;
                    message.text = text;
                    if (this.mounted) {
                        this._renderMessageText(message, this.messageViews.get(message));
                        this._restoreScroll();
                    }
                },
                onStatus: text => {
                    if (!current()) return;
                    state.notice = text;
                    this._changed();
                },
                onWrite: (status, mayHaveSaved, outcomes) => {
                    if (!current()) return;
                    message.toolWriteStatus = status;
                    message.toolMayHaveSaved = mayHaveSaved;
                    message.writeOutcomes = outcomes;
                    this.refresh();
                },
                onPlan: plan => {
                    if (!current()) return;
                    message.plan = plan;
                    this.refresh();
                },
                onToolActivity: (name, dispatched = true, stepSucceeded = false) => {
                    if (!current()) return;
                    if (name === null && dispatched) message.toolCalls = [...message.toolCalls, message.activeTool];
                    if (stepSucceeded) this._advancePlan(message);
                    message.activeTool = name;
                    this.refresh();
                },
                onMetadata: metadata => {
                    if (!current()) return;
                    state.threadId = metadata.threadId;
                    state.revision = metadata.revision;
                    message.id = metadata.messageId;
                    message.turnId = metadata.userMessageId || message.turnId;
                    this.options.onMetadata?.(this);
                },
                onDownload: percent => {
                    if (!current()) return;
                    state.notice = WJ.translate("components.ai_assistants.browser.downloadingModel.js", [percent == null ? "" : percent + "%"]);
                    this._changed();
                },
                onConfirm: (text, buttonText) => this._requestConfirmation(request, text, buttonText)
            });
            if (!current()) return;
            state.usage = sumTokenUsage(state.usage, result);
            message.confirmed = result.persisted === true;
            // Only a completed reply advances session continuation. Errors and stops retain the last good response.
            state.notice = null;
            message.errorCategory = result.errorCategory;
            message.providerStatusCode = result.providerStatusCode;
            message.retryable = message.toolMayHaveSaved ? false : result.retryable;
            if (result.stopped) message.status = "stopped";
            else if (result.success) {
                message.text = result.response ?? message.text;
                message.status = "complete";
                message.noToolAction = result.noToolAction;
                message.folderRequested = result.folderRequested;
                message.totalTokens = result.totalTokens;
                if (Array.isArray(result.attachments)) message.attachments = result.attachments;
                state.conversationId = result.conversationId || null;
            } else {
                message.status = "error";
                if (message.toolWriteStatus && !this.options.persistent) message.text = result.response || message.toolWriteStatus;
                message.error = result.errorText || this._text("unavailable");
                state.needsNewChat = !this.options.persistent && result.errorCategory === "INVALID_CONTINUATION";
            }
        } catch (error) {
            if (current()) {
                state.notice = null;
                message.status = "error";
                message.error = error.message || String(error);
            }
        } finally {
            request.transport?.dispose();
            if (current()) {
                state.pending = null;
                state.confirmation?.resolve(false);
                this._changed();
                this.options.onSettled?.(this);
            }
        }
    }

    /** Cancels the current turn while retaining the transcript and last successful context. */
    stop() {
        const request = this.state.pending;
        if (request == null) return;
        this.state.pending = null;
        request.message.status = "stopped";
        if (request.message.toolWriteStatus) {
            if (!this.options.persistent) request.message.text = request.message.toolWriteStatus;
            if (request.message.toolMayHaveSaved) request.message.retryable = false;
        }
        this.state.notice = null;
        this.state.confirmation?.resolve(false);
        request.transport?.cancel();
        request.transport?.dispose();
        this._changed();
        this.options.onSettled?.(this);
    }

    /** Clears this conversation in place so hosts can retain a reference to its state. */
    newChat() {
        if (this.state.disposed) return;
        if (this.options.onNewChat) { this.options.onNewChat(this); return; }
        this.stop();
        Object.assign(this.state, this._initialState());
        this.options.onReset?.(this);
        this._changed();
        if (this.mounted) this.$input[0].focus({ preventScroll: true });
    }

    /** Starts fresh after an invalid continuation, keeping the visible transcript and unsent prompt. */
    _restartConversation(message) {
        const state = this.state;
        if (state.disposed || state.pending != null || !state.needsNewChat || state.messages.at(-1) !== message) return;
        state.conversationId = null;
        delete message.inputData.conversationId;
        state.needsNewChat = false;
        if (!state.draft.trim() && !state.attachments.length) {
            state.draft = message.userPrompt;
            const question = state.messages[state.messages.indexOf(message) - 1];
            state.attachments = [...(question?.attachments || [])];
        }
        state.notice = this._text("restarted");
        this._changed();
        if (this.mounted) this.$input[0].focus({ preventScroll: true });
    }

    /** Cancels pending work and permanently removes the component. */
    destroy() {
        if (this.state.disposed) return;
        this.state.disposed = true;
        this.stop();
        this.unmount();
        for (const view of this.messageViews.values()) view.parts.forEach(part => part.preview?.destroy());
        // The host reuses these controls, including their picker data and event handlers.
        this.$composerControls.children().detach();
        this.$root.remove();
        this.messageViews.clear();
        Object.assign(this.state, this._initialState(), { disposed: true });
        this._releaseAttachmentUrls();
    }

    _changed() {
        this.options.onChange?.(this);
        this.refresh();
    }

    _requestConfirmation(request, text, buttonText) {
        return new Promise(resolve => {
            if (this.state.disposed || this.state.pending !== request) { resolve(false); return; }
            this.state.confirmation?.resolve(false);
            let settled = false;
            const confirmation = {
                text, buttonText,
                resolve: confirmed => {
                    if (settled) return;
                    settled = true;
                    if (this.state.confirmation === confirmation) {
                        this.state.confirmation = null;
                        this._changed();
                    }
                    resolve(Boolean(confirmed) && !this.state.disposed && this.state.pending === request);
                }
            };
            this.state.confirmation = confirmation;
            this._changed();
        });
    }

    _text(key, ...params) {
        return WJ.translate("components.ai_assistants.chat." + key + ".js", ...params);
    }

    _formatTokens(tokens) {
        return tokens.toLocaleString(window.userLng === "cz" ? "cs" : window.userLng || "sk");
    }

    _renderTokenPreview() {
        const button = this.$tokenUsage[0];
        const tooltip = button.ownerDocument.getElementById(button.getAttribute("aria-describedby"));
        if (!tooltip) return;
        const $body = $(tooltip).addClass("ai-chat-token-preview").find(".tooltip-inner").empty();
        const { totalTokens, tokenBreakdown } = this.state.usage;
        const $rows = $("<dl></dl>");
        $body.append($('<div class="ai-chat-token-title"></div>').text(this._text("tokenUsageTitle")), $rows);
        for (const [label, count] of [
            ["tokenUsageInput", tokenBreakdown?.inputTokens],
            ["tokenUsageOutput", tokenBreakdown?.outputTokens],
            ["tokenUsageTotal", totalTokens]
        ]) {
            const $value = $("<dd></dd>");
            if (count == null) {
                $value.append($('<span aria-hidden="true">—</span>'),
                    $('<span class="visually-hidden"></span>').text(this._text("tokenUsageUnavailable")));
            } else $value.text(this._formatTokens(count));
            $rows.append($("<div></div>").append($("<dt></dt>").text(this._text(label)), $value));
        }
        window.bootstrap.Tooltip.getInstance(button)?.update();
    }

    _button(label, icon, classes = "btn-outline-secondary btn-sm") {
        const $button = $('<button type="button" class="btn"></button>').addClass(classes);
        if (icon) $button.append($('<i aria-hidden="true"></i>').addClass("ti ti-" + icon), document.createTextNode(" "));
        return $button.append($("<span></span>").text(label));
    }

    _sendDraft() {
        this.send(this.state.draft);
        this.$input[0].focus({ preventScroll: true });
    }

    _iconButton(label, icon, classes) {
        const $button = this._button(label, icon, classes).addClass("ai-chat-icon-button");
        $button.find("span").addClass("visually-hidden");
        setChatTooltip($button[0], label);
        return $button;
    }

    _resizeInput() {
        const input = this.$input[0];
        input.style.height = "auto";
        input.style.height = input.scrollHeight + "px";

        this.references.highlight();
    }

    _updateSendButton() {
        if (!this._canAttach()) this.$root.removeClass('ai-chat-drop-active');
        this.$send.prop("disabled", this.state.pending != null || this.state.serverBusy || this.state.readOnlyReason
            || this.state.needsNewChat || (!this.state.draft.trim() && !this.state.attachments.length)).toggle(this.state.pending == null);
        this.$stop.toggle(this.state.pending != null);
        if (this.$attachmentButton) {
            this.$attachmentButton.prop('disabled', !this._canAttach());
            setChatTooltip(this.$attachmentButton[0], this.options.persistent || this.options.allowAttachments
                ? WJ.translate('datatables.upload.uploadFile.js') : this._text('attachmentsUnavailable'));
        }
        initChatTooltips(this.$send.add(this.$stop).add(this.$attachmentButton));
    }

    _canAttach() {
        return this.options.showAttachment && (this.options.persistent || this.options.allowAttachments) && !this.state.disposed
            && !this.state.pending && !this.state.serverBusy && !this.state.readOnlyReason && !this.state.needsNewChat;
    }

    /** Keeps selected files in this conversation until they are sent, removed or reset. */
    _addAttachments(files) {
        if (!this._canAttach()) return;
        const selected = Array.from(files || []);
        const all = [...this.state.attachments.map(item => item.file), ...selected];
        if (all.length > 5 || all.reduce((total, file) => total + file.size, 0) > 10 * 1024 * 1024) {
            this.state.notice = this._text('attachmentLimit');
        } else if (selected.some(file => !file.size || !/\.(png|jpe?g|webp|pdf|docx|xlsx|pptx|txt|md|csv|tsv|json|xml|html?|css|js|java|sql|ya?ml|log)$/i.test(file.name))) {
            this.state.notice = this._text('attachmentType');
        } else {
            this.state.attachments = [...this.state.attachments, ...selected.map(file => ({ file, name: file.name, size: file.size,
                mediaType: /\.jpe?g$/i.test(file.name) ? 'image/jpeg'
                    : /\.(png|webp)$/i.test(file.name) ? 'image/' + file.name.split('.').at(-1).toLowerCase() : 'application/octet-stream' }))];
            this.state.notice = null;
        }
        this._changed();
    }

    _attachmentUrl(attachment) {
        if (attachment.file) {
            if (!['image/png', 'image/jpeg', 'image/webp'].includes(attachment.mediaType)
                || !/\.(png|jpe?g|webp)$/i.test(attachment.name)) return null;
            if (!this.attachmentUrls.has(attachment.file) && typeof URL.createObjectURL === 'function') {
                this.attachmentUrls.set(attachment.file, URL.createObjectURL(attachment.file.slice(0, attachment.file.size, attachment.mediaType)));
            }
            return this.attachmentUrls.get(attachment.file);
        }
        // Saved attachments are served exclusively by the owner-scoped chat API.
        return chatAttachmentUrl(attachment);
    }

    _renderAttachments($container, attachments, editable) {
        if ($container[0].attachmentItems === attachments && $container[0].attachmentEditable === this._canAttach()) return;
        $container[0].attachmentItems = attachments;
        $container[0].attachmentEditable = this._canAttach();
        disposeChatTooltips($container);
        $container.empty().toggle(attachments.length > 0);
        for (const attachment of attachments) {
            const $item = $('<div class="ai-chat-attachment" role="listitem"></div>');
            const url = this._attachmentUrl(attachment);
            const saved = url && !attachment.file;
            let $label;
            if (saved) {
                $label = $('<button type="button" class="ai-chat-attachment-link"></button>')
                    .on('click', () => this.downloadAttachment(attachment, $label));
            } else {
                $label = url ? $('<a target="_blank" rel="noopener"></a>').attr('href', url) : $('<span></span>');
            }
            if (url && attachment.mediaType?.startsWith('image/')) {
                const $image = $('<img alt="" class="ai-chat-attachment-preview">');
                $label.append($image);
                if (saved) {
                    this._loadAttachment(attachment).then(blobUrl => $image.attr('src', blobUrl))
                        .catch(error => this._attachmentError(error));
                } else $image.attr('src', url);
            } else $label.append($('<i class="ti ti-file-text ai-chat-file-icon" aria-hidden="true"></i>'));
            $label.append($('<span></span>').text(attachment.name));
            $item.append($label);
            if (saved) {
                const label = this._text('downloadAttachment', attachment.name);
                const $download = this._iconButton(label, 'download', 'btn-outline-secondary')
                    .addClass('ai-chat-attachment-download').on('click', () => this.downloadAttachment(attachment, $download));
                $item.append($download);
            }
            if (editable) {
                $item.append(this._iconButton(this._text('removeAttachment', attachment.name), 'x', 'btn-outline-secondary')
                    .prop('disabled', !this._canAttach()).on('click', () => {
                        this.state.attachments = this.state.attachments.filter(item => item !== attachment);
                        this._changed();
                        this.$input[0].focus({ preventScroll: true });
                    }));
            }
            $container.append($item);
        }
    }

    /** Shares authenticated image previews and downloads, retaining blobs only while their chat retains the attachment. */
    _loadAttachment(attachment) {
        const key = attachment.file || attachment.url;
        if (this.attachmentUrls.has(key)) return Promise.resolve(this.attachmentUrls.get(key));
        if (attachment.file) {
            const file = attachment.file;
            const url = URL.createObjectURL(file.slice(0, file.size, attachment.mediaType));
            this.attachmentUrls.set(key, url);
            return Promise.resolve(url);
        }
        let request = this.attachmentRequests.get(key);
        if (request) return request.promise;
        request = { controller: new AbortController() };
        this.attachmentRequests.set(key, request);
        request.promise = fetchChatAttachment(attachment, request.controller.signal).then(blob => {
            if (this.state.disposed || this.attachmentRequests.get(key) !== request) {
                throw Object.assign(new Error('Attachment request cancelled'), { name: 'AbortError' });
            }
            const url = URL.createObjectURL(blob);
            this.attachmentUrls.set(key, url);
            return url;
        }).finally(() => {
            if (this.attachmentRequests.get(key) === request) this.attachmentRequests.delete(key);
        });
        return request.promise;
    }

    /** Downloads a local upload or a saved attachment using the protected chat connection. */
    async downloadAttachment(attachment, button) {
        const $button = $(button);
        if (this.state.disposed || $button.prop('disabled')) return;
        $button.prop('disabled', true);
        try {
            const url = await this._loadAttachment(attachment);
            if (this.state.disposed) return;
            const link = document.createElement('a');
            link.href = url;
            link.download = attachment.name;
            this.element.appendChild(link);
            link.click();
            link.remove();
        } catch (error) {
            this._attachmentError(error);
        } finally {
            $button.prop('disabled', false);
        }
    }

    _attachmentError(error) {
        if (this.state.disposed || error.name === 'AbortError') return;
        this.state.notice = this._text('history.attachmentDownloadFailed');
        this._changed();
    }

    _releaseAttachmentUrls() {
        const retained = new Set([...this.state.attachments, ...this.state.messages.flatMap(message => message.attachments || [])]
            .map(attachment => attachment.file || attachment.url));
        for (const [key, request] of this.attachmentRequests) {
            if (!retained.has(key)) {
                this.attachmentRequests.delete(key);
                request.controller.abort();
            }
        }
        for (const [file, url] of this.attachmentUrls) {
            if (!retained.has(file)) {
                URL.revokeObjectURL(url);
                this.attachmentUrls.delete(file);
            }
        }
    }

    _updateConfirmation() {
        if (this.renderedConfirmation === this.state.confirmation) return;
        this.renderedConfirmation = this.state.confirmation;
        this.$confirmation.empty().toggle(this.renderedConfirmation != null);
        if (this.renderedConfirmation == null) return;
        const confirmation = this.renderedConfirmation;
        const $actions = $('<div class="ai-chat-message-actions"></div>');
        const $confirm = $('<button class="btn btn-primary btn-sm" type="button"></button>')
            .text(confirmation.buttonText).on("click", () => confirmation.resolve(true));
        const $cancel = $('<button class="btn btn-outline-secondary btn-sm" type="button"></button>')
            .text(WJ.translate("button.cancel")).on("click", () => confirmation.resolve(false));
        $actions.append($confirm, $cancel);
        this.$confirmation.append($("<div></div>").text(confirmation.text), $actions);
    }

    _restoreScroll() {
        const history = this.$history[0];
        if (!this.element.isConnected || history.clientHeight === 0) return;
        history.scrollTop = this.state.followLatest ? history.scrollHeight : this.state.scrollTop;
        this._saveScroll();
    }

    _saveScroll() {
        if (!this.mounted || !this.element.isConnected || this.$history[0].clientHeight === 0) return;
        const history = this.$history[0];
        this.state.scrollTop = history.scrollTop;
        this.state.followLatest = history.scrollHeight - history.scrollTop - history.clientHeight <= 40;
    }

    _renderMessageText(message, view) {
        if (view.text === message.text && view.status === message.status) return;
        if (message.role === "assistant") this._renderResponse(view, message.text || "", message.status);
        else view.$text.text(message.text || "");
        view.text = message.text;
        view.status = message.status;
    }

    /** Separates explanations from lazy HTML previews without rebuilding their controls while streaming. */
    _renderResponse(view, text, status) {
        const parts = splitChatResponse(text);
        view.$article.toggleClass('ai-chat-assistant--html', parts.some(part => part.html));
        const removeParts = index => view.parts.splice(index).forEach(part => {
            part.preview?.destroy();
            part.$element.remove();
        });
        parts.forEach((part, index) => {
            if (view.parts[index]?.html !== part.html) removeParts(index);
            let rendered = view.parts[index];
            if (!rendered) {
                let preview;
                let $element;
                if (part.html) {
                    preview = new HtmlPreview({ root: this.element, getContext: this.options.getPreviewContext,
                        onOpen: selected => {
                            if (this.activePreview && this.activePreview !== selected) {
                                this.activePreview.setExpanded(false, false);
                                this.activePreview.element.open = false;
                                this.activePreview.removeFrame();
                            }
                            this.activePreview = selected;
                        }
                    });
                    $element = $(preview.element);
                } else $element = $('<div class="ai-chat-markdown"></div>');
                rendered = { html: part.html, $element, preview };
                view.parts.push(rendered);
                view.$text.append($element);
            }
            if (part.html) rendered.preview.update(part.text, status === 'complete');
            else this._renderMarkdown(rendered.$element, part.text);
        });
        removeParts(parts.length);
    }

    /** Renders assistant Markdown with inert formatting and validated links only. */
    _renderMarkdown($container, text) {
        const template = document.createElement('template');
        template.innerHTML = WJ.parseMarkdown(`\n${text}\n\n`, { imgSrcPrefix: null, removeLastBr: true });
        const content = document.createDocumentFragment();
        // Rebuild allowed formatting from scratch instead of copying provider-controlled elements or attributes.
        const tags = new Set(['B', 'I', 'BR', 'H1', 'H2', 'H3', 'BLOCKQUOTE', 'UL', 'LI', 'TABLE', 'THEAD', 'TBODY', 'TR', 'TH', 'TD', 'A']);
        const append = (parent, source) => {
            if (source.nodeType === 3) { parent.append(document.createTextNode(source.textContent)); return; }
            if (source.nodeType !== 1 || source.namespaceURI !== 'http://www.w3.org/1999/xhtml') return;
            if (source.tagName === 'IMG') { parent.append(document.createTextNode(source.getAttribute('alt') || '')); return; }
            // WebJET Markdown represents code with DIV/SPAN classes; convert it to inert PRE/CODE text.
            if (['DIV', 'SPAN'].includes(source.tagName) && (source.classList.contains('code') || source.classList.contains('code-inline'))) {
                source.querySelectorAll('br').forEach(lineBreak => lineBreak.replaceWith('\n'));
                const code = document.createElement('code');
                code.textContent = source.textContent;
                if (source.tagName === 'DIV') {
                    const pre = document.createElement('pre');
                    pre.append(code);
                    parent.append(pre);
                } else parent.append(code);
                return;
            }
            if (!tags.has(source.tagName)) return;
            const target = document.createElement(source.tagName.toLowerCase());
            if (source.tagName === 'A') {
                let url;
                try { url = new URL(source.getAttribute('href'), window.location.href); } catch (error) { /* Retain the label of an invalid link. */ }
                if (!url || !['http:', 'https:', 'mailto:'].includes(url.protocol) || url.username || url.password) {
                    source.childNodes.forEach(child => append(parent, child));
                    return;
                }
                target.href = url.href;
                target.target = '_blank';
                target.rel = 'noopener noreferrer';
            }
            if (['TH', 'TD'].includes(source.tagName)) {
                for (const alignment of ['text-start', 'text-center', 'text-end']) {
                    if (source.classList.contains(alignment)) target.classList.add(alignment);
                }
            }
            source.childNodes.forEach(child => append(target, child));
            if (source.tagName === 'TD' && /^[+\-−]?\d[\d\s.,]*(?:[%×x])?$/.test(target.textContent.trim())) {
                target.classList.add('ai-chat-number');
            }
            parent.append(target);
        };
        template.content.childNodes.forEach(child => append(content, child));
        while (content.firstChild?.nodeName === 'BR') content.firstChild.remove();
        while (content.lastChild?.nodeName === 'BR') content.lastChild.remove();
        $container.empty().append(content);
    }

    _createMessage(message) {
        const $article = $('<div class="ai-chat-message"></div>').addClass(message.role === "user" ? "ai-chat-user" : "ai-chat-assistant");
        const $heading = $('<div class="ai-chat-message-heading"></div>');
        const $label = $('<div class="ai-chat-message-label"></div>');
        const $time = $('<time class="ai-chat-message-time"></time>').hide();
        const $text = $('<div class="ai-chat-message-text"></div>');
        const $attachments = $('<div class="ai-chat-attachments" role="list"></div>').hide();
        const $status = $('<div class="ai-chat-message-status"></div>').hide();
        const $actions = $('<div class="ai-chat-message-actions"></div>').hide();
        const $footer = $('<div class="ai-chat-message-footer"></div>').append($actions).hide();
        const view = { $article, $label, $time, $text, $attachments, $status, $actions, $footer, text: null, parts: [], actionKey: null, actions: [] };
        $heading.append($label, $time);
        $article.append($heading);
        if (message.role === "assistant") {
            view.$usage = $('<span class="ai-chat-usage"></span>').hide().appendTo($footer);
            $article.prepend('<span class="ai-chat-avatar" aria-hidden="true"><i class="ti ti-sparkles"></i></span>');
            view.$toolActivity = $('<details class="ai-chat-tool-activity"><summary></summary><ol></ol></details>').hide().appendTo($article);
            view.$writes = $('<div class="ai-chat-message-status"></div>').hide();
        }
        $article.append($attachments, $text, $status, view.$writes, $footer);
        return view;
    }

    /** Displays the message creation time without inventing dates for older transcripts. */
    _updateMessageTime(message, view) {
        if (view.created === message.created) return;
        view.created = message.created;
        const created = message.created == null || message.created === "" ? null : new Date(message.created);
        const valid = created != null && !Number.isNaN(created.getTime());
        view.$time.text(valid ? WJ.formatDateTime(created) : "")
            .attr("datetime", valid ? created.toISOString() : null).toggle(valid);
    }

    /** Show work between calls, such as drafting content. The next server snapshot replaces this local preview. */
    _advancePlan(message) {
        const steps = message.plan?.steps;
        const index = steps?.findIndex(step => step.status === "in_progress") ?? -1;
        if (index < 0 || steps[index].current < steps[index].total) return;
        const next = steps.slice();
        next[index] = { ...steps[index], status: "completed" };
        if (next[index + 1]?.status === "pending") next[index + 1] = { ...next[index + 1], status: "in_progress" };
        message.plan = { steps: next };
    }

    /** Keep the disclosure and keyboard focus stable while each new snapshot replaces the steps. */
    _updatePlan(message, view) {
        const steps = message.plan?.steps;
        if (!steps?.length) {
            view.$plan?.remove();
            view.$plan = null;
            return;
        }
        if (view.$plan && view.plan === message.plan && view.planStatus === message.status) return;

        const completed = steps.filter(step => step.status === "completed").length;
        const finished = message.status === "complete" && completed === steps.length;
        if (!view.$plan) {
            view.$plan = $('<details class="ai-chat-plan"><summary></summary><ol></ol></details>')
                .prop("open", !finished).insertBefore(view.$toolActivity);
        } else if (finished) {
            view.$plan.prop("open", false);
        }
        view.plan = message.plan;
        view.planStatus = message.status;
        const summary = this._text(finished ? "plan.complete" : "plan.title", completed, steps.length);
        view.$plan.children("summary").text(summary);
        const icons = {
            pending: "circle-dashed", completed: "circle-check",
            waiting: "clock", failed: "alert-circle", skipped: "player-skip-forward", unfinished: "player-pause"
        };
        const $list = view.$plan.children("ol").empty();
        for (const step of steps) {
            const status = step.status === "in_progress" && message.status !== "pending" ? "unfinished" : step.status;
            const $row = $("<li></li>").attr("data-status", status).appendTo($list);
            const icon = status === "in_progress" ? "spinner-border spinner-border-sm" : "ti ti-" + icons[status];
            $('<i aria-hidden="true"></i>').addClass(icon).appendTo($row);
            $row.append(document.createTextNode(step.title));
            if (Number.isInteger(step.current) && Number.isInteger(step.total)) {
                $("<span></span>").text(" (" + step.current + "/" + step.total + ")").appendTo($row);
            }
            const $status = $("<span></span>").text(" · " + this._text("plan." + status)).appendTo($row);
            if (["pending", "completed", "in_progress"].includes(status)) $status.addClass("visually-hidden");
            if (status === "in_progress") $row.attr("aria-current", "step");
        }
        if (this.state.pending?.message === message) {
            this.$planProgress.text(summary + " " + $list.children('[aria-current="step"]').text());
        }
    }

    /** Shows the links supplied by creation tools, along with diagnostics for other writes. */
    _renderWriteOutcomes(message, view) {
        const showDiagnostics = this.options.persistent || message.status === "complete";
        if (view.outcomes === message.writeOutcomes && view.showDiagnostics === showDiagnostics) return;
        view.outcomes = message.writeOutcomes;
        view.showDiagnostics = showDiagnostics;
        view.$writes.empty();
        for (const outcome of message.writeOutcomes || []) {
            const entities = createdEntityLinks(outcome);
            for (const entity of entities) {
                const translated = typeof entity.labelKey === 'string' ? WJ.translate(entity.labelKey, entity.id) : null;
                const status = translated && translated !== entity.labelKey ? translated : this._text('createdEntity', entity.id);
                const $row = $('<div></div>').text(status).appendTo(view.$writes);
                if (entity.permission && !WJ.hasPermission(entity.permission)) continue;
                const label = this._text('openResult');
                $('<a class="ms-2" target="_blank" rel="noopener"></a>')
                    .attr({ href: entity.href, 'aria-label': label + ' · ' + status })
                    .text(label).append(' <i class="ti ti-external-link" aria-hidden="true"></i>').appendTo($row);
            }
            if (entities.length || showDiagnostics) {
                const linkedIds = new Set(entities.map(entity => String(entity.id)));
                const ids = (outcome.ids || []).filter(id => !linkedIds.has(String(id)));
                if (!entities.length || ids.length) $('<div></div>').text(formatWriteOutcome({ ...outcome, ids })).appendTo(view.$writes);
            }
        }
        view.$writes.toggle(view.$writes.children().length > 0);
    }

    _updateAssistant(message, view, isLast) {
        this._updatePlan(message, view);
        const totalTokens = message.status === "complete" ? message.totalTokens : null;
        if (view.totalTokens !== totalTokens) {
            view.totalTokens = totalTokens;
            const hasUsage = Number.isSafeInteger(totalTokens) && totalTokens >= 0;
            view.$usage.text(hasUsage ? this._text("tokens", this._formatTokens(totalTokens)) : "").toggle(hasUsage);
        }
        const activeTool = message.status === "pending" ? message.activeTool : null;
        if (view.toolCalls !== message.toolCalls || view.activeTool !== activeTool) {
            const completed = message.toolCalls || [];
            const names = activeTool ? [...completed, activeTool] : completed;
            view.$toolActivity.toggle(names.length > 0);
            view.$toolActivity.children('summary').text(activeTool ? this._text("callingTool", activeTool) : this._text("toolCalls", names.length));
            view.$toolActivity.children('ol').empty().append(names.map(name => $('<li></li>').text(name)));
            view.toolCalls = message.toolCalls;
            view.activeTool = activeTool;
        }
        let status = "";
        if (message.status === "pending" && !activeTool && !message.plan?.steps?.some(step => step.status === "in_progress")) status = this._text("working");
        else if (message.status === "stopped") status = this._text("stopped");
        else if (message.status === "error") {
            const hint = message.errorCategory === "INVALID_CONTINUATION" ? "invalidContinuation"
                : message.errorCategory === "UNSUPPORTED_OPERATION" ? "unsupportedOperation"
                : message.retryable === false ? "changeRequest" : null;
            status = hint ? this._text(hint) + " " + (message.error || "") : message.error || this._text("unavailable");
        }
        if (message.status === "complete" && message.noToolAction) {
            status = WJ.translate("components.ai_assistants.tools.no_action_executed.js");
        }
        view.$status.text(status).toggle(Boolean(status)).toggleClass("text-danger", message.status === "error");
        this._renderWriteOutcomes(message, view);
        const canChooseFolder = message.folderRequested && message.status === "complete" && isLast
            && !this.state.pending && !this.state.serverBusy && !this.state.readOnlyReason && !this.state.needsNewChat;
        if (this.folderPicker?.message === message && !canChooseFolder) this._closeFolderPicker();

        let actions = [];
        if (message.status === "complete") {
            actions = [
                ...(canChooseFolder ? [{ id: "folder", label: this._text("selectFolder"), icon: "folders",
                    run: $button => {
                        view.folderCollapsed = Boolean(this.folderPicker);
                        if (view.folderCollapsed) this._closeFolderPicker();
                        else this._openFolderPicker(message, view, $button, true);
                    } }] : []),
                ...(this.options.getAnswerActions?.(message) || []),
                { id: "copy", label: this._text("copy"), icon: "copy", iconOnly: true, run: $button => this._copy(message.text, $button) }
            ];
        } else if (isLast && this.state.pending == null && this.state.needsNewChat) {
            actions.push({ id: "restart", label: this._text("restart"), icon: "plus", run: () => this._restartConversation(message) });
        } else if (isLast && this.state.pending == null && this._canRetry(message)) {
            actions.push({ id: "retry", label: this._text("retry"), icon: "refresh", run: () => this.send(message.userPrompt, message) });
        }
        this._renderActions(view.$actions, view, actions);
        if (canChooseFolder && !this.folderPicker && !view.folderCollapsed) {
            this._openFolderPicker(message, view, view.$actions.find('[data-ai-action="folder"]'), false);
        }
        view.$actions.toggle(actions.length > 0);
        view.$footer.toggle(actions.length > 0);
    }

    _openFolderPicker(message, view, $button, focusTree) {
        const $panel = $('<div class="ai-chat-folder-picker"></div>').appendTo(view.$article);
        const $tree = $('<div class="jsTree-wrapper"></div>').attr("id", "ai-chat-folder-" + chatRequestId())
            .attr({ "data-rest-url": "/admin/rest/groups/tree?click=dt-tree-groupid&writableOnly=true",
                "data-rest-param-name": "id", "data-rest-root": "-1" }).appendTo($panel);
        const $path = $('<span class="ai-chat-folder-path" role="status"></span>');
        const $confirm = this._button(this._text("useFolder"), "check", "btn-primary btn-sm").prop("disabled", true);
        const tree = new window.WebjetJsTree($tree[0].id, { selectionOnly: true });
        this.folderPicker = { message, tree, $panel, $button };
        $button.attr({ "aria-expanded": "true", "aria-controls": $tree[0].id });
        let selectedId;
        $tree.on("webjet-jstree-select", event => {
            const { node } = event.originalEvent.detail;
            const folder = node.original.groupDetails;
            selectedId = Number(folder?.groupId);
            const valid = Number.isSafeInteger(selectedId) && selectedId > 0 && !node.state.disabled;
            $path.text(valid ? (folder.fullPath || folder.groupName || String(selectedId)).replaceAll("&#47;", "/") : "");
            $confirm.prop("disabled", !valid);
        });
        $confirm.on("click", () => {
            if (this.state.messages.at(-1) !== message || $confirm.prop("disabled")) return;
            this.send(this._text("folderReply", selectedId), null, true);
            this.$input[0].focus({ preventScroll: true });
        });
        $panel.append($('<div class="ai-chat-message-actions"></div>').append($path, $confirm));
        $panel.on("keydown", event => {
            if (event.key === "Escape") {
                event.preventDefault();
                event.stopPropagation();
                view.folderCollapsed = true;
                this._closeFolderPicker();
                $button.trigger("focus");
            }
        });
        $tree.attr("aria-label", this._text("selectFolder"));
        if (focusTree) $tree.trigger("focus");
    }

    _closeFolderPicker() {
        if (!this.folderPicker) return;
        const { tree, $panel, $button } = this.folderPicker;
        tree.destroy();
        $panel.remove();
        $button.attr("aria-expanded", "false").removeAttr("aria-controls");
        this.folderPicker = null;
    }

    _canRetry(message) {
        if (this.state.readOnlyReason || this.state.serverBusy || message.retryable === false) return false;
        return message.status === "stopped" || (message.status === "error"
            && !["INVALID_CONTINUATION", "UNSUPPORTED_OPERATION"].includes(message.errorCategory));
    }

    _renderActions($container, view, actions) {
        view.actions = actions;
        const key = JSON.stringify(actions.map(action => [action.id, action.label, action.icon, Boolean(action.iconOnly), Boolean(action.disabled), action.expanded]));
        if (view.actionKey === key) return;
        view.actionKey = key;
        disposeChatTooltips($container);
        $container.empty();
        actions.forEach((action, index) => {
            const $button = action.iconOnly ? this._iconButton(action.label, action.icon) : this._button(action.label, action.icon);
            $button.attr("data-ai-action", action.id);
            $button.prop("disabled", Boolean(action.disabled));
            if (action.controls) $button.attr({ 'aria-controls': action.controls, 'aria-expanded': String(Boolean(action.expanded)) });
            $button.on("click", () => view.actions[index]?.run?.($button));
            $container.append($button);
        });
    }

    /** Copies the original reply, including on hosts without the Clipboard API. */
    async _copy(text, $button) {
        try {
            if (navigator.clipboard?.writeText != null) {
                await navigator.clipboard.writeText(text || "");
            } else {
                const $copyInput = $('<textarea class="ai-chat-copy-input" aria-hidden="true" tabindex="-1"></textarea>').val(text || "");
                this.$root.append($copyInput);
                try {
                    $copyInput[0].select();
                    if (!document.execCommand("copy")) throw new Error("Clipboard is unavailable");
                } finally {
                    $copyInput.remove();
                    if ($button[0].isConnected) $button.trigger("focus");
                }
            }
            if (!this.state.disposed && $button[0].isConnected) {
                $button.find("span").text(this._text("copied"));
                setChatTooltip($button[0], this._text("copied"));
            }
        } catch (error) {
            if (this.state.disposed) return;
            this.state.notice = this._text("copyFailed");
            this._changed();
        }
    }
}
