# Voliteľné polia

Na karte **Nastavenia → Dátové tabuľky → Voliteľné polia** nastavíte typ poľa, popis, nápovedu, možnosti a povinnosť vyplnenia. Nastavenia sa ukladajú pre aktuálne zvolenú doménu. Na prístup potrebujete oprávnenie **Dátové tabuľky** (`dataTablesConfig`).

Na presun poľa na inú kartu alebo zmenu jeho zobrazenia použite [Nastavenia polí](fields-settings.md). Vlastnú kartu vytvoríte cez [Nastavenia kariet](tabs-settings.md).

Vo videu uvidíte, ako pre konkrétnu webovú stránku nastavíte povinné pole **Typ služby** s nápovedou a ako redaktor vyberie jednu z možností z číselníka.

<div class="video-container">
    <iframe width="790" height="444" src="https://www.youtube.com/embed/kYG86QHoTho" title="Ako nastaviť vlastné polia priamo v administrácii WebJET CMS" frameborder="0" allow="accelerometer; autoplay; clipboard-write; encrypted-media; gyroscope; picture-in-picture" allowfullscreen></iframe>
</div>

Na obrázku je stĺpec **Použiť pre entitu** skrytý, aby boli viditeľné všetky obmedzenia.

![Voliteľné polia v nastaveniach dátových tabuliek](custom-fields-settings-datatable.png)

## Stĺpce tabuľky

Tabuľka obsahuje nasledovné stĺpce:

| Stĺpec | Popis |
| --- | --- |
| **Použiť pre entitu** | Názov triedy entity (napr. `sk.iway.iwcm.doc.DocDetails`), pre ktorú sa nastavenie aplikuje. Pole podporuje autocomplete - po zadaní aspoň 1 znaku sa zobrazia návrhy dostupných entít, ktoré využívajú voliteľné polia. |
| **Voliteľné pole** | Písmeno abecedy (A-Z), ktorým sa identifikuje voliteľné pole. V nastaveniach polí zodpovedá názvom `fieldA`, `fieldB` atď.; v prekladových kľúčoch sa používa zápis `field_A`, `field_B`. |
| **ID entity** | ID konkrétneho záznamu, napríklad stránky. Ak ho nevyplníte, nastavenie platí pre všetky záznamy danej triedy, ktoré spĺňajú podmienky na karte [Závislé od](#karta-závislé-od). |
| **Typ poľa** | Typ voliteľného poľa (napr. `text`, `textarea`, `boolean`, `number` atď.). |
| **Popis poľa** | Popis (label), ktorý sa zobrazí pri voliteľnom poli v editore (môžete zadať prekladový kľúč). |
| **Tooltip poľa** | Text nápovedy, ktorý sa zobrazí po prejdení myšou ponad ikonu <i class="ti ti-info-circle"></i>. |
| **Povinné pole** | Ak je nastavené na `true`, pole bude povinné a pri uložení entity sa skontroluje, či je vyplnené. |

![Povinné výberové pole C s názvom Operačný systém](custom-fields-settings-editor.png)

## Podporované typy poľa

V poli **Typ poľa** sú dostupné typy:

| Typ | Zobrazenie | Výber |
| --- | --- | --- |
| `text` | Textové pole | Jednohodnotové |
| `textarea` | Textová oblasť (viac riadkov) | Jednohodnotové |
| `jsoneditor` | Editor JSON hodnôt s číslami riadkov, formátovaním a validáciou | Jednohodnotové |
| `select` | Výberové pole (dropdown) | Jednohodnotové |
| `multiselect` | Výberové pole s možnosťou výberu viacerých hodnôt | Viachodnotové (hodnoty oddelené `\|`) |
| `radio` | Zoznam rádio tlačidiel | Jednohodnotové |
| `checkbox` | Zoznam zaškrtávacích polí | Viachodnotové (hodnoty oddelené `\|`) |
| `boolean` | Prepínač áno/nie | Jednohodnotové |
| `number` | Číselné pole | Jednohodnotové |
| `date` | Výber dátumu | Jednohodnotové |
| `autocomplete` | Textové pole s návrhmi | Jednohodnotové |
| `image` | Výber obrázka | Jednohodnotové |
| `link` | Výber odkazu | Jednohodnotové |
| `json_group` | Výber priečinku webových stránok | Jednohodnotové |
| `json_doc` | Výber webovej stránky | Jednohodnotové |
| `dir` | Výber priečinku súborového systému | Jednohodnotové |
| `docsIn` | Výber existujúcej stránky z adresára | Jednohodnotové |
| `uuid` | Automaticky generovaný unikátny identifikátor | Jednohodnotové |
| `color` | Výber farby vrátane priesvitnosti | Jednohodnotové |
| `none` | Editor pole skryje a pri úprave záznamu zachová jeho hodnotu | — |

!>**Upozornenie:** Typ `enumeration` už nie je samostatne dostupný typ poľa v tabuľke. Prepojenie na číselník sa nastavuje ako **zdroj možností** pri typoch `select`, `multiselect`, `radio` a `checkbox` (viď [Zdroj možností](#zdroj-možností)).

## Nastavenia podľa typu

Pri zmene typu poľa sa v editore dynamicky zobrazia doplnkové polia, ktoré patria len k danému typu:

| Typ poľa | Doplnkové nastavenia |
| --- | --- |
| `text` | **Maximálna dĺžka textu**, **Dĺžka textu pre zobrazenie varovania**, **Text varovania** |
| `select`, `multiselect`, `radio`, `checkbox` | **Zdroj možností** (prepínač **Statické možnosti** / **Číselník**) |
| `autocomplete` | zoznam možností (editor typu `OPTIONS_SIMPLE`, riadky s jednou hodnotou) |
| `docsIn` | **Výber priečinka webových stránok** (určí zdroj stránok pre výber) |

### Správanie povinného poľa podľa typu

Ak je pri typoch `select`, `docsIn`, `json_group`, `json_doc` vypnuté **Povinné pole**, editor automaticky ponúkne aj prázdnu hodnotu. Pri typoch `radio` a `checkbox` vypnuté povinné pole znamená, že používateľ nemusí vybrať žiadnu možnosť.

Pri type `jsoneditor` sa prázdny vstup riadi nastavením **Povinné pole** a vyplnený vstup musí obsahovať práve jednu JSON hodnotu: objekt, pole, reťazec, číslo, `true`, `false` alebo `null`. Chyba zablokuje uloženie v editore aj na serveri. Podporovanú syntax, formátovanie a kapacitu databázových stĺpcov opisuje dokumentácia [Editor JSON](../../developer/datatables-editor/customfields.md#json-editor).

### Zdroj možností

Pri typoch `select`, `multiselect`, `radio` a `checkbox` si viete zmeniť zdroj možností pomocou prepínača **Zdroj možností**:

- **Statické možnosti** - zobrazí pole **Možnosti** so stĺpcami **Názov** a **Hodnota**. Používa sa pre pevný zoznam možností zadaný priamo v nastavení.
- **Číselník** - zobrazí pole **Prepojenie na číselník** s nastavením `ID číselníka`, `label` stĺpca a `value` stĺpca. Možnosti sa načítajú dynamicky z vybraného číselníka.

#### Statické možnosti

V poli **Možnosti** zadajte do stĺpca **Názov** text zobrazený používateľovi a do stĺpca **Hodnota** hodnotu, ktorá sa uloží. Tlačidlom **Pridať** doplníte ďalší riadok, ikonou koša možnosť odstránite. Napríklad:

| Názov | Hodnota |
| --- | --- |
| Slovensko | sk |
| Česko | cz |
| Rakúsko | at |

#### Prepojenie na číselník

Pri výbere zdroja **Číselník** sa zobrazí pole **Prepojenie na číselník**, kde sa nastavuje:

- **ID** určuje typ číselníka, z ktorého sa načítajú možnosti.
- **Názov** určuje stĺpec so zobrazeným textom (predvolene `string1`).
- **Hodnota** určuje stĺpec s hodnotou, ktorá sa uloží (predvolene `string1`).

Môžete použiť ktorúkoľvek vlastnosť z číselníka: `string1` až `string12`, `decimal1` až `decimal4`, `boolean1` až `boolean4`, `date1` až `date4`, `id`.

### Rozdiel medzi select/multiselect a radio/checkbox

Typy `select` a `radio` umožňujú výber práve jednej hodnoty, ale líšia sa zobrazením:

- **`select`** - zobrazí sa ako rozbaľovací zoznam (dropdown)
- **`radio`** - zobrazí sa ako zoznam rádio tlačidiel, všetky možnosti sú viditeľné naraz

Typy `multiselect` a `checkbox` umožňujú výber viacerých hodnôt:

- **`multiselect`** - zobrazí sa ako rozbaľovací zoznam s možnosťou výberu viacerých položiek
- **`checkbox`** - zobrazí sa ako zoznam zaškrtávacích polí, všetky možnosti sú viditeľné naraz

Pri viachodnotových typoch (`multiselect`, `checkbox`) sa vybrané hodnoty ukladajú do poľa oddelené znakom `|`.

### Spätná kompatibilita s typom enumeration

Staršie záznamy s typom `enumeration` sa pri otvorení v editore automaticky zobrazia ako typ `select` so zdrojom možností `Číselník`. Po ich najbližšom uložení sa typ uloží ako `select`. Pôvodná konfigurácia číselníka zostane zachovaná.

## Karta Závislé od

Na karte **Závislé od** určíte, pre ktoré šablóny alebo inštalácie nastavenie platí. **Musia byť splnené všetky vyplnené podmienky** vrátane **ID entity** na karte **Základné**. Prázdne pole ani číselné ID `0` výber neobmedzujú.

| Pole | Ako ho vyplniť |
| --- | --- |
| **Závislé od entity** | Pre webové stránky (`DocDetails`) zadajte `sk.iway.iwcm.doc.TemplateDetails`. Ak nevyberiete skupinu ani nezadáte ID šablóny, pravidlo platí pre každú stránku s dostupnou šablónou. |
| **ID závislej entity** | Zadajte ID jednej šablóny, napríklad `6`. |
| **Skupina šablón** | Pri závislosti od `TemplateDetails` vyberte skupinu, ak chcete rovnaké nastavenie pre všetky jej šablóny. |
| **Názov inštalácie** | Pre ľubovoľnú entitu môžete zadať názov inštalácie (najviac 128 znakov). WebJET ho uloží malými písmenami bez medzier na začiatku a na konci. Porovnáva ho s hodnotou `Constants.getInstallName()` bez rozlišovania veľkosti písmen. Táto hodnota môže vychádzať aj z aliasu domény. |

V tomto príklade bude pole **Operačný systém** povinné iba pre stránky so šablónou zo skupiny `default` v inštalácii `demo`.

1. Na karte **Základné** vyberte entitu `sk.iway.iwcm.doc.DocDetails`, nechajte **ID entity** prázdne a zapnite **Povinné pole**.
2. Na karte **Závislé od** zadajte do poľa **Závislé od entity** triedu `sk.iway.iwcm.doc.TemplateDetails`.
3. Vyberte skupinu `default` a do poľa **Názov inštalácie** zadajte `demo`.

![Skupina šablón default a inštalácia demo so zablokovaným poľom ID závislej entity](custom-fields-settings-editor-bonus.png)

Po výbere skupiny sa **ID závislej entity** zablokuje a naopak. Ak chcete prejsť zo skupiny na jednu šablónu, najprv zrušte výber skupiny. Pri zmene závislej entity na inú triedu sa skupina skryje a vymaže. Ak WebJET nenájde požadovanú šablónu alebo jej skupinu, pravidlo sa nepoužije.

Pre zdieľané entity, napríklad [položky číselníka](../../redactor/apps/enumeration/README.md#karta-typy-reťazcových-polí), uložte pravidlo s názvom inštalácie v spoločnej doméne.

Po zmene [šablóny stránky](../../redactor/webpages/editor/README.md#karta-šablóna) (`tempId`) **stránku uložte a znova otvorte**. Editor načíta voliteľné polia podľa novej šablóny až pri opätovnom otvorení.

WebJET kontroluje povinné polia novej šablóny už pri ukladaní. Ak pôvodná šablóna takéto pole skrýva a pole je prázdne, redaktor stránku nemôže uložiť. Preto umožnite redaktorom vyplniť tieto polia aj v pôvodnej šablóne. Pre nové stránky nastavte vhodnú predvolenú šablónu v priečinku.

Ak je výber šablóny v [Nastaveniach polí](fields-settings.md) skrytý alebo má zakázané úpravy, WebJET pri kontrole polí použije šablónu upravovanej verzie stránky.

## Priorita nastavení

Pre každé písmeno poľa sa použije jedno z vyhovujúcich pravidiel. Nasledujúci zoznam uvádza bežné prípady od najnižšej po najvyššiu prioritu.

1. **Globálne nastavenie** bez obmedzení.
2. **Názov inštalácie**.
3. **ID entity**.
4. **Závislosť od šablóny** bez určenia skupiny alebo ID.
5. **Skupina šablón**.
6. **Konkrétna šablóna** podľa ID závislej entity.

Pri kombinovaných pravidlách sa porovnávajú vyplnené obmedzenia v poradí **ID závislej entity → Závislé od entity → Skupina šablón → ID entity → Názov inštalácie**. Prvé odlišné obmedzenie rozhodne v prospech záznamu, ktorý ho má vyplnené. Nastavenie pre konkrétnu šablónu tak naďalej prepisuje nastavenie pre konkrétnu stránku. Pri rovnakej šablóne vyhrá pravidlo s ďalším zodpovedajúcim obmedzením.

### Kontrola pred aktualizáciou

Skontrolujte staršie pravidlá pre webové stránky, najmä ak určujú povinné polia.

- Ak pravidlo obsahuje šablónu aj **ID entity**, po aktualizácii platí len pre uvedenú stránku s danou šablónou. Ak má platiť pre všetky stránky s touto šablónou, vymažte **ID entity**.
- Pravidlo s triedou `TemplateDetails` bez **ID závislej entity** sa predtým neuplatňovalo. Teraz platí pre všetky stránky s dostupnou šablónou, ktoré spĺňajú ostatné podmienky.
- Samostatné **ID závislej entity** sa predtým ignorovalo. Teraz sa musí zhodovať s ID šablóny stránky. Ak má byť pravidlo nezávislé od šablóny, vymažte ho.

## Úpravy a import

Vyberte jeden alebo viac riadkov a kliknite na **Upraviť**. Priama úprava buniek nie je dostupná. Pri hromadnej úprave si každý záznam zachová hodnoty, ktoré nezmeníte. Ak majú vybrané záznamy rôzne triedy závislej entity, voľbou **Vrátiť zmeny** obnovíte pri každom zázname pôvodnú triedu aj skupinu šablón.

V dialógu zrušíte obmedzenie vyprázdnením poľa. Rovnako môžete vymazať popis, tooltip, text varovania či limity dĺžky textu.

Pri **aktualizácii importom** sa zachovajú hodnoty vo vynechaných stĺpcoch aj obmedzenia s prázdnou bunkou. Číselné obmedzenie zrušíte hodnotou `0`. Ak napríklad meníte skupinu na jednu šablónu, do stĺpca **Skupina šablón** zadajte `0` a do **ID závislej entity** zadajte `6`. Prázdna bunka by zachovala skupinu a riadok by obsahoval obe obmedzenia. Názov inštalácie a triedu závislej entity vymažte v dialógu **Upraviť**.

## Validácia

V každej doméne musí byť kombinácia polí **Použiť pre entitu**, **Voliteľné pole**, **ID entity** a všetkých obmedzení na karte **Závislé od** jedinečná. Pred uložením hromadnej úpravy WebJET kontroluje duplicity aj medzi vybranými riadkami.

Aj pri importe WebJET odmietne skupinu šablón bez závislosti od `TemplateDetails` alebo skupinu zadanú spolu s **ID závislej entity**. Chybu priradí k príslušnému riadku súboru.

## Povinné polia

Ak je pre voliteľné pole zapnutý príznak `Povinné pole`, systém automaticky:

- Označí pole ako povinné v editore (zobrazí sa vizuálne označenie povinného poľa).
- Pri ukladaní entity skontroluje, či je pole vyplnené. Ak nie je, zobrazí chybovú hlášku a uloženie sa nepovolí.

Pre typy `checkbox` sa kontrola povinnosti vyhodnocuje tak, že musí byť zaškrtnutá aspoň jedna možnosť. Pre typy `radio` musí byť vybraná práve jedna možnosť.
