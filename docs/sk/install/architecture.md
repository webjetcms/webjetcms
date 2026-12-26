# Architektúra WebJET CMS

WebJET CMS je modulárna webová aplikácia v jazyku Java. Redaktor spravuje obsah v administrácii, návštevník si prezerá publikované stránky. Obe časti používajú spoločné jadro a relačnú databázu. Môžu bežať na jednom aplikačnom serveri alebo na oddelených uzloch.

## Logická architektúra

Schéma znázorňuje vrstvy WebJET CMS zdola nahor. Na platforme Java beží aplikačný server. Jadro CMS využíva databázu a spoločné knižnice na spracovanie obsahu. Jeho služby používajú aplikácie vo verejnom webe aj nástroje redaktora v administrácii.

![Logické vrstvy WebJET CMS od operačného systému, JVM a Tomcatu cez databázu, frameworky a služby jadra až po aplikácie a administráciu](logical-architecture.png ":size=540")

### Aplikačný server a technológie

WebJET CMS možno prevádzkovať v systéme Linux aj Windows Server. Aplikácia sa nasadzuje ako archív WAR na Apache Tomcat 11 s prostredím OpenJDK 17. Tomcat poskytuje rozhrania Jakarta Servlet 6.1 na spracovanie webových požiadaviek a Jakarta Pages (JSP) 4.0 na vykresľovanie šablón. Na odosielanie e-mailov používa WebJET CMS rozhranie Jakarta Mail (v schéme Java Mail) s implementáciou Eclipse Angus. Prevádzkové záznamy zapisuje cez SLF4J a Logback.

### Databáza

Obsah a história stránok, používateľské účty a konfigurácia sú uložené v relačnej databáze. WebJET CMS podporuje MariaDB, MySQL, Microsoft SQL Server, Oracle a PostgreSQL. Podporované verzie uvádzajú [požiadavky na server](setup/README.md#základné-požiadavky-na-server). Repozitáre Spring Data JPA využívajú EclipseLink na mapovanie Java objektov na databázové záznamy. Časti jadra vykonávajú aj priame SQL dotazy cez JDBC.

### Frameworky a služby jadra

WebJET CMS používa Spring Framework 7. V aplikáciách postavených na Spring MVC prijíma požiadavku kontrolér. Výsledok môže vykresliť šablóna Thymeleaf alebo JSP. Cez REST môže server poslať údaje priamo do prehliadača, napríklad do editovateľnej tabuľky DataTables v administrácii. Prístup k chráneným REST službám kontroluje Spring Security spolu s [oprávneniami WebJET CMS](../custom-apps/spring/rest-url.md). Ďalšie príklady obsahuje kapitola [Použité frameworky](../developer/frameworks/README.md).

Keď návštevník otvorí stránku, jadro ju vyhľadá podľa domény a URL, overí prístup a zostaví HTML z publikovaného obsahu, šablóny projektu a vložených aplikácií. Jadro tiež kontroluje nahrávané súbory, zaznamenáva udalosti do [auditu](../sysadmin/audit/README.md) a spúšťa [naplánované úlohy](../admin/settings/cronjob/README.md). Správca môže sledovať čas generovania stránok aj vykonávania SQL dotazov v [monitorovaní servera](../sysadmin/monitoring/README.md).

### Aplikácie a administrácia

Aplikácie dopĺňajú verejný web napríklad o novinky, fotogalériu, formulár alebo vyhľadávanie. Pri [fulltextovom vyhľadávaní](../redactor/apps/search/README.md) môže aplikácia vyhľadávať v indexe Apache Lucene. Vývojár môže do zákazníckeho projektu pridať [vlastnú aplikáciu](../custom-apps/spring-mvc/README.md), sprístupniť ju redaktorovi v editore a doplniť obrazovku na správu jej údajov.

V administrácii redaktor skladá stránku v editore alebo v nástroji Page Builder a vkladá do nej aplikácie. Editor komunikuje so serverom cez REST. Pri uložení server overí oprávnenia redaktora. Podľa zvolenej akcie a nastavení stránku uloží ako pracovnú verziu, odošle ju na [schválenie](../redactor/webpages/approve/README.md) alebo ju publikuje. Publikovanie možno naplánovať aj na určený čas.

## Nasadenie na jednom serveri a v klastri

### Single Node – nasadenie s jedným aplikačným uzlom

V najjednoduchšom nasadení beží WebJET CMS na jednom aplikačnom serveri v režime `full`. Ten zobrazuje publikované stránky návštevníkom a poskytuje administráciu redaktorom. Pri jeho odstávke sú verejný web aj administrácia dočasne nedostupné.

![Jeden aplikačný server WebJET CMS v DMZ medzi dvoma firewallmi. Vo vnútornej sieti sú databáza, SMTP server, pracovisko správcu a integračné rozhrania.](single-node-deployment.png ":size=515")

V zobrazenom príklade prichádzajú požiadavky z internetu na aplikačný server v DMZ. Ten ukladá obsah do databázy vo vnútornej sieti a odosiela e-maily cez [SMTP server](config/README.md#odosielanie-emailov). Správca pristupuje k administrácii z vnútornej siete. Integračné rozhrania môže WebJET využiť na komunikáciu s ďalšími internými systémami.

### Cluster – oddelenie verejného webu a administrácie

V tomto nasadení je z internetu dostupná iba prezentačná časť v oddelenej sieťovej zóne (DMZ). Redaktori otvárajú administráciu z vnútornej siete. Verejný prístup k nej blokujú pravidlá smerovania a firewallu.

![Sieťové oddelenie WebJET CMS. Návštevníci pristupujú cez load balancer na verejné uzly v DMZ. Redaktori pristupujú na administračný uzol z vnútornej siete.](network-architecture.png)

| Zóna | Nasadený archív a úloha uzla |
| --- | --- |
| Prezentačná časť (DMZ) | Na uzloch `app1` a `app2` je nasadený verejný WAR bez administračnej časti (typ uzla `public`). Load balancer (`NLB`) medzi ne rozdeľuje požiadavky návštevníkov. |
| Vnútorná sieť | Na uzle `cms` je nasadený plný WAR s administráciou (typ uzla `full`). Redaktori sa pripájajú priamo na tento uzol, kde upravujú a publikujú obsah. |

Pri [zostavení distribúcie](versions.md#spustenie-a-vytvorenie-distribúcie) možno pre obe zóny vytvoriť samostatné archívy. Napríklad v projekte `basecms` so Spring Boot vytvorí úloha `buildAllArtifacts` verejný archív `basecms-public.war` a plný archív `basecms-plain.war` pre externý Tomcat.

Keď redaktor publikuje stránku, interný uzol zapíše zmenu do spoločnej databázy. Verejné uzly čítajú publikovaný obsah cez databázové spojenie povolené na vnútornom firewalle. Uzly si cez tabuľku `cluster_refresher` odovzdávajú oznámenia o obnove vyrovnávacej pamäte.

Nastavenia uzlov a vstupnej proxy opisujú [Konfigurácia klastra](config/README.md#cluster) a [Nastavenie load balancera](../sysadmin/pentests/README.md#nastavenie-load-balancera). Databázové oprávnenia verejného uzla možno [obmedziť podľa toho, ktoré tabuľky používa](config/ro-user.md).

#### Pripravenosť uzla a smerovanie pri výpadku

Pre **základnú dostupnosť** (*liveness*) nastavte v infraštruktúre TCP sondu na port Tomcatu na každom uzle. Úspešné spojenie potvrdzuje, že aplikačný server prijíma spojenia na danom porte. **Pripravenosť WebJET CMS** na príjem požiadaviek (*readiness*) overuje HTTP health check `GET /components/server_monitoring/monitor.jsp` bez parametrov. Po uplynutí nastaveného času od štartu a úspešných aplikačných kontrolách vráti HTTP `200` s textom `OK`. Pri zlyhaní kontroly alebo v servisnom režime vráti HTTP `500`. Variant `?nagios=1` pre externý dohľad preskočí iba čakanie po štarte. [Kontroly uzla a povolené IP adresy sond](../sysadmin/monitoring/README.md#vzdialené-monitorovanie-behu-servera)

V klastri nastavte externý load balancer tak, aby pravidelne volal kontrolný bod priamo na každom uzle. Ak uzol opakovane vráti chybu alebo neodpovie včas, **load balancer ho vyradí zo smerovania** a nové požiadavky posiela na ostatné pripravené uzly. Po úspešných kontrolách ho môže opäť zaradiť. Interval, časový limit a počet kontrol na vyradenie a opätovné zaradenie určuje konfigurácia load balancera.

Takéto nasadenie umožňuje obslúžiť nové požiadavky pri lokálnom výpadku jedného aplikačného uzla, pokiaľ je dostupný aspoň jeden ďalší uzol s rovnakou úlohou. Výpadok spoločnej databázy môže zasiahnuť všetky uzly. Jej dostupnosť preto závisí aj od redundancie databázovej vrstvy.

#### Plánované odstávky

Pri plánovanej údržbe alebo nasadení novej verzie možno uzly aktualizovať po jednom. Kým jeden uzol reštartujete, požiadavky obsluhujú ostatné uzly s rovnakou úlohou. Aktualizácia môže prebehnúť bez výpadku služby, ak majú tieto uzly dostatočnú kapacitu a pôvodná aj nová verzia môžu počas nasadenia pracovať so spoločnou databázou. [Postupná aktualizácia uzlov v klastri](../sysadmin/update/README.md#postupná-aktualizácia-uzlov-v-klastri)

### GEO Cluster – nasadenie v dvoch dátových centrách

V tomto príklade nasadenia odolného voči výpadkom (*fault-tolerant deployment*) sú v primárnom dátovom centre (DC1) zdvojené vstupné aj dátové služby. Druhé dátové centrum (DC2) uchováva kópie údajov na obnovu pri výpadku celej lokality.

![DC1 s dvojicami load balancerov, cache serverov, databázových a súborových serverov a s viacerými aplikačnými uzlami. V DC2 sú databázová a súborová replika.](fault-tolerant-deployment.png)

**Vysoká dostupnosť v DC1.** Požiadavky návštevníkov prechádzajú cez firewall k dvojici load balancerov (LB1 a LB2). Za nimi sú dva cache servery. Tie môžu napríklad odoslať obrázok z vyrovnávacej pamäte. Požiadavky, ktoré vyžadujú spracovanie vo WebJET CMS, smerujú na aplikačné uzly označené `app`. Ich počet sa volí podľa záťaže. [Smerovanie pri výpadku aplikačného uzla](#pripravenosť-uzla-a-smerovanie-pri-výpadku)

Na dátovej vrstve tvoria dvojice databázové servery DB1 a DB2 a súborové servery FS01 a FS02. Databáza uchováva napríklad publikované stránky, súborové servery sprístupňujú aplikačným uzlom nahraté obrázky a prílohy. Replikáciu údajov a prepnutie pri výpadku zabezpečuje zvolená databázová a úložisková infraštruktúra.

**Obnova pri výpadku DC1 (disaster recovery).** Do externého dátového centra sa replikujú databázové údaje na DB3 a súbory na FS32. Schéma v DC2 zobrazuje dátovú vrstvu. Na obnovenie webu po výpadku DC1 treba mať pripravené aj aplikačné prostredie s prístupom k obom replikám a spôsob, ako doň presmerovať návštevníkov. Čas obnovy závisí od postupu prepnutia a aktuálnosť obnovených údajov od spôsobu replikácie.

### Zdieľanie statických súborov medzi uzlami

Uzly klastra môžu zdieľať nahraté obrázky a súbory cez sieťový súborový systém (napríklad NFS), cez spoločnú databázu (IWFS) alebo cez objektové úložisko kompatibilné s rozhraním S3.

#### NFS – sieťový súborový systém

WebJET CMS štandardne ukladá nahraté súbory na disk. V klastri pripojte ku všetkým uzlom, ktoré súbory používajú, ten istý sieťový súborový systém. Keď redaktor nahrá obrázok cez administračný uzol, každý verejný uzol ho môže načítať z toho istého miesta.

Na všetkých uzloch nastavte `enableStaticFilesExternalDir=true` a v premennej `cloudStaticFilesDir` zadajte cestu k pripojenému úložisku s lomkou na konci, napríklad `/mnt/cluster/static-files/`. Toto nastavenie oddelí podľa domény aj [údaje aplikácií](#oddelenie-údajov-domén) vrátane záznamov histórie súborov.

Pri správe viacerých domén (`multiDomainEnabled=true`) má každá doména vlastné priečinky `/files` a `/images`. Priečinok `/shared` používajú domény spoločne. Pre domény `www.example.org` a `www.example.net` vyzerá štandardné usporiadanie na disku takto.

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

Na oboch doménach teda môže byť pod URL `/images/logo.png` iné logo. URL `/shared/cennik.pdf` na oboch doménach sprístupňuje ten istý súbor. Prvé `shared` v ceste na disku označuje spoločný priestor domén, druhé zodpovedá priečinku `/shared` v URL.

Pri zapnutom verziovaní (`iwfs_useVersioning=true`) a predvolenom `fileHistoryPath` má každá doména vlastnú [históriu súborov](../redactor/files/fbrowser/README.md#história-súborov) v `WEB-INF/libfilehistory/`. Pri zálohovaní domény zahrňte aj tento priečinok.

Pri správe viacerých domén musí aj úloha na pozadí pred zápisom súboru určiť doménu. Ak doména chýba, WebJET CMS neuloží historickú verziu do externého úložiska a zapíše chybu do logu.

Pri predvolenom `syncExportStorageDir=auto` používajú všetky uzly aj domény spoločný adresár `WEB-INF/tmp/sync-export/` priamo pod globálnym `cloudStaticFilesDir`. Toto [úložisko importov, exportov a histórie obnovy](../redactor/webpages/import-export.md#úložisko-exportov-a-obnovy) nesprístupňujte cez HTTP.

Pri predvolenom `luceneIndexDir=auto` má každý uzol pod globálnym `cloudStaticFilesDir` vlastný [index Lucene](../redactor/apps/search/README.md#úložisko-indexu-lucene). Napríklad uzol `node1` používa `WEB-INF/lucene_index/node1/` a uzol `node2` používa `WEB-INF/lucene_index/node2/`. Všetky domény jedného uzla používajú ten istý index.

Inštalácia s názvom `cloud` člení cestu aj podľa prvých troch znakov domény (napríklad `e/x/a/example.org/`). Pri vypnutej správe viacerých domén sa používa priečinok `defaulthost`. Súvisiace nastavenia vrátane `enableStaticFilesExternalDir` opisuje [Správa viacerých domén](../frontend/setup/README.md#správa-viacerých-domén).

#### IWFS – databázové úložisko

Ak chcete súbory z vybraných priečinkov ukladať do databázy, nastavte `iwfs_useDB=true`. V premennej `iwfs_dirsInDB` uveďte virtuálne priečinky, napríklad `/files/;/images/;`. Súbor nahratý na jednom uzle môžu ostatné uzly čítať zo spoločnej databázy pod rovnakou URL.

Pri zápise a čítaní súboru IWFS používa dve tabuľky.

- `file_fat` eviduje súbory a priečinky. Pre súbor uchováva jeho identifikátor `file_fat_id`, virtuálnu cestu, veľkosť a čas poslednej zmeny.
- `file_data` uchováva samotný obsah. Pri zápise WebJET rozdelí súbor na bloky a každý uloží ako samostatný riadok s rovnakým `file_fat_id`. Veľkosť bloku určuje `iwfs_blockSize` (predvolene 1 MiB). Pri čítaní `IwcmInputStream` načítava bloky postupne podľa rastúceho `node_id`.

Každý uzol si v pamäti udržiava mapovanie virtuálnych ciest na identifikátory súborov. Po zápise WebJET oznámi ostatným uzlom klastra, aby si toto mapovanie obnovili.

**Vyrovnávacia pamäť pri sťahovaní.** Pri zapnutom `iwfs_useFileCache` môže filter `IwcmFsFilter` odoslať napríklad opakovane žiadané malé logo z pamäte uzla a ušetriť čítanie blokov z databázy. Limit na jeden súbor určuje `iwfs_maxFileSize`, limit na celú vyrovnávaciu pamäť určuje `iwfs_maxCacheSize`. Samostatnou možnosťou je `iwfs_writeToDisk`, pri ktorej si uzol môže uložiť lokálnu kópiu súboru. Ak čas jej poslednej zmeny zodpovedá údaju z IWFS, súbor sa pri ďalšej požiadavke môže odoslať z disku.

#### S3 – objektové úložisko

V novom projekte môžu všetky uzly ukladať súbory do spoločného bucketu cez rozhranie S3. Po nastavení pripojenia k úložisku zapnite `s3Enabled=true`. V `s3BucketName` zadajte názov existujúceho bucketu a v `s3UseForDirs` vyberte virtuálne priečinky, napríklad `/files,/images,/shared`. Redaktori naďalej nahrávajú súbory cez prieskumník alebo galériu a návštevníci k nim pristupujú cez rovnaké URL.

### Zdieľanie používateľských relácií medzi uzlami

#### Sticky sessions – smerovanie na jeden uzol

V základnom nasadení uchováva Tomcat HTTP reláciu vrátane prihlásenia iba na uzle, ktorý ju vytvoril. Na load balanceri nastavte smerovanie požiadaviek tej istej relácie vždy na tento uzol.

**Pri výpadku uzla** začne používateľ na náhradnom uzle novú reláciu. Pri prístupe do administrácie alebo k chránenému obsahu môže byť potrebné opätovné prihlásenie.

#### Redis – zdieľanie relácií medzi uzlami

Tomcat môže pomocou správcu relácií Redisson ukladať relácie do spoločného Redisu. Uzly tej istej aplikácie musia používať rovnaký Redis a rovnakú predponu kľúčov (`redis.key.prefix`). Postup pre dodaný kontajner opisuje kapitola [Relácie v Redise](containers.md#relácie-v-redise).

**Pri výpadku uzla** môže náhradný uzol podľa identifikátora relácie načítať jej posledný uložený stav. Ak je Redis dostupný a uložená relácia je stále platná, používateľ pokračuje bez opätovného prihlásenia.

## Výkonnosť a škálovateľnosť

WebJET CMS možno škálovať horizontálne pridaním verejných aplikačných uzlov za load balancer. Počet uzlov závisí od počtu súbežných požiadaviek v špičke a od toho, koľko práce vyžaduje jedna požiadavka. Zobrazenie článku z vyrovnávacej pamäte zaťaží server inak ako vyhľadávanie alebo zostavenie stránky pre prihláseného používateľa.

Vyrovnávacia pamäť znižuje záťaž na troch úrovniach.

- **Obsah stránky.** Pri často navštevovanej stránke môže redaktor povoliť [uloženie jej obsahu do pamäte aplikačného uzla](../sysadmin/performance/README.md#optimalizácia-databázových-požiadaviek). Pri ďalšom zobrazení uzol ušetrí databázový dotaz na načítanie obsahu.
- **Výstup aplikácie.** Napríklad pri zozname noviniek možno nastaviť, koľko minút budú návštevníci dostávať už vygenerované HTML. Prvá požiadavka krátko pred uplynutím tejto doby môže spustiť obnovu. Zdieľaná pamäť je vhodná pre výstup, ktorý je pre návštevníkov rovnaký.
- **Prehliadač a reverzná proxy.** Pri statických súboroch, napríklad obrázkoch a štýloch, WebJET nastavuje dobu platnosti cez HTTP hlavičku `Cache-Control`. V režime `nginxProxyMode` s kladnou hodnotou `nginxProxyModePageCacheTime` môže proxy NGINX odoslať z pamäte aj celú verejnú stránku bez požiadavky na aplikačný uzol. Pravidlá na proxy musia zo zdieľanej pamäte vylúčiť administráciu a odpovede závislé od používateľa.

Pri návrhu kapacity vychádzajte zo [základných požiadaviek na server](setup/README.md#základné-požiadavky-na-server) a očakávanú špičku overte záťažovým testom na typických stránkach. [Monitorovanie servera](../sysadmin/monitoring/README.md) ukáže využitie procesora, pamäte a databázových spojení. Po zapnutí merania výkonu možno porovnať časy generovania stránok, vykonávania aplikácií a SQL dotazov. Pred pridaním uzlov tak môžete zistiť, či odozvu obmedzuje aplikačný server, [databáza alebo zdieľaný súborový systém](../sysadmin/performance/README.md#meranie-výkonu-databázového-servera-a-súborového-systému).

![Zaznamenané hodnoty v monitorovaní servera. Grafy porovnávajú voľnú a celkovú pamäť jednotlivých uzlov v čase.](../sysadmin/monitoring/historical.png ":size=960")

Externý nástroj môže pravidelne čítať technické metriky cez chránené REST API. Obchodné ukazovatele poskytujú používané aplikácie, napríklad elektronický obchod sprístupňuje počet objednávok a tržby. [Prevádzkové metriky pre centrálny dohľad](../sysadmin/monitoring/README.md#prevádzkové-metriky-pre-centrálny-dohľad)

### Asynchrónne a dávkové spracovanie

WebJET CMS spúšťa naplánované úlohy mimo HTTP požiadavky používateľa. Plánovač (`crontab`) spúšťa vstavané úlohy, napríklad dávkový zápis štatistík návštevnosti, aj vlastné Java triedy nasadené v zákazníckom projekte. O tom, či konkrétna operácia prebehne na pozadí, rozhoduje jej implementácia. Napríklad nočný import vývojár pripraví ako úlohu a správca nastaví čas a uzol spustenia. [Nastavenie automatizovaných úloh](../admin/settings/cronjob/README.md)

Pri čítaní textových údajov z externej URL môže aplikácia použiť Persistent Cache. Pri prvom volaní pre URL bez uloženého výsledku aplikácia čaká na stiahnutie. Ďalšie požiadavky môžu čítať uložený text, kým ho naplánovaná úloha obnovuje na pozadí. [Persistent cache objekty](../sysadmin/data-deleting/README.md#persistent-cache-objekty)

## Bezpečnosť

**Prístup k administrácii a obsahu.** Administráciu možno prevádzkovať vo vnútornej sieti, obmedziť jej dostupnosť podľa IP adresy a pri prihlásení vyžadovať dvojfaktorové overenie. Pri lokálnych účtoch WebJET predvolene používa na hašovanie hesiel BCrypt. Opakované neúspešné prihlásenia môže dočasne zablokovať. Podrobnosti uvádza [nastavenie prihlasovania](../sysadmin/pentests/README.md#prihlasovanie-do-administrácie). [Skupiny práv](../admin/users/perm-groups.md) určujú, ktoré stránky, priečinky a aplikácie môže redaktor spravovať. Na verejnom webe možno prístup k [zaheslovaným stránkam](../redactor/zaheslovana-zona/README.md) povoliť vybraným skupinám návštevníkov.

**Ochrana požiadaviek.** Súčasťou ochrany proti XSS je kontrola nepovolených výrazov v URL a parametroch požiadaviek. Pri volaní chránených REST služieb z administrácie WebJET overuje oprávnenia používateľa a kontroluje [CSRF token](../custom-apps/spring/rest-url.md#csrf-token). Pri práci s databázou umožňujú JPA a parametrizované SQL dotazy cez JDBC odovzdávať vstupné hodnoty oddelene od príkazu, čo chráni pred SQL injection. Pri nahrávaní súborov možno obmedziť povolené prípony a veľkosť.

**Ochrana pred preťažením.** Vo formulároch a ďalších vybraných aplikáciách možno [obmedziť počet a frekvenciu požiadaviek](config/spam-protection.md) z jednej IP adresy. V klastri tieto limity vyhodnocuje každý uzol samostatne. Ak má obmedzenie platiť pre celý web, nastavuje sa na vstupnej proxy pred aplikačnými uzlami.

**Ochrana údajov a audit.** Prenos medzi prehliadačom a serverom chráni HTTPS. Pre konkrétny formulár môže správca zapnúť aj [šifrovanie hodnôt ukladaných do databázy](../redactor/apps/form/encryption.md). Na ich prečítanie je potom potrebný príslušný privátny kľúč. V [audite](../sysadmin/audit/README.md) môže správca podľa času, typu udalosti alebo používateľa dohľadať napríklad neúspešné prihlásenie, zmenu oprávnení alebo zmenu konfigurácie.

## Oddelenie údajov domén

Jedna inštalácia WebJET CMS môže v spoločnej databáze spravovať viacero domén. Oddelenie údajov aplikácií podľa domény je voliteľné a platí pre aplikácie, ktoré výber domény zohľadňujú pri ukladaní aj čítaní záznamov.

### Údaje jednotlivých domén

- **Webové stránky a priečinky.** Pri zapnutej správe viacerých domén (`multiDomainEnabled=true`) má každá doména vlastný strom stránok. Stránka patrí do priečinka cez `documents.group_id` a jeho príslušnosť k doméne určuje `groups.domain_name`. Takto môžu mať dve domény napríklad vlastnú stránku s adresou `/kontakt/`.
- **Údaje aplikácií.** V štandardnej viacdoménovej inštalácii používajú aplikácie predvolene spoločné údaje (`enableStaticFilesExternalDir=false`). Pri nastavení `enableStaticFilesExternalDir=true` má každá doména napríklad vlastné bannery, vložené skripty a záznamy galérie. Tieto aplikácie ukladajú identifikátor domény do stĺpca `domain_id` (v Jave `domainId`) a podľa neho vyberajú záznamy aktuálnej domény. Pri vlastných aplikáciách treba túto väzbu zohľadniť aj v databázových dotazoch. [Oddelenie údajov v aplikáciách](../developer/datatables/domainid.md)

### Spoločné údaje medzi doménami

| Údaje | Rozsah zdieľania |
| --- | --- |
| Konfigurácia a prekladové kľúče | Základné hodnoty platia pre celú inštaláciu. Pri `constantsAliasSearch=true` možno podporovanú premennú alebo prekladový kľúč prepísať pre konkrétnu doménu. Napríklad `demo.example.org-smtpServer` má na tejto doméne prednosť pred `smtpServer`. Ak má doména nastavený alias, použije sa ako prefix alias. [Prepojenie na doménu](../frontend/webpages/customfields/README.md#prepojenie-na-doménu) |
| Skupiny šablón a skupiny médií | Skupiny šablón sú spoločné. Ich viditeľnosť závisí od šablón dostupných používateľovi a v režime MultiWeb aj od aliasu domény. Skupiny médií môžu byť globálne alebo obmedzené na vybrané priečinky. [Obmedzenia v MultiWebe](multiweb/README.md#obmedzenia) |
| Používatelia a oprávnenia | V štandardnej viacdoménovej inštalácii sú používateľské účty spoločné. V režime MultiWeb má každá doména vlastný zoznam používateľov. Definície skupín používateľov a skupín práv sú spoločné. Výber skupín používateľov možno obmedziť podľa aliasu domény, prístup ku konkrétnym stránkam a súborom podľa pridelených práv. |
| Číselníky | Domény používajú rovnaké typy číselníkov aj ich položky. [Číselníky](../redactor/apps/enumeration/README.md) |
| Hromadný e-mail | Doménové limity odosielania sú spoločné pre inštaláciu. Doména v tomto pravidle je doména e-mailovej adresy príjemcu, napríklad `gmail.com`. [Doménové limity](../redactor/apps/dmail/domain-limits/README.md) |
| Prevádzkové údaje | Audit zhromažďuje udalosti celej inštalácie. Monitorovanie zbiera hodnoty podľa aplikačných uzlov. Spoločný je aj plán automatizovaných úloh, pri ktorých možno určiť uzol vykonania. |

V režime **MultiWeb** sa z riadiacej domény štandardne spravujú aj niektoré pravidlá uložené podľa domény. Napríklad pravidlá HTTP hlavičiek aj regulárne výrazy GDPR majú v databáze stĺpec `domain_id`. Riadiaca doména zároveň sprístupňuje operácie pre celú inštaláciu, napríklad aktualizáciu a reštart. Ďalšie obmedzenia administrácie opisuje [MultiWeb – aplikácie dostupné len v riadiacej doméne](multiweb/README.md#aplikácie-dostupné-len-v-riadiacej-doméne).

## Auditovanie

V administrácii v časti **Audit → Vyhľadávanie** správca dohľadá, kto a kedy vykonal auditovanú zmenu. WebJET CMS ukladá do databázy čas, typ a opis udalosti, pri operácii prihláseného používateľa aj jeho ID. Záznam môže obsahovať aj IP adresu, doménu a adresu požiadavky. Jednotlivé typy udalostí opisuje [dokumentácia k auditu](../sysadmin/audit/README.md).

![Vyhľadávanie v audite s filtrami podľa dátumu a času, typu udalosti, používateľa a opisu.](../sysadmin/audit/audit-search.png ":size=960")

Rozsah auditu závisí od operácie. Napríklad pri úprave objednávky v elektronickom obchode záznam obsahuje pôvodné a nové hodnoty zmenených polí. Pri prihlásení sa zaznamenáva samotná udalosť. Vo vlastnej aplikácii môže vývojár zapnúť [auditovanie zmien JPA entít](../developer/backend/auditing.md) alebo zapísať konkrétnu udalosť cez `Adminlog.add(...)`.

V časti **Audit → Zoznam notifikácií** môže správca vybrať typ udalosti, zadať e-mail príjemcu a prípadne spresniť, aký text má opis udalosti obsahovať. Takto môže napríklad dostávať upozornenia na databázové chyby typu `SQLERROR`. [Nastavenie notifikácií](../sysadmin/audit/audit-notifications.md)

### Odosielanie auditu do externej platformy

WebJET CMS štandardne ukladá audit do svojej databázy. Napojenie napríklad externú auditovaciu službu je projektová integrácia. Spôsob prenosu závisí od vstupu, ktorý centrálna platforma prijíma.

- **Zber zo súboru.** Ak platforma podporuje zber auditných súborov, nastavte v `auditFileLocation` cestu k súboru a nakonfigurujte zberný nástroj na jeho čítanie a odosielanie. Pri spracovaní zohľadnite oddeľovač polí (`auditLogSeparator`, predvolene `|`) a kódovanie (`auditLogEncoding`, predvolene `windows-1250`).
- **Priame odosielanie.** Vývojár implementuje rozhranie `sk.iway.iwcm.AdminlogCustomLogger` a do premennej `adminlogCustomLogger` zadá úplný názov triedy vrátane balíka. Pri zápise auditu WebJET CMS zavolá metódu `addLog` s typom udalosti, kontextom požiadavky (`RequestBean`), pôvodným opisom a časom. Implementácia pripraví a odošle záznam vo formáte a protokole dohodnutom so správcom platformy. Môže ho odovzdať aj samostatnému `logger` s príslušným `appender` v Logback.

Samotné nastavenie `Logback` pre prevádzkové správy nezabezpečuje prenos úplných auditných záznamov. Príjem v externej službe overte napríklad vyhľadaním auditovanej zmeny skupiny práv v oboch systémoch a porovnaním času, typu udalosti a používateľa. Ak sa vyžaduje doručenie aj po výpadku spojenia, zberný nástroj alebo vlastná integrácia musí uchovať neodoslané záznamy a zopakovať prenos.

## Logovanie

Prevádzkové správy a chyby zapisuje WebJET CMS cez rozhranie **SLF4J** a knižnicu **Logback**. Cieľ zápisu určuje *appender* v súbore `WEB-INF/classes/logback.xml`. Pre celú aplikáciu aj pre jednotlivé Java balíky môže správca nastaviť [úroveň logovania](../sysadmin/audit/audit-log-levels.md).

- `ConsoleAppender` v predvolenej konfigurácii zapisuje na štandardný výstup aplikačného servera.
- `InMemoryLoggerAppender` je súčasťou predvolenej konfigurácie WebJET CMS. Po zapnutí `loggingInMemoryEnabled=true` sprístupní v časti **Audit → Posledné logy** posledné správy z vybraného uzla klastra. Počet správ určuje `loggingInMemoryQueueSize` (predvolene 200). [Posledné logy](../sysadmin/audit/memory-logging.md)
- `FileAppender` zapisuje do súboru. `RollingFileAppender` umožňuje súbory striedať podľa času alebo veľkosti, napríklad pri zbere logov zo súborov.
- `SyslogAppender` odosiela správy na syslog server. `SSLSocketAppender` posiela cez TLS udalosti vo formáte Logbacku príjemcovi, ktorý ich dokáže spracovať. [Sieťové appendery Logbacku](https://logback.qos.ch/manual/appenders-network.html)

![Posledné logy z vybraného uzla klastra s názvom triedy, úrovňou logovania, časom a textom správy.](../sysadmin/audit/memory-logging.png ":size=960")

Pre centrálny zber prevádzkových logov vyberte existujúci appender podľa vstupu logovacej platformy. Ak platforma vyžaduje vlastný formát alebo spôsob prenosu, možno doplniť vlastný appender odvodený od `AppenderBase`. [Konfigurácia logovania vo WebJET CMS](config/README.md#logovanie) a [implementácia vlastného appendera](https://logback.qos.ch/manual/appenders-extending.html).
