# Safety

## Checking for vulnerabilities in libraries

The project has an integrated tool [OWASP Dependency-Check](https://jeremylong.github.io/DependencyCheck/index.html), which can check for vulnerabilities in both Java and JavaScript libraries. You can run the vulnerability check with the command:

```sh
gradlew --info dependencyCheckAnalyze
```

which creates a report in HTML format to the file ```build/reports/dependency-check-report.html```. You can simply open this report in a web browser. We recommend performing the check before each ```release``` new version.

![](dependency-check.png)

The analysis may contain false positives. There are the following files where exceptions are set:

- ```/dependency-check-suppressions.xml``` - ​​the file contains exceptions for the standard WebJET CMS, never modify the file.
- ```dependency-check-suppressions-project.xml``` - ​​you can add exceptions for your project to the file. There is a button ```suppress``` directly in the report, which when clicked will display the XML code of the exception. Simply copy it into the file inside the ```suppressions``` tag.

The check can also be performed directly on the generated ```war``` archive using [cli version](../../sysadmin/dependency-check/README.md).

## Dangerous HTML code

If you have a field on your frontend that allows HTML formatting, potentially dangerous code can be inserted into it. In a datatable, for example, it is a field of type ```DataTableColumnType.QUILL```. By default, when retrieving a JPA object from the database, HTML tags like ```<, >``` are converted to HTML entities of type ```&lt;, &gt;```. This is ensured by the ```XssAttributeConverter``` class which has the ```@Converter(autoApply = true)``` attribute set.

If you need to work with HTML code, you need to annotate the attribute:

- ```@jakarta.persistence.Convert(converter = AllowHtmlAttributeConverter.class)``` - ​​allows all HTML code, we recommend using it minimally, or only in cases where the HTML code is actually supposed to contain, for example, JavaScript or other potentially dangerous code.
- ```@jakarta.persistence.Convert(converter = AllowSafeHtmlAttributeConverter.class)``` - ​​allows only basic HTML formatting according to [OWASP](https://owasp.org/www-project-java-html-sanitizer/) recommendations. It sanitizes the value **when loading via JPA**, does not change the database write. It is used, for example, for a simple WYSIWYG editor of the ```DataTableColumnType.QUILL``` type.
- ```@jakarta.persistence.Convert(converter = AllowSafeHtmlAttributeConverterWithSave.class)``` - ​​uses the same HTML policy on **save and load**. It preserves `null` and the protection is not disabled by the value `jpaentity` in the `xssHtmlAllowedFields` configuration. Read-only sanitization also protects older records and values ​​written outside of JPA.

The fields `title` and `navbar` in `DocBasic` use `PageTitleAttributeConverter`. This decodes the older WebJET HTML notation `*|...|*` via `Tools.convertToHtmlTags` before cleaning. The protection is also in `setter` and in the older JDBC storage via `EditorDB`. `DocDetails` and `DocHistory` inherit annotations from `DocBasic`.

## Properties in XML backups

A new property in a class registered in `ExportXmlBeans` simply exposes the public `getter` and `setter` with a supported data type. This also applies to inherited properties and `setter` generated via Lombok. When adding `setter`, check that it can be safely called with the value from the backup when it is loaded.

- If the property does not belong to the XML backup, mark the **setter** with the `@java.beans.Transient` annotation. The exporter will skip it and the import will reject the entry. If you want to continue restoring the value from older backups, put this annotation only on the **getter**.
- If the property should remain in the export, but the import must not call a specific method, mark it with `@XmlImportIgnore`. At `setter` it prevents writing. At `getter` it prevents reading the default value, while the value specified in the backup can still be set by the import.

The `@java.beans.Transient` annotation is also taken into account by Jackson. For example, an editor needs a list of CSS styles in JSON, so it has both a `DocEditorFields.styleComboList` and a `@JsonIgnore(false)` setter.

The import calls the getter when it references default values ​​in older backups (`id`, `idref`). This way it can read primitive values, their wrapper types, and simple arrays of these types or strings. The getter that accesses the database, files, or configuration is marked `@XmlImportIgnore`. An example is `GalleryDimension.getWatermarkSaturation()`, which reads the gallery settings when the value is zero.
