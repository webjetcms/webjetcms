# Server monitoring

## Internal monitoring

In the administration, open **Overview → Server Monitoring → Current Values**. You can monitor CPU, memory, and database connection usage even when history logging and performance measurements are disabled.

![](actual.png)

The top section shows free disk space and continuously updated graphs of memory usage and CPU load. The data update interval can be changed using the selection box in the toolbar.

### General information

The section contains basic operational information about the WebJET CMS and application server. It displays the WebJET CMS version, license validity, current time, server startup date and uptime, network addresses, server language and country, number of processors, and the name of the current cluster node.

### Information about the software on the server

The section summarizes the versions and names of the software components used on the server. It includes information about the Java Runtime and JVM, Java version and vendor, Spring Core, Spring Data, and Spring Security versions, the application server name, and the operating system name and version.

### Database connections

This section displays the current state of the database connection stack. It lists the total number of connections and the numbers of active, idle, and pending connections, along with the type of database server being used.

### Memory

The section provides an overview of the memory allocated to the JVM, including total, free, used, and maximum memory. It also shows the number of cache entries and the number of open user sessions; in cluster mode, sessions are also broken down by node.

### Character encoding

In the **Current Values** section, the **Character Encoding** section is displayed with the HTTP response settings, JVM, and locale of the running application server process. The displayed values ​​come directly from the process in which WebJET CMS is running, so they may differ from the values ​​in the user's interactive terminal.

The following values ​​are recommended for correct processing of diacritics in file content and names:

| Value | Meaning | Recommended value |
| --- | --- | --- |
| `HTTP Response Encoding` | HTTP response encoding set in WebJET CMS. | `utf-8` |
| `file.encoding` | The default JVM encoding for operations that do not have an encoding specified explicitly. | `UTF-8` |
| `native.encoding` | Native operating system encoding detected when the JVM starts. | `UTF-8` |
| `sun.jnu.encoding` | The encoding used by the JVM when communicating with the operating system, for example for file names. | `UTF-8` |
| `LANG` | Default locale of the application server process. | UTF-8 locale, for example `C.UTF-8` or `sk_SK.UTF-8` |
| `LC_ALL` | Optional locale override for all categories. | Empty value or UTF-8 locale |
| `LC_CTYPE` | Optional locale override for character processing. | Empty value or UTF-8 locale |

The case of the encoding designation is not important, the values ​​`utf-8` and `UTF-8` are equivalent. The empty values ​​`LC_ALL` and `LC_CTYPE` are correct if `LANG` contains a UTF-8 locale. If any of these variables are set, they must not override `LANG` with a locale value that does not support UTF-8. The value `sun.jnu.encoding` is especially important when diagnosing filenames.

### Recorded values

To compare the load of nodes over time, set `serverMonitoringEnable=true` (default `false`). By default, the scheduled task writes the node name, measurement time, CPU usage, JVM memory status, number of active and free database connections, number of sessions and cache entries to the table `monitoring` every 30 seconds. The records remain in the database even after the node is restarted. For a one-time overview, you can [export the data from the table to Excel](../../redactor/datatables/export-import.md#export-data).

Selecting a period above the charts or in the date column updates both the charts and the table. An end time of `00:00` includes the entire final day. Use the other table filters to narrow the results by record ID, node name, or a range of measured values.

The charts use up to the latest 999,999 readings in the selected period. For periods of at least six days, they show the highest value of each metric per node and time interval. The table and Excel export retain the individual readings.

![](historical.png)

### Page, application, and SQL query times

Timekeeping is disabled by default. In **Settings → Configuration** set `serverMonitoringEnablePerformance=true`. You can then compare this data for the selected node in the administration.

| Card | What you can watch |
| --- | --- |
| **WEBSITE** | Number of views and server processing time by URL. You can see the average, shortest, longest and total time. |
| **Applications** | Number and execution times of embedded applications and number of uses of cached results. |
| **SQL queries** | For monitored JDBC queries, you can see the SQL text, number of executions, average, shortest, longest and total time. If you want to include queries via JPA, additionally enable `serverMonitoringEnableJPA=true` (default `false`) and restart the application server. |

Detailed measurement increases the server load, especially the memory consumption when profiling JPA. The statistics of these three tabs are collected in the memory of each node. They are recalculated after a restart or reset. In a cluster, you can also request data from another node in the administration. [Node selection and data refresh](nodes-logic.md)

## Operational metrics for central supervision

An external tool can read metrics in JSON format regularly via the administrative REST API. For technical metrics, use an account with **Control Panel - Server Monitoring** permission (`cmp_server_monitoring`). The collection tool can log in with the API key of this account. [API Key Setup](../../custom-apps/spring/api-auth.md)

| Data | Requirement | Range |
| --- | --- | --- |
| Current use of funds | `GET /admin/rest/monitoring/actual` | The current status of the addressed node, including CPU, JVM memory, disk, and database connections. |
| Funding history | `GET /admin/rest/monitoring/all` | Saved samples of individual nodes. New samples are added when `serverMonitoringEnable` is enabled. |
| Site, application, and SQL times | `GET /admin/rest/monitoring-node/all?showType=documents` | The `showType` parameter specifies the measurement group. Use `documents` for pages, `components` for applications, or `sql` for queries. Without the `selectedNode` parameter, you get data from the node being accessed. |

Business metrics are provided by the respective applications. For example, in e-commerce, an account with rights `cmp_basket` through `GET /admin/rest/eshop/stats` can read the number of orders and sales for a selected period and domain. [E-commerce statistics](../../redactor/apps/eshop/stats/README.md)

For central monitoring, select metrics based on what is critical to your service, such as memory usage, order page execution time, and number of orders received. Set the collection interval, time series storage, and alert thresholds in the monitoring tool. For Prometheus or another platform that requires its own metric format, you need to configure JSON conversion or add an exporter. Enabling measurement itself does not send data to an external platform.

For Azure Application Insights, you can enable a Java agent on each node. The agent sends application logs, HTTP request data, and JVM metrics directly from Tomcat. [Set up the agent and collect business metrics in Azure](../../install/azure.md#central-logging-and-metrics-in-azure-application-insights)

`/components/server_monitoring/monitor.jsp` is used to check readiness. It returns the node status and, in case of an error, the reason. From an allowed IP address, a diagnostic HTML dump of memory, sessions, and database connections can also be displayed at `/admin/mem.jsp`.

## Remote server monitoring

Set up checks for each application node separately. Choose the check method based on what the probe should verify.

| Purpose of control | Recommended probe | What does success mean? |
| --- | --- | --- |
| Basic application server availability (*liveness*) | TCP connection directly to Tomcat port | The Tomcat port accepts connections. The probe does not require database access. |
| WebJET CMS readiness to receive requests (*readiness*) | `GET /components/server_monitoring/monitor.jsp` without parameters | The configured time has passed since the start and the node has passed the application checks listed below. Use this URL on the load balancer. |
| External application monitoring, such as [Nagios](http://www.nagios.org) or [Zabbix](https://www.zabbix.com) | `GET /components/server_monitoring/monitor.jsp?nagios=1` | The node passed the same application checks. The presence of the `nagios` parameter only skips the wait after startup. |

On success, the checkpoint in both HTTP modes returns `200` with the text `OK`. On failure, it returns HTTP `500` and the reason for the first failed check. For example, during maintenance, Tomcat may be accepting connections and both HTTP modes return `500`. Use the result of the readiness check to [remove a node from routing](../../install/architecture.md#node-readiness-and-routing-upon-failure). Bind the automatic restart to a separate process-running or port-availability check.

**Allowed IP addresses** in `serverMonitoringEnableIPs` apply to `monitor.jsp` and `/admin/mem.jsp`. Allow the source IP address of the probe as seen by WebJET. If access is denied, `monitor.jsp` returns HTTP `403`. Debug URL parameters have a separate list `serverDebugEnableIPs`. The `/admin/meminfo.jsp` page requires an administrator login with **Server Monitoring** permission. Verify the range of allowed addresses according to [security testing guidelines](../pentests/README.md#access-to-server-monitoring).

The checkpoint evaluates these conditions in the order listed.

- **WebJET CMS initialization.** Until WebJET CMS completes initialization, it returns `NOT INITIALISED` in both modes.
- **Time after startup.** For example, with `monitoringPreheatTime=60`, the load balancer will receive an HTTP `500` with the text `TOO SHORT AFTER START` within the first minute after startup, if WebJET CMS has already completed initialization. A supervisor with `?nagios=1` may receive an HTTP `200` at the same time, if the other checks pass. With the default value `0`, there is no additional wait after startup.
- **Database Availability** – the check reads the page name with ID `monitorTestDocId` from the table `documents`. If the value is `-1`, it uses ID `1`, if the value is `0`, it skips the database check. If the page is not found or has an empty name, it returns the text `DEFAULT DOC NOT FOUND`.
- **Template availability.** The node must have at least three templates loaded. Otherwise it returns `NOT ENOUGHT TEMPLATES`.
- **Write statistics.** If the number of records waiting to be written exceeds `statBufferSuspicionThreshold` (default `1000`), the node returns `STAT BUFFER SUSPICION`. This may be due to a slow database write or a problem with a background task.
- **Service mode.** If you set `monitorMaintenanceMode=true`, the checkpoint returns `UNAVAILABLE`.

If an exception occurs during the check, the response contains `EXCEPTION:` and the exception message.

## Configuration variables

- ```serverMonitoringEnable``` - ​​if set to ```true```, it starts monitoring the server every 30 seconds and writes these values ​​to the `monitoring` table
- `appendQueryStringWhenMonitoringDocuments` - ​​when measuring pages, distinguish URLs also by request parameters after the `?` character.
- ```monitorTestDocId``` - ​​ID of the page whose database connection (getting the name) is being tested in the `/components/server_monitoring/monitor.jsp` component that can be tested by the supervisory SW (default value: 1)
- ```serverMonitoringEnablePerformance``` - ​​if set to `true`, it starts monitoring the speed of SQL queries, websites and applications (default value: false)
- ```serverMonitoringEnableJPA``` - ​​if set to `true`, it starts monitoring the execution speed of SQL queries for JPA, but it results in an increase in the load on the server memory (default value: false)
- `serverMonitoringEnableIPs` - ​​Comma-separated source IP addresses and prefixes for monitoring sites. The full IPv4 or IPv6 address is matched exactly as it is seen by WebJET. For example, `192.168.1.5` allows one server and `192.168.` allows the entire range. The default list includes local and public IP addresses as well as private ranges. An empty list will deny all addresses. The current setting value is used on each request.
- `monitoringPreheatTime` – the number of seconds after WebJET CMS startup that the load balancer should wait to put the node into operation. If the project loads data into the cache or runs background tasks after startup, set the interval according to the time it takes to do so. With this check, `monitor.jsp` only monitors the interval. The application or deployment procedure provides cache preloading and eventual verification of its completion. The default value is `0` seconds. The `?nagios=1` parameter skips only this time check.
- ```monitoringEnableCountUsersOnAllNodes``` - ​​If public cluster nodes do not have the ability to write to the `_conf_/webjet_conf` table, set it to the value `false`. The total number `sessions` will then only be available as a sum of individual records in the server monitoring.
