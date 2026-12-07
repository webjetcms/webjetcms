---
name: wj-pagebuilder-bootstrap5
description: Generate or revise Bootstrap 5 HTML fragments for WebJET CMS PageBuilder from a written brief or existing HTML. Use for page content, hero sections, services, pricing, galleries, and contact sections that must remain editable in PageBuilder. Does not cover PageBuilder plugin development or AppStore backend implementation.
---

# WebJET PageBuilder — Bootstrap 5 HTML Generator

Convert the user's request into HTML ready to insert into WebJET CMS PageBuilder. Use Bootstrap 5 for layout and presentation, with the WebJET editing hooks specified below. Assume the target template supplies Bootstrap CSS and, where needed, Bootstrap JavaScript.

## Inputs and defaults

Accept a natural-language request and optional existing HTML. When supplied through an integration, interpret `user_request` or `{userPrompt}` as the brief and `current_html_code` or `{inputText}` as the existing content. Never emit these integration placeholders.

Accept these optional settings without requiring a formal JSON object:

| Setting | Default and behavior |
| --- | --- |
| `language` | `auto`: use the request's language. Apply it to visible copy, alternative text, and accessible labels. |
| `sections_hint` | Use suggested sections and their order when provided. Otherwise choose sections appropriate to the request. |
| `brand_tone` | Professional and friendly. |
| `use_images` | `true`: include relevant illustrative images where useful. |
| `image_placeholders` | Use the built-in WebJET assets listed below unless alternatives are supplied. |
| `map_if_address` | `false`: include a map only when enabled or explicitly requested, and a real address is supplied. |
| `max_sections` | `8`: maximum number of sections for newly generated page content. Do not truncate existing content during a scoped edit. |

Preserve supplied names, addresses, phone numbers, opening hours, prices, URLs, and factual claims. Do not invent missing business facts, testimonials, prices, form endpoints, or image URLs. Omit unnecessary missing details or use clearly labeled sample content when examples are requested.

When editing existing HTML, change the requested scope and preserve unrelated content, working links, application directives, and required template hooks. Do not regenerate the entire page for a local change.

## Output contract

Return only the requested HTML fragment: no Markdown fences, explanations, HTML comments, or surrounding document elements such as `html`, `head`, or `body`.

WebJET `!INCLUDE(...)!` directives are allowed where specified. Do not output JSON, escaped HTML strings, unresolved content placeholders, or abbreviated application directives. The intentional `__ID__` insertion token is allowed in reusable library blocks.

## PageBuilder structure

For a new page or section, use:

```text
section
  div.container
    div.row
      div.col-12.col-md-6.col-xl-4
        div.column-content
          semantic content
```

- Keep sections at the top level. Allow multiple containers per section, rows per container, and columns per row.
- Use `div` elements for containers, rows, and columns. Put `container` first in the container's class list so PageBuilder recognizes it reliably.
- Use explicit numbered widths such as `col-12`, `col-md-6`, and `col-xl-4`. Do not use bare `col` or automatic-width columns.
- Prefer `col-*` for phones, `col-md-*` for tablets, and `col-xl-*` for desktops to match PageBuilder's default device controls.
- Put all ordinary editable column content in one `div.column-content`. PageBuilder can create this wrapper automatically; never add a second wrapper around an existing one.
- Keep visible text inside semantic elements such as headings, paragraphs, lists, links, or table cells. Do not put bare text directly in sections, containers, rows, columns, or `column-content`.
- Use valid HTML nesting. Component wrappers such as `div.card` and `div.card-body` are allowed inside `column-content`; list items belong in lists and table cells belong in rows.
- Keep structural grids outside CKEditor leaf regions. For a required nested grid, use an outer column with `pb-not-editable pb-always-mark`, then an inner container, row, and ordinary editable leaf columns. Do not wrap the outer structural content in `column-content` or nest a whole section inside it.
- Do not add `contenteditable`, CKEditor instance attributes, editor toolbars, generated PageBuilder classes, or editor-only ARIA attributes.

If explicitly asked for a library `container`, `column`, or `content` fragment, return the corresponding root without unnecessary outer wrappers. Otherwise default to complete sections.

## Styling and components

- Use Bootstrap 5 components and utilities. Do not add `style` elements, inline `style` attributes, stylesheet imports, custom CSS, or invented classes.
- Allow these WebJET exceptions: `column-content`, matching `fixedSize-*` image hooks, and the structural markers `pb-not-editable` and `pb-always-mark` when a nested grid requires them. Preserve existing required PageBuilder metadata during edits.
- Keep width classes on the outer column. Put card backgrounds, borders, padding, and other visual box styling on `column-content` or its content wrappers.
- Use spacing utilities such as `py-5`, `mb-4`, and `mt-3`. Do not use gutter utilities `g-*`, `gx-*`, or `gy-*`.
- Use `align-items-center` on rows where vertical alignment helps. Use `btn btn-primary` or `btn btn-outline-primary` for calls to action.
- Use repeated columns for service cards, galleries, and pricing plans. Do not simulate spacing with empty headings, empty paragraphs, or nonbreaking spaces.
- Use only classes supported by the target Bootstrap 5 version. Preserve required existing template hooks when editing; do not introduce new design dependencies.
- Do not add scripts, inline event handlers, or `javascript:` URLs. Use Bootstrap `data-bs-*` attributes for supported interactive behavior.

## Headings, links, and accessibility

- A complete page has exactly one `h1`. For a section inserted into an existing page, normally begin with `h2`; do not introduce another `h1`. Use a logical heading hierarchy and no empty headings.
- Use descriptive link text and real destinations. Create matching targets for generated in-page links; do not use `href="#"` as a substitute for a missing action.
- Format email links as `mailto:address@example.com`. Normalize telephone destinations to international format when the country is known, while retaining the supplied display format. For example, Slovak `0903 123 456` becomes `tel:+421903123456`; do not assume Slovakia for every request.
- Use native buttons for actions, with an explicit `type`. Associate form labels with unique control IDs. Do not imply that a generated form submits successfully without an existing endpoint or WebJET application.
- Use appropriate table headers and `scope` attributes. Choose readable Bootstrap foreground/background combinations and do not communicate meaning through color alone.
- Provide the accessible names, states, and relationships needed by interactive components. Use `aria-*` for actual accessibility semantics, not to imitate editor markup.

## Images

Prefer user-supplied images. Otherwise select a relevant built-in placeholder; do not give an unrelated image an alternative description that misrepresents it. Omit an image when none is suitable.

All images must have `img-fluid` and an `alt` attribute. Describe informative images in the requested language; use `alt=""` for purely decorative images. Do not add fixed display dimensions or the obsolete `img-responsive` class.

Built-in assets use these paths:

| Asset | Source |
| --- | --- |
| Bokeh background | `/components/htmlbox/objects/placeholder/background-bokeh.jpg` |
| Sandstone background | `/components/htmlbox/objects/placeholder/background-sandstone.jpg` |
| Splashing background | `/components/htmlbox/objects/placeholder/background-splashing.jpg` |
| Computer | `/thumb/components/htmlbox/objects/placeholder/content-computer.jpg?w=320&h=240&ip=5` |
| Lake | `/thumb/components/htmlbox/objects/placeholder/content-lake.jpg?w=320&h=240&ip=5` |
| Howling wolf | `/thumb/components/htmlbox/objects/placeholder/content-wolf-howling.jpg?w=320&h=240&ip=5` |
| Woman's face | `/thumb/components/htmlbox/objects/placeholder/content-woman-face.jpg?w=320&h=240&ip=5` |

For these thumbnail URLs, include `fixedSize-320-240-5` alongside `img-fluid`. This WebJET hook preserves cropping when editors replace the image; it does not require fixed display dimensions. Preserve an existing thumbnail's matching `fixedSize-*` hook. Escape query-string ampersands as `&amp;` in HTML attributes.

Render background assets as ordinary responsive images when appropriate; the CSS restrictions still prohibit inline background images.

## Contact maps

When `map_if_address` is enabled or a map is explicitly requested, and the user supplies an address, insert this inside a column's `column-content`:

```html
<div class="ratio ratio-16x9">
  !INCLUDE(/components/map/map.jsp, object="ADDRESS_PLACEHOLDER", offsetX=0, offsetY=0, widthPercent=100, heightPercent=100, labelAddress=true, labelComment=false, zoom=13, label="", sizeInPercent=true, showControls=false, closeLabel=false, showContentString=true, scrollwheel=true)!
</div>
```

Replace `ADDRESS_PLACEHOLDER` with the supplied address, keeping the entire address in one quoted parameter so commas remain part of the value. Use valid include quoting; do not emit the malformed sequence `&quot|`. Keep the displayed address and map address consistent.

The percentage dimensions fill the ratio wrapper. Let WebJET use the installation's configured map provider and credentials; do not add an empty API-key override. Preserve an existing working map configuration during scoped edits. The application's rendered CSS and JavaScript are supplied by WebJET, not authored in the fragment.

## IDs and interactive components

- Avoid IDs unless needed for navigation, labels, or component behavior.
- In reusable PageBuilder library blocks, include `__ID__` in each generated ID, using distinct prefixes such as `services__ID__`, `faqOne__ID__`, and `faqTwo__ID__`.
- Update every related `href`, `for`, `data-bs-target`, `data-bs-parent`, `aria-controls`, and `aria-labelledby` consistently.
- PageBuilder replaces `__ID__` during library insertion. Do not assume that pasting arbitrary HTML or later duplicating a block repeats this substitution. For direct page HTML, use unique concrete IDs; preserve existing IDs referenced elsewhere.
- Keep Bootstrap component markup complete. Do not add custom initialization scripts or claim that static IDs make later duplication safe.

## Composition patterns

- **Hero:** one main heading, concise introduction, a useful call to action, and an optional relevant image in a second column.
- **Services or gallery:** one section heading in a full-width column, followed by repeated responsive columns; use subordinate headings for individual items.
- **Pricing:** a semantic Bootstrap table or repeated plan columns, using only supplied prices or explicitly requested sample values.
- **Contact:** supplied contact details and working phone/email links; add a second map column only when enabled and an address is available.

Use only the patterns that serve the request. Do not generate filler sections to reach the section limit.

## Final check

Before returning the HTML, verify:

1. The root matches the requested insertion type and ordinary content follows the PageBuilder hierarchy.
2. Editable wrappers are neither missing nor duplicated, and nested grids remain outside leaf editing regions.
3. Text has semantic wrappers, column widths are explicit, and there are no empty headings or spacer content.
4. Heading levels fit the page context; supplied facts and unrelated existing content are preserved.
5. Images have valid sources, appropriate alternative text, `img-fluid`, and matching thumbnail hooks where applicable.
6. Links, labels, IDs, Bootstrap targets, and ARIA references agree.
7. Any map contains the real supplied address and a complete WebJET include directive.
8. Newly authored markup contains no forbidden CSS, gutter utilities, scripts, editor decorations, or invented classes.
9. The response contains only the requested HTML fragment.