# Tools

**AI tools → Tools** lists REST operations you can access. Filter by tool name or HTTP method. Open a row to inspect the operation. The catalog is read-only and opening a tool does not run it.

![Tool catalog with names, HTTP methods and REST paths](tools-datatable.png)

1. Find a tool such as `webpages_add` and click its name.
2. On **Basic**, check the description, HTTP method and REST path.
3. On **Input arguments**, review the required fields and example call.
4. On **Expected response**, check which data the tool returns.
5. To assign it, insert a reference to the tool or its group in the [assistant instructions](../settings/README.md#card-instructions) or an assigned [skill](../skills/README.md). Visibility in this list alone does not assign a tool.

![Basic details of the page creation tool](tool-detail.png)

![Example webpages_add arguments with a page title and destination folder](tool-input-example.png)

On **Input arguments**, **Required arguments** includes required nested fields. For example, `webpages_edit` lists `body.editorFields.groupDetails.groupId`.

The assistant edits one page at a time with `webpages_edit`. Each edit must specify page availability (`body.available`) and whether to request publication (`body.editorFields.requestPublish`). If the assistant omits the access group list or the email group list, WebJET keeps that list from the selected revision. An empty array `[]` clears the corresponding list.

**Example Value** shows sample JSON. **Schema** displays an expandable tree of field names, types, descriptions and required markers. Expand an object or array to inspect nested fields. A required field is required within its parent object. An optional parent can be omitted. **JSON** shows the full original schema, including definitions and references. You can inspect **Expected response** the same way.

![Input schema showing required body, title and groupId fields](tool-input-schema.png)

For `webpages_add`, `groupId` and `body.title` are required. The `data`, `navbar` and `publish` fields are optional. WebJET uses the destination folder’s defaults and creates a draft unless publication is requested. The response includes the IDs and save status.

![Response schema with page ID, version ID and publication status](tool-output-schema.png)

**Configuration** tools send the assistant ordinary and custom variable values, for example `smtpPort`. If a value is encrypted or WebJET considers its name sensitive, the tool omits `value`, `displayValue` and `oldValue`. It checks name fragments such as `pass`, `heslo`, `secret`, `key` or `token`. When asked whether `smtpPassword` is configured, the assistant receives `redacted: true` and can use `configured` to see whether the running application has a nonempty password.

Restarting the CMS through administration or `server_maintenance_restart` requires **Server restart** permission (`modRestart`). Assign the tool on its own or with the **Configuration** group.

Turn on **Group by REST controller** to see each controller filename and its number of available endpoints. **REST path prefix** shows their common prefix, for example `/admin/rest/settings/configuration` for `ConfigurationController.java`. **Description** explains which data the controller manages. Click the filename to open **Endpoint**. Search by tool name, HTTP method or REST path. Choosing another operation updates the preview in the same window.
