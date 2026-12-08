
# Predpripravené bloky

Editor stránky ponúka možnosť vkladania prednastavených blokov (```HTML``` objektov) na stránku. Napr. tabuľka, text, kontaktný formulár atď. Viete vložiť aj obsah inej stránky do aktuálnej stránky (napr. opakujúci sa formulár).

Dostupné bloky zobrazíte kliknutím na ikonu <button type="button" class="editor-button editor-button--large editor-button--blocks" disabled aria-label="Vložiť predpripravený blok"><i class="ti ti-layout-board-split" aria-hidden="true"></i></button> v editore stránky, čím otvoríte dialóg s kategóriami blokov, alebo pridaním aplikácie **Predpripravené bloky**.

Typy blokov (HTML objektov), ktoré môžete vložiť cez **Typ kódu na vloženie**:

- **Predpripravený blok**
- **Web stránka**
- **Šablóny**

## Predpripravený blok

Zobrazia sa bloky pripravené dizajnérom webu. Tieto bloky sa načítavajú zo súborov v priečinku `/components/INSTALL_NAME/htmlbox/objects`, kde `INSTALL_NAME` je názov vašej inštalácie (nastavuje sa v premennej `installName`). Ak tento priečinok neexistuje, použijú sa štandardné bloky z `/components/htmlbox/objects`.

V priečinku môžu byť aj podpriečinky. Každý blok je uložený v `.html` súbore a pre správne zobrazenie je potrebné vytvoriť aj `.jpg` súbor s ukážkou bloku s rovnakým názvom.

Štandardne sú dostupné tieto skupiny/kategórie blokov:

- `Columns`
- `Contact`
- `Content`
- `Download`
- `Header`

![](editor-block.png)

## Web stránka

V poli **Doc ID** vyberte stránku, ktorej obsah chcete vložiť. Ceruzkou vedľa poľa otvoríte editor zdrojovej stránky ak potrebujete spraviť jednoduchú úpravu.

**Spôsob vloženia:**

- **Priamo do stránky (kópia):** Vloží sa kópia textu vybranej web stránky.
- **Dynamickým odkazom:** HTML kód bloku sa vloží ako dynamický odkaz. Ak sa obsah bloku upraví, zmena sa automaticky prejaví vo všetkých vložených častiach.

Obsah aktuálne zvolenej web stránky sa zobrazuje v náhľade v dolnej časti okna.

![](editor-doc.png)

## Šablóna

Táto možnosť obsahuje stránky generované z priečinka **Systém/Šablóny** a podpriečinkov prvej úrovne. Použije sa buď priečinok s ID definovaným v konfiguračnej premennej `tempGroupId` alebo ak existuje lokálny Systém priečinok tak v ňom sa hľadá priečinok s názvom Šablóny (názov je možné zmeniť v prekladovom kľúči `config.templates_dir`).

**Spôsob vloženia:**

- **Priamo do stránky (kópia):** Vloží sa kópia textu vybranej web stránky.
- **Dynamickým odkazom:** HTML kód bloku sa vloží ako dynamický odkaz. Ak sa obsah bloku upraví, zmena sa automaticky prejaví vo všetkých vložených častiach.

![](editor-template.png)

## Statické vs dynamické vloženie

**Dynamické vloženie:**
Vloží sa odkaz na obsah. Pri neskoršej úprave obsahu (napr. jednej stránky) sa zmena prejaví na všetkých miestach, kde bol obsah vložený dynamicky.

**Statické vloženie:**
Obsah sa duplikuje a vloží ako kópia. Úpravy sa následne týkajú len konkrétneho miesta v danej web stránke.

## Zobrazenie aplikácie

![](htmlbox.png)