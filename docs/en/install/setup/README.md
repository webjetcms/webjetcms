# Setting up a new installation

For a new installation of WebJET CMS, you can fill an empty database via the installation form. You can run the setup locally or remotely. Before starting, you must explicitly enable it and set a login token.

## Prerequisites

- locally functional WebJET (configured Tomcat, web application)
- access to the DB server with rights to create a new DB schema (or an already created DB schema)

!>**Warning:** if you are setting up a new installation, use the [basecms](https://github.com/webjetcms/basecms) repository as a base, not the [webjetcms](https://github.com/webjetcms/webjetcms) repository. The difference is that `basemcs` is a basic project for using WebJET CMS with the possibility of custom [web site design](../../frontend/README.md) and programming [custom applications](../../custom-apps/README.md). The `webjetcms` repository is intended for the WebJET CMS core programmer and requires [more complex setup](../../developer/install/README.md).

## Basic server requirements

- Server with at least 8 GB of memory (at least 12 GB for applications with a higher load), processor at least `Dual Core 2 GHz` (for servers with a higher load Quad core), disk space at least 40 GB.
- Database `MariaDB 10.11+` or `MySQL 8.4+` (with UTF-8 encoding), or database `Microsoft SQL 2012+` or database `Oracle 11g+` or `PostgreSQL 16+`.
- The current version of WebJET CMS requires [OpenJDK 17](https://adoptium.net/temurin/releases/) and the application server [Apache Tomcat 11](https://tomcat.apache.org/download-11.cgi). For requirements for older releases, see [versions overview](../versions.md).
- Connection to SMTP server for sending emails.
- A functional DNS server.
- To speed up the generation of preview images, we recommend installing the [ImageMagick](https://imagemagick.org/script/download.php) library.

!>**Microsoft SQL Server:** Version 2012 or later is supported. Older versions are not supported.

!>**MariaDB and MySQL:** As of WebJET CMS 2026.0, the minimum supported versions are MariaDB 10.11 LTS and MySQL 8.4 LTS. Before upgrading WebJET CMS on an older database server, first upgrade the database according to the database vendor's migration procedure. Use the current patch release of the supported series. Review the database requirements for [semantic search](../../custom-apps/apps/rag/semantic-search/README.md) separately.

Connections via MariaDB Connector/J must use `utf8`, `utf8mb3`, or `utf8mb4` encoding; `utf8mb4` is recommended. The 3.5.10 driver refuses to switch the connection to a different encoding and requires TLS or a local Unix socket for PAM authentication. When configuring your own, also verify TLS certificates and access over a read-only connection.

For installations of products such as `NET, LMS, DSK`, the minimum requirements are suitable for installations up to 50 users (25 working simultaneously). For a higher number of users, it is necessary to increase the RAM and CPU memory appropriately - for every additional 50 users working simultaneously +4GB of memory and 1CPU. For more than 200 users, we recommend a cluster solution.

For installations of products such as `NET, LMS, DSK`, it is necessary to enable `websocket` connection on the server and install the [RabbitMQ](https://www.rabbitmq.com/) server.

## Creating a DB schema

- connect to the DB server and create a new database/schema (if not already established)
- in the file `src/main/resources/poolman.xml` in the gradle project, or `/WEB-INF/classes/poolman.xml` when using a ready-made WAR file, set up the database connection:

[MariaDB](https://mariadb.com/kb/en/library/about-mariadb-connector-j/):

```xml
<?xml version="1.0" encoding="UTF-8"?>

<poolman>
    <datasource>
      <dbname>iwcm</dbname>
      <driver>org.mariadb.jdbc.Driver</driver>
      <url>jdbc:mariadb://MENO-SQL-SERVERA/MENO-SCHEMY</url>
      <username>DB-LOGIN</username>
      <password>DB-HESLO</password>
  </datasource>
</poolman>
```

[Microsoft SQL](http://jtds.sourceforge.net/faq.html):

```xml
<?xml version="1.0" encoding="UTF-8"?>

<poolman>
  <datasource>
      <dbname>iwcm</dbname>
      <driver>net.sourceforge.jtds.jdbc.Driver</driver>
      <url>jdbc:jtds:sqlserver://MENO-SQL-SERVERA:1433/MENO-SCHEMY;encoding=utf-8</url>
      <username>DB-LOGIN</username>
      <password>DB-HESLO</password>
  </datasource>
</poolman>
```

[Oracle](https://docs.oracle.com/en/database/oracle/oracle-database/23/jajdb/):

```xml
<?xml version="1.0" encoding="UTF-8"?>

<poolman>
  <datasource>
      <dbname>iwcm</dbname>
      <driver>oracle.jdbc.OracleDriver</driver>
      <url>jdbc:oracle:thin:@MENO-SQL-SERVERA:1521/MENO-INSTANCIE</url>
      <username>DB-LOGIN</username>
      <password>DB-HESLO</password>
  </datasource>
</poolman>
```

[PostgreSQL](https://jdbc.postgresql.org/documentation/use/):

```xml
<?xml version="1.0" encoding="UTF-8"?>

<poolman>
    <datasource>
        <dbname>iwcm</dbname>
        <driver>org.postgresql.Driver</driver>
        <url>jdbc:postgresql://localhost/DB-NAME?currentSchema=webjet_cms</url>
        <username></username>
        <password></password>
    </datasource>
</poolman>
```

The following XML elements are supported:

- `dbname` - ​​database connection name, for WebJET CMS tables it must have the value `iwcm`, but in XML you can set more `datasource` elements and thus create a connection to other databases, set a unique name here
- `driver` - ​​java database driver class
- `url` - ​​URL address in the format for `JDBC` connection
- `username` - ​​login name
- `password` - ​​login password

Optionally, you can set:

- `minimumSize` - ​​minimum number of constantly open database connections (default 0)
- `maximumSize` - ​​maximum number of open database connections (default 50)
- `autoCommit` - ​​if set to `true`, `connection.setAutoCommit(true);` will be set, after setting to `false`, the transaction needs to be terminated programmatically (default `false`)
- `readOnly` - ​​set to `true` if the database connection is intended for reading data only (default `false`)
- `transactionIsolation` - ​​[transaction isolation](https://github.com/brettwooldridge/HikariCP?tab=readme-ov-file#infrequently-used) setting (empty by default)
- `connectionTimeout` - ​​the number of seconds the connection is considered open (default 300), sets the value `LeakDetectionThreshold`
- `testQuery` - ​​test SQL expression to verify connection functionality. For `JDBC` v4 drivers, the call `isValid()` is used, for older drivers it needs to be set. The value `true` sets the default expression `SELECT 1` (it is used automatically for `jtds` driver). However, it is possible to set your own SQL expression.
- `hikariProperties` - ​​allows you to set additional [HikariCP](https://github.com/brettwooldridge/HikariCP?tab=readme-ov-file#gear-configuration-knobs-baby) properties in `properties` format

Example of setting specific properties:

```xml
<?xml version="1.0" encoding="UTF-8"?>

<poolman>
    <datasource>
        <dbname>iwcm</dbname>
        <driver>org.mariadb.jdbc.Driver</driver>

        <url>jdbc:mariadb://MENO-SQL-SERVERA/MENO-SCHEMY</url>

        <username>root</username>
        <password>heslo</password>

        <initialConnections>0</initialConnections>
        <minimumSize>0</minimumSize>
        <maximumSize>60</maximumSize>
        <hikariProperties>
            maxLifetime=600000
            connectionTestQuery=SELECT 100
            connectionInitSql=SELECT 500
        </hikariProperties>
    </datasource>
</poolman>
```

## Activating setup mode

During normal startup, setup is disabled. If WebJET cannot connect to the database, the installation form will not be automatically accessible. On a successfully initialized WebJET, setup remains disabled even with the switch set. License renewal has its own procedure and does not require setup to be enabled.

The token must be **at least 16 characters and no more than 72 bytes in UTF-8 encoding**. A character with a diacritic can take up more bytes. We recommend a random token with 64 hexadecimal characters. In the environment where you are running Tomcat, you generate and set it without printing to the console with the following commands.

```sh
export WEBJET_SETUP_ENABLED=true
export WEBJET_SETUP_TOKEN="$(openssl rand -hex 32)"
```

The corresponding JVM properties are `webjet.setup.enabled` and `webjet.setup.token`. Store the token in a secret manager from which you can securely retrieve it when you log in. If the token is missing, empty, or does not meet the length requirements, the installer will not run.

!> **Important** – For remote installation, allow access only over HTTPS and limit it to administrators. Do not include the token in the URL, repository, or logs. Run only one node in the cluster during installation.

## Filling the DB schema

1. Start Tomcat with the setup variables set.
2. Open `https://MENO-SERVERA/wjerrorpages/setup/setup` in your browser. For local installation, you can use [localhost](http://localhost/wjerrorpages/setup/setup).
3. On the login page, enter the username `setup` and the password `WEBJET_SETUP_TOKEN`. This account is for installation only.
4. After logging in, the installation form will appear.

![](./setup.png)

- Check the database server, port, database name and user. WebJET can prefill them from the file `poolman.xml`. Enter the password and check the additional JDBC parameters. Passwords are not prefilled even after an error. Of the parameters, only `currentSchema` for PostgreSQL or `encoding` for Microsoft SQL Server are prefilled.
- WebJET will verify the connection based on the data in the form. The file `poolman.xml` will be created only after a successful connection. If the file already exists, WebJET will use it when filling the database and at startup. Correct any incorrect data in the existing file directly in it.
- Enter a unique installation name without spaces or diacritics, for example `interway2023`. For commercial versions, also enter the license number.
- Click **OK**. WebJET will populate the database according to `/WEB-INF/sql/blank_web_DBTYPE.sql` and display a confirmation.

![](./setup-saved.png)

After a successful installation, WebJET will terminate the login session and block further setup runs until a reboot. If an error occurs, you can correct the data and save again.

1. Stop the application server.
2. Remove `WEBJET_SETUP_ENABLED` and `WEBJET_SETUP_TOKEN` from the server environment or remove the corresponding JVM properties.
3. Restart the application server in normal mode.

You should see something like this in the log:

```log
fillEmptyDatabaseMySQL
fillEmptyDatabaseMySQL 1
fillEmptyDatabaseMySQL 2
hasDatabase=false

#
# Table structure for table '_conf_'
#

CREATE TABLE _conf_ (
  name varchar(255) NOT NULL default '',
  value varchar(255) NOT NULL default '',
  UNIQUE KEY name (name)
) ENGINE=MyISAM;

...


#
# Dumping data for table 'users'
#

INSERT INTO users VALUES("1", "", "", "Administrátor", "admin", "d7ed8dc6fc9b4a8c3b442c3dcc35bfe4", "1", NULL, "Interway s.r.o.", "Hattalova 12/a", "", "lubos.balat@interway.sk", "83103", "Slovakia", "0903-450445", "1", "", NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL)
Executing:
INSERT INTO users VALUES("2", "", "Obchodny", "Partner", "partner", "34f414bd2609b73403ea09787fb0aac4", "0", "2", "Interway s.r.o.", "Hattalova 12/a", "", "lubos.balat@interway.sk", "83103", "Slovensko", "0903-945990", "1", "", NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL)
Executing:
INSERT INTO users VALUES("3", "", "VIP", "Klient", "vipklient", "d1a9b4b9977e4829011396ec9dd2cf6a", "0", "1", "Interway s.r.o.", "Hattalova 12/a", NULL, "lubos.balat@interway.sk", "83103", "Slovensko", "0903-945990", "1", NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL)
[27.11 9:24:31 {webjet} {InitServlet}] RESTART request ret=true
[27.11 9:24:31 {webjet} {InitServlet}] RESTART request ret=true
```

After restart, the schema update will be performed according to `autoupdate.xml`:

```
PathFilter init
PathFilterInit - customPath: /Users/jeeff/Documents/DISK_E/webapps-server/ppa
[27.11 9:25:05 {webjet} {InitServlet}] init start
[27.11 9:25:05 {webjet} {InitServlet}] contextDbName=null
Constants - clearValues
[27.11 9:25:05 {webjet} {InitServlet}] dbName=iwcm
[27.11 9:25:05 {webjet} {InitServlet}] -----------------------------------------------
[27.11 9:25:05 {webjet} {InitServlet}] WebJET initializing, root: /Users/jeeff/Documents/workspace-idea/webjet8/WebContent/
[27.11 9:25:05 {webjet} {InitServlet}]
[27.11 9:25:05 {webjet} {InitServlet}] Checking database connection:
[27.11 9:25:05 {webjet} {InitServlet}]    Database connection: [OK]

...

[27.11 9:25:06 {webjet}] update database call
[27.11 9:25:06 {webjet}] ----- Updating database [DBType=3] -----
[27.11 9:25:06 {webjet}]    18.5.2004 [jeeff] vo vyhladavani statistiky sa eviduje remote host [27.11 9:25:06 {webjet}] count=1 [27.11 9:25:06 {webjet}] [1/1] [27.11 9:25:06 {webjet}] [OK] [27.11 9:25:06 {webjet}] [OK]
[27.11 9:25:06 {webjet}]    24.5.2004 [jeeff] tabulka s tipmi dna [27.11 9:25:06 {webjet}] count=1 [27.11 9:25:06 {webjet}] [1/1] [27.11 9:25:06 {webjet}] [OK] [27.11 9:25:06 {webjet}] [OK]
[27.11 9:25:06 {webjet}]    9.6.2004 [joruz] zoznam alarmov pre notifikaciu registracie [27.11 9:25:06 {webjet}] count=1 [27.11 9:25:06 {webjet}] [1/1] [27.11 9:25:06 {webjet}] [OK] [27.11 9:25:06 {webjet}] [OK]

...

[27.11 9:25:39 {webjet}] MeninyImport constructor
[27.11 9:25:39 {webjet}]  -> loading prop [sk]: /text.properties
[27.11 9:25:41 {webjet}] ExcelImportJXL doImport: sheet=meniny
[27.11 9:25:41 {webjet}] header[0]=day;
[27.11 9:25:41 {webjet}] header[1]=month;
[27.11 9:25:41 {webjet}] header[2]=name;
[27.11 9:25:41 {webjet}] header[3]=lng;
[27.11 9:25:41 {webjet}]    importujem meniny: 1.1 (Nový rok, Deň vzniku SR) [sk]
[27.11 9:25:41 {webjet}]    importujem meniny: 2.1 Alexandra [sk]
[27.11 9:25:41 {webjet}]    importujem meniny: 3.1 Daniela [sk]
[27.11 9:25:41 {webjet}]    importujem meniny: 4.1 Drahoslav [sk]
[27.11 9:25:41 {webjet}]    importujem meniny: 5.1 Andrea [sk]
[27.11 9:25:41 {webjet}]    importujem meniny: 6.1 Antónia (Zjavenie pána, Traja králi) [sk]

...

[27.11 9:26:07 {webjet}] 10 tasks should run on this node
[27.11 9:26:07 {webjet}] ---------------- INIT DONE --------------
PathFilterInit - customPath: /Users/jeeff/Documents/DISK_E/webapps-server/ppa
[27.11 9:26:07 {webjet}] ---------------- INIT DONE indexed --------------
[27.11 9:26:07 {webjet}] runRefresh start

...

[webjet][s.i.i.s.s.BaseSpringConfig][INFO][0] 2023-09-29 12:18:13 - -------> Configure security, http=org.springframework.security.config.annotation.web.builders.HttpSecurity@364552cf
[webjet][s.i.i.s.s.SpringSecurityConf][INFO][0] 2023-09-29 12:18:13 - configure - SpringAppInitializer - end - sk.iway.iwcm.system.spring.BaseSpringConfig
[webjet][s.i.i.s.s.SpringSecurityConf][INFO][0] 2023-09-29 12:18:13 - configure - SpringAppInitializer - start - sk.iway.webjet.v9.V9SpringConfig
[webjet][s.i.i.s.s.SpringSecurityConf][INFO][0] 2023-09-29 12:18:13 - configure - SpringAppInitializer - end - sk.iway.webjet.v9.V9SpringConfig
[webjet][s.i.i.s.s.SpringSecurityConf][INFO][0] 2023-09-29 12:18:13 - configure - SpringAppInitializer - start - sk.iway.webjet_init.SpringConfig
[webjet][s.i.i.s.s.SpringSecurityConf][INFO][0] 2023-09-29 12:18:13 - configure - SpringAppInitializer - end - sk.iway.webjet_init.SpringConfig
```

At this point, WebJET is initialized and running in a standard state.

## Login to administration

Log in to the [admin section](http://localhost/admin/) with the name ```admin``` and the password ```heslo```:

![](./first-login.png)

WebJET will prompt you to change your password:

![](./change-password.png)

After logging in, you may see a message on the home screen that the database conversion has not been performed. Click the [Start conversion](http://localhost/admin/update/update_webjet7.jsp) link to convert the database. If you do not see the message, the installation database is already prepared in the new format, continue with [setting permissions](#setting-privileges).

![](./main-page.png)

In the conversion page, run [password hashing](http://localhost/admin/update/update_passwords.jsp) at the end to switch the password storage mode to secure `hash`.

We also recommend deleting the `STAT` tables as listed in the page (they are not needed), for example by inserting the commands into [/admin/updatedb.jsp](http://localhost/admin/updatedb.jsp).

```sql
DROP TABLE stat_browser;
DROP TABLE stat_country;
DROP TABLE stat_site_days;
DROP TABLE stat_site_hours;
DROP TABLE stat_doc;
DROP TABLE stat_views;
```

Close the tab where you have the conversion.

## Setting rights

In the original window, go to [Users -> User List](http://localhost/admin/v9/users/user-list/), using the navigation in the left menu.

![](./users.png)

Open the **admin** user edit. After the window appears, check your details in the **Personal details** and **Contact details** tabs.

![](./user-edit.png)

In the **Permissions** tab, enable the necessary permissions. At a minimum, add the following permissions:

- Configuration
- Configuration - display of all variables

![](./user-perms.png)

After setting the rights, log out to apply the new rights and log back in. After logging in, go to the [Settings/Configuration](http://localhost/admin/v9/settings/configuration/) section and set the following config variables:

- You can set the variable `logLevel` to the value `debug` for more detailed logging.
- We recommend setting the variable `webEnableIPs` to the list of IP address prefixes from which you will access the website before launching (e.g. 127.0.0.1,10.,192.168.,195.168.35.4,195.168.35.5).

## Reverse proxy and load balancer

When accessing Tomcat directly, leave the default value `serverBeyoundProxy=false`. If you are using a reverse proxy or load balancer (LB), choose where the HTTP headers are processed.

- **Tomcat with `RemoteIpValve`** – leave `serverBeyoundProxy=false`. Set up trusted proxy addresses in Tomcat. Use this mode even if clients can connect to Tomcat directly from an internal network or VPN.
- **WebJET CMS** – set `serverBeyoundProxy=true` only after restricting access to the Tomcat connector to trusted proxies only. Do not use `RemoteIpValve` in this mode.

!> **Important** – WebJET CMS does not verify the sender of headers with `serverBeyoundProxy=true` itself. On the input LB, reject requests with an unknown domain in the `Host` header and overwrite the `X-Forwarded-*` values ​​supplied by the client. Otherwise, the client may affect IP restrictions, audit records, and the domain used when downloading images to emails.

The table shows the values ​​for one LB to which the visitor connects directly.

| HTTP header | Value passed to the application server |
| --- | --- |
| `Guest` | If routing to the node allows it, keep the website's verified domain. |
| `X-Forwarded-Host` | The original verified domain of the website, even if LB sends the internal address of the node in the `Host` header. |
| `X-Forwarded-For` | The source IP address of the visitor's connection to LB. In WebJET CMS, the header name is determined by `xForwardedForHeader`. |
| `X-Forwarded-Because` | The protocol between the visitor and the LB (`http` or `https`), even if the LB communicates with Tomcat via HTTP. In WebJET CMS, the header name is determined by `requestIsSecureHeaderName`. |

### Setting up RemoteIpValve in Tomcat

If Tomcat processes the headers, leave `serverBeyoundProxy=false` in WebJET CMS. In the `conf/server.xml` file, insert the following `<Valve>` into the `<Host>` element for the given website. The example for Tomcat 11.0.13 and later assumes that LB sends the internal node address in the `Host` header.

```xml
<Valve className="org.apache.catalina.valves.RemoteIpValve"
       internalProxies="192.0.2.10/32"
       remoteIpHeader="X-Forwarded-For"
       protocolHeader="X-Forwarded-Proto"
       hostHeader="X-Forwarded-Host" />
```

- In `internalProxies`, replace `192.0.2.10` with the source IP address of the LB that Tomcat sees. The `/32` suffix indicates a single IPv4 address. If you omit the attribute, [Tomcat trusts private networks by default](https://tomcat.apache.org/tomcat-11.0-doc/config/valve.html#Remote_IP_Valve).
- If LB maintains the verified website domain in the `Host` header, omit the `hostHeader` attribute.
- In older versions of the 11.0 series, use the regular expression `internalProxies="192\.0\.2\.10"` instead of the CIDR notation. The full example with the `<Host>` element can be found in [external configuration](../external-configuration.md#context-parameter).

After changing `server.xml`, restart Tomcat.

### Internal HTTP connections and baseHrefLoopback

If WebJET CMS loads content from your own website via HTTP, you can set the base address for these connections in **Settings → Configuration** in the variable `baseHrefLoopback`. It uses it, for example, when loading dynamic images into PDF, such as charts or previews.

When exporting via `/topdf/` or `/to.pdf/` WebJET CMS renders the page internally in the visitor's current session. The language of the exported page is used only for creating the PDF. The visitor's language is preserved in the session and in the cookie. This also applies when printing via `_printAsPdf=true`.

WebJET CMS will also internally render the order details in the confirmation email and in the [order status change notification](../../redactor/apps/eshop/invoice/README.md#card-notification). You do not need `baseHrefLoopback` to render these templates.

If you are using your own version `/components/basket/invoice_email.jsp`, read the customer data from the order according to the parameters `invoiceId` and `auth`. When sending a notification from the administration, the template has access to the administrator session. Therefore, the data of the logged-in user may not belong to the customer.

If the website is accessible directly on the given node via `http://127.0.0.1:8080`, set this address as fixed. WebJET CMS will then connect directly to the local Tomcat without going through LB.

```properties
baseHrefLoopback=http://127.0.0.1:8080
```

Specify the protocol, address, and port, if any, without the trailing slash. For example, if the application is deployed under path `/webjet`, use `http://127.0.0.1:8080/webjet`.

- If `baseHrefLoopback` is empty, WebJET CMS will use `httpServerName`. If both values ​​are empty, it will derive the domain from the current HTTP request.
- For multiple domains, you can use `http://SERVER_NAME:8080` for example. WebJET CMS will replace `SERVER_NAME` with the server name from the current request. For background tasks without HTTP requests, use a fixed address.
- If you also use `natUrlTranslate`, check that the address translation rules do not change the target of the internal connection.

!> **Important** – If the domain is derived from the request, allow only domains served by the given website on input. When using LB, validate `Host` and overwrite `X-Forwarded-Host` with the validated value. Otherwise, the visitor may influence which server WebJET CMS connects to.

### Verifying the setting

In both modes, verify the visitor's IP address in the audit and check the domain and protocol in the links generated by WebJET CMS. An example of NGINX configuration and detailed verification procedure can be found in the [Load Balancer Setup](../../sysadmin/pentests/README.md#load-balancer-setup).

After setting `baseHrefLoopback`, generate a PDF page with a dynamic chart, for example, and check that the chart is displayed. For multiple domains, verify that the correct website content is loaded for each domain.

Next, continue following the instructions for [template setup](../../frontend/setup/README.md).
