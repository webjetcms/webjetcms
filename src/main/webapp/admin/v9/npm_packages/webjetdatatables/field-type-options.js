import WJ from "../../src/js/webjet";
import { createOptionsFieldType } from "./field-type-options-base";

// Escape each input before inserting the pair and row separators. See FormsService.getIterableOptions.
function encodeOptionPart(text) {
    return text.replaceAll("&", "&amp;").replaceAll("<", "&lt;").replaceAll(">", "&gt;")
        .replaceAll("|", "&#124;").replaceAll(":", "&#58;");
}

function decodeOptionPart(text) {
    // Decode ampersands last to preserve literal entity text such as "&#58;".
    return text.replaceAll("&#58;", ":").replaceAll("&#124;", "|").replaceAll("&lt;", "<").replaceAll("&gt;", ">")
        .replaceAll("&quot;", '"').replaceAll("&#39;", "'").replaceAll("&amp;", "&");
}

/**
 * Custom field type for DataTables Editor - dynamic list of key:value inputs joined by "|"
 * @returns field type definition
 */
export function typeOptions() {
    return createOptionsFieldType({
        prefix: "options",
        allowEmptyOption: true,

        createHeader: function () {
            return `<div class="input-group mb-2 options-input-row-header">
                        <span class="options-label">${WJ.translate("editor.form.sl.name")}</span>
                        <span class="options-value">${WJ.translate("editor.form.sl.value")}</span>
                    </div>`;
        },

        createRowHtml: function (conf, value1, value2) {
            const row = $(`
                <div class="input-group mb-2 options-input-row">
                    <span class="input-group-text options-drag-handle" style="cursor: grab;"><i class="ti ti-caret-up-down"></i></span>
                    <input type="text" class="form-control options-value-1" value="" />
                    <input type="text" class="form-control options-value-2" value="" />
                    <button class="btn btn-outline-danger options-remove-btn" type="button" title="${WJ.translate("button.delete")}">
                        <i class="ti ti-trash"></i>
                    </button>
                </div>
            `);
            row.find(".options-value-1").val(value1 || "");
            row.find(".options-value-2").val(value2 || "");
            return row;
        },

        clearRow: function (row) {
            row.find(".options-value-1").val("");
            row.find(".options-value-2").val("");
        },

        getRowValue: function (row, formOptions) {
            const label = String(row.find(".options-value-1").val() ?? "").trim();
            const value = String(row.find(".options-value-2").val() ?? "").trim();
            if (!label && !value) return null;

            const pair = [label || value, value || label];
            return (formOptions ? pair.map(encodeOptionPart) : pair).join(":");
        },

        parseValue: function (part, formOptions) {
            if (!formOptions) {
                const [label, value = label] = part.split(":");
                return [label, value];
            }
            // Legacy rows such as "Morning:09:00" keep everything after the first separator.
            const separator = part.indexOf(":");
            const pair = separator < 0 ? [part, part] : [part.slice(0, separator), part.slice(separator + 1)];
            return pair.map(decodeOptionPart);
        },

        emptyRowArgs: function () {
            return ["", ""];
        }
    });
}
