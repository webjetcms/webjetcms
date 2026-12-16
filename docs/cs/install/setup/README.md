# Zřízení nové instalace

Při nové instalaci WebJET CMS můžete prázdnou databázi naplnit přes instalační formulář. Setup můžete spustit lokálně i vzdáleně. Před startem jej musíte výslovně povolit a nastavit přihlašovací token.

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

## Aktivace režimu setup

Při běžném startu je setup vypnut. Pokud se WebJET nedokáže připojit k databázi, instalační formulář se automaticky nezpřístupní. Na úspěšně inicializovaném WebJETu zůstává setup vypnutý i při nastaveném přepínači. Obnova licence má vlastní postup a nevyžaduje zapnutí setupu.

Token musí mít **alespoň 16 znaků a nejvýše 72 bajtů v kódování UTF-8**. Znak s diakritikou může zabírat více bajtů. Doporučujeme náhodný token se 64 hexadecimálními znaky. V prostředí, ve kterém spouštíte Tomcat, jej vygenerujete a nastavíte bez vypsání do konzole následujícími příkazy.

```sh
export WEBJET_SETUP_ENABLED=true
export WEBJET_SETUP_TOKEN="$(openssl rand -hex 32)"
```

Odpovídající vlastnosti JVM jsou `webjet.setup.enabled` a `webjet.setup.token`. Token uložte do správce tajemství, ze kterého jej můžete bezpečně získat při přihlášení. Pokud token chybí, je prázdný nebo nesplňuje požadavky na délku, instalátor se nespustí.

!> **Důležité** – Při vzdálené instalaci povolte přístup pouze přes HTTPS a omezte jej na správce. Token nevkládejte do URL adresy, repozitáře ani logů. V clusteru spusťte během instalace pouze jeden uzel.

## Naplnění DB schématu

1. Spusťte Tomcat s nastavenými proměnnými pro setup.
2. V prohlížeči otevřete `https://MENO-SERVERA/wjerrorpages/setup/setup`. Při místní instalaci můžete použít [localhost](http://localhost/wjerrorpages/setup/setup).
3. Na přihlašovací stránce zadejte uživatelské jméno `setup` a jako heslo použijte hodnotu `WEBJET_SETUP_TOKEN`. Tento účet platí pouze pro instalaci.
4. Po přihlášení se zobrazí instalační formulář.

![](./setup.png)

- Zkontrolujte databázový server, port, název databáze a uživatele. WebJET je může předvyplnit ze souboru `poolman.xml`. Zadejte heslo a zkontrolujte doplňkové parametry JDBC. Hesla se nepředvyplňují ani po chybě. Z parametrů se předvyplní pouze `currentSchema` pro PostgreSQL nebo `encoding` pro Microsoft SQL Server.
- WebJET ověří připojení podle údajů ve formuláři. Soubor `poolman.xml` vytvoří až po úspěšném připojení. Pokud soubor již existuje, WebJET jej použije při plnění databáze i při startu. Chybná data ve stávajícím souboru opravte přímo v něm.
- Zadejte jedinečný název instalace bez mezer a diakritiky, například `interway2023`. U komerční verze zadejte také licenční číslo.
- Klepněte na **OK**. WebJET naplní databázi podle `/WEB-INF/sql/blank_web_DBTYPE.sql` a zobrazí potvrzení.

![](./setup-saved.png)

Po úspěšné instalaci WebJET ukončí přihlašovací relaci a zablokuje další spuštění setupu až do restartu. Při chybě můžete data opravit a uložení zopakovat.

1. Zastavte aplikační server.
2. Odstraňte `WEBJET_SETUP_ENABLED` a `WEBJET_SETUP_TOKEN` z prostředí serveru nebo odstraňte odpovídající vlastnosti JVM.
3. Znovu spusťte aplikační server v běžném režimu.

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

Při přímém přístupu na Tomcat ponechte výchozí hodnotu `serverBeyoundProxy=false`. Pokud používáte reverzní proxy nebo load balancer (LB), vyberte, kde se zpracují HTTP hlavičky.

- **Tomcat s `RemoteIpValve`** – ponechte `serverBeyoundProxy=false`. V Tomcate nastavte adresy důvěryhodných proxy. Tento režim použijte i tehdy, když se klienti mohou připojit na Tomcat přímo z interní sítě nebo VPN.
- **WebJET CMS** – nastavte `serverBeyoundProxy=true` až po omezení přístupu na konektor Tomcatu výhradně na důvěryhodné proxy. V tomto režimu nepoužívejte `RemoteIpValve`.

!> **Důležité** – WebJET CMS při `serverBeyoundProxy=true` sám neověřuje odesílatele hlaviček. Na vstupním LB odmítněte požadavky s neznámou doménou v hlavičce `Host` a přepište hodnoty `X-Forwarded-*` dodané klientem. Jinak může klient ovlivnit IP omezení, záznamy v auditu i doménu použitou při stahování obrázků do e-mailů.

Tabulka uvádí hodnoty pro jeden LB, na který se návštěvník připojuje přímo.

| HTTP hlavička | Hodnota předána aplikačnímu serveru |
| --- | --- |
| `Host` | Pokud to směřování na uzel umožňuje, zachovejte ověřenou doménu webu. |
| `X-Forwarded-Host` | Původní ověřená doména webu, i když LB v hlavičce `Host` posílá interní adresu uzlu. |
| `X-Forwarded-For` | Zdrojová IP adresa spojení návštěvníka s LB. Ve WebJET CMS název hlavičky určuje `xForwardedForHeader`. |
| `X-Forwarded-Proto` | Protokol mezi návštěvníkem a LB (`http` nebo `https`), i když LB komunikuje s Tomcatem přes HTTP. Ve WebJET CMS název hlavičky určuje `requestIsSecureHeaderName`. |

### Nastavení RemoteIpValve v Tomcate

Pokud hlavičky zpracovává Tomcat, ve WebJET CMS ponechte `serverBeyoundProxy=false`. V souboru `conf/server.xml` vložte do elementu `<Host>` pro daný web následující `<Valve>`. Příklad pro Tomcat 11.0.13 a novější předpokládá, že LB posílá v hlavičce `Host` interní adresu uzlu.

```xml
<Valve className="org.apache.catalina.valves.RemoteIpValve"
       internalProxies="192.0.2.10/32"
       remoteIpHeader="X-Forwarded-For"
       protocolHeader="X-Forwarded-Proto"
       hostHeader="X-Forwarded-Host" />
```

- V `internalProxies` nahraďte `192.0.2.10` zdrojovou IP adresou LB, kterou vidí Tomcat. Přípona `/32` označuje jedinou adresu IPv4. Pokud atribut vynecháte, [Tomcat ve výchozím nastavení důvěřuje i privátním sítím](https://tomcat.apache.org/tomcat-11.0-doc/config/valve.html#Remote_IP_Valve).
- Pokud LB v hlavičce `Host` zachovává ověřenou doménu webu, atribut `hostHeader` vynechejte.
- Ve starších verzích řady 11.0 použijte místo zápisu CIDR regulární výraz `internalProxies="192\.0\.2\.10"`. Celý příklad s elementem `<Host>` naleznete v [externí konfiguraci](../external-configuration.md#context-parametr).

Po změně `server.xml` restartujte Tomcat.

### Interní HTTP spojení a baseHrefLoopback

Pokud WebJET CMS načítá obsah z vlastního webu přes HTTP, základní adresu pro tato spojení můžete nastavit v části **Nastavení → Konfigurace** v proměnné `baseHrefLoopback`. Využívá ji například při načítání dynamických obrázků do PDF, jako jsou grafy nebo náhledy.

Při exportu přes `/topdf/` nebo `/to.pdf/` WebJET CMS vykreslí stránku interně v aktuální relaci návštěvníka. Jazyk exportované stránky použije pouze k vytvoření PDF. Jazyk návštěvníka v pořadu i v cookie zůstane zachován. Platí to i při tisku přes `_printAsPdf=true`.

WebJET CMS interně vykreslí i detail objednávky v potvrzovacím e-mailu a v [notifikaci o změně stavu objednávky](../../redactor/apps/eshop/invoice/README.md#karta-notifikace). K vykreslení těchto šablon nepotřebujete `baseHrefLoopback`.

Pokud používáte vlastní verzi `/components/basket/invoice_email.jsp`, údaje zákazníka načtěte z objednávky podle parametrů `invoiceId` a `auth`. Při odeslání oznámení z administrace má šablona přístup k relaci administrátora. Údaje přihlášeného uživatele proto nemusí patřit zákazníkovi.

Pokud je web dostupný přímo na daném uzlu přes `http://127.0.0.1:8080`, nastavte tuto adresu jako pevnou. WebJET CMS se poté připojí přímo k lokálnímu Tomcatu bez přechodu přes LB.

```properties
baseHrefLoopback=http://127.0.0.1:8080
```

Uveďte protokol, adresu a případný port bez koncového lomítka. Pokud je aplikace nasazena pod cestou `/webjet`, použijte například `http://127.0.0.1:8080/webjet`.

- Je-li `baseHrefLoopback` prázdné, WebJET CMS použije `httpServerName`. Pokud jsou obě hodnoty prázdné, doménu odvodí z aktuálního HTTP požadavku.
- U více domén můžete použít například `http://SERVER_NAME:8080`. WebJET CMS nahradí `SERVER_NAME` názvem serveru z aktuálního požadavku. Pro úlohy na pozadí bez HTTP požadavku použijte pevnou adresu.
- Pokud používáte i `natUrlTranslate`, zkontrolujte, zda pravidla pro překlad adres nemění cíl interního spojení.

!> **Důležité** – Pokud se doména odvozuje z požadavku, povolte na vstupu pouze domény obsluhované daným webem. Při použití LB ověřte `Host` a přepište `X-Forwarded-Host` ověřenou hodnotou. Jinak může návštěvník ovlivnit, na který server se WebJET CMS připojí.

### Ověření nastavení

V obou režimech ověřte IP adresu návštěvníka v auditu a v odkazech generovaných WebJET CMS zkontrolujte doménu i protokol. Příklad konfigurace NGINX a podrobný postup ověření naleznete v části [Nastavení Load Balanceru](../../sysadmin/pentests/README.md#nastavení-load-balanceru).

Po nastavení `baseHrefLoopback` vygenerujte například PDF stránky s dynamickým grafem a zkontrolujte, zda se graf zobrazil. U více domén ověřte pro každou z nich, že byl načten obsah správného webu.

Dále pokračujte podle návodu pro [nastavení šablon](../../frontend/setup/README.md).
