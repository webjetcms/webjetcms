# Import a export web stránek

Export webových stránek exportuje webové stránky včetně jejich textu, stromové struktury a vložených obrázků a souborů. Umožňuje snadno přenášet obsah mezi více instancemi WebJET CMS. mezi produkčním a testovacím prostředím. Při importu je zobrazeno okno, ve kterém jsou porovnány jednotlivé stránky s možností volby stránek, které se skutečně naimportují. Umíte tak zkontrolovat a potvrdit údaje před jejich importem.

Pokud připravujete nové web sídlo, můžete předem připravit stromovou strukturu web sídla a tu naimportovat do WebJET CMS.

![](import-export-window.png)

## Exportování web stránek

Nejprve se ujistěte, zda se nacházíte v adresáři, který chcete exportovat. Otevřete nabídku **Další akce** a vyberte **Import/Export**. Pro standardní export obsahu zvolte v tomto okně možnost **Exportovat web stránky do ZIP archivu (xml)** a spusťte export ve zvolené větvi stromu stránek tlačítko s textem **OK**.

Výstup by měl vypadat podobně jako na následujícím obrázku. Úplně na konci výstupu se zobrazí odkaz na ZIP soubor ke stažení. Nabídnutý soubor si stáhnete na váš počítač. Tento soubor budete moci následně použít k importu na jiném prostředí CMS WebJET.

Archiv obsahuje média přiřazená ke stránkám zvolené složky a jejím podsložkám. Pokud exportujete pouze kopii stránky umístěné ve více složkách, archiv obsahuje také média sdílená s hlavní stránkou. V režimu MultiWeb export zahrne pouze média domény zvolené složky. Při obnově se média uloží do domény cílové složky. Pokud se média nepodaří načíst, WebJET zobrazí chybu a export ukončí bez vytvoření ZIP souboru.

![](exported-window.png)

## Importování web stránek ze ZIP archivu

Nejprve se ujistěte, zda se nacházíte v adresáři, do kterého chcete import aplikovat. Otevřete nabídku **Další akce** a vyberte **Import/Export**. V okně zvolte možnost **Importovat web stránky ze ZIP archivu (xml)** a stiskněte tlačítko s textem **OK**. Budete vyzváni k nahrání ZIP souboru, který by měl být ve stejném stavu jako když byl vyexportován přes možnost **Exportovat web stránky do ZIP archivu (xml)**. Jakékoli experimentování s jeho obsahem může mít za následek nesprávné fungování importu s důsledkem poškození výsledného obsahu web sídla.

Při přenosu mezi doménami určuje cíl importu složku, ve které jste otevřeli **Import/Export**. WebJET v jeho doméně vyhledá nebo vytvoří podsložky av každém z nich porovná stránky z archivu s místními stránkami.

Máte také možnost zvolit hodnotu **Synchronizovat stránky podle**, kterou rozhodnete, podle jakého parametru se bude kontrolovat, zda stránka již existuje nebo ne.
Na výběr máte možnosti:
- **Název stránky nebo URL adresy**, považuje se za existující, pokud se shoduje v názvu nebo URL adrese s jinou existující stránkou
- **URL adresy**, považuje se existující, pokud se shoduje v URL adrese s jinou existující stránkou
- **Žádno**, nezáleží na stránce, ta se bude **vždy považovat za novou**, čili můžete přidat duplikáty stávajících stránek
- **Volitelné pole A** / **Volitelné pole B** / **Volitelné pole C**, máte možnost porovnávat stránky podle vámi zadaných specifických hodnot jako například [speciálně vygenerovaného ID](../../frontend/webpages/customfields/README.md#unikátní-identifikátor) Nastavíte-li na začátku vytváření web stránek možnost Unikátní identifikátor každá stránka získá unikátní srovnávací řetězec.

![](import-zip-window.png)

Po nahrání zip souboru a potvrzení vložení tlačítko s textem **OK** počkejte, ať systém soubor zpracuje, dokud vám nezobrazí **srovnávací tabulku pro import**.

### Srovnávací tabulka pro import

V tabulce se nacházejí pod sebou postupně nejprve Web stránky, poté Soubory, které jsou následovány dalšími daty modulů, pokud byly v exportu nějaké přítomny. Tabulka obsahuje 4 sloupce:
- **Vzdálená adresa** – název stránky/souboru v ZIP souboru
- **Stav** – informace o tom, zda již stejný objekt v cílovém úložišti existuje
- **Synchronizovat** – zaškrtávací políčko, které vymezuje synchronizaci pouze na konkrétní položky ze seznamu
- **Lokální adresa** – název a umístění stránky/souboru na cílovém úložišti (ve WebJETu, do kterého importuji)


Nad tabulkou se nacházejí dvě zaškrtávací pole:
- **Vytvořit chybějící šablony**
- **Vytvořit chybějící skupiny uživatelů**

!> Jejich zaškrtnutí nechávám ke zvážení, doporučeno je však ponechat jejich zaškrtnutí.

**Statistická hlavička**

HLavička stránky obsahuje přehled statistik importování. Zobrazuje přehled, kolik složek / stránek / souborů ... bylo zvoleno k synchronizaci. Tyto statistiky se aktualizují v při každé změně.
Hlavička nabízí také několik užitečných tlačítek jako:
- ![](selectAllBtn.png ":no-zoom"), označí všechny dostupné možnosti v tabulce

- ![](deselectAllBtn.png ":no-zoom"), od-značí všechny dostupné možnosti v tabulce

- ![](closeAllFoldersBtn.png ":no-zoom"), skryje všechny webové stránky patřící složce v tabulce

- ![](openAllFoldersBtn.png ":no-zoom"), odkryje (ukáže) všechny web stránky patřící složce v tabulce


Po přejetí celého seznamu a po zvolení zaškrtávacích políček na položkách, které chcete synchronizovat můžete kliknout tlačítko **Synchronizovat** ve spodní části okna. Tím pádem se provede synchronizace dat, web stránkám se vy-publikuje nový obsah, původní soubory budou přepsány novými.

![](imported-zip-window.png)

Při importu v clusteru dostanou ostatní uzly požadavky na obnovu cache po skončení importu. Pokud import skončí chybou, požadavky se odešlou i pro dosud uložené změny.

K webové stránce se exportují i ​​použité obrázky a soubory. Pokud je ve stránce použita aplikace Bannerový systém, Galerie nebo Anketa, exportují se i základní data těchto aplikací. Můžete zvolit možnosti importu dat pro danou aplikaci.

Pokud v cílové doméně již existuje banner se stejnou skupinou a názvem, jeho označením v dialogu aktualizujete stávající banner. Chybějící banner se po označení vytvoří. Pokud uložení selže, dialog zobrazí skupinu a název banneru a pokračuje dalším vybraným bannerem.

Pokud ve starším archivu chybí seznam médií nebo export do seznamu zapsal výsledek neúspěšného načtení, import zachová existující média přepisovaných stránek.

## Import struktury z Excel souboru

Před importem se ujistěte, zda se nacházíte v adresáři, do kterého chcete import aplikovat. Otevřete nabídku **Další akce** a vyberte **Import/Export**. V okně zvolte možnost **Importovat strukturu z Excel souboru** a stiskněte tlačítko s textem **OK**. Zobrazí se Vám nastavení importu, které Vás vyzve k zadání `XLS` souboru se strukturou. Nezapomeňte, že **souboru musí být typu XLS**. Nemůže být typu `XLSX` ani `XLSM` pouze právě XLS. Můžete si stáhnout [vzorový soubor](import_struct.xls). Dostupné jsou i další možnosti importu:

- ID složky, kde se na-importují soubory, tato možnost bude přednastavena podle dříve zvolené složky, ale stále se dá změnit (změnit cílovou složku)
- Nastavit prioritu podle úrovně - priorita uspořádání se nastaví podle vnoření ve stromové struktuře, čím je stránka hlouběji, tím bude mít větší číslo priority. Význam to má při vyhledávání a uspořádání výsledků podle priority, aby stránky na nižší úrovni byly spíše ve výsledcích vyhledávání – předpokládá se, že stránka sekce je významnější než její pod-stránka.
- Stáhnout stávající stránku ze serveru - pro vytvořené stránky lze stáhnout text ze stávajícího web sídla. Je možné zadat i počáteční a koncový HTML kód oříznutí, podle kterého se ve staženém HTML kódu identifikuje samotný text stránky. Stahuje se jen samotný text bez obrázků a přiložených souborů.

![](import-excel-window.png)

Po nahrání souboru a případně úpravě nastavení importu se proces spustí stisknutím tlačítka s textem **OK**. Podle struktury v Excel souboru se na-importuje adresářová struktura a vytvoří se prázdné stránky v každém adresáře s názvem stejným jako název adresáře. Postupně budou vypsány jednotlivé vytvořené stránky (is celou adresou ve struktuře). Čekejte, dokud celý proces neskončí a nebude vypsáno hlášení o ukončení importu.

![](imported-excel-window.png)

### Úložiště exportů a obnovy

Odkaz na hotový ZIP funguje pro přihlášeného administrátora s právem na synchronizaci (`cmp_sync`) a přístupem k exportované složce v dané doméně.

Pokud se stahování přeruší, můžete jej zopakovat přes tentýž odkaz. Naplánovaná úloha `AiTempFileRemover` (výchozí den ve 04:22) při každém spuštění odstraní hotové exportní ZIP soubory i rozbalené importy starší 24 hodin. Při exportu rozhoduje čas posledního zápisu ZIP souboru, při importu čas dokončení rozbalení. Pokud již čištění odstranilo rozpracovaný import, nahrajte ZIP znovu. Historii pro vrácení synchronizace uchovává WebJET samostatně.

Konfigurační proměnná `syncExportStorageDir` určuje společný fyzický adresář pro všechny domény. WebJET uloží každý export do vlastního adresáře `<UUID>/` a historii obnovy do `rollback/`. Při importu rozbalí ZIP do adresáře `import-d<ID domény>-g<ID cieľového priečinka>-<UUID>/`. Při porovnání a potvrzení importu server najde tento adresář podle parametru `importId` v požadavku.

Stejné úložiště používá i [synchronizace souborů v Průzkumníku](../files/fbrowser/README.md#karta-export---import). Zálohy souborů pro jednotlivé domény jsou ve složkách `rollback/files-d<ID domény>/`. Naplánovaný úkol je nikdy neodstraňuje.

Výchozí hodnota **`syncExportStorageDir=auto`** používá globální nastavení `cloudStaticFilesDir`. Pokud již máte nastaveno externí úložiště, další cestu zadávat nemusíte. WebJET vynechá název domény i její případný alias, aby plánovaná úloha čistila stejný adresář, do kterého zapisuje administrace.

| `syncExportStorageDir` | Globální `cloudStaticFilesDir` | Výsledný adresář |
| --- | --- | --- |
| `auto` | prázdné | `{ROOT_PATH}WEB-INF/tmp/sync-export/` |
| `auto` | `/mnt/cluster/static-files/` | `/mnt/cluster/static-files/WEB-INF/tmp/sync-export/` |
| `auto` | `{FILE_ROOT}static-files/` | `{ROOT_PATH}static-files/WEB-INF/tmp/sync-export/` |
| `/var/lib/webjet/sync-export/` | libovolné | `/var/lib/webjet/sync-export/` |

**Vlastní cesta má přednost.** V `syncExportStorageDir` můžete zadat absolutní cestu nebo použít makro `{ROOT_PATH}` pro kořenový adresář aplikace. Pokud jste původní cestu `{ROOT_PATH}WEB-INF/tmp/sync-export/` uložili do konfigurace a chcete přejít na automatický výběr, změňte ji na `auto`.

Při použití externího úložiště musí základní adresář `cloudStaticFilesDir` existovat. WebJET v něm při prvním zápisu vytvoří podadresáře. Pokud úložiště není dostupné nebo do něj nelze zapisovat, zápis skončí chybou bez přesměrování do webové aplikace. V clusteru použijte stejné úložiště na všech uzlech.

#### Bezpečné nastavení úložiště

Pokud nastavujete vlastní hodnotu `syncExportStorageDir`, zadejte **fyzickou cestu k neveřejnému adresáři**, nikoli URL ani cestu k veřejným souborům CMS. Nejbezpečnější je absolutní cesta mimo webový kořen, například `/var/lib/webjet/sync-export/`. Nepoužívejte veřejně zpřístupněné složky jako `/components/`, `/apps/`, `/files/` nebo `/templates/`: úložiště obsahuje také rozbalené soubory z nahraných archivů včetně souborů JSP. WebJET kontroluje, zda je vlastní cesta absolutní, ale nekontroluje, zda ji webový server nebo proxy zpřístupňuje přes HTTP.

U `auto` musí být výsledný adresář `WEB-INF/tmp/sync-export/` neveřejný iv případě, že je `cloudStaticFilesDir` mapován na statické soubory přes proxy. Při `cloudStaticFilesDir={FILE_ROOT}static-files/` zůstanou soubory v adresáři aplikace; ověřte, že pravidla webového serveru nezpřístupňují jeho `WEB-INF/`. Pokud to neumíte zaručit, nastavte vlastní absolutní cestu mimo webový kořen. Pro [webovou aplikaci pouze pro čtení](../../sysadmin/pentests/README.md#webová-aplikace-pouze-ke-čtení) zvolte cestu mimo ni.

Účet, pod kterým běží WebJET, musí mít v úložišti právo vytvářet, číst a mazat soubory i podadresáře. Omezte přístup na úrovni operačního systému na tento účet a účty potřebné pro správu úložiště. V clusteru připojte stejný sdílený adresář na všechny uzly a ověřte tato práva na každém z nich.

Po nastavení zkontrolujte výslednou fyzickou cestu a pravidla Tomcatu, webového serveru i reverzní proxy. Přímá HTTP požadavek na soubor v úložišti nesmí vrátit jeho obsah; výchozí cesta pod `WEB-INF/` má být při přímém přístupu nedostupná. Následně zkuste import a autorizované stažení exportu v administraci.

#### Přesun při aktualizaci

Pokud se při přechodu na `auto` změní výsledná cesta, dokončete rozpracované importy a exporty. Během odstávky přeneste obsah původního adresáře `sync-export/` včetně **`rollback/`** do nového úložiště. Zachovejte názvy a strukturu podadresářů. WebJET soubory automaticky nepřesouvá. Po nasazení ověřte dostupnost historie obnovy a stažení nového exportu.

Při aktualizaci ze starších verzí přesuňte stávající exporty webových stránek z `/files/protected/backup/` iz adresářů jednotlivých domén. Přesun provádí správce při nasazení. Před přesunem identifikujte doménu a složku, ke kterým export patří.

- ZIP soubory určené k dlouhodobému uchování přesuňte do samostatného neveřejného archivu. Pokud má být starší ZIP dočasně dostupný přes aplikaci, vytvořte pro něj v úložišti adresář s vlastním UUID (malými písmeny). Před původní název ZIP souboru přidejte předponu s ID domény a složky, například `<UUID>/d1-g42-web.zip`. Použijte název ZIP souboru složený z písmen bez diakritiky, číslic, teček, pomlček a podtržítek. Odkaz má tvar `/export.sync?exportId=<UUID>`. Administrátor obdrží soubor pod původním názvem `web.zip`. Čištění zohledňuje čas posledního zápisu i při přesunutých souborech.
- Přesuňte soubory obnovy do `rollback/`. Například snímek `42_01-01-2024_12-00-00.json` pro doménu 1 přejmenujte na `d1-g42_01-01-2024_12-00-00.json`. Použijte ID příslušející doméně složky. Na jednodoménové instalaci bez dělení dat použijte `1`. V dialogu vrácení synchronizace ověřte, že WebJET nabízí původní verze.
- Po ověření přesunu odstraňte z původního webového adresáře kopie těchto ZIP a JSON souborů i pracovní XML soubory starých exportů. Staré přímé odkazy nahraďte odkazy na autorizované stažení.
