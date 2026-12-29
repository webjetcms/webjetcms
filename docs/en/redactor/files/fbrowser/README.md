# Explorer

Explorer is used to upload, search, and manage files and folders.

It consists of several parts:

- toolbar
- folder tree
- main area
- footer with the path to the open folder and data about the items

![](page.png)

## Folder search

Above the folder tree is the **Folder Name** field, which works similarly to the gallery. Select the comparison method **Contains**, **Starts with**, **Ends with**, or **Equals**, enter the name, and press Enter or the magnifying glass button. The search will also search unexpanded folders in available branches and is not case-sensitive.

The folder tree is inactive during a search. Explorer highlights found folders in bold and expands their parent folders. If a branch cannot be searched, a warning is displayed and results from other branches remain available.

Click on the name to open the folder. To clear the filter, click the cross button or press Escape in the search field. The file search in the toolbar works independently of this filter.

![Searching folders with preserved hierarchy](folder_search.png)

## Toolbar

The availability of buttons depends on the selected items and the permissions to work with them. The name of the action is displayed in a tooltip when you hold the cursor over the button. The same tooltip is also used by files, the folder tree, and dialogs.

The tools are divided into three tabs:

- File
- Tools
- Export - Import

### File tab

The File tab offers basic options for working such as:

-<button class="btn btn-sm btn-success"><span><i class="ti ti-upload"></i></span></button> , **Upload files**, uploads files to the open folder.
-<button class="btn btn-sm btn-success"><span><i class="ti ti-folder-plus"></i></span></button> , **New Folder**, creates a folder in the current location.
-<button class="btn btn-sm btn-danger"><span><i class="ti ti-cut"></i></span></button> **Cut** prepares the marked items for moving. Once pasted into the destination folder, they are removed from their original location.
-<button class="btn btn-sm btn-outline-secondary"><span><i class="ti ti-copy"></i></span></button> , **Copy**, prepares the marked items for copying.
- <button class="btn btn-sm btn-outline-secondary"><span><i class="ti ti-clipboard"></i></span></button> , **Paste**, inserts copied or cut items into the open folder.

-<button class="btn btn-sm btn-outline-secondary"><span><i class="ti ti-list"></i></span></button> , **List**, changes the display of files/folders in the work area to a table view.
- <button class="btn btn-sm btn-outline-secondary"><span><i class="ti ti-layout-grid"></i></span></button> , **Icons**, changes the display of files/folders in the work area to an icon view.

List | Icons
:-------------------------:|:-------------------------:

![](page_sorted_B.png)

 | ![](page_sorted_A.png)

- <button class="btn btn-sm btn-outline-secondary"><span><i class="ti ti-arrows-up-down"></i></span></button> , **Sort**, allows you to sort files/folders according to the selected criteria.

![](sort_menu.png)

### Tools tab

The **Tools** tab contains preview, item information, download, rename, edit, duplicate, work with archives, and delete. The view switcher, sorting, and search are also available on this tab.

![Tools tab bar](toolbar_tools.png)

- <button class="btn btn-sm btn-outline-secondary"><span><i class="ti ti-file-download"></i></span></button> , **Download**, allows you to download the selected file (ONLY the file).

-<button class="btn btn-sm btn-outline-secondary"><span><i class="ti ti-eye"></i></span></button> , **Preview**, provides different functionality depending on the selected element, the basis is always a dialog window that can be enlarged/reduced. **Only one window** can be open at a time. When selecting another file/folder, the window is updated (a new one is not opened). You can use the arrows to change the selected file/folder in the currently selected location.
  - A folder or regular file, will provide information about the name and last modification.
  - A text file like `text/plain`, `text/html`, `text/jsp`, `text/javascript`, `text/css`, `text/xml`, `text/x-js`, `text/markdown`, will open the file in a dialog box (however, the file **cannot be edited**).
  - The image will be displayed as a preview in the dialog box.

Folder/file            |  Text files           | Image
:-------------------------:|:-------------------------:|:-------------------------:

![](quicklook_folder.png)

  |  ![](quicklook_file.png)  | ![](quicklook_image.png)

- <button class="btn btn-sm btn-outline-secondary"><span><i class="ti ti-info-square-rounded"></i></span></button> **Get Info** opens a window with details about the selected file or folder. You can open multiple such windows at once. When you select multiple files, you will see their number and their combined size. If the selection also includes folders, the combined size will not be displayed.

Folder | File
:-------------------------:|:-------------------------:

![](info_folder.png)

 | ![](info_file.png)

The size of the folder is calculated in the background after opening the **Get Info** window, including files in subfolders that you have access to. During the calculation, the current size and the number of folders checked are displayed. Closing the window stops the ongoing calculation. If an error occurs, you can repeat it with the **Try Again** button.

The calculation is available for file system folders. If you can see the folder name but cannot access its contents, the **Get Info** window will not display its size. Explorer will also omit symbolic links, virtual roots, and web page entries.

Use the **Copy link** button to copy the file address. If file checksums are available, you can find them in the **Technical data** drop-down section.

<br><br>

-<button class="btn btn-sm btn-warning"><span><i class="ti ti-edit"></i></span></button> , **Edit**, allows editing files and ONLY files. For more information, see [Editing Files](../fbrowser/file-edit/README.md).
-<button class="btn btn-sm btn-duplicate"><span><i class="ti ti-copy"></i></span></button> **Duplicate**, allows you to duplicate the selected folders/files. The cloned folders/files will be saved to the same location from which they were duplicated.
-<button class="btn btn-sm btn-danger"><span><i class="ti ti-trash"></i></span></button> **Delete**, allows you to permanently delete the selected folders/files.
-<button class="btn btn-sm btn-outline-secondary"><span><i class="ti ti-abc"></i></span></button> **Rename**, allows you to rename a folder/file. Only ONE folder/file can be selected at a time.
<br><br>

-<button class="btn btn-sm btn-outline-secondary"><span><i class="ti ti-archive"></i></span></button>**Create archive**, allows you to archive all selected folders/files into a single ZIP archive (ZIP is the only supported). The archive will be saved in the same location as the selected folders/files.
- <button class="btn btn-sm btn-outline-secondary"><span><i class="ti ti-archive-off"></i></span></button> **Extract files from archive**, allows you to extract data from selected ZIP archives. The extraction will be performed in the same location where the archive is located.

### Export - Import tab

Clicking on the Export - Import tab will open a dialog box for exporting/importing/rollbacking files.

![](import-export.png)

Exports, unpacked imports, and backups are stored in a [private repository `syncExportStorageDir`](../../webpages/import-export.md#export-and-recovery-repository). The repository can be outside of the Tomcat web root.

- **Export** creates a ZIP, TGZ, or JSON dump archive. The download link can be used by the export author with sync rights on the original domain.
- **Import** will extract the ZIP or TGZ to the folder `import-files-<UUID>/`. You can only view, compare, and import files in the same session and domain where you uploaded the archive. If you switch domains, return to the original domain before continuing. After confirming the import or successfully uploading another archive to the same domain, WebJET will delete the previous working folder.
- **Rollback** restores the original files and removes those added by the import. Before importing, check **Create a backup**. An administrator with access to all folders can restore the most recent backup of the domain. After a successful restore, WebJET will delete this backup and make the previous one available.

Scheduled task `AiTempFileRemover` removes completed exports and incomplete imports older than 24 hours. **Keeps rollback backups indefinitely.**

When upgrading, move each dated folder and its matching `.json` file from `rollbackArchivePath` to `syncExportStorageDir/rollback/files-d<ID domény>/`. Keep their names, for example `31-12-2025_15-30-00/` and `31-12-2025_15-30-00.json`. On a single-domain installation without data partitioning, use `files-d1/`. WebJET does not automatically move older backups.

### Search

In the **Search in folder…** field, enter the file name or part of it, including the extension, and press Enter. By default, the current folder is searched. In the menu below the field, you can also select to search **In subfolders**.

![Select search scope](search.png)

If no files are found, the main interface displays a message and the buttons **Cancel search** and **Search also in subfolders**. The second button expands the search for the same term to nested folders; it is not displayed if recursive search is already enabled.

Search in current folder | Search also in subfolders
:----------------------------:|:---------------------------:

![](search_normal.png)

 | ![](search_recursive.png)

You can cancel the search by clicking the cross in the field or by clicking the **Cancel search** button on the main screen. The file search is independent of the folder name filter above the tree.

## Navigation bar

On the left in the footer, you can see the path to the open folder. Click on the name of the parent folder to go there. The house icon opens a menu of roots, such as **Media of all sites**, **All files**, and **Websites**, depending on your permissions.

The **Copy path** button next to the folder name will copy its URL address, even if you have a file selected. For example, if you open **Media of all pages / Photo gallery / about-company**, the path without the domain `/images/gallery/o-spolocnosti` will be copied to the clipboard.

If a folder in **Websites** does not have its own URL, the path from the navigation bar will be copied.

On the left is a folder tree. Use the arrow next to the name to expand or collapse subfolders; click on the name to open the folder on the main screen.

The width of the navigation bar is not fixed, and can be changed as needed. The tree structure also supports `Drag and Drop`, which allows moving folders. Each row with a folder can contain icons:

-<span><i class="ti ti-home"></i></span> , a root folder that no longer has a parent folder above it
-<span><i class="ti ti-lock"></i></span> , locked folder, read only allowed
-<span><i class="ti ti-caret-right-filled"></i></span> , a folder that contains subfolders, but the list is collapsed
-<span><i class="ti ti-caret-down-filled"></i></span> , a folder that contains subfolders, and the list is expanded

![](navbar.png)

## Main area

The main area shows the direct contents of the open folder. You will only see nested files when you open a subfolder or when searching within subfolders.

A notification will appear in the empty folder. If you have permission to upload files, you will also see a prompt to move them and an upload button.

Like the "Navigation Bar", the "Home" also supports the `Drag and Drop` action.
!>**Note:** the `Drag and Drop` action also works between the "Home" and "Navigation bar", so you can move a folder/file from the home screen directly to the navigation bar folder.

**Left click**, used to select folders and files.

**Double left click**, on:

- folder, opens it
- on a text file of types `text/plain`, `text/html`, `text/jsp`, `text/javascript`, `text/css`, `text/xml`, `text/x-js`, `text/markdown`, run the edit action
- on other unsupported files like `.tld`, it will do nothing

**Right-click** is mainly used to display the most commonly used tools from the [Toolbar](#toolbar). A small window will appear with the available tools, which may vary depending on which item you clicked on. For a file or folder, its name is in the menu header.

Right click on the desktop       |  Right click on the folder  | Right click on the file
:-------------------------:|:-------------------------:|:-------------------------:

![](rc_workspace.png)

      |  ![](rc_folder.png)       | ![](rc_file.png)

As you can see from the previous series of images, the tools displayed vary depending on the element selected. For example, for a file we have the **Download** option displayed, but not for a folder, as ONLY downloading files is allowed.
You may also have noticed tools that we didn't mention in the [Toolbar](#toolbar) section because they don't have their own button in the panel. These are the tools:

-<span><i class="ti ti-reload"></i></span> **Refresh** is an action above the main interface that reloads the data of the current folder.
-<span><i class="ti ti-file-plus"></i></span> **New file**, this is an action above the main area, allows you to immediately create a text file of these types `TEXT, CSS, HTML` in the current folder.
-<span><i class="ti ti-folder-cog"></i></span> **Folder settings**, this is an action on a folder, more information in the [Directory settings] section (../fbrowser/folder-settings/README.md).
-<span><i class="ti ti-maximize"></i></span> **View file** opens the file in a new tab.
-<span><i class="ti ti-file-upload"></i></span> **Update file**, this is an action on a file, it allows you to upload a new file that will replace the selected file (on which we called this action).
-<span><i class="ti ti-file-settings"></i></span> **File settings**, this is an action on a file, more information in the [File settings] section (../fbrowser/file-settings/README.md).

## Foot

When you browse folders, you see the number of items and the size of the open folder in the footer. When you select items, the selection information is also displayed. To see the total size of a folder, including subfolders, select it and click **Get Info**.

## Configuration

If the administration runs on multiple servers, set the routing of requests from one session to the same server (`sticky sessions`). You can monitor the progress of the folder size calculation and cancel the calculation only on the server that started it. This also applies when sharing sessions via Redis.

- `elfinderMoveConfirm` - ​​by default, a confirmation of moving a file or folder is displayed when using the "drag & drop" function or copy/paste via the context menu. If you want to disable confirmation of moving a file or folder, change the value of the configuration variable `elfinderMoveConfirm` to `false`.

![](move-confirm.png)

### File history

To enable revision history, set `iwfs_useVersioning=true`. From the explorer context menu, select **File Settings**. You can view, compare, and restore saved versions.

If you leave `fileHistoryPath=/WEB-INF/libfilehistory/` and set `cloudStaticFilesDir`, WebJET CMS stores file versions in [external domain directory](../../../install/architecture.md#sharing-static-files-between-nodes). Without `cloudStaticFilesDir` set, the default folder remains in the web application directory. The custom path in `fileHistoryPath` will retain the previous location.

#### Moving history when updating

If the history location changes during an update, **WebJET CMS will not automatically move older versions**. To view and restore them, follow these steps during downtime.

1. Back up the original folder `WEB-INF/libfilehistory/` and table `file_history`.
2. For each saved version, determine the domain by `file_history.domain_id`. For older records with the default value `1`, verify which domain the file belongs to.
3. Copy the file to an external directory of the relevant domain. Keep the path from `history_path` and the file name from `file_history_id`. If you are already using data partitioning by domain, leave the records in the database unchanged. If you are also enabling `enableStaticFilesExternalDir=true`, also verify that the value of `domain_id` in the `file_history` table is correct.
4. After deployment, verify in Explorer that you open an older version on each domain and a new version is added when the file changes.

For example, for `cloudStaticFilesDir=/mnt/cluster/static-files/`, move version `123` with path `/WEB-INF/libfilehistory/images/` for domain `www.example.sk` to the appropriate folder according to the installation type.

| Setting | Target file |
| --- | --- |
| `multiDomainEnabled=true` | `/mnt/cluster/static-files/example.sk/WEB-INF/libfilehistory/images/123` |
| `multiDomainEnabled=true`, `cloud` installation | `/mnt/cluster/static-files/e/x/a/example.sk/WEB-INF/libfilehistory/images/123` |
| `multiDomainEnabled=false` | `/mnt/cluster/static-files/defaulthost/WEB-INF/libfilehistory/images/123` |
