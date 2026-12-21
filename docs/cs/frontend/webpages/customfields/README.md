# Volitelná pole

Některá dialogová okna mají kartu volitelná pole, kde lze nastavovat volitelné atributy (hodnoty, texty) podle vaší potřeby. Hodnoty je následně možné přenést a použít v designové šabloně jako:

```html
Web stránka:
<iwcm:write name="field_a"/> až <iwcm:write name="field_t"/>

Adresár:
<iwcm:write name="group_field_a"/> až <iwcm:write name="group_field_d"/>
```

Názvy Pole A - Pole X lze změnit v konfiguraci v části editace textů. Stačí modifikovat klíče:

- `editor.field_x` - ​​pro web stránku
- `temp-ID.editor.field_x` - ​​pro web stránku se šablonou `ID`, například. `temp-3.editor.field_a` změní název volného pole A pouze pro webové stránky, které používají šablonu s `ID` 3.
- `groupedit.field_x` - ​​pro adresář
- `user.field_x` - ​​pro uživatele
- `components.qa.field_x` - ​​pro aplikaci Otázky a odpovědi
- `components.banner.field_x` - ​​pro aplikaci Bannerový systém
- `components.media.field_x` - ​​pro aplikaci Média
- `components.perex.field_x` - ​​pro aplikaci Značky
- `components.invoice.field_x` - ​​pro aplikaci Elektronický obchod
- `components.form_settings.field_x` - ​​pro nastavení Formulářů

Technické informace jsou uvedeny v [dokumentaci pro programátora](../../../developer/datatables-editor/customfields.md).

!> Pokud pro pole platí pravidlo v tabulce [Volitelná pole](../../datatables/custom-fields-settings.md#priorita-nastavení), má přednost před překladovými klíči. Pokud žádné pravidlo nesplňuje všechny podmínky, WebJET použije překladové klíče.

## Typy polí

Pole se standardně zobrazují jako textová, pomocí změny definice přes překladové klíče lze typy polí změnit.

![](webpages.png)

!>**Upozornění:**, **nastavení typu** se musí nastavit vždy pro výchozí jazyk (nastavený v konfigurační proměnné `defaultLanguage`), i když WebJET je používán v jiném jazyce.

### Text

![](webpages-text.png)

Typ pole `text` je standardní textové pole. Je ale možné limitovat maximální velikost pole ai po zadaném počtu znaků zobrazit varování:

- `editor.field_x.type=text` - ​​standardní textové pole o velikosti maximálně 255 znaků
- `editor.field_x.type=text-10` - ​​standardní textové pole o velikosti maximálně 10 znaků
- `editor.field_x.type=text-160, warningLength-50` - ​​standardní textové pole o velikosti maximálně 160 znaků, po zadání 50 znaků se zobrazí varování o překročení doporučené délky textu (např. pole popis Google doporučuje mít dlouhé 50-160 znaků)

Při dosažení zadaného počtu znaků v nastavení `warninglength` se zobrazí varování. Příklad takového varování :

![](webpages-length.png)

Text samotného varování se získává z překladového klíče, který si musíte připravit a sestává z `prefix.field_x.warningText`. Klíč předchozí hlášky byl definován jako `editor.field_J.warningText=hláška...`.

### Textová oblast

Typ pole `textarea` je standardní textová (více řádková) oblast.

- `editor.field_x.type=textarea` - ​​standardní textová oblast

![](webpages-textarea.png)

### Needitovatelný text

Pro zobrazení jednoduchého textu můžete nastavit ty pole na hodnotu `label`. Hodnota se pouze zobrazí bez možnosti její editace.

- `editor.field_x.type=label` - ​​needitovatelný text

![](webpages-label.png)

### Výběrové pole

![](webpages-select.png)

Pro možnost výběru z předem definovaných hodnot lze do `.type` zadat možné hodnoty oddělené znakem `|`:

`editor.field_x.type=Hodnota 1|Hodnota 2|Hodnota 3`

Možné je použít i formát `label:value`, například:

`editor.field_x.type=Slovensko:sk|Česko:cz|Rakúsko:at`

Chcete-li mít možnost **nastavit prázdnou hodnotu** začněte seznam možností hodnotou `|`:

`editor.field_x.type=|Hodnota 1|Hodnota 2|Hodnota 3`

### Výběrové pole více možností

![](webpages-select-multi.png)

V případě potřeby použití výběru více možností se před hodnotu doplní `multiple`:

`editor.field_x.type=multiple:Hodnota 1|Hodnota 2|Hodnota 3`

Rovněž je podporován formát `label:value`:

`editor.field_x.type=multiple:Slovensko:sk|Česko:cz|Rakúsko:at`

Hodnoty se pak ukládají do pole oddělené pomocí znaku `|`

`Hodnota 1|Hodnota 3`

### Přepínač

Typ pole `radio` zobrazí seznam možností jako přepínač, uživatel může vybrat právě jednu hodnotu. Možnosti se nastavují v tabulce [Volitelná pole](../../datatables/custom-fields-settings.md) stejně jako u výběrového pole - jako statický seznam hodnot, nebo dynamicky propojením na číselník.

### Zaškrtávací pole

Typ pole `checkbox` zobrazí seznam možností jako zaškrtávací pole, uživatel může vybrat více hodnot. Možnosti se nastavují v tabulce [Volitelná pole](../../datatables/custom-fields-settings.md) stejně jako u výběrového pole - jako statický seznam hodnot, nebo dynamicky propojením na číselník.

Vybrané hodnoty se ukládají do pole oddělené pomocí znaku `|`.

### Boolovská hodnota

Pro možnost zadání Boolovské/binární hodnoty zadejte do `.type` možnost `boolean`.

![](webpages-boolean.png)

### Číslo

Pro možnost zadání číselné hodnoty zadejte do `.type` možnost `number`.

### Datum

Pro možnost zadání data zadejte do `.type` možnost `date`.

### Nezobrazit

Pokud potřebujete nepoužívaná pole skrýt, můžete použít pole typu `none`.

`editor.field_x.type=none`

### Autocomplete

![](webpages-autocomplete.png)

Pole typu `autocomplete` funguje podobně jako výběrové pole, ale umožňuje zadat i jinou hodnotu než jsou výchozí možnosti. Funkce se zapne prefixem `autocomplete:` v možných hodnotách oddělených znakem `|`. Zároveň výchozí možnosti se zobrazují postupně po zadání alespoň 3 znaků:

`temp-3.editor.field_d.type=autocomplete:Autocomplete Možnosť 1|Autocomplete Iná možnosť|Autocomplete Pokus 3`

Stejný seznam lze nastavovat i v tabulce Volitelná pole přes typ pole `autocomplete`.

### Výběr obrázku

![](webpages-image.png)

Pole pro výběr obrázku má typ `image`. Zobrazí standardní dialog pro nahrání/výběr stávajícího obrázku.

`editor.field_x.type=image`

### Výběr odkazu

![](webpages-link.png)

Podobně jako pro obrázek je nastavením `.type` na hodnotu `link` možné otevřít výběr odkazu na soubor, nebo jinou web stránku:

`editor.field_x.type=link`

### Výběr složky webových stránek

Pro výběr složky webových stránek lze použít typ `json_group`:

- `editor.field_x.type=json_group` - ​​zobrazí výběr složek webových stránek

![](webpages-group.png)

- `editor.field_x.type=json_group_null` - ​​přidáním `null` na konec typu lze nastavit i prázdnou hodnotu (zobrazí se tlačítko pro smazání vybrané složky)

![](webpages-group-null.png)

### Výběr webové stránky

Pro výběr stránek lze použít typ `json_doc`:

- `editor.field_x.type=json_doc` - ​​zobrazí výběr stránek

![](webpages-doc.png)

- `editor.field_x.type=json_doc_null` - ​​přidáním `null` na konec typu lze nastavit i prázdnou hodnotu (zobrazí se tlačítko pro smazání vybrané webové stránky)

![](webpages-doc-null.png)

### Výběr složky souborového systému

![](webpages-dir.png)

Pro výběr adresáře v souborovém systému nastavením `.type` na hodnotu `dir`. Po kliknutí na ikonu kříže na konci textového pole se zobrazí dialogové okno pro výběr složky v souborovém systému.

`editor.field_x.type=dir`

### Výběr stávající stránky z adresáře

![](webpages-docsin.png)

Pro výběr existující stránky (její `docId`) lze použít typ `docsIn_GROUPID`:

- `editor.field_x.type=docsIn_67` - ​​zobrazí výběr stránky z adresáře 67
- `editor.field_x.type=docsIn_67_null` - ​​přidáním `null` na konec typu lze vybrat i prázdnou možnost (nenastavit žádnou stránku)

### Číselník

![](webpages-enumeration.png)

Propojení na číselník je přes typ `enumeration_X` kde X je ID typu číselníku. Jako hodnota a label se ve výchozím nastavení nastaví `string1` hodnota z číselníku:

- `editor.field_x.type=enumeration_2` - ​​zobrazí jako výběrové pole možnosti z typu číselníku 2, hodnota i label budou z `string1`
- `editor.field_x.type=enumeration_2_null` - ​​přidáním `_null` na konec typu lze vybrat i prázdnou možnost

#### Vlastní sloupce pro label a hodnotu

Je možné specifikovat, které vlastnosti z číselníku se použijí pro label a hodnotu výběrového pole:

- `editor.field_x.type=enumeration_2_string1_id` - ​​label bude z `string1`, hodnota z `id`
- `editor.field_x.type=enumeration_2_string2_string3` - ​​label bude z `string2`, hodnota z `string3`
- `editor.field_x.type=enumeration_2_string1_id_null` - ​​label bude z `string1`, hodnota z `id`, s možností prázdné hodnoty

Můžete použít kteroukoli vlastnost z číselníku:

- `string1` až `string12` - textová pole
- `decimal1` až `decimal4` - číselná pole
- `boolean1` až `boolean4` - boolovská pole
- `date1` až `date4` - datumová pole
- `id` - ​​identifikátor záznamu v číselníku

### Unikátní identifikátor

Typ pole `uuid` umožňuje generovat unikátní identifikátor. Pokud má pole při zobrazení prázdnou hodnotu, vygeneruje se nový `uuid`, podobně, když smažete hodnotu a přejdete kurzorem do jiného pole vygeneruje se nová hodnota.

![](webpages-uuid.png)

### Barva

Typ pole `color` umožňuje vybrat barvu včetně nastavení průsvitnosti.

![](webpages-color.png)

### JSON Editor

Typ pole `jsoneditor` slouží k přímému zadávání a úpravě JSON hodnot. Pro pole nastavte v [nastaveních volitelných polí](../../datatables/custom-fields-settings.md) typ **Editor JSON**, nebo použijte překladový klíč:

```properties
editor.field_g.type=jsoneditor
```

![](webpages-jsoneditor.png)

Editor zobrazuje čísla řádků a panel s tlačítkem **Formátovat JSON** a dostupným AI asistentem. Během fokusu textové oblasti zobrazuje vpravo aktuální řádek a sloupec kurzoru. Formátování odsadí text dvěma mezerami a zachová hodnoty včetně velkých čísel, escape sekvencí a komentářů. Komentář za hodnotou zůstává na stejném řádku.

Při ukládání se znaky `<` a `>` nahradí významově stejnými JSON Unicode escape sekvencemi `\u003C` a `\u003E`. Po opětovném otevření je editor zobrazí v této kanonické podobě. K vrácení původní hodnoty můžete na frontendu použít volání `JsonEditorValidator.unescape(String value)`, pozor ale na `XSS injection`.

Vstup musí obsahovat právě jednu JSON hodnotu: objekt `{...}`, pole `[...]`, řetězec, číslo, `true`, `false` nebo `null`. Můžete také vložit pole objektů, například `[{"id":12345},{"id":56789}]`. Podporovány jsou také apostrofy, názvy vlastností bez uvozovek včetně pomlček a komentáře `//` nebo `/* ... */`. Příklad:

```js
{
  'user': {
    'id': '{444555678}', // User identifier
    'missionsAvailable': 2
  }
}
```

Zápis `{2}` není platná hodnota: pro číslo použijte `2`, pro textový zástupný údaj `'{2}'`. Prázdná hodnota se řídí nastavením **Povinné pole** ; samotné mezery se považují za prázdnou hodnotu.

Validace probíhá při opuštění pole i před uložením. Chyba se zobrazí při poli a zabrání uložení stránky. Kontrola probíhá i na serveru včetně REST a importu. Ověřuje se syntaxe a přítomnost právě jedné JSON hodnoty, nikoli konkrétní atributy podle JSON Schema.

Typ `jsoneditor` je samostatný typ pro editaci textu. Stávající typy `json_doc` a `json_group` slouží k výběru stránky nebo složky. Podrobnosti jsou v [dokumentaci pro programátora](../../../developer/datatables-editor/customfields.md#editor-json).

#### Kapacita databáze

!>**Volitelná pole mají ve standardním databázovém schématu velikost 255 znaků.** Nastavení typu `jsoneditor` tuto kapacitu automaticky nezvětší. Pro větší JSON objekty je třeba rozšířit příslušný sloupec v databázi, u webových stránek **v tabulce `documents` i `documents_history`**, aby bylo možné uložit i historii stránky. Při výpočtu kapacity počítejte s tím, že kanonické `\u003C` a `\u003E` mají po šest znaků.

Následující příklady rozšiřují pole G (`field_g`) na velký textový typ. Údaje zůstávají textem; databázový typ `JSON` /`JSONB` nepoužívejte, protože editor podporuje i apostrofy a komentáře.

Úpravu provádí správce databáze na konkrétní instalaci. Před provedením vytvořte zálohu a změnu ověřte na testovací databázi. Příklady vycházejí ze standardních sloupců, které povolují `NULL`. Při upraveném schématu zachovejte jeho kódování, collation, výchozí hodnoty a omezení; zkontrolujte i případné indexy a závislosti na sloupci.

**MySQL / MariaDB**

Použijte typ `LONGTEXT`. Zápis `MODIFY COLUMN` je podporován v [MySQL](https://dev.mysql.com/doc/refman/8.4/en/alter-table.html) i [MariaDB](https://mariadb.com/docs/server/reference/sql-statements/data-definition/alter/alter-table).

```sql
ALTER TABLE documents MODIFY COLUMN field_g LONGTEXT NULL;
ALTER TABLE documents_history MODIFY COLUMN field_g LONGTEXT NULL;
```

Pokud má původní sloupec vlastní `CHARACTER SET` nebo `COLLATE` odlišné od tabulky, doplňte je i do nové definice sloupce.

**Microsoft SQL Server**

Použijte Unicode textový typ `NVARCHAR(MAX)` a příkaz [ALTER COLUMN](https://learn.microsoft.com/en-us/sql/t-sql/statements/alter-table-transact-sql).

```sql
ALTER TABLE documents ALTER COLUMN field_g NVARCHAR(MAX) NULL;
ALTER TABLE documents_history ALTER COLUMN field_g NVARCHAR(MAX) NULL;
```

**PostgreSQL**

Použijte typ `TEXT` a příkaz [ALTER COLUMN ... TYPE](https://www.postgresql.org/docs/16/sql-altertable.html).

```sql
ALTER TABLE documents ALTER COLUMN field_g TYPE TEXT;
ALTER TABLE documents_history ALTER COLUMN field_g TYPE TEXT;
```

**Oracle**

Standardní sloupec má typ `NVARCHAR2(255)`. Pro velký Unicode text použijte `NCLOB`. Přímý převod existujícího textového sloupce na LOB pomocí `MODIFY` není podporován, je třeba přidat nový sloupec, přenést data a nahradit původní sloupec.

Během celého převodu zastavte zápisy do obou tabulek. Příkazy DDL v Oracle implicitně potvrzují transakce, proto tento postup nelze vrátit jedním `ROLLBACK`.

```sql
ALTER TABLE documents ADD (field_g_json_tmp NCLOB);
ALTER TABLE documents_history ADD (field_g_json_tmp NCLOB);

UPDATE documents SET field_g_json_tmp = TO_NCLOB(field_g);
UPDATE documents_history SET field_g_json_tmp = TO_NCLOB(field_g);
COMMIT;
```

Po ověření přenesených údajů v obou tabulkách nahraďte původní sloupce:

```sql
ALTER TABLE documents DROP COLUMN field_g;
ALTER TABLE documents RENAME COLUMN field_g_json_tmp TO field_g;

ALTER TABLE documents_history DROP COLUMN field_g;
ALTER TABLE documents_history RENAME COLUMN field_g_json_tmp TO field_g;
```

Pokud má sloupec v zákaznickém schématu vlastní omezení, indexy nebo komentář, správce databáze je musí při náhradě zohlednit a podle možností typu `NCLOB` obnovit. Po rozšíření ověřte uložení, opětovné otevření a historii stránky s hodnotou delší než 255 znaků.

## Propojení na šablonu

V některých případech je třeba mít definované různé názvy a možnosti volitelných polí podle šablony stránky/adresáře nebo podle skupiny šablon. WebJET umožňuje nastavit překladové klíče s prefixem `temp-ID.` pro šablonu nebo s prefixem překladových textů nastavených ve skupině šablon:

- `temp-ID.editor.field_x=Pole X` - ​​nastavení názvu pole pro šablonu se zadaným `ID`
- `temp_group_prefix.editor.field_x=Pole X` - ​​nastavení názvu pole pro skupinu šablon, která má nastavený Prefix textových klíčů na hodnotu `temp_group_prefix`

![](translations.png)

## Propojení na doménu

Překladové klíče lze modifikovat i podle aktuální domény. Stačí nastavit konfigurační proměnnou `constantsAliasSearch` na `true`, což aktivuje vyhledávání konfiguračních proměnných a překladových klíčů s doménovým prefixem. Máte-li například. doménu `demo.webjetcms.sk` lze vytvořit konfigurační proměnné typu `demo.webjetcms.sk-installName` ale i překladové klíče typu `demo.webjetcms.sk-editor.field_x.type=link`.

Doména se ale může měnit, proto doporučujeme vytvořit tvz. doménové aliasy. Ty lze nastavit více doménám na stejnou hodnotu (např. pro test a produkční domény) a při změně domény není třeba přejmenovat všechny klíče a konfigurační hodnoty. Alias ​​definujete v konfiguraci jako novou proměnnou s názvem `multiDomainAlias:demo.webjetcms.sk` a hodnotou např. `demo`. Následně v prefixech klíče můžete použít prefix `demo` místo celé domény.
