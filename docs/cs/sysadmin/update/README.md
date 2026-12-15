# Aktualizace WebJETu

Sekce Aktualizace WebJETu slouží k aktualizaci verzí WebJETu. Levá část obrazovky zobrazuje seznam dostupných verzí WebJETu na které lze Váš WebJET aktualizovat. Právě aktuální verze Vašeho WebJETu je v seznamu označena ikonou ![](badge.png ":no-zoom").

Při kliknutí na jednotlivé verze se v pravé části obrazovky zobrazí seznam všech změn, které vybraná verze přináší.

Velikost každého seznamu z aktualizačního serveru omezuje konfigurační proměnná `xmlImportMaxSizeMB` (výchozí 64 MiB). Pokud limit překročí seznam verzí, seznam v administraci zůstane prázdný. Pokud jej překročí seznam modulů, WebJET při přípravě aktualizace použije lokální seznam modulů.

![](main-page.png)

!>**Upozornění:** aktualizaci WebJETu provádějte pouze v případě pokud víte co děláte. Před aktualizací kontaktujte vašeho poskytovatele hostingu pro případnou podporu. Může se stát, že po aktualizaci WebJET nenastartuje správně a bude nutný restart serveru.

Pokud váš projekt obsahuje doplňkové JAR knihovny je třeba je umístit i do složky `/WEB-INF/lib-custom/`. Během aktualizace je plně nahrazena složka `/WEB-INF/lib/` a tedy vaše knihovny by byly smazány. To může mít za následek neschopnost spuštění po restartu. Pokud taková situace nastane zkopírujte chybějící knihovny do `/WEB-INF/lib/` ze zálohy.

## Aktualizace na konkrétní verzi

Pro aktualizování WebJETu na konkrétní verzi je třeba zvolit požadovanou verzi a následně použít tlačítko pro spuštění aktualizace ![](submit-button.png ":no-zoom")

## Aktualizování ze souboru

Podporována je také možnost využít aktualizování ze souboru. Tuto možnost lze vybrat také v levém menu jako ![](upload-selector.png ":no-zoom").

Následně budete vyzváni k výběru a následnému nahrání souboru pomocí tlačítka ![](file-submit-button.png ":no-zoom"). Pokud bude soubor úspěšně nahrán, budete vyzváni ke spuštění samotné aktualizace pomocí tlačítka ![](submit-button.png ":no-zoom").

![](upload-page.png)

## Optimalizace identifikátorů prohlížečů :id=stat-browser-migration

Pokud historické statistiky rozlišují jednotlivé verze téhož prohlížeče, můžete je sloučit. V administraci otevřete `/admin/v9/settings/stat-browser-migration/`.

1. Klepněte na **Analyzovat** a zkontrolujte navrhovaná fúze.
2. Klepněte na **Spustit/pokračovat**. Migrace upraví historické záznamy na pozadí. Tlačítkem **Pozastavit** ji můžete přerušit a později pokračovat.
3. Po dokončení klikněte na **Finalizovat**, pokud je tlačítko aktivní. Po potvrzení WebJET CMS odstraní nepoužívané identifikátory a ponechá ty, na které se údaje stále odkazují.

## Postupná aktualizace uzlů v clusteru

Při postupné aktualizaci (*rolling update*) může web zůstat dostupný, pokud jej obsluhují alespoň dva uzly se stejným úkolem a zbývající uzly zvládnou provoz během restartu jednoho z nich. Nasazení řídí provozovatel nebo jeho nasazovací nástroj. Load balancer směřuje požadavky a WebJET CMS poskytuje stav každého uzlu. Pokud má administrace jediný uzel, jeho restart dočasně přeruší práci redaktorů i tehdy, když veřejný web zůstane dostupný.

**Před nasazením ověřte společnou databázi.** WebJET CMS při startu zpracovává databázové změny nové verze. Při vývoji upřednostňujeme zpětně kompatibilní změny, například přidání nepovinného sloupce nebo sloupce s výchozí hodnotou. Na testovací kopii databáze ověřte, že původní verze funguje i během migrace. Po migraci vyzkoušejte čtení i zápis z obou verzí včetně zákaznických rozšíření. Pokud migrace například přejmenuje tabulku, kterou původní verze ještě používá, nebo na delší dobu zablokuje zápis, naplánujte pro dotyčnou službu servisní okno.

1. Vyberte uzel, který chcete aktualizovat. Pokud vydání mění databázi, začněte uzlem s oprávněními k provedení migrací (typicky administračním uzlem).
2. Vyřaďte vybraný uzel z přijímání nových požadavků.


   - Pokud load balancer sleduje `/components/server_monitoring/monitor.jsp` bez parametrů, přihlaste se přímo do administrace vybraného uzlu. V **Nastavení → Konfigurace** vyberte pohled **Všechny**, nastavte `monitorMaintenanceMode=true`, zaškrtněte **Nastavit dočasně** a změnu uložte. Hodnota platí pouze v paměti tohoto uzlu. Pokud ostatní kontroly projdou, kontrolní bod vrátí HTTP `500` s textem `UNAVAILABLE`. Load balancer podle výsledku vyřadí uzel ze směrování. [Dočasné nastavení hodnoty](../../admin/setup/configuration/README.md#dočasné-nastavení-hodnoty)
   - Pokud uzel nemá administraci nebo load balancer tuto kontrolu nepoužívá, vyřaďte uzel přímo na load balanceru.

3. Na load balanceru ověřte, že nové požadavky směřují na ostatní uzly. Počkejte na dokončení rozpracovaných požadavků, poté na vyřazený uzel nasaďte novou verzi a spusťte jej. Ve startovacím logu ověřte výsledek databázových migrací.
4. Po restartu dočasné nastavení zanikne a uzel použije nakonfigurovanou hodnotu `monitorMaintenanceMode` (výchozí `false`). Přímo na uzlu zkontrolujte `/components/server_monitoring/monitor.jsp` bez parametrů. Pokud jste přes `monitoringPreheatTime` vyhradili čas na načtení cache, odpověď `TOO SHORT AFTER START` znamená, že tento čas ještě neuplynul. Počkejte na HTTP `200` s textem `OK` a ověřte také typickou operaci pro daný uzel, například zobrazení stránky. [Kontrola připravenosti uzlu](../monitoring/README.md#vzdálené-monitorování-běhu-serveru)
5. Při automatickém směrování load balancer uzel po úspěšných kontrolách opět zařadí. Pokud jste jej vyřadili ručně, opět jej povolte. Ověřte, že obsluhuje požadavky přes load balancer, a teprve potom pokračujte dalším uzlem. Pokud některá kontrola selže, směřujte požadavky pouze na funkční uzly a aktualizaci pozastavte. Návrat k původní verzi aplikace je možný, pokud dokáže pracovat s již provedenými změnami schématu a dat.

Při údržbě nebo restartu uzlu použijte stejný postup i beze změny verze. Pokud Tomcat uchovává relace pouze místně, po přesměrování na jiný uzel se uživatel může muset znovu přihlásit. U sdílených relací ověřte, že je obě verze umí načíst. [Sdílení uživatelských relací mezi uzly](../../install/architecture.md#sdílení-uživatelských-relací-mezi-uzly)
