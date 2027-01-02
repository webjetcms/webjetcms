# List of changes version 2026

## SNAPSHOT

### Page editor

- The page editor’s [accessibility and SEO review](redactor/webpages/editor/README.md#accessibility-and-seo-review) checks the unsaved page preview. Each affected element has an HTML excerpt. Click the line number to open the full preview source with the element highlighted. The panel also offers recommendations and a search result preview whose URL reflects the selected folder and address settings (#58890) (#429).
- The page editor now uses a consistent design for icons, toolbars, menus and dialogs. Select **… More tools** to see groups that don’t fit on the toolbar (#429).
- In the [app insertion dialog](redactor/webpages/working-in-editor/README.md#embedding-an-application), you can choose an app by preview or category and open its settings directly from the card. Use translation keys to [configure categories, their members and up to two featured apps per category](custom-apps/appstore/README.md#app-categories) (#429).

## 2026.53

> WebJET CMS 2026.53 brings [**creation and editing of pages directly in AI Chat**](#creation-of-web-pages-directly-in-ai-Chat). For example, ask your assistant for a working version of a training invitation. You open it from the chat in the editor and after checking, you can schedule its publication with another message.
>
> When designing a new section in [**PageBuilder**](#website-creation-directly-in-ai-Chat), the assistant selects a suitable block from your template library and adds a title and text to it. You can preview the section before inserting it into the page.
>
> In [**File Explorer**](#file-explorer), search for the folder by name, copy its path, and see how much space it takes up, including subfolders. If the language versions of the site use the same domain, you can [**rename it in all folders at once**](#news-filtering-and-domain-renaming).
>
> In new projects, you can store images and documents in [**S3 object storage**](#s3-object-storage). The files are available to all servers in the cluster, so you don't have to copy them when you add another server.
>
> [**Semantic Search**](#semantic-search-with-microsoft-sql-server) now also supports **Microsoft SQL Server 2025** and later versions. If you use it as the main database of WebJET CMS, you no longer need a separate vector database.

!> **Before upgrading**, please review the [breaking changes](#breaking-changes-when-upgrading) regarding Lucene index, file history, backups, and multi-step forms. For custom extensions, also review the [JSP rules](#security) and [public REST API changes](#for-programmers).

### Breaking changes in the update

- **Lucene Search** – with the new default value `luceneIndexDir=auto`, WebJET CMS stores the index in `WEB-INF/lucene_index/<meno-uzla>/` under the global `cloudStaticFilesDir`. Without it, the index remains in `/WEB-INF/lucene_index/` in the web application. The custom path still takes precedence. **WebJET CMS does not automatically move the index.** If the location changes, on each node [recreate the index or migrate the original index](redactor/apps/search/README.md#index-movement-during-update). Each node needs a unique name and its own writable directory. The second node will not open the same directory at the same time (#470).
- **File History** – with `cloudStaticFilesDir` set and the default `fileHistoryPath=/WEB-INF/libfilehistory/`, WebJET CMS stores history in an external directory for each domain. If you use `iwfs_useVersioning=true`, back up existing versions and [move them by domain](redactor/files/fbrowser/README.md#moving-history-when-updating) before upgrading. WebJET does not move them automatically. As long as the files remain in the original directory only, you will not be able to view or restore older versions (#470).
- **Import and Export** - The default value `syncExportStorageDir=auto` stores imports, exports, and restore history in `WEB-INF/tmp/sync-export/` under the global `cloudStaticFilesDir`. If the location changes, [move restore history as well](redactor/webpages/import-export.md#move-when-updating) when updating. The custom path in `syncExportStorageDir` still takes precedence (#470).
- **Multi-step forms** - if you used HTML entities in the names or values of manually entered options, check the **Allowed options** field on the **Advanced** tab after the upgrade. Instead of `&#44;` or `&euro;`, enter a comma `,` or a character `€` directly. Also check the following display conditions and field obligations. The older notations `&#58;` and `&#124;` remain supported (#466).
- **Direct JSP Call** - We removed general exceptions from `componentsDirectCallExceptionsSystem` including `%ajax` and `%json`. If you used them, add the exact file paths to `componentsDirectCallExceptions` with `!` at the end. [Details and Examples](#security) (#481).

### Website creation directly in AI Chat

In [AI Chat](redactor/ai/chat/README.md#tool-calls) you can now **create and edit websites**, schedule their publication, and add folders. The assistant calls WebJET CMS tools and services with your permissions. If you manage the configuration, you can find out and change the value of a configuration variable directly in the chat.

**Before first use**, ask the administrator to [import skills and assistants from GitHub](redactor/ai/github/README.md#first-add-skills-and-assistant). To create pages in the editor, first import the skills `Webpages_Management_1.0` and `PageBuilder_1.0`, then the assistant **DOC-HTML-01 Website Builder**.

In the administration header, open **Search… → AI Chat** and select a site assistant. Simply describe what you need in your own words.

If you want to tell the assistant how to do it, include [skill](redactor/ai/chat/README.md#select-skill-group-or-tool) (*skill*) in the message. Type `If you want to tell the assistant how to do it, include [skill](redactor/ai/chat/README.md#select-skill-group-or-tool) (*skill*) in the message. Type  and part of the name, for example ` $Webpages`, and select `Webpages_Management_1.0` from the menu. You can also select a specific tool or tool group.

![Menu of skills, groups and tools after typing the $ character](redactor/ai/chat/chat-references.png)

For example, add to the message "Create a working version of the WebJET CMS Training page with an invitation for editors. Ask me about the folder before saving." After sending the message, select the folder directly in the chat and click **Use folder**.

![Selecting a folder to save the invitation in AI Chat](redactor/ai/chat/chat-folder.png)

For more complex tasks, the assistant can display a **Task Plan**. You can see which steps they are currently working on and what they have already completed.

![Completed plan with invitation preparation and working version saved](redactor/ai/chat/chat-plan.png)

The assistant will save the invitation as a **draft** without publishing it. Click **Open result** to review it in the editor. You can also request an edit in the same chat, for example, "Add to the invitation that the training starts at 9:00."

![Saved working version with Open result link and additional request to add training time](redactor/ai/chat/chat-tool-calls.png)

In the page editor, click the AI icon and select the **Web Designer (PageBuilder)** assistant. It knows the **PageBuilder block structure**. If you ask it for the opening section of the invitation, it will select a suitable block from your template library and fill in the title and text without changing the layout. You can [preview](redactor/ai/datatables/README.md#chat-mode) (#401) before inserting it into the page.

![Introductory block of the WebJET CMS Training page with a title and short text in PageBuilder](redactor/ai/chat/chat-pagebuilder.png)

### S3 object storage

With a new WebJET CMS deployment, you can store images and documents from selected folders in an **object storage with S3 interface**. In a **cluster**, all **application servers access the same files**. When you add another server or replace a container with a new version, the uploaded files are available even without copying them to its local disk.

Editors continue to work in Explorer and Gallery. They can upload large files in parts, update them, work with version history, and back up the original file in case of name collisions. WebJET also creates previews when saving to S3, adds watermarks to images, converts videos, and supports scheduled publishing of protected files.

The administrator selects the folders that WebJET should store in S3. When WebJET starts, it creates the missing folders in the prepared `bucket`. A container with SeaweedFS is available for local testing. [Setting up S3 storage](install/s3-storage.md) (#58886).

### Semantic Search with Microsoft SQL Server

- If you are using **Microsoft SQL Server 2025 (17.x)** or later, you can store semantic and hybrid search vectors and RAG responses directly in the main WebJET CMS database. [Database requirements](custom-apps/apps/rag/semantic-search/README.md#supported-databases-and-versions)

### News filtering and domain renaming

- In the [News] application (redactor/apps/news/README.md#filter), you can use the `IN` operator to select multiple pages by ID or specify a list of values for another integer field (#58914).
- You can now [rename a domain in all folders at once](redactor/webpages/editor/README.md#renaming-domains). For example, if the root folders `SK`, `CZ` and `EN` use the same domain, just enter the new domain in one of them and enable the **Change domain in all folders of the original domain** option. WebJET will keep the folder `System` with its content and move the external directory with static files. You can choose to change redirects and domain settings separately (#455).

### Optional fields

- In the [Dependents on](frontend/datatables/custom-fields-settings.md#depends-on-tab) tab, you can restrict the validity of rules by template group and installation name. [Check existing rules](frontend/datatables/custom-fields-settings.md#check-before-upgrade) before updating (#58898, #451).

### File Explorer

- [Explorer](redactor/files/fbrowser/README.md) (elFinder `2.1.664`) has a modified toolbar and help. You can search for folders by name and find out their size including subfolders. The **Copy path** button copies the URL address of the open folder. When editing a web page, its editor opens in a new tab (#420).

### Bug fixes

- [Login form](redactor/apps/user/README.md#login-form) after logging in with a password, redirects the user again according to their group or parameter `successUrl` even if the form offers login via OAuth2. When opening a protected file, its original address, including parameters, is preserved.
- Lucene Search - When executing applications during indexing is enabled (`fulltextExecuteApps`), text generated by applications is indexed again on Tomcat 11.0.27. The fix also applies to WebJET deployed under the path `/webjet`.
- After publishing changes to the header, footer, or menu, the new content will appear immediately, even if the `System` folder is nested under a domain or language folder.
- [File Explorer](redactor/files/fbrowser/README.md#export-import-tab) will also preserve files whose path in the archive is 100 bytes or more when exporting to TGZ (#474).
- When logging in via LDAP, the user will retain the photo uploaded via the profile form in WebJET. If the uploaded file is missing, WebJET will use the available photo from LDAP again. We have fixed the first import of a photo from LDAP and the login failure when the photo storage is down. WebJET will reject an unreadable photo even when thumbnail generation is disabled.
- Multistep forms validate each selected value against [enabled field options](redactor/apps/multistep-form/README.md) upon submission, including options from the code list and the value in the checkbox. If the value is invalid, the visitor can correct the selection directly in the corresponding step (#460).
- In the [`AllowSafeHtmlAttributeConverter`](developer/backend/security.md#dangerous-html-code) converter and in all [Quill editor](developer/datatables-editor/standard-fields.md#quill) fields, we enabled the `target="_blank"` attribute to open links in a new tab (#462).
- After logging in to the installer, the form will also open when entering via `/admin/`. If the first database connection fails, you can correct the data and try again without editing the `poolman.xml` file (#459).
- The proxy checks the format of local rules and the server name for `ProxyBySocket` (#459) when saving.
- FFmpeg will also process videos and audio files with an en dash or a middle dot in the filename or folder name. For videos shorter than three seconds, it will create a preview from the first frame (#459).
- File Explorer and bulk upload will report an error if the repository does not write the file (#459).
- When partially importing proxy rules, the saved port and omitted switches are preserved. The proxy distinguishes neighboring paths as `/shop` and `/shop-help` and preserves the remote application cookie when redirecting within the mapping (#459).
- File Explorer now checks both the original and target file extensions when replacing a photo for metadata sanitization. ImageMagick now also handles allowed image and folder names with an en dash or a middle dot (#459).
- Web pages - automatic mirroring of pages and folders requires the available **Mirror** module even with the `structureMirroringConfig` variable filled in. Without the module, the **Show Mirror** option will not appear in the tree settings. To keep mirroring after cloning, the user also needs mirroring rights. [One-time cloning](redactor/apps/clone-structure/README.md) will not run if it would break existing links (#454).
- Easy form and multi-step forms - supported inline HTML elements in field name and tooltip will retain `data-*` and `aria-*` attributes, links and CSS classes when editing HTML and reopening. Dialog link will remain one control even after highlighting part of text. Multi-line editor will remove extraneous CSS classes when pasting from clipboard. Editing URL in multi-line editor does not change existing `target` and `rel` link attributes (#453).
- Home screen - the button to log out another administrator in the **Active Logins** window is only visible to a user with the right to manage administrators. Previously, every administrator saw it, the server rejected the action and the window displayed an error (#448).
- Configuration import saves each XML file to its own folder in `syncExportStorageDir`. The administrator who uploaded the file can confirm the import even after logging in again. Incomplete imports older than 24 hours are removed by the same daily task as for website imports.
- Importing web pages from a ZIP archive searches and creates subfolders in the domain of the selected folder. If the same path exists on two domains, it updates pages only in the target domain (#435).
- When importing from a ZIP archive, the first page in an empty folder will retain its name. If it is followed by a page with a folder name, the import will save both pages (#435).
- Importing web pages from a ZIP archive will create selected banners on the target domain. If the banner fails to save, a dialog will display its group and name (#435).
- A classic form without attachments can be submitted even if file limit settings are unavailable (#434).
- File Explorer redirects the user to a 403 page (#434) when opening or saving file properties in a folder without write permission.
- Multi-step forms - after temporarily exceeding the submission limit, the visitor can repeat the last step even for forms with email verification. The limit now also applies to processors with self-storage. The allowed attempt will be counted towards the limit even if the subsequent validation of the last step finds an error (#434).
- Page Editor - after switching from Page Builder to HTML Editor, line numbers are displayed in a separate gray column and do not overlap the HTML code.
- Semantic search - planned Markdown indexing without parameters will process all folders from `ragMarkdownFolders` even in MultiWeb/cloud mode with a single domain.
- Semantic search - search terms from Markdown documentation are displayed in Search Engine statistics under the name WebJET.
- Fixed loading of device dates on Microsoft SQL Server which caused an error `Device history is temporarily unavailable` when logging in. Device verification times and passkey creation and usage times are stored in UTC with millisecond accuracy. This ensures that verification links and codes expire at the correct time even when changing from daylight saving time to standard time (#431).
- We have improved the recording of statistics in the cluster. When `deadlock` in MariaDB WebJET postpones the affected record for the next run and continues recording the others. Even with delayed recording, it counts the visit of the SEO robot, the display of the banner or the click on the banner and preserves the time of the last activity.

### Safety

- **Script bundling and direct JSP calling** - if you are using custom JSP files, check how you are loading them after the update. An exclamation point at the end of the path indicates an exact match.
  - **Linking via `/components/_common/combine.jsp`** – We removed the `/components/gallery/` folder and the general rule `%jscript.jsp` from `combineEnabledJspsSystem`. The default list now only contains `/components/_common/javascript/page_functions.js.jsp!` and `/components/basket/jscript.jsp!`. Enable custom scripts in `combineEnabledJsps`, for example `/components/gallery/moj-skript.js.jsp!`. The `combineEnabledPathsSystem` setting and linking of static JS and CSS files remain unchanged.
  - **Direct loading** – if you used one of the modified exceptions in `componentsDirectCallExceptionsSystem` to directly call your own JSP, add the exact path to the file in `componentsDirectCallExceptions`, for example `/components/mojprojekt/upload.jsp!`. Separate multiple paths with a comma.
    - After the update, test the website functions without logging into the administration. In the **Audit → Search** section, select the type `XSS` and enter `Direct component call, path=` in the **Description** filter. You will find the paths to the blocked files in the logs. Allow only those that the website should call directly.
    - We replaced the rule `%jscript.jsp` with the exact path `/components/basket/jscript.jsp!` and removed `%jscripts.jsp`.
    - We replaced the rule `%.js.jsp` with three exact paths `/components/_common/javascript/page_functions.js.jsp!`, `/components/_common/javascript/ajax_form_send.js.jsp!` and `/components/_common/javascript/password_strenght.js.jsp!`.
    - We replaced the `%json` rule with the exact path `/components/news/news-json.jsp!`. To load the [data export](redactor/apps/export/README.md) in JSON format, use the URL set in the Data Export application, for example `/export-dat/json/`.
    - We replaced the `%ajax` rule with 14 exact paths. To directly call your own JSP, it is no longer enough for the file or folder name to contain `ajax`. Add the exact path to `componentsDirectCallExceptions`, for example `/components/mojprojekt/ajax/zoznam.jsp!`. The `isReCaptchaValid()` function only checks for the presence of a response before submitting the form. The one-time reCAPTCHA response is validated by the server when the form is submitted.
    - We have restricted the other 29 rules to specific files. For example, we have replaced `%/upload.jsp` with the path `/components/_common/upload/upload.jsp!` and `%new.jsp` with the path `/components/forum/new.jsp!`. The exception for the folder `/components/_common/wysiwyg/` now only applies to `empty.jsp` and `wysiwyg.jsp`.
    - We also removed 16 exceptions for files that the standard WebJET CMS no longer includes, such as `%/detail.jsp`, `%import.jsp`, `%/send_card.jsp`, `%videoplayer.jsp` and `/components/zmluvy/`.
    - We removed the last two non-exact match exceptions. All 53 paths in `componentsDirectCallExceptionsSystem` now end with an exclamation mark.
      - [Questions and Answers](redactor/apps/qa/README.md) – for `/components/qa/admin_answer.jsp` we have also removed the exception in `xsrfUrlExceptionSystem` and the special permission to access without logging into the administration. Default links in emails and in GDPR search results open the question via `/apps/qa/admin/?id=…` without the `hash` parameter. The link in the email will also preserve the WebJET deployment path, for example `/site`. If WebJET cannot determine the trusted administration address, it will list the path as text. If you have an old JSP page set up in `sk.iway.iwcm.qa.AddAction.sendAdminMail.url`, change the value to `/apps/qa/admin/`. Custom answer pages will still receive the `hash` parameter.
      - [Event Calendar](redactor/apps/calendar/non-approved-events/README.md) – we have replaced the links to approval and deletion via `/components/cloud/calendar/potvrd_akciu_verejnost.jsp` with a link to **Unapproved Events** in the administration. The public form will only accept event types from the current domain. If you are using a public form, set up an [approver for each event type](redactor/apps/calendar/calendar-types/README.md#approval) in the relevant domain. WebJET ignores the form parameters `domain` and `approverMail`. Without an approver, the event will remain pending approval and the email will not be sent.
- [News](custom-apps/news/README.md#news-in-json) – `/components/news/news-json.jsp` returns only JSON and ignores the `callback` parameter. In your own JSPs, replace the deprecated `Tools.printJSON(out, json, callback)` call with `JsonTools.printJSON(out, json)`. The original methods in `Tools` remain available. In case of an invalid function name, the version with the `callback` parameter will also return pure JSON.
- Without a [trusted administration domain](sysadmin/pentests/README.md#password-rules) WebJET will not send an email about logging in from a new device or a code to confirm or unblock it. This also applies to the custom method `sendPasswordMethod`. WebJET will notify the administrator of the missing domain on the administration home page (#480).
- File synchronization uses a shared private storage `syncExportStorageDir` instead of `importArchivePath`, `exportArchivePath` and `rollbackArchivePath`. Preview and import confirmation are only available on the domain where you uploaded the archive. The scheduled task deletes exports and unfinished imports older than 24 hours. It keeps backups for recovery indefinitely. When upgrading, [transfer older backups](redactor/files/fbrowser/README.md#export-import-tab) and check [secure storage settings](redactor/webpages/import-export.md#secure-storage-setup) (#474).
- Installing `cloud` with `cloudStaticFilesDir` set now stores [temporary files](sysadmin/pentests/README.md#temporary-files-and-form-attachments) from `/WEB-INF/tmp/` in an external directory for each domain. Before upgrading, please complete any uploads in progress and verify write permissions to the external storage (#470).
- When [activating the installer](install/setup/README.md#activating-setup-mode) WebJET checks the length of the token `WEBJET_SETUP_TOKEN`. If the token exceeds 72 bytes in UTF-8 encoding, an error message will indicate the name of the setting and the allowed limit (#459).
- **Proxy** – check [directory mappings](redactor/apps/proxy/README.md#check-mappings-before-updating) of type `ProxyByHttpClient4` and `ProxyByHttpClient` before updating. Include the trailing slash in both paths or omit it in both. WebJET will not automatically modify existing entries. When mapping `/local/` → `/remote`, the request to `/local/item` will end with an HTTP 400 (#459).
- You can manually check the WebJET CMS core with the CodeQL action on GitHub or with the `./ant/codeql.sh` script on macOS. The script saves the results to `build/codeql/` and opens a local HTML report in the browser. [Running the analysis and accessing the results](developer/backend/security.md#static-security-analysis-source-code-sast)
- When logging in via OAuth2, account and group synchronization details are written at the `DEBUG` level. The account is referred to by the login name in both diagnostics and auditing. [OAuth2 Logging](install/oauth2/oauth2.md#logging)
- Auditing when changing a configuration variable will omit the original value if it was encrypted or if the administrator encrypts the new value. This also applies when encryption is disabled. [Sensitive data in audit](sysadmin/audit/README.md#sensitive-data-in-audit)
- Parameters `_logLevel`, `_writePerfStat` and `_disableCache` require an allowed IP address and a trusted header `Referer` when checking `xsrfReferers` is enabled. [Using debug parameters](sysadmin/pentests/README.md#debug-url-parameters) (#445).
- Event calendar - disabling the `cmp_calendar` module also disables its public REST services. The `/rest/v1/events-calendar/types` code, when the module is enabled, returns only the ID and name of the types available on the given domain (#444).
- The `v` parameter in CSS and JavaScript file addresses uses a nine-digit numeric version. Restarting the server or clearing the cache will restore the version without disclosing the start time (#444).
- Debug URL parameters are disabled by default. To use them, enable the source IP address of the workstation in the new variable `serverDebugEnableIPs`. Access to monitoring pages is still controlled by `serverMonitoringEnableIPs`. [Parameter overview](sysadmin/pentests/README.md#debug-url-parameters) (#444).
- The password recovery form in the administration sends the request via POST. It displays the same confirmation for both known and unknown accounts even when set to `formLoginProtect=false` (#442).
- To create, edit, and delete a reservation object via the original form, the administrator needs the right to the **Reservations** application (`cmp_reservation`) (#442).
- Approval links from the original booking form open a specific booking in the administration. The logged-in approver decides whether to approve or reject the booking. This also applies to links that have already been sent. [Approval of reservations](redactor/apps/reservation/reservations/README.md#approval-required) (#442).
- Both the discussion forum and the discussion board display the name of the post author without a link to their email address. The change also applies to already published posts (#442).
- We have removed the option to delete a reservation from the old public reservation list. The administrator can delete reservations in the administration. A logged-in user can cancel their own reservation in the [My Reservations] app (redactor/apps/reservation/my-reservations-app/README.md#delete-reservations) (#442).
- The booking manager can only edit a booking in the domain to which it belongs. WebJET generates output for each visitor by default when logging in, resetting the password and viewing personal bookings, even when `cacheMinutes` is set. For custom JSPs, it also checks for cache exceptions based on the file selected for installation, template and language (#442).
- Questions and answers when answered or deleted via email link verify the code of the specific question. The answer is sent to the address stored with the question (#443).
- WebJET uses the normalized path from the URL when checking access and setting HTTP headers. When downloading files with diacritics in the name, it verifies the access rights of the folder and the indexed document before sending the file (#441).
- The `multiDomainAdminHost` setting is also checked when submitting the administration login form and when preparing a login via OAuth2 (#441).
- The `doShowdocAction` parameter by default only allows the `/usrlogon.do` path for public login. You can enable other paths in the `doShowdocActionAllowedPaths` configuration variable (#475).
- Questions and answers, Survey, classic forms and return after disabling antispam protection allow only local paths by default. To redirect to another website, add its domain to the `allowedExternalHosts` setting. For tracked links from mass email, `replaceExternalLinks` must also be enabled. [Setting allowed domains](install/config/README.md#allowed-domains-for-redirects) (#440).
- We fixed a bug in OAuth2 login that allowed an account to be taken over using an unverified email address. When logging in as an administrator, WebJET also checks the allowed provider and requires two-factor authentication to be set. [OAuth2 login security rules](install/oauth2/oauth2.md#oauth2-process-restrictions) (#439).
- Accounts with two-factor authentication enabled or required will not log in via HTTP Basic, `x-auth-token`, `doFilterLogon`, or `wjlogontoken`. [Login Options](redactor/admin/logon.md#two-factor-authentication) (#438).
- Both public REST services and server monitoring compare full IP addresses exactly. If local integration used the default permission for `127.0.0.1`, enable this address on the corresponding REST controller when upgrading. [Setting up REST services](custom-apps/spring/public-services.md) · [Remote monitoring](sysadmin/monitoring/README.md#remote-monitoring-server-run) (#438).
- Headless API checks permissions when reading pages, navigating, and `adminCheckUserGroups=true` also in preview. It makes the published login page accessible even to an unlogged visitor of a protected website. Database search skips inaccessible pages. [Headless REST services](frontend/headless/services.md) · [Search permissions](redactor/apps/search/README.md#setting-search-type) (#438).
- File Explorer requires the **Index Files** permission to both manually start indexing and to change a folder's indexing settings. A user without this permission can save other folder properties and the original indexing settings will be preserved (#437).
- Administration only accepts named sets when merging JavaScript and CSS files. JVM memory diagnostics can be viewed by an administrator with **Control Panel - Server Monitoring** permission. The cloning page verifies permission to clone a structure when opened (#437).
- WebJET stores export ZIP files, unpacked page imports, and data for restoring synchronization in the directory set in `syncExportStorageDir`. The import dialog uses the UUID in the link. The ZIP can be downloaded repeatedly by an administrator with synchronization rights and access to the exported folder. The scheduled task `AiTempFileRemover` deletes finished ZIP files and unpacked imports older than 24 hours. When updating [move older backups](redactor/webpages/import-export.md#export-and-recovery-repository) (#435).
- When downloading a protected file or viewing its preview, access rights are verified based on the decoded file path. The check also applies to direct links with a domain alias. After logging in, the original link (#435) is preserved.
- When opening a link like `/files//cennik%2Epdf`, a redirection to `/files/cennik.pdf` is performed. When POSTing with such a path, WebJET returns a 403 error, it is necessary to use standard characters in the URL address (#435).
- **None** mode allows self-editing without approval. To read history and cancel planned changes outside of editable folders, the user needs **Approval** or **Approval - second level** permission (#434).
- The most visited pages and SEO bots graphs show data from the same folders as the corresponding tables. When a page is moved, only views recorded in the allowed folders are counted in the daily traffic (#434).
- When deleting a folder, File Explorer will check the write permissions for each of its subfolders, including the database storage. If a user lacks any permissions, the entire folder will be preserved (#434).
- We fixed a bug that allowed code from modified XML to be executed on the server when importing pages, configuration, or archive files. The limit on the size of a single XML file after unpacking (`xmlImportMaxSizeMB`, default 64 MiB) also applies when downloading version lists and modules (#432).
- Classic forms (FormMail) - return redirection is governed exclusively by the form settings in the administration. Historical parameters `forward`, `forwardFail` and `forwardType` sent in a URL or HTML form are ignored even when AJAX is sent. Before updating, transfer their values ​​to the **Redirect after completion**, **Redirect after error** and **Redirect method** fields. An empty setting will no longer use the value from the submitted form.

### Performance

- When importing web pages from a ZIP archive, a full refresh of the cached folders and pages is performed at the end of the import. Repeated requests for the same refresh will only be received once by other cluster nodes (#435).

### For the programmer

- We updated Apache Commons Lang from 3.19.0 to 3.22.0, ClassGraph from 4.8.179 to 4.8.201, and Guava from 33.7.2-jre to 33.8.0-jre.
- We have upgraded the Apache Velocity Engine from 2.4.1 to 2.5. In your custom News templates, please check in particular the use of the `size` key in maps. [Velocity 2.5](https://velocity.apache.org/engine/2.5/upgrading.html) prefers the `Map.size()` method.
- We have updated Bouncy Castle `bcprov-jdk18on` from 1.86 to 1.87, Jackson 2 from 2.22.4 to 2.23.1 and Jackson 3 from 3.2.4 to 3.3.1.
- We have updated JAXB and XJC from 4.0.5 to 4.0.10, including the XSOM library. If your custom extensions use XML with `DOCTYPE` declarations or external schemas, please verify their processing against [changes in JAXB 4.0.10](https://github.com/eclipse-ee4j/jaxb-ri/releases/tag/4.0.10-RI).
- We have limited the Dependency Check exception for `CVE-2026-47842` to the version used `spring-security-crypto` 7.1.4. [Spring provides a fix since version 7.1.1](https://spring.io/security/cve-2026-47842/).
- The administration build uses `@tabler/icons-webfont` 3.49.0 instead of 3.44.0. Its dependencies have dropped `svgtofont`, `cross-spawn` 7.0.6 and `tar` 7.5.21.
- We have updated `webjet-ai` and `webjet-ai-local` from version 2.2.1 to 2.2.2. [Local models](redactor/ai/settings/README.md) use DJL 0.39.0 instead of 0.36.0. If you are adding `webjet-ai-local` to your project separately, update it to the same version as `webjet-ai`.
- Dependency Check for libraries `webjet-ai` and `webjet-ai-local` in version 2.2.2 omits false detection `CVE-2022-37830`. This concerns the WebJET CMS media editor, which does not contain these libraries.
- For `ai.djl:api` 0.39.0 we added an exception in Dependency Check for `CVE-2026-129266`. [AWS confirms the fix in this version](https://aws.amazon.com/security/security-bulletins/2026-183-aws/).
- [Automated tests](developer/testing/README.md#how-to-find-a-stuck-scenario) in CI print the name of the scenario and, in slow steps, the file and line of call. Timeouts protect the test run from getting stuck.
- Multistep forms – we have fixed the processing of options from the code list whose name contains a colon. For example, with the name `09:00` and the value `AM`, `AM` is sent instead of `00:AM`. The fix also changes the value sent in custom option templates that use `${value}` without `${value-label}`. On the [Bindings](redactor/apps/multistep-form/README.md#binds) tab, you can find the fields whose display or obligation depends on this selection. If the condition contains the original value, select the option again in the **Compared value** field or edit the text and save the change (#460).
- Public REST services return JSON with the fields `code`, `message` and `correlationId` upon error. You can find the error details in the application log by using the identifier. When updating, modify integrations that expected an empty body, navigation field, or the value `-1` when calculating the booking price. HTTP status codes are preserved. [Public REST API Error Responses](custom-apps/spring/public-services.md#public-rest-api-error-responses)
- Public core REST services use the `/rest/v1/` path, headless services use `/rest/v1/headless/`. When upgrading, check the reverse proxy and CORS rules for the services you are calling. [Public REST API Versioning](custom-apps/spring/public-services.md#public-rest-api-versioning)
- [An example of reading submitted forms via API key] has been added to the REST services documentation (custom-apps/spring/api-auth.md#reading-submitted-forms).
- If your custom extension used the `ReservationManager.acceptReservation`, `getHashValue` or `sendApprovalStatusChangedEmail` methods, replace this call with a reference to `ReservationService.getAdminReservationPath(id)`. It returns the path to the reservation in the administration, where the approver makes a decision and WebJET sends the result to the requester (#442).
- **Questions and Answers** – when updating to `2026.0-SNAPSHOT`, edit the module's custom forms (#443).
  - **Question entry.** In your own copy of `qa-ask.jsp`, replace the hidden fields `groupName` and `toEmail` with the field `qaForm`. You can get its value by calling `QADB.registerQuestionForm(request, groupName, toEmail)` when rendering the form. WebJET loads the recipient group and address from the visitor's session when sending. After the session expires, the page with the form must be reloaded. If you want to receive notifications about new questions, fill in the **Email for sending questions** also in forms that have previously used the default address `webform@` on your domain. If the value is empty, the question will be saved without sending a notification.
  - **Reply or delete via email link.** The custom form must submit a request using the `POST` method with the question identifier in the `qaId` field and the code from the link in the `hash` field.
- Audit - fixed bug of same audit record value for deleting and closing post in discussion `FORUM_DELETE` with value `862` (#449).
- In your own extensions, replace the `SyncDirAction.checkXmlForAttack()` and `XMLDecoder` calls with typed reads. Load the configuration export via `ExportXmlReader.readList(input, ConfDetails.class)`. The allowed types are determined by the reader and the `XMLDecoderAllowedClasses` setting no longer has any effect (#432).
- We fixed the display of the time reservation form and order list. After updating to **Thymeleaf** `3.1.7.RELEASE`, these components stopped displaying because their templates were inserting the text value from the model directly into the `onclick` attribute.

  If your application gets an error `Only variable expressions returning numbers or booleans are allowed in this context` when rendering the template, check the expressions in both `th:onclick` and `th:attr="onclick=…"`. Store the text value in the `data-*` attribute and read it in the click handler via `this.dataset`. If the value is already in the `id` attribute, just use `this.id`.

  ```html
  <button type="button" th:attr="data-slot-id=${tableCell.id}" onclick="selectCell(this.dataset.slotId)">
      Vybrať čas
  </button>
  ```

- Audit - by setting `auditMaxChangeLength=0`, the entire changed field values ​​can be recorded. For the entire AI input and response, use `ai_auditMaxLength=2147483647`. With `ai_auditMaxLength=0`, only data on successful calls and token consumption is still recorded. The description limit when writing to the database is determined by the new variable `adminlogDescriptionMaxLength` (by default `60000`). [Setting the audit of instructions and responses](redactor/ai/settings/README.md#audit-instrukcií-a-odpovdí) (#452).
- AI assistants - after enabling `ai_auditFinalPrompt`, you can also find instructions after inserting macros in the audit of a specific server call. [How to find a prompt for a specific answer](redactor/ai/settings/README.md#how-to-find-a-prompt-for-a-specific-answer)
- AI assistants - by setting `ai_blockPromptInjection=true` you can stop a request with a detected prompt injection attempt before it is sent to OpenAI, Gemini or OpenRouter. By default, WebJET will record the detection and send the request. [AI Abuse Protection](redactor/ai/settings/README.md#ai-abuse-protection)

![meme](_media/meme/2026-53.jpg ":no-zoom")

## 2026.40

> WebJET CMS 2026.40 brings [**new version of PageBuilder**](#websites) with a Structure panel, a clearer block library, and copying blocks between pages. [**Scheduled publishing of pages and files**](#websites) allows you to prepare future content with images and documents that will remain protected until the publication date. The feature is enabled by the administrator.
>
> [**Multi-step forms**](#forms) have improved setting of display conditions and field requirements, returning to the previous step while preserving filled-in data, copying fields between forms, and linking selection fields to code lists.
>
> You can customize the [**New home screen**](#home-screen) by selecting widgets, their size and order. This way you have the necessary data in one place. [**Quick search**](#home-screen) available throughout the administration via Ctrl+K / ⌘K will help you find pages, files and settings.
>
> [**Semantic Search**](#semantic-search) allows visitors to find pages based on the meaning of a question and optionally display an AI answer compiled from the content of the site. The new [**headless mode**](#headless-mode) makes site content, navigation, news and search results available via a REST API for web applications with their own frontend.

!>**Before updating:** Review [breaking changes](#breaking-changes) and requirements for modifying the environment, configuration, or custom extensions.

### Home screen

- We have converted the [Home screen](redactor/admin/welcome.md) into a widget system so that you have the data you need to work in one place without having to navigate through individual parts of the administration. You choose the widgets yourself and set the displayed data, size and order according to your needs (#58806).

<div class="video-container">
    <iframe width="790" height="444" src="https://www.youtube.com/embed/X2GNFn8IpCI" title="YouTube video player" frameborder="0" allow="accelerometer; autoplay; clipboard-write; encrypted-media; gyroscope; picture-in-picture" allowfullscreen></iframe>
</div>

- [Quick search](redactor/admin/search/README.md) is available from the header of the entire administration by the **Search…** button or the shortcut **Ctrl+K / ⌘K**. It offers page suggestions by name and URL, results from page content, files, users, text keys and menu items. You can transfer the selected term to the appropriate section with additional filters (#348).

![](redactor/admin/search/quick-search.png)

- New [AI Chat](redactor/admin/search/README.md#ai-chat) tab in quick search allows you to chat with an AI assistant. It supports assistant selection, continuous display and pausing of replies, Markdown with tables, and text copying. For saved OpenAI and Gemini chats, you can add images and documents by dragging anywhere into the chat area, search the history, and download attachments from the **Chat Files** panel. History and attachments are only available to the chat owner in the respective domain. Switching assistants preserves written messages and unsent attachments; you can zoom in or maximize the window. The magnifying glass in the history header displays chat search; attachments are added with the plus icon. The Slovak interface and documentation use the "chat" label (#386).

![](redactor/ai/chat/chat-history.png)

- The [What's New] panel (redactor/admin/welcome.md#What-is-new) supplements the news of the installed version with videos and posts from YouTube and Facebook of WebJET CMS. The **New** label is hidden after expanding the panel and again notifies about new content (#358).

### Account login and protection

- [User menu in the header](redactor/admin/README.md#user-menu) displays account information, number of active sessions, and two-factor authentication status. The **Active logins** item opens the custom logins management from any administration page. The documentation contains a current screenshot and description of all menu items (#351).

- WebJET CMS now [records the browsers you log in from](redactor/admin/logon.md#login-from-a-new-device). Logging in from a new browser will display a notification on the home screen and send an email so you can recognize someone else logging into your account. You can confirm your own device with an email link or a one-time code via **It was me** (#340).

![Account devices overview on the My Devices tab](redactor/admin/device-my-devices.png)

- If you do not know the login, you can [block the device and end its active logins](redactor/admin/welcome.md#ak-prihlanie-nepoznáte). The next time you log in from a blocked browser, after entering the correct name and password, **Verification of blocked device** will be displayed. To unblock and enter the administration, you must enter the six-digit code from the account email; if 2FA is enabled, this verification will only be performed after the code from the authentication application. Detailed instructions are in the [login instructions](redactor/admin/logon.md#overenie-zablokovoho-zariadenia) (#340).

![Verify a blocked device before entering the administration](redactor/admin/logon-device-verification.png)

<div class="video-container">
    <iframe width="790" height="444" src="https://www.youtube.com/embed/GgSgLLz7Nus" title="Neznáme prihlásenie do WebJET CMS? Ako skontrolovať a zabezpečiť účet" frameborder="0" allow="accelerometer; autoplay; clipboard-write; encrypted-media; gyroscope; picture-in-picture" allowfullscreen></iframe>
</div>

- Specific logins via `doFilterLogon` and `wjlogontoken` will be rejected by the blocked browser without an email prompt. To unblock, the regular login form in the same browser must be used (#340).

Device tracking can be disabled by setting the configuration variable `adminNewDeviceDetectionEnabled` to false. When logging in, the [approximate location](admin/setup/configuration/dashboard.md#login-approximate-location) is also determined by the IP address, which can be disabled by setting `adminLoginLocationApiKey` to the value `DISABLED`.

### Websites

- Statistics - renewed [Click Map](redactor/apps/stat/heat-map.md) with support for different window widths, fixed containers and preview of historical page versions. Measurement is enabled in a template or template group and respects consent to statistical cookies (#318).
- Page editor - new menu [Styles](redactor/webpages/working-in-editor/README.md#working-with-styles-and-text-formatting). It displays active styles with the option to remove them and allows you to select the edited paragraph, column or entire section. For proper functionality, it is necessary to have correctly set [CSS selectors](frontend/page-builder/blocks.md#structure-selectors) and created [additional comments](frontend/examples/template-bare/README.md#searching-and-style-groups) in the CSS file of the website. (#356).

<div class="video-container">
    <iframe width="790" height="444" src="https://www.youtube.com/embed/IomtyBHpx64" title="YouTube video player" frameborder="0" allow="accelerometer; autoplay; clipboard-write; encrypted-media; gyroscope; picture-in-picture" allowfullscreen></iframe>
</div>

- Website Trash - added [automatic deletion of old pages and folders](redactor/apps/gdpr/data-deleting.md) from the trash according to the set retention period. Added the ability to delete pages and folders in the trash and in the [Data deletion](sysadmin/data-deleting/README.md) section according to the selected date range. Unified logic for calculating the number and deleting, fixed permanent deletion of the trash folder and empty folders (#271).

![](sysadmin/data-deleting/database-delete.png)

- Redirects - user-created redirects are distinguished from automatic ones (marked with a gray background) and can be [filtered in the redirect list] separately (redactor/webpages/redirects/README.md#automatic-and-user-created-redirects) (#58625).

![](editor/webpages/redirects/redirect-path.png)

- SEO - added a separate setting **Search engine tracking** with options **According to crawl settings**, **Enable tracking** (`follow`) and **Disable tracking** (`nofollow`). HTTP header `X-Robots-Tag` and Ninja `${ninja.page.robots}` use the same logic: when indexing without restrictions, they return `all`, otherwise a combination of directives `noindex` and `nofollow` according to the page settings. More in [Ninja documentation](frontend/ninja-starter-kit/ninja-jv/page/README.md#indexing-settings-string) (#OSK563).
- SEO - in [template groups](frontend/templates/template-groups.md#karta-seo) it is possible to set a default SEO description, image and image alternative text. The Ninja object `Page` will use them if the page does not have its own values ​​specified; the value `${ninja.page.seoImageAlt}` for `og:image:alt` has also been added (#OSK593).

![](frontend/templates/temps-groups-edit-seo.png)

- Ninja - added [dimension generation](frontend/ninja-starter-kit/ninja-bp/README.md) SEO image `og:image:width` and `og:image:height` (#OSK563).
- Templates - added option to set the movement of `<style>` and `<link rel="stylesheet">` tags from the page body to `<head>` via [template option](frontend/templates/templates.md) with support for global configuration variable `showDocMoveStyleToHead`. Blocks in IE conditions, `noscript` and `script` remain in place (#231).

![](frontend/templates/templates-edit-advanced.png)

- Added **Thumbnail** tab in the image insertion dialog for setting parameters for [generating thumbnail images](redactor/webpages/working-in-editor/README.md#thumbnail-tab) `thumbnail`. Free size setting mode is supported, as well as [precisely defined size](frontend/thumb-servlet/README.md#constraints) mode by selecting from the options (#58317,#58758).
- Size selection shows both the mode name and the `ip` number. `learn/check/allow` modes also offer a custom size, `strict` requires an allowed combination, and `deny` the card is hidden. An existing disallowed thumbnail is flagged in `strict` mode and requires a replacement (#353).

![](redactor/webpages/working-in-editor/image_dialog-thumb.png)

- Added [Document Manager](redactor/files/file-archive/README.md) tab in the insert link dialog for easy insertion of file links in the document manager, uploading new files, and managing them. Learn more in [File Links and File Uploading](redactor/webpages/working-in-editor/README.md#odkazy-na-syubory-a-nahravanie-syuborov) (#58593).

![](redactor/webpages/working-in-editor/link_dialog-file-archive.png)

- Document Manager files in the `/files/archiv` folder are only available for viewing and selection in the link and image insertion dialogs. Uploading, renaming, deleting and other editing can only be done via [Document Manager](redactor/files/file-archive/README.md) (#298,#313,#317).

![](redactor/webpages/working-in-editor/link_dialog-read-only-archive.png)

- [Photobank](redactor/webpages/working-in-editor/README.md#karta-fotobanka) - when downloading an image from the photobank, it is possible to set the file name. The name is automatically pre-filled and cleaned, the extension is determined by the source image and the existing file is not overwritten. Also added support for selecting the image type and category and the ability to search for video files (#58645).

![](redactor/webpages/working-in-editor/image_dialog-pixabay.png)

- Page Builder - elements marked with the CSS class [`pb-duplicable`](frontend/page-builder/settings.md#duplicate-element-orange-color) can be moved, duplicated, and deleted within the same parent. Custom or multiple selectors can be set via `pbCustomSettings` (#58750).
- Page Builder - added the ability to create a [div.pb-section](frontend/page-builder/settings.md), which will get the normal section control. Additionally, `!INCLUDE(...)!` applications inserted directly in a section, or containers, display a preview even though they are inserted outside the normal column (#osk711).
- Page Builder - modified [editor control](redactor/webpages/pagebuilder.md). Added fixed top bar with path to selected block, **Structure** panel, quick actions and mode for inserting sections, containers and columns directly into the page. Frames can be hidden or shown for the entire block hierarchy. Block library has a compact window with previews, categories and combined search with tags. Style settings use drop-down property groups and indicate the currently edited block (#308).

<div class="video-container">
    <iframe width="790" height="444" src="https://www.youtube.com/embed/B_m_vPPel80" title="YouTube video player" frameborder="0" allow="accelerometer; autoplay; clipboard-write; encrypted-media; gyroscope; picture-in-picture" allowfullscreen></iframe>
</div>

- Page Builder - improved detection of changes in the HTML code of the page so that the message "You probably have unsaved text in the editor" is not displayed even if you have not actually changed any text on the page (#317).
- Page Builder - fixed saving pages with incomplete HTML structure and invalid links to older editor instances. The content of such elements will be preserved along with current edits to other blocks (#400).
- [Page Builder](redactor/webpages/pagebuilder.md) - after clicking on the + in the yellow line in the **Insert Block** window on the **Basic** tab, the **Image** and **Application** options have been added. They will open the corresponding editor dialog and allow you to insert content at the selected location (#339).
- Page Builder - added [block copying between pages](redactor/webpages/pagebuilder.md#block-copying-between-pages). The **Copy** and **Paste** options transfer sections, containers, and columns with content and custom styles. The editor will only offer locations suitable for the block type. The clipboard is valid for 30 minutes from the time of copying (#353).
- Templates - on the Advanced tab you can set [removing links from page URL](frontend/templates/templates.md#advanced-tab): according to `urlRemoveSpojky`, always remove or keep. This way, the blog can keep links even when removal is enabled for the rest of the site (#353).
- Changing the folder URL with application to subfolders and subpages also updates non-displayed pages, scheduled versions, versions awaiting approval, and the last working version. It preserves their content, status, and publish date; scheduled publishing no longer reverts to the original URL (#353).
- SEO - **Browse** settings offer separate options to enable (`index`) and disable (`noindex`). **HTTP Headers** section on the Basic tab shows the current preview `X-Robots-Tag`, `Referrer-Policy` and, if redirect is set, `Location` according to unsaved page settings and server configuration (#353).
- History - users with the **Clean database** permission can [delete historical versions](redactor/webpages/history.md) directly in the page editor, also by mass selection. The currently published version and versions awaiting approval are protected. Without this permission, canceling future scheduled publishing remains available (#353).
- Planned publishing - when enabled `plannedPublishingEnabled`, a future version of the page can be prepared with protected images, documents, and a separate set of media [procedure and conditions of deployment](redactor/webpages/planned-publishing.md) (#362).

<div class="video-container">
    <iframe width="790" height="444" src="https://www.youtube.com/embed/z3QGUdDG2pk" title="YouTube video player" frameborder="0" allow="accelerometer; autoplay; clipboard-write; encrypted-media; gyroscope; picture-in-picture" allowfullscreen></iframe>
</div>

- Websites - new menu [More actions](redactor/webpages/README.md#more-actions-and-bulk-change-of-groups) in the right part of the toolbar includes bulk addition and removal of tags and user groups without overwriting other groups. Rights groups and email groups are selected together. We have also moved link checking, page statistics, saving as AB test and Import/Export (#368).

![More Actions menu in the website list](redactor/webpages/more-actions.png)

- Web pages - [default tree settings](redactor/webpages/README.md#default-settings-for-users) for a new user can be set via the configuration variable `webpagesTreeDefaultSettings` (#368).
- Page Editor - in a narrow window, the tool groups are moved to the [More Tools panel](redactor/webpages/working-in-editor/README.md#tool-panel-in-a-narrow-window). The bar does not wrap into another strip and does not overlap the editor and size switcher. The button with three dots is directly behind the last group of icons and has a bubble tip. The same control works in the Standard Editor and in the Page Builder (#372).

![More Tools Panel in the Page Builder Mobile Preview](redactor/webpages/working-in-editor/toolbar-overflow.png)

- Page Builder - dialogs that do not fit within the preview width will automatically expand to the size of the browser window. After confirmation or closing, the original preview width and page offset will be restored. Page Builder controls use the administration language (#372).
- Images - added support for images and animations in [AVIF format](frontend/thumb-servlet/README.md#images-avif). Server-side editing, watermarking, and thumbnails via `/thumb` preserve frames, transparency, and animation timing. Processing requires `ImageMagick` 7.1.2-34 or later with `libheif` 1.22.0 or later. Image editor saves a static image (#371).

- Mirroring the structure - before deleting a page or folder, a [list of mirrored items](redactor/webpages/README.md#deleting-mirrored-pages-and-folders) will be displayed, which will also be deleted.

![](redactor/webpages/mirroring/delete-groups.png)

- Structure mirroring - the **Show mirroring** option in the tree structure display settings adds [language version links](redactor/webpages/README.md#navigation-between-mirrored-folders) and [warnings about incorrect mappings](redactor/webpages/mirroring/groups.md#warnings-in-tree-structure) to the tree (#370).

![](redactor/webpages/mirroring/tree-navigation.png)

- AI Chat by field - added saved history filtered by the same field and record. You can search, open and continue an older conversation even after closing the editor; replies remain available for insertion into the field.
- AI Chat in the field and in the page editor - added image and document upload for assistants with history support. You can select files with the plus icon, drag and drop into the message, or insert an image from the clipboard - the assistant will process them along with the page content (#386).

<div class="video-container">
    <iframe width="790" height="444" src="https://www.youtube.com/embed/60TS777DwrI" title="Ako vytvoriť pozvánku na web z PDF pomocou AI | WebJET CMS" frameborder="0" allow="accelerometer; autoplay; clipboard-write; encrypted-media; gyroscope; picture-in-picture" allowfullscreen></iframe>
</div>

![](redactor/ai/datatables/pb-chat-preview.png)

### Headless mode

Added [headless mode support](frontend/headless/README.md), in which WebJET CMS serves purely as a `backend` CMS. Page content, navigation, news and search results are available via REST API. Frontend application (e.g. Astro, Next.js, Vue, React or any HTTP client) downloads the data and displays it according to its own templates (#258).

![](frontend/headless/home.png)

In one WebJET CMS you can have multiple (dozens) domains and subsequently have smaller websites created in different technologies that consume and display content from the CMS system. Inserting standard applications such as photo galleries, forms, GDPR cookies, and the like is also supported.

![](frontend/headless/gallery.png)

- Redirects - added [redirect cleanup and optimization](redactor/webpages/redirects/README.md#redirect-cleanup) with preview of changes before committing. Cleanup removes old, duplicate and cyclical redirects and shortens redirect chains (#58629).

![](redactor/webpages/redirects/redirect-cleaning-analyzed.png)

### Forms

- Multi-step forms - an optional **Help** field has been added to the editor of each item after the field name. It supports multi-line formatted text and more extensive HTML content. It is displayed after the field name in the form via the `${hint}` tag and is also transferred when copying the item (#396).
- Easy form and multi-step forms - single-line field name and explanation editor does not allow headings, lists, or line breaks. Inserted text and HTML are converted to a single line, preserving highlighting, colors, and links (#396).
- Form Settings - added **Optional Fields** tab with fields A–F. Fields are also available in the Form Simple editor and via `FormSettingsEntity`. In the HTML of the translation keys, you can use [`${settings.*}`](redactor/apps/formsimple/README.md#fields-from-form-settings) tags for A–F, email settings, redirects, file limits, and appearance. They are also supported by the preview and email appearance of multi-step forms. A–F and the text before and after the email are enabled by HTML (#364).
- Multi-step forms - added option to edit [HTML button to previous step](redactor/apps/formsimple/README.md#html-button-code) via translation key `components.multistep.form.back_button` (#osk782).
- Multi-step forms - after unsuccessfully moving to the next step or submitting, the page will scroll to the first visible error message even when retrying (#58794).
- Forms - validation of uploaded files distinguishes between an illegal character in the name and an illegal extension. A name error will indicate the specific illegal character or string. File names in error messages are displayed as text to prevent any HTML tags in the name from being executed (#58794).
- Multi-step forms - when [returning to the previous step](redactor/apps/multistep-form/README.md#returning-to-the-previous-step) both the processed values ​​and the completed uploads are preserved (#58794).
- Multi-step forms - added [field-abandonment validation] (redactor/apps/multistep-form/README.md#field-abandonment-validation) enabled by default. To disable it, set the configuration variable `multistepform_validateOnBlur` to `false` (#58794).
- [Forms](redactor/apps/form/README.md#possible-configuration-variables) - both classic and multi-step forms respect `sendMailSaveEmail` and save emails as `.eml` files to `sendMailSaveEmailPath` instead of SMTP sending. If the write fails, the form reports an error.
- Multi-step forms - added [return to previous step](redactor/apps/multistep-form/README.md#return-to-previous-step) with restoring saved values ​​and files and [CSS template selection](redactor/apps/multistep-form/README.md#css-templates) for each inserted instance and preview in the administration (#58742).

<div class="video-container">
    <iframe width="790" height="444" src="https://www.youtube.com/embed/5ooxA3JVWc0" title="YouTube video player" frameborder="0" allow="accelerometer; autoplay; clipboard-write; encrypted-media; gyroscope; picture-in-picture" allowfullscreen></iframe>
</div>

- Multi-step forms - fixed evaluating conditions after unchecking a box when returning to the previous step. A hidden or no longer required field will not block continuation due to the originally saved value (#58742).
- [Multistep form statistics](redactor/apps/multistep-form/stat.md) has been extended with a date filter and advanced metrics for views/attempts/languages ​​etc. (#58509).

![](redactor/apps/multistep-form/stat-section-advanced.png)

- Multi-step forms - [empty option](redactor/apps/multistep-form/README.md#empty-option) in a group of selection fields displays the adjustable text **Without selected option** (#381).
- Added the ability to easily set up checkboxes and groups of checkboxes/select fields in multi-step forms (#58517).

![](redactor/apps/multistep-form/form-item-editor-advanced.png)

- Added the ability to link a selection field and a group of checkboxes/selection fields to a dial pad in multi-step forms (#58517).

![](redactor/apps/multistep-form/form-item-editor-advanced-enum.png)

- Added the option to set the maximum combined file size in the form, previously only the size for a file could be set, if the form contains multiple files, it is possible to set the maximum size for all files together (#58517).
- [Multistep Forms](redactor/apps/multistep-form/README.md) - added duplication of the entire form including settings, steps and items. The item editor displays their automatically generated identifier and supports custom error message, whitespace trimming, empty option in picklist and new field type autocomplete with diacritic-insensitive search (#osk573).
- [Multistep forms](redactor/apps/multistep-form/README.md) - it is possible to insert item values ​​using tags in the introductory text of the step and [page with email version](redactor/apps/form/README.md#tab---settings). The recognition of name and email fields by the beginning of the identifier, language processing, reCAPTCHA v3, independent insertion of multiple form instances on one page and deleting all responses without deleting the form definition (#osk573) have been fixed.
- [Multistep forms](redactor/apps/multistep-form/README.md) - added the ability to enter a custom error message and trim spaces at the beginning and end of the text entered by the visitor (#osk573).
- Easy form and multi-step forms - [custom HTML tooltip code](redactor/apps/formsimple/README.md#custom-html-tooltip-code) in the translation key `components.formsimple.tooltipCode` supports tags with field, item and step identifiers, including the unique `${tooltipId}`. The control can thus be unambiguously linked to the tooltip content using `aria-describedby` even when the form is repeatedly inserted into the page. After each step is displayed, the multi-step form publishes an [event `WJ.multistepForm.stepShown`](redactor/apps/multistep-form/README.md#javascript-event-after-display-step) on the `window` object with references to its HTML elements and form and step identifiers (#306).
- Easy form and multi-step forms - the default tooltip is now available with both mouse and keyboard, provides a stable contextual title and description, remains displayed when the cursor is moved to its content, and can be closed with the `Escape` key (#306).
- Multistep forms - added [copy fields between forms and steps](redactor/apps/multistep-form/README.md#copy-fields-between-forms). Paste opens the editor with saved field settings; display conditions and obligations are not carried over. Internal clipboard works across browser tabs and allows repeated pasting for 30 minutes (#58826).
- Multi-step forms - added option [Show content without redirection](redactor/apps/form/README.md#tab---settings). The switch will use the web page from the **Redirect after completion** field and after successful submission will replace the default message with its content without changing the URL address. If the visitor does not have permission to view the web page, the default message about successful submission will be displayed (#58826).
- Multistep forms - the new [Bindings](redactor/apps/multistep-form/README.md#bindings) tab in the field editor displays separate lists of fields that use its value in display and obligation conditions (#377).

![](editor/apps/multistep-form/tab-relations.png)

- Multi-step forms - when setting display conditions and obligations, the compared value for selection fields is selected from their options, including code lists and common radio groups. There is no need to enter values ​​manually (#391).

<div class="video-container">
    <iframe width="790" height="444" src="https://www.youtube.com/embed/rsLmwmGuP8k" title="Formulár, ktorý sa prispôsobí odpovediam návštevníka | WebJET CMS" frameborder="0" allow="accelerometer; autoplay; clipboard-write; encrypted-media; gyroscope; picture-in-picture" allowfullscreen></iframe>
</div>

- Multi-step forms - selecting **Form Step** in the item editor now shows the current step number even after changing the order of steps by dragging with the mouse (#392).
- Regular expressions - the list displays the translated name according to the administration language and indicates the original name as **Translation key**. The **Allowed value** selection in multi-step forms uses the format **code - name** (#387).
- Multi-step forms - fixed typo in translation keys from `components.mustistep.*` to `components.multistep.*` (#378).
- Multi-step forms - auxiliary statistics entries on [public cluster node with limited database rights](install/config/ro-user.md#multi-step-forms) no longer block form display, validation, or submission. In case of an error, the visitor will see the application name instead of the Java class name (#384).
- Delayed email sending - increased column `emails.message` to `LONGTEXT` in MySQL/MariaDB so that saving a large HTML email does not fail. Added [instructions for smaller CSS for email and PDF](redactor/apps/form/README.md#css-styles-for-email-and-pdf) (#374).

### Semantic search

- Added support for **MariaDB Vector** as an alternative to `PostgreSQL/pgvector` for semantic and hybrid search and RAG responses. The minimum supported version is **MariaDB 11.8 LTS**, we recommend **11.8.9 or later patch**. Versions from **12.3 LTS** include search acceleration. The minimum and recommended versions of PostgreSQL, pgvector and MariaDB and their benefits are in [database requirements overview](custom-apps/apps/rag/semantic-search/README.md#supported-databases-and-versions) (#232).
- An unavailable standalone RAG database no longer blocks CMS startup. RAG persistence is initialized only on first use and allows another attempt after a failed connection without restarting the CMS (#232).

- Added support for [semantic search](redactor/apps/semantic-search/README.md) built on the `pgvector` and `OpenAI embeddings` vector database technology. It allows visitors to find relevant pages based on **the meaning of the query**, not just keyword matching (#211).
- Added hybrid semantic search mode and optional RAG response from indexed content. The **Search** app has new settings for search type, hybrid behavior, AI assistant selection, and response context limits (#58521).

<div class="video-container">
    <iframe width="790" height="444" src="https://www.youtube.com/embed/KL28HZHyCSQ" title="Ako funguje sémantické vyhľadávanie s AI odpoveďou | WebJET CMS" frameborder="0" allow="accelerometer; autoplay; clipboard-write; encrypted-media; gyroscope; picture-in-picture" allowfullscreen></iframe>
</div>

![](redactor/apps/semantic-search/rag-result.png)

- Embedding indexing and search uses the provider and model set in the system AI assistant. Indexes of different providers and models can coexist; the **Semantic Index** page displays the current setting and preserves other combinations when re-indexing. The core of embedding requests, responses, and provider communication has been separated into the `webjet-ai` library; WebJET CMS continues to handle assistant selection, indexing, and vector storage (#58694).
- AI assistants and **semantic search** - added support for [local models](redactor/ai/settings/README.md#local-models) for text generation, translation and embedding directly on the server without sending content to an external AI service. These models can **run on regular hardware** (CPU), **do not require special graphics cards** (#58561).
- Semantic search - local [reranking of results](custom-apps/apps/rag/semantic-search/README.md#reranking-of-results) improves the ranking of results and the selection of RAG context based on the textual match to the query. It does not require additional AI calls or re-indexing (#58778).
- Semantic search - text chunks have a maximum of 50% larger than the target size (by default `1500` characters). Markdown preserves entire sections and blocks that fit within the maximum, and combines short sections with a common heading context. Larger content is broken down by sentences and words. Changes are applied after re-indexing. More in [indexing description](custom-apps/apps/rag/semantic-search/README.md#1-indexing) (#58778).
- Semantic search - added [Markdown documentation support](custom-apps/apps/rag/markdown-search.md) from both web and local folders (`file:`), scheduled change indexing, Docsify search by language and directory, and optional RAG response. New **Markdown documents** tab allows indexing and removal via folder tree selection. Language is derived from file path. Index is common to all domains; AI assistants and consumption belong to the domain of the performed operation. Search respects SPAM protection limits even before calling AI and displays a message when they are exceeded. Setting the alias `file:/docs`, task parameters `koreň|doména`, and migrating legacy indexes are described in the tutorial (#58778).

### Applications

- AI assistants - new tab [Token limits](redactor/ai/settings/README.md#karta---limity-tokenov) allows you to limit the assistant's consumption and view its development over the last 14 days. Notifications will be sent to the specified notification email when the 75% and 100% limit is reached. After the limit is reached, further requests will be blocked. Consumption can be reset manually for selected assistants or the current domain, or regularly for all domains with the `AiTokenUsageReset` task, which runs every day at midnight (#400) by default.
- AI assistants - fixed handling of continuous text responses including Gemini. Token counts and error messages are now handled correctly even when splitting or merging network blocks; technical data is not inserted into the generated text. An interrupted response is no longer marked as successfully completed.
- Enumerations - type selection and management moved to the tree in the left panel with search. More in [Enumerations documentation](redactor/apps/enumeration/README.md) (#58786).
- Blog - selecting and adding sections are available in the tree in the left panel with search. More in [Blog documentation](redactor/apps/blog/README.md) (#58786).
- News - folder selection has been moved to the tree in the left search panel, also available in the application editor. Automatic folder search skips blogger roots and their subfolders. More in [News documentation](redactor/apps/news/README.md) (#58786).
- E-commerce - added optional [price rounding](redactor/apps/basket/rounding.md) to calculate the basket from the displayed price per item. The number of decimal places is determined by `currencyFormat` ; templates with the `iway:curr` tag will automatically adopt the new formatting (#316).
- Codebooks - for named string fields, the field type, selection options, mandatory, help text, and length restrictions can be set in the new [String Field Types] tab (redactor/apps/enumeration/README.md#karta-typy-ťazcových-polí) just like for optional fields. The menu and configuration names are based on the last saved version of the codebook type. Unnamed fields remain hidden, are not evaluated as mandatory, and fields without a specific configuration are displayed as regular text. Older custom Excel templates and REST API integrations need to be modified from `string1` to `string12` to `fieldA` to `fieldL` (#58641).

![](editor/apps/enumeration/editor_stringFieldTypes.png)

- E-commerce - added [Statistics] application (redactor/apps/eshop/stats/README.md) with summary indicators, filtering by status, currency and period, and graphs of sales, products, categories, delivery methods and payment methods (#58065).

![](redactor/apps/eshop/stats/stats.png)

- Added new application [Language Redirect](redactor/apps/language-redirect/README.md) to automatically redirect visitors to the language version of the page based on language detection from the HTTP header `Accept-Language`. It supports up to 8 language assignments per URL, respecting the language cookie, and the option to redirect only to the root URL (#58497).

![](redactor/apps/language-redirect/editor-basic.png)

- Reservations - the **Time Reservation** and **Day Reservation** applications have a unified visual style according to the `Vanilla Calendar` calendar, adjusted contrasting cell colors according to `WCAG`, separated visual CSS styles into separate files, and **Time Reservation** displays the actual price in the hourly cells according to the price list of the reservation object (#58565).
- Reservations - a new application [My Reservations] (redactor/apps/reservation/my-reservations-app/README.md) has been added, which will show the logged-in user an overview of their reservations, reservation status, and the option to delete allowed future reservations (#58565).

![](editor/apps/reservation/my-reservations-app/app-page.png)

- Document Manager - added folder tree view (#58593).

![](redactor/files/file-archive/datatable.png)

- Document Manager - added ability to upload multiple files at once via `drag&drop` (#58593).

![](redactor/files/file-archive/drag-drop-upload-dialog.png)

- Document Manager - when [bulk uploading files](redactor/files/file-archive/README.md#bulk-uploading-files) it is possible to set a common validity on the **Basic** and **Advanced** tabs, schedule a later upload with email notification, and enter extended document metadata (#58754).

![](redactor/files/file-archive/drag-drop-upload-settings-dialog.png)

- Document Manager - improved file system rights checking. The icon for adding a folder is only displayed if the user has write rights, rights are checked when selecting a folder, if the user does not have write rights to files in `/files/archiv` an error message (#osk802) is displayed.
- Folder selection - disabled folders in the tree structure are displayed with a folder icon with a cross (#osk802).
- Document Manager - the folder tree has a minimum width of 200 px so that the search field with buttons does not extend into the table even when setting a smaller ratio. Therefore, the width settings in pixels offer values ​​starting from 200 px (#360).
- Document Manager - **Product** and **Category** fields normalize hard spaces, tabs, and line breaks, merge repeating spaces, and remove trailing spaces and distracting invisible characters from copied text when saving, renaming, and bulk uploading. **Warning:** When resaving an existing document, hard spaces in the title, products, and so on are removed. Filters in the application in websites are not automatically updated. If they use the original name with hard or repeating spaces or invisible characters, the document may not appear in the filtered list after saving. Correct the names in all affected documents and set the filters in the applications to the new values. Saving one document will not correct other documents with the same product or category name (#360).
- Document Manager - in [website application](redactor/files/file-archive/file-archive-app.md#tab---advanced) added sorting by validity start and end, product code, product, category, file name and document size (#359, #osk791).
- Document Manager - the configuration variable `fileArchivCheckHistoryValid=false` can be used to enable downloading of historical versions even outside the validity period; historical versions of documents will then also be displayed in the application on the website. The dates remain displayed in the archive; the default value `true` maintains the validity check from and to. More in [documentation](redactor/files/file-archive/README.md#validity-and-downloading-historical-versions) (#380).
- In the **Pre-made Blocks** application, use the pencil next to the **Doc ID** field to open the [source page editor directly in the block dialog](redactor/apps/htmlbox/README.md#web-page) (#430).

### Gallery

- Added the ability to set a separate [resizing method for a large image](redactor/apps/gallery/structure.md#tab-dimensions) independent of the small image. By default, the same resizing method is used as set for the small image. The setting can optionally be copied to subfolders (#58633).

![](redactor/apps/gallery/dir-sizes-tab.png)

### Data tables

- The **Settings → Data Tables** section combines [Field Settings](frontend/datatables/fields-settings.md), [Tab Settings](frontend/datatables/tabs-settings.md) and [Optional Fields](frontend/datatables/custom-fields-settings.md). You can change the names, order, and display of fields for individual entities and domains, or disable their editing. You can also edit editor tabs and create your own tabs with optional fields. **Warning:** The original **Optional Fields** permission (`customFields`) has been removed. After the update, the relevant users or permission groups must be assigned the new **Data Tables** permission (`dataTablesConfig`). The original permissions will not be automatically transferred (#366).

<div class="video-container">
    <iframe width="790" height="444" src="https://www.youtube.com/embed/xkgdP7odoPA" title="YouTube video player" frameborder="0" allow="accelerometer; autoplay; clipboard-write; encrypted-media; gyroscope; picture-in-picture" allowfullscreen></iframe>
</div>

- Web pages - when saving, the values ​​of fields hidden in the editor and fields with editing disabled will be preserved according to the same rules as in other data tables. When editing from history, the values ​​from the selected version of the page will be used (#366).

### Optional fields

- Fully implemented [custom field settings] functionality (frontend/webpages/customfields/custom-fields-settings.md). Allows you to centrally set field properties without editing translation keys. All field types are supported (text, textarea, select, multiselect, autocomplete, enumeration, image, link, JSON and more) with type-specific settings such as maximum text length, selection options, linking to code lists or dependency on other fields. The user interface also offers an easy way to set possible values ​​for select/autocomplete fields (#58529).

![](frontend/webpages/customfields/custom-fields-settings-editor.png)

- Added option to set optional field as required (#58413).
- Empty required optional fields no longer block deleting records in data tables, including website folders (#414).
- Added new optional field types [radio check box and radio check box](frontend/webpages/customfields/custom-fields-settings.md#difference-between-selectmultiselect-and-radiocheckbox) with support for both static options and codebook linking. The `multiselect` type now also supports [codebook linking](frontend/webpages/customfields/custom-fields-settings.md#option-source). The original `enumeration` type has been replaced by an option source switch for types `select`, `multiselect`, `radio` and `checkbox` where options are loaded from a linked codebook for all these field types (#58637).

<div class="video-container">
    <iframe width="790" height="444" src="https://www.youtube.com/embed/kYG86QHoTho" title="Ako nastaviť vlastné polia priamo v administrácii WebJET CMS" frameborder="0" allow="accelerometer; autoplay; clipboard-write; encrypted-media; gyroscope; picture-in-picture" allowfullscreen></iframe>
</div>

- Added [JSON Editor](developer/datatables-editor/customfields.md#json-editor) type (`jsoneditor`) for direct input of JSON object with line numbers and formatting button (#311).

![](frontend/webpages/customfields/webpages-jsoneditor.png)

### Accessibility

- Administration - extended keyboard control and screen reader support for data tables, modals and notifications, tooltips, date and color pickers, and HTML editor. Improved focus shifting and returning, row and cell selection, accessible names and ARIA states, required field marking, control contrasts, and a skip to main content link. Automated regression `a11y` tests for these scenarios (#235) have been added.

### Multiweb

- Added option [create new domain](install/multiweb/config.md) from the control domain, it will also create user, template group, template and system pages (#58525).
- Added template group list view (#58525).
- All domain redirects can be edited in the control domain.
- Added option to view all files in the management domain.
- GDPR - fixed adding and editing cookies in other domains without permission to edit all translation keys. Provider, purpose and validity are stored and displayed for the current domain (#344).

### Other minor changes

- Server monitoring - in the current values, the [Character encoding] section has been added (sysadmin/monitoring/README.md#character-encoding), which displays the encoding of HTTP responses, JVM and locale environment of the running application server process (#305).
- Configuration - added hierarchical tree of configuration variables with **Changed**, **Custom**, **All** views and module branches (#293).
- Configuration - variables are sorted by name from A to Z by default in all branches of the tree, so after editing the value, the variable will remain in its place. If you have saved your own sorting, it takes precedence throughout the tree.
- Configuration - added **Set Temporarily** option, which sets the value of the configuration variable only on the current node without saving it to the database. After a restart, the value saved in the database will be restored (#291).

![](admin/setup/configuration/page.png)

- Automated tasks - added option to [manually run task](admin/settings/cronjob/README.md) on node or node group set in **Runs on node** field. Original local run on current node remains available with separate button (#58718).

- Translation keys - added tree structure of translation key prefixes with filtering of the list by the selected prefix (#58714).

![](admin/settings/translation-keys/dataTable.png)

- Explorer - added [Unused files] tab in folder properties (redactor/files/fbrowser/folder-settings/README.md#unused-files) to find and delete unused files (#58621).

![](redactor/files/fbrowser/folder-settings/folder_settings_unused_files_result.png)

- Explorer - added right **Allow uploading files with accents**, which allows preserving accents when uploading, creating, and renaming files and folders in folders `/files`, `/images`, and `/shared`. Without this right, names will continue to be automatically edited without accents (#58589).
- Login - faster loading of the home page in the administration - added cache for the list of recent pages, changed pages and audit logs (#58589).
- Export/import files - modified dialog design and responsive display of form fields according to the current administration design (#58581).
- Charts - added a new tree chart [`TreeChartForm`](developer/frameworks/charts/frontend/statjs.md#tree-type-chart) for visualizing hierarchical data with zooming, expanding, and maximizing (#58065).
- Google reCaptcha - added support for inserting multiple multi-step forms into a page, `invisible/reCaptcha/reCaptchaV3` mode is supported, error message edited to more understandable text (#osk573).
- Web pages - added highlighting of the element above which the context menu is called. Important if you want to perform the Delete element action, so you can see exactly which element is marked (#OSK675).
- Multiweb - added option to rename an existing domain + redirection after renaming (#58317-15).
- Multiweb - modified [display of template groups](install/multiweb/README.md) according to available templates and alias of current domain (#58317-17).
- Statistics - the set date/from-to range is saved in the browser and is remembered even after logging out/restarting the browser (#58065).
- Statistics - browsers are saved without a frequently changing version number. A manually triggered batch migration has been added in the WebJET Update section, which will merge historical records without a website outage. On the `/admin/v9/settings/stat-browser-migration/` page, click Analyze and then start the migration. After a successful migration, click Finalize. Finalization verifies the use of identifiers before deletion, including operating systems and their versions, preserves the values ​​used, and displays the progress of the scan by table. The list of `User-Agent` browsers has been updated for better detection (#303).

![](sysadmin/update/stat-browser-migration.png)

- Multi-step forms - added moving (`scroll`) to the beginning of the form after moving to the next step (#osk573).
- Explorer - when updating a file, the selection is limited to one file and a message warns of the wrong type (#317).
- Explorer - folder information no longer shows inaccurate recursive size (#317).
- Proxy - [exceptions `proxyHostsException`](install/config/README.md#httphttps-proxy) supports wildcard patterns like `*.firma.sk` and `127.*`, comma and `|` separators, and case-insensitive comparison. The same normalized list is used for both HTTP/HTTPS and JVM settings `http.nonProxyHosts`. Changing the configuration requires a restart (#361).

### Bug fixes

- [Database cleaning](sysadmin/data-deleting/README.md) - when bulk deleting page history, the currently published versions, scheduled versions, and versions awaiting approval will be preserved (#320).
- Statistics - when a table is missing, a brief error message is written in the entire section without an exception stack trace. Other database errors retain a detailed trace (#318).
- Websites - after renaming or moving a folder, its subfolders can be immediately searched for by the new full path (#428).
- Websites - bulk changes to folder properties, such as menu display, will also apply to subfolders just created on another cluster node (#428).
- Web pages - when deleting a page just created on another cluster node, a confirmation window with a list of mirrored pages opens even before the local cache is synchronized (#428).
- Websites - when changing the availability of a folder in bulk, integrations will receive the `AFTER_SAVE` event only after subfolders have been updated. After republishing, their pages can also be indexed and these pages will appear again in searches limited to that folder (#425).
- Rights groups - if an editor has only individual pages assigned to them through a group, after logging in, their editing rights will be limited to these pages (#419).
- [Forms](redactor/apps/form/README.md) - the editor can open a multi-step form even before the first submission, if he has the right to edit at least one page on which the form is embedded. The author can edit an empty form immediately after creation or duplication (#419).
- Multi-step forms - when opening the **Form Items** or **Form Statistics** tab without access to the given form, an error message (#419) appears.
- Websites - the editor will edit a manually entered URL address when saving if it contains spaces or diacritics. In case of an inherited URL collision, it will save and display the assigned suffix (#417).
- AI Chat - after deleting an open chat, the assistant selection will only appear once in a new chat (#58878).
- HTML code embedding - content is decoded in UTF-8 without depending on the default JVM encoding, so that diacritics and other Unicode characters are not corrupted on the server.
- Structure mirroring - when a translation fails, for example after running out of DeepL quota, the user will receive a notification with the specific reason for the translator exception, including the HTTP code and available DeepL error message. Hard spaces and their HTML entities are normalized in folder names and generated URLs to avoid `nbsp` addresses and unnecessary redirects (#402).
- Data tables - after editing a single record, when forced to refresh the data, the page with the edited record is displayed according to the current sorting. In the configuration, the variable is searched by name even when its ID is changed. When deleting, the current page is preserved, or the last valid page is displayed. When creating a record, the pagination is still reset (#400).
- Multi-step forms - the item identifier is generated from the field name text without HTML tags so that name formatting does not affect the identifier (#396).
- Multi-step forms - when an item, step, or form is deleted, the corresponding display conditions and obligations are also deleted. Conditions for already deleted items do not block the deletion of the fields they referenced (#395).
- Multi-step forms - **Allowed Value** rules no longer reject empty optional fields. For required fields, regular expressions are also checked for empty values; mandatory conditions are also taken into account when submitting a step (#394).
- Page Builder - inserted cards will receive their own ID even when copied before initialization is complete, so that their links do not link to the original block.
- Data tables - entering the ID will open the record even after previous filtering without results.
- Websites - fixed [export to ZIP archive](redactor/webpages/import-export.md) for images inserted via `/thumb/` that were not originally added to the export (#389).
- Web pages - the image insertion dialog limits file selection to images, videos, and audio files, even in the Files folder. Unsupported types recognized by the browser are rejected before submission. Additionally, the server validates the extension before saving. You can change the behavior by setting the configuration variable `editorImageDialogAllowAllFiles` to `true`, which will cause all files to be displayed without filtering (#375, #430).
- Websites - page redirection is not saved in the browser cache for the logged-in administrator so that its change or cancellation will be reflected the next time the page is opened (#372).
- Spring applications - [error creating or executing application](custom-apps/spring-mvc/README.md#error-executing-application) will replace only its `INCLUDE` tag. Surrounding text, JSP applications, and other Spring applications will remain on the page, and the message will state the name of the application that failed (#384).
- Redis session - fixed uploading files in parts, consuming one-time CSRF tokens, and updating logged-in user data after editing profile via registration form. Changed objects are written back to session.
- Page editor - fixed a bug when opening a preview after restoring a session from a serialized storage, such as Redis. Missing editor data will be restored from the preview version of the page.
- Templates - creation, modification and deletion audit uses uniform prefixes `CREATE:`, `UPDATE:` and `DELETE:` with the template ID and name.
- Page Editor - when switching pages, it waits for CKEditor to complete the refresh so that the content of the previous page is not displayed and saved.
- Websites - slashes in the page title, menu title, and header, footer, or navigation selection are displayed as `/` instead of `&#47;`.
- AI assistants - when HTTP error occurs while generating an image, an error is displayed and the processing indicator is terminated. The request can be retried.
- Datatables - HTML editor [`QUILL`](developer/datatables-editor/standard-fields.md#quill) - the titles, alignment, and color menus are no longer clipped at the bottom of the dialog box and remain available even in a low browser window (#376).
- E-commerce - fixed adding a product category without a marked product in the table (#373).
- Web pages - Page URLs, redirects, and image perex now preserve parameters even after loading via JPA, including history. The HTML sanitizer no longer rewrites the `&` and `=` characters in URLs to HTML entities (#373).
- Websites - page redirection is not saved in the browser cache for the logged-in administrator so that its change or cancellation will be reflected the next time the pages are opened (#372).
- Page Editor - when auto-maximizing in a low or narrow window, the entire toolbar remains above the page content. Content no longer shines through under icons and group names (#372).
- Page Editor - on failure to retrieve content or value `undefined` an error is displayed and saving is stopped to avoid overwriting the original content. `contenteditable` attributes are removed on both loading and saving HTML, including code inserted in HTML mode (#369).
- Page Builder - when content loading fails, you can switch to HTML mode by restoring the last available HTML. The restore requires confirmation as it may not contain the latest changes (#369).
- Page Builder - after reopening the page, you can switch to HTML mode even on slow connections. Unsaved edits from Page Builder will also be displayed in the source code (#423).
- Page Builder - fixed displaying confirmation of page exit if the form or the web page itself sets the `onbeforeunload` event (#423).
- Page Builder - fixed editor freeze when opening HTML with remaining `contenteditable="true"` attribute. CKEditor no longer initializes twice on the same block.
- Page Builder - restoring focus after inserting content or a structural block, moving, duplicating, and closing properties or libraries does not move the page to the beginning of the editor. The fix also works in templates with smooth scrolling (`scroll-behavior: smooth`) (#389).
- Page Builder - unsupported elements marked `pb-editable`, such as list items `li`, no longer block switching from the HTML editor. Their content remains intact and can be edited via the parent editable area (#382).
- Page Builder - nested tags `pb-editable` and `pb-content` are removed before the editor is launched. Nested CKEditors are not created in one block and redundant markup is not copied when creating paragraphs or lists. Text and other CSS classes are preserved (#382).
- Email - fixed SMTP settings being affected between applications on a shared application server. Each send uses its own properties and mail session, so SSL port, authentication, or Amazon SES settings from another application are not transferred (#367).
- Page Builder - fixed accumulation of empty lines in HTML of nested blocks. When saving and switching to HTML editor, old extra lines between elements are also removed. Content of `pre`, `textarea` and spaces preserved via CSS `white-space` remain unchanged (#367).
- Webpages - fixed stuttering and jumping when [compare versions](redactor/webpages/history.md) if the page template uses smooth scrolling (`scroll-behavior: smooth`) (#367).
- Web pages - JSON editor now accepts fields and simple values ​​with comments. Fixed column splitting and scrolling in Page Builder and closing tooltip when editing from history (#346).
- Multi-step forms - fixed validation of fields with chained visibility conditions (#58794).
- Forms - fixed archiving of forms (#305).
- Forms - separate deletion of submitted data from settings and items. If a form is used by a displayed page or has data in the archive, the definition will be preserved and the notification will indicate the reason and the docId of the pages. When completely deleted, steps, items and their conditions will also be deleted (#393).
- Explorer - modified comparison of files with diacritics when checking the existence of a file when overwriting it - format `utf-8 NFC vs NFD` (#58317-12, #58698).
- Web pages - fixed adding empty `P` element to the end of the page (#58317-13).
- Websites - fixed loading of `ckeditor_button_sizes` value for button type `A` (#OSK674).
- SQL Monitoring - fixed lifecycle management of `PreparedStatement` measurements. The record is also deleted when closed before starting the measurement and individual `PreparedStatement` objects are distinguished by identity without JDBC calls `hashCode()` and `equals()`. Concurrent access uses `ConcurrentHashMap` and atomic state without a global `synchronized` block, so threads do not wait for a shared lock and measurements do not merge even when identity hashes collide.
- Page Builder - fixed unnecessary scrolling up/down the page if you were editing an application on a page (#343).
- Page Builder - fixed displaying the toolbar if the page does not contain any sections (#343).
- Page Builder - added option to set [structure window width](frontend/page-builder/settings.md) (#343)
- Administration - fixed display of check mark icon when an item is selected in the autocomplete menu (#osk800).
- Structure mirroring - [draft version](redactor/apps/docmirroring/README.md#edit-existing-webpage) no longer overwrites published translations and [bulk delete](redactor/webpages/README.md#delete-mirrored-pages-and-folders) no longer processes the same item repeatedly. Moving does not create duplicate language versions. When moving a folder, generated and inherited URLs are updated. Temporary cloning settings and mirror administration state are not shared between concurrent requests (#370).
- HTML code insertion - empty application no longer displays corrupted text in the editor or on the page. The empty value of the parameter `html` is retained (#407).

### Performance

- Cluster - in [automatic mode](install/config/README.md#auto-mode) the node skips its own cache refresh notification after saving the change. It processes changes from other nodes even if the shortened name matches. The sender is indicated by the node name and the instance UUID in a new column `cluster_refresher.node_source` with a capacity of 64 characters (#428).
- Multi-step forms - accelerated repeated field checks during filling (#58794).
- Optimized loading of template groups when displaying a page and searching for optional fields. The group is cached and reused without having to read it from the database (#311).

### Safety

- Thymeleaf - update from `3.1.5.RELEASE` to `3.1.7.RELEASE` fixes a bug that allowed bypassing restrictions when evaluating expressions in templates ([CVE-2026-136410](https://github.com/thymeleaf/thymeleaf/security/advisories/GHSA-2wmw-5fmc-m25v)).
- Updated libraries `org.json 20260719`, PostgreSQL JDBC updated to `42.7.15`, MariaDB JDBC `3.5.11`, `json-smart` to `2.6.1`, Apache Commons Codec `1.23.0`, PDFBox library to `3.0.8` and Swagger UI to `5.34.1` with DOMPurify `3.4.17` (#421).
- Weather - forecast import will reject XML with `DOCTYPE` declaration. If you use your own source in `weatherSourceApi`, it must provide a forecast without a DTD (#421).
- Local AI - for `ai.djl:api 0.36.0`, a Dependency Check exception for `CVE-2026-129266` has been added. WebJET AI unpacks and verifies models with its own code. DJL tokenizers receive already verified local files (#421).
- AI assistants - search in statistics and usage graphs only show records and assistants of the current domain (#58850).
- Websites - deletion checks permissions for all mirrored pages and also requires `deleteDir` for folders. [Unmirroring](redactor/apps/clone-structure/README.md#unmirroring) checks permissions for the entire subtree including configured domain and user group restrictions (#370).
- Dependency Check - updated libraries `Jackson 2.22.3 → 2.22.4`, `Jackson 3.2.3 → 3.2.4` with fix `CVE-2026-110879` and `undici 6.28.1 → 6.29.1` with fix `CVE-2026-109383`. Jackson update tightens type checking during polymorphic deserialization; custom integrations using Java class names in JSON need to be verified (#385).
- Dependency Check - exceptions for `CVE-2026-116802`, `CVE-2026-116803` and `CVE-2026-116804` in `DOMPurify 3.4.16` have been verified and constrained to the exact hash of the supplied `Swagger UI 5.34.0` bundle. The integration handles HTML strings without XHTML mode, `IN_PLACE`, `SAFE_FOR_TEMPLATES` and DOM returns; its hook does not remove nodes. The exceptions confirm the non-use of the affected modes, not a fix for the DOMPurify library (#385).
- Dependency Check - updated libraries `Hibernate Validator 9.0.0.Final → 9.0.2.Final` with fix `CVE-2026-93879`, transitive dependency `ASM 9.7.1 → 9.11.1` with Java bytecode processing fixes, and administration build dependency `ip-address 10.7.1 → 10.7.4` with fix `CVE-2026-111997`. The updates do not require a Java version change or application API modification (#385).
- Dependency Check - added exception for `CVE-2026-104828` in `neko-htmlunit 4.5.0`, existing exception for `CVE-2026-47842` was re-verified for `spring-security-crypto 7.1.2`. Verified integrations do not use `HTMLWriterFilter` or the old AES API. Exceptions are limited to specific versions; they should be re-evaluated when changing integrations. This is not a fix for these libraries (#385).
- Forms - prevented overwriting of the encryption key by the `encryptKey` parameter in the request. A forged, empty or corrupted parameter will not change the encryption of the stored values ​​or the HTML form of the form (#376).
- Node.js - development and build version in `.nvmrc` and `devcontainer` updated to `22.23.4`, which fixes the Brotli decoder vulnerability CVE-2026-111497. Locally and in build environments, update Node.js according to [installation instructions](developer/install/README.md#rspack-build-js-css-a-pug-files) (#373).
- Web pages - when saving, the rights to the original page and to the target folder when moving are verified. Changing the ID and folder in the request does not allow you to download another page (#373).
- Web pages - page title and menu title are cleaned of dangerous HTML on both save and load (#373).
- HTML sanitization - added shared `AllowSafeHtmlAttributeConverterWithSave` to sanitize HTML on both save and load. Used for path from folder names in pages and history; older JDBC writes are also handled.
- Datatables - when rendering links and images, URLs in HTML attributes are escaped so that embedded quotes cannot create another attribute. The URL itself in the data remains unchanged (#373).
- Dependency Check - updated libraries `Jackson 2.22.3/3.2.3`, `jsoup 1.23.2`, `logback-core/classic 1.6.5`, `slf4j-api 2.0.19`, `mariadb-java-client 3.5.10`, `postgresql 42.7.14`, `Swagger UI 5.32.15` (with `DOMPurify 3.4.13`), `moment 2.31.0` including static copy, `@tootallnate/once 2.0.1`, `@xmldom/xmldom 0.9.12`, `brace-expansion 1.1.21/2.1.7/5.0.12`, `ip-address 10.7.1`, `http-cache-semantics 4.3.0`, `source-map-js 1.2.2`, `svgo 3.3.5`, `tar 7.5.21` and `undici 6.28.1`. Build requires Node.js 20 or 22 and later (#349).
- Dependency Check - added exceptions for `kotlin-stdlib 2.4.0`, `webjet-ai/webjet-ai-local 2.0.4`, `spring-security-crypto 7.1.1`, `http-cache-semantics 4.2.0`, `fabric 5.2.4/5.5.2` and `jQuery 3.3.1` in the e-shop test template. Exceptions for `ai.djl:api 0.36.0` and `tar 6.2.1` represent approved acceptance of residual risk. Details are in `dependency-check-suppressions-project.xml` (#349).
- Added support for generating `nonce` for the [Content-Security-Policy](sysadmin/pentests/README.md#content-security-policy-csp) header (#58533).
- AI assistants - added protection against `prompt injection` attacks with separation of system instructions from user content and detection of coded inputs (#58549).
- HTML sanitization - `AllowSafeHtmlAttributeConverter` preserves the `role`, `aria-*`, `data-*`, `id`, `title`, `lang`, `dir` (`ltr`, `rtl`, `auto`) and `tabindex` (`-1`, `0`) attributes on all previously allowed HTML elements. This allows the use of accessibility attributes and custom data attributes (#317).
- Fixed rights checking for page preview, HTTP header preview, gallery folder settings and history and scheduling configuration variables.

### Documentation

- Application overview compares WebJET CMS editions and lists Community modules under Apache 2.0 license. Module names and descriptions in administration are loaded from translation keys (#406).
- AI skills - added [WebJET skills overview](developer/guidelines/ai-skills.md#webjet-skills-overview) with purpose and usage examples. The same table is automatically transferred to the README of the `webjetcms/skills` distribution. Export checks the completeness of the list (#376).
- Forms - supplemented guide [Form Encryption](redactor/apps/form/encryption.md) with creation and setting of keys, decryption of records, scope of protection and technical description of algorithms (#376).
- Datatables - added explanation of [notifications about unsaved changes](redactor/datatables/README.md#notifications-about-unsaved-changes) when refreshing or leaving the page and when closing the editor with the Cancel button (#339).
- A new section [Overview of new features] (sales/README.md) has been created, which contains descriptions of new features and **functionalities of WebJET CMS in understandable language**, without unnecessarily technical formulations (#58505).
- Created a [Troubleshooting] section (sysadmin/troubleshooting/README.md) in the operation manual.

### For the programmer

#### Groundbreaking changes

- Clickmap – search for the expression `sk.iway.iwcm.components.stat.StatApp` and the path `/components/stat/heat_map_tracker.jsp` in pages including shared headers and footers. Transfer the original selector `container` to the appropriate template, remove the entire original application embedding and publish the pages. Turn on measurement by selecting **Statistics + clickmap** in the template or template group. [Migration procedure](redactor/apps/stat/heat-map.md#migration-from-older-component)
- Forms - for classic forms and the Form application, the encryption key is easily loaded exclusively from the form's server settings. If it was previously entered only in the HTML field `encryptKey`, transfer it to the **Encryption key** field in the administration. The parameter sent by the visitor no longer affects encryption. More in the [Form encryption] guide (redactor/apps/form/encryption.md#setting-up-the-public-key-for-a-form) (#376).
- Databases - the minimum supported version is MariaDB 10.11 LTS or MySQL 8.4 LTS. Before updating WebJET CMS on an older server, update the database according to the manufacturer's instructions. Details and requirements for the updated JDBC driver are in the [installation guide](install/setup/README.md#basic-requirements-for-server) (#349).
- Statistics - browsers are saved without version numbers after updating, which change very often these days. After deploying this version, it is necessary to start the migration of historical statistics to URL `/admin/v9/settings/stat-browser-migration/`, without completing it, historical data will remain divided by browser version number (#303).
- The dependency on the [Vue.js](https://vuejs.org) library has been removed from the administration. We recommend checking the compatibility of your own applications before updating. The size of JavaScript files has been reduced by approximately 170kB, which also has an impact on the speed of administration initialization. More in the [programmer section](#further-changes).
- AspectJ - support for `load-time weavingu` (`aspectjweaver` and `META-INF/aop-ajc.xml`) has been removed from the distribution; built-in aspects are processed at compile time, more in [programmer section](#other-changes). When used in a MultiWeb installation, you can remove the `-javaagent:/www/tomcat/.../aspectjweaver.jar` setting from `JAVA_OPTS` in the application server (#290).
- Export content for Flash - the historical feature of generating XML files `/flash_xml/{docId}.xml` when publishing a page has been removed. The configuration variable `exportFlash` is no longer supported and defining it in `SpringConfig` will not restore the feature (#293).
- Microsoft SQL Server - support for versions older than 2012 has been discontinued and the `mssqlUseOldTopQuery` configuration variable has been removed. WebJET CMS requires Microsoft SQL Server 2012 or later, the old paging method using `TOP` is no longer supported (#293).
- Easy form and multi-step forms - modified display of `tooltip` from the original `i` element to the standard `button`. This meets the accessibility requirement - the tooltip is available with both the mouse and keyboard (#306).
- Gallery - method `sk.iway.iwcm.gallery.GalleryDB.resizePicture(String realPath, String dir)` returns processing result of type `int` instead of `void`: `0` on success, otherwise error code. After the update, it is necessary to recompile dependent Java code and JSP files, for example by cleaning the working folder of a specific application in Tomcat (#371).
- Multi-step forms - methods `validateStep` and `runStepInterceptor` of the [FormProcessorInterface](custom-apps/apps/multistep-forms/README.md#rozhranie-formprocessorinterface) interface receive a new parameter `FormSettingsEntity formSettings` instead of `formName`. If you use your own Java class for processing forms, you need to modify it and recompile it. Settings no longer need to be loaded by form name, but you will get it directly (#364).
- Multi-step forms - field identifier is now generated from the name with HTML code removed (only text is used). If you have HTM formatting used in the field name for radio groups, then re-save **all its options**. Also update the conditions and references to the changed identifiers (#396).

#### Other changes

- Font Awesome - shared CSS updated from version 4.2.0 to 4.7.0, GridEditor uses the same CSS and WOFF2 font from `/admin/skins/webjet8/assets/global/plugins/font-awesome/css/font-awesome.min.css`. Old links to GridEditor CSS will be redirected to shared CSS for logged in administrators (#405).
- Deleted older unused files/images, check for 404 page calls and if necessary, upload the necessary files from an older version to your project (#405).
- Datatables - settings tables have a common prefix `dt_`: `dt_customfields`, `dt_fields` and `dt_tabs`. The existing table `custom_fields` is automatically renamed during the update, preserving the data; custom SQL queries must be modified to `dt_customfields` (#58830).
- Datatables - Classes for [system settings](developer/datatables/README.md#system-settings) optional fields, fields, and cards have been moved under `sk.iway.iwcm.system.datatable.settings` to subpackages `customfields`, `fields`, and `tabs`. Custom code and templates using these classes require updating imports and full class names (#58830).
- Datatables - added field type [`BUTTON_GROUP`](developer/datatables-editor/standard-fields.md#button_group) for selecting a single option from a group of buttons. It uses administration styles and also supports the **No change** option for three-state settings (#58830).
- SBOM - added [generate a common list of Java and npm dependencies](developer/install/sbom.md) in CycloneDX JSON format with the `ant -f ant/build.xml sbom` command, including transitive dependencies and report validation.
- [Central News Generator](developer/install/social-media-feed.md) will remove unused previews with a 30-day grace period after successful publishing. It will preserve images of current posts as well as backup data for source failure (#358).
- Page Editor - [Styles menu setting](frontend/examples/template-bare/README.md#search-and-style-groups) supports metadata in `editor.scss` / `editor.css` comments for categories and their icons, mutually exclusive groups, allowed elements, and base classes preserved across skins. The new menu is enabled by default; setting `ckeditor_styleComboEnabled=false` restores the original style selection (#OSK764).
- AI agents - ready distribution of WebJET CMS skills via `npx skills`, including common conventions and project guidelines for Codex, GitHub Copilot and Claude Code. [Manual](custom-apps/skills/README.md) describes installation, update and use in older client projects. The instructions in `AGENTS.md` and the thematic references in `.github/agents/` have been verified against the current code; they describe the frameworks used, development and testing procedures, and differences between the CMS core and client projects (#357).
- Dashboard - added widget registry, responsive grid and REST interface for transactional settings storage to `user_settings_admin`. Existing MySQL/MariaDB table is converted to InnoDB during update. Usage is described in [welcome screen documentation](redactor/admin/welcome.md), background and environment labeling of its [configuration](admin/setup/configuration/dashboard.md). Development rules, contract and reasons for decisions are maintained by project skill `wj-dashboard-widget` in `.agents/skills/wj-dashboard-widget/` (#58806).
- Administration - removed dependency on [Vue.js](https://vuejs.org). Tree fields, start page, image area selection and server monitoring use native [web components](developer/frameworks/web-components.md). The global object `window.VueTools` and packages for Vue are no longer part of the administration. Custom extensions must replace them with web components or compile Vue themselves (#58722).
- AI Assistants - Provider-independent client logic for OpenAI, Gemini, and OpenRouter, stream processing, request/response types, and prompt protection have been separated into a separate artifact `com.webjetcms:webjet-ai` and an external [webjet-ai repository](https://github.com/webjetcms/webjet-ai). WebJET CMS passes configuration through a typed adapter and continues to provide auditing, persistence, and UI integration. This is an incompatible change: the original CMS SPI for custom providers and its transport and streaming support classes have been removed. Custom providers must be migrated to the `AiProvider` library interface and the CMS adapter `LibrarySupportLogic` (#58670).
- AI providers - your own implementation can be [added to the project](custom-apps/apps/ai/assistants/README.md) as a Spring bean `AiProvider` ; the CMS will automatically connect it to the built-in providers. The configuration and editor fields are concentrated in a single adapter `LibrarySupportLogic` /`AiAssitantsInterface`. Image generation options are loaded by provider, model and operation from the library `webjet-ai`, so only the supported number, size, quality and aspect ratio are dynamically displayed (#58694).
- Datatables - added a new field type `OPTIONS` for [dynamic list of values](developer/datatables-editor/standard-fields.md#options) in the editor. Each row contains two text fields (key and value), supports adding, removing and reordering using `drag & drop` (#58517).

![](redactor/apps/multistep-form/form-item-editor-advanced.png)

- Data tables - extended functionality of field type [`OPTIONS`](developer/datatables-editor/standard-fields.md#options) by the ability to add an empty value using `allowEmptyOption` (#osk573).
- Data tables - HTML editor [`QUILL`](developer/datatables-editor/standard-fields.md#quill) removes extra blank paragraphs when editing source code (#osk573).
- Data tables - HTML editor [`QUILL`](developer/datatables-editor/standard-fields.md#quill) preserves nested wrapper elements `div`. Empty paragraph cleaning is now only performed at the end of the stored value; empty paragraphs between content are preserved (#osk782).
- Data tables - added a new field type `ENUMERATION` for [connection to enumeration tables](developer/datatables-editor/standard-fields.md#enumeration) in the editor. The field stores the configuration in `enumeration-options|ID_CISELNIKA|MENO_STLPCA_TEXTU|MENO_STLPCA_HODNOTY` format and allows you to set the source of values ​​(#58517).
- Data tables - [folder selection](developer/datatables-editor/field-json.md#options-classname) via the `dt-tree-dir-simple` field with limited rights correctly displays the set root folder and inactive parents of allowed folders and respects the `fbrowserShowOnlyWritableFolders` configuration variable. The added `data-dt-field-writableOnly` attribute allows you to limit the selection only to folders with write rights (#58317-17).

![](redactor/apps/multistep-form/form-item-editor-advanced-enum.png)

- AspectJ - historical aspects `CloudFilter`, `SqlPerformance` and `AspectException` in `.aj` format have been migrated to Java classes with `@Aspect` annotation. Gradle first compiles the source codes via `javac`, which runs the Lombok/MapStruct annotation processors, and the `io.freefair.aspectj.post-compile-weaving` plugin then processes the bytecode using `AspectJ weaving`. Duplicate Ant/AJC compilation and local copies of build libraries have been removed; Ant packaging uses Gradle output and `Delombok` tasks. `CloudFilter` uses `execution pointcut` and the corresponding `advice` is inserted into `GroupsDB` and `DocDB` during compilation, so that filtering is also applied when calling from JSPs compiled without LTW. Regression tests have been added and [deployment documentation](developer/install/deployment.md#java-a-aspectj-compilation) updated (#290).
- Logging - added attribute `sessionId` and user login name `userLogin` (#OSK526) to [Logback MDC](https://logback.qos.ch/manual/mdc.html).
- Updated [Tabler Icons](https://tabler.io/icons) library to version 3.44.0, fixed issue with simultaneous use of `Outline` and `Filled` sets (#58509).
- Web pages - if you need to have an empty first line in the configuration variable `imageMagickCustomParams*` for [custom parameter settings](redactor/apps/gallery/README.md#custom-parameters-imagemagick) `ImageMagick` enter the value `---`.
- Translation keys - adjusted auditing of missing translation keys - excluded auditing if later testing whether the key actually exists (#261).
- Testing - added [automated presentation video recording](developer/testing/video.md) using CodeceptJS and Playwright. Video scripts produce high-quality WebM output with a synthetic cursor, natural movement path, and reproducible click flow. Spoken word can be automatically generated from the script via the ElevenLabs API as an MP3 file with customizable model and voice (#299).
- Configuration - obsolete configuration variables have been removed from classes `Constants` and `ConstantsV9`. If you use them in your project, you can add the necessary definition to your `SpringConfig`:

```java
		setString("smsSendCmd", "", MOD_SMS,
				"Format pre odosielanie SMS, pre Orange:email e2sms@e2sms.orange.sk smtp.iway.sk tomas.kosec@interway.sk, pre T-Mobile:email sms.eurotel.sk obsidian.interway.sk");
		setString("smsSendInternational", "", MOD_SMS, "Format cisla pre SMS, moze mat hodnoty ++42, +42, 42");
		setInt("smsSendMaxlength", 140, MOD_SMS, "maximalna dlzka SMS spravy");
		setString("syncRemoteServer", "", "sync", "Adresa servera, s ktorym sa tento synchronizuje");
		setString("multilang", "", MOD_CONFIG, "overwrite string na ziskanie moznych hodnot MultilangDB");
		setBoolean("editorEnableXHTML", true, MOD_OBSOLETE, "xhtml mode for Struts framework");
		setBoolean("usrLogonRequireSMS", false, "user;security",
				"ak je true, tak prihlasenie na stranke vyzaduje SMS autorizaciu, vyzaduje nastavenie modulu SMS");
		setString("fbrowserFileEditor", "editarea", MOD_OBSOLETE, "typ editora suborov - normal, alebo editarea");
		setString("chartColors", "#5C5CF7,#F75C5C,#5CF75C,#FFC165,#E463E4,#A13600,#55FFFF,#FFAFAF,#B10505,#065BD8",
				"stat;config", "farby ciar a textov pre grafy statistiky (Open Flash Chart)");
		setString("mapGoogleLicense", "", "map", "predvoleny licencny kluc pre google mapy");
		setBoolean("magzillaChangeEmailRecipients", true, MOD_MAGZILLA,
				"flag ci sa v magzille pri commente k bugu zobrazi moznost zmenit komu sa posle email, alebo sa nezobrazi a maily sa poslu podla default nastaveni");
		setString("magzilla_mail_sufix", "interway.sk", MOD_MAGZILLA, "suffix emailu pre komunikaciu s magzillou");
		setString("magzilla_web", "", MOD_MAGZILLA,
				"base URL adresa pre magzilla stranky (napr. http://www.interway.sk/helpdesk)");
		setString("magzilla_attachments_dir", "/files/helpdesk/", MOD_MAGZILLA, "adresar pre prilohy magzilly");
		setString("mgz_mailbox", "INBOX", MOD_MAGZILLA, "udaje pre mail parser helpdesku - priecinok s inboxom");
		setString("mgz_user_name", "", MOD_MAGZILLA, "udaje pre mail parser helpdesku - prihlasovacie meno");
		setString("mgz_host", "", MOD_MAGZILLA, "udaje pre mail parser helpdesku - adresa POP3 servera");
		setInt("mgz_port", -1, MOD_MAGZILLA, "udaje pre mail parser helpdesku - port POP3 servera");
		setBoolean("mgz_use_ssl", false, MOD_MAGZILLA,
				"udaje pre mail parser helpdesku - pouzitie SSL pri pristupe k POP3 serveru");
		setString("mgz_password", "", MOD_MAGZILLA, "udaje pre mail parser helpdesku - heslo");
		setString("mgz_client_type", "pop3", MOD_MAGZILLA, "udaje pre mail parser helpdesku - typ pripojenia");
		setString("mgz_strings",
				"__________ Informacia od ESET NOD32 Antivirus|--\nS pozdravom|<br>--\n<br>|<pre class=\"moz-signature\"|<p class=MsoAutoSig>",
				MOD_MAGZILLA, "zoznam retazcov oddelenych znakom | za ktorymi sa povazuje sprava za ukoncenu");
		setString("mgz_subjects", "Re:|Fwd:|FW:", MOD_MAGZILLA, "prefixy, ktore sa odstranuje z predmetu spravy");
		setString("mgzManagerGroupName", "Prava-manazeri", MOD_MAGZILLA, "Nazov hlavnej skupiny manazerov");
		setString("mgzClientGroupName", "HD Klienti", MOD_MAGZILLA, "Nazov hlavnej skupiny klientov");
		setString("mgzSolverGroupName", "Prava-solveri", MOD_MAGZILLA, "Nazov hlavnej skupiny solverov");
		setString("mgzTesterGroupName", "Prava-testeri", MOD_MAGZILLA, "Nazov hlavnej skupiny testerov");
		setString("mgzManagerBugViews", "managerAllBugs,managerWaitingBugs,allNewBugs,allBugs,notSolvedBugs,solvedBugs",
				MOD_MAGZILLA,
				"predvolene pohlady bugov generovane do selectBoxu v MagZille pri parametri allowBugs=all, generuju sa do selectBoxu podla poradia - pre manazera");
		setString("mgzClientBugViews", "clientAllBugs,clientWaitingBugs,clientSolvedBugs", MOD_MAGZILLA,
				"predvolene pohlady bugov generovane do selectBoxu v MagZille pri parametri allowBugs=all, generuju sa do selectBoxu podla poradia -  pre klienta");
		setString("mgzSolverBugViews", "assignedSolverBugs,allNewBugs,notSolvedBugs,solvedBugs", MOD_MAGZILLA,
				"predvolene pohlady bugov generovane do selectBoxu v MagZille pri parametri allowBugs=all, generuju sa do selectBoxu podla poradia - pre solvera");
		setString("mgzTesterBugViews", "assignedTesterBugs,newTesterBugs,allTesterBugs,notSolvedBugs,solvedBugs",
				MOD_MAGZILLA,
				"predvolene pohlady bugov generovane do selectBoxu v MagZille pri parametri allowBugs=all, generuju sa do selectBoxu podla poradia - pre testera");
		setString("microsite_web", "", MOD_MICROSITE,
				"base URL adresa pre microsite stranky (napr. http://www.interway.sk/microsite)");
		setInt("KurzyDBCacheInMinutes", 60, "kurzy;performance", "default nastavenie poctu minut, pre KurzyDB");
		setBoolean("magmaSaveAttendance", false, "magma",
				"Nastavenim na true sa bude zaznamenavat prihlasenie pouzivatela do prace");
		setString("magma_defaultApproverEmail", "", "magma",
				"email adresa pre schvalovanie dovoleniek ak nie je nikto nastaveny");
		setString("magma_holidaysApproveCC", "", "magma",
				"CC email so spravou o schvaleni dovolenky (napr. email ekonomky)");
		setString("magmaCalendarLoginEnabled", "", "magma",
				"ciarkou oddeleny zoznam IP adries z ktorych sa zaznamena prichod a odchod do prace (aby sa nezaznamenal prichod do prace napr. z domu");
		setString("usersPositionListReport", "", MOD_MAGZILLA,
				"Pre helpdesk definuje zoznam pozicii zamestnanca, pre ktore sa budu generovat reporty. Jednotlive pozicie sa oddeluju znakom |.");
		setString("magma_meetingUserGroup", "", "magma",
				"Názov skupiny z ktorej sa budú zobrazovat pouzivatelia pri vytvarani schodzky");
		setString("magzilla_private_web", "", MOD_MAGZILLA,
				"interna base URL adresa pre magzilla stranky(napr. http://intra.iway.sk/helpdesk)");
		setString("magzillaNotifyOnTicket", "", MOD_MAGZILLA,
				"Zoznam bodkociarkou oddelenych zaznamov v tvare id ticketu:email napr. (5555:helpdesk@iway.sk;). Nasledne ak si pouzivatel prida ticket 5555 do kalendara, odosle sa mail na helpdesk@iway.sk");
		setBoolean("webdavActive", false, "webdav", "Určuje či je prístup cez WebDav aktívny");
		setString("webdavUrlPrefix", "webdav", "webdav", "Určuje prefix cez ktorý je WebDav pristupny napr 'webdav' ");
		setString("webdavSharedDirectories", "/css/;/jscripts/;/files/;/images/", "webdav",
				"Urcuje, ktore adresare su pristupne cez WebDav. Priklad : /images/;/files/;");
		setString("mgzAutoreplyWords", "Out Of Office|Automatická odpoveď|AutoReply", MOD_MAGZILLA,
				"Slovička, ktorými sa definujú autoreply maily v predmete správy. Takéto správy sa odstraňujú. Pokiaľ je hodnota prázdna, tak sa funkcia odstraňovania takýchto e-mailov vypne.");
		setString("magzillaAutomaticChangeStatus", "RIESI SA,In progress", MOD_MAGZILLA,
				"Automatická zmena statusu ticketu pri vytvorení nového záznamu do kalendára z prostredia helpdesk v intranete");
		setBoolean("dragDropUploadEnabled", true, MOD_OBSOLETE,
				"Povolenia Drag & Drop nahrávania súborov z desktopu do WebJETu vo FireFoxe");
		setBoolean("googleDocsEnabled", false, "Googel Docs",
				"Ak je nastavene na true, spristupni sa upload a otvorenie prilohy v ticketoch cez Google Docs.");
		setString("googleDocsConsumerKey", "", "Googel Docs",
				"Kluc pre domenu, cez ktoru sa bude ku Google Docs pristupovat. Ak je prazdne, Google Docs v tiketoch nie je pristupny.");
		setString("googleDocsConsumerSecret", "", "Googel Docs",
				"Secret pre domenu, cez ktoru sa bude ku Google Docs pristupovat. Ak je prazdne, Google Docs v tiketoch nie je pristupny.");
		setString("mgzBugErrorStrings", "bug,chyba", MOD_MAGZILLA, " Vyhladavane texty pri nefakturovanom case");
		setBoolean("zmluvyApprovEditChanges", false, "zmluvy",
				"Pokial je nastavena hodnota na true, tak editovanu zmluvu bude treba opatovne schvalit na publikaciu. E-mail o zmene sa posle schvalovatelom ci je hodnota true alebo false.");
		setBoolean("portalStartup", false, "portal", "Spustanie portalu pri starte WJ");
		setString("AngularCDNVersion", "2.0.0-beta.0");
		setBoolean("sassCompilerEnabled", false, MOD_CONFIG,
				"nastavenim na true, sa zapne kompilacia sass a scss suborov");
		setString("AngularCDNVersion", "", "angular", "Verzia angular.io ktora sa ma vlozit do stranky");
		setString("emailAttachmentsPublisher.pop3.host", "", "emailAttachmentsPublisher", "adresa na pop3");
		setString("emailAttachmentsPublisher.pop3.user", "", "emailAttachmentsPublisher", "pouzivatel na pop3");
		setString("emailAttachmentsPublisher.pop3.password", "", "emailAttachmentsPublisher", "heslo na pop3");
		setBoolean("zmluvyEnableVo", false, "zmluvy",
				"Ak je nastavena na true, tak sa budu zobrazovat aj skupiny pre verejne obstaravanie.");
```

- Data tables - modified validation of required fields of type [`DATE` and `DATETIME`](developer/datatables-editor/standard-fields.md#date). This allows you to delete the set date or number value in the editor - originally, when the value was empty, the value in the saved entity was preserved (#58770).
- Data tables - field validation error [`QUILL`](developer/datatables-editor/standard-fields.md#quill) highlights both the toolbar and editor border (#58770).
- Data tables - a clearer error message will be displayed for a duplicate value, an attempt to delete or change a record referenced by other records, or an empty value for the `NOT NULL` column (#58770).

![meme](_media/meme/2026-40.jpg ":no-zoom")

## 2026.18

> WebJET CMS 2026.18 brings **folder change approval** with support for multi-level approval and **accessibility testing** integrated directly into automated tests.
>
> In the page editor, you can now **maximize dialogs** when setting up applications, inserting images, or links. Application settings also gain new options for accessibility attributes (aria) and **custom CSS styles** for display.
>
> In the area of ​​security, **support for login via OAuth2/Keycloak/Google/Facebook** and **Access Keys** (PassKey/WebAuthn) have been added, along with improvements for more stable operation in a cluster environment.

!>**Warning:** Version intended for `jakarta namespace`, requires Tomcat 11 application server, uses Spring version 7. Before upgrading [check requirements](install/versions.md#changes-when-upgrading-to-jakarta-version).

### Groundbreaking changes

- Tomcat 11 application server is required, version 10 is no longer supported (#58385).
- Removed legacy applications `/components/adresar/editor_component.jsp` and `/components/sharing_icons/editor_component.jsp` which were no longer used. If you want to continue using them, please download them from [GitHub](https://github.com/webjetcms/webjetcms/tree/hotfix/2026.0-main/src/main/webapp/components) (#57409).

### Websites

- Approval - added [approving folder changes](redactor/webpages/approve/README.md) including approving folder creation, editing and deletion. The approver will receive an email with an overview of the changes and the option to approve or reject the change. Multi-level approval is also supported (#58405).

![](redactor/webpages/approve/approve-group-page.png)

- Folder approval - in the `Na schválenie` tab, sub-tabs `Dokumenty` and `Priečinky` were added for separate display of pages and folders awaiting approval (#58405).
- Folder approval - added display of a column with approval/rejection date and approver name in folder change history (#58405).
- Applications - added option to set [application display styles](redactor/webpages/working-in-editor/README.md#karta-zobrazenie). You can set, for example, the application's indentation on the page, width or different display styles, as well as information for the reader for visually impaired visitors (#osk418).

![](custom-apps/appstore/common-settings-tab.png)

- Page editor - a tab with advanced settings such as ID, title, description for readers (aria-label), and the like has been added to the [Link and Button] dialog box (redactor/webpages/working-in-editor/README.md#buttons) (#osk115).
- Ninja - added field `canonical` as [optional Q field](frontend/ninja-starter-kit/ninja-jv/page/README.md#page-information) to set the canonical URL of the page. If the field is empty, the page URL will be used. You will get the value in the template as `${ninja.page.canonical}`. Adds the parameter `page` to the URL, if it exists, to display the correct page in the news list (#OSK149, #54273-88).
- Page Builder - fixed moving the window for inserting blocks, fixed overlapping of editor mode selection, incorporated UX comments (#58353).
- Unified use of the `ImageMagick` tool for changing image sizes between the gallery and `/thumb servlet` (#osk396).
- Added support for inserting images in `webp` format, including resizing using the native library `libwebp` via `ImageIO` (#osk396).
- Added configuration variables `imageMagickCustomParams*` for [setting custom parameters](redactor/apps/gallery/README.md#custom-parameters-imagemagick) `ImageMagick` operations by operation type and image format (#osk396).
- Applications - added option to **maximize and minimize** window for **inserting applications, images, links** etc. into the page (#57409).
- Added support for automatically restoring all linked (mirrored) pages and folders from the trash when one of them has been restored (#osk423).
- Folder - added the ability to set the HTML code of a new page from the local System/Templates folder, originally the list of pages was read according to the configuration variable `tempGroupId` (#57409).
- Modified [optional fields] nomenclature (frontend/ninja-starter-kit/ninja-jv/page/README.md) for SEO values ​​(#228).
- Added an icon to move the [cursor to a hard-to-reach place](redactor/webpages/working-in-editor/README.md#inserting-text-in-hard-to-reach-places), such as behind the last SVG icon in a line and the like (#osk105).

![](redactor/webpages/working-in-editor/wjmagicline-append.png)

### Applications

Redesigned application properties settings in the editor from the old code in `JSP` to `Spring` applications. Applications automatically also get the ability to set [display on devices](custom-apps/appstore/README.md#conditional-display-applications). The design is consistent with the rest of the WebJET CMS and data tables (#57409).

- [Inquiry made easy](redactor/apps/inquiry/inquiry-simple.md)

![](redactor/apps/inquiry/inquiry-simple-tab-basic.png)

- [Map](redactor/apps/map/README.md)

![](redactor/apps/map/map-editor.png)

- [Testimonials](redactor/apps/app-testimonials/README.md)

![](redactor/apps/app-testimonials/editor-style.png)

- [Pre-made blocks (HTMLBox)](redactor/apps/htmlbox/README.md)

![](redactor/apps/htmlbox/editor-block.png)

- Video - added option to set [CSS classes for video aspect ratio](redactor/apps/video/README.md#configuration), options displayed in the application are set via configuration variables `videoClasses`, `videoWrapperClass` and `videoItemClass` (#osk496).

### Forms

- Added [Statistics] tab (redactor/apps/multistep-form/stat.md) to display form responses in the form of graphs (#58333).

![](redactor/apps/multistep-form/stat-section.png)

- Added **Completion Duration** column for multi-step forms, which shows how long it took the user to complete the form (time from viewing to submission) (#58333).
- Multi-step forms - added support for conditional display/validation of form items based on created conditions. More in the [Conditional display/validation of items] section (redactor/apps/multistep-form/README.md#conditional-displayvalidation-of-items) (#58477).

### Gallery

- Added the ability to move gallery folders directly in the editor by changing the parent folder. For details, see [structure management](redactor/apps/gallery/structure.md) (#58433).
- Improved handling of moving gallery folders to prevent invalid links. For more information, see [moving a Gallery folder](redactor/apps/gallery/structure.md#moving-gallery-folder) (#58433).
- Added support for filtering gallery folders by current and original/filename of the gallery folder in the tree structure (#58445).
- Added support for [displaying the original/file name of the folder](redactor/apps/gallery/structure.md#setting-up-the-tree-structure-display) of galleries in the tree structure. The folder name on disk may be different from the nice name specified in the gallery properties (#58445).

![](redactor/apps/gallery/jstree-settings.png)

### Document manager

- Added display of **Global Id** value for documents (#58357).
- Added the ability to select documents to display in the application using their `globalId` value in the nested table, more in the [Tab - Selected documents] section (redactor/files/file-archive/file-archive-app.md#tab---selected-documents) (#58357).

### Accessibility

- Added [automated accessibility testing](developer/testing/a11y.md) using the `axe-core` library in CodeceptJS. Scripts for selected parts of the administration check WCAG 2.0, 2.1 and 2.2 rules according to the set tags (#58389).
- Improved accessibility / fixed WCAG errors on the pages:
  - Login to administration (#58389-2).
  - Introduction / item menu / header (#58389-3).
  - Improved color contrast in error messages and notifications (#58389-4).
  - Data tables, editor (#58389-4).
- Extended a11y tests with new scenarios for file manager, monitoring, statistics, file uploads, user management and website management in the administration. The `a11y.check()` method supports the `context` parameter to limit the control to a specific part of the page, including nested `iframe` elements (#58389-5).

### Other minor changes

- Gallery - added support for transparency in `png/webp/gif` images when resizing them, if [ImageMagick](redactor/apps/gallery/README.md#possible-configuration-variables) (#osk396).
- GitHub pipeline - after `merge pull request`, a social media post is automatically generated using LLM (GitHub Copilot / Google Gemini) and added as a comment to the given `pull request` along with any screenshots from the documentation (#177).
- Scripts - added option to set whether a script should be inserted in the page editor in PageBuilder mode (#58349).
- Scripts - added attribute [Insert Order](redactor/apps/insert-script/README.md) to set the order of inserting scripts within the same position. The default value for existing scripts is 10, for a new script it is automatically set to the highest value + 10 (#osk387).
- Page editor - fixed specifying the folder for uploading images/files for a new/not yet saved web page with a duplicate name: the folder now corresponds to the actual URL address of the page including the extension `-2`, `-3` etc (#58361).
- Structure mirroring - added option to generate [links to language mutations](redactor/apps/docmirroring/README.md#hreflang-attribute-setting) in the page header using the `hreflang.jsp` application, links contain the `hreflang` attribute for better SEO optimization of language versions (#58357).
- Tree structure - added automatic scrolling to the currently selected element in the tree structure (#58433).
- Applications - added the ability to hide fields/tabs in the application editor using the `appHideFields` configuration variable. For more information, see [Hiding fields/tabs](custom-apps/appstore/README.md#hiding-fields-tabs) (#58433).
- `imageradio` - ​​added option to set field type `imageradio` as `disabled` (#58333).
- The design of all charts throughout the project has been redesigned from dark to light mode for better design consistency (#58333).

![](developer/frameworks/charts/frontend/line-chart.png)

- Application `Tooltip` renamed to Help (#205).
- Traffic statistics - modified filtering by folder. The user can select any folder even from other domains if they do not have limited folder rights or if they have the right **Show statistics for all folders** (#58453).
- Users - modified the ability to see all folders in the **Directory and Page Rights** setting if the administrator has the **Manage Administrators** right. Folders are displayed even if the administrator himself has limited folder rights (#58453).

### Bug fixes

- `imageradio` - ​​fixed display of field type `imageradio` in datasheet editor (#58333).
- Websites - fixed restoring a page that was created via mirroring and did not have a historical record that could be used for restoration (#208).
- Web pages - when restoring a page from the trash, the historical version is used to preserve its original state before deletion (#208).
- Button - fixed the ability to set button properties which is disabled (attribute `disabled=disabled`) (#209).
- Photo gallery - fixed folder search (#58433).
- Files - added preservation of `.min.js` and `.min.css` in the file name when uploading to `/files,/images` folders (#213).

### Performance

- Modified `PkeyGenerator` for cluster mode `auto`. Method `allocate` wrapped in transaction (`setAutoCommit(false)`) with retry at `deadlock`. Improved block acquisition also in cluster mode `auto`, reducing the number of database accesses and the risk of `deadlock`. Incrementing and reading the value of `pkey_generator` is done in a single atomic SQL query, which prevents the allocation of the same block to multiple cluster nodes. Database-specific SQL statements are used (#213):

| Database | SQL command | Minimum version |
| --- | --- | --- |
| MySQL | `LAST_INSERT_ID(expr)` | 3.23+ |
| MariaDB | `LAST_INSERT_ID(expr)` | 5.1+ (all GAs) |
| Microsoft SQL Server | `UPDATE ... OUTPUT inserted` | 2005+ |
| PostgreSQL | `UPDATE ... RETURNING` | 8.2+ |
| Oracle | `RETURNING value INTO` | 10g+ |

- `SeoManager` and `ClusterRefresher` tolerate database `deadlock` during `UPDATE/DELETE` operations without error log (#213).
- Cluster mode `auto` - ​​added configuration variable `clusterAutoRandomDelay` for [random start delay](install/config/README.md#auto-mode) of some tasks to reduce the risk of concurrent database conflicts between cluster nodes (#213).

### Safety

- Added file `.github/SECURITY.md` with [responsible vulnerability disclosure](sysadmin/responsible-disclosure/README.md) (#187).
- Updated libraries `AspectJ, Eclipselink, slf4j, GoPay` (#57793).
- Version `SpringSecurity` upgraded to version 7 (#56665).
- Added the option to log in via [OAuth2/Keycloak/Google/Facebook...](install/oauth2/oauth2.md) (#56665).

<div class="video-container">
    <iframe width="560" height="315" src="https://www.youtube.com/embed/q8xs3qDq-G4" title="YouTube video player" frameborder="0" allow="accelerometer; autoplay; clipboard-write; encrypted-media; gyroscope; picture-in-picture" allowfullscreen></iframe>
</div>

- Removed unused libraries `lodash,pdfmake`, updated list `dependency-check-suppressions`, fixed initial installation (#204).
- Fixed invalid password handling during API/BASIC authentication after transitioning to `Spring Security 7` so that the `password encoder` error does not turn into an internal exception and the request is correctly rejected (#58369).
- Added support for logging into the administration via [Access keys](redactor/admin/logon.md#use-access-key) `PassKey/WebAuthn` (#58369).

![](redactor/admin/passkey-logon.png)

- Users - if you enter the character `*` in the password field when creating or editing a new user, a new secure password will be generated and displayed in a notification (#58369).
- [Permission Groups](admin/users/perm-groups.md) - added the option to set the flag **Access to all web directory** and **Access to all file system folders**, which will overwrite the accumulated rights from other groups upon login and provide the user with unlimited access to web pages or files (#osk422).
- Updated library `Datatables.net/Editor` from version `2.2.2/2.3.2` to `2.3.7/2.5.2` (#206).

### Documentation

- Modified automatic translator to use Google Translator API v3 (#58301).
- English version of documentation re-translated (#58301).

### For the programmer

- AI - new `AI skill` to fix A11Y/WCAG errors, just use the `/wj-accessibility` tool.
- Updated dependencies to minimum requirements for Tomcat 11 (Tomcat 10 is no longer supported). `Stripes` validations - modified execution of EL expressions from removed `jakarta.servlet.jsp.el` to `jakarta.el` for compatibility with `jakarta.servlet.jsp-api:4.0.0` (#58385).
- Updated the way API documentation is displayed to the [OpenAPI 3.0](https://www.openapis.org/) standard. The documentation is available at `/admin/swagger-ui/index.html` for users with administrator editing rights (#57793).
- Administration - changed `build` administration files from `webpack` to `rspack`, which is significantly faster (#206).
- Administration - unified generation of `PUG` templates for `watch` and `prod`, removed unused `npm` build dependencies and historical `webpack` scripts (#206).
- Administration - added automatic refresh of the open page at `npm run watch` after changing `JS/CSS/PUG` files (#206).
- Administration - added script `npm run analyze` with HTML report of the size of used libraries (#206).
- Datatables - added a new event type `DatatableColumnsEvent`, which can be listened to and dynamically modified before table initialization. Learn more in the [DatatableColumnsEvent event](developer/backend/events-datatable.md#datatableColumnsEvent event) (#58433).
- Added `Jackson v3` library, some JSON objects may not serialize correctly unless they have the correct `Java Bean` name (e.g. `setcookieId` without the capital `C`, or `set__rowNum__`). The best solution is to set the variable name correctly, or use the `@JsonProperty("__rowNum__")` type annotation on `getter/setter` too (#58369).
- Gallery - modified ImageMagick library call, changed API for its call to `ImageTools.executeImageMagick(...)` (#osk396).
- Charts - the tool/library [chart-tool.js](../../src/main/webapp/admin/v9/src/js/libs/chart/chart-tools.js) for working with `amcharts` charts has been updated, new functionalities, new charts and improved logic (#58333).
- Charts - added new class/library [stats-by-charts.js](../../src/main/webapp/apps/_common/charts/stats-by-charts.js) for quickly creating entire sections of statistics using [chart-tool.js](../../src/main/webapp/admin/v9/src/js/libs/chart/chart-tools.js) for creating charts (#58333).
- Header tabs - added sub-tab support via `WJ.headerSubTabs()` function for nested tabs in the Disapproved list in websites (#58405).
- Removed `@Temporal` annotation on date columns in database entities, recommended solution is to use `java.time.*` types for new entities. Eclipselink/JPA seems to correctly detect `Date` type as date and time and the annotation is not needed. We recommend checking the behavior of date fields after the update (#57793).
- The `PageListHolder/MutableSortDefinition` class is `Deprecated` in Spring 7, as a direct replacement you can use our `PagedListHolder/SortDefinition` implementation from package `sk.iway.iwcm.system.datatable` (#57793).
- Websites - restore from trash - added [event publishing](developer/backend/events.md) `ON_RECOVER` and `AFTER_RECOVER` for restoring pages and folders from trash (#161).
- Websites - added the ability to edit the tabs in the [Style when using PageBuilder](frontend/page-builder/blocks.md#support-javascript-code) window by calling the `window.pbBuildTabMenu` function. This allows you to display only relevant tabs and block settings for the customer (#58345).
- Websites - added option to call [custom function for cleaning HTML code](frontend/page-builder/blocks.md#supporting-javascript-code) after inserting from `Microsoft Office` or when retrieving HTML code (#OSK49).
- `WebjetEvent` – added the ability to set a user of type `Identity` directly into the event. Suitable for processing events where a user is needed, but `context` or `request` is not available (#OSK423).
- `WJ.openIframeModal` - ​​added the ability to move the dialog box by grabbing the header (drag & drop), maximize/minimize the window and define custom buttons in the footer via the `buttons` parameter (#58405).

![meme](_media/meme/2026-18.jpg ":no-zoom")

## 2026.0.x

> A patch version of the original version 2026.0.

- Security - when two-step verification is enabled, WebJET will only complete the login to the administration after the code is verified. This also applies after a forced password change.
- Security - when enabling [two-factor authentication](redactor/admin/logon.md#setting-two-factor-authentication) WebJET by default requires the current password and the code from the new application. Setting [`2factorAuthAllowEnrollmentWithoutPassword=true`](sysadmin/pentests/README.md#password-rules) disables the password requirement for all administrators. Replacing the device requires codes from both the original and new application. Disabling requires the code from the current application (#480).
- Administration - with `2factorAuthEnabled=false`, the link to set up two-step verification is not displayed even in the original WebJET 8 interface (#480).
- Security - when [password recovery](redactor/admin/password-recovery/README.md#ak-e-mail-neprijěl) in the administration and in the customer zone, WebJET checks the domain in the link. **Without a trusted domain, it will not create a token or send an email.** Before updating, check the [domain settings](sysadmin/pentests/README.md#pravila-pesiel). You can enable other domains in the configuration variable `passwordResetAllowedHosts`. If the website is only accessible via HTTP, in `httpServerName` also specify the protocol `http://` (#480).
- User registration - if registration requires email address confirmation, WebJET will check the [domain of the verification link](sysadmin/pentests/README.md#password-rules) before creating the account. Without a trusted domain, registration will be stopped. This also applies to custom email templates.
- Security - [Explorer](redactor/files/fbrowser/README.md) checks the `Referer` header even when downloading files. WebJET also blocks internal redirects to JSP files in folders `/files`, `/images` and `/shared` (#479).
- Web pages - WebJET no longer automatically searches for the file with the same name `.php` or `.asp` when requesting addresses with the extension `.jsp`. If your project used this replacement, set [redirect to new address](redactor/webpages/redirects/README.md#presrerovania-ciest) for the original addresses. Virtual addresses of web pages with these extensions remain functional (#479).
- Security - stricter domain checking in the `Referer` header to protect against CSRF. In the `xsrfReferers` configuration, the original `%pixlr.com` rule now only applies to `pixlr.com` and its subdomains. The `%.google.%` rule only allows subdomains `google.com`, `google.sk`, `google.cz`, `google.at`, `google.hu`, `google.pl`, `google.de` and `google.com.ua`. The value stored in the database does not change. Add additional domains as needed, e.g. `%.google.fr` (#478).
- Users - to import users from Excel, the administrator must have at least one of the rights `users.edit_public_users` or `users.edit_admins`. Creating an administrator, updating their data, and changing group membership require the right `users.edit_admins` (#478).
- [Bulk email](redactor/apps/dmail/form/README.md) - fixed permission check when subscribing to the newsletter. Subscribing to the newsletter no longer activates an existing deactivated user account. Confirmation links created before the update are no longer valid. Incomplete registrations may require administrator intervention. For custom unsubscribe implementations, we recommend using the registration of unsubscribed email addresses via `EmailDB.addUnsubscribedEmail()` (#477).
- [Bulk Email](redactor/apps/dmail/campaings/how-sender-works.md) - **After the update, WebJET does not download images via HTTP or HTTPS by default.** Images with absolute URLs and previews from `/thumb/` will remain in the email as external links. If you want to continue attaching them directly to the email body, enter the exact names of allowed domains separated by a comma in the default empty configuration variable `dmailAllowedImageDownloadDomains`, e.g. `www.example.sk,cdn.example.sk`. For previews from `/thumb/`, allow the site domain. Domains listed in `dmailWhitelistImageDomains` remain excluded from downloading (#471).
- Administration - when repeatedly displaying previews of pages with forms, an invalid CSRF token error could appear in the open tab. After the first successful authentication during an AJAX request, the token is stored separately from new form tokens. The limit `csrfMaxTokensInSession` applies to each list separately (#450).
- Search - fixed form target and Lucene pagination when session ID is missing. Without a term or language, completion returns an empty list of suggestions (#427).
- Search - scheduled tasks are only run after WebJET initialization is complete. If executing applications during indexing is enabled (`fulltextExecuteApps`) and Stripes is not available, the existing Lucene index of pages will be preserved when reindexing is attempted.
- `/thumb` - ​​fixed generation of previews at `ip=1/2` when only width or height is specified in the URL. The limit `imageMaxThumbsWidth` or `imageMaxThumbsHeight` for the second dimension is checked only after it is calculated from the aspect ratio, before generating the image. The format of cache keys and allowed dimensions records is unchanged (#408).
- Search - the deleted web page is removed by ID from all existing local language Lucene indexes even without data in the database or cache. With continuous indexing enabled, retained notifications of changes to specific pages are processed even after a cluster node restart. In case of a deletion error, the cluster notification is not confirmed and processing is repeated (#403).
- Search - preparing an application preview for the index as part of cluster synchronization will prepare a replacement `request` object for a better way to display applications for the search index (#404).
- Search - when removing HTML tags, the content is no longer truncated after 100,000 characters. The maximum length of processed HTML is determined by the configuration variable `fulltextMaxHtmlLength` (2,000,000 characters by default). When the limit is exceeded, only the beginning of the content is processed and a warning is written to the log. Optimized processing of long HTML tag attributes (#404).
- Database - fixed generation of SQL conditions `IN` and `NOT IN` with a large number of values ​​by dividing the lists into smaller parts. Fixed errors when exceeding the limit of 1000 values ​​in the Oracle database, for example when loading the page history or working with an extensive folder tree. The maximum number of values ​​in one part is determined by the configuration variable `dbInClauseMaxItems` (default 1000, in Oracle no more than 1000).
- Database - unified date types in SQL scripts for new installations: PostgreSQL uses `TIMESTAMP WITHOUT TIME ZONE`, fixed incorrect use of `TIMESTAMP` in MariaDB and Microsoft SQL. Existing databases are not automatically converted (#399).
- Web pages - fixed limiting search and replace in folder names to the selected folder tree and setting the parent when fixing erroneously deleted folders during moving a page to the trash (#390).
- Event Calendar - fixed filtering by multiple perex groups when setting `perexGroupUseJoin=true` without duplicate events. Fixed limit on number of results also for Oracle and Microsoft SQL (#390).
- Websites - fixed looping of folder initialization and scheduled publishing check on slow database connection (#337).
- Cluster - optimized writing of changes in the cluster when starting a new node (#337).
- Redis - improved transfer of information about the uploaded file in the session (#342).
- Applications - fixed respecting the `domainName` setting in the `modinfo.properties` file when displaying the left menu and verifying access to the module, including the REST API. In the rights settings, modules are filtered by domain only when separating users by domain (MultiWeb or `usersSplitByDomain=true`), for shared users, module rights from all domains are displayed.
- Security - tighter control of internal redirects when logging in, viewing a page, submitting a [form](redactor/apps/form/README.md#possible-configuration-variables) and processing [proxy](redactor/apps/proxy/README.md#security). **When updating customer applications**, check the allowed paths in `formMailAllowedForwardPaths` and `proxyAllowedForwardPaths`. The `doShowdocAction` parameter allows only `/usrlogon.do` by default. Add other used actions to `doShowdocActionAllowedPaths` as exact paths `.do` separated by a comma without parameters (#475).
- Security - fixed bug in the [Page Attributes] application (redactor/webpages/doc-attributes/README.md) (#476).
- Security - fixed bug when processing ZIP archives (#472,#473).
- Security - import of configuration and archive files verifies the authority of the respective module and saves temporary files under names assigned by the server. Preview and confirmation of configuration import use only the file uploaded in the current session. File cleaning rejects paths outside the WebJET directory. The Statistics option has been moved to `/admin/update/cleanup.jsp` with authority `modUpdate`.
- Security - when uploading files in bulk, the control of permissions and allowed file types has been tightened. If the configured metadata removal fails, WebJET will not save the file and continue uploading other files. At the same time, the deletion of temporary files has been fixed and obsolete Flash technology support has been removed (#469).
- Security - updated library `FreeMarker` from version `2.3.34` to `2.3.35`.
- Security - updated library `Hibernate Validator` from version `6.2.5.Final` to `6.2.6.Final` with fix `CVE-2026-93879`. Maintained compatibility with `javax.validation`.
- Security - updated administration build dependencies `PostCSS` from version `8.5.12` to `8.5.23` and `source-map-js` from version `1.2.1` to `1.2.2` with fixes `GHSA-r28c-9q8g-f849`, `GHSA-fxqj-rqcc-2cmp` and `CVE-2026-93749`.
- Security - added Dependency Check exceptions for specific HIGH findings in unused functions `Moment, Vue SSR, DOMPurify, Neko, Spring` and for incorrect assignment of XML error to used version `jsoup`. Exceptions are limited to reviewed library versions or Swagger UI hashes; they need to be re-evaluated when enabling affected functions or custom configuration extensions. This is not a fix for these libraries.
- Security - updated libraries `Jackson Databind, Core, JAX-RS, JAXB` module from version `2.22.1` to `2.22.4` with fix for [CVE-2026-110879](https://github.com/FasterXML/jackson-databind/security/advisories/GHSA-m8xf-2cr7-77ph). `Jackson Annotations` remains in version `2.22`.
- Security - added exception for [CVE-2026-116804](https://github.com/cure53/DOMPurify/security/advisories/GHSA-cg2g-xh64-v4q7) in a specific Swagger UI file. The DOMPurify configuration used does not enable the modes needed to exploit this flaw.
- Updated library `swagger-ui` to version 5.34.0.
- Security - fixed application protection against [CVE-2025-22228](https://spring.io/security/cve-2025-22228/). Bcrypt passwords longer than 72 bytes in UTF-8 do not work during login and are reported as incorrect password. With diacritics and other multi-byte characters, it can be less than 72 characters. This applies to existing and new passwords, their storage is not changed and conversion is not performed. The user must use forgotten password recovery or reset by the administrator.
- Security - updated administration libraries `Lodash` from version `4.17.21` to `4.18.1` and `PostCSS` from version `8.5.2` to `8.5.12`. As part of the PostCSS update, its dependency `Nano ID` was also updated from version `3.3.8` to `3.3.20`.
- Security - disabled compilation of SpringEL expressions in Thymeleaf templates and by default in Spring as protection against [CVE-2026-59283](https://spring.io/security/cve-2026-59283/). Standard template syntax and allowed method calls remain supported, no template modification is required. Templates with a large number of repeatedly evaluated expressions may take longer to render.
- Security - disabled saving protected files from `/files/protected/` to browser cache and proxy servers by setting HTTP headers before sending the file. Fixed setting response length when sending the entire file and its scope so that Spring Security writes security headers in time.
- Security - added reasoned exceptions in `dependency-check-suppressions.xml` for vulnerabilities in unused Spring parts and for the vulnerability addressed by the SpringEL setting above. The exception for [CVE-2026-22732](https://spring.io/security/cve-2026-22732/) takes into account the above protected file protection and file submission fix; it represents application precautions and accepted residual risk, not a library fix or confirmation of the safety of all response submission methods. The default deferred writing of Spring Security headers is retained. Versions `Spring Framework 5.3.39` and `Spring Security 5.8.16` are retained.
- AI assistants - when updating, OpenAI models will be replaced with newer ones: `gpt-image-2` by the `gpt-image-2.6-sunburst` model for image generation and editing, `gpt-5`, `gpt-5-pro`, `o3` and `o3-pro` by the `gpt-5.6-sol` model, `gpt-5-mini` by the `gpt-5.6-terra` model and `gpt-5-nano` by the `gpt-5.6-luna` model. OpenAI will shut down the original text models on December 11, 2026 and the image model on February 10, 2027. Assistants with the original Pro models will switch to the standard Sol mode.
- Data tables - fixed condition generation when filtering fields that reference another entity. Text search is skipped for these fields to avoid invalid SQL conditions (#397).
- Templates - [Ninja object](frontend/ninja-starter-kit/ninja-jv/temp-group/README.md) `${ninja.temp.group.textPrefix}` returns the prefix of the template group text keys. Previously, the getter called itself and using it in a template ended with error `StackOverflowError` (#409).
- File archive - administration now offers the correct setting name `fileArchivCacheTime`, which determines how long the archive keeps the file version history in the cache, for example. The application loads the main file list directly from the database. The default time is still 120 minutes. The custom value under the correct name worked before the fix, and the setting for a specific method takes precedence. If you entered a value under the original name `fileArchivatorCacheTime`, enter it under the name `fileArchivCacheTime` (#411).
- Files - fixed the name of the configuration variable `elfinderMetadataAutopopup`, which automatically displays the metadata dialog after uploading a file. The variable was declared with a typo as `elfinerMetadataAutopopup`, which was not read anywhere, so changing it in the administration had no effect. The default value `false` remains. If you set a variable with a typo, set it to `elfinderMetadataAutopopup` instead (#410).
- Fixed looping in HTTP redirects during file downloads, user settings loading, primary key generator initialization, and database file cache refresh. Added retry exit conditions. If the primary key generator remains unavailable after one attempt to create a record and refresh the cache, the `PkeyGenerator.getNextValue(String)` and `getNextValueAsLong(String)` methods throw `IllegalStateException`. The caller must abort the operation requiring the identifier and pass the error to its exception handler (#412).
- Menu - fixed generation of `class` attribute on `<li>` item when using Menu Info setting (`menuInfoDirName`). Class `menu-info-li` is added to other CSS classes of the item.
- Document Manager - when editing metadata and when uploading a new file, the folder name, including prefixes, is preserved, for example `-pre-`.
- Codebooks - after adding, editing, importing, or deleting an item or codebook type in the administration, the item cache is cleared (#447).
- Database - methods `DomainRedirectDB.getRedirectBySourceDomain`, `getRedirectByDestDomain` and `GdprRegExpDB.getAllRegexpString` read data without opening their own transaction, this avoids error `Transaction is currently active` (#447).
- Configuration - fixed automatic execution of scheduled changes by fixing task settings `ConfPreparedPublisher` (#446).
- Security - tightened permission checks when saving images to the gallery, managing calendar events, and synchronizing websites. When dividing users by domain, only accounts from the current domain are available. If a group requires administrator approval, the account can no longer be activated using a link from an email alone.
- User registration – If the User groups field (`groupIds`) in the registration form is empty, WebJET will no longer automatically add the user to the group with ID 1. If only this group required registration approval or email address verification, WebJET can skip this step. You can maintain the automatic assignment by selecting the group with ID 1 in the form settings (`groupIds=1`).
- Users - if password saving fails, the `UsersDB.saveUser()` method now returns `false` and does not call the method set in the `userAfterSaveMethod` configuration variable. For custom integrations, please note that other profile changes may already be saved in the database (#468).

## 2026.0.40

> A patch version of the original version 2026.0.

- Proxy - fixed use of the configured HTTP/HTTPS proxy including exceptions and authentication when translating via DeepL, calling the AI ​​assistant, downloading via `Tools.downloadUrl`, in the proxy module and when generating an offline version (#331).
- Web pages - fixed saving a web page with a space at the end of the URL (whitespace removal will be performed) (#OSK650).
- Web pages - fixed looping of unpublished page if URL does not end with `/` - ​​configuration variable `virtualPathLastSlash=false` (#OSK684).
- Document Manager - added clearing of cache after publishing a new version of a file (#TB2754).
- Multiweb - fixed the ability to delete or edit a domain redirect that contains the `http/s` prefix (#58317-15).
- Gallery - in the application editor, only JSP files from the `/components/{INSTALL_NAME}/gallery` and `/components/gallery` folders are displayed among the visual styles, without duplicate items (#58317-16).
- Inserting HTML code - in the application preview in the website editor, for content consisting only of `script` elements, the source code is displayed instead of empty content (#OSK625).
- Video - fixed handling of YouTube links with additional URL parameters including video start time (`t` or `start`). Parameters are now correctly linked to player settings without duplicate `?` character (#OSK714).
- Easy form - fixed processing of form name if name contains hard space replaced by `editorSingleCharNbsp` (#TB2763).
- Security - tightened verification of the link to recover a forgotten password. The verification record is checked for the selected user account even with the custom sending method, respects the time validity and after use is invalidated for all accounts included in the request (#292).
- Security - tightened authorization verification when working with records in administration (#295).
- Security - tightened control of folder rights when uploading a file to the administration and overwriting it if the file exists.
- Security - tightened permission check when restoring a historical version of a file (#295).
- Security - tightened permission control when managing bloggers (#295).
- Security - tightened validation of database column names when performing dynamic sorting and filtering. **Warning:** Public APIs no longer support custom SQL expressions in sort parameters, only safe column names or available named constants are used (#294).
- Security - [secured endpoint `row-reorder`](developer/datatables/README.md#row-order) of data tables. Only the numeric field marked `DataTableColumnType.ROW_REORDER` is allowed to be changed, while permissions are checked for each record and additionally for the entire batch using `checkRowReorderScope`. For forms, form and step membership and user access are verified; an invalid request is not saved (#295).
- CKEditor - added option [configure content cleaning rules](frontend/setup/ckeditor.md#cleaning-html-code-when-pasting-from-wordexcel) when pasting from Word/Excel. **Warning:** default cleaning now also removes the `nowrap` attribute from `TD` cells and CSS classes with `align` and `valign` attributes from `TH` cells (#300).
- Distribution - reduced the total size of Maven artifacts to about 65 MB by enabling compression, optimizing app previews and Page Builder/GridEditor/HTMLBox blocks, and removing unused administration files. Added script [`npm run scr:optimize`](../../src/test/webapp/README.md#optimize-appstore-screenshots-and-image-previews) to optimize preview images (#58790).

## 2026.0.28

> A patch version of the original version 2026.0.

!> Warning: after updating, check the functionality of generating `/thumb` images and [setting allowed dimensions](frontend/thumb-servlet/README.md#restrictions).

- Web pages - cancelled [planned versions](redactor/webpages/history.md) are displayed in history with strikethrough and cannot be deleted (#58573).
- File Archive - modified background task for publishing files - due to rights it is not executed on public node (#246).
- Background jobs - added option to run [background job](admin/settings/cronjob/README.md) only on nodes in full configuration or on public nodes (#246).
- Primary Key Generator - added automatic correction of table names and primary value column names (#246).
- Security - fixed Local File Inclusion, upload file checking, and RCE bugs. Thanks to Josef Korbel (Citadelo) for reporting these vulnerabilities (#252).
- Security - added [checking allowed dimensions](frontend/thumb-servlet/README.md#restrictions) for generating `/thumb` images, first month in learning mode and then after restarting WebJET in checking mode (#259).
- Security - updated libraries `jackson-annotations` (2.22), `jackson-databind` (2.22.0), `logback-core/classic` (1.5.37) and `tink` (1.22.0). Due to backward compatibility, the `Apache HttpClient` migration from 4.x to 5.x was not implemented in the patch release, but WebJET typically connects to secure/internal APIs/domains (#264).
- Updated bridging libraries `slf4j-api`, `jcl-over-slf4j` and `log4j-over-slf4j` to version `2.0.18`. At the same time, falsely reported vulnerabilities `CVE-2020-9493` and `CVE-2022-23307`, which relate to the original `Apache log4j 1.2.x`, not the `log4j-over-slf4j` bridging, are suppressed in `dependency-check` (#264).
- Updated library `swagger-ui` to version 5.32.8 (#264).
- JPA - fixed multiple database transaction terminations during import redirection (#256).
- `/thumb` - ​​fixed image generation with `ip=1/2` and zero size of `w/h` parameter (#58317-10).
- Bulk edits - fixed multi-line HTML code search/replace in `replaceall` script (#262).
- Cluster - adjusted CSRF token settings in `session` so that the change is also distributed in `redis` (#265).

## 2026.0.25

> A patch version of the original version 2026.0.

!> Warning: after the update, check the functionality of all forms. If any cannot be submitted, save its settings again.

- AI assistant - modified getting an answer when using `reasoning` in OpenAI (#244).
- AI assistant - added promotion of cache deletion to cluster nodes when editing the assistant.
- Apache Tomcat - in version `9.0.118/11.0.22` the behavior of obtaining a list of Java classes was changed, which results in a malfunction of `Stripes Framework`. The modified version filters out incorrect file versions so that the start is correct. You can directly transfer the [VFS.java](https://github.com/webjetcms/webjetcms/blob/main/src/main/java/net/sourceforge/stripes/vfs/VFS.java) class to an older project, compile it in your project and use it without the need for an update.
- Security - fixed the ability to set [HTTP header name for obtaining IP address](sysadmin/pentests/README.md#configuration) via the `xForwardedForHeader` variable.
- Security - fixed Local File Inclusion, upload file checking and RCE bugs. Thanks to Josef Korbel (Citadelo) for reporting these vulnerabilities (#252). A possible temporary solution without updating the entire WebJET CMS is:
  - delete or [update](https://github.com/webjetcms/webjetcms/blob/main/src/main/webapp/components/grideditor/phantom/phantom_sablona_ajax.jsp) file `/components/grideditor/phantom/phantom_sablona_ajax.jsp`
  - if you have WebJET CMS newer than `2025.52`, add the value `,/components/grideditor/phantom/` to the configuration variable `pathFilterBlockedPaths`
  - if you have WebJET CMS newer than `2025.52` you can [globally for the entire server](install/external-configuration.md) add the system variable to `JAVA_OPTS`:

```txt
-Dwebjet.pathFilterBlockedPaths=.DS_Store,debug.,config.properties,Thumbs.db,.git,.svn,/WEB-INF/,./,/components/grideditor/phantom/
```

- Security - added CSRF token for form when SPAM protection is disabled (#245).
- Security - each form submission checks the form settings in the database, if the form is not found, it cannot be submitted. The original version checked this only on public cluster nodes, now it is checked regardless of the cluster. If necessary, disable the functionality by setting the configuration variable `formAllowOnlyExistingFormsOnPublicNode` to the value `false` (#245).
- Security - fixed the possibility of obtaining an administrator account when generating an offline version (#245).
- Easy form - modified fields for entering field name and tooltip in a single-line WYSIWYG editor so that the result does not contain the `P` element (#244).
- Gallery - fixed database record creation when copying files in explorer. Record is not created for `o_` and `s_` images (#58317-9).
- Document Manager - added filtering of files by validity dates (if the date range is not valid, they will not be displayed) and files that do not have the display attribute set (#233).
- Video - updated library `videojs` for playing local audio/video files from version 6.2.0 to version 8.23.6 (#233).
- Video - fixed setting of link to local audio/video file when editing an already inserted application (#233).
- Performance - added index on table `emails` by `click_hash` for better performance in Oracle database (#244).
- Web pages - added display of `mp3` files in the Media of all pages/Videos selection (#233).
- Web pages - allowed to insert files of type `svg,webp,mp3` if the user does not have the Full menu right in the editor, the value set in the configuration variable `FCKConfig.UploadFileTypes[Basic][image]` (#233).

## 2026.0.18

> A patch version of the original version 2026.0.

- Administration - added redirection after login if the original path starts with `/components` and contains `/admin` (#58317-4).
- WebJET update - corrected links to documentation.
- Banner System - fixed loading of group list in Microsoft SQL.
- Security - added option [deactivate application](sysadmin/pentests/README.md#deactivation-applications) to make it unavailable. This allows you to disable applications such as System Backup, Restart, etc. if you are deploying a service via `CI-CD` and the applications are not used or are not desired for security reasons.
- Security - updated `Swagger UI` and exceptions for `dependencyCheckAnalyze` (#58317-6).
- Security - updated libraries `log4j,pdfbox,thymeleaf,postgresql` (#58317-6,#226).
- Security - added protection against brute force attacks on 2FA tokens. In case of unsuccessful attempts, the IP address will be temporarily blocked - the same as when logging in with a password (#222).
- Security - generated PDF files no longer contain information about the generator `PD4ML` in the `Creator/Producer` metadata. The value is taken from the `pdfAuthorName` configuration variable. Metadata cleaning is controlled by the `metadataCleanFiles` variable (default value `pdf-gen`) (#222).
- Security - fixed handling of empty password error (#222).
- Data tables - fixed the possibility of closing the editor in a nested modal window (#OSK303).
- Questionnaires - fixed saving of questionnaire when using Oracle or Microsoft SQL database (#217).
- Gallery - fixed saving gallery settings for a folder on disk (without a database entry) in Oracle DB.
- Gallery - added configuration variable `metadataRemoveMinFileSize` to set the minimum file size in bytes below which metadata removal will be skipped (#osk378).
- GDPR - data deletion - fixed deletion of forms in Oracle/PostgreSQL database (#224).
- Mass email - fixed recipient transfer when duplicating a campaign in Oracle DB (#54273-82).
- Mass email - fixed replacement of external links that contain multiple URL parameters in an email (#54273-83).
- Media - fixed permission check when adding media to an unsaved web page by a user without rights to all media (#58317-6).
- Document Manager - fixed deleting file index on save if file is no longer valid. Fixed initial SQL for setting file indexing if file should not be displayed (#227).
- Multiweb - fixed domain setting after login (#58317-03).
- Multiweb - fixed use of domain aliases when using external folders - set configuration variable `cloudStaticFilesDir` (#58317-4).
- Translation keys - fixed setting empty values ​​when creating a new record and indenting fields with the original value (#56845).
- Explorer - fixed uploading multiple files via drag & drop (#58317-2).
- Selectable fields - fixed display of values ​​(instead of ID) and filter (select field instead of text field) for select fields, dialers and website selection (#58421-0).
- Websites - fixed removal of diacritics when uploading an image to the editor via drag&drop (#58361).
- Websites - Page Builder - when creating a new page, the value set in the HTML code of the new folder page field will be used. So the page does not have to be empty, but can contain prepared blocks (#osk378).
- Websites - Block Settings - fixed background and advanced settings (#TB2456).
- Websites - fixed deleting folder from trash during multiweb installation (#58317-03).
- Websites - aligned getting template list between websites and folders (#58317-03).
- Websites - fixed transfer of publication dates in the website preview and redirection in block properties (#osk412).
- Websites - fixed error in obtaining [templates for mobile devices](frontend/templates/templates.md#display-for-specific-device) in MultiWEB installation when template names match in different domains (#58317-5).
- Web pages - fixed saving a page that has copies in multiple folders and page mirroring is used (#58317-7).
- Websites - Ninja - added attribute `${ninja.temp.lngIsoUnderscore}` with language mutation code in format `sk_SK` instead of `sk-SK` (#217).
- Websites - fixed closing tag `</link>`, correctly replaced with `/>`, since `link` is an empty element (#osk498).
- Websites - fixed bug with removing time component when setting event date (#54273-89).
- Websites - added option [set JavaScript function](frontend/setup/config.md) for `target="_blank"` links, defaulted to `return openTargetBlank(this, event)`. The value is set in the configuration variable `editorTargetBlankFunction`, if set to empty value `onclick` the function is not set (#225).
- Mass email - fixed creating campaigns and emails when duplicating a campaign (#58649).

Jakarta version:

- Updated library `Spring Security` from version 6 to version 7 (#43144).

## 2026.0

> **WebJET CMS 2026.0** brings an improved version of the **Page Builder** tool for creating **complex websites**. Blocks can be **searched and filtered** based on tags, so you can easily find the right block to insert into your page. New features have been added such as **column splitting**, **inserting multiple sections at once** and **always-on button to add a new section** for quickly expanding your page content.
>
> Support for the **PICTURE element** allows you to display **different images based on the visitor's screen resolution**, improving the visual experience on different devices. Additionally, it is possible to insert **custom icons** defined in a common SVG file, which brings greater design flexibility.
>
> The new **form creation** tool allows you to easily create **multi-step forms** with the option of programmatic validation of individual steps and the option of **confirming the validity of the email address** using the sent code. This way you avoid filling out forms with various bots.

!> Warning: version **2026.0** is the last version for the Tomcat 9 application server using `javax namespace`. From version `2026.18`, WebJET CMS requires **Tomcat 11** and uses the `jakarta` packages. The change from `javax` to `jakarta namespace` is a consequence of the transfer of `Java EE` specifications from Oracle to `Open Source/Eclipse Foundation`, where the project continues under the name `Jakarta EE`. This change requires an update of the application server, as Tomcat versions 10 and later already use exclusively `jakarta namespace` for all `Java EE` APIs. The current list of available versions can be found in the [installation section](install/versions.md).

### Groundbreaking changes

- Updated libraries `commons-lang,displaytag`, more in [programmer section](#programmer section) (#58153).
- Changed behavior of Blocks icon in Page Builder mode - [text blocks integrated](frontend/page-builder/blocks.md) to folder `content` similar to blocks for `section, container, column` (#58165).
- Modified **file upload** processing `multipart/form-data`, more in [programmer section](#programmer section) (#57793-3).
- We recommend **checking the functionality of all forms** due to adjustments to their processing, more information in the [for programmers](#for-programmers) section (#58161).

### Websites

- Added the ability to insert a `PICTURE` element that displays [image based on screen resolution](frontend/setup/ckeditor.md#picture-element) of the visitor. So you can display different images on a mobile phone, tablet or computer (#58141).

![](frontend/setup/picture-element.png)

- Added the ability to insert [custom icons](frontend/setup/ckeditor.md#svg-icons) defined in a shared SVG file (#58181).

![](frontend/setup/svgicon.png)

- Added transfer of current HTML code when switching editor mode Standard/HTML/Page Builder. This allows you to easily edit a Page Builder page in HTML code and view the edits again in Page Builder mode (#58145).
- Added context menu Delete Element, with which you can easily delete a button, link, paragraph, form, section, etc. Just right-click on the element to display the context menu (#osk233).
- Page Builder - modified generation of styles when using the pencil tool. Only changed values ​​are generated in the CSS style, they are highlighted in the dialog box by a blue border around the input field (#58145).
- Page Builder - added ability to call [custom JavaScript file](frontend/page-builder/blocks.md#support-javascript-code) with support functions for editing code. Added ability to edit settings like selectors for elements, colors, etc. (#58141).
- Page Builder - modified anchor generation for tabs so that the anchor name is generated according to the tab name - it was originally not generated semantically as `autotabs-x-y` (#112).
- Page Builder - added option to set column width to `auto` for automatic content adjustment (#114).
- Page Builder - added option to prepare [text blocks](frontend/page-builder/blocks.md) directly into the `content` folder, they are inserted instead of the original blocks read from web pages from the Templates folder. The web designer prepares them together with other types of Page Builder blocks. Allows for quick insertion of frequently used text parts, buttons, etc. (#58165).
- Page Builder - when inserting a new block, the default is the Library tab instead of Basic to make it easier to select a block from the prepared list (#58165).
- Page Builder - added the ability to split a column into two parts using the new Split Column function. You can access it by clicking on the + in the yellow bar, selecting the Block option, and then selecting the Split Column option in the Basic tab. The function allows you to quickly split a column without having to insert a new column and move the content (#58165).
- Page Builder - added option to insert a block that contains multiple sections or other elements - all sections will be selected after insertion (#58173).
- Page Builder - added [Block ID](frontend/page-builder/blocks.md#block-id) to the `data-pb-id` attribute to enable searching for block usage on websites via search in the administration (#58193).
- Page Builder - the list of favorite blocks is saved separately for each user, so everyone can manage their own list of favorite blocks (#58193).
- Page Builder - added a persistent icon for adding a new section at the bottom of the page, making it easier to add new sections to a page (#58173).

![](redactor/webpages/pagebuilder-plusbutton.png)

- Page Builder - modified toolbar design for better visibility on different backgrounds (#58165).

![](redactor/webpages/pagebuilder.png)

- Page Builder - added option to [filter blocks](frontend/page-builder/blocks.md#block-name-and-tags) by name and tags (#58173).

![](redactor/webpages/pagebuilder-library.png)

- Added [content change detection](redactor/webpages/working-in-editor/README.md#content-change-detection-page) and notification of unsaved changes when closing the browser window. Changes will start to be detected 5 seconds after opening the web page. (#112).
- Added the ability to set default values ​​for tables in CKEditor via configuration variables, more in [CKEditor settings section](frontend/setup/ckeditor.md#configuration-variables) (#58189).
- Added the option to insert [button](frontend/setup/ckeditor.md#button) - element `button`. You can easily insert various action `call to action` buttons (#58201).
- Style - [style selection](frontend/examples/template-bare/README.md#style-list-for-editor) defined for an element e.g. `p.paragraph-green,p.paragraph-red-border,p.paragraph-yellow-background` or `section.test-section,section.test-section-green` allows you to set multiple styles at the same time. Selecting an already set style again will remove this style (#OSK140).
- Changed the text for publishing a page in the future to **Schedule page change after this date**, when this option is selected, the save button will also change to the text **Schedule** for clearer information for the user (#58253).
- Added a list of changed fields to the website approval request (#58077).

![](redactor/webpages/approve/approve-form.png)

### Applications

Redesigned application properties settings in the editor from the old code in `JSP` to `Spring` applications. Applications automatically also gain the ability to set [display on devices](custom-apps/appstore/README.md#conditional-display-applications). The design is consistent with the rest of the WebJET CMS and data tables (#58073).

- [News] (redactor/apps/news/README.md)

![](redactor/apps/news/editor-dialog.png)

- [Form Simple](redactor/apps/formsimple/README.md)

![](redactor/apps/formsimple/editor-dialog-items.png)

### Forms

- A new way to create forms that can contain [multi-steps](redactor/apps/multistep-form/README.md) with advanced features. In the forms list, you can create a new form, to which you can then add individual items and possibly multiple steps. The form item tab is visible in the form details of the Multi-Step Form type (#58161).

<div class="video-container">
    <iframe width="560" height="315" src="https://www.youtube.com/embed/XRnwipQ-mH4" title="YouTube video player" frameborder="0" allow="accelerometer; autoplay; clipboard-write; encrypted-media; gyroscope; picture-in-picture" allowfullscreen></iframe>
</div>

- List of forms - the entire section has been converted from `Vue.js` technology to standard `Html + JavaScript` for better integration into WebJET CMS and easier editing (#58161).
- List of forms - enabled creation of a form that is automatically of type [multistep form](redactor/apps/multistep-form/README.md) (#58161).
- List of forms - enabled setting of parameters/attributes of all form types directly in the form editor (#58161).
- List of forms - the note field allows you to insert formatted text, so you can better record additional information about the form (#58161).
- Form detail - added option to display all data of the logged-in user, data is also exported to Excel (#58161).
- Verification code - added option to submit form only after entering [verification code](redactor/apps/form/README.md#setting-up-confirmation-by-sent-code) sent to email address. This way you can better protect forms from SPAM (#58161).

![](redactor/apps/form/form-step-email-verification-2.png)

### Redirections

- Added the ability to expire a redirect at a specified time and the ability to enter a note with information about what the redirect is for. Redirects that are no longer valid will be displayed in red (#58105).

![](redactor/webpages/redirects/path-editor.png)

### E-commerce

- The new section [Delivery Methods] (redactor/apps/eshop/delivery-methods/README.md), as a separate table, replaces the original configuration of available delivery methods, which was located directly in the settings of the **e-commerce** application. For each delivery method, it is also possible to set a price, which will be automatically added to the order when the option is selected. The set delivery methods will also be automatically reflected in the options when creating an order by the customer. Delivery by mail and personal pickup are ready, in the future we plan to add integration with delivery companies (#58061).

![](redactor/apps/eshop/delivery-methods/datatable.png)

### Safety

- Added support for allowing only **one active login** per user. To enable the mode, set the configuration variable `sessionSingleLogon` to the value `true`. Upon a new login, the previous active `session` will be canceled (#58121).
- Removed unsupported library [commons-lang](https://mvnrepository.com/artifact/commons-lang/commons-lang), replaced with new library [commons-lang3](https://mvnrepository.com/artifact/org.apache.commons/commons-lang3), in `update-2023-18.jsp` there is an update script for editing source codes (#58153).
- Added [My active logins] list (redactor/admin/welcome.md#moje-aktivne-prihlaženia) on the administration home screen, which displays all active logins to the administration under your user account and the option to end them. Also added the option to send an email to the logged in administrator (#58125).

![](editor/admin/sessions.png)

- Captcha - by setting the configuration variable `captchaType` to the value `none`, Captcha can be completely disabled. It will not be displayed even if the template of the displayed web page has SPAM protection disabled. In such a case, however, it is necessary to correctly check the disabling of SPAM protection of the template also in the possible code for processing/verifying the Captcha response, this check is provided for forms. You can use the call `Captcha.isRequired(component, request)` to verify the mode and disable spam protection (#54273-78).
- Updated the [sending emails] library (install/config/README.md#sending-emails) from `com.sun.mail:javax.mail:1.6.2` to `com.sun.mail:jakarta.mail:1.6.8` to support new SMTP server authentication mechanisms such as `NTLMv2` and added a configuration variable `smtpAuthMechanism` to force the use of an authorization mechanism - set it to `NTLM` for example to force `NTLM` authorization instead of `BASIC` authorization (#58153).
- Modified logging of exceptions when HTTP connection is interrupted (e.g. when closing the browser, going to another web page, etc.). Such exceptions are not written to the log to avoid a space allocation error. This applies to exceptions of type `IOExceptio` and exception names defined via the configuration variable `clientAbortMessages`, by default `response already,connection reset by peer,broken pipe,socket write error` (#58153).

### Other minor changes

- Search - modified loading of the template list when searching for web pages. All templates are loaded regardless of their availability in folders, so that a template is not available when editing a web page (#58073).
- HTTP headers - added option to set header longer than 255 characters, for example for setting `Content-Security-Policy` ([#82](https://github.com/webjetcms/webjetcms/issues/82))

![](admin/settings/response-header/editor.png)

- Configuration - modified way to delete a configuration variable. After deletion, the original value from `Constants` is automatically set to the same value as it will be after a server restart. In the original solution, the variable was only deleted, but its value remained internally set until the server restart (#57849).
- Configuration - added option to set [HTTP header name](sysadmin/pentests/README.md#configuration) to get visitor's IP address via configuration variable `xForwardedForHeader` (#58237).
- Security - added the ability to configure blocked file/directory paths via the `pathFilterBlockedPaths` variable. By default, URLs that contain the term `.DS_Store,debug.,config.properties,Thumbs.db,.git,.svn` in the name are blocked. It is possible to add more as needed (#PR103).
- Tags - modified displayed tags, in case of duplicate values. Comparison is without the influence of diacritics and upper/lower case [#115](https://github.com/webjetcms/webjetcms/issues/115).

![](redactor/webpages/perex-duplicity-values.png)

- Mirroring - added option to display flag image instead of text in [page language switcher](redactor/apps/docmirroring/README.md#creating-a-link-to-language-mutations-in-the-page-header) (#54273-79).
- Password change - added option to set the name and email address from which the email with a link to change the password is sent via configuration variables `passwordResetDefaultSenderEmail` and `passwordResetDefaultSenderName` (#58125).
- Statistics - added summary numbers of views and visits to TOP pages (#PR136).
- News - renamed value sort by priority to sort by Sort order (priority) to align with value in editor (#57667-16).
- Easy form - added option to set the value `useFormDocId` for inserting the form, e.g. in the footer of the page (#57667-16).
- News / News Templates - moved field `contextClasses` from News application to News Template so that the property is set directly in the news template. The original value `contextClasses` from News will still work, but it can no longer be set in the user interface (#58245).
- Document Manager - added option [edit historical document version metadata](redactor/files/file-archive/README.md#edit-historical-document-version-in-manager) in the document manager (#58241).
- Bulk email - adjusted auditing of changes in the campaign. If a group is added, the entire list of recipients is not audited (there were unnecessarily many records in the audit), only the list of changed groups is written. When manually adding emails, both the name and email address are still audited (#58249).
- Users - when importing, if the column in Excel does not contain a password field, a random password will be generated for new users. If the Approved User status is not specified in Excel, it will be set to the value `true` (#58253).
- MultiWeb - added domain display in the sidebar (#58317-0).
- MultiWeb - added option to set redirection domain to allow entering `https://` prefix (#58317-0).
- MultiWeb - added rights control for media groups and brands (#58317-0).
- List of forms - setting up [form handler](custom-apps/apps/multistep-forms/README.md), using the autocomplete field provided by classes implementing `FormProcessorInterface` (#58313).
- Codebooks - added removal of spaces at the beginning and end of string fields in codebook data (#OSK233).

### Bug fixes

- Tags - fixed folder duplication in Show for when saving a tag, removed folder selection from other domains as tags are already separated by domain (#58121).
- Web pages - fixed inserting a hard space after hyphens so that it only applies to the page text and not to attributes or HTML tags (#OSK235).
- Datatables - fixed handling of the `Enter` event for selected input fields of table filters (#58313).
- Datatables - fixed filtering where multiple `serverSide:false` tables on a page were affecting each other when filtering (#58313).
- E-commerce - fixed sending email notifications when changing order status (#58313).
- E-commerce - fixed automatic setting of order status after changing payments (#58313).

### Documentation

- Updated all screenshots in the Czech version of the documentation (#58113).

### For the programmer

- Free fields - added the ability to specify custom columns for label and value when [linking to a codebook](frontend/webpages/customfields/README.md#codebook). Allows for more flexible settings of which property from the codebook will be used as the displayed text and which as the stored value (#PR108).
- Deleted unused files `/admin/spec/gallery_editor_perex_group.jsp,/admin/spec/perex_group.jsp`, if you use them in your project, take them from [older version](https://github.com/webjetcms/webjetcms/tree/release/2025.40/src/main/webapp/admin/spec) WebJET CMS (#58073).
- Slightly modified API in [NewsActionBean](../../src/main/java/sk/iway/iwcm/components/news/NewsActionBean.java), mainly `groupIds` settings which are now of type `List<GroupDetails>`. You can use `setGroupIds(int[] groupIds)` for settings with an ID field of values ​​(#58073).
- Fixed the ability to insert quotes into application parameters (#58117).
- Ready-made containers for all supported database servers in WebJET CMS for easy launch in VS Code. They are located in the `.devcontainer/db` folder (#58137).
- E-commerce - due to changes in the implementation process of **delivery methods**, it is necessary to edit the file using the update script `update-2023-18.jsp` above the section `basket` (#58061).
- E-commerce - renamed annotation `@PaymentMethod` to `@FieldsConfig` and `@PaymentFieldMapAttr` to `@FieldMapAttr` to unify annotations between payments and delivery methods (#58061).
- E-commerce - During the **delivery methods** implementation process, several changes were added to the `order_form.jsp` file that you must implement manually. These changes are too complex to be implemented using the `update-2023-18.jsp` update script (#58061).
- Navigation bar - added the ability to use your own implementation of the [navigation bar] generator (redactor/apps/navbar/README.md). The name of the class implementing `navbarDefaultType` can be set via the configuration variable `NavbarInterface` (#PR101).
- Removed unsupported library [commons-lang](https://mvnrepository.com/artifact/commons-lang/commons-lang), replaced with new library [commons-lang3](https://mvnrepository.com/artifact/org.apache.commons/commons-lang3), in `update-2023-18.jsp` there is an update script for editing source codes (#58153).
- Updated the [displaytag](https://mvnrepository.com/artifact/com.github.hazendaz/displaytag) library to version `2.9.0` (#58153).
- Fixed handling of `multipart/form-data` file uploads. In Spring applications, instead of `org.apache.commons.fileupload.FileItem`, use `org.springframework.web.multipart.MultipartFile` directly for the file field, which will be set automatically. It is no longer necessary to use a call like `entity.setDocument(MultipartWrapper.getFileStoredInRequest("document", request))` to get the file. **Warning:** you need to replace all occurrences of `CommonsMultipartFile` with `MultipartFile` in your code, and also remove URL parameters in the Spring application for forced processing. Replace the expression `data-th-action="@{${request.getAttribute('ninja').page.urlPath}(\_\_forceParse=1,\_\_setf=1)}"` with `data-th-action="${request.getAttribute('ninja').page.urlPath}"`. You can use `/admin/update/update-2023-18.jsp` to update files (#57793-3).
- Added the ability to create [project copies of files](frontend/customize-apps/README.md) for Spring applications. Just create your own version of the file in the `/apps/INSTALL_NAME/` folder, similar to what is used for JSP files. WebJET CMS first looks for the file in the project folder and if it is not found, it uses the standard file from the `/apps/` folder (#58073).
- Added the option to set [CSS style name](frontend/examples/template-bare/README.md) in the CSS file via the `/* editor title: Style Name */` comment. The name will be displayed in the style list in the editor (#58209).
- Editor - modified dialog for `a.btn` settings - canceled color and size settings, [only CSS classes are used](frontend/setup/ckeditor.md#button) same as for `button` (#57657-16).
- Data tables - option to display only the icon without a sequence for `rowReorder` if we add the class `icon-only` to the given column (#58161).
- Data tables - new options for selecting rows in the `toggleSelector` and `toggleStyle` tables, more in the [data tables section](developer/datatables/README.md#configuration-options) (#58161).
- Datatables - new custom [render](developer/datatables-editor/datatable-columns.md) function option using the `@DataTableColumn(...renderFunction = "renderStepName")` annotation. This will allow you to display composite values ​​from multiple fields in a column, etc. (#58161).
- Data tables - added option to [redirect user](developer/datatables/restcontroller.md#redirect-after-save) to another page after saving a record by calling the `setRedirect(String redirect)` method (#58161).
- Forms - Modified form list display, class `FormAttributesDB` removed, replaced with class `FormService`. Form settings changed from table `form_attributes` to table `form_settings`. We recommend verifying the functionality of all forms on the website after the update (#58161).
- Forms - creating a new table `form_settings` to replace the table `form_attributes`, where form properties are stored. Individual attributes (settings) are now stored in separate columns as one record per row. The data was converted to the new table using `UpdateDatabase.java` (#58161).
- Switch to a new table `form_settings` for form properties in `.jsp` files. You need to run the update script `update-2025-0.jsp`, which will edit the necessary `.jsp` (#58161).
- List of forms - setting parameters/attributes of all form types redirected from table `form_attributes` to new table `form_settings` (#58161).
- Data tables - added BE support for `row-reorder`, where it is possible to change the order of records directly in the data table using drag&drop (#58161).
- Events - added event [Update codes in text](developer/backend/events.md#update-codes-in-text) for the ability to edit codes in the text of the page like `!CUSTOM_CODE!` and the like (#54273-63).
- Data tables - added [Spring events](developer/backend/events-datatable.md) for data editing in customer installations (#54273-63).

### Testing

- Added script [rm-same-images.sh](../../src/test/webapp/rm-same-images.sh) to remove identical images when creating new screenshots (#58113).

![meme](_media/meme/2026-0.jpg ":no-zoom")
