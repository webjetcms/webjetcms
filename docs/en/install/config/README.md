# Basic configuration

Most commonly used [configuration variables](../../admin/setup/configuration/README.md).

## Logging

The [Logback](http://logback.qos.ch/) library is used for logging, which allows detailed logging settings for individual java packages. [ConsoleAppender](https://logback.qos.ch/manual/appenders.html#ConsoleAppender) is used, but it is also possible to set [FileAppender](https://logback.qos.ch/manual/appenders.html#FileAppender) or [RollingFileAppender](https://logback.qos.ch/manual/appenders.html#RollingFileAppender). The configuration file is in `WEB-INF/classes/logback.xml`, but for basic settings the following configuration variables can be used:

- `logLevel` - ​​basic logging level, can have the value `debug` for detailed logging, or `normal` for production deployment.
- `logLevels` - ​​list of java packages with logging level (each on a new line), e.g.:

```txt
sk.iway=DEBUG
sk.iway.iwcm=WARN
org.springframework=WARN
```

If necessary, it is possible to set up/implement your own [Appender](https://logback.qos.ch/manual/appenders.html). This can send logs, for example, to an external system for log analysis. Directly `Logback` provides `Appender` among others for [Syslog](https://logback.qos.ch/manual/appenders.html#SyslogAppender) or [SMTP](https://logback.qos.ch/manual/appenders.html#SMTPAppender). If necessary, it is possible to create your own [Appender](https://logback.qos.ch/manual/appenders.html#WriteYourOwnAppender).

## HTTP/HTTPS proxy

If the server accesses the Internet through a proxy, set the configuration variables `proxyHost` and `proxyPort`, or `proxyUser` and `proxyPassword`. For a separate HTTPS proxy, use `proxyHostHttps` and `proxyPortHttps` ; without separate settings, the HTTP proxy will be used. Changes to these settings and exceptions require a restart of the application server.

The variable `proxyHostsException` specifies the hosts to which WebJET connects directly. Exceptions apply equally to HTTP and HTTPS. Separate entries with a comma or `|`, or a combination of both. Spaces around entries are removed and empty entries are ignored. For example:

```text
localhost, *.firma.sk | 127.*
```

The entire host is matched in a case-insensitive manner; port, path, and URL parameters do not affect the match. The wildcard patterns correspond to [Java 17 `http.nonProxyHosts`](https://docs.oracle.com/en/java/javase/17/docs/api/java.base/java/net/doc-files/net-properties.html#http.nonProxyHosts):

| Pattern | Connecting directly |
| --- | --- |
| `api.company.sk` | Only host `api.firma.sk`, even when written `API.FIRMA.SK`. |
| `*.company.sk` | Subdomains, e.g. `api.company.sk` ; not `company.sk` or `api.company.sk.evil.sk`. |
| `127.*` | Hosts starting with `127.`, e.g. `127.0.0.1`. |
| `*company*` | Hosts containing `company`. |
| All valid hosts. | `[::1]` |
| IPv6 loopback address; write IPv6 addresses in square brackets. | IPv6 loopback adresa; IPv6 adresy zapisujte v hranatých zátvorkách. |

A wildcard is one asterisk at the beginning and one at the end of the pattern, or a single `*`. The asterisks inside are literal: `api*service.sk` does not match `api-service.sk`. These are not general regular expressions; the period, square brackets, `+`, `?` and other characters are evaluated literally.

WebJET does not add automatic exceptions for `localhost` or loopback addresses. An empty list means that the WebJET selector also routes these requests through the configured proxy. A non-empty normalized list is also written to the JVM property `http.nonProxyHosts` with the separator `|` during initialization. An empty list does not overwrite an existing JVM value. Additionally, clients using the default Java selector can invoke its automatic loopback exceptions.

## Allowed domains for redirects

In the `allowedExternalHosts` setting, you can allow external HTTP and HTTPS addresses for return from Q&A, Survey, classic forms, and the antispam protection disable page. If the list is empty, only local paths are allowed. The list also applies to tracked links in bulk emails when `replaceExternalLinks` is enabled.

Enter domain names without the protocol and path. The following example uses one domain per line. You can also separate domains with a comma.

```text
example.com
portal.example.net
```

Each entry allows the specified domain and its subdomains. The first entry will allow `https://www.example.com/kontakt/` as well. The second will allow `help.portal.example.net`, for example. You would need a separate entry to redirect to `shop.example.net`.

## Sending emails

SMTP is set by WebJET CMS configuration variables. At startup, it is also possible to use parameters with the prefix `webjet.`, for example `-Dwebjet.smtpServer=smtp.example.com`. Direct JVM properties `mail.smtp.*` are not downloaded. Each sending uses its own settings and mail session so that applications on a common application server do not affect each other.

To send emails, you need to set up the SMTP server correctly:

- `smtpServer` - ​​SMTP server address for sending emails.
- `smtpUseSSL` - ​​setting to `true` will enable the use of SSL.
- `smtpUseTLS` - ​​`TLS` authentication - if port is 587, `smtpUseTLS` must be `true`.
- `smtpTLSVersion` - ​​version `TLS` for smtp connection.
- `smtpAuthMechanism` - ​​authorization mechanism for the SMTP server (e.g. `NTLM XOAUTH2`), if empty, the default mechanism of the JavaMail library will be used. Sets the value to `mail.smtp.auth.mechanisms`. To force the use of `NTLM/v2` before `BASIC`, set the value to `NTLM`. To support `OAuth`, set the value to `XOAUTH2`.
- `smtpUser` - ​​login name.
- `smtpPassword` - ​​password.
- `smtpPort` - ​​port for connecting to the SMTP server.
- `useSMTPServer` - ​​disable sending emails (e.g. for cluster nodes that do not have an available SMTP server).
- `sendMailSaveEmail` - ​​if set to `true`, system emails and emails from [classic and multi-step forms](../../redactor/apps/form/README.md#possible-configuration-variables) are saved as `.eml` files instead of being sent via SMTP. With `useSMTPServer=false`, deferred sending takes precedence.
- `sendMailSaveEmailPath` - ​​directory for saved files `.eml`, default `/WEB-INF/tmp/emails` ; for development environment you can use for example `/files/protected/emails`. If the directory does not exist, it will be created; if it cannot be written to, the form submission will be reported as failed.
- `smtpConnectionTimeoutMillis` - ​​number of milliseconds to wait for an SMTP connection to be established.
- `emailProtectionSenderEmail` - ​​set the email address that will be used as the sender email for all emails if SMTP does not have `OPEN RELAY` set. The typical value is `noreply@domena.sk`. When set, the entered email address is set to the header of each email in `FROM` and the originally set value from `FROM` is set to `REPLY-TO`.

For mass email, you can also set:

- `dmailWaitTimeout` - ​​speed of sending emails from bulk email in milliseconds. By default set to 5000, which means that the email is sent once every 5 seconds. If you reduce the value, the web server and SMTP server will be more loaded when sending emails. The value will only take effect after the server is restarted.
- `dmailBadEmailSmtpReplyStatuses` - ​​a comma-separated list of terms returned from the SMTP server for which the email will not be retried.

For various system notifications, it is possible to set the sender's name and email:

- `defaultSenderName` - ​​sender name - for example, company name
- `defaultSenderEmail` - ​​sender's email address - for example `no-reply@company-name.com`

The configuration value can be set specifically for modules using a prefix, such as `reservationDefaultSenderEmail`. If such a value exists, it will be used in preference to the value `defaultSenderEmail`. The following prefixes can be used:

- `dmail` - ​​sender of the new mass email.
- `formmail` - ​​notification sender for the visitor who filled out the form.
- `reservation` - ​​sender of reservation approval/rejection.
- `passwordReset` - ​​sender of the email for changing the user's password.

### Amazon SES setup

For bulk email, we recommend using [Amazon Simple Email Services/SES](https://aws.amazon.com/ses/) for better email delivery. Originally, WebJET CMS used API access, which was activated by setting the config variable `useAmazonSES` to the value `true`, but now the [standard SMTP protocol](https://docs.aws.amazon.com/ses/latest/dg/send-email-smtp.html) in Amazon SES is used:

- Select the [SMTP server address](https://docs.aws.amazon.com/general/latest/gr/ses.html) for your region and set it to the config variable `smtpServer`, e.g. `email-smtp.eu-west-1.amazonaws.com`. The tables on the page are scrollable, only the US region is visible at first, don't be afraid to scroll the table.
- Create [credentials](https://docs.aws.amazon.com/ses/latest/dg/smtp-credentials.html) for the SMTP server and set them to the config variables `smtpUser` and `smtpPassword`, select Encrypt for the password.
- On the [Amazon SES](https://console.aws.amazon.com/ses/) page, in the `SMTP settings` section, you can also see the individual ports through which it communicates for the selected region. Typically, it is necessary to enable communication on port 587 at `firewall`.
- For a new project, after testing, request an increase in email sending limits, they are set low by default.
- Set config variable `smtpUseTLS` to `true`.
- In [Amazon SES](https://console.aws.amazon.com/ses/) in the `Identities` section, you need to verify the domain identity and set the `DKIM` keys.
- Delete the config variable `useAmazonSES` if you have it set (for older projects where API access was originally used).
- Restart the application server.
- Try sending an email, verify in the email headers that it was actually sent via Amazon SES.

Sending via Amazon SES sets `DKIM` headers and ensures higher email deliverability.

## Cluster

In the case of a cluster installation, WebJET needs to know that it is running in a cluster and synchronize its internal caches.

It can run in `auto` mode, when it does not need a list of nodes, or in a mode where it has them listed exactly.

### Auto mode

The easiest way is to run in auto mode, set the config variable `clusterNames` to the value `auto` and restart the server. In this case, the first value found from: will be used as the node name/`nodu`

- ENV variable `HOSTNAME` server
- call value `InetAddress.getLocalHost().getHostName()` - ​​computer domain name
- call value `InetAddress.getLocalHost().getHostAddress()` - ​​computer IP address
- value `"auto-"+Tools.getNow()`

WebJET CMS will use the first 16 characters. If the pod names in Kubernetes differ only at the end, set `clusterHostnameTrimFromEnd=true`. The last 16 characters will be used.

Check that each node has a **unique name** even after truncation. With `luceneIndexDir=auto` and the global `cloudStaticFilesDir` set, this name is also determined by the [Lucene index directory](../../redactor/apps/search/README.md#lucene-index-repository). If the node name changes during [pod swapping in Kubernetes](../../redactor/apps/search/README.md#replacing-pods-in-kubernetes), the index must be created in the new directory or the original index must be transferred to it. Regularly check and clean the directories of defunct nodes on persistent storage.

When restoring the configuration or cache, you can find the sender in the `node_source` column of the `cluster_refresher` table in the format `menoUzla:UUID`. The sender's name contains at most the first 16 characters of the value `clusterMyNodeName`. The full name of the recipient is used in the `node_name` column to deliver the addressed notification. Each WebJET instance receives its own UUID at startup. Thanks to this, it skips its own notification and takes over the change from another node with the same name. Older notifications without a UUID are processed by all relevant nodes.

The configuration variable `clusterAutoRandomDelay` sets the maximum random delay time in milliseconds added in `clusterNames=auto` mode when starting `ClusterRefresher`, `Sender` and before starting `CRON` tasks. It helps to distribute the start of tasks across cluster nodes and reduce the risk of database `deadlock`. The value `0` disables the delay completely.

### Exact list of nodes

If you have a stable configuration of running nodes/`nodes` set the conf. variable:

- `clusterNames=node1,node2,node3` - ​​comma-separated list of nodes from 1 to N

You need to define the `ID` node externally for each node, you cannot do this via Settings->Configuration because all nodes would have the same name.

We recommend setting the value via the `-DwebjetNodeId=1` parameter, or in another way via [external configuration](../external-configuration.md).

### Other conf. variables

- `clusterRefreshTimeout` - ​​node synchronization interval in ms, default `5000ms`. For production, a value of 60000 (1 minute) is usually sufficient to reduce load.
- `clusterMyNodeType` - ​​node type - `full` = administration and presentation part, `public`=only presentation part without administration.
- `senderRunOnNode` - ​​if set to a non-empty value, it contains a list of cluster nodes on which mass email sending is triggered (e.g. node1 or node1,node2). We recommend triggering sending only on the administration node.

## Primary key generator

For some parts, a primary key generator has historically been used, the following values ​​can be set:

- `pkeyGenIncrement` - ​​the value by which it is increased.
- `pkeyGenOffset` - ​​offset value for the cluster.
- `pkeyGenBlockSize` - ​​block selection size for the primary key generator. Default value is 10, for a server with high load we recommend setting it to a higher value (100 - 1000).

To avoid conflicts in the cluster configuration, the value `pkeyGenOffset` is used for the offset by nodes. For example, the value `pkeyGenIncrement` is set to 5 and `offset` to 0-5 for individual nodes.

In `auto` cluster mode, it is not possible to use `pkeyGenOffset`, therefore the specified block is allocated in the transaction and if `deadlock` occurs, the attempt is repeated a maximum of 5 times with an exponentially increasing delay from 50 ms (`50 * 2^attempt`) and with a random component (jitter).

## Licenses

For some libraries, you may need to purchase additional licenses to use them:

- `amchartLicense` - ​​license number for the [amCharts](https://www.amcharts.com) library for displaying charts, after setting the license key, the amCharts logo will not be displayed in the chart.
