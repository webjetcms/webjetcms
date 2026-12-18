# Přehled nových vlastností - rok 2026

Tato sekce obsahuje popisy vlastností a **funkcionalit WebJET CMS srozumitelným jazykem**, bez zbytečně technických formulací v roce 2026. Nové záznamy se přidávají na vrch (pod tento úvod), takže nejnovější vlastnosti jsou vždy nahoře.

---

## Společné úložiště S3 pro dokumenty a obrázky

Při novém nasazení WebJET CMS může správce vybrat složky, ze kterých se dokumenty a obrázky ukládají do **objektového úložiště s rozhraním S3**. Pokud web obsluhuje více serverů, všechny čtou ceníky či produktové fotografie z jednoho místa.

Redaktor pracuje v **Průzkumníku a Galerii** tak, jak je zvyklý. Když v Průzkumníku aktualizuje ceník, zákazníci si novou verzi stáhnou přes původní odkaz. Když do Galerie nahraje fotografie, WebJET k nim vytvoří náhledy.

**Hlavní benefity**

- **Jednodušší přidání nebo výměna serveru** – nový server se připojí ke společnému úložišti bez kopírování dokumentů a obrázků na jeho disk.
- **Výběr úložiště** – organizace může využít vlastní úložiště nebo službu poskytovatele, který podporuje rozhraní S3.
- **Správa souborů více značek** – při oddělení souborů podle domén má každá značka vlastní složku na ceníky. Společné materiály mohou značky sdílet na jednom místě.

[Nastavení objektového úložiště S3](../../install/s3-storage.md)

## Vlastní karty a pole editoru pro jednotlivé značky

Firma spravuje v jednom WebJET CMS dvě značky, každou na doméně s oddělenými údaji. Pro značku s katalogem výrobků správce přidá do editoru webových stránek kartu **Produktové údaje**. Na první místo dá pole **Katalogové číslo** a za něj **Materiál**. Redaktor tak při přípravě produktové stránky vyplní oba údaje na jedné kartě.

Druhá značka nabízí školení. Na její doméně může správce vytvořit kartu **Údaje o školení** s poli **Lektor** a **Místo konání**. Názvy i pořadí polí nastaví jednou pro editor webových stránek dané domény.

**Hlavní benefity**

- **Jednotné názvy materiálů** – správce může pro pole Materiál připravit seznam možností. Redaktoři pak u různých výrobků vybírají ze stejných názvů.
- **Úpravy bez programování** – když tým potřebuje na kartě další údaj, správce mu přiřadí volitelné pole přímo v administraci.

<div class="video-container">
    <iframe width="790" height="444" src="https://www.youtube.com/embed/xkgdP7odoPA" title="Vytvorenie vlastnej karty SEO a presun polí v editore stránky" frameborder="0" allow="accelerometer; autoplay; clipboard-write; encrypted-media; gyroscope; picture-in-picture" allowfullscreen></iframe>
</div>

Pro stránku o službě můžete nastavit povinné pole **Typ služby**. Redaktor v něm vybere například **Školení**. Když nabídku rozšíříte o **Servisní zásah**, stačí jej přidat do číselníku. Při dalším otevření stránky redaktor uvidí novou možnost a původní výběr zůstane zachován.

<div class="video-container">
    <iframe width="790" height="444" src="https://www.youtube.com/embed/kYG86QHoTho" title="Ako nastaviť vlastné polia priamo v administrácii WebJET CMS" frameborder="0" allow="accelerometer; autoplay; clipboard-write; encrypted-media; gyroscope; picture-in-picture" allowfullscreen></iframe>
</div>

[Vlastní karta s volitelnými polemi](../../frontend/datatables/tabs-settings.md#vlastní-karta-s-volitelnými-polemi) | [Nastavení polí a jejich pořadí](../../frontend/datatables/fields-settings.md) | [Volitelná pole](../../frontend/datatables/custom-fields-settings.md)

## Poptávky, schvalování a nejbližší publikování na jedné obrazovce

Obchodník si ráno na úvodní obrazovku přidá velkou kartu **Formuláře**. V jejích nastaveních vybere poptávkový formulář kampaně a přehled uloží. Nejnovější poptávka je v seznamu první. Obchodník jej otevře přímo z karty a přečte si, o co má zákazník zájem.

Vedoucí redakce si na začátek svého přehledu přesune karty **Ke schválení** a **Nejbližší publikování**. Po přihlášení hned vidí, které stránky čekají na jeho rozhodnutí a kdy má vyjít další stránka kampaně. Když potřebuje prověřit i jinou stránku kampaně, v kterékoli části administrace stiskne **Ctrl+K** (na Macu **⌘K**), vyhledá ji podle názvu či URL a otevře ji v editoru.

**Hlavní benefity:**

- **Přehled podle práce** – každý si z karet dostupných podle jeho oprávnění vybere ty, které potřebuje, a určí si jejich pořadí.
- **Rychlejší odpověď zákazníkovi** – obchodník se k poptávce dostane bez procházení ostatních formulářů.
- **Jednodušší určení pořadí práce** – vedoucí vidí žádosti o schválení i termíny publikování a může se rozhodnout, které stránce se bude věnovat jako první.

![Úvodní obrazovka administrace s kartami](../../redactor/admin/dashboard.png)

Na úvodní obrazovce redaktor uvidí také upozornění, když se do jeho účtu někdo přihlásí z nového prohlížeče. Vlastní prohlížeč může potvrdit kódem z emailu. Pokud přihlášení nezná, může druhý prohlížeč zablokovat a sám zůstat přihlášen.

<div class="video-container">
    <iframe width="790" height="444" src="https://www.youtube.com/embed/GgSgLLz7Nus" title="Neznáme prihlásenie do WebJET CMS? Ako skontrolovať a zabezpečiť účet" frameborder="0" allow="accelerometer; autoplay; clipboard-write; encrypted-media; gyroscope; picture-in-picture" allowfullscreen></iframe>
</div>

Podrobná dokumentace: [Úvodní obrazovka](../../redactor/admin/welcome.md) | [Rychlé vyhledávání v hlavičce](../../redactor/admin/search/README.md)

## Z podkladů na hotový návrh stránky s AI asistentem

Redaktor otevře **AI Čet v editoru stránky**, přiloží program školení v PDF a odešle požadavek „Připrav z programu pozvánku na školení s harmonogramem.“ Přílohy podporují asistenti OpenAI a Gemini. PDF musí obsahovat čitelný text.

Na první návrh redaktor odpoví slovy „Zkrať úvod na dvě věty a ponech časy přednášek.“ V PageBuilderu si prohlédne **náhled pozvánky ve vzhledu svého webu** a porovná datum školení a časy přednášek s programem. Teprve poté vloží vybraný návrh do stránky tlačítkem **Přidat**.

**Hlavní benefity:**

- **Bez ručního přepisování programu** – asistent připraví harmonogram přímo z PDF.
- **Bez kopírování mezi externím četem a CMS** – redaktor připraví i vloží pozvánku v editoru stránky.
- **Výběr návrhu zůstává na redaktorovi** – dalšími zprávami může pozvánku upřesňovat a sám rozhodne, kterou verzi použije.

![Náhled návrhu stránky z AI Četu v PageBuilderu](../../redactor/ai/datatables/pb-chat-preview.png)

Ve videu si můžete prohlédnout přípravu pozvánky v klasickém editoru stránky.

<div class="video-container">
    <iframe width="790" height="444" src="https://www.youtube.com/embed/60TS777DwrI" title="Ako vytvoriť pozvánku na web z PDF pomocou AI | WebJET CMS" frameborder="0" allow="accelerometer; autoplay; clipboard-write; encrypted-media; gyroscope; picture-in-picture" allowfullscreen></iframe>
</div>

Podrobná dokumentace: [AI Čet](../../redactor/ai/chat/README.md)

## Zveřejnění kampaně is přílohami v naplánovaném čase

Nový ceník platí od pondělí. Redaktor již v pátek připraví příští verzi stránky, nahraje PDF s novými cenami do chráněné složky **Soubory - plánované** a naplánuje zveřejnění na pondělní ráno. Funkci zapíná správce a ochrana se vztahuje na nové soubory nahrané do plánovaných složek.

O víkendu návštěvníci stále vidí původní stránku a **nové PDF neotevře ani přes přímý odkaz**. V naplánovaném termínu WebJET automaticky zveřejní připravenou stránku i její přílohy.

<div class="video-container">
    <iframe width="790" height="444" src="https://www.youtube.com/embed/z3QGUdDG2pk" title="Plánované publikovanie stránky s chránenými súbormi" frameborder="0" allow="accelerometer; autoplay; clipboard-write; encrypted-media; gyroscope; picture-in-picture" allowfullscreen></iframe>
</div>

**Hlavní benefity:**

- **Spuštění bez ruční práce** – redaktor nemusí v pondělí ráno měnit stránku ani nahrávat soubory.
- **Aktuální ceník ke stažení** – zákazník si při nové nabídce stáhne ceník platný od téhož dne.

Podrobná dokumentace: [Plánované publikování s chráněnými soubory](../../redactor/webpages/planned-publishing.md)

## Přehlednější a rychlejší tvorba stránek v PageBuilderu

WebJET CMS modernizuje **PageBuilder – nástroj pro skládání stránek z připravených bloků**. Redaktor má ovládání vybrané části na jednom místě v pevné horní liště. Klikatelná cesta mu ukáže, zda upravuje sloupec, jeho kontejner nebo celou sekci, a umožní jednoduše přejít na nadřazenou část. **Kopii bloku vloží hned vedle původního a pořadí bloků změní rychlým posunem**, což šetří čas při úpravách produktových stránek, kampaní i opakujících se nabídek.

<div class="video-container">
    <iframe width="790" height="444" src="https://www.youtube.com/embed/B_m_vPPel80" title="YouTube video player" frameborder="0" allow="accelerometer; autoplay; clipboard-write; encrypted-media; gyroscope; picture-in-picture" allowfullscreen></iframe>
</div>

Nový panel **Struktura zobrazuje přehled všech částí stránky** s názvy odvozenými z obsahu. Redaktor může blok vyhledat a přejít přímo na jeho místo, což usnadňuje orientaci i na dlouhých a složitě členěných stránkách. Při přidávání obsahu si nejprve zvolí označené místo přímo na stránce a následně vybere vhodný blok. Propracovaná knihovna nabízí **vizuální náhledy, kategorie a kombinaci vyhledávání podle názvu s filtrováním podle štítku**, takže připravené prvky firemního designu najde rychleji.

Editor podporuje také **soustředěnou práci s obsahem**: během psaní se označení zjemní a rámečky lze zcela skrýt nebo zobrazit pro celou hierarchii vybraného bloku. Nastavení vzhledu jsou uspořádána do rozbalovacích skupin a při úpravě šířky sloupců nápověda ukazuje, pro které zařízení se rozložení mění. Stávající bloky a možnosti přizpůsobení zůstávají použitelné; **knihovnu i nabízená nastavení lze přizpůsobit konkrétnímu projektu**. Organizace tak získává pohodlnější každodenní správu při zachování svého designu a připraveného obsahu.

**Hlavní benefity:**

- **Rychlejší úpravy stránek**: Duplikování vedle původního bloku a posun o jednu pozici zkracují opakované redakční úkony.
- **Lepší orientace v obsahu**: Strom struktury a klikatelná cesta pomáhají najít a vybrat přesně tu část, kterou je třeba upravit.
- **Jednodušší rozšiřování stránky**: Viditelná místa vložení a náhledy v knihovně usnadňují výběr i umístění nového bloku.
- **Méně rušení při psaní**: Jemnější nebo skryté rámečky umožňují soustředit se na text bez ztráty přístupu k nástrojům.
- **Přehlednější rozložení pro různá zařízení**: Nápověda při nastavování šířky usnadňuje rozlišení úprav pro mobil, tablet a počítač.
- **Využití stávajícího designu**: Nové ovládání navazuje na připravené bloky a zachovává možnost upravit knihovnu i dostupné vlastnosti podle potřeb organizace.

![Panel Struktura a společná nástrojová lišta PageBuildera](../../redactor/webpages/pagebuilder-structure.png)

Podrobná dokumentace: [Práce s PageBuilderem](../../redactor/webpages/pagebuilder.md) | [Přizpůsobení bloků](../../frontend/page-builder/blocks.md)

## Lokální umělá inteligence s daty pod vlastní kontrolou

WebJET CMS umožňuje **generovat text, překládat a vyhledávat podle významu přímo na serveru zákazníka**. Při použití lokálních modelů se zpracovávaný obsah ani vyhledávací dotazy **neposílají externí AI službě**. Organizace tak může využívat tyto funkce i tam, kde interní pravidla omezují odesílání údajů mimo vlastní prostředí. Po přípravě a nasazení modelových balíků samotné zpracování **nevyžaduje připojení na internet ani API klíč externího poskytovatele**.

![](local-ai.png)

K dispozici jsou tři samostatné modely: **EuroLLM** pro tvorbu textu, **M2M100** pro překlad čistého textu a **multilingual-e5-base** pro sémantické indexování a vyhledávání. Poskytovatel se vybírá v nastavení konkrétního AI asistenta, takže zákazník může lokální a externí služby kombinovat podle potřeb jednotlivých úkolů. Pro vyhledávání lze lokálně zpracovat obsah i otázku návštěvníka a volitelně zapojit lokální textový model pro vytvoření AI odpovědi.

Modely lze provozovat **na standardních procesorech** bez **speciální grafické karty**. Nasazení vyžaduje doplňkovou knihovnu a připravené modelové balíky; jejich vytvoření potřebuje internetové připojení. Výkon a paměť serveru je třeba přizpůsobit očekávané zátěži. Menší modely mají omezenější kvalitu výstupů a zejména generování AI odpovědí může trvat déle, proto je vhodné před nasazením ověřit výsledky na vlastním obsahu. Lokální překlad podporuje čistý text s určeným zdrojovým a cílovým jazykem, nikoli celé HTML stránky.

Součástí úprav je i **přesnější správa sémantického indexu u více domén**. Ruční indexování a odstranění indexu kontrolují oprávnění ke zvolené složce a její příslušnost k aktuální doméně. Pokud se stránka mezi zařazením do fronty a zpracováním odstraní nebo přesune do jiné domény, systém vyčistí její zastaralé záznamy v původní doméně.

**Hlavní benefity:**

- **Kontrola nad zpracováním údajů**: Obsah i dotazy zůstávají při lokálním zpracování v prostředí zákazníka.
- **Menší závislost na externích službách**: Nasazené modely zpracovávají požadavky bez internetového připojení a externího AI API.
- **Využití vlastní infrastruktury**: Provoz na CPU umožňuje nasazení bez nákupu specializované grafické karty, při zohlednění potřebného výkonu a paměti.
- **Volba podle konkrétní úlohy**: Organizace může samostatně zvolit poskytovatele pro tvorbu textu, překlad a vyhledávání.
- **Spolehlivější údržba vyhledávání**: Kontrola oprávnění a čištění zastaralého indexu pomáhají udržet výsledky ve správné doméně.

Podrobná dokumentace: [Lokální AI modely](../../redactor/ai/settings/README.md#lokální-modely) | [Sémantické vyhledávání](../../redactor/apps/semantic-search/README.md) | [Správa sémantického indexu](../../redactor/apps/semantic-search/embedding-chunks.md)

## Přehled prodeje a tržeb elektronického obchodu

WebJET CMS přináší **přehled výsledků elektronického obchodu přímo v administraci**. Provozovatel na jednom místě vidí počet objednávek, jejich průměrnou hodnotu, počet prodaných kusů i průměrný počet produktů v objednávce. Graf vývoje tržeb s DPH a bez DPH pomáhá sledovat silnější a slabší období bez ručního sestavování přehledů. **Finanční ukazatele vycházejí z hodnot nestornovaných objednávek** ; stornované objednávky zůstávají viditelné v celkovém počtu a grafech rozdělení objednávek, ale nezvyšují tržby ani počet prodaných produktů.

![Přehled objednávek, tržeb a prodeje produktů v elektronickém obchodě](../../redactor/apps/eshop/stats/stats.png)

Obchodní tým získá podklady pro **plánování sortimentu, zásob a propagace**. Žebříček deseti nejprodávanějších produktů podle počtu kusů ukáže, o které položky je největší zájem, a rozbalovací strom kategorií umožní prozkoumat prodej až po podkategorie. Viditelné zůstávají také kategorie bez prodeje, takže lze snáze najít oblasti, které potřebují pozornost. Grafy zároveň ukazují zastoupení stavů objednávek, způsobů doručení a platby. Samostatný finanční přehled **odděluje poplatky za doručení a platbu od tržeb za produkty**, což usnadňuje posouzení skladby hodnoty objednávek.

Přehled lze **přizpůsobit obdobím, měnou a výběrem jednoho nebo více stavů objednávek**, včetně vlastních stavů nastavených pro projekt. Objednávky v různých měnách se přepočítají do zvolené měny podle nakonfigurovaných kurzů. Zvolené období si prohlížeč pamatuje i po odhlášení a sdílí jej se statistikou návštěvnosti, čímž usnadňuje sledování návštěvnosti a prodeje za stejnou dobu. Údaje se vyhodnocují **samostatně pro aktuální doménu** a přístup je vázán na oprávnění k elektronickému obchodu, což podporuje kontrolovanou správu více obchodů v jednom CMS.

**Hlavní benefity:**

- **Rychlejší přehled o výsledcích**: Souhrnné ukazatele a grafy šetří čas při pravidelném vyhodnocování objednávek a tržeb.
- **Lepší podklady pro sortiment a propagaci**: Nejprodávanější produkty a prodej podle kategorií pomáhají rozhodnout, které položky podpořit a kde prověřit slabší zájem.
- **Jasné oddělení poplatků**: Provozovatel vidí hodnotu dopravy a plateb i tržby po odečtení těchto poplatků, takže dokáže lépe vyhodnotit samotný prodej produktů.
- **Přehled nákupních preferencí**: Zastoupení způsobů doručení a platby poskytuje podklad pro úpravu nabídky služeb podle jejich využívání zákazníky.
- **Vyhodnocování dle potřeb firmy**: Filtry období, měny a stavů včetně vlastních stavů umožňují zaměřit se na konkrétní část objednávek bez ručního třídění.
- **Jednodušší správa více obchodů**: Oddělené výsledky jednotlivých domén a přístup podle oprávnění pomáhají udržet obchodní údaje pod kontrolou.

Podrobná dokumentace: [Statistiky elektronického obchodu](../../redactor/apps/eshop/stats/README.md)

## Jednoduché odhalení a odstranění nepoužívaných souborů

WebJET CMS pomáhá organizacím **odhalit soubory, které již pravděpodobně nejsou potřebné**, přímo ve vlastnostech složky v Průzkumníkovi. Administrátor spustí kontrolu zvolené složky a systém porovná její obsah s použitím v publikovaných webových stránkách, médiích, bannerech, galeriích a dalších standardních částech CMS. Bez zdlouhavého ručního prohledávání tak získá podklad pro uvolnění úložiště a odstranění zastaralého digitálního obsahu.

Kontrola probíhá **na pozadí bez zablokování práce** a její rozsah lze přizpůsobit volbou konkrétní složky nebo zahrnutím všech podsložek. Výsledek se zobrazí v přehledné tabulce s názvem, umístěním, datem změny a velikostí souboru; soubor lze před rozhodnutím otevřít v náhledu. Administrátor poté odstraní pouze označené položky nebo celý zkontrolovaný seznam najednou, což umožňuje spojit rychlé hromadné čištění s individuální kontrolou citlivých souborů.

![Výsledek kontroly nepoužívaných souborů](../../redactor/files/fbrowser/folder-settings/folder_settings_unused_files_result.png)

Funkce respektuje **přístupová práva, oddělení domén a oprávnění k zápisu do složky**. Výsledky jednotlivých administrátorů se nesdílejí a systém koordinuje souběžnou kontrolu a mazání, aby omezil kolize při týmové zprávě. Jelikož soubor používaný z vlastního kódu, externího systému nebo jiného nestandardního zdroje nemusí být rozpoznán, výsledek je záměrně určen na kontrolované rozhodnutí administrátora; před nevratným smazáním je třeba označené soubory ověřit.

**Hlavní benefity:**

- **Nižší náklady na úložiště**: Odhalení zapomenutých obrázků, dokumentů a dalších souborů pomáhá uvolnit diskový prostor bez ruční inventury.
- **Rychlejší údržba obsahu**: Automatická kontrola standardních částí CMS nahrazuje zdlouhavé vyhledávání odkazů a vazeb ke každému souboru.
- **Flexibilní rozsah kontroly**: Administrátor si zvolí konkrétní složku a podle potřeby zahrne i její podsložky, takže čištění lze přizpůsobit velikosti a struktuře projektu.
- **Rozhodnutí zůstává pod kontrolou**: Náhled a podrobnosti o každém souboru umožňují výsledek prověřit a odstranit pouze vybrané položky nebo celý seznam.
- **Plynulá práce administrátorů**: Analýza probíhá na pozadí a systém průběžně zobrazuje její stav, takže není třeba čekat v zablokovaném okně.
- **Bezpečnější týmová zpráva**: Respektování oprávnění, domén a koordinace souběžných operací snižují riziko nechtěného zásahu do cizího obsahu.

Podrobná dokumentace: [Nepoužívané soubory](../../redactor/files/fbrowser/folder-settings/README.md#nepoužívané-soubory)

## Bezpečné čištění a optimalizace přesměrování

WebJET CMS přináší **přehlednou kontrolu a čištění přesměrování webových adres**, které se během provozu webu přirozeně hromadí při přesouvání nebo přejmenovávání obsahu. Systém odhalí zastaralá a duplicitní pravidla, cyklická přesměrování vedoucí návštěvníka do smyčky i zbytečně dlouhé řetězce více přesměrování. Organizace tak dokáže udržet navigaci na webu spolehlivou bez časově náročné ruční kontroly každého záznamu.

Čištění je navrženo jako **kontrolovaný dvoukrokový proces**. Administrátor nejprve spustí analýzu a v přehledné tabulce uvidí každou navrhovanou změnu; teprve poté potvrdí její provedení. Systém při duplicitách zachová původní záznam, při cyklu odstraní krok, který smyčku uzavírá, a řetězec typu `/a → /b → /c` zkrátí na přímější `/a → /c`. Tím se snižuje riziko neúmyslných zásahů a zároveň se návštěvníci i vyhledávače dostanou k cílovému obsahu kratší a spolehlivější cestou.

Analýza respektuje **oddělení jednotlivých domén** a na přání může zahrnout i pravidla bez přiřazené domény. Speciální přesměrování založené na vzorech a pravidla s časovou platností ponechá beze změny. Pokud stejnou doménu spravuje více administrátorů, systém nedovolí souběžné čištění, čímž pomáhá předcházet kolizím. Řešení je tak vhodné i pro rozsáhlé weby s velkým počtem přesměrování a více správci.

**Hlavní benefity:**

- **Nížné riziko nefunkčních odkazů**: Odhalení zastaralých pravidel a cyklů pomáhá návštěvníky spolehlivě přivést na správný obsah.
- **Rychlejší a jednodušší údržba**: Automatická analýza nahrazuje zdlouhavou ruční kontrolu velkého množství přesměrování.
- **Kontrola před provedením změn**: Administrátor vidí přesný návrh úprav a čištění spustí až po jeho ověření a potvrzení.
- **Kratší cesta k obsahu**: Zkrácení řetězců omezuje zbytečné mezikroky pro návštěvníky i internetové vyhledávače.
- **Bezpečná správa více webů**: Přesměrování se vyhodnocují samostatně pro zvolenou doménu a systém chrání před souběžnými zásahy administrátorů.
- **Zachování speciálních pravidel**: Časově řízená a pokročilá přesměrování zůstávají nedotčena, takže automatizace respektuje individuální nastavení projektu.

![Náhled navrhovaného čištění přesměrování](../../redactor/webpages/redirects/redirect-cleaning-analyzed.png)

Podrobná dokumentace: [Čištění přesměrování](../../redactor/webpages/redirects/README.md#čištění-přesměrování)

## Rychlejší správa a vkládání dokumentů

WebJET CMS propojuje **Manažer dokumentů přímo s editorem webových stránek**. Redaktor může při vytváření odkazu procházet složky archivu, vybrat dokument a vložit jeho adresu bez kopírování mezi více okny. Pokud dokument ještě neexistuje, může jej nahrát přímo ve stejném dialogu. Publikování příloh, formulářů, ceníků či výročních zpráv je tak rychlejší a méně náchylné k chybám.

![Manažer dokumentů v dialogu pro vložení odkazu](../../redactor/webpages/working-in-editor/link_dialog-file-archive.png)

Samotný Manažer dokumentů získal **přehlednou stromovou strukturu složek** s možností vytvářet nové složky a filtrovat dokumenty podle zvoleného umístění. Více souborů lze nahrát najednou pouhým přesunutím z počítače (`drag&drop`), přičemž systém zobrazuje průběh každé položky i celého nahrávání. Týmy tak dokážou výrazně efektivněji zpracovat rozsáhlé aktualizace dokumentů bez zdlouhavého opakování stejných kroků.

![Seznam dokumentů se stromovou strukturou](../../redactor/files/file-archive/datatable.png)

U souboru se stejným názvem systém nahrávání pozastaví a nabídne **bezpečné rozhodnutí pro každý soubor nebo pro celou dávku**: přeskočit jej, nahradit aktuální dokument nebo jej uložit jako novou verzi se zachováním předchozí verze v historii. Aktualizace probíhá nad stávajícím záznamem, takže zůstávají zachována jeho metadata a vazby. Povolené typy souborů, cílové složky i oprávnění k zápisu respektují nastavení projektu, díky čemuž je řešení **kontrolované, bezpečné a přizpůsobitelné** potřebám organizace.

![Kontrola duplicit při hromadném nahrávání](../../redactor/files/file-archive/drag-drop-upload-duplicity-dialog.png)

**Hlavní benefity:**

- **Méně kroků při publikování**: Redaktor najde, nahraje a vloží dokument přímo z dialogu odkazu bez přepínání mezi aplikacemi a ručního kopírování URL adresy.
- **Rychlé hromadné aktualizace**: Více dokumentů lze nahrát najednou a společné rozhodnutí použít na celou dávku, což šetří čas při pravidelných výměnách ceníků, tiskopisů nebo produktových materiálů.
- **Kontrola nad duplicitami**: Systém před přepsáním souboru vyžádá rozhodnutí, čímž snižuje riziko nechtěné ztráty nebo vytvoření nepřehledných kopií.
- **Historie a kontinuita dokumentů**: Volba nové verze uchová původní dokument v historii a zároveň zachová stávající metadata a vazby.
- **Přehlednější organizace obsahu**: Strom složek a filtrování zkracují hledání dokumentů i správu rozsáhlých archivů.
- **Bezpečný provoz podle pravidel organizace**: Nahrávání respektuje povolené typy souborů, cílovou složku a přístupová práva uživatele.

Podrobná dokumentace: [Manažer dokumentů](../../redactor/files/file-archive/README.md) | [Vkládání odkazů na soubory](../../redactor/webpages/working-in-editor/README.md#odkazy-na-soubory-a-nahrávání-souborů)

## Headless CMS pro moderní a flexibilní weby

WebJET CMS lze použít v **headless režimu**, ve kterém zůstává centrálním místem pro správu obsahu, ale vzhled a uživatelské rozhraní webu může být vytvořeno v libovolné moderní technologii. Obsah, navigace, novinky a vyhledávání se poskytují přes **API (rozhraní pro propojení systémů)**, díky čemuž zákazník není vázán na jednu prezentační vrstvu ani na jeden způsob tvorby webu.

Jedna instalace WebJET CMS tak může **centrálně spravovat obsah pro více webů a domén**, ačkoli každý z nich používá jiný design nebo technologii, například `Astro, Next.js, Vue` či `React`. Organizace může rychleji spouštět nové portály, mikrostránky nebo digitální služby bez budování samostatné redakční administrace pro každý projekt. Zároveň může nadále využívat stávající aplikace WebJET CMS, například galerii, formuláře nebo správu souhlasů s cookies.

![](../../frontend/headless/home.png)

Řešení přináší také **připravenou ukázkovou aplikaci**, která zkracuje čas a snižuje riziko prvního nasazení. Přenáší SEO data, podporuje náhled nezveřejněného obsahu a zachování uživatelské relace. Přístup lze omezit na povolené domény a IP adresy a požadavky na změnu dat jsou chráněny proti podvržení. Zákazník tak získává **rozšiřitelnou architekturu s kontrolovanou bezpečností**, vhodnou i pro postupnou modernizaci rozsáhlých webů.

![](../../frontend/headless/gallery.png)

**Hlavní benefity:**

- **Svoboda při výběru technologie**: Frontend lze vytvořit v technologii nejvhodnější pro konkrétní projekt bez ztráty komfortní správy obsahu ve WebJET CMS.
- **Jedna administrace pro více webů**: Centrální správa obsahu pro více domén snižuje duplicitu, provozní náklady a nároky na zaškolení redaktorů.
- **Rychlejší uvedení digitálních služeb na trh**: Hotová rozhraní a ukázková aplikace urychlují vývoj i ověření nového řešení.
- **Opětovné využití stávajících funkcí**: Nový web může využít obsah, vyhledávání, novinky, formuláře, galerii i správu cookies ze stávajícího CMS.
- **Bezpečné a kontrolované propojení**: Povolené domény, IP omezení a ochrana požadavků pomáhají chránit obsah i provoz propojených webů.
- **Prostor pro postupnou modernizaci**: Organizace může modernizovat jednotlivé weby vlastním tempem bez potřeby najednou nahradit celý redakční systém.

Podrobná dokumentace: [Headless režim](../../frontend/headless/README.md) | [Ukázková aplikace](../../frontend/headless/example.md) | [Dostupné služby](../../frontend/headless/services.md)

## AI odpověď přímo ve vyhledávání webu

WebJET CMS rozšiřuje vyhledávání o možnost zobrazit **stručnou AI odpověď nad výsledky**. Návštěvník už nemusí proklikávat více stránek, aby se dopátral k základní informaci. Systém nejprve najde relevantní části obsahu a následně z nich vytvoří přehlednou odpověď, která pomáhá rychleji pochopit téma a pokračovat na správný obsah.

Z pohledu zákazníka to přináší **rychlejší doručení informace**, lepší uživatelský zážitek a vyšší pravděpodobnost, že návštěvník na webu zůstane. Funkce je užitečná zejména pro rozsáhlé portály, produktové weby a zákaznické zóny, kde lidé často kladou dotazy přirozeným jazykem. Nová nastavení zároveň umožňují zvolit, zda se použije klasické, sémantické nebo hybridní vyhledávání (kombinace významu otázky a fulltextu), takže výsledky lze přizpůsobit konkrétnímu typu obsahu.

Důležitou výhodou je **kontrola a bezpečnější provoz**. Odpověď se tvoří pouze z indexovaného obsahu webu, přičemž lze nastavit limity kontextu, podobnosti a výběr AI asistenta. Organizace tak získává moderní funkcionalitu, ale s jasnými pravidly nad kvalitou výstupu, náklady a provozním rizikem. Řešení je zároveň **rozšiřitelné** přes konfiguraci a API (rozhraní pro propojení s jinými systémy), což je důležité při firemních a enterprise nasazeních.

![](../../redactor/apps/semantic-search/rag-result.png)

**Hlavní benefity:**

- **Rychlejší cesta k odpovědi**: Návštěvník obdrží podstatu informace hned nad výsledky vyhledávání.
- **Vyšší spokojenost a nižší odchod z webu**: Méně hledání a proklikávání znamená plynulejší uživatelský zážitek.
- **Lepší relevance výsledků**: Hybridní režim spojuje výhody sémantiky a fulltextu podle typu poptávky.
- **Kontrola nad kvalitou a náklady**: Nastavitelné limity kontextu, podobnosti a volba asistenta pomáhají držet odpovědi přesné a efektivně.
- **Rozšiřitelnost pro enterprise projekty**: Funkci lze přizpůsobit konfigurací i propojeními na stávající procesy zákazníka.

Host se na webu penzionu zeptá na pobyt se psem i na parkování. Ve videu uvidíte, jak při jedné otázce obdrží stručnou odpověď a odkazy na obě stránky s podmínkami pobytu.

<div class="video-container">
    <iframe width="790" height="444" src="https://www.youtube.com/embed/KL28HZHyCSQ" title="Ako funguje sémantické vyhľadávanie s AI odpoveďou | WebJET CMS" frameborder="0" allow="accelerometer; autoplay; clipboard-write; encrypted-media; gyroscope; picture-in-picture" allowfullscreen></iframe>
</div>

Podrobná dokumentace: [Sémantické vyhledávání (RAG)](../../redactor/apps/semantic-search/README.md)

## Inteligentní vyhledávání podle významu otázky

WebJET CMS přináší **sémantické vyhledávání**, které nepracuje jen se shodou klíčových slov, ale rozumí i **významu uživatelské poptávky**. Návštěvník tak najde relevantní obsah i tehdy, když nepoužije přesnou formulaci z webu. Výsledkem je přirozenější vyhledávání, které se chová blíže tomu, než lidé reálně kladou otázky.

Čtenáři mohou vyhledávat přímo ve **firemních příručkách v Markdownu** a po zapnutí AI odpovědí získat vysvětlení z nalezených pasáží, aniž by redakce přepisovala příručky do webových stránek.

Pro zákazníka to znamená **vyšší úspěšnost nalezení odpovědi na první pokus**, méně odchodů ze stránky a lepší uživatelský zážitek zejména na obsahově rozsáhlých webech. Funkce je vhodná pro veřejný sektor, korporátní portály, produktové weby i zákaznická centra, kde běžné fulltextové hledání často vrací příliš mnoho nerelevantních výsledků.

Řešení je zároveň **flexibilní a rozšiřitelné**. Lze kombinovat klasické fulltextové a sémantické vyhledávání (hybridní režim), nastavovat citlivost výsledků a přizpůsobit jej infrastruktuře zákazníka včetně oddělené vektorové databáze. V praxi to přináší nižší provozní riziko, lepší škálovatelnost a možnost postupného nasazení bez nutnosti měnit celý web najednou.

**Hlavní benefity:**

- **Relevantnější výsledky pro návštěvníky**: Systém vyhledává podle významu, ne jen podle přesných slov, což zvyšuje šanci, že uživatel rychle najde to, co potřebuje.
- **Vyšší konverze a spokojenost uživatelů**: Méně slepých výsledků a kratší cesta k informací pomáhají snižovat odchody z webu.
- **Konkurenční výhoda moderního AI vyhledávání**: Organizace získává funkci, kterou běžná CMS řešení často nemají v produkční kvalitě.
- **Bezpečné a škálovatelné nasazení**: Podpora samostatné vektorové databáze umožňuje nasazení i v prostředích, kde hlavní databáze není PostgreSQL.
- **Možnost přesného doladění**: Konfigurovatelné parametry umožňují vyvážit přesnost, výkon a náklady podle typu projektu.

![Sémantické vyhledávání - nastavení indexu](../../redactor/apps/semantic-search/index-dialog.png)

Podrobná dokumentace: [Sémantické vyhledávání](../../custom-apps/apps/rag/semantic-search/README.md) | [Správa indexovaných údajů](../../redactor/apps/semantic-search/README.md) | [Vyhledávání v Markdown dokumentaci](../../custom-apps/apps/rag/markdown-search.md)

## Inteligentní formuláře, které se přizpůsobují odpovědím uživatele

WebJET CMS přináší do vícekrokových formulářů **podmíněné zobrazení a podmíněnou povinnost polí**, díky čemuž se formulář umí **dynamicky měnit během vyplňování**. Uživatel vidí pouze ty otázky, které jsou pro jeho situaci relevantní, a systém automaticky určí, která pole musí být vyplněna. V praxi to znamená kratší, srozumitelnější formulář bez zbytečných kroků.

Pro zákazníka to přináší měřitelný obchodní efekt: **vyšší míru dokončení formulářů**, méně chyb při odeslání a kvalitnější data pro další zpracování v obchodě, marketingu či zákaznické podpoře. Když se formulář přizpůsobí uživateli, snižuje se frustrace, zkracuje se čas vyplňování a roste šance, že návštěvník formulář opravdu odešle.

Řešení je zároveň připraveno na dlouhodobý růst projektu. Administrátor umí **pravidla nastavovat přímo v editoru** bez zásahu do kódu a funkcionalita je **rozšiřitelná** i pro specifické procesy zákazníka (například rozdílné logiky pro různé typy poptávek, segmenty klientů nebo interní workflow). Součástí je i ochrana před neplatnými konfiguracemi, takže se snižuje provozní riziko při úpravách formuláře.

**Hlavní benefity:**

- **Přesnější sběr dat**: Podmíněná povinnost polí zajistí, že systém vyžádá pouze údaje, které jsou v konkrétní situaci opravdu potřebné.
- **Lepší uživatelský zážitek**: Dynamické zobrazení zkracuje formulář a činí jej přehlednějším i při složitějších procesech.
- **Rychlé úpravy bez vývoje**: Obchodní nebo marketingové týmy mohou měnit logiku formuláře přímo v administraci.
- **Nížší provozní riziko**: Kontroly závislostí mezi polemi pomáhají předcházet neplatným nastavením a regresím.

![Podmíněné zobrazení polí ve formuláři](../../redactor/apps/multistep-form/tab-visibilityConditions.png)

Soukromá osoba může poslat poptávku bez telefonního čísla. Od firmy si ve stejném formuláři můžete zeptat název i telefon. Ve videu uvidíte nastavení obou pravidel i výsledek na veřejné stránce.

<div class="video-container">
    <iframe width="790" height="444" src="https://www.youtube.com/embed/rsLmwmGuP8k" title="Formulár, ktorý sa prispôsobí odpovediam návštevníka | WebJET CMS" frameborder="0" allow="accelerometer; autoplay; clipboard-write; encrypted-media; gyroscope; picture-in-picture" allowfullscreen></iframe>
</div>

Podrobná dokumentace: [Podmíněné zobrazení/validování položky](../../redactor/apps/multistep-form/README.md#podmíněné-zobrazenívalidování-položky)

## Automatizované testování přístupnosti webových stránek

WebJET CMS zavádí **automatizované testování přístupnosti (accessibility)**, které ověřuje, zda jsou webové stránky a administrační rozhraní přístupné pro **všechny uživatele** — včetně těch se zrakovým, sluchovým, motorickým nebo kognitivním omezením. Systém automaticky kontroluje soulad s mezinárodním standardem **WCAG 2.2** (Web Content Accessibility Guidelines) na úrovních A a AA, což je požadavek legislativy EU i Slovenska pro weby veřejného sektoru a stále více i pro komerční subjekty.

Pro zákazníka to v praxi znamená, že **každá změna na webu může být automaticky zkontrolována** z hlediska přístupnosti ještě před nasazením do provozu. Vývojář tak nemusí manuálně kontrolovat desítky pravidel, protože systém to může dělat za něj automaticky a opakovaně při každé změně.

Testování přístupnosti může být **zabudováno přímo do vývojového procesu**, není to externí audit provedený jednou ročně. To znamená, že problémy se zachycují průběžně a opravují se v momentě vzniku, což je **výrazně levnější a rychlejší** než dodatečná oprava po externím auditu. Systém generuje **přehledné HTML reporty** s detailním popisem každého porušení, což usnadňuje komunikaci mezi vývojovým týmem a zodpovědnými osobami za přístupnost.

**Hlavní benefity:**

- **Soulad s legislativou**: Automatická kontrola zajišťuje, že web splňuje požadavky evropské směrnice o přístupnosti webových sídel (EAA) a slovenské legislativy, čímž zákazník předchází právním rizikům a pokutám.
- **Inkluzivní web pro všechny**: Web je přístupný i pro lidi se zdravotními omezeními, což rozšiřuje potenciální cílovou skupinu a zlepšuje reputaci organizace.
- **Průběžná kontrola namísto jednorázového auditu**: Každá změna je automaticky ověřena, čímž se problémy zachycují okamžitě — oprava v momentě vzniku je řádově levnější než dodatečný audit.
- **Nižší náklady na opravu**: Včasná detekce porušení snižuje náklady na opravu přístupnosti až o 80 % v porovnání s opravami po nasazení do produkce.
- **Přehledné reporty**: Automaticky generované HTML reporty s popisem porušení a jejich závažností zjednodušují prioritu oprav a komunikaci v týmu.
- **Podpora standardu WCAG 2.2**: Kontrola pokrývá nejnovější verzi standardu včetně úrovní A a AA, což zajišťuje aktuálnost i vůči budoucím legislativním požadavkům.

Podrobná dokumentace: [Testování přístupnosti](../../developer/testing/a11y.md)

## AI Skills — inteligentní dovednosti pro rychlejší vývoj a správu CMS

WebJET CMS integruje sadu **AI Skills** — specializovaných dovedností pro umělou inteligenci, které výrazně **zrychlují vývoj, údržbu a rozšiřování** webových projektů. AI Skills fungují přímo ve vývojovém prostředí (VS Code s GitHub Copilot) a dokáží na základě jednoduchého požadavku **automaticky generovat hotový kód, testy, dokumentaci i celé nové moduly** v souladu s konvencemi a strukturou WebJET CMS. Vývojář tak nemusí ručně vytvářet desítky souborů a pamatovat si všechny technické detaily – stačí popsat, co potřebuje, a AI Skills dodají funkční výsledek.

Pro zákazníka to znamená především **výrazně rychlejší dodávku nových funkcí a úprav**. Změny, které dříve trvaly hodiny nebo dny, lze dodat během minut. Stejně důležitá je možnost **rychlého prototypování** - zákazník si může nechat připravit prototyp nového modulu, formuláře nebo administrační stránky téměř okamžitě a rozhodnout se, zda je směr správný, ještě před investicí do plného vývoje. Pokud zákazník disponuje vlastním vývojovým týmem a upravuje si projekt samostatně, může AI Skills **využívat přímo** — systém jej provede celým procesem a zajistí, že výsledek je kompatibilní s architekturou WebJET CMS.

Nasazení AI Skills zároveň zvyšuje **kvalitu a konzistenci** dodávaného kódu. Každá dovednost vynucuje osvědčené postupy, automaticky přidává testy a dodržuje projektové konvence, čímž se snižuje riziko chyb a zjednodušuje budoucí údržba.

**Hlavní benefity:**

- **Rychlejší dodávka**: Nové funkce a úpravy jsou k dispozici ve zlomku původní doby, což zkracuje dobu uvedení na trh.
- **Rychlé prototypování**: Zákazník získá funkční prototyp nového modulu téměř okamžitě a může jej vyhodnotit před schválením plného vývoje.
- **Nižší náklady na vývoj**: Automatizace rutinních úkolů snižuje počet potřebných vývojářských hodin.
- **Vyšší kvalita kódu**: AI Skills dodržují osvědčené postupy, generují testy a kontrolují konzistenci, čímž se snižuje počet chyb.
- **Nezávislost zákazníka**: Zákazníci s vlastním vývojovým týmem mohou AI Skills využívat sami k rozšíření a přizpůsobení svého projektu.
- **Jednoduchost použití**: Stačí popsat požadavek běžným jazykem - AI Skills provedou záměr na hotový, funkční kód.

### Dostupné AI Skills

| Dovednost | Popis |
| ----------- | ------- |
| **Vytvoření aplikace (AppStore)** | Vygeneruje kompletní aplikaci pro editor stránek – Java třídu, šablonu, konfiguraci a registraci do seznamu aplikací. |
| **Vytvoření administrační stránky (DataTable)** | Připraví celý CRUD modul pro administraci - databázovou entitu, REST rozhraní, HTML stránku a automatizované testy. |
| **Automatizované E2E testy (CodeceptJS)** | Napíše end-to-end testy pro prohlížeč, které ověří funkčnost stránek, formulářů a oprávnění. |
| **Revize kódu (Code Review)** | Zkontroluje změny v kódu z hlediska správnosti, bezpečnosti, zpětné kompatibility a dodržování konvencí projektu. |
| **Audit přístupnosti (Accessibility)** | Provede audit webové přístupnosti podle standardu WCAG 2.2 a navrhne opravy pro klávesovou navigaci, kontrast a čtečky obrazovky. |
| **Aktualizace dokumentace** | Automaticky doplní technickou dokumentaci na základě změn v kódu, čímž udržuje dokumentaci vždy aktuální. |
| **Překlad komentářů** | Přeloží komentáře ve zdrojovém kódu z češtiny do angličtiny beze změny funkčnosti, čímž zlepšuje čitelnost pro mezinárodní týmy. |
| **Marketingový obsah** | Na základě dodaných změn vygeneruje podklady pro blog, sociální sítě nebo changelog – ušetří čas marketingovému týmu. |
| **Popis vlastností pro prodej** | Analyzuje technické změny a vytvoří srozumitelný popis z pohledu zákazníka a obchodních výhod. |

## Přihlašování přes OAuth2/Keycloak

WebJET CMS nyní podporuje **přihlašování uživatelů prostřednictvím externích poskytovatelů identity** jako jsou Google, Facebook, GitHub, Okta nebo podnikový Keycloak server. Technicky se jedná o standard **OAuth2/OpenID Connect** — v praxi to znamená, že uživatelé se mohou přihlásit **jedním kliknutím přes účet, který již mají** (například firemní Google účet nebo **podnikový SSO** systém), bez nutnosti pamatovat si další heslo. Administrátor webu si jednoduše nakonfiguruje, které poskytovatele chce povolit, a systém automaticky zobrazí příslušná přihlašovací tlačítka.

Klíčovou výhodou je **automatická synchronizace skupin a práv**. Pokud organizace používá podnikový identity server (např. Keycloak), WebJET CMS dokáže při každém přihlášení automaticky převzít skupiny a role, ve kterých je uživatel zařazen, a **přiřadit mu odpovídající práva** v CMS. To eliminuje potřebu manuální správy oprávnění - když se změní role zaměstnance v podnikovém systému, **změna se automaticky přenese i do WebJET CMS**. Administrátoři jsou nastavováni automaticky na základě členství v definované skupině, což zjednodušuje správu přístupů i ve velkých organizacích.

Řešení je **flexibilní a rozšiřitelné** — zákazník může nakonfigurovat libovolného OAuth2 poskytovatele, nejen předdefinovaných (Google, Facebook, GitHub, Okta). Podporováno je i **současné použití více poskytovatelů** (např. Keycloak pro administrátory a Google pro zákaznickou zónu) a konfiguraci lze zcela přizpůsobit potřebám organizace včetně vlastních atributů pro přihlašovací jméno. Pro zákaznickou zónu i pro administraci lze nastavit různé poskytovatele s různými úrovněmi synchronizace práv.

**Hlavní benefity:**

- **Jednotné přihlášení (SSO)**: Uživatelé se přihlašují účtem, který již znají — žádná další hesla k zapamatování, což zvyšuje bezpečnost i pohodlí.
- **Automatická synchronizace práv**: Skupiny a role jsou stahovány z podnikového identity serveru při každém přihlášení — odpadá manuální správa oprávnění v CMS.
- **Podpora libovolného OAuth2 poskytovatele**: Kromě předdefinovaných (Google, Facebook, GitHub, Okta) je možné nakonfigurovat jakýkoli vlastní OAuth2/OpenID Connect server.
- **Bezpečnost na podnikové úrovni**: Autentifikace probíhá na straně ověřeného poskytovatele — WebJET CMS nikdy neukládá hesla externích služeb, což snižuje bezpečnostní rizika.
- **Oddělená konfigurace pro admin a zákaznickou zónu**: Různí poskytovatelé pro různé části systému umožňují přesné řízení přístupů podle typu uživatele.
- **Nižší provozní náklady**: Centrální správa uživatelů v jednom systému (např. Keycloak) snižuje administrativní zátěž a eliminuje duplicitní správu účtů.
- **Jednoduchá instalace**: Pro populární poskytovatele (Google, Facebook) stačí nastavit dva konfigurační parametry; pro podnikový Keycloak je k dispozici připravená Docker konfigurace.

<div class="video-container">
    <iframe width="560" height="315" src="https://www.youtube.com/embed/q8xs3qDq-G4" title="YouTube video player" frameborder="0" allow="accelerometer; autoplay; clipboard-write; encrypted-media; gyroscope; picture-in-picture" allowfullscreen></iframe>
</div>

Podrobná dokumentace: [OAuth2 Autentifikace](../../install/oauth2/oauth2.md) | [Keycloak - Instalace a konfigurace](../../install/oauth2/keycloak.md)

## Vícekrokové formuláře

WebJET CMS přináší vícekrokové formuláře, které **rozdělují dlouhé formuláře na menší a pro uživatele srozumitelnější části**. Namísto jednoho přeplněného formuláře dostane návštěvník **jasně vedený proces po jednotlivých krocích**, což snižuje pocit zahlcení a pomáhá zvýšit počet úspěšně dokončených odeslání. Tato funkcionalita je vhodná například pro registrace, poptávkové formuláře, náborové formuláře, přihlášky či interní sběrové procesy.

Pro zákazníka je důležité také to, že formulář nemusí zůstat pouze v základním nastavení. Jednotlivé kroky lze pojmenovat, doplnit o úvodní texty a přizpůsobit texty tlačítek podle konkrétní kampaně nebo procesu. Řešení tak spojuje **lepší uživatelský zážitek** s vysokou mírou přizpůsobení bez potřeby připravovat každý formulář nově od začátku.

**Hlavní benefity:**

- **Vyšší úspěšnost odeslání**: Rozdělení formuláře do kroků snižuje bariéru při vyplňování a pomáhá návštěvníky dovést až k odeslání.
- **Lepší uživatelský zážitek**: Formulář působí přehledně, méně stresující a lépe se používá i při větším množství údajů.
- **Vhodné pro různé scénáře**: Řešení lze využít pro obchod, marketing, HR i zákaznické služby beze změny základního principu.
- **Jednoduché přizpůsobení komunikace**: Texty kroků a tlačítek lze upravit podle konkrétního cíle kampaně nebo firemního stylu.

![Vícekrokový formulář](../../redactor/apps/multistep-form/real-form.png)

Podrobná dokumentace: [Vícekrokové formuláře](../../redactor/apps/multistep-form/README.md)

### Flexibilní editor formulářů bez závislosti na programátoru

Součástí řešení je editor, ve kterém může administrátor **formulář průběžně upravovat podle aktuálních potřeb**. Kroky i jednotlivé položky lze přidávat, duplikovat, přesouvat, měnit jejich pořadí a průběžně kontrolovat v náhledu. To výrazně zkracuje čas potřebný pro přípravu nových formulářů a umožňuje rychle reagovat na nové obchodní nebo provozní požadavky.

Velkou výhodou je také vysoká míra variability. U jednotlivých polí lze nastavit **povinnost vyplnění, validační pravidla, předvyplněné hodnoty**, pomocné texty či informační bubliny. Formuláře je navíc možné **personalizovat údaji** o přihlášeném **uživateli** a přizpůsobit i specifickým scénářům zobrazení. Pro zákazníka to znamená nižší závislost na dodavateli a větší schopnost upravovat procesy vlastními silami.

**Hlavní benefity:**

- **Rychlé nasazení změn**: Marketing nebo administrátor umí upravit formulář bez zdlouhavého vývoje a čekání na technický zásah.
- **Přesnější sběr dat**: Povinná pole, pravidla validace a pomocné texty snižují chybovost a zvyšují kvalitu získaných údajů.
- **Personalizace pro vyšší komfort**: Předvyplnění údajů o přihlášeném uživateli zrychluje vyplnění a snižuje počet opuštěných formulářů.
- **Rozšířitelnost do budoucna**: Typy polí a dostupná nastavení lze přizpůsobit podle potřeb konkrétního projektu nebo segmentu.

<div class="video-container">
    <iframe width="560" height="315" src="https://www.youtube.com/embed/XRnwipQ-mH4" title="YouTube video player" frameborder="0" allow="accelerometer; autoplay; clipboard-write; encrypted-media; gyroscope; picture-in-picture" allowfullscreen></iframe>
</div>

Podrobná dokumentace: [Editor vícekrokových formulářů](../../redactor/apps/multistep-form/README.md)

### Statistiky formulářů pro rychlé rozhodování

WebJET CMS doplňuje vícekrokové formuláře o **přehlednou statistickou sekci**, která ukazuje nejen počet odeslaných odpovědí, ale také **průměrný čas vyplňování**, počet dní od vytvoření formuláře a čas poslední odpovědi. Zákazník tak získá **okamžitý obraz o tom, zda formulář funguje**, zda je pro uživatele srozumitelný a zda se na něm vyplatí dále pracovat.

Ještě větší hodnotu přinášejí **grafy odpovědí u jednotlivých otázek**. Organizace si může sama určit, která pole chce sledovat, jaký typ grafu se použije, kolik odpovědí se zobrazí a zda se mají spojit méně časté nebo nevyplněné odpovědi. V praxi to znamená, že marketing, obchod nebo HR tým obdrží vizuální a rychle čitelné podklady bez nutnosti exportovat data do externích nástrojů. Řešení zároveň zůstává flexibilní, protože nastavení statistik lze měnit přímo u položek formuláře.

**Hlavní benefity:**

- **Okamžitý přehled o výkonnosti formuláře**: Základní metriky pomáhají rychle vyhodnotit, zda formulář plní svůj cíl.
- **Lepší rozhodování bez dalších nástrojů**: Grafy odpovědí umožňují činit operativní rozhodnutí přímo v administraci systému.
- **Vyšší kvalita interpretace dat**: Možnost seskupovat odpovědi, zobrazit nezodpovězené položky nebo filtrovat top hodnoty upřesňuje pohled na chování uživatelů.
- **Přizpůsobení podle potřeb**: Typ grafu, barevné schéma i způsob zobrazování lze nastavit podle toho, co potřebuje konkrétní tým sledovat.
![Statistiky formuláře](../../redactor/apps/multistep-form/stat-section.png)

Podrobná dokumentace: [Statistiky vícekrokových formulářů](../../redactor/apps/multistep-form/stat.md)
