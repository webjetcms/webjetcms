# AI Čet

V AI Četu můžete postupně zpřesňovat zadání, ptát se na obsah přiložených dokumentů nebo připravovat texty pro web. Vyberete si nakonfigurovaného asistenta a zadáte požadavek; na odpověď můžete navázat další zprávou. Možnost uchovat kontext rozhovoru závisí na poskytovateli, modelu a nastavení asistenta.

Čet otevřete dvěma způsoby:

| Umístění | K čemu slouží | Práce s obsahem stránky |
| --- | --- | --- |
| Karta **AI Chat** v rychlém vyhledávání | Samostatné rozhovory, přílohy a uložená historie. | Oznámení **Bez obsahu z editoru** nad polem zprávy znamená, že se obsah otevřené stránky neposílá. Odpověď můžete zkopírovat. |
| Tlačítko AI u pole nebo v panelu editoru | Návrh a úprava obsahu konkrétního pole, textu nebo PageBuilder stránky. | Asistent obdrží obsah podle nastavení zdrojového pole nebo označený text. Odpověď vložíte až vlastním potvrzením. |

## Zahájení rozhovoru

1. V hlavičce administrace klikněte na **Hledat…** nebo stiskněte **Ctrl+K / ⌘K** a vyberte kartu **AI Chat**.
2. V pravém dolním rohu pole pro zprávu vyberte asistenta. Stejného univerzálního asistenta můžete vybrat i přes tlačítko AI u textového pole.
3. Napište požadavek a odešlete jej tlačítkem se šipkou nahoru nebo klávesou **Enter**. **Shift+Enter** vloží nový řádek.
4. Další požadavek napište do stejného pole. Například po návrhu programu školení můžete požádat o jeho zkrácení nebo doplnění přestávky.

Při zapnutém postupném načítání se odpověď v chatu bez nástrojů zobrazuje po částech. Při práci s nástroji uvidíte průběh volání a potom hotovou odpověď. Tlačítko **Zastavit** se čtvercovou ikonou přeruší generování. Již přijatý text zůstane zobrazen. Samotné zavření dialogu ani přepnutí karty generování nezastaví.

Odpovědi zobrazují Markdown včetně nadpisů, seznamů, zvýraznění a tabulek. U jména odesílatele je čas zprávy. Vedle tlačítka **Kopírovat** vidíte počet tokenů spotřebovaných na danou odpověď. Najeďte na měřidlo vedle pole zprávy, zaměřte jej klávesnicí nebo na něj klepněte pro zobrazení vstupních, výstupních a celkových tokenů rozhovoru. Pokud je uložen pouze součet, u vstupu a výstupu se zobrazí pomlčka. **Kopírovat** zkopíruje původní text včetně značek Markdown. Název tlačítka s ikonou se zobrazí po najetí myší nebo zaměření klávesnicí.

Pokud asistent potřebuje cílovou složku pro stránku, v odpovědi otevře strom složek. Vyberte složku, kterou smíte upravovat, zkontrolujte cestu a potvrďte ji tlačítkem **Použít složku**. Chat odešle její ID jako další zprávu. Výběr v chatu nemění naposledy otevřenou složku v sekci **Webové stránky**.

Pokud asistent vrátí HTML kód, například při tvorbě PageBuilder stránky, zobrazí se karta **Návrh obsahu**. Po dokončení odpovědi se automaticky otevře její **Náhled** a starší návrh se sbalí. Vysvětlení mimo HTML bloku zůstává viditelné.

- **Náhled** zobrazí výsledný vzhled. V editoru stránky používá CSS styly a obalové třídy načtené v klasickém editoru nebo PageBuilderu. V samostatném četě bez kontextu stránky používá základní formátování.
- Ikony **Desktop**, **Tablet** a **Mobil** přepnou šířku vykreslování na 1280, 768 a 375 pixelů. Širší návrh se zmenší tak, aby se vešel do okna četu.
- Ikona **Maximalizovat okno** otevře návrh na celou plochu četu. Ikona **Zmenšit okno** nebo klávesu **Esc** jej vrátí do odpovědi.
- **HTML kód** zobrazí zdrojový kód. Celou odpověď zkopírujete ikonou **Kopírovat** pod zprávou.

Prohlížení návrhu nemění obsah pole ani stránky. Vložíte jej až tlačítkem pod odpovědí. Náhled nespouští skripty ani vložené iframe, proto například mapa nebo dynamická aplikace nemusí zobrazit svůj konečný obsah. Kopírování celé odpovědi i vložení do stránky nadále používají původní obsah.

![Rozhovor s tabulkou programu školení a otevřenou historií četů](chat-history.png)

## Výběr dovednosti, skupiny nebo nástroje

Do zprávy napište `$`. Karta **Vše** zobrazí první dvě položky z každé kategorie dostupné pro vybraného asistenta s vašimi oprávněními. Celý seznam najdete na kartě dané kategorie.

![Nabídka dovedností, skupin a nástrojů po zadání znaku $](chat-references.png)

1. Za `$` napište část názvu nebo popisu. Nástroje můžete hledat také podle HTTP metody, například `$POST`. Metodu označuje barevný štítek.
2. Výběr zúžíte na kartách **Dovednosti**, **Skupiny nástrojů** nebo **Nástroje**. Číslo na kartě označuje počet výsledků. U každé skupiny vidíte, kolik jejích nástrojů může asistent použít.
3. Klikněte na položku nebo ji vyberte šipkami **↑** a **↓** a potvrďte klávesou **Enter** nebo **Tab**. Klávesou **Esc** nabídku zavřete bez výběru.

Z pole zprávy se na karty přesunete pomocí **Shift+Tab**. Šipkami **←** a **→** vyberte kartu a potvrďte klávesou **Enter**.

V rozepsané zprávě se místo hledaného výrazu zobrazí barevně zvýrazněný odkaz.

- **Dovednosti** mají fialové pozadí. Odkazem `@skill(Tvorba pracovní verze)` požádáte asistenta, aby použil daný postup.
- **Skupiny nástrojů** mají světle žluté pozadí. Při odkazu `@group(configuration)` vybere asistent vhodný nástroj ze skupiny Konfigurace.
- **Nástroje** mají barvu štítku své HTTP metody. Například `GET` je zelený, `POST` modrý a `DELETE` červený. Odkazem `@tool(webpages_add)` vyberete konkrétní operaci, v tomto případě přidání stránky.

Při ručním zadání se odkaz zvýrazní po napsání závěrečné závorky. Výběrem nástroj pouze vložíte do rozepsané zprávy. Doplňte zadání a zprávu odešlete. Nadále platí vaše oprávnění a případná potvrzení.

## Volání nástrojů

Pokud poskytovatel podporuje nástroje, může asistent v chatu bez výslovně přiřazených nástrojů, skupin či dovedností vyhledat a použít nástroje přihlášeného uživatele včetně zápisu. Správce může výběr omezit v [instrukcích asistenta](../settings/README.md#karta-instrukce). Pokud například požádáte o vytvoření konceptu stránky z přílohy, asistent jej může uložit už během rozhovoru.

U složitějšího zadání může asistent po načtení potřebných dovedností a nástrojů zobrazit **Plán úlohy**. WebJET zvýrazní aktuální krok a podle výsledku volání označí jeho stav. Pokud zná počet záznamů, může uvést průběh, například 24 z 56 zkontrolovaných stránek. Při dalším volání může plán upravit. Zobrazení průběhu využívá stávající požadavek na model.

Kliknutím na nadpis plán sbalíte nebo rozbalíte. Po úspěšné odpovědi se plán se všemi dokončenými kroky automaticky sbalí. Uložený chat uchová jeho poslední stav i při přerušení úlohy.

![Rozbalený plán s dokončenými kroky](chat-plan.png)

Během zpracování uvidíte název právě volaného nástroje. Rozbalením **Volání nástrojů** zobrazíte volání v pořadí. U zápisu najdete pod odpovědí také výsledek a vrácená ID záznamů. Při hromadném zápisu se mohou některé řádky uložit i při chybě. Při částečném nebo nejistém výsledku chat vynechá odkazy na záznamy. Před opakováním zkontrolujte v cílové tabulce vrácená ID i ostatní řádky dávky.

Pokud nástroj potvrdí vytvoření záznamu a poskytne jeho adresu, klikněte na **Otevřít výsledek**. V nové kartě se otevře uložená verze stránky nebo se ve stromu označí vytvořená složka. Odkaz najdete také u odpovědi v historii chatu.

V uloženém chatu tlačítkem **Zastavit** zrušíte čekající zápis i z jiné karty prohlížeče. Již spuštěný zápis se může dokončit.

### Příklad vytvoření pracovní verze stránky

V příkladu má asistent přiřazenou dovednost pro správu stránek s nástrojem `webpages_add`. Potřebujete právo přidávat stránky a přístup k cílové složce v aktuální doméně.

1. Otevřete **Hledat… → AI Chat**, začněte nový chat a vyberte asistenta.
2. Napište „Vytvoř koncept stránky Školení WebJET CMS s pozvánkou na školení pro redaktory. Před uložením se mě zeptej na cílovou složku.“

![Vybraný asistent a připravené zadání pro vytvoření pracovní verze stránky](chat-tools-start.png)

3. Jakmile vás asistent požádá o cíl, vyberte složku ve stromu, zkontrolujte cestu pod ním a klikněte na **Použít složku**. Výběr se odešle do stejného rozhovoru.

![Výběr cílové složky před uložením stránky](chat-folder.png)

4. Počkejte na odpověď a rozbalte **Volání nástrojů**. V ukázce se nejprve načte dovednost přes `ai_tools_load_skill` a poté se zavolá `webpages_add`. Pořadí a počet volání závisí na asistentovi, modelu a zadání.
5. Pod odpovědí uvidíte **Pracovní verze vytvořena** a ID stránky. Klikněte na **Otevřít výsledek** a zkontrolujte verzi v nové kartě. Podle výsledku může chat také oznámit, že stránka čeká na schválení, má naplánované zveřejnění nebo byla publikována. Další zprávou si můžete vyžádat úpravu. Asistent s nástrojem pro úpravu ji může také uložit.

![Vytvořená pracovní verze s ID stránky a odkazem Otevřít výsledek](chat-tool-calls.png)

Snímky používají ukázková data. ID stránek i spotřeba tokenů se v praxi liší. Nástroj může změnit záznam již během rozhovoru. **Přidat** a **Nahradit obsah** vkládají textovou odpověď do pole editoru. Pokud chcete pouze návrh bez uložení, uveďte to v zadání.

## Nový čet a návrat k rozhovoru

**Nový čet** zahájí samostatný rozhovor se zvoleným asistentem. Poslední výběr asistenta na kartě **AI Chat** se ukládá do uživatelských nastavení administrace a obnoví se i po obnovení stránky nebo opětovném přihlášení. Pokud již asistent není dostupný, vybere se první z aktuální nabídky. Čet u pole používá asistenta vybraného v editoru.

Pokud se ještě generuje odpověď, **Nový čet** ji zastaví. Uložený rozhovor tím nevymažete: zůstává v historii.

Po odeslání první zprávy se výběr asistenta uzamkne. Jiného vyberete přes **Nový chat**. Rozepsaná zpráva a neodeslané přílohy se zachovají při přepnutí karty nebo opětovném otevření dialogu, dokud neopustíte aktuální stránku administrace. Na server se neukládají.

### Ukládané a dočasné rozhovory

U asistentů **OpenAI** a **Gemini** s vypnutou volbou **Zapnout dočasný čet** a modelem podporujícím čet se odeslané zprávy a odpovědi ukládají na serveru. Najdete je v historii i po obnovení stránky nebo opětovném přihlášení. Rozhovory a přílohy jsou dostupné pouze jejich vlastníkovi v příslušné doméně.

U ostatních nastavení rozhraní upozorní, že se rozhovor neuloží do historie. V rychlém vyhledávání lze přílohy nahrát pouze v ukládaném chatu. V [chatu u pole](#chat-u-pole-a-v-editoru-stránky) podporují OpenAI a Gemini přílohy i v dočasném rozhovoru. Po opuštění nebo obnovení stránky se jeho zobrazený obsah ztratí. Uchování kontextu u poskytovatele se řídí nastavením asistenta. Samotný seznam zpráv nezaručuje, že model pracuje s celým rozhovorem.

### Historie četů

Panel **Historie četů** je ve výchozím nastavení zobrazen. Ikonou postranního panelu vlevo v hlavičce jej můžete skrýt nebo znovu zobrazit. Tato volba se ukládá do uživatelských nastavení administrace a zachová se i po obnovení stránky či opětovném přihlášení; platí i pro čet při poli a v editoru stránky. Automatické zavření panelu na úzké obrazovce uloženou volbu nemění.

Klepnutím na název otevřete uložený čet. Vybraný rozhovor označuje barevné pozadí a fialový proužek.

Lupa v hlavičce panelu, před ikonou zavření, zobrazí pole **Hledat v historii…**. V něm můžete hledat podle názvu, textu zpráv, asistenta nebo poskytovatele. Vyhledávání zahrnuje i starší rozhovory, které ještě nejsou načteny v seznamu, a nerozlišuje velká písmena ani diakritiku. Vymazáním výrazu obnovíte celý seznam. Opětovným kliknutím na lupu nebo klávesou **Esc** vyhledávací pole skryjete a zrušíte filtr. Další **Esc** zavře panel historie.

Pokračování používá kontext uchovaný u poskytovatele. Pokud již není dostupný nebo se změní asistent, model či konfigurace poskytovatele, rozhovor může zůstat pouze pro čtení. Jeho zprávy můžete nadále číst a přílohy stahovat; na další práci začněte nový čet.

### Vymazání rozhovoru

Při rozhovoru klikněte na ikonu koše **Vymazat** a potvrďte vymazání. WebJET nejprve požádá poskytovatele o odstranění uložených odpovědí a poté odstraní lokální historii i přílohy.

Pokud poskytovatel smazání nepotvrdí, zkuste je znovu nebo zvolte **Smazat z WebJETu**. Pokud u přerušeného požadavku chybí ID odpovědi, zvolte **Smazat z WebJETu**. Potvrzením se smaže místní historie i přílohy. Odpovědi mohou zůstat u poskytovatele a přes WebJET již nepůjdou odstranit.

## Přílohy

Přílohy jsou dostupné v ukládaných rozhovorech na kartě **AI Chat** i v chatu u pole a v editoru stránky s asistentem **OpenAI** nebo **Gemini**. Můžete například přiložit program školení a požádat asistenta, aby z něj vytvořil tabulku nebo pozvánku.

1. Klepněte na ikonu plus **Nahrát soubor**, přetáhněte soubory kamkoli do plochy četu nebo vložte obrázek ze schránky do pole zprávy. Soubor můžete také přetáhnout ze svého počítače.
2. Zkontrolujte názvy souborů a náhledy obrázků. Nechtěnou přílohu před odesláním odstraňte tlačítkem **×**.
3. Doplňte požadavek a odešlete zprávu. Odeslat můžete i samotné přílohy bez textu.

![Přiložený soubor CSV a požadavek připravený k odeslání](chat-attachment.png)

| Omezení | Podporovaná hodnota |
| --- | --- |
| Počet příloh v jedné zprávě | Nejvíce 5 |
| Celková velikost příloh jedné zprávy | Ne více než 10 MB |
| Obrázky | PNG, JPEG, WebP |
| Dokumenty | PDF, DOCX, XLSX, PPTX |
| Textové soubory v UTF-8 | TXT, MD, CSV, TSV, JSON, XML, HTML, HTM, CSS, JS, JAVA, SQL, YAML, YML, LOG |
| Text získaný z příloh jedné zprávy | Ne více než 100 000 znaků |
| Počet stran PDF | Ne více než 200 |

Dokumenty musí obsahovat čitelný text. Skenované PDF bez textové vrstvy se nezpracují. Obsah dokumentů se použije jako kontext rozhovoru. Obrázky nejprve popíše zvolený model a tento popis se přidá do kontextu; model proto musí podporovat obrazový vstup. Zpracování obrázků také spotřebovává tokeny. Hlasový vstup není podporován.

### Soubory ve četě

Ikona **Soubory v četě** vpravo v hlavičce otevře panel se soubory ze všech zpráv vybraného rozhovoru. Rozlišuje **Nahrané** a **Vygenerované** soubory, pokud je asistent v odpovědi vrátí. Můžete v nich hledat podle názvu a kliknutím je stáhnout. Neodeslané přílohy se v tomto panelu ještě nezobrazují.

![Panel Soubory v četě s přílohou použitou při tvorbě tabulky](chat-files.png)

Přílohu stáhnete i kliknutím na její název nebo ikonu stahování přímo při zprávě. Soubor se stáhne pod původním názvem. Přílohy zůstávají dostupné i po obnovení stránky, dokud rozhovor nevymažete. Na úzké obrazovce se panely historie a souborů zobrazují přes rozhovor vždy po jednom.

## Chat u pole a v editoru stránky

Ve videu uvidíte, jak z přiloženého programu školení v PDF připravíte pozvánku, upřesníte ji ve stejném rozhovoru a vložíte do stránky. Po opětovném otevření editoru naleznete rozhovor v historii při obsahu stránky.

<div class="video-container">
    <iframe width="790" height="444" src="https://www.youtube.com/embed/60TS777DwrI" title="Ako vytvoriť pozvánku na web z PDF pomocou AI | WebJET CMS" frameborder="0" allow="accelerometer; autoplay; clipboard-write; encrypted-media; gyroscope; picture-in-picture" allowfullscreen></iframe>
</div>

U textového pole nebo v panelu nástrojů editoru klikněte na ikonu AI a vyberte asistenta s typem požadavku **Čet**. Napište zadání a odešlete jej. Označený text v podporovaném editoru má přednost před obsahem nastaveného **Zdrojového pole**. Pokud text neoznačíte, použije se zdrojové pole. Pokud ani to není nastaveno, obsah pole ani stránky se neposílá. Stejné pravidlo platí pro uložené i nové záznamy a hromadnou úpravu.

Před odesláním rozbalte **Zdroj** a zkontrolujte, co asistent dostane z editoru. Při návratu do editoru se náhled zavře. Po opětovném rozbalení ukáže aktuální obsah. Pokud úprava zneplatnila výběr, chat vás vyzve, abyste znovu označili text a otevřeli asistenta. Rozepsaná zpráva zůstane v chatu. Asistent s poskytovatelem **Prohlížeč** obdrží pouze vaši zprávu.

![Náhled obsahu zdrojového pole v chatu](chat-source.png)

Při označeném textu v editoru obdrží asistent i pokyn vrátit pouze upravený HTML fragment se zachováním jeho struktury. Například při požadavku na tučné písmo má doplnit značky `<strong>` přímo do textu bez přidání nadpisu či obalů PageBuildera. Tento pokyn má při úpravě výběru přednost před pravidly asistenta pro tvorbu celé stránky a nezávisí na nastavených CSS třídách obalů. Platí pro dočasné i ukládané čety zpracované serverovým poskytovatelem.

Okno četu můžete přesunout tažením za horní lištu, aby nezakrývalo text stránky. Po zaměření lišty klávesou **Tab** jej můžete posouvat i šipkami; se **Shift** se posouvá větším krokem. Obsah editoru můžete upravovat i při otevřeném četě.

Tlačítko **Minimalizovat čet** (minus) vpravo nahoře skryje okno do AI ikony v pravém dolním rohu. Klepnutím na **Obnovit čet** se vrátíte ke stejnému rozhovoru, rozepsané zprávě, neodeslaným přílohám a otevřeným panelům. Zachová se i pozice okna; probíhající odpověď pokračuje během minimalizování. Při zmenšení prohlížeče se přesunuté okno přizpůsobí tak, aby zůstalo dostupné. Minimalizovaný čet obnovíte i původním tlačítkem AI při stejném poli, které je dostupné klávesou **Tab**. Zavření editoru odstraní i minimalizovanou ikonu.

U asistentů **OpenAI** a **Gemini** můžete přidat soubory ikonou plus **Nahrát soubor**, přetažením do zprávy nebo vložením obrázku ze schránky. Platí stejné [formáty a limity příloh](#přílohy) jako na kartě AI Čet. Asistent obdrží obsah příloh spolu s obsahem pole nebo označeným textem. Přílohy můžete používat i při zapnuté volbě **Zapnout dočasný čet**.

Odpověď se nejprve zobrazí v četě. Obsah pole nebo stránky změníte až tlačítkem pod dokončenou odpovědí:

| Tlačítko | Výsledek |
| --- | --- |
| **Přidat** (plus) | Přidá odpověď na konec obsahu cílového pole nebo stránky. |
| **Nahradit obsah** (ikona nahrazení) | Nahradí obsah cílového pole nebo stránky odpovědí. |
| **Nahradit označený text** | Při platném výběru v editoru nahradí pouze označenou část. |
| **Kopírovat** | Zkopíruje odpověď do schránky. |

![Čet u textového pole s ikonami pro přidání, nahrazení a kopírování odpovědi](chat-editor.png)

Po vložení odpovědi se v liště četu zobrazí **Zrušit vložení**. Vrátí stav před posledním vložením, pokud jste mezitím obsah dále neupravili. Pokud se označený text změnil, čet odmítne přepsat neaktuální výběr; označte text znovu a znovu otevřete asistenta.

V PageBuilderu může odpověď obsahovat i HTML bloky. Jejich přidání nebo nahrazení se provede stejnými tlačítky pod odpovědí. Další úpravy zadáváte novou zprávou v četě. Změny stránky nakonec uložte obvyklým tlačítkem editoru.

![Stránka kadeřnického salonu vložená z odpovědi asistenta do PageBuildera](../datatables/pb-chat-success.png)

Při uloženém záznamu otevřete ikonou **Historie četů** rozhovory patřící ke stejnému poli téhož záznamu. Například historie pole obsahu stránky nezobrazí rozhovory k jejímu názvu ani k obsahu jiné stránky. Seznam zahrnuje čety různých asistentů pro toto pole; můžete v něm vyhledávat, otevřít starší rozhovor a pokračovat v něm. I při otevřené starší odpovědi zůstávají dostupná tlačítka pro vložení obsahu.

U podporovaných asistentů OpenAI a Gemini s vypnutou volbou **Zapnout dočasný čet** se zprávy i přílohy ukládají. Historie zůstává dostupná po zavření editoru nebo obnovení stránky a je oddělena od samostatných rozhovorů v rychlém vyhledávání. Nové, ještě neuložené záznamy a hromadná úprava více záznamů používají dočasný čet bez ukládané historie.

Zavření okna AI zachová rozepsanou zprávu a neodeslané přílohy, dokud zůstává otevřený editor. Zavření samotného editoru je zahodí a zruší běžící požadavky; již uložené rozhovory tím nevymažete. U dočasných čet se zprávy ani přílohy v CMS trvale neukládají.

## Dostupnost a řešení problémů

- **Karta AI Čet se nezobrazuje:** uživatel potřebuje oprávnění k používání AI asistentů.
- **Není dostupný žádný asistent:** správce musí povolit asistenta s typem požadavku **Čet**, nakonfigurovat jeho poskytovatele a přidat `top-search-field` mezi cílová pole nebo `CHAT_SEARCH` mezi entity. Postup je v [nastavení četového asistenta](../settings/README.md#nastavení-četového-asistenta).
- **Tlačítko pro přidání příloh je neaktivní:** asistent nepodporuje přílohy, čet právě zpracovává požadavek nebo je dostupný pouze pro čtení. Na kartě AI Čet v rychlém vyhledávání musí být navíc zapnuto ukládání rozhovoru.
- **Přílohu nelze zpracovat:** ověřte formát, velikost a čitelnost textu; u obrázku i podporu obrazového vstupu modelem.
- **Neplatný krok při práci s nástroji** znamená, že WebJET nedokázal zpracovat krok navržený modelem. Model dostane důvod a může krok nejvýše dvakrát opravit. Pokud nástroj již našel nebo uložil záznam, model při opravě využije jeho výsledek. Každá oprava přes poskytovatele spotřebuje tokeny. Pokud odpověď nelze dokončit, chat podle typu chyby nabídne nový pokus nebo nový rozhovor. Při opakování nahradí odpověď předchozí pokus pod původní otázkou.

Podrobnosti ukládání a REST rozhraní jsou v [dokumentaci pro programátora](../../../custom-apps/apps/ai/assistants/README.md#ukládané-rozhovory).
