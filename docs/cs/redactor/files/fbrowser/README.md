# Průzkumník

Průzkumník slouží k nahrávání, vyhledávání a správu souborů a složek.

Sestává z několika částí:

- panel nástrojů
- strom složek
- hlavní plocha
- patička s cestou k otevřené složce a údaji o položkách

![](page.png)

## Vyhledávání složek

Nad stromem složek je pole **Název složky**, které funguje podobně jako v galerii. Vyberte způsob porovnání **Obsahuje**, **Začíná na**, **Končí na** nebo **Rovná se**, zadejte název a stiskněte Enter nebo tlačítko s lupou. Vyhledávání prohledá i nerozbalené složky v dostupných větvích a nerozlišuje velká písmena ani diakritiku.

Během vyhledávání je strom složek neaktivní. Průzkumník zvýrazní nalezené složky tučným písmem a rozbalí je nadřazené složky. Pokud se některou větev nepodaří prohledat, zobrazí se upozornění a výsledky z ostatních větví zůstanou dostupné.

Klepnutím na název otevřete složku. Filtr zrušíte tlačítkem s křížkem nebo stisknutím klávesy Escape ve vyhledávacím poli. Vyhledávání souborů na panelu nástrojů funguje nezávisle na tomto filtru.

![Vyhledávání složek se zachovanou hierarchií](folder_search.png)

## Panel nástrojů

Dostupnost tlačítek závisí na vybraných položkách a oprávnění k práci s nimi. Název akce se zobrazí v bublinové nápovědě po podržení kurzoru nad tlačítkem. Stejnou nápovědu používají i soubory, strom složek a dialogy.

Nástroje jsou rozděleny do tří karet:

- Soubor
- Nástroje
- Export - Import

### Karta Soubor

Karta Soubor nabízí základní možnosti pro práci jako:

-<button class="btn btn-sm btn-success"><span><i class="ti ti-upload"></i></span></button> , **Nahrát soubory**, nahraje soubory do otevřené složky.
-<button class="btn btn-sm btn-success"><span><i class="ti ti-folder-plus"></i></span></button> , **Nová složka**, vytvoří složku v aktuálním umístění.
-<button class="btn btn-sm btn-danger"><span><i class="ti ti-cut"></i></span></button> , **Vystřihnout**, připraví označené položky k přesunu. Po vložení do cílové složky se odstraní z původního umístění.
-<button class="btn btn-sm btn-outline-secondary"><span><i class="ti ti-copy"></i></span></button> , **Kopírovat**, připraví označené položky ke kopírování.
- <button class="btn btn-sm btn-outline-secondary"><span><i class="ti ti-clipboard"></i></span></button> , **Vložit**, vloží zkopírované nebo vystřižené položky do otevřené složky.

-<button class="btn btn-sm btn-outline-secondary"><span><i class="ti ti-list"></i></span></button> , **Seznam**, změní zobrazení souborů/složek v pracovní zóně na tabulkové zobrazení.
- <button class="btn btn-sm btn-outline-secondary"><span><i class="ti ti-layout-grid"></i></span></button> , **Ikony**, změní zobrazení souborů/složek v pracovní zóně pro zobrazení pomocí ikon.

Seznam | Ikony
:-------------------------:|:-------------------------:

![](page_sorted_B.png)

 | ![](page_sorted_A.png)

- <button class="btn btn-sm btn-outline-secondary"><span><i class="ti ti-arrows-up-down"></i></span></button> , **Seřadit**, umožňuje seřadit soubory/složky podle vybraného kritéria.

![](sort_menu.png)

### Karta Nástroje

Karta **Nástroje** obsahuje náhled, informace o položce, stahování, přejmenování, úpravu, duplikování, práci s archivy a vymazání. Přepínač zobrazení, řazení a vyhledávání jsou dostupné i na této kartě.

![Panel na kartě Nástroje](toolbar_tools.png)

- <button class="btn btn-sm btn-outline-secondary"><span><i class="ti ti-file-download"></i></span></button> , **Stáhnout**, umožňuje stažení vybraného souboru (POUZE souboru).

-<button class="btn btn-sm btn-outline-secondary"><span><i class="ti ti-eye"></i></span></button> , **Náhled**, poskytuje rozdílnou funkcionalitu v závislosti na zvoleném elementu, základem je vždy dialogové okno, které lze zvětšit/zmenšit. Najednou může být otevřeno vždy **jen jedno okno**. Při výběru jiného souboru/složky se okno aktualizuje (neotevře se nové). Pomocí šipek umíte měnit zvolený soubor/složku v aktuálně zvolené lokaci.
  - Složka nebo běžný soubor, poskytne informaci o názvu a poslední úpravě.
  - Textový soubor jako `text/plain`, `text/html`, `text/jsp`, `text/javascript`, `text/css`, `text/xml`, `text/x-js`, `text/markdown`, otevře soubor v dialogovém okně (soubor se však **nedá upravit**).
  - Obrázek se zobrazí jako náhled v dialogovém okně.

Složka/soubor            |  Textové soubory           | Obrázek
:-------------------------:|:-------------------------:|:-------------------------:

![](quicklook_folder.png)

  |  ![](quicklook_file.png)  | ![](quicklook_image.png)

- <button class="btn btn-sm btn-outline-secondary"><span><i class="ti ti-info-square-rounded"></i></span></button> **Získat info** otevře okno s podrobnostmi o vybraném souboru nebo složce. Najednou můžete otevřít více takových oken. Při výběru více souborů uvidíte jejich počet a společnou velikost. Pokud výběr obsahuje také složky, společná velikost se nezobrazí.

Složka | Soubor
:-------------------------:|:-------------------------:

![](info_folder.png)

 | ![](info_file.png)

Velikost složky se po otevření okna **Získat info** vypočítá na pozadí včetně souborů v podsložkách, ke kterým máte přístup. Během výpočtu se zobrazuje průběžná velikost a počet zkontrolovaných složek. Zavřením okna se probíhající výpočet zastaví. Při chybě jej můžete zopakovat tlačítkem **Zkusit znovu**.

Výpočet je dostupný pro složky souborového systému. Pokud vidíte název složky, ale nemáte přístup k jejímu obsahu, okno **Získat info** jeho velikost nezobrazí. Průzkumník také vynechá symbolické odkazy, virtuální kořeny a položky webových stránek.

Tlačítkem **Kopírovat odkaz** zkopírujete adresu souboru. Pokud jsou k dispozici kontrolní součty souboru, najdete je v rozbalovací části **Technické údaje**.

<br><br>

-<button class="btn btn-sm btn-warning"><span><i class="ti ti-edit"></i></span></button> , **Upravit**, umožňuje úpravy souborů a POUZE souborů. Bližší informace v části [Úprava souborů](../fbrowser/file-edit/README.md).
-<button class="btn btn-sm btn-duplicate"><span><i class="ti ti-copy"></i></span></button> , **Duplikovat**, umožňuje duplikovat označené složky/soubory. Klonované složky/soubory se uloží do stejné lokace, ze které byly duplikovány.
-<button class="btn btn-sm btn-danger"><span><i class="ti ti-trash"></i></span></button> , **Vymazat**, umožňuje permanentně vymazat zvolené složky/soubory.
-<button class="btn btn-sm btn-outline-secondary"><span><i class="ti ti-abc"></i></span></button> , **Přejmenovat**, umožňuje přejmenovat složku/soubor. Zvolena může být ve stejnou chvíli pouze jedna složka/soubor.
<br><br>

-<button class="btn btn-sm btn-outline-secondary"><span><i class="ti ti-archive"></i></span></button>, **Vytvořit archiv**, umožňuje archivovat všechny označené složky/soubory do jednoho ZIP archivu (ZIP je jediný podporován). Archiv se uloží do stejné lokace jako zvolené složky/soubory.
- <button class="btn btn-sm btn-outline-secondary"><span><i class="ti ti-archive-off"></i></span></button> , **Extrahovat soubory z archivu**, umožňuje extrahování dat z označených ZIP archivů. Extrahování se provede ve stejné lokalitě, ve které se archiv nachází.

### Karta Export - Import

Klikem na kartu Export - Import se otevře dialogové okno k exportu/importu/rollback-u souborů.

![](import-export.png)

Exporty, rozbalené importy i zálohy se ukládají do [neveřejného úložiště `syncExportStorageDir`](../../webpages/import-export.md#Úložiště-exportů-a-obnovy). Úložiště může být mimo webový kořen Tomcatu.

- **Export** vytvoří archiv ZIP, TGZ nebo výpis JSON. Odkaz ke stažení může použít autor exportu s právem na synchronizaci v původní doméně.
- **Import** rozbalí ZIP nebo TGZ do složky `import-files-<UUID>/`. Soubory můžete prohlížet, porovnat a importovat pouze ve stejném pořadu a na doméně, na které jste archiv nahráli. Pokud přepnete doménu, vraťte se před pokračováním na původní doménu. Po potvrzení importu nebo úspěšném nahrání dalšího archivu na téže doméně WebJET odstraní předchozí pracovní složku.
- **Rollback** obnoví původní soubory a odstraní ty, které import přidal. Před importem zaškrtněte **Vytvořit zálohu**. Správce s přístupem ke všem složkám může obnovit nejnovější zálohu dané domény. Po úspěšné obnově WebJET tuto zálohu odstraní a zpřístupní předchozí.

Naplánovaná úloha `AiTempFileRemover` odstraňuje hotové exporty a nedokončené importy starší 24 hodin. **Zálohy pro rollback uchovává bez časového omezení.**

Při aktualizaci přeneste z původního `rollbackArchivePath` každou složku s datem a její stejnojmenný soubor `.json` do `syncExportStorageDir/rollback/files-d<ID domény>/`. Zachovejte jejich názvy, například `31-12-2025_15-30-00/` a `31-12-2025_15-30-00.json`. Na jednodoménové instalaci bez dělení dat použijte `files-d1/`. WebJET starší zálohy automaticky nepřesouvá.

### Vyhledávání

V poli **Hledat ve složce…** zadáte název souboru nebo jeho část včetně přípony a stisknete Enter. Ve výchozím nastavení se prohledává aktuální složka. V nabídce pod polem můžete zvolit i vyhledávání **V podsložkách**.

![Volba rozsahu vyhledávání](search.png)

Nejsou-li nalezeny žádné soubory, hlavní plocha zobrazí hlášení a tlačítka **Zrušit vyhledávání** a **Hledat i v podsložkách**. Druhé tlačítko rozšíří hledání stejného výrazu na vnořené složky; při již zapnutém rekurzivním hledání se nezobrazuje.

Hledání v aktuální složce | Hledání iv podsložkách
:----------------------------:|:---------------------------:

![](search_normal.png)

 | ![](search_recursive.png)

Vyhledávání zrušíte tlačítkem s křížkem v poli nebo tlačítkem **Zrušit vyhledávání** na hlavní ploše. Vyhledávání souborů je nezávislé na filtru názvu složky nad stromem.

## Navigační lišta

Vlevo v patičce vidíte cestu k otevřené složce. Klepnutím na název nadřazené složky do něj přejdete. Ikona domku otevře nabídku kořenů, například **Média všech stránek**, **Všechny soubory** a **Webové stránky**, podle vašich oprávnění.

Tlačítkem **Kopírovat cestu** vedle názvu složky zkopírujete jeho URL adresu, i když máte označený soubor. Pokud například otevřete **Média všech stránek / Foto galerie / o-spolecnosti**, do schránky se zkopíruje cesta bez domény `/images/gallery/o-spolocnosti`.

Pokud složka v části **Webové stránky** nemá vlastní URL adresu, zkopíruje se cesta z navigační lišty.

Vlevo je strom složek. Šipkou při názvu rozbalíte nebo sbalíte podsložky; kliknutím na název otevřete složku na hlavní ploše.

Šířka navigační lišty není fixní, a lze ji měnit podle potřeby. Stromová struktura podporuje také `Drag and Drop`, čili umožňuje přesouvání složek. Každý řádek se složkou může obsahovat ikony:

-<span><i class="ti ti-home"></i></span> , hlavní složka, která již nemá nad sebou rodičovskou složku
-<span><i class="ti ti-lock"></i></span> , uzamčená složka, povoleno je pouze čtení
-<span><i class="ti ti-caret-right-filled"></i></span> , složka která obsahuje pod-složky, ale seznam je sbalen
-<span><i class="ti ti-caret-down-filled"></i></span> , složka která obsahuje pod-složky, a seznam je rozbalen

![](navbar.png)

## Hlavní plocha

Hlavní plocha zobrazuje přímý obsah otevřené složky. Vnořené soubory uvidíte až po otevření podsložky nebo při vyhledávání v podsložkách.

V prázdné složce se zobrazí oznámení. Máte-li oprávnění nahrávat soubory, zobrazí se také výzva k jejich přesunutí a tlačítko k nahrání.

Jako "Navigační lišta", "Hlavní plocha" také podporuje `Drag and Drop` akci.
!>**Upozornění:** akce `Drag and Drop` funguje také mezi "Hlavní plocha" a "Navigační lišta", takže můžete složku/soubor přesunout z plochy přímo do složky navigační lišty.

**Levý klik**, slouží k označení složek a souborů.

**Dvojitý levý klik**, na:

- složka, provede její otevření
- na textový soubor typů `text/plain`, `text/html`, `text/jsp`, `text/javascript`, `text/css`, `text/xml`, `text/x-js`, `text/markdown`, spustí akci úpravy
- na jiné nepodporované soubory jako `.tld`, neudělá nic

**Pravý klik** slouží hlavně k zobrazení nejpoužívanějších nástrojů z [Panelu nástrojů](#panel-nástrojů). Zobrazí se malé okno s dostupnými nástroji, které se mohou lišit podle toho, na které položce jste klikli. U souboru nebo složky je v záhlaví nabídky jeho název.

Pravý klik na plochu       |  Pravý klik na složku  | Pravý klik na soubor
:-------------------------:|:-------------------------:|:-------------------------:

![](rc_workspace.png)

      |  ![](rc_folder.png)       | ![](rc_file.png)

Jak můžete vidět z předchozí série obrázků, zobrazené nástroje se liší v závislosti na zvoleném elementu. Například pro soubor máme zobrazenou možnost **Stáhnout** ale pro složku ne, nakolik povoleno je POUZE stahování souborů.
Také jste si mohli všimnout nástrojů, které jsme si v sekci [Panelu nástrojů](#panel-nástrojů) nezmínili, protože nemají vlastní tlačítko v panelu. Jedná se o nástroje:

-<span><i class="ti ti-reload"></i></span> , **Obnovit**, je to akce nad hlavní plochou, která provede opětovné načtení dat aktuální složky.
-<span><i class="ti ti-file-plus"></i></span> , **Nový soubor**, je to akce nad hlavní plochou, umožňuje okamžitě v aktuální složce vytvořit textový soubor těchto typů `TEXT, CSS, HTML`.
-<span><i class="ti ti-folder-cog"></i></span> , **Nastavení složky**, je to akce nad složkou, bližší informace v části [Nastavení adresáře](../fbrowser/folder-settings/README.md).
-<span><i class="ti ti-maximize"></i></span> , **Zobrazit soubor**, otevře soubor v nové kartě.
-<span><i class="ti ti-file-upload"></i></span> , **Aktualizovat soubor**, je to akce nad souborem, umožňuje nahrát nový soubor, který nahradí zvolený soubor (nad kterém jsme volali tuto akci).
-<span><i class="ti ti-file-settings"></i></span> , **Nastavení souboru**, je to akce nad souborem, bližší informace v části [Nastavení souboru](../fbrowser/file-settings/README.md).

## Patička

Při procházení složek vidíte v patičce počet položek a údaj o velikosti otevřené složky. Po označení položek se zobrazí i údaje o výběru. Chcete-li zjistit celkovou velikost složky včetně podsložek, vyberte ji a klikněte na **Získat info**.

## Konfigurace

Pokud administrace běží na více serverech, nastavte směrování požadavků jedné relace na stejný server (`sticky sessions`). Průběh výpočtu velikosti složky můžete sledovat a výpočet zrušit pouze na serveru, který jej spustil. Platí to i pro sdílení relací přes Redis.

- `elfinderMoveConfirm` - ​​standardně se zobrazí potvrzení přesunu souboru nebo složky, při použití funkce "drag & drop" nebo kopírování/vložení přes kontextové menu. Chcete-li potvrzování přesunu souboru nebo složky vypnout, změňte hodnotu konfigurační proměnné `elfinderMoveConfirm` na `false`.

![](move-confirm.png)

### Historie souborů

Historii změn zapnete nastavením `iwfs_useVersioning=true`. V kontextovém menu průzkumníka vyberte **Nastavení souboru**. Uložené verze můžete zobrazit, porovnat a obnovit.

Pokud ponecháte `fileHistoryPath=/WEB-INF/libfilehistory/` a nastavíte `cloudStaticFilesDir`, WebJET CMS ukládá verze souborů do [externího adresáře domény](../../../install/architecture.md#sdílení-statických-souborů-mezi-uzly). Bez nastaveného `cloudStaticFilesDir` zůstává výchozí složka v adresáři webové aplikace. Vlastní cesta v `fileHistoryPath` si zachová dosavadní umístění.

#### Přesun historie při aktualizaci

Pokud se při aktualizaci změní umístění historie, **WebJET CMS starší verze automaticky nepřesune**. Abyste je mohli zobrazit a obnovit, během odstávky postupujte následovně.

1. Zálohujte původní složku `WEB-INF/libfilehistory/` a tabulku `file_history`.
2. Pro každou uloženou verzi určete doménu podle `file_history.domain_id`. U starších záznamů s výchozí hodnotou `1` ověřte, které doméně soubor patří.
3. Zkopírujte soubor do externího adresáře příslušné domény. Zachovejte cestu z `history_path` a název souboru z `file_history_id`. Pokud již používáte dělení údajů podle domén, záznamy v databázi ponechte beze změny. Pokud současně zapínáte `enableStaticFilesExternalDir=true`, ověřte také správnost hodnoty `domain_id` v tabulce `file_history`.
4. Po nasazení ověřte v průzkumníku, že na každé doméně otevřete starší verzi a při změně souboru přibude nová verze.

Například u `cloudStaticFilesDir=/mnt/cluster/static-files/` přesuňte verzi `123` s cestou `/WEB-INF/libfilehistory/images/` pro doménu `www.example.sk` do příslušné složky podle typu instalace.

| Nastavení | Cílový soubor |
| --- | --- |
| `multiDomainEnabled=true` | `/mnt/cluster/static-files/example.sk/WEB-INF/libfilehistory/images/123` |
| `multiDomainEnabled=true`, instalace `cloud` | `/mnt/cluster/static-files/e/x/a/example.sk/WEB-INF/libfilehistory/images/123` |
| `multiDomainEnabled=false` | `/mnt/cluster/static-files/defaulthost/WEB-INF/libfilehistory/images/123` |
