# Explorer

Open **Files** → **Browser** to upload, find and manage files and folders. Explorer has four main areas.

- The toolbar contains file actions and the file search field.
- The tree on the left shows how folders are organized.
- The main area shows the contents of the current folder.
- The footer shows the current folder path, item count and size information.

![Explorer showing the Photo gallery folder](page.png)

## Searching for folders

Use the **Folder name** field above the tree to find folders, even in collapsed branches. Choose **Contains**, **Starting at**, **Ends on** or **Equals**, enter a name or part of a name, then press Enter or click the magnifying glass. The search ignores case and accents.

The tree is temporarily disabled while the search runs. Matching folders appear in bold, with their parent folders expanded so you can see where each match belongs. If Explorer cannot search a branch, it displays a warning and keeps the matches from the other branches.

Click a folder name to open it. To clear the filter, click the circled × next to the field or press Escape while the field has focus. This filter works independently of the file search in the toolbar.

![Matching folders and their parents in the folder tree](folder_search.png)

## Toolbar

The available actions depend on your selection and permissions. Hover over a button to see its name. Tooltips also appear on files, folders in the tree and controls in dialogs.

The toolbar has three tabs.

- File
- Tools
- Export - Import

### File tab

Use the **File** tab to upload files, create folders, move or copy items, and change the view.

- <button class="btn btn-sm btn-success"><span><i class="ti ti-upload"></i></span></button> **Upload files** adds files to the current folder.
- <button class="btn btn-sm btn-success"><span><i class="ti ti-folder-plus"></i></span></button> **New folder** creates a folder in the current location.
- <button class="btn btn-sm btn-danger"><span><i class="ti ti-cut"></i></span></button> **Cut** prepares the selected items for moving. Explorer removes them from the original folder when you paste them into the destination.
- <button class="btn btn-sm btn-outline-secondary"><span><i class="ti ti-copy"></i></span></button> **Copy** copies the selected items to the clipboard.
- <button class="btn btn-sm btn-outline-secondary"><span><i class="ti ti-clipboard"></i></span></button> **Paste** places the items you cut or copied into the current folder.
- <button class="btn btn-sm btn-outline-secondary"><span><i class="ti ti-list"></i></span></button> **List view** displays files and folders in a table.
- <button class="btn btn-sm btn-outline-secondary"><span><i class="ti ti-layout-grid"></i></span></button> **Icons view** displays files and folders as icons.

List view | Icons view
:-------------------------:|:-------------------------:
![Folder contents in a table](page_sorted_B.png) | ![Folder contents as icons](page_sorted_A.png)

- <button class="btn btn-sm btn-outline-secondary"><span><i class="ti ti-arrows-up-down"></i></span></button> **Sort** orders items by name, size, kind, date, permission or priority. Choose **Folders first** to group folders above files. Enable **Also Treeview** to apply the sort order to the folder tree.

![Sort options](sort_menu.png)

### Tools tab

Use **Tools** to preview or inspect items, download and edit files, rename or duplicate items, work with archives and delete files or folders. You can also switch views, sort items and search from this tab.

![Toolbar on the Tools tab](toolbar_tools.png)

- <button class="btn btn-sm btn-outline-secondary"><span><i class="ti ti-file-download"></i></span></button> **Download** saves the selected file to your device. This action is available for files only.
- <button class="btn btn-sm btn-outline-secondary"><span><i class="ti ti-eye"></i></span></button> **Preview** opens a resizable window. Select another item or use the arrows to update the same window.
  - For folders and files without a preview, the window shows the name and last modification date.
  - For text files, you can read the contents without editing them. Supported types include `text/plain`, `text/html`, `text/jsp`, `text/javascript`, `text/css`, `text/xml`, `text/x-js` and `text/markdown`.
  - For images, the window displays the picture.

Folder or file | Text file | Image
:-------------------------:|:-------------------------:|:-------------------------:
![Folder details](quicklook_folder.png) | ![HTML source in the preview](quicklook_file.png) | ![Image preview](quicklook_image.png)

- <button class="btn btn-sm btn-outline-secondary"><span><i class="ti ti-info-square-rounded"></i></span></button> **Get info** opens the **Selection Info** window for a file or folder. You can open several of these windows to compare items. Select multiple files to see their count and combined size. Explorer omits the combined size if the selection includes folders.

Folder | File
:-------------------------:|:-------------------------:
![Folder information with calculated size](info_folder.png) | ![File information with a link and technical details](info_file.png)

When you open **Get info** for a single folder, Explorer calculates its size in the background, including files in subfolders you can access. The window shows the running total and the number of folders checked. Closing the window stops the calculation. If it fails, click **Try again**. This calculation is available for file system folders only. Explorer skips symbolic links, virtual roots and web pages.

Click **Copy link** next to a file link to copy it. Expand **Technical details** to view the file's checksums when available.

- <button class="btn btn-sm btn-warning"><span><i class="ti ti-edit"></i></span></button> **Edit** opens the selected file in the appropriate editor. See [Editing files](../fbrowser/file-edit/README.md).
- <button class="btn btn-sm btn-duplicate"><span><i class="ti ti-copy"></i></span></button> **Duplicate** creates copies of the selected files or folders in the same location.
- <button class="btn btn-sm btn-danger"><span><i class="ti ti-trash"></i></span></button> **Delete** permanently removes the selected files or folders.
- <button class="btn btn-sm btn-outline-secondary"><span><i class="ti ti-abc"></i></span></button> **Rename** changes the name of a single file or folder.
- <button class="btn btn-sm btn-outline-secondary"><span><i class="ti ti-archive"></i></span></button> **Create archive** saves the selected files and folders in a single ZIP archive in the current folder. ZIP is the only supported archive format.
- <button class="btn btn-sm btn-outline-secondary"><span><i class="ti ti-archive-off"></i></span></button> **Extract files from archive** unpacks the selected ZIP archives in the folder that contains them.

### Export - Import tab

Open **Export - Import** to export or import files or roll back an import.

![File export, import and rollback options](import-export.png)

### Search

Type a file name, part of a name or an extension into **Search this folder…** and press Enter. The default option, **Here**, searches the current folder. To include all nested folders, choose **In Subfolders** from the menu below the field.

![Choosing where to search for files](search.png)

If there are no matches in the current folder, the main area displays **No files found.** Click **Search subfolders too** to repeat the search in all subfolders. This button appears only when the original search was limited to the current folder.

Current folder only | Including subfolders
:-------------------------:|:-------------------------:
![No matching files in the current folder](search_normal.png) | ![The same search finds monitor.jpg in a subfolder](search_recursive.png)

To end the search, click the × in the search field or **Clear search** in the empty results area. This leaves the folder name filter above the tree unchanged.

## Navigation bar

The current folder path appears on the left side of the footer. Click any parent folder in the path to open it. Click the home icon to choose a starting location. Depending on your permissions, you may see **Media of all sites**, **All files** and **List of web pages**.

Click **Copy path** next to the folder name to copy the current folder’s URL, even if a file is selected. For example, if you open **Media of all sites / Photo gallery / o-spolocnosti**, the button copies `/images/gallery/o-spolocnosti` without the domain.

If a folder under **List of web pages** has no URL of its own, the button copies the path shown in the navigation bar.

In the folder tree on the left, click an arrow to expand or collapse a branch. Click a folder name to display its contents in the main area. You can resize the navigation bar and drag folders to move them.

- <span><i class="ti ti-home"></i></span> A root folder has no parent.
- <span><i class="ti ti-lock"></i></span> A locked folder is read-only.
- <span><i class="ti ti-caret-right-filled"></i></span> The subfolders are collapsed.
- <span><i class="ti ti-caret-down-filled"></i></span> The subfolders are expanded.

![Navigation tree with the Photo gallery folder expanded](navbar.png)

## Main area

The main area shows the files and folders directly inside the current folder. To see files in a subfolder, open it or include subfolders in your search.

An empty folder displays a message. If you have permission to upload files, you can drag files into the empty area or click **Upload files**.

You can also move a file or folder by dragging it from the main area onto a folder in the navigation tree.

**Click** a file or folder to select it.

**Double-click** a folder to open it or a supported text file to edit it. Supported text types include `text/plain`, `text/html`, `text/jsp`, `text/javascript`, `text/css`, `text/xml`, `text/x-js` and `text/markdown`. Double-clicking an unsupported file such as a `.tld` file has no effect.

**Right-click** to open a context menu. The available actions depend on whether you clicked an empty area, a folder or a file. For a file or folder, the name appears at the top of the menu.

Empty area | Folder | File
:-------------------------:|:-------------------------:|:-------------------------:
![Actions in an empty area](rc_workspace.png) | ![Folder actions](rc_folder.png) | ![File actions](rc_file.png)

The context menu includes common [toolbar](#toolbar) actions and additional commands.

- <span><i class="ti ti-reload"></i></span> **Reload** refreshes the contents of the current folder.
- <span><i class="ti ti-file-plus"></i></span> **New file** creates a text, CSS or HTML file in the current folder.
- <span><i class="ti ti-folder-cog"></i></span> Choose **Folder properties** to review the [folder settings](../fbrowser/folder-settings/README.md).
- <span><i class="ti ti-maximize"></i></span> **Show file** opens the file in a new browser tab.
- <span><i class="ti ti-file-upload"></i></span> **Update file** replaces the selected file with a new upload.
- <span><i class="ti ti-file-settings"></i></span> Choose **File properties** to review the [file settings](../fbrowser/file-settings/README.md).

## Footer

The footer shows the item count and size information for the current folder. When you select items, it also shows details about your selection. To check a folder's total size including its subfolders, select the folder and choose **Get info**.

## Configuration

If the administration runs on multiple servers, configure session affinity for folder size calculations. The server that starts the calculation also handles progress checks and cancellation, even when servers share sessions through Redis.

- `elfinderMoveConfirm` controls whether Explorer asks for confirmation when you move a file or folder by dragging it or using the context menu. Confirmation is enabled by default. Set this variable to `false` to turn it off.

![Confirming a move](move-confirm.png)

- Set `iwfs_useVersioning` to `true` to keep a history of file changes. WebJET archives each file after upload and before overwriting it. Open **File properties** from the context menu to compare versions, view a previous version or restore it. The default archive folder is `/WEB-INF/libfilehistory`. Set `fileHistoryPath` to use another location, such as a network drive.
