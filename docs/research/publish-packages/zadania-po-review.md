# Publikačné balíky – zadania po architektonickom review

Pracovný plán pre PR #388 po dohode s redaktorom 30. novembra 2026. Východiskom je revízia `cfd9bf2209`. MAIN v tomto dokumente znamená hlavnú verziu obsahu vo WebJET CMS. V kóde sa označuje aj ako LIVE. WORK je zmena uložená v publikačnom balíku.

Produktové rozhodnutia pre nižšie uvedené úlohy sú dostatočné na implementáciu. Tento plán spresňuje [pôvodný návrh](01-rozhodnutia.md) pri konfliktoch, prepínaní administrácie, súboroch, médiách, presunoch stromu a izolácii databázy. Historické výsledky P01–P08 opisujú vtedajšiu implementáciu. Stav prác **po review** evidujeme tu.

## Poradie a evidencia

| Zadanie | Výsledok | Stav |
| --- | --- | --- |
| R1 | Stabilné ID bez zmeny izolácie spoločného `DBPool` | Dokončené a overené 30. 11. 2026 |
| R2 | Médiá v záložke stránky so správnym vlastníkom aj na kópii | Dokončené a overené 30. 11. 2026 |
| R3 | Skutočné prepnutie nepodporovanej obrazovky do MAIN | Dokončené 30. 11. 2026, rozsah overenia nižšie |
| R4 | Správna cesta priečinka v `documents.file_name` | Dokončené a overené 30. 11. 2026 |
| R5 | Voľba MAIN odstráni pracovnú zmenu položky | Dokončené a overené 30. 11. 2026 |
| R6 | Nové súbory a náhrady cez existujúce nahrávanie | Dokončené 30. 11. 2026, samostatná sekcia Súbory overená len bez oprávnenia |
| R7 | Presun a zmazanie sekcie nad aktuálnym obsahom MAIN | Dokončené a overené 30. 11. 2026 |
| R8 | Náhľad súboru a miniatúry bez načítania celého stromu | Dokončené a overené 7. 12. 2026 na MariaDB a v Chromiu |
| R9 | Spoločný spôsob čítania pre URL, stránku, menu a Novinky | Dokončené a overené 7. 12. 2026 na MariaDB a v Chromiu |

Začni R1. R2 a R4 sú opravy pozorovateľného rozdielu medzi náhľadom alebo publikovaním a bežným WebJETom. Pri R2 a R3 sa oplatí najskôr dokončiť R3, aby celowebový prehľad médií mohol použiť spoločné prepnutie. Úlohy dotýkajúce sa rovnakých tried rieš postupne. Po každej úlohe uprav jej stav v tabuľke a k jej sekcii dopíš, čo sa skutočne overilo a na ktorom profile. Jedna úloha patrí do jedného implementačného chatu.

## R1 – Rezervácia ID a izolácia DBPool

**Výsledok pre redaktora.** Nová stránka alebo priečinok dostane v balíku konečné `docId` alebo `groupId`. Názov kampane, text a pripravovaná URL sa do MAIN dostanú až pri publikovaní. Ak čitateľ s `READ_UNCOMMITTED` počas rezervácie zahliadne technický riadok bez redakčného obsahu, je to prijateľné, aj keby ho redaktor videl ako nezverejnenú položku. Po spustení publikovania platia bežné vlastnosti čítania MAIN. Na databáze umožňujúcej čítať nepotvrdené údaje môže návštevník krátko dostať aj verziu, ktorej zápis následne skončí rollbackom.

**Úprava.**

1. Porovnaj [DBPool](../../../src/main/java/sk/iway/iwcm/DBPool.java) s východiskovou vetvou PR. Odstráň závislosť od `BranchAccess` pri preberaní spojenia, nastavovaní izolácie a obsluhe chyby. Bežní volajúci vrátane pomenovaných datasource majú dostať rovnaké správanie pri zapnutých aj vypnutých balíkoch. Zachovaj verejné metódy, doterajšie správanie Oracle a korektné uvoľnenie spojení. Kontrolu požiadaviek na vlastné zapisovacie JDBC a JPA spojenia ponechaj v balíku.
2. V [BranchStore](../../../src/main/java/sk/iway/iwcm/branch/BranchStore.java) ponechaj rezerváciu ID, zápis pracovného riadka a zvýšenie revízie balíka v jednej existujúcej krátkej transakcii. MariaDB získa kľúč technickým insertom a riadok zmaže. SQL Server sa po získaní identity vráti k savepointu. PostgreSQL a Oracle používajú sekvencie. Pri publikovaní zachovaj pridelené ID aj obnovu stavu spojenia po `IDENTITY_INSERT` na SQL Serveri. [BranchRowWriter](../../../src/main/java/sk/iway/iwcm/branch/BranchRowWriter.java)
3. Pre technické inserty nastav na stránke explicitne `available=false`, `searchable=false`, `show_in_menu=false` a `cacheable=false`. Pre priečinok nastav `internal=true`. Použi iba hodnoty vyžadované schémou a technické konštanty. Skontroluj aj [BranchReadiness](../../../src/main/java/sk/iway/iwcm/branch/BranchReadiness.java). Overenie oprávnení na MariaDB, SQL Serveri a Oracle vkladá vlastné skúšobné riadky. Tie potrebujú tie isté vlastnosti. PostgreSQL pri rezervácii technický riadok nepotrebuje.
4. Zosúlaď testy a [vývojársku dokumentáciu](../../sk/developer/apps/webpages/publishing-packages.md) s novou dohodou. Porovnanie starých a nových záruk sa dá dohľadať v [P01](P01-vysledky.md) a v [návrhu rezervácie ID](02a-identifikatory.md).

**Podmienky dokončenia.**

- Pri zapnutej aj vypnutej funkcii reaguje `DBPool` na rovnakú požiadavku volajúceho podľa rovnakých pravidiel. Na MariaDB možno explicitne vyžiadať `READ_UNCOMMITTED`. Vlastné zapisovacie spojenie balíka ďalej vyžaduje aspoň `READ_COMMITTED`.
- Po uložení novej stránky aj priečinka existuje pracovná položka s konečným ID. Pod týmto ID po skončení rezervácie nezostane potvrdený obsahový riadok v MAIN. Pri vynútenej chybe ukladania sa nepotvrdí pracovná položka ani technický riadok. Súbežný bežný insert dostane iné ID. Publikovanie zachová ID použité v odkazoch.
- Na reálnom testovacom profile over, čo sa dá z rezervácie prečítať. Pri čítaní nepotvrdených zmien sa tolerujú iba technické hodnoty. Názov, text a URL zadanej pracovnej stránky musia zostať súkromné a štandardné verejné zobrazenie, menu ani vyhľadávanie ju nesprístupnia.
- Začni testom `./gradlew test --tests 'sk.iway.iwcm.DBPoolIsolationTest'`. Skontroluj aj pôvodné očakávania v `BranchIdPocTest` a `BranchCoreReadPocTest`. Pre skutočnú rezerváciu a zápis použi existujúce databázové scenáre `BranchStorageTest`, `BranchReservationTest` a pre SQL Server `BranchSqlServerTest`. Tieto testy používajú samostatné profily a premenné prostredia. V odovzdaní uveď vykonané prípady, preskočené testy a chýbajúce profily. [Testy balíkov](../../../src/test/java/sk/iway/iwcm/branch) · [Databázové profily](10-podpora-databaz.md)

### Výsledky R1 z 30. 11. 2026

Porovnanie s východiskom PR (`5a649fc7a9`) potvrdilo pôvodné správanie `DBPool` aj pre pomenované datasource a Oracle. Zapnutie balíkov už nemení požadovanú izoláciu ani obsluhu chyby. Pri zlyhaní inicializácie pool uvoľní prevzaté spojenie. Vlastné zápisy balíka naďalej vyžadujú zapisovateľné JDBC a JPA spojenie s izoláciou aspoň `READ_COMMITTED`.

Na MariaDB čitateľ s `READ_UNCOMMITTED` počas otvorenej rezervácie prečítal prázdny názov, navigačný text aj telo stránky, bez pracovnej URL. Všetky štyri príznaky stránky boli vypnuté a priečinok bol interný. Anonymná požiadavka na `ShowDoc` skončila na `/404.jsp`. Priečinok sa nedostal do menu. Pri kontrole oprávnení bolo z druhého spojenia vidieť iba technické riadky s rovnakými hodnotami a po rollbacku oba zmizli. Po uložení balíka sa názov, text a URL načítali z WORK pod rezervovaným ID. Verejný detail, URL, výpis priečinka ani databázové vyhľadávanie stránku nenašli. Vynútená chyba pri ukladaní stránky aj priečinka ponechala pôvodnú revíziu a počty riadkov v MAIN aj WORK.

| Testovací profil | Vykonané overenie |
| --- | --- |
| MariaDB 12.2.2 / InnoDB, jednorazová kópia `webjet_p01` | Pred úpravou prešiel `DBPoolIsolationTest` 23/23. V záverečnom výbere prešlo 48/48 prípadov vrátane aktualizovaného `DBPoolIsolationTest` (10/10), `BranchReadinessTest`, čítania cez JDBC a JPA, piatich scenárov `BranchStorageTest`, generátora médií, súbežného insertu a publikovania 20 stránok. |
| MariaDB 12.2.2 po reštarte DB a testovacej JVM | Na čistej kópii prešlo pred reštartom 5/5 prípadov (obe alokačné skúšky P01/P02, obe nastavenia príznaku v `BranchFlagScopeTest` a voľba izolácie v `BranchIdPocTest`). Po reštarte prešli oba scenáre `afterDatabaseRestart` (2/2). P02 zapísal stránky s ID 1061 a 1059 v opačnom poradí prideľovania. Bežný generátor medzitým spotreboval 1060. Rovnaká skúška prešla pre priečinky aj médiá. |
| MariaDB 10.11 a 11.4 / InnoDB | Na každom profile 3/3. `BranchCoreReadPocTest` overil čítanie otvorenej rezervácie a verejné zobrazenie. Dva scenáre `BranchMergeTest` overili súbeh s bežným insertom a zachovanie odkazov na rezervované ID po publikovaní. |
| SQL Server 2022 | 8/8. Celý `BranchSqlServerTest` overil oprávnenia, izoláciu JDBC/JPA, zámky a obnovenie `IDENTITY_INSERT` po chybe vrátane vyradenia nepoužiteľného spojenia. Oba scenáre súbehu a publikovania prešli aj s rezerváciou cez savepoint. |
| PostgreSQL 16 | 4/4. Oba prípady `BranchPostgresReadinessTest` a oba scenáre súbehu a publikovania so sekvenčnými ID. |
| Oracle 19c | 3/3. Kontrola oboch zapisovacích spojení a skutočného ID vráteného triggerom, súbežná rezervácia zo sekvencie a publikovanie s pôvodnými ID. |

Testy používali samostatné profily Poolman a príznaky `WEBJET_P01_CORE`, `WEBJET_P01_JDBC_URL`, `WEBJET_P02_DB`, `WEBJET_P06_DB` a príznaky príslušného databázového profilu. Reštartové fázy `BranchReservationTest` sa spúšťali oddelene cez `WEBJET_P02_RESTART=before` a `after`. Prípad preskočený v prvej fáze sa vykonal v druhej. V záverečných výberoch bolo 0 zlyhaní a 0 preskočených prípadov. Z verzií povolených kontrolou `BranchReadiness` sa PostgreSQL overil na rade 16. Novšie rady PostgreSQL sa v R1 netestovali.

**Text do prvého chatu**

> Implementuj iba R1 v súbore `docs/research/publish-packages/zadania-po-review.md` na aktuálnej vetve WebJET CMS. Cieľom je zachovať konečné ID a súkromný pracovný obsah pri pôvodnom správaní DBPool pre ostatný WebJET. Prejdi kroky aj podmienky dokončenia v R1 vrátane skúšobných zápisov v BranchReadiness. Spusť relevantné testy, zaznamenaj v R1 výsledky a prípadné neoverené databázové profily. Zmeny nechaj necommitnuté.

## R2 – Médiá jednej stránky

V balíku redaktor spravuje prílohy cez existujúcu záložku *Médiá* konkrétnej stránky. Celowebový prehľad *Webstránky → Médiá* používa po vedomom prepnutí do MAIN. Zo spracovania balíka v `MediaRestController` odstráň celowebový zoznam, výber vlastníka naprieč stránkami a filter podľa cesty vlastníka. Zachovaj prácu s názvom, poradím a kategóriami prílohy. Každé `media_id` má vlastnú zmenu a prípadný konflikt. Plánovanie jednej stránky pri publikovaní nahrádza celú sadu médií, čo by pri súbežných úpravách rôznych príloh zmenilo výsledok.

Pri stránke zobrazenej vo viacerých priečinkoch načítaj aj ulož médium pod ID originálu rovnako ako MAIN. Over doménu a oprávnenie na skutočného vlastníka. Dnes môže pracovná vetva použiť ID otvorenej kópie a príloha po publikovaní z jej verejného výpisu zmizne. Nadviaž na existujúce mapovanie v [MultigroupMappingDB](../../../src/main/java/sk/iway/iwcm/doc/MultigroupMappingDB.java), [čítanie médií](../../../src/main/java/sk/iway/spirit/MediaDB.java) a [kontrolér záložky](../../../src/main/java/sk/iway/iwcm/components/media/MediaRestController.java).

**Overenie.** Cez kópiu stránky v balíku premenuj prílohu *Cenník*. V MAIN pridaj *Reklamačný poriadok*. Obe prílohy musia byť v náhľade aj po publikovaní na origináli aj kópii. Ďalší prípad nech ukáže konflikt pri odlišnej úprave toho istého média. [BranchMediaEditorTest](../../../src/test/java/sk/iway/iwcm/branch/BranchMediaEditorTest.java)

### Výsledky R2 z 30. 11. 2026

- **Záložka Médiá.** Cez kópiu #2040212 redaktor v balíku #2411 premenoval *Cenník* na *Letný cenník* (médium #233), pridal a odstránil dočasnú prílohu a pridal ďalšiu prílohu #235. Po otvorení originálu #2040211 videl pri novej prílohe poradie 25 a kategóriu *autotest R2 dokumenty*. V MAIN mal cenník stále pôvodný názov. Redaktor tam cez záložku originálu pridal *Reklamačný poriadok* (#236) a uložil stránku.
- **Náhľad a publikovanie.** Chromium zobrazilo všetky tri odkazy na samostatných URL originálu aj kópie v náhľade. Po publikovaní zobrazili rovnaké odkazy obe verejné URL. Balík #2411 obsahoval dve zmeny médií (#233 a #235). Príloha #236 pridaná v MAIN ostala zachovaná. Databázová kontrola potvrdila pri všetkých troch médiách vlastníka #2040211 a pri balíku nulový počet zmien stránok.
- **Konflikt.** V balíku #2412 redaktor cez kópiu zmenil názov média #233 na *Cenník WORK*, v MAIN cez originál na *Cenník MAIN*. Porovnanie tejto položky zobrazilo pôvodný *Letný cenník* aj oba nové názvy. Tlačidlo publikovania bolo zablokované a balík zostal rozpracovaný.
- **Overenie.** Na Jave 17 a jednorazovej MariaDB 12.2.2/InnoDB (`webjet_p01`, profil `poolman-local-p01.xml`) prešlo 31/31 Java testov bez preskočenia. Výber zahŕňal `BranchMediaEditorTest`, `BranchMediaReadTest`, `BranchMediaRowsTest`, `MediaRestControllerTest`, `BranchResourcesTest` a `BranchMergeTest.mediaOnlyPublicationRefreshesReadersOnce`. Testy overili aj odmietnutie požiadaviek bez stránky, neprístupného originálu a originálu z cudzej domény. Pri kópii so starším dátumom uloženia test overil viditeľnosť podľa dátumu originálu. Na lokálnom WebJETe `iwcm.interway.sk:8086` prešli v jednom behu oba [scenáre v Chromiu](../../../src/test/webapp/tests/webpages/branch-media.js).

Pre opakovanie prehliadačového testu nastav `WEBJET_R2_FIXTURE` na cestu k JSON súboru s testovacou doménou (`domain`), ID a verejnými cestami originálu a kópie (`original`, `copy`, `originalPath`, `copyPath`), ID prílohy *Cenník* (`media`), ID povolenej kategórie (`category`) a ID dvoch prázdnych balíkov (`publishBranch`, `conflictBranch`). Na oboch stránkach musí byť viditeľný výpis médií. Prvý scenár publikuje testovací balík.

## R3 – Vedomé prepnutie do MAIN

Pri otvorení nepodporovanej sekcie, napríklad šablón alebo celowebového prehľadu médií, redaktor potvrdí prechod do MAIN. Zmení sa skutočný výber v session aj údaj v hlavičke. Po návrate na Webstránky zostane zvolená MAIN. Balík si redaktor opäť vyberie v hlavičke. Nahraď dočasné výnimky jednotlivých obrazoviek a ich dedenie do vnorených dialógov týmto prepnutím. Zachovaj existujúce pravidlá prístupu a ochranu pred zápisom zo starej karty. [BranchProductionSection](../../../src/main/java/sk/iway/iwcm/branch/BranchProductionSection.java) · [Prepínač administrácie](../../../src/main/webapp/admin/v9/src/js/branch-switcher.js)

**Overenie.** Otvor balík v dvoch kartách. V prvej potvrď prechod do šablón. Pokus uložiť rozpísanú stránku v druhej karte sa zastaví, text zostane vo formulári a MAIN sa nezmení. Pri odmietnutí prepnutia zostáva aktívny balík. Samostatná sekcia *Súbory* patrí k podporovaným vstupom R6. [Existujúci browserový test](../../../src/test/webapp/tests/webpages/branch-switcher.js)

### Výsledky R3 z 30. 11. 2026

- **Dve karty v Chromiu.** V prvej karte zostal v CKEditore rozpísaný text stránky. V druhej odmietnutie prechodu do Šablón ponechalo balík v session aj v hlavičke. Po potvrdení sa otvorili Šablóny v MAIN. Návrat na Webové stránky zachoval MAIN. Pokus o uloženie z prvej karty dostal HTTP 409, editor zobrazil hlásenie a ponechal rozpísaný text. HTML tej istej stránky prečítané z MAIN pred pokusom a po ňom bolo zhodné. Zhodoval sa aj SHA-256 databázového výpisu stránky #1940124 a jej histórie pred browserovým behom a po ňom. Balík sa dal znova vybrať v hlavičke.
- **Médiá a Súbory.** Záložka Médiá konkrétnej stránky sa otvorila v balíku. Priamy odkaz na celowebové Médiá ponúkol prepnutie a po potvrdení vybral MAIN. Použitý profil Community nemá prístup do celowebového prehľadu ani do samostatnej sekcie Súbory. Prehliadač overil zamietnutie prístupu v oboch prípadoch. Prechod požiadavky do sekcie Súbory s aktívnym balíkom overil `BranchFilterTest`.
- **Prostredie.** Java 17, MariaDB 12.2.2/InnoDB, jednorazová kópia `webjet_p01`, profil `poolman-local-p01.xml` a lokálny WebJET na `iwcm.interway.sk:8086`. Prešlo 75/75 testov v triedach `BranchFilterTest`, `BranchAccessTest`, `BranchContextsTest`, `BranchRestControllerTest` a `BranchGatewayTest` s príznakom `WEBJET_P03_DB=true`. V Chromiu prešli všetky štyri spustené scenáre v [branch-switcher.js](../../../src/test/webapp/tests/webpages/branch-switcher.js). Dvojkartový scenár používa `WEBJET_R3_BRANCH_ID` a `WEBJET_R3_DOC_ID`. Pri viacerých doménach možno určiť aj `WEBJET_R3_DOMAIN`.

## R4 – Cesta priečinka pri publikovaní stránky

Bežný editor ukladá do `documents.file_name` cestu zostavenú z názvov redakčných priečinkov. Pre interný priečinok platí osobitné správanie a pole má limit 255 znakov. Publisher balíka sem dnes zapisuje verejnú `virtual_path`. Aj výpočet náhľadu využíva `file_name` ako pomocné pole pre URL. Zjednoť pravidlo v module stránok a pri výpočte cesty použi príslušný strom MAIN alebo balíka. Vlastníkom priebehu publikovania a záznamu o dokončení položky zostáva balík. [EditorService](../../../src/main/java/sk/iway/iwcm/editor/service/EditorService.java) · [BranchPublishRows](../../../src/main/java/sk/iway/iwcm/branch/BranchPublishRows.java) · [BranchView](../../../src/main/java/sk/iway/iwcm/branch/BranchView.java)

**Overenie.** Stránku s vlastnou URL umiestni do priečinka, ktorého redakčný názov sa líši od verejnej cesty. Cez balík zmeň iba nadpis. Po publikovaní musí vyhľadávanie obmedzené na tento priečinok stránku stále nájsť. Over tiež samostatný výpočet URL a cesty po premenovaní priečinka. [SearchAction](../../../src/main/java/sk/iway/iwcm/doc/SearchAction.java)

### Výsledky R4 z 30. 11. 2026

Bežné uloženie, plánované publikovanie aj balík používajú `GroupsDB.getDocumentFileName`. Náhľad číta názvy priečinkov zo stromu balíka. Pri publikovaní sa cesta počíta zo stromu MAIN po zápise priečinkov. Pre interný priečinok sa uloží `NULL`. Limit 255 znakov platí aj po zakódovaní znakov, napríklad `&`. Verejná URL sa počíta samostatne.

| Skúška v Chromiu | Výsledok |
| --- | --- |
| Zmena nadpisu | V bežnom editore vznikol cenník #2040404 s vlastnou URL `/akcia/cennik.html`. V balíku #2441 redaktor zmenil iba nadpis. Náhľad aj publikovaná história obsahovali `file_name` rovné `/Produkty/Letná ponuka`. Databázové vyhľadávanie výrazu *ponukacennik* obmedzené na *Letnú ponuku* vrátilo nový nadpis. Kliknutie otvorilo cenník na pôvodnej URL. |
| Premenovanie priečinka | V balíku #2442 sa *Letná ponuka* zmenila na *Jesenná ponuka* a URL segment z `leto` na `jesen`. Šablóna v náhľade zobrazila na oboch stránkach `/Produkty/Jesenná ponuka`. Cenník si ponechal vlastnú URL. Stránka *Podmienky* #2040401 sa otvorila na zdedenej URL `/produkty/jesen/podmienky.html`. Pred publikovaním MAIN ešte zobrazoval pôvodnú cestu a *Podmienky* na `/produkty/leto/podmienky.html`. Po publikovaní sa obe stránky zhodovali s náhľadom a priečinkové vyhľadávanie opäť našlo cenník. |

Oba balíky skončili v stave `MERGED`. Pri prvom uložení v balíku editor popri nadpise aktualizoval čas uloženia a prázdny zoznam oprávnených skupín zapísal ako prázdny reťazec. Obsah, navigačný názov aj URL zostali zhodné.

Na Jave 17 a jednorazovej MariaDB 12.2.2/InnoDB (`poolman-local-p01.xml`) prešlo 87/87 Java testov bez preskočenia. Výber zahŕňal `BranchEditorTest`, `BranchViewTest`, päť prípadov `BranchMergeTest`, `EditorServiceTest`, `WebpagesUrlTest`, `PageUrlStopWordsTest` a `PlannedChangesIntegrationTest`. Samostatne sa overilo premenovanie bez zmeny URL segmentu, limit dĺžky pri plánovanej revízii a odstránenie starej cesty pri publikovaní do interného priečinka.

[Prehliadačový regresný test](../../../src/test/webapp/tests/webpages/branch-folder-path.js) prešiel na lokálnom WebJETe `iwcm.interway.sk:8086`. Na zopakovanie používa `WEBJET_R4_FIXTURE` s cestou k JSON súboru s doménou (`domain`), ID priečinka *Letná ponuka* (`group`), ID dvoch prázdnych balíkov (`titleBranch`, `folderBranch`) a URL stránky s databázovým vyhľadávaním v tomto priečinku (`search`). Testovací priečinok má samostatnú hlavnú stránku. Stránka *Podmienky* obsahuje text *autotest R4 zdedená adresa*, dedí URL priečinka a používa názov `podmienky.html`. Cenník a *Podmienky* používajú [testovaciu šablónu vypisujúcu file_name](../../../src/test/webapp/fixtures/branch-folder-path.jsp).

## R5 – Rozhodnutie pri konflikte zmení pracovnú položku

Voľba *Použiť hlavnú verziu* vyradí vlastnú úpravu danej položky z balíka. Editor, náhľad, menu a Novinky potom čítajú aktuálny MAIN vrátane jeho ďalších zmien. Ostatné zmeny kampane, napríklad presunutie rodičovského priečinka, platia ďalej. Existujúca história môže zostať. Obnova zahodeného návrhu sa nevyžaduje. Pri voľbe WORK zachovaj pracovnú úpravu a zaznamenaj odsúhlasený stav MAIN, aby ďalšia súbežná zmena znovu prešla kontrolou. Rešpektuj položky už aplikované počas čiastočného publikovania. [BranchMergeService](../../../src/main/java/sk/iway/iwcm/branch/BranchMergeService.java) · [BranchDecision](../../../src/main/java/sk/iway/iwcm/branch/BranchDecision.java)

**Overenie.** V balíku nazvi položku *Letná ponuka*, v MAIN *Katalóg*. Zvoľ MAIN a potom v MAIN zmeň názov na *Sortiment*. Vo všetkých podporovaných pohľadoch sa zobrazí *Sortiment* a publikovanie ho neprepíše. Pri variante s voľbou WORK zmeň MAIN ešte raz a over opätovnú kontrolu aj pri plánovanom spustení. [Browserový scenár konfliktov](../../../src/test/webapp/tests/webpages/branch-p06.js)

### Výsledky R5 z 30. 11. 2026

Voľba MAIN vyradí vlastnú zmenu stránky, priečinka, média alebo súboru. Ak sa zároveň presúva nadradený priečinok, v balíku zostane záznam potomka pre prepočet umiestnenia. Jeho obsah a názov sa čítajú z aktuálneho MAIN. Nová úprava v editore začne od zobrazenej verzie. Voľba WORK ponechá návrh a uloží odtlačky odsúhlasených verzií. Pri ďalšom odlišnom zápise do MAIN treba rozhodnutie zopakovať.

**Java.** Na Jave 17 a jednorazovej MariaDB 12.2.2/InnoDB s profilom `poolman-local-p01.xml` prešlo 123 testov. Jedenásť podmienených prípadov sa preskočilo (päť pre Oracle a šesť príprav dát pre prehliadač). Testy pokryli všetky štyri typy položiek, odmietnutie staršej revízie balíka aj odtlačku MAIN, zachovanie novších verejných bajtov súboru bez zápisu do jeho histórie a zastavenie ručného aj plánovaného publikovania po novej zmene MAIN. Dva prípady s presunom priečinka prešli aj po doplnení kontroly zdedenej URL. Pri obnove po prerušení sa čakajúca stránka zverejnila na novej URL s názvom *Sortiment*. Prvá, už zapísaná stránka si zachovala obsah aj počet záznamov histórie. [Java testy publikovania](../../../src/test/java/sk/iway/iwcm/branch/BranchMergeTest.java)

**Voľba MAIN v prehliadači.** V balíku #2780 mala stránka #2044280 pracovný názov *Letná ponuka* a v MAIN názov *Katalóg*. Po voľbe MAIN ju redaktor v hlavnej verzii premenoval na *Sortiment*. Editor balíka, náhľad stránky, menu aj Novinky zobrazili *Sortiment* v presunutom priečinku. Balík skončil v stave `MERGED`. Verejné menu a Novinky sa zhodovali s náhľadom a stránka si zachovala aj pôvodný čas posledného uloženia z MAIN.

**Voľba WORK v prehliadači.** Redaktor v balíku #2784 ponechal *Letnú ponuku*, naplánoval publikovanie na 20:34 a následne v MAIN zmenil názov stránky #2044368 na *Sortiment*. Pri najbližšom behu plánovač uviedol ID stránky aj dôvod, prečo je voľba zastaraná. Balík prešiel zo stavu `SCHEDULED` do `NEEDS_ATTENTION`. Všetky položky zostali v stave `PENDING`, pracovný návrh si zachoval názov *Letná ponuka* a verejná stránka názov *Sortiment*.

Na lokálnom WebJETe `iwcm.interway.sk:8086` prešlo v Chromiu všetkých šesť scenárov. Obnova balíka #2782 dokončila čakajúce položky a už zapísanej stránke zachovala obsah, autora aj čas uloženia. Na zopakovanie priprav čerstvé testovacie balíky vrátane `BranchMergeTest.prepareBrowserScheduledConflict`. Pre prípravu dát aj beh v prehliadači použi rovnaký adresár `WEBJET_P06_FIXTURES`. [Scenáre branch-p06.js](../../../src/test/webapp/tests/webpages/branch-p06.js)

Pre priečinky, jednotlivé médiá a súbory sa samotná voľba MAIN overila v Java testoch. V prehliadači sa konflikt riešil na stránke. Databázové profily PostgreSQL, SQL Server a Oracle sa v R5 nespúšťali.

## R6 – Nahratie súborov a náhrada na rovnakej URL

Redaktor raz vyberie balík a používa `wj_image.pug`, `wj_link.pug`, elFinder v sekcii *Súbory* aj drag & drop do editora. Balík dovolí pridať nový súbor a nahradiť existujúci na rovnakej logickej URL. Drag & drop zachová výber adresára stránky aj dnešné prideľovanie názvu pri kolízii. Pripravený upload či náhradu možno vyradiť z balíka. Presun, premenovanie a zmazanie už **verejného** súboru vyžadujú MAIN. Pôvodné Q17 povoľuje vytvorenie prázdneho súborového adresára. Pri tomto zúžení ho ponechaj. Priečinky webových stránok rieši R7.

Využi spoločný kód s plánovaním z PR #362 tam, kde obe cesty vykonávajú rovnakú prácu. Začni invalidáciou súboru a miniatúr a sprístupnením cieľových ciest individuálnych plánov pre kontrolu kolízií. Pri zdieľaní fyzickej výmeny súboru zachovaj zálohu, detekciu novšej zmeny v MAIN a pokračovanie po prerušení. V #362 súbory patria jednej stránke, v balíku celej kampani. [BranchFiles](../../../src/main/java/sk/iway/iwcm/branch/BranchFiles.java) · [PlannedChangesService](../../../src/main/java/sk/iway/iwcm/doc/PlannedChangesService.java) · [BranchPublishService](../../../src/main/java/sk/iway/iwcm/branch/BranchPublishService.java)

**Overenie.** Nový leták je pred publikovaním dostupný len v balíku. Pri náhrade `/files/cennik.pdf` verejný web stále poskytuje pôvodné PDF a nezmenená stránka v náhľade otvára nové. Pri publikovaní súboru sa vymení obsah na tej istej URL. Over reálny drag & drop s konečnou URL v HTML, vyradenie náhrady a individuálne plánovanie stránky z #362. [Browserové testy súborov](../../../src/test/webapp/tests/webpages/branch-p05.js) · [PlannedChangesIntegrationTest](../../../src/test/java/sk/iway/iwcm/doc/PlannedChangesIntegrationTest.java)

### Výsledky R6 z 30. 11. 2026

**PDF v náhľade a na verejnom webe.** Redaktor nahral cez dialóg odkazu nový `/files/letak.pdf` a náhradu `/files/cennik.pdf`. Vyradený leták zmizol zo zoznamu a dal sa znova nahrať. Po vyradení náhrady poskytol náhľad pôvodný cenník. Príkazom *Aktualizovať súbor* potom redaktor vybral inak pomenované PDF. Cieľom zostal `/files/cennik.pdf`. Na neupravenej stránke `/autotest-r6/ponuka.html` otvoril odkazy *Cenník* aj *Leták*. Obe PDF v náhľade mali rovnaký SHA-256 ako nahraté súbory. Pred publikovaním dostal neprihlásený návštevník pôvodný cenník (HTTP 200) a pre leták HTTP 404. Po publikovaní obe verejné URL vrátili HTTP 200 s novými bajtmi. Balík #2931 skončil v stave `MERGED` s dvoma súbormi v stave `DONE` a bez pracovnej zmeny stránky.

**Obrázok v uloženom HTML.** V obrazovom dialógu redaktor nahradil `foto.png`, potom rovnaký názov pretiahol na editačnú plochu CKEditora. Po uložení a opätovnom otvorení stránky #2050601 zostali obe URL v adresári stránky. V balíku #2932 mal pretiahnutý obrázok v uloženom HTML cestu `/images/autotest-r6/62_foto.png`.

**Porovnanie obrázkov.** V balíku #1 pôvodné odkazy pre `/images/produktova-stranka/money.jpg` vracali HTTP 403. Po oprave sa oba náhľady načítali. Kliknutím na hlavný obrázok sa v novej karte otvorila verzia s rozmermi 1278 × 904 px, kliknutím na pracovný obrázok verzia 1080 × 1080 px. Obe požiadavky vrátili HTTP 200. Regresný test v Chromiu otvoril obe verzie aj cez tlačidlo *Otvoriť súbor* a overil SHA-256 prijatých bajtov oproti pôvodnému a nahratému obrázku.

**Prázdny adresár a kolízia plánov.** Prázdny adresár vytvorený v elFinderi zostal viditeľný po opätovnom otvorení dialógu. Individuálny plán stránky #2050602 obsahoval súbor pre `/files/kolizia.pdf`. Keď redaktor nahral súbor na tú istú cestu do balíka, porovnanie uviedlo ID stránky a zablokovalo publikovanie. Priame požiadavky na presun, premenovanie aj zmazanie verejného cenníka server v balíku zamietol.

Modul individuálneho plánovania poskytuje zoznam cieľových ciest pre zvolenú stránku. Balík používa tento zoznam pri kontrole kolízií. Súbory balíka ostávajú spoločné pre celú kampaň. Oba spôsoby publikovania používajú rovnaký kód na zálohu, atómovú výmenu a vyčistenie cache. [PlannedAssetPaths](../../../src/main/java/sk/iway/iwcm/doc/PlannedAssetPaths.java) · [FilePublication](../../../src/main/java/sk/iway/iwcm/io/FilePublication.java)

**Java a zostavenie.** Na Jave 17 a MariaDB 12.2.2 prešlo všetkých 50 vybraných testov. Pokryli vyradenie nového súboru aj náhrady, zmenu MAIN po vyradení, izoláciu domén, vyčistenie cache súboru a jeho miniatúr, zachovanie zálohy a obnovu po prerušení výmeny. Pri opakovaní individuálneho plánu ostala zachovaná aj novšia úprava alebo zmazanie v MAIN. Produkčné zostavenie administrácie prešlo. [BranchFilesTest](../../../src/test/java/sk/iway/iwcm/branch/BranchFilesTest.java) · [BranchMergeTest](../../../src/test/java/sk/iway/iwcm/branch/BranchMergeTest.java) · [PlannedChangesIntegrationTest](../../../src/test/java/sk/iway/iwcm/doc/PlannedChangesIntegrationTest.java)

**Rozsah overenia v prehliadači.** V Chromiu prešli štyri scenáre R6. V samostatnej sekcii *Súbory* lokálny profil Community nemal modul `menuFbrowser`. Prehliadač tam overil zamietnutie prístupu. Nahratie, náhrada a vyradenie priamo v tejto sekcii s oprávneným účtom zostávajú neoverené. Tie isté operácie prešli v elFinderi otvorenom z editora.

Na zopakovanie spusti `codeceptjs run tests/webpages/branch-p05.js --grep R6` s `CODECEPT_URL` testovacej domény a `WEBJET_R6_FIXTURE` nastaveným na cestu k JSON súboru. Ten obsahuje štyri čerstvé balíky (`pdfBranch`, `imageBranch`, `collisionBranch`, `filesBranch`), doménu `domain`, ID editovanej stránky `editor`, cestu k neupravenej stránke `unchangedPage`, ID stránky s plánom `planPage`, logický adresár obrázka `imageFolder`, pôvodné PDF `original`, vstupný adresár `uploadDir` a súbor s prihlásením `loginFile`. Vstupné `cennik.pdf` a `kolizia.pdf` majú rovnaký obsah, odlišný od verejného cenníka. Priprav aj verejný `foto.png`, jeho náhradu a nový `letak.pdf` vo vstupnom adresári. [Scenáre branch-p05.js](../../../src/test/webapp/tests/webpages/branch-p05.js)

## R7 – Reorganizácia stromu nad aktuálnym MAIN

Balík musí umožniť naraz vytvoriť sekciu, presunúť existujúci podstrom a zmazať vybraný obsah. Zachyť presun priečinka a jeho odvodené dôsledky pre menu a URL tak, aby neupravená podstránka priebežne čítala vlastný obsah z MAIN. V porovnaní má byť zrejmé, čo redaktor presunul a komu sa tým mení umiestnenie alebo zdedená URL. Pri publikovaní over oprávnenia, kolízie výsledných URL a aktuálny rozsah dotknutého podstromu. [BranchEditor](../../../src/main/java/sk/iway/iwcm/branch/BranchEditor.java) · [BranchMergeService](../../../src/main/java/sk/iway/iwcm/branch/BranchMergeService.java)

**Overenie.** V balíku presuň *Servis* zo *Služieb* pod *Podporu*. Kolega v MAIN opraví telefón na pôvodnej podstránke *Reklamácie* a do *Servisu* pridá *Záruku*. Náhľad aj publikovaný web majú ukázať obe stránky na novom mieste a nový telefón bez obsahového konfliktu. Ak je pripravené **zmazanie** *Servisu*, nová *Záruka* vyžaduje výslovné potvrdenie rozšíreného zmazania. Naplánované publikovanie dovtedy počká. [Testy stromu](../../../src/test/webapp/tests/webpages/branch-p04.js)

### Výsledky R7 z 30. 11. 2026

**Presun sekcie.** V balíku #3521 redaktor presunul iba *Servis* zo *Služieb* pod *Podporu*. Potom v MAIN opravil telefón na stránke *Reklamácie* a vytvoril stránku *Záruka*. Po návrate do balíka redakčný strom ukázal *Servis* pod *Podporou* a v priečinku obe stránky. V prehľade bol pri priečinku uvedený *Presun sekcie* a pri potomkoch *Zdedené umiestnenie*. V Chromiu sa obe stránky otvorili cez skutočné menu pod *Podpora → Servis* na URL s cestou `/podpora/servis/`. *Reklamácie* zobrazili opravený telefón `02/5550 0102` v náhľade aj po publikovaní. Obe publikované stránky mali v databáze rovnakú cestu priečinka v `file_name`, `/autotest-r7-move-kontrola/Podpora/Servis`.

**Zmazanie sekcie.** Po príprave zmazania sa v hlavnej verzii do *Servisu* pridala *Záruka*. Porovnanie ju uviedlo medzi prírastkami. Po zatvorení potvrdenia redaktor otvoril jej obsah z verejného menu. Pri ďalšom otvorení balíka #3522 potvrdil rozšírený zoznam a spustil publikovanie. Až potom *Servis* aj *Záruka* zmizli z verejného menu. Oba balíky skončili v stave `MERGED`. Každé ďalšie rozšírenie vyžaduje nové porovnanie. Ak prírastok nájde plánovač, balík prejde do stavu `NEEDS_ATTENTION`. Redaktor ho môže vrátiť do konceptu, skontrolovať prírastky a znovu naplánovať.

**Prerušené publikovanie.** Integračný test prerušil presun po zápise prvej stránky. Overil ohlásenú chybu (`MERGE_FAILED`) aj ukončenie procesu, pri ktorom balík zostal v stave `MERGING`. Po obnovení ostal počet záznamov histórie zapísanej stránky rovnaký. Čakajúca stránka prevzala ďalšiu opravu z MAIN a do presunu sa zahrnula aj stránka pridaná počas prerušenia. Pri zmazaní pribudla ďalšia stránka tesne pred presunom sekcie do koša. Zostala dostupná a publikovanie pokračovalo až po potvrdení nového rozsahu. História už spracovaných stránok sa zachovala. [Testy publikovania a obnovy](../../../src/test/java/sk/iway/iwcm/branch/BranchMergeTest.java)

**Rozsah overenia.** Na MariaDB prešlo 129 Java testov. Vynechaných bolo päť testov pre Oracle a šesť pomocných úloh na prípravu dát. Rozšírený test prírastku počas zmazania prešiel aj samostatne. Testy pokryli vlastnú aj zdedenú URL, vynútené prepočítanie URL, pridelenie hlavnej stránky prázdnemu priečinku, konflikt výslovných úprav podľa R5, kolíziu cieľovej URL a kontrolu práv na nový podpriečinok. Ručný presun a zmazanie overili dva scenáre v Chromiu. Plánovač a prerušenie publikovania overili Java testy. Správanie na PostgreSQL, SQL Serveri a Oracle a v ďalších prehliadačoch zostáva neoverené.

**Zopakovanie v prehliadači.** Priprav dve samostatné sekcie a dva prázdne balíky. Na jednorazovej MariaDB spusti pre každú sekciu prípravu dát s novým segmentom `@slug`, názvom `@domain` a jeho ID `@domainId`. Výstup JSON ulož do `move.json` a `delete.json`. Do rovnakého adresára priprav lokálny `login.properties` s položkami `login` a `password`. Spusti `codeceptjs run tests/webpages/branch-p04.js --grep R7` s týmto adresárom v `WEBJET_R7_FIXTURES` a testovacou URL v `CODECEPT_URL`. [Príprava dát](../../../src/test/webapp/fixtures/branch-section.sql) · [Browserové scenáre R7](../../../src/test/webapp/tests/webpages/branch-p04.js)

## R8 – Náhľad obrázka bez načítania stromu

Originál aj miniatúra vyhľadajú pracovný súbor podľa ID balíka a odtlačku normalizovanej logickej cesty. MariaDB pri `EXPLAIN` použila unikátny index `uk_branch_files_path(branch_id, path_key)` s odhadom jedného riadka. Pri nájdenom zázname sa overí aj uložená cesta a výber MAIN/WORK podľa R5. Pred čítaním pracovných bajtov sa overí umiestnenie súboru v súkromnom úložisku a jeho SHA-256. [BranchFiles](../../../src/main/java/sk/iway/iwcm/branch/BranchFiles.java) · [BranchStore](../../../src/main/java/sk/iway/iwcm/branch/BranchStore.java)

WebJET overí schému, databázové oprávnenia a zápis do úložiska pri prvom použití balíka na danom uzle, napríklad pri otvorení náhľadu alebo spracovaní frontu plánovačom. Súbežné požiadavky zdieľajú výsledok vrátane prípadnej chyby. Zmena nastavení balíkov, typu uzla alebo umiestnenia súborov zneplatní výsledok. Novú kontrolu vykoná až ďalšie použitie. Pri každom čítaní súboru overí stav balíka a skontroluje, či má používateľ zo session prístup k doméne a k zdrojovej ceste. To platí aj pre už vygenerovanú miniatúru a pre rozmery zakódované v názve súboru. [BranchReadiness](../../../src/main/java/sk/iway/iwcm/branch/BranchReadiness.java) · [BranchFilter](../../../src/main/java/sk/iway/iwcm/branch/BranchFilter.java) · [ThumbServlet](../../../src/main/java/sk/iway/iwcm/editor/ThumbServlet.java)

**Prvé použitie po reštarte.** SQL log na MariaDB zachytil pri štarte aplikácie aj pri prihlásení redaktora nula kontrol schémy balíkov. Súbežné prvé požiadavky na originál a miniatúru vyvolali jednu kontrolu. Pri opakovaní požiadavky na miniatúru sa kontrola už nespustila.

**Meranie zo 7. 12. 2026.** Obe merania použili Chromium, rovnakú izolovanú MariaDB 12.2.2, profil `poolman-local-p01.xml`, doménu `iwcm.interway.sk`, balík 8001 a stránku `/autotest-r8.html`. Stránka obsahovala tri originály 64 × 64 px a ich miniatúry 16 × 16 px. Po načítaní celej stránky som v prihlásenej relácii zopakoval každú meranú požiadavku samostatne. Pre HTML, náhradu `/images/r8/replace.png` a jej miniatúru `/thumb/images/r8/replace.png?w=16&h=16` som zachytil samostatný interval v MariaDB general logu. Pri meraní miniatúry už privátna cache obsahovala výsledok.

| Druh SQL dotazu (pred → po) | HTML stránky | Originál | Miniatúra z cache |
| --- | ---: | ---: | ---: |
| Overenie schémy a generátora ID (11 dotazov na tabuľky, 3 na stĺpce, 1 na `pkey_generator`) | 15 → 0 | 15 → 0 | 15 → 0 |
| Metadáta balíka v `branches` | 3 → 2 | 3 → 1 | 3 → 1 |
| Strom priečinkov cez `WITH RECURSIVE` | 1 → 1 | 1 → 0 | 1 → 0 |
| Zoznamy pracovných stránok, priečinkov, médií a súborov | 4 → 4 | 4 → 0 | 4 → 0 |
| Metadáta a obsah stránok z MAIN | 2 → 2 | 1 → 0 | 1 → 0 |
| Aktuálny účet, skupiny oprávnení a zakázané položky | 0 → 0 | 0 → 0 | 0 → 0 |
| Jeden pracovný súbor podľa balíka a cesty | 0 → 0 | 0 → 1 | 0 → 1 |
| Rozmery galérie z `gallery_dimension` | 0 → 0 | 0 → 0 | 1 → 1 |
| Overenie spojenia cez `SELECT 1` | 0 → 1 | 0 → 0 | 0 → 0 |
| **Čítacie dotazy spolu** | **25 → 10** | **24 → 2** | **25 → 3** |

Log zachytil aj príkazy spojenia. Pre HTML klesol počet `SET` zo 16 na 12, pre originál z 12 na 4 a pre miniatúru zo 16 na 8. Počet `ROLLBACK` klesol pri každej požiadavke z dvoch na jeden. Spolu s týmito príkazmi bolo v logu pre HTML 43 → 23, pre originál 38 → 7 a pre miniatúru 43 → 12 SQL príkazov.

**Obsah a prístup.** Nezmenený zlatý obrázok aj jeho miniatúra mali zhodné bajty v náhľade a na verejnom webe. Náhrada bola v oboch veľkostiach modrá v náhľade a červená na verejnom webe. Nový zelený obrázok aj jeho miniatúra vrátili v náhľade 200 a na verejnom webe 404. Všetkých šesť odpovedí náhľadu malo `Cache-Control: private, no-store, max-age=0`. Na disku obsahovala verejná cache dve miniatúry z MAIN. Pracovné miniatúry boli v `branchStorageRoot/thumbs/8001`.

V integračnom HTTP teste redaktor načítal miniatúru dvakrát. Po obmedzení prístupu k adresáru na skupinu, do ktorej nepatril, dostal v tej istej relácii 403 pre originál aj hotovú miniatúru. Po odstránení ochrany bola miniatúra opäť dostupná. Po uzavretí balíka (`CANCELLED`) vrátili obe URL 409. Anonymná požiadavka na miniatúru náhľadu vrátila 403.

**Testy.** Na MariaDB prešlo 176 cielených Java testov, bez vynechaní. Zahŕňajú zmenu ochrany adresára, súkromnú cache, pomenované rozmery a výrezy, voľby MAIN/WORK, zmazaný súbor, poškodené aj chýbajúce pracovné bajty a súbežné prvé použitie. Overili aj zapamätanie úspechu a chyby, zachovanie výsledku po nesúvisiacej zmene a odložené overenie po zmene nastavení úložiska. SQL meranie a prehliadačové scenáre sa vykonali na uvedenom profile. PostgreSQL, SQL Server, Oracle a ďalšie prehliadače ostávajú neoverené. [BranchGatewayTest](../../../src/test/java/sk/iway/iwcm/branch/BranchGatewayTest.java) · [BranchThumbnailTest](../../../src/test/java/sk/iway/iwcm/branch/BranchThumbnailTest.java) · [BranchFilesTest](../../../src/test/java/sk/iway/iwcm/branch/BranchFilesTest.java)

## R9 – Hranica medzi modulom stránok a balíkom

Začni jedným tokom od verejnej URL cez stránku po menu a Novinky. Modul stránok má určovať význam operácií ako nájdenie stránky, načítanie stromu a výber zdroja pre zoznam. Balík poskytuje pracovný pohľad pre autorizovaný request. Zachovaj verejné metódy `DocDB` a `GroupsDB` pre existujúcich volajúcich. Pri implementácii vyber najmenšiu zmenu, ktorá odstráni dnešnú spätnú väzbu medzi jadrom a pracovným čítaním na tomto toku. Pred zásahom ukáž konkrétne volania a over výsledok na rovnakom scenári po zmene. [DocDB](../../../src/main/java/sk/iway/iwcm/doc/DocDB.java) · [BranchReadService](../../../src/main/java/sk/iway/iwcm/branch/BranchReadService.java) · [Návrh Noviniek](03a-novinky.md)

**Overenie.** Z titulky náhľadu otvor novú stránku cez skutočné menu aj filtrovaný výpis Noviniek. Novinky musia pracovať s pracovnými stránkami už pred filtrovaním, počítaním, radením a stránkovaním. Skontroluj výsledok po publikovaní a bežný web s vypnutými balíkmi. Presný tvar rozhrania je technické rozhodnutie nad kódom po R5 a R7. [BranchNewsRenderTest](../../../src/test/java/sk/iway/iwcm/branch/BranchNewsRenderTest.java) · [Browserový scenár náhľadu](../../../src/test/webapp/tests/webpages/branch-p03.js)

### Výsledky R9 zo 7. 12. 2026

**Pred úpravou.** Pri otvorení titulky kontroloval `BranchFilter` URL cez `BranchReadService.docIdFromUrl`. Aj `DocDB.getVirtualPathDocId` a `getDocIdFromURLImpl` volali túto službu, keď našli pracovný pohľad. Služba v náhľade hľadala v metadátach `BranchView`, v MAIN volala späť `DocDB.getDocIdFromURLImpl`. Podobne `DocDB.getDocLink` delegoval pracovný odkaz na `BranchReadService.docLink`. `MenuULLI` si pýtalo priečinky a stránky cez `GroupsDB` a `DocDB`. Obe triedy poznali konkrétny `BranchView`. `NewsQuery` získaval zdroj zoznamu aj počtu priamo cez `BranchSql.documentSource("d")`. V MAIN to bola tabuľka `documents`, v náhľade už účinné riadky MAIN/WORK.

**Po úprave.** Po odobratí prefixu náhľadu volá brána `DocDB.getDocIdFromURL(logicalPath, domain)`. `DocDB` číta doménový index MAIN alebo metadáta pracovného pohľadu. `GroupsDB.getInstance()` vráti zdieľaný strom MAIN alebo samostatný strom požiadavky. `MenuULLI` ďalej používa tie isté verejné metódy. `NewsQuery` vloží `DocumentSource.current()` do `FROM` pred perexovým filtrom, počítaním, radením a stránkovaním. `BranchContexts.open` sprístupní `WorkingPageView` iba v overenom režime ADMIN alebo PREVIEW. Pri dočasnom prepnutí na MAIN ho odloží a po návrate obnoví. Pri náhľade súboru a pri vypnutých balíkoch sa pracovný strom nenačíta. [WorkingPageView](../../../src/main/java/sk/iway/iwcm/doc/WorkingPageView.java) · [DocumentSource](../../../src/main/java/sk/iway/iwcm/doc/DocumentSource.java) · [NewsQuery](../../../src/main/java/sk/iway/iwcm/components/news/NewsQuery.java)

**Závislosti.** Z čítania v `DocDB` a `GroupsDB` zmizli odkazy na `BranchReadService`, `BranchView` a `BranchSql`. `MenuULLI` ani `NewsQuery` už neimportujú modul balíkov. Pri zostavovaní pracovného pohľadu dostanú výpočet predkov, navigačný odkaz aj SQL projekcia priamo príslušný strom alebo pohľad. Hotový pohľad sa uloží do požiadavky až po načítaní. Verejné podpisy `DocDB` a `GroupsDB` sa zachovali. Zákaznícke šablóny si môžu ponechať aj volania `BranchReadService` a `BranchSql`. Napríklad `BranchReadService.documents()` ďalej vracia v pracovnom pohľade stránky s telom a v MAIN pôvodný zoznam základných metadát.

`BranchView` používa mapovanie databázových riadkov a tvorbu stromu z modulu stránok. `BranchFilter` naďalej overuje prístup a brána dopĺňa prefix náhľadu do HTML. `DocDB` a `GroupsDB` používajú kontext balíka pri ochrane zápisov a identite domény. Napríklad `DocDB.getInstance()` počas pracovného čítania preskočí naplánovaný zápis a `DocDB.getDomain(request)` vráti overenú doménu aj pri odlišnom hostiteľovi náhľadu. `GroupsDB.getRootGroups()` a kompatibilná továreň `forBranch` potrebujú produkčný register domén. `NewsActionBean` používa `BranchNewsContext` pri výbere povolených zákazníckych tried vo Velocity. Tieto volania zabezpečujú oprávnenia a kompatibilitu rozšírení. [BranchView](../../../src/main/java/sk/iway/iwcm/branch/BranchView.java) · [BranchContexts](../../../src/main/java/sk/iway/iwcm/branch/BranchContexts.java)

**Overenie v Chromiu.** Na lokálnom webe `iwcm.interway.sk:8086` redaktor v balíku #8655 presunul *Servis* zo *Služieb* pod *Podporu*. V editore doň pridal stránku *Autotest aktualita* a vybral existujúcu perex skupinu #1930153. Titulka obsahovala skutočné `menu_ul_li.jsp` a `news-velocity.jsp`. Novinky zahŕňali aj podpriečinky, filtrovali zvolenú skupinu, radili podľa názvu vzostupne a mali jednu položku na stranu.

| Kedy | Menu a detail | Filtrované Novinky |
| --- | --- | --- |
| Pred publikovaním, odhlásený návštevník | *Reklamácie* sa cez menu aj Novinky otvorili pod `/autotest-r9-overenie/sluzby/servis/`. Nová stránka v menu chýbala a jej verejná URL vrátila 404. | Počet 1. Na prvej strane boli *Reklamácie*. |
| Posledný náhľad | Z menu *Podpora → Servis → Autotest aktualita* aj z Noviniek sa po kliknutí otvorila `/autotest-r9-overenie/podpora/servis/autotest-aktualita.html` s prefixom náhľadu. Obe cesty zobrazili rovnaký obsah „Autotest R9 obsah pripravovanej stránky“. | Počet 2. Na prvej strane bola *Autotest aktualita*, na druhej *Reklamácie* s URL pod `/podpora/servis/`. |
| Po publikovaní, odhlásený návštevník | Balík skončil v stave `MERGED`. Popisy, poradie a ciele odkazov menu sa zhodovali s náhľadom po odobratí jeho prefixu. Oba odkazy otvorili rovnaký obsah na očakávanej verejnej URL. | Počet, obe strany aj cieľové URL sa zhodovali s náhľadom. V databáze mali stránky #1943258 a #1943256 v poli `perex_group` hodnotu `,1930153,`. |
| Po vypnutí balíkov | Prepínač v administrácii zmizol a brána náhľadu vrátila 404. Odhlásený návštevník znova otvoril stránku cez verejné menu aj Novinky. | Počet 2, rovnaké položky na oboch stranách a rovnaké odkazy. |

**Testy.** Na Jave 17 a MariaDB 12.2.2 s profilom `poolman-local-p01.xml` prešlo pred úpravou všetkých 10 prípadov `BranchNewsRenderTest`. Nový prípad overuje perex filter s veľkosťou strany 1 aj pri vnorenom prepnutí na MAIN. Po návrate do náhľadu sa nová stránka dostala pred pôvodnú prvú položku a celkový počet sa zmenil z 1 na 3. Na finálnej verzii prešlo 141 Java testov bez zlyhania, z toho všetkých 11 prípadov `BranchNewsRenderTest`. Ďalších 24 prípadov v `BranchMergeTest` bolo podmienených profilom Oracle, plánovačom P07 alebo prípravou samostatných ukážkových dát. PostgreSQL, SQL Server, Oracle a ďalšie prehliadače sa v R9 neoverovali. V Chromiu prešiel rozšírený scenár P03 s otvorením pracovnej novinky, stránkovaním a prepnutím medzi dvoma náhľadmi aj celý vyššie uvedený scenár R9 v P06. [BranchNewsRenderTest](../../../src/test/java/sk/iway/iwcm/branch/BranchNewsRenderTest.java) · [branch-p03.js](../../../src/test/webapp/tests/webpages/branch-p03.js) · [branch-p06.js](../../../src/test/webapp/tests/webpages/branch-p06.js)

**Zopakovanie R9.** Pred štartom izolovaného webu nastav v jednej relácii MariaDB čerstvý segment `@slug`, `@domain` a `@domainId` testovacej domény. Spusti za sebou prípravu sekcie a Noviniek. Posledný výstup JSON ulož do `section.json`. Do rovnakého adresára priprav `login.properties` s položkami `login` a `password` testovacieho redaktora s oprávnením publikovať a zmeniť nastavenie balíkov. V `src/test/webapp` spusti `codeceptjs run tests/webpages/branch-p06.js --grep R9` s týmto adresárom v `WEBJET_R9_FIXTURES` a s `CODECEPT_URL=http://iwcm.interway.sk:8086`. Pre každý beh priprav nový balík. [Príprava sekcie](../../../src/test/webapp/fixtures/branch-section.sql) · [Perex skupina a filtrovaný výpis](../../../src/test/webapp/fixtures/branch-section-news.sql)
