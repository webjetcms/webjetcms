# Automated tasks

In **Settings → Automated Tasks** you can schedule both the built-in WebJET CMS task and your own batch operation for a customer project. The scheduler will run the task on the server at the specified time without the user having to have the page open.

![](dataTable.png)

In the record editor window, you can set:

- **Task Name** - Enter a task name that describes what the task does (your own name).
- **Task** - enter the full name of the Java class, including the package. The scheduler will call its method `public static void main(String[] args)`. Deploy your custom class as part of the application on the nodes where it is to run. An example of a built-in task is [sk.iway.iwcm.system.cron.DownloadURL](../../../../../src/main/java/sk/iway/iwcm/system/cron/DownloadURL.java).
- **Task parameters** - parameters passed for the specified task separated by the `|` character. In the case of task `DownloadURL`, the parameters are:
  - `URL-adresa|[fromEmail]|[toEmail]|[subject]`
  - The mandatory parameter **URL-address** must be the complete address including `http://`.
  - Optional parameters `fromEmail,toEmail,subject` allow the page to be sent to the specified email address (for review) after downloading.
- **Year, day of the month, day of the week, month, hour, minute, second** - time interval when the specified task should be performed. Possible values ​​are, for example:
  - `*` - ​​will always be executed.
  - `*/10` - ​​every 10 (or other specified number).
  - `20` - ​​when the given type has the value 20.
  - `3-5` - ​​3rd, 4th and 5th time units. It is counted from zero, so each second can be written as a range of 0-59.
  - For example, if you want to trigger an event every 10 minutes, enter the character `*` everywhere and enter `*/10` in the **Minutes** field.
- **Run after startup** - Determines whether the task should be run automatically after WebJET starts (e.g. for data updates).
- **Enabled** - Specifies whether the task is currently enabled or disabled. If enabled, it will run according to the specified schedule. If disabled, it will not run at all.
- **Audited** - Specifies whether task execution records are recorded in an audit. This option is useful for tracking and auditing task execution.
- **Runs on node** - Specifies which node or server the task should run on if you are working in a multi-node cluster environment. A value of `all` will run the task on all nodes, `all-admin` will run the task only on nodes in full configuration, and `all-public` will run the task only on public node (non-admin) nodes.

![](editor.png)

## Manual start

After selecting one or more tasks, you can manually start them using the buttons in the toolbar:

- the play button starts the task on the current node,
- the server button will run the task according to the **Running on node** value. The value `all` will run it on all nodes, `all-admin` on administrative nodes, `all-public` on public nodes, and a specific name will run it only on the specified node.

The remote execution request is transmitted through the cluster and is executed at the latest at the next check set by the configuration variable `clusterRefreshTimeout`. Outside of cluster mode, the task is executed locally.

Changes to task timing are applied immediately, but tasks that have already started will continue to run until they finish.

### Merging historical clicks

In **Settings → Automated Tasks**, add a task with the class `sk.iway.iwcm.stat.heat_map.HeatMapAggregationCronJob`. To process only October 2025, enter `year=2025|month=10` (or `2025_10` or `2025|10`) in the **Task Parameters** field. Save the task, mark it in the list, and run it with the play button.

Without parameters, the task selects all completed months. The scheduler will also process a field containing only spaces or only separators `|` in this way. The task will process a month no earlier than 24 hours after its end, so that browsers have time to send the last clicks. For regular processing, set the day of the month to `3`, the hour to `2`, the minute and second to `0`, and the other time fields to `*`.

The task counts clicks from the same day, domain, and page in a single map cell. The cell size is determined by the configuration variable `statHeatMapCellSize`: the default value `5` means 5 × 5 CSS pixels, `4` means 4 × 4, and `10` means 10 × 10. Valid values are 1 to 1024; if invalid, 4 is used. The same size is also used for map rendering. The change will be applied the next time the task is run and the map is loaded without restarting the server. An already running task will finish processing with the original size.

The task will preserve the breakdown by coordinate mode, layout width, and actual window width. This will reduce the number of rows in the database and the map will still show all counted clicks. A larger cell will allow more rows to be merged, but will reduce location accuracy. Reducing the cell size will not restore the coordinates of clicks that have already been merged. You can find the result for each processed table in the server log.

When upgrading WebJET, existing monthly click tables in MySQL/MariaDB with MyISAM storage are converted to InnoDB. This allows the merge to use transactions even on older tables. The task does not check transaction support in advance; any database error is logged in the server log.

If you are using `statTableCreateProcedureName`, modify your custom procedure to create a column `count` with a default value of one in the new monthly tables. To quickly find rows when merging, add an index on `stat_click_id`. If `stat_click_id` is the primary key or the first column of an index without a filter, no additional index is needed. See [Oracle procedure example](../../../install/config/ro-user.md#oracle).

## Standard tasks

[sk.iway.iwcm.system.cron.Echo](../../../../../src/main/java/sk/iway/iwcm/system/cron/Echo.java) - Diagnostic task - prints its first parameter to the console.

**Parameters:**

1. The text you want to print.

[sk.iway.iwcm.system.cron.DownloadURL](../../../../../src/main/java/sk/iway/iwcm/system/cron/DownloadURL.java) - Downloads the specified URL and sends it to email.

**Parameters:**

1. URL, including the `http://` prefix, e.g. `https://www.interway.sk/`.
2. Sender's email.
3. Recipient (possibly multiple, separated by a comma).
4. Subject of the report.

[sk.iway.iwcm.system.cron.SqlBatchRunner](../../../../../src/main/java/sk/iway/iwcm/system/cron/SqlBatchRunner.java) - Runs SQL commands specified as parameters.

**Parameters:**

SQL commands, separated by the `|` character.

[sk.iway.iwcm.filebrowser.UnusedFilesCleaner](../../../../../src/main/java/sk/iway/iwcm/filebrowser/UnusedFilesCleaner.java) - Examines the specified directory (file) for indexed files that are no longer referenced by any page, and unpublishes such files. Such unused files could be displayed in search results. Automatic cleaning is only relevant for automatic indexing, which is enabled by the configuration variable `fileIndexerIndexAllFiles`.

**Parameters:**

1. Directory to scan, e.g.: `/files`.
2. Email to which notification of deleted files will be sent.
3. `true/false` value. If the value is set to `true`, the pages will be unpublished. If `false`, only a notification will be sent.

[sk.iway.iwcm.doc.GroupPublisher](../../../../../src/main/java/sk/iway/iwcm/doc/GroupPublisher.java) - Publishes scheduled changes to website folders.

**Parameters:**

- No.

[sk.iway.iwcm.calendar.CalendarDB](../../../../../src/main/java/sk/iway/iwcm/calendar/CalendarDB.java) - Sends email notifications about upcoming events in the event calendar.

**Parameters:**

- No.

[sk.iway.iwcm.components.seo.SeoManager](../../../../../src/main/java/sk/iway/iwcm/components/seo/SeoManager.java) - Determines the page's ranking in search engines by keywords.

**Parameters:**

- No.

[sk.iway.iwcm.system.monitoring.MonitoringManager](../../../../../src/main/java/sk/iway/iwcm/system/monitoring/MonitoringManager.java) - Stores data for server monitoring.

**Parameters:**

- No.

[sk.iway.iwcm.stat.StatWriteBuffer](../../../../../src/main/java/sk/iway/iwcm/stat/StatWriteBuffer.java) - Website traffic statistics data is collected in memory. When this class is run, the memory is cleared and written to the database.

**Parameters:**

- No.

[sk.iway.iwcm.stat.heat_map.HeatMapCleaner](../../../../../src/main/java/sk/iway/iwcm/stat/heat_map/HeatMapCleaner.java) - Deletes generated images of click heat maps in statistics.

**Parameters:**

- No.

[sk.iway.iwcm.system.ConfPreparedPublisher](../../../../../src/main/java/sk/iway/iwcm/system/ConfPreparedPublisher.java) - Publishes scheduled changes to configuration variables.

**Parameters:**

- No.

[sk.iway.iwcm.components.file_archiv.FileArchivatorInsertLater](../../../../../src/main/java/sk/iway/iwcm/components/file_archiv/FileArchivatorInsertLater.java) - Publishes scheduled changes to the file archive.

**Parameters:**

- No.

[sk.iway.iwcm.components.ai.rest.AiTokenUsageReset](../../../../../src/main/java/sk/iway/iwcm/components/ai/rest/AiTokenUsageReset.java) - Resets the counter of used tokens of all AI assistants in all domains. It preserves the set limits and historical statistics. The update adds a daily reset at midnight on the administrator nodes. You can change the timing according to [AI assistant limit settings](../../../redactor/ai/settings/README.md#automatic-reset-tokens).

**Parameters:**

- No.
