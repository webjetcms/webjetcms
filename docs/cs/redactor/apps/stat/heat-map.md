# Mapa kliknutí

Mapa kliknutí ukazuje, na které části stránky návštěvníci klikají. Otevřete **Statistika → Mapa kliknutí**, vyberte období a klikněte na název stránky. Seznam obsahuje stránky aktuální domény se zaznamenanými kliknutími, ke kterým máte přístup.

![Seznam stránek s počty kliknutí](heat-map-list.png)

## Zapnutí měření

V šabloně nebo skupině šablon vyberte **Statistika + mapa kliknutí**. Skript se vloží automaticky. **Statistika** měří pouze návštěvnost, **Vypnuto** zastaví měření a **Zdědit nastavení** použije nadřazenou úroveň. Šablona má přednost před skupinou šablon. Zadejte také hodnotu do CSS selektor kontejneru mapy kliknutí, můžete více selektorů oddělit čárkou, například `section div.container,article div.container`.

![Zapnutí mapy kliknutí v šabloně Article_heatmap](heat-map-tracking.png)

Globální nastavení `statMode=none` vypne celé měření; `statEnableClickTracking=false` vypne pouze mapu kliknutí i při jejím zapnutí v šabloně.

Klepnutí se zaznamenávají pouze se souhlasem se statistickými cookies. Ve stávající instalaci doplňte chybějící definici cookie:

- **Název cookie:** `wj_hm_*`
- **Kategorie:** Statistické
- **Typ:** `http`
- **Platnost:** 24 hodin
- **Účel:** Dočasně uchovává kliknutí do jejich odeslání k vytvoření mapy.

Potom na webu povolte statistické cookies. Nové instalace již definici obsahují.

Na kartě **Základní** v šabloně nebo skupině šablon nastavte **CSS selektor kontejneru mapy kliknutí**, například `#article`. Pokud pole v šabloně necháte prázdné, použije se selektor ze skupiny šablon. Pokud selektor není nastaven ani ve skupině, použije se `statHeatMapMainContainerSelector` z **Nastavení → Konfigurace** (výchozí `.container`). Je-li prázdná i tato hodnota, měří se celá stránka.

### Přechod ze starší komponenty

1. Ve stránkách včetně společných hlaviček a patiček vyhledejte výraz `sk.iway.iwcm.components.stat.StatApp` a cestu `/components/stat/heat_map_tracker.jsp`. Zjistěte, který selektor byl uložen v parametru `container`.
2. V příslušných šablonách nastavte selektor podle aktuálního rozložení stránky a zapněte **Statistika + mapa kliknutí** v šabloně nebo skupině šablon. Odstraňte celé původní vložení aplikace a stránky publikujte. WebJET přidá skript automaticky.
3. Na stránce z každé dotčené šablony povolte statistické cookies, klikněte do měřené oblasti a přejděte na další stránku. V administraci otevřete mapu kliknutí a ověřte polohu kliknutí.

## Výběr šířky a náhled

Náhled zobrazuje mapu kliknutí a panel nejklikanějších oblastí.

![Náhled stránky s mapou kliknutí](heat-map-preview.png)

**Šířka mapy** nabízí skupiny s počty kliknutí a ve výchozím nastavení vybere nejpoužívanější. Pevné vycentrované kontejnery seskupuje podle šířky kontejneru, ostatní podle přesné šířky okna. Skupiny zůstávají odděleny i při stejné číselné šířce.

![Mapa pro kontejner o šířce 1760 pixelů](heat-map-width.png)

Při nastaveném selektoru se zaznamenávají pouze kliknutí v odpovídajících kontejnerech. Použijte standardní CSS selektor. Při neplatném selektoru nebo chybějícím kontejneru se kliknutí nezaznamenají.

Pokud nelze spolehlivě určit pevnou šířku kontejneru, použije se šířka okna. Pokud v náhledu chybí odpovídající kontejner, zobrazí se upozornění a mapa se skryje; uložená data zůstávají zachována.

### Velikost zobrazení

**Zobrazení** mění měřítko náhledu, ne šířku stránky.

![Zmenšení náhledu na 50 procent](heat-map-scale.png)

### Posouvání stránky

Náhled posunujte kolečkem myši. Připnutá hlavička zakrývá také značky kliknutí pod ní.

![Mapa kliknutí po posunutí obsahu stránky](heat-map-scroll.png)

### Krytí a skrytí mapy

**Krytí mapy** upravuje intenzitu barevné vrstvy.

![Krytí barevné vrstvy nastaveno na 25 procent](heat-map-opacity.png)

Přepínač **Zobrazit mapu** vrstvu skryje nebo zobrazí.

![Náhled s dočasně skrytou barevnou vrstvou](heat-map-hidden.png)

### Obnovení náhledu

Při chybě načítání použijte **Obnovit náhled**. Tlačítko načte náhled znovu bez vymazání vyrovnávací paměti serveru.

Ve vyrovnávací paměti serveru zůstávají počty kliknutí pro jednotlivé šířky až 30 sekund a obrázky barevné vrstvy mapy ve výchozím nastavení 5 minut (300 sekund). Proto se nové kliknutí může započítat ve vybrané oblasti nebo v panelu nejklikanějších oblastí dříve, než jej uvidíte na mapě. Při ověřování nových kliknutí obnovte náhled po uplynutí platnosti obrázků.

V části **Nastavení → Konfigurace** může správce nastavit dobu platnosti obrázků v sekundách pomocí proměnné `statHeatMapImageTimeout`.

![Tlačítko pro obnovení náhledu](heat-map-reload.png)

### Celá obrazovka

Tlačítkem v pravém horním rohu náhled zvětšíte na celou obrazovku nebo vrátíte zpět.

![Náhled mapy na celé obrazovce](heat-map-fullscreen.png)

### Barvy mapy

Barvy od modré po červenou vyjadřují rostoucí hustotu kliknutí. Škála se přizpůsobuje vybraným údajům a při posouvání se nemění. Barva nevyjadřuje procentuální podíl kliknutí v oblasti.

## Verze stránky

Náhled ve výchozím nastavení zobrazuje publikovaný obsah ke konci období. Pokud není dostupný, upozorní na použití aktuálního obsahu nebo nedostupnost náhledu. V poli **Verze stránky** vyberte konkrétní verzi nebo **Všechny verze**. Seznam obsahuje nejvýše 100 nejnovějších publikovaných verzí za období; starší hledejte v dřívějším období.

![Výběr konkrétní publikované verze stránky](heat-map-version.png)

Výběr verze mění obsah náhledu i mapu kliknutí. Za výběrem verze se zobrazuje **Období** s rozsahem dní použitým pro filtrování kliknutí. Při porovnávání má každá verze vlastní rozsah. Mapa zahrnuje pouze dny, během kterých byla vybraná verze zveřejněna v rámci zvoleného období, a kliknutí pro zvolenou šířku. Pokud kliknutí chybí, hlášení uvede rozsah těchto dnů a šířku mapy. Verzi lze dále prohlížet s nulovým počtem kliknutí.

Klepnutí se přiřazují po celých dnech. Verze publikované ve stejný den proto mohou obsahovat stejná kliknutí; **Všechny verze** započítá každé jednou. Čas plánovaného publikování je přibližný.

Šablona, záhlaví, zápatí, nabídky, aplikace a obrázky používají aktuální zdroje. Například aplikace **Novinky** načte aktuální články podle nastavení uložených ve vybrané verzi stránky. Změny rozložení či výšky obsahu mohou posunout mapu oproti původním klepnutím.

Náhled spouští JavaScript vložený přímo do HTML i lokální soubory JavaScriptu, pokud je povoluje bezpečnostní politika webu. Adresa souboru musí mít stejný protokol, hostitele a port jako adresa náhledu. Náhled blokuje skripty z externích zdrojů včetně CDN. Komponenty, které je potřebují, se proto mohou zobrazit jinak.

## Porovnání dvou verzí

Pokud období obsahuje alespoň dvě publikované verze, klikněte na **Porovnat verze**. V polích **Verze A** a **Verze B** vyberte odlišné verze.

![Porovnání dvou publikovaných verzí stránky](heat-map-comparison.png)

Náhledy sdílejí šířku, měřítko, krytí a viditelnost mapy. Posouvat je můžete samostatně.

![Samostatné posouvání levého náhledu při porovnávání](heat-map-comparison-scroll.png)

Každá verze má vlastní počet kliknutí a barevnou škálu; stejná barva neznamená stejný počet. Počty se neupravují podle návštěvnosti ani délky platnosti verze. Verze bez kliknutí se zobrazí bez barevné vrstvy.

Opětovným kliknutím na **Porovnat verze** obnovíte původní náhled.

![Návrat z porovnání k jedné verzi stránky](heat-map-comparison-closed.png)

## Počet kliknutí v oblasti

Zapněte **Vybrat oblast** a myší označte obdélník. Pod náhledem uvidíte počet a podíl kliknutí pro vybrané období, verzi a šířku. Během výběru můžete stránku posouvat kolečkem. Při porovnávání verzí je výběr nedostupný.

![Označená oblast s počtem a podílem kliknutí](heat-map-area.png)

Výběr zrušíte vypnutím **Vybrat oblast**, tlačítkem **Zrušit oblast**, změnou verze či šířky nebo obnovením náhledu.

![Náhled po zrušení vybrané oblasti](heat-map-area-cleared.png)

## Nejklikanější oblasti

Tlačítkem <button class="btn btn-sm btn-primary" type="button" title="Oblasti" aria-label="Oblasti"><i class="ti ti-list-numbers" aria-hidden="true"></i></button> zobrazíte nebo skryjete nejvýše pět nejklikanějších nepřekrývajících se oblastí s počty a podíly kliknutí pro aktuální výběr. Klepnutím na řádek se přesunete na označenou oblast. Při porovnávání verzí je panel skrytý.

![Vybraná nejklikanější oblast a její podíl kliknutí](heat-map-hotspots.png)

Skrytím panelu získáte více prostoru pro náhled.

![Náhled se skrytým panelem nejklikanějších oblastí](heat-map-hotspots-hidden.png)

## Přenos a omezení

Klepnutí čekají v cookies na další požadavek na server. Poslední kliknutí před odjezdem nebo při obsluze z vyrovnávací paměti se nemusí odeslat. Limit je 16 cookies, celkem 2 KiB, s platností 24 hodin; při překročení se nejstarší neodeslaná kliknutí zahodí. Mapa nezaznamenává pohyb myši ani pořady.

Správce může [sloučit historická kliknutí](../../../admin/settings/cronjob/README.md#slučování-historických-kliknutí) nebo odstranit data nástrojem pro čištění databáze. `statHeatMapCellSize` určuje velikost buňky při vykreslování i slučování (výchozí `5`, tedy 5 × 5 CSS pixelů). Větší buňky snižují přesnost; pozdější zmenšení neobnoví sloučené souřadnice.

## Původní údaje

Staré záznamy zůstávají zachovány. Klepnutí bez šířky okna naleznete pod **1920 px** ; jejich poloha je orientační. Zpětně se nepřepočítávají ani neslučují s kontejnerovými skupinami.

Doména se přiřadí podle aktuální domény zdrojové stránky. Záznamy bez dohledatelné stránky nebo domény zůstanou uloženy, ale nezobrazí se. Historické změny domény se neobnovují.
