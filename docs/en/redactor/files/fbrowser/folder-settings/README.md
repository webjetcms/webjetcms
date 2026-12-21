# Folder settings

To view folder settings, right-click on a folder and select Folder Settings. The window contains the following tabs:

- Basic
- Indexing (**Warning:** only displayed under special circumstances)
- Use
- Unused files

## Basic

The **Basic** tab provides basic information about the folder as well as the ability to restrict access rights using User Groups.

The **Index files for search** option enables indexing of files in the given folder. To change the setting or to start indexing manually, you need the **Index files** permission. If you do not have it, the first time you save the properties, the indexing settings from the next parent folder with saved properties are copied to the folder. If such a setting is missing, indexing remains disabled. Changing the parent folder later will not affect the saved value.

![](folder_settings_basic.png)

## Indexing

The **Indexing** tab is displayed ONLY if the URL of the given folder starts with the value `/files`. It is used for file indexing actions. Indexing is performed ONLY if enabled in the [Basic](#basic) tab.

![](folder_settings_index.png)

After pressing the "Index" button, indexing will start, which may take several minutes. Subfolders to which you do not have write access will be skipped.

Indexing is not enabled or no files were found to index | Indexing is enabled and files were found to index
:-----------------------------------------------------------------:|:-----------------------------------------------------------------:

![](folder_settings_index_empty.png)

 | ![](folder_settings_index_not-empty.png)

## Use

The **Usage** tab displays the folder usage in the form of a nested data table. Each entry represents a web page. The data table contains the following columns:

- Name, website
- URL address, website

Both values ​​are simultaneously lines pointing to different locations.

**Website name** is a link to [Website list](../../../../redactor/webpages/README.md), where the given website will be searched and the editor will automatically open.

![](folder_link_A.png)

The **URL address** of a website is a link directly to that website.

![](folder_link_B.png)

## Unused files

The **Unused files** tab lists files for which WebJET found no links in the [content it scans](#what-is-being-checked). You can preview each file before deleting it.

!> To see this tab, you need permission to manage files and write access to the selected folder.

![Unused files tab before the first scan with Include subfolders turned off](folder_settings_unused_files.png)

### Starting the check

Start a new scan manually. If your last scan for this domain and folder is still available, reopening the tab restores its status, the **Include subfolders** setting and the results. If the scan is still running, the tab resumes tracking its progress.

1. Turn on **Include subfolders** to check files in all subfolders. By default, WebJET checks only files directly in the selected folder.
2. Click <button class="btn btn-sm btn-warning" type="button"><span><i class="ti ti-line-scan"></i></span></button> **Start scan**.
3. You can continue working in the folder window while the scan runs in the background.

The bar above the table shows the current scan status.

Status | Meaning
:----|:------
The scan has not been started yet. | No scan has run yet.
Scanning for unused files... | The scan is in progress.
Number of unused files found: N | The scan found N files to review.
No unused files were found. | WebJET found no files to offer for deletion.
The unused files scan could not be completed. | If WebJET cannot read a database record or file, it discards partial results. Run the scan again.

### Result and deletion

The result is displayed in a table that contains the following columns:

- **File name** – click to open a preview of the file
- **URL address** – full virtual path to the file
- **Date** – date of last file change
- **Size**

![Three unused files found with Include subfolders turned on](folder_settings_unused_files_result.png)

There are two ways to remove files from the result:

- To delete only the files you selected, click <button class="btn btn-sm buttons-selected btn-danger" type="button"><span><i class="ti ti-trash"></i></span></button> **Delete selected**.
- To delete every file in the scan results, click <button class="btn btn-sm btn-danger" type="button"><span><i class="ti ti-recycle"></i></span></button> **Delete all**.

!> Deletion is permanent. Before confirming, check that you no longer need the files and review the [limits of the scan](#restrictions).

?> Each administrator runs their own scan with their own result. The results are not shared between administrators or domains and can only be retrieved by the user who ran the scan. The completed result is stored in the application memory for 30 minutes and is automatically loaded when the same folder is reopened. After this time, the scan must be run again. Files that have ceased to exist in the meantime will not be displayed when the result is reloaded.

### What is being checked?

**Include subfolders** determines which files can appear in the results. WebJET looks for links to those files outside the selected folder as well.

- **Pages** – including pages in the trash, the latest drafts and versions awaiting approval or publication. WebJET also checks external links, attached media, page attributes and custom fields.
- **Embedded content** – document URLs in [Insert a document](../../../apps/app-docsembed/README.md), links in [Embed HTML code](../../../apps/app-htmlembed/README.md) and images or links in apps such as **Slider**, **Carousel Slider** and **Testimonials**.
- **Other apps** – galleries and their photo and album descriptions, banners, quizzes, polls, calendar events, forum posts, tips of the day, questions and answers, dictionary entries, multi-step forms and reservation objects.
- **Custom fields** – for example, on user profiles, calendar events, questions and answers, archived documents, orders, tags and enumeration entries.
- **Templates and files** – template settings, news templates, inserted scripts, HTML in folder headers and stylesheets assigned to templates. WebJET also scans selected text file types in templates, in the current installation's components and under `/files` and `/images`.

If a gallery displays images from a folder, a link to the folder is enough. WebJET keeps those images out of the results even when their names do not appear in the page text.

WebJET excludes **system and hidden paths** from the results.

- `/WEB-INF`, `/META-INF`, `/admin`, `/wjerrorpages`,
- `/components` except for the current installation's components folder,
- hidden files and folders (paths containing `/.`) and paths containing `CVS`.

### Simultaneous work of multiple administrators

Multiple administrators can work with a card at the same time. To prevent a file from being checked at the exact moment another administrator is deleting it, the system follows simple rules:

- **Checks never block each other.** Multiple administrators can check the same folder at the same time, and each will receive their own result.
- **The deletion will be locked to the folder.** While a deletion is in progress in the folder, another scan or deletion of the same folder will not be initiated.
- **A conflicting action will not be queued.** If an action is blocked, the system rejects it immediately (it does not wait for release). Simply re-run it after the ongoing operation is complete.

The following table shows what is allowed and what is temporarily blocked:

Concurrent Operations | Behavior
:-----------------|:---------
Two checks of the same folder | ✅ Allowed - each administrator gets their own result.
Checking and deleting in the same folder | ⛔ The second operation is blocked.
Checking *with* subfolders + deleting in its subfolder | ⛔ The second operation is blocked.
Scan *without* subfolders + delete in its subfolder | ✅ Enabled – the scan does not affect the subfolder.
Subfolder check + deletion in parent folder | ✅ Allowed.
Two deletions in the same folder | ⛔ The second operation is blocked.
Deletions in different folders (e.g. parent and subfolder) | ✅ Allowed – a specific folder is always locked.

?> If a single request deletes files from multiple folders, the system will first check and reserve all affected folders. If there is a conflict, it will reject the entire request before deleting the first file.

### Restrictions

Before starting the scan and deletion, it is good to know the following limitations:

- **The scan may take a while.** With a large number of files or websites, it may take several minutes. A maximum of two scans are running at a time, with more waiting in line. A pending scan also temporarily blocks deletion in the folders it covers.
- **The scan can miss links.** Before deleting files, check for links from external systems, paths built by custom code and links saved only in older page revisions.
- **Deletion from this tab uses the last scan.** WebJET does not recheck file usage, size or modification date. Run the scan again if someone has edited a file or added a link to it. When [deleting files with a page](../../../webpages/README.md#deleting-page-files), WebJET checks for links again before removing the files.
- **A security check is performed before each deletion.** The system verifies the file path, its type, and your write rights. A file that has ceased to exist in the meantime is considered securely deleted; a file that fails to be deleted remains in the result.
- **Coordination only applies within a single server.** When running on multiple servers (nodes), operations running on different servers do not block each other.
