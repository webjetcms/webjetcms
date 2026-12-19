/*
<%@ page pageEncoding="utf-8" contentType="text/javascript" %>
<%@ page import="sk.iway.iwcm.i18n.Prop"%>
<%@ page import="sk.iway.iwcm.PageLng"%>
<%@ page import="sk.iway.iwcm.Constants,sk.iway.iwcm.JsonTools"%>
<%
	sk.iway.iwcm.Encoding.setResponseEnc(request, response, "text/javascript");
	sk.iway.iwcm.PathFilter.setStaticContentHeaders("/cache/admin/webpages/page-builder/scripts/ninja-page-builder.js", null, request, response);
%>
<%@ taglib uri="/WEB-INF/iwcm.tld" prefix="iwcm" %><iwcm:checkLogon admin="true" />
*/

    ;(function ($, window, document, undefined) {

    var pluginName = 'ninjaPageBuilder';

    function Plugin (element, options) {
        this.element = element;
        this._name = pluginName;

        if (typeof window.pbCustomOptions === "function") {
            window.pbCustomOptions(options);
        }

        this.options = $.extend( {}, this.get_defaults(), options );
        this.generate_default_options();

        this.init();
        window.pageBuilder = this;
    }

    $.extend(Plugin.prototype, {

        /*==================================================================
        /*====================|> INIT NINJA PAGE BUILDER
        /*=================================================================*/

        init: function () {
            this.build_cache();
            this.set_settings();

            if (typeof window.pbCustomSettings === "function") {
                window.pbCustomSettings(this);
            }

            this.set_settings_after();

            var me = this;
            window.webjethtmlboxDialogCommand = function(editor) {
                //console.log("webjethtmlboxDialogCommand called, editor=", editor);
                me.show_library_tab(null, editor);
            }

            //inject section if there is no section in HTML
            let html = $(this.element).html();
            if (html.indexOf("<section")==-1 && !this.$wrapper.children(this.grid.section).length)
            {
                //console.log("HTML kod neobsahuje ziadnu section, pridavam, html=", html);
                if ("<p>&nbsp;</p>"==html) html = "<p>Text</p>";
                html = '<section class="'+this.grid.section_default_class+'"><div class="'+this.grid.container_default_class+'"><div class="'+this.grid.row_default_class+'"><div class="'+this.grid.column_default_class+'">'+html+'</div></div></div></section>';
                $(this.element).html(html);
            }

            this.setTemplateData();
            this.mark_grid_elements();
            this.create_modal();
            this.create_notify();
            this.create_fixed_empty_placeholder();
            // <%--// this.create_library();--%>
            this.bind_events();
            this.create_workbench();
        },

        /** Creates editor chrome outside the document that is serialized for publishing. */
        create_workbench: function() {
            var me = this, prefix = me.options.prefix;
            me.ui = {
                selected: null, hovered: null, resizeActive: null, quiet: false, guideMode: 'selected', frame: null, inserting: false, insertPoints: [],
                treeDirty: false, treeRevealSelection: false, expanded: new WeakSet(), treeNodes: new Map(), bookmarks: null,
                labels: {
                    structure: "<iwcm:text key='pagebuilder.ui.structure'/>",
                    search: "<iwcm:text key='pagebuilder.ui.search'/>",
                    empty: "<iwcm:text key='pagebuilder.ui.empty'/>",
                    select: "<iwcm:text key='pagebuilder.ui.select'/>",
                    section: "<iwcm:text key='pagebuilder.ui.section'/>",
                    container: "<iwcm:text key='pagebuilder.ui.container'/>",
                    row: "<iwcm:text key='pagebuilder.ui.row'/>",
                    column: "<iwcm:text key='pagebuilder.ui.column'/>",
                    item: "<iwcm:text key='pagebuilder.ui.item'/>",
                    text: "<iwcm:text key='pagebuilder.ui.text'/>",
                    hidden: "<iwcm:text key='pagebuilder.ui.hidden'/>",
                    guides: {
                        selected: "<iwcm:text key='pagebuilder.ui.guides.selected'/>",
                        hidden: "<iwcm:text key='pagebuilder.ui.guides.hidden'/>",
                        all: "<iwcm:text key='pagebuilder.ui.guides.all'/>"
                    },
                    more: "<iwcm:text key='pagebuilder.ui.more'/>",
                    duplicate: "<iwcm:text key='pagebuilder.ui.duplicate'/>",
                    copy: "<iwcm:text key='pagebuilder.ui.copy'/>",
                    paste: "<iwcm:text key='pagebuilder.ui.paste'/>",
                    copied: "<iwcm:text key='pagebuilder.ui.clipboard.copied'/>",
                    clipboardError: "<iwcm:text key='pagebuilder.ui.clipboard.error'/>",
                    clipboardEmpty: "<iwcm:text key='pagebuilder.ui.clipboard.empty'/>",
                    pasteUnavailable: "<iwcm:text key='pagebuilder.ui.paste.unavailable'/>",
                    pasteHints: {
                        section: "<iwcm:text key='pagebuilder.ui.paste.section'/>",
                        container: "<iwcm:text key='pagebuilder.ui.paste.container'/>",
                        column: "<iwcm:text key='pagebuilder.ui.paste.column'/>"
                    },
                    previous: "<iwcm:text key='pagebuilder.ui.previous'/>",
                    next: "<iwcm:text key='pagebuilder.ui.next'/>",
                    before: "<iwcm:text key='pagebuilder.ui.before'/>",
                    after: "<iwcm:text key='pagebuilder.ui.after'/>",
                    close: "<iwcm:text key='button.close'/>",
                    insert: "<iwcm:text key='pagebuilder.toolbar.add_block'/>",
                    insertTypes: {
                        section: "<iwcm:text key='pagebuilder.library.insert.section'/>",
                        container: "<iwcm:text key='pagebuilder.library.insert.container'/>",
                        column: "<iwcm:text key='pagebuilder.library.insert.column'/>"
                    },
                    insertHint: "<iwcm:text key='pagebuilder.ui.insert.hint'/>",
                    insertEnd: "<iwcm:text key='pagebuilder.ui.insert.end'/>",
                    moveHint: "<iwcm:text key='pagebuilder.ui.move.hint'/>",
                    duplicateHint: "<iwcm:text key='pagebuilder.ui.duplicate.hint'/>",
                    resizeHint: "<iwcm:text key='pagebuilder.ui.resize.hint'/>",
                    resizeMobile: "<iwcm:text key='pagebuilder.ui.resize.mobile'/>",
                    resizeTablet: "<iwcm:text key='pagebuilder.ui.resize.tablet'/>",
                    resizeDesktop: "<iwcm:text key='pagebuilder.ui.resize.desktop'/>",
                    resizeCustom: "<iwcm:text key='pagebuilder.ui.resize.custom'/>",
                    insertStart: "<iwcm:text key='pagebuilder.ui.insert.start'/>",
                    insertAfter: "<iwcm:text key='pagebuilder.ui.insert.after'/>",
                    insertBefore: "<iwcm:text key='pagebuilder.ui.insert.before'/>"
                }
            };
            var ui = me.ui;
            ui.bar = $('<div>', { 'class': prefix+'-workbench', role: 'toolbar', 'aria-label': "<iwcm:text key='pagebuilder.toolbar.title'/>" });
            ui.bar.append(me.workbench_button('structure', ui.labels.structure, 'structure').attr('aria-expanded', 'false'));
            ui.path = $('<nav>', { 'class': prefix+'-workbench-path', 'aria-label': ui.labels.structure }).appendTo(ui.bar);
            ui.actions = $('<div>', { 'class': prefix+'-workbench-actions' }).appendTo(ui.bar);
            ui.bar.append(me.workbench_button('guides', ui.labels.guides.selected, 'eye'));
            ui.menu = $('<div>', { 'class': prefix+'-workbench-menu', hidden: true }).appendTo(ui.bar);
            ui.insertHint = $('<div>', { 'class': prefix+'-mode-hint '+prefix+'-insert-hint', hidden: true }).append(
                $('<span>', { role: 'status' }).text(ui.labels.insertHint), me.workbench_button('end-insert', ui.labels.insertEnd, 'close')
            ).appendTo(ui.bar);
            ui.resizeHint = $('<div>', { 'class': prefix+'-mode-hint '+prefix+'-resize-hint', hidden: true }).append(
                $('<span>', { role: 'status' }).text(ui.labels.resizeHint+' ').append($('<strong>')),
                me.workbench_button('end-resize', ui.labels.insertEnd, 'close')
            ).appendTo(ui.bar);
            ui.moveHint = $('<div>', { 'class': prefix+'-mode-hint '+prefix+'-move-hint', hidden: true }).append(
                $('<span>', { role: 'status' }), me.workbench_button('end-move', ui.labels.insertEnd, 'close')
            ).appendTo(ui.bar);
            ui.insertLayer = $('<div>', { 'class': prefix+'-insert-layer', hidden: true, 'aria-label': ui.labels.insert }).appendTo(document.body);
            ui.layer = $('<div>', { 'class': prefix+'-outline-layer', 'aria-hidden': 'true' }).appendTo(document.body);
            ui.outline = $('<div>', { 'class': prefix+'-outline', hidden: true }).appendTo(ui.layer);
            ui.outlines = ui.outline;
            ui.hoverOutlines = $();
            ui.drawer = $('<div>', { 'class': prefix+'-structure', hidden: true, role: 'region', 'aria-label': ui.labels.structure }).appendTo(document.body);
            $('<div>', { 'class': prefix+'-structure-heading' }).append($('<strong>').text(ui.labels.structure), me.workbench_button('close-structure', ui.labels.close, 'close')).appendTo(ui.drawer);
            ui.search = $('<input>', { type: 'search', placeholder: ui.labels.search, 'aria-label': ui.labels.search }).appendTo(ui.drawer);
            ui.tree = $('<ul>', { role: 'tree', 'aria-label': ui.labels.structure }).appendTo(ui.drawer);
            ui.noResults = $('<p>', { hidden: true }).text(ui.labels.empty).appendTo(ui.drawer);
            ui.toolbarHost = $('#inlineEditorToolbarTop');
            ui.toolbarContent = $('#wjInlineCkEditorToolbarOffsetElement');
            ui.editorToolbar = $('#wjInlineCkEditorToolbarElement');
            ui.placeholder = $('#inlineEditorToolbarTopPlaceHolder');
            ui.oldHostStyle = ui.toolbarHost.attr('style');
            ui.oldToolbarContentStyle = ui.toolbarContent.attr('style');
            ui.oldPlaceholderStyle = ui.placeholder.attr('style');
            if (ui.toolbarHost.length) {
                ui.toolbarHost.append(ui.bar);
            } else {
                ui.bar.addClass(prefix+'-workbench-standalone').appendTo(document.body);
            }
            me.$wrapper.addClass(prefix+'-has-workbench');

            ui.bar.add(ui.drawer).on('mousedown', function() {
                var editor = typeof getCkEditorInstance === 'function' ? getCkEditorInstance() : null;
                if (editor && editor.focusManager.hasFocus && editor.getSelection()) {
                    ui.bookmarks = { editor: editor, marks: editor.getSelection().createBookmarks2(true) };
                }
            }).on('click', 'button[data-pb-action]', function() {
                me.workbench_action(this.getAttribute('data-pb-action'), this);
            });
            ui.search.on('input', function() { ui.treeDirty = true; me.schedule_workbench(); });
            ui.tree.on('click', '[role=treeitem]', function(e) {
                e.stopPropagation();
                if (!me.workbench_structure_available()) return;
                if ($(e.target).closest('[data-pb-expand]').length) {
                    me.toggle_workbench_branch(this);
                } else {
                    me.activate_workbench_tree_item(this);
                }
            }).on('keydown', function(e) { me.workbench_tree_key(e); });
            ui.bar.on('keydown', function(e) {
                if (!['ArrowLeft', 'ArrowRight', 'Home', 'End'].includes(e.key)) return;
                var buttons = ui.bar.find('button:visible:not(:disabled)'), index = buttons.index(e.target);
                if (index < 0) return;
                e.preventDefault();
                if (e.key === 'Home') index = 0;
                else if (e.key === 'End') index = buttons.length - 1;
                else index = (index + (e.key === 'ArrowRight' ? 1 : -1) + buttons.length) % buttons.length;
                buttons[index].focus();
            });
            me.$wrapper.on('click.workbench focusin.workbench', function(e) {
                if (ui.restoringFocus || me.workbench_busy() || $(e.target).closest('aside, '+me.tagc.modal+', '+me.tagc.library+', '+me.tagc.notify).length) return;
                var element = me.workbench_target(e.target);
                if (element) {
                    if (ui.inserting) me.set_workbench_insertion(false, element);
                    me.select_workbench_element(element);
                }
            }).on('pointermove.workbench', function(e) {
                ui.quiet = false;
                ui.hovered = ui.inserting || e.originalEvent.pointerType === 'touch' ? null : me.workbench_target(e.target);
                ui.resizeActive = me.workbench_resize_column(ui.hovered) || me.workbench_resize_column($(document.activeElement).closest(me.tagc.size_changer));
                me.schedule_workbench();
            }).on('pointerleave.workbench', function() {
                ui.hovered = null;
                ui.resizeActive = me.workbench_resize_column($(document.activeElement).closest(me.tagc.size_changer));
                me.schedule_workbench();
            }).on('input.workbench', function() {
                ui.quiet = true;
                ui.hovered = null;
                me.schedule_workbench();
            }).on('focusin.workbench focusout.workbench', me.tagc.size_changer, function(e) {
                var control = $(e.type === 'focusin' ? e.target : e.relatedTarget).closest(me.tagc.size_changer);
                ui.resizeActive = me.workbench_resize_column(control.length ? control : ui.hovered);
                me.schedule_workbench();
            });
            ui.clipboardHandler = function(e) {
                if ((e.key !== 'webjet.pagebuilder.clipboard' && e.key !== null) || e.storageArea !== window.localStorage) return;
                me.refresh_workbench_clipboard();
            };
            window.addEventListener('storage', ui.clipboardHandler);
            ui.layoutHandler = function() { me.schedule_workbench(); };
            window.addEventListener('scroll', ui.layoutHandler, true);
            window.addEventListener('resize', ui.layoutHandler);
            me.$wrapper[0].addEventListener('load', ui.layoutHandler, true);
            ui.resizeObserver = new ResizeObserver(ui.layoutHandler);
            ui.resizeObserver.observe(me.$wrapper[0]);
            if (ui.toolbarContent.length) ui.resizeObserver.observe(ui.toolbarContent[0]);
            if (ui.editorToolbar.length) ui.resizeObserver.observe(ui.editorToolbar[0]);
            ui.resizeObserver.observe(ui.bar[0]);
            // Page scripts may mutate content continuously; only refresh outline geometry here.
            ui.observer = new MutationObserver(ui.layoutHandler);
            ui.observer.observe(me.$wrapper[0], { childList: true, subtree: true, characterData: true, attributes: true, attributeFilter: ['class', 'style', 'hidden'] });
            ui.escapeHandler = function(e) {
                if (e.key !== 'Escape' || e.defaultPrevented || !me.$wrapper.is(':visible')) return;
                if ($(e.target).closest('.cke_dialog, .cke_panel, .wj-styles').length) return;
                var handled = true;
                if (ui.path.hasClass('is-expanded')) {
                    ui.path.removeClass('is-expanded').find('[data-pb-action=ancestors]').attr('aria-expanded', 'false').trigger('focus');
                } else if (!ui.menu.prop('hidden')) {
                    ui.menu.prop('hidden', true);
                    ui.actions.find('[data-pb-action=more]').attr('aria-expanded', 'false').trigger('focus');
                } else if (me.$wrapper.hasClass(me.state.is_modal_open)) {
                    me.close_modal();
                } else if (me.$wrapper.hasClass(me.state.is_library_active)) {
                    me.hide_library();
                } else if (!ui.drawer.prop('hidden')) {
                    me.toggle_workbench_structure(false);
                    ui.bar.find('[data-pb-action=structure]')[0].focus({ preventScroll: true });
                } else if (me.workbench_busy()) {
                    me.disable_after_esc_pressed(true);
                    me.restore_workbench_focus();
                } else if (ui.inserting) {
                    me.close_workbench_insertion();
                    if (!ui.insertClosing) me.restore_workbench_insertion_focus();
                } else if (ui.selected) {
                    me.select_workbench_element(null);
                } else handled = false;
                if (handled) {
                    e.preventDefault();
                    e.stopImmediatePropagation();
                    ui.escapeConsumed = true;
                }
            };
            ui.escapeUpHandler = function(e) {
                if (e.key === 'Escape' && ui.escapeConsumed) {
                    ui.escapeConsumed = false;
                    e.preventDefault();
                    e.stopImmediatePropagation();
                }
            };
            document.addEventListener('keydown', ui.escapeHandler, true);
            document.addEventListener('keyup', ui.escapeUpHandler, true);
            ui.outsideHandler = function(e) {
                if (!ui.bar[0].contains(e.target)) {
                    ui.menu.prop('hidden', true);
                    ui.actions.find('[data-pb-action=more]').attr('aria-expanded', 'false');
                }
            };
            document.addEventListener('pointerdown', ui.outsideHandler);
            var guideMode;
            try { guideMode = window.localStorage.getItem('webjet.pagebuilder.guides'); }
            catch (e) { /* Storage may be unavailable in embedded or restricted browsers. */ }
            me.set_workbench_guides(guideMode, false);
            me.refresh_workbench_selection();
            me.refresh_workbench_clipboard();
            me.schedule_workbench();
        },

        /** Builds a named button with an original Tabler Icons outline SVG. */
        workbench_button: function(action, label, icon) {
            // Original SVGs from @tabler/icons 3.44.0 (https://tabler.io/icons).
            // MIT license and copyright: https://github.com/tabler/tabler-icons/blob/main/LICENSE. Only size and accessibility attributes are adapted.
            var icons = {
                // ti-sitemap
                'structure': '<svg aria-hidden="true" focusable="false" xmlns="http://www.w3.org/2000/svg" width="18" height="18" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round" class="icon icon-tabler icons-tabler-outline icon-tabler-sitemap" > <path stroke="none" d="M0 0h24v24H0z" fill="none" /> <path d="M3 17a2 2 0 0 1 2 -2h2a2 2 0 0 1 2 2v2a2 2 0 0 1 -2 2h-2a2 2 0 0 1 -2 -2l0 -2" /> <path d="M15 17a2 2 0 0 1 2 -2h2a2 2 0 0 1 2 2v2a2 2 0 0 1 -2 2h-2a2 2 0 0 1 -2 -2l0 -2" /> <path d="M9 5a2 2 0 0 1 2 -2h2a2 2 0 0 1 2 2v2a2 2 0 0 1 -2 2h-2a2 2 0 0 1 -2 -2l0 -2" /> <path d="M6 15v-1a2 2 0 0 1 2 -2h8a2 2 0 0 1 2 2v1" /> <path d="M12 9l0 3" /> </svg>',
                // ti-pencil
                'style': '<svg aria-hidden="true" focusable="false" xmlns="http://www.w3.org/2000/svg" width="18" height="18" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round" class="icon icon-tabler icons-tabler-outline icon-tabler-pencil" > <path stroke="none" d="M0 0h24v24H0z" fill="none" /> <path d="M4 20h4l10.5 -10.5a2.828 2.828 0 1 0 -4 -4l-10.5 10.5v4" /> <path d="M13.5 6.5l4 4" /> </svg>',
                // ti-arrows-horizontal
                'resize': '<svg aria-hidden="true" focusable="false" xmlns="http://www.w3.org/2000/svg" width="18" height="18" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round" class="icon icon-tabler icons-tabler-outline icon-tabler-arrows-horizontal" > <path stroke="none" d="M0 0h24v24H0z" fill="none" /> <path d="M7 8l-4 4l4 4" /> <path d="M17 8l4 4l-4 4" /> <path d="M3 12l18 0" /> </svg>',
                // ti-copy
                'duplicate': '<svg aria-hidden="true" focusable="false" xmlns="http://www.w3.org/2000/svg" width="18" height="18" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round" class="icon icon-tabler icons-tabler-outline icon-tabler-copy" > <path stroke="none" d="M0 0h24v24H0z" fill="none" /> <path d="M7 9.667a2.667 2.667 0 0 1 2.667 -2.667h8.666a2.667 2.667 0 0 1 2.667 2.667v8.666a2.667 2.667 0 0 1 -2.667 2.667h-8.666a2.667 2.667 0 0 1 -2.667 -2.667l0 -8.666" /> <path d="M4.012 16.737a2.005 2.005 0 0 1 -1.012 -1.737v-10c0 -1.1 .9 -2 2 -2h10c.75 0 1.158 .385 1.5 1" /> </svg>',
                'copy': '<i class="ti ti-clipboard" aria-hidden="true"></i>',
                'paste': '<i class="ti ti-clipboard-plus" aria-hidden="true"></i>',
                // ti-arrows-move
                'move': '<svg aria-hidden="true" focusable="false" xmlns="http://www.w3.org/2000/svg" width="18" height="18" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round" class="icon icon-tabler icons-tabler-outline icon-tabler-arrows-move" > <path stroke="none" d="M0 0h24v24H0z" fill="none" /> <path d="M18 9l3 3l-3 3" /> <path d="M15 12h6" /> <path d="M6 9l-3 3l3 3" /> <path d="M3 12h6" /> <path d="M9 18l3 3l3 -3" /> <path d="M12 15v6" /> <path d="M15 6l-3 -3l-3 3" /> <path d="M12 3v6" /> </svg>',
                // ti-chevron-up
                'previous': '<svg aria-hidden="true" focusable="false" xmlns="http://www.w3.org/2000/svg" width="18" height="18" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round" class="icon icon-tabler icons-tabler-outline icon-tabler-chevron-up" > <path stroke="none" d="M0 0h24v24H0z" fill="none" /> <path d="M6 15l6 -6l6 6" /> </svg>',
                // ti-chevron-down
                'next': '<svg aria-hidden="true" focusable="false" xmlns="http://www.w3.org/2000/svg" width="18" height="18" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round" class="icon icon-tabler icons-tabler-outline icon-tabler-chevron-down" > <path stroke="none" d="M0 0h24v24H0z" fill="none" /> <path d="M6 9l6 6l6 -6" /> </svg>',
                // ti-plus
                'plus': '<svg aria-hidden="true" focusable="false" xmlns="http://www.w3.org/2000/svg" width="18" height="18" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round" class="icon icon-tabler icons-tabler-outline icon-tabler-plus" > <path stroke="none" d="M0 0h24v24H0z" fill="none" /> <path d="M12 5l0 14" /> <path d="M5 12l14 0" /> </svg>',
                // ti-x
                'close': '<svg aria-hidden="true" focusable="false" xmlns="http://www.w3.org/2000/svg" width="18" height="18" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round" class="icon icon-tabler icons-tabler-outline icon-tabler-x" > <path stroke="none" d="M0 0h24v24H0z" fill="none" /> <path d="M18 6l-12 12" /> <path d="M6 6l12 12" /> </svg>',
                // ti-eye
                'eye': '<svg aria-hidden="true" focusable="false" xmlns="http://www.w3.org/2000/svg" width="18" height="18" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round" class="icon icon-tabler icons-tabler-outline icon-tabler-eye" > <path stroke="none" d="M0 0h24v24H0z" fill="none" /> <path d="M10 12a2 2 0 1 0 4 0a2 2 0 0 0 -4 0" /> <path d="M21 12c-2.4 4 -5.4 6 -9 6c-3.6 0 -6.6 -2 -9 -6c2.4 -4 5.4 -6 9 -6c3.6 0 6.6 2 9 6" /> </svg>',
                // ti-eye-off
                'eye-off': '<svg aria-hidden="true" focusable="false" xmlns="http://www.w3.org/2000/svg" width="18" height="18" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round" class="icon icon-tabler icons-tabler-outline icon-tabler-eye-off" > <path stroke="none" d="M0 0h24v24H0z" fill="none" /> <path d="M10.585 10.587a2 2 0 0 0 2.829 2.828" /> <path d="M16.681 16.673a8.717 8.717 0 0 1 -4.681 1.327c-3.6 0 -6.6 -2 -9 -6c1.272 -2.12 2.712 -3.678 4.32 -4.674m2.86 -1.146a9.055 9.055 0 0 1 1.82 -.18c3.6 0 6.6 2 9 6c-.666 1.11 -1.379 2.067 -2.138 2.87" /> <path d="M3 3l18 18" /> </svg>',
                // ti-stack-2
                'layers': '<svg aria-hidden="true" focusable="false" xmlns="http://www.w3.org/2000/svg" width="18" height="18" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round" class="icon icon-tabler icons-tabler-outline icon-tabler-stack-2" > <path stroke="none" d="M0 0h24v24H0z" fill="none" /> <path d="M12 4l-8 4l8 4l8 -4l-8 -4" /> <path d="M4 12l8 4l8 -4" /> <path d="M4 16l8 4l8 -4" /> </svg>',
                // ti-dots
                'more': '<svg aria-hidden="true" focusable="false" xmlns="http://www.w3.org/2000/svg" width="18" height="18" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round" class="icon icon-tabler icons-tabler-outline icon-tabler-dots" > <path stroke="none" d="M0 0h24v24H0z" fill="none" /> <path d="M4 12a1 1 0 1 0 2 0a1 1 0 1 0 -2 0" /> <path d="M11 12a1 1 0 1 0 2 0a1 1 0 1 0 -2 0" /> <path d="M18 12a1 1 0 1 0 2 0a1 1 0 1 0 -2 0" /> </svg>',
                // ti-star
                'favorite': '<svg aria-hidden="true" focusable="false" xmlns="http://www.w3.org/2000/svg" width="18" height="18" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round" class="icon icon-tabler icons-tabler-outline icon-tabler-star" > <path stroke="none" d="M0 0h24v24H0z" fill="none" /> <path d="M12 17.75l-6.172 3.245l1.179 -6.873l-5 -4.867l6.9 -1l3.086 -6.253l3.086 6.253l6.9 1l-5 4.867l1.179 6.873l-6.158 -3.245" /> </svg>',
                // ti-trash
                'remove': '<svg aria-hidden="true" focusable="false" xmlns="http://www.w3.org/2000/svg" width="18" height="18" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round" class="icon icon-tabler icons-tabler-outline icon-tabler-trash" > <path stroke="none" d="M0 0h24v24H0z" fill="none" /> <path d="M4 7l16 0" /> <path d="M10 11l0 6" /> <path d="M14 11l0 6" /> <path d="M5 7l1 12a2 2 0 0 0 2 2h8a2 2 0 0 0 2 -2l1 -12" /> <path d="M9 7v-3a1 1 0 0 1 1 -1h4a1 1 0 0 1 1 1v3" /> </svg>'
            };
            return $('<button>', { type: 'button', 'class': this.options.prefix+'-tooltip', 'data-pb-action': action, 'aria-label': label, 'data-title': label })
                .append(icons[icon])
                .append($('<span>').text(label));
        },

        workbench_busy: function() {
            return [this.state.is_moving_child, this.state.is_modal_open, this.state.is_library_active, this.state.is_resize_columns]
                .some(state => this.$wrapper.hasClass(state) || this.$wrapper.find('.'+state).length > 0);
        },

        /** Allows destination navigation while retaining modal and column-sizing restrictions. */
        workbench_structure_available: function() {
            return ![this.state.is_modal_open, this.state.is_library_active, this.state.is_resize_columns]
                .some(state => this.$wrapper.hasClass(state) || this.$wrapper.find('.'+state).length > 0);
        },

        /** Resolves only elements recognized by the existing grid/editor initialization. */
        workbench_target: function(target) {
            if ($(target).closest(this.tagc.empty_placeholder_wrapper+', '+this.tagc.modal+', '+this.tagc.library+', '+this.tagc.notify).length) return null;
            var node = $(target).closest(this.tagc._grid_element+', [data-ckeditor-instance]')[0];
            if (node && $(node).is('[data-ckeditor-instance]') && !$(node).hasClass(this.tag._grid_element)) {
                var parent = $(node).hasClass(this.tag.temp_wrapper) ? this.tagc.container+', '+this.tagc.section : this.tagc.column;
                node = $(node).closest(parent)[0] || node;
            }
            return node && this.$wrapper[0].contains(node) ? node : null;
        },

        /** Resolves the nearest resizable column without highlighting enclosing columns. */
        workbench_resize_column: function(target) {
            var column = $(target).closest(this.tagc.column);
            return column.closest('.'+this.state.is_resize_columns).length && this.$wrapper[0].contains(column[0]) ? column[0] : null;
        },

        workbench_type: function(element) {
            var node = $(element);
            if (node.hasClass(this.tag.duplicable)) return node.hasClass(this.tag.row) ? 'row' : 'item';
            for (var type of ['column', 'row', 'container', 'section']) {
                if (node.hasClass(this.tag[type])) return type;
            }
            return 'text';
        },

        /** Returns a short content-derived name without adding metadata to the authored HTML. */
        workbench_name: function(element) {
            var node = $(element), heading = node.find('h1,h2,h3,h4,h5,h6').first();
            var text = heading.text();
            if (!text) {
                var walker = document.createTreeWalker(element, NodeFilter.SHOW_TEXT), part;
                while ((part = walker.nextNode()) && text.length < 80) {
                    if (!$(part.parentElement).closest('aside, script, style, '+this.tagc.modal+', '+this.tagc.library).length) text += ' '+part.textContent;
                }
            }
            text = text.replace(/\s+/g, ' ').trim();
            return text ? text.slice(0, 60) : this.ui.labels[this.workbench_type(element)]+' '+(node.prevAll(this.tagc._grid_element).length + 1);
        },

        select_workbench_element: function(element, scroll) {
            if (!this.ui) return;
            var ui = this.ui;
            if (ui.selected !== element) ui.treeRevealSelection = true;
            if (ui.selected && ui.selected !== element) ui.resizeObserver.unobserve(ui.selected);
            ui.selected = element;
            ui.hovered = null;
            ui.quiet = false;
            ui.menu.prop('hidden', true);
            ui.path.removeClass('is-expanded');
            if (element) {
                ui.resizeObserver.observe(element);
                $(element).parentsUntil(this.$wrapper).each(function() { ui.expanded.add(this); });
                if (scroll) this.scroll_workbench_element(element);
            }
            this.refresh_workbench_selection();
            this.schedule_workbench();
        },

        /** Reveals a block below the fixed toolbar without changing the active editing operation. */
        scroll_workbench_element: function(element) {
            if (!$(element).is(':visible')) return;
            var rect = element.getBoundingClientRect(), top = this.ui.bar[0].getBoundingClientRect().bottom;
            window.scrollBy({ top: rect.top - top - 20, behavior: 'instant' });
        },

        /** Mirrors the existing local controller capabilities into the shared toolbar. */
        refresh_workbench_selection: function() {
            if (!this.ui) return;
            var me = this, ui = me.ui, node = $(ui.selected);
            var focusedAction = ui.bar[0].contains(document.activeElement) ? document.activeElement.getAttribute('data-pb-action') : null;
            ui.path.empty();
            ui.actions.empty();
            ui.menu.empty().prop('hidden', true);
            ui.actions.append(me.workbench_button('insert', ui.labels.insert, 'plus').attr('aria-pressed', String(ui.inserting)));
            if (!ui.selected) {
                $('<span>').text(ui.labels.select).appendTo(ui.path);
                ui.actions.append(me.workbench_button('more', ui.labels.more, 'more').attr('aria-expanded', 'false'));
                ui.menu.append(me.workbench_paste_button());
                return;
            }
            var ancestors = node.parentsUntil(me.$wrapper, me.tagc._grid_element).get().reverse().concat(ui.selected);
            ui.path.append(me.workbench_button('ancestors', ui.labels.structure, 'structure').attr('aria-expanded', 'false'));
            ancestors.forEach(function(element, index) {
                var type = me.workbench_type(element);
                var button = $('<button>', { type: 'button', 'data-type': type, title: me.workbench_name(element) })
                    .text(ui.labels[type]).on('click', function() { if (!me.workbench_busy()) me.select_workbench_element(element, true); });
                if (index === ancestors.length - 1) button.attr('aria-current', 'location');
                ui.path.append(button);
            });
            var toolbar = node.children(me.tagc.toolbar);
            var actions = [
                ['style', 'style'], ['resize', 'resize'], ['duplicate-adjacent', 'duplicate'],
                ['before', 'plus'], ['after', 'plus'], ['previous', 'previous'], ['next', 'next'],
                ['move', 'move'], ['duplicate', 'duplicate'], ['copy', 'copy'], ['paste', 'paste'], ['add_to_favorites', 'favorite'], ['remove', 'remove']
            ];
            actions.forEach(function(entry) {
                var action = entry[0], source = action;
                if (action === 'paste') {
                    ui.menu.append(me.workbench_paste_button());
                    return;
                }
                if (action === 'copy') {
                    if (['section', 'container', 'column'].includes(me.workbench_type(node))) {
                        ui.menu.append(me.workbench_button(action, ui.labels.copy, entry[1]));
                    }
                    return;
                }
                if (['duplicate-adjacent', 'before', 'after'].includes(action)) source = 'duplicate';
                if (['previous', 'next'].includes(action)) source = 'move';
                var original = toolbar.find(me.tagc['toolbar_button_'+source]);
                if (!original.length || (['before', 'after'].includes(action) && node.hasClass(me.tag.duplicable))) return;
                var label = action === 'duplicate-adjacent' ? ui.labels.duplicate :
                    ['before', 'after', 'previous', 'next'].includes(action) ? ui.labels[action] : original.attr('data-title');
                var button = me.workbench_button(action, label, entry[1]);
                if (['previous', 'next'].includes(action)) button.prop('disabled', !me.workbench_sibling(action));
                if (action === 'resize') {
                    var resizing = node.closest('.'+me.state.is_resize_columns).length > 0;
                    button.attr('aria-pressed', String(resizing))
                        .find('span').text(me.get_actual_column_size(node)+' / '+me.options.max_col_size);
                }
                (['resize', 'duplicate-adjacent'].includes(action) ? ui.actions : ui.menu).append(button);
            });
            if (ui.menu.children().length) ui.actions.append(me.workbench_button('more', ui.labels.more, 'more').attr('aria-expanded', 'false'));
            if (focusedAction) {
                var focusTarget = ui.bar.find('[data-pb-action="'+focusedAction+'"]:visible');
                (focusTarget.length ? focusTarget : ui.actions.find('[data-pb-action=more]')).first().trigger('focus');
            }
        },

        workbench_sibling: function(direction) {
            var me = this, node = $(me.ui.selected), type = me.workbench_type(node);
            var siblings = node.parent().children(me.tagc._grid_element).filter(function() {
                return me.workbench_type(this) === type && (!node.hasClass(me.tag.duplicable) ||
                    ($(this).hasClass(me.tag.duplicable) && this.tagName === node[0].tagName));
            });
            var index = siblings.index(node) + (direction === 'previous' ? -1 : 1);
            return index >= 0 && index < siblings.length ? siblings[index] : null;
        },

        /** Reads a versioned block snapshot shared by tabs of the same origin without using the system clipboard. */
        read_workbench_clipboard: function() {
            try {
                var data = JSON.parse(window.localStorage.getItem('webjet.pagebuilder.clipboard'));
                if (data && (!Number.isFinite(data.expiresAt) || data.expiresAt <= Date.now())) {
                    window.localStorage.removeItem('webjet.pagebuilder.clipboard');
                    return null;
                }
                if (data && data.version === 1 && data.prefix === this.options.prefix &&
                    ['section', 'container', 'column'].includes(data.type) && typeof data.html === 'string' &&
                    Array.isArray(data.styles) && data.styles.every(style => typeof style.id === 'string' && typeof style.css === 'string')) return data;
            } catch (e) { /* Unavailable storage or an invalid snapshot leaves paste disabled. */ }
            return null;
        },

        /** Updates open menus and schedules expiry without replacing a paste already in progress. */
        refresh_workbench_clipboard: function() {
            var me = this, ui = me.ui;
            if (!ui) return;
            window.clearTimeout(ui.clipboardTimer);
            var data = me.read_workbench_clipboard();
            ui.bar.find('[data-pb-action=paste]').prop('disabled', !data || me.workbench_busy() || ui.inserting)
                .attr('data-title', data ? ui.labels.paste+' — '+ui.labels[data.type] : ui.labels.clipboardEmpty);
            if (data) ui.clipboardTimer = window.setTimeout(function() { me.refresh_workbench_clipboard(); }, Math.max(0, data.expiresAt - Date.now()));
        },

        workbench_paste_button: function() {
            var data = this.read_workbench_clipboard(), labels = this.ui.labels;
            return this.workbench_button('paste', labels.paste, 'paste').prop('disabled', !data)
                .attr('data-title', data ? labels.paste+' — '+labels[data.type] : labels.clipboardEmpty);
        },

        /** Copies current CKEditor data and all referenced PB styles, including the root's style. */
        copy_workbench_block: function() {
            var me = this, node = $(me.ui.selected), type = me.workbench_type(node);
            if (!['section', 'container', 'column'].includes(type) || !me.$wrapper[0].contains(node[0])) return;
            var clean = me.getSaveNode(node), styles = [], ids = new Set();
            node.find('['+me.user_style.attr_name+']').addBack('['+me.user_style.attr_name+']').each(function() {
                var id = $(this).attr(me.user_style.attr_name);
                if (ids.has(id)) return;
                ids.add(id);
                var style = $('style[style-id]').filter(function() { return $(this).attr('style-id') === id; }).first();
                if (style.length) styles.push({ id: id, css: style.text() });
            });
            try {
                window.localStorage.setItem('webjet.pagebuilder.clipboard', JSON.stringify({
                    version: 1, prefix: me.options.prefix, type: type, html: clean.html(), styles: styles,
                    expiresAt: Date.now() + 30 * 60 * 1000
                }));
            } catch (e) {
                WJ.notifyError(me.ui.labels.clipboardError);
                return;
            }
            me.refresh_workbench_clipboard();
            WJ.notifySuccess(me.ui.labels.copied, '', 5000);
        },

        /** Remaps colliding IDs and local references in a detached copy, including generated tab anchors. */
        prepare_workbench_paste_ids: function(root) {
            var elements = root.find('*').addBack(), ids = new Map(), suffix = this.user_style.counter();
            var selectorId = 'data-' + this.options.prefix + '-selector-id';
            elements.filter('[id], .tab-pane').each(function(index) {
                var oldId = this.id;
                var isTab = $(this).is('.tab-pane');
                if (!oldId && !isTab) return;
                if (!oldId || document.getElementById(oldId)) {
                    this.id = 'pb-paste-'+suffix+'-'+index;
                    if (this.hasAttribute(selectorId)) this.setAttribute(selectorId, this.id);
                    if (oldId) ids.set(oldId, this.id);
                }
                // The tab generator derives IDs from data-title again on every grid change.
                if (isTab) $(this).attr('data-title', this.id);
            });
            elements.each(function() {
                var element = this;
                ['href', 'xlink:href', 'data-target', 'data-bs-target', 'data-parent', 'data-bs-parent'].forEach(function(name) {
                    var value = element.getAttribute(name);
                    if (value && value[0] === '#' && ids.has(value.substring(1))) element.setAttribute(name, '#'+ids.get(value.substring(1)));
                });
                ['for', 'aria-labelledby', 'aria-describedby', 'aria-controls', 'aria-owns', 'headers'].forEach(function(name) {
                    var value = element.getAttribute(name);
                    if (value) element.setAttribute(name, value.split(/\s+/).map(id => ids.get(id) || id).join(' '));
                });
            });
        },

        /** Inserts a fresh snapshot only at a compatible destination generated by the workbench. */
        paste_workbench_block: function(point) {
            var me = this, ui = me.ui, data = ui.pasting;
            if (!data || point.type !== data.type || !ui.insertPoints.includes(point) || !point.parent.isConnected) return;
            var template = document.createElement('template');
            template.innerHTML = data.html;
            var block = $(template.content).children();
            if (block.length !== 1 || !block.is(me.grid[data.type])) {
                WJ.notifyError(ui.labels.clipboardError);
                return;
            }
            var elements = block.find('*').addBack(), styles = [];
            data.styles.forEach(function(style) {
                var id = me.user_style.unique_selector();
                elements.filter('['+me.user_style.attr_name+']').each(function() {
                    if ($(this).attr(me.user_style.attr_name) === style.id) $(this).attr(me.user_style.attr_name, id);
                });
                block.find('style[style-id]').filter(function() { return $(this).attr('style-id') === style.id; }).remove();
                styles.push($('<style>').attr('style-id', id).text(style.css.split(style.id).join(id)));
            });
            me.prepare_workbench_paste_ids(block);
            if (point.next) block.insertBefore(point.next);
            else if (point.previous) block.insertAfter(point.previous);
            else {
                $(point.parent).children(me.tagc.empty_placeholder).remove();
                block.prependTo(point.parent);
            }
            styles.forEach(style => style.appendTo(me.$wrapper));
            me.set_workbench_insertion(false, block[0]);
            me.mark_grid_elements();
            me.newElement = block;
            me.options.onNewElementAdded();
            me.changedElement = block;
            me.options.onGridChanged();
            me.select_workbench_element(block[0], true);
            me.focus_ckeditor_element(block);
        },

        /** Applies the outline preference without changing content, selection or toolbar actions. */
        set_workbench_guides: function(mode, remember) {
            var ui = this.ui;
            if (!['selected', 'hidden', 'all'].includes(mode)) mode = 'selected';
            ui.guideMode = mode;
            this.$wrapper.toggleClass(this.options.prefix+'-hide-guides', mode === 'hidden');
            var label = ui.labels.guides[mode], icon = {selected: 'eye', hidden: 'eye-off', all: 'layers'}[mode];
            var button = ui.bar.find('[data-pb-action=guides]');
            button.attr({'data-pb-guides': mode, 'aria-label': label, 'data-title': label}).find('span').text(label);
            button.children('svg').replaceWith(this.workbench_button('guides', label, icon).children('svg'));
            if (remember) {
                try { window.localStorage.setItem('webjet.pagebuilder.guides', mode); }
                catch (e) { /* Keep the preference for this editor session when storage is blocked. */ }
            }
            this.schedule_workbench();
        },

        /** Routes quick actions through the original move/copy and cleanup lifecycle. */
        workbench_action: function(action, invoker) {
            var me = this, ui = me.ui, node = $(ui.selected);
            ui.quiet = false;
            if (action === 'end-move') {
                me.cancel_move_grid_element();
                me.restore_workbench_focus();
                return;
            }
            if (action === 'end-resize' || (action === 'resize' && me.$wrapper.find('.'+me.state.is_resize_columns).length)) {
                me.cancel_resize_columns();
                me.restore_workbench_focus();
                return;
            }
            if (action === 'insert' || action === 'paste' || action === 'end-insert') {
                if (me.workbench_busy()) return;
                if (action !== 'end-insert' && !ui.inserting) {
                    ui.pasting = action === 'paste' ? me.read_workbench_clipboard() : null;
                    if (action === 'paste' && !ui.pasting) return;
                    ui.insertReturnAction = action;
                    me.set_workbench_insertion(true);
                    if (ui.pasting && !ui.insertPoints.length) {
                        me.set_workbench_insertion(false);
                        WJ.notifyError(ui.labels.pasteUnavailable);
                        me.restore_workbench_insertion_focus();
                        return;
                    }
                    ui.insertHint.find('[data-pb-action=end-insert]')[0].focus({ preventScroll: true });
                } else {
                    me.close_workbench_insertion();
                    if (!ui.insertClosing) me.restore_workbench_insertion_focus();
                }
                return;
            }
            if (action === 'structure' || action === 'close-structure') {
                if (!me.workbench_structure_available()) return;
                me.toggle_workbench_structure(action === 'structure' && ui.drawer.prop('hidden'));
                if (action === 'close-structure') ui.bar.find('[data-pb-action=structure]')[0].focus({ preventScroll: true });
                return;
            }
            if (ui.inserting) return;
            if (action === 'ancestors') {
                ui.path.toggleClass('is-expanded');
                $(invoker).attr('aria-expanded', String(ui.path.hasClass('is-expanded')));
                return;
            }
            if (action === 'guides') {
                me.set_workbench_guides({selected: 'hidden', hidden: 'all', all: 'selected'}[ui.guideMode], true);
                return;
            }
            if (action === 'more') {
                me.refresh_workbench_clipboard();
                var open = ui.menu.prop('hidden');
                ui.menu.prop('hidden', !open);
                $(invoker).attr('aria-expanded', String(open));
                if (open) ui.menu.find('button:enabled').first().trigger('focus');
                return;
            }
            if (me.workbench_busy()) return;
            ui.returnAction = action;
            me.toggle_workbench_structure(false);
            ui.menu.prop('hidden', true);
            ui.actions.find('[data-pb-action=more]').attr('aria-expanded', 'false');
            if (action === 'copy') {
                me.copy_workbench_block();
                me.restore_workbench_focus();
            } else if (['before', 'after'].includes(action)) {
                node.children(action === 'before' ? me.tagc.prepend : me.tagc.append).trigger('click');
            } else if (['duplicate-adjacent', 'previous', 'next'].includes(action)) {
                var target = action === 'duplicate-adjacent' ? node[0] : me.workbench_sibling(action);
                if (!target) return;
                var button = node.children(me.tagc.toolbar).find(me.tagc['toolbar_button_'+(action === 'duplicate-adjacent' ? 'duplicate' : 'move')]);
                button.trigger('click');
                me.move_grid_element_here($(target).children(action === 'previous' ? me.tagc.prepend : me.tagc.append).first());
            } else {
                node.children(me.tagc.toolbar).find(me.tagc['toolbar_button_'+action]).trigger('click');
            }
            me.refresh_workbench_selection();
            me.schedule_workbench();
        },

        restore_workbench_focus: function() {
            if (!this.ui) return;
            var ui = this.ui, bookmark = ui.bookmarks;
            if (bookmark && bookmark.editor.status === 'ready' && bookmark.editor.element.$.isConnected) {
                this.focus_ckeditor_without_scrolling(bookmark.editor, bookmark.marks);
            }
            ui.bookmarks = null;
            this.refresh_workbench_selection();
            var button = ui.bar.find('[data-pb-action="'+ui.returnAction+'"]:visible');
            (button.length ? button : ui.bar.find('[data-pb-action=more]')).first().trigger('focus');
        },

        /** Opens a temporary insertion mode without changing authored column widths or saved outline preferences. */
        set_workbench_insertion: function(open, anchor) {
            var me = this, ui = me.ui;
            var moving = me.$wrapper.hasClass(me.state.is_moving_child);
            if (!anchor) {
                var viewportTop = ui.bar[0].getBoundingClientRect().bottom;
                anchor = me.$wrapper.find(me.tagc.column+':visible').get().find(element => element.getBoundingClientRect().bottom > viewportTop) || ui.selected;
            }
            var top = anchor ? anchor.getBoundingClientRect().top : 0;
            var scroll = { x: window.scrollX, y: window.scrollY };
            me.clear_workbench_insertion();
            ui.inserting = open;
            if (!open) ui.pasting = null;
            ui.insertHint.children('[role=status]').text(ui.pasting ? ui.labels.pasteHints[ui.pasting.type] : ui.labels.insertHint);
            ui.bar.toggleClass('is-inserting', open && !moving);
            if (open) {
                ui.path.removeClass('is-expanded').find('[data-pb-action=ancestors]').attr('aria-expanded', 'false');
                ui.menu.prop('hidden', true);
                ui.actions.find('[data-pb-action=more]').attr('aria-expanded', 'false');
            }
            document.documentElement.classList.toggle('pb-insertion-open', open);
            me.$wrapper.toggleClass(me.options.prefix+'-is-inserting', open);
            ui.insertHint.prop('hidden', !open || moving);
            ui.insertLayer.prop('hidden', !open);
            me.toggle_workbench_structure(false);
            me.refresh_workbench_selection();
            if (open) {
                me.build_workbench_insertion();
                me.animate_workbench_insertion(anchor, top, scroll);
            }
            me.schedule_workbench();
            if (!open && anchor && anchor.isConnected) window.scrollBy({ top: anchor.getBoundingClientRect().top - top, behavior: 'instant' });
        },

        clear_workbench_insertion: function() {
            (this.ui.insertAnimations || []).forEach(animation => animation.cancel());
            this.ui.insertAnimations = [];
            this.ui.insertClosing = false;
            this.$wrapper.find('aside.'+this.options.prefix+'-insert-space').remove();
            this.ui.insertLayer.empty();
            this.ui.insertPoints = [];
        },

        /** Reverses the visible expansion before removing insertion helpers on user cancellation. */
        close_workbench_insertion: function() {
            var me = this, ui = me.ui;
            if (!ui.inserting || ui.insertClosing) return;
            if (window.matchMedia('(prefers-reduced-motion: reduce)').matches) {
                me.set_workbench_insertion(false);
                return;
            }
            ui.insertClosing = true;
            var viewportTop = ui.bar[0].getBoundingClientRect().bottom;
            var anchor = me.$wrapper.find(me.tagc.column+':visible').get().find(element => element.getBoundingClientRect().bottom > viewportTop);
            var top = anchor ? anchor.getBoundingClientRect().top : 0;
            var spaces = me.$wrapper.find('aside.'+me.options.prefix+'-insert-space').get();
            var elements = spaces;
            var heights = elements.map(element => element.getBoundingClientRect().height);
            var above = spaces.map(element => element.getBoundingClientRect().bottom < viewportTop);
            var opacity = getComputedStyle(ui.insertLayer[0]).opacity;
            (ui.insertAnimations || []).forEach(animation => animation.cancel());
            var animations = elements.map(function(element, index) {
                return element.animate([{ height: heights[index]+'px' }, { height: '0px' }], { duration: 220, easing: 'ease-in', fill: 'forwards' });
            });
            above.forEach(function(offscreen, index) { if (offscreen) animations[index].finish(); });
            if (window.scrollY > 1 && anchor) window.scrollBy({ top: anchor.getBoundingClientRect().top-top, behavior: 'instant' });
            animations.push(ui.insertLayer[0].animate([{ opacity: opacity }, { opacity: 0 }], { duration: 140, fill: 'forwards' }));
            ui.insertAnimations = animations;
            ui.insertLayer.find('button').prop('disabled', true);
            me.schedule_workbench();
            Promise.all(animations.map(animation => animation.finished)).then(function() {
                if (me.ui === ui && ui.insertAnimations === animations) {
                    me.set_workbench_insertion(false);
                    me.restore_workbench_insertion_focus();
                }
            }).catch(function() { /* A content click or editor teardown cancels the pending collapse. */ });
        },

        restore_workbench_insertion_focus: function() {
            var ui = this.ui, button = ui.bar.find('[data-pb-action="'+(ui.insertReturnAction || 'insert')+'"]:visible');
            (button.length ? button : ui.bar.find('[data-pb-action=more]')).first().trigger('focus');
        },

        /** Expands visible gaps in place; only gaps above the viewport need scroll compensation. */
        animate_workbench_insertion: function(anchor, top, scroll) {
            var me = this, ui = me.ui;
            var spaces = me.$wrapper.find('aside.'+me.options.prefix+'-insert-space').get();
            var elements = spaces;
            var heights = elements.map(element => element.getBoundingClientRect().height);
            ui.insertAnimations = elements.map(function(element, index) {
                var animation = element.animate([{ height: '0px' }, { height: heights[index]+'px' }], { duration: 220, easing: 'ease-out' });
                animation.pause();
                return animation;
            });
            var viewportTop = ui.bar[0].getBoundingClientRect().bottom;
            // Measure with collapsed gaps before expanding any offscreen gaps.
            var above = spaces.map(element => element.getBoundingClientRect().bottom < viewportTop);
            above.forEach(function(offscreen, index) { if (offscreen) ui.insertAnimations[index].finish(); });
            var offset = scroll.y > 1 && anchor && anchor.isConnected ? anchor.getBoundingClientRect().top - top : 0;
            window.scrollTo({ left: scroll.x, top: scroll.y + offset, behavior: 'instant' });
            ui.insertAnimations.push(ui.insertLayer[0].animate([{ opacity: 0 }, { opacity: 1 }], { duration: 140, delay: 80, fill: 'backwards' }));
            var reducedMotion = window.matchMedia('(prefers-reduced-motion: reduce)').matches;
            ui.insertAnimations.forEach(function(animation) {
                if (reducedMotion) animation.finish();
                else if (animation.playState !== 'finished') animation.play();
            });
        },

        /** Shares sibling-boundary destinations between library insertion, paste, move and duplication. */
        build_workbench_insertion: function() {
            var me = this, ui = me.ui, prefix = me.options.prefix, groups = [];
            var moving = me.$wrapper.find(me.tagc._grid_element+me.statec.is_moving).first();
            var movingType = moving.length ? me.workbench_type(moving[0]) : null;
            var duplicable = moving.hasClass(me.tag.duplicable);
            function group(parent, type) {
                if (ui.pasting && ui.pasting.type !== type) return;
                if (moving.length && (type !== movingType || moving[0] === parent || moving[0].contains(parent))) return;
                if (groups.some(item => item.parent === parent && item.type === type)) return;
                groups.push({ parent: parent, type: type });
            }
            if (duplicable) group(moving.parent()[0], movingType);
            else {
                group(me.$wrapper[0], 'section');
                me.$wrapper.find(me.tagc.section+', '+me.tagc.container+', '+me.tagc.column+', '+me.tagc.row).filter(':visible').each(function() {
                    if ($(this).closest('[data-ckeditor-instance]').length || $(this).hasClass(me.tag.duplicable)) return;
                    var type = me.workbench_type(this);
                    if (type === 'container' || type === 'column') group(this.parentElement, type);
                    if (type === 'section' && !$(this).find(me.tagc.container).length) group(this, 'container');
                    if (type === 'row' && !$(this).children(me.tagc.column).length) group(this, 'column');
                });
            }
            groups.forEach(function(item) {
                var nodes = $(item.parent).children(duplicable ? me.tagc.duplicable : me.tagc[item.type]).filter(':visible').filter(function() {
                    return !duplicable || (this.tagName === moving[0].tagName && me.workbench_type(this) === movingType);
                }).get();
                var points = [];
                for (var i = 0; i <= nodes.length; i++) {
                    var next = nodes[i], previous = nodes[i-1];
                    if (moving.length && !me.duplicate && (next === moving[0] || previous === moving[0])) continue;
                    var source = next ? $(next).children(me.tagc.prepend) : previous ? $(previous).children(me.tagc.append) :
                        $(item.parent).children(me.tagc.empty_placeholder).find(me.tagc.empty_placeholder_button);
                    if (!nodes.length && item.type === 'section') source = me.$wrapper.find(me.tagc.empty_placeholder_wrapper+' '+me.tagc.empty_placeholder_button);
                    if (!source.length) continue;
                    var position = next ? ui.labels.insertBefore+' “'+me.workbench_name(next)+'”' :
                        previous ? ui.labels.insertAfter+' “'+me.workbench_name(previous)+'”' : ui.labels.insertStart;
                    var label = (ui.labels.insertTypes[item.type] || ui.labels[item.type])+' '+position.charAt(0).toLocaleLowerCase()+position.slice(1);
                    var point = { type: item.type, parent: item.parent, next: next, previous: previous, source: source.first(), label: label, position: position };
                    point.element = $('<div>', { 'class': prefix+'-insert-point', 'data-type': item.type }).appendTo(ui.insertLayer);
                    point.button = me.workbench_button('insert-here', label, 'plus').appendTo(point.element);
                    point.button.children('span').text(ui.labels[item.type]);
                    point.button.on('click', function(point) { return function() { me.open_workbench_insertion(point); }; }(point));
                    point.button.on('focus', function(point) { return function() {
                        var rect = point.button[0].getBoundingClientRect(), top = ui.bar[0].getBoundingClientRect().bottom;
                        if (rect.top < top || rect.bottom > window.innerHeight) {
                            window.scrollBy(0, rect.top - top - 60);
                            me.position_workbench_insertion(top);
                        }
                    }; }(point));
                    points.push(point);
                    ui.insertPoints.push(point);
                    // Duplicable items can live inside CKEditor; never add layout helpers to their editable content.
                    if (duplicable) point.element.addClass('is-horizontal');
                    else if (item.type !== 'column' || !nodes.length) me.create_workbench_insert_space(point);
                }
                if (item.type === 'column' && nodes.length) me.prepare_workbench_column_points(points, nodes);
            });
            // Keep keyboard order aligned with the authored document, including nested destinations.
            ui.insertPoints.sort(function(a, b) {
                var first = (a.space || a.source)[0], second = (b.space || b.source)[0];
                return first === second ? 0 : first.compareDocumentPosition(second) & Node.DOCUMENT_POSITION_FOLLOWING ? -1 : 1;
            }).forEach(point => ui.insertLayer.append(point.element));
            ui.insertWidth = window.innerWidth;
        },

        create_workbench_insert_space: function(point) {
            var space = $('<aside>', { 'class': this.options.prefix+'-insert-space', 'aria-hidden': 'true', contenteditable: 'false' });
            if (point.next) space.insertBefore(point.next);
            else if (point.previous) space.insertAfter(point.previous);
            else space.prependTo(point.parent);
            point.space = space;
            point.element.addClass('is-horizontal');
            return space;
        },

        /** Places wrapped boundaries between visual rows while keeping side destinations alongside their columns. */
        prepare_workbench_column_points: function(points, nodes) {
            var me = this, rows = [];
            nodes.forEach(function(node) {
                var rect = node.getBoundingClientRect(), row = rows[rows.length-1];
                if (!row || rect.top >= row.bottom - 1) rows.push(row = { nodes: [], bottom: rect.bottom });
                row.nodes.push(node);
                row.bottom = Math.max(row.bottom, rect.bottom);
            });
            points.forEach(function(point) {
                var row = rows.find(row => row.nodes.includes(point.next || point.previous));
                if ((point.next && point.previous && !row.nodes.includes(point.previous)) ||
                    (window.innerWidth < 768 && rows.length === nodes.length && (!point.next || !point.previous))) {
                    me.create_workbench_insert_space(point);
                }
            });
        },

        position_workbench_insertion: function(top) {
            var me = this, ui = me.ui;
            var available = me.workbench_structure_available();
            ui.insertLayer.css('top', top).prop('hidden', !ui.inserting || !available || document.body.classList.contains('is-view-mode'));
            if (!ui.inserting) return;
            if (ui.insertWidth !== window.innerWidth && available && !ui.insertClosing) {
                me.clear_workbench_insertion();
                me.build_workbench_insertion();
            }
            ui.insertPoints.forEach(function(point) {
                var anchor = point.next || point.previous || point.parent;
                point.element.prop('hidden', !anchor.isConnected || !$(anchor).is(':visible'));
                if (!anchor.isConnected) return;
                if (point.space) {
                    var rect = point.space[0].getBoundingClientRect();
                    point.element.css({ left: Math.max(8, rect.left), top: rect.top-top, width: Math.min(window.innerWidth-8, rect.right)-Math.max(8, rect.left), height: rect.height });
                } else if (point.element.hasClass('is-horizontal')) {
                    var rect = anchor.getBoundingClientRect();
                    var y = point.next ? rect.top : rect.bottom;
                    if (point.next && point.previous) y = (point.previous.getBoundingClientRect().bottom+rect.top)/2;
                    point.element.css({ left: Math.max(8, rect.left), top: y-top, width: Math.min(window.innerWidth-8, rect.right)-Math.max(8, rect.left), height: 0 });
                } else {
                    var rect = anchor.getBoundingClientRect();
                    var x = point.next ? rect.left : rect.right;
                    if (point.next && point.previous) x = (point.previous.getBoundingClientRect().right+rect.left)/2;
                    var radius = window.matchMedia('(pointer: coarse)').matches ? 22 : 16;
                    if (!point.previous) x -= radius - parseFloat(getComputedStyle(anchor).paddingLeft)/2;
                    if (!point.next) x += radius - parseFloat(getComputedStyle(anchor).paddingRight)/2;
                    point.element.css({ left: Math.max(radius, Math.min(window.innerWidth-radius, x)), top: rect.top+rect.height/2-top, height: rect.height });
                }
                var buttonRect = point.button[0].getBoundingClientRect();
                var tooltipHalfWidth = Math.min(160, (window.innerWidth-32)/2);
                var center = (buttonRect.left+buttonRect.right)/2;
                point.button.attr('data-tooltip-align', center < tooltipHalfWidth+16 ? 'left' : center > window.innerWidth-tooltipHalfWidth-16 ? 'right' : null);
                point.button.attr('data-tooltip-above', buttonRect.bottom > window.innerHeight-100 ? '' : null);
            });
        },

        open_workbench_insertion: function(point) {
            var ui = this.ui;
            if (!ui.inserting || ui.insertClosing || !this.workbench_structure_available() || !point.source[0].isConnected) return;
            if (this.$wrapper.hasClass(this.state.is_moving_child)) {
                this.move_grid_element_here(point.source);
                return;
            }
            if (ui.pasting) {
                this.paste_workbench_block(point);
                return;
            }
            ui.insertPending = point;
            ui.insertScroll = { x: window.scrollX, y: window.scrollY };
            this.show_library_tab(point.source);
            this.schedule_workbench();
        },

        toggle_workbench_structure: function(open) {
            var ui = this.ui;
            ui.drawer.prop('hidden', !open);
            ui.bar.find('[data-pb-action=structure]').attr('aria-expanded', String(open));
            if (open) {
                ui.treeDirty = true;
                ui.treeRevealSelection = true;
                this.schedule_workbench();
                ui.search.trigger('focus');
            }
        },

        /** Navigates to a destination in operation modes and selects normally outside them. */
        activate_workbench_tree_item: function(item) {
            var ui = this.ui, element = $(item).data('element');
            var navigating = ui.inserting || this.$wrapper.hasClass(this.state.is_moving_child);
            this.toggle_workbench_branch(item, true);
            if (navigating) {
                ui.treeTarget = element;
                this.scroll_workbench_element(element);
            } else this.select_workbench_element(element, true);
            if (navigating || window.innerWidth < 768) {
                this.toggle_workbench_structure(false);
                ui.bar.find('[data-pb-action=structure]')[0].focus({ preventScroll: true });
            } else item.focus({ preventScroll: true });
        },

        /** Builds the structure on opening or searching, preserving expansion and manual scrolling. */
        render_workbench_tree: function() {
            var me = this, ui = me.ui, query = ui.search.val().trim().toLocaleLowerCase();
            var focused = $(document.activeElement).data('element');
            var tree = ui.tree[0], scrollTop = tree.scrollTop;
            ui.tree.empty();
            ui.treeNodes.clear();
            var elements = me.$wrapper.find(me.tagc._grid_element+', [data-ckeditor-instance]').filter(function() {
                return me.workbench_target(this) === this;
            }).get();
            var allowed = new Set(elements);
            var visible = new Set();
            elements.forEach(function(element) {
                if (!query || (ui.labels[me.workbench_type(element)]+' '+me.workbench_name(element)).toLocaleLowerCase().includes(query)) {
                    visible.add(element);
                    $(element).parentsUntil(me.$wrapper).each(function() { if (allowed.has(this)) visible.add(this); });
                }
            });
            elements.forEach(function(element) {
                if (!visible.has(element)) return;
                var type = me.workbench_type(element), parent = $(element).parents().get().find(ancestor => ui.treeNodes.has(ancestor));
                var list = parent ? ui.treeNodes.get(parent).children('[role=group]') : ui.tree;
                if (parent && !list.length) {
                    var parentItem = ui.treeNodes.get(parent), expanded = query.length > 0 || ui.expanded.has(parent);
                    parentItem.attr('aria-expanded', String(expanded));
                    parentItem.find('[data-pb-expand]').first().prop('hidden', false);
                    list = $('<ul>', { role: 'group', hidden: !expanded }).appendTo(parentItem);
                }
                var item = $('<li>', { role: 'treeitem', tabindex: -1, 'aria-selected': String(element === (ui.treeTarget || ui.selected)), 'data-type': type }).data('element', element);
                var row = $('<div>').appendTo(item);
                $('<button>', { type: 'button', tabindex: -1, 'data-pb-expand': '', hidden: true, 'aria-label': ui.labels[type] }).text('›').appendTo(row);
                $('<span>', { 'class': me.options.prefix+'-structure-dot', 'aria-hidden': 'true' }).appendTo(row);
                $('<span>').append($('<small>').text(ui.labels[type]), $('<span>').text(me.workbench_name(element))).appendTo(row);
                if (!$(element).is(':visible')) $('<span>', { 'class': me.options.prefix+'-structure-hidden', title: ui.labels.hidden }).text(ui.labels.hidden).appendTo(row);
                list.append(item);
                ui.treeNodes.set(element, item);
            });
            ui.noResults.prop('hidden', visible.size > 0);
            var active = ui.treeNodes.get(focused) || ui.treeNodes.get(ui.treeTarget || ui.selected) || ui.tree.children().first();
            if (active && !active.is(':visible')) active = ui.tree.find('[role=treeitem]:visible').first();
            if (active && active.length) {
                active.attr('tabindex', 0);
                if (focused) active[0].focus({ preventScroll: true });
            }
            // Emptying the tree temporarily removes its scroll range, so restore it after rebuilding.
            tree.scrollTop = scrollTop;
            ui.treeDirty = false;
        },

        /** Updates the selected row in place without rebuilding the structure snapshot. */
        refresh_workbench_tree_selection: function() {
            var me = this, ui = me.ui, tree = ui.tree[0];
            ui.tree.find('[aria-selected=true]').attr('aria-selected', 'false');
            var selected = ui.treeNodes.get(ui.treeTarget || ui.selected);
            if (selected) {
                selected.attr('aria-selected', 'true');
                selected.parentsUntil(ui.tree, '[role=treeitem]').each(function() { me.toggle_workbench_branch(this, true); });
            }
            var active = tree.contains(document.activeElement) ? $(document.activeElement).closest('[role=treeitem]') : selected;
            ui.tree.find('[tabindex=0]').attr('tabindex', -1);
            (active && active.length ? active : ui.tree.find('[role=treeitem]:visible').first()).attr('tabindex', 0);
            if (selected && selected.is(':visible')) {
                var bounds = tree.getBoundingClientRect(), row = selected.children('div')[0].getBoundingClientRect();
                if (row.top < bounds.top) tree.scrollTop += row.top - bounds.top;
                else if (row.bottom > bounds.bottom) tree.scrollTop += row.bottom - bounds.bottom;
            }
            ui.treeRevealSelection = false;
        },

        toggle_workbench_branch: function(item, expand) {
            var node = $(item), element = node.data('element');
            if (!node.is('[aria-expanded]')) return;
            if (expand === undefined) expand = node.attr('aria-expanded') !== 'true';
            node.attr('aria-expanded', String(expand)).children('[role=group]').prop('hidden', !expand);
            if (expand) this.ui.expanded.add(element);
            else this.ui.expanded.delete(element);
        },

        workbench_tree_key: function(e) {
            if (!this.workbench_structure_available()) return;
            var item = $(e.target).closest('[role=treeitem]'), nodes = this.ui.tree.find('[role=treeitem]:visible');
            if (!item.length) return;
            var index = nodes.index(item), next;
            if (e.key === 'ArrowDown') next = nodes[Math.min(index + 1, nodes.length - 1)];
            else if (e.key === 'ArrowUp') next = nodes[Math.max(index - 1, 0)];
            else if (e.key === 'Home') next = nodes[0];
            else if (e.key === 'End') next = nodes[nodes.length - 1];
            else if (e.key === 'ArrowRight') {
                if (item.attr('aria-expanded') === 'true') next = item.children('[role=group]').children()[0];
                else this.toggle_workbench_branch(item, true);
            } else if (e.key === 'ArrowLeft') {
                if (item.attr('aria-expanded') === 'true') this.toggle_workbench_branch(item, false);
                else next = item.parent().closest('[role=treeitem]')[0];
            } else if (e.key === 'Enter' || e.key === ' ') {
                this.activate_workbench_tree_item(item[0]);
            } else return;
            e.preventDefault();
            e.stopPropagation();
            if (next) {
                nodes.attr('tabindex', -1);
                $(next).attr('tabindex', 0).trigger('focus');
            }
        },

        /** Positions selection and hover outlines with identical geometry, suppressing shared ancestors on hover. */
        render_workbench_outlines: function(outlines, elements, top, hover, selectedElements, resizing) {
            var me = this, bounds;
            while (outlines.length < elements.length) {
                outlines = outlines.add($('<div>', { 'class': me.options.prefix+'-outline'+(hover ? ' is-hover' : ''), hidden: true }).appendTo(me.ui.layer));
            }
            outlines.each(function(index) {
                var target = elements[index], outline = $(this);
                outline.prop('hidden', !target || (hover && selectedElements.includes(target)))
                    .toggleClass('is-quiet', !hover && !!target && me.ui.quiet && !resizing)
                    .toggleClass('is-ancestor', hover && index > 0)
                    .toggleClass('is-resize-active', !!target && !!resizing && target === me.ui.resizeActive);
                if (!target) return;
                var rect = target.getBoundingClientRect(), type = me.workbench_type(target);
                // Resizable columns are peers, not a chain of enclosing ancestors.
                if (resizing) { bounds = null; type = 'column'; }
                if (type === 'row' && $(target).hasClass(me.tag.duplicable)) type = 'item';
                // Keep every ancestor outside its child, even when their actual edges coincide.
                bounds = {
                    left: Math.min(rect.left, bounds ? bounds.left : rect.left) - 4,
                    top: Math.min(rect.top, bounds ? bounds.top : rect.top) - 4,
                    right: Math.max(rect.right, bounds ? bounds.right : rect.right) + 4,
                    bottom: Math.max(rect.bottom, bounds ? bounds.bottom : rect.bottom) + 4
                };
                outline.attr('data-type', type).css({ left: bounds.left, top: bounds.top - top, width: bounds.right - bounds.left, height: bounds.bottom - bounds.top });
            });
            return outlines;
        },

        /** Coalesces geometry reads; selection chrome never participates in the page grid. */
        schedule_workbench: function() {
            var me = this, ui = me.ui;
            if (!ui || ui.frame !== null) return;
            ui.frame = window.requestAnimationFrame(function() {
                ui.frame = null;
                if (ui.selected && !me.$wrapper[0].contains(ui.selected)) me.select_workbench_element(null);
                var resizeColumns = me.$wrapper.find('.'+me.state.is_resize_columns).find(me.tagc.column).filter(':visible');
                var resizing = resizeColumns.length > 0, columnPrefix = me.get_actual_screen_size();
                if (!resizeColumns.is(ui.resizeActive)) ui.resizeActive = null;
                resizeColumns.each(function() {
                    var control = $(this).children(me.tagc.size_changer);
                    control.toggleClass('is-resize-active', this === ui.resizeActive)
                        .toggleClass('is-narrow', control[0].getBoundingClientRect().width < parseFloat(control[0].style.width));
                });
                if (resizing) {
                    if (ui.columnPrefix !== columnPrefix) resizeColumns.each(function() { me.update_column_size_label($(this)); });
                    var suffix = me.get_column_size_suffix(), device = ui.labels.resizeCustom;
                    if (typeof window.pbScreenSizePrefix !== 'function') {
                        device = columnPrefix === me.column.valid_prefixes[0] ? ui.labels.resizeMobile : columnPrefix === me.column.valid_prefixes[2] ? ui.labels.resizeTablet : ui.labels.resizeDesktop;
                    }
                    var description = (suffix ? suffix+' — ' : '')+device;
                    if (ui.resizeHint.find('strong').text() !== description) ui.resizeHint.find('strong').text(description);
                }
                ui.columnPrefix = columnPrefix;
                // Include the mode hint in toolbar and outline geometry in this same frame.
                var resizeStarted = resizing && !ui.bar.hasClass('is-resizing');
                ui.bar.toggleClass('is-resizing', resizing);
                ui.resizeHint.prop('hidden', !resizing);
                if (resizeStarted) {
                    ui.path.removeClass('is-expanded').find('[data-pb-action=ancestors]').attr('aria-expanded', 'false');
                    ui.menu.prop('hidden', true);
                    ui.actions.find('[data-pb-action=more]').attr('aria-expanded', 'false');
                    ui.resizeHint.find('[data-pb-action=end-resize]')[0].focus({ preventScroll: true });
                }
                var moving = me.$wrapper.hasClass(me.state.is_moving_child);
                if (!moving && !ui.inserting) ui.treeTarget = null;
                var moveStarted = moving && !ui.bar.hasClass('is-moving');
                ui.bar.toggleClass('is-moving', moving);
                ui.moveHint.prop('hidden', !moving);
                if (moveStarted) {
                    ui.moveHint.find('[role=status]').text(me.duplicate ? ui.labels.duplicateHint : ui.labels.moveHint);
                    ui.moveHint.find('[data-pb-action=end-move]')[0].focus({ preventScroll: true });
                }
                // Reserve the last rendered toolbar height when no inline editor remains.
                var editorToolbarHeight = ui.editorToolbar.outerHeight();
                if (editorToolbarHeight > 0) ui.editorToolbarHeight = editorToolbarHeight;
                ui.toolbarContent.css('min-height', ui.editorToolbarHeight || 90);
                var contentBottom = ui.toolbarContent.length ? ui.toolbarContent[0].getBoundingClientRect().bottom : 0;
                if (ui.toolbarHost.length) {
                    var hostTop = ui.toolbarHost[0].getBoundingClientRect().top;
                    ui.bar.css('top', Math.max(0, contentBottom - hostTop));
                    var height = Math.max(0, contentBottom - hostTop) + ui.bar[0].getBoundingClientRect().height;
                    if (ui.hostHeight !== height) {
                        ui.hostHeight = height;
                        ui.toolbarHost[0].style.setProperty('height', height+'px', 'important');
                        ui.placeholder.each(function() { this.style.setProperty('height', height+'px', 'important'); this.style.setProperty('margin-bottom', '0px'); });
                    }
                }
                var top = Math.max(0, ui.bar[0].getBoundingClientRect().bottom);
                ui.layer.css('top', top);
                ui.drawer.css('top', top + 8);
                var element = moving ? ui.hovered : ui.selected;
                var obstructed = me.$wrapper.hasClass(me.state.is_modal_open) || me.$wrapper.hasClass(me.state.is_library_active);
                ui.layer.toggleClass('is-resizing', resizing);
                var showGuides = (resizing || ui.guideMode !== 'hidden') && !ui.inserting && !obstructed && !document.body.classList.contains('is-view-mode');
                var visible = showGuides && element && element.isConnected && $(element).is(':visible');
                var elements = visible ? [element] : [];
                if (visible && ui.guideMode === 'all') elements = elements.concat($(element).parentsUntil(me.$wrapper, me.tagc._grid_element).get());
                if (resizing) elements = showGuides ? resizeColumns.get() : [];
                ui.outlines = me.render_workbench_outlines(ui.outlines, elements, top, false, [], resizing);
                var hovered = ui.hovered;
                var hoverElements = showGuides && !resizing && !moving && !ui.quiet && hovered && me.$wrapper[0].contains(hovered) && $(hovered).is(':visible') ? [hovered] : [];
                if (hoverElements.length && ui.guideMode === 'all') hoverElements = hoverElements.concat($(hovered).parentsUntil(me.$wrapper, me.tagc._grid_element).get());
                ui.hoverOutlines = me.render_workbench_outlines(ui.hoverOutlines, hoverElements, top, true, elements);
                if (ui.treeDirty && !ui.drawer.prop('hidden')) me.render_workbench_tree();
                if (ui.treeRevealSelection && !ui.drawer.prop('hidden')) me.refresh_workbench_tree_selection();
                var busy = me.workbench_busy();
                me.position_workbench_insertion(top);
                ui.path.find('button').prop('disabled', busy || ui.inserting);
                var structureAvailable = me.workbench_structure_available();
                if (!structureAvailable) me.toggle_workbench_structure(false);
                ui.actions.find('button').each(function() {
                    var action = this.getAttribute('data-pb-action');
                    this.disabled = (busy && !(resizing && action === 'resize')) || (ui.inserting && action !== 'insert') || (['previous', 'next'].includes(action) && !me.workbench_sibling(action)) || (action === 'paste' && !me.read_workbench_clipboard());
                });
                ui.bar.find('[data-pb-action=structure]').prop('disabled', !structureAvailable);
                ui.bar.find('[data-pb-action=guides]').prop('disabled', busy || ui.inserting);
                ui.bar.find('[data-pb-action=end-insert]').prop('disabled', busy);
                ui.bar.find('[data-pb-action=resize]').attr('aria-pressed', String(resizing)).find('span').text(ui.selected ? me.get_actual_column_size($(ui.selected))+' / '+me.options.max_col_size : '');
                var width = window.innerWidth, size = width < 768 ? 'phone' : width < 1200 ? 'tablet' : 'desktop';
                $('.exit-inline-editor a[href*="pbSetWindowSize"]').each(function() {
                    $(this).attr('aria-pressed', String(this.getAttribute('href').includes("'"+size+"'")));
                });
                if ((ui.insertAnimations || []).some(animation => animation.playState === 'running')) me.schedule_workbench();
            });
        },

        destroy_workbench: function() {
            var ui = this.ui;
            if (!ui) return;
            if (ui.frame !== null) window.cancelAnimationFrame(ui.frame);
            window.clearTimeout(ui.clipboardTimer);
            ui.resizeObserver.disconnect();
            ui.observer.disconnect();
            this.clear_workbench_insertion();
            document.documentElement.classList.remove('pb-insertion-open');
            window.removeEventListener('scroll', ui.layoutHandler, true);
            window.removeEventListener('resize', ui.layoutHandler);
            window.removeEventListener('storage', ui.clipboardHandler);
            document.removeEventListener('keydown', ui.escapeHandler, true);
            document.removeEventListener('keyup', ui.escapeUpHandler, true);
            document.removeEventListener('pointerdown', ui.outsideHandler);
            this.$wrapper[0].removeEventListener('load', ui.layoutHandler, true);
            this.$wrapper.off('.workbench').removeClass(this.options.prefix+'-has-workbench '+this.options.prefix+'-hide-guides '+this.options.prefix+'-is-inserting');
            ui.bar.add(ui.drawer).add(ui.layer).add(ui.insertLayer).remove();
            if (ui.oldHostStyle === undefined) ui.toolbarHost.removeAttr('style');
            else ui.toolbarHost.attr('style', ui.oldHostStyle);
            if (ui.oldToolbarContentStyle === undefined) ui.toolbarContent.removeAttr('style');
            else ui.toolbarContent.attr('style', ui.oldToolbarContentStyle);
            if (ui.oldPlaceholderStyle === undefined) ui.placeholder.removeAttr('style');
            else ui.placeholder.attr('style', ui.oldPlaceholderStyle);
            this.ui = null;
        },

        /*==================================================================
        /*====================|> GET CLEAR DATA
        /*=================================================================*/

        getClone: function() {
            return $(this.$wrapper).clone(true);
        },

        /** Removes nested controls before CKEditor formats them into whitespace in the exported HTML. */
        configure_editor_output: function(editor) {
            if (editor._.pageBuilderOutputFilter) return;
            var temporaryClasses = [this.tag.toolbar, this.tag._plus_button, this.tag._highlighter,
                this.tag.dimmer, this.tag.empty_placeholder, this.tag.connection_button,
                this.tag.size_changer, this.options.prefix+'-insert-space'];
            editor.dataProcessor.htmlFilter.addRules({
                elements: {
                    aside: function(element) {
                        var classes = (element.attributes['class'] || '').split(/\s+/);
                        if (temporaryClasses.some(function(name) { return classes.indexOf(name) !== -1; })) return false;
                    }
                }
            }, { applyToAll: true });
            editor._.pageBuilderOutputFilter = true;
        },

        /** Removes CKEditor caret paragraphs from application-only content, preserving any additional authored content. */
        get_application_editor_data: function(editor) {
            var html = editor.getData(), pattern = /!INCLUDE\((.*?)\)!/gi;
            var remainder = html.replace(pattern, '').replace(/<\/?p>|<br\s*\/?>|&nbsp;|[\s\u200b]/gi, '');
            return remainder.length ? html : (html.match(pattern) || []).join('');
        },

        /**
         * Collapses old blank lines in a copy, using the live DOM to respect inherited white-space styles.
         * Run before changing the clone's structure so both text walkers visit corresponding nodes.
         * @param {Element} source Live element with the template's computed styles.
         * @param {Element} clone Unmodified clone whose whitespace may be normalized.
         */
        clean_cloned_whitespace: function(source, clone) {
            var sourceWalker = document.createTreeWalker(source, NodeFilter.SHOW_TEXT);
            var cloneWalker = document.createTreeWalker(clone, NodeFilter.SHOW_TEXT);
            var text;
            while ((text = sourceWalker.nextNode())) {
                var copy = cloneWalker.nextNode(), value = text.nodeValue;
                // Only ASCII whitespace is formatting; NBSP and text content must remain untouched.
                if (!/^[\t\n\f\r ]*$/.test(value) || !/\n[\t\n\f\r ]*\n/.test(value)) continue;
                var parent = text.parentElement;
                if (parent.closest('pre, code, textarea, script, style, template, xmp, plaintext, listing')) continue;
                var whiteSpace = window.getComputedStyle(parent).whiteSpace;
                if (whiteSpace !== 'normal' && whiteSpace !== 'nowrap') continue;
                // Keep one newline as a separator between inline elements, including the final indentation.
                copy.nodeValue = value.replace(/\n(?:[\t \r\f]*\n)+/g, '\n');
            }
        },

        /** Serializes editor content before removing temporary decorations from a detached clone. */
        getSaveNode: function(element) {
            var me = this, source = element ? $(element) : me.$wrapper;
            var node = element ? $('<div>').append(source.clone()) : me.getClone();
            var editorElements = source.find('[data-ckeditor-instance]');
            if (element) editorElements = editorElements.addBack('[data-ckeditor-instance]');
            source.each(function(index) {
                me.clean_cloned_whitespace(this, element ? node.children()[index] : node[index]);
            });
            node.find('[data-ckeditor-instance]').each(function(index) {
                var editor = CKEDITOR.instances[$(this).attr('data-ckeditor-instance')];
                // Persisted markers may refer to a missing editor or another region; retain their cloned HTML.
                if (!editor || !editor.element || editor.element.$ !== editorElements[index]) return;
                me.configure_editor_output(editor);
                var html = $(this).hasClass(me.tag.temp_wrapper) ? me.get_application_editor_data(editor) : editor.getData();
                $(this).html(html);
            });
            node = me.getClearNode(node);
            me.clearEditorAttributes(node);
            node.find(me.tagc.temp_wrapper).each(function() {
                $(this).replaceWith($(this).contents());
            });
            return node;
        },

        getClearNode: function(clone = null) {

            if (clone === null) clone = this.getClone();

            clone = this.remove_elements(clone);
            clone = this.remove_attributes(clone);

            var prefix = this.options.prefix;

            var node = $(clone);

            // <%--//odstran prazdne atributy--%>
            var removeAttrs = ["data-"+prefix+"-selector-class", "data-"+prefix+"-selector-id", "id"];
            for (var i=0; i<removeAttrs.length; i++)
            {
                var attrName = removeAttrs[i];
                node.find("*["+attrName+"=\"\"]").removeAttr(attrName);
            }

            return node;

        },

        /*==================================================================
        /*====================|> Remove CK Editor classes and attributes
        /*=================================================================*/

        clearEditorAttributes: function(node) {
            // <%--//musime odstranit vsetky CKeditor atributy a CSS triedy--%>
            var editorElements = node.find("*[class*='editableElement'], [data-ckeditor-instance]");
            editorElements.removeAttr("contenteditable data-ckeditor-instance tabindex spellcheck role aria-label aria-readonly aria-multiline");
            editorElements.attr('style', function(i, style)
            {
                // <%--//ckeditor vklada position:relative do elementu--%>
                return style && style.replace(/position[^;]+;?/g, '').trim();
            });
            editorElements.removeClass("editableElement cke_editable cke_editable_inline cke_contents_ltr cke_show_borders cke_focus");

            var htmlCode = node.html();
            if (htmlCode.indexOf("\""+this.options.prefix+"-")!=-1) {
                //odstran zabudnute PB elementy, ak je napr. vnoreny section do col a podobne nezmysly

                //console.log("htmlCode1=", htmlCode, "me=", this);
                var me = this;

                node.find("aside."+me.tag.toolbar).remove();
                node.find("aside."+me.tag.append).remove();
                node.find("aside."+me.tag.prepend).remove();
                node.find("aside."+me.tag._highlighter).remove();
                node.find("aside."+me.tag.dimmer).remove();
                node.find("aside."+me.tag.empty_placeholder).remove();
                node.find("aside."+me.tag.connection_button).remove();
                node.find("aside."+me.tag.connection_button).remove();
                node.find("aside."+me.tag.size_changer).remove();

                node.find("."+me.tag._grid_element)
                    .removeClass(function() { return this.tagName === 'DIV' && me.tag.section === me.tag.editable_section ? '' : me.tag.section; })
                    .removeClass(me.tag.container)
                    .removeClass(me.tag.row)
                    .removeClass(me.tag.column)
                    .removeClass(me.tag.duplicable)
                    //.removeClass(me.tag.editable_section)
                    //.removeClass(me.tag.editable_container)
                    .removeClass(me.tag.editable_element)
                    .removeClass(me.tag._grid_element);

                for (const key in me.state) {
                    //console.log(key);
                    let value = me.state[key];
                    if (typeof value === "string") {
                        //console.log("Removing class: "+value);
                        node.find("."+value)
                            .removeClass(value);
                    }
                }

                //htmlCode = $html.html();
            }

            // <%--//odstran prazdne style atributy--%>
            node.find("*[style=\"\"]").removeAttr("style");

            // <%--//odstran prazdne class atributy--%>
            node.find("*[class=\"\"]").removeAttr("class");
        },

        /*==================================================================
        /*====================|> DESTROY NINJA PAGE BUILDER
        /*=================================================================*/

        destroy: function() {
            this.destroy_workbench();
            this.unbind_events();
            this.remove_elements();
            this.remove_attributes();
            this.$wrapper.removeData();
        },

        /*==================================================================
        /*====================|> SET ALL SETTINGS
        /*=================================================================*/

        set_settings: function() {

            var me = this,
                prefix = me.options.prefix+'-';

            me.tag = {
                wrapper:                        prefix+'wrapper',

                _grid_element:                  prefix+'grid-element',
                section:                        prefix+'section',
                container:                      prefix+'container',
                row:                            prefix+'row',
                column:                         prefix+'column',
                temp_wrapper:                   prefix+'temp-wrapper',
                duplicable:                     prefix+'duplicable-element',
                column_content:                 prefix+'column__content',
                content:                        prefix+'content',

                editable_section:               'pb-section',
                editable_container:             'pb-container',
                editable_content:                prefix+'content',
                editable_element:                prefix+'editable',
                not_editable_element:            prefix+'not-editable',

                section_style_prefix:           'pb-style-section',
                container_style_prefix:         'pb-style-container',
                column_style_prefix:            'pb-style-column',

                _highlighter:                   prefix+'highlighter',
                highlighter_top:                prefix+'highlighter__top',
                highlighter_bottom:             prefix+'highlighter__bottom',
                highlighter_left:               prefix+'highlighter__left',
                highlighter_right:              prefix+'highlighter__right',

                dimmer:                         prefix+'dimmer',

                size_changer:                   prefix+'size-changer',
                size_changer_up:                prefix+'size-changer__up',
                size_changer_down:              prefix+'size-changer__down',
                size_changer_number:            prefix+'size-changer__number',

                toolbar:                        prefix+'toolbar',
                toolbar_content:                prefix+'toolbar__content',

                _toolbar_button:                prefix+'toolbar-button',
                toolbar_button_style:           prefix+'toolbar-button__style',
                toolbar_button_remove:          prefix+'toolbar-button__remove',
                toolbar_button_resize:          prefix+'toolbar-button__resize',
                toolbar_button_move:            prefix+'toolbar-button__move',
                toolbar_button_add_to_favorites:prefix+'toolbar-button__add_to_favorites',
                toolbar_button_duplicate:       prefix+'toolbar-button__duplicate',

                _plus_button:                   prefix+'plus-button',
                append:                         prefix+'append',
                prepend:                        prefix+'prepend',

                connection_button:              prefix+'connection-button',
                connection_reference:           prefix+'connection-reference',

                empty_placeholder:              prefix+'empty-placeholder',
                empty_placeholder_wrapper:      prefix+'empty-placeholder-wrapper',
                empty_placeholder_button:       prefix+'empty-placeholder__button',

                modal:                          prefix+'modal',
                modal_header:                   prefix+'modal__header',
                modal_header_button_show:       prefix+'modal__header__button-show',
                modal_header_button_close:      prefix+'modal__header__button-close',
                modal_content:                  prefix+'modal__content',
                modal_footer:                   prefix+'modal__footer',
                modal_footer_button_close:      prefix+'modal__footer__button-close',
                modal_footer_button_save:       prefix+'modal__footer__button-save',
                modal_footer_button_reset:      prefix+'modal__footer__button-reset',

                modal_zindex:                   prefix+'modal--z-index',

                style_input_group:              prefix+'style-input-group',

                style_input_group_four_in_row:                        prefix+'style-input-group-four-in-row',
                style_input_group_four_in_row_tools:                  prefix+'style-input-group-four-in-row-tools',
                style_input_group_four_in_row_checkbox:               prefix+'style-input-group-four-in-row-checkbox',
                style_input_group_four_in_row_checkbox_all:           prefix+'style-input-group-four-in-row-all',
                style_input_group_four_in_row_checkbox_first_second:  prefix+'style-input-group-four-in-row-first-second',
                style_input_group_four_in_row_checkbox_third_fourth:  prefix+'style-input-group-four-in-row-third-fourth',
                style_input_group_four_in_row_first:                  prefix+'style-input-group-four-in-row-first',
                style_input_group_four_in_row_second:                 prefix+'style-input-group-four-in-row-second',
                style_input_group_four_in_row_third:                  prefix+'style-input-group-four-in-row-third',
                style_input_group_four_in_row_fourth:                 prefix+'style-input-group-four-in-row-fourth',

                style_input_group_headline:     prefix+'style-input-group-headline',
                style_input_group_content:      prefix+'style-input-group-content',
                style_input_wrapper:            prefix+'style-input-wrapper',
                style_input:                    prefix+'style-input',
                style_label:                    prefix+'style-label',

                notify:                         prefix+'notify',
                notify_header:                  prefix+'notify__header',
                notify_content:                 prefix+'notify__content',
                notify_footer:                  prefix+'notify__footer',
                notify_footer_button:           prefix+'notify__footer__button',

                library:                        prefix+'library',

                library_column:                 prefix+'library--column',
                library_container:              prefix+'library--container',
                library_section:                prefix+'library--section',
                library_content:                prefix+'library--content',

                library_header:                 prefix+'library__header',
                library_header_title:           prefix+'library__header__title',
                library_content_container:      prefix+'library__content',

                library_favorites:              prefix+'library__favorites'
            };

            me.tags = {
                section:                        me.tag.section                        +' '+ me.tag._grid_element,
                container:                      me.tag.container                      +' '+ me.tag._grid_element,
                row:                            me.tag.row                            +' '+ me.tag._grid_element,
                column:                         me.tag.column                         +' '+ me.tag._grid_element,
                duplicable:                     me.tag.duplicable                     +' '+ me.tag._grid_element,

                append:                         me.tag.append                         +' '+ me.tag._plus_button,
                prepend:                        me.tag.prepend                        +' '+ me.tag._plus_button,

                toolbar_button_style:           me.tag.toolbar_button_style           +' '+ me.tag._toolbar_button,
                toolbar_button_remove:          me.tag.toolbar_button_remove          +' '+ me.tag._toolbar_button,
                toolbar_button_resize:          me.tag.toolbar_button_resize          +' '+ me.tag._toolbar_button,
                toolbar_button_move:            me.tag.toolbar_button_move            +' '+ me.tag._toolbar_button,
                toolbar_button_add_to_favorites:me.tag.toolbar_button_add_to_favorites+' '+ me.tag._toolbar_button,
                toolbar_button_duplicate:       me.tag.toolbar_button_duplicate       +' '+ me.tag._toolbar_button,

                highlighter_top:                me.tag.highlighter_top                +' '+ me.tag._highlighter,
                highlighter_bottom:             me.tag.highlighter_bottom             +' '+ me.tag._highlighter,
                highlighter_left:               me.tag.highlighter_left               +' '+ me.tag._highlighter,
                highlighter_right:              me.tag.highlighter_right              +' '+ me.tag._highlighter
            };

            // <%-- TAG Classes --%>
            me.tagc = {};

            me.state = {
                is_styling_column:              prefix+'is-styling-column',
                is_styling_container:           prefix+'is-styling-container',
                is_styling_section:             prefix+'is-styling-section',
                is_styling:                     prefix+'is-styling',
                has_same_style:                 prefix+'has-same-style',
                is_style_connected:             prefix+'is-style-connected',

                is_notify_active:               prefix+'is-notify-active',

                is_library_active:              prefix+'is-library-active',

                is_toolbar_active:              prefix+'is-toolbar-active',
                has_toolbar_active:             prefix+'has-toolbar-active',
                has_child_toolbar_active:       prefix+'has-child-toolbar-active',

                is_resize_columns:              prefix+'is-resize-columns',
                is_special_helper:              prefix+'is-special-helper',

                is_duplicating:                 prefix+'is-duplicating',
                is_moving:                      prefix+'is-moving',
                is_moving_child:                prefix+'is-moving-child',
                is_sibling_left:                prefix+'is-sibling-left',
                is_sibling_right:               prefix+'is-sibling-right',
                is_duplicable_target:           prefix+'is-duplicable-target',
                is_moving_type:                 function(type){
                    var new_type = type.replace(prefix, '');
                    return me.state.is_moving_child + ' ' + me.state.is_moving + '-' + new_type;
                },

                is_modal_open:                  prefix+'is-modal-open',
                is_blinking:                    prefix+"is-blinking"
            };

            me.statec = {};

            me.grid = me.options.grid || {
                section:                        <%=JsonTools.objectToJSON(Constants.getString("pageBuilderGridSectionSelector"))%>,
                section_default_class:          '',
                container:                      <%=JsonTools.objectToJSON(Constants.getString("pageBuilderGridContainerSelector"))%>,
                container_default_class:        'container',
                row:                            <%=JsonTools.objectToJSON(Constants.getString("pageBuilderGridRowSelector"))%>,
                row_default_class:              'row',
                column:                         <%=JsonTools.objectToJSON(Constants.getString("pageBuilderGridColumnSelector"))%>,
                column_default_class:           'col col-md-12',
                column_content:                 'div.column-content',
                duplicable:                     '.'+prefix+'duplicable'
            };

            if (typeof me.grid.duplicable !== "string" || me.grid.duplicable.trim().length === 0) {
                me.grid.duplicable = '.'+prefix+'duplicable';
            }

            me.column = {
                min_size:                       1,
                max_size:                       me.options.max_col_size,
                valid_prefixes:                 ['col-', 'col-sm-', 'col-md-', 'col-lg-', 'col-xl-', 'pb-col-'],
                valid_classes:                  [],
                attr_prefix:                    'data-'+prefix
            };

            me.user_style = {
                counter: function(){
                    return Date.now() + '' + Math.floor(1000 + Math.random() * 9000);
                },
                unique_selector: function () {
                    return prefix + 'user-style-' + me.user_style.counter();
                },
                attr_name: 'data-' + prefix + 'user-style-id',
                properties: [
                    'background-color',
                    'background-image',

                    'margin-top',
                    'margin-bottom',
                    'margin-right',
                    'margin-left',

                    'padding-top',
                    'padding-right',
                    'padding-bottom',
                    'padding-left',

                    'border-style',
                    'border-color',
                    'border-top-width',
                    'border-right-width',
                    'border-bottom-width',
                    'border-left-width',

                    'border-top-left-radius',
                    'border-top-right-radius',
                    'border-bottom-left-radius',
                    'border-bottom-right-radius',

                    'box-shadow',

                    'z-index',

                    'text-align',

                    'selector-class',
                    'selector-id',

                    'visibility-xs',
                    'visibility-sm',
                    'visibility-md',
                    'visibility-lg',
                    'visibility-xl',

                    //standardne atributy
                    'attr-title',

                    'width',
                    'min-width',
                    'max-width',
                    'height',
                    'min-height',
                    'max-height'
                ],
                px_properties: [
                    'margin-top',
                    'margin-bottom',
                    'margin-right',
                    'margin-left',

                    'padding-top',
                    'padding-right',
                    'padding-bottom',
                    'padding-left',

                    'border-top-width',
                    'border-right-width',
                    'border-bottom-width',
                    'border-left-width',

                    'border-top-left-radius',
                    'border-top-right-radius',
                    'border-bottom-left-radius',
                    'border-bottom-right-radius'
                ],
                current_element: null,
                current_element_old_style: ""
            };

            me.template = [];
            me.template.basic =[
                                {
                                    "id": "1",
                                    "textKey": "column",
                                    "groups": [
                                        // <%--{ "id": "id1.1",    "textKey": '<span class="pb-col-1">1</span>','content': '<div class="col-md-1 '+me.state.is_special_helper+'"></div>'},--%>
                                    ]
                                },
                                {
                                    "id": "2",
                                    "textKey": "container",
                                    "groups": [
                                        // <%--{"id": "id2.1",     'textKey': '<span class="pb-col-12">12</span>','content': '<div class="container"><div class="row '+me.state.is_special_helper+'"><div class="col-md-'+ me.options.max_col_size+'"></div></div></div>'},--%>
                                    ]
                                },
                                {
                                    "id": "3",
                                    "textKey": "section",
                                    "groups": [
                                        // <%--{"id": "id3.1",     'textKey': '<span class="pb-col-12">12</span>','content': '<section><div class="container"><div class="row '+me.state.is_special_helper+'"><div class="col-md-'+ me.options.max_col_size+'"></div></div></div></section>'},--%>
                                    ]
                                },
                                {
                                    "id": "4",
                                    "textKey": "content",
                                    "groups": [
                                        { id: "pb-basic-4.1", textKey: "<iwcm:text key='editor.h1'/>", content: "<h1><iwcm:text key='editor.h1'/></h1>" },
                                        { id: "pb-basic-4.2", textKey: "<iwcm:text key='editor.h2'/>", content: "<h2><iwcm:text key='editor.h2'/></h2>" },
                                        { id: "pb-basic-4.3", textKey: "<iwcm:text key='editor.h3'/>", content: "<h3><iwcm:text key='editor.h3'/></h3>" },
                                        { id: "pb-basic-4.4", textKey: "<iwcm:text key='editor.h4'/>", content: "<h4><iwcm:text key='editor.h4'/></h4>" },
                                        { id: "pb-basic-4.5", textKey: "<iwcm:text key='editor.h5'/>", content: "<h5><iwcm:text key='editor.h5'/></h5>" },
                                        { id: "pb-basic-4.6", textKey: "<iwcm:text key='editor.h6'/>", content: "<h6><iwcm:text key='editor.h6'/></h6>" },
                                        { id: "pb-basic-4.7", textKey: "<iwcm:text key='daisydiff.diff-p'/>", content: "<p><iwcm:text key='daisydiff.diff-p'/></p>" },
                                        { id: "pb-basic-4.8", textKey: "<iwcm:text key='daisydiff.diff-pre'/>", content: "<pre><iwcm:text key='daisydiff.diff-pre'/></pre>" },
                                        { id: "pb-basic-4.9", textKey: "<iwcm:text key='daisydiff.diff-blockquote'/>", content: "<blockquote><iwcm:text key='daisydiff.diff-blockquote'/></blockquote>" },
                                        { id: "pb-basic-4.10", textKey: "<iwcm:text key='daisydiff.diff-hr'/>", content: "<hr/>" },
                                        { id: "pb-basic-4.13", textKey: "<iwcm:text key='pagebuilder.modal.background_image'/>", command: "image" },
                                        { id: "pb-basic-4.14", textKey: "<iwcm:text key='pagebuilder.library.insert_application'/>", command: "webjetcomponentsDialog" },
                                        { id: "pb-basic-4.11", textKey: "<iwcm:text key='components.htmlbox.pageWithDocId'/>", content: "!INCLUDE(/components/htmlbox/showdoc.jsp, docid=-2)!" },
                                        { id: "pb-basic-4.12", textKey: "<iwcm:text key='pagebuilder.grid.split_cell'/>", content: "<p class='pb-split-column-placeholder'><iwcm:text key='pagebuilder.grid.split_cell'/></p>" }
                                    ]
                                }
                            ];
            me.template.library = [];
            me.template.favorite = [];

        },

        set_settings_after: function() {
            var me = this,
                prefix = me.options.prefix+'-';

            if (typeof me.grid.duplicable !== "string" || me.grid.duplicable.trim().length === 0) {
                me.grid.duplicable = '.'+prefix+'duplicable';
            }

            $.each(me.tag, function(key, val) {
                me.tagc[key]= '.'+val;
            });

            $.each(me.state, function(key, val) {
                if(key === 'is_moving_type') {
                    return;
                }
                me.statec[key]= '.'+val;
            });

            $.each(me.column.valid_prefixes, function(index, class_name) {
                for (let i = me.column.min_size; i < me.column.max_size+1; i++) {
                    me.column.valid_classes.push(class_name+i);
                }
            });
            //pridaj aj pb-col a pb-col-auto
            me.column.valid_classes.push(prefix+"col");
            me.column.valid_classes.push(prefix+"col-auto");
            me.column.valid_prefixes.push(prefix+"col");
            //console.log("me.column.valid_classes=", me.column.valid_classes);
            //console.log("valid_prefixes=", me.column.valid_prefixes);
        },

        setTemplateData: function(){
            var me = this;
            me.libraryDataFilled = false;
            me.favoriteDataFilled = false;

            me.load_data_library_basic();
            me.load_data_library_predefined();
            me.load_data_favorite();
        },
        create_library_after_getData: function(onlyUpdate){
            var me = this;

            onlyUpdate = (typeof onlyUpdate =='undefined') ? false : onlyUpdate;

            if( onlyUpdate ){
                me.update_library_content();
            } else if( me.libraryDataFilled && me.favoriteDataFilled )  {
                me.create_library();
            }
        },
        load_data_library_basic: function(){
            var me = this,
                ret = [];

            $.each(['column','container','section'],function(i,v){
                var groups;

                if(v == 'column') {
                    var cols = [];
                    for (var i = me.options.max_col_size; i > 0 ; i--) {
                        cols.push(i);
                    }
                    groups = getCols(i,cols);
                }
                else if(v == 'container') groups = getContainers(i,me.options.template_basic_containers_sizes);
                else if(v == 'section') groups = getSections(i,me.options.template_basic_containers_sizes);

                ret.push({
                    id: i,
                    textKey: v,
                    groups: groups
                });
            });
            ret.push({
                id: 4,
                textKey: "content",
                groups: me.template.basic[3].groups
            });
            me.template.basic = ret;

            // <%-- nested functions--%>
            function getCols(parentId,options){
                var ret = [];
                $.each(options, function(i,v){
                    ret.push(getCol(parentId,i,v));
                });
                return ret;
            }
            function getCol(parentId,id,v){
                var pb_col_size = (v/me.options.max_col_size)*12;
                return {
                    id: "pb-basic-"+parentId+"."+id,
                    textKey: '<span class="'+me.options.prefix+'-col-'+pb_col_size+'">'+v+'</span>',
                    content: '<div class="'+me.column.valid_prefixes[0]+v+' '+me.state.is_special_helper+'">Text</div>'
                }
            }
            function getContainers(parentId,options){
                var ret = [];
                $.each(options, function(i,v){
                    ret.push(getContainer(parentId,i,v));
                });
                return ret;
            }
            function getContainer(parentId,id,vals)
            {
                // <%--//div.container alebo div.containerInner podla konfiguracie--%>
                var containerClass = me.grid.container_default_class;

                var textKey = '',
                    content = '<div class="'+containerClass+'"><div class="'+me.grid.row_default_class+' '+me.state.is_special_helper+'">';
                $.each(vals,function(i,v){
                    var pb_col_size = (v/me.options.max_col_size)*12;
                    textKey += '<span class="'+me.options.prefix+'-col-'+pb_col_size+'">'+v+'</span>';
                });
                $.each(vals,function(i,v){ content += '<div class="'+me.column.valid_prefixes[0]+v+'">Text</div>'; });
                content += '</div></div>';

                return {
                    id: "pb-basic-"+parentId+"."+id,
                    textKey: textKey,
                    content: content
                }
            }
            function getSections(parentId,options){
                var containers = getContainers(parentId,options);
                $.each(containers,function(i,v){
                    v.content = '<section class="'+me.grid.section_default_class+'">'+v.content+'</section>';
                });
                return containers;
            }
        },
        load_data_library_predefined: function(){
            var me = this;

            $.getJSON( "/admin/grideditor/templates/library", {templateGroupId: me.options.template_group_id}, function(data) {
                me.template.library = data;
                me.libraryDataFilled = true;

                me.create_library_after_getData();

            }).fail(function( jqxhr, textStatus, error ) {
                console.error( "Request TEMPLATES LIBRARY Failed: " + textStatus + ", " + error );
            });
        },
        load_data_favorite: function(onlyUpdate){
            var me = this;

            $.getJSON( "/admin/grideditor/templates/favorite", {templateGroupId: me.options.template_group_id}, function(data) {
                me.template.favorite=data;
                me.favoriteDataFilled = true;

                me.create_library_after_getData(onlyUpdate);

            }).fail(function( jqxhr, textStatus, error ) {
                console.error( "Request TEMPLATES FAVORITES Failed: " + textStatus + ", " + error );
            });
        },


        /*==================================================================
        /*====================|> BUILD CACHE
        /*=================================================================*/

        build_cache: function () {
            this.$wrapper = $(this.element);
        },

        /*==================================================================
        /*====================|> MARK ALL GRID ELEMENTS
        /*=================================================================*/

        mark_grid_elements: function () {
            $(this.$wrapper).addClass(this.tag.wrapper);

            this.mark_sections(this.$wrapper);
            this.prepare_application_blocks(this.$wrapper);
            // <%--// this.mark_editable_elements(this.$wrapper);--%>

            //check for empty-placeholder and remove it if neccessary
            var sections = $(this.$wrapper).children(this.grid.section);
            if(sections.length==0){
                this.create_empty_placeholder(this.$wrapper);
            } else {
                this.remove_empty_placeholder();
            }
        },

        /*==================================================================
        /*====================|> MARK ALL EDITABLE ELEMENTS IN WRAPPER
        /*=================================================================*/
        // <%--// mark_editable_elements: function(wrapper){--%>
        // <%--//     var me = this;--%>
        // <%--//     var editable_elements = $(wrapper).find(me.tagc.editable_element);--%>
        // <%--//--%>
        // <%--//     editable_elements.each(function(index,el){--%>
        // <%--//         me.mark_editable_element(el);--%>
        // <%--//     });--%>
        // <%--// },--%>
        // <%--//--%>
        // <%--// mark_editable_element: function(){--%>
        // <%--//     // zapracovane na urovni inline.js.jsp -> inicializacia CK editora. Hladaj podla class pb-editable--%>
        // <%--//--%>
        // <%--// },--%>

        /*==================================================================
        /*====================|> MARK ALL SECTIONS IN WRAPPER
        /*=================================================================*/

        /** Creates temporary CKEditor regions for applications outside editable content in sections. */
        prepare_application_blocks: function(root) {
            var me = this, nodes = [];
            var excluded = 'script, style, textarea, template, noscript, select, iframe, [data-ckeditor-instance], '+
                me.tagc.editable_content+', '+me.tagc.editable_element+', '+me.tagc.not_editable_element+', '+
                me.tagc.temp_wrapper+', '+me.grid.column_content+', '+me.grid.column;
            $(root || me.$wrapper).children(me.grid.section).each(function() {
                var walker = document.createTreeWalker(this, NodeFilter.SHOW_TEXT), node;
                while ((node = walker.nextNode())) {
                    if (/!INCLUDE\((.*?)\)!/i.test(node.nodeValue) && !$(node.parentElement).closest(excluded).length) nodes.push(node);
                }
            });
            nodes.forEach(function(node) {
                var pattern = /!INCLUDE\((.*?)\)!/gi, match, start = 0, fragment = document.createDocumentFragment();
                while ((match = pattern.exec(node.nodeValue))) {
                    if (match.index > start) fragment.appendChild(document.createTextNode(node.nodeValue.slice(start, match.index)));
                    var editor = $('<div>').addClass(me.tag.temp_wrapper+' '+me.tag.editable_element).text(match[0]);
                    fragment.appendChild(editor[0]);
                    start = pattern.lastIndex;
                }
                if (start < node.nodeValue.length) fragment.appendChild(document.createTextNode(node.nodeValue.slice(start)));
                node.parentNode.replaceChild(fragment, node);
            });
        },

        mark_sections: function (wrapper) {
            var me = this;
            var sections = $(wrapper).children(me.grid.section);

            if(sections.length==0){
                me.create_empty_placeholder(wrapper);
            }else {
                sections.each(function(index,section){
                    me.mark_section(section);
                });
            }
            //add empty placeholder to bottom of page
            //me.create_empty_placeholder(wrapper);
        },

        mark_section: function (section) {
            if($(section).hasClass(this.tag.not_editable_element)){
                return;
            }
            if($(section).hasClass("pb-not-section")){
                return;
            }

            $(section).addClass(this.tags.section);
            if( $(section).hasClass(this.tag.editable_section) ) this.create_controllers(section);
            this.mark_containers(section);
        },

        /*==================================================================
        /*====================|> MARK ALL CONTAINERS IN SECTION
        /*=================================================================*/

        mark_containers: function (section) {
            var me = this;
            // <%--//console.log("mark_containers, section: ",section, $(section).find(me.grid.container))--%>
            $(section).find(me.grid.container).each(function(index,container){
                me.mark_container(container);
            });
        },

        mark_container: function (container) {
            if($(container).hasClass(this.tag.not_editable_element)){
                return;
            }
            if($(container).hasClass("pb-not-container")){
                return;
            }

            $(container).addClass(this.tags.container);
            if( $(container).hasClass(this.tag.editable_container) ) this.create_controllers(container);
            this.mark_rows(container);
        },

        /*==================================================================
        /*====================|> MARK ALL ROWS IN CONTAINER
        /*=================================================================*/

        mark_rows: function (container) {
            var me = this;
            $(container).find(me.grid.row).each(function(index,row){
                me.mark_row(row);
            });
        },

        mark_row: function (row) {
            var me = this,
                $row = $(row),
                column_content = $row.closest(this.tagc.column_content),
                has_source_duplicable_ancestor = false;

            if($row.hasClass(this.tag.not_editable_element)){
                return;
            }

            if (column_content.length > 0) {
                has_source_duplicable_ancestor = $row.parentsUntil(column_content[0]).filter(this.grid.duplicable).filter(function() {
                    var $ancestor = $(this);
                    return !$ancestor.is(me.grid.section) && !$ancestor.is(me.grid.container) &&
                        !$ancestor.is(me.grid.column);
                }).length > 0;
            }

            $row.addClass(this.tags.row);
            if ($row.is(this.grid.duplicable) &&
                $row.closest(this.tagc.not_editable_element).length < 1 &&
                !has_source_duplicable_ancestor &&
                $row.parents(this.tagc.duplicable).length < 1) {
                $row.addClass(this.tags.duplicable);
                this.create_duplicable_controllers(row);
            }
            this.create_empty_placeholder(row);
            this.mark_columns(row);
        },

        /*==================================================================
        /*====================|> MARK ALL COLUMNS IN ROW
        /*=================================================================*/

        mark_columns: function (row) {
            var me = this;
            // <%--//console.log("---- marking columns, row=", row, $(row).children(me.grid.column));--%>
            $(row).find(me.grid.column).each(function(index,column){
                me.mark_column(column);
            });
        },

        mark_column: function (column) {
            if($(column).hasClass(this.tag.not_editable_element) && $(column).hasClass("pb-always-mark")==false){
                return;
            }
            if($(column).hasClass("pb-not-column")){
                return;
            }

            var me = this,
                column_sizes = me.get_column_sizes(column);

            if (column_sizes.length < 1) {
                return;
            }

            $(column).addClass(me.tags.column);

            if ($(column).hasClass(this.tag.not_editable_element)==false) {
                me.wrap_column_content(column);
                me.clear_column_content(column);
                me.mark_duplicable_elements(column);
            }
            me.set_column_sizes(column);
            me.create_controllers(column);
            me.create_column_size_changer(column);
        },

        mark_duplicable_elements: function(column) {
            var me = this,
                column_contents;

            if (typeof column === "undefined" || column === null) {
                column_contents = $(me.$wrapper).find(me.tagc.column).children(me.tagc.column_content);
            } else {
                column_contents = $(column).children(me.tagc.column_content);
            }

            column_contents.each(function(index, column_content) {
                $(column_content).find(me.grid.duplicable).each(function(candidateIndex, candidate) {
                    var $candidate = $(candidate);

                    if ($candidate.closest(me.tagc.column_content)[0] !== column_content) {
                        return;
                    }
                    if ($candidate.closest(me.tagc.not_editable_element).length > 0) {
                        return;
                    }
                    if ($candidate.is(me.grid.section) || $candidate.is(me.grid.container) ||
                        $candidate.is(me.grid.row) || $candidate.is(me.grid.column)) {
                        return;
                    }
                    if ($candidate.hasClass(me.tag._grid_element) && !$candidate.hasClass(me.tag.duplicable)) {
                        return;
                    }
                    if ($candidate.parentsUntil(column_content).filter(me.grid.duplicable).length > 0 ||
                        $candidate.parents(me.tagc.duplicable).length > 0) {
                        return;
                    }
                    if (/^(AREA|BASE|BR|COL|EMBED|HR|IMG|INPUT|LINK|META|PARAM|SOURCE|TRACK|WBR)$/.test(candidate.tagName)) {
                        return;
                    }

                    $candidate.addClass(me.tags.duplicable);
                    me.create_duplicable_controllers(candidate);
                });
            });
        },

        wrap_column_content: function(column) {
            var me = this;
            if($(column).children(me.grid.column_content).length < 1) {
                // <%--console.log("wrapInner", $(column).html());--%>
                // <%--//jeeff: v col- kontajneri mozem mat len cisty text, wrapInner to pokazi, musim cisty text wrapnut do divu--%>
                var html = $(column).html();
                if (html.indexOf("<")==-1)
                {
                    $(column).html("<p>"+html+"</p>");
                }

                //can be in format like "div.column-content", extract just CSS classes
                var columnContentClass = me.grid.column_content;
                var dot = columnContentClass.indexOf(".");
                if (dot!=-1) columnContentClass = columnContentClass.substring(dot+1);
                //replace multiple . with space
                columnContentClass = columnContentClass.replace(/\./g, ' ');

                $(column).wrapInner('<div class="'+columnContentClass+' '+me.tag.column_content+' '+me.tag.editable_content+'"></div>');
            } else {
                // <%--console.log("wrapChildren", column);--%>
                $(column).children(me.grid.column_content).addClass(me.tag.column_content).addClass(me.tag.editable_content);
            }
        },

        clear_column_content: function(column) {
            var me = this;
            //toto robilo problem, ked v column-content bol len text (napr. !INCLUDE aplikacie)
            /*if($(column).children(me.tagc.column_content).children().length < 1) {
                $(column).children(me.tagc.column_content).html('');
            }*/
        },

        set_column_sizes: function (column) {

            var me = this,
                column_sizes = me.get_column_sizes(column);

            $.each(column_sizes, function(index, size) {
                $(column).attr(me.column.attr_prefix + size.prefix, size.size);
            });

            $.each(me.column.valid_prefixes, function(index, class_name) {
                if (!$(column).attr(me.column.attr_prefix+class_name)) {
                    if(index===0) {
                        $(column).attr(me.column.attr_prefix+class_name, me.column.max_size);
                    } else {
                        var new_size = $(column).attr(me.column.attr_prefix+me.column.valid_prefixes[index-1]);
                        $(column).attr(me.column.attr_prefix+class_name, new_size);
                    }
                }
            });

        },

        /*==================================================================
        /*====================|> GET COLUMN ALL SIZES
        /*=================================================================*/

        get_column_sizes: function(column) {

            var me = this,
                result = [],
                column_classes = $(column).attr('class').split(/\s+/);

            $.each(me.column.valid_classes, function(index, valid_class_name) {

                $.each(column_classes, function(index, column_class_name) {

                    if(valid_class_name === column_class_name) {

                        var column_size = parseInt(column_class_name.match(/\d+/)),
                            column_prefix = column_class_name.replace(column_size, '');

                        result.push({
                            prefix: column_prefix,
                            class:  column_class_name,
                            size:   column_size
                        });

                    }

                });

            });

            return result;
        },

        /*==================================================================
        /*====================|> ROZTRIEDIT !!!
        /*=================================================================*/
        get_style_element_string: function(el){
            var me = this,
                prev_user_style_current_element = me.user_style.current_element,
                ret = "";

            me.user_style.current_element = $(el);
            var style_tag_id = me.get_current_element_style_id();
            me.user_style.current_element = prev_user_style_current_element;

            var style_el = $('style[style-id="'+style_tag_id+'"]');

            if(style_el.length >0){
                ret = style_el.clone().wrap('<span></span>').parent().html();
            }
            return ret;
        },
        add_to_favorites: function(el) {
            var parent = this.get_parent_grid_element(el);
            var me = this;


            // ---  deinit -------------------
            var special_selector_class=me.options.prefix+"-special-selector-return-this-element";
            $(parent).addClass(special_selector_class);

            var clone = me.getSaveNode();

            var el_to_be_saved = $(clone).find('.'+special_selector_class);

            $(parent).removeClass(special_selector_class);
            el_to_be_saved.removeClass(special_selector_class);


            // ---  html ---------------------
            var content_to_sent = el_to_be_saved.wrap('<div></div>').parent().html();


            // ---  style --------------------
            var style_to_sent = "";
            // <%--// skontroluje vsetky deti, ci nemaju style element--%>
            $(parent).find(me.tagc._grid_element).each(function(){
                var elem = $(this),
                    this_style = me.get_style_element_string(elem);

                if(this_style != "") {
                    if(style_to_sent != "") style_to_sent +="\n\n";
                    style_to_sent +=this_style;
                }
            });
            // <%--// pridaj aj svoj style element--%>
            if(style_to_sent != "") style_to_sent +="\n\n";
            style_to_sent += me.get_style_element_string(parent);

            // ---  type  ---------------------
            var type = "";
            var default_name = "<iwcm:text key='pagebuilder.favorites.name.element'/>";
            if($(parent).hasClass(me.tags.section)) {
                default_name = "<iwcm:text key='pagebuilder.favorites.name.section'/>";
                type = "section";
            }else if($(parent).hasClass(me.tags.container)) {
                default_name = "<iwcm:text key='pagebuilder.favorites.name.container'/>";
                type = "container";
            }else if($(parent).hasClass(me.tags.column)) {
                default_name = "<iwcm:text key='pagebuilder.favorites.name.column'/>";
                type = "column";
            }


            // --- send ---------------------
            var name = prompt("<iwcm:text key='pagebuilder.alert.favorites.confirm.name'/>", default_name);
            if( name != null ) {
                $.post("/admin/grideditor/save/element", {
                    html: content_to_sent,
                    name: name,
                    style: style_to_sent,
                    type: type,
                    templateGroupId: me.options.template_group_id
                }, function (data, textStatus) {

                    // <%--// console.log('toto su prichadzajuce data:');--%>
                    // <%--// console.log(data);--%>

                    if(data.result){
                        me.load_data_favorite(true);
                        alert("<iwcm:text key='pagebuilder.alert.favorites.saved'/>"+data.fileName);
                    } else {
                        alert("<iwcm:text key='pagebuilder.alert.favorites.save.failed'/>");
                        console.error(type+' element not saved!',data);
                    }
                }, "json")
                    .fail(function (response) {
                        console.error(response);
                    });
            }
        },

        /*==================================================================
        /*====================|> FIND CLOSEST GRID ELEMENT
        /*=================================================================*/

        get_parent_grid_element: function(el) {
            var me = this;

            var grid_element = $(el).closest(this.tagc._grid_element);

            if($(el).hasClass(this.tag._grid_element)) {
                grid_element = $(el).parent().closest(this.tagc._grid_element);
            }

            // <%--// pre plusko vo wrapper (ak wrapper nema section a chceme tam nejaku pridat)--%>
            if($(el).parent().not(me.grid.section).parent().hasClass(this.tag.wrapper)){
                grid_element = $(el).parent().parent();
            }

            if(grid_element.length < 1) {
                grid_element = null;
            }

            return grid_element;
        },

        /*==================================================================
        /*====================|> CREATE CONTROLLERS
        /*=================================================================*/

        create_controllers: function (el) {
            this.create_toolbar(el);
            this.create_plus_button(el);
            this.create_conntection_button(el);
            this.create_highlighter(el);
            this.create_empty_placeholder(el);
            this.create_dimmer(el)
        },

        create_duplicable_controllers: function (el) {
            this.create_toolbar(el);
            this.create_plus_button(el);
            this.create_highlighter(el);
            this.create_dimmer(el);

            $(el).children(
                this.tagc.toolbar+', '+
                this.tagc._plus_button+', '+
                this.tagc._highlighter+', '+
                this.tagc.dimmer
            ).attr('contenteditable', 'false');
        },

        create_toolbar: function (el) {
            var $el = $(el);
            if($el.children(this.tagc.toolbar).length < 1) {

                var buttons = '';

                if ($el.hasClass(this.tag.duplicable)) {
                    buttons += this.build_button(this.tags.toolbar_button_move, null, "<iwcm:text key='pagebuilder.toolbar.move'/>");
                    buttons += this.build_button(this.tags.toolbar_button_duplicate, null, "<iwcm:text key='pagebuilder.toolbar.duplicate'/>");
                    buttons += this.build_button(this.tags.toolbar_button_remove, null, "<iwcm:text key='pagebuilder.toolbar.remove'/>");
                } else {
                    buttons += this.build_button(this.tags.toolbar_button_style, null, "<iwcm:text key='pagebuilder.toolbar.style'/>");

                    if($el.hasClass(this.tag.column)) {
                        if ($el.hasClass("pb-col") || $el.hasClass("pb-col-auto")) {
                            //ak to mama classu pb-col alebo pb-col-auto nezobrazime nastavenie velkosti
                        } else {
                            buttons += this.build_button(this.tags.toolbar_button_resize, null, "<iwcm:text key='pagebuilder.toolbar.resize'/>");
                        }
                    }

                    buttons += this.build_button(this.tags.toolbar_button_move, null, "<iwcm:text key='pagebuilder.toolbar.move'/>");
                    buttons += this.build_button(this.tags.toolbar_button_duplicate, null, "<iwcm:text key='pagebuilder.toolbar.duplicate'/>");
                    buttons += this.build_button(this.tags.toolbar_button_add_to_favorites, null, "<iwcm:text key='pagebuilder.toolbar.add_to_favorites'/>");
                    buttons += this.build_button(this.tags.toolbar_button_remove, null, "<iwcm:text key='pagebuilder.toolbar.remove'/>");
                }

                var content = this.build_aside(this.tag.toolbar_content,buttons);

                $(el).append(this.build_aside(this.tag.toolbar, content, "<iwcm:text key='pagebuilder.toolbar.title'/>"));
            }
        },

        create_plus_button: function (el) {
            if($(el).children(this.tagc._plus_button).length < 1) {
                var text = "<iwcm:text key='pagebuilder.toolbar.add_block'/>";
                if($(el).hasClass(this.tag.section)) {
                    text = "<iwcm:text key='pagebuilder.toolbar.add_section'/>";
                } else if($(el).hasClass(this.tag.container)) {
                    text = "<iwcm:text key='pagebuilder.toolbar.add_container'/>";
                } else if($(el).hasClass(this.tag.column)) {
                    text = "<iwcm:text key='pagebuilder.toolbar.add_column'/>";
                }

                $(el)
                    .append(this.build_aside(this.tags.append, null, text))
                    .append(this.build_aside(this.tags.prepend, null, text));
            }
        },

        create_conntection_button: function (el) {
            if($(el).children(this.tagc.connection_button).length < 1) {
                $(el).append(this.build_aside(this.tag.connection_button));
            }
        },

        create_highlighter: function (el) {
            if($(el).children(this.tagc._highlighter).length < 1) {
                $(el)
                    .append(this.build_aside(this.tags.highlighter_top))
                    .append(this.build_aside(this.tags.highlighter_bottom))
                    .append(this.build_aside(this.tags.highlighter_left))
                    .append(this.build_aside(this.tags.highlighter_right));
            }
        },

        create_column_size_changer: function (el) {
            if($(el).children(this.tagc.size_changer).length < 1) {
                var label = "<iwcm:text key='pagebuilder.toolbar.resize'/>";
                var content  = this.build_button(this.tag.size_changer_down, null, label+' −1');
                content += this.build_button(this.tag.size_changer_number,this.get_actual_column_size(el));
                content += this.build_button(this.tag.size_changer_up, null, label+' +1');
                $(el).append(this.build_aside(this.tag.size_changer,content));
                $(el).children(this.tagc.size_changer).attr({'role': 'group', 'aria-label': label}).find('button').each(function() {
                    $(this).attr('aria-label', $(this).attr('data-title'));
                });
            }
        },

        create_empty_placeholder: function(el){
            var me = this;
            if($(el).children(this.tagc.empty_placeholder).length < 1) {
                var content = this.build_button(this.tag.empty_placeholder_button, null, "<iwcm:text key='pagebuilder.toolbar.add_block'/>");

                if( $(el).hasClass(this.tag.empty_placeholder_wrapper) && $(el).children(this.tagc.empty_placeholder).length <1 ){
                    //console.log("Appending empty placeholder to wrapper");
                    $(el).append(this.build_aside(this.tag.empty_placeholder,content));
                } else if( ($(el).children().not('aside[class^="'+this.options.prefix+'"]').length < 1 &&
                    !$(el).contents().filter(function() { return this.nodeType === Node.TEXT_NODE && this.nodeValue.trim().length; }).length) ||
                    $(el).children(this.tagc.column_content).is(':empty')
                ) {
                    if($(el).hasClass(this.tag.container)) {
                        var new_row = $(this.make_new_row()).prependTo($(el));
                        this.mark_row(new_row);
                    } else {
                        if($(el).hasClass(me.tag.row) || $(el).hasClass(me.tag.section)) {
                            $(el).append(this.build_aside(this.tag.empty_placeholder, content));
                        }
                    }
                } else if( $(el).hasClass(this.tag.wrapper) && $(el).children(this.tagc.section).length < 1 ){
                    $(el).append(this.build_aside(this.tag.empty_placeholder,content));
                }
            }
        },

        /**
         * This placeholder will be always visible at the bottom of the page builder to easily allow adding new sections
         */
        create_fixed_empty_placeholder: function () {
            var $empty_placeholder  = $('<div class="'+this.tag.empty_placeholder_wrapper+' '+this.tag._grid_element+'"></div>');
            $empty_placeholder.appendTo(this.$wrapper);

            this.create_empty_placeholder($empty_placeholder[0]);
        },

        /**
         * Remove only empty placeholder inside section/container/column
         * not the fixed one at the bottom of the page
         */
        remove_empty_placeholder: function(){
            var me = this;
            this.$wrapper.find(this.tagc.empty_placeholder).each(function(){
                var $this = $(this);
                if($this.parents("."+me.tag.empty_placeholder_wrapper).length === 0){
                    $this.remove();
                }
            });
        },

        create_dimmer: function(el){
            if($(el).children(this.tagc.dimmer).length < 1) {
                $(el).append(this.build_aside(this.tag.dimmer));
            }
        },

        /*==================================================================
        /*====================|> BUILD ELEMENT
        /*=================================================================*/

        build_button: function (class_name, content=null, tooltip=null) {
            if(typeof content === 'undefined' || content == null) {
                content = '';
            }
            var title = "";
            if(tooltip !== null) {
                title = ' data-title="'+tooltip+'" ';
                class_name = class_name + ' '+this.options.prefix+'-tooltip';
            }
            var tagName = "button";
            if (class_name.indexOf("size-changer__number") !== -1) {
                tagName = "span";
            }
            return '<'+tagName+(tagName === 'button' ? ' type="button"' : '')+' class="'+class_name+'"'+title+'>'+content+'</'+tagName+'>';
        },

        build_aside: function (class_name, content = null, tooltip = null) {
            if(content === null) {
                content = '';
            }

            var spanClass = "";
            var title = "";
            if(tooltip !== null) {
                spanClass = ' class="'+this.options.prefix+'-tooltip" ';
                title = ' data-title="'+tooltip+'"';
            }

            var iconSpan = "";
            //console.log("build_aside, class_name=", class_name);
            if(class_name === this.tag.toolbar || class_name.indexOf(this.tag._plus_button) !== -1) iconSpan = "<span"+spanClass+title+" data-action=\"add\"></span>"; //pb-toolbar gear icon

            if (class_name.indexOf(this.tag._plus_button) !== -1) {
                //for plus button we need to have multiple tooltip for different actions
                let moveHereTitle = '<iwcm:text key="pagebuilder.toolbar.move"/>';
                let duplicateHereTitle = '<iwcm:text key="pagebuilder.toolbar.duplicate"/>';
                iconSpan += '<span class="'+this.options.prefix+'-tooltip" data-action="move" data-title="'+moveHereTitle+'" ></span>';
                iconSpan += '<span class="'+this.options.prefix+'-tooltip" data-action="duplicate" data-title="'+duplicateHereTitle+'" ></span>';
            }

            return '<aside class="'+class_name+'"'+title+'>'+iconSpan+content+'</aside>';
        },

        /*==================================================================
        /*====================|> SIZE CHANGERS
        /*=================================================================*/

        get_actual_screen_size:function () {

            if (typeof window.pbScreenSizePrefix === "function") {
                //console.log("Using custom pbScreenSizePrefix function");
                return window.pbScreenSizePrefix(this);
            }

            var colPrefix = this.column.valid_prefixes[4];

            var screenSize =  $(window).width();

            //console.log("get_actual_screen_size, screenSize=", screenSize, "element=", this.element);

            // <%--//https://getbootstrap.com/docs/4.0/layout/grid/--%>

            // <%--/*--%>
            // <%--if (screenSize < 576) colPrefix = "col-";--%>
            // <%--else if (screenSize < 768) colPrefix = "col-sm-";--%>
            // <%--else if (screenSize < 992) colPrefix = "col-md-";--%>
            // <%--else if (screenSize < 1200) colPrefix = "col-lg-";--%>
            // <%--*/--%>
            // <%--//standardne pouzivame len col- a col-md            --%>
            if (screenSize < 768) colPrefix = this.column.valid_prefixes[0];
            else if (screenSize < 1200) colPrefix = this.column.valid_prefixes[2];

            // <%--console.log("get_actual_screen_size: ", screenSize, "colPrefix: ", colPrefix);--%>

            //console.log("Returning: colPrefix=", colPrefix);

            return colPrefix;
        },

        get_actual_column_size: function(column) {
            var value = $(column).attr(this.column.attr_prefix+this.get_actual_screen_size());
            if ("auto"===value) {
                return value;
            }
            var size = parseInt( value );
            //console.log("size=", size);
            //nema zadanu velkost pre dany breakpoint, nacitaj default bez prefixu
            if (Number.isNaN(size)) size = parseInt( $(column).attr(this.column.attr_prefix+this.column.valid_prefixes[0]) );
            if (Number.isNaN(size)) size = this.column.max_size;
            return size;
        },

        change_column_size_up: function (el) {
            var size_up = 1;

            if(this.shift_key_down) {
                size_up = this.options.max_col_size;
            }
            this.change_column_size(el,size_up);
        },

        change_column_size_down: function (el) {
            var size_down = -1;

            if(this.shift_key_down) {
                size_down = -this.options.max_col_size;
            }
            this.change_column_size(el,size_down);
        },

        change_column_size: function (el,size) {

            var column = this.get_parent_grid_element($(el)),
                actual_size = this.get_actual_column_size(column);

            var new_size = actual_size + (size);
            if ("auto" === actual_size) {
                if (size > 0) {
                    new_size = 1;
                } else if (size < 0) {
                    new_size = this.options.max_col_size;
                } else {
                    new_size = actual_size;
                }
            }

            if(new_size > this.options.max_col_size || new_size < 1) {
                new_size = "auto";
            }

            $(column)
                .attr(this.column.attr_prefix+this.get_actual_screen_size(),new_size)
                .removeClass(this.get_actual_screen_size() + actual_size)
                .addClass(this.get_actual_screen_size() + new_size);

            this.update_column_size_label(column);
            this.schedule_workbench();
        },

        /** Returns the breakpoint marker shared by column controls and the resize hint. */
        get_column_size_suffix: function() {
            var screenSizeText = this.get_actual_screen_size();
            try {
                //remove valid_prefixes[0] from screenSizeText
                if (screenSizeText === this.column.valid_prefixes[0]) {
                    screenSizeText = "";
                } else {
                    screenSizeText = screenSizeText.substring(this.column.valid_prefixes[0].length);
                }
                //if ends with - remove it
                if (screenSizeText.endsWith("-")) {
                    screenSizeText = screenSizeText.slice(0, -1);
                }
            } catch (e) {
                console.error("Error processing screenSizeText:", e);
            }
            //if its longer than 4 characters, shorten it to LAST 4 characters
            if (screenSizeText.length > 4) {
                screenSizeText = screenSizeText.slice(-4);
            }
            return screenSizeText.toUpperCase();
        },

        /** Fits the width control to its label without changing the column's grid classes. */
        update_column_size_label: function(column) {
            var control = $(column).children(this.tagc.size_changer);
            var label = control.find(this.tagc.size_changer_number)
                .text(this.get_actual_column_size(column)+' / '+this.options.max_col_size)
                .append($('<small>').text(this.get_column_size_suffix()));
            // Measure the unwrapped label before restoring the responsive layout.
            control.removeClass('is-narrow');
            label.css({flex: 'none', width: 'max-content'});
            var width = Math.ceil(label[0].getBoundingClientRect().width) + 48;
            label.css({flex: '', width: ''});
            control.css('width', width).toggleClass('is-narrow', control[0].getBoundingClientRect().width < width);
        },

        listen_for_shift_key: function(e) {
            var event = e || window.event;

            this.shift_key_down = false;

            if (event.shiftKey) {
                this.shift_key_down = true;
            }
        },

        listen_for_esc_key: function(e) {
            var event = e || window.event;

            this.esc_key_down = false;

            if (event.key === "Escape") {
                this.esc_key_down = true;
            }
        },

        /*==================================================================
        /*====================|> ALLOW RESIZE COLUMN
        /*=================================================================*/

        allow_resize_columns: function (el) {
            var container = $(el).closest(this.tagc.container);
            $(container).addClass(this.state.is_resize_columns);
            if (!this.ui) this.update_notify_content("<iwcm:text key='pagebuilder.column.resize'/>",'');
            var me = this;
            $(container).find(this.tagc.column).each(function() {
                // Reserve space inside the column, including short headings and narrow columns.
                $(this).children(me.tagc.size_changer).prependTo(this);
                me.update_column_size_label($(this));
            });
            me.refresh_workbench_selection();
            me.schedule_workbench();
        },

        /*==================================================================
        /*====================|> CANCEL RESIZE COLUMN
        /*=================================================================*/

        cancel_resize_columns: function () {
            var me = this;
            me.$wrapper.find('.'+me.state.is_resize_columns).find(me.tagc.column).each(function() {
                $(this).children(me.tagc.size_changer).removeClass('is-resize-active').appendTo(this);
            });
            $(this.tagc._grid_element).removeClass(this.state.is_resize_columns);
            if (me.ui) {
                me.ui.resizeActive = null;
                me.ui.bar.removeClass('is-resizing');
                me.ui.resizeHint.prop('hidden', true);
            }
            this.set_toolbar_invisible();
            this.refresh_workbench_selection();
            this.schedule_workbench();
        },

        /*==================================================================
        /*====================|> TOGGLE TOOLBAR VISIBILITY
        /*=================================================================*/

        toggle_toolbar_visibility: function (el) {
            if($(this.$wrapper).hasClass(this.state.has_child_toolbar_active)) {
                this.set_toolbar_invisible();
            } else {
                this.set_toolbar_visible(el);
            }
        },

        set_toolbar_invisible: function () {
            $(this.$wrapper).removeClass(this.state.has_child_toolbar_active);
            $(this.tagc.toolbar).removeClass(this.state.is_toolbar_active);
            $(this.tagc._grid_element)
                .removeClass(this.state.has_child_toolbar_active)
                .removeClass(this.state.has_toolbar_active);

            //jeeff: zakomentovane, lebo to schova sameho seba this.hide_notify();
        },

        set_toolbar_visible: function (el) {
            var parent = this.get_parent_grid_element(el);

            if($(el).hasClass(this.tag._grid_element)){
                parent = $(el);
                el = $(el).children(this.tagc.toolbar);
            }

            var parents = $(parent).parents(this.tagc._grid_element);

            $(el).addClass(this.state.is_toolbar_active);
            $(parent).addClass(this.state.has_toolbar_active);
            $(parents).addClass(this.state.has_child_toolbar_active);
            $(this.$wrapper).addClass(this.state.has_child_toolbar_active);
            if (this.ui) this.select_workbench_element($(parent)[0]);
        },

        /*==================================================================
        /*====================|> REMOVE GRID ELEMENT
        /*=================================================================*/

        /** Finds a surviving editable region, preferring its containing editor or the next field. */
        get_surviving_ckeditor_element: function(el) {
            var node = $(el)[0], selector = '[data-ckeditor-instance]';
            var containing = $(node).parent().closest(selector);
            if (containing.length) return containing;
            var editors = this.$wrapper.find(selector).filter(':visible').filter(function() {
                return !node.contains(this);
            });
            var next = editors.filter(function() { return node.compareDocumentPosition(this) & Node.DOCUMENT_POSITION_FOLLOWING; }).first();
            return next.length ? next : editors.last();
        },

        /** Restores an editor and optional caret bookmarks without native or CSS-smooth canvas scrolling. */
        focus_ckeditor_without_scrolling: function(editor, bookmarks) {
            var x = window.scrollX, y = window.scrollY, ui = this.ui;
            var restoringFocus = ui && ui.restoringFocus;
            if (ui) ui.restoringFocus = true;
            try {
                editor.editable().$.focus({ preventScroll: true });
                editor.focus();
                if (bookmarks) editor.getSelection().selectBookmarks(bookmarks);
            } finally {
                if (ui) ui.restoringFocus = restoringFocus;
                window.scrollTo({ left: x, top: y, behavior: 'instant' });
            }
        },

        /** Restores the shared toolbar without changing the structural selection or scrolling the canvas. */
        focus_ckeditor_element: function(el) {
            if (typeof CKEDITOR === 'undefined') return;
            var me = this, node = $(el).closest('[data-ckeditor-instance]');
            if (!node.length) node = $(el).find('[data-ckeditor-instance]').filter(':visible').first();
            var editor = CKEDITOR.instances[node.attr('data-ckeditor-instance')];
            if (!editor || !editor.element || editor.element.$ !== node[0]) return;
            var ui = me.ui, selected = ui && ui.selected;
            var focus = function() {
                if (editor.status !== 'ready' || !me.$wrapper[0].contains(node[0]) ||
                    (ui && (me.ui !== ui || ui.selected !== selected))) return;
                me.focus_ckeditor_without_scrolling(editor);
                me.schedule_workbench();
            };
            if (editor.status === 'ready') focus();
            else editor.once('instanceReady', focus);
        },

        destroy_ckeditor_instances: function (el) {
            if (typeof CKEDITOR === "undefined" || typeof CKEDITOR.instances === "undefined") {
                return;
            }

            $(el).find("*[data-ckeditor-instance]").addBack("*[data-ckeditor-instance]").each(function() {
                var editor_name = $(this).attr("data-ckeditor-instance"),
                    editor = CKEDITOR.instances[editor_name];

                if (editor && editor.element && editor.element.$ === this) {
                    editor.destroy(true);
                }
            });
        },

        remove_grid_element: function (el) {

            if(!confirm("<iwcm:text key='pagebuilder.delete.confirm'/>")){
                return;
            }

            var grid_element = this.get_parent_grid_element(el),
                parent = this.get_parent_grid_element(grid_element);

            var style_id = grid_element.attr(this.user_style.attr_name);
            if( $(this.$wrapper).find(this.tagc._grid_element+'[data-pb-user-style-id='+style_id+']').length < 2 ) $('style[style-id="'+style_id+'"]').remove();

            // Focus a surviving editor before destroying the one that owns the visible shared toolbar.
            this.focus_ckeditor_element(this.get_surviving_ckeditor_element(grid_element));
            this.destroy_ckeditor_instances(grid_element);
            $(grid_element).off().unbind().remove();

            this.set_toolbar_invisible();
            this.create_empty_placeholder($(parent));

            this.options.onElementRemoved(grid_element, parent);
            if (this.ui) this.select_workbench_element($(parent).is(this.tagc._grid_element) ? $(parent)[0] : null);

            let pbElement = $(this.element);
            if (pbElement.children(this.grid.section).length==0) {
                //zobraz tlacidlo na pridanie tabu
                if (pbElement.find("."+this.tag.empty_placeholder).length==0) {
                    pbElement.prepend(this.build_aside(this.tag.empty_placeholder, this.build_button(this.tag.empty_placeholder_button, null, "<iwcm:text key='pagebuilder.toolbar.add_block'/>")));
                }
            }
        },

        /*==================================================================
        /*====================|> MOVE GRID ELEMENT
        /*=================================================================*/

        allow_move_grid_element: function (el) {
            var grid_element = this.get_parent_grid_element(el),
                is_duplicable = $(grid_element).hasClass(this.tag.duplicable);

            $(grid_element).addClass(this.state.is_moving);
            $(grid_element).prev(this.tagc._grid_element).addClass(this.state.is_sibling_left);
            $(grid_element).next(this.tagc._grid_element).addClass(this.state.is_sibling_right);

            if (is_duplicable) {
                var me = this,
                    tag_name = $(grid_element).prop('tagName'),
                    is_row = $(grid_element).hasClass(this.tag.row),
                    targets = $(grid_element).parent().children(this.tagc.duplicable).filter(function() {
                        return $(this).prop('tagName') === tag_name &&
                            $(this).hasClass(me.tag.row) === is_row;
                    });

                if (!this.duplicate) {
                    targets = targets.not(grid_element);
                }
                targets.addClass(this.state.is_duplicable_target);
            }

            this.set_toolbar_invisible();

            if(this.duplicate) {
                $(this.$wrapper).addClass(this.state.is_duplicating);
            }
            if (!this.ui) this.update_notify_content(this.duplicate ? "<iwcm:text key='pagebuilder.notify_content.duplicate'/>" : "<iwcm:text key='pagebuilder.notify_content.move'/>", '');

            if(is_duplicable) {
                $(this.$wrapper).addClass(this.state.is_moving_type(this.tag.duplicable));
            }
            else if($(grid_element).hasClass(this.tag.column)) {
                $(this.$wrapper).addClass(this.state.is_moving_type(this.tag.column));
            }
            else if($(grid_element).hasClass(this.tag.row)) {
                $(this.$wrapper).addClass(this.state.is_moving_type(this.tag.row));
            }
            else if($(grid_element).hasClass(this.tag.container)) {
                $(this.$wrapper).addClass(this.state.is_moving_type(this.tag.container));
            }
            else if($(grid_element).hasClass(this.tag.section)) {
                $(this.$wrapper).addClass(this.state.is_moving_type(this.tag.section));
            }
            if (this.ui) this.set_workbench_insertion(true, $(grid_element)[0]);
        },

        move_grid_element_here: function (el) {

            var grid_element = this.get_parent_grid_element($(el)),
                moving = $(this.$wrapper).find(this.tagc._grid_element+this.statec.is_moving).first(),
                is_duplicable = moving.hasClass(this.tag.duplicable);

            if (moving.length < 1 || grid_element === null) {
                return;
            }

            if (is_duplicable && (
                !$(grid_element).hasClass(this.state.is_duplicable_target) ||
                (!$(el).hasClass(this.tag.append) && !$(el).hasClass(this.tag.prepend)) ||
                (!this.duplicate && moving[0] === $(grid_element)[0]) ||
                moving.parent()[0] !== $(grid_element).parent()[0] ||
                moving.prop('tagName') !== $(grid_element).prop('tagName') ||
                moving.hasClass(this.tag.row) !== $(grid_element).hasClass(this.tag.row)
            )) {
                return;
            }

            if (this.ui && this.ui.inserting) this.set_workbench_insertion(false, moving[0]);
            var clone = moving.clone().addClass(this.state.is_special_helper),
                moving_parent = is_duplicable ? moving.parent() : this.get_parent_grid_element(moving);

            var cloned_editors = clone.find("*[class*='editableElement']").addBack("*[class*='editableElement']");
            var me = this;
            cloned_editors.filter(this.tagc.temp_wrapper).each(function() {
                var editor = CKEDITOR.instances[$(this).attr('data-ckeditor-instance')];
                $(this).html(me.get_application_editor_data(editor)).removeAttr('id');
            });
            cloned_editors.removeAttr("data-ckeditor-instance");
            cloned_editors.removeClass("editableElement cke_editable cke_editable_inline cke_contents_ltr cke_show_borders");

            if (this.duplicate) {
                this.prepare_workbench_paste_ids(clone);
            } else {
                this.focus_ckeditor_element(this.get_surviving_ckeditor_element(moving));
                this.destroy_ckeditor_instances(moving);
                $(moving).unbind().off().remove();
            }

            if ($(el).hasClass(this.tag.append)){
                $(clone).insertAfter(grid_element);
            }
            else if($(el).hasClass(this.tag.prepend)){
                $(clone).insertBefore(grid_element);
            }
            else {
                $(grid_element).children(this.tagc.empty_placeholder).remove();
                $(clone).prependTo(grid_element);
            }

            if(this.duplicate) {
                this.duplicatedElement = $(this.statec.is_special_helper);
                this.options.onElementDuplicated();
                this.changedElement = $(this.statec.is_special_helper);
                this.options.onGridChanged();
            } else {
                this.movedElement = $(this.statec.is_special_helper);
                this.options.onElementMoved();
                this.changedElement = $(this.statec.is_special_helper);
                this.options.onGridChanged();
            }

            this.duplicate_user_style_element();
            this.set_toolbar_visible($(this.statec.is_special_helper));
            if (!is_duplicable) {
                this.create_empty_placeholder(moving_parent);
                this.check_if_parent_is_empty_row(moving_parent);
            }
            this.cancel_move_grid_element();
            this.hide_notify();
            this.focus_ckeditor_element(clone);
        },

        duplicate_user_style_element: function () {

            var el = $(this.statec.is_special_helper);

            if(typeof $(el).attr(this.user_style.attr_name) === 'undefined') {
                return;
            }

            var style_id = $(el).attr(this.user_style.attr_name),
                style_element = $('style[style-id="'+style_id+'"]').clone(),
                new_style_id = this.user_style.unique_selector(),
                new_html = $(style_element).html().replace(style_id,new_style_id);

            $(style_element).attr('style-id',new_style_id);
            $(style_element).html(new_html);
            $(style_element).appendTo(this.$wrapper);

            $(el).attr(this.user_style.attr_name,new_style_id);

        },

        check_if_parent_is_empty_row: function (moving_parent) {
            if( $(moving_parent).hasClass(this.tag.row) && $(moving_parent).children(this.tagc.empty_placeholder).length > 0 ) {
                var section = this.get_parent_grid_element(moving_parent);
                $(moving_parent).remove();
                this.create_empty_placeholder(section);
            }
        },

        cancel_move_grid_element: function () {
            if (this.ui && this.ui.inserting && this.$wrapper.hasClass(this.state.is_moving_child)) this.set_workbench_insertion(false);
            this.removeClassStartingWith($(this.$wrapper),this.state.is_moving);
            $(this.$wrapper).removeClass(this.state.is_duplicating);
            if (this.ui) {
                this.ui.bar.removeClass('is-moving');
                this.ui.moveHint.prop('hidden', true);
                this.toggle_workbench_structure(false);
                this.schedule_workbench();
            }

            $(this.$wrapper).find(this.tagc._grid_element)
                .removeClass(this.state.is_special_helper)
                .removeClass(this.state.is_moving)
                .removeClass(this.state.is_sibling_left)
                .removeClass(this.state.is_sibling_right)
                .removeClass(this.state.is_duplicable_target)
                .removeClass("som-hover-append")
                .removeClass("som-hover-prepend");
        },

        removeClassStartingWith: function (el,filter) {
            $(el).removeClass(function (index, name) {
                return (name.match(new RegExp("\\S*" + filter + "\\S*", 'g')) || []).join(' ');
            });
        },


        /*==================================================================
        /*====================|> ADD GRID ELEMENT
        /*=================================================================*/

        add_new_grid_element: function (el) {

            var me = this,
                parent = me.get_parent_grid_element($(el)),
                empty = $(el).hasClass(me.tag.empty_placeholder_button),
                content,
                new_element;

            if(!me.shift_key_down) {
                if($(parent).hasClass(me.tag.column) && empty) {
                    return;
                }
                me.show_library_tab(el);
                return;
            }

            if($(parent).hasClass(me.tag.column)) {
                if(empty) {
                    return;
                } else {
                    content = me.make_new_column(parent);
                    new_element = me.get_insert_new_element(el, content, parent);
                    me.mark_column($(new_element));
                }
            }
            else if($(parent).hasClass(me.tag.row)) {

                if(empty) {
                    content = me.make_new_column();
                } else {
                    content = me.make_new_row();
                }

                new_element = me.get_insert_new_element(el, content, parent);

                if(empty) {
                    me.mark_column(new_element);
                } else {
                    me.mark_row(new_element);
                }
            }
            else if($(parent).hasClass(me.tag.container)) {

                if(empty) {
                    content = me.make_new_row();
                } else {
                    content = me.make_new_container();
                }

                new_element = me.get_insert_new_element(el, content, parent);

                if(empty) {
                    me.mark_row(new_element);
                    new_element = $(new_element).children(this.tagc.column);
                } else {
                    me.mark_container(new_element);
                }
            }
            else if($(parent).hasClass(me.tag.section)) {

                if(empty) {
                    content = me.make_new_container();
                } else {
                    content = me.make_new_section();
                }

                new_element = me.get_insert_new_element(el, content, parent);

                if(empty) {
                    me.mark_container(new_element);
                } else {
                    me.mark_section(new_element);
                }
            }

            $(new_element).css('opacity',0);

            setTimeout(function(){
                me.set_toolbar_invisible();
                me.set_toolbar_visible(new_element);
                $(me.tagc._grid_element).removeClass(me.state.is_special_helper);
                $(new_element).css('opacity',1);
            }, 300);

            this.newElement = $(new_element);
            this.options.onNewElementAdded();
            this.changedElement = $(new_element);
            this.options.onGridChanged();
        },

        getNewElement: function () {
            return this.newElement;
        },

        getDuplicatedElement: function () {
            return this.duplicatedElement;
        },

        getMovedElement: function () {
            return this.movedElement;
        },

        getChangedElement: function () {
            return this.changedElement;
        },

        get_insert_new_element: function (el, new_element, parent) {
            var $el = $(el);
            if($el.hasClass(this.tag.append)){
                $(new_element).insertAfter(parent);
                return $(parent).next();
            }
            else if($el.hasClass(this.tag.prepend)){
                $(new_element).insertBefore(parent);
                return $(parent).prev();
            }
            else if($el.hasClass(this.tag.empty_placeholder_button)){
                if ($el.parents("."+this.tag.empty_placeholder_wrapper).length>0 && $(parent).hasClass(this.tag.wrapper)==false) {
                    //special case for fixed empty placeholder at the bottom of PB
                    //then parent is wrapper, we need to insert after last section
                    $(new_element).insertAfter(parent);
                    return $(parent).next();
                } else {
                    $(new_element).addClass(this.state.is_special_helper).prependTo(parent);
                    $(parent).children(this.tagc.empty_placeholder).off().unbind().remove();
                    return $(parent).children(this.statec.is_special_helper);
                }
            }
        },

        make_new_column: function (column) {
            var size = 3,
                parent = this.get_parent_grid_element($(column));

            if($(parent).children(this.tagc.column).length < 1) {
                size = this.options.max_col_size;
            }
            return '<div class="'+me.column.valid_prefixes[0] + size + '"></div>';
        },

        make_new_row: function () {
            return '<div class="'+this.grid.row_default_class+'"></div>';
        },

        make_new_container: function () {
            return '<div class="'+this.grid.container_default_class+'"></div>';
        },

        make_new_section: function () {
            return '<section class="'+this.grid.section_default_class+'"></section>';
        },

        /*==================================================================
        /*====================|> CREATE LIBRARY
        /*=================================================================*/

        insert_content_into_ckeditor_at_cursor: function(html) {
            var oEditor = this.library_editor_bookmark ? this.library_editor_bookmark.editor : window.getCkEditorInstance();
            if (this.library_editor_bookmark) {
                this.focus_ckeditor_without_scrolling(oEditor, this.library_editor_bookmark.marks);
            }
            if (html.indexOf("<span") == 0) {
                oEditor.insertHtml(html)
            } else if (html.indexOf("!INCLUDE")!=-1) {
                oEditor.wjInsertUpdateComponent(html);
            } else {
                oEditor.wjInsertHtml(html);
            }

            // Content insertion keeps the existing editor, so initialize new duplicable items in its column.
            this.mark_duplicable_elements($(oEditor.element.$).closest(this.tagc.column));

            if (html.indexOf("pb-split-column-placeholder")!=-1) {
                var splitElement = $(oEditor.element.$).find(".pb-split-column-placeholder").first();
                if (splitElement.length>0) {
                    var column = splitElement.closest(this.tagc.column);
                    var columnContent = column.children(this.tagc.column_content).has(splitElement);
                    if (columnContent.length === 0) {
                        splitElement.remove();
                        return;
                    }

                    // Keep the column inside a wrapper so cleanup includes its own PB attributes.
                    var clone = $("<div>").append(column.clone());
                    var newElement = clone.children().first();
                    var newContent = newElement.children(this.tagc.column_content);
                    var splitPlaceholder = newContent.find(".pb-split-column-placeholder").first();

                    // Ranges split across ancestor wrappers and include text nodes, not only element siblings.
                    var range = document.createRange();
                    range.selectNodeContents(newContent[0]);
                    range.setEndAfter(splitPlaceholder[0]);
                    range.deleteContents();
                    this.clearEditorAttributes(clone);

                    range.selectNodeContents(columnContent[0]);
                    range.setStartBefore(splitElement[0]);
                    range.deleteContents();
                    newElement.insertAfter(column);

                    // Mark the new column and initialize its editor.
                    this.mark_column(newElement);
                    this.changedElement = newElement;
                    this.options.onGridChanged();
                    this.select_workbench_element(newElement[0], true);
                    this.focus_ckeditor_element(newElement);
                }

            }
        },

        create_library: function () {
            var me = this, prefix = me.options.prefix;
            var library = '<div class="'+me.tag.library+'" role="dialog" aria-labelledby="'+prefix+'-library-title" contenteditable="false">';
            library += '<div class="'+me.tag.library_header+'"><div class="'+prefix+'-library__header-row"><i class="library-drag-handle ti ti-grip-vertical" aria-hidden="true"></i>';
            library += '<div class="'+me.tag.library_header_title+'" id="'+prefix+'-library-title"><iwcm:text key="pagebuilder.create_library.insert"/></div>';
            library += '<button type="button" class="'+prefix+'-library__close" aria-label="<iwcm:text key="pagebuilder.library.close"/>" title="<iwcm:text key="pagebuilder.library.close"/> · Esc" aria-keyshortcuts="Escape"><i class="ti ti-x" aria-hidden="true"></i></button></div>';
            library += '<div class="'+prefix+'-insert-context"></div>'+me.create_library_tab_menu()+'</div>';
            library += '<div class="'+me.tag.library_content_container+'">'+me.create_library_tab_content()+'</div></div>';

            $(library).appendTo(me.$wrapper).draggable({
                handle: '.'+prefix+'-library__header-row',
                drag: function(event, ui) { me.keep_library_in_viewport(ui.position); }
            });
            me.library_resize_handler = function() {
                if (me.$wrapper.hasClass(me.state.is_library_active)) me.keep_library_in_viewport();
            };
            $(window).on('resize', me.library_resize_handler);
            me.$wrapper.on('click', '.'+prefix+'-library__close', function() { me.hide_library(); });
        },

        /** Keeps the complete floating panel reachable after dragging or resizing the viewport. */
        keep_library_in_viewport: function(position) {
            var library = this.$wrapper.find(this.tagc.library), rect = library[0].getBoundingClientRect();
            var target = position || { left: rect.left, top: rect.top }, margin = 8;
            target.left = Math.max(margin, Math.min(target.left, window.innerWidth-rect.width-margin));
            target.top = Math.max(margin, Math.min(target.top, window.innerHeight-rect.height-margin));
            if (!position) library.css(target);
        },

        update_library_content: function() {
            var favorites = this.$wrapper.find(this.tagc.library_favorites);
            var restoreFocus = favorites[0].contains(document.activeElement);
            favorites.html(this.create_library_content_template('favorite'));
            favorites.find('.library-template-block').prop('hidden', true).filter('.library-template-block--'+this.library_type).prop('hidden', false);
            if (restoreFocus) {
                var target = favorites.find('button:visible').first();
                if (!target.length) target = this.$wrapper.find('.library-tab-link[data-library-type="favorite"]');
                target.trigger('focus');
            }
        },

        show_library_tab: function(el, editor) {
            var me = this;
            me.library_return_focus = el == null ? document.activeElement : $(el)[0];
            me.library_editor_bookmark = null;
            if (el == null) {
                editor = editor || (typeof getCkEditorInstance === 'function' ? getCkEditorInstance() : null);
                if (editor && editor.getSelection()) me.library_editor_bookmark = { editor: editor, marks: editor.getSelection().createBookmarks2(true) };
            }
            me.clicked_button = $(el);
            var parent = me.get_parent_grid_element(me.clicked_button);
            var empty = me.clicked_button.hasClass(me.tag.empty_placeholder_button);
            var type = 'section';
            if (el == null) type = 'content';
            else if ($(parent).hasClass(me.tag.column) || $(parent).hasClass(me.tag.row)) type = 'column';
            else if ($(parent).hasClass(me.tag.container)) type = 'container';
            else if (empty && ($(parent).hasClass(me.tag.section) || $(parent).hasClass(me.tag.wrapper)) && $(me.element).find(me.grid.section).length) type = 'container';
            me.library_type = type;

            var library = me.$wrapper.find(me.tagc.library);
            library.removeClass([me.tag.library_column, me.tag.library_container, me.tag.library_section, me.tag.library_content].join(' ')).addClass(me.tag['library_'+type]);
            library.find('.library-template-block').prop('hidden', true).filter('.library-template-block--'+type).prop('hidden', false);
            library.find('.library-tab-link[data-library-type="favorite"]').prop('hidden', type === 'content');
            var titles = {
                section: "<iwcm:text key='pagebuilder.library.insert.section'/>",
                container: "<iwcm:text key='pagebuilder.library.insert.container'/>",
                column: "<iwcm:text key='pagebuilder.library.insert.column'/>",
                content: "<iwcm:text key='pagebuilder.library.insert.content'/>"
            };
            library.find(me.tagc.library_header_title).text(titles[type]);
            var ui = me.ui, point = ui && ui.insertPending, context = '';
            if (point) context = point.position;
            else if (type === 'content') context = "<iwcm:text key='pagebuilder.library.at_cursor'/>";
            else if (ui) {
                if (empty) {
                    var lastSection = $(me.element).children(me.grid.section).last();
                    context = $(parent).hasClass(me.tag.empty_placeholder_wrapper) && lastSection.length ? ui.labels.insertAfter+' “'+me.workbench_name(lastSection[0])+'”' : ui.labels.insertStart;
                }
                else context = (me.clicked_button.hasClass(me.tag.prepend) ? ui.labels.insertBefore : ui.labels.insertAfter)+' “'+me.workbench_name($(parent)[0])+'”';
            }
            library.find('.'+me.options.prefix+'-insert-context').text(context).prop('hidden', !context);
            me.select_library_tab('02');
            me.show_library();
        },

        select_library_tab: function(id) {
            var library = this.$wrapper.find(this.tagc.library);
            library.find('.library-tab-link').removeClass('active').attr({ 'aria-selected': 'false', tabindex: '-1' })
                .filter('[data-tab-id="'+id+'"]').addClass('active').attr({ 'aria-selected': 'true', tabindex: '0' });
            library.find('.library-tab-item').removeClass('active').prop('hidden', true)
                .filter('[data-tab-id="'+id+'"]').addClass('active').prop('hidden', false);
        },

        create_library_tab_menu: function() {
            var me = this, prefix = me.options.prefix;
            var tab = '<div class="library-tab-menu" role="tablist" aria-label="<iwcm:text key="pagebuilder.create_library.insert"/>">';
            var labels = ["<iwcm:text key='pagebuilder.library.tab.main'/>", "<iwcm:text key='pagebuilder.library.tab.library'/>", "<iwcm:text key='pagebuilder.library.tab.favorites'/>"];
            ['basic', 'library', 'favorite'].forEach(function(type, index) {
                var id = '0'+(index+1), active = type === 'library';
                tab += '<button type="button" class="library-tab-link'+(active ? ' active' : '')+'" role="tab" aria-selected="'+active+'" tabindex="'+(active ? '0' : '-1')+'" id="'+prefix+'-library-tab-'+id+'" aria-controls="'+prefix+'-library-panel-'+id+'" data-library-type="'+type+'" data-tab-id="'+id+'">'+labels[index]+'</button>';
            });
            tab += '</div>';
            me.$wrapper.on('click', '.library-tab-link', function() { me.select_library_tab($(this).attr('data-tab-id')); });
            me.$wrapper.on('keydown', '.library-tab-link', function(e) {
                if (!['ArrowLeft', 'ArrowRight', 'Home', 'End'].includes(e.key)) return;
                e.preventDefault();
                var tabs = $(this).parent().find('.library-tab-link').filter(':visible'), index = tabs.index(this);
                if (e.key === 'Home') index = 0;
                else if (e.key === 'End') index = tabs.length-1;
                else index = (index+(e.key === 'ArrowRight' ? 1 : -1)+tabs.length)%tabs.length;
                tabs.eq(index).trigger('click').trigger('focus');
            });
            return tab;
        },

        create_library_tab_content: function() {
            var me = this,
                content_01 = me.create_library_content_template('basic'),
                content_02 = me.create_library_content_template('library'),
                content_03 = me.create_library_content_template('favorite');

            var tab = '<div class="library-tab-content">';
            tab += '<div class="library-tab-item library-tab-item--basic" data-tab-id="01" role="tabpanel" id="'+me.options.prefix+'-library-panel-01" aria-labelledby="'+me.options.prefix+'-library-tab-01" hidden>'+content_01+'</div>';
            tab += '<div class="library-tab-item library-tab-item--library active" data-tab-id="02" role="tabpanel" id="'+me.options.prefix+'-library-panel-02" aria-labelledby="'+me.options.prefix+'-library-tab-02">'+content_02+'</div>';
            tab += '<div class="library-tab-item library-tab-item--favorite '+me.tag.library_favorites+'" data-tab-id="03" role="tabpanel" id="'+me.options.prefix+'-library-panel-03" aria-labelledby="'+me.options.prefix+'-library-tab-03" hidden>'+content_03+'</div>';
            tab += '</div>';

            me.$wrapper.on('click', '.library-group-toggle', function() {
                var group = $(this).closest('.library-tab-item-button__toggler');
                me.set_library_group(group.closest('.library-template-block'), group.hasClass('active') ? $() : group);
                if (group.hasClass('active')) {
                    var results = group.closest('.library-results')[0], viewport = results.getBoundingClientRect(), header = this.getBoundingClientRect();
                    if (header.top < viewport.top) results.scrollTop += header.top-viewport.top;
                    else if (header.bottom > viewport.bottom) results.scrollTop += header.bottom-viewport.bottom;
                }
            });

            me.$wrapper.on('click', '.library-tab-item-button', function(e) {
                e.stopPropagation();

                var id = $(this).attr('data-library-item-id'),
                    parent = me.get_parent_grid_element(me.clicked_button),
                    insert_content = '',
                    empty = $(me.clicked_button).hasClass(me.tag.empty_placeholder_button),
                    template_type = me.$wrapper.find(me.tagc.library+' .library-tab-link.active').attr('data-library-type');

                if($(this).hasClass('has-group')){
                    $(me.tagc.library).addClass('show-group');
                    return;
                }

                //console.log("Library item clicked, parent=", parent, "classes=", $(parent).attr("class"), "empty=", empty, "template_type=", template_type, "id=", id);

                if (empty === true) {
                    if ($(parent).hasClass(me.tag.empty_placeholder_wrapper)) {
                        //check if there are any sections, if yes, insert after last section
                        //fixed empty placeholder at the bottom of PB
                        var lastSection = $(me.element).children(me.grid.section).last();
                        if (lastSection.length>0) {
                            parent = lastSection;
                            empty = false;
                        } else {
                            parent = $(me.element);
                        }
                    }
                }

                if (parent == null) {
                    //its content element, insert into CkEditor
                    var columns = me.get_json_object_by_attribute(me.template[template_type],'textKey','content');
                    var groups = me.get_json_object_by_attribute(columns.groups,'id',id);

                    if (groups.command) {
                        var editor = me.library_editor_bookmark ? me.library_editor_bookmark.editor : window.getCkEditorInstance();
                        // Restore the insertion caret before the dialog captures its own selection.
                        me.hide_library();
                        editor.execCommand(groups.command);
                        return;
                    }

                    //console.log("Inserting content into CKEditor:", content, "groups=", groups);
                    var html = groups.content;
                    me.insert_content_into_ckeditor_at_cursor(html);

                } else if($(parent).hasClass(me.tag.column)) {
                    if(empty) {
                        alert('error 1: column empty. Please contact web administrator');
                        return;
                    }

                    var columns = me.get_json_object_by_attribute(me.template[template_type],'textKey','column');
                    var groups = me.get_json_object_by_attribute(columns.groups,'id',id);
                    var content = groups.content;
                    var custom_style = groups.style;

                    if(custom_style != undefined && custom_style != ''){
                        var styles = $(custom_style.replace(/\n/g,""));

                        $.each(styles,function(index, elem){
                            var custom_style_id_old = $(elem).attr('style-id'),
                                custom_style_id_new = me.user_style.unique_selector();

                            // <%--// vymenim style-id atribut v <style>--%>
                            $(elem).attr('style-id',custom_style_id_new);

                            // <%--// vymenim selector v <style>--%>
                            $(elem).html( $(elem).html().replace(custom_style_id_old,custom_style_id_new) );

                            // <%--// vymenim atribut v html (vsetky vyskyty -> pretoze style moze byt prepojene na viacere elementy)--%>
                            content = content.replace(new RegExp(custom_style_id_old, 'g'),custom_style_id_new);

                            // <%--// vlozim style kam patri--%>
                            $(elem).appendTo($(me.tagc.wrapper));
                        });
                    }
                    insert_content = me.get_insert_new_element(me.clicked_button, content, parent);
                    me.mark_column(insert_content);
                }
                else if($(parent).hasClass(me.tag.row)) {
                    // <%--// pri row je vzdy empty=true, pretoze sa sem mozno dostat len z placeholdera - takze ponukam len columns.--%>
                    // <%--// if(empty) {--%>
                    // <%--    // insert_content = me.get_insert_new_element(me.clicked_button, me.template[template_type].column[id].html, parent);--%>
                    // <%--    // me.mark_column($(insert_content));--%>
                    // <%--// } else {--%>
                        var columns = me.get_json_object_by_attribute(me.template[template_type],'textKey','column');
                        var groups = me.get_json_object_by_attribute(columns.groups,'id',id);
                        var content = groups.content;
                        var custom_style = groups.style;

                        if(custom_style != undefined && custom_style != ''){

                            var styles = $(custom_style.replace(/\n/g,""));

                            $.each(styles,function(index, elem){
                                var custom_style_id_old = $(elem).attr('style-id'),
                                    custom_style_id_new = me.user_style.unique_selector();

                                // <%--// vymenim style-id atribut v <style>--%>
                                $(elem).attr('style-id',custom_style_id_new);

                                // <%--// vymenim selector v <style>--%>
                                $(elem).html( $(elem).html().replace(custom_style_id_old,custom_style_id_new) );

                                // <%--// vymenim atribut v html (vsetky vyskyty -> pretoze style moze byt prepojene na viacere elementy)--%>
                                content = content.replace(new RegExp(custom_style_id_old, 'g'),custom_style_id_new);

                                // <%--// vlozim style kam patri--%>
                                $(elem).appendTo($(me.tagc.wrapper));
                            });

                        }
                        insert_content = me.get_insert_new_element(me.clicked_button, content, parent);
                        me.mark_column(insert_content);
                    // <%--// }--%>
                }
                else if($(parent).hasClass(me.tag.container)) {
                    if(empty) {
                        alert('error 2: container empty. Please contact web administrator.');
                        return;
                    }

                    var containers = me.get_json_object_by_attribute(me.template[template_type],'textKey','container');
                    var groups = me.get_json_object_by_attribute(containers.groups,'id',id);
                    var content = groups.content;
                    var custom_style = groups.style;

                    if(custom_style != undefined && custom_style != ''){

                        var styles = $(custom_style.replace(/\n/g,""));

                        $.each(styles,function(index, elem){
                            var custom_style_id_old = $(elem).attr('style-id'),
                                custom_style_id_new = me.user_style.unique_selector();

                            // <%--// vymenim style-id atribut v <style>--%>
                            $(elem).attr('style-id',custom_style_id_new);

                            // <%--// vymenim selector v <style>--%>
                            $(elem).html( $(elem).html().replace(custom_style_id_old,custom_style_id_new) );

                            // <%--// vymenim atribut v html (vsetky vyskyty -> pretoze style moze byt prepojene na viacere elementy)--%>
                            content = content.replace(new RegExp(custom_style_id_old, 'g'),custom_style_id_new);

                            // <%--// vlozim style kam patri--%>
                            $(elem).appendTo($(me.tagc.wrapper));
                        });

                    }
                    insert_content = me.get_insert_new_element(me.clicked_button, content, parent);
                    me.mark_container(insert_content);
                }
                else if($(parent).hasClass(me.tag.section) ) {
                    if(empty) {
                        // <%--// ak je prazdna section, potrebujem vlozit container--%>
                        var containers = me.get_json_object_by_attribute(me.template[template_type],'textKey','container');
                        var groups = me.get_json_object_by_attribute(containers.groups,'id',id);
                        var content = groups.content;
                        var custom_style = groups.style;

                        //console.log("content=", content);

                        if(custom_style != undefined && custom_style != ''){
                            var styles = $(custom_style.replace(/\n/g,""));

                            $.each(styles,function(index, elem){
                                var custom_style_id_old = $(elem).attr('style-id'),
                                    custom_style_id_new = me.user_style.unique_selector();

                                // <%--// vymenim style-id atribut v <style>--%>
                                $(elem).attr('style-id',custom_style_id_new);

                                // <%--// vymenim selector v <style>--%>
                                $(elem).html( $(elem).html().replace(custom_style_id_old,custom_style_id_new) );

                                // <%--// vymenim atribut v html (vsetky vyskyty -> pretoze style moze byt prepojene na viacere elementy)--%>
                                content = content.replace(new RegExp(custom_style_id_old, 'g'),custom_style_id_new);

                                // <%--// vlozim style kam patri--%>
                                $(elem).appendTo($(me.tagc.wrapper));
                            });

                        }
                        insert_content = me.get_insert_new_element(me.clicked_button, content, parent);
                        //console.log("insert_content=", insert_content, "button=", me.clicked_button, "content=", content, "parent=", parent);
                        me.mark_container(insert_content);
                    } else {
                        var sections = me.get_json_object_by_attribute(me.template[template_type],'textKey','section');
                        var groups = me.get_json_object_by_attribute(sections.groups,'id',id);
                        var content = groups.content;
                        var custom_style = groups.style;

                        if(custom_style != undefined && custom_style != ''){
                            var styles = $(custom_style.replace(/\n/g,""));

                            $.each(styles,function(index, elem){
                                var custom_style_id_old = $(elem).attr('style-id'),
                                    custom_style_id_new = me.user_style.unique_selector();

                                // <%--// vymenim style-id atribut v <style>--%>
                                $(elem).attr('style-id',custom_style_id_new);

                                // <%--// vymenim selector v <style>--%>
                                $(elem).html( $(elem).html().replace(custom_style_id_old,custom_style_id_new) );

                                // <%--// vymenim atribut v html (vsetky vyskyty -> pretoze style moze byt prepojene na viacere elementy)--%>
                                content = content.replace(new RegExp(custom_style_id_old, 'g'),custom_style_id_new);

                                // <%--// vlozim style kam patri--%>
                                $(elem).appendTo($(me.tagc.wrapper));
                            });

                        }
                        insert_content = me.get_insert_new_element(me.clicked_button, content, parent);
                        me.mark_section(insert_content);
                    }
                }
                else if( $(parent).hasClass(me.tag.wrapper) ){
                    var content = me.get_json_object_by_attribute(me.get_json_object_by_attribute(me.template[template_type],'textKey','section').groups,'id',id).content;
                    insert_content = me.get_insert_new_element(me.clicked_button, content, parent);
                    me.mark_section(insert_content);
                }

                try {
                    //set ID of PB block
                    if (insert_content!="") insert_content.attr("data-pb-id", id);
                } catch (e) {}

                if (parent != null) {
                    me.set_toolbar_visible(insert_content);
                    $(me.tagc._grid_element).removeClass(me.state.is_special_helper);

                    me.newElement = $(insert_content);
                    me.options.onNewElementAdded();
                    me.changedElement = $(insert_content);
                    me.options.onGridChanged();
                }

                me.hide_library(insert_content || true);

                //console.log("kliknutie na pridaj v zakladne, esc simulate");
                me.disable_after_esc_pressed(true);
            });

            me.$wrapper.on('click','.library-tab-item-delete-favorite',function(e){
                e.stopPropagation();
                if(!confirm("<iwcm:text key='pagebuilder.library.remove_from_favorites'/>")){
                    return;
                }

                var dis = this,
                    id = $(dis).parent().attr('data-library-item-id'),
                    template_type = 'favorite',
                    type = me.library_type;

                var columns = me.get_json_object_by_attribute(me.template[template_type], 'textKey', type);
                var groups = me.get_json_object_by_attribute(columns.groups, 'id', id);
                var filePath = groups.filePath;

                $.post( "/admin/grideditor/delete/element", {filePath:filePath, templateGroupId: me.options.template_group_id}, function(data) {
                    if(data.result){
                        // <%--// zmazanie elementu v kniznici - nech nedopytujeme znova vsetko a neparsujeme, tak proste len zmazeme ten element v kniznici. --%>
                        $.each(me.template.favorite,function(i,v){
                            if(v.textKey==type){
                                $.each(v.groups,function(ind,val){
                                    if(val.id==id) {
                                        me.template.favorite[i].groups.splice(ind,1);
                                    }
                                });
                            }
                        });
                        me.update_library_content();

                    }else {
                        console.error(data);
                    }
                }).fail(function( jqxhr, textStatus, error ) {
                    console.error( "Request DELETE FAVORITE ELEMENT Failed: " + textStatus + ", " + error );
                });


            });

            me.$wrapper.on('click', '.library-tag-item-btn', function() {
                var button = $(this), buttons = button.closest('.library-tags-block').find('.library-tag-item-btn');
                if (button.attr('aria-pressed') === 'true' && button.attr('data-library-tag')) button = buttons.filter('[data-library-tag=""]');
                buttons.attr('aria-pressed', 'false');
                button.attr('aria-pressed', 'true');
                me.filter_library();
            });
            me.$wrapper.on('input', '.library-filter-input', function() { me.filter_library(); });
            me.$wrapper.on('click', '.library-clear-filters', function() {
                var block = $(this).closest('.library-template-block');
                block.find('.library-filter-input').val('').trigger('focus');
                block.find('.library-tag-item-btn').attr('aria-pressed', 'false').filter('[data-library-tag=""]').attr('aria-pressed', 'true');
                me.filter_library();
            });

            me.$wrapper.on('click', '.library-full-width-item', function(e) {
                e.stopPropagation();

                var id = $(this).attr('data-library-item-id'),
                    count = $(this).attr('data-library-count-id'),
                    group_id = $(this).attr('data-library-group-id'),
                    parent = me.get_parent_grid_element(me.clicked_button),
                    insert_content = '',
                    template_type = me.$wrapper.find(me.tagc.library+' .library-tab-link.active').attr('data-library-type');

                var parentTag = null;
                if ($(parent).hasClass(me.tag.column)) parentTag = "column";
                else if($(parent).hasClass(me.tag.row)) parentTag = "container";
                else if($(parent).hasClass(me.tag.container)) parentTag = "container";
                else if($(parent).hasClass(me.tag.section)) parentTag = "section";
                else if($(parent).hasClass(me.tag.content)) parentTag = "content";

                //ak sa klikne na emptybutton musime posunut uroven parenta vyssie
                var emptyClick = me.clicked_button.hasClass(me.tag.empty_placeholder_button);
                //console.log("emptyClick=", emptyClick);
                //console.log("parentTag=", parentTag);
                if (emptyClick===true) {
                    //null je pri vlozeni do prazdnej stranky
                    if (parentTag==null) {
                        parentTag = "section";
                        parent = me.element;

                        //check if there are any sections, if yes, insert after last section
                        //fixed empty placeholder at the bottom of PB
                        var lastSection = $(me.element).children(me.grid.section).last();
                        if (lastSection.length>0) {
                            parent = lastSection;
                        }
                    }
                    else if(parentTag=="container") parentTag = "column";
                    else if (parentTag=="section") parentTag = "container";
                }

                if (parentTag == null) parentTag = "content";
                //console.log("parentTag2=", parentTag, "parent=", parent, "button=", me.clicked_button, "group_id=", group_id, "id=", id);

                var html = me.get_json_object_by_attribute(me.template[template_type], 'textKey', parentTag).groups[group_id].blocks[count].content;
                //console.log("html=", html);

                if ("content" === parentTag) {
                    //insert content block into CKEditor
                    html = html.trim();
                    me.insert_content_into_ckeditor_at_cursor(html);
                }
                else if(parentTag != null) {
                        var clicked_button = me.clicked_button;

                        //ak vkladam tab-pane tak ho fyzicky potrebujem vlozit do div.tab-content (ak existuje)
                        if (html.indexOf("<div class=\"tab-pane")==0) {
                            var tabContent = parent.find("div.tab-content");
                            //toto je ked klikneme na nadpis nad tabmi
                            if (tabContent.length==0) tabContent = parent.parent().find("div.tab-content");
                            //console.log("tabContent=", tabContent);
                            if (tabContent.length>0) {
                                //console.log("html=", tabContent.html());
                                if (tabContent.find("div").length==0) {
                                    //je prazdny, zmenme ciel na div.tab-content akoby bolo kliknute na + tlacidlo
                                    parent = tabContent;
                                    //console.log("parent3=", parent);
                                    clicked_button = $("<div/>");
                                    clicked_button.addClass(me.tag.empty_placeholder_button);
                                }
                            }
                        }

                        //ak vkladam accordion vkladam ho do existujuceho div.pb-autoaccordion (ak existuje)
                        if (html.indexOf("<div class=\"md-accordion-item")==0) {
                            //console.log("parent=", parent);
                            var accordion = parent.find("div.pb-autoaccordion");
                            //toto je ked klikneme na nadpis nad accordionom
                            if (accordion.length==0) accordion = parent.parents("div.pb-autoaccordion");
                            if (accordion.length>0) {
                                if (accordion.find("div.card, div.md-accordion-item, div.accordion-item").length==0) {
                                    parent = accordion;
                                    //davame to az za nadpis
                                    var containers = parent.find("div.pb-container");
                                    if (containers.length==0) {
                                        clicked_button = $("<div/>");
                                        clicked_button.addClass(me.tag.empty_placeholder_button);
                                    } else {
                                        parent = $(containers[containers.length-1]);
                                        clicked_button = $("<div/>");
                                        clicked_button.addClass(me.tag.append);
                                    }
                                }
                                accordion.find("."+me.tag.empty_placeholder).remove();
                            }
                        }

                        var uniqueid = Math.round(new Date().getTime()/100);
                        html = html.replace(/__ID__/gi, "_"+uniqueid);

                        //console.log("Inserting HTML: ", html, " parentTag: ", parentTag, " template_type: ", template_type);
                        insert_content = me.get_insert_new_element(clicked_button, html, parent);
                        //console.log("insert_content: ", insert_content);
                        var iwcmWriteElement = insert_content.find("[data-iwcm-write]");
                        //console.log("iwcmWriteElement=", iwcmWriteElement);
                        if (iwcmWriteElement.length > 0) {
                            iwcmWriteElement.each(function(index) {
                                var writeElement = $(this);
                                var data = writeElement.data("iwcm-write");
                                var remove = writeElement.data("iwcm-remove");

                                writeElement.removeAttr("data-iwcm-write");
                                writeElement.removeAttr("data-iwcm-remove");

                                //console.log("writeElement=", writeElement, "remove=", remove, "data=", data);

                                if ("true"==remove || "tag"==remove) {
                                    writeElement[0].outerHTML = data;
                                } else {
                                    writeElement.html(data);
                                }
                            })
                        }

                        //TODO: execute tag
                        me.thExecuteTag("data-th-src", "src", insert_content);
                        me.thExecuteTag("data-th-href", "href", insert_content);

                        //inserted block can possibly have multiple sections/containers/columns so we must mark all grid elements
                        me.mark_grid_elements();

                        //set ID of PB block
                        insert_content.attr("data-pb-id", id);
                }

                me.set_toolbar_visible(insert_content);
                $(me.tagc._grid_element).removeClass(me.state.is_special_helper);

                me.newElement = $(insert_content);
                me.options.onNewElementAdded();
                me.changedElement = $(insert_content);
                me.options.onGridChanged();

                me.hide_library(insert_content || true);

                //console.log("kliknutie na pridaj v library, esc simulate");
                me.disable_after_esc_pressed(true);
            });

            return tab;
        },

        /** Opens one category, keeping its visual and accessible states in sync. */
        set_library_group: function(templateBlock, activeGroup) {
            templateBlock.find('.library-tab-item-button__toggler').each(function() {
                var group = $(this), active = activeGroup.length && this === activeGroup[0];
                group.toggleClass('active', Boolean(active));
                group.children('.library-group-toggle').attr('aria-expanded', String(Boolean(active)));
                group.children('.library-full-width-item__wrapper').prop('hidden', !active);
            });
        },

        filter_library: function() {
            var me = this, templateBlock = me.$wrapper.find('.library-tab-item--library .library-template-block--'+me.library_type);
            if (!templateBlock.length) return;
            var tag = templateBlock.find('.library-tag-item-btn[aria-pressed="true"]').attr('data-library-tag') || '';
            var search = (templateBlock.find('.library-filter-input').val() || '').trim().toLocaleLowerCase();
            var filtering = Boolean(tag || search), activeGroup = templateBlock.find('.library-tab-item-button__toggler.active');
            var resultCount = 0;
            templateBlock.toggleClass('tag-filter-active', filtering);
            templateBlock.find('.library-tab-item-button__toggler').each(function() {
                var group = $(this), count = 0;
                group.find('.library-full-width-item').each(function() {
                    var card = $(this), tags = JSON.parse(card.attr('data-library-tags'));
                    var matches = (!tag || tags.includes(tag)) && (!search || card.attr('data-library-label').toLocaleLowerCase().includes(search));
                    card.prop('hidden', !matches).toggleClass('active', filtering && matches);
                    if (matches) count++;
                });
                resultCount += count;
                group.prop('hidden', count === 0).toggleClass('filtered-active', filtering && count > 0);
                group.children('.library-group-toggle').find('.library-count').text(count);
            });
            templateBlock.find('.library-results > .library-tab-item-button').each(function() {
                var item = $(this), matches = !tag && (!search || item.attr('data-library-label').toLocaleLowerCase().includes(search));
                item.prop('hidden', !matches);
                if (matches) resultCount++;
            });
            if (filtering) {
                if (!activeGroup.length || activeGroup.prop('hidden')) activeGroup = templateBlock.find('.library-tab-item-button__toggler').filter(function() { return !this.hidden; }).first();
            } else activeGroup = $();
            me.set_library_group(templateBlock, activeGroup);
            templateBlock.find('.library-empty').prop('hidden', resultCount > 0);
        },

        /**
         * Replace Thymeleaf code from html file, because it is prepared as thymeleaf but read as plain html
         * @param dataTagName
         * @param realTagName
         * @param insert_content
         */
        thExecuteTag: function(dataTagName, realTagName, insert_content) {
            var element = insert_content.find("["+dataTagName+"]");
            //console.log("thExecuteTag=", element);
            if (element.length > 0) {
                element.each(function(index) {
                    var writeElement = $(this);
                    //z tagName odstran data-
                    var data = writeElement.data(dataTagName.substring(5));

                    writeElement.removeAttr(dataTagName);

                    //uprav zakladne vyrazy
                    //console.log("ninja=", ninja)
                    if (typeof ninja != "undefined" && ninja != null && typeof ninja.temp != "undefined") {
                        $.each(ninja.temp, function( key, col ) {
                            //console.log("Executing ninja: key=", key, "col=", col);
                            data = data.replaceAll("$"+"{ninja.temp."+key+"}", col);
                        });
                    }

                    //console.log("writeElement=", writeElement, "data=", data);

                    writeElement.attr(realTagName, data);
                })
            }
        },

        /** Builds picker cards while preserving the original template and block identifiers. */
        create_library_content_template: function(type) {
            var me = this, content = '';
            function escape(value) {
                return String(value == null ? '' : value).replace(/&/g, '&amp;').replace(/</g, '&lt;').replace(/>/g, '&gt;').replace(/"/g, '&quot;').replace(/'/g, '&#39;');
            }
            ['section', 'container', 'column', 'content'].forEach(function(group) {
                var tags = new Map(), total = 0, cards = '';
                var groups = me.get_json_object_by_attribute(me.template[type], 'textKey', group).groups || [];
                $.each(groups, function(groupIndex, obj) {
                    if (obj.blocks != null) {
                        var panelId = me.options.prefix+'-library-group-'+type+'-'+group+'-'+groupIndex;
                        cards += '<div class="library-tab-item-button__toggler" data-library-item-id="'+escape(obj.id)+'">';
                        cards += '<button type="button" class="library-group-toggle" aria-expanded="false" aria-controls="'+panelId+'"><i class="library-chevron ti ti-chevron-down" aria-hidden="true"></i><span class="library-group-label">'+escape(obj.textKey)+'</span><span class="library-count">'+obj.blocks.length+'</span></button>';
                        cards += '<div class="library-full-width-item__wrapper" id="'+panelId+'" hidden>';
                        $.each(obj.blocks, function(blockIndex, block) {
                            var blockTags = Array.from(new Set((block.tags || []).map(function(tag) { return tag.trim(); }).filter(Boolean)));
                            blockTags.forEach(function(tag) { tags.set(tag, (tags.get(tag) || 0)+1); });
                            total++;
                            var noImage = !block.imagePath || block.imagePath === '/components/grideditor/data/default.png';
                            cards += '<button type="button" class="library-full-width-item'+(noImage ? ' library-full-width-item--no-image' : '')+'" data-library-group-id="'+groupIndex+'" data-library-count-id="'+blockIndex+'" data-library-item-id="'+escape(block.id)+'" data-library-label="'+escape(block.textKey)+'" data-library-tags="'+escape(JSON.stringify(blockTags))+'">';
                            if (!noImage) cards += '<img src="'+escape(block.imagePath)+'" alt="" loading="lazy">';
                            cards += '<span class="library-card-caption"><span>'+escape(block.textKey)+'</span><i class="ti ti-plus" aria-hidden="true"></i></span></button>';
                        });
                        cards += '</div></div>';
                    } else {
                        var label = type === 'basic' ? obj.textKey : escape(obj.textKey);
                        if (type === 'library') total++;
                        if (type === 'favorite') cards += '<div class="library-favorite-item" data-library-item-id="'+escape(obj.id)+'">';
                        cards += '<button type="button" class="library-tab-item-button" data-library-item-id="'+escape(obj.id)+'" data-library-label="'+escape(obj.textKey)+'">'+label+'</button>';
                        if (type === 'favorite') cards += '<button type="button" class="library-tab-item-delete-favorite" aria-label="<iwcm:text key="pagebuilder.library.delete_favorite"/>: '+escape(obj.textKey)+'"><i class="ti ti-trash" aria-hidden="true"></i></button></div>';
                    }
                });
                content += '<div class="library-template-block library-template-block--'+group+'">';
                if (type === 'library') {
                    content += '<div class="library-filters"><div class="library-filter-block"><i class="ti ti-search" aria-hidden="true"></i><input type="search" class="library-filter-input" aria-label="<iwcm:text key="pagebuilder.library.search"/>" placeholder="<iwcm:text key="pagebuilder.library.search"/>"></div>';
                    content += '<div class="library-tags-block"><button type="button" class="library-tag-item-btn" data-library-tag="" aria-pressed="true"><span><iwcm:text key="pagebuilder.library.all"/></span><span class="library-count">'+total+'</span></button>';
                    tags.forEach(function(count, tag) {
                        content += '<button type="button" class="library-tag-item-btn" data-library-tag="'+escape(tag)+'" aria-pressed="false"><span>'+escape(tag)+'</span><span class="library-count">'+count+'</span></button>';
                    });
                    content += '</div></div>';
                }
                content += '<div class="library-results">'+cards;
                if (type === 'library' || !groups.length) {
                    content += '<div class="library-empty" role="status"'+(groups.length ? ' hidden' : '')+'><p><iwcm:text key="pagebuilder.library.empty"/></p>';
                    if (type === 'library') content += '<button type="button" class="library-clear-filters"><iwcm:text key="pagebuilder.library.clear_filters"/></button>';
                    content += '</div>';
                }
                content += '</div></div>';
            });
            return content;
        },

        show_library: function () {
            var me = this;
            me.$wrapper.addClass(me.state.is_library_active);
            me.set_toolbar_invisible();
            me.keep_library_in_viewport();
            setTimeout(function() {
                if (!me.$wrapper.hasClass(me.state.is_library_active)) return;
                me.filter_library();
                var input = me.$wrapper.find('.library-tab-item.active .library-filter-input:visible').first();
                if (input.length) input[0].focus({ preventScroll: true });
            }, 100);
        },

        hide_library: function(inserted) {
            if (!this.$wrapper.hasClass(this.state.is_library_active)) return;
            this.$wrapper.removeClass(this.state.is_library_active);
            var ui = this.ui, bookmark = this.library_editor_bookmark, returnFocus = this.library_return_focus;
            this.library_editor_bookmark = null;
            this.library_return_focus = null;
            if (ui && ui.inserting && ui.insertPending) {
                var point = ui.insertPending;
                ui.insertPending = null;
                if (inserted && $(inserted)[0] && $(inserted)[0].isConnected) {
                    ui.bookmarks = null;
                    this.set_workbench_insertion(false);
                    this.select_workbench_element($(inserted)[0], true);
                    this.focus_ckeditor_element($(inserted)[0]);
                } else {
                    window.scrollTo({ left: ui.insertScroll.x, top: ui.insertScroll.y, behavior: 'instant' });
                    this.position_workbench_insertion(ui.bar[0].getBoundingClientRect().bottom);
                    var destination = ui.insertPoints.find(item => item.source[0] === point.source[0]);
                    (destination ? destination.button : ui.bar.find('[data-pb-action=insert]'))[0].focus({ preventScroll: true });
                }
            } else if (!inserted) {
                if (bookmark && bookmark.editor.status === 'ready') {
                    this.focus_ckeditor_without_scrolling(bookmark.editor, bookmark.marks);
                } else {
                    var target = returnFocus && returnFocus.isConnected && $(returnFocus).is(':visible') ? returnFocus : this.clicked_button[0];
                    if (target && target.isConnected) target.focus({ preventScroll: true });
                }
            } else if ($(inserted)[0] && $(inserted)[0].isConnected) this.focus_ckeditor_element($(inserted)[0]);
        },

        /**
         * vrati json objekt z json pola na zaklade atributu a jeho hodnoty
         * @param json_array
         * @param attribute_name
         * @param attribute_value
         * @returns {{}}
         */
        get_json_object_by_attribute: function(json_array,attribute_name, attribute_value) {
            var ret = {};
            $.each(json_array,function( index,json_object ){
                if(json_object.hasOwnProperty(attribute_name) && json_object[attribute_name]===attribute_value){
                    ret =  json_object;
                }
            });
            return ret;
        },

        /*==================================================================
        /*====================|> CREATE NOTIFY PANEL
        /*=================================================================*/

        create_notify: function () {

            var notify  = '<div class="'+this.tag.notify+'">';
            //notify += '<div class="'+this.tag.notify_header+'"><iwcm:text key="pagebuilder.helper"/></div>';
            notify += '<div class="'+this.tag.notify_content+'"></div>';
            notify += '<div class="'+this.tag.notify_footer+'">'+ this.build_button(this.tag.notify_footer_button, '<iwcm:text key="pagebuilder.escape"/>') + '</div>';
            notify += '</div>';

            $(notify).appendTo(this.$wrapper);
        },

        update_notify_content: function (headline,text) {
            $(this.tagc.notify_content).html('<span>'+headline+'</span>'+text);
            this.show_notify();
        },

        show_notify: function () {
            $(this.$wrapper).addClass(this.state.is_notify_active);
        },

        hide_notify: function () {
            $(this.$wrapper).removeClass(this.state.is_notify_active);
            $(this.tagc.library).removeClass('show-group');

            //prepni sa do normalneho rezimu
            this.disable_after_esc_pressed(true);
        },

        disable_after_esc_pressed: function (forceEsc) {
            //console.log("forceEsc=", forceEsc);
            if(this.esc_key_down || (typeof forceEsc != "undefined" && forceEsc==true)) {
                if (this.$wrapper.find('.'+this.state.is_resize_columns).length) this.cancel_resize_columns();
                if (this.$wrapper.hasClass(this.state.is_moving_child)) this.cancel_move_grid_element();

                if($(this.$wrapper).hasClass(this.state.has_child_toolbar_active) && !$(this.$wrapper).hasClass(this.state.is_notify_active)){
                    this.set_toolbar_invisible();
                }

                if($(this.$wrapper).hasClass(this.state.is_notify_active)){
                    $(this.tagc.notify_footer_button).click().trigger('click');
                }

                if($(this.$wrapper).hasClass(this.state.is_library_active)){
                    this.hide_library();
                }
            }
        },

        /*==================================================================
        /*====================|> CREATE MODAL
        /*=================================================================*/

        /**
         *
         * @returns CSS selector prefix to modal form to safely get values from inputs
         */
        getModalFormPrefix: function() {
            return "div." + this.options.prefix + "-modal form[name=" + this.options.prefix + "-form] ";
        },

        create_modal: function () {
            var me = this,
                content = '';

            // <%--  ---------------  TAB 01  --%>

            var background_color = me.build_input('background-color',"<iwcm:text key='pagebuilder.modal.color'/>");
            var background_image = me.build_input_elfinder('background-image',"<iwcm:text key='pagebuilder.modal.background_image'/>");
            content += me.build_input_group(background_color,'01');
            content += me.build_input_group(background_image,'01');

            // <%--  ---------------  TAB 02  --%>

            var text_align_type = {
                inherit: '<iwcm:text key="pagebuilder.modal.text-align.inherit"/>',
                left: '<iwcm:text key="pagebuilder.modal.text-align.left"/>',
                center: '<iwcm:text key="pagebuilder.modal.text-align.center"/>',
                right: '<iwcm:text key="pagebuilder.modal.text-align.right"/>'
            };

            var text_align = me.build_radio(text_align_type,'text-align','<iwcm:text key="pagebuilder.modal.text-align"/>');

            content += me.build_input_group(text_align,'02');

            // <%--  ---------------  TAB 03  --%>

            var margin_padding = me.build_four_inputs_in_row("<iwcm:text key='pagebuilder.modal.margin'/>",[
                {   prop:'margin-top',      label: '<iwcm:text key="pagebuilder.modal.margin.top"/>' },
                {   prop: 'margin-bottom',  label: '<iwcm:text key="pagebuilder.modal.margin.bottom"/>'},
                {   prop: 'margin-left',    label: '<iwcm:text key="pagebuilder.modal.margin.left"/>'},
                {   prop: 'margin-right',   label: '<iwcm:text key="pagebuilder.modal.margin.right"/>'}
            ]);

            margin_padding += me.build_four_inputs_in_row("<iwcm:text key='pagebuilder.modal.padding'/>",[
                {   prop:'padding-top',      label: '<iwcm:text key="pagebuilder.modal.padding.top"/>' },
                {   prop: 'padding-bottom',  label: '<iwcm:text key="pagebuilder.modal.padding.bottom"/>'},
                {   prop: 'padding-left',    label: '<iwcm:text key="pagebuilder.modal.padding.left"/>'},
                {   prop: 'padding-right',   label: '<iwcm:text key="pagebuilder.modal.padding.right"/>'}
            ]);

            content += me.build_input_group(margin_padding,'03');

            // <%--  ---------------  TAB 04  --%>

            var border_radius = me.build_four_inputs_in_row("<iwcm:text key='pagebuilder.modal.border-radius'/>",[
                {   prop:'border-top-left-radius',      label: '<iwcm:text key="pagebuilder.modal.border-radius.top_left"/>' },
                {   prop: 'border-top-right-radius',  label: '<iwcm:text key="pagebuilder.modal.border-radius.top_right"/>'},
                {   prop: 'border-bottom-left-radius',    label: '<iwcm:text key="pagebuilder.modal.border-radius.bottom_left"/>'},
                {   prop: 'border-bottom-right-radius',   label: '<iwcm:text key="pagebuilder.modal.border-radius.bottom_right"/>'}
            ]);

            content += me.build_input_group(border_radius,'04');

            // <%--  ---------------  TAB 05  --%>

            var border = me.build_four_inputs_in_row("<iwcm:text key='pagebuilder.modal.border'/>",[
                {   prop:'border-top-width',      label: '<iwcm:text key="pagebuilder.modal.border.top"/>' },
                {   prop: 'border-bottom-width',    label: '<iwcm:text key="pagebuilder.modal.border.bottom"/>'},
                {   prop: 'border-right-width',  label: '<iwcm:text key="pagebuilder.modal.border.right"/>'},
                {   prop: 'border-left-width',   label: '<iwcm:text key="pagebuilder.modal.border.left"/>'}
            ]);

            var border_style_type = {
                none: '<iwcm:text key="pagebuilder.modal.border-style.none"/>',
                solid: '<iwcm:text key="pagebuilder.modal.border-style.solid"/>',
                dashed: '<iwcm:text key="pagebuilder.modal.border-style.dashed"/>',
                dotted: '<iwcm:text key="pagebuilder.modal.border-style.dotted"/>'
            };

            border += me.build_radio(border_style_type,'border-style', '<iwcm:text key="pagebuilder.modal.border-style"/>');
            border += me.build_input('border-color','<iwcm:text key="pagebuilder.modal.border-color"/>');

            content += me.build_input_group(border,'05');

            // <%--  ---------------  TAB 06  --%>

            var box_shadow = '<div class="'+me.tag.style_input_group_four_in_row+'">';
            box_shadow += me.build_input_number('box-shadow-horizontal', '<iwcm:text key="pagebuilder.modal.box-shadow.horizontal"/>');
            box_shadow += me.build_input_number('box-shadow-vertical', '<iwcm:text key="pagebuilder.modal.box-shadow.vertical"/>');
            box_shadow += me.build_input_number('box-shadow-blur', '<iwcm:text key="pagebuilder.modal.box-shadow.blur"/>');
            box_shadow += me.build_input_number('box-shadow-spread', '<iwcm:text key="pagebuilder.modal.box-shadow.spread"/>');
            box_shadow += '</div>';
            box_shadow += me.build_input_hidden('box-shadow');
            box_shadow += me.build_input('box-shadow-color','<iwcm:text key="pagebuilder.modal.box-shadow.color"/>');

            content += me.build_input_group(box_shadow,'06');

            // <%--  ---------------  POKROCILE  --%>
            var sizes = me.build_input('width','<iwcm:text key="pagebuilder.modal.width"/>');
            sizes += me.build_input('min-width','<iwcm:text key="pagebuilder.modal.width.min"/>');
            sizes += me.build_input('max-width','<iwcm:text key="pagebuilder.modal.width.max"/>');
            sizes += me.build_input('height','<iwcm:text key="pagebuilder.modal.height"/>');
            sizes += me.build_input('min-height','<iwcm:text key="pagebuilder.modal.height.min"/>');
            sizes += me.build_input('max-height','<iwcm:text key="pagebuilder.modal.height.max"/>');

            content += me.build_input_group(sizes,'07');

            var visibility = "";

            //visibility += me.build_checkbox('visibility-xs','<iwcm:text key="pagebuilder.modal.visibility.xs"/>');
            visibility += me.build_checkbox('visibility-sm','<iwcm:text key="pagebuilder.modal.visibility.sm"/>');
            visibility += me.build_checkbox('visibility-md','<iwcm:text key="pagebuilder.modal.visibility.md"/>');
            //visibility += me.build_checkbox('visibility-lg','<iwcm:text key="pagebuilder.modal.visibility.lg"/>');
            visibility += me.build_checkbox('visibility-xl','<iwcm:text key="pagebuilder.modal.visibility.xl"/>');
            content += me.build_input_group(visibility,'08');

            var selectors = me.build_input('selector-id','<iwcm:text key="pagebuilder.modal.id"/>');
            selectors += me.build_input('selector-class','<iwcm:text key="pagebuilder.modal.class"/>');
            selectors += me.build_input('attr-title','<iwcm:text key="editor.htmlprop.title"/>');
            content += me.build_input_group(selectors,'10');

            var style_connection = me.build_style_connections();
            content += me.build_input_group(style_connection,'11');

            var z_index = me.build_input('z-index','<iwcm:text key="pagebuilder.modal.z-index"/>');
            z_index += '<div class="'+me.tag.modal_zindex+'"></div>';
            content += me.build_input_group(z_index,'12');

            var header = '<div class="'+me.options.prefix+'-modal__header-row"><i class="modal-drag-handle ti ti-grip-vertical" aria-hidden="true"></i>';
            header += '<span class="header-title" id="'+me.options.prefix+'-style-title"></span>';
            header += '<button type="button" class="'+me.tag.modal_header_button_show+'" aria-label="<iwcm:text key="pagebuilder.modal.locate"/>" title="<iwcm:text key="pagebuilder.modal.locate"/>"><i class="ti ti-focus-2" aria-hidden="true"></i></button>';
            header += '<button type="button" class="'+me.tag.modal_header_button_close+'" aria-label="<iwcm:text key="pagebuilder.modal.btn.close"/>"><i class="ti ti-x" aria-hidden="true"></i></button></div>';
            header += '<div class="'+me.options.prefix+'-modal__context"></div>';
            content = me.build_style_accordion(content);

            var footer = me.build_button(me.tag.modal_footer_button_reset, '<iwcm:text key="pagebuilder.modal.btn.reset"/>');
            footer += me.build_button(me.tag.modal_footer_button_close, '<iwcm:text key="pagebuilder.modal.btn.close"/>');
            footer += me.build_button(me.tag.modal_footer_button_save, '<iwcm:text key="pagebuilder.modal.btn.save"/>');

            var modal = '<div class="'+me.tag.modal+'" role="dialog" aria-labelledby="'+me.options.prefix+'-style-title" tabindex="-1" contenteditable="false">';
            modal += '<div class="'+me.tag.modal_header+'">'+header+'</div>';
            modal += '<div class="'+me.tag.modal_content+'"><form name="'+me.options.prefix+'-form">'+content+'</form></div>';
            modal += '<div class="'+me.tag.modal_footer+'">'+footer+'</div>';
            modal += '</div>';

            $(modal).appendTo(me.$wrapper);

            me.make_modal_draggable();
            me.$wrapper.on('click', '.'+me.options.prefix+'-style-accordion__toggle', function() {
                var button = $(this), open = button.attr('aria-expanded') !== 'true';
                button.attr('aria-expanded', String(open));
                button.next().prop('hidden', !open);
            });
            me.$wrapper.on('click', me.tagc.modal_header_button_close, function() { me.close_modal(); });
            me.$wrapper.on('click', me.tagc.modal+' .'+me.options.prefix+'-input-group-addon', function() {
                openImageDialogWindow(me.options.prefix+'-form', $(this).attr('data-image-property'), '');
            });

            me.set_spinner('margin-top', -500, 500);
            me.set_spinner('margin-bottom', -500, 500);
            me.set_spinner('margin-left', -500, 500);
            me.set_spinner('margin-right', -500, 500);

            me.set_spinner('padding-top', -500, 500);
            me.set_spinner('padding-bottom', -500, 500);
            me.set_spinner('padding-left', -500, 500);
            me.set_spinner('padding-right', -500, 500);

            me.set_spinner('border-top-left-radius', 0, 100);
            me.set_spinner('border-top-right-radius', 0, 100);
            me.set_spinner('border-bottom-left-radius', 0, 100);
            me.set_spinner('border-bottom-right-radius', 0, 100);

            me.set_spinner('border-top-width', 0, 50);
            me.set_spinner('border-bottom-width', 0, 50);
            me.set_spinner('border-left-width', 0, 50);
            me.set_spinner('border-right-width', 0, 50);

            me.set_spinner('box-shadow-horizontal', -50, 50);
            me.set_spinner('box-shadow-vertical', -50, 50);
            me.set_spinner('box-shadow-blur', 0, 50);
            me.set_spinner('box-shadow-spread', 0, 50);

            me.set_spinner('z-index', 0, 10000);

            me.set_box_shadow('box-shadow');

            me.set_minicolors('box-shadow-color');
            me.set_minicolors('background-color');
            me.set_minicolors('border-color');

            me.$wrapper.on('click', me.tagc.modal_header_button_show, function() {

                var scrollTime = 600;

                $('html,body').animate({
                    scrollTop: $(me.user_style.current_element).offset().top - $(window).height()/2
                }, scrollTime);

                setTimeout(function(){
                    $(me.user_style.current_element).addClass(me.state.is_blinking);
                    setTimeout(function(){
                        $(me.user_style.current_element).removeClass(me.state.is_blinking);
                    },1500);
                },scrollTime);

            });

            me.$wrapper.on('click', me.tagc.connection_reference, function() {

                var $el = $(this).data('connection-reference');
                var scrollTime = 600;

                $('html,body').animate({
                    scrollTop: $el.offset().top - $(window).height()/2
                }, scrollTime);

                setTimeout(function(){
                    $el.addClass(me.state.is_blinking);
                    setTimeout(function(){
                        $el.removeClass(me.state.is_blinking);
                    },1500);
                },scrollTime);

            });

            me.$wrapper.on('change', me.tagc.style_input_group_four_in_row_checkbox, function() {
                var $dis = $(this),
                    disVal = $dis.is(':checked'),
                    $parent = $dis.closest(me.tagc.style_input_group_four_in_row);

                if($dis.hasClass(me.tag.style_input_group_four_in_row_checkbox_all)){
                    if(disVal){ $parent.addClass('all'); }
                    else{       $parent.removeClass('all'); }
                    $parent.find(me.tagc.style_input_group_four_in_row_checkbox_first_second+', '+me.tagc.style_input_group_four_in_row_checkbox_third_fourth).prop('disabled',disVal).prop('checked',disVal);
                    $parent.find(me.tagc.style_input_group_four_in_row_second+', '+me.tagc.style_input_group_four_in_row_third+', '+me.tagc.style_input_group_four_in_row_fourth).find('input').prop('disabled',disVal);
                } else if($dis.hasClass(me.tag.style_input_group_four_in_row_checkbox_first_second)){
                    if(disVal){ $parent.addClass('first-second'); }
                    else{       $parent.removeClass('first-second'); }
                    $parent.find(me.tagc.style_input_group_four_in_row_second+' input').prop('disabled',disVal);
                }else {
                    if(disVal){ $parent.addClass('third-fourth'); }
                    else{       $parent.removeClass('third-fourth'); }
                    $parent.find(me.tagc.style_input_group_four_in_row_fourth+' input').prop('disabled',disVal);
                }
                //always allow first input
                //console.log("change1=", $dis, "disVal=", disVal, "parent=", $parent);
                $parent.find(me.tagc.style_input_group_four_in_row_first).find('input').prop('disabled',false);
            });
            me.$wrapper.on('change', me.tagc.style_input_group_four_in_row+' .pb-style-input-wrapper input', function() {
                var $dis = $(this),
                    disVal = $dis.val(),
                    $parent = $dis.closest(me.tagc.style_input_group_four_in_row);
                if($parent.find(me.tagc.style_input_group_four_in_row_checkbox_all).is(':checked')){
                    var changed = $parent.find(me.tagc.style_input_group_four_in_row_first).find('input').attr("data-changed");
                    $parent.find(me.tagc.style_input_group_four_in_row_second+', '+me.tagc.style_input_group_four_in_row_third+', '+me.tagc.style_input_group_four_in_row_fourth).find('input').each(function(i, e) {
                        $(e).val(disVal);
                        $(e).attr("data-changed", changed);
                    });
                }else {
                    if ($dis.closest(me.tagc.style_input_group_four_in_row_first).length > 0) {
                        if($parent.find(me.tagc.style_input_group_four_in_row_checkbox_first_second).is(':checked')) {
                            $parent.find(me.tagc.style_input_group_four_in_row_second+' input').val(disVal);
                            //set data-changed attribute same as first input
                            $parent.find(me.tagc.style_input_group_four_in_row_second+' input').attr("data-changed", $parent.find(me.tagc.style_input_group_four_in_row_first+' input').attr("data-changed"));
                        }
                    }
                    if ($dis.closest(me.tagc.style_input_group_four_in_row_third).length > 0) {
                        if($parent.find(me.tagc.style_input_group_four_in_row_checkbox_third_fourth).is(':checked')) {
                            $parent.find(me.tagc.style_input_group_four_in_row_fourth+' input').val(disVal);
                            //set data-changed attribute same as third input
                            $parent.find(me.tagc.style_input_group_four_in_row_fourth+' input').attr("data-changed", $parent.find(me.tagc.style_input_group_four_in_row_third+' input').attr("data-changed"));
                        }
                    }
                }
                //always allow first input
                //console.log("change2=", $dis, "disVal=", disVal, "parent=", $parent);
                $parent.find(me.tagc.style_input_group_four_in_row_first).find('input').prop('disabled',false);
            });
        },

        make_modal_draggable: function() {
            var me = this;
            me.$wrapper.find(me.tagc.modal).draggable({
                handle: '.'+me.options.prefix+'-modal__header-row',
                drag: function(event, ui) { me.keep_modal_in_viewport(ui.position); }
            });
            me.modal_resize_handler = function() {
                if (me.$wrapper.hasClass(me.state.is_modal_open)) me.keep_modal_in_viewport();
            };
            $(window).on('resize', me.modal_resize_handler);
        },

        /** Keeps the complete style panel reachable without scrolling the document. */
        keep_modal_in_viewport: function(position) {
            var modal = this.$wrapper.find(this.tagc.modal), rect = modal[0].getBoundingClientRect();
            var target = position || { left: rect.left, top: rect.top }, margin = 8;
            target.left = Math.max(margin, Math.min(target.left, window.innerWidth-rect.width-margin));
            target.top = Math.max(margin, Math.min(target.top, window.innerHeight-rect.height-margin));
            if (!position) modal.css(target);
        },

        build_input_group: function(buttons, id) {

            var content = '<div class="'+this.tag.style_input_group+'" data-input-group-id="'+id+'">';
            content += '<div class="'+this.tag.style_input_group_content+'">'+buttons+'</div>';
            content += '</div>';

            return content;

        },

        build_input_number: function (prop,label,options) {
            var klass = (options!=undefined && 'class' in options)? options.class:'';
            var disabled = "";
            if (typeof options != "undefined" && true===options.disabled) disabled = ' disabled="disabled"';
            var id = this.options.prefix+'-style-field-'+prop;
            return '<div class="'+this.tag.style_input_wrapper+' '+klass+'"><label class="'+this.tag.style_label+'" for="'+id+'">'+label+'</label><input type="number"'+disabled+' id="'+id+'" class="'+this.tag.style_input+' ui-spinner-input" name="'+prop+'" value="0" /></div>';
        },

        build_four_inputs_in_row: function(label,sets){
            var me = this,
                ret = '',
                index=0;

            ret += '<div class="'+me.tag.style_input_group_headline+'">'+label+'</div>';
            ret += '<div class="'+me.tag.style_input_group_four_in_row+' all">';
            ret +='<div class="'+me.tag.style_input_group_four_in_row_tools+'">';
            ret +='<input type="checkbox" class="'+me.tag.style_input_group_four_in_row_checkbox+' '+me.tag.style_input_group_four_in_row_checkbox_all+'" name="connection-all" aria-label="<iwcm:text key="pagebuilder.modal.link.all"/>" title="<iwcm:text key="pagebuilder.modal.link.all"/>" checked="true" />';
            ret +='<input type="checkbox" class="'+me.tag.style_input_group_four_in_row_checkbox+' '+me.tag.style_input_group_four_in_row_checkbox_first_second+'" name="connection-first-second" aria-label="<iwcm:text key="pagebuilder.modal.link.first_second"/>" title="<iwcm:text key="pagebuilder.modal.link.first_second"/>" checked="true" disabled="true"/>';
            ret +='<input type="checkbox" class="'+me.tag.style_input_group_four_in_row_checkbox+' '+me.tag.style_input_group_four_in_row_checkbox_third_fourth+'" name="connection-third-fourth" aria-label="<iwcm:text key="pagebuilder.modal.link.third_fourth"/>" title="<iwcm:text key="pagebuilder.modal.link.third_fourth"/>" checked="true" disabled="true"/>';
            ret += '</div>';
            $.each(sets,function(i,v){
                var disabled = true;
                //first one is always enabled
                if (i==0) disabled = false;
                ret += me.build_input_number(v.prop, v.label,{disabled:disabled,class:[me.tag.style_input_group_four_in_row_first,me.tag.style_input_group_four_in_row_second,me.tag.style_input_group_four_in_row_third,me.tag.style_input_group_four_in_row_fourth][index++]});
            });
            ret += '</div>';
            return ret;
        },

        build_input: function (prop,label) {
            var id = this.options.prefix+'-style-field-'+prop;
            return '<div class="'+this.tag.style_input_wrapper+'"><label class="'+this.tag.style_label+'" for="'+id+'">'+label+'</label><input type="text" id="'+id+'" class="'+this.tag.style_input+'" name="'+prop+'" value="" /></div>';
        },

        build_input_elfinder: function(prop, label) {
            var id = this.options.prefix+'-style-field-'+prop;
            return '<div class="'+this.tag.style_input_wrapper+'"><label class="'+this.tag.style_label+'" for="'+id+'">'+label+'</label>'+
                '<div class="input-group"><input type="text" id="'+id+'" class="'+this.tag.style_input+'" name="'+prop+'" value="">'+
                '<button type="button" class="'+this.options.prefix+'-input-group-addon" data-image-property="'+prop+'" aria-label="<iwcm:text key="pagebuilder.modal.image.choose"/>"><i class="ti ti-photo" aria-hidden="true"></i></button></div></div>';
        },

        build_checkbox: function(prop, label) {
            var id = this.options.prefix+'-style-field-'+prop;
            var icons = { 'visibility-sm': 'device-mobile', 'visibility-md': 'device-tablet', 'visibility-xl': 'device-desktop' };
            var icon = icons[prop] ? '<i class="ti ti-'+icons[prop]+'" aria-hidden="true"></i>' : '';
            return '<div class="'+this.tag.style_input_wrapper+'"><label class="'+this.tag.style_label+'" for="'+id+'">'+icon+'<span>'+label+'</span></label><input type="checkbox" id="'+id+'" class="'+this.tag.style_input+'" name="'+prop+'" value="true"></div>';
        },

        build_style_connections: function () {
            return '<div class="'+this.tag.style_input_wrapper+'"><div class="'+this.tag.style_label+'"><iwcm:text key="pagebuilder.modal.connected_elements"/></div><div class="style-connections-list"><iwcm:text key="pagebuilder.modal.connected_elements.empty"/></div></div>';
        },

        build_input_hidden: function (prop) {
            return '<input type="hidden" class="'+this.tag.style_input+'" name="'+prop+'" value="" />';
        },

        build_radio: function (values,prop,label) {
            var me = this,
                id,
                labelId = me.options.prefix+'-style-label-'+prop,
                html = '<div class="'+me.tag.style_input_wrapper+'"><div class="'+me.tag.style_label+'" id="'+labelId+'">'+label+'</div><div class="radio-group" role="group" aria-labelledby="'+labelId+'">';

            $.each(values, function( key, value ) {
                id = me.options.prefix+'-style-field-'+prop+'-'+key;
                html += '<input type="radio" class="'+me.tag.style_input+'" name="'+prop+'" value="'+key+'" id="'+id+'"><label for="'+id+'">'+value+'</label>';
            });

            html += '</div></div>';

            return html;
        },

        /**
         * Returns default tab menu configuration for the style modal.
         * Can be customized by defining window.pbBuildTabMenu = function(me, config) { return config; }
         * @returns {Object} Tab menu configuration
         */
        getTabMenuConfig: function() {
            return {
                tabs: [
                    {
                        id: "01",
                        name: '<iwcm:text key="pagebuilder.modal.settings.base"/>',
                        visible: true,
                        items: [
                            { id: "01", name: '<iwcm:text key="pagebuilder.modal.tab.background"/>', visible: true },
                            { id: "02", name: '<iwcm:text key="pagebuilder.modal.tab.text-align"/>', visible: true },
                            { id: "03", name: '<iwcm:text key="pagebuilder.modal.tab.margin_padding"/>', visible: true },
                            { id: "04", name: '<iwcm:text key="pagebuilder.modal.tab.border-radius"/>', visible: true },
                            { id: "05", name: '<iwcm:text key="pagebuilder.modal.tab.border"/>', visible: true },
                            { id: "06", name: '<iwcm:text key="pagebuilder.modal.tab.box-shadow"/>', visible: true },
                        ]
                    },
                    {
                        id: "02",
                        name: '<iwcm:text key="pagebuilder.modal.settings.advanced"/>',
                        visible: true,
                        items: [
                            { id: "07", name: '<iwcm:text key="pagebuilder.modal.tab.size"/>', visible: true },
                            { id: "08", name: '<iwcm:text key="pagebuilder.modal.tab.visibility"/>', visible: true },
                            { id: "09", name: '<iwcm:text key="pagebuilder.modal.tab.animations"/>', visible: true },
                            { id: "10", name: '<iwcm:text key="pagebuilder.modal.tab.id_class"/>', visible: true },
                            { id: "11", name: '<iwcm:text key="pagebuilder.modal.tab.connections"/>', visible: true },
                            { id: "12", name: '<iwcm:text key="pagebuilder.modal.tab.z-index"/>', visible: true }
                        ]
                    }
                ]
            };
        },

        /** Renders legacy tab configuration as independent accordions without discarding hidden style fields. */
        build_style_accordion: function(content) {
            var me = this, prefix = me.options.prefix, config = me.getTabMenuConfig();
            var baseline = config.tabs.flatMap(function(tab) { return tab.items.map(function(item) { return String(item.id); }); });
            if (typeof window.pbBuildTabMenu === 'function') config = window.pbBuildTabMenu(me, config);
            var source = $('<div>').append(content), output = $('<div>');
            var groups = source.children(me.tagc.style_input_group).filter(function() {
                return $(this).text().trim() || $(this).find('input, select, textarea, button').length;
            });
            var items = config.tabs.filter(function(tab) { return tab.visible !== false; }).flatMap(function(tab) {
                return tab.items.filter(function(item) {
                    return item.visible !== false && groups.filter(function() { return $(this).attr('data-input-group-id') === String(item.id); }).length;
                });
            });
            var ids = items.map(function(item) { return String(item.id); });
            var originalOrder = baseline.filter(function(id) { return ids.includes(id); });
            var returnedOrder = ids.filter(function(id) { return baseline.includes(id); });
            if (originalOrder.join(',') === returnedOrder.join(',')) {
                var order = ['10', '01', '08', '03', '02', '07', '05', '04', '06', '11', '12'];
                items.sort(function(a, b) {
                    var first = order.indexOf(String(a.id)), second = order.indexOf(String(b.id));
                    return (first < 0 ? order.length : first)-(second < 0 ? order.length : second);
                });
            }
            items.forEach(function(item, index) {
                var panelId = prefix+'-style-panel-'+index, headingId = prefix+'-style-heading-'+index;
                var accordion = $('<div>', { 'class': prefix+'-style-accordion', 'data-input-group-id': item.id }).appendTo(output);
                var button = $('<button>', { type: 'button', 'class': prefix+'-style-accordion__toggle', id: headingId, 'aria-expanded': 'false', 'aria-controls': panelId }).appendTo(accordion);
                $('<i>', { 'class': 'ti ti-chevron-down', 'aria-hidden': 'true' }).appendTo(button);
                $('<span>').text(item.name).appendTo(button);
                var body = $('<div>', { 'class': prefix+'-style-accordion__content', id: panelId, hidden: true, 'aria-labelledby': headingId }).appendTo(accordion);
                groups.filter(function() { return $(this).attr('data-input-group-id') === String(item.id); }).appendTo(body);
            });
            $('<div>', { 'class': prefix+'-style-hidden-groups', hidden: true }).append(source.children()).appendTo(output);
            return output.html();
        },

        set_box_shadow: function(prop) {
            var me = this;
            $(me.getModalFormPrefix() + '[name="'+prop+'-color"], '+me.getModalFormPrefix()+'[name="'+prop+'-horizontal"], '+me.getModalFormPrefix()+'[name="'+prop+'-vertical"], '+me.getModalFormPrefix()+'[name="'+prop+'-blur"], '+me.getModalFormPrefix()+'[name="'+prop+'-spread"]').on('change', function () {

                var color = $(me.getModalFormPrefix() + '[name="'+prop+'-color"]').val(),
                    x = $(me.getModalFormPrefix() + '[name="'+prop+'-horizontal"]').val(),
                    y = $(me.getModalFormPrefix() + '[name="'+prop+'-vertical"]').val(),
                    blur = $(me.getModalFormPrefix() + '[name="'+prop+'-blur"]').val(),
                    spread = $(me.getModalFormPrefix() + '[name="'+prop+'-spread"]').val(),
                    new_val = color + ' '+ x + 'px ' + y + 'px ' + blur + 'px ' + spread + 'px';

                $(me.getModalFormPrefix() + '[name="'+prop+'"]').val(new_val);
            });
        },

        set_spinner: function (prop,min_val,max_val) {

            $(this.getModalFormPrefix() + '[name="'+prop+'"]')
                .attr('min', min_val)
                .attr('max', max_val);

            $(this.getModalFormPrefix() + '[name="'+prop+'"]').on('keydown', function () {
                var input = $(this);

                setTimeout(function(){

                    var val = input.val();

                    if(val < min_val){
                        val = min_val;
                    } else if(val > max_val){
                        val = max_val;
                    } else if (val === '' || val === ' ' ) {
                        val = 0;
                    } else {
                        val = parseInt(val, 10);
                    }

                    input.val(val).change();

                },100);
            });

        },

        set_minicolors: function (element) {

            var input = $(this.getModalFormPrefix() + '[name="'+element+'"]');

            if (!input.val()) {
                input.val('rgba(0,0,0,1)');
            }

            input.minicolors({
                inline:true,
                opacity: true,
                format:'rgb',
                defaultValue: 'rgba(0,0,0,1)', // Set default opacity to 1
                swatches: this.options.color_swatches,
            });

            if (this.options.color_picker === false) {
                input.parent().addClass("no-color-picker");
            }
            var swatches = input.parent().find('.minicolors-swatches li');
            swatches.each(function() {
                var swatch = $(this), name = swatch.attr('title') || swatch.data('swatch-color');
                swatch.attr({ role: 'button', tabindex: '0', 'aria-label': "<iwcm:text key='pagebuilder.modal.color'/> "+name });
            }).on('keydown', function(e) {
                if (e.key === 'Enter' || e.key === ' ') {
                    e.preventDefault();
                    $(this).trigger('click');
                }
            });
            function updateSwatches() {
                swatches.each(function() { $(this).attr('aria-pressed', String($(this).hasClass('selected'))); });
            }
            input.on('change', updateSwatches);
            updateSwatches();

            //initial value
            input.attr("data-changed", "false");
        },

        /*==================================================================
        /*====================|> OPEN MODAL
        /*=================================================================*/

        open_modal: function(el) {
            var me = this, grid_element = me.get_parent_grid_element(el);
            var active = document.activeElement;
            me.modal_return_focus = $(active).closest('.'+me.options.prefix+'-workbench').length ? active : $(el)[0];
            me.user_style.current_element = $(grid_element);
            me.user_style.current_element.addClass(me.state.is_styling);
            me.set_modal_title();
            me.set_modal_actual_style(true);
            me.set_style_connections();
            me.set_modal_zindex(el);
            me.set_toolbar_invisible();
            me.$wrapper.addClass(me.state.is_modal_open);
            me.keep_modal_in_viewport();
            me.set_modal_default_state();
        },

        set_modal_title: function() {
            var me = this, type = 'element';
            ['section', 'container', 'column'].forEach(function(candidate) {
                if (me.user_style.current_element.hasClass(me.tag[candidate])) type = candidate;
            });
            if (type !== 'element') me.$wrapper.addClass(me.state['is_styling_'+type]);
            var titles = {
                section: "<iwcm:text key='pagebuilder.modal.style.section'/>",
                container: "<iwcm:text key='pagebuilder.modal.style.container'/>",
                column: "<iwcm:text key='pagebuilder.modal.style.column'/>",
                element: "<iwcm:text key='pagebuilder.modal.style.element'/>"
            };
            var modal = me.$wrapper.find(me.tagc.modal);
            modal.find('.header-title').text(titles[type]);
            var context = me.ui ? me.workbench_name(me.user_style.current_element[0]) : me.user_style.current_element.attr('title') || '';
            modal.find('.'+me.options.prefix+'-modal__context').text(context).prop('hidden', !context);
        },

        set_modal_default_state: function() {
            var modal = this.$wrapper.find(this.tagc.modal), prefix = this.options.prefix;
            var accordions = modal.find('.'+prefix+'-style-accordion');
            accordions.children('button').attr('aria-expanded', 'false');
            accordions.children('.'+prefix+'-style-accordion__content').prop('hidden', true);
            var first = accordions.filter('[data-input-group-id="10"]').first();
            if (!first.length) first = accordions.first();
            first.children('button').attr('aria-expanded', 'true');
            first.children('.'+prefix+'-style-accordion__content').prop('hidden', false);
            var scroller = modal.find(this.tagc.modal_content)[0];
            scroller.scrollTop = 0;
            var input = first.find('[name="selector-id"]:enabled').first();
            if (!input.length) input = first.find('input:not([type="hidden"]):enabled:visible, button:enabled:visible, select:enabled:visible, textarea:enabled:visible').first();
            if (!input.length) input = first.children('button');
            if (!input.length) input = modal.find(this.tagc.modal_header_button_close);
            if (first.length) scroller.scrollTop += first[0].getBoundingClientRect().top-scroller.getBoundingClientRect().top;
            input[0].focus({ preventScroll: true });
        },

        restore_modal_focus: function() {
            var target = this.modal_return_focus;
            this.modal_return_focus = null;
            if (this.ui && (!target || !target.isConnected || !$(target).is(':visible') || $(target).closest('.'+this.options.prefix+'-workbench').length)) {
                this.restore_workbench_focus();
            } else if (target && target.isConnected) {
                if (!$(target).is(':visible')) this.set_toolbar_visible(target);
                target.focus({ preventScroll: true });
            }
        },

        set_modal_zindex: function(el){
            var me = this,
                ret = "",
                $gridEl = $(el).parents(this.tagc._grid_element),
                parents = $gridEl.parentsUntil(me.$wrapper).get().reverse();

            $(parents).each(function(i,p){
                var zindex = $(p).css("z-index");
                if(zindex!=""){
                    ret += p.nodeName.toLowerCase()+
                        "."+
                        p.className.replace(/ /g, ".")+
                        ':'+zindex+'<br>';
                }
            });

            $(me.tagc.modal_zindex).html(ret);
        },

        set_current_element_style_id: function () {
            var me = this;
            if(typeof me.get_current_element_style_id() === 'undefined') {
                me.user_style.current_element.attr(me.user_style.attr_name, me.user_style.unique_selector());
            }
        },
        clear_current_element_style_id: function () {
            var me = this;
            me.user_style.current_element.removeAttr(me.user_style.attr_name);
        },

        /*==================================================================
        /*====================|> CLOSE MODAL
        /*=================================================================*/

        close_modal: function () {
            this.clear_after_close_modal();
            this.set_old_style();
            this.restore_modal_focus();
        },

        /*==================================================================
        /*====================|> SAVE MODAL
        /*=================================================================*/

        save_modal: function () {
            this.clear_after_close_modal();
            this.restore_modal_focus();
        },

        /*==================================================================
        /*====================|> CLEAR AFTER CLOSE MODAL
        /*=================================================================*/

        clear_after_close_modal: function () {
            $(this.$wrapper)
                .removeClass(this.state.is_modal_open)
                .removeClass(this.state.is_styling_column)
                .removeClass(this.state.is_styling_container)
                .removeClass(this.state.is_styling_section);

            $(this.tagc._grid_element).removeClass(this.state.is_styling)
                .removeClass(this.state.has_same_style);

            var style_id = this.get_current_element_style_id();

            if( $('['+this.user_style.attr_name+'="'+style_id+'"]').length < 2 ) {
                $(this.user_style.current_element).removeClass(this.state.is_style_connected);
            } else {
                $(this.user_style.current_element).addClass(this.state.is_style_connected);
            }
        },

        /*==================================================================
        /*====================|> RESET MODAL
        /*=================================================================*/

        reset_modal: function () {
            var me = this;

            if(typeof me.get_current_element_style_id() !== 'undefined') {
                var style_id = me.get_current_element_style_id();
                $('style[style-id="'+style_id+'"]').unbind().off().remove();

                //remove styleid attribute
                me.user_style.current_element.removeAttr(me.user_style.attr_name);
            }
            me.clear_after_close_modal();
        },

        /*==================================================================
        /*====================|> GET GRID ELEMENT STYLE
        /*=================================================================*/

        get_grid_element_style: function (set_old) {

            var style = $(this.user_style.current_element).css(this.user_style.properties);

            if(this.user_style.current_element.hasClass(this.tags.column)) {
                style = $(this.user_style.current_element).children(this.tagc.column_content).css(this.user_style.properties);
            }

            if(set_old) {
                var style_id = this.get_current_element_style_id();
                this.user_style.current_element_old_style = "";
                var styleElement = $('style[style-id="'+style_id+'"]');
                if(styleElement.length > 0) {
                    this.user_style.current_element_old_style = styleElement.html();
                }
            }

            $.each(this.user_style.px_properties, function( index, value ) {
                if (typeof style[value] === 'undefined' || style[value] === null) return;
                style[value] = style[value].replace('px','');
            });

            if(style['box-shadow'] === 'none') {

                style['box-shadow-color'] = 'rgba(0,0,0,0.5)';
                style['box-shadow-horizontal'] = 0;
                style['box-shadow-vertical'] = 0;
                style['box-shadow-blur'] = 0;
                style['box-shadow-spread'] = 0;

            } else {

                var box_shadow;

                if(style['box-shadow'].indexOf('rgba') > -1) {
                    box_shadow = style['box-shadow'].match(/(-?\d+px)|(rgba\(.+\))/g);
                } else {
                    box_shadow = style['box-shadow'].match(/(-?\d+px)|(rgb\(.+\))/g);
                }

                style['box-shadow-color'] = box_shadow[0];
                style['box-shadow-horizontal'] = box_shadow[1].replace('px','');
                style['box-shadow-vertical'] = box_shadow[2].replace('px','');
                style['box-shadow-blur'] = box_shadow[3].replace('px','');
                style['box-shadow-spread'] = box_shadow[4].replace('px','');
            }

            style['selector-class'] = '';
            var selector_class = $(this.user_style.current_element).attr('data-' + this.options.prefix + '-selector-class');

            if( typeof selector_class !== 'undefined' || selector_class !== '') {
                style['selector-class'] = selector_class;
            }

            style['selector-id'] = '';
            var selector_id = $(this.user_style.current_element).attr('data-' + this.options.prefix + '-selector-id');
            if( typeof selector_id == 'undefined') selector_id = $(this.user_style.current_element).attr('id');

            if( typeof selector_id !== 'undefined' || selector_id !== '') {
                style['selector-id'] = selector_id;
            }

            style['visibility-xs']  = !$(this.user_style.current_element).hasClass('d-none');
            style['visibility-sm']  = !$(this.user_style.current_element).hasClass('d-sm-none');
            style['visibility-md']  = !$(this.user_style.current_element).hasClass('d-md-none');
            style['visibility-lg']  = !$(this.user_style.current_element).hasClass('d-lg-none');
            style['visibility-xl']  = !$(this.user_style.current_element).hasClass('d-xl-none');

            style['attr-title']  = $(this.user_style.current_element).attr("title");

            //console.log("get_grid_element_style, style=", style, " set_old=", set_old);

            return style;
        },

        get_new_style: function () {
            var me = this,
                new_style = {};

            var visibilityCounterTrue = 0;
            $.each(me.user_style.properties, function( index, propertie ) {

                //console.log("get_new_style, processing propertie=", propertie);

                //skip non changed elements
                let el = $(me.getModalFormPrefix() + '[name="'+propertie+'"]');
                if (el.first().attr("type") === "radio") {
                    el = $(me.getModalFormPrefix() + '[name="'+propertie+'"]:checked');
                }

                if (el.attr("data-changed")!=="true") {
                    //console.log("get_new_style, propertie=", propertie, " skipped, not changed, value=", el.val(), " el=", el);
                    return;
                }

                if (propertie.indexOf('visibility-') === 0) {
                    new_style[propertie] = $(me.getModalFormPrefix() + '[name="'+propertie+'"]').is(":checked");
                    if (new_style[propertie] == true) visibilityCounterTrue++;
                }
                else if(propertie === 'border-style' || propertie === 'text-align') {
                    new_style[propertie] = $(me.getModalFormPrefix() + '[name="'+propertie+'"]:checked').val();
                } else if (propertie === 'background-image') {
                    let bgimage = $(me.getModalFormPrefix() + '[name="'+propertie+'"]').val();
                    if (""==bgimage) bgimage = "none";
                    else if (bgimage.indexOf("url(")==-1) bgimage = "url("+bgimage+")";

                    new_style[propertie] = bgimage;
                } else {
                    new_style[propertie] = $(me.getModalFormPrefix() + '[name="'+propertie+'"]').val();
                }

            });

            $.each(this.user_style.px_properties, function( index, propertie ) {
                if (typeof new_style[propertie] === 'undefined') return;
                new_style[propertie] += 'px';
            });

            //cleanup
            var new_style_clean = {};
            $.each(new_style, function( name, value ) {
                //console.log("Iterating, name=", name, " value=", value);
                //odstran vsetky visibility, nema zmysel ich davat ak su zvolene vsetky
                if (visibilityCounterTrue == 5 && name.indexOf("visibility-")==0) {
                    return;
                }

                new_style_clean[name] = value;
            });

            return new_style_clean;
        },

        set_new_style: function () {
            if($(this.$wrapper).hasClass(this.state.is_modal_open)) {
                this.create_style_element(this.get_new_style());
                WJ.fireEvent("WJ.PageBuilder.styleChange");
            }
        },

        set_old_style: function () {
            if (""==this.user_style.current_element_old_style) {
                this.reset_modal();
                return;
            }

            var style_id = this.get_current_element_style_id();
            var styleElement = $('style[style-id="'+style_id+'"]');
            if(styleElement.length > 0) {
                styleElement.html(this.user_style.current_element_old_style);
            }
        },

        create_style_element: function (styles) {

            var me = this,
                column_content = '';

            me.set_current_element_style_id();

            if(me.user_style.current_element.hasClass(me.tags.column)) {
                column_content = '> '+me.grid.column_content;
            }

            var style_id = me.get_current_element_style_id(),
                style = "";

            //console.log("Creating style, id=", style_id, " styles=", styles);

            $.each(styles, function( prop, value ) {

                //console.log("Processing propertie=", prop, " value=", value);
                if (typeof value == "undefined") return;

                if(prop.indexOf('attr-')==0) {
                    //jedna sa o standardny HTML atribut
                    me.user_style.current_element.attr(prop.substring("5"), value);
                }
                else if(prop === 'selector-class') {
                    if(me.user_style.current_element.attr('data-' + me.options.prefix + '-' + prop) !== value) {
                        me.user_style.current_element.removeClass(me.user_style.current_element.attr('data-' + me.options.prefix + '-' + prop));
                        me.user_style.current_element.attr('data-' + me.options.prefix + '-' + prop, value);
                        me.user_style.current_element.addClass(value);
                    }
                } else if(prop === 'selector-id') {
                    if(me.user_style.current_element.attr('data-' + me.options.prefix + '-' + prop) !== value) {
                        me.user_style.current_element.attr('data-' + me.options.prefix + '-' + prop, value);
                        me.user_style.current_element.attr('id', value);
                    }
                } else if (prop === 'visibility-xs') {
                    /*if(value === true) {
                        me.user_style.current_element.removeClass('d-none');
                        me.user_style.current_element.addClass('d-block');
                    } else {
                        me.user_style.current_element.removeClass('d-block');
                        me.user_style.current_element.addClass('d-none');
                    }*/
                    me.user_style.current_element.removeClass('d-block');
                } else if (prop === 'visibility-sm') {
                    if(value === true) {
                        me.user_style.current_element.removeClass('d-sm-none');
                        me.user_style.current_element.addClass('d-sm-block');
                    } else {
                        me.user_style.current_element.removeClass('d-sm-block');
                        me.user_style.current_element.addClass('d-sm-none');
                    }
                } else if (prop === 'visibility-md') {
                    if(value === true) {
                        me.user_style.current_element.removeClass('d-md-none');
                        me.user_style.current_element.addClass('d-md-block');
                    } else {
                        me.user_style.current_element.removeClass('d-md-block');
                        me.user_style.current_element.addClass('d-md-none');
                    }
                } else if (prop === 'visibility-lg') {
                    /*if(value === true) {
                        me.user_style.current_element.removeClass('d-lg-none');
                        me.user_style.current_element.addClass('d-lg-block');
                    } else {
                        me.user_style.current_element.removeClass('d-lg-block');
                        me.user_style.current_element.addClass('d-lg-none');
                    }*/
                    me.user_style.current_element.removeClass('d-lg-none');
                } else if (prop === 'visibility-xl') {
                    if(value === true) {
                        me.user_style.current_element.removeClass('d-xl-none');
                        me.user_style.current_element.addClass('d-xl-block');
                    } else {
                        me.user_style.current_element.removeClass('d-xl-block');
                        me.user_style.current_element.addClass('d-xl-none');
                    }
                } else if (prop === 'background-image') {
                    //overwrite background-image because it's probably inline
                    me.user_style.current_element.css('background-image', value);
                } else {
                    style += prop+':'+value+';';
                }

            });
            if (style != "") {
                //replace default values
                style = style.replace("box-shadow:rgba(0, 0, 0, 0.5) 0px 0px 0px 0px;", "");
            }

            if (style != "") {
                //wrap style into proper selector
                style = 'html > body ['+me.user_style.attr_name+'="'+style_id+'"] '+column_content+'{' + style + "}";
            }

            //console.log("Applying style=", style, "id=", style_id, "element=", $('style[style-id="'+style_id+'"]'));

            var styleElement = $('style[style-id="'+style_id+'"]');
            if (style==="") {
                me.clear_current_element_style_id();
                if(styleElement.length > 0) {
                    styleElement.unbind().off().remove();
                }
            } else {
                if(styleElement.length < 1) {
                    $('<style style-id="'+style_id+'">')
                        .html(style)
                        .appendTo(me.$wrapper);
                } else {
                    styleElement.html(style);
                }
            }
        },

        /**
         * Sets the actual style values into the modal inputs
         * @param set_old {boolean} - whether to set also the old style for rollback
         */
        set_modal_actual_style: function (set_old) {

            var me = this,
                actual_style = me.get_grid_element_style(set_old);

            var styleHtml = "";
            var style_id = me.user_style.current_element.attr(me.user_style.attr_name);
            var style_element = $('style[style-id="'+style_id+'"]');
            if (style_element.length>0) {
                styleHtml = style_element.html();
            }
            //console.log("set_modal_actual_style, styleHtml=", styleHtml);

            $.each( actual_style, function( prop, value ) {
                var input = $(me.getModalFormPrefix() + '[name="'+prop+'"]');
                //reset changed data value
                input.attr("data-changed", "false");
            });

            $.each( actual_style, function( prop, value ) {

                var input = $(me.getModalFormPrefix() + '[name="'+prop+'"]');

                if(prop === 'background-color' || prop === 'border-color' || prop === 'box-shadow-color') {

                    if (styleHtml.indexOf(prop+":")==-1 && "rgba(0, 0, 0, 0)"==value) {
                        //default transparent, change opacity to 1 for easier color change
                        value = "rgba(0,0,0,1)";
                    }
                    input.minicolors('value', value);
                    input.attr("data-changed", "false");

                } else if (prop === 'border-style' || prop === 'text-align') {

                    $(me.getModalFormPrefix() + '[name="'+prop+'"][value="'+value+'"]').prop('checked',true);

                } else if (prop === 'visibility-xs' || prop === 'visibility-sm' || prop === 'visibility-md' || prop === 'visibility-lg' || prop === 'visibility-xl') {

                    input.prop('checked',value);

                } else if(prop === 'background-image') {

                    //console.log("BG IMAGE value=", value);
                    if ("none"==value) value = "";
                    else if (value.indexOf("url")==0) {
                        //vyparsuj url("http://iwcm.interway.sk/images/bg.jpg")
                        var url = value.replace(/"/gi, '');
                        url = url.replace(/'/gi, '');
                        var start = url.indexOf("(");
                        var end = url.indexOf(")");
                        if (start > 0 && end > start) {
                            url = url.substring(start+1, end);
                        }
                        if (url.indexOf("http")==0) {
                            start = url.indexOf("/", 9);
                            if (start > 0) url = url.substring(start);
                        }
                        value = url;
                    }
                    try {
                        input.val(value);
                    } catch (e) {}

                } else {

                    try {
                        input.val(value);
                    } catch (e) {}

                }

                //only set changed if value is defined in custom style element
                if (styleHtml.indexOf(prop+":")>=0) {
                    //console.log("changed propertie=", prop, "input=", input);
                    //trigger change to set changed attribute also for 4inputs
                    input.attr("data-changed", "true");
                    input.trigger("change");
                }

            });
        },

        get_current_element_style_id: function () {

            return this.user_style.current_element.attr(this.user_style.attr_name);
        },

        set_style_connections: function () {
            var me = this,
                style_id = me.get_current_element_style_id(),
                link,
                counter = 1;

            $('.style-connections-list').html('');

            if(typeof style_id === 'undefined') {
                $('.style-connections-list').html('<iwcm:text key="pagebuilder.connections.none"/>');
                return;
            }

            $.each($('['+me.user_style.attr_name+'="'+style_id+'"]'), function(index,el) {

                if($(el).hasClass(me.state.is_styling)) {
                    return;
                }

                link = $('<button type="button" class="'+me.tag.connection_reference+'">');
                link.data('connection-reference', $(el));
                link.html(counter+'. prepojenie');

                $('.style-connections-list').append(link);

                $(el).addClass(me.state.has_same_style);
                $(el).addClass(me.state.is_style_connected);

                ++counter;
            });

            if($('.style-connections-list').children(me.tagc.connection_reference).length < 1) {
                $('.style-connections-list').html('<iwcm:text key="pagebuilder.connections.none"/>');
            }

        },

        set_same_style_id: function (el) {

            var me = this,
                parent = me.get_parent_grid_element(el),
                clicked_style_id = $(parent).attr(me.user_style.attr_name),
                new_style_id = me.user_style.unique_selector();

            if($(parent).hasClass(me.state.has_same_style)) {

                $(parent).removeClass(me.state.has_same_style);
                $(parent).removeClass(me.state.is_style_connected);
                $(parent).attr(me.user_style.attr_name,new_style_id);

                if($('style[style-id="'+clicked_style_id+'"]').length > 0) {

                    var style_element = $('style[style-id="'+clicked_style_id+'"]').clone(),
                        new_html = $(style_element).html().replace(clicked_style_id,new_style_id);

                    $(style_element).html(new_html);
                    $(style_element).attr('style-id',new_style_id);
                    $(style_element).appendTo(this.$wrapper);
                }

            } else {

                $(parent).addClass(me.state.has_same_style);
                $(parent).addClass(me.state.is_style_connected);

                me.set_current_element_style_id();
                var style_id = me.get_current_element_style_id();

                $(me.user_style.current_element).removeClass(me.state.is_style_connected);
                $(parent).attr(me.user_style.attr_name,style_id);

                if($('style[style-id="'+clicked_style_id+'"]').length) {
                    $('style[style-id="'+clicked_style_id+'"]').unbind().off().remove();
                }

            }

            me.set_style_connections();

        },

        /*==================================================================
        /*====================|> BIND EVENTS
        /*=================================================================*/

        bind_events: function() {
            var me = this;

            // CKEditor handles mouseup on buttons before the delegated Page Builder click handlers run.
            // Stop only duplicable toolbar mouseups while keeping the following click event unchanged.
            me.duplicable_toolbar_mouseup_handler = function(e) {
                var $toolbar_button = $(e.target).closest(me.tagc._toolbar_button),
                    $toolbar = $toolbar_button.closest(me.tagc.toolbar);

                if ($toolbar_button.length > 0 && $toolbar.parent().hasClass(me.tag.duplicable)) {
                    e.stopPropagation();
                }
            };
            me.$wrapper[0].addEventListener('mouseup', me.duplicable_toolbar_mouseup_handler, true);

            me.$wrapper.on('click', me.tagc.toolbar, function(e) {
                if (e.target !== this) { return; }
                me.toggle_toolbar_visibility($(this));
            });

            me.$wrapper.on('click', me.tagc.toolbar_button_move, function() {
                me.duplicate = false;
                me.allow_move_grid_element($(this));
            });

            me.$wrapper.on('click', me.tagc.toolbar_button_add_to_favorites, function() {
                me.add_to_favorites($(this));
            });

            me.$wrapper.on('click', me.tagc.toolbar_button_duplicate, function() {
                me.duplicate = true;
                me.allow_move_grid_element($(this));
            });

            me.$wrapper.on('click', me.tagc.toolbar_button_remove, function() {
                me.remove_grid_element($(this));
            });

            me.$wrapper.on('click', me.tagc.toolbar_button_resize, function() {
                me.allow_resize_columns($(this));
            });

            me.$wrapper.on('click', me.tagc.toolbar_button_style, function() {
                me.open_modal($(this));
            });

            me.$wrapper.on('click', me.tagc.modal_footer_button_close, function() {
                me.close_modal($(this));
            });

            me.$wrapper.on('click', me.tagc.modal_footer_button_reset, function() {
                me.reset_modal($(this));
                me.restore_modal_focus();
            });

            me.$wrapper.on('click', me.tagc.modal_footer_button_save, function() {
                me.save_modal($(this));
            });

            me.$wrapper.on('change', me.tagc.style_input, function(e) {
                //set data attribute to detect changes
                $(e.target).attr("data-changed", "true");

                //if it's box-shadow mark also box-shadow hidden input
                if (e.target.getAttribute("name").startsWith("box-shadow")) {
                    $(me.getModalFormPrefix() + '[name="box-shadow"]').attr("data-changed", "true");
                }

                me.set_new_style();
            });

            me.$wrapper.on('click', me.tagc.connection_button, function() {
                me.set_same_style_id($(this));
            });

            me.$wrapper.on('click', me.tagc.notify_footer_button, function() {
                me.cancel_move_grid_element();
                me.cancel_resize_columns();
                me.hide_notify();
            });

            me.$wrapper.on('click', me.tagc._plus_button, function(e) {
                if($(me.$wrapper).hasClass(me.state.is_moving_child)) {
                    me.move_grid_element_here($(this));
                } else {
                    me.listen_for_shift_key(e);
                    me.add_new_grid_element($(this));
                }
            });

            me.$wrapper.on('mouseover', me.tagc.append, function() {
                var parent = me.get_parent_grid_element($(this));
                $(parent).addClass("som-hover-append");
            });

            me.$wrapper.on('mouseout', me.tagc.append, function() {
                var parent = me.get_parent_grid_element($(this));
                $(parent).removeClass("som-hover-append");
            });

            me.$wrapper.on('mouseover', me.tagc.prepend, function() {
                var parent = me.get_parent_grid_element($(this));
                $(parent).addClass("som-hover-prepend");
            });

            me.$wrapper.on('mouseout', me.tagc.prepend, function() {
                var parent = me.get_parent_grid_element($(this));
                $(parent).removeClass("som-hover-prepend");
            });

            me.$wrapper.on('click', me.tagc.empty_placeholder_button, function(e) {
                if($(me.$wrapper).hasClass(me.state.is_moving_child)) {
                    me.move_grid_element_here($(this));
                } else {
                    me.listen_for_shift_key(e);
                    me.add_new_grid_element($(this));
                }
            });

            me.$wrapper.on('click', me.tagc.size_changer_up, function(e) {
                me.listen_for_shift_key(e);
                me.change_column_size_up($(this));
            });

            me.$wrapper.on('click', me.tagc.size_changer_down, function(e) {
                me.listen_for_shift_key(e);
                me.change_column_size_down($(this));
            });

            $(document).keyup(function(e) {
                me.listen_for_esc_key(e);
                me.disable_after_esc_pressed();
            });
        },

        /*==================================================================
        /*====================|> UNBIND EVENTS
        /*=================================================================*/

        unbind_events: function() {

            var me = this;
            if (me.library_resize_handler) $(window).off('resize', me.library_resize_handler);
            if (me.modal_resize_handler) $(window).off('resize', me.modal_resize_handler);
            if (me.duplicable_toolbar_mouseup_handler) {
                me.$wrapper[0].removeEventListener('mouseup', me.duplicable_toolbar_mouseup_handler, true);
                me.duplicable_toolbar_mouseup_handler = null;
            }
            me.$wrapper.unbind().off('.'+me._name);
            $(me.tagc.size_changer_down).unbind().off();
            $(me.tagc.size_changer_up).unbind().off();
            $(me.tagc.empty_placeholder_button).unbind().off();
            $(me.tagc._plus_button).unbind().off();
            $(me.tagc.notify_footer_button).unbind().off();
            $(me.tagc.connection_button).unbind().off();
            $(me.tagc.style_input).unbind().off();
            $(me.tagc.modal_footer_button_save).unbind().off();
            $(me.tagc.modal_footer_button_reset).unbind().off();
            $(me.tagc.modal_footer_button_close).unbind().off();
            $(me.tagc.toolbar_button_style).unbind().off();
            $(me.tagc.toolbar_button_resize).unbind().off();
            $(me.tagc.toolbar_button_remove).unbind().off();
            $(me.tagc.toolbar_button_duplicate).unbind().off();
            $(me.tagc.toolbar_button_add_to_favorites).unbind().off();
            $(me.tagc.toolbar_button_move).unbind().off();
            $(me.tagc.toolbar).unbind().off();
        },

        /*==================================================================
        /*====================|> REMOVE ELEMENTS
        /*=================================================================*/

        remove_elements: function (clone) {

            var me = this,
                wrapper = me.tagc.wrapper;

            if (typeof clone !== 'undefined') {
                wrapper = clone;
            }

            var $wrapper = $(wrapper);

            $wrapper.find(me.tagc.toolbar).remove();
            $wrapper.find(me.tagc._plus_button).remove();
            $wrapper.find(me.tagc._highlighter).remove();
            $wrapper.find(me.tagc.dimmer).remove();
            $wrapper.find(me.tagc.empty_placeholder).remove();
            $wrapper.find(me.tagc.empty_placeholder_wrapper).remove();
            $wrapper.find(me.tagc.size_changer).remove();
            $wrapper.find(me.tagc.connection_button).remove();
            $wrapper.find(me.tagc.notify).remove();
            $wrapper.find(me.tagc.modal).remove();
            $wrapper.find(me.tagc.library).remove();
            $wrapper.find('.'+me.options.prefix+'-workbench, .'+me.options.prefix+'-outline-layer, .'+me.options.prefix+'-structure').remove();
            $wrapper.find('aside.'+me.options.prefix+'-insert-space').remove();

            if (typeof clone !== 'undefined') {
                return $wrapper;
            }

        },

        /*==================================================================
        /*====================|> REMOVE ATTRIBUTES
        /*=================================================================*/

        remove_attributes: function (clone) {

            var me = this,
                wrapper = me.tagc.wrapper;

            if (typeof clone !== 'undefined') {
                wrapper = clone;
            }

            $(wrapper).find(me.tagc.column).removeAttr(me.tag.column);

            $.each(me.column.valid_prefixes, function(index, class_name) {
                $(wrapper).find(me.tagc.column).removeAttr(me.column.attr_prefix+class_name);
                $(wrapper).find(me.grid.column).removeAttr(me.column.attr_prefix+class_name);
            });

            // <%--console.log("wrapper: ", wrapper, " editable_content: ", me.tag.editable_content, " me.tagc._grid_element: ", me.tagc._grid_element);--%>

            // <%--console.log("$(wrapper).find(me.tagc._grid_element): ", $(wrapper).find(me.tagc._grid_element));--%>

            $(wrapper).find(me.tagc._grid_element).children().removeClass(me.tag.column_content).removeClass(me.tag.editable_content);

            $(wrapper).find(me.tagc._grid_element).not('div').removeClass(me.tag.editable_section);
            $(wrapper).find(me.tagc._grid_element)
                .removeClass(function() { return this.tagName === 'DIV' && me.tag.section === me.tag.editable_section ? '' : me.tag.section; })
                .removeClass(me.tag.container)
                .removeClass(me.tag.row)
                .removeClass(me.tag.column)
                .removeClass(me.tag.duplicable)
                .removeClass(me.tag.editable_container)
                .removeClass(me.tag.editable_element)
                .removeClass(me.tag._grid_element)
                .removeClass(me.state.has_toolbar_active)
                .removeClass(me.state.has_child_toolbar_active)
                .removeClass(me.state.is_resize_columns)
                .removeClass(me.state.is_duplicable_target);

            $(wrapper).removeClass(me.tag.wrapper);
            $(wrapper).removeClass(me.options.prefix+'-has-workbench '+me.options.prefix+'-hide-guides '+me.options.prefix+'-is-inserting');

            if (typeof clone !== 'undefined') {
                return $(wrapper);
            }

        },

        /*==================================================================
        /*====================|> DEFAULT SETTINGS
        /*=================================================================*/

        get_defaults: function() {
            return {
                prefix: 'pb',
                max_col_size: 12,
                template_group_id: 0,
                grid: '',
                onNewElementAdded: function () {
                    //console.log('Novy element bol pridany');
                    WJ.fireEvent("WJ.PageBuilder.newElementAdded");
                },
                onElementDuplicated: function () {
                    //console.log('Element bol duplikovany');
                    WJ.fireEvent("WJ.PageBuilder.elementDuplicated");
                },
                onElementMoved: function () {
                    //console.log('Element bol presunuty');
                    WJ.fireEvent("WJ.PageBuilder.elementMoved");
                },
                onGridChanged: function () {
                    //console.log('Grid bol zmeneny');
                    WJ.fireEvent("WJ.PageBuilder.gridChanged");
                },
                onElementRemoved: function (el, parent) {
                    //console.log('Grid bol zmeneny');
                    WJ.fireEvent("WJ.PageBuilder.elementRemoved", {
                        el: el,
                        parent: parent
                    });
                },
                color_swatches: [
                    '#001f3f',
                    '#0074D9',
                    '#7FDBFF',
                    '#39CCCC',
                    '#3D9970',
                    '#2ECC40',
                    '#01FF70',
                    '#FFDC00',
                    '#FF851B',
                    '#FF4136',
                    '#85144b',
                    '#F012BE',
                    '#B10DC9',
                    '#111111',
                    '#AAAAAA',
                    '#DDDDDD'
                ],
                //if false disable any color picker, only swatches will be available
                color_picker: true,
                template_basic_containers_sizes: [] // <%-- dopocitava sa automaticky z max_col_size vo funkcii generate_default_options--%>
            };
        },

        generate_default_options: function(){
            var me = this;

            // <%--// template_basic_containers_sizes--%>
            if(me.options.template_basic_containers_sizes.length==0){
                var max_col_size = me.options.max_col_size;
                me.options.template_basic_containers_sizes.push([max_col_size]);
                me.options.template_basic_containers_sizes.push([max_col_size / 2, max_col_size / 2]);
                me.options.template_basic_containers_sizes.push([max_col_size / 3, max_col_size / 3, max_col_size / 3]);
                me.options.template_basic_containers_sizes.push([max_col_size / 4, max_col_size / 4, max_col_size / 4, max_col_size / 4]);
                me.options.template_basic_containers_sizes.push([max_col_size / 6, max_col_size / 6, max_col_size / 6, max_col_size / 6, max_col_size / 6, max_col_size / 6]);
                me.options.template_basic_containers_sizes.push([(max_col_size / 3) * 2, max_col_size / 3]);
                me.options.template_basic_containers_sizes.push([max_col_size / 3, (max_col_size / 3) * 2]);
            }
        }

    });

    $.fn[ pluginName ] = function ( options ) {
        this.each(function() {
            if ( !$.data( this, 'plugin_' + pluginName ) ) {
                $.data( this, 'plugin_' + pluginName, new Plugin( this, options ) );
            }
        });
        return this;
    };

})( jQuery, window, document );
