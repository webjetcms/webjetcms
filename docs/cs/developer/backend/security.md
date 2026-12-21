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

Zdrojový kód jádra WebJET CMS můžete na GitHube zkontrolovat ručně pomocí akce **CodeQL**. Analyzuje Javu a JavaScript/TypeScript ve vybrané větvi. Java se analyzuje bez kompilace, takže výsledek nezahrnuje třídy vytvořené až při sestavení, například implementace generované přes MapStruct. Při odeslání změn ani při otevření pull requestu se tato akce nespouští.

1. V repozitáři otevřete **Actions → CodeQL → Run workflow**. Ke spuštění potřebujete právo zápisu do repozitáře. Tento workflow používá režim **Advanced setup**. Režim **Default setup** spouští i automatické kontroly.
2. Pro první kontrolu vyberte větev `main` a potvrďte **Run workflow**. V detailu běhu uvidíte kontrolovaný commit a stav analýzy obou jazyků.
3. Po dokončení obou úloh otevřete **Security and quality → Code scanning**. Vyberte kontrolovanou větev. Při každém nálezu můžete zkontrolovat závažnost, dotčené místo v kódu a stav řešení.

**Viditelnost výsledků.** Seznam nálezů v Code scanning vidí uživatelé s oprávněním k bezpečnostním nálezům, standardně od role **Write**. Historie běhů a jejich logy jsou ve veřejném repozitáři veřejně čitelné. Akce odesílá report SARIF přímo do Code scanning. Při prvotním vyhodnocení ponechte diagnostické logování vypnuté a použijte větev bez otevřeného pull requestu, protože anotace v pull requestech jsou viditelné i čtenářům repozitáře. [Přístup k bezpečnostním nálezům](https://docs.github.com/en/organizations/managing-user-access-to-your-organizations-repositories/managing-repository-roles/repository-roles-for-an-organization#access-requirements-for-security-features)

Pro lokální analýzu ve VS Code projekt doporučuje rozšíření `SonarSource.sonarlint-vscode`, které je uvedeno i v konfiguraci vývojového kontejneru.

Pokud zákazník vyžaduje SAST před nasazením, zařaďte kontrolu do CI/CD zákaznického projektu. V GitHub Enterprise můžete použít CodeQL k analýze kódu v Javě a JavaScriptu. Pro soukromý repozitář ověřte dostupnost a aktivaci GitHub Code Security. Pokud zákazník používá jiný schválený nástroj SAST, můžete jej spouštět ve stejné pipelině. [Analýza kódu pomocí CodeQL](https://docs.github.com/en/code-security/concepts/code-scanning/codeql/codeql-code-scanning)

### Lokální analýza CodeQL a otevření výsledků ve VS Code

#### Požadavky na macOS

- **Git** připraví seznam souborů ke kontrole. Pokud vám chybí, nainstalujte Xcode Command Line Tools příkazem `xcode-select --install`. Bash, `tar` a `open` jsou součástí macOS.
- **CodeQL CLI bundle pro macOS** obsahuje příkaz `codeql` i pravidla analýzy. Rozbalte balík a přidejte složku se spustitelným souborem `codeql` do `PATH`. Skript používá režim `--build-mode=none`, který na Apple Silicon běží nativní. [Instalace CodeQL CLI](https://docs.github.com/en/code-security/how-tos/find-and-fix-code-vulnerabilities/scan-from-the-command-line/set-up-codeql-cli) · [Systémové požadavky CodeQL](https://codeql.github.com/docs/codeql-overview/system-requirements/)
- **JDK 17** použijte stejně jako při vývoji jádra WebJET CMS. Nastavte `JAVA_HOME` na adresář JDK a `$JAVA_HOME/bin` přidejte do `PATH`, aby CodeQL při analýze Javy našel příkaz `java`.
- **Node.js** potřebuje CodeQL k analýze TypeScriptu. Použijte projektovou verzi z `.nvmrc` (Node.js 22). Pokud používáte `nvm`, z kořene repozitáře spusťte `nvm install` a `nvm use`.
- **Python 3** musí být dostupný jako `python3`. Generátor HTML reportu používá standardní knihovnu Pythonu.

Dostupnost nástrojů si ověříte ve stejném terminálu, ze kterého spustíte sken.

```sh
git --version
codeql version
java -version
"$JAVA_HOME/bin/javac" -version
node --version
python3 --version
```

#### Spuštění skenu

Spusťte skript z kořene repozitáře.

```sh
./ant/codeql.sh
```

Skript zkontroluje Javu a JavaScript/TypeScript v pracovním stromu včetně vašich necommitnutých změn a nových souborů, které Git neignoruje. Po úspěšné analýze nahradí výsledky v `build/codeql/`, vypíše cestu k `build/codeql/report.html` a otevře jej ve výchozím prohlížeči. Výsledky zůstávají na vašem počítači a Git je ignoruje.

Pokud již máte report otevřený, spusťte `./ant/codeql.sh --agent`. Skript neotevře další kartu. Po dokončení stačí obnovit stránku. Máte-li otevřený starší report v podsložce s datem, jednou přejděte na `build/codeql/report.html`.

Po prověření nálezu můžete přímo nad hlášený řádek vložit samostatný komentář `// codeql[ID-pravidla] dôvod výnimky`. ID zkopírujte z rozbaleného pravidla a vysvětlete, za jakých podmínek je výjimka opodstatněná. Při další analýze se nález s vysvětlením zobrazí ve sbalené části **Výjimky ve zdrojovém kódu**. Do počtu aktivních nálezů se nezapočítá. V souboru SARIF zůstane zachován a stav nálezu na GitHube se nezmění.

Pro zobrazení nálezů přímo v kódu otevřete ve VS Code složku repozitáře a nainstalujte rozšíření **SARIF Viewer**. Přes **File → Open File…** otevřete `java.sarif` nebo `javascript.sarif` ze stejné složky jako HTML report. V panelu **SARIF Results** můžete výsledky filtrovat a klepnutím přejít na příslušný řádek. [SARIF Viewer pro VS Code](https://marketplace.visualstudio.com/items?itemName=MS-SarifVSCode.sarif-viewer)

## Nebezpečný HTML kód

Pokud máte na frontendu pole, které umožňuje HTML formátování, může do něj být vložen potenciálně nebezpečný kód. V datatabulce se jedná např. o pole typu ```DataTableColumnType.QUILL```. Standardně při získání JPA objektu z databáze jsou HTML značky jako ```<, >``` konvertovány na HTML entity typu ```&lt;, &gt;```. Zajišťuje to třída ```XssAttributeConverter``` která má nastavený atribut ```@Converter(autoApply = true)```.

Pokud potřebujete pracovat s HTML kódem je třeba daný atribut anotovat:

- ```@jakarta.persistence.Convert(converter = AllowHtmlAttributeConverter.class)``` - ​​povolí veškerý HTML kód, doporučujeme používat v minimální míře, respektive pouze v případě, že HTML kód skutečně má obsahovat i např. JavaScript nebo jiný potenciálně nebezpečný kód.
- ```@jakarta.persistence.Convert(converter = AllowSafeHtmlAttributeConverter.class)``` - ​​povolí pouze základní HTML formátování podle doporučení [OWASP](https://owasp.org/www-project-java-html-sanitizer/). Čistí hodnotu **při načtení přes JPA**, zápis do databáze nemění. Používá se například pro jednoduchý WYSIWYG editor typu ```DataTableColumnType.QUILL```.
- ```@jakarta.persistence.Convert(converter = AllowSafeHtmlAttributeConverterWithSave.class)``` - ​​používá stejnou HTML politiku při **ukládání i načítání**. Zachovává `null` a ochranu nevypíná ani hodnota `jpaentity` v konfiguraci `xssHtmlAllowedFields`. Čištění při čtení chrání i starší záznamy a hodnoty zapsané mimo JPA.

Oba konvertory bezpečného HTML zachovají atribut `target` pouze na odkazech `<a>` a pouze s hodnotou `_blank`. Pokud má takový odkaz povolenou adresu `href`, OWASP automaticky doplní `rel="noopener noreferrer"`. Odkazem bez atributu `target` jej konvertory nepřidávají.

Pole `title` a `navbar` v `DocBasic` používají `PageTitleAttributeConverter`. Ten před čištěním dekóduje starší zápis WebJET HTML `*|...|*` přes `Tools.convertToHtmlTags`. Ochrana je iv `setter` a ve starším JDBC ukládání přes `EditorDB`. `DocDetails` a `DocHistory` dědí anotace z `DocBasic`.

## Vlastnosti v XML zálohách

Novou vlastnost ve třídě registrované v `ExportXmlBeans` stačí zpřístupnit veřejným `getter` a `setter` s podporovaným datovým typem. Platí to i pro zděděné vlastnosti a `setter` generované přes Lombok. Při přidání `setter` zkontrolujte, zda jej lze bezpečně zavolat s hodnotou ze zálohy již při jejím načtení.

- Pokud vlastnost nepatří do XML zálohy, označte **setter** anotací `@java.beans.Transient`. Exportér ji vynechá a import zápis odmítne. Chcete-li hodnotu nadále obnovovat ze starších záloh, dejte tuto anotaci pouze na **getter**.
- Pokud má vlastnost zůstat v exportu, ale import nesmí zavolat konkrétní metodu, označte ji `@XmlImportIgnore`. Na `setter` zabrání zápisu. Na `getter` zabrání čtení výchozí hodnoty, přičemž hodnotu uvedenou v záloze může import nadále nastavit.

Anotaci `@java.beans.Transient` zohledňuje i Jackson. Například editor potřebuje seznam CSS stylů v JSON, proto má setter `DocEditorFields.styleComboList` i `@JsonIgnore(false)`.

Import volá getter při odkazech na výchozí hodnoty ve starších zálohách (`id`, `idref`). Takto umí přečíst primitivní hodnoty, jejich obalové typy a jednoduchá pole těchto typů nebo řetězců. Getter, který přitom přistupuje k databázi, souborům nebo konfiguraci, označte `@XmlImportIgnore`. Příkladem je `GalleryDimension.getWatermarkSaturation()`, který při nulové hodnotě čte nastavení galerie.
