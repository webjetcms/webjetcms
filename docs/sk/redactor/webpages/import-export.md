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

Pri prenose medzi doménami určuje cieľ importu priečinok, v ktorom ste otvorili **Import/Export**. WebJET v jeho doméne vyhľadá alebo vytvorí podpriečinky a v každom z nich porovná stránky z archívu s miestnymi stránkami.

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

Pri importe v klastri dostanú ostatné uzly požiadavky na obnovu cache po skončení importu. Ak sa import skončí chybou, požiadavky sa odošlú aj pre dovtedy uložené zmeny.

K web stránke sa exportujú aj použité obrázky a súbory. Ak je v stránke použitá aplikácia Bannerový systém, Galéria alebo Anketa, exportujú sa aj základné dáta týchto aplikácií. Môžete zvoliť možnosti importu dát pre danú aplikáciu.

Ak v cieľovej doméne už existuje banner s rovnakou skupinou a názvom, jeho označením v dialógu aktualizujete existujúci banner. Chýbajúci banner sa po označení vytvorí. Ak uloženie zlyhá, dialóg zobrazí skupinu a názov bannera a pokračuje ďalším vybraným bannerom.

Ak v staršom archíve chýba zoznam médií alebo export do zoznamu zapísal výsledok neúspešného načítania, import zachová existujúce médiá prepisovaných stránok.

## Import štruktúry z Excel súboru

Pred importom sa uistite, či sa nachádzate v adresári, do ktorého chcete import aplikovať. Otvorte ponuku **Ďalšie akcie** a vyberte **Import/Export**. V okne zvoľte možnosť **Importovať štruktúru z Excel súboru** a stlačte tlačidlo s textom **OK**. Zobrazí sa Vám nastavenie importu, ktoré Vás vyzve k zadaniu `XLS` súboru so štruktúrou. Nezabudnite, že **súboru musí byť typu XLS**. Nemôže byť typu `XLSX` ani `XLSM` iba práve XLS. Môžete si stiahnuť [vzorový súbor](import_struct.xls). Dostupné sú aj ďalšie možnosti importu:

- ID priečinka, kde sa na-importujú súbory, táto možnosť bude prednastavená podľa skôr zvoleného priečinka, ale stále sa dá zmeniť (zmeniť cieľový priečinok)
- Nastaviť prioritu podľa úrovne - priorita usporiadania sa nastaví podľa vnorenia v stromovej štruktúre, čím je stránka hlbšie, tým bude mať väčšie číslo priority. Význam to má pri vyhľadávaní a usporiadaní výsledkov podľa priority, aby stránky na nižšej úrovni boli skôr vo výsledkoch vyhľadávania - predpokladá sa, že stránka sekcie je významnejšia ako jej pod-stránka.
- Stiahnuť existujúcu stránku zo servera - pre vytvorené stránky je možné stiahnuť text z existujúceho web sídla. Je možné zadať aj začiatočný a koncový HTML kód orezania, podľa ktorého sa v stiahnutom HTML kóde identifikuje samotný text stránky. Sťahuje sa len samotný text bez obrázkov a priložených súborov.

![](import-excel-window.png)

Po nahratí súboru a prípadne úprave nastavení importu sa proces spustí stlačením tlačidla s textom **OK**. Podľa štruktúry v Excel súbore sa na-importuje adresárová štruktúra a vytvoria sa prázdne stránky v každom adresáre s názvom rovnakým ako názov adresára.Postupne budú vypísané jednotlivé vytvorené stránky (aj s celou adresou v štruktúre). Čakajte, kým celý proces neskončí a nebude vypísané hlásenie o ukončení importu.

![](imported-excel-window.png)

### Úložisko exportov a obnovy

Odkaz na hotový ZIP funguje pre prihláseného administrátora s právom na synchronizáciu (`cmp_sync`) a prístupom k exportovanému priečinku v danej doméne.

Ak sa sťahovanie preruší, môžete ho zopakovať cez ten istý odkaz. Naplánovaná úloha `AiTempFileRemover` (predvolene denne o 04:22) pri každom spustení odstráni hotové exportné ZIP súbory aj rozbalené importy staršie ako 24 hodín. Pri exporte rozhoduje čas posledného zápisu ZIP súboru, pri importe čas dokončenia rozbalenia. Ak už čistenie odstránilo rozpracovaný import, nahrajte ZIP znova. Históriu na vrátenie synchronizácie uchováva WebJET samostatne.

Konfiguračná premenná `syncExportStorageDir` určuje spoločný fyzický adresár pre všetky domény. WebJET uloží každý export do vlastného adresára `<UUID>/` a históriu obnovy do `rollback/`. Pri importe rozbalí ZIP do adresára `import-d<ID domény>-g<ID cieľového priečinka>-<UUID>/`. Pri porovnaní a potvrdení importu server nájde tento adresár podľa parametra `importId` v požiadavke.

Rovnaké úložisko používa aj [synchronizácia súborov v Prieskumníkovi](../files/fbrowser/README.md#karta-export---import). Zálohy súborov pre jednotlivé domény sú v priečinkoch `rollback/files-d<ID domény>/`. Naplánovaná úloha ich nikdy neodstraňuje.

Predvolená hodnota **`syncExportStorageDir=auto`** používa globálne nastavenie `cloudStaticFilesDir`. Ak už máte nastavené externé úložisko, ďalšiu cestu zadávať nemusíte. WebJET vynechá názov domény aj jej prípadný alias, aby plánovaná úloha čistila rovnaký adresár, do ktorého zapisuje administrácia.

| `syncExportStorageDir` | Globálne `cloudStaticFilesDir` | Výsledný adresár |
| --- | --- | --- |
| `auto` | prázdne | `{ROOT_PATH}WEB-INF/tmp/sync-export/` |
| `auto` | `/mnt/cluster/static-files/` | `/mnt/cluster/static-files/WEB-INF/tmp/sync-export/` |
| `auto` | `{FILE_ROOT}static-files/` | `{ROOT_PATH}static-files/WEB-INF/tmp/sync-export/` |
| `/var/lib/webjet/sync-export/` | ľubovoľné | `/var/lib/webjet/sync-export/` |

**Vlastná cesta má prednosť.** V `syncExportStorageDir` môžete zadať absolútnu cestu alebo použiť makro `{ROOT_PATH}` pre koreňový adresár aplikácie. Ak ste pôvodnú cestu `{ROOT_PATH}WEB-INF/tmp/sync-export/` uložili do konfigurácie a chcete prejsť na automatický výber, zmeňte ju na `auto`.

Pri použití externého úložiska musí základný adresár `cloudStaticFilesDir` existovať. WebJET v ňom pri prvom zápise vytvorí podadresáre. Ak úložisko nie je dostupné alebo doň nemožno zapisovať, zápis skončí chybou bez presmerovania do webovej aplikácie. V klastri použite rovnaké úložisko na všetkých uzloch.

#### Bezpečné nastavenie úložiska

Ak nastavujete vlastnú hodnotu `syncExportStorageDir`, zadajte **fyzickú cestu k neverejnému adresáru**, nie URL ani cestu k verejným súborom CMS. Najbezpečnejšia je absolútna cesta mimo webového koreňa, napríklad `/var/lib/webjet/sync-export/`. Nepoužívajte verejne sprístupnené priečinky ako `/components/`, `/apps/`, `/files/` alebo `/templates/`: úložisko obsahuje aj rozbalené súbory z nahraných archívov vrátane súborov JSP. WebJET kontroluje, či je vlastná cesta absolútna, ale nekontroluje, či ju webový server alebo proxy sprístupňuje cez HTTP.

Pri `auto` musí byť výsledný adresár `WEB-INF/tmp/sync-export/` neverejný aj v prípade, že je `cloudStaticFilesDir` mapovaný na statické súbory cez proxy. Pri `cloudStaticFilesDir={FILE_ROOT}static-files/` zostanú súbory v adresári aplikácie; overte, že pravidlá webového servera nesprístupňujú jeho `WEB-INF/`. Ak to neviete zaručiť, nastavte vlastnú absolútnu cestu mimo webového koreňa. Pre [webovú aplikáciu iba na čítanie](../../sysadmin/pentests/README.md#webová-aplikácia-iba-na-čítanie) zvoľte cestu mimo nej.

Účet, pod ktorým beží WebJET, musí mať v úložisku právo vytvárať, čítať a mazať súbory aj podadresáre. Prístup na úrovni operačného systému obmedzte na tento účet a účty potrebné na správu úložiska. V klastri pripojte ten istý zdieľaný adresár na všetky uzly a overte tieto práva na každom z nich.

Po nastavení skontrolujte výslednú fyzickú cestu a pravidlá Tomcatu, webového servera aj reverznej proxy. Priama HTTP požiadavka na súbor v úložisku nesmie vrátiť jeho obsah; predvolená cesta pod `WEB-INF/` má byť pri priamom prístupe nedostupná. Následne skúste import a autorizované stiahnutie exportu v administrácii.

#### Presun pri aktualizácii

Ak sa pri prechode na `auto` zmení výsledná cesta, dokončite rozpracované importy a exporty. Počas odstávky preneste obsah pôvodného adresára `sync-export/` vrátane **`rollback/`** do nového úložiska. Zachovajte názvy a štruktúru podadresárov. WebJET súbory automaticky nepresúva. Po nasadení overte dostupnosť histórie obnovy a stiahnutie nového exportu.

Pri aktualizácii zo starších verzií presuňte existujúce exporty webových stránok z `/files/protected/backup/` aj z adresárov jednotlivých domén. Presun vykonáva správca pri nasadení. Pred presunom identifikujte doménu a priečinok, ku ktorým export patrí.

- ZIP súbory určené na dlhodobé uchovanie presuňte do samostatného neverejného archívu. Ak má byť starší ZIP dočasne dostupný cez aplikáciu, vytvorte preň v úložisku adresár s vlastným UUID (malými písmenami). Pred pôvodný názov ZIP súboru pridajte predponu s ID domény a priečinka, napríklad `<UUID>/d1-g42-web.zip`. Použite názov ZIP súboru zložený z písmen bez diakritiky, číslic, bodiek, pomlčiek a podčiarkovníkov. Odkaz má tvar `/export.sync?exportId=<UUID>`. Administrátor dostane súbor pod pôvodným názvom `web.zip`. Čistenie zohľadňuje čas posledného zápisu aj pri presunutých súboroch.
- Súbory obnovy presuňte do `rollback/`. Napríklad snímku `42_01-01-2024_12-00-00.json` pre doménu 1 premenujte na `d1-g42_01-01-2024_12-00-00.json`. Použite ID prislúchajúce doméne priečinka. Na jednodoménovej inštalácii bez delenia dát použite `1`. V dialógu vrátenia synchronizácie overte, že WebJET ponúka pôvodné verzie.
- Po overení presunu odstráňte z pôvodného webového adresára kópie týchto ZIP a JSON súborov aj pracovné XML súbory starých exportov. Staré priame odkazy nahraďte odkazmi na autorizované stiahnutie.
