# Klonovanie štruktúry

Pomocou Klonovania štruktúry môžeme naklonovať celý obsah adresára v stránkach do iného adresára bez potreby znovu vytvárania celej adresárovej štruktúry. Táto možnosť je dostupná v sekcií **Web stránky** ako **Klonovanie štruktúry**. Po výbere tejto možnosti sa zobrazí okno k akcií klonovania. Typicky sa používa na vytvorenie novej jazykovej mutácie web sídla z existujúcej verzie. Jazyk sa preberie z nastavenia zdrojového a cieľového priečinka.

![](clone_structure_set_translator.png)

Pre vykonanie akcie klonovania je potrebné zadať ID zdrojového priečinka (ktorý priečinok klonujeme) a ID cieľového priečinka (kam na naklonuje zdrojový priečinok). ID priečinkov môžete zadať priamo, ak si ich pamätáte, alebo môže využiť možnosť **Vybrať**, ktorá otvorí nové okno so stromovou štruktúrou priečinkov, kde si konkrétny priečinok volíte kliknutím na jeho názov.

Klonovanie využíva [Zrkadlenie štruktúry](../docmirroring/README.md) a [Automatický preklad](../../../admin/setup/translation.md). Na čas klonovania sa vytvorí dočasné prepojenie zdrojového a cieľového priečinka platné iba pre túto operáciu. Do konfiguračnej premennej `structureMirroringConfig` sa uloží len pri zvolení možnosti **Po naklonovaní ponechať aktívne zrkadlenie štruktúry**. Súbežné úpravy iných stránok používajú pôvodné nastavenia zrkadlenia.

Do cieľového priečinka sa naklonujú všetky podpriečinky aj s web stránkami. Ak je nastavený prekladač, obsah sa preloží podľa jazykov zdrojového a cieľového priečinka. Klonované stránky preberajú nastavenie zobrazovania zo zdroja a priečinky preberajú spôsob zobrazenia v menu; voľba `structureMirroringDisabledOnCreate` ich pri klonovaní neskrýva.

## Možnosti

### ID zdrojového adresára

Nastavte ID priečinka z ktorého sa bude klonovať.

### ID cieľového adresára

Nastavte ID priečinka do ktorého sa bude klonovať. V tomto priečinku sa vytvoria stránky a pod-priečinky podľa zdrojového priečinka.

Zdrojový a cieľový priečinok musia byť rôzne a nesmú byť navzájom vnorené.

Pri jednorazovom klonovaní vyberte cieľový priečinok, v ktorom nemá ID zrkadlenia samotný priečinok ani žiadna z jeho stránok či podpriečinkov. Ak zdrojový priečinok nemá ID zrkadlenia, tá istá podmienka platí aj pre jeho obsah. WebJET v hlásení uvedie, ktorý priečinok treba zmeniť.

### Ponechať aktívne zrkadlenie

Možnosť **Po naklonovaní ponechať aktívne zrkadlenie štruktúry** vyžaduje licencovaný modul [Zrkadlenie](../docmirroring/README.md) a právo na jeho používanie. Ak ju zvolíte, nové stránky a priečinky sa budú prenášať medzi zdrojom a cieľom aj po dokončení klonovania. Na jednorazové naklonovanie stačí právo na klonovanie a úpravu oboch priečinkov.

Nastavenie môžete rozpojiť aj neskôr úpravou konf. premennej `structureMirroringConfig` z ktorej vymažete riadok s nastavenými ID priečinkov.

### Ponechať URL adresu

Zvolením možnosti **Ponechať URL adresu** za bezpečí, že sa URL adresa stránok a priečinkov nebude prekladať do jazykovej mutácie cieľového priečinka. To znamená, že nová jazyková mutácia bude mať **rovnaké URL adresy ale iný prefix, ktorým tieto adresy začínajú**.

Príklad:
Majme priečinky SK (s nastaveným slovenským jazykom) a EN (s nastaveným slovenským jazykom).
Priečinok SK obsahuje pod-priečinok **majetok**, ktorý má hlavnú stránku s rovnakým názvom. Adresa takejto stránky je **/sk/majetok/**.
Ak použijeme klonovanie štruktúry **bez ponechania URL**, z priečinka SK do priečinka EN, kópia tejto stránky bude mať URL **/en/property/**.
Ak použijeme klonovanie štruktúry **s ponechaním URL**, z priečinka SK do priečinka EN, kópia tejto stránky bude mať URL **/en/majetok/**. Ako vidíme, url nebola preložená, zmenil sa iba prefix zo /sk na /en, čo reprezentuje nadradený priečinok.

![](clone_structure_result.png)

## Prekladač

Nakoľko klonovanie využíva [Automatický preklad](../../../admin/setup/translation.md), zobrazuje sa informácia, aký prekladač je nakonfigurovaný a koľko voľných znakov na preklad ešte ostáva. Ak žiaden prekladač nakonfigurovaný nie je (napr ak nie je zadaný licenčný kľúč pre prekladač `DeepL`) alebo už neostávajú žiadne voľné znaky na preklad, budeme pri klonovaní upozornený. V takom prípade sa **nebude** automaticky prekladať klonovaná štruktúra.

![](clone_structure_no_set_translator.png)

## Zrušenie zrkadlenia

Okno ponúka možnosť [zrušiť zrkadlenie](../docmirroring/README.md) zvoleného priečinka. Stačí a v dolnej časti okna zvolíte priečinok a stlačíte tlačidlo <button class="btn btn-sm btn-outline-secondary" type="button">Zrušiť zrkadlenie</button>. Následne sa pre zvolený priečinok, všetky podpriečinky ako ich stránky vymaže hodnota `sync_id`, ktorá zabezpečovala zrkadlenie.

Na zrušenie zrkadlenia potrebujete právo na **Klonovanie štruktúry** a právo upravovať zvolený priečinok aj všetky jeho podpriečinky. Pri zapnutom oddelení domén musí celá vybraná štruktúra patriť do aktuálne zvolenej domény. Ak je zapnutá kontrola prístupu k stránkam podľa používateľských skupín, overí sa aj prístup ku každej stránke v tejto štruktúre. Ak niektorá kontrola zlyhá, operácia sa odmietne a prepojenia zostanú zachované.

![](clone_structure_undo_sync.png)

!>**Upozornenie:** počas akcie rušenia zrkadlenia sa nebude dať spustiť klonovanie, nakoľko tieto akcie by spolu kolidovali.
