# Custom fields

Open **Settings → Data tables → Custom fields** to set a field’s type, label, tooltip, options and whether it is required. WebJET saves these settings for the selected domain. You need the **Data tables** permission (`dataTablesConfig`).

Use [Field settings](fields-settings.md) to move a field to another tab or change how it appears. To create a tab, use [Tab settings](tabs-settings.md).

The video shows how to make **Service type** a required field on a specific web page, add a tooltip and let editors choose a value from a codebook.

<div class="video-container">
    <iframe width="790" height="444" src="https://www.youtube.com/embed/kYG86QHoTho" title="How to configure custom fields in WebJET CMS" frameborder="0" allow="accelerometer; autoplay; clipboard-write; encrypted-media; gyroscope; picture-in-picture" allowfullscreen></iframe>
</div>

The screenshot hides **Use for entity** so you can see all the restriction columns.

![Custom fields under Data tables](custom-fields-settings-datatable.png)

## Table columns

The table contains the following columns:

| Column | Description |
| --- | --- |
| **Use for entity** | Enter the entity class, for example `sk.iway.iwcm.doc.DocDetails` for web pages. Start typing to see suggestions. |
| **Custom field** | The letter (A–Z) that identifies the field. Field settings use names such as `fieldA` and `fieldB`. Translation keys use `field_A` and `field_B`. |
| **Entity ID** | Enter the ID of a specific record, such as a page. Leave it blank to include all records of that class that meet the conditions on the [Dependent on tab](#dependent-on-tab). |
| **Field type** | The type of custom field, such as `text`, `textarea`, `boolean` or `number`. |
| **Field description** | The label displayed in the editor. You can enter a translation key. |
| **Field tooltip** | Help text shown when you hover over the <i class="ti ti-info-circle"></i> icon. |
| **Required field** | If enabled, the editor must supply a value before saving the record. |

![Required field C with an Operating system dropdown](custom-fields-settings-editor.png)

## Supported field types

In the **Field type** field, the available types are:

| Type | Display | Selection |
| --- | --- | --- |
| `text` | Text field | Single-valued |
| `textarea` | Text area (multiple lines) | Single-valued |
| `jsoneditor` | JSON value editor with line numbers, formatting, and validation | Single-valued |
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
| `none` | The field is not displayed. | — |

!> To load options from a codebook, choose **Enumeration** as the [options source](#source-of-options) for `select`, `multiselect`, `radio` or `checkbox`. The old `enumeration` field type is no longer available separately.

## Settings by type

When changing a field type, additional fields that belong only to that type are dynamically displayed in the editor:

| Field type | Additional settings |
| --- | --- |
| `text` | **Maximum text length**, **Text length for warning display**, **Warning text** |
| `select`, `multiselect`, `radio`, `checkbox` | **Options source** (**Static options** or **Enumeration**) |
| `autocomplete` | list of options (editor of type `OPTIONS_SIMPLE`, single-valued rows) |
| `docsIn` | **Website Folder Selection** (specifies the source of the pages for selection) |

### Required field behavior by type

If **Required field** is disabled for types `select`, `docsIn`, `json_group`, `json_doc`, the editor will automatically offer an empty value. For types `radio` and `checkbox`, disabled required field means that the user does not have to select any option.

For type `jsoneditor`, an empty input is governed by the **Required field** setting and a filled input must contain exactly one JSON value: object, array, string, number, `true`, `false` or `null`. An error will block saving in the editor and on the server. The supported syntax, formatting and capacity of database columns are described in the [JSON Editor](../../developer/datatables-editor/customfields.md#json-editor) documentation.

### Source of options

For `select`, `multiselect`, `radio` and `checkbox`, choose an **Options source**.

- **Static options** displays **Options** with **Name** and **Value** columns. Enter the choices directly in the editor.
- **Enumeration** displays **Enumeration link**. Select a codebook and the columns for the display label and stored value.

#### Static options

In the **Options** field, enter the text displayed to the user in the **Name** column and the value to be saved in the **Value** column. Use the **Add** button to add another row, or the trash can icon to remove the option. For example:

| Name | Value |
| --- | --- |
| Slovakia | sk |
| Czechia | cz |
| Austria | at |

#### Enumeration link

When you choose **Enumeration**, set the following values in **Enumeration link**.

- **ID** identifies the codebook type that supplies the options.
- **Name** specifies the column whose text appears in the editor (default `string1`).
- **Value** specifies the column whose value is saved (default `string1`).

You can use any property from the code list: `string1` to `string12`, `decimal1` to `decimal4`, `boolean1` to `boolean4`, `date1` to `date4`, `id`.

### Difference between select/multiselect and radio/checkbox

The types `select` and `radio` allow the selection of exactly one value, but differ in their display:

- **`select`** - will be displayed as a dropdown list
- **`radio`** - displayed as a list of radio buttons, all options are visible at once

The types `multiselect` and `checkbox` allow the selection of multiple values:

- **`multiselect`** - will appear as a drop-down list with multiple selections
- **`checkbox`** - displayed as a list of checkboxes, all options are visible at once

For multi-valued types (`multiselect`, `checkbox`), the selected values are stored in the field separated by `|`.

### Backward compatibility with enumeration type

When you open an existing `enumeration` field, the editor shows it as a `select` field with **Enumeration** as the options source. The next save stores the new type and preserves the codebook configuration.

## Dependent on tab

Use **Dependent on** to limit a rule to particular templates or installations. **All specified conditions must match**, including **Entity ID** on the **Basic** tab. A blank field or a numeric ID of `0` adds no restriction.

| Field | What to enter |
| --- | --- |
| **Dependent on entity** | For web pages (`DocDetails`), enter `sk.iway.iwcm.doc.TemplateDetails`. If you leave both the template ID and group blank, the rule matches any page with an available template. |
| **Dependent on entity ID** | Enter a single template ID, for example `6`. |
| **Template group** | When the dependency is `TemplateDetails`, select a group to apply the rule to all its templates. |
| **Installation name** | For any entity, enter an installation name of up to 128 characters. WebJET trims leading and trailing spaces and stores the name in lowercase. It compares the name with `Constants.getInstallName()` without regard to case. This value can also come from a domain alias. |

In this example, **Operating system** is required only on pages that use a template in the `default` group on the `demo` installation.

1. On **Basic**, select `sk.iway.iwcm.doc.DocDetails` as the entity, leave **Entity ID** blank and enable **Required field**.
2. On the **Dependent on** tab, enter `sk.iway.iwcm.doc.TemplateDetails` in **Dependent on entity**.
3. Select the `default` group and enter `demo` in **Installation name**.

![The default template group and demo installation with the template ID disabled](custom-fields-settings-editor-bonus.png)

Selecting a group disables **Dependent on entity ID**. Entering a template ID disables **Template group**. Clear the current value to switch between them. Changing the dependency to another class clears and hides the group. WebJET skips the rule if the required template or group is unavailable.

For shared entities such as [codebook entries](../../redactor/apps/enumeration/README.md#string-field-types-tab), save installation-specific rules in the common domain.

The page editor loads custom fields when it opens. If you switch templates while editing, WebJET checks the new template’s required fields when you save. Keep those fields visible in the original template as well. For new pages, set an appropriate default template on the folder.

## Setting priority

WebJET uses one matching rule per field letter. Common cases are listed from lowest to highest priority.

1. **Global rule** with no restrictions.
2. **Installation name**.
3. **Entity ID**.
4. **Template dependency** without a template group or ID.
5. **Template group**.
6. **Specific template** by ID.

For combined rules, WebJET compares **Dependent on entity ID → Dependent on entity → Template group → Entity ID → Installation name** in that order. The first condition specified in only one rule gives that rule priority. A template ID therefore takes precedence over a page ID. If two rules specify the same template, the one that also matches a specific page takes precedence.

### Before upgrading

Review existing page rules, especially those that make fields required.

- If a rule specifies both a template and an **Entity ID**, it now applies only to that page when it uses that template. Clear **Entity ID** to cover all pages using the template.
- A `TemplateDetails` dependency without a **Dependent on entity ID** previously had no effect. It now applies to every page with an available template that meets the other conditions.
- WebJET previously ignored **Dependent on entity ID** when the dependency class was blank. The ID must now match the page’s template. Clear it to remove the template restriction.

## Editing and importing rules

Select one or more rows and click **Edit**. Inline cell editing is unavailable. During a bulk edit, each record keeps the values you leave unchanged. If the selected records have different dependency classes, **Revert changes** restores each record’s original class and template group.

In the dialog, clear a field to remove its restriction. You can also clear the field description, tooltip, warning text and text length limits.

When **updating records by import**, WebJET keeps existing values for omitted columns and for restrictions with empty cells. Enter `0` to remove a numeric restriction. For example, to switch from a group to template 6, enter `0` in **Template group** and `6` in **Dependent on entity ID**. A blank group cell would keep the old group and cause a conflict. Use **Edit** to clear the installation name or dependency class.

## Validation

Within a domain, the combination of **Use for entity**, **Custom field**, **Entity ID** and all restrictions on **Dependent on** must be unique. Before saving a bulk edit, WebJET also checks for duplicates among the selected rows.

WebJET rejects a group without a `TemplateDetails` dependency or a group combined with a **Dependent on entity ID**. This also applies to imports, where WebJET reports the affected spreadsheet row.

## Required fields

When you enable **Required field**, the editor marks the field as required and blocks saving until the user supplies a value. For `checkbox`, the user must select at least one option. For `radio`, the user must select exactly one.
