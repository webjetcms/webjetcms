# Display in the application list

If you have created an application, you can easily view it in the list of applications in the editor. The screenshot shows the Contacts and Demo component applications, which are applications for WebJET written in [Spring](../spring-mvc/README.md).

![](appstore.png)

<div class="video-container">
    <iframe width="560" height="315" src="https://www.youtube.com/embed/2r6-0zk5ZNQ" title="YouTube video player" frameborder="0" allow="accelerometer; autoplay; clipboard-write; encrypted-media; gyroscope; picture-in-picture" allowfullscreen></iframe>
</div>

## Using annotation

For an application to appear in the list, its class must have the annotation ```@WebjetAppStore```, examples:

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

The annotation has the following parameters:

- ```nameKey``` - ​​translation key **application name** (in the examples there is direct text, but we recommend using a translation key), e.g. ```components.DemoComponent.title```.
- ```descKey``` - ​​translation key **application description**, if not specified, the translation key specified as ```nameKey.desc``` is searched for (if ```nameKey``` ends with ```.title```, ```.title``` is replaced with ```.desc```).
- ```itemKey``` - ​​unique application identifier for access rights, typically ```cmp_app_name```.
- ```variant``` - ​​by default, only one application with the same ```itemKey``` is displayed in the application list. If you need to have multiple applications with the same ```itemKey``` in the list, you can set a different application variant, for example ```variant = "unsubscribe",``` for the logout application variant.
- ```imagePath``` - ​​path to the application's **icon** image. This can be a file, or the CSS class for the [TablerIcons](https://tabler.io/icons) icon can be specified as ```ti ti-meno-ikony```.
- ```galleryImages``` - ​​comma-separated list of images that will appear in the application description, e.g. ```/components/map/screenshot-1.jpg,/components/gdpr/screenshot-2.png```.
- ```componentPath``` - ​​comma-separated list of JSP files for which the application should be displayed (if it is not a Spring application), for example ```/components/search/search.jsp,/components/search/lucene_search.jsp```. When inserting a new application, the first JSP file will be used.
- ```domainName``` - ​​if you have a multi-domain installation, you can limit the application display to only the specified domain. You can specify multiple domains separated by commas.
- ```commonSettings``` - ​​parameter determining whether the View tab for common settings will be displayed in the application editor. The default value is `true`, meaning the tab will be displayed.
- ```custom``` - ​​set to `true` for your customer applications. It will be set automatically depending on whether it is in package `sk.iway.iwcm`. Customer applications are at the top of the list in the application list.
- ```componentPath``` - ​​if you are rewriting an older application in JSP code, set it to the path to this JSP file, for example ```componentPath = "/components/calendar/calendar.jsp"```.
- ```customHtml``` - ​​if you need to execute [additional code](#additional-html-code), edit CSS styles, and the like, set it to the path to the HTML file that will be added to the application editing in the web page editor. For example ```customHtml = "/apps/calendar/admin/editor-component.html"```.
- `hideInAppstore` - ​​if you set it to `true` the application will not appear in the application list (App Store), but if it is otherwise inserted into the page (e.g. via the Page Builder block) its parameters can be set.

![](democomponent-desc.png)

The annotation is searched in the following packages (including subpackages):

- ```sk.iway.iwcm``` - ​​standard WebJET CMS applications.
- ```sk.iway.INSTALL_NAME``` - ​​applications by installation name (config variable ```installName```), here you should have standard customer applications.
- ```sk.iway.LOG_INSTALL_NAME``` - ​​application by installation logging name (config. variable ```logInstallName```), used if you have a customer application but deployed in multiple variants or environments.
- packages defined in the conf. variable ```springAddPackages``` - ​​additional packages for Spring applications, used if the application is programmed outside of WebJET CMS, or uses a prefix other than ```sk.iway```.

Applications with a package starting with ```sk.iway.iwcm``` are placed at the end of the application list, others are placed at the beginning. It is assumed that you want customer applications to be displayed at the beginning of the application list.

The `appstorePromo` configuration variable controls which apps are featured in **Discover**. Enter their keys separated by commas, for example `cmp_content-block,basket`. Each card uses the first preview image from the app details, or the app icon if there is no image. Apps without a category appear under **Other**.

!>**Warning:** the application is inserted into the page as `@Scope(value = WebApplicationContext.SCOPE_REQUEST, proxyMode = ScopedProxyMode.TARGET_CLASS)`, if it is present multiple times in the page, the class is reused and its attributes and variables are preserved during the execution of the HTTP request.

## App categories

In **Settings → Translation keys**, select the `components.appstore.category` prefix in the tree. Each category has a name and a key ending in `.apps` that lists its members. Edit that list, save the changes and reopen the **Apps** dialog.

The following keys create a **Portfolio** category containing the gallery and video apps.

```properties
components.appstore.category.portfolio=Portfolio
components.appstore.category.portfolio.apps=menuGallery,cmp_video
components.appstore.category.portfolio.featured=menuGallery
components.appstore.category.portfolio.icon=photo
components.appstore.category.portfolio.order=25
```

- **Name.** Enter the display name for each language you use. The category identifier (`portfolio` in the example) can contain lowercase ASCII letters, digits, hyphens and underscores. It must start with a letter or digit. The dialog reserves `discover`, `all` and `other`.
- **Apps.** In `.apps`, enter comma-separated `itemKey` values from the `@WebjetAppStore` annotation. For example, the banner system uses `menuBanner`. For an app with a `variant`, use `itemKey:variant`. The calendar uses `cmp_calendar` and the news calendar uses `cmp_calendar:news`. For an app without a variant, the `itemKey` alone is enough. An app can belong to several categories.
- To check a key, open **All apps** and inspect the app button’s `data-item-key` attribute. Legacy JSP apps use their module’s `itemKey`. Apps without a key stay in **Other**. If your existing `.apps` or `.featured` lists use `nameKey`, replace those entries with the corresponding `itemKey` values.
- **Featured apps.** In `.featured`, enter one or two keys from `.apps` in the order you want their large cards to appear above the list. In the example, the gallery gets a large card and video stays in the list. The card uses an image from the app details, falling back to the app icon. Apps outside the category and apps the editor cannot access are skipped. Set `.featured` to `-` to hide all large cards in that category. For **Other**, use `components.appstore.category.other.featured`. The **Discover** view still uses `appstorePromo`.
- **Icon and order.** Both are optional. For `.icon`, use a Tabler icon name without the `ti-` prefix. The default icon is `apps`. A lower `.order` number places the category earlier. Categories without a number follow the numbered ones. Ties are sorted by identifier.
- **Shared settings.** Enter `.apps`, `.featured`, `.icon` and `.order` once in the administration field for the default language (`defaultLanguage`). If no default is configured, use the Slovak field. When changing defaults in the source, keep these values identical in `text-webjet9.properties`, `text_en-webjet9.properties` and `text_cz-webjet9.properties`. Translate the category names for each language.
- **Domain overrides.** With `constantsAliasSearch` enabled, you can override an individual key for one domain. For example, `demo-components.appstore.category.media.featured=cmp_video` makes Video the only large card in that category for the domain with alias `demo`. The remaining settings are shared. If the domain has no alias, use its domain name as the prefix.

If several available JSP apps share a module key, adding it to `.apps` includes them all. In `.featured`, the picker skips an ambiguous key and uses the next unambiguous key in the list. Sorting apps by translated name therefore does not change which app gets the large card.

Editors see a category only if they can access at least one of its apps. To hide a built-in category, set its `.apps` to `-`. Apps with no other category appear under **Other**. Assigning an app to a category does not change its access rights.

![Gallery and video featured in the Images and video category](category-featured.png)

## Application parameters

Each application can have configurable parameters. These are defined directly in the class as its attributes:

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

these attributes are attached to the ```!INCLUDE(... stringField=hodnota, booleanField=false)!``` tag and are used to [parameterize the application view](../spring-mvc/README.md#using-application-parameters).

WebJET supports displaying parameter settings in a dialog box using ```@DataTableColumn``` annotations just like for the [standard datatable editor](../../developer/datatables-editor/datatable-columns.md). Tabs set by the ```tab``` annotation attribute are also supported. The translation key named ```editor.tab.MENO``` is being searched.

In addition to primitive/basic data types and ```java.util.Date```, conversion of objects of type ```DocDetails/GroupDetails``` including ```List``` using the array type ```DataTableColumnType.JSON``` is supported.

Example of use:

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

Sample HTML code ```/components/aceintegration/demo-component/view.html```:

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

Example of setting up a [select field](../../developer/datatables-editor/datatable-columns.md#select-field-options) in the Contacts application. Also note the ```@JsonIgnore``` option set above the repository. Otherwise, the repository itself would be serialized into the JSON object for editing application parameters, which causes a JSON error.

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

## Data initialization

If you need to execute code to initialize values ​​when opening the application, you can implement the `initAppEditor(ComponentRequest componentRequest, HttpServletRequest request)` method, in which you can set initial values ​​or execute other code. The `ComponentRequest` object contains information about the current web page.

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

## Setting up selection fields

For dynamically created select fields, you can implement a method `getAppOptions(ComponentRequest componentRequest, HttpServletRequest request)` that sets a `options` REST response object. This is passed to the datatable and sets the options for the select fields or list of checkboxes.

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

Setting up field groups using the prepared method `WebjetComponentAbstract.addOptions`:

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

## Cards

If you need to split fields into multiple tabs, you can define them with the `@DataTableTabs` annotation, you can also use the `IFRAME` field type to easily insert another page, e.g. a list of photos in a gallery:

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

## Display tab

The View tab for common settings is displayed by default for every application, unless otherwise set for that application ( [more information here](#application-parameters) ).

![](common-settings-tab.png)

The card contains the following parameters:

- Display on devices, used to set [conditional display of applications](#conditional-display-of-applications).
- Logged in user - allows you to set the application display according to the website visitor's login status - display only if the user is logged in, or if they are not logged in.
- Cache time (minutes), used to set the time in minutes for which the initialized application should be stored in the cache.

If you do not want to display the card in your Spring application, set the `commonSettings=false` attribute in the `@WebjetAppStore` annotation.

### Conditional app display

If the `PageParams` object contains the parameter `device=XXX`, the application will be displayed only for the specified device. This is detected on the server according to the HTTP header `User-Agent`. A phone is detected when the expression `iphone`, or `mobile` and the expression `android` are found. A tablet is detected as `ipad||tablet||kindle` or if it contains `android` and does not contain `mobile`. Supported options for the value `device` are `phone,tablet,pc`. Supported combinations are `phone+pc`. If an empty value is specified, or all combinations, the application will be displayed for all devices.

When previewing an application in the editor that has conditional display, the preview displays text like `Zobrazenie na zariadeniach: XXX`:

![](../../redactor/apps/banner/multiple-devieces-banner-edit.png)

To test when viewing a web page, you can use the URL parameter ```?forceBrowserDetector=```, which can convince WebJET that we are accessing it with a specific type of device. The supported types of this parameter are ```phone```, ```tablet``` and ```pc```.

When using the old `editor_component.jsp` you can add a display setting card for the device by calling `$(document).ready(function() { addAdvancedSettingsTab(); });` and get the set value as `oEditor.FCK.InsertHtml("!INCLUDE(/components/..." + getCommonAdvancedParameters() + ")!");`. The implementation of the function is in `/components/bottom.jsp` and is thus ready for your easy use.

### Logged in user

The application will be displayed according to the status of the logged in user. In `PageParams` set by the parameter `showForLoggedUser`:

- Empty value/parameter not specified - the application will always be displayed.
- `onlyLogged` - ​​the application will only be displayed to the logged in user.
- `onlyNotLogged` - ​​the application will only be displayed if the user is not logged in.

The application is always displayed in the page editor, but in the preview or page view it is displayed according to the set value.

### Cache time (minutes)

The number of minutes during which the HTML code of an application that has already been executed should be kept in memory. It speeds up the display of a web page.

The cache is not used if:

- the administrator is logged in (however, the cache value is updated when the page is viewed, so you can easily update the cache for non-logged-in users). You can enable caching for administrators by setting the config variable `cacheStaticContentForAdmin` to the value `true`.
- specified value of parameter `cacheMinutes` < 1
- the component is in the configuration variable `componentsNotCacheable`. Add your own application to the default entries and separate it with a comma. For JSP, enter the end of the path starting with a slash, e.g. `/klient/moj_profil.jsp`. WebJET checks the path from `!INCLUDE(...)!` and the path to the file it selected for the given installation, template and language. For a Spring application, enter the exact name of the Java class from `!INCLUDE(...)!`, e.g. `sk.iway.projekt.MojProfilApp`.
- the URL contains the parameter `page` (does not apply if the value is 1, i.e. for the first page of e.g. the news list)
- the URL contains the parameter `_disableCache=true`, the request IP address is allowed in `serverDebugEnableIPs`, and the header `Referer` passes the enabled check `xsrfReferers`. [Using debug parameters](../../sysadmin/pentests/README.md#debug-url-parameters)

### Hiding fields/tabs

If you want to use the application in different places and at the same time limit which fields and tabs the user can see, you can use the `appHideFields` parameter. This is advantageous for preparing the application in blocks for Page Builder.

The `appHideFields` parameter is defined in the `WebjetComponentAbstract` class and is available to all applications. It is a text value where you can use the `+` value to separate the names of the fields and tabs to be hidden in the application editor.

**Value format:**

```text
appHideFields=pole1+pole2+tab_idKarty1+tab_idKarty2
```

- **Fields** - you enter the field name directly (the name of the attribute in the Java class), e.g. `dir`, `style`.
- **Cards** - the card name must **mandatory** have the prefix `tab_`, followed by the card ID defined in the annotation `@DataTableTab`, e.g. `tab_componentIframe`.

**Example:** the value `appHideFields=dir+tab_componentIframe` hides the field `dir` and the card with ID `componentIframe`.

#### Parameter setting

The parameter `appHideFields` is not visible in the application editor, it must be set in one of the following ways:

**1. Programmatically in the method `initAppEditor`:**

```java
@Override
public void initAppEditor(ComponentRequest componentRequest, HttpServletRequest request) {
    //hide the dir field and the componentIframe tab
    this.appHideFields = "dir+tab_componentIframe";
}
```

**2. Directly in `PageParams` (in `!INCLUDE` tag):**

```html
!INCLUDE(sk.iway.iwcm.components.gallery.GalleryApp, appHideFields=dir+tab_componentIframe)!
```

!>**Warning:** The parameter `appHideFields` is not visible in the application editor. It cannot be set via the user interface, it must be set programmatically or directly in `PageParams`.

## Additional HTML code

In some cases, it is necessary to execute additional HTML/JavaScript code when editing application properties in the editor. In the `@WebjetAppStore` annotation, it is possible to set the path to the additional HTML file in the `customHtml` attribute, for example:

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

The entered HTML code is inserted into the page with the application editor. The following functions can be used to execute the JavaScript code:

- `appBeforeXhr(data)` - ​​called before getting information about the editor, `data` contains the object sent to the REST service.
- `appAfterXhr(response)` - ​​called after retrieving data from a REST service, it is possible to modify data (e.g. add an input field) in the `response` object.
- `appAfterInit(response, componentDatatable, componentPath, isInsert)` - ​​called after datatable initialization, `componentDatatable` contains the datatable/editor instance and `isInsert` informs whether it is a newly inserted application or an adjustment.
- `appGetComponentPath(componentPath, componentDatatable)` - ​​called when inserting an application into a page, you can change the path for the inserted `INCLUDE` e.g. based on the selected options.
- `appGetComponentCode(componentPath, params, componentDatatable, isInsert)` - ​​called when inserting an application into a page, can return the complete code for insertion into the page (it does not have to be the `!INCLUDE` code directly).
- `async appCodeExecute(params)` - ​​call after clicking the OK button, can call the server REST service.
- `prepareJsonEditorDataCustom` - ​​called when converting JSON data to local tables (after decoding), can edit data for display in the editor.

Sample code of different options:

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

### Setting the type by JSP file name

In some cases, it is necessary to change the displayed fields according to the type of application, which results in a different JSP file for display. An example is in [RatingApp.java](../../../../src/main/java/sk/iway/iwcm/components/rating/RatingApp.java) and the corresponding HTML file. If you do not need the parameter in the output `!INCLUDE()`, set it to `className = "dt-app-skip"`, in this case the value is set according to the name of the JSP file.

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

and the corresponding [HTML file](../../../../src/main/webapp/apps/rating/admin/editor-component.html) in which you get the JSP file name from the `requestJson` object:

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

For simple situations, it is enough to set the value `className` to `dt-app-componentPath` in the annotation, then the name of the JSP file will automatically be set to the given object and used at the same time. There is no need to manually set it using JavaScript code as mentioned above.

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

## Implementation details

- The data table is inserted via ```/admin/v9/views/pages/webpages/component.pug```
- The logic for displaying the administration is in ```/admin/skins/webjet8/ckeditor/dist/plugins/webjetcomponents/dialogs/webjetcomponet.jsp```, it displays either the classic ```editor_component.jsp```, this automatic editor via annotations, or a list of applications.
- Added method to get card list from property annotation ```sk.iway.iwcm.system.datatable.DataTableColumnsFactory```
- Created new data object for cards ```sk.iway.iwcm.system.datatable.json.DataTableTab```
- Service class for application data ```sk.iway.iwcm.editor.rest.ComponentsService```
- New data ```request``` object for retrieving application data ```sk.iway.iwcm.editor.rest.ComponentRequest```
- The list of applications is searched from annotations in ```sk.iway.iwcm.editor.appstore.AppManager.scanAnnotations```.
