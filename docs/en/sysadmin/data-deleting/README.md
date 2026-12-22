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
- **Page History** – the period refers to the date the version was created. Cleaning will permanently remove older published versions, **draft versions**, and versions with a canceled publishing schedule.
  - Both when calculating the number and when deleting, currently published versions, planned versions, and versions awaiting approval are omitted.
  - A scheduled version remains protected after the deadline while it is waiting to be published. To cancel the schedule, delete the specific version in the [History](../../redactor/webpages/history.md) tab in the page editor.
- **Server Monitoring**: Deletes recorded server monitoring data, such as performance metrics and logs.
- **Audit**: Deletes audit logs that monitor user activities and system events, only selected log types can be deleted.
- **Website Recycle Bin**: Allows you to permanently delete Websites in the Recycle Bin and Website Folders in the Recycle Bin. The deletion is permanent and the deleted items can no longer be restored from the Recycle Bin. Automatic deletion can also be set in the [GDPR / Data Deletion] application (../../redactor/apps/gdpr/data-deleting.md).
  - The **Websites in Trash** item deletes pages in the trash that were created in the selected period.
  - The **Website Folders in Trash** item deletes:
    - old folders in the trash that were created in the selected period, including subfolders and pages within them
    - folders in the trash that are empty, or those that remain empty after deleting old pages and folders in them

With each deletion, an optimization of the given database table is also performed to physically free up disk space and optimize the order of records in the database table.

![](database-delete.png)

## Persistent cache objects

In this section you can view and delete text data stored in the Persistent Cache. The data remains in the database even after a server restart. The application can retrieve it from an external URL using the `downloadUrl(String url, int cacheInMinutes)` method. [PersistentCacheDB](../../../../src/main/java/sk/iway/iwcm/system/cache/PersistentCacheDB.java)

The first time a URL is called without a cached entry, the method downloads the content in the same thread. The calling application waits for a response from the external service. Subsequent calls can use the stored text even after the `cacheInMinutes` interval has elapsed. Background refresh is handled by a scheduled task `sk.iway.iwcm.system.cache.PersistentCacheDB`, which updates entries with an expired refresh date when it runs. Its schedule and launch node can be found in [automated tasks](../../admin/settings/cronjob/README.md).

![](persistent-cache-objects.png)
