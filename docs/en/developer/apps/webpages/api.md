# Websites - API

Saving and editing web pages is a complex process. The classes in the ```sk.iway.iwcm.editor``` package are divided as follows:

- [facade.EditorFacade](../../../../javadoc/sk/iway/iwcm/editor/facade/EditorFacade.html) - the main class covering the complexity of loading and saving a web page. By default, there is no reason to use anything other than this class for work.
- [rest.WebpagesRestController](../../../../javadoc/sk/iway/iwcm/editor/rest/WebpagesRestController.html) - rest interface for loading the web pages table and editing it.
- [service.ApproveService](../../../../javadoc/sk/iway/iwcm/editor/service/ApproveService.html) - services related to website approval.
- [service.EditorService](../../../../javadoc/sk/iway/iwcm/editor/service/EditorService.html) - service for storing web pages (table ```documents``` and ```documents_history```).
- [service.MediaService](../../../../javadoc/sk/iway/iwcm/editor/service/MediaService.html) - service for storing media of a newly created page. Since the page does not yet have an assigned ```doc_id``` value, the media is stored in the database with the value ```-user_id```.
- [service.MultigroupService](../../../../javadoc/sk/iway/iwcm/editor/service/MultigroupService.html) - service for web pages stored in multiple directories.
- [service.WebpagesService](../../../../javadoc/sk/iway/iwcm/editor/service/WebpagesService.html) - service for the list of pages in the data table.
- [util.EditorUtils](../../../../javadoc/sk/iway/iwcm/editor/util/EditorUtils.html) - additional methods for the editor.

If you need to edit the page in your code, use only the ```EditorFacade``` class to get an existing/new ```DocDetails``` object by calling ```getDocForEditor(int docId, int historyId, int groupId)```, or to save the changes by calling ```save(DocDetails entity)```.

To quickly create a new page, you can use the ```EditorFacade.createEmptyWebPage(GroupDetails group, String title, boolean available)``` method. If the ```title``` value is empty, the directory name will be used as the page name. The ```available``` attribute determines whether the page should be immediately available for viewing after creation or not.

## Deleting unused page files

File cleanup is available only when you can permanently delete a page from the Trash without another user’s approval. You need access to the page, the `pageSave`, `deletePage` and `menuFbrowser` permissions, and write access to the relevant folder.

For each page selected for cleanup, set `editorFields.deleteUnusedPageFiles=true` and copy the `files` array from the [preview](../docmirroring.md#preview-mirrored-items-before-deleting) with the matching `docId` into `editorFields.previewedPageFiles`.

This `POST /admin/rest/web-pages/editor` request deletes both pages and requests file cleanup only for page `17`.

```json
{
  "action": "remove",
  "data": {
    "17": {
      "editorFields": {
        "deleteUnusedPageFiles": true,
        "previewedPageFiles": ["/files/news/guide.pdf"]
      }
    },
    "18": {}
  }
}
```

For `DELETE /admin/rest/web-pages/{id}`, send the object containing `editorFields` directly in the request body. With cleanup enabled, an empty array `[]` keeps all files. **If you omit `previewedPageFiles` or pass `null`, the server may also delete unused files uploaded after the preview.**

`PageMediaCleanup` identifies eligible files again, limits them to the submitted list if present and rechecks usage before deletion. If the batch stops early, cleanup covers only pages already deleted. Check `notify` even on error for the cleanup summary and the IDs of completed deletions.
