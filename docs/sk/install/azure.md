# Spustenie WebJET CMS v Azure

Pre nový projekt v Azure tenante zákazníka odporúčame začať pilotom na **Azure App Service na Linuxe**, s databázou **Azure Database for PostgreSQL Flexible Server** a úložiskom **Azure Files** pre nahrané súbory. Ak projekt potrebuje vlastný obraz Tomcatu, odporúčame ako druhú možnosť **Azure Container Apps**. Pri oboch variantoch spravuje virtuálne servery Microsoft.

Ide o odporúčania pre návrh nasadenia. Postup predpokladá znalosť správy Azure, najmä virtuálnych sietí, identít a oprávnení. Výber služieb a ich nastavenia prispôsobte verzii WebJET CMS, dostupnosti služieb v regióne a pravidlám zákazníckeho tenantu. Pred produkčným nasadením overte na projektovom WAR celý postup od publikovania stránky až po jej zobrazenie po výmene inštancie.

| Kedy zvoliť službu | Čo nasadíte | Čo spravuje projektový tím |
| --- | --- | --- |
| **App Service** – projektu vyhovuje Tomcat spravovaný Microsoftom. Pre Linux Microsoft uvádza aj Tomcat 11.0 s OpenJDK 17. | WAR pre externý Tomcat | Aplikáciu, nastavenia JVM, pripojenia a kapacitu plánu. |
| **Container Apps** – s aplikáciou chcete distribuovať aj vlastný `server.xml`, knižnice Tomcatu alebo nástroje ako ImageMagick. | Linuxový obraz s Tomcatom, rozbaleným WAR a potrebnými knižnicami | Okrem aplikácie aj obsah obrazu vrátane aktualizácií Javy, Tomcatu a systémových balíkov. |

Verziu Javy a Tomcatu porovnajte s požiadavkami konkrétneho vydania. Pri výbere kapacity zohľadnite aj pamäť mimo Java heapu. WebJET pre server uvádza minimálne 8 GB RAM a pre aplikácie s vyššou záťažou aspoň 12 GB. Kapacitu pre produkciu overte pri publikovaní, spracovaní obrázkov a očakávanej návštevnosti. [Požiadavky WebJET CMS](setup/README.md#základné-požiadavky-na-server), [prostredia App Service](https://learn.microsoft.com/en-us/azure/app-service/language-support-policy) a [serverless platforma Container Apps](https://learn.microsoft.com/en-us/azure/container-apps/overview)

## Príprava projektu a siete

1. **Zostavte distribúciu zákazníckeho projektu.** Napríklad v projekte založenom na `basecms` vytvorí `./gradlew buildAllArtifacts` archív `build/libs/basecms-plain.war` pre externý Tomcat a `basecms-public.war` pre verejný uzol bez administrácie. Názvy súborov závisia od názvu projektu. Pre pilot s jedným uzlom použite plný archív a obmedzte prístup na pilotný web. [Zostavenie distribúcie](versions.md#spustenie-a-vytvorenie-distribúcie)
2. **Pripravte sieť v predplatnom zákazníka.** Aplikácia potrebuje zo svojho prostredia preložiť DNS mená databázy a úložiska a pripojiť sa k nim. Pri privátnej databáze prepojte privátnu DNS zónu s virtuálnou sieťou aplikácie. Pre PostgreSQL povoľte spojenie na TCP port 5432, pre Azure Files cez SMB na TCP port 445 alebo cez NFS na TCP port 2049. Zohľadnite aj používaný SMTP server a projektové integrácie. [Privátna sieť pre PostgreSQL](https://learn.microsoft.com/en-us/azure/postgresql/network/concepts-networking-private)
3. **Určte, odkiaľ budú pristupovať redaktori.** Ak má byť administrácia iba vo firemnej sieti, nasaďte plný WAR na samostatnú internú aplikáciu a verejný WAR na aplikáciu pre návštevníkov. [Oddelenie webu a administrácie](architecture.md#cluster-oddelenie-verejného-webu-a-administrácie)

   - V **App Service** slúži *VNet integration* na odchádzajúce spojenia. Pre interný vstup môžete použiť *private endpoint* s privátnym DNS a vypnúť verejný prístup k administračnej aplikácii. [VNet integration](https://learn.microsoft.com/en-us/azure/app-service/overview-vnet-integration) a [private endpoint v App Service](https://learn.microsoft.com/en-us/azure/app-service/overview-private-endpoint)
   - V **Container Apps** je aplikácia s *internal ingress* dostupná iba z toho istého prostredia Container Apps. Ak sa majú redaktori pripájať cez VPN z firemnej siete, môžete vytvoriť interné prostredie s privátnou vstupnou IP adresou a aplikácii v ňom nastaviť *external ingress*. Z firemnej siete musí na túto privátnu adresu fungovať smerovanie aj DNS. [Dostupnosť prostredia a aplikácie v Container Apps](https://learn.microsoft.com/en-us/azure/container-apps/ingress-overview)

## Databáza a prvá inicializácia

Pre nový projekt odporúčame **Azure Database for PostgreSQL Flexible Server** s PostgreSQL 16 alebo novším. WebJET CMS dodáva ovládač JDBC aj skript na vytvorenie schémy a počiatočných údajov pre PostgreSQL.

1. Vytvorte databázu a účet pre WebJET. Pred inicializáciou pridajte `unaccent` medzi povolené rozšírenia v parametri servera `azure.extensions`. Inštalačný skript vytvára rozšírenie v schéme `webjet_cms` pre vyhľadávanie bez diakritiky. Dohodnite so správcom databázy, kto vytvorí rozšírenie a ktorý účet bude môcť vytvárať a meniť objekty schémy pri aktualizáciách. [Povolenie rozšírení v Azure](https://learn.microsoft.com/en-us/azure/postgresql/extensions/how-to-allow-extensions)
2. Pre novú databázu vykonajte prvotné naplnenie podľa návodu pre vašu verziu WebJET CMS. Môžete ho spustiť z lokálneho Tomcatu na pracovisku, ktoré má privátne spojenie s databázou. V sprievodcovi otvorenom na `localhost` zadajte pripojenie k pripravenej databáze vrátane schémy a parametrov TLS. Po inicializácii zmeňte počiatočné heslo správcu a ukončite lokálnu inštanciu. Pre bežnú prevádzku v Azure použite projekt s vypnutým režimom inštalácie. Pri presune existujúcej inštalácie obnovte jej databázu aj zodpovedajúce nahrané súbory. [Zriadenie novej inštalácie](setup/README.md) a [migrácia medzi prostrediami](migrate-dev-prod.md)
3. Pre pripojenie použite DNS meno servera z portálu Azure a overenie certifikátu aj mena servera. V príklade nižšie pgJDBC číta dôveryhodné koreňové certifikáty zo súboru PEM. Pripravte ho podľa pokynov Azure a sprístupnite na čítanie procesu Tomcatu na uvedenej ceste, prípadne cestu v JDBC URL zmeňte. [TLS pre Azure PostgreSQL](https://learn.microsoft.com/en-us/azure/postgresql/security/security-tls-how-to-connect) a [TLS v pgJDBC](https://jdbc.postgresql.org/documentation/ssl/)

**Azure SQL Database** zvážte pri existujúcom projekte na Microsoft SQL Serveri alebo ak ho vyžaduje zákazník. Štandardný profil WebJET CMS pre SQL Server používa jTDS. Pri výbere Azure SQL Database overte na konkrétnom projekte ovládač JDBC, prihlásenie požadované zákazníkom, TLS, vytvorenie schémy a vykonanie aktualizačných SQL skriptov. Zahrňte aj priame SQL dotazy zákazníckych aplikácií. [Databázové profily WebJET CMS](setup/README.md#vytvorenie-db-schémy) a [rozdiely medzi SQL Serverom a Azure SQL Database](https://learn.microsoft.com/en-us/azure/azure-sql/database/transact-sql-tsql-differences-sql-server?view=azuresql)

## Pripojenie WebJET CMS k databáze a súborom

WebJET načíta parametre databázy z prostredia, ak v súbore `poolman.xml` nájde dátový zdroj `iwcm`. Pre spravovaný Tomcat ho môžete pribaliť ako `WEB-INF/classes/poolman.xml`. Pri projektovom obraze ho môžete uložiť mimo WAR a určiť jeho cestu vlastnosťou JVM `-DwebjetPoolmanPath`. Ak hodnoty pripojenia dodáva Azure, stačí táto definícia. [Externé databázové spojenie](external-configuration.md#externé-databázové-spojenie)

```xml
<poolman>
    <datasource>
        <dbname>iwcm</dbname>
    </datasource>
</poolman>
```

| Premenná prostredia | Príklad alebo spôsob nastavenia |
| --- | --- |
| `webjetDbDriver` | `org.postgresql.Driver` |
| `webjetDbUrl` | `jdbc:postgresql://<server>.postgres.database.azure.com:5432/<databaza>?currentSchema=webjet_cms&sslmode=verify-full&sslrootcert=/etc/webjet/azure-postgresql.pem` |
| `webjetDbUserName` | Meno vytvoreného databázového účtu. |
| `webjetDbPassword` | Heslo dodané aplikácii cez odkaz na tajomstvo. |
| `webjet_cloudStaticFilesDir` | `/mounts/webjet/` vrátane koncovej lomky. Cesta musí zodpovedať pripojeniu Azure Files. |

V App Service definujte tieto premenné v nastaveniach aplikácie. Pre heslo použite odkaz na **Azure Key Vault** a prideľte spravovanej identite aplikácie oprávnenie na čítanie tajomstva. V Container Apps vytvorte tajomstvo na úrovni aplikácie, prípadne s odkazom na Key Vault. V definícii kontajnera ho priraďte k premennej `webjetDbPassword` ako `secretRef`. [Key Vault v App Service](https://learn.microsoft.com/en-us/azure/app-service/app-service-key-vault-references) a [tajomstvá v Container Apps](https://learn.microsoft.com/en-us/azure/container-apps/manage-secrets)

**Pre nahrané súbory vytvorte zdieľaný priečinok v Azure Files.** Pre Container Apps vyberte klasický *file share* v účte úložiska. Pripojte ten istý priečinok na `/mounts/webjet` do všetkých uzlov jednej inštalácie. Uzly, ktoré ukladajú prílohy alebo generujú náhľady, potrebujú právo zápisu. WebJET tak môže obsluhovať `/files` a `/images` pod rovnakými URL aj po výmene inštancie. Pri viacerých doménach skontrolujte aj členenie priečinkov a nastavenie `enableStaticFilesExternalDir`. [Usporiadanie súborov medzi uzlami](architecture.md#zdieľanie-statických-súborov-medzi-uzlami) a [nastavenie domén](../frontend/setup/README.md#správa-viacerých-domén)

Pri požiadavke na priame ukladanie objektov do **Azure Blob Storage** treba doplniť integráciu pre jeho API. Zdokumentované objektové úložisko WebJET CMS používa rozhranie S3. Pre redakčné nahrávanie odporúčame Azure Files, kde aplikácia zapisuje do pripojeného súborového systému. [Objektové úložisko vo WebJET CMS](architecture.md#s3-objektové-úložisko)

## Variant A – Azure App Service

1. V portáli vytvorte **Web App**, zvoľte publikovanie kódu (*Code*), Linux a prostredie **Tomcat 11.0 / Java 17** pre aktuálnu verziu WebJET CMS. Pre uzol s plánovačom zvoľte plán s **Always On** a funkciu zapnite, aby naplánované úlohy bežali aj bez návštevnosti. [Podporované prostredia](https://learn.microsoft.com/en-us/azure/app-service/language-support-policy) a [nastavenie Always On](https://learn.microsoft.com/en-us/azure/app-service/configure-common)
2. Pripojte aplikáciu k sieti databázy a nastavte vyššie uvedené premenné. V **Configuration → Path mappings → New Azure Storage Mount** pripojte Azure Files na `/mounts/webjet`. Pri SMB overte, či pravidlá tenantu umožňujú pripojenie pomocou kľúča účtu úložiska. App Service umožňuje uložiť kľúč v Key Vault. Pri požiadavke na NFS skontrolujte požiadavky služby na typ účtu a privátnu sieť. [Pripojenie úložiska k App Service na Linuxe](https://learn.microsoft.com/en-us/azure/app-service/configure-connect-to-azure-storage?pivots=container-linux)
3. Ponechajte zapnuté rozbalenie WAR (`AZURE_UNPACK_WARS=true`), aby WebJET získal cestu k súborom aplikácie. Porovnajte s projektovým Tomcatom nastavenia JSP a konektora, najmä `maxPartCount` pri ukladaní formulárov. Ak projekt vyžaduje vlastné knižnice alebo úpravy servera, ktoré v spravovanom prostredí neviete zachovať pri aktualizácii, použite variant s vlastným obrazom. [Nastavenia Tomcatu v App Service](https://learn.microsoft.com/en-us/azure/app-service/configure-language-java-deploy-run?pivots=platform-linux) a [požiadavky projektu na Tomcat](versions.md)
4. Nasaďte hotový WAR z počítača alebo CI s Azure CLI a prístupom k nasadzovaciemu rozhraniu aplikácie. V príklade nahraďte názvy skupiny zdrojov a aplikácie a cestu k lokálnemu archívu. Pri privátnom prístupe overte aj DNS a pripojenie nasadzovacieho nástroja k adrese SCM aplikácie. [Nasadenie archívu WAR](https://learn.microsoft.com/en-us/azure/app-service/deploy-zip)

   ```sh
   az webapp deploy --resource-group "<skupina-zdrojov>" \
     --name "<nazov-aplikacie>" --type war --src-path build/libs/basecms-plain.war
   ```

5. V **Monitoring → Health check** nastavte cestu `/components/server_monitoring/monitor.jsp`. V **Monitoring → Log stream** sledujte štart Tomcatu, pripojenie k databáze a výsledok migrácií. Na pilotnej doméne otvorte `/admin/` a vykonajte kontroly uvedené nižšie. [Health check](https://learn.microsoft.com/en-us/azure/app-service/monitor-instances-health-check) a [prevádzkové logy App Service](https://learn.microsoft.com/en-us/azure/app-service/troubleshoot-diagnostic-logs)

## Variant B – Azure Container Apps

1. Pripravte **Azure Container Registry** (ACR) a **Container Apps environment** v sieti s prístupom k databáze a úložisku. V ukážke sa obraz zostavuje z koreňového priečinka projektu, kde sú `docker/Dockerfile` a hotový WAR. Použite aktuálny prihlasovací názov servera ACR a značku identifikujúcu konkrétne vydanie. Pri zostavovaní napríklad na Apple Silicon zadajte cieľovú platformu `linux/amd64`. [Kontajnerový príklad WebJET CMS](containers.md), [podporované obrazy](https://learn.microsoft.com/en-us/azure/container-apps/containers) a [publikovanie obrazu do ACR](https://learn.microsoft.com/en-us/azure/container-registry/container-registry-get-started-docker-cli)

   ```sh
   az acr login --name "<nazov-registra>"
   docker buildx build --platform linux/amd64 --file docker/Dockerfile \
     --build-arg WAR_FILE=build/libs/basecms-plain.war \
     --tag "<prihlasovaci-server-acr>/webjet/cms:<verzia>" --push .
   ```

2. V prostredí vytvorte **Container App** s týmto obrazom. Spravovanej identite povoľte čítanie obrazu z príslušného repozitára v ACR a vyberte ju pre prístup k registru. V nastaveniach kontajnera zadajte databázové premenné a cestu k súborom. Pri použití dodaného Dockerfile pridajte do `JAVA_OPTS` hodnotu `-DwebjetPoolmanPath=/usr/local/tomcat/conf/poolman.xml`. Obraz už tento súbor obsahuje. Ostatné potrebné voľby JVM prevezmite z konfigurácie projektu. Pri vytváraní revízie nastavte aj potrebné hodnoty z lokálneho `docker-compose.yml`, napríklad časové pásmo a voľby pre JSP. [Načítanie obrazu z ACR cez spravovanú identitu](https://learn.microsoft.com/en-us/azure/container-apps/managed-identity-image-pull)
3. Pre Azure Files pridajte zdieľaný priečinok do **Volume mounts** na úrovni *Container Apps environment*. V revízii aplikácie vytvorte zväzok z tohto úložiska a pripojte ho ku kontajneru na `/mounts/webjet`. Prístupový režim aj oprávnenia musia dovoliť zápis používateľovi, pod ktorým beží Tomcat. [Pripojenie Azure Files ku kontajneru](https://learn.microsoft.com/en-us/azure/container-apps/storage-mounts)
4. Zapnite **HTTP ingress** pre zamýšľaný okruh klientov. Pre dodaný obraz nastavte **Target port** na `8080`. Azure môže ukončiť HTTPS na vstupe a poslať požiadavku na HTTP konektor Tomcatu. Overte, že odkazy a presmerovania WebJETu používajú verejnú doménu a schému HTTPS. [Nastavenia ingressu](https://learn.microsoft.com/en-us/azure/container-apps/ingress-how-to) a [WebJET za load balancerom](../sysadmin/pentests/README.md#nastavenie-load-balancera)
5. Pilot začnite s jednou replikou (`minReplicas=1`, `maxReplicas=1`). Aj po zapnutí škálovania ponechajte pre aplikáciu s plánovačom najmenej jednu repliku. Na porte `8080` nastavte TCP sondu pre štart a beh Tomcatu a HTTP sondu *readiness* na `/components/server_monitoring/monitor.jsp`. Čas pre štart nastavte podľa prvého spustenia vrátane databázových migrácií. [Škálovanie Container Apps](https://learn.microsoft.com/en-us/azure/container-apps/scale-app) a [nastavenie sond](https://learn.microsoft.com/en-us/azure/container-apps/health-probes)

6. Po spustení skontrolujte logy novej revízie. Pri chybe ešte pred štartom Tomcatu otvorte systémový log a overte stiahnutie obrazu a pripojenie zväzku. Po štarte sledujte výstup aplikácie vo vybranej replike. [Logy Container Apps](https://learn.microsoft.com/en-us/azure/container-apps/log-streaming)

   ```sh
   az containerapp logs show --resource-group "<skupina-zdrojov>" \
     --name "<nazov-aplikacie>" --type system --tail 50
   ```

## Centrálne logovanie a metriky v Azure Application Insights

Na každom uzle WebJET CMS môžete zapnúť **Application Insights Java agent 3.x**. Agent v JVM Tomcatu zachytáva správy zo SLF4J/Logbacku, prichádzajúce HTTP požiadavky, volania cez JDBC a štandardné metriky JVM. Odosiela ich priamo do Application Insights. Pre tento zber netreba meniť WAR, pridávať Azure appender do `logback.xml` ani sprístupniť administračné REST API. [Automatický zber telemetrie pre Javu](https://learn.microsoft.com/en-us/azure/azure-monitor/app/opentelemetry-collect-detect?tabs=java)

- **App Service so spravovaným Tomcatom na Linuxe.** V časti **Application Insights** zapnite monitorovanie, vyberte existujúci centrálny prostriedok zákazníka a potvrďte zmenu s reštartom. App Service pripojí agenta k JVM. Pri nastavení cez premenné použite `ApplicationInsightsAgent_EXTENSION_VERSION=~3` a do `APPLICATIONINSIGHTS_CONNECTION_STRING` vložte celý pripojovací reťazec cieľového prostriedku. [Monitorovanie Javy v App Service](https://learn.microsoft.com/en-us/azure/app-service/monitor-app-service?tabs=java)
- **Container Apps s vlastným Tomcatom.** Do obrazu pridajte JAR zvoleného vydania agenta, napríklad pod názvom `/opt/azure/applicationinsights-agent.jar`. K existujúcim voľbám Tomcatu v `CATALINA_OPTS` pridajte `-javaagent:/opt/azure/applicationinsights-agent.jar`. Nastavte rovnakú premennú `APPLICATIONINSIGHTS_CONNECTION_STRING` a nasaďte novú revíziu. [Pripojenie Java agenta k JVM](https://learn.microsoft.com/en-us/azure/azure-monitor/app/opentelemetry-enable?tabs=java)

Z každej repliky povoľte odchádzajúce HTTPS spojenie na adresu príjmu telemetrie (`IngestionEndpoint`). Ak zákazník vyžaduje overenie cez Microsoft Entra ID, prideľte spravovanej identite aplikácie rolu **Monitoring Metrics Publisher** na cieľovom prostriedku a zapnite jej použitie v agentovi. [Overenie agenta cez Microsoft Entra ID](https://learn.microsoft.com/en-us/azure/azure-monitor/app/azure-ad-authentication)

### Aplikačné, prevádzkové a auditné logy

Agent zbiera správy, ktoré prejdú úrovňou logovania vo WebJET CMS aj v agentovi. Predvolená úroveň agenta je `INFO`. Ak požadujete aj správy `DEBUG`, povoľte ich pre príslušné balíky vo WebJET CMS a nastavte `APPLICATIONINSIGHTS_INSTRUMENTATION_LOGGING_LEVEL=DEBUG`. V **Application Insights → Logs** nájdete správy v `traces` a správy s objektom výnimky v `exceptions`. [Úrovne logovania WebJET CMS](config/README.md#logovanie) a [konfigurácia Java agenta](https://learn.microsoft.com/en-us/azure/azure-monitor/app/java-standalone-config)

Pri požiadavke na všetky záznamy vypnite vzorkovanie, napríklad nastavením `{"sampling":{"percentage":100}}` v premennej `APPLICATIONINSIGHTS_CONFIGURATION_CONTENT`. Overte aj vzorkovanie pri príjme, filtre a denný limit dát v Azure. Po dosiahnutí limitu môže Azure prerušiť príjem logov. Lokálne logy používajte ako doplnok pri diagnostike. [Vzorkovanie v agentovi](https://learn.microsoft.com/en-us/azure/azure-monitor/app/java-standalone-config) a [denný limit príjmu](https://learn.microsoft.com/en-us/azure/azure-monitor/logs/daily-cap)

| Zdroj mimo aplikačného loggera | Ako zabezpečiť centrálny zber |
| --- | --- |
| Logy hostiteľskej služby | V **Diagnostic settings** App Service vyberte požadované kategórie vrátane HTTP a platformových logov. V Container Apps nastavte zber systémových a konzolových logov na úrovni prostredia. Tieto logy sa ukladajú do samostatných tabuliek v centrálnom **Log Analytics workspace** zákazníka. Pre spoločné vyhľadávanie prepojte Application Insights s týmto pracovným priestorom. [Kategórie App Service](https://learn.microsoft.com/en-us/azure/azure-monitor/reference/supported-logs/microsoft-web-sites-logs), [zber v Container Apps](https://learn.microsoft.com/en-us/azure/container-apps/log-options) a [pracovný priestor pre Application Insights](https://learn.microsoft.com/en-us/azure/azure-monitor/app/create-workspace-resource) |
| Súborové logy Tomcatu | Dodaný kontajnerový príklad zapisuje prístupový log cez `AccessLogValve` do priečinka `logs`. Ak sa vyžaduje pôvodný prístupový záznam, pripojte k súborom zberač alebo presmerujte výstup do centrálne zbieranej konzoly. Overte príjem aj po rotácii súboru alebo výmene repliky. |
| Audit WebJET CMS | Audit sa ukladá do databázy. Ak patrí do požadovaného rozsahu, nastavte zber auditného súboru z `auditFileLocation`. Druhou možnosťou je v premennej `adminlogCustomLogger` zaregistrovať projektovú implementáciu `AdminlogCustomLogger`, ktorá dohodnuté auditné polia zapíše cez Logback a agent ich odošle. Pri požiadavke na doručenie aj po výpadku použite trvalé uloženie neodoslaných záznamov a opakovanie prenosu. [Odosielanie auditu do externej platformy](architecture.md#odosielanie-auditu-do-externej-platformy) |

### Technické a obchodné metriky

Bez úpravy aplikácie môžete sledovať napríklad trvanie a chybovosť HTTP požiadaviek, využitie CPU procesu a obsadenie pamäte JVM. Ďalšie hodnoty, ktoré aplikácia alebo knižnica už vystavuje cez JMX, môže agent zbierať po nastavení `jmxMetrics` v `applicationinsights.json`. [Metriky JVM a konfigurácia JMX](https://learn.microsoft.com/en-us/azure/azure-monitor/app/java-standalone-config#configure-jmx-metrics)

Obchodné ukazovatele vyberte podľa procesov, ktorých výpadok potrebujete rozpoznať. Spôsob zberu závisí od toho, kde údaj vzniká.

- **Udalosť už má vlastnú logovú správu.** Elektronický obchod napríklad po uložení objednávky zapíše správu `Objednavka ulozena, id=` na úrovni `INFO`. Po nastavení úplného zberu môžete v Application Insights sledovať počet takýchto správ za interval pomocou dotazu nad `traces`.
- **Údaj poskytuje REST API.** Napríklad `GET /admin/rest/eshop/stats` vráti štatistiky objednávok. Na prenos do Azure potrebujete externý zberač, ktorý sa prihlási do API, prečíta hodnotu za zvolené obdobie a odošle ju ako vlastnú metriku. [Metriky dostupné cez REST vo WebJET CMS](../sysadmin/monitoring/README.md#prevádzkové-metriky-pre-centrálny-dohľad)
- **Proces potrebuje vlastné počítadlo.** Ak chcete napríklad sledovať počet úspešne prijatých žiadostí, v projektovej aplikácii zvýšte počítadlo cez **OpenTelemetry API** po úspešnom uložení žiadosti. Agent odošle vlastnú metriku do Application Insights. [Vlastné metriky v Application Insights](https://learn.microsoft.com/en-us/azure/azure-monitor/app/opentelemetry-add-modify?tabs=java)

**Overenie v pilote.** Otvorte testovaciu stránku a vyhľadajte jej URL v `requests`. Spustite úlohu `sk.iway.iwcm.system.cron.Echo` s jedinečným testovacím textom a vyhľadajte ho v `traces`. V **Metrics** overte hodnotu `Heap Memory Used (MB)`. Pre každý požadovaný zdroj mimo JVM vyhľadajte známy záznam v cieľovom pracovnom priestore. Pri obchodnom počítadle vykonajte jednu úspešnú a jednu zamietnutú operáciu a overte prírastok o jednu. [Automatizované úlohy](../admin/settings/cronjob/README.md)

## Automatické škálovanie a úlohy na pozadí

WebJET CMS v režime `clusterNames=auto` umožňuje pridávať a odoberať uzly počas prevádzky bez úprav zoznamu členov klastra. Počet replík podľa záťaže riadi Azure. Na každej replike nastavte `webjet_clusterNames=auto` a pripojenie k spoločnej databáze. Nový uzol si pri štarte odvodí meno spravidla z `HOSTNAME` a cez tabuľku `cluster_refresher` prijíma oznámenia napríklad o zmene publikovaného obsahu. [Režim auto](config/README.md#režim-auto)

Každý uzol má vlastný plánovač. Zo spoločnej tabuľky `crontab` si načíta úlohy, ktoré mu patria podľa poľa **Beží na uzle** v časti **Nastavenia → Automatizované úlohy**.

| Beží na uzle | Kde sa vykoná povolená naplánovaná úloha |
| --- | --- |
| `all` | Na každom bežiacom uzle. To je vhodné napríklad na zápis štatistík, ktoré si každý uzol zbiera do vlastnej pamäte. |
| `all-public` | Na každom verejnom uzle typu `public`. |
| `all-admin` | Na každom administračnom uzle typu `full`. Pri dvoch takýchto replikách spustia úlohu obe. |
| Konkrétne meno uzla | Iba na uzle s týmto menom. Ak v naplánovanom termíne taký uzol nebeží, plánovač termín vynechá. Náhradná replika môže dostať iné meno. |

Ak má úloha s cieľom `all-public` zapnuté aj **Spúšťanie po štarte**, spustí sa navyše pri štarte každej novej verejnej repliky.

Pre import, ktorý má bežať raz za termín, odporúčame **škálovať verejné uzly a ponechať jeden trvalo bežiaci administračný uzol**. Importu nastavte `all-admin`. V App Service môže mať administrácia vlastný plán s jednou inštanciou a zapnutým **Always On**. V Container Apps jej nastavte `minReplicas=1` aj `maxReplicas=1`. Limit platí pre každú revíziu zvlášť. Pri nasadení novej verzie zohľadnite čas, keď beží stará aj nová revízia. [Škálovanie plánu App Service](https://learn.microsoft.com/en-us/azure/app-service/overview-hosting-plans), [škálovanie Container Apps](https://learn.microsoft.com/en-us/azure/container-apps/scale-app) a [výmena revízií](https://learn.microsoft.com/en-us/azure/container-apps/revisions)

Ak Azure ukončí repliku počas importu, plánovač rozpracovaný beh automaticky neprenesie na iný uzol. Pri úlohe, ktorá musí zvládnuť výpadok aj súbeh replík, má jej implementácia evidovať spracované položky v spoločnej databáze a pri opakovaní zabrániť dvojitému zápisu. Služby mimo plánovača majú vlastné nastavenia. Napríklad pre odosielanie hromadných e-mailov sa uzly vyberajú pomocou `senderRunOnNode`. [Automatizované úlohy](../admin/settings/cronjob/README.md) a [nastavenia klastra](config/README.md#cluster)

## Overenie pilotu a prechod do prevádzky

| Čo overiť | Ako spoznáte výsledok |
| --- | --- |
| Pripravenosť | Z adresy sondy vráti `GET /components/server_monitoring/monitor.jsp` bez parametrov HTTP `200` s textom `OK`. Pri `403` skontrolujte `serverMonitoringEnableIPs` a zdrojovú adresu, ktorú vidí WebJET. Pri `500` prečítajte dôvod v odpovedi alebo v logu. [Kontroly WebJET CMS](../sysadmin/monitoring/README.md#vzdialené-monitorovanie-behu-servera) |
| Publikovanie a trvalé súbory | V administrácii nahrajte obrázok a prílohu, vložte ich na stránku a publikujte ju. Po výmene inštancie alebo nasadení novej revízie otvorte stránku, náhľad aj prílohu z verejnej adresy. Ak po výmene inštancie chýbajú súbory, porovnajte cestu pripojeného zväzku s hodnotou `cloudStaticFilesDir`. |
| Databáza | Prihláste sa, uložte zmenu stránky a vyhľadajte záznam s diakritikou. Pri chybe spojenia skontrolujte DNS, TLS a načítanie tajomstva. Ak pripojenie funguje, ale chýbajú tabuľky alebo funkcia `unaccent`, skontrolujte inicializáciu schémy a hodnotu `currentSchema`. |
| Viac replík a relácie | Pred zvýšením počtu replík nastavte režim klastra, pri dynamických uzloch napríklad `webjet_clusterNames=auto`. Overte rozlíšenie uzlov v monitorovaní, zobrazenie publikovanej zmeny na druhom uzle a správanie po odpojení uzla s prihláseným redaktorom. Pre lokálne relácie nastavte smerovanie na rovnaký uzol. V Container Apps vyžaduje *session affinity* HTTP ingress a režim jednej revízie. Pre zachovanie relácie po výmene uzla môžete použiť spoločné úložisko relácií v Redise. [Konfigurácia klastra](config/README.md#cluster), [relácie WebJET CMS](architecture.md#zdieľanie-používateľských-relácií-medzi-uzlami) a [session affinity v Container Apps](https://learn.microsoft.com/en-us/azure/container-apps/sticky-sessions) |
| Naplánované úlohy | Pri jednom uzle `full` naplánujte diagnostickú úlohu `sk.iway.iwcm.system.cron.Echo` pre `all-admin`. Pridajte a potom odoberte verejnú repliku. Pre každý termín overte v logoch jeden výpis úlohy na administračnom uzle. Skúšku zopakujte s `all-public` a overte jeden výpis na každej verejnej replike, ktorá v danom termíne bežala. |

**Aktualizácia a obnova.** Pred nasadením nového WAR alebo obrazu vyskúšajte migrácie na kópii databázy. Pri postupnej výmene uzlov môžu pôvodná a nová verzia dočasne pracovať s rovnakou schémou. Návrat na predchádzajúci obraz preto závisí aj od kompatibility schémy. Zálohujte PostgreSQL aj Azure Files a v oddelenom prostredí vyskúšajte ich obnovu k zodpovedajúcemu času. Na obnovenej stránke skontrolujte aj prílohy. [Postupná aktualizácia WebJET CMS](../sysadmin/update/README.md#postupná-aktualizácia-uzlov-v-klastri), [obnova PostgreSQL](https://learn.microsoft.com/en-us/azure/postgresql/backup-restore/concepts-backup-restore) a [zálohovanie Azure Files](https://learn.microsoft.com/en-us/azure/backup/azure-file-share-backup-overview)
