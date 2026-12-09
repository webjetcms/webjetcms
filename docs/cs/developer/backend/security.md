# Bezpečnost

## Kontrola zranitelností v knihovnách

Při přípravě nového vydání WebJET CMS vývojový tým manuálně spouští OWASP Dependency-Check. Nástroj vyhledává známé zranitelnosti v použitých knihovnách Java a JavaScript (analýza závislostí, SCA). Běžná automatická sestavení během vývoje vytvářejí verze `SNAPSHOT` a tuto kontrolu nespouštějí. [OWASP Dependency-Check](https://owasp.org/projects/Dependency-Check)

Skript pro vydání verze `ant/deploy.sh` spustí kontrolu po sestavení WAR. Z kořene repozitáře ji můžete spustit i samostatně.

```sh
./gradlew --rerun-tasks --info dependencyCheckAnalyze
```

Výsledky naleznete v souboru `build/reports/dependency-check-report.html`. Tým posoudí, zda se nález týká způsobu použití knihovny ve WebJET CMS. Potvrzené problémy opravuje například aktualizací dotčené knihovny. Příklady aktualizací i odůvodněných výjimek jsou v části **Bezpečnost** při vydání 2026.40. [Seznam změn](../../CHANGELOG-2026.md)

![](dependency-check.png)

Při evidování výjimky uveďte důvod, například chybné přiřazení zranitelnosti ke knihovně, nepoužívanou dotčenou funkci nebo formální přijetí zbytkového rizika.

- ```/dependency-check-suppressions.xml``` - ​​soubor obsahuje výjimky pro standardní WebJET CMS, nikdy soubor nemodifikujte.
- ```dependency-check-suppressions-project.xml``` - ​​do souboru můžete přidávat výjimky pro váš projekt. Přímo v reportu je tlačítko ```suppress``` na které když kliknete zobrazí se vám XML kód výjimky. Ten jednoduše zkopírujte do souboru dovnitř značky ```suppressions```.

Zákaznický projekt může obsahovat další knihovny nebo používat jiné verze. Při nasazení můžete do zákaznické CI/CD zařadit [kontrolu výsledného WAR archivu](../../sysadmin/dependency-check/README.md).

### Automatické kontroly v repozitáři

Workflow `.github/workflows/gradle.yml` spouští testy a v samostatné úloze odesílá graf závislostí do GitHubu pro upozornění Dependabot. Report OWASP Dependency-Check vzniká při samostatném spuštění úlohy `dependencyCheckAnalyze`.

## Statická bezpečnostní analýza zdrojového kódu (SAST)

Standardní CI/CD nakonfigurovaná v repozitáři WebJET CMS nespouští automatickou statickou bezpečnostní analýzu zdrojového kódu (SAST). Neposkytuje proto výsledek SAST k vyhodnocení před nasazením. Pro lokální analýzu ve VS Code projekt doporučuje rozšíření `SonarSource.sonarlint-vscode`, které je uvedeno i v konfiguraci vývojového kontejneru.

Pokud zákazník vyžaduje SAST před nasazením, do CI/CD zákaznického projektu je třeba zařadit automatickou analýzu zdrojového kódu včetně zákaznických rozšíření. Projektový tým vyhodnotí výsledky pro konkrétní revizi ještě před jejím nasazením.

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
