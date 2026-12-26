# Architektura WebJET CMS

WebJET CMS je modulární webová aplikace v jazyce Java. Redaktor spravuje obsah v administraci, návštěvník si prohlíží publikované stránky. Obě části používají společné jádro a relační databázi. Mohou běžet na jednom aplikačním serveru nebo na oddělených uzlech.

## Logická architektura

Schéma znázorňuje vrstvy WebJET CMS zdola nahoru. Na platformě Java běží aplikační server. Jádro CMS využívá databázi a společné knihovny pro zpracování obsahu. Jeho služby používají aplikace ve veřejném webu i nástroje redaktora v administraci.

![Logické vrstvy WebJET CMS od operačního systému, JVM a Tomcatu přes databázi, frameworky a služby jádra až po aplikace a administraci](logical-architecture.png ":size=540")

### Aplikační server a technologie

WebJET CMS lze provozovat v systému Linux i Windows Server. Aplikace se nasazuje jako archiv WAR na Apache Tomcat 11 s prostředím OpenJDK 17. Tomcat poskytuje rozhraní Jakarta Servlet 6.1 pro zpracování webových požadavků a Jakarta Pages (JSP) 4.0 pro vykreslování šablon. K odesílání e-mailů používá WebJET CMS rozhraní Jakarta Mail (ve schématu Java Mail) s implementací Eclipse Angus. Provozní záznamy zapisuje přes SLF4J a Logback.

### Databáze

Obsah a historie stránek, uživatelské účty a konfigurace jsou uloženy v relační databázi. WebJET CMS podporuje MariaDB, MySQL, Microsoft SQL Server, Oracle a PostgreSQL. Podporované verze uvádějí [požadavky na server](setup/README.md#základní-požadavky-na-server). Repozitáře Spring Data JPA využívají EclipseLink k mapování Java objektů na databázové záznamy. Části jádra provádějí také přímé SQL dotazy přes JDBC.

### Frameworky a služby jádra

WebJET CMS používá Spring Framework 7. V aplikacích postavených na Spring MVC přijímá požadavek kontrolér. Výsledek může vykreslit šablona Thymeleaf nebo JSP. Přes REST může server poslat údaje přímo do prohlížeče, například do editovatelné tabulky DataTables v administraci. Přístup k chráněným REST službám kontroluje Spring Security spolu s [oprávněními WebJET CMS](../custom-apps/spring/rest-url.md). Další příklady obsahuje kapitola [Použité frameworky](../developer/frameworks/README.md).

Když návštěvník otevře stránku, jádro ji vyhledá podle domény a URL, ověří přístup a sestaví HTML z publikovaného obsahu, šablony projektu a vložených aplikací. Jádro také kontroluje nahrávané soubory, zaznamenává události do [auditu](../sysadmin/audit/README.md) a spouští [naplánované úlohy](../admin/settings/cronjob/README.md). Správce může sledovat čas generování stránek i provádění SQL dotazů v [monitorování serveru](../sysadmin/monitoring/README.md).

### Aplikace a administrace

Aplikace doplňují veřejný web například o novinky, fotogalerii, formulář nebo vyhledávání. Při [fulltextovém vyhledávání](../redactor/apps/search/README.md) může aplikace vyhledávat v indexu Apache Lucene. Vývojář může do zákaznického projektu přidat [vlastní aplikaci](../custom-apps/spring-mvc/README.md), zpřístupnit ji redaktorovi v editoru a doplnit obrazovku pro správu jejích údajů.

V administraci redaktor skládá stránku v editoru nebo v nástroji Page Builder a vkládá do ní aplikace. Editor komunikuje se serverem přes REST. Při uložení server ověří oprávnění redaktora. Podle zvolené akce a nastavení stránku uloží jako pracovní verzi, odešle ji na [schválení](../redactor/webpages/approve/README.md) nebo ji publikuje. Publikování lze naplánovat i na stanovenou dobu.

## Nasazení na jednom serveru a v clusteru

### Single Node – nasazení s jedním aplikačním uzlem

V nejjednodušším nasazení běží WebJET CMS na jednom aplikačním serveru v režimu `full`. Ten zobrazuje publikované stránky návštěvníkům a poskytuje administraci redaktorům. Při jeho odstávce jsou veřejný web i administrace dočasně nedostupné.

![Jeden aplikační server WebJET CMS v DMZ mezi dvěma firewally. Ve vnitřní síti jsou databáze, SMTP server, pracoviště správce a integrační rozhraní.](single-node-deployment.png ":size=515")

V zobrazeném příkladu přicházejí požadavky z internetu na aplikační server v DMZ. Ten ukládá obsah do databáze ve vnitřní síti a odesílá e-maily přes [SMTP server](config/README.md#odesílání-emailů). Správce přistupuje k administraci z vnitřní sítě. Integrační rozhraní může WebJET využít ke komunikaci s dalšími interními systémy.

### Cluster – oddělení veřejného webu a administrace

V tomto nasazení je z internetu dostupná pouze prezentační část v oddělené síťové zóně (DMZ). Redaktoři otevírají administraci z vnitřní sítě. Veřejný přístup k ní blokují pravidla směrování a firewallu.

![Síťové oddělení WebJET CMS. Návštěvníci přistupují přes load balancer na veřejné uzly v DMZ. Redaktoři přistupují na administrační uzel z vnitřní sítě.](network-architecture.png)

| Zóna | Nasazený archiv a role uzlu |
| --- | --- |
| Prezentační část (DMZ) | Na uzlech `app1` a `app2` je nasazen veřejný WAR bez administrační části (typ uzlu `public`). Load balancer (`NLB`) mezi ně rozděluje požadavky návštěvníků. |
| Vnitřní síť | Na uzlu `cms` je nasazen plný WAR s administrací (typ uzlu `full`). Redaktoři se připojují přímo na tento uzel, kde upravují a publikují obsah. |

Při [sestavení distribuce](versions.md#spuštění-a-vytvoření-distribuce) lze pro obě zóny vytvořit samostatné archivy. Například v projektu `basecms` se Spring Boot vytvoří úloha `buildAllArtifacts` veřejný archiv `basecms-public.war` a plný archiv `basecms-plain.war` pro externí Tomcat.

Když redaktor publikuje stránku, interní uzel zapíše změnu do společné databáze. Veřejné uzly čtou publikovaný obsah přes databázové spojení povolené na vnitřním firewallu. Uzly si přes tabulku `cluster_refresher` předávají oznámení o obnově vyrovnávací paměti.

Nastavení uzlů a vstupní proxy popisují [Konfigurace clusteru](config/README.md#cluster) a [Nastavení load balanceru](../sysadmin/pentests/README.md#nastavení-load-balanceru). Databázová oprávnění veřejného uzlu lze [omezit podle toho, které tabulky používá](config/ro-user.md).

#### Připravenost uzlu a směrování při výpadku

Pro **základní dostupnost** (*liveness*) nastavte v infrastruktuře TCP sondu na port Tomcatu na každém uzlu. Úspěšné spojení potvrzuje, že aplikační server přijímá spojení na daném portu. **Připravenost WebJET CMS** pro příjem požadavků (*readiness*) ověřuje HTTP health check `GET /components/server_monitoring/monitor.jsp` bez parametrů. Po uplynutí nastaveného času od startu a úspěšných aplikačních kontrolách vrátí HTTP `200` s textem `OK`. Při selhání kontroly nebo v servisním režimu vrátí HTTP `500`. Varianta `?nagios=1` pro externí dohled přeskočí pouze čekání po startu. [Kontroly uzlu a povolené IP adresy sond](../sysadmin/monitoring/README.md#vzdálené-monitorování-běhu-serveru)

V clusteru nastavte externí load balancer tak, aby pravidelně volal kontrolní bod přímo na každém uzlu. Pokud uzel opakovaně vrátí chybu nebo neodpoví včas, **load balancer jej vyřadí ze směrování** a nové požadavky posílá na ostatní připravené uzly. Po úspěšných kontrolách ho může opět zařadit. Interval, časový limit a počet kontrol pro vyřazení a opětovné zařazení určuje konfigurace load balanceru.

Takové nasazení umožňuje obsloužit nové požadavky při lokálním výpadku jednoho aplikačního uzlu, pokud je dostupný alespoň jeden další uzel se stejným úkolem. Výpadek společné databáze může zasáhnout všechny uzly. Její dostupnost proto závisí i na redundanci databázové vrstvy.

#### Plánované odstávky

Při plánované údržbě nebo nasazení nové verze lze uzly aktualizovat po jednom. Než jeden uzel restartujete, požadavky obsluhují ostatní uzly se stejným úkolem. Aktualizace může proběhnout bez výpadku služby, pokud mají tyto uzly dostatečnou kapacitu a původní i nová verze mohou během nasazení pracovat se společnou databází. [Postupná aktualizace uzlů v clusteru](../sysadmin/update/README.md#postupná-aktualizace-uzlů-v-klastru)

### GEO Cluster – nasazení ve dvou datových centrech

V tomto příkladu nasazení odolného vůči výpadkům (*fault-tolerant deployment*) jsou v primárním datovém centru (DC1) zdvojeny vstupní i datové služby. Druhé datové centrum (DC2) uchovává kopie dat pro obnovu při výpadku celé lokality.

![DC1 s dvojicemi load balancerů, cache serverů, databázových a souborových serverů as více aplikačními uzly. V DC2 jsou databázová a souborová replika.](fault-tolerant-deployment.png)

**Vysoká dostupnost v DC1.** Požadavky návštěvníků přecházejí přes firewall ke dvojici load balancerů (LB1 a LB2). Za nimi jsou dva cache servery. Ty mohou například odeslat obrázek z vyrovnávací paměti. Požadavky, které vyžadují zpracování ve WebJET CMS, směřují na aplikační uzly označené `app`. Jejich počet se volí podle zátěže. [Směrování při výpadku aplikačního uzlu](#připravenost-uzlu-a-směrování-při-výpadku)

Na datové vrstvě tvoří dvojice databázové servery DB1 a DB2 a souborové servery FS01 a FS02. Databáze uchovává například publikované stránky, souborové servery zpřístupňují aplikačním uzlem nahrané obrázky a přílohy. Replikaci údajů a přepnutí při výpadku zajišťuje zvolená databázová a úložišťová infrastruktura.

**Obnova při výpadku DC1 (disaster recovery).** Do externího datového centra se replikují databázová data na DB3 a soubory na FS32. Schéma v DC2 zobrazuje datovou vrstvu. Na obnovení webu po výpadku DC1 je třeba mít připraveno i aplikační prostředí s přístupem k oběma replikám a způsob, jak do něj přesměrovat návštěvníky. Čas obnovy závisí na postupu přepnutí a aktuálnost obnovených dat na způsobu replikace.

### Sdílení statických souborů mezi uzly

Uzly clusteru mohou sdílet nahrané obrázky a soubory přes síťový souborový systém (například NFS), přes společnou databázi (IWFS) nebo přes objektové úložiště kompatibilní s rozhraním S3.

#### NFS – síťový souborový systém

WebJET CMS standardně ukládá nahrané soubory na disk. V clusteru připojte ke všem uzlům, které soubory používají, stejný síťový souborový systém. Když redaktor nahraje obrázek přes administrační uzel, každý veřejný uzel jej může načíst ze stejného místa.

Na všech uzlech nastavte `enableStaticFilesExternalDir=true` a v proměnné `cloudStaticFilesDir` zadejte cestu k připojenému úložišti s lomítkem na konci, například `/mnt/cluster/static-files/`. Toto nastavení oddělí podle domény i [údaje aplikací](#oddělení-údajů-domén) včetně záznamů historie souborů.

Při správě více domén (`multiDomainEnabled=true`) má každá doména vlastní složky `/files` a `/images`. Složka `/shared` používají domény společně. Pro domény `www.example.org` a `www.example.net` vypadá standardní uspořádání na disku takto.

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

Na obou doménách tedy může být pod URL `/images/logo.png` jiné logo. URL `/shared/cennik.pdf` na obou doménách zpřístupňuje stejný soubor. První `shared` v cestě na disku označuje společný prostor domén, druhé odpovídá složce `/shared` v URL.

Při zapnutém verzování (`iwfs_useVersioning=true`) a výchozím `fileHistoryPath` má každá doména vlastní [historii souborů](../redactor/files/fbrowser/README.md#historie-souborů) v `WEB-INF/libfilehistory/`. Při zálohování domény zahrňte i tuto složku.

Při správě více domén musí také úloha na pozadí před zápisem souboru určit doménu. Pokud doména chybí, WebJET CMS neuloží historickou verzi do externího úložiště a zapíše chybu do logu.

Ve výchozím `syncExportStorageDir=auto` používají všechny uzly i domény společný adresář `WEB-INF/tmp/sync-export/` přímo pod globálním `cloudStaticFilesDir`. Toto [úložiště importů, exportů a historie obnovy](../redactor/webpages/import-export.md#úložiště-exportů-a-obnovy) nezpřístupňujte přes HTTP.

Ve výchozím `luceneIndexDir=auto` má každý uzel pod globálním `cloudStaticFilesDir` vlastní [index Lucene](../redactor/apps/search/README.md#úložiště-indexu-lucene). Například uzel `node1` používá `WEB-INF/lucene_index/node1/` a uzel `node2` používá `WEB-INF/lucene_index/node2/`. Všechny domény jednoho uzlu používají tentýž index.

Instalace s názvem `cloud` člení cestu i podle prvních tří znaků domény (například `e/x/a/example.org/`). Při vypnuté správě více domén se používá složka `defaulthost`. Související nastavení včetně `enableStaticFilesExternalDir` popisuje [Správa více domén](../frontend/setup/README.md#zpráva-více-domén).

#### IWFS – databázové úložiště

Chcete-li soubory z vybraných složek ukládat do databáze, nastavte `iwfs_useDB=true`. V proměnné `iwfs_dirsInDB` uveďte virtuální složky, například `/files/;/images/;`. Soubor nahraný na jednom uzlu mohou ostatní uzly číst ze společné databáze pod stejnou URL.

Při zápisu a čtení souboru IWFS používá dvě tabulky.

- `file_fat` eviduje soubory a složky. Pro soubor uchovává jeho identifikátor `file_fat_id`, virtuální cestu, velikost a čas poslední změny.
- `file_data` uchovává samotný obsah. Při zápisu WebJET rozdělí soubor na bloky a každý uloží jako samostatný řádek se stejným `file_fat_id`. Velikost bloku určuje `iwfs_blockSize` (výchozí 1 MiB). Při čtení `IwcmInputStream` načítá bloky postupně podle rostoucího `node_id`.

Každý uzel si v paměti udržuje mapování virtuálních cest na identifikátory souborů. Po zápisu WebJET oznámí ostatním uzlům clusteru, aby si toto mapování obnovili.

**Vyrovnávací paměť při stahování.** Při zapnutém `iwfs_useFileCache` může filtr `IwcmFsFilter` odeslat například opakovaně žádané malé logo z paměti uzlu a ušetřit čtení bloků z databáze. Limit na jeden soubor určuje `iwfs_maxFileSize`, limit na celou vyrovnávací paměť určuje `iwfs_maxCacheSize`. Samostatnou možností je `iwfs_writeToDisk`, při které si uzel může uložit lokální kopii souboru. Pokud doba její poslední změny odpovídá datu z IWFS, soubor se při dalším požadavku může odeslat z disku.

#### S3 - objektové úložiště

V novém projektu mohou všechny uzly ukládat soubory do společného bucketu přes rozhraní S3. Po nastavení připojení k úložišti zapněte `s3Enabled=true`. V `s3BucketName` zadejte název existujícího bucketu a v `s3UseForDirs` vyberte virtuální složky, například `/files,/images,/shared`. Redaktoři nadále nahrávají soubory přes průzkumník nebo galerii a návštěvníci k nim přistupují přes stejné URL.

### Sdílení uživatelských relací mezi uzly

#### Sticky sessions – směřování na jeden uzel

V základním nasazení uchovává Tomcat HTTP relaci včetně přihlášení pouze na uzlu, který ji vytvořil. Na load balanceru nastavte směrování požadavků téhož pořadu vždy na tento uzel.

**Při výpadku uzlu** začne uživatel na náhradním uzlu nový pořad. Při přístupu do administrace nebo k chráněnému obsahu může být nutné opětovné přihlášení.

#### Redis – sdílení relací mezi uzly

Tomcat může pomocí správce relací Redisson ukládat relace do společného Redisu. Uzly téže aplikace musí používat stejný Redis a stejnou předponu klíčů (`redis.key.prefix`). Postup pro dodaný kontejner popisuje kapitola [Relace v Redise](containers.md#relace-v-redise).

**Při výpadku uzlu** může náhradní uzel podle identifikátoru relace načíst její poslední uložený stav. Pokud je Redis dostupný a uložená relace je stále platná, uživatel pokračuje bez opětovného přihlášení.

## Výkonnost a škálovatelnost

WebJET CMS lze škálovat horizontálně přidáním veřejných aplikačních uzlů za load balancer. Počet uzlů závisí na počtu souběžných požadavků ve špičce a na tom, kolik práce vyžaduje jeden požadavek. Zobrazení článku z vyrovnávací paměti zatíží server jinak než vyhledávání nebo sestavení stránky pro přihlášeného uživatele.

Vyrovnávací paměť snižuje zátěž na třech úrovních.

- **Obsah stránky.** Při často navštěvované stránce může redaktor povolit [uložení jejího obsahu do paměti aplikačního uzlu](../sysadmin/performance/README.md#optimalizace-databázových-požadavek). Při dalším zobrazení uzel ušetří databázový dotaz na načtení obsahu.
- **Výstup aplikace.** Například u seznamu novinek lze nastavit, kolik minut budou návštěvníci dostávat již vygenerované HTML. První požadavek krátce před uplynutím této doby může spustit obnovu. Sdílená paměť je vhodná pro výstup, který je pro návštěvníky stejný.
- **Prohlížeč a reverzní proxy.** U statických souborů, například obrázků a stylů, WebJET nastavuje dobu platnosti přes HTTP hlavičku `Cache-Control`. V režimu `nginxProxyMode` s kladnou hodnotou `nginxProxyModePageCacheTime` může proxy NGINX odeslat z paměti i celou veřejnou stránku bez požadavku na aplikační uzel. Pravidla pro proxy musí ze sdílené paměti vyloučit administraci a odpovědi závislé na uživateli.

Při návrhu kapacity vycházejte ze [základních požadavků na server](setup/README.md#základní-požadavky-na-server) a očekávanou špičku ověřte zátěžovým testem na typických stránkách. [Monitorování serveru](../sysadmin/monitoring/README.md) ukáže využití procesoru, paměti a databázových spojení. Po zapnutí měření výkonu lze porovnat časy generování stránek, provádění aplikací a SQL dotazů. Před přidáním uzlů tak můžete zjistit, zda odezvu omezuje aplikační server, [databáze nebo sdílený souborový systém](../sysadmin/performance/README.md#měření-výkonu-databázového-serveru-a-souborového-systému).

![Zaznamenané hodnoty v monitorování serveru. Grafy porovnávají volnou a celkovou paměť jednotlivých uzlů v čase.](../sysadmin/monitoring/historical.png ":size=960")

Externí nástroj může pravidelně číst technické metriky přes chráněné REST API. Obchodní ukazatele poskytují používané aplikace, například elektronický obchod zpřístupňuje počet objednávek a tržby. [Provozní metriky pro centrální dohled](../sysadmin/monitoring/README.md#provozní-metriky-pro-centrální-dohled)

### Asynchronní a dávkové zpracování

WebJET CMS spouští naplánované úlohy mimo HTTP požadavky uživatele. Plánovač (`crontab`) spouští vestavěné úlohy, například dávkový zápis statistik návštěvnosti, i vlastní Java třídy nasazené v zákaznickém projektu. O tom, zda konkrétní operace proběhne na pozadí, rozhoduje její implementace. Například noční import vývojář připraví jako úlohu a správce nastaví čas a uzel spuštění. [Nastavení automatizovaných úloh](../admin/settings/cronjob/README.md)

Při čtení textových dat z externí URL může aplikace použít Persistent Cache. Při prvním volání pro URL bez uloženého výsledku aplikace čeká ke stažení. Další požadavky mohou číst uložený text, dokud jej naplánovaná úloha obnovuje na pozadí. [Persistent cache objekty](../sysadmin/data-deleting/README.md#persistent-cache-objekty)

## Bezpečnost

**Přístup k administraci a obsahu.** Administraci lze provozovat ve vnitřní síti, omezit její dostupnost podle IP adresy a při přihlášení vyžadovat dvoufaktorové ověření. U lokálních účtů používá WebJET ve výchozím nastavení k hasování hesel BCrypt. Opakované neúspěšné přihlášení může dočasně zablokovat. Podrobnosti uvádí [nastavení přihlašování](../sysadmin/pentests/README.md#přihlašování-do-administrace). [Skupiny práv](../admin/users/perm-groups.md) určují, které stránky, složky a aplikace může redaktor spravovat. Na veřejném webu lze přístup k [zaheslovaným stránkám](../redactor/zaheslovana-zona/README.md) povolit vybraným skupinám návštěvníků.

**Ochrana požadavků.** Součástí ochrany proti XSS je kontrola nepovolených výrazů v URL a parametrech požadavků. Při volání chráněných REST služeb z administrace WebJET ověřuje oprávnění uživatele a kontroluje [CSRF token](../custom-apps/spring/rest-url.md#csrf-token). Při práci s databází umožňují JPA a parametrizované SQL dotazy přes JDBC předávat vstupní hodnoty odděleně od příkazu, což chrání před SQL injection. Při nahrávání souborů lze omezit povolené přípony a velikost.

**Ochrana před přetížením.** Ve formulářích a dalších vybraných aplikacích lze [omezit počet a frekvenci požadavků](config/spam-protection.md) z jedné IP adresy. V clusteru tyto limity vyhodnocuje každý uzel samostatně. Má-li omezení platit pro celý web, nastavuje se na vstupní proxy před aplikačními uzly.

**Ochrana dat a audit.** Přenos mezi prohlížečem a serverem chrání HTTPS. Pro konkrétní formulář může správce zapnout také [šifrování hodnot ukládaných do databáze](../redactor/apps/form/encryption.md). K jejich přečtení je pak zapotřebí příslušný privátní klíč. V [audite](../sysadmin/audit/README.md) může správce podle času, typu události nebo uživatele dohledat například neúspěšné přihlášení, změnu oprávnění nebo změnu konfigurace.

## Oddělení údajů domén

Jedna instalace WebJET CMS může ve společné databázi spravovat více domén. Oddělení dat aplikací podle domény je volitelné a platí pro aplikace, které výběr domény zohledňují při ukládání i čtení záznamů.

### Údaje jednotlivých domén

- **Webové stránky a složky.** Při zapnuté správě více domén (`multiDomainEnabled=true`) má každá doména vlastní strom stránek. Stránka patří do složky přes `documents.group_id` a její příslušnost k doméně určuje `groups.domain_name`. Takto mohou mít dvě domény například vlastní stránku s adresou `/kontakt/`.
- **Údaje aplikací.** Ve standardní vícedoménové instalaci používají aplikace ve výchozím nastavení společná data (`enableStaticFilesExternalDir=false`). Při nastavení `enableStaticFilesExternalDir=true` má každá doména například vlastní bannery, vložené skripty a záznamy galerie. Tyto aplikace ukládají identifikátor domény do sloupce `domain_id` (v Javě `domainId`) a podle něj vybírají záznamy aktuální domény. Při vlastních aplikacích je třeba tuto vazbu zohlednit iv databázových dotazech. [Oddělení dat v aplikacích](../developer/datatables/domainid.md)

### Společné údaje mezi doménami

| Údaje | Rozsah sdílení |
| --- | --- |
| Konfigurace a překladové klíče | Základní hodnoty platí pro celou instalaci. U `constantsAliasSearch=true` lze podporovanou proměnnou nebo překladový klíč přepsat pro konkrétní doménu. Například `demo.example.org-smtpServer` má na této doméně přednost před `smtpServer`. Pokud má doména nastaven alias, použije se jako prefix alias. [Propojení na doménu](../frontend/webpages/customfields/README.md#propojení-na-doménu) |
| Skupiny šablon a skupiny médií | Skupiny šablon jsou společné. Jejich viditelnost závisí na šablonách dostupných uživateli a v režimu MultiWeb také na aliasu domény. Skupiny médií mohou být globální nebo omezené na vybrané složky. [Omezení v MultiWebu](multiweb/README.md#omezení) |
| Uživatelé a oprávnění | Ve standardní vícedoménové instalaci jsou uživatelské účty společné. V režimu MultiWeb má každá doména vlastní seznam uživatelů. Definice skupin uživatelů a skupin práv jsou společné. Výběr skupin uživatelů lze omezit podle aliasu domény, přístup ke konkrétním stránkám a souborům podle přidělených práv. |
| Číselníky | Domény používají stejné typy číselníků i jejich položky. [Číselníky](../redactor/apps/enumeration/README.md) |
| Hromadný e-mail | Doménové limity odesílání jsou společné pro instalaci. Doména v tomto pravidle je doména e-mailové adresy příjemce, například `gmail.com`. [Doménové limity](../redactor/apps/dmail/domain-limits/README.md) |
| Provozní údaje | Audit shromažďuje události celé instalace. Monitorování sbírá hodnoty podle aplikačních uzlů. Společný je i plán automatizovaných úkolů, u kterých lze určit uzel provedení. |

V režimu **MultiWeb** se z řídící domény standardně spravují i ​​některá pravidla uložená podle domény. Například pravidla HTTP hlaviček i regulární výrazy GDPR mají v databázi sloupec `domain_id`. Řídící doména zároveň zpřístupňuje operace pro celou instalaci, například aktualizaci a restart. Další omezení administrace popisuje [MultiWeb – aplikace dostupné pouze v řídicí doméně](multiweb/README.md#aplikace-dostupné-jen-v-řídící-doméně).

## Auditování

V administraci v části **Audit → Vyhledávání** správce dohledá, kdo a kdy provedl auditovanou změnu. WebJET CMS ukládá do databáze čas, typ a popis události, při operaci přihlášeného uživatele i jeho ID. Záznam může obsahovat také IP adresu, doménu a adresu požadavku. Jednotlivé typy událostí popisuje [dokumentace k auditu](../sysadmin/audit/README.md).

![Vyhledávání v auditu s filtry podle data a času, typu události, uživatele a popisu.](../sysadmin/audit/audit-search.png ":size=960")

Rozsah auditu závisí na operaci. Například při úpravě objednávky v elektronickém obchodě záznam obsahuje původní a nové hodnoty změněných polí. Při přihlášení se zaznamenává samotná událost. Ve vlastní aplikaci může vývojář zapnout [auditování změn JPA entit](../developer/backend/auditing.md) nebo zapsat konkrétní událost přes `Adminlog.add(...)`.

V části **Audit → Seznam oznámení** může správce vybrat typ události, zadat e-mail příjemce a případně upřesnit, jaký text má popis události obsahovat. Takto může například dostávat upozornění na databázové chyby typu `SQLERROR`. [Nastavení oznámení](../sysadmin/audit/audit-notifications.md)

### Odesílání auditu do externí platformy

WebJET CMS standardně ukládá audit do své databáze. Napojení například externí auditovací službu je projektová integrace. Způsob přenosu závisí na vstupu, který centrální platforma přijímá.

- **Sběr ze souboru.** Pokud platforma podporuje sběr auditních souborů, nastavte v `auditFileLocation` cestu k souboru a nakonfigurujte sběrný nástroj pro jeho čtení a odesílání. Při zpracování zohledněte oddělovač polí (`auditLogSeparator`, výchozí `|`) a kódování (`auditLogEncoding`, výchozí `windows-1250`).
- **Přímé odesílání.** Vývojář implementuje rozhraní `sk.iway.iwcm.AdminlogCustomLogger` a do proměnné `adminlogCustomLogger` zadá úplný název třídy včetně balíku. Při zápisu auditu WebJET CMS zavolá metodu `addLog` s typem události, kontextem požadavku (`RequestBean`), původním popisem a časem. Implementace připraví a odešle záznam ve formátu a protokolu dohodnutém se správcem platformy. Může jej také předat samostatnému `logger` s příslušným `appender` v Logback.

Samotné nastavení `Logback` pro provozní zprávy nezajišťuje přenos úplných auditních záznamů. Příjem v externí službě ověřte například vyhledáním auditované změny skupiny práv v obou systémech a porovnáním času, typu události a uživatele. Vyžaduje-li se doručení i po výpadku spojení, sběrný nástroj nebo vlastní integrace musí uchovat neodeslané záznamy a zopakovat přenos.

## Logování

Provozní zprávy a chyby zapisuje WebJET CMS přes rozhraní **SLF4J** a knihovnu **Logback**. Cíl zápisu určuje *appender* v souboru `WEB-INF/classes/logback.xml`. Pro celou aplikaci i pro jednotlivé Java balíky může správce nastavit [úroveň logování](../sysadmin/audit/audit-log-levels.md).

- `ConsoleAppender` ve výchozí konfiguraci zapisuje na standardní výstup aplikačního serveru.
- `InMemoryLoggerAppender` je součástí výchozí konfigurace WebJET CMS. Po zapnutí `loggingInMemoryEnabled=true` zpřístupní v části **Audit → Poslední logy** poslední zprávy z vybraného uzlu clusteru. Počet zpráv určuje `loggingInMemoryQueueSize` (výchozí 200). [Poslední logy](../sysadmin/audit/memory-logging.md)
- `FileAppender` zapisuje do souboru. `RollingFileAppender` umožňuje soubory střídat podle času nebo velikosti, například při sběru logů ze souborů.
- `SyslogAppender` odesílá zprávy na syslog server. `SSLSocketAppender` posílá přes TLS události ve formátu Logbacku příjemci, který je dokáže zpracovat. [Síťové appendery Logbacku](https://logback.qos.ch/manual/appenders-network.html)

![Poslední logy z vybraného uzlu clusteru s názvem třídy, úrovní logování, časem a textem zprávy.](../sysadmin/audit/memory-logging.png ":size=960")

Pro centrální sběr provozních logů vyberte stávající appender podle vstupu logovací platformy. Pokud platforma vyžaduje vlastní formát nebo způsob přenosu, lze doplnit vlastní appender odvozený od `AppenderBase`. [Konfigurace logování ve WebJET CMS](config/README.md#logování) a [implementace vlastního appendera](https://logback.qos.ch/manual/appenders-extending.html).
