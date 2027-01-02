# History

The History tab displays published historical versions of the website and **currently in-progress (not yet published) versions**. When publishing a in-progress version, temporary/working versions of the page are deleted from the history and the published version is kept in the history.

In the **Will be published** column, you can see the publication date of the planned version. To cancel the publication, delete this version. Without permission to clean up the database, you can only delete versions scheduled for publication in the future.

If you schedule another version of the page for the same date, WebJET will cancel the original schedule and cross out its date in the **Will be published** column. For regular scheduling, you can select **Save draft version** when editing a scheduled version. The original schedule will remain in effect. The draft version will retain the start date, but will not be automatically published.

For [planned publishing with protected files](planned-publishing.md), the **Save draft** option is unavailable while editing a plan. To create a separate draft, open the current page from the page list. The original plan remains in effect.

With the **Clean up database** permission, you can also delete older published, working, or canceled planned versions directly in History. You must also have the right to edit the page. **The currently published version and versions awaiting approval cannot be deleted.**

You can filter for older versions by the **Date** column and select them individually or in bulk. The **Delete** button is only enabled if all selected rows can be deleted. Once confirmed, the versions are permanently deleted and cannot be restored or compared. The deletion is recorded in the audit trail; the content of the current page is not changed.

Pages that have the **Make page public after this date** option set will display a date in the **Will be disabled** column. At that time, the public view of the website will be disabled (the page will not be available to the public). If you need to cancel the page shutdown, you need to edit the given version and cancel the planned shutdown by saving it again.

The currently published version of the page is highlighted in bold.

The start date and end date columns display the data set in the Perex tab in the page editor.

In the case of page approval/rejection, the name of the user who approved or rejected the version is also displayed.

![](history.png)

By selecting a row and clicking on the icon, you can perform the following actions:

- <button type="button" class="editor-button editor-button--action editor-button--edit" disabled aria-label="Edit page"><i class="ti ti-pencil" aria-hidden="true"></i></button> - Edit page - the selected version is loaded from history into the editor. Allows you to republish an older version of the page.
- <button type="button" class="editor-button editor-button--action editor-button--delete" disabled aria-label="Delete"><i class="ti ti-trash" aria-hidden="true"></i></button> - Delete - removes the marked versions from history according to the permissions above. Deleting a future scheduled version will unpublish it.
- <button type="button" class="editor-button editor-button--action" disabled aria-label="Show page"><i class="ti ti-eye" aria-hidden="true"></i></button> - Show page - displays the selected web page from history. Please note that the text of the page is stored in the history, if the template is changed (e.g. in the footer of the page) this will not be reflected when displayed.
- <button type="button" class="editor-button editor-button--action" disabled aria-label="Compare page"><i class="ti ti-git-compare" aria-hidden="true"></i></button> - Compare page - a new window will appear, divided into two parts with the content of the current and new versions of the page. Both parts are synchronized with each other, so they move simultaneously when you view the content. In the comparison window, you also have the option to highlight changes in the saved version from history compared to the current published version of the web page. This operation is performed by clicking the "Highlight differences" link at the top of the window.
