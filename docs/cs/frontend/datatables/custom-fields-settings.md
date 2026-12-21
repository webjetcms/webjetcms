# Volitelná pole

Na kartě **Nastavení → Datové tabulky → Volitelná pole** nastavíte typ pole, popis, nápovědu, možnosti a povinnost vyplnění. Nastavení se ukládají pro aktuálně zvolenou doménu. Pro přístup potřebujete oprávnění **Datové tabulky** (`dataTablesConfig`).

Pro přesun pole na jinou kartu nebo změnu jeho zobrazení použijte [Nastavení polí](fields-settings.md). Vlastní kartu vytvoříte v [Nastavení karet](tabs-settings.md).

Ve videu uvidíte, jak pro konkrétní webovou stránku nastavit povinné pole **Typ služby** s nápovědou a jak redaktor vybere jednu z možností z číselníku.

<div class="video-container">
    <iframe width="790" height="444" src="https://www.youtube.com/embed/kYG86QHoTho" title="Jak nastavit volitelná pole v administraci WebJET CMS" frameborder="0" allow="accelerometer; autoplay; clipboard-write; encrypted-media; gyroscope; picture-in-picture" allowfullscreen></iframe>
</div>

Na obrázku je sloupec **Použít pro entitu** skrytý, aby byla vidět všechna omezení.

![Volitelná pole v nastavení datových tabulek](custom-fields-settings-datatable.png)

## Sloupce tabulky

Tabulka obsahuje následující sloupce:

| Sloupec | Popis |
| --- | --- |
| **Použít pro entitu** | Název třídy entity (např. `sk.iway.iwcm.doc.DocDetails`), pro kterou se nastavení aplikuje. Pole podporuje autocomplete - po zadání alespoň 1 znaku se zobrazí návrhy dostupných entit, které využívají volitelná pole. |
| **Volitelné pole** | Písmeno abecedy (A–Z), které označuje volitelné pole. V nastavení polí odpovídá názvům `fieldA`, `fieldB` atd. V překladových klíčích se používá zápis `field_A`, `field_B`. |
| **ID entity** | ID konkrétního záznamu, například stránky. Pokud ho nevyplníte, nastavení platí pro všechny záznamy dané třídy, které splňují podmínky na kartě [Závislé na](#karta-závislé-na). |
| **Typ pole** | Typ volitelného pole (např. `text`, `textarea`, `boolean`, `number` atd.). |
| **Popis pole** | Popis (label), který se zobrazí u volitelného pole v editoru (můžete zadat překladový klíč). |
| **Tooltip pole** | Text nápovědy, který se zobrazí po najetí myší přes ikonu<i class="ti ti-info-circle"></i> . |
| **Povinné pole** | Pokud je nastaveno na `true`, pole bude povinné a při uložení entity se zkontroluje, zda je vyplněno. |

![Povinné výběrové pole C s názvem Operační systém](custom-fields-settings-editor.png)

## Podporované typy pole

V poli **Typ pole** jsou dostupné typy:

| Typ | Zobrazení | Výběr |
| --- | --- | --- |
| `text` | Textové pole | Jednohodnotové |
| `textarea` | Textová oblast (více řádků) | Jednohodnotové |
| `jsoneditor` | Editor JSON hodnot s čísly řádků, formátováním a validací | Jednohodnotové |
| `select` | Výběrové pole (dropdown) | Jednohodnotové |
| `multiselect` | Výběrové pole s možností výběru více hodnot | Vícehodnotové (hodnoty oddělené `\|`) |
| `radio` | Seznam rádio tlačítek | Jednohodnotové |
| `checkbox` | Seznam zaškrtávacích polí | Vícehodnotové (hodnoty oddělené `\|`) |
| `boolean` | Přepínač ano/ne | Jednohodnotové |
| `number` | Číselné pole | Jednohodnotové |
| `date` | Výběr data | Jednohodnotové |
| `autocomplete` | Textové pole s návrhy | Jednohodnotové |
| `image` | Výběr obrázku | Jednohodnotové |
| `link` | Výběr odkazu | Jednohodnotové |
| `json_group` | Výběr složky webových stránek | Jednohodnotové |
| `json_doc` | Výběr webové stránky | Jednohodnotové |
| `dir` | Výběr složky souborového systému | Jednohodnotové |
| `docsIn` | Výběr stávající stránky z adresáře | Jednohodnotové |
| `uuid` | Automaticky generovaný unikátní identifikátor | Jednohodnotové |
| `color` | Výběr barvy včetně průsvitnosti | Jednohodnotové |
| `none` | Pole se nezobrazí | — |

!>**Upozornění:** Typ `enumeration` již není samostatně dostupný typ pole v tabulce. Propojení na číselník se nastavuje jako **zdroj možností** u typů `select`, `multiselect`, `radio` a `checkbox` (viz [Zdroj možností](#zdroj-možností)).

## Nastavení podle typu

Při změně typu pole se v editoru dynamicky zobrazí doplňková pole, která patří pouze k danému typu:

| Typ pole | Doplňková nastavení |
| --- | --- |
| `text` | **Maximální délka textu**, **Délka textu pro zobrazení varování**, **Text varování** |
| `select`, `multiselect`, `radio`, `checkbox` | **Zdroj možností** (přepínač **Statické možnosti** / **Číselník**) |
| `autocomplete` | seznam možností (editor typu `OPTIONS_SIMPLE`, řádky s jednou hodnotou) |
| `docsIn` | **Výběr složky webových stránek** (určí zdroj stránek pro výběr) |

### Chování povinného pole podle typu

Pokud je u typů `select`, `docsIn`, `json_group`, `json_doc` vypnuto **Povinné pole**, editor automaticky nabídne i prázdnou hodnotu. U typů `radio` a `checkbox` vypnuté povinné pole znamená, že uživatel nemusí vybrat žádnou možnost.

U typu `jsoneditor` se prázdný vstup řídí nastavením **Povinné pole** a vyplněný vstup musí obsahovat právě jednu JSON hodnotu: objekt, pole, řetězec, číslo, `true`, `false` nebo `null`. Chyba zablokuje uložení v editoru i na serveru. Podporovanou syntaxi, formátování a kapacitu databázových sloupců popisuje dokumentace [Editor JSON](../../developer/datatables-editor/customfields.md#json-editor).

### Zdroj možností

U typů `select`, `multiselect`, `radio` a `checkbox` si umíte změnit zdroj možností pomocí přepínače **Zdroj možností**:

- **Statické možnosti** - zobrazí pole **Možnosti** se sloupci **Název** a **Hodnota**. Používá se pro pevný seznam možností zadaný přímo v nastavení.
- **Číselník** - zobrazí pole **Propojení na číselník** s nastavením `ID číselníku`, `label` sloupce a `value` sloupce. Možnosti se načtou dynamicky z vybraného číselníku.

#### Statické možnosti

V poli **Možnosti** zadejte do sloupce **Název** text zobrazený uživateli a do sloupce **Hodnota** hodnotu, která se uloží. Tlačítkem **Přidat** doplníte další řádek, ikonou koše možnost odstraníte. Například:

| Název | Hodnota |
| --- | --- |
| Slovensko | sk |
| Česko | cz |
| Rakousko | at |

#### Propojení na číselník

Při výběru zdroje **Číselník** se zobrazí pole **Propojení na číselník**, kde se nastavuje:

- **ID** určuje typ číselníku, ze kterého se načítají možnosti.
- **Název** určuje sloupec se zobrazeným textem (výchozí `string1`).
- **Hodnota** určuje sloupec s hodnotou, která se uloží (výchozí `string1`).

Můžete použít kteroukoli vlastnost z číselníku: `string1` až `string12`, `decimal1` až `decimal4`, `boolean1` až `boolean4`, `date1` až `date4`, `id`.

### Rozdíl mezi select/multiselect a radio/checkbox

Typy `select` a `radio` umožňují výběr právě jedné hodnoty, ale liší se zobrazením:

- **`select`** - zobrazí se jako rozbalovací seznam (dropdown)
- **`radio`** - zobrazí se jako seznam rádio tlačítek, všechny možnosti jsou viditelné najednou

Typy `multiselect` a `checkbox` umožňují výběr více hodnot:

- **`multiselect`** - zobrazí se jako rozbalovací seznam s možností výběru více položek
- **`checkbox`** - zobrazí se jako seznam zaškrtávacích polí, všechny možnosti jsou viditelné najednou

U vícehodnotových typů (`multiselect`, `checkbox`) se vybrané hodnoty ukládají do pole oddělené znakem `|`.

### Zpětná kompatibilita s typem enumeration

Starší záznamy s typem `enumeration` se při otevření v editoru automaticky zobrazí jako typ `select` se zdrojem možností `Číselník`. Po jejich nejbližším uložení se typ uloží jako `select`. Původní konfigurace číselníku zůstane zachována.

## Karta Závislé na

Na kartě **Závislé na** určíte, pro které šablony nebo instalace nastavení platí. **Musí být splněny všechny vyplněné podmínky** včetně **ID entity** na kartě **Základní**. Prázdné pole ani číselné ID `0` výběr neomezují.

| Pole | Jak ho vyplnit |
| --- | --- |
| **Závislé na entitě** | Pro webové stránky (`DocDetails`) zadejte `sk.iway.iwcm.doc.TemplateDetails`. Pokud nevyberete skupinu ani nezadáte ID šablony, pravidlo platí pro každou stránku s dostupnou šablonou. |
| **ID závislé entity** | Zadejte ID jedné šablony, například `6`. |
| **Skupina šablon** | Při závislosti na `TemplateDetails` vyberte skupinu, pokud chcete stejné nastavení pro všechny její šablony. |
| **Název instalace** | Pro libovolnou entitu můžete zadat název instalace (nejvýše 128 znaků). WebJET ho uloží malými písmeny bez mezer na začátku a na konci. Porovnává ho s hodnotou `Constants.getInstallName()` bez rozlišení velikosti písmen. Tato hodnota může vycházet i z aliasu domény. |

V tomto příkladu bude pole **Operační systém** povinné pouze pro stránky se šablonou ze skupiny `default` v instalaci `demo`.

1. Na kartě **Základní** vyberte entitu `sk.iway.iwcm.doc.DocDetails`, ponechte **ID entity** prázdné a zapněte **Povinné pole**.
2. Na kartě **Závislé na** zadejte do pole **Závislé na entitě** třídu `sk.iway.iwcm.doc.TemplateDetails`.
3. Vyberte skupinu `default` a do pole **Název instalace** zadejte `demo`.

![Skupina šablon default a instalace demo se zablokovaným polem ID závislé entity](custom-fields-settings-editor-bonus.png)

Výběrem skupiny se zablokuje **ID závislé entity** a naopak. Pokud chcete přejít ze skupiny na jednu šablonu, nejprve zrušte výběr skupiny. Při změně závislé entity na jinou třídu se skupina skryje a vymaže. Pokud WebJET nenajde požadovanou šablonu nebo její skupinu, pravidlo se nepoužije.

Pro sdílené entity, například [položky číselníku](../../redactor/apps/enumeration/README.md#karta-typy-řetězcových-polí), uložte pravidlo s názvem instalace ve společné doméně.

Editor stránky načte volitelná pole při otevření. Pokud během úpravy změníte šablonu, při ukládání už platí povinná pole nové šablony. Ponechte proto tato pole viditelná i v původní šabloně. Pro nové stránky nastavte vhodnou výchozí šablonu ve složce.

## Priorita nastavení

Pro každé písmeno pole se použije jedno z vyhovujících pravidel. Následující seznam uvádí běžné případy od nejnižší po nejvyšší prioritu.

1. **Globální nastavení** bez omezení.
2. **Název instalace**.
3. **ID entity**.
4. **Závislost na šabloně** bez určení skupiny nebo ID.
5. **Skupina šablon**.
6. **Konkrétní šablona** podle ID závislé entity.

U kombinovaných pravidel WebJET porovnává omezení v pořadí **ID závislé entity → Závislé na entitě → Skupina šablon → ID entity → Název instalace**. Při prvním rozdílu má přednost pravidlo s vyplněnou hodnotou. Pravidlo pro konkrétní šablonu má proto přednost před pravidlem pro konkrétní stránku. Při stejné šabloně má přednost pravidlo, které navíc odpovídá ID stránky.

### Kontrola před aktualizací

Zkontrolujte starší pravidla pro webové stránky, zejména pokud určují povinná pole.

- Pokud pravidlo obsahuje šablonu i **ID entity**, po aktualizaci platí pouze pro uvedenou stránku s danou šablonou. Má-li platit pro všechny stránky s touto šablonou, vymažte **ID entity**.
- Pravidlo s třídou `TemplateDetails` bez **ID závislé entity** se dříve neuplatňovalo. Nyní platí pro všechny stránky s dostupnou šablonou, které splňují ostatní podmínky.
- Samostatné **ID závislé entity** se dříve ignorovalo. Nyní se musí shodovat s ID šablony stránky. Pokud má být pravidlo nezávislé na šabloně, toto ID vymažte.

## Úpravy a import

Vyberte jeden nebo více řádků a klikněte na **Upravit**. Přímá úprava buněk není dostupná. Při hromadné úpravě si každý záznam zachová hodnoty, které nezměníte. Pokud mají vybrané záznamy různé třídy závislé entity, volbou **Vrátit změny** obnovíte u každého záznamu původní třídu i skupinu šablon.

V dialogu zrušíte omezení vyprázdněním pole. Stejně můžete vymazat popis, tooltip, text varování nebo limity délky textu.

Při **aktualizaci importem** se zachovají hodnoty ve vynechaných sloupcích i omezení s prázdnou buňkou. Číselné omezení zrušíte hodnotou `0`. Pokud například měníte skupinu na jednu šablonu, do sloupce **Skupina šablon** zadejte `0` a do **ID závislé entity** zadejte `6`. Prázdná buňka by zachovala skupinu a řádek by obsahoval obě omezení. Název instalace a třídu závislé entity vymažte v dialogu **Upravit**.

## Validace

V každé doméně musí být kombinace polí **Použít pro entitu**, **Volitelné pole**, **ID entity** a všech omezení na kartě **Závislé na** jedinečná. Před uložením hromadné úpravy WebJET kontroluje duplicity i mezi vybranými řádky.

I při importu WebJET odmítne skupinu šablon bez závislosti na `TemplateDetails` nebo skupinu zadanou spolu s **ID závislé entity**. Chybu přiřadí k příslušnému řádku souboru.

## Povinná pole

Pokud je pro volitelné pole zapnut příznak `Povinné pole`, systém automaticky:

- Označí pole jako povinné v editoru (zobrazí se vizuální označení povinného pole).
- Při ukládání entity zkontroluje, zda je pole vyplněno. Pokud není, zobrazí chybovou hlášku a uložení se nepovolí.

Pro typy `checkbox` se kontrola povinnosti vyhodnocuje tak, že musí být zaškrtnuta alespoň jedna možnost. Pro typy `radio` musí být vybrána právě jedna možnost.
