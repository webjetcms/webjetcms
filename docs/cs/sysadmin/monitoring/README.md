# Monitorování serveru

## Vnitřní monitorování

V administraci otevřete **Přehled → Monitorování serveru → Aktuální hodnoty**. Využití procesoru, paměti a databázových spojení můžete sledovat i při vypnutém zaznamenávání historie a měření výkonu.

![](actual.png)

V horní části se zobrazuje volné místo na disku a průběžně aktualizované grafy využití paměti a zatížení procesoru. Interval aktualizace dat lze změnit pomocí výběrového pole v nástrojové liště.

### Všeobecné informace

Sekce obsahuje základní provozní informace o WebJET CMS a aplikačním serveru. Zobrazuje verzi WebJET CMS, platnost licence, aktuální čas, datum spuštění a dobu běhu serveru, síťové adresy, jazyk a zemi serveru, počet procesorů a název aktuálního uzlu clusteru.

### Informace o softwaru na serveru

Sekce sumarizuje verze a názvy softwarových komponent použitých na serveru. Obsahuje informace o Java Runtime a JVM, verzi a dodavatele Java, verze Spring Core, Spring Data a Spring Security, název aplikačního serveru a název a verzi operačního systému.

### Databázová spojení

Sekce zobrazuje aktuální stav zásobníku databázových spojení. Uvádí celkový počet spojení a počty aktivních, nečinných a čekajících spojení spolu s typem používaného databázového serveru.

### Paměť

Sekce poskytuje přehled o paměti přidělené JVM včetně celkové, volné, využité a maximální paměti. Zobrazuje také počet položek v cache paměti a počet otevřených uživatelských session; v režimu clusteru jsou session rozepsány i podle jednotlivých uzlů.

### Kódování znaků

V části **Aktuální hodnoty** se zobrazuje sekce **Kódování znaků** s nastavením HTTP odpovědí, JVM a locale prostředí běžícího procesu aplikačního serveru. Zobrazené hodnoty pocházejí přímo z procesu, ve kterém běží WebJET CMS, proto se mohou lišit od hodnot v interaktivním terminálu uživatele.

Pro korektní zpracování diakritiky v obsahu a názvech souborů se doporučují následující hodnoty:

| Hodnota | Význam | Doporučená hodnota |
| --- | --- | --- |
| `HTTP Response Encoding` | Kódování HTTP odpovědí nastaveno ve WebJET CMS. | `utf-8` |
| `file.encoding` | Výchozí kódování JVM pro operace, které nemají kódování určené explicitně. | `UTF-8` |
| `native.encoding` | Nativní kódování operačního systému zjištěno při spuštění JVM. | `UTF-8` |
| `sun.jnu.encoding` | Kódování používané JVM při komunikaci s operačním systémem, například pro názvy souborů. | `UTF-8` |
| `LANG` | Výchozí locale procesu aplikačního serveru. | UTF-8 locale, například `C.UTF-8` nebo `cs_SK.UTF-8` |
| `LC_ALL` | Volitelné přepsání locale pro všechny kategorie. | Prázdná hodnota nebo UTF-8 locale |
| `LC_CTYPE` | Volitelné přepsání locale pro zpracování znaků. | Prázdná hodnota nebo UTF-8 locale |

Velikost písmen v označení kódování není podstatná, hodnoty `utf-8` a `UTF-8` jsou rovnocenné. Prázdné hodnoty `LC_ALL` a `LC_CTYPE` jsou korektní, pokud `LANG` obsahuje UTF-8 locale. Pokud je některá z těchto proměnných nastavena, nesmí přepisovat `LANG` locale hodnotou bez podpory UTF-8. Při diagnostice názvů souborů je důležitá zejména hodnota `sun.jnu.encoding`.

### Zaznamenané hodnoty

Chcete-li porovnat zátěž uzlů v čase, nastavte `serverMonitoringEnable=true` (výchozí `false`). Naplánovaná úloha standardně každých 30 sekund zapíše do tabulky `monitoring` název uzlu, čas měření, využití CPU, stav paměti JVM, počet aktivních a volných databázových spojení, počet relací a položek cache. Záznamy zůstávají v databázi i po restartu uzlu. Pro jednorázový přehled můžete údaje z tabulky [exportovat do Excelu](../../redactor/datatables/export-import.md#export-dat).

Období vybrané nad grafy nebo ve sloupci s datem záznamu platí pro grafy i tabulku. Pokud zadáte koncový čas `00:00`, výběr zahrnuje celý poslední den. Pomocí filtrů v záhlaví tabulky můžete výsledky dále zúžit podle ID záznamu, názvu uzlu nebo rozsahu naměřených hodnot.

Grafy vycházejí z nejvýše 999 999 nejnovějších měření ve vybraném období. Pokud období trvá alespoň šest dní, grafy zobrazují pro každý uzel nejvyšší hodnotu každého ukazatele v daném časovém intervalu. V tabulce i v exportu do Excelu zůstávají jednotlivá měření.

![](historical.png)

### Časy stránek, aplikací a SQL dotazů

Měření časů je ve výchozím nastavení vypnuto. V **Nastavení → Konfigurace** nastavte `serverMonitoringEnablePerformance=true`. V administraci pak můžete porovnat tyto údaje za vybraný uzel.

| Karta | Co můžete sledovat |
| --- | --- |
| **WEB stránky** | Počet zobrazení a čas zpracování na serveru podle URL. Vidíte průměrný, nejkratší, nejdelší i celkový čas. |
| **Aplikace** | Počet a časy provedení vložených aplikací a počet použití výsledku z cache. |
| **SQL dotazy** | U sledovaných JDBC dotazů vidíte text SQL, počet provedení, průměrný, nejkratší, nejdelší a celkový čas. Chcete-li zahrnout i dotazy přes JPA, zapněte navíc `serverMonitoringEnableJPA=true` (výchozí `false`) a restartujte aplikační server. |

Podrobné měření zvyšuje zátěž serveru, zejména spotřebu paměti při profilování JPA. Statistiky těchto tří karet se shromažďují v paměti každého uzlu. Po restartu nebo vynulování se počítají znovu. V clusteru si můžete v administraci vyžádat i údaje z jiného uzlu. [Volba uzlu a obnovení dat](nodes-logic.md)

## Provozní metriky pro centrální dohled

Externí nástroj může pravidelně číst metriky ve formátu JSON přes administrační REST API. Pro technické metriky použijte účet s oprávněním **Ovládací panel - Monitorování serveru** (`cmp_server_monitoring`). Sběrný nástroj se může přihlašovat API klíčem tohoto účtu. [Nastavení API klíče](../../custom-apps/spring/api-auth.md)

| Údaje | Požadavek | Rozsah |
| --- | --- | --- |
| Aktuální využití prostředků | `GET /admin/rest/monitoring/actual` | Okamžitý stav osloveného uzlu včetně CPU, paměti JVM, disku a databázových spojení. |
| Historie využití prostředků | `GET /admin/rest/monitoring/all` | Uložené vzorky jednotlivých uzlů. Nové vzorky přibývají při zapnutém `serverMonitoringEnable`. |
| Časy stránek, aplikací a SQL | `GET /admin/rest/monitoring-node/all?showType=documents` | Parametr `showType` určuje skupinu měření. Použijte `documents` pro stránky, `components` pro aplikace nebo `sql` pro dotazy. Bez parametru `selectedNode` získáte údaje osloveného uzlu. |

Obchodní ukazatele poskytují příslušné aplikace. Například v elektronickém obchodě může účet s právem `cmp_basket` přes `GET /admin/rest/eshop/stats` číst počet objednávek a tržby za zvolené období a doménu. [Statistiky elektronického obchodu](../../redactor/apps/eshop/stats/README.md)

Pro centrální dohled vyberte ukazatele podle toho, co je pro službu kritické, například využití paměti, čas provedení objednávkové stránky a počet přijatých objednávek. Interval sběru, uložení časových řad a prahy upozornění nastavte v dohledovém nástroji. Pro Prometheus nebo jinou platformu, která vyžaduje vlastní formát metrik, je třeba nakonfigurovat převod z JSON nebo doplnit exportér. Samotné zapnutí měření data do externí platformy neodesílá.

Pro Azure Application Insights můžete zapnout Java agenta na každém uzlu. Agent odesílá aplikační logy, údaje o HTTP požadavcích a metriky JVM přímo z Tomcatu. [Nastavení agenta a sběr obchodních metrik v Azure](../../install/azure.md#centrální-logování-a-metriky-v-azure-application-insights)

Ke kontrole připravenosti slouží `/components/server_monitoring/monitor.jsp`. Vrací stav uzlu a při chybě její důvod. Z povolené IP adresy lze na `/admin/mem.jsp` zobrazit také diagnostický HTML výpis paměti, relací a databázových spojení.

## Vzdálené monitorování běhu serveru

Kontroly nastavte pro každý aplikační uzel samostatně. Způsob kontroly vyberte podle toho, co má sonda ověřit.

| Účel kontroly | Doporučená sonda | Což znamená úspěch |
| --- | --- | --- |
| Základní dostupnost aplikačního serveru (*liveness*) | TCP spojení přímo na port Tomcatu | Port Tomcatu přijímá spojení. Sonda nevyžaduje přístup k databázi. |
| Připravenost WebJET CMS pro příjem požadavků (*readiness*) | `GET /components/server_monitoring/monitor.jsp` bez parametrů | Uplynul nastavený čas po startu a uzel prošel aplikačními kontrolami uvedenými níže. Tuto URL použijte na load balanceru. |
| Externí aplikační dohled, například [Nagios](http://www.nagios.org) nebo [Zabbix](https://www.zabbix.com) | `GET /components/server_monitoring/monitor.jsp?nagios=1` | Uzel prošel stejnými aplikačními kontrolami. Přítomnost parametru `nagios` přeskočí pouze čekání po startu. |

Při úspěchu vrací kontrolní bod v obou režimech HTTP `200` s textem `OK`. Při selhání vrátí HTTP `500` a důvod první neúspěšné kontroly. Například během údržby může Tomcat přijímat spojení a oba HTTP režimy přitom vrátí `500`. Výsledek kontroly připravenosti použijte pro [vyřazení uzlu ze směrování](../../install/architecture.md#připravenost-uzlu-a-směrování-při-výpadku). Automatický restart vážte na samostatnou kontrolu běhu procesu nebo dostupnosti portu.

**Povolené IP adresy** v `serverMonitoringEnableIPs` platí pro `monitor.jsp` a `/admin/mem.jsp`. Povolte zdrojovou IP adresu sondy, jak ji vidí WebJET. Při zamítnutí přístupu vrátí `monitor.jsp` HTTP `403`. Ladicí URL parametry mají samostatný seznam `serverDebugEnableIPs`. Stránka `/admin/meminfo.jsp` vyžaduje přihlášení administrátora s oprávněním **Monitorování serveru**. Rozsah povolených adres ověřte podle [pokynů pro bezpečnostní testy](../pentests/README.md#přístup-k-monitorování-serveru).

Kontrolní bod vyhodnocuje tyto podmínky v uvedeném pořadí.

- **Inicializace WebJET CMS.** Dokud WebJET CMS nedokončí inicializaci, v obou režimech vrací `NOT INITIALISED`.
- **Čas po startu.** Například při `monitoringPreheatTime=60` dostane load balancer během první minuty po startu HTTP `500` s textem `TOO SHORT AFTER START`, pokud již WebJET CMS dokončil inicializaci. Dohled s `?nagios=1` může ve stejnou dobu dostat HTTP `200`, pokud ostatní kontroly projdou. Při výchozí hodnotě `0` se po startu dodatečně nečeká.
- **Dostupnost databáze** – kontrola načte název stránky s ID `monitorTestDocId` z tabulky `documents`. Při hodnotě `-1` použije ID `1`, při hodnotě `0` kontrolu databáze přeskočí. Pokud stránku nenajde nebo má prázdný název, vrátí text `DEFAULT DOC NOT FOUND`.
- **Dostupnost šablon.** Uzel musí mít alespoň tři načtené šablony. Jinak vrátí `NOT ENOUGHT TEMPLATES`.
- **Zápis statistik.** Pokud počet záznamů čekajících na zápis překročí `statBufferSuspicionThreshold` (výchozí `1000`), uzel vrátí `STAT BUFFER SUSPICION`. Příčinou může být pomalý zápis do databáze nebo problém s úlohou na pozadí.
- **Servisní režim.** Pokud nastavíte `monitorMaintenanceMode=true`, kontrolní bod vrátí `UNAVAILABLE`.

Při výjimce během kontroly odpověď obsahuje `EXCEPTION:` a správu výjimky.

## Konfigurační proměnné

- ```serverMonitoringEnable``` - ​​je-li nastaveno na ```true```, spouští monitorování serveru každých 30 sekund a zapisuje tyto hodnoty do tabulky `monitoring`
- `appendQueryStringWhenMonitoringDocuments` - ​​při měření stránek rozlišovat URL i podle parametrů požadavku za znakem `?`.
- ```monitorTestDocId``` - ​​ID stránky, jejíž databázové spojení (získání názvu) se testuje v komponentě `/components/server_monitoring/monitor.jsp` kterou může testovat dohledový SW (výchozí hodnota: 1)
- ```serverMonitoringEnablePerformance``` - ​​je-li nastaveno na `true`, spouští monitorování rychlosti SQL dotazů, web stránek a aplikací (výchozí hodnota: false)
- ```serverMonitoringEnableJPA``` - ​​pokud je nastaveno na `true`, spouští monitorování rychlosti provádění SQL dotazů pro JPA, má ale za následek zvýšení zátěže na paměť serveru (výchozí hodnota: false)
- `serverMonitoringEnableIPs` - ​​Čárkou oddělené zdrojové IP adresy a prefixy pro monitorovací stránky. Úplná IPv4 nebo IPv6 adresa se porovnává přesně ve tvaru, v jakém ji vidí WebJET. Například `192.168.1.5` povoluje jeden server a `192.168.` celý tento rozsah. Výchozí seznam zahrnuje lokální a veřejné IP adresy i privátní rozsahy. Prázdný seznam zamítne všechny adresy. Při každém požadavku se používá aktuální hodnota nastavení.
- `monitoringPreheatTime` – počet vteřin od startu WebJET CMS, během kterých má load balancer počkat se zařazením uzlu do provozu. Pokud projekt po startu načítá data do vyrovnávací paměti (cache) nebo spouští úlohy na pozadí, nastavte interval podle času, který k tomu potřebuje. Při této kontrole `monitor.jsp` sleduje pouze uplynutí intervalu. Přednačtení cache a případné ověření jeho dokončení zajišťuje aplikace nebo nasazovací postup. Výchozí hodnota je `0` sekund. Parametr `?nagios=1` přeskočí pouze tuto časovou kontrolu.
- ```monitoringEnableCountUsersOnAllNodes``` - ​​Pokud veřejné uzly clusteru nemají možnost zapisovat do tabulky `_conf_/webjet_conf` nastavte na hodnotu `false`. Celkový počet `sessions` bude pak dostupný pouze součtem z jednotlivých záznamů v monitorování serveru.
