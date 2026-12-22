# Web stránky

## Základní práce

### Výběr domény

V levém menu se pro více doménová web sídla zobrazuje výběr domény. Ve stromové struktuře stránek se zobrazují pouze složky se zvolené domény a složky, které nemají doménu nastavenou.

![](domain-select.png)

### Karty web stránek

V pravé sekci lze zobrazit následující karty:

- **Aktivní** - zobrazuje standardní seznam web stránek ve vybrané složce ve stromové struktuře.
- **Naposledy upraveno** - zobrazuje seznam vašich posledně upravených stránek.
- **Neschváleno** - pokud schvalujete změny ve web stránkách zobrazí se v této kartě stránky, které čekají na vaše schválení.
- **Systémové** - zobrazuje systémové stránky šablony jako jsou hlavičky, patičky a podobně.
- **Smazané** - zobrazuje seznam smazaných složek a web stránek.
- **Složky** - přepne zobrazení ze seznamu webových stránek na seznam složek. Klepnutím na složku ve stromové struktuře se zobrazí zvolená složka a její pod složky. Pokud označíte ve stromové struktuře více složek (např. pomocí stisknutí klávesy `CTRL`) zobrazí se označené složky. Tabulkové zobrazení složek umožňuje např. provádět hromadné operace se složkami (např. změna šablony), použít funkci Upravit v zobrazení mřížky nebo funkci Duplikovat.

!>**Upozornění**: zobrazení složek musíte nejprve zapnout v [nastavení zobrazení stromové struktury](#nastavení-zobrazení-stromové-struktury).

![](../../_media/changelog/2021q1/2021-13-awaiting-approve.png)

Zobrazení v kartě Systémové je závislé na konfiguraci WebJETu:

- standardně zobrazí obsah složky `/System` (globální složku pro všechny domény)
- je-li zapnut režim **lokální Systémové složky** (nastavená konfigurační proměnná `templatesUseDomainLocalSystemFolder` na `true`) a pro aktuálně zvolenou doménu existuje lokální `System` složka zobrazí její obsah
- je-li zapnut režim hledání `System` složky **rekurzivně ve stromové struktuře** (nastavená konfigurační proměnná `templatesUseRecursiveSystemFolder` na `true`) zobrazí složkovou strukturu obsahující složku `System`

Kromě `System` složky se v této kartě zobrazuje i složka `/files` s plně textovým indexem pro vyhledávání v souborech (je-li plně textové vyhledávání aktivní). V této složce se nacházejí texty získané ze souborů, přičemž text se používá při vyhledávání v souborech.

V kartě Smazané se zobrazuje obsah složky `/System/Kôš`.

Tyto složky se nezobrazují v kartě Aktivní (jsou filtrovány), pokud ale z nějakého důvodu potřebujete vidět přesnou stromovou strukturu bez filtrování, klikněte na kartu Aktivní se stisknutou klávesou `shift`. V takovém případě se vypne filtrování a zobrazí se všechny složky v aktuálně zvolené doméně a složky, které doménu nemají nastavenou.

![](system-folder.png)

### Zapamatování naposledy otevřené složky

Seznam web stránek si v rámci jednoho přihlášení pamatuje naposledy otevřenou složku, při návratu na seznam web stránek se složka znovu otevře. Zapamatování složky se smaže při přepnutí domény, nebo při zadání adresy `/admin/v9/webpages/web-pages-list/?groupid=0`, tedy adresa stránky s parametrem `groupid=0`.

Zároveň při procházení stromové struktury se v adresním řádku prohlížeče zobrazuje adresa stránky s parametrem `groupid`, který reprezentuje ID složky. Při obnově stránky, nebo zaslání odkazu, se otevře složková struktura podle ID v adresním řádku. Na úvodní stránce si můžete do bloku Záložky [přidat adresu stránky is ID složky](https://youtu.be/G5Ts04jSMX8) a vytvořit tak na úvodní stránce odkaz do vnořené složkové struktury.

### Přechod mezi zrcadlenými složkami

Po zapnutí volby **Zobrazit zrcadlení** v nastavení stromové struktury

![](jstree-settings.png)

se u složek propojených [zrcadlením struktury](../apps/docmirroring/README.md) na pravém okraji řádku zobrazí zkratky jazyků ostatních propojených složek, například **DE** a **EN**.

![](mirroring/tree-navigation.png)

Propojené složky aktuálního výběru jsou v načtené části stromu zvýrazněny. Pokud je aktivní vyhledávání ve stromu, při přechodu přes jazykový odkaz se zruší, aby se mohla zobrazit cílová složka.

Odkazy jsou dostupné uživatelům s právem na **Zrcadlení struktury** a zobrazují pouze složky a stránky, ke kterým mají přístup v rámci zvolené domény. V kartách **Systémové**, **Smazané** ani ve výběrových polích složek se jazykové odkazy nezobrazují.

### Zobrazit stránky iz podadresářů

V případě potřeby můžete zobrazit web stránky iz podadresářů přepnutím přepínače **Zobrazit stránky iz podadresářů** v hlavičce datatabulky. Po přepnutí do režimu zobrazení stránek z podadresářů se zobrazí stránky z aktuálně zvoleného adresáře ve stromové struktuře včetně jeho podadresářů. Ve stromové struktuře můžete kliknout na jiný adresář, což znovu způsobí zobrazení stránek z vybraného adresáře a jeho podadresářů.

V nastavení tabulky si můžete zapnout zobrazení sloupce **Nadřazená složka**, ve které budete vidět adresář, ve kterém se stránka nachází.

![](recursive-list.png)

### Smazání zrcadlených stránek a složek

Při smazání stránky nebo složky s aktivním [zrcadlením struktury](../apps/docmirroring/README.md) se v potvrzovacím okně zobrazí také seznam zrcadlených položek, které se smažou spolu s výběrem. U každé položky vidíte její úplnou cestu a doménu.

![Potvrzení smazání stránky se seznamem jejích zrcadlených verzí](mirroring/delete-pages.png)

Stejné upozornění se zobrazuje při mazání složek ze stromu iz karty **Složky**. Při hromadném mazání se každá zrcadlená položka zobrazí pouze jednou a položky, které jste již sami označili ke smazání, se v doplňkovém seznamu neopakují.

Pokud označíte najednou více navzájem zrcadlených stránek nebo složek, každá položka se smaže pouze jednou. Položka, která se již v rámci této operace přesunula do koše, se při zpracování dalšího vybraného řádku znovu nemaže.

![Potvrzení smazání složky se seznamem zrcadlených složek](mirroring/delete-groups.png)

Seznam obsahuje přímo propojené stránky nebo složky bez podsložek. Volba smazání souborů platí jen pro stránky, které jste sami označili. Pokud chcete smazat i soubory zrcadlené stránky, označte ji také.

### Smazání souborů stránky

Při přesunu stránky nebo složky do Koše zůstanou soubory na původním místě. Budou tak dostupné i po [obnovení z Koše](./recover.md).

!> Soubory smazané spolu se stránkou nebo složkou nelze obnovit.

1. Na kartě **Smazané** označte jednu nebo více stránek a klikněte na **Smazat**.
2. Zkontrolujte seznam pod volbou **Smazat také nepoužívané soubory stránky**. Při výběru více stránek uvidíte soubory seskupené podle původní cesty každé stránky.
3. Ve výchozím nastavení je volba zaškrtnutá. Pokud chcete všechny soubory ponechat, zrušte zaškrtnutí. Potvrďte smazání tlačítkem **Smazat**.

![Potvrzení smazání dvou stránek se seznamem souborů podle původní cesty stránky](delete-page-files.png)

Volba se zobrazí pouze tehdy, pokud můžete alespoň jednu z označených stránek trvale smazat bez schválení jiným uživatelem a máte přístup ke správě souborů. Pokud musí smazání stránky schválit jiný uživatel, její soubory zůstanou zachované. Smazat můžete pouze soubory ve složkách, do kterých máte právo zapisovat.

Pokud se seznam souborů nepodaří načíst nebo je prázdný, WebJET zruší zaškrtnutí a volbu vypne. Stránky můžete smazat bez jejich souborů.

Pokud je volba zaškrtnutá, WebJET znovu prověří použití souborů. Smaže pouze ty soubory ze seznamu, které se už nikde jinde nepoužívají. Soubory, které do složky mezitím přibyly, ponechá.

Po dokončení uvidíte počet smazaných a ponechaných souborů i případných chyb. Oznámení o úspěšném dokončení po 15 sekundách zmizí. Pokud se hromadné mazání přeruší, WebJET dokončí kontrolu u již smazaných stránek a zobrazí jejich ID.

Pokud z ukázky výše smažete jen první stránku, WebJET smaže `program.txt`. Na soubor `kontakt.txt` stále odkazuje druhá stránka, proto ho WebJET vynechá už v náhledu. Nezapočítá ho ani mezi ponechané soubory.

![Jeden soubor smazaný bez chyb. Sdílený soubor se do výsledku nezapočítal.](delete-page-files-result.png)

**Které soubory WebJET kontroluje**

- V části **Média této stránky** prověří soubory přímo ve složkách **Obrázky**, **Soubory** a **Fotogalerie**. Podsložky a média plánovaného publikování ponechá.
- Pokud složku může používat více stránek, prověří pouze soubory, na které mazaná stránka odkazuje. Pokud nedokáže určit původní složku nebo k ní vede více cest, soubory ponechá.
- Soubory v [Manažeru dokumentů](../files/file-archive/README.md) a ve složkách `protected` WebJET ponechá.
- Soubory používané jinde ponechá. [Kontrola použití](../files/fbrowser/folder-settings/README.md#co-se-kontroluje) zahrnuje i ostatní stránky v Koši, koncepty a verze čekající na schválení nebo publikování. Odkazy z externích systémů a cesty vytvořené vlastním kódem nemusí WebJET rozpoznat.

**Trvalé smazání složky**

Pokud je historie vypnutá (`editorDisableHistory=true`) nebo Koš chybí, už první smazání složky je trvalé.

Při trvalém smazání celé složky se volba ani seznam souborů nezobrazí. Správce nastaví výchozí chování pomocí proměnné `editorDeleteUnusedPageFilesDefault`.

| Hodnota | Při smazání stránky z Koše | Při trvalém smazání složky |
| --- | --- | --- |
| `true` (výchozí) | Volba je zaškrtnutá. | WebJET automaticky smaže nepoužívané soubory stránek ve složce i v jejích podsložkách, pokud k tomu máte oprávnění. |
| `false` | Volba je nezaškrtnutá. Můžete ji zapnout. | WebJET ponechá všechny soubory. |

### Obnovení web stránek a adresářů z koše

Seznam web stránek nabízí také speciální ikonu ![](recover-button.png ":no-zoom") pro obnovení web stránky nebo celé složky z koše. Tyto ikony se zobrazují pouze za specifických okolností. Blíže objasněná logika se nachází v sekci [Obnovení web stránek a složek z koše](./recover.md)

### Speciální ikony

Data tabulka v seznamu stránek obsahuje následující speciální ikony:

-<i class="ti ti-eye fa-btn" role="presentation"></i> - Zobraz stránku - po označení jednoho nebo více řádků a kliknutí na ikonu se otevře v novém okně/kartě zvolená web stránka.
- ![](icon-recursive.png ":no-zoom") - Zobrazit stránky iz podadresářů - přepnutím přepínače do zapnuté polohy zobrazíte v tabulce i web stránky z podadresářů

### Další akce a hromadná změna skupin

Tlačítko<i class="ti ti-dots" role="presentation"></i> **Další akce** naleznete v pravé části nástrojové lišty při obnovení dat a nastaveních tabulky.

![Nabídka Další akce v seznamu webových stránek](more-actions.png)

Na kartě **Aktivní** obsahuje:

- **Přidat značku** – přidá zvolenou značku k označeným stránkám. Zachová je ostatní značky; již přiřazenou značku nepřidá podruhé.
- **Odebrat značku** – odstraní zvolenou značku z označených stránek. Zachová ostatní značky a stránky bez zvolené značky nezmění.
- **Přidat skupinu uživatelů** – přidá zvolenou skupinu k označeným stránkám beze změny ostatních přiřazených skupin uživatelů.
- **Odebrat skupinu uživatelů** – odstraní zvolenou skupinu z označených stránek. Stránky bez této skupiny nezmění.
- **Uložit jako AB test** – vytvoří B verzi označené stránky pro [AB testování](../apps/abtesting/README.md).
- **Statistika stránky** – zobrazí [návštěvnost](../apps/stat/README.md) označených stránek. Je dostupná iv přehledech historie a plánovaného publikování.
- **Kontrola odkazů a prázdných stránek** – zkontroluje [platnost odkazů](linkcheck.md) v aktuální složce a podsložkách a vyhledá prázdné stránky. Nevyžaduje označení stránek.
- **Import/Export** – otevře [import a export webových stránek](import-export.md) pro vybranou složku. Nevyžaduje označení stránek.

Chcete-li hromadně změnit značku, označte stránky v prvním sloupci tabulky, otevřete **Další akce** a vyberte přidání nebo odebrání. V dialogu zvolte jednu značku a klikněte na **Potvrdit**. Při přidávání se nabízejí značky dostupné pro všechny označené stránky. Při odebírání se nabízejí značky přiřazené alespoň jedné z nich.

Stejným postupem přidáte nebo odeberete skupinu uživatelů. Výběr obsahuje společně skupiny práv i e-mailové skupiny spravované v části **Uživatelé → Skupiny uživatelů**. Při odebírání se zobrazují pouze skupiny přiřazené alespoň jedné označené stránce. Změna se projeví na kartě **Přístup** v editoru stránky.

U stránek propojených přes **Kopie web stránky v** se dostupné i přiřazené skupiny vyhodnocují podle hlavní stránky, stejně jako při její editaci.

Změna vyžaduje právo na editaci stránek a používá běžné ukládání včetně historie a případného schvalování. Po uložení se seznam obnoví.

### Ikony a barvy ve stromové struktuře a seznamu stránek

Ve stromové struktuře složek a stránek se mohou zobrazit následující typy ikon a barev:

-<i class="ti ti-folder-filled" role="presentation"></i> plná ikonka složky = složka je zobrazena v menu
-<i class="ti ti-folder" role="presentation"></i> prázdná ikonka složky = není nezobrazen v menu
-<i class="ti ti-map-pin" role="presentation"></i> stránka je zobrazena v menu
-<i class="ti ti-map-pin-off" role="presentation"></i> stránka není zobrazena v menu
-<i class="ti ti-folder-x" role="presentation"></i> složku vidíte ve stromu, ale nemůžete ji upravit ani smazat. Přímo v něm vidíte pouze stránky, které vám správce výslovně přidělil. Po zapnutí možnosti **Zobrazit stránky iz podadresářů** uvidíte i stránky z podsložek, ke kterým máte přístup.
-<i class="ti ti-exclamation-circle" style="color: #E00028;" role="presentation"></i> více zrcadlených složek ve stejném jazyce. Zobrazí se při zapnuté volbě **Zobrazit zrcadlení**.
-<i class="ti ti-alert-triangle" style="color: #fabd00;" role="presentation"></i> zrcadlené složky mají rozdílnou hloubku vnoření. Zobrazí se při zapnuté volbě **Zobrazit zrcadlení**.
-<i class="ti ti-lock" role="presentation"></i> zámek = dostupné pouze pro přihlášeného návštěvníka
- <span style="color: #E00028">červená barva</span> = nedostupné pro veřejnost (interní adresář) nebo stránka s vypnutým zobrazením
-<i class="ti ti-star"></i> , **tučné písmo** = hlavní stránka adresáře
-<i class="ti ti-external-link"></i> šipka ven = stránka je přesměrována
-<i class="ti ti-eye-off"></i> přeškrtnuté oko = stránku nelze vyhledat
-<i class="ti ti-a-b"></i> B varianta stránky pro aplikaci [AB testování](../apps/abtesting/README.md)

## Nastavení zobrazení stromové struktury

V případě potřeby můžete ve stromové struktuře klepnutím na ikonu<i class="ti ti-adjustments-horizontal"></i> Nastavení zobrazit dialogové okno nastavení:

- **ID** - Před názvem zobrazí i ID adresáře ve formě #ID. Zobrazení je vhodné, pokud potřebujete ručně do některé aplikace zadat ID složky, nebo migrujete stránky mezi prostředími a potřebujete rychle zkontrolovat nastavení vložených aplikací.
- **Pořadí uspořádání** - Za názvem zobrazí pořadí uspořádání ve formě (pořadí).
- **Web Stránky** - Zobrazí ve stromové struktuře i web stránky. **Upozornění:** snižuje výkon a rychlost načítání údajů. Možnost doporučujeme zapnout jen pokud potřebujete přesouvat web stránky pomocí funkce `Drag&Drop`.
- **Složky stromové struktury jako tabulku** - Zobrazí kartu Složky v datatabulce. Umožňuje používat funkce datatabulky jako hromadné operace, duplikovat, upravit v zobrazení mřížky atp. se složkami stromové struktury.
- **Zobrazit zrcadlení** - Na pravém okraji zobrazí odkazy na jazykové verze a upozornění na [špatné mapování nebo nerovnoměrné vnoření](mirroring/groups.md#stav-provázání). Červená ikona označuje vícenásobné mapování stejného jazyka, žlutá rozdílnou hloubku vnoření. Při souběhu obou problémů má červená ikona přednost. Volba je dostupná uživatelům s právem na **Zrcadlení struktury** a zapamatuje se pro přihlášeného uživatele. Ve výchozím nastavení je vypnuta.
- **Šířka stromu** - Vyberte poměr šířky stromu a tabulky (standardně 4:8) nebo pevnou šířku stromu 120px, 150px, 200px, 250px, 300px, 400px nebo 500px. Při pevné šířce se strom při zvětšení okna nerozšiřuje a tabulka využije zbývající prostor. Upozornění: u některých šířek a nevhodné velikosti monitoru může dojít k nesprávnému zobrazení nástrojové lišty/tlačítek.
- **Seřadit strom podle** - Výběr parametru adresáře, podle kterého se má strom složek uspořádat. Výběrové pole podporuje následující parametry
  - **Priorita**
  - **Název**
  - **Datum vytvoření**
- **Seřadit strom směrem** - Přepínání mezi směrem uspořádání stromu složek. Výběrem možnosti se použije směr **Vzestupně** a nezvolením možnosti se použije směr **Sestupně**.

![](jstree-settings.png)

### Výchozí nastavení pro uživatele

Pokud uživatel ještě neuložil vlastní nastavení zobrazení, strom se seřadí podle **Pořadí uspořádání vzestupně**, tedy od nejnižší hodnoty. ID a pořadí se u názvů nezobrazují.

Správce může výchozí zobrazení upravit v sekci **Nastavení → Konfigurace** proměnnou `webpagesTreeDefaultSettings`. Její výchozí hodnota je:

```json
{
  "showId": false,
  "showPriority": false,
  "showPages": false,
  "showFoldersDt": false,
  "treeWidth": 4,
  "treeSortType": "priority",
  "treeSortOrderAsc": true,
  "showRealName": false
}
```

Pro výchozí zobrazení ID a pořadí nastavte `showId` a `showPriority` na `true`. Hodnota `treeSortType` může být `priority` (pořadí uspořádání), `title` (název) nebo `createDate` (datum vytvoření). Hodnota `treeSortOrderAsc: true` znamená vzestupné pořadí, `false` sestupné. `treeWidth` určuje počet sloupců z dvanácti nebo pevnou šířku v pixelech podle možností v dialogovém okně.

## Vyhledávání ve stromové struktuře

Filtr nad stromovou strukturou vám umožní rychlé vyhledávání složek podle jejich názvu. Vyhledávání funguje v **celé stromové struktuře**, tedy není třeba otevírat složky pro jejich prohledání. Vyhledávání mezi jednotlivými kartami **Aktivní** / **Systémové** / **Smazané** je odděleno, čili v kartě **Systémové** vyhledáváním nenajdete složky patřící do karty **Smazané** atp.

![](jstree-search-form.png)

Po zadání hodnoty do pole se filtrování spustí stisknutím klávesy `Enter` nebo ikony ![](jstree-search-button.png ":no-zoom"). Pro lepší přehled kde se nalezená složka nachází, zobrazujeme celou cestu až ke kořenové složce. Každá složka vyhovující hledanému výrazu je zvýrazněna.

![](jstree-search-result.png)

Vyhledávání se zruší stisknutím tlačítka ![](jstree-search-cancel-button.png ":no-zoom") nebo pokud zkusíte vyhledat prázdný řetězec.

!>**Upozornění:** Pokud máte aktivní vyhledávání (právě jste vyhledávali nějaký řetězec) v jedné kartě, tak při přepnutí do druhé karty se vyhledávání zruší. Čili vyhledávaný řetězec "blog" se při přepnutí do jiné karty odstraní z pole.
