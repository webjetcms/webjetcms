# Editácia web stránky

Editor web stránok je univerzálny nástroj na úpravu a tvorbu web stránok. Pri editácii existujúcej web stránky sa vám do hlavného okna editora načíta obsah uloženej web stránky. Pri tvorbe novej stránky je okno editora prázdne a vy môžete začať s písaním jej obsahu.

Ak idete vytvoriť novú web stránku, najprv sa musíte nastaviť do správneho adresára, v ktorom sa má web stránka nachádzať a následne kliknutím na ikonu "Pridať" sa vám zobrazí okno editora.

## Karta obsah

V karte „Obsah“ je možné upravovať obsahovú časť samotnej web stránky. Editácia stránok ponúka štandardné funkcie úpravy obsahu dokumentov podobné funkciám bežne používaných v aplikáciách MS Word a Excel. Väčšina príkazov je prístupná pomocou formátovacích tlačidiel z nástrojovej lišty editora. Kontextové funkcie sú prístupné po kliknutí pravým tlačítkom myši nad príslušným objektom stránky, napr. obrázkom, tabuľkou, označeným blokom textu a pod.

![Otvorená karta Obsah s panelom nástrojov editora](tab-content.png)

Dostupné sú viaceré typy editorov podľa nastavenia skupiny šablón, alebo šablóny (pole Typ editora stránok). Aktuálne sú podporované nasledovné typy editorov:

- Štandardný - editor typu `WYSIWYG`, teda vizuálny editor v ktorom to čo vidíte na obrazovke sa aj uloží. Práca je podobná práci v MS Word, kedy viete jednoducho označiť text, nastaviť tučné písmo, vkladať obrázky atď.
- HTML editor - pri otvorení sa zobrazí HTML kód stránky. Je určený pre špeciálne stránky, ktorých kód by bol pokazený pri editore typu `WYSIWYG`, napr. stránky pre hromadný email, ktoré obsahujú celý HTML kód vrátane hlavičky a pätičky. Kód je v takomto prípade typicky dodaný z externej agentúry a je len vložený do stránky bez potreby jeho zmien.
- Page Builder - režim skladania web stránky z [pripravených blokov](../pagebuilder.md), umožňuje jednoducho bloky upravovať, pridávať, presúvať poradie atď. Je určený na vytváranie komplexných web stránok.

## Kontrola prístupnosti a SEO

Tlačidlo **Kontrola** v hlavičke editora skontroluje aktuálny neuložený náhľad vrátane šablóny a vložených aplikácií. Kontrola stránku neukladá, nepublikuje ani nemení jej obsah. Výsledky neblokujú uloženie pracovnej verzie.

Panel sa otvorí napravo od editora. Stránku môžete ďalej upravovať a výsledky posúvať nezávisle od obsahu.

V okne užšom ako 576 px sa **Kontrola** zobrazí na celej ploche editora. K článku sa vrátite tlačidlom **Zatvoriť** alebo klávesom Escape v zozname výsledkov. Ak z nálezu prejdete priamo na pole, výskyt v článku alebo riadok HTML, editor zobrazí miesto opravy. Opätovným otvorením **Kontroly** sa vrátite k nálezu s rovnakými frázami, filtrom a zbalenými sekciami.

![Výsledky kontroly vedľa upravovanej stránky](review-panel.png)

### Ako čítať výsledky

Kliknutím na farebnú dlaždicu zobrazíte len vybranú skupinu nálezov. Filter zrušíte opätovným kliknutím na tú istú dlaždicu alebo tlačidlom **Zobraziť všetko**. Počty na dlaždiciach platia pre celú stránku aj pri filtrovaní a zbalených sekciách. Filtrovanie nespúšťa novú kontrolu.

Na dlaždici vidíte ikonu, počet a druh nálezov. Keď nad ikonu presuniete kurzor, zobrazí sa názov akcie.

- **Chyby** (Opraviť) zahŕňajú porušenia pravidiel prístupnosti a chyby SEO. Najdôležitejší problém je na prvej karte.
- **Ručné kontroly** (Overiť) zahŕňajú pravidlá prístupnosti, pri ktorých automatická kontrola nedokázala rozhodnúť. Dotknuté prvky skontrolujte ručne.
- **SEO odporúčania** (Vylepšiť) sa týkajú vyhľadávačov a čitateľnosti stránky.

Pri prístupnosti počítame pravidlá. Ak treba podľa rovnakého pravidla overiť dve tlačidlá v menu, na dlaždici vidíte **1 ručná kontrola**. V riadku nálezu vidíte **2 tlačidlá** a v detaile nájdete oba prvky.

Pri SEO počítame jednotlivé nálezy. Napríklad **14 SEO odporúčaní** môže zahŕňať dlhý titulok, chýbajúci meta popis, 1 chýbajúci nadpis H1, 8 odkazov bez adresy v jednom riadku a 3 miesta, kde chýba kľúčová fráza. Pri viacerých hlavných nadpisoch H1 ide o jedno odporúčanie so zoznamom nadpisov v detaile. Ak SEO aj kontrola prístupnosti zistia chýbajúci titulok, započíta sa raz do **Opraviť**.

Kliknutím na nadpis sekciu zbalíte alebo rozbalíte. Kliknutím na názov nálezu otvoríte vysvetlenie a zoznam výskytov. Šípkou doľava v hlavičke alebo klávesom Escape sa vrátite k výsledkom.

V detaile kontroly si najskôr prečítate odporúčanie, čo upraviť alebo overiť. Pod ním nájdete samostatný výsledok.

- Pri **prístupnosti** stav **Nesplnené** označuje potvrdenú chybu. Stav **Na overenie** znamená, že o výsledku musíte rozhodnúť ručne. Číslo vpravo udáva počet dotknutých prvkov. Pod výsledkom nájdete každý prvok s vysvetlením.
- Pri **SEO** vidíte stav **Splnené** alebo **Nesplnené** a nameranú hodnotu alebo vysvetlenie. Pri indexovaní a sledovaní odkazov stav **Na overenie** znamená, že máte posúdiť, či je zákaz zámerný. Ak sa pravidlá v HTTP hlavičkách nepodarilo zistiť, kontrola má stav **Neoverené**.

### Ako nájsť a opraviť problém

V detaile nálezu si prečítajte odporúčanie a vyberte konkrétny výskyt. Aj dva rovnaké odkazy môžu pochádzať z rôznych miest. Ak je na prvej karte viac výskytov, kliknite na **Vybrať výskyt**.

- **Obsah stránky** – v Page Builderi a štandardnom editore kliknite na **Ukázať v obsahu**. Editor krátko zvýrazní vybraný prvok. V bočnom paneli zostane detail otvorený na rovnakom mieste, takže môžete hneď vybrať ďalší výskyt. V HTML editore kliknite napríklad na **Prejsť na riadok 8 v editore**. Otvorí sa karta **Obsah** a editor označí celú otváraciu značku vrátane atribútov aj na viacerých riadkoch. Ak sú na riadku dva rovnaké odkazy, pri tlačidle vidíte aj ich poradie. Pri nejednoznačnom umiestnení použite ukážku kódu.
- **Pole editora** – pri akcii vidíte názov karty a poľa. Napríklad **Upraviť anotáciu** vás presunie na **Perex → Anotácia**. Detail nálezu zostane v bočnom paneli otvorený. Ak chcete pôvodnú anotáciu zachovať a pre vyhľadávače použiť iný text, vyberte **Vytvoriť samostatný SEO popis**.
- **Vložená aplikácia** – ak pri odkaze vidíte **Upraviť vlastnosti aplikácie**, otvoríte nastavenia konkrétnej aplikácie. Napríklad v aplikácii **Odkazy na sociálne siete** môžete opraviť adresu pre Facebook.
- **Šablóna stránky** – pri náleze v hlavičke alebo päte pošlite správcovi názov stránky, nález a technické podrobnosti. Rovnako postupujte, ak miesto úpravy nie je známe alebo úprava nie je dostupná.

Po úprave článku kliknite v hlavičke otvoreného detailu na **Skontrolovať znova**. Tlačidlo zostane dostupné aj pri posúvaní dlhého zoznamu. Kontrola preverí celý neuložený náhľad vrátane kľúčových fráz. Stránku ani frázy neuloží.

V detaile uvidíte nový stav a zostávajúce výskyty. Ak napríklad opravíte jeden z dvoch odkazov bez adresy, zostane druhý odkaz s aktuálnym číslom riadka. Oznam **Problém bol odstránený.** sa vzťahuje iba na uvedený nález. Ak už nemá detail, oznam nájdete nad výsledkami. Nulový počet výskytov frázy v **Prehľade obsahu** znamená, že kontrola frázu v článku nenašla.

Ak sa počas kontroly zmení obsah alebo sa kontrola nepodarí, spustite ju znova. Pri čiastočnom výsledku môžete pracovať s overenou časťou. Tlačidlom **Späť na výsledky** alebo klávesom Escape sa vrátite do zoznamu s pôvodným filtrom a zbalenými sekciami.

Pri kontrole prístupnosti sa riaďte návodom pre daný prvok.

- **Rámec videa nemá názov** – v aplikácii **Video** sa názov rámca nedá zadať. Navrhnite krátky názov, ktorý človeku s čítačkou obrazovky priblíži obsah videa ešte pred prehrávaním. Pošlite ho správcovi spolu s názvom stránky a technickými podrobnosťami.
- **Tlačidlo nemá prístupný názov** – doplňte výstižný text akcie, napríklad **Vyhľadať**. Ak tlačidlu s ikonou nemôžete zadať názov, požiadajte o pomoc správcu.
- **Tlačidlá v menu** – v **Náhľade** vyskúšajte každé uvedené tlačidlo aj klávesnicou. Napríklad po aktivovaní tlačidla **Vyhľadávanie** sa má zobraziť vyhľadávacie pole. Ak sa neotvorí nič alebo sa otvorí iná časť, oznámte správcovi názov tlačidla. Aj pri správnom zobrazení musí správca overiť väzbu pre čítačky obrazovky. Stav zostáva **Na overenie**.

Pre správcu rozbaľte **Technické podrobnosti** kliknutím, klávesom Enter alebo medzerníkom. Názvy a poradie prvkov zodpovedajú zoznamu pod výsledkom. Nájdete tu ukážky HTML, dôvody nálezu a odkaz **Vysvetlenie pravidla**. Pri kontraste sú tu aj nameraný a požadovaný pomer, farby a veľkosť písma, ak ich kontrola dokázala zistiť.

- **HTML náhľadu** označuje riadok vo výslednom HTML celej stránky vrátane šablóny a aplikácií. Kliknutím na číslo riadka otvoríte celý zdrojový kód z poslednej kontroly. Okno zvýrazní riadok aj konkrétnu značku, aby ste rozlíšili napríklad viac odkazov na jednom riadku. Kód môžete kopírovať. Krížikom alebo klávesom Escape sa vrátite k nálezu.
- **HTML obsahu** označuje riadok v neuloženom obsahu editora. Pri chýbajúcom prvku, napríklad nadpise H1, nie je k dispozícii ukážka ani číslo riadka.

V sekcii **SEO odporúčania** kliknite na riadok so šípkou. Otvorí sa detail konkrétneho odporúčania. Pri titulku a meta popise uvidíte aj celú adresu stránky a dostupné možnosti úpravy.

Pod odporúčaniami je **Náhľad vo vyhľadávaní** s doménou, titulkom, meta popisom a ukazovateľmi dĺžky textu. V meta popise sa zobrazuje a počíta iba text bez HTML značiek. Zalomenie riadka (`<br />`) sa nahradí medzerou. Výsledný text môže dopĺňať šablóna. Vyhľadávač môže zobraziť iný text.

Kliknutím na ceruzku alebo na **Doplniť meta popis** otvoríte príslušnú kartu editora. Kurzor sa presunie do pôvodného poľa, ktoré sa krátko zvýrazní modrou farbou. Panel ostane otvorený. Dostupné polia závisia od šablóny a vašich oprávnení.

Ak chybná kanonická adresa pochádza z poľa **Kanonická URL adresa**, kliknite v detaile nálezu na **Upraviť kanonickú adresu**. Na karte **Voliteľné polia** sa zvýrazní pole s pôvodnou hodnotou. Napríklad v adrese `/clovek/#uvod` odstráňte `#uvod` vrátane znaku `#` a kliknite na **Skontrolovať znova**. Ak chcete použiť adresu samotnej stránky, môžete pole nechať prázdne.

Ak pole nemôžete upraviť alebo nie je jasné, odkiaľ adresa pochádza, tlačidlo sa nezobrazí. V detaile nálezu nájdete ukážku z **HTML náhľadu**, ktorú môžete poslať správcovi stránky.

### Kľúčové frázy

V spodnej časti panela otvorte **Kľúčové frázy**. Napíšte alebo vložte celý zoznam oddelený čiarkami, napríklad `nevidiaci, čítačka obrazovky, hlasový výstup`. Na tlačidle **Kľúčové frázy (3)** vidíte počet rôznych platných fráz. Ak chcete niektorú odobrať, vymažte ju z poľa.

Každá fráza môže mať najviac 100 znakov a musí obsahovať aspoň jedno písmeno alebo číslicu. Prázdne položky, nadbytočné medzery a opakovania sa vynechajú. Ak pole necháte prázdne, panel vynechá kontroly aj prehľad fráz. Ostatné kontroly prebehnú ako zvyčajne.

Pri písaní sa pod poľom zobrazí prvá chyba. Číslo frázy zodpovedá jej poradiu v poli vrátane prázdnych a opakovaných položiek. Napríklad v zozname `prvá, , PRVÁ, !!!` je chybná štvrtá položka. Môžete ju nahradiť aj číslom `2026`. Pri príliš dlhej fráze uvidíte jej dĺžku aj povolený limit.

Ak spustíte kontrolu alebo skúsite stránku uložiť, editor označí chybnú frázu a ostatný text ponechá. Po oprave sa zobrazí prípadná ďalšia chyba. Kým neopravíte všetky frázy, kontrola ani uloženie neprebehnú. Samotné nálezy prístupnosti a SEO uloženiu stránky nebránia.

Stlačením **Enter** v poli alebo kliknutím na **Skontrolovať znova** skontrolujete rozpracovaný náhľad bez uloženia. Kontrola posudzuje titulok, meta popis, hlavné nadpisy H1 a prvý neprázdny odsek. Pre každé zo štyroch miest stačí jedna z vašich fráz. V titulku môže uspieť iná fráza ako v úvode. V detaile každej kontroly vidíte všetky zadané frázy. Zelená fajka označuje frázy nájdené na danom mieste. Zoznam zostane v bočnom paneli aj počas úpravy textu. Ak sa tá istá fráza opakuje, počíta sa raz. Ak na danom mieste chýbajú všetky frázy, pribudne jedno odporúčanie do **Vylepšiť**.

Hľadajú sa celé slová za sebou v zadanom poradí bez ohľadu na veľké písmená a diakritiku. Tučné písmo uprostred frázy neprekáža. Slová z rôznych odsekov sa nespájajú.

Interpunkcia je súčasťou frázy. V texte `C, C# a C++` sa pri hľadaní `C++` zvýrazní iba posledný výraz. Slová so spojovníkom sa počítajú ako celok, takže `mail` sa v `e-mail` nenájde. Počet výskytov v paneli sa vzťahuje na hlavný obsah náhľadu. [Výskyt kľúčových slov](../../apps/seo/README.md#výskyt-kľúčových-slov) zahŕňa aj titulok uloženej stránky.

Stránka má jeden zoznam fráz pre všetky verzie. Po uložení sa frázy zobrazia vzostupne podľa ID kľúčového slova. Zmena poradia v poli preto neovplyvní poradie uložených fráz. Keď kliknete na **Uložiť**, zmena sa hneď prejaví aj v [Kľúčových slovách](../../apps/seo/README.md#správa-kľúčových-slov). Platí to aj pri uložení pracovnej verzie, odoslaní na schválenie alebo naplánovaní zmeny. Schválenie, zamietnutie, zrušenie plánu ani obnovenie staršej verzie stránky nevráti staršie frázy.

Ak počas ukladania pracovnej verzie dopíšete ďalšie frázy, zostanú v otvorenom poli. Uložia sa pri ďalšom kliknutí na **Uložiť**. Aj keď otvoríte verziu spred presunu stránky na inú doménu, panel zobrazí aktuálne frázy stránky na jej terajšej doméne.

Ak web používa oddelené údaje domén a vnorená doména nemá vlastné ID, editor otvorí stránku bez načítania fráz. Obsah stránky môžete naďalej upravovať.

Presunom stránky do koša sa meranie pozícií pozastaví. Po obnovení stránky nájdete v paneli rovnaké frázy. Až pri trvalom vymazaní stránky sa priradenia zrušia. Doterajšie merania zostanú dostupné v aplikácii **Vyhľadávače**.

Vyprázdnením poľa a uložením odoberiete priradenia tejto stránky. **Zrušiť** zahodí neuložené zmeny. Frázy sa nepridávajú do textu ani do meta značiek stránky. Kontrola nevyžaduje prístup k službe SerpApi.

Po zmene obsahu, nastavení alebo frázy panel upozorní na neaktuálne výsledky. Kliknite na **Skontrolovať znova**. Panel zachová filter aj zbalené sekcie. Ak časť kontroly zlyhá, panel označí neoverené výsledky. Panel zatvoríte krížikom, opätovným kliknutím na **Kontrola** alebo klávesom Escape v zozname výsledkov.

### Prehľad obsahu

V spodnej časti výsledkov nájdete štatistiky posledného náhľadu. Kliknutím na riadok so šípkou zobrazíte odporúčanie, súhrn so stavom **Informácia** a jednotlivé výskyty v poradí, v akom sú na stránke.

- **Interné odkazy** a **Externé odkazy** zobrazia text a cieľovú adresu každého odkazu. Aj opakovaný odkaz má vlastný riadok. Interné odkazy smerujú na rovnakú doménu ako kontrolovaná stránka bez ohľadu na protokol (HTTP alebo HTTPS) a port. Odkazy na inú subdoménu sú externé. Kontrola neoveruje dostupnosť cieľov.
- **Obrázky s atribútom alt** zobrazia miniatúry, názvy súborov a alternatívne texty všetkých obrázkov. Panel rozlíši chýbajúci atribút od prázdneho `alt=""`, ktorý sa používa pri dekoratívnych obrázkoch. Prázdny atribút sa započíta ako prítomný.
- **Kľúčové frázy** uvádzajú počet rôznych zadaných fráz. Otvorte ich a pri každej uvidíte, či sa našla v titulku, meta popise, H1 a úvode. **Výskyty v hlavnom obsahu** počítajú každé použitie v článku. Nadpis a úvod sú už v tomto počte zahrnuté. Ak je napríklad fráza `čítačka obrazovky` dvakrát v meta popise a nikde inde, pri meta popise uvidíte **áno** a v hlavnom obsahu **0**. Frázu s výskytmi rozbaľte kliknutím alebo klávesom **Enter**. Vo vizuálnom editore pri druhom úryvku zvoľte **Ukázať v obsahu** a editor dočasne zvýrazní len druhú zhodu, aj keď sú obe v jednom odseku.
- **Vety nad 25 slov** zobrazia celé vety s počtom slov. Kontrola posudzuje každý odsek, nadpis a položku zoznamu samostatne. Počet je orientačný.

Kliknutím na číslo riadka náhľadu otvoríte zdrojový kód celej stránky. V HTML editore môžete prejsť priamo na značku odkazu alebo obrázka v neuloženom článku. Pri fráze alebo dlhej vete tlačidlo **Značka bloku v editore** označí začiatok bloku, napríklad značku `<p>`. Samotný text v ňom ostane neoznačený.

Vo vizuálnych editoroch tlačidlo **Ukázať v obsahu** zvýrazní odkaz, obrázok alebo blok s danou vetou. Zoznam zostane otvorený, takže môžete pokračovať ďalším výskytom. Pri prvkoch zo šablóny alebo aplikácie panel uvedie ich pôvod.

Počet slov a nulové počty výskytov sú iba informatívne.

### Čo kontrola zahŕňa

**Prístupnosť** používa automatické testy axe-core pre WCAG 2.2 úrovne A a AA. Ani výsledok bez zistených porušení nepotvrdzuje úplný súlad s WCAG. Ovládanie klávesnicou, vhodnosť popisov, poradie čítania a titulky médií overte ručne.

**SEO** kontroluje titulok, meta popis, nadpisy, kanonickú URL, direktívy indexovania v meta značkách a HTTP hlavičkách, prázdne odkazy, neexistujúce kotvy a syntax JSON-LD. V prehľade obsahu nájdete aj počet slov, obrázkov a odkazov.

V hlavnom obsahu stránky odporúčame jeden jasný nadpis **H1**, ktorý vystihuje tému stránky. Ak chýba, overte, či ho vytvára šablóna. Ak ho dopĺňate v editore, vyberte formát **Nadpis 1**. Pre názvy hlavných sekcií použite **Nadpis 2**.

Kontrola počíta iba nadpisy **H1 s čitateľným textom**. Pri počítaní nadpisov aj hľadaní fráz vynechá časti skryté pomocou `hidden`, `aria-hidden="true"` alebo štýlov `display: none` a `visibility: hidden` priamo v HTML. Ak je skrytá len časť nadpisu, zvyšný text sa počíta. Pri náleze **Prázdny nadpis H1** otvorte detail a doplňte text do označeného nadpisu. Ak už máte iný H1 s textom, prázdny nadpis odstráňte.

Kontrola v prehliadači vyhodnocuje HTML, ktoré server vygeneroval zo šablóny, obsahu stránky a vložených aplikácií. Počas kontroly sa JavaScript stránky nespúšťa. Obsah doplnený skriptmi a stavy po interakcii, napríklad otvorené menu, overte samostatne.

Kontrola sa týka iba aktuálnej stránky. Neoveruje dostupnosť cieľov odkazov, súbor `robots.txt`, sitemapu ani výkon stránky. Text stránky sa neposiela externej službe na kontrolu SEO alebo WCAG.

## Karta základné

Najdôležitejším parametrom každej web stránky je jej titulok (nadpis). Titulok sa zadáva do textového poľa v karte Základné. Pokiaľ vytvárate novú web stránku v prázdnom priečinku, tak si systém automaticky preberie titulok z názvu tohto priečinka. V opačnom prípade je tam pri vytvorení novej web stránky text "Nová web stránka", ktorý samozrejme musíte zmeniť na zmysluplný názov definujúci obsah web stránky. Titulok sa zadáva normálne s diakritikou aj medzerami ako obyčajný text.

Hlavná stránka priečinka má štandardne synchronizovaný [názov web stránky s názvom priečinku](../group.md#synchronizácia-názvu-priečinka-a-web-stránky).

![](tab-basic.png)

Každá stránka, ktorá má byť verejne zobraziteľná na web sídle musí mať zadané „Áno“ v časti  **Zobrazovať**. Pokiaľ nemá takéto nastavenie, je pre návštevníka nedostupná. Dostupná bude len pre prihláseného administrátora, aby počas tvorby web stránky videl ako bude skutočne vyzerať.

### Presmerovanie

Do poľa **URL adresa, na ktorú chcete web stránku presmerovať** môžete zadať cestu, napríklad `/xiaomi`, alebo úplnú URL adresu. Presmerovanie zrušíte vyprázdnením poľa a uložením stránky.

Prihlásenému administrátorovi sa presmerovanie neukladá do cache prehliadača, aby mohol ihneď overiť jeho zmenu alebo zrušenie. Staršie presmerovanie, ktoré si prehliadač už zapamätal, môže vyžadovať vymazanie cache. Bežným návštevníkom sa presmerovanie na cestu odosiela ako trvalé presmerovanie `301`, ktoré si prehliadač môže uložiť.

Vypnutá možnosť **Zobrazovať** neuchováva zmazané presmerovanie. Takáto stránka je pre bežného návštevníka nedostupná; prihlásený administrátor ju môže otvoriť a overiť aj jej presmerovanie.

### Zaradenie v stromovej štruktúre

Web stránku môžete uložiť do **viacerých priečinkov**, ktorých zoznam je v sekcii Zaradenie v stromovej štruktúre. Hlavný priečinok je označený ako Nadradený priečinok, dodatočné sú v časti Kópia web stránky v. Technicky vzniknú kópie web stránky vo všetkých zvolených priečinkoch. Pri uložení ľubovoľnej stránky sa skopírujú všetky údaje do ostatných kópií web stránky okrem:

- URL adresa - stránke a jej kópiám je možné URL adresu v prípade potreby modifikovať (ak nie je zvolená možnosť Automaticky generovať URL adresu z názvu položky v menu)
- Poradie usporiadania - v prípade potreby môžete kópii stránky nastaviť vhodné poradie usporiadania

Na pridanie kópie do ďalšieho priečinka potrebujete právo **Pridať stránku** a oprávnenie upravovať stránky v cieľovom priečinku. Platí to v editore aj v AI čete. Novú kópiu nemôžete vytvoriť v koši ani v jeho podpriečinkoch. Ak upravíte iba obsah stránky, WebJET aktualizuje existujúce kópie mimo koša aj bez práva **Pridať stránku**.

Ak **vymažete kópiu web stránky**, presunie sa do koša. V editore originálu sa v poli **Kópia web stránky v** zobrazí jej umiestnenie v koši. Pri uložení, schválení ani plánovanom publikovaní originálu WebJET nezmení obsah ani viditeľnosť kópie v koši. Prepojenie zostane zachované, takže po [obnovení z koša](../recover.md) sa kópia pri ďalšej aktualizácii opäť zosynchronizuje s originálom.

Ďalšiu kópiu môžete pridať aj do priečinka, z ktorého ste pôvodnú kópiu vymazali. Po trvalom vymazaní kópie z koša sa jej prepojenie s originálom odstráni.

V prípade, ak **vymažete originálnu web stránku** z nadradeného priečinka, tá sa presunie do koša bez toho, aby to ovplyvnilo už existujúce kópie tejto stránky. Upozorňujeme ale, že pri editácii stránky bude mať vypnutý atribút Zobrazovať, ktorý samozrejme môžete znova zapnúť pre zobrazovanie stránok. Po permanentnom **vymazaní originálnej** web stránky z koša sa **permanentne vymažú všetky jej kópie**. To znamená, že tieto kópie už nebudú naďalej dostupné (ani v koši) a nebudú sa dať obnoviť.

### URL adresa

V poli URL adresa nastavujete adresu web stránky na internete (časť za doménovým menom), napr. ```/produkty/webjet-cms/funkcie.html```.

Pole sa **pri uložení novej web stránky automaticky vyplní** podľa URL adresy priečinku a poľa Názov položky v menu, nemusíte ho manuálne vypĺňať.

Ak ručne zadaná URL adresa alebo zdedená koncovka obsahuje medzery alebo diakritiku, editor pri uložení nahradí medzery pomlčkami, odstráni diakritiku a prevedie adresu na malé písmená. Napríklad z `/Novinky/Nová správa.html` vznikne `/novinky/nova-sprava.html`.

Z pohľadu optimalizácie pre vyhľadávače by URL adresa stránky mala obsahovať kľúčové slová. Tie ale musia byť ideálne aj v titulku stránky, nadpisoch a v texte stránky.

Ak URL adresu stránky zmeníte, automaticky sa vytvorí presmerovanie v aplikácii Presmerovania ciest. Ak iná stránka odkazuje na pôvodnú URL adresu bude presmerovaná na novú adresu stránky.

#### Automaticky generovať URL adresu z názvu položky v menu

Pri zvolení tejto možnosti sa bude URL adresa stránky automaticky meniť:

- pri zmene hodnoty poľa Názov položky v menu
- pri zmene hodnoty poľa URL adresa priečinku, v ktorom sa web stránka nachádza ale aj rodičovských priečinkov
- pri presune web stránky do iného priečinku

Pri zmene URL adresy stránky sa automaticky vytvorí presmerovanie v aplikácii Presmerovania ciest zo starej URL adresy na novú.

![](../virtual-path-title.png)

#### Zdediť začiatok URL adresy z adresára

Pri tejto voľbe môžete zadať koncovú URL web stránky, pričom jej začiatok sa prevezme z rodičovských adresárov. Je to vhodné, ak potrebujete aby stránka mala vždy rovnaké koncové URL, napríklad ```404.html``` alebo ```cta.html```.

Hodnota URL adresy sa bude meniť pri:

- pri zmene hodnoty poľa URL adresa priečinku, v ktorom sa web stránka nachádza ale aj rodičovských priečinkov
- pri presune web stránky do iného priečinku

pričom ako je napísané vyššie koncová časť sa preberie podľa zadanej hodnoty.

Ak je adresa obsadená, editor uloží pridelenú koncovku, napríklad `sprava-2.html`. Stránka ju použije aj po presune do iného priečinka.

Pri zmene URL adresy stránky sa automaticky vytvorí presmerovanie v aplikácii Presmerovania ciest zo starej URL adresy na novú.

![](../virtual-path-inherit.png)

### Poznámka redaktora

V karte Základne je pole Poznámka redaktora. Zadaný text sa zobrazí v hornej časti editora ako upozornenie pre všetkých redaktorov/administrátorov pri editácii danej web stránky. Jedná sa o interný atribút, ktorý sa nezobrazuje vo verejnej časti web sídla. Poznámka sa neukladá do histórie stránky, je vždy aktualizovaná zadanou/aktuálnou hodnotou.

Umožňuje zobrazovať informácie ako: **Upozornenie: na stránku vedie odkaz z VOP, nikdy nemeňte adresu stránky**.

## Správa viacerých domén

Ak je WebJET [nastavený na správu viacerých domén](../../../frontend/setup/README.md#správa-viacerých-domén) tak v karte Základne sa pre priečinky v koreňovom priečinku zobrazuje pole Doména.

### Vytvorenie novej domény

Ak potrebujete vytvoriť novú doménu postupujte nasledovne:

- Kliknite na ikonu pre pridanie nového priečinka
- Zadajte potrebné údaje ako Názov priečinku atď.
- Zmeňte Nadradený priečinok na Koreňový priečinok.
- Po nastavení na koreňový priečinok sa zobrazí pole Doména, zadajte doménové meno.
- Uložte priečinok kliknutím na tlačidlo Pridať.

Priečinok sa vytvorí a vo WebJET CMS vznikne nová doména a automaticky sa na ňu prepne zoznam web stránok. Dostupné domény sa zobrazujú v hlavičke administrácie vo výberovom poli domén. Môžete sa na medzi nimi prepínať cez toto výberové pole.

![](../../webpages/domain-select.png)

Poznámka: okrem pridania domény vo WebJET CMS je potrebné jej nastavenie na aplikačnom serveri. Aplikačný server spravuje len domény, ktoré pozná. Ak používate Tomcat môže správca servera v `conf/server.xml` nastaviť `defaultHost="domena.sk"` na elemente `<Engine` pre smerovanie všetkých domén na `domena.sk`, alebo musí implicitne definovať domény pomocou `<Alias>www.domena.sk</Alias>` pre príslušné `<Host` elementy. Samozrejme odporúčame aj vytvoriť httpS certifikáty pre jednotlivé domény.

### Premenovanie domény

Premenovanie domény vykonáte v editačnom okne priečinka. V poli doména zadajte novú hodnotu a zvoľte možnosť **Zmeniť presmerovania domény, konfiguračné premenné a prekladové texty s prefixom domény**. Pri zaškrtnutí tejto možnosti sa vykonajú zmeny:

- Zadaná doména sa nastaví aj všetkým podpriečinkom.
- Ak je doménový priečinok `System` priamo v koreni a cieľová doména ešte nemá vlastný `System`, zmení sa doména aj jemu. Ak je pod jazykovým priečinkom, prejde na novú doménu spolu s touto jazykovou vetvou.
- Zmení sa doména zo starej hodnoty na novú v presmerovani ciest, konfiguračných premenných a prekladových textoch.

Ak má web samostatné koreňové priečinky pre viaceré jazyky, zapnite **Zmeniť doménu vo všetkých priečinkoch pôvodnej domény**. Stačí uložiť jeden koreňový priečinok. Doména sa zmení aj ostatným priečinkom pôvodnej domény a ich stránkam. Priečinok `System` zostane na svojom mieste aj s pôvodnými stránkami. Presmerovania a nastavenia domény sa zmenia len vtedy, ak zapnete aj voľbu pre presmerovania.

Ak web používa externý adresár pre statické súbory, pri hromadnom premenovaní sa presunie aj s obrázkami a súbormi na stiahnutie bez ohľadu na voľbu pre presmerovania. Ak už obe domény majú vlastné adresáre, editor zmenu odmietne, aby sa ich obsah nezmiešal.

Na hromadnú zmenu potrebujete oprávnenie `multiDomain` a právo upravovať všetky dotknuté priečinky bez ďalšieho schvaľovania. Ochrana priečinka `System` pred priamou úpravou nebráni hromadnému premenovaniu domény. Ak cieľová aj pôvodná doména majú vlastný priečinok `System`, editor zmenu odmietne a obsah oboch priečinkov zostane zachovaný.

Ak by naplánovaná zmena alebo zmena čakajúca na schválenie neskôr obnovila pôvodnú doménu, editor zobrazí ID priečinka. Po vyriešení tejto zmeny môžete doménu premenovať.

## Karta Šablóna

Každá webová stránka musí mať dizajnovú šablónu. Nová stránka preberá predvolenú šablónu, ktorú administrátor nastavil pre daný priečinok.

**Po zmene šablóny stránku uložte a znova otvorte v editore.** Až pri opätovnom otvorení editor načíta CSS súbory a [voliteľné polia](#karta-voliteľné-polia) podľa novej šablóny. Zmeniť sa môže aj [typ editora](#karta-obsah). Ak ste zmenu uložili ako [pracovnú verziu](#uložiť-pracovnú-verziu), otvorte ju na karte **História**.

Ak pri ukladaní WebJET vyžaduje vyplnenie poľa, ktoré na karte **Voliteľné polia** nevidíte, požiadajte administrátora, aby ho sprístupnil aj pre pôvodnú šablónu.

V poliach môžete v prípade potreby zmeniť hlavičku/pätičku/menu a voľné objekty vo vybranej šablóne (ak napr. potrebujete mať na stránke inú pätičku, alebo špecifické menu).

![](../editor-templates-tab.png)

Pole pre výber šablóny obsahuje ikonu ceruzky, kliknutím na ňu sa otvorí dialógové okno s editáciou šablóny (ak napr. potrebujete upraviť nejaké jej vlastnosti). Kliknutím na ikonu + môžete vytvoriť novú šablónu.

Pri poliach hlavička/pätička/menu/voľný objekt pri výbere konkrétnej stránky sa zobrazí ikona ceruzky pre možnosť úpravy zvolenej stránky. Môžete tak jednoducho upraviť napr. hlavičku priamo počas editácie web stránky.

## Karta navigácia

V karte Navigácia je možné upravovať ďalšie možnosti zobrazovania stránky v stromových štruktúrach (zobrazenie stránky v menu, navigačnej lište alebo mape stránky). Zobrazenie je možné rozlíšiť podľa prihlásenia používateľa.

Pole Poradie usporiadania určuje poradie stránky v menu a v mape stránok. Čim je číslo vyššie tým nižšie bude stránka umiestnená.

![](tab-menu.png)

## Karta prístup

V časti „Prístup“ je možné pre danú stránku spravovať kto a za akých podmienok môže k stránke pristupovať. Ak je stránka určená pre aplikáciu hromadný email je možné definovať aj zaradenie do email skupiny (typu newsletra).

![](tab-access.png)

## Karta perex

V karte Perex môžete nastaviť platnosť zobrazenia stránky, alebo nastaviť jej oneskorené zverejnenie alebo zmenu. Viete stránke priradiť aj vhodné značky na jej kategorizovanie.

![](tab-perex.png)

Polia **Dátum začiatku**, **Dátum konca** a **Dátum konania** sa zvyčajne používajú len pri novinkách, tlačových správach, udalostiach a konferenciách. Pole **Dátum začiatku** a **Dátum konca** majú však aj špeciálnu funkciu v prípade, ak chcete načasovať publikovanie alebo zrušenie stránky od istého časového okamihu v budúcnosti. Táto funkcia je aktivovaná po zaškrtnutí políčka **Naplánovať zmenu stránky po tomto dátume**, resp. **Odverejniť stránku po tomto dátume**. Hodnotu polí **Dátum začiatku** a **Dátum konca** je nutné vyplniť pre všetky udalosti a konferencie v kalendári udalostí. Pre novinky stačí zadať dátum začiatku.

Perex (Anotácia) obsahuje stručný popis, čoho sa stránka týka. Nemal by byť dlhší ako cca 160 znakov. Perex sa používa hlavne pri písaní noviniek, tlačových správ, udalostí a konferencií, kde predstavuje krátky popis k článku, ktorý je zobrazený v zozname správ.

Obrázok môžete zadefinovať cez ikonku, ktorá sa nachádza za políčkom **Obrázok**.

### Publikovanie web stránky

Pri zapnutej funkcii `plannedPublishingEnabled` môžete pripraviť [plánovanú verziu aj s chránenými obrázkami, súbormi a médiami](../planned-publishing.md), nezávisle od živej stránky a bežnej pracovnej verzie.

Ak ste si načasovali publikovanie web stránky a chcete byť o tomto publikovaní ako **autor stránky** informovaný, stačí nastaviť konfiguračnú premennú ```webpagesNotifyAutorOnPublish```. Prednastavená hodnota je **true**, čiže vždy po publikovaní novej verzie web stránky sa jej autorovi odošle nasledujúci informačný email.

![](publish-email-notification.png)

Koniec emailu obsahuje odkaz na stránku, kde môžete skontrolovať novú verziu stránky. Ak si tieto informačné emaily neželáte, musíte nastaviť hodnotu konfiguračnej premennej ```webpagesNotifyAutorOnPublish``` na **false**.

Tato akcia sa [Audituje](../../../sysadmin/audit/README.md) kde typ auditu je ```SAVEDOC``` a opis auditovanej akcie obsahuje informáciu ```publishStatus: Webpage was published```, vďaka čomu viete akcie publikovania jednoducho nájsť.

![](publish-audit-logs.png)

## Karta média

V karte Média viete spravovať dokumenty a súbory súvisiace s danou stránkou. Viac informácii v [sekcii Média](../media.md).

![](../media.png)

Kliknutím na tlačidlo „pridať“ sa vám zobrazí formulár na pridanie odkazu.

V poli „Linka“ si volíte, kam má daný odkaz smerovať. Pri Dokumentoch na stiahnutie si tlačidlom Vybrať zvolíte dokument, pri Súvisiacich odkazoch konkrétnu Web stránku.

Názov predstavuje text, ktorý bude zobrazený na web stránke. Preto by mal byť zadefinovaný ako normálny text (s diakritikou a medzerami).

V poli Náhľadový obrázok je možné odkazu nastaviť vhodný náhľadový obrázok, ak to aplikácia média vložená v stránke/šablóne používa.

Usporiadanie definuje poradie odkazov. Médiá priradené do rôznych skupín sa navzájom neovplyvňujú. Čísla poradia môžu byť aj rovnaké, v takom prípade zoradí systém odkazy podľa abecedy.

!>**Upozornenie:** novo pridané médium sa na web stránke začne zobrazovať až po uložení web stránky. Viete tak v prípade potreby časovať pridanie média spolu s web stránkou, ak stránke nastavíte oneskorené publikovanie.

## Karta voliteľné polia

V karte Voliteľné polia je možné web stránke a adresáru nastavovať voliteľné atribúty (hodnoty, texty) podľa vašej potreby. Hodnoty je následne možné preniesť a použiť v šablóne stránky. Typy (text, číslo, výberové pole, výber súboru...) a názvy polí je možné nastaviť podľa potreby, viac informácií je v sekcii [Voliteľné polia](../../../frontend/webpages/customfields/README.md).

![](../../../frontend/webpages/customfields/webpages.png)

## Karta história

V karte História sa zobrazujú publikované historické verzie web stránky a aktuálne rozpracované (ešte nepublikované) verzie. Pri publikovaní rozpracovanej verzie sa z histórie zmažú dočasné/pracovné verzie stránky, v histórii sa ponechajú len publikované verzie.

V prípade schvaľovania/zamietnutia stránky sa zobrazuje aj meno používateľa, ktorý danú verziu schválil, alebo zamietol.

Viac informácii je v sekcii [História](../history.md).

![](../history.png)

## Uložiť pracovnú verziu

Ak je história stránok vypnutá (`editorDisableHistory=true`), pri úprave existujúcej stránky sa voľba **Uložiť pracovnú verziu** nezobrazí. Zmeny sa uložia priamo a pri dostupnej stránke ich návštevníci hneď uvidia. Zmeny vyžadujúce schválenie alebo odložené publikovanie potrebujú zapnutú históriu.

Po zvolení možnosti Uložiť pracovnú verziu pred kliknutím na tlačidlo Uložiť sa upravená web stránka uloží ako pracovná verzia do histórie. Nebude dostupná pre návštevníkov web sídla.

Umožní vám to aj niekoľko dní pripravovať novú verziu textu web stránky bez dopadu na aktuálne zverejnenú verziu pre návštevníkov. Po uložení pracovnej verzie a znova otvorení editora web stránok sa zobrazí hlásenie, že existuje rozpracovaná verzia stránky. Prejdite do karty História, označte riadok v tabuľke s verziou, ktorú chcete do editora otvoriť (typicky najnovšia verzia na vrchu) a kliknite na žltú ikonu Edituj stránku.

Po každom uložení pracovnej verzie sa táto ponechá v karte História, budete tam teda mať viacero záznamov. Kvôli efektivite ale po kliknutí na Uložiť bez zvolenej možnosti Uložiť pracovnú verziu (čiže pri vypublikovaní pre návštevníkov web sídla) sa zmažú všetky vaše pracovné verzie web stránky.

Zároveň pri uložení pracovnej verzie sa nezatvorí okno editora, môžete tak pokračovať v práci.

![](../save-work-version.png)

## Náhľad stránky

Kliknutím na tlačidlo ```Náhľad``` v pätičke okna editora sa otvorí nová karta v prehliadači s náhľadom kompletnej stránky bez potreby jej uloženia. Môžete tak vykonať zmeny v stránke a pozrieť si ako reálne bude vyzerať po jej uložení.

Zároveň ak okno náhľadu nezatvoríte sa náhľad automaticky aktualizuje pri uložení stránky. To je výhodné využití s funkciou [Uložiť pracovnú verziu](#uložiť-pracovnú-verziu) kde môžete presunúť okno náhľadu napr. na druhý monitor a mať ho stále otvorené počas práce. Pri každom uložení sa vám náhľad automaticky aktualizuje.

<div class="video-container">
    <iframe width="560" height="315" src="https://www.youtube.com/embed/6OSTrMJj8z4" title="YouTube video player" frameborder="0" allow="accelerometer; autoplay; clipboard-write; encrypted-media; gyroscope; picture-in-picture" allowfullscreen></iframe>
</div>

## Kolaborácia viacerých redaktorov

Aby nedošlo k prípadu, že jednu stránku editujú súčasne dvaja rôzni používatelia, systém WebJET vás v takom prípade upozorní hlásením, že na stránke v súčasnosti už niekto pracuje. Znamená to, že editovanú stránku má už niekto načítanú v editore. V takej situácii musíte opustiť editor a počkať, kým dotyčný používateľ neskončí svoju prácu, aby ste si navzájom neprepísali svoje úpravy.

Odporúčame, aby ste po ukončení práce a uložení / publikovaní stránky opustili editor stránok, minimalizujete tým možnosť zobrazenia hlásenia pre iného redaktora.

Takúto vlastnosť majú aj aplikácie, postup práce teda platí pre všetky časti, nielen pre editor stránok.

![](../../../developer/datatables-editor/editor-locking.png)

## Nástrojový panel

Pri zobrazení web stránky sa v pravom hornom rohu zobrazuje nástrojový panel WebJET:

![](../webjet-toolbar.png)

Okrem dátumu poslednej úpravy web stránky ponúka nasledovné možnosti po kliknutí na:

- DocID web stránky sa otvorí stránka v editore web stránok.
- Názov priečinka sa zobrazí priečinok web stránky.
- Názov šablóny sa otvorí šablóna stránky v editore.
- Meno používateľa, ktorý naposledy web stránku zmenil otvorí novú email správu danému redaktorovi.

Nástrojový panel sa zobrazuje:

- Ak ste pred zobrazením stránky tým navštívili sekciu Web stránky v administrácii.
- Konfiguračná premenná `disableWebJETToolbar` je nastavená na hodnotu `false`.

Okrem týchto podmienok je možné zobraziť panel pomocou URL parametra `?NO_WJTOOLBAR=true` pre jeho vypnutie alebo `?NO_WJTOOLBAR=false` pre jeho zapnutie. Po nastavení na hodnotu `true` sa nebude zobrazovať kým sa neodhlásite z administrácie.
