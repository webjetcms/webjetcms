import Quill from 'quill';

/** Identifies HTML metadata supported by the server's safe HTML converter. */
function isHtmlAttribute(name) {
    return ['class', 'id', 'title', 'role', 'lang', 'dir', 'tabindex'].includes(name) ||
        /^(aria|data)-[a-z0-9_-]+$/.test(name);
}

function getHtmlAttributes(node) {
    return Object.fromEntries(Array.from(node.attributes)
        .filter(attribute => isHtmlAttribute(attribute.name))
        .map(attribute => [attribute.name, attribute.value]));
}

/** Tests whether a Delta format also carries the element's HTML metadata. */
export function hasHtmlAttributes(value) {
    return value != null && typeof value === 'object' && value.htmlAttributes != null;
}

/** Returns the native format value expected by Quill's toolbar and URL editor. */
export function getNativeFormat(value) {
    if (Array.isArray(value)) {
        const values = [...new Set(value.map(getNativeFormat))];
        return values.length === 1 ? values[0] : values;
    }
    return hasHtmlAttributes(value) ? value.value : value;
}

/** Retains metadata on each supported inline element when Quill rebuilds HTML from a Delta. */
export function registerHtmlAttributeFormats() {
    for (const name of ['inline', 'bold', 'italic', 'underline', 'strike', 'script', 'link']) {
        const path = name === 'inline' ? 'blots/inline' : 'formats/' + name;
        const Base = Quill.import(path);
        if (Base.preservesHtmlAttributes) continue;

        class WithHtmlAttributes extends Base {
            static preservesHtmlAttributes = true;

            static create(value) {
                const node = super.create(getNativeFormat(value));
                if (name === 'link' && getNativeFormat(value) === true) node.removeAttribute('href');
                if (hasHtmlAttributes(value)) {
                    Object.entries(value.htmlAttributes).forEach(([attribute, content]) => {
                        if (isHtmlAttribute(attribute)) node.setAttribute(attribute, content);
                    });
                }
                return node;
            }

            static formats(node, scroll) {
                const value = super.formats(node, scroll);
                const htmlAttributes = getHtmlAttributes(node);
                if (Object.keys(htmlAttributes).length > 0) {
                    return { value: value ?? true, htmlAttributes };
                }
                return value;
            }

            format(format, value) {
                if (format === this.statics.blotName && value) {
                    const htmlAttributes = getHtmlAttributes(this.domNode);
                    if (!hasHtmlAttributes(value) && Object.keys(htmlAttributes).length > 0) {
                        value = { value, htmlAttributes };
                    }
                    if (hasHtmlAttributes(value)) {
                        this.replaceWith(format, value);
                        return;
                    }
                }
                super.format(format, value);
            }

            replaceWith(name, value) {
                // B/I normalization must carry metadata to the canonical STRONG/EM element.
                if (name === this.statics.blotName && value == null) {
                    value = this.statics.formats(this.domNode, this.scroll);
                }
                return super.replaceWith(name, value);
            }
        }
        Quill.register(path, WithHtmlAttributes, true);
    }
}
