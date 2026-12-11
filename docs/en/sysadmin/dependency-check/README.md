# Checking library vulnerabilities

The WebJET CMS development team checks dependencies when preparing a new release. If a customer project adds its own libraries or changes their versions, also check the resulting WAR archive intended for deployment. You can include the check in the customer's CI/CD so that you can address the findings before deploying the given version. [WebJET CMS release procedure](../../developer/backend/security.md#check-library-vulnerabilities)

The OWASP Dependency-Check report documents the check of used libraries (SCA). If you also need to evaluate the security of your own source code before deployment, include [static source code security analysis (SAST)] in your project CI/CD (../../developer/backend/security.md#static-source-code-security-analysis-sast).

To check libraries in a WAR archive, install [OWASP Dependency-Check for the command line](https://dependency-check.github.io/DependencyCheck/dependency-check-cli/index.html).

You can then run the scan using the command:

```sh
dependency-check --project "Meno projektu" --suppression dependency-check-suppressions.xml --suppression dependency-check-suppressions-project.xml --scan build/libs/*.war
```

The parameters are set to:

- ```--project``` - ​​project name that will be displayed in the report.
- ```--suppression``` - ​​path to [files with exceptions](../../developer/backend/security.md#library-vulnerability-checking), typically this file is part of a git repository.
- ```--scan``` - ​​path to the file/directory to be analyzed.

The result is the file ```dependency-check-report.html``` in the current directory.

![](dependency-check-cli.png)
