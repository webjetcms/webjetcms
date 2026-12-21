# Monitorovanie servera

## Vnútorné monitorovanie

V administrácii otvorte **Prehľad → Monitorovanie servera → Aktuálne hodnoty**. Využitie procesora, pamäte a databázových spojení môžete sledovať aj pri vypnutom zaznamenávaní histórie a meraní výkonu.

![](actual.png)

V hornej časti sa zobrazuje voľné miesto na disku a priebežne aktualizované grafy využitia pamäte a zaťaženia procesora. Interval aktualizácie údajov je možné zmeniť pomocou výberového poľa v nástrojovej lište.

### Všeobecné informácie

Sekcia obsahuje základné prevádzkové informácie o WebJET CMS a aplikačnom serveri. Zobrazuje verziu WebJET CMS, platnosť licencie, aktuálny čas, dátum spustenia a dobu behu servera, sieťové adresy, jazyk a krajinu servera, počet procesorov a názov aktuálneho uzla clustra.

### Informácie o softvéri na serveri

Sekcia sumarizuje verzie a názvy softvérových komponentov použitých na serveri. Obsahuje informácie o Java Runtime a JVM, verziu a dodávateľa Java, verzie Spring Core, Spring Data a Spring Security, názov aplikačného servera a názov a verziu operačného systému.

### Databázové spojenia

Sekcia zobrazuje aktuálny stav zásobníka databázových spojení. Uvádza celkový počet spojení a počty aktívnych, nečinných a čakajúcich spojení spolu s typom používaného databázového servera.

### Pamäť

Sekcia poskytuje prehľad o pamäti pridelenej JVM vrátane celkovej, voľnej, využitej a maximálnej pamäte. Zobrazuje tiež počet položiek v cache pamäti a počet otvorených používateľských session; v režime clustra sú session rozpísané aj podľa jednotlivých uzlov.

### Kódovanie znakov

V časti **Aktuálne hodnoty** sa zobrazuje sekcia **Kódovanie znakov** s nastavením HTTP odpovedí, JVM a locale prostredia bežiaceho procesu aplikačného servera. Zobrazené hodnoty pochádzajú priamo z procesu, v ktorom beží WebJET CMS, preto sa môžu líšiť od hodnôt v interaktívnom termináli používateľa.

Pre korektné spracovanie diakritiky v obsahu a názvoch súborov sa odporúčajú nasledujúce hodnoty:

| Hodnota | Význam | Odporúčaná hodnota |
| --- | --- | --- |
| `HTTP Response Encoding` | Kódovanie HTTP odpovedí nastavené vo WebJET CMS. | `utf-8` |
| `file.encoding` | Predvolené kódovanie JVM pre operácie, ktoré nemajú kódovanie určené explicitne. | `UTF-8` |
| `native.encoding` | Natívne kódovanie operačného systému zistené pri spustení JVM. | `UTF-8` |
| `sun.jnu.encoding` | Kódovanie používané JVM pri komunikácii s operačným systémom, napríklad pre názvy súborov. | `UTF-8` |
| `LANG` | Predvolené locale procesu aplikačného servera. | UTF-8 locale, napríklad `C.UTF-8` alebo `sk_SK.UTF-8` |
| `LC_ALL` | Voliteľné prepísanie locale pre všetky kategórie. | Prázdna hodnota alebo UTF-8 locale |
| `LC_CTYPE` | Voliteľné prepísanie locale pre spracovanie znakov. | Prázdna hodnota alebo UTF-8 locale |

Veľkosť písmen v označení kódovania nie je podstatná, hodnoty `utf-8` a `UTF-8` sú rovnocenné. Prázdne hodnoty `LC_ALL` a `LC_CTYPE` sú korektné, ak `LANG` obsahuje UTF-8 locale. Ak je niektorá z týchto premenných nastavená, nesmie prepisovať `LANG` locale hodnotou bez podpory UTF-8. Pri diagnostike názvov súborov je dôležitá najmä hodnota `sun.jnu.encoding`.

### Zaznamenané hodnoty

Ak chcete porovnať záťaž uzlov v čase, nastavte `serverMonitoringEnable=true` (predvolene `false`). Naplánovaná úloha štandardne každých 30 sekúnd zapíše do tabuľky `monitoring` názov uzla, čas merania, využitie CPU, stav pamäte JVM, počet aktívnych a voľných databázových spojení, počet relácií a položiek cache. Záznamy zostávajú v databáze aj po reštarte uzla. Pre jednorazový prehľad môžete údaje z tabuľky [exportovať do Excelu](../../redactor/datatables/export-import.md#export-dát).

Výber obdobia nad grafmi alebo v stĺpci s dátumom záznamu platí pre grafy aj tabuľku. Ak zadáte koncový čas `00:00`, výber zahŕňa celý posledný deň. V hlavičke tabuľky môžete výsledky ďalej zúžiť podľa ID záznamu, názvu uzla alebo rozsahu nameraných hodnôt.

Grafy vychádzajú z najviac 999 999 najnovších meraní vo vybranom období. Ak obdobie trvá aspoň šesť dní, grafy zobrazujú pre každý uzol najvyššiu hodnotu každého ukazovateľa v danom časovom intervale. V tabuľke aj v exporte do Excelu zostávajú jednotlivé merania.

![](historical.png)

### Časy stránok, aplikácií a SQL dotazov

Meranie časov je predvolene vypnuté. V **Nastavenia → Konfigurácia** nastavte `serverMonitoringEnablePerformance=true`. V administrácii potom môžete porovnať tieto údaje za vybraný uzol.

| Karta | Čo môžete sledovať |
| --- | --- |
| **WEB stránky** | Počet zobrazení a čas spracovania na serveri podľa URL. Vidíte priemerný, najkratší, najdlhší aj celkový čas. |
| **Aplikácie** | Počet a časy vykonaní vložených aplikácií a počet použití výsledku z cache. |
| **SQL dotazy** | Pri sledovaných JDBC dotazoch vidíte text SQL, počet vykonaní, priemerný, najkratší, najdlhší a celkový čas. Ak chcete zahrnúť aj dotazy cez JPA, zapnite navyše `serverMonitoringEnableJPA=true` (predvolene `false`) a reštartujte aplikačný server. |

Podrobné meranie zvyšuje záťaž servera, najmä spotrebu pamäte pri profilovaní JPA. Štatistiky týchto troch kariet sa zhromažďujú v pamäti každého uzla. Po reštarte alebo vynulovaní sa počítajú odznova. V klastri si môžete v administrácii vyžiadať aj údaje z iného uzla. [Výber uzla a obnovenie údajov](nodes-logic.md)

## Prevádzkové metriky pre centrálny dohľad

Externý nástroj môže pravidelne čítať metriky vo formáte JSON cez administračné REST API. Pre technické metriky použite účet s oprávnením **Ovládací panel - Monitorovanie servera** (`cmp_server_monitoring`). Zberný nástroj sa môže prihlasovať API kľúčom tohto účtu. [Nastavenie API kľúča](../../custom-apps/spring/api-auth.md)

| Údaje | Požiadavka | Rozsah |
| --- | --- | --- |
| Aktuálne využitie prostriedkov | `GET /admin/rest/monitoring/actual` | Okamžitý stav osloveného uzla vrátane CPU, pamäte JVM, disku a databázových spojení. |
| História využitia prostriedkov | `GET /admin/rest/monitoring/all` | Uložené vzorky jednotlivých uzlov. Nové vzorky pribúdajú pri zapnutom `serverMonitoringEnable`. |
| Časy stránok, aplikácií a SQL | `GET /admin/rest/monitoring-node/all?showType=documents` | Parameter `showType` určuje skupinu meraní. Použite `documents` pre stránky, `components` pre aplikácie alebo `sql` pre dotazy. Bez parametra `selectedNode` získate údaje osloveného uzla. |

Obchodné ukazovatele poskytujú príslušné aplikácie. Napríklad v elektronickom obchode môže účet s právom `cmp_basket` cez `GET /admin/rest/eshop/stats` čítať počet objednávok a tržby za zvolené obdobie a doménu. [Štatistiky elektronického obchodu](../../redactor/apps/eshop/stats/README.md)

Pre centrálny dohľad vyberte ukazovatele podľa toho, čo je pre službu kritické, napríklad využitie pamäte, čas vykonania objednávkovej stránky a počet prijatých objednávok. Interval zberu, uloženie časových radov a prahy upozornení nastavte v dohľadovom nástroji. Pre Prometheus alebo inú platformu, ktorá vyžaduje vlastný formát metrík, treba nakonfigurovať prevod z JSON alebo doplniť exportér. Samotné zapnutie merania údaje do externej platformy neodosiela.

Pre Azure Application Insights môžete zapnúť Java agenta na každom uzle. Agent odosiela aplikačné logy, údaje o HTTP požiadavkách a metriky JVM priamo z Tomcatu. [Nastavenie agenta a zber obchodných metrík v Azure](../../install/azure.md#centrálne-logovanie-a-metriky-v-azure-application-insights)

Na kontrolu pripravenosti slúži `/components/server_monitoring/monitor.jsp`. Vracia stav uzla a pri chybe jej dôvod. Z povolenej IP adresy možno na `/admin/mem.jsp` zobraziť aj diagnostický HTML výpis pamäte, relácií a databázových spojení.

## Vzdialené monitorovanie behu servera

Kontroly nastavte pre každý aplikačný uzol samostatne. Spôsob kontroly vyberte podľa toho, čo má sonda overiť.

| Účel kontroly | Odporúčaná sonda | Čo znamená úspech |
| --- | --- | --- |
| Základná dostupnosť aplikačného servera (*liveness*) | TCP spojenie priamo na port Tomcatu | Port Tomcatu prijíma spojenia. Sonda nevyžaduje prístup k databáze. |
| Pripravenosť WebJET CMS na príjem požiadaviek (*readiness*) | `GET /components/server_monitoring/monitor.jsp` bez parametrov | Uplynul nastavený čas po štarte a uzol prešiel aplikačnými kontrolami uvedenými nižšie. Túto URL použite na load balanceri. |
| Externý aplikačný dohľad, napríklad [Nagios](http://www.nagios.org) alebo [Zabbix](https://www.zabbix.com) | `GET /components/server_monitoring/monitor.jsp?nagios=1` | Uzol prešiel rovnakými aplikačnými kontrolami. Prítomnosť parametra `nagios` preskočí iba čakanie po štarte. |

Pri úspechu vracia kontrolný bod v oboch režimoch HTTP `200` s textom `OK`. Pri zlyhaní vráti HTTP `500` a dôvod prvej neúspešnej kontroly. Napríklad počas údržby môže Tomcat prijímať spojenia a oba HTTP režimy pritom vrátia `500`. Výsledok kontroly pripravenosti použite na [vyradenie uzla zo smerovania](../../install/architecture.md#pripravenosť-uzla-a-smerovanie-pri-výpadku). Automatický reštart viažte na samostatnú kontrolu behu procesu alebo dostupnosti portu.

**Povolené IP adresy** v `serverMonitoringEnableIPs` platia pre `monitor.jsp` a `/admin/mem.jsp`. Povoľte zdrojovú IP adresu sondy, ako ju vidí WebJET. Pri zamietnutí prístupu vráti `monitor.jsp` HTTP `403`. Ladiace URL parametre majú samostatný zoznam `serverDebugEnableIPs`. Stránka `/admin/meminfo.jsp` vyžaduje prihlásenie administrátora s oprávnením **Monitorovanie servera**. Rozsah povolených adries overte podľa [pokynov pre bezpečnostné testy](../pentests/README.md#prístup-k-monitorovaniu-servera).

Kontrolný bod vyhodnocuje tieto podmienky v uvedenom poradí.

- **Inicializácia WebJET CMS.** Kým WebJET CMS nedokončí inicializáciu, v oboch režimoch vracia `NOT INITIALISED`.
- **Čas po štarte.** Napríklad pri `monitoringPreheatTime=60` dostane load balancer počas prvej minúty po štarte HTTP `500` s textom `TOO SHORT AFTER START`, ak už WebJET CMS dokončil inicializáciu. Dohľad s `?nagios=1` môže v rovnakom čase dostať HTTP `200`, ak ostatné kontroly prejdú. Pri predvolenej hodnote `0` sa po štarte dodatočne nečaká.
- **Dostupnosť databázy** – kontrola načíta názov stránky s ID `monitorTestDocId` z tabuľky `documents`. Pri hodnote `-1` použije ID `1`, pri hodnote `0` kontrolu databázy preskočí. Ak stránku nenájde alebo má prázdny názov, vráti text `DEFAULT DOC NOT FOUND`.
- **Dostupnosť šablón.** Uzol musí mať aspoň tri načítané šablóny. Inak vráti `NOT ENOUGHT TEMPLATES`.
- **Zápis štatistík.** Ak počet záznamov čakajúcich na zápis prekročí `statBufferSuspicionThreshold` (predvolene `1000`), uzol vráti `STAT BUFFER SUSPICION`. Príčinou môže byť pomalý zápis do databázy alebo problém s úlohou na pozadí.
- **Servisný režim.** Ak nastavíte `monitorMaintenanceMode=true`, kontrolný bod vráti `UNAVAILABLE`.

Pri výnimke počas kontroly odpoveď obsahuje `EXCEPTION:` a správu výnimky.

## Konfiguračné premenné

- ```serverMonitoringEnable``` - ak je nastavené na ```true```, spúšťa monitorovanie servera každých 30 sekúnd a zapisuje tieto hodnoty do tabuľky `monitoring`
- `appendQueryStringWhenMonitoringDocuments` - pri meraní stránok rozlišovať URL aj podľa parametrov požiadavky za znakom `?`.
- ```monitorTestDocId``` - ID stránky, ktorej databázové spojenie (získanie názvu) sa testuje v komponente `/components/server_monitoring/monitor.jsp` ktorú môže testovať dohľadový SW (predvolená hodnota: 1)
- ```serverMonitoringEnablePerformance``` - ak je nastavené na `true`, spúšťa monitorovanie rýchlosti SQL dotazov, web stránok a aplikácií (predvolená hodnota: false)
- ```serverMonitoringEnableJPA``` - ak je nastavené na `true`, spúšťa monitorovanie rýchlosti vykonávania SQL dotazov pre JPA, má ale za následok zvýšenie záťaže na pamäť servera (predvolená hodnota: false)
- `serverMonitoringEnableIPs` - Čiarkou oddelené zdrojové IP adresy a prefixy pre monitorovacie stránky. Úplná IPv4 alebo IPv6 adresa sa porovnáva presne v tvare, v akom ju vidí WebJET. Napríklad `192.168.1.5` povoľuje jeden server a `192.168.` celý tento rozsah. Predvolený zoznam zahŕňa lokálne a verejné IP adresy aj privátne rozsahy. Prázdny zoznam zamietne všetky adresy. Pri každej požiadavke sa používa aktuálna hodnota nastavenia.
- `monitoringPreheatTime` – počet sekúnd od štartu WebJET CMS, počas ktorých má load balancer počkať so zaradením uzla do prevádzky. Ak projekt po štarte načítava údaje do vyrovnávacej pamäte (cache) alebo spúšťa úlohy na pozadí, nastavte interval podľa času, ktorý na to potrebuje. Pri tejto kontrole `monitor.jsp` sleduje iba uplynutie intervalu. Prednačítanie cache a prípadné overenie jeho dokončenia zabezpečuje aplikácia alebo nasadzovací postup. Predvolená hodnota je `0` sekúnd. Parameter `?nagios=1` preskočí iba túto časovú kontrolu.
- ```monitoringEnableCountUsersOnAllNodes``` - Ak verejné uzle clustra nemajú možnosť zapisovať do tabuľky `_conf_/webjet_conf` nastavte na hodnotu `false`. Celkový počet `sessions` bude potom dostupný len súčtom z jednotlivých záznamov v monitorovaní servera.
