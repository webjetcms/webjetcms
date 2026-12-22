# AI Chat

In AI Chat, you can gradually refine your task, ask about the content of attached documents, or prepare texts for the web. You select a configured assistant and enter a request; you can follow up on the response with another message. The ability to preserve the context of the conversation depends on the provider, model, and assistant settings.

There are two ways to open a chat:

| Location | What is it for? | Working with page content |
| --- | --- | --- |
| **AI Chat** tab in quick search | Individual conversations, work with attachments and saved history. | The message **No content from editor** above the message field means that the content of the open page is not being sent. You can copy the response. |
| AI button next to a field or in the editor panel | Design and edit the content of a specific field, text, or PageBuilder page. | The assistant will receive the content according to the source field settings or the selected text. You will only enter the answer after your own confirmation. |

## Starting a conversation

1. In the administration header, click **Search…** or press **Ctrl+K / ⌘K** and select the **AI Chat** tab.
2. Select an assistant in the bottom right corner of the message field. You can also select the same universal assistant via the AI ​​button next to the text field.
3. Type your request and send it using the up arrow key or the **Enter** key. **Shift+Enter** inserts a new line.
4. Write another request in the same field. For example, after designing the training program, you can request to shorten it or add a break.

If the assistant has progressive loading enabled, when chatting without tools, the response will be added in parts. When working with tools, you will see the progress of the calls and then the finished response. The **Stop** button with the square icon will interrupt the generation. The text already received will remain displayed. Closing the dialog or switching the tab will not stop the generation.

Replies display Markdown, including headings, lists, highlighting, and tables. The sender's name displays the time of the message. Next to the **Copy** button, you can see the number of tokens consumed for the reply. The meter icon next to the message field displays the number of tokens consumed in this chat when you hover, focus, or tap. The overview shows input tokens, output tokens, and total consumption. If only the total was saved in the history, a dash appears next to the input and output tokens. The **Copy** button copies the original text, including Markdown tags. The button names with icons appear in a bubble when you hover or focus.

If the assistant needs a destination folder for a website, it will open a folder tree in response. You can select a folder that you have permission to edit. Check the path and confirm it with the **Use Folder** button. The chat will send its ID as an additional message. Selecting in the chat does not change the last opened folder in the **Websites** section.

If the assistant returns HTML code, for example when creating a PageBuilder page, the **Content Draft** tab will appear. When the answer is complete, its **Preview** will automatically open and the older draft will be collapsed. Explanation outside the HTML block remains visible.

- **Preview** shows the final appearance. In the page editor, it uses CSS styles and wrapper classes loaded in the classic editor or PageBuilder. In a standalone chat without page context, it uses basic formatting.
- **Desktop**, **Tablet**, and **Mobile** icons will switch their rendering width to 1280, 768, and 375 pixels, respectively. The wider design will be scaled down to fit the chat window.
- The **Maximize window** icon will open the suggestion to the full chat area. The **Minimize window** icon or the **Esc** key will return it to the reply.
- **HTML code** will display the source code. You can copy the entire response by clicking the **Copy** icon below the message.

Previewing the design does not change the content of the field or page. You insert it using the button below the answer. Previewing does not run scripts or embedded iframes, so a map or dynamic app, for example, may not display its final content. Copying the entire answer and pasting it into a page still use the original content.

![Chat with training program table and open chat history](chat-history.png)

## Selecting a skill, group, or tool

Type `Type  in the message. The **All** tab will display the first two items from each category available to the selected assistant with your permissions. The full list can be found on the category tab.

![Menu of skills, groups and tools after entering the $ character](chat-references.png)

1. After the `1. After the  character, type part of the name or description. You can also search for tools by HTTP method, for example ` $POST`. The method is indicated by a colored label.
2. To narrow down your selection, switch to the **Skills**, **Tool Groups**, or **Tools** tab. The number on the tab indicates the number of search results. For each group, you can see how many of its tools your assistant can use.
3. Click on an item or select it with the **↑** and **↓** arrows and confirm with the **Enter** or **Tab** key. Press the **Esc** key to close the menu without making a selection.

To move from the message field to the tabs, press **Shift+Tab**. Use the **←** and **→** arrows to select a tab and confirm it with the **Enter** key.

In the detailed message, a colored highlighted link will appear instead of the search term.

- **Skill** has a purple background. By linking `@skill(Tvorba pracovnej verzie)` you ask the assistant to use the given procedure.
- **The tool group** has a light yellow background. When you click `@group(configuration)`, the assistant selects the appropriate tool from the Configuration group.
- **A tool** has the same color as its HTTP method label. For example, `GET` is green, `POST` is blue, and `DELETE` is red. The link `@tool(webpages_add)` selects a specific operation, in this case adding a web page.

When entering manually, the link will be highlighted after typing the closing parenthesis. Selecting it alone will not launch the tool. Complete the entry and send the message. Your permissions and any confirmations remain valid.

## Tool calls

If the provider supports tools, a chat assistant without explicitly assigned tools, groups, or skills can search for and use tools available to the logged-in user, including writing. The administrator can limit the selection in [assistant instructions](../settings/README.md#card---instructions). For example, if you ask the assistant to create a draft version of a page from an attachment, it can save it during the conversation.

For more complex tasks, the assistant can display a **Task Plan** after loading the necessary skills and tools. WebJET highlights the current step and indicates its status based on the result of the tool call. If it knows the number of records, it can also display the progress, for example, 24 out of 56 pages checked. The assistant can adjust the plan the next time the tool is called. Displaying the progress itself does not require an additional request to the model.

Click on the title to collapse or expand the plan. After a successful response, the plan with all completed steps will be collapsed automatically. You can find the latest state of the plan in the saved chat even after interrupting the task.

![Expanded plan with completed steps](chat-plan.png)

During processing, you can see the name of the tool that is currently being called. Expand **Tool Calls** to display the individual calls in order. During writing, you can also find the result of the operation and the record IDs, if the tool returned them, under the response. During bulk writing, some rows may be saved even if the tool reports an error. In the case of a partial or uncertain result, the chat will skip links to open records. Before repeating the request, check the returned IDs and other rows of the batch in the target table.

If you see the message **Assistant has reached the tool call limit**, you can immediately enter a smaller task in the same conversation. The limit applies to both the number of calls and the total size of their results within a single question. When comparing large pages, try dividing them into smaller groups. Review the changes you have already made before re-entering.

If the tool confirms the creation of the record and provides its address, click **Open result**. For example, a saved version of the page will open in a new tab or the created folder will be highlighted in the tree. You can also find the link in the reply in the chat history.

If a tool is waiting to record in a saved chat, the **Stop** button will also cancel it from another browser tab. A recording that has already started can be completed.

### Example: creating a working version of a page

In this example, the assistant is assigned the skill for managing pages with the tool `webpages_add`. To create a page, you need the right to add pages and access to the target folder in the current domain.

1. Open **Search… → AI Chat**, start a new chat, and select an assistant.
2. For example, write: "Create a working version of the WebJET CMS Training page with an invitation to a training for editors. Ask me about the folder before saving."

![Choosing an assistant and preparing a task to create a working version of the page](chat-tools-start.png)

3. When the assistant asks for a destination, select a folder in the tree that appears. Check the path under the tree and click **Use Folder**. The selection will be sent to the same conversation.

![Select destination folder before saving page](chat-folder.png)

4. Wait for the response to complete. Expand **Tool Calls**: in the example, the skill is loaded via `ai_tools_load_skill` first, and then `webpages_add` is called. The specific order and number of calls depend on the assistant, model, and task.
5. Below the response, you will see **Draft created** and the page ID. Click **Open result** and review the created version in a new tab. Depending on the save result, the chat may also indicate that the page is awaiting approval, scheduled to be published, or has been published. You can request an edit with another message. If the assistant has the page editing tool assigned, they can also save the change.

![Created working version with page ID and Open result link](chat-tool-calls.png)

The screenshots show a sample entry and test data. Page ID and token consumption will vary in real-world usage. The tool can change the entry during the conversation; the **Add** and **Replace content** buttons are used to insert a text response into the editor field and do not confirm the tool's entry. If you only want a suggestion without saving, indicate this directly in the entry.

## New chat and return to conversation

**New Chat** starts a separate conversation with the selected assistant. The last assistant selection on the **AI Chat** tab is saved in the user's administration settings and is restored even after refreshing the page or logging in again. If the assistant is no longer available, the first one from the current menu is selected. The chat next to the field uses the assistant selected in the editor.

If a reply is still being generated, **New Chat** will stop it. This does not delete the saved conversation: it remains in the history.

After sending the first message, the assistant selection is locked. You can choose a different assistant via **New Chat**. The written message and unsent attachments are preserved when switching tabs and closing and reopening the dialog until you leave the current administration page. Written messages and unsent attachments are not saved on the server.

### Saved and temporary conversations

For **OpenAI** and **Gemini** assistants with the **Enable temporary chat** option turned off and models that support chat, sent messages and replies are stored on the server. You can find them in the history even after refreshing the page or logging in again. Conversations and attachments are only accessible to their owner in the respective domain.

With other settings, the interface will warn that the conversation is not being saved. Such a chat will not be added to the history. In quick search, uploading attachments is available only in a saved chat. In [chat by field](#chat-by-field-and-page-editor) OpenAI and Gemini support attachments even in temporary chats. After leaving or refreshing the page, its displayed content is lost. Preserving the previous context with the provider is controlled by the assistant settings; the list of messages in the window alone does not guarantee that the model works with the entire conversation.

### Platoon history

The **Chat History** panel is displayed by default. You can hide or show it again using the sidebar icon on the left in the header. This choice is saved in the user administration settings and will persist after page refresh or re-login; it also applies to chat in the field and in the page editor. Automatically closing the panel on a narrow screen does not change the saved choice.

Click on the name to open the saved chat. The selected chat is indicated by a colored background and a purple stripe.

The magnifying glass in the header of the panel, before the close icon, displays a **Search history…** field. You can search by name, message text, assistant, or provider. The search also includes older conversations that are not yet loaded in the list, and is not case-sensitive or accented. Clearing the term will refresh the entire list. Clicking the magnifying glass again or pressing the **Esc** key will hide the search field and cancel the filter. Another **Esc** will close the history panel.

The continuation uses the context stored with the provider. If the provider is no longer available or the assistant, model, or configuration changes, the conversation may remain read-only. You can continue to read its messages and download attachments; start a new chat to continue working.

### Deleting a conversation

In a conversation, click the **Delete** trash icon and confirm the deletion. WebJET will first ask the provider to delete the saved responses, and then delete the local history and attachments.

If the provider does not confirm the deletion, you can try again or select **Delete from WebJET**. If the response ID is missing for the aborted request, select **Delete from WebJET**. After confirmation, the history and attachments will be deleted. Responses may remain with the provider and cannot be deleted via WebJET.

## Attachments

Attachments are available in saved conversations in the **AI Chat** tab, in field chat, and in the page editor with **OpenAI** or **Gemini** assistants. For example, you can attach a training program and have the assistant create a spreadsheet or invitation from it.

1. Click the plus icon **Upload file**, drag files anywhere in the chat area, or paste an image from your clipboard into the message field. You can also drag a file from your computer.
2. Check the file names and image thumbnails. Remove any unwanted attachments by clicking the **×** button before sending.
3. Complete the request and send the message. You can also send attachments without text.

![CSV file attached and request ready to send](chat-attachment.png)

| Limitation | Supported value |
| --- | --- |
| Number of attachments in one message | At most 5 |
| Total size of attachments per message | Maximum 10 MB |
| Pictures | PNG, JPEG, WebP |
| Documents | PDF, DOCX, XLSX, PPTX |
| Text files in UTF-8 | TXT, MD, CSV, TSV, JSON, XML, HTML, HTM, CSS, JS, JAVA, SQL, YAML, YML, LOG |
| Text extracted from attachments of one message | Up to 100,000 characters |
| Number of PDF pages | Up to 200 |

Documents must contain readable text. Scanned PDFs without a text layer will not be processed. The content of the documents will be used as the context for the conversation. Images are first described by the selected model and this description is added to the context; therefore, the model must support image input. Image processing also consumes tokens. Voice input is not supported.

### Files in the chat

The **Chat Files** icon on the right in the header opens a panel with files from all messages in the selected conversation. It distinguishes **Uploaded** and **Generated** files, if the assistant returns them in a reply. You can search them by name and click to download them. Unsent attachments do not yet appear in this panel.

![Chat Files panel with attachment used in table creation](chat-files.png)

You can also download an attachment by clicking its name or the download icon directly on the message. The file will download under its original name. Attachments remain available after you refresh the page until you delete the conversation. On a narrow screen, the history and files panels appear one above the conversation at a time.

<a id="čet-pri-poli-a-v-editore-stránky"></a>

## Chat in the field and in the page editor

In the video you will see how to prepare an invitation from the attached training program in PDF, refine it in the same conversation and insert it into the page. After reopening the editor, you will find the conversation in the history under the page content.

<div class="video-container">
    <iframe width="790" height="444" src="https://www.youtube.com/embed/60TS777DwrI" title="Ako vytvoriť pozvánku na web z PDF pomocou AI | WebJET CMS" frameborder="0" allow="accelerometer; autoplay; clipboard-write; encrypted-media; gyroscope; picture-in-picture" allowfullscreen></iframe>
</div>

In a text field or in the editor toolbar, click the AI ​​icon and select an assistant with a request type of **Chat**. Type your entry and submit it. Selected text in the supported editor takes precedence over the contents of the set **Source field**. If you do not select text, the source field is used. If this is not set either, the contents of the field or page are not submitted. The same rule applies to saved and new records and bulk editing.

Before sending, you can expand **Source** to see what content the assistant will receive from the editor. When you return to the editor, the preview will close. When you expand it again, it will show the current content. If you have edited the editor content in the meantime and the selection is no longer valid, the chat will prompt you to re-select the text and open the assistant. The message you typed will remain in the chat. The assistant with the **Browser** provider will only receive your message.

![Preview of the content of the source field in the chat](chat-source.png)

When selecting text in the editor, the assistant is also instructed to return only the modified HTML fragment, preserving its structure. For example, when requesting bold text, it should add `<strong>` tags directly to the text without adding a title or PageBuilder wrappers. This instruction takes precedence over the assistant's rules for creating the entire page when editing the selection and does not depend on the set CSS wrapper classes. It applies to both temporary and saved chats processed by the server provider.

You can move the chat window by dragging the top bar so that it doesn't cover the text on the page. After focusing the bar with the **Tab** key, you can also move it with the arrows; with **Shift**, you move in larger steps. You can also edit the editor content when the chat is open.

The **Minimize Chat** (minus) button in the top right hides the window to the AI ​​icon in the bottom right corner. Clicking **Restore Chat** will return you to the same conversation, draft message, unsent attachments, and open panels. The window position is also preserved; any replies in progress continue while minimized. When you minimize the browser, the moved window adjusts to remain accessible. You can also restore the minimized chat by using the original AI button in the same field, which is accessible by pressing the **Tab** key. Closing the editor will also remove the minimized icon.

For **OpenAI** and **Gemini** assistants, you can add files using the plus icon **Upload file**, dragging and dropping into the message, or pasting an image from the clipboard. The same [attachment formats and limits](#attachments) apply as in the AI ​​Chat tab. The assistant receives the contents of the attachments along with the contents of the field or highlighted text. You can also use attachments when **Enable temporary chat** is enabled.

The reply will first appear in the chat. You can change the content of the field or page only by clicking the button below the completed reply:

| Button | Result |
| --- | --- |
| **Add** (plus) | Appends the response to the end of the target field or page content. |
| **Replace content** (replace icon) | Replaces the contents of the target field or page with the answer. |
| **Replace selected text** | When a valid selection is made in the editor, it will replace only the marked part. |
| **Copy** | Copies the response to the clipboard. |

![Chat next to text field with icons for adding, replacing and copying reply](chat-editor.png)

After you paste a reply, **Undo Paste** appears in the chat bar. It will revert to the state before the last paste, unless you have further edited the content in the meantime. If the selected text has changed, the chat will refuse to overwrite the outdated selection; select the text again and reopen the assistant.

In PageBuilder, the response can also contain HTML blocks. Adding or replacing them is done using the same buttons below the response. You can make further edits by sending a new message in the chat. Finally, save the page changes using the usual editor button.

![Hair salon page inserted from assistant response into PageBuilder](../datatables/pb-chat-success.png)

With a saved record, you can use the **Chat History** icon to open conversations belonging to the same field of the same record. For example, the history of a page content field will not show conversations for its title or for the content of another page. The list includes chats from different assistants for this field; you can search it, open an older conversation, and continue it. Even with an older response open, the buttons for inserting content remain available.

For supported OpenAI and Gemini assistants with the **Enable temporary chat** option turned off, both messages and attachments are saved. History remains available after closing the editor or refreshing the page, and is separated from individual conversations in quick search. New, unsaved entries and bulk editing of multiple entries use temporary chat without saving history.

Closing the AI ​​window will preserve the draft message and unsent attachments while the editor remains open. Closing the editor itself will discard them and cancel any running requests; it will not delete any conversations that have already been saved. For temporary chats, messages and attachments are not permanently saved in the CMS.

## Availability and troubleshooting

- **AI Chat tab not showing:** user needs permission to use AI assistants.
- **No assistant available:** The administrator must enable the assistant with the request type **Chat**, configure its provider, and add `top-search-field` to the target fields or `CHAT_SEARCH` to the entities. The procedure is in [chat assistant settings](../settings/README.md#chat-assistant-settings).
- **The button to add attachments is inactive:** the assistant does not support attachments, the chat is currently processing a request, or is read-only. Additionally, conversation saving must be enabled on the AI ​​Chat tab in Quick Search.
- **The attachment cannot be processed:** check the format, size and readability of the text; for images, also check that the model supports image input.
- **Invalid step when working with tools** means that WebJET was unable to process the step proposed by the model. The model receives a rejection reason and can correct the step up to two times. If the tool has already searched or saved the record, the model works with the result of its call when correcting. Each correction through the provider consumes tokens. If the response cannot be completed, the chat will offer to repeat the request or a new chat, depending on the type of error. When repeating, the new answer will be displayed below the original question in place of the previous attempt.

Details of storage and the REST interface are in the [programmer documentation](../../../custom-apps/apps/ai/assistants/README.md#saved-conversations).
