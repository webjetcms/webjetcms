# Používání AI asistentů

Logika využívání AI asistentů je jednotná napříč celým CMS, aby měl uživatel konzistentní zážitek bez ohledu na kontext. V této kapitole naleznete přehled chování asistenta v datových tabulkách, editoru webových stránek, v nástroji PageBuilder, při označení textu i v editoru obrázků.

## Textová pole

Asistent u textového pole (jednořádkové pole i `textarea`) slouží k vygenerování nového obsahu nebo úpravě existujícího. Spouští se přes tlačítko <button class="btn btn-outline-secondary btn-ai" type="button"><i class="ti ti-sparkles"></i></button> na konci pole.

![](textarea-focus.png)

Po kliknutí se otevře okno se všemi dostupnými asistenty pro dané pole. Jsou přehledně rozděleni do skupin (např. **Generování**, **Vylepšení**). U každého je název, ikona a poskytovatel.

![](textarea-assistants.png)

Klepnutím na asistenta se spustí jeho provedení. Má-li povoleno postupné načítání, výsledek se bude zobrazovat po částech; jinak se zobrazí až po dokončení.

![](textarea-waiting.png)

Při běžném generování textu se výsledek po dokončení vloží do pole. V okně se zobrazí potvrzení a spotřeba tokenů. Tlačítkem <button class="btn btn-outline-secondary btn-ai-undo" type="button"><i class="ti ti-arrow-back"></i> Zrušit změnu</button> obnovíte původní hodnotu.

![](textarea-done.png)

### Asistent se zápisovým nástrojem

Textový asistent s [nástrojem pro zápis](../settings/README.md#karta-instrukce) může například vytvořit stránku z označeného textu. Odpověď se zobrazí v okně asistenta a obsah pole zůstane zachován. U zápisu uvidíte název nástroje, výsledek a případné ID záznamu. Při nejistém výsledku zkontrolujte před dalším spuštěním záznam v příslušné tabulce. Hlášení **Nebyly provedeny žádné změny.** znamená, že asistent při zpracování požadavku nic nezapsal.

### Vstup od uživatele

Pokud asistent vyžaduje dodatečné pokyny, po jeho zvolení se nejprve zobrazí formulář pro zadání vstupu namísto okamžitého spuštění.

Asistenti, kteří potřebují vstup uživatele, mají při názvu ikonu<i class="ti ti-blockquote has-user-prompt"></i> pro snadné rozlišení.

![](textarea-prompt.png)

Pole může mít zástupný text (`placeholder`) s návodem jak správně zadat požadavek. Pokud je pole prázdné a 2x do něj kliknete (nebo stisknete klávesu `TAB`), tak se tento zástupný text přenese jako editovatelný text do pole. Můžete tak snadno upravit potřebné části a použít jej jako základ vašeho požadavku.

Po zadání pokynů stiskněte **Generovat**. Další průběh (načtení, vložení výsledku, možnost vrácení) je stejný jako u asistenta bez uživatelského vstupu.

![](textarea-prompt-loading.png)

### Quill

Jelikož i pole typu `Quill` patří mezi textová pole, AI asistenti pro něj fungují stejně jako pro klasická textová pole. Jediný rozdíl je v umístění ikony, která není na konci pole, ale v hlavičce mezi nástroji.

![](quill.png)

## Obrázková pole

Asistent u obrázkového pole slouží k vygenerování nebo úpravě obrázku. Spouští se přes tlačítko <button class="btn btn-outline-secondary btn-ai" type="button"><i class="ti ti-sparkles"></i></button> na konci pole.

![](image-focus.png)

Po kliknutí se otevře okno se všemi dostupnými asistenty pro dané pole. Jsou přehledně rozděleni do skupin (např. **Generování**, **Úprava**). U každého je název, ikona a poskytovatel.

![](image-assistants.png)

Klepnutím na asistenta se spustí jeho provedení. Pokud si vyberete asistenta, který má upravit již existující obrázek (např. **Odstranit pozadí**), ale obrázkové pole nemá nastaven žádný obrázek, vrátí se chybová hláška.

![](image-error-1.png)

Pokud pole obsahuje obrázek, spustí se zpracování a zobrazí se indikace průběhu.

![](image-loading.png)

Po dokončení se zobrazí potvrzení, informace o spotřebě tokenů a náhled výsledku. Pomocí tlačítka<a target="_blank" class="zoom-in"><i class="ti ti-zoom-in"></i></a> si můžete obrázek otevřít v plné velikosti na nové kartě.

Po výběru obrázku zkontrolujte **Název obrázku** a **Umístění**. Při úpravě vlastního obrázku se pole předvyplní podle původního souboru. Ve stromu můžete vybrat jinou složku, do níž smíte zapisovat. Ukládat lze do `/images`, `/files`, `/shared` a jejich podsložek.

Pro uložení stiskněte **Uložit obrázek**.

![](image-done.png)

WebJET v cílové složce zkontroluje zadaný i navržený název v podobě, v jaké by jej uložil. Při porovnání vynechá příponu a nerozlišuje velikost písmen. Pokud například existuje `Foto.jpg`, u názvu `foto.png` si vyžádá potvrzení. V dialogu máte následující možnosti.

- **Přepsat soubor** uloží obrázek pod zadaným názvem.
- **Přejmenovat soubor na** uloží obrázek pod navrženým názvem. Tato možnost se zobrazí, pokud je název volný.
- **Zrušit** vás vrátí k výběru. Můžete změnit obrázek, název i složku a znovu kliknout na **Uložit obrázek**.

Pokud kontrola názvu selže, zůstanete u výběru obrázku a zobrazí se chyba. Po úspěšném uložení se do pole vloží cesta k uloženému obrázku.

![](image-name-select.png)

### Vstup od uživatele

Pokud asistent vyžaduje dodatečné pokyny, zobrazí se formulář. Doplňující pole se určují podle možností konkrétního **poskytovatele, modelu a operace**, proto se mohou měnit. Zobrazit se mohou například:

- **Počet obrázků**,
- **Rozměr**,
- **Kvalita**,
- **Poměr stran**.

CMS zobrazí pouze pole a hodnoty, které vybraný model podporuje. Pokud model pro danou operaci nepublikuje žádné doplňkové možnosti, formulář bude obsahovat pouze uživatelský pokyn.

Asistenti, kteří potřebují vstup uživatele, mají při názvu ikonu<i class="ti ti-blockquote has-user-prompt"></i> .

![](image-prompt.png)

Pokud vybraný model podporuje pole **Počet obrázků**, může v jednom požadavku vygenerovat více výsledků. Na příkladu níže bylo nastaveno číslo 3.

Vybrat a uložit můžete jen jeden výsledek – zvolíte jej kliknutím. Všechny náhledy lze otevřít přes<a target="_blank" class="zoom-in"><i class="ti ti-zoom-in"></i></a> .

![](image-select.png)

### Problémy s obsahem

Poskytovatel může odmítnout požadavek, pokud pokyny obsahují chráněnou nebo citlivou entitu (známá osoba, postava, licencovaná značka apod.). Konkrétní pravidla se liší podle **poskytovatele**. V takovém případě se může vrátit chybová hláška `PROHIBITED_CONTENT`.

![](image-error-2.png)

## Editor webových stránek

Asistenti fungují také v editoru webových stránek a slouží k vygenerování nového obsahu nebo úpravě stávajícího obsahu stránky. Spouštějí se přes ikonu<button class="btn-ai" type="button"><i class="ti ti-sparkles"></i></button> umístěnou v panelu nástrojů webového editoru.

![](ckeditor.png)

Po kliknutí se otevře okno se všemi dostupnými asistenty pro dané pole. Jsou přehledně rozděleni do skupin (např. **Generování**, **Copywriting**, **Vylepšení**). U každého je název, ikona a poskytovatel.

![](ckeditor-assistants.png)

Klepnutím na asistenta se spustí jeho provedení. Má-li povoleno postupné načítání, výsledek se bude zobrazovat po částech; jinak se zobrazí až po dokončení. Pokud se bude obsah načítat po částech, může to vzbudit dojem, že struktura stránky se pokazila, ale vše se vrátí do normálu, když se načte celý obsah.

![](ckeditor-loading.png)

Po úspěšném dokončení se výsledný obsah automaticky vloží do stránky. V okně se zobrazí potvrzení a informace o spotřebě tokenů. Pokud výsledek nevyhovuje, pomocí tlačítka<button class="btn btn-outline-secondary btn-ai-undo" type="button"><i class="ti ti-arrow-back"></i>Zrušit změnu</button> vrátíte původní hodnotu.

V tomto případě je asistent nastaven tak (a to i doporučujeme při úpravě obsahu stránky), aby v okně ještě popsal všechny změny, které provedl na obsahu stránky, čímž nabízí zpětnou vazbu, co bylo potřeba upravit.

![](ckeditor-done.png)

### Pouze část textu

Nemusíte upravovat celý obsah stránky. Asistent pracující s `CKEditor` podporuje i úpravy pouze vybrané části. Pokud označíte pouze část obsahu a následně zavoláte asistenta, upraví pouze danou vybranou část.

![](ckeditor-text-selection.png)

## PageBuilder

Asistenti fungují také v `PageBuilder` a slouží k vygenerování nového obsahu nebo úpravě existujícího obsahu stránky vloženého v `PageBuilder`. Spouštějí se přes ikonu<button class="btn-ai" type="button"><i class="ti ti-sparkles"></i></button> umístěnou v panelu nástrojů.

![](page_builder.png)

Po kliknutí se otevře okno se všemi dostupnými asistenty pro dané pole. Jsou přehledně rozděleni do skupin (např. **Generování**, **Copywriting**, **Vylepšení**). U každého je název, ikona a poskytovatel.

![](page_builder-assistants.png)

Kliknutím asistenta spustíte. Při běžné úpravě textu se zpracuje každý blok samostatně. Asistent se zápisovým nástrojem se spustí jednou pro celý výběr nebo obsah zdrojového pole. Okno průběžně ukazuje počet zpracovaných bloků z celkového počtu.

![](page_builder-loading.png)

Po úspěšném dokončení se výsledný obsah automaticky vloží do stránky. V okně se zobrazí potvrzení a informace o spotřebě tokenů. Pokud výsledek nevyhovuje, pomocí tlačítka<button class="btn btn-outline-secondary btn-ai-undo" type="button"><i class="ti ti-arrow-back"></i>Zrušit změnu</button> vrátíte původní hodnotu.

V tomto případě je asistent nastaven tak (a to i doporučujeme při úpravě obsahu stránky), aby v okně ještě popsal všechny změny, které provedl na obsahu stránky, čímž nabízí zpětnou vazbu, co bylo potřeba upravit.

![](page_builder-done.png)

### Pouze část textu

Nemusíte upravovat celý obsah stránky. Asistent pracující s `PageBuilder` podporuje i úpravy pouze vybrané části. Pokud označíte pouze část obsahu a následně zavoláte asistenta, upraví pouze danou vybranou část.

![](page_builder-selection.png)

## Režim čet

V PageBuilderu můžete z podkladů vytvořit stránku a pak ji upravovat ve stejném rozhovoru. Chcete-li rozhovor později otevřít z historie, novou stránku nejprve uložte a znovu otevřete v editoru. U nové, ještě neuložené stránky je čet dočasný (neuloží se do historie). Doporučujeme vám tedy novou stránku nejprve uložit až poté upravovat její text pro zachování historie.

V panelu nástrojů klikněte na ikonu AI a vyberte asistenta **Webový designér (PageBuilder)**. Ikonou plus **Nahrát soubor** přiložte podklad. Může to být PDF s textovou vrstvou, dokument Word (DOCX) nebo prezentace PowerPoint (PPTX). Do zprávy napište například „Podle PDF vytvoř stránku kadeřnického salonu s úvodním blokem, službami a otevíracími hodinami.“ Odešlete zprávu.

![Zadání pro webového designéra s přiloženým PDF salonu](pb-chat-prompt.png)

Po odeslání zprávy asistent připraví HTML bloky. Když odpověď dokončí, na kartě **Návrh obsahu** se automaticky otevře **Náhled**. Ikonami **Desktop**, **Tablet** a **Mobil** si zkontrolujte, jak se bloky zobrazí na různých obrazovkách. Tlačítkem **Maximalizovat okno** zvětšíte náhled na celou plochu četu. Klávesou **Esc** se vrátíte k odpovědi.

![Návrh stránky salonu s přepínači zařízení a tlačítky pro vložení bloků](pb-chat-preview.png)

Když vám návrh vyhovuje, klikněte pod odpovědí na **Nahradit obsah**. Až tímto krokem vložíte navržené bloky do stránky. Chcete-li původní bloky ponechat a nové připojit na konec, použijte **Přidat**. Tlačítkem **Minimalizovat čet** (minus vpravo nahoře) minimalizujete okno četu do malé ikony vpravo dole a můžete pokračovat v práci přímo ve stránce.

![Stránka salonu vytvořená z PDF a ikona minimalizovaného četu](pb-chat-success.png)

Klepnutím na ikonu AI v pravém dolním rohu obnovíte tentýž čet. Přílohu už nemusíte posílat znovu. Napište například "Změň hlavní nadpis na Super Barber Bernolákovo a přidej blok s tipy pro péči o vlasy. Vrať celou upravenou stránku."

![Pokračování v četě s požadavkem na úpravu stránky](pb-chat-edit.png)

Pod novou odpovědí klikněte na **Nahradit obsah** a zkontrolujte výsledek v PageBuilderu. Pokud jste obsah mezitím ručně neupravili, poslední krok můžete vrátit tlačítkem **Zrušit vložení**. Hotovou stránku uložte v editoru.

![Upravená stránka s novým nadpisem po druhé zprávě](pb-chat-edit-success.png)

Při uložené stránce a asistentovi OpenAI nebo Gemini s vypnutým dočasným četem najdete zprávy i přílohy přes **Historie četů** u téhož pole stránky. Rozhovor můžete otevřít i po zavření a opětovném otevření editoru. Když ho už nepotřebujete, klikněte u jeho názvu na ikonu koše a potvrďte vymazání.

Stejný režim lze podle nastavení asistenta použít také v textových polích a v editoru stránky. Výběr textu, přílohy a historii popisuje kapitola [Chat u pole a v editoru stránky](../chat/README.md#chat-u-pole-a-v-editoru-stránky).

## Obrázky ve stránce

AI asistenta můžete využít i při vkládání obrázků do webové stránky. Tlačítko asistenta se nachází v pravém dolním rohu na konci pole s adresou obrázku.

![](page-image.png)

Po kliknutí se otevře okno se všemi dostupnými asistenty, se kterými se pracuje stejně, jak je popsáno v části [Obrázková pole](./README.md#obrázková-pole)

![](page-image-assistants.png)

## Prázdné pole

U prázdného pole můžete otevřít **Chat** nebo spustit textového asistenta, který získá podklady ze zadání, přiřazené dovednosti či dostupného nástroje. Asistenti vyžadující existující obsah se zobrazí až po jeho doplnění. Překlad například potřebuje text a úprava obrázku potřebuje obrázek.

Ne vždy se ale používá stejné pole pro vstupní hodnotu. Například v editaci webové stránky je asistent ke generování Názvu webové stránky z jejího textu. Pokud text web stránky je zatím prázdný nemusí se tato možnost zobrazit.

![Upozornění u prázdného pole s názvem skupiny](no-assistants-available.png)

*Pokud všichni asistenti pro toto pole potřebují vstupní text, WebJET zobrazí toto upozornění. Po zadání textu znovu otevřete nabídku asistentů.*
