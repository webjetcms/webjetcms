# Sémantické vyhledávání (RAG)

Sémantické vyhledávání umožňuje návštěvníkům nalézt relevantní stránky na základě **významu otázky**, nejen shody klíčových slov. WebJET ukládá embeddingy do PostgreSQL s rozšířením [pgvector](https://github.com/pgvector/pgvector), MariaDB Vector nebo Microsoft SQL Serveru od verze 2025. Vektory generuje nastavený AI poskytovatel.

Volitelně může nad stejným indexem zobrazit také **RAG odpověď** - krátkou odpověď vygenerovanou AI pouze z nalezeného obsahu webu. Odpověď se zobrazí nad klasickým seznamem výsledků vyhledávání.

![](rag-result.png)

## Co návštěvník uvidí

- Při sémantickém vyhledávání se zobrazí seznam relevantních stránek seřazený podle podobnosti významu otázky.
- Při hybridním vyhledávání se kombinuje sémantické pořadí s fulltextovou shodou v indexovaných textech.
- Při povolené RAG odpovědi se nad výsledky zobrazí blok **Přehled od AI**.
- Pokud odpověď nelze sestavit z indexovaného obsahu, nezobrazí se žádná RAG odpověď.

Host ve videu zadá otázku „Můžeme přijít se psem a nechat auto u vás?“ a otevře si podmínky pobytu. Uvidíte, kde v aplikaci **Vyhledávání** zapnete volbu **Přidat odpověď RAG** ​​a jak se pak změní výsledek téže otázky.

<div class="video-container">
    <iframe width="790" height="444" src="https://www.youtube.com/embed/KL28HZHyCSQ" title="Ako funguje sémantické vyhľadávanie s AI odpoveďou | WebJET CMS" frameborder="0" allow="accelerometer; autoplay; clipboard-write; encrypted-media; gyroscope; picture-in-picture" allowfullscreen></iframe>
</div>

## Dohled nad odpověďmi ve vyhledávání

WebJET CMS vygeneruje odpověď na otázku návštěvníka a zobrazí ji přímo nad odkazy na nalezené stránky. Jednotlivou odpověď před zobrazením nikdo neschvaluje. Návštěvník si může otevřít zdrojovou stránku a ověřit například přesné znění podmínek.

Za dohled odpovídá provozovatel webu. Redakce udržuje zdrojové stránky aktuální. V aplikaci **Vyhledávání** můžete polem **Adresář** omezit vyhledávání na vybrané složky. Kvalitu odpovědí můžete průběžně ověřovat tak, že na vzorku otázek porovnáte odpovědi s publikovanými stránkami.

Pokud pro dané téma potřebujete předem schválit znění každé odpovědi, nastavte **Přidat odpověď RAG** ​​na **Ne**. Návštěvníkovi se zobrazí seznam nalezených stránek. Generování odpovědí můžete také vypnout globálně nastavením `ragAnswerAllowed=false`.

## Podporované databáze a verze

Pro ukládání a vyhledávání vektorů stačí jedna z následujících databází:

| Databáze | Minimální požadavek | Doporučení a výhody |
| --- | --- | --- |
| **PostgreSQL + pgvector** | **PostgreSQL 16+** a kompatibilní rozšíření **pgvector s HNSW** (od **0.5.0**). | Pro nová nasazení doporučujeme **PostgreSQL 18** s aktuální opravnou verzí **pgvector 0.8.x** (při přípravě dokumentace **0.8.6**). WebJET podporuje metriky `cosine`, `l2` i `inner_product`. Vhodné i při stávající PostgreSQL databázi. |
| **MariaDB Vector** | **MariaDB 11.8 LTS nebo novější**. | V řadě 11.8 doporučujeme **11.8.9 nebo novější opravnou verzi**. Vektorové úložiště je vestavěno, nevyžaduje rozšíření. U stávající podporované MariaDB můžete použít stejný server i pro sémantické vyhledávání. Podporované metriky jsou `cosine` a `l2`. |
| **Microsoft SQL Server** | **SQL Server 2025 (17.x)+** | Přesné vyhledávání podle metrik `cosine`, `l2` a `inner_product`. Podporuje 1 až 1 998 dimenzí. |

**MariaDB 12.3 LTS** je volitelná volba pro vyšší výkon. Obsahuje optimalizaci z verze 12.1, která automaticky zrychluje vyhledávání u vhodných embeddingů, například Matryoshka. Nevyžaduje změnu dotazů ani schémata; základní funkčnost zůstává dostupná i na 11.8. Konkrétní přínos závisí na datech a modelu. Podrobnosti a zdroje jsou v [technickém srovnání verzí](../../../custom-apps/apps/rag/semantic-search/README.md#podporované-databáze-a-verze).

Pokud primární databáze WebJET CMS tyto požadavky nesplňuje, například používáte starší MariaDB, MySQL, SQL Server starší 2025 nebo Oracle, správce může připojit samostatnou podporovanou PostgreSQL, MariaDB nebo SQL Server 2025+ databázi přes datasource `rag_jpa`. Primární databázi CMS proto není třeba měnit.

## Nastavení sémantického vyhledávání

Ke spuštění sémantického vyhledávání je potřeba:

- Připravit jednu z [podporovaných vektorových databází](#podporované-databáze-a-verze).
- Povolit sémantické vyhledávání nastavením konfigurační proměnné `ragSemanticSearchEnabled` na hodnotu `true`.
- Nastavit typ vyhledávání na hodnotu `semantic` nebo `hybrid`. Můžete to provést globálně přes konfigurační proměnnou `searchType`, nebo přímo v aplikaci **Vyhledávání**.
- Při hybridním režimu ověřit, že konfigurační proměnná `ragHybridSearchEnabled` je nastavena na hodnotu `true`.
- Ověřit, že konfigurační proměnná `luceneAsDefaultSearch` je nastavena na hodnotu `false`. Pokud je nastavena na `true`, bude se místo sémantického vyhledávání používat Lucene, protože má vyšší prioritu.
- Nakonfigurovat zvoleného poskytovatele: pro externí službu nastavit API klíč stejným způsobem jako pro AI asistenty nebo nakonfigurovat [lokální embeddingový model](../../ai/settings/README.md#lokální-modely), který nevyžaduje API klíč ani odesílání obsahu externí AI službě.
- Spustit indexování přes administrátorské rozhraní pro vytvoření vektorů a naplnění vektorové databáze.
- Nastavit automatizovanou úlohu `sk.iway.iwcm.rag.service.RagIndexCronTask`, která zpracovává frontu indexování.

Vektorová databáze se zvolí automaticky. Pokud je nastaven samostatný datasource `rag_jpa`, má přednost, jinak se použije primární datasource `iwcm`. Postup přípravy databáze a připojení je uveden v [technické dokumentaci](../../../custom-apps/apps/rag/semantic-search/README.md#požadavky).

!>**Upozornění:** Po nasazení změn doporučujeme spustit opětovné indexování stránek. Index nyní ukládá také informace o složce stránky (`group_id`, `root_group_l1`, `root_group_l2`, `root_group_l3`), které se používají při filtrování výsledků podle složek zvolených v aplikaci **Vyhledávání**.

## Nastavení aplikace Vyhledávání

Sémantické vyhledávání se používá přes aplikaci **Vyhledávání** vloženou do stránky. Aplikace má kromě běžných polí také nastavení pro sémantické, hybridní a RAG vyhledávání.

### Karta Základní

- **Typ vyhledávání** - určuje, jaký mechanismus použije konkrétní vložená aplikace:
  - **Podle konfigurace** - použije globální hodnotu `searchType`.
  - **Databázové** - použije standardní databázové vyhledávání.
  - **Fulltextové/Lucene** - použije Lucene.
  - **Sémantické** - použije vektorové vyhledávání bez hybridní fulltextové větve.
  - **Hybridní** - použije vektorové vyhledávání spolu s fulltextem nad indexovanými částmi textu.
- **Přidat odpověď RAG** ​​- zapne nebo vypne AI odpověď pro konkrétní aplikaci. Hodnota **Podle konfigurace** respektuje globální nastavení `ragAnswerAllowed`.
- **Adresář** - omezí vyhledávání na vybrané složky. Při sémantickém a hybridním vyhledávání se omezení aplikuje přímo nad sémantickým indexem.

Pokud je některá možnost označena jako **aktuálně nepovoleno**, nejprve povolte příslušnou globální konfigurační proměnnou.

### Karta Sémantická nastavení

Umožňuje přepsat globální hodnoty pro konkrétní vloženou aplikaci:

- **Minimální podobnost** - lokální hodnota pro `ragSemanticSearchMinSimilarity`.
- **Minimální počet výsledků** - lokální hodnota pro `ragSemanticSearchMinResults`.

Prázdná hodnota znamená, že se použije globální konfigurace.

### Karta Hybridní nastavení

Umožňuje nastavit, kdy se má k vektorovému vyhledávání přidat fulltextová větev:

- **Režim hybridního vyhledávání** - `off`, `always`, `short_query_only`, `fallback_on_low_vector` nebo **Podle konfigurace**.
- **Maximální počet znaků/slov pro krátkou poptávku** - hranice pro režim `short_query_only`.
- **Prahová podobnost pro fallback** - hranice pro režim `fallback_on_low_vector`.
- **Váhy vektorové a fulltextové větve** - určují výsledné pořadí při kombinování přes RRF.
- **Koeficient načítání bloků** - kolik textových částí se načte před agregací na dokumenty.
- **Použít `ILIKE` fallback pro fulltext** - Pokud fulltext nic nenajde, vyhledá zadaný podřetězec bez rozlišování velikosti písmen.

### Karta RAG nastavení

RAG odpověď se generuje až po vyhledání relevantních částí obsahu. Nastavit lze:

- **AI asistent pro RAG odpověď** - výchozí asistent se vytvoří automaticky. Volitelně lze vybrat vlastního asistenta určeného pro RAG odpovědi.
- **Minimální podobnost** - měkký práh pro části textu použité při tvorbě odpovědi.
- **Použít top K bloků** - kolik nejlepších částí textu vstupuje do post-processingu.
- **Maximální mezera mezi bloky** - určuje, zda se sousední části jedné stránky sloučí do společného kontextu.
- **Maximální počet bloků** a **maximální počet znaků** - omezují velikost kontextu odeslaného AI modelu.
- **Maximální počet znaků bloku** - zabraňuje vytvoření příliš velkého sloučeného kontextového bloku.

RAG odpověď používá pouze obsah získaný ze sémantického indexu. Pokud se v kontextu nenachází odpověď, systém zobrazí fallback text namísto vymýšlení odpovědi.

## Sémantický index

Pro využití sémantického vyhledávání je třeba mít indexovaný obsah pomocí sémantického indexování, které je dostupné v administrátorském rozhraní. Poskytovatel a model se nastavují v systémových AI asistentech `RAG-EMB-INDEX` a `RAG-EMB-SEARCH` ; aby se index použil, obě hodnoty vyhledávacího asistenta se musí přesně shodovat s vytvořeným indexem. Po otevření stránky **Sémantický index** se aktuální indexovací konfigurace zobrazí v informačním oznámení. Indexy různých poskytovatelů a modelů mohou existovat současně. Více informací naleznete v části [Sémantický index](./embedding-chunks.md).

Při použití poskytovatele **Lokální embeddingový model** nastavte cestu `ai_localEmbeddingModelBundlePath`, globální hodnotu `ragEmbeddingDimensions` změňte na `768` av obou systémových asistentech vyberte stejný lokální model. Změna dimenze vymaže existující sémantický index, proto následně znovu spusťte úplné indexování.

## Detaily implementace a nastavení

Technický popis procesu indexování, vyhledávání, hybridního režimu a RAG odpovědi naleznete v [dokumentaci pro vývojáře](../../../custom-apps/apps/rag/semantic-search/README.md).
