# Headless REST služby

Headless REST služby používajú základnú cestu `/rest/v1/headless/`. Existujúce integrácie môžu naďalej volať tie isté služby pod pôvodnou cestou `/rest/headless/v1/`. [Verzovanie verejného REST API](../../custom-apps/spring/public-services.md#verzovanie-verejného-rest-api)

Ak zdrojová IP adresa nemá povolený prístup k danému kontroléru, služba vráti HTTP `401`. Platí to aj pre prihláseného administrátora. Pozrite si [nastavenie prístupu k verejným REST službám](../../custom-apps/spring/public-services.md).

Odpovede sú vo formáte JSON. Detail stránky podporuje aj HTML. Nasledujúci príklad zobrazuje odpoveď HTTP `404` pri čítaní neexistujúcej stránky. Rovnaké polia dostanete aj pri chybe navigácie, noviniek alebo vyhľadávania. [Chybové odpovede verejného REST API](../../custom-apps/spring/public-services.md#chybové-odpovede-verejného-rest-api)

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

Vráti obsah stránky podľa jej virtuálnej cesty.

Pre JSON aj HTML platia rovnaké pravidlá. Ak má stránka vypnuté **Zobrazovať** alebo návštevník nemá právo na jej čítanie, služba vráti HTTP `404`. Prístup určujú skupiny používateľov nastavené na stránke. Ak stránka nemá vlastné skupiny, použijú sa skupiny jej priečinka a pri prázdnom nastavení oboch sa použije `passwordProtectedAutoId`. Verejná stránka skrytá z menu zostáva dostupná cez svoju cestu.

Stránky v interných priečinkoch sú dostupné cez cestu iba pri `webpagesAvailableInInternalFolders=true`. Pri `showOnlyActualPublishedDoc=true` služba vráti `404` aj pred začiatkom alebo po skončení publikovania. Pri vypnutej kontrole dátumov zostáva dostupná napríklad archívna stránka so zapnutým **Zobrazovať**.

Zverejnenú prihlasovaciu stránku môže na aktuálnej doméne otvoriť aj neprihlásený návštevník. Vyberte ju v karte **Prístup** priečinka v poli **Stránka s formulárom pre prihlásenie**. Ak pole necháte prázdne, použije sa nastavenie najbližšieho nadradeného priečinka, ktorý má prihlasovaciu stránku nastavenú. Ostatné stránky v chránenej sekcii naďalej vyžadujú členstvo v prístupovej skupine.

![](gallery.png)

**Parametre (query string):**

| Parameter | Povinný | Popis |
| --- | --- | --- |
| `path` | áno | Virtuálna cesta stránky, napr. `/o-nas` |
| `lng` | nie | Kód jazyka (napr. `en`). Ak nie je zadaný, použije sa predvolený jazyk domény. |
| `preview` | nie | `true` = náhľad neuverejnenej verzie (vyžaduje admin session) |

**Príklad volania:**

```bash
curl "https://cms.example.com/rest/v1/headless/pages/by-path?path=/o-nas"
```

**Odpoveď:**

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

Pole `body` obsahuje kompletné HTML telo stránky vrátane všetkých WebJET komponentov (news, formuláre, …) tak, ako by sa zobrazilo v klasickom režime. Frontend ho môže vložiť priamo do DOM alebo použiť len časti.

S hlavičkou `Accept: text/html` dostane klient vykreslené HTML priamo v tele odpovede. Platí to aj pre náhľad podľa ID.

---

### GET `/rest/v1/headless/preview/pages/by-id`

Vráti obsah stránky podľa `docId` (ID dokumentu). Určené pre CMS editor – náhľad pred uverejnením.

Náhľad podľa ID aj parameter `preview=true` pri čítaní podľa cesty vyžadujú prihlásenie do administrácie. Bez neho služba vráti HTTP `403`. Administrátor môže zobraziť aj nezverejnenú stránku aktuálnej domény. Pri bežnej požiadavke podľa cesty sa aj pre administrátora kontroluje stav zverejnenia.

Pri `adminCheckUserGroups=true` oba náhľady kontrolujú prístupové skupiny. Prednosť má nastavenie stránky, potom jej priečinka a nakoniec `passwordProtectedAutoId`. Ak administrátor nemá právo stránku čítať, služba vráti HTTP `404`.

**Parametre:**

| Parameter | Povinný | Popis |
| --- | --- | --- |
| `docId` | áno | ID dokumentu |
| `lng` | nie | Kód jazyka |

---

## Navigácia

### GET `/rest/v1/headless/navigation`

Vráti strom priečinkov pre aktuálneho návštevníka. Vynechá interné priečinky, priečinky skryté v menu a vetvy, ku ktorým návštevník nemá prístup. Ak má priečinok nastavenú hlavnú stránku a návštevník ju nemôže zobraziť, vynechá sa celý priečinok aj s potomkami. Priečinok bez nastavenej hlavnej stránky môže v strome zostať ako položka bez odkazu.

Pri zadaní `rootGroupId` sa kontrolujú aj nadradené priečinky. Ak je vybraný priečinok v skrytej alebo neprístupnej vetve, služba vráti prázdne pole `[]`. Pri neznámej alebo neprístupnej ceste `rootPath` sa použije predvolený koreň domény a rovnaké pravidlá viditeľnosti.

**Parametre:**

| Parameter | Povinný | Popis |
| --- | --- | --- |
| `rootPath` | nie | Virtuálna cesta koreňovej skupiny, napr. `/` |
| `rootGroupId` | nie | ID skupiny – alternatíva k `rootPath` |
| `depth` | nie | Maximálna hĺbka (0 = neobmedzená, predvolene 0) |
| `lng` | nie | Kód jazyka |

**Príklad volania:**

```bash
curl "https://cms.example.com/rest/v1/headless/navigation?rootPath=/&depth=2"
```

**Odpoveď:**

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

Vráti stránkovaný zoznam noviniek. Používa POST kvôli zložitejšej vstupnej štruktúre.

![](news.png)

**Content-Type:** `application/json`

**Telo požiadavky (HeadlessNewsRequest):**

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
| `groupIds` | `number[]` | **Povinné.** Zoznam ID skupín noviniek |
| `alsoSubGroups` | `boolean` | Zahrnúť aj podskupiny (predvolene `false`) |
| `publishType` | `string` | Filter publikovania: `new` = aktuálne, `old` = archív (vypršané), `all` = všetky, `next` = budúce, `valid` = aktuálne vrátane dátumu konca |
| `order` | `string` | Zoradenie: `date`, `title`, `priority`, `id` |
| `ascending` | `boolean` | `true` = vzostupne, `false` = zostupne |
| `paging` | `boolean` | Zapnúť stránkovanie (predvolene `false`) |
| `pageSize` | `number` | Počet položiek na stránku |
| `offset` | `number` | Posun (číslo záznamu od 0) |
| `perexNotRequired` | `boolean` | Zahrnúť aj novinky bez perexu |
| `loadData` | `boolean` | Načítať aj plné HTML telo novinky (`htmlData`) |
| `checkDuplicity` | `boolean` | Kontrola duplicity |
| `perexGroup` | `number[]` | Filter podľa skupín perexu (zahrnutie) |
| `perexGroupNot` | `number[]` | Filter podľa skupín perexu (vylúčenie) |

**Odpoveď:**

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

Headless API pre novinky teraz povoľuje načítať iba adresáre nakonfigurované v premennej `newsAdminGroupIds` a ich podadresáre, čím zabraňuje načítaniu noviniek z nepovolených adresárov.

---

## Vyhľadávanie

### GET `/rest/v1/headless/actions/search`

Vyhľadáva v publikovaných stránkach so zapnutým vyhľadávaním. Pre každú zhodu platia rovnaké prístupové práva ako pri čítaní detailu stránky. Ak stránka nemá vlastné skupiny používateľov, rozhodujú skupiny jej priečinka. Ak sú obe nastavenia prázdne, použije sa `passwordProtectedAutoId`.

Počet `totalElements` a z neho odvodený `totalPages` vychádzajú z databázového vyhľadávania pred kontrolou práv priečinka. Ak má strana desať zhôd a jedna patrí do neprístupného priečinka, v `items` dostanete deväť položiek. Ak sú neprístupné všetky, `items` bude prázdne aj na strane, po ktorej nasledujú ďalšie výsledky. Na prechod na ďalšiu stranu použite `page` a `totalPages`. Pri zapnutom `searchActionOptimize` môže byť celkový počet odhadnutý.

Ak frontend volá službu zo servera, pri vyhľadávaní prihláseného návštevníka pošlite aj cookie jeho relácie. Odpoveď obsahuje hlavičku `Cache-Control: no-store`.

![](search.png)

**Parametre:**

| Parameter | Povinný | Popis |
| --- | --- | --- |
| `q` | áno | Hľadaný výraz |
| `page` | nie | Číslo stránky (0-based, predvolene 0) |
| `size` | nie | Počet výsledkov na stránku (predvolene 20, max 100) |
| `scope` | nie | Obmedzenie hľadania (voliteľné) |
| `lng` | nie | Kód jazyka |

**Príklad volania:**

```bash
curl "https://cms.example.com/rest/v1/headless/actions/search?q=produkt&page=0&size=20"
```

**Odpoveď:**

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

## Posielanie cookies

Väčšina služieb vracia v odpovedi `Set-Cookie` hlavičku (napr. session ID). Frontend musí túto hlavičku posúvať prehliadaču, aby sa zachoval stav session (prihlásenie, jazykové nastavenie, …).

![](gdpr-cookies.png)

Príklad v Astro (server-side):

```typescript
const result = await getPage('/o-nas', undefined, Astro.request);
const setCookie = result.headers.get('set-cookie');
if (setCookie) {
  Astro.response.headers.append('Set-Cookie', setCookie);
}
```

---

## TypeScript typy (lib/api.ts)

Ukážková Astro aplikácia obsahuje hotový TypeScript klient v `docs/examples/headless-astro/src/lib/api.ts` so všetkými typmi a funkciami pre každý endpoint. Môžete ho skopírovať do svojho projektu.
