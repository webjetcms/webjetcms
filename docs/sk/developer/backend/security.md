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

Zdrojový kód jadra WebJET CMS môžete na GitHube skontrolovať ručne pomocou akcie **CodeQL**. Analyzuje Javu a JavaScript/TypeScript vo vybranej vetve. Java sa analyzuje bez kompilácie, takže výsledok nezahŕňa triedy vytvorené až pri zostavení, napríklad implementácie generované cez MapStruct. Pri odoslaní zmien ani pri otvorení pull requestu sa táto akcia nespúšťa.

1. V repozitári otvorte **Actions → CodeQL → Run workflow**. Na spustenie potrebujete právo zápisu do repozitára. Tento workflow používa režim **Advanced setup**. Režim **Default setup** spúšťa aj automatické kontroly.
2. Na prvú kontrolu vyberte vetvu `main` a potvrďte **Run workflow**. V detaile behu uvidíte kontrolovaný commit a stav analýzy oboch jazykov.
3. Po dokončení oboch úloh otvorte **Security and quality → Code scanning**. Vyberte kontrolovanú vetvu. Pri každom náleze môžete skontrolovať závažnosť, dotknuté miesto v kóde a stav riešenia.

**Viditeľnosť výsledkov.** Zoznam nálezov v Code scanning vidia používatelia s oprávnením na bezpečnostné nálezy, štandardne od roly **Write**. História behov a ich logy sú vo verejnom repozitári verejne čitateľné. Akcia odosiela report SARIF priamo do Code scanning. Pri prvotnom vyhodnotení ponechajte diagnostické logovanie vypnuté a použite vetvu bez otvoreného pull requestu, pretože anotácie v pull requestoch sú viditeľné aj čitateľom repozitára. [Prístup k bezpečnostným nálezom](https://docs.github.com/en/organizations/managing-user-access-to-your-organizations-repositories/managing-repository-roles/repository-roles-for-an-organization#access-requirements-for-security-features)

Na lokálnu analýzu vo VS Code projekt odporúča rozšírenie `SonarSource.sonarlint-vscode`, ktoré je uvedené aj v konfigurácii vývojového kontajnera.

Ak zákazník vyžaduje SAST pred nasadením, zaraďte kontrolu do CI/CD zákazníckeho projektu. V GitHub Enterprise môžete použiť CodeQL na analýzu kódu v Jave a JavaScripte. Pre súkromný repozitár overte dostupnosť a aktiváciu GitHub Code Security. Ak zákazník používa iný schválený nástroj SAST, môžete ho spúšťať v tej istej pipeline. [Analýza kódu pomocou CodeQL](https://docs.github.com/en/code-security/concepts/code-scanning/codeql/codeql-code-scanning)

### Lokálna analýza CodeQL a otvorenie výsledkov vo VS Code

#### Požiadavky na macOS

- **Git** pripraví zoznam súborov na kontrolu. Ak vám chýba, nainštalujte Xcode Command Line Tools príkazom `xcode-select --install`. Bash, `tar` a `open` sú súčasťou macOS.
- **CodeQL CLI bundle pre macOS** obsahuje príkaz `codeql` aj pravidlá analýzy. Rozbaľte balík a pridajte priečinok so spustiteľným súborom `codeql` do `PATH`. Skript používa režim `--build-mode=none`, ktorý na Apple Silicon beží natívne. [Inštalácia CodeQL CLI](https://docs.github.com/en/code-security/how-tos/find-and-fix-code-vulnerabilities/scan-from-the-command-line/set-up-codeql-cli) · [Systémové požiadavky CodeQL](https://codeql.github.com/docs/codeql-overview/system-requirements/)
- **JDK 17** použite rovnako ako pri vývoji jadra WebJET CMS. Nastavte `JAVA_HOME` na adresár JDK a `$JAVA_HOME/bin` pridajte do `PATH`, aby CodeQL pri analýze Javy našiel príkaz `java`.
- **Node.js** potrebuje CodeQL na analýzu TypeScriptu. Použite projektovú verziu z `.nvmrc` (Node.js 22). Ak používate `nvm`, z koreňa repozitára spustite `nvm install` a `nvm use`.
- **Python 3** musí byť dostupný ako `python3`. Generátor HTML reportu používa štandardnú knižnicu Pythonu.

Dostupnosť nástrojov si overíte v tom istom termináli, z ktorého spustíte sken.

```sh
git --version
codeql version
java -version
"$JAVA_HOME/bin/javac" -version
node --version
python3 --version
```

#### Spustenie skenu

Z koreňa repozitára spustite skript.

```sh
./ant/codeql.sh
```

Skript skontroluje Javu a JavaScript/TypeScript v pracovnom strome vrátane vašich necommitnutých zmien a nových súborov, ktoré Git neignoruje. Po úspešnej analýze nahradí výsledky v `build/codeql/`, vypíše cestu k `build/codeql/report.html` a otvorí ho v predvolenom prehliadači. Výsledky zostávajú na vašom počítači a Git ich ignoruje.

Ak už máte report otvorený, spustite `./ant/codeql.sh --agent`. Skript neotvorí ďalšiu kartu. Po dokončení stačí obnoviť stránku. Ak máte otvorený starší report v podpriečinku s dátumom, raz prejdite na `build/codeql/report.html`.

Po preverení nálezu môžete priamo nad hlásený riadok vložiť samostatný komentár `// codeql[ID-pravidla] dôvod výnimky`. ID skopírujte z rozbaleného pravidla a vysvetlite, za akých podmienok je výnimka opodstatnená. Pri ďalšej analýze sa nález s vysvetlením zobrazí v zbalenej časti **Výnimky v zdrojovom kóde**. Do počtu aktívnych nálezov sa nezapočíta. V súbore SARIF zostane zachovaný a stav nálezu na GitHube sa nezmení.

Pre zobrazenie nálezov priamo v kóde otvorte vo VS Code priečinok repozitára a nainštalujte rozšírenie **SARIF Viewer**. Cez **File → Open File…** otvorte `java.sarif` alebo `javascript.sarif` z rovnakého priečinka ako HTML report. V paneli **SARIF Results** môžete výsledky filtrovať a kliknutím prejsť na príslušný riadok. [SARIF Viewer pre VS Code](https://marketplace.visualstudio.com/items?itemName=MS-SarifVSCode.sarif-viewer)

## Nebezpečný HTML kód

Ak máte na frontende pole, ktoré umožňuje HTML formátovanie, môže do neho byť vložený potencionálne nebezpečný kód. V datatabuľke sa jedná napr. o pole typu ```DataTableColumnType.QUILL```. Štandardne pri získaní JPA objektu z databázy sú HTML značky ako ```<, >``` konvertované na HTML entity typu ```&lt;, &gt;```. Zabezpečuje to trieda ```XssAttributeConverter``` ktorá má nastavený atribút ```@Converter(autoApply = true)```.

Ak potrebujete pracovať s HTML kódom je potrebné daný atribút anotovať:

- ```@jakarta.persistence.Convert(converter = AllowHtmlAttributeConverter.class)``` - povolí všetok HTML kód, odporúčame používať v minimálnej miere, respektíve iba v prípade keď HTML kód skutočne má obsahovať aj napr. JavaScript alebo iný potencionálne nebezpečný kód.
- ```@jakarta.persistence.Convert(converter = AllowSafeHtmlAttributeConverter.class)``` - povolí len základné HTML formátovanie podľa odporúčaní [OWASP](https://owasp.org/www-project-java-html-sanitizer/). Čistí hodnotu **pri načítaní cez JPA**, zápis do databázy nemení. Používa sa napríklad pre jednoduchý WYSIWYG editor typu ```DataTableColumnType.QUILL```.
- `@jakarta.persistence.Convert(converter = AllowSafeHtmlWithBlankTargetConverter.class)` - používa rovnaké pravidlá pri načítaní a na odkazoch povoľuje aj `target="_blank"`. K takýmto odkazom s povolenou adresou doplní `rel="noopener noreferrer"`. Používa sa pre názov poľa vo viackrokovom formulári (`FormItemEntity.label`).
- ```@jakarta.persistence.Convert(converter = AllowSafeHtmlAttributeConverterWithSave.class)``` - používa rovnakú HTML politiku pri **ukladaní aj načítaní**. Zachováva `null` a ochranu nevypína ani hodnota `jpaentity` v konfigurácii `xssHtmlAllowedFields`. Čistenie pri čítaní chráni aj staršie záznamy a hodnoty zapísané mimo JPA.

Polia `title` a `navbar` v `DocBasic` používajú `PageTitleAttributeConverter`. Ten pred čistením dekóduje starší zápis WebJET HTML `*|...|*` cez `Tools.convertToHtmlTags`. Ochrana je aj v `setter` a v staršom JDBC ukladaní cez `EditorDB`. `DocDetails` a `DocHistory` dedia anotácie z `DocBasic`.

## Vlastnosti v XML zálohách

Novú vlastnosť v triede registrovanej v `ExportXmlBeans` stačí sprístupniť verejným `getter` a `setter` s podporovaným dátovým typom. Platí to aj pre zdedené vlastnosti a `setter` generované cez Lombok. Pri pridaní `setter` skontrolujte, či ho možno bezpečne zavolať s hodnotou zo zálohy už pri jej načítaní.

- Ak vlastnosť nepatrí do XML zálohy, označte **setter** anotáciou `@java.beans.Transient`. Exportér ju vynechá a import zápis odmietne. Ak chcete hodnotu naďalej obnovovať zo starších záloh, dajte túto anotáciu iba na **getter**.
- Ak má vlastnosť zostať v exporte, ale import nesmie zavolať konkrétnu metódu, označte ju `@XmlImportIgnore`. Na `setter` zabráni zápisu. Na `getter` zabráni čítaniu predvolenej hodnoty, pričom hodnotu uvedenú v zálohe môže import naďalej nastaviť.

Anotáciu `@java.beans.Transient` zohľadňuje aj Jackson. Napríklad editor potrebuje zoznam CSS štýlov v JSON, preto má setter `DocEditorFields.styleComboList` aj `@JsonIgnore(false)`.

Import volá getter pri odkazoch na predvolené hodnoty v starších zálohách (`id`, `idref`). Takto vie prečítať primitívne hodnoty, ich obalové typy a jednoduché polia týchto typov alebo reťazcov. Getter, ktorý pritom pristupuje k databáze, súborom alebo konfigurácii, označte `@XmlImportIgnore`. Príkladom je `GalleryDimension.getWatermarkSaturation()`, ktorý pri nulovej hodnote číta nastavenie galérie.
