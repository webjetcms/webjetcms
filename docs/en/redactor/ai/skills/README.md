# Skills

If multiple assistants are to use the same procedure, create it once in **AI Tools → Skills**. Changing the saved skill will then be reflected in all assistants in the same domain that reference it.

You can [import or update ready-made skills from GitHub](../github/README.md).

![Skills list with button to import from GitHub](skills-datatable.png)

## Create and assign a skill

1. In the **Skills** list, click **Add**.
2. On the **Basic** tab, enter a unique name, such as `Tvorba pracovnej verzie`. In the **Description** field, type when the assistant should use the skill. You have 512 characters. An example description is "Use when an editor wants to prepare changes to a page without publishing them."
3. On the **Instructions** tab, describe when the assistant should use the procedure, what it should ask the user, and what it should do. Insert tools from the **Tool Links** panel.
4. Save the skill. In the **Assistants** list, open the desired assistant and go to the [Instructions] tab(../settings/README.md#tab---instructions).
5. In the **References** panel, select the **Skills** tab, search for the name, and click the line. For example, `@skill(Tvorba pracovnej verzie)` will be inserted into the text.
6. Save the assistant and verify the progress in [new chat](../chat/README.md#tool-calls).

You can reference [tools](../tools/README.md) and groups in the skill text. Group links have a light yellow background. The tool color corresponds to its HTTP method label (green for `GET`, blue for `POST`, red for `DELETE`). Assign additional skills directly to the assistant.

![Skill instructions with tool and operation group links](skill-instructions.png)

When you create or edit a skill, the **Tool Links** panel automatically appears on the **Instructions** tab. Click the sidebar icon<i class="ti ti-layout-sidebar-right" aria-hidden="true"></i> You can hide and reopen it on the right above the instructions. Click in the **Search group** field and select a group from the list. If you start typing its name, the menu will narrow down to matching groups. You can filter the tools in the selected group by HTTP method, for example, to the `GET` tools in the **Configuration** group. Clearing the group name will display the tools of the selected method from all groups.

Clicking on a line will insert a tool reference at the cursor location, for example `@tool(configuration_get_autocomplete_detail)`. The **Insert Group** button in the panel header will insert a reference to all tools in the selected group, for example `@group(configuration)`, even if you have the method filter turned on.

WebJET is not case-sensitive when checking the uniqueness of a name in a domain, importing, and loading a skill. The links `@skill(PageBuilder_1.0)` and `@skill(pagebuilder_1.0)` will therefore load the same skill. If you change the name in any other way than by case, also edit the links in the assistant instructions.

The assistant will receive a short list of assigned skills, with their name, description, and version. If a description is missing, the first 160 characters of the instructions will be displayed in this list. The full instructions will only be requested when they are needed to fulfill the request. The `ai_tools_load_skill` tool will be automatically available; simply insert the `@skill(...)` link into the instructions.

In a continuing chat, the assistant can use an already loaded skill from the context of the conversation. After editing the instructions, its version in the list changes and the assistant is required to load the current text before using it again. A standalone request without history requires reloading the skill. The tools referenced by the skill remain available according to the user's permissions.

Loading as needed saves tokens for requests that do not use the skill. However, text that has already been loaded in the context of a conversation can still consume provider tokens.

If the assistant in the chat does not have specific tools, groups or skills assigned, it can search for a suitable skill in the current domain. The user must have permission to manage AI tools (`cmp_ai_tools`). The assistant obtains the names and descriptions of the skills via `ai_skill_preview`. The selected procedure is loaded via `ai_tools_load_skill` along with the schemas of the directly mentioned tools that the user is allowed to use. It can search for other allowed tools via `ai_tools_preview` and load their parameters via `ai_tools_details`.

When manually assigning tools, groups or skills, the assistant can only load the assigned skills via `ai_tools_load_skill`. If you want to also allow viewing of other skills, add `@tool(ai_skill_preview)` and `@tool(ai_skill_get_by_name)`. If you have not assigned any skills, WebJET will make these tools available automatically. Here too, the user needs the `cmp_ai_tools` permission. Reading saved instructions via `ai_skill_get_by_name` will not expand the list of assigned tools.
