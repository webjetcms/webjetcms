# WebJET CMS v projekte zo Spring Initializr

Ak chcete vyskúšať WebJET CMS v novom projekte, na [Spring Initializr](https://start.spring.io/) vyberte **Gradle – Groovy**, **Java 17** a **Jar**. Ukážku sme overili so Spring Boot `4.2.1`. Stačí základný projekt bez ďalších modulov. Ponechajte vygenerovanú triedu s anotáciou `@SpringBootApplication` aj jej metódu `main`.

Do bloku `dependencies` v súbore `build.gradle` pridajte jeden riadok.

```gradle
implementation 'com.webjetcms:webjetcms-spring-boot-starter:2026.0-boot-SNAPSHOT'
```

Starter načíta jadro, administráciu, komponenty, pomocné knižnice, vstavaný Tomcat a podporu JSP. Konfiguráciu WebJETu zaregistruje automaticky. V projekte nemusíte nastavovať `@ComponentScan`, kopírovať `web.xml` ani vytvárať vlastnú spúšťaciu triedu pre WebJET.

!> Starter je experimentálny. Uvedená vývojová verzia vyžaduje [lokálny repozitár](#lokálny-repozitár). Po vydaní stabilnej verzie oboch artefaktov do Maven Central bude stačiť použiť číslo vydanej verzie a ponechať pôvodné `mavenCentral()`.

## Lokálny repozitár

V zdrojovom projekte `webjetcms` pripravte [prostredie na zostavenie WebJETu](../developer/install/deployment.md) a spustite nasledujúci príkaz.

```sh
ant -f ant/build.xml starterRepository
```

Vznikne priečinok `build/starter-repository`. Ak sú projekty `webjetcms` a váš projekt zo Spring Initializr vedľa seba, do bloku `repositories` v novom projekte pridajte lokálny repozitár. Pri inom umiestnení upravte cestu.

```gradle
repositories {
    exclusiveContent {
        forRepository { maven { url = uri('../webjetcms/build/starter-repository') } }
        filter {
            includeModule 'com.webjetcms', 'webjetcms'
            includeModule 'com.webjetcms', 'webjetcms-spring-boot-starter'
        }
    }
    mavenCentral()
}
```

Lokálny repozitár sa použije len pre uvedené dva moduly. Po zmene zdrojových súborov WebJETu zopakujte príkaz `starterRepository`. Úloha `clean` v projekte `webjetcms` odstráni aj tento repozitár.

## Prvé spustenie

V projekte zo Spring Initializr spustite `./gradlew bootRun`. Vo Windows použite `gradlew.bat bootRun`. Otvorte [http://127.0.0.1:8080/](http://127.0.0.1:8080/). Bez konfigurácie databázy sa zobrazí úvodná stránka s pokynmi. Inštalátor a administrácia sú vypnuté.

### Nová databáza

1. Zastavte aplikáciu pomocou `Ctrl+C`. Pripravte prázdnu databázu podľa návodu na [zriadenie novej inštalácie](setup/README.md).
2. Nastavte premenné prostredia `WEBJET_SETUP_ENABLED=true` a `WEBJET_SETUP_TOKEN`. Použite náhodný jednorazový token s dĺžkou aspoň 16 znakov a najviac 72 bajtov v UTF-8. Token nevkladajte do repozitára ani do URL.
3. Znovu spustite `./gradlew bootRun`. Otvorte [inštalátor](http://127.0.0.1:8080/wjerrorpages/setup/setup), prihláste sa ako `setup` a ako heslo použite token. Zadajte údaje k prázdnej databáze a dokončite inštaláciu.
4. Zastavte aplikáciu, odstráňte **obe** premenné prostredia a spustite `./gradlew bootRun`. Otvorte [administráciu](http://127.0.0.1:8080/admin/). Pri slovenskej ukážkovej inštalácii nájdete úvodnú stránku na [/sk/](http://127.0.0.1:8080/sk/). Pred sprístupnením webu zmeňte predvolené heslo správcu.

Pri prvej inštalácii môže jadro pred spustením formulára oznámiť, že chýba `poolman.xml` a spojenie s databázou zlyhalo. V režime inštalácie skontrolujte, či nasleduje správa `WebJET setup is running`. Po dokončení inštalácie už musí byť databáza dostupná.

Ak na adrese `/` nemáte publikovanú stránku ani vlastný Spring MVC kontrolér, starter vás presmeruje na `/admin/`.

Vstavaný Tomcat používa ako koreň webu priečinok `.webjet` v pracovnom adresári aplikácie. Inštalátor uloží pripojenie do `.webjet/WEB-INF/classes/poolman.xml`. Základná šablóna sa vytvorí v `.webjet/templates/tmp_generic.jsp`, ak ešte neexistuje.

!> Priečinok obsahuje prihlasovacie údaje a súbory webu. Uchovávajte ho mimo správy verzií a zálohujte ho oddelene od databázy. Pri vytvorení predvoleného priečinka starter doplní `.gitignore`. Pri vlastnej ceste nastavte vylúčenie zo správy verzií sami.

### Existujúca databáza

Inštalátor nezapínajte. V `src/main/resources/application.properties` môžete nastaviť absolútnu cestu ku konfigurácii a vlastný zapisovateľný priečinok webu. Pri skúšaní použite kópiu databázy, pretože WebJET môže pri štarte vykonať databázové aktualizácie.

```properties
webjetDbname=/srv/webjet/config/poolman.xml
webjet.starter.document-root=/srv/webjet/web
webjet.starter.require-database=true
```

Ak je pripojenie nakonfigurované a zlyhá, štart sa ukončí chybou. Nastavenie `webjet.starter.require-database=true` ukončí štart aj pri chýbajúcej konfigurácii. Inštalátor sa nikdy nezapne len preto, že databáza nie je dostupná. Automatickú inicializáciu WebJETu vypnete cez `webjet.starter.enabled=false`.

## Rozsah podpory

- Server štandardne počúva na `127.0.0.1` aj po inštalácii. Vlastné nastavenie `server.address` má prednosť.
- Starter preberá konfiguráciu Spring Security, JPA a spracovanie webových požiadaviek. V aplikácii s vlastnými pravidlami prístupu alebo databázovou konfiguráciou overte ich vzájomné pôsobenie.
- Voľba **Jar** v generátore slúži na vytvorenie jednoduchého projektu na vývoj cez `bootRun` alebo z IDE. Spúšťanie celého CMS vrátane JSP z archívu vytvoreného cez `bootJar` nie je podporované.
- Na nasadenie WAR do externého Tomcatu, zostavenie verejnej časti bez administrácie a export PDF cez `PD4ML` použite [projekt basecms](versions.md#zmeny-pri-prechode-na-spring-boot). Ten zachováva aj pôvodný spôsob štartu a obnovy licencie. Knižnica `PD4ML` vyžaduje samostatný repozitár dodávateľa.

## Kontrola verzií závislostí

Spring Boot v klientskom projekte môže vybrať iné verzie knižníc. Pred nasadením porovnajte výstup `./gradlew dependencies --configuration runtimeClasspath` s [verziami použitými pri zostavení jadra](../developer/install/deployment.md#správa-verzií-java-závislostí), najmä pri knižniciach Jackson, Log4j a Tomcat.

V skúšobnom projekte so Spring Boot `4.2.1` a pluginom `io.spring.dependency-management` vo verzii `1.1.7` sa načítal Jackson `2.21.9` a `3.1.9`. Obe verzie sú nižšie ako minimá tohto zostavenia WebJETu. V súbore `build.gradle` za blokom `plugins` ich môžete zosúladiť s jadrom.

```gradle
ext['jackson-2-bom.version'] = '2.22.4'
ext['jackson-bom.version'] = '3.2.4'
```

Pri zmene verzie WebJETu alebo Spring Bootu porovnanie zopakujte. Ak už projekt používa novšie kompatibilné verzie, tieto nastavenia vynechajte.
