# AI Čet

V AI Četu můžete postupně zpřesňovat zadání, ptát se na obsah přiložených dokumentů nebo připravovat texty pro web. Vyberete si nakonfigurovaného asistenta a zadáte požadavek; na odpověď můžete navázat další zprávou. Možnost uchovat kontext rozhovoru závisí na poskytovateli, modelu a nastavení asistenta.

Čet otevřete dvěma způsoby:

| Umístění | K čemu slouží | Práce s obsahem stránky |
| --- | --- | --- |
| Karta **AI Čet** v rychlém vyhledávání | Samostatné rozhovory, práce s přílohami a uloženou historií. | Oznam **Bez obsahu z editoru** nad polem zprávy znamená, že se obsah otevřené stránky neposílá. Odpověď můžete zkopírovat. |
| Tlačítko AI u pole nebo v panelu editoru | Návrh a úprava obsahu konkrétního pole, textu nebo PageBuilder stránky. | Asistent obdrží obsah podle nastavení zdrojového pole nebo označený text. Odpověď vložíte až vlastním potvrzením. |

## Zahájení rozhovoru

1. V hlavičce administrace klikněte na **Hledat…** nebo stiskněte **Ctrl+K / ⌘K** a vyberte kartu **AI Čet**.
2. V pravém dolním rohu pole pro zprávu vyberte asistenta. Stejného univerzálního asistenta můžete vybrat i přes tlačítko AI u textového pole.
3. Napište požadavek a odešlete jej tlačítkem se šipkou nahoru nebo klávesou **Enter**. **Shift+Enter** vloží nový řádek.
4. Další požadavek napište do stejného pole. Například po návrhu programu školení můžete požádat o jeho zkrácení nebo doplnění přestávky.

Pokud má asistent zapnuto postupné načítání, při četě bez nástrojů odpověď přibývá po částech. Při práci s nástroji uvidíte průběh volání a následně hotovou odpověď. Tlačítkem **Zastavit** se čtvercovou ikonou přerušíte generování. Již přijatý text zůstane zobrazen. Samotné zavření dialogu ani přepnutí karty generování nezastaví.

Odpovědi zobrazují Markdown včetně nadpisů, seznamů, zvýraznění a tabulek. U jména odesílatele je čas zprávy. Vedle tlačítka **Kopírovat** vidíte počet tokenů spotřebovaných na danou odpověď. Ikona měřiče vedle pole zprávy zobrazí po přejetí myší, zaměření klávesnicí nebo klepnutí počet tokenů spotřebovaných v tomto četě. V přehledu jsou vstupní tokeny, výstupní tokeny a celková spotřeba. Pokud se v historii uložil pouze součet, u vstupních a výstupních tokenů se zobrazí pomlčka. Tlačítko **Kopírovat** zkopíruje původní text is Markdown značkami. Názvy tlačítek s ikonami se zobrazí v bublině po najetí myší nebo zaměření klávesnicí.

Pokud asistent potřebuje cílovou složku webové stránky, v odpovědi otevře strom složek. Můžete vybrat složku, kterou máte právo upravovat. Zkontrolujte cestu a potvrďte ji tlačítkem **Použít složku**. Čet odešle jeho ID jako další zprávu. Výběr ve četě nemění naposledy otevřenou složku v sekci **Web stránky**.

Pokud asistent vrátí HTML kód, například při tvorbě PageBuilder stránky, zobrazí se karta **Návrh obsahu**. Po dokončení odpovědi se automaticky otevře její **Náhled** a starší návrh se sbalí. Vysvětlení mimo HTML bloku zůstává viditelné.

- **Náhled** zobrazí výsledný vzhled. V editoru stránky používá CSS styly a obalové třídy načtené v klasickém editoru nebo PageBuilderu. V samostatném četě bez kontextu stránky používá základní formátování.
- Ikony **Desktop**, **Tablet** a **Mobil** přepnou šířku vykreslování na 1280, 768 a 375 pixelů. Širší návrh se zmenší tak, aby se vešel do okna četu.
- Ikona **Maximalizovat okno** otevře návrh na celou plochu četu. Ikona **Zmenšit okno** nebo klávesu **Esc** jej vrátí do odpovědi.
- **HTML kód** zobrazí zdrojový kód. Celou odpověď zkopírujete ikonou **Kopírovat** pod zprávou.

Prohlížení návrhu nemění obsah pole ani stránky. Vložíte jej až tlačítkem pod odpovědí. Náhled nespouští skripty ani vložené iframe, proto například mapa nebo dynamická aplikace nemusí zobrazit svůj konečný obsah. Kopírování celé odpovědi i vložení do stránky nadále používají původní obsah.

![Rozhovor s tabulkou programu školení a otevřenou historií četů](chat-history.png)

## Výběr dovednosti, skupiny nebo nástroje

Napište do zprávy znak `Napište do zprávy znak . Na kartě **Vše** se zobrazí první dvě položky z každé kategorie dostupné pro vybraného asistenta s vašimi oprávněními. Celý seznam naleznete na kartě dané kategorie.

![Nabídka dovedností, skupin a nástrojů po zadání znaku $](chat-references.png)

1. Za znak `1. Za znak  napište část názvu nebo popisu. Nástroje můžete vyhledat také podle metody HTTP, například ` $POST`. Metodu označuje barevný štítek.
2. Chcete-li zúžit výběr, přepněte na kartu **Dovednosti**, **Skupiny nástrojů** nebo **Nástroje**. Číslo na kartě udává počet výsledků vyhledávání. U každé skupiny vidíte, kolik jejích nástrojů může asistent použít.
3. Klepněte na položku nebo ji vyberte šipkami **↑** a **↓** a potvrďte klávesou **Enter** nebo **Tab**. Klávesou **Esc** nabídku zavřete bez výběru.

Na karty se z pole zprávy přesunete klávesami **Shift+Tab**. Šipkami **←** a **→** vyberte kartu a potvrďte ji klávesou **Enter**.

V rozepsané zprávě se místo hledaného výrazu zobrazí barevně zvýrazněný odkaz.

- **Dovednost** má fialové pozadí. Odkazem `@skill(Tvorba pracovnej verzie)` požádáte asistenta, aby použil daný postup.
- **Skupina nástrojů** má světle žluté pozadí. Při odkazu `@group(configuration)` vybere asistent vhodný nástroj ze skupiny Konfigurace.
- **Nástroj** má stejnou barvu jako štítek jeho HTTP metody. Například `GET` je zelený, `POST` modrý a `DELETE` červený. Odkazem `@tool(webpages_add)` vyberete konkrétní operaci, v tomto případě přidání webové stránky.

Při ručním zadávání se odkaz zvýrazní po napsání uzavírací závorky. Samotným výběrem nástroj nespustíte. Doplňte zadání a odešlete zprávu. Nadále platí vaše oprávnění a případná potvrzení.

## Volání nástrojů

Pokud poskytovatel podporuje nástroje, četový asistent bez výslovně přiřazených nástrojů, skupin či dovedností může sám vyhledat a použít nástroje dostupné přihlášenému uživateli včetně zápisu. Správce může výběr omezit v [instrukcích asistenta](../settings/README.md#karta---instrukce). Pokud například požádáte asistenta o vytvoření pracovní verze stránky z přílohy, může ji uložit již během rozhovoru.

Při složitějším zadání může asistent po načtení potřebných dovedností a nástrojů zobrazit **Plán úlohy**. WebJET zvýrazní aktuální krok a podle výsledku volání nástroje označí jeho stav. Pokud zná počet záznamů, může uvést i průběh, například 24 z 56 zkontrolovaných stránek. Asistent může plán upravit při příštím volání nástroje. Samotné zobrazení průběhu nevyžaduje další požadavek na model.

Klepnutím na nadpis plán sbalíte nebo rozbalíte. Po úspěšné odpovědi se plán se všemi dokončenými kroky sbalí automaticky. V uloženém četě najdete poslední stav plánu i po přerušení úkolu.

![Rozbalený plán s dokončenými kroky](chat-plan.png)

Při zpracování vidíte název právě volaného nástroje. Rozbalením **Volání nástrojů** zobrazíte jednotlivá volání v pořadí. Při zápisu naleznete pod odpovědí i výsledek operace a ID záznamů, pokud je nástroj vrátil. Při hromadném zápisu se mohou některé řádky uložit, i když nástroj ohlásí chybu. Při částečném nebo nejistém výsledku čet vynechá odkazy na otevření záznamů. Před opakováním požadavku zkontrolujte v cílové tabulce vrácené ID i ostatní řádky dávky.

Pokud se zobrazí hlášení **Asistent dosáhl limitu volání nástrojů**, ve stejném rozhovoru můžete hned zadat menší úlohu. Limit se vztahuje na počet volání i na celkovou velikost jejich výsledků v rámci jedné otázky. Při porovnávání velkých stránek je zkuste rozdělit do menších skupin. Před opakováním zápisu zkontrolujte již provedené změny.

Pokud nástroj potvrdí vytvoření záznamu a poskytne jeho adresu, klikněte na **Otevřít výsledek**. Například v nové kartě se otevře uložená verze stránky nebo se ve stromu označí vytvořená složka. Odkaz najdete také při odpovědi v historii četu.

Pokud v uloženém četě nástroj čeká na zápis, tlačítko **Zastavit** jej zruší iz jiné karty prohlížeče. Již spuštěný zápis může být dokončen.

### Příklad: vytvoření pracovní verze stránky

V tomto příkladu má asistent přiřazenou dovednost pro správu stránek s nástrojem `webpages_add`. K vytvoření stránky potřebujete právo přidávat stránky a přístup k cílové složce v aktuální doméně.

1. Otevřete **Hledat… → AI Čet**, začněte nový čet a vyberte asistenta.
2. Napište například: "Vytvoř pracovní verzi stránky Školení WebJET CMS s pozvánkou na školení pro redaktory. Před uložením se mě zeptej na složku."

![Výběr asistenta a připravené zadání k vytvoření pracovní verze stránky](chat-tools-start.png)

3. Když asistent požádá o cíl, vyberte složku v zobrazeném stromu. Zkontrolujte cestu pod stromem a klikněte na **Použít složku**. Výběr se odešle do stejného rozhovoru.

![Výběr cílové složky před uložením stránky](chat-folder.png)

4. Počkejte na dokončení odpovědi. Rozbalte **Volání nástrojů**: v ukázce se nejprve načte dovednost přes `ai_tools_load_skill` a poté se zavolá `webpages_add`. Konkrétní pořadí a počet volání závisí na asistentovi, modelu a zadání.
5. Pod odpovědí uvidíte **Pracovní verze vytvořená** a ID stránky. Klikněte na **Otevřít výsledek** a zkontrolujte vytvořenou verzi v nové kartě. Podle výsledku uložení může čet uvést i to, že stránka čeká na schválení, má naplánované zveřejnění nebo byla zveřejněna. Další zprávou můžete požádat o úpravu. Pokud má asistent přiřazen nástroj pro úpravu stránky, může změnu také uložit.

![Vytvořená pracovní verze s ID stránky a odkazem Otevřít výsledek](chat-tool-calls.png)

Snímky zobrazují ukázkové zadání a testovací údaje. ID stránky a spotřeba tokenů se při skutečném použití liší. Nástroj může změnit záznam již během rozhovoru; tlačítka **Přidat** a **Nahradit obsah** slouží k vložení textové odpovědi do pole v editoru a nejsou potvrzením zápisu nástroje. Chcete-li pouze návrh bez uložení, uveďte to přímo v zadání.

## Nový čet a návrat k rozhovoru

**Nový čet** zahájí samostatný rozhovor se zvoleným asistentem. Poslední výběr asistenta na kartě **AI Čet** se ukládá do uživatelských nastavení administrace a obnoví se i po obnovení stránky nebo opětovném přihlášení. Pokud již asistent není dostupný, vybere se první z aktuální nabídky. Čet u pole používá asistenta vybraného v editoru.

Pokud se ještě generuje odpověď, **Nový čet** ji zastaví. Uložený rozhovor tím nevymažete: zůstává v historii.

Po odeslání první zprávy se výběr asistenta uzamkne. Jiného asistenta si vyberete přes **Nový čet**. Rozepsaná zpráva a neodeslané přílohy se zachovají při přepnutí karty a zavření a opětovném otevření dialogu, dokud neopustíte aktuální stránku administrace. Rozepsané zprávy a neodeslané přílohy se na server neukládají.

### Ukládané a dočasné rozhovory

U asistentů **OpenAI** a **Gemini** s vypnutou volbou **Zapnout dočasný čet** a modelem podporujícím čet se odeslané zprávy a odpovědi ukládají na serveru. Najdete je v historii i po obnovení stránky nebo opětovném přihlášení. Rozhovory a přílohy jsou dostupné pouze jejich vlastníkovi v příslušné doméně.

Při ostatních nastaveních rozhraní upozorní, že rozhovor se neukládá. Takový čet se nepřidá do historie. V rychlém vyhledávání je nahrávání příloh dostupné pouze v ukládaném četě. V [čtu u pole](#čet-při-poli-av-editore-stránky) podporují OpenAI a Gemini přílohy i při dočasném rozhovoru. Po opuštění nebo obnovení stránky se jeho zobrazený obsah ztratí. Uchování předchozího kontextu u poskytovatele se řídí nastavením asistenta; samotný seznam zpráv v okně nezaručuje, že model pracuje s celým rozhovorem.

### Historie četů

Panel **Historie četů** je ve výchozím nastavení zobrazen. Ikonou postranního panelu vlevo v hlavičce jej můžete skrýt nebo znovu zobrazit. Tato volba se ukládá do uživatelských nastavení administrace a zachová se i po obnovení stránky či opětovném přihlášení; platí i pro čet při poli a v editoru stránky. Automatické zavření panelu na úzké obrazovce uloženou volbu nemění.

Klepnutím na název otevřete uložený čet. Vybraný rozhovor označuje barevné pozadí a fialový proužek.

Lupa v hlavičce panelu, před ikonou zavření, zobrazí pole **Hledat v historii…**. V něm můžete hledat podle názvu, textu zpráv, asistenta nebo poskytovatele. Vyhledávání zahrnuje i starší rozhovory, které ještě nejsou načteny v seznamu, a nerozlišuje velká písmena ani diakritiku. Vymazáním výrazu obnovíte celý seznam. Opětovným kliknutím na lupu nebo klávesou **Esc** vyhledávací pole skryjete a zrušíte filtr. Další **Esc** zavře panel historie.

Pokračování používá kontext uchovaný u poskytovatele. Pokud již není dostupný nebo se změní asistent, model či konfigurace poskytovatele, rozhovor může zůstat pouze pro čtení. Jeho zprávy můžete nadále číst a přílohy stahovat; na další práci začněte nový čet.

### Vymazání rozhovoru

Při rozhovoru klikněte na ikonu koše **Vymazat** a potvrďte vymazání. WebJET nejprve požádá poskytovatele o odstranění uložených odpovědí a poté odstraní lokální historii i přílohy.

Pokud poskytovatel vymazání nepotvrdí, můžete jej zkusit znovu nebo zvolit **Vymazat z WebJETu**. Pokud při přerušeném požadavku chybí ID odpovědi, zvolte **Vymazat z WebJETu**. Po potvrzení se vymažou historie i přílohy. Odpovědi mohou zůstat u poskytovatele a přes WebJET je již nebude možné odstranit.

## Přílohy

Přílohy jsou dostupné v ukládaných rozhovorech na kartě **AI Čet** iv četě u pole av editoru stránky s asistentem **OpenAI** nebo **Gemini**. Můžete například přiložit program školení a požádat asistenta, aby z něj vytvořil tabulku nebo pozvánku.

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

<a id="čet-pri-poli-a-v-editore-stránky"></a>

## Čet u pole av editoru stránky

Ve videu uvidíte, jak z přiloženého programu školení v PDF připravíte pozvánku, upřesníte ji ve stejném rozhovoru a vložíte do stránky. Po opětovném otevření editoru naleznete rozhovor v historii při obsahu stránky.

<div class="video-container">
    <iframe width="790" height="444" src="https://www.youtube.com/embed/60TS777DwrI" title="Ako vytvoriť pozvánku na web z PDF pomocou AI | WebJET CMS" frameborder="0" allow="accelerometer; autoplay; clipboard-write; encrypted-media; gyroscope; picture-in-picture" allowfullscreen></iframe>
</div>

U textového pole nebo v panelu nástrojů editoru klikněte na ikonu AI a vyberte asistenta s typem požadavku **Čet**. Napište zadání a odešlete jej. Označený text v podporovaném editoru má přednost před obsahem nastaveného **Zdrojového pole**. Pokud text neoznačíte, použije se zdrojové pole. Pokud ani to není nastaveno, obsah pole ani stránky se neposílá. Stejné pravidlo platí pro uložené i nové záznamy a hromadnou úpravu.

Před odesláním můžete rozbalit **Zdroj** a zkontrolovat, jaký obsah z editoru asistent obdrží. Při návratu do editoru se náhled zavře. Po opětovném rozbalení zobrazí aktuální obsah. Pokud jste mezitím obsah editoru upravili a výběr již není platný, čet vás vyzve, abyste znovu označili text a otevřeli asistenta. Rozepsaná zpráva zůstane v četě. Asistent s poskytovatelem **Prohlížeč** obdrží pouze vaši zprávu.

![Náhled obsahu zdrojového pole v četě](chat-source.png)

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
- **Neplatný krok při práci s nástroji** znamená, že WebJET nedokázal zpracovat krok navržený modelem. Model dostane důvod odmítnutí a může krok nejvýše dvakrát opravit. Pokud již nástroj vyhledal nebo uložil záznam, model při opravě pracuje s výsledkem jeho volání. Každá oprava přes poskytovatele spotřebovává tokeny. Pokud se odpověď nepodaří dokončit, čet podle typu chyby nabídne opakování požadavku nebo nový čet. Při opakování se nová odpověď zobrazí pod původní otázkou na místě předchozího pokusu.

Podrobnosti ukládání a REST rozhraní jsou v [dokumentaci pro programátora](../../../custom-apps/apps/ai/assistants/README.md#ukládané-rozhovory).
