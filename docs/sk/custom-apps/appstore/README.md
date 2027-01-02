# Zobrazenie v zozname aplikácií

Ak máte vytvorenú aplikáciu môžete ju jednoducho zobraziť v zozname aplikácií v editore. Na fotke obrazovky vidno aplikácie Kontakty a Demo komponenta, čo sú aplikácie pre WebJET napísane v [Spring](../spring-mvc/README.md).

![](appstore.png)

<div class="video-container">
    <iframe width="560" height="315" src="https://www.youtube.com/embed/2r6-0zk5ZNQ" title="YouTube video player" frameborder="0" allow="accelerometer; autoplay; clipboard-write; encrypted-media; gyroscope; picture-in-picture" allowfullscreen></iframe>
</div>

## Použitie anotácie

Aby sa aplikácia zobrazila v zozname je potrebné aby jej trieda mala anotáciu ```@WebjetAppStore```, príklady:

```java
@WebjetComponent("sk.iway.demo8.DemoComponent")
@WebjetAppStore(nameKey = "Demo komponenta", itemKey = "app-demo-component", descKey = "V náhľade uvidíte hodnoty z polí editora. Zadajte text, nastavte dátum alebo vyberte priečinok a porovnajte výsledok na stránke.", imagePath = "ti ti-snowflake text-danger", galleryImages = "/components/map/screenshot-1.jpg,/components/gdpr/screenshot-2.png,/components/gallery/screenshot-3.jpg")
public class DemoComponent extends WebjetComponentAbstract {
	...
}

@WebjetComponent("sk.iway.basecms.contact.ContactApp")
@WebjetAppStore(nameKey = "apps.contact.title", itemKey = "app-demo-contact", descKey = "apps.contact.desc", helpLink = "/redactor/apps/contact/README", imagePath = "ti ti-id", galleryImages = "/components/map/screenshot-1.jpg,/components/gdpr/screenshot-2.png,/components/gallery/screenshot-3.jpg")
public class ContactApp extends WebjetComponentAbstract {
	...
}
```

Anotácia má nasledovné parametre:

- ```nameKey``` - prekladový kľúč **mena aplikácie** (v príklade Demo komponenta je priamo text, pri vlastnej aplikácii odporúčame použiť prekladový kľúč), napr. ```components.DemoComponent.title```.
- `descKey` - prekladový kľúč **opisu aplikácie**. Ak ho nezadáte, WebJET k hodnote `nameKey` pridá príponu `.desc` alebo ňou nahradí koncovku `.title`. Zoznam aplikácií zobrazí prvú vetu opisu bez HTML značiek v jednom riadku. V prvej vete pomenujte konkrétny prínos pre redaktora alebo návštevníka. Napríklad pri aplikácii Novinky stačí „Nové články sa na titulke objavia automaticky.“ Ďalšie vety čitateľ uvidí v detaile. Tu môžete uviesť príklad použitia aj potrebné nastavenia. V prekladovom súbore oddeľte odseky pomocou `\n\n`. Ak opis chýba, v zozname sa zobrazí názov prvej kategórie.
- `helpLink` - cesta k návodu pre redaktora bez jazyka a prípony `.md`, napríklad `/redactor/apps/news/README`. Ak ju zadáte, pod opisom aplikácie sa zobrazí tlačidlo **Viac informácií** a v hlavičke jej nastavení ikona **Pomocník**. Obe otvoria návod v jazyku administrácie. Každý variant aplikácie môže mať vlastnú cestu.
- ```itemKey``` - unikátny identifikátor aplikácie pre prístupové práva, typicky ```cmp_app_name```.
- ```variant``` - v zozname aplikácii sa štandardne zobrazuje len jedna aplikácia s rovnakým ```itemKey```. Ak je potrebné mať v zozname viac aplikácií s rovnakým ```itemKey```, môžete nastaviť rozdielnu variantu aplikácie, napriklad ```variant = "unsubscribe",``` pre variantu aplikácie na odhlásenie.
- ```imagePath``` - cesta k obrázku **ikony** aplikácie. Môže sa jednať o súbor, alebo môže byť zadaná CSS trieda pre ikonu [TablerIcons](https://tabler.io/icons) ako ```ti ti-meno-ikony```.
- ```galleryImages``` - čiarkou oddelený zoznam obrázkov, ktoré sa zobrazia v opise aplikácie, napr. ```/components/map/screenshot-1.jpg,/components/gdpr/screenshot-2.png```.
- ```componentPath``` - čiarkou oddelený zoznam JSP súborov pre ktoré sa má aplikácia zobraziť (ak sa nejedná o Spring aplikáciu), napríklad ```/components/search/search.jsp,/components/search/lucene_search.jsp```. Pri vložení novej aplikácie sa použije prvý JSP súbor.
- ```domainName``` - ak máte multi doménovú inštaláciu môžete obmedziť zobrazenie aplikácie len na zadanú doménu. Môžete zadať viac domén oddelených čiarkou.
- ```commonSettings``` - parameter určujúci, či sa v editore aplikácie zobrazí karta Zobrazenie pre spoločné nastavenia. Prednastavená hodnota je `true`, čiže karta sa bude zobrazovať.
- ```custom``` - nastavte na `true` pre vaše zákaznícke aplikácie. Automaticky sa nastaví podľa toho, či sa nachádza v package `sk.iway.iwcm`. Zákaznícke aplikácie sú v zozname aplikácií na začiatku zoznamu.
- ```componentPath``` - ak prepisujete staršiu aplikáciu v JSP kóde nastavte na cestu k tomuto JSP súboru, napríklad ```componentPath = "/components/calendar/calendar.jsp"```.
- ```customHtml``` - ak potrebujete vykonať [doplnkový kód](#doplnkový-html-kód), upraviť CSS štýly a podobne nastavte na cestu k HTML súboru, ktorý sa doplní k editácii aplikácie v editore web stránok. Napríklad ```customHtml = "/apps/calendar/admin/editor-component.html"```.
- `hideInAppstore` - ak nastavíte na `true` aplikácia sa nezobrazí v zozname aplikácií (App Store), ale ak je inak vložená do stránky (napr. cez Page Builder blok) je možné nastaviť jej parametre.

![](democomponent-desc.png)

Anotácia je prehľadávaná v nasledovných packages (vrátane pod packages):

- ```sk.iway.iwcm``` - štandardné aplikácie WebJET CMS.
- ```sk.iway.INSTALL_NAME``` - aplikácie podľa mena inštalácie (konf. premenná ```installName```), tu by ste mali mať štandardné zákaznícke aplikácie.
- ```sk.iway.LOG_INSTALL_NAME``` - aplikácie podľa mena logovania inštalácie (konf. premenná ```logInstallName```), používa sa ak máte zákaznícku aplikáciu ale nasadenú vo viacerých variantoch, alebo prostrediach.
- packages definované v konf. premennej ```springAddPackages``` - dodatočné packages pre Spring aplikácie, používa sa ak je aplikácia naprogramovaná mimo WebJET CMS, alebo používa iný prefix ako ```sk.iway```.

Aplikácie s package začínajúcim na ```sk.iway.iwcm``` sú umiestnené na koniec zoznamu aplikácií, ostatné sú umiestnené na jej začiatok. Predpokladá sa, že zákaznícke aplikácie chcete mať zobrazené na začiatku zoznamu aplikácií.

Aplikácie bez priradenej kategórie nájdete v časti **Ostatné**.

!>**Upozornenie:** aplikácia je do stránky vložená ako `@Scope(value = WebApplicationContext.SCOPE_REQUEST, proxyMode = ScopedProxyMode.TARGET_CLASS)`, ak sa v stránke nachádza viac krát, je trieda znova použitá a jej atribúty a premenné sú zachované počas vykonania HTTP požiadavky.

## Kategórie aplikácií

V časti **Nastavenia → Prekladové kľúče** vyberte v strome prefix `components.appstore.category`. Pri každej kategórii nájdete jej názov a kľúč s príponou `.apps`, ktorý obsahuje zoznam aplikácií. Členstvo zmeníte úpravou tohto zoznamu. Po uložení znova otvorte dialóg **Aplikácie**.

Na úvodnej obrazovke **Objavovať** nastavíte obe časti samostatne.

- **Veľké karty** určuje konfiguračná premenná `appstorePromo`. Zadajte kľúče aplikácií oddelené čiarkou, napríklad `cmp_form,menuGallery,cmp_video`. Karta používa prvú ukážku z detailu aplikácie. Ak ukážka chýba, zobrazí sa ikona.
- **Ďalšie aplikácie** a ich poradie určuje prekladový kľúč `components.appstore.category.discover.apps`. Zobrazí sa najviac šesť dostupných aplikácií zo zoznamu. Dialóg preskočí opakované kľúče, aplikácie z veľkých kariet aj tie, ku ktorým redaktor nemá prístup. Na koniec zoznamu preto môžete pridať náhradné aplikácie. Hodnotou `-` zoznam skryjete. Tlačidlo **Zobraziť všetky** zostane dostupné.

Pri predvolenom zozname nižšie a veľkých kartách z príkladu vyššie sa zoznam začne aplikáciami **Novinky** a **Mapa**. **Formulár** (`cmp_form`) sa zobrazí iba na veľkej karte.

```properties
components.appstore.category.discover.apps=menuGallery,cmp_video,cmp_news,app-map,cmp_form,cmp_calendar,menuBanner,cmp_content-block,cmp_search
```

Napríklad kategóriu **Portfólio** s fotogalériou a videom vytvoríte týmito kľúčmi:

```properties
components.appstore.category.portfolio=Portfólio
components.appstore.category.portfolio.apps=menuGallery,cmp_video
components.appstore.category.portfolio.featured=menuGallery
components.appstore.category.portfolio.icon=photo
components.appstore.category.portfolio.order=25
```

- **Názov** zadajte pre každý jazyk, v ktorom ho chcete zobraziť. Identifikátor kategórie (v príklade `portfolio`) môže obsahovať malé písmená bez diakritiky, číslice, spojovník a podčiarkovník. Musí začínať písmenom alebo číslicou. Identifikátory `discover`, `all` a `other` používa samotný dialóg.
- **Aplikácie** v `.apps` zadajte ako zoznam hodnôt `itemKey` z anotácie `@WebjetAppStore` oddelených čiarkami. Napríklad bannerový systém má kľúč `menuBanner`. Ak aplikácia používa aj `variant`, zadajte `itemKey:variant`. Kalendár má kľúč `cmp_calendar`, kalendár noviniek `cmp_calendar:news`. Pri aplikáciách bez variantu stačí samotný `itemKey`. Rovnakú aplikáciu môžete zaradiť do viacerých kategórií.
- Kľúč overíte v dialógu **Všetky aplikácie** v atribúte `data-item-key` tlačidla aplikácie. Staršie JSP aplikácie používajú `itemKey` svojho modulu. Aplikácie bez kľúča zostanú v časti **Ostatné**. Ak už máte vlastné zoznamy `.apps` alebo `.featured` s hodnotami `nameKey`, nahraďte ich príslušnými hodnotami `itemKey`.
- **Vybrané aplikácie** v `.featured` sa zobrazia ako veľké karty nad zoznamom. Zadajte jeden alebo dva kľúče z `.apps` v poradí, v akom majú byť karty zobrazené. V príklade bude mať fotogaléria veľkú kartu a video zostane v zozname. Karta používa obrázok z detailu aplikácie, pri chýbajúcom obrázku jej ikonu. Aplikácie mimo kategórie alebo bez oprávnenia redaktora sa preskočia. Ak nechcete žiadne veľké karty, nastavte `.featured` na `-`. Pre kategóriu **Ostatné** použite `components.appstore.category.other.featured`.
- **Ikona** a **poradie** sú voliteľné. Do `.icon` zadajte názov ikony Tabler bez prefixu `ti-`. Bez tejto hodnoty sa použije ikona `apps`. Nižšie číslo v `.order` zobrazí kategóriu skôr. Kategórie bez poradia nasledujú za očíslovanými. Pri rovnakom poradí rozhoduje identifikátor.
- **Spoločné nastavenia** (`.apps`, `.featured`, `.icon`, `.order`) stačí v administrácii zadať v poli predvoleného jazyka (`defaultLanguage`). Ak nie je nastavený, použite slovenské pole. Pri zmene predvolených hodnôt v zdrojovom kóde udržujte tieto nastavenia rovnaké v súboroch `text-webjet9.properties`, `text_en-webjet9.properties` a `text_cz-webjet9.properties`. Názvy kategórií preložte do každého jazyka.
- **Nastavenia pre jednu doménu** môžete zadať pri zapnutom `constantsAliasSearch`. Napríklad `demo-components.appstore.category.media.featured=cmp_video` vyberie pre doménu s aliasom `demo` ako veľkú kartu iba Video. Ostatné nastavenia kategórie zostanú spoločné. Ak doména nemá alias, ako prefix použite jej doménové meno.

Ak má viacero dostupných JSP aplikácií rovnaký kľúč modulu, zápis v `.apps` ich zaradí do kategórie všetky. V `.featured` sa taký kľúč preskočí a použije sa ďalší jednoznačný kľúč zo zoznamu. Zoradenie podľa preložených názvov tak neovplyvní výber veľkej karty.

Redaktor vidí iba kategórie, v ktorých má aspoň jednu dostupnú aplikáciu. Na skrytie dodanej kategórie nastavte jej `.apps` na `-`. Aplikácie, ktoré nie sú zaradené inde, sa zobrazia v časti **Ostatné**. Zaradenie do kategórie nemení prístupové práva.

![Fotogaléria a Video ako veľké karty v kategórii Obrázky a video](category-featured.png)

## Parametre aplikácie

Každá aplikácia môže mať nastaviteľné parametre. Tie sú definované priamo v triede ako jej atribúty:

```java

@WebjetComponent("sk.iway.demo8.DemoComponent")
@WebjetAppStore(nameKey = "Demo komponenta", itemKey = "app-demo-component", descKey = "V náhľade uvidíte hodnoty z polí editora. Zadajte text, nastavte dátum alebo vyberte priečinok a porovnajte výsledok na stránke.", imagePath = "ti ti-snowflake text-danger", galleryImages = "/components/map/screenshot-1.jpg,/components/gdpr/screenshot-2.png,/components/gallery/screenshot-3.jpg")
public class DemoComponent extends WebjetComponentAbstract {

	private String stringField;
	private Boolean booleanField;
	private Float floatField;
	...

}
```

tieto atribúty sú napojené na značku ```!INCLUDE(... stringField=hodnota, booleanField=false)!``` a používajú sa na [parametrizovanie zobrazenia aplikácie](../spring-mvc/README.md#používanie-parametrov-aplikácie).

WebJET podporuje zobrazenie nastavenia parametrov v dialógovom okne pomocou ```@DataTableColumn``` anotácií rovnako ako pre [editor štandardný datatabuliek](../../developer/datatables-editor/datatable-columns.md). Podporované sú aj karty nastavené atribútom ```tab``` anotácie. Hľadaný je prekladový kľúč s názvom ```editor.tab.MENO```.

Okrem primitívnych/základných dátových typov a ```java.util.Date``` je podporovaná konverzia objektov typu ```DocDetails/GroupDetails``` vrátane ```List``` pomocou typu poľa ```DataTableColumnType.JSON```.

Príklad použitia:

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
@WebjetAppStore(nameKey = "Demo komponenta", itemKey = "app-demo-component", descKey = "V náhľade uvidíte hodnoty z polí editora. Zadajte text, nastavte dátum alebo vyberte priečinok a porovnajte výsledok na stránke.", imagePath = "ti ti-snowflake text-danger", galleryImages = "/components/map/screenshot-1.jpg,/components/gdpr/screenshot-2.png,/components/gallery/screenshot-3.jpg")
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

Ukážkový HTML kód ```/components/aceintegration/demo-component/view.html```:

```html
<p>
    Demo component view, params:
    <br/>
    test1: <span data-th-utext="${test}"></span>
    <br/>
    stringField: <span data-th-utext="${demoComponent.stringField}"></span>
    <br/>
    primitiveBooleanField: <span data-th-utext="${demoComponent.primitiveBooleanField}"></span>
    <br/>
    primitiveIntegerField: <span data-th-utext="${demoComponent.primitiveIntegerField}"></span>
    <br/>
    primitiveDoubleField: <span data-th-utext="${demoComponent.primitiveDoubleField}"></span>
    <br/>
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

Príklad nastavenia [výberového poľa](../../developer/datatables-editor/datatable-columns.md#možnosti-výberového-poľa) v aplikácii Kontakty. Všimnite si aj možnosti ```@JsonIgnore``` nastavenej nad repozitárom. Inak by sa do JSON objektu pre editáciu parametrov aplikácie serializoval aj samotný repozitár, čo spôsobuje JSON chybu.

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
@WebjetAppStore(nameKey = "apps.contact.title", itemKey = "app-demo-contact", descKey = "apps.contact.desc", imagePath = "ti ti-id", galleryImages = "/components/map/screenshot-1.jpg,/components/gdpr/screenshot-2.png,/components/gallery/screenshot-3.jpg")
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

## Inicializácia dát

Ak potrebujete pri otvorení aplikácie vykonať kód pre inicializáciu hodnôt môžete implementovať metódu `initAppEditor(ComponentRequest componentRequest, HttpServletRequest request)`, v ktorej môžete nastaviť iniciálne hodnoty alebo vykonať iný kód. V objekte `ComponentRequest` sa nachádzajú informácie o aktuálnej web stránke.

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

## Nastavenie výberových polí

Pre dynamicky tvorené výberové polia môžete implementovať metódu `getAppOptions(ComponentRequest componentRequest, HttpServletRequest request)` ktorá nastaví `options` objekt REST odpovede. Ten sa prenesie do datatabuľky a nastaví možnosti pre výberové polia, alebo zoznam zaškrtávacích polí.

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

Nastavenie skupín polí použitím pripravenej metódy `WebjetComponentAbstract.addOptions`:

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

Ak potrebujete polia rozdeliť do viacerých kariet je možné ich definovať anotáciou `@DataTableTabs`, môžete aj využiť typ poľa `IFRAME` pre jednoduché vloženie inej stránky, napr. zoznamu fotografií v galérii:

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

## Karta Zobrazenie

Karta Zobrazenie pre spoločné nastavenia, sa predvolene zobrazí každej aplikácií, ak to u danej aplikácie nie je nastavené inak ( [viac informácií tu](#parametre-aplikácie) ).

![](common-settings-tab.png)

Karta obsahuje parametre:

- Zobrazenie na zariadeniach, slúžiaci na nastavenie [podmieneného zobrazenia aplikácia](#podmienené-zobrazenie-aplikácie).
- Prihlásený používateľ - umožňuje nastaviť zobrazenie aplikácie podľa stavu prihlásenia návštevníka web sídla - zobrazenie vždy, len ak je používateľ prihlásený, alebo ak nie je prihlásený.
- Čas vyrovnávacej pamäte (minúty), slúži na nastavenie doby v minútach, po akú má byť inicializovaná aplikácia uložená vo vyrovnávacej pamäti.

Ak v Spring aplikácii kartu nechcete zobraziť nastavte atribút `commonSettings=false` v anotácii `@WebjetAppStore`.

### Podmienené zobrazenie aplikácie

Ak `PageParams` objekt obsahuje parameter `device=XXX` bude aplikácia zobrazená len pre zadané zariadenie. To sa deteguje na serveri podľa HTTP hlavičky `User-Agent`. Telefón sa deteguje pri nájdení výrazu `iphone`, alebo `mobile` a súčasne výrazu `android`. Tablet ako `ipad||tablet||kindle` alebo ak obsahuje `android` a neobsahuje `mobile`. Podporované možnosti pre hodnotu `device` sú `phone,tablet,pc`. Podporované sú ak kombinácie typu `phone+pc`. Ak je zadaná prázdna hodnota, alebo všetky kombinácie zobrazí sa aplikácia pre všetky zariadenia.

Pri náhľade aplikácie v editore, ktorá má podmienené zobrazenie sa v náhľade zobrazuje text typu `Zobrazenie na zariadeniach: XXX`:

![](../../redactor/apps/banner/multiple-devieces-banner-edit.png)

Pre otestovanie pri zobrazení web stránky môžete využiť URL parameter ```?forceBrowserDetector=```, ktorým vieme WebJET presvedčiť, že pristupujeme so zariadením špecifického typu. Podporované typy tohto parametra sú ```phone```, ```tablet``` a ```pc```.

Pri použití starých `editor_component.jsp` môžete pridať kartu s nastavením zobrazenia pre zariadenie volaním `$(document).ready(function() { addAdvancedSettingsTab(); });` a získať nastavenú hodnotu ako `oEditor.FCK.InsertHtml("!INCLUDE(/components/..." + getCommonAdvancedParameters() + ")!");`. Implementácia funkcie je v `/components/bottom.jsp` a je takto pripravená na vaše jednoduché použitie.

### Prihlásený používateľ

Aplikácia sa zobrazí podľa stavu prihláseného používateľa. V `PageParams` nastavené parametrom `showForLoggedUser`:

- Prázdna hodnota/parameter nie je zadaný - aplikácia sa zobrazí vždy.
- `onlyLogged` - aplikácia sa zobrazí len prihlásenému používateľovi.
- `onlyNotLogged` - aplikácia sa zobrazí len ak používateľ nie je prihlásený.

V editore stránok sa aplikácia zobrazí vždy, ale v náhľade, alebo zobrazení stránky sa zobrazí podľa nastavenej hodnoty.

### Čas vyrovnávacej pamäte (minúty)

Počet minút počas ktorých sa má uchovávať v pamäti HTML kód už raz vykonanej aplikácie. Zrýchľuje zobrazenie web stránky.

Cache sa nepoužije ak:

- je prihlásený administrátor (pri zobrazení stránky sa ale aktualizuje hodnota v cache, viete tak ľahko aktualizovať cache pre neprihlásených používateľov). Zapnúť vyrovnávaciu pamäť aj pre administrátorov je možné nastavením konf. premennej `cacheStaticContentForAdmin` na hodnotu `true`.
- zadaná hodnota parametra `cacheMinutes` < 1
- komponent je v konfiguračnej premennej `componentsNotCacheable`. Vlastnú aplikáciu pridajte k predvoleným položkám a oddeľte ju čiarkou. Pre JSP zadajte koniec cesty začínajúci lomkou, napr. `/klient/moj_profil.jsp`. WebJET kontroluje cestu z `!INCLUDE(...)!` aj cestu k súboru, ktorý vybral pre danú inštaláciu, šablónu a jazyk. Pre Spring aplikáciu zadajte presný názov Java triedy z `!INCLUDE(...)!`, napr. `sk.iway.projekt.MojProfilApp`.
- v URL adrese sa nachádza parameter `page` (neaplikuje sa ak je hodnota 1, teda pre prvú stranu napr. zoznamu noviniek)
- v URL adrese sa nachádza parameter `_disableCache=true`, IP adresa požiadavky je povolená v `serverDebugEnableIPs` a hlavička `Referer` prejde zapnutou kontrolou `xsrfReferers`. [Použitie ladiacich parametrov](../../sysadmin/pentests/README.md#ladiace-url-parametre)

### Skrývanie polí/kariet

Ak chcete aplikáciu využívať na rôznych miestach a súčasne obmedziť, ktoré polia a karty môže používateľ vidieť, môžete využiť parameter `appHideFields`. Výhodné je takto pripraviť aplikáciu v blokoch pre Page Builder.

Parameter `appHideFields` je definovaný v triede `WebjetComponentAbstract` a je dostupný pre všetky aplikácie. Ide o textovú hodnotu, kde môžete hodnotou `+` oddeliť názvy polí a kariet, ktoré sa majú v editore aplikácie skryť.

**Formát hodnoty:**

```text
appHideFields=pole1+pole2+tab_idKarty1+tab_idKarty2
```

- **Polia** - zadáte priamo názov poľa (názov atribútu v Java triede), napr. `dir`, `style`.
- **Karty** - názov karty musí mať **povinne** prefix `tab_`, za ktorým nasleduje ID karty definované v anotácii `@DataTableTab`, napr. `tab_componentIframe`.

**Príklad:** hodnota `appHideFields=dir+tab_componentIframe` skryje pole `dir` a kartu s ID `componentIframe`.

#### Nastavenie parametra

Parameter `appHideFields` nie je viditeľný v editore aplikácie, je potrebné ho nastaviť jedným z nasledovných spôsobov:

**1. Programovo v metóde `initAppEditor`:**

```java
@Override
public void initAppEditor(ComponentRequest componentRequest, HttpServletRequest request) {
    //hide the dir field and the componentIframe tab
    this.appHideFields = "dir+tab_componentIframe";
}
```

**2. Priamo v `PageParams` (v `!INCLUDE` značke):**

```html
!INCLUDE(sk.iway.iwcm.components.gallery.GalleryApp, appHideFields=dir+tab_componentIframe)!
```

!>**Upozornenie:** parameter `appHideFields` nie je viditeľný v editore aplikácie. Nie je ho možné nastaviť cez používateľské rozhranie, je potrebné ho nastaviť programovo alebo priamo v `PageParams`.

## Doplnkový HTML kód

V niektorých prípadoch je potrebné vykonať doplnkový HTML/JavaScript kód pri úprave vlastností aplikácie v editore. V anotácii `@WebjetAppStore` je možné nastaviť cestu k doplnkovému HTML súboru v atribúte `customHtml`, napríklad:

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

Zadaný HTML kód je vložený do stránky s editorom aplikácie. Je možné využiť nasledovné funkcie pre vykonanie JavaScript kódu:

- `appBeforeXhr(data)` - volané pred získaním informácií o editore, `data` obsahuje objekt posielaný do REST služby.
- `appAfterXhr(response)` - volané po získaní dát z REST služby, je možné modifikovať dáta (napr. doplniť vstupné pole) v `response` objekte.
- `appAfterInit(response, componentDatatable, componentPath, isInsert)` - volané po inicializácii datatabuľky, v `componentDatatable` je inštancia datatabuľky/editora a v `isInsert` informuje, či ide o novo vloženú aplikáciu alebo úpravu.
- `appGetComponentPath(componentPath, componentDatatable)` - volané pri vložení aplikácie do stránky, môžete zmeniť cestu pre vložený `INCLUDE` napr. na základe vybraných možností.
- `appGetComponentCode(componentPath, params, componentDatatable, isInsert)` - volané pri vložení aplikácie do stránky, môže vrátiť kompletný kód pre vloženie do stránky (nemusí to byť priamo `!INCLUDE` kód).
- `async appCodeExecute(params)` - volanie po kliknutí na tlačidlo OK, môže volať serverovú REST službu.
- `prepareJsonEditorDataCustom` - volané pri konvertovaní JSON dát lokálne tabuľky (po dekódovaní), môže upraviť dáta pre zobrazenie v editore.

Ukážkový kód rôznych možností:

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

### Nastavenie typu podľa názvu JSP súboru

V niektorých prípadoch je potrebné meniť zobrazené polia podľa typu aplikácie, čoho výsledkom je aj iný JSP súbor pre zobrazenie. Príklad je v [RatingApp.java](../../../../src/main/java/sk/iway/iwcm/components/rating/RatingApp.java) a príslušnom HTML súbore. Ak parameter nepotrebujete vo výstupnom `!INCLUDE()` nastavte mu `className = "dt-app-skip"`, v tomto prípade je totiž hodnota nastavená podľa mena JSP súboru.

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

a príslušný [HTML súbor](../../../../src/main/webapp/apps/rating/admin/editor-component.html) v ktorom získate meno JSP súboru z objektu `requestJson`:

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

Pre jednoduché situácie stačí v anotácii nastaviť do `className` hodnotu `dt-app-componentPath`, vtedy sa automaticky meno JSP súboru nastaví do daného objektu a zároveň sa použije. Nie je potrebné manuálne nastavenie pomocou JavaScript kódu ako je uvedené vyššie.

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

## Implementačné detaily

- Datatabuľka je vložená cez ```/admin/v9/views/pages/webpages/component.pug```
- Logika pre zobrazenie administrácie je v ```/admin/skins/webjet8/ckeditor/dist/plugins/webjetcomponents/dialogs/webjetcomponet.jsp```, zobrazuje buď klasický ```editor_component.jsp```, tento automatický editor cez anotácie, alebo zoznam aplikácií.
- Pridaná metóda pre získanie zoznamu kariet z anotácie vlastností ```sk.iway.iwcm.system.datatable.DataTableColumnsFactory```
- Vytvorený nový dátový objekt pre karty ```sk.iway.iwcm.system.datatable.json.DataTableTab```
- Servisná trieda pre dáta aplikácie ```sk.iway.iwcm.editor.rest.ComponentsService```
- Nový dátový ```request``` objekt pre získanie dát aplikácie ```sk.iway.iwcm.editor.rest.ComponentRequest```
- Zoznam aplikácií sa z anotácií hľadá v ```sk.iway.iwcm.editor.appstore.AppManager.scanAnnotations```.
