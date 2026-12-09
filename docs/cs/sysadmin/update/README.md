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

1. Klikněte na **Analyzovat** a zkontrolujte navrhovaná sloučení.
2. Klikněte na **Spustit / pokračovat**. Migrace upraví historické záznamy na pozadí. Tlačítkem **Pozastavit** ji můžete přerušit a později pokračovat.
3. Po dokončení klikněte na **Finalizovat**, pokud je tlačítko aktivní. Po potvrzení WebJET CMS odstraní nepoužívané identifikátory a ponechá ty, na které se data stále odkazují.
