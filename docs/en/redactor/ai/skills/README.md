# Skills

When several assistants need the same procedure, create it once under **AI tools → Skills**. Updating a saved skill affects every assistant in the same domain that references it.

You can [import or update predefined skills from GitHub](../github/README.md).

![Skill list with the GitHub import button](skills-datatable.png)

## Creating and assigning a skill

1. Click **Add** in the **Skills** list.
2. On **Basic**, enter a unique name, such as `Create a page draft`. Use **Description** to say when to use the skill, in up to 512 characters. For example, “Use when an editor wants to prepare changes to a page without publishing them.”
3. On **Instructions**, describe when to use the procedure, what to ask the user and what to do. Insert tools from the **Tool references** panel.
4. Save the skill. In **Assistants**, open the assistant and go to [Instructions](../settings/README.md#card-instructions).
5. In **References**, select **Skills**, find the name and click its row. This inserts a reference such as `@skill(Create a page draft)`.
6. Save the assistant and try the procedure in a [new chat](../chat/README.md#tool-calls).

Skill instructions can reference [tools](../tools/README.md) and groups. Group references have a pale yellow background. Tools match the HTTP method badge color (green for `GET`, blue for `POST`, red for `DELETE`). Assign additional skills directly to the assistant.

![Skill instructions with the tool references panel open](skill-instructions.png)

When creating or editing a skill, **Tool references** opens automatically on **Instructions**. Use the sidebar icon <i class="ti ti-layout-sidebar-right" aria-hidden="true"></i> above the instructions on the right to hide or reopen it. Click **Find a group** to choose from the list or type part of a name to narrow the results. Filter the selected group by HTTP method, for example `GET` in **Configuration**. Clear the group name to see that method across all groups.

Click a row to insert a tool at the cursor, for example `@tool(configuration_get_autocomplete_detail)`. **Insert group** in the panel header inserts the whole selected group, such as `@group(configuration)`, even with a method filter active.

Name uniqueness in a domain, import matching and skill loading are case-insensitive. `@skill(PageBuilder_1.0)` and `@skill(pagebuilder_1.0)` load the same skill. If you rename a skill beyond changing its capitalization, update the references in assistant instructions as well.

The assistant receives a shortlist of assigned skills with names, descriptions and versions. With no description, the list uses the first 160 characters of the instructions. It loads full instructions only when needed. `ai_tools_load_skill` is enabled automatically when you insert the `@skill(...)` reference.

In a continuing chat the assistant can reuse a skill already in context. Editing its instructions changes its version, so the assistant should reload the text before using it again. A separate request without history must load it again. User permissions continue to govern the tools referenced in the skill.

Loading skills on demand saves tokens on requests that do not use them. Text retained in conversation context can still count toward the provider’s token usage.

A chat assistant with no assigned tools, groups or skills can find a skill in the current domain if the user has AI management permission (`cmp_ai_tools`). It reads names and descriptions via `ai_skill_preview`, then uses `ai_tools_load_skill` to load the selected procedure and schemas for directly referenced tools the user may run. It can find other permitted tools with `ai_tools_preview` and load their parameters with `ai_tools_details`.

With manual tool, group or skill assignments, `ai_tools_load_skill` loads only assigned skills. To allow browsing other skills, add `@tool(ai_skill_preview)` and `@tool(ai_skill_get_by_name)`. WebJET enables these automatically when no skill is assigned. Both require `cmp_ai_tools` permission. Reading stored instructions through `ai_skill_get_by_name` leaves tool assignments unchanged.
