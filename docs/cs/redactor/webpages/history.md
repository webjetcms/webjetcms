# Historie

V kartě Historie se zobrazují publikované historické verze web stránky a **aktuálně rozpracované (ještě nepublikované) verze**. Při publikování rozpracované verze se z historie smažou dočasné/pracovní verze stránky a v historii se ponechá publikovaná verze.

Plánované verze mají ve sloupci **Bude publikováno** zobrazené datum, kdy daná verze bude/byla publikována. Pokud máte naplánovanou stránku pro publikování a chcete ji zrušit stačí ji smazat. Bez oprávnění k čištění databáze můžete smazat pouze verze plánované pro publikování v budoucnosti. Pokud uložíte novou verzi stránky se stejným datem publikování jako již existující naplánovaná verze, původně naplánované verze se publikování zruší. Takové verze mají datum ve sloupci **Bude publikováno** zobrazeno přeškrtnutým písmem.

S oprávněním **Čištění databáze** můžete přímo v Historii smazat i starší publikované, pracovní nebo zrušené plánované verze. Musíte mít také právo upravovat danou stránku. **Aktuálně publikovanou verzi a verze čekající na schválení nelze smazat.**

Starší verze můžete vyhledat filtrem ve sloupci **Datum** a označit je jednotlivě nebo hromadně. Tlačítko **Smazat** se aktivuje, jen pokud lze odstranit všechny označené řádky. Po potvrzení se verze trvale odstraní a nebude je možné obnovit ani porovnat. Smazání se zaznamená do auditu; obsah aktuální stránky se nemění.

Stránky, které mají nastavenou možnost **Odveřejnit stránku po tomto datu** zobrazují datum ve sloupci **Bude vypnuto**. V daném čase se vypne veřejné zobrazování web stránky (stránka nebude pro veřejnost dostupná). Pokud potřebujete vypnutí stránky zrušit, je třeba upravit danou verzi a plánované vypnutí zrušit jejím znovu uložením.

Tučným písmem je zvýrazněna aktuálně zveřejněná verze stránky.

Sloupce datum začátku a datum konce zobrazují nastavená data v kartě Perex v editoru stránek.

V případě schvalování/zamítnutí stránky se zobrazuje i jméno uživatele, který danou verzi schválil, nebo zamítl.

![](history.png)

Zvolením řádku a kliknutím na ikonu lze provést akce:

- <button type="button" class="editor-button editor-button--action editor-button--edit" disabled aria-label="Editovat stránku"><i class="ti ti-pencil" aria-hidden="true"></i></button> - Editovat stránku - zvolená verze se načte z historie do editoru. Umožňuje vám nově publikovat starší verzi stránky.
- <button type="button" class="editor-button editor-button--action editor-button--delete" disabled aria-label="Smazat"><i class="ti ti-trash" aria-hidden="true"></i></button> - Smazat - odstraní označené verze z historie podle výše uvedených oprávnění. Smazáním budoucí naplánované verze zrušíte její publikování.
- <button type="button" class="editor-button editor-button--action" disabled aria-label="Zobrazit stránku"><i class="ti ti-eye" aria-hidden="true"></i></button> - Zobrazit stránku - zobrazí zvolenou web stránku z historie. Upozorňujeme, že v historii se ukládá text stránky, pokud dojde ke změně šablony (např. v patičce stránky) toto nebude reflektováno při zobrazení.
- <button type="button" class="editor-button editor-button--action" disabled aria-label="Porovnat stránku"><i class="ti ti-git-compare" aria-hidden="true"></i></button> - Porovnat stránku - zobrazí se vám nové okno, které je rozděleno na dvě části s obsahem aktuální a nové verze stránky. Obě části jsou vzájemně synchronizovány, takže se vám při prohlížení obsahu pohybují současně. V okně srovnání máte také možnost zvýraznit změny uložené verze z historie vůči aktuální publikované verzi web stránky. Tato operace se provede po kliknutí na odkaz "Zvýraznit rozdíly" v horní části okna.
