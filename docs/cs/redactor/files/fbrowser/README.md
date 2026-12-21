# Průzkumník

V části **Soubory** → **Průzkumník** můžete nahrávat, vyhledávat a spravovat soubory a složky. Vlevo je strom složek, vpravo hlavní plocha s obsahem vybrané složky. V zápatí vidíte cestu k otevřené složce a údaje o položkách.

![Průzkumník s otevřenou složkou Fotogalerie](page.png)

## Vyhledávání složek

Nad stromem složek najdete pole **Název adresáře**. Stejně jako v Galerii vyberte způsob porovnání (**Obsahuje**, **Začíná na**, **Končí na** nebo **Rovná se**), zadejte hledaný text a stiskněte Enter nebo klikněte na lupu. Průzkumník prohledá i sbalené větve, ke kterým máte přístup. Při hledání nerozlišuje velká a malá písmena ani diakritiku.

Během vyhledávání je strom neaktivní. Jakmile se výsledky načtou, Průzkumník rozbalí nadřazené složky a názvy nalezených složek zvýrazní tučně. Pokud se některou větev nepodaří prohledat, zobrazí se upozornění a výsledky z ostatních větví zůstanou dostupné.

Kliknutím na název složku otevřete. Filtr zrušíte kliknutím na křížek nebo stisknutím klávesy Escape ve vyhledávacím poli.

![Nalezené složky a jejich umístění ve stromu](folder_search.png)

## Panel nástrojů

Dostupnost tlačítek závisí na vybraných položkách a vašich oprávněních. Když podržíte ukazatel myši nad tlačítkem, zobrazí se název akce. Bublinovou nápovědu najdete také u souborů, ve stromu složek a v dialogových oknech.

Mezi kartami **Soubor**, **Nástroje** a **Export - Import** přepínáte nad panelem nástrojů.

### Karta Soubor

- <button class="btn btn-sm btn-success"><span><i class="ti ti-upload"></i></span></button> **Nahrát soubor(y)** nahraje soubory do otevřené složky.
- <button class="btn btn-sm btn-success"><span><i class="ti ti-folder-plus"></i></span></button> **Nová složka** vytvoří v otevřené složce podsložku.
- <button class="btn btn-sm btn-danger"><span><i class="ti ti-cut"></i></span></button> **Vyjmout** připraví vybrané položky k přesunu. Z původního umístění se odstraní až po vložení do cílové složky.
- <button class="btn btn-sm btn-outline-secondary"><span><i class="ti ti-copy"></i></span></button> **Kopírovat** zkopíruje vybrané položky do schránky.
- <button class="btn btn-sm btn-outline-secondary"><span><i class="ti ti-clipboard"></i></span></button> **Vložit** vloží zkopírované nebo vyjmuté položky do otevřené složky.
- <button class="btn btn-sm btn-outline-secondary"><span><i class="ti ti-list"></i></span></button> **Seznam** zobrazí soubory a složky v tabulce.
- <button class="btn btn-sm btn-outline-secondary"><span><i class="ti ti-layout-grid"></i></span></button> **Ikony** zobrazí soubory a složky jako ikony.

Seznam                     | Ikony
:-------------------------:|:-------------------------:
![Obsah složky v tabulce](page_sorted_B.png) | ![Obsah složky v zobrazení ikon](page_sorted_A.png)

- <button class="btn btn-sm btn-outline-secondary"><span><i class="ti ti-arrows-up-down"></i></span></button> **Seřadit** umožňuje řadit položky podle názvu, velikosti, typu, data, oprávnění nebo priority. Volbou **Napřed složky** zobrazíte složky před soubory. Pokud chcete stejné řazení použít i ve stromu složek, zaškrtněte **Také stromové zobrazení**.

![Možnosti řazení souborů a složek](sort_menu.png)

### Karta Nástroje

Na kartě **Nástroje** můžete zobrazit náhled a informace o položce, upravovat soubory nebo pracovat s archivy. I na této kartě můžete přepínat zobrazení, řadit položky a vyhledávat soubory.

![Panel na kartě Nástroje](toolbar_tools.png)

- <button class="btn btn-sm btn-outline-secondary"><span><i class="ti ti-eye"></i></span></button> **Náhled** otevře okno, jehož velikost můžete měnit. Šipkami přejdete na další nebo předchozí položku v otevřené složce. Při změně výběru se náhled ve stejném okně aktualizuje.
  - U složky nebo běžného souboru uvidíte název a datum poslední změny.
  - U textového souboru typu `text/plain`, `text/html`, `text/jsp`, `text/javascript`, `text/css`, `text/xml`, `text/x-js` nebo `text/markdown` se zobrazí obsah pouze pro čtení.
  - U obrázku uvidíte jeho náhled.

Složka nebo soubor        | Textový soubor            | Obrázek
:-------------------------:|:-------------------------:|:-------------------------:
![Náhled složky](quicklook_folder.png) | ![Náhled zdrojového kódu HTML](quicklook_file.png) | ![Náhled obrázku](quicklook_image.png)

- <button class="btn btn-sm btn-outline-secondary"><span><i class="ti ti-info-square-rounded"></i></span></button> **Získat info** otevře okno **Informace o výběru** s podrobnostmi o vybrané složce nebo souboru. Můžete otevřít více oken s informacemi. Pokud vyberete několik souborů najednou, uvidíte jejich počet a celkovou velikost. Pokud výběr obsahuje i složky, celková velikost se nezobrazí.

Složka                     | Soubor
:-------------------------:|:-------------------------:
![Informace o složce včetně její velikosti](info_folder.png) | ![Informace o souboru s odkazem a technickými údaji](info_file.png)

Pokud vyberete jednu složku a kliknete na **Získat info**, Průzkumník na pozadí sečte velikosti souborů v této složce a všech přístupných podsložkách. Uvidíte průběžný součet a počet zkontrolovaných složek. Zavřením okna výpočet zastavíte. Pokud se výpočet nezdaří, klikněte na **Zkusit znovu**. Výpočet je dostupný pro složky souborového systému. Průzkumník vynechá symbolické odkazy, virtuální kořenové složky a webové stránky.

Tlačítkem **Kopírovat odkaz** zkopírujete adresu souboru. Pokud jsou k dispozici kontrolní součty souboru, najdete je v rozbalovací části **Technické údaje**.

- <button class="btn btn-sm btn-outline-secondary"><span><i class="ti ti-file-download"></i></span></button> **Stáhnout** stáhne vybraný soubor.
- <button class="btn btn-sm btn-outline-secondary"><span><i class="ti ti-abc"></i></span></button> **Přejmenovat** změní název jednoho vybraného souboru nebo složky.
- <button class="btn btn-sm btn-warning"><span><i class="ti ti-edit"></i></span></button> **Upravit** otevře vybraný soubor v editoru. Podrobnosti najdete v části [Úprava souborů](../fbrowser/file-edit/README.md).
- <button class="btn btn-sm btn-duplicate"><span><i class="ti ti-copy"></i></span></button> **Duplikovat** vytvoří kopie vybraných souborů a složek ve stejném umístění.
- <button class="btn btn-sm btn-outline-secondary"><span><i class="ti ti-archive"></i></span></button> **Vytvořit archív** uloží vybrané soubory a složky do jednoho archivu v otevřené složce. Podporován je pouze formát ZIP.
- <button class="btn btn-sm btn-outline-secondary"><span><i class="ti ti-archive-off"></i></span></button> **Rozbalit archív** rozbalí vybrané archivy ZIP do složky, ve které jsou uložené.
- <button class="btn btn-sm btn-danger"><span><i class="ti ti-trash"></i></span></button> **Smazat** trvale odstraní vybrané soubory a složky.

### Karta Export - Import

Kliknutím na kartu **Export - Import** otevřete okno pro export a import souborů. Můžete zde také vrátit změny provedené importem.

![Možnosti exportu, importu a vrácení změn](import-export.png)

### Vyhledávání

Do pole **Hledat ve složce…** na panelu nástrojů zadejte název souboru, jeho část nebo příponu a stiskněte Enter. Výchozí volba **Tu** omezí hledání na otevřenou složku. Pokud chcete prohledat i všechny její podsložky, vyberte v nabídce pod polem možnost **V podadresářích**.

![Volba rozsahu vyhledávání](search.png)

Pokud Průzkumník v otevřené složce žádný soubor nenajde, můžete na hlavní ploše kliknout na **Zrušit vyhledávání** nebo **Hledat i v podsložkách**. Druhé tlačítko rozšíří hledání stejného výrazu na všechny podsložky. Pokud už podsložky prohledáváte, toto tlačítko se nezobrazí.

Hledání v otevřené složce | Hledání i v podsložkách
:-------------------------:|:-------------------------:
![V otevřené složce se soubor nenašel](search_normal.png) | ![Soubor monitor.jpg nalezený v podsložce](search_recursive.png)

Vyhledávání souborů zrušíte také kliknutím na křížek ve vyhledávacím poli. Filtr názvů složek nad stromem se ovládá samostatně.

## Navigační lišta

Vlevo v zápatí vidíte cestu k otevřené složce. Kliknutím na název nadřazené složky do ní přejdete. Ikona domečku otevře nabídku kořenových složek, ke kterým máte přístup, například **Média všech stránek**, **Všechny soubory** a **Seznam web stránek**.

Tlačítkem **Kopírovat cestu** vedle názvu složky zkopírujete její URL adresu, i když máte označený soubor. Pokud například otevřete **Média všech stránek / Fotogalerie / o-spolocnosti**, do schránky se zkopíruje cesta bez domény `/images/gallery/o-spolocnosti`.

Pokud složka v části **Seznam web stránek** nemá vlastní URL adresu, zkopíruje se cesta z navigační lišty.

Vlevo je strom složek. Šipkou vedle názvu rozbalíte nebo sbalíte podsložky. Kliknutím na název složky zobrazíte její obsah na hlavní ploše. Šířku navigační lišty můžete změnit a složky ve stromu můžete přesouvat přetažením.

- <span><i class="ti ti-home"></i></span> Kořenová složka
- <span><i class="ti ti-lock"></i></span> Složka pouze pro čtení
- <span><i class="ti ti-caret-right-filled"></i></span> Sbalená větev s podsložkami
- <span><i class="ti ti-caret-down-filled"></i></span> Rozbalená větev s podsložkami

![Strom složek s rozbalenou větví Fotogalerie](navbar.png)

## Hlavní plocha

Na hlavní ploše vidíte soubory a složky přímo v otevřené složce. Soubory z podsložek zobrazíte otevřením příslušné podsložky nebo vyhledáváním v podsložkách.

V prázdné složce se zobrazí zpráva **Složka je prázdná**. Pokud máte oprávnění nahrávat soubory, můžete je sem přetáhnout nebo kliknout na **Nahrát soubor(y)**.

Přetažením můžete soubor nebo složku přesunout i z hlavní plochy přímo do složky v navigační liště.

**Kliknutím levým tlačítkem** vyberete soubor nebo složku.

**Dvojklikem** otevřete složku nebo spustíte editor textového souboru typu `text/plain`, `text/html`, `text/jsp`, `text/javascript`, `text/css`, `text/xml`, `text/x-js` nebo `text/markdown`. U nepodporovaných typů souborů, například `.tld`, se editor neotevře.

**Kliknutím pravým tlačítkem** otevřete kontextovou nabídku s často používanými akcemi z [panelu nástrojů](#panel-nástrojů). Dostupné akce závisí na tom, kam kliknete. U souboru nebo složky uvidíte v záhlaví nabídky také název vybrané položky.

Kliknutí na plochu        | Kliknutí na složku        | Kliknutí na soubor
:-------------------------:|:-------------------------:|:-------------------------:
![Akce na volné ploše](rc_workspace.png) | ![Akce pro složku](rc_folder.png) | ![Akce pro soubor](rc_file.png)

Například akce **Stáhnout** je dostupná jen pro soubory. Kliknutím pravým tlačítkem na volné místo na ploše můžete vytvořit soubor nebo znovu načíst obsah složky.

- <span><i class="ti ti-reload"></i></span> **Obnovit** znovu načte obsah otevřené složky.
- <span><i class="ti ti-file-plus"></i></span> **Nový soubor** vytvoří v otevřené složce textový soubor typu `TEXT`, `CSS` nebo `HTML`.
- <span><i class="ti ti-folder-cog"></i></span> [**Nastavení složky**](../fbrowser/folder-settings/README.md) otevře vlastnosti vybrané složky.
- <span><i class="ti ti-maximize"></i></span> **Zobrazit soubor** otevře soubor na nové kartě prohlížeče.
- <span><i class="ti ti-file-upload"></i></span> **Aktualizovat soubor** nahradí vybraný soubor nově nahraným souborem.
- <span><i class="ti ti-file-settings"></i></span> [**Nastavení souboru**](../fbrowser/file-settings/README.md) otevře vlastnosti vybraného souboru.

## Zápatí

Při procházení složek vidíte v zápatí počet položek a údaj o velikosti otevřené složky. Po označení položek se zobrazí i údaje o výběru. Chcete-li zjistit velikost složky včetně jejích podsložek, vyberte složku a klikněte na **Získat info**.

## Konfigurace

Pokud administrace běží na více serverech, nastavte směrování požadavků jedné relace na stejný server (`sticky sessions`). Průběh výpočtu velikosti složky můžete sledovat a výpočet zrušit pouze na serveru, který ho spustil. Platí to i při sdílení relací přes Redis.

- `elfinderMoveConfirm` určuje, zda Průzkumník vyžaduje potvrzení při přesunu souboru nebo složky přetažením nebo pomocí kontextové nabídky. Potvrzování je ve výchozím nastavení zapnuté. Vypnete ho nastavením hodnoty `false`.

![Potvrzení přesunu](move-confirm.png)

- Nastavením proměnné `iwfs_useVersioning` na `true` zapnete historii změn souborů. WebJET archivuje každý soubor po nahrání a před přepsáním. V kontextové nabídce vyberte **Nastavení souboru**, kde můžete verze porovnat, zobrazit starší verzi nebo ji obnovit. Výchozí složku `/WEB-INF/libfilehistory` můžete změnit v proměnné `fileHistoryPath`, například pokud potřebujete soubory ukládat na síťový disk.
