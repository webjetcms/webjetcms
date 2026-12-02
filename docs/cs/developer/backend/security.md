# Bezpečnost

## Kontrola zranitelností v knihovnách

V projektu je integrován nástroj [OWASP Dependency-Check](https://jeremylong.github.io/DependencyCheck/index.html), který dokáže kontrolovat zranitelnosti v Java i JavaScript knihovnách. Kontrolu zranitelností spustíte příkazem:

```sh
gradlew --info dependencyCheckAnalyze
```

který vytvoří report ve formátu HTML do souboru ```build/reports/dependency-check-report.html```. Tento report můžete snadno otevřít ve web prohlížeči. Kontrolu doporučujeme provádět před každým ```release``` nové verze.

![](dependency-check.png)

Analýza může obsahovat falešné nálezy. Existují následující soubory, ve kterých se nastavují výjimky:

- ```/dependency-check-suppressions.xml``` - ​​soubor obsahuje výjimky pro standardní WebJET CMS, nikdy soubor nemodifikujte.
- ```dependency-check-suppressions-project.xml``` - ​​do souboru můžete přidávat výjimky pro váš projekt. Přímo v reportu je tlačítko ```suppress``` na které když kliknete zobrazí se vám XML kód výjimky. Ten jednoduše zkopírujte do souboru dovnitř značky ```suppressions```.

Kontrolu lze provádět i přímo nad vygenerovaným ```war``` archívem pomocí [cli verze](../../sysadmin/dependency-check/README.md).

## Nebezpečný HTML kód

Pokud máte na frontendu pole, které umožňuje HTML formátování, může do něj být vložen potenciálně nebezpečný kód. V datatabulce se jedná např. o pole typu ```DataTableColumnType.QUILL```. Standardně při získání JPA objektu z databáze jsou HTML značky jako ```<, >``` konvertovány na HTML entity typu ```&lt;, &gt;```. Zajišťuje to třída ```XssAttributeConverter``` která má nastavený atribut ```@Converter(autoApply = true)```.

Pokud potřebujete pracovat s HTML kódem je třeba daný atribut anotovat:

- ```@jakarta.persistence.Convert(converter = AllowHtmlAttributeConverter.class)``` - ​​povolí veškerý HTML kód, doporučujeme používat v minimální míře, respektive pouze v případě, že HTML kód skutečně má obsahovat i např. JavaScript nebo jiný potenciálně nebezpečný kód.
- ```@jakarta.persistence.Convert(converter = AllowSafeHtmlAttributeConverter.class)``` - ​​povolí pouze základní HTML formátování podle doporučení [OWASP](https://owasp.org/www-project-java-html-sanitizer/). Čistí hodnotu **při načtení přes JPA**, zápis do databáze nemění. Používá se například pro jednoduchý WYSIWYG editor typu ```DataTableColumnType.QUILL```.
- ```@jakarta.persistence.Convert(converter = AllowSafeHtmlAttributeConverterWithSave.class)``` - ​​používá stejnou HTML politiku při **ukládání i načítání**. Zachovává `null` a ochranu nevypíná ani hodnota `jpaentity` v konfiguraci `xssHtmlAllowedFields`. Čištění při čtení chrání i starší záznamy a hodnoty zapsané mimo JPA.

Pole `title` a `navbar` v `DocBasic` používají `PageTitleAttributeConverter`. Ten před čištěním dekóduje starší zápis WebJET HTML `*|...|*` přes `Tools.convertToHtmlTags`. Ochrana je iv `setter` a ve starším JDBC ukládání přes `EditorDB`. `DocDetails` a `DocHistory` dědí anotace z `DocBasic`.

## Vlastnosti v XML zálohách

Novou vlastnost ve třídě registrované v `ExportXmlBeans` stačí zpřístupnit veřejným `getter` a `setter` s podporovaným datovým typem. Platí to i pro zděděné vlastnosti a `setter` generované přes Lombok. Při přidání `setter` zkontrolujte, zda jej lze bezpečně zavolat s hodnotou ze zálohy již při jejím načtení.

- Pokud vlastnost nepatří do XML zálohy, označte **setter** anotací `@java.beans.Transient`. Exportér ji vynechá a import zápis odmítne. Chcete-li hodnotu nadále obnovovat ze starších záloh, dejte tuto anotaci pouze na **getter**.
- Pokud má vlastnost zůstat v exportu, ale import nesmí zavolat konkrétní metodu, označte ji `@XmlImportIgnore`. Na `setter` zabrání zápisu. Na `getter` zabrání čtení výchozí hodnoty, přičemž hodnotu uvedenou v záloze může import nadále nastavit.

Anotaci `@java.beans.Transient` zohledňuje i Jackson. Například editor potřebuje seznam CSS stylů v JSON, proto má setter `DocEditorFields.styleComboList` i `@JsonIgnore(false)`.

Import volá getter při odkazech na výchozí hodnoty ve starších zálohách (`id`, `idref`). Takto umí přečíst primitivní hodnoty, jejich obalové typy a jednoduchá pole těchto typů nebo řetězců. Getter, který přitom přistupuje k databázi, souborům nebo konfiguraci, označte `@XmlImportIgnore`. Příkladem je `GalleryDimension.getWatermarkSaturation()`, který při nulové hodnotě čte nastavení galerie.
