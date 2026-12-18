# Sémantické vyhľadávanie (RAG)

Pre vyhľadávanie v samostatných súboroch dokumentácie pozrite [Vyhľadávanie v Markdown dokumentácii](../markdown-search.md).

Sémantické vyhľadávanie umožňuje návštevníkom nájsť relevantné stránky podľa **významu otázky**, nielen podľa zhody kľúčových slov. WebJET ukladá embeddingy do PostgreSQL s rozšírením [pgvector](https://github.com/pgvector/pgvector), [MariaDB Vector](https://mariadb.com/docs/server/reference/sql-structure/vectors/vector-overview) alebo Microsoft SQL Servera od verzie 2025. Vektory generujú poskytovatelia podporovaní knižnicou `webjet-ai`.

Nad rovnakým indexom je možné použiť aj:

- **hybridné vyhľadávanie** - kombináciu vektorového vyhľadávania a fulltextu nad textom chunkov,
- **reranking** - dodatočné zoradenie nájdených chunkov podľa ich relevantnosti pre otázku,
- **RAG odpoveď** - AI odpoveď vygenerovanú iba z nájdeného kontextu.

## Ako to funguje

Systém pracuje v dvoch hlavných fázach: indexovanie a online vyhľadávanie.

### 1. Indexovanie

Keď je webová stránka uložená, obnovená z koša alebo zmazaná, listener [DocSaveEventListener](../../../../../../src/main/java/sk/iway/iwcm/rag/listener/DocSaveEventListener.java) zaradí požiadavku do fronty. Úloha na pozadí [RagIndexCronTask](../../../../../../src/main/java/sk/iway/iwcm/rag/service/RagIndexCronTask.java) následne spracúva frontu cez [SemanticIndexService](../../../../../../src/main/java/sk/iway/iwcm/rag/service/SemanticIndexService.java).

Proces indexovania:

1. **Extrakcia obsahu** - z `DocDetails` sa získa čistý text bez HTML značiek cez [DocDetailsContentExtractor](../../../../../../src/main/java/sk/iway/iwcm/rag/indexing/DocDetailsContentExtractor.java). Ak je nastavené `fulltextExecuteApps=true` a stránka nemá externý odkaz, WebJET pred extrakciou vykreslí aj vložené aplikácie. Rovnako ako pri indexovaní cez Lucene použije samostatnú anonymnú reláciu a doménu stránky. Šablónu `fulltext_preview.jsp` vykoná interne cez `RequestDispatcher.include()` bez HTTP spojenia cez `baseHrefLoopback`.
2. **Rozdelenie na časti** - text sa rozdelí pomocou [SlidingWindowChunker](../../../../../../src/main/java/sk/iway/iwcm/rag/indexing/SlidingWindowChunker.java). Používajú sa konfiguračné premenné `ragEmbeddingChunkSize` a `ragEmbeddingChunkOverlap`.
3. **Opätovné použitie embeddingov** - pre každý chunk sa vypočíta hash. Ak sa text chunku nezmenil a existuje embedding s rovnakým poskytovateľom, modelom a správnou dimenziou, použije sa existujúci vektor.
4. **Generovanie embeddingov** - nové alebo zmenené chunky spracuje [EmbeddingService](../../../../../../src/main/java/sk/iway/iwcm/rag/embedding/EmbeddingService.java) podľa poskytovateľa a modelu nastaveného v indexovacom asistentovi `RAG-EMB-INDEX`.
5. **Uloženie do databázy** - metadáta chunkov sa ukladajú cez JPA repozitár [EmbeddingChunkRepository](../../../../../../src/main/java/sk/iway/iwcm/rag/vectorjpa/EmbeddingChunkRepository.java). Zvolená implementácia [VectorStore](../../../../../../src/main/java/sk/iway/iwcm/rag/vectorstore/VectorStore.java) uloží vektory pomocou natívneho SQL pre konkrétnu databázu.

Veľkosť chunku je približná cieľová hodnota. Maximálna veľkosť je cieľová hodnota zvýšená o 50 %, teda pri predvolenom nastavení najviac `1500` znakov. Začiatok aj koniec chunku sa podľa možnosti prispôsobujú najbližšej rozpoznanej hranici vety alebo odseku, a to aj pri prekrytí. Vety vrátane zalomenia riadkov zostávajú celé, pokiaľ sa zmestia do maxima. Dlhšie vety alebo odseky sa rozdelia medzi slovami; slovo dlhšie než maximum sa rozdelí aj uprostred. Prekrytie sa môže zmenšiť, aby každý ďalší chunk pridal nový obsah a dodržal maximálnu veľkosť. Hodnota `ragEmbeddingChunkSize` menšia alebo rovná nule vypne rozdeľovanie textu. Nové hranice sa na existujúci obsah použijú po opätovnom indexovaní.

Pri Markdown dokumentácii sa pred text chunku doplní názov dokumentu a spoločná hierarchia nadpisov, napríklad `Používateľská príručka > Registrácia > Schválenie`. Pri spojení podsekcií prefix obsahuje ich spoločného rodiča; pôvodné nadpisy zostávajú v texte. Názov sa preberá z prvého nadpisu prvej úrovne alebo z relatívnej cesty k súboru. Podporované sú nadpisy ATX (`#`) aj Setext (podčiarknuté), okrem nadpisov v ukážkach kódu. Prefix sa nezapočítava do veľkosti chunku, ale je súčasťou embeddingu aj uloženého textu pre náhľad, fulltext a RAG odpovede.

Opätovné použitie Markdown vektorov vychádza z hash hodnoty celého vstupu vrátane názvu a nadpisov. Zmena nadradeného nadpisu preto obnoví príslušné embeddingy aj vtedy, keď sa samotný text časti nezmenil. Po aktualizácii spustite Markdown indexovanie znova: vektory bez kontextu sa vygenerujú nanovo. Ak už vektor kontext obsahuje, ale uložený text chunku ešte nemá prefix, aktualizuje sa iba uložený text a vektor sa použije znova. Ďalšie indexovanie nezmenených súborov sa preskočí. Index netreba ručne mazať.

Markdown dokumentáciu rozdeľuje [MarkdownChunker](../../../../../../src/main/java/sk/iway/iwcm/rag/indexing/MarkdownChunker.java) podľa sekcií a blokov:

- Sekcie vrátane podsekcií, odseky, položky zoznamov, tabuľky a bloky kódu zostávajú celé, ak sa zmestia do maxima. Nadpisy sa podľa možnosti ponechajú s obsahom.
- Susedné krátke sekcie sa môžu spojiť. Nadpisy prvej úrovne (`#`) zostávajú hranicami.
- Prekrytie používa celé bloky v rámci sekcie, preto môže presiahnuť nastavenú hodnotu. Medzi nezlúčenými sekciami sa nepoužíva. Každý chunk musí dodržať maximum a pridať nový obsah.
- Bloky väčšie než maximum sa rozdelia podľa viet a slov, bez opakovania hlavičiek tabuliek alebo dopĺňania značiek kódu.

### 2. Vyhľadávanie

Keď návštevník zadá vyhľadávací dotaz:

1. [SearchAction](../../../../../../src/main/java/sk/iway/iwcm/doc/SearchAction.java) určí typ vyhľadávania z parametra aplikácie `searchType`. Pri hodnote `auto` alebo prázdnej hodnote použije globálnu konfiguračnú premennú `searchType`.
2. Pri hodnote `semantic` alebo `hybrid` sa použije [SemanticSearchAction](../../../../../../src/main/java/sk/iway/iwcm/doc/SemanticSearchAction.java).
3. [SemanticSearchService](../../../../../../src/main/java/sk/iway/iwcm/rag/search/SemanticSearchService.java) vygeneruje embedding dotazu podľa asistenta `RAG-EMB-SEARCH` s typom vstupu `QUERY` a vyhľadá najbližšie chunky s rovnakým poskytovateľom a modelom v zvolenej vektorovej databáze. Pri indexovaní sa používa typ `DOCUMENT`; poskytovateľ tak môže pre oba typy aplikovať rozdielne prefixy požadované modelom.
4. Výsledky sa obmedzia podľa domény, jazyka, typu entity a podľa priečinkov zvolených v aplikácii **Vyhľadávanie**.
5. Ak je povolený hybridný režim, spustí sa aj fulltext nad `rag_embedding_chunks.chunk_text` a výsledky sa spoja cez `RRF` (Reciprocal Rank Fusion).
6. Vylúčia sa nedostupné, neprehľadávateľné a interné stránky aj zdroje bez oprávnenia používateľa.
7. Lokálny reranker podľa textovej zhody upraví poradie výsledkov aj výber kontextu pre RAG odpoveď.
8. Dokumenty sa zobrazia rovnakým spôsobom ako pri štandardnom vyhľadávaní. Ak je povolená RAG odpoveď, z vybraných chunkov sa pripraví kontext pre AI odpoveď.

### Rozdelenie zodpovedností medzi WebJET CMS a `webjet-ai`

Jadro embedding logiky bolo vyčlenené z WebJET CMS do samostatnej, od frameworku nezávislej knižnice [webjet-ai](https://github.com/webjetcms/webjet-ai). Knižnica obsahuje poskytovateľsky nezávislé typy `EmbeddingRequest`, `EmbeddingOptions`, `EmbeddingResponse` a `EmbeddingVector`, volanie `AiClient.embed` a implementácie komunikácie s jednotlivými poskytovateľmi. Pôvodné CMS rozhranie `EmbeddingProvider` a implementácia `OpenAiEmbeddingProvider` boli odstránené.

V CMS zostal tenký adaptér [EmbeddingService](../../../../../../src/main/java/sk/iway/iwcm/rag/embedding/EmbeddingService.java), ktorý prevedie nastavenie systémového AI asistenta a domény na požiadavku knižnice, odovzdá konfiguráciu poskytovateľa a skontroluje počet a dimenziu vrátených vektorov. Extrakcia obsahu, chunking, opätovné použitie vektorov podľa hash hodnoty, evidencia tokenov, spracovanie fronty a ukladanie vektorov zostávajú v správe WebJET CMS.

Pri pridaní nového serverového poskytovateľa sa preto embedding komunikácia neimplementuje v RAG module CMS. Poskytovateľ musí podporovať metódu `AiProvider.embed` v knižnici `webjet-ai` a byť zaregistrovaný v CMS podľa postupu v časti [Pridanie poskytovateľa](../../ai/assistants/README.md).

## Požiadavky

- **Vektorová databáza** - PostgreSQL s pgvector, MariaDB Vector alebo SQL Server 2025+.
- **Konfigurácia zvoleného poskytovateľa** - pre externú službu sa používa rovnaký API kľúč ako pre AI asistentov, napr. `ai_openAiAuthKey` pre OpenAI. Lokálny embeddingový model namiesto kľúča vyžaduje cestu k modelovému balíku.
- **Pripojenie k databáze** - explicitne nastavený datasource `rag_jpa` má prednosť; ak nie je nastavený, použije sa primárny datasource `iwcm`. Ak primárna databáza nie je podporovaným vektorovým úložiskom, nastavte samostatnú podporovanú databázu cez `rag_jpa`.

### Podporované databázy a verzie

| Databáza | Minimálna požiadavka | Odporúčané nasadenie | Výhody a obmedzenia |
| --- | --- | --- | --- |
| **PostgreSQL + pgvector** | **PostgreSQL 16+** a kompatibilné rozšírenie **pgvector s HNSW** (od **0.5.0**). | **PostgreSQL 18** a aktuálna opravná verzia **pgvector 0.8.x** (pri príprave dokumentácie **0.8.6**). Vývojové Docker Compose profily používajú obraz `pgvector/pgvector:pg18-trixie`. | WebJET podporuje `cosine`, `l2` aj `inner_product`. Rozšírenie musí byť nainštalované na serveri a aktivované v databáze určenej pre RAG. |
| **MariaDB Vector** | **MariaDB 11.8 LTS alebo novšia**. | V rade 11.8 používajte **11.8.9 alebo novšiu opravnú verziu**; vývojový Dockerfile používa `mariadb:11.8.9`. Alternatívou je aktuálna opravná verzia **12.3 LTS**. | Natívny typ `VECTOR` a vektorový index bez inštalácie rozšírenia. WebJET podporuje `cosine` a `l2`; `inner_product` nie je podporovaný. |
| **Microsoft SQL Server** | **SQL Server 2025 (17.x)+** | Na lokálny vývoj použite obraz 2025 Developer s Full-Text Search. | Presné vyhľadávanie podľa metrík `cosine`, `l2` a `inner_product`. Podporuje 1 až 1 998 dimenzií. |

Minimum PostgreSQL 16 vychádza zo [základných požiadaviek WebJET CMS](../../../../install/setup/README.md#základné-požiadavky-na-server). Verzia **pgvector 0.5.0** je funkčné minimum pre `HNSW` index, ktorý WebJET vytvára; rozšírenie musí zároveň podporovať zvolenú verziu PostgreSQL. Pre **PostgreSQL 18** je potrebné **pgvector 0.8.1 alebo novšie**, odporúčame však aktuálne opravy. Rad pgvector 0.8 priniesol aj zlepšenia výkonu `HNSW` a plánovania dotazov s filtrami. Podrobnosti sú v [prehľade zmien pgvector](https://github.com/pgvector/pgvector/blob/master/CHANGELOG.md).

Pri MariaDB sa uvedené verzie vzťahujú na **Community Server** používaný vo vývojovom Docker kontajneri. Natívne vektory pribudli už v 11.7, ale minimum WebJETu je **11.8**, prvý LTS rad s touto funkciou. Všetky vektorové funkcie používané WebJETom sú dostupné v 11.8; prechod na 12.x nie je podmienkou sémantického vyhľadávania. Pozrite [prehľad MariaDB Vector](https://mariadb.com/docs/server/reference/sql-structure/vectors/vector-overview).

Pri výbere verzie MariaDB zohľadnite:

- **11.8 LTS** - základ pre širšiu kompatibilitu klientov. Používajte aktuálne opravy: verzia [11.8.3](https://mariadb.com/docs/release-notes/community-server/11.8/11.8.3) opravila poškodenie vektorového indexu pri rollback príkazu v transakcii a [11.8.9](https://mariadb.com/docs/release-notes/community-server/11.8/11.8.9) opravila zhoršenie úspešnosti nájdenia najbližších výsledkov pri načítaní cosine indexu z disku.
- **12.1 a novšie** - obsahujú [optimalizáciu výpočtu vzdialeností pomocou extrapolácie](https://jira.mariadb.org/browse/MDEV-36205). Databáza automaticky využije časť vektora na vyradenie slabých kandidátov, ak sú na to embeddingy vhodné, napríklad pri Matryoshka modeloch.
- **12.3 LTS** - odporúčaná voľba z radu 12.x pre nové alebo výkonovo náročnejšie nasadenia. Obsahuje uvedenú optimalizáciu bez potreby meniť SQL, schému alebo konfiguráciu indexu. MariaDB v [benchmark oproti 11.8](https://mariadb.com/resources/blog/mariadb-12-3-faster-vector-search-with-matryoshka-optimization/) uvádza až o 30 % viac dotazov za sekundu pri rovnakom recall, teda rovnakej úspešnosti nájdenia najbližších výsledkov. Výsledok závisí od dát a embeddingového modelu; nejde o zmerané zrýchlenie celého vyhľadávania vo WebJETe.

Podľa [politiky údržby MariaDB](https://mariadb.org/about/#maintenance-policy) má Community rad 11.8 údržbu do **4. júna 2028** a rad 12.3 do **12. júna 2029**. Pri existujúcej podporovanej PostgreSQL, MariaDB alebo SQL Server 2025+ môžete ponechať rovnaký databázový server aj pre RAG; pri ostatných databázach použite samostatné vektorové úložisko.

### Príprava rozšírenia pgvector

Na PostgreSQL serveri musí správca najskôr nainštalovať balík **pgvector kompatibilný s hlavnou verziou servera**. Samotná inštalácia PostgreSQL nestačí. Pri inicializácii WebJET vykoná `CREATE EXTENSION IF NOT EXISTS vector`; ak aplikačný používateľ nemá oprávnenie vytvoriť rozšírenie, správca ho musí vopred aktivovať v databáze používanej cez `rag_jpa` alebo `iwcm`:

```sql
CREATE EXTENSION IF NOT EXISTS vector;
```

Verziu servera a aktivovaného rozšírenia overíte v tej istej databáze:

```sql
SELECT version();
SELECT extversion FROM pg_extension WHERE extname = 'vector';
```

Prázdny výsledok druhého dotazu znamená, že rozšírenie nie je v tejto databáze aktivované. Aktualizácia balíka na serveri sama neaktualizuje aktivované rozšírenie; správca vykoná aj `ALTER EXTENSION vector UPDATE`. Používateľ WebJETu musí mať oprávnenia na vytváranie a úpravu RAG tabuliek a indexov. Postup inštalácie a aktualizácie je v [dokumentácii pgvector](https://github.com/pgvector/pgvector#installation).

### PostgreSQL ako primárna databáza

Vývojový profil PostgreSQL definuje samostatný datasource `rag_jpa`, ktorý smeruje do rovnakej databázy ako primárny datasource `iwcm`.

Datasource `rag_jpa` musí byť nastavený ako v prípade [poolman-docker-pgsql.xml](../../../../../../src/main/resources/poolman-docker-pgsql.xml). Ak používate viac schém, parameter JDBC `currentSchema` musí obsahovať schému s RAG tabuľkami aj schému s funkciami WebJET CMS, napríklad `currentSchema=public,webjet_cms`.

### MariaDB ako primárna databáza

MariaDB 11.8 alebo novšia používa vstavaný typ `VECTOR` bez rozšírenia. Rovnako ako profil PostgreSQL, aj [poolman-docker-mariadb.xml](../../../../../../src/main/resources/poolman-docker-mariadb.xml) definuje samostatný datasource `rag_jpa`, ktorý smeruje do rovnakej databázy ako `iwcm`. Toto druhé spojenie ponechajte v oboch profiloch, aby bolo možné nezávisle zmeniť jeho ovládač, URL a prihlasovacie údaje na inú vektorovú databázu MariaDB alebo PostgreSQL.

MariaDB podporuje metriky vzdialenosti `cosine` a `l2`. Metriku `inner_product` podporujú PostgreSQL aj SQL Server; jej nastavenie na MariaDB vypne vektorové úložisko bez zmeny existujúceho indexu alebo dát.

### SQL Server ako primárna databáza

V Docker profile MSSQL ([poolman-docker-mssql.xml](../../../../../../src/main/resources/poolman-docker-mssql.xml)) smerujú `iwcm` aj `rag_jpa` do SQL Servera. WebJET ukladá vektory typu float32 do stĺpca `rag_embedding_chunks.embedding`. Nastavte `ragEmbeddingDimensions` podľa výstupu modelu (1 až 1 998, predvolene 1 536). Pri prechode zo samostatného kontajnera PostgreSQL spustite úplnú indexáciu, aby sa embeddingy vytvorili v SQL Serveri.

WebJET vyhľadáva presnou metódou `VECTOR_DISTANCE` v chunkoch zodpovedajúcich zvoleným filtrom. Zmena metriky sa prejaví pri ďalšom vyhľadávaní. Pre zoradenie podľa kľúčových slov v hybridnom režime nainštalujte SQL Server Full-Text Search. Samotné vektorové vyhľadávanie funguje aj bez tohto komponentu.

Ak WebJET nemôže vytvoriť fulltextový katalóg alebo index, zapíše upozornenie do logu. Indexovanie aj vyhľadávanie podľa vektorov pokračuje. Správca databázy môže fulltextový index nad stĺpcom `rag_embedding_chunks.chunk_text` vytvoriť dodatočne. Dovtedy hybridné vyhľadávanie hľadá podreťazec, ak je zapnuté nastavenie `ragHybridFtsUseIlikeFallback`.

### Samostatná vektorová databáza

Ak primárna databáza nie je podporovaná, nastavte samostatnú podporovanú PostgreSQL, MariaDB alebo SQL Server 2025+ databázu ako datasource `rag_jpa`. Explicitný datasource možno použiť aj na oddelenie vektorového úložiska od podporovanej primárnej databázy.

Pre lokálny vývoj je pripravený súbor [.devcontainer/db/docker-compose-rag-pgsql.yml](../../../../../../.devcontainer/db/docker-compose-rag-pgsql.yml):

```bash
docker compose -f .devcontainer/db/docker-compose-rag-pgsql.yml up -d
```

Príklady datasource konfigurácie:

- [poolman-docker-oracle.xml](../../../../../../src/main/resources/poolman-docker-oracle.xml)

## Konfigurácia

Aktivácia a nastavenie sa robí v [Konfigurácii](../../../../admin/setup/configuration/README.md).

### Základné nastavenia

| Premenná | Predvolená hodnota | Popis |
| --- | --- | --- |
| `ragSemanticSearchEnabled` | `false` | Zapne sémantické vyhľadávanie nad úložiskom PostgreSQL/pgvector, MariaDB Vector alebo SQL Server 2025+. |
| `searchType` | `db` | Globálny typ vyhľadávania: `db`, `lucene`, `semantic`, `hybrid`. |
| `luceneAsDefaultSearch` | `false` | Ak je `true`, Lucene má vyššiu prioritu než `searchType`. |

!> Pre aktiváciu sémantického vyhľadávania nastavte `ragSemanticSearchEnabled=true` a použite `searchType=semantic` alebo `searchType=hybrid`. Typ vyhľadávania možno prepísať aj lokálne v aplikácii **Vyhľadávanie**.

### Embedding a indexovanie

| Premenná | Predvolená hodnota | Popis |
| --- | --- | --- |
| `ragEmbeddingProvider` | `openai` | Poskytovateľ použitý iba pri automatickom vytvorení chýbajúceho embedding asistenta. Vstavané externé hodnoty sú `openai`, `gemini`, `openrouter`; lokálny model vyberte priamo v systémových asistentoch. Použiť možno aj identifikátor správne zaregistrovaného vlastného poskytovateľa. |
| `ragEmbeddingModel` | `text-embedding-3-small` | Model použitý iba pri automatickom vytvorení chýbajúceho embedding asistenta. |
| `ragEmbeddingDimensions` | `1536` | Globálny počet dimenzií vektora pre celú inštaláciu. Musí zodpovedať použitému modelu a databázovej tabuľke. |
| `ai_localEmbeddingModelBundlePath` | prázdna hodnota | Cesta ku globálnemu schválenému ZIP balíku lokálneho modelu `intfloat/multilingual-e5-base`: absolútna cesta na serveri alebo cesta začínajúca `/WEB-INF/` voči koreňu nasadenej aplikácie. Po zmene je potrebný reštart. |
| `ragEmbeddingChunkSize` | `1000` | Približná cieľová veľkosť chunku v znakoch. Maximum je o 50 % vyššie; pri predvolenej hodnote je to `1500` znakov. Hodnota menšia alebo rovná nule vypne rozdeľovanie. |
| `ragEmbeddingChunkOverlap` | `200` | Približné prekrytie v znakoch, podľa možnosti prispôsobené celým vetám alebo odsekom. Môže sa zmenšiť, aby každý ďalší chunk pridal nový obsah a dodržal maximálnu veľkosť. |

Systém podľa potreby automaticky vytvorí dvoch systémových AI asistentov:

- `RAG-EMB-INDEX` v skupine `90-embedding-indexing` - generovanie embeddingov pri indexovaní,
- `RAG-EMB-SEARCH` v skupine `91-embedding-search` - generovanie embeddingu vyhľadávacieho dotazu.

Ak asistent už existuje, jeho `provider` a `model` majú prednosť pred konfiguračnými premennými `ragEmbeddingProvider` a `ragEmbeddingModel`. Asistentov je možné upraviť v administrácii v sekcii **Nastavenia → AI asistenti**. Poskytovateľ a model indexovacieho asistenta sa po otvorení stránky **Sémantický index** zobrazia v informačnom oznámení.

Indexy sú oddelené kombináciou poskytovateľa a modelu. Opätovné indexovanie nahradí iba dáta aktuálnej kombinácie, takže napríklad OpenAI a Gemini index tej istej stránky môžu existovať súčasne. Náhľad indexovania počíta iba indexy aktuálneho asistenta; náhľad odstránenia a odstránenie stránky pracujú so všetkými kombináciami.

Fronta `rag_index_queue` neukladá poskytovateľa ani model. Poskytovateľ a model sa načítajú z asistenta `RAG-EMB-INDEX` až pri spracovaní položky. Ak potrebujete dokončiť indexovanie pôvodnou kombináciou, nechajte pred zmenou asistenta frontu úplne spracovať.

!>**Upozornenie:** Indexovací a vyhľadávací asistent musia používať rovnaký identifikátor poskytovateľa a modelu. Vyhľadávanie načíta iba indexy, ktorých obe hodnoty sa presne zhodujú s asistentom `RAG-EMB-SEARCH`.

!>**Upozornenie:** Staršie názvy `ragChunkSize` a `ragChunkOverlap` sa už nepoužívajú.

!>**Upozornenie:** Pri zmene `ragEmbeddingDimensions` sa vymažú všetky dáta z `rag_embedding_chunks` pre všetkých poskytovateľov a modely, upraví sa vektorový typ pre zvolenú databázu a znovu sa vytvorí `HNSW` index. Následne spustite úplné indexovanie obsahu. Samotná zmena modelu ostatné kombinácie nevymaže, ale novú kombináciu musíte zaindexovať. Zmena datasource alebo typu vektorovej databázy existujúce vektory nemigruje; po zmene spustite úplné indexovanie.

!> Nastavte `ragEmbeddingDimensions` v **Konfigurácii** pre celú inštaláciu. Pre jednotlivé domény nesmiete nastaviť inú hodnotu. Riadky domén sa rozlišujú podľa `domain_id`, ale vektorový stĺpec má pre všetky rovnaký rozmer. Ak nastavenie nezodpovedá rozmeru existujúceho stĺpca, SQL Server odmietne inicializáciu a zachová dáta. MariaDB môže pri oprave stĺpca vymazať vektory všetkých domén. Po zmene globálnej hodnoty spustite úplné indexovanie v každej doméne.

### Lokálny embeddingový model

Vstavaný lokálny poskytovateľ používa model `intfloat/multilingual-e5-base` s `768` dimenziami. Postup nastavenia:

1. Z koreňového priečinka projektu spustite skript [`prepare-local-embedding-model.sh`](../../../../../../src/main/webapp/WEB-INF/webjet-ai/local/prepare-local-embedding-model.sh). Vytvorí schválený ZIP balík a uloží ho ako `src/main/webapp/WEB-INF/local-ai-models/multilingual-e5-base-fp32.zip`. Do `ai_localEmbeddingModelBundlePath` nastavte cestu `/WEB-INF/local-ai-models/multilingual-e5-base-fp32.zip`.
2. Nastavte globálnu premennú `ragEmbeddingDimensions` na `768`. Táto zmena odstráni existujúce vektory.
3. Nastavte konfiguračnú premennú `ragSemanticSearchEnabled` na `true`.
4. Reštartujte aplikačný server.
5. Pridajte automatizovanú úlohu `sk.iway.iwcm.rag.service.RagIndexCronTask` spúšťanú podľa potreby (napr. raz za hodinu, každých 5 minút a podobne).
6. Pridajte priečinok web stránok v sekcii Nastavenia / Sémantický index / Webové stránky.
7. Spustite indexovanie obsahu v sekcii Automatizované úlohy manuálnym spustením úlohy `RagIndexCronTask`.
8. V Nastavenia / AI nástroje / Asistenti vyhľadajte `RAG-EMB-INDEX` a `RAG-EMB-SEARCH` a vyberte poskytovateľa **Lokálny embeddingový model** a model `intfloat/multilingual-e5-base`. Takýto asistenti vzniknú automaticky pri prvom použití, preto najskôr odporúčame spustiť indexovanie alebo vyhľadávanie. Po nastavení modelu znova spustite úlohu na pozadí aby sa už teraz použil správny model.

Modelový balík definuje odlišné prefixy pre dopyt a dokument. [EmbeddingService](../../../../../../src/main/java/sk/iway/iwcm/rag/embedding/EmbeddingService.java) preto pri indexovaní odovzdá typ `DOCUMENT` a pri vyhľadávaní typ `QUERY`; lokálny poskytovateľ automaticky doplní správny prefix. Cesta k balíku aj dimenzia sú globálne a nesmú sa meniť podľa domény.

### Vektorové vyhľadávanie

| Premenná | Predvolená hodnota | Popis |
| --- | --- | --- |
| `ragSearchEfSearch` | `40` | Veľkosť zoznamu kandidátov pri vyhľadávaní cez index HNSW. Vyššia hodnota môže nájsť viac relevantných výsledkov, ale predĺžiť vyhľadávanie. MariaDB použije hodnotu od `1` do `10000`. Pri hodnote mimo rozsahu použije nastavenie databázy. Pri vyhľadávaní v PostgreSQL sa hodnota z konfigurácie WebJETu nepoužije. SQL Server používa presné vyhľadávanie bez HNSW. |
| `ragSearchDistanceMetric` | `cosine` | PostgreSQL a SQL Server podporujú `cosine`, `l2` a `inner_product`. MariaDB podporuje `cosine` a `l2`. V SQL Serveri sa zmena prejaví pri ďalšom vyhľadávaní. |
| `ragSemanticSearchMinSimilarity` | `0.2` | Minimálna hodnota similarity pre výsledky. Používa sa spolu s adaptívnym prahom podľa najlepšieho výsledku. |
| `ragSemanticSearchMinResults` | `3` | Minimálny počet výsledkov, ktoré sa vrátia aj pri prísnejšom prahu similarity. |

#### Nastavenie HNSW v PostgreSQL

Rozšírenie pgvector používa parameter `hnsw.ef_search` s predvolenou hodnotou `40` a rozsahom od `1` do `1000`. Ak chcete nastaviť napríklad `100`, ako vlastník databázy spustite nasledujúci príkaz. Názov `webjet_rag` nahraďte názvom databázy, v ktorej WebJET ukladá vektorový index.

```sql
ALTER DATABASE webjet_rag SET hnsw.ef_search = 100;
```

Hodnota platí pre nové spojenia. Ak ju má WebJET používať ihneď, obnovte spojenia v jeho databázovom poole. V novom spojení do tej istej databázy pod používateľom WebJETu overte, že nasledujúci príkaz vráti `100`.

```sql
SHOW hnsw.ef_search;
```

### Hybridné vyhľadávanie

Hybridné vyhľadávanie kombinuje vektorové výsledky a fulltextové výsledky nad `rag_embedding_chunks.chunk_text`. Používa sa vtedy, keď je povolené `ragHybridSearchEnabled` a režim hybridného vyhľadávania nie je `off`.

| Premenná | Predvolená hodnota | Popis |
| --- | --- | --- |
| `ragHybridSearchEnabled` | `true` | Globálne povolí hybridné vyhľadávanie. |
| `ragHybridSearchMode` | `short_query_only` | Režim: `off`, `always`, `short_query_only`, `fallback_on_low_vector`. |
| `ragHybridShortQueryMaxChars` | `12` | Maximálna dĺžka dotazu v znakoch pre režim `short_query_only`. |
| `ragHybridShortQueryMaxTerms` | `2` | Maximálny počet slov dotazu pre režim `short_query_only`. |
| `ragHybridFallbackTopSimilarity` | `0.35` | Prah najlepšej vektorovej similarity pre režim `fallback_on_low_vector`. |
| `ragHybridVectorWeight` | `0.7` | Váha vektorového poradia pri RRF merge. |
| `ragHybridFtsWeight` | `0.3` | Váha fulltextového poradia pri RRF merge. |
| `ragHybridRrfK` | `60` | Parameter `k` pre Reciprocal Rank Fusion. |
| `ragHybridChunkFetchMultiplier` | `3` | Násobič počtu chunkov načítaných oproti požadovanému počtu výsledkov. |
| `ragHybridFtsUseIlikeFallback` | `true` | Ak fulltext nič nenájde, vyhľadá zadaný podreťazec bez rozlišovania veľkosti písmen. |

V lokálnom nastavení aplikácie má hodnota `searchType=semantic` význam čistého vektorového vyhľadávania bez hybridnej vetvy. Hodnota `searchType=hybrid` použije hybrid, ak je globálne povolený.

```mermaid
flowchart TD
	Q[Dotaz používateľa] --> V[Vektorové vyhľadávanie]
	Q --> F[Fulltext nad chunk_text]

	V --> VR[Vektorový rebríček]
	F --> FR[Fulltext rebríček]

	VR --> RRF[RRF merge podľa poradia]
	FR --> RRF

	RRF --> S[Zoradenie chunkov podľa výsledného skóre]
	S --> A[Kontrola prístupu k zdrojom]
	A --> R[Lokálny reranking podľa textu]
	R --> D[Agregácia na dokumenty]
	D --> O[Finálny zoznam výsledkov]
```

### Reranking výsledkov

[RerankerService](../../../../../../src/main/java/sk/iway/iwcm/rag/search/RerankerService.java) upraví poradie výsledkov aj výber kontextu pre RAG podľa zhody otázky s názvom, Markdown hierarchiou a textom. Zohľadňuje zhodu slov, ich blízkosť a vyššiu váhu menej bežných slov. Nevyžaduje ďalšie AI volanie ani opätovné indexovanie.

Predvolene kombinuje **85 % pôvodného skóre a 15 % textovej zhody**:

| Premenná | Predvolená hodnota | Popis |
| --- | --- | --- |
| `ragRerankLexicalWeight` | `0.15` | Váha textovej zhody v rozsahu `0`–`1`. Hodnota `0` použije iba pôvodné skóre, `1` iba textovú zhodu. Zmena sa prejaví bez reštartu. |

Nadpisový bonus používa iba názov zdroja a uložený prefix Markdown hierarchie. Nadpisy v tele chunku sa hodnotia ako bežný text, aby sa za nadpisy nepovažovali komentáre v rozdelených ukážkach kódu.

Prahy similarity a minimálny počet výsledkov zostávajú zachované; filtrovanie používa pôvodné skóre. Pri príprave RAG kontextu sa navyše vynechajú plne opakované pasáže rovnakého zdroja.

## RAG odpoveď vo vyhľadávaní

RAG odpoveď je voliteľný doplnok sémantického alebo hybridného vyhľadávania. Po nájdení relevantných chunkov sa pripraví obmedzený kontext a odošle sa AI asistentovi. Odpoveď sa zobrazí nad zoznamom výsledkov v JSP šablóne [search.jsp](../../../../../../src/main/webapp/components/search/search.jsp).

### Konfigurácia RAG odpovede

| Premenná | Predvolená hodnota | Popis |
| --- | --- | --- |
| `ragAnswerAllowed` | `false` | Globálne povolí generovanie RAG odpovede vo vyhľadávaní. |
| `ragAnswerModel` | `gpt-5.4-mini` | Predvolený model pre automaticky vytvoreného RAG asistenta. |
| `ragAnswerMinSimilarity` | `0.3` | Mäkký prah similarity pre chunky vstupujúce do kontextu odpovede. |
| `ragAnswerTopK` | `12` | Počet najrelevantnejších chunkov použitých pred post-processingom. |
| `ragAnswerMaxChunkGap` | `1` | Maximálna medzera medzi indexmi chunkov, ktoré sa ešte môžu zlúčiť. Hodnota `1` znamená susedné chunky. |
| `ragAnswerMaxBlocks` | `4` | Maximálny počet zlúčených kontextových blokov odoslaných modelu. |
| `ragAnswerMaxCharacters` | `6000` | Maximálny celkový počet znakov kontextu. |
| `ragAnswerMaxMergedBlockCharacters` | `2200` | Maximálny počet znakov jedného zlúčeného kontextového bloku. |

V aplikácii **Vyhľadávanie** možno tieto hodnoty prepísať lokálne. Prázdne čísla znamenajú použitie globálnej konfigurácie.

### Post-processing kontextu

[RagChunkPostProcessor](../../../../../../src/main/java/sk/iway/iwcm/rag/search/RagChunkPostProcessor.java) pripravuje kontext pre model:

1. zoradí chunky podľa lokálneho rerank skóre, ak je dostupné, inak podľa similarity, vynechá plne opakované pasáže rovnakého zdroja a vyberie top K,
2. použije adaptívny prah pôvodnej similarity a ponechá aspoň najlepší výsledok,
3. zoskupí chunky podľa entity,
4. zlúči susedné chunky a odstráni duplicitný text z prekrytia,
5. zoradí bloky podľa najlepšieho rerank skóre alebo similarity a obmedzí počet blokov a celkový počet znakov.

Výsledkom sú objekty [MergedContextBlock](../../../../../../src/main/java/sk/iway/iwcm/rag/search/MergedContextBlock.java), ktoré sa odosielajú modelu ako JSON.

### AI asistent

[RagService](../../../../../../src/main/java/sk/iway/iwcm/rag/search/RagService.java) používa AI asistentov WebJET CMS. Ak nie je vybraný konkrétny asistent, systém nájde alebo vytvorí predvoleného asistenta:

- názov: `RAG-SEARCH`,
- skupina: `92-rag-answer`,
- provider: `openai`,
- model: hodnota `ragAnswerModel`,
- trieda: `sk.iway.iwcm.rag.search.RagService`.

V editore aplikácie sa zobrazia aj asistenti v aktuálnej doméne, ktoré majú rovnakú hodnotu `className`.

Asistent dostane backendom pripravené makrá:

| Makro | Hodnota |
| --- | --- |
| `{userQuestion}` | Otázka používateľa ako JSON string. |
| `{retrievedContext}` | JSON pole zlúčených kontextových blokov. |

Makrá `bonusParams` sú ignorované pri verejných REST volaniach asistenta a nastavujú sa iba na backende. Odpoveď musí vychádzať len z `retrievedContext`. Ak model vráti sentinel `CANNOT_ANSWER_QUESTION`, používateľovi sa zobrazí lokalizovaná fallback odpoveď.

```mermaid
flowchart TD
	Q[Otázka používateľa] --> S[Sémantické alebo hybridné vyhľadávanie]
	S --> C[Relevantné chunky]
	C --> P[RagChunkPostProcessor]
	P --> B[Zlúčené kontextové bloky]
	B --> A[AI asistent]
	A --> R[RAG odpoveď]
	R --> JSP[Zobrazenie nad výsledkami vyhľadávania]
```

## Používanie v šablónach

Sémantické vyhľadávanie sa aktivuje vložením aplikácie **Vyhľadávanie** do stránky. Typ vyhľadávania možno nastaviť globálne alebo priamo v parametri aplikácie.

Globálne nastavenie:

```properties
ragSemanticSearchEnabled=true
searchType=semantic
```

Príklad lokálneho nastavenia aplikácie:

```html
!INCLUDE(/components/search/search.jsp, searchType=hybrid, answerAllowed=trueValue)!
```

Vybrané parametre aplikácie:

| Parameter | Hodnoty | Popis |
| --- | --- | --- |
| `searchType` | `auto`, `db`, `lucene`, `semantic`, `hybrid` | Typ vyhľadávania pre konkrétnu aplikáciu. |
| `answerAllowed` | `auto`, `trueValue`, `falseValue` | Lokálne zapnutie alebo vypnutie RAG odpovede. |
| `semanticSearchMinSimilarity` | číslo | Lokálna hodnota `ragSemanticSearchMinSimilarity`. |
| `semanticSearchMinResults` | číslo | Lokálna hodnota `ragSemanticSearchMinResults`. |
| `hybridSearchMode` | `auto`, `off`, `always`, `short_query_only`, `fallback_on_low_vector` | Lokálny režim hybridného vyhľadávania. |
| `hybridFtsUseIlikeFallback` | `auto`, `trueValue`, `falseValue` | Lokálny fallback pre fulltext. |
| `ragAssistantId` | ID asistenta alebo `-1` | Výber asistenta pre RAG odpoveď. |

## Automatické indexovanie

Systém automaticky zaradí stránku do indexovacej fronty pri jej:

- **uložení** - vytvorenie alebo úprava stránky,
- **obnovení z koša** - stránka sa znovu indexuje,
- **zmazaní** - embeddingy sa odstránia z vektorovej databázy.

Manuálne indexovanie v administrácii pracuje iba so stránkami, ktoré sú povolené pre vyhľadávanie.

Manuálne indexovanie a odstránenie indexu kontroluje právo používateľa na zvolený priečinok aj príslušnosť k aktuálnej doméne. Ak sa indexovaná stránka medzi zaradením do fronty a jej spracovaním odstráni alebo presunie do inej domény, služba odstráni zastarané embeddingy z pôvodnej domény.

## Automatizované úlohy

Frontu spracúva automatizovaná úloha [sk.iway.iwcm.rag.service.RagIndexCronTask](../../../../../../src/main/java/sk/iway/iwcm/rag/service/RagIndexCronTask.java). Odporúčané nastavenie je spúšťanie každých 5 minút.

Cron úloha je bezpečná voči súbežnému spusteniu. Pri behu sa nastaví príznak v cache s platnosťou 60 minút a pri pomalšom spracovaní sa jeho platnosť obnovuje. Spracované položky sa z fronty vymažú dávkovo; pri chybe mazania sa použije mazanie po riadkoch. Chyby pri indexovaní konkrétnej stránky sa uložia ako stav **ERROR** v tabuľke chunkov. Ak zlyhá spracovanie položky ešte na úrovni fronty, položka zostane vo fronte a opätovne sa spracuje pri ďalšom behu.

## Databázová schéma

Systém vždy vytvára tabuľky `rag_index_queue` a `rag_embedding_chunks`. V MariaDB vytvorí aj pomocnú tabuľku `rag_embedding_vectors`.

### `rag_index_queue`

Fronta pre asynchrónne indexovanie. Implementované triedou [IndexQueueEntity](../../../../../../src/main/java/sk/iway/iwcm/rag/jpa/IndexQueueEntity.java).

### `rag_embedding_chunks`

PostgreSQL a SQL Server ukladajú vektory spolu s metadátami chunkov. Implementované triedou [EmbeddingChunkEntity](../../../../../../src/main/java/sk/iway/iwcm/rag/vectorjpa/EmbeddingChunkEntity.java).

Dôležité stĺpce:

- `entity_type`, `entity_id`, `chunk_index` - identifikácia zdrojovej entity a poradia chunku.
- `chunk_text` - text použitý na embedding a fulltext.
- `content_hash` - hash textu chunku pre opätovné použitie embeddingu.
- `embedding` - Natívny vektor v PostgreSQL a SQL Serveri.
- `embedding_provider`, `embedding_model`, `dimensions` - poskytovateľ, model a dimenzia embeddingu.
- `language`, `domain_id` - jazyk a doména.
- `group_id`, `root_group_l1`, `root_group_l2`, `root_group_l3` - optimalizované filtrovanie dokumentov podľa priečinkov.
- `status`, `error_message` - stav spracovania.

### `rag_embedding_vectors`

Pomocná tabuľka iba pre MariaDB obsahuje povinnú hodnotu `embedding VECTOR(N) NOT NULL` pre každý úspešne zaindexovaný chunk. `chunk_id` je primárny aj cudzí kľúč na `rag_embedding_chunks.id` s kaskádovým odstránením. Toto oddelenie umožňuje zachovať chybové riadky metadát bez vektora a zároveň splniť požiadavku MariaDB na vektorový index.

!>**Upozornenie:** Vektorové stĺpce nie sú mapované cez JPA. Všetky operácie s vektormi prebiehajú cez databázovo špecifické implementácie natívneho SQL rozhrania [VectorStore](../../../../../../src/main/java/sk/iway/iwcm/rag/vectorstore/VectorStore.java).

Pri migrácii schémy sa doplnia chýbajúce stĺpce `group_id`, `root_group_l1..3` a `embedding_provider`. Hodnoty priečinkov sa spätne doplnia pre existujúce záznamy platných webových stránok. Prázdny `embedding_provider` sa nastaví na aktuálnu hodnotu `ragEmbeddingProvider` a unikátnosť chunku sa rozšíri o kombináciu poskytovateľa a modelu. Keďže starší záznam neobsahoval poskytovateľa, doplnená hodnota nemusí zodpovedať poskytovateľovi, ktorý vektor skutočne vytvoril. Po aktualizácii preto spustite úplné indexovanie; obnovia sa tým aj záznamy, ktoré nebolo možné spätne priradiť k stránke.

## Odporúčania pre slovenský a český obsah

Predvolené hodnoty (`text-embedding-3-small`, `ragEmbeddingChunkSize=1000`, `ragEmbeddingChunkOverlap=200`) sú vyvážený kompromis medzi cenou, rýchlosťou a presnosťou pre bežné web stránky v slovenčine a češtine.

Pri ladení sa riaďte týmito odporúčaniami:

- **Veľkosť časti (`ragEmbeddingChunkSize`)** - pre webové stránky v SK/CZ je vhodný rozsah **800-1 200 znakov**. Pri kratších častiach sa stráca kontext odseku, pri dlhších klesá presnosť výberu konkrétnej pasáže.
- **Prekryv (`ragEmbeddingChunkOverlap`)** - udržiavajte pomer **15-25 %** z `ragEmbeddingChunkSize`. Prekryv zabraňuje strate kontextu na hraniciach medzi časťami.
- **Limit modelu** - modely `text-embedding-3-*` zvládnu max. 8 191 tokenov na jeden vstup. Pri slovenčine a češtine je to s rezervou približne 6 000 znakov.
- **Vyhodnotenie kvality** - pripravte si 10-20 reprezentatívnych otázok v slovenčine alebo češtine a porovnávajte TOP-5 výsledky pri rôznych nastaveniach.

## Alternatívne embedding modely

Predvolený model `text-embedding-3-small` je viacjazyčný a slovenčinu/češtinu zvláda v dostatočnej kvalite pre väčšinu webových projektov. Ak požadujete vyššiu presnosť, k dispozícii sú tieto alternatívy:

| Model | Model asistenta | `ragEmbeddingDimensions` | Kvalita pre SK/CZ | Poznámka |
| --- | --- | --- | --- | --- |
| OpenAI `text-embedding-3-small` | `text-embedding-3-small` | `1536` | Dobrá | Predvolený model - lacný a rýchly. |
| OpenAI `text-embedding-3-large` | `text-embedding-3-large` | `3072` | Vysoká | Najpresnejší OpenAI viacjazyčný model, drahší než `small`. |
| OpenAI `text-embedding-3-large` skrátený | `text-embedding-3-large` | `1024` alebo `1536` | Vysoká | Vďaka MRL je možné vektor skrátiť bez výraznej straty kvality. |
| Lokálny `intfloat/multilingual-e5-base` | `intfloat/multilingual-e5-base` | `768` | Dobrá | Beží lokálne bez odosielania obsahu externej službe; vyžaduje schválený modelový balík. |

!>**Upozornenie:** Všetky vektory vo zvolenom vektorovom úložisku musia používať nakonfigurovanú dimenziu. Rôzni poskytovatelia a modely môžu existovať súčasne, ale musia generovať rovnaký počet dimenzií. Zmena dimenzie odstráni všetky existujúce vektory a vyžaduje úplné indexovanie obsahu.

### Čo je Matryoshka (MRL)

Modely `text-embedding-3-small` aj `text-embedding-3-large` sú trénované technikou `Matryoshka Representation Learning`. Najdôležitejšie informácie sú sústredené na začiatku vektora, takže vektor je možné bezpečne skrátiť, napríklad použiť iba prvých 1 024 alebo 1 536 hodnôt z 3 072.

V praxi to znamená, že môžete použiť kvalitnejší `text-embedding-3-large`, ale výstup si nechať vrátiť napríklad v 1 536 dimenziách. Získate vyššiu presnosť než `small@1536` pri rovnakej veľkosti tabuľky aj podobnej rýchlosti vyhľadávania.
