import Quill from 'quill';

const spanFormatPrefix = 'wjHtmlSpan';
const spanClassPrefix = 'ql-wj-html-span-';
const dialogTextSelector = ':is(strong,b,em,i,u,s,strike,sub,sup):is([data-a11y-dialog-show],[data-a11y-dialog-hide],[role="button"])';

function isSpanClass(name) {
    return /^ql-wj-html-span-(?:in-link-)?\d+$/.test(name);
}

function opensInSameTab(node) {
    return node.target.toLowerCase() !== '_blank';
}

/** Identifies HTML metadata supported by the server's safe HTML converter. */
function isHtmlAttribute(name) {
    return ['class', 'id', 'title', 'role', 'lang', 'dir', 'tabindex'].includes(name) ||
        /^(aria|data)-[a-z0-9_-]+$/.test(name);
}

function getHtmlAttributes(node) {
    const attributes = Object.fromEntries(Array.from(node.attributes)
        .filter(attribute => isHtmlAttribute(attribute.name))
        .map(attribute => [attribute.name, attribute.value]));
    if (attributes.class) {
        attributes.class = attributes.class.split(/\s+/).filter(name => !isSpanClass(name)).join(' ');
        if (attributes.class.length === 0) delete attributes.class;
    }
    return attributes;
}

/** Applies HTML metadata without changing native link or text-formatting attributes. */
function setHtmlAttributes(node, value, className) {
    if (hasHtmlAttributes(value)) {
        Object.keys(getHtmlAttributes(node)).forEach(name => node.removeAttribute(name));
        Object.entries(value.htmlAttributes).forEach(([name, content]) => {
            if (isHtmlAttribute(name)) node.setAttribute(name, content);
        });
    }
    if (className) node.classList.add(className);
}

/** Recognizes the separate Delta formats used for nested HTML span wrappers. */
export function isHtmlSpanFormat(name) {
    return /^wjHtmlSpan(?:InLink)?\d+$/.test(name);
}

/** Keeps partial text formatting inside a wrapper so its HTML identity stays intact. */
function withInnerTextStyles(Base) {
    const { InlineBlot, ParentBlot, Scope } = Quill.import('parchment');
    return class extends Base {
        formatAt(index, length, name, value) {
            // Text styling belongs inside the wrapper, without splitting its identity.
            if (this.scroll.query(name, Scope.ATTRIBUTE)) {
                ParentBlot.prototype.formatAt.call(this, index, length, name, value);
            } else {
                super.formatAt(index, length, name, value);
            }
        }

        optimize(context) {
            // Quill can move inline styles onto a wrapper while rebuilding a Delta.
            if (Object.keys(this.attributes.values()).length > 0) {
                let child = this.children.head;
                if (this.children.length !== 1 || !(child instanceof InlineBlot)) {
                    child = this.scroll.create('inline');
                    this.moveChildren(child);
                    this.appendChild(child);
                }
                const childColor = child.domNode.style.color;
                if (childColor && !['inherit', 'unset', 'currentcolor'].includes(childColor)) this.format('color', false);
                this.attributes.move(child);
                if (this.domNode.getAttribute('style') === '') this.domNode.removeAttribute('style');
            }
            super.optimize(context);
        }
    };
}

/**
 * Assigns distinct formats to attributed wrappers so nested spans do not overwrite
 * each other. Leaf spans used only for styling retain Quill's ordinary inline format.
 */
export function prepareHtmlAttributeSpans(root, quill) {
    const depths = new WeakMap();
    root.querySelectorAll('span').forEach(node => {
        const attributes = getHtmlAttributes(node);
        const interactive = Object.keys(attributes).some(name => !['class', 'title', 'lang', 'dir'].includes(name));
        if (Object.keys(attributes).length === 0 || (!interactive && !node.querySelector('span'))) return;

        const link = node.closest('a');
        let depth = 0;
        for (let parent = node.parentElement; parent && parent !== link; parent = parent.parentElement) {
            if (depths.has(parent)) {
                depth = depths.get(parent) + 1;
                break;
            }
        }
        depths.set(node, depth);
        const prefix = link ? spanFormatPrefix + 'InLink' : spanFormatPrefix;
        const blotName = prefix + depth;
        const className = spanClassPrefix + (link ? 'in-link-' : '') + depth;
        if (!quill.scroll.query(blotName)) {
            const Inline = quill.scroll.query('inline');
            const HtmlSpan = withInnerTextStyles(Inline);
            HtmlSpan.blotName = blotName;
            HtmlSpan.className = className;
            quill.scroll.registry.register(HtmlSpan);
            if (!Inline.order.includes(blotName)) {
                // Deeper spans nest inside shallower spans. Keep each group on its original side of the anchor.
                let index = link ? Inline.order.indexOf('link') : Inline.order.length;
                if (depth > 0) index = Inline.order.indexOf(prefix + (depth - 1));
                Inline.order.splice(index, 0, blotName);
            }
        }
        Array.from(node.classList).filter(isSpanClass).forEach(name => node.classList.remove(name));
        node.classList.add(className);
    });
}

/** Removes editor-only wrapper markers before showing or submitting HTML. */
export function removeHtmlAttributeMarkers(root) {
    root.querySelectorAll('span[class]').forEach(node => {
        Array.from(node.classList).filter(isSpanClass).forEach(name => node.classList.remove(name));
        if (node.getAttribute('class') === '') node.removeAttribute('class');
    });
}

/** Tests whether a Delta format also carries the element's HTML metadata. */
export function hasHtmlAttributes(value) {
    return value != null && typeof value === 'object' && value.htmlAttributes != null;
}

/** Keeps pasted inline text inside the current dialog trigger unless the paste includes another control. */
export function preservePasteTrigger(delta, formats) {
    const isTrigger = ([, value]) => hasHtmlAttributes(value) &&
        ('data-a11y-dialog-show' in value.htmlAttributes || 'data-a11y-dialog-hide' in value.htmlAttributes || value.htmlAttributes.role === 'button');
    const triggers = Object.fromEntries(Object.entries(formats).filter(isTrigger));
    if (Object.keys(triggers).length && delta.ops.every(op => typeof op.insert === 'string' &&
        !op.insert.includes('\n') && !op.attributes?.link && !Object.entries(op.attributes || {}).some(isTrigger))) {
        for (const op of delta.ops) op.attributes = { ...op.attributes, ...triggers };
    }
    return delta;
}

/** Returns the native format value expected by Quill's toolbar and URL editor. */
export function getNativeFormat(value) {
    if (Array.isArray(value)) {
        const values = [...new Set(value.map(getNativeFormat))];
        return values.length === 1 ? values[0] : values;
    }
    return hasHtmlAttributes(value) ? value.value : value;
}

/** Keeps native toolbar values without changing getFormat(), which clipboard paste also uses. */
export function configureHtmlAttributeToolbar(quill) {
    const toolbar = quill.getModule('toolbar');
    const update = toolbar.update.bind(toolbar);
    toolbar.update = range => {
        update(range);
        const formats = range == null ? {} : quill.getFormat(range);
        toolbar.controls.forEach(([name, input]) => {
            if (input.tagName !== 'BUTTON' || !input.hasAttribute('value')) return;
            const value = getNativeFormat(formats[name]);
            if (value === formats[name]) return;
            const buttonValue = input.getAttribute('value');
            const active = value == null ? !buttonValue : String(value) === buttonValue;
            input.classList.toggle('ql-active', active);
            input.setAttribute('aria-pressed', String(active));
        });
    };
}

/** Retains metadata on each supported inline element when Quill rebuilds HTML from a Delta. */
export function registerHtmlAttributeFormats() {
    const { ParentBlot, InlineBlot } = Quill.import('parchment');
    for (const name of ['inline', 'bold', 'italic', 'underline', 'strike', 'script', 'link']) {
        const path = name === 'inline' ? 'blots/inline' : 'formats/' + name;
        const Base = Quill.import(path);
        if (Base.preservesHtmlAttributes) continue;

        let Format = Base;
        if (name === 'link') {
            Format = withInnerTextStyles(Base);
            // Keep a single anchor around text formats applied to part of its label.
            const { order } = Quill.import('blots/inline');
            order.splice(order.indexOf('link'), 1);
            order.push('link');
        }

        class WithHtmlAttributes extends Format {
            static preservesHtmlAttributes = true;

            static create(value) {
                const nativeValue = getNativeFormat(value);
                const node = super.create(nativeValue);
                if (name === 'link') {
                    if (nativeValue === true) node.removeAttribute('href');
                    // Quill adds target and rel to every link it creates, including imported HTML.
                    if (nativeValue === true || value?.sameTab) {
                        node.removeAttribute('target');
                        node.removeAttribute('rel');
                    }
                }
                setHtmlAttributes(node, value, this.className);
                return node;
            }

            static formats(node, scroll) {
                const value = super.formats(node, scroll);
                const htmlAttributes = getHtmlAttributes(node);
                const hasAttributes = Object.keys(htmlAttributes).length > 0;
                if (name === 'link' && (value || hasAttributes)) {
                    return { value: value ?? true, htmlAttributes, sameTab: !value || opensInSameTab(node) };
                }
                if (hasAttributes) {
                    return { value: value ?? true, htmlAttributes };
                }
                return value;
            }

            format(format, value) {
                if (format === this.statics.blotName && value) {
                    // Quill can reuse the previous anchor for adjacent or pasted links.
                    // Recreate it only when the imported target changes. URL edits pass a string.
                    if (name === 'link' && value.sameTab != null && value.sameTab !== opensInSameTab(this.domNode)) {
                        return this.replaceWith(format, value);
                    }
                    setHtmlAttributes(this.domNode, value, this.statics.className);
                    value = getNativeFormat(value);
                    if (name === 'link' && value === true) return this.domNode.removeAttribute('href');
                }
                // Native Link.format updates href in place, preserving target/rel and URL sanitization.
                super.format(format, value);
            }

            formatAt(index, length, format, value) {
                if (format !== this.statics.blotName && this.domNode.matches(dialogTextSelector)) {
                    ParentBlot.prototype.formatAt.call(this, index, length, format, value);
                } else {
                    super.formatAt(index, length, format, value);
                }
            }

            optimize(context) {
                // Quill's default inline order would lift a text style out of the trigger and split it.
                if (this.parent?.domNode.matches?.(dialogTextSelector)) InlineBlot.prototype.optimize.call(this, context);
                else super.optimize(context);
                const next = this.next;
                // Native optimization can detach this blot. Only merge elements still adjacent in the DOM.
                if (next && this.domNode.nextSibling === next.domNode && this.statics.blotName === next.statics.blotName &&
                    this.domNode.cloneNode(false).isEqualNode(next.domNode.cloneNode(false))) {
                    next.moveChildren(this);
                    next.remove();
                }
            }

            replaceWith(name, value) {
                // Preserve metadata whenever Quill replaces this format (e.g. B/I or SUB/SUP).
                if (name === this.statics.blotName && !hasHtmlAttributes(value)) {
                    const current = this.statics.formats(this.domNode, this.scroll);
                    value = hasHtmlAttributes(current) ? { ...current, value: value ?? current.value } : value ?? current;
                }
                return super.replaceWith(name, value);
            }
        }
        Quill.register(path, WithHtmlAttributes, true);
    }
}
