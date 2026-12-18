//import Quill from 'quill';
//import Toolbar from 'quill/modules/toolbar';
//import Snow from 'quill/themes/snow';

//https://www.npmjs.com/package/quill-html-edit-button
//import htmlEditButton from "quill-html-edit-button";

import { htmlEditButton } from "./quill.htmlEditButton";
import { SoftLineBreakBlot, shiftEnterHandler, lineBreakMatcher } from "./quill.br";
import { configureHtmlAttributeToolbar, getNativeFormat, isHtmlSpanFormat, prepareHtmlAttributeSpans, preservePasteTrigger, registerHtmlAttributeFormats, removeHtmlAttributeMarkers } from "./quill.attributes";
import { createPopper } from "@popperjs/core";
import Delta from 'quill-delta';

export function typeQuill() {

    var toolbarOptions = [
        [{ 'header': [1, 2, 3, 4, 5, 6, false] }],
        [
            'bold', 'italic', 'underline', 'strike',
            { 'align': [] },
            { 'script': 'sub'}, { 'script': 'super' }, // superscript/subscript
            { 'color': [] }, { 'background': [] },          // dropdown with defaults from theme
            'clean'                                         // remove formatting button
        ],

        [
            { 'list': 'ordered'}, { 'list': 'bullet' },
            { 'indent': '-1'}, { 'indent': '+1' }          // outdent/indent
        ],

        [
            'link',
        ]

    ];

    var toolbarOptionsOneline = [
        [
            'bold', 'italic', 'underline', 'strike',
            { 'script': 'sub'}, { 'script': 'super' }, // superscript/subscript
            { 'color': [] }, { 'background': [] },          // dropdown with defaults from theme
            'link'
        ]
    ];

    const formatsOneline = ['inline', 'bold', 'italic', 'underline', 'strike', 'script', 'color', 'background', 'link'];

    /** Flattens imported content to one line while preserving supported inline formatting. */
    function toOneLine(delta) {
        const lastInsert = delta.ops.at(-1)?.insert;
        if (typeof lastInsert === 'string' && lastInsert.endsWith('\n')) {
            delta = delta.slice(0, delta.length() - 1);
        }
        return delta.reduce((result, op) => {
            let text = '';
            if (typeof op.insert === 'string') {
                text = op.insert.replace(/[\r\n]+/g, ' ');
            } else if (op.insert?.sbreak != null) {
                text = ' ';
            }
            const attributes = Object.fromEntries(Object.entries(op.attributes || {}).filter(([name]) => formatsOneline.includes(name) || isHtmlSpanFormat(name)));
            return result.insert(text, attributes);
        }, new Delta());
    }

    /**
     * Update HTML to quill supported HTML tags, e.g.:
     * ol-li.bullet -> ul.li
     * @param {String} html
     */
    window.quillFromHtmlFormat = function(htmlCode, quill) {
        //console.log("QUILL SET, htmlCode=", htmlCode);
        if (htmlCode == null || htmlCode=="") htmlCode = "<p><br/></p>";
        if (htmlCode.indexOf("<p")==-1 && htmlCode.indexOf("<h")==-1 && htmlCode.indexOf("<div")==-1) htmlCode = "<p>"+htmlCode+"</p>";

        //nahrad inline styl za tagy em a strong
        htmlCode = htmlCode.replace(/<span([^<>]*) style="font-style:italic"([^<>]*)>([^<>]+)<\/span>/gi, '<em$1$2>$3</em>');
        htmlCode = htmlCode.replace(/<span([^<>]*) style="font-weight:bold"([^<>]*)>([^<>]+)<\/span>/gi, '<strong$1$2>$3</strong>');

        //FIX: ak do style elementu pridame aj color, tak quill zachova cely span element (inak ho zmaze)
        //pridame to ako prve, ak by tam bolo dalsie color:nieco
        htmlCode = htmlCode.replace(/ style="/gi, ' style="color:inherit;');
        htmlCode = htmlCode.replace(/color:inherit;color:inherit;/gi, 'color:inherit;');

        let $html = $("<section>"+htmlCode+"</section>");
        const blockSelector = "div, p, h1, h2, h3, h4, h5, h6, ul, ol, blockquote, pre, table";
        // Quill turns top-level indentation between blocks into additional text lines.
        $html.contents().filter(function () {
            return this.nodeType === Node.TEXT_NODE && /^[\t\r\n ]*$/.test(this.textContent) &&
                (!this.previousSibling || !this.nextSibling ||
                    this.previousSibling.matches?.(blockSelector) || this.nextSibling.matches?.(blockSelector));
        }).remove();

        // Convert legacy DIV lines without breaking wrappers around block elements.
        $html.find("div").each(function () {
            if (this.attributes.length === 0 && $(this).find(blockSelector).length === 0) {
                $(this).replaceWith($("<p>").append($(this).contents()));
            }
        });

        //append data-list to LI elements depending on OL or UL parent
        $html.find("li").each(function () {
            let $li = $(this);
            if ($li.parent("ol").length > 0) {
                $li.attr("data-list", "ordered");
            } else if ($li.parent("ul").length > 0) {
                $li.attr("data-list", "bullet");
            }
        });

        //replace UL with OL if it has data-list="ordered"
        $html.find("ul").each(function () {
            let $ul = $(this);

            //save all attributes from ul to ol
            let ulAttrs = $ul[0].attributes;
            let $ol = $("<ol>");
            for (let i = 0; i < ulAttrs.length; i++) {
                let attr = ulAttrs[i];
                $ol.attr(attr.name, attr.value);
            }

            $ul.replaceWith(function () {
                return $ol.append($(this).contents());
            });
        });

        if (quill) prepareHtmlAttributeSpans($html[0], quill);
        return $html.html();
    }

    /**
     * Update HTML from quill to standard HTML tags, e.g.:
     * ul.li -> ol-li.bullet
     * @param {String} html
     */
    window.quillToHtmlFormat = function(htmlCode) {
        //remove <span class="ql-ui" contenteditable="false"> from the HTML code
        htmlCode = htmlCode.replace(/<span class="ql-ui" contenteditable="false"><\/span>/gi, '');
        //remove color:inherit; from the HTML code
        htmlCode = htmlCode.replace(/color:inherit;/gi, '');

        //replace <ol><li data-list="bullet"> with <ul>
        let $html = $("<section>"+htmlCode+"</section>");
        removeHtmlAttributeMarkers($html[0]);
        //console.log("htmlCode before ul fix=", $html.html());
        $html.find("li").each(function () {
            let $li = $(this);
            if ($li.data("list") === "bullet") {
                let $ol = $li.parent("ol");
                if ($ol.length > 0) {
                    //replace ol with ul

                    //save all attributes from ol to ul
                    let olAttrs = $ol[0].attributes;
                    let $ul = $("<ul>");
                    for (let i = 0; i < olAttrs.length; i++) {
                        let attr = olAttrs[i];
                        $ul.attr(attr.name, attr.value);
                    }

                    $ol.replaceWith(function () {
                        return $ul.append($(this).contents());
                    });
                }
            }
        });

        //remove data-list attribute from li elements
        $html.find("li").each(function () {
            let $li = $(this);
            if ($li.data("list")) {
                $li.removeAttr("data-list");
            }
        });

        htmlCode = $html.html();

        //remove end br before p closing tag
        htmlCode = htmlCode.replace(/<br><\/p>/gi, "</p>");

        return htmlCode;
    }

    /**
     * Add aria-label and title attributes to Quill toolbar picker elements (dropdowns)
     * to fix accessibility issues - screen readers cannot identify these controls otherwise.
     * @param {Object} quill - Quill editor instance
     */
    function addToolbarA11y(quill) {
        const toolbar = quill.getModule('toolbar');
        if (!toolbar || !toolbar.container) return;

        const pickerLabels = {
            'ql-header':     WJ.translate('datatables.quill.toolbar.header'),
            'ql-align':      WJ.translate('datatables.quill.toolbar.align'),
            'ql-color':      WJ.translate('datatables.quill.toolbar.color'),
            'ql-background': WJ.translate('datatables.quill.toolbar.background'),
            'ql-script':     WJ.translate('datatables.quill.toolbar.script'),
            'ql-size':       WJ.translate('datatables.quill.toolbar.size'),
            'ql-font':       WJ.translate('datatables.quill.toolbar.font'),
        };

        Object.entries(pickerLabels).forEach(([cls, label]) => {
            const pickerLabel = toolbar.container.querySelector('.' + cls + ' .ql-picker-label');
            if (pickerLabel) {
                pickerLabel.setAttribute('aria-label', label);
                pickerLabel.setAttribute('title', label);
            }
        });
    }

    /** Positions open toolbar menus outside clipping modal containers and returns their cleanup callbacks. */
    function positionToolbarPickers(quill) {
        const toolbar = quill.getModule('toolbar');
        if (!toolbar || !toolbar.container) return [];

        return Array.from(toolbar.container.querySelectorAll('.ql-picker'), picker => {
            const label = picker.querySelector('.ql-picker-label');
            const options = picker.querySelector('.ql-picker-options');
            let popper;

            const observer = new MutationObserver(() => {
                if (picker.classList.contains('ql-expanded')) {
                    if (popper) return;
                    popper = createPopper(label, options, {
                        placement: 'bottom-start',
                        strategy: 'fixed',
                        modifiers: [
                            { name: 'flip', options: { boundary: document.documentElement } },
                            { name: 'preventOverflow', options: { boundary: document.documentElement, padding: 8, altAxis: true } }
                        ]
                    });
                } else if (popper) {
                    popper.destroy();
                    popper = null;
                }
            });
            observer.observe(picker, { attributes: true, attributeFilter: ['class'] });
            return () => {
                observer.disconnect();
                popper?.destroy();
            };
        });
    }

    /**
     * Test if the editor is one line (without P tags)
     * @param {*} conf - datatanle column config
     * @returns
     */
    function isOneLine(conf) {
        //console.log("isOneLine conf=", conf);
        if (!conf || !conf || typeof conf.className !== "string") {
            return false;
        }
        var classNames = conf.className.split(/\s+/);
        for (var i = 0; i < classNames.length; i++) {
            if (classNames[i] === "quill-oneline") {
                return true;
            }
        }
        return false;
    }

    return {
        create: function (conf) {
            //console.log("Creating quill editor");
            const oneLine = isOneLine(conf);
            var safeId = $.fn.dataTable.Editor.safeId(conf.id);
            var input = $(
                '<div id="' + safeId + '" class="quill-wrapper">' +
                '<div class="editor"></div>' +
                '</div>'
            );

            Quill.debug('error');
            Quill.register({
                //'modules/toolbar': Toolbar,
                //'themes/snow': Snow,
                "modules/htmlEditButton": htmlEditButton
            });
            Quill.register(SoftLineBreakBlot);
            registerHtmlAttributeFormats();

            // Strip external HTML metadata without changing how pasted links open.
            function removeStylesAndClasses(node, delta) {
                for (const op of delta.ops) {
                    for (const name of Object.keys(op.attributes || {})) {
                        if (name === 'link' && op.attributes.link.sameTab != null) {
                            op.attributes.link.htmlAttributes = {};
                        } else if (['bold', 'italic', 'list', 'link', 'header', 'div'].includes(name)) {
                            op.attributes[name] = getNativeFormat(op.attributes[name]);
                        } else {
                            delete op.attributes[name];
                        }
                    }
                }
                return delta;
            }

            conf._quill = new Quill(input.find('.editor')[0], $.extend(true, {
                theme: 'snow',
                formats: oneLine ? formatsOneline : null,
                modules: {
                    toolbar: oneLine ? toolbarOptionsOneline : toolbarOptions,
                    htmlEditButton: {
                        oneLine: oneLine,
                        msg: WJ.translate("datatables.quill.htmlButton.tooltip.js"), //Custom message to display in the editor, default: Edit HTML here, when you click "OK" the quill editor's contents will be replaced
                        okText: '<i class="ti ti-check"></i> '+WJ.translate("button.submit"), // Text to display in the OK button, default: Ok,
                        cancelText: '<i class="ti ti-x"></i> '+WJ.translate("button.cancel"), // Text to display in the cancel button, default: Cancel
                        buttonHTML: "<i class='ti ti-code'></i> ", // Text to display in the toolbar button, default: <>
                        buttonTitle: WJ.translate("datatables.quill.htmlButton.tooltip.js"), // Text to display as the tooltip for the toolbar button, default: Show HTML source
                        debug: false
                    },
                    clipboard: {
                        matchers: [
                            ['BR', lineBreakMatcher]
                        ]
                    },
                    keyboard: {
                        bindings: {
                            "one line enter": {
                                key: 'Enter',
                                shiftKey: null,
                                altKey: null,
                                ctrlKey: null,
                                metaKey: null,
                                handler: function () {
                                    return oneLine !== true;
                                }
                            },
                            "shift enter": {
                                key: 'Enter',
                                shiftKey: true,
                                handler: function (range) {
                                    shiftEnterHandler(this.quill, range);
                                }
                            }
                        }
                    }
                }
            }, conf.opts));

            configureHtmlAttributeToolbar(conf._quill);

            const editorLabel = $("<div>").html(conf.label || "").text().trim();
            conf._quill.root.setAttribute('role', 'textbox');
            conf._quill.root.setAttribute('aria-multiline', String(isOneLine(conf) !== true));
            if (editorLabel.length > 0) {
                conf._quill.root.setAttribute('aria-label', editorLabel);
            }

            // Add the matcher to the clipboard module
            const clipboard = conf._quill.clipboard;
            if (oneLine) {
                const normalizeHTML = clipboard.normalizeHTML.bind(clipboard);
                clipboard.normalizeHTML = doc => {
                    normalizeHTML(doc);
                    prepareHtmlAttributeSpans(doc.body, conf._quill);
                };
            } else {
                conf._quill.clipboard.addMatcher(Node.ELEMENT_NODE, removeStylesAndClasses);
            }
            const convert = clipboard.convert.bind(clipboard);
            clipboard.convert = (input, formats) => {
                const delta = convert(input, formats);
                const content = oneLine ? toOneLine(delta) : delta;
                return input.html && formats ? preservePasteTrigger(content, formats) : content;
            };

            // Add accessibility attributes to toolbar picker elements
            addToolbarA11y(conf._quill);
            conf._quillPickerCleanups = positionToolbarPickers(conf._quill);

            return input;
        },

        get: function (conf) {
            //console.log("QUILL GET=", conf._quill.root.innerHTML);
            var htmlCode = conf._quill.root.innerHTML;

            //prazdny text povazuj za prazdny, aby nam fungovalo required field
            if ("<p><br></p>"==htmlCode || ""==conf._quill.getText()) htmlCode = "";

            var html = window.quillToHtmlFormat(htmlCode);

            // Remove trailing empty paragraphs, including those inside closing DIV wrappers.
            html = html.replace(/(?:<p>[\t\r\n ]*<\/p>\s*|<\/div>\s*)+$/gi,
                ending => ending.replace(/<p>[\t\r\n ]*<\/p>/gi, ""));

            if(isOneLine(conf) === true) {
                // Remove <p></p> wrapper if present
                if (typeof html === 'string') {
                    // Remove single empty <p></p> or <p><br></p>
                    if (html.trim() === '<p></p>' || html.trim() === '<p><br></p>') {
                        html = '';
                    } else {
                        // Remove wrapping <p>...</p> if the whole content is wrapped
                        var match = html.match(/^<p>([\s\S]*)<\/p>$/i);
                        if (match) {
                            html = match[1];
                        }
                    }
                }
            }

            // KOKOS

            return html;
        },

        set: function (conf, val) {
            var htmlCode = quillFromHtmlFormat(val, isOneLine(conf) ? null : conf._quill);

            //console.log("QUILL SET, FIXED htmlCode=", htmlCode);
            if (isOneLine(conf)) {
                conf._quill.setContents(conf._quill.clipboard.convert({ html: htmlCode }));
            } else {
                conf._quill.root.innerHTML = htmlCode;
            }
        },

        enable: function (conf) {
        }, // not supported by Quill

        disable: function (conf) {
        }, // not supported by Quill

        destroy: function (conf) {
            conf._quillPickerCleanups?.forEach(cleanup => cleanup());
        },

        // Get the Quill instance
        quill: function (conf) {
            return conf._quill;
        }
    }

}
