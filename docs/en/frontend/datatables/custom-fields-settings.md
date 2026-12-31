# Optional fields

On the **Settings → Data tables → Optional fields** tab, you can set the field type, description, hint, options, and mandatory fields. The settings are saved for the currently selected domain. You need the **Data tables** permission (`dataTablesConfig`) to access it.

To move a field to another tab or change its display, use [Fields Settings](fields-settings.md). To create a custom tab, use [Tabs Settings](tabs-settings.md).

In the video, you will see how to set up a required **Service Type** field for a specific website with a helper and how the editor selects one of the options from the code list.

<div class="video-container">
    <iframe width="790" height="444" src="https://www.youtube.com/embed/kYG86QHoTho" title="Ako nastaviť vlastné polia priamo v administrácii WebJET CMS" frameborder="0" allow="accelerometer; autoplay; clipboard-write; encrypted-media; gyroscope; picture-in-picture" allowfullscreen></iframe>
</div>

In the image, the **Apply to entity** column is hidden to make all constraints visible.

![Optional fields in data table settings](custom-fields-settings-datatable.png)

## Table columns

The table contains the following columns:

| Column | Description |
| --- | --- |
| **Use for entity** | The name of the entity class (e.g. `sk.iway.iwcm.doc.DocDetails`) for which the setting is applied. The field supports autocomplete - after entering at least 1 character, suggestions of available entities that use optional fields will be displayed. |
| **Optional field** | A letter of the alphabet (AZ) that identifies an optional field. In field settings, it corresponds to `fieldA`, `fieldB`, etc.; in translation keys, it is written as `field_A`, `field_B`. |
| **Entity ID** | The ID of a specific record, such as a page. If you leave it blank, the setting applies to all records of the given class that meet the conditions on the [Dependent on](#dependent-on-tab). |
| **Field type** | The type of optional field (e.g. `text`, `textarea`, `boolean`, `number`, etc.). |
| **Field description** | The label that will appear next to the optional field in the editor (you can enter a translation key). |
| **Field tooltip** | The tooltip text that appears when you hover over an icon<i class="ti ti-info-circle"></i> . |
| **Required field** | If set to `true`, the field will be required and will be checked for completion when the entity is saved. |

![Mandatory C selection field named Operating System](custom-fields-settings-editor.png)

## Supported field types

In the **Field type** field, the available types are:

| Type | Display | Selection |
| --- | --- | --- |
| `text` | Text field | Single-valued |
| `textarea` | Text area (multiple lines) | Single-valued |
| `json editor` | JSON value editor with line numbers, formatting, and validation | Single-valued |
| `select` | Dropdown | Single-valued |
| `multiselect` | Multiple-value selection field | Multivalued (values ​​separated by `\|`) |
| `radio` | List of radio buttons | Single-valued |
| `checkbox` | Checkbox list | Multivalued (values ​​separated by `\|`) |
| `boolean` | Yes/No switch | Single-valued |
| `number` | Numeric field | Single-valued |
| `date` | Date selection | Single-valued |
| `autocomplete` | Text box with suggestions | Single-valued |
| `image` | Image selection | Single-valued |
| `link` | Link selection | Single-valued |
| `json_group` | Selecting a website folder | Single-valued |
| `json_doc` | Website selection | Single-valued |
| `dir` | Selecting a file system folder | Single-valued |
| `docsIn` | Selecting an existing page from the directory | Single-valued |
| `uuid` | Automatically generated unique identifier | Single-valued |
| `color` | Color selection including translucency | Single-valued |
| `none` | The editor hides the field and preserves its value when editing the record | — |

!>**Warning:** The type `enumeration` is no longer a separately available field type in the table. The link to the code list is set as the **option source** for the types `select`, `multiselect`, `radio` and `checkbox` (see [Option source](#option-source)).

## Settings by type

When changing a field type, additional fields that belong only to that type are dynamically displayed in the editor:

| Field type | Additional settings |
| --- | --- |
| `text` | **Maximum text length**, **Text length for warning display**, **Warning text** |
| `select`, `multiselect`, `radio`, `checkbox` | **Options Source** (**Static Options** / **Dial** toggle) |
| `autocomplete` | list of options (editor of type `OPTIONS_SIMPLE`, single-valued rows) |
| `docsIn` | **Website Folder Selection** (specifies the source of the pages for selection) |

### Required field behavior by type

If **Required field** is disabled for types `select`, `docsIn`, `json_group`, `json_doc`, the editor will automatically offer an empty value. For types `radio` and `checkbox`, disabled required field means that the user does not have to select any option.

For type `jsoneditor`, an empty input is governed by the **Required field** setting and a filled input must contain exactly one JSON value: object, field, string, number, `true`, `false` or `null`. An error will block saving in the editor and on the server. The supported syntax, formatting and capacity of database columns are described in the [JSON Editor](../../developer/datatables-editor/customfields.md#json-editor) documentation.

### Source of options

For types `select`, `multiselect`, `radio` and `checkbox` you can change the source of options using the **Source of options** switch:

- **Static Options** - displays the **Options** field with **Name** and **Value** columns. Used for a fixed list of options specified directly in the settings.
- **Codebook** - displays the **Link to Codebook** field with the `ID číselníka`, `label` column, and `value` column settings. The options are loaded dynamically from the selected codebook.

#### Static options

In the **Options** field, enter the text displayed to the user in the **Name** column and the value to be saved in the **Value** column. Use the **Add** button to add another row, or the trash can icon to remove the option. For example:

| Name | Value |
| --- | --- |
| Slovakia | en |
| Czechia | cz |
| Austria | at |

#### Link to dialer

When selecting the **Dialbook** source, the **Link to Dialbook** field appears, where you can set:

- **ID** determines the type of codebook from which the options are loaded.
- **Name** specifies the column with the displayed text (by default `string1`).
- **Value** specifies the column with the value to be saved (by default `string1`).

You can use any property from the code list: `string1` to `string12`, `decimal1` to `decimal4`, `boolean1` to `boolean4`, `date1` to `date4`, `id`.

### Difference between select/multiselect and radio/checkbox

The types `select` and `radio` allow the selection of exactly one value, but differ in their display:

- **`select`** - will be displayed as a dropdown list
- **`radio`** - displayed as a list of radio buttons, all options are visible at once

The types `multiselect` and `checkbox` allow the selection of multiple values:

- **`multiselect`** - will appear as a drop-down list with multiple selections
- **`checkbox`** - displayed as a list of checkboxes, all options are visible at once

For multi-valued types (`multiselect`, `checkbox`), the selected values ​​are stored in an array separated by the `|` character.

### Backward compatibility with enumeration type

Older records with type `enumeration` will automatically be displayed as type `select` with option source `Číselník` when opened in the editor. The next time they are saved, the type will be saved as `select`. The original codebook configuration will be preserved.

## Dependent on tab

On the **Dependent on** tab, you specify which templates or installations the setting applies to. **All filled conditions** must be met, including the **Entity ID** on the **Basic** tab. An empty field or the numeric ID `0` do not limit the selection.

| Field | How to fill it out |
| --- | --- |
| **Entity dependent** | For web pages (`DocDetails`), enter `sk.iway.iwcm.doc.TemplateDetails`. If you do not select a group or specify a template ID, the rule applies to every page with an available template. |
| **Dependent Entity ID** | Enter the ID of one template, for example `6`. |
| **Template Group** | When depending on `TemplateDetails`, select a group if you want the same settings for all its templates. |
| **Installation name** | You can specify an installation name for any entity (up to 128 characters). WebJET stores it in lowercase with no leading or trailing spaces. It compares it to the `Constants.getInstallName()` value in a case-insensitive manner. This value can also be based on a domain alias. |

In this example, the **Operating System** field will only be required for pages with a template from group `default` in installation `demo`.

1. On the **Basic** tab, select the entity `sk.iway.iwcm.doc.DocDetails`, leave **Entity ID** blank, and turn on **Required Field**.
2. On the **Dependent on** tab, enter the class `sk.iway.iwcm.doc.TemplateDetails` in the **Dependent on entity** field.
3. Select the `default` group and enter `demo` in the **Installation Name** field.

![Default template group and demo installation with dependent entity ID field disabled](custom-fields-settings-editor-bonus.png)

When a group is selected, **Dependent Entity ID** is blocked and vice versa. To switch from a group to a single template, first deselect the group. When changing the dependent entity to a different class, the group is hidden and deleted. If WebJET does not find the required template or its group, the rule will not be applied.

For shared entities, such as [enumeration items](../../redactor/apps/enumeration/README.md#string-field-types-tab), save the rule with the installation name in the shared domain.

After changing the [page template](../../redactor/webpages/editor/README.md#template-tab) (`tempId`) **save and reopen the page**. The editor will load optional fields according to the new template only when reopened.

WebJET checks the required fields of the new template when saving. If the original template hides such a field and the field is empty, the editor cannot save the page. Therefore, allow editors to fill in these fields in the original template as well. For new pages, set an appropriate default template in the folder.

If the template selection in [Field Settings](fields-settings.md) is hidden or has editing disabled, WebJET will use the template of the edited version of the page when checking the fields.

## Setting priority

For each letter of the field, one of the matching rules is applied. The following list shows common cases from lowest to highest priority.

1. **Global setting** without restrictions.
2. **Installation name**.
3. **Entity ID**.
4. **Template dependency** without specifying a group or ID.
5. **Template group**.
6. **Specific template** by dependent entity ID.

For combined rules, the filled constraints are compared in the order **Dependent Entity ID → Dependent on Entity → Template Group → Entity ID → Installation Name**. The first different constraint decides in favor of the record that has it filled. The setting for a specific template thus continues to override the setting for a specific page. For the same template, the rule with the next matching constraint wins.

### Check before updating

Check older website policies, especially if they specify required fields.

- If the rule contains both a template and **entity ID**, after updating it will only apply to the specified page with that template. If it should apply to all pages with that template, delete **entity ID**.
- The rule with class `TemplateDetails` without **Dependent Entity ID** was previously not applied. It now applies to all pages with an available template that meet the other conditions.
- The separate **Dependent Entity ID** was previously ignored. It must now match the page template ID. If you want the rule to be template-independent, delete it.

## Editing and importing

Select one or more rows and click **Edit**. Direct cell editing is not available. When you edit in bulk, each record retains the values that you do not change. If the selected records have different dependent entity classes, choosing **Revert Changes** will restore the original class and template group for each record.

In the dialog, you can clear the field to remove the restriction. You can also delete the description, tooltip, warning text, or text length limits.

**Updating by import** will preserve values in omitted columns and constraints with an empty cell. To remove a numeric constraint, use the value `0`. For example, if you are changing a group to a single template, enter `0` in the **Template Group** column and enter `6` in the **Dependent Entity ID** column. An empty cell would preserve the group and the row would contain both constraints. Delete the installation name and dependent entity class in the **Edit** dialog.

## Validation

The combination of the **Use for entity**, **Optional field**, **Entity ID** fields and all constraints on the **Dependent on** tab must be unique in each domain. WebJET also checks for duplicates between selected rows before saving the bulk edit.

Also during import, WebJET will reject a template group without a dependency on `TemplateDetails` or a group specified together with **Dependent Entity ID**. It will assign an error to the corresponding line of the file.

## Required fields

If the `Povinné pole` flag is enabled for an optional field, the system automatically:

- Marks a field as mandatory in the editor (a visual indication of a mandatory field is displayed).
- When saving an entity, it checks if the field is filled in. If it is not, it displays an error message and the save is not allowed.

For types `checkbox`, the obligation check is evaluated so that at least one option must be checked. For types `radio`, exactly one option must be selected.
