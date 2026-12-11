# Verejné služby

Verejné REST služby opísané na tejto stránke sú predvolene zatvorené aj pre `127.0.0.1`. V časti **Nastavenia → Konfigurácia** povoľte iba služby a zdrojové adresy, ktoré vaša integrácia potrebuje. Ak napríklad server `192.168.1.5` číta text webových stránok, ponechajte globálny zoznam prázdny a nastavte `restAllowedIpAddresses-DocRestController=192.168.1.5`.

- `restAllowedIpAddresses` - spoločný zoznam pre všetky služby používajúce túto kontrolu. Použije sa, keď konkrétny kontrolér nemá vlastný zoznam. Predvolene je prázdny.
- `restAllowedIpAddresses-DocRestController` - povolené IP adresy na čítanie celého objektu `DocDetails` cez `/rest/v1/documents`
- `restAllowedIpAddresses-PropertiesRestController` - povolené IP adresy pre volanie služby prekladových kľúčov
- `restAllowedIpAddresses-MarkdownSearchRestController` - povolené IP adresy pre [vyhľadávanie v Markdown dokumentácii](../apps/rag/markdown-search.md)

Neprázdny zoznam konkrétneho kontroléra má prednosť pred globálnym. Viac položiek oddeľte čiarkou. Samostatná hodnota `*` povoľuje všetky adresy.

| Položka | Povolené adresy |
| --- | --- |
| `192.168.1.5` | Iba táto adresa. Volanie z `192.168.1.50` sa zamietne. |
| `192.168.` | Všetky adresy začínajúce na `192.168.` |
| `192.168.1.` | Všetky adresy v sieti `192.168.1.0/24` |

Staršie čiastočné zápisy sa naďalej porovnávajú ako textové prefixy. Napríklad `192.168.1` zahŕňa aj `192.168.10.8`. Pri zadávaní siete IPv4 ukončite prefix bodkou. Úplnú IPv6 adresu zadajte v tvare, v akom ju WebJET CMS zaznamená v audite.

**Pri aktualizácii** skontrolujte integrácie volajúce služby z rovnakého servera. Ak využívali predtým predvolené povolenie `127.0.0.1`, pridajte túto adresu do nastavenia príslušného kontroléra. Skontrolujte aj už uložené globálne povolenia vrátane `*`, ktoré platia aj po aktualizácii.

Vo vlastnej REST službe, ktorá rozširuje triedu [RestController](../../../../src/main/java/sk/iway/iwcm/rest/RestController.java), zavolajte `isIpAddressAllowed(request)`. Názov triedy určuje konfiguračný kľúč `restAllowedIpAddresses-<Controller>`.

## Verzovanie verejného REST API

Od verzie WebJET CMS `2026.0-SNAPSHOT` používajte v nových integráciách verejné REST služby jadra pod cestou `/rest/v1/`. Napríklad `GET /rest/v1/documents/50124` aj pôvodné `GET /rest/documents/50124` načítajú tú istú stránku. Obe adresy volajú priamo tú istú metódu s rovnakými parametrami a kontrolou oprávnení. Pre [headless služby](../../frontend/headless/services.md) platí dvojica `/rest/v1/headless/` a pôvodná `/rest/headless/v1/`.

Pri spätne kompatibilnom rozšírení ponecháme službu v tej istej verzii. Ak zmena vyžaduje úpravu existujúcej integrácie (napríklad odstránenie poľa odpovede), pridáme ďalšiu verziu pod `/rest/v2/`. Integrácie môžu počas prechodu používať pôvodnú verziu. Pred ukončením jej podpory zverejníme v zozname zmien termín ukončenia a postup prechodu na novú verziu. Pevná oznamovacia lehota zatiaľ nie je stanovená.

Ak v reverznom proxy alebo v nastavení CORS používate pravidlá pre konkrétne adresy služieb, pri aktualizácii ich nastavte pre obe cesty.

## Chybové odpovede verejného REST API

Pri chybe verejnej REST služby jadra dostane klient odpoveď vo formáte JSON. Stavový kód HTTP rozlišuje napríklad chybnú požiadavku (`400`), nedostatočné oprávnenia (`403`), nenájdený zdroj (`404`) a dočasnú nedostupnosť služby (`503`).

| Pole | Význam |
| --- | --- |
| `status` | Stavový kód HTTP odpovede. |
| `code` | Strojovo čitateľný kód chyby, podľa ktorého môže integrácia zvoliť ďalší postup. Napríklad `PAGE_NOT_FOUND` označuje nenájdenú stránku a `VALIDATION_FAILED` neúspešnú validáciu. Pri všeobecných chybách sa používa názov stavu, napríklad `METHOD_NOT_ALLOWED`. |
| `message` | Stručný opis chyby pre klienta. |
| `correlationId` | Identifikátor požiadavky (UUID) pridelený serverom. Rovnakú hodnotu obsahuje hlavička `X-Correlation-ID`. |

Pri hlásení chyby odovzdajte správcovi hodnotu `correlationId`. V aplikačnom logu WebJET CMS podľa nej nájde kód chyby a pri výnimke aj jej text a výpis zásobníka. Tieto technické podrobnosti zostávajú v logu. Pri požiadavke `HEAD` získate identifikátor z hlavičky odpovede. [Príklad odpovede pri čítaní stránky](../../frontend/headless/services.md)

Niektoré služby oznamujú chybu aj pri HTTP `200`. Integrácia ju rozpozná podľa poľa `code`.

| Kód pri HTTP `200` | Význam |
| --- | --- |
| `VALIDATION_FAILED` | Viackrokový formulár obsahuje neplatné údaje. V poli `fieldErrors` nájdete hlásenia pre jednotlivé polia. |
| `ALREADY_VOTED` | Návštevník už v ankete hlasoval. |
| `QUIZ_RATE_LIMITED` | Ochrana pred opakovaným odosielaním zamietla odpovede kvízu. |
| `PRICE_UNAVAILABLE` | Služba nedokázala vypočítať cenu rezervácie. Pole `price` má hodnotu `-1`. |
| `INVALID_DATE` | Kalendár nedokázal prečítať dátum v požadovanom rozsahu. Použite formát `yyyy-MM-dd`. |

Vo vlastnej verejnej službe pod `/rest/v1/` stačí vrátiť chybový stav HTTP alebo vyvolať `ResponseStatusException`. Spoločný filter zostaví odpoveď a zapíše identifikátor do logu. Ak klient potrebuje rozlíšiť konkrétnu príčinu, napríklad neplatné údaje formulára, cez `PublicRestError.describe(...)` nastavte stály kód a hlásenie pre klienta. Zachytenú výnimku odovzdajte cez `PublicRestError.recordException(request, exception)`.

## Prístup k REST službám administrácie

Externý systém môže pomocou [API kľúča](api-auth.md) volať ktorúkoľvek existujúcu REST službu administrácie pod cestou `/admin/rest/`, ku ktorej má príslušný účet prístup. Pre volanie platia rovnaké oprávnenia ako pri práci v administrácii. Zoznam `restAllowedIpAddresses` pre verejné služby preto netreba rozširovať.

Ak má napríklad účet právo na aplikáciu **Formuláre** a prístup ku konkrétnemu formuláru, externý systém môže [načítať zoznam odoslaných odpovedí](api-auth.md#čítanie-odoslaných-formulárov).

## Text web stránky

Pri čítaní verejnej stránky cez službu `/rest/v1/documents` dostane volajúci z povolenej IP adresy aj bez prihlásenia celý objekt `DocDetails` vo formáte JSON. Odpoveď obsahuje aj e-mail autora stránky (`authorEmail`) a hodnoty používateľských polí `fieldA` až `fieldT`. Pri stránkach chránených skupinami používateľov služba kontroluje aj práva návštevníka.

Pred povolením služby skontrolujte, čo vo vašom projekte ukladáte do polí `fieldA` až `fieldT` a kto smie tieto hodnoty aj e-mail autora čítať. Ak údaje posielate priamo do mobilnej aplikácie, používateľ ich môže získať z odpovede aj vtedy, keď ich aplikácia na obrazovke nezobrazuje.

```java
    @RequestMapping(path={"/rest/v1/documents/{param}/**", "/rest/documents/{param}/**"}, method=RequestMethod.GET)
```

Vstupným parametrom je **id** alebo **virtuálna cesta** objektu, ktorý chcete získať.

Príklady použitia:

- `/rest/v1/documents/50124`
- `/rest/v1/documents/en/gallery/kitchen`
- `/rest/v1/documents/en/home-html`

## Vyhľadávanie v Markdown dokumentácii

Služba sémanticky vyhľadáva v nakonfigurovaných koreňoch Markdown dokumentácie. Vracia nájdené dokumenty s ukážkami textu a pri zapnutom `ragAnswerAllowed` aj odpoveď AI zostavenú z prístupného obsahu.

Príklad volania koncového bodu typu `GET`:

```http
GET /rest/v1/rag/markdown/search?query=How%20to%20edit%20a%20page&language=en
```

Parametre:

- `query` - povinná otázka alebo hľadaný text.
- `language` - povinný kód jazyka dokumentácie, napríklad `sk`, `cs` alebo `en`.
- `directory` - voliteľné obmedzenie na adresár vrátane podadresárov, napríklad `/en/redactor/`. Jazyk v ceste musí zodpovedať parametru `language`.

Odpoveď je JSON s poľom `results`. Každý výsledok obsahuje `title`, `url`, `sourcePath`, `snippet` a `score`. Odpoveď AI je v poli `answer`; ak nie je dostupná, má hodnotu `null`.

Aj po povolení IP adresy sa predvolene vyžaduje prihlásenie; postačuje bežný používateľský účet. Pre anonymné vyhľadávanie nastavte navyše `ragMarkdownSearchRequireLogin=false`. Naďalej platia prístupové práva k súborom a obmedzenie počtu požiadaviek.

Po IP kontrole služba overí dostupnosť sémantického vyhľadávania. Ak nie je dostupné, vráti HTTP `503` bez ďalšieho spracovania požiadavky, aj keď existujú výsledky v cache.

Nastavenie koreňov, indexovania a úplný formát odpovede nájdete v dokumentácii [Vyhľadávanie v Markdown dokumentácii](../apps/rag/markdown-search.md).

## Prekladové kľúče

Služba vráti len prekladové kľúče, ktorých začiatky sú nastavené v konfiguračnej premennej `propertiesRestControllerAllowedKeysPrefixes` oddelené novým riadkom alebo čiarkou. Predvolene je hodnota prázdna, pred použitím je potrebné nastaviť prefix, alebo znak `*` pre povolenie všetkých kľúčov.

### Získanie prekladových textov

Na získanie prekladových textov slúži koncový bod typu `GET` :

```java
    @RequestMapping(path={"/rest/v1/properties/{lng}/{prefix:.+}", "/rest/properties/{lng}/{prefix:.+}"}, method=RequestMethod.GET)
```

Vstupnými parametrami sú **jazyk** (napr. `sk`, `en`), v ktorom budú preložené hodnoty kľúča a samotný začiatok/prefix prekladových kľúčov.

Príklady použitia:

- `/rest/v1/properties/sk/components.abtesting`

Tento koncový bod vráti zoznam párov ako mapu `Map<String, String>`, kde každý pár pozostáva z **kľúča s prefixom** a jeho **hodnotou (prekladom)**.

Príklad vrátených hodnôt:

- `components.abtesting.dialog_title = AB testovanie`
- `components.abtesting.allowed = AB testovanie povolene`
- `components.abtesting.ratio = Pomer`
- `components.abtesting.variantName = Nazov varianty`
- `components.abtesting.example = Priklad`

### Získanie prekladov podľa kľúča

Na získanie prekladov podľa kľúča s hodnotou vo formáte `Entry<String, String>` slúži nasledujúci koncový bod typu `GET` :

```java
    @RequestMapping(path={"/rest/v1/property/{lng}/{key:.+}/**", "/rest/property/{lng}/{key:.+}/**"}, method=RequestMethod.GET)
```

Vstupnými parametrami sú **jazyk** (napr. `sk`, `en`), v ktorom bude preložená hodnota kľúča a samotný **prekladový kľúč**. Ak hodnota prekladového kľúča obsahuje premenné `{0}, {1} ...` je možné ich vyplniť ďalšími premennými z cesty (z koncového bodu).

#### Príklady požitia a vrátených hodnôt

Pri zadaní cesty `/rest/v1/property/sk/calendar.invitation.saveok-A` sa vráti hodnota prekladového kľúča `calendar.invitation.saveok-A` v slovenskom (`sk`) jazyku ako `Dakujeme za akceptovanie schodzky.`.

**Zložitý príklad**

Pri zadaní cesty ako `/rest/v1/property/sk/converter.number.invalidNumber/4/test` chceme získať prekladový kľúč `converter.number.invalidNumber` s hodnotou preloženou do jazyka `sk`. Hodnota prekladového kľúča je `Hodnota ({1}) v poli {0} musi byt cislo`.

Zadané boli 2 voliteľné parametre a to `4` a `test`. Keďže parameter `4` bol prvý, nahradí parameter `{0}` a parameter `test` nahradí `{1}`.

Výsledná vrátená kombinácia je `converter.number.invalidNumber` - `Hodnota (test) v poli 4 musi byt cislo`.
