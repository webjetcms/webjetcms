# Vyhľadávače (SEO)

Aplikácia Vyhľadávače (SEO) je podporný nástroj pre optimalizáciu stránok pre vyhľadávače. Je dostupný v sekcii Prehľady v ľavom menu ako položka Vyhľadávače.

Sekcia SEO využíva externý filter, ktorý je podrobnejšie opísaný tu [Externý filter](../stat/external-filter.md)

## Prístupy vyhľadávacích robotov

Táto časť zobrazuje štatistiku prístupov vyhľadávacích robotov na web sídlo. Môžete zistiť ich aktivitu a dátum posledného prístupu.

![](seo-admin-page.png)

Obsiahnutá je taktiež tabuľka, ktorej stĺpec **Názov servera** nás po kliknutí presmeruje na detail štatistiky konkrétneho vyhľadávacieho robota.

![](seo-admin-details-page.png)

## Vyhľadávané výrazy

Táto časť zobrazuje štatistiku vyhľadávaných výrazov na vyhľadávačoch pri prechode na vašu stránku. Dáva informáciu aké slová návštevníci hľadajú na vyhľadávačoch a na akú stránku sa k vám na dané slovo dostali.

Bližšie informácie nájdete tu [Vyhľadávače](../stat/README.md#vyhľadávače)

## Správa kľúčových slov

Každý riadok predstavuje jeden výraz. Po kliknutí na **Názov** upravíte výraz a jeho meranie. V stĺpci **Webová stránka** nájdete aktuálny titulok, ID a adresu stránky. Kliknutím na titulok otvoríte editor stránky.

Filter **Webová stránka** porovnáva titulok a adresu každú samostatne. Môžete hľadať časť textu, začiatok, koniec alebo presnú zhodu. Napríklad pri presnej zhode pre `Kontakt` sa nezobrazí stránka `Kontakt Bratislava`. Vyhľadávať môžete aj podľa ID stránky alebo hodnoty **Nepriradená**.

![](seo-management-keywords-page.png)

Pri pridávaní alebo úprave zadajte jeden výraz a vyberte vyhľadávač. Výber stránky je nepovinný.

- **Nepriradená** znamená samostatné kľúčové slovo. Do poľa **Doména** zadajte adresu, pre ktorú chcete merať pozíciu. Môže to byť aj doména konkurencie.
- Pri výbere stránky sa použije jej verejná doména. Rovnaký výraz môžete priradiť rôznym stránkam, na jednej stránke iba raz. V [Kontrole stránky](../../webpages/editor/README.md#kľúčové-frázy) môže redaktor zadať viac fráz naraz. Po uložení sa každá zobrazí v samostatnom riadku.
- **Sledovať pozíciu** zapnite len pri výrazoch, ktorých pozíciu chcete pravidelne zisťovať. Nové frázy z editora majú sledovanie predvolene vypnuté. Vypnutím ostanú zachované doterajšie merania aj možnosť vyhodnotiť výskyty v texte.

S oprávnením k aplikácii **Vyhľadávače** vidíte aj slová priradené k stránkam, ktoré nemôžete upravovať. Rozsah zoznamu, filtrov, štatistík a grafov závisí od [nastavenia domén](../../../frontend/setup/README.md#správa-viacerých-domén).

- Bez oddelenia údajov používajú všetky weby spoločný zoznam kľúčových slov s `domain_id = 1`.
- Vo WebJET Cloud a pri zapnutom oddelení údajov (`enableStaticFilesExternalDir=true`) vidíte kľúčové slová aktuálnej domény.

Staršie záznamy bez autora zostávajú v zozname. Filter **Autor** ponúka iba známych autorov.

Pole **Doména** určuje, ktorú doménu sledujete vo výsledkoch vyhľadávania. Aj keď doň zadáte adresu konkurencie, slovo zostane v zozname webu, v ktorom ste ho vytvorili.

Pri samostatnom výraze môžete zadať názov domény alebo vložiť celú adresu. Pre `www.example.sk`, `www.example.sk/` aj `https://www.example.sk/produkty` sa meria pozícia domény `www.example.sk`. Zadaná hodnota zostane uložená v pôvodnom tvare. Ak z adresy nemožno určiť doménu, meranie sa preskočí.

Pri ukladaní slova s priradenou stránkou musíte mať právo upraviť vybranú stránku. Inak sa zobrazí chyba a zmeny sa neuložia. Platí to aj pri duplikovaní a importe. Ak priradenie odstránite, slovo môžete uložiť samostatne.

Zmeny fráz a ich priradenia platia ihneď po uložení. Pri úprave v tejto aplikácii nevznikne nová verzia stránky ani požiadavka na schválenie. Aktuálny zoznam uvidíte pri ďalšom otvorení editora, aj keď otvoríte staršiu verziu stránky.

Pozície patria ku konkrétnej kombinácii výrazu, meranej domény a vyhľadávača. Ak zmeníte niektorú z týchto hodnôt, pôvodný záznam s meraniami ostane medzi nepriradenými slovami s vypnutým sledovaním. Nový záznam začne bez pozícií. Platí to aj pri priradení slova k stránke na inej doméne. Pri zmene veľkosti písmen alebo odstránení medzier okolo názvu vyhľadávača zostanú merania zachované. Rovnako sa zachovajú, ak výraz s adresou `https://www.example.sk/ponuka` priradíte k stránke na `www.example.sk`. Rozhoduje názov hostiteľa.

Pri presune stránky na inú doménu sa priradenia upravia až po skutočnom presune, napríklad pri schválení alebo zverejnení naplánovanej zmeny. Ak weby používajú spoločný zoznam slov, frázy zostanú pri stránke a meranie pre novú doménu začne odznova. Pri oddelených zoznamoch sa pôvodné merania na novú doménu neprenesú.

Pri premenovaní domény sa zmení meraná doména len pri frázach stránok, ktoré používajú nový názov. Doterajšie pozície zostanú pri pôvodnej doméne. Pri schvaľovaní alebo naplánovaní zmeny priečinka sa frázy upravia až po jej vykonaní. Ak premenujete iba jeden jazykový priečinok, frázy ostatných stránok zostanú dostupné na pôvodnej doméne aj pri zmene jej ID. Samostatné výrazy sa nemenia.

Kým je stránka v koši, meranie jej fráz je pozastavené. Po obnovení stránky zostanú zachované priradenia aj nastavenia sledovania. Pri trvalom vymazaní stránky alebo odstránení frázy sa slová bez meraní vymažú. Slová s meraniami zostanú nepriradené s vypnutým sledovaním. Platí to aj pri trvalom vymazaní celého priečinka a automatickom vyprázdnení koša.

Ak v **Kľúčových slovách** zvolíte **Zmazať** pri výraze s nameranými pozíciami, WebJET vás upozorní, že výraz zostáva v zozname bez priradenej stránky a s vypnutým sledovaním. Platí to aj pri opakovanom pokuse o vymazanie.

![](seo-management-keywords-editor.png)

### Import z Excelu

Export obsahuje v stĺpci **Webová stránka** celú cestu k stránke v stromovej štruktúre. Pri spätnom importe ponechajte cestu aj s úvodzovkami. WebJET priradí výraz k existujúcej stránke v aktuálnej doméne. Ak cestu nenájde alebo jej zodpovedá viac stránok, oznámi chybu v danom riadku. Import kľúčových slov nevytvára stránky.

Ak pridávate výrazy s priradenou stránkou, stĺpec **Doména** môžete vynechať. WebJET prevezme doménu zo stránky. Pri novom výraze bez stránky musíte doménu vyplniť.

Stĺpec **Webová stránka** slúži na priradenie stránky. V ponuke stĺpcov na párovanie záznamov pri aktualizácii alebo importe iba nových záznamov ho preto nenájdete.

Ak chcete hromadne zmeniť len sledovanie, v súbore ponechajte stĺpce **ID** a **Sledovať pozíciu**. Vyberte **Aktualizovať existujúce záznamy** a párovanie podľa **ID**. Každému výrazu zostane pôvodný názov, doména, vyhľadávač, priradená stránka aj história meraní. Rovnaký názov môže mať viac záznamov, preto je na párovanie vhodnejšie ID.

## Štatistika kľúčových slov

Štatistika zobrazuje počet a podiel vyhľadávaní každého výrazu aj rozdelenie podľa vyhľadávačov. Ak máte rovnaký výraz uložený viackrát, napríklad `WebJET` a `webjet` na rôznych stránkach, každé vyhľadávanie sa započíta len raz.

Ak databáza pri vyhľadávaní nerozlišuje diakritiku, v štatistike sa spoja aj zápisy ako `Žltý kôň` a `zlty kon`. Platí to aj pre PostgreSQL. V správe kľúčových slov zostanú oba zápisy aj ich priradenia zachované.

![](seo-stat-keywords-page.png)

Kliknutím na **Názov výrazu** otvoríte detail. Zoznam návštev, súčty aj graf použijú rovnaké obdobie, priečinok, stránku a vyhľadávač ako prehľad. Ak v detaile zmeníte výraz alebo obdobie, ostatné filtre zostanú zachované.

![](seo-stat-keywords-detail-page.png)

## Vývoj pozícií kľúčových slov

Graf zobrazuje vývoj pozície pre zvolený výraz vo vyhľadávači Google, Yahoo alebo Bing. Zahŕňa všetky merania za vybrané obdobie v časovom poradí aj pri viac ako 100 meraniach. **Pozícia domény** označuje prvý výsledok z meranej domény. Môže ním byť aj iná stránka tej istej domény.

V tabuľkách **Kľúčové slová**, **Vývoj pozícií kľúčových slov** aj v detaile znamená pomlčka (–), že pozícia zatiaľ nie je známa alebo sa doména v kontrolovaných výsledkoch nenašla. Dátum takého merania zostane v histórii. Graf preň nezobrazí zápornú pozíciu.

![](seo-positions-page.png)

Obsiahnutá datatabuľka obsahuje stĺpec **Názov**, ktorý nás po kliknutí presmeruje na detail vývoja pozície konkrétneho kľúčového slova.

![](seo-positions-details-page.png)

### Nastavenie merania

Na pravidelné meranie potrebujete naplánovanú úlohu `sk.iway.iwcm.components.seo.SeoManager` a API kľúč zo služby [SerpApi](https://serpapi.com). Úloha spracuje výrazy so zapnutým sledovaním zo všetkých domén bez ohľadu na doménu otvorenú v administrácii. Pre každý výraz odošle samostatný dopyt. Ak v staršom zázname chýba výraz, doména alebo vyhľadávač, úloha ho preskočí a pokračuje ďalším záznamom.

Pri meraní sa v názve vyhľadávača ignorujú veľké písmená a medzery na začiatku a na konci. Napríklad `Google.SK` sa použije rovnako ako `google.sk`.

Pri nedostupnej službe, chybnej odpovedi alebo nepodporovanom vyhľadávači zostane posledná pozícia zachovaná a do histórie nepribudne meranie. Ak vyhľadávanie prebehne úspešne a doména medzi výsledkami chýba, WebJET zaznamená, že sa nenašla.

Ak počas merania zmeníte výraz, doménu alebo vyhľadávač, výsledok pôvodného dopytu sa k zmenenému výrazu nezapíše. Pri oddelených údajoch sa meranie stránok na vnorenej doméne bez vlastného ID preskočí. Meranie ostatných výrazov pokračuje.

Bez API kľúča môžete ďalej spravovať výrazy a kontrolovať obsah. Predvoľby sa uplatnia pri vytvorení záznamu. Ich neskoršia zmena neprepíše existujúce nastavenia.

- `seo.defaultSearchBot` - predvolený vyhľadávač, štandardne `google.sk`.
- `seo.trackNewPageKeywords` - zapne sledovanie nových fráz z editora, štandardne `false`.
- `seo.serpApiKey` - API kľúč zo služby `SerpApi`.
- `seo.serpApiGoogleMaxResult` - maximálny počet záznamov na kontrolu výsledkov (predvolene 10).

### Prechod zo staršej verzie

Pri aktualizácii dostanú existujúce kľúčové slová predvolenú hodnotu `domain_id = 1`. Pri oddelených údajoch ich nájdete v doméne s ID 1, inak v spoločnom zozname.

Slová zostanú bez priradenej webovej stránky a so zapnutým sledovaním. Zachovajú si ID, autora, meranú doménu, vyhľadávač aj históriu pozícií.

## Výskyt kľúčových slov

Táto časť zobrazuje počet výskytov kľúčových slov na webe alebo na vybranej stránke. WebJET spočíta výskyty v titulku a v uloženom texte stránky. Kópiu titulku a ďalšie údaje pridané do indexu vyhľadávania nezapočíta. Ak je výraz v titulku aj v texte, do počtu stránok sa stránka započíta iba raz.

Pri počítaní sa ignoruje veľkosť písmen a diakritika. Fráza sa nájde aj cez tučné písmo a pevnú medzeru. Slová z rôznych odsekov ani z titulku a obsahu sa do jednej frázy nespájajú. Text skrytý priamo v HTML pomocou `hidden`, `aria-hidden="true"` alebo štýlov `display: none` a `visibility: hidden` sa vynechá.

Graf zobrazuje údaje z tabuľky zoradené podľa počtu celých výskytov od najvyššieho. V texte `C, C# a C++` sa výraz `C++` započíta raz. Výraz `mail` v slove `e-mail` nájdete iba v počte výskytov časti slova. Po výbere priečinka alebo stránky sa graf aj tabuľka obnovia spoločne.

![](seo-number-keywords-page.png)

## Analýza stránky

Pri editácii stránky môžete do stránky vložiť aplikáciu SEO. Technicky sa do stránky nevloží, ale zobrazí analýzu kľúčových slov aktuálne zobrazenej web stránky.

Aplikácia analyzuje čitateľnosť textu, používa techniku analýzy `Gunning fog index`. Odhaduje počet rokov vzdelávania potrebný na porozumenie textu. Z praxe:

- 6 znamená vynikajúcu čitateľnosť.
- 8 až 10 sú časopisové a novinové články, poviedky, ľahko čitateľné a pochopiteľné.
- 11 až 14 už dosahujú odbornejšie články. Vedecké práce sa zvyčajne dostávajú na úroveň 15 až 20 a vyžadujú už od čitateľa plnú sústredenosť.
- nad 20 majú len texty, pri ktorých pisateľ celkom ignoruje čitateľa.

V tabuľke sa zobrazuje výskyt definovaných kľúčových slov na aktuálnej stránke. Zoznam môžete upraviť v poli **Kľúčové slová**. Výrazy oddeľte čiarkou a kliknite na **OK**. Analýza preskočí prázdne položky a počíta výrazy doslovne vrátane znakov ako plus alebo zátvorky. V texte `C, C# a C++` sa preto výraz `C++` započíta raz.

Celkový počet vychádza z viditeľného textu. Odkaz s textom **Internet** a adresou `/internet/` sa započíta raz. Fráza **mobilný internet** sa započíta aj pri zvýraznení druhého slova. Slová v dvoch samostatných odsekoch sa do jednej frázy nespoja.

![](seo-app.png)

