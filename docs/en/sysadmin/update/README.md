# WebJET update

The WebJET Update section is used to update WebJET versions. The left part of the screen displays a list of available WebJET versions to which your WebJET can be updated. The current version of your WebJET is marked in the list with the ![](badge.png ":no-zoom") icon.

When you click on individual versions, a list of all changes that the selected version brings will appear on the right side of the screen.

The size of each list from the update server is limited by the configuration variable `xmlImportMaxSizeMB` (default 64 MiB). If the version list exceeds the limit, the list in the administration will remain empty. If the module list exceeds it, WebJET will use the local module list when preparing the update.

![](main-page.png)

!>**Warning:** Only update WebJET if you know what you are doing. Before updating, contact your hosting provider for support. It may happen that WebJET does not start properly after the update and a server restart will be required.

If your project contains additional JAR libraries, you need to place them in the `/WEB-INF/lib-custom/` folder as well. During the update, the `/WEB-INF/lib/` folder is completely replaced, so your libraries would be deleted. This may result in the inability to run after a reboot. If this happens, copy the missing libraries to `/WEB-INF/lib/` from the backup.

## Update to a specific version

To update WebJET to a specific version, you need to select the desired version and then use the button to start the update![](submit-button.png ":no-zoom")

## Updating from a file

The option to use update from file is also supported. This option can also be selected in the left menu as ![](upload-selector.png ":no-zoom").

You will then be prompted to select and then upload a file using the ![](file-submit-button.png ":no-zoom") button. If the file is successfully uploaded, you will be prompted to start the update itself using the ![](submit-button.png ":no-zoom") button.

![](upload-page.png)

## Browser ID Optimization :id=stat-browser-migration

If historical statistics distinguish between versions of the same browser, you can merge them. In the administration, open `/admin/v9/settings/stat-browser-migration/`.

1. Click **Analyze** and review the proposed merges.
2. Click **Start / Continue**. The migration will edit historical records in the background. You can interrupt it and continue later by clicking **Pause**.
3. When finished, click **Finalize** if the button is active. Once confirmed, WebJET CMS will remove unused identifiers and keep those that are still referenced by data.

## Gradual update of nodes in a cluster

During a rolling update, the website can remain available if it is served by at least two nodes with the same task and the remaining nodes can handle the operation during the restart of one of them. The deployment is managed by the operator or their deployment tool. The load balancer routes the requests and WebJET CMS provides the status of each node. If the administration has a single node, its restart will temporarily interrupt the work of the editors even if the public website remains available.

**Verify the shared database before deployment.** WebJET CMS processes database changes of the new version at startup. We prefer backward compatible changes during development, such as adding an optional column or a column with a default value. Verify on a test copy of the database that the original version also works during migration. After migration, test reading and writing from both versions, including customer extensions. For example, if the migration renames a table that the original version still uses, or blocks writing for an extended period of time, schedule a maintenance window for the affected service.

1. Select the node you want to update. If the release changes the database, start with the node with permissions to perform migrations (typically the administration node).
2. Remove the selected node from accepting new requests.


   - If the load balancer is monitoring `/components/server_monitoring/monitor.jsp` without parameters, log in directly to the administration of the selected node. In **Settings → Configuration**, select the **All** view, set `monitorMaintenanceMode=true`, check **Set temporarily** and save the change. The value is valid only in the memory of this node. If the other checks pass, the checkpoint returns HTTP `500` with the text `UNAVAILABLE`. The load balancer will remove the node from routing based on the result. [Temporary value setting](../../admin/setup/configuration/README.md#temporary-value-setting)
   - If the node does not have administration or the load balancer does not use this control, decommission the node directly on the load balancer.

3. On the load balancer, verify that new requests are being routed to the other nodes. Wait for the pending requests to complete, then deploy the new version to the decommissioned node and start it. Verify the result of the database migrations in the startup log.
4. After the restart, the temporary setting will be lost and the node will use the configured value `monitorMaintenanceMode` (default `false`). Check `/components/server_monitoring/monitor.jsp` directly on the node without parameters. If you have reserved a time for loading the cache via `monitoringPreheatTime`, the response `TOO SHORT AFTER START` means that this time has not yet elapsed. Wait for HTTP `200` with the text `OK` and also verify a typical operation for the given node, for example, displaying a page. [Node readiness check](../monitoring/README.md#vzdalilené-monitorovanie-behu-servera)
5. With automatic routing, the load balancer re-enables the node after successful checks. If you manually disabled it, re-enable it. Verify that it is servicing requests through the load balancer before continuing with the next node. If any check fails, route requests only to functional nodes and pause the update. Reverting to the original version of the application is possible if it can work with the schema and data changes that have already been made.

When performing maintenance or restarting a node, use the same procedure without changing the version. If Tomcat only stores sessions locally, the user may need to log in again after being redirected to another node. For shared sessions, verify that both versions can load them. [Sharing user sessions between nodes](../../install/architecture.md#sharing-user-sessions-between-nodes)
