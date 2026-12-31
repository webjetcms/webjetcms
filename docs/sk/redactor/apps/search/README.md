# Vyhľadávanie

Ponúknite návštevníkom možnosť rýchleho a presného vyhľadávania priamo na vašej stránke. Vložte vyhľadávací formulár a zobrazenie výsledkov vyhľadávania, ktoré umožňuje nastavenie adresára, počtu záznamov na stránku a spôsobu usporiadania. Využite silu vyhľadávania v databáze alebo pomocou Lucene/Elastic Search pre vyhľadávanie aj so skloňovaním. Podporované sú aj vyhľadávania v texte súborov typu `doc(x), xls(x), ppt(x), pdf, xml a txt`.

## Nastavenia aplikácie

V nastaveniach možno nastaviť:

- Typ vyhľadávania - pre konkrétnu vloženú aplikáciu možno použiť databázové, Lucene, sémantické alebo hybridné vyhľadávanie. Hodnota **Podľa konfigurácie** použije globálnu konfiguračnú premennú `searchType`.
- Pridať odpoveď RAG - zapne zobrazenie AI odpovede nad výsledkami vyhľadávania, ak je globálne povolená premenná `ragAnswerAllowed` a používa sa sémantické alebo hybridné vyhľadávanie.
- Adresár - ID priečinkov web stránok pre vyhľadávanie, hľadá sa aj v podpriečinkoch
- Počet odkazov na stránku - počet záznamov na jednu stranu vyhľadávania
- Kontrolovať duplicitu - ak sa web stránka nachádza vo viacerých priečinkoch, zapne sa kontrola duplicít. Zvyšuje záťaž na server.
- Usporiadať podľa - Priority, Názvu, Dátumu zmeny
- Vložiť - formulár, výsledky, spolu - nastavuje typ vloženej časti, ak chcete mať oddelené vyhľadávacie pole napr. v hlavičke vložte samostatne formulár a samostatne výsledky vyhľadávania. Pri nastavení hodnoty Formulár je potrebné zadať ID stránky s výsledkami vyhľadávania.

![](editor.png)

### Nastavenie hľadania v súboroch

Ak chcete vyhľadávať aj v súboroch, je potrebné [nastaviť indexovanie súborov](../../files/fbrowser/folder-settings/README.md#indexovanie) v časti Prieskumník a na danom priečinku so súbormi a spustiť prvotné indexovanie.

### Nastavenie typu vyhľadávania

Systém podporuje nasledujúce typy vyhľadávania:

- **Databázové vyhľadávanie** – štandardný typ vyhľadávania pomocou databázového servera.
  - Používa sa predvolene, ak nie je nastavený iný typ. Možno ho explicitne nastaviť konfiguračnou premennou `searchType` na hodnotu `db`.
- **Lucene** – vyhľadávanie pomocou knižnice [Lucene](https://lucene.apache.org/), ktorá tvorí základ aj systému Elastic Search.
  - Nastavte konfiguračnú premennú `luceneAsDefaultSearch` na hodnotu `true`, alebo premennú `searchType` na hodnotu `lucene`.
  - Pred prvým vyhľadávaním [vytvorte index webových stránok](#vytvorenie-indexu-webových-stránok) na každom uzle, ktorý používa Lucene.
- **Sémantické vyhľadávanie** – vyhľadávanie podľa významu textu.
  - Nastavte premennú `searchType` na hodnotu `semantic`, alebo zvoľte typ priamo v aplikácii. Povoľte sémantické vyhľadávanie nastavením premennej `ragSemanticSearchEnabled` na `true`.
  - Viac sa dočítate v časti [Sémantické vyhľadávanie](../semantic-search/README.md).
- **Hybridné vyhľadávanie** – kombinuje sémantické vyhľadávanie s fulltextom nad indexovanými časťami textu.
  - Nastavte premennú `searchType` na hodnotu `hybrid`, alebo zvoľte typ priamo v aplikácii. Musí byť povolené `ragSemanticSearchEnabled=true` aj `ragHybridSearchEnabled=true`.
  - Viac sa dočítate v časti [Sémantické vyhľadávanie](../semantic-search/README.md).

!>**Upozornenie:** Konfiguračná premenná `luceneAsDefaultSearch` má vyššiu prioritu ako premenná `searchType`. Ak je teda `luceneAsDefaultSearch=true`, bude sa používať Lucene bez ohľadu na nastavenú hodnotu premennej `searchType`.

RAG odpoveď nie je samostatný typ vyhľadávania. Je to doplnok k sémantickému alebo hybridnému vyhľadávaniu, ktorý z nájdeného kontextu vygeneruje krátku odpoveď a zobrazí ju pred zoznamom výsledkov.

Pri databázovom vyhľadávaní (`db`) sa na vybranej strane výsledkov overia skupiny používateľov návštevníka. Ak stránka nemá vlastné skupiny, použijú sa skupiny jej priečinka a potom predvolené nastavenie `passwordProtectedAutoId`. Neprístupné stránky sa vynechajú. Zobrazených položiek preto môže byť menej, než zodpovedá celkovému počtu zhôd.

### Porovnanie typov vyhľadávania

| | Databázové (`db`) | Lucene | Sémantické (`semantic`) | Hybridné (`hybrid`) |
| --- | --- | --- | --- | --- |
| Technológia | SQL LIKE / FULLTEXT | `Apache Lucene` | Embeddingy nastaveného AI poskytovateľa + vektorové vyhľadávanie | vektorové vyhľadávanie + fulltext nad chunkmi |
| Zhoda | Kľúčové slová | Kľúčové slová + skloňovanie | Sémantický význam | Sémantický význam aj presné slová |
| Výsledky bez zhody slov | Nie | Čiastočne | Áno | Áno |
| Vhodné pre krátke dotazy | Obmedzene | Áno | Čiastočne | Áno |
| Požiadavky | Primárna DB | Lucene index | PostgreSQL s pgvector, MariaDB Vector alebo SQL Server 2025+ + AI poskytovateľ s podporou embeddingov | PostgreSQL s pgvector, MariaDB Vector alebo SQL Server 2025+ + AI poskytovateľ s podporou embeddingov |
| Cena | Zadarmo | Zadarmo | Podľa zvoleného poskytovateľa a modelu | Podľa zvoleného poskytovateľa a modelu |

### Úložisko indexu Lucene

Adresár indexu určuje konfiguračná premenná `luceneIndexDir`. **Každý uzol klastra potrebuje vlastný adresár** pre všetky svoje domény. Jazykové indexy sú v podadresároch, napríklad `sk/` a `en/`. Pri zmene nastavenia reštartujte WebJET CMS.

| Hodnota `luceneIndexDir` | Umiestnenie indexu na uzle `node1` |
| --- | --- |
| `auto` (predvolená) pri globálnom `cloudStaticFilesDir=/mnt/cluster/static-files/` | `/mnt/cluster/static-files/WEB-INF/lucene_index/node1/` |
| `auto` bez globálneho `cloudStaticFilesDir` | Pôvodný adresár `/WEB-INF/lucene_index/` vo webovej aplikácii |
| `/WEB-INF/moj-index/` | Zadaná virtuálna cesta vo webovej aplikácii |
| `file:/var/lib/webjet/lucene/` | Absolútna cesta na lokálnom disku uzla |
| `file:/mnt/index/{CLUSTER_NAME}/` | `/mnt/index/node1/` na spoločnom úložisku |

Vlastná cesta má prednosť pred automatickým umiestnením. Ak chcete na jednom uzle nastaviť inú cestu, pri štarte JVM použite napríklad `-DwebjetLuceneIndexDir=file:/var/lib/webjet/lucene/`. Bez prefixu `file:` WebJET CMS vyhodnotí cestu ako virtuálnu. Značku `{CLUSTER_NAME}` môžete použiť v oboch typoch ciest.

#### Meno uzla a zámok adresára

Pri automatickom umiestnení na externom úložisku a pri náhrade `{CLUSTER_NAME}` použije WebJET CMS meno uzla `clusterMyNodeName` určené pri štarte. Napríklad v klastri s [presným zoznamom uzlov](../../../install/config/README.md#presný-zoznam-uzlov) zodpovedá parametru `-DwebjetNodeId=1` meno `node1`. V mene používajte písmená bez diakritiky, číslice, pomlčku a podčiarkovník. Bodka je povolená od druhého znaku. Samostatná inštalácia bez mena uzla použije `standalone`. Ak v klastri meno chýba, WebJET CMS automatický externý adresár neotvorí.

V [režime `clusterNames=auto`](../../../install/config/README.md#režim-auto) skontrolujte, či sú mená uzlov jedinečné aj po skrátení. Ak sa v Kubernetes názvy podov líšia až na konci, nastavte `clusterHostnameTrimFromEnd=true`. WebJET CMS použije posledných 16 znakov názvu hostiteľa.

Adresár indexu musí byť zapisovateľný aj na uzle, ktorý iba vyhľadáva. Pri prvom použití indexu si WebJET CMS uzamkne súbor `.webjet-lucene.lock` až do zastavenia aplikácie. Na spoločnom úložisku musí fungovať zamykanie súborov medzi uzlami. Ak je adresár už zamknutý alebo je externé úložisko nedostupné, WebJET CMS index neotvorí a chybu zapíše do logu. Pri nastavení `auto` musí zadaný koreňový adresár `cloudStaticFilesDir` už existovať.

#### Výmena podov v Kubernetes

Ak sa pri výmene podu zmení meno uzla, pri nastavení `auto` s externým úložiskom alebo pri použití `{CLUSTER_NAME}` sa zmení aj adresár indexu. WebJET CMS vytvorí prázdny adresár, ale **chýbajúci index automaticky nevytvorí**. Kým na novom uzle [nevytvoríte alebo neprenesiete index](#presun-indexu-pri-aktualizácii), vyhľadávanie cez Lucene na ňom nebude fungovať. Ak chcete index používať aj po výmene podu, zabezpečte stabilné a jedinečné meno uzla a trvalé úložisko.

Na trvalom úložisku **zostávajú adresáre zaniknutých uzlov**. WebJET CMS ich automaticky neodstraňuje, takže pri opakovaných nasadeniach môžu zaplniť disk. Pri pravidelnej údržbe porovnajte adresáre v `WEB-INF/lucene_index/` so zoznamom uzlov. Po uplynutí lehoty na návrat k predchádzajúcej verzii odstráňte iba adresáre trvalo vyradených uzlov, ktoré už žiadna inštancia nepoužíva. Samotný vek súborov ani prítomnosť súboru `.webjet-lucene.lock` nestačia na určenie, či sa index používa.

#### Vytvorenie indexu webových stránok

**Na uzle s administráciou** sa prihláste ako administrátor s právom na prístup k webovým stránkam a otvorte `/components/search/lucene_console.jsp` priamo na danom uzle. Vyberte **Stránky**, zvoľte jazyk a kliknite na **Indexovať**. Postup zopakujte pre každý používaný jazyk.

**Na verejných uzloch bez administrácie** nie je konzola dostupná. V klastri môžete indexovanie spustiť z administračného uzla. V časti [Nastavenia → Automatizované úlohy](../../../admin/settings/cronjob/README.md) pridajte úlohu s týmito nastaveniami.

- **Názov úlohy** – napríklad `Indexovanie Lucene`
- **Úloha** – `sk.iway.iwcm.system.fulltext.jobs.DocumentsIndexing`
- **Parametre úlohy** – kódy jazykov oddeľte znakom `|`, napríklad `sk|en` pre slovenčinu a angličtinu.
- **Beží na uzle** – zvoľte `all-public` pre všetky verejné uzly alebo názov konkrétneho uzla. Ak chcete vytvoriť index aj na administračných uzloch, zvoľte `all`.
- **Povolené** – pri jednorazovom ručnom spustení zrušte začiarknutie, aby plánovač indexovanie neopakoval.

Úlohu uložte, označte ju v zozname a kliknite na tlačidlo s ikonou servera **Spustiť na nastavenom uzle**. Tlačidlo prehrávania spustí úlohu iba na aktuálnom uzle.

Po dokončení indexovania overte na každom cieľovom uzle, že v každom zadanom jazyku nájdete známu stránku.

#### Presun indexu pri aktualizácii

WebJET CMS **nepresúva existujúce indexy automaticky**. Ak sa zmení umiestnenie, na každom uzle vykonajte jeden z nasledujúcich krokov.

- **Vytvorenie nového indexu** – ak používate vlastné slovníky, najprv preneste priečinky `lemmas/` a `synonyms/`. Po spustení uzla [vytvorte index webových stránok](#vytvorenie-indexu-webových-stránok) cez konzolu alebo automatizovanú úlohu podľa typu uzla.
- **Presun pôvodného indexu** – pri zastavenom uzle preneste obsah jeho pôvodného adresára do nového. Zachovajte jazykové podadresáre aj priečinky `lemmas/` a `synonyms/`, ak ich používate.

Pred zaradením uzla do prevádzky overte výsledky vyhľadávania v každom používanom jazyku.

## Zobrazenie aplikácie

![](search.png)
