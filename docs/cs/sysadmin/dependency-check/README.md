# Kontrola zranitelností knihoven

Vývojový tým WebJET CMS kontroluje závislosti při přípravě nového vydání. Pokud zákaznický projekt přidává vlastní knihovny nebo mění jejich verze, zkontrolujte také výsledný WAR archiv určený k nasazení. Kontrolu můžete zařadit do zákaznické CI/CD, abyste nálezy uměli řešit před nasazením dané verze. [Postup při vydávání WebJET CMS](../../developer/backend/security.md#kontrola-zranitelností-v-knihovnách)

Report OWASP Dependency-Check dokládá kontrolu použitých knihoven (SCA). Pokud potřebujete před nasazením vyhodnotit i bezpečnost vlastního zdrojového kódu, zařaďte do projektové CI/CD [statickou bezpečnostní analýzu zdrojového kódu (SAST)](../../developer/backend/security.md#statická-bezpečnostní-analýza-zdrojového-kódu-sast).

Pro kontrolu knihoven ve WAR archivu nainstalujte [OWASP Dependency-Check pro příkazovou řádku](https://dependency-check.github.io/DependencyCheck/dependency-check-cli/index.html).

Následně můžete spustit kontrolu pomocí příkazu:

```sh
dependency-check --project "Meno projektu" --suppression dependency-check-suppressions.xml --suppression dependency-check-suppressions-project.xml --scan build/libs/*.war
```

parametry se nastavuje:

- ```--project``` - ​​jméno projektu, které se zobrazí v reportu.
- ```--suppression``` - ​​cesta k [souborům s výjimkami](../../developer/backend/security.md#kontrola-zranitelností-v-knihovnách), typicky je tento soubor součástí git repozitáře.
- ```--scan``` - ​​cesta k souboru/adresáři, který se má analyzovat.

Výsledkem je soubor ```dependency-check-report.html``` v aktuálním adresáři.

![](dependency-check-cli.png)
