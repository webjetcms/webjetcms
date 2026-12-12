# Headless REST services

Headless REST services use the base path `/rest/v1/headless/`. [Public REST API Versioning](../../custom-apps/spring/public-services.md#public-rest-api-versioning)

If the source IP address is not allowed access to the given controller, the service returns HTTP `401`. This also applies to a logged in administrator. See [setting access to public REST services](../../custom-apps/spring/public-services.md).

Responses are in JSON format. Page Detail also supports HTML. The following example shows an HTTP response of `404` when reading a non-existent page. You will also receive the same fields when there is an error in navigation, news, or search. [Public REST API Error Responses](../../custom-apps/spring/public-services.md#public-rest-api-error-responses)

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

## Pages

### GET `/rest/v1/headless/pages/by-path`

Returns the content of the page according to its virtual path.

The same rules apply to both JSON and HTML. If the page has **View** disabled or the visitor does not have read permission, the service returns HTTP `404`. Access is determined by the user groups set on the page. If the page does not have its own groups, the groups of its folder are used, and if both are set to empty, `passwordProtectedAutoId` is used. A public page hidden from the menu remains accessible via its path.

Pages in internal folders are only accessible via the path with `webpagesAvailableInInternalFolders=true`. With `showOnlyActualPublishedDoc=true` the service returns `404` even before or after publishing has started. For example, an archive page with **Show** enabled remains accessible when date checking is disabled.

A published login page can be opened by an unlogged visitor on the current domain. Select it on the folder's **Access** tab in the **Login form page** field. If you leave the field blank, the setting of the nearest parent folder that has a login page set up will be used. Other pages in the protected section still require membership in the access group.

![](gallery.png)

**Parameters (query string):**

| Parameters | Mandatory | Description |
| --- | --- | --- |
| `path` | yes | Virtual path of the page, e.g. `/about-us` |
| `lng` | no | Language code (e.g. `en`). If not specified, the domain's default language will be used. |
| `preview` | no | `true` = preview unpublished version (requires admin session) |

**Example call:**

```bash
curl "https://cms.example.com/rest/v1/headless/pages/by-path?path=/o-nas"
```

**Answer:**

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

The `body` field contains the complete HTML body of the page, including all WebJET components (news, forms, …) as it would be displayed in classic mode. The frontend can insert it directly into the DOM or use only parts of it.

With the `Accept: text/html` header, the client receives the rendered HTML directly in the response body. This also applies to the preview by ID.

---

### GET `/rest/v1/headless/preview/pages/by-id`

Returns page content according to `docId` (document ID). Intended for CMS editor - preview before publishing.

Both the ID view and the `preview=true` parameter when reading by path require an administration login. Without it, the service returns HTTP `403`. The administrator can also view an unpublished page of the current domain. With a regular request by path, the publishing status is also checked for the administrator.

With `adminCheckUserGroups=true` both views check access groups. The page setting takes precedence, then its folder, and finally `passwordProtectedAutoId`. If the administrator does not have permission to read the page, the service returns HTTP `404`.

**Parameters:**

| Parameters | Mandatory | Description |
| --- | --- | --- |
| `docId` | yes | Document ID |
| `lng` | no | Language code |

---

## Navigation

### GET `/rest/v1/headless/navigation`

Returns the folder tree for the current visitor. It skips internal folders, folders hidden in menus, and branches that the visitor does not have access to. If a folder has a home page set and the visitor cannot view it, the entire folder and its children are skipped. A folder without a home page set can remain in the tree as an unlinked item.

When specifying `rootGroupId`, parent folders are also checked. If the selected folder is in a hidden or inaccessible branch, the service returns an empty field `[]`. For an unknown or inaccessible path `rootPath`, the default domain root and the same visibility rules are used.

**Parameters:**

| Parameters | Mandatory | Description |
| --- | --- | --- |
| `rootPath` | no | Virtual path of the root group, e.g. `/` |
| `rootGroupId` | no | Group ID - alternative to `rootPath` |
| `depth` | no | Maximum depth (0 = unlimited, default 0) |
| `lng` | no | Language code |

**Example call:**

```bash
curl "https://cms.example.com/rest/v1/headless/navigation?rootPath=/&depth=2"
```

**Answer:**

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

## News

### POST `/rest/v1/headless/news`

Returns a paginated list of news items. Uses POST for a more complex input structure.

![](news.png)

**Content-Type:** `application/json`

**Request body (HeadlessNewsRequest):**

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

| Field | Type | Description |
| --- | --- | --- |
| `groupIds` | `number[]` | **Required.** List of newsgroup IDs |
| `alsoSubGroups` | `boolean` | Include subgroups (default `false`) |
| `publishType` | `string` | Publishing filter: `new` = current, `old` = archive (expired), `all` = all, `next` = future, `valid` = current including end date |
| `order` | `string` | Sorting: `date`, `title`, `priority`, `id` |
| `ascending` | `boolean` | `true` = ascending, `false` = descending |
| `paging` | `boolean` | Enable pagination (default `false`) |
| `pageSize` | `number` | Number of items per page |
| `offset` | `number` | Offset (record number from 0) |
| `perexNotRequired` | `boolean` | Include news without perex |
| `loadData` | `boolean` | Load the full HTML body of the news (`htmlData`) |
| `checkDuplicity` | `boolean` | Duplicate check |
| `perexGroup` | `number[]` | Filter by peroxide groups (inclusion) |
| `perexGroupNot` | `number[]` | Filter by peroxide groups (exclusion) |

**Answer:**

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

The Headless News API now only allows loading of directories configured in the `newsAdminGroupIds` variable and their subdirectories, preventing loading of news from disallowed directories.

---

## Search

### GET `/rest/v1/headless/actions/search`

Searches published pages with search enabled. Each match has the same access rights as reading the page detail. If the page does not have its own user groups, its folder groups take precedence. If both settings are empty, `passwordProtectedAutoId` is used.

The number `totalElements` and the derived `totalPages` are from the database search before checking the folder permissions. If the page has ten matches and one is in an inaccessible folder, you will get nine entries in `items`. If all are inaccessible, `items` will also be empty on the page, followed by the next results. Use `page` and `totalPages` to move to the next page. With `searchActionOptimize` enabled, the total number can be estimated.

If the frontend calls a service from the server, when looking for a logged-in visitor, also send their session cookie. The response contains the `Cache-Control: no-store` header.

![](search.png)

**Parameters:**

| Parameters | Mandatory | Description |
| --- | --- | --- |
| `q` | yes | Search term |
| `page` | no | Page number (0-based, default 0) |
| `size` | no | Number of results per page (default 20, max 100) |
| `scope` | no | Search restriction (optional) |
| `lng` | no | Language code |

**Example call:**

```bash
curl "https://cms.example.com/rest/v1/headless/actions/search?q=produkt&page=0&size=20"
```

**Answer:**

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

## Sending cookies

Most services return a header (e.g. session ID) in the `Set-Cookie` response. The frontend must pass this header to the browser to maintain session state (login, language settings, ...).

![](gdpr-cookies.png)

Example in Astro (server-side):

```typescript
const result = await getPage('/o-nas', undefined, Astro.request);
const setCookie = result.headers.get('set-cookie');
if (setCookie) {
  Astro.response.headers.append('Set-Cookie', setCookie);
}
```

---

## TypeScript types (lib/api.ts)

The sample Astro application includes a ready-made TypeScript client in `docs/examples/headless-astro/src/lib/api.ts` with all types and functions for each endpoint. You can copy it into your project.
