# WebJET CMS 2026

Vítejte v dokumentaci k WebJET CMS verze 2026. Doporučujeme přečíst si [seznam změn](CHANGELOG-2026.md) a [roadmap](ROADMAP.md).

## Seznam změn ve verzi 2026.53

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

- **Vyhledávání Lucene** – při nové výchozí hodnotě `luceneIndexDir=auto` ukládá WebJET CMS index do `WEB-INF/lucene_index/<meno-uzla>/` pod globálním `cloudStaticFilesDir`. Bez něj zůstává index v `/WEB-INF/lucene_index/` ve webové aplikaci. Vlastní cesta má nadále přednost. **WebJET CMS index automaticky nepřesouvá.** Pokud se umístění změní, na každém uzlu [vytvořte index znovu nebo přeneste původní index](redactor/apps/search/README.md#presun-indexu-při-aktualizaci). Každý uzel potřebuje jedinečné jméno a vlastní zapisovatelný adresář. Druhý uzel tentýž adresář současně neotevře (#470).
- **Historie souborů** – při nastaveném `cloudStaticFilesDir` a výchozím `fileHistoryPath=/WEB-INF/libfilehistory/` ukládá WebJET CMS historii do externího adresáře každé domény. Pokud používáte `iwfs_useVersioning=true`, před aktualizací zálohujte stávající verze a [přesuňte je podle domény](redactor/files/fbrowser/README.md#presun-historie-při-aktualizaci). WebJET je automaticky nepřesouvá. Dokud soubory zůstanou pouze v původním adresáři, starší verze nebudete moci zobrazit ani obnovit (#470).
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