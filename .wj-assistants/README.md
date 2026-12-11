# WebJET AI catalog

The **Import from GitHub** button in AI assistants and Skills loads the direct `.md` files from the corresponding directory. Import is explicit: preview the files, select their checkboxes, then choose **Create/update selected**. Import referenced skills before assistants that use them.

The source is configured by `GITHUB_AI_CATALOG_URL` in `src/main/webapp/admin/v9/views/pages/settings/ai-catalog.js`. It currently points to the feature branch `feature/58870-ai_chat-pridat-podporu-pre-nastroje` in `webjetcms/webjetcms`. Files must be committed and pushed before GitHub can serve them. Requests are public and do not send WebJET credentials to GitHub.

## Skills

Put each skill in `skills/<database name>.md`. The filename without `.md` is its name in WebJET, and the complete UTF-8 file is its instructions. Existing Markdown/YAML frontmatter remains part of those instructions. To help assistants choose a skill, add a single plain-text `description` line of up to 512 characters in the opening frontmatter. Import fills an empty description and preserves an existing local description. Names are matched without case sensitivity in the current domain.

## Assistants

Put each assistant in `assistants/<descriptive name>.md`. Begin with a JSON configuration object between `---` lines, followed by a blank line and the instruction body:

````markdown
---
{
  "name": "Example assistant",
  "provider": "gemini",
  "model": "gemini-pro-latest",
  "action": "live_chat",
  "className": "sk.iway.iwcm.doc.DocDetails",
  "fieldFrom": "data",
  "fieldTo": "data",
  "active": true
}
---

Your instructions, in Markdown, JSON, or another plain-text format.
````

Required metadata: `name`, `provider`, `action`, `className`, and `fieldTo` (nonempty strings).

Optional string fields: `description`, `icon`, `groupName`, `fieldFrom`, `model`, and `userPromptLabel`. Optional boolean fields: `active`, `keepHtml`, `useStreaming`, `useTemporal`, and `userPromptEnabled`. Use an empty string to explicitly clear an optional text value. Unknown properties are rejected. The instruction body is preserved; its own JSON properties or Markdown frontmatter are not configuration.

Assistants are matched by name and provider without case sensitivity in the current domain. Changing either identity beyond capitalization creates a separate assistant. Updates preserve the stored name's capitalization and replace instructions and declared settings, while retaining undeclared settings, local token limits, and notification addresses. Skill updates also preserve the stored name, and skill references resolve without case sensitivity. Multiple matching records block the import until the ambiguity is resolved. IDs, domain IDs, usage counters, notification markers, and timestamps are not catalog metadata. Normal WebJET validation, permissions, cache refresh, and token-usage lifecycle rules apply.

The importer reports results per selected file. Failed or uncertain saves are not retried automatically; inspect the record and reload the catalog before retrying. No catalog file deletes a record.
