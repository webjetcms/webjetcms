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

The `@AiTool` annotation exposes REST operations of a specific controller through the AI tool catalog. The catalog will inherit both the Spring MVC and custom mappings. Methods like `afterSave` remain part of the editor lifecycle.

Controller `ConfigurationController` makes configuration variables available to user with permission `menuConfig`. It maintains access restrictions to specific variables on each call.

The `WebpagesRestController` and `GroupsRestController` controllers provide access to website and folder management to the user with the `menuWebpages` right. You assign them to the assistant using `@group(sk.iway.iwcm.editor.rest.WebpagesRestController)` and `@group(sk.iway.iwcm.editor.rest.GroupsRestController)`. The tools use existing REST operations, including permission checks and saving via the editor.

If it is enough to verify the existence of a page or folder, assign the assistant `@tool(webpages_exists)` or `@tool(groups_exists)`. Both tools are also part of the corresponding controller group. Calling with the argument `{"id":42}` will only return `true` if the user has access to the record. It will return `false` if the record is missing or inaccessible or if the ID is not positive.

When creating a page, the `webpages_add` tool only requires the target `groupId` and `body.title`. WebJET loads the default folder settings, adds optional `body.data`, `body.navbar`, `body.tempId` and `body.publish` as requested, and saves the page via the editor. The response contains the page ID (`id`), the publishing status (`publicationStatus`), and, if a version is saved to history, `historyId`.

When editing a page, the `webpages_edit` tool returns the full editor record. The output field `publicationStatus` has the same values as when the page was created. If the version is pending approval, the status is `AWAITING_APPROVAL` even with a set publishing deadline, and `editorFields.notify` contains a notification about this request. For further editing, do not send `publicationStatus` in the input object `body`.

The `groups_get_all` tool returns only `groupId`, `parentGroupId`, `groupName`, `fullPath`, `defaultDocId` and `tempId` in the `content` field for each folder. When listing according to `groupId`, the list can also include the selected folder itself along with its direct subfolders. The 512 KiB limit applies to the entire response. The tool does not support the `page` or `size` parameters.

When searching by template (`tempId`) or user group (`userGroupId`), `groups_get_all` returns only folders that the user can edit in the current domain. If you also specify `groupId`, the list only includes direct subfolders of the selected folder.

The `webpages_get_all` and `webpages_find_by_columns` tools preserve pagination and return only `id`, `groupId`, `title`, `virtualPath` and `available` for each page in the `content` array. When exceeding the 32 KiB response limit, reduce `size` and load additional results using `page` (numbered from zero). Direct administration REST calls still return full table rows.

Before editing an existing record, load the full record using `webpages_get_one` or `groups_get_one` and preserve its `editorFields`. For `webpages_get_one`, `webpages_edit` and `groups_handle_editor`, the entire JSON response including HTML and editor fields has a limit of 512 KiB. When editing folders in bulk, the limit applies to the entire batch. The catalog skips sums and row moves, and for folders, generic column searches required by the JPA repository.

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

`@AiTool` alone will include write operations. `readOnly = true` will limit both listing and calling to HTTP GET. With `exclude = {"findByColumns"}` you can exclude all mappings of a specific Java method in both modes, including inherited methods. For custom mappings without a specified HTTP method, the catalog will use GET, in full mode, when input with a request body, it will use POST.

If the controller returns a full list and does not support the `page` and `size` parameters, set `@Datatable(clientSidePaging = true)`. This is how configuration and folder controllers are marked, whose frontend uses `serverSide: false`. The default value is `false` for server paging.

For methods with the `Pageable` parameter, the catalog omits `page` and `size` from the input schema and examples, stops adding `size=20`, and rejects these arguments in filters as well. It automatically adds information about paging in the browser and returning the entire corresponding list to the description. The warning is also translated in the administration and added to the own description from `@AiToolDescription`. The `sort` parameter remains available. The annotation describes existing behavior; it does not change direct REST calls or frontend settings. It does not affect methods without `Pageable`.

By choosing `include` you can list the Java methods you want to expose. For a controller that does not inherit from `DatatableRestControllerV2`, this list is mandatory. For example, `AiToolsController` uses `@AiTool(readOnly = true, include = {"preview", "details", "loadSkill"})`.

The assistant editor groups tools by the Java package name after `.components.`. For example, the controller in package `sk.iway.iwcm.components.configuration` belongs to group `configuration`. You can translate its name with the key `components.ai_assistants.tools.group.configuration`. Outside packages `components.<názov>`, each controller has its own group. The assignment is stored in the instruction text. The reference `@tool(...)` selects a specific operation. The reference `@group(...)` expands to the currently available members of the group when run.

If the tool needs simpler input than the existing REST method, you can expose your own handler with the same HTTP method on the same controller. For example, `@AiToolDescription(value = "components.ai.tools.webpages_add.description", replaces = "add")` assigns the name `webpages_add` to the operation `POST /admin/rest/web-pages/add-from-folder`. This handler is accessible through the tool interface. If a legacy client sends the tool arguments that only match the original schema, WebJET calls the original handler. In both cases, the client receives a brief response about the page creation. When calling the original `/add` directly, the client continues to send and receive the full editor record. When the page is created, `publicationStatus` contains one of the values `DRAFT`, `AWAITING_APPROVAL`, `SCHEDULED`, or `PUBLISHED`.

You can describe your own endpoint by annotating `@AiToolDescription` on the mapped method. Specify English text or a translation key as the value. For example, the method description `getAutocompleteDetail` explains how to interpret common and hidden configuration values.

For a POST method that accepts a structured body and only computes the response, you can set `@AiToolDescription` to `readOnly = true`. For example, the `page_builder_library_prepare` tool accepts a selection of text blocks and returns prepared HTML. Chat records such a call as a read. Saving the page is a separate write.

```java
import sk.iway.iwcm.components.ai.tools.AiToolDescription;

// In ConfigurationController
@GetMapping("/autocomplete/detail")
@AiToolDescription("components.ai.tools.configuration_get_autocomplete_detail.description")
public ConfDetailsDto getAutocompleteDetail(@RequestParam String name) {
    // ...
}
```

If you omit the annotation or enter empty text, the catalog will use a translation according to the pattern `components.ai.tools.<kontrolér>_<metóda>.description`, then a description of the standard operation or text derived from the method name. The AI API uses English translations. In the administration, the description will be displayed in the user's language, if there is no English translation.

You can also describe an inherited handler on a specific controller using `@AiToolEndpoint`. In `method`, specify the method name with Spring mapping (for example `getAll`). The catalog will offer the parameters from `query` in the schema and the tool will pass them to the original REST method in the URL. The omitted parameter will preserve the original controller behavior. In `requiredBody`, specify the JSON path to the nested field that the handler needs when saving.

```java
@AiToolEndpoint(method = "getAll", query = @AiToolEndpoint.Query(
    name = "recursive", type = boolean.class, description = "Include pages in subfolders."))
@AiToolEndpoint(method = "edit", requiredBody = "editorFields.groupDetails.groupId")
```

The common description from `@AiTool(description = "...")` will be displayed in the controller row after enabling the **Group by REST controller** option. In the `GET /admin/rest/settings/ai-tools/controllers/all` response, you will find it in the `controllerDescription` field. The `pathPrefix` field contains the common start of the REST paths in the `endpoints` list, for example `/admin/rest/settings/configuration`.

`GET /admin/rest/ai/tools` returns in the field `tools` the definitions of the tools available to the logged in user. In the case of a text protocol, the assistant with manually assigned tools receives a brief list of them and input schemes of the loading tools. In the case of native calls in a saved chat, it also receives at the beginning the schemes of the tools listed directly in the assistant instructions via `@tool(...)`. It can load additional definitions during the processing of the request.

- `ai_tools_preview` (`GET /admin/rest/ai/tools/preview`) returns the fields `name`, `description`, `httpMethod`, `path`, `write` and `version`. If the description is longer than 160 characters, an ellipsis is added after the first 160 characters. This tool can be assigned to the `@tool(ai_tools_preview)` or `@group(ai)` links. WebJET will automatically make it available in the chat if the assistant instructions do not contain a link to the tool or group.
- `ai_tools_details` (`GET /admin/rest/ai/tools/details`) is automatically assigned to the interactive assistant with available tools. It accepts the names of the selected tools, for example `{"names":["configuration_get_autocomplete","configuration_get_autocomplete_detail"]}`. When making a direct GET call, you can repeat the parameter `names`. In the field `tools` you will receive the definitions in the order of selection, including the input schema, target mapping, response type and version. You add the output schema with the parameter `includeOutputSchema=true` in the catalog and when loading details. Unknown and inaccessible names are skipped, repeated names are returned only once.

For a request with a header of `X-WebJET-AI-Assistant`, WebJET verifies the user's permissions and evaluates the references in the assistant's instructions.

- In an interactive chat (`live_chat`) without assignments, the assistant can search for and call all tools available to the user, including writing. Initially, it only gets tools for working with catalogs. It loads the necessary definitions according to the task. Older instructions with a reference to `ai_tools_preview` also work in the same way, if in addition to it they contain at most references to `ai_tools_details`, `ai_skill_preview`, `ai_skill_get_by_name` or `ai_tools_load_skill`.
- If the instructions refer to another tool, group, or skill, the assistant can only use the associated operations allowed to the user. This restriction also applies to the tool overview and details.

For a multi-step task, the model can add an optional field `_progress` to the arguments of a regular call. For example, `1|Vyhľadať stránky|Uložiť koncept` creates a plan and marks the first step. For the next call, the step number, for example `2`, is sufficient. The `2:4/8` entry will add the known number of processed records. WebJET will separate this data before validating the arguments and calling the REST operation. It will determine the step status based on the result. The plan update will thus use the existing model request. For custom tools with the same input field, the tool definition takes precedence.

Without a header, the administrative catalog remains limited by user permissions. Retrieving a definition does not change the assignments or execution permissions. The browser accepts a maximum of 1 MiB per catalog response. If the selected definitions exceed the limit, request them in smaller groups.

The tool version is a SHA-256 hash of its full definition, including input and output schemas. The order of the JSON object keys does not change it. The model should reuse the loaded definition if the name and version match; it will reload it after the version changes or the text is lost from the context. The server stores the full schemas and validates the arguments of each call against them, regardless of the content sent to the model.

The `@skill(...)` links pass a short list of skills to the model: name, description, and content-derived version. In the description, indicate when the assistant should use the skill. If the description is missing, the first 160 characters of the instructions are used for the linked skill. The full text of the skill is not automatically inserted into the instructions of each request. The assistant requests it as needed with the `ai_tools_load_skill` tool with the `{"name":"PageBuilder_1.0"}` argument. The tool is assigned automatically if the assistant has a reference to an available skill; a separate `@tool(...)` or `@group(ai)` reference is not needed. It returns the name, version, and instructions with expanded references. The `tools` array contains, for each enabled tool listed directly via `@tool(...)`, its `name`, `description`, `inputSchema`, `write`, and `version`. The assistant will request schemas from other members of the `@group(...)` group as needed via `ai_tools_details`. If the skill has no such direct link or adding schemas would cause the response to exceed the browser's 1 MiB limit, the server will skip the `tools` field.

If the assistant's instructions in the chat do not contain a reference to a skill, WebJET will make both `cmp_ai_tools` and `ai_skill_get_by_name` available to users with the `ai_skill_preview` and `ai_skill_get_by_name` permissions when building a request. These tools allow you to search for and read skills in the current domain. They do not change saved instructions or tool assignments.

In an interactive chat without assignments, a user with domain skills access via `ai_tools_load_skill` can load the selected skill by name and with the schemas of the allowed tools. When manually assigned, this tool is limited to the assigned skills. When directly `GET /admin/rest/ai/tools/load-skill?name=PageBuilder_1.0`, a header `X-WebJET-AI-Assistant` with the assistant ID and the permission `cmp_ai_button` is required; calling the tool will automatically complete the header. Tool assignments from skills are evaluated on the server even before their text is loaded by the model, so that permission checks are maintained. The server can therefore read the entire instructions from the database when building the assignments; the savings apply to the text of the model being sent.

The retrieved text continues as a tool result. For a chat with context at the provider, it remains in the history and the next step only sends the new tool result. A saved chat will also use the content of attachments from the history when continuing from a confirmed response in the same message. If such a response is missing an identifier, it will send the original content of the attachments along with the tool results. Without this context, the results of the current request, including the retrieved skills, are passed; a new standalone request will retrieve them again as needed. The assistant can only reuse a skill if it has a matching version in the list. A version change or missing text in the context means that it should request the current content. This will skip unused skills, but text left in the history may still count towards billed token consumption.

Backend calls without an interactive tool cycle, such as RAG, receive full instructions for assigned skills directly in the prompt. They do not require loader authorization; skill assignments remain limited to the assistant domain.

The skill text remains a reusable instruction. The `@tool(...)` and `@group(...)` links are expanded, but input macros, such as `{inputText}`, `{userPrompt}`, language or additional parameters, are not replaced with the values of the current request in the loaded text. Leave macros that require automatic substitution in the main assistant instructions so that the old values are not taken over when the skill is used again. The short list of skills is appended only after the main instructions are expanded, so even macro examples in its texts do not insert user input into the list.

You can run the following direct call example in the browser console in the administration under an account with the `menuConfig` right.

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

The `configuration_get_autocomplete_detail` tool requires a variable name in the `name` field. For a value of `"smtpPort"`, it executes `GET /admin/rest/settings/configuration/autocomplete/detail?name=smtpPort`. On each call, WebJET re-verifies the user's access. For a sensitive variable, it omits the values and returns `redacted: true` ; the `configured` field indicates whether the variable has a non-empty value in the running application.

Compose arguments of other tools according to their `inputSchema`. The standard inherited handler `/all` will default to a page size of 20 when server paging. The `configuration_get_all` tool returns the entire available list and rejects both `page` and `size` arguments according to the `@Datatable(clientSidePaging = true)` annotation. For a larger list, use `configuration_get_autocomplete` with the `{"term":"smtp"}` argument and then retrieve the detail by exact name.

Common instructions for assistants with a known ID are to use the available `exists` tool for existence verification, `get_one` for data retrieval, and filtered `find_by_columns`, search, or autocomplete when searching by name. Do not use `get_all` to find a single record: some implementations ignore pagination and may return millions of records. The exception is a list request that cannot be fulfilled by the targeted tool, and where the tool description guarantees a limited scope of response. If the targeted tool is missing, the assistant will ask for the exact ID or explain the missing option.

For an operation with `@RequestBody`, insert data into the `body` property. This allows the editor body to contain the same `action` and `data` fields as when calling `/editor` directly. The limit for a single JSON call is 1 MiB. For larger requests, the API returns HTTP 413.

The `required` field always applies to the object in whose schema it is specified. For example, `webpages_edit` requires the `body` argument and the `title`, `navbar` and `editorFields.groupDetails.groupId` fields in it. The schema can store common or recursive types in `$defs` and refer to them via `$ref` ; these references are part of the type description and are not inserted into the call arguments. The administration expands the references in the **Schema** view and also displays the `body.title` and `body.navbar` paths in the **Required arguments** list. The **JSON** option preserves the exact machine schema. The assistant receives the complete JSON schema, including definitions and nested requirements.

The mandatory fields are derived from the `@NotBlank`, `@NotEmpty` and `@NotNull` annotations, as well as in `DataTableColumnEditor` for the frontend. The generator also reads inherited and `transient` fields accessed via getter/setter and respects JSON property names. The mandatory fields list does not replace editor initialization: the assistant should load the supported default data of a new record before creation, the full record before editing, and preserve the nested data of the editor.

Other rules are verified by the existing backend validation. The assistant receives a response including `fieldErrors`, `error` and notifications, even if it has an HTTP status of 200. If the save is rejected, it should correct the arguments according to the error and repeat the call with the corrected data. An unchanged write is not repeated; in the case of an uncertain result or a possible partial save of the batch, the status is first verified by targeted reading.

When calling `DELETE /{id}` directly, `DatatableRestControllerV2` returns the field `result`. If the controller added notifications via `addNotify()`, the response also contains the list `notify`. For `webpages_delete` and `groups_delete` tools, `result=true` can also mean that a deletion request has been received for approval. Therefore, check the text of the notifications before reporting the result.

AI tool calls `webpages_delete`, `groups_delete` and `groups_handle_editor` with `action=remove` only allow moving to the trash. If the page or folder were to be permanently deleted, the server returns an HTTP 409. The same protection applies when omitting an existing copy from the sent list `editorFields.groupCopyDetails`. If you are not changing the order of the copies, omit the entire field. Direct REST API calls outside of AI tools retain the original behavior.

The browser makes a call to the tool and sends WebJET its name, arguments, HTTP status, and backend response. WebJET determines the result `success`, `validation_error`, `rejected`, `unknown`, or `partial`. It validates the arguments before each new call. The assistant also receives the error of the previous attempt.

When making a native call in a persistent chat, WebJET stores the response identifier and the provider's call identifier. It associates the result with the call by identifier. The provider already has the original arguments in history, so WebJET omits them when sending the result. In case of a validation error, it sends the rejection reason and `executed=false`. The final text response can contain JSON.

If OpenAI returns invalid JSON in the arguments of the offered function, WebJET will ask the model for a fix before running the tool. If the identifier is missing in the call, WebJET will repeat the last request to the model, including the tool result already obtained. There are a maximum of two fixes per decision. Token consumption is counted for each attempt.

With a text protocol, a tool call must contain exactly one decision in JSON format. The question or final answer can be plain text. If the model matches the call with a predicted result, WebJET rejects the entire response. In the case of invalid JSON or arguments, the assistant receives structured feedback with an error, a rejected decision, and the data `executed=false`. The content of the rejected decision is limited to 32,768 characters and any truncation is indicated by `responseTruncated`. The feedback is input data, not a new user request or system instruction.

Rewrite protection does not send the same request a second time. Instead of terminating the task, it provides the assistant with a rejection reason so that it can correct the arguments or choose to read. The same applies to another write after an uncertain or partial result. The number of decision corrections and the number of tools executed remain limited. Retry preserves the original request, attachments, and actual tool results in the provider history or in the input when repeating the request. A separate model for assessing the final response is not called; the interface also displays the actual results of the writes from the backend.

In a saved chat, the extracted attachment content is preserved with the user's original message. Subsequent requests and tool calls also receive the content of the last attached file set and the request they were sent with. This allows the assistant to use the attached article even after the target folder is populated. The content remains the source data; it does not replace the assistant's instructions or the current user request. Reuse does not trigger a new analysis of the same image.

The audit distinguishes between `TOOL_REQUESTED` (prepared call), `ANSWER_COMPLETED` (completed response) and `TOOL_DECISION_REJECTED` (rejected decision). A completed response in itself does not mean successful recording. In the case of rejection, the reason and the original response are recorded within the set limit of the audited content; at the limit `0`, the content is not recorded.

In the event of a provider error in a saved chat, the audit also includes the failure phase (`prepareInput` or `generation`) and its diagnostic message with the login details removed. The diagnostics respect the audited content limit; the user will still see the localized error.

When called via `/call`, the response header `X-WebJET-AI-Tool-Response` indicates the output type of the tool. With type `empty`, a successful HTTP 200 response may come without a body, with type `text` it may contain an empty string. If the assistant arguments violate the input schema, WebJET returns HTTP 400 with header value `invalid-arguments` and a rejection reason in the body. This check occurs before the target method is executed.

If the project protects the target URL with its own servlet filter, its URL pattern must also cover the call to the appropriate tool. A common pattern could be, for example, `/admin/rest/*`. If the container were to skip the target URL filter or choose a different servlet when translating the request, WebJET will reject the call.

### Link to the created entry in the AI chat

If the record has its own address in the administration, add an annotation `@AiToolResultLink` to the DataTable controller with the path to the corresponding screen. For example, for an application with an editor at `/apps/catalog/admin/products/`, one annotation is enough.

```java
@AiToolResultLink("/apps/catalog/admin/products/?id={id}")
```

WebJET replaces `{id}` with the identifier from the returned record. For a standard controller, the same declaration is used for `add` and for the `create` action in the editor. For a custom REST tool, place the annotation directly on the method that creates the record. Chat will also display **Open result** when returning to a saved response.

For a different field name, use `idField`. For example, a folder returns `groupId` and the page tree opens it via the `groupid` parameter. When specifying an existing ID, the controller modifies the folder, so `excludeSubmittedIds = true` omits the reference to such a folder.

```java
@AiToolResultLink(value = "/admin/v9/webpages/web-pages-list/?groupid={id}",
    idField = "groupId", excludeSubmittedIds = true, permission = "menuWebpages")
```

Use an identifier that allows the target screen to find the exact record even after the page refreshes. If it doesn't have such an address, omit the annotation.

When bulk creating, the tool's response header can hold up to 6 KiB of links. In the saved chat history, links are compiled from all confirmed lines of the original response.

## Filtering by domain

If the Spring DATA repository implements the `DomainIdRepository` interface, the `DatatableRestControllerV2` class works with the value `domainId`. When reading and searching for an existing record during import, the domain filter is used in the cloud or when the `enableStaticFilesExternalDir` configuration variable is enabled. When saving via `/editor`, WebJET will complete the domain of the new record and validate the sent `domainId` when updating.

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

In addition to the general method ```addSpecSearch``` (which internally calls the following special methods), it is possible to use methods from the [SpecSearch] class (../../../../src/main/java/sk/iway/iwcm/system/datatable/SpecSearch.java):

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
