# Spuštění WebJET CMS v Azure

Pro nový projekt v Azure tenantu zákazníka doporučujeme začít pilotem na **Azure App Service na Linuxu**, s databází **Azure Database for PostgreSQL Flexible Server** a úložištěm **Azure Files** pro nahrané soubory. Pokud projekt potřebuje vlastní obraz Tomcatu, doporučujeme jako druhou možnost **Azure Container Apps**. U obou variant spravuje virtuální servery Microsoft.

Jedná se o doporučení pro návrh nasazení. Postup předpokládá znalost správy Azure, zejména virtuálních sítí, identit a oprávnění. Výběr služeb a jejich nastavení přizpůsobte verzi WebJET CMS, dostupnosti služeb v regionu a pravidlům zákaznického tenantu. Před produkčním nasazením ověřte na projektovém WAR celý postup od publikování stránky až po její zobrazení po výměně instance.

| Kdy zvolit službu | Co nasadíte | Co spravuje projektový tým |
| --- | --- | --- |
| **App Service** – projektu vyhovuje Tomcat spravovaný Microsoftem. Pro Linux Microsoft uvádí také Tomcat 11.0 s OpenJDK 17. | WAR pro externí Tomcat | Aplikaci, nastavení JVM, připojení a kapacitu plánu. |
| **Container Apps** – s aplikací chcete distribuovat i vlastní `server.xml`, knihovny Tomcatu nebo nástroje jako ImageMagick. | Linuxový obraz s Tomcatem, rozbaleným WAR a potřebnými knihovnami | Kromě aplikace také obsah obrazu včetně aktualizací Javy, Tomcatu a systémových balíků. |

Verzi Javy a Tomcatu porovnejte s požadavky konkrétního vydání. Při výběru kapacity zohledněte také paměť mimo Java heapu. WebJET pro server uvádí minimálně 8 GB RAM a pro aplikace s vyšší zátěží alespoň 12 GB. Kapacitu pro produkci ověřte při publikování, zpracování obrázků a očekávané návštěvnosti. [Požadavky WebJET CMS](setup/README.md#základní-požadavky-na-server), [prostředí App Service](https://learn.microsoft.com/en-us/azure/app-service/language-support-policy) a [serverless platforma Container Apps](https://learn.microsoft.com/en-us/azure/container-apps/overview)

## Příprava projektu a sítě

1. **Sestavte distribuci zákaznického projektu.** Například v projektu založeném na `basecms` vytvoří `./gradlew buildAllArtifacts` archiv `build/libs/basecms-plain.war` pro externí Tomcat a `basecms-public.war` pro veřejný uzel bez administrace. Názvy souborů závisí na názvu projektu. Pro pilot s jedním uzlem použijte plný archiv a omezte přístup na pilotní web. [Sestavení distribuce](versions.md#spuštění-a-vytvoření-distribuce)
2. **Připravte síť v předplatném zákazníka.** Aplikace potřebuje ze svého prostředí přeložit DNS jména databáze a úložiště a připojit se k nim. U privátní databáze propojte privátní DNS zónu s virtuální sítí aplikace. Pro PostgreSQL povolte spojení na TCP port 5432, pro Azure Files přes SMB na TCP port 445 nebo přes NFS na TCP port 2049. Zohledněte také používaný SMTP server a projektové integrace. [Privátní síť pro PostgreSQL](https://learn.microsoft.com/en-us/azure/postgresql/network/concepts-networking-private)
3. **Určte, odkud budou přistupovat redaktoři.** Pokud má být administrace pouze ve firemní síti, nasaďte plný WAR na samostatnou interní aplikaci a veřejný WAR na aplikaci pro návštěvníky. [Oddělení webu a administrace](architecture.md#cluster-oddělení-veřejného-webu-a-administrace)

   - V **App Service** slouží *VNet integration* pro odchozí spojení. Pro interní vstup můžete použít *private endpoint* s privátním DNS a vypnout veřejný přístup k administrační aplikaci. [VNet integration](https://learn.microsoft.com/en-us/azure/app-service/overview-vnet-integration) a [private endpoint v App Service](https://learn.microsoft.com/en-us/azure/app-service/overview-private-endpoint)
   - V **Container Apps** je aplikace s *internal ingress* dostupná pouze ze stejného prostředí Container Apps. Pokud se mají redaktoři připojovat přes VPN z firemní sítě, můžete vytvořit interní prostředí s privátní vstupní IP adresou a aplikaci v něm nastavit *external ingress*. Z firemní sítě musí na tuto privátní adresu fungovat směřování i DNS. [Dostupnost prostředí a aplikace v Container Apps](https://learn.microsoft.com/en-us/azure/container-apps/ingress-overview)

## Databáze a první inicializace

Pro nový projekt doporučujeme **Azure Database for PostgreSQL Flexible Server** s PostgreSQL 16 nebo novějším. WebJET CMS dodává ovladač JDBC i skript pro vytvoření schématu a počátečních údajů pro PostgreSQL.

1. Vytvořte databázi a účet pro WebJET. Před inicializací přidejte `unaccent` mezi povolená rozšíření v parametru serveru `azure.extensions`. Instalační skript vytváří rozšíření ve schématu `webjet_cms` pro vyhledávání bez diakritiky. Dohodněte se správcem databáze, kdo vytvoří rozšíření a který účet bude moci vytvářet a měnit objekty schématu při aktualizacích. [Povolení rozšíření v Azure](https://learn.microsoft.com/en-us/azure/postgresql/extensions/how-to-allow-extensions)
2. Pro novou databázi proveďte prvotní naplnění podle návodu pro vaši verzi WebJET CMS. Můžete jej spustit z lokálního Tomcatu na pracovišti, které má privátní spojení s databází. V průvodci otevřeném na `localhost` zadejte připojení k připravené databázi včetně schématu a parametrů TLS. Po inicializaci změňte počáteční heslo správce a ukončete místní instanci. Pro běžný provoz v Azure použijte projekt s vypnutým režimem instalace. Při přesunu stávající instalace obnovte její databázi i odpovídající nahrané soubory. [Zřízení nové instalace](setup/README.md) a [migrace mezi prostředími](migrate-dev-prod.md)
3. Pro připojení použijte DNS jméno serveru z portálu Azure a ověření certifikátu i jména serveru. V příkladu níže pgJDBC čte důvěryhodné kořenové certifikáty ze souboru PEM. Připravte jej podle pokynů Azure a zpřístupněte ke čtení procesu Tomcatu na uvedené cestě, případně cestu v JDBC URL změňte. [TLS pro Azure PostgreSQL](https://learn.microsoft.com/en-us/azure/postgresql/security/security-tls-how-to-connect) a [TLS v pgJDBC](https://jdbc.postgresql.org/documentation/ssl/)

**Azure SQL Database** zvažte u stávajícího projektu na Microsoft SQL Serveru nebo pokud jej vyžaduje zákazník. Standardní profil WebJET CMS pro SQL Server používá jTDS. Při výběru Azure SQL Database ověřte na konkrétním projektu ovladač JDBC, přihlášení požadované zákazníkem, TLS, vytvoření schématu a provedení aktualizačních SQL skriptů. Zahrňte také přímé SQL dotazy zákaznických aplikací. [Databázové profily WebJET CMS](setup/README.md#vytvoření-db-schémy) a [rozdíly mezi SQL Serverem a Azure SQL Database](https://learn.microsoft.com/en-us/azure/azure-sql/database/transact-sql-tsql-differences-sql-server

## Připojení WebJET CMS k databázi a souborům

WebJET načte parametry databáze z prostředí, pokud v souboru `poolman.xml` najde datový zdroj `iwcm`. Pro spravovaný Tomcat jej můžete přibalit jako `WEB-INF/classes/poolman.xml`. U projektového obrazu jej můžete uložit mimo WAR a určit jeho cestu vlastností JVM `-DwebjetPoolmanPath`. Pokud hodnoty připojení dodává Azure, stačí tato definice. [Externí databázové spojení](external-configuration.md#externí-databázové-spojení)

```xml
<poolman>
    <datasource>
        <dbname>iwcm</dbname>
    </datasource>
</poolman>
```

| Proměnná prostředí | Příklad nebo způsob nastavení |
| --- | --- |
| `webjetDbDriver` | `org.postgresql.Driver` |
| `webjetDbUrl` | `jdbc:postgresql://<server> .postgres.database.azure.com:5432/<databaza> ?currentSchema=webjet_cms&sslmode=verify-full&sslrootcert=/etc/webjet/azure-postgresql.pem` |
| `webjetDbUserName` | Jméno vytvořeného databázového účtu. |
| `webjetDbPassword` | Heslo dodané aplikaci přes odkaz na tajemství. |
| `webjet_cloudStaticFilesDir` | `/mounts/webjet/` včetně koncového lomítka. Cesta musí odpovídat připojení Azure Files. |

V App Service definujte tyto proměnné v nastavení aplikace. Pro heslo použijte odkaz na **Azure Key Vault** a přidělte spravované identitě aplikace oprávnění ke čtení tajemství. V Container Apps vytvořte tajemství na úrovni aplikace, případně s odkazem na Key Vault. V definici kontejneru jej přiřaďte k proměnné `webjetDbPassword` jako `secretRef`. [Key Vault v App Service](https://learn.microsoft.com/en-us/azure/app-service/app-service-key-vault-references) a [tajemství v Container Apps](https://learn.microsoft.com/en-us/azure/container-apps/manage-secrets)

**Pro nahrané soubory vytvořte sdílenou složku v Azure Files.** Pro Container Apps vyberte klasický *file share* v účtu úložiště. Připojte stejnou složku na `/mounts/webjet` do všech uzlů jedné instalace. Uzly, které ukládají přílohy nebo generují náhledy, potřebují právo zápisu. WebJET tak může obsluhovat `/files` a `/images` pod stejnými URL i po výměně instance. U více domén zkontrolujte také členění složek a nastavení `enableStaticFilesExternalDir`. [Uspořádání souborů mezi uzly](architecture.md#sdílení-statických-souborů-mezi-uzly) a [nastavení domén](../frontend/setup/README.md#zpráva-více-domén)

Při požadavku na přímé ukládání objektů do **Azure Blob Storage** je třeba doplnit integraci pro jeho API. Zdokumentované objektové úložiště WebJET CMS používá rozhraní S3. Pro redakční nahrávání doporučujeme Azure Files, kde aplikace zapisuje do připojeného souborového systému. [Objektové úložiště ve WebJET CMS](architecture.md#s3-objektové-úložiště)

## Varianta A – Azure App Service

1. V portálu vytvořte **Web App**, zvolte publikování kódu (*Code*), Linux a prostředí **Tomcat 11.0 / Java 17** pro aktuální verzi WebJET CMS. Pro uzel s plánovačem zvolte plán s **Always On** a funkci zapněte, aby naplánované úlohy běžely i bez návštěvnosti. [Podporovaná prostředí](https://learn.microsoft.com/en-us/azure/app-service/language-support-policy) a [nastavení Always On](https://learn.microsoft.com/en-us/azure/app-service/configure-common)
2. Připojte aplikaci k síti databáze a nastavte výše uvedené proměnné. V **Configuration→ Path mappings→ New Azure Storage Mount** připojte Azure Files na `/mounts/webjet`. U SMB ověřte, zda pravidla tenantu umožňují připojení pomocí klíče účtu úložiště. App Service umožňuje uložit klíč v Key Vault. Při požadavku na NFS zkontrolujte požadavky služby na typ účtu a privátní síť. [Připojení úložiště k App Service na Linuxu](https://learn.microsoft.com/en-us/azure/app-service/configure-connect-to-azure-storage?pivots=container-linux)
3. Ponechte zapnuté rozbalení WAR (`AZURE_UNPACK_WARS=true`), aby WebJET získal cestu k souborům aplikace. Porovnejte s projektovým Tomcatem nastavení JSP a konektoru, zejména `maxPartCount` při ukládání formulářů. Pokud projekt vyžaduje vlastní knihovny nebo úpravy serveru, které ve spravovaném prostředí neumíte zachovat při aktualizaci, použijte variantu s vlastním obrazem. [Nastavení Tomcatu v App Service](https://learn.microsoft.com/en-us/azure/app-service/configure-language-java-deploy-run?pivots=platform-linux) a [požadavky projektu na Tomcat](versions.md)
4. Nasaďte hotový WAR z počítače nebo CI s Azure CLI a přístupem k nasazovacímu rozhraní aplikace. V příkladu nahraďte názvy skupiny zdrojů a aplikace a cestu k lokálnímu archivu. Při privátním přístupu ověřte také DNS a připojení nasazovacího nástroje k adrese SCM aplikace. [Nasazení archivu WAR](https://learn.microsoft.com/en-us/azure/app-service/deploy-zip)

   ```sh
   az webapp deploy --resource-group "<skupina-zdrojov>" \
     --name "<nazov-aplikacie>" --type war --src-path build/libs/basecms-plain.war
   ```

5. V **Monitoring → Health check** nastavte cestu `/components/server_monitoring/monitor.jsp`. V **Monitoring → Log stream** sledujte start Tomcatu, připojení k databázi a výsledek migrací. Na pilotní doméně otevřete `/admin/` a proveďte kontroly uvedené níže. [Health check](https://learn.microsoft.com/en-us/azure/app-service/monitor-instances-health-check) a [provozní logy App Service](https://learn.microsoft.com/en-us/azure/app-service/troubleshoot-diagnostic-logs)

## Varianta B – Azure Container Apps

1. Připravte **Azure Container Registry** (ACR) a **Container Apps environment** v síti s přístupem k databázi a úložišti. V ukázce se obraz sestavuje z kořenové složky projektu, kde jsou `docker/Dockerfile` a hotový WAR. Použijte aktuální přihlašovací název serveru ACR a značku identifikující konkrétní vydání. Při sestavování například na Apple Silicon zadejte cílovou platformu `linux/amd64`. [Kontejnerový příklad WebJET CMS](containers.md), [podporované obrazy](https://learn.microsoft.com/en-us/azure/container-apps/containers) a [publikování obrazu do ACR](https://learn.microsoft.com/en-us/azure/container-registry/container-registry-get-started-docker-cli)

   ```sh
   az acr login --name "<nazov-registra>"
   docker buildx build --platform linux/amd64 --file docker/Dockerfile \
     --build-arg WAR_FILE=build/libs/basecms-plain.war \
     --tag "<prihlasovaci-server-acr>/webjet/cms:<verzia>" --push .
   ```

2. V prostředí vytvořte **Container App** s tímto obrazem. Spravované identitě povolte čtení obrazu z příslušného repozitáře v ACR a vyberte ji pro přístup k registru. V nastavení kontejneru zadejte databázové proměnné a cestu k souborům. Při použití dodaného Dockerfile přidejte do `JAVA_OPTS` hodnotu `-DwebjetPoolmanPath=/usr/local/tomcat/conf/poolman.xml`. Obraz již tento soubor obsahuje. Ostatní potřebné volby JVM stáhněte z konfigurace projektu. Při vytváření revize nastavte také potřebné hodnoty z lokálního `docker-compose.yml`, například časové pásmo a volby pro JSP. [Načtení obrazu z ACR přes spravovanou identitu](https://learn.microsoft.com/en-us/azure/container-apps/managed-identity-image-pull)
3. Pro Azure Files přidejte sdílenou složku do **Volume mounts** na úrovni *Container Apps environment*. V revizi aplikace vytvořte svazek z tohoto úložiště a připojte jej ke kontejneru na `/mounts/webjet`. Přístupový režim i oprávnění musí dovolit zápis uživateli, pod kterým běží Tomcat. [Připojení Azure Files ke kontejneru](https://learn.microsoft.com/en-us/azure/container-apps/storage-mounts)
4. Zapněte **HTTP ingress** pro zamýšlený okruh klientů. Pro dodaný obraz nastavte **Target port** na `8080`. Azure může ukončit HTTPS na vstupu a poslat požadavek na HTTP konektor Tomcatu. Ověřte, že odkazy a přesměrování WebJETu používají veřejnou doménu a schéma HTTPS. [Nastavení ingressu](https://learn.microsoft.com/en-us/azure/container-apps/ingress-how-to) a [WebJET za load balancerem](../sysadmin/pentests/README.md#nastavení-load-balanceru)
5. Pilot začněte s jednou replikou (`minReplicas=1`, `maxReplicas=1`). I po zapnutí škálování ponechte pro aplikaci s plánovačem nejméně jednu repliku. Na portu `8080` nastavte TCP sondu pro start a běh Tomcatu a HTTP sondu *readiness* na `/components/server_monitoring/monitor.jsp`. Čas pro start nastavte podle prvního spuštění včetně databázových migrací. [Škálování Container Apps](https://learn.microsoft.com/en-us/azure/container-apps/scale-app) a [nastavení sond](https://learn.microsoft.com/en-us/azure/container-apps/health-probes)

6. Po spuštění zkontrolujte logy nové revize. Při chybě ještě před startem Tomcatu otevřete systémový log a ověřte stažení obrazu a připojení svazku. Po startu sledujte výstup aplikace ve vybrané replice. [Logy Container Apps](https://learn.microsoft.com/en-us/azure/container-apps/log-streaming)

   ```sh
   az containerapp logs show --resource-group "<skupina-zdrojov>" \
     --name "<nazov-aplikacie>" --type system --tail 50
   ```

## Centrální logování a metriky v Azure Application Insights

Na každém uzlu WebJET CMS můžete zapnout **Application Insights Java agent 3.x**. Agent v JVM Tomcatu zachycuje zprávy ze SLF4J/Logbacku, příchozí HTTP požadavky, volání přes JDBC a standardní metriky JVM. Odesílá je přímo do Application Insights. Pro tuto sklizeň není třeba měnit WAR, přidávat Azure appender do `logback.xml` ani zpřístupnit administrační REST API. [Automatický sběr telemetrie pro Javu](https://learn.microsoft.com/en-us/azure/azure-monitor/app/opentelemetry-collect-detect?tabs=java)

- **App Service se spravovaným Tomcatem na Linuxu.** V části **Application Insights** zapněte monitorování, vyberte existující centrální prostředek zákazníka a potvrďte změnu s restartem. App Service připojí agenta k JVM. Při nastavení přes proměnné použijte `ApplicationInsightsAgent_EXTENSION_VERSION=~3` a do `APPLICATIONINSIGHTS_CONNECTION_STRING` vložte celý připojovací řetězec cílového prostředku. [Monitorování Javy v App Service](https://learn.microsoft.com/en-us/azure/app-service/monitor-app-service?tabs=java)
- **Container Apps s vlastním Tomcatem.** Do obrazu přidejte JAR zvoleného vydání agenta, například pod názvem `/opt/azure/applicationinsights-agent.jar`. Ke stávajícím volbám Tomcatu v `CATALINA_OPTS` přidejte `-javaagent:/opt/azure/applicationinsights-agent.jar`. Nastavte stejnou proměnnou `APPLICATIONINSIGHTS_CONNECTION_STRING` a nasaďte novou revizi. [Připojení Java agenta k JVM](https://learn.microsoft.com/en-us/azure/azure-monitor/app/opentelemetry-enable?tabs=java)

Z každé repliky povolte odchozí HTTPS spojení na adresu příjmu telemetrie (`IngestionEndpoint`). Pokud zákazník vyžaduje ověření přes Microsoft Entra ID, přidělte spravované identitě aplikace roli **Monitoring Metrics Publisher** na cílovém prostředku a zapněte její použití v agentovi. [Ověření agenta přes Microsoft Entra ID](https://learn.microsoft.com/en-us/azure/azure-monitor/app/azure-ad-authentication)

### Aplikační, provozní a auditní logy

Agent sbírá zprávy, které projdou úrovní logování ve WebJET CMS i v agentovi. Výchozí úroveň agenta je `INFO`. Pokud požadujete i zprávy `DEBUG`, povolte je pro příslušné balíky ve WebJET CMS a nastavte `APPLICATIONINSIGHTS_INSTRUMENTATION_LOGGING_LEVEL=DEBUG`. V **Application Insights → Logs** naleznete zprávy v `traces` a zprávy s objektem výjimky v `exceptions`. [Úrovně logování WebJET CMS](config/README.md#logování) a [konfigurace Java agenta](https://learn.microsoft.com/en-us/azure/azure-monitor/app/java-standalone-config)

Při požadavku na všechny záznamy vypněte vzorkování, například nastavením `{"sampling":{"percentage":100}}` v proměnné `APPLICATIONINSIGHTS_CONFIGURATION_CONTENT`. Ověřte také vzorkování při příjmu, filtry a denní limit dat v Azure. Po dosažení limitu může Azure přerušit příjem logů. Lokální logy používejte jako doplněk při diagnostice. [Vzorkování v agentovi](https://learn.microsoft.com/en-us/azure/azure-monitor/app/java-standalone-config) a [denní limit příjmu](https://learn.microsoft.com/en-us/azure/azure-monitor/logs/daily-cap)

| Zdroj mimo aplikační logger | Jak zajistit centrální sběr |
| --- | --- |
| Logy hostitelské služby | V **Diagnostic settings** App Service vyberte požadované kategorie včetně HTTP a platformových logů. V Container Apps nastavte sběr systémových a konzolových logů na úrovni prostředí. Tyto logy se ukládají do samostatných tabulek v centrálním **Log Analytics workspace** zákazníka. Pro společné vyhledávání propojte Application Insights s tímto pracovním prostorem. [Kategorie App Service](https://learn.microsoft.com/en-us/azure/azure-monitor/reference/supported-logs/microsoft-web-sites-logs), [sběr v Container Apps](https://learn.microsoft.com/en-us/azure/container-apps/log- Insights](https://learn.microsoft.com/en-us/azure/azure-monitor/app/create-workspace-resource) |
| Souborové logy Tomcatu | Dodaný kontejnerový příklad zapisuje přístupový log přes `AccessLogValve` do složky `logs`. Pokud je požadován původní přístupový záznam, připojte k souborům sběrač nebo přesměrujte výstup do centrálně sbírané konzoly. Ověřte příjem i po rotaci souboru nebo výměně repliky. |
| Audit WebJET CMS | Audit se ukládá do databáze. Pokud patří do požadovaného rozsahu, nastavte sběr auditního souboru z `auditFileLocation`. Druhou možností je v proměnné `adminlogCustomLogger` zaregistrovat projektovou implementaci `AdminlogCustomLogger`, která dohodnutá auditní pole zapíše přes Logback a agent je odešle. Při požadavku na doručení i po výpadku použijte trvalé uložení neodeslaných záznamů a opakování přenosu. [Odesílání auditu do externí platformy](architecture.md#odesílání-auditu-do-externí-platformy) |

### Technické a obchodní metriky

Bez úpravy aplikace můžete sledovat například trvání a chybovost HTTP požadavků, využití CPU procesu a obsazení paměti JVM. Další hodnoty, které aplikace nebo knihovna již vystavuje přes JMX, může agent sbírat po nastavení `jmxMetrics` v `applicationinsights.json`. [Metriky JVM a konfigurace JMX](https://learn.microsoft.com/en-us/azure/azure-monitor/app/java-standalone-config#configure-jmx-metrics)

Obchodní ukazatele vyberte podle procesů, jejichž výpadek potřebujete rozpoznat. Způsob sklizně závisí na tom, kde údaj vzniká.

- **Událost již má vlastní logovou zprávu.** Elektronický obchod například po uložení objednávky zapíše zprávu `Objednavka ulozena, id=` na úrovni `INFO`. Po nastavení úplné sběru můžete v Application Insights sledovat počet takových zpráv za interval pomocí dotazu nad `traces`.
- **Údaj poskytuje REST API.** Například `GET /admin/rest/eshop/stats` vrátí statistiky objednávek. Pro přenos do Azure potřebujete externí sběrač, který se přihlásí do API, přečte hodnotu za zvolené období a odešle ji jako vlastní metriku. [Metriky dostupné přes REST ve WebJET CMS](../sysadmin/monitoring/README.md#provozní-metriky-pro-centrální-dohled)
- **Proces potřebuje vlastní počítadlo.** Chcete-li například sledovat počet úspěšně přijatých žádostí, v projektové aplikaci zvyšte počítadlo přes **OpenTelemetry API** po úspěšném uložení žádosti. Agent odešle vlastní metriku do Application Insights. [Vlastní metriky v Application Insights](https://learn.microsoft.com/en-us/azure/azure-monitor/app/opentelemetry-add-modify?tabs=java)

**Ověření v pilotu.** Otevřete testovací stránku a vyhledejte její URL v `requests`. Spusťte úlohu `sk.iway.iwcm.system.cron.Echo` s jedinečným testovacím textem a vyhledejte jej v `traces`. V **Metrics** ověřte hodnotu `Heap Memory Used (MB)`. Pro každý požadovaný zdroj mimo JVM vyhledejte známý záznam v cílovém pracovním prostoru. U obchodního počítadla proveďte jednu úspěšnou a jednu zamítnutou operaci a ověřte přírůstek o jednu. [Automatizované úlohy](../admin/settings/cronjob/README.md)

## Automatické škálování a úkoly na pozadí

WebJET CMS v režimu `clusterNames=auto` umožňuje přidávat a odebírat uzly během provozu bez úprav seznamu členů clusteru. Počet replik podle zátěže řídí Azure. Na každé replice nastavte `webjet_clusterNames=auto` a připojení ke společné databázi. Nový uzel si při startu odvodí jméno zpravidla z `HOSTNAME` a přes tabulku `cluster_refresher` přijímá oznámení například o změně publikovaného obsahu. [Režim auto](config/README.md#režim-auto)

Každý uzel má vlastní plánovač. Ze společné tabulky `crontab` si načte úkoly, které mu patří podle pole **Běží na uzlu** v části **Nastavení → Automatizované úlohy**.

| Běží na uzlu | Kde se provede povolený naplánovaný úkol |
| --- | --- |
| `all` | Na každém běžícím uzlu. To je vhodné například pro zápis statistik, které si každý uzel sbírá do vlastní paměti. |
| `all-public` | Na každém veřejném uzlu typu `public`. |
| `all-admin` | Na každém administračním uzlu typu `full`. Při dvou takových replikách spustí úlohu obě. |
| Konkrétní jméno uzlu | Pouze na uzlu s tímto jménem. Pokud v naplánovaném termínu takový uzel neběží, plánovač termín vynechá. Náhradní replika může obdržet jiné jméno. |

Pokud má úloha s cílem `all-public` zapnuto i **Spouštění po startu**, spustí se navíc při startu každé nové veřejné repliky.

Pro import, který má běžet jednou za termín, doporučujeme **škálovat veřejné uzly a ponechat jeden trvale běžící administrační uzel**. Importu nastavte `all-admin`. V App Service může mít administrace vlastní plán s jednou instancí a zapnutým **Always On**. V Container Apps jí nastavte `minReplicas=1` i `maxReplicas=1`. Limit platí pro každou revizi zvlášť. Při nasazení nové verze zohledněte čas, kdy běží stará i nová revize. [Skálování plánu App Service](https://learn.microsoft.com/en-us/azure/app-service/overview-hosting-plans), [škálování Container Apps](https://learn.microsoft.com/en-us/azure/container-apps/scale-app) a [výměna revizí](https://learn.microsoft.com/en-us/azure/container-apps/revisions)

Pokud Azure ukončí repliku během importu, plánovač rozpracovaný běh automaticky nepřenese na jiný uzel. Při úloze, která musí zvládnout výpadek i souběh replik, má její implementace evidovat zpracované položky ve společné databázi a při opakování zabránit dvojímu zápisu. Služby mimo plánovače mají vlastní nastavení. Například pro odesílání hromadných e-mailů se uzly vybírají pomocí `senderRunOnNode`. [Automatizované úlohy](../admin/settings/cronjob/README.md) a [nastavení clusteru](config/README.md#cluster)

## Ověření pilotu a přechod do provozu

| Co ověřit | Jak poznáte výsledek |
| --- | --- |
| Připravenost | Z adresy sondy vrátí `GET /components/server_monitoring/monitor.jsp` bez parametrů HTTP `200` s textem `OK`. Při `403` zkontrolujte `serverMonitoringEnableIPs` a zdrojovou adresu, kterou vidí WebJET. Při `500` přečtěte důvod v odpovědi nebo v logu. [Kontroly WebJET CMS](../sysadmin/monitoring/README.md#vzdálené-monitorování-běhu-serveru) |
| Publikování a trvalé soubory | V administraci nahrajte obrázek a přílohu, vložte je na stránku a publikujte ji. Po výměně instance nebo nasazení nové revize otevřete stránku, náhled i přílohu z veřejné adresy. Pokud po výměně instance chybí soubory, porovnejte cestu připojeného svazku s hodnotou `cloudStaticFilesDir`. |
| Databáze | Přihlaste se, uložte změnu stránky a vyhledejte záznam s diakritikou. Při chybě spojení zkontrolujte DNS, TLS a načtení tajemství. Pokud připojení funguje, ale chybí tabulky nebo funkce `unaccent`, zkontrolujte inicializaci schématu a hodnotu `currentSchema`. |
| Více replik a pořadů | Před zvýšením počtu replik nastavte režim clusteru, u dynamických uzlů například `webjet_clusterNames=auto`. Ověřte rozlišení uzlů v monitorování, zobrazení publikované změny na druhém uzlu a chování po odpojení uzlu s přihlášeným redaktorem. Pro lokální relace nastavte směrování na stejný uzel. V Container Apps vyžaduje *session affinity* HTTP ingress a režim jedné revize. Pro zachování pořadu po výměně uzlu můžete použít společné úložiště pořadů v Redisu. [Konfigurace clusteru](config/README.md#cluster), [relace WebJET CMS](architecture.md#sdílení-uživatelských-relací-mezi-uzly) a [session affinity v Container Apps](https://learn.microsoft.com/en-us/azure/conta |
| Naplánované úkoly | U jednoho uzlu `full` naplánujte diagnostickou úlohu `sk.iway.iwcm.system.cron.Echo` pro `all-admin`. Přidejte a poté odeberte veřejnou repliku. Pro každý termín ověřte v logech jeden výpis úkolu na administračním uzlu. Zkoušku zopakujte s `all-public` a ověřte jeden výpis na každé veřejné replice, která v daném termínu běžela. |

**Aktualizace a obnova.** Před nasazením nového WAR nebo obrazu vyzkoušejte migrace na kopii databáze. Při postupné výměně uzlů mohou původní a nová verze dočasně pracovat se stejným schématem. Návrat na předchozí obraz proto závisí i na kompatibilitě schématu. Zálohujte PostgreSQL i Azure Files a v odděleném prostředí vyzkoušejte jejich obnovu k odpovídajícímu času. Na obnovené stránce zkontrolujte také přílohy. [Postupná aktualizace WebJET CMS](../sysadmin/update/README.md#postupná-aktualizace-uzlů-v-klastru), [obnova PostgreSQL](https://learn.microsoft.com/en-us/azure/postgresql/backup-restore/concepts-backup-restore) a Files](https://learn.microsoft.com/en-us/azure/backup/azure-file-share-backup-overview)
