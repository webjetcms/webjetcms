# Zřízení nové instalace

Návod na zřízení nové instalace/čisté databáze pro nový projekt ve WebJETu. Instalace je z bezpečnostních důvodů povolena pouze na doméně `localhost`, po instalaci můžete používat standardní doménové jméno.

## Předpoklady

- lokálně funkční WebJET (nakonfigurován Tomcat, web aplikace)
- přístup na DB server s právy pro zřízení nového DB schématu (nebo již zřízené DB schéma)

!>**Upozornění:** pokud zřizujete novou instalaci použijte jako základ repozitář [basecms](https://github.com/webjetcms/basecms) ne repozitář [webjetcms](https://github.com/webjetcms/webjetcms). Rozdíl je v tom, že `basemcs` je základní projekt použití WebJET CMS s možností vlastního [designu webových stránek](../../frontend/README.md) a programování [zákaznických aplikací](../../custom-apps/README.md). Repozitář `webjetcms` je určen pro programátora jádra WebJET CMS a vyžaduje [složitější nastavení](../../developer/install/README.md).

## Základní požadavky na server

- Server s minimálně 8 GB paměti (pro aplikace s větší zátěží minimálně 12GB), procesor alespoň `Dual Core 2 GHz` (pro servery s větší zátěží Quad core), místo na disku alespoň 40GB.
- Databáze `MariaDB 10.11+` nebo `MySQL 8.4+` (s kódováním UTF-8), nebo databáze `Microsoft SQL 2012+` nebo databáze `Oracle 11g+` nebo `PostgreSQL 16+`.
- Aktuální verze WebJET CMS vyžaduje [OpenJDK 17](https://adoptium.net/temurin/releases/) a aplikační server [Apache Tomcat 11](https://tomcat.apache.org/download-11.cgi). Požadavky starších vydání naleznete v [přehledu verzí](../versions.md).
- Připojení na SMTP server pro posílání emailů.
- Funkční DNS server.
- Pro urychlení generování náhledových obrázků doporučujeme nainstalovanou knihovnu [ImageMagick](https://imagemagick.org/script/download.php).

!>**Microsoft SQL Server:** podporována je verze 2012 nebo novější. Starší verze nejsou podporovány.

!>**MariaDB a MySQL:** od verze WebJET CMS 2026.0 jsou minimálně podporovány verze MariaDB 10.11 LTS a MySQL 8.4 LTS. Před aktualizací WebJET CMS na starším databázovém serveru nejprve aktualizujte databázi podle migračního postupu jejího výrobce. Používejte aktuální opravné vydání podporované řady. Požadavky na databázi pro [sémantické vyhledávání](../../custom-apps/apps/rag/semantic-search/README.md) posuzujte samostatně.

Spojení přes MariaDB Connector/J musí používat kódování `utf8`, `utf8mb3` nebo `utf8mb4` ; doporučujeme `utf8mb4`. Ovladač 3.5.10 odmítá přepnutí spojení na jiné kódování a při autentizaci PAM vyžaduje TLS nebo lokální Unix socket. Při vlastní konfiguraci ověřte také TLS certifikáty a přístup přes spojení nastavené pouze pro čtení.

Pro instalace produktů jako je `NET, LMS, DSK` jsou uvedeny minimální požadavky vhodné pro instalace do 50 uživatelů (současně pracujících 25). Pro vyšší počet uživatelů je třeba vhodně navýšit paměť RAM i CPU – pro každých dalších současně pracujících 50 uživatelů +4GB paměti a 1CPU. Pro více než 200 uživatelů doporučujeme clusterové řešení.

Pro instalace produktů jako je `NET, LMS, DSK` je na serveru třeba povolit `websocket` spojení a instalovat server [RabbitMQ](https://www.rabbitmq.com/).

## Vytvoření DB schématu

- připojte se na DB server a vytvořte novou databázi / schéma (pokud ještě není zřízena)
- v souboru `src/main/resources/poolman.xml` v gradle projektu, nebo `/WEB-INF/classes/poolman.xml` při použití hotového WAR souboru, nastavte databázové připojení:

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

Podporovány jsou následující XML elementy:

- `dbname` - ​​jméno databázového připojení, pro WebJET CMS tabulky musí mít hodnotu `iwcm`, v XML ale můžete nastavit více `datasource` elementů a vytvořit tak připojení i do dalších databází, nastavte sem unikátní jméno
- `driver` - ​​java třída databázového ovladače
- `url` - ​​URL adresa ve formátu pro `JDBC` připojení
- `username` - ​​přihlašovací jméno
- `password` - ​​přihlašovací heslo

Volitelně lze nastavit:

- `minimumSize` - ​​minimální počet neustále otevřených databázových spojení (výchozí 0)
- `maximumSize` - ​​maximální počet otevřených databázových spojení (výchozí 50)
- `autoCommit` - ​​pokud je nastaveno na `true` nastaví se `connection.setAutoCommit(true);`, po nastavení na `false` je třeba transakci ukončit programově (výchozí `false`)
- `readOnly` - ​​nastavte na `true` pokud je databázové spojení určeno pouze pro čtení dat (výchozí `false`)
- `transactionIsolation` - ​​nastavení [izolace transakcí](https://github.com/brettwooldridge/HikariCP?tab=readme-ov-file#infrequently-used) (výchozí prázdné)
- `connectionTimeout` - ​​počet sekund, kdy je spojení považováno za neuzavřené (výchozí 300), nastavuje hodnotu `LeakDetectionThreshold`
- `testQuery` - ​​testovací SQL výraz pro ověření funkčnosti spojení. Pro `JDBC` ovladače v4 se používá volání `isValid()`, pro starší ovladače je třeba nastavit. Hodnota `true` nastaví výchozí výraz `SELECT 1` (použije se automaticky pro `jtds` ovladač). Je ale možné nastavit váš vlastní SQL výraz.
- `hikariProperties` - ​​umožní nastavit další vlastnosti [HikariCP](https://github.com/brettwooldridge/HikariCP?tab=readme-ov-file#gear-configuration-knobs-baby) ve formátu `properties`

Příklad nastavení specifických vlastností:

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

## Naplnění DB schématu

WebJET obsahuje vestavěnou konfiguraci, která umí naplnit prázdné DB schéma.

- spusťte WebJET / Tomcat
- při startu WebJET zahlásí chybu (více chyb)

```log
[27.11 8:32:49 {webjet} {InitServlet}] -----------------------------------------------
[27.11 8:32:49 {webjet} {InitServlet}] WebJET initializing, root: ...
[27.11 8:32:49 {webjet} {InitServlet}]
[27.11 8:32:49 {webjet} {InitServlet}] Checking database connection:
[27.11 8:32:49 {webjet} {InitServlet}]    Database connection: [OK]
java.sql.SQLSyntaxErrorException: Table 'MENO-SCHEMY._conf_' doesn't exist
...
[27.11 8:32:49 {webjet} {InitServlet}] ERROR: Server not configured.
[27.11 8:32:49 {webjet} {InitServlet}] ERROR: Server not configured.
[27.11 8:32:49 {webjet} {InitServlet}] ERROR: Server not configured.
...
```

Při pokusu o přihlášení nebo přístup k webové stránce WebJET zobrazí chybové hlášení:

![](./error.png)

- V prohlížeči otevřete URL adresu [instalace](http://localhost/wjerrorpages/setup/setup).

> WebJET vše co začíná na `/wjerrorpages/` zpracuje i když není nastartován. Automaticky poskytuje statický soubor [/wjerrorpages/dberror.html](http://localhost/wjerrorpages/dberror.html) při jakémkoli GET požadavku. V adresáři `/wjerrorpages/` lze mít i obrázky, doporučujeme je ale raději vložit přes `data:` zápis přímo do `dberror.html`.

- Výše ​​uvedená URL má výjimku a je povoleno její použití i při nekorektně nastartovaném WebJETu (ale jen na doméně `localhost` nebo `iwcm.interway.sk`).
- Zobrazí se vám dialog instalace WebJETu:

![](./setup.png)

- Zkontrolujte/zadejte údaje pro nastavení databázového připojení (předvolí se hodnoty ze souboru poolman.xml). Instalace vytváří spojení přímo na uvedené hodnoty (ignoruje hodnoty v poolman.xml), proto je potřebuje. Pokud ale soubor `poolman.xml` již existuje, nepřepíše jej, tedy pro další start se už použijí hodnoty v `poolman.xml`. Pokud soubor neexistuje, vytvoří se podle zadaných hodnot.
- Zadejte unikátní název instalace (bez mezer a diakritiky, např. `interway2023`) a licenční číslo (pokud nepoužíváte Open Sorce verzi) a zkontrolujte ostatní hodnoty.
- Klepněte na OK pro spuštění instalace. Pokud validace zadaných hodnot proběhne úspěšně, uvidíte následující hlášení:

![](./setup-saved.png)

Na pozadí WebJET naplní iniciální data (podle `/WEB-INF/sql/blank_web_DBTYPE.sql`) a následně provede restart. Pokud se restart neprovede automaticky (server nemá nastaveno automatické restartování) restartujte aplikační server manuálně.

V logu byste měli vidět něco jako:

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

Po restartu se provede aktualizaci schématu podle `autoupdate.xml`:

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

V tomto momentě je WebJET inicializován a spuštěn do standardního stavu.

## Přihlášení do administrace

Přihlaste se do [admin sekce](http://localhost/admin/) se jménem ```admin``` a heslem ```heslo```:

![](./first-login.png)

WebJET vás vyzve ke změně hesla:

![](./change-password.png)

Po přihlášení se vám na úvodní obrazovce může zobrazit hlášení, že nebyla provedena konverze databáze. Klikněte na linku [Spustit konverzi](http://localhost/admin/update/update_webjet7.jsp) pro konverzi databáze. Pokud se vám hlášení nezobrazí, je instalační databáze již připravena v novém formátu, pokračujte [nastavením práv](#nastavení-práv).

![](./main-page.png)

Ve stránce s konverzí spusťte na konci [hashování hesel](http://localhost/admin/update/update_passwords.jsp) pro přepnutí režimu ukládání hesel na bezpečný `hash`.

Také doporučujeme smazat `STAT` tabulky jak je uvedeno ve stránce (nejsou potřebné), například vložením příkazů do [/admin/updatedb.jsp](http://localhost/admin/updatedb.jsp).

```sql
DROP TABLE stat_browser;
DROP TABLE stat_country;
DROP TABLE stat_site_days;
DROP TABLE stat_site_hours;
DROP TABLE stat_doc;
DROP TABLE stat_views;
```

Zavřete kartu, ve které máte konverzi.

## Nastavení práv

V původním okně přejděte do části [Uživatelé -> Seznam uživatelů](http://localhost/admin/v9/users/user-list/), pomocí navigace v levém menu.

![](./users.png)

Otevřete si editaci **admin** uživatele. Po zobrazení okna zkontrolujete v kartách **Osobní údaje** a **Kontaktní údaje** své údaje.

![](./user-edit.png)

V kartě **Práva** povolte potřebná práva. Minimálně přidejte práva:

- Konfigurace
- Konfigurace - zobrazení všech proměnných

![](./user-perms.png)

Po nastavení práv se odhlaste pro aplikování nových práv a znovu se přihlaste. Po přihlášení přejděte do sekce [Nastavení/Konfigurace](http://localhost/admin/v9/settings/configuration/) a nastavte následující konf. proměnné:

- Můžete nastavit proměnnou `logLevel` na hodnotu `debug` pro podrobnější logování.
- Doporučujeme nastavit proměnnou `webEnableIPs` na seznam prefixů IP adres, ze kterých budete na web před spuštěním přistupovat (např. 127.0.0.1,10.,192.168.,195.168.35.4,195.168.35.5).

## Reverzní proxy a load balancer

Při přímém přístupu k Tomcatu ponechte výchozí hodnotu `serverBeyoundProxy=false`. Pokud používáte reverzní proxy nebo load balancer (LB), zvolte, kde se budou zpracovávat HTTP hlavičky.

- **Tomcat s `RemoteIpValve`** – ponechte `serverBeyoundProxy=false`. V Tomcatu nastavte adresy důvěryhodných proxy. Tento režim použijte i v případě, že se klienti mohou připojit k Tomcatu přímo z interní sítě nebo VPN.
- **WebJET CMS** – nastavte `serverBeyoundProxy=true` až po omezení přístupu ke konektoru Tomcatu výhradně na důvěryhodné proxy. V tomto režimu nepoužívejte `RemoteIpValve`.

!> **Důležité** – WebJET CMS při `serverBeyoundProxy=true` sám neověřuje odesílatele hlaviček. Na vstupním LB odmítněte požadavky s neznámou doménou v hlavičce `Host` a přepište hodnoty `X-Forwarded-*` dodané klientem. Jinak může klient ovlivnit IP omezení, záznamy v auditu i doménu použitou při stahování obrázků do e-mailů.

Tabulka uvádí hodnoty pro jeden LB, ke kterému se návštěvník připojuje přímo.

| HTTP hlavička | Hodnota předaná aplikačnímu serveru |
| --- | --- |
| `Host` | Pokud to směrování na uzel umožňuje, zachovejte ověřenou doménu webu. |
| `X-Forwarded-Host` | Původní ověřená doména webu. Pokud LB v `Host` posílá interní adresu uzlu, při zpracování v Tomcatu nastavte v `RemoteIpValve` také `hostHeader="X-Forwarded-Host"`. |
| `X-Forwarded-For` | Zdrojová IP adresa spojení návštěvníka s LB. Ve WebJET CMS název hlavičky určuje `xForwardedForHeader`. |
| `X-Forwarded-Proto` | Protokol mezi návštěvníkem a LB (`http` nebo `https`), i když LB komunikuje s Tomcatem přes HTTP. Ve WebJET CMS název hlavičky určuje `requestIsSecureHeaderName`. |

Po nasazení ověřte IP adresu návštěvníka v auditu a doménu i protokol v odkazech generovaných WebJET CMS. Příklad konfigurace NGINX a Tomcatu i postup ověření najdete v části [Nastavení Load Balanceru](../../sysadmin/pentests/README.md#nastavení-load-balanceru).

Dále pokračujte podle návodu pro [nastavení šablon](../../frontend/setup/README.md).
