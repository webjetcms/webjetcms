# Zriadenie novej inštalácie

Pri novej inštalácii WebJET CMS môžete prázdnu databázu naplniť cez inštalačný formulár. Setup môžete spustiť lokálne aj vzdialene. Pred štartom ho musíte výslovne povoliť a nastaviť prihlasovací token.

## Predpoklady

- funkčný WebJET (nakonfigurovaný Tomcat, web aplikácia)
- prístup na DB server s právami pre zriadenie novej DB schémy (alebo už zriadená DB schéma)

!>**Upozornenie:** ak zriaďujete novú inštaláciu použite ako základ repozitár [basecms](https://github.com/webjetcms/basecms) nie repozitár [webjetcms](https://github.com/webjetcms/webjetcms). Rozdiel je v tom, že `basemcs` je základný projekt použitia WebJET CMS s možnosťou vlastného [dizajnu web stránok](../../frontend/README.md) a programovania [zákazníckych aplikácií](../../custom-apps/README.md). Repozitár `webjetcms` je určený pre programátora jadra WebJET CMS a vyžaduje [zložitejšie nastavenie](../../developer/install/README.md).

## Základné požiadavky na server

- Server s minimálne 8 GB pamäte (pre aplikácie s väčšou záťažou minimálne 12GB), procesor aspoň `Dual Core 2 GHz` (pre servery s väčšou záťažou Quad core), miesto na disku aspoň 40GB.
- Databáza `MariaDB 10.11+` alebo `MySQL 8.4+` (s kódovaním UTF-8), alebo databáza `Microsoft SQL 2012+` alebo databáza `Oracle 11g+` alebo `PostgreSQL 16+`.
- Aktuálna verzia WebJET CMS vyžaduje [OpenJDK 17](https://adoptium.net/temurin/releases/) a aplikačný server [Apache Tomcat 11](https://tomcat.apache.org/download-11.cgi). Požiadavky starších vydaní nájdete v [prehľade verzií](../versions.md).
- Pripojenie na SMTP server pre posielanie emailov.
- Funkčný DNS server.
- Pre urýchlenie generovania náhľadových obrázkov odporúčame nainštalovanú knižnicu [ImageMagick](https://imagemagick.org/script/download.php).

!>**Microsoft SQL Server:** podporovaná je verzia 2012 alebo novšia. Staršie verzie nie sú podporované.

!>**MariaDB a MySQL:** od verzie WebJET CMS 2026.0 sú minimálne podporované verzie MariaDB 10.11 LTS a MySQL 8.4 LTS. Pred aktualizáciou WebJET CMS na staršom databázovom serveri najprv aktualizujte databázu podľa migračného postupu jej výrobcu. Používajte aktuálne opravné vydanie podporovaného radu. Požiadavky na databázu pre [sémantické vyhľadávanie](../../custom-apps/apps/rag/semantic-search/README.md) posudzujte samostatne.

Spojenie cez MariaDB Connector/J musí používať kódovanie `utf8`, `utf8mb3` alebo `utf8mb4`; odporúčame `utf8mb4`. Ovládač 3.5.10 odmieta prepnutie spojenia na iné kódovanie a pri autentifikácii PAM vyžaduje TLS alebo lokálny Unix socket. Pri vlastnej konfigurácii overte aj TLS certifikáty a prístup cez spojenie nastavené iba na čítanie.

Pre inštalácie produktov ako je `NET, LMS, DSK` sú uvedené minimálne požiadavky vhodné pre inštalácie do 50 používateľov (súčasne pracujúcich 25). Pre vyšší počet používateľov je potrebné vhodne navýšiť pamäť RAM aj CPU - pre každých ďalších súčasne pracujúcich 50 používateľov +4GB pamäte a 1CPU. Pre viac ako 200 používateľov odporúčame clustrové riešenie.

Pre inštalácie produktov ako je `NET, LMS, DSK` je na serveri potrebné povoliť `websocket` spojenie a inštalovať server [RabbitMQ](https://www.rabbitmq.com/).

## Vytvorenie DB schémy

- pripojte sa na DB server a vytvorte novú databázu / schému (ak ešte nie je zriadená)
- v súbore `src/main/resources/poolman.xml` v gradle projekte, alebo `/WEB-INF/classes/poolman.xml` pri použití hotového WAR súboru, nastavte databázové pripojenie:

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

Pre novú databázu Microsoft SQL setup používa collation `Latin1_General_100_CI_AI_SC`: `Latin1_General` určuje jazykové pravidlá radenia a porovnávania, `_100` ich novšiu verziu, `CI` porovnávanie bez rozlišovania veľkosti písmen, `AI` bez rozlišovania diakritiky a `_SC` podporu doplnkových znakov Unicode. Vďaka `_SC` SQL Server spracuje UTF-16 surrogate pair ako jeden znak, čo je dôležité napríklad pre emoji a ďalšie znaky mimo základnej viacjazyčnej roviny; podrobnosti uvádza dokumentácia Microsoftu [Collation and Unicode support](https://learn.microsoft.com/sql/relational-databases/collations/collation-and-unicode-support?view=sql-server-ver17).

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

Podporované sú nasledovné XML elementy:

- `dbname` - meno databázového pripojenia, pre WebJET CMS tabuľky musí mať hodnotu `iwcm`, v XML ale môžete nastaviť viac `datasource` elementov a vytvoriť tak pripojenie aj do ďalších databáz, nastavte sem unikátne meno
- `driver` - java trieda databázového ovládača
- `url` - URL adresa vo formáte pre `JDBC` pripojenie
- `username` - prihlasovacie meno
- `password` - prihlasovacie heslo

Voliteľne je možné nastaviť:

- `minimumSize` - minimálny počet neustále otvorených databázových spojení (predvolene 0)
- `maximumSize` - maximálny počet otvorených databázových spojení (predvolene 50)
- `autoCommit` - ak je nastavené na `true` nastaví sa `connection.setAutoCommit(true);`, po nastavení na `false` je potrebné transakciu ukončiť programovo (predvolene `false`)
- `readOnly` - nastavte na `true` ak je databázové spojenie určené len na čítanie dát (predvolene `false`)
- `transactionIsolation` - nastavenie [izolácie transakcií](https://github.com/brettwooldridge/HikariCP?tab=readme-ov-file#infrequently-used) (predvolene prázdne)
- `connectionTimeout` - počet sekúnd, kedy je spojenie považované za neuzavreté (predvolene 300), nastavuje hodnotu `LeakDetectionThreshold`
- `testQuery` - testovací SQL výraz pre overenie funkčnosti spojenia. Pre `JDBC` ovládače v4 sa používa volanie `isValid()`, pre staršie ovládače je potrebné nastaviť. Hodnota `true` nastaví predvolený výraz `SELECT 1` (použije sa automaticky pre `jtds` ovládač). Je ale možné nastaviť váš vlastný SQL výraz.
- `hikariProperties` - umožní nastaviť ďalšie vlastnosti [HikariCP](https://github.com/brettwooldridge/HikariCP?tab=readme-ov-file#gear-configuration-knobs-baby) vo formáte `properties`

Príklad nastavenia špecifických vlastností:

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

## Aktivácia režimu setup

Pri bežnom štarte je setup vypnutý. Ak sa WebJET nedokáže pripojiť k databáze, inštalačný formulár sa automaticky nesprístupní. Ak ste setup povolili a WebJET úspešne načíta existujúcu inštaláciu, štart sa preruší. Vypnite setup, odstráňte token a spustite server znova. Obnova licencie má vlastný postup a nevyžaduje zapnutie setupu.

Token musí mať **aspoň 16 znakov a najviac 72 bajtov v kódovaní UTF-8**. Znak s diakritikou môže zaberať viac bajtov. Odporúčame náhodný token so 64 hexadecimálnymi znakmi. V prostredí, v ktorom spúšťate Tomcat, ho vygenerujete a nastavíte bez vypísania do konzoly nasledujúcimi príkazmi.

```sh
export WEBJET_SETUP_ENABLED=true
export WEBJET_SETUP_TOKEN="$(openssl rand -hex 32)"
```

Zodpovedajúce vlastnosti Spring Boot sú `webjet.setup.enabled` a `webjet.setup.token`. Token uložte do správcu tajomstiev, z ktorého ho môžete bezpečne získať pri prihlásení. Ak token chýba, je prázdny alebo nespĺňa požiadavky na dĺžku, inštalátor sa nespustí.

!> **Dôležité** – Pri vzdialenej inštalácii povoľte prístup iba cez HTTPS a obmedzte ho na správcov. Token nevkladajte do URL adresy, repozitára ani logov. Ak používate vstavaný Tomcat, ďalší HTTP port vypnite nastavením `webjet.server.http-redirect.enabled=false`. V klastri spustite počas inštalácie iba jeden uzol.

## Naplnenie DB schémy

1. Spustite Tomcat s nastavenými premennými pre setup.
2. V prehliadači otvorte `https://MENO-SERVERA/wjerrorpages/setup/setup`. Pri lokálnej inštalácii môžete použiť [localhost](https://localhost/wjerrorpages/setup/setup).
3. Na prihlasovacej stránke zadajte používateľské meno `setup` a ako heslo použite hodnotu `WEBJET_SETUP_TOKEN`. Tento účet platí iba pre inštaláciu.
4. Po prihlásení sa zobrazí inštalačný formulár.

![](./setup.png)

- Skontrolujte databázový server, port, názov databázy a používateľa. WebJET ich môže predvyplniť zo súboru `poolman.xml`. Zadajte heslo a skontrolujte doplnkové parametre JDBC. Heslá sa nepredvypĺňajú ani po chybe. Z parametrov sa predvyplní len `currentSchema` pre PostgreSQL alebo `encoding` pre Microsoft SQL Server.
- WebJET overí pripojenie podľa údajov vo formulári. Súbor `poolman.xml` vytvorí až po úspešnom pripojení. Ak naplnenie databázy alebo uloženie nastavení zlyhá, WebJET novovytvorený súbor odstráni. Ak súbor už existuje, WebJET ho použije pri plnení databázy aj pri štarte. Chybné údaje v existujúcom súbore opravte priamo v ňom.
- Zadajte jedinečný názov inštalácie bez medzier a diakritiky, napríklad `interway2023`. Pri komerčnej verzii zadajte aj licenčné číslo.
- Kliknite na **OK**. WebJET naplní databázu podľa `/WEB-INF/sql/blank_web_DBTYPE.sql` a zobrazí potvrdenie.

![](./setup-saved.png)

Po úspešnej inštalácii WebJET ukončí prihlasovaciu reláciu a zablokuje ďalšie spustenie setupu až do reštartu. Pri chybe môžete údaje opraviť a uloženie zopakovať.

1. Zastavte aplikačný server.
2. Odstráňte `WEBJET_SETUP_ENABLED` a `WEBJET_SETUP_TOKEN` z prostredia servera alebo odstráňte zodpovedajúce vlastnosti Spring Boot.
3. Znova spustite aplikačný server v bežnom režime.

V logu by ste mali vidieť niečo ako:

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
```

Po reštarte sa vykoná aktualizáciu schémy podľa `autoupdate.xml`:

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

V tomto momente je WebJET inicializovaný a spustený do štandardného stavu.

## Prihlásenie do administrácie

Prihláste sa do [admin sekcie](http://localhost/admin/) s menom ```admin``` a heslom ```heslo```:

![](./first-login.png)

WebJET vás vyzve na zmenu hesla:

![](./change-password.png)

Po prihlásení sa vám na úvodnej obrazovke môže zobraziť hlásenie, že nebola vykonaná konverzia databázy. Kliknite na linku [Spustiť konverziu](http://localhost/admin/update/update_webjet7.jsp) pre konverziu databázy. Ak sa vám hlásenie nezobrazí, je inštalačná databáza už pripravená v novom formáte, pokračujte [nastavením práv](#nastavenie-práv).

![](./main-page.png)

V stránke s konverziou spustite na konci [hashovanie hesiel](http://localhost/admin/update/update_passwords.jsp) pre prepnutie režimu ukladania hesiel na bezpečný `hash`.

Tiež odporúčame zmazať `STAT` tabuľky ako je uvedené v stránke (nie sú potrebné), napríklad vložením príkazov do [/admin/updatedb.jsp](http://localhost/admin/updatedb.jsp).

```sql
DROP TABLE stat_browser;
DROP TABLE stat_country;
DROP TABLE stat_site_days;
DROP TABLE stat_site_hours;
DROP TABLE stat_doc;
DROP TABLE stat_views;
```

Zatvorte kartu, v ktorej máte konverziu.

## Nastavenie práv

V pôvodnom okne prejdite do časti [Používatelia -> Zoznam používateľov](http://localhost/admin/v9/users/user-list/), pomocou navigácie v ľavom menu.

![](./users.png)

Otvorte si editáciu **admin** používateľa. Po zobrazení okna skontrolujete v kartách **Osobné údaje** a **Kontaktné údaje** svoje údaje.

![](./user-edit.png)

V karte **Práva** povoľte potrebné práva. Minimálne pridajte práva:

- Konfigurácia
- Konfigurácia - zobrazenie všetkých premenných

![](./user-perms.png)

Po nastavení práv sa odhláste pre aplikovanie nových práv a znova sa prihláste. Po prihlásení prejdite do sekcie [Nastavenia/Konfigurácia](http://localhost/admin/v9/settings/configuration/) a nastavte nasledovné konf. premenné:

- Môžete nastaviť premennú `logLevel` na hodnotu `debug` pre podrobnejšie logovanie.
- Odporúčame nastaviť premennú `webEnableIPs` na zoznam prefixov IP adries, z ktorých budete na web pred spustením pristupovať (napr. 127.0.0.1,10.,192.168.,195.168.35.4,195.168.35.5).

## Reverzná proxy a load balancer

Pri priamom prístupe na Tomcat ponechajte predvolenú hodnotu `serverBeyoundProxy=false`. Ak používate reverznú proxy alebo load balancer (LB), vyberte, kde sa spracujú HTTP hlavičky.

- **Tomcat s `RemoteIpValve`** – ponechajte `serverBeyoundProxy=false`. V Tomcate nastavte adresy dôveryhodných proxy. Tento režim použite aj vtedy, keď sa klienti môžu pripojiť na Tomcat priamo z internej siete alebo VPN.
- **WebJET CMS** – nastavte `serverBeyoundProxy=true` až po obmedzení prístupu na konektor Tomcatu výhradne na dôveryhodné proxy. V tomto režime nepoužívajte `RemoteIpValve`.

!> **Dôležité** – WebJET CMS pri `serverBeyoundProxy=true` sám neoveruje odosielateľa hlavičiek. Na vstupnom LB odmietnite požiadavky s neznámou doménou v hlavičke `Host` a prepíšte hodnoty `X-Forwarded-*` dodané klientom. Inak môže klient ovplyvniť IP obmedzenia, záznamy v audite aj doménu použitú pri sťahovaní obrázkov do e-mailov.

Tabuľka uvádza hodnoty pre jeden LB, na ktorý sa návštevník pripája priamo.

| HTTP hlavička | Hodnota odovzdaná aplikačnému serveru |
| --- | --- |
| `Host` | Ak to smerovanie na uzol umožňuje, zachovajte overenú doménu webu. |
| `X-Forwarded-Host` | Pôvodná overená doména webu, aj keď LB v hlavičke `Host` posiela internú adresu uzla. |
| `X-Forwarded-For` | Zdrojová IP adresa spojenia návštevníka s LB. Vo WebJET CMS názov hlavičky určuje `xForwardedForHeader`. |
| `X-Forwarded-Proto` | Protokol medzi návštevníkom a LB (`http` alebo `https`), aj keď LB komunikuje s Tomcatom cez HTTP. Vo WebJET CMS názov hlavičky určuje `requestIsSecureHeaderName`. |

### Nastavenie RemoteIpValve v Tomcate

Ak hlavičky spracúva Tomcat, vo WebJET CMS ponechajte `serverBeyoundProxy=false`. V súbore `conf/server.xml` vložte do elementu `<Host>` pre daný web nasledujúci `<Valve>`. Príklad pre Tomcat 11.0.13 a novší predpokladá, že LB posiela v hlavičke `Host` internú adresu uzla.

```xml
<Valve className="org.apache.catalina.valves.RemoteIpValve"
       internalProxies="192.0.2.10/32"
       remoteIpHeader="X-Forwarded-For"
       protocolHeader="X-Forwarded-Proto"
       hostHeader="X-Forwarded-Host" />
```

- V `internalProxies` nahraďte `192.0.2.10` zdrojovou IP adresou LB, ktorú vidí Tomcat. Prípona `/32` označuje jedinú adresu IPv4. Ak atribút vynecháte, [Tomcat predvolene dôveruje aj privátnym sieťam](https://tomcat.apache.org/tomcat-11.0-doc/config/valve.html#Remote_IP_Valve).
- Ak LB v hlavičke `Host` zachováva overenú doménu webu, atribút `hostHeader` vynechajte.
- V starších verziách radu 11.0 použite namiesto zápisu CIDR regulárny výraz `internalProxies="192\.0\.2\.10"`. Celý príklad s elementom `<Host>` nájdete v [externej konfigurácii](../external-configuration.md#context-parameter).

Po zmene `server.xml` reštartujte Tomcat.

### Interné HTTP spojenia a baseHrefLoopback

Ak WebJET CMS načítava obsah z vlastného webu cez HTTP, základnú adresu pre tieto spojenia môžete nastaviť v časti **Nastavenia → Konfigurácia** v premennej `baseHrefLoopback`. Využíva ju napríklad pri načítaní dynamických obrázkov do PDF, ako sú grafy alebo náhľady.

Pri exporte cez `/topdf/` alebo `/to.pdf/` WebJET CMS vykreslí stránku interne v aktuálnej relácii návštevníka. Jazyk exportovanej stránky použije iba na vytvorenie PDF. Jazyk návštevníka v relácii aj v cookie zostane zachovaný. Platí to aj pri tlači cez `_printAsPdf=true`.

WebJET CMS interne vykreslí aj detail objednávky v potvrdzovacom e-maile a v [notifikácii o zmene stavu objednávky](../../redactor/apps/eshop/invoice/README.md#karta-notifikácia). Na vykreslenie týchto šablón nepotrebujete `baseHrefLoopback`.

Ak používate vlastnú verziu `/components/basket/invoice_email.jsp`, údaje zákazníka načítajte z objednávky podľa parametrov `invoiceId` a `auth`. Pri odoslaní notifikácie z administrácie má šablóna prístup k relácii administrátora. Údaje prihláseného používateľa preto nemusia patriť zákazníkovi.

Ak je web dostupný priamo na danom uzle cez `http://127.0.0.1:8080`, nastavte túto adresu ako pevnú. WebJET CMS sa potom pripojí priamo k lokálnemu Tomcatu bez prechodu cez LB.

```properties
baseHrefLoopback=http://127.0.0.1:8080
```

Uveďte protokol, adresu a prípadný port bez koncovej lomky. Ak je aplikácia nasadená pod cestou `/webjet`, použite napríklad `http://127.0.0.1:8080/webjet`.

- Ak je `baseHrefLoopback` prázdne, WebJET CMS použije `httpServerName`. Ak sú obe hodnoty prázdne, doménu odvodí z aktuálnej HTTP požiadavky.
- Pri viacerých doménach môžete použiť napríklad `http://SERVER_NAME:8080`. WebJET CMS nahradí `SERVER_NAME` názvom servera z aktuálnej požiadavky. Pre úlohy na pozadí bez HTTP požiadavky použite pevnú adresu.
- Ak používate aj `natUrlTranslate`, skontrolujte, či pravidlá pre preklad adries nemenia cieľ interného spojenia.

!> **Dôležité** – Ak sa doména odvodzuje z požiadavky, povoľte na vstupe iba domény obsluhované daným webom. Pri použití LB overte `Host` a prepíšte `X-Forwarded-Host` overenou hodnotou. Inak môže návštevník ovplyvniť, na ktorý server sa WebJET CMS pripojí.

### Overenie nastavenia

V oboch režimoch overte IP adresu návštevníka v audite a v odkazoch generovaných WebJET CMS skontrolujte doménu aj protokol. Príklad konfigurácie NGINX a podrobný postup overenia nájdete v časti [Nastavenie Load Balancera](../../sysadmin/pentests/README.md#nastavenie-load-balancera).

Po nastavení `baseHrefLoopback` vygenerujte napríklad PDF stránky s dynamickým grafom a skontrolujte, či sa graf zobrazil. Pri viacerých doménach overte pre každú z nich, že sa načítal obsah správneho webu.

Ďalej pokračujte podľa návodu pre [nastavenie šablón](../../frontend/setup/README.md).
