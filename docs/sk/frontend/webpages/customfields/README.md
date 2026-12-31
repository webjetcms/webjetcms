# Voliteľné polia

Niektoré dialógové okná majú kartu voliteľné polia kde je možné nastavovať voliteľné atribúty (hodnoty, texty) podľa vašej potreby. Hodnoty je následne možné preniesť a použiť v dizajnovej šablóne ako:

```html
Web stránka:
<iwcm:write name="field_a"/> až <iwcm:write name="field_t"/>

Adresár:
<iwcm:write name="group_field_a"/> až <iwcm:write name="group_field_d"/>
```

Názvy Pole A - Pole X je možné zmeniť v konfigurácii v časti editácia textov. Stačí modifikovať kľúče:

- `editor.field_x` - pre web stránku
- `temp-ID.editor.field_x` - pre web stránku so šablónou `ID`, napr. `temp-3.editor.field_a` zmení názov voľného poľa A len pre web stránky, ktoré používajú šablónu s `ID` 3.
- `groupedit.field_x` - pre adresár
- `user.field_x` - pre používateľa
- `components.qa.field_x` - pre aplikáciu Otázky a odpovede
- `components.banner.field_x` - pre aplikáciu Bannerový systém
- `components.media.field_x` - pre aplikáciu Média
- `components.perex.field_x` - pre aplikáciu Značky
- `components.invoice.field_x` - pre aplikáciu Elektronický obchod
- `components.form_settings.field_x` - pre nastavenia Formulárov

Technické informácie sa nachádzajú v [dokumentácii pre programátora](../../../developer/datatables-editor/customfields.md).

!> Ak pre pole platí pravidlo v tabuľke [Voliteľné polia](../../datatables/custom-fields-settings.md#priorita-nastavení), má prednosť pred prekladovými kľúčmi. Ak žiadne pravidlo nespĺňa všetky podmienky, WebJET použije prekladové kľúče.

## Typy polí

Polia sa štandardne zobrazujú ako textové, pomocou zmeny definície cez prekladové kľúče je možné typy polí zmeniť.

![](webpages.png)

!>**Upozornenie:**, **nastavenie typu** sa musí nastaviť vždy pre predvolený jazyk (nastavený v konfiguračnej premennej `defaultLanguage`), aj keď WebJET je používaný v inom jazyku.

### Text

![](webpages-text.png)

Typ poľa `text` je štandardné textové pole. Je ale možné limitovať maximálnu veľkosť poľa a aj po zadanom počte znakov zobraziť varovanie:

- `editor.field_x.type=text` - štandardné textové pole s veľkosťou maximálne 255 znakov
- `editor.field_x.type=text-10` - štandardné textové pole s veľkosťou maximálne 10 znakov
- `editor.field_x.type=text-160, warningLength-50` - štandardné textové pole s veľkosťou maximálne 160 znakov, po zadaní 50 znakov sa zobrazí varovanie o prekročení odporúčanej dĺžky textu (napr. pole opis Google odporúča mať dlhé 50-160 znakov)

Pri dosiahnutí zadaného počtu znakov v nastavení `warninglength` sa zobrazí varovanie. Príklad takéhoto varovania :

![](webpages-length.png)

Text samotného varovania sa získava z prekladového kľúča, ktorý si musíte pripraviť a pozostáva z `prefix.field_x.warningText`. Kľuč predchádzajúcej hlášky sa zadefinoval ako `editor.field_J.warningText=hláška...`.

### Textová oblasť

Typ poľa `textarea` je štandardná textová (viac riadková) oblasť.

- `editor.field_x.type=textarea` - štandardná textová oblasť

![](webpages-textarea.png)

### Ne-editovateľný text

Pre zobrazenie jednoduchého textu môžete nastaviť ty poľa na hodnotu `label`. Hodnota sa len zobrazí bez možnosti jej editácie.

- `editor.field_x.type=label` - ne-editovateľný text

![](webpages-label.png)

### Výberové pole

![](webpages-select.png)

Pre možnosť výberu z vopred definovaných hodnôt je možné do `.type` zadať možné hodnoty oddelené znakom `|`:

`editor.field_x.type=Hodnota 1|Hodnota 2|Hodnota 3`

Možné je použiť aj formát `label:value`, napríklad:

`editor.field_x.type=Slovensko:sk|Česko:cz|Rakúsko:at`

Ak chcete mať možnosť **nastaviť prázdnu hodnotu** začnite zoznam možností hodnotou `|`:

`editor.field_x.type=|Hodnota 1|Hodnota 2|Hodnota 3`

### Výberové pole viac možností

![](webpages-select-multi.png)

V prípade potreby použitia výberu viacerých možností sa pred hodnotu doplní `multiple`:

`editor.field_x.type=multiple:Hodnota 1|Hodnota 2|Hodnota 3`

Rovnako je podporovaný formát `label:value`:

`editor.field_x.type=multiple:Slovensko:sk|Česko:cz|Rakúsko:at`

Hodnoty sa potom ukladajú do pola oddelené pomocou znaku `|`

`Hodnota 1|Hodnota 3`

### Prepínač

Typ poľa `radio` zobrazí zoznam možností ako prepínač, používateľ môže vybrať práve jednu hodnotu. Možnosti sa nastavujú v tabuľke [Voliteľné polia](../../datatables/custom-fields-settings.md) rovnako ako pri výberovom poli - ako statický zoznam hodnôt, alebo dynamicky prepojením na číselník.

### Zaškrtávacie pole

Typ poľa `checkbox` zobrazí zoznam možností ako zaškrtávacie polia, používateľ môže vybrať viac hodnôt. Možnosti sa nastavujú v tabuľke [Voliteľné polia](../../datatables/custom-fields-settings.md) rovnako ako pri výberovom poli - ako statický zoznam hodnôt, alebo dynamicky prepojením na číselník.

Vybrané hodnoty sa ukladajú do poľa oddelené pomocou znaku `|`.

### Boolovská hodnota

Pre možnosť zadania Boolovskej/binárnej hodnoty zadajte do `.type` možnosť `boolean`.

![](webpages-boolean.png)

### Číslo

Pre možnosť zadania číselnej hodnoty zadajte do `.type` možnosť `number`.

### Dátum

Pre možnosť zadania dátumu zadajte do `.type` možnosť `date`.

### Nezobraziť

Ak potrebujete nepoužívané polia skryť môžete použiť pole typu `none`.

`editor.field_x.type=none`

### Autocomplete

![](webpages-autocomplete.png)

Pole typu `autocomplete` funguje podobne ako výberové pole, ale umožňuje zadať aj inú hodnotu ako sú predvolené možnosti. Funkcia sa zapne prefixom `autocomplete:` v možných hodnotách oddelených znakom `|`. Zároveň predvolené možnosti sa zobrazujú postupne po zadaní aspoň 3 znakov:

`temp-3.editor.field_d.type=autocomplete:Autocomplete Možnosť 1|Autocomplete Iná možnosť|Autocomplete Pokus 3`

Rovnaký zoznam je možné nastavovať aj v tabuľke Voliteľné polia cez typ poľa `autocomplete`.

### Výber obrázka

![](webpages-image.png)

Pole pre výber obrázka má typ `image`. Zobrazí štandardný dialóg pre nahratie/výber existujúceho obrázku.

`editor.field_x.type=image`

### Výber odkazu

![](webpages-link.png)

Podobne ako pre obrázok je nastavením `.type` na hodnotu `link` možné otvoriť výber odkazu na súbor, alebo inú web stránku:

`editor.field_x.type=link`

### Výber priečinku webových stránok

Pre výber priečinku webových stránok je možné použiť typ `json_group`:

- `editor.field_x.type=json_group` - zobrazí výber priečinkov webových stránok

![](webpages-group.png)

- `editor.field_x.type=json_group_null` - pridaním `null` na koniec typu je možné nastaviť aj prázdnu hodnotu (zobrazí sa tlačidlo na zmazanie vybraného priečinka)

![](webpages-group-null.png)

### Výber webovej stránky

Pre výber stránok je možné použiť typ `json_doc`:

- `editor.field_x.type=json_doc` - zobrazí výber stránok

![](webpages-doc.png)

- `editor.field_x.type=json_doc_null` - pridaním `null` na koniec typu je možné nastaviť aj prázdnu hodnotu (zobrazí sa tlačidlo na zmazanie vybranej webovej stránky)

![](webpages-doc-null.png)

### Výber priečinku súborového systému

![](webpages-dir.png)

Pre výber adresára v súborovom systéme nastavením `.type` na hodnotu `dir`. Po kliknutí na ikonu kríža na konci textového poľa sa zobrazí dialógové okno pre výber priečinku v súborovom systéme.

`editor.field_x.type=dir`

### Výber existujúcej stránky z adresára

![](webpages-docsin.png)

Pre výber existujúcej stránky (jej `docId`) je možné použiť typ `docsIn_GROUPID`:

- `editor.field_x.type=docsIn_67` - zobrazí výber stránky z adresára 67
- `editor.field_x.type=docsIn_67_null` - pridaním `null` na koniec typu je možné vybrať aj prázdnu možnosť (nenastaviť žiadnu stránku)

### Číselník

![](webpages-enumeration.png)

Prepojenie na číselník je cez typ `enumeration_X` kde X je ID typu číselníka. Ako hodnota a label sa predvolene nastaví `string1` hodnota z číselníka:

- `editor.field_x.type=enumeration_2` - zobrazí ako výberové pole možnosti z typu číselníka 2, hodnota aj label budú z `string1`
- `editor.field_x.type=enumeration_2_null` - pridaním `_null` na koniec typu je možné vybrať aj prázdnu možnosť

#### Vlastné stĺpce pre label a hodnotu

Je možné špecifikovať, ktoré vlastnosti z číselníka sa použijú pre label a hodnotu výberového poľa:

- `editor.field_x.type=enumeration_2_string1_id` - label bude z `string1`, hodnota z `id`
- `editor.field_x.type=enumeration_2_string2_string3` - label bude z `string2`, hodnota z `string3`
- `editor.field_x.type=enumeration_2_string1_id_null` - label bude z `string1`, hodnota z `id`, s možnosťou prázdnej hodnoty

Môžete použiť ktorúkoľvek vlastnosť z číselníka:

- `string1` až `string12` - textové polia
- `decimal1` až `decimal4` - číselné polia
- `boolean1` až `boolean4` - boolovské polia
- `date1` až `date4` - dátumové polia
- `id` - identifikátor záznamu v číselníku

### Unikátny identifikátor

Typ poľa `uuid` umožňuje generovať unikátny identifikátor. Ak má pole pri zobrazení prázdnu hodnotu, vygeneruje sa nový `uuid`, podobne, keď zmažete hodnotu a prejdete kurzorom do iného poľa vygeneruje sa nová hodnota.

![](webpages-uuid.png)

### Farba

Typ poľa `color` umožňuje vybrať farbu vrátane nastavenia priesvitnosti.

![](webpages-color.png)

### JSON Editor

Typ poľa `jsoneditor` slúži na priame zadávanie a úpravu JSON hodnôt. Pre pole nastavte v [nastaveniach voliteľných polí](../../datatables/custom-fields-settings.md) typ **Editor JSON**, alebo použite prekladový kľúč:

```properties
editor.field_g.type=jsoneditor
```

![](webpages-jsoneditor.png)

Editor zobrazuje čísla riadkov a panel s tlačidlom **Formátovať JSON** a dostupným AI asistentom. Počas fokusu textovej oblasti zobrazuje vpravo aktuálny riadok a stĺpec kurzora. Formátovanie odsadí text dvoma medzerami a zachová hodnoty vrátane veľkých čísel, escape sekvencií a komentárov. Komentár za hodnotou zostáva na rovnakom riadku.

Pri ukladaní sa znaky `<` a `>` nahradia významovo rovnakými JSON Unicode escape sekvenciami `\u003C` a `\u003E`. Po opätovnom otvorení ich editor zobrazí v tejto kanonickej podobe. Na vrátenie pôvodnej hodnoty môžete na frontende použiť volanie `JsonEditorValidator.unescape(String value)`, pozor ale na `XSS injection`.

Vstup musí obsahovať práve jednu JSON hodnotu: objekt `{...}`, pole `[...]`, reťazec, číslo, `true`, `false` alebo `null`. Môžete vložiť aj pole objektov, napríklad `[{"id":12345},{"id":56789}]`. Podporované sú aj apostrofy, názvy vlastností bez úvodzoviek vrátane pomlčiek a komentáre `//` alebo `/* ... */`. Príklad:

```js
{
  'user': {
    'id': '{444555678}', // User identifier
    'missionsAvailable': 2
  }
}
```

Zápis `{2}` nie je platná hodnota: pre číslo použite `2`, pre textový zástupný údaj `'{2}'`. Prázdna hodnota sa riadi nastavením **Povinné pole**; samotné medzery sa považujú za prázdnu hodnotu.

Validácia prebieha pri opustení poľa aj pred uložením. Chyba sa zobrazí pri poli a zabráni uloženiu stránky. Kontrola prebieha aj na serveri vrátane REST a importu. Overuje sa syntax a prítomnosť práve jednej JSON hodnoty, nie konkrétne atribúty podľa JSON Schema.

Typ `jsoneditor` je samostatný typ pre editáciu textu. Existujúce typy `json_doc` a `json_group` slúžia na výber stránky alebo priečinka. Podrobnosti sú v [dokumentácii pre programátora](../../../developer/datatables-editor/customfields.md#editor-json).

#### Kapacita databázy

!>**Voliteľné polia majú v štandardnej databázovej schéme veľkosť 255 znakov.** Nastavenie typu `jsoneditor` túto kapacitu automaticky nezväčší. Pre väčšie JSON objekty je potrebné rozšíriť príslušný stĺpec v databáze, pri webových stránkach **v tabuľke `documents` aj `documents_history`**, aby bolo možné uložiť aj históriu stránky. Pri výpočte kapacity počítajte s tým, že kanonické `\u003C` a `\u003E` majú po šesť znakov.

Nasledujúce príklady rozširujú pole G (`field_g`) na veľký textový typ. Údaje zostávajú textom; databázový typ `JSON`/`JSONB` nepoužívajte, pretože editor podporuje aj apostrofy a komentáre.

Úpravu vykonáva správca databázy na konkrétnej inštalácii. Pred vykonaním vytvorte zálohu a zmenu overte na testovacej databáze. Príklady vychádzajú zo štandardných stĺpcov, ktoré povoľujú `NULL`. Pri upravenej schéme zachovajte jej kódovanie, collation, predvolené hodnoty a obmedzenia; skontrolujte aj prípadné indexy a závislosti na stĺpci.

**MySQL / MariaDB**

Použite typ `LONGTEXT`. Zápis `MODIFY COLUMN` je podporovaný v [MySQL](https://dev.mysql.com/doc/refman/8.4/en/alter-table.html) aj [MariaDB](https://mariadb.com/docs/server/reference/sql-statements/data-definition/alter/alter-table).

```sql
ALTER TABLE documents MODIFY COLUMN field_g LONGTEXT NULL;
ALTER TABLE documents_history MODIFY COLUMN field_g LONGTEXT NULL;
```

Ak má pôvodný stĺpec vlastné `CHARACTER SET` alebo `COLLATE` odlišné od tabuľky, doplňte ich aj do novej definície stĺpca.

**Microsoft SQL Server**

Použite Unicode textový typ `NVARCHAR(MAX)` a príkaz [ALTER COLUMN](https://learn.microsoft.com/en-us/sql/t-sql/statements/alter-table-transact-sql).

```sql
ALTER TABLE documents ALTER COLUMN field_g NVARCHAR(MAX) NULL;
ALTER TABLE documents_history ALTER COLUMN field_g NVARCHAR(MAX) NULL;
```

**PostgreSQL**

Použite typ `TEXT` a príkaz [ALTER COLUMN ... TYPE](https://www.postgresql.org/docs/16/sql-altertable.html).

```sql
ALTER TABLE documents ALTER COLUMN field_g TYPE TEXT;
ALTER TABLE documents_history ALTER COLUMN field_g TYPE TEXT;
```

**Oracle**

Štandardný stĺpec má typ `NVARCHAR2(255)`. Pre veľký Unicode text použite `NCLOB`. Priamy prevod existujúceho textového stĺpca na LOB pomocou `MODIFY` nie je podporovaný, je potrebné pridať nový stĺpec, preniesť údaje a nahradiť pôvodný stĺpec.

Počas celého prevodu zastavte zápisy do oboch tabuliek. Príkazy DDL v Oracle implicitne potvrdzujú transakcie, preto tento postup nemožno vrátiť jedným `ROLLBACK`.

```sql
ALTER TABLE documents ADD (field_g_json_tmp NCLOB);
ALTER TABLE documents_history ADD (field_g_json_tmp NCLOB);

UPDATE documents SET field_g_json_tmp = TO_NCLOB(field_g);
UPDATE documents_history SET field_g_json_tmp = TO_NCLOB(field_g);
COMMIT;
```

Po overení prenesených údajov v oboch tabuľkách nahraďte pôvodné stĺpce:

```sql
ALTER TABLE documents DROP COLUMN field_g;
ALTER TABLE documents RENAME COLUMN field_g_json_tmp TO field_g;

ALTER TABLE documents_history DROP COLUMN field_g;
ALTER TABLE documents_history RENAME COLUMN field_g_json_tmp TO field_g;
```

Ak má stĺpec v zákazníckej schéme vlastné obmedzenia, indexy alebo komentár, správca databázy ich musí pri náhrade zohľadniť a podľa možností typu `NCLOB` obnoviť. Po rozšírení overte uloženie, opätovné otvorenie a históriu stránky s hodnotou dlhšou ako 255 znakov.

## Prepojenie na šablónu

V niektorých prípadoch je potrebné mať definované rôzne názvy a možnosti voliteľných polí podľa šablóny stránky/adresára alebo podľa skupiny šablón. WebJET umožňuje nastaviť prekladové kľúče s prefixom `temp-ID.` pre šablónu, alebo s prefixom prekladových textov nastavených v skupine šablón:

- `temp-ID.editor.field_x=Pole X` - nastavenie názvu poľa pre šablónu so zadaným `ID`
- `temp_group_prefix.editor.field_x=Pole X` - nastavenie názvu poľa pre skupinu šablón, ktorá má nastavený Prefix textových kľúčov na hodnotu `temp_group_prefix`

![](translations.png)

## Prepojenie na doménu

Prekladové kľúče je možné modifikovať aj podľa aktuálnej domény. Stačí nastaviť konfiguračnú premennú `constantsAliasSearch` na `true`, čo aktivuje vyhľadávanie konfiguračných premenných a prekladových kľúčov s doménovým prefixom. Ak máte napr. doménu `demo.webjetcms.sk` je možné vytvoriť konfiguračné premenné typu `demo.webjetcms.sk-installName` ale aj prekladové kľúče typu `demo.webjetcms.sk-editor.field_x.type=link`.

Doména sa ale môže meniť, preto odporúčame vytvoriť tzv. doménové aliasy. Tie je možné nastaviť viacerým doménam na rovnakú hodnotu (napr. pre test a produkčné domény) a pri zmene domény nie je potrebné premenovať všetky kľúče a konfiguračné hodnoty. Alias definujete v konfigurácii ako novú premennú s názvom `multiDomainAlias:demo.webjetcms.sk` a hodnotou napr. `demo`. Následne v prefixoch kľúča môžete použiť prefix `demo` namiesto celej domény.
