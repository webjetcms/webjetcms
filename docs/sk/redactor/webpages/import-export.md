# Import a export web stránok

Export web stránok exportuje web stránky vrátane ich textu, stromovej štruktúry a vložených obrázkov a súborov. Umožňuje jednoducho prenášať obsah medzi viacerými inštanciami WebJET CMS, napr. medzi produkčným a testovacím prostredím. Pri importe je zobrazené okno, v ktorom sú porovnané jednotlivé stránky s možnosťou voľby stránok, ktoré sa skutočne naimportujú. Viete tak skontrolovať a potvrdiť údaje pred ich importom.

Ak pripravujete nové web sídlo môžete vopred pripraviť stromovú štruktúru web sídla a tú naimportovať do WebJET CMS.

![](import-export-window.png)

## Exportovanie web stránok

Najprv sa uistite, či sa nachádzate v adresári, ktorý chcete exportovať. Otvorte ponuku **Ďalšie akcie** a vyberte **Import/Export**. Pre štandardný export obsahu zvoľte v tomto okne možnosť **Exportovať web stránky do ZIP archívu (xml)** a spustite export vo zvolenej vetve stromu stránok tlačidlo s textom **OK**.

Výstup by mal vyzerať podobne ako na nasledujúcom obrázku. Úplne na konci výstupu sa zobrazí odkaz na ZIP súbor k stiahnutiu. Ponúknutý súbor si stiahnete na váš počítač. Tento súbor budete môcť následne použiť na import na inom prostredí CMS WebJET.

Archív obsahuje médiá priradené k stránkam zvoleného priečinka a jeho podpriečinkov. Ak exportujete iba kópiu stránky umiestnenej vo viacerých priečinkoch, archív obsahuje aj médiá zdieľané s hlavnou stránkou. V režime MultiWeb export zahrnie iba médiá domény zvoleného priečinka. Pri obnove sa médiá uložia do domény cieľového priečinka. Ak sa médiá nepodarí načítať, WebJET zobrazí chybu a export ukončí bez vytvorenia ZIP súboru.

![](exported-window.png)

## Importovanie web stránok zo ZIP archívu

Najprv sa uistite, či sa nachádzate v adresári, do ktorého chcete import aplikovať. Otvorte ponuku **Ďalšie akcie** a vyberte **Import/Export**. V okne zvoľte možnosť **Importovať web stránky zo ZIP archívu (xml)** a stlačte tlačidlo s textom **OK**. Budete vyzvaný k nahratiu ZIP súboru, ktorý by mal byť v rovnakom stave ako keď bol vyexportovaný cez možnosť **Exportovať web stránky do ZIP archívu (xml)**. Akékoľvek experimentovanie s jeho obsahom môže mať za následok nesprávne fungovanie importu s dôsledkom poškodenia výsledného obsahu web sídla.

Máte taktiež možnosť zvoliť hodnotu **Synchronizovať stránky podľa**, ktorou rozhodnete, podľa akého parametra sa bude kontrolovať, či stránka už existuje alebo nie.
Na výber máte možnosti:
- **Názvu stránky alebo URL adresy**, považuje sa za existujúcu, ak sa zhoduje v názve alebo URL adrese s inou existujúcou stránkou
- **URL adresy**, považuje sa existujúcu, ak sa zhoduje v URL adrese s inou existujúcou stránkou
- **Žiadno**, nezáleží na stránke, tá sa bude **vždy považovať za novú**, čiže môžete pridať duplikáty existujúcich stránok
- **Voliteľné pole A** / **Voliteľné pole B** / **Voliteľné pole C**, máte možnosť porovnávať stránky podľa vami zadaných špecifických hodnôt ako napríklad [špeciálne vygenerovaného ID](../../frontend/webpages/customfields/README.md#unikátny-identifikátor). Ak nastavíte na začiatku vytvárania web stránok možnosť Unikátny identifikátor každá stránka získa unikátny porovnávací reťazec.

![](import-zip-window.png)

Po nahratí zip súboru a potvrdení vloženia tlačidlo s textom **OK** počkajte, nech systém súbor spracuje, až kým vám nezobrazí **porovnávaciu tabuľku pre import**.

### Porovnávacia tabuľka pre import

V tabuľke sa nachádzajú pod sebou postupne najprv Web stránky, potom Súbory, ktoré sú nasledované ďalšími dátami modulov, pokiaľ boli v exporte nejaké prítomné. Tabuľka obsahuje 4 stĺpce:
- **Vzdialená adresa** – názov stránky/súboru v ZIP súbore
- **Stav** – informácia o tom, či už rovnaký objekt v cieľovom úložisku existuje
- **Synchronizovať** – zaškrtávacie políčko, ktoré vymedzuje synchronizáciu len na konkrétne položky zo zoznamu
- **Lokálna adresa** – názov a umiestnenie stránky/súboru na cieľovom úložisku (vo WebJETe, do ktorého importujem)


Nad tabuľkou sa nachádzajú dve zaškrtávacie polia:
- **Vytvoriť chýbajúce šablóny**
- **Vytvoriť chýbajúce skupiny používateľov**

!> Ich zaškrtnutie nechávam na zváženie, odporúčané je však ponechať ich zaškrtnutie.

**Štatistická hlavička**

HLavička stránky obsahuje prehľad štatistik importovania. Zobrazuje prehľad, koľko priečinkov / stránok / súborov ... bolo zvolených k synchronizácií. Tieto štatistiky sa aktualizujú v pri každej zmene.
Hlavička ponúka aj niekoľko užitočných tlačidiel ako:
- ![](selectAllBtn.png ":no-zoom"), označí všetky dostupné možnosti v tabuľke

- ![](deselectAllBtn.png ":no-zoom"), od-značí všetky dostupne možnosti v tabuľke

- ![](closeAllFoldersBtn.png ":no-zoom"), skryje všetky web stránky patriace priečinku v tabuľke

- ![](openAllFoldersBtn.png ":no-zoom"), odkryje (ukáže) všetky web stránky patriace priečinku v tabuľke


Po prejdení celého zoznamu a po zvolení zaškrtávacích políčok na položkách, ktoré chcete synchronizovať môžete kliknúť tlačidlo **Synchronizovať** v spodnej časti okna. Tým pádom sa vykoná synchronizácia dát, web stránkam sa vy-publikuje nový obsah, pôvodné súbory budú prepísané novými.

![](imported-zip-window.png)

K web stránke sa exportujú aj použité obrázky a súbory. Ak je v stránke použitá aplikácia Bannerový systém, Galéria alebo Anketa, exportujú sa aj základné dáta týchto aplikácií. Môžete zvoliť možnosti importu dát pre danú aplikáciu.

Ak v staršom archíve chýba zoznam médií alebo export do zoznamu zapísal výsledok neúspešného načítania, import zachová existujúce médiá prepisovaných stránok.

## Import štruktúry z Excel súboru

Pred importom sa uistite, či sa nachádzate v adresári, do ktorého chcete import aplikovať. Otvorte ponuku **Ďalšie akcie** a vyberte **Import/Export**. V okne zvoľte možnosť **Importovať štruktúru z Excel súboru** a stlačte tlačidlo s textom **OK**. Zobrazí sa Vám nastavenie importu, ktoré Vás vyzve k zadaniu `XLS` súboru so štruktúrou. Nezabudnite, že **súboru musí byť typu XLS**. Nemôže byť typu `XLSX` ani `XLSM` iba práve XLS. Môžete si stiahnuť [vzorový súbor](import_struct.xls). Dostupné sú aj ďalšie možnosti importu:

- ID priečinka, kde sa na-importujú súbory, táto možnosť bude prednastavená podľa skôr zvoleného priečinka, ale stále sa dá zmeniť (zmeniť cieľový priečinok)
- Nastaviť prioritu podľa úrovne - priorita usporiadania sa nastaví podľa vnorenia v stromovej štruktúre, čím je stránka hlbšie, tým bude mať väčšie číslo priority. Význam to má pri vyhľadávaní a usporiadaní výsledkov podľa priority, aby stránky na nižšej úrovni boli skôr vo výsledkoch vyhľadávania - predpokladá sa, že stránka sekcie je významnejšia ako jej pod-stránka.
- Stiahnuť existujúcu stránku zo servera - pre vytvorené stránky je možné stiahnuť text z existujúceho web sídla. Je možné zadať aj začiatočný a koncový HTML kód orezania, podľa ktorého sa v stiahnutom HTML kóde identifikuje samotný text stránky. Sťahuje sa len samotný text bez obrázkov a priložených súborov.

![](import-excel-window.png)

Po nahratí súboru a prípadne úprave nastavení importu sa proces spustí stlačením tlačidla s textom **OK**. Podľa štruktúry v Excel súbore sa na-importuje adresárová štruktúra a vytvoria sa prázdne stránky v každom adresáre s názvom rovnakým ako názov adresára.Postupne budú vypísané jednotlivé vytvorené stránky (aj s celou adresou v štruktúre). Čakajte, kým celý proces neskončí a nebude vypísané hlásenie o ukončení importu.

![](imported-excel-window.png)