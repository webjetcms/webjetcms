# Import and export of websites

Exporting web pages exports web pages including their text, tree structure and embedded images and files. It allows you to easily transfer content between multiple instances of WebJET CMS, e.g. between production and test environments. During import, a window is displayed in which individual pages are compared with the option to select the pages that will actually be imported. This allows you to check and confirm the data before importing them.

If you are preparing a new website, you can prepare a website tree structure in advance and import it into WebJET CMS.

![](import-export-window.png)

## Exporting web pages

First, make sure you are in the directory you want to export. Open the **More Actions** menu and select **Import/Export**. For a standard content export, select the **Export web pages to ZIP archive (xml)** option in this window and start the export in the selected branch of the site tree with the button with the text **OK**.

The output should look similar to the following image. At the very end of the output, you will see a link to a downloadable ZIP file. You will download the file to your computer. You can then use this file to import it into another CMS WebJET environment.

The archive contains media associated with pages in the selected folder and its subfolders. If you export only a copy of a page located in multiple folders, the archive also contains media shared with the main page. In MultiWeb mode, the export includes only media from the selected folder's domain. When restored, the media is saved to the target folder's domain. If the media fails to load, WebJET displays an error and exits the export without creating a ZIP file.

![](exported-window.png)

## Importing websites from a ZIP archive

First, make sure you are in the directory where you want to apply the import. Open the **More Actions** menu and select **Import/Export**. In the window, select the **Import website from ZIP archive (xml)** option and press the button with the text **OK**. You will be prompted to upload the ZIP file, which should be in the same state as when it was exported via the **Export website to ZIP archive (xml)** option. Any experimentation with its contents may result in the import not working properly, resulting in damage to the resulting website content.

When transferring between domains, the import destination is determined by the folder in which you opened **Import/Export**. WebJET will search for or create subfolders in its domain and compare the archive pages with the local pages in each of them.

You also have the option to select the value **Synchronize pages by**, which determines which parameter will be used to check whether the page already exists or not.
You have the following options:
- **Page name or URL**, is considered existing if it matches another existing page in name or URL
- **URL address**, considered existing if it matches another existing page in URL address
- **None**, it doesn't matter what page it is, it will **always be considered new**, so you can add duplicates of existing pages
- **Optional field A** / **Optional field B** / **Optional field C**, you have the option to compare pages according to specific values ​​you enter, such as [specially generated ID](../../frontend/webpages/customfields/README.md#unique-identifier). If you set the Unique identifier option at the beginning of creating web pages, each page will receive a unique comparison string.

![](import-zip-window.png)

After uploading the zip file and confirming the insertion with the **OK** button, wait for the system to process the file until it displays the **import comparison table**.

### Import comparison table

The table contains Web pages, then Files, followed by other module data, if any were present in the export. The table contains 4 columns:
- **Remote address** – name of the page/file in the ZIP file
- **Status** – information about whether the same object already exists in the target repository
- **Synchronize** – a checkbox that limits synchronization to only specific items from the list
- **Local address** – name and location of the page/file on the target storage (in WebJET, where I am importing)


There are two checkboxes above the table:
- **Create missing templates**
- **Create missing user groups**

!> I leave their checking for your consideration, but it is recommended to leave them checked.

**Statistical header**

The page header contains an overview of import statistics. It shows an overview of how many folders / pages / files ... have been selected for synchronization. These statistics are updated with each change.
The header also offers several useful buttons such as:
- ![](selectAllBtn.png ":no-zoom"), selects all available options in the table

- ![](deselectAllBtn.png ":no-zoom"), deselects all available options in the table

- ![](closeAllFoldersBtn.png ":no-zoom"), hides all web pages belonging to a folder in the table

- ![](openAllFoldersBtn.png ":no-zoom"), reveals (shows) all web pages belonging to a folder in the table


After going through the entire list and selecting the checkboxes for the items you want to synchronize, you can click the **Synchronize** button at the bottom of the window. This will synchronize the data, publish the new content to the website, and overwrite the original files with the new ones.

![](imported-zip-window.png)

When importing in a cluster, other nodes will receive cache refresh requests after the import is complete. If the import fails, requests will also be sent for previously saved changes.

The images and files used on the website are also exported. If the Banner System, Gallery, or Survey application is used on the page, the basic data of these applications is also exported. You can select the data import options for the given application.

If a banner with the same group and name already exists on the target domain, selecting it in the dialog will update the existing banner. The missing banner will be created after selecting it. If the save fails, the dialog will display the group and name of the banner and continue with the next selected banner.

If the media list is missing in the older archive or the export wrote the result of a failed load to the list, the import will preserve the existing media of the overwritten pages.

## Import structure from Excel file

Before importing, make sure you are in the directory where you want to apply the import. Open the **More actions** menu and select **Import/Export**. In the window, select the **Import structure from Excel file** option and press the **OK** button. You will see the import settings, which will prompt you to enter the `XLS` file with the structure. Remember that **the file must be of type XLS**. It cannot be of type `XLSX` or `XLSM`, only XLS. You can download the [sample file](import_struct.xls). Other import options are also available:

- ID of the folder where the files are imported, this option will be preset according to the previously selected folder, but it can still be changed (change the destination folder)
- Set priority by level - the sorting priority is set according to the nesting in the tree structure, the deeper the page is, the higher the priority number will be. This is important when searching and sorting results by priority, so that pages at a lower level are earlier in the search results - it is assumed that a section page is more important than its sub-page.
- Download existing page from server - for created pages it is possible to download text from an existing website. It is also possible to enter the starting and ending HTML trimming code, according to which the text of the page itself is identified in the downloaded HTML code. Only the text itself is downloaded without images and attached files.

![](import-excel-window.png)

After uploading the file and possibly adjusting the import settings, the process is started by pressing the button with the text **OK**. According to the structure in the Excel file, the directory structure is imported and empty pages are created in each directory with the same name as the directory name. The individual created pages will be listed gradually (even with the entire address in the structure). Wait until the entire process is finished and a message is displayed stating that the import is complete.

![](imported-excel-window.png)

### Export and recovery repository

The link to the finished ZIP works for a logged-in administrator with synchronization rights (`cmp_sync`) and access to the exported folder in the given domain.

If the download is interrupted, you can try it again using the same link. The scheduled task `AiTempFileRemover` (daily at 04:22 by default) deletes finished export ZIP files and unpacked imports older than 24 hours each time it is run. For exports, the time of the last write of the ZIP file is decisive, for imports, the time of completion of unpacking. If the cleanup has already removed the pending import, upload the ZIP again. WebJET keeps a separate history for restoring synchronization.

The configuration variable `syncExportStorageDir` specifies a common physical directory for all domains. WebJET stores each export in its own directory `<UUID>/` and the restore history in `rollback/`. When importing, it unpacks the ZIP into the directory `import-d<ID domény>-g<ID cieľového priečinka>-<UUID>/`. When comparing and confirming the import, the server finds this directory according to the parameter `importId` in the request.

The same storage is also used by [File Sync in Explorer](../files/fbrowser/README.md#export---import tab). File backups for individual domains are in the `rollback/files-d<ID domény>/` folders. The scheduled task never deletes them.

The default value **`syncExportStorageDir=auto`** uses the global setting `cloudStaticFilesDir`. If you already have an external storage configured, you do not need to enter an additional path. WebJET omits the domain name and its possible alias so that the scheduled task cleans the same directory that the administration writes to.

| `syncExportStorageDir` | Global `cloudStaticFilesDir` | Resulting directory |
| --- | --- | --- |
| `auto` | empty | `{ROOT_PATH}WEB-INF/tmp/sync-export/` |
| `auto` | `/mnt/cluster/static-files/` | `/mnt/cluster/static-files/WEB-INF/tmp/sync-export/` |
| `auto` | `{FILE_ROOT}static-files/` | `{ROOT_PATH}static-files/WEB-INF/tmp/sync-export/` |
| `/var/lib/webjet/sync-export/` | any | `/var/lib/webjet/sync-export/` |

**Custom path takes precedence.** In `syncExportStorageDir` you can specify an absolute path or use the `{ROOT_PATH}` macro for the application root directory. If you saved the original path `{ROOT_PATH}WEB-INF/tmp/sync-export/` in the configuration and want to switch to automatic selection, change it to `auto`.

When using external storage, the base directory `cloudStaticFilesDir` must exist. WebJET will create subdirectories in it the first time it writes. If the storage is not available or cannot be written to, the write will end with an error without redirection to the web application. In a cluster, use the same storage on all nodes.

#### Secure storage setup

If you are setting a custom value of `syncExportStorageDir`, enter the **physical path to a non-public directory**, not a URL or path to the public CMS files. An absolute path outside the web root is safest, such as `/var/lib/webjet/sync-export/`. Do not use publicly accessible folders like `/components/`, `/apps/`, `/files/` or `/templates/`: the repository also contains unpacked files from uploaded archives, including JSP files. WebJET checks whether the custom path is absolute, but does not check whether the web server or proxy is making it available over HTTP.

For `auto`, the resulting directory `WEB-INF/tmp/sync-export/` must be private even if it is `cloudStaticFilesDir` mapped to static files via a proxy. For `cloudStaticFilesDir={FILE_ROOT}static-files/`, the files will remain in the application directory; verify that the web server's rules do not make it accessible. If you cannot guarantee this, set your own absolute path outside the web root. For a [read-only web application](../../sysadmin/pentests/README.md#read-only-web-application), choose a path outside it.

The account running WebJET must have permission to create, read, and delete files and subdirectories in the repository. Restrict operating system-level access to this account and the accounts needed to manage the repository. In a cluster, mount the same shared directory on all nodes and verify these permissions on each node.

After setting, check the resulting physical path and the rules of Tomcat, web server and reverse proxy. A direct HTTP request for a file in the repository must not return its content; the default path under `WEB-INF/` should be inaccessible for direct access. Then try importing and authorized export download in the administration.

#### Move when updating

If the resulting path changes when moving to `auto`, complete any pending imports and exports. During the outage, transfer the contents of the original directory `sync-export/`, including **`rollback/`**, to the new repository. Preserve the names and subdirectory structure. WebJET does not move files automatically. After deployment, verify the availability of the restore history and download the new export.

When upgrading from older versions, move existing website exports from `/files/protected/backup/` and from individual domain directories. The move is performed by the administrator during deployment. Before moving, identify the domain and folder to which the export belongs.

- Move ZIP files intended for long-term storage to a separate non-public archive. If an older ZIP is to be temporarily accessible via the application, create a directory for it in the storage with its own UUID (in lowercase). Add a prefix with the domain and folder ID to the original ZIP file name, for example `<UUID>/d1-g42-web.zip`. Use a ZIP file name composed of letters without diacritics, numbers, periods, dashes, and underscores. The link has the form `/export.sync?exportId=<UUID>`. The administrator will receive the file under the original name `web.zip`. The cleanup takes into account the last write time even for moved files.
- Move the recovery files to `rollback/`. For example, rename the snapshot `42_01-01-2024_12-00-00.json` for domain 1 to `d1-g42_01-01-2024_12-00-00.json`. Use the ID belonging to the folder domain. On a single-domain installation without data partitioning, use `1`. In the restore synchronization dialog, verify that WebJET offers the original versions.
- After verifying the move, remove copies of these ZIP and JSON files, as well as working XML files of old exports, from the original web directory. Replace old direct links with links to authorized downloads.
