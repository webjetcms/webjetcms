# Editace web stránky

Editor web stránek je univerzální nástroj pro úpravu a tvorbu web stránek. Při editaci stávající web stránky se vám do hlavního okna editoru načte obsah uložené web stránky. Při tvorbě nové stránky je okno editoru prázdné a vy můžete začít s psaním jejího obsahu.

Pokud jdete vytvořit novou web stránku, nejprve se musíte nastavit do správného adresáře, ve kterém se má web stránka nacházet a následně kliknutím na ikonu "Přidat" se vám zobrazí okno editoru.

## Karta obsah

V kartě „Obsah“ lze upravovat obsahovou část samotné webové stránky. Editace stránek nabízí standardní funkce úpravy obsahu dokumentů podobné funkcím běžně používaných v aplikacích MS Word a Excel. Většina příkazů je přístupná pomocí formátovacích tlačítek z nástrojové lišty editoru. Kontextové funkce jsou přístupné po kliknutí pravým tlačítkem myši nad příslušným objektem stránky. obrázkem, tabulkou, označeným blokem textu a pod.

![Otevřená karta Obsah s panelem nástrojů editoru](tab-content.png)

Dostupné jsou více typů editorů podle nastavení skupiny šablon nebo šablony (pole Typ editoru stránek). Aktuálně jsou podporovány následující typy editorů:

- Standardní - editor typu `WYSIWYG`, tedy vizuální editor ve kterém to co vidíte na obrazovce se také uloží. Práce je podobná práci v MS Word, kdy umíte jednoduše označit text, nastavit tučné písmo, vkládat obrázky atp.
- HTML editor - při otevření se zobrazí HTML kód stránky. Je určen pro speciální stránky, jejichž kód by byl porouchaný u editoru typu `WYSIWYG`. stránky pro hromadný email, které obsahují celý HTML kód včetně hlavičky a patičky. Kód je v takovém případě typicky dodán z externí agentury a je pouze vložen do stránky bez potřeby jeho změn.
- Page Builder - režim skládání web stránky z [připravených bloků](../pagebuilder.md), umožňuje jednoduše bloky upravovat, přidávat, přesouvat pořadí atp. Je určen k vytváření komplexních web stránek.

## Kontrola přístupnosti a SEO

Tlačítkem **Kontrola** v záhlaví editoru zkontrolujete aktuální neuložený náhled včetně šablony a vložených aplikací. Kontrola nemění obsah stránky, neukládá ji ani nepublikuje. Pracovní verzi můžete uložit i v případě, že kontrola našla problémy.

Panel se otevře vpravo. Vedle výsledků zůstává stránka viditelná a můžete ji dál upravovat. Po zavření panelu editor opět využije celou šířku.

![Výsledky kontroly vedle upravované stránky](review-panel.png)

- **Přístupnost** používá automatické testy axe-core pro WCAG 2.2 úrovní A a AA. Odhalí například chybějící textové alternativy obrázků, nepojmenované odkazy a tlačítka, formulářová pole bez popisku nebo nedostatečný kontrast. Nejednoznačné výsledky najdete v části **Vyžaduje ověření**. Ani výsledek bez nalezených porušení nepotvrzuje úplný soulad s WCAG. Ručně ověřte ovládání klávesnicí, smysluplnost popisů, pořadí čtení a titulky médií.
- **SEO** kontroluje titulek, meta popis, nadpisy, kanonickou URL, pokyny pro indexování v meta značkách a HTTP hlavičkách, prázdné odkazy, chybějící cílové kotvy a syntaxi JSON-LD. Zobrazí také náhled výsledku vyhledávání, počet slov, obrázků a odkazů a doporučení pro čitelnost. Pokud zadáte **klíčovou frázi**, ověří se její výskyt v titulku, popisu, hlavním nadpisu a úvodu. Fráze zůstává uložená jen po dobu práce v otevřené administraci. Doporučené délky jsou orientační a neurčují pořadí ve vyhledávači.

U konkrétního prvku panel zobrazí krátkou ukázku HTML. V části **Přístupnost** ji najdete po kliknutí na **Zobrazit podrobnosti**.

Kliknutím na číslo řádku otevřete celý HTML kód náhledu z poslední kontroly. Okno se posune na příslušný řádek a zvýrazní ho. Výraznější barva označí začátek konkrétní značky, abyste rozlišili i více odkazů na jednom řádku. Kód můžete kopírovat. Křížkem nebo klávesou Escape se vrátíte k nálezu.

- **HTML obsahu** označuje řádek v neuloženém obsahu editoru. Tlačítko **Ukázat v obsahu** přejde na prvek a krátce ho zvýrazní. V režimu HTML nejprve přepněte na vizuální editor.
- **HTML náhledu** označuje řádek ve výsledném HTML celé stránky včetně šablony a aplikací. Pokud například odkaz v nabídce obsahuje `href="#"`, podle textu a třídy odkazu v ukázce ho můžete vyhledat v šabloně. Číslo řádku v souboru šablony se může lišit.

Tlačítko **Upravit** s ikonou tužky otevře příslušnou kartu editoru a přesune kurzor do pole, které můžete upravit. U chybějícího prvku, například pokud stránka nemá žádný nadpis H1, není k dispozici ukázka ani číslo řádku.

V části **Zobrazit podrobnosti** najdete HTML kód dotčeného prvku z náhledu a vysvětlení v jazyce administrace. U problémů s kontrastem se zobrazí naměřený i požadovaný poměr, barvy a velikost písma. HTML kód a hodnoty atributů se nepřekládají.

Po změně obsahu nebo nastavení vás panel upozorní, že výsledky již nejsou aktuální. Klikněte na **Zkontrolovat znovu**. Pokud kontrola selže, panel nezobrazí úspěšný výsledek. Zavřete ho křížkem, opětovným kliknutím na **Kontrola** nebo klávesou Escape, pokud je fokus uvnitř panelu.

Kontrola v prohlížeči vyhodnocuje HTML, které server vygeneroval ze šablony, obsahu stránky a vložených aplikací. Během kontroly se JavaScript stránky nespouští. Obsah doplněný skripty a stavy po interakci, například otevřenou nabídku, ověřte samostatně.

Kontrola se týká pouze aktuální stránky. Neověřuje dostupnost cílů odkazů, soubor `robots.txt`, mapu webu ani výkon stránky. Text stránky se neodesílá externí službě pro SEO ani WCAG.

## Karta základní

Nejdůležitějším parametrem každé web stránky je její titulek (nadpis). Titulek se zadává do textového pole v kartě Základní. Pokud vytváříte novou web stránku v prázdné složce, tak si systém automaticky přebere titulek z názvu této složky. V opačném případě je tam při vytvoření nové web stránky text „Nová web stránka“, který samozřejmě musíte změnit na smysluplný název definující obsah web stránky. Titulek se zadává normálně s diakritikou i mezerami jako obyčejný text.

Hlavní stránka složky má standardně synchronizovaný [název webové stránky s názvem složky](../group.md#synchronizace-názvu-složka-a-web-stránky).

![](tab-basic.png)

Každá stránka, která má být veřejně zobrazitelná na web sídle musí mít zadané „Ano“ v části **Zobrazovat**. Pokud nemá takové nastavení, je pro návštěvníka nedostupná. Dostupná bude jen pro přihlášeného administrátora, aby během tvorby web stránky viděl, jak bude skutečně vypadat.

### Přesměrování

Do pole **URL adresa, na kterou chcete web stránku přesměrovat** můžete zadat cestu, například `/xiaomi`, nebo úplnou URL adresu. Přesměrování zrušíte vyprázdněním pole a uložením stránky.

Přihlášenému administrátorovi se přesměrování neukládá do cache prohlížeče, aby mohl ihned ověřit jeho změnu nebo zrušení. Starší přesměrování, které si prohlížeč již zapamatoval, může vyžadovat vymazání paměti cache. Běžným návštěvníkům se přesměrování na cestu odesílá jako trvalé přesměrování `301`, které si prohlížeč může uložit.

Vypnutá možnost **Zobrazovat** neuchovává smazané přesměrování. Taková stránka je pro běžného návštěvníka nedostupná; Online administrátor ji může otevřít a ověřit i její přesměrování.

### Zařazení ve stromové struktuře

Web stránku můžete uložit do **více složek**, jejichž seznam je v sekci Zařazení ve stromové struktuře. Hlavní složka je označena jako Nadřazená složka, dodatečné jsou v části Kopie web stránky v. Technicky vzniknou kopie web stránky ve všech zvolených složkách. Při uložení libovolné stránky se zkopírují všechny údaje do ostatních kopií web stránky kromě:

- URL adresa - stránce a jejím kopiím lze URL adresu v případě potřeby modifikovat (není-li zvolena možnost Automaticky generovat URL adresu z názvu položky v menu)
- Pořadí uspořádání - v případě potřeby můžete kopii stránky nastavit vhodné pořadí uspořádání

Pro přidání kopie do další složky potřebujete právo **Přidat stránku** a oprávnění upravovat stránky v cílové složce. Platí to v editoru i v AI četě. Novou kopii nemůžete vytvořit v koši ani v jeho podsložkách. Pokud upravíte pouze obsah stránky, WebJET aktualizuje stávající kopie mimo koš i bez práva **Přidat stránku**.

Pokud **vymažete kopii web stránky**, přesune se do koše. V editoru originálu se v poli **Kopie web stránky v** zobrazí její umístění v koši. Při uložení, schválení ani plánovaném publikování originálu WebJET nezmění obsah ani viditelnost kopie v koši. Propojení zůstane zachováno, takže po [obnovení z koše](../recover.md) se kopie při další aktualizaci opět sesynchronizuje s originálem.

Další kopii můžete přidat také do složky, ze které jste původní kopii vymazali. Po trvalém vymazání kopie z koše se její propojení s originálem odstraní.

V případě, že **vymažete originální web stránku** z nadřazené složky, ta se přesune do koše, aniž by to ovlivnilo již existující kopie této stránky. Upozorňujeme ale, že při editaci stránky bude mít vypnutý atribut Zobrazovat, který samozřejmě můžete znovu zapnout pro zobrazování stránek. Po permanentním **vymazání originální** webové stránky z koše se **permanentně vymažou všechny její kopie**. To znamená, že tyto kopie již nebudou nadále dostupné (ani v koši) a nebudou se dát obnovit.

### URL adresa

V poli URL adresa nastavujete adresu web stránky na internetu (část za doménovým jménem). ```/produkty/webjet-cms/funkcie.html```.

Pole se **při uložení nové web stránky automaticky vyplní** podle URL adresy složky a pole Název položky v menu, nemusíte jej manuálně vyplňovat.

Pokud ručně zadaná URL adresa nebo zděděná koncovka obsahuje mezery nebo diakritiku, editor při uložení nahradí mezery pomlčkami, odstraní diakritiku a převede adresu na malá písmena. Například z `/Novinky/Nová správa.html` vznikne `/novinky/nova-sprava.html`.

Z pohledu optimalizace pro vyhledávače by URL adresa stránky měla obsahovat klíčová slova. Ty ale musí být ideální i v titulku stránky, nadpisech a v textu stránky.

Pokud URL adresu stránky změníte, automaticky se vytvoří přesměrování v aplikaci Přesměrování cest. Pokud jiná stránka odkazuje na původní URL adresu bude přesměrována na novou adresu stránky.

#### Automaticky generovat URL adresu z názvu položky v menu

Při zvolení této možnosti se bude URL adresa stránky automaticky měnit:

- při změně hodnoty pole Název položky v menu
- při změně hodnoty pole URL adresa složky, ve které se web stránka nachází ale i rodičovských složek
- při přesunu web stránky do jiné složky

Při změně URL adresy stránky se automaticky vytvoří přesměrování v aplikaci Přesměrování cest ze staré URL adresy na novou.

![](../virtual-path-title.png)

#### Zdědit začátek URL adresy z adresáře

Při této volbě můžete zadat koncovou URL web stránky, přičemž její začátek se převezme z rodičovských adresářů. Je to vhodné, pokud potřebujete, aby stránka měla vždy stejné koncové URL, například ```404.html``` nebo ```cta.html```.

Hodnota URL adresy se bude měnit při:

- při změně hodnoty pole URL adresa složky, ve které se web stránka nachází ale i rodičovských složek
- při přesunu web stránky do jiné složky

přičemž jak je napsáno výše koncová část se přebere podle zadané hodnoty.

Pokud je adresa obsazena, editor uloží přidělenou koncovku, například `sprava-2.html`. Stránka ji použije i po přesunu do jiné složky.

Při změně URL adresy stránky se automaticky vytvoří přesměrování v aplikaci Přesměrování cest ze staré URL adresy na novou.

![](../virtual-path-inherit.png)

### Poznámka redaktora

V kartě Základny je pole Poznámka redaktora. Zadaný text se zobrazí v horní části editoru jako upozornění pro všechny redaktory/administrátory při editaci dané web stránky. Jedná se o interní atribut, který se nezobrazuje ve veřejné části web sídla. Poznámka se neukládá do historie stránky, je vždy aktualizována zadanou/aktuální hodnotou.

Umožňuje zobrazovat informace jako: **Upozornění: na stránku vede odkaz z VOP, nikdy neměňte adresu stránky**.

## Správa více domén

Pokud je WebJET [nastaven pro správu více domén](../../../frontend/setup/README.md#zpráva-více-domén) tak v kartě Základny se pro složky v kořenové složce zobrazuje pole Doména.

### Vytvoření nové domény

Pokud potřebujete vytvořit novou doménu postupujte následovně:

- Klepněte na ikonu pro přidání nové složky
- Zadejte potřebné údaje jako Název složky atp.
- Změňte Nadřazenou složku na Kořenovou složku.
- Po nastavení na kořenovou složku se zobrazí pole Doména, zadejte doménové jméno.
- Uložte složku kliknutím na tlačítko Přidat.

Složka se vytvoří a ve WebJET CMS vznikne nová doména a automaticky se na ni přepne seznam web stránek. Dostupné domény se zobrazují v záhlaví administrace ve výběrovém poli domén. Můžete se na mezi nimi přepínat přes toto výběrové pole.

![](../../webpages/domain-select.png)

Poznámka: kromě přidání domény ve WebJET CMS je třeba její nastavení na aplikačním serveru. Aplikační server spravuje pouze domény, které zná. Pokud používáte Tomcat může správce serveru v `conf/server.xml` nastavit `defaultHost="domena.sk"` na elementu `<Engine` pro směrování všech domén na `domena.sk`, nebo musí implicitně definovat domény pomocí `<Alias>www.domena.sk</Alias>` pro příslušné `<Host` elementy. Samozřejmě doporučujeme také vytvořit httpS certifikáty pro jednotlivé domény.

### Přejmenování domény

Přejmenování domény provedete v editačním okně složky. V poli doména zadejte novou hodnotu a zvolte možnost **Změnit přesměrování domény, konfigurační proměnné a překladové texty s prefixem domény**. Při zaškrtnutí této možnosti se provedou změny:

- Zadaná doména se nastaví i všem podsložkám.
- Pokud je doménová složka `System` přímo v kořeni a cílová doména ještě nemá vlastní `System`, změní se doména i jemu. Pokud je pod jazykovou složkou, přejde na novou doménu spolu s touto jazykovou větví.
- Změní se doména ze staré hodnoty na novou v přesměrování cest, konfiguračních proměnných a překladových textech.

Pokud má web samostatné kořenové složky pro více jazyků, zapněte **Změnit doménu ve všech složkách původní domény**. Stačí uložit jednu kořenovou složku. Doména se změní i ostatním složkám původní domény a jejich stránkám. Složka `System` zůstane na svém místě is původními stránkami. Přesměrování a nastavení domény se změní pouze tehdy, pokud zapnete i volbu pro přesměrování.

Pokud web používá externí adresář pro statické soubory, při hromadném přejmenování se přesune is obrázky a soubory ke stažení bez ohledu na volbu pro přesměrování. Pokud již obě domény mají vlastní adresáře, editor změnu odmítne, aby se jejich obsah nesmíchal.

Pro hromadnou změnu potřebujete oprávnění `multiDomain` a právo upravovat všechny dotčené složky bez dalšího schvalování. Ochrana složky `System` před přímou úpravou nebrání hromadnému přejmenování domény. Pokud cílová i původní doména mají vlastní složku `System`, editor změnu odmítne a obsah obou složek zůstane zachován.

Pokud by naplánovaná změna nebo změna čekající na schválení později obnovila původní doménu, editor zobrazí ID složky. Po vyřešení této změny můžete doménu přejmenovat.

## Karta Šablona

Každá webová stránka musí mít designovou šablonu. Nová stránka přebírá výchozí šablonu, kterou administrátor nastavil pro danou složku.

**Po změně šablony stránku uložte a znovu otevřete v editoru.** Teprve při opětovném otevření editor načte CSS soubory a [volitelná pole](#karta-volitelné-pole) podle nové šablony. Změnit se může také [typ editoru](#karta-obsah). Pokud jste změnu uložili jako [pracovní verzi](#uložit-pracovní-verzi), otevřete ji na kartě **Historie**.

Pokud při ukládání WebJET vyžaduje vyplnění pole, které na kartě **Volitelná pole** nevidíte, požádejte administrátora, aby jej zpřístupnil i pro původní šablonu.

V polích můžete v případě potřeby změnit hlavičku/patičku/menu a volné objekty ve vybrané šabloně (pokud např. potřebujete mít na stránce jinou patičku, nebo specifické menu).

![](../editor-templates-tab.png)

Pole pro výběr šablony obsahuje ikonu tužky, kliknutím na ni se otevře dialogové okno s editací šablony (pokud např. potřebujete upravit nějaké její vlastnosti). Klepnutím na ikonu + můžete vytvořit novou šablonu.

U polí hlavička/patička/menu/volný objekt při výběru konkrétní stránky se zobrazí ikona tužky pro možnost úpravy zvolené stránky. Můžete tak snadno upravit např. hlavičku přímo během editace web stránky.

## Karta navigace

V kartě Navigace lze upravovat další možnosti zobrazování stránky ve stromových strukturách (zobrazení stránky v menu, navigační liště nebo mapě stránky). Zobrazení lze rozlišit podle přihlášení uživatele.

Pole Pořadí uspořádání určuje pořadí stránky v menu a v mapě stránek. Čím je číslo vyšší tím níže bude stránka umístěna.

![](tab-menu.png)

## Karta přístup

V části „Přístup“ je možné pro danou stránku spravovat kdo a za jakých podmínek může ke stránce přistupovat. Pokud je stránka určena pro aplikaci hromadný email je možné definovat také zařazení do email skupiny (typu newsletra).

![](tab-access.png)

## Karta perex

V kartě Perex můžete nastavit platnost zobrazení stránky, nebo nastavit její opožděné zveřejnění nebo změnu. Umíte stránce přiřadit i vhodné značky pro její kategorizování.

![](tab-perex.png)

Pole **Datum začátku**, **Datum konce** a **Datum konání** se obvykle používají pouze u novinek, tiskových zpráv, událostí a konferencí. Pole **Datum začátku** a **Datum konce** mají však i speciální funkci v případě, že chcete načasovat publikování nebo zrušení stránky od jistého časového okamžiku v budoucnosti. Tato funkce je aktivována po zaškrtnutí políčka **Naplánovat změnu stránky po tomto datu**, resp. **Odveřejnit stránku po tomto datu**. Hodnotu polí **Datum začátku** a **Datum konce** je nutné vyplnit pro všechny události a konference v kalendáři událostí. Pro novinky stačí zadat datum začátku.

Perex (Anotace) obsahuje stručný popis, čeho se stránka týká. Neměl by být delší než cca 160 znaků. Perex se používá hlavně při psaní novinek, tiskových zpráv, událostí a konferencí, kde představuje krátký popis k článku, který je zobrazen v seznamu zpráv.

Obrázek můžete definovat přes ikonku, která se nachází za políčkem **Obrázek**.

### Publikování web stránky

Při zapnuté funkci `plannedPublishingEnabled` můžete připravit [plánovanou verzi is chráněnými obrázky, soubory a médii](../planned-publishing.md), nezávisle na živé stránce a běžné pracovní verzi.

Pokud jste si načasovali publikování webové stránky a chcete být o tomto publikování jako **autor stránky** informován, stačí nastavit konfigurační proměnnou ```webpagesNotifyAutorOnPublish```. Přednastavená hodnota je **true**, čili vždy po publikování nové verze web stránky se jejímu autorovi odešle následující informační email.

![](publish-email-notification.png)

Konec emailu obsahuje odkaz na stránku, kde můžete zkontrolovat novou verzi stránky. Pokud si tyto informační emaily nepřejete, musíte nastavit hodnotu konfigurační proměnné ```webpagesNotifyAutorOnPublish``` na **false**.

Tato akce se [Audituje](../../../sysadmin/audit/README.md) kde typ auditu je ```SAVEDOC``` a popis auditované akce obsahuje informaci ```publishStatus: Webpage was published```, díky čemuž víte akce publikování jednoduše najít.

![](publish-audit-logs.png)

## Karta média

V kartě Média umíte spravovat dokumenty a soubory související s danou stránkou. Více informací v [sekci Média](../media.md).

![](../media.png)

Klepnutím na tlačítko „přidat“ se vám zobrazí formulář pro přidání odkazu.

V poli „Linka“ si volíte, kam má daný odkaz směřovat. U Dokumentů ke stažení si tlačítkem Vybrat zvolíte dokument, u Souvisejících odkazů konkrétní Web stránku.

Název představuje text, který bude zobrazen na web stránce. Proto by měl být definován jako normální text (s diakritikou a mezerami).

V poli Náhledový obrázek lze odkazu nastavit vhodný náhledový obrázek, pokud to aplikace média vložená ve stránce/šabloně používá.

Uspořádání definuje pořadí odkazů. Média přiřazená do různých skupin se navzájem neovlivňují. Čísla pořadí mohou být i stejná, v takovém případě seřadí systém odkazy podle abecedy.

!>**Upozornění:** nově přidané médium se na web stránce začne zobrazovat až po uložení web stránky. Umíte tak v případě potřeby časovat přidání média spolu s web stránkou, pokud stránce nastavíte opožděné publikování.

## Karta volitelná pole

V kartě Volitelná pole lze web stránce a adresáři nastavovat volitelné atributy (hodnoty, texty) podle vaší potřeby. Hodnoty lze následně přenést a použít v šabloně stránky. Typy (text, číslo, výběrové pole, výběr souboru...) a názvy polí lze nastavit podle potřeby, více informací je v sekci [Volitelná pole](../../../frontend/webpages/customfields/README.md).

![](../../../frontend/webpages/customfields/webpages.png)

## Karta historie

V kartě Historie se zobrazují publikované historické verze web stránky a aktuálně rozpracované (ještě nepublikované) verze. Při publikování rozpracované verze se z historie smažou dočasné/pracovní verze stránky, v historii se ponechají jen publikované verze.

V případě schvalování/zamítnutí stránky se zobrazuje i jméno uživatele, který danou verzi schválil, nebo zamítl.

Více informací je v sekci [Historie](../history.md).

![](../history.png)

## Uložit pracovní verzi

Je-li historie stránek vypnuta (`editorDisableHistory=true`), při úpravě existující stránky se volba **Uložit pracovní verzi** nezobrazí. Změny se uloží přímo a při dostupné stránce je návštěvníci hned uvidí. Změny vyžadující schválení nebo odložené publikování potřebují zapnutou historii.

Po zvolení možnosti Uložit pracovní verzi před kliknutím na tlačítko Uložit se upravená web stránka uloží jako pracovní verze do historie. Nebude dostupná pro návštěvníky web sídla.

Umožní vám to i několik dní připravovat novou verzi textu web stránky bez dopadu na aktuálně zveřejněnou verzi pro návštěvníky. Po uložení pracovní verze a znovu otevření editoru web stránek se zobrazí hlášení, že existuje rozpracovaná verze stránky. Přejděte do karty Historie, označte řádek v tabulce s verzí, kterou chcete do editoru otevřít (typicky nejnovější verze na vrchu) a klikněte na žlutou ikonu Edituj stránku.

Po každém uložení pracovní verze se tato ponechá v kartě Historie, budete tam tedy mít více záznamů. Kvůli efektivitě ale po kliknutí na Uložit bez zvolené možnosti Uložit pracovní verzi (tedy při vypublikování pro návštěvníky web sídla) se smažou všechny vaše pracovní verze web stránky.

Zároveň při uložení pracovní verze se nezavře okno editoru, můžete tak pokračovat v práci.

![](../save-work-version.png)

## Náhled stránky

Klepnutím na tlačítko ```Náhľad``` v patičce okna editoru se otevře nová karta v prohlížeči s náhledem kompletní stránky bez potřeby jejího uložení. Můžete tak provést změny ve stránce a prohlédnout si jak reálně bude vypadat po jejím uložení.

Zároveň pokud okno náhledu nezavřete se náhled automaticky aktualizuje při uložení stránky. To je výhodné využití s ​​funkcí [Uložit pracovní verzi](#uložit-pracovní-verzi) kde můžete přesunout okno náhledu např. na druhý monitor a mít ho stále otevřeno během práce. Při každém uložení se vám náhled automaticky aktualizuje.

<div class="video-container">
    <iframe width="560" height="315" src="https://www.youtube.com/embed/6OSTrMJj8z4" title="YouTube video player" frameborder="0" allow="accelerometer; autoplay; clipboard-write; encrypted-media; gyroscope; picture-in-picture" allowfullscreen></iframe>
</div>

## Kolaborace více redaktorů

Aby nedošlo k případu, že jednu stránku editují současně dva různí uživatelé, systém WebJET vás v takovém případě upozorní hlášením, že na stránce v současnosti již někdo pracuje. Znamená to, že editovanou stránku má již někdo načtenou v editoru. V takové situaci musíte opustit editor a počkat, až dotyčný uživatel neskončí svou práci, abyste si navzájem nepřepsali své úpravy.

Doporučujeme, abyste po ukončení práce a uložení/publikování stránky opustili editor stránek, minimalizujete tím možnost zobrazení hlášení pro jiného redaktora.

Takovou vlastnost mají také aplikace, postup práce tedy platí pro všechny části, nejen pro editor stránek.

![](../../../developer/datatables-editor/editor-locking.png)

## Nástrojový panel

Při zobrazení web stránky se v pravém horním rohu zobrazuje nástrojový panel WebJET:

![](../webjet-toolbar.png)

Kromě data poslední úpravy web stránky nabízí následující možnosti po kliknutí na:

- DocID web stránky se otevře stránka v editoru web stránek.
- Název složky se zobrazí složka web stránky.
- Název šablony se otevře šablona stránky v editoru.
- Jméno uživatele, který naposledy web stránku změnil otevře novou email zprávu danému redaktorovi.

Nástrojový panel se zobrazuje:

- Pokud jste před zobrazením stránky tím navštívili sekci Web stránky v administraci.
- Konfigurační proměnná `disableWebJETToolbar` je nastavena na hodnotu `false`.

Kromě těchto podmínek je možné zobrazit panel pomocí URL parametru `?NO_WJTOOLBAR=true` pro jeho vypnutí nebo `?NO_WJTOOLBAR=false` pro jeho zapnutí. Po nastavení na hodnotu `true` se nebude zobrazovat dokud se neodhlásíte z administrace.
