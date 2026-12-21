# AI assistant

In today's world, artificial intelligence is all around us, and of course, WebJET, as a modern content management system, integrates advanced AI tools.

These features will make it easier for you to create and edit content - from grammar correction, text translations, title suggestions, generating illustrative images, to complete page design from PageBuilder blocks.

In [AI Chat](chat/README.md), you can gradually refine your entry and work with attached documents. You can open a separate chat via **Search… → AI Chat**, and you can add the assistant's answer directly to the content or replace it with the content in the field or in the page editor. If the assistant has [tools](tools/README.md) assigned, you can also ask it to search for or save a record, for example, to create a working version of the page in the selected folder.

An administrator can create [skills with common steps](skills/README.md), assign [tools](settings/README.md#card---instructions) to an assistant, and [import or update assistants and skills from GitHub](github/README.md). The tutorials include steps and screenshots of the corresponding screens.

<div class="video-container">
    <iframe width="560" height="315" src="https://www.youtube.com/embed/LhXo7zx7bEc" title="YouTube video player" frameborder="0" allow="accelerometer; autoplay; clipboard-write; encrypted-media; gyroscope; picture-in-picture" allowfullscreen></iframe>
</div>

You can use [AI in the browser](settings/README.md#browser) to try it out or get free API keys for [Gemini](settings/README.md#gemini) or [OpenRouter](settings/README.md#openrouter).

How server assistants process suspicious input and where the administrator can find a record of the detection is described in [AI Abuse Protection](settings/README.md#ai-abuse-protection).

## Human oversight of AI

AI assistants and search in the standard WebJET CMS do not independently make decisions with significant business or legal impact. The operator determines the extent of human control according to the risk of use. For example, AI can summarize the complaint conditions. A designated person will decide on a specific complaint after verifying the applicable conditions and complaint data.

- **Content in the editor.** The editor inserts the response from the AI ​​Chat using the **Add** or **Replace content** button. When editing the text once, the assistant can fill in the field directly. Before saving, the editor can edit the text or return the original value using the **Cancel change** button. For an image, he/she sees a preview and saves the selected result using the **Save image** button. If the publication of the page is subject to approval, the approver decides on the publication. [Approval of changes](../webpages/approve/README.md)
- **Visitor Search.** If RAG is enabled, the visitor will receive an informative answer compiled from the pages found without being read or approved by an editor before being displayed. The operator determines which pages the AI ​​can draw from and where the answers are allowed. [Search Answer Supervision](../apps/semantic-search/README.md#search-answer-supervision)
- **Upcoming AI Chat Tools and Skills.** The skill describes the procedure for an assistant. The tool can perform an operation within the scope of the user's permissions at the user's command, for example, saving a working version of a page during a conversation. The user sees the tool call and its result. Such a write can take place without further confirmation. When requesting publication, the approval rules for the given folder and user apply. [Upcoming AI Chat Extension (PR 401)](https://github.com/webjetcms/webjetcms/pull/401)

## Disclaimer

AI output may contain errors, inaccuracies, or inappropriate content. Before publishing a page, verify the data you are uploading to it from the assistant.

Furthermore, as the creators of WebJET CMS, we disclaim any responsibility for any problems caused by changes in the API of AI service providers, such as OpenAI. Development in the field of AI is extremely dynamic - what works today may be unavailable or changed in half a year. To avoid problems, we recommend regularly updating WebJET CMS to the latest versions, where we will promptly reflect these changes and ensure compatibility.

The instructions provided for AI assistants are sample, changing models and API providers may change the response and its format and may not always be processed correctly. We recommend that you adjust the instructions according to your requirements and usage. The number of tokens and therefore the price of the response also depends on the model used, you can optimize the assistant by changing the model and adjusting the instructions. For example, you can change the model `gpt-5` to a lower `gpt-5-mini` and so on.
