# Headless REST služby

Headless REST služby používají základní cestu `/rest/v1/headless/`. [Verzování veřejného REST API](../../custom-apps/spring/public-services.md#verzování-veřejného-rest-api)

Pokud zdrojová IP adresa nemá povolený přístup k danému kontroléru, služba vrátí HTTP `401`. Platí to i pro přihlášeného administrátora. Viz [nastavení přístupu k veřejným REST službám](../../custom-apps/spring/public-services.md).

Odpovědi jsou ve formátu JSON. Detail stránky podporuje také HTML. Následující příklad zobrazuje odpověď HTTP `404` při čtení neexistující stránky. Stejná pole dostanete i při chybě navigace, novinek nebo vyhledávání. [Chybové odpovědi veřejného REST API](../../custom-apps/spring/public-services.md#chybové-odpovědi-veřejného-rest-api)

```json
{
  "status": 404,
  "error": "Not Found",
  "code": "PAGE_NOT_FOUND",
  "message": "Page not found.",
  "correlationId": "302ff889-799a-424e-8caf-33a8d530f16c"
}
```

---

## Stránky

### GET `/rest/v1/headless/pages/by-path`

Vrátí obsah stránky podle její virtuální cesty.

Pro JSON i HTML platí stejná pravidla. Pokud má stránka vypnuto **Zobrazovat** nebo návštěvník nemá právo na její čtení, služba vrátí HTTP `404`. Přístup určují skupiny uživatelů nastavené na stránce. Pokud stránka nemá vlastní skupiny, použijí se skupiny její složky a při prázdném nastavení obou se použije `passwordProtectedAutoId`. Veřejná stránka skrytá z menu zůstává dostupná přes svou cestu.

Stránky v interních složkách jsou dostupné přes cestu pouze u `webpagesAvailableInInternalFolders=true`. Při `showOnlyActualPublishedDoc=true` služba vrátí `404` i před začátkem nebo po skončení publikování. Při vypnuté kontrole dat zůstává dostupná například archivní stránka se zapnutým **Zobrazovat**.

Zveřejněnou přihlašovací stránku může na aktuální doméně otevřít i nepřihlášený návštěvník. Vyberte ji v kartě **Přístup** složky v poli **Stránka s formulářem pro přihlášení**. Pokud pole necháte prázdné, použije se nastavení nejbližší nadřazené složky, která má přihlašovací stránku nastavenou. Ostatní stránky v chráněné sekci nadále vyžadují členství v přístupové skupině.

![](gallery.png)

**Parametry (query string):**

| Parametr | Povinný | Popis |
| --- | --- | --- |
| `path` | ano | Virtuální cesta stránky, například. `/o-nas` |
| `lng` | ne | Kód jazyku (např. `en`). Pokud není zadán, použije se výchozí jazyk domény. |
| `preview` | ne | `true` = náhled nezveřejněné verze (vyžaduje admin session) |

**Příklad volání:**

```bash
curl "https://cms.example.com/rest/v1/headless/pages/by-path?path=/o-nas"
```

**Odpověď:**

```json
{
  "docId": 42,
  "title": "O nás",
  "virtualPath": "/o-nas",
  "language": "sk",
  "body": "<h1>O nás</h1><p>Text stránky...</p>",
  "seo": {
    "metaTitle": "O nás – Firma s.r.o.",
    "metaDescription": "Krátky popis stránky pre vyhľadávače.",
    "metaKeywords": "firma, o nás",
    "canonicalUrl": "https://cms.example.com/o-nas",
    "robots": "index, follow"
  }
}
```

Pole `body` obsahuje kompletní HTML tělo stránky včetně všech WebJET komponent (news, formuláře, …) tak, jak by se zobrazilo v klasickém režimu. Frontend jej může vložit přímo do DOM nebo použít jen části.

S hlavičkou `Accept: text/html` dostane klient vykreslené HTML přímo v těle odpovědi. Platí to i pro náhled podle ID.

---

### GET `/rest/v1/headless/preview/pages/by-id`

Vrátí obsah stránky podle `docId` (ID dokumentu). Určeno pro CMS editor – náhled před uveřejněním.

Náhled podle ID i parametr `preview=true` při čtení podle cesty vyžadují přihlášení do administrace. Bez něj služba vrátí HTTP `403`. Administrátor může také zobrazit nezveřejněnou stránku aktuální domény. Při běžném požadavku podle cesty se i pro administrátora kontroluje stav zveřejnění.

Při `adminCheckUserGroups=true` oba náhledy kontrolují přístupové skupiny. Přednost má nastavení stránky, poté její složky a nakonec `passwordProtectedAutoId`. Pokud administrátor nemá právo stránku číst, služba vrátí HTTP `404`.

**Parametry:**

| Parametr | Povinný | Popis |
| --- | --- | --- |
| `docId` | ano | ID dokumentu |
| `lng` | ne | Kód jazyka |

---

## Navigace

### GET `/rest/v1/headless/navigation`

Vrátí strom složek pro aktuálního návštěvníka. Vynechá interní složky, složky skryté v menu a větve, ke kterým návštěvník nemá přístup. Má-li složku nastavenou hlavní stránku a návštěvník ji nemůže zobrazit, vynechá se celá složka is potomky. Složka bez nastavené hlavní stránky může ve stromu zůstat jako položka bez odkazu.

Při zadání `rootGroupId` se kontrolují i ​​nadřazené složky. Pokud je vybraná složka ve skryté nebo nepřístupné větvi, služba vrátí prázdné pole `[]`. Při neznámé nebo nepřístupné cestě `rootPath` se použije výchozí kořen domény a stejná pravidla viditelnosti.

**Parametry:**

| Parametr | Povinný | Popis |
| --- | --- | --- |
| `rootPath` | ne | Virtuální cesta kořenové skupiny. `/` |
| `rootGroupId` | ne | ID skupiny – alternativa k `rootPath` |
| `depth` | ne | Maximální hloubka (0 = neomezená, ve výchozím nastavení 0) |
| `lng` | ne | Kód jazyka |

**Příklad volání:**

```bash
curl "https://cms.example.com/rest/v1/headless/navigation?rootPath=/&depth=2"
```

**Odpověď:**

```json
[
  {
    "docId": 10,
    "title": "Domov",
    "virtualPath": "/",
    "language": "sk",
    "level": 0,
    "hasChildren": true,
    "children": [
      {
        "docId": 11,
        "title": "O nás",
        "virtualPath": "/o-nas",
        "level": 1,
        "hasChildren": false
      }
    ]
  }
]
```

---

## Novinky (News)

### POST `/rest/v1/headless/news`

Vrátí stránkovaný seznam novinek. Používá POST kvůli složitější vstupní struktuře.

![](news.png)

**Content-Type:** `application/json`

**Tělo požadavku (HeadlessNewsRequest):**

```json
{
  "groupIds": [24],
  "alsoSubGroups": false,
  "publishType": "new",
  "order": "date",
  "ascending": false,
  "paging": false,
  "pageSize": 10,
  "offset": 0,
  "perexNotRequired": false,
  "loadData": false,
  "checkDuplicity": false,
  "perexGroup": [],
  "perexGroupNot": []
}
```

| Pole | Typ | Popis |
| --- | --- | --- |
| `groupIds` | `number[]` | **Povinné.** Seznam ID skupin novinek |
| `alsoSubGroups` | `boolean` | Zahrnout také podskupiny (výchozí `false`) |
| `publishType` | `string` | Filtr publikování: `new` = aktuální, `old` = archiv (vypršeno), `all` = všechny, `next` = budoucí, `valid` = aktuální včetně data konce |
| `order` | `string` | Řazení: `date`, `title`, `priority`, `id` |
| `ascending` | `boolean` | `true` = vzestupně, `false` = sestupně |
| `paging` | `boolean` | Zapnout stránkování (výchozí `false`) |
| `pageSize` | `number` | Počet položek na stránku |
| `offset` | `number` | Posun (číslo záznamu od 0) |
| `perexNotRequired` | `boolean` | Zahrnout i novinky bez perexu |
| `loadData` | `boolean` | Načíst i plné HTML tělo novinky (`htmlData`) |
| `checkDuplicity` | `boolean` | Kontrola duplicity |
| `perexGroup` | `number[]` | Filtr podle skupin perexu (zahrnutí) |
| `perexGroupNot` | `number[]` | Filtr podle skupin perexu (vyloučení) |

**Odpověď:**

```json
{
  "items": [
    {
      "docId": 101,
      "title": "Nová novinka",
      "virtualPath": "/novinky/nova-novinka",
      "language": "sk",
      "perexImage": "/images/novinky/foto.jpg",
      "perexGroups": [1, 2],
      "htmlData": "Krátky perex text...",
      "publishStart": "2026-07-01T10:00:00",
      "groupId": 24,
      "available": true
    }
  ],
  "page": 1,
  "size": 10,
  "totalElements": 42,
  "totalPages": 5
}
```

Headless API pro novinky nyní povoluje načíst pouze adresáře nakonfigurované v proměnné `newsAdminGroupIds` a jejich podadresáře, čímž zabraňuje načítání novinek z nepovolených adresářů.

---

## Vyhledávání

### GET `/rest/v1/headless/actions/search`

Vyhledává v publikovaných stránkách se zapnutým vyhledáváním. Pro každou shodu platí stejná přístupová práva jako při čtení detailu stránky. Pokud stránka nemá vlastní skupiny uživatelů, rozhodují skupiny její složky. Pokud jsou obě nastavení prázdná, použije se `passwordProtectedAutoId`.

Počet `totalElements` az něj odvozený `totalPages` vycházejí z databázového vyhledávání před kontrolou práv složky. Pokud má strana deset shod a jedna patří do nepřístupné složky, v `items` dostanete devět položek. Pokud jsou nepřístupné všechny, `items` bude prázdné i na straně, po které následují další výsledky. Pro přechod na další stranu použijte `page` a `totalPages`. Při zapnutém `searchActionOptimize` může být celkový počet odhadnut.

Pokud frontend volá službu ze serveru, při vyhledávání přihlášeného návštěvníka pošlete i cookie jeho relace. Odpověď obsahuje hlavičku `Cache-Control: no-store`.

![](search.png)

**Parametry:**

| Parametr | Povinný | Popis |
| --- | --- | --- |
| `q` | ano | Hledaný výraz |
| `page` | ne | Číslo stránky (0-based, ve výchozím nastavení 0) |
| `size` | ne | Počet výsledků na stránku (výchozí 20, max. 100) |
| `scope` | ne | Omezení hledání (volitelné) |
| `lng` | ne | Kód jazyka |

**Příklad volání:**

```bash
curl "https://cms.example.com/rest/v1/headless/actions/search?q=produkt&page=0&size=20"
```

**Odpověď:**

```json
{
  "items": [
    {
      "docId": 55,
      "title": "Produkt XY",
      "virtualPath": "/produkty/produkt-xy",
      "language": "sk",
      "perex": "/images/news/produkt-xy.jpg",
      "snippet": "...text so zvýrazneným produktom..."
    }
  ],
  "page": 0,
  "size": 20,
  "totalElements": 1,
  "totalPages": 1
}
```

---

## Posílání cookies

Většina služeb vrací v odpovědi `Set-Cookie` hlavičku (např. session ID). Frontend musí tuto hlavičku posouvat prohlížeči, aby se zachoval stav session (přihlášení, jazykové nastavení, …).

![](gdpr-cookies.png)

Příklad v Astro (server-side):

```typescript
const result = await getPage('/o-nas', undefined, Astro.request);
const setCookie = result.headers.get('set-cookie');
if (setCookie) {
  Astro.response.headers.append('Set-Cookie', setCookie);
}
```

---

## TypeScript typy (lib/api.ts)

Ukázková Astro aplikace obsahuje hotový TypeScript klient v `docs/examples/headless-astro/src/lib/api.ts` se všemi typy a funkcemi pro každý endpoint. Můžete jej zkopírovat do svého projektu.
