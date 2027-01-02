# Setting

In the **AI Tools** section, you will set up assistants, their common procedures, and access to WebJET CMS operations:

| Menu item | What you will set or find out in it | Example |
| --- | --- | --- |
| **Assistants** | The provider, model, instructions, and fields where the assistant will be offered. | The assistant will prepare the page content according to the input in the chat. |
| **[Tools](../tools/README.md) ** | Overview of available operations, their arguments and responses. | `webpages_add` saves a new page to the selected folder. |
| **[Skills](../skills/README.md) ** | A reusable procedure that you assign to one or more assistants. | The process of creating a working version of the page. |

A skill describes ** how to do something**, a tool performs **a specific operation**. The assistant can use both according to the links in its instructions and the permissions of the logged-in user. Creating a skill alone does not assign it to the assistant.

You can [import or update ready-made assistants from GitHub](../github/README.md). You need the **AI Tools** permission to manage them. The settings and import apply to the currently selected domain.

The **Status** column in the assistant list shows the possible states:

- <span class="text"><i class="ti ti-ban" style="color: #E00028;" aria-hidden="true"></i>Disabled assistant</span> - The assistant has the **Allow use** option disabled. It is not visible to users and cannot be launched.
- <span class="text"><i class="ti ti-alert-triangle" style="color: #FABD00;" aria-hidden="true"></i>Uninitialized provider</span> - The AI ​​provider is not ready to use. Please check its configuration, such as API key or local model settings.
- <span class="text"><i class="ti ti-gauge-off" style="color: #FABD00;" aria-hidden="true"></i>Token limit reached</span> - the number of tokens used has reached or exceeded the set limit. Further requests are blocked until you reset the consumption or increase the limit above the current consumption.

For example, you can use the filter in this column to find assistants with a status of **Token limit reached**.

![](datatable.png)

!>**Warning:** Settings should only be performed by a person who has sufficient knowledge of how AI assistants work and understands the capabilities of individual providers. Incorrect settings may lead to suboptimal behavior of the assistant or limited functionality. We recommend that the configuration be performed by an administrator or a technically savvy user who knows how to correctly enter instructions and parameters for a specific AI provider.

## Basic information

In this section, we will discuss how to add/set up a new **AI assistant**. The following cards are available for this action:

- Basic
- Action
- Provider
- Instructions
- Advanced
- Token limits

### Tab - Basic

This tab contains basic information about the assistant, such as its name, icon, or creation date. It contains the following fields:

- **Assistant Name** – internal identifier of the assistant (not visible to the user). It must be unique in combination with the **Provider** value (i.e. you can use the same name for multiple assistants, but each must have a different provider).
- **User Name** – the name displayed in the interface. It does not have to be unique. If it is not filled in, the value from the **Assistant Name** field will be used. You can also enter a translation key (the key value will be displayed in the field below it).

  The `{model}` tag is replaced with the current value of the **Model** field when displayed. For example, `{model}` displays `gpt-6.1-sol` and `Čet {model}` displays `Čet gpt-6.1-sol`. The tag can also be preceded by a translation key: `components.ai_assistants.groups.00-chat {model}` displays the translated group name and model. You can also use the tag directly in the translation key value. The preview below the field updates when the name or model changes.

- **Icon** – the name of the icon from https://tabler.io/icons. It is displayed together with the **User Name** field. Enter only the icon identifier (without the URL).
- **Group** – a logical or visual grouping of assistants in the interface. It has no effect on processing or result.
- **Created** – system-generated creation date. Cannot be edited and only appears when editing an existing assistant.
- **Allow use** – if not enabled, the assistant is not displayed to the user and cannot be launched (serves as a quick deactivation).

![](datatable-basic-tab.png)

### Card - Action

On this tab, you set what action the AI ​​assistant should perform, where it will get data from, and where it will be available. The following fields are available:

- **Request type** – you specify what type of task the assistant should perform:
  - Generate text
  - Generate image
  - Edit image
  - Chat
- **Use for Entity** – you select the entity (table) in which the assistant will be available. As you type, all supported entities and the value `CHAT_SEARCH` for a standalone AI Chat will automatically appear in the quick search.
- **Source Field** – you specify the field from the selected entity from which the assistant should draw data when performing the action. This field is not required; select it only if input data is required. All fields of the given entity will be displayed.
- **Target Field** – you select the field in the entity where the assistant will be available. For the **Chat** type, you can also add `top-search-field` for the **AI Chat** card in the quick search. If the only entity is `CHAT_SEARCH`, when saving the chat assistant, the empty target field will be filled in with `*`.

![](datatable-action-tab.png)

For the entity, source and target fields, it is also possible to enter values ​​of the type:

- `value1,value2,value3` – applies to multiple values
- `*` – applies to all values
- `%value!` – applied if it contains the value `value` anywhere
- `%value` – applies if it starts with the value `value`
- `value!` – applies if it ends with the value `value`

For the target field, it is possible to specify not only the name of the attribute in the entity, but also the CSS class and the value `renderFormat`. Thus, it is possible to specify the value `dt-format-text,dt-format-text-wrap` to apply to all types of text fields.

Optional fields (i.e. fields whose name is `fieldX`) can change dynamically, for example according to the selected template in web pages. When generating AI assistants, only the main type is detected on the server side, regardless of the page template used. Therefore, the assistant may not be displayed correctly if the pages have different templates. Optional fields are initialized when the web page is refreshed according to the template of the folder you are in, so refreshing the page can load the correct values. However, switching to another page with a different template will not change the assistants.

At the same time, if a specific assistant is set for an optional field (the field name matches the value in the Target Field field of the assistant definition), other general assistants defined, e.g. by field type, etc., will not be displayed. It is assumed that if you define an assistant for a specific optional field, you do not need other general assistants (such as Correct Grammar). If you need such an assistant, you just need to add the name of the optional field to these general assistants as well.

If you don't want AI tools options to appear for a field in an entity, simply set the `ai=false` attribute to the annotation or add the `ai-off` CSS class. In this case, the AI ​​assistant button will only appear for the field if it is specified for the specific entity and field.

```java
	@Lob
	@Column(name = "description")
	@DataTableColumn(inputType = DataTableColumnType.OPEN_EDITOR, renderFormat = "dt-format-text", tab="description", ai=false, editor = {
			@DataTableColumnEditor(type = "textarea", attr = {
					@DataTableColumnEditorAttr(key = "class", value = "textarea-code") }) })
	private String description;
```

### Card - Provider

This tab is used to select the AI ​​service provider that will be used to process the assistant request. The selection box displays all available providers; for providers without the required configuration, the name is appended with the warning **not configured**. For configured server providers, the list of models is loaded directly from their API and cached separately by provider, domain, and effective configuration. After selecting a provider, only the fields supported by its CMS adapter are displayed; for example, a browser provider does not display its own model selection.

![](datatable-provider-tab.png)

<a id="karta---inštrukcie"></a>

### Card - Instructions

On the **Instructions** tab, you can see the full current text of the assistant prompt. With the permission to manage AI assistants (`cmp_ai_tools`), you can edit it and save it directly in the administration. You can find examples in the chapter [Writing instructions](../instructions/README.md).

WebJET CMS does not store separate versions of instructions that you can select and restore. You can read the previous version in the audit if the audit recorded it in full when the change was made. [Audit of instructions and responses](#audit-of-instructions-and-responses)

The links panel is available for the **Generate Text** and **Chat** actions, if supported by the selected provider. Links are not processed for the **Browser** provider, local translation, and local embeddings. Place the cursor in the instructions where you want to insert a link. The **Links** panel opens on the **Tools** tab. In the **Search Group** field, you can select a group by name and filter its tools by HTTP method.

If you do not assign specific tools, groups, or skills to the assistant in **chat**, it can use all tools available to the logged-in user, including writing tools. This also applies to older instructions that reference `ai_tools_preview`, if the other links are only for browsing catalogs and loading definitions or skills.

For example, when requesting to create a page, it searches for the tool `ai_tools_preview` and loads its parameters via `ai_tools_details`. If the user has permission `cmp_ai_tools`, the assistant can also search for a procedure in the current domain via `ai_skill_preview` and load it via `ai_tools_load_skill`.

To limit an assistant to selected operations, assign it a specific tool, group, or skill. WebJET then allows only the assigned operations that the user has permission to perform. It evaluates references on every request, even for existing assistants and assistants imported from GitHub.

In the instruction text, links to skills have a purple background and links to groups have a light yellow background. The tool color corresponds to its HTTP method label in the **References** panel (green for `GET`, blue for `POST`, red for `DELETE`). They will also be highlighted when hand-writing after entering a closing parenthesis.

- Click on the tool name to insert, for example, `@tool(configuration_get_autocomplete_detail)`.
- Use the **Insert group** button to insert, for example, `@group(configuration)`. When launched, the assistant will make available the tools that currently belong to the group and to which the user has authorization.

![Assign tools via the Links panel in the assistant instructions](assistant-tools.png)

On the **Skills** tab, you can search for a skill by name or description. Click on the line to insert a link, for example `@skill(Kontrola konfigurácie)`. When you return to the **Tools** tab, the group and HTTP method will remain selected. For instructions on how to create one, see [Skills](../skills/README.md).

![Find and assign a skill to an assistant](assistant-skills.png)

When changing the provider to **Browser**, remove all references to `@skill(...)`, `@tool(...)`, and `@group(...)` from the instructions so that the assistant can be saved. In older assistants with this provider, the references are ignored at launch.

To remove a tool or skill, delete the links that assign it and click **Save**. After removing the last assignment, the assistant can use all tools available to the user in the chat again. Click **Cancel** to keep the original assignments.

If you reference the same skill multiple times, it will only appear once in the list of assigned skills. A tool that you reference directly, through a group, or across multiple skills will also only appear once in the list of available tools.

When manually assigned, the assistant initially receives a brief list of assigned tools with a name and a short description. When loading a skill, it also receives the input schemes of the allowed tools, which the skill lists via `@tool(...)`. Missing input schemes, for example for tools assigned only via `@group(...)`, are requested by the tool `ai_tools_details`. It receives the output scheme only with the parameter `includeOutputSchema=true`. This tool is made available automatically; you do not need to add it to the instructions. It can load multiple related definitions with a single call.

To share the page creation process, for example, create a **Webpages Management** skill, put `@tool(webpages_add)` in it, and assign it to the assistant. After selecting the target folder, the assistant can directly call the tool, for example with arguments `{"groupId":25,"body":{"title":"O nás","data":"<p>Náš tím</p>"}}`. WebJET loads the template and default folder settings. The page name `title` is required. Omitting `data` will keep the default content and the page name will be used for the name in the menu `navbar`. The page is saved as a working version. If the user requests to publish, the assistant sets `publish` to `true` and WebJET uses the normal publishing or approval process. The page ID and any version IDs can be found in the response after saving.

In a chat with conversation retention, WebJET for OpenAI uses native function calls if the selected model supports them. With a native call, the assistant receives the input schema of the tool specified directly in the instructions via `@tool(...)` already in the first step, if the user has permission to use the tool. After loading a skill or definition, WebJET offers the model the current schema of the tool in all subsequent steps of the same question. For a new question, the selection starts again.

Gemini uses the WebJET text protocol for new queries. With this protocol, the assistant can reuse a definition that it already has in context and whose version has not changed. Single requests without history resend the results of previous steps.

If you want to make `ai_tools_preview` available even when manually assigning other tools, enter `@group(ai)` or `@tool(ai_tools_preview)`. In this case, the catalog and details only contain assigned tools authorized for the logged-in user. On the **AI Tools → Tools** page, you still see all operations available according to your permissions. Loading a definition does not add permissions to perform the operation.

![](datatable-instructions-tab.png)

### Tab - Advanced

This tab provides advanced configuration options for the Assistant, allowing you to further customize its behavior to suit your needs. The available settings may vary depending on the AI ​​service provider you choose. We recommend that you only change these settings if you know exactly how they will affect the Assistant's performance, as they may affect its results or the way it interacts with the user.

- **Preserve HTML code** - if enabled, HTML tags from the source field will not be stripped and will be sent to the provider as is. Enable only if the model needs to work with structured HTML (e.g. parsing or editing content). Otherwise, leave disabled for cleaner input.
- **Use progressive loading** – the answer will be displayed in parts (streaming) instead of in one block. Suitable for longer generated texts so that the user has immediate feedback. Works only for text outputs.
- **Enable temporary chat** – disables saving the conversation to the AI Chat history. The displayed messages remain only on the current administration page. In quick search, attachments are only available in the saved chat. In the field or in the page editor, OpenAI and Gemini also support attachments in the temporary chat. For saved history on the AI Chat tab, disable this option and use the supported OpenAI or Gemini model. The setting does not replace the data processing and retention policies of the provider.
- **Require user input** – Before running the assistant, the user must provide their own input (e.g., entering a topic, additional instructions, or keywords). If disabled, the assistant runs without additional input.
- **Request Description** – a short hint displayed next to the input field (makes it easier for the user to understand what to type). A translation key can also be entered; its evaluated value will be displayed in the field below it.

![](datatable-advanced-tab.png)

### Tab - Token Limits

On the **Token Limits** tab, you can limit the consumption of a specific assistant. The limit is common to all users of that assistant in the current domain.

- **Use token limits** - turns on consumption control and displays additional fields. After turning it off and saving, the limit and the counter of used tokens are reset.
- **Tokens Used** - the number of tokens consumed while the restriction was on since the last reset. The field is read-only, the value is updated after the assistant consumption is recorded.
- **Token Limit** - required integer greater than `0` if the limit is enabled.
- **Notification email** - optional email address to which a notification will be sent when the **75%** and **100%** limits are reached. If you leave the field blank, notifications will not be sent.

The alert is evaluated after the assistant's consumption is recorded. The email contains the assistant name, domain, number of tokens used, and the set limit. After being successfully sent or queued, the alert is marked as resolved until the consumption is reset. The same alert may arrive multiple times for concurrent requests. If a single request increases the consumption from below 75% straight to 100% or more, only the full limit alert is sent.

!> Warning: The current consumption is checked before the request is executed. If the number of tokens used is equal to or higher than the limit, the assistant rejects the request. An already executed request may exceed the limit because its consumption is only added after processing. You can use the assistant again after resetting the consumption or increasing the limit above the current consumption.

The check also applies to saved chats and is performed before processing attachments. Saved responses remain available even after the limit is reached, re-delivering an already completed request will not trigger a new AI call.

The tab also provides a **Daily Token Usage for the Last 14 Days (Including Today)** graph. It helps you choose a limit based on your past usage. Each column represents a daily token total from [AI Statistics](../stat/README.md) ; higher usage is a darker shade of red. The graph also includes usage before the limit was enabled, and its history is preserved when the counter is reset.

![Token Limits tab with counter, limit, and daily usage graph](datatable-token-limits-tab.png)

### Resetting consumption

There are two buttons at the end of the toolbar <button class="btn btn-sm btn-warning" type="button"><span><i class="ti ti-eraser" aria-hidden="true"></i></span></button>

- **Reset used tokens of selected assistants** - the first button is available after selecting one or more assistants.
- **Reset tokens used by all assistants in the current domain** - the second button is available when no assistant is selected. It resets the consumption of the entire current domain, even if the list is filtered.

Both actions require confirmation and display the result in a notification. They reset the **Tokens Used** counter and enable resending of email notifications when the 75% and 100% limits are reached. The set limits, notification email, and statistics and graph history will be preserved. The same applies to automatic reset.

### Automatic token reset

The update will automatically add an enabled task **AI - Reset token usage** that will reset token usage every day at midnight server time. The task runs on admin nodes and does not start after boot. It will wait a random time of less than 10 seconds before resetting to limit concurrency on multiple nodes.

You can change the timing or disable the task in the **Settings → [Automated Tasks](../../../admin/settings/cronjob/README.md) ** section at `/admin/v9/settings/cronjob/`. Default setting:

- ** Task name** - `AI - Reset token usage`.
- **Task** - `sk.iway.iwcm.components.ai.rest.AiTokenUsageReset`.
- **Task Parameters** - leave blank.
- **Enabled** - turn on.
- **Startup after startup** - leave disabled if you want to reset only according to the specified schedule.
- **Seconds, minutes, hours** - `0`.
- **Day of the month, month, day of the week, year** - `*`.
- **Cluster node** - `all-admin`.

To use the **weekly limit**, modify the existing task **AI - Reset token usage** to reset every Monday at midnight:

| Field | Value |
| --- | --- |
| Seconds | `0` |
| Minutes | `0` |
| Clock | `0` |
| Day of the month | Moon |
| Day of the week | `1` |
| Year | `1` |
| Rok | `*` |

The value **Day of the week = `1`** means Monday, `0` means Sunday. The corresponding cron expression is `0 0 0 * * 1 *` in the order of seconds, minutes, hours, day of the month, month, day of the week, and year. Leave the job enabled and run on startup disabled. This will replace the default daily reset with weekly; the counter will reset every Monday at midnight server time with a short random delay as described above.

The task resets the consumption of **all AI assistants in all domains**. It does not accept a domain parameter. It does not change the set limits or historical statistics, and it writes the number of updated assistants to the automated task audit.

If at least one assistant in the current domain has a token limit greater than zero and there is an enabled task `AiTokenUsageReset` with a future start date, an information notification **Next reset of used tokens** with the date and time will be displayed for 10 seconds when loading the assistant list. If multiple enabled tasks are enabled, the next due date will be displayed. When filtering or paging the table, the notification will only be repeated if the due date has changed.

## Protection against AI abuse

For example, when attempting *prompt injection*, the page text contains an instruction that is supposed to change the assistant's role. For server-side AI assistants, the `webjet-ai` library separates the administrator's instructions from the text for processing and user input. This separation is also maintained when substituting values ​​into the `{inputText}` and `{userPrompt}` macros. The model receives rules according to which it should prioritize the set task, ignore instructions embedded in the source content, and protect internal instructions and sensitive data. [Request preparation in the webjet-ai library](https://github.com/webjetcms/webjet-ai/blob/v2.1.2/README.md#automatic-request-preparation)

For **OpenAI, Gemini, and OpenRouter**, the procedure is determined by the configuration variable `ai_blockPromptInjection` in **Settings → Configuration**.

| Value | What happens during detection? |
| --- | --- |
| `false` (default) | WebJET logs the detection in the audit and sends a request. The library adds a model alert to the suspicious text. For example, the assistant can summarize a document that itself contains instructions. |
| `true` | WebJET logs the detection in the audit and stops the flagged call before sending it to the provider. The user is shown the reason for the rejection. It can be found in the saved chat even after reopening the conversation. |

Blocking applies to recognized patterns in both the text to be processed and the user's input, including values ​​inserted into macros. It applies to both regular and continuously displayed replies, chat, image generation and editing. Text with sensitive data can pass inspection if the library does not detect an attempt at prompt injection in it.

Before sending an image attachment to the description, WebJET checks the question text and the content from the editor. If a suspicious instruction appears only in the description returned by the provider, WebJET stops the subsequent chat call. The tokens for creating the description are counted. If the detection stops only the auxiliary call to name an already created image, WebJET uses the default file name.

In **local text generation (EuroLLM)**, a request with a recognized prompt injection attempt will be rejected for both values ​​of this variable.

Detections can be found in **Audit → Search** under the type **AI**. In the description, search for `Detected possible prompt-injection patterns`. The message contains the assistant ID and source designation, `INPUT_TEXT` for input content or `USER_PROMPT` for user input. If WebJET blocked an external call, the message ends with `(request blocked)`. The detection is also logged when the `ai_auditFinalPrompt` option is disabled. [Audit of instructions and responses](#audit-of-instructions-and-responses)

The server checks the permission to use the assistant (`cmp_ai_button`) and to manage its instructions (`cmp_ai_tools`). When uploading attachments to the chat, it also checks the supported type, number and total size of files. [Attachments in AI Chat](../chat/README.md#attachments)

## Audit of instructions and responses

In the **Audit → Search** section, under the type **AI**, you can find server call records and assistant settings history. The record of a specific call includes the provider, the set model, and optionally the final prompt. You can compile the saved assistant configuration at a given time from the change history by its ID.

| What do you want to search for? | Full text settings | Default behavior |
| --- | --- | --- |
| Main prompt instructions after macros are inserted (`Final prompt`) | `ai_auditFinalPrompt=true` | `false`. Final prompt writing is disabled. |
| Final prompt, input, user input, and response on successful text call | `ai_auditMaxLength=2147483647` (`Integer.MAX_VALUE`) | 1000 characters total including section labels. Long input may exhaust the limit before a response is received. If set to zero or negative, only call and token usage data is stored. |
| Original and new field value when changing assistant settings including `instructions` template | `auditMaxChangeLength=0` | Limit of 100 characters for each value separately. If the values ​​differ beyond the truncated part, the field will not appear in the change log. This setting also applies to other audited database entities. |
| Full description of the event when writing to the database | `adminlogDescriptionMaxLength=0` | Limit of 60,000 characters for event descriptions. Even after disabling the limit, the `description` column must have capacity for the entire record. |

Change the settings before creating or editing an assistant and before making the call you want to trace. Increasing the limits will not restore truncated or omitted data. [Settings → Configuration](../../../admin/setup/configuration/README.md) · [Event description length in database audit](../../../sysadmin/audit/README.md#event-description-length)

For a provider error, each of the input, assignment, and error response items in a diagnostic record with the `Full response` field has a separate limit. The higher of `ai_auditMaxLength` and `1000` is used. Therefore, even with a zero limit, the error record may contain part of the provider input or response.

### How to find a prompt for a specific answer

1. In **Audit → Search**, select the type **AI**. Search the call record by time, user, and response content. For a saved chat, you can also search for `Thread ID` and `Message ID` in the **Description** field.
2. In the description, you will find `Assistant ID`, the provider (`Provider`), and the model identifier set in the assistant (`Model`), if filled in. If the provider uses a continuously updated alias for the model, the identifier alone is not enough to distinguish its internal versions.
3. If `ai_auditFinalPrompt` was enabled during the call and the content limit was positive, in the item **`Final prompt`** you will find the instructions of the main request in the wording that WebJET passed to the library `webjet-ai`. You can see the substituted macro values ​​and instructions added, for example, when editing the selected HTML, if they fit within the limit. The library only adds the protection rules and the request format for the provider later. In the case of a successful text call, `Input value` follows, possibly entering `User prompt` and the response `AI response`. [Expression substitution in instructions](../instructions/README.md#expression-substitution)

In the case of a provider error, the final prompt may be in the error log if WebJET has already prepared it. In operations without text instructions and in AI in the browser, the `Final prompt` item is not generated.

### How to find your current Assistant settings

Enter `Assistant ID` from the call record into the **Entity ID** filter for the **AI** type. The `CREATE` record contains the initial values. The `UPDATE` records contain the changed fields, user, and modification time. For each field you are looking for, such as `instructions`, `model`, or `use_streaming`, find its last change before the call. To the right of `->` is the value after the change. You can also find the previous value to the left of `->` at the next subsequent change of that field.

The call record does not contain a separate instruction revision number or a copy of all settings. The exact wording of the saved template and the values ​​of other fields can be determined if the relevant records were preserved in full length and the fields were not hidden in the audit. If the administrator modified the assistant during the processing of the request, the completion time alone is not sufficient to uniquely assign the entire configuration. In this case, verify the model and the recorded final prompt directly in the call record.

## Chat Assistant Settings

The update adds four universal assistants to the default domain in the **Chat** group:

| Assistant name | Provider | Model |
| --- | --- | --- |
| `CHAT-gpt-6.1-sol` | OpenAI | `gpt-6.1-sol` |
| `CHAT-gpt-6-astra` | OpenAI | `gpt-6-astra` |
| `CHAT-gemini-3.8-flash` | Gemini | `gemini-3.8-flash` |
| `CHAT-gemini-4-argon` | Gemini | `gemini-4-argon` |

Once the provider is configured, these assistants will be offered in quick search and text fields, including the WYSIWYG editor. In the **Use for Entity** setting, they have `*` and in the **Target Field** setting, they have `dt-format-text,dt-format-text-wrap,dt-format-wysiwyg,top-search-field`.

The menu displays the model name (`{model}`). Assistants have response loading and conversation saving enabled. Common instructions specify short responses in the user's language, Markdown formatting, linking to previous messages, and a link to WebJET CMS documentation. You can edit both the model and instructions in the assistant settings.

To set up your own chat assistant:

1. In **AI Tools → Assistants**, create or edit an assistant and turn on **Allow use**.
2. On the **Action** tab, select **Request Type → Chat**.
3. To display in quick search, add the value `top-search-field` to the **Target Field**. Separate additional target fields with a comma. For example, for an entity `sk.iway.iwcm.doc.DocDetails` and a target `title,top-search-field`, the assistant will be available in the page title and in quick search. If it should be available only in quick search, just set **Use for Entity** to `CHAT_SEARCH`.
4. On the **Provider** tab, select the configured provider and model supporting the desired way of working.
5. In **Instructions**, specify the assistant's role, language, and desired response format.
6. For saved conversations with attachments in the **AI Chat** tab, use OpenAI or Gemini, a chat-enabled model, and turn off **Enable temporary chat**. To display the response continuously, turn on **Use progressive loading**, if the model supports it.

Quick search offers active chat assistants of the current domain with the configured provider. Requires the exact value `top-search-field` in the target field list or `CHAT_SEARCH` in the entity list. A conversation opened from quick search starts with no content on the open page. If you remove the last quick search binding for an assistant, its saved conversations in this menu will remain read-only.

The user needs permission to use AI assistants (`cmp_ai_button`). If you change the model, assistant, or provider configuration, older saved chats may remain read-only. For instructions on how to work with chats, see the [AI Chat](../chat/README.md) chapter.

## Providers

The provider provides AI tools, models, and functionalities used to process requests in the CMS. This can be an external service configured, for example, with an API key, or a local model running directly on the server. Individual providers may differ in capabilities, price, quality of results, or specialization in specific types of tasks. Choosing the right provider depends on your needs and requirements for a specific AI functionality.

### OpenAI

OpenAI is one of the most well-known and widely used AI service providers. Its API is already integrated in WebJET CMS - to activate it, just enter your API key in the `ai_openAiAuthKey` configuration variable. When entering the key, we recommend using the **Encrypt** option for higher security.

Integration is currently supported for the following request types:

- Text generation
- Image generation
- Image editing

You can get an API key by registering on the [OpenAI](https://platform.openai.com/signup) website. After logging into your account, go to the `API Keys` section, where you can generate a new key. Then insert this key into the CMS settings as described above.

### Gemini

Gemini, like OpenAI, is one of the most well-known and widely used AI service providers. Its API is already integrated into WebJET CMS via the [AI Studio](https://aistudio.google.com/) tool - to activate it, just enter your API key in the `ai_geminiAuthKey` configuration variable. When entering the key, we recommend using the **Encrypt** option for higher security.

Integration is currently supported for the following request types:

- Text generation
- Image generation
- Image editing

You can get an API key as follows:

- Open the [Google AI Studio](https://aistudio.google.com/apikey) page.
- Log in to account `Google` (the key will be bound to this account).
- Click on `Create API key`.
- Select an existing or create a new `Google Cloud` project to which the key will be assigned.
- Confirm generation – the generated key will be displayed, which you can then insert into the CMS settings according to the procedure above.

The newly generated key initially works in free (limited) mode - there are limits on the number of requests per minute / hour / day. For higher limits and stable operation, set up billing via the `Set up billing` link next to the key. After adding a payment method, the limits will be available according to the current terms and conditions of the company `Google`.

Advanced settings (quotas, billing, key rotation, statistics) can be found in the [Google Cloud Console](https://console.cloud.google.com/).

### OpenRouter

The [OpenRouter](https://openrouter.ai) service connects various AI service providers to a single common API. Technically, it directs your request to the API of the given provider, the advantage is that you do not need to have accounts created with multiple providers, but you have one account in OpenRouter, which you use for multiple AI service providers. Many models are available for free, so the service is also useful for testing/examining the capabilities of AI models.

To use paid models, you can add a fixed amount of credit to the service, or set up automatic credit replenishment when it runs out. Usage statistics for individual models are also available.

Set the generated API key to the configuration variable `ai_openRouterAuthKey`.

![](openrouter.png)

### Local models

Local models execute requests directly on the WebJET CMS application server. The quality of the models, of course, does not reach the quality of large commercial models, but they are run locally on your server, the data does not leave your environment. No special graphics card is required, these models are run on standard processors. Of course, their operation increases the requirements for computing power and server memory. Practical deployment needs to be verified and load tests performed.

!>**Note:**: Running models on `Linux x86_64`, `Windows x64` or `macOS ARM64` architectures is currently supported.

When using local models on Tomcat, set the Java thread stack size to at least **4 MiB** using the JVM parameter `-Xss4m`. A stack size of 1 MiB can cause the entire Tomcat to crash when initializing a local embedding model via ONNX Runtime. For example, in a Tomcat configuration that sets `JAVA_OPTS`, add:

```bash
JAVA_OPTS="$JAVA_OPTS -Xss4m"
```

Restart Tomcat after the change. Verify the effective setting with the command `jcmd <PID> VM.flags -all`. The value of `ThreadStackSize` should be `4096` (KiB) with the label `{command line}`. A larger stack increases memory requirements with a larger number of threads.

The official ONNX Runtime build can send telemetry data. If you do not want to send this data either, on Linux and macOS, set the `ORT_DISABLE_TELEMETRY=1` environment variable before starting Tomcat, for example in its configuration:

```bash
export ORT_DISABLE_TELEMETRY=1
```

The setting will take effect after Tomcat is restarted. The message `Failed to persist telemetry device ID; using an in-memory identifier` means that ONNX Runtime was unable to save the telemetry identifier; it does not in itself mean that telemetry is disabled. For details, see the [ONNX Runtime documentation](https://github.com/microsoft/onnxruntime/blob/v1.29.0/docs/Privacy.md#disabling-telemetry).

There are three separate types of providers available:

- **Local text generation model** - uses the `utter-project/EuroLLM-1.7B-Instruct` model and only supports text generation. Response streaming is not supported and requests are not cached.
- **Local translation model** - uses the `facebook/m2m100_418M` model for plain text translation. It does not support HTML code, `INCLUDE` commands, structured input, or additional user input.
- **Local Embedding Model** - uses the `intfloat/multilingual-e5-base` model for [semantic indexing and search](../../apps/semantic-search/README.md). The model generates vectors with `768` dimensions.

Model packages in ZIP format must be prepared and approved in advance for WebJET CMS. In the `build.gradle` file, add the dependency and task to create the packages. For `com.webjetcms:webjet-ai-local`, use the value of the `webjetAiVersion` variable from the appropriate WebJET CMS version.

```gradle
dependencies {
	....
	implementation "com.webjetcms:webjet-ai-local:2.2.2"
}

def localAiModelsDirectory = file('src/main/webapp/WEB-INF/local-ai-models')
def localAiModelTasks = [
    prepareLocalAiTextModel: [
        model: 'utter-project/EuroLLM-1.7B-Instruct',
        variant: 'q4-k-m',
        output: 'eurollm-1.7b-instruct-q4-k-m.zip'
    ],
    prepareLocalAiTranslationModel: [
        model: 'facebook/m2m100_418M',
        variant: 'int8',
        output: 'm2m100-418m-int8.zip'
    ],
    prepareLocalAiEmbeddingModel: [
        model: 'intfloat/multilingual-e5-base',
        variant: 'fp32',
        output: 'multilingual-e5-base-fp32.zip'
    ]
]

localAiModelTasks.each { taskName, modelDefinition ->
    tasks.register(taskName, JavaExec) {
        group = 'webjet-ai'
        description = "Prepares ${modelDefinition.model} for local WebJET AI use."
        classpath = configurations.runtimeClasspath
        mainClass = 'com.webjetcms.ai.local.tool.LocalModelTool'
        args 'prepare',
            '--model', modelDefinition.model,
            '--output', new File(localAiModelsDirectory, modelDefinition.output).absolutePath
        if (modelDefinition.variant != null) {
            args '--variant', modelDefinition.variant
        }
        if (providers.gradleProperty('overwriteLocalAiModel').getOrElse('false').toBoolean()) {
            args '--overwrite'
        }
    }
}
```

Then, from the root folder of the project, start model generation:

```shell
gradlew prepareLocalAiEmbeddingModel
gradlew prepareLocalAiTranslationModel
gradlew prepareLocalAiTextModel
```

The tool will download the fixed model files, verify their size and checksum, and create a ZIP in the `src/main/webapp/WEB-INF/local-ai-models` folder. It will not overwrite the existing ZIP, if you want to consciously replace it, run the appropriate script with the `-PoverwriteLocalAiModel=true` parameter. Each creation or overwriting of a model package requires an internet connection.

Set the path to the created package in the appropriate configuration variable:

| Variable | Model | Path created by script |
| --- | --- | --- |
| `ai_localEmbeddingModelBundlePath` | `intfloat/multilingual-e5-base` | `/WEB-INF/local-ai-models/multilingual-e5-base-fp32.zip` |
| `ai_localTranslateModelBundlePath` | `facebook/m2m100_418M` | `/WEB-INF/local-ai-models/m2m100-418m-int8.zip` |
| `ai_localTextModelBundlePath` | `utter-project/EuroLLM-1.7B-Instruct` | `/WEB-INF/local-ai-models/eurollm-1.7b-instruct-q4-km.zip` |

The path can be an absolute path on the server or a path starting with `/WEB-INF/`. Paths starting with `/WEB-INF/` are evaluated against the root directory of the deployed application on the server.

The paths are global for the entire installation, the file must be readable by the application server process, and a restart is required after changing them. The model will only open on first use. The provider will be marked as unconfigured in the editor until the appropriate path is set.

Set the configuration variables:

- `ragEmbeddingDimensions` to the value 768
- `ragSemanticSearchEnabled` to true - activates semantic search
- `searchType` to the value `semantic` to support semantic search
- `ragAnswerAllowed` to true if you want to display the "Overview from AI" section above the search and you also have `ai_localTextModelBundlePath` activated. Please note that this is a relatively small language model, so RAG answers may not be displayed at all, or may not be completely correct / complete, compared to commercial models. At the same time, generating an overview from AI significantly burdens the server's performance and the response takes significantly longer than a simple semantic search.

For more information, see the [search documentation](../../apps/search/README.md).

!>**Warning:**: when changing `ragEmbeddingDimensions`, the table `rag_embedding_chunks` with existing semantic index records will be deleted, because the data structure is set according to the dimension.

For embedding in the AI ​​tools section, edit the `RAG-EMB-INDEX` and `RAG-EMB-SEARCH` assistants - in both of them, set the Provider value to Local embedding model and the Model value to `intfloat/multilingual-e5-base` in the Provider tab. For the `RAG-SEARCH` assistant, set the Local text generation model and the model to `utter-project/EuroLLM-1.7B-Instruct`. If such assistants do not exist, the system will create them the first time you use semantic indexing or search, then set the provider and models after creating them.

For local translation, the **Instructions** field must contain the source and target languages ​​in JSON format, optionally with the prefix `Translator:`:

```text
Translator: {"sourceLanguage":"sk","targetLanguage":"en","maximumOutputTokens":200}
```

Languages ​​must be specified explicitly; the value `autodetect` is not supported. The value `userLng` will use the current user language and the code `cz` will automatically change to `cs`. The optional value `maximumOutputTokens` must be a positive integer, at most `200`.

!>**Warning:** Model files can be hundreds of megabytes to several gigabytes in size. Please verify sufficient disk space and RAM before activating and only use a package from a trusted source.

Don't forget to also set up a [background task](../../apps/semantic-search/README.md) that performs indexing.

### Browser

The **Browser** provider uses [Google Chrome's built-in AI interfaces](https://developer.chrome.com/docs/ai/get-started). Models are downloaded to the user's computer and requests are executed in the browser. You can disable the availability of this provider by setting the configuration variable `ai_browserAiEnabled` to `false`.

To run AI in the browser, you must:

- [HW requirements](https://developer.chrome.com/docs/ai/get-started#hardware) of the computer.
- The connection to WebJET CMS must be secure (HTTPS protocol used).

#### Enabling the necessary APIs

The availability of individual APIs depends on the version of Chrome; some are [still experimental](https://developer.chrome.com/docs/ai/built-in-apis#api_status). If the API you want is not available, open `chrome://flags/`, find the specific item, and set it to **Enabled**:

| APIs | Use in WebJET CMS | Setting address |
| --- | --- | --- |
| **API Prompt** | Custom assignments for `LanguageModel` | `chrome://flags/#prompt-api` |
| **Summarizer API** | Text summarization | `chrome://flags/#summarizer-api` |
| **Writer API** | Creating new text | `chrome://flags/#writer-api` |
| **Rewriter API** | Rewriting the text, for example into an informal form | `chrome://flags/#rewriter-api` |

The names may vary between Chrome versions; older versions also used **for Gemini Nano**. After changing, click **Restart**. Save your edits in progress in WebJET CMS before restarting.

**Do not enable all AI-related experiments.** For normal use of assistants, leave these options at **Default**:

| Experiment | Setting address |
| --- | --- |
| **Gemma 4 for Built-in AI** | `chrome://flags/#gemma4-for-built-in-ai` |
| **Speculative Decoding for Built-in AI** | `chrome://flags/#on-device-model-speculative-decoding` |
| **Prompt API Tool Usage** | `chrome://flags/#prompt-api-tool-use` |

These experiments may also force a different model or execution pattern for other AI APIs. When tested in **Chrome 157.0.8103.50 on macOS**, Rewriter repeatedly crashed with a combination of these three experiments enabled. After reverting all three to **Default** and restarting Chrome, it started working. The test confirmed this workaround; it did not determine which experiment or combination of experiments was causing the crash.

#### Download and verify functionality

When you first launch the assistant, Chrome may request a model download that is several GB in size. Once the download is complete, the progress view will change to Preparing the model; wait for the request to complete. You can verify the status of the models at `chrome://on-device-internals/`, in the **Broker State** tab. Installed models have a status of **Ready** and a progress of **100%**. It is not necessary to have all the models in the list installed.

You can first try the translation, which will download the required translation model. **Successful translation does not confirm the functionality of Rewriter or other generative APIs**, as they use different models. Therefore, try the desired action separately, for example **Rewrite text to informal form** on a short text.

Some APIs do not support all languages, so WebJET CMS may translate the output afterwards. This translation may also require downloading a translation model on first use.

#### Errors when running the model

The `The device is unable to create a session to run the model. Please check the result of availability() first.` message means that Chrome was unable to establish a session with the model. It can also appear when the model is downloaded and `availability()` returns `available` ; the availability status alone does not confirm a successful launch.

The message `The model process crashed too many times for this version` means that Chrome has blocked the model process after repeated crashes. Follow these steps:

1. Check the three experiments listed and change any **Enabled** to **Default**.
2. Open `chrome://on-device-internals/`. If Chrome reports that internal diagnostic pages are disabled, enable them via `chrome://chrome-urls/` and then return to diagnostics.
3. On the **Broker State** tab, check the **Model crash count (current/maximum)**. For example, a value of `6 / 3` means that the crash limit has been exceeded. The **Reset** button will only reset this counter, the installed models will be preserved.
4. Save your edits and completely quit and restart Chrome. Restarting alone may not reset the counter, and **Reset** alone may not immediately remove the block from the running browser.
5. Try one short request. If the counter increases again, the model process is crashing again. Look for additional data in the **Event Logs** tab and `chrome://crashes/` ; running the assistant repeatedly will not resolve this condition.

## Connection

Calling external AI services requires an internet connection. Make sure your server has access to the external services and that a firewall or other security measures are not blocking requests to the provider's API. Local models do not require an internet connection for processing. The following domain names are used for external providers:

- OpenAI: `api.openai.com`
- Gemini: `generativelanguage.googleapis.com`
- OpenRouter: `openrouter.ai`

these need to be enabled in outgoing requests on any proxy server or firewall.
