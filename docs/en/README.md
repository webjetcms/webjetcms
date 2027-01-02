# WebJET CMS 2026

Welcome to the documentation for WebJET CMS version 2026. We recommend reading the [changelog](CHANGELOG-2026.md) and [roadmap](ROADMAP.md).

## List of changes in version 2026.53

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

- **Lucene Search** – with the new default value `luceneIndexDir=auto`, WebJET CMS stores the index in `WEB-INF/lucene_index/<meno-uzla>/` under the global `cloudStaticFilesDir`. Without it, the index remains in `/WEB-INF/lucene_index/` in the web application. The custom path still takes precedence. **WebJET CMS does not automatically move the index.** If the location changes, on each node [recreate the index or migrate the original index](redactor/apps/search/README.md#move-index-on-update). Each node needs a unique name and its own writable directory. The second node will not open the same directory at the same time (#470).
- **File History** – with `cloudStaticFilesDir` set and the default `fileHistoryPath=/WEB-INF/libfilehistory/`, WebJET CMS stores history in an external directory for each domain. If you use `iwfs_useVersioning=true`, back up existing versions and [move them by domain](redactor/files/fbrowser/README.md#move-history-on-update) before upgrading. WebJET does not move them automatically. As long as the files remain in the original directory only, you will not be able to view or restore older versions (#470).
- **Import and Export** - The default value `syncExportStorageDir=auto` stores imports, exports, and restore history in `WEB-INF/tmp/sync-export/` under the global `cloudStaticFilesDir`. If the location changes, [move restore history as well](redactor/webpages/import-export.md#move-on-update) when updating. The custom path in `syncExportStorageDir` still takes precedence (#470).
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
- [File Explorer](redactor/files/fbrowser/README.md#karta-export-import) will also preserve files whose path in the archive is 100 bytes or more when exporting to TGZ (#474).
- When logging in via LDAP, the user will retain the photo uploaded via the profile form in WebJET. If the uploaded file is missing, WebJET will use the available photo from LDAP again. We have fixed the first import of a photo from LDAP and the login failure when the photo storage is down. WebJET will reject an unreadable photo even when thumbnail generation is disabled.
- Multistep forms validate each selected value against [enabled field options](redactor/apps/multistep-form/README.md) upon submission, including options from the code list and the value in the checkbox. If the value is invalid, the visitor can correct the selection directly in the corresponding step (#460).
- In the [`AllowSafeHtmlAttributeConverter`](developer/backend/security.md#dangerous-html-code) converter and in all [Quill editor](developer/datatables-editor/standard-fields.md#quill) fields, we enabled the `target="_blank"` attribute to open links in a new tab (#462).
- After logging in to the installer, the form will also open when entering via `/admin/`. If the first database connection fails, you can correct the data and try again without editing the `poolman.xml` file (#459).
- The proxy checks the format of local rules and the server name for `ProxyBySocket` (#459) when saving.
- FFmpeg will also process videos and audio files with a hyphen or a semicolon in the filename or folder name. For videos shorter than three seconds, it will create a preview from the first frame (#459).
- File Explorer and bulk upload will report an error if the repository does not write the file (#459).
- When partially importing proxy rules, the saved port and omitted switches are preserved. The proxy distinguishes neighboring paths as `/shop` and `/shop-help` and preserves the remote application cookie when redirecting within the mapping (#459).
- File Explorer now checks both the original and target file extensions when replacing a photo for metadata sanitization. ImageMagick now also handles allowed image and folder names with a hyphen or a dot (#459).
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
- File synchronization uses a shared private storage `syncExportStorageDir` instead of `importArchivePath`, `exportArchivePath` and `rollbackArchivePath`. Preview and import confirmation are only available on the domain where you uploaded the archive. The scheduled task deletes exports and unfinished imports older than 24 hours. It keeps backups for recovery indefinitely. When upgrading, [transfer older backups](redactor/files/fbrowser/README.md#export-import-tab) and check [secure storage settings](redactor/webpages/import-export.md#secure-storage-settings) (#474).
- Installing `cloud` with `cloudStaticFilesDir` set now stores [temporary files](sysadmin/pentests/README.md#temporary-files-and-form-attachments) from `/WEB-INF/tmp/` in an external directory for each domain. Before upgrading, please complete any uploads in progress and verify write permissions to the external storage (#470).
- When [activating the installer](install/setup/README.md#activating-setup-mode) WebJET checks the length of the token `WEBJET_SETUP_TOKEN`. If the token exceeds 72 bytes in UTF-8 encoding, an error message will indicate the name of the setting and the allowed limit (#459).
- **Proxy** – check [directory mappings](redactor/apps/proxy/README.md#check-maps-before-updating) of type `ProxyByHttpClient4` and `ProxyByHttpClient` before updating. Include the trailing slash in both paths or omit it in both. WebJET will not automatically modify existing entries. When mapping `/local/` → `/remote`, the request to `/local/item` will end with an HTTP 400 (#459).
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
- WebJET stores export ZIP files, unpacked page imports, and data for restoring synchronization in the directory set in `syncExportStorageDir`. The import dialog uses the UUID in the link. The ZIP can be downloaded repeatedly by an administrator with synchronization rights and access to the exported folder. The scheduled task `AiTempFileRemover` deletes finished ZIP files and unpacked imports older than 24 hours. When updating [move older backups](redactor/webpages/import-export.md#Export-and-restore-storage) (#435).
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