# Otázky a odpovědi

Aplikace Otázky a odpovědi, umožňuje do stránky vložit časté dotazy a odpovědi. Je možné je kategorizovat podle skupiny. Nová otázka přijde na zadaný email.

## Parametry aplikace

- Vložit
  - Otázky s odpověďmi
  - Formulář pro zadání otázky
- Skupina otázek - zadejte název skupiny, ze které se vyberou příspěvky pro zobrazení na stránce
- Počet otázek na stránce (zobrazí se pokud je zvoleno: Otázky s odpověďmi)
- **Email pro zasílání otázek** – můžete zadat i více adres oddělených čárkou. Oznámení o nové otázce obdrží všichni uvedení příjemci. Při odpovědi návštěvníkovi se jako odesílatel použije první adresa. Pokud pole necháte prázdné, otázka se uloží bez odeslání oznámení. Naleznete ji v administraci mezi ostatními otázkami.

Otázky jsou řazeny do skupin, kterou zadáváte při vkládání aplikace. Pokud potřebujete provést ještě podskupiny, můžete modifikovat soubor ```/components/qa/qa-ask.jsp```, kde nahradíte skryté pole ```categoryName``` za výběrové menu, pomocí kterého budou návštěvníci moci vybrat podskupinu.

![](webform.png)

## Administrace

Přehled všech příspěvků do sekce Otázky a odpovědi si můžete prohlédnout zvolením položky Otázky a odpovědi v sekci Aplikace. Červenou barvou jsou zobrazeny dotazy, které nemají zadanou odpověď.

![](admin.png)

Klepnutím na dotaz, se vám zobrazí formulář s parametry otázky a odpovědi. Otázku s odpovědí lze kromě zobrazení na stránce i odeslat emailem na adresu zadavatele dotazy. Pokud zadavatel neoznačil možnost **Souhlasím se zveřejněním otázky na web stránce**, odpověď lze pouze zaslat na jeho email (možnost Zobrazovat na web stránce nechte nezvolenou). Provedené změny potvrdíte kliknutím na Uložit.

![](admin-edit.png)

Pokud při dotazu chybí adresa nebo jméno odesílatele odpovědi, WebJET použije příslušné nastavení `qaDefaultSenderEmail` nebo `qaDefaultSenderName`. Pokud jej pro modul nenastavíte, použije obecné nastavení `defaultSenderEmail` nebo `defaultSenderName`.

V případě, že zadáte "Odpověď do e-mailu" a zvolíte možnost **Zobrazovat na webové stránce**, tak se text z "Odpověď do e-mailu" automaticky zkopíruje do "Odpověď na stránku".

Aplikace podporuje nastavení [volitelných polí](../../../frontend/webpages/customfields/README.md).
