# Running WebJET CMS on Azure

For a new project in a customer's Azure tenant, we recommend starting with a pilot on **Azure App Service on Linux**, with an **Azure Database for PostgreSQL Flexible Server** and an **Azure Files** storage for uploaded files. If the project requires a custom Tomcat image, we recommend **Azure Container Apps** as a second option. In both cases, the virtual servers are managed by Microsoft.

These are recommendations for deployment design. The procedure assumes knowledge of Azure administration, especially virtual networks, identities, and permissions. Adjust the selection of services and their settings to the WebJET CMS version, service availability in the region, and customer tenant policies. Before production deployment, verify the entire process on the project WAR from publishing the page to its display after replacing the instance.

| When to choose a service | What will you wear? | What the project team manages |
| --- | --- | --- |
| **App Service** – the project is compatible with Microsoft-managed Tomcat. For Linux, Microsoft also releases Tomcat 11.0 with OpenJDK 17. | WAR for external Tomcat | Application, JVM settings, connections, and plan capacity. |
| **Container Apps** – you want to distribute your own `server.xml`, Tomcat libraries, or tools like ImageMagick with your application. | Linux image with Tomcat, unpacked WAR and necessary libraries | In addition to the application, the image content, including updates to Java, Tomcat, and system packages. |

Compare your Java and Tomcat versions to the specific release requirements. When choosing capacity, consider non-Java heap memory. WebJET recommends a minimum of 8 GB of RAM for the server, and at least 12 GB for applications with higher workloads. Verify production capacity for publishing, image processing, and expected traffic. [WebJET CMS Requirements](setup/README.md#basic-server-requirements), [App Service Environments](https://learn.microsoft.com/en-us/azure/app-service/language-support-policy), and [Serverless Container Apps Platform](https://learn.microsoft.com/en-us/azure/container-apps/overview)

## Project and network preparation

1. **Build a distribution for the customer project.** For example, in a project based on `basecms`, `./gradlew buildAllArtifacts` creates the archive `build/libs/basecms-plain.war` for the external Tomcat and `basecms-public.war` for the public node without administration. The file names depend on the project name. For a single-node pilot, use the full archive and restrict access to the pilot website. [Building a distribution](versions.md#starting-and-creating-a-distribution)
2. **Prepare the network in the customer's subscription.** The application needs to resolve the DNS names of the database and storage from its environment and connect to them. For a private database, connect the private DNS zone to the application's virtual network. For PostgreSQL, enable connections to TCP port 5432, for Azure Files via SMB to TCP port 445 or via NFS to TCP port 2049. Also consider the SMTP server used and project integrations. [Private network for PostgreSQL](https://learn.microsoft.com/en-us/azure/postgresql/network/concepts-networking-private)
3. **Determine where editors will access from.** If administration is to be on the corporate network only, deploy the full WAR to a separate internal application and the public WAR to the visitor application. [Web and Administration Department](architecture.md#cluster-public-web-and-administration-department)

   - In **App Service**, *VNet integration* is used for outbound connections. For internal ingress, you can use a *private endpoint* with private DNS and disable public access to the admin app. [VNet integration](https://learn.microsoft.com/en-us/azure/app-service/overview-vnet-integration) and [private endpoint in App Service](https://learn.microsoft.com/en-us/azure/app-service/overview-private-endpoint)
   - In **Container Apps**, an application with *internal ingress* is only accessible from within the same Container Apps environment. If editors are to connect via VPN from the corporate network, you can create an internal environment with a private ingress IP address and set the application to *external ingress* in it. Routing and DNS must be enabled from the corporate network to this private address. [Environment and application accessibility in Container Apps](https://learn.microsoft.com/en-us/azure/container-apps/ingress-overview)

## Database and first initialization

For a new project, we recommend **Azure Database for PostgreSQL Flexible Server** with PostgreSQL 16 or later. WebJET CMS provides a JDBC driver and a script to create a schema and initial data for PostgreSQL.

1. Create a database and account for WebJET. Before initialization, add `unaccent` to the allowed extensions in the `azure.extensions` server parameter. The installation script creates an extension in the `webjet_cms` schema for diacritic-free search. Agree with your database administrator who will create the extension and which account will be able to create and modify schema objects during updates. [Enabling extensions in Azure](https://learn.microsoft.com/en-us/azure/postgresql/extensions/how-to-allow-extensions)
2. For the new database, perform the initial population according to the instructions for your version of WebJET CMS. You can run it from a local Tomcat on your workstation that has a private connection to the database. In the wizard opened at `localhost`, specify the connection to the prepared database, including the schema and TLS parameters. After initialization, change the initial administrator password and terminate the local instance. For normal operation in Azure, use a project with installation mode disabled. When moving an existing installation, restore its database and the corresponding uploaded files. [Setting up a new installation](setup/README.md) and [migrating between environments](migrate-dev-prod.md)
3. Use the DNS server name from the Azure portal to connect and verify the certificate and server name. In the example below, pgJDBC reads trusted root certificates from a PEM file. Prepare it as per Azure instructions and make it available for reading by the Tomcat process at the specified path, or change the path in the JDBC URL. [TLS for Azure PostgreSQL](https://learn.microsoft.com/en-us/azure/postgresql/security/security-tls-how-to-connect) and [TLS in pgJDBC](https://jdbc.postgresql.org/documentation/ssl/)

**Azure SQL Database** Consider for an existing project on Microsoft SQL Server or if required by the customer. The standard WebJET CMS profile for SQL Server uses jTDS. When choosing Azure SQL Database, verify the JDBC driver, customer-required login, TLS, schema creation, and execution of update SQL scripts on a specific project. Also include direct SQL queries from customer applications. [WebJET CMS Database Profiles](setup/README.md#creating-db-schemas) and [differences between SQL Server and Azure SQL Database](https://learn.microsoft.com/en-us/azure/azure-sql/database/transact-sql-tsql-differences-sql-server?view=azuresql)

## Connecting WebJET CMS to the database and files

WebJET will load the database parameters from the environment if it finds a data source `iwcm` in the file `poolman.xml`. For managed Tomcat, you can package it as `WEB-INF/classes/poolman.xml`. For a project image, you can store it outside of the WAR and specify its path with the JVM property `-DwebjetPoolmanPath`. If Azure supplies the connection values, this definition is sufficient. [External database connection](external-configuration.md#external-database-connection)

```xml
<poolman>
    <datasource>
        <dbname>iwcm</dbname>
    </datasource>
</poolman>
```

| Environment variables | Example or method of setting |
| --- | --- |
| `webjetDbDriver` | `org.postgresql.Driver` |
| `webjetDbUrl` | `jdbc:postgresql://<server> .postgres.database.azure.com:5432/<databaza> ?currentSchema=webjet_cms&sslmode=verify-full&sslrootcert=/etc/webjet/azure-postgresql.pem` |
| `webjetDbUserName` | The name of the database account created. |
| `webjetDbPassword` | Password supplied to the application via a secret link. |
| `webjet_cloudStaticFilesDir` | `/mounts/webjet/` including the trailing slash. The path must match the Azure Files mount. |

In App Service, define these variables in your app settings. Use a reference to **Azure Key Vault** for the password and grant the app's managed identity permission to read the secret. In Container Apps, create an app-level secret, optionally with a reference to Key Vault. In the container definition, assign it to the `webjetDbPassword` variable as `secretRef`. [Key Vault in App Service](https://learn.microsoft.com/en-us/azure/app-service/app-service-key-vault-references) and [secrets in Container Apps](https://learn.microsoft.com/en-us/azure/container-apps/manage-secrets)

**Create a shared folder in Azure Files for uploaded files.** For Container Apps, select a classic *file share* in the storage account. Mount the same folder on `/mounts/webjet` to all nodes of one installation. Nodes that store attachments or generate previews need write permission. This way, WebJET can serve `/files` and `/images` under the same URLs even after changing instances. For multiple domains, also check the folder structure and the `enableStaticFilesExternalDir` settings. [Arrange files between nodes](architecture.md#sharing-static-files-between-nodes) and [setting-up-domains](../frontend/setup/README.md#managing-multiple-domains)

When requesting direct storage of objects to **Azure Blob Storage**, integration for its API must be added. The documented WebJET CMS object storage uses the S3 interface. For editorial uploading, we recommend Azure Files, where the application writes to the attached file system. [Object storage in WebJET CMS](architecture.md#s3-object-storage)

## Variant A - Azure App Service

1. Create a **Web App** in the portal, select code publishing (*Code*), Linux, and **Tomcat 11.0 / Java 17** environment for the current version of WebJET CMS. For the scheduler node, select an **Always On** plan and enable the feature to run scheduled tasks even when there is no traffic. [Supported environments](https://learn.microsoft.com/en-us/azure/app-service/language-support-policy) and [Always On configuration](https://learn.microsoft.com/en-us/azure/app-service/configure-common)
2. Connect the application to the database network and set the variables above. In **Configuration → Path mappings → New Azure Storage Mount**, mount Azure Files at `/mounts/webjet`. For SMB, verify that the tenant policies allow connection using the storage account key. App Service allows storing the key in Key Vault. For NFS, check the service requirements for account type and private network. [Connect storage to App Service on Linux](https://learn.microsoft.com/en-us/azure/app-service/configure-connect-to-azure-storage?pivots=container-linux)
3. Leave WAR unpacking enabled (`AZURE_UNPACK_WARS=true`) so that WebJET can get the path to the application files. Compare the JSP and connector settings with the project Tomcat, especially `maxPartCount` when saving forms. If your project requires custom libraries or server modifications that you cannot maintain when upgrading in a managed environment, use the custom image variant. [Tomcat settings in App Service](https://learn.microsoft.com/en-us/azure/app-service/configure-language-java-deploy-run?pivots=platform-linux) and [Project Tomcat requirements](versions.md)
4. Deploy the finished WAR from a machine or CI with Azure CLI and access to the application deployment interface. In the example, replace the resource group and application names and the path to the local archive. For private access, also verify DNS and the connection of the deployment tool to the application SCM address. [Deploy a WAR archive](https://learn.microsoft.com/en-us/azure/app-service/deploy-zip)

   ```sh
   az webapp deploy --resource-group "<skupina-zdrojov>" \
     --name "<nazov-aplikacie>" --type war --src-path build/libs/basecms-plain.war
   ```

5. In **Monitoring → Health check**, set the path `/components/server_monitoring/monitor.jsp`. In **Monitoring → Log stream**, monitor Tomcat startup, database connection, and migration results. On the pilot domain, open `/admin/` and perform the checks listed below. [Health check](https://learn.microsoft.com/en-us/azure/app-service/monitor-instances-health-check) and [App Service operational logs](https://learn.microsoft.com/en-us/azure/app-service/troubleshoot-diagnostic-logs)

## Variant B – Azure Container Apps

1. Prepare an **Azure Container Registry** (ACR) and a **Container Apps environment** on a network with access to the database and storage. In the example, the image is built from the root of the project, where `docker/Dockerfile` and the finished WAR are located. Use the current ACR server login name and a tag identifying the specific release. For example, when building on Apple Silicon, specify the target platform `linux/amd64`. [WebJET CMS Container Example](containers.md), [supported images](https://learn.microsoft.com/en-us/azure/container-apps/containers), and [publishing an image to ACR](https://learn.microsoft.com/en-us/azure/container-registry/container-registry-get-started-docker-cli)

   ```sh
   az acr login --name "<nazov-registra>"
   docker buildx build --platform linux/amd64 --file docker/Dockerfile \
     --build-arg WAR_FILE=build/libs/basecms-plain.war \
     --tag "<prihlasovaci-server-acr>/webjet/cms:<verzia>" --push .
   ```

2. Create a **Container App** with this image in your environment. Allow the managed identity to read the image from the appropriate repository in ACR and select it for registry access. In the container settings, specify the database variables and file path. If using the supplied Dockerfile, add the value `JAVA_OPTS` to `-DwebjetPoolmanPath=/usr/local/tomcat/conf/poolman.xml`. The image already contains this file. Take the other necessary JVM options from the project configuration. When creating a revision, also set the necessary values ​​from the local `docker-compose.yml`, such as time zone and JSP options. [Pull an image from ACR via managed identity](https://learn.microsoft.com/en-us/azure/container-apps/managed-identity-image-pull)
3. For Azure Files, add a shared folder to **Volume mounts** at the *Container Apps environment* level. In the application revision, create a volume from this storage and mount it to the container at `/mounts/webjet`. Both the access mode and permissions must allow write access to the user Tomcat is running as. [Mounting Azure Files to a container](https://learn.microsoft.com/en-us/azure/container-apps/storage-mounts)
4. Enable **HTTP ingress** for the intended client scope. For the supplied image, set **Target port** to `8080`. Azure can terminate HTTPS on ingress and send the request to the Tomcat HTTP connector. Verify that WebJET links and redirects use a public domain and HTTPS scheme. [Ingress settings](https://learn.microsoft.com/en-us/azure/container-apps/ingress-how-to) and [WebJET behind a load balancer](../sysadmin/pentests/README.md#load-balancer-settings)
5. Start the pilot with one replica (`minReplicas=1`, `maxReplicas=1`). Even after scaling is enabled, leave at least one replica for the application with the scheduler. Set the TCP probe for Tomcat start and run on port `8080` and the HTTP probe *readiness* on `/components/server_monitoring/monitor.jsp`. Set the start time based on the first run, including database migrations. [Scaling Container Apps](https://learn.microsoft.com/en-us/azure/container-apps/scale-app) and [Setting up probes](https://learn.microsoft.com/en-us/azure/container-apps/health-probes)

6. After startup, check the logs for the new revision. If there is an error, open the system log before starting Tomcat and verify the image download and volume mount. After startup, monitor the application output in the selected replica. [Container Apps Logs](https://learn.microsoft.com/en-us/azure/container-apps/log-streaming)

   ```sh
   az containerapp logs show --resource-group "<skupina-zdrojov>" \
     --name "<nazov-aplikacie>" --type system --tail 50
   ```

## Central logging and metrics in Azure Application Insights

You can enable **Application Insights Java agent 3.x** on each WebJET CMS node. The agent in the Tomcat JVM captures messages from SLF4J/Logback, incoming HTTP requests, JDBC calls, and standard JVM metrics. It sends them directly to Application Insights. This collection does not require changing the WAR, adding the Azure appender to `logback.xml`, or exposing the administration REST API. [Automatic Telemetry Collection for Java](https://learn.microsoft.com/en-us/azure/azure-monitor/app/opentelemetry-collect-detect?tabs=java)

- **App Service with Managed Tomcat on Linux.** In **Application Insights**, enable monitoring, select an existing customer central resource, and commit the change with a restart. App Service will attach the agent to the JVM. When setting via variables, use `ApplicationInsightsAgent_EXTENSION_VERSION=~3` and in `APPLICATIONINSIGHTS_CONNECTION_STRING`, insert the full connection string of the target resource. [Monitoring Java in App Service](https://learn.microsoft.com/en-us/azure/app-service/monitor-app-service?tabs=java)
- **Container Apps with custom Tomcat.** Add the JAR of the selected agent release to the image, for example under the name `/opt/azure/applicationinsights-agent.jar`. Add `-javaagent:/opt/azure/applicationinsights-agent.jar` to the existing Tomcat options in `CATALINA_OPTS`. Set the same variable `APPLICATIONINSIGHTS_CONNECTION_STRING` and deploy the new revision. [Connecting the Java agent to the JVM](https://learn.microsoft.com/en-us/azure/azure-monitor/app/opentelemetry-enable?tabs=java)

From each replica, enable outbound HTTPS connections to the telemetry sink address (`IngestionEndpoint`). If the customer requires authentication via Microsoft Entra ID, assign the **Monitoring Metrics Publisher** role to the managed application identity on the target resource and enable its use in the agent. [Agent authentication via Microsoft Entra ID](https://learn.microsoft.com/en-us/azure/azure-monitor/app/azure-ad-authentication)

### Application, operational and audit logs

The agent collects messages that pass the logging level in both WebJET CMS and the agent. The default agent level is `INFO`. If you also require `DEBUG` messages, enable them for the appropriate packages in WebJET CMS and set `APPLICATIONINSIGHTS_INSTRUMENTATION_LOGGING_LEVEL=DEBUG`. In **Application Insights → Logs** you will find messages in `traces` and messages with an exception object in `exceptions`. [WebJET CMS Logging Levels](config/README.md#logging) and [Java Agent Configuration](https://learn.microsoft.com/en-us/azure/azure-monitor/app/java-standalone-config)

When requesting all logs, turn off sampling, for example by setting `{"sampling":{"percentage":100}}` in the `APPLICATIONINSIGHTS_CONFIGURATION_CONTENT` variable. Also verify ingest sampling, filters, and Azure daily data cap. Azure may stop ingesting logs when the cap is reached. Use local logs as a supplement for diagnostics. [Sampling in the agent](https://learn.microsoft.com/en-us/azure/azure-monitor/app/java-standalone-config) and [daily ingest cap](https://learn.microsoft.com/en-us/azure/azure-monitor/logs/daily-cap)

| Source outside the application logger | How to ensure central collection |
| --- | --- |
| Host service logs | In **Diagnostic settings** of App Service, select the desired categories, including HTTP and platform logs. In Container Apps, set up environment-level collection of system and console logs. These logs are stored in separate tables in the customer's central **Log Analytics workspace**. For common search, connect Application Insights to this workspace. [App Service Categories](https://learn.microsoft.com/en-us/azure/azure-monitor/reference/supported-logs/microsoft-web-sites-logs), [Container Apps Collection](https://learn.microsoft.com/en-us/azure/container-apps/log-options), and [Application Insights Workspace](https://learn.microsoft.com/en-us/azure/azure-monitor/app/create-workspace-resource) |
| Tomcat file logs | The provided container example writes the access log via `AccessLogValve` to the `logs` folder. If the original access log is required, attach a collector to the files or redirect the output to a centrally collected console. Verify receipt even after file rotation or replica replacement. |
| WebJET CMS Audit | The audit is saved to the database. If it falls within the required scope, set the audit file collection from `auditFileLocation`. The second option is to register the project implementation `AdminlogCustomLogger` in the `adminlogcustomlogger` variable, which writes the agreed audit fields via Logback and the agent sends them. When requesting delivery even after an outage, use permanent storage of unsent records and repeat the transfer. [Sending an audit to an external platform](architecture.md#sending-audit-to-an-external-platform) |

### Technical and business metrics

Without modifying your application, you can monitor, for example, the duration and error rate of HTTP requests, the CPU utilization of the process, and the JVM memory usage. Additional values ​​that your application or library already exposes via JMX can be collected by the agent after setting `jmxMetrics` in `applicationinsights.json`. [JVM Metrics and JMX Configuration](https://learn.microsoft.com/en-us/azure/azure-monitor/app/java-standalone-config#configure-jmx-metrics)

Choose business indicators based on the processes whose outage you need to detect. The method of collection depends on where the data originates.

- **The event already has its own log message.** For example, an e-commerce store will write a `Objednavka ulozena, id=` message at the `INFO` level after an order is placed. After setting up full collection, you can track the number of such messages per interval in Application Insights using a query above `traces`.
- **The data is provided by the REST API.** For example, `GET /admin/rest/eshop/stats` returns order statistics. To transfer to Azure, you need an external collector that logs into the API, reads the value for the selected period, and sends it as its own metric. [Metrics available via REST in WebJET CMS](../sysadmin/monitoring/README.md#operational-metrics-for-central-supervision)
- **The process needs its own counter.** For example, if you want to track the number of successfully received requests, in your project application, increment the counter via the **OpenTelemetry API** after a request is successfully saved. The agent sends its own metric to Application Insights. [Custom metrics in Application Insights](https://learn.microsoft.com/en-us/azure/azure-monitor/app/opentelemetry-add-modify?tabs=java)

**Validation in the pilot.** Open the test page and look up its URL in `requests`. Run the `sk.iway.iwcm.system.cron.Echo` job with unique test text and look up in `traces`. In **Metrics**, verify the value of `Heap Memory Used (MB)`. For each requested non-JVM resource, look up a known entry in the target workspace. For the business counter, perform one successful and one rejected operation and verify the increment by one. [Automated tasks](../admin/settings/cronjob/README.md)

## Autoscaling and background tasks

WebJET CMS in `clusterNames=auto` mode allows you to add and remove nodes during operation without modifying the list of cluster members. The number of replicas is controlled by Azure according to the load. On each replica, set `webjet_clusterNames=auto` and connect to a common database. When starting up, a new node usually derives its name from `HOSTNAME` and receives notifications via the `cluster_refresher` table, for example, about changes in published content. [Auto mode](config/README.md#auto-mode)

Each node has its own scheduler. It retrieves the tasks that belong to it from the common table `crontab` according to the **Running on node** field in **Settings → Automated tasks**.

| Running on node | Where the enabled scheduled task will be executed |
| --- | --- |
| `all` | On each running node. This is useful, for example, for writing statistics that each node collects into its own memory. |
| `all-public` | On every public node of type `public`. |
| `all-admin` | On each `full` administration node. With two such replicas, both will run the task. |
| Specific node name | Only on the node with this name. If such a node is not running on the scheduled date, the scheduler skips the date. The replacement replica may be given a different name. |

If a task with target `all-public` also has **Run on startup** enabled, it will also run at the startup of each new public replica.

For an import that is to run once per term, we recommend **scaling public nodes and leaving one permanently running administration node**. Set the import to `all-admin`. In App Service, administration can have its own plan with one instance and **Always On** enabled. In Container Apps, set it to `minReplicas=1` and `maxReplicas=1`. The limit applies to each revision separately. When deploying a new version, consider the time that both the old and new revisions are running. [Scaling an App Service Plan](https://learn.microsoft.com/en-us/azure/app-service/overview-hosting-plans), [Scaling Container Apps](https://learn.microsoft.com/en-us/azure/container-apps/scale-app), and [Swapping Revisions](https://learn.microsoft.com/en-us/azure/container-apps/revisions)

If Azure terminates a replica during import, the scheduler will not automatically transfer the in-progress run to another node. For a job that must handle both downtime and replica concurrency, its implementation should record processed items in a common database and prevent double writes when retrying. Services outside the scheduler have their own settings. For example, for sending mass emails, nodes are selected using `senderRunOnNode`. [Automated tasks](../admin/settings/cronjob/README.md) and [cluster settings](config/README.md#cluster)

## Pilot verification and transition to operations

| What to check | How will you know the result? |
| --- | --- |
| Readiness | From the probe address `GET /components/server_monitoring/monitor.jsp` without parameters returns HTTP `200` with text `OK`. For `403`, check `serverMonitoringEnableIPs` and the source address that WebJET sees. For `500`, read the reason in the response or in the log. [WebJET CMS checks](../sysadmin/monitoring/README.md#remote-server-running-monitoring) |
| Publishing and persistent files | In the administration, upload the image and attachment, insert them into the page, and publish it. After switching the instance or deploying a new revision, open the page, preview, and attachment from the public address. If files are missing after switching the instance, compare the path of the mounted volume with the `cloudStaticFilesDir` value. |
| Database | Log in, save the page change, and look for the entry with the accent. If the connection fails, check DNS, TLS, and secret loading. If the connection works but the tables or `unaccent` function are missing, check the schema initialization and the value of `currentSchema`. |
| More replicas and shows | Before increasing the number of replicas, set the cluster mode, for example `webjet_clusterNames=auto` for dynamic nodes. Verify the resolution of the nodes in the monitoring, the display of the published change on the second node, and the behavior after the node with the logged-in editor disconnects. Set the routing to the same node for local sessions. In Container Apps, *session affinity* requires HTTP ingress and single revision mode. To preserve the session after a node change, you can use a shared session store in Redis. [Cluster Configuration](config/README.md#cluster), [WebJET CMS sessions](architecture.md#sharing-user-sessions-between-nodes) and [session affinity in Container Apps](https://learn.microsoft.com/en-us/azure/container-apps/sticky-sessions) |
| Scheduled tasks | On one `full` node, schedule the diagnostic task `sk.iway.iwcm.system.cron.Echo` for `all-admin`. Add and then remove a public replica. For each date, verify one job dump in the logs on the administration node. Repeat the test with `all-public` and verify one dump on each public replica that was running on that date. |

**Upgrade and Restore.** Before deploying a new WAR or image, test migrations on a copy of the database. When gradually replacing nodes, the original and new versions may temporarily work with the same schema. Therefore, reverting to the previous image also depends on schema compatibility. Back up both PostgreSQL and Azure Files and try restoring them to the corresponding time in a separate environment. Also check the attachments on the restored page. [Gradual Update of WebJET CMS](../sysadmin/update/README.md#gradual-upgrade-of-nodes-in-a-cluster), [PostgreSQL Restore](https://learn.microsoft.com/en-us/azure/postgresql/backup-restore/concepts-backup-restore) and [Azure Files Backup](https://learn.microsoft.com/en-us/azure/backup/azure-file-share-backup-overview)
