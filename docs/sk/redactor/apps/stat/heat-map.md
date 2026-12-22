# Mapa kliknutí

Mapa kliknutí ukazuje, na ktoré časti stránky návštevníci klikajú. Otvorte **Štatistika → Mapa kliknutí**, vyberte obdobie a kliknite na názov stránky. Zoznam obsahuje stránky aktuálnej domény so zaznamenanými kliknutiami, ku ktorým máte prístup.

![Zoznam stránok s počtami kliknutí](heat-map-list.png)

## Zapnutie merania

V šablóne alebo skupine šablón vyberte **Štatistika + mapa kliknutí**. Skript sa vloží automaticky. **Štatistika** meria iba návštevnosť, **Vypnuté** zastaví meranie a **Zdediť nastavenie** použije nadradenú úroveň. Šablóna má prednosť pred skupinou šablón. Zadajte aj hodnotu do CSS selektor kontajnera mapy kliknutí, môžete viac selektorov oddeliť čiarkou, napríklad `section div.container,article div.container`.

![Zapnutie mapy kliknutí v šablóne Article_heatmap](heat-map-tracking.png)

Globálne nastavenie `statMode=none` vypne celé meranie; `statEnableClickTracking=false` vypne iba mapu kliknutí aj pri jej zapnutí v šablóne.

Kliknutia sa zaznamenávajú iba so súhlasom so štatistickými cookies. V existujúcej inštalácii doplňte chýbajúcu definíciu cookie:

- **Názov cookie:** `wj_hm_*`
- **Kategória:** Štatistické
- **Typ:** `http`
- **Platnosť:** 24 hodín
- **Účel:** Dočasne uchováva kliknutia do ich odoslania na vytvorenie mapy.

Potom na webe povoľte štatistické cookies. Nové inštalácie už definíciu obsahujú.

Na karte **Základné** v šablóne alebo skupine šablón nastavte **CSS selektor kontajnera mapy kliknutí**, napríklad `#article`. Ak pole v šablóne necháte prázdne, použije sa selektor zo skupiny šablón. Ak selektor nie je nastavený ani v skupine, použije sa `statHeatMapMainContainerSelector` z **Nastavenia → Konfigurácia** (predvolene `.container`). Ak je prázdna aj táto hodnota, meria sa celá stránka.

### Prechod zo staršieho komponentu

1. V stránkach vrátane spoločných hlavičiek a pätičiek vyhľadajte výraz `sk.iway.iwcm.components.stat.StatApp` a cestu `/components/stat/heat_map_tracker.jsp`. Zistite, ktorý selektor bol uložený v parametri `container`.
2. V príslušných šablónach nastavte selektor podľa aktuálneho rozloženia stránky a zapnite **Štatistika + mapa kliknutí** v šablóne alebo skupine šablón. Odstráňte celé pôvodné vloženie aplikácie a stránky publikujte. WebJET pridá skript automaticky.
3. Na stránke z každej dotknutej šablóny povoľte štatistické cookies, kliknite do meranej oblasti a prejdite na ďalšiu stránku. V administrácii otvorte mapu kliknutí a overte polohu kliknutia.

## Výber šírky a náhľad

Náhľad zobrazuje mapu kliknutí a panel najklikanejších oblastí.

![Náhľad stránky s mapou kliknutí](heat-map-preview.png)

**Šírka mapy** ponúka skupiny s počtami kliknutí a predvolene vyberie najpoužívanejšiu. Pevné vycentrované kontajnery zoskupuje podľa šírky kontajnera, ostatné podľa presnej šírky okna. Skupiny zostávajú oddelené aj pri rovnakej číselnej šírke.

![Mapa pre kontajner so šírkou 1760 pixelov](heat-map-width.png)

Pri nastavenom selektore sa zaznamenávajú iba kliknutia v zodpovedajúcich kontajneroch. Použite štandardný CSS selektor. Pri neplatnom selektore alebo chýbajúcom kontajneri sa kliknutia nezaznamenajú.

Ak nemožno spoľahlivo určiť pevnú šírku kontajnera, použije sa šírka okna. Ak v náhľade chýba zodpovedajúci kontajner, zobrazí sa upozornenie a mapa sa skryje; uložené údaje zostávajú zachované.

### Veľkosť zobrazenia

**Zobrazenie** mení mierku náhľadu, nie šírku stránky.

![Zmenšenie náhľadu na 50 percent](heat-map-scale.png)

### Posúvanie stránky

Náhľad posúvajte kolieskom myši. Pripnutá hlavička zakrýva aj značky kliknutí pod ňou.

![Mapa kliknutí po posunutí obsahu stránky](heat-map-scroll.png)

### Krytie a skrytie mapy

**Krytie mapy** upravuje intenzitu farebnej vrstvy.

![Krytie farebnej vrstvy nastavené na 25 percent](heat-map-opacity.png)

Prepínač **Zobraziť mapu** vrstvu skryje alebo zobrazí.

![Náhľad s dočasne skrytou farebnou vrstvou](heat-map-hidden.png)

### Obnovenie náhľadu

Pri chybe načítania použite **Obnoviť náhľad**. Tlačidlo načíta náhľad znova bez vymazania vyrovnávacej pamäte servera.

Vo vyrovnávacej pamäti servera zostávajú počty kliknutí pre jednotlivé šírky až 30 sekúnd a obrázky farebnej vrstvy mapy predvolene 5 minút (300 sekúnd). Preto sa nové kliknutie môže započítať vo vybranej oblasti alebo v paneli najklikanejších oblastí skôr, než ho uvidíte na mape. Pri overovaní nových kliknutí obnovte náhľad po uplynutí platnosti obrázkov.

V časti **Nastavenia → Konfigurácia** môže správca nastaviť čas platnosti obrázkov v sekundách pomocou premennej `statHeatMapImageTimeout`.

![Tlačidlo na obnovenie náhľadu](heat-map-reload.png)

### Celá obrazovka

Tlačidlom v pravom hornom rohu náhľad zväčšíte na celú obrazovku alebo vrátite späť.

![Náhľad mapy na celej obrazovke](heat-map-fullscreen.png)

### Farby mapy

Farby od modrej po červenú vyjadrujú rastúcu hustotu kliknutí. Škála sa prispôsobuje vybraným údajom a pri posúvaní sa nemení. Farba nevyjadruje percentuálny podiel kliknutí v oblasti.

## Verzie stránky

Náhľad predvolene zobrazuje publikovaný obsah ku koncu obdobia. Ak nie je dostupný, upozorní na použitie aktuálneho obsahu alebo nedostupnosť náhľadu. V poli **Verzia stránky** vyberte konkrétnu verziu alebo **Všetky verzie**. Zoznam obsahuje najviac 100 najnovších publikovaných verzií za obdobie; staršie hľadajte v skoršom období.

![Výber konkrétnej publikovanej verzie stránky](heat-map-version.png)

Výber verzie mení obsah náhľadu aj mapu kliknutí. Za výberom verzie sa zobrazuje **Obdobie** s rozsahom dní použitým na filtrovanie kliknutí. Pri porovnávaní má každá verzia vlastný rozsah. Mapa zahŕňa iba dni, počas ktorých bola vybraná verzia zverejnená v rámci zvoleného obdobia, a kliknutia pre zvolenú šírku. Ak kliknutia chýbajú, hlásenie uvedie rozsah týchto dní a šírku mapy. Verziu možno ďalej prezerať s nulovým počtom kliknutí.

Kliknutia sa priraďujú po celých dňoch. Verzie publikované v rovnaký deň preto môžu obsahovať rovnaké kliknutia; **Všetky verzie** započíta každé raz. Čas plánovaného publikovania je približný.

Šablóna, hlavička, päta, ponuky, aplikácie a obrázky používajú aktuálne zdroje. Napríklad aplikácia **Novinky** načíta aktuálne články podľa nastavení uložených vo vybranej verzii stránky. Zmeny rozloženia či výšky obsahu môžu posunúť mapu oproti pôvodným kliknutiam.

Náhľad spúšťa JavaScript vložený priamo do HTML aj lokálne súbory JavaScriptu, ak ich povoľuje bezpečnostná politika webu. Adresa súboru musí mať rovnaký protokol, hostiteľa a port ako adresa náhľadu. Náhľad blokuje skripty z externých zdrojov vrátane CDN. Komponenty, ktoré ich potrebujú, sa preto môžu zobraziť inak.

## Porovnanie dvoch verzií

Ak obdobie obsahuje aspoň dve publikované verzie, kliknite na **Porovnať verzie**. V poliach **Verzia A** a **Verzia B** vyberte odlišné verzie.

![Porovnanie dvoch publikovaných verzií stránky](heat-map-comparison.png)

Náhľady zdieľajú šírku, mierku, krytie a viditeľnosť mapy. Posúvať ich môžete samostatne.

![Samostatné posúvanie ľavého náhľadu pri porovnávaní](heat-map-comparison-scroll.png)

Každá verzia má vlastný počet kliknutí a farebnú škálu; rovnaká farba neznamená rovnaký počet. Počty sa neupravujú podľa návštevnosti ani dĺžky platnosti verzie. Verzia bez kliknutí sa zobrazí bez farebnej vrstvy.

Opätovným kliknutím na **Porovnať verzie** obnovíte pôvodný náhľad.

![Návrat z porovnania k jednej verzii stránky](heat-map-comparison-closed.png)

## Počet kliknutí v oblasti

Zapnite **Vybrať oblasť** a myšou označte obdĺžnik. Pod náhľadom uvidíte počet a podiel kliknutí pre vybrané obdobie, verziu a šírku. Počas výberu môžete stránku posúvať kolieskom. Pri porovnávaní verzií je výber nedostupný.

![Označená oblasť s počtom a podielom kliknutí](heat-map-area.png)

Výber zrušíte vypnutím **Vybrať oblasť**, tlačidlom **Zrušiť oblasť**, zmenou verzie či šírky alebo obnovením náhľadu.

![Náhľad po zrušení vybranej oblasti](heat-map-area-cleared.png)

## Najklikanejšie oblasti

Tlačidlom <button class="btn btn-sm btn-primary" type="button" title="Oblasti" aria-label="Oblasti"><i class="ti ti-list-numbers" aria-hidden="true"></i></button> zobrazíte alebo skryjete najviac päť najklikanejších neprekrývajúcich sa oblastí s počtami a podielmi kliknutí pre aktuálny výber. Kliknutím na riadok sa presuniete na označenú oblasť. Pri porovnávaní verzií je panel skrytý.

![Vybraná najklikanejšia oblasť a jej podiel kliknutí](heat-map-hotspots.png)

Skrytím panelu získate viac priestoru pre náhľad.

![Náhľad so skrytým panelom najklikanejších oblastí](heat-map-hotspots-hidden.png)

## Prenos a obmedzenia

Kliknutia čakajú v cookies na ďalšiu požiadavku na server. Posledné kliknutia pred odchodom alebo pri obsluhe z vyrovnávacej pamäte sa nemusia odoslať. Limit je 16 cookies, spolu 2 KiB, s platnosťou 24 hodín; pri prekročení sa najstaršie neodoslané kliknutia zahodia. Mapa nezaznamenáva pohyb myši ani relácie.

Správca môže [zlúčiť historické kliknutia](../../../admin/settings/cronjob/README.md#zlučovanie-historických-kliknutí) alebo odstrániť údaje nástrojom na čistenie databázy. `statHeatMapCellSize` určuje veľkosť bunky pri vykresľovaní aj zlučovaní (predvolene `5`, teda 5 × 5 CSS pixelov). Väčšie bunky znižujú presnosť; neskoršie zmenšenie neobnoví zlúčené súradnice.

## Pôvodné údaje

Staré záznamy zostávajú zachované. Kliknutia bez šírky okna nájdete pod **1920 px**; ich poloha je orientačná. Spätne sa neprepočítavajú ani nezlučujú s kontajnerovými skupinami.

Doména sa priradí podľa aktuálnej domény zdrojovej stránky. Záznamy bez dohľadateľnej stránky alebo domény zostanú uložené, ale nezobrazia sa. Historické zmeny domény sa neobnovujú.
