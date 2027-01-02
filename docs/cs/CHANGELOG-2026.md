# Seznam změn verze 2026

## SNAPSHOT

### Editor stránek

- Nový panel [Kontrola přístupnosti a SEO](redactor/webpages/editor/README.md#kontrola-přístupnosti-a-seo) v editoru stránek kontroluje neuložený náhled. U problematických prvků zobrazí ukázku HTML. Kliknutím na číslo řádku otevřete celý zdrojový kód náhledu se zvýrazněným prvkem. Panel obsahuje také doporučení a náhled výsledku vyhledávání s URL podle vybrané složky a nastavení adresy (#58890) (#429).
- Editor stránek má jednotné ikony, panely nástrojů, nabídky a dialogová okna. Skupiny, které se nevejdou na lištu, otevřete tlačítkem **… Další nástroje** (#429).
- V [dialogu pro vložení aplikace](redactor/webpages/working-in-editor/README.md#vložení-aplikace) můžete vybrat aplikaci podle náhledu nebo kategorie a přímo z karty otevřít její nastavení. Pomocí překladových klíčů můžete [nastavit kategorie, jejich obsah a až dvě aplikace s velkou kartou v každé kategorii](custom-apps/appstore/README.md#kategorie-aplikací) (#429).

## 2026.53

> WebJET CMS 2026.53 přináší [**tvorbu a úpravu stránek přímo v AI Četě**](#tvorba-webových-stránek-přímo-v-ai-Četě). Požádejte asistenta například o pracovní verzi pozvánky na školení. Z četu ji otevřete v editoru a po kontrole můžete další zprávou naplánovat její zveřejnění.
>
> Při návrhu nové sekce v [**PageBuilderu**](#tvorba-webových-stránek-přímo-v-ai-Četě) asistent vybere vhodný blok z knihovny vaší šablony a doplní do něj nadpis a text. Před vložením do stránky si sekci můžete prohlédnout v náhledu.
>
> V [**Průzkumníku souborů**](#průzkumník-souborů) vyhledáte složku podle názvu, zkopírujete její cestu a zjistíte, kolik místa zabírá is podsložkami. Pokud jazykové verze webu používají stejnou doménu, můžete ji [**přejmenovat ve všech složkách najednou**](#filtrování-novinek-a-přejmenování-domény).
>
> V nových projektech můžete obrázky a dokumenty ukládat do [**objektového úložiště S3**](#objektové-úložiště-s3). Soubory jsou dostupné všem serverům v clusteru, takže při přidání dalšího serveru je nemusíte kopírovat.
>
> [**Sémantické vyhledávání**](#sémantické-vyhledávání-s-microsoft-sql-serverem) nyní podporuje i **Microsoft SQL Server 2025** a novější verze. Pokud jej používáte jako hlavní databázi WebJET CMS, samostatnou vektorovou databázi již nepotřebujete.

!> **Před aktualizací** viz [průlomové změny](#průlomové-změny-při-aktualizaci) týkající se indexu Lucene, historie souborů, záloh a vícekrokových formulářů. Při vlastních rozšířeních zkontrolujte také [pravidla pro JSP soubory](#bezpečnost) a [změny ve veřejném REST API](#pre-programátora).

### Průlomové změny při aktualizaci

- **Vyhledávání Lucene** – při nové výchozí hodnotě `luceneIndexDir=auto` ukládá WebJET CMS index do `WEB-INF/lucene_index/<meno-uzla>/` pod globálním `cloudStaticFilesDir`. Bez něj zůstává index v `/WEB-INF/lucene_index/` ve webové aplikaci. Vlastní cesta má nadále přednost. **WebJET CMS index automaticky nepřesouvá.** Pokud se umístění změní, na každém uzlu [vytvořte index znovu nebo přeneste původní index](redactor/apps/search/README.md#přesun-indexu-při-aktualizaci). Každý uzel potřebuje jedinečné jméno a vlastní zapisovatelný adresář. Druhý uzel tentýž adresář současně neotevře (#470).
- **Historie souborů** – při nastaveném `cloudStaticFilesDir` a výchozím `fileHistoryPath=/WEB-INF/libfilehistory/` ukládá WebJET CMS historii do externího adresáře každé domény. Pokud používáte `iwfs_useVersioning=true`, před aktualizací zálohujte stávající verze a [přesuňte je podle domény](redactor/files/fbrowser/README.md#přesun-historie-při-aktualizaci). WebJET je automaticky nepřesouvá. Dokud soubory zůstanou pouze v původním adresáři, starší verze nebudete moci zobrazit ani obnovit (#470).
- **Import a export** – výchozí hodnota `syncExportStorageDir=auto` ukládá importy, exporty a historii obnovy do `WEB-INF/tmp/sync-export/` pod globálním `cloudStaticFilesDir`. Pokud se umístění změní, při aktualizaci [přesuňte i historii obnovy](redactor/webpages/import-export.md#přesun-při-aktualizaci). Vlastní cesta v `syncExportStorageDir` má nadále přednost (#470).
- **Vícekrokové formuláře** – pokud jste v názvech nebo hodnotách ručně zadaných možností používali HTML entity, po aktualizaci zkontrolujte pole **Povolené možnosti** na kartě **Pokročilé**. Namísto `&#44;` nebo `&euro;` zadejte přímo čárku `,` nebo znak `€`. Zkontrolujte také navazující podmínky zobrazení a povinnosti polí. Starší zápisy `&#58;` a `&#124;` zůstávají podporovány (#466).
- **Přímé volání JSP** – z `componentsDirectCallExceptionsSystem` jsme odstranili všeobecné výjimky včetně `%ajax` a `%json`. Pokud jste je využívali, přidejte do `componentsDirectCallExceptions` přesné cesty k souborům s `!` na konci. [Podrobnosti a příklady](#bezpečnost) (#481).

### Tvorba webových stránek přímo v AI Čete

V [AI Čete](redactor/ai/chat/README.md#volání-nástrojů) nyní můžete **vytvářet a upravovat webové stránky**, plánovat jejich zveřejnění i přidávat složky. Asistent volá nástroje a služby WebJET CMS s vašimi oprávněními. Pokud spravujete konfiguraci, můžete přímo v četě zjistit i změnit hodnotu konfigurační proměnné.

**Před prvním použitím** požádejte správce o [import dovedností a asistentů z GitHubu](redactor/ai/github/README.md#první-přidání-dovedností-a-asistenta). Pro tvorbu stránek v editoru nejprve importuje dovednosti `Webpages_Management_1.0` a `PageBuilder_1.0`, poté asistenta **DOC-HTML-01 Website Builder**.

V hlavičce administrace otevřete **Hledat… → AI Čet** a vyberte asistenta pro práci se stránkami. Stačí vlastními slovy popsat, co potřebujete.

Chcete-li asistentovi určit i postup, vložte do zprávy [dovednost](redactor/ai/chat/README.md#výběr-dovednosti-skupiny-nebo-nástroje) (angl. *skill*). Napište `Chcete-li asistentovi určit i postup, vložte do zprávy [dovednost](redactor/ai/chat/README.md#výběr-dovednosti-skupiny-nebo-nástroje) (angl. *skill*). Napište  a část názvu, například ` $Webpages`, az nabídky vyberte `Webpages_Management_1.0`. Můžete také vybrat konkrétní nástroj nebo skupinu nástrojů.

![Nabídka dovedností, skupin a nástrojů po napsání znaku $](redactor/ai/chat/chat-references.png)

Do zprávy dopište například "Vytvoř pracovní verzi stránky Školení WebJET CMS s pozvánkou pro redaktory. Před uložením se mě zeptej na složku." Po odeslání zprávy vyberte složku přímo v četě a klikněte na **Použít složku**.

![Výběr složky pro uložení pozvánky v AI Četě](redactor/ai/chat/chat-folder.png)

Při složitějším zadání může asistent zobrazit **Plán úlohy**. Vidíte, na kterém kroku právě pracuje a co už dokončil.

![Dokončený plán s přípravou pozvánky a uložením pracovní verze](redactor/ai/chat/chat-plan.png)

Asistent uloží pozvánku jako **pracovní verzi** bez zveřejnění. Klepněte na **Otevřít výsledek** a zkontrolujte ji v editoru. O úpravu můžete požádat i ve stejném četě, například „Doplň do pozvánky, že školení začíná v 9.00.“

![Uložená pracovní verze s odkazem Otevřít výsledek a dalším požadavkem na doplnění času školení](redactor/ai/chat/chat-tool-calls.png)

V editoru stránky klikněte na ikonu AI a vyberte asistenta **Webový designér (PageBuilder)**. Zná **strukturu bloků PageBuildera**. Pokud jej požádáte o úvodní sekci pozvánky, vybere vhodný blok z knihovny vaší šablony a doplní nadpis a text bez změny rozložení. Před vložením do stránky si můžete [viz náhled](redactor/ai/datatables/README.md#režim-čet) (#401).

![Úvodní blok stránky Školení WebJET CMS s nadpisem a krátkým textem v PageBuilderu](redactor/ai/chat/chat-pagebuilder.png)

### Objektové úložiště S3

Při novém nasazení WebJET CMS můžete obrázky a dokumenty z vybraných složek ukládat do **objektového úložiště s rozhraním S3**. V **klastru** tak všechny **aplikační servery přistupují ke stejným souborům**. Když přidáte další server nebo nahradíte kontejner novou verzí, nahrané soubory jsou dostupné i bez kopírování na jeho lokální disk.

Redaktoři nadále pracují v Průzkumníku a Galerii. Mohou nahrávat velké soubory po částech, aktualizovat je, pracovat s historií verzí a při kolizi názvů zálohovat původní soubor. WebJET i při uložení v S3 vytváří náhledy, přidává do obrázků vodoznak, konvertuje videa a podporuje plánované publikování chráněných souborů.

Správce vybere složky, které má WebJET ukládat do S3. Při startu WebJET vytvoří v připraveném `bucket` chybějící složky. K místnímu vyzkoušení je k dispozici kontejner se SeaweedFS. [Nastavení S3 úložiště](install/s3-storage.md) (#58886).

### Sémantické vyhledávání s Microsoft SQL Serverem

- Pokud používáte **Microsoft SQL Server 2025 (17.x)** nebo novější, vektory pro sémantické a hybridní vyhledávání i odpovědi RAG můžete ukládat přímo do hlavní databáze WebJET CMS. [Databázové požadavky](custom-apps/apps/rag/semantic-search/README.md#podporované-databáze-a-verze)

### Filtrování novinek a přejmenování domény

- V aplikaci [Novinky](redactor/apps/news/README.md#filter) můžete operátorům `IN` vybrat více stránek podle ID nebo zadat seznam hodnot pro jiné celočíselné pole (#58914).
- Doménu nyní můžete [přejmenovat ve všech složkách najednou](redactor/webpages/editor/README.md#přejmenování-domény). Pokud například kořenové složky `SK`, `CZ` a `EN` používají stejnou doménu, stačí v jednom z nich zadat novou doménu a zapnout volbu **Změnit doménu ve všech složkách původní domény**. WebJET zachová složku `System` is obsahem a přesune externí adresář se statickými soubory. Změnu přesměrování a nastavení domény si můžete zvolit samostatně (#455).

### Volitelná pole

- Na kartě [Závislé na](frontend/datatables/custom-fields-settings.md#karta-závislé-od) můžete omezit platnost pravidel podle skupiny šablon a názvu instalace. Před aktualizací [zkontrolujte stávající pravidla](frontend/datatables/custom-fields-settings.md#kontrola-před-aktualizací) (#58898, #451).

### Průzkumník souborů

- [Průzkumník](redactor/files/fbrowser/README.md) (elFinder `2.1.664`) má upravenou lištu a nápovědu. Složky můžete vyhledat podle názvu a zjistit jejich velikost včetně podsložek. Tlačítkem **Kopírovat cestu** zkopírujete URL adresu otevřené složky. Při úpravě webové stránky se její editor otevře na nové kartě (#420).

### Oprava chyb

- [Přihlašovací formulář](redactor/apps/user/README.md#přihlašovací-formulář) po přihlášení heslem opět přesměruje uživatele podle jeho skupiny nebo parametru `successUrl` i tehdy, když formulář nabízí přihlášení přes OAuth2. Při otevření chráněného souboru se zachová jeho původní adresa včetně parametrů.
- Vyhledávání Lucene – při zapnutém provádění aplikací během indexování (`fulltextExecuteApps`) se na Tomcate 11.0.27 opět indexuje i text, který aplikace vygenerují. Oprava platí i pro WebJET nasazený pod cestou jako `/webjet`.
- Po publikování změn v hlavičce, patičce nebo menu se nový obsah zobrazí hned i tehdy, když je složka `System` vnořena pod složkou domény nebo jazyka.
- [Průzkumník souborů](redactor/files/fbrowser/README.md#karta-export-import) při exportu do TGZ zachová i soubory, jejichž cesta v archivu má 100 a více bajtů (#474).
- Při přihlášení přes LDAP si uživatel zachová fotografii nahranou přes profilový formulář ve WebJETu. Pokud nahraný soubor chybí, WebJET opět použije dostupnou fotografii z LDAP. Opravili jsme první import fotografie z LDAP i selhání přihlášení při výpadku úložiště fotografií. WebJET odmítne nečitelnou fotografii i při vypnutém generování zmenšenin.
- Vícekrokové formuláře při odeslání ověřují každou vybranou hodnotu podle [povolených možností pole](redactor/apps/multistep-form/README.md), včetně možností z číselníku a hodnoty v zaškrtávacím poli. Při neplatné hodnotě může návštěvník opravit výběr přímo v příslušném kroku (#460).
- V konvertoru [`AllowSafeHtmlAttributeConverter`](developer/backend/security.md#nebezpečný-html-kód) a ve všech polích [editora Quill](developer/datatables-editor/standard-fields.md#quill) jsme povolili atribut `target="_blank"` k otevírání odkazů v nové kartě (#462).
- Po přihlášení do instalátoru se otevře formulář i při vstupu přes `/admin/`. Pokud první připojení k databázi selže, můžete opravit data a zkusit to znovu bez úpravy souboru `poolman.xml` (#459).
- Proxy při ukládání zkontroluje formát lokálních pravidel i název serveru pro `ProxyBySocket` (#459).
- FFmpeg zpracuje také videa a zvukové soubory s typografickou pomlčkou nebo středovou tečkou v názvu souboru či složky. U videa kratšího než tři sekundy vytvoří náhled z prvního snímku (#459).
- Průzkumník souborů a hromadné nahrávání ohlásí chybu, pokud úložiště soubor nezapíše (#459).
- Při částečném importu proxy pravidel se zachová uložený port i vynechané přepínače. Proxy rozlišuje sousední cesty jako `/shop` a `/shop-help` a při přesměrování v rámci mapování zachová cookie vzdálené aplikace (#459).
- Průzkumník souborů při nahrazení fotografie ověří příponu původního i cílového názvu pro čištění metadat. ImageMagick také zpracuje povolené názvy obrázků a složek s typografickou pomlčkou nebo středovou tečkou (#459).
- Web stránky – automatické zrcadlení stránek a složek vyžaduje dostupný modul **Zrcadlení** i při vyplněné proměnné `structureMirroringConfig`. Bez modulu se v nastaveních stromu nezobrazí volba **Zobrazit zrcadlení**. K ponechání zrcadlení po klonování potřebuje uživatel i právo na zrcadlení. [Jednorázové klonování](redactor/apps/clone-structure/README.md) se nespustí, pokud by zrušilo stávající propojení (#454).
- Formulář snadno a vícekrokové formuláře - podporované řádkové HTML elementy v názvu pole a tooltipu si při úpravě HTML a opětovném otevření zachovají atributy `data-*` a `aria-*`, odkazy i CSS třídy. Odkaz na dialog zůstane jedním ovládacím prvkem i po zvýraznění části textu. Víceřádkový editor při vložení ze schránky odstraní cizí CSS třídy. Úprava URL ve víceřádkovém editoru nemění existující atributy `target` a `rel` odkazu (#453).
- Úvodní obrazovka - tlačítko pro odhlášení jiného administrátora v okně **Aktivní přihlášení** se zobrazí pouze uživateli s právem na správu administrátorů. Dříve ho viděl každý administrátor, server akci odmítl a okno zobrazilo chybu (#448).
- Import konfigurace ukládá každý XML soubor do vlastní složky v `syncExportStorageDir`. Správce, který soubor nahrál, může import potvrdit i po opětovném přihlášení. Nedokončené importy starší 24 hodin odstraňuje stejný denní úkol jako při importu webových stránek.
- Import web stránek ze ZIP archivu vyhledává a vytváří podsložky v doméně zvolené složky. Při stejné cestě na dvou doménách aktualizuje stránky pouze v cílové doméně (#435).
- Při importu ze ZIP archivu si první stránka v prázdné složce zachová svůj název. Pokud za ní následuje stránka s názvem složky, import uloží obě stránky (#435).
- Import web stránek ze ZIP archivu vytvoří vybrané bannery v cílové doméně. Pokud se banner nepodaří uložit, dialog zobrazí jeho skupinu a název (#435).
- Klasický formulář bez příloh lze odeslat i při nedostupném nastavení limitů souborů (#434).
- Průzkumník souborů při otevření nebo uložení vlastností souboru ve složce bez práva zápisu přesměruje uživatele na stránku 403 (#434).
- Vícekrokové formuláře - po dočasném překročení limitu odeslání může návštěvník zopakovat poslední krok iu formuláře s ověřením e-mailu. Limit nově platí i pro procesory s vlastním ukládáním. Povolený pokus se do limitu započte i tehdy, když následná validace posledního kroku najde chybu (#434).
- Editor stránek - po přepnutí z Page Buildera do HTML editoru se čísla řádků zobrazují v samostatném šedém sloupci a nepřekrývají HTML kód.
- Sémantické vyhledávání - plánovaná indexace Markdown bez parametrů zpracuje všechny složky z `ragMarkdownFolders` i v režimu MultiWeb/cloud s jedinou doménou.
- Sémantické vyhledávání - hledané výrazy z Markdown dokumentace se zobrazují ve statistice Vyhledávače pod názvem WebJET.
- Opraveno načtení dat zařízení na Microsoft SQL Serveru, které při přihlášení způsobovalo chybu `Device history is temporarily unavailable`. Časy ověření zařízení i vytvoření a použití přístupových klíčů (passkeys) se ukládají v UTC s přesností na milisekundy. Ověřovací odkazy a kódy tak vyprší ve správném okamžiku i při změně z letního času na zimní (#431).
- Zlepšili jsme zápis statistik v clusteru. Při `deadlock` v MariaDB WebJET odloží dotčený záznam na další běh a pokračuje v zápisu ostatních. I při opožděném zápisu započte návštěvu SEO robota, zobrazení banneru či kliknutí na banner a zachová čas poslední aktivity.

### Bezpečnost

- **Spojování skriptů a přímé volání JSP** – pokud používáte vlastní JSP soubory, zkontrolujte po aktualizaci, jak je načítáte. Vykřičník na konci cesty označuje přesnou shodu.
  - **Spojování přes `/components/_common/combine.jsp`** – z `combineEnabledJspsSystem` jsme odstranili složku `/components/gallery/` a obecné pravidlo `%jscript.jsp`. Výchozí seznam nyní obsahuje pouze `/components/_common/javascript/page_functions.js.jsp!` a `/components/basket/jscript.jsp!`. Vlastní skripty povolte v `combineEnabledJsps`, například `/components/gallery/moj-skript.js.jsp!`. Nastavení `combineEnabledPathsSystem` a spojování statických souborů JS a CSS zůstávají beze změny.
  - **Přímé načtení** – pokud jste pro přímé volání vlastního JSP využívali některou ze změněných výjimek v `componentsDirectCallExceptionsSystem`, přidejte přesnou cestu k souboru do `componentsDirectCallExceptions`, například `/components/mojprojekt/upload.jsp!`. Více silnic oddělte čárkou.
    - Po aktualizaci otestujte funkce webu bez přihlášení do administrace. V části **Audit → Vyhledávání** vyberte typ `XSS` a do filtru **Popis** zadejte `Direct component call, path=`. V záznamech naleznete cesty k zablokovaným souborům. Povolte pouze ty, které má web volat přímo.
    - Pravidlo `%jscript.jsp` jsme nahradili přesnou cestou `/components/basket/jscript.jsp!` a odstranili jsme `%jscripts.jsp`.
    - Pravidlo `%.js.jsp` jsme nahradili třemi přesnými cestami `/components/_common/javascript/page_functions.js.jsp!`, `/components/_common/javascript/ajax_form_send.js.jsp!` a `/components/_common/javascript/password_strenght.js.jsp!`.
    - Pravidlo `%json` jsme nahradili přesnou cestou `/components/news/news-json.jsp!`. K načtení [exportu dat](redactor/apps/export/README.md) ve formátu JSON používejte URL adresu nastavenou v aplikaci Export dat, například `/export-dat/json/`.
    - Pravidlo `%ajax` jsme nahradili 14 přesnými cestami. Pro přímé volání vlastního JSP již nestačí, aby název souboru nebo složky obsahoval `ajax`. Do `componentsDirectCallExceptions` přidejte přesnou cestu, například `/components/mojprojekt/ajax/zoznam.jsp!`. Funkce `isReCaptchaValid()` před odesláním formuláře kontroluje pouze přítomnost odpovědi. Jednorázovou odpověď reCAPTCHA ověří server při odeslání formuláře.
    - Dalších 29 pravidel jsme omezili na konkrétní soubory. Například `%/upload.jsp` jsme nahradili cestou `/components/_common/upload/upload.jsp!` a `%new.jsp` cestou `/components/forum/new.jsp!`. Výjimka pro složku `/components/_common/wysiwyg/` se nyní vztahuje pouze na `empty.jsp` a `wysiwyg.jsp`.
    - Odstranili jsme také 16 výjimek pro soubory, které již standardní WebJET CMS neobsahuje, například `%/detail.jsp`, `%import.jsp`, `%/send_card.jsp`, `%videoplayer.jsp` a `/components/zmluvy/`.
    - Odstranili jsme poslední dvě výjimky bez přesné shody. Všech 53 cest v `componentsDirectCallExceptionsSystem` nyní končí vykřičníkem.
      - [Otázky a odpovědi](redactor/apps/qa/README.md) – pro `/components/qa/admin_answer.jsp` jsme zrušili i výjimku v `xsrfUrlExceptionSystem` a zvláštní povolení přístupu bez přihlášení do administrace. Výchozí odkazy v e-mailech a ve výsledcích vyhledávání GDPR otevírají otázku přes `/apps/qa/admin/?id=…` bez parametru `hash`. Odkaz v e-mailu zachová i cestu nasazení WebJETu, například `/site`. Pokud WebJET neumí určit důvěryhodnou adresu administrace, uvede cestu jako text. Pokud máte v `sk.iway.iwcm.qa.AddAction.sendAdminMail.url` nastavenou starou JSP stránku, změňte hodnotu na `/apps/qa/admin/`. Vlastní stránky k zodpovězení nadále dostávají parametr `hash`.
      - [Kalendář událostí](redactor/apps/calendar/non-approved-events/README.md) – odkazy na schválení a smazání přes `/components/cloud/calendar/potvrd_akciu_verejnost.jsp` jsme nahradili odkazem na **Neschválené události** v administraci. Veřejný formulář přijme pouze typ události z aktuální domény. Pokud používáte veřejný formulář, nastavte [schvalovatele pro každý typ události](redactor/apps/calendar/calendar-types/README.md#schvalování) v příslušné doméně. WebJET ignoruje parametry formuláře `domain` a `approverMail`. Bez schvalovatele zůstane událost čekat na schválení a e-mail se neodešle.
- [Novinky](custom-apps/news/README.md#novinky-ve-formátu-json) – `/components/news/news-json.jsp` vrací pouze JSON a ignoruje parametr `callback`. Ve vlastních JSP nahraďte zastaralé volání `Tools.printJSON(out, json, callback)` voláním `JsonTools.printJSON(out, json)`. Původní metody v `Tools` zůstávají dostupné. Při neplatném názvu funkce vrátí i verze s parametrem `callback` čistý JSON.
- Bez [důvěryhodné domény administrace](sysadmin/pentests/README.md#pravidla-hesel) WebJET neodešle e-mail o přihlášení z nového zařízení ani kód pro jeho potvrzení nebo odblokování. To platí i pro vlastní metodu `sendPasswordMethod`. Na chybějící doménu WebJET upozorní správce na úvodní stránce administrace (#480).
- Synchronizace souborů používá společné neveřejné úložiště `syncExportStorageDir` místo `importArchivePath`, `exportArchivePath` a `rollbackArchivePath`. Náhled i potvrzení importu jsou dostupné pouze na doméně, na které jste archiv nahráli. Naplánovaná úloha odstraňuje exporty a nedokončené importy starší 24 hodin. Zálohy na obnovu uchovává bez časového omezení. Při aktualizaci [přeneste starší zálohy](redactor/files/fbrowser/README.md#karta-export-import) a zkontrolujte [bezpečné nastavení úložiště](redactor/webpages/import-export.md#bezpečné-nastavení-úložiště) (#474).
- Instalace `cloud` s nastaveným `cloudStaticFilesDir` nyní ukládá [dočasné soubory](sysadmin/pentests/README.md#dočasné-soubory-a-přílohy-formulářů) z `/WEB-INF/tmp/` do externího adresáře každé domény. Před aktualizací dokončete rozpracovaná nahrávání a ověřte práva zápisu do externího úložiště (#470).
- Při [aktivaci instalátoru](install/setup/README.md#aktivace-režimu-setup) WebJET zkontroluje délku tokenu `WEBJET_SETUP_TOKEN`. Pokud token přesáhne 72 bajtů v kódování UTF-8, chybová zpráva uvede název nastavení i povolený limit (#459).
- **Proxy** – před aktualizací zkontrolujte [mapování adresářů](redactor/apps/proxy/README.md#kontrola-mapování-před-aktualizací) typu `ProxyByHttpClient4` i `ProxyByHttpClient`. Koncový lomítko uveďte na obou cestách nebo jej na obou vynechejte. WebJET stávající záznamy automaticky neupraví. Při mapování `/local/` → `/remote` skončí požadavek na `/local/item` chybou HTTP 400 (#459).
- Jádro WebJET CMS můžete ručně zkontrolovat akcí CodeQL na GitHube nebo na macOS skriptem `./ant/codeql.sh`. Skript uloží výsledky do `build/codeql/` a otevře lokální HTML report v prohlížeči. [Spuštění analýzy a přístup k výsledkům](developer/backend/security.md#statická-bezpečnostní-analýza-zdrojového-kódu-sast)
- Při přihlášení přes OAuth2 se podrobnosti o účtu a synchronizaci skupin zapisují na úrovni `DEBUG`. Účet se v diagnostice iv auditu označuje přihlašovacím jménem. [Logování OAuth2](install/oauth2/oauth2.md#logování)
- Audit při změně konfigurační proměnné vynechá původní hodnotu, pokud byla šifrována nebo pokud správce šifruje novou hodnotu. Platí to i při vypnutí šifrování. [Citlivé údaje v auditu](sysadmin/audit/README.md#citlivé-údaje-v-audite)
- Parametry `_logLevel`, `_writePerfStat` a `_disableCache` vyžadují povolenou IP adresu a důvěryhodnou hlavičku `Referer` při zapnuté kontrole `xsrfReferers`. [Použití parametrů ladění](sysadmin/pentests/README.md#ladící-url-parametry) (#445).
- Kalendář událostí - vypnutí modulu `cmp_calendar` vypne i jeho veřejné REST služby. Číselník `/rest/v1/events-calendar/types` při zapnutém modulu vrací pouze ID a název typů dostupných na dané doméně (#444).
- Parametr `v` v adresách CSS a JavaScript souborů používá devítimístnou číselnou verzi. Restart serveru nebo vymazání cache obnoví verzi bez zveřejnění času startu (#444).
- Ladicí URL parametry jsou ve výchozím nastavení vypnuty. Pro jejich použití povolte zdrojovou IP adresu pracoviště v nové proměnné `serverDebugEnableIPs`. Přístup k monitorovacím stránkám nadále řídí `serverMonitoringEnableIPs`. [Přehled parametrů](sysadmin/pentests/README.md#ladící-url-parametry) (#444).
- Formulář pro obnovu hesla v administraci odesílá žádost přes POST. Pro známý i neznámý účet zobrazí stejné potvrzení i při nastavení `formLoginProtect=false` (#442).
- K vytvoření, úpravě i smazání rezervačního objektu přes původní formulář potřebuje správce právo na aplikaci **Rezervace** (`cmp_reservation`) (#442).
- Schvalovací odkazy z původního rezervačního formuláře otevírají konkrétní rezervaci v administraci. O schválení nebo zamítnutí rozhodne přihlášený schvalovatel. Platí to i pro již odeslané odkazy. [Schvalování rezervací](redactor/apps/reservation/reservations/README.md#nutné-schválení) (#442).
- Diskusní fórum i nástěnka diskusí zobrazují jméno autora příspěvku bez odkazu na jeho e-mailovou adresu. Změna se vztahuje i na již zveřejněné příspěvky (#442).
- Ze starého veřejného seznamu rezervací jsme odstranili možnost smazat rezervaci. Správce může rezervace smazat v administraci. Přihlášený uživatel může vlastní rezervaci zrušit v aplikaci [Moje rezervace](redactor/apps/reservation/my-reservations-app/README.md#smazání-rezervace) (#442).
- Správce rezervací může upravit rezervaci pouze v doméně, které patří. WebJET při přihlášení, obnově hesla a zobrazení osobních rezervací ve výchozím nastavení generuje výstup pro každého návštěvníka i při nastaveném `cacheMinutes`. U vlastních JSP kontroluje výjimky z vyrovnávací paměti i podle souboru vybraného pro instalaci, šablonu a jazyk (#442).
- Otázky a odpovědi při odpovědi nebo smazání přes e-mailový odkaz ověřují kód konkrétní otázky. Odpověď se odesílá na adresu uloženou při otázce (#443).
- WebJET při kontrole přístupu a nastavování HTTP hlaviček používá normalizovanou cestu z URL. Při stahování souborů s diakritikou v názvu ověřuje přístupová práva složky i indexovaného dokumentu před odesláním souboru (#441).
- Nastavení `multiDomainAdminHost` se kontroluje i při odeslání přihlašovacího formuláře administrace a při přípravě přihlášení přes OAuth2 (#441).
- Parametr `doShowdocAction` ve výchozím nastavení povoluje pouze cestu `/usrlogon.do` k veřejnému přihlášení. Další cesty můžete povolit v konfigurační proměnné `doShowdocActionAllowedPaths` (#475).
- Otázky a odpovědi, Anketa, klasické formuláře a návrat po vypnutí antispamové ochrany ve výchozím nastavení povolují pouze lokální cesty. Pro přesměrování na jiný web přidejte jeho doménu do nastavení `allowedExternalHosts`. Pro sledované odkazy z hromadného e-mailu musí být zároveň zapnuto `replaceExternalLinks`. [Nastavení povolených domén](install/config/README.md#povolené-domény-pro-přesměrování) (#440).
- Opravili jsme chybu při přihlašování přes OAuth2, která umožňovala převzít účet pomocí neověřené e-mailové adresy. Při přihlášení administrátora WebJET kontroluje i povoleného poskytovatele a vyžaduje nastavené dvoustupňové ověření. [Bezpečnostní pravidla přihlašování přes OAuth2](install/oauth2/oauth2.md#omezení-oauth2-procesů) (#439).
- Účty se zapnutým nebo povinným dvoustupňovým ověřováním se přes HTTP Basic, `x-auth-token`, `doFilterLogon` ani `wjlogontoken` nepřihlásí. [Možnosti přihlášení](redactor/admin/logon.md#dvoustupňové-ověřování) (#438).
- Veřejné REST služby i monitorování serveru porovnávají celé IP adresy přesně. Pokud lokální integrace využívala výchozí povolení pro `127.0.0.1`, při aktualizaci povolte tuto adresu na příslušném REST kontroléru. [Nastavení REST služeb](custom-apps/spring/public-services.md) · [Vzdálené monitorování](sysadmin/monitoring/README.md#vzdálené-monitorování-běhu-serveru) (#438).
- Headless API kontroluje práva při čtení stránek, v navigaci a při `adminCheckUserGroups=true` i v náhledu. Zveřejněnou přihlašovací stránku zpřístupní i nepřihlášenému návštěvníkovi chráněného webu. Databázové vyhledávání vynechá nepřístupné stránky. [Headless REST služby](frontend/headless/services.md) · [Práva při vyhledávání](redactor/apps/search/README.md#nastavení-typu-vyhledávání) (#438).
- Průzkumník souborů vyžaduje oprávnění **Indexování souborů** pro ruční spuštění indexování i pro změnu nastavení indexování složky. Uživatel bez tohoto oprávnění může uložit ostatní vlastnosti složky a původní nastavení indexování se zachová (#437).
- Administrace při spojování JavaScript a CSS souborů přijímá pouze pojmenované sady. Diagnostiku paměti JVM může zobrazit správce s oprávněním **Ovládací panely - Monitorování serveru**. Stránka klonování ověřuje oprávnění ke klonování struktury již při otevření (#437).
- WebJET ukládá exportní ZIP soubory, rozbalené importy stránek a údaje pro vrácení synchronizace do adresáře nastaveného v `syncExportStorageDir`. Importní dialog používá v odkazu UUID. ZIP si může opakovaně stáhnout administrátor s právem na synchronizaci a přístupem k exportované složce. Naplánovaná úloha `AiTempFileRemover` odstraňuje hotové ZIP soubory i rozbalené importy starší 24 hodin. Při aktualizaci [přesuňte starší zálohy](redactor/webpages/import-export.md#Úložiště-exportů-a-obnovy) (#435).
- Při stahování chráněného souboru i zobrazení jeho náhledu se přístupová práva ověřují podle dekódované cesty k souboru. Kontrola platí i pro přímé odkazy s doménovým aliasem. Po přihlášení se zachová původní odkaz (#435).
- Při otevření odkazu jako `/files//cennik%2Epdf` se provede přesměrování na `/files/cennik.pdf`. Při POST s takovou cestou WebJET vrátí chybu 403, je třeba použít standardní znaky v URL adrese (#435).
- Režim **Žádná** umožňuje vlastní úpravy bez schválení. Ke čtení historie a rušení plánovaných změn mimo editovatelné složky potřebuje uživatel oprávnění **Schválení** nebo **Schválení - druhá úroveň** (#434).
- Grafy nejnavštěvovanějších stránek a SEO robotů zobrazují údaje ze stejných složek jako příslušné tabulky. Při přesunuté stránce se do denní návštěvnosti započítají pouze zobrazení zaznamenaná v povolených složkách (#434).
- Průzkumník souborů při mazání složky ověří právo zápisu do každé jeho podsložky i na databázovém úložišti. Pokud uživateli některé právo chybí, celá složka zůstane zachována (#434).
- Opravili jsme chybu, která při importu stránek, konfigurace nebo archivu souborů umožňovala spustit na serveru kód z upraveného XML. Limit velikosti jednoho XML souboru po rozbalení (`xmlImportMaxSizeMB`, ve výchozím nastavení 64 MiB) platí i při stahování seznamů verzí a modulů (#432).
- Klasické formuláře (FormMail) - návratové přesměrování se řídí výhradně nastaveními formuláře v administraci. Historické parametry `forward`, `forwardFail` a `forwardType` odeslané v URL nebo HTML formuláři se ignorují i ​​při AJAX odeslání. Před aktualizací přeneste jejich hodnoty do polí **Přesměrování po vyplnění**, **Přesměrování po chybě** a **Způsob přesměrování**. Prázdné nastavení již nepoužije hodnotu z odeslaného formuláře.

### Výkon

- Při importu web stránek ze ZIP archivu se úplná obnova cache složek a stránek provede na konci importu. Opakované požadavky na tutéž obnovu dostanou ostatní uzly clusteru pouze jednou (#435).

### Pro programátora

- Aktualizovali jsme Apache Commons Lang z 3.19.0 na 3.22.0, ClassGraph ze 4.8.179 na 4.8.201 a Guava z 33.7.2-jre na 33.8.0-jre.
- Apache Velocity Engine jsme aktualizovali z 2.4.1 na 2.5. Ve vlastních šablonách Novinek ověřte zejména použití klíče `size` v mapách. [Velocity 2.5](https://velocity.apache.org/engine/2.5/upgrading.html) upřednostňuje metodu `Map.size()`.
- Aktualizovali jsme Bouncy Castle `bcprov-jdk18on` z 1.86 na 1.87, Jackson 2 z 2.22.4 na 2.23.1 a Jackson 3 z 3.2.4 na 3.3.1.
- JAXB a nástroj XJC jsme aktualizovali z 4.0.5 na 4.0.10 včetně knihovny XSOM. Pokud vlastní rozšíření používají XML s deklarací `DOCTYPE` nebo externí schémata, ověřte jejich zpracování podle [změn v JAXB 4.0.10](https://github.com/eclipse-ee4j/jaxb-ri/releases/tag/4.0.10-RI).
- Výjimku v Dependency Check pro `CVE-2026-47842` jsme omezili na používanou verzi `spring-security-crypto` 7.1.4. [Spring uvádí opravu od verze 7.1.1](https://spring.io/security/cve-2026-47842/).
- Sestavení administrace používá `@tabler/icons-webfont` 3.49.0 místo 3.44.0. Z jeho závislostí vypadly `svgtofont`, `cross-spawn` 7.0.6 a `tar` 7.5.21.
- Aktualizovali jsme `webjet-ai` a `webjet-ai-local` z verze 2.2.1 na 2.2.2. [Lokální modely](redactor/ai/settings/README.md) používají DJL 0.39.0 místo 0.36.0. Pokud si `webjet-ai-local` přidáváte do projektu samostatně, aktualizujte jej na stejnou verzi jako `webjet-ai`.
- Dependency Check u knihovn `webjet-ai` a `webjet-ai-local` ve verzi 2.2.2 vynechává falešný nález `CVE-2022-37830`. Týká se editoru médií WebJET CMS, který tyto knihovny neobsahují.
- Pro `ai.djl:api` 0.39.0 jsme přidali výjimku v Dependency Check pro `CVE-2026-129266`. [AWS potvrzuje opravu v této verzi](https://aws.amazon.com/security/security-bulletins/2026-183-aws/).
- [Automatizované testy](developer/testing/README.md#jako-najít-zaseknutý-scénář) v CI vypisují název scénáře a při pomalých krocích i soubor a řádek volání. Časové limity chrání běh testů před zaseknutím.
- Vícekrokové formuláře – opravili jsme zpracování možností z číselníku, jejichž název obsahuje dvojtečku. Například při názvu `09:00` a hodnotě `AM` se odesílá `AM` místo `00:AM`. Oprava mění odesílanou hodnotu i ve vlastních šablonách možností, které používají `${value}` bez `${value-label}`. Na kartě [Vazby](redactor/apps/multistep-form/README.md#vazby) naleznete pole, jejichž zobrazení nebo povinnost závisí na tomto výběru. Pokud podmínka obsahuje původní hodnotu, v poli **Srovnávaná hodnota** znovu vyberte možnost nebo upravte text a změnu uložte (#460).
- Veřejné REST služby při chybě vracejí JSON s poli `code`, `message` a `correlationId`. Podle identifikátoru naleznete podrobnosti chyby v aplikačním logu. Při aktualizaci upravte integrace, které při chybě očekávaly prázdné tělo, pole navigace nebo samotnou hodnotu `-1` při výpočtu ceny rezervace. Stavové kódy HTTP se zachovávají. [Chybové odpovědi veřejného REST API](custom-apps/spring/public-services.md#chybové-odpovědi-veřejného-rest-api)
- Veřejné REST služby jádra používají cestu `/rest/v1/`, headless služby používají `/rest/v1/headless/`. Při aktualizaci zkontrolujte pravidla reverzního proxy a CORS pro služby, které voláte. [Verzování veřejného REST API](custom-apps/spring/public-services.md#verzování-veřejného-rest-api)
- V dokumentaci REST služeb přibyl [příklad čtení odeslaných formulářů přes API klíč](custom-apps/spring/api-auth.md#čtení-odeslaných-formulářů).
- Pokud vlastní rozšíření používalo metody `ReservationManager.acceptReservation`, `getHashValue` nebo `sendApprovalStatusChangedEmail`, nahraďte toto volání odkazem na `ReservationService.getAdminReservationPath(id)`. Vrátí cestu k rezervaci v administraci, kde schvalovatel rozhodne a WebJET odešle výsledek žadateli (#442).
- **Otázky a odpovědi** – při aktualizaci na `2026.0-SNAPSHOT` upravte vlastní formuláře modulu (#443).
  - **Zadání otázky.** Ve vlastní kopii `qa-ask.jsp` nahraďte skrytá pole `groupName` a `toEmail` polem `qaForm`. Jeho hodnotu získáte voláním `QADB.registerQuestionForm(request, groupName, toEmail)` při vykreslení formuláře. Skupinu a adresu příjemce WebJET při odeslání načte z relace návštěvníka. Po vypršení relace je třeba stránku s formulářem znovu načíst. Pokud chcete dostávat oznámení o nových otázkách, vyplňte **Email pro zasílání otázek** i ve formulářích, které dosud používaly výchozí adresu `webform@` na vaší doméně. Při prázdné hodnotě se otázka uloží bez odeslání oznámení.
  - **Odpověď nebo smazání přes e-mailový odkaz.** Vlastní formulář musí odeslat požadavek metodou `POST` s identifikátorem otázky v poli `qaId` a kódem z odkazu v poli `hash`.
- Audit - opravena chyba stejné hodnoty auditního záznamu pro mazání a uzavření příspěvku v diskusi `FORUM_DELETE` s hodnotou `862` (#449).
- Ve vlastních rozšířeních nahraďte volání `SyncDirAction.checkXmlForAttack()` a `XMLDecoder` typovaným čtením. Konfigurační export načtete přes `ExportXmlReader.readList(input, ConfDetails.class)`. Povolené typy určuje čtečka a nastavení `XMLDecoderAllowedClasses` již nemá účinek (#432).
- Opravili jsme zobrazení formuláře pro rezervaci času a seznamu objednávek. Po aktualizaci na **Thymeleaf** `3.1.7.RELEASE` se tyto komponenty přestaly zobrazovat, protože jejich šablony vkládaly textovou hodnotu z modelu přímo do atributu `onclick`.

  Pokud se ve vlastní aplikaci při vykreslení šablony objeví chyba `Only variable expressions returning numbers or booleans are allowed in this context`, zkontrolujte výrazy v `th:onclick` i v `th:attr="onclick=…"`. Textovou hodnotu uložte do atributu `data-*` av obsluze kliknutí ji přečtěte přes `this.dataset`. Pokud je hodnota již v atributu `id`, stačí použít `this.id`.

  ```html
  <button type="button" th:attr="data-slot-id=${tableCell.id}" onclick="selectCell(this.dataset.slotId)">
      Vybrať čas
  </button>
  ```

- Audit - nastavením `auditMaxChangeLength=0` lze zaznamenat celé změněné hodnoty polí. Pro celý vstup a odpověď AI použijte `ai_auditMaxLength=2147483647`. U `ai_auditMaxLength=0` se nadále evidují pouze údaje o úspěšném volání a spotřebě tokenů. Limit popisu při zápisu do databáze určuje nová proměnná `adminlogDescriptionMaxLength` (výchozí `60000`). [Nastavení auditu instrukcí a odpovědí](redactor/ai/settings/README.md#audit-instrukcí-a-odpovědí) (#452).
- AI asistenti - po zapnutí `ai_auditFinalPrompt` najdete v auditu konkrétního serverového volání i instrukce po dosazení maker. [Jak dohledat prompt pro konkrétní odpověď](redactor/ai/settings/README.md#jak-dohledat-prompt-pro-konkrétní-odpověď)
- AI asistenti - nastavením `ai_blockPromptInjection=true` můžete zastavit požadavek s rozpoznaným pokusem o prompt injection ještě před odesláním do OpenAI, Gemini nebo OpenRouter. Ve výchozím nastavení WebJET detekci zaznamená a požadavek odešle. [Ochrana proti zneužití AI](redactor/ai/settings/README.md#ochrana-proti-zneužití-ai)

![meme](_media/meme/2026-53.jpg ":no-zoom")

## 2026.40

> WebJET CMS 2026.40 přináší [**novou verzi PageBuildera**](#webové-stránky) s panelem Struktura, přehlednější knihovnou bloků a kopírováním bloků mezi stránkami. [**Plánované publikování stránek i se soubory**](#webové-stránky) umožňuje připravit budoucí obsah s obrázky a dokumenty, které zůstanou chráněny až do termínu zveřejnění. Funkci zapíná správce.
>
> [**Vícekrokové formuláře**](#formuláře) získaly vylepšené nastavování podmínek zobrazení a povinnosti polí, návrat na předchozí krok se zachováním vyplněných údajů, kopírování polí mezi formuláři a propojení výběrových polí na číselníky.
>
> [**Novou úvodní obrazovku**](#úvodní-obrazovka) si přizpůsobíte výběrem widgetů, jejich velikostí a pořadím. Potřebné údaje tak máte na jednom místě. [**Rychlé vyhledávání**](#úvodní-obrazovka) dostupné v celé administraci přes Ctrl+K / ⌘K pomůže najít stránky, soubory i nastavení.
>
> [**Sémantické vyhledávání**](#sémantické-vyhledávání) umožňuje návštěvníkům najít stránky podle významu otázky a volitelně zobrazit AI odpověď sestavenou z obsahu webu. Nový [**headless režim**](#headless-režim) zpřístupňuje obsah stránek, navigaci, novinky a výsledky vyhledávání přes REST API pro webové aplikace s vlastním frontendem.

!>**Před aktualizací:** Prostudujte si [průlomové změny](#průlomové-změny) a požadavky na úpravu prostředí, konfigurace či vlastních rozšíření.

### Úvodní obrazovka

- [Úvodní obrazovku](redactor/admin/welcome.md) jsme předělali na widgetový systém, abyste měli údaje potřebné při práci na jednom místě bez procházení jednotlivých částí administrace. Sami si vyberete widgety a nastavíte zobrazované údaje, velikost a pořadí podle svých potřeb (#58806).

<div class="video-container">
    <iframe width="790" height="444" src="https://www.youtube.com/embed/X2GNFn8IpCI" title="YouTube video player" frameborder="0" allow="accelerometer; autoplay; clipboard-write; encrypted-media; gyroscope; picture-in-picture" allowfullscreen></iframe>
</div>

- [Rychlé vyhledávání](redactor/admin/search/README.md) je dostupné z hlavičky celé administrace tlačítkem **Hledat…** nebo zkratkou **Ctrl+K / ⌘K**. Nabízí návrhy stránek podle názvu a URL, výsledky z obsahu stránek, souborů, uživatelů, textových klíčů a položek menu. Vybraný výraz můžete přenést do příslušné sekce s dalšími filtry (#348).

![](redactor/admin/search/quick-search.png)

- Nová karta [AI Čet](redactor/admin/search/README.md#ai-čet) v rychlém vyhledávání umožňuje rozhovor s AI asistentem. Podporuje výběr asistenta, průběžné zobrazování a zastavení odpovědí, Markdown s tabulkami a kopírování textu. Při ukládaných rozhovorech OpenAI a Gemini můžete přidávat obrázky a dokumenty přetažením kamkoli do plochy četu, vyhledávat v historii a stahovat přílohy z panelu **Soubory v četě**. Historie a přílohy jsou dostupné pouze vlastníkovi rozhovoru v příslušné doméně. Přepínání asistentů zachová rozepsané zprávy i neodeslané přílohy; okno můžete zvětšit nebo maximalizovat. Lupa v hlavičce historie zobrazí vyhledávání rozhovorů; přílohy přidáte ikonou plus. Slovenské rozhraní a dokumentace používají označení „čet“ (#386).

![](redactor/ai/chat/chat-history.png)

- Panel [Co je nového](redactor/admin/welcome.md#Co-je-nové) doplňuje novinky nainstalované verze o videa a příspěvky z YouTube a Facebooku WebJET CMS. Štítek **Nové** se po rozbalení panelu skryje a znovu upozorní na nový obsah (#358).

### Přihlašování a ochrana účtu

- [Uživatelské menu v hlavičce](redactor/admin/README.md#uživatelské-menu) zobrazuje údaje účtu, počet aktivních relací a stav dvoustupňového ověřování. Položka **Aktivní přihlášení** otevře správu vlastních přihlášení z kterékoliv stránky administrace. Dokumentace obsahuje aktuální screenshot a popis všech položek menu (#351).

- WebJET CMS nově [eviduje prohlížeče, ze kterých se přihlašujete](redactor/admin/logon.md#přihlášení-z-nového-zařízení). Přihlášení z nového prohlížeče zobrazí upozornění na úvodní obrazovce a odešle email, abyste mohli rozpoznat cizí přihlášení do svého účtu. Vlastní zařízení potvrdíte emailovým odkazem nebo jednorázovým kódem přes **Byl jsem to já** (#340).

![Přehled zařízení účtu na kartě Moje zařízení](redactor/admin/device-my-devices.png)

- Pokud přihlášení neznáte, můžete [zablokovat zařízení a ukončit jeho aktivní přihlášení](redactor/admin/welcome.md#pokud-přihlášení- neznáte). Při dalším přihlášení ze zablokovaného prohlížeče se po zadání správného jména a hesla zobrazí **Ověření zablokovaného zařízení**. Pro odblokování a vstup do administrace je třeba zadat šestimístný kód z emailu účtu; při zapnutém 2FA se toto ověření provede až po kódu z autentifikační aplikace. Podrobný postup je uveden v [návodu k přihlášení](redactor/admin/logon.md#ověření-zablokovaného-zařízení) (#340).

![Ověření zablokovaného zařízení před vstupem do administrace](redactor/admin/logon-device-verification.png)

<div class="video-container">
    <iframe width="790" height="444" src="https://www.youtube.com/embed/GgSgLLz7Nus" title="Neznáme prihlásenie do WebJET CMS? Ako skontrolovať a zabezpečiť účet" frameborder="0" allow="accelerometer; autoplay; clipboard-write; encrypted-media; gyroscope; picture-in-picture" allowfullscreen></iframe>
</div>

- Specifická přihlášení přes `doFilterLogon` a `wjlogontoken` odmítnou zablokovaný prohlížeč bez emailové výzvy. K odblokování je třeba použít běžný přihlašovací formulář ve stejném prohlížeči (#340).

Sledování zařízení lze vypnout nastavením konfigurační proměnné `adminNewDeviceDetectionEnabled` na false. Při přihlášení se také zjišťuje [přibližná poloha](admin/setup/configuration/dashboard.md#orientační-poloha-přihlášení) podle IP adresy, vypnout se dá nastavením `adminLoginLocationApiKey` na hodnotu `DISABLED`.

### Webové stránky

- Statistika - obnovena [Mapa kliknutí](redactor/apps/stat/heat-map.md) s podporou různých šířek okna, pevných kontejnerů a náhledem historických verzí stránky. Měření se zapíná v šabloně nebo skupině šablon a respektuje souhlas se statistickými cookies (#318).
- Editor stránek - nová nabídka [Styly](redactor/webpages/working-in-editor/README.md#práce-se-styly-a-formátování-textu). Zobrazuje aktivní styly s možností jejich odebrání a umožňuje vybrat upravovaný odstavec, sloupec či celou sekci. Pro správnou funkčnost je třeba mít správně nastavené [CSS selektory](frontend/page-builder/blocks.md#selektory-struktury) a vytvořené [doplňkové komentáře](frontend/examples/template-bare/README.md#vyhledávání-a-skupiny-stylů) v CSS soubor (#356).

<div class="video-container">
    <iframe width="790" height="444" src="https://www.youtube.com/embed/IomtyBHpx64" title="YouTube video player" frameborder="0" allow="accelerometer; autoplay; clipboard-write; encrypted-media; gyroscope; picture-in-picture" allowfullscreen></iframe>
</div>

- Koš webových stránek - přidáno [automatické mazání starých stránek a složek](redactor/apps/gdpr/data-deleting.md) z koše podle nastaveného retenčního období. Přidána možnost mazání stránek a složek v koši i v sekci [Mazání dat](sysadmin/data-deleting/README.md) podle zvoleného rozsahu dat. Sjednocená logika výpočtu počtu a mazání, opraveno trvalé odstranění složky koše a prázdných složek (#271).

![](sysadmin/data-deleting/database-delete.png)

- Přesměrování - přesměrování vytvořená uživatelem jsou odlišena od automatických (označeno šedým pozadím) a lze je samostatně [filtrovat v seznamu přesměrování](redactor/webpages/redirects/README.md#automatické-a-uživatelem-vytvořené-přesměrování) (#58625).

![](redactor/webpages/redirects/redirect-path.png)

- SEO - přidáno samostatné nastavení **Následujení odkazů vyhledávači** s možnostmi **Podle nastavení Procházet**, **Povolit následování odkazů** (`follow`) a **Zakázat následování odkazů** (`nofollow`). HTTP hlavička `X-Robots-Tag` a Ninja `${ninja.page.robots}` používají stejnou logiku: při indexování bez omezení vrátí `all`, jinak kombinaci direktiv `noindex` a `nofollow` podle nastavení stránky. Více v [dokumentaci Ninja](frontend/ninja-starter-kit/ninja-jv/page/README.md#nastavení-indexování-string) (#OSK563).
- SEO - v [skupinách šablon](frontend/templates/template-groups.md#karta-seo) lze nastavit výchozí SEO popis, obrázek a alternativní text obrázku. Objekt Ninja `Page` je použije, pokud stránka nemá zadané vlastní hodnoty; přibyla také hodnota `${ninja.page.seoImageAlt}` pro `og:image:alt` (#OSK593).

![](frontend/templates/temps-groups-edit-seo.png)

- Ninja - doplněno [generování rozměrů](frontend/ninja-starter-kit/ninja-bp/README.md) SEO obrázku `og:image:width` a `og:image:height` (#OSK563).
- Šablony - přidána možnost nastavit přesun `<style>` a `<link rel="stylesheet">` značek z těla stránky do `<head>` přes [volbu v šabloně](frontend/templates/templates.md) s podporou globální konfigurační proměnné `showDocMoveStyleToHead`. Bloky v IE podmínkách, `noscript` a `script` zůstávají na místě (#231).

![](frontend/templates/templates-edit-advanced.png)

- V dialogu vkládání obrázků přidána karta **Miniatura** pro nastavení parametrů [generování zmenšených obrázků](redactor/webpages/working-in-editor/README.md#karta-miniatura) `thumbnail`. Podporován je volný režim nastavení rozměrů, ale také režim [přesně definovaných rozměrů](frontend/thumb-servlet/README.md#omezení) výběrem z možností (#58317,#58758).
- Výběr rozměru zobrazuje název režimu i číslo `ip`. Režimy `learn/check/allow` nabízejí i vlastní rozměr, `strict` vyžaduje povolenou kombinaci au `deny` je karta skrytá. Existující nepovolená miniatura se v režimu `strict` označí a vyžaduje výběr náhrady (#353).

![](redactor/webpages/working-in-editor/image_dialog-thumb.png)

- V dialogu vkládání odkazu přidána karta [Manažer dokumentů](redactor/files/file-archive/README.md) pro snadné vkládání odkazů na soubory v manažerovi dokumentů, nahrávání nových souborů a jejich správu. Více se dozvíte v části [Odkazy na soubory a nahrávání souborů](redactor/webpages/working-in-editor/README.md#odkazy-na-soubory-a-nahrávání-souborů) (#58593).

![](redactor/webpages/working-in-editor/link_dialog-file-archive.png)

- Soubory Manažera dokumentů ve složce `/files/archiv` jsou v dialozích vkládání odkazu a obrázku dostupné pouze pro zobrazení a výběr. Nahrávání, přejmenování, mazání a ostatní úpravy lze provést pouze přes [Manažer dokumentů](redactor/files/file-archive/README.md) (#298,#313,#317).

![](redactor/webpages/working-in-editor/link_dialog-read-only-archive.png)

- [Fotobanka](redactor/webpages/working-in-editor/README.md#karta-fotobanka) - při stahování obrázku z fotobanky lze nastavit název souboru. Název se automaticky předvyplní a očistí, přípona se určí podle zdrojového obrázku a stávající soubor se nepřepíše. Přidána také podpora výběru typu a kategorie obrázku a možnost hledat video soubory (#58645).

![](redactor/webpages/working-in-editor/image_dialog-pixabay.png)

- Page Builder - elementy označené CSS třídou [`pb-duplicable`](frontend/page-builder/settings.md#duplikovatelný-element-oranžová-barva) lze v rámci stejného rodiče přesouvat, duplikovat a smazat. Vlastní nebo více selektorů lze nastavit přes `pbCustomSettings` (#58750).
- Page Builder - přidána možnost vytvořit [div.pb-section](frontend/page-builder/settings.md), který získá běžné ovládání sekce. Navíc aplikace `!INCLUDE(...)!` vložené přímo v sekci, nebo kontejnery, zobrazují náhled i přesto, že jsou vloženy mimo běžný sloupec (#osk711).
- Page Builder - upraveno [ovládání editoru](redactor/webpages/pagebuilder.md). Přidána pevná horní lišta s cestou k vybranému bloku, panel **Struktura**, rychlé akce a režim vkládání sekcí, kontejnerů a sloupců přímo do stránky. Rámečky lze skrýt nebo zobrazit pro celou hierarchii bloku. Knihovna bloků má kompaktní okno s náhledy, kategoriemi a kombinovaným vyhledáváním se štítky. Nastavení stylu používá rozbalovací skupiny vlastností a označuje právě upravovaný blok (#308).

<div class="video-container">
    <iframe width="790" height="444" src="https://www.youtube.com/embed/B_m_vPPel80" title="YouTube video player" frameborder="0" allow="accelerometer; autoplay; clipboard-write; encrypted-media; gyroscope; picture-in-picture" allowfullscreen></iframe>
</div>

- Page Builder - zlepšená detekce změn v HTML kódu stránky, aby se nezobrazilo hlášení "V editoru pravděpodobně máte neuložený text" i když jste reálně žádný text ve stránce nezměnili (#317).
- Page Builder - opraveno ukládání stránek s neúplnou HTML strukturou a neplatnými odkazy na starší instance editoru. Obsah takových prvků se zachová spolu s aktuálními úpravami ostatních bloků (#400).
- [Page Builder](redactor/webpages/pagebuilder.md) - po kliknutí na + ve žluté čáře v okně **Vložit blok** na kartě **Základní** přibyly možnosti **Obrázek** a **Aplikace**. Otevřou příslušný dialog editoru a umožní vložit obsah na zvolené místo (#339).
- Page Builder - přidáno [kopírování bloků mezi stránkami](redactor/webpages/pagebuilder.md#kopírování-bloků-mezi-stránkami). Volby **Zkopírovat** a **Vložit** přenášejí sekce, kontejnery a sloupce is obsahem a vlastními styly. Editor nabídne pouze místa vhodná pro typ bloku. Schránka má platnost 30 minut od zkopírování (#353).
- Šablony - na kartě Pokročilé můžete nastavit [odstraňování spojek z URL stránky](frontend/templates/templates.md#karta-pokročilé): podle `urlRemoveSpojky`, vždy odstranit nebo ponechat. Blog tak může ponechat spojky i při zapnutém odstraňování pro zbytek webu (#353).
- Změna URL složky s aplikováním na podsložky a podstránky aktualizuje i nezobrazované stránky, naplánované verze, verze čekající na schválení a poslední pracovní verzi. Zachovává jejich obsah, stav a termín publikování; naplánované publikování již nevrátí původní URL (#353).
- SEO - nastavení **Procházet** nabízí samostatné volby povolit (`index`) a zakázat (`noindex`). Sekce **HTTP hlavičky** na kartě Základní zobrazuje aktuální náhled `X-Robots-Tag`, `Referrer-Policy` a při nastaveném přesměrování i `Location` podle neuložených nastavení stránky a konfigurace serveru (#353).
- Historie - uživatelé s oprávněním **Čištění databáze** mohou [mazat historické verze](redactor/webpages/history.md) přímo v editoru stránky, i hromadným výběrem. Aktuálně publikovaná verze a verze čekající na schválení jsou chráněny. Bez tohoto oprávnění zůstává dostupné rušení budoucího naplánovaného publikování (#353).
- Plánované publikování - při zapnutí `plannedPublishingEnabled` lze připravit budoucí verzi stránky s chráněnými obrázky, dokumenty a samostatnou sadou médií [postup a podmínky nasazení](redactor/webpages/planned-publishing.md) (#362).

<div class="video-container">
    <iframe width="790" height="444" src="https://www.youtube.com/embed/z3QGUdDG2pk" title="YouTube video player" frameborder="0" allow="accelerometer; autoplay; clipboard-write; encrypted-media; gyroscope; picture-in-picture" allowfullscreen></iframe>
</div>

- Webové stránky - nové menu [Další akce](redactor/webpages/README.md#další-akce-a-hromadná-změna-skupin) v pravé části nástrojové lišty obsahuje hromadné přidání a odebrání značky i skupiny uživatelů bez přepsání ostatních skupin. Skupiny práv a e-mailové skupiny se vybírají společně. Přesunuli jsme do něj také kontrolu odkazů, statistiku stránky, uložení jako AB test a Import/Export (#368).

![Nabídka Další akce v seznamu webových stránek](redactor/webpages/more-actions.png)

- Webové stránky - [výchozí nastavení stromu](redactor/webpages/README.md#výchozí-nastavení-pro-uživatele) pro nového uživatele lze nastavit přes konfigurační proměnnou `webpagesTreeDefaultSettings` (#368).
- Editor stránek - v úzkém okně se skupiny nástrojů přesunou do [panelu Další nástroje](redactor/webpages/working-in-editor/README.md#panel-nástrojů-v-úzkém-okně). Lišta se nezalamuje do dalšího pásu a nepřekrývá přepínač editoru a rozměrů. Tlačítko se třemi tečkami je přímo za poslední skupinou ikon a má bublinovou nápovědu. Stejné ovládání funguje ve Standardním editoru i v Page Builderu (#372).

![Panel Další nástroje v mobilním náhledu Page Buildera](redactor/webpages/working-in-editor/toolbar-overflow.png)

- Page Builder - dialogy, které se nevejdou do šířky náhledu, se automaticky rozšíří na velikost okna prohlížeče. Po potvrzení nebo zavření se obnoví původní šířka náhledu a posun stránky. Ovládací prvky Page Buildera používají jazyk administrace (#372).
- Obrázky - přidána podpora obrázků a animací ve [formátu AVIF](frontend/thumb-servlet/README.md#obrázky-avif). Serverové úpravy, vodotisk a miniatury přes `/thumb` zachovávají snímky, průhlednost a časování animace. Zpracování vyžaduje `ImageMagick` 7.1.2-34 nebo novější s `libheif` 1.22.0 nebo novějším. Editor obrázků ukládá statický obrázek (#371).

- Zrcadlení struktury - před smazáním stránky nebo složky se zobrazí [seznam zrcadlených položek](redactor/webpages/README.md#smazání-zrcadlených-stránek-a-složek), které se také smažou.

![](redactor/webpages/mirroring/delete-groups.png)

- Zrcadlení struktury - volba **Zobrazit zrcadlení** v nastavení zobrazení stromové struktury přidává do stromu [odkazy na jazykové verze](redactor/webpages/README.md#prechod-mezi-zrcadlenými-složkami) a [upozornění na chybné mapování](redactor/webpages/mirroring/groups.md#upozornění-ve-stromové-struktuře) (#370).

![](redactor/webpages/mirroring/tree-navigation.png)

- AI Čet u pole - přidána ukládaná historie filtrovaná podle stejného pole a záznamu. Starší rozhovor můžete vyhledat, otevřít a pokračovat v něm i po zavření editoru; odpovědi zůstávají dostupné pro vložení do pole.
- AI Čet při poli a v editoru stránky - přidáno nahrávání obrázků a dokumentů pro asistenty s podporou historie. Soubory můžete vybrat ikonou plus, přetáhnout do zprávy nebo vložit obrázek ze schránky - asistent je zpracuje spolu s obsahem stránky (#386).

<div class="video-container">
    <iframe width="790" height="444" src="https://www.youtube.com/embed/60TS777DwrI" title="Ako vytvoriť pozvánku na web z PDF pomocou AI | WebJET CMS" frameborder="0" allow="accelerometer; autoplay; clipboard-write; encrypted-media; gyroscope; picture-in-picture" allowfullscreen></iframe>
</div>

![](redactor/ai/datatables/pb-chat-preview.png)

### Headless režim

Přidána [podpora headless režimu](frontend/headless/README.md), ve kterém WebJET CMS slouží čistě jako `backend` CMS. Přes REST API jsou dostupné obsah stránek, navigace, novinky a výsledky vyhledávání. Frontend aplikace (např. Astro, Next.js, Vue, React nebo jakýkoli HTTP klient) si data stáhne a zobrazuje je podle vlastních šablon (#258).

![](frontend/headless/home.png)

V jednom WebJET CMS můžete mít více (desítky) domén a následně mít menší web stránky vytvořené v různých technologiích, které konzumují a zobrazují obsah z CMS systému. Podporováno je také vkládání standardní aplikací jako foto galerie, formuláře, GDPR cookies a podobně.

![](frontend/headless/gallery.png)

- Přesměrování - přidáno [čištění a optimalizace přesměrování](redactor/webpages/redirects/README.md#čištění-přesměrování) s náhledem změn před provedením. Čištění odstraňuje staré, duplicitní a cyklické přesměrování a zkracuje řetězce přesměrování (#58629).

![](redactor/webpages/redirects/redirect-cleaning-analyzed.png)

### Formuláře

- Vícekrokové formuláře - v editoru každé položky přibylo za názvem pole volitelné pole **Nápověda**. Podporuje víceřádkový formátovaný text a rozsáhlejší HTML obsah. Zobrazuje se za názvem pole ve formuláři přes značku `${hint}` a přenáší se i při kopírování položky (#396).
- Formulář snadno a vícekrokové formuláře - jednořádkový editor názvu pole a vysvětlivky nepovoluje nadpisy, seznamy ani zalomení řádků. Vložený text a HTML se převedou na jeden řádek se zachováním zvýraznění, barev a odkazů (#396).
- Nastavení formulářů - přidaná karta **Volitelná pole** s poli A–F. Pole jsou dostupná také v editoru aplikace Formulář snadno a přes `FormSettingsEntity`. V HTML překladových klíčů lze použít [značky `${settings.*}`](redactor/apps/formsimple/README.md#polia-z-nastavení-formuláře) pro A–F, emailová nastavení, přesměrování, limity souborů a vzhled. Podporuje je i náhled a emailová podoba vícekrokových formulářů. A–F i text před a za emailem umožňují HTML (#364).
- Vícekrokové formuláře - přidána možnost upravit [HTML tlačítka na předchozí krok](redactor/apps/formsimple/README.md#html-kód-tlačítek) přes překladový klíč `components.multistep.form.back_button` (#osk782).
- Vícekrokové formuláře - po neúspěšném přechodu na další krok nebo odeslání se stránka posune na první viditelné chybové hlášení i při opakovaném pokusu (#58794).
- Formuláře - validace nahraných souborů rozlišuje nepovolený znak v názvu a nepovolenou příponu. Chyba názvu uvede konkrétní zakázaný znak nebo řetězec. Názvy souborů v chybových hlášeních se zobrazují jako text, aby se případné HTML značky v názvu neprovedly (#58794).
- Vícekrokové formuláře - při [návratu na předchozí krok](redactor/apps/multistep-form/README.md#návrat-na-předchozí-krok) se zachovají rozpracované hodnoty i dokončené nahrávání (#58794).
- Vícekrokové formuláře - přidána ve výchozím nastavení zapnuta [validace při opuštění pole](redactor/apps/multistep-form/README.md#validace-při-opuštění-pole). Vypnete ji nastavením konfigurační proměnné `multistepform_validateOnBlur` na `false` (#58794).
- [Formuláře](redactor/apps/form/README.md#možné-konfigurační-proměnné) - klasické i vícekrokové formuláře respektují `sendMailSaveEmail` a ukládají emaily jako soubory `.eml` do `sendMailSaveEmailPath` místo SMTP odeslání. Pokud se zápis nezdaří, formulář oznámí chybu.
- Vícekrokové formuláře - přidán [návrat na předchozí krok](redactor/apps/multistep-form/README.md#návrat-na-předchozí-krok) s obnovením uložených hodnot a souborů a [výběr CSS šablony](redactor/apps/multistep-form/README.md#css administraci (#58742).

<div class="video-container">
    <iframe width="790" height="444" src="https://www.youtube.com/embed/5ooxA3JVWc0" title="YouTube video player" frameborder="0" allow="accelerometer; autoplay; clipboard-write; encrypted-media; gyroscope; picture-in-picture" allowfullscreen></iframe>
</div>

- Vícekrokové formuláře - opraveno vyhodnocování podmínek po odškrtnutí políčka při návratu na předchozí krok. Skryté nebo již nepovinné pole nezablokuje pokračování kvůli původně uložené hodnotě (#58742).
- [Statistiky vícekrokových formulářů](redactor/apps/multistep-form/stat.md) byly rozšířeny o datový filtr a pokročilé metriky zobrazení/pokusů/jazyků etc. (#58509).

![](redactor/apps/multistep-form/stat-section-advanced.png)

- Vícekrokové formuláře - [prázdná možnost](redactor/apps/multistep-form/README.md#prázdná-možnost) ve skupině výběrových polí zobrazuje nastavitelný text **Bez zvolené možnosti** (#381).
- Do vícekrokových formulářů přidána možnost jednoduše nastavovat výběrová pole a skupiny zaškrtávacích / výběrových polí (#58517).

![](redactor/apps/multistep-form/form-item-editor-advanced.png)

- Do vícekrokových formulářů přidána možnost propojení výběrového pole a skupiny zaškrtávacích / výběrových polí na číselník (#58517).

![](redactor/apps/multistep-form/form-item-editor-advanced-enum.png)

- Přidána možnost ve formuláři nastavit maximální kombinovaná velikost souboru, původně se dala nastavovat jen velikost pro soubor, pokud formulář obsahuje více souborů lze nastavit maximální velikost pro všechny soubory společně (#58517).
- [Vícekrokové formuláře](redactor/apps/multistep-form/README.md) - přidáno duplikování celého formuláře včetně nastavení, kroků a položek. Editor položek zobrazuje jejich automaticky vytvořený identifikátor a podporuje vlastní chybovou zprávu, oříznutí mezer, prázdnou možnost ve výběrovém seznamu a nový typ pole automatické doplňování s vyhledáváním bez rozlišení diakritiky (#osk573).
- [Vícekrokové formuláře](redactor/apps/multistep-form/README.md) - do úvodního textu kroku a [stránky s verzí pro email](redactor/apps/form/README.md#karta---nastavení) lze vložit hodnoty položek pomocí značek. Opraveno bylo rozpoznávání polí jména a emailu podle začátku identifikátoru, zpracování jazyka, reCAPTCHA v3, nezávislé vložení více instancí formuláře na jednu stránku a vymazání všech odpovědí bez odstranění definice formuláře (#osk573).
- [Vícekrokové formuláře](redactor/apps/multistep-form/README.md) - přidána možnost zadat vlastní chybovou zprávu a oříznout mezery na začátku a konci textu zadaného návštěvníkem (#osk573).
- Formulář snadno a vícekrokové formuláře - [vlastní HTML kód tooltipu](redactor/apps/formsimple/README.md#vlastní-html-kód-tooltipu) v překladovém klíči `components.formsimple.tooltipCode` podporuje značky s identifikátory pole, položky a kroku včetně unikátního `${tooltipId}`. Ovládací prvek tak lze pomocí `aria-describedby` jednoznačně propojit s obsahem tooltipu i při opakovaném vložení formuláře na stránku. Vícekrokový formulář po každém zobrazení kroku publikuje na objektu `window` [událost `WJ.multistepForm.stepShown`](redactor/apps/multistep-form/README.md#javascript-událost-po-zobrazení-kroku) s odkazy na jeho HTML elementy a identifikátory formuláře a kroku (#306).
- Formulář snadno a vícekrokové formuláře - výchozí tooltip je nově dostupný myší i klávesnicí, poskytuje stabilní kontextový název a popis, zůstává zobrazen při přesunu kurzoru na jeho obsah a lze jej zavřít klávesou `Escape` (#306).
- Vícekrokové formuláře - přidáno [kopírování polí mezi formuláři a kroky](redactor/apps/multistep-form/README.md#kopírování-polí-mezi-formuláři). Vložení otevře editor s uloženými nastaveními pole; podmínky zobrazení a povinnosti se nepřenášejí. Interní schránka funguje mezi kartami prohlížeče a umožňuje opakované vložení po dobu 30 minut (#58826).
- Vícekrokové formuláře - přidána možnost [Zobrazit obsah bez přesměrování](redactor/apps/form/README.md#karta---nastavení). Přepínač použije webovou stránku z pole **Přesměrování po vyplnění** a po úspěšném odeslání nahradí přednastavenou hlášku jejím obsahem beze změny URL adresy. Pokud návštěvník nemá oprávnění k zobrazení webové stránky, zobrazí se přednastavená hláška o úspěšném odeslání (#58826).
- Vícekrokové formuláře - nová karta [Vazby](redactor/apps/multistep-form/README.md#vazby) v editoru pole zobrazuje samostatné seznamy polí, které jeho hodnotu používají v podmínkách zobrazení a povinnosti (#377).

![](redactor/apps/multistep-form/tab-relations.png)

- Vícekrokové formuláře - při nastavování podmínek zobrazení a povinnosti se srovnávaná hodnota pro výběrová pole vybírá z jejich možností včetně číselníků a společných rádiových skupin. Není třeba zadávat hodnoty ručně (#391).

<div class="video-container">
    <iframe width="790" height="444" src="https://www.youtube.com/embed/rsLmwmGuP8k" title="Formulár, ktorý sa prispôsobí odpovediam návštevníka | WebJET CMS" frameborder="0" allow="accelerometer; autoplay; clipboard-write; encrypted-media; gyroscope; picture-in-picture" allowfullscreen></iframe>
</div>

- Vícekrokové formuláře - výběr **Krok formuláře** v editoru položky zobrazuje aktuální číslo kroku i po změně pořadí kroků potažením myší (#392).
- Regulární výrazy - seznam zobrazuje přeložený název podle jazyka administrace a původní název označuje jako **Překladový klíč**. Výběr **Povolená hodnota** ve vícekrokových formulářích používá formát **kód - název** (#387).
- Vícekrokové formuláře - opravený překlep v překladových klíčích z `components.mustistep.*` na `components.multistep.*` (#378).
- Vícekrokové formuláře - pomocné zápisy statistiky na [veřejném uzlu clusteru s omezenými databázovými právy](install/config/ro-user.md#víceleté-formuláře) již neblokují zobrazení, validaci ani odeslání formuláře. Při chybě se návštěvníkovi zobrazí název aplikace namísto názvu Java třídy (#384).
- Odložené odesílání emailů - zvětšený sloupec `emails.message` na `LONGTEXT` v MySQL/MariaDB, aby uložení velkého HTML emailu neselhalo. Doplněn [návod na menší CSS pro email a PDF](redactor/apps/form/README.md#css-styly-pro-email-a-pdf) (#374).

### Sémantické vyhledávání

- Přidána podpora **MariaDB Vector** jako alternativy k `PostgreSQL/pgvector` pro sémantické a hybridní vyhledávání i RAG odpovědi. Minimální podporovaná verze je **MariaDB 11.8 LTS**, doporučujeme **11.8.9 nebo novější opravnou verzi**.Verze od **12.3 LTS** obsahuje zrychlení vyhledávání. Minimální a doporučené verze PostgreSQL, pgvector a MariaDB i jejich výhody jsou v [přehledu databázových požadavků](custom-apps/apps/rag/semantic-search/README.md#podporované-databáze-a-verze) (#232).
- Nedostupná samostatná RAG databáze již neblokuje start CMS. RAG perzistence se inicializuje až při prvním použití a po neúspěšném připojení umožňuje další pokus bez restartu CMS (#232).

- Přidána podpora [sémantického vyhledávání](redactor/apps/semantic-search/README.md) postaveného na technologii vektorové databáze `pgvector` a `OpenAI embeddings`. Umožňuje návštěvníkům najít relevantní stránky na základě **významu otázky**, nejen shody klíčových slov (#211).
- Doplněný hybridní režim sémantického vyhledávání a volitelná RAG odpověď z indexovaného obsahu. Aplikace **Vyhledávání** má nová nastavení pro typ vyhledávání, hybridní chování, výběr AI asistenta a limity kontextu odpovědi (#58521).

<div class="video-container">
    <iframe width="790" height="444" src="https://www.youtube.com/embed/KL28HZHyCSQ" title="Ako funguje sémantické vyhľadávanie s AI odpoveďou | WebJET CMS" frameborder="0" allow="accelerometer; autoplay; clipboard-write; encrypted-media; gyroscope; picture-in-picture" allowfullscreen></iframe>
</div>

![](redactor/apps/semantic-search/rag-result.png)

- Embedding indexování a vyhledávání používá poskytovatele a model nastavený v systémovém AI asistentovi. Indexy různých poskytovatelů a modelů mohou existovat současně; stránka **Sémantický index** zobrazuje aktuální nastavení a při opětovném indexování zachová ostatní kombinace. Jádro embedding požadavků, odpovědí a komunikace s poskytovateli bylo vyčleněno do knihovny `webjet-ai` ; WebJET CMS nadále zajišťuje výběr asistenta, indexování a uložení vektorů (#58694).
- AI asistenti a **sémantické vyhledávání** - přidána podpora [lokálních modelů](redactor/ai/settings/README.md#lokální-modely) pro generování textu, překlad a tvorbu embeddingů přímo na serveru bez odesílání obsahu externí AI službě. Tyto modely lze **spustit na běžném hardwaru** (CPU), **nevyžadují speciální grafické karty** (#58561).
- Sémantické vyhledávání - lokální [reranking výsledků](custom-apps/apps/rag/semantic-search/README.md#reranking-výsledků) zlepšuje pořadí výsledků i výběr RAG kontextu podle textové shody s otázkou. Nevyžaduje další AI volání ani opětovné indexování (#58778).
- Sémantické vyhledávání - textové chunky mají maximum o 50 % vyšší než cílová velikost (výchozí `1500` znaků). Markdown zachovává celé sekce a bloky, které se vejdou do maxima, a spojuje krátké sekce se společným kontextem nadpisů. Větší obsah se rozdělí podle vět a slov. Změny se použijí po opětovném indexování. Více v [popisu indexování](custom-apps/apps/rag/semantic-search/README.md#1-indexování) (#58778).
- Sémantické vyhledávání - přidána [podpora Markdown dokumentace](custom-apps/apps/rag/markdown-search.md) z webových i lokálních složek (`file:`), plánovaná indexace změn, vyhledávání Docsify podle jazyka a adresáře a volitelná RAG odpověď. Nová karta **Markdown dokumenty** umožňuje indexaci a odstranění přes stromový výběr složky. Jazyk se odvozuje z cesty souboru. Index je společný pro všechny domény; AI asistenti a spotřeba patří doméně prováděné operace. Vyhledávání respektuje limity ochrany před SPAMem ještě před voláním AI a při jejich překročení zobrazí zprávu. Nastavení aliasu `file:/docs`, parametry úlohy `koreň|doména` a migrace starších indexů jsou popsány v návodu (#58778).

### Aplikace

- AI asistenti - nová karta [Limity tokenů](redactor/ai/settings/README.md#karta----limity-tokenů) umožňuje omezit spotřebu asistenta a zobrazit její vývoj za posledních 14 dní. Na zadaný notifikační e-mail se odešlou upozornění při dosažení 75 % a 100 % limitu. Po dosažení limitu se další požadavky zablokují. Spotřebu lze vynulovat ručně pro vybrané asistenty nebo aktuální doménu, případně pravidelně pro všechny domény úkolem `AiTokenUsageReset`, který se ve výchozím nastavení spouští každý den o půlnoci (#400).
- AI asistenti - opraveno zpracování průběžných textových odpovědí včetně Gemini. Počet tokenů a chybové zprávy se správně zpracují i ​​při rozdělení nebo spojení síťových bloků; technické údaje se nevkládají do generovaného textu. Přerušená odpověď se již neoznačí jako úspěšně dokončená.
- Číselníky - výběr a správa typů se přesunuly do stromu v levém panelu s vyhledáváním. Více v [dokumentaci Číselníků](redactor/apps/enumeration/README.md) (#58786).
- Blog - výběr a přidávání sekcí jsou dostupné ve stromu v levém panelu s vyhledáváním. Více v [dokumentaci Blogu](redactor/apps/blog/README.md) (#58786).
- Novinky - výběr složky se přesunul do stromu v levém panelu s vyhledáváním, dostupného iv editoru aplikace. Automatické hledání složek vynechává kořeny blogerů i jejich podsložky. Více v [dokumentaci Novinek](redactor/apps/news/README.md) (#58786).
- Elektronický obchod - přidáno volitelné [zaokrouhlování cen](redactor/apps/basket/rounding.md), aby se košík počítal ze zobrazené ceny za kus. Počet desetinných míst určuje `currencyFormat` ; šablony se značkou `iway:curr` převezmou nové formátování automaticky (#316).
- Číselníky - pro pojmenovaná řetězcová pole lze v nové kartě [Typy řetězcových polí](redactor/apps/enumeration/README.md#karta-typy-řetězcových-pole) nastavit typ pole, možnosti výběru, povinnost, pomocný text a omezení délky stejně jako u volitelných polí. Nabídka a názvy konfigurací vycházejí z poslední uložené verze typu číselníku. Nepojmenovaná pole zůstávají skrytá, nevyhodnocují se jako povinná a pole bez specifické konfigurace se zobrazí jako běžný text. Starší vlastní Excel šablony a integrace REST API je třeba upravit z atributů `string1` až `string12` na `fieldA` až `fieldL` (#58641).

![](redactor/apps/enumeration/editor_stringFieldTypes.png)

- Elektronický obchod - přidaná aplikace [Statistiky](redactor/apps/eshop/stats/README.md) se souhrnnými ukazateli, filtrováním podle stavu, měny a období a grafy tržeb, produktů, kategorií, způsobů doručení a platebních metod (#58065).

![](redactor/apps/eshop/stats/stats.png)

- Přidána nová aplikace [Přesměrování podle jazyka](redactor/apps/language-redirect/README.md) pro automatické přesměrování návštěvníků na jazykovou verzi stránky podle detekce jazyka z HTTP hlavičky `Accept-Language`. Podporuje až 8 přiřazení jazyků na URL adresy, respektování jazykového cookie a možnost přesměrování pouze na kořenové URL (#58497).

![](redactor/apps/language-redirect/editor-basic.png)

- Rezervace - aplikace **Rezervace času** a **Rezervace dní** mají sjednocený vizuální styl podle kalendáře `Vanilla Calendar`, upravené kontrastní barvy buněk podle `WCAG`, oddělené vizuální CSS styly do samostatných souborů a **Rezervace času** zobrazuje v hodinových buňkách skutečnou cenu dle ceníku.
- Rezervace - přidána nová aplikace [Moje rezervace](redactor/apps/reservation/my-reservations-app/README.md), která přihlášenému uživateli zobrazí přehled jeho rezervací, stavem rezervace a možností smazání povolených budoucích rezervací (#58565).

![](redactor/apps/reservation/my-reservations-app/app-page.png)

- Manažer dokumentů - přidáno zobrazení stromové struktury složek (#58593).

![](redactor/files/file-archive/datatable.png)

- Manažer dokumentů - přidána možnost nahrát více souborů najednou přes `drag&drop` (#58593).

![](redactor/files/file-archive/drag-drop-upload-dialog.png)

- Manažer dokumentů - při [hromadném nahrávání souborů](redactor/files/file-archive/README.md#hromadné-nahrávání-souborů) lze na kartách **Základní** a **Pokročilé** nastavit společnou platnost, naplánovat pozdější nahrání s e-mailovou notifikací8 a4 zadat rozšíření.

![](redactor/files/file-archive/drag-drop-upload-settings-dialog.png)

- Manažer dokumentů - vylepšená kontrola práv na souborový systém. Ikona pro přidání složky se zobrazuje jen pokud uživatel má právo zápisu, při výběru složky se kontrolují práva, pokud uživatel nemá právo zápisu souborů do `/files/archiv` zobrazí se chybová zpráva (#osk802).
- Výběr složky - zakázané složky ve stromové struktuře se zobrazují ikonou složky s křížkem (#osk802).
- Manažer dokumentů - strom složek má minimální šířku 200 px, aby vyhledávací pole s tlačítky nepřesahovalo do tabulky ani při nastavení menšího poměru. Nastavení šířky v pixelech proto nabízejí hodnoty od 200 px (#360).
- Manažer dokumentů - pole **Produkt** a **Kategorie** při uložení, přejmenování a hromadném nahrávání normalizují tvrdé mezery, tabulátory a zalomení řádků, sloučí opakované mezery a odstraní okrajové mezery i rušivé neviditelné znaky z kopírovaného textu. **Upozornění:** při opětovném uložení existujícího dokumentu se odstraní tvrdé mezery v názvu, produktech a podobně. Filtry v aplikaci ve webových stránkách se automaticky neaktualizují. Pokud používají původní název s tvrdými nebo opakovanými mezerami či neviditelnými znaky, dokument se po uložení nemusí ve filtrovaném seznamu zobrazit. Opravte názvy ve všech dotčených dokumentech a v aplikacích nastavte filtry podle nových hodnot. Uložení jednoho dokumentu neopraví ostatní dokumenty se stejným názvem produktu nebo kategorie (#360).
- Manažer dokumentů - v [aplikaci na webové stránce](redactor/files/file-archive/file-archive-app.md#karta---rozšířené) přidáno řazení podle začátku a konce platnosti, kódu produktu, produktu, kategorie, jména souboru a velikosti dokumentu (#359, #osk791).
- Manažer dokumentů - konfigurační proměnnou `fileArchivCheckHistoryValid=false` lze povolit stahování historických verzí i mimo rozsah platnosti; historické verze dokumentů se tehdy zobrazí i v aplikaci na webové stránce. Data zůstávají zobrazena v archivu; výchozí hodnota `true` zachovává kontrolu platnosti od i do. Více v [dokumentaci](redactor/files/file-archive/README.md#platnost-a-stahování-historických-verzí) (#380).
- V aplikaci **Předpřipravené bloky** otevřete tužkou u pole **Doc ID** [editor zdrojové stránky přímo v dialogu bloku](redactor/apps/htmlbox/README.md#web-stránka) (#430).

### Galerie

- Přidána možnost nastavit samostatný způsob [změny velikosti pro velký obrázek](redactor/apps/gallery/structure.md#karta-rozměry) nezávisle na malém obrázku. Ve výchozím nastavení se použije způsob změny velikosti stejně jako je nastaveno pro malý obrázek. Nastavení lze volitelně překopírovat i do podsložek (#58633).

![](redactor/apps/gallery/dir-sizes-tab.png)

### Datové tabulky

- Sekce **Nastavení → Datové tabulky** sdružuje [Nastavení polí](frontend/datatables/fields-settings.md), [Nastavení karet](frontend/datatables/tabs-settings.md) a [Volitelná pole](frontend/datatables/custom-fields-settings.md). Pro jednotlivé entity a domény můžete měnit názvy, pořadí a zobrazení polí či zakázat jejich úpravy. Můžete také upravovat karty editoru a vytvářet vlastní karty s volitelnými poli. **Upozornění:** Původní oprávnění **Volitelná pole** (`customFields`) bylo odstraněno. Po aktualizaci je třeba příslušným uživatelům nebo skupinám práv přidělit nové oprávnění **Datové tabulky** (`dataTablesConfig`). Původní oprávnění se automaticky nepřenesou (#366).

<div class="video-container">
    <iframe width="790" height="444" src="https://www.youtube.com/embed/xkgdP7odoPA" title="YouTube video player" frameborder="0" allow="accelerometer; autoplay; clipboard-write; encrypted-media; gyroscope; picture-in-picture" allowfullscreen></iframe>
</div>

- Webové stránky - při ukládání se zachovají hodnoty polí skrytých v editoru a polí se zakázanými úpravami podle stejných pravidel jako v ostatních datových tabulkách. Při úpravě z historie se použijí hodnoty z vybrané verze stránky (#366).

### Volitelná pole

- Kompletně implementovaná funkčnost [nastavení volitelných polí](frontend/webpages/customfields/custom-fields-settings.md). Umožňuje centrálně nastavit vlastnosti polí bez editace překladových klíčů. Podporovány jsou všechny typy polí (text, textarea, select, multiselect, autocomplete, enumeration, obrázek, odkaz, JSON a další) s typově specifickými nastaveními jako maximální délka textu, možnosti výběru, propojení na číselníky nebo závislost na jiných polích. Uživatelské rozhraní nabízí také jednoduchý způsob nastavení možných hodnot pro výběrová/autocomplete pole (#58529).

![](frontend/webpages/customfields/custom-fields-settings-editor.png)

- Přidána možnost nastavit volitelné pole jako povinné (#58413).
- Prázdná povinná volitelná pole již neblokují mazání záznamů v datových tabulkách včetně složek webových stránek (#414).
- Přidány nové typy volitelných polí [přepínač a zaškrtávací pole](frontend/webpages/customfields/custom-fields-settings.md#rozdíl-mezi-selectmultiselect-a-radiocheckbox) s podporou statických možností i propojení na číselník. Typ `multiselect` nyní také podporuje [propojení na číselník](frontend/webpages/customfields/custom-fields-settings.md#zdroj-možností). Původní typ `enumeration` byl nahrazen přepínačem zdroje možností u typů `select`, `multiselect`, `radio` a `checkbox` kde se pro všechny tyto typy polí načtou možnosti z propojeného číselníku (#58637).

<div class="video-container">
    <iframe width="790" height="444" src="https://www.youtube.com/embed/kYG86QHoTho" title="Ako nastaviť vlastné polia priamo v administrácii WebJET CMS" frameborder="0" allow="accelerometer; autoplay; clipboard-write; encrypted-media; gyroscope; picture-in-picture" allowfullscreen></iframe>
</div>

- Přidán typ [Editor JSON](developer/datatables-editor/customfields.md#json-editor) (`jsoneditor`) pro přímé zadávání JSON objektu s čísly řádků a tlačítkem pro formátování (#311).

![](frontend/webpages/customfields/webpages-jsoneditor.png)

### Přístupnost

- Administrace - rozšířené ovládání klávesnicí a podpora čteček obrazovky pro datové tabulky, modální okna a notifikace, bublinová nápověda, výběr data a barvy a HTML editor. Upraveno bylo přesouvání a zvracení zaměření, výběr řádků a buněk, přístupné názvy a ARIA stavy, označení povinných polí, kontrasty ovládacích prvků a odkaz na přeskočení na hlavní obsah. Byly doplněny automatizované regresní testy `a11y` pro tyto scénáře (#235).

### Multiweb

- Přidána možnost [vytvořit novou doménu](install/multiweb/config.md) z řídicí domény, vytvoří také uživatele, skupinu šablon, šablonu a systémové stránky (#58525).
- Přidáno zobrazení seznamu skupin šablon (#58525).
- V řídící doméně je možné upravovat všechna přesměrování domén.
- V řídicí doméně přidána možnost zobrazit všechny soubory.
- GDPR - opraveno přidávání a úprava cookies v ostatních doménách bez oprávnění k úpravě všech překladových klíčů. Poskytovatel, účel a platnost se ukládají a zobrazují pro aktuální doménu (#344).

### Jiné menší změny

- Monitorování serveru - v aktuálních hodnotách byla přidána sekce [Kódování znaků](sysadmin/monitoring/README.md#kódování-znaků), která zobrazuje kódování HTTP odpovědí, JVM a locale prostředí běžícího procesu aplikačního serveru (#305).
- Konfigurace - přidán hierarchický strom konfiguračních proměnných s pohledy **Změněno**, **Zákaznické**, **Všechny** a modulovými větvemi (#293).
- Konfigurace - proměnné se ve všech větvích stromu ve výchozím nastavení řadí podle názvu od A do Z, takže po úpravě hodnoty zůstane proměnná na svém místě. Máte-li uloženo vlastní řazení, má přednost v celém stromu.
- Konfigurace - přidána možnost **Nastavit dočasně**, která nastaví hodnotu konfigurační proměnné pouze na aktuálním uzlu bez uložení do databáze. Po restartu se obnoví hodnota uložená v databázi (#291).

![](admin/setup/configuration/page.png)

- Automatizované úlohy - přidána možnost [manuálně spustit úlohu](admin/settings/cronjob/README.md) na uzlu nebo skupině uzlů nastavené v poli **Běží na uzlu**. Původní lokální spuštění na aktuálním uzlu zůstává dostupné samostatným tlačítkem (#58718).

- Překladové klíče - přidána stromová struktura prefixů překladových klíčů s filtrováním seznamu podle zvoleného prefixu (#58714).

![](admin/settings/translation-keys/dataTable.png)

- Průzkumník - ve vlastnostech složky přidána karta [Nepoužívané soubory](redactor/files/fbrowser/folder-settings/README.md#nepoužívané-soubory) pro vyhledání a smazání nepoužívaných souborů (#58621).

![](redactor/files/fbrowser/folder-settings/folder_settings_unused_files_result.png)

- Průzkumník - přidáno právo **Povolit nahrávání souborů s diakritikou**, které umožňuje zachovat diakritiku při nahrávání, vytváření a přejmenování souborů a složek ve složkách `/files`, `/images` a `/shared`. Bez tohoto práva se názvy nadále automaticky upraví bez diakritiky (#58589).
- Přihlášení - zrychlené načtení úvodní stránky v administraci - přidána vyrovnávací paměť pro seznam posledních stránek, změněných stránek a auditních záznamů (#58589).
- Export/import souborů - upravený design dialogového okna a responzivní zobrazení formulářových polí podle aktuálního designu administrace (#58581).
- Grafy - přidán nový stromový graf [`TreeChartForm`](developer/frameworks/charts/frontend/statjs.md#graf-typu-tree) pro vizualizaci hierarchických dat s přibližováním, rozbalováním a maximalizováním (#58065).
- Google reCaptcha - doplněna podpora vkládání více více krokových formulářů do stránky, podporován je režim `invisible/reCaptcha/reCaptchaV3`, upravené chybové hlášení na srozumitelnější text (#osk573).
- Webové stránky - doplněné zvýraznění elementu nad kterým je vyvoláno kontextové menu. Důležité pokud chcete provést akci Smazat element, abyste přesně viděli který element je označen (#OSK675).
- Multiweb - doplněna možnost přejmenovat existující doménu + přesměrování po přejmenování (#58317-15).
- Multiweb - upraveno [zobrazení skupin šablon](install/multiweb/README.md) podle dostupných šablon a aliasu aktuální domény (#58317-17).
- Statistika - nastavené datum/rozsah od-do se ukládá v prohlížeči a je zapamatován i po odhlášení/restartu prohlížeče (#58065).
- Statistika - prohlížeče se ukládají bez často se měnícího čísla verze. Doplněna je ručně spouštěná dávková migrace v sekci Aktualizace WebJET, která sloučí historické záznamy bez výpadku webu. Na stránce `/admin/v9/settings/stat-browser-migration/` klikněte na Analyzovat a potom spusťte migraci. Po úspěšné migraci klikněte na Finalizovat. Finalizace před mazáním ověřuje používání identifikátorů včetně operačních systémů a jejich verzí, zachovává používané hodnoty a zobrazuje průběh kontroly po tabulkách. Aktualizován je seznam `User-Agent` prohlížečů pro lepší detekci (#303).

![](sysadmin/update/stat-browser-migration.png)

- Vícekrokové formuláře - doplněné přesunutí (`scroll`) na začátek formuláře po přechodu na další krok (#osk573).
- Průzkumník - při aktualizaci souboru je výběr omezen na jeden soubor a hlášení upozorní na nesprávný typ (#317).
- Průzkumník - v informacích o složce se již nezobrazuje nepřesná rekurzivní velikost (#317).
- Proxy - [výjimky `proxyHostsException`](install/config/README.md#httphttps-proxy) podporují zástupné vzory jako `*.firma.sk` a `127.*`, oddělovače čárka i `|` a porovnávání bez rozlišování velikosti písmen. Stejný normalizovaný seznam se používá pro HTTP/HTTPS i JVM nastavení `http.nonProxyHosts`. Změna konfigurace vyžaduje restart (#361).

### Oprava chyb

- [Čištění databáze](sysadmin/data-deleting/README.md) - při hromadném mazání historie stránek se zachovají aktuální publikované verze, naplánované verze i verze čekající na schválení (#320).
- Statistika - při chybějící tabulce se v celé sekci zapisuje stručná chybová zpráva bez výpisu zásobníku výjimky. Ostatní databázové chyby si zachovávají podrobný výpis (#318).
- Webové stránky - po přejmenování nebo přesunu složky lze jeho podsložky hned vyhledat podle nové celé cesty (#428).
- Webové stránky - hromadná změna vlastností složky, například zobrazení v menu, se uplatní i na podsložky právě vytvořené na jiném uzlu clusteru (#428).
- Webové stránky - při mazání stránky právě vytvořené na jiném uzlu clusteru se potvrzovací okno se seznamem zrcadlených stránek otevře i před synchronizací lokální cache (#428).
- Web stránky - při hromadné změně dostupnosti složky obdrží integrace událost `AFTER_SAVE` až po aktualizaci podsložek. Po opětovném zveřejnění mohou zaindexovat i jejich stránky a tyto stránky se znovu zobrazí ve vyhledávání omezeném na danou složku (#425).
- Skupiny práv - pokud má redaktor přes skupinu přiděleny pouze jednotlivé stránky, po přihlášení se jeho práva na úpravu omezí na tyto stránky (#419).
- [Formuláře](redactor/apps/form/README.md) - redaktor může otevřít vícekrokový formulář i před prvním odesláním, pokud má právo upravovat alespoň jednu stránku, na které je formulář vložen. Autor může prázdný formulář upravovat hned po vytvoření nebo duplikování (#419).
- Vícekrokové formuláře - při otevření karty **Položky formuláře** nebo **Statistiky formuláře** bez přístupu k danému formuláři se zobrazí chybová zpráva (#419).
- Webové stránky - editor při uložení upraví ručně zadanou URL adresu, pokud obsahuje mezery nebo diakritiku. Při kolizi zděděné URL uloží a zobrazí přidělenou koncovku (#417).
- AI Čet - po smazání otevřeného četu se v novém četě zobrazí výběr asistenta pouze jednou (#58878).
- Vložení HTML kódu - obsah se dekóduje v UTF-8 bez závislosti na výchozím kódování JVM, aby se na serveru nepoškodila diakritika a další znaky Unicode.
- Zrcadlení struktury - při selhání překladu, například po vyčerpání kvóty DeepL, uživatel obdrží upozornění s konkrétním důvodem z výjimky překladače včetně HTTP kódu a dostupné chybové zprávy DeepL. Pevné mezery a jejich HTML entity se normalizují v názvech složek a generovaných URL, aby nevznikaly adresy s textem `nbsp` ani zbytečná přesměrování (#402).
- Datové tabulky - po úpravě jednoho záznamu se při vynuceném obnovení údajů zobrazí strana s upraveným záznamem podle aktuálního třídění. V konfiguraci se proměnná vyhledává podle názvu i při změně jejího ID. Při mazání se zachová aktuální strana, případně se zobrazí poslední platná strana. Při pořizování záznamu se stránkování nadále resetuje (#400).
- Vícekrokové formuláře - identifikátor položky se generuje z textu názvu pole bez HTML značek, aby formátování názvu neovlivňovalo identifikátor (#396).
- Vícekrokové formuláře - při smazání položky, kroku nebo formuláře se odstraní i příslušné podmínky zobrazení a povinnosti. Podmínky již smazaných položek neblokují odstranění polí, na která odkazovaly (#395).
- Vícekrokové formuláře - pravidla **Povolená hodnota** již neodmítnou prázdné nepovinné pole. U povinného pole se regulární výrazy kontrolují i ​​pro prázdnou hodnotu; při odeslání kroku se zohledňují i ​​podmínky povinnosti (#394).
- Page Builder - vložené karty dostanou vlastní ID i při kopírování před dokončením inicializace, aby se jejich odkazy nepropojovaly s původním blokem.
- Datové tabulky - zadání ID otevře záznam i po předchozím filtrování bez výsledků.
- Webové stránky - opraven [export do ZIP archivu](redactor/webpages/import-export.md) pro obrázky vložené přes `/thumb/`, které se původně do exportu nepřidaly (#389).
- Webové stránky - dialog pro vložení obrázku omezuje výběr souborů na obrázky, videa a zvukové soubory i ve složce Soubory. Nepodporované typy rozpoznané prohlížečem odmítne ještě před odesláním. Server navíc ověří příponu před uložením. Chování můžete změnit nastavením konfigurační proměnné `editorImageDialogAllowAllFiles` na `true`, což způsobí zobrazení všech souborů bez filtrování (#375, #430).
- Webové stránky - přesměrování stránky se přihlášenému administrátorovi neukládá do cache prohlížeče, aby se jeho změna nebo zrušení projevily při dalším otevření stránky (#372).
- Spring aplikace - [chyba při vytvoření nebo provedení aplikace](custom-apps/spring-mvc/README.md#chyba-při-provádění-aplikace) nahradí pouze její značku `INCLUDE`. Okolní text, JSP aplikace i ostatní Spring aplikace zůstanou na stránce zachovány a hláška uvede název aplikace, která selhala (#384).
- Redis session - opraveno nahrávání souborů po částech, spotřebování jednorázových CSRF tokenů a aktualizace údajů přihlášeného uživatele po úpravě profilu přes registrační formulář. Změněné objekty se zapíší zpět do session.
- Editor stránek - opravena chyba při otevření náhledu po obnovení session ze serializovaného úložiště, například Redis. Chybějící data editoru se obnoví z náhledové verze stránky.
- Šablony - audit vytvoření, úpravy a smazání používá jednotné prefixy `CREATE:`, `UPDATE:` a `DELETE:` s ID a názvem šablony.
- Editor stránek - při přepínání stránek čeká na dokončení obnovy CKEditoru, aby se nezobrazil a neuložil obsah předchozí stránky.
- Webové stránky - lomítka v názvu stránky, názvu v menu a ve výběru hlavičky, patičky či navigace se zobrazují jako `/` místo `&#47;`.
- AI asistenti - při HTTP chybě generování obrázku se zobrazí chyba a ukončí indikátor zpracování. Požadavek lze zopakovat.
- Datové tabulky - HTML editor [`QUILL`](developer/datatables-editor/standard-fields.md#quill) - nabídky nadpisů, zarovnání a barev se již neořezávají na spodním okraji dialogového okna a zůstávají dostupné iv nízkém okně prohlížeče (#376).
- Elektronický obchod - opraveno přidání kategorie produktů bez označeného produktu v tabulce (#373).
- Webové stránky - URL stránky, přesměrování a perex obrázku zachovávají parametry i po načtení přes JPA včetně historie. HTML sanitizér již nepřepisuje znaky `&` a `=` v URL na HTML entity (#373).
- Webové stránky - přesměrování stránky se přihlášenému administrátorovi neukládá do cache prohlížeče, aby se jeho změna nebo zrušení projevily při dalším otevření stránek (#372).
- Editor stránek - při automatické maximalizaci v nízkém nebo úzkém okně zůstává celý panel nástrojů nad obsahem stránky. Obsah již neprosvítá pod ikonami a názvy skupin (#372).
- Editor stránek - při selhání získání obsahu nebo hodnotě `undefined` se zobrazí chyba a uložení se zastaví, aby se nepřepsal původní obsah. Atributy `contenteditable` se odstraňují při načítání i ukládání HTML včetně kódu vloženého v HTML režimu (#369).
- Page Builder - při selhání načítání obsahu lze přepnout do HTML režimu obnovením posledního dostupného HTML. Obnova vyžaduje potvrzení, protože nemusí obsahovat nejnovější změny (#369).
- Page Builder - po opětovném otevření stránky se i při pomalém připojení dá přepnout do HTML režimu. Ve zdrojovém kódu se zobrazí také neuložené úpravy z Page Buildera (#423).
- Page Builder - opraveno zobrazení potvrzení o opuštění stránky pokud formulář nebo samotná web stránka nastavuje událost `onbeforeunload` (#423).
- Page Builder - opraveno zamrznutí editoru při otevření HTML se zbývajícím atributem `contenteditable="true"`. CKEditor se na stejném bloku již neinicializuje dvakrát.
- Page Builder - obnovení fokusu po vložení obsahu nebo strukturálního bloku, přesunu, duplikování a zavření vlastností či knihovny neposouvá stránku k začátku editoru. Oprava funguje také v šablonách s plynulým posouváním (`scroll-behavior: smooth`) (#389).
- Page Builder - nepodporované elementy označené `pb-editable`, například položky seznamu `li`, již nezablokují přepnutí z HTML editoru. Jejich obsah zůstává zachován a lze jej upravovat přes nadřazenou editovatelnou oblast (#382).
- Page Builder - vnořené značky `pb-editable` a `pb-content` se odstraní před spuštěním editoru. V jednom bloku nevznikají vnořené CKEditory a při vytváření odstavců či seznamů se nekopíruje nadbytečné označení. Text a ostatní CSS třídy zůstávají zachovány (#382).
- Email - opraveno ovlivňování SMTP nastavení mezi aplikacemi na společném aplikačním serveru. Každé odeslání používá vlastní properties a mailovou session, takže se nepřenáší SSL port, autentifikace ani nastavení Amazon SES z jiné aplikace (#367).
- Page Builder - opraveno hromadění prázdných řádků v HTML vnořených bloků. Při ukládání a přepnutí do HTML editoru se odstraní i staré nadbytečné řádky mezi elementy. Obsah `pre`, `textarea` a mezery zachovávané přes CSS `white-space` zůstávají nezměněny (#367).
- Webové stránky - opravené zasekávání a skákání při [srovnávání verzí](redactor/webpages/history.md), pokud šablona stránky používá plynulé posouvání (`scroll-behavior: smooth`) (#367).
- Webové stránky - editor JSON přijímá také pole a jednoduché hodnoty s komentáři. Opraveno rozdělení sloupců a posouvání v Page Builderu a zavírání tooltipu při úpravě z historie (#346).
- Vícekrokové formuláře - opravena validace polí s řetězenými podmínkami viditelnosti (#58794).
- Formuláře - opraveno archivování formulářů (#305).
- Formuláře - oddělené mazání odeslaných dat od nastavení a položek. Pokud formulář používá zobrazovaná stránka nebo má data v archivu, definice zůstane zachována a notifikace uvede důvod i docId stránek. Při úplném odstranění se smažou i kroky, položky a jejich podmínky (#393).
- Průzkumník - upravené porovnávání souborů s diakritikou při kontrole existence souboru při jeho přepsání - formát `utf-8 NFC vs NFD` (#58317-12, #58698).
- Webové stránky - opraveno přidávání prázdného `P` elementu na konec stránky (#58317-13).
- Webové stránky - opraveno načtení hodnoty `ckeditor_button_sizes` pro tlačítko typu `A` (#OSK674).
- Monitorování SQL - opravena správa životního cyklu měření `PreparedStatement`. Záznam se odstraní i při zavření před spuštěním měření a jednotlivé objekty `PreparedStatement` se rozlišují podle identity bez volání JDBC `hashCode()` a `equals()`. Souběžný přístup používá `ConcurrentHashMap` a atomický stav bez globálního `synchronized` bloku, takže vlákna nečekají na společný zámek a měření se nespojí ani při kolizi identitních hashů.
- Page Builder - opraveno zbytečné posouvání stránky nahoru/dolů pokud jste upravovali aplikaci ve stránce (#343).
- Page Builder - opraveno zobrazení nástrojové lišty pokud stránka neobsahuje žádnou sekci (#343).
- Page Builder - přidána možnost nastavit [šířku okna struktura](frontend/page-builder/settings.md) (#343)
- Administrace - opraveno zobrazení ikony zaškrtnutí u vybrané položky v nabídce automatického doplňování (#osk800).
- Zrcadlení struktury - [pracovní verze](redactor/apps/docmirroring/README.md#úprava-existující-web-stránky) již nepřepisuje zveřejněné překlady a [hromadné mazání](redactor/webpages/README.md#smazání-zrcadlených-stránek-a-- Přesun nevytváří duplicitní jazykové verze. Při přesunu složky se aktualizují generované a zděděné URL. Dočasná nastavení klonování a stav administrace zrcadlení se nesdílejí mezi souběžnými požadavky (#370).
- Vložení HTML kódu - prázdná aplikace již v editoru ani na stránce nezobrazuje poškozený text. Prázdná hodnota parametru `html` zůstává zachována (#407).

### Výkon

- Cluster - v [automatickém režimu](install/config/README.md#režim-auto) uzel po uložení změny přeskočí vlastní oznámení o obnově cache. Změny z jiných uzlů zpracuje i při shodném zkráceném jménu. Odesílatele označuje jméno uzlu a UUID instance v novém sloupci `cluster_refresher.node_source` s kapacitou 64 znaků (#428).
- Vícekrokové formuláře - zrychlené opakované kontroly polí během vyplňování (#58794).
- Optimalizované načítání skupiny šablon při zobrazení stránky a hledání volitelných polí. Skupina je uložena do cache a znovu použita bez potřeby jejího čtení z databáze (#311).

### Bezpečnost

- Thymeleaf - aktualizace z `3.1.5.RELEASE` na `3.1.7.RELEASE` opravuje chybu, která umožňovala obejít omezení při vyhodnocování výrazů v šablonách ([CVE-2026-136410](https://github.com/thymeleaf/thymeleaf/security/advisories/GHSA-2wmw-5fmc-m25v)).
- Aktualizované knihovny`org.json 20260719`, PostgreSQL JDBC aktualizován na `42.7.15`, MariaDB JDBC `3.5.11`, `json-smart` na `2.6.1`, Apache Commons Codec `1.23.0`, knihovna PDFBox na `3.0.8` a Swagger UI na @@ (#421).
- Počasí - import předpovědi odmítne XML s deklarací `DOCTYPE`. Pokud používáte vlastní zdroj v `weatherSourceApi`, musí poskytovat předpověď bez DTD (#421).
- Lokální AI - pro `ai.djl:api 0.36.0` přibyla výjimka Dependency Check pro `CVE-2026-129266`. WebJET AI rozbaluje a ověřuje modely vlastním kódem. Tokenizéry DJL dostávají již ověřené lokální soubory (#421).
- AI asistenti - vyhledávání ve statistice a grafy používání zobrazují pouze záznamy a asistenty aktuální domény (#58850).
- Webové stránky - mazání ověřuje práva ke všem zrcadleným stránkám au složek vyžaduje i `deleteDir`. [Zrušení zrcadlení](redactor/apps/clone-structure/README.md#zrušení-zrcadlení) kontroluje oprávnění pro celý podstrom včetně nakonfigurovaných omezení domény a uživatelských skupin (#370).
- Dependency Check - aktualizované knihovny `Jackson 2.22.3 → 2.22.4`, `Jackson 3.2.3 → 3.2.4` s opravou `CVE-2026-110879` a `undici 6.28.1 → 6.29.1` s opravou `CVE-2026-109383`. Aktualizace Jackson zpřísňuje kontrolu typů při polymorfní deserializaci; vlastní integrace používající názvy Java tříd v JSON je třeba ověřit (#385).
- Dependency Check - výjimky pro `CVE-2026-116802`, `CVE-2026-116803` a `CVE-2026-116804` v `DOMPurify 3.4.16` byly ověřeny a omezeny na přesný hash dodávaného `Swagger UI 5.34.0` bundle. Integrace ošetřuje HTML řetězce bez XHTML režimu, `IN_PLACE`, `SAFE_FOR_TEMPLATES` a zvracení DOM; její hook neodstraňuje uzly. Výjimky potvrzují nepoužití dotčených režimů, nikoli opravu knihovny DOMPurify (#385).
- Dependency Check - aktualizované knihovny `Hibernate Validator 9.0.0.Final → 9.0.2.Final` s opravou `CVE-2026-93879`, tranzitivní závislost `ASM 9.7.1 → 9.11.1` s opravami zpracování Java bytecode a závislost sestavení administrace `ip-address 10.7.1 → 10.7.4` s opravou `CVE-2026-111997`. Aktualizace nevyžadují změnu verze Java ani úpravu aplikačních API (#385).
- Dependency Check - doplněná výjimka pro `CVE-2026-104828` v `neko-htmlunit 4.5.0`, existující výjimka pro `CVE-2026-47842` byla znovu ověřena pro `spring-security-crypto 7.1.2`. Ověřené integrace nepoužívají `HTMLWriterFilter` ani staré AES API. Výjimky jsou omezeny na konkrétní verze; při změně integrací je třeba je přehodnotit. Nejedná se o opravu těchto knihoven (#385).
- Formuláře - zamezené přepsání šifrovacího klíče parametrem `encryptKey` v požadavku. Podvržený, prázdný nebo poškozený parametr nezmění šifrování uložených hodnot ani HTML podoby formuláře (#376).
- Node.js - verze pro vývoj a sestavení projektu v `.nvmrc` a `devcontainer` aktualizována na `22.23.4`, která opravuje zranitelnost Brotli dekodéru CVE-2026-111497. Lokálně iv build prostředích aktualizujte Node.js podle [návodu k instalaci](developer/install/README.md#rspack-build-js-css-a-pug-souborů) (#373).
- Web stránky - při ukládání se ověřují práva k původní stránce ik cílové složce při přesunu. Změnou ID a složky v požadavku nelze převzít cizí stránku (#373).
- Web stránky - název stránky a název v menu se čistí od nebezpečného HTML při ukládání i načítání (#373).
- HTML sanitizace - přidán sdílený `AllowSafeHtmlAttributeConverterWithSave` k čištění HTML při ukládání i načítání. Používá se na cestu z názvů složek ve stránkách a historii; ošetřeny jsou i starší JDBC zápisy.
- Datatabulky - při vykreslování odkazů a obrázků se escapují URL v HTML atributech, aby vložené uvozovky nemohly vytvořit další atribut. Samotná URL v datech zůstává nezměněna (#373).
- Dependency Check - aktualizované knihovny `Jackson 2.22.3/3.2.3`, `jsoup 1.23.2`, `logback-core/classic 1.6.5`, `slf4j-api 2.0.19`, `mariadb-java-client 3.5.10`, `postgresql 42.7.14`, `Swagger UI 5.32.15` (s `DOMPurify 3.4.13`), `moment 2.31.0` včetně statické kopie, @@CODE `brace-expansion 1.1.21/2.1.7/5.0.12`, `ip-address 10.7.1`, `http-cache-semantics 4.3.0`, `source-map-js 1.2.2`, `svgo 3.3.5`, `tar 7.5.21` a `undici 6.28.1`. Sestavení vyžaduje Node.js 20 nebo 22 a novější (#349).
- Dependency Check - přidány výjimky pro `kotlin-stdlib 2.4.0`, `webjet-ai/webjet-ai-local 2.0.4`, `spring-security-crypto 7.1.1`, `http-cache-semantics 4.2.0`, `fabric 5.2.4/5.5.2` a `jQuery 3.3.1` v testovací šabloně eshopu. Výjimky pro `ai.djl:api 0.36.0` a `tar 6.2.1` představují schválené přijetí zbytkového rizika. Podrobnosti jsou v `dependency-check-suppressions-project.xml` (#349).
- Přidána podpora generování `nonce` pro [Content-Security-Policy](sysadmin/pentests/README.md#content-security-policy-csp) hlavičku (#58533).
- AI asistenti - přidána ochrana před `prompt injection` útoky s oddělením systémových instrukcí od uživatelského obsahu a detekcí kódovaných vstupů (#58549).
- HTML sanitizace - `AllowSafeHtmlAttributeConverter` zachovává na všech dosud povolených HTML elementech atributy `role`, `aria-*`, `data-*`, `id`, `title`, `lang`, `dir` (`ltr`, `rtl` (`-1`, `0`). Umožňuje tak používat atributy přístupnosti a vlastní datové atributy (#317).
- Opravena kontrola práv pro náhled stránky, náhled HTTP hlaviček, nastavení složek galerie a historii a plánování konfiguračních proměnných.

### Dokumentace

- Přehled aplikací porovnává edice WebJET CMS a uvádí moduly Community pod licencí Apache 2.0. Názvy a popisy modulů v administraci se načítají z překladových klíčů (#406).
- AI skills - doplněn [přehled WebJET skillů](developer/guidelines/ai-skills.md#přehled-webjet-skills) s účelem a příklady použití. Stejná tabulka se automaticky přenáší do README distribuce `webjetcms/skills`. Export kontroluje úplnost seznamu (#376).
- Formuláře - doplněný návod [Šifrování formulářů](redactor/apps/form/encryption.md) s vytvořením a nastavením klíčů, dešifrováním záznamů, rozsahem ochrany a technickým popisem algoritmů (#376).
- Datatabulky - doplněné vysvětlení [upozornění na neuložené změny](redactor/datatables/README.md#upozornění-na-neuložené-změny) při obnovení nebo opuštění stránky a při zavření editoru tlačítkem Zrušit (#339).
- Vytvořena nová sekce [Přehled nových vlastností](sales/README.md) která obsahuje popisy nových vlastností a **funkcionalit WebJET CMS srozumitelným jazykem**, bez zbytečně technických formulací (#58505).
- Vytvořená sekce [Řešení problémů](sysadmin/troubleshooting/README.md) v manuálu pro provoz.

### Pro programátora

#### Průlomové změny

- Mapa kliknutí – ve stránkách včetně společných hlaviček a patiček vyhledejte výraz `sk.iway.iwcm.components.stat.StatApp` i cestu `/components/stat/heat_map_tracker.jsp`. Přeneste původní selektor `container` do příslušné šablony, odstraňte celé původní vložení aplikace a stránky publikujte. Měření zapněte volbou **Statistika + mapa kliknutí** v šabloně nebo skupině šablon. [Postup přechodu](redactor/apps/stat/heat-map.md#přechod-ze-staršího-komponentu)
- Formuláře - šifrovací klíč se u klasických formulářů a aplikací Formulář snadno načítá výhradně ze serverových nastavení formuláře. Pokud byl dosud zadán pouze v HTML poli `encryptKey`, přeneste jej do pole **Šifrovací klíč** v administraci. Parametr odeslaný návštěvníkům již šifrování neovlivňuje. Více v návodu [Šifrování formulářů](redactor/apps/form/encryption.md#nastavení-veřejného-klíče-pro-formulář) (#376).
- Databáze - minimální podporovaná verze je MariaDB 10.11 LTS nebo MySQL 8.4 LTS. Před aktualizací WebJET CMS na starším serveru aktualizujte databázi podle postupu jejího výrobce. Podrobnosti a požadavky aktualizovaného JDBC ovladače jsou v [návodu k instalaci](install/setup/README.md#základní-požadavky-na-server) (#349).
- Statistika – prohlížeče se po aktualizaci ukládají bez čísla verze, která se v dnešní době velmi často mění. Po nasazení této verze je třeba spustit migraci historických statistik na URL `/admin/v9/settings/stat-browser-migration/`, bez jejího dokončení zůstanou historické údaje rozděleny podle čísla verze prohlížečů (#303).
- Z administrace byla odstraněna závislost na knihovně [Vue.js](https://vuejs.org). Před aktualizací doporučujeme ověřit kompatibilitu vlastních aplikací. Velikost JavaScript souborů se zmenšila o cca 170kB, což má dopad také na rychlost inicializace administrace. Více v [sekci pro programátora](#další-změny).
- AspectJ - z distribuce byla odstraněna podpora `load-time weavingu` (`aspectjweaver` a `META-INF/aop-ajc.xml`); vestavěné aspekty se zpracují již při kompilaci, více v [sekci pro programátora](#další-změny). Při použití v MultiWeb instalaci můžete odstranit `-javaagent:/www/tomcat/.../aspectjweaver.jar` nastavení z `JAVA_OPTS` v aplikačním serveru (#290).
- Export obsahu pro Flash - odstraněna byla historická funkce generování XML souborů `/flash_xml/{docId}.xml` při publikování stránky. Konfigurační proměnná `exportFlash` již není podporována a její definování v `SpringConfig` funkci neobnoví (#293).
- Microsoft SQL Server - ukončena byla podpora verzí starších než 2012 a odstraněna konfigurační proměnná `mssqlUseOldTopQuery`. WebJET CMS vyžaduje Microsoft SQL Server 2012 nebo novější, starý způsob stránkování pomocí `TOP` již není podporován (#293).
- Formulář snadno a vícekrokové formuláře - upravené zobrazení `tooltip` z původního `i` elementu na standardní `button`. Je tak splněn požadavek na přístupnost - tooltip je dostupný myší i klávesnicí (#306).
- Galerie - metoda `sk.iway.iwcm.gallery.GalleryDB.resizePicture(String realPath, String dir)` vrací místo `void` výsledek zpracování typu `int`: `0` při úspěchu, jinak kód chyby. Po aktualizaci je třeba překompilovat závislý Java kód i JSP soubory, například vyčištěním pracovní složky konkrétní aplikace v Tomcat (#371).
- Vícekrokové formuláře - metody `validateStep` a `runStepInterceptor` rozhraní [FormProcessorInterface](custom-apps/apps/multistep-forms/README.md#rozhraní-formprocessorinterface) dostávají za `formName` nový parametr `FormSettingsEntity formSettings`. Pokud používáte vlastní Java třídu pro zpracování formulářů je třeba ji upravit a znovu zkompilovat. Nastavení již nemusí načítat podle jména formuláře, ale dostanete jej přímo (#364).
- Vícekrokové formuláře - identifikátor polí se již generuje z názvu s odstraněným HTML kódem (použije se pouze text). Pokud máte v názvu pole použité HTM formátování pro rádio skupiny, tak znovu uložte **všechny její možnosti**. Aktualizujte také podmínky a odkazy na změněné identifikátory (#396).

#### Další změny

- Font Awesome - společné CSS aktualizovány z verze 4.2.0 na 4.7.0, GridEditor používá stejné CSS a WOFF2 font z `/admin/skins/webjet8/assets/global/plugins/font-awesome/css/font-awesome.min.css`. Staré odkazy na CSS GridEditoru se pro přihlášené administrátory přesměrují na společné CSS (#405).
- Smazané starší nepoužívané soubory/obrázky, zkontrolujte si volání stránky 404 av případě potřeby si potřebné soubory nahrajte ze starší verze do vašeho projektu (#405).
- Datatabulky - tabulky nastavení mají společný prefix `dt_`: `dt_customfields`, `dt_fields` a `dt_tabs`. Stávající tabulka `custom_fields` se při aktualizaci automaticky přejmenuje se zachováním údajů; vlastní SQL dotazy je třeba upravit na `dt_customfields` (#58830).
- Datatabulky - třídy pro [systémová nastavení](developer/datatables/README.md#systémová-nastavení) volitelných polí, polí a karet byly přesunuty pod `sk.iway.iwcm.system.datatable.settings` do podbalíků `customfields`, `fields` a `tabs`. Vlastní kód a šablony používající tyto třídy vyžadují aktualizaci importů a úplných názvů tříd (#58830).
- Datatabulky - přidaný typ pole [`BUTTON_GROUP`](developer/datatables-editor/standard-fields.md#button_group) pro výběr jedné možnosti ze skupiny tlačítek. Používá styly administrace a podporuje i volbu **Bez změny** při třístavových nastaveních (#58830).
- SBOM - přidáno [generování společného seznamu Java a npm závislostí](developer/install/sbom.md) ve formátu CycloneDX JSON příkazem `ant -f ant/build.xml sbom`, včetně tranzitivních závislostí a validace reportu.
- [Centrální generátor novinek](developer/install/social-media-feed.md) po úspěšném publikování odstraní nepoužívané náhledy s 30denní ochrannou lhůtou. Zachová obrázky aktuálních příspěvků i záložních údajů pro výpadek zdroje (#358).
- Editor stránek - [nastavení nabídky Styly](frontend/examples/template-bare/README.md#vyhledávání-a-skupiny-stylů) podporuje metadata v komentářích `editor.scss` / `editor.css` pro kategorie a jejich ikony, vzájemně se nahrazující skupiny, povolené elementy a základní třídy zachovány. Nová nabídka je ve výchozím nastavení zapnuta; nastavením `ckeditor_styleComboEnabled=false` se obnoví původní výběr stylů (#OSK764).
- AI agenti - připravená distribuce WebJET CMS skills přes `npx skills`, včetně společných konvencí a nastavení projektových pokynů pro Codex, GitHub Copilot a Claude Code. [Návod](custom-apps/skills/README.md) popisuje instalaci, aktualizaci a použití ve starších klientských projektech. Pokyny v `AGENTS.md` a tematické reference v `.github/agents/` byly ověřeny podle aktuálního kódu; popisují používané frameworky, postupy vývoje a testování i rozdíly mezi jádrem CMS a klientskými projekty (#357).
- Dashboard - přidán registr widgetů, responzivní grid a REST rozhraní pro transakční ukládání nastavení do `user_settings_admin`. Stávající tabulka MySQL/MariaDB se při aktualizaci konvertuje na InnoDB. Používání popisuje [dokumentace úvodní obrazovky](redactor/admin/welcome.md), pozadí a označení prostředí její [konfigurace](admin/setup/configuration/dashboard.md). Pravidla vývoje, kontrakt a důvody rozhodnutí udržuje projektový skill `wj-dashboard-widget` v `.agents/skills/wj-dashboard-widget/` (#58806).
- Administrace - odstraněná závislost na [Vue.js](https://vuejs.org). Stromová pole, úvodní stránka, výběr oblasti obrázku a monitorování serveru používají nativní [web komponenty](developer/frameworks/web-components.md). Globální objekt `window.VueTools` ani balíky pro Vue již nejsou součástí administrace. Vlastní rozšíření je musí nahradit web komponenty nebo si Vue sestavit samostatně (#58722).
- AI asistenti - klientská logika nezávislá na poskytovateli pro OpenAI, Gemini a OpenRouter, zpracování streamů, typy požadavků/odpovědí a ochrana promptů byly vyčleněny do samostatného artefaktu `com.webjetcms:webjet-ai` a externího [repozitáře webjet-ai](https://github.com/webjetcms/webjetcmi/webjetcmi). WebJET CMS předává konfiguraci přes typovaný adaptér a nadále zajišťuje auditování, perzistenci a integraci uživatelského rozhraní. Jedná se o nekompatibilní změnu: původní CMS SPI pro vlastní poskytovatele a jeho transportní a streamovací podpůrné třídy byly odstraněny. Vlastní poskytovatelé je nutné migrovat na rozhraní `AiProvider` knihovny a CMS adaptér `LibrarySupportLogic` (#58670).
- AI poskytovatelé - vlastní implementaci lze [přidat do projektu](custom-apps/apps/ai/assistants/README.md) jako Spring bean `AiProvider` ; CMS ji automaticky spojí s vestavěnými poskytovateli. Konfigurace a pole editoru jsou soustředěny v jednom adaptéru `LibrarySupportLogic` /`AiAssitantsInterface`. Možnosti generování obrázků se načítají podle poskytovatele, modelu a operace z knihovny `webjet-ai`, takže se dynamicky zobrazí pouze podporovaný počet, rozměr, kvalita a poměr stran (#58694).
- Datové tabulky - přidán nový typ pole `OPTIONS` pro [dynamický seznam hodnot](developer/datatables-editor/standard-fields.md#options) v editoru. Každý řádek obsahuje dvě textová pole (klíč a hodnota), podporuje přidávání, odebírání a změnu pořadí pomocí `drag & drop` (#58517).

![](redactor/apps/multistep-form/form-item-editor-advanced.png)

- Datové tabulky - rozšířená funkcionalita pole typu [`OPTIONS`](developer/datatables-editor/standard-fields.md#options) o možnost přidat prázdnou hodnotu pomocí `allowEmptyOption` (#osk573).
- Datové tabulky - HTML editor [`QUILL`](developer/datatables-editor/standard-fields.md#quill) při úpravě zdrojového kódu odstraňuje nadbytečné prázdné odstavce (#osk573).
- Datové tabulky - HTML editor [`QUILL`](developer/datatables-editor/standard-fields.md#quill) zachovává vnořené obalové elementy `div`. Čištění prázdných odstavců se nově provádí pouze na konci ukládané hodnoty; prázdné odstavce mezi obsahem zůstávají zachovány (#osk782).
- Datové tabulky - přidán nový typ pole `ENUMERATION` pro [napojení na číselníky](developer/datatables-editor/standard-fields.md#enumeration) v editoru. Pole ukládá konfiguraci ve formátu `enumeration-options|ID_CISELNIKA|MENO_STLPCA_TEXTU|MENO_STLPCA_HODNOTY` a umožňuje nastavit zdroj hodnot (#58517).
- Datové tabulky - [výběr složky](developer/datatables-editor/field-json.md#možnosti-classname) přes pole `dt-tree-dir-simple` při omezených právech správně zobrazuje nastavenou kořenovou složku i neaktivní rodiče povolených složek a respektuje konfigurační proměnnou `fbrowserShowOnlyWritableFolders`. Přidaný atribut `data-dt-field-writableOnly` umožňuje omezit výběr pouze na složky s právem na zápis (#58317-17).

![](redactor/apps/multistep-form/form-item-editor-advanced-enum.png)

- AspectJ - historické aspekty `CloudFilter`, `SqlPerformance` a `AspectException` ve formátu `.aj` byly migrovány na Java třídy s anotací `@Aspect`. Gradle nejprve zkompiluje zdrojové kódy přes `javac`, který spustí anotační procesory Lombok/MapStruct, a plugin `io.freefair.aspectj.post-compile-weaving` následně zpracuje bajtový kód pomocí `AspectJ weaving`. Odstraněna byla duplicitní Ant/AJC kompilace i lokální kopie build knihoven; Ant balení používá výstup z Gradle a úlohy `Delombok`. `CloudFilter` používá `execution pointcut` a příslušný `advice` se při kompilaci vloží do `GroupsDB` a `DocDB`, takže se filtrování aplikuje i při volání z JSP zkompilovaných bez LTW. Byly doplněny regresní testy a aktualizována [dokumentace nasazení](developer/install/deployment.md#kompilace-java-a-aspectj) (#290).
- Logování - do [Logback MDC](https://logback.qos.ch/manual/mdc.html) doplněn atribut `sessionId` a přihlašovacího jména uživatele `userLogin` (#OSK526).
- Aktualizovaná knihovna [Tabler Icons](https://tabler.io/icons) na verzi 3.44.0, vyřešen problém se současným používáním `Outline` a `Filled` sad (#58509).
- Web stránky - pokud potřebujete mít prázdný první řádek v konfigurační proměnné `imageMagickCustomParams*` pro [nastavení vlastních parametrů](redactor/apps/gallery/README.md#vlastní-parametry-imagemagick) `ImageMagick` zadejte hodnotu `---`.
- Překladové klíče - upravené auditování chybějících překladových klíčů - vyloučené auditování pokud se později testuje, zda klíč skutečně existuje (#261).
- Testování - přidáno [automatizované nahrávání prezentačních videí](developer/testing/video.md) pomocí CodeceptJS a Playwright. Video scénáře vytvářejí kvalitní WebM výstup se syntetickým kurzorem, přirozenou dráhou pohybu a reprodukovatelným průběhem kliknutí. Mluvené slovo lze ze scénáře automaticky vygenerovat přes ElevenLabs API jako MP3 soubor s nastavitelným modelem a hlasem (#299).
- Konfigurace - ze tříd `Constants` a `ConstantsV9` byly odstraněny zastaralé konfigurační proměnné. Pokud je ve svém projektu používáte můžete si do vašeho `SpringConfig` přidat potřebnou definici:

```java
		setString("smsSendCmd", "", MOD_SMS,
				"Format pre odosielanie SMS, pre Orange:email e2sms@e2sms.orange.sk smtp.iway.sk tomas.kosec@interway.sk, pre T-Mobile:email sms.eurotel.sk obsidian.interway.sk");
		setString("smsSendInternational", "", MOD_SMS, "Format cisla pre SMS, moze mat hodnoty ++42, +42, 42");
		setInt("smsSendMaxlength", 140, MOD_SMS, "maximalna dlzka SMS spravy");
		setString("syncRemoteServer", "", "sync", "Adresa servera, s ktorym sa tento synchronizuje");
		setString("multilang", "", MOD_CONFIG, "overwrite string na ziskanie moznych hodnot MultilangDB");
		setBoolean("editorEnableXHTML", true, MOD_OBSOLETE, "xhtml mode for Struts framework");
		setBoolean("usrLogonRequireSMS", false, "user;security",
				"ak je true, tak prihlasenie na stranke vyzaduje SMS autorizaciu, vyzaduje nastavenie modulu SMS");
		setString("fbrowserFileEditor", "editarea", MOD_OBSOLETE, "typ editora suborov - normal, alebo editarea");
		setString("chartColors", "#5C5CF7,#F75C5C,#5CF75C,#FFC165,#E463E4,#A13600,#55FFFF,#FFAFAF,#B10505,#065BD8",
				"stat;config", "farby ciar a textov pre grafy statistiky (Open Flash Chart)");
		setString("mapGoogleLicense", "", "map", "predvoleny licencny kluc pre google mapy");
		setBoolean("magzillaChangeEmailRecipients", true, MOD_MAGZILLA,
				"flag ci sa v magzille pri commente k bugu zobrazi moznost zmenit komu sa posle email, alebo sa nezobrazi a maily sa poslu podla default nastaveni");
		setString("magzilla_mail_sufix", "interway.sk", MOD_MAGZILLA, "suffix emailu pre komunikaciu s magzillou");
		setString("magzilla_web", "", MOD_MAGZILLA,
				"base URL adresa pre magzilla stranky (napr. http://www.interway.sk/helpdesk)");
		setString("magzilla_attachments_dir", "/files/helpdesk/", MOD_MAGZILLA, "adresar pre prilohy magzilly");
		setString("mgz_mailbox", "INBOX", MOD_MAGZILLA, "udaje pre mail parser helpdesku - priecinok s inboxom");
		setString("mgz_user_name", "", MOD_MAGZILLA, "udaje pre mail parser helpdesku - prihlasovacie meno");
		setString("mgz_host", "", MOD_MAGZILLA, "udaje pre mail parser helpdesku - adresa POP3 servera");
		setInt("mgz_port", -1, MOD_MAGZILLA, "udaje pre mail parser helpdesku - port POP3 servera");
		setBoolean("mgz_use_ssl", false, MOD_MAGZILLA,
				"udaje pre mail parser helpdesku - pouzitie SSL pri pristupe k POP3 serveru");
		setString("mgz_password", "", MOD_MAGZILLA, "udaje pre mail parser helpdesku - heslo");
		setString("mgz_client_type", "pop3", MOD_MAGZILLA, "udaje pre mail parser helpdesku - typ pripojenia");
		setString("mgz_strings",
				"__________ Informacia od ESET NOD32 Antivirus|--\nS pozdravom|<br>--\n<br>|<pre class=\"moz-signature\"|<p class=MsoAutoSig>",
				MOD_MAGZILLA, "zoznam retazcov oddelenych znakom | za ktorymi sa povazuje sprava za ukoncenu");
		setString("mgz_subjects", "Re:|Fwd:|FW:", MOD_MAGZILLA, "prefixy, ktore sa odstranuje z predmetu spravy");
		setString("mgzManagerGroupName", "Prava-manazeri", MOD_MAGZILLA, "Nazov hlavnej skupiny manazerov");
		setString("mgzClientGroupName", "HD Klienti", MOD_MAGZILLA, "Nazov hlavnej skupiny klientov");
		setString("mgzSolverGroupName", "Prava-solveri", MOD_MAGZILLA, "Nazov hlavnej skupiny solverov");
		setString("mgzTesterGroupName", "Prava-testeri", MOD_MAGZILLA, "Nazov hlavnej skupiny testerov");
		setString("mgzManagerBugViews", "managerAllBugs,managerWaitingBugs,allNewBugs,allBugs,notSolvedBugs,solvedBugs",
				MOD_MAGZILLA,
				"predvolene pohlady bugov generovane do selectBoxu v MagZille pri parametri allowBugs=all, generuju sa do selectBoxu podla poradia - pre manazera");
		setString("mgzClientBugViews", "clientAllBugs,clientWaitingBugs,clientSolvedBugs", MOD_MAGZILLA,
				"predvolene pohlady bugov generovane do selectBoxu v MagZille pri parametri allowBugs=all, generuju sa do selectBoxu podla poradia -  pre klienta");
		setString("mgzSolverBugViews", "assignedSolverBugs,allNewBugs,notSolvedBugs,solvedBugs", MOD_MAGZILLA,
				"predvolene pohlady bugov generovane do selectBoxu v MagZille pri parametri allowBugs=all, generuju sa do selectBoxu podla poradia - pre solvera");
		setString("mgzTesterBugViews", "assignedTesterBugs,newTesterBugs,allTesterBugs,notSolvedBugs,solvedBugs",
				MOD_MAGZILLA,
				"predvolene pohlady bugov generovane do selectBoxu v MagZille pri parametri allowBugs=all, generuju sa do selectBoxu podla poradia - pre testera");
		setString("microsite_web", "", MOD_MICROSITE,
				"base URL adresa pre microsite stranky (napr. http://www.interway.sk/microsite)");
		setInt("KurzyDBCacheInMinutes", 60, "kurzy;performance", "default nastavenie poctu minut, pre KurzyDB");
		setBoolean("magmaSaveAttendance", false, "magma",
				"Nastavenim na true sa bude zaznamenavat prihlasenie pouzivatela do prace");
		setString("magma_defaultApproverEmail", "", "magma",
				"email adresa pre schvalovanie dovoleniek ak nie je nikto nastaveny");
		setString("magma_holidaysApproveCC", "", "magma",
				"CC email so spravou o schvaleni dovolenky (napr. email ekonomky)");
		setString("magmaCalendarLoginEnabled", "", "magma",
				"ciarkou oddeleny zoznam IP adries z ktorych sa zaznamena prichod a odchod do prace (aby sa nezaznamenal prichod do prace napr. z domu");
		setString("usersPositionListReport", "", MOD_MAGZILLA,
				"Pre helpdesk definuje zoznam pozicii zamestnanca, pre ktore sa budu generovat reporty. Jednotlive pozicie sa oddeluju znakom |.");
		setString("magma_meetingUserGroup", "", "magma",
				"Názov skupiny z ktorej sa budú zobrazovat pouzivatelia pri vytvarani schodzky");
		setString("magzilla_private_web", "", MOD_MAGZILLA,
				"interna base URL adresa pre magzilla stranky(napr. http://intra.iway.sk/helpdesk)");
		setString("magzillaNotifyOnTicket", "", MOD_MAGZILLA,
				"Zoznam bodkociarkou oddelenych zaznamov v tvare id ticketu:email napr. (5555:helpdesk@iway.sk;). Nasledne ak si pouzivatel prida ticket 5555 do kalendara, odosle sa mail na helpdesk@iway.sk");
		setBoolean("webdavActive", false, "webdav", "Určuje či je prístup cez WebDav aktívny");
		setString("webdavUrlPrefix", "webdav", "webdav", "Určuje prefix cez ktorý je WebDav pristupny napr 'webdav' ");
		setString("webdavSharedDirectories", "/css/;/jscripts/;/files/;/images/", "webdav",
				"Urcuje, ktore adresare su pristupne cez WebDav. Priklad : /images/;/files/;");
		setString("mgzAutoreplyWords", "Out Of Office|Automatická odpoveď|AutoReply", MOD_MAGZILLA,
				"Slovička, ktorými sa definujú autoreply maily v predmete správy. Takéto správy sa odstraňujú. Pokiaľ je hodnota prázdna, tak sa funkcia odstraňovania takýchto e-mailov vypne.");
		setString("magzillaAutomaticChangeStatus", "RIESI SA,In progress", MOD_MAGZILLA,
				"Automatická zmena statusu ticketu pri vytvorení nového záznamu do kalendára z prostredia helpdesk v intranete");
		setBoolean("dragDropUploadEnabled", true, MOD_OBSOLETE,
				"Povolenia Drag & Drop nahrávania súborov z desktopu do WebJETu vo FireFoxe");
		setBoolean("googleDocsEnabled", false, "Googel Docs",
				"Ak je nastavene na true, spristupni sa upload a otvorenie prilohy v ticketoch cez Google Docs.");
		setString("googleDocsConsumerKey", "", "Googel Docs",
				"Kluc pre domenu, cez ktoru sa bude ku Google Docs pristupovat. Ak je prazdne, Google Docs v tiketoch nie je pristupny.");
		setString("googleDocsConsumerSecret", "", "Googel Docs",
				"Secret pre domenu, cez ktoru sa bude ku Google Docs pristupovat. Ak je prazdne, Google Docs v tiketoch nie je pristupny.");
		setString("mgzBugErrorStrings", "bug,chyba", MOD_MAGZILLA, " Vyhladavane texty pri nefakturovanom case");
		setBoolean("zmluvyApprovEditChanges", false, "zmluvy",
				"Pokial je nastavena hodnota na true, tak editovanu zmluvu bude treba opatovne schvalit na publikaciu. E-mail o zmene sa posle schvalovatelom ci je hodnota true alebo false.");
		setBoolean("portalStartup", false, "portal", "Spustanie portalu pri starte WJ");
		setString("AngularCDNVersion", "2.0.0-beta.0");
		setBoolean("sassCompilerEnabled", false, MOD_CONFIG,
				"nastavenim na true, sa zapne kompilacia sass a scss suborov");
		setString("AngularCDNVersion", "", "angular", "Verzia angular.io ktora sa ma vlozit do stranky");
		setString("emailAttachmentsPublisher.pop3.host", "", "emailAttachmentsPublisher", "adresa na pop3");
		setString("emailAttachmentsPublisher.pop3.user", "", "emailAttachmentsPublisher", "pouzivatel na pop3");
		setString("emailAttachmentsPublisher.pop3.password", "", "emailAttachmentsPublisher", "heslo na pop3");
		setBoolean("zmluvyEnableVo", false, "zmluvy",
				"Ak je nastavena na true, tak sa budu zobrazovat aj skupiny pre verejne obstaravanie.");
```

- Datové tabulky - upravená validace povinných polí typu [`DATE` a `DATETIME`](developer/datatables-editor/standard-fields.md#date). Umožňuje to vymazat nastavenou hodnotu data nebo čísla v editoru - původně se při prázdné hodnotě zachovala hodnota v uložené entitě (#58770).
- Datové tabulky - validační chyba pole [`QUILL`](developer/datatables-editor/standard-fields.md#quill) zároveň zvýrazní okraj nástrojové lišty i editoru (#58770).
- Datové tabulky - při duplicitní hodnotě, pokusu vymazat či změnit záznam, na který odkazují další záznamy, prázdné hodnotě pro `NOT NULL` sloupec se zobrazí srozumitelnější chybová zpráva (#58770).

![meme](_media/meme/2026-40.jpg ":no-zoom")

## 2026.18

> WebJET CMS 2026.18 přináší **schvalování změn složek** s podporou víceúrovňového schvalování a **testování přístupnosti** integrované přímo do automatizovaných testů.
>
> V editoru stránek můžete nyní **maximalizovat dialogová okna** při nastavování aplikací, vkládání obrázků či odkazů. Nastavení aplikace zároveň získalo nové možnosti pro atributy přístupnosti (aria) a **vlastní CSS styly** zobrazení.
>
> V oblasti bezpečnosti přibyla **podpora přihlašování přes OAuth2/Keycloak/Google/Facebook** a **Přístupové klíče** (PassKey/WebAuthn), spolu s vylepšeními pro stabilnější provoz v klastrovém prostředí.

!>**Upozornění:** Verze určená pro `jakarta namespace`, vyžaduje aplikační server Tomcat 11, používá Spring verze 7. Před aktualizací [zkontrolujte požadavky](install/versions.md#změny-při-přechodu-na-jakarta-verzi).

### Průlomové změny

- Vyžadován je aplikační server Tomcat 11, verze 10 již není podporována (#58385).
- Odstraněné historické aplikace `/components/adresar/editor_component.jsp` a `/components/sharing_icons/editor_component.jsp`, které se již nepoužívaly. Chcete-li je nadále používat, stáhněte si z platformy [GitHub](https://github.com/webjetcms/webjetcms/tree/hotfix/2026.0-main/src/main/webapp/components) (#57409).

### Webové stránky

- Schvalování - přidáno [schvalování změn složek](redactor/webpages/approve/README.md) včetně schvalování vytvoření, editace a smazání složky. Schvalovatel obdrží email s přehledem změn a možností schválit nebo zamítnout změnu. Podporováno je i víceúrovňové schvalování (#58405).

![](redactor/webpages/approve/approve-group-page.png)

- Schvalování složek - v kartě `Na schválenie` přidány pod-karty `Dokumenty` a `Priečinky` pro oddělené zobrazení stránek a složek čekajících na schválení (#58405).
- Schvalování složek - přidáno zobrazení sloupce s datem schválení/zamítnutí a jménem schvalovatele v historii změn složek (#58405).
- Aplikace - přidána možnost nastavit [styly zobrazení aplikace](redactor/webpages/working-in-editor/README.md#karta-zobrazení). Můžete tak nastavit například odsazení aplikace ve stránce, šířku nebo různé styly zobrazení, ale také informace pro čtečku pro slabozraké návštěvníky (#osk418).

![](custom-apps/appstore/common-settings-tab.png)

- Editor stránek - do dialogového okna [Odkaz a Tlačítko](redactor/webpages/working-in-editor/README.md#tlačítka) přidána karta s rozšířenými nastaveními jako ID, titulek, popis pro čtečky (aria-label) a podobně (#osk115).
- Ninja - přidané pole `canonical` jako [volitelné pole Q](frontend/ninja-starter-kit/ninja-jv/page/README.md#informace-o-stránce) pro nastavení kanonické URL adresy stránky. V případě, že je pole prázdné, použije se URL adresa stránky. Hodnotu v šabloně získáte jako `${ninja.page.canonical}`. Přidá do URL parametr `page`, pokud existuje, pro zobrazení správné strany v seznamu novinek (#OSK149, #54273-88).
- Page Builder - opraveno přesouvání okna pro vložení bloků, opraveno překrývání výběru režimu editoru, zapracovány UX připomínky (#58353).
- Sjednocené používání nástroje `ImageMagick` pro změnu velikostí obrázků mezi galerií a `/thumb servlet` (#osk396).
- Přidána podpora vkládání obrázků ve formátu `webp` včetně zápisu při změně velikosti pomocí nativní knihovny `libwebp` přes `ImageIO` (#osk396).
- Přidáno konfigurační proměnné `imageMagickCustomParams*` pro [nastavení vlastních parametrů](redactor/apps/gallery/README.md#vlastní-parametry-imagemagick) `ImageMagick` operací podle typu operace a formátu obrázku (#osk396).
- Aplikace - doplněná možnost **maximalizovat a minimalizovat** okno pro **vkládání aplikací, obrázku, odkazů** atp. na stránku (#57409).
- Přidána podpora pro automatické obnovení všech provázaných (zrcadlených) stránek a složek z koše, když jedna z nich byla obnovena (#osk423).
- Složka - přidána možnost nastavit HTML kód nové stránky z lokálního Systém/Šablony složky, původně se seznam stránek četl podle konfigurační proměnné `tempGroupId` (#57409).
- Upravené názvosloví [volitelných polí](frontend/ninja-starter-kit/ninja-jv/page/README.md) pro SEO hodnoty (#228).
- Přidána ikona pro přesun [kurzoru na těžko dostupné místo](redactor/webpages/working-in-editor/README.md#vkládání-textu-na-těžko-dostupná-místa), jako například za poslední SVG ikonu v řádku a podobně (#osk105).

![](redactor/webpages/working-in-editor/wjmagicline-append.png)

### Aplikace

Předěláno nastavení vlastností aplikací v editoru ze starého kódu v `JSP` na `Spring` aplikace. Aplikace automaticky získávají také možnost nastavit [zobrazení na zařízeních](custom-apps/appstore/README.md#podmíněné-zobrazení-aplikace). Design je ve shodě se zbytkem WebJET CMS a datových tabulek (#57409).

- [Anketa snadno](redactor/apps/inquiry/inquiry-simple.md)

![](redactor/apps/inquiry/inquiry-simple-tab-basic.png)

- [Mapa](redactor/apps/map/README.md)

![](redactor/apps/map/map-editor.png)

- [Doporučení](redactor/apps/app-testimonials/README.md)

![](redactor/apps/app-testimonials/editor-style.png)

- [Předpřipravené bloky (HTMLBox)](redactor/apps/htmlbox/README.md)

![](redactor/apps/htmlbox/editor-block.png)

- Video - přidána možnost nastavit [CSS třídy pro poměr stran videa](redactor/apps/video/README.md#konfigurace), možnosti zobrazené v aplikaci se nastavují přes konfigurační proměnné `videoClasses`, `videoWrapperClass` a `videoItemClass` (#osk496).

### Formuláře

- Přidána karta [Statistika](redactor/apps/multistep-form/stat.md) pro zobrazení odpovědí formulářů ve formě grafů (#58333).

![](redactor/apps/multistep-form/stat-section.png)

- Pro vícekrokové formuláře přidán sloupec **Trvání vyplnění**, který zobrazuje jak dlouho trvalo vyplnění formuláře uživatelem (čas od jeho zobrazení po odeslání) (#58333).
- Vícekrokové formuláře - přidána podpora pro podmíněné zobrazení/validování položky formuláře na základě vytvořených podmínek. Více v části [Podmíněné zobrazení/validování položky](redactor/apps/multistep-form/README.md#podmíněné-zobrazenívalidování-položky) (#58477).

### Galerie

- Přidána možnost přesouvat složky galerie přímo v editoru změnou nadřazené složky. Podrobnosti naleznete v části [Správa struktury](redactor/apps/gallery/structure.md) (#58433).
- Vylepšené zpracování přesunu složek galerie s cílem zabránit vzniku neplatných odkazů. Více informací v části [přemístění složky Galerie](redactor/apps/gallery/structure.md#přemístění-složky-galerie) (#58433).
- Přidána podpora pro filtrování složek galerií podle aktuálního ale i původního/souborového názvu složky galerie ve stromové struktuře (#58445).
- Přidána podpora pro [zobrazení původního/souborového názvu složky](redactor/apps/gallery/structure.md#nastavení-zobrazení-stromové-struktury) galerie ve stromové struktuře. Jméno složky na disku může být jiné než hezké jméno zadané ve vlastnostech galerie (#58445).

![](redactor/apps/gallery/jstree-settings.png)

### Manažer dokumentů

- Přidáno zobrazení hodnoty **Globální Id** pro dokumenty (#58357).
- Přidána možnost zvolit dokumenty k zobrazení v aplikaci pomocí jejich `globalId` hodnoty ve vnořené tabulce, více v části [Karta - Vybrané dokumenty](redactor/files/file-archive/file-archive-app.md#karta---vybrané-dokumenty) (#58357).

### Přístupnost

- Přidáno [automatizované testování přístupnosti](developer/testing/a11y.md) pomocí knihovny `axe-core` v CodeceptJS. Scénáře pro vybrané části administrace kontrolují pravidla WCAG 2.0, 2.1 a 2.2 podle nastavených tagů (#58389).
- Zlepšená přístupnost / opraveno WCAG chyby na stránkách:
  - Přihlášení do administrace (#58389-2).
  - Úvod / menu položky / hlavička (#58389-3).
  - Zlepšené kontrasty barev v chybových zprávách a hlášeních (#58389-4).
  - Datové tabulky, editor (#58389-4).
- Rozšířené a11y testy o nové scénáře pro správce souborů, monitorování, statistiky, nahrávání souborů, správu uživatelů a správu webových stránek v administraci. Metoda `a11y.check()` podporuje parametr `context` pro omezení kontroly na konkrétní část stránky včetně vnořených `iframe` elementů (#58389-5).

### Jiné menší změny

- Galerie - přidána podpora průsvitnosti v `png/webp/gif` obrázcích při změně jejich velikosti, pokud se nepoužívá [ImageMagick](redactor/apps/gallery/README.md#možné-konfigurační-proměnné) (#osk396).
- GitHub pipeline - po `merge pull request` se automaticky vygeneruje příspěvek na sociální sítě pomocí LLM (GitHub Copilot / Google Gemini) a přidá se jako komentář k danému `pull request` spolu s případnými fotkami obrazovky z dokumentace (#177).
- Skripty - přidána možnost nastavit, zda se má skript vkládat v editoru stránek v režimu PageBuilder (#58349).
- Skripty - přidán atribut [Pořadí vkládání](redactor/apps/insert-script/README.md) pro nastavení pořadí vkládání skriptů v rámci stejné pozice. Výchozí hodnota pro stávající skripty je 10, u nového skriptu se automaticky nastaví na nejvyšší hodnotu + 10 (#osk387).
- Editor stránek - opraveno určení složky pro nahrávání obrázků/souborů u nové/ještě neuložené webové stránky s duplicitním názvem: složka nyní odpovídá skutečné URL adrese stránky včetně přípony `-2`, `-3` atd. (#58361).
- Zrcadlení struktury - přidána možnost generovat [odkazy na jazykové mutace](redactor/apps/docmirroring/README.md#nastavení-atributu-hreflang) v hlavičce stránky pomocí aplikace `hreflang.jsp`, odkazy obsahují atribut `hreflang` pro lepší SEO optimalizaci jazykových verzí.
- Stromová struktura - přidáno automatické posunutí na aktuálně zvolený prvek ve stromové struktuře (#58433).
- Aplikace - přidána možnost skrýt pole/karty v editoru aplikace pomocí konfigurační proměnné `appHideFields`. Více se dočtete v části [Skrývání polí/karet](custom-apps/appstore/README.md#skrývání-polikaret) (#58433).
- `imageradio` - ​​přidána možnost nastavit pole typu `imageradio` jako `disabled` (#58333).
- Design všech grafů v celém projektu byl předělán z tmavého na světlý režim pro lepší sladění designu (#58333).

![](developer/frameworks/charts/frontend/line-chart.png)

- Aplikace `Tooltip` přejmenovaná na Nápověda (#205).
- Statistika návštěvnosti - upravené filtrování podle složky. Uživatel může zvolit libovolnou složku iz jiných domén, pokud nemá omezená práva na složky nebo má-li právo **Zobrazit statistiku pro všechny složky** (#58453).
- Uživatelé - upravená možnost vidět všechny složky v nastavení **Práva na adresáře a stránky**, pokud má administrátor právo **Správa administrátorů**. Složky jsou zobrazeny iv případě, že administrátor má sám omezená práva na složky (#58453).

### Oprava chyb

- `imageradio` - ​​opraveno zobrazení pole typu `imageradio` v editoru datatabulky (#58333).
- Webové stránky - opraveno obnovení stránky, která byla vytvořena přes zrcadlení a neměla historický záznam, který se dal použít k obnovení (#208).
- Webové stránky - při obnovení stránky z koše se použije historická verze aby se zachoval její původní stav před vymazáním (#208).
- Tlačítko - opravena možnost nastavit vlastnosti tlačítka které je zakázáno (atribut `disabled=disabled`) (#209).
- Fotogalerie - opraveno vyhledávání ve složkách (#58433).
- Soubory - doplněné zachování `.min.js` a `.min.css` v názvu souboru při nahrání do `/files,/images` složek (#213).

### Výkon

- Upraven `PkeyGenerator` pro režim cluster `auto`. Metoda `allocate` obalená do transakce (`setAutoCommit(false)`) s opakováním při `deadlock`. Zlepšené získání bloku iv režimu cluster `auto`, čímž se snižuje počet přístupů do databáze a riziko `deadlock`. Navýšení a čtení hodnoty `pkey_generator` probíhá v jednom atomickém SQL dotazu, což zabraňuje přidělení stejného bloku více uzlům clusteru. Používají se databázově specifické SQL příkazy (#213):

| Databáze | SQL příkaz | Minimální verze |
| --- | --- | --- |
| MySQL | `LAST_INSERT_ID(expr)` | 3.23+ |
| MariaDB | `LAST_INSERT_ID(expr)` | 5.1+ (všechny GA) |
| Microsoft SQL Server | `UPDATE ... OUTPUT inserted` | 2005+ |
| PostgreSQL | `UPDATE ... RETURNING` | 8.2+ |
| Oracle | `RETURNING value INTO` | 10g+ |

- `SeoManager` a `ClusterRefresher` tolerují databázový `deadlock` při `UPDATE/DELETE` operacích bez chybového logu (#213).
- Režim cluster `auto` - ​​přidána konfigurační proměnná `clusterAutoRandomDelay` pro [náhodné zpoždění startu](install/config/README.md#režim-auto) některých úloh, aby se snížilo riziko souběžných databázových konfliktů mezi uzly clusteru (#213).

### Bezpečnost

- Přidán soubor `.github/SECURITY.md` se [odpovědným oznamováním zranitelností](sysadmin/responsible-disclosure/README.md) (#187).
- Aktualizované knihovny `AspectJ, Eclipselink, slf4j, GoPay` (#57793).
- Verze `SpringSecurity` zvýšena na verzi 7 (#56665).
- Přidána možnost přihlašování prostřednictvím [OAuth2/Keycloak/Google/Facebook...](install/oauth2/oauth2.md) (#56665).

<div class="video-container">
    <iframe width="560" height="315" src="https://www.youtube.com/embed/q8xs3qDq-G4" title="YouTube video player" frameborder="0" allow="accelerometer; autoplay; clipboard-write; encrypted-media; gyroscope; picture-in-picture" allowfullscreen></iframe>
</div>

- Odstraněny nepoužívané knihovny `lodash,pdfmake`, aktualizovaný seznam `dependency-check-suppressions`, opravena prvotní instalace (#204).
- Opraveno zpracování neplatného hesla při API/BASIC autentifikaci po přechodu na `Spring Security 7`, aby se chyba `password encoder` nepřeměnila na interní výjimku a požadavek byl korektně zamítnut (#58369).
- Přidána podpora přihlašování do administrace přes [Přístupové klíče](redactor/admin/logon.md#použít-přístupový-klíč) `PassKey/WebAuthn` (#58369).

![](redactor/admin/passkey-logon.png)

- Uživatelé - pokud vytváření nového uživatele nebo jeho editaci do pole heslo zadáte znak `*` vygeneruje se nové bezpečné heslo a zobrazí se vám v notifikaci (#58369).
- [Skupiny práv](admin/users/perm-groups.md) - přidána možnost nastavit příznak **Přístup ke všem adresářům web stránek** a **Přístup ke všem složkám souborového systému**, které při přihlášení přepíší sečtená práva z ostatních skupin a poskytnou uživateli neomezený přístup k web stránkám nebo souborům2 (#osk
- Aktualizovaná knihovna `Datatables.net/Editor` z verze `2.2.2/2.3.2` na `2.3.7/2.5.2` (#206).

### Dokumentace

- Upravený automatický překladač pro použití Google Translator API v3 (#58301).
- Anglická verze dokumentace nově přeložena (#58301).

### Pro programátora

- AI - nový `AI skill` pro opravu A11Y/WCAG chyb, stačí použít nástroj `/wj-accessibility`.
- Aktualizované závislosti na minimální požadavky pro Tomcat 11 (Tomcat 10 již není podporován). `Stripes` validace - upravené provádění EL výrazů z odstraněného `jakarta.servlet.jsp.el` na `jakarta.el` kvůli kompatibilitě s `jakarta.servlet.jsp-api:4.0.0` (#58385).
- Aktualizovaný způsob zobrazení API dokumentace na standard [OpenAPI 3.0](https://www.openapis.org/). Dokumentace je dostupná na adrese `/admin/swagger-ui/index.html` pro uživatele, kteří mají právo na editaci administrátorů (#57793).
- Administrace - změněn `build` souborů administrace z `webpack` na `rspack`, který je výrazně rychlejší (#206).
- Administrace - sjednocené generování `PUG` šablon pro `watch` a `prod`, odstraněné nepoužívané `npm` build závislosti a historické `webpack` skripty (#206).
- Administrace - doplněno automatické obnovení otevřené stránky při `npm run watch` po změně `JS/CSS/PUG` souborů (#206).
- Administrace - přidán skript `npm run analyze` s HTML reportem velikosti použitých knihoven (#206).
- Datatabulky - přidán nový typ události `DatatableColumnsEvent`, na který lze poslouchat a dynamicky upravit definici sloupců před inicializací tabulky. Více se dozvíte v části [Událost DatatableColumnsEvent](developer/backend/events-datatable.md#událost-DatatableColumnsEvent) (#58433).
- Doplněna knihovna `Jackson v3`, některé JSON objekty nemusí serializovat správně pokud nemají správné `Java Bean` jméno (např. `setcookieId` bez velkého `C`, nebo `set__rowNum__`). Nejlepší řešení je správně nastavit jméno proměnné, případně použít anotaci typu `@JsonProperty("__rowNum__")` i na `getter/setter` (#58369).
- Galerie - upravené volání knihovny ImageMagick, změněné API pro jeho volání na `ImageTools.executeImageMagick(...)` (#osk396).
- Grafy - nástroj/knihovna [chart-tool.js](../../src/main/webapp/admin/v9/src/js/libs/chart/chart-tools.js) pro práci s `amcharts` grafy byl aktualizován, přály se nové funkcionality, nové grafy a vylepšila.
- Grafy - přidána nová třída/knihovna [stats-by-charts.js](../../src/main/webapp/apps/_common/charts/stats-by-charts.js) pro rychlé vytváření celých sekcí statistik s využitím [chart-tool.js](../../src/main/webapp/admin/v9/src/js/libs/chart/chart-tools.js) pro vytváření grafů (#58333).
- Hlavičkové záložky - přidána podpora pod-karet přes funkci `WJ.headerSubTabs()` pro vnořené karty v seznamu Neschváleno ve webových stránkách (#58405).
- Odstraněna anotace `@Temporal` na datových sloupcích v databázových entitách, doporučené řešení je pro nové entity používat `java.time.*` typy. Zdá se, že Eclipselink/JPA správně detekuje typ `Date` jako datum a čas a anotace není nutná. Doporučujeme po aktualizaci zkontrolovat chování datových polí (#57793).
- Třída `PageListHolder/MutableSortDefinition` je ve Spring 7 `Deprecated`, jako přímou náhradu můžete použít naši implementaci `PagedListHolder/SortDefinition` z package `sk.iway.iwcm.system.datatable` (#57793).
- Webové stránky - obnovení z koše - doplněno [publikování událostí](developer/backend/events.md) `ON_RECOVER` a `AFTER_RECOVER` pro obnovu stránek a složek z koše (#161).
- Webové stránky - doplněna možnost upravit karty okně [Styl při použití PageBuilder](frontend/page-builder/blocks.md#podporný-javascript-kód) voláním funkce `window.pbBuildTabMenu`. Umíte tak pro zákazníka zobrazit jen relevantní karty a nastavení bloku (#58345).
- Webové stránky - doplněna možnost volat [vlastní funkci pro čištění HTML kódu](frontend/page-builder/blocks.md#podporný-javascript-kód) po vložení z `Microsoft Office` nebo při získání HTML kódu (#OSK49).
- `WebjetEvent` – přidána možnost nastavit uživatele typu `Identity` přímo do události. Vhodné při zpracování událostí, kde je potřebný uživatel, ale není dostupný `context` nebo `request` (#OSK423).
- `WJ.openIframeModal` - ​​přidána možnost přesouvat dialogové okno uchopením za hlavičku (drag & drop), maximalizovat/minimalizovat okno a definovat vlastní tlačítka v patičce přes parametr `buttons` (#58405).

![meme](_media/meme/2026-18.jpg ":no-zoom")

## 2026.0.x

> Opravná verze původní verze 2026.0.

- Bezpečnost - při zapnutém dvoustupňovém ověřování WebJET dokončí přihlášení do administrace až po ověření kódu. Platí to i po vynucené změně hesla.
- Bezpečnost - při zapnutí [dvoustupňového ověřování](redactor/admin/logon.md#nastavení-dvoustupňového-ověřování) WebJET ve výchozím nastavení vyžaduje aktuální heslo a kód z nové aplikace. Nastavením [`2factorAuthAllowEnrollmentWithoutPassword=true`](sysadmin/pentests/README.md#pravidla-hesel) vypnete požadavek na heslo pro všechny administrátory. Výměna zařízení vyžaduje kódy z původní i nové aplikace. Vypnutí vyžaduje kód z aktuální aplikace (#480).
- Administrace - u `2factorAuthEnabled=false` se odkaz na nastavení dvoustupňového ověřování nezobrazuje ani v původním rozhraní WebJET 8 (#480).
- Bezpečnost - při [obnově hesla](redactor/admin/password-recovery/README.md#ak-e-mail-nepřišel) v administraci iv zákaznické zóně WebJET kontroluje doménu v odkazu. **Bez důvěryhodné domény nevytvoří token ani neodešle e-mail.** Před aktualizací zkontrolujte [nastavení domén](sysadmin/pentests/README.md#pravidla-hesel). Další domény můžete povolit v konfigurační proměnné `passwordResetAllowedHosts`. Pokud je web dostupný pouze přes HTTP, v `httpServerName` uveďte také protokol `http://` (#480).
- Registrace uživatelů - pokud registrace vyžaduje potvrzení e-mailové adresy, WebJET před vytvořením účtu zkontroluje [doménu ověřovacího odkazu](sysadmin/pentests/README.md#pravidla-hesel). Bez důvěryhodné domény registraci zastaví. Platí to také pro vlastní šablony e-mailů.
- Bezpečnost - [Průzkumník](redactor/files/fbrowser/README.md) kontroluje hlavičku `Referer` i při stahování souborů. WebJET také blokuje interní přesměrování na JSP soubory ve složkách `/files`, `/images` a `/shared` (#479).
- Web stránky - WebJET již při požadavcích na adresy s příponou `.php` nebo `.asp` automaticky nehledá stejnojmenný soubor `.jsp`. Pokud váš projekt využíval tuto náhradu, nastavte pro původní adresy [přesměrování na novou adresu](redactor/webpages/redirects/README.md#přesměrování-cest). Virtuální adresy web stránek s těmito příponami zůstávají funkční (#479).
- Bezpečnost - zpřísněná kontrola domén v hlavičce `Referer` při ochraně před CSRF. V konfiguraci `xsrfReferers` se původní pravidlo `%pixlr.com` vztahuje už jen na `pixlr.com` a jeho subdomény. Pravidlo `%.google.%` povoluje pouze subdomény `google.com`, `google.sk`, `google.cz`, `google.at`, `google.hu`, `google.pl`, `google.de` a `google.com.ua`. Hodnota uložená v databázi se nemění. Další domény přidejte podle potřeby, například. `%.google.fr` (#478).
- Uživatelé - k importu uživatelů z Excelu musí mít administrátor alespoň jedno z práv `users.edit_public_users` nebo `users.edit_admins`. Vytvoření administrátora, aktualizace jeho údajů i změna členství ve skupinách vyžadují právo `users.edit_admins` (#478).
- [Hromadný email](redactor/apps/dmail/form/README.md) - opravena kontrola oprávnění při přihlašování do newsletteru. Přihlášení do newsletteru již neaktivuje stávající deaktivovaný uživatelský účet. Potvrzovací odkazy vytvořené před aktualizací pozbývají platnosti. Při nedokončených registracích může být nutný zásah administrátora. Při vlastních implementacích odhlašování doporučujeme používat evidenci odhlášených e-mailových adres prostřednictvím `EmailDB.addUnsubscribedEmail()` (#477).
- [Hromadný email](redactor/apps/dmail/campaings/how-sender-works.md) - **po aktualizaci WebJET ve výchozím nastavení nestahuje obrázky přes HTTP ani HTTPS.** Obrázky s absolutní URL a náhledy z `/thumb/` zůstanou v e-mailu jako externí odkazy. Chcete-li je nadále přikládat přímo do těla e-mailu, do výchozí prázdné konfigurační proměnné `dmailAllowedImageDownloadDomains` zadejte přesné názvy povolených domén oddělené čárkou. `www.example.sk,cdn.example.sk`. Pro náhledy z `/thumb/` povolte doménu stránky. Domény uvedené v `dmailWhitelistImageDomains` zůstávají ze stahování vyloučeny (#471).
- Administrace - při opakovaném zobrazování náhledů stránek s formuláři se v otevřené kartě mohla zobrazit chyba neplatného CSRF tokenu. Po prvním úspěšném ověření u AJAX požadavku se token uchovává odděleně od nových formulářových tokenů. Limit `csrfMaxTokensInSession` platí pro každý seznam samostatně (#450).
- Vyhledávání - opravený cíl formuláře a stránkování Lucene při chybějícím ID v relaci. Bez výrazu nebo jazyka vrátí doplňování prázdný seznam návrhů (#427).
- Vyhledávání - naplánované úlohy se po startu spouštějí až po dokončení inicializace WebJETu. Pokud je zapnuto provádění aplikací při indexování (`fulltextExecuteApps`) a Stripes není dostupný, existující Lucene index stránek se při pokusu o přeindexování zachová.
- `/thumb` - ​​opraveno generování náhledů u `ip=1/2`, když se v URL zadává pouze šířka nebo výška. Limit `imageMaxThumbsWidth` nebo `imageMaxThumbsHeight` se pro druhý rozměr ověří až po jeho výpočtu z poměru stran, před generováním obrázku. Formát klíčů cache a záznamů povolených rozměrů se nemění (#408).
- Vyhledávání - smazaná webová stránka se odstraňuje podle ID ze všech stávajících lokálních jazykových Lucene indexů i bez údajů v databázi nebo cache. Při zapnutém průběžném indexování se i po restartu uzlu clusteru zpracují zachované notifikace změn konkrétních stránek. Při chybě mazání se cluster notifikace nepotvrdí a zpracování se zopakuje (#403).
- Vyhledávání - příprava náhledu aplikace do indexu v rámci synchronizace clusteru připraví náhradní `request` objekt pro lepší způsob zobrazení aplikací pro index vyhledávání (#404).
- Vyhledávání - při odstraňování HTML značek se obsah nezkracuje již po 100 000 znacích. Maximální délku zpracovaného HTML určuje konfigurační proměnná `fulltextMaxHtmlLength` (výchozí 2 000 000 znaků). Při překročení limitu se zpracuje pouze začátek obsahu a zapíše se upozornění do logu. Optimalizované zpracování dlouhých atributů HTML značek (#404).
- Databáze - opraveno generování SQL podmínek `IN` a `NOT IN` s velkým počtem hodnot rozdělením seznamů na menší části. Odstraněny chyby při překročení limitu 1000 hodnot v Oracle databázi, například při načítání historie stránky nebo práci s rozsáhlým stromem složek. Maximální počet hodnot v jedné části určuje konfigurační proměnná `dbInClauseMaxItems` (výchozí 1000, v Oracle nejvýše 1000).
- Databáze - sjednocené datové typy v SQL skriptech pro nové instalace: PostgreSQL používá `TIMESTAMP WITHOUT TIME ZONE`, opraveno nesprávné použití `TIMESTAMP` v MariaDB a Microsoft SQL. Stávající databáze se automaticky nekonvertují (#399).
- Webové stránky - opraveno omezení hledání a nahrazování v názvech složek na vybraný strom složek a nastavení rodiče při opravě chybně smazaných složek během přesunu stránky do koše (#390).
- Kalendář událostí - opraveno filtrování podle více perex skupin při nastavení `perexGroupUseJoin=true` bez duplicitních událostí. Upraveno omezení počtu výsledků i pro Oracle a Microsoft SQL (#390).
- Webové stránky - opraveno zacyklení inicializace složek a kontroly plánovaného publikování při pomalém připojení k databázi (#337).
- Cluster - optimalizované zapisování změny v clusteru při startu nového uzlu (#337).
- Redis - zlepšený přenos informace o nahrávaném souboru v session (#342).
- Aplikace - opraveno respektování nastavení `domainName` v souboru `modinfo.properties` při zobrazení levého menu a ověřování přístupu k modulu včetně REST API. V nastavení práv se moduly filtrují podle domény pouze při oddělení uživatelů podle domén (MultiWeb nebo `usersSplitByDomain=true`), u společných uživatelů se zobrazují práva modulů ze všech domén.
- Bezpečnost - zpřísněná kontrola interních přesměrování při přihlášení, zobrazení stránky, odeslání [formuláře](redactor/apps/form/README.md#možné-konfigurační-proměnné) a zpracování [proxy](redactor/apps/proxy/README.md#zabezpečení). **Při aktualizaci zákaznických aplikací** zkontrolujte povolené cesty v `formMailAllowedForwardPaths` a `proxyAllowedForwardPaths`. Parametr `doShowdocAction` ve výchozím nastavení povoluje pouze `/usrlogon.do`. Další používané akce přidejte do `doShowdocActionAllowedPaths` jako přesné cesty `.do` oddělené čárkou bez parametrů (#475).
- Bezpečnost - opravena chyba v aplikaci [Atributy stránky](redactor/webpages/doc-attributes/README.md) (#476).
- Bezpečnost - opravena chyba při zpracování ZIP archivů (#472,#473).
- Bezpečnost - import konfigurace a archivu souborů ověřuje oprávnění příslušného modulu a ukládá dočasné soubory pod názvy přidělenými serverem. Náhled i potvrzení importu konfigurace používají pouze soubor nahraný v aktuální relaci. Čištění souborů odmítá cesty mimo adresáře WebJETu. Volba Statistika se přesunula na `/admin/update/cleanup.jsp` s oprávněním `modUpdate`.
- Bezpečnost - při hromadném nahrávání souborů se zpřísnila kontrola oprávnění a povolených typů souborů. Pokud selže nastavené odstraňování metadat, WebJET soubor neuloží a pokračuje v nahrávání ostatních souborů. Zároveň se opravilo mazání dočasných souborů a odstranila zastaralá podpora technologie Flash (#469).
- Bezpečnost - aktualizovaná knihovna `FreeMarker` z verze `2.3.34` na `2.3.35`.
- Bezpečnost - aktualizovaná knihovna `Hibernate Validator` z verze `6.2.5.Final` na `6.2.6.Final` s opravou `CVE-2026-93879`. Zachována kompatibilita s `javax.validation`.
- Bezpečnost - aktualizované závislosti sestavení administrace `PostCSS` z verze `8.5.12` na `8.5.23` a `source-map-js` z verze `1.2.1` na `1.2.2` s opravami `GHSA-r28c-9q8g-f849`, `GHSA-fxqj-rqcc-2cmp` a `CVE-2026-93749`.
- Bezpečnost - doplněné výjimky Dependency Check pro konkrétní HIGH nálezy v nepoužívaných funkcích `Moment, Vue SSR, DOMPurify, Neko, Spring` a pro nesprávné přiřazení XML chyby k použité verzi `jsoup`. Výjimky jsou omezeny na posouzené verze knihoven nebo hash Swagger UI; při zapnutí dotčených funkcí či zákaznickém rozšíření konfigurace je třeba je přehodnotit. Nejedná se o opravu těchto knihoven.
- Bezpečnost - aktualizované knihovny `Jackson Databind, Core, JAX-RS, JAXB` modul z verze `2.22.1` na `2.22.4` s opravou [CVE-2026-110879](https://github.com/FasterXML/jackson-databind/security/advisories/GHSA-m8x7-2 `Jackson Annotations` zůstává ve verzi `2.22`.
- Bezpečnost - doplněna výjimka pro [CVE-2026-116804](https://github.com/cure53/DOMPurify/security/advisories/GHSA-cg2g-xh64-v4q7) v konkrétním souboru Swagger UI. Použitá konfigurace DOMPurify nezapíná režimy potřebné ke zneužití této chyby.
- Aktualizovaná knihovna `swagger-ui` na verzi 5.34.0.
- Bezpečnost - opravená aplikační ochrana před [CVE-2025-22228](https://spring.io/security/cve-2025-22228/). Bcrypt hesla delší než 72 bajtů v UTF-8 při přihlášení nefungují a hlásí se jako nesprávné heslo. Při diakritice a dalších více bajtových znacích může jít io méně než 72 znaků. Platí to pro stávající i nová hesla, jejich ukládání se nemění a konverze se neprovádí. Uživatel musí použít obnovu zapomenutého hesla nebo reset administrátorem.
- Bezpečnost - aktualizované knihovny administrace `Lodash` z verze `4.17.21` na `4.18.1` a `PostCSS` z verze `8.5.2` na `8.5.12`. V rámci aktualizace PostCSS byla aktualizována i jeho závislost `Nano ID` z verze `3.3.8` na `3.3.20`.
- Bezpečnost - vypnutá kompilace výrazů SpringEL v Thymeleaf šablonách a ve výchozím nastavení i ve Spring jako ochrana před [CVE-2026-59283](https://spring.io/security/cve-2026-59283/). Standardní syntax šablon a povolená volání metod zůstávají podporovány, úprava šablon není nutná. U šablon s velkým množstvím opakovaně vyhodnocovaných výrazů může vykreslování trvat déle.
- Bezpečnost - vypnuté ukládání chráněných souborů z `/files/protected/` do cache prohlížeče a proxy serverů nastavením HTTP hlaviček před odesláním souboru. Opraveno nastavení délky odpovědi při odesílání celého souboru i jeho rozsahu, aby Spring Security zapsal bezpečnostní hlavičky včas.
- Bezpečnost - doplněné zdůvodněné výjimky v `dependency-check-suppressions.xml` pro zranitelnosti nevyužívaných částí Spring a pro zranitelnost ošetřenou výše uvedeným nastavením SpringEL. Výjimka pro [CVE-2026-22732](https://spring.io/security/cve-2026-22732/) zohledňuje výše uvedenou ochranu chráněných souborů a opravu odesílání souborů; představuje aplikační opatření a akceptované zbytkové riziko, nikoli opravu knihovny ani potvrzení bezpečnosti všech způsobů odesílání odpovědí. Výchozí odložené zapisování hlaviček Spring Security zůstává zachováno. Verze `Spring Framework 5.3.39` a `Spring Security 5.8.16` zůstávají zachovány.
- AI asistenti - při aktualizaci se modely OpenAI nahradí novějšími: `gpt-image-2` modelem `gpt-image-2.6-sunburst` pro generování a úpravu obrázků, `gpt-5`, `gpt-5-pro`, `o3` a `o3-pro` modelem `gpt-5.6-sol`, `gpt-5-mini` modelem @@ `gpt-5.6-luna`. OpenAI vypne původní textové modely 11. prosince 2026 a obrazový model 10. února 2027. Asistenti s původními modely Pro přejdou na standardní režim Sol.
- Datové tabulky - opraveno generování podmínek při filtrování polí odkazujících na jinou entitu. Textové vyhledávání se pro tato pole přeskočí, aby nevznikaly neplatné SQL podmínky (#397).
- Šablony - [Ninja objekt](frontend/ninja-starter-kit/ninja-jv/temp-group/README.md) `${ninja.temp.group.textPrefix}` vrátí prefix textových klíčů skupiny šablon. Dříve getter volal sám sebe a použití v šabloně skončilo chybou `StackOverflowError` (#409).
- Archiv souborů - administrace nyní nabízí správný název nastavení `fileArchivCacheTime`, které určuje, jak dlouho archiv uchovává v cache například historii verzí souboru. Hlavní seznam souborů aplikace načítá přímo z databáze. Výchozí doba je nadále 120 minut. Vlastní hodnota pod správným názvem fungovala i před opravou a nastavení pro konkrétní metodu má přednost. Pokud jste zadali hodnotu pod původním názvem `fileArchivatorCacheTime`, zadejte ji pod názvem `fileArchivCacheTime` (#411).
- Soubory - opravený název konfigurační proměnné `elfinderMetadataAutopopup`, která po nahrání souboru automaticky zobrazí dialog metadat. Proměnná byla deklarována s překlepem jako `elfinerMetadataAutopopup`, který se nikde nečetl, proto její změna v administraci neměla efekt. Výchozí hodnota `false` zůstává. Pokud jste si nastavili proměnnou s překlepem, nastavte místo ní `elfinderMetadataAutopopup` (#410).
- Opraveno zacyklení při HTTP přesměrování během stahování souborů, načtení nastavení uživatele, inicializaci generátoru primárních klíčů a obnově cache souborů uložených v databázi. Doplněny ukončovací podmínky opakovaných pokusů. Pokud generátor primárních klíčů zůstane nedostupný i po jednom pokusu o vytvoření záznamu a obnovení paměti cache, metody `PkeyGenerator.getNextValue(String)` a `getNextValueAsLong(String)` vyhodí `IllegalStateException`. Volající musí přerušit operaci vyžadující identifikátor a předat chybu svému zpracování výjimek (#412).
- Menu - opraveno generování atributu `class` na položce `<li>` při použití nastavení Menu Info (`menuInfoDirName`). Třída `menu-info-li` se přidává k ostatním CSS třídám položky.
- Manažer dokumentů - při úpravě metadat i při nahrání nového souboru se zachová název složky včetně předložek, například `-pre-`.
- Číselníky - po přidání, úpravě, importu nebo smazání položky či typu číselníku v administraci se vymaže cache položek (#447).
- Databáze - metody `DomainRedirectDB.getRedirectBySourceDomain`, `getRedirectByDestDomain` a `GdprRegExpDB.getAllRegexpString` čtou údaje bez otevření vlastní transakce, předejde se tím chybě `Transaction is currently active` (#447).
- Konfigurace - opraveno automatické provedení naplánovaných změn opravením nastavení úlohy `ConfPreparedPublisher` (#446).
- Bezpečnost - zpřísněná kontrola oprávnění při ukládání obrázků do galerie, správě událostí v kalendáři a synchronizaci webových stránek. Při rozdělení uživatelů podle domén jsou dostupné pouze účty aktuální domény. Pokud skupina vyžaduje schválení správcem, účet již nelze aktivovat samotným odkazem z e-mailu.
- Registrace uživatelů – Při prázdném poli Uživatelské skupiny (`groupIds`) v registračním formuláři již WebJET uživatele automaticky nepřidá do skupiny s ID 1. Pokud schválení registrace nebo ověření e-mailové adresy vyžadovala pouze tato skupina, WebJET může tento krok vynechat. Automatické přiřazení zachováte výběrem skupiny s ID 1 v nastaveních formuláře (`groupIds=1`).
- Uživatelé - pokud selže uložení hesla, metoda `UsersDB.saveUser()` nyní vrátí `false` a nezavolá metodu nastavenou v konfigurační proměnné `userAfterSaveMethod`. Při vlastních integracích počítejte s tím, že ostatní změny profilu již mohou být uloženy v databázi (#468).

## 2026.0.40

> Opravná verze původní verze 2026.0.

- Proxy - opraveno použití nastavené HTTP/HTTPS proxy včetně výjimek a autentifikace při překladu přes DeepL, voláních AI asistenta, stahování přes `Tools.downloadUrl`, v proxy modulu a při generování offline verze (#331).
- Webové stránky - opraveno ukládání web stránky s mezerou na konci URL adresy (provede se odstranění prázdných znaků) (#OSK650).
- Webové stránky - opravené zacyklení nepublikované stránky pokud URL nekončí na znak `/` - ​​konfigurační proměnná `virtualPathLastSlash=false` (#OSK684).
- Manažer dokumentů - přidáno smazání cache paměti po publikování nové verze souboru (#TB2754).
- Multiweb - opravena možnost smazat nebo upravit doménové přesměrování, které obsahuje `http/s` prefix (#58317-15).
- Galerie - v editoru aplikace se mezi vizuálními styly zobrazují pouze JSP soubory ze složek `/components/{INSTALL_NAME}/gallery` a `/components/gallery`, bez duplicitních položek (#58317-16).
- Vložení HTML kódu - v náhledu aplikace v editoru webových stránek se pro obsah tvořený pouze elementy `script` zobrazí zdrojový kód namísto prázdného obsahu (#OSK625).
- Video - opraveno zpracování YouTube odkazů s dalšími URL parametry včetně času spuštění videa (`t` nebo `start`). Parametry se správně spojí s nastavením přehrávače bez duplicitního znaku `?` (#OSK714).
- Formulář snadno - opraveno zpracování názvu formuláře pokud název obsahuje tvrdou mezeru nahrazenou podle `editorSingleCharNbsp` (#TB2763).
- Bezpečnost - zpřísněné ověřování odkazu na obnovu zapomenutého hesla. Ověřovací záznam se kontroluje pro vybraný uživatelský účet i při vlastním způsobu odesílání, respektuje časovou platnost a po použití se zneplatní pro všechny účty zahrnuté v žádosti (#292).
- Bezpečnost - zpřísněné ověřování oprávnění při práci se záznamy v administraci (#295).
- Bezpečnost - zpřísněná kontrola práv na složku při nahrávání souboru do administrace a její přepsání pokud soubor existuje.
- Bezpečnost - zpřísněná kontrola oprávnění při obnově historické verze souboru (#295).
- Bezpečnost - zpřísněná kontrola oprávnění při správě blogerů (#295).
- Bezpečnost - zpřísněná validace názvů databázových sloupců při dynamickém uspořádání a filtrování. **Upozornění:** veřejné API již v parametrech uspořádání nepodporují vlastní SQL výrazy, používají se pouze bezpečné názvy sloupců nebo dostupné pojmenované konstanty (#294).
- Bezpečnost - [zabezpečený koncový bod `row-reorder`](developer/datatables/README.md#pořadí-uspořádání-řádků) datových tabulek. Povoleno je měnit pouze numerické pole označené `DataTableColumnType.ROW_REORDER`, přičemž se kontrolují oprávnění pro každý záznam i dodatečný rozsah celé dávky pomocí `checkRowReorderScope`. U formulářů se ověřuje příslušnost k formuláři a kroku i přístup uživatele; neplatný požadavek se neuloží (#295).
- CKEditor - doplněna možnost [konfigurovat pravidla čištění obsahu](frontend/setup/ckeditor.md#čištění-html-kódu-při-vložení-z-wordexcel) při vložení z Word/Excel. **Upozornění:** výchozí čištění nově odstraňuje i atribut `nowrap` z buněk `TD` a CSS třídy s atributy `align` a `valign` z buněk `TH` (#300).
- Distribuce - zmenšená celková velikost Maven artefaktů na přibližně 65 MB zapnutím komprese, optimalizací náhledů aplikací a bloků Page Builder/GridEditor/HTMLBox a odstraněním nepoužívaných souborů administrace. Přidán skript [`npm run scr:optimize`](../../src/test/webapp/README.md#optimize-appstore-screenshots-and-image-previews) pro optimalizaci náhledových obrázků (#58790).

## 2026.0.28

> Opravná verze původní verze 2026.0.

!> Upozornění: po aktualizaci zkontrolujte funkčnost generování `/thumb` obrázků a [nastavení povolených rozměrů](frontend/thumb-servlet/README.md#omezení).

- Web stránky - zrušeny [plánované verze](redactor/webpages/history.md) jsou v historii zobrazeny přeškrtnutým písmem a nelze je smazat (#58573).
- Archiv souborů - upravená úloha na pozadí pro publikování souborů - z důvodu práv se neprovádí na veřejném uzlu (#246).
- Úlohy na pozadí - přidána možnost spustit [úlohu na pozadí](admin/settings/cronjob/README.md) pouze na uzlech v plné konfiguraci nebo na veřejných uzlech (#246).
- Generátor primárních klíčů - doplněna automatická oprava jmen tabulek a názvů sloupce s primární hodnotou (#246).
- Bezpečnost - opravené chyby Local File Inclusion, kontrola nahrávaných souborů a RCE. Děkujeme Josef Korbel (Citadelo) za nahlášení těchto zranitelností (#252).
- Bezpečnost - přidána [kontrola povolených rozměrů](frontend/thumb-servlet/README.md#omezení) generování `/thumb` obrázků, první měsíc v režimu učení a následně po restartu WebJETu v režimu kontroly (#259).
- Bezpečnost - aktualizované knihovny `jackson-annotations` (2.22), `jackson-databind` (2.22.0), `logback-core/classic` (1.5.37) a `tink` (1.22.0). Z důvodu zpětné kompatibility v opravné verzi nebyla realizována migrace `Apache HttpClient` z 4.x na 5.x, ale WebJET se typicky připojuje na bezpečné/vnitřní API/domény (#264).
- Aktualizované přemosťovací knihovny `slf4j-api`, `jcl-over-slf4j` a `log4j-over-slf4j` na verzi `2.0.18`. Zároveň jsou v `dependency-check` potlačeny falešně hlášené zranitelnosti `CVE-2020-9493` a `CVE-2022-23307`, které se týkají původního `Apache log4j 1.2.x`, ne přemostění `log4j-over-slf4j` (#264).
- Aktualizovaná knihovna `swagger-ui` na verzi 5.32.8 (#264).
- JPA - opraveno vícenásobné ukončení databázové transakce při importu přesměrování (#256).
- `/thumb` - ​​opraveno generování obrázku u `ip=1/2` a nulové velikosti `w/h` parametru (#58317-10).
- Hromadné úpravy - upravené hledání/nahrazení více řádkového HTML kódu v `replaceall` skriptu (#262).
- Cluster - upravené nastavení CSRF tokenů v `session` tak, aby se změna distribuovala i v `redis` (#265).

## 2026.0.25

> Opravná verze původní verze 2026.0.

!> Upozornění: po aktualizaci zkontrolujte funkčnost všech formulářů. Pokud některý nelze odeslat, uložte znovu jeho nastavení.

- AI asistent - upravené získání odpovědi při použití `reasoning` v OpenAI (#244).
- AI asistent - doplněná propagace smazání cache do uzlů clusteru při úpravě asistenta.
- Apache Tomcat - ve verzi `9.0.118/11.0.22` bylo změněno chování získání seznamu Java tříd což má za následek nefunkčnost `Stripes Framework`. Upravená verze filtruje nesprávné verze souborů aby start proběhl korektně. Do staršího projektu můžete přenést přímo třídu [VFS.java](https://github.com/webjetcms/webjetcms/blob/main/src/main/java/net/sourceforge/stripes/vfs/VFS.java), zkompilovat ji ve vašem projektu a použít bez potřeby aktualizace.
- Bezpečnost - opravena možnost nastavit [jméno HTTP hlavičky pro získání IP adresy](sysadmin/pentests/README.md#konfigurace) přes proměnnou `xForwardedForHeader`.
- Bezpečnost - opravené chyby Local File Inclusion, kontrola nahrávaných souborů a RCE. Děkujeme Josef Korbel (Citadelo) za nahlášení těchto zranitelností (#252). Možné dočasné řešení bez aktualizace celého WebJET CMS je:
  - smazat nebo [aktualizovat](https://github.com/webjetcms/webjetcms/blob/main/src/main/webapp/components/grideditor/phantom/phantom_sablona_ajax.jsp) soubor `/components/grideditor/phantom/phantom_sablona_ajax.jsp`
  - pokud máte WebJET CMS novější než `2025.52` do konfigurační proměnné `pathFilterBlockedPaths` přidat hodnotu `,/components/grideditor/phantom/`
  - pokud máte WebJET CMS novější než `2025.52` můžete [globálně pro celý server](install/external-configuration.md) do `JAVA_OPTS` přidat systémovou proměnnou:

```txt
-Dwebjet.pathFilterBlockedPaths=.DS_Store,debug.,config.properties,Thumbs.db,.git,.svn,/WEB-INF/,./,/components/grideditor/phantom/
```

- Bezpečnost - přidán CSRF token pro formulář při vypnuté SPAM ochraně (#245).
- Bezpečnost - každé odeslání formuláře kontroluje nastavení formuláře v databázi, pokud se nenajde formulář nelze odeslat. Původní verze toto kontrolovala pouze na veřejných uzlech clusteru, nyní se to kontroluje bez ohledu na cluster. V případě potřeby vypnete funkčnost nastavením konfigurační proměnné `formAllowOnlyExistingFormsOnPublicNode` na hodnotu `false` (#245).
- Bezpečnost - opravena možnost získání administrátorského účtu při generování offline verze (#245).
- Formulář snadno - upravená pole pro zadání názvu pole a tooltipu na jednořádkový WYSIWYG editor, aby výsledek neobsahoval `P` element (#244).
- Galerie - opraveno vytvoření záznamu v databázi při kopírování souborů v průzkumníku. Záznam se nevytvoří pro `o_` a `s_` obrázky (#58317-9).
- Manažer dokumentů - doplněné filtrování souborů podle dat platnosti (není-li platný rozsah dat, nezobrazí se) a souborů které nemají nastavený atribut zobrazovat (#233).
- Video - aktualizovaná knihovna `videojs` pro přehrávání lokálních audio/video souborů z verze 6.2.0 na verzi 8.23.6 (#233).
- Video - opraveno nastavení odkazu na lokální audio/video soubor při editaci již vložené aplikace (#233).
- Výkon - přidán index v tabulce `emails` podle `click_hash` pro lepší výkon v Oracle databázi (#244).
- Web stránky - doplněné zobrazení `mp3` souborů ve výběru Média všech stránek/Videa (#233).
- Web stránky - povoleno vkládání souborů typu `svg,webp,mp3` pokud uživatel nemá povoleno právo Kompletní menu v editoru, hodnota nastavená v konfigurační proměnné `FCKConfig.UploadFileTypes[Basic][image]` (#233).

## 2026.0.18

> Opravná verze původní verze 2026.0.

- Administrace - doplněné přesměrování po přihlášení pokud původní cesta začíná na `/components` a obsahuje `/admin` (#58317-4).
- Aktualizace WebJETu - opravené odkazy na dokumentaci.
- Bannerový Systém - opraveno načtení seznamu skupin v Microsoft SQL.
- Bezpečnost - přidána možnost [deaktivovat aplikaci](sysadmin/pentests/README.md#deaktivace-aplikace), aby nebyla dostupná. Umíte tak vypnout aplikace jako Zálohování systému, Restartovat a podobně, pokud nasazujete přes `CI-CD` službu a dané aplikace nemají využití, nebo nejsou žádoucí z bezpečnostních důvodů.
- Bezpečnost - aktualizován `Swagger UI` a výjimky pro `dependencyCheckAnalyze` (#58317-6).
- Bezpečnost - aktualizované knihovny `log4j,pdfbox,thymeleaf,postgresql` (#58317-6,#226).
- Bezpečnost - přidána ochrana před brute force útoky na 2FA tokeny. Při neúspěšných pokusech se IP adresa dočasně zablokuje - stejně jako při přihlašování heslem (#222).
- Bezpečnost - generované PDF soubory více neobsahují v meta datech `Creator/Producer` informace o generátoru `PD4ML`. Hodnota se stahuje z konfigurační proměnné `pdfAuthorName`. Čištění metadat je řízeno proměnnou `metadataCleanFiles` (výchozí hodnota `pdf-gen`) (#222).
- Bezpečnost - opraveno zpracování chyby prázdného hesla (#222).
- Datové tabulky - opravena možnost zavření editoru ve vnořeném modálním okně (#OSK303).
- Dotazníky - opraveno ukládání dotazníku při použití databáze Oracle nebo Microsoft SQL (#217).
- Galerie - opraveno uložení nastavení galerie pro složku na disku (bez záznamu v databázi) v Oracle DB.
- Galerie - přidána konfigurační proměnná `metadataRemoveMinFileSize` pro nastavení minimální velikosti souboru v bajtech, pod kterou se přeskočí odstraňování metadat (#osk378).
- GDPR - mazání dat - opraveno mazání formulářů v Oracle/PostgreSQL databázi (#224).
- Hromadný email - opraven přenos příjemců při duplikování kampaně v Oracle DB (#54273-82).
- Hromadný email - opraveno nahrazení externích odkazů, které obsahují více URL parametry v emailu (#54273-83).
- Média - opravena kontrola oprávnění při přidávání médií do neuložené web stránky uživatelům bez práva na všechna média (#58317-6).
- Manažer dokumentů - opraveno smazání indexu souboru při uložení, pokud soubor již není platný. Opraveno iniciální SQL pro nastavení indexování souborů pokud se soubor nemá zobrazovat (#227).
- Multiweb - opraveno nastavení domény po přihlášení (#58317-03).
- Multiweb - opraveno používání doménových aliasů při použití externích složek - nastavena konfigurační proměnná `cloudStaticFilesDir` (#58317-4).
- Překladové klíče - opraveno nastavení prázdných hodnot při vytvoření nového záznamu a odsazení polí s původní hodnotou (#56845).
- Průzkumník - opraveno nahrávání více souborů přes drag & drop (#58317-2).
- Volitelná pole - opraveno zobrazení hodnot (namísto ID) a filtru (výběrové pole namísto textového pole) pro výběrová pole, číselníky a výběr web stránky (#58421-0).
- Webové stránky - opraveno odstranění diakritiky při nahrání obrázku do editoru přes drag&drop (#58361).
- Webové stránky - Page Builder - při vytvoření nové stránky se použije hodnota nastavená v poli HTML kód nové stránky složky. Stránka tedy nemusí být prázdná, ale může obsahovat připravené bloky (#osk378).
- Webové stránky - Nastavení bloku - opraveno nastavení pozadí a pokročilých nastavení (#TB2456).
- Webové stránky - opraveno smazání složky z koše při multiweb instalaci (#58317-03).
- Webové stránky - sladěné získání seznamu šablon mezi web stránkami a složkami (#58317-03).
- Webové stránky - opraven přenos dat publikování při náhledu web stránky a přesměrování při vlastnostech bloku (#osk412).
- Webové stránky - opravena chyba získání [šablony pro mobilní zařízení](frontend/templates/templates.md#zobrazení-pro-specifické-zařízení) v MultiWEB instalaci při shodě jmen šablony v různých doménách (#58317-5).
- Webové stránky - opraveno ukládání stránky, která má kopie ve více složkách a zároveň je použito zrcadlení stránek (#58317-7).
- Webové stránky - Ninja - doplněný atribut `${ninja.temp.lngIsoUnderscore}` s kódem jazykové mutace ve formátu `sk_SK` místo `sk-SK` (#217).
- Webové stránky - opravená uzavírací značka `</link>`, správně nahrazená za `/>`, protože `link` je prázdný element (#osk498).
- Webové stránky - opravena chyba odstranění časové složky při nastavení data konání (#54273-89).
- Webové stránky - přidána možnost [nastavit JavaScript funkci](frontend/setup/config.md) pro `target="_blank"` odkazy, ve výchozím nastavení na `return openTargetBlank(this, event)`. Hodnota se nastavuje v konfigurační proměnné `editorTargetBlankFunction`, pokud je nastaveno na prázdnou hodnotu `onclick` funkce se nenastaví (#225).
- Hromadný email - opraveno vytváření kampaní a emailů při duplikování kampaně (#58649).

Jakarta verze:

- Aktualizovaná knihovna `Spring Security` z verze 6 na verzi 7 (#43144).

## 2026.0

> **WebJET CMS 2026.0** přináší vylepšenou verzi nástroje **Page Builder** pro tvorbu **komplexních web stránek**. V blocích lze **vyhledávat a filtrovat** na základě značek, snadno tak najdete vhodný blok pro vložení do stránky. Přidány byly nové funkce jako **rozdělení sloupce**, **vkládání více sekcí najednou** a **stále zobrazené tlačítko pro přidání nové sekce** pro rychlé rozšíření obsahu stránky.
>
> Podpora **PICTURE elementu** umožňuje zobrazovat **různé obrázky podle rozlišení obrazovky** návštěvníka, čímž se zlepšuje vizuální zážitek na různých zařízeních. Navíc lze vkládat **vlastní ikony** definované ve společném SVG souboru, což přináší větší flexibilitu v designu.
>
> Nový nástroj pro **tvorbu formulářů** umožňuje snadno vytvářet **víceleté formuláře** s možností programové validace jednotlivých kroků a možností **potvrzení platnosti emailové adresy** pomocí zaslaného kódu. Vyhnete se tak vyplnění formulářů různými roboty.

!> Upozornění: verze **2026.0** je poslední verze pro aplikační server Tomcat 9 s využitím `javax namespace`. Od verze `2026.18` WebJET CMS vyžaduje **Tomcat 11** a používá balíky `jakarta`. Změna z `javax` na `jakarta namespace` je důsledkem předání `Java EE` specifikací z Oracle do `Open Source/Eclipse Foundation`, kde projekt pokračuje pod názvem `Jakarta EE`. Tato změna vyžaduje aktualizaci aplikačního serveru, protože verze Tomcat 10 a novější již používají výhradně `jakarta namespace` pro všechny `Java EE` API. Aktuální seznam dostupných verzí naleznete v [sekci instalace](install/versions.md).

### Průlomové změny

- Aktualizované knihovny `commons-lang,displaytag`, více v [sekci pro programátora](#pro-programátora) (#58153).
- Změněné chování ikony Bloky v režimu Page Builder - [textové bloky integrované](frontend/page-builder/blocks.md) do složky `content` podobně jako jsou bloky pro `section, container, column` (#58165).
- Upravené zpracování **nahrávání souborů** `multipart/form-data`, více v [sekci pro programátora](#pro-programátora) (#57793-3).
- Doporučujeme **zkontrolovat funkčnost všech formulářů** z důvodu úprav jejich zpracování, více informací v sekci [pro programátora](#pre-programátora) (#58161).

### Webové stránky

- Přidána možnost vkládat `PICTURE` element, který zobrazuje [obrázek podle rozlišení obrazovky](frontend/setup/ckeditor.md#picture-element) návštěvníka. Můžete tedy zobrazit rozdílné obrázky na mobilním telefonu, tabletu nebo počítači (#58141).

![](frontend/setup/picture-element.png)

- Přidána možnost vkládat [vlastní ikony](frontend/setup/ckeditor.md#svg-ikony) definované ve společném SVG souboru (#58181).

![](frontend/setup/svgicon.png)

- Přidán přenos aktuálního HTML kódu při přepnutí režimu editoru Standardní/HTML/Page Builder. Můžete tak jednoduše upravit Page Builder stránku v HTML kódu a znovu zobrazit úpravy v režimu Page Builder (#58145).
- Přidáno kontextové menu Smazat element, pomocí kterého můžete snadno smazat tlačítko, odkaz, odstavec, formulář, sekci a podobně. Stačí když na element kliknete pravým tlačítkem pro zobrazení kontextového menu (#osk233).
- Page Builder - upravené generování stylů při použití nástroje tužka. Do CSS stylu se generují jen změněné hodnoty, ty jsou v dialogovém okně zvýrazněny modrým orámováním vstupního pole (#58145).
- Page Builder - přidána možnost volání [vlastního JavaScript souboru](frontend/page-builder/blocks.md#podporný-javascript-kód) s podpůrnými funkcemi pro úpravu kódu. Přidána možnost upravit nastavení jako selektory pro elementy, barvy a podobně (#58141).
- Page Builder - upravené generování kotev u kart tak, aby název kotvy byl generován podle názvu karty - původně nebyl generován sémanticky jako `autotabs-x-y` (#112).
- Page Builder - doplněna možnost nastavit šířku sloupce na `auto` pro automatické přizpůsobení obsahu (#114).
- Page Builder - doplněna možnost připravit [textové bloky](frontend/page-builder/blocks.md) přímo do složky `content`, vkládají se namísto původních bloků čtených z web stránek ze složky Šablony. Web designér je připraví spolu s ostatními typy Page Builder bloků. Umožňuje rychlé vložení často používaných textových částí, tlačítek a podobně (#58165).
- Page Builder - při vkládání nového bloku je výchozí karta Knihovna namísto Základní, aby se zjednodušil výběr bloku z připraveného seznamu (#58165).
- Page Builder - doplněna možnost rozdělit sloupec na dvě části pomocí nové funkce Rozdělit sloupec. Vyvoláte ji pomocí kliknutí na + ve žluté liště, zvolením možnosti Blok a následně v kartě Základní zvolíte možnost Rozdělit sloupec. Funkce umožňuje rychlé rozdělení sloupce bez nutnosti vkládat nový sloupec a přesouvat obsah (#58165).
- Page Builder - doplněna možnost vložit blok, který obsahuje více sekcí nebo jiných elementů - označí se po vložení všechny sekce (#58173).
- Page Builder - doplněno [ID bloku](frontend/page-builder/blocks.md#id-bloku) do atributu `data-pb-id` pro možnost vyhledání použití bloku ve web stránkách přes vyhledávání v administraci (#58193).
- Page Builder - seznam oblíbených bloků je ukládán pro každého uživatele zvlášť, aby si každý mohl spravovat vlastní seznam oblíbených bloků (#58193).
- Page Builder - přidána stále zobrazená ikona pro přidání nové sekce na konci stránky, což zjednodušuje přidávání nových sekcí do stránky (#58173).

![](redactor/webpages/pagebuilder-plusbutton.png)

- Page Builder - upravený design nástrojové lišty pro lepší viditelnost na různých pozadích (#58165).

![](redactor/webpages/pagebuilder.png)

- Page Builder - doplněna možnost [filtrovat bloky](frontend/page-builder/blocks.md#název-a-značky-bloku) podle názvu a štítků (#58173).

![](redactor/webpages/pagebuilder-library.png)

- Doplněna [detekce změny obsahu](redactor/webpages/working-in-editor/README.md#detekce-změny-obsahu-stránky) a upozornění na neuložené změny při zavírání okna prohlížeče. Změny se začnou detekovat 5 vteřin po otevření web stránky. (#112).
- Doplněna možnost nastavit výchozí hodnoty pro tabulky v CKEditoru přes konfigurační proměnné, více v [sekci nastavení CKEditoru](frontend/setup/ckeditor.md#konfigurační-proměnné) (#58189).
- Doplněna možnost vkládat [tlačítko](frontend/setup/ckeditor.md#tlačítko) - element `button`. Umíte tak snadno vkládat různá akční `call to action` tlačítka (#58201).
- Styl - [výběr stylu](frontend/examples/template-bare/README.md#seznam-stylů-pre-editor) definovaného pro element Např. `p.paragraph-green,p.paragraph-red-border,p.paragraph-yellow-background` nebo `section.test-section,section.test-section-green` umožňuje nastavit více stylů současně. Opakovaným zvolením již nastaveného stylu se tento styl odstraní (#OSK140).
- Upravený text pro publikování stránky do budoucna na **Naplánovat změnu stránky po tomto datu**, při zvolení této možnosti se také změní tlačítko pro uložení na text **Naplánovat** pro jasnější informaci pro uživatele (#58253).
- Do žádosti o schválení web stránky doplněn seznam změněných polí (#58077).

![](redactor/webpages/approve/approve-form.png)

### Aplikace

Předěláno nastavení vlastností aplikací v editoru ze starého kódu v `JSP` na `Spring` aplikace. Aplikace automaticky získávají také možnost nastavit [zobrazení na zařízeních](custom-apps/appstore/README.md#podmíněné-zobrazení-aplikace). Design je ve shodě se zbytkem WebJET CMS a datových tabulek (#58073).

- [Novinky](redactor/apps/news/README.md)

![](redactor/apps/news/editor-dialog.png)

- [Formulář snadno](redactor/apps/formsimple/README.md)

![](redactor/apps/formsimple/editor-dialog-items.png)

### Formuláře

- Nový způsob vytváření formulářů, které mohou obsahovat [více kroků](redactor/apps/multistep-form/README.md) s pokročilými funkcemi. V seznamu formulářů umíte vytvořit nový formulář, kterému následně přidáte jednotlivé položky a případně několik kroků. Karta položky formuláře je viditelná v detailu formuláře typu Vícekrokový formulář (#58161).

<div class="video-container">
    <iframe width="560" height="315" src="https://www.youtube.com/embed/XRnwipQ-mH4" title="YouTube video player" frameborder="0" allow="accelerometer; autoplay; clipboard-write; encrypted-media; gyroscope; picture-in-picture" allowfullscreen></iframe>
</div>

- Seznam formulářů - celá sekce byla předělána z technologie `Vue.js` na standardní `Html + JavaScript` pro lepší integraci do WebJET CMS a zjednodušení úprav (#58161).
- Seznam formulářů - umožněno vytváření formuláře, který je automaticky typu [víceletý formulář](redactor/apps/multistep-form/README.md) (#58161).
- Seznam formulářů - umožněno nastavování parametrů/atributů všech typů formulářů přímo v editoru formuláře (#58161).
- Seznam formulářů - pole poznámka umožňuje vkládat formátovaný text, umíte tak lépe evidovat doplňkové informace k formuláři (#58161).
- Detail formuláře - přidána možnost zobrazení všech údajů přihlášeného uživatele, data se také exportují do Excelu (#58161).
- Ověřovací kód - přidána možnost odeslat formulář až po zadání [ověřovacího kódu](redactor/apps/form/README.md#nastavení-potvrzení-zaslaným-kódem) zaslaného na email adresu. Umíte tak lépe chránit formuláře před SPAM-em (#58161).

![](redactor/apps/form/form-step-email-verification-2.png)

### Přesměrování

- Přidáno možnost ukončit platnost přesměrování ve stanoveném čase a možnost zadat poznámku s informací k čemu přesměrování slouží. Přesměrování, která již nejsou časově platná, se zobrazí červeně (#58105).

![](redactor/webpages/redirects/path-editor.png)

### Elektronický obchod

- Nová sekce [Způsoby doručení](redactor/apps/eshop/delivery-methods/README.md), jako samostatná tabulka nahrazuje původní konfiguraci dostupných způsob doručení, která se nacházela přímo v nastavení aplikace **elektronického obchodu**. Pro každý způsob doručení lze nastavit také cenu, která při zvolení možnosti bude automaticky přičtena k objednávce. Nastavené způsoby doručení se také automaticky promítnou do možností při vytváření objednávky zákazníkem. Připraveno je doručení poštou a osobní vyzvednutí, do budoucna plánujeme doplnit integraci na doručovací společnosti (#58061).

![](redactor/apps/eshop/delivery-methods/datatable.png)

### Bezpečnost

- Přidána podpora pro povolení pouze **jednoho aktivního přihlášení** na jednoho uživatele. Režim zapnete nastavením konfigurační proměnné `sessionSingleLogon` na hodnotu `true`. Při novém přihlášení se zruší předchozí aktivní `session` (#58121).
- Odstraněna nepodporovaná knihovna [commons-lang](https://mvnrepository.com/artifact/commons-lang/commons-lang), nahrazená novou knihovnou [commons-lang3](https://mvnrepository.com/artifact/org.apache.commons/common skript pro úpravu zdrojových kódů (#58153).
- Přidán seznam [Moje aktivní přihlášení](redactor/admin/welcome.md#moje-aktivní-přihlášení) na úvodní obrazovce administrace, která zobrazuje všechna aktivní přihlášení do administrace pod vaším uživatelským účtem a možnost jejich ukončení. Přidána i možnost odeslat email přihlášenému administrátorovi (#58125).

![](redactor/admin/sessions.png)

- Captcha - nastavením konfigurační proměnné `captchaType` na hodnotu `none` lze Captcha zcela vypnout. Nezobrazí se iv případě, pokud má šablona zobrazené web stránky vypnutou SPAM ochranu. V takovém případě je ale třeba korektně kontrolovat vypnutí SPAM ochrany šablony i v případném kódu zpracování/verifikace Captcha odpovědi, pro formuláře je tato kontrola zajištěna. Můžete použít volání `Captcha.isRequired(component, request)` pro ověření režimu a vypnutí spam ochrany (#54273-78).
- Aktualizovaná knihovna pro [odesílání emailů](install/config/README.md#odesílání-emailů) z `com.sun.mail:javax.mail:1.6.2` na `com.sun.mail:jakarta.mail:1.6.8` z důvodu podpory nových autentifikačních mechanismů SMTP serverů jako například `NTLMv2` a přidána konfigurační proměnná `smtpAuthMechanism` pro vy. na hodnotu `NTLM` pro vynucení `NTLM` autorizace namísto použití `BASIC` autorizace (#58153).
- Upraveno logování výjimek při přerušení HTTP spojení (např. při zavření prohlížeče, odchodu na jinou web stránku a podobně). Takové výjimky se nezapíší do logu, aby nenastala chyba obsazení místa. Týká se výjimek typu `IOExceptio` a názvů výjimek definovaných přes konfigurační proměnnou `clientAbortMessages`, ve výchozím nastavení `response already,connection reset by peer,broken pipe,socket write error` (#58153).

### Jiné menší změny

- Vyhledávání - upravené načtení seznamu šablon při hledání web stránek. Načtou se všechny šablony bez ohledu na jejich dostupnost ve složkách, aby se nestalo, že při editaci web stránky šablona není dostupná (#58073).
- HTTP hlavičky - přidána možnost nastavit hlavičku delší než 255 znaků, například pro nastavení `Content-Security-Policy` ([#82](https://github.com/webjetcms/webjetcms/issues/82))

![](admin/settings/response-header/editor.png)

- Konfigurace - upravený způsob smazání konfigurační proměnné. Po vymazání se automaticky nastaví původní hodnota z `Constants`, aby byla stejná jako bude po restartu serveru. V původním řešení se proměnná jen smazala, ale její hodnota zůstala interně nastavena do restartu serveru (#57849).
- Konfigurace - přidána možnost nastavit [jméno HTTP hlavičky](sysadmin/pentests/README.md#konfigurace) pro získání IP adresy návštěvníka přes konfigurační proměnnou `xForwardedForHeader` (#58237).
- Bezpečnost - přidána možnost konfigurace blokovaných cest souborů/adresářů přes proměnnou `pathFilterBlockedPaths`. Standardně jsou blokovány URL adresy, které v názvu obsahují výraz `.DS_Store,debug.,config.properties,Thumbs.db,.git,.svn`. Lze přidat další podle potřeby (#PR103).
- Značky - upravené zobrazené značek, v případě duplicity hodnot. Porovnání je bez vlivu diakritiky a velkých/malých písmen [#115](https://github.com/webjetcms/webjetcms/issues/115).

![](redactor/webpages/perex-duplicity-values.png)

- Zrcadlení - přidána možnost zobrazit obrázek vlajky namísto textu v [přepínači jazyka stránky](redactor/apps/docmirroring/README.md#vytvoření-odkazu-na-jazykové-mutace-v-hlavičce-stránky) (#54273-79).
- Změna hesla - přidána možnost nastavit jméno a email adresu ze které je odeslán email s odkazem na změnu hesla přes konfigurační proměnné `passwordResetDefaultSenderEmail` a `passwordResetDefaultSenderName` (#58125).
- Statistika - doplněné sumární počty vidění a návštěv v TOP stránkách (#PR136).
- Novinky - přejmenovaná hodnota uspořádat podle priority na uspořádat podle Pořadí uspořádání (priority) pro sladění s hodnotou v editoru (#57667-16).
- Formulář snadno - přidána možnost nastavit hodnotu `useFormDocId` pro vložení formuláře např. do patičky stránky (#57667-16).
- Novinky / Šablony novinek - přesunuté pole `contextClasses` z aplikace Novinky do Šablony novinek, aby se vlastnost nastavovala přímo v šabloně novinek. Původní hodnota `contextClasses` z Novinek bude nadále fungovat, ale nelze jej již nastavovat v uživatelském rozhraní (#58245).
- Manažer dokumentů - přidána možnost [editovat metadata historické verze dokumentu](redactor/files/file-archive/README.md#úprava-historické-verze-dokumentu-v-manažeru) v manažeru dokumentů (#58241).
- Hromadný email - upraveno auditování změn v kampani. Pokud se přidá skupina neaudituje se celý seznam příjemců (bylo to zbytečně mnoho záznamů v auditu), zapíše se pouze seznam změněných skupin. Při manuálním přidání emailů se nadále audituje jméno i emailová adresa (#58249).
- Uživatelé - při importu pokud sloupec v Excelu neobsahuje pole heslo, tak se pro nové uživatele vygeneruje náhodné heslo. Pokud není v Excelu zadán stav Schválený uživatel, tak se nastaví na hodnotu `true` (#58253).
- MultiWeb - doplněno zobrazení domény v boční liště (#58317-0).
- MultiWeb - doplněna možnost nastavit doménu přesměrování aby bylo možné zadat `https://` prefix (#58317-0).
- MultiWeb - doplněna kontrola práv pro skupiny médií a značky (#58317-0).
- Seznam formulářů - nastavení [zpracovatele formulářů](custom-apps/apps/multistep-forms/README.md), pomocí autocomplete pole, který nabízí třídy implementující `FormProcessorInterface` (#58313).
- Číselníky - doplněno odstranění mezer na začátku a konci pole typu řetězec v datech číselníku (#OSK233).

### Oprava chyb

- Značky - opravené duplikování složky v Zobrazit pro při uložení značky, odstraněn výběr složky z ostatních domén, protože značky jsou již odděleny podle domén (#58121).
- Web stránky - opraveno vkládání tvrdé mezery za spojky tak, aby se aplikovalo pouze na text stránky a nikoli na atributy nebo HTML značky (#OSK235).
- Datatables - opravené zpracování události `Enter` u vybraných vstupních polí filtrů tabulky (#58313).
- Datatables - opravené filtrování kdy se více `serverSide:false` tabulek na stránce navzájem ovlivňovalo při filtrování (#58313).
- Elektronický obchod - opraveno odesílání email notifikace, při změně stavu objednávky (#58313).
- Elektronický obchod - opraveno automatické nastavení stavu objednávky po změně plateb (#58313).

### Dokumentace

- Aktualizovány všechny fotky obrazovky v české verzi dokumentace (#58113).

### Pro programátora

- Volná pole - přidána možnost specifikovat vlastní sloupce pro label a hodnotu při [propojení na číselník](frontend/webpages/customfields/README.md#číselník). Umožňuje flexibilnější nastavení, která vlastnost z číselníku se použije jako zobrazený text a která jako uložená hodnota (#PR108).
- Smazané nepoužívané soubory `/admin/spec/gallery_editor_perex_group.jsp,/admin/spec/perex_group.jsp`, pokud je ve vašem projektu používáte vezměte je ze [starší verze](https://github.com/webjetcms/webjetcms/tree/release/2025.40/src/main/webapp/admin/spec) WebJET CMS (#58073
- Mírně upravené API v [NewsActionBean](../../src/main/java/sk/iway/iwcm/components/news/NewsActionBean.java), hlavně nastavení `groupIds` které jsou nyní typu `List<GroupDetails>`. Můžete použít `setGroupIds(int[] groupIds)` pro nastavení s polem ID hodnot (#58073).
- Opravena možnost vkládání uvozovek do parametrů aplikací (#58117).
- Připravené kontejnery pro všechny podporované databázové servery ve WebJET CMS pro snadné spuštění ve VS Code. Nacházejí se ve složce `.devcontainer/db` (#58137).
- Elektronický obchod - kvůli změnám při procesu implementace **způsobů doručení** je třeba provést úpravu souboru pomocí aktualizačního skriptu `update-2023-18.jsp` a to nad sekcí `basket` (#58061).
- Elektronický obchod - přejmenovaná anotace `@PaymentMethod` na `@FieldsConfig` a `@PaymentFieldMapAttr` na `@FieldMapAttr` pro sjednocení anotací mezi platbami a způsoby doručení (#58061).
- Elektronický obchod - při procesu implementace **způsobů doručení** do souboru `order_form.jsp` přibylo několik změn, které si musíte implementovat manuálně. Tyto změny jsou příliš komplexní, aby se daly doplnit pomocí aktualizačního skriptu `update-2023-18.jsp` (#58061).
- Navigační lišta - přidána možnost použít vlastní implementaci generátoru [navigační lišty](redactor/apps/navbar/README.md). Přes konfigurační proměnnou `navbarDefaultType` lze nastavit jméno třídy implementující `NavbarInterface` (#PR101).
- Odstraněna nepodporovaná knihovna [commons-lang](https://mvnrepository.com/artifact/commons-lang/commons-lang), nahrazená novou knihovnou [commons-lang3](https://mvnrepository.com/artifact/org.apache.commons/common skript pro úpravu zdrojových kódů (#58153).
- Aktualizovaná knihovna [displaytag](https://mvnrepository.com/artifact/com.github.hazendaz/displaytag) na verzi `2.9.0` (#58153).
- Upraveno zpracování nahrávání souborů `multipart/form-data`. Ve Spring aplikacích pro souborové pole použijte místo `org.apache.commons.fileupload.FileItem` přímo `org.springframework.web.multipart.MultipartFile`, které bude automaticky nastaveno. Není již potřeba používat volání typu `entity.setDocument(MultipartWrapper.getFileStoredInRequest("document", request))` pro získání souboru. **Upozornění:** je třeba nahradit všechny výskyty `CommonsMultipartFile` za `MultipartFile` ve vašem kódu, také zrušit URL parametry ve Spring aplikaci pro vynucené zpracování. Výraz `data-th-action="@{${request.getAttribute('ninja').page.urlPath}(\_\_forceParse=1,\_\_setf=1)}"` nahraďte za `data-th-action="${request.getAttribute('ninja').page.urlPath}"`. Můžete použít `/admin/update/update-2023-18.jsp` k aktualizaci souborů (#57793-3).
- Doplněna možnost vytvoření [projektových kopií souborů](frontend/customize-apps/README.md) Spring aplikaci. Stačí vytvořit vlastní verzi souboru ve složce `/apps/INSTALL_NAME/` podobně jako se používá pro JSP soubory. WebJET CMS nejprve hledá soubor v projektové složce a pokud není nalezen použije standardní soubor z `/apps/` složky (#58073).
- Doplněna možnost nastavit [jméno pro CSS styl](frontend/examples/template-bare/README.md) v CSS souboru přes komentář `/* editor title: Style Name */`. Jméno se zobrazí v seznamu stylů v editoru (#58209).
- Editor - upravený dialog pro nastavení `a.btn` - ​​zrušeno nastavení barev a velikostí, [používají se už jen CSS třídy](frontend/setup/ckeditor.md#tlačítko) stejně jako pro `button` (#57657-16).
- Datové tabulky - možnost zobrazení pouze ikony bez pořadí pro `rowReorder` ak danému sloupci přidáme třídu `icon-only` (#58161).
- Datové tabulky - nové možnosti pro výběr řádků v tabulce `toggleSelector` a `toggleStyle`, více v [sekci datových tabulek](developer/datatables/README.md#možnosti-konfigurace) (#58161).
- Datové tabulky - nová možnost vlastní [render](developer/datatables-editor/datatable-columns.md) funkce pomocí anotace `@DataTableColumn(...renderFunction = "renderStepName")`. Umožní vám zobrazit ve sloupci složené hodnoty z více polí a podobně (#58161).
- Datové tabulky - přidána možnost [přesměrovat uživatele](developer/datatables/restcontroller.md#přesměrování-po-uložení) na jinou stránku po uložení záznamu voláním metody `setRedirect(String redirect)` (#58161).
- Formuláře - Upravené zobrazení seznamu formulářů, zrušená třída `FormAttributesDB`, nahrazená třídou `FormService`. Nastavení formulářů změněno z tabulky `form_attributes` na tabulku `form_settings`. Doporučujeme po aktualizaci ověřit funkčnost všech formulářů na web stránce (#58161).
- Formuláře - vytvoření nové tabulky `form_settings` jako náhradu za tabulku `form_attributes`, kde se ukládají vlastnosti formulářů. Jednotlivé atributy (nastavení) jsou nyní uloženy v samostatných sloupcích jako jeden záznam na řádek. Data byla do nové tabulky konvertována pomocí `UpdateDatabase.java` (#58161).
- Přechod na novou tabulku `form_settings` pro vlastnosti formulářů v `.jsp` souborech. Je třeba spustit aktualizační skript `update-2025-0.jsp`, který upraví potřebné `.jsp` (#58161).
- Seznam formulářů - nastavování parametrů/atributů všech typů formulářů přesměrováno z tabulky `form_attributes` do nové tabulky `form_settings` (#58161).
- Datové tabulky - přidána BE podpora pro `row-reorder`, kdy je možné měnit pořadí záznamů přímo v datové tabulce pomocí drag&drop (#58161).
- Události - přidána událost [Aktualizace kódů v textu](developer/backend/events.md#aktualizace-kódů-v-textu) pro možnost úprav kódů v textu stránky typu `!CUSTOM_CODE!` a podobně (#54273-63).
- Datové tabulky - přidáno [Spring události](developer/backend/events-datatable.md) pro možnost úprav dat v zákaznických instalacích (#54273-63).

### Testování

- Doplněný skript [rm-same-images.sh](../../src/test/webapp/rm-same-images.sh) pro odstranění stejných obrázků při pořízení nových snímků obrazovky (#58113).

![meme](_media/meme/2026-0.jpg ":no-zoom")
