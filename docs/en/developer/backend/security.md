# Safety

## Checking for vulnerabilities in libraries

When preparing a new release of WebJET CMS, the development team manually runs the OWASP Dependency-Check. The tool searches for known vulnerabilities in the used Java and JavaScript libraries (dependency analysis, SCA). Normal automatic builds during development create `SNAPSHOT` versions and do not run this check. [OWASP Dependency-Check](https://owasp.org/projects/Dependency-Check)

The `ant/deploy.sh` release script runs the check after the WAR is built. You can also run it separately from the root of the repository.

```sh
./gradlew --rerun-tasks --info dependencyCheckAnalyze
```

The results can be found in the file `build/reports/dependency-check-report.html`. The team will assess whether the finding affects the way the library is used in WebJET CMS. Confirmed issues are fixed, for example, by updating the affected library. Examples of updates and justified exceptions are in the **Security** section of the 2026.40 release. [Changelog](../../CHANGELOG-2026.md)

![](dependency-check.png)

When logging an exception, provide a reason, such as incorrect assignment of a vulnerability to a library, unused affected function, or formal acceptance of residual risk.

- ```/dependency-check-suppressions.xml``` - ​​the file contains exceptions for the standard WebJET CMS, never modify the file.
- ```dependency-check-suppressions-project.xml``` - ​​you can add exceptions for your project to the file. There is a button ```suppress``` directly in the report, which when clicked will display the XML code of the exception. Simply copy it into the file inside the ```suppressions``` tag.

A customer project may contain additional libraries or use different versions. When deploying, you can include [check the resulting WAR archive](../../sysadmin/dependency-check/README.md) in the customer CI/CD.

### Automatic checks in the repository

Workflow `.github/workflows/gradle.yml` runs tests and in a separate task sends the dependency graph to GitHub for Dependabot alerts. The OWASP Dependency-Check report is generated when task `dependencyCheckAnalyze` is run separately.

## Static Source Code Security Analysis (SAST)

You can manually inspect the WebJET CMS core source code on GitHub using the **CodeQL** action. It parses Java and JavaScript/TypeScript in the selected branch. Java is parsed without compilation, so the result does not include classes created only at build time, such as implementations generated via MapStruct. This action is not triggered when committing changes or opening a pull request.

1. In the repository, open **Actions → CodeQL → Run workflow**. You need write access to the repository to run it. This workflow uses **Advanced setup** mode. **Default setup** mode also runs automatic checks.
2. For the first check, select branch `main` and confirm **Run workflow**. In the run details, you will see the checked commit and the analysis status of both languages.
3. After both tasks are completed, open **Security and quality → Code scanning**. Select the branch you are scanning. For each finding, you can check the severity, the affected location in the code, and the status of the solution.

**Result visibility.** The list of findings in Code scanning is visible to users with security findings permission, by default from the **Write** role. The run history and their logs are publicly readable in the public repository. The action sends the SARIF report directly to Code scanning. For initial evaluation, leave diagnostic logging disabled and use a branch without an open pull request, as annotations in pull requests are also visible to repository readers. [Access to security findings](https://docs.github.com/en/organizations/managing-user-access-to-your-organizations-repositories/managing-repository-roles/repository-roles-for-an-organization#access-requirements-for-security-features)

For local analysis in VS Code, the project recommends the `SonarSource.sonarlint-vscode` extension, which is also listed in the development container configuration.

If the customer requires SAST before deployment, include the check in the customer's CI/CD project. In GitHub Enterprise, you can use CodeQL to analyze Java and JavaScript code. For a private repository, verify that GitHub Code Security is available and enabled. If the customer uses another approved SAST tool, you can run it in the same pipeline. [Code Analysis with CodeQL](https://docs.github.com/en/code-security/concepts/code-scanning/codeql/codeql-code-scanning)

### Local CodeQL analysis and opening results in VS Code

#### macOS requirements

- **Git** will prepare a list of files for review. If you are missing it, install the Xcode Command Line Tools with the command `xcode-select --install`. Bash, `tar` and `open` are included with macOS.
- **CodeQL CLI bundle for macOS** includes the `codeql` command and analysis rules. Unpack the bundle and add the folder with the `codeql` executable to `PATH`. The script uses `--build-mode=none` mode, which runs natively on Apple Silicon. [Installing CodeQL CLI](https://docs.github.com/en/code-security/how-tos/find-and-fix-code-vulnerabilities/scan-from-the-command-line/set-up-codeql-cli) · [CodeQL System Requirements](https://codeql.github.com/docs/codeql-overview/system-requirements/)
- Use **JDK 17** as you did when developing the WebJET CMS core. Set `JAVA_HOME` to the JDK directory and add `$JAVA_HOME/bin` to `PATH` so that CodeQL finds the `java` command when parsing Java.
- **Node.js** needs CodeQL to parse TypeScript. Use the project version from `.nvmrc` (Node.js 22). If you are using `nvm`, run `nvm install` and `nvm use` from the root of the repository.
- **Python 3** must be available as `python3`. The HTML report generator uses the Python standard library.

You can check the availability of tools in the same terminal from which you run the scan.

```sh
git --version
codeql version
java -version
"$JAVA_HOME/bin/javac" -version
node --version
python3 --version
```

#### Starting a scan

Run the script from the root of the repository.

```sh
./ant/codeql.sh
```

The script will check for Java and JavaScript/TypeScript in your working tree, including your uncommitted changes and new files that Git does not ignore. After a successful analysis, it will replace the results in `build/codeql/`, print the path to `build/codeql/report.html`, and open it in your default browser. The results remain on your computer and are ignored by Git.

If you already have the report open, run `./ant/codeql.sh --agent`. The script will not open another tab. When finished, just refresh the page. If you have an older report open in a subfolder with a date, go to `build/codeql/report.html` once.

After reviewing the finding, you can insert a separate comment `// codeql[ID-pravidla] dôvod výnimky` directly above the reported line. Copy the ID from the expanded rule and explain under what conditions the exception is justified. During further analysis, the finding with the explanation will be displayed in the collapsed **Exceptions in source code** section. It will not be counted in the number of active findings. It will remain in the SARIF file and the status of the finding on GitHub will not change.

To view the findings directly in the code, open the repository folder in VS Code and install the **SARIF Viewer** extension. Open `java.sarif` or `javascript.sarif` from the same folder as the HTML report via **File → Open File…**. In the **SARIF Results** panel, you can filter the results and click to jump to the relevant row. [SARIF Viewer for VS Code](https://marketplace.visualstudio.com/items?itemName=MS-SarifVSCode.sarif-viewer)

## Dangerous HTML code

If you have a field on your frontend that allows HTML formatting, potentially dangerous code can be inserted into it. In a datatable, for example, it is a field of type ```DataTableColumnType.QUILL```. By default, when retrieving a JPA object from the database, HTML tags like ```<, >``` are converted to HTML entities of type ```&lt;, &gt;```. This is ensured by the ```XssAttributeConverter``` class which has the ```@Converter(autoApply = true)``` attribute set.

If you need to work with HTML code, you need to annotate the attribute:

- ```@jakarta.persistence.Convert(converter = AllowHtmlAttributeConverter.class)``` - ​​allows all HTML code, we recommend using it minimally, or only in cases where the HTML code is actually supposed to contain, for example, JavaScript or other potentially dangerous code.
- ```@jakarta.persistence.Convert(converter = AllowSafeHtmlAttributeConverter.class)``` - ​​allows only basic HTML formatting according to [OWASP](https://owasp.org/www-project-java-html-sanitizer/) recommendations. It sanitizes the value **when loading via JPA**, does not change the database write. It is used, for example, for a simple WYSIWYG editor of the ```DataTableColumnType.QUILL``` type.
- ```@jakarta.persistence.Convert(converter = AllowSafeHtmlAttributeConverterWithSave.class)``` - ​​uses the same HTML policy on **save and load**. It preserves `null` and the protection is not disabled by the value `jpaentity` in the `xssHtmlAllowedFields` configuration. Read-only sanitization also protects older records and values ​​written outside of JPA.

Both safe HTML converters will preserve the `target` attribute only on links with `<a>` and only with the value `_blank`. If such a link has an allowed address with `href`, OWASP will automatically add `rel="noopener noreferrer"`. The converters will not add it to links without the `target` attribute.

The fields `title` and `navbar` in `DocBasic` use `PageTitleAttributeConverter`. This decodes the older WebJET HTML notation `*|...|*` via `Tools.convertToHtmlTags` before cleaning. The protection is also in `setter` and in the older JDBC storage via `EditorDB`. `DocDetails` and `DocHistory` inherit annotations from `DocBasic`.

## Properties in XML backups

A new property in a class registered in `ExportXmlBeans` simply exposes the public `getter` and `setter` with a supported data type. This also applies to inherited properties and `setter` generated via Lombok. When adding `setter`, check that it can be safely called with the value from the backup when it is loaded.

- If the property does not belong to the XML backup, mark the **setter** with the `@java.beans.Transient` annotation. The exporter will skip it and the import will reject the entry. If you want to continue restoring the value from older backups, put this annotation only on the **getter**.
- If the property should remain in the export, but the import must not call a specific method, mark it with `@XmlImportIgnore`. At `setter` it prevents writing. At `getter` it prevents reading the default value, while the value specified in the backup can still be set by the import.

The `@java.beans.Transient` annotation is also taken into account by Jackson. For example, an editor needs a list of CSS styles in JSON, so it has both a `DocEditorFields.styleComboList` and a `@JsonIgnore(false)` setter.

The import calls the getter when it references default values ​​in older backups (`id`, `idref`). This way it can read primitive values, their wrapper types, and simple arrays of these types or strings. The getter that accesses the database, files, or configuration is marked `@XmlImportIgnore`. An example is `GalleryDimension.getWatermarkSaturation()`, which reads the gallery settings when the value is zero.
