# Tools

On the **AI Tools → Tools** page, you can see the REST operations you have access to. You can filter the list by tool name or HTTP method, for example. It is used to view available operations; opening the detail does not launch the tool, and tools are not created or edited in this list.

![Tools catalog with names, HTTP methods and REST paths](tools-datatable.png)

1. Search for a tool, for example `webpages_add`, and click on its name.
2. On the **Basic** tab, check the description, HTTP method, and REST path.
3. On the **Input Arguments** tab, see the required data and an example call.
4. On the **Expected Response** tab, verify what data the tool returns.
5. If the assistant is to use it, include a link to the tool or its group in the [assistant instructions](../settings/README.md#card---instructions) or in the associated [skill](../skills/README.md). Visibility in the catalog alone does not assign the tool to the assistant.

![Basic information about the page builder](tool-detail.png)

![Example of webpages_add tool arguments with page name and target folder](tool-input-example.png)

On the **Input Arguments** tab, the **Required Arguments** list also lists required nested fields. For the `webpages_edit` tool, you will also find `body.editorFields.groupDetails.groupId` among them.

When listing pages via `webpages_get_all` and searching via `webpages_find_by_columns`, the assistant receives for each page its ID, folder ID, title, virtual path and availability information. If it needs perex, HTML content or editor settings, it loads the page detail via `webpages_get_one`.

If you can edit pages in folder `/Web/Novinky`, but you can only see folder `/Web` in the tree, the assistant will still find them when extracting from `/Web`. The `webpages_get_all` tool with parameter `recursive=true` will only include pages from subfolders that you have access to.

When listing folders via `groups_get_all`, the assistant receives the name and full path of the folder along with the ID of the folder, parent folder, main page, and template. It loads the full folder settings via `groups_get_one` before editing.

When [scheduling a folder change](../../webpages/group.md#publishing-tab) the assistant sets `editorFields.publishPlan=true` and in `editorFields.publishDate` enters the future deadline in milliseconds from the beginning of the Unix epoch or in ISO 8601 format. If the deadline is missing, has already passed, or is about creating or duplicating a folder, WebJET rejects the request (HTTP 400). When editing in bulk via `groups_handle_editor`, it checks the schedules of all lines before the first write.

If WebJET automatically creates a main page when creating a folder, the `groups_add` tool returns its ID in the `defaultDocId` and `editorFields.defaultDocDetails.docId` fields. This allows the assistant to edit the created page without adding another one. The page ID is also received when the folder is waiting for approval.

The assistant edits each page separately via `webpages_edit`. For each edit, he must specify the page availability (`body.available`) and the publishing request (`body.editorFields.requestPublish`). If he omits the access or email group list, WebJET will keep the corresponding list from the version being edited. An empty field `[]` will cancel all assignments in that list.

When scheduling publishing, the assistant sets `body.editorFields.requestPublish=true` and `body.editorFields.publishAfterStart=true`. The new date is entered in `body.publishStart` in milliseconds since the beginning of the Unix epoch. If the date is omitted, WebJET uses the date from the version being edited. If the date is missing or not in the future, WebJET rejects the edit (HTTP 400) and does not change the page.

After saving, the assistant will receive the status of the edited version. If the page is awaiting approval, they will also receive a notification with the names of the approvers. Even with a set publication date, this version can only be published after approval.

With history disabled, the assistant will save a regular edit to an existing page directly (`requestPublish=true`) without further confirmation and will keep it available. If you explicitly request a working version or do not want to publish the change, the assistant will explain the limitation and wait for your consent to save directly. In this mode, WebJET will refuse to save a working version (`requestPublish=false`) with an HTTP 400 error.

When [scheduled publishing with protected files](../../webpages/planned-publishing.md) WebJET will refuse to save the planned change as a draft (HTTP 409). The original plan will remain in effect. Website Builder will ask you if it should prepare a separate draft from the current page.

**AI can only move pages and folders to the trash.** If history is disabled (`historyDisabled=true`), the trash is unavailable, or the item is already in it, WebJET will reject deletion via AI (HTTP 409). Permanent deletion and removal of the linked copy from the folder list should be performed in the administration.

Before deleting, Website Builder should check the preview via `webpages_get_deletion_preview` or `groups_get_deletion_preview`. The preview only lists mirrored items outside the selection. If you select both the Slovak and English versions of the mirrored page, the first deletion may move both versions to the trash. The assistant should verify the current status and skip the moved items before calling again.

When deleting a folder via `groups_delete` or `groups_handle_editor` with action `remove`, WebJET verifies permissions based on the current location of the folder. The assistant does not need to provide the parent folder ID (`parentGroupId`).

If the deletion requires approval, the `webpages_delete` and `groups_delete` tools will return a request notification in the `notify` field. Website Builder should then indicate that the deletion is pending approval. Until then, the page can remain publicly accessible.

When [recovering from trash](../../webpages/recover.md) the `webpages_action` (action `recoverDoc`) and `groups_action` (action `recoverGroup`) tools return a list of recovered IDs in the `recoveredIds` field and failed IDs in the `failedIds` field. If only part of the selection is recovered or the result cannot be verified, the AI chat stops further writes within the same request. The assistant can verify the status of the items by reading.

The **Sample Value** option shows a sample JSON data. The **Schema** option shows an expandable structure with field names, types, descriptions, and mandatory field markings. Expand an object or list to see its nested fields. The mandatory marking applies within the parent object; if that object is optional, you don't need to send it. The **JSON** option shows the full original schema, including definitions and references. You can also examine the structure in the **Expected Response** tab.

![Input schema with required fields body, title and groupId](tool-input-schema.png)

For `webpages_add`, `groupId` and `body.title` are required. The fields `data`, `navbar`, `tempId` and `publish` are optional. Via `body.tempId` you can select a template available in the target folder. If the folder enforces its own template, WebJET will use that template. It will create a working version without requiring publishing. The response contains identifiers and the save status.

![Response schema with page ID, version ID, and publish status](tool-output-schema.png)

The tools in the **Configuration** group send the values of common and custom variables to the assistant, for example `smtpPort`. For an encrypted value or a name that WebJET evaluates as sensitive, the tool skips the fields `value`, `displayValue` and `oldValue`. It checks the name by parts of words, for example `pass`, `heslo`, `secret`, `key` or `token`. When asked if `smtpPassword` is set, the assistant receives `redacted: true` and in the field `configured` it checks if the password in the running application has a non-empty value.

Restarting the CMS via administration and the `server_maintenance_restart` tool requires the **Restart server** right (`modRestart`). You can assign the tool to the assistant separately or together with the **Configuration** group.

The **Group by REST controller** toggle shows the file name of each controller and the number of its available endpoints. The **REST path prefix** column shows the common part of their paths, for example `/admin/rest/settings/configuration` for `ConfigurationController.java`. In the **Description** column, you can read what data the controller manages. Clicking on the file name opens the **Endpoint** menu. You can search for an operation by tool name, HTTP method, or REST path. Selecting a different operation in the same window changes the view.
