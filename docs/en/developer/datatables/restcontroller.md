# DatatableRestControllerV2.java

The Java class [DatatableRestControllerV2](../../../../src/main/java/sk/iway/iwcm/system/datatable/DatatableRestControllerV2.java) encapsulates communication with the [datatable](README.md) and the [editor](../datatables-editor/README.md).

## Basic implementation

When implementing a specific REST service, it is necessary to extend DatatableRestControllerV2. In the **ideal case of using Spring DATA repositories**, the implementation Java class might look like this:

```java
package sk.iway.iwcm.components.redirects;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import sk.iway.iwcm.system.datatable.Datatable;
import sk.iway.iwcm.system.datatable.DatatableRestControllerV2;


@RestController
@Datatable
@RequestMapping(value = "/admin/rest/settings/redirect")
@PreAuthorize(value = "@WebjetSecurityService.hasPermission('cmp_redirects')")
public class RedirectRestController extends DatatableRestControllerV2<RedirectBean, Long> {

    @Autowired
    public RedirectRestController(RedirectsRepository redirectsRepository) {
        super(redirectsRepository, RedirectBean.class);
    }
}
```

The important thing is the constructor, which passes the Spring DATA repository ```RedirectsRepository``` and the entity class that will be used when creating a new record. This also sets the values ​​when creating a new record. The annotation ```@Datatable``` ensures correct processing of error messages and the annotation ```PreAuthorize``` is used to check permissions:

```java
@Datatable
@PreAuthorize(value = "@WebjetSecurityService.hasPermission('cmp_redirects')")
```

!>**Warning:** The `@PreAuthorize` annotation on a controller class only protects methods declared in that class. For a method inherited from a base class, Spring Security looks for the annotation from the class that declares the method, towards its ancestors, not in the subclass. If you are adding a REST method (`@GetMapping`, `@PostMapping` …) to a base class that is inherited by controllers with different rights, annotate it directly on the method. The methods in `DatatableRestControllerV2` do the same:

```java
@PreAuthorize(value = "@WebjetSecurityService.checkAccessAllowedOnController(this)")
@PostMapping("/preview/")
public String preview(@RequestBody DocDetails entity, HttpServletRequest request) {
```

The `checkAccessAllowedOnController` method verifies the permission from the `@PreAuthorize` annotation on the class of a particular controller and its method `checkAccessAllowed`. If the controller has neither, it grants access to every administrator. Every controller derived from `DatatableRestControllerV2` therefore needs `@PreAuthorize` on the class, even if it is used only by a nested table on a page protected by another controller. The second option is a custom method `checkAccessAllowed`. The `InheritedHandlerPreAuthorizeTest` test finds controllers without permission and methods of controllers with the annotation on the class that have not been checked for permissions.

!>**Warning:** Spring DATA entity must have PK ```Long id``` (not e.g. ```adminlogId``` and similar), if the column in the database is called differently, it is necessary to set the column name:

```java
@Id
@GeneratedValue(strategy=GenerationType.IDENTITY, generator="S_adminlog_notify")
@Column(name = "adminlog_notify_id")
@DataTableColumn(inputType = DataTableColumnType.ID)
private Long id;
```

!>**Warning:** in the data entity **YOU MUST NOT use primitive types** like ```int```, ```long``` but objects ```Integer```, ```Long```, otherwise the search will not work. This is used by ExampleMatcher, which does not insert NULL objects into the DB query. However, it cannot use NULL for primitive types, it sets them to the value 0 and then adds the conditions to ```WHERE```.

A comprehensive demonstration including checking permissions, deleting files, and performing a special action:

```java
package sk.iway.iwcm.components.gallery;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.validation.Errors;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import sk.iway.iwcm.Identity;
import sk.iway.iwcm.admin.upload.UploadService;
import sk.iway.iwcm.common.ImageTools;
import sk.iway.iwcm.i18n.Prop;
import sk.iway.iwcm.system.datatable.Datatable;
import sk.iway.iwcm.system.datatable.DatatableRestControllerV2;
import sk.iway.iwcm.users.UsersDB;

import jakarta.servlet.http.HttpServletRequest;

/**
 * GalleryRestController
 */
@RestController
@Datatable
@RequestMapping(value = "/admin/rest/components/gallery")
@PreAuthorize(value = "@WebjetSecurityService.hasPermission('menuGallery')")
public class GalleryRestController extends DatatableRestControllerV2<GalleryEntity, Long> {

    private final HttpServletRequest request;

    @Autowired
    public GalleryRestController(GalleryRepository galleryRepository, HttpServletRequest request) {
        super(galleryRepository);
        this.request = request;
    }

    /**
     * Metoda na kontrolu prav pouzivatela
     *
     * @param request
     * @return
     */
    @Override
    public boolean checkAccessAllowed(HttpServletRequest request) {
        Identity currentUser = UsersDB.getCurrentUser(request);
        return currentUser.isEnabledItem("menuGallery");
    }


    /**
     * Prikladova metoda na validaciu dat odoslanych z datatables editora.
     * Metoda je volana pre kazdy odoslaby objekt.
     * Chyby pridava do error objeku pomocou {@link Errors}.rejectValue
     *
     * @param request
     * @param user
     * @param errors
     * @param id
     * @param entity
     */
    @Override
    public void validateEditor(HttpServletRequest request, DatatableRequest<Long, GalleryEntity> target, Identity user, Errors errors, Long id, GalleryEntity entity) {
        if (!user.isFolderWritable(entity.getImagePath())) {
            //objekt errorField je nase T, v tomto pripade GalleryEntity, setuje sa presna property kde sa ma error vypisat
            errors.rejectValue("errorField.imagePath", null, Prop.getInstance(request).getText("user.rights.no_folder_rights"));
            //pre globalnu chybu (netykajucu sa konkretneho fieldu) je mozne pouzit kod:
            //((BindingResult)errors).addError(new ObjectError("global", Prop.getInstance(request).getText("datatable.error.fieldErrorMessage")));
        }
    }

    /**
     * Vykonanie akcie otocenia obrazka
     */
    @Override
    public boolean processAction(GalleryEntity entity, String action) {
        String imageUrl = entity.getImagePath() + "/" + entity.getImageName();
        int status = -1;

        if ("rotate".equals(action)) {
            status = ImageTools.rotateImage(imageUrl, 90);
        }

        return status == 0;
    }

    /**
     * Pri zmazani entity z DB je potrebne zmazat aj subory z disku
     */
    public boolean beforeDelete(GalleryEntity entity) {
        UploadService uploadService = new UploadService(entity.getImagePath() + "/" + entity.getImageName(), request);
        return uploadService.processDelete();
    }
}
```

## AI_TOOLS

Annotate a controller with `@AiTool` to expose its REST operations in the AI tool catalog. The catalog reads inherited and custom Spring MVC mappings. Methods such as `afterSave` still run as part of the editor lifecycle.

`ConfigurationController` exposes configuration variables to users with `menuConfig` permission and checks access to individual variables on every call.

`WebpagesRestController` and `GroupsRestController` expose page and folder management to users with `menuWebpages` permission. Assign them with `@group(sk.iway.iwcm.editor.rest.WebpagesRestController)` and `@group(sk.iway.iwcm.editor.rest.GroupsRestController)`. The tools use the existing REST operations, including permission checks and saves through the editor.

To check whether a page or folder exists, assign `@tool(webpages_exists)` or `@tool(groups_exists)`. Both also belong to their controller groups. With `{"id":42}` the tool returns `true` only when the user can access the record. A missing or inaccessible record or a nonpositive ID returns `false`.

To create a page, `webpages_add` requires only a destination `groupId` and `body.title`. WebJET loads folder defaults, applies optional `body.data`, `body.navbar` and `body.publish` from the request and saves through the editor. The response includes the page ID (`id`), its publication status (`publicationStatus`) and, when a version is saved to history, its `historyId`.

When filtering by template (`tempId`) or user group (`userGroupId`), `groups_get_all` returns folders the user can edit in the current domain. Supply `groupId` as well to list only that folder’s immediate children.

Before editing, load the complete record with `webpages_get_one` or `groups_get_one` and retain its `editorFields`. Page lists can omit HTML. For `webpages_get_one`, `webpages_edit` and `groups_handle_editor`, the full JSON response, including HTML and editor fields, is limited to 512 KiB. For folder edits, this limit applies to the entire batch. The catalog omits totals and row reordering. For folders it also omits generic column searches that require a JPA repository.

```java
import sk.iway.iwcm.components.ai.tools.AiTool;

@RestController
@RequestMapping("/admin/rest/settings/configuration")
@PreAuthorize("@WebjetSecurityService.hasPermission('menuConfig')")
@Datatable(clientSidePaging = true)
@AiTool(description = "components.ai.tools.configuration.context",
    exclude = {"findByColumns", "action", "getSum", "rowReorder"})
public class ConfigurationController extends DatatableRestControllerV2<ConfDetailsDto, Long> {
    // ...
}
```

`@AiTool` includes write operations by default. `readOnly = true` restricts both listing and calling to HTTP GET. In either mode, `exclude = {"findByColumns"}` removes all mappings for the specified Java method, including inherited mappings. Custom mappings without an explicit HTTP method use GET, or POST in full mode if they accept a request body.

If the controller returns a complete list and does not support `page` and `size`, set `@Datatable(clientSidePaging = true)`. The configuration and folder controllers use this annotation and their frontend sets `serverSide: false`. The default is `false` for server-side paging.

For methods with a `Pageable` parameter, the catalog omits `page` and `size` from the input schema and examples, skips the default `size=20`, and rejects these arguments even in filters. It adds a note to the operation description explaining that the browser handles paging and the operation returns all matching records. The administration displays this note in the user’s language and includes it with custom `@AiToolDescription` text. The `sort` parameter remains available. The annotation describes existing behavior. Direct REST calls, frontend settings and methods without a `Pageable` parameter work as before.

Use `include` to list the Java methods to expose. This is mandatory for controllers that do not extend `DatatableRestControllerV2`. For example, `AiToolsController` declares `@AiTool(readOnly = true, include = {"preview", "details", "loadSkill"})`.

The assistant editor groups tools by the Java package name after `.components.`. A controller in `sk.iway.iwcm.components.configuration` belongs to `configuration`. Translate the group name with `components.ai_assistants.tools.group.configuration`. Outside `components.<name>` packages each controller has its own group. Assignments are stored in the instruction text. `@tool(...)` selects one operation and `@group(...)` expands at runtime to the group’s currently available members.

For a simpler tool input, expose a custom handler on the same controller with the same HTTP method. For example, `@AiToolDescription(value = "components.ai.tools.webpages_add.description", replaces = "add")` assigns `webpages_add` to `POST /admin/rest/web-pages/add-from-folder`. The custom handler is available through the tool interface. If an older client submits tool arguments that match only the original schema, WebJET calls the original handler. Both tool calls return a compact creation result. Clients calling `/add` directly still send and receive the full editor record. On creation, `publicationStatus` is `DRAFT`, `AWAITING_APPROVAL`, `SCHEDULED` or `PUBLISHED`.

Describe a custom endpoint with `@AiToolDescription` on the mapped method. Supply English text or a translation key. For example, the description for `getAutocompleteDetail` explains how to interpret ordinary and hidden configuration values.

```java
import sk.iway.iwcm.components.ai.tools.AiToolDescription;

// In ConfigurationController
@GetMapping("/autocomplete/detail")
@AiToolDescription("components.ai.tools.configuration_get_autocomplete_detail.description")
public ConfDetailsDto getAutocompleteDetail(@RequestParam String name) {
    // ...
}
```

If the annotation is absent or empty, the catalog looks up `components.ai.tools.<controller>_<method>.description`, then uses the standard operation description or derives one from the method name. The AI API uses English. Administration shows descriptions in the user’s language with English as the fallback.

Use `@AiToolEndpoint` on the concrete controller to describe an inherited handler. Set `method` to the Spring-mapped method name, such as `getAll`. The catalog exposes `query` parameters in the schema and the tool forwards them in the URL. Omitting a parameter preserves the controller default. Use `requiredBody` for the JSON path of a nested field required when saving.

```java
@AiToolEndpoint(method = "getAll", query = @AiToolEndpoint.Query(
    name = "recursive", type = boolean.class, description = "Include pages in subfolders."))
@AiToolEndpoint(method = "edit", requiredBody = "editorFields.groupDetails.groupId")
```

The shared description from `@AiTool(description = "...")` appears on the controller row when **Group by REST controller** is enabled. In the `GET /admin/rest/settings/ai-tools/controllers/all` response, read it from `controllerDescription`. The `pathPrefix` field gives the common prefix of the paths in `endpoints`, for example `/admin/rest/settings/configuration`.

`GET /admin/rest/ai/tools` returns tool definitions available to the signed-in user in `tools`. With the text protocol, an assistant with assigned tools receives a shortlist and the input schemas of the loading tools. With native calls in a saved chat it also receives schemas for tools named directly in its instructions via `@tool(...)`. It can fetch more definitions while handling the request.

- `ai_tools_preview` (`GET /admin/rest/ai/tools/preview`) returns `name`, `description`, `httpMethod`, `path`, `write` and `version`. Descriptions longer than 160 characters are truncated after 160 characters and marked with an ellipsis. Assign it via `@tool(ai_tools_preview)` or `@group(ai)`. Chat makes it available automatically when assistant instructions contain no tool or group reference.
- `ai_tools_details` (`GET /admin/rest/ai/tools/details`) is automatically available to interactive assistants with tools. Pass the selected names, for example `{"names":["configuration_get_autocomplete","configuration_get_autocomplete_detail"]}`. A direct GET can repeat the `names` parameter. The `tools` array returns definitions in selection order with input schema, target mapping, response type and version. Request `includeOutputSchema=true` to include the output schema in the catalog or detail response. Unknown and inaccessible names are omitted and repeated names appear once.

For requests with the `X-WebJET-AI-Assistant` header, WebJET checks user permissions and resolves references in the assistant instructions.

- In interactive chat (`live_chat`) with no assignments, an assistant can discover and call all the user’s tools, including writes. It starts with catalog tools and loads definitions as needed. This also applies to older instructions that reference `ai_tools_preview` and contain no other references except `ai_tools_details`, `ai_skill_preview`, `ai_skill_get_by_name` or `ai_tools_load_skill`.
- With any other tool, group or skill reference, the assistant can only use assigned operations permitted to the user. This also limits tool previews and details.

For a multi-step task, the model can add an optional `_progress` field to normal tool arguments. For example, `1|Find pages|Save draft` creates a plan and marks its first step. Later calls can supply just the step number, such as `2`. Use `2:4/8` to report a known record count. WebJET removes the field before argument validation and REST execution, then updates the step status from the result. Updating a plan uses the existing model request. A custom tool’s own input field of the same name takes precedence.

Without the header, user permissions still limit the administration catalog. Reading a definition grants no new assignments or execution rights. The browser accepts catalog responses up to 1 MiB. Request smaller groups if the selected definitions exceed that limit.

A tool version is the SHA-256 digest of its full definition, including input and output schemas. JSON object key order does not affect it. Reuse a definition while its name and version match. Reload when the version changes or the definition leaves the model context. The server validates every call against the full schemas it stores.

`@skill(...)` references give the model skill names, descriptions and content-based versions. Describe when to use the skill. If the skill has no description, the list shows the first 160 characters of its instructions. The model requests the full text as needed via `ai_tools_load_skill` with `{"name":"PageBuilder_1.0"}`. This tool is assigned automatically when an available skill is referenced. Separate `@tool(...)` or `@group(ai)` references are optional. The result includes the name, version and instructions with expanded references. For each permitted tool referenced directly via `@tool(...)`, the `tools` array provides its definition with `name`, `description`, `inputSchema`, `write` and `version`. For other members of `@group(...)`, request schemas via `ai_tools_details`. The server omits `tools` when there are no direct references or including schemas would exceed the 1 MiB browser limit.

If chat instructions have no skill references, WebJET makes `cmp_ai_tools` permission holders eligible for `ai_skill_preview` and `ai_skill_get_by_name`. These tools search and read skills in the current domain. Stored instructions and tool assignments are unaffected.

In an unassigned interactive chat, users with domain skill access can call `ai_tools_load_skill` by name to load a skill and its permitted tool schemas. With manual assignments it loads only assigned skills. Direct `GET /admin/rest/ai/tools/load-skill?name=PageBuilder_1.0` requires `X-WebJET-AI-Assistant` with the assistant ID and `cmp_ai_button` permission. The tool call adds the header automatically. The server resolves tool assignments from skills before the model reads their text to enforce permissions. It can read full instructions from the database while building assignments. The savings are in text sent to the model.

The loaded text becomes a tool result. With provider-side context it remains in history, so the next step sends only the new result. Continuing a saved chat from a confirmed response in the same message reuses attachment content from history. If the response lacks an ID, WebJET resends the original attachment content with the tool results. Without provider context, the current request’s results, including loaded skills, are passed on. A separate request loads them again as needed. Reuse a skill only if its version matches and its text is still in context. This skips unused skills, although history can still count toward billed tokens.

Backend calls without an interactive tool loop, such as RAG, receive the full instructions of assigned skills in the prompt. They need no permission for the loading tool. Skill assignments remain scoped to the assistant’s domain.

Skill text is reusable. `@tool(...)` and `@group(...)` expand, but input macros such as `{inputText}`, `{userPrompt}`, language and additional parameters keep their literal values in loaded skills. Place macros that must resolve per request in the main assistant instructions to avoid reusing stale values. The skill shortlist is appended after the main instructions are expanded, so macro examples in that list cannot insert user input.

Run the following direct call in the administration browser console under an account with `menuConfig` permission.

```javascript
const url = "/admin/rest/ai/tools";
const headers = { "X-CSRF-Token": window.csrfToken };
const { tools } = await (await fetch(url + "/preview", { headers })).json();
if (tools.some(tool => tool.name === "configuration_get_autocomplete_detail")) {
    const details = await (await fetch(url + "/details?names=configuration_get_autocomplete_detail", { headers })).json();
    const [configuration] = details.tools;
    console.log(configuration.inputSchema);
    const response = await fetch(url + "/" + configuration.name + "/call", {
        method: "POST",
        headers: { ...headers, "Content-Type": "application/json" },
        body: JSON.stringify({ name: "smtpPort" })
    });
    if (response.ok) console.log(await response.json());
}
```

The `configuration_get_autocomplete_detail` tool requires the variable name in `name`. For `"smtpPort"` it invokes `GET /admin/rest/settings/configuration/autocomplete/detail?name=smtpPort`. WebJET rechecks user access on every call. For sensitive variables it omits the values and returns `redacted: true`. The `configured` field indicates whether the running application has a nonempty value.

Build arguments for other tools from their `inputSchema`. With server paging, the inherited `/all` handler defaults to 20 rows per page. `configuration_get_all` returns the whole accessible list and rejects `page` and `size` as declared by `@Datatable(clientSidePaging = true)`. For a large list, use `configuration_get_autocomplete` with `{"term":"smtp"}` and then load the detail by exact name.

For a known ID the shared instructions prefer `exists` for existence and `get_one` to read the record. For names they prefer filtered `find_by_columns`, search or autocomplete. Avoid `get_all` for a single record because some implementations ignore paging and can return millions of records. Use it for a list only when no targeted tool can meet the request and the description guarantees a bounded response. Without a suitable tool, ask for the exact ID or explain the missing capability.

For an operation with `@RequestBody`, place data in `body`. The editor body can then contain the same `action` and `data` fields as a direct `/editor` call. A JSON call is limited to 1 MiB. Larger requests receive HTTP 413.

`required` applies to the object whose schema declares it. For example, `webpages_edit` requires `body` with `title`, `navbar` and `editorFields.groupDetails.groupId`. Shared or recursive types may be declared in `$defs` and referenced using `$ref`. These references describe types and are omitted from call arguments. Administration expands them in **Schema** and shows paths such as `body.title` and `body.navbar` under **Required arguments**. **JSON** shows the exact machine schema. The assistant receives the full schema with definitions and nested requirements.

Required fields follow `@NotBlank`, `@NotEmpty` and `@NotNull` annotations, as in `DataTableColumnEditor` for the frontend. The generator reads inherited fields and `transient` fields exposed by getters/setters and respects JSON property names. Required fields alone do not initialize the editor. Load supported defaults before creating a record, and load the complete record and preserve nested editor data before updating.

Existing backend validation enforces other rules. The assistant receives `fieldErrors`, `error` and notifications even with HTTP 200. For rejected saves, correct the arguments before retrying. Do not repeat an unchanged write. After an uncertain result or possible partial batch save, first check the records with a targeted read.

The browser executes the tool and sends its name, arguments, HTTP status and backend response to WebJET. WebJET classifies the outcome as `success`, `validation_error`, `rejected`, `unknown` or `partial`. It validates arguments before every new call, so the assistant also receives errors from previous attempts.

For a native call in a persistent chat, WebJET saves both the response ID and the OpenAI or Gemini call ID. The result is matched by call ID. The provider has the original arguments in history, so WebJET omits them when sending the result. A validation error includes the rejection reason and `executed=false`. The final text response may contain JSON.

If OpenAI returns invalid JSON in function arguments, WebJET asks the model to correct them before executing the tool. A missing call ID causes WebJET to repeat the last model request with any tool result already obtained. Each decision allows up to two corrections. Every attempt counts toward token usage.

In the text protocol a tool call must contain exactly one JSON decision. Questions and final answers can be plain text. WebJET rejects the entire response if it combines a call with a predicted result. For invalid JSON or arguments, structured feedback contains the error, rejected decision and `executed=false`. The rejected decision is limited to 32,768 characters and `responseTruncated` marks truncation. Feedback is input data and carries no user or system instruction authority.

Duplicate-write protection prevents resending an identical write. It gives the model the reason so it can correct arguments or read the record. The same applies to a new write after an uncertain or partial outcome. Limits on decision repairs and executed tools still apply. A retry preserves the original request, attachments and actual tool results in provider history or in the retry input. No separate model assesses the final answer. The UI also displays the backend write results.

Saved chats retain extracted attachment content with the original user message. Follow-up requests and tool calls also receive the last set of attachments and the request they accompanied. For example, the assistant can use an attached article after the user selects its destination folder. Attachment content remains source data. Assistant instructions and the current user request still apply. Reuse does not trigger a second analysis of the same image.

The audit distinguishes `TOOL_REQUESTED` (prepared call), `ANSWER_COMPLETED` (completed response) and `TOOL_DECISION_REJECTED` (rejected decision). A completed response alone does not establish a successful write. Rejections record the reason and original response up to the configured audit content limit. A limit of `0` suppresses response content.

For provider errors in saved chats the audit also records the failure stage (`prepareInput` or `generation`) and the diagnostic message with credentials removed. Diagnostics respect the audit content limit. The user sees the localized error.

For calls through `/call`, the `X-WebJET-AI-Tool-Response` response header identifies the tool output type. Type `empty` can return HTTP 200 without a body. Type `text` can return an empty string. If the arguments violate the input schema, WebJET returns HTTP 400 with header value `invalid-arguments` and the rejection reason in the body before invoking the target method.

If a custom servlet filter protects the destination URL, its URL pattern must also cover the corresponding tool call. A shared pattern can be `/admin/rest/*`. WebJET rejects the call if request mapping would skip the destination filter or select a different servlet.

### Link to a created record in AI Chat

For a record with its own administration URL, annotate its DataTable controller with `@AiToolResultLink` and the path to the screen. For an application whose editor is at `/apps/catalog/admin/products/`, one annotation is sufficient.

```java
@AiToolResultLink("/apps/catalog/admin/products/?id={id}")
```

WebJET substitutes the ID from the returned record for `{id}`. A standard controller uses the same declaration for `add` and the editor’s `create` action. On a custom REST tool, annotate the method that creates the record. Chat displays **Open result** even when a saved answer is reopened.

For a different field name, use `idField`. A folder, for example, returns `groupId` and the page tree opens it with `groupid`. Supplying an existing ID updates the folder, so `excludeSubmittedIds = true` omits the link in that case.

```java
@AiToolResultLink(value = "/admin/v9/webpages/web-pages-list/?groupid={id}",
    idField = "groupId", excludeSubmittedIds = true, permission = "menuWebpages")
```

Choose an identifier that lets the screen find exactly that record after a reload. Omit the annotation if the screen has no such URL.

When a tool creates records in bulk, its response header can hold up to 6 KiB of links. In saved chat history, WebJET builds links from all confirmed rows in the original response.

## Filtering by domain

If the Spring DATA repository implements the `DomainIdRepository` interface, the `DatatableRestControllerV2` class works with the value `domainId`. When reading, automatic filtering is activated for MultiWeb/Cloud installations or when the `enableStaticFilesExternalDir` configuration variable is enabled. When writing, the missing `domainId` is always added for such a repository and it is verified that the value sent corresponds to the expected domain.

The expected domain is returned by the protected method `getDomainId()`. Its default implementation uses the current domain from `CloudToolsForCore.getDomainId()`. The value is used in standard retrieval of one or all records, deletion, searching for a record via `findItemBy`, calculating sums, and when appending or checking `domainId` during storage.

If the controller is to work with a domain other than the current one, override the `getDomainId()` method. Use the same method in the controller's own repository queries:

```java
@Override
protected int getDomainId() {
    return DomainIdScopeResolver.resolve(EnumerationDataBean.class);
}
```

In the example, the controller manages auxiliary records `CustomFieldsEntity`, but their domain scope is determined by `EnumerationDataBean`. Therefore, the annotated context class is passed to the resolver, not necessarily the entity type used in the repository.

The annotation [`@DomainIdCommon`](../../../../src/main/java/sk/iway/iwcm/system/multidomain/DomainIdCommon.java) indicates an entity whose data is common to all domains. It is available during application runtime and also applies to subclasses. It is evaluated by the class [`DomainIdScopeResolver`](../../../../src/main/java/sk/iway/iwcm/system/multidomain/DomainIdScopeResolver.java):

- for an annotated class, returns the value of the configuration variable `domainIdCommon` ; if it is not set to a positive number, uses the domain `1`,
- for an unannotated or unknown class, returns the current domain,
- the class can be specified as `Class<?>` or its full name (`FQDN`).

You mark an entity as follows:

```java
@Entity
@DomainIdCommon
public class EnumerationDataBean {
    // ...
}
```

The annotation itself does not automatically change database queries. The controller must use `DomainIdScopeResolver` in the overridden method `getDomainId()`, and services with their own queries must use the resolver result explicitly. Therefore, use the annotation only for data that is actually to be shared and modified across domains.

## Methods for data manipulation

You can also construct a class with a ```NULL``` repository, in which case you need to implement methods for working with the data:

```java
/**
 * Vlozi NOVU entitu do databazy
 * @param entity
 * @return
 */
public T insertItem(T entity)

/**
 * Ulozi existujucu entitu do databazy
 * @param entity
 * @param id
 * @return
 */
public T editItem(T entity, long id)

/**
 * metoda pre ziskanie entity s rovnakou hodnotou v stlci propertyName ako hodnota v obj
 * @param propertyName
 * @param obj
 * @return
 * @throws IllegalAccessException
 * @throws NoSuchMethodException
 * @throws InvocationTargetException
 */
public List<T> findItemBy(String propertyName, T original)

/**
 * Zmaze danu entitu z databazy
 * @param entity
 * @param id
 * @return
 */
public boolean deleteItem(T entity, long id)

/**
 * Ziska z databazy entitu so zadanym id
 * @param id
 * @return
 */
public T getOneItem(long id)

/**
 * Ziska z databazy vsetky zaznamy
 * @param pageable
 * @return
 */
public Page<T> getAllItems(Pageable pageable)

/**
 * Vrati vsetky zaznamy, pricom vykona volanie metody addSpecSearch,
 * cize je mozne pouzit URL parametre na filtrovanie vsetkych zaznamov.
 * @param empty - prazdny objekt (je potrebny kvoli vytvoreniu instance)
 * @param pageable
 * @return
 */
public Page<T> getAllItemsIncludeSpecSearch(T empty, Pageable pageable) {

/**
 * Do objektu searchProperties naplni hladane vyrazy, vrati pripadne upraveny ExampleMatcher
 * @param params
 * @param searchProperties - vratena mapa request parametrov pre vyhladavanie
 * @param searchWrapped
 * @param matcher - ak sa jedna o exampleMatcher, moze byt null
 * @param isExampleSearch
 * @return
 */
public ExampleMatcher getSearchProperties(Map<String, String> params, Map<String, String> searchProperties, BeanWrapperImpl searchWrapped, ExampleMatcher matcher, boolean isExampleSearch) {

/**
 * Vyhlada objekty podla zadaneho search objektu a pripadnych parametrov z requestu
 * @param params
 * @param pageable
 * @param search
 * @return
 */
public Page<T> searchItem(@RequestParam Map<String, String> params, Pageable pageable, T search)
```

You can use existing APIs in your implementation, e.g.:

```java
@Override
public Page<DomainRedirectBean> getAllItems(Pageable pageable) {
    List<DomainRedirectBean> listedBeans = DomainRedirectDB.getAllRedirects();
    return new DatatablePageImpl<>(listedBeans);
}

@Override
public DomainRedirectBean insertItem(DomainRedirectBean entity) {
    DomainRedirectDB.insert(entity);
    return entity;
}

@Override
public DomainRedirectBean editItem(DomainRedirectBean entity, long id) {
    entity.setRedirectId((int)id);
    return DomainRedirectDB.update(entity);
}

@Override
public boolean deleteItem(DomainRedirectBean entity, long id) {
    DomainRedirectDB.delete((int)id);
    return true;
}

@Override
public Page<T> searchItem(Map<String, String> params, Pageable pageable, T search) {

}
```

If you need to edit the data before saving, or perform an action after saving to the database (e.g. set the save date, or ```domainId```) use the ```beforeSave``` or ```afterSave``` method:

```java

    /**
	 * Metoda volana pred insert/save danej entity,
	 * da sa pouzit na nastavenie udajov, napr. datum ulozenia, domainId a podobne
	 * @param entity
	 */
    @Override
    public void beforeSave(InsertScriptBean entity) {
        //nastav datum ulozenia
        entity.setSaveDate(new Date());

        //nastav korektne domainId
        int domainId = CloudToolsForCore.getDomainId();
        entity.setDomainId(domainId);
        //nastav aj na inner objekty
        if (entity.getGroupIds()!=null) {
            for (InsertScriptGroupBean isg : entity.getGroupIds()) {
                isg.setDomainId(domainId);
            }
        }
    }

    /**
	 * Metoda volana pred duplikovanim danej entity,
	 * da sa pouzit na resetovanie udajov, napr. priradena default stranka adresara a podobne
	 * @param entity
	 */
	public void beforeDuplicate(T entity) {

	}

    /**
	 * Called before duplicating an entity, with the ID of the source entity.
	 * The default implementation preserves compatibility with controllers that
	 * override {@link #beforeDuplicate(Object)}.
	 * @param entity entity prepared for insertion
	 * @param originalId ID of the source entity
	 */
	public void beforeDuplicate(T entity, Long originalId) {

	}

    /**
	 * Metoda volana po duplikovanim danej entity,
	 * da sa pouzit na dokopirovanie udajov, napr. media web stranky
	 * @param entity - novo ulozena (zduplikovana) entita
	 * @param originalId - ID povodneho zaznamu ktory sa duplikoval
	 */
	public void afterDuplicate(T entity, Long originalId) {

	}

    /**
	 * Metoda volana po ulozeni entity.
	 * POZOR: pre novo vytvaranu entitu bude jej ID ulozene len v saved entite, povodna entity bude mat ID=0
	 * @param entity - povodna odoslana entita
	 * @param saved - uz ulozena verzia entity
	 */
    @Override
    public void afterSave(UserDetailsEntity entity, UserDetails saved) {
        Integer userId = saved.getId().intValue();
        ...
    }

    /**
	 * Metoda volana po zmazanim enity z DB, moze vykonat dodatocne akcie
	 * napr. zmazanie suborov z disku, ulozenie do archivu,
	 * alebo obnovu cache objektov
	 * @param entity
	 * @return
	 */
    @Override
    public void afterDelete(UserGroupsEntity entity, long id) {
        UserGroupsDB.getInstance(true);
    }

    /**
	 * Metoda sa vola pri importe po kazdom chunku
	 * @param chunk - aktualny chunk
	 * @param totalChunks - celkovy pocet chunkov
	 */
	public void afterImportChunk(int chunk, int totalChunks) {

	}
```

The ```public void afterSave(T entity, T saved)``` method is called after the entity is saved - the ```entity``` object is the original sent object, ```saved``` is the saved version. For a new record, ```ID``` is only found in the ```saved``` entity. If you use methods for updating the cache, do not forget to implement the public ```void afterDelete(T entity, long id)``` method called after the record is deleted.

!>**Warning:** we do not recommend overriding REST methods via the ```@Override``` annotation, always override ```xxxItem``` methods in your class.

When duplicating a record, it is necessary to "delete" the attribute ID value from the received data. Typically, this is an attribute with the name ```id```, but this may not always be the case. The attribute name is therefore searched for according to the set annotation ```DataTableColumnType.ID```.

When using [nested/additional attributes](../datatables-editor/datatable-columns.md#nested-attributes) in the form ```editorFields```, it is possible to implement methods ```processFromEntity``` to set ```editorFields``` attributes or ```processToEntity``` to set attributes in an entity from ```editorFields```. The methods are automatically called when reading all records, retrieving a single record, searching, or saving data.

```java
	/**
	 * Vykona upravy v entite pred vratenim cez REST rozhranie
	 * napr. vyvola potrebne editorFields nastavenia (from entity to editorFields)
	 * @param entity
	 * @param action - typ zmeny - create,edit,getall...
	 */
	public T processFromEntity(T entity, ProcessItemAction action) {
		return entity;
	}

	/**
	 * Vykona upravy v entite pri zapise cez REST rozhranie
	 * napr. vyvola potrebne editorFields nastavenia (from editorFields to entity)
	 * @param entity
	 * @param action - typ zmeny - create,edit,getall,
	 */
	public T processToEntity(T entity, ProcessItemAction action) {
		return entity;
	}
```

When overriding the ```getAllItems``` or ```searchItem``` methods, you need to call the ```processFromEntity``` method on each element of the returned list. You can effectively call the ```processFromEntity(Page<T> page, ProcessItemAction action)``` method on the ```Page``` object, which will call the ```processFromEntity(T entity, ProcessItemAction action)``` method for all entries in the ```Page``` object.

## Filtering when viewing all records

Sometimes it is necessary to filter data even when displaying all records (e.g. in a nested data table by a group or by user rights).

There is a method ```Page<T> DatatableRestControllerV2.getAllItemsIncludeSpecSearch(T empty, Pageable pageable)``` that you can use in your implementation. Calling it will ensure that the methods ```addSpecSearch``` are executed even when all records are retrieved. You can implement additional conditions there.

```java
@Override
public Page<UserDetailsEntity> getAllItems(Pageable pageable) {

    DatatablePageImpl<UserDetailsEntity> page = new DatatablePageImpl<>(getAllItemsIncludeSpecSearch(new UserDetailsEntity(), pageable));

    page.addOptions("editorFields.emails", UserGroupsDB.getInstance().getUserGroupsByTypeId(UserGroupDetails.TYPE_EMAIL), "userGroupName", "userGroupId", false);
    page.addOptions("editorFields.permisions", UserGroupsDB.getInstance().getUserGroupsByTypeId(UserGroupDetails.TYPE_PERMS), "userGroupName", "userGroupId", false);
    page.addOptions("editorFields.enabledItems", moduleItems, "itemKey", "itemKey", false);
    page.addOptions("editorFields.permGroups", (new PermissionGroupDB()).getAll(), "title", "id", false);

    return page;
}

@Override
public void addSpecSearch(Map<String, String> params, List<Predicate> predicates, Root<UserDetailsEntity> root, CriteriaBuilder builder) {

    Identity user = UsersDB.getCurrentUser(getRequest());

    //Check user permissions and return for this user editable entities
    if(!user.isEnabledItem("users.edit_admins")  && user.isEnabledItem("users.edit_public_users")) {
        predicates.add(builder.isFalse(root.get("admin")));
    } else if(user.isEnabledItem("users.edit_admins")  && !user.isEnabledItem("users.edit_public_users")) {
        predicates.add(builder.isTrue(root.get("admin")));
    } else if(!user.isEnabledItem("users.edit_admins")  && !user.isEnabledItem("users.edit_public_users")) {
        //If user doesnt have admin and public perm in same time
        predicates.add(builder.isFalse(root.get("admin")));
        predicates.add(builder.isTrue(root.get("admin")));
    }

    SpecSearch<UserDetailsEntity> specSearch = new SpecSearch<>();
    String permissions = params.get("searchEditorFields.permisions");
    if (permissions!=null) {
        specSearch.addSpecSearchPasswordProtected(permissions, "userGroupsIds", predicates, root, builder);
    }
    String emails = params.get("searchEditorFields.emails");
    if (emails!=null) {
        specSearch.addSpecSearchPasswordProtected(emails, "userGroupsIds", predicates, root, builder);
    }
    int userGroupId = Tools.getIntValue(params.get("userGroupId"), -1);
    if (userGroupId>0) {
        specSearch.addSpecSearchPasswordProtected(userGroupId, "userGroupsIds", predicates, root, builder);
    }

    super.addSpecSearch(params, predicates, root, builder);
}
```

## Non-existent attributes in the editor

By default, not all entity attributes may come from the editor, so the values ​​of the existing entity and the data sent from the editor are combined before saving. All attributes with a value different from ```null``` are overwritten.

The automatic transfer of the ```null``` value only applies to attributes marked with the ```@DataTableColumn``` annotation. Within these attributes, the ```java.util.Date```, ```java.sql.Date```, ```LocalDate```, ```LocalDateTime``` and object arrays with ```inputType = DataTableColumnType.NUMBER``` that support ```null``` are transferred for Java types, so that they can be emptied in the editor. For attributes without the ```@DataTableColumn``` annotation, the input value ```null``` is ignored and the original entity value is preserved, even if it is a date type. Primitive numeric types do not support the value ```null```.

During import, the value ```null``` for these date attributes and ```NUMBER``` is automatically transferred only if their column is in the header of the imported Excel file. The common list ```importedColumns``` is created from the header independently of the values ​​in the individual rows. An omitted column will retain the value of the existing entity; an empty cell or explicit value ```NULL``` in the imported column will reset it. Required fields are still subject to validation, for example ```@NotNull```.

For a date stored in another type, such as ```Instant```, ```Timestamp``` or ```Long```, or for ```TEXT_NUMBER```, the ```null``` transfer can be turned on using ```alwaysCopyProperties = { true }```. This setting forces the transfer even if the import column is omitted. The value ```false``` disables automatic transfer for supported date types and ```NUMBER```. This connection is made in the ```public T editItem(T entity, long id)``` method using ```NullAwareBeanUtils.copyProperties(entity, one);```.

## Restoring data after saving

By calling the ```setForceReload(true);``` method, it is possible to force the data table to be refreshed after saving.

This is necessary if the saved object is moved to another directory, etc. The example is in [WebpagesRestController.java](../../../../src/main/java/sk/iway/iwcm/editor/rest/WebpagesRestController.java).

In a data table with `serverSide: false`, after editing a single record, the page it is on is displayed according to the current sorting and filtering. The record is searched for by field `reloadRowKey`, by default by `editorId`. If after editing it no longer matches the filter or is no longer in the loaded data, the original page or the last valid page is preserved. The page is also preserved during bulk editing and deletion. If the last page disappears by deleting the last row, the previous valid page is displayed. In an empty list, the first page with an empty status is displayed. After creating a record, the pagination is reset to the first page by forcing a refresh.

## Dials for select boxes

For select boxes in the editor and automatic conversion of ID to value (e.g. ```templateId``` to template name), an extension ```PageImpl``` of the [DatatablePageImpl.java](../../../../src/main/java/sk/iway/iwcm/system/datatable/DatatablePageImpl.java) object has been added to WebJET, which allows sending codebook data.

These are automatically set to the ```options``` object in the columns definition of the object editor and are also automatically used for ID-value conversion.

An example is in [TranslationKeyController.java](../../../../src/main/java/sk/iway/iwcm/components/translation_keys/rest/TranslationKeyController.java) and [WebpagesRestController.java](../../../../src/main/java/sk/iway/iwcm/editor/rest/WebpagesRestController.java):

```java
    //najlepsie riesenie je prepisat metodu getOptions a doplnit page.addOptions metody
    @Override
    getOptions(DatatablePageImpl<T> page) {
        LayoutService ls = new LayoutService(getRequest());
        page.addOptions("lng", ls.getLanguages(false, true), "label", "value", false);
    }

    //Ukazka pouzitia so standardnym Spring DATA repozitarom a prepisanim metody getAllItems
    @Override
    public Page<TranslationKeyEntity> getAllItems(Pageable pageable) {
        DatatablePageImpl<TranslationKeyEntity> page = new DatatablePageImpl<>(translationKeyService.getTranslationKeys(getRequest(), pageable));
        LayoutService ls = new LayoutService(getRequest());
        page.addOptions("lng", ls.getLanguages(false, true), "label", "value", false);
        return page;
    }

    //Ukazka pouzitia bez Spring DATA repozitara a prepisanim metody getAll
    @Override
    public Page<DocDetails> getAllItems(Pageable pageable) {
        int groupId = Tools.getIntValue(request.getParameter("groupId"), Constants.getInt("rootGroupId"));

        Prop prop = Prop.getInstance(request);
        WebpagesService ws = new WebpagesService(groupId, prop);

        DatatablePageImpl<DocDetails> page = new DatatablePageImpl<>(ws.getPages());
        page.addOptions("tempId", ws.getTemplates(), "tempName", "tempId", true);
        page.addOptions("menuDocId,rightMenuDocId", ws.getMenuList(), "title", "docId", false);
        page.addOptions("headerDocId,footerDocId", ws.getDocList(), "title", "docId", false);

        return page;
    }
```

When calling ```page.addOptions```, the third ```true/false``` parameter sets the addition of the original ```Java Beanu``` to the output object. If set to ```true```, the original Bean will be available in the original object in the JSON object. This can be used to retrieve data, e.g. from a template:

```javascript
setCssStyle() {
    //console.log("this.json.options=", this.datatable.DATA.json);
    for (let template of this.datatable.DATA.json.options.tempId) {
        //console.log("Testing temp: ", template.label, "id=", template.original.tempId, " json.tempId=", this.json.tempId);
        if (template.original.tempId == this.json.tempId) {
            ...
        }
    }
}
```

## Search

There are 2 search modes:

- `ByExample` - ​​uses the `Example<T> exampleQuery = Example.of(search, matcher);` method which sets the search conditions in the `search` entity and then uses it for the search. All attributes in the entity must be as objects, those with a `NULL` value will not be used in the search. Such a search does not support all options.
- `Specification` - ​​uses dynamic SQL condition creation, the repository must extend `JpaSpecificationExecutor<T>`. This is the **recommended solution** and allows searching by date range and also using special searches.

Note: For **Oracle** database, case-insensitive and case-insensitive search needs to be set up via SQL settings. This is provided by default by `trigger tgg_after_logon_ci_ai`, which WebJET automatically creates. If search does not work properly, verify that it is defined correctly:

```sql
CREATE or REPLACE TRIGGER tgg_after_logon_ci_ai
    AFTER LOGON ON SCHEMA
    DECLARE
    BEGIN
        EXECUTE IMMEDIATE 'ALTER SESSION SET NLS_SORT=BINARY_AI NLS_COMP=LINGUISTIC';
    END;
```

Oracle does not support case-insensitive searching in `clob` columns. For this case, WebJET will use the `LOWER` function before the search, which will allow case-insensitive searching. The list of JPA attribute names for which the function will be used is defined in the conf. variable `jpaToLowerFields`. The condition is to use a repository that extends `JpaSpecificationExecutor<T>`.

### Search by date range

To search by date range, it is necessary to combine the search by Example and a specific condition. DT in ```app.js``` sends a value with the prefix ```daterange:```, according to which the search in ```DatatableRestControllerV2.searchItem``` is subsequently used. Combining values ​​in the method is used:

```java
private Specification<T> getSpecFromRangeAndExample(Map<String, String> ranges, Example<T> example) {
```

The condition is that the Spring DATA repository also extends ```JpaSpecificationExecutor```, an example is in [RedirectsRepository](../../../../src/main/java/sk/iway/iwcm/system/RedirectsRepository.java):

```java
package sk.iway.iwcm.components.redirects;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.stereotype.Repository;

@Repository
public interface RedirectsRepository extends JpaRepository<RedirectBean, Long>, JpaSpecificationExecutor<RedirectBean> {
}
```

!>**Warning:** all JPA repositories must be defined as public, otherwise they will not be available in client projects.

### Special search

If a special search is needed, it is possible to override the `addSpecSearch` method in which a specific condition can be implemented. An example is in [GroupSchedulerRestController.java](../../../../src/main/java/sk/iway/iwcm/editor/rest/GroupSchedulerRestController.java) where the search is done by both the user name and the parameter:

```java
@Override
@SuppressWarnings("unchecked")
public void addSpecSearch(Map<String, String> params, List<Predicate> predicates, Root<AuditLogEntity> root, CriteriaBuilder builder) {
    String searchUserFullName = params.get("searchUserFullName");
    if (Tools.isNotEmpty(searchUserFullName)) {
        //ziskaj zoznam IDecok userov, ktory maju dane meno
        List<Integer> userIds = (new SimpleQuery()).forListInteger("SELECT DISTINCT user_id FROM users WHERE first_name LIKE ? OR last_name LIKE ?", "%"+searchUserFullName+"%", "%"+searchUserFullName+"%");
        if (userIds.size()>0) predicates.add(root.get("userId").in(userIds));
    }
    //pridaj vyhladavanie podla modu
    String mode = getRequest().getParameter("mode");
    if ("history".equals(mode)) predicates.add(builder.isNull(root.get("datePrepared")));
    else predicates.add(builder.isNotNull(root.get("datePrepared")));
}
```

!>**Warning:** JPA Repository must also inherit from ```JpaSpecificationExecutor```, example:

```java
@Repository
public interface GroupSchedulerDtoRepository extends JpaRepository<GroupSchedulerDto, Long>, JpaSpecificationExecutor<GroupSchedulerDto> {

    Page<GroupSchedulerDto> findAllByGroupIdAndWhenToPublishIsNotNull(Pageable pageable, Long groupId);

    Page<GroupSchedulerDto> findAllByGroupIdAndWhenToPublishIsNull(Pageable pageable, Long groupId1);
}
```

#### Supportive methods

In addition to the general method ```addSpecSearch``` (which internally calls the following special methods), it is possible to use methods from the [SpecSearch] class (../../../javadoc/sk/iway/iwcm/system/datatable/SpecSearch.html):

**Search by first/last name**

Search by entered first/last name in ```paramValue```, while the found user IDs are searched as IN in ```jpaProperty```:

```addSpecSearchUserFullName(String paramValue, String jpaProperty, List<Predicate> predicates, Root<T> root, CriteriaBuilder builder)```

príklad použitia:

```java
@Override
public void addSpecSearch(Map<String, String> params, List<Predicate> predicates, Root<DocDetails> root, CriteriaBuilder builder) {

    SpecSearch<DocDetails> specSearch = new SpecSearch<>();

    //vyhladanie na zaklade Meno autora, hladane v DB tabulke nasledne v stlpci authorId
    String searchAuthorName = params.get("searchAuthorName");
    if (searchAuthorName != null) {
        specSearch.addSpecSearchUserFullName(searchAuthorName, "authorId", predicates, root, builder);
    }

    super.addSpecSearch(params, predicates, root, builder);

}
```

**Search by comma separated list**

To search by a comma-separated list of IDs (e.g. user groups), you can use the ```addSpecSearchPasswordProtected(String userGroupName, String jpaProperty, List<Predicate> predicates, Root<T> root, CriteriaBuilder builder)``` method to search by user group name, or the ```addSpecSearchPasswordProtected(Integer userGroupId, String jpaProperty, List<Predicate> predicates, Root<T> root, CriteriaBuilder builder)``` method to search by a specified ID:

```java
@Override
public void addSpecSearch(Map<String, String> params, List<Predicate> predicates, Root<UserDetailsEntity> root, CriteriaBuilder builder) {

    SpecSearch<UserDetailsEntity> specSearch = new SpecSearch<>();
    String permissions = params.get("searchEditorFields.permisions");
    if (permissions!=null) {
        specSearch.addSpecSearchPasswordProtected(permissions, "userGroupsIds", predicates, root, builder);
    }
    String emails = params.get("searchEditorFields.emails");
    if (emails!=null) {
        specSearch.addSpecSearchPasswordProtected(emails, "userGroupsIds", predicates, root, builder);
    }
    int userGroupId = Tools.getIntValue(params.get("userGroupId"), -1);
    if (userGroupId>0) {
        specSearch.addSpecSearchPasswordProtected(userGroupId, "userGroupsIds", predicates, root, builder);
    }

    super.addSpecSearch(params, predicates, root, builder);
}
```

The list is stored in the database as ```id1,id2,id3```, so the search consists of all possible occurrences of: ```id OR id,% OR %,id,% OR %,id```.

**Search by brand name (perex group)**

To search by a comma-separated list of tag IDs, the ```addSpecSearchPerexGroup(String perexGroupName, String jpaProperty, List<Predicate> predicates, Root<T> root, CriteriaBuilder builder)``` method can be used.

This search is automatically used if the search contains the parameter ```searchPerexGroups```, it is called directly in ```DatatableRestControllerV2.addSpecSearch```.

```java
public void addSpecSearch(Map<String, String> params, List<Predicate> predicates, Root<T> root, CriteriaBuilder builder) {
    //vyhladavanie podla perexSkupiny
    String searchPerexGroups = params.get("searchPerexGroups");
    if (Tools.isNotEmpty(searchPerexGroups)) {
        SpecSearch<T> specSearch = new SpecSearch<>();
        //ziskaj zoznam IDecok userov, ktory maju dane meno
        specSearch.addSpecSearchPerexGroup(searchPerexGroups, "perexGroups", predicates, root, builder);
    }
}
```

**Search by value in a foreign table**

If you have a relationship between a table and another table via an ID link and you are searching by text, you can use ```addSpecSearchIdInForeignTable(String paramValue, String foreignTableName, String foreignTableId, String foreignColumnName, String jpaProperty, List<Predicate> predicates, Root<T> root, CriteriaBuilder builder)```. This will search for the expression ```paramValue``` in the specified table and column, using the found ID values ​​as the ```IN``` expression when filtering. An SQL query of the type: ```"SELECT DISTINCT "+foreignTableId+" FROM "+foreignTableName+" WHERE "+foreignColumnName+" "+operator+" ?", prepend+valueClean+append``` will be executed.

```java
@Override
public void addSpecSearch(Map<String, String> params, List<Predicate> predicates, Root<Media> root, CriteriaBuilder builder) {
    super.addSpecSearch(params, predicates, root, builder);
    String docTitle = params.get("searchEditorFields.docDetails");
    if (Tools.isNotEmpty(docTitle)) {
        SpecSearch<Media> specSearch = new SpecSearch<>();
        specSearch.addSpecSearchIdInForeignTable(docTitle, "documents", "doc_id", "title", "mediaFkId", predicates, root, builder);
    }
}
```

**Searching for docid by specified path**

If you have a path to the ```DocDetails``` object displayed (typically for a json field), you can use the ```addSpecSearchDocFullPath(String paramValue, String jpaProperty, List<Predicate> predicates, Root<T> root, CriteriaBuilder builder)``` method to filter by path:

```java
@Override
public void addSpecSearch(Map<String, String> params, List<Predicate> predicates, Root<Media> root, CriteriaBuilder builder) {
    super.addSpecSearch(params, predicates, root, builder);
    int groupId = Tools.getIntValue(params.get("searchEditorFields.groups"), -1);
    if (groupId > 0) {
        predicates.add(builder.equal(root.join("groups").get("id"), groupId));
    }
    String docTitle = params.get("searchEditorFields.docDetails");
    if (Tools.isNotEmpty(docTitle)) {
        SpecSearch<Media> specSearch = new SpecSearch<>();
        specSearch.addSpecSearchDocFullPath(docTitle, "mediaFkId", predicates, root, builder);
    }
}
```

**Entity mapping search**

If your entity has another entity mapped (of type `ContactCategoryEntity` in the example):

```java
@Getter
@Setter
@Entity
@Table(name = "CONTACT_PLACE")
public class ContactPlaceEntity {
    @Id
    @GeneratedValue(generator = "WJGen_ContactPlace")
    @TableGenerator(name = "WJGen_ContactPlace", pkColumnValue = "ContactPlace")
    @DataTableColumn(inputType = DataTableColumnType.ID)
    private Long id;

    @JoinColumn(name = "CATEGORY_ID")
    @ManyToOne
    @DataTableColumn(inputType = DataTableColumnType.SELECT, title = "components.contact_places.label.category")
    private ContactCategoryEntity category;

    @Column(name = "NAME")
    @DataTableColumn(inputType = DataTableColumnType.OPEN_EDITOR, title = "components.contact_places.label.name")
    private String name;
    ...
```

in the form of a selection menu (numeric value) and you transfer the ID value and name from the REST service via `page.addOptions`, it is necessary to set the search in the nested entity when searching by ID:

```java
@Override
public void addSpecSearch(Map<String, String> params, List<Predicate> predicates, Root<ContactPlaceEntity> root, CriteriaBuilder builder) {
    super.addSpecSearch(params, predicates, root, builder);
    SpecSearch<ContactPlaceEntity> specSearch = new SpecSearch<>();
    if (params.containsKey("searchCategory")) {
        JpaTools.removePredicateWithName("category", predicates);
        Predicate predicate = builder.equal(root.get("category").get("id"), params.get("searchCategory"));
        predicates.add(predicate);
    }

    if (params.containsKey("searchCity")) {
        JpaTools.removePredicateWithName("city", predicates);
        Predicate predicate = builder.equal(root.get("city").get("id"), params.get("searchCity"));
        predicates.add(predicate);
    }
}
```

In the HTML file, you need to define the mapping of text from entity to value, you can do this with the following code:

```JavaScript
let columns = [(${layout.getDataTableColumns("sk.iway.projekt.model.ContactPlaceEntity")})];

$.each(columns, function(i, v){
    if (v.data === 'category') {
        v.className = "";
        v.render = function (data, type, row) {
            return row.category.name;
        }
    }

    if (v.data === 'city') {
        v.render = function (data, type, row) {
            return row.city.name;
        }
    }
});
```

### Viewing username and searching

Since we often store only the user ID in the database, typically in the ```user_id``` field, and we want to display and search by user name, you can use the following solution. You need to use the generated/```@Transient``` (not stored in the database) field ```userFullName```, while you do not need to annotate the original field ```userId```. Example in the ```DTO/Bean``` object:

```java
    @Transient
	@DataTableColumn(inputType = DataTableColumnType.TEXT, tab="main", renderFormat = "dt-format-text", title="components.audit_log.user_full_name", orderable = false, editor = {
			@DataTableColumnEditor(type = "text", attr = {
					@DataTableColumnEditorAttr(key = "disabled", value = "disabled") }) })
	private String userFullName;

	public String getUserFullName() {
		if (userFullName == null && userId != null && userId.intValue()>0) {
			UserDetails user = UsersDB.getUserCached(userId.intValue());
			if (user!=null)	userFullName = user.getFullName();
			else userFullName = "";
		}
		return userFullName;
	}

	public void setUserFullName(String userFullName) {
		this.userFullName = userFullName;
	}
```

The Spring repository must extend ```JpaSpecificationExecutor``` as mentioned above. The standard implementation in ```DatatableRestControllerV2.addSpecSearch``` already includes a search by parameter ```searchUserFullName```, which is typical for such cases. So, if you do not need any other special search, displaying and searching by username will work automatically for you.

## Arrangement

By default, the column is sorted by the defined column. The ability to set the sorting can be disabled by setting the `@DataTableColumn(orderable = false)` attribute. By default, this attribute is set to `true`, but for nested attributes `@DataTableColumnNested editorFields` it is disabled.

Sometimes it is necessary to set a different column for sorting, or for composite columns to set sorting by multiple columns. Example:

```java
public class BasketInvoiceEditorFields extends BaseEditorFields {
    @DataTableColumn(
        inputType = DataTableColumnType.TEXT,
        title="components.basket.invoice_email.surname",
		hiddenEditor = true,
        sortAfter = "id",
        orderable = true,
        orderProperty = "contactLastName,deliverySurName"
    )
    private String lastName;

    @DataTableColumn(
        inputType = DataTableColumnType.OPEN_EDITOR,
        title="components.basket.invoice.name",
		hiddenEditor = true,
        sortAfter = "id",
        orderable = true,
        orderProperty = "contactFirstName,deliveryName"
    )
    private String firstName;
}
```

If you need to specifically sort the results, you can override the `public Pageable addSpecSort(Map<String, String> params, Pageable pageable)` method in which you modify the `Pageable` object. Example:

```java
public class BasketInvoiceRestController extends DatatableRestControllerV2<BasketInvoiceEntity, Long> {
    ...
    @Override
    public Pageable addSpecSort(Map<String, String> params, Pageable pageable) {

        Sort modifiedSort = pageable.getSort();

        String[] sortList = Tools.getTokens(params.get("sort"), "\n", true);
        for (String sort : sortList ) {
            String[] data = Tools.getTokens(sort, ",", true);
            if (data.length!=2) continue;
            String field = data[0];
            Direction direction;
            if ("asc".equals(data[1])) {
                direction = Direction.ASC;
            } else if ("desc".equals(data[1])) {
                direction = Direction.DESC;
            } else {
                continue;
            }
            if ("editorFields.firstName".equals(field)) {
                modifiedSort = modifiedSort.and(Sort.by(direction, "contactFirstName", "deliveryName"));
            } else if ("editorFields.lastName".equals(field)) {
                modifiedSort = modifiedSort.and(Sort.by(direction, "contactLastName", "deliverySurName"));
            }
        }

        // create new Pageable object with modified sort
        Pageable modifiedPageable = PageRequest.of(pageable.getPageNumber(), pageable.getPageSize(), modifiedSort);
        return super.addSpecSort(params, modifiedPageable);
    }
}
```

## Validation / required fields

The editor integrates standard Java validation [jakarta.validation](https://www.baeldung.com/javax-validation). It is therefore necessary to set the required validation annotations in ```JPA Beane```:

```java
@Entity
@Table(name="url_redirect")
public class UrlRedirectBean extends ActiveRecordRepository implements Serializable
{
    @Column(name="old_url")
	@NotBlank
	@Size(max=255)
    String oldUrl;
}
```

Most common annotations:

```java
@NotBlank //nepovoli ani whitespace
@NotEmpty //povoli whitespace
@Size(min=5, max=255) //povolene 5-255 znakov
@Email //validuje email adresu
@Pattern(regexp = "^.+@.+\\.") //validuje podla zadaneho regularneho vyrazu
@DecimalMax(value="200") //akceptuje maximalnu hodnotu 200 vratane
@DecimalMin(value="100") //akceptuje miminalnu hodnoty 100 vratane
@Future //zadany datum musi byt v buducnosti, aplikovatelne na Date objekty
@Past //zadamy datum musi byt v minulosti, aplikovatelne na Date objekty
```

Error message capture is implemented in the class [DatatableExceptionHandlerV2](../../../../src/main/java/sk/iway/iwcm/system/spring/DatatableExceptionHandlerV2.java) where the object ```ConstraintViolation``` is converted to text. To be able to edit the error message via WebJET, a translation key is searched for in the method ```getErrorMessage```. If found, it is used, otherwise the standard message from ```jakarta.validation``` is used.

In the translation key, it is possible to use annotation attributes, e.g. ```{min}``` or a specified value such as ```${validatedValue}```.

You can set the error message text for annotations via the ```message``` attribute. However, we recommend entering a translation key, not the text in Slovak directly:

```java
@Pattern(message="components.module.property", regexp = "^.+@.+\\.")
```

When using the ```@Convert``` annotation using an object instead of a primitive value (e.g. ```GroupDetailsConverter```), the ```@Valid``` annotation must be used on the entity. This will then trigger validation of the nested object. The technical problem is that the error is raised in ```group.navbarName```, but such a field does not exist in the data table. The ```DatatableExceptionHandlerV2``` class handles this by generating the value before the ```.``` character in the name of the output JSON object as the field name, for a field containing the ```.``` character in the name, i.e. ```group```. The exception is the field named ```editorFields```, which is left in its original/full form.

If simple validation is not enough for you, you can implement the ```validateEditor``` method:

```java
    /**
     * Prikladova metoda na validaciu dat odoslanych z datatables editora.
     * Metoda je volana pre kazdy odoslaby objekt.
     * Chyby pridava do error objeku pomocou {@link Errors}.rejectValue
     *
     * @param request
     * @param user
     * @param errors
     * @param id
     * @param entity
     */
    @Override
    public void validateEditor(HttpServletRequest request, DatatableRequest<Long, GalleryEntity> target, Identity user, Errors errors, Long id, GalleryEntity entity) {
        if (!user.isFolderWritable(entity.getImagePath())) {
            //objekt errorField je nase T, v tomto pripade GalleryEntity, setuje sa presna property kde sa ma error vypisat
            errors.rejectValue("errorField.imagePath", null, Prop.getInstance(request).getText("user.rights.no_folder_rights"));
            //pre globalnu chybu (netykajucu sa konkretneho fieldu) je mozne pouzit kod:
            //((BindingResult)errors).addError(new ObjectError("global", Prop.getInstance(request).getText("datatable.error.fieldErrorMessage")));
        }
    }
```

If you need to specifically check permissions (e.g. folder permissions for websites), you can implement the `public boolean checkItemPerms(T entity, Long id)` method. The method is called by default for edit/create/delete/perform action/get record operations:

```java
    @Override
    public boolean checkItemPerms(MediaGroupBean entity, Long id) {
        if (InitServlet.isTypeCloud() && entity.getId() != null && entity.getId().longValue()>0) {
            if (GroupsDB.isGroupsEditable(getUser(), entity.getAvailableGroups())==false) return false;
            MediaGroupBean old = getOneItem(entity.getId());
            if (old != null && GroupsDB.isGroupsEditable(getUser(), old.getAvailableGroups())==false) return false;
        }
        return true;
    }
```

## Range check when changing order

The `/row-reorder` endpoint retrieves the entire requested batch from the repository and calls `checkItemPerms` for each record. However, if the table list is also limited by a request parameter or a parent record, such as `formName`, `stepId`, `parentId`, or a category, simply checking each record may not guarantee that all of them fall within the currently displayed range.

In such a controller, implement the method:

```java
protected boolean checkRowReorderScope(HttpServletRequest request, List<T> entities)
```

The method is called after the complete batch has been loaded from the repository and before validating the changed field or changing the entities. The `entities` parameter therefore contains the stored entities, not the values ​​from the request body. The default implementation returns `true` to preserve the behavior of existing controllers.

The implementation must proceed safely and return `false` on invalid input:

- verify the presence and validity of all parameters determining the scope,
- compare this range with each entity in the list,
- verify the current domain, if the entity uses it,
- verify the existence and relationship of the parent record,
- verify that the current user can edit the given scope.

For example, multi-step form items validate the form name, step, domain, and user permissions:

```java
@Override
protected boolean checkRowReorderScope(HttpServletRequest request, List<FormItemEntity> entities) {
    String formName = MultistepFormsService.getFormName(request);
    int stepId = Tools.getIntValue(request.getParameter("stepId"), -1);
    if (Tools.isEmpty(formName) || stepId < 1 || entities == null || entities.isEmpty() || getUser() == null) return false;

    int domainId = CloudToolsForCore.getDomainId();
    for (FormItemEntity entity : entities) {
        if (entity == null || Objects.equals(formName, entity.getFormName()) == false ||
            entity.getStepId() == null || entity.getStepId().intValue() != stepId ||
            entity.getDomainId() == null || entity.getDomainId().intValue() != domainId) return false;
    }

    if (formStepsRepository.getValidStep(formName, Long.valueOf(stepId), domainId).isEmpty()) return false;
    return formsService.isFormAccessible(formName, getUser());
}
```

The client will preserve the parameters from `DATA.url` when constructing the URL for `/row-reorder`. However, these parameters are client-controlled and cannot be considered as proof of authorization. Similarly, it is not sufficient to define the scope only via `addSpecSearch`, as this does not automatically apply to the endpoint `/row-reorder`.

If the method returns `false`, the entire operation is rejected and nothing is saved. `checkRowReorderScope` is a batch-wide check and does not replace `checkItemPerms`, which is still used for permissions on each individual record.

## Error triggering

Programmatically checked errors need to be handled by overloading the ```validateEditor``` method (see example above), where you can perform validations before saving the record. You can identify the type of action from the ```target.getAction()``` (DatatableRequest) parameter.

!>**Warning:** method `validateEditor` is also called for deletion, you can test it as ```if ("remove".equals(target.getAction()) ...```.

In case of an error detected only during saving (e.g. in the ```editItem``` method), you can raise a general error message by calling the ```throwError(String error)``` or ```throwError(List<String> errors)``` method. An example is in [GroupsRestController](../../../../src/main/java/sk/iway/iwcm/editor/rest/GroupsRestController.java).

## Preventing deletion/editing of a record

For some cases it is necessary to prevent editing or deleting a record. It is possible to overload the ```beforeSave``` or ```beforeDelete``` methods, example:

```java
@Override
public void beforeSave(ConfPreparedEntity entity) {
	throwError("datatables.error.recordIsNotEditable");
}

@Override
public boolean beforeDelete(ConfPreparedEntity entity) {
    //zmazat je mozne len planovany zaznam v buducnosti
    if (entity.getId()>0 && entity.getDatePrepared()!=null && entity.getDatePrepared().getTime()>Tools.getNow()) return true;

    throwError("admin.cong_editor.youCanOnlyDeleteFutureRecords");
    return false;
}
```

## Export and import data

To test data export, you can call the `isExporting()` method, which returns the value `true` if data export is currently being performed.

For import, it is possible to modify/validate data by implementing the `preImportDataEdit` method. This method is called before the import itself and it is possible to modify data in it. An example is in the class [EnumerationDataRestController](../../../../src/main/java/sk/iway/iwcm/components/enumerations/rest/EnumerationDataRestController.java).

## Redirect after saving

If you need to redirect the user to another page after successfully saving the record, you can set the URL address by calling `setRedirect(String redirect)`:

```java
    @Override
    public void afterSave(FormsEntity entity, FormsEntity saved) {
        if(entity.getFormSettings().getId() == null || entity.getFormSettings().getId() == -1L) {
            if ("multistep".equals(entity.getFormType())) {
                setRedirect("/apps/form/admin/form-content/?formName=" + Tools.URLEncode(saved.getFormName()));
            }
        }
    }
```

## Expansion versions

There are extension classes for special cases.

### DatatableRestControllerAvailableGroups.java

The class implements rights control for applications whose rights are based on the structure of web pages (the user should only see records that match his/her set rights to the tree structure), or are used in a MultiWeb installation. An example is the setting of media groups, where it is necessary to filter media groups according to the user's rights to the structure of web pages. For example, if the user has rights only to the folder "/Slovensky/Novinky", only the groups that are set to be displayed in this folder should be displayed (and possibly all without restrictions).

The basic usage is similar to the standard `DatatableRestControllerV2`, but you also need to enter the name of the column with the ID value and the name of the column with the list of rights to the website structure into the constructor:

```java
@RestController
@Datatable
@RequestMapping("/admin/rest/media-group")
@PreAuthorize("@WebjetSecurityService.hasPermission('editor_edit_media_group')")
public class MediaGroupRestController extends DatatableRestControllerAvailableGroups<MediaGroupBean, Long> {

    @Autowired
    public MediaGroupRestController(MediaGroupRepository mediaGroupRepository) {
        super(mediaGroupRepository, "id", "availableGroups");
    }

}
```

The `DatatableRestControllerAvailableGroups` class in the `public boolean checkItemPerms(T entity, Long id)` method checks the rights to both the current and original entities to prevent modification of existing entities to which the user does not have rights.

```java
public abstract class DatatableRestControllerAvailableGroups<T, ID extends Serializable> extends DatatableRestControllerV2<T, ID> {
    ...
    @Override
    public boolean checkItemPerms(T entity, Long id) {

        BeanWrapperImpl bw = new BeanWrapperImpl(entity);
        Number entityId = (Number) bw.getPropertyValue(idColumnName);
        String availableGroups = (String) bw.getPropertyValue(availableGroupsColumnName);

        if ((InitServlet.isTypeCloud() || Constants.getBoolean("enableStaticFilesExternalDir")==true) && entityId != null && entityId.longValue()>0) {
            //if it's empty AND it's NOT multiweb then it is available for all domains
            if (InitServlet.isTypeCloud()==false && Tools.isEmpty(availableGroups)) return true;

            if (GroupsDB.isGroupsEditable(getUser(), availableGroups)==false) return false;
            T old = getOneItem(entityId.longValue());
            if (old != null) {
                //check also if original entity is editable, you can't just remove perms and edit entity which not belongs to you
                BeanWrapperImpl bwOld = new BeanWrapperImpl(old);
                availableGroups = (String) bwOld.getPropertyValue(availableGroupsColumnName);
                if (GroupsDB.isGroupsEditable(getUser(), availableGroups)==false) return false;
            }
        }
        return true;
    }
}
```
