# Import z GitHubu

Import přenese vybrané definice [asistentů](../settings/README.md) a [dovedností](../skills/README.md) ze společného GitHub katalogu do aktuální domény. Stejné tlačítko slouží pro první přidání i pro pozdější aktualizaci. Změny v GitHube se do uložených asistentů a dovedností nepřenášejí automaticky.

## První přidání dovedností a asistenta

Chcete-li v editoru vytvářet stránky s asistentem **DOC-HTML-01 Website Builder**, vyberte nejprve obě jeho dovednosti. Podle `PageBuilder_1.0` si asistent načte knihovnu bloků pro šablonu stránky, vybere sekce podle zadání a doplní text do jejich editovatelných sloupců. Dovednost `Webpages_Management_1.0` popisuje postup při čtení a ukládání stránek a složek. Po importu obou dovedností vyberte v katalogu asistenta. Stejný postup použijte při aktualizaci ze starší verze s pevně zadanými bloky.

1. Otevřete **AI nástroje → Dovednosti** a klepněte na tlačítko s ikonou GitHub **Importovat z GitHubu** vpravo v nástrojové liště.
2. V dialogu zkontrolujte dostupné položky. Klepnutím na **Náhled** rozbalíte obsah souboru pod řádkem; náhled můžete otevřít i bez označení položky.
3. Označte požadované dovednosti a klikněte na **Importovat vybrané**. Číslo v závorce udává počet označených položek. **Vybrat všechny** označí všechny položky, které lze importovat.
4. Zkontrolujte výsledek u každé položky a dialog zavřete.
5. Stejný postup zopakujte v **AI nástroje → Asistenti**. Nejprve musí existovat dovednosti, na které asistent odkazuje.
6. Importovaného asistenta otevřete a ověřte poskytovatele, model, **Povolit používání** a cílová pole. Import nenastavuje API klíč poskytovatele. Asistent se uživateli nabídne až po splnění běžných podmínek jeho dostupnosti.

V četě při rozpracované stránce můžete například zadat „Přidej sekci se dvěma službami, školení a podpora.“ Website Builder vybere vhodnou sekci z knihovny vybrané šablony a připraví obsah pro náhled. Pokud v knihovně chybí vhodný blok, asistent vám to sdělí. Chcete-li opravit pouze nadpis, označte jej v editovatelném sloupci a zadejte nový text.

## Aktualizace stávajících definic

Otevřete **Importovat z GitHubu** znovu. Při již otevřeném dialogu tlačítkem **Znovu načíst** získáte aktuální obsah katalogu a znovu ověříte stávající záznamy. Nejprve aktualizujte potřebné dovednosti a poté asistenty.

| Typ importu | Co znamená |
| --- | --- |
| **Nový záznam** | V aktuální doméně neexistuje odpovídající dovednost nebo asistent. Import vytvoří nový záznam. |
| **Aktualizace** | Odpovídající záznam již existuje. Označení neznamená, že WebJET našel rozdíl v obsahu; i stejný obsah se po potvrzení znovu uloží. |
| Chybové hlášení | Položku nelze vybrat, dokud neodstraníte uvedenou příčinu a katalog znovu nenačtete. |

Dovednosti se párují podle názvu, asistenti podle názvu a poskytovatele. Párování nerozlišuje velká a malá písmena. Změna názvu nad rámec velikosti písmen nebo změna poskytovatele asistenta znamená nový záznam.

![Aktualizace dovednosti s rozbaleným obsahem souboru a označenou položkou](github-skills-update.png)

Před potvrzením porovnejte náhled s místními úpravami. Při aktualizaci se nahradí **celý text instrukcí** au asistenta i nastavení uvedená v hlavičce souboru, například model, cílová pole nebo povolení používání. Instrukce se neslučují s místními změnami. Nastavení asistenta, která soubor neobsahuje, zůstávají zachována, stejně jako ID, původní zápis názvu, místní limity tokenů a adresa pro upozornění.

![Aktualizace asistenta s náhledem jeho nastavení a instrukcí](github-assistants-update.png)

Po kliknutí na **Importovat vybrané** se výsledek zobrazí u každé označené položky. Souhrn **Uloženo / Neúspěšné** umožní ověřit, zda prošel celý výběr. Úspěšně uložené řádky již nelze ve stejném zobrazení znovu označit. Neoznačené položky se nemění a import žádný záznam nemaže.

![Výsledek aktualizace vybrané dovednosti](github-skills-result.png)

![Výsledek aktualizace vybraného asistenta](github-assistants-result.png)

Po aktualizaci otevřete záznam v tabulce a zkontrolujte uložené instrukce. Chování ověřte v novém četě, aby výsledek neovlivnil starší kontext rozhovoru.

## Chyby při importu

Pokud asistent odkazuje na neexistující dovednost, import nejprve vypíše její název. Importujte ji v seznamu **Dovednosti** av dialogu asistentů klikněte na **Znovu načíst**.

![Zablokován import při chybějící dovednosti a neplatném souboru asistenta](github-missing-skills.png)

| Problém | Jak pokračovat |
| --- | --- |
| Neplatný soubor nebo hlavička asistenta | Opravte soubor podle [příkladu definice asistenta](#přidání-a-úprava-souborů-v-githubu) a po zpřístupnění na GitHube katalog znovu načtěte. |
| Více záznamů se stejnou identitou | Zkontrolujte duplicity v aktuální doméně a upravte jejich názvy nebo odstraňte nepotřebné záznamy. |
| Záznam se od načtení katalogu změnil | Pokud mezitím někdo záznam vytvořil, smazal, nahradil nebo upravil jeho instrukce, WebJET tuto položku přeskočí. Ostatní vybrané položky zpracuje. Klikněte na **Znovu načíst**, zkontrolujte typ importu i místní instrukce a položku znovu označte. |
| Složka nebo soubor není na GitHube dostupný | Ověřte, zda byl katalog publikován na nastavené větvi a zda je dostupné spojení s GitHubem. |
| Chyba uložení nebo nejistý výsledek | Zkontrolujte příslušný záznam v tabulce. Neúspěšná uložení se automaticky neopakují; před dalším pokusem použijte **Znovu načíst**. |

## Nastavení zdroje katalogu

Chcete-li použít jiný katalog, nastavte proměnnou `ai_githubCatalogUrl` v části **Nastavení → Konfigurace**. Výchozí adresa odkazuje na sdílený katalog WebJET CMS.

```text
https://api.github.com/repos/webjetcms/webjetcms/contents/.wj-assistants?ref=main
```

URL používá GitHub Contents API. Část `webjetcms/webjetcms` určuje vlastníka a repozitář, `.wj-assistants` kořenovou složku katalogu a parametr `ref` větev nebo značku.

Import k adrese automaticky přidává složku `skills` nebo `assistants`. Katalog musí být veřejně dostupný, protože požadavky na GitHub neobsahují přihlašovací údaje.

## Přidání a úprava souborů v GitHube

Nové soubory ukládejte přímo do příslušné složky katalogu v nastaveném repozitáři a větvi. Při výchozí cestě má katalog tuto strukturu:

```text
.wj-assistants/
├── README.md
├── assistants/
│   └── DOC-HTML-01 Website Builder.md
└── skills/
    ├── PageBuilder_1.0.md
    └── Webpages_Management_1.0.md
```

- **Dovednost:** vytvořte `.wj-assistants/skills/<názov zručnosti>.md`. Název souboru bez `.md` se použije jako název dovednosti ve WebJET CMS a celý obsah souboru jako její instrukce. Pokud do úvodní hlavičky mezi řádky `---` přidáte jednořádkový údaj `description`, import jím vyplní prázdné pole **Opis**. Stávající popis zůstane zachován.
- **Asistent:** vytvořte `.wj-assistants/assistants/<názov súboru>.md`. Soubor začíná konfigurací ve formátu JSON mezi řádky `---`, po které následuje prázdný řádek a instrukce. Povinné jsou neprázdné textové hodnoty `name`, `provider`, `action`, `className` a `fieldTo`. Název a poskytovatele při aktualizaci zachovejte.

Například tento soubor přidá četového asistenta do rychlého vyhledávání. Před importem přidejte dovednost `Webpages_Management_1.0`, na kterou odkazuje.

```markdown
---
{
  "name": "Správa stránok",
  "provider": "gemini",
  "model": "gemini-pro-latest",
  "active": true,
  "action": "live_chat",
  "className": "CHAT_SEARCH",
  "fieldTo": "top-search-field"
}
---

Pri úprave stránok postupuj podľa @skill(Webpages_Management_1.0).
```

Při importu se načítají soubory `.md` přímo v příslušné složce. Pokud seznam z GitHubu obsahuje 1 000 nebo více položek, import jej odmítne jako neúplný. Počet zahrnuje i položky, které nejsou definicemi.

Při úpravě stávající definice změňte její původní soubor. Pokud má import aktualizovat stejný záznam, zachovejte název souboru dovednosti, u asistenta hodnoty `name` a `provider` v hlavičce.

Změny uložte do Gitu a odešlete na GitHub (`commit` a `push`) do větve určené parametrem `ref`. Teprve potom budou dostupné v importu. Ve WebJET CMS otevřete **Importovat z GitHubu**, případně klikněte na **Znovu načíst**, zkontrolujte náhled a importujte vybrané položky. Nejprve importujte dovednosti a poté asistenty, kteří je používají.
