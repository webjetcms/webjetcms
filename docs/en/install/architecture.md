# WebJET CMS Architecture

WebJET CMS is a modular web application written in Java. The editor manages the content in the administration, the visitor views the published pages. Both parts use a common core and a relational database. They can run on a single application server or on separate nodes.

## Logical architecture

The diagram shows the layers of WebJET CMS from bottom to top. The application server runs on the Java platform. The CMS core uses a database and shared libraries to process content. Its services are used by applications on the public web and by editor tools in the administration.

![Logical layers of WebJET CMS from the operating system, JVM and Tomcat through the database, frameworks and core services to applications and administration](logical-architecture.png ":size=540")

### Application server and technologies

WebJET CMS can be run on both Linux and Windows Server. The application is deployed as a WAR archive on Apache Tomcat 11 with OpenJDK 17. Tomcat provides Jakarta Servlet 6.1 for handling web requests and Jakarta Pages (JSP) 4.0 for rendering templates. WebJET CMS uses the Jakarta Mail interface (in the Java Mail schema) with the Eclipse Angus implementation to send emails. It writes operational logs via SLF4J and Logback.

### Database

Site content and history, user accounts, and configuration are stored in a relational database. WebJET CMS supports MariaDB, MySQL, Microsoft SQL Server, Oracle, and PostgreSQL. Supported versions are listed in [server requirements](setup/README.md#basic-server-requirements). Spring Data JPA repositories use EclipseLink to map Java objects to database records. Parts of the core also perform direct SQL queries over JDBC.

### Frameworks and core services

WebJET CMS uses Spring Framework 7. In applications built on Spring MVC, a controller receives the request. The result can be rendered by a Thymeleaf or JSP template. Via REST, the server can send data directly to the browser, for example to an editable DataTables table in the administration. Access to protected REST services is controlled by Spring Security together with [WebJET CMS permissions](../custom-apps/spring/rest-url.md). For more examples, see the [Frameworks used](../developer/frameworks/README.md) chapter.

When a visitor opens a page, the core looks it up by domain and URL, authenticates access, and compiles HTML from published content, the project template, and embedded applications. The core also checks uploaded files, logs events to [audit](../sysadmin/audit/README.md), and runs [scheduled tasks](../admin/settings/cronjob/README.md). The administrator can track both page generation time and SQL query execution time in [server monitoring](../sysadmin/monitoring/README.md).

### Applications and administration

Applications supplement the public website with, for example, news, a photo gallery, a form or a search. For [full-text search](../redactor/apps/search/README.md), the application can search the Apache Lucene index. The developer can add a [custom application](../custom-apps/spring-mvc/README.md) to a customer project, make it available to the editor in the editor and add a screen for managing its data.

In the administration, the editor creates a page in the editor or in the Page Builder tool and inserts applications into it. The editor communicates with the server via REST. When saving, the server verifies the editor's permissions. Depending on the selected action and settings, the page is saved as a draft version, sent for [approval](../redactor/webpages/approve/README.md) or published. Publishing can also be scheduled for a specific time.

## Deployment on a single server and in a cluster

### Single Node – deployment with one application node

In the simplest deployment, WebJET CMS runs on a single application server in `full` mode. It displays published pages to visitors and provides administration to editors. When it is down, the public website and administration are temporarily unavailable.

![One WebJET CMS application server in the DMZ between two firewalls. The internal network contains the database, SMTP server, administrator workstation, and integration interfaces.](single-node-deployment.png ":size=515")

In the example shown, requests from the Internet come to the application server in the DMZ. It stores the content in a database on the internal network and sends emails via [SMTP server](config/README.md#sending-emails). The administrator accesses the administration from the internal network. WebJET can use integration interfaces to communicate with other internal systems.

### Cluster – public website and administration department

In this deployment, only the presentation part is accessible from the Internet in a separate network zone (DMZ). Editors open the administration from the internal network. Public access to it is blocked by routing and firewall rules.

![WebJET CMS network department. Visitors access public nodes in the DMZ via a load balancer. Editors access the administration node from the internal network.](network-architecture.png)

| Zone | Deployed archive and node role |
| --- | --- |
| Presentation part (DMZ) | A public WAR without an administration part (node ​​type `public`) is deployed on the `app1` and `app2` nodes. A load balancer (`NLB`) distributes visitor requests between them. |
| Internal network | A full WAR with administration is deployed on the `cms` node (node ​​type `full`). Editors connect directly to this node, where they edit and publish content. |

When [building a distribution](versions.md#starting-and-creating-a-distribution) separate repositories can be created for both zones. For example, in a `basecms` project with Spring Boot, task `buildAllArtifacts` creates a public repository `basecms-public.war` and a full repository `basecms-plain.war` for an external Tomcat.

When an editor publishes a page, the internal node writes the change to the shared database. Public nodes read the published content through a database connection allowed on the internal firewall. Nodes exchange cache refresh notifications with each other through the `cluster_refresher` table.

Node and ingress proxy settings are described in [Cluster Configuration](config/README.md#cluster) and [Load Balancer Setup](../sysadmin/pentests/README.md#load-balancer-setup). Database permissions for a public node can be [restricted based on which tables it uses](config/ro-user.md).

#### Node readiness and failover routing

For **basic availability** (*liveness*), set up a TCP probe on the Tomcat port on each node in the infrastructure. A successful connection confirms that the application server is accepting connections on the given port. **WebJET CMS** readiness to receive requests (*readiness*) verifies HTTP health check `GET /components/server_monitoring/monitor.jsp` without parameters. After the set time from start and successful application checks, it returns HTTP `200` with the text `OK`. If the check fails or in service mode, it returns HTTP `500`. The `?nagios=1` variant for external supervision only skips the wait after start. [Node checks and allowed probe IP addresses](../sysadmin/monitoring/README.md#vzdalilené-monitorovanie-behu-servera)

In the cluster, configure an external load balancer to periodically call a checkpoint directly on each node. If a node repeatedly returns an error or does not respond in a timely manner, the **load balancer drops it from routing** and sends new requests to other ready nodes. After successful checks, it can be re-enrolled. The interval, timeout, and number of checks for dropout and re-enrollment are determined by the load balancer configuration.

This deployment allows new requests to be served in the event of a local failure of one application node, as long as at least one other node with the same task is available. A failure of the shared database can affect all nodes. Its availability therefore also depends on the redundancy of the database layer.

#### Planned outages

During scheduled maintenance or deployment of a new version, nodes can be upgraded one at a time. While you restart one node, requests are served by other nodes with the same task. The upgrade can be completed without service interruption if these nodes have sufficient capacity and both the original and new versions can work with a common database during the deployment. [Gradual upgrade of nodes in a cluster](../sysadmin/update/README.md#gradual-upgrade-of-nodes-in-a-cluster)

### GEO Cluster – deployment in two data centers

In this example of a fault-tolerant deployment, both ingress and egress services are duplicated in the primary data center (DC1). A second data center (DC2) stores copies of the data for recovery in the event of a site-wide outage.

![DC1 with pairs of load balancers, cache servers, database and file servers, and multiple application nodes. DC2 has a database and file replica.](fault-tolerant-deployment.png)

**High availability in DC1.** Visitor requests go through the firewall to a pair of load balancers (LB1 and LB2). Behind them are two cache servers. These can, for example, send an image from the cache. Requests that require processing in WebJET CMS are directed to application nodes marked `app`. Their number is selected according to the load. [Routing in case of application node failure](#node-availability-and-routing-in-case-of-failure)

The data layer consists of pairs of database servers DB1 and DB2 and file servers FS01 and FS02. The database stores, for example, published pages, while the file servers make images and attachments uploaded by the application node available. Data replication and failover are provided by the selected database and storage infrastructure.

**Disaster recovery in case of DC1 failure.** Database data on DB3 and files on FS32 are replicated to an external data center. The diagram in DC2 shows the data layer. To restore the website after a DC1 failure, you must also have an application environment ready with access to both replicas and a way to redirect visitors to it. The recovery time depends on the switchover procedure and the timeliness of the restored data depends on the replication method.

### Sharing static files between nodes

Cluster nodes can share uploaded images and files over a network file system (such as NFS), over a shared database (IWFS), or over S3-compatible object storage.

#### NFS – Network File System

WebJET CMS stores uploaded files on disk by default. In a cluster, connect all nodes that use the files to the same network file system. When an editor uploads an image via the administration node, every public node can retrieve it from the same location.

On all nodes, set `enableStaticFilesExternalDir=true` and in the variable `cloudStaticFilesDir`, enter the path to the mounted storage with a trailing slash, for example `/mnt/cluster/static-files/`. This setting will also separate [application data](#domain-data-separation) by domain, including file history records.

When managing multiple domains (`multiDomainEnabled=true`), each domain has its own folders `/files` and `/images`. The folder `/shared` is shared between the domains. For domains `www.example.org` and `www.example.net`, the default disk layout looks like this.

```text
/mnt/cluster/static-files/
├── WEB-INF/
│   └── tmp/
│       └── sync-export/
├── example.org/
│   ├── WEB-INF/
│   │   └── libfilehistory/
│   ├── files/
│   └── images/
├── example.net/
│   ├── WEB-INF/
│   │   └── libfilehistory/
│   ├── files/
│   └── images/
└── shared/
    └── shared/
        └── cennik.pdf
```

So, on both domains there can be a different logo under URL `/images/logo.png`. URL `/shared/cennik.pdf` on both domains accesses the same file. The first `shared` in the disk path indicates the shared domain space, the second corresponds to the folder `/shared` in the URL.

With versioning enabled (`iwfs_useVersioning=true`) and the default `fileHistoryPath`, each domain has its own [file history](../redactor/files/fbrowser/README.md#file-history) in `WEB-INF/libfilehistory/`. When backing up a domain, include this folder.

When managing multiple domains, the background task must also determine the domain before writing the file. If the domain is missing, WebJET CMS will not save the historical version to external storage and will log an error.

By default `syncExportStorageDir=auto`, all nodes and domains use a common directory `WEB-INF/tmp/sync-export/` directly under the global `cloudStaticFilesDir`. Do not expose this [import, export, and restore history repository](../redactor/webpages/import-export.md#export-and-recovery-repository) over HTTP.

With the default `luceneIndexDir=auto`, each node under the global `cloudStaticFilesDir` has its own [Lucene index](../redactor/apps/search/README.md#lucene-index-repository). For example, node `node1` uses `WEB-INF/lucene_index/node1/` and node `node2` uses `WEB-INF/lucene_index/node2/`. All domains of a node use the same index.

An installation named `cloud` also breaks the path down by the first three characters of the domain (for example `e/x/a/example.org/`). When multi-domain management is disabled, the `defaulthost` folder is used. Related settings, including `enableStaticFilesExternalDir`, are described in [Multi-domain Management](../frontend/setup/README.md#multi-domain-management).

#### IWFS – database storage

If you want to save files from selected folders to the database, set `iwfs_useDB=true`. In the variable `iwfs_dirsInDB`, specify the virtual folders, for example `/files/;/images/;`. A file uploaded on one node can be read by other nodes from a shared database under the same URL.

When writing and reading an IWFS file, it uses two tables.

- `file_fat` keeps track of files and folders. For a file, it stores its identifier `file_fat_id`, virtual path, size, and last modification time.
- `file_data` stores the content itself. When writing, WebJET divides the file into blocks and stores each as a separate line with the same `file_fat_id`. The block size is determined by `iwfs_blockSize` (default 1 MiB). When reading, `IwcmInputStream` reads the blocks sequentially according to the increasing `node_id`.

Each node maintains a mapping of virtual paths to file identifiers in memory. After a write, WebJET notifies the other nodes in the cluster to refresh this mapping.

**Download cache.** When `iwfs_useFileCache` is enabled, the `IwcmFsFilter` filter can send, for example, a repeatedly requested small logo from the node's memory and save reading blocks from the database. The limit per file is determined by `iwfs_maxFileSize`, the limit for the entire cache is determined by `iwfs_maxCacheSize`. A separate option is `iwfs_writeToDisk`, in which the node can store a local copy of the file. If its last modification time matches the data from IWFS, the file can be sent from disk on the next request.

#### S3 – object storage

In a new project, all nodes can save files to a common bucket via S3. After setting up the storage connection, enable `s3Enabled=true`. In `s3BucketName`, enter the name of the existing bucket and in `s3UseForDirs`, select the virtual folders, for example `/files,/images,/shared`. Editors continue to upload files via explorer or gallery, and visitors access them via the same URL.

### Sharing user sessions between nodes

#### Sticky sessions – routing to a single node

In a basic deployment, Tomcat keeps an HTTP session, including the login, only on the node that created it. On the load balancer, configure the routing of requests for the same session to always be directed to that node.

**In the event of a node failure**, the user will start a new session on the replacement node. Re-login may be required to access administration or protected content.

#### Redis - sharing sessions between nodes

Tomcat can use the Redisson session manager to store sessions in a shared Redis. Nodes of the same application must use the same Redis and the same key prefix (`redis.key.prefix`). The procedure for the supplied container is described in the [Sessions in Redis](containers.md#sessions-in-redis) chapter.

**In the event of a node failure**, the replacement node can retrieve the session ID to its last saved state. If Redis is available and the saved session is still valid, the user continues without logging in again.

## Performance and scalability

WebJET CMS can be scaled horizontally by adding public application nodes behind a load balancer. The number of nodes depends on the number of concurrent requests at peak times and how much work each request requires. Displaying an article from the cache will put a different load on the server than searching or building a page for a logged-in user.

Cache memory reduces load at three levels.

- **Page content.** For a frequently visited page, the editor can enable [saving its content in the application node's memory](../sysadmin/performance/README.md#optimization-of-database-requests). The next time it is viewed, the node will save the database query to load the content.
- **Application output.** For example, for a news list, you can set how many minutes visitors will receive already generated HTML. The first request shortly before this time expires can trigger a refresh. Shared memory is suitable for output that is the same for visitors.
- **Browser and reverse proxy.** For static files, such as images and styles, WebJET sets the expiration time via the HTTP header `Cache-Control`. In `nginxProxyMode` mode with a positive value of `nginxProxyModePageCacheTime`, the NGINX proxy can send the entire public page from memory without requiring an application node. Proxy rules must exclude administration and user-dependent responses from shared memory.

When designing capacity, base your [basic server requirements](setup/README.md#basic-server-requirements) on the expected peak and verify the load test on typical sites. [Server Monitoring](../sysadmin/monitoring/README.md) shows the usage of CPU, memory, and database connections. After enabling performance measurement, you can compare page generation times, application execution times, and SQL query times. This allows you to determine whether the application server, [database, or shared file system](../sysadmin/performance/README.md#database-server-and-file-system-performance-measurement) is limiting the response before adding nodes.

![Recorded values ​​in server monitoring. Graphs compare free and total memory of individual nodes over time.](../sysadmin/monitoring/historical.png ":size=960")

An external tool can read technical metrics regularly via a protected REST API. Business metrics are provided by the applications in use, for example, e-commerce makes available order counts and sales. [Operational metrics for central monitoring](../sysadmin/monitoring/README.md#operational-metrics-for-central-monitoring)

### Asynchronous and batch processing

WebJET CMS runs scheduled tasks outside of user HTTP requests. The scheduler (`crontab`) runs built-in tasks, such as batch recording of traffic statistics, as well as custom Java classes deployed in a customer project. Whether a specific operation runs in the background is decided by its implementation. For example, a developer prepares a nightly import as a task, and the administrator sets the start time and node. [Setting up automated tasks](../admin/settings/cronjob/README.md)

When reading text data from an external URL, an application can use Persistent Cache. On the first call for a URL without a cached result, the application waits for the download. Subsequent requests can read the cached text while a scheduled task refreshes it in the background. [Persistent cache objects](../sysadmin/data-deleting/README.md#persistent-cache-objects)

## Safety

**Administration and content access.** Administration can be run on an internal network, its availability can be restricted by IP address, and two-factor authentication can be required for login. For local accounts, WebJET uses BCrypt for password hashing by default. Repeated unsuccessful logins can be temporarily blocked. For details, see [login settings](../sysadmin/pentests/README.md#login-to-administration). [Permission groups](../admin/users/perm-groups.md) determine which pages, folders, and applications an editor can manage. On a public website, access to [password-protected pages](../redactor/zaheslovana-zona/README.md) can be granted to selected groups of visitors.

**Request protection.** XSS protection includes checking for unauthorized expressions in URLs and request parameters. When calling protected REST services from the WebJET administration, it verifies user permissions and checks for [CSRF token](../custom-apps/spring/rest-url.md#csrf-token). When working with the database, JPA and parameterized SQL queries via JDBC allow input values ​​to be passed separately from the command, which protects against SQL injection. When uploading files, you can limit the allowed extensions and size.

**Overload protection.** In forms and other selected applications, you can [limit the number and frequency of requests](config/spam-protection.md) from a single IP address. In a cluster, these limits are evaluated by each node separately. If the limit is to apply to the entire website, it is set on the ingress proxy in front of the application nodes.

**Data protection and auditing.** The transmission between the browser and the server is protected by HTTPS. For a specific form, the administrator can also enable [encryption of values ​​stored in the database](../redactor/apps/form/encryption.md). The corresponding private key is then required to read them. In [audit](../sysadmin/audit/README.md), the administrator can search for, for example, unsuccessful logins, changes in permissions, or changes in configuration by time, event type, or user.

## Domain data separation

A single WebJET CMS installation can manage multiple domains in a common database. Separating application data by domain is optional and applies to applications that consider domain selection when storing and reading records.

### Individual domain data

- **Websites and folders.** When multiple domain management is enabled (`multiDomainEnabled=true`), each domain has its own page tree. A page belongs to a folder via `documents.group_id` and its domain affiliation is determined by `groups.domain_name`. For example, two domains can have their own page with the address `/kontakt/`.
- **Application data.** In a standard multi-domain installation, applications use common data by default (`enableStaticFilesExternalDir=false`). With the `enableStaticFilesExternalDir=true` setting, each domain has its own banners, embedded scripts, and gallery entries, for example. These applications store the domain identifier in the `domain_id` column (in Java, `domainId`) and select the current domain entries based on it. For custom applications, this binding must also be taken into account in database queries. [Data separation in applications](../developer/datatables/domainid.md)

### Shared data between domains

| Data | Sharing scope |
| --- | --- |
| Configuration and translation keys | The default values ​​apply to the entire installation. With `constantsAliasSearch=true`, a supported variable or translation key can be overridden for a specific domain. For example, `demo.example.org-smtpServer` takes precedence over `smtpServer` on this domain. If the domain has an alias set, it will be used as the alias prefix. [Domain Link](../frontend/webpages/customfields/README.md#domain-link) |
| Template groups and media groups | Template groups are shared. Their visibility depends on the templates available to the user and, in MultiWeb mode, on the domain alias. Media groups can be global or limited to selected folders. [MultiWeb Restrictions](multiweb/README.md#restrictions) |
| Users and permissions | In a standard multi-domain installation, user accounts are shared. In MultiWeb mode, each domain has its own list of users. User group and rights group definitions are shared. User group selection can be restricted by domain alias, access to specific pages and files by assigned rights. |
| Dials | Domains use the same types of enumerations and their entries. [Enumerations](../redactor/apps/enumeration/README.md) |
| Bulk email | Domain sending limits are common to the installation. The domain in this rule is the domain of the recipient's email address, for example `gmail.com`. [Domain Limits](../redactor/apps/dmail/domain-limits/README.md) |
| Operational data | Auditing collects events from the entire installation. Monitoring collects values ​​by application node. Also common is the schedule of automated tasks, where the execution node can be specified. |

In **MultiWeb** mode, some rules stored by domain are also managed from the control domain by default. For example, HTTP header rules and GDPR regular expressions have a column `domain_id` in the database. The control domain also makes operations for the entire installation, such as update and restart, available. Additional administration restrictions are described in [MultiWeb – applications available only in the control domain](multiweb/README.md#applications-available-only-in-the-control-domain).

## Auditing

In the administration section **Audit → Search**, the administrator can track who made the audited change and when. WebJET CMS stores the time, type and description of the event in the database, and in the case of a logged-in user, their ID. The record can also contain the IP address, domain and request address. The individual event types are described in [audit documentation](../sysadmin/audit/README.md).

![Search in audit with filters by date and time, event type, user, and description.](../sysadmin/audit/audit-search.png ":size=960")

The scope of the audit depends on the operation. For example, when editing an order in an e-commerce store, the record contains the original and new values ​​of the changed fields. When logging in, the event itself is recorded. In your own application, the developer can enable [auditing of JPA entity changes](../developer/backend/auditing.md) or log a specific event via `Adminlog.add(...)`.

In the **Audit → Notification List** section, the administrator can select the event type, enter the recipient's email address, and optionally specify the text the event description should contain. For example, they can receive notifications about database errors of the type `SQLERROR`. [Notification Settings](../sysadmin/audit/audit-notifications.md)

### Sending an audit to an external platform

WebJET CMS stores the audit in its database by default. Connecting, for example, an external auditing service is a project integration. The method of transmission depends on the input that the central platform receives.

- **Collect from file.** If the platform supports collecting audit files, set the path to the file in `auditFileLocation` and configure the collector to read and send it. When processing, take into account the field separator (`auditLogSeparator`, default `|`) and encoding (`auditLogEncoding`, default `windows-1250`).
- **Direct sending.** The developer implements the `sk.iway.iwcm.AdminlogCustomLogger` interface and enters the full class name, including the package, into the `adminlogCustomLogger` variable. When writing an audit, WebJET CMS calls the `addLog` method with the event type, request context (`RequestBean`), original description, and time. The implementation prepares and sends the record in the format and protocol agreed upon with the platform administrator. It can also pass it to a separate `logger` with the corresponding `appender` in Logback.

Setting `Logback` for operational reports alone does not ensure the transfer of complete audit records. Verify receipt at the external service by, for example, searching for the audited rights group change in both systems and comparing the time, event type, and user. If delivery is required even after a connection failure, the collection tool or custom integration must retain unsent records and retry the transfer.

## Logging

WebJET CMS writes operational messages and errors via the **SLF4J** interface and the **Logback** library. The write target is determined by the *appender* in the `WEB-INF/classes/logback.xml` file. The administrator can set the [logging level](../sysadmin/audit/audit-log-levels.md) for the entire application and for individual Java packages.

- `ConsoleAppender` in the default configuration writes to the standard output of the application server.
- `InMemoryLoggerAppender` is part of the default WebJET CMS configuration. When enabled, `loggingInMemoryEnabled=true` makes the latest messages from the selected cluster node available in the **Audit → Latest Logs** section. The number of messages is determined by `loggingInMemoryQueueSize` (default 200). [Latest Logs](../sysadmin/audit/memory-logging.md)
- `FileAppender` writes to a file. `RollingFileAppender` allows you to rotate files by time or size, for example when collecting logs from files.
- `SyslogAppender` sends messages to a syslog server. `SSLSocketAppender` sends events in Logback format via TLS to a recipient who can process them. [Logback Network Appenders](https://logback.qos.ch/manual/appenders-network.html)

![Latest logs from the selected cluster node with class name, logging level, time, and message text.](../sysadmin/audit/memory-logging.png ":size=960")

For central collection of operational logs, select an existing appender according to the logging platform input. If the platform requires its own format or transmission method, a custom appender derived from `AppenderBase` can be added. [Configuring logging in WebJET CMS](config/README.md#logging) and [implementing a custom appender](https://logback.qos.ch/manual/appenders-extending.html).
