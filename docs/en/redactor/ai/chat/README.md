# AI Chat

In AI Chat, you can gradually refine your task, ask about the content of attached documents, or prepare texts for the web. You select a configured assistant and enter a request; you can follow up on the response with another message. The ability to preserve the context of the conversation depends on the provider, model, and assistant settings.

There are two ways to open a chat:

| Location | What is it for? | Working with page content |
| --- | --- | --- |
| **AI Chat** tab in quick search | Standalone conversations, attachments and saved history. | **No editor content included** above the message field means the open page’s content is excluded. You can copy the answer. |
| AI button next to a field or in the editor panel | Design and edit the content of a specific field, text, or PageBuilder page. | The assistant will receive the content according to the source field settings or the selected text. You will only enter the answer after your own confirmation. |

## Starting a conversation

1. In the administration header, click **Search…** or press **Ctrl+K / ⌘K** and select the **AI Chat** tab.
2. Select an assistant in the bottom right corner of the message field. You can also select the same universal assistant via the AI ​​button next to the text field.
3. Type your request and send it using the up arrow key or the **Enter** key. **Shift+Enter** inserts a new line.
4. Write another request in the same field. For example, after designing the training program, you can request to shorten it or add a break.

If streaming is enabled, answers in chats without tools appear progressively. When tools are used, you see call progress followed by the completed answer. Choose **Stop** (the square icon) to interrupt generation. Text already received stays visible. Generation continues if you simply close the dialog or switch tabs.

Replies display Markdown headings, lists, emphasis and tables. Each message shows the time beside the sender. The count next to **Copy** shows the tokens used for that answer. Hover over, focus or tap the gauge beside the message field to see input, output and total tokens for the conversation. If an older conversation has only a total, the input and output counts show a dash. **Copy** copies the original Markdown. Hover over or focus an icon button to see its label.

If the assistant needs a destination for a web page, its reply opens a folder tree. Select a folder you can edit, check its path and choose **Use folder**. Chat sends the folder ID as the next message. This selection preserves the last folder you opened under **Web pages**.

If the assistant returns HTML code, for example when creating a PageBuilder page, the **Content Draft** tab will appear. When the answer is complete, its **Preview** will automatically open and the older draft will be collapsed. Explanation outside the HTML block remains visible.

- **Preview** shows the final appearance. In the page editor, it uses CSS styles and wrapper classes loaded in the classic editor or PageBuilder. In a standalone chat without page context, it uses basic formatting.
- **Desktop**, **Tablet**, and **Mobile** icons will switch their rendering width to 1280, 768, and 375 pixels, respectively. The wider design will be scaled down to fit the chat window.
- The **Maximize window** icon will open the suggestion to the full chat area. The **Minimize window** icon or the **Esc** key will return it to the reply.
- **HTML code** will display the source code. You can copy the entire response by clicking the **Copy** icon below the message.

Previewing the design does not change the content of the field or page. You insert it using the button below the answer. Previewing does not run scripts or embedded iframes, so a map or dynamic app, for example, may not display its final content. Copying the entire answer and pasting it into a page still use the original content.

![Chat with training program table and open chat history](chat-history.png)

## Selecting a skill, group or tool

Type `$` in the message. **All** shows the first two items in each category available to the assistant under your permissions. Open a category tab to see its full list.

![Skill, group and tool suggestions after typing $](chat-references.png)

1. After `$` type part of a name or description. You can also search tools by HTTP method, for example `$POST`. A colored badge identifies the method.
2. Narrow the results with **Skills**, **Tool groups** or **Tools**. The tab count shows the number of matches. Each group shows how many of its tools the assistant can use.
3. Click an item or select it with **↑** and **↓** and confirm with **Enter** or **Tab**. Press **Esc** to close the menu without selecting.

Press **Shift+Tab** in the message field to reach the tabs. Select a tab with **←** and **→** and confirm with **Enter**.

A highlighted reference replaces the search term in your draft.

- **Skills** have a purple background. Use `@skill(Create a page draft)` to ask the assistant to follow that procedure.
- **Tool groups** have a pale yellow background. With `@group(configuration)` the assistant selects a suitable tool from the Configuration group.
- **Tools** use their HTTP method color. For example, `GET` is green, `POST` blue and `DELETE` red. Use `@tool(webpages_add)` to select a specific operation, in this case adding a page.

When typing a reference by hand, enter the closing parenthesis to highlight it. Selecting a tool leaves it in the draft. Complete the request and send the message. Your permissions and any confirmations still apply.

## Tool calls

If the provider supports tools and no tools, groups or skills have been explicitly assigned, a chat assistant can find and use the signed-in user’s tools, including write operations. An administrator can narrow the selection in the [assistant instructions](../settings/README.md#card-instructions). For example, if you ask for a draft based on an attachment, the assistant can save it during the conversation.

For a complex request the assistant can display a **Task plan** after loading the skills and tools it needs. WebJET highlights the current step and updates its status from the tool result. If the total is known, a step can show progress such as 24 of 56 pages checked. The assistant can revise the plan on later calls. Reporting progress uses the existing model request.

Click the heading to expand or collapse the plan. A successful response automatically collapses a fully completed plan. Saved chats retain its latest state even if the task was interrupted.

![Expanded task plan showing completed steps](chat-plan.png)

While a tool is running, its name is visible. Expand **Tool calls** to see the calls in order. A write also shows its outcome and any returned record IDs below the reply. A batch can save some rows even if the tool reports an error. For partial or uncertain outcomes chat omits record links. Check the returned IDs and the other batch rows in the destination table before retrying.

When a tool confirms creation and supplies a URL, choose **Open result**. A new tab opens the saved page version or selects the created folder in the tree. The link is also available on the answer in chat history.

In a saved chat you can cancel a pending write with **Stop**, including from another browser tab. A write already in progress may finish.

### Example of creating a page draft

In this example the assistant has a page-management skill that includes `webpages_add`. You need permission to add pages and access to the destination folder in the current domain.

1. Open **Search… → AI Chat**, start a new chat and select the assistant.
2. Enter “Draft a page called WebJET CMS training inviting editors to a training session. Ask me for the destination folder before saving.”

![Selected assistant and a request to create a draft page](chat-tools-start.png)

3. When prompted, select a destination in the tree, check the path underneath and choose **Use folder**. Chat sends the selection to the same conversation.

![Selecting the destination folder before saving](chat-folder.png)

4. Wait for the reply, then expand **Tool calls**. Here `ai_tools_load_skill` loads the skill and `webpages_add` creates the page. The order and number of calls depend on the assistant, model and request.
5. The reply shows **Draft created** and the page ID. Choose **Open result** to inspect the version in a new tab. Depending on the save result, chat can also report a page awaiting approval, scheduled for publication or published. You can request edits in another message. An assistant with an editing tool can save them.

![Created draft with the page ID and Open result link](chat-tool-calls.png)

The screenshots use sample data. Page IDs and token counts will vary. A tool can change a record during the conversation. **Append** and **Replace content** insert the text reply into an editor field. If you only want a suggestion without saving, say so in your request.

## New chat and return to conversation

**New Chat** starts a separate conversation with the selected assistant. The last assistant selection on the **AI Chat** tab is saved in the user's administration settings and is restored even after refreshing the page or logging in again. If the assistant is no longer available, the first one from the current menu is selected. The chat next to the field uses the assistant selected in the editor.

If a reply is still being generated, **New Chat** will stop it. This does not delete the saved conversation: it remains in the history.

Sending the first message locks the assistant for the conversation. Choose **New chat** to select another. Unsent text and attachments survive tab changes and reopening the dialog until you leave the current administration page. The server does not store drafts or unsent attachments.

### Saved and temporary conversations

For **OpenAI** and **Gemini** assistants with the **Enable temporary chat** option turned off and models that support chat, sent messages and replies are stored on the server. You can find them in the history even after refreshing the page or logging in again. Conversations and attachments are only accessible to their owner in the respective domain.

For other settings, the interface indicates that the conversation will not be saved to history. Quick search supports uploads only in a saved chat. In [field chat](#chat-in-the-field-and-in-the-page-editor), OpenAI and Gemini also accept attachments in temporary conversations. Leaving or reloading the page clears the displayed conversation. The assistant settings govern how the provider retains context. The visible message list alone does not establish that the model sees the complete conversation.

### Platoon history

The **Chat History** panel is displayed by default. You can hide or show it again using the sidebar icon on the left in the header. This choice is saved in the user administration settings and will persist after page refresh or re-login; it also applies to chat in the field and in the page editor. Automatically closing the panel on a narrow screen does not change the saved choice.

Click on the name to open the saved chat. The selected chat is indicated by a colored background and a purple stripe.

The magnifying glass in the header of the panel, before the close icon, displays a **Search history…** field. You can search by name, message text, assistant, or provider. The search also includes older conversations that are not yet loaded in the list, and is not case-sensitive or accented. Clearing the term will refresh the entire list. Clicking the magnifying glass again or pressing the **Esc** key will hide the search field and cancel the filter. Another **Esc** will close the history panel.

The continuation uses the context stored with the provider. If the provider is no longer available or the assistant, model, or configuration changes, the conversation may remain read-only. You can continue to read its messages and download attachments; start a new chat to continue working.

### Deleting a conversation

In a conversation, click the **Delete** trash icon and confirm the deletion. WebJET will first ask the provider to delete the saved responses, and then delete the local history and attachments.

If the provider fails to confirm deletion, retry or choose **Delete from WebJET**. If an interrupted request has no response ID, choose **Delete from WebJET**. Confirmation removes local history and attachments. Responses may remain at the provider and can no longer be deleted through WebJET.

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

## Chat in the field and in the page editor

In the video you will see how to prepare an invitation from the attached training program in PDF, refine it in the same conversation and insert it into the page. After reopening the editor, you will find the conversation in the history under the page content.

<div class="video-container">
    <iframe width="790" height="444" src="https://www.youtube.com/embed/60TS777DwrI" title="Ako vytvoriť pozvánku na web z PDF pomocou AI | WebJET CMS" frameborder="0" allow="accelerometer; autoplay; clipboard-write; encrypted-media; gyroscope; picture-in-picture" allowfullscreen></iframe>
</div>

In a text field or in the editor toolbar, click the AI ​​icon and select an assistant with a request type of **Chat**. Type your entry and submit it. Selected text in the supported editor takes precedence over the contents of the set **Source field**. If you do not select text, the source field is used. If this is not set either, the contents of the field or page are not submitted. The same rule applies to saved and new records and bulk editing.

Before sending, expand **Source** to see what the assistant will receive from the editor. Returning to the editor closes the preview. Reopen it to see the current content. If editing has invalidated the selection, chat asks you to select the text again and reopen the assistant. Your draft message stays in chat. Assistants using the **Browser** provider receive only your message.

![Preview of the source field in editor chat](chat-source.png)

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
- **Invalid tool step** means WebJET could not process a step proposed by the model. The model receives the reason and can correct the step up to twice. If a tool already found or saved a record, the model uses that result during correction. Each provider correction consumes tokens. If the answer still fails, chat offers a retry or a new conversation depending on the error. A retry replaces the previous attempt beneath the original question.

Details of storage and the REST interface are in the [programmer documentation](../../../custom-apps/apps/ai/assistants/README.md#saved-conversations).
