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
| R6 | Nové súbory a náhrady cez existujúce nahrávanie | Dokončené a overené. Dialóg editora prešiel 30. 11. 2026. V sekcii Súbory na Enterprise prešiel 8. 12. 2026 aj celý scenár po publikovanie balíka #9320 a kontrolu SHA-256. |
| R7 | Presun a zmazanie sekcie nad aktuálnym obsahom MAIN | Dokončené a overené 30. 11. 2026 |
| R8 | Náhľad súboru a miniatúry bez načítania celého stromu | Dokončené a overené 7. 12. 2026 na MariaDB a v Chromiu |
| R9 | Spoločný spôsob čítania pre URL, stránku, menu a Novinky | Opravené a overené po druhom review 8. 12. 2026. Na MariaDB prešlo 233 testov, 24 sa podmienečne vynechalo. V Chromiu prešli P03 (3/3) a R9 (1/1). |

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

**Po úprave.** Po odobratí prefixu náhľadu volá brána `DocDB.getDocIdFromURL(logicalPath, domain)`. `DocDB` číta doménový index MAIN alebo index odkazov pracovného pohľadu. `GroupsDB.getInstance()` vráti zdieľaný strom MAIN alebo samostatný strom požiadavky. `MenuULLI` ďalej používa tie isté verejné metódy. `NewsQuery` vloží `DocumentSource.current()` do `FROM` pred perexovým filtrom, počítaním, radením a stránkovaním. `BranchContexts.open` sprístupní `WorkingPageView` iba v overenom režime ADMIN alebo PREVIEW. Pri dočasnom prepnutí na MAIN ho odloží a po návrate obnoví. Pri náhľade súboru a pri vypnutých balíkoch sa pracovný strom nenačíta. [WorkingPageView](../../../src/main/java/sk/iway/iwcm/doc/WorkingPageView.java) · [DocumentSource](../../../src/main/java/sk/iway/iwcm/doc/DocumentSource.java) · [NewsQuery](../../../src/main/java/sk/iway/iwcm/components/news/NewsQuery.java)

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

### Opravy po code review R9

- **Cache stránky a šablóny.** Pri pracovnom čítaní si `DocDB.getDocAndAddToCacheIfNot` vyžiada stránku z autorizovaného pohľadu. Hlavička, pätička, obe menu aj objekty A až D načítajú pracovné HTML bez použitia či naplnenia cache MAIN. Generovaná šablóna pre telefón si zapamätá typ zariadenia. Jej menu sa vyberá zo stránok aktuálnej verzie aj vtedy, keď tú istú šablónu ako prvý otvoril návštevník MAIN alebo redaktor v náhľade. Pri porovnaní názvu sa dekóduje aj znak rovnosti v označení `device=phone`. [TemplateDetails](../../../src/main/java/sk/iway/iwcm/doc/TemplateDetails.java) · [TemplatesDB](../../../src/main/java/sk/iway/iwcm/doc/TemplatesDB.java)
- **Dve uložené stránky bez URL.** `DocDB.resolvePageUrl` dostane konkrétny strom priečinkov. Pre uloženú stránku použije pravidlo produkčného URL indexu. V priečinku bez hlavnej stránky tak *Kontakt* a *Cennik* dostanú vlastné adresy `kontakt.html` a `cennik.html`, aj keď sa cesta priečinka v balíku zmení. Pre prvú novú stránku zostáva v platnosti pravidlo editora, ktoré dovoľuje použiť adresu samotného priečinka. `WorkingPageView.links()` sprístupňuje vyhľadanie ID a zostavenie odkazu. Index uchováva iba ID a reťazce, metadáta na internú validáciu zostávajú v balíku. [DocDB](../../../src/main/java/sk/iway/iwcm/doc/DocDB.java) · [PageLinks](../../../src/main/java/sk/iway/iwcm/doc/PageLinks.java)
- **Zákaznícke mapovanie.** Keď `DataAccessHelper.docLoadData` zavolá `GroupsDB.getInstance()` počas načítania dokumentov, dostane už zostavený pracovný strom. Vnorené technické čítanie MAIN dostane produkčný strom a po návrate pokračuje mapovanie s pôvodným pracovným stromom. Až po zostavení stránok a odkazov je dostupný celý pohľad. [BranchView](../../../src/main/java/sk/iway/iwcm/branch/BranchView.java) · [BranchViewTest](../../../src/test/java/sk/iway/iwcm/branch/BranchViewTest.java)

**Regresné testy po opravách.** Na Jave 17 s izolovanou MariaDB 12.2.2 prešlo 228 z 252 prípadov v 16 testovacích triedach, bez zlyhania. Všetkých 15 prípadov `BranchViewTest` a 11 prípadov `BranchNewsRenderTest` prešlo. Test šablón načítal tých istých osem fragmentov v poradiach WORK → MAIN → WORK aj MAIN → WORK → MAIN. Test pre telefón otvoril jednu generovanú šablónu v oboch verziách a skontroloval rozdielny obsah jej menu. Samostatný test po zmene pôvodného objektu stránky overil, že index stále vracia pôvodné ID, URL a externý odkaz. V `BranchMergeTest` sa vynechalo 24 prípadov podmienených Oracle, plánovačom P07 alebo prípravou samostatných ukážkových dát. [BranchViewTest](../../../src/test/java/sk/iway/iwcm/branch/BranchViewTest.java) · [PageUrlStopWordsTest](../../../src/test/java/sk/iway/iwcm/doc/PageUrlStopWordsTest.java) · [BranchNewsRenderTest](../../../src/test/java/sk/iway/iwcm/branch/BranchNewsRenderTest.java)

**Chromium po opravách, R9.** Scenár v P06 prešiel s novým balíkom #8757 a existujúcou perex skupinou #1930202. Pred publikovaním videl odhlásený návštevník iba *Reklamácie* na pôvodnej adrese a URL pripravovanej stránky vrátila 404. V náhľade otvoril redaktor cez menu aj filtrované Novinky rovnaký obsah na `/autotest-r9-opravy/podpora/servis/autotest-aktualita.html` s prefixom náhľadu. Počet noviniek stúpol z 1 na 2, *Autotest aktualita* obsadila prvú stranu a *Reklamácie* sa presunuli na druhú. Po publikovaní sa verejné menu, obe strany výpisu aj obsah detailu zhodovali s posledným náhľadom po odobratí prefixu. Rovnaké kontroly prešli aj po vypnutí balíkov. V databáze mal balík stav `MERGED` a obe stránky si zachovali perex skupinu #1930202. [Scenár R9 v P06](../../../src/test/webapp/tests/webpages/branch-p06.js)

**Chromium po opravách, P03.** Prešli všetky tri scenáre vrátane otvorenia pracovnej novinky, stránkovania, prepnutia medzi náhľadmi a prihlásenia cez `127.0.0.1`. Pri prvom behu prešli dva z troch. Pri prihlásení cez samostatný hostiteľ dostal redaktor ako prvú povolenú doménu `other.example`. Na izolovanej kópii sme nastavili koreň testovacej domény `iwcm.interway.sk` na prvé miesto a zopakovali celý súbor s pôvodnými kontrolami. [Scenáre P03](../../../src/test/webapp/tests/webpages/branch-p03.js)

### Druhé review R9 z 8. 12. 2026

| Oprava | Čo overuje regresný test |
| --- | --- |
| Po publikovaní sa spolu so stránkami obnoví aj `TemplatesDB`. | Návštevník najprv načíta pôvodné menu do cache MAIN. Redaktor v náhľade vidí nové HTML. Po publikovaní toho istého balíka vráti šablóna v MAIN presne toto HTML. [BranchMergeTest](../../../src/test/java/sk/iway/iwcm/branch/BranchMergeTest.java) |
| Vynútená regenerácia URL pri uložení priečinka používa pravidlo pre uložené stránky. | Redaktor zmení adresu priečinka bez hlavnej stránky a zapne regeneráciu. Uloženie prejde a URL končiace na `/archive/kontakt.html` a `/archive/cennik.html` otvoria príslušné stránky. [BranchEditorTest](../../../src/test/java/sk/iway/iwcm/branch/BranchEditorTest.java) |
| Keď lokálny alebo jazykový fragment obsahuje príznak nenačítaného tela, `ShowDoc` načíta HTML vybranej stránky podľa ID. | Obidva varianty výberu nastavia v požiadavke `doc_menu` na pracovné HTML a priradia mu ID vybranej stránky. [BranchViewTest](../../../src/test/java/sk/iway/iwcm/branch/BranchViewTest.java) |
| Mobilný fragment musí mať názov pôvodnej stránky s presnou príponou pre zariadenie. | Ak má vlastnú mobilnú verziu iba `Menu footer`, šablóna zobrazí pôvodné `Menu`. Po pridaní stránky `Menu DEVICE=Phone` vyberie jej obsah aj vtedy, keď v zozname nájde pätičku ako prvú. [TemplatesDBDeviceTest](../../../src/test/java/sk/iway/iwcm/doc/TemplatesDBDeviceTest.java) |

Pred opravou zlyhalo všetkých päť nových prípadov. Publikovaná šablóna zobrazila staré menu, regenerácia vrátila HTTP 409 pre kolíziu na `/autotest-p04/archive/`, obe voľby lokálneho menu vrátili `data not loaded` a pri chýbajúcom mobilnom menu sa zobrazila pätička.

Po oprave na Jave 17 a MariaDB 12.2.2 prešlo 233 z 257 prípadov v 16 testovacích triedach vrátane všetkých piatich nových prípadov a všetkých 11 testov `BranchNewsRenderTest`. Žiadny test nezlyhal. V `BranchMergeTest` sa podmienečne vynechalo 24 prípadov pre Oracle, plánovač P07 alebo samostatnú prípravu testovacích dát.

V Chromiu prešli všetky tri scenáre P03 vrátane stránkovania pracovných Noviniek, prepnutia medzi náhľadmi a prihlásenia cez `127.0.0.1`. V P06 prešiel celý scenár R9 s novým balíkom #9012. Pred publikovaním boli na verejnom webe vo filtrovanom výpise iba *Reklamácie* a nová URL vrátila 404. V náhľade otvorili menu aj Novinky rovnaký obsah stránky *Autotest aktualita* na `/autotest-r9-review2/podpora/servis/autotest-aktualita.html` s prefixom náhľadu. Výpis mal dve položky a *Reklamácie* sa presunuli na druhú stranu. Po publikovaní sa odkazy, obsah aj obe strany výpisu zhodovali s náhľadom po odobratí prefixu. Kontrola prešla aj s vypnutými balíkmi. Balík skončil v stave `MERGED`, obe stránky mali perex skupinu #1930299 a test obnovil `branchesEnabled=true`. [Scenáre P03](../../../src/test/webapp/tests/webpages/branch-p03.js) · [Scenár R9 v P06](../../../src/test/webapp/tests/webpages/branch-p06.js)

## Záverečné review celého PR z 8. 12. 2026

GitHub uvádzal cieľ `main` na `5a649fc7a9947de35fbf406fae306d05a2ab6697`. Tento commit bol aj spoločným predkom. Lokálny HEAD sa zhodoval s hlavou PR `feature/58858-publishing-packages` na `4293b315626c4da7f7c1486085d4465f9ceaf67e`. Diff obsahoval 325 súborov. **Odporúčanie je odložiť merge.** Štyri rozdiely v odkazoch a smerovaní náhľadu sa prejavili aj v Chromiu. Zlyháva tiež test P07. Kladná skúška súborov R6 na Enterprise prešla. [PR #388](https://github.com/webjetcms/webjetcms/pull/388)

### Nálezy a samostatné zadania

| Priorita | Podmienka, dôkaz a dopad | Zadanie |
| --- | --- | --- |
| P2 | Šablóna odkazuje na statický štýl mimo `/templates/`, `/components/` a `/apps/`. Náhľad prepísal odkaz na `/pr388-review.css`, potom ho brána odmietla pre chýbajúce ID stránky. Chromium dostalo verejne 200 s očakávaným CSS, v balíku #9303 dostalo 404. Redaktor posudzuje stránku bez jej štýlu. [Prepis odkazov](../../../src/main/java/sk/iway/iwcm/branch/BranchPreviewUrls.java#L31) · [Výber cieľa](../../../src/main/java/sk/iway/iwcm/branch/BranchFilter.java#L139) | Zosúladiť prepis URL a obsluhu povolených statických zdrojov. Overiť aj odkaz z CSS na obrázok balíka. Zachovať obmedzenie spustiteľných ciest. |
| P2 | Stránka má virtuálnu cestu `/pr388-wildcard/*`. Verejný detail `/pr388-wildcard/detail.html` vrátil 200 so správnym obsahom, náhľad #9303 vrátil 404. Brána aj pracovný index hľadajú presnú zhodu. Redaktor neotvorí detail obsluhovaný spoločnou stránkou. [Pracovný index](../../../src/main/java/sk/iway/iwcm/doc/PageLinks.java#L23) · [Produkčné pravidlo](../../../src/main/java/sk/iway/iwcm/doc/DocDB.java#L417) | Použiť pravidlá verejného smerovania nad pracovným indexom vrátane prednosti presnej zhody. Overiť detail aj odkaz na stránku so zástupnou cestou. [Výsledok opravy](#zástupné-virtuálne-cesty-v-náhľade) |
| P2 | Redakčná stránka má vlastnú URL `/files/pr388-editorial.html`. Verejne vrátila 200 so svojím textom. Náhľad #9303 ju odovzdal čítačke súborov a vrátil 404. MAIN výslovne povoľuje stránky s príponou `.html` aj adresárovou URL pod `/files/` a `/images/`. [Obsluha náhľadu](../../../src/main/java/sk/iway/iwcm/branch/BranchFilter.java#L91) · [Verejné smerovanie](../../../src/main/java/sk/iway/iwcm/doc/DocDB.java#L373) | Rozlíšiť redakčnú stránku a fyzický súbor podľa rovnakých pravidiel ako na verejnom webe. Zachovať počet dotazov z R8 pre obrázky a miniatúry. [Výsledok opravy](#redakčné-stránky-pod-files-a-images) |
| P2 | Existujúca šablóna zavolá `DocDB.getURLFromDocId(id, request)` pre novú stránku balíka. V jednej šablóne a relácii pre #1950091 vrátilo toto API `/showdoc.do?docid=1950091` (404), kým `getDocLink` otvorilo pracovný obsah (200). Prvé API číta zdieľané dáta MAIN. Používajú ho aj existujúce JSP. [Čítanie URL](../../../src/main/java/sk/iway/iwcm/doc/DocDB.java#L2883) · [Volajúci v košíku](../../../src/main/webapp/components/basket/products.jsp#L282) | Pri pracovnom čítaní odvodiť virtuálnu cestu z aktuálneho pohľadu. Zachovať podpis aj význam metódy vrátane správania v MAIN a rozdielu medzi virtuálnou cestou a externým odkazom. |
| P3 | Pri záverečnom review test po spustení plánovača na verejnom uzle zavolal administrátorské `detail()`. Volanie skončilo výnimkou o povinnom administrátorskom uzle pred porovnaním stavu. | Overiť stav naplánovaného balíka priamo v DB a ponechať kontrolu nezmeneného obsahu MAIN. [Výsledok opravy](#plánovač-p07-na-verejnom-uzle) |

### Výsledok opravy prvého P2 – statické CSS v náhľade

Pred opravou na `ab7957b08` načítal anonymný klient štýl `/css/kampan.css` z odkazu vo vyrenderovanej JSP šablóne. Relatívny odkaz `url('../images/banner.png')` v štýle vrátil pôvodný červený banner. V náhľade balíka #9321 rovnaký HTTP test zlyhal už pri načítaní CSS. HTML obsahovalo správny prefix náhľadu, ale brána pre štýl vyžadovala ID redakčnej stránky a vrátila 404. [Regresný test](../../../src/test/java/sk/iway/iwcm/branch/BranchGatewayTest.java#L184)

Brána teraz mimo adresárov šablón a aplikácií overí, či požadované CSS, obrázok alebo písmo existuje ako statický súbor. Takú požiadavku odovzdá bežnej obsluhe pod logickou cestou. Pri načítaní CSS sa preto relatívny odkaz vyhodnotí voči adrese štýlu a obrázok pod `/images/` vyberie čítačka súborov balíka. Ostatné cesty naďalej potrebujú ID stránky alebo vlastné povolené smerovanie. [Výber cieľa](../../../src/main/java/sk/iway/iwcm/branch/BranchFilter.java#L139) · [Vyhľadanie statického súboru](../../../src/main/java/sk/iway/iwcm/PathFilter.java#L2006)

Po oprave dostali oba HTTP klienty z odkazu v HTML stav 200 a typ `text/css`. Z URL v prijatom štýle dostal redaktor presné bajty modrého pracovného PNG, anonymný návštevník presné bajty červeného PNG z MAIN. Chránený štýl pod `/files/`, obrázok aj miniatúra vrátili po obmedzení prístupu 403. Administrácia, `WEB-INF`, `META-INF`, spustiteľné cesty, chýbajúce CSS a neznáma cesta bez ID skončili na bráne so stavom 404. [Kontrola smerovania](../../../src/test/java/sk/iway/iwcm/branch/BranchFilterTest.java#L332)

Na Jave 17 a izolovanej MariaDB 12.2.2 prešlo všetkých 111 testov v triedach `BranchGatewayTest`, `BranchFilterTest`, `BranchPreviewUrlsTest`, `BranchThumbnailTest`, `PathFilterSecurityTest` a `PathFilterLegacyLoginTest`. HTTP regresia bežala s `WEBJET_P03_DB=true` a profilom `/poolman-local-p01.xml`.

### Zástupné virtuálne cesty v náhľade

**Druhý P2 je opravený.** Pred opravou na `2a7d625356` dostal anonymný klient na `/katalog/produkt.html` stav 200 s nadpisom `MAIN catalog`. Prihlásený redaktor dostal pre rovnaký detail v náhľade 404. Brána požadovala presnú URL a aj `DocDB.getVirtualPathDocId` v pracovnom pohľade preskočil hľadanie zástupnej cesty. [HTTP regresný test](../../../src/test/java/sk/iway/iwcm/branch/BranchGatewayTest.java#L142)

Brána teraz volá rovnakú metódu ako verejný `PathFilter`. Spoločné pravidlo v `DocDB.resolveVirtualPath` skúsi presnú zhodu a potom zástupné cesty v indexe MAIN alebo v indexe vybraného balíka. Editor pri kontrole obsadenosti URL používa presné vyhľadávanie. [Brána](../../../src/main/java/sk/iway/iwcm/branch/BranchFilter.java#L139) · [Pravidlo smerovania](../../../src/main/java/sk/iway/iwcm/doc/DocDB.java#L402) · [Pracovný index](../../../src/main/java/sk/iway/iwcm/doc/PageLinks.java#L23)

| Požiadavka po oprave | Anonymný návštevník | Redaktor v náhľade |
| --- | --- | --- |
| Detail pod `/katalog/*` | 200, `MAIN catalog` | 200, `WORK catalog` |
| Presná stránka `/katalog/cennik.html` z MAIN | 200, `MAIN price list` | 200, `MAIN price list` |
| Presná stránka `/katalog/produkt.html` pridaná iba v balíku | 200, `MAIN catalog` | 200, `WORK product` |
| Kliknutie na odkaz na katalóg z menu | `/katalog/` → 200, `MAIN catalog` | `/katalog/` s prefixom balíka → 200, `WORK catalog` |
| Detail pod novou zástupnou cestou `/novy-katalog/*` v balíku | 404 | Pred pridaním 404, po pridaní 200, `New WORK catalog` |

Po vyradení presnej stránky cenníka z balíka vrátil náhľad 200 s nadpisom `WORK catalog`. Po vyradení zástupnej stránky vrátil na tej istej URL 404. Verejný cenník stále vrátil 200 s nadpisom `MAIN price list`. [Scenár vyradenia](../../../src/test/java/sk/iway/iwcm/branch/BranchGatewayTest.java#L158)

Na Jave 17 a izolovanej MariaDB 12.2.2 prešlo **168 zo 168 testov** v deviatich triedach vrátane HTTP regresie statického CSS a obrázka z balíka. Test indexu overil aj výber najbližšej zástupnej cesty, vynechanie chýbajúceho CSS a presné vyhľadanie URL pri oboch nastaveniach `virtualPathLastSlash`. [Test indexu](../../../src/test/java/sk/iway/iwcm/doc/PageUrlStopWordsTest.java#L239)

### Redakčné stránky pod files a images

**Tretí P2 je opravený.** Pred opravou dostal anonymný klient na `/files/ponuka.html` stav 200 s nadpisom `MAIN offer`. Odkaz vo vyrenderovanom HTML náhľadu mal správny prefix balíka, ale po otvorení vrátil 404. Po oprave vrátil ten istý odkaz 200 s nadpisom `WORK offer`. HTTP test posiela obe požiadavky cez produkčný `BranchFilter` a pri smerovaní stránok aj cez `PathFilter`. [HTTP regresia](../../../src/test/java/sk/iway/iwcm/branch/BranchGatewayTest.java#L157)

Pod `/files/` a `/images/` skúša brána pracovný index iba pre cesty s príponou `.html` alebo koncovým lomítkom. Nájdenú stránku vykreslí v kontexte balíka. Pri chýbajúcej stránke overí prístup k súboru a vyberie jeho bajty podľa pravidiel balíka. Adresárová URL bez stránky vráti 404. Verejný `PathFilter` pred opravou blokoval aj `/images/kampan/` ešte pred vyhľadaním stránky. Teraz túto cestu pripustí na smerovanie stránky a naďalej blokuje výpis fyzického adresára. [Výber v bráne](../../../src/main/java/sk/iway/iwcm/branch/BranchFilter.java#L136) · [Pravidlo pre URL](../../../src/main/java/sk/iway/iwcm/doc/DocDB.java#L360) · [Verejné smerovanie](../../../src/main/java/sk/iway/iwcm/PathFilter.java#L959)

| Overená situácia | Anonymný návštevník | Redaktor v náhľade |
| --- | --- | --- |
| Stránka `/images/kampan/` | 200, `MAIN campaign` | 200, `WORK campaign` |
| Nová stránka `/images/new-offer.html` iba v balíku | 404 | 200, `New WORK offer` |
| Fyzický `/files/static.html` bez stránky | 200, `Static HTML` | 200, pôvodný obsah a po náhrade `WORK file` |
| Stránka aj fyzický súbor na `/files/ponuka.html` | 200, `MAIN offer` | 200, `WORK offer`. Po odstránení stránky v balíku 200 s obsahom súboru `Shadowed file` |
| Fyzický adresár `/images/empty/` bez stránky | 404 | 404 |

V MariaDB general logu mal pracovný PDF aj PNG po **2 čítacie dotazy** (balík a súbor podľa cesty). Opakovaná požiadavka na hotovú miniatúru PNG mala **3** (navyše rozmery galérie). Žiadna z týchto požiadaviek nečítala pracovný strom ani schému. Po odobratí prístupu vrátili originál aj hotová miniatúra 403, po obnovení práva miniatúra 200 a po uzavretí balíka obe URL 409. [Opakované načítanie miniatúry](../../../src/test/java/sk/iway/iwcm/branch/BranchGatewayTest.java#L124) · [Test odobratia prístupu](../../../src/test/java/sk/iway/iwcm/branch/BranchGatewayTest.java#L266)

Na Jave 17 a izolovanej MariaDB s profilom `poolman-local-p01.xml` a príznakmi `WEBJET_P03_DB=true`, `WEBJET_P05_DB=true` prešlo **182 zo 182 testov** v 11 triedach vrátane regresií CSS a zástupných URL.

### Virtuálna URL z `DocDB.getURLFromDocId()` v náhľade

**Štvrtý P2 je opravený.** Pred opravou vrátila regresná JSP pre novú stránku `/showdoc.do?docid=1950455`. Test presunutej stránky očakával `/p03-menu/changed/` a dostal pôvodnú cestu `/p03-menu/original/`. `DocDB.getURLFromDocId()` teraz v pracovnom pohľade číta virtuálnu cestu z indexu účinných stránok. Prefix dopĺňa brána pri výstupe HTML. [DocDB](../../../src/main/java/sk/iway/iwcm/doc/DocDB.java) · [Pracovný index](../../../src/main/java/sk/iway/iwcm/doc/PageLinks.java)

HTTP test v Tomcate vykreslil skúšobnú šablónu aj existujúcu JSP košíka. Pri presunutej stránke overil MAIN pred náhľadom aj po ňom v tom istom behu. [HTTP regresia](../../../src/test/java/sk/iway/iwcm/branch/BranchGatewayTest.java) · [JSP košíka](../../../src/main/webapp/components/basket/products.jsp#L282)

| Stránka | MAIN | Logická URL v náhľade | Výsledok v HTML |
| --- | --- | --- | --- |
| Nová stránka `/new.html` iba v balíku | Anonymná požiadavka na `/new.html` vrátila 404. | `/new.html` | Odkaz košíka dostal prefix balíka a po otvorení vrátil HTTP 200 s nadpisom `WORK new default`. |
| Presunutá stránka | `/child.html` | `/renamed.html` | Košík v MAIN odkázal na `/child.html`, v náhľade na `/renamed.html` s prefixom balíka. |

Pri stránke s vlastnou virtuálnou cestou a externým odkazom vrátilo `getURLFromDocId()` v náhľade `/p03-menu/changed/` a `getDocLink()` vrátilo `https://example.org/campaign`. Volanie s `request == null` fungovalo v oboch pohľadoch. Pre zástupnú cestu `/katalog/*` vrátilo API v náhľade `/katalog/` a v MAIN doterajšie `/katalog//`. Neznáme ID v MAIN vrátilo `/showdoc.do?docid=2147483647`. [Test pracovných odkazov](../../../src/test/java/sk/iway/iwcm/branch/BranchViewTest.java)

Na Jave 17 a izolovanej MariaDB 12.2.2 prešlo **206 z 206 testov** vrátane testov DocDB, pracovných odkazov a brány náhľadu. Sada zahŕňala aj regresie CSS šablóny, zástupných URL a redakčných stránok pod `/files/` a `/images/`.

### Plánovač P07 na verejnom uzle

Na HEAD `cbd29ef23` sa na izolovanej MariaDB 12.2.2 (`/poolman-local-p01.xml`, `127.0.0.1:33316/webjet_p01`) s `WEBJET_P07_DB=true` vykonal jeden test, žiadny sa nepreskočil. Obe kontroly na administrátorskom uzle prešli. Na verejnom uzle test zlyhal na riadku 1444 pri volaní `detail()` s výnimkou „Publishing packages require an administrative node“.

Po oprave zostal balík na administrátorskom uzle pred termínom v stave `SCHEDULED` a odtlačky obsahu MAIN sa zhodovali so stavom pred prvým spustením. Po posunutí termínu toho istého balíka do minulosti a spustení plánovača na verejnom uzle vrátil dotaz do tabuľky `branches` podľa ID balíka opäť `SCHEDULED`. Odtlačky MAIN sa zhodovali aj pri tejto kontrole. Až po nej test v bloku `finally` obnoví hodnotu `clusterMyNodeType` uloženú pred testom. [Test plánovača](../../../src/test/java/sk/iway/iwcm/branch/BranchMergeTest.java#L1440)

Na rovnakom profile prešiel opravený test samostatne (1 vykonaný, 0 preskočených). V následnom behu prešlo všetkých 13 prípadov triedy `BranchMergeTest` podmienených príznakom `WEBJET_P07_DB`, vrátane opraveného testu. Gradle zaznamenal 0 zlyhaní a 0 preskočených.

### Verdikt k pôvodným trom zisteniam

| Zistenie | Výsledok overený na tomto HEAD |
| --- | --- |
| R4, `documents.file_name` a vyhľadávanie – **vyriešené** | Po publikovaní zmeny iba nadpisu (#9309) mala stránka #1950089 vlastnú URL `/akcia/cennik.html` a `file_name=/Produkty/Letná ponuka`. Po premenovaní priečinka (#9310) ostala URL rovnaká a cesta sa zmenila na `/Produkty/Jesenná ponuka`. Oba stavy potvrdila história v DB. V oboch prípadoch redaktor otvoril výsledok vyhľadávania obmedzeného na tento priečinok. [Zápis pri publikovaní](../../../src/main/java/sk/iway/iwcm/branch/BranchPublishRows.java#L96) · [Filter vyhľadávania](../../../src/main/java/sk/iway/iwcm/doc/SearchAction.java#L189) · [Scenár](../../../src/test/webapp/tests/webpages/branch-folder-path.js) |
| R2, prílohy multigroup – **vyriešené** | V #9307 redaktor cez kópiu #1950081 upravil cenník a pridal prílohu. Záložka originálu, oba náhľady aj oba verejné výpisy po publikovaní zobrazili očakávané prílohy vrátane *Reklamačného poriadku* pridaného medzitým v MAIN. V DB mali médiá #10, #983 a #984 vlastníka #1950080. Druhý scenár v #9308 zablokoval konfliktnú úpravu toho istého média. Java test overil aj odmietnutie neprístupného originálu (403) a originálu z inej domény (404). [Vlastník](../../../src/main/java/sk/iway/iwcm/branch/BranchMedia.java#L42) · [Zápis](../../../src/main/java/sk/iway/iwcm/branch/BranchMediaEditor.java#L56) · [Oprávnenia](../../../src/test/java/sk/iway/iwcm/branch/BranchMediaEditorTest.java#L125) |
| R8, cena náhľadu a prístup k miniatúre – **vyriešené** | Na zahriatom balíku #8001 ukázal SQL log pre HTML/originál/hotovú miniatúru **9/2/3** čítacích dotazov. R8 zaznamenalo pred úpravou **25/24/25**, po nej **10/2/3**. V aktuálnom intervale pre HTML chýbal kontrolný `SELECT 1`. Originál načítal stav balíka a jeden súbor podľa balíka a cesty. Miniatúra navyše načítala rozmery galérie. Ani jedna z týchto dvoch požiadaviek nečítala strom či schému. Integračný HTTP test po odobratí prístupu dostal dvakrát 403, po obnovení práva na hotovú miniatúru 200 a po uzavretí balíka pre obe URL 409. [Výber súboru](../../../src/main/java/sk/iway/iwcm/branch/BranchFiles.java#L315) · [Prístup pred použitím cache](../../../src/main/java/sk/iway/iwcm/editor/ThumbServlet.java#L237) · [HTTP test](../../../src/test/java/sk/iway/iwcm/branch/BranchGatewayTest.java#L143) |

Meranie R8 počíta SQL dotazy. Pri hotovej miniatúre náhrady sa ešte dvakrát prečíta pracovný súbor pre SHA-256. Prvý výpočet overí integritu, druhý určí názov privátnej kópie. Voliteľnou úpravou je odovzdať už overený odtlačok spolu s vybraným súborom. Časovú úsporu sme nemerali. [Overenie obsahu](../../../src/main/java/sk/iway/iwcm/branch/BranchFiles.java#L322) · [Názov kópie](../../../src/main/java/sk/iway/iwcm/branch/BranchFiles.java#L391)

### R6 v samostatnej sekcii Súbory

**Kladný scenár prešiel na HEAD `4293b31562`.** Na izolovanom WebJETe `aceintegration`, `iwcm.interway.sk:8086`, Java 17 a MariaDB 12.2.2 (`poolman-local-p01.xml`) sa po nastavení licencie v `_conf_` načítala edícia Enterprise. Redaktor `tester-p03` vybral čerstvý balík **#9320** a otvoril **administráciu → Súbory** (`/admin/v9/files/index/`). Chromium potvrdilo oprávnenie `menuFbrowser`, aktívny balík #9320 a `write=1` pre `/files`. Pôvodný údaj účtu `/images,/files` mal nesprávny oddeľovač a pre `/files` vrátil `write=0`. Na izolovanej kópii sme nastavili adresáre po riadkoch s právom `/files/*` a prihlásili sa znova. Prvý pokus na Community (#9303) overil len zamietnutie vstupu. [Pravidlá zápisu adresárov](../../../src/main/java/sk/iway/iwcm/users/UsersDB.java#L2392)

Redaktor v paneli Súbory nahral nový `/files/letak.pdf` a potvrdil prepísanie existujúceho `/files/cennik.pdf`. Potom pri cenníku použil *Vyradiť z balíka*, nahral náhradu znova a publikoval. Obe URL boli bez kolízie s individuálnym plánom. V tabuľke znamená každý názov PDF odpoveď HTTP 200 s presnou zhodou SHA-256 so zodpovedajúcim vstupným súborom. Anonymné požiadavky išli zo samostatnej relácie bez prihlásenia.

| Fáza | Cenník v náhľade | Leták v náhľade | Verejný cenník | Verejný leták |
| --- | --- | --- | --- | --- |
| Pred uploadom | – | – | Pôvodný | 404 |
| Po novom súbore a náhrade | Náhrada | Nový | Pôvodný | 404 |
| Po vyradení náhrady | Pôvodný | Nový | – | – |
| Po opätovnom nahratí | Náhrada | – | – | – |
| Po publikovaní | – | – | Náhrada | Nový |

| Bajty PDF | SHA-256 |
| --- | --- |
| Pôvodný cenník | `c4f8fd32f7f7d91d59332123b9c1476f9c92560d4f066e9c1c3bed5f91baefa6` |
| Náhrada cenníka | `5b72397bb8f673af8031a1d210a33a81a1f2ba56d923ac09deeadc25efd0f642` |
| Nový leták | `9fa526efe7542aa6d78b8d3ef292408eb55445916201033358956b129551b510` |

Databáza potvrdila `MERGED`, dva súbory `DONE` s príslušnými odtlačkami a nula pracovných zmien stránok. Kontroly bajtov v každej fáze a publikovanie prebehli v samostatnom behu Chromia. Po oprave práv prešiel na druhom balíku **#9319** aj nezmenený repozitárový scenár `tests/webpages/branch-p05.js --grep 'R6 standalone Files'` s `WEBJET_R6_FIXTURE` (1/1). Tento scenár končí po vyradení náhrady. Samostatné zadanie pre automatizáciu je pridať doň aj kontrolu bajtov, opätovný upload a publikovanie z tejto skúšky. [Scenár R6 standalone Files](../../../src/test/webapp/tests/webpages/branch-p05.js#L643)

### Architektúra a rozsah testov

Brána overí doménu a balík. `BranchContexts` pripojí pracovný pohľad iba k administračnej požiadavke a náhľadu stránky. `DocDB` a `GroupsDB` zachovali verejné podpisy a poskytujú stránku a strom šablóne i menu. Novinky používajú ten istý SQL zdroj pre výber a počet už pred perexovým filtrom, radením a stránkovaním. Túto väzbu, mapovanie vlastníka médií, kontroly prístupu pred cache a prepnutie zdroja pre editor treba zachovať. V balíku #9318 otvorili menu aj Novinky rovnaký pracovný detail. Počet sa zmenil z 1 na 2 a *Reklamácie* prešli na druhú stranu. Po publikovaní aj po vypnutí balíkov prešli obe strany a detail. Databáza potvrdila `MERGED`, perexovú skupinu #1930413 na oboch stránkach a následné obnovenie `branchesEnabled=true`. Prvý beh zdieľal priečinky s testom multigroup, preto sme použili samostatnú sekciu a čerstvý balík. [Kontext](../../../src/main/java/sk/iway/iwcm/branch/BranchContexts.java#L55) · [Novinky](../../../src/main/java/sk/iway/iwcm/components/news/NewsQuery.java#L78) · [Scenár R9](../../../src/test/webapp/tests/webpages/branch-p06.js#L596)

Pri zápise odovzdá `EditorFacade` službu editora do `BranchEditor`, ktorý ju zavolá späť kvôli právam a normalizácii obsahu. Publikovanie potom znovu overí aktuálne práva a stav MAIN, zapíše skupiny pred stránkami, obnoví perexové väzby, históriu, čítacie cache a index. **Samostatné zadanie na refaktor:** vyčleniť spoločné pravidlo priameho schválenia nad predkami a aktívnymi schvaľovateľmi, ktoré teraz počítajú editor a publikovanie každý vo svojom kóde. Oba toky si môžu načítať príslušný strom a použiť rovnaké rozhodnutie. Pri ďalšej zmene pravidiel tak bude stačiť upraviť a testovať jednu implementáciu. [EditorFacade](../../../src/main/java/sk/iway/iwcm/editor/facade/EditorFacade.java#L78) · [BranchEditor](../../../src/main/java/sk/iway/iwcm/branch/BranchEditor.java#L118) · [Publikovanie](../../../src/main/java/sk/iway/iwcm/branch/BranchPublishService.java#L75) · [Pravidlá balíka](../../../src/main/java/sk/iway/iwcm/branch/BranchMergeService.java#L1015) · [Pravidlá editora](../../../src/main/java/sk/iway/iwcm/editor/approve/ApproveService.java#L203)

Na tomto HEAD prešlo **273 z 285** vybraných Java testov v 17 triedach. Jeden zlyhal (P07 vyššie). Z 11 vynechaných bolo päť určených pre Oracle a šesť na prípravu samostatných dát. Prešli aj všetky testy `BranchNewsRenderTest` (11), `BranchViewTest` (17) a `BranchThumbnailTest` (21). Produkčné zostavenie administrácie prešlo s dvoma upozorneniami na veľkosť. Aktuálne prehliadačové dôkazy sú z Chromia. Predchádzajúce výsledky P03, kladného uploadu z dialógu editora a profilov PostgreSQL, SQL Server a Oracle pochádzajú zo skorších behov uvedených v tomto pláne.

## Overenie piatich opráv na ec93fa3153 z 8. 12. 2026

**Odložiť merge.** GitHub aj lokálny checkout majú HEAD PR `ec93fa3153209c284d2b6d67c46d8824bb5c0722`. Cieľová vetva `main` aj lokálny `origin/main` mali pri záverečnej kontrole SHA `3f15f482f20e0868c13e7110da1b170570cc26e9`. Spoločný predok `5a649fc7a9947de35fbf406fae306d05a2ab6697` je zároveň hodnotou `baseRefOid` na PR. Diff od predka zahŕňa 325 súborov. Porovnanie s `4293b31562` potvrdilo všetkých päť opráv v commitoch PR. [PR #388](https://github.com/webjetcms/webjetcms/pull/388)

| Pôvodný nález | Verdikt | Dôkaz na HEAD |
| --- | --- | --- |
| Statické CSS | **vyriešené** | Chromium načítalo z vyrenderovanej šablóny `/css/kampan.css` (200) aj obrázok z relatívnej cesty `../images/r8/replace.png`. SHA-256 začínal v náhľade `fb592932` (WORK) a anonymne `ca96adb5` (MAIN). Testy prešli aj pre chránené a spustiteľné cesty. [Brána](../../../src/main/java/sk/iway/iwcm/branch/BranchFilter.java#L181) · [Test obmedzení](../../../src/test/java/sk/iway/iwcm/branch/BranchFilterTest.java#L341) |
| Zástupné URL | **vyriešené** | Detail produktu zobrazil príslušný katalóg MAIN alebo WORK. Presný cenník mal prednosť v oboch verziách, presný produkt iba v balíku #9477 prekryl zástupnú stránku. Vygenerovaný odkaz na katalóg sa otvoril a neznáma cesta vrátila 404. [Poradie zhôd](../../../src/main/java/sk/iway/iwcm/doc/DocDB.java#L413) |
| Redakčné stránky pod `/files/` a `/images/` | **vyriešené** | Pri kolízii vyhrala redakčná `/files/ponuka.html`. Fungovala aj `/images/kampan/`, nová stránka iba vo WORK a samostatný fyzický HTML súbor. Zahriate PDF, PNG a hotová miniatúra potrebovali 2, 2 a 3 čítacie SQL dotazy, bez stromu a schémy. Pre originál aj hotovú miniatúru vrátil HTTP test po odobratí prístupu 403 a po uzavretí balíka 409. [Výber stránky](../../../src/main/java/sk/iway/iwcm/branch/BranchFilter.java#L137) · [Kontrola miniatúry](../../../src/test/java/sk/iway/iwcm/branch/BranchGatewayTest.java#L324) |
| `DocDB.getURLFromDocId(id, request)` | **vyriešené** | JSP vrátila logické `/images/head-new.html` a `/head-moved.html`. Obe kliknutia otvorili pracovný obsah. V MAIN odkaz na presunutú stránku zostal `/head-original.html`. Prešli aj externý `getDocLink()`, nulový request a pôvodný výsledok pre neznáme ID v MAIN. [Výber cesty](../../../src/main/java/sk/iway/iwcm/doc/DocDB.java#L2882) · [Test API](../../../src/test/java/sk/iway/iwcm/branch/BranchViewTest.java#L99) |
| Plánovač P07 | **vyriešené** | Na izolovanej MariaDB s `WEBJET_P07_DB=true` uvádza samostatný JUnit XML jeden vykonaný test, nula zlyhaní a nula preskočených. Na admin uzle pred termínom aj na verejnom uzle po termíne ostal balík `SCHEDULED` a odtlačky MAIN rovnaké. Produkčný detail si zachoval obmedzenie na admin uzol. [Obe kontroly](../../../src/test/java/sk/iway/iwcm/branch/BranchMergeTest.java#L1445) · [Produkčná podmienka](../../../src/main/java/sk/iway/iwcm/branch/BranchReadiness.java#L43) |

Na Jave 17 a MariaDB 12.2.2 prešlo **317 z 328** testov v 21 triedach, vrátane všetkých 13 prípadov P07. Zlyhalo 0. Preskočilo sa päť prípadov pre Oracle a šesť metód na prípravu dát. V Chromiu prešli oba scenáre R2, R4, R6 aj R9. Zo samostatných 27 kontrol smerovania prešlo 25 a dve zlyhali pri scenároch uvedených nižšie. PostgreSQL, SQL Server a Oracle sme na tomto HEAD znova nespúšťali.

- **R2 a R4.** Aj súbežne pridaný *Reklamačný poriadok* ostal po publikovaní #9473 pri origináli #1951739. Balík #9474 zastavil konfliktnú zmenu tej istej prílohy. Pri stránke #1951755 potvrdili história aj vyhľadávanie v priečinku po zmene nadpisu (#9475) `/Produkty/Letná ponuka` a po premenovaní priečinka (#9476) `/Produkty/Jesenná ponuka`. Vlastná URL ostala `/akcia/cennik.html`.
- **R6.** Nový beh na Enterprise cez **Administrácia → Súbory**, s `menuFbrowser` a `write=1` pre `/files`. Nový leták, náhrada cenníka, vyradenie, opätovný upload aj publikovanie prešli. Anonymný klient do publikovania dostával pôvodný cenník a 404 pre leták. Balík #9472 skončil `MERGED`, obe položky `DONE`. Verejné SHA-256 po publikovaní sa zhodovali so vstupmi, `5b72397b…efd0f642` pre cenník a `9fa526ef…551b510` pre leták.
- **R9.** Balík #9478 presunul priečinok a publikoval novú stránku. Menu a filtrované Novinky otvorili ten istý detail. Počet sa zmenil z 1 na 2, *Reklamácie* prešli na druhú stranu. Verejný detail aj stránkovanie fungovali po vypnutí balíkov. Scenár obnovil `branchesEnabled=true`.

### Samostatné zadania pred zlúčením

1. **Vyriešiť konflikty s aktuálnym main.** GitHub hlási `CONFLICTING` a `git merge-tree` našiel 11 konfliktných súborov. V `PathFilter` sa obe vetvy dotýkajú obsluhy a cache statických súborov. Ďalšie konflikty zasahujú upload, miniatúry, strom a editor. Po zosúladení zopakovať spoločnú regresiu vrátane R6 a R8. [Miesto konfliktu](../../../src/main/java/sk/iway/iwcm/PathFilter.java#L926)
2. **P2 – Zachovať balík v odkazoch z HTML s medzerou v ceste.** Otvoriť v náhľade fyzický `/files/pr388%20letna.html` a kliknúť na odkaz na novú pracovnú stránku. Zdroj vráti 200, ale zostaví sa neplatné základné URI z dekódovanej cesty. Odkaz vedie na verejnú 404 a obrázok má bajty MAIN. Rovnaké HTML pod názvom `pr388-letna.html` otvorí WORK a načíta pracovný obrázok. Opraviť zostavenie základného URI z cesty a pokryť obe varianty regresiou. [Zostavenie URI](../../../src/main/java/sk/iway/iwcm/branch/BranchPreviewUrls.java#L33)
3. **P2 – Sprístupniť bežný skript šablóny pod /jscripts/ v náhľade.** Otvoriť stránku, ktorá načítava `/jscripts/kampan.js`. V MAIN sa skript vykonal s HTTP 200. Náhľad prepísal jeho adresu na prefix balíka, ale odpoveď bola 404 a skript sa nevykonal. Zosúladiť prepis s výdajom fyzického skriptu pri zachovaní obmedzení pre chránené a serverom vykonávané cesty. [Prepis odkazu](../../../src/main/java/sk/iway/iwcm/branch/BranchPreviewUrls.java#L69) · [Výber statického súboru](../../../src/main/java/sk/iway/iwcm/branch/BranchFilter.java#L181)
