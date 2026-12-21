# Nastavení složky

Nastavení složky zobrazíte kliknutím pravým tlačítkem na složku a volbou Nastavení složky. Okno obsahuje následující karty:

- Základní
- Indexování (**Upozornění:** zobrazena pouze za speciálních okolnosti)
- Použití
- Nepoužívané soubory

## Základní

Karta **Základní** poskytuje základní informace o složce i možnost omezit přístupová práva pomocí Skupiny uživatelů.

Možností **Indexovat soubory pro vyhledávání** povolujete indexování souborů dané složky. Pro změnu nastavení i pro ruční spuštění indexování potřebujete oprávnění **Indexování souborů**. Pokud jej nemáte, při prvním uložení vlastností se do složky zkopíruje nastavení indexování z nejbližší nadřazené složky s uloženými vlastnostmi. Pokud takové nastavení chybí, indexování zůstane vypnuto. Pozdější změna nadřazené složky již uloženou hodnotu neovlivní.

![](folder_settings_basic.png)

## Indexování

Karta **Indexování** se zobrazí POUZE pokud URL adresa dané složky začíná hodnotou `/files`. Slouží k akci indexování souborů. Indexování se provede POUZE pokud je povoleno v kartě [Základní](#základní).

![](folder_settings_index.png)

Po stisku tlačítka "Indexuj" se spustí indexování, které může trvat několik minut. Podsložky, do kterých nemáte právo zápisu, se přeskočí.

Indexování není povoleno, nebo nebyly nalezeny soubory k indexování | Indexování je povoleno a byly nalezeny soubory k indexování
:-----------------------------------------------------------------:|:-----------------------------------------------------------------:

![](folder_settings_index_empty.png)

 | ![](folder_settings_index_not-empty.png)

## Použití

Karta **Použití** zobrazuje použití složky ve formě vnořené datatabulky. Každý záznam představuje web stránku. Datatabulka obsahuje sloupce:

- Název, web stránky
- URL adresa, web stránky

Obě hodnoty jsou současně linky směřující na rozdílné lokace.

**Název** web stránky je linka na [Seznam web stránek](../../../../redactor/webpages/README.md), kde se daná web stránka vyhledá a automatický otevře editor.

![](folder_link_A.png)

**URL adresa** web stránky je linka přímo na danou web stránku.

![](folder_link_B.png)

## Nepoužívané soubory

Na kartě **Nepoužívané soubory** najdete soubory, na které WebJET v [kontrolovaném obsahu](#co-se-kontroluje) nenašel odkaz. Před smazáním si můžete každý soubor prohlédnout.

!> Karta je dostupná pouze uživateli s právem na správu souborů, který má zároveň právo zapisovat do zvolené složky. Ostatním uživatelům se karta nezobrazí.

![Karta Nepoužívané soubory před spuštěním kontroly s vypnutou volbou Zahrnout podsložky](folder_settings_unused_files.png)

### Spuštění kontroly

Nová kontrola se **nespustí automaticky** – vždy ji musíte spustit ručně. Pokud je však pro aktuálního administrátora, doménu a složku dostupná poslední kontrola, po otevření karty se automaticky obnoví její stav, nastavení přepínače **Zahrnout podsložky** a výsledek. Pokud kontrola ještě probíhá, obnoví se i sledování jejího stavu. Postup spuštění nové kontroly:

1. V případě potřeby zapněte přepínač **Zahrnout podsložky**. Ve výchozím nastavení je vypnutý, takže se kontrolují pouze soubory přímo ve zvolené složce. Po zapnutí se kontrolují i soubory ve všech jejích podsložkách.
2. Spusťte kontrolu tlačítkem <button class="btn btn-sm btn-warning" type="button"><span><i class="ti ti-line-scan"></i></span></button> **Spustit kontrolu**.
3. Počkejte na dokončení. Kontrola probíhá na pozadí, okno složky zůstává použitelné a jeho stav se průběžně aktualizuje.

Stav kontroly se zobrazuje v informačním pruhu nad tabulkou:

Stav | Význam
:----|:------
Kontrola zatím nebyla spuštěna. | Výchozí stav před prvním spuštěním.
Kontrolují se nepoužívané soubory... | Kontrola právě probíhá.
Počet nalezených nepoužívaných souborů: N | Kontrola skončila a našla N souborů.
Nebyly nalezeny žádné nepoužívané soubory. | WebJET nenašel žádný soubor ke smazání.
Kontrolu nepoužívaných souborů se nepodařilo dokončit. | Pokud selže čtení databáze nebo souboru, WebJET nenabídne částečný výsledek. Spusťte kontrolu znovu.

### Výsledek a mazání

Výsledek se zobrazí v tabulce, která obsahuje tyto sloupce:

- **Název souboru** – kliknutím na něj otevřete náhled souboru
- **URL adresa** – úplná virtuální cesta k souboru
- **Datum** – datum poslední změny souboru
- **Velikost**

![Tři nepoužívané soubory nalezené po zahrnutí podsložek](folder_settings_unused_files_result.png)

Soubory z výsledku odstraníte dvěma způsoby:

- Označené soubory smažete tlačítkem <button class="btn btn-sm buttons-selected btn-danger" type="button"><span><i class="ti ti-trash"></i></span></button> **Smazat označené**.
- Všechny soubory ve výsledku kontroly smažete tlačítkem <button class="btn btn-sm btn-danger" type="button"><span><i class="ti ti-recycle"></i></span></button> **Smazat vše**.

!> Mazání je nevratné. Před potvrzením si proto zkontrolujte, zda se skutečně jedná o soubory, které již nepotřebujete. Přečtěte si také část [Omezení](#omezení), protože použití z některých zdrojů systém nemusí rozpoznat.

?> Každý administrátor spouští vlastní kontrolu s vlastním výsledkem. Výsledky se mezi administrátory ani doménami nesdílejí a může je načíst pouze uživatel, který kontrolu spustil. Dokončený výsledek je uložen v aplikační paměti 30 minut a při opětovném otevření stejné složky se automaticky načte. Po uplynutí této doby je třeba kontrolu spustit znovu. Soubory, které mezitím přestaly existovat, se při opětovném načtení výsledku nezobrazí.

### Co se kontroluje

Volba **Zahrnout podsložky** určuje, které soubory se mohou objevit ve výsledku. Odkazy na ně hledá WebJET i mimo zvolenou složku.

- **Webové stránky** – včetně stránek v Koši, nejnovějších konceptů a verzí čekajících na schválení nebo publikování. Kontrolují se také externí odkazy stránek, přiřazená média, atributy a volitelná pole.
- **Vložený obsah** – adresa dokumentu v aplikaci [Vložení dokumentu](../../../apps/app-docsembed/README.md), odkazy v aplikaci [Vložení HTML kódu](../../../apps/app-htmlembed/README.md) a obrázky či odkazy v položkách aplikací jako **Slider**, **Carousel Slider** a **Doporučení**.
- **Další aplikace** – galerie včetně popisů fotografií a alb, bannery, dotazníky, ankety, kalendář, diskusní fórum, tipy dne, otázky a odpovědi, slovník, vícekrokové formuláře a rezervační objekty.
- **Volitelná pole** – například u uživatelů, událostí v kalendáři, otázek a odpovědí, dokumentů v archivu, objednávek, značek (perex skupin) a číselníků.
- **Šablony a soubory** – nastavení šablon, šablony novinek, vložené skripty, HTML kód v hlavičkách složek a styly CSS přiřazené k šablonám. WebJET prohledá také vybrané typy textových souborů v šablonách, komponentách aktuální instalace a ve složkách `/files` a `/images`.

Pokud galerie zobrazuje obrázky z celé složky, stačí odkaz na složku. WebJET tyto obrázky nenabídne ke smazání, i když jejich názvy v textu stránky nenajde.

**Systémové a skryté cesty** se ve výsledku nezobrazují.

- `/WEB-INF`, `/META-INF`, `/admin`, `/wjerrorpages`,
- složka `/components` (kromě složky komponent aktuální instalace),
- skryté soubory a složky (cesta obsahuje `/.`) a cesty obsahující `CVS`.

### Souběžná práce více administrátorů

S kartou může najednou pracovat více administrátorů. Aby se nestalo, že se soubor kontroluje přesně v okamžiku, kdy jej jiný administrátor maže, systém dodržuje jednoduchá pravidla:

- **Kontroly se navzájem nikdy neblokují.** Stejná složka může současně kontrolovat více administrátorů a každý dostane vlastní výsledek.
- **Mazání se uzamkne ke složce.** Dokud ve složce probíhá mazání, jiná kontrola nebo mazání téže složky se nespustí.
- **Konfliktní akce se nezařadí do fronty.** Pokud je akce zablokována, systém ji rovnou odmítne (nečeká se na uvolnění). Po dokončení probíhající operace ji jednoduše spusťte znovu.

Následující tabulka ukazuje, co je povoleno a co je dočasně zablokováno:

Souběžné operace | Chování
:-----------------|:---------
Dvě kontroly stejné složky | ✅ Povoleno – každý administrátor dostane vlastní výsledek.
Kontrola a mazání ve stejné složce | ⛔ Druhá operace je zablokována.
Kontrola *se* podsložkami + mazání v jeho podsložce | ⛔ Druhá operace je zablokována.
Kontrola *bez* podsložek + mazání v jeho podsložce | ✅ Povoleno – kontrola se podsložka netýká.
Kontrola podsložky + mazání v rodičovské složce | ✅ Povoleno.
Dvě mazání ve stejné složce | ⛔ Druhá operace je zablokována.
Mazané v různých složkách (např. rodič a podsložka) | ✅ Povoleno – uzamyká se vždy konkrétní složka.

?> Pokud jeden požadavek maže soubory z více složek, systém nejprve zkontroluje a rezervuje všechny dotčené složky. Při konfliktu odmítne celý požadavek ještě před odstraněním prvního souboru.

### Omezení

Před spuštěním kontroly a mazání je dobré znát tato omezení:

- **Kontrola může chvíli trvat.** Při velkém počtu souborů nebo webových stránek může trvat i několik minut. Najednou běží nejvýše dvě kontroly, další čekají v pořadí. I čekající kontrola dočasně blokuje mazání ve složkách, které pokrývá.
- **Některé odkazy může kontrola přehlédnout.** Před smazáním ověřte zejména odkazy z externích systémů, cesty sestavené vlastním kódem a odkazy uložené pouze ve starších verzích stránek.
- **Mazání na této kartě vychází z poslední kontroly.** WebJET znovu neověřuje použití, velikost ani datum změny souboru. Pokud mezitím někdo upravil soubor nebo na něj přidal odkaz, spusťte kontrolu znovu. Při [smazání souborů spolu se stránkou](../../../webpages/README.md#smazání-souborů-stránky) WebJET před smazáním použití ověří znovu.
- **Před každým mazáním proběhne bezpečnostní kontrola.** Systém ověří cestu souboru, jeho typ a vaše právo na zápis. Soubor, který mezitím přestal existovat, se považuje za bezpečně odstraněný; soubor, který se nepodaří odstranit, zůstane ve výsledku.
- **Koordinace platí pouze v rámci jednoho serveru.** Při provozu na více serverech (uzlech) se operace spuštěné na různých serverech navzájem neblokují.
