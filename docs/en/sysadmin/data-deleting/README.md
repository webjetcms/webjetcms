# Database cleaning

The **Database Cleanup** application allows you to remove unnecessary data from your database, which can improve server performance and free up disk space.
You can find this tool in the **Settings** section under **Database Cleanup**.

## Cache objects

Displays a list of objects stored in the application cache and allows them to be deleted individually, which can reduce memory consumption or refresh data in the server cache. By clicking on the name, it is possible to view the content of the record for selected data types. The [Cache](../../../../src/main/java/sk/iway/iwcm/Cache.java) object is used for work

![](cache-objects.png)

## Database records

Deleting data from selected database tables, deletion is possible from the following groups:

- **Statistics**: Removes statistical data. Deleting older data can significantly improve server performance, but you will lose information about website traffic for the selected period.
- **Emails**: Allows you to delete emails sent from the Bulk Email application and emails sent with a time delay (or emails sent within a multi-node cluster).
- **Page History**: Deletes recorded historical versions of web pages, which are saved each time a web page is published. They are displayed in the History tab when editing a web page. Deleting does not affect the currently displayed pages, historical versions are deleted.
- **Server Monitoring**: Deletes recorded server monitoring data, such as performance metrics and logs.
- **Audit**: Deletes audit logs that monitor user activities and system events, only selected log types can be deleted.
- **Webpages Trash** permanently deletes pages and folders from the Trash. You can also schedule deletion in [GDPR / Data Deletion](../../redactor/apps/gdpr/data-deleting.md).
  - **Webpages in Trash** deletes pages created in the selected period and keeps their files.
  - **Webpages Folders in Trash** deletes
    - old folders in the trash that were created in the selected period, including subfolders and pages within them
    - folders in the trash that are empty, or those that remain empty after deleting old pages and folders in them

!> When you manually delete an entire folder with `editorDeleteUnusedPageFilesDefault` set to its default value of `true`, WebJET also deletes [unused page files](../../redactor/webpages/README.md#deleting-page-files) in that folder and its subfolders without a separate confirmation. This requires permission to delete folders, access to the file manager and write access to the relevant folders. With `false`, WebJET keeps all files.

With each deletion, an optimization of the given database table is also performed to physically free up disk space and optimize the order of records in the database table.

![](database-delete.png)

## Persistent cache objects

In this section you can view and delete text data stored in the Persistent Cache. The data remains in the database even after a server restart. The application can retrieve it from an external URL using the `downloadUrl(String url, int cacheInMinutes)` method. [PersistentCacheDB](../../../../src/main/java/sk/iway/iwcm/system/cache/PersistentCacheDB.java)

The first time a URL is called without a cached entry, the method downloads the content in the same thread. The calling application waits for a response from the external service. Subsequent calls can use the stored text even after the `cacheInMinutes` interval has elapsed. Background refresh is handled by a scheduled task `sk.iway.iwcm.system.cache.PersistentCacheDB`, which updates entries with an expired refresh date when it runs. Its schedule and launch node can be found in [automated tasks](../../admin/settings/cronjob/README.md).

![](persistent-cache-objects.png)
