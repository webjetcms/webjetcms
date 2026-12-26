# Vyhledávání

Nabídněte návštěvníkům možnost rychlého a přesného vyhledávání přímo na vaší stránce. Vložte vyhledávací formulář a zobrazení výsledků vyhledávání, které umožňuje nastavení adresáře, počtu záznamů na stránku a způsobu uspořádání. Využijte sílu vyhledávání v databázi nebo pomocí Lucene/Elastic Search pro vyhledávání i se skloňováním. Podporovány jsou také vyhledávání v textu souborů typu `doc(x), xls(x), ppt(x), pdf, xml a txt`.

## Nastavení aplikace

V nastaveních lze nastavit:

- Typ vyhledávání - pro konkrétní vloženou aplikaci lze použít databázové, Lucene, sémantické nebo hybridní vyhledávání. Hodnota **Podle konfigurace** použije globální konfigurační proměnnou `searchType`.
- Přidat odpověď RAG - zapne zobrazení AI odpovědi nad výsledky vyhledávání, pokud je globálně povolena proměnná `ragAnswerAllowed` a používá se sémantické nebo hybridní vyhledávání.
- Adresář - ID složek web stránek pro vyhledávání, hledá se iv podsložkách
- Počet odkazů na stránku - počet záznamů na jednu stranu vyhledávání
- Kontrolovat duplicitu - pokud se web stránka nachází ve více složkách, zapne se kontrola duplicit. Zvyšuje zátěž na server.
- Uspořádat podle - Priority, Názvu, Data změny
- Vložit - formulář, výsledky, spolu - nastavuje typ vložené části, chcete-li mít oddělené vyhledávací pole například. v hlavičce vložte samostatně formulář a samostatně výsledky vyhledávání. Při nastavení hodnoty Formulář je třeba zadat ID stránky s výsledky vyhledávání.

![](editor.png)

### Nastavení hledání v souborech

Chcete-li vyhledávat i v souborech, je třeba [nastavit indexování souborů](../../files/fbrowser/folder-settings/README.md#indexování) v části Průzkumník a na dané složce se soubory a spustit prvotní indexování.

### Nastavení typu vyhledávání

Systém podporuje následující typy vyhledávání:

- **Databázové vyhledávání** – standardní typ vyhledávání pomocí databázového serveru.
  - Používá se ve výchozím nastavení, pokud není nastaven jiný typ. Lze jej explicitně nastavit konfigurační proměnnou `searchType` na hodnotu `db`.
- **Lucene** – vyhledávání pomocí knihovny [Lucene](https://lucene.apache.org/), která tvoří základ i systému Elastic Search.
  - Nastavte konfigurační proměnnou `luceneAsDefaultSearch` na hodnotu `true`, nebo proměnnou `searchType` na hodnotu `lucene`.
  - Před prvním vyhledáváním [vytvořte index webových stránek](#vytvoření-indexu-webových-stránek) na každém uzlu, který používá Lucene.
- **Sémantické vyhledávání** – vyhledávání podle významu textu.
  - Nastavte proměnnou `searchType` na hodnotu `semantic`, nebo zvolte typ přímo v aplikaci. Povolte sémantické vyhledávání nastavením proměnné `ragSemanticSearchEnabled` na `true`.
  - Více se dočtete v části [Sémantické vyhledávání](../semantic-search/README.md).
- **Hybridní vyhledávání** – kombinuje sémantické vyhledávání s fulltextem nad indexovanými částmi textu.
  - Nastavte proměnnou `searchType` na hodnotu `hybrid`, nebo zvolte typ přímo v aplikaci. Musí být povoleno `ragSemanticSearchEnabled=true` i `ragHybridSearchEnabled=true`.
  - Více se dočtete v části [Sémantické vyhledávání](../semantic-search/README.md).

!>**Upozornění:** Konfigurační proměnná `luceneAsDefaultSearch` má vyšší prioritu než proměnná `searchType`. Pokud je tedy `luceneAsDefaultSearch=true`, bude se používat Lucene bez ohledu na nastavenou hodnotu proměnné `searchType`.

RAG odpověď není samostatný typ vyhledávání. Je to doplněk k sémantickému nebo hybridnímu vyhledávání, který z nalezeného kontextu vygeneruje krátkou odpověď a zobrazí ji před seznamem výsledků.

Při databázovém vyhledávání (`db`) se na vybrané straně výsledků ověří skupiny uživatelů návštěvníka. Pokud stránka nemá vlastní skupiny, použijí se skupiny její složky a potom výchozí nastavení `passwordProtectedAutoId`. Nepřístupné stránky se vynechají. Zobrazených položek proto může být méně, než odpovídá celkovému počtu shod.

### Porovnání typů vyhledávání

| | Databázové (`db`) | Lucene | Sémantické (`semantic`) | Hybridní (`hybrid`) |
| --- | --- | --- | --- | --- |
| Technologie | SQL LIKE / FULLTEXT | `Apache Lucene` | Embeddingy nastaveného AI poskytovatele + vektorové vyhledávání | vektorové vyhledávání + fulltext nad chunky |
| Shoda | Klíčová slova | Klíčová slova + skloňování | Sémantický význam | Sémantický význam i přesná slova |
| Výsledky bez shody slov | Ne | Částečně | Ano | Ano |
| Vhodné pro krátké dotazy | Omezeno | Ano | Částečně | Ano |
| Požadavky | Primární DB | Lucene index | PostgreSQL s pgvector, MariaDB Vector nebo SQL Server 2025+ + AI poskytovatel s podporou embeddingů | PostgreSQL s pgvector, MariaDB Vector nebo SQL Server 2025+ + AI poskytovatel s podporou embeddingů |
| Cena | Zdarma | Zdarma | Podle zvoleného poskytovatele a modelu | Podle zvoleného poskytovatele a modelu |

### Úložiště indexu Lucene

Adresář indexu určuje konfigurační proměnná `luceneIndexDir`. **Každý uzel clusteru potřebuje vlastní adresář** pro všechny své domény. Jazykové indexy jsou v podadresářích, například `sk/` a `en/`. Při změně nastavení restartujte WebJET CMS.

| Hodnota `luceneIndexDir` | Umístění indexu na uzlu `node1` |
| --- | --- |
| `auto` (výchozí) u globálního `cloudStaticFilesDir=/mnt/cluster/static-files/` | `/mnt/cluster/static-files/WEB-INF/lucene_index/node1/` |
| `auto` bez globálního `cloudStaticFilesDir` | Původní adresář `/WEB-INF/lucene_index/` ve webové aplikaci |
| `/WEB-INF/můj-index/` | Zadaná virtuální cesta ve webové aplikaci |
| `file:/var/lib/webjet/lucene/` | Absolutní cesta na lokálním disku uzlu |
| `file:/mnt/index/{CLUSTER_NAME}/` | `/mnt/index/node1/` na společném úložišti |

Vlastní cesta má přednost před automatickým umístěním. Chcete-li na jednom uzlu nastavit jinou cestu, použijte při startu JVM například `-DwebjetLuceneIndexDir=file:/var/lib/webjet/lucene/`. Bez prefixu `file:` WebJET CMS vyhodnotí cestu jako virtuální. Značku `{CLUSTER_NAME}` můžete použít v obou typech silnic.

#### Jméno uzlu a zámek adresáře

Při automatickém umístění na externím úložišti a při náhradě `{CLUSTER_NAME}` použije WebJET CMS jméno uzlu `clusterMyNodeName` určené při startu. Například v clusteru s [přesným seznamem uzlů](../../../install/config/README.md#přesný-seznam-uzlů) odpovídá parametru `-DwebjetNodeId=1` jméno `node1`. Jménem používejte písmena bez diakritiky, číslice, pomlčku a podtržítko. Tečka je povolena od druhého znaku. Samostatná instalace bez jména uzlu použije `standalone`. Pokud v clusteru jméno chybí, WebJET CMS automatický externí adresář neotevře.

V [režimu `clusterNames=auto`](../../../install/config/README.md#režim-auto) zkontrolujte, zda jsou jména uzlů jedinečná i po zkrácení. Pokud se v Kubernetes názvy podů liší až na konci, nastavte `clusterHostnameTrimFromEnd=true`. WebJET CMS použije posledních 16 znaků názvu hostitele.

Adresář indexu musí být zapisovatelný i na uzlu, který pouze vyhledává. Při prvním použití indexu si WebJET CMS uzamkne soubor `.webjet-lucene.lock` až do zastavení aplikace. Na společném úložišti musí fungovat zamykání souborů mezi uzly. Pokud je adresář již zamčený nebo je externí úložiště nedostupné, WebJET CMS index neotevře a chybu zapíše do logu. Při nastavení `auto` musí zadaný kořenový adresář `cloudStaticFilesDir` již existovat.

#### Výměna podů v Kubernetes

Pokud se při výměně podu změní jméno uzlu, při nastavení `auto` s externím úložištěm nebo při použití `{CLUSTER_NAME}` se změní i adresář indexu. WebJET CMS vytvoří prázdný adresář, ale **chybějící index automaticky nevytvoří**. Zatímco na novém uzlu [nevytvoříte nebo nepřenesete index](#přesun-indexu-při-aktualizaci), vyhledávání přes Lucene na něm nebude fungovat. Chcete-li index používat i po výměně podu, zajistěte stabilní a jedinečné jméno uzlu a trvalé úložiště.

Na trvalém úložišti **zůstávají adresáře zaniklých uzlů**. WebJET CMS je automaticky neodstraňuje, takže při opakovaných nasazeních mohou zaplnit disk. Při pravidelné údržbě porovnejte adresáře v `WEB-INF/lucene_index/` se seznamem uzlů. Po uplynutí lhůty pro návrat k předchozí verzi odstraňte pouze adresáře trvale vyřazených uzlů, které již žádná instance nepoužívá. Samotný věk souborů ani přítomnost souboru `.webjet-lucene.lock` nestačí k určení, zda se index používá.

#### Vytvoření indexu webových stránek

**Na uzlu s administrací** se přihlaste jako administrátor s právem na přístup k webovým stránkám a otevřete `/components/search/lucene_console.jsp` přímo na daném uzlu. Vyberte **Stránky**, zvolte jazyk a klikněte na **Indexovat**. Postup opakujte pro každý používaný jazyk.

**Na veřejných uzlech bez administrace** není konzole dostupná. V clusteru můžete indexování spustit z administračního uzlu. V části [Nastavení → Automatizované úlohy](../../../admin/settings/cronjob/README.md) přidejte úlohu s těmito nastaveními.

- **Název úlohy** – například `Indexovanie Lucene`
- **Úkol** – `sk.iway.iwcm.system.fulltext.jobs.DocumentsIndexing`
- **Parametry úlohy** – kódy jazyků oddělte znakem `|`, například `cz|en` pro češtinu a angličtinu.
- **Běží na uzlu** – zvolte `all-public` pro všechny veřejné uzly nebo název konkrétního uzlu. Chcete-li vytvořit index i na administračních uzlech, zvolte `all`.
- **Povoleno** – při jednorázovém ručním spuštění zrušte zaškrtnutí, aby plánovač indexování neopakoval.

Úlohu uložte, označte ji v seznamu a klepněte na tlačítko s ikonou serveru **Spustit na nastaveném uzlu**. Tlačítko přehrávání spustí úlohu pouze na aktuálním uzlu.

Po dokončení indexování ověřte na každém cílovém uzlu, že v každém zadaném jazyce najdete známou stránku.

#### Přesun indexu při aktualizaci

WebJET CMS **nepřesouvá stávající indexy automaticky**. Pokud se změní umístění, na každém uzlu proveďte jeden z následujících kroků.

- **Vytvoření nového indexu** – pokud používáte vlastní slovníky, nejprve přeneste složky `lemmas/` a `synonyms/`. Po spuštění uzlu [vytvořte index webových stránek](#vytvoření-indexu-webových-stránek) přes konzoli nebo automatizovanou úlohu podle typu uzlu.
- **Přesun původního indexu** – při zastaveném uzlu přeneste obsah jeho původního adresáře do nového. Zachovejte jazykové podadresáře i složky `lemmas/` a `synonyms/`, pokud je používáte.

Před zařazením uzlu do provozu ověřte výsledky vyhledávání v každém používaném jazyce.

## Zobrazení aplikace

![](search.png)
