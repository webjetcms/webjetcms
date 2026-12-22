# Web stránky

## Základná práca

### Výber domény

V ľavom menu sa pre viac doménové web sídla zobrazuje výber domény. V stromovej štruktúre stránok sa zobrazujú len priečinky so zvolenej domény a priečinky, ktoré nemajú doménu nastavenú.

![](domain-select.png)

### Karty web stránok

V pravej sekcii je možné zobraziť nasledovné karty:

- **Aktívne** - zobrazuje štandardný zoznam web stránok vo vybranom priečinku v stromovej štruktúre.
- **Naposledy upravené** - zobrazuje zoznam vašich posledné upravených stránok.
- **Neschválené** - ak schvaľujete zmeny vo web stránkach zobrazia sa v tejto karte stránky, ktoré čakajú na vaše schválenie.
- **Systémové** - zobrazuje systémové stránky šablóny ako sú hlavičky, pätičky a podobne.
- **Zmazané** - zobrazuje zoznam zmazaných priečinkov a web stránok.
- **Priečinky** - prepne zobrazenie zo zoznamu web stránok na zoznam priečinkov. Kliknutím na priečinok v stromovej štruktúre sa zobrazí zvolený priečinok a jeho pod priečinky. Ak označíte v stromovej štruktúre viaceré priečinky (napr. pomocou stlačenia klávesy `CTRL`) zobrazia sa označené priečinky. Tabuľkové zobrazenie priečinkov umožňuje napr. vykonávať hromadné operácie s priečinkami (napr. zmena šablóny), použiť funkciu Upraviť v zobrazení mriežky alebo funkciu Duplikovať.

!>**Upozornenie**: zobrazenie priečinkov musíte najskôr zapnúť v [nastavenia zobrazenia stromovej štruktúry](#nastavenie-zobrazenia-stromovej-štruktúry).

![](../../_media/changelog/2021q1/2021-13-awaiting-approve.png)

Zobrazenie v karte Systémové je závislé od konfigurácie WebJETu:

- štandardne zobrazí obsah priečinka `/System` (globálny priečinok pre všetky domény)
- ak je zapnutý režim **lokálneho Systémového priečinka** (nastavená konfiguračná premenná `templatesUseDomainLocalSystemFolder` na `true`) a pre aktuálne zvolenú doménu existuje lokálny `System` priečinok zobrazí jeho obsah
- ak je zapnutý režim hľadania `System` priečinka **rekurzívne v stromovej štruktúre** (nastavená konfiguračná premenná `templatesUseRecursiveSystemFolder` na `true`) zobrazí priečinkovú štruktúru obsahujúcu priečinok `System`

Okrem `System` priečinka sa v tejto karte zobrazuje aj priečinok `/files` s plno textovým indexom pre vyhľadávanie v súboroch (ak je plno textové vyhľadávanie aktívne). V tomto priečinku sa nachádzajú texty získané zo súborov, pričom text sa používa pri vyhľadávaní v súboroch.

V karte Zmazané sa zobrazuje obsah priečinka `/System/Kôš`.

Tieto priečinky sa nezobrazujú v karte Aktívne (sú filtrované), ak ale z nejakého dôvodu potrebujete vidieť presnú stromovú štruktúru bez filtrovania, kliknite na kartu Aktívne so stlačenou klávesou `shift`. V takom prípade sa vypne filtrovanie a zobrazia sa všetky priečinky v aktuálne zvolenej doméne a priečinky, ktoré doménu nemajú nastavenú.

![](system-folder.png)

### Zapamätanie naposledy otvoreného priečinka

Zoznam web stránok si v rámci jedného prihlásenia pamätá naposledy otvorený priečinok, pri návrate na zoznam web stránok sa priečinok znova otvorí. Zapamätanie priečinka sa zmaže pri prepnutí domény, alebo pri zadaní adresy `/admin/v9/webpages/web-pages-list/?groupid=0`, čiže adresa stránky s parametrom `groupid=0`.

Zároveň pri prechádzaní stromovej štruktúry sa v adresnom riadku prehliadača zobrazuje adresa stránky s parametrom `groupid`, ktorý reprezentuje ID priečinka. Pri obnove stránky, alebo zaslaní odkazu, sa otvorí priečinková štruktúra podľa ID v adresnom riadku. Na úvodnej stránke si môžete do bloku Záložky [pridať adresu stránky aj s ID priečinka](https://youtu.be/G5Ts04jSMX8) a vytvoriť tak na úvodnej stránke odkaz do vnorenej priečinkovej štruktúry.

### Prechod medzi zrkadlenými priečinkami

Po zapnutí voľby **Zobraziť zrkadlenie** v nastavení stromovej štruktúry

![](jstree-settings.png)

sa pri priečinkoch prepojených [zrkadlením štruktúry](../apps/docmirroring/README.md) na pravom okraji riadka zobrazia skratky jazykov ostatných prepojených priečinkov, napríklad **DE** a **EN**.

![](mirroring/tree-navigation.png)

Prepojené priečinky aktuálneho výberu sú v načítanej časti stromu zvýraznené. Ak je aktívne vyhľadávanie v strome, pri prechode cez jazykový odkaz sa zruší, aby sa mohol zobraziť cieľový priečinok.

Odkazy sú dostupné používateľom s právom na **Zrkadlenie štruktúry** a zobrazujú len priečinky a stránky, ku ktorým majú prístup v rámci zvolenej domény. V kartách **Systémové**, **Zmazané** ani vo výberových poliach priečinkov sa jazykové odkazy nezobrazujú.

### Zobraziť stránky aj z podadresárov

V prípade potreby môžete zobraziť web stránky aj z podadresárov prepnutím prepínača **Zobraziť stránky aj z podadresárov** v hlavičke datatabuľky. Po prepnutí do režimu zobrazenia stránok z podadresárov sa zobrazia stránky z aktuálne zvoleného adresára v stromovej štruktúre vrátane jeho podadresárov. V stromovej štruktúre môžete kliknúť na iný adresár, čo znova spôsobí zobrazenie stránok z vybraného adresára a jeho podadresárov.

V nastavení tabuľky si môžete zapnúť zobrazenie stĺpca **Nadradený priečinok** v ktorom budete vidieť adresár v ktorom sa stránka nachádza.

![](recursive-list.png)

### Zmazanie zrkadlených stránok a priečinkov

Pri zmazaní stránky alebo priečinka s aktívnym [zrkadlením štruktúry](../apps/docmirroring/README.md) sa v potvrdzovacom okne zobrazí aj zoznam zrkadlených položiek, ktoré sa zmažú spolu s výberom. Pri každej položke vidíte jej úplnú cestu a doménu.

![Potvrdenie zmazania stránky so zoznamom jej zrkadlených verzií](mirroring/delete-pages.png)

Rovnaké upozornenie sa zobrazuje pri mazaní priečinkov zo stromu aj z karty **Priečinky**. Pri hromadnom mazaní sa každá zrkadlená položka zobrazí iba raz a položky, ktoré ste už sami označili na zmazanie, sa v doplnkovom zozname neopakujú.

Ak označíte naraz viac navzájom zrkadlených stránok alebo priečinkov, každá položka sa zmaže iba raz. Položka, ktorá sa už v rámci tejto operácie presunula do koša, sa pri spracovaní ďalšieho vybraného riadku znova nemaže.

![Potvrdenie zmazania priečinka so zoznamom zrkadlených priečinkov](mirroring/delete-groups.png)

Zoznam obsahuje priamo prepojené stránky alebo priečinky bez podpriečinkov. Voľba zmazania súborov platí iba pre stránky, ktoré ste sami označili. Ak chcete zmazať aj súbory zrkadlenej stránky, označte ju tiež.

### Zmazanie súborov stránky

Pri presune stránky alebo priečinka do Koša zostanú súbory na pôvodnom mieste. Budú tak dostupné aj po [obnovení z Koša](./recover.md).

!> Súbory zmazané spolu so stránkou alebo priečinkom sa nedajú obnoviť.

1. Na karte **Zmazané** označte jednu alebo viac stránok a kliknite na **Zmazať**.
2. Skontrolujte zoznam pod voľbou **Zmazať aj nepoužívané súbory stránky**. Pri výbere viacerých stránok uvidíte súbory zoskupené podľa pôvodnej cesty každej stránky.
3. Voľba je predvolene zaškrtnutá. Ak chcete všetky súbory ponechať, zrušte zaškrtnutie. Potvrďte zmazanie tlačidlom **Zmazať**.

![Potvrdenie zmazania dvoch stránok so zoznamom súborov podľa pôvodnej cesty stránky](delete-page-files.png)

Voľba sa zobrazí iba vtedy, ak môžete aspoň jednu z označených stránok trvalo zmazať bez schválenia iným používateľom a máte prístup k správe súborov. Ak musí zmazanie stránky schváliť iný používateľ, jej súbory zostanú zachované. Zmazať môžete iba súbory v priečinkoch, do ktorých máte právo zapisovať.

Ak sa zoznam súborov nepodarí načítať alebo je prázdny, WebJET zruší zaškrtnutie a voľbu vypne. Stránky môžete zmazať bez ich súborov.

Ak je voľba zaškrtnutá, WebJET znova preverí použitie súborov. Zmaže iba tie súbory zo zoznamu, ktoré sa už nikde inde nepoužívajú. Súbory, ktoré do priečinka medzitým pribudli, ponechá.

Po dokončení uvidíte počet zmazaných a ponechaných súborov aj prípadných chýb. Oznámenie o úspešnom dokončení sa po 15 sekundách skryje. Ak sa hromadné mazanie preruší, WebJET dokončí kontrolu pre už zmazané stránky a zobrazí ich ID.

Ak z ukážky vyššie zmažete iba prvú stránku, WebJET zmaže `program.txt`. Na súbor `kontakt.txt` stále odkazuje druhá stránka, preto ho WebJET vynechá už v náhľade. Nezapočíta ho ani medzi ponechané súbory.

![Jeden súbor zmazaný bez chýb. Zdieľaný súbor sa do výsledku nezapočítal.](delete-page-files-result.png)

**Ktoré súbory WebJET kontroluje**

- V časti **Médiá tejto stránky** preverí súbory priamo v priečinkoch **Obrázky**, **Súbory** a **Foto galéria**. Podpriečinky a médiá plánovaného publikovania ponechá.
- Ak priečinok môže používať viac stránok, preverí iba súbory, na ktoré mazaná stránka odkazuje. Ak nevie určiť pôvodný priečinok alebo k nemu vedie viac ciest, súbory ponechá.
- Súbory v [Manažéri dokumentov](../files/file-archive/README.md) a v priečinkoch `protected` WebJET ponechá.
- Súbory používané inde ponechá. [Kontrola použitia](../files/fbrowser/folder-settings/README.md#Čo-sa-kontroluje) zahŕňa aj ostatné stránky v Koši, koncepty a verzie čakajúce na schválenie alebo publikovanie. Odkazy z externých systémov a cesty vytvorené vlastným kódom nemusí WebJET rozpoznať.

**Trvalé zmazanie priečinka**

Ak je história vypnutá (`editorDisableHistory=true`) alebo Kôš chýba, už prvé zmazanie priečinka je trvalé.

Pri trvalom zmazaní celého priečinka sa voľba ani zoznam súborov nezobrazia. Správca nastaví predvolené správanie pomocou premennej `editorDeleteUnusedPageFilesDefault`.

| Hodnota | Pri zmazaní stránky z Koša | Pri trvalom zmazaní priečinka |
| --- | --- | --- |
| `true` (predvolené) | Voľba je zaškrtnutá. | WebJET automaticky zmaže nepoužívané súbory stránok v priečinku aj v jeho podpriečinkoch, ak na to máte práva. |
| `false` | Voľba je nezaškrtnutá. Môžete ju zapnúť. | WebJET ponechá všetky súbory. |

### Obnovenie web stránok a adresárov z koša

Zoznam web stránok ponúka taktiež špeciálnu ikonu ![](recover-button.png ":no-zoom") na obnovenie web stránky alebo celého priečinka z koša. Tieto ikony sa zobrazujú iba za špecifických okolností. Bližšie objasnená logika sa nachádza v sekcii [Obnovenie web stránok a priečinkov z koša](./recover.md)

### Špeciálne ikony

Data tabuľka v zozname stránok obsahuje nasledovné špeciálne ikony:

- <i class="ti ti-eye fa-btn" role="presentation"></i> - Zobraz stránku - po označení jedného alebo viacerých riadkov a kliknutí na ikonu sa otvorí v novom okne/karte zvolená web stránka.
- ![](icon-recursive.png ":no-zoom") - Zobraziť stránky aj z podadresárov - prepnutím prepínača do zapnutej polohy zobrazíte v tabuľke aj web stránky z podadresárov

### Ďalšie akcie a hromadná zmena skupín

Tlačidlo <i class="ti ti-dots" role="presentation"></i> **Ďalšie akcie** nájdete v pravej časti nástrojovej lišty pri obnovení údajov a nastaveniach tabuľky.

![Ponuka Ďalšie akcie v zozname webových stránok](more-actions.png)

Na karte **Aktívne** obsahuje:

- **Pridať značku** – pridá zvolenú značku k označeným stránkam. Zachová ich ostatné značky; už priradenú značku nepridá druhýkrát.
- **Odobrať značku** – odstráni zvolenú značku z označených stránok. Zachová ostatné značky a stránky bez zvolenej značky nezmení.
- **Pridať skupinu používateľov** – pridá zvolenú skupinu k označeným stránkam bez zmeny ostatných priradených skupín používateľov.
- **Odobrať skupinu používateľov** – odstráni zvolenú skupinu z označených stránok. Stránky bez tejto skupiny nezmení.
- **Uložiť ako AB test** – vytvorí B verziu označenej stránky pre [AB testovanie](../apps/abtesting/README.md).
- **Štatistika stránky** – zobrazí [návštevnosť](../apps/stat/README.md) označených stránok. Je dostupná aj v prehľadoch histórie a plánovaného publikovania.
- **Kontrola odkazov a prázdnych stránok** – skontroluje [platnosť odkazov](linkcheck.md) v aktuálnom priečinku a podpriečinkoch a vyhľadá prázdne stránky. Nevyžaduje označenie stránok.
- **Import/Export** – otvorí [import a export web stránok](import-export.md) pre vybraný priečinok. Nevyžaduje označenie stránok.

Ak chcete hromadne zmeniť značku, označte stránky v prvom stĺpci tabuľky, otvorte **Ďalšie akcie** a vyberte pridanie alebo odobratie. V dialógu zvoľte jednu značku a kliknite na **Potvrdiť**. Pri pridávaní sa ponúkajú značky dostupné pre všetky označené stránky. Pri odoberaní sa ponúkajú značky priradené aspoň jednej z nich.

Rovnakým postupom pridáte alebo odoberiete skupinu používateľov. Výber obsahuje spoločne skupiny práv aj e-mailové skupiny spravované v časti **Používatelia → Skupiny používateľov**. Pri odoberaní sa zobrazujú iba skupiny priradené aspoň jednej označenej stránke. Zmena sa prejaví na karte **Prístup** v editore stránky.

Pri stránkach prepojených cez **Kópia web stránky v** sa dostupné aj priradené skupiny vyhodnocujú podľa hlavnej stránky, rovnako ako pri jej editácii.

Zmena vyžaduje právo na editáciu stránok a používa bežné ukladanie vrátane histórie a prípadného schvaľovania. Po uložení sa zoznam obnoví.

### Ikony a farby v stromovej štruktúre a zozname stránok

V stromovej štruktúre priečinkov a stránok sa môžu zobraziť nasledovné typy ikon a farieb:

- <i class="ti ti-folder-filled" role="presentation"></i> plná ikonka priečinku = priečinok je zobrazený v menu
- <i class="ti ti-folder" role="presentation"></i> prázdna ikonka priečinku = nie je nezobrazený v menu
- <i class="ti ti-map-pin" role="presentation"></i> stránka je zobrazená v menu
- <i class="ti ti-map-pin-off" role="presentation"></i> stránka nie je zobrazená v menu
- <i class="ti ti-folder-x" role="presentation"></i> priečinok vidíte v strome, ale nemôžete ho upraviť ani zmazať. Priamo v ňom vidíte iba stránky, ktoré vám správca výslovne pridelil. Po zapnutí možnosti **Zobraziť stránky aj z podadresárov** uvidíte aj stránky z podpriečinkov, ku ktorým máte prístup.
- <i class="ti ti-exclamation-circle" style="color: #E00028;" role="presentation"></i> viacero zrkadlených priečinkov v rovnakom jazyku. Zobrazí sa pri zapnutej voľbe **Zobraziť zrkadlenie**.
- <i class="ti ti-alert-triangle" style="color: #fabd00;" role="presentation"></i> zrkadlené priečinky majú rozdielnu hĺbku vnorenia. Zobrazí sa pri zapnutej voľbe **Zobraziť zrkadlenie**.
- <i class="ti ti-lock" role="presentation"></i> zámok = dostupné len pre prihláseného návštevníka
- <span style="color: #E00028">červená farba</span> = nedostupné pre verejnosť (interný adresár) alebo stránka s vypnutým zobrazením
- <i class="ti ti-star"></i>, **tučné písmo** = hlavná stránka adresára
- <i class="ti ti-external-link"></i> šípka von = stránka je presmerovaná
- <i class="ti ti-eye-off"></i> preškrtnuté oko = stránka sa nedá vyhľadať
- <i class="ti ti-a-b"></i> B variant stránky pre aplikáciu [AB testovanie](../apps/abtesting/README.md)

## Nastavenie zobrazenia stromovej štruktúry

V prípade potreby môžete v stromovej štruktúre kliknutím na ikonu <i class="ti ti-adjustments-horizontal"></i> Nastavenia zobraziť dialógové okno nastavení:

- **ID** - Pred názvom zobrazí aj ID adresára vo forme #ID. Zobrazenie je vhodné, ak potrebujete manuálne do niektorej aplikácie zadať ID priečinka, alebo migrujete stránky medzi prostrediami a potrebujete rýchlo skontrolovať nastavenie vložených aplikácií.
- **Poradie usporiadania** - Za názvom zobrazí poradie usporiadania vo forme (poradie).
- **Web Stránky** - Zobrazí v stromovej štruktúre aj web stránky. **Upozornenie:** znižuje výkon a rýchlosť načítania údajov. Možnosť odporúčame zapnúť len ak potrebujete presúvať web stránky pomocou funkcie `Drag&Drop`.
- **Priečinky stromovej štruktúry ako tabuľku** - Zobrazí kartu Priečinky v datatabuľke. Umožňuje používať funkcie datatabuľky ako hromadné operácie, duplikovať, upraviť v zobrazení mriežky atď. s priečinkami stromovej štruktúry.
- **Zobraziť zrkadlenie** - Na pravom okraji zobrazí odkazy na jazykové verzie a upozornenie na [zlé mapovanie alebo nerovnomerné vnorenie](mirroring/groups.md#stav-previazania). Červená ikona označuje viacnásobné mapovanie rovnakého jazyka, žltá rozdielnu hĺbku vnorenia. Pri súbehu oboch problémov má červená ikona prednosť. Voľba je dostupná používateľom s právom na **Zrkadlenie štruktúry** a zapamätá sa pre prihláseného používateľa. Predvolene je vypnutá.
- **Šírka stromu** - Vyberte pomer šírky stromu a tabuľky (štandardne 4:8) alebo pevnú šírku stromu 120px, 150px, 200px, 250px, 300px, 400px alebo 500px. Pri pevnej šírke sa strom pri zväčšení okna nerozširuje a tabuľka využije zvyšný priestor. Upozornenie: pri niektorých šírkach a nevhodnej veľkosti monitora môže dôjsť k nesprávnemu zobrazeniu nástrojovej lišty/tlačidiel.
- **Zoradiť strom podľa** - Výber parametra adresára, podľa ktorého sa má strom priečinkov usporiadať. Výberové pole podporuje nasledujúce parametre
  - **Priorita**
  - **Názov**
  - **Dátum vytvorenie**
- **Zoradiť strom smerom** - Prepínanie medzi smerom usporiadania stromu priečinkov. Výberom možnosti sa použije smer **Vzostupne** a nezvolením možnosti sa použije smer **Zostupne**.

![](jstree-settings.png)

### Predvolené nastavenie pre používateľov

Ak používateľ ešte neuložil vlastné nastavenie zobrazenia, strom sa zoradí podľa **Poradia usporiadania vzostupne**, teda od najnižšej hodnoty. ID a poradie sa pri názvoch nezobrazujú.

Správca môže predvolené zobrazenie upraviť v sekcii **Nastavenia → Konfigurácia** premennou `webpagesTreeDefaultSettings`. Jej predvolená hodnota je:

```json
{
  "showId": false,
  "showPriority": false,
  "showPages": false,
  "showFoldersDt": false,
  "treeWidth": 4,
  "treeSortType": "priority",
  "treeSortOrderAsc": true,
  "showRealName": false
}
```

Pre predvolené zobrazenie ID a poradia nastavte `showId` a `showPriority` na `true`. Hodnota `treeSortType` môže byť `priority` (poradie usporiadania), `title` (názov) alebo `createDate` (dátum vytvorenia). Hodnota `treeSortOrderAsc: true` znamená vzostupné poradie, `false` zostupné. `treeWidth` určuje počet stĺpcov z dvanástich alebo pevnú šírku v pixeloch podľa možností v dialógovom okne.

## Vyhľadávanie v stromovej štruktúre

Filter nad stromovou štruktúrou Vám umožní rýchle vyhľadávanie priečinkov podľa ich názvu. Vyhľadávanie funguje v **celej stromovej štruktúre**, čiže nie je potrebné otvárať priečinky pre ich prehľadanie. Vyhľadávanie medzi jednotlivými kartami **Aktívne** / **Systémové** / **Zmazané** je oddelené, čiže v karte **Systémové** vyhľadávaním nenájdete priečinky patriace do karty **Zmazané** atď.

![](jstree-search-form.png)

Po zadaní hodnoty do poľa sa filtrovanie spustí stlačením klávesy `Enter` alebo ikony ![](jstree-search-button.png ":no-zoom"). Pre lepší prehľad kde sa nájdený priečinok nachádza, zobrazujeme celú cestu až ku koreňovému priečinku. Každý priečinok vyhovujúci hľadanému výrazu je zvýraznený.

![](jstree-search-result.png)

Vyhľadávanie sa zruší stlačením tlačidla ![](jstree-search-cancel-button.png ":no-zoom") alebo ak skúsite vyhľadať prázdny reťazec.

!>**Upozornenie:** Ak máte aktívne vyhľadávanie (práve ste vyhľadávali nejaký reťazec) v jednej karte, tak pri prepnutí do druhej karty sa vyhľadávanie zruší. Čiže vyhľadávaný reťazec napr. "blog" sa pri prepnutí do inej karty odstráni z poľa.
