# Website

## Basic work

### Domain selection

The left menu displays the domain selection for multi-domain websites. The tree structure of the pages displays only folders with the selected domain and folders that do not have a domain set.

![](domain-select.png)

### Website tabs

The following tabs can be displayed in the right section:

- **Active** - displays a standard list of web pages in the selected folder in a tree structure.
- **Last modified** - shows a list of your most recently modified pages.
- **Unapproved** - if you approve changes to websites, pages awaiting your approval will appear in this tab.
- **System** - displays the template's system pages such as headers, footers, and the like.
- **Deleted** - displays a list of deleted folders and web pages.
- **Folders** - switches the view from the list of web pages to the list of folders. Clicking on a folder in the tree structure displays the selected folder and its subfolders. If you select multiple folders in the tree structure (e.g. by pressing the `CTRL` key), the selected folders will be displayed. The tabular view of folders allows, for example, to perform bulk operations with folders (e.g. changing the template), to use the Edit function in the grid view, or the Duplicate function.

!>**Warning**: You must first enable folder display in [tree view settings](#tree-view-settings).

![](../../_media/changelog/2021q1/2021-13-awaiting-approve.png)

The display in the System tab depends on the WebJET configuration:

- by default it will display the contents of the folder `/System` (global folder for all domains)
- if **local System Folder** mode is enabled (configuration variable `templatesUseDomainLocalSystemFolder` set to `true`) and a local `System` folder exists for the currently selected domain, its contents will be displayed
- if the search mode for the folder `System` is enabled **recursively in the tree structure** (configuration variable `templatesUseRecursiveSystemFolder` set to `true`) it will display the folder structure containing the folder `System`

In addition to the `System` folder, this tab also displays the `/files` folder with a full-text index for file search (if full-text search is active). This folder contains texts retrieved from files, which are used when searching files.

The Deleted tab displays the contents of the folder `/System/Kôš`.

These folders are not displayed in the Active tab (they are filtered), but if for some reason you need to see the exact tree structure without filtering, click the Active tab while holding down the `shift` key. In this case, filtering will be turned off and all folders in the currently selected domain and folders that do not have a domain set will be displayed.

![](system-folder.png)

### Remember the last opened folder

The website list remembers the last opened folder within a single login, and when you return to the website list, the folder will be opened again. The folder memory is deleted when you switch domains or when you enter the address `/admin/v9/webpages/web-pages-list/?groupid=0`, i.e. the page address with the parameter `groupid=0`.

At the same time, when browsing the tree structure, the browser address bar displays the page address with the parameter `groupid`, which represents the folder ID. When refreshing the page or sending a link, the folder structure is opened according to the ID in the address bar. On the home page, you can [add the page address with the folder ID](https://youtu.be/G5Ts04jSMX8) to the Bookmarks block and thus create a link to the nested folder structure on the home page.

### Switching between mirrored folders

After enabling the **Show mirroring** option in the tree structure settings

![](jstree-settings.png)

For folders linked by [structure mirroring](../apps/docmirroring/README.md), the language abbreviations of the other linked folders will be displayed on the right edge of the line, for example **DE** and **EN**.

![](mirroring/tree-navigation.png)

The linked folders of the current selection are highlighted in the loaded part of the tree. If tree search is active, when you hover over a language link, it is canceled to show the target folder.

Links are available to users with the **Mirror Structure** right and only show folders and pages they have access to within the selected domain. Language links are not displayed on the **System**, **Deleted** tabs, or in folder selection boxes.

### Show pages from subdirectories as well

If necessary, you can also display web pages from subdirectories by switching the **Display pages from subdirectories as well** switch in the data table header. After switching to the mode of displaying pages from subdirectories, pages from the currently selected directory will be displayed in the tree structure, including its subdirectories. You can click on another directory in the tree structure, which will again cause the pages from the selected directory and its subdirectories to be displayed.

In the table settings, you can enable the display of the **Parent folder** column, in which you will see the directory in which the page is located.

![](recursive-list.png)

### Deleting mirrored pages and folders

When deleting a page or folder with active [structure mirroring](../apps/docmirroring/README.md), a confirmation window will also display a list of mirrored items that will be deleted along with the selection. For each item, you can see its full path and domain.

![Confirm page deletion with a list of its mirrored versions](mirroring/delete-pages.png)

The same warning appears when deleting folders from both the tree and the **Folders** tab. When deleting in bulk, each mirrored item appears only once, and items that you have already marked for deletion yourself are not repeated in the additional list.

If you select multiple mirrored pages or folders at once, each item is deleted only once. An item that has already been moved to the trash as part of this operation is not deleted again when the next selected row is processed.

![Confirm deletion of mirrored folder list](mirroring/delete-groups.png)

The list contains directly linked pages or folders without subfolders. The file deletion option applies only to pages you select. To include a mirrored page’s files, select that page too.

### Deleting page files

When you move a page or folder to the Trash, its files stay in place. They remain available if you [restore the page or folder](./recover.md).

!> Files deleted with a page or folder cannot be restored.

1. On the **Deleted** tab, select one or more pages and click **Delete**.
2. Review the list under **Also delete unused page files**. If you select several pages, WebJET groups the files by each page’s original path.
3. The checkbox is selected by default. Clear it to keep all files. Click **Delete** to confirm.

![Confirmation for two pages with files grouped by each page’s original path](delete-page-files.png)

The checkbox appears only if you have access to the file manager and can permanently delete at least one selected page without another user’s approval. WebJET keeps the files of pages that require someone else’s approval. You can only delete files in folders you have permission to write to.

If the file list is empty or fails to load, WebJET clears and disables the checkbox. You can still delete the pages and keep their files.

With the checkbox selected, WebJET checks the listed files again and deletes only those still unused elsewhere. It keeps any files added since the preview.

The result shows how many files WebJET deleted or kept and how many errors occurred. The success message disappears after 15 seconds. If a bulk deletion stops early, WebJET finishes checking files for the pages already deleted and shows their IDs.

If you delete only the first page shown above, WebJET deletes `program.txt`. The second page still links to `kontakt.txt`, so WebJET excludes it from the preview. It does not count towards **Files kept**.

![One file deleted without errors. The shared file was excluded from the count.](delete-page-files-result.png)

**Which files WebJET checks**

- Under **Media of this page**, WebJET checks files directly in **Images**, **Files** and **Photo gallery**. It leaves subfolders and media for scheduled publication untouched.
- If several pages may share a folder, WebJET checks only files referenced by the page you are deleting. If WebJET cannot identify the original folder or multiple paths lead to it, it keeps the files.
- WebJET keeps files managed by [Document Manager](../files/file-archive/README.md) and files in `protected` folders.
- WebJET keeps files used elsewhere. The [usage check](../files/fbrowser/folder-settings/README.md#what-is-being-checked) includes other pages in the Trash, drafts and versions awaiting approval or publication. WebJET may miss links from external systems and paths generated by custom code.

**Permanently deleting a folder**

If history is disabled (`editorDisableHistory=true`) or the Trash is missing, deleting a folder is permanent on the first attempt.

When you permanently delete an entire folder, the confirmation shows no file list or checkbox. The administrator sets the defaults for pages and folders with the `editorDeleteUnusedPageFilesDefault` configuration setting.

| Value | Deleting a page from the Trash | Permanently deleting a folder |
| --- | --- | --- |
| `true` (default) | The checkbox is selected. | If you have the required permissions, WebJET automatically deletes unused files belonging to pages in the folder and its subfolders. |
| `false` | The checkbox is clear. You can select it. | WebJET keeps all files. |

### Restoring web pages and directories from the trash

The website list also offers a special icon ![](recover-button.png ":no-zoom") to restore a website or an entire folder from the trash. These icons are only displayed under specific circumstances. A more detailed explanation of the logic can be found in the section [Restore websites and folders from the trash](./recover.md)

### Special icons

The data table in the page list contains the following special icons:

-<i class="ti ti-eye fa-btn" role="presentation"></i> - View page - after selecting one or more lines and clicking the icon, the selected web page will open in a new window/tab.
- ![](icon-recursive.png ":no-zoom") - Show pages from subdirectories as well - by switching the switch to the on position, you will also see web pages from subdirectories in the table

### Other actions and bulk group changes

Button<i class="ti ti-dots" role="presentation"></i> **More actions** can be found in the right part of the toolbar when refreshing data and table settings.

![More Actions menu in website list](more-actions.png)

The **Active** tab contains:

- **Add Tag** – adds the selected tag to the tagged pages. It will keep their other tags; it will not add the assigned tag a second time.
- **Remove Tag** – removes the selected tag from the marked pages. Keeps other tags and leaves pages without the selected tag unchanged.
- **Add User Group** – adds the selected group to the selected pages without changing other assigned user groups.
- **Remove User Group** – removes the selected group from the selected pages. Pages without this group will not be changed.
- **Save as AB Test** – creates a B version of the marked page for [AB testing](../apps/abtesting/README.md).
- **Page Statistics** – displays [traffic](../apps/stat/README.md) of marked pages. Also available in history and scheduled publishing reports.
- **Link and Blank Page Check** – checks [link validity](linkcheck.md) in the current folder and subfolders and looks for blank pages. Does not require page marking.
- **Import/Export** – opens [website import and export](import-export.md) for the selected folder. Does not require tagging of pages.

To change the tag in bulk, select the pages in the first column of the table, open **More actions** and choose to add or remove. In the dialog, select one tag and click **Confirm**. When adding, tags available for all marked pages are offered. When removing, tags assigned to at least one of them are offered.

You can add or remove a user group using the same procedure. The selection includes both rights groups and email groups managed in **Users → User Groups**. When removing, only groups assigned to at least one selected page are displayed. The change will be reflected in the **Access** tab in the page editor.

For pages linked via **Copy of web page in**, available and assigned groups are evaluated according to the main page, just like when editing it.

The change requires page editing permission and uses normal saving, including history and possible approval. After saving, the list is refreshed.

### Icons and colors in the tree structure and page list

The following types of icons and colors can be displayed in the folder and page tree structure:

-<i class="ti ti-folder-filled" role="presentation"></i> full folder icon = folder is displayed in the menu
-<i class="ti ti-folder" role="presentation"></i> empty folder icon = not displayed in the menu
-<i class="ti ti-map-pin" role="presentation"></i> the page is displayed in the menu
-<i class="ti ti-map-pin-off" role="presentation"></i> the page is not displayed in the menu
-<i class="ti ti-folder-x" role="presentation"></i> You can see the folder in the tree, but you cannot edit or delete it. You can only see pages directly in it that the administrator has explicitly assigned to you. If you enable the **Show pages from subfolders** option, you will also see pages from subfolders to which you have access.
-<i class="ti ti-exclamation-circle" style="color: #E00028;" role="presentation"></i> multiple mirrored folders in the same language. Appears when **Show Mirroring** is enabled.
-<i class="ti ti-alert-triangle" style="color: #fabd00;" role="presentation"></i> mirrored folders have different nesting depths. Appears when **Show mirroring** is enabled.
-<i class="ti ti-lock" role="presentation"></i> lock = only available to logged in visitors
- <span style="color: #E00028">red color</span> = unavailable to the public (internal directory) or page with display disabled
-<i class="ti ti-star"></i> , **bold** = main page of the directory
-<i class="ti ti-external-link"></i> out arrow = page is redirected
-<i class="ti ti-eye-off"></i> crossed out eye = page cannot be searched
-<i class="ti ti-a-b"></i> B variant of the page for the application [AB testing](../apps/abtesting/README.md)

## Setting the tree structure view

If necessary, you can click the icon in the tree structure<i class="ti ti-adjustments-horizontal"></i> Settings display the settings dialog:

- **ID** - Displays the directory ID in the form #ID before the name. This is useful if you need to manually enter a folder ID into an application, or if you are migrating pages between environments and need to quickly check the settings of embedded applications.
- **Sort order** - Displays the sort order in the form (order) after the name.
- **Web Pages** - Displays web pages in the tree structure. **Warning:** reduces performance and data loading speed. We recommend enabling this option only if you need to move web pages using the `Drag&Drop` function.
- **Tree Folders as Table** - Displays the Folders tab in the datasheet. Allows you to use datasheet features like bulk operations, duplicate, edit in grid view, etc. with tree folders.
- **Show mirroring** - Displays links to language versions and a warning about [bad mapping or uneven nesting](mirroring/groups.md#status-of-bindings) on the right margin. A red icon indicates multiple mappings of the same language, yellow indicates different nesting depths. If both problems occur, the red icon takes precedence. The option is available to users with the **Structure Mirroring** right and is remembered for the logged in user. It is disabled by default.
- **Tree Width** - Select the ratio of the width of the tree to the table (default 4:8) or a fixed tree width of 120px, 150px, 200px, 250px, 300px, 400px or 500px. With a fixed width, the tree does not expand when the window is enlarged and the table uses the remaining space. Warning: with some widths and inappropriate monitor sizes, the toolbar/buttons may not be displayed correctly.
- **Sort tree by** - Select the directory parameter by which the folder tree should be sorted. The selection box supports the following parameters
  - **Priority**
  - **Name**
  - **Date created**
- **Sort tree direction** - Toggles the direction of the folder tree. Selecting the option will use the **Ascending** direction, and not selecting the option will use the **Descending** direction.

![](jstree-settings.png)

### Default setting for users

If the user has not yet saved their own display settings, the tree is sorted by **Sort order ascending**, i.e. from the lowest value. The ID and order are not displayed for the names.

The administrator can modify the default view in the **Settings → Configuration** section using the variable `webpagesTreeDefaultSettings`. Its default value is:

```json
{
  "showId": false,
  "showPriority": false,
  "showPages": false,
  "showFoldersDt": false,
  "treeWidth": 4,
  "treeSortType": "priority",
  "treeSortOrderAsc": true,
  "showRealName": false
}
```

For default ID and order display, set `showId` and `showPriority` to `true`. The value of `treeSortType` can be `priority` (sort order), `title` (name), or `createDate` (creation date). The value of `treeSortOrderAsc: true` means ascending order, `false` descending. `treeWidth` specifies the number of columns out of twelve or a fixed width in pixels, according to the options in the dialog box.

## Searching in the tree structure

The filter above the tree structure allows you to quickly search for folders by their name. The search works in the **entire tree structure**, so there is no need to open folders to search them. The search between the individual **Active** / **System** / **Deleted** tabs is separate, so in the **System** tab you will not find folders belonging to the **Deleted** tab, etc.

![](jstree-search-form.png)

After entering a value in the field, filtering is started by pressing the `Enter` key or the ![](jstree-search-button.png ":no-zoom" icon). For a better overview of where the found folder is located, we display the entire path up to the root folder. Each folder matching the search term is highlighted.

![](jstree-search-result.png)

The search is canceled by pressing the ![](jstree-search-cancel-button.png ":no-zoom") button or if you try to search for an empty string.

!>**Warning:** If you have an active search (you have just searched for a string) in one tab, the search will be canceled when you switch to another tab. This means that the search string, e.g. "blog", will be removed from the field when you switch to another tab.
