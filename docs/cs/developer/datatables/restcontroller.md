# DatatableRestControllerV2.java

Java třída [DatatableRestControllerV2](../../../../src/main/java/sk/iway/iwcm/system/datatable/DatatableRestControllerV2.java) zapouzdřuje komunikaci s [datatabulkou](README.md) a [editorem](../datatables

## Základní implementace

Při implementaci specifické REST služby je třeba rozšířit DatatableRestControllerV2. V **ideálním případě použití Spring DATA repozitářů** může implementační Java třída vypadat následovně:

```java
package sk.iway.iwcm.components.redirects;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import sk.iway.iwcm.system.datatable.Datatable;
import sk.iway.iwcm.system.datatable.DatatableRestControllerV2;


@RestController
@Datatable
@RequestMapping(value = "/admin/rest/settings/redirect")
@PreAuthorize(value = "@WebjetSecurityService.hasPermission('cmp_redirects')")
public class RedirectRestController extends DatatableRestControllerV2<RedirectBean, Long> {

    @Autowired
    public RedirectRestController(RedirectsRepository redirectsRepository) {
        super(redirectsRepository, RedirectBean.class);
    }
}
```

důležitý je konstruktor, který předává Spring DATA repozitář ```RedirectsRepository``` a třídu entity, která se použije při vytvoření nového záznamu. Nastaví se tak i hodnoty při vytvoření nového záznamu. Anotace ```@Datatable``` zajistí korektní zpracování chybových zpráv a anotace ```PreAuthorize``` slouží ke kontrole práv:

```java
@Datatable
@PreAuthorize(value = "@WebjetSecurityService.hasPermission('cmp_redirects')")
```

!>**Upozornění:** anotace `@PreAuthorize` na třídě kontroléru chrání pouze metody deklarované v této třídě. U metody zděděné z bázové třídy Spring Security hledá anotaci od třídy, která metodu deklaruje, směrem k jejím předkům, ne v podtřídě. Pokud přidáváte REST metodu (`@GetMapping`, `@PostMapping` …) do bázové třídy, kterou dědí kontroléry s různými právy, dejte její anotaci přímo na metodu. Stejně to dělají metody v `DatatableRestControllerV2`:

```java
@PreAuthorize(value = "@WebjetSecurityService.checkAccessAllowedOnController(this)")
@PostMapping("/preview/")
public String preview(@RequestBody DocDetails entity, HttpServletRequest request) {
```

Metoda `checkAccessAllowedOnController` ověří právo z anotace `@PreAuthorize` na třídě konkrétního kontroléru a jeho metodu `checkAccessAllowed`. Pokud kontrolér nemá ani jedno, povolí přístup každému administrátorovi. Každý kontrolér odvozený od `DatatableRestControllerV2` proto potřebuje `@PreAuthorize` na třídě, a to i tehdy, když jej používá pouze vnořená tabulka na stránce chráněné jiným kontrolérem. Druhou možností je vlastní metoda `checkAccessAllowed`. Test `InheritedHandlerPreAuthorizeTest` najde kontroléry bez práva i metody kontrolérů s anotací na třídě, které zůstaly bez kontroly práv.

!>**Upozornění:** Spring DATA entita musí mít jako PK ```Long id``` (ne např. ```adminlogId``` a podobně), pokud se sloupec v databázi jmenuje jinak, je třeba mu nastavit jméno sloupce:

```java
@Id
@GeneratedValue(strategy=GenerationType.IDENTITY, generator="S_adminlog_notify")
@Column(name = "adminlog_notify_id")
@DataTableColumn(inputType = DataTableColumnType.ID)
private Long id;
```

!>**Upozornění:** v datové entitě **NESMÍTE používat primitivní typy** jako ```int```, ```long``` ale objekty ```Integer```, ```Long```, jinak nebude fungovat vyhledávání. To používá ExampleMatcher, který NULL objekty nevloží do DB dotazu. Pro primitivní typy ale nemůže použít NULL, nastaví je na hodnotu 0 a následně přidá do ```WHERE``` podmínky.

Komplexní ukázka is kontrolou práv, mazáním souborů a provedením speciální akce:

```java
package sk.iway.iwcm.components.gallery;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.validation.Errors;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import sk.iway.iwcm.Identity;
import sk.iway.iwcm.admin.upload.UploadService;
import sk.iway.iwcm.common.ImageTools;
import sk.iway.iwcm.i18n.Prop;
import sk.iway.iwcm.system.datatable.Datatable;
import sk.iway.iwcm.system.datatable.DatatableRestControllerV2;
import sk.iway.iwcm.users.UsersDB;

import jakarta.servlet.http.HttpServletRequest;

/**
 * GalleryRestController
 */
@RestController
@Datatable
@RequestMapping(value = "/admin/rest/components/gallery")
@PreAuthorize(value = "@WebjetSecurityService.hasPermission('menuGallery')")
public class GalleryRestController extends DatatableRestControllerV2<GalleryEntity, Long> {

    private final HttpServletRequest request;

    @Autowired
    public GalleryRestController(GalleryRepository galleryRepository, HttpServletRequest request) {
        super(galleryRepository);
        this.request = request;
    }

    /**
     * Metoda na kontrolu prav pouzivatela
     *
     * @param request
     * @return
     */
    @Override
    public boolean checkAccessAllowed(HttpServletRequest request) {
        Identity currentUser = UsersDB.getCurrentUser(request);
        return currentUser.isEnabledItem("menuGallery");
    }


    /**
     * Prikladova metoda na validaciu dat odoslanych z datatables editora.
     * Metoda je volana pre kazdy odoslaby objekt.
     * Chyby pridava do error objeku pomocou {@link Errors}.rejectValue
     *
     * @param request
     * @param user
     * @param errors
     * @param id
     * @param entity
     */
    @Override
    public void validateEditor(HttpServletRequest request, DatatableRequest<Long, GalleryEntity> target, Identity user, Errors errors, Long id, GalleryEntity entity) {
        if (!user.isFolderWritable(entity.getImagePath())) {
            //objekt errorField je nase T, v tomto pripade GalleryEntity, setuje sa presna property kde sa ma error vypisat
            errors.rejectValue("errorField.imagePath", null, Prop.getInstance(request).getText("user.rights.no_folder_rights"));
            //pre globalnu chybu (netykajucu sa konkretneho fieldu) je mozne pouzit kod:
            //((BindingResult)errors).addError(new ObjectError("global", Prop.getInstance(request).getText("datatable.error.fieldErrorMessage")));
        }
    }

    /**
     * Vykonanie akcie otocenia obrazka
     */
    @Override
    public boolean processAction(GalleryEntity entity, String action) {
        String imageUrl = entity.getImagePath() + "/" + entity.getImageName();
        int status = -1;

        if ("rotate".equals(action)) {
            status = ImageTools.rotateImage(imageUrl, 90);
        }

        return status == 0;
    }

    /**
     * Pri zmazani entity z DB je potrebne zmazat aj subory z disku
     */
    public boolean beforeDelete(GalleryEntity entity) {
        UploadService uploadService = new UploadService(entity.getImagePath() + "/" + entity.getImageName(), request);
        return uploadService.processDelete();
    }
}
```

## AI_TOOLS

Anotací `@AiTool` zpřístupníte REST operace konkrétního kontroléru přes katalog AI nástrojů. Katalog přebere ze Spring MVC zděděné i vlastní mapování. Metody jako `afterSave` zůstávají součástí životního cyklu editoru.

Kontrolér `ConfigurationController` zpřístupňuje konfigurační proměnné uživateli s právem `menuConfig`. Při každém volání zachovává omezení přístupu ke konkrétním proměnným.

Kontroléry `WebpagesRestController` a `GroupsRestController` zpřístupňují správu webových stránek a složek uživateli s právem `menuWebpages`. Asistentovi je přiřadíte pomocí `@group(sk.iway.iwcm.editor.rest.WebpagesRestController)` a `@group(sk.iway.iwcm.editor.rest.GroupsRestController)`. Nástroje používají stávající REST operace včetně kontrol oprávnění a ukládání přes editor.

Pokud stačí ověřit existenci stránky nebo složky, přiřaďte asistentovi `@tool(webpages_exists)` nebo `@tool(groups_exists)`. Oba nástroje jsou také součástí příslušné skupiny kontroléru. Volání s argumentem `{"id":42}` vrátí pouze `true`, pokud má uživatel k záznamu přístup. Při chybějícím či nepřístupném záznamu nebo nekladném ID vrátí `false`.

Při vytváření stránky nástroj `webpages_add` vyžaduje pouze cílový `groupId` a `body.title`. WebJET načte výchozí nastavení složky, doplní volitelné `body.data`, `body.navbar`, `body.tempId` a `body.publish` podle požadavku a uloží stránku přes editor. Odpověď obsahuje ID stránky (`id`), stav publikování (`publicationStatus`) a při uložení verze do historie i `historyId`.

Při úpravě stránky nástroj `webpages_edit` vrací úplný záznam editoru. Výstupní pole `publicationStatus` má stejné hodnoty jako při vytvoření stránky. Pokud verze čeká na schválení, stav je `AWAITING_APPROVAL` i při nastaveném termínu publikování a `editorFields.notify` obsahuje oznámení o této žádosti. Při další úpravě neposílejte `publicationStatus` ve vstupním objektu `body`.

Nástroj `groups_get_all` vrací v poli `content` pro každou složku pouze `groupId`, `parentGroupId`, `groupName`, `fullPath`, `defaultDocId` a `tempId`. Při výpisu podle `groupId` může seznam obsahovat i samotnou vybranou složku spolu s jejími přímými podsložkami. Limit 512 KiB platí pro celou odpověď. Nástroj nepodporuje parametry `page` ani `size`.

Při vyhledávání podle šablony (`tempId`) nebo skupiny uživatelů (`userGroupId`) vrátí `groups_get_all` pouze složky, které může uživatel upravovat v aktuální doméně. Pokud zadáte také `groupId`, seznam obsahuje pouze přímé podsložky vybrané složky.

Nástroje `webpages_get_all` a `webpages_find_by_columns` zachovávají stránkování av poli `content` vracejí pro každou stránku pouze `id`, `groupId`, `title`, `virtualPath` a `available`. Při překročení limitu odpovědi 32 KiB snižte `size` a další výsledky načtěte pomocí `page` (číslované od nuly). Přímé REST volání administrace nadále vracejí úplné řádky tabulky.

Před úpravou stávajícího záznamu načtěte úplný záznam pomocí `webpages_get_one` nebo `groups_get_one` a zachovejte jeho `editorFields`. U `webpages_get_one`, `webpages_edit` a `groups_handle_editor` má celá JSON odpověď včetně HTML a polí editoru limit 512 KiB. Při hromadné úpravě složek platí limit pro celou dávku. Katalog vynechává součty a přesouvání řádků, u složek i generické vyhledávání podle sloupců, které vyžaduje JPA repozitář.

```java
import sk.iway.iwcm.components.ai.tools.AiTool;

@RestController
@RequestMapping("/admin/rest/settings/configuration")
@PreAuthorize("@WebjetSecurityService.hasPermission('menuConfig')")
@Datatable(clientSidePaging = true)
@AiTool(description = "components.ai.tools.configuration.context",
    exclude = {"findByColumns", "action", "getSum", "rowReorder"})
public class ConfigurationController extends DatatableRestControllerV2<ConfDetailsDto, Long> {
    // ...
}
```

Samotné `@AiTool` zahrne i zápisové operace. Volba `readOnly = true` omezí výpis i volání na HTTP GET. Pomocí `exclude = {"findByColumns"}` můžete v obou režimech vyřadit všechna mapování konkrétní Java metody, včetně zděděné metody. Při vlastních mapování bez určené HTTP metody katalog použije GET, v plném režimu při vstupu s tělem požadavku použije POST.

Pokud kontrolér vrací celý seznam a nepodporuje parametry `page` a `size`, nastavte `@Datatable(clientSidePaging = true)`. Takto jsou označeny kontroléry konfigurace a složek, jejichž frontend používá `serverSide: false`. Výchozí hodnota je `false` pro serverové stránkování.

U metod s parametrem `Pageable` katalog vynechá `page` a `size` ze vstupního schématu i příkladů, přestane doplňovat `size=20` a odmítne tyto argumenty i ve filtrech. Do popisu automaticky přidá informaci o stránkování v prohlížeči a vrácení celého odpovídajícího seznamu. Upozornění se přeloží iv administraci a doplní se ik vlastnímu popisu z `@AiToolDescription`. Parametr `sort` zůstává dostupný. Anotace popisuje stávající chování; nemění přímé REST volání ani nastavení frontendu. Metody bez `Pageable` neovlivňuje.

Volbou `include` můžete jmenovat Java metody, které chcete zpřístupnit. Pro kontrolér, který nedědí z `DatatableRestControllerV2`, je tento seznam povinen. Například `AiToolsController` používá `@AiTool(readOnly = true, include = {"preview", "details", "loadSkill"})`.

Editor asistenta seskupuje nástroje podle názvu Java balíku za `.components.`. Například kontrolér v balíku `sk.iway.iwcm.components.configuration` patří do skupiny `configuration`. Její název můžete přeložit klíčem `components.ai_assistants.tools.group.configuration`. Mimo balíky `components.<názov>` má každý kontrolér vlastní skupinu. Přiřazení se ukládá v textu instrukcí. Odkaz `@tool(...)` vybírá konkrétní operaci. Odkaz `@group(...)` se při spuštění rozbalí na aktuálně dostupné členy skupiny.

Pokud nástroj potřebuje jednodušší vstup než existující REST metoda, na stejném kontroléru můžete zpřístupnit vlastní handler se stejnou HTTP metodou. Například `@AiToolDescription(value = "components.ai.tools.webpages_add.description", replaces = "add")` přiřadí název `webpages_add` operaci `POST /admin/rest/web-pages/add-from-folder`. Tento handler je dostupný přes rozhraní nástroje. Pokud starší klient pošle nástroji argumenty, které vyhovují pouze původnímu schématu, WebJET zavolá původní handler. V obou případech obdrží klient stručnou odpověď o vytvoření stránky. Při přímém volání původního `/add` klient nadále posílá a dostává úplný záznam editoru. Při vytvoření stránky obsahuje `publicationStatus` jednu z hodnot `DRAFT`, `AWAITING_APPROVAL`, `SCHEDULED` nebo `PUBLISHED`.

Vlastní endpoint můžete popsat anotací `@AiToolDescription` na mapované metodě. Jako hodnotu zadejte anglický text nebo překladový klíč. Například popis metody `getAutocompleteDetail` vysvětluje, jak interpretovat běžné a skryté konfigurační hodnoty.

Pro metodu POST, která přijímá strukturované tělo a pouze počítá odpověď, můžete v `@AiToolDescription` nastavit `readOnly = true`. Například nástroj `page_builder_library_prepare` přijímá výběr bloků s texty a vrací připravené HTML. Čet takové volání eviduje jako čtení. Uložení stránky je samostatný zápis.

```java
import sk.iway.iwcm.components.ai.tools.AiToolDescription;

// In ConfigurationController
@GetMapping("/autocomplete/detail")
@AiToolDescription("components.ai.tools.configuration_get_autocomplete_detail.description")
public ConfDetailsDto getAutocompleteDetail(@RequestParam String name) {
    // ...
}
```

Pokud anotaci vynecháte nebo zadáte prázdný text, katalog použije překlad podle vzoru `components.ai.tools.<kontrolér>_<metóda>.description`, pak popis standardní operace nebo text odvozený z názvu metody. API pro AI používá anglické překlady. V administraci se popis zobrazí v jazyce uživatele, při chybějícím překladu v angličtině.

Na konkrétním kontroléru můžete pomocí `@AiToolEndpoint` popsat i zděděný handler. V `method` uveďte název metody se Spring mapováním (například `getAll`). Katalog nabídne parametry z `query` ve schématu a nástroj je předá původní REST metodě v URL. Vynechaný parametr si zachová původní chování kontroléru. V `requiredBody` uveďte JSON cestu ke vnořenému poli, které handler potřebuje při ukládání.

```java
@AiToolEndpoint(method = "getAll", query = @AiToolEndpoint.Query(
    name = "recursive", type = boolean.class, description = "Include pages in subfolders."))
@AiToolEndpoint(method = "edit", requiredBody = "editorFields.groupDetails.groupId")
```

Společný popis z `@AiTool(description = "...")` se zobrazí v řádku kontroléru po zapnutí volby **Seskupit podle REST kontroléru**. V odpovědi `GET /admin/rest/settings/ai-tools/controllers/all` jej naleznete v poli `controllerDescription`. Pole `pathPrefix` obsahuje společný začátek REST cest v seznamu `endpoints`, například `/admin/rest/settings/configuration`.

`GET /admin/rest/ai/tools` vrátí v poli `tools` definice nástrojů dostupných přihlášenému uživateli. Při textovém protokolu obdrží asistent s ručně přiřazenými nástroji jejich stručný seznam a vstupní schémata načítacích nástrojů. Při nativních voláních v ukládaném četě dostane již na začátku i schémata nástrojů uvedených přímo v instrukcích asistenta přes `@tool(...)`. Další definice může načíst během zpracování požadavku.

- `ai_tools_preview` (`GET /admin/rest/ai/tools/preview`) vrátí pole `name`, `description`, `httpMethod`, `path`, `write` a `version`. Při popisu delším než 160 znaků se za prvních 160 znaků přidá výpustka. Tento nástroj lze přiřadit odkazem `@tool(ai_tools_preview)` nebo `@group(ai)`. Ve četě jej WebJET zpřístupní automaticky, pokud instrukce asistenta neobsahují odkaz na nástroj ani skupinu.
- `ai_tools_details` (`GET /admin/rest/ai/tools/details`) se interaktivnímu asistentovi s dostupnými nástroji přiřadí automaticky. Přijímá názvy vybraných nástrojů, například `{"names":["configuration_get_autocomplete","configuration_get_autocomplete_detail"]}`. Při přímém GET volání můžete zopakovat parametr `names`. V poli `tools` dostanete definice v pořadí výběru včetně vstupního schématu, cílového mapování, typu odpovědi a verze. Výstupní schéma přidáte parametrům `includeOutputSchema=true` v katalogu i při načítání detailů. Neznámé a nepřístupné názvy se vynechají, opakovaný název se vrátí jen jednou.

Při požadavku s hlavičkou `X-WebJET-AI-Assistant` WebJET ověří oprávnění uživatele a vyhodnotí odkazy v instrukcích asistenta.

- V interaktivním čte (`live_chat`) bez přiřazení může asistent vyhledat a volat všechny nástroje dostupné uživateli včetně zápisu. Na začátku dostane pouze nástroje pro práci s katalogy. Potřebné definice načte podle úkolu. Stejně fungují i starší instrukce s odkazem na `ai_tools_preview`, pokud kromě něj obsahují nanejvýš odkazy na `ai_tools_details`, `ai_skill_preview`, `ai_skill_get_by_name` nebo `ai_tools_load_skill`.
- Pokud instrukce odkazují na jiný nástroj, skupinu nebo dovednost, asistent může použít pouze přiřazené operace povolené uživateli. Toto omezení platí i pro přehled a detaily nástrojů.

Při vícekrokové úloze může model k argumentům běžného volání přidat volitelné pole `_progress`. Například `1|Vyhľadať stránky|Uložiť koncept` vytvoří plán a označí první krok. Při dalším volání stačí číslo kroku, například `2`. Zápis `2:4/8` doplní známý počet zpracovaných záznamů. WebJET oddělí tento údaj před ověřením argumentů a voláním REST operace. Stav kroku určí podle výsledku. Aktualizace plánu tak využije stávající požadavek na model. U vlastních nástrojů se stejnojmenným vstupním polem má přednost definice nástroje.

Bez hlavičky zůstává administrativní katalog omezen oprávněními uživatele. Načtení definice nemění přiřazení ani oprávnění k provedení. Prohlížeč přijme nejvýše 1 MiB na odpověď katalogu. Pokud vybrané definice přesáhnou limit, vyžádejte si je v menších skupinách.

Verze nástroje je SHA-256 otisk jeho úplné definice včetně vstupního a výstupního schématu. Pořadí klíčů JSON objektů jej nemění. Model má opětovně použít načtenou definici při shodném názvu a verzi; po změně verze nebo ztrátě textu z kontextu ji načte znovu. Server uchovává úplná schémata a ověřuje podle nich argumenty každého volání bez ohledu na obsah odeslaný modelu.

Odkazy `@skill(...)` předávají modelu stručný seznam dovedností: název, popis a verzi odvozenou z obsahu. V popisu uveďte, kdy má asistent dovednost použít. Pokud popis chybí, při propojené dovednosti se použije prvních 160 znaků instrukcí. Úplný text dovednosti se nevkládá automaticky do instrukcí každého požadavku. Asistent si jej podle potřeby vyžádá nástrojem `ai_tools_load_skill` s argumentem `{"name":"PageBuilder_1.0"}`. Nástroj se přiřadí automaticky, pokud má asistent odkaz na dostupnou dovednost; samostatný odkaz `@tool(...)` ani `@group(ai)` není nutný. Vrátí název, verzi a instrukce s rozbalenými odkazy. Pole `tools` obsahuje pro každý povolený nástroj uvedený přímo přes `@tool(...)` jeho `name`, `description`, `inputSchema`, `write` a `version`. Schémata ostatních členů skupiny `@group(...)` si asistent vyžádá podle potřeby přes `ai_tools_details`. Pokud dovednost nemá žádný takový přímý odkaz nebo by přidáním schémat odpověď překročila limit prohlížeče 1 MiB, server pole `tools` vynechá.

Pokud instrukce asistenta v četě neobsahují odkaz na dovednost, WebJET při sestavení požadavku zpřístupní uživatelům s oprávněním `cmp_ai_tools` i `ai_skill_preview` a `ai_skill_get_by_name`. Tyto nástroje umožňují vyhledat a přečíst dovednosti v aktuální doméně. Nemění uložené instrukce ani přiřazení nástrojů.

V interaktivním čte bez přiřazení může uživatel s přístupem k dovednostem domény přes `ai_tools_load_skill` načíst vybranou dovednost podle názvu i se schématy povolených nástrojů. Při ručním přiřazení je tento nástroj omezen na přiřazené dovednosti. Při přímém `GET /admin/rest/ai/tools/load-skill?name=PageBuilder_1.0` je zapotřebí hlavička `X-WebJET-AI-Assistant` s ID asistenta a oprávnění `cmp_ai_button` ; volání nástroje hlavičku doplní automaticky. Přiřazení nástrojů z dovedností se na serveru vyhodnocují i před načtením jejich textu modelem, aby zůstaly zachovány kontroly oprávnění. Server proto může číst celé instrukce z databáze při sestavování přiřazení; úspora se týká textu odesílaného modelu.

Načtený text pokračuje jako výsledek nástroje. Při četě s kontextem u poskytovatele zůstává v historii a další krok odešle pouze nový výsledek nástroje. Uložený čet při pokračování z potvrzené odpovědi ve stejné zprávě použije i obsah příloh z historie. Pokud takové odpovědi chybí identifikátor, odešle původní obsah příloh spolu s výsledky nástrojů. Bez tohoto kontextu se předají výsledky aktuálního požadavku včetně načtených dovedností; nový samostatný požadavek je načte podle potřeby znovu. Asistent má dovednost opětovně použít jen při shodné verzi v seznamu. Změna verze nebo chybějící text v kontextu znamená, že si má vyžádat aktuální obsah. Tím se vynechají nepoužité dovednosti, ale text ponechaný v historii může nadále vstupovat do účtované spotřeby tokenů.

Backendová volání bez interaktivního cyklu nástrojů, například RAG, dostávají úplné instrukce přiřazených dovedností přímo v promptě. Nevyžadují oprávnění k načítacímu nástroji; přiřazení dovedností zůstávají omezeny na doménu asistenta.

Text dovednosti zůstává opakovatelně použitelným návodem. Odkazy `@tool(...)` a `@group(...)` se rozbalí, ale makra vstupu, například `{inputText}`, `{userPrompt}`, jazykové či doplňkové parametry, se v načteném textu nenahrazují hodnotami aktuálního požadavku. Makra vyžadující automatické dosazení ponechte v hlavních instrukcích asistenta, aby se při dalším použití dovednosti nepřebíraly staré hodnoty. Stručný seznam dovedností se připojuje až po rozbalení hlavních instrukcí, takže ani ukázky maker v jeho textech nevloží uživatelský vstup do seznamu.

Následující příklad přímého volání můžete spustit v konzoli prohlížeče v administraci pod účtem s právem `menuConfig`.

```javascript
const url = "/admin/rest/ai/tools";
const headers = { "X-CSRF-Token": window.csrfToken };
const { tools } = await (await fetch(url + "/preview", { headers })).json();
if (tools.some(tool => tool.name === "configuration_get_autocomplete_detail")) {
    const details = await (await fetch(url + "/details?names=configuration_get_autocomplete_detail", { headers })).json();
    const [configuration] = details.tools;
    console.log(configuration.inputSchema);
    const response = await fetch(url + "/" + configuration.name + "/call", {
        method: "POST",
        headers: { ...headers, "Content-Type": "application/json" },
        body: JSON.stringify({ name: "smtpPort" })
    });
    if (response.ok) console.log(await response.json());
}
```

Nástroj `configuration_get_autocomplete_detail` vyžaduje název proměnné v poli `name`. Pro hodnotu `"smtpPort"` provede `GET /admin/rest/settings/configuration/autocomplete/detail?name=smtpPort`. Při každém volání WebJET znovu ověří přístup uživatele. Při citlivé proměnné vynechá hodnoty a vrátí `redacted: true` ; pole `configured` uvádí, zda má proměnná neprázdnou hodnotu v běžící aplikaci.

Argumenty dalších nástrojů sestavte podle jejich `inputSchema`. Standardní zděděný handler `/all` při serverovém stránkování ve výchozím nastavení použije velikost stránky 20. Nástroj `configuration_get_all` vrací celý dostupný seznam a argumenty `page` i `size` odmítne podle anotace `@Datatable(clientSidePaging = true)`. Při větším seznamu použijte `configuration_get_autocomplete` s argumentem `{"term":"smtp"}` a poté načtěte detail podle přesného názvu.

Společné instrukce pro asistenty při známém ID upřednostňují dostupný nástroj `exists` k ověření existence, `get_one` k načtení údajů a filtrované `find_by_columns`, vyhledávání nebo autocomplete při hledání podle názvu. `get_all` pro vyhledání jednoho záznamu nemají používat: některé implementace ignorují stránkování a mohou vrátit miliony záznamů. Výjimkou je požadavek na seznam, který nelze splnit cíleným nástrojem a při kterém popis nástroje zaručuje omezený rozsah odpovědi. Pokud cílený nástroj chybí, asistent si vyžádá přesné ID nebo vysvětlí chybějící možnost.

Pro operaci s `@RequestBody` vložte data do vlastnosti `body`. Tělo editoru tak může obsahovat stejná pole `action` a `data` jako při přímém volání `/editor`. Limit jednoho JSON volání je 1 MiB. Při větším požadavku API vrátí HTTP 413.

Pole `required` platí vždy pro objekt, ve kterém schématu je uvedeno. Například `webpages_edit` vyžaduje argument `body` av něm pole `title`, `navbar` a `editorFields.groupDetails.groupId`. Schéma může společné nebo rekurzivní typy uložit do `$defs` a odkázat na ně přes `$ref` ; tyto odkazy jsou součástí popisu typu a nevkládají se do argumentů volání. Administrace odkazy rozbalí v náhledu **Schéma** av seznamu **Povinné argumenty** zobrazí i cesty `body.title` a `body.navbar`. Volba **JSON** zachovává přesné strojní schéma. Asistent dostává úplné JSON schéma včetně definic a vnořených požadavků.

Povinnost polí se odvozuje z anotací `@NotBlank`, `@NotEmpty` a `@NotNull`, stejně jako v `DataTableColumnEditor` pro frontend. Generátor čte také zděděná a `transient` pole zpřístupněná přes getter/setter a respektuje názvy JSON vlastností. Seznam povinných polí nenahrazuje inicializaci editoru: před vytvořením má asistent načíst podporované výchozí údaje nového záznamu, před úpravou úplný záznam a zachovat vnořené údaje editoru.

Další pravidla ověřuje stávající backendová validace. Asistent obdrží odpověď včetně `fieldErrors`, `error` a notifikací, i když má HTTP stav 200. Při odmítnutém uložení má podle chyby opravit argumenty a zopakovat volání s opravenými údaji. Nezměněný zápis se neopakuje; při nejistém výsledku nebo možném částečném uložení dávky se nejprve ověří stav cíleným čtením.

Při přímém volání `DELETE /{id}` vrací `DatatableRestControllerV2` pole `result`. Pokud kontrolér přidal oznámení přes `addNotify()`, odpověď obsahuje také seznam `notify`. U nástrojů `webpages_delete` a `groups_delete` může `result=true` znamenat i přijetí žádosti o smazání ke schválení. Před oznámením výsledku proto zkontrolujte text oznámení.

Volání AI nástrojů `webpages_delete`, `groups_delete` a `groups_handle_editor` s `action=remove` umožňují pouze přesun do koše. Pokud by se stránka nebo složka smazaly natrvalo, server vrátí HTTP 409. Stejná ochrana platí při vynechání existující kopie ze zaslaného seznamu `editorFields.groupCopyDetails`. Pokud zařazení kopií neměníte, vynechejte celé pole. Přímá volání REST API mimo AI nástrojů si zachovávají původní chování.

Prohlížeč provede volání nástroje a odešle WebJETu jeho název, argumenty, HTTP stav a odpověď backendu. WebJET určí výsledek `success`, `validation_error`, `rejected`, `unknown` nebo `partial`. Argumenty ověřuje před každým novým voláním. Asistent tak dostane i chybu již provedeného pokusu.

Při nativním volání v trvalém četě WebJET uloží identifikátor odpovědi a identifikátor volání poskytovatele. Výsledek přiřadí k volání podle identifikátoru. Poskytovatel již má původní argumenty v historii, takže je WebJET při odeslání výsledku vynechá. Při chybě validace odešle důvod odmítnutí a `executed=false`. Závěrečná textová odpověď může obsahovat JSON.

Pokud OpenAI vrátí neplatný JSON v argumentech nabídnuté funkce, WebJET požádá model o opravu ještě před spuštěním nástroje. Pokud ve volání chybí identifikátor, WebJET zopakuje poslední požadavek na model včetně již získaného výsledku nástroje. Na jedno rozhodnutí připadají nejvýše dvě opravy. Spotřeba tokenů se započítá za každý pokus.

U textového protokolu musí volání nástroje obsahovat právě jedno rozhodnutí ve formátu JSON. Otázka nebo závěrečná odpověď může být obyčejný text. Pokud model spojí volání s předpovídaným výsledkem, WebJET odmítne celou odpověď. Při neplatném JSON nebo argumentech obdrží asistent strukturovanou zpětnou vazbu s chybou, odmítnutým rozhodnutím a údajem `executed=false`. Obsah odmítnutého rozhodnutí je omezen na 32 768 znaků a případné zkrácení označuje `responseTruncated`. Zpětná vazba je vstupním údajem, nikoli novým požadavkem uživatele ani systémovou instrukcí.

Ochrana před opakovaným zápisem neodesílá stejný požadavek podruhé. Namísto ukončení úlohy poskytne asistentovi důvod odmítnutí, aby mohl opravit argumenty nebo zvolit čtení. Totéž platí pro další zápis po nejistém nebo částečném výsledku. Počet oprav rozhodnutí a počet provedených nástrojů zůstávají omezené. Opakování zachová původní požadavek, přílohy a skutečné výsledky nástrojů v historii poskytovatele nebo ve vstupu při opakování požadavku. Samostatný model pro posuzování závěrečné odpovědi se nevolá; rozhraní zobrazuje také skutečné výsledky zápisů z backendu.

V uloženém četě se extrahovaný obsah příloh uchová při původní zprávě uživatele. Navazující požadavky a volání nástrojů obdrží také obsah poslední přiložené sady souborů a požadavek, se kterým byly odeslány. Asistent tak může použít přiložený článek i po doplnění cílové složky. Obsah zůstává zdrojovými údaji; nenahrazuje instrukce asistenta ani aktuální požadavek uživatele. Opakované použití nevyvolá novou analýzu téhož obrázku.

Audit rozlišuje `TOOL_REQUESTED` (připravené volání), `ANSWER_COMPLETED` (dokončená odpověď) a `TOOL_DECISION_REJECTED` (odmítnuté rozhodnutí). Dokončená odpověď sama o sobě neznamená úspěšný zápis. Při odmítnutí se zaznamená důvod a původní odpověď v rozsahu nastaveného limitu auditovaného obsahu; při limitu `0` se obsah nezapisuje.

Při chybě poskytovatele v ukládaném četě audit obsahuje také fázi selhání (`prepareInput` nebo `generation`) a jeho diagnostickou zprávu s odstraněnými přihlašovacími údaji. Diagnostika respektuje limit auditovaného obsahu; uživateli se nadále zobrazí lokalizovaná chyba.

Při volání přes `/call` uvádí hlavička odpovědi `X-WebJET-AI-Tool-Response` typ výstupu nástroje. U typu `empty` může úspěšná odpověď HTTP 200 přijít bez těla, u typu `text` může obsahovat prázdný řetězec. Pokud argumenty asistenta poruší vstupní schéma, WebJET vrátí HTTP 400 s hodnotou hlavičky `invalid-arguments` av těle uvede důvod odmítnutí. K této kontrole dochází před spuštěním cílové metody.

Pokud projekt chrání cílovou URL vlastním servletovým filtrem, jeho URL vzor musí pokrývat i volání příslušného nástroje. Společným vzorem může být například `/admin/rest/*`. Pokud by při překladu požadavku kontejner vynechal filtr cílové URL nebo vybral jiný servlet, WebJET volání odmítne.

### Odkaz na pořízený záznam v AI četě

Pokud má záznam vlastní adresu v administraci, přidejte na DataTable kontroler anotaci `@AiToolResultLink` s cestou na příslušnou obrazovku. Například pro aplikaci s editorem na `/apps/catalog/admin/products/` stačí jedna anotace.

```java
@AiToolResultLink("/apps/catalog/admin/products/?id={id}")
```

WebJET dosadí za `{id}` identifikátor z vráceného záznamu. U standardního kontroléru se stejná deklarace použije pro `add` i pro akci `create` v editoru. Při vlastním REST nástroji umístěte anotaci přímo na metodu, která vytváří záznam. Čet zobrazí **Otevřít výsledek** i při návratu k uložené odpovědi.

Pro jiný název pole použijte `idField`. Například složku vrací `groupId` a strom stránek ji otevře přes parametr `groupid`. Při zadání existujícího ID kontrolér složku upraví, proto `excludeSubmittedIds = true` vynechá odkaz na takovou složku.

```java
@AiToolResultLink(value = "/admin/v9/webpages/web-pages-list/?groupid={id}",
    idField = "groupId", excludeSubmittedIds = true, permission = "menuWebpages")
```

Použijte identifikátor, podle kterého cílová obrazovka umí vyhledat přesně daný záznam i po obnovení stránky. Pokud takovou adresu nemá, anotaci vynechejte.

Při hromadném vytvoření se do hlavičky odpovědi nástroje vejde nejvýše 6 KiB odkazů. V historii uloženého četu se odkazy sestaví ze všech potvrzených řádků původní odpovědi.

## Filtrování podle domény

Pokud Spring DATA repozitář implementuje rozhraní `DomainIdRepository`, třída `DatatableRestControllerV2` pracuje s hodnotou `domainId`. Při čtení a vyhledávání existujícího záznamu během importu se doménový filtr použije v cloudu nebo při zapnuté konfigurační proměnné `enableStaticFilesExternalDir`. Při ukládání přes `/editor` WebJET doplní doménu nového záznamu a při aktualizaci ověří zaslané `domainId`.

Očekávanou doménu vrací chráněná metoda `getDomainId()`. Její výchozí implementace používá aktuální doménu z `CloudToolsForCore.getDomainId()`. Hodnota se používá při standardním získání jednoho nebo všech záznamů, mazání, vyhledání záznamu přes `findItemBy`, výpočtu částek a při doplnění nebo kontrole `domainId` během uložení.

Pokud má controller pracovat s jinou než aktuální doménou, přepište metodu `getDomainId()`. Stejnou metodu použijte i ve vlastních repozitářových dotazech controlleru:

```java
@Override
protected int getDomainId() {
    return DomainIdScopeResolver.resolve(EnumerationDataBean.class);
}
```

V příkladu controller spravuje pomocné záznamy `CustomFieldsEntity`, ale jejich doménový rozsah určuje `EnumerationDataBean`. Resolveru se proto předává anotovaná kontextová třída, ne nutně typ entity použité v repozitáři.

Anotace [`@DomainIdCommon`](../../../../src/main/java/sk/iway/iwcm/system/multidomain/DomainIdCommon.java) označuje entitu, jejíž data jsou společná pro všechny domény. Je dostupná během běhu aplikace a vztahuje se i na podtřídy. Vyhodnocuje ji třída [`DomainIdScopeResolver`](../../../../src/main/java/sk/iway/iwcm/system/multidomain/DomainIdScopeResolver.java):

- pro anotovanou třídu vrátí hodnotu konfigurační proměnné `domainIdCommon` ; pokud není nastavena na kladné číslo, použije doménu `1`,
- pro neanotovanou nebo neznámou třídu vrátí aktuální doménu,
- třídu lze zadat jako `Class<?>` nebo její úplné jméno (`FQDN`).

Entitu označíte následovně:

```java
@Entity
@DomainIdCommon
public class EnumerationDataBean {
    // ...
}
```

Samotná anotace nemění databázové dotazy automaticky. Controller musí použít `DomainIdScopeResolver` v přepsané metodě `getDomainId()` a služby s vlastními dotazy musí použít výsledek resolveru explicitně. Označení proto používejte pouze pro data, která mají být skutečně sdílena a upravována ze všech domén.

## Metody pro manipulaci s daty

Třídu můžete konstruovat is repozitářem ```NULL```, v takovém případě je třeba implementovat metody pro práci s daty:

```java
/**
 * Vlozi NOVU entitu do databazy
 * @param entity
 * @return
 */
public T insertItem(T entity)

/**
 * Ulozi existujucu entitu do databazy
 * @param entity
 * @param id
 * @return
 */
public T editItem(T entity, long id)

/**
 * metoda pre ziskanie entity s rovnakou hodnotou v stlci propertyName ako hodnota v obj
 * @param propertyName
 * @param obj
 * @return
 * @throws IllegalAccessException
 * @throws NoSuchMethodException
 * @throws InvocationTargetException
 */
public List<T> findItemBy(String propertyName, T original)

/**
 * Zmaze danu entitu z databazy
 * @param entity
 * @param id
 * @return
 */
public boolean deleteItem(T entity, long id)

/**
 * Ziska z databazy entitu so zadanym id
 * @param id
 * @return
 */
public T getOneItem(long id)

/**
 * Ziska z databazy vsetky zaznamy
 * @param pageable
 * @return
 */
public Page<T> getAllItems(Pageable pageable)

/**
 * Vrati vsetky zaznamy, pricom vykona volanie metody addSpecSearch,
 * cize je mozne pouzit URL parametre na filtrovanie vsetkych zaznamov.
 * @param empty - prazdny objekt (je potrebny kvoli vytvoreniu instance)
 * @param pageable
 * @return
 */
public Page<T> getAllItemsIncludeSpecSearch(T empty, Pageable pageable) {

/**
 * Do objektu searchProperties naplni hladane vyrazy, vrati pripadne upraveny ExampleMatcher
 * @param params
 * @param searchProperties - vratena mapa request parametrov pre vyhladavanie
 * @param searchWrapped
 * @param matcher - ak sa jedna o exampleMatcher, moze byt null
 * @param isExampleSearch
 * @return
 */
public ExampleMatcher getSearchProperties(Map<String, String> params, Map<String, String> searchProperties, BeanWrapperImpl searchWrapped, ExampleMatcher matcher, boolean isExampleSearch) {

/**
 * Vyhlada objekty podla zadaneho search objektu a pripadnych parametrov z requestu
 * @param params
 * @param pageable
 * @param search
 * @return
 */
public Page<T> searchItem(@RequestParam Map<String, String> params, Pageable pageable, T search)
```

v implementaci můžete využít již existující API, např.:

```java
@Override
public Page<DomainRedirectBean> getAllItems(Pageable pageable) {
    List<DomainRedirectBean> listedBeans = DomainRedirectDB.getAllRedirects();
    return new DatatablePageImpl<>(listedBeans);
}

@Override
public DomainRedirectBean insertItem(DomainRedirectBean entity) {
    DomainRedirectDB.insert(entity);
    return entity;
}

@Override
public DomainRedirectBean editItem(DomainRedirectBean entity, long id) {
    entity.setRedirectId((int)id);
    return DomainRedirectDB.update(entity);
}

@Override
public boolean deleteItem(DomainRedirectBean entity, long id) {
    DomainRedirectDB.delete((int)id);
    return true;
}

@Override
public Page<T> searchItem(Map<String, String> params, Pageable pageable, T search) {

}
```

Pokud potřebujete upravit data před uložením, nebo provést akci po uložení do databáze (např. nastavit datum uložení, nebo ```domainId```) použijte metodu ```beforeSave``` nebo ```afterSave```:

```java

    /**
	 * Metoda volana pred insert/save danej entity,
	 * da sa pouzit na nastavenie udajov, napr. datum ulozenia, domainId a podobne
	 * @param entity
	 */
    @Override
    public void beforeSave(InsertScriptBean entity) {
        //nastav datum ulozenia
        entity.setSaveDate(new Date());

        //nastav korektne domainId
        int domainId = CloudToolsForCore.getDomainId();
        entity.setDomainId(domainId);
        //nastav aj na inner objekty
        if (entity.getGroupIds()!=null) {
            for (InsertScriptGroupBean isg : entity.getGroupIds()) {
                isg.setDomainId(domainId);
            }
        }
    }

    /**
	 * Metoda volana pred duplikovanim danej entity,
	 * da sa pouzit na resetovanie udajov, napr. priradena default stranka adresara a podobne
	 * @param entity
	 */
	public void beforeDuplicate(T entity) {

	}

    /**
	 * Called before duplicating an entity, with the ID of the source entity.
	 * The default implementation preserves compatibility with controllers that
	 * override {@link #beforeDuplicate(Object)}.
	 * @param entity entity prepared for insertion
	 * @param originalId ID of the source entity
	 */
	public void beforeDuplicate(T entity, Long originalId) {

	}

    /**
	 * Metoda volana po duplikovanim danej entity,
	 * da sa pouzit na dokopirovanie udajov, napr. media web stranky
	 * @param entity - novo ulozena (zduplikovana) entita
	 * @param originalId - ID povodneho zaznamu ktory sa duplikoval
	 */
	public void afterDuplicate(T entity, Long originalId) {

	}

    /**
	 * Metoda volana po ulozeni entity.
	 * POZOR: pre novo vytvaranu entitu bude jej ID ulozene len v saved entite, povodna entity bude mat ID=0
	 * @param entity - povodna odoslana entita
	 * @param saved - uz ulozena verzia entity
	 */
    @Override
    public void afterSave(UserDetailsEntity entity, UserDetails saved) {
        Integer userId = saved.getId().intValue();
        ...
    }

    /**
	 * Metoda volana po zmazanim enity z DB, moze vykonat dodatocne akcie
	 * napr. zmazanie suborov z disku, ulozenie do archivu,
	 * alebo obnovu cache objektov
	 * @param entity
	 * @return
	 */
    @Override
    public void afterDelete(UserGroupsEntity entity, long id) {
        UserGroupsDB.getInstance(true);
    }

    /**
	 * Metoda sa vola pri importe po kazdom chunku
	 * @param chunk - aktualny chunk
	 * @param totalChunks - celkovy pocet chunkov
	 */
	public void afterImportChunk(int chunk, int totalChunks) {

	}
```

Metoda ```public void afterSave(T entity, T saved)``` je volána po uložení entity - objekt ```entity``` je původní odeslaný objekt, ```saved``` je uložena verze. Při novém záznamu se ```ID``` nachází jen v ```saved``` entitě. Pokud používáte metody pro aktualizaci cache nezapomeňte implementovat i metodu public ```void afterDelete(T entity, long id)``` vyvolanou po smazání záznamu.

!>**Upozornění:** nedoporučujeme přepsat přes anotaci ```@Override``` REST metody, vždy přepisujte ve vaší třídě ```xxxItem``` metody.

Při duplikování záznamu je třeba přijatým datům "smazat" hodnotu ID atributu. Typicky se jedná o atribut se jménem ```id```, ale nemusí to platit vždy. Jméno atributu se tedy hledá podle nastavené anotace ```DataTableColumnType.ID```.

Při použití [vnořených/doplňkových atributů](../datatables-editor/datatable-columns.md#vnořené-atributy) ve formě ```editorFields``` lze implementovat metody ```processFromEntity``` pro nastavení ```editorFields``` atributů nebo ```processToEntity``` pro nastavení atributů v entitě z ```processToEntity```. Metody se automaticky volají při čtení všech záznamů, při získání jednoho záznamu, vyhledávání nebo při ukládání dat.

```java
	/**
	 * Vykona upravy v entite pred vratenim cez REST rozhranie
	 * napr. vyvola potrebne editorFields nastavenia (from entity to editorFields)
	 * @param entity
	 * @param action - typ zmeny - create,edit,getall...
	 */
	public T processFromEntity(T entity, ProcessItemAction action) {
		return entity;
	}

	/**
	 * Vykona upravy v entite pri zapise cez REST rozhranie
	 * napr. vyvola potrebne editorFields nastavenia (from editorFields to entity)
	 * @param entity
	 * @param action - typ zmeny - create,edit,getall,
	 */
	public T processToEntity(T entity, ProcessItemAction action) {
		return entity;
	}
```

Při přepsání metod ```getAllItems``` nebo ```searchItem``` je třeba vyvolat metodu ```processFromEntity``` na každém elementu vráceného seznamu. Efektivně můžete zavolat metodu ```processFromEntity(Page<T> page, ProcessItemAction action)``` nad ```Page``` objektem, která pro všechny záznamy z ```Page``` objektu zavolá metodu ```processFromEntity(T entity, ProcessItemAction action)```.

## Filtrování při zobrazení všech záznamů

Někdy je třeba i při zobrazení všech záznamů filtrovat data (např. u vnořené datatabulky podle nějaké skupiny nebo podle práv uživatele).

Existuje metoda ```Page<T> DatatableRestControllerV2.getAllItemsIncludeSpecSearch(T empty, Pageable pageable)```, kterou můžete použít ve vaší implementaci. Její volání zajistí provedení metod ```addSpecSearch``` i při získání všech záznamů. Tam můžete implementovat dodatečné podmínky.

```java
@Override
public Page<UserDetailsEntity> getAllItems(Pageable pageable) {

    DatatablePageImpl<UserDetailsEntity> page = new DatatablePageImpl<>(getAllItemsIncludeSpecSearch(new UserDetailsEntity(), pageable));

    page.addOptions("editorFields.emails", UserGroupsDB.getInstance().getUserGroupsByTypeId(UserGroupDetails.TYPE_EMAIL), "userGroupName", "userGroupId", false);
    page.addOptions("editorFields.permisions", UserGroupsDB.getInstance().getUserGroupsByTypeId(UserGroupDetails.TYPE_PERMS), "userGroupName", "userGroupId", false);
    page.addOptions("editorFields.enabledItems", moduleItems, "itemKey", "itemKey", false);
    page.addOptions("editorFields.permGroups", (new PermissionGroupDB()).getAll(), "title", "id", false);

    return page;
}

@Override
public void addSpecSearch(Map<String, String> params, List<Predicate> predicates, Root<UserDetailsEntity> root, CriteriaBuilder builder) {

    Identity user = UsersDB.getCurrentUser(getRequest());

    //Check user permissions and return for this user editable entities
    if(!user.isEnabledItem("users.edit_admins")  && user.isEnabledItem("users.edit_public_users")) {
        predicates.add(builder.isFalse(root.get("admin")));
    } else if(user.isEnabledItem("users.edit_admins")  && !user.isEnabledItem("users.edit_public_users")) {
        predicates.add(builder.isTrue(root.get("admin")));
    } else if(!user.isEnabledItem("users.edit_admins")  && !user.isEnabledItem("users.edit_public_users")) {
        //If user doesnt have admin and public perm in same time
        predicates.add(builder.isFalse(root.get("admin")));
        predicates.add(builder.isTrue(root.get("admin")));
    }

    SpecSearch<UserDetailsEntity> specSearch = new SpecSearch<>();
    String permissions = params.get("searchEditorFields.permisions");
    if (permissions!=null) {
        specSearch.addSpecSearchPasswordProtected(permissions, "userGroupsIds", predicates, root, builder);
    }
    String emails = params.get("searchEditorFields.emails");
    if (emails!=null) {
        specSearch.addSpecSearchPasswordProtected(emails, "userGroupsIds", predicates, root, builder);
    }
    int userGroupId = Tools.getIntValue(params.get("userGroupId"), -1);
    if (userGroupId>0) {
        specSearch.addSpecSearchPasswordProtected(userGroupId, "userGroupsIds", predicates, root, builder);
    }

    super.addSpecSearch(params, predicates, root, builder);
}
```

## Neexistující atributy v editoru

Standardně z editoru nemusí přicházet všechny atributy entity, proto se před uložením spojují hodnoty stávající entity a dat zaslaných z editoru. Přepíší se všechny atributy s hodnotou odlišnou od ```null```.

Automatický přenos hodnoty ```null``` se týká pouze atributů označených anotací ```@DataTableColumn```. V rámci těchto atributů se přenese pro Java typy ```java.util.Date```, ```java.sql.Date```, ```LocalDate```, ```LocalDateTime``` a objektová pole s ```inputType = DataTableColumnType.NUMBER```, která podporují ```null```, aby je bylo možné v editoru vyprázdnit. U atributů bez anotace ```@DataTableColumn``` se vstupní hodnota ```null``` ignoruje a zachová se původní hodnota entity, i když se jedná o datový typ. Primitivní číselné typy hodnotu ```null``` nepodporují.

Při importu se hodnota ```null``` pro tyto datové atributy a ```NUMBER``` automaticky přenese pouze tehdy, když se jejich sloupec nachází v hlavičce importovaného Excel souboru. Společný seznam ```importedColumns``` se vytváří z hlavičky nezávisle na hodnotách v jednotlivých řádcích. Vynechaný sloupec zachová hodnotu existující entity; prázdná buňka nebo explicitní hodnota ```NULL``` v importovaném sloupci ji vynuluje. Povinná pole nadále podléhají validaci, například ```@NotNull```.

Pro datum uložené v jiném typu, například ```Instant```, ```Timestamp``` nebo ```Long```, případně pro ```TEXT_NUMBER```, lze přenos ```null``` zapnout pomocí ```alwaysCopyProperties = { true }```. Toto nastavení vynutí přenos i při vynechaném sloupci importu. Hodnotou ```false``` se automatický přenos pro podporované datové typy a ```NUMBER``` vypne. Toto spojení se provádí v metodě ```public T editItem(T entity, long id)``` s využitím ```NullAwareBeanUtils.copyProperties(entity, one);```.

## Obnovení dat po uložení

Voláním metody ```setForceReload(true);``` lze vynutit obnovení dat datatabulky po uložení.

Je to nutné pokud se uložený objekt přesune do jiného adresáře a podobně. Ukázka je ve [WebpagesRestController.java](../../../../src/main/java/sk/iway/iwcm/editor/rest/WebpagesRestController.java).

U datatabulky s `serverSide: false` se po úpravě jednoho záznamu zobrazí strana, na které se nachází podle aktuálního třídění a filtrování. Záznam se vyhledá podle pole `reloadRowKey`, ve výchozím nastavení podle `editorId`. Pokud po úpravě přestane vyhovovat filtru nebo již není v načtených údajích, zachová se původní strana, případně poslední platná strana. Rovněž se zachová strana při hromadné editaci a mazání. Pokud smazáním posledního řádku zanikne poslední strana, zobrazí se předchozí platná strana. Při prázdném seznamu se zobrazí první strana s prázdným stavem. Po vytvoření záznamu se vynuceným obnovením stránkování resetuje na první stranu.

## Číselníky pro select boxy

Pro select boxy v editoru a automatickou konverzi ID na hodnota (např. ```templateId``` na jméno šablony) je ve WebJETu přidáno rozšíření ```PageImpl``` objektu [DatatablePageImpl.java](../../../../src/main/java/sk/iway/iwcm/system posílat číselníková data.

Tyto se automaticky nastaví do ```options``` objektu v columns definici editor objektu a automaticky se také použijí pro převod ID-hodnota.

Příklad je v [TranslationKeyController.java](../../../../src/main/java/sk/iway/iwcm/components/translation_keys/rest/TranslationKeyController.java) a [WebpagesRestController.java](../../../../src/main/java/sk/iway/iwcm/editor/rest/WebpagesRestController.java):

```java
    //najlepsie riesenie je prepisat metodu getOptions a doplnit page.addOptions metody
    @Override
    getOptions(DatatablePageImpl<T> page) {
        LayoutService ls = new LayoutService(getRequest());
        page.addOptions("lng", ls.getLanguages(false, true), "label", "value", false);
    }

    //Ukazka pouzitia so standardnym Spring DATA repozitarom a prepisanim metody getAllItems
    @Override
    public Page<TranslationKeyEntity> getAllItems(Pageable pageable) {
        DatatablePageImpl<TranslationKeyEntity> page = new DatatablePageImpl<>(translationKeyService.getTranslationKeys(getRequest(), pageable));
        LayoutService ls = new LayoutService(getRequest());
        page.addOptions("lng", ls.getLanguages(false, true), "label", "value", false);
        return page;
    }

    //Ukazka pouzitia bez Spring DATA repozitara a prepisanim metody getAll
    @Override
    public Page<DocDetails> getAllItems(Pageable pageable) {
        int groupId = Tools.getIntValue(request.getParameter("groupId"), Constants.getInt("rootGroupId"));

        Prop prop = Prop.getInstance(request);
        WebpagesService ws = new WebpagesService(groupId, prop);

        DatatablePageImpl<DocDetails> page = new DatatablePageImpl<>(ws.getPages());
        page.addOptions("tempId", ws.getTemplates(), "tempName", "tempId", true);
        page.addOptions("menuDocId,rightMenuDocId", ws.getMenuList(), "title", "docId", false);
        page.addOptions("headerDocId,footerDocId", ws.getDocList(), "title", "docId", false);

        return page;
    }
```

Při volání ```page.addOptions``` nastavuje třetí ```true/false``` parametr přidání původního ```Java Beanu``` do výstupního objektu. Je-li nastaveno na ```true```, v JSON objektu bude původní Bean dostupný v objektu original. Lze toho využít k získání dat např. šablony:

```javascript
setCssStyle() {
    //console.log("this.json.options=", this.datatable.DATA.json);
    for (let template of this.datatable.DATA.json.options.tempId) {
        //console.log("Testing temp: ", template.label, "id=", template.original.tempId, " json.tempId=", this.json.tempId);
        if (template.original.tempId == this.json.tempId) {
            ...
        }
    }
}
```

## Vyhledávání

Existují 2 režimy vyhledávání:

- `ByExample` - ​​využívá metodu `Example<T> exampleQuery = Example.of(search, matcher);` která nastaví vyhledávací podmínky do `search` entity a následně ji použije pro vyhledávání. V entitě musí být všechny atributy jako objekty, ty co mají `NULL` hodnotu se do vyhledávání nepoužijí. Takové vyhledávání nepodporuje všechny možnosti.
- `Specification` - ​​využívá dynamické vytvoření SQL podmínek, repozitář musí rozšiřovat `JpaSpecificationExecutor<T>`. Toto je **doporučené řešení** a umožňuje vyhledávání podle rozsahu dat a také použití speciálního vyhledávání.

Upozornění: pro **Oracle** databázi je třeba nastavit vyhledávání bez ohledu na velikost písma a diakritiku nastavením SQL. Standardně to zajišťuje `trigger tgg_after_logon_ci_ai`, který WebJET automaticky vytvoří. Pokud vyhledávání nefunguje správně, ověřte, že je správně definován:

```sql
CREATE or REPLACE TRIGGER tgg_after_logon_ci_ai
    AFTER LOGON ON SCHEMA
    DECLARE
    BEGIN
        EXECUTE IMMEDIATE 'ALTER SESSION SET NLS_SORT=BINARY_AI NLS_COMP=LINGUISTIC';
    END;
```

Oracle nepodporuje vyhledávání bez ohledu na velikost písma a diakritiky v `clob` sloupcích. Pro tento případ WebJET ale použije funkci `LOWER` před vyhledáváním, což umožní vyhledávání bez ohledu na velikost písmen. Seznam názvů JPA atributů, pro které se funkce použije, je definován v konf. proměnné `jpaToLowerFields`. Podmínkou je použití repozitáře, který rozšiřuje `JpaSpecificationExecutor<T>`.

### Vyhledávání podle rozsahu dat

Pro vyhledávání podle rozsahu dat je třeba zkombinovat vyhledávání by Example a specifickou podmínku. DT v ```app.js``` posílá hodnotu s prefixem ```daterange:```, podle které se následně použije vyhledávání v ```DatatableRestControllerV2.searchItem```. Využije se zkombinování hodnot v metodě:

```java
private Specification<T> getSpecFromRangeAndExample(Map<String, String> ranges, Example<T> example) {
```

Podmínkou je, aby Spring DATA repozitář rozšiřoval i ```JpaSpecificationExecutor```, příklad je v [RedirectsRepository](../../../../src/main/java/sk/iway/iwcm/system/RedirectsRepository.java):

```java
package sk.iway.iwcm.components.redirects;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.stereotype.Repository;

@Repository
public interface RedirectsRepository extends JpaRepository<RedirectBean, Long>, JpaSpecificationExecutor<RedirectBean> {
}
```

!>**Upozornění:** všechny JPA repozitáře je nutné definovat jako public, jinak nebudou dostupné v klientských projektech.

### Speciální vyhledávání

V případě potřeby provedení speciálního vyhledávání je možné přepsat metodu `addSpecSearch`, ve které je možné implementovat specifickou podmínku. Příklad je v [GroupSchedulerRestController.java](../../../../src/main/java/sk/iway/iwcm/editor/rest/GroupSchedulerRestController.java) kde se vyhledává podle jména uživatele i podle parametru:

```java
@Override
@SuppressWarnings("unchecked")
public void addSpecSearch(Map<String, String> params, List<Predicate> predicates, Root<AuditLogEntity> root, CriteriaBuilder builder) {
    String searchUserFullName = params.get("searchUserFullName");
    if (Tools.isNotEmpty(searchUserFullName)) {
        //ziskaj zoznam IDecok userov, ktory maju dane meno
        List<Integer> userIds = (new SimpleQuery()).forListInteger("SELECT DISTINCT user_id FROM users WHERE first_name LIKE ? OR last_name LIKE ?", "%"+searchUserFullName+"%", "%"+searchUserFullName+"%");
        if (userIds.size()>0) predicates.add(root.get("userId").in(userIds));
    }
    //pridaj vyhladavanie podla modu
    String mode = getRequest().getParameter("mode");
    if ("history".equals(mode)) predicates.add(builder.isNull(root.get("datePrepared")));
    else predicates.add(builder.isNotNull(root.get("datePrepared")));
}
```

!>**Upozornění:** JPA Repozitář musí dědit iz ```JpaSpecificationExecutor```, příklad:

```java
@Repository
public interface GroupSchedulerDtoRepository extends JpaRepository<GroupSchedulerDto, Long>, JpaSpecificationExecutor<GroupSchedulerDto> {

    Page<GroupSchedulerDto> findAllByGroupIdAndWhenToPublishIsNotNull(Pageable pageable, Long groupId);

    Page<GroupSchedulerDto> findAllByGroupIdAndWhenToPublishIsNull(Pageable pageable, Long groupId1);
}
```

#### Podpůrné metody

Kromě obecné metody ```addSpecSearch``` (která interně volá následující speciální metody) je možné použít metody ze třídy [SpecSearch](../../../../src/main/java/sk/iway/iwcm/system/datatable/SpecSearch.java):

**Hledání podle jména/příjmení**

Vyhledávání podle zadaného jména/příjmení v ```paramValue```, přičemž nalezené ID uživatelů se hledají jako IN v ```jpaProperty```:

```addSpecSearchUserFullName(String paramValue, String jpaProperty, List<Predicate> predicates, Root<T> root, CriteriaBuilder builder)```

príklad použitia:

```java
@Override
public void addSpecSearch(Map<String, String> params, List<Predicate> predicates, Root<DocDetails> root, CriteriaBuilder builder) {

    SpecSearch<DocDetails> specSearch = new SpecSearch<>();

    //vyhladanie na zaklade Meno autora, hladane v DB tabulke nasledne v stlpci authorId
    String searchAuthorName = params.get("searchAuthorName");
    if (searchAuthorName != null) {
        specSearch.addSpecSearchUserFullName(searchAuthorName, "authorId", predicates, root, builder);
    }

    super.addSpecSearch(params, predicates, root, builder);

}
```

**Hledání podle čárkou odděleného seznamu**

Pro hledání podle čárkou odděleného seznamu ID (např. skupiny uživatelů) lze použít metodu ```addSpecSearchPasswordProtected(String userGroupName, String jpaProperty, List<Predicate> predicates, Root<T> root, CriteriaBuilder builder)``` pro hledání podle jména skupiny uživatelů, nebo metodu ```addSpecSearchPasswordProtected(Integer userGroupId, String jpaProperty, List<Predicate> predicates, Root<T> root, CriteriaBuilder builder)``` pro hledání podle zadaného ID:

```java
@Override
public void addSpecSearch(Map<String, String> params, List<Predicate> predicates, Root<UserDetailsEntity> root, CriteriaBuilder builder) {

    SpecSearch<UserDetailsEntity> specSearch = new SpecSearch<>();
    String permissions = params.get("searchEditorFields.permisions");
    if (permissions!=null) {
        specSearch.addSpecSearchPasswordProtected(permissions, "userGroupsIds", predicates, root, builder);
    }
    String emails = params.get("searchEditorFields.emails");
    if (emails!=null) {
        specSearch.addSpecSearchPasswordProtected(emails, "userGroupsIds", predicates, root, builder);
    }
    int userGroupId = Tools.getIntValue(params.get("userGroupId"), -1);
    if (userGroupId>0) {
        specSearch.addSpecSearchPasswordProtected(userGroupId, "userGroupsIds", predicates, root, builder);
    }

    super.addSpecSearch(params, predicates, root, builder);
}
```

Seznam je v databázi uložen jako ```id1,id2,id3```, proto hledání skládá všechny možnosti výskytu: ```id OR id,% OR %,id,% OR %,id```.

**Hledání podle jména značky (perex skupiny)**

Pro hledání podle čárkou odděleného seznamu ID značek lze použít metodu ```addSpecSearchPerexGroup(String perexGroupName, String jpaProperty, List<Predicate> predicates, Root<T> root, CriteriaBuilder builder)```.

Toto vyhledávání se automaticky použije pokud vyhledávání obsahuje parametr ```searchPerexGroups```, je voláno přímo v ```DatatableRestControllerV2.addSpecSearch```.

```java
public void addSpecSearch(Map<String, String> params, List<Predicate> predicates, Root<T> root, CriteriaBuilder builder) {
    //vyhladavanie podla perexSkupiny
    String searchPerexGroups = params.get("searchPerexGroups");
    if (Tools.isNotEmpty(searchPerexGroups)) {
        SpecSearch<T> specSearch = new SpecSearch<>();
        //ziskaj zoznam IDecok userov, ktory maju dane meno
        specSearch.addSpecSearchPerexGroup(searchPerexGroups, "perexGroups", predicates, root, builder);
    }
}
```

**Hledání podle hodnoty v cizí tabulce**

Máte-li vztah mezi tabulkou a jinou tabulkou propojením přes ID a hledáte podle textu můžete použít ```addSpecSearchIdInForeignTable(String paramValue, String foreignTableName, String foreignTableId, String foreignColumnName, String jpaProperty, List<Predicate> predicates, Root<T> root, CriteriaBuilder builder)```. To provede hledání výrazu ```paramValue``` v zadané tabulce a sloupci, přičemž nalezené hodnoty ID použije jako ```IN``` výraz při filtrování. Provede se SQL dotaz typu: ```"SELECT DISTINCT "+foreignTableId+" FROM "+foreignTableName+" WHERE "+foreignColumnName+" "+operator+" ?", prepend+valueClean+append```.

```java
@Override
public void addSpecSearch(Map<String, String> params, List<Predicate> predicates, Root<Media> root, CriteriaBuilder builder) {
    super.addSpecSearch(params, predicates, root, builder);
    String docTitle = params.get("searchEditorFields.docDetails");
    if (Tools.isNotEmpty(docTitle)) {
        SpecSearch<Media> specSearch = new SpecSearch<>();
        specSearch.addSpecSearchIdInForeignTable(docTitle, "documents", "doc_id", "title", "mediaFkId", predicates, root, builder);
    }
}
```

**Hledání docid podle zadané cesty**

Pokud máte zobrazenou cestu k objektu ```DocDetails``` (typicky u pole typu json) je možné k filtrování podle cesty použít metodu ```addSpecSearchDocFullPath(String paramValue, String jpaProperty, List<Predicate> predicates, Root<T> root, CriteriaBuilder builder)```:

```java
@Override
public void addSpecSearch(Map<String, String> params, List<Predicate> predicates, Root<Media> root, CriteriaBuilder builder) {
    super.addSpecSearch(params, predicates, root, builder);
    int groupId = Tools.getIntValue(params.get("searchEditorFields.groups"), -1);
    if (groupId > 0) {
        predicates.add(builder.equal(root.join("groups").get("id"), groupId));
    }
    String docTitle = params.get("searchEditorFields.docDetails");
    if (Tools.isNotEmpty(docTitle)) {
        SpecSearch<Media> specSearch = new SpecSearch<>();
        specSearch.addSpecSearchDocFullPath(docTitle, "mediaFkId", predicates, root, builder);
    }
}
```

**Hledání při mapování entity**

Pokud má vaše entita mapovanou další entitu (typu `ContactCategoryEntity` v příkladu):

```java
@Getter
@Setter
@Entity
@Table(name = "CONTACT_PLACE")
public class ContactPlaceEntity {
    @Id
    @GeneratedValue(generator = "WJGen_ContactPlace")
    @TableGenerator(name = "WJGen_ContactPlace", pkColumnValue = "ContactPlace")
    @DataTableColumn(inputType = DataTableColumnType.ID)
    private Long id;

    @JoinColumn(name = "CATEGORY_ID")
    @ManyToOne
    @DataTableColumn(inputType = DataTableColumnType.SELECT, title = "components.contact_places.label.category")
    private ContactCategoryEntity category;

    @Column(name = "NAME")
    @DataTableColumn(inputType = DataTableColumnType.OPEN_EDITOR, title = "components.contact_places.label.name")
    private String name;
    ...
```

ve formě výběrového menu (číselníková hodnota) a přenášíte přes `page.addOptions` ID hodnoty a název z REST služby je třeba při vyhledávání podle ID nastavit hledání ve vnořené entitě:

```java
@Override
public void addSpecSearch(Map<String, String> params, List<Predicate> predicates, Root<ContactPlaceEntity> root, CriteriaBuilder builder) {
    super.addSpecSearch(params, predicates, root, builder);
    SpecSearch<ContactPlaceEntity> specSearch = new SpecSearch<>();
    if (params.containsKey("searchCategory")) {
        JpaTools.removePredicateWithName("category", predicates);
        Predicate predicate = builder.equal(root.get("category").get("id"), params.get("searchCategory"));
        predicates.add(predicate);
    }

    if (params.containsKey("searchCity")) {
        JpaTools.removePredicateWithName("city", predicates);
        Predicate predicate = builder.equal(root.get("city").get("id"), params.get("searchCity"));
        predicates.add(predicate);
    }
}
```

V HTML souboru je třeba definovat mapování textu z entity na hodnotu, to zabezpečíte následujícím kódem:

```JavaScript
let columns = [(${layout.getDataTableColumns("sk.iway.projekt.model.ContactPlaceEntity")})];

$.each(columns, function(i, v){
    if (v.data === 'category') {
        v.className = "";
        v.render = function (data, type, row) {
            return row.category.name;
        }
    }

    if (v.data === 'city') {
        v.render = function (data, type, row) {
            return row.city.name;
        }
    }
});
```

### Zobrazení jména uživatele a vyhledávání

Protože v databázi často ukládáme pouze ID uživatele, typicky v poli ```user_id``` a zobrazovat a vyhledávat chceme podle jména uživatele můžete použít následující řešení. Je třeba použít generované/```@Transient``` (neukládá se do databáze) pole ```userFullName```, přičemž původní pole ```userId``` nemusíte anotovat. Příklad v ```DTO/Bean``` objektu:

```java
    @Transient
	@DataTableColumn(inputType = DataTableColumnType.TEXT, tab="main", renderFormat = "dt-format-text", title="components.audit_log.user_full_name", orderable = false, editor = {
			@DataTableColumnEditor(type = "text", attr = {
					@DataTableColumnEditorAttr(key = "disabled", value = "disabled") }) })
	private String userFullName;

	public String getUserFullName() {
		if (userFullName == null && userId != null && userId.intValue()>0) {
			UserDetails user = UsersDB.getUserCached(userId.intValue());
			if (user!=null)	userFullName = user.getFullName();
			else userFullName = "";
		}
		return userFullName;
	}

	public void setUserFullName(String userFullName) {
		this.userFullName = userFullName;
	}
```

Spring repozitář musí rozšiřovat ```JpaSpecificationExecutor```, jak je uvedeno výše. Standardní implementace v ```DatatableRestControllerV2.addSpecSearch``` již obsahuje hledání podle parametru ```searchUserFullName```, které je typické pro takové případy. Pokud tedy nepotřebujete jiné speciální hledání, bude vám zobrazení a vyhledání podle jména uživatele fungovat automaticky.

## Uspořádání

Standardně se sloupec uspořádá podle definovaného sloupce. Možnost nastavit uspořádání lze vypnout nastavením atributu `@DataTableColumn(orderable = false)`. Standardně je tento atribut nastaven na `true`, ale pro vnořené atributy `@DataTableColumnNested editorFields` je vypnutý.

Někdy je třeba nastavit jiný sloupec pro uspořádání, případně pro kompozitní sloupce nastavit uspořádání podle více sloupců. Příklad:

```java
public class BasketInvoiceEditorFields extends BaseEditorFields {
    @DataTableColumn(
        inputType = DataTableColumnType.TEXT,
        title="components.basket.invoice_email.surname",
		hiddenEditor = true,
        sortAfter = "id",
        orderable = true,
        orderProperty = "contactLastName,deliverySurName"
    )
    private String lastName;

    @DataTableColumn(
        inputType = DataTableColumnType.OPEN_EDITOR,
        title="components.basket.invoice.name",
		hiddenEditor = true,
        sortAfter = "id",
        orderable = true,
        orderProperty = "contactFirstName,deliveryName"
    )
    private String firstName;
}
```

Pokud potřebujete speciálně uspořádat výsledky, je možné přepsat metodu `public Pageable addSpecSort(Map<String, String> params, Pageable pageable)` ve které upravíte `Pageable` objekt. Příklad:

```java
public class BasketInvoiceRestController extends DatatableRestControllerV2<BasketInvoiceEntity, Long> {
    ...
    @Override
    public Pageable addSpecSort(Map<String, String> params, Pageable pageable) {

        Sort modifiedSort = pageable.getSort();

        String[] sortList = Tools.getTokens(params.get("sort"), "\n", true);
        for (String sort : sortList ) {
            String[] data = Tools.getTokens(sort, ",", true);
            if (data.length!=2) continue;
            String field = data[0];
            Direction direction;
            if ("asc".equals(data[1])) {
                direction = Direction.ASC;
            } else if ("desc".equals(data[1])) {
                direction = Direction.DESC;
            } else {
                continue;
            }
            if ("editorFields.firstName".equals(field)) {
                modifiedSort = modifiedSort.and(Sort.by(direction, "contactFirstName", "deliveryName"));
            } else if ("editorFields.lastName".equals(field)) {
                modifiedSort = modifiedSort.and(Sort.by(direction, "contactLastName", "deliverySurName"));
            }
        }

        // create new Pageable object with modified sort
        Pageable modifiedPageable = PageRequest.of(pageable.getPageNumber(), pageable.getPageSize(), modifiedSort);
        return super.addSpecSort(params, modifiedPageable);
    }
}
```

## Validace / povinná pole

Do editoru je integrována standardní Java validace [jakarta.validation](https://www.baeldung.com/javax-validation). Je tedy třeba v ```JPA Beane``` nastavit požadované validační anotace:

```java
@Entity
@Table(name="url_redirect")
public class UrlRedirectBean extends ActiveRecordRepository implements Serializable
{
    @Column(name="old_url")
	@NotBlank
	@Size(max=255)
    String oldUrl;
}
```

Nejčastější anotace:

```java
@NotBlank //nepovoli ani whitespace
@NotEmpty //povoli whitespace
@Size(min=5, max=255) //povolene 5-255 znakov
@Email //validuje email adresu
@Pattern(regexp = "^.+@.+\\.") //validuje podla zadaneho regularneho vyrazu
@DecimalMax(value="200") //akceptuje maximalnu hodnotu 200 vratane
@DecimalMin(value="100") //akceptuje miminalnu hodnoty 100 vratane
@Future //zadany datum musi byt v buducnosti, aplikovatelne na Date objekty
@Past //zadamy datum musi byt v minulosti, aplikovatelne na Date objekty
```

Zachycení chybového hlášení je implementováno ve třídě [DatatableExceptionHandlerV2](../../../../src/main/java/sk/iway/iwcm/system/spring/DatatableExceptionHandlerV2.java) kde se konvertuje objekt ```ConstraintViolation``` na text. Pro možnost úpravy chybového hlášení přes WebJET je hledaný překladový klíč v metodě ```getErrorMessage```. Pokud je nalezeno, použije se, jinak se použije standardní hlášení z ```jakarta.validation```.

V překladovém klíči lze použít atributy anotace. ```{min}``` nebo zadanou hodnotu jako ```${validatedValue}```.

Anotacím můžete přes atribut ```message``` nastavit text chybového hlášení. Doporučujeme ale zadat překladový klíč, ne přímo text v českém jazyce:

```java
@Pattern(message="components.module.property", regexp = "^.+@.+\\.")
```

Při použití ```@Convert``` anotace s využitím objektu místo primitivní hodnoty (např. ```GroupDetailsConverter```) je na entitě třeba použít anotaci ```@Valid```. Ta následně vyvolá validaci vnořeného objektu. Technický problém je, že chyba se vyvolá v ```group.navbarName```, ale takové pole neexistuje v datatabulce. Třída ```DatatableExceptionHandlerV2``` toto ošetřuje tak, že pro pole obsahující znak ```.``` v názvu do vystupného JSON objektu generuje jako jméno pole hodnotu jen před znakem ```.```, čili např. . ```group```. Výjimka je pole s názvem ```editorFields```, které se ponechá v původním/plném tvaru.

Pokud vám nestačí jednoduchá validace můžete implementovat metodu ```validateEditor```:

```java
    /**
     * Prikladova metoda na validaciu dat odoslanych z datatables editora.
     * Metoda je volana pre kazdy odoslaby objekt.
     * Chyby pridava do error objeku pomocou {@link Errors}.rejectValue
     *
     * @param request
     * @param user
     * @param errors
     * @param id
     * @param entity
     */
    @Override
    public void validateEditor(HttpServletRequest request, DatatableRequest<Long, GalleryEntity> target, Identity user, Errors errors, Long id, GalleryEntity entity) {
        if (!user.isFolderWritable(entity.getImagePath())) {
            //objekt errorField je nase T, v tomto pripade GalleryEntity, setuje sa presna property kde sa ma error vypisat
            errors.rejectValue("errorField.imagePath", null, Prop.getInstance(request).getText("user.rights.no_folder_rights"));
            //pre globalnu chybu (netykajucu sa konkretneho fieldu) je mozne pouzit kod:
            //((BindingResult)errors).addError(new ObjectError("global", Prop.getInstance(request).getText("datatable.error.fieldErrorMessage")));
        }
    }
```

Pokud potřebujete speciálně kontrolovat práva (např. u webových stránek povolení ke složkám) můžete implementovat metodu `public boolean checkItemPerms(T entity, Long id)`. Metoda se standardně jmenuje při operacích editace/vytvoření/smazání/provedení akce/získání záznamu:

```java
    @Override
    public boolean checkItemPerms(MediaGroupBean entity, Long id) {
        if (InitServlet.isTypeCloud() && entity.getId() != null && entity.getId().longValue()>0) {
            if (GroupsDB.isGroupsEditable(getUser(), entity.getAvailableGroups())==false) return false;
            MediaGroupBean old = getOneItem(entity.getId());
            if (old != null && GroupsDB.isGroupsEditable(getUser(), old.getAvailableGroups())==false) return false;
        }
        return true;
    }
```

## Kontrola rozsahu při změně pořadí

Koncový bod `/row-reorder` načte z repozitáře celou požadovanou dávku a pro každý záznam zavolá `checkItemPerms`. Pokud je však seznam tabulky omezen také parametrem požadavku nebo nadřazeným záznamem, například `formName`, `stepId`, `parentId` nebo kategorií, samotná kontrola jednotlivých záznamů nemusí zaručit, že všechny patří do aktuálně zobrazeného rozsahu.

V takovém kontroléru implementujte metodu:

```java
protected boolean checkRowReorderScope(HttpServletRequest request, List<T> entities)
```

Metoda se jmenuje po načtení kompletní dávky z repozitáře a před validací měněného pole nebo změnou entit. Parametr `entities` proto obsahuje uložené entity, nikoli hodnoty z těla požadavku. Výchozí implementace vrací `true`, aby zůstalo zachováno chování stávajících kontrolérů.

Provádění musí postupovat bezpečně a při neplatném vstupu vrátit `false`:

- ověřit přítomnost a platnost všech parametrů určujících rozsah,
- porovnat tento rozsah s každou entitou v seznamu,
- ověřit aktuální doménu, pokud ji daná entita používá,
- ověřit existenci a vztah nadřazeného záznamu,
- ověřit, že aktuální uživatel může daný rozsah upravovat.

Například položky vícekrokového formuláře ověřují název formuláře, krok, doménu i oprávnění uživatele:

```java
@Override
protected boolean checkRowReorderScope(HttpServletRequest request, List<FormItemEntity> entities) {
    String formName = MultistepFormsService.getFormName(request);
    int stepId = Tools.getIntValue(request.getParameter("stepId"), -1);
    if (Tools.isEmpty(formName) || stepId < 1 || entities == null || entities.isEmpty() || getUser() == null) return false;

    int domainId = CloudToolsForCore.getDomainId();
    for (FormItemEntity entity : entities) {
        if (entity == null || Objects.equals(formName, entity.getFormName()) == false ||
            entity.getStepId() == null || entity.getStepId().intValue() != stepId ||
            entity.getDomainId() == null || entity.getDomainId().intValue() != domainId) return false;
    }

    if (formStepsRepository.getValidStep(formName, Long.valueOf(stepId), domainId).isEmpty()) return false;
    return formsService.isFormAccessible(formName, getUser());
}
```

Klient při sestavení URL pro `/row-reorder` zachová parametry z `DATA.url`. Tyto parametry jsou však ovládány klientem, proto je nelze považovat za důkaz oprávnění. Stejně tak nestačí rozsah definovat pouze přes `addSpecSearch`, protože ten se na koncový bod `/row-reorder` automaticky neaplikuje.

Pokud metoda vrátí `false`, celá operace se odmítne a nic se neuloží. `checkRowReorderScope` je kontrola celé dávky a nenahrazuje `checkItemPerms`, která se nadále používá pro oprávnění ke každému jednotlivému záznamu.

## Vyvolání chyby

Programově kontrolované chyby je třeba ošetřit přetížením metody ```validateEditor``` (viz příklad výše), kde můžete provést validace před uložením záznamu. Z parametru ```target.getAction()``` (DatatableRequest) můžete identifikovat typ akce.

!>**Upozornění:** metoda `validateEditor` se jmenuje i pro vymazání, můžete jej testovat jako ```if ("remove".equals(target.getAction()) ...```.

V případě chyby detekované až při uložení (např. v metodě ```editItem```) můžete vyvolat obecné chybové hlášení voláním metody ```throwError(String error)``` nebo ```throwError(List<String> errors)```. Příklad je v [GroupsRestController](../../../../src/main/java/sk/iway/iwcm/editor/rest/GroupsRestController.java).

## Zabránění smazání / editace záznamu

Pro některé případy je třeba zamezit editaci nebo smazání záznamu. Je možné přetížit metody ```beforeSave``` nebo ```beforeDelete```, příklad:

```java
@Override
public void beforeSave(ConfPreparedEntity entity) {
	throwError("datatables.error.recordIsNotEditable");
}

@Override
public boolean beforeDelete(ConfPreparedEntity entity) {
    //zmazat je mozne len planovany zaznam v buducnosti
    if (entity.getId()>0 && entity.getDatePrepared()!=null && entity.getDatePrepared().getTime()>Tools.getNow()) return true;

    throwError("admin.cong_editor.youCanOnlyDeleteFutureRecords");
    return false;
}
```

## Export a import dat

Pro test exportu dat lze volat metodu `isExporting()`, která vrátí hodnotu `true` pokud je právě prováděn export dat.

Pro import je možné modifikovat/validovat data implementací metody `preImportDataEdit`. Tato metoda je volána před samotným importem a lze v ní data modifikovat. Příklad je ve třídě [EnumerationDataRestController](../../../../src/main/java/sk/iway/iwcm/components/enumerations/rest/EnumerationDataRestController.java).

## Přesměrování po uložení

Pokud potřebujete přesměrovat uživatele na jinou stránku po úspěšném uložení záznamu je možné nastavit URL adresu voláním `setRedirect(String redirect)`:

```java
    @Override
    public void afterSave(FormsEntity entity, FormsEntity saved) {
        if(entity.getFormSettings().getId() == null || entity.getFormSettings().getId() == -1L) {
            if ("multistep".equals(entity.getFormType())) {
                setRedirect("/apps/form/admin/form-content/?formName=" + Tools.URLEncode(saved.getFormName()));
            }
        }
    }
```

## Rozšiřující verze

Pro speciální případy existují rozšiřující třídy.

### DatatableRestControllerAvailableGroups.java

Třída implementuje kontrolu práv pro aplikace, jejichž práva jsou založena na struktuře web stránek (uživateli se mají zobrazit jen záznamy, které vyhovují jemu nastaveným právům na stromovou strukturu), případně se používají v MultiWeb instalaci. Příkladem je nastavení média skupin, kde je třeba filtrovat skupiny médií podle práv uživatele na strukturu web stránek. Pokud uživatel má kupř. právo pouze na složku "/Česky/Novinky" mají se zobrazit jen skupiny které se mají nastavené zobrazení v této složce (a případně všechny bez omezení).

Základní použití je podobné jako standardní `DatatableRestControllerV2`, ale do konstruktoru je třeba zadat i jméno sloupce s ID hodnotou a jméno sloupce se seznamem práv na strukturu web stránek:

```java
@RestController
@Datatable
@RequestMapping("/admin/rest/media-group")
@PreAuthorize("@WebjetSecurityService.hasPermission('editor_edit_media_group')")
public class MediaGroupRestController extends DatatableRestControllerAvailableGroups<MediaGroupBean, Long> {

    @Autowired
    public MediaGroupRestController(MediaGroupRepository mediaGroupRepository) {
        super(mediaGroupRepository, "id", "availableGroups");
    }

}
```

třída `DatatableRestControllerAvailableGroups` v metodě `public boolean checkItemPerms(T entity, Long id)` kontroluje práva na aktuální i původní entitu, aby nebylo možné modifikovat stávající entity, na které uživatel nemá práva.

```java
public abstract class DatatableRestControllerAvailableGroups<T, ID extends Serializable> extends DatatableRestControllerV2<T, ID> {
    ...
    @Override
    public boolean checkItemPerms(T entity, Long id) {

        BeanWrapperImpl bw = new BeanWrapperImpl(entity);
        Number entityId = (Number) bw.getPropertyValue(idColumnName);
        String availableGroups = (String) bw.getPropertyValue(availableGroupsColumnName);

        if ((InitServlet.isTypeCloud() || Constants.getBoolean("enableStaticFilesExternalDir")==true) && entityId != null && entityId.longValue()>0) {
            //if it's empty AND it's NOT multiweb then it is available for all domains
            if (InitServlet.isTypeCloud()==false && Tools.isEmpty(availableGroups)) return true;

            if (GroupsDB.isGroupsEditable(getUser(), availableGroups)==false) return false;
            T old = getOneItem(entityId.longValue());
            if (old != null) {
                //check also if original entity is editable, you can't just remove perms and edit entity which not belongs to you
                BeanWrapperImpl bwOld = new BeanWrapperImpl(old);
                availableGroups = (String) bwOld.getPropertyValue(availableGroupsColumnName);
                if (GroupsDB.isGroupsEditable(getUser(), availableGroups)==false) return false;
            }
        }
        return true;
    }
}
```
