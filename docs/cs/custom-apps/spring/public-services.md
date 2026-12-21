# Veřejné služby

Veřejné služby REST popsané na této stránce jsou ve výchozím nastavení zavřené i pro `127.0.0.1`. V části **Nastavení → Konfigurace** povolte pouze služby a zdrojové adresy, které vaše integrace potřebuje. Pokud například server `192.168.1.5` čte text webových stránek, ponechte globální seznam prázdný a nastavte `restAllowedIpAddresses-DocRestController=192.168.1.5`.

- `restAllowedIpAddresses` - ​​společný seznam pro všechny služby používající tuto kontrolu. Použije se, když konkrétní kontrolér nemá vlastní seznam. Ve výchozím nastavení je prázdný.
- `restAllowedIpAddresses-DocRestController` - ​​povolené IP adresy pro čtení celého objektu `DocDetails` přes `/rest/v1/documents`
- `restAllowedIpAddresses-PropertiesRestController` - ​​povolené IP adresy pro volání služby překladových klíčů
- `restAllowedIpAddresses-MarkdownSearchRestController` - ​​povolené IP adresy pro [vyhledávání v Markdown dokumentaci](../apps/rag/markdown-search.md)

Neprázdný seznam konkrétního kontroléru má přednost před globálním. Více položek oddělte čárkou. Samostatná hodnota `*` povoluje všechny adresy.

| Položka | Povolené adresy |
| --- | --- |
| `192.168.1.5` | Pouze tato adresa. Volání z `192.168.1.50` se zamítne. |
| `192.168.` | Všechny adresy začínající na `192.168.` |
| `192.168.1.` | Všechny adresy v síti `192.168.1.0/24` |

Starší částečné zápisy se nadále srovnávají jako textové prefixy. Například `192.168.1` zahrnuje také `192.168.10.8`. Při zadávání sítě IPv4 ukončete prefix tečkou. Úplnou IPv6 adresu zadejte ve tvaru, v jakém ji WebJET CMS zaznamená v auditu.

**Při aktualizaci** zkontrolujte integrace volající služby ze stejného serveru. Pokud dříve využívali výchozí povolení `127.0.0.1`, přidejte tuto adresu do nastavení příslušného kontroléru. Zkontrolujte také již uložená globální povolení včetně `*`, která platí i po aktualizaci.

Ve vlastní REST službě, která rozšiřuje třídu [RestController](../../../../src/main/java/sk/iway/iwcm/rest/RestController.java), zavolejte `isIpAddressAllowed(request)`. Název třídy určuje konfigurační klíč `restAllowedIpAddresses-<Controller>`.

## Verzování veřejného REST API

Veřejné REST služby jádra používají cestu `/rest/v1/`. Například požadavek `GET /rest/v1/documents/50124` načte stránku s ID `50124`. [Headless služby](../../frontend/headless/services.md) jsou dostupné pod `/rest/v1/headless/`.

Při zpětně kompatibilním rozšíření ponecháme službu ve stejné verzi. Pokud změna vyžaduje úpravu stávající integrace (například odstranění pole odpovědi), přidáme další verzi pod `/rest/v2/`. Integrace mohou během přechodu používat původní verzi. Před ukončením její podpory zveřejníme v seznamu změn termín ukončení a postup přechodu na novou verzi. Pevná oznamovací lhůta zatím není stanovena.

Pokud v reverzním proxy nebo v nastavení CORS používáte pravidla pro konkrétní adresy služeb, nastavte je pro služby pod `/rest/v1/`, které integrace používá.

## Chybové odpovědi veřejného REST API

Při chybě veřejné REST služby jádra obdrží klient odpověď ve formátu JSON. Stavový kód HTTP rozlišuje například chybný požadavek (`400`), nedostatečná oprávnění (`403`), nenalezený zdroj (`404`) a dočasnou nedostupnost služby (`503`).

| Pole | Význam |
| --- | --- |
| `status` | Stavový kód HTTP odpovědi. |
| `code` | Strojově čitelný kód chyby, podle kterého může integrace zvolit další postup. Například `PAGE_NOT_FOUND` označuje nenalezenou stránku a `VALIDATION_FAILED` neúspěšnou validaci. Při všeobecných chybách se používá název stavu, například `METHOD_NOT_ALLOWED`. |
| `message` | Stručný popis chyby pro klienta. |
| `correlationId` | Identifikátor požadavku (UUID) přidělený serverem. Stejnou hodnotu obsahuje hlavička `X-Correlation-ID`. |

Při hlášení chyby předejte správci hodnotu `correlationId`. V aplikačním logu WebJET CMS podle ní najde kód chyby a při výjimce i její text a výpis zásobníku. Tyto technické podrobnosti zůstávají v logu. Při požadavku `HEAD` získáte identifikátor z hlavičky odpovědi. [Příklad odpovědi při čtení stránky](../../frontend/headless/services.md)

Některé služby oznamují chybu i při HTTP `200`. Integrace ji rozpozná podle pole `code`.

| Kód u HTTP `200` | Význam |
| --- | --- |
| `VALIDATION_FAILED` | Vícekrokový formulář obsahuje neplatné údaje. V poli `fieldErrors` naleznete hlášení pro jednotlivá pole. |
| `ALREADY_VOTED` | Návštěvník už v anketě hlasoval. |
| `QUIZ_RATE_LIMITED` | Ochrana před opakovaným odesíláním zamítla odpovědi kvízu. |
| `PRICE_UNAVAILABLE` | Služba nedokázala vypočítat cenu rezervace. Pole `price` má hodnotu `-1`. |
| `INVALID_DATE` | Kalendář nedokázal přečíst datum v požadovaném rozsahu. Použijte formát `yyyy-MM-dd`. |

Ve vlastní veřejné službě pod `/rest/v1/` stačí vrátit chybový stav HTTP nebo vyvolat `ResponseStatusException`. Společný filtr sestaví odpověď a zapíše identifikátor do logu. Pokud klient potřebuje rozlišit konkrétní příčinu, například neplatné údaje formuláře, přes `PublicRestError.describe(...)` nastavte stálý kód a hlášení pro klienta. Zachycenou výjimku odevzdejte přes `PublicRestError.recordException(request, exception)`.

## Přístup k REST službám administrace

Externí systém může pomocí [API klíče](api-auth.md) volat kteroukoli existující REST službu administrace pod cestou `/admin/rest/`, ke které má příslušný účet přístup. Pro volání platí stejná oprávnění jako při práci v administraci. Seznam `restAllowedIpAddresses` pro veřejné služby proto není nutné rozšiřovat.

Pokud má například účet právo na aplikaci **Formuláře** a přístup ke konkrétnímu formuláři, může externí systém [načíst seznam odeslaných odpovědí](api-auth.md#čtení-odeslaných-formulářů).

## Text web stránky

Při čtení veřejné stránky přes službu `/rest/v1/documents` dostane volající z povolené IP adresy i bez přihlášení celý objekt `DocDetails` ve formátu JSON. Odpověď obsahuje také e-mail autora stránky (`authorEmail`) a hodnoty uživatelských polí `fieldA` až `fieldT`. U stránek chráněných skupinami uživatelů služba kontroluje i práva návštěvníka.

Před povolením služby zkontrolujte, co ve vašem projektu ukládáte do polí `fieldA` až `fieldT` a kdo smí tyto hodnoty i e-mail autora číst. Pokud data posíláte přímo do mobilní aplikace, uživatel je může získat z odpovědi i tehdy, když je aplikace na obrazovce nezobrazuje.

```java
    @RequestMapping(path="/rest/v1/documents/{param}/**", method=RequestMethod.GET)
```

Vstupním parametrem je **id** nebo **virtuální cesta** objektu, který chcete získat.

Příklady použití:

- `/rest/v1/documents/50124`
- `/rest/v1/documents/en/gallery/kitchen`
- `/rest/v1/documents/en/home-html`

## Vyhledávání v Markdown dokumentaci

Služba sémanticky vyhledává v nakonfigurovaných kořenech Markdown dokumentace. Vrací nalezené dokumenty s ukázkami textu a při zapnutém `ragAnswerAllowed` i odpověď AI sestavenou z přístupného obsahu.

Příklad volání koncového bodu typu `GET`:

```http
GET /rest/v1/rag/markdown/search?query=How%20to%20edit%20a%20page&language=en
```

Parametry:

- `query` - ​​povinná otázka nebo hledaný text.
- `language` - ​​povinný kód jazyka dokumentace, například `sk`, `cs` nebo `en`.
- `directory` - ​​volitelné omezení na adresář včetně podadresářů, například `/en/redactor/`. Jazyk v cestě musí odpovídat parametru `language`.

Odpověď je JSON s polem `results`. Každý výsledek obsahuje `title`, `url`, `sourcePath`, `snippet` a `score`. Odpověď AI je v poli `answer` ; pokud není dostupná, má hodnotu `null`.

I po povolení IP adresy se ve výchozím nastavení vyžaduje přihlášení; postačuje běžný uživatelský účet. Pro anonymní vyhledávání nastavte navíc `ragMarkdownSearchRequireLogin=false`. Nadále platí přístupová práva k souborům a omezení počtu požadavků.

Po IP kontrole služba ověří dostupnost sémantického vyhledávání. Pokud není dostupné, vrátí HTTP `503` bez dalšího zpracování požadavku, i když existují výsledky v cache.

Nastavení kořenů, indexování a úplný formát odpovědi naleznete v dokumentaci [Vyhledávání v Markdown dokumentaci](../apps/rag/markdown-search.md).

## Překladové klíče

Služba vrátí pouze překladové klíče, jejichž začátky jsou nastaveny v konfigurační proměnné `propertiesRestControllerAllowedKeysPrefixes` odděleny novým řádkem nebo čárkou. Ve výchozím nastavení je hodnota prázdná, před použitím je třeba nastavit prefix, nebo znak `*` pro povolení všech klíčů.

### Získání překladových textů

K získání překladových textů slouží koncový bod typu `GET` :

```java
    @RequestMapping(path="/rest/v1/properties/{lng}/{prefix:.+}", method=RequestMethod.GET)
```

Vstupními parametry jsou **jazyk** (např. `sk`, `en`), ve kterém budou přeloženy hodnoty klíče a samotný začátek/prefix překladových klíčů.

Příklady použití:

- `/rest/v1/properties/sk/components.abtesting`

Tento koncový bod vrátí seznam párů jako mapu `Map<String, String>`, kde každý pár se skládá z **klíče s prefixem** a jeho **hodnotou (překladem)**.

Příklad vrácených hodnot:

- `components.abtesting.dialog_title = AB testovanie`
- `components.abtesting.allowed = AB testovanie povolene`
- `components.abtesting.ratio = Pomer`
- `components.abtesting.variantName = Nazov varianty`
- `components.abtesting.example = Priklad`

### Získání překladů podle klíče

K získání překladů podle klíče s hodnotou ve formátu `Entry<String, String>` slouží následující koncový bod typu `GET` :

```java
    @RequestMapping(path="/rest/v1/property/{lng}/{key:.+}/**", method=RequestMethod.GET)
```

Vstupními parametry jsou **jazyk** (např. `sk`, `en`), ve kterém bude přeložena hodnota klíče a samotný **překladový klíč**. Pokud hodnota překladového klíče obsahuje proměnné `{0}, {1} ...` je možné je vyplnit dalšími proměnnými ze silnice (z koncového bodu).

#### Příklady požití a vrácených hodnot

Při zadání cesty `/rest/v1/property/sk/calendar.invitation.saveok-A` se vrátí hodnota překladového klíče `calendar.invitation.saveok-A` v českém (`sk`) jazyce jako `Dakujeme za akceptovanie schodzky.`.

**Složitý příklad**

Při zadání cesty jako `/rest/v1/property/sk/converter.number.invalidNumber/4/test` chceme získat překladový klíč `converter.number.invalidNumber` s hodnotou přeloženou do jazyka `sk`. Hodnota překladového klíče je `Hodnota ({1}) v poli {0} musi byt cislo`.

Zadané byly 2 volitelné parametry a to `4` a `test`. Protože parametr `4` byl první, nahradí parametr `{0}` a parametr `test` nahradí `{1}`.

Výsledná vrácená kombinace je `converter.number.invalidNumber` - ​​`Hodnota (test) v poli 4 musi byt cislo`.
