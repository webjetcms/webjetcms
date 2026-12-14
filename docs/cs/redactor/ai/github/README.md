# Import z GitHubu

Import přenese vybrané definice [asistentů](../settings/README.md) a [dovedností](../skills/README.md) ze sdíleného katalogu na GitHubu do aktuální domény. Stejným tlačítkem přidáte nové definice i aktualizujete stávající. Změny na GitHubu se do uložených definic promítnou až při dalším importu.

## První import dovedností a asistenta

Chcete-li v editoru vytvářet stránky s asistentem **DOC-HTML-01 Website Builder**, nejprve vyberte obě jeho dovednosti. `PageBuilder_1.0` popisuje strukturu HTML bloků a `Webpages_Management_1.0` postup čtení a ukládání stránek a složek. Po jejich importu vyberte v katalogu asistenta.

1. Otevřete **AI nástroje → Dovednosti** a klikněte na **Importovat z GitHubu** s ikonou GitHub vpravo na nástrojové liště.
2. Zkontrolujte dostupné položky. Kliknutím na **Náhled** rozbalíte obsah souboru pod řádkem. Náhled lze otevřít i před označením položky.
3. Označte požadované dovednosti a klikněte na **Importovat vybrané**. Číslo v závorce udává počet vybraných položek. **Vybrat vše** označí všechny položky dostupné k importu.
4. Zkontrolujte výsledek u každé položky a zavřete dialog.
5. Postup zopakujte v **AI nástroje → Asistenti**. Dovednosti, na které asistent odkazuje, již musí existovat.
6. Otevřete importovaného asistenta a ověřte poskytovatele, model, **Povolit používání** a cílová pole. API klíč poskytovatele nastavte samostatně. Asistent se uživatelům nabídne po splnění běžných podmínek dostupnosti.

## Aktualizace existujících definic

Znovu otevřete **Importovat z GitHubu**. V otevřeném dialogu klikněte na **Znovu načíst** pro získání aktuálního katalogu a novou kontrolu stávajících záznamů. Nejprve aktualizujte potřebné dovednosti, potom asistenty.

| Typ importu | Význam |
| --- | --- |
| **Nový záznam** | V aktuální doméně odpovídající dovednost či asistent neexistuje. Import vytvoří záznam. |
| **Aktualizace** | Odpovídající záznam již existuje. Označení neznamená, že se obsah liší. Po potvrzení se uloží i shodný obsah. |
| Chybové hlášení | Položku můžete vybrat až po odstranění uvedené příčiny a opětovném načtení katalogu. |

Dovednosti se párují podle názvu, asistenti podle názvu a poskytovatele. Velikost písmen se nerozlišuje. Jiná změna názvu nebo změna poskytovatele asistenta znamená nový záznam.

![Vybraná aktualizace dovednosti s rozbaleným obsahem souboru](github-skills-update.png)

Před potvrzením porovnejte náhled s místními úpravami. Aktualizace přepíše **celý text instrukcí** a u asistenta také nastavení uvedená v hlavičce souboru, například model, cílová pole nebo povolení používání. Instrukce se s místními úpravami neslučují. Zachovají se neuvedená nastavení, ID, původní zápis názvu, místní limity tokenů i adresa pro upozornění.

![Aktualizace asistenta s náhledem jeho nastavení a instrukcí](github-assistants-update.png)

Po kliknutí na **Importovat vybrané** se u každé označené položky zobrazí výsledek. Souhrn **Uloženo / Neúspěšné** ukáže, zda se podařil celý výběr. Úspěšně uložené řádky již ve stejném zobrazení nelze znovu označit. Nevybrané položky se nemění a import žádné záznamy nemaže.

![Výsledek aktualizace vybrané dovednosti](github-skills-result.png)

![Výsledek aktualizace vybraného asistenta](github-assistants-result.png)

Po aktualizaci otevřete záznam v tabulce a zkontrolujte uložené instrukce. Postup ověřte v novém chatu, aby výsledek neovlivnil starší kontext rozhovoru.

## Chyby při importu

Pokud asistent odkazuje na neexistující dovednost, import vypíše její název. Importujte ji v seznamu **Dovednosti** a v dialogu asistentů klikněte na **Znovu načíst**.

![Zablokovaný import kvůli chybějící dovednosti a neplatnému souboru asistenta](github-missing-skills.png)

| Problém | Jak postupovat |
| --- | --- |
| Neplatný soubor nebo hlavička asistenta | Opravte soubor podle [příkladu definice asistenta](#přidávání-a-úpravy-souborů-na-githubu) a po jeho zpřístupnění na GitHubu katalog znovu načtěte. |
| Více záznamů se stejnou identitou | Zkontrolujte duplicity v aktuální doméně. Upravte jejich názvy nebo odstraňte nepotřebné záznamy. |
| Složka nebo soubor není na GitHubu dostupný | Ověřte, že byl katalog publikován v nastavené větvi a že je GitHub dostupný. |
| Chyba uložení nebo nejistý výsledek | Zkontrolujte záznam v tabulce. Neúspěšné uložení se automaticky neopakuje. Před dalším pokusem použijte **Znovu načíst**. |

## Nastavení zdroje katalogu

Adresu, na které import hledá soubory, určuje JavaScriptová konstanta `GITHUB_AI_CATALOG_URL` v souboru [src/main/webapp/admin/v9/views/pages/settings/ai-catalog.js](../../../../../src/main/webapp/admin/v9/views/pages/settings/ai-catalog.js).

```javascript
const GITHUB_AI_CATALOG_URL = 'https://api.github.com/repos/webjetcms/webjetcms/contents/.wj-assistants?ref=feature%2F58870-ai_chat-pridat-podporu-pre-nastroje';
```

URL používá GitHub Contents API. `webjetcms/webjetcms` určuje vlastníka a repozitář, `.wj-assistants` kořenovou složku katalogu a `ref` větev nebo značku. V příkladu jde o větev `feature/58870-ai_chat-pridat-podporu-pre-nastroje` s lomítkem zapsaným jako `%2F`.

Pro jiný katalog změňte v konstantě příslušné části URL. Import automaticky přidá složku `skills` nebo `assistants`. Zdroj se nastavuje v kódu. Katalog musí být veřejně dostupný, protože požadavky na GitHub neobsahují přihlašovací údaje.

## Přidávání a úpravy souborů na GitHubu

Nové soubory uložte přímo do příslušné složky katalogu v nastaveném repozitáři a větvi. Výchozí uspořádání uvádí následující příklad.

```text
.wj-assistants/
├── README.md
├── assistants/
│   └── DOC-HTML-01 Website Builder.md
└── skills/
    ├── PageBuilder_1.0.md
    └── Webpages_Management_1.0.md
```

- **Dovednost.** Vytvořte `.wj-assistants/skills/<název dovednosti>.md`. Název souboru bez `.md` určí název dovednosti ve WebJET CMS a celý soubor její instrukce. Jednořádkový údaj `description` v úvodní hlavičce mezi řádky `---` vyplní prázdné pole **Popis**. Existující popis se zachová.
- **Asistent.** Vytvořte `.wj-assistants/assistants/<název souboru>.md`. Na začátek vložte konfiguraci JSON mezi řádky `---`, po nich prázdný řádek a instrukce. Povinné jsou neprázdné textové hodnoty `name`, `provider`, `action`, `className` a `fieldTo`. Při aktualizaci zachovejte název a poskytovatele.

Tento příklad přidá asistenta do chatu v rychlém vyhledávání. Nejprve importujte odkazovanou dovednost `Webpages_Management_1.0`.

```markdown
---
{
  "name": "Správa stránek",
  "provider": "gemini",
  "model": "gemini-pro-latest",
  "active": true,
  "action": "live_chat",
  "className": "CHAT_SEARCH",
  "fieldTo": "top-search-field"
}
---

Při úpravě stránek postupuj podle @skill(Webpages_Management_1.0).
```

Import čte soubory `.md` přímo v příslušné složce. Seznam s 1 000 nebo více položkami z GitHubu odmítne jako neúplný. Počet zahrnuje i položky, které nejsou definicemi.

Při úpravě existující definice změňte původní soubor. Pro aktualizaci stejného záznamu zachovejte název souboru dovednosti nebo u asistenta hodnoty `name` a `provider` v hlavičce.

Změny uložte do Gitu a odešlete na GitHub (`commit` a `push`) do větve určené parametrem `ref`. Potom ve WebJET CMS otevřete **Importovat z GitHubu** nebo klikněte na **Znovu načíst**, zkontrolujte náhled a importujte vybrané položky. Nejprve importujte dovednosti a potom asistenty, kteří je používají.
