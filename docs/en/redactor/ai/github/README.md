# Import from GitHub

Import selected [assistants](../settings/README.md) and [skills](../skills/README.md) from the shared GitHub catalog into the current domain. Use the same button to add new definitions and update existing ones. Changes on GitHub reach your saved definitions when you import again.

## Importing skills and an assistant for the first time

To create pages in the editor with **DOC-HTML-01 Website Builder**, first select both of its skills. `PageBuilder_1.0` describes the structure of HTML blocks and `Webpages_Management_1.0` describes reading and saving pages and folders. Once both skills are imported, select the assistant in the catalog.

1. Open **AI tools → Skills** and click **Import from GitHub**, the GitHub icon on the right of the toolbar.
2. Review the available items. Click **Preview** to expand the file content below a row. You can preview an item before selecting it.
3. Select the skills and click **Import selected**. The number in parentheses is the selection count. **Select all** selects every item eligible for import.
4. Check each item’s result and close the dialog.
5. Repeat under **AI tools → Assistants**. The skills referenced by the assistant must already exist.
6. Open the imported assistant and verify its provider, model, **Enable use** setting and target fields. Set up the provider API key separately. The assistant appears to users when its usual availability conditions are met.

## Updating existing definitions

Open **Import from GitHub** again. If the dialog is already open, click **Reload** to fetch the current catalog and check existing records again. Update the required skills before their assistants.

| Import type | Meaning |
| --- | --- |
| **New record** | No matching skill or assistant exists in the current domain. Import creates a record. |
| **Update** | A matching record exists. WebJET saves the selected definition on confirmation even if the contents are identical. |
| Error message | Resolve the reported issue and reload the catalog to make the item selectable. |

Skills match by name. Assistants match by name and provider. Matching ignores case. Any other name change, or changing the assistant provider, creates a new record.

![Selected skill update with the file preview expanded](github-skills-update.png)

Compare the preview with your local edits before confirming. An update replaces the **entire instruction text**. For assistants it also replaces settings declared in the file header, such as the model, target fields or activation. Local instructions are overwritten. Omitted settings, the ID, original name capitalization, local token limits and notification address are preserved.

![Assistant update showing its settings and instruction preview](github-assistants-update.png)

Click **Import selected** to see a result for each selected item. Check the **Saved / Failed** counts to see whether all succeeded. Successfully saved rows can no longer be selected in the same view. Unselected items are unchanged and import deletes no records.

![Result of updating the selected skill](github-skills-result.png)

![Result of updating the selected assistant](github-assistants-result.png)

After updating, open the record in the table and review the saved instructions. Test in a new chat to avoid carrying over earlier conversation context.

## Import errors

If an assistant references a missing skill, import shows its name. Import it under **Skills**, then click **Reload** in the assistant import dialog.

![Import blocked for a missing skill and an invalid assistant file](github-missing-skills.png)

| Problem | What to do |
| --- | --- |
| Invalid file or assistant header | Correct the file using the [assistant definition example](#adding-and-editing-files-on-github) and reload the catalog once the file is available on GitHub. |
| Multiple records with the same identity | Check for duplicates in the current domain. Rename them or remove unnecessary records. |
| Folder or file unavailable on GitHub | Verify that the catalog was pushed to the configured branch and that GitHub is reachable. |
| Save failed or outcome uncertain | Inspect the record in the table. Failed saves are not retried automatically. Use **Reload** before trying again. |

## Configuring the catalog source

The JavaScript constant `GITHUB_AI_CATALOG_URL` in [src/main/webapp/admin/v9/views/pages/settings/ai-catalog.js](../../../../../src/main/webapp/admin/v9/views/pages/settings/ai-catalog.js) defines where import looks for files.

```javascript
const GITHUB_AI_CATALOG_URL = 'https://api.github.com/repos/webjetcms/webjetcms/contents/.wj-assistants?ref=feature%2F58870-ai_chat-pridat-podporu-pre-nastroje';
```

The URL uses the GitHub Contents API. `webjetcms/webjetcms` specifies the owner and repository, `.wj-assistants` the catalog root and `ref` the branch or tag. In this example the branch is `feature/58870-ai_chat-pridat-podporu-pre-nastroje` with its slash encoded as `%2F`.

To use another catalog, change those parts of the constant. Import appends `skills` or `assistants` automatically. Configure the source in code. The catalog must be publicly accessible because requests to GitHub carry no credentials.

## Adding and editing files on GitHub

Place new files directly in the corresponding catalog directory of the configured repository and branch. The default layout is shown below.

```text
.wj-assistants/
├── README.md
├── assistants/
│   └── DOC-HTML-01 Website Builder.md
└── skills/
    ├── PageBuilder_1.0.md
    └── Webpages_Management_1.0.md
```

- **Skill.** Create `.wj-assistants/skills/<skill name>.md`. The filename without `.md` becomes the WebJET skill name. The entire file supplies its instructions. A single-line `description` between the opening `---` delimiters fills an empty **Description** field. Existing descriptions are preserved.
- **Assistant.** Create `.wj-assistants/assistants/<filename>.md`. Start with JSON between `---` lines, followed by a blank line and the instructions. Supply nonempty strings for `name`, `provider`, `action`, `className` and `fieldTo`. Preserve the name and provider for updates.

This example adds a chat assistant to quick search. Import the referenced `Webpages_Management_1.0` skill first.

```markdown
---
{
  "name": "Page management",
  "provider": "gemini",
  "model": "gemini-pro-latest",
  "active": true,
  "action": "live_chat",
  "className": "CHAT_SEARCH",
  "fieldTo": "top-search-field"
}
---

When editing pages, follow @skill(Webpages_Management_1.0).
```

Import reads `.md` files directly inside the selected directory. A GitHub listing of 1,000 or more entries is rejected as incomplete. The count includes entries that are not definitions.

To update a definition, edit its original file. To match the same record, keep the skill filename or the assistant header’s `name` and `provider` values.

Publish the changes to GitHub (`commit` and `push`) on the branch named by `ref`. Once available, open **Import from GitHub** in WebJET CMS or click **Reload**. Preview the changes and import the selected items. Import skills before the assistants that use them.
