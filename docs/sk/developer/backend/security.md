# Bezpečnosť

## Kontrola zraniteľností v knižniciach

Pri príprave nového vydania WebJET CMS vývojový tím manuálne spúšťa OWASP Dependency-Check. Nástroj vyhľadáva známe zraniteľnosti v použitých knižniciach Java a JavaScript (analýza závislostí, SCA). Bežné automatické zostavenia počas vývoja vytvárajú verzie `SNAPSHOT` a túto kontrolu nespúšťajú. [OWASP Dependency-Check](https://owasp.org/projects/Dependency-Check)

Skript na vydanie verzie `ant/deploy.sh` spustí kontrolu po zostavení WAR. Z koreňa repozitára ju môžete spustiť aj samostatne.

```sh
./gradlew --rerun-tasks --info dependencyCheckAnalyze
```

Výsledky nájdete v súbore `build/reports/dependency-check-report.html`. Tím posúdi, či sa nález týka spôsobu použitia knižnice vo WebJET CMS. Potvrdené problémy opravuje napríklad aktualizáciou dotknutej knižnice. Príklady aktualizácií aj zdôvodnených výnimiek sú v časti **Bezpečnosť** pri vydaní 2026.40. [Zoznam zmien](../../CHANGELOG-2026.md)

![](dependency-check.png)

Pri evidovaní výnimky uveďte dôvod, napríklad chybné priradenie zraniteľnosti ku knižnici, nepoužívanú dotknutú funkciu alebo formálne prijatie zvyškového rizika.

- ```/dependency-check-suppressions.xml``` - súbor obsahuje výnimky pre štandardný WebJET CMS, nikdy súbor nemodifikujte.
- ```dependency-check-suppressions-project.xml``` - do súboru môžete pridávať výnimky pre váš projekt. Priamo v reporte je tlačidlo ```suppress``` na ktoré keď kliknete zobrazí sa vám XML kód výnimky. Ten jednoducho skopírujte do súboru do vnútra značky ```suppressions```.

Zákaznícky projekt môže obsahovať ďalšie knižnice alebo používať iné verzie. Pri nasadení môžete do zákazníckej CI/CD zaradiť [kontrolu výsledného WAR archívu](../../sysadmin/dependency-check/README.md).

### Automatické kontroly v repozitári

Workflow `.github/workflows/gradle.yml` spúšťa testy a v samostatnej úlohe odosiela graf závislostí do GitHubu pre upozornenia Dependabot. Report OWASP Dependency-Check vzniká pri samostatnom spustení úlohy `dependencyCheckAnalyze`.

## Statická bezpečnostná analýza zdrojového kódu (SAST)

Štandardná CI/CD nakonfigurovaná v repozitári WebJET CMS nespúšťa automatickú statickú bezpečnostnú analýzu zdrojového kódu (SAST). Neposkytuje preto výsledok SAST na vyhodnotenie pred nasadením. Na lokálnu analýzu vo VS Code projekt odporúča rozšírenie `SonarSource.sonarlint-vscode`, ktoré je uvedené aj v konfigurácii vývojového kontajnera.

Ak zákazník vyžaduje SAST pred nasadením, zaraďte kontrolu do CI/CD zákazníckeho projektu. V GitHub Enterprise môžete použiť CodeQL na analýzu kódu v Jave a JavaScripte. Pre súkromný repozitár overte dostupnosť a aktiváciu GitHub Code Security. Ak zákazník používa iný schválený nástroj SAST, môžete ho spúšťať v tej istej pipeline. [Analýza kódu pomocou CodeQL](https://docs.github.com/en/code-security/concepts/code-scanning/codeql/codeql-code-scanning)

## Nebezpečný HTML kód

Ak máte na frontende pole, ktoré umožňuje HTML formátovanie, môže do neho byť vložený potencionálne nebezpečný kód. V datatabuľke sa jedná napr. o pole typu ```DataTableColumnType.QUILL```. Štandardne pri získaní JPA objektu z databázy sú HTML značky ako ```<, >``` konvertované na HTML entity typu ```&lt;, &gt;```. Zabezpečuje to trieda ```XssAttributeConverter``` ktorá má nastavený atribút ```@Converter(autoApply = true)```.

Ak potrebujete pracovať s HTML kódom je potrebné daný atribút anotovať:

- ```@jakarta.persistence.Convert(converter = AllowHtmlAttributeConverter.class)``` - povolí všetok HTML kód, odporúčame používať v minimálnej miere, respektíve iba v prípade keď HTML kód skutočne má obsahovať aj napr. JavaScript alebo iný potencionálne nebezpečný kód.
- ```@jakarta.persistence.Convert(converter = AllowSafeHtmlAttributeConverter.class)``` - povolí len základné HTML formátovanie podľa odporúčaní [OWASP](https://owasp.org/www-project-java-html-sanitizer/). Čistí hodnotu **pri načítaní cez JPA**, zápis do databázy nemení. Používa sa napríklad pre jednoduchý WYSIWYG editor typu ```DataTableColumnType.QUILL```.
- ```@jakarta.persistence.Convert(converter = AllowSafeHtmlAttributeConverterWithSave.class)``` - používa rovnakú HTML politiku pri **ukladaní aj načítaní**. Zachováva `null` a ochranu nevypína ani hodnota `jpaentity` v konfigurácii `xssHtmlAllowedFields`. Čistenie pri čítaní chráni aj staršie záznamy a hodnoty zapísané mimo JPA.

Polia `title` a `navbar` v `DocBasic` používajú `PageTitleAttributeConverter`. Ten pred čistením dekóduje starší zápis WebJET HTML `*|...|*` cez `Tools.convertToHtmlTags`. Ochrana je aj v `setter` a v staršom JDBC ukladaní cez `EditorDB`. `DocDetails` a `DocHistory` dedia anotácie z `DocBasic`.

## Vlastnosti v XML zálohách

Novú vlastnosť v triede registrovanej v `ExportXmlBeans` stačí sprístupniť verejným `getter` a `setter` s podporovaným dátovým typom. Platí to aj pre zdedené vlastnosti a `setter` generované cez Lombok. Pri pridaní `setter` skontrolujte, či ho možno bezpečne zavolať s hodnotou zo zálohy už pri jej načítaní.

- Ak vlastnosť nepatrí do XML zálohy, označte **setter** anotáciou `@java.beans.Transient`. Exportér ju vynechá a import zápis odmietne. Ak chcete hodnotu naďalej obnovovať zo starších záloh, dajte túto anotáciu iba na **getter**.
- Ak má vlastnosť zostať v exporte, ale import nesmie zavolať konkrétnu metódu, označte ju `@XmlImportIgnore`. Na `setter` zabráni zápisu. Na `getter` zabráni čítaniu predvolenej hodnoty, pričom hodnotu uvedenú v zálohe môže import naďalej nastaviť.

Anotáciu `@java.beans.Transient` zohľadňuje aj Jackson. Napríklad editor potrebuje zoznam CSS štýlov v JSON, preto má setter `DocEditorFields.styleComboList` aj `@JsonIgnore(false)`.

Import volá getter pri odkazoch na predvolené hodnoty v starších zálohách (`id`, `idref`). Takto vie prečítať primitívne hodnoty, ich obalové typy a jednoduché polia týchto typov alebo reťazcov. Getter, ktorý pritom pristupuje k databáze, súborom alebo konfigurácii, označte `@XmlImportIgnore`. Príkladom je `GalleryDimension.getWatermarkSaturation()`, ktorý pri nulovej hodnote číta nastavenie galérie.
