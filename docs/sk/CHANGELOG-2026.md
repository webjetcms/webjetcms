# Zoznam zmien verzia 2026

## SNAPSHOT

### Prelomové zmeny pre programátorov

- **Štatistiky a SEO** – odstránili sme triedy `StatGraphNewDB` a `sk.iway.iwcm.components.seo.Bot` aj staršie metódy na čítanie štatistík a správu kľúčových slov. Vo vlastných aplikáciách a JSP použite na graf najnavštevovanejších stránok `StatNewDB.getTopPagesTimeData(...)` a na správu kľúčových slov `ManagementKeywordsRepository` a `PageKeywordsService`. Ďalšie zmeny nájdete v [prehľade odstránených metód a ich náhrad](#náhrady-metód-štatistík-a-seo) (#58890) (#429).

### Editor stránok

- Editor stránok - nový panel [Kontrola prístupnosti a SEO](redactor/webpages/editor/README.md#kontrola-prístupnosti-a-seo) vyhodnocuje neuložený náhľad stránky. Výsledky môžete filtrovať podľa priority. Z náhľadu vo vyhľadávaní prejdete ceruzkou priamo na príslušné pole v editore. V [prehľade obsahu](redactor/webpages/editor/README.md#prehľad-obsahu) si pozriete zoznam odkazov, obrázkov a dlhých viet a zvýrazníte príslušný prvok v editore. Pri problémových prvkoch panel zobrazí ukážku HTML. Kliknutím na číslo riadka otvoríte celý zdrojový kód náhľadu so zvýrazneným prvkom. Panel obsahuje aj odporúčania a ukážku výsledku vyhľadávania s URL podľa aktuálne zvoleného priečinka a nastavení adresy (#58890) (#429).
- Editor stránok - v [Kontrole stránky](redactor/webpages/editor/README.md#kľúčové-frázy) môžete zadať viac fráz. Stránka má jeden zoznam pre všetky verzie a zmeny platia hneď po uložení. Prehľad obsahu ukáže výskyty každej frázy a zvýrazní vybranú zhodu v editore. V [Kľúčových slovách](redactor/apps/seo/README.md#správa-kľúčových-slov) môžete zmeniť priradenie stránky a zapnúť sledovanie pozície domény. Presun do koša pozastaví meranie a zachová frázy pre prípad obnovy. Pri zmene domény alebo vyhľadávača zostanú doterajšie pozície pri pôvodnom zázname. Pri oddelených doménach nájdete [pôvodné výrazy po aktualizácii](redactor/apps/seo/README.md#prechod-zo-staršej-verzie) v doméne s ID 1 (#58890) (#429).
- Editor stránok má jednotné ikony, panely nástrojov, ponuky a dialógové okná. Skupiny, ktoré sa nezmestia na lištu, otvoríte tlačidlom **… Ďalšie nástroje** (#429).
- V [dialógu na vloženie aplikácie](redactor/webpages/working-in-editor/README.md#vloženie-aplikácie) si môžete vybrať aplikáciu podľa ukážky alebo kategórie a z vybranej karty priamo otvoriť jej nastavenia. Krátky opis pod názvom aplikácie vám pomôže vybrať si podľa toho, čo chcete na stránke dosiahnuť. V detaile nájdete príklady použitia a možnosti nastavenia. Návod v jazyku administrácie otvoríte tlačidlom **Viac informácií** pod opisom alebo ikonou **Pomocník** v hlavičke nastavení aplikácie. Prepínanie kategórií, otvorenie detailu a návrat do zoznamu sprevádzajú krátke animácie, ktoré rešpektujú systémové nastavenie obmedzenia pohybu. Cez prekladové kľúče nastavíte [kategórie, ich obsah a najviac dve veľké karty v každej kategórii](custom-apps/appstore/README.md#kategórie-aplikácií). Na úvodnej obrazovke **Objavovať** môžete nastaviť aj výber a poradie položiek v zozname **Ďalšie aplikácie** (#429).

### Náhrady metód štatistík a SEO

| Odstránené volanie | Ako upraviť vlastný kód |
| --- | --- |
| `StatNewDB.getTopPages`, `getHours`, `getDayViews`, `getWeekViews`, `getMonthViews`, `StatTableDB.getCountry`, `getNamedCountries`, `getBrowser` a `StatGraphDB.getBrowserTimeData` bez filtra robotov | Pridajte posledný parameter `false`, napríklad `StatNewDB.getDayViews(from, to, groupId, false)`. Hodnota `true` vylúči roboty. |
| `StatGraphNewDB.getTimeData` | Pre najnavštevovanejšie stránky použite `StatNewDB.getTopPagesTimeData(maxSize, from, to, rootGroupId, withoutBots)`. Výber konkrétnych stránok cez `docList` nemá priamu náhradu. |
| `StatGraphDB.getCountryTimeData`, `COUNTRY_NAMES_AS_TLD`, `FULL_COUNTRY_NAMES` | Volajte `StatGraphDB.getCountryTimeData(maxRows, from, to, groupIdsQuery, request, withoutBots)`. Graf používa preložené názvy krajín. Kódy krajín získate cez `StatTableDB.getCountry`. |
| `StatGraphDB.getInquiryTimeData`, `getInquiryPieData` | Z údajov tabuľky ankety vytvorte graf cez `InquiryStatService.getLineChartData(page, dayDate)` alebo `getPieChartData(page)`. |
| `StatGraphNewDB.getBotsTimeData` a trieda `Bot` | Pre graf použite `SeoService.getLineChartData(from, to, groupId)`, pre tabuľku `SeoService.getBotsTableData(from, to, groupId)`. Dátum poslednej návštevy v tabuľke vracia `BotsDTO.getDayDate()`. |
| `StatTableDB.getSearchEnginesQuery`, `getQueries(from, to, query)` | Obdobie a priečinok nastavte v `FilterHeaderDto`. Volajte `StatTableDB.getSearchEnginesQuery(maxRows, filter)`. Pre detail nastavte aj `filter.setUrl(query)` a volajte `StatTableDB.getQueries(filter, currentDomainOnly)`. |
| `StatTableDB.getSearchEnginesCount` s piatym parametrom `seoKeyword` | Pre konkrétny výraz v aktuálnej doméne nastavte `filter.setUrl(seoKeyword)` a použite `SeoService.getStatKeywordsDetailsTableData(filter)`. Pre súhrn za všetky výrazy vynechajte piaty parameter. |
| `StatTableDB.getSearchEnginesNames`, `getDocTitleId` | Zoznam vyhľadávačov pre filter získate cez `SeoService.getSearchEnginesSelectValues(...)`, stránky vybraného priečinka cez `SeoService.getWebPageSelectValues(...)`. |
| `SeoManager.getSeoKeyword`, `getSeoKeywordName`, `getSeoKeywords`, `getSameSeoKeywords`, `getSeoKeywordId` | V `ManagementKeywordsRepository` použite `findFirstByIdAndDomainId(id, domainId)` alebo `findAllByDomainId(domainId)`. Pri filtrovaní podľa názvu počítajte s tým, že rovnaký výraz môže mať viac ID. |
| `SeoKeyword.getAuthor`, `setAuthor`, `getCreatedTime`, `setCreatedTime` | Použite `ManagementKeywordsEntity`. Metóda `getAuthor()` vracia ID používateľa typu `Integer` namiesto objektu `UserDetails`. |
| `SeoManager.saveSeoKeyword`, `deleteSeoKeyword` | Po overení domény a práv na stránku použite `PageKeywordsService.saveKeyword(...)` a `retire(...)`. Pri zmene meraného výrazu pracujte s vráteným ID. Vyradenie výrazu s históriou meraní vypne sledovanie a zachová záznam. |
| `SeoManager.getUniqueAuthors`, `getUniqueDomains`, `getUniqueSearchBots` | V `ManagementKeywordsRepository` použite `getDistinctUserIds(domainId)`, `getDistinctDomainsLike(domainId, "%")` a `getMostUsedBotsLike(domainId, "%")`. |
| `SeoManager.getKeywordNames`, `getKeywordsNameInArray` | `SeoManager.getDistinctSeoKeywords()` vráti zoznam názvov v aktuálnej doméne. Podľa potreby ich spojte alebo preveďte na pole. |
| `SeoManager.getNumberSubstringNoBoundary(src, text)` | Použite `StringUtils.countMatches(src, text)` z Apache Commons Lang. Ak potrebujete zachovať pôvodný výsledok `-1` pre `src == null`, ošetrite túto hodnotu pred volaním. |
| `SeoManager.getActualPosition`, `StatTableDB.getGooglePositionsList`, `StatGraphNewDB.getPositionHistoryData` | Poslednú pozíciu čítajte z `ManagementKeywordsEntity.getActualPosition()`. Po overení príslušnosti výrazu k doméne získate históriu cez `GooglePositionRepository.findAllByKeywordIdAndDayDateBetween(...)`. |
| `SeoManager.getFilterSeoKeywords`, `getNumberSeoKeywordsOnPage` | Použite `SeoService.getStatKeywordsTableData(filter)` pre vyhľadávania a `SeoService.getNumberKeywordsTableData(filter)` pre výskyty na stránkach. |
| `SeoService.getNumberKeywordsBarChartData` a `NumberKeywordsRestController.getLineChartData` | Použite `SeoService.getNumberKeywordsTableData(filter)`. Vo vlastnej šablóne vynechajte volanie `/admin/rest/seo/number-keywords/barChartData` a pre graf zoraďte kópiu údajov tabuľky zostupne podľa `numberOfKeywords`. |
| `StatDB.sortByKey` | Pre pôvodné zostupné poradie kľúčov skopírujte položky do `TreeMap` s komparátorom `Comparator.reverseOrder()`. |

**Metódy bez priamej náhrady**

- `StatNewDB` – `getTopPagesIn`, `getTopPagesOut`, `getUniqueUsersFromStatViews`, `getMonthViewsForDoc`, `amChartsData`.
- `StatDB.getSearchCloudTags`, `StatTableDB.getSearchDocId`, `StatGraphNewDB.getMonitoringViewsTimeData` a `StatGraphNewDB.getViewMonthsTimeData`.
- `SeoManager` – `getSearchEngineName`, `getKeywordsInQuery`, `isKeywordNonExist`, `cleanupDomain`.

## 2026.53

> WebJET CMS 2026.53 prináša [**tvorbu a úpravu stránok priamo v AI Čete**](#tvorba-webových-stránok-priamo-v-ai-Čete). Požiadajte asistenta napríklad o pracovnú verziu pozvánky na školenie. Z četu ju otvoríte v editore a po kontrole môžete ďalšou správou naplánovať jej zverejnenie.
>
> Pri návrhu novej sekcie v [**PageBuilderi**](#tvorba-webových-stránok-priamo-v-ai-Čete) asistent vyberie vhodný blok z knižnice vašej šablóny a doplní doň nadpis a text. Pred vložením do stránky si sekciu môžete pozrieť v náhľade.
>
> V [**Prieskumníku súborov**](#prieskumník-súborov) vyhľadáte priečinok podľa názvu, skopírujete jeho cestu a zistíte, koľko miesta zaberá aj s podpriečinkami. Ak jazykové verzie webu používajú rovnakú doménu, môžete ju [**premenovať vo všetkých priečinkoch naraz**](#filtrovanie-noviniek-a-premenovanie-domény).
>
> V nových projektoch môžete obrázky a dokumenty ukladať do [**objektového úložiska S3**](#objektové-úložisko-s3). Súbory sú dostupné všetkým serverom v klastri, takže pri pridaní ďalšieho servera ich nemusíte kopírovať.
>
> [**Sémantické vyhľadávanie**](#sémantické-vyhľadávanie-s-microsoft-sql-serverom) teraz podporuje aj **Microsoft SQL Server 2025** a novšie verzie. Ak ho používate ako hlavnú databázu WebJET CMS, samostatnú vektorovú databázu už nepotrebujete.

!> **Pred aktualizáciou** si pozrite [prelomové zmeny](#prelomové-zmeny-pri-aktualizácii) týkajúce sa indexu Lucene, histórie súborov, záloh a viackrokových formulárov. Pri vlastných rozšíreniach skontrolujte aj [pravidlá pre JSP súbory](#bezpečnosť) a [zmeny vo verejnom REST API](#pre-programátora).

### Prelomové zmeny pri aktualizácii

- **Vyhľadávanie Lucene** – pri novej predvolenej hodnote `luceneIndexDir=auto` ukladá WebJET CMS index do `WEB-INF/lucene_index/<meno-uzla>/` pod globálnym `cloudStaticFilesDir`. Bez neho zostáva index v `/WEB-INF/lucene_index/` vo webovej aplikácii. Vlastná cesta má naďalej prednosť. **WebJET CMS index automaticky nepresúva.** Ak sa umiestnenie zmení, na každom uzle [vytvorte index znova alebo preneste pôvodný index](redactor/apps/search/README.md#presun-indexu-pri-aktualizácii). Každý uzol potrebuje jedinečné meno a vlastný zapisovateľný adresár. Druhý uzol ten istý adresár súčasne neotvorí (#470).
- **História súborov** – pri nastavenom `cloudStaticFilesDir` a predvolenom `fileHistoryPath=/WEB-INF/libfilehistory/` ukladá WebJET CMS históriu do externého adresára každej domény. Ak používate `iwfs_useVersioning=true`, pred aktualizáciou zálohujte existujúce verzie a [presuňte ich podľa domény](redactor/files/fbrowser/README.md#presun-histórie-pri-aktualizácii). WebJET ich automaticky nepresúva. Kým súbory zostanú iba v pôvodnom adresári, staršie verzie nebudete môcť zobraziť ani obnoviť (#470).
- **Import a export** – predvolená hodnota `syncExportStorageDir=auto` ukladá importy, exporty a históriu obnovy do `WEB-INF/tmp/sync-export/` pod globálnym `cloudStaticFilesDir`. Ak sa umiestnenie zmení, pri aktualizácii [presuňte aj históriu obnovy](redactor/webpages/import-export.md#presun-pri-aktualizácii). Vlastná cesta v `syncExportStorageDir` má naďalej prednosť (#470).
- **Viackrokové formuláre** – ak ste v názvoch alebo hodnotách ručne zadaných možností používali HTML entity, po aktualizácii skontrolujte pole **Povolené možnosti** na karte **Pokročilé**. Namiesto `&#44;` alebo `&euro;` zadajte priamo čiarku `,` alebo znak `€`. Skontrolujte aj nadväzujúce podmienky zobrazenia a povinnosti polí. Staršie zápisy `&#58;` a `&#124;` zostávajú podporované (#466).
- **Priame volanie JSP** – z `componentsDirectCallExceptionsSystem` sme odstránili všeobecné výnimky vrátane `%ajax` a `%json`. Ak ste ich využívali, pridajte do `componentsDirectCallExceptions` presné cesty k súborom s `!` na konci. [Podrobnosti a príklady](#bezpečnosť) (#481).

### Tvorba webových stránok priamo v AI Čete

V [AI Čete](redactor/ai/chat/README.md#volania-nástrojov) teraz môžete **vytvárať a upravovať webové stránky**, plánovať ich zverejnenie aj pridávať priečinky. Asistent volá nástroje a služby WebJET CMS s vašimi oprávneniami. Ak spravujete konfiguráciu, môžete priamo v čete zistiť aj zmeniť hodnotu konfiguračnej premennej.

**Pred prvým použitím** požiadajte správcu o [import zručností a asistentov z GitHubu](redactor/ai/github/README.md#prvé-pridanie-zručností-a-asistenta). Na tvorbu stránok v editore najprv importuje zručnosti `Webpages_Management_1.0` a `PageBuilder_1.0`, potom asistenta **DOC-HTML-01 Website Builder**.

V hlavičke administrácie otvorte **Hľadať… → AI Čet** a vyberte asistenta na prácu so stránkami. Stačí vlastnými slovami opísať, čo potrebujete.

Ak chcete asistentovi určiť aj postup, vložte do správy [zručnosť](redactor/ai/chat/README.md#výber-zručnosti-skupiny-alebo-nástroja) (angl. *skill*). Napíšte `$` a časť názvu, napríklad `$Webpages`, a z ponuky vyberte `Webpages_Management_1.0`. Rovnako môžete vybrať konkrétny nástroj alebo skupinu nástrojov.

![Ponuka zručností, skupín a nástrojov po napísaní znaku $](redactor/ai/chat/chat-references.png)

Do správy dopíšte napríklad „Vytvor pracovnú verziu stránky Školenie WebJET CMS s pozvánkou pre redaktorov. Pred uložením sa ma opýtaj na priečinok.“ Po odoslaní správy vyberte priečinok priamo v čete a kliknite na **Použiť priečinok**.

![Výber priečinka na uloženie pozvánky v AI Čete](redactor/ai/chat/chat-folder.png)

Pri zložitejšom zadaní môže asistent zobraziť **Plán úlohy**. Vidíte, na ktorom kroku práve pracuje a čo už dokončil.

![Dokončený plán s prípravou pozvánky a uložením pracovnej verzie](redactor/ai/chat/chat-plan.png)

Asistent uloží pozvánku ako **pracovnú verziu** bez zverejnenia. Kliknite na **Otvoriť výsledok** a skontrolujte ju v editore. O úpravu môžete požiadať aj v tom istom čete, napríklad „Doplň do pozvánky, že školenie sa začína o 9.00.“

![Uložená pracovná verzia s odkazom Otvoriť výsledok a ďalšou požiadavkou na doplnenie času školenia](redactor/ai/chat/chat-tool-calls.png)

V editore stránky kliknite na ikonu AI a vyberte asistenta **Webový dizajnér (PageBuilder)**. Pozná **štruktúru blokov PageBuildera**. Ak ho požiadate o úvodnú sekciu pozvánky, vyberie vhodný blok z knižnice vašej šablóny a doplní nadpis a text bez zmeny rozloženia. Pred vložením do stránky si môžete [pozrieť náhľad](redactor/ai/datatables/README.md#režim-čet) (#401).

![Úvodný blok stránky Školenie WebJET CMS s nadpisom a krátkym textom v PageBuilderi](redactor/ai/chat/chat-pagebuilder.png)

### Objektové úložisko S3

Pri novom nasadení WebJET CMS môžete obrázky a dokumenty z vybraných priečinkov ukladať do **objektového úložiska s rozhraním S3**. V **klastri** tak všetky **aplikačné servery pristupujú k tým istým súborom**. Keď pridáte ďalší server alebo nahradíte kontajner novou verziou, nahrané súbory sú dostupné aj bez kopírovania na jeho lokálny disk.

Redaktori naďalej pracujú v Prieskumníku a Galérii. Môžu nahrávať veľké súbory po častiach, aktualizovať ich, pracovať s históriou verzií a pri kolízii názvov zálohovať pôvodný súbor. WebJET aj pri uložení v S3 vytvára náhľady, pridáva do obrázkov vodotlač, konvertuje videá a podporuje plánované publikovanie chránených súborov.

Správca vyberie priečinky, ktoré má WebJET ukladať do S3. Pri štarte WebJET vytvorí v pripravenom `bucket` chýbajúce priečinky. Na lokálne vyskúšanie je k dispozícii kontajner so SeaweedFS. [Nastavenie S3 úložiska](install/s3-storage.md) (#58886).

### Sémantické vyhľadávanie s Microsoft SQL Serverom

- Ak používate **Microsoft SQL Server 2025 (17.x)** alebo novší, vektory pre sémantické a hybridné vyhľadávanie aj odpovede RAG môžete ukladať priamo do hlavnej databázy WebJET CMS. [Databázové požiadavky](custom-apps/apps/rag/semantic-search/README.md#podporované-databázy-a-verzie)

### Filtrovanie noviniek a premenovanie domény

- V aplikácii [Novinky](redactor/apps/news/README.md#filter) môžete operátorom `IN` vybrať viac stránok podľa ID alebo zadať zoznam hodnôt pre iné celočíselné pole (#58914).
- Doménu teraz môžete [premenovať vo všetkých priečinkoch naraz](redactor/webpages/editor/README.md#premenovanie-domény). Ak napríklad koreňové priečinky `SK`, `CZ` a `EN` používajú rovnakú doménu, stačí v jednom z nich zadať novú doménu a zapnúť voľbu **Zmeniť doménu vo všetkých priečinkoch pôvodnej domény**. WebJET zachová priečinok `System` aj s obsahom a presunie externý adresár so statickými súbormi. Zmenu presmerovaní a nastavení domény si môžete zvoliť samostatne (#455).

### Voliteľné polia

- Na karte [Závislé od](frontend/datatables/custom-fields-settings.md#karta-závislé-od) môžete obmedziť platnosť pravidiel podľa skupiny šablón a názvu inštalácie. Pred aktualizáciou [skontrolujte existujúce pravidlá](frontend/datatables/custom-fields-settings.md#kontrola-pred-aktualizáciou) (#58898, #451).

### Prieskumník súborov

- [Prieskumník](redactor/files/fbrowser/README.md) (elFinder `2.1.664`) má upravenú lištu a nápovedu. Priečinky môžete vyhľadať podľa názvu a zistiť ich veľkosť vrátane podpriečinkov. Tlačidlom **Kopírovať cestu** skopírujete URL adresu otvoreného priečinka. Pri úprave webovej stránky sa jej editor otvorí na novej karte (#420).

### Oprava chýb

- [Prihlasovací formulár](redactor/apps/user/README.md#prihlasovací-formulár) po prihlásení heslom opäť presmeruje používateľa podľa jeho skupiny alebo parametra `successUrl` aj vtedy, keď formulár ponúka prihlásenie cez OAuth2. Pri otvorení chráneného súboru sa zachová jeho pôvodná adresa vrátane parametrov.
- Vyhľadávanie Lucene – pri zapnutom vykonávaní aplikácií počas indexovania (`fulltextExecuteApps`) sa na Tomcate 11.0.27 opäť indexuje aj text, ktorý aplikácie vygenerujú. Oprava platí aj pre WebJET nasadený pod cestou ako `/webjet`.
- Po publikovaní zmien v hlavičke, pätičke alebo menu sa nový obsah zobrazí hneď aj vtedy, keď je priečinok `System` vnorený pod priečinkom domény alebo jazyka.
- [Prieskumník súborov](redactor/files/fbrowser/README.md#karta-export-import) pri exporte do TGZ zachová aj súbory, ktorých cesta v archíve má 100 a viac bajtov (#474).
- Pri prihlásení cez LDAP si používateľ zachová fotografiu nahranú cez profilový formulár vo WebJETe. Ak nahraný súbor chýba, WebJET opäť použije dostupnú fotografiu z LDAP. Opravili sme prvý import fotografie z LDAP aj zlyhanie prihlásenia pri výpadku úložiska fotografií. WebJET odmietne nečitateľnú fotografiu aj pri vypnutom generovaní zmenšenín.
- Viackrokové formuláre pri odoslaní overujú každú vybranú hodnotu podľa [povolených možností poľa](redactor/apps/multistep-form/README.md), vrátane možností z číselníka a hodnoty v zaškrtávacom poli. Pri neplatnej hodnote môže návštevník opraviť výber priamo v príslušnom kroku (#460).
- V konvertore [`AllowSafeHtmlAttributeConverter`](developer/backend/security.md#nebezpečný-html-kód) a vo všetkých poliach [editora Quill](developer/datatables-editor/standard-fields.md#quill) sme povolili atribút `target="_blank"` na otváranie odkazov v novej karte (#462).
- Po prihlásení do inštalátora sa otvorí formulár aj pri vstupe cez `/admin/`. Ak prvé pripojenie k databáze zlyhá, môžete opraviť údaje a skúsiť to znova bez úpravy súboru `poolman.xml` (#459).
- Proxy pri ukladaní skontroluje formát lokálnych pravidiel aj názov servera pre `ProxyBySocket` (#459).
- FFmpeg spracuje aj videá a zvukové súbory s typografickou pomlčkou alebo stredovou bodkou v názve súboru či priečinka. Pri videu kratšom ako tri sekundy vytvorí náhľad z prvej snímky (#459).
- Prieskumník súborov a hromadné nahrávanie ohlásia chybu, ak úložisko súbor nezapíše (#459).
- Pri čiastočnom importe proxy pravidiel sa zachová uložený port aj vynechané prepínače. Proxy rozlišuje susedné cesty ako `/shop` a `/shop-help` a pri presmerovaní v rámci mapovania zachová cookie vzdialenej aplikácie (#459).
- Prieskumník súborov pri nahradení fotografie overí príponu pôvodného aj cieľového názvu pre čistenie metadát. ImageMagick spracuje aj povolené názvy obrázkov a priečinkov s typografickou pomlčkou alebo stredovou bodkou (#459).
- Web stránky – automatické zrkadlenie stránok a priečinkov vyžaduje dostupný modul **Zrkadlenie** aj pri vyplnenej premennej `structureMirroringConfig`. Bez modulu sa v nastaveniach stromu nezobrazí voľba **Zobraziť zrkadlenie**. Na ponechanie zrkadlenia po klonovaní potrebuje používateľ aj právo na zrkadlenie. [Jednorazové klonovanie](redactor/apps/clone-structure/README.md) sa nespustí, ak by zrušilo existujúce prepojenia (#454).
- Formulár ľahko a viackrokové formuláre - podporované riadkové HTML elementy v názve poľa a tooltipe si pri úprave HTML a opätovnom otvorení zachovajú atribúty `data-*` a `aria-*`, odkazy aj CSS triedy. Odkaz na dialóg zostane jedným ovládacím prvkom aj po zvýraznení časti textu. Viacriadkový editor pri vložení zo schránky odstráni cudzie CSS triedy. Úprava URL vo viacriadkovom editore nemení existujúce atribúty `target` a `rel` odkazu (#453).
- Úvodná obrazovka - tlačidlo na odhlásenie iného administrátora v okne **Aktívne prihlásenia** sa zobrazí iba používateľovi s právom na správu administrátorov. Predtým ho videl každý administrátor, server akciu odmietol a okno zobrazilo chybu (#448).
- Import konfigurácie ukladá každý XML súbor do vlastného priečinka v `syncExportStorageDir`. Správca, ktorý súbor nahral, môže import potvrdiť aj po opätovnom prihlásení. Nedokončené importy staršie ako 24 hodín odstraňuje rovnaká denná úloha ako pri importe webových stránok.
- Import web stránok zo ZIP archívu vyhľadáva a vytvára podpriečinky v doméne zvoleného priečinka. Pri rovnakej ceste na dvoch doménach aktualizuje stránky iba v cieľovej doméne (#435).
- Pri importe zo ZIP archívu si prvá stránka v prázdnom priečinku zachová svoj názov. Ak za ňou nasleduje stránka s názvom priečinka, import uloží obe stránky (#435).
- Import web stránok zo ZIP archívu vytvorí vybrané bannery v cieľovej doméne. Ak sa banner nepodarí uložiť, dialóg zobrazí jeho skupinu a názov (#435).
- Klasický formulár bez príloh sa dá odoslať aj pri nedostupnom nastavení limitov súborov (#434).
- Prieskumník súborov pri otvorení alebo uložení vlastností súboru v priečinku bez práva zápisu presmeruje používateľa na stránku 403 (#434).
- Viackrokové formuláre - po dočasnom prekročení limitu odoslaní môže návštevník zopakovať posledný krok aj pri formulári s overením e-mailu. Limit po novom platí aj pre procesory s vlastným ukladaním. Povolený pokus sa do limitu započíta aj vtedy, keď následná validácia posledného kroku nájde chybu (#434).
- Editor stránok - po prepnutí z Page Buildera do HTML editora sa čísla riadkov zobrazujú v samostatnom sivom stĺpci a neprekrývajú HTML kód.
- Sémantické vyhľadávanie - plánovaná indexácia Markdown bez parametrov spracuje všetky priečinky z `ragMarkdownFolders` aj v režime MultiWeb/cloud s jedinou doménou.
- Sémantické vyhľadávanie - hľadané výrazy z Markdown dokumentácie sa zobrazujú v štatistike Vyhľadávače pod názvom WebJET.
- Opravené načítanie dátumov zariadení na Microsoft SQL Serveri, ktoré pri prihlásení spôsobovalo chybu `Device history is temporarily unavailable`. Časy overenia zariadení aj vytvorenia a použitia prístupových kľúčov (passkeys) sa ukladajú v UTC s presnosťou na milisekundy. Overovacie odkazy a kódy tak vypršia v správnom okamihu aj pri zmene z letného času na zimný (#431).
- Zlepšili sme zápis štatistík v klastri. Pri `deadlock` v MariaDB WebJET odloží dotknutý záznam na ďalší beh a pokračuje v zápise ostatných. Aj pri oneskorenom zápise započíta návštevu SEO robota, zobrazenie bannera či kliknutie na banner a zachová čas poslednej aktivity.

### Bezpečnosť

- **Spájanie skriptov a priame volanie JSP** – ak používate vlastné JSP súbory, skontrolujte po aktualizácii, ako ich načítavate. Výkričník na konci cesty označuje presnú zhodu.
  - **Spájanie cez `/components/_common/combine.jsp`** – z `combineEnabledJspsSystem` sme odstránili priečinok `/components/gallery/` a všeobecné pravidlo `%jscript.jsp`. Predvolený zoznam teraz obsahuje iba `/components/_common/javascript/page_functions.js.jsp!` a `/components/basket/jscript.jsp!`. Vlastné skripty povoľte v `combineEnabledJsps`, napríklad `/components/gallery/moj-skript.js.jsp!`. Nastavenie `combineEnabledPathsSystem` a spájanie statických súborov JS a CSS zostávajú bez zmeny.
  - **Priame načítanie** – ak ste na priame volanie vlastného JSP využívali niektorú zo zmenených výnimiek v `componentsDirectCallExceptionsSystem`, pridajte presnú cestu k súboru do `componentsDirectCallExceptions`, napríklad `/components/mojprojekt/upload.jsp!`. Viaceré cesty oddeľte čiarkou.
    - Po aktualizácii otestujte funkcie webu bez prihlásenia do administrácie. V časti **Audit → Vyhľadávanie** vyberte typ `XSS` a do filtra **Opis** zadajte `Direct component call, path=`. V záznamoch nájdete cesty k zablokovaným súborom. Povoľte iba tie, ktoré má web volať priamo.
    - Pravidlo `%jscript.jsp` sme nahradili presnou cestou `/components/basket/jscript.jsp!` a odstránili sme `%jscripts.jsp`.
    - Pravidlo `%.js.jsp` sme nahradili tromi presnými cestami `/components/_common/javascript/page_functions.js.jsp!`, `/components/_common/javascript/ajax_form_send.js.jsp!` a `/components/_common/javascript/password_strenght.js.jsp!`.
    - Pravidlo `%json` sme nahradili presnou cestou `/components/news/news-json.jsp!`. Na načítanie [exportu dát](redactor/apps/export/README.md) vo formáte JSON používajte URL adresu nastavenú v aplikácii Export dát, napríklad `/export-dat/json/`.
    - Pravidlo `%ajax` sme nahradili 14 presnými cestami. Na priame volanie vlastného JSP už nestačí, aby názov súboru alebo priečinka obsahoval `ajax`. Do `componentsDirectCallExceptions` pridajte presnú cestu, napríklad `/components/mojprojekt/ajax/zoznam.jsp!`. Funkcia `isReCaptchaValid()` pred odoslaním formulára kontroluje iba prítomnosť odpovede. Jednorazovú odpoveď reCAPTCHA overí server pri odoslaní formulára.
    - Ďalších 29 pravidiel sme obmedzili na konkrétne súbory. Napríklad `%/upload.jsp` sme nahradili cestou `/components/_common/upload/upload.jsp!` a `%new.jsp` cestou `/components/forum/new.jsp!`. Výnimka pre priečinok `/components/_common/wysiwyg/` sa teraz vzťahuje iba na `empty.jsp` a `wysiwyg.jsp`.
    - Odstránili sme aj 16 výnimiek pre súbory, ktoré už štandardný WebJET CMS neobsahuje, napríklad `%/detail.jsp`, `%import.jsp`, `%/send_card.jsp`, `%videoplayer.jsp` a `/components/zmluvy/`.
    - Odstránili sme posledné dve výnimky bez presnej zhody. Všetkých 53 ciest v `componentsDirectCallExceptionsSystem` sa teraz končí výkričníkom.
      - [Otázky a odpovede](redactor/apps/qa/README.md) – pre `/components/qa/admin_answer.jsp` sme zrušili aj výnimku v `xsrfUrlExceptionSystem` a osobitné povolenie prístupu bez prihlásenia do administrácie. Predvolené odkazy v e-mailoch a vo výsledkoch vyhľadávania GDPR otvárajú otázku cez `/apps/qa/admin/?id=…` bez parametra `hash`. Odkaz v e-maile zachová aj cestu nasadenia WebJETu, napríklad `/site`. Ak WebJET nevie určiť dôveryhodnú adresu administrácie, uvedie cestu ako text. Ak máte v `sk.iway.iwcm.qa.AddAction.sendAdminMail.url` nastavenú starú JSP stránku, zmeňte hodnotu na `/apps/qa/admin/`. Vlastné stránky na odpovedanie naďalej dostávajú parameter `hash`.
      - [Kalendár udalostí](redactor/apps/calendar/non-approved-events/README.md) – odkazy na schválenie a zmazanie cez `/components/cloud/calendar/potvrd_akciu_verejnost.jsp` sme nahradili odkazom na **Neschválené udalosti** v administrácii. Verejný formulár prijme len typ udalosti z aktuálnej domény. Ak používate verejný formulár, nastavte [schvaľovateľa pre každý typ udalosti](redactor/apps/calendar/calendar-types/README.md#schvaľovanie) v príslušnej doméne. WebJET ignoruje parametre formulára `domain` a `approverMail`. Bez schvaľovateľa zostane udalosť čakať na schválenie a e-mail sa neodošle.
- [Novinky](custom-apps/news/README.md#novinky-vo-formáte-json) – `/components/news/news-json.jsp` vracia iba JSON a ignoruje parameter `callback`. Vo vlastných JSP nahraďte zastarané volanie `Tools.printJSON(out, json, callback)` volaním `JsonTools.printJSON(out, json)`. Pôvodné metódy v `Tools` zostávajú dostupné. Pri neplatnom názve funkcie vráti aj verzia s parametrom `callback` čistý JSON.
- Bez [dôveryhodnej domény administrácie](sysadmin/pentests/README.md#pravidlá-hesiel) WebJET neodošle e-mail o prihlásení z nového zariadenia ani kód na jeho potvrdenie alebo odblokovanie. Platí to aj pri vlastnej metóde `sendPasswordMethod`. Na chýbajúcu doménu WebJET upozorní správcu na úvodnej stránke administrácie (#480).
- Synchronizácia súborov používa spoločné neverejné úložisko `syncExportStorageDir` namiesto `importArchivePath`, `exportArchivePath` a `rollbackArchivePath`. Náhľad aj potvrdenie importu sú dostupné iba na doméne, na ktorej ste archív nahrali. Naplánovaná úloha odstraňuje exporty a nedokončené importy staršie ako 24 hodín. Zálohy na obnovu uchováva bez časového obmedzenia. Pri aktualizácii [preneste staršie zálohy](redactor/files/fbrowser/README.md#karta-export-import) a skontrolujte [bezpečné nastavenie úložiska](redactor/webpages/import-export.md#bezpečné-nastavenie-úložiska) (#474).
- Inštalácia `cloud` s nastaveným `cloudStaticFilesDir` teraz ukladá [dočasné súbory](sysadmin/pentests/README.md#dočasné-súbory-a-prílohy-formulárov) z `/WEB-INF/tmp/` do externého adresára každej domény. Pred aktualizáciou dokončite rozpracované nahrávania a overte práva zápisu do externého úložiska (#470).
- Pri [aktivácii inštalátora](install/setup/README.md#aktivácia-režimu-setup) WebJET skontroluje dĺžku tokenu `WEBJET_SETUP_TOKEN`. Ak token presiahne 72 bajtov v kódovaní UTF-8, chybové hlásenie uvedie názov nastavenia aj povolený limit (#459).
- **Proxy** – pred aktualizáciou skontrolujte [mapovania adresárov](redactor/apps/proxy/README.md#kontrola-mapovaní-pred-aktualizáciou) typu `ProxyByHttpClient4` aj `ProxyByHttpClient`. Koncovú lomku uveďte na oboch cestách alebo ju na oboch vynechajte. WebJET existujúce záznamy automaticky neupraví. Pri mapovaní `/local/` → `/remote` skončí požiadavka na `/local/item` chybou HTTP 400 (#459).
- Jadro WebJET CMS môžete ručne skontrolovať akciou CodeQL na GitHube alebo na macOS skriptom `./ant/codeql.sh`. Skript uloží výsledky do `build/codeql/` a otvorí lokálny HTML report v prehliadači. [Spustenie analýzy a prístup k výsledkom](developer/backend/security.md#statická-bezpečnostná-analýza-zdrojového-kódu-sast)
- Pri prihlásení cez OAuth2 sa podrobnosti o účte a synchronizácii skupín zapisujú na úrovni `DEBUG`. Účet sa v diagnostike aj v audite označuje prihlasovacím menom. [Logovanie OAuth2](install/oauth2/oauth2.md#logovanie)
- Audit pri zmene konfiguračnej premennej vynechá pôvodnú hodnotu, ak bola šifrovaná alebo ak správca šifruje novú hodnotu. Platí to aj pri vypnutí šifrovania. [Citlivé údaje v audite](sysadmin/audit/README.md#citlivé-údaje-v-audite)
- Parametre `_logLevel`, `_writePerfStat` a `_disableCache` vyžadujú povolenú IP adresu a dôveryhodnú hlavičku `Referer` pri zapnutej kontrole `xsrfReferers`. [Použitie ladiacich parametrov](sysadmin/pentests/README.md#ladiace-url-parametre) (#445).
- Kalendár udalostí - vypnutie modulu `cmp_calendar` vypne aj jeho verejné REST služby. Číselník `/rest/v1/events-calendar/types` pri zapnutom module vracia iba ID a názov typov dostupných na danej doméne (#444).
- Parameter `v` v adresách CSS a JavaScript súborov používa deväťmiestnu číselnú verziu. Reštart servera alebo vymazanie cache obnoví verziu bez zverejnenia času štartu (#444).
- Ladiace URL parametre sú predvolene vypnuté. Na ich použitie povoľte zdrojovú IP adresu pracoviska v novej premennej `serverDebugEnableIPs`. Prístup k monitorovacím stránkam naďalej riadi `serverMonitoringEnableIPs`. [Prehľad parametrov](sysadmin/pentests/README.md#ladiace-url-parametre) (#444).
- Formulár na obnovu hesla v administrácii odosiela žiadosť cez POST. Pre známy aj neznámy účet zobrazí rovnaké potvrdenie aj pri nastavení `formLoginProtect=false` (#442).
- Na vytvorenie, úpravu aj zmazanie rezervačného objektu cez pôvodný formulár potrebuje správca právo na aplikáciu **Rezervácie** (`cmp_reservation`) (#442).
- Schvaľovacie odkazy z pôvodného rezervačného formulára otvárajú konkrétnu rezerváciu v administrácii. O schválení alebo zamietnutí rozhodne prihlásený schvaľovateľ. Platí to aj pre už odoslané odkazy. [Schvaľovanie rezervácií](redactor/apps/reservation/reservations/README.md#nutné-schválenie) (#442).
- Diskusné fórum aj nástenka diskusií zobrazujú meno autora príspevku bez odkazu na jeho e-mailovú adresu. Zmena sa vzťahuje aj na už uverejnené príspevky (#442).
- Zo starého verejného zoznamu rezervácií sme odstránili možnosť zmazať rezerváciu. Správca môže rezervácie zmazať v administrácii. Prihlásený používateľ môže vlastnú rezerváciu zrušiť v aplikácii [Moje rezervácie](redactor/apps/reservation/my-reservations-app/README.md#zmazanie-rezervácie) (#442).
- Správca rezervácií môže upraviť rezerváciu iba v doméne, ktorej patrí. WebJET pri prihlásení, obnove hesla a zobrazení osobných rezervácií predvolene generuje výstup pre každého návštevníka aj pri nastavenom `cacheMinutes`. Pri vlastných JSP kontroluje výnimky z vyrovnávacej pamäte aj podľa súboru vybraného pre inštaláciu, šablónu a jazyk (#442).
- Otázky a odpovede pri odpovedi alebo zmazaní cez e-mailový odkaz overujú kód konkrétnej otázky. Odpoveď sa odosiela na adresu uloženú pri otázke (#443).
- WebJET pri kontrole prístupu a nastavovaní HTTP hlavičiek používa normalizovanú cestu z URL. Pri sťahovaní súborov s diakritikou v názve overuje prístupové práva priečinka aj indexovaného dokumentu pred odoslaním súboru (#441).
- Nastavenie `multiDomainAdminHost` sa kontroluje aj pri odoslaní prihlasovacieho formulára administrácie a pri príprave prihlásenia cez OAuth2 (#441).
- Parameter `doShowdocAction` predvolene povoľuje iba cestu `/usrlogon.do` na verejné prihlásenie. Ďalšie cesty môžete povoliť v konfiguračnej premennej `doShowdocActionAllowedPaths` (#475).
- Otázky a odpovede, Anketa, klasické formuláre a návrat po vypnutí antispamovej ochrany predvolene povoľujú iba lokálne cesty. Na presmerovanie na iný web pridajte jeho doménu do nastavenia `allowedExternalHosts`. Pre sledované odkazy z hromadného e-mailu musí byť zároveň zapnuté `replaceExternalLinks`. [Nastavenie povolených domén](install/config/README.md#povolené-domény-pre-presmerovania) (#440).
- Opravili sme chybu pri prihlasovaní cez OAuth2, ktorá umožňovala prevziať účet pomocou neoverenej e-mailovej adresy. Pri prihlásení administrátora WebJET kontroluje aj povoleného poskytovateľa a vyžaduje nastavené dvojstupňové overenie. [Bezpečnostné pravidlá prihlasovania cez OAuth2](install/oauth2/oauth2.md#obmedzenia-oauth2-procesov) (#439).
- Účty so zapnutým alebo povinným dvojstupňovým overovaním sa cez HTTP Basic, `x-auth-token`, `doFilterLogon` ani `wjlogontoken` neprihlásia. [Možnosti prihlásenia](redactor/admin/logon.md#dvojstupňové-overovanie) (#438).
- Verejné REST služby aj monitorovanie servera porovnávajú celé IP adresy presne. Ak lokálna integrácia využívala predvolené povolenie pre `127.0.0.1`, pri aktualizácii povoľte túto adresu na príslušnom REST kontroléri. [Nastavenie REST služieb](custom-apps/spring/public-services.md) · [Vzdialené monitorovanie](sysadmin/monitoring/README.md#vzdialené-monitorovanie-behu-servera) (#438).
- Headless API kontroluje práva pri čítaní stránok, v navigácii a pri `adminCheckUserGroups=true` aj v náhľade. Zverejnenú prihlasovaciu stránku sprístupní aj neprihlásenému návštevníkovi chráneného webu. Databázové vyhľadávanie vynechá neprístupné stránky. [Headless REST služby](frontend/headless/services.md) · [Práva pri vyhľadávaní](redactor/apps/search/README.md#nastavenie-typu-vyhľadávania) (#438).
- Prieskumník súborov vyžaduje oprávnenie **Indexovanie súborov** na ručné spustenie indexovania aj na zmenu nastavenia indexovania priečinka. Používateľ bez tohto oprávnenia môže uložiť ostatné vlastnosti priečinka a pôvodné nastavenie indexovania sa zachová (#437).
- Administrácia pri spájaní JavaScript a CSS súborov prijíma iba pomenované sady. Diagnostiku pamäte JVM môže zobraziť správca s oprávnením **Ovládací panel - Monitorovanie servera**. Stránka klonovania overuje oprávnenie na klonovanie štruktúry už pri otvorení (#437).
- WebJET ukladá exportné ZIP súbory, rozbalené importy stránok a údaje na vrátenie synchronizácie do adresára nastaveného v `syncExportStorageDir`. Importný dialóg používa v odkaze UUID. ZIP si môže opakovane stiahnuť administrátor s právom na synchronizáciu a prístupom k exportovanému priečinku. Naplánovaná úloha `AiTempFileRemover` odstraňuje hotové ZIP súbory aj rozbalené importy staršie ako 24 hodín. Pri aktualizácii [presuňte staršie zálohy](redactor/webpages/import-export.md#Úložisko-exportov-a-obnovy) (#435).
- Pri sťahovaní chráneného súboru aj zobrazení jeho náhľadu sa prístupové práva overujú podľa dekódovanej cesty k súboru. Kontrola platí aj pre priame odkazy s doménovým aliasom. Po prihlásení sa zachová pôvodný odkaz (#435).
- Pri otvorení odkazu ako `/files//cennik%2Epdf` sa vykoná presmerovanie na `/files/cennik.pdf`. Pri POST s takouto cestou WebJET vráti chybu 403, je potrebné použiť štandardné znaky v URL adrese (#435).
- Režim **Žiadna** umožňuje vlastné úpravy bez schválenia. Na čítanie histórie a rušenie plánovaných zmien mimo editovateľných priečinkov potrebuje používateľ oprávnenie **Schválenie** alebo **Schválenie - druhá úroveň** (#434).
- Grafy najnavštevovanejších stránok a SEO robotov zobrazujú údaje z rovnakých priečinkov ako príslušné tabuľky. Pri presunutej stránke sa do dennej návštevnosti započítajú len zobrazenia zaznamenané v povolených priečinkoch (#434).
- Prieskumník súborov pri mazaní priečinka overí právo zápisu do každého jeho podpriečinka aj na databázovom úložisku. Ak používateľovi niektoré právo chýba, celý priečinok zostane zachovaný (#434).
- Opravili sme chybu, ktorá pri importe stránok, konfigurácie alebo archívu súborov umožňovala spustiť na serveri kód z upraveného XML. Limit veľkosti jedného XML súboru po rozbalení (`xmlImportMaxSizeMB`, predvolene 64 MiB) platí aj pri sťahovaní zoznamov verzií a modulov (#432).
- Klasické formuláre (FormMail) - návratové presmerovanie sa riadi výhradne nastaveniami formulára v administrácii. Historické parametre `forward`, `forwardFail` a `forwardType` odoslané v URL alebo HTML formulári sa ignorujú aj pri AJAX odoslaní. Pred aktualizáciou preneste ich hodnoty do polí **Presmerovanie po vyplnení**, **Presmerovanie po chybe** a **Spôsob presmerovania**. Prázdne nastavenie už nepoužije hodnotu z odoslaného formulára.

### Výkon

- Pri importe web stránok zo ZIP archívu sa úplná obnova cache priečinkov a stránok vykoná na konci importu. Opakované požiadavky na tú istú obnovu dostanú ostatné uzly klastra iba raz (#435).

### Pre programátora

- Aktualizovali sme Apache Commons Lang z 3.19.0 na 3.22.0, ClassGraph zo 4.8.179 na 4.8.201 a Guava z 33.7.2-jre na 33.8.0-jre.
- Apache Velocity Engine sme aktualizovali z 2.4.1 na 2.5. Vo vlastných šablónach Noviniek overte najmä použitie kľúča `size` v mapách. [Velocity 2.5](https://velocity.apache.org/engine/2.5/upgrading.html) uprednostňuje metódu `Map.size()`.
- Aktualizovali sme Bouncy Castle `bcprov-jdk18on` z 1.86 na 1.87, Jackson 2 z 2.22.4 na 2.23.1 a Jackson 3 z 3.2.4 na 3.3.1.
- JAXB a nástroj XJC sme aktualizovali z 4.0.5 na 4.0.10 vrátane knižnice XSOM. Ak vlastné rozšírenia používajú XML s deklaráciou `DOCTYPE` alebo externé schémy, overte ich spracovanie podľa [zmien v JAXB 4.0.10](https://github.com/eclipse-ee4j/jaxb-ri/releases/tag/4.0.10-RI).
- Výnimku v Dependency Check pre `CVE-2026-47842` sme obmedzili na používanú verziu `spring-security-crypto` 7.1.4. [Spring uvádza opravu od verzie 7.1.1](https://spring.io/security/cve-2026-47842/).
- Zostavenie administrácie používa `@tabler/icons-webfont` 3.49.0 namiesto 3.44.0. Z jeho závislostí vypadli `svgtofont`, `cross-spawn` 7.0.6 a `tar` 7.5.21.
- Aktualizovali sme `webjet-ai` a `webjet-ai-local` z verzie 2.2.1 na 2.2.2. [Lokálne modely](redactor/ai/settings/README.md) používajú DJL 0.39.0 namiesto 0.36.0. Ak si `webjet-ai-local` pridávate do projektu samostatne, aktualizujte ho na rovnakú verziu ako `webjet-ai`.
- Dependency Check pri knižniciach `webjet-ai` a `webjet-ai-local` vo verzii 2.2.2 vynecháva falošný nález `CVE-2022-37830`. Týka sa editora médií WebJET CMS, ktorý tieto knižnice neobsahujú.
- Pre `ai.djl:api` 0.39.0 sme pridali výnimku v Dependency Check pre `CVE-2026-129266`. [AWS potvrdzuje opravu v tejto verzii](https://aws.amazon.com/security/security-bulletins/2026-183-aws/).
- [Automatizované testy](developer/testing/README.md#ako-nájsť-zaseknutý-scenár) v CI vypisujú názov scenára a pri pomalých krokoch aj súbor a riadok volania. Časové limity chránia beh testov pred zaseknutím.
- Viackrokové formuláre – opravili sme spracovanie možností z číselníka, ktorých názov obsahuje dvojbodku. Napríklad pri názve `09:00` a hodnote `AM` sa odosiela `AM` namiesto `00:AM`. Oprava mení odosielanú hodnotu aj vo vlastných šablónach možností, ktoré používajú `${value}` bez `${value-label}`. Na karte [Väzby](redactor/apps/multistep-form/README.md#väzby) nájdete polia, ktorých zobrazenie alebo povinnosť závisí od tohto výberu. Ak podmienka obsahuje pôvodnú hodnotu, v poli **Porovnávaná hodnota** znova vyberte možnosť alebo upravte text a zmenu uložte (#460).
- Verejné REST služby pri chybe vracajú JSON s poľami `code`, `message` a `correlationId`. Podľa identifikátora nájdete podrobnosti chyby v aplikačnom logu. Pri aktualizácii upravte integrácie, ktoré pri chybe očakávali prázdne telo, pole navigácie alebo samotnú hodnotu `-1` pri výpočte ceny rezervácie. Stavové kódy HTTP sa zachovávajú. [Chybové odpovede verejného REST API](custom-apps/spring/public-services.md#chybové-odpovede-verejného-rest-api)
- Verejné REST služby jadra používajú cestu `/rest/v1/`, headless služby používajú `/rest/v1/headless/`. Pri aktualizácii skontrolujte pravidlá reverzného proxy a CORS pre služby, ktoré voláte. [Verzovanie verejného REST API](custom-apps/spring/public-services.md#verzovanie-verejného-rest-api)
- V dokumentácii REST služieb pribudol [príklad čítania odoslaných formulárov cez API kľúč](custom-apps/spring/api-auth.md#čítanie-odoslaných-formulárov).
- Ak vlastné rozšírenie používalo metódy `ReservationManager.acceptReservation`, `getHashValue` alebo `sendApprovalStatusChangedEmail`, nahraďte toto volanie odkazom na `ReservationService.getAdminReservationPath(id)`. Vráti cestu k rezervácii v administrácii, kde schvaľovateľ rozhodne a WebJET odošle výsledok žiadateľovi (#442).
- **Otázky a odpovede** – pri aktualizácii na `2026.0-SNAPSHOT` upravte vlastné formuláre modulu (#443).
  - **Zadanie otázky.** Vo vlastnej kópii `qa-ask.jsp` nahraďte skryté polia `groupName` a `toEmail` poľom `qaForm`. Jeho hodnotu získate volaním `QADB.registerQuestionForm(request, groupName, toEmail)` pri vykreslení formulára. Skupinu a adresu príjemcu WebJET pri odoslaní načíta z relácie návštevníka. Po vypršaní relácie treba stránku s formulárom znova načítať. Ak chcete dostávať oznámenia o nových otázkach, vyplňte **Email pre zasielanie otázok** aj vo formulároch, ktoré doteraz používali predvolenú adresu `webform@` na vašej doméne. Pri prázdnej hodnote sa otázka uloží bez odoslania oznámenia.
  - **Odpoveď alebo zmazanie cez e-mailový odkaz.** Vlastný formulár musí odoslať požiadavku metódou `POST` s identifikátorom otázky v poli `qaId` a kódom z odkazu v poli `hash`.
- Audit - opravená chyba rovnakej hodnoty auditného záznamu pre mazanie a uzatvorenie príspevku v diskusii `FORUM_DELETE` s hodnotou `862` (#449).
- Vo vlastných rozšíreniach nahraďte volania `SyncDirAction.checkXmlForAttack()` a `XMLDecoder` typovaným čítaním. Konfiguračný export načítate cez `ExportXmlReader.readList(input, ConfDetails.class)`. Povolené typy určuje čítačka a nastavenie `XMLDecoderAllowedClasses` už nemá účinok (#432).
- Opravili sme zobrazenie formulára na rezerváciu času a zoznamu objednávok. Po aktualizácii na **Thymeleaf** `3.1.7.RELEASE` sa tieto komponenty prestali zobrazovať, pretože ich šablóny vkladali textovú hodnotu z modelu priamo do atribútu `onclick`.

  Ak sa vo vlastnej aplikácii pri vykreslení šablóny objaví chyba `Only variable expressions returning numbers or booleans are allowed in this context`, skontrolujte výrazy v `th:onclick` aj v `th:attr="onclick=…"`. Textovú hodnotu uložte do atribútu `data-*` a v obsluhe kliknutia ju prečítajte cez `this.dataset`. Ak je hodnota už v atribúte `id`, stačí použiť `this.id`.

  ```html
  <button type="button" th:attr="data-slot-id=${tableCell.id}" onclick="selectCell(this.dataset.slotId)">
      Vybrať čas
  </button>
  ```

- Audit - nastavením `auditMaxChangeLength=0` možno zaznamenať celé zmenené hodnoty polí. Pre celý vstup a odpoveď AI použite `ai_auditMaxLength=2147483647`. Pri `ai_auditMaxLength=0` sa naďalej evidujú iba údaje o úspešnom volaní a spotrebe tokenov. Limit opisu pri zápise do databázy určuje nová premenná `adminlogDescriptionMaxLength` (predvolene `60000`). [Nastavenie auditu inštrukcií a odpovedí](redactor/ai/settings/README.md#audit-inštrukcií-a-odpovedí) (#452).
- AI asistenti - po zapnutí `ai_auditFinalPrompt` nájdete v audite konkrétneho serverového volania aj inštrukcie po dosadení makier. [Ako dohľadať prompt pre konkrétnu odpoveď](redactor/ai/settings/README.md#ako-dohľadať-prompt-pre-konkrétnu-odpoveď)
- AI asistenti - nastavením `ai_blockPromptInjection=true` môžete zastaviť požiadavku s rozpoznaným pokusom o prompt injection ešte pred odoslaním do OpenAI, Gemini alebo OpenRouter. Predvolene WebJET detekciu zaznamená a požiadavku odošle. [Ochrana proti zneužitiu AI](redactor/ai/settings/README.md#ochrana-proti-zneužitiu-ai)

![meme](_media/meme/2026-53.jpg ":no-zoom")

## 2026.40

> WebJET CMS 2026.40 prináša [**novú verziu PageBuildera**](#webové-stránky) s panelom Štruktúra, prehľadnejšou knižnicou blokov a kopírovaním blokov medzi stránkami. [**Plánované publikovanie stránok aj so súbormi**](#webové-stránky) umožňuje pripraviť budúci obsah s obrázkami a dokumentmi, ktoré zostanú chránené až do termínu zverejnenia. Funkciu zapína správca.
>
> [**Viackrokové formuláre**](#formuláre) získali vylepšené nastavovanie podmienok zobrazenia a povinnosti polí, návrat na predchádzajúci krok so zachovaním vyplnených údajov, kopírovanie polí medzi formulármi a prepojenie výberových polí na číselníky.
>
> [**Novú úvodnú obrazovku**](#úvodná-obrazovka) si prispôsobíte výberom widgetov, ich veľkosťou a poradím. Potrebné údaje tak máte na jednom mieste. [**Rýchle vyhľadávanie**](#úvodná-obrazovka) dostupné v celej administrácii cez Ctrl+K / ⌘K pomôže nájsť stránky, súbory aj nastavenia.
>
> [**Sémantické vyhľadávanie**](#sémantické-vyhľadávanie) umožňuje návštevníkom nájsť stránky podľa významu otázky a voliteľne zobraziť AI odpoveď zostavenú z obsahu webu. Nový [**headless režim**](#headless-režim) sprístupňuje obsah stránok, navigáciu, novinky a výsledky vyhľadávania cez REST API pre webové aplikácie s vlastným frontendom.

!>**Pred aktualizáciou:** Preštudujte si [prelomové zmeny](#prelomové-zmeny) a požiadavky na úpravu prostredia, konfigurácie či vlastných rozšírení.

### Úvodná obrazovka

- [Úvodnú obrazovku](redactor/admin/welcome.md) sme prerobili na widgetový systém, aby ste mali údaje potrebné pri práci na jednom mieste bez prechádzania jednotlivých častí administrácie. Sami si vyberiete widgety a nastavíte zobrazované údaje, veľkosť a poradie podľa svojich potrieb (#58806).

<div class="video-container">
    <iframe width="790" height="444" src="https://www.youtube.com/embed/X2GNFn8IpCI" title="YouTube video player" frameborder="0" allow="accelerometer; autoplay; clipboard-write; encrypted-media; gyroscope; picture-in-picture" allowfullscreen></iframe>
</div>

- [Rýchle vyhľadávanie](redactor/admin/search/README.md) je dostupné z hlavičky celej administrácie tlačidlom **Hľadať…** alebo skratkou **Ctrl+K / ⌘K**. Ponúka návrhy stránok podľa názvu a URL, výsledky z obsahu stránok, súborov, používateľov, textových kľúčov a položiek menu. Vybraný výraz môžete preniesť do príslušnej sekcie s ďalšími filtrami (#348).

![](redactor/admin/search/quick-search.png)

- Nová karta [AI Čet](redactor/admin/search/README.md#ai-čet) v rýchlom vyhľadávaní umožňuje rozhovor s AI asistentom. Podporuje výber asistenta, priebežné zobrazovanie a zastavenie odpovedí, Markdown s tabuľkami a kopírovanie textu. Pri ukladaných rozhovoroch OpenAI a Gemini môžete pridávať obrázky a dokumenty pretiahnutím kamkoľvek do plochy četu, vyhľadávať v histórii a sťahovať prílohy z panela **Súbory v čete**. História a prílohy sú dostupné iba vlastníkovi rozhovoru v príslušnej doméne. Prepínanie asistentov zachová rozpísané správy aj neodoslané prílohy; okno môžete zväčšiť alebo maximalizovať. Lupa v hlavičke histórie zobrazí vyhľadávanie rozhovorov; prílohy pridáte ikonou plus. Slovenské rozhranie a dokumentácia používajú označenie „čet“ (#386).

![](redactor/ai/chat/chat-history.png)

- Panel [Čo je nové](redactor/admin/welcome.md#Čo-je-nové) dopĺňa novinky nainštalovanej verzie o videá a príspevky z YouTube a Facebooku WebJET CMS. Štítok **Nové** sa po rozbalení panela skryje a znova upozorní na nový obsah (#358).

### Prihlasovanie a ochrana účtu

- [Používateľské menu v hlavičke](redactor/admin/README.md#používateľské-menu) zobrazuje údaje účtu, počet aktívnych relácií a stav dvojstupňového overovania. Položka **Aktívne prihlásenia** otvorí správu vlastných prihlásení z ktorejkoľvek stránky administrácie. Dokumentácia obsahuje aktuálny screenshot a opis všetkých položiek menu (#351).

- WebJET CMS po novom [eviduje prehliadače, z ktorých sa prihlasujete](redactor/admin/logon.md#prihlásenie-z-nového-zariadenia). Prihlásenie z nového prehliadača zobrazí upozornenie na úvodnej obrazovke a odošle email, aby ste mohli rozpoznať cudzie prihlásenie do svojho účtu. Vlastné zariadenie potvrdíte emailovým odkazom alebo jednorazovým kódom cez **Bol som to ja** (#340).

![Prehľad zariadení účtu na karte Moje zariadenia](redactor/admin/device-my-devices.png)

- Ak prihlásenie nepoznáte, môžete [zablokovať zariadenie a ukončiť jeho aktívne prihlásenia](redactor/admin/welcome.md#ak-prihlásenie-nepoznáte). Pri ďalšom prihlásení zo zablokovaného prehliadača sa po zadaní správneho mena a hesla zobrazí **Overenie zablokovaného zariadenia**. Na odblokovanie a vstup do administrácie treba zadať šesťmiestny kód z emailu účtu; pri zapnutom 2FA sa toto overenie vykoná až po kóde z autentifikačnej aplikácie. Podrobný postup je v [návode na prihlásenie](redactor/admin/logon.md#overenie-zablokovaného-zariadenia) (#340).

![Overenie zablokovaného zariadenia pred vstupom do administrácie](redactor/admin/logon-device-verification.png)

<div class="video-container">
    <iframe width="790" height="444" src="https://www.youtube.com/embed/GgSgLLz7Nus" title="Neznáme prihlásenie do WebJET CMS? Ako skontrolovať a zabezpečiť účet" frameborder="0" allow="accelerometer; autoplay; clipboard-write; encrypted-media; gyroscope; picture-in-picture" allowfullscreen></iframe>
</div>

- Špecifické prihlásenia cez `doFilterLogon` a `wjlogontoken` odmietnu zablokovaný prehliadač bez emailovej výzvy. Na odblokovanie treba použiť bežný prihlasovací formulár v tom istom prehliadači (#340).

Sledovanie zariadení sa dá vypnúť nastavením konfiguračnej premennej `adminNewDeviceDetectionEnabled` na false. Pri prihlásení sa aj zisťuje [približná poloha](admin/setup/configuration/dashboard.md#orientačná-poloha-prihlásenia) podľa IP adresy, vypnúť sa dá nastavením `adminLoginLocationApiKey` na hodnotu `DISABLED`.

### Webové stránky

- Štatistika - obnovená [Mapa kliknutí](redactor/apps/stat/heat-map.md) s podporou rôznych šírok okna, pevných kontajnerov a náhľadom historických verzií stránky. Meranie sa zapína v šablóne alebo skupine šablón a rešpektuje súhlas so štatistickými cookies (#318).
- Editor stránok - nová ponuka [Štýly](redactor/webpages/working-in-editor/README.md#práca-so-štýlmi-a-formátovanie-textu). Zobrazuje aktívne štýly s možnosťou ich odobratia a umožňuje vybrať upravovaný odsek, stĺpec či celú sekciu. Pre správnu funkčnosť je potrebné mať správne nastavené [CSS selektory](frontend/page-builder/blocks.md#selektory-štruktúry) a vytvorené [doplnkové komentáre](frontend/examples/template-bare/README.md#vyhľadávanie-a-skupiny-štýlov) v CSS súbore web stránky. (#356).

<div class="video-container">
    <iframe width="790" height="444" src="https://www.youtube.com/embed/IomtyBHpx64" title="YouTube video player" frameborder="0" allow="accelerometer; autoplay; clipboard-write; encrypted-media; gyroscope; picture-in-picture" allowfullscreen></iframe>
</div>

- Kôš webových stránok - pridané [automatické mazanie starých stránok a priečinkov](redactor/apps/gdpr/data-deleting.md) z koša podľa nastaveného retenčného obdobia. Pridaná možnosť mazania stránok a priečinkov v koši aj v sekcii [Mazanie dát](sysadmin/data-deleting/README.md) podľa zvoleného rozsahu dátumov. Zjednotená logika výpočtu počtu a mazania, opravené trvalé odstránenie priečinka koša a prázdnych priečinkov (#271).

![](sysadmin/data-deleting/database-delete.png)

- Presmerovania - presmerovania vytvorené používateľom sú odlíšené od automatických (označené sivým pozadím) a je možné ich samostatne [filtrovať v zozname presmerovaní](redactor/webpages/redirects/README.md#automatické-a-používateľom-vytvorené-presmerovania) (#58625).

![](redactor/webpages/redirects/redirect-path.png)

- SEO - pridané samostatné nastavenie **Nasledovanie odkazov vyhľadávačmi** s možnosťami **Podľa nastavenia Prehľadávať**, **Povoliť nasledovanie odkazov** (`follow`) a **Zakázať nasledovanie odkazov** (`nofollow`). HTTP hlavička `X-Robots-Tag` a Ninja `${ninja.page.robots}` používajú rovnakú logiku: pri indexovaní bez obmedzení vrátia `all`, inak kombináciu direktív `noindex` a `nofollow` podľa nastavenia stránky. Viac v [dokumentácii Ninja](frontend/ninja-starter-kit/ninja-jv/page/README.md#nastavenie-indexovania-string) (#OSK563).
- SEO - v [skupinách šablón](frontend/templates/template-groups.md#karta-seo) je možné nastaviť predvolený SEO opis, obrázok a alternatívny text obrázka. Objekt Ninja `Page` ich použije, ak stránka nemá zadané vlastné hodnoty; pribudla aj hodnota `${ninja.page.seoImageAlt}` pre `og:image:alt` (#OSK593).

![](frontend/templates/temps-groups-edit-seo.png)

- Ninja - doplnené [generovanie rozmerov](frontend/ninja-starter-kit/ninja-bp/README.md) SEO obrázka `og:image:width` a `og:image:height` (#OSK563).
- Šablóny - pridaná možnosť nastaviť presun `<style>` a `<link rel="stylesheet">` značiek z tela stránky do `<head>` cez [voľbu v šablóne](frontend/templates/templates.md) s podporou globálnej konfiguračnej premennej `showDocMoveStyleToHead`. Bloky v IE podmienkach, `noscript` a `script` zostávajú na mieste (#231).

![](frontend/templates/templates-edit-advanced.png)

- V dialógu vkladania obrázkov pridaná karta **Miniatúra** pre nastavenie parametrov [generovania zmenšených obrázkov](redactor/webpages/working-in-editor/README.md#karta-miniatúra) `thumbnail`. Podporovaný je voľný režim nastavenia rozmerov, ale aj režim [presne definovaných rozmerov](frontend/thumb-servlet/README.md#obmedzenia) výberom z možností (#58317,#58758).
- Výber rozmeru zobrazuje názov režimu aj číslo `ip`. Režimy `learn/check/allow` ponúkajú aj vlastný rozmer, `strict` vyžaduje povolenú kombináciu a pri `deny` je karta skrytá. Existujúca nepovolená miniatúra sa v režime `strict` označí a vyžaduje výber náhrady (#353).

![](redactor/webpages/working-in-editor/image_dialog-thumb.png)

- V dialógu vkladania odkazu pridaná karta [Manažér dokumentov](redactor/files/file-archive/README.md) pre jednoduché vkladanie odkazov na súbory v manažérovi dokumentov, nahrávanie nových súborov a ich správu. Viac sa dozviete v časti [Odkazy na súbory a nahrávanie súborov](redactor/webpages/working-in-editor/README.md#odkazy-na-súbory-a-nahrávanie-súborov) (#58593).

![](redactor/webpages/working-in-editor/link_dialog-file-archive.png)

- Súbory Manažéra dokumentov v priečinku `/files/archiv` sú v dialógoch vkladania odkazu a obrázka dostupné iba na zobrazenie a výber. Nahrávanie, premenovanie, mazanie a ostatné úpravy je možné vykonať len cez [Manažér dokumentov](redactor/files/file-archive/README.md) (#298,#313,#317).

![](redactor/webpages/working-in-editor/link_dialog-read-only-archive.png)

- [Fotobanka](redactor/webpages/working-in-editor/README.md#karta-fotobanka) - pri sťahovaní obrázka z fotobanky je možné nastaviť názov súboru. Názov sa automaticky predvyplní a očistí, prípona sa určí podľa zdrojového obrázka a existujúci súbor sa neprepíše. Pridaná aj podpora výberu typu a kategórie obrázku a možnosť hľadať video súbory (#58645).

![](redactor/webpages/working-in-editor/image_dialog-pixabay.png)

- Page Builder - elementy označené CSS triedou [`pb-duplicable`](frontend/page-builder/settings.md#duplikovateľný-element-oranžová-farba) je možné v rámci rovnakého rodiča presúvať, duplikovať a zmazať. Vlastné alebo viaceré selektory je možné nastaviť cez `pbCustomSettings` (#58750).
- Page Builder - pridaná možnosť vytvoriť [div.pb-section](frontend/page-builder/settings.md), ktorý získa bežné ovládanie sekcie. Naviac aplikácie `!INCLUDE(...)!` vložené priamo v sekcii, alebo kontajnery, zobrazujú náhľad aj napriek tomu, že sú vložené mimo bežného stĺpca (#osk711).
- Page Builder - upravené [ovládanie editora](redactor/webpages/pagebuilder.md). Pridaná pevná horná lišta s cestou k vybranému bloku, panel **Štruktúra**, rýchle akcie a režim vkladania sekcií, kontajnerov a stĺpcov priamo do stránky. Rámiky je možné skryť alebo zobraziť pre celú hierarchiu bloku. Knižnica blokov má kompaktné okno s náhľadmi, kategóriami a kombinovaným vyhľadávaním so štítkami. Nastavenie štýlu používa rozbaľovacie skupiny vlastností a označuje práve upravovaný blok (#308).

<div class="video-container">
    <iframe width="790" height="444" src="https://www.youtube.com/embed/B_m_vPPel80" title="YouTube video player" frameborder="0" allow="accelerometer; autoplay; clipboard-write; encrypted-media; gyroscope; picture-in-picture" allowfullscreen></iframe>
</div>

- Page Builder - zlepšená detekcia zmien v HTML kóde stránky, aby sa nezobrazilo hlásenie "V editore pravdepodobne máte neuložený text" aj keď ste reálne žiaden text v stránke nezmenili (#317).
- Page Builder - opravené ukladanie stránok s neúplnou HTML štruktúrou a neplatnými odkazmi na staršie inštancie editora. Obsah takýchto prvkov sa zachová spolu s aktuálnymi úpravami ostatných blokov (#400).
- [Page Builder](redactor/webpages/pagebuilder.md) - po kliknutí na + v žltej čiare v okne **Vložiť blok** na karte **Základné** pribudli možnosti **Obrázok** a **Aplikácia**. Otvoria príslušný dialóg editora a umožnia vložiť obsah na zvolené miesto (#339).
- Page Builder - pridané [kopírovanie blokov medzi stránkami](redactor/webpages/pagebuilder.md#kopírovanie-blokov-medzi-stránkami). Voľby **Skopírovať** a **Vložiť** prenášajú sekcie, kontajnery a stĺpce aj s obsahom a vlastnými štýlmi. Editor ponúkne iba miesta vhodné pre typ bloku. Schránka má platnosť 30 minút od skopírovania (#353).
- Šablóny - na karte Pokročilé môžete nastaviť [odstraňovanie spojok z URL stránky](frontend/templates/templates.md#karta-pokročilé): podľa `urlRemoveSpojky`, vždy odstrániť alebo ponechať. Blog tak môže ponechať spojky aj pri zapnutom odstraňovaní pre zvyšok webu (#353).
- Zmena URL priečinka s aplikovaním na podpriečinky a podstránky aktualizuje aj nezobrazované stránky, naplánované verzie, verzie čakajúce na schválenie a poslednú pracovnú verziu. Zachováva ich obsah, stav a termín publikovania; naplánované publikovanie už nevráti pôvodnú URL (#353).
- SEO - nastavenie **Prehľadávať** ponúka samostatné voľby povoliť (`index`) a zakázať (`noindex`). Sekcia **HTTP hlavičky** na karte Základné zobrazuje aktuálny náhľad `X-Robots-Tag`, `Referrer-Policy` a pri nastavenom presmerovaní aj `Location` podľa neuložených nastavení stránky a konfigurácie servera (#353).
- História - používatelia s oprávnením **Čistenie databázy** môžu [mazať historické verzie](redactor/webpages/history.md) priamo v editore stránky, aj hromadným výberom. Aktuálne publikovaná verzia a verzie čakajúce na schválenie sú chránené. Bez tohto oprávnenia zostáva dostupné rušenie budúceho naplánovaného publikovania (#353).
- Plánované publikovanie - pri zapnutí `plannedPublishingEnabled` možno pripraviť budúcu verziu stránky s chránenými obrázkami, dokumentmi a samostatnou sadou médií [postup a podmienky nasadenia](redactor/webpages/planned-publishing.md) (#362).

<div class="video-container">
    <iframe width="790" height="444" src="https://www.youtube.com/embed/z3QGUdDG2pk" title="YouTube video player" frameborder="0" allow="accelerometer; autoplay; clipboard-write; encrypted-media; gyroscope; picture-in-picture" allowfullscreen></iframe>
</div>

- Webové stránky - nové menu [Ďalšie akcie](redactor/webpages/README.md#ďalšie-akcie-a-hromadná-zmena-skupín) v pravej časti nástrojovej lišty obsahuje hromadné pridanie a odobratie značky aj skupiny používateľov bez prepísania ostatných skupín. Skupiny práv a e-mailové skupiny sa vyberajú spoločne. Presunuli sme doň aj kontrolu odkazov, štatistiku stránky, uloženie ako AB test a Import/Export (#368).

![Ponuka Ďalšie akcie v zozname webových stránok](redactor/webpages/more-actions.png)

- Webové stránky - [predvolené nastavenie stromu](redactor/webpages/README.md#predvolené-nastavenie-pre-používateľov) pre nového používateľa je možné nastaviť cez konfiguračnú premennú `webpagesTreeDefaultSettings` (#368).
- Editor stránok - v úzkom okne sa skupiny nástrojov presunú do [panela Ďalšie nástroje](redactor/webpages/working-in-editor/README.md#panel-nástrojov-v-úzkom-okne). Lišta sa nezalamuje do ďalšieho pásu a neprekrýva prepínač editora a rozmerov. Tlačidlo s tromi bodkami je priamo za poslednou skupinou ikon a má bublinovú nápovedu. Rovnaké ovládanie funguje v Štandardnom editore aj v Page Builderi (#372).

![Panel Ďalšie nástroje v mobilnom náhľade Page Buildera](redactor/webpages/working-in-editor/toolbar-overflow.png)

- Page Builder - dialógy, ktoré sa nezmestia do šírky náhľadu, sa automaticky rozšíria na veľkosť okna prehliadača. Po potvrdení alebo zatvorení sa obnoví pôvodná šírka náhľadu a posun stránky. Ovládacie prvky Page Buildera používajú jazyk administrácie (#372).
- Obrázky - pridaná podpora obrázkov a animácií vo [formáte AVIF](frontend/thumb-servlet/README.md#obrázky-avif). Serverové úpravy, vodotlač a miniatúry cez `/thumb` zachovávajú snímky, priehľadnosť a časovanie animácie. Spracovanie vyžaduje `ImageMagick` 7.1.2-34 alebo novší s `libheif` 1.22.0 alebo novším. Editor obrázkov ukladá statický obrázok (#371).

- Zrkadlenie štruktúry - pred zmazaním stránky alebo priečinka sa zobrazí [zoznam zrkadlených položiek](redactor/webpages/README.md#zmazanie-zrkadlených-stránok-a-priečinkov), ktoré sa tiež zmažú.

![](redactor/webpages/mirroring/delete-groups.png)

- Zrkadlenie štruktúry - voľba **Zobraziť zrkadlenie** v nastavení zobrazenia stromovej štruktúry pridáva do stromu [odkazy na jazykové verzie](redactor/webpages/README.md#prechod-medzi-zrkadlenými-priečinkami) a [upozornenia na chybné mapovania](redactor/webpages/mirroring/groups.md#upozornenia-v-stromovej-štruktúre) (#370).

![](redactor/webpages/mirroring/tree-navigation.png)

- AI Čet pri poli - pridaná ukladaná história filtrovaná podľa rovnakého poľa a záznamu. Starší rozhovor môžete vyhľadať, otvoriť a pokračovať v ňom aj po zatvorení editora; odpovede zostávajú dostupné na vloženie do poľa.
- AI Čet pri poli a v editore stránky - pridané nahrávanie obrázkov a dokumentov pre asistentov s podporou histórie. Súbory môžete vybrať ikonou plus, pretiahnuť do správy alebo vložiť obrázok zo schránky - asistent ich spracuje spolu s obsahom stránky (#386).

<div class="video-container">
    <iframe width="790" height="444" src="https://www.youtube.com/embed/60TS777DwrI" title="Ako vytvoriť pozvánku na web z PDF pomocou AI | WebJET CMS" frameborder="0" allow="accelerometer; autoplay; clipboard-write; encrypted-media; gyroscope; picture-in-picture" allowfullscreen></iframe>
</div>

![](redactor/ai/datatables/pb-chat-preview.png)

### Headless režim

Pridaná [podpora headless režimu](frontend/headless/README.md), v ktorom WebJET CMS slúži čisto ako `backend` CMS. Cez REST API sú dostupné obsah stránok, navigácia, novinky a výsledky vyhľadávania. Frontend aplikácia (napr. Astro, Next.js, Vue, React alebo akýkoľvek HTTP klient) si dáta stiahne a zobrazuje ich podľa vlastných šablón (#258).

![](frontend/headless/home.png)

V jednom WebJET CMS v môžete mať viacero (desiatky) domén a následne mať menšie web stránky vytvorené v rôznych technológiách, ktoré konzumujú a zobrazujú obsah z CMS systému. Podporované je aj vkladanie štandardný aplikácií ako foto galéria, formuláre, GDPR cookies a podobne.

![](frontend/headless/gallery.png)

- Presmerovania - pridané [čistenie a optimalizácia presmerovaní](redactor/webpages/redirects/README.md#čistenie-presmerovaní) s náhľadom zmien pred vykonaním. Čistenie odstraňuje staré, duplicitné a cyklické presmerovania a skracuje reťazce presmerovaní (#58629).

![](redactor/webpages/redirects/redirect-cleaning-analyzed.png)

### Formuláre

- Viackrokové formuláre - v editore každej položky pribudlo za názvom poľa voliteľné pole **Nápoveda**. Podporuje viacriadkový formátovaný text a rozsiahlejší HTML obsah. Zobrazuje sa za názvom poľa vo formulári cez značku `${hint}` a prenáša sa aj pri kopírovaní položky (#396).
- Formulár ľahko a viackrokové formuláre - jednoriadkový editor názvu poľa a vysvetlivky nepovoľuje nadpisy, zoznamy ani zalomenia riadkov. Vložený text a HTML sa prevedú na jeden riadok so zachovaním zvýraznenia, farieb a odkazov (#396).
- Nastavenia formulárov - pridaná karta **Voliteľné polia** s poľami A–F. Polia sú dostupné aj v editore aplikácie Formulár ľahko a cez `FormSettingsEntity`. V HTML prekladových kľúčov možno použiť [značky `${settings.*}`](redactor/apps/formsimple/README.md#polia-z-nastavení-formuláru) pre A–F, emailové nastavenia, presmerovania, limity súborov a vzhľad. Podporuje ich aj náhľad a emailová podoba viackrokových formulárov. A–F aj text pred a za emailom umožňujú HTML (#364).
- Viackrokové formuláre - pridaná možnosť upraviť [HTML tlačidla na predchádzajúci krok](redactor/apps/formsimple/README.md#html-kód-tlačidiel) cez prekladový kľúč `components.multistep.form.back_button` (#osk782).
- Viackrokové formuláre - po neúspešnom prechode na ďalší krok alebo odoslaní sa stránka posunie na prvé viditeľné chybové hlásenie aj pri opakovanom pokuse (#58794).
- Formuláre - validácia nahraných súborov rozlišuje nepovolený znak v názve a nepovolenú príponu. Chyba názvu uvedie konkrétny zakázaný znak alebo reťazec. Názvy súborov v chybových hláseniach sa zobrazujú ako text, aby sa prípadné HTML značky v názve nevykonali (#58794).
- Viackrokové formuláre - pri [návrate na predchádzajúci krok](redactor/apps/multistep-form/README.md#návrat-na-predchádzajúci-krok) sa zachovajú rozpracované hodnoty aj dokončené nahrávania (#58794).
- Viackrokové formuláre - pridaná predvolene zapnutá [validácia pri opustení poľa](redactor/apps/multistep-form/README.md#validácia-pri-opustení-poľa). Vypnete ju nastavením konfiguračnej premennej `multistepform_validateOnBlur` na `false` (#58794).
- [Formuláre](redactor/apps/form/README.md#možné-konfiguračné-premenné) - klasické aj viackrokové formuláre rešpektujú `sendMailSaveEmail` a ukladajú emaily ako súbory `.eml` do `sendMailSaveEmailPath` namiesto SMTP odoslania. Ak sa zápis nepodarí, formulár oznámi chybu.
- Viackrokové formuláre - pridaný [návrat na predchádzajúci krok](redactor/apps/multistep-form/README.md#návrat-na-predchádzajúci-krok) s obnovením uložených hodnôt a súborov a [výber CSS šablóny](redactor/apps/multistep-form/README.md#css-šablóny) pre každú vloženú inštanciu a náhľad v administrácii (#58742).

<div class="video-container">
    <iframe width="790" height="444" src="https://www.youtube.com/embed/5ooxA3JVWc0" title="YouTube video player" frameborder="0" allow="accelerometer; autoplay; clipboard-write; encrypted-media; gyroscope; picture-in-picture" allowfullscreen></iframe>
</div>

- Viackrokové formuláre - opravené vyhodnocovanie podmienok po odškrtnutí políčka pri návrate na predchádzajúci krok. Skryté alebo už nepovinné pole nezablokuje pokračovanie kvôli pôvodne uloženej hodnote (#58742).
- [Štatistiky viackrokových formulárov](redactor/apps/multistep-form/stat.md) boli rozšírené o dátumový filter a pokročilé metriky zobrazení/pokusov/jazykov etc. (#58509).

![](redactor/apps/multistep-form/stat-section-advanced.png)

- Viackrokové formuláre - [prázdna možnosť](redactor/apps/multistep-form/README.md#prázdna-možnosť) v skupine výberových polí zobrazuje nastaviteľný text **Bez zvolenej možnosti** (#381).
- Do viackrokových formulárov pridaná možnosť jednoducho nastavovať výberové polia a skupiny zaškrtávacích / výberových polí (#58517).

![](redactor/apps/multistep-form/form-item-editor-advanced.png)

- Do viackrokových formulárov pridaná možnosť prepojenia výberového poľa a skupiny zaškrtávacích / výberových polí na číselník (#58517).

![](redactor/apps/multistep-form/form-item-editor-advanced-enum.png)

- Pridaná možnosť vo formulári nastaviť maximálnu kombinovaná veľkosť súboru, pôvodne sa dala nastavovať len veľkosť pre súbor, ak formulár obsahuje viac súborov je možné nastaviť maximálnu veľkosť pre všetky súbory spoločne (#58517).
- [Viackrokové formuláre](redactor/apps/multistep-form/README.md) - pridané duplikovanie celého formulára vrátane nastavení, krokov a položiek. Editor položiek zobrazuje ich automaticky vytvorený identifikátor a podporuje vlastnú chybovú správu, orezanie medzier, prázdnu možnosť vo výberovom zozname a nový typ poľa automatické dopĺňanie s vyhľadávaním bez rozlíšenia diakritiky (#osk573).
- [Viackrokové formuláre](redactor/apps/multistep-form/README.md) - do úvodného textu kroku a [stránky s verziou pre email](redactor/apps/form/README.md#karta---nastavenia) je možné vložiť hodnoty položiek pomocou značiek. Opravené bolo rozpoznávanie polí mena a emailu podľa začiatku identifikátora, spracovanie jazyka, reCAPTCHA v3, nezávislé vloženie viacerých inštancií formulára na jednu stránku a vymazanie všetkých odpovedí bez odstránenia definície formulára (#osk573).
- [Viackrokové formuláre](redactor/apps/multistep-form/README.md) - pridaná možnosť zadať vlastnú chybovú správu a orezať medzery na začiatku a konci textu zadaného návštevníkom (#osk573).
- Formulár ľahko a viackrokové formuláre - [vlastný HTML kód tooltipu](redactor/apps/formsimple/README.md#vlastný-html-kód-tooltipu) v prekladovom kľúči `components.formsimple.tooltipCode` podporuje značky s identifikátormi poľa, položky a kroku vrátane unikátneho `${tooltipId}`. Ovládací prvok je tak možné pomocou `aria-describedby` jednoznačne prepojiť s obsahom tooltipu aj pri opakovanom vložení formulára na stránku. Viackrokový formulár po každom zobrazení kroku publikuje na objekte `window` [udalosť `WJ.multistepForm.stepShown`](redactor/apps/multistep-form/README.md#javascript-udalosť-po-zobrazení-kroku) s odkazmi na jeho HTML elementy a identifikátormi formulára a kroku (#306).
- Formulár ľahko a viackrokové formuláre - predvolený tooltip je po novom dostupný myšou aj klávesnicou, poskytuje stabilný kontextový názov a opis, zostáva zobrazený pri presune kurzora na jeho obsah a je možné ho zatvoriť klávesom `Escape` (#306).
- Viackrokové formuláre - pridané [kopírovanie polí medzi formulármi a krokmi](redactor/apps/multistep-form/README.md#kopírovanie-polí-medzi-formulármi). Vloženie otvorí editor s uloženými nastaveniami poľa; podmienky zobrazenia a povinnosti sa neprenášajú. Interná schránka funguje medzi kartami prehliadača a umožňuje opakované vloženie počas 30 minút (#58826).
- Viackrokové formuláre - pridaná možnosť [Zobraziť obsah bez presmerovania](redactor/apps/form/README.md#karta---nastavenia). Prepínač  použije webovú stránku z poľa **Presmerovanie po vyplnení** a po úspešnom odoslaní nahradí prednastavenu hlášku jej obsahom bez zmeny URL adresy. Ak návštevník nemá oprávnenie na zobrazenie webovej stránky, zobrazí sa prednastavená hláška o úspešnom odoslaní (#58826).
- Viackrokové formuláre - nová karta [Väzby](redactor/apps/multistep-form/README.md#väzby) v editore poľa zobrazuje samostatné zoznamy polí, ktoré jeho hodnotu používajú v podmienkach zobrazenia a povinnosti (#377).

![](redactor/apps/multistep-form/tab-relations.png)

- Viackrokové formuláre - pri nastavovaní podmienok zobrazenia a povinnosti sa porovnávaná hodnota pre výberové polia vyberá z ich možností vrátane číselníkov a spoločných rádiových skupín. Nie je potrebné zadávať hodnoty ručne (#391).

<div class="video-container">
    <iframe width="790" height="444" src="https://www.youtube.com/embed/rsLmwmGuP8k" title="Formulár, ktorý sa prispôsobí odpovediam návštevníka | WebJET CMS" frameborder="0" allow="accelerometer; autoplay; clipboard-write; encrypted-media; gyroscope; picture-in-picture" allowfullscreen></iframe>
</div>

- Viackrokové formuláre - výber **Krok formuláru** v editore položky zobrazuje aktuálne číslo kroku aj po zmene poradia krokov potiahnutím myšou (#392).
- Regulárne výrazy - zoznam zobrazuje preložený názov podľa jazyka administrácie a pôvodný názov označuje ako **Prekladový kľúč**. Výber **Povolená hodnota** vo viackrokových formulároch používa formát **kód - názov** (#387).
- Viackrokové formuláre - opravený preklep v prekladových kľúčoch z `components.mustistep.*` na `components.multistep.*` (#378).
- Viackrokové formuláre - pomocné zápisy štatistiky na [verejnom uzle clustra s obmedzenými databázovými právami](install/config/ro-user.md#viackrokové-formuláre) už neblokujú zobrazenie, validáciu ani odoslanie formulára. Pri chybe sa návštevníkovi zobrazí názov aplikácie namiesto názvu Java triedy (#384).
- Odložené odosielanie emailov - zväčšený stĺpec `emails.message` na `LONGTEXT` v MySQL/MariaDB, aby uloženie veľkého HTML emailu nezlyhalo. Doplnený [návod na menšie CSS pre email a PDF](redactor/apps/form/README.md#css-štýly-pre-email-a-pdf) (#374).

### Sémantické vyhľadávanie

- Pridaná podpora **MariaDB Vector** ako alternatívy k `PostgreSQL/pgvector` pre sémantické a hybridné vyhľadávanie aj RAG odpovede. Minimálna podporovaná verzia je **MariaDB 11.8 LTS**, odporúčame **11.8.9 alebo novšiu opravnú verziu**.Verzia od **12.3 LTS** obsahuje zrýchlenie vyhľadávania. Minimálne a odporúčané verzie PostgreSQL, pgvector a MariaDB aj ich výhody sú v [prehľade databázových požiadaviek](custom-apps/apps/rag/semantic-search/README.md#podporované-databázy-a-verzie) (#232).
- Nedostupná samostatná RAG databáza už neblokuje štart CMS. RAG perzistencia sa inicializuje až pri prvom použití a po neúspešnom pripojení umožňuje ďalší pokus bez reštartu CMS (#232).

- Pridaná podpora [sémantického vyhľadávania](redactor/apps/semantic-search/README.md) postaveného na technológii vektorovej databázy `pgvector` a `OpenAI embeddings`. Umožňuje návštevníkom nájsť relevantné stránky na základe **významu otázky**, nielen zhody kľúčových slov (#211).
- Doplnený hybridný režim sémantického vyhľadávania a voliteľná RAG odpoveď z indexovaného obsahu. Aplikácia **Vyhľadávanie** má nové nastavenia pre typ vyhľadávania, hybridné správanie, výber AI asistenta a limity kontextu odpovede (#58521).

<div class="video-container">
    <iframe width="790" height="444" src="https://www.youtube.com/embed/KL28HZHyCSQ" title="Ako funguje sémantické vyhľadávanie s AI odpoveďou | WebJET CMS" frameborder="0" allow="accelerometer; autoplay; clipboard-write; encrypted-media; gyroscope; picture-in-picture" allowfullscreen></iframe>
</div>

![](redactor/apps/semantic-search/rag-result.png)

- Embedding indexovanie a vyhľadávanie používa poskytovateľa a model nastavený v systémovom AI asistentovi. Indexy rôznych poskytovateľov a modelov môžu existovať súčasne; stránka **Sémantický index** zobrazuje aktuálne nastavenie a pri opätovnom indexovaní zachová ostatné kombinácie. Jadro embedding požiadaviek, odpovedí a komunikácie s poskytovateľmi bolo vyčlenené do knižnice `webjet-ai`; WebJET CMS naďalej zabezpečuje výber asistenta, indexovanie a uloženie vektorov (#58694).
- AI asistenti a **sémantické vyhľadávanie** - pridaná podpora [lokálnych modelov](redactor/ai/settings/README.md#lokálne-modely) na generovanie textu, preklad a tvorbu embeddingov priamo na serveri bez odosielania obsahu externej AI službe. Tieto modely je možné **spustiť na bežnom hardvéri** (CPU), **nevyžadujú špeciálne grafické karty** (#58561).
- Sémantické vyhľadávanie - lokálny [reranking výsledkov](custom-apps/apps/rag/semantic-search/README.md#reranking-výsledkov) zlepšuje poradie výsledkov aj výber RAG kontextu podľa textovej zhody s otázkou. Nevyžaduje ďalšie AI volanie ani opätovné indexovanie (#58778).
- Sémantické vyhľadávanie - textové chunky majú maximum o 50 % vyššie než cieľová veľkosť (predvolene `1500` znakov). Markdown zachováva celé sekcie a bloky, ktoré sa zmestia do maxima, a spája krátke sekcie so spoločným kontextom nadpisov. Väčší obsah sa rozdelí podľa viet a slov. Zmeny sa použijú po opätovnom indexovaní. Viac v [popise indexovania](custom-apps/apps/rag/semantic-search/README.md#1-indexovanie) (#58778).
- Sémantické vyhľadávanie - pridaná [podpora Markdown dokumentácie](custom-apps/apps/rag/markdown-search.md) z webových aj lokálnych priečinkov (`file:`), plánovaná indexácia zmien, vyhľadávanie Docsify podľa jazyka a adresára a voliteľná RAG odpoveď. Nová karta **Markdown dokumenty** umožňuje indexáciu a odstránenie cez stromový výber priečinka. Jazyk sa odvodzuje z cesty súboru. Index je spoločný pre všetky domény; AI asistenti a spotreba patria doméne vykonávanej operácie. Vyhľadávanie rešpektuje limity ochrany pred SPAMom ešte pred volaním AI a pri ich prekročení zobrazí správu. Nastavenie aliasu `file:/docs`, parametre úlohy `koreň|doména` a migrácia starších indexov sú opísané v návode (#58778).

### Aplikácie

- AI asistenti - nová karta [Limity tokenov](redactor/ai/settings/README.md#karta---limity-tokenov) umožňuje obmedziť spotrebu asistenta a zobraziť jej vývoj za posledných 14 dní. Na zadaný notifikačný e-mail sa odošlú upozornenia pri dosiahnutí 75 % a 100 % limitu. Po dosiahnutí limitu sa ďalšie požiadavky zablokujú. Spotrebu možno vynulovať ručne pre vybraných asistentov alebo aktuálnu doménu, prípadne pravidelne pre všetky domény úlohou `AiTokenUsageReset`, ktorá sa predvolene spúšťa každý deň o polnoci (#400).
- AI asistenti - opravené spracovanie priebežných textových odpovedí vrátane Gemini. Počet tokenov a chybové správy sa správne spracujú aj pri rozdelení alebo spojení sieťových blokov; technické údaje sa nevkladajú do generovaného textu. Prerušená odpoveď sa už neoznačí ako úspešne dokončená.
- Číselníky - výber a správa typov sa presunuli do stromu v ľavom paneli s vyhľadávaním. Viac v [dokumentácii Číselníkov](redactor/apps/enumeration/README.md) (#58786).
- Blog - výber a pridávanie sekcií sú dostupné v strome v ľavom paneli s vyhľadávaním. Viac v [dokumentácii Blogu](redactor/apps/blog/README.md) (#58786).
- Novinky - výber priečinka sa presunul do stromu v ľavom paneli s vyhľadávaním, dostupného aj v editore aplikácie. Automatické hľadanie priečinkov vynecháva korene blogerov aj ich podpriečinky. Viac v [dokumentácii Noviniek](redactor/apps/news/README.md) (#58786).
- Elektronický obchod - pridané voliteľné [zaokrúhľovanie cien](redactor/apps/basket/rounding.md), aby sa košík počítal zo zobrazenej ceny za kus. Počet desatinných miest určuje `currencyFormat`; šablóny so značkou `iway:curr` prevezmú nové formátovanie automaticky (#316).
- Číselníky - pre pomenované reťazcové polia je možné v novej karte [Typy reťazcových polí](redactor/apps/enumeration/README.md#karta-typy-reťazcových-polí) nastaviť typ poľa, možnosti výberu, povinnosť, pomocný text a obmedzenia dĺžky rovnako ako pri voliteľných poliach. Ponuka a názvy konfigurácií vychádzajú z poslednej uloženej verzie typu číselníka. Nepomenované polia zostávajú skryté, nevyhodnocujú sa ako povinné a polia bez špecifickej konfigurácie sa zobrazia ako bežný text. Staršie vlastné Excel šablóny a integrácie REST API je potrebné upraviť z atribútov `string1` až `string12` na `fieldA` až `fieldL` (#58641).

![](redactor/apps/enumeration/editor_stringFieldTypes.png)

- Elektronický obchod - pridaná aplikácia [Štatistiky](redactor/apps/eshop/stats/README.md) so súhrnnými ukazovateľmi, filtrovaním podľa stavu, meny a obdobia a grafmi tržieb, produktov, kategórií, spôsobov doručenia a platobných metód (#58065).

![](redactor/apps/eshop/stats/stats.png)

- Pridaná nová aplikácia [Presmerovanie podľa jazyka](redactor/apps/language-redirect/README.md) na automatické presmerovanie návštevníkov na jazykovú verziu stránky podľa detekcie jazyka z HTTP hlavičky `Accept-Language`. Podporuje až 8 priradení jazykov na URL adresy, rešpektovanie jazykového cookie a možnosť presmerovania len na koreňovej URL (#58497).

![](redactor/apps/language-redirect/editor-basic.png)

- Rezervácie - aplikácie **Rezervácia času** a **Rezervácia dní** majú zjednotený vizuálny štýl podľa kalendára `Vanilla Calendar`, upravené kontrastné farby buniek podľa `WCAG`, oddelené vizuálne CSS štýly do samostatných súborov a **Rezervácia času** zobrazuje v hodinových bunkách skutočnú cenu podľa cenníka rezervačného objektu (#58565).
- Rezervácie - pridaná nová aplikácia [Moje rezervácie](redactor/apps/reservation/my-reservations-app/README.md), ktorá prihlásenému používateľovi zobrazí prehľad jeho rezervácií, stavom rezervácie a možnosťou zmazania povolených budúcich rezervácií (#58565).

![](redactor/apps/reservation/my-reservations-app/app-page.png)

- Manažér dokumentov - pridané zobrazenie stromovej štruktúry priečinkov (#58593).

![](redactor/files/file-archive/datatable.png)

- Manažér dokumentov - pridaná možnosť nahrať viac súborov naraz cez `drag&drop` (#58593).

![](redactor/files/file-archive/drag-drop-upload-dialog.png)

- Manažér dokumentov - pri [hromadnom nahrávaní súborov](redactor/files/file-archive/README.md#hromadné-nahrávanie-súborov) je možné na kartách **Základné** a **Pokročilé** nastaviť spoločnú platnosť, naplánovať neskoršie nahratie s e-mailovou notifikáciou a zadať rozšírené metadáta dokumentov (#58754).

![](redactor/files/file-archive/drag-drop-upload-settings-dialog.png)

- Manažér dokumentov - vylepšená kontrola práv na súborový systém. Ikona pre pridanie priečinka sa zobrazuje len ak používateľ má právo zápisu, pri výbere priečinka sa kontrolujú práva, ak používateľ nemá právo zápisu súborov do `/files/archiv` zobrazí sa chybová správa (#osk802).
- Výber priečinka - zakázané priečinky v stromovej štruktúre sa zobrazujú ikonou priečinka s krížikom (#osk802).
- Manažér dokumentov - strom priečinkov má minimálnu šírku 200 px, aby vyhľadávacie pole s tlačidlami nepresahovalo do tabuľky ani pri nastavení menšieho pomeru. Nastavenia šírky v pixeloch preto ponúkajú hodnoty od 200 px (#360).
- Manažér dokumentov - polia **Produkt** a **Kategória** pri uložení, premenovaní a hromadnom nahrávaní normalizujú tvrdé medzery, tabulátory a zalomenia riadkov, zlúčia opakované medzery a odstránia okrajové medzery aj rušivé neviditeľné znaky z kopírovaného textu. **Upozornenie:** pri opätovnom uložení existujúceho dokumentu sa odstránia tvrdé medzery v názve, produktoch a podobne. Filtre v aplikácii vo webových stránkach sa automaticky neaktualizujú. Ak používajú pôvodný názov s tvrdými alebo opakovanými medzerami či neviditeľnými znakmi, dokument sa po uložení nemusí vo filtrovanom zozname zobraziť. Opravte názvy vo všetkých dotknutých dokumentoch a v aplikáciách nastavte filtre podľa nových hodnôt. Uloženie jedného dokumentu neopraví ostatné dokumenty s rovnakým názvom produktu alebo kategórie (#360).
- Manažér dokumentov - v [aplikácii na webovej stránke](redactor/files/file-archive/file-archive-app.md#karta---rozšírené) pridané radenie podľa začiatku a konca platnosti, kódu produktu, produktu, kategórie, mena súboru a veľkosti dokumentu (#359, #osk791).
- Manažér dokumentov - konfiguračnou premennou `fileArchivCheckHistoryValid=false` možno povoliť sťahovanie historických verzií aj mimo rozsahu platnosti; historické verzie dokumentov sa vtedy zobrazia aj v aplikácii na webovej stránke. Dátumy zostávajú zobrazené v archíve; predvolená hodnota `true` zachováva kontrolu platnosti od aj do. Viac v [dokumentácii](redactor/files/file-archive/README.md#platnosť-a-sťahovanie-historických-verzií) (#380).
- V aplikácii **Predpripravené bloky** otvoríte ceruzkou pri poli **Doc ID** [editor zdrojovej stránky priamo v dialógu bloku](redactor/apps/htmlbox/README.md#web-stránka) (#430).

### Galéria

- Pridaná možnosť nastaviť samostatný spôsob [zmeny veľkosti pre veľký obrázok](redactor/apps/gallery/structure.md#karta-rozmery) nezávisle od malého obrázka. Predvolene sa použije spôsob zmeny veľkosti rovnako ako je nastavené pre malý obrázok. Nastavenie je možné voliteľne prekopírovať aj do podpriečinkov (#58633).

![](redactor/apps/gallery/dir-sizes-tab.png)

### Dátové tabuľky

- Sekcia **Nastavenia → Dátové tabuľky** združuje [Nastavenia polí](frontend/datatables/fields-settings.md), [Nastavenia kariet](frontend/datatables/tabs-settings.md) a [Voliteľné polia](frontend/datatables/custom-fields-settings.md). Pre jednotlivé entity a domény môžete meniť názvy, poradie a zobrazenie polí či zakázať ich úpravy. Môžete tiež upravovať karty editora a vytvárať vlastné karty s voliteľnými poľami. **Upozornenie:** Pôvodné oprávnenie **Voliteľné polia** (`customFields`) bolo odstránené. Po aktualizácii je potrebné príslušným používateľom alebo skupinám práv prideliť nové oprávnenie **Dátové tabuľky** (`dataTablesConfig`). Pôvodné oprávnenia sa automaticky neprenesú (#366).

<div class="video-container">
    <iframe width="790" height="444" src="https://www.youtube.com/embed/xkgdP7odoPA" title="YouTube video player" frameborder="0" allow="accelerometer; autoplay; clipboard-write; encrypted-media; gyroscope; picture-in-picture" allowfullscreen></iframe>
</div>

- Webové stránky - pri ukladaní sa zachovajú hodnoty polí skrytých v editore a polí so zakázanými úpravami podľa rovnakých pravidiel ako v ostatných dátových tabuľkách. Pri úprave z histórie sa použijú hodnoty z vybranej verzie stránky (#366).

### Voliteľné polia

- Kompletne implementovaná funkčnosť [nastavenia voliteľných polí](frontend/webpages/customfields/custom-fields-settings.md). Umožňuje centrálne nastaviť vlastnosti polí bez editácie prekladových kľúčov. Podporované sú všetky typy polí (text, textarea, select, multiselect, autocomplete, enumeration, obrázok, odkaz, JSON a ďalšie) s typovo špecifickými nastaveniami ako maximálna dĺžka textu, možnosti výberu, prepojenie na číselníky alebo závislosť na iných poliach. Používateľské rozhranie ponúka aj jednoduchý spôsob nastavenia možných hodnôt pre výberové/autocomplete polia (#58529).

![](frontend/webpages/customfields/custom-fields-settings-editor.png)

- Pridaná možnosť nastaviť voliteľné pole ako povinné (#58413).
- Prázdne povinné voliteľné polia už neblokujú mazanie záznamov v dátových tabuľkách vrátane priečinkov webových stránok (#414).
- Pridané nové typy voliteľných polí [prepínač a zaškrtávacie pole](frontend/webpages/customfields/custom-fields-settings.md#rozdiel-medzi-selectmultiselect-a-radiocheckbox) s podporou statických možností aj prepojenia na číselník. Typ `multiselect` teraz tiež podporuje [prepojenie na číselník](frontend/webpages/customfields/custom-fields-settings.md#zdroj-možností). Pôvodný typ `enumeration` bol nahradený prepínačom zdroja možností pri typoch `select`, `multiselect`, `radio` a `checkbox` kde sa pre všetky tieto typy polí načítajú možnosti z prepojeného číselníka (#58637).

<div class="video-container">
    <iframe width="790" height="444" src="https://www.youtube.com/embed/kYG86QHoTho" title="Ako nastaviť vlastné polia priamo v administrácii WebJET CMS" frameborder="0" allow="accelerometer; autoplay; clipboard-write; encrypted-media; gyroscope; picture-in-picture" allowfullscreen></iframe>
</div>

- Pridaný typ [Editor JSON](developer/datatables-editor/customfields.md#json-editor) (`jsoneditor`) pre priame zadávanie JSON objektu s číslami riadkov a tlačidlom na formátovanie (#311).

![](frontend/webpages/customfields/webpages-jsoneditor.png)

### Prístupnosť

- Administrácia - rozšírené ovládanie klávesnicou a podpora čítačiek obrazovky pre dátové tabuľky, modálne okná a notifikácie, bublinová nápoveda, výber dátumu a farby a HTML editor. Upravené bolo presúvanie a vracanie zamerania, výber riadkov a buniek, prístupné názvy a ARIA stavy, označenie povinných polí, kontrasty ovládacích prvkov a odkaz na preskočenie na hlavný obsah. Doplnené boli automatizované regresné `a11y` testy pre tieto scenáre (#235).

### Multiweb

- Pridaná možnosť [vytvoriť novú doménu](install/multiweb/config.md) z riadiacej domény, vytvorí aj používateľa, skupinu šablón, šablónu a systémové stránky (#58525).
- Pridané zobrazenie zoznamu skupín šablón (#58525).
- V riadiacej doméne je možné upravovať všetky presmerovania domén.
- V riadiacej doméne pridaná možnosť zobraziť všetky súbory.
- GDPR - opravené pridávanie a úprava cookies v ostatných doménach bez oprávnenia na úpravu všetkých prekladových kľúčov. Poskytovateľ, účel a platnosť sa ukladajú a zobrazujú pre aktuálnu doménu (#344).

### Iné menšie zmeny

- Monitorovanie servera - v aktuálnych hodnotách bola pridaná sekcia [Kódovanie znakov](sysadmin/monitoring/README.md#kódovanie-znakov), ktorá zobrazuje kódovanie HTTP odpovedí, JVM a locale prostredie bežiaceho procesu aplikačného servera (#305).
- Konfigurácia - pridaný hierarchický strom konfiguračných premenných s pohľadmi **Zmenené**, **Zákaznícke**, **Všetky** a modulovými vetvami (#293).
- Konfigurácia - premenné sa vo všetkých vetvách stromu predvolene radia podľa názvu od A po Z, takže po úprave hodnoty zostane premenná na svojom mieste. Ak máte uložené vlastné radenie, má prednosť v celom strome.
- Konfigurácia - pridaná možnosť **Nastaviť dočasne**, ktorá nastaví hodnotu konfiguračnej premennej len na aktuálnom uzle bez uloženia do databázy. Po reštarte sa obnoví hodnota uložená v databáze (#291).

![](admin/setup/configuration/page.png)

- Automatizované úlohy - pridaná možnosť [manuálne spustiť úlohu](admin/settings/cronjob/README.md) na uzle alebo skupine uzlov nastavenej v poli **Beží na uzle**. Pôvodné lokálne spustenie na aktuálnom uzle zostáva dostupné samostatným tlačidlom (#58718).

- Prekladové kľúče - pridaná stromová štruktúra prefixov prekladových kľúčov s filtrovaním zoznamu podľa zvoleného prefixu (#58714).

![](admin/settings/translation-keys/dataTable.png)

- Prieskumník - vo vlastnostiach priečinka pridaná karta [Nepoužívané súbory](redactor/files/fbrowser/folder-settings/README.md#nepoužívané-súbory) na vyhľadanie a zmazanie nepoužívaných súborov (#58621).

![](redactor/files/fbrowser/folder-settings/folder_settings_unused_files_result.png)

- Prieskumník - pridané právo **Povoliť nahrávanie súborov s diakritikou**, ktoré umožňuje zachovať diakritiku pri nahrávaní, vytváraní a premenovaní súborov a priečinkov v priečinkoch `/files`, `/images` a `/shared`. Bez tohto práva sa názvy naďalej automaticky upravia bez diakritiky (#58589).
- Prihlásenie - zrýchlené načítanie úvodnej stránky v administrácii - pridaná vyrovnávacia pamäť pre zoznam posledných stránok, zmenených stránok a auditných záznamov (#58589).
- Export/import súborov - upravený dizajn dialógového okna a responzívne zobrazenie formulárových polí podľa aktuálneho dizajnu administrácie (#58581).
- Grafy - pridaný nový stromový graf [`TreeChartForm`](developer/frameworks/charts/frontend/statjs.md#graf-typu-tree) pre vizualizáciu hierarchických dát s približovaním, rozbaľovaním a maximalizovaním (#58065).
- Google reCaptcha - doplnená podpora vkladania viacerých viac krokových formulárov do stránky, podporovaný je režim `invisible/reCaptcha/reCaptchaV3`, upravené chybové hlásenie na zrozumiteľnejší text (#osk573).
- Webové stránky - doplnené zvýraznenie elementu nad ktorým je vyvolané kontextové menu. Dôležité ak chcete vykonať akciu Zmazať element, aby ste presne videli ktorý element je označený (#OSK675).
- Multiweb - doplnená možnosť premenovať existujúcu doménu + presmerovanie po premenovaní (#58317-15).
- Multiweb - upravené [zobrazenie skupín šablón](install/multiweb/README.md) podľa dostupných šablón a aliasu aktuálnej domény (#58317-17).
- Štatistika - nastavený dátum/rozsah od-do sa ukladá v prehliadači a je zapamätaný aj po odhlásení/reštarte prehliadača (#58065).
- Štatistika - prehliadače sa ukladajú bez často sa meniaceho čísla verzie. Doplnená je ručne spúšťaná dávková migrácia v sekcii Aktualizácia WebJET, ktorá zlúči historické záznamy bez výpadku webu. Na stránke `/admin/v9/settings/stat-browser-migration/` kliknite na Analyzovať a potom spustite migráciu. Po úspešnej migrácii kliknite na Finalizovať. Finalizácia pred mazaním overuje používanie identifikátorov vrátane operačných systémov a ich verzií, zachováva používané hodnoty a zobrazuje priebeh kontroly po tabuľkách. Aktualizovaný je zoznam `User-Agent` prehliadačov pre lepšiu detekciu (#303).

![](sysadmin/update/stat-browser-migration.png)

- Viackrokové formuláre - doplnené presunutie (`scroll`) na začiatok formuláru po prechode na ďalší krok (#osk573).
- Prieskumník - pri aktualizácii súboru je výber obmedzený na jeden súbor a hlásenie upozorní na nesprávny typ (#317).
- Prieskumník - v informáciách o priečinku sa už nezobrazuje nepresná rekurzívna veľkosť (#317).
- Proxy - [výnimky `proxyHostsException`](install/config/README.md#httphttps-proxy) podporujú zástupné vzory ako `*.firma.sk` a `127.*`, oddeľovače čiarka aj `|` a porovnávanie bez rozlišovania veľkosti písmen. Rovnaký normalizovaný zoznam sa používa pre HTTP/HTTPS aj JVM nastavenie `http.nonProxyHosts`. Zmena konfigurácie vyžaduje reštart (#361).

### Oprava chýb

- [Čistenie databázy](sysadmin/data-deleting/README.md) - pri hromadnom mazaní histórie stránok sa zachovajú aktuálne publikované verzie, naplánované verzie aj verzie čakajúce na schválenie (#320).
- Štatistika - pri chýbajúcej tabuľke sa v celej sekcii zapisuje stručná chybová správa bez výpisu zásobníka výnimky. Ostatné databázové chyby si zachovávajú podrobný výpis (#318).
- Webové stránky - po premenovaní alebo presune priečinka možno jeho podpriečinky hneď vyhľadať podľa novej celej cesty (#428).
- Webové stránky - hromadná zmena vlastností priečinka, napríklad zobrazenia v menu, sa uplatní aj na podpriečinky práve vytvorené na inom uzle clustra (#428).
- Webové stránky - pri mazaní stránky práve vytvorenej na inom uzle clustra sa potvrdzovacie okno so zoznamom zrkadlených stránok otvorí aj pred synchronizáciou lokálnej cache (#428).
- Web stránky - pri hromadnej zmene dostupnosti priečinka dostanú integrácie udalosť `AFTER_SAVE` až po aktualizácii podpriečinkov. Po opätovnom zverejnení môžu zaindexovať aj ich stránky a tieto stránky sa znova zobrazia vo vyhľadávaní obmedzenom na daný priečinok (#425).
- Skupiny práv - ak má redaktor cez skupinu pridelené iba jednotlivé stránky, po prihlásení sa jeho práva na úpravu obmedzia na tieto stránky (#419).
- [Formuláre](redactor/apps/form/README.md) - redaktor môže otvoriť viackrokový formulár aj pred prvým odoslaním, ak má právo upravovať aspoň jednu stránku, na ktorej je formulár vložený. Autor môže prázdny formulár upravovať hneď po vytvorení alebo duplikovaní (#419).
- Viackrokové formuláre - pri otvorení karty **Položky formuláru** alebo **Štatistiky formulára** bez prístupu k danému formuláru sa zobrazí chybová správa (#419).
- Webové stránky - editor pri uložení upraví ručne zadanú URL adresu, ak obsahuje medzery alebo diakritiku. Pri kolízii zdedenej URL uloží a zobrazí pridelenú koncovku (#417).
- AI Čet - po zmazaní otvoreného četu sa v novom čete zobrazí výber asistenta iba raz (#58878).
- Vloženie HTML kódu - obsah sa dekóduje v UTF-8 bez závislosti od predvoleného kódovania JVM, aby sa na serveri nepoškodila diakritika a ďalšie znaky Unicode.
- Zrkadlenie štruktúry - pri zlyhaní prekladu, napríklad po vyčerpaní kvóty DeepL, používateľ dostane upozornenie s konkrétnym dôvodom z výnimky prekladača vrátane HTTP kódu a dostupnej chybovej správy DeepL. Pevné medzery a ich HTML entity sa normalizujú v názvoch priečinkov a generovaných URL, aby nevznikali adresy s textom `nbsp` ani zbytočné presmerovania (#402).
- Dátové tabuľky - po úprave jedného záznamu sa pri vynútenom obnovení údajov zobrazí strana s upraveným záznamom podľa aktuálneho triedenia. V konfigurácii sa premenná vyhľadáva podľa názvu aj pri zmene jej ID. Pri mazaní sa zachová aktuálna strana, prípadne sa zobrazí posledná platná strana. Pri vytvorení záznamu sa stránkovanie naďalej resetuje (#400).
- Viackrokové formuláre - identifikátor položky sa generuje z textu názvu poľa bez HTML značiek, aby formátovanie názvu neovplyvňovalo identifikátor  (#396).
- Viackrokové formuláre - pri zmazaní položky, kroku alebo formulára sa odstránia aj príslušné podmienky zobrazenia a povinnosti. Podmienky už zmazaných položiek neblokujú odstránenie polí, na ktoré odkazovali (#395).
- Viackrokové formuláre - pravidlá **Povolená hodnota** už neodmietnu prázdne nepovinné pole. Pri povinnom poli sa regulárne výrazy kontrolujú aj pre prázdnu hodnotu; pri odoslaní kroku sa zohľadňujú aj podmienky povinnosti (#394).
- Page Builder - vložené karty dostanú vlastné ID aj pri kopírovaní pred dokončením inicializácie, aby sa ich odkazy neprepájali s pôvodným blokom.
- Dátové tabuľky - zadanie ID otvorí záznam aj po predchádzajúcom filtrovaní bez výsledkov.
- Webové stránky - opravený [export do ZIP archívu](redactor/webpages/import-export.md) pre obrázky vložené cez `/thumb/`, ktoré sa pôvodne do exportu nepridali (#389).
- Webové stránky - dialóg na vloženie obrázka obmedzuje výber súborov na obrázky, videá a zvukové súbory aj v priečinku Súbory. Nepodporované typy rozpoznané prehliadačom odmietne ešte pred odoslaním. Server navyše overí príponu pred uložením. Správanie môžete zmeniť nastavením konfiguračnej premennej `editorImageDialogAllowAllFiles` na `true` čo spôsobí zobrazenie všetkých súborov bez filtrovania (#375, #430).
- Webové stránky - presmerovanie stránky sa prihlásenému administrátorovi neukladá do cache prehliadača, aby sa jeho zmena alebo zrušenie prejavili pri ďalšom otvorení stránky (#372).
- Spring aplikácie - [chyba pri vytvorení alebo vykonaní aplikácie](custom-apps/spring-mvc/README.md#chyba-pri-vykonávaní-aplikácie) nahradí iba jej značku `INCLUDE`. Okolitý text, JSP aplikácie aj ostatné Spring aplikácie zostanú na stránke zachované a hláška uvedie názov aplikácie, ktorá zlyhala (#384).
- Redis session - opravené nahrávanie súborov po častiach, spotrebovanie jednorazových CSRF tokenov a aktualizácia údajov prihláseného používateľa po úprave profilu cez registračný formulár. Zmenené objekty sa zapíšu späť do session.
- Editor stránok - opravená chyba pri otvorení náhľadu po obnovení session zo serializovaného úložiska, napríklad Redis. Chýbajúce údaje editora sa obnovia z náhľadovej verzie stránky.
- Šablóny - audit vytvorenia, úpravy a zmazania používa jednotné prefixy `CREATE:`, `UPDATE:` a `DELETE:` s ID a názvom šablóny.
- Editor stránok - pri prepínaní stránok čaká na dokončenie obnovy CKEditora, aby sa nezobrazil a neuložil obsah predchádzajúcej stránky.
- Webové stránky - lomky v názve stránky, názve v menu a vo výbere hlavičky, pätičky či navigácie sa zobrazujú ako `/` namiesto `&#47;`.
- AI asistenti - pri HTTP chybe generovania obrázka sa zobrazí chyba a ukončí indikátor spracovania. Požiadavku možno zopakovať.
- Dátové tabuľky - HTML editor [`QUILL`](developer/datatables-editor/standard-fields.md#quill) - ponuky nadpisov, zarovnania a farieb sa už neorezávajú na spodnom okraji dialógového okna a zostávajú dostupné aj v nízkom okne prehliadača (#376).
- Elektronický obchod - opravené pridanie kategórie produktov bez označeného produktu v tabuľke (#373).
- Webové stránky - URL stránky, presmerovania a perex obrázka zachovávajú parametre aj po načítaní cez JPA vrátane histórie. HTML sanitizér už neprepisuje znaky `&` a `=` v URL na HTML entity (#373).
- Webové stránky - presmerovanie stránky sa prihlásenému administrátorovi neukladá do cache prehliadača, aby sa jeho zmena alebo zrušenie prejavili pri ďalšom otvorení stránok (#372).
- Editor stránok - pri automatickej maximalizácii v nízkom alebo úzkom okne zostáva celý panel nástrojov nad obsahom stránky. Obsah už nepresvitá pod ikonami a názvami skupín (#372).
- Editor stránok - pri zlyhaní získania obsahu alebo hodnote `undefined` sa zobrazí chyba a uloženie sa zastaví, aby sa neprepísal pôvodný obsah. Atribúty `contenteditable` sa odstraňujú pri načítaní aj ukladaní HTML vrátane kódu vloženého v HTML režime (#369).
- Page Builder - pri zlyhaní načítania obsahu možno prepnúť do HTML režimu obnovením posledného dostupného HTML. Obnova vyžaduje potvrdenie, pretože nemusí obsahovať najnovšie zmeny (#369).
- Page Builder - po opätovnom otvorení stránky sa aj pri pomalom pripojení dá prepnúť do HTML režimu. V zdrojovom kóde sa zobrazia aj neuložené úpravy z Page Buildera (#423).
- Page Builder - opravené zobrazenie potvrdenia o opustení stránky ak formulár alebo samotná web stránka nastavuje udalosť `onbeforeunload` (#423).
- Page Builder - opravené zamrznutie editora pri otvorení HTML so zvyšným atribútom `contenteditable="true"`. CKEditor sa na rovnakom bloku už neinicializuje dvakrát.
- Page Builder - obnovenie fokusu po vložení obsahu alebo štrukturálneho bloku, presune, duplikovaní a zatvorení vlastností či knižnice neposúva stránku k začiatku editora. Oprava funguje aj v šablónach s plynulým posúvaním (`scroll-behavior: smooth`) (#389).
- Page Builder - nepodporované elementy označené `pb-editable`, napríklad položky zoznamu `li`, už nezablokujú prepnutie z HTML editora. Ich obsah zostáva zachovaný a možno ho upravovať cez nadradenú editovateľnú oblasť (#382).
- Page Builder - vnorené značky `pb-editable` a `pb-content` sa odstránia pred spustením editora. V jednom bloku nevznikajú vnorené CKEditory a pri vytváraní odsekov či zoznamov sa nekopíruje nadbytočné označenie. Text a ostatné CSS triedy zostávajú zachované (#382).
- Email - opravené ovplyvňovanie SMTP nastavení medzi aplikáciami na spoločnom aplikačnom serveri. Každé odoslanie používa vlastné properties a mailovú session, takže sa neprenáša SSL port, autentifikácia ani nastavenia Amazon SES z inej aplikácie (#367).
- Page Builder - opravené hromadenie prázdnych riadkov v HTML vnorených blokov. Pri ukladaní a prepnutí do HTML editora sa odstránia aj staré nadbytočné riadky medzi elementmi. Obsah `pre`, `textarea` a medzery zachovávané cez CSS `white-space` zostávajú nezmenené (#367).
- Webové stránky - opravené zasekávanie a skákanie pri [porovnávaní verzií](redactor/webpages/history.md), ak šablóna stránky používa plynulé posúvanie (`scroll-behavior: smooth`) (#367).
- Webové stránky - editor JSON prijíma aj polia a jednoduché hodnoty s komentármi. Opravené rozdelenie stĺpcov a posúvanie v Page Builderi a zatváranie tooltipu pri úprave z histórie (#346).
- Viackrokové formuláre - opravená validácia polí s reťazenými podmienkami viditeľnosti (#58794).
- Formuláre - opravené archivovanie formulárov (#305).
- Formuláre - oddelené mazanie odoslaných dát od nastavení a položiek. Ak formulár používa zobrazovaná stránka alebo má dáta v archíve, definícia zostane zachovaná a notifikácia uvedie dôvod aj docId stránok. Pri úplnom odstránení sa zmažú aj kroky, položky a ich podmienky (#393).
- Prieskumník - upravené porovnávanie súborov s diakritikou pri kontrole existencie súboru pri jeho prepísaní - formát `utf-8 NFC vs NFD` (#58317-12, #58698).
- Webové stránky - opravené pridávanie prázdneho `P` elementu na koniec stránky (#58317-13).
- Webové stránky - opravené načítanie hodnoty `ckeditor_button_sizes` pre tlačidlo typu `A` (#OSK674).
- Monitorovanie SQL - opravená správa životného cyklu meraní `PreparedStatement`. Záznam sa odstráni aj pri zatvorení pred spustením merania a jednotlivé objekty `PreparedStatement` sa rozlišujú podľa identity bez volania JDBC `hashCode()` a `equals()`. Súbežný prístup používa `ConcurrentHashMap` a atomický stav bez globálneho `synchronized` bloku, takže vlákna nečakajú na spoločný zámok a merania sa nespoja ani pri kolízii identitných hashov.
- Page Builder - opravené zbytočné posúvanie stránky hore/dole ak ste upravovali aplikáciu v stránke (#343).
- Page Builder - opravené zobrazenie nástrojovej lišty ak stránka neobsahuje žiadnu sekciu (#343).
- Page Builder - pridaná možnosť nastaviť [šírku okna štruktúra](frontend/page-builder/settings.md) (#343)
- Administrácia - opravené zobrazenie ikony zaškrtnutia pri vybranej položke v ponuke automatického dopĺňania (#osk800).
- Zrkadlenie štruktúry - [pracovná verzia](redactor/apps/docmirroring/README.md#úprava-existujúcej-web-stránky) už neprepisuje zverejnené preklady a [hromadné mazanie](redactor/webpages/README.md#zmazanie-zrkadlených-stránok-a-priečinkov) nespracuje tú istú položku opakovane. Presun nevytvára duplicitné jazykové verzie. Pri presune priečinka sa aktualizujú generované a zdedené URL. Dočasné nastavenia klonovania a stav administrácie zrkadlenia sa nezdieľajú medzi súbežnými požiadavkami (#370).
- Vloženie HTML kódu - prázdna aplikácia už v editore ani na stránke nezobrazuje poškodený text. Prázdna hodnota parametra `html` zostáva zachovaná (#407).

### Výkon

- Cluster - v [automatickom režime](install/config/README.md#režim-auto) uzol po uložení zmeny preskočí vlastné oznámenie o obnove cache. Zmeny z iných uzlov spracuje aj pri zhodnom skrátenom mene. Odosielateľa označuje meno uzla a UUID inštancie v novom stĺpci `cluster_refresher.node_source` s kapacitou 64 znakov (#428).
- Viackrokové formuláre - zrýchlené opakované kontroly polí počas vypĺňania (#58794).
- Optimalizované načítanie skupiny šablón pri zobrazení stránky a hľadaní voliteľných polí. Skupina je uložená do cache a znova použitá bez potreby jej čítania z databázy (#311).

### Bezpečnosť

- Thymeleaf - aktualizácia z `3.1.5.RELEASE` na `3.1.7.RELEASE` opravuje chybu, ktorá umožňovala obísť obmedzenia pri vyhodnocovaní výrazov v šablónach ([CVE-2026-136410](https://github.com/thymeleaf/thymeleaf/security/advisories/GHSA-2wmw-5fmc-m25v)).
- Aktualizované knižnice`org.json 20260719`, PostgreSQL JDBC aktualizovaný na `42.7.15`, MariaDB JDBC `3.5.11`, `json-smart` na `2.6.1`, Apache Commons Codec `1.23.0`, knižnica PDFBox na `3.0.8` a Swagger UI na `5.34.1` s DOMPurify `3.4.17` (#421).
- Počasie - import predpovede odmietne XML s deklaráciou `DOCTYPE`. Ak používate vlastný zdroj v `weatherSourceApi`, musí poskytovať predpoveď bez DTD (#421).
- Lokálna AI - pre `ai.djl:api 0.36.0` pribudla výnimka Dependency Check pre `CVE-2026-129266`. WebJET AI rozbaľuje a overuje modely vlastným kódom. Tokenizéry DJL dostávajú už overené lokálne súbory (#421).
- AI asistenti - vyhľadávanie v štatistike a grafy používania zobrazujú iba záznamy a asistentov aktuálnej domény (#58850).
- Webové stránky - mazanie overuje práva ku všetkým zrkadleným stránkam a pri priečinkoch vyžaduje aj `deleteDir`. [Zrušenie zrkadlenia](redactor/apps/clone-structure/README.md#zrušenie-zrkadlenia) kontroluje oprávnenia pre celý podstrom vrátane nakonfigurovaných obmedzení domény a používateľských skupín (#370).
- Dependency Check - aktualizované knižnice `Jackson 2.22.3 → 2.22.4`, `Jackson 3.2.3 → 3.2.4` s opravou `CVE-2026-110879` a `undici 6.28.1 → 6.29.1` s opravou `CVE-2026-109383`. Aktualizácia Jackson sprísňuje kontrolu typov pri polymorfnej deserializácii; vlastné integrácie používajúce názvy Java tried v JSON je potrebné overiť (#385).
- Dependency Check - výnimky pre `CVE-2026-116802`, `CVE-2026-116803` a `CVE-2026-116804` v `DOMPurify 3.4.16` boli overené a obmedzené na presný hash dodávaného `Swagger UI 5.34.0` bundle. Integrácia ošetruje HTML reťazce bez XHTML režimu, `IN_PLACE`, `SAFE_FOR_TEMPLATES` a vracania DOM; jej hook neodstraňuje uzly. Výnimky potvrdzujú nepoužitie dotknutých režimov, nie opravu knižnice DOMPurify (#385).
- Dependency Check - aktualizované knižnice `Hibernate Validator 9.0.0.Final → 9.0.2.Final` s opravou `CVE-2026-93879`, tranzitívna závislosť `ASM 9.7.1 → 9.11.1` s opravami spracovania Java bytecode a závislosť zostavenia administrácie `ip-address 10.7.1 → 10.7.4` s opravou `CVE-2026-111997`. Aktualizácie nevyžadujú zmenu verzie Java ani úpravu aplikačných API (#385).
- Dependency Check - doplnená výnimka pre `CVE-2026-104828` v `neko-htmlunit 4.5.0`, existujúca výnimka pre `CVE-2026-47842` bola opätovne overená pre `spring-security-crypto 7.1.2`. Overené integrácie nepoužívajú `HTMLWriterFilter` ani staré AES API. Výnimky sú obmedzené na konkrétne verzie; pri zmene integrácií ich treba prehodnotiť. Nejde o opravu týchto knižníc (#385).
- Formuláre - zamedzené prepísanie šifrovacieho kľúča parametrom `encryptKey` v požiadavke. Podvrhnutý, prázdny alebo poškodený parameter nezmení šifrovanie uložených hodnôt ani HTML podoby formulára (#376).
- Node.js - verzia pre vývoj a zostavenie projektu v `.nvmrc` a `devcontainer` aktualizovaná na `22.23.4`, ktorá opravuje zraniteľnosť Brotli dekodéra CVE-2026-111497. Lokálne aj v build prostrediach aktualizujte Node.js podľa [návodu na inštaláciu](developer/install/README.md#rspack-build-js-css-a-pug-súborov) (#373).
- Web stránky - pri ukladaní sa overujú práva k pôvodnej stránke aj k cieľovému priečinku pri presune. Zmenou ID a priečinka v požiadavke nemožno prevziať cudziu stránku (#373).
- Web stránky - názov stránky a názov v menu sa čistia od nebezpečného HTML pri ukladaní aj načítaní (#373).
- HTML sanitizácia - pridaný zdieľaný `AllowSafeHtmlAttributeConverterWithSave` na čistenie HTML pri ukladaní aj načítaní. Používa sa na cestu z názvov priečinkov v stránkach a histórii; ošetrené sú aj staršie JDBC zápisy.
- Datatabuľky - pri vykresľovaní odkazov a obrázkov sa escapujú URL v HTML atribútoch, aby vložené úvodzovky nemohli vytvoriť ďalší atribút. Samotná URL v dátach zostáva nezmenená (#373).
- Dependency Check - aktualizované knižnice `Jackson 2.22.3/3.2.3`, `jsoup 1.23.2`, `logback-core/classic 1.6.5`, `slf4j-api 2.0.19`, `mariadb-java-client 3.5.10`, `postgresql 42.7.14`, `Swagger UI 5.32.15` (s `DOMPurify 3.4.13`), `moment 2.31.0` vrátane statickej kópie, `@tootallnate/once 2.0.1`, `@xmldom/xmldom 0.9.12`, `brace-expansion 1.1.21/2.1.7/5.0.12`, `ip-address 10.7.1`, `http-cache-semantics 4.3.0`, `source-map-js 1.2.2`, `svgo 3.3.5`, `tar 7.5.21` a `undici 6.28.1`. Zostavenie vyžaduje Node.js 20 alebo 22 a novší (#349).
- Dependency Check - pridané výnimky pre `kotlin-stdlib 2.4.0`, `webjet-ai/webjet-ai-local 2.0.4`, `spring-security-crypto 7.1.1`, `http-cache-semantics 4.2.0`, `fabric 5.2.4/5.5.2` a `jQuery 3.3.1` v testovacej šablóne eshopu. Výnimky pre `ai.djl:api 0.36.0` a `tar 6.2.1` predstavujú schválené prijatie zvyškového rizika. Podrobnosti sú v `dependency-check-suppressions-project.xml` (#349).
- Pridaná podpora generovania `nonce` pre [Content-Security-Policy](sysadmin/pentests/README.md#content-security-policy-csp) hlavičku (#58533).
- AI asistenti - pridaná ochrana pred `prompt injection` útokmi s oddelením systémových inštrukcií od používateľského obsahu a detekciou kódovaných vstupov (#58549).
- HTML sanitizácia - `AllowSafeHtmlAttributeConverter` zachováva na všetkých doteraz povolených HTML elementoch atribúty `role`, `aria-*`, `data-*`, `id`, `title`, `lang`, `dir` (`ltr`, `rtl`, `auto`) a `tabindex` (`-1`, `0`). Umožňuje tak používať atribúty prístupnosti a vlastné dátové atribúty (#317).
- Opravená kontrola práv pre náhľad stránky, náhľad HTTP hlavičiek,  nastavenia priečinkov galérie a históriu a plánovanie konfiguračných premenných.

### Dokumentácia

- Prehľad aplikácií porovnáva edície WebJET CMS a uvádza moduly Community pod licenciou Apache 2.0. Názvy a popisy modulov v administrácii sa načítavajú z prekladových kľúčov (#406).
- AI skills - doplnený [prehľad WebJET skillov](developer/guidelines/ai-skills.md#prehľad-webjet-skills) s účelom a príkladmi použitia. Rovnaká tabuľka sa automaticky prenáša do README distribúcie `webjetcms/skills`. Export kontroluje úplnosť zoznamu (#376).
- Formuláre - doplnený návod [Šifrovanie formulárov](redactor/apps/form/encryption.md) s vytvorením a nastavením kľúčov, dešifrovaním záznamov, rozsahom ochrany a technickým opisom algoritmov (#376).
- Datatabuľky - doplnené vysvetlenie [upozornení na neuložené zmeny](redactor/datatables/README.md#upozornenia-na-neuložené-zmeny) pri obnovení alebo opustení stránky a pri zatvorení editora tlačidlom Zrušiť (#339).
- Vytvorená nová sekcia [Prehľad nových vlastností](sales/README.md) ktorá obsahuje opisy nových vlastností a **funkcionalít WebJET CMS zrozumiteľným jazykom**, bez zbytočne technických formulácií (#58505).
- Vytvorená sekcia [Riešenie problémov](sysadmin/troubleshooting/README.md) v manuáli pre prevádzku.

### Pre programátora

#### Prelomové zmeny

- Mapa kliknutí – v stránkach vrátane spoločných hlavičiek a pätičiek vyhľadajte výraz `sk.iway.iwcm.components.stat.StatApp` aj cestu `/components/stat/heat_map_tracker.jsp`. Preneste pôvodný selektor `container` do príslušnej šablóny, odstráňte celé pôvodné vloženie aplikácie a stránky publikujte. Meranie zapnite voľbou **Štatistika + mapa kliknutí** v šablóne alebo skupine šablón. [Postup prechodu](redactor/apps/stat/heat-map.md#prechod-zo-staršieho-komponentu)
- Formuláre - šifrovací kľúč sa pri klasických formulároch a aplikácii Formulár ľahko načítava výhradne zo serverových nastavení formulára. Ak bol doteraz zadaný iba v HTML poli `encryptKey`, preneste ho do poľa **Šifrovací kľúč** v administrácii. Parameter odoslaný návštevníkom už šifrovanie neovplyvňuje. Viac v návode [Šifrovanie formulárov](redactor/apps/form/encryption.md#nastavenie-verejného-kľúča-pre-formulár) (#376).
- Databázy - minimálna podporovaná verzia je MariaDB 10.11 LTS alebo MySQL 8.4 LTS. Pred aktualizáciou WebJET CMS na staršom serveri aktualizujte databázu podľa postupu jej výrobcu. Podrobnosti a požiadavky aktualizovaného JDBC ovládača sú v [návode na inštaláciu](install/setup/README.md#základné-požiadavky-na-server) (#349).
- Štatistika - prehliadače sa po aktualizácii ukladajú bez čísla verzie, ktoré sa v dnešnej dobe veľmi často menia. Po nasadení tejto verzie je potrebné spustiť migráciu historických štatistík na URL `/admin/v9/settings/stat-browser-migration/`, bez jej dokončenia zostanú historické údaje rozdelené podľa čísla verzie prehliadačov (#303).
- Z administrácie bola odstránená závislosť na knižnici [Vue.js](https://vuejs.org). Pred aktualizáciou odporúčame overiť kompatibilitu vlastných aplikácií. Veľkosť JavaScript súborov sa zmenšila o cca 170kB, čo má dopad aj na rýchlosť inicializácie administrácie. Viac v [sekcii pre programátora](#ďalšie-zmeny).
- AspectJ - z distribúcie bola odstránená podpora `load-time weavingu` (`aspectjweaver` a `META-INF/aop-ajc.xml`); vstavané aspekty sa spracujú už pri kompilácii, viac v [sekcii pre programátora](#ďalšie-zmeny). Pri použití v MultiWeb inštalácii môžete odstrániť `-javaagent:/www/tomcat/.../aspectjweaver.jar` nastavenie z `JAVA_OPTS` v aplikačnom serveri (#290).
- Export obsahu pre Flash - odstránená bola historická funkcia generovania XML súborov `/flash_xml/{docId}.xml` pri publikovaní stránky. Konfiguračná premenná `exportFlash` už nie je podporovaná a jej definovanie v `SpringConfig` funkciu neobnoví (#293).
- Microsoft SQL Server - ukončená bola podpora verzií starších ako 2012 a odstránená konfiguračná premenná `mssqlUseOldTopQuery`. WebJET CMS vyžaduje Microsoft SQL Server 2012 alebo novší, starý spôsob stránkovania pomocou `TOP` už nie je podporovaný (#293).
- Formulár ľahko a viackrokové formuláre - upravené zobrazenie `tooltip` z pôvodného `i` elementu na štandardný `button`. Je tak splnená požiadavka na prístupnosť - tooltip je dostupný myšou aj klávesnicou (#306).
- Galéria - metóda `sk.iway.iwcm.gallery.GalleryDB.resizePicture(String realPath, String dir)` vracia namiesto `void` výsledok spracovania typu `int`: `0` pri úspechu, inak kód chyby. Po aktualizácii je potrebné prekompilovať závislý Java kód aj JSP súbory, napríklad vyčistením pracovného priečinka konkrétnej aplikácie v Tomcat (#371).
- Viackrokové formuláre - metódy `validateStep` a `runStepInterceptor` rozhrania [FormProcessorInterface](custom-apps/apps/multistep-forms/README.md#rozhranie-formprocessorinterface) dostávajú za `formName` nový parameter `FormSettingsEntity formSettings`. Ak používate vlastnú Java triedu na spracovanie formulárov je potrebné ju upraviť a znova skompilovať. Nastavenia už nemusia načítavať podľa mena formulára, ale dostanete ho priamo (#364).
- Viackrokové formuláre - identifikátor polí sa už generuje z názvu s odstráneným HTML kódom (použije sa len text). Ak máte v názve poľa použité HTM formátovanie pre rádio skupiny, tak znovu uložte **všetky jej možnosti**. Aktualizujte aj podmienky a odkazy na zmenené identifikátory (#396).

#### Ďalšie zmeny

- Font Awesome - spoločné CSS aktualizované z verzie 4.2.0 na 4.7.0, GridEditor používa rovnaké CSS a WOFF2 font z `/admin/skins/webjet8/assets/global/plugins/font-awesome/css/font-awesome.min.css`. Staré odkazy na CSS GridEditora sa pre prihlásených administrátorov presmerujú na spoločné CSS (#405).
- Zmazané staršie nepoužívané súbory/obrázky, skontrolujte si volania stránky 404 a v prípade potreby si potrebné súbory nahrajte zo staršej verzie do vášho projektu (#405)..
- Datatabuľky - tabuľky nastavení majú spoločný prefix `dt_`: `dt_customfields`, `dt_fields` a `dt_tabs`. Existujúca tabuľka `custom_fields` sa pri aktualizácii automaticky premenuje so zachovaním údajov; vlastné SQL dotazy treba upraviť na `dt_customfields` (#58830).
- Datatabuľky - triedy pre [systémové nastavenia](developer/datatables/README.md#systémové-nastavenia) voliteľných polí, polí a kariet boli presunuté pod `sk.iway.iwcm.system.datatable.settings` do podbalíkov `customfields`, `fields` a `tabs`. Vlastný kód a šablóny používajúce tieto triedy vyžadujú aktualizáciu importov a úplných názvov tried (#58830).
- Datatabuľky - pridaný typ poľa [`BUTTON_GROUP`](developer/datatables-editor/standard-fields.md#button_group) pre výber jednej možnosti zo skupiny tlačidiel. Používa štýly administrácie a podporuje aj voľbu **Bez zmeny** pri trojstavových nastaveniach (#58830).
- SBOM - pridané [generovanie spoločného zoznamu Java a npm závislostí](developer/install/sbom.md) vo formáte CycloneDX JSON príkazom `ant -f ant/build.xml sbom`, vrátane tranzitívnych závislostí a validácie reportu.
- [Centrálny generátor noviniek](developer/install/social-media-feed.md) po úspešnom publikovaní odstráni nepoužívané náhľady s 30-dňovou ochrannou lehotou. Zachová obrázky aktuálnych príspevkov aj záložných údajov pre výpadok zdroja (#358).
- Editor stránok - [nastavenie ponuky Štýly](frontend/examples/template-bare/README.md#vyhľadávanie-a-skupiny-štýlov) podporuje metadáta v komentároch `editor.scss` / `editor.css` pre kategórie a ich ikony, vzájomne sa nahrádzajúce skupiny, povolené elementy a základné triedy zachované pri obnovení vzhľadu. Nová ponuka je predvolene zapnutá; nastavením `ckeditor_styleComboEnabled=false` sa obnoví pôvodný výber štýlov (#OSK764).
- AI agenti - pripravená distribúcia WebJET CMS skills cez `npx skills`, vrátane spoločných konvencií a nastavenia projektových pokynov pre Codex, GitHub Copilot a Claude Code. [Návod](custom-apps/skills/README.md) opisuje inštaláciu, aktualizáciu a použitie v starších klientskych projektoch. Pokyny v `AGENTS.md` a tematické referencie v `.github/agents/` boli overené podľa aktuálneho kódu; opisujú používané frameworky, postupy vývoja a testovania aj rozdiely medzi jadrom CMS a klientskymi projektmi (#357).
- Dashboard - pridaný register widgetov, responzívny grid a REST rozhranie na transakčné ukladanie nastavení do `user_settings_admin`. Existujúca tabuľka MySQL/MariaDB sa pri aktualizácii konvertuje na InnoDB. Používanie opisuje [dokumentácia úvodnej obrazovky](redactor/admin/welcome.md), pozadie a označenie prostredia jej [konfigurácia](admin/setup/configuration/dashboard.md). Pravidlá vývoja, kontrakt a dôvody rozhodnutí udržiava projektový skill `wj-dashboard-widget` v `.agents/skills/wj-dashboard-widget/` (#58806).
- Administrácia - odstránená závislosť od [Vue.js](https://vuejs.org). Stromové polia, úvodná stránka, výber oblasti obrázka a monitorovanie servera používajú natívne [web komponenty](developer/frameworks/web-components.md). Globálny objekt `window.VueTools` ani balíky pre Vue už nie sú súčasťou administrácie. Vlastné rozšírenia ich musia nahradiť web komponentmi alebo si Vue zostaviť samostatne (#58722).
- AI asistenti - klientska logika nezávislá od poskytovateľa pre OpenAI, Gemini a OpenRouter, spracovanie streamov, typy požiadaviek/odpovedí a ochrana promptov boli vyčlenené do samostatného artefaktu `com.webjetcms:webjet-ai` a externého [repozitára webjet-ai](https://github.com/webjetcms/webjet-ai). WebJET CMS odovzdáva konfiguráciu cez typovaný adaptér a naďalej zabezpečuje auditovanie, perzistenciu a integráciu používateľského rozhrania. Ide o nekompatibilnú zmenu: pôvodné CMS SPI pre vlastných poskytovateľov a jeho transportné a streamovacie podporné triedy boli odstránené. Vlastných poskytovateľov je nutné migrovať na rozhranie `AiProvider` knižnice a CMS adaptér `LibrarySupportLogic`  (#58670).
- AI poskytovatelia - vlastnú implementáciu je možné [pridať do projektu](custom-apps/apps/ai/assistants/README.md) ako Spring bean `AiProvider`; CMS ju automaticky spojí so vstavanými poskytovateľmi. Konfigurácia a polia editora sú sústredené v jednom adaptéri `LibrarySupportLogic`/`AiAssitantsInterface`. Možnosti generovania obrázkov sa načítajú podľa poskytovateľa, modelu a operácie z knižnice `webjet-ai`, takže sa dynamicky zobrazí iba podporovaný počet, rozmer, kvalita a pomer strán (#58694).
- Dátové tabuľky - pridaný nový typ poľa `OPTIONS` pre [dynamický zoznam hodnôt](developer/datatables-editor/standard-fields.md#options) v editore. Každý riadok obsahuje dva textové polia (kľúč a hodnota), podporuje pridávanie, odoberanie a zmenu poradia pomocou `drag & drop` (#58517).

![](redactor/apps/multistep-form/form-item-editor-advanced.png)

- Dátové tabuľky - rozšírená funkcionalita poľa typu [`OPTIONS`](developer/datatables-editor/standard-fields.md#options) o možnosť pridať prázdnu hodnotu pomocou `allowEmptyOption` (#osk573).
- Dátové tabuľky - HTML editor [`QUILL`](developer/datatables-editor/standard-fields.md#quill) pri úprave zdrojového kódu odstraňuje nadbytočné prázdne odseky (#osk573).
- Dátové tabuľky - HTML editor [`QUILL`](developer/datatables-editor/standard-fields.md#quill) zachováva vnorené obalové elementy `div`. Čistenie prázdnych odsekov sa po novom vykonáva iba na konci ukladanej hodnoty; prázdne odseky medzi obsahom zostávajú zachované (#osk782).
- Dátové tabuľky - pridaný nový typ poľa `ENUMERATION` pre [napojenie na číselníky](developer/datatables-editor/standard-fields.md#enumeration) v editore. Pole ukladá konfiguráciu vo formáte `enumeration-options|ID_CISELNIKA|MENO_STLPCA_TEXTU|MENO_STLPCA_HODNOTY` a umožňuje nastaviť zdroj hodnôt (#58517).
- Dátové tabuľky - [výber priečinka](developer/datatables-editor/field-json.md#možnosti-classname) cez pole `dt-tree-dir-simple` pri obmedzených právach správne zobrazuje nastavený koreňový priečinok aj neaktívnych rodičov povolených priečinkov a rešpektuje konfiguračnú premennú `fbrowserShowOnlyWritableFolders`. Pridaný atribút `data-dt-field-writableOnly` umožňuje obmedziť výber iba na priečinky s právom na zápis (#58317-17).

![](redactor/apps/multistep-form/form-item-editor-advanced-enum.png)

- AspectJ - historické aspekty `CloudFilter`, `SqlPerformance` a `AspectException` vo formáte `.aj` boli migrované na Java triedy s anotáciou `@Aspect`. Gradle najskôr skompiluje zdrojové kódy cez `javac`, ktorý spustí anotačné procesory Lombok/MapStruct, a plugin `io.freefair.aspectj.post-compile-weaving` následne spracuje bajtový kód pomocou `AspectJ weaving`. Odstránená bola duplicitná Ant/AJC kompilácia aj lokálne kópie build knižníc; Ant balenie používa výstup z Gradle a úlohy `Delombok`. `CloudFilter` používa `execution pointcut` a príslušný `advice` sa pri kompilácii vloží do `GroupsDB` a `DocDB`, takže sa filtrovanie aplikuje aj pri volaní z JSP skompilovaných bez LTW. Doplnené boli regresné testy a aktualizovaná [dokumentácia nasadenia](developer/install/deployment.md#kompilácia-java-a-aspectj) (#290).
- Logovanie - do [Logback MDC](https://logback.qos.ch/manual/mdc.html) doplnený atribút `sessionId` a prihlasovacieho mena používateľa `userLogin` (#OSK526).
- Aktualizovaná knižnica [Tabler Icons](https://tabler.io/icons) na verziu 3.44.0, vyriešený problém so súčasným používaním `Outline` a `Filled` sád (#58509).
- Web stránky - ak potrebujete mať prázdny prvý riadok v konfiguračnej premennej `imageMagickCustomParams*` pre [nastavenie vlastných parametrov](redactor/apps/gallery/README.md#vlastné-parametre-imagemagick) `ImageMagick` zadajte hodnotu `---`.
- Prekladové kľúče - upravené auditovanie chýbajúcich prekladových kľúčov - vylúčené auditovanie ak sa neskôr testuje, či kľúč skutočne existuje (#261).
- Testovanie - pridané [automatizované nahrávanie prezentačných videí](developer/testing/video.md) pomocou CodeceptJS a Playwright. Video scenáre vytvárajú kvalitný WebM výstup so syntetickým kurzorom, prirodzenou dráhou pohybu a reprodukovateľným priebehom kliknutí. Hovorené slovo je možné zo scenára automaticky vygenerovať cez ElevenLabs API ako MP3 súbor s nastaviteľným modelom a hlasom (#299).
- Konfigurácia - z tried `Constants` a `ConstantsV9` boli odstránené zastarané konfiguračné premenné. Ak ich vo svojom projekte používate môžete si do vášho `SpringConfig` pridať potrebnú definíciu:

```java
		setString("smsSendCmd", "", MOD_SMS,
				"Format pre odosielanie SMS, pre Orange:email e2sms@e2sms.orange.sk smtp.iway.sk tomas.kosec@interway.sk, pre T-Mobile:email sms.eurotel.sk obsidian.interway.sk");
		setString("smsSendInternational", "", MOD_SMS, "Format cisla pre SMS, moze mat hodnoty ++42, +42, 42");
		setInt("smsSendMaxlength", 140, MOD_SMS, "maximalna dlzka SMS spravy");
		setString("syncRemoteServer", "", "sync", "Adresa servera, s ktorym sa tento synchronizuje");
		setString("multilang", "", MOD_CONFIG, "overwrite string na ziskanie moznych hodnot MultilangDB");
		setBoolean("editorEnableXHTML", true, MOD_OBSOLETE, "xhtml mode for Struts framework");
		setBoolean("usrLogonRequireSMS", false, "user;security",
				"ak je true, tak prihlasenie na stranke vyzaduje SMS autorizaciu, vyzaduje nastavenie modulu SMS");
		setString("fbrowserFileEditor", "editarea", MOD_OBSOLETE, "typ editora suborov - normal, alebo editarea");
		setString("chartColors", "#5C5CF7,#F75C5C,#5CF75C,#FFC165,#E463E4,#A13600,#55FFFF,#FFAFAF,#B10505,#065BD8",
				"stat;config", "farby ciar a textov pre grafy statistiky (Open Flash Chart)");
		setString("mapGoogleLicense", "", "map", "predvoleny licencny kluc pre google mapy");
		setBoolean("magzillaChangeEmailRecipients", true, MOD_MAGZILLA,
				"flag ci sa v magzille pri commente k bugu zobrazi moznost zmenit komu sa posle email, alebo sa nezobrazi a maily sa poslu podla default nastaveni");
		setString("magzilla_mail_sufix", "interway.sk", MOD_MAGZILLA, "suffix emailu pre komunikaciu s magzillou");
		setString("magzilla_web", "", MOD_MAGZILLA,
				"base URL adresa pre magzilla stranky (napr. http://www.interway.sk/helpdesk)");
		setString("magzilla_attachments_dir", "/files/helpdesk/", MOD_MAGZILLA, "adresar pre prilohy magzilly");
		setString("mgz_mailbox", "INBOX", MOD_MAGZILLA, "udaje pre mail parser helpdesku - priecinok s inboxom");
		setString("mgz_user_name", "", MOD_MAGZILLA, "udaje pre mail parser helpdesku - prihlasovacie meno");
		setString("mgz_host", "", MOD_MAGZILLA, "udaje pre mail parser helpdesku - adresa POP3 servera");
		setInt("mgz_port", -1, MOD_MAGZILLA, "udaje pre mail parser helpdesku - port POP3 servera");
		setBoolean("mgz_use_ssl", false, MOD_MAGZILLA,
				"udaje pre mail parser helpdesku - pouzitie SSL pri pristupe k POP3 serveru");
		setString("mgz_password", "", MOD_MAGZILLA, "udaje pre mail parser helpdesku - heslo");
		setString("mgz_client_type", "pop3", MOD_MAGZILLA, "udaje pre mail parser helpdesku - typ pripojenia");
		setString("mgz_strings",
				"__________ Informacia od ESET NOD32 Antivirus|--\nS pozdravom|<br>--\n<br>|<pre class=\"moz-signature\"|<p class=MsoAutoSig>",
				MOD_MAGZILLA, "zoznam retazcov oddelenych znakom | za ktorymi sa povazuje sprava za ukoncenu");
		setString("mgz_subjects", "Re:|Fwd:|FW:", MOD_MAGZILLA, "prefixy, ktore sa odstranuje z predmetu spravy");
		setString("mgzManagerGroupName", "Prava-manazeri", MOD_MAGZILLA, "Nazov hlavnej skupiny manazerov");
		setString("mgzClientGroupName", "HD Klienti", MOD_MAGZILLA, "Nazov hlavnej skupiny klientov");
		setString("mgzSolverGroupName", "Prava-solveri", MOD_MAGZILLA, "Nazov hlavnej skupiny solverov");
		setString("mgzTesterGroupName", "Prava-testeri", MOD_MAGZILLA, "Nazov hlavnej skupiny testerov");
		setString("mgzManagerBugViews", "managerAllBugs,managerWaitingBugs,allNewBugs,allBugs,notSolvedBugs,solvedBugs",
				MOD_MAGZILLA,
				"predvolene pohlady bugov generovane do selectBoxu v MagZille pri parametri allowBugs=all, generuju sa do selectBoxu podla poradia - pre manazera");
		setString("mgzClientBugViews", "clientAllBugs,clientWaitingBugs,clientSolvedBugs", MOD_MAGZILLA,
				"predvolene pohlady bugov generovane do selectBoxu v MagZille pri parametri allowBugs=all, generuju sa do selectBoxu podla poradia -  pre klienta");
		setString("mgzSolverBugViews", "assignedSolverBugs,allNewBugs,notSolvedBugs,solvedBugs", MOD_MAGZILLA,
				"predvolene pohlady bugov generovane do selectBoxu v MagZille pri parametri allowBugs=all, generuju sa do selectBoxu podla poradia - pre solvera");
		setString("mgzTesterBugViews", "assignedTesterBugs,newTesterBugs,allTesterBugs,notSolvedBugs,solvedBugs",
				MOD_MAGZILLA,
				"predvolene pohlady bugov generovane do selectBoxu v MagZille pri parametri allowBugs=all, generuju sa do selectBoxu podla poradia - pre testera");
		setString("microsite_web", "", MOD_MICROSITE,
				"base URL adresa pre microsite stranky (napr. http://www.interway.sk/microsite)");
		setInt("KurzyDBCacheInMinutes", 60, "kurzy;performance", "default nastavenie poctu minut, pre KurzyDB");
		setBoolean("magmaSaveAttendance", false, "magma",
				"Nastavenim na true sa bude zaznamenavat prihlasenie pouzivatela do prace");
		setString("magma_defaultApproverEmail", "", "magma",
				"email adresa pre schvalovanie dovoleniek ak nie je nikto nastaveny");
		setString("magma_holidaysApproveCC", "", "magma",
				"CC email so spravou o schvaleni dovolenky (napr. email ekonomky)");
		setString("magmaCalendarLoginEnabled", "", "magma",
				"ciarkou oddeleny zoznam IP adries z ktorych sa zaznamena prichod a odchod do prace (aby sa nezaznamenal prichod do prace napr. z domu");
		setString("usersPositionListReport", "", MOD_MAGZILLA,
				"Pre helpdesk definuje zoznam pozicii zamestnanca, pre ktore sa budu generovat reporty. Jednotlive pozicie sa oddeluju znakom |.");
		setString("magma_meetingUserGroup", "", "magma",
				"Názov skupiny z ktorej sa budú zobrazovat pouzivatelia pri vytvarani schodzky");
		setString("magzilla_private_web", "", MOD_MAGZILLA,
				"interna base URL adresa pre magzilla stranky(napr. http://intra.iway.sk/helpdesk)");
		setString("magzillaNotifyOnTicket", "", MOD_MAGZILLA,
				"Zoznam bodkociarkou oddelenych zaznamov v tvare id ticketu:email napr. (5555:helpdesk@iway.sk;). Nasledne ak si pouzivatel prida ticket 5555 do kalendara, odosle sa mail na helpdesk@iway.sk");
		setBoolean("webdavActive", false, "webdav", "Určuje či je prístup cez WebDav aktívny");
		setString("webdavUrlPrefix", "webdav", "webdav", "Určuje prefix cez ktorý je WebDav pristupny napr 'webdav' ");
		setString("webdavSharedDirectories", "/css/;/jscripts/;/files/;/images/", "webdav",
				"Urcuje, ktore adresare su pristupne cez WebDav. Priklad : /images/;/files/;");
		setString("mgzAutoreplyWords", "Out Of Office|Automatická odpoveď|AutoReply", MOD_MAGZILLA,
				"Slovička, ktorými sa definujú autoreply maily v predmete správy. Takéto správy sa odstraňujú. Pokiaľ je hodnota prázdna, tak sa funkcia odstraňovania takýchto e-mailov vypne.");
		setString("magzillaAutomaticChangeStatus", "RIESI SA,In progress", MOD_MAGZILLA,
				"Automatická zmena statusu ticketu pri vytvorení nového záznamu do kalendára z prostredia helpdesk v intranete");
		setBoolean("dragDropUploadEnabled", true, MOD_OBSOLETE,
				"Povolenia Drag & Drop nahrávania súborov z desktopu do WebJETu vo FireFoxe");
		setBoolean("googleDocsEnabled", false, "Googel Docs",
				"Ak je nastavene na true, spristupni sa upload a otvorenie prilohy v ticketoch cez Google Docs.");
		setString("googleDocsConsumerKey", "", "Googel Docs",
				"Kluc pre domenu, cez ktoru sa bude ku Google Docs pristupovat. Ak je prazdne, Google Docs v tiketoch nie je pristupny.");
		setString("googleDocsConsumerSecret", "", "Googel Docs",
				"Secret pre domenu, cez ktoru sa bude ku Google Docs pristupovat. Ak je prazdne, Google Docs v tiketoch nie je pristupny.");
		setString("mgzBugErrorStrings", "bug,chyba", MOD_MAGZILLA, " Vyhladavane texty pri nefakturovanom case");
		setBoolean("zmluvyApprovEditChanges", false, "zmluvy",
				"Pokial je nastavena hodnota na true, tak editovanu zmluvu bude treba opatovne schvalit na publikaciu. E-mail o zmene sa posle schvalovatelom ci je hodnota true alebo false.");
		setBoolean("portalStartup", false, "portal", "Spustanie portalu pri starte WJ");
		setString("AngularCDNVersion", "2.0.0-beta.0");
		setBoolean("sassCompilerEnabled", false, MOD_CONFIG,
				"nastavenim na true, sa zapne kompilacia sass a scss suborov");
		setString("AngularCDNVersion", "", "angular", "Verzia angular.io ktora sa ma vlozit do stranky");
		setString("emailAttachmentsPublisher.pop3.host", "", "emailAttachmentsPublisher", "adresa na pop3");
		setString("emailAttachmentsPublisher.pop3.user", "", "emailAttachmentsPublisher", "pouzivatel na pop3");
		setString("emailAttachmentsPublisher.pop3.password", "", "emailAttachmentsPublisher", "heslo na pop3");
		setBoolean("zmluvyEnableVo", false, "zmluvy",
				"Ak je nastavena na true, tak sa budu zobrazovat aj skupiny pre verejne obstaravanie.");
```

- Dátové tabuľky - upravená validácia povinných polí typu [`DATE` a `DATETIME`](developer/datatables-editor/standard-fields.md#date). Umožňuje to vymazať nastavenú hodnotu dátumu alebo čísla v editore - pôvodne sa pri prázdnej hodnote zachovala hodnota v uloženej entite (#58770).
- Dátové tabuľky - validačná chyba poľa [`QUILL`](developer/datatables-editor/standard-fields.md#quill) zároveň zvýrazní okraj nástrojovej lišty aj editora (#58770).
- Dátové tabuľky - pri duplicitnej hodnote, pokuse vymazať či zmeniť záznam, na ktorý odkazujú ďalšie záznamy, prázdnej hodnote pre `NOT NULL` stĺpec sa zobrazí zrozumiteľnejšia chybová správa (#58770).

![meme](_media/meme/2026-40.jpg ":no-zoom")

## 2026.18

> WebJET CMS 2026.18 prináša **schvaľovanie zmien priečinkov** s podporou viacúrovňového schvaľovania a **testovanie prístupnosti** integrované priamo do automatizovaných testov.
>
> V editore stránok môžete teraz **maximalizovať dialógové okná** pri nastavovaní aplikácií, vkladaní obrázkov či odkazov. Nastavenie aplikácie zároveň získalo nové možnosti pre atribúty prístupnosti (aria) a **vlastné CSS štýly** zobrazenia.
>
> V oblasti bezpečnosti pribudla **podpora prihlasovania cez OAuth2/Keycloak/Google/Facebook** a **Prístupové kľúče** (PassKey/WebAuthn), spolu s vylepšeniami pre stabilnejšiu prevádzku v klastrovom prostredí.

!>**Upozornenie:** Verzia určená pre `jakarta namespace`, vyžaduje aplikačný server Tomcat 11, používa Spring verzie 7. Pred aktualizáciou [skontrolujte požiadavky](install/versions.md#zmeny-pri-prechode-na-jakarta-verziu).

### Prelomové zmeny

- Vyžadovaný je aplikačný server Tomcat 11, verzia 10 už nie je podporovaná (#58385).
- Odstránené historické aplikácie `/components/adresar/editor_component.jsp` a `/components/sharing_icons/editor_component.jsp`, ktoré sa už nepoužívali. Ak ich chcete naďalej používať, stiahnite si z platformy [GitHub](https://github.com/webjetcms/webjetcms/tree/hotfix/2026.0-main/src/main/webapp/components) (#57409).

### Webové stránky

- Schvaľovanie - pridané [schvaľovanie zmien priečinkov](redactor/webpages/approve/README.md) vrátane schvaľovanie vytvorenia, editácie a zmazania priečinka. Schvaľovateľ dostane email s prehľadom zmien a možnosťou schváliť alebo zamietnuť zmenu. Podporované je aj viacúrovňové schvaľovanie (#58405).

![](redactor/webpages/approve/approve-group-page.png)

- Schvaľovanie priečinkov - v karte `Na schválenie` pridané pod-karty `Dokumenty` a `Priečinky` pre oddelené zobrazenie stránok a priečinkov čakajúcich na schválenie (#58405).
- Schvaľovanie priečinkov - pridané zobrazenie stĺpca s dátumom schválenia/zamietnutia a menom schvaľovateľa v histórii zmien priečinkov (#58405).
- Aplikácie - pridaná možnosť nastaviť [štýly zobrazenia aplikácie](redactor/webpages/working-in-editor/README.md#karta-zobrazenie). Môžete tak nastaviť napríklad odsadenie aplikácie v stránke, šírku alebo rôzne štýly zobrazenia, ale aj informácie pre čítačku pre slabozrakých návštevníkov (#osk418).

![](custom-apps/appstore/common-settings-tab.png)

- Editor stránok - do dialógového okna [Odkaz a Tlačidlo](redactor/webpages/working-in-editor/README.md#tlačidlá) pridaná karta s rozšírenými nastaveniami ako ID, titulok, popis pre čítačky (aria-label) a podobne (#osk115).
- Ninja - pridané pole `canonical` ako [voliteľné pole Q](frontend/ninja-starter-kit/ninja-jv/page/README.md#informácie-o-stránke) pre nastavenie kanonickej URL adresy stránky. V prípade, že je pole prázdne, použije sa URL adresa stránky. Hodnotu v šablóne získate ako `${ninja.page.canonical}`. Pridá do URL parameter `page`, ak existuje, pre zobrazenie správnej strany v zozname noviniek (#OSK149, #54273-88).
- Page Builder - opravené presúvanie okna pre vloženie blokov, opravené prekrývanie výberu režimu editora, zapracované UX pripomienky (#58353).
- Zjednotené používanie nástroja `ImageMagick` pre zmenu veľkostí obrázkov medzi galériou a `/thumb servlet` (#osk396).
- Pridaná podpora vkladania obrázkov vo formáte `webp` vrátane zápisu pri zmene veľkosti pomocou natívnej knižnice `libwebp` cez `ImageIO` (#osk396).
- Pridané konfiguračné premenné `imageMagickCustomParams*` pre [nastavenie vlastných parametrov](redactor/apps/gallery/README.md#vlastné-parametre-imagemagick) `ImageMagick` operácií podľa typu operácie a formátu obrázka (#osk396).
- Aplikácie - doplnená možnosť **maximalizovať a minimalizovať** okno pre **vkladanie aplikácií, obrázku, odkazov** atď. do stránky (#57409).
- Pridaná podpora pre automatické obnovenie všetkých previazaných (zrkadlených) stránok a priečinkov z koša, keď jedna z nich bola obnovená (#osk423).
- Priečinok - pridaná možnosť nastaviť HTML kód novej stránky z lokálneho Systém/Šablóny priečinka, pôvodne sa zoznam stránok čítal podľa konfiguračnej premennej `tempGroupId` (#57409).
- Upravené názvoslovie [voliteľných polí](frontend/ninja-starter-kit/ninja-jv/page/README.md) pre SEO hodnoty (#228).
- Pridaná ikona na presun [kurzoru na ťažko dostupné miesto](redactor/webpages/working-in-editor/README.md#vkladanie-textu-na-ťažko-dostupné-miesta), ako napríklad za poslednú SVG ikonu v riadku a podobne (#osk105).

![](redactor/webpages/working-in-editor/wjmagicline-append.png)

### Aplikácie

Prerobené nastavenie vlastností aplikácií v editore zo starého kódu v `JSP` na `Spring` aplikácie. Aplikácie automaticky získavajú aj možnosť nastaviť [zobrazenie na zariadeniach](custom-apps/appstore/README.md#podmienené-zobrazenie-aplikácie). Dizajn je v zhode so zvyškom WebJET CMS a dátových tabuliek (#57409).

- [Anketa ľahko](redactor/apps/inquiry/inquiry-simple.md)

![](redactor/apps/inquiry/inquiry-simple-tab-basic.png)

- [Mapa](redactor/apps/map/README.md)

![](redactor/apps/map/map-editor.png)

- [Odporúčania](redactor/apps/app-testimonials/README.md)

![](redactor/apps/app-testimonials/editor-style.png)

- [Predpripravené bloky (HTMLBox)](redactor/apps/htmlbox/README.md)

![](redactor/apps/htmlbox/editor-block.png)

- Video - pridaná možnosť nastaviť [CSS triedy pre pomer strán videa](redactor/apps/video/README.md#konfigurácia), možnosti zobrazené v aplikácii sa nastavujú cez konfiguračné premenné `videoClasses`, `videoWrapperClass` a `videoItemClass` (#osk496).

### Formuláre

- Pridaná karta [Štatistika](redactor/apps/multistep-form/stat.md) pre zobrazenie odpovedí formulárov vo forme grafov (#58333).

![](redactor/apps/multistep-form/stat-section.png)

- Pre viackrokové formuláre pridaný stĺpec **Trvanie vyplnenia**, ktorý zobrazuje ako dlho trvalo vyplnenie formuláru používateľom (čas od jeho zobrazenia po odoslanie) (#58333).
- Viackrokové formuláre - pridaná podpora pre podmienené zobrazenie/validovanie položky formulára na základe vytvorených podmienok. Viac v časti [Podmienené zobrazenie/validovanie položky](redactor/apps/multistep-form/README.md#podmienené-zobrazenievalidovanie-položky) (#58477).

### Galéria

- Pridaná možnosť presúvať priečinky galérie priamo v editore zmenou nadradeného priečinka. Podrobnosti nájdete v časti [správa štruktúry](redactor/apps/gallery/structure.md) (#58433).
- Vylepšené spracovanie presunu priečinkov galérie s cieľom zabrániť vzniku neplatných odkazov. Viac informácií v časti [premiestnenie priečinku Galérie](redactor/apps/gallery/structure.md#premiestnenie-priečinku-galérie) (#58433).
- Pridaná podpora pre filtrovanie priečinkov galérií podľa aktuálneho ale aj pôvodného/súborového názvu priečinka galérie v stromovej štruktúre (#58445).
- Pridaná podpora pre [zobrazenie pôvodného/súborového názvu priečinka](redactor/apps/gallery/structure.md#nastavenie-zobrazenia-stromovej-štruktúry) galérie v stromovej štruktúre. Meno priečinka na disku môže byť iné ako pekné meno zadané vo vlastnostiach galérie (#58445).

![](redactor/apps/gallery/jstree-settings.png)

### Manažér dokumentov

- Pridané zobrazenie hodnoty **Globálne Id** pre dokumenty (#58357).
- Pridaná možnosť zvoliť dokumenty k zobrazeniu v aplikácii pomocou ich `globalId` hodnoty vo vnorenej tabuľke, viac v časti [Karta - Vybrané dokumenty](redactor/files/file-archive/file-archive-app.md#karta---vybrané-dokumenty) (#58357).

### Prístupnosť

- Pridané [automatizované testovanie prístupnosti](developer/testing/a11y.md) pomocou knižnice `axe-core` v CodeceptJS. Scenáre pre vybrané časti administrácie kontrolujú pravidlá WCAG 2.0, 2.1 a 2.2 podľa nastavených tagov (#58389).
- Zlepšená prístupnosť / opravené WCAG chyby na stránkach:
  - Prihlásenie do administrácie (#58389-2).
  - Úvod / menu položky / hlavička (#58389-3).
  - Zlepšené kontrasty farieb v chybových správach a hláseniach (#58389-4).
  - Dátové tabuľky, editor (#58389-4).
- Rozšírené a11y testy o nové scenáre pre správcu súborov, monitorovanie, štatistiky, nahrávanie súborov, správu používateľov a správu webových stránok v administrácii. Metóda `a11y.check()` podporuje parameter `context` pre obmedzenie kontroly na konkrétnu časť stránky vrátane vnorených `iframe` elementov (#58389-5).

### Iné menšie zmeny

- Galéria - pridaná podpora priesvitnosti v `png/webp/gif` obrázkoch pri zmene ich veľkosti, ak sa nepoužíva [ImageMagick](redactor/apps/gallery/README.md#možné-konfiguračné-premenné) (#osk396).
- GitHub pipeline - po `merge pull request` sa automaticky vygeneruje príspevok na sociálne siete pomocou LLM (GitHub Copilot / Google Gemini) a pridá sa ako komentár k danému `pull request` spolu s prípadnými fotkami obrazovky z dokumentácie (#177).
- Skripty - pridaná možnosť nastaviť, či sa má skript vkladať v editore stránok v režime PageBuilder (#58349).
- Skripty - pridaný atribút [Poradie vkladania](redactor/apps/insert-script/README.md) pre nastavenie poradia vkladania skriptov v rámci rovnakej pozície. Predvolená hodnota pre existujúce skripty je 10, pri novom skripte sa automaticky nastaví na najvyššiu hodnotu + 10 (#osk387).
- Editor stránok - opravené určenie priečinka pre nahrávanie obrázkov/súborov pri novej/ešte neuloženej web stránke s duplicitným názvom: priečinok teraz zodpovedá skutočnej URL adrese stránky vrátane prípony `-2`, `-3` atď (#58361).
- Zrkadlenie štruktúry - pridaná možnosť generovať [odkazy na jazykové mutácie](redactor/apps/docmirroring/README.md#nastavenie-atribútu-hreflang) v hlavičke stránky pomocou aplikácie `hreflang.jsp`, odkazy obsahujú atribút `hreflang` pre lepšiu SEO optimalizáciu jazykových verzií (#58357).
- Stromová štruktúra - pridané automatické posunutie na aktuálne zvolený prvok v stromové štruktúre (#58433).
- Aplikácie - pridaná možnosť skryť polia/karty v editore aplikácie pomocou konfiguračnej premennej `appHideFields`. Viac sa dočítate v časti [Skrývanie polí/kariet](custom-apps/appstore/README.md#skrývanie-políkariet) (#58433).
- `imageradio` - pridaná možnosť nastaviť pole typu `imageradio` ako `disabled` (#58333).
- Dizajn všetkých grafov v celom projekte bol prerobený z tmavého na svetlý režim pre lepšie zladenie dizajnu (#58333).

![](developer/frameworks/charts/frontend/line-chart.png)

- Aplikácia `Tooltip` premenovaná na Nápovedy (#205).
- Štatistika návštevnosti - upravené filtrovanie podľa priečinka. Používateľ môže zvoliť ľubovoľný priečinok aj z iných domén, ak nemá obmedzené práva na priečinky alebo ak má právo **Zobraziť štatistiku pre všetky priečinky** (#58453).
- Používatelia - upravená možnosť vidieť všetky priečinky v nastavení **Práva na adresáre a stránky**, ak má administrátor právo **Správa administrátorov**. Priečinky sú zobrazené aj v prípade, že administrátor má sám obmedzené práva na priečinky (#58453).

### Oprava chýb

- `imageradio` - opravené zobrazenie poľa typu `imageradio` v editore datatabuľky (#58333).
- Webové stránky - opravené obnovenie stránky, ktorá bola vytvorená cez zrkadlenie a nemala historický záznam, ktorý sa dal použiť na obnovenie (#208).
- Webové stránky - pri obnovení stránky z koša sa použije historická verzia aby sa zachoval jej pôvodný stav pred vymazaním (#208).
- Tlačidlo - opravená možnosť nastaviť vlastnosti tlačidla ktoré je zakázané (atribút `disabled=disabled`) (#209).
- Fotogaléria - opravené vyhľadávanie v priečinkoch (#58433).
- Súbory - doplnené zachovanie `.min.js` a `.min.css` v názve súboru pri nahratí do `/files,/images` priečinkov (#213).

### Výkon

- Upravený `PkeyGenerator` pre režim cluster `auto`. Metóda `allocate` obalená do transakcie (`setAutoCommit(false)`) s opakovaním pri `deadlock`. Zlepšené získanie bloku aj v režime cluster `auto`, čím sa znižuje počet prístupov do databázy a riziko `deadlock`. Navýšenie a čítanie hodnoty `pkey_generator` prebieha v jednom atomickom SQL dotaze, čo zabraňuje prideleniu rovnakého bloku viacerým uzlom clustra. Používajú sa databázovo špecifické SQL príkazy (#213):

| Databáza | SQL príkaz | Minimálna verzia |
| --- | --- | --- |
| MySQL | `LAST_INSERT_ID(expr)` | 3.23+ |
| MariaDB | `LAST_INSERT_ID(expr)` | 5.1+ (všetky GA) |
| Microsoft SQL Server | `UPDATE ... OUTPUT inserted` | 2005+ |
| PostgreSQL | `UPDATE ... RETURNING` | 8.2+ |
| Oracle | `RETURNING value INTO` | 10g+ |

- `SeoManager` a `ClusterRefresher` tolerujú databázový `deadlock` pri `UPDATE/DELETE` operáciách bez chybového logu (#213).
- Režim cluster `auto` - pridaná konfiguračná premenná `clusterAutoRandomDelay` pre [náhodné oneskorenie štartu](install/config/README.md#režim-auto) niektorých úloh, aby sa znížilo riziko súbežných databázových konfliktov medzi uzlami clustra (#213).

### Bezpečnosť

- Pridaný súbor `.github/SECURITY.md` so [zodpovedným oznamovaním zraniteľností](sysadmin/responsible-disclosure/README.md) (#187).
- Aktualizované knižnice `AspectJ, Eclipselink, slf4j, GoPay` (#57793).
- Verzia `SpringSecurity` zvýšená na verziu 7 (#56665).
- Pridaná možnosť prihlasovania sa cez [OAuth2/Keycloak/Google/Facebook...](install/oauth2/oauth2.md) (#56665).

<div class="video-container">
    <iframe width="560" height="315" src="https://www.youtube.com/embed/q8xs3qDq-G4" title="YouTube video player" frameborder="0" allow="accelerometer; autoplay; clipboard-write; encrypted-media; gyroscope; picture-in-picture" allowfullscreen></iframe>
</div>

- Odstránené nepoužívané knižnice `lodash,pdfmake`, aktualizovaný zoznam `dependency-check-suppressions`, opravená prvotná inštalácia (#204).
- Opravené spracovanie neplatného hesla pri API/BASIC autentifikácii po prechode na `Spring Security 7`, aby sa chyba `password encoder` nepremenila na internú výnimku a požiadavka sa korektne zamietla (#58369).
- Pridaná podpora prihlasovania do administrácie cez [Prístupové kľúče](redactor/admin/logon.md#použiť-prístupový-kľúč) `PassKey/WebAuthn` (#58369).

![](redactor/admin/passkey-logon.png)

- Používatelia - ak vytváraní nového používateľa alebo jeho editácii do poľa heslo zadáte znak `*` vygeneruje sa nové bezpečné heslo a zobrazí sa vám v notifikácii (#58369).
- [Skupiny práv](admin/users/perm-groups.md) - pridaná možnosť nastaviť príznak **Prístup ku všetkým adresárom web stránok** a **Prístup ku všetkým priečinkom súborového systému**, ktoré pri prihlásení prepíšu sčítané práva z ostatných skupín a poskytnú používateľovi neobmedzený prístup k web stránkam, alebo súborom (#osk422).
- Aktualizovaná knižnica `Datatables.net/Editor` z verzie `2.2.2/2.3.2` na `2.3.7/2.5.2` (#206).

### Dokumentácia

- Upravený automatický prekladač pre použitie Google Translator API v3 (#58301).
- Anglická verzia dokumentácie nanovo preložená (#58301).

### Pre programátora

- AI - nový `AI skill` pre opravu A11Y/WCAG chýb, stačí použiť nástroj `/wj-accessibility`.
- Aktualizované závislosti na minimálne požiadavky pre Tomcat 11 (Tomcat 10 už nie je podporovaný). `Stripes` validácie - upravené vykonávanie EL výrazov z odstráneného `jakarta.servlet.jsp.el` na `jakarta.el` kvôli kompatibilite s `jakarta.servlet.jsp-api:4.0.0` (#58385).
- Aktualizovaný spôsob zobrazenia API dokumentácie na štandard [OpenAPI 3.0](https://www.openapis.org/). Dokumentácia je dostupná na adrese `/admin/swagger-ui/index.html` pre používateľov, ktorí majú právo na editáciu administrátorov (#57793).
- Administrácia - zmenený `build` súborov administrácie z `webpack` na `rspack`, ktorý je výrazne rýchlejší (#206).
- Administrácia - zjednotené generovanie `PUG` šablón pre `watch` a `prod`, odstránené nepoužívané `npm` build závislosti a historické `webpack` skripty (#206).
- Administrácia - doplnené automatické obnovenie otvorenej stránky pri `npm run watch` po zmene `JS/CSS/PUG` súborov (#206).
- Administrácia - pridaný skript `npm run analyze` s HTML reportom veľkosti použitých knižníc (#206).
- Datatabuľky - pridaný nový typ udalosti `DatatableColumnsEvent`, na ktorý je možné počúvať a dynamicky upraviť definíciu stĺpcov pred inicializáciou tabuľky. Viac sa dozviete v časti [Udalosť DatatableColumnsEvent](developer/backend/events-datatable.md#udalosť-DatatableColumnsEvent) (#58433).
- Doplnená knižnica `Jackson v3`, niektoré JSON objekty nemusí serializovať správne pokiaľ nemajú správne `Java Bean` meno (napr. `setcookieId` bez veľkého `C`, alebo `set__rowNum__`). Najlepšie riešenie je správne nastaviť meno premennej, prípadne použiť anotáciu typu `@JsonProperty("__rowNum__")` aj na `getter/setter` (#58369).
- Galéria - upravené volanie knižnice ImageMagick, zmenené API pre jeho volanie na `ImageTools.executeImageMagick(...)` (#osk396).
- Grafy - nástroj/knižnica [chart-tool.js](../../src/main/webapp/admin/v9/src/js/libs/chart/chart-tools.js) na prácu s `amcharts` grafmi bol aktualizovaný, priali sa nové funkcionality, nové grafy a vylepšila sa logika (#58333).
- Grafy - pridaná nová trieda/knižnica [stats-by-charts.js](../../src/main/webapp/apps/_common/charts/stats-by-charts.js) na rýchle vytváranie celých sekcií štatistík s využitím [chart-tool.js](../../src/main/webapp/admin/v9/src/js/libs/chart/chart-tools.js) na vytváranie grafov (#58333).
- Hlavičkové záložky - pridaná podpora pod-kariet cez funkciu `WJ.headerSubTabs()` pre vnorené karty v zozname Neschválené vo webových stránkach (#58405).
- Odstránená anotácia `@Temporal` na dátumových stĺpcoch v databázových entitách, odporúčané riešenie je pre nové entity používať `java.time.*` typy. Zdá sa, že Eclipselink/JPA správne deteguje typ `Date` ako dátum a čas a anotácia nie je potrebná. Odporúčame po aktualizácii skontrolovať správanie dátumových polí (#57793).
- Trieda `PageListHolder/MutableSortDefinition` je v Spring 7 `Deprecated`, ako priamu náhradu môžete použiť našu implementáciu `PagedListHolder/SortDefinition` z package `sk.iway.iwcm.system.datatable` (#57793).
- Webové stránky - obnovenie z koša - doplnené [publikovanie udalostí](developer/backend/events.md) `ON_RECOVER` a `AFTER_RECOVER` pre obnovu stránok a priečinkov z koša (#161).
- Webové stránky - doplnená možnosť upraviť karty okne [Štýl pri použití PageBuilder](frontend/page-builder/blocks.md#podporný-javascript-kód) volaním funkcie `window.pbBuildTabMenu`. Viete tak pre zákazníka zobraziť len relevantné karty a nastavenia bloku (#58345).
- Webové stránky - doplnená možnosť volať [vlastnú funkciu pre čistenie HTML kódu](frontend/page-builder/blocks.md#podporný-javascript-kód) po vložení z `Microsoft Office` alebo pri získaní HTML kódu (#OSK49).
- `WebjetEvent` – pridaná možnosť nastaviť používateľa typu `Identity` priamo do udalosti. Vhodné pri spracovaní udalostí, kde je potrebný používateľ, ale nie je dostupný `context` alebo `request` (#OSK423).
- `WJ.openIframeModal` - pridaná možnosť presúvať dialógové okno uchopením za hlavičku (drag & drop), maximalizovať/minimalizovať okno a definovať vlastné tlačidlá v pätičke cez parameter `buttons` (#58405).

![meme](_media/meme/2026-18.jpg ":no-zoom")

## 2026.0.x

> Opravná verzia pôvodnej verzie 2026.0.

- Bezpečnosť - pri zapnutom dvojstupňovom overovaní WebJET dokončí prihlásenie do administrácie až po overení kódu. Platí to aj po vynútenej zmene hesla.
- Bezpečnosť - pri zapnutí [dvojstupňového overovania](redactor/admin/logon.md#nastavenie-dvojstupňového-overovania) WebJET predvolene vyžaduje aktuálne heslo a kód z novej aplikácie. Nastavením [`2factorAuthAllowEnrollmentWithoutPassword=true`](sysadmin/pentests/README.md#pravidlá-hesiel) vypnete požiadavku na heslo pre všetkých administrátorov. Výmena zariadenia vyžaduje kódy z pôvodnej aj novej aplikácie. Vypnutie vyžaduje kód z aktuálnej aplikácie (#480).
- Administrácia - pri `2factorAuthEnabled=false` sa odkaz na nastavenie dvojstupňového overovania nezobrazuje ani v pôvodnom rozhraní WebJET 8 (#480).
- Bezpečnosť - pri [obnove hesla](redactor/admin/password-recovery/README.md#ak-e-mail-neprišiel) v administrácii aj v zákazníckej zóne WebJET kontroluje doménu v odkaze. **Bez dôveryhodnej domény nevytvorí token ani neodošle e-mail.** Pred aktualizáciou skontrolujte [nastavenie domén](sysadmin/pentests/README.md#pravidlá-hesiel). Ďalšie domény môžete povoliť v konfiguračnej premennej `passwordResetAllowedHosts`. Ak je web dostupný iba cez HTTP, v `httpServerName` uveďte aj protokol `http://` (#480).
- Registrácia používateľov - ak registrácia vyžaduje potvrdenie e-mailovej adresy, WebJET pred vytvorením účtu skontroluje [doménu overovacieho odkazu](sysadmin/pentests/README.md#pravidlá-hesiel). Bez dôveryhodnej domény registráciu zastaví. Platí to aj pre vlastné šablóny e-mailov.
- Bezpečnosť - [Prieskumník](redactor/files/fbrowser/README.md) kontroluje hlavičku `Referer` aj pri sťahovaní súborov. WebJET blokuje aj interné presmerovania na JSP súbory v priečinkoch `/files`, `/images` a `/shared` (#479).
- Web stránky - WebJET už pri požiadavkách na adresy s príponou `.php` alebo `.asp` automaticky nehľadá rovnomenný súbor `.jsp`. Ak váš projekt využíval túto náhradu, nastavte pre pôvodné adresy [presmerovanie na novú adresu](redactor/webpages/redirects/README.md#presmerovania-ciest). Virtuálne adresy web stránok s týmito príponami zostávajú funkčné (#479).
- Bezpečnosť - sprísnená kontrola domén v hlavičke `Referer` pri ochrane pred CSRF. V konfigurácii `xsrfReferers` sa pôvodné pravidlo `%pixlr.com` vzťahuje už len na `pixlr.com` a jeho subdomény. Pravidlo `%.google.%` povoľuje iba subdomény `google.com`, `google.sk`, `google.cz`, `google.at`, `google.hu`, `google.pl`, `google.de` a `google.com.ua`. Hodnota uložená v databáze sa nemení. Ďalšie domény pridajte podľa potreby, napr. `%.google.fr` (#478).
- Používatelia - na import používateľov z Excelu musí mať administrátor aspoň jedno z práv `users.edit_public_users` alebo `users.edit_admins`. Vytvorenie administrátora, aktualizácia jeho údajov aj zmena členstva v skupinách vyžadujú právo `users.edit_admins` (#478).
- [Hromadný email](redactor/apps/dmail/form/README.md) - opravená kontrola oprávnení pri prihlasovaní do newslettera. Prihlásenie do newslettera už neaktivuje existujúci deaktivovaný používateľský účet. Potvrdzovacie odkazy vytvorené pred aktualizáciou strácajú platnosť. Pri nedokončených registráciách môže byť potrebný zásah administrátora. Pri vlastných implementáciách odhlasovania odporúčame používať evidenciu odhlásených e-mailových adries prostredníctvom `EmailDB.addUnsubscribedEmail()` (#477).
- [Hromadný email](redactor/apps/dmail/campaings/how-sender-works.md) - **po aktualizácii WebJET predvolene nesťahuje obrázky cez HTTP ani HTTPS.** Obrázky s absolútnou URL a náhľady z `/thumb/` zostanú v e-maile ako externé odkazy. Ak ich chcete naďalej prikladať priamo do tela e-mailu, do predvolene prázdnej konfiguračnej premennej `dmailAllowedImageDownloadDomains` zadajte presné názvy povolených domén oddelené čiarkou, napr. `www.example.sk,cdn.example.sk`. Pre náhľady z `/thumb/` povoľte doménu stránky. Domény uvedené v `dmailWhitelistImageDomains` zostávajú zo sťahovania vylúčené (#471).
- Administrácia - pri opakovanom zobrazovaní náhľadov stránok s formulármi sa v otvorenej karte mohla zobraziť chyba neplatného CSRF tokenu. Po prvom úspešnom overení pri AJAX požiadavke sa token uchováva oddelene od nových formulárových tokenov. Limit `csrfMaxTokensInSession` platí pre každý zoznam samostatne (#450).
- Vyhľadávanie - opravený cieľ formulára a stránkovanie Lucene pri chýbajúcom ID v relácii. Bez výrazu alebo jazyka vráti dopĺňanie prázdny zoznam návrhov (#427).
- Vyhľadávanie - naplánované úlohy sa po štarte spúšťajú až po dokončení inicializácie WebJETu. Ak je zapnuté vykonávanie aplikácií pri indexovaní (`fulltextExecuteApps`) a Stripes nie je dostupný, existujúci Lucene index stránok sa pri pokuse o preindexovanie zachová.
- `/thumb` - opravené generovanie náhľadov pri `ip=1/2`, keď sa v URL zadáva iba šírka alebo výška. Limit `imageMaxThumbsWidth` alebo `imageMaxThumbsHeight` sa pre druhý rozmer overí až po jeho výpočte z pomeru strán, pred generovaním obrázka. Formát kľúčov cache a záznamov povolených rozmerov sa nemení (#408).
- Vyhľadávanie - zmazaná webová stránka sa odstraňuje podľa ID zo všetkých existujúcich lokálnych jazykových Lucene indexov aj bez údajov v databáze alebo cache. Pri zapnutom priebežnom indexovaní sa aj po reštarte uzla clustra spracujú zachované notifikácie zmien konkrétnych stránok. Pri chybe mazania sa cluster notifikácia nepotvrdí a spracovanie sa zopakuje (#403).
- Vyhľadávanie - príprava náhľadu aplikácie do indexu v rámci synchronizácie clustra pripraví náhradný `request` objekt pre lepší spôsob zobrazenia aplikácií pre index vyhľadávania (#404).
- Vyhľadávanie - pri odstraňovaní HTML značiek sa obsah neskracuje už po 100 000 znakoch. Maximálnu dĺžku spracovaného HTML určuje konfiguračná premenná `fulltextMaxHtmlLength` (predvolene 2 000 000 znakov). Pri prekročení limitu sa spracuje iba začiatok obsahu a zapíše sa upozornenie do logu. Optimalizované spracovanie dlhých atribútov HTML značiek (#404).
- Databáza - opravené generovanie SQL podmienok `IN` a `NOT IN` s veľkým počtom hodnôt rozdelením zoznamov na menšie časti. Odstránené chyby pri prekročení limitu 1000 hodnôt v Oracle databáze, napríklad pri načítaní histórie stránky alebo práci s rozsiahlym stromom priečinkov. Maximálny počet hodnôt v jednej časti určuje konfiguračná premenná `dbInClauseMaxItems` (predvolene 1000, v Oracle najviac 1000).
- Databáza - zjednotené dátumové typy v SQL skriptoch pre nové inštalácie: PostgreSQL používa `TIMESTAMP WITHOUT TIME ZONE`, opravené nesprávne použitie `TIMESTAMP` v MariaDB a Microsoft SQL. Existujúce databázy sa automaticky nekonvertujú (#399).
- Webové stránky - opravené obmedzenie hľadania a nahrádzania v názvoch priečinkov na vybraný strom priečinkov a nastavenie rodiča pri oprave chybne zmazaných priečinkov počas presunu stránky do koša (#390).
- Kalendár udalostí - opravené filtrovanie podľa viacerých perex skupín pri nastavení `perexGroupUseJoin=true` bez duplicitných udalostí. Upravené obmedzenie počtu výsledkov aj pre Oracle a Microsoft SQL (#390).
- Webové stránky - opravené zacyklenie inicializácie priečinkov a kontroly plánovaného publikovania pri pomalom pripojení k databáze (#337).
- Cluster - optimalizované zapisovanie zmeny v clustri pri štarte nového uzla (#337).
- Redis - zlepšený prenos informácie o nahrávanom súbore v session (#342).
- Aplikácie - opravené rešpektovanie nastavenia `domainName` v súbore `modinfo.properties` pri zobrazení ľavého menu a overovaní prístupu k modulu vrátane REST API. V nastavení práv sa moduly filtrujú podľa domény iba pri oddelení používateľov podľa domén (MultiWeb alebo `usersSplitByDomain=true`), pri spoločných používateľoch sa zobrazujú práva modulov zo všetkých domén.
- Bezpečnosť - sprísnená kontrola interných presmerovaní pri prihlásení, zobrazení stránky, odoslaní [formulára](redactor/apps/form/README.md#možné-konfiguračné-premenné) a spracovaní [proxy](redactor/apps/proxy/README.md#zabezpečenie). **Pri aktualizácii zákazníckych aplikácií** skontrolujte povolené cesty v `formMailAllowedForwardPaths` a `proxyAllowedForwardPaths`. Parameter `doShowdocAction` predvolene povoľuje iba `/usrlogon.do`. Ďalšie používané akcie pridajte do `doShowdocActionAllowedPaths` ako presné cesty `.do` oddelené čiarkou bez parametrov (#475).
- Bezpečnosť - opravená chyba v aplikácii [Atribúty stránky](redactor/webpages/doc-attributes/README.md) (#476).
- Bezpečnosť - opravená chyba pri spracovaní ZIP archívov (#472,#473).
- Bezpečnosť - import konfigurácie a archívu súborov overuje oprávnenie príslušného modulu a ukladá dočasné súbory pod názvami pridelenými serverom. Náhľad aj potvrdenie importu konfigurácie používajú iba súbor nahratý v aktuálnej relácii. Čistenie súborov odmieta cesty mimo adresára WebJETu. Voľba Štatistika sa presunula na `/admin/update/cleanup.jsp` s oprávnením `modUpdate`.
- Bezpečnosť - pri hromadnom nahrávaní súborov sa sprísnila kontrola oprávnení a povolených typov súborov. Ak zlyhá nastavené odstraňovanie metadát, WebJET súbor neuloží a pokračuje v nahrávaní ostatných súborov. Zároveň sa opravilo mazanie dočasných súborov a odstránila zastaraná podpora technológie Flash (#469).
- Bezpečnosť - aktualizovaná knižnica `FreeMarker` z verzie `2.3.34` na `2.3.35`.
- Bezpečnosť - aktualizovaná knižnica `Hibernate Validator` z verzie `6.2.5.Final` na `6.2.6.Final` s opravou `CVE-2026-93879`. Zachovaná kompatibilita s `javax.validation`.
- Bezpečnosť - aktualizované závislosti zostavenia administrácie `PostCSS` z verzie `8.5.12` na `8.5.23` a `source-map-js` z verzie `1.2.1` na `1.2.2` s opravami `GHSA-r28c-9q8g-f849`, `GHSA-fxqj-rqcc-2cmp` a `CVE-2026-93749`.
- Bezpečnosť - doplnené výnimky Dependency Check pre konkrétne HIGH nálezy v nepoužívaných funkciách `Moment, Vue SSR, DOMPurify, Neko, Spring` a pre nesprávne priradenie XML chyby k použitej verzii `jsoup`. Výnimky sú obmedzené na posúdené verzie knižníc alebo hash Swagger UI; pri zapnutí dotknutých funkcií či zákazníckom rozšírení konfigurácie je potrebné ich prehodnotiť. Nejde o opravu týchto knižníc.
- Bezpečnosť - aktualizované knižnice `Jackson Databind, Core, JAX-RS, JAXB` modul z verzie `2.22.1` na `2.22.4` s opravou [CVE-2026-110879](https://github.com/FasterXML/jackson-databind/security/advisories/GHSA-m8xf-2cr7-77ph). `Jackson Annotations` zostáva vo verzii `2.22`.
- Bezpečnosť - doplnená výnimka pre [CVE-2026-116804](https://github.com/cure53/DOMPurify/security/advisories/GHSA-cg2g-xh64-v4q7) v konkrétnom súbore Swagger UI. Použitá konfigurácia DOMPurify nezapína režimy potrebné na zneužitie tejto chyby.
- Aktualizovaná knižnica `swagger-ui` na verziu 5.34.0.
- Bezpečnosť - opravená aplikačná ochrana pred [CVE-2025-22228](https://spring.io/security/cve-2025-22228/). Bcrypt heslá dlhšie ako 72 bajtov v UTF-8 pri prihlásení nefungujú a hlásia sa ako nesprávne heslo. Pri diakritike a ďalších viac bajtových znakoch môže ísť aj o menej než 72 znakov. Platí to pre existujúce aj nové heslá, ich ukladanie sa nemení a konverzia sa nevykonáva. Používateľ musí použiť obnovu zabudnutého hesla alebo reset administrátorom.
- Bezpečnosť - aktualizované knižnice administrácie `Lodash` z verzie `4.17.21` na `4.18.1` a `PostCSS` z verzie `8.5.2` na `8.5.12`. V rámci aktualizácie PostCSS bola aktualizovaná aj jeho závislosť `Nano ID` z verzie `3.3.8` na `3.3.20`.
- Bezpečnosť - vypnutá kompilácia výrazov SpringEL v Thymeleaf šablónach a predvolene aj v Spring ako ochrana pred [CVE-2026-59283](https://spring.io/security/cve-2026-59283/). Štandardná syntax šablón a povolené volania metód zostávajú podporované, úprava šablón nie je potrebná. Pri šablónach s veľkým množstvom opakovane vyhodnocovaných výrazov môže vykresľovanie trvať dlhšie.
- Bezpečnosť - vypnuté ukladanie chránených súborov z `/files/protected/` do cache prehliadača a proxy serverov nastavením HTTP hlavičiek pred odoslaním súboru. Opravené nastavenie dĺžky odpovede pri odosielaní celého súboru aj jeho rozsahu, aby Spring Security zapísal bezpečnostné hlavičky včas.
- Bezpečnosť - doplnené zdôvodnené výnimky v `dependency-check-suppressions.xml` pre zraniteľnosti nevyužívaných častí Spring a pre zraniteľnosť ošetrenú vyššie uvedeným nastavením SpringEL. Výnimka pre [CVE-2026-22732](https://spring.io/security/cve-2026-22732/) zohľadňuje vyššie uvedenú ochranu chránených súborov a opravu odosielania súborov; predstavuje aplikačné opatrenia a akceptované zvyškové riziko, nie opravu knižnice ani potvrdenie bezpečnosti všetkých spôsobov odosielania odpovedí. Predvolené odložené zapisovanie hlavičiek Spring Security zostáva zachované. Verzie `Spring Framework 5.3.39` a `Spring Security 5.8.16` zostávajú zachované.
- AI asistenti - pri aktualizácii sa modely OpenAI nahradia novšími: `gpt-image-2` modelom `gpt-image-2.6-sunburst` pre generovanie a úpravu obrázkov, `gpt-5`, `gpt-5-pro`, `o3` a `o3-pro` modelom `gpt-5.6-sol`, `gpt-5-mini` modelom `gpt-5.6-terra` a `gpt-5-nano` modelom `gpt-5.6-luna`. OpenAI vypne pôvodné textové modely 11. decembra 2026 a obrazový model 10. februára 2027. Asistenti s pôvodnými modelmi Pro prejdú na štandardný režim Sol.
- Dátové tabuľky - opravené generovanie podmienok pri filtrovaní polí odkazujúcich na inú entitu. Textové vyhľadávanie sa pre tieto polia preskočí, aby nevznikali neplatné SQL podmienky (#397).
- Šablóny - [Ninja objekt](frontend/ninja-starter-kit/ninja-jv/temp-group/README.md) `${ninja.temp.group.textPrefix}` vráti prefix textových kľúčov skupiny šablón. Predtým getter volal sám seba a použitie v šablóne skončilo chybou `StackOverflowError` (#409).
- Archív súborov - administrácia teraz ponúka správny názov nastavenia `fileArchivCacheTime`, ktoré určuje, ako dlho archív uchováva v cache napríklad históriu verzií súboru. Hlavný zoznam súborov aplikácia načítava priamo z databázy. Predvolená doba je naďalej 120 minút. Vlastná hodnota pod správnym názvom fungovala aj pred opravou a nastavenie pre konkrétnu metódu má prednosť. Ak ste zadali hodnotu pod pôvodným názvom `fileArchivatorCacheTime`, zadajte ju pod názvom `fileArchivCacheTime` (#411).
- Súbory - opravený názov konfiguračnej premennej `elfinderMetadataAutopopup`, ktorá po nahratí súboru automaticky zobrazí dialóg metadát. Premenná bola deklarovaná s preklepom ako `elfinerMetadataAutopopup`, ktorý sa nikde nečítal, preto jej zmena v administrácii nemala efekt. Predvolená hodnota `false` zostáva. Ak ste si nastavili premennú s preklepom, nastavte namiesto nej `elfinderMetadataAutopopup` (#410).
- Opravené zacyklenie pri HTTP presmerovaniach počas sťahovania súborov, načítaní nastavení používateľa, inicializácii generátora primárnych kľúčov a obnove cache súborov uložených v databáze. Doplnené ukončovacie podmienky opakovaných pokusov. Ak generátor primárnych kľúčov zostane nedostupný aj po jednom pokuse o vytvorenie záznamu a obnove cache, metódy `PkeyGenerator.getNextValue(String)` a `getNextValueAsLong(String)` vyhodia `IllegalStateException`. Volajúci musí prerušiť operáciu vyžadujúcu identifikátor a odovzdať chybu svojmu spracovaniu výnimiek (#412).
- Menu - opravené generovanie atribútu `class` na položke `<li>` pri použití nastavenia Menu Info (`menuInfoDirName`). Trieda `menu-info-li` sa pridáva k ostatným CSS triedam položky.
- Manažér dokumentov - pri úprave metadát aj pri nahratí nového súboru sa zachová názov priečinka vrátane predložiek, napríklad `-pre-`.
- Číselníky - po pridaní, úprave, importe alebo zmazaní položky či typu číselníka v administrácii sa vymaže cache položiek (#447).
- Databáza - metódy `DomainRedirectDB.getRedirectBySourceDomain`, `getRedirectByDestDomain` a `GdprRegExpDB.getAllRegexpString` čítajú údaje bez otvorenia vlastnej transakcie, predíde sa tým chybe `Transaction is currently active` (#447).
- Konfigurácia - opravené automatické vykonanie naplánovaných zmien opravením nastavenia úlohy `ConfPreparedPublisher` (#446).
- Bezpečnosť - sprísnená kontrola oprávnení pri ukladaní obrázkov do galérie, správe udalostí v kalendári a synchronizácii webových stránok. Pri rozdelení používateľov podľa domén sú dostupné iba účty aktuálnej domény. Ak skupina vyžaduje schválenie správcom, účet už nemožno aktivovať samotným odkazom z e-mailu.
- Registrácia používateľov – Pri prázdnom poli Používateľské skupiny (`groupIds`) v registračnom formulári už WebJET používateľa automaticky nepridá do skupiny s ID 1. Ak schválenie registrácie alebo overenie e-mailovej adresy vyžadovala iba táto skupina, WebJET môže tento krok vynechať. Automatické priradenie zachováte výberom skupiny s ID 1 v nastaveniach formulára (`groupIds=1`).
- Používatelia - ak zlyhá uloženie hesla, metóda `UsersDB.saveUser()` teraz vráti `false` a nezavolá metódu nastavenú v konfiguračnej premennej `userAfterSaveMethod`. Pri vlastných integráciách počítajte s tým, že ostatné zmeny profilu už môžu byť uložené v databáze (#468).

## 2026.0.40

> Opravná verzia pôvodnej verzie 2026.0.

- Proxy - opravené použitie nastavenej HTTP/HTTPS proxy vrátane výnimiek a autentifikácie pri preklade cez DeepL, volaniach AI asistenta, sťahovaní cez `Tools.downloadUrl`, v proxy module a pri generovaní offline verzie (#331).
- Webové stránky - opravené ukladanie web stránky s medzerou na konci URL adresy (vykoná sa odstránenie prázdnych znakov) (#OSK650).
- Webové stránky - opravené zacyklenie nepublikovanej stránky ak URL nekončí na znak `/` - konfiguračná premenná `virtualPathLastSlash=false` (#OSK684).
- Manažér dokumentov - pridané zmazanie cache pamäte po publikovaní novej verzie súboru (#TB2754).
- Multiweb - opravená možnosť zmazať alebo upraviť doménové presmerovanie, ktoré obsahuje `http/s` prefix (#58317-15).
- Galéria - v editore aplikácie sa medzi vizuálnymi štýlmi zobrazujú iba JSP súbory z priečinkov `/components/{INSTALL_NAME}/gallery` a `/components/gallery`, bez duplicitných položiek (#58317-16).
- Vloženie HTML kódu - v náhľade aplikácie v editore webových stránok sa pre obsah tvorený iba elementmi `script` zobrazí zdrojový kód namiesto prázdneho obsahu (#OSK625).
- Video - opravené spracovanie YouTube odkazov s ďalšími URL parametrami vrátane času spustenia videa (`t` alebo `start`). Parametre sa správne spoja s nastaveniami prehrávača bez duplicitného znaku `?` (#OSK714).
- Formulár ľahko - opravené spracovanie názvu formulára ak názov obsahuje tvrdú medzeru nahradenú podľa `editorSingleCharNbsp` (#TB2763).
- Bezpečnosť - sprísnené overovanie odkazu na obnovu zabudnutého hesla. Overovací záznam sa kontroluje pre vybraný používateľský účet aj pri vlastnom spôsobe odosielania, rešpektuje časovú platnosť a po použití sa zneplatní pre všetky účty zahrnuté v žiadosti (#292).
- Bezpečnosť - sprísnené overovanie oprávnení pri práci so záznamami v administrácii (#295).
- Bezpečnosť - sprísnená kontrola práv na priečinok pri nahrávaní súboru do administrácie a jeho prepísaní ak súbor existuje.
- Bezpečnosť - sprísnená kontrola oprávnení pri obnove historickej verzie súboru (#295).
- Bezpečnosť - sprísnená kontrola oprávnení pri správe blogerov (#295).
- Bezpečnosť - sprísnená validácia názvov databázových stĺpcov pri dynamickom usporiadaní a filtrovaní. **Upozornenie:** verejné API už v parametroch usporiadania nepodporujú vlastné SQL výrazy, používajú sa iba bezpečné názvy stĺpcov alebo dostupné pomenované konštanty (#294).
- Bezpečnosť - [zabezpečený koncový bod `row-reorder`](developer/datatables/README.md#poradie-usporiadania-riadkov) dátových tabuliek. Povolené je meniť iba numerické pole označené `DataTableColumnType.ROW_REORDER`, pričom sa kontrolujú oprávnenia pre každý záznam aj dodatočný rozsah celej dávky pomocou `checkRowReorderScope`. Pri formulároch sa overuje príslušnosť k formuláru a kroku aj prístup používateľa; neplatná požiadavka sa neuloží (#295).
- CKEditor - doplnená možnosť [konfigurovať pravidlá čistenia obsahu](frontend/setup/ckeditor.md#čistenie-html-kódu-pri-vložení-z-wordexcel) pri vložení z Word/Excel. **Upozornenie:** predvolené čistenie po novom odstraňuje aj atribút `nowrap` z buniek `TD` a CSS triedy s atribútmi `align` a `valign` z buniek `TH` (#300).
- Distribúcia - zmenšená celková veľkosť Maven artefaktov na približne 65 MB zapnutím kompresie, optimalizáciou náhľadov aplikácií a blokov Page Builder/GridEditor/HTMLBox a odstránením nepoužívaných súborov administrácie. Pridaný skript [`npm run scr:optimize`](../../src/test/webapp/README.md#optimize-appstore-screenshots-and-image-previews) na optimalizáciu náhľadových obrázkov (#58790).

## 2026.0.28

> Opravná verzia pôvodnej verzie 2026.0.

!> Upozornenie: po aktualizácii skontrolujte funkčnosť generovania `/thumb` obrázkov a [nastavenie povolených rozmerov](frontend/thumb-servlet/README.md#obmedzenia).

- Web stránky - zrušené [plánované verzie](redactor/webpages/history.md) sú v histórii zobrazené preškrtnutým písmom a nie je možné ich zmazať (#58573).
- Archív súborov - upravená úloha na pozadí pre publikovanie súborov - z dôvodu práv sa nevykonáva na verejnom uzle (#246).
- Úlohy na pozadí - pridaná možnosť spustiť [úlohu na pozadí](admin/settings/cronjob/README.md) len na uzloch v plnej konfigurácii alebo na verejných uzloch (#246).
- Generátor primárnych kľúčov - doplnená automatická oprava mien tabuliek a názvov stĺpca s primárnou hodnotou (#246).
- Bezpečnosť - opravené chyby Local File Inclusion, kontrola nahrávaných súborov a RCE. Ďakujeme Josef Korbel (Citadelo) za nahlásenie týchto zraniteľností (#252).
- Bezpečnosť - pridaná [kontrola povolených rozmerov](frontend/thumb-servlet/README.md#obmedzenia) generovania `/thumb` obrázkov, prvý mesiac v režime učenia a následne po reštarte WebJETu v režime kontroly (#259).
- Bezpečnosť - aktualizované knižnice `jackson-annotations` (2.22), `jackson-databind` (2.22.0), `logback-core/classic` (1.5.37) a `tink` (1.22.0). Z dôvodu spätnej kompatibility v opravnej verzii nebola realizovaná migrácia `Apache HttpClient` z 4.x na 5.x, ale WebJET sa typicky pripája na bezpečné/vnútorné API/domény (#264).
- Aktualizované premosťovacie knižnice `slf4j-api`, `jcl-over-slf4j` a `log4j-over-slf4j` na verziu `2.0.18`. Zároveň sú v `dependency-check` potlačené falošne hlásené zraniteľnosti `CVE-2020-9493` a `CVE-2022-23307`, ktoré sa týkajú pôvodného `Apache log4j 1.2.x`, nie premostenia `log4j-over-slf4j` (#264).
- Aktualizovaná knižnica `swagger-ui` na verziu 5.32.8 (#264).
- JPA - opravené viac násobné ukončenie databázovej transakcie pri importe presmerovaní (#256).
- `/thumb` - opravené generovanie obrázka pri `ip=1/2` a nulovej veľkosti `w/h` parametra (#58317-10).
- Hromadné úpravy - upravené hľadanie/nahradenie viac riadkového HTML kódu v `replaceall` skripte (#262).
- Cluster - upravené nastavenie CSRF tokenov v `session` tak, aby sa zmena distribuovala aj v `redis` (#265).

## 2026.0.25

> Opravná verzia pôvodnej verzie 2026.0.

!> Upozornenie: po aktualizácii skontrolujte funkčnosť všetkých formulárov. Ak niektorý nejde odoslať, uložte znova jeho nastavenia.

- AI asistent - upravené získanie odpovede pri použití `reasoning` v OpenAI (#244).
- AI asistent - doplnená propagácia zmazania cache do uzlov clustra pri úprave asistenta.
- Apache Tomcat - vo verzii `9.0.118/11.0.22` bolo zmenené správanie získania zoznamu Java tried čo má za následok nefunkčnosť `Stripes Framework`. Upravená verzia filtruje nesprávne verzie súborov aby štart prebehol korektne. Do staršieho projektu môžete preniesť priamo triedu [VFS.java](https://github.com/webjetcms/webjetcms/blob/main/src/main/java/net/sourceforge/stripes/vfs/VFS.java), skompilovať ju vo vašom projekte a použiť bez potreby aktualizácie.
- Bezpečnosť - opravená možnosť nastaviť [meno HTTP hlavičky pre získanie IP adresy](sysadmin/pentests/README.md#konfigurácia) cez premennú `xForwardedForHeader`.
- Bezpečnosť - opravené chyby Local File Inclusion, kontrola nahrávaných súborov a RCE. Ďakujeme Josef Korbel (Citadelo) za nahlásenie týchto zraniteľností (#252). Možné dočasné riešenie bez aktualizácie celého WebJET CMS je:
  - zmazať alebo [aktualizovať](https://github.com/webjetcms/webjetcms/blob/main/src/main/webapp/components/grideditor/phantom/phantom_sablona_ajax.jsp) súbor `/components/grideditor/phantom/phantom_sablona_ajax.jsp`
  - ak máte WebJET CMS novší ako `2025.52` do konfiguračnej premennej `pathFilterBlockedPaths` pridať hodnotu `,/components/grideditor/phantom/`
  - ak máte WebJET CMS novší ako `2025.52` môžete [globálne pre celý server](install/external-configuration.md) do `JAVA_OPTS` pridať systémovú premennú:

```txt
-Dwebjet.pathFilterBlockedPaths=.DS_Store,debug.,config.properties,Thumbs.db,.git,.svn,/WEB-INF/,./,/components/grideditor/phantom/
```

- Bezpečnosť - pridaný CSRF token pre formulár pri vypnutej SPAM ochrane (#245).
- Bezpečnosť - každé odoslanie formuláru kontroluje nastavenie formuláru v databáze, ak sa nenájde formulár nie je možné odoslať. Pôvodná verzia toto kontrolovala len na verejných uzloch clustra, teraz sa to kontroluje bez ohľadu na cluster. V prípade potreby vypnete funkčnosť nastavením konfiguračnej premennej `formAllowOnlyExistingFormsOnPublicNode` na hodnotu `false` (#245).
- Bezpečnosť - opravená možnosť získania administrátorského účtu pri generovaní offline verzie (#245).
- Formulár ľahko - upravené polia pre zadanie názvu poľa a tooltipu na jednoriadkový WYSIWYG editor, aby výsledok neobsahoval `P` element (#244).
- Galéria - opravené vytvorenie záznamu v databáze pri kopírovaní súborov v prieskumníku. Záznam sa nevytvorí pre `o_` a `s_` obrázky (#58317-9).
- Manažér dokumentov - doplnené filtrovanie súborov podľa dátumov platnosti (ak nie je platný rozsah dátumov, nezobrazia sa) a súborov ktoré nemajú nastavený atribút zobrazovať (#233).
- Video - aktualizovaná knižnica `videojs` na prehrávanie lokálnych audio/video súborov z verzie 6.2.0 na verziu 8.23.6 (#233).
- Video - opravené nastavenie odkazu na lokálny audio/video súbor pri editácii už vloženej aplikácie (#233).
- Výkon - pridaný index v tabuľke `emails` podľa `click_hash` pre lepší výkon v Oracle databáze (#244).
- Web stránky - doplnené zobrazenie `mp3` súborov vo výbere Média všetkých stránok/Videá (#233).
- Web stránky - povolené vkladanie súborov typu `svg,webp,mp3` ak používateľ nemá povolené právo Kompletné menu v editore, hodnota nastavená v konfiguračnej premennej `FCKConfig.UploadFileTypes[Basic][image]` (#233).

## 2026.0.18

> Opravná verzia pôvodnej verzie 2026.0.

- Administrácia - doplnené presmerovanie po prihlásení ak pôvodná cesta začína na `/components` a obsahuje `/admin` (#58317-4).
- Aktualizácia WebJETu - opravené odkazy na dokumentáciu.
- Bannerový Systém - opravené načítanie zoznamu skupín v Microsoft SQL.
- Bezpečnosť - pridaná možnosť [deaktivovať aplikáciu](sysadmin/pentests/README.md#deaktivácia-aplikácie), aby nebola dostupná. Viete tak vypnúť aplikácie ako Zálohovanie systému, Reštartovať a podobne, ak nasadzujete cez `CI-CD` službu a dané aplikácie nemajú využitie, alebo nie sú žiadúce z bezpečnostných dôvodov.
- Bezpečnosť - aktualizovaný `Swagger UI` a výnimky pre `dependencyCheckAnalyze` (#58317-6).
- Bezpečnosť - aktualizované knižnice `log4j,pdfbox,thymeleaf,postgresql` (#58317-6,#226).
- Bezpečnosť - pridaná ochrana pred brute force útokmi na 2FA tokeny. Pri neúspešných pokusoch sa IP adresa dočasne zablokuje - rovnako ako pri prihlasovaní heslom (#222).
- Bezpečnosť - generované PDF súbory viac neobsahujú v meta údajoch `Creator/Producer` informácie o generátore `PD4ML`. Hodnota sa preberá z konfiguračnej premennej `pdfAuthorName`. Čistenie metadát je riadené premennou `metadataCleanFiles` (predvolená hodnota `pdf-gen`) (#222).
- Bezpečnosť - opravené spracovanie chyby prázdneho hesla (#222).
- Dátové tabuľky - opravená možnosť zatvorenia editora vo vnorenom modálnom okne (#OSK303).
- Dotazníky - opravené ukladanie dotazníka pri použití databázy Oracle alebo Microsoft SQL (#217).
- Galéria - opravené uloženie nastavenia galérie pre priečinok na disku (bez záznamu v databáze) v Oracle DB.
- Galéria - pridaná konfiguračná premenná `metadataRemoveMinFileSize` pre nastavenie minimálnej veľkosti súboru v bajtoch, pod ktorú sa preskočí odstraňovanie metadát (#osk378).
- GDPR - mazanie dát - opravené mazanie formulárov v Oracle/PostgreSQL databáze (#224).
- Hromadný email - opravený prenos príjemcov pri duplikovaní kampane v Oracle DB (#54273-82).
- Hromadný email - opravené nahradenie externých odkazov, ktoré obsahujú viaceré URL parametre v emaile (#54273-83).
- Média - opravená kontrola oprávnení pri pridávaní médií do neuloženej web stránky používateľom bez práva na všetky médiá (#58317-6).
- Manažér dokumentov - opravené zmazanie indexu súboru pri uložení, ak súbor už nie je platný. Opravené iniciálne SQL pre nastavenie indexovania súborov ak sa súbor nemá zobrazovať (#227).
- Multiweb - opravené nastavenie domény po prihlásení (#58317-03).
- Multiweb - opravené používanie doménových aliasov pri použití externých priečinkov - nastavená konfiguračná premenná `cloudStaticFilesDir` (#58317-4).
- Prekladové kľúče - opravené nastavenie prázdnych hodnôt pri vytvorení nového záznamu a odsadenie polí s pôvodnou hodnotou (#56845).
- Prieskumník - opravené nahrávanie viacerých súborov cez drag & drop (#58317-2).
- Voliteľné polia - opravené zobrazenie hodnôt (namiesto ID) a filtra (výberové pole namiesto textového poľa) pre výberové polia, číselníky a výber web stránky (#58421-0).
- Webové stránky - opravené odstránenie diakritiky pri nahratí obrázka do editora cez drag&drop (#58361).
- Webové stránky - Page Builder - pri vytvorení novej stránky sa použije hodnota nastavená v poli HTML kód novej stránky priečinka. Stránka teda nemusí byť prázdna, ale môže obsahovať pripravené bloky (#osk378).
- Webové stránky - Nastavenie bloku - opravené nastavenie pozadí a pokročilých nastavení (#TB2456).
- Webové stránky - opravené zmazanie priečinka z koša pri multiweb inštalácii (#58317-03).
- Webové stránky - zladené získanie zoznamu šablón medzi web stránkami a priečinkami (#58317-03).
- Webové stránky - opravený prenos dátumov publikovania pri náhľade web stránky a presmerovanie pri vlastnostiach bloku (#osk412).
- Webové stránky - opravená chyba získania [šablóny pre mobilné zariadenia](frontend/templates/templates.md#zobrazenie-pre-špecifické-zariadenie) v MultiWEB inštalácii pri zhode mien šablóny v rôznych doménach (#58317-5).
- Webové stránky - opravené ukladanie stránky, ktorá má kópie vo viacerých priečinkoch a zároveň je použité zrkadlenie stránok (#58317-7).
- Webové stránky - Ninja - doplnený atribút `${ninja.temp.lngIsoUnderscore}` s kódom jazykovej mutácie vo formáte `sk_SK` namiesto `sk-SK` (#217).
- Webové stránky - opravená uzatváracia značka `</link>`, správne nahradená za `/>`, keďže `link` je prázdny element (#osk498).
- Webové stránky - opravená chyba odstránenia časovej zložky pri nastavení dátumu konania (#54273-89).
- Webové stránky - pridaná možnosť [nastaviť JavaScript funkciu](frontend/setup/config.md) pre `target="_blank"` odkazy, predvolene nastavené na `return openTargetBlank(this, event)`. Hodnota sa nastavuje v konfiguračnej premennej `editorTargetBlankFunction`, ak je nastavené na prázdnu hodnotu `onclick` funkcia sa nenastaví (#225).
- Hromadný email - opravené vytváranie kampaní a emailov pri duplikovaní kampane (#58649).

Jakarta verzia:

- Aktualizovaná knižnica `Spring Security` z verzie 6 na verziu 7 (#43144).

## 2026.0

> **WebJET CMS 2026.0** prináša vylepšenú verziu nástroja **Page Builder** pre tvorbu **komplexných web stránok**. V blokoch je možné **vyhľadávať a filtrovať** na základe značiek, ľahko tak nájdete vhodný blok pre vloženie do stránky. Pridané boli nové funkcie ako **rozdelenie stĺpca**, **vkladanie viacerých sekcií naraz** a **stále zobrazené tlačidlo na pridanie novej sekcie** pre rýchle rozšírenie obsahu stránky.
>
> Podpora **PICTURE elementu** umožňuje zobrazovať **rôzne obrázky podľa rozlíšenia obrazovky** návštevníka, čím sa zlepšuje vizuálny zážitok na rôznych zariadeniach. Navyše je možné vkladať **vlastné ikony** definované v spoločnom SVG súbore, čo prináša väčšiu flexibilitu v dizajne.
>
> Nový nástroj pre **tvorbu formulárov** umožňuje ľahko vytvárať **viackrokové formuláre** s možnosťou programovej validácie jednotlivých krokov a možnosťou **potvrdenia platnosti emailovej adresy** pomocou zaslaného kódu. Vyhnete sa tak vyplneniu formulárov rôznymi robotmi.

!> Upozornenie: verzia **2026.0** je posledná verzia pre aplikačný server Tomcat 9 s využitím `javax namespace`. Od verzie `2026.18` WebJET CMS vyžaduje **Tomcat 11** a používa balíky `jakarta`. Zmena z `javax` na `jakarta namespace` je dôsledkom odovzdania `Java EE` špecifikácií z Oracle do `Open Source/Eclipse Foundation`, kde projekt pokračuje pod názvom `Jakarta EE`. Táto zmena si vyžaduje aktualizáciu aplikačného servera, keďže verzie Tomcat 10 a novšie už používajú výhradne `jakarta namespace` pre všetky `Java EE` API. Aktuálny zoznam dostupných verzií nájdete v [sekcii inštalácia](install/versions.md).

### Prelomové zmeny

- Aktualizované knižnice `commons-lang,displaytag`, viac v [sekcii pre programátora](#pre-programátora) (#58153).
- Zmenené správanie ikony Bloky v režime Page Builder - [textové bloky integrované](frontend/page-builder/blocks.md) do priečinka `content` podobne ako sú bloky pre `section, container, column` (#58165).
- Upravené spracovanie **nahrávania súborov** `multipart/form-data`, viac v [sekcii pre programátora](#pre-programátora) (#57793-3).
- Odporúčame **skontrolovať funkčnosť všetkých formulárov** z dôvodu úprav ich spracovania, viac informácií v sekcii [pre programátora](#pre-programátora) (#58161).

### Webové stránky

- Pridaná možnosť vkladať `PICTURE` element, ktorý zobrazuje [obrázok podľa rozlíšenia obrazovky](frontend/setup/ckeditor.md#picture-element) návštevníka. Môžete teda zobraziť rozdielne obrázky na mobilnom telefóne, tablete alebo počítači (#58141).

![](frontend/setup/picture-element.png)

- Pridaná možnosť vkladať [vlastné ikony](frontend/setup/ckeditor.md#svg-ikony) definované v spoločnom SVG súbore (#58181).

![](frontend/setup/svgicon.png)

- Pridaný prenos aktuálneho HTML kódu pri prepnutí režimu editora Štandardný/HTML/Page Builder. Môžete tak jednoducho upraviť Page Builder stránku v HTML kóde a znova zobraziť úpravy v režime Page Builder (#58145).
- Pridané kontextové menu Zmazať element, pomocou ktorého môžete ľahko zmazať tlačidlo, odkaz, odstavec, formulár, sekciu a podobne. Stačí keď na element kliknete pravým tlačidlom pre zobrazenie kontextového menu (#osk233).
- Page Builder - upravené generovanie štýlov pri použití nástroja ceruzka. Do CSS štýlu sa generujú len zmenené hodnoty, tie sú v dialógovom okne zvýraznené modrým orámovaním vstupného poľa (#58145).
- Page Builder - pridaná možnosť volania [vlastného JavaScript súboru](frontend/page-builder/blocks.md#podporný-javascript-kód) s podpornými funkciami pre úpravu kódu. Pridaná možnosť upraviť nastavenia ako selektory pre elementy, farby a podobne (#58141).
- Page Builder - upravené generovanie kotiev pri kartách tak, aby názov kotvy bol generovaný podľa názvu karty - pôvodne nebol generovaný sémanticky ako `autotabs-x-y` (#112).
- Page Builder - doplnená možnosť nastaviť šírku stĺpca na `auto` pre automatické prispôsobenie obsahu (#114).
- Page Builder - doplnená možnosť pripraviť [textové bloky](frontend/page-builder/blocks.md) priamo do priečinka `content`, vkladajú sa namiesto pôvodných blokov čítaných z web stránok z priečinka Šablóny. Web dizajnér ich pripraví spolu s ostatnými typmi Page Builder blokov. Umožňuje rýchle vloženie často používaných textových častí, tlačidiel a podobne (#58165).
- Page Builder - pri vkladaní nového bloku je predvolená karta Knižnica namiesto Základné, aby sa zjednodušil výber bloku z pripraveného zoznamu (#58165).
- Page Builder - doplnená možnosť rozdeliť stĺpec na dve časti pomocou novej funkcie Rozdeliť stĺpec. Vyvoláte ju pomocou kliknutia na + v žltej lište, zvolením možnosti Blok a následne v karte Základné zvolíte možnosť Rozdeliť stĺpec. Funkcia umožňuje rýchle rozdelenie stĺpca bez nutnosti vkladať nový stĺpec a presúvať obsah (#58165).
- Page Builder - doplnená možnosť vložiť blok, ktorý obsahuje viacero sekcií alebo iných elementov - označia sa po vložení všetky sekcie (#58173).
- Page Builder - doplnené [ID bloku](frontend/page-builder/blocks.md#id-bloku) do atribútu `data-pb-id` pre možnosť vyhľadania použitia bloku vo web stránkach cez vyhľadávanie v administrácii (#58193).
- Page Builder - zoznam obľúbených blokov je ukladaný pre každého používateľa zvlášť, aby si každý mohol spravovať vlastný zoznam obľúbených blokov (#58193).
- Page Builder - pridaná stále zobrazená ikona na pridanie novej sekcie na konci stránky, čo zjednodušuje pridávanie nových sekcií do stránky (#58173).

![](redactor/webpages/pagebuilder-plusbutton.png)

- Page Builder - upravený dizajn nástrojovej lišty pre lepšiu viditeľnosť na rôznych pozadiach (#58165).

![](redactor/webpages/pagebuilder.png)

- Page Builder - doplnená možnosť [filtrovať bloky](frontend/page-builder/blocks.md#názov-a-značky-bloku) podľa názvu a štítkov (#58173).

![](redactor/webpages/pagebuilder-library.png)

- Doplnená [detekcia zmeny obsahu](redactor/webpages/working-in-editor/README.md#detekcia-zmeny-obsahu-stránky) a upozornenie na neuložené zmeny pri zatváraní okna prehliadača. Zmeny sa začnú detegovať 5 sekúnd po otvorení web stránky. (#112).
- Doplnená možnosť nastaviť predvolené hodnoty pre tabuľky v CKEditore cez konfiguračné premenné, viac v [sekcii nastavenia CKEditora](frontend/setup/ckeditor.md#konfiguračné-premenné) (#58189).
- Doplnená možnosť vkladať [tlačidlo](frontend/setup/ckeditor.md#tlačidlo) - element `button`. Viete tak ľahko vkladať rôzne akčné `call to action` tlačidlá (#58201).
- Štýl - [výber štýlu](frontend/examples/template-bare/README.md#zoznam-štýlov-pre-editor) definovaného pre element napr. `p.paragraph-green,p.paragraph-red-border,p.paragraph-yellow-background` alebo `section.test-section,section.test-section-green` umožňuje nastaviť viaceré štýly súčasne. Opakovaným zvolením už nastaveného štýlu sa tento štýl odstráni (#OSK140).
- Upravený text pre publikovanie stránky do budúcnosti na **Naplánovať zmenu stránky po tomto dátume**, pri zvolení tejto možnosti sa aj zmení tlačidlo na uloženie na text **Naplánovať** pre jasnejšiu informáciu pre používateľa (#58253).
- Do žiadosti o schválenie web stránky doplnený zoznam zmenených polí (#58077).

![](redactor/webpages/approve/approve-form.png)

### Aplikácie

Prerobené nastavenie vlastností aplikácií v editore zo starého kódu v `JSP` na `Spring` aplikácie. Aplikácie automaticky získavajú aj možnosť nastaviť [zobrazenie na zariadeniach](custom-apps/appstore/README.md#podmienené-zobrazenie-aplikácie). Dizajn je v zhode so zvyškom WebJET CMS a dátových tabuliek (#58073).

- [Novinky](redactor/apps/news/README.md)

![](redactor/apps/news/editor-dialog.png)

- [Formulár ľahko](redactor/apps/formsimple/README.md)

![](redactor/apps/formsimple/editor-dialog-items.png)

### Formuláre

- Nový spôsob vytvárania formulárov, ktoré môžu obsahovať [viac krokov](redactor/apps/multistep-form/README.md) s pokročilými funkciami. V zozname formulárov viete vytvoriť nový formulár, ktorému následne pridáte jednotlivé položky a prípadne viaceré kroky. Karta položky formuláru je viditeľná v detaile formuláru typu Viackrokový formulár (#58161).

<div class="video-container">
    <iframe width="560" height="315" src="https://www.youtube.com/embed/XRnwipQ-mH4" title="YouTube video player" frameborder="0" allow="accelerometer; autoplay; clipboard-write; encrypted-media; gyroscope; picture-in-picture" allowfullscreen></iframe>
</div>

- Zoznam formulárov - celá sekcia bola prerobená z technológie `Vue.js` na štandardné `Html + JavaScript` pre lepšiu integráciu do WebJET CMS a zjednodušenie úprav (#58161).
- Zoznam formulárov - umožnené vytváranie formuláru, ktorý je automaticky typu [viackrokový formulár](redactor/apps/multistep-form/README.md) (#58161).
- Zoznam formulárov - umožnené nastavovanie parametrov/atribútov všetkých typov formulárov priamo v editore formuláru (#58161).
- Zoznam formulárov - pole poznámka umožňuje vkladať formátovaný text, viete tak lepšie evidovať doplnkové informácie k formuláru (#58161).
- Detail formuláru - pridaná možnosť zobrazenie všetkých údajov prihláseného používateľa, údaje sa aj exportujú do Excelu (#58161).
- Overovací kód - pridaná možnosť odoslať formulár až po zadaní [overovacieho kódu](redactor/apps/form/README.md#nastavenie-potvrdenia-zaslaným-kódom) zaslaného na email adresu. Viete tak lepšie chrániť formuláre pred SPAM-om (#58161).

![](redactor/apps/form/form-step-email-verification-2.png)

### Presmerovania

- Pridané možnosť ukončiť platnosť presmerovania v stanovenom čase a možnosť zadať poznámku s informáciou na čo presmerovanie slúži. Presmerovania, ktoré už nie sú časovo platné sa zobrazia červenou farbou (#58105).

![](redactor/webpages/redirects/path-editor.png)

### Elektronický obchod

- Nová sekcia [Spôsoby doručenia](redactor/apps/eshop/delivery-methods/README.md), ako samostatná tabuľka nahrádza pôvodnú konfiguráciu dostupných spôsob doručenia, ktorá sa nachádzala priamo v nastaveniach aplikácie **elektronického obchodu**. Pre každý spôsob doručenia je možné nastaviť aj cenu, ktorá pri zvolení možnosti bude automaticky pripočítaná k objednávke. Nastavené spôsoby doručenia sa aj automaticky premietnu do možností pri vytváraní objednávky zákazníkom. Pripravené je doručenie poštou a osobné vyzdvihnutie, do budúcna plánujeme doplniť integráciu na doručovacie spoločnosti (#58061).

![](redactor/apps/eshop/delivery-methods/datatable.png)

### Bezpečnosť

- Pridaná podpora pre povolenie iba **jedného aktívneho prihlásenia** na jedného používateľa. Režim zapnete nastavením konfiguračnej premennej `sessionSingleLogon` na hodnotu `true`. Pri novom prihlásení sa zruší predchádzajúca aktívna `session` (#58121).
- Odstránená nepodporovaná knižnica [commons-lang](https://mvnrepository.com/artifact/commons-lang/commons-lang), nahradená novou knižnicou [commons-lang3](https://mvnrepository.com/artifact/org.apache.commons/commons-lang3), v `update-2023-18.jsp` je aktualizačný skript pre úpravu zdrojových kódov (#58153).
- Pridaný zoznam [Moje aktívne prihlásenia](redactor/admin/welcome.md#moje-aktívne-prihlásenia) na úvodnej obrazovke administrácie, ktorá zobrazuje všetky aktívne prihlásenia do administrácie pod vaším používateľským kontom a možnosť ich ukončenia. Pridaná aj možnosť odoslať email prihlásenému administrátorovi (#58125).

![](redactor/admin/sessions.png)

- Captcha - nastavením konfiguračnej premennej `captchaType` na hodnotu `none` je možné Captcha úplne vypnúť. Nezobrazí sa aj v prípade, ak má šablóna zobrazenej web stránky vypnutú SPAM ochranu. V takom prípade je ale potrebné korektne kontrolovať vypnutie SPAM ochrany šablóny aj v prípadnom kóde spracovania/verifikácie Captcha odpovede, pre formuláre je táto kontrola zabezpečená. Môžete použiť volanie `Captcha.isRequired(component, request)` pre overenie režimu a vypnutia spam ochrany (#54273-78).
- Aktualizovaná knižnica pre [odosielanie emailov](install/config/README.md#odosielanie-emailov) z `com.sun.mail:javax.mail:1.6.2` na `com.sun.mail:jakarta.mail:1.6.8` z dôvodu podpory nových autentifikačných mechanizmov SMTP serverov ako napríklad `NTLMv2` a pridaná konfiguračná premenná `smtpAuthMechanism` pre vynútenie použitia autorizačného mechanizmu - nastavte napr. na hodnotu `NTLM` pre vynútenie `NTLM` autorizácie namiesto použitia `BASIC` autorizácie (#58153).
- Upravené logovanie výnimiek pri prerušení HTTP spojenia (napr. pri zatvorení prehliadača, odchodu na inú web stránku a podobne). Takéto výnimky sa nezapíšu do logu, aby nenastala chyba obsadenia miesta. Týka sa výnimiek typu `IOExceptio` a názvov výnimiek definovaných cez konfiguračnú premennú `clientAbortMessages`, predvolene `response already,connection reset by peer,broken pipe,socket write error` (#58153).

### Iné menšie zmeny

- Vyhľadávanie - upravené načítanie zoznamu šablón pri hľadaní web stránok. Načítajú sa všetky šablóny bez ohľadu na ich dostupnosť v priečinkoch, aby sa nestalo, že pri editácii web stránky šablóna nie je dostupná (#58073).
- HTTP hlavičky - pridaná možnosť nastaviť hlavičku dlhšiu ako 255 znakov, napríklad pre nastavenie `Content-Security-Policy` ([#82](https://github.com/webjetcms/webjetcms/issues/82))

![](admin/settings/response-header/editor.png)

- Konfigurácia - upravený spôsob zmazania konfiguračnej premennej. Po vymazaní sa automatický nastaví pôvodná hodnota z `Constants`, aby bola rovnaká ako bude po reštarte servera. V pôvodnom riešení sa premenná len zmazala, ale jej hodnota zostala interne nastavená do reštartu servera (#57849).
- Konfigurácia - pridaná možnosť nastaviť [meno HTTP hlavičky](sysadmin/pentests/README.md#konfigurácia) pre získanie IP adresy návštevníka cez konfiguračnú premennú `xForwardedForHeader` (#58237).
- Bezpečnosť - pridaná možnosť konfigurácie blokovaných ciest súborov/adresárov cez premennú `pathFilterBlockedPaths`. Štandardne sú blokované URL adresy, ktoré v názve obsahujú výraz `.DS_Store,debug.,config.properties,Thumbs.db,.git,.svn`. Je možné pridať ďalšie podľa potreby (#PR103).
- Značky - upravené zobrazené značiek, v prípade duplicity hodnôt. Porovnanie je bez vplyvu diakritiky a veľkých/malých písmen [#115](https://github.com/webjetcms/webjetcms/issues/115).

![](redactor/webpages/perex-duplicity-values.png)

- Zrkadlenie - pridaná možnosť zobraziť obrázok vlajky namiesto textu v [prepínači jazyka stránky](redactor/apps/docmirroring/README.md#vytvorenie-odkazu-na-jazykové-mutácie-v-hlavičke-stránky) (#54273-79).
- Zmena hesla - pridaná možnosť nastaviť meno a email adresu z ktorej je odoslaný email s odkazom na zmenu hesla cez konfiguračné premenné `passwordResetDefaultSenderEmail` a `passwordResetDefaultSenderName` (#58125).
- Štatistika - doplnené sumárne počty videní a návštev v TOP stránkach (#PR136).
- Novinky - premenovaná hodnota usporiadať podľa priority na usporiadať podľa Poradia usporiadania (priority) pre zladenie s hodnotou v editore (#57667-16).
- Formulár ľahko - pridaná možnosť nastaviť hodnotu `useFormDocId` pre vloženie formuláru napr. do pätičky stránky (#57667-16).
- Novinky / Šablóny noviniek - presunuté pole `contextClasses` z aplikácie Novinky do Šablóny noviniek, aby sa vlastnosť nastavovala priamo v šablóne noviniek. Pôvodná hodnota `contextClasses` z Noviniek bude naďalej fungovať, ale nie je možné ho už nastavovať v používateľskom rozhraní (#58245).
- Manažér dokumentov - pridaná možnosť [upraviť metadáta historickej verzie dokumentu](redactor/files/file-archive/README.md#úprava-historickej-verzie-dokumentu-v-manažéri) v manažéri dokumentov (#58241).
- Hromadný email - upravené auditovanie zmien v kampani. Ak sa pridá skupina neaudituje sa celý zoznam príjemcov (bolo to zbytočne veľa záznamov v audite), zapíše sa len zoznam zmenených skupín. Pri manuálnom pridaní emailov sa naďalej audituje meno aj emailová adresa (#58249).
- Používatelia - pri importe ak stĺpec v Exceli neobsahuje pole heslo, tak sa pre nových používateľov vygeneruje náhodné heslo. Ak nie je v Exceli zadaný stav Schválený používateľ, tak sa nastaví na hodnotu `true` (#58253).
- MultiWeb - doplnené zobrazenie domény v bočnej lište (#58317-0).
- MultiWeb - doplnená možnosť nastaviť doménu presmerovania aby bolo možné zadať `https://` prefix (#58317-0).
- MultiWeb - doplnená kontrola práv pre skupiny médií a značky (#58317-0).
- Zoznam formulárov - nastavenie [spracovateľa formulárov](custom-apps/apps/multistep-forms/README.md), pomocou autocomplete poľa, ktorý ponúka triedy implementujúce `FormProcessorInterface` (#58313).
- Číselníky - doplnené odstránenie medzier na začiatku a konci poľa typu reťazec v dátach číselníka (#OSK233).

### Oprava chýb

- Značky - opravené duplikovanie priečinka v Zobraziť pre pri uložení značky, odstránený výber priečinka z ostatných domén, keďže značky sú už oddelené podľa domén (#58121).
- Web stránky - opravené vkladanie tvrdej medzery za spojky tak, aby sa aplikovalo iba na text stránky a nie na atribúty alebo HTML značky (#OSK235).
- Datatables - opravené spracovanie udalosti `Enter` pri vybraných vstupných poliach filtrov tabuľky (#58313).
- Datatables - opravené filtrovanie kedy sa viacero `serverSide:false` tabuliek na stránke navzájom ovplyvňovalo pri filtrovaní (#58313).
- Elektronický obchod - opravené odosielanie email notifikácie, pri zmene stavu objednávky (#58313).
- Elektronický obchod - opravené automatické nastavenie stavu objednávky po zmene platieb (#58313).

### Dokumentácia

- Aktualizované všetky fotky obrazovky v českej verzii dokumentácie (#58113).

### Pre programátora

- Voľné polia - pridaná možnosť špecifikovať vlastné stĺpce pre label a hodnotu pri [prepojení na číselník](frontend/webpages/customfields/README.md#číselník). Umožňuje flexibilnejšie nastavenie, ktorá vlastnosť z číselníka sa použije ako zobrazený text a ktorá ako uložená hodnota (#PR108).
- Zmazané nepoužívané súbory `/admin/spec/gallery_editor_perex_group.jsp,/admin/spec/perex_group.jsp`, ak ich vo vašom projekte používate zoberte ich zo [staršej verzie](https://github.com/webjetcms/webjetcms/tree/release/2025.40/src/main/webapp/admin/spec) WebJET CMS (#58073).
- Mierne upravené API v [NewsActionBean](../../src/main/java/sk/iway/iwcm/components/news/NewsActionBean.java), hlavne nastavenie `groupIds` ktoré sú teraz typu `List<GroupDetails>`. Môžete použiť `setGroupIds(int[] groupIds)` pre nastavenie s poľom ID hodnôt (#58073).
- Opravená možnosť vkladania úvodzoviek do parametrov aplikácií (#58117).
- Pripravené kontajnery pre všetky podporované databázové serveri vo WebJET CMS pre ľahké spustenie vo VS Code. Nachádzajú sa v priečinku `.devcontainer/db` (#58137).
- Elektronický obchod - kvôli zmenám pri procese implementácie **spôsobov doručenia** je potrebné vykonať úpravu súboru pomocou aktualizačného skriptu `update-2023-18.jsp` a to nad sekciou `basket` (#58061).
- Elektronický obchod - premenovaná anotácia `@PaymentMethod` na `@FieldsConfig` a `@PaymentFieldMapAttr` na `@FieldMapAttr` pre zjednotenie anotácií medzi platbami a spôsobmi doručenia (#58061).
- Elektronický obchod - pri procese implementácie **spôsobov doručenia** do súboru `order_form.jsp` pribudlo niekoľko zmien, ktoré si musíte implementovať manuálne. Tieto zmeny sú príliš komplexné, aby sa dali doplniť pomocou aktualizačného skriptu `update-2023-18.jsp` (#58061).
- Navigačná lišta - pridaná možnosť použiť vlastnú implementáciu generátora [navigačnej lišty](redactor/apps/navbar/README.md). Cez konfiguračnú premennú `navbarDefaultType` je možné nastaviť meno triedy implementujúcej `NavbarInterface` (#PR101).
- Odstránená nepodporovaná knižnica [commons-lang](https://mvnrepository.com/artifact/commons-lang/commons-lang), nahradená novou knižnicou [commons-lang3](https://mvnrepository.com/artifact/org.apache.commons/commons-lang3), v `update-2023-18.jsp` je aktualizačný skript pre úpravu zdrojových kódov (#58153).
- Aktualizovaná knižnica [displaytag](https://mvnrepository.com/artifact/com.github.hazendaz/displaytag) na verziu `2.9.0` (#58153).
- Upravené spracovanie nahrávania súborov `multipart/form-data`. V Spring aplikáciach pre súborové pole použite namiesto `org.apache.commons.fileupload.FileItem` priamo `org.springframework.web.multipart.MultipartFile`, ktoré bude automaticky nastavené. Nie je už potrebné používať volanie typu `entity.setDocument(MultipartWrapper.getFileStoredInRequest("document", request))` pre získanie súboru. **Upozornenie:** je potrebné nahradiť všetky výskyty `CommonsMultipartFile` za `MultipartFile` vo vašom kóde, tiež zrušiť URL parametre v Spring aplikácii pre vynútené spracovanie. Výraz `data-th-action="@{${request.getAttribute('ninja').page.urlPath}(\_\_forceParse=1,\_\_setf=1)}"` nahraďte za `data-th-action="${request.getAttribute('ninja').page.urlPath}"`. Môžete použiť `/admin/update/update-2023-18.jsp` na aktualizáciu súborov (#57793-3).
- Doplnená možnosť vytvorenia [projektových kópií súborov](frontend/customize-apps/README.md) Spring aplikácii. Stačí vytvoriť vlastnú verziu súboru v priečinku `/apps/INSTALL_NAME/` podobne ako sa používa pre JSP súbory. WebJET CMS najskôr hľadá súbor v projektovom priečinku a ak nie je nájdený použije štandardný súbor z `/apps/` priečinka (#58073).
- Doplnená možnosť nastaviť [meno pre CSS štýl](frontend/examples/template-bare/README.md) v CSS súbore cez komentár `/* editor title: Style Name */`. Meno sa zobrazí v zozname štýlov v editore (#58209).
- Editor - upravený dialóg pre nastavenie `a.btn` - zrušené nastavenie farieb a veľkostí, [používajú sa už len CSS triedy](frontend/setup/ckeditor.md#tlačidlo) rovnako ako pre `button` (#57657-16).
- Dátové tabuľky - možnosť zobrazenia iba ikony bez poradia pre `rowReorder` ak danému stĺpcu pridáme triedu `icon-only` (#58161).
- Dátové tabuľky - nové možnosti pre výber riadkov v tabuľke `toggleSelector` a `toggleStyle`, viac v [sekcii dátových tabuliek](developer/datatables/README.md#možnosti-konfigurácie) (#58161).
- Dátové tabuľky - nová možnosť vlastnej [render](developer/datatables-editor/datatable-columns.md) funkcie pomocou anotácie `@DataTableColumn(...renderFunction = "renderStepName")`. Umožní vám zobraziť v stĺpci zložené hodnoty z viacerých polí a podobne (#58161).
- Dátové tabuľky - pridaná možnosť [presmerovať používateľa](developer/datatables/restcontroller.md#presmerovanie-po-uložení) na inú stránku po uložení záznamu volaním metódy `setRedirect(String redirect)` (#58161).
- Formuláre - Upravené zobrazenie zoznamu formulárov, zrušená trieda `FormAttributesDB`, nahradená triedou `FormService`. Nastavenie formulárov zmenené z tabuľky `form_attributes` na tabuľku `form_settings`. Odporúčame po aktualizácii overiť funkčnosť všetkých formulárov na web stránke (#58161).
- Formuláre - vytvorenie novej tabuľky `form_settings` ako náhradu za tabuľku `form_attributes`, kde sa ukladajú vlastnosti formulárov. Jednotlivé atribúty (nastavenia) sú teraz uložené v samostatných stĺpcoch ako jeden záznam na riadok. Dáta boli do novej tabuľky konvertované pomocou `UpdateDatabase.java` (#58161).
- Prechod na novú tabuľku `form_settings` pre vlastnosti formulárov v `.jsp` súboroch. Je potrebné si spustiť aktualizačný skript `update-2025-0.jsp`, ktorý upraví potrebné `.jsp` (#58161).
- Zoznam formulárov - nastavovanie parametrov/atribútov všetkých typov formulárov presmerované z tabuľky `form_attributes` do novej tabuľky `form_settings` (#58161).
- Dátové tabuľky - pridaná BE podpora pre `row-reorder`, kedy je možné meniť poradie záznamov priamo v dátovej tabuľke pomocou drag&drop (#58161).
- Udalosti - pridaná udalosť [Aktualizácia kódov v texte](developer/backend/events.md#aktualizácia-kódov-v-texte) pre možnosť úprav kódov v texte stránky typu `!CUSTOM_CODE!` a podobne (#54273-63).
- Dátové tabuľky - pridané [Spring udalosti](developer/backend/events-datatable.md) pre možnosť úprav dát v zákazníckych inštaláciách (#54273-63).

### Testovanie

- Doplnený skript [rm-same-images.sh](../../src/test/webapp/rm-same-images.sh) pre odstránenie rovnakých obrázkov pri vytvorení nových snímkov obrazovky (#58113).

![meme](_media/meme/2026-0.jpg ":no-zoom")
