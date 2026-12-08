# Zobrazení v seznamu aplikací

Máte-li vytvořenou aplikaci můžete ji jednoduše zobrazit v seznamu aplikací v editoru. Na fotce obrazovky je vidět aplikace Kontakty a Demo komponenta, což jsou aplikace pro WebJET napsané v [Spring](../spring-mvc/README.md).

![](appstore.png)

<div class="video-container">
    <iframe width="560" height="315" src="https://www.youtube.com/embed/2r6-0zk5ZNQ" title="YouTube video player" frameborder="0" allow="accelerometer; autoplay; clipboard-write; encrypted-media; gyroscope; picture-in-picture" allowfullscreen></iframe>
</div>

## Použití anotace

Aby se aplikace zobrazila v seznamu je třeba aby její třída měla anotaci ```@WebjetAppStore```, příklady:

```java
@WebjetComponent("sk.iway.demo8.DemoComponent")
@WebjetAppStore(nameKey = "Demo komponenta", itemKey = "app-demo-component", descKey = "Demo komponenta nejaky dlhy opis", imagePath = "ti ti-snowflake text-danger", galleryImages = "/components/map/screenshot-1.jpg,/components/gdpr/screenshot-2.png,/components/gallery/screenshot-3.jpg")
public class DemoComponent extends WebjetComponentAbstract {
	...
}

@WebjetComponent("sk.iway.basecms.contact.ContactApp")
@WebjetAppStore(nameKey = "Kontakty", itemKey = "app-demo-contact", descKey = "Ukazkova aplikacia so zoznamom kontaktov", imagePath = "ti ti-id", galleryImages = "/components/map/screenshot-1.jpg,/components/gdpr/screenshot-2.png,/components/gallery/screenshot-3.jpg")
public class ContactApp extends WebjetComponentAbstract {
	...
}
```

Anotace má následující parametry:

- ```nameKey``` - ​​překladový klíč **měna aplikace** (v příkladech je přímo text, doporučujeme ale použít překladový klíč). ```components.DemoComponent.title```.
- ```descKey``` - ​​překladový klíč **popisu aplikace**, pokud není zadaný hledá se překladový klíč zadaný jako ```nameKey.desc``` (pokud ```nameKey``` končí na ```.title``` nahradí se ```.title``` za ```.desc```).
- ```itemKey``` - ​​unikátní identifikátor aplikace pro přístupová práva, typicky ```cmp_app_name```.
- ```variant``` - ​​v seznamu aplikací se standardně zobrazuje jen jedna aplikace se stejným ```itemKey```. Pokud je potřeba mít v seznamu více aplikací se stejným ```itemKey```, můžete nastavit rozdílnou variantu aplikace, například ```variant = "unsubscribe",``` pro variantu aplikace pro odhlášení.
- ```imagePath``` - ​​cesta k obrázku **ikony** aplikace. Může se jednat o soubor, nebo může být zadána CSS třída pro ikonu [TablerIcons](https://tabler.io/icons) jako ```ti ti-meno-ikony```.
- ```galleryImages``` - ​​čárkou oddělený seznam obrázků, které se zobrazí v popisu aplikace, například. ```/components/map/screenshot-1.jpg,/components/gdpr/screenshot-2.png```.
- ```componentPath``` - ​​čárkou oddělený seznam JSP souborů pro které se má aplikace zobrazit (pokud se nejedná o Spring aplikaci), například ```/components/search/search.jsp,/components/search/lucene_search.jsp```. Při vložení nové aplikace se použije první JSP soubor.
- ```domainName``` - ​​pokud máte multi doménovou instalaci můžete omezit zobrazení aplikace pouze na zadanou doménu. Můžete zadat více domén oddělených čárkou.
- ```commonSettings``` - ​​parametr určující, zda se v editoru aplikace zobrazí karta Zobrazení pro společná nastavení. Přednastavená hodnota je `true`, čili karta se bude zobrazovat.
- ```custom``` - ​​nastavte na `true` pro vaše zákaznické aplikace. Automaticky se nastaví podle toho, zda se nachází v package `sk.iway.iwcm`. Zákaznické aplikace jsou v seznamu aplikací na začátku seznamu.
- ```componentPath``` - ​​pokud přepisujete starší aplikaci v JSP kódu nastavte na cestu k tomuto JSP souboru, například ```componentPath = "/components/calendar/calendar.jsp"```.
- ```customHtml``` - ​​pokud potřebujete provést [doplňkový kód](#doplňkový-html-kód), upravit CSS styly a podobně nastavte na cestu k HTML souboru, který se doplní k editaci aplikace v editoru web stránek. Například ```customHtml = "/apps/calendar/admin/editor-component.html"```.
- `hideInAppstore` - ​​pokud nastavíte na `true` aplikace se nezobrazí v seznamu aplikací (App Store), ale pokud je jinak vložena do stránky (např. přes Page Builder blok) je možné nastavit její parametry.

![](democomponent-desc.png)

Anotace je prohledávána v následujících packages (včetně pod packages):

- ```sk.iway.iwcm``` - ​​standardní aplikace WebJET CMS.
- ```sk.iway.INSTALL_NAME``` - ​​aplikace podle jména instalace (konf. proměnná ```installName```), zde byste měli mít standardní zákaznické aplikace.
- ```sk.iway.LOG_INSTALL_NAME``` - ​​aplikace podle jména logování instalace (konf. proměnná ```logInstallName```), používá se pokud máte zákaznickou aplikaci ale nasazenou ve více variantách, nebo prostředích.
- packages definované v konf. proměnné ```springAddPackages``` - ​​dodatečné packages pro Spring aplikace, používá se pokud je aplikace naprogramována mimo WebJET CMS, nebo používá jiný prefix než ```sk.iway```.

Aplikace s package začínajícím na ```sk.iway.iwcm``` jsou umístěny na konec seznamu aplikací, ostatní jsou umístěny na její začátek. Předpokládá se, že zákaznické aplikace chcete mít zobrazeny na začátku seznamu aplikací.

Výběr aplikací v části **Objevovat** určuje konfigurační proměnná `appstorePromo`. Zadejte klíče aplikací oddělené čárkou, například `cmp_content-block,basket`. Karta použije první obrázek z detailu aplikace. Pokud obrázek chybí, zobrazí se ikona aplikace. Aplikace bez přiřazené kategorie najdete v části **Ostatní**.

!>**Upozornění:** aplikace je do stránky vložena jako `@Scope(value = WebApplicationContext.SCOPE_REQUEST, proxyMode = ScopedProxyMode.TARGET_CLASS)`, pokud se ve stránce nachází vícekrát, je třída znovu použita a její atributy a proměnné jsou zachovány během provedení HTTP požadavku.

## Kategorie aplikací

V části **Nastavení → Překladové klíče** vyberte ve stromu prefix `components.appstore.category`. U každé kategorie najdete její název a klíč s příponou `.apps`, který obsahuje seznam aplikací. Zařazení aplikací změníte úpravou tohoto seznamu. Po uložení znovu otevřete dialog **Aplikace**.

Následující klíče vytvoří kategorii **Portfolio** s fotogalerií a videem.

```properties
components.appstore.category.portfolio=Portfolio
components.appstore.category.portfolio.apps=menuGallery,cmp_video
components.appstore.category.portfolio.featured=menuGallery
components.appstore.category.portfolio.icon=photo
components.appstore.category.portfolio.order=25
```

- **Název.** Zadejte ho pro každý jazyk, ve kterém se má zobrazit. Identifikátor kategorie (v příkladu `portfolio`) může obsahovat malá písmena bez diakritiky, číslice, spojovník a podtržítko. Musí začínat písmenem nebo číslicí. Identifikátory `discover`, `all` a `other` jsou vyhrazené pro samotný dialog.
- **Aplikace.** Do `.apps` zadejte hodnoty `itemKey` z anotace `@WebjetAppStore` a oddělte je čárkami. Například bannerový systém má klíč `menuBanner`. Pokud aplikace používá `variant`, zadejte `itemKey:variant`. Kalendář má klíč `cmp_calendar`, kalendář novinek `cmp_calendar:news`. U aplikací bez varianty stačí samotný `itemKey`. Jedna aplikace může patřit do více kategorií.
- Klíč ověříte v části **Všechny aplikace** v atributu `data-item-key` na tlačítku aplikace. Starší aplikace v JSP používají `itemKey` svého modulu. Aplikace bez klíče zůstanou v části **Ostatní**. Pokud ve vlastních seznamech `.apps` nebo `.featured` používáte hodnoty `nameKey`, nahraďte je odpovídajícími hodnotami `itemKey`.
- **Vybrané aplikace.** Do `.featured` zadejte jeden nebo dva klíče z `.apps` v pořadí, v jakém se mají zobrazit jejich velké karty nad seznamem. V příkladu dostane fotogalerie velkou kartu a video zůstane v seznamu. Karta použije obrázek z detailu aplikace, a pokud chybí, její ikonu. Aplikace mimo kategorii a aplikace, ke kterým redaktor nemá přístup, se přeskočí. Pokud nechcete žádné velké karty, nastavte `.featured` na `-`. Pro kategorii **Ostatní** použijte `components.appstore.category.other.featured`. Výběr v části **Objevovat** nadále určuje `appstorePromo`.
- **Ikona a pořadí.** Obě nastavení jsou volitelná. Do `.icon` zadejte název ikony Tabler bez prefixu `ti-`. Výchozí ikonou je `apps`. Nižší číslo v `.order` umístí kategorii výše. Kategorie bez čísla následují za očíslovanými. Při shodě rozhoduje identifikátor.
- **Společná nastavení.** Hodnoty `.apps`, `.featured`, `.icon` a `.order` stačí v administraci zadat do pole pro výchozí jazyk (`defaultLanguage`). Pokud není nastavený, použijte slovenské pole. Při změně výchozích hodnot ve zdrojovém kódu udržujte tato nastavení shodná v souborech `text-webjet9.properties`, `text_en-webjet9.properties` a `text_cz-webjet9.properties`. Názvy kategorií přeložte do každého jazyka.
- **Nastavení pro jednu doménu.** Při zapnutém `constantsAliasSearch` můžete změnit jednotlivý klíč pro konkrétní doménu. Například `demo-components.appstore.category.media.featured=cmp_video` zobrazí v dané kategorii pouze jednu velkou kartu s videem pro doménu s aliasem `demo`. Ostatní nastavení zůstanou společná. Pokud doména nemá alias, použijte jako prefix její doménové jméno.

Pokud má více dostupných JSP aplikací stejný klíč modulu, zápis v `.apps` je zařadí do kategorie všechny. V `.featured` se takový klíč přeskočí a použije se další jednoznačný klíč ze seznamu. Řazení podle přeložených názvů tak neovlivní výběr velké karty.

Redaktor vidí jen kategorie, ve kterých má přístup alespoň k jedné aplikaci. Dodanou kategorii skryjete nastavením jejího `.apps` na `-`. Aplikace, které nejsou zařazené jinde, se zobrazí v části **Ostatní**. Zařazení do kategorie nemění přístupová práva.

![Fotogalerie a Video jako velké karty v kategorii Obrázky a video](category-featured.png)

## Parametry aplikace

Každá aplikace může mít nastavitelné parametry. Ty jsou definovány přímo ve třídě jako její atributy:

```java

@WebjetComponent("sk.iway.demo8.DemoComponent")
@WebjetAppStore(nameKey = "Demo komponenta", itemKey = "app-demo-component", descKey = "Demo komponenta nejaky dlhy opis", imagePath = "fti ti-snowflake text-danger", galleryImages = "/components/map/screenshot-1.jpg,/components/gdpr/screenshot-2.png,/components/gallery/screenshot-3.jpg")
public class DemoComponent extends WebjetComponentAbstract {

	private String stringField;
	private Boolean booleanField;
	private Float floatField;
	...

}
```

tyto atributy jsou napojeny na značku ```!INCLUDE(... stringField=hodnota, booleanField=false)!``` a používají se k [parametrizování zobrazení aplikace](../spring-mvc/README.md#používání-parametrů-aplikace).

WebJET podporuje zobrazení nastavení parametrů v dialogovém okně pomocí ```@DataTableColumn``` anotací stejně jako pro [editor standardní datatabulek](../../developer/datatables-editor/datatable-columns.md). Podporovány jsou i karty nastavené atributem ```tab``` anotace. Hledaný je překladový klíč s názvem ```editor.tab.MENO```.

Kromě primitivních/základních datových typů a ```java.util.Date``` je podporována konverze objektů typu ```DocDetails/GroupDetails``` včetně ```List``` pomocí typu pole ```DataTableColumnType.JSON```.

Příklad použití:

![](democomponent-prop.png)

```java
package sk.iway.demo8;

import org.springframework.ui.Model;

import lombok.Getter;
import lombok.Setter;
import sk.iway.iwcm.Logger;
import sk.iway.iwcm.components.WebjetComponentAbstract;
import sk.iway.iwcm.doc.DocDetails;
import sk.iway.iwcm.doc.GroupDetails;
import sk.iway.iwcm.system.annotations.DefaultHandler;
import sk.iway.iwcm.system.annotations.WebjetAppStore;
import sk.iway.iwcm.system.annotations.WebjetComponent;
import sk.iway.iwcm.system.datatable.DataTableColumnType;
import sk.iway.iwcm.system.datatable.annotations.DataTableColumn;

import java.math.BigDecimal;
import java.util.Date;
import java.util.List;

@WebjetComponent("sk.iway.demo8.DemoComponent")
@WebjetAppStore(nameKey = "Demo komponenta", itemKey = "app-demo-component", descKey = "Demo komponenta nejaky dlhy opis", imagePath = "ti ti-snowflake text-danger", galleryImages = "/components/map/screenshot-1.jpg,/components/gdpr/screenshot-2.png,/components/gallery/screenshot-3.jpg")
@Getter
@Setter
public class DemoComponent extends WebjetComponentAbstract {

	@DataTableColumn(inputType = DataTableColumnType.TEXT, tab = "basic")
	private String stringField;

	@DataTableColumn(inputType = DataTableColumnType.CHECKBOX, tab = "basic")
	private boolean primitiveBooleanField;

	@DataTableColumn(inputType = DataTableColumnType.TEXT_NUMBER, tab = "basic")
	private int primitiveIntegerField;

	@DataTableColumn(inputType = DataTableColumnType.TEXT_NUMBER, tab = "basic")
	private double primitiveDoubleField;

	@DataTableColumn(inputType = DataTableColumnType.TEXT_NUMBER, tab = "basic")
	private float primitiveFloatField;



	@DataTableColumn(inputType = DataTableColumnType.TEXT_NUMBER, tab = "advanced")
	private BigDecimal bigDecimalField;

	@DataTableColumn(inputType = DataTableColumnType.CHECKBOX, tab = "advanced")
	private Boolean booleanField;

	@DataTableColumn(inputType = DataTableColumnType.TEXT_NUMBER, tab = "advanced")
	private Integer integerField;

	@DataTableColumn(inputType = DataTableColumnType.TEXT_NUMBER, tab = "advanced")
	private Double doubleField;

	@DataTableColumn(inputType = DataTableColumnType.TEXT_NUMBER, tab = "advanced")
	private Float floatField;

	@DataTableColumn(inputType = DataTableColumnType.DATETIME, title = "date", tab = "advanced")
    private Date date;



	@DataTableColumn(inputType = DataTableColumnType.JSON, title = "groupDetails", tab = "json", className = "dt-tree-group")
    private GroupDetails groupDetails;

    @DataTableColumn(inputType = DataTableColumnType.JSON, title = "docDetails", tab = "json", className = "dt-tree-page")
    private DocDetails docDetails;

    @DataTableColumn(inputType = DataTableColumnType.JSON, title = "groupDetailsList", tab = "json", className = "dt-tree-group-array")
    private List<GroupDetails> groupDetailsList;

    @DataTableColumn(inputType = DataTableColumnType.JSON, title = "docDetailsList", tab = "json", className = "dt-tree-page-array")
    private List<GroupDetails> docDetailsList;

    @DataTableColumn(inputType = DataTableColumnType.JSON, title = "dirSimple", tab = "json", className = "dt-tree-dir-simple")
    private String dirSimple;

    //select folder with root set to /images/gallery
    @DataTableColumn(inputType = DataTableColumnType.JSON, className = "dt-tree-dir-simple", title="components.gallery.dir", editor = {
        @DataTableColumnEditor(
            attr = {
                @DataTableColumnEditorAttr(key = "data-dt-field-root", value = "/images/gallery")
            }
        )
    })
    private String dir = "/images/gallery";



	@DefaultHandler
	public String render(Model model)
	{
		Logger.debug(this.getClass(), "groupDetails="+groupDetails+" docDetails="+docDetails+" groupDetailsList="+groupDetailsList+" docDetailsList="+docDetailsList+" dirSimple="+dirSimple+" date="+date);

        model.addAttribute("test", "Toto je test");
		model.addAttribute("demoComponent", this);

		return "/components/aceintegration/demo-component/view";
	}

	/**
	 * To call this method there should be URL parameter ?save (value is not important) OR page parameter !INCLUDE(... ,defaultHandler=save)!
	 * @param model
	 * @return
	 */
	public String save(Model model)
	{
		Logger.debug(this.getClass(), "groupDetails="+groupDetails+" docDetails="+docDetails+" groupDetailsList="+groupDetailsList+" docDetailsList="+docDetailsList+" dirSimple="+dirSimple+" date="+date);

        model.addAttribute("test", "This is save method");
		model.addAttribute("demoComponent", this);

		return "/components/aceintegration/demo-component/view";
	}

	@Override
	public void init()
	{
		//There should be initialization of component
		Logger.debug(this.getClass(), "DemoComponent init");
	}

	@Override
	public String getViewFolder()
	{
		return null;
	}
}
```

Ukázkový HTML kód ```/components/aceintegration/demo-component/view.html```:

```html
<p>
    Demo component view, params:
    <br>
    test1: <span data-th-utext="${test}"></span>
    <br>
    stringField: <span data-th-utext="${demoComponent.stringField}"></span>
    <br>
    primitiveBooleanField: <span data-th-utext="${demoComponent.primitiveBooleanField}"></span>
    <br>
    primitiveIntegerField: <span data-th-utext="${demoComponent.primitiveIntegerField}"></span>
    <br>
    primitiveDoubleField: <span data-th-utext="${demoComponent.primitiveDoubleField}"></span>
    <br>
    primitiveFloatField: <span data-th-utext="${demoComponent.primitiveFloatField}"></span>
</p>

<p>date: <span data-th-text="${T(sk.iway.iwcm.Tools).formatDateTimeSeconds(demoComponent.date)}"></span></p>

<p>dirSimple: <span data-th-utext="${demoComponent.dirSimple}"></span></p>

<p>groupDetails: <span data-th-text="${demoComponent.groupDetails}"></span></p>

<p>docDetails: <span data-th-text="${demoComponent.docDetails}"></span></p>

<p>groupDetailsList:</p>
<ul data-th-each="grp : ${demoComponent.groupDetailsList}">
    <li data-th-text="${grp}">GroupDetails</li>
</ul>

<p>docDetailsList:</p>
<ul data-th-each="doc : ${demoComponent.docDetailsList}">
    <li data-th-text="${doc}">DocDetails</li>
</ul>
```

Příklad nastavení [výběrového pole](../../developer/datatables-editor/datatable-columns.md#možnosti-výběrového-pole) v aplikaci Kontakty. Všimněte si také možnosti ```@JsonIgnore``` nastavené nad repozitářem. Jinak by se do JSON objektu pro editaci parametrů aplikace serializoval i samotný repozitář, což způsobuje JSON chybu.

![](contacts-prop.png)

```java
package sk.iway.basecms.contact;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;

import com.fasterxml.jackson.annotation.JsonIgnore;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.RequestParam;

import lombok.Getter;
import lombok.Setter;
import sk.iway.iwcm.Logger;
import sk.iway.iwcm.PathFilter;
import sk.iway.iwcm.components.WebjetComponentAbstract;
import sk.iway.iwcm.system.annotations.DefaultHandler;
import sk.iway.iwcm.system.annotations.WebjetAppStore;
import sk.iway.iwcm.system.annotations.WebjetComponent;
import sk.iway.iwcm.system.datatable.DataTableColumnType;
import sk.iway.iwcm.system.datatable.annotations.DataTableColumn;
import sk.iway.iwcm.system.datatable.annotations.DataTableColumnEditor;
import sk.iway.iwcm.system.datatable.annotations.DataTableColumnEditorAttr;

/**
 * <p>Príkladová trieda pre komponentu - http://docs.webjetcms.sk/v2022/#/custom-apps/spring-mvc/</p>
 * <p>Trieda musí byt anotovaná @WebjetComponent, pre názov v anotácii sa musí použiť celý názov triedy aj s package</p>
 * <p>Príklad include:</p>
 * <code>!INCLUDE(sk.iway.basecms.contact.ContactApp, country="sk")!</code>
 *
 * Anotacia @WebjetAppStore zabezpeci zobrazenie aplikacie v zozname aplikacii v editore (v AppStore)
 *
 * V pripade, ze nejaka metoda ma byt dostupna len pre prihlaseneho pouzivatela, admina, prip. nejaku pouzivatelsku skupinu mozeme pouzit anotacie:
 * @PreAuthorize("@WebjetSecurityService.isLogged()") - prihalseny pouzivatel
 * @PreAuthorize("@WebjetSecurityService.isAdmin()") - admin
 * @PreAuthorize("@WebjetSecurityService.isInUserGroup('nazov-skupiny')") - patri do skupiny
 * @see sk.iway.iwcm.system.spring.services.WebjetSecurityService
 */
@WebjetComponent("sk.iway.basecms.contact.ContactApp")
@WebjetAppStore(nameKey = "Kontakty", itemKey = "app-demo-contact", descKey = "Ukazkova aplikacia so zoznamom kontaktov", imagePath = "ti ti-id", galleryImages = "/components/map/screenshot-1.jpg,/components/gdpr/screenshot-2.png,/components/gallery/screenshot-3.jpg")
@Getter
@Setter
public class ContactApp extends WebjetComponentAbstract {

    //Spring DATA repozitar
    @JsonIgnore
    private ContactRepository contactRepository;

    /**
     * Privatne vlastnosti s get/set-rami slúžia na prenesenie parametrov pageParams z !INCLUDE()! do triedy
     * Pomocou anotacie @DataTableColumn vytvarame pole pre nastavenie aplikacie
     */
    @DataTableColumn(inputType = DataTableColumnType.SELECT, tab = "basic", editor = {
        @DataTableColumnEditor(
            options = {
                //klasicky option tag
                //@DataTableColumnEditorAttr(key = "Slovensky", value = "sk"),

                //ukazka ziskania zoznamu krajin volanim statickej metody, vo value su mena property pre text a hodnotu option pola
                @DataTableColumnEditorAttr(key = "method:sk.iway.basecms.contact.ContactRestController.getCountries", value = "label:value")

                //ukazka napojenia na ciselnik, mozne je zadat meno alebo ID ciselnika, vo value su mena property pre text a hodnotu option pola
                //@DataTableColumnEditorAttr(key = "enumeration:Okresne Mestá", value = "string1:string2")
            }
        )
    })
    private String country;

    @Autowired
    public ContactApp(ContactRepository contactRepository) {
        this.contactRepository = contactRepository;
    }

    /**
     * metoda init sa vola po vytvoreni objektu a nastaveni parametrov,
     * je volana pred kazdym view volanim a umozni nastavit pripadne atributy
     * @param request
     * @param response
     */
    @Override
    public void init(HttpServletRequest request, HttpServletResponse response) {
        Logger.debug(ContactApp.class, "Init call, request.getHeader(User-Agent)="+request.getHeader("User-Agent"));
    }

    /**
     * Metóda anotovaná @DefaultHandler sa vykoná, ak v requeste nie je žiaden parameter, ktorý by sa zhodoval s názvom inej metódy v triede
     * Metóda môže mať ľubovolný názov
     * @param model
     * @param request
     * @return String URL adresa súboru ktorý bude v contente renderovaný namiesto !INCLUDE()!
     */
    @DefaultHandler
	public String view(Model model, HttpServletRequest request)
	{
        model.addAttribute("contants", contactRepository.findAllByCountry(country, null));
		return "/apps/contact/mvc/list";
	}

    /**
     * Metóda edit slúži na zobrazenie formuláru pre úpravu existujúceho záznamu
     * @param id
     * @param model
     * @param request
     * @return
     */
    public String edit(@RequestParam("id") long id, Model model, HttpServletRequest request) {
        ContactEntity contact = contactRepository.getById(id);
        model.addAttribute("entity", contact);

        //pridaj do modelu moznosti pre select country
        model.addAttribute("countries", ContactRestController.getCountries());

        return "/apps/contact/mvc/edit";
    }

    /**
     * Metóda edit slúži na zobrazenie formuláru pre úpravu existujúceho záznamu
     * @param model
     * @param request
     * @return
     */
    public String add(Model model) {
        ContactEntity contact = new ContactEntity();
        //tu mozete nastavit nejake default hodnoty
        contact.setCountry("sk");

        model.addAttribute("entity", contact);
        return "/apps/contact/mvc/edit";
    }

    /**
     * Metóda saveForm slúži na validáciu a uloženie úpravy existujúceho záznamu
     * @param entity
     * @param result
     * @param model
     * @param request
     * @return
     */
    public String saveForm(@Valid @ModelAttribute("entity") ContactEntity entity, BindingResult result, Model model, HttpServletRequest request) {
        if (!result.hasErrors()) {
            contactRepository.save(entity);
            return "redirect:" + PathFilter.getOrigPath(request);
        }
        model.addAttribute("error", result);
        model.addAttribute("entity", entity);
        return "/apps/contact/mvc/edit";
    }

}
```

## Inicializace dat

Pokud potřebujete při otevření aplikace provést kód pro inicializaci hodnot můžete implementovat metodu `initAppEditor(ComponentRequest componentRequest, HttpServletRequest request)`, ve které můžete nastavit iniciální hodnoty nebo provést jiný kód. V objektu `ComponentRequest` se nacházejí informace o aktuální webové stránce.

```java
    @Override
    public void initAppEditor(ComponentRequest componentRequest, HttpServletRequest request) {
        String uploadSubdir = UploadFileTools.getPageUploadSubDir(componentRequest.getDocId(), componentRequest.getGroupId(), componentRequest.getPageTitle(), "/images/gallery");
        IwcmFile uploadDirFile = new IwcmFile(Tools.getRealPath(uploadSubdir));
        if ("/images/gallery".equals(dir)) {
            if (uploadDirFile.exists() == false) {
                boolean created = uploadDirFile.mkdirs();
                if (created) dir = uploadSubdir;
            } else {
                dir = uploadSubdir;
            }
        }
    }
```

## Nastavení výběrových polí

Pro dynamicky tvořená výběrová pole můžete implementovat metodu `getAppOptions(ComponentRequest componentRequest, HttpServletRequest request)` která nastaví `options` objekt REST odpovědi. Ten se přenese do datatabulky a nastaví možnosti pro výběrová pole, nebo seznam zaškrtávacích polí.

```java
@WebjetComponent("sk.iway.iwcm.components.gallery.GalleryApp")
@WebjetAppStore(nameKey = "components.gallery.title", descKey = "components.gallery.desc", itemKey="menuGallery", imagePath = "/components/gallery/editoricon.png", galleryImages = "/components/gallery/", componentPath = "/components/gallery/gallery.jsp")
@Getter
@Setter
public class GalleryApp extends WebjetComponentAbstract {

    @DataTableColumn(inputType = DataTableColumnType.SELECT, tab = "basic", title="components.gallery.visual_style")
    private String style;

    @DataTableColumn(inputType = DataTableColumnType.CHECKBOX, tab = "basic", title="components.news.perexGroup", editor = {
        @DataTableColumnEditor(
            attr = {
                @DataTableColumnEditorAttr(key = "data-dt-field-headline", value = "editor.tab.filter"),
                @DataTableColumnEditorAttr(key = "unselectedValue", value = "")
            }
        )
    })
	private Integer[] perexGroup;

    @Override
    public Map<String, List<OptionDto>> getAppOptions(ComponentRequest componentRequest, HttpServletRequest request) {
        Map<String, List<OptionDto>> options = new HashMap<>();

        //add options for style
        List<OptionDto> styleOptions = new ArrayList<>();
        Prop prop = Prop.getInstance(request);

		styleOptions.add(new OptionDto(prop.getText("components.gallery.visual_style.prettyPhoto"), "prettyPhoto", null));
		styleOptions.add(new OptionDto(prop.getText("components.gallery.visual_style.photoSwipe"), "photoSwipe", null));

		//add all JSP files from the custom gallery folder
		IwcmFile[] files = new IwcmFile(Tools.getRealPath("/components/" + Constants.getInstallName() + "/gallery/")).listFiles();
		for (IwcmFile f : files)
		{
			if (f.getName().startsWith("gallery-")==false) continue;
			if (f.getName().contains("-prettyPhoto.jsp") || f.getName().contains("-photoSwipe.jsp")) continue;

			try
			{
				String name = f.getName().substring("gallery-".length(), f.getName().length()-4);
                addPair(name, styleOptions, prop);
			}
			catch (Exception e)
			{
				sk.iway.iwcm.Logger.error(e);
			}
		}

		//check if the current style is in the list (maybe it's customer style)
		styleOptions = addCurrentValueToOptions(styleOptions, getStyle());

        options.put("style", styleOptions);

        //add perex groups
        List<PerexGroupBean> perexGroups = DocDB.getInstance().getPerexGroups(componentRequest.getGroupId());
        List<OptionDto> perexGroupOptions = new ArrayList<>();
        for (PerexGroupBean pg : perexGroups) {
            perexGroupOptions.add(new OptionDto(pg.getPerexGroupName(), ""+pg.getPerexGroupId(), null));
        }
        options.put("perexGroup", perexGroupOptions);

        return options;
    }

    /**
     * Try to translate the name of the style and add it to the list of options
     * @param name
     * @param styleOptions
     * @param prop
     */
    private void addPair(String name, List<OptionDto> styleOptions, Prop prop)
	{
		String desc = prop.getText("components.gallery.visual_style."+name);
		if (desc.startsWith("components.gallery")) desc = name;

		styleOptions.add(new OptionDto(desc, name, null));
	}
}
```

Nastavení skupin polí použitím připravené metody `WebjetComponentAbstract.addOptions`:

```java
@WebjetComponent("sk.iway.iwcm.components.media.MediaApp")
@WebjetAppStore(
    nameKey = "components.media.title",
    descKey = "components.media.desc",
    itemKey = "menuWebpages",
    imagePath = "/components/media/editoricon.png",
    galleryImages = "/components/media/",
    componentPath = "/components/media/media.jsp")
@Getter
@Setter
public class MediaApp extends WebjetComponentAbstract {

    @DataTableColumn(inputType = DataTableColumnType.CHECKBOX, renderFormat = "dt-format-select", title = "editor.media.group", tab = "basic",
    editor = {
        @DataTableColumnEditor(
            attr = {
                @DataTableColumnEditorAttr(key = "unselectedValue", value = "-1")
            }
        )
    })
    private Integer[] groups;

    @DataTableColumn(inputType = DataTableColumnType.JSON, title = "components.popup.docid", tab = "basic", className = "dt-tree-page-null")
    private DocDetails docid;

    @Override
    public Map<String, List<OptionDto>> getAppOptions(ComponentRequest componentRequest, HttpServletRequest request) {
        Map<String, List<OptionDto>> options = new HashMap<>();

        int groupId = Tools.getIntValue(request.getParameter("groupId"), 0);
        List<MediaGroupBean> groups;
        if (groupId < 1) groups = MediaDB.getGroups();
        else groups = MediaDB.getGroups(groupId);

        options.put("groups", addOptions(groups, "mediaGroupName", "mediaGroupId", false));

        return options;
    }
}
```

## Karty

Pokud potřebujete pole rozdělit do více karet je možné je definovat anotací `@DataTableTabs`, můžete také využít typ pole `IFRAME` pro snadné vložení jiné stránky. seznamu fotografií v galerii:

```java
@WebjetComponent("sk.iway.iwcm.components.gallery.GalleryApp")
@WebjetAppStore(nameKey = "components.gallery.title", descKey = "components.gallery.desc", itemKey="menuGallery", imagePath = "/components/gallery/editoricon.png", galleryImages = "/components/gallery/", componentPath = "/components/gallery/gallery.jsp")
@DataTableTabs(tabs = {
    @DataTableTab(id = "basic", title = "components.universalComponentDialog.title", selected = true),
    @DataTableTab(id = "componentIframe", title = "components.gallery.images")
})
@Getter
@Setter
public class GalleryApp extends WebjetComponentAbstract {

    @DataTableColumn(inputType = DataTableColumnType.SELECT, tab = "basic", title="components.gallery.visual_style")
    private String style;

    @DataTableColumn(inputType = DataTableColumnType.JSON, tab = "basic", className = "dt-tree-dir-simple", title="components.gallery.dir", editor = {
        @DataTableColumnEditor(
            attr = {
                @DataTableColumnEditorAttr(key = "data-dt-field-root", value = "/images/gallery")
            }
        )
    })
    private String dir = "/images/gallery";

    ...

    @DataTableColumn(inputType = DataTableColumnType.IFRAME, tab = "componentIframe", title="&nbsp;")
    private String iframe  = "/admin/v9/apps/gallery/?dir={dir}";

}
```

## Karta Zobrazení

Karta Zobrazení pro společná nastavení, se ve výchozím nastavení zobrazí každé aplikaci, pokud to u dané aplikace není nastaveno jinak ( [více informací zde](#parametry-aplikace) ).

![](common-settings-tab.png)

Karta obsahuje parametry:

- Zobrazení na zařízeních, sloužící k nastavení [podmíněného zobrazení aplikace](#podmíněné-zobrazení-aplikace).
- Přihlášený uživatel - umožňuje nastavit zobrazení aplikace podle stavu přihlášení návštěvníka web sídla - zobrazení vždy, jen pokud je uživatel přihlášen, nebo není-li přihlášen.
- Čas vyrovnávací paměti (minuty), slouží k nastavení doby v minutách, po jakou má být inicializovaná aplikace uložena ve vyrovnávací paměti.

Pokud ve Spring aplikaci kartu nechcete zobrazit nastavte atribut `commonSettings=false` v anotaci `@WebjetAppStore`.

### Podmíněné zobrazení aplikace

Pokud `PageParams` objekt obsahuje parametr `device=XXX`, bude aplikace zobrazena pouze pro zadané zařízení. To se detekuje na serveru podle HTTP hlavičky `User-Agent`. Telefon se detekuje při nalezení výrazu `iphone`, nebo `mobile` a současně výrazu `android`. Tablet jako `ipad||tablet||kindle` nebo pokud obsahuje `android` a neobsahuje `mobile`. Podporované možnosti pro hodnotu `device` jsou `phone,tablet,pc`. Podporovány jsou pokud kombinace typu `phone+pc`. Pokud je zadána prázdná hodnota, nebo všechny kombinace zobrazí se aplikace pro všechna zařízení.

Při náhledu aplikace v editoru, která má podmíněné zobrazení, se v náhledu zobrazuje text typu `Zobrazenie na zariadeniach: XXX`:

![](../../redactor/apps/banner/multiple-devieces-banner-edit.png)

Pro otestování při zobrazení web stránky můžete využít URL parametr ```?forceBrowserDetector=```, kterým umíme WebJET přesvědčit, že přistupujeme se zařízením specifického typu. Podporované typy tohoto parametru jsou ```phone```, ```tablet``` a ```pc```.

Při použití starých `editor_component.jsp` můžete přidat kartu s nastavením zobrazení pro zařízení voláním `$(document).ready(function() { addAdvancedSettingsTab(); });` a získat nastavenou hodnotu jako `oEditor.FCK.InsertHtml("!INCLUDE(/components/..." + getCommonAdvancedParameters() + ")!");`. Implementace funkce je v `/components/bottom.jsp` a je takto připravena pro vaše snadné použití.

### Přihlášený uživatel

Aplikace se zobrazí podle stavu přihlášeného uživatele. V `PageParams` nastaveno parametrem `showForLoggedUser`:

- Prázdná hodnota/parametr není zadán - aplikace se zobrazí vždy.
- `onlyLogged` - ​​aplikace se zobrazí pouze přihlášenému uživateli.
- `onlyNotLogged` - ​​aplikace se zobrazí pouze pokud uživatel není přihlášen.

V editoru stránek se aplikace zobrazí vždy, ale v náhledu nebo zobrazení stránky se zobrazí podle nastavené hodnoty.

### Čas vyrovnávací paměti (minuty)

Počet minut během kterých se má uchovávat v paměti HTML kód již jednou provedené aplikace. Zrychluje zobrazení web stránky.

Cache se nepoužije pokud:

- je přihlášen administrátor (při zobrazení stránky se ale aktualizuje hodnota v cache, umíte tak snadno aktualizovat cache pro nepřihlášené uživatele). Zapnout vyrovnávací paměť i pro administrátory lze nastavením konf. proměnné `cacheStaticContentForAdmin` na hodnotu `true`.
- zadaná hodnota parametru `cacheMinutes` < 1
- komponenta je v konfigurační proměnné `componentsNotCacheable`. Vlastní aplikaci přidejte k výchozím položkám a oddělte ji čárkou. Pro JSP zadejte konec cesty začínající lomítkem. `/klient/moj_profil.jsp`. WebJET kontroluje cestu z `!INCLUDE(...)!` i cestu k souboru, který vybral pro danou instalaci, šablonu a jazyk. Pro Spring aplikaci zadejte přesný název Java třídy z `!INCLUDE(...)!`. `sk.iway.projekt.MojProfilApp`.
- v URL adrese se nachází parametr `page` (neaplikuje se pokud je hodnota 1, tedy pro první stranu např. seznamu novinek)
- v URL adrese se nachází parametr `_disableCache=true`, IP adresa požadavku je povolena v `serverDebugEnableIPs` a hlavička `Referer` projde zapnutou kontrolou `xsrfReferers`. [Použití ladících parametrů](../../sysadmin/pentests/README.md#ladící-url-parametry)

### Skrývání polí/karet

Chcete-li aplikaci využívat na různých místech a současně omezit, která pole a karty může uživatel vidět, můžete využít parametr `appHideFields`. Výhodné je takto připravit aplikaci v blocích pro Page Builder.

Parametr `appHideFields` je definován ve třídě `WebjetComponentAbstract` a je dostupný pro všechny aplikace. Jedná se o textovou hodnotu, kde můžete hodnotou `+` oddělit názvy polí a karet, které se mají v editoru aplikace skrýt.

**Formát hodnoty:**

```text
appHideFields=pole1+pole2+tab_idKarty1+tab_idKarty2
```

- **Polia** - zadáte přímo název pole (název atributu v Java třídě). `dir`, `style`.
- **Karty** - název karty musí mít **povinně** prefix `tab_`, za nímž následuje ID karty definované v anotaci `@DataTableTab`. `tab_componentIframe`.

**Příklad:** hodnota `appHideFields=dir+tab_componentIframe` skryje pole `dir` a kartu s ID `componentIframe`.

#### Nastavení parametru

Parametr `appHideFields` není viditelný v editoru aplikace, je třeba jej nastavit jedním z následujících způsobů:

**1. Programově v metodě `initAppEditor`:**

```java
@Override
public void initAppEditor(ComponentRequest componentRequest, HttpServletRequest request) {
    //hide the dir field and the componentIframe tab
    this.appHideFields = "dir+tab_componentIframe";
}
```

**2. Přímo v `PageParams` (v `!INCLUDE` značce):**

```html
!INCLUDE(sk.iway.iwcm.components.gallery.GalleryApp, appHideFields=dir+tab_componentIframe)!
```

!>**Upozornění:** parametr `appHideFields` není viditelný v editoru aplikace. Nelze jej nastavit přes uživatelské rozhraní, je třeba jej nastavit programově nebo přímo v `PageParams`.

## Doplňkový HTML kód

V některých případech je nutné provést doplňkový HTML/JavaScript kód při úpravě vlastností aplikace v editoru. V anotaci `@WebjetAppStore` lze nastavit cestu k doplňkovému HTML souboru v atributu `customHtml`, například:

```java
@WebjetComponent("sk.iway.iwcm.components.calendar.CalendarApp")
@WebjetAppStore(
    nameKey = "components.calendar.title",
    descKey = "components.calendar.desc",
    itemKey = "cmp_calendar",
    imagePath = "/components/calendar/editoricon.png",
    galleryImages = "/components/calendar/",
    componentPath = "/components/calendar/calendar.jsp",
    customHtml = "/apps/calendar/admin/editor-component.html"
)
@Getter
@Setter
public class CalendarApp extends WebjetComponentAbstract {

}
```

Zadaný HTML kód je vložen do stránky s editorem aplikace. Je možné využít následující funkce pro provedení JavaScript kódu:

- `appBeforeXhr(data)` - ​​volané před získáním informací o editoru, `data` obsahuje objekt posílaný do REST služby.
- `appAfterXhr(response)` - ​​volané po získání dat z REST služby, je možné modifikovat data (např. doplnit vstupní pole) v `response` objektu.
- `appAfterInit(response, componentDatatable, componentPath, isInsert)` - ​​voláno po inicializaci datatabulky, v `componentDatatable` je instance datatabulky/editoru av `isInsert` informuje, zda se jedná o nově vloženou aplikaci nebo úpravu.
- `appGetComponentPath(componentPath, componentDatatable)` - ​​volané při vložení aplikace do stránky, můžete změnit cestu pro vložený `INCLUDE` např. na základě vybraných možností.
- `appGetComponentCode(componentPath, params, componentDatatable, isInsert)` - ​​volané při vložení aplikace do stránky, může vrátit kompletní kód pro vložení do stránky (nemusí to být přímo `!INCLUDE` kód).
- `async appCodeExecute(params)` - ​​volání po kliknutí na tlačítko OK, může volat serverovou REST službu.
- `prepareJsonEditorDataCustom` - ​​volané při konvertování JSON dat lokální tabulky (po dekódování), může upravit data pro zobrazení v editoru.

Ukázkový kód různých možností:

```html
<script>

    function appBeforeXhr(data) {
        console.log("appBeforeXhr, data=", data);
    }

    function appAfterXhr(response) {
        console.log("appAfterXhr, response=", response);
    }

    function appGetComponentPath(componentPath, datatable) {
        let field = $("#DTE_Field_field").val();
        if ("last_update" === field) {
            //change component path to last_update.jsp
            return "/components/app-date/last_update.jsp";
        }
        return componentPath;
    }

    function appGetComponentCode(componentPath, params, datatable) {
        //fields like !DATE!, !DATE_TIME! insert directly into page
        let field = $("#DTE_Field_field").val();
        if (field.indexOf("!")==0) return field;
        return null;
    }

    function appAfterInit(response, datatable) {
        console.log("appAfterInit, response=", response, "datatable=", datatable);

        window.addEventListener("WJ.DTE.opened", function(e) {
            //add event listener to the form
            $("#DTE_Field_typ_kalendara").on("change", function() {
                var value = $(this).val();
                console.log("DTE_Field_typ_kalendara changed, value=", value);
                if (value === "1") {

                } else {

                }
            });
        });
    }

    async function appCodeExecute(params) {
        let result = false;
        try {
            await $.ajax({
                url: "/admin/rest/forum/prepare-structure",
                method: "POST",
                data: paramsX.toString(),
                success: async function(response) {
                    if(response != undefined && response != null && response != "") {
                        //It's error
                        console.log("ERROR: ", response);
                        window.WJ.notifyError("[[#{components.forum.prepare_structure_err.title}]]", "[[#{components.forum.prepare_structure_err.text}]]");
                    }

                    try { window.parent.parent.reloadWebpagesTree(); } catch (e) {}
                    try { await window.parent.reloadParentWindow(); } catch (e) {}
                    try { window.parent.parent.parent.$('#SomStromcek').jstree(true).refresh(); } catch (e) {}
                    result = true;
                },
                error: function(xhr, status, error) {
                    console.error('Error:', error);
                    window.WJ.notifyError("[[#{components.forum.prepare_structure_err.title}]]", "[[#{components.forum.prepare_structure_err.text}]]");
                }
            });
        } catch (e) {
            console.log("ERROR: ", e);
            window.WJ.notifyError("[[#{components.forum.prepare_structure_err.title}]]", "[[#{components.forum.prepare_structure_err.text}]]");
        }
        return result;
    }

</script>
```

### Nastavení typu podle názvu JSP souboru

V některých případech je třeba měnit zobrazená pole podle typu aplikace, čehož výsledkem je i jiný JSP soubor pro zobrazení. Příklad je v [RatingApp.java](../../../../src/main/java/sk/iway/iwcm/components/rating/RatingApp.java) a příslušném HTML souboru. Pokud parametr nepotřebujete ve výstupním `!INCLUDE()` nastavte mu `className = "dt-app-skip"`, v tomto případě je totiž hodnota nastavena podle jména JSP souboru.

```java
@WebjetComponent("sk.iway.iwcm.components.rating.RatingApp")
@WebjetAppStore(nameKey = "components.rating.title", descKey = "components.rating.desc", itemKey = "cmp_rating", imagePath = "/components/rating/editoricon.png", galleryImages = "/components/rating/", componentPath = "/components/rating/rating_form.jsp,/components/rating/rating_page.jsp,/components/rating/rating_top_users.jsp,/components/rating/rating_top_pages.jsp", customHtml = "/apps/rating/admin/editor-component.html")

@Getter
@Setter
public class RatingApp extends WebjetComponentAbstract {

    @DataTableColumn(inputType = DataTableColumnType.SELECT, title = "components.rating.type", tab = "basic", className = "dt-app-skip", editor = {
            @DataTableColumnEditor(options = {
                    @DataTableColumnEditorAttr(key = "components.rating.rating_form", value = "rating_form"),
                    @DataTableColumnEditorAttr(key = "components.rating.show_rating", value = "rating_page"),
                    @DataTableColumnEditorAttr(key = "components.rating.top_users", value = "rating_top_users"),
                    @DataTableColumnEditorAttr(key = "components.rating.top_docid", value = "rating_top_pages")
            })
    })
    private String ratingType;
    ...
}
```

a příslušný [HTML soubor](../../../../src/main/webapp/apps/rating/admin/editor-component.html) ve kterém získáte jméno JSP souboru z objektu `requestJson`:

```html
<script>
	function appGetComponentPath(componentPath, datatable) {
		let field = $("#DTE_Field_ratingType").val();
        return `/components/rating/${field}.jsp`;
	}

	function appAfterInit(response, datatable) {
		const setFieldsVisibility = (fieldsToHide = [], fieldsToShow = []) => {
			fieldsToHide.forEach((name) => $(`.DTE_Field_Name_${name}`).hide());
			fieldsToShow.forEach((name) => $(`.DTE_Field_Name_${name}`).show());
		};

		window.addEventListener("WJ.DTE.opened", function (e) {
			const fieldElement = $("#DTE_Field_ratingType");

			fieldElement.on("change", function () {
                const field = $(this).val();
				if ("rating_form" === field) {
                    setFieldsVisibility(['usersLength', 'docsLength', 'period', 'form2Description'], ['form1Description','checkLogon', 'ratingDocId', 'range']);
				} else if ("rating_page" === field) {
					setFieldsVisibility(['usersLength', 'docsLength', 'period','checkLogon','form1Description'], ['form2Description','ratingDocId', 'range']);
				} else if ("rating_top_users" === field) {
					setFieldsVisibility(['docsLength', 'period', 'ratingDocId', 'range', 'checkLogon', 'form1Description', 'form2Description'],['usersLength']);
				} else {
                    setFieldsVisibility(['usersLength','ratingDocId', 'range', 'checkLogon', 'form1Description', 'form2Description'],['docsLength', 'period']);
                }
			});
			let originalJspFileName = requestJson.originalJspFileName;
			if (originalJspFileName != null && originalJspFileName != "") {
				//grep the file name from the path
				originalJspFileName = originalJspFileName.substring(originalJspFileName.lastIndexOf("/") + 1, originalJspFileName.lastIndexOf("."));
				fieldElement.val(originalJspFileName);
			}
			fieldElement.trigger("change");
		});
	}
</script>
```

Pro jednoduché situace stačí v anotaci nastavit do `className` hodnotu `dt-app-componentPath`, tehdy se automaticky jméno JSP souboru nastaví do daného objektu a zároveň se použije. Není třeba manuální nastavení pomocí JavaScript kódu jak je uvedeno výše.

```java
@WebjetComponent("sk.iway.iwcm.components.reservation.ReservationApp")
@WebjetAppStore(nameKey = "components.reservation.title", descKey = "components.reservation.desc", itemKey = "cmp_reservation", imagePath = "/components/reservation/editoricon.png", galleryImages = "/components/reservation/", componentPath = "/components/reservation/reservation_list.jsp,/components/reservation/room_list.jsp", customHtml = "/apps/reservation/admin/editor-component.html")
@DataTableTabs(tabs = {
        @DataTableTab(id = "basic", title = "components.universalComponentDialog.title", selected = true),
        @DataTableTab(id = "componentIframeWindowTabList", title = "components.reservation.reservation_list", content = ""),
        @DataTableTab(id = "componentIframeWindowTabListObjects", title = "components.reservation.reservationObjectList", content = ""),
})
@Getter
@Setter
public class ReservationApp extends WebjetComponentAbstract {

    @DataTableColumn(inputType = DataTableColumnType.SELECT, tab = "basic", title = "components.reservation.editor_component.reservation_type", className = "dt-app-skip dt-app-componentPath", editor = {
            @DataTableColumnEditor(options = {
                    @DataTableColumnEditorAttr(key = "components.reservation.editor_component.reservation_list", value = "/components/reservation/reservation_list.jsp"),
                    @DataTableColumnEditorAttr(key = "components.reservation.editor_component.room_list", value = "/components/reservation/room_list.jsp"),
            })
    })
    private String reservationType;

    @DataTableColumn(inputType = DataTableColumnType.IFRAME, tab = "componentIframeWindowTabList", title = "&nbsp;")
    private String iframe = "/components/reservation/admin_reservation_list.jsp";

    @DataTableColumn(inputType = DataTableColumnType.IFRAME, tab = "componentIframeWindowTabListObjects", title = "&nbsp;")
    private String iframe2 = "/components/reservation/admin_object_list.jsp";

}
```

## Implementační detaily

- Datatabulka je vložena přes ```/admin/v9/views/pages/webpages/component.pug```
- Logika pro zobrazení administrace je v ```/admin/skins/webjet8/ckeditor/dist/plugins/webjetcomponents/dialogs/webjetcomponet.jsp```, zobrazuje buď klasický ```editor_component.jsp```, tento automatický editor přes anotace, nebo seznam aplikací.
- Přidána metoda pro získání seznamu karet z anotace vlastností ```sk.iway.iwcm.system.datatable.DataTableColumnsFactory```
- Vytvořen nový datový objekt pro karty ```sk.iway.iwcm.system.datatable.json.DataTableTab```
- Servisní třída pro data aplikace ```sk.iway.iwcm.editor.rest.ComponentsService```
- Nový datový ```request``` objekt pro získání dat aplikace ```sk.iway.iwcm.editor.rest.ComponentRequest```
- Seznam aplikací se z anotací hledá v ```sk.iway.iwcm.editor.appstore.AppManager.scanAnnotations```.
