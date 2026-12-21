# Seznam objednávek

Aplikace Seznam objednávek poskytuje přehled všech vytvořených objednávek pomocí elektronického obchodu, s možností jejich spravování.

Aplikace neumožňuje přidávání nových objednávek pomocí vytvoření/duplikování/importování. Povolené akce jsou pouze úprava/mazání/exportování.

![](datatable.png)

Můžete si všimnout, že sloupce **Jméno** a **Příjmení** mají některé hodnoty kombinované. První hodnota **vždy** zobrazuje jméno jako kontakt (fakturační jméno). Druhé jméno v závorce se zobrazí, pouze pokud byla zadána adresa doručení, která je jiná než fakturační. Protože fakturační jméno a jméno pro doručení se mohou lišit. Při filtrování se hledá shoda pro obě tyto hodnoty. Totéž platí iu sloupce příjmení.

## Úprava objednávky

Okno pro úpravu objednávky sestává z karet:
- Základní
- Osobní údaje
- Notifikace
- Platby
- Položky
- Objednávka
- Volitelná pole

### Karta Základní

Poskytuje základní informace o objednávce.

![](editor_basic.png)

Důležitý je parametr **Stav**, který indikuje aktuální stav objednávky, ve kterém se právě nachází.

![](editor_basic_status.png)

Zobrazené stavy jsou automaticky dostupné. Pokud si přejete přidat nové stavy, můžete tak učinit pomocí konfigurační proměnné `basketInvoiceBonusStatuses`. Nový stav přidáte jako hodnotu `status_id|translation_key`.

!>**Upozornění:** hodnota `status_id` musí být rovna nebo větší než číslo 10. Přidané stavy s menší hodnotou než 10 budou ignorovány.

Pokud zvolíte možnost **Odeslat notifikaci klientovi**, tak notifikace bude odeslána při uložení upravované objednávky. Přehled notifikace je v části [Karta Notifikace](#karta-notifikace).

### Karta Osobní údaje

Poskytuje přehled osobních údajů jako **kontakt**, **fakturační adresa**, **firemní údaje** a **adresa doručení**. Hodnoty jsou získány z formuláře při vytváření objednávky v elektronickém obchodě.

![](editor_personal-info.png)

### Karta Notifikace

Na této kartě můžete upravit předmět a text e-mailu pro zákazníka. Notifikace se odešle po uložení objednávky, pokud jste na [kartě Základní](#karta-základní) zvolili možnost **Odeslat notifikaci klientovi**.

WebJET CMS předvyplní předmět a text v jazyce objednávky. Ve stejném jazyce doplní i stav a přehled objednávky. Pokud při starší objednávce není jazyk uložen, použije výchozí jazyk webu.

- **Odesílatel** - automatický vyplněná hodnota s emailem aktuálně přihlášeného uživatele. Slouží jako email odesílatele notifikace a lze tuto adresu změnit.
- **Předmět** - automatický vyplněná hodnota s textem **Změna stavu objednávky (id objednávky)**. Slouží jako předmět odeslaného emailu (notifikace) a lze ji změnit.
- **Text notifikace** - tělo/text odeslaného emailu.
  - Hodnota `{STATUS}` bude při odeslání nahrazena aktuálním stavem objednávky.
  - Hodnota `{ORDER_DETAILS}` se nahradí [přehledem objednávky](#karta-zobrazení-objednávky). Použije se stejná šablona jako při potvrzení nové objednávky. Chcete-li odeslat pouze zprávu o změně stavu, odstraňte z textu `{ORDER_DETAILS}`.

![](editor_notify.png)

### Karta Platby

Poskytuje [přehled všech plateb](payments.md) k této objednávce (ve formě vnořené tabulky) a možnost správy plateb.

![](editor_payments.png)

### Karta Položky

Poskytuje přehled [všech položek objednávky](items.md) a možnost správy položek.

![](editor_items.png)

### Karta Zobrazení objednávky

Poskytuje celkový přehled objednávky, včetně plateb a položek. Tento přehled **není možné upravovat**, slouží pouze pro informační účely. Také se tento přehled vloží do odeslané [notifikace](#karta-notifikace) uživateli, jako náhrada hodnoty `{ORDER_DETAILS}`.

Při změně hodnot [plateb](#karta-platby) nebo hodnot [položek](#karta-položky) se tento přehled objednávky obnoví a poskytuje tak vždy aktuální informace.

![](editor_order_status.png)

### Karta Volitelná pole

V kartě Volitelná pole můžete nastavovat hodnoty polí podle potřeb vaší implementace.

![](editor_fields.png)

## Změna stavu objednávky

Pokud v objednávce byla přidána/změněna/vymazána platba nebo přidána/změněna/vymazána položka objednávky, na pozadí se automatický přepočítá poměr **zaplacené částky** a **sumy k úhradě**.

Podle poměru těchto částek se změní i samotný stav objednávky:
- pokud zaplacená částka je 0, tak stav objednávky bude **Nová (nezaplacená)**
- pokud zaplacená částka **nepokrývá** celkovou částku objednávky, stav objednávky bude **Částečně zaplacena**
- pokud zaplacená částka **pokrývá** celkovou částku objednávky, stav objednávky bude **Zaplacena**

## Vymazání objednávky

Chcete-li vymazat objednávku, je třeba nejprve změnit stav na **Stornovaná**. Po vymazání se automaticky vymažou i související platby a položky objednávky.