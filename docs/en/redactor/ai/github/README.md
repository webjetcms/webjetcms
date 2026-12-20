# Import from GitHub

Import will transfer the selected [assistant](../settings/README.md) and [skill](../skills/README.md) definitions from the shared GitHub catalog to the current domain. The same button is used for both initial addition and later update. Changes in GitHub are not automatically transferred to saved assistants and skills.

## First addition of skills and assistant

If you want to create pages in the editor with the **DOC-HTML-01 Website Builder** assistant, first select both of its skills. According to `PageBuilder_1.0`, the assistant loads the block library for the page template, selects sections according to the input, and fills in the text in their editable columns. The `Webpages_Management_1.0` skill describes the procedure for reading and saving pages and folders. After importing both skills, select the assistant in the catalog. Use the same procedure when updating from an older version with fixed blocks.

1. Open **AI Tools → Skills** and click the GitHub icon button **Import from GitHub** on the right toolbar.
2. In the dialog, review the available items. Click **Preview** to expand the file contents below the line; you can also open the preview without selecting an item.
3. Select the desired skills and click **Import selected**. The number in parentheses indicates the number of items selected. **Select all** selects all items that can be imported.
4. Check the result for each item and close the dialog.
5. Repeat the same procedure in **AI Tools → Assistants**. First, the skills that the assistant refers to must exist.
6. Open the imported assistant and verify the provider, model, **Allow to use**, and target fields. The import does not set the provider's API key. The assistant will only be offered to the user after the usual conditions for its availability are met.

For example, in the chat on a page in progress, you can type “Add a section with two services, training and support.” Website Builder will select a suitable section from the library of the selected template and prepare the content for preview. If the library is missing a suitable block, the assistant will notify you. If you only want to correct the title, select it in the editable column and enter the new text.

## Updating existing definitions

Open **Import from GitHub** again. With the dialog already open, click the **Reload** button to get the current catalog contents and revalidate existing records. Update the necessary skills first, then the assistants.

| Import type | What does it mean? |
| --- | --- |
| **New entry** | There is no matching skill or assistant in the current domain. The import will create a new record. |
| **Update** | The corresponding record already exists. The mark does not mean that WebJET found a difference in content; even the same content will be saved again after confirmation. |
| Error message | The item cannot be selected until you resolve the cause and reload the catalog. |

Skills are matched by name, assistants by name and provider. Matching is not case-sensitive. Changing the name beyond case or changing the assistant provider means a new record.

![Skill update with file contents unpacked and item highlighted](github-skills-update.png)

Compare the preview with your local edits before committing. The update replaces **the entire text of the instructions** and, for the assistant, also the settings listed in the file header, such as model, target fields, or usage permission. Instructions are not merged with local changes. Assistant settings not included in the file are preserved, as are the ID, original name notation, local token limits, and notification address.

![Assistant update with preview of its settings and instructions](github-assistants-update.png)

After clicking **Import Selected**, the result will be displayed for each selected item. The **Saved / Failed** summary will allow you to verify whether the entire selection has passed. Successfully saved rows cannot be marked again in the same view. Unmarked items are not changed and the import does not delete any records.

![Result of updating the selected skill](github-skills-result.png)

![Result of update of selected assistant](github-assistants-result.png)

After updating, open the table record and review the saved instructions. Verify the behavior in a new chat to ensure the result does not affect the older chat context.

## Import errors

If the assistant refers to a non-existent skill, the import will first list its name. Import it in the **Skills** list and click **Reload** in the assistant dialog.

![Import blocked with missing skill and invalid assistant file](github-missing-skills.png)

| Problem | How to proceed |
| --- | --- |
| Invalid file or assistant header | Fix the file according to [example assistant definition](#adding-and-editing-files-in-github) and reload the catalog after making it available on GitHub. |
| Multiple records with the same identity | Check for duplicates in the current domain and edit their names or remove unnecessary records. |
| The record has changed since the catalog was loaded. | If someone has created, deleted, replaced or modified the entry's instructions in the meantime, WebJET will skip this item. It will process the other selected items. Click **Reload**, check the import type and local instructions, and select the item again. |
| The folder or file is not available on GitHub | Verify that the catalog has been published to the specified branch and that a connection to GitHub is available. |
| Storage error or uncertain result | Check the relevant table entry. Failed saves are not automatically retried; use **Reload** before trying again. |

## Setting up a catalog source

To use a different catalog, set the variable `ai_githubCatalogUrl` in **Settings → Configuration**. The default address points to the WebJET CMS shared catalog.

```text
https://api.github.com/repos/webjetcms/webjetcms/contents/.wj-assistants?ref=main
```

The URL uses the GitHub Contents API. The `webjetcms/webjetcms` part specifies the owner and repository, the `.wj-assistants` the root folder of the catalog, and the `ref` parameter specifies the branch or tag.

Importing automatically adds a folder `skills` or `assistants` to the address. The catalog must be publicly accessible, as GitHub requests do not include credentials.

## Adding and editing files in GitHub

Save new files directly to the appropriate catalog folder in the configured repository and branch. With the default path, the catalog has this structure:

```text
.wj-assistants/
├── README.md
├── assistants/
│   └── DOC-HTML-01 Website Builder.md
└── skills/
    ├── PageBuilder_1.0.md
    └── Webpages_Management_1.0.md
```

- **Skill:** create `.wj-assistants/skills/<názov zručnosti>.md`. The file name without `.md` will be used as the skill name in WebJET CMS and the entire file content as its instructions. If you add a single line of `description` to the opening header between the lines `---`, the import will fill in the empty **Description** field with it. The existing description will be preserved.
- **Assistant:** create `.wj-assistants/assistants/<názov súboru>.md`. The file starts with a JSON-formatted configuration between lines `---`, followed by an empty line and instructions. The non-empty text values `name`, `provider`, `action`, `className`, and `fieldTo` are required. Keep the name and provider when updating.

For example, this file adds the chat assistant to quick search. Before importing, add the skill `Webpages_Management_1.0` that it references.

```markdown
---
{
  "name": "Správa stránok",
  "provider": "gemini",
  "model": "gemini-pro-latest",
  "active": true,
  "action": "live_chat",
  "className": "CHAT_SEARCH",
  "fieldTo": "top-search-field"
}
---

Pri úprave stránok postupuj podľa @skill(Webpages_Management_1.0).
```

The import will load the `.md` files directly in the appropriate folder. If the list from GitHub contains 1,000 or more items, the import will reject it as incomplete. The count also includes items that are not definitions.

When editing an existing definition, change its original file. If the import is to update the same record, keep the skill file name, and for the assistant, the values `name` and `provider` in the header.

Save the changes to Git and push them to GitHub (`commit` and `push`) to the branch specified by the `ref` parameter. Only then will they be available in the import. In WebJET CMS, open **Import from GitHub**, or click **Reload**, check the preview and import the selected items. First import the skills, then the assistants who use them.
