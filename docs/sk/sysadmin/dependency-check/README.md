# Kontrola zraniteľností knižníc

Vývojový tím WebJET CMS kontroluje závislosti pri príprave nového vydania. Ak zákaznícky projekt pridáva vlastné knižnice alebo mení ich verzie, skontrolujte aj výsledný WAR archív určený na nasadenie. Kontrolu môžete zaradiť do zákazníckej CI/CD, aby ste nálezy vedeli riešiť pred nasadením danej verzie. [Postup pri vydávaní WebJET CMS](../../developer/backend/security.md#kontrola-zraniteľností-v-knižniciach)

Report OWASP Dependency-Check dokladá kontrolu použitých knižníc (SCA). Ak potrebujete pred nasadením vyhodnotiť aj bezpečnosť vlastného zdrojového kódu, zaraďte do projektovej CI/CD [statickú bezpečnostnú analýzu zdrojového kódu (SAST)](../../developer/backend/security.md#statická-bezpečnostná-analýza-zdrojového-kódu-sast).

Na kontrolu knižníc vo WAR archíve nainštalujte [OWASP Dependency-Check pre príkazový riadok](https://dependency-check.github.io/DependencyCheck/dependency-check-cli/index.html).

Následne môžete spustiť kontrolu pomocou príkazu:

```sh
dependency-check --project "Meno projektu" --suppression dependency-check-suppressions.xml --suppression dependency-check-suppressions-project.xml --scan build/libs/*.war
```

parametrami sa nastavuje:

- ```--project``` - meno projektu, ktoré sa zobrazí v reporte.
- ```--suppression``` - cesta k [súborom s výnimkami](../../developer/backend/security.md#kontrola-zraniteľností-v-knižniciach), typicky je tento súbor súčasťou git repozitára.
- ```--scan``` - cesta k súboru/adresáru, ktorý sa má analyzovať.

Výsledkom je súbor ```dependency-check-report.html``` v aktuálnom adresári.

![](dependency-check-cli.png)
