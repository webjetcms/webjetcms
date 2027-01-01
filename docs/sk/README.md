# WebJET CMS 2026

Vitajte v dokumentácii k WebJET CMS verzie 2026. Odporúčame prečítať si [zoznam zmien](CHANGELOG-2026.md) a [roadmap](ROADMAP.md).

## Zoznam zmien vo verzii 2026.53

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