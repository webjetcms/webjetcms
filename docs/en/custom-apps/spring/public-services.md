# Public services

The public REST services described on this page are closed by default even for `127.0.0.1`. In **Settings → Configuration**, enable only the services and source addresses that your integration needs. For example, if the `192.168.1.5` server reads the text of web pages, leave the global list empty and set `restAllowedIpAddresses-DocRestController=192.168.1.5`.

- `restAllowedIpAddresses` - ​​common list for all services using this control. Used when a particular controller does not have its own list. By default, it is empty.
- `restAllowedIpAddresses-DocRestController` - ​​allowed IP addresses to read the entire object `DocDetails` through `/rest/v1/documents`
- `restAllowedIpAddresses-PropertiesRestController` - ​​allowed IP addresses for calling the translation key service
- `restAllowedIpAddresses-MarkdownSearchRestController` - ​​allowed IP addresses for [Markdown documentation search](../apps/rag/markdown-search.md)

A non-empty list of specific controllers takes precedence over the global list. Separate multiple entries with a comma. A single value of `*` allows all addresses.

| Item | Allowed addresses |
| --- | --- |
| `192.168.1.5` | Only this address. Calls from `192.168.1.50` will be rejected. |
| `192.168.` | All addresses starting with `192.168.` |
| `192.168.1.` | All addresses in the network `192.168.1.0/24` |

Older partial entries are still matched as text prefixes. For example, `192.168.1` also includes `192.168.10.8`. When specifying an IPv4 network, end the prefix with a period. Enter the full IPv6 address in the form in which WebJET CMS records it in the audit.

**When upgrading**, check integrations calling services from the same server. If they were previously using the default permission `127.0.0.1`, add this address to the appropriate controller settings. Also check any global permissions already saved, including `*`, which will still apply after the upgrade.

In your own REST service that extends the [RestController](../../../../src/main/java/sk/iway/iwcm/rest/RestController.java) class, call `isIpAddressAllowed(request)`. The class name is determined by the configuration key `restAllowedIpAddresses-<Controller>`.

## Public REST API versioning

Public core REST services use path `/rest/v1/`. For example, request `GET /rest/v1/documents/50124` will load page with ID `50124`. [Headless services](../../frontend/headless/services.md) are available under `/rest/v1/headless/`.

For a backward compatible extension, we will keep the service at the same version. If the change requires modifying an existing integration (for example, removing a response field), we will add another version under `/rest/v2/`. Integrations can use the original version during the transition. Before ending support for it, we will publish the end date and the transition process to the new version in the changelog. A fixed notification period has not yet been set.

If you use rules for specific service addresses in your reverse proxy or CORS setup, set them for the services under `/rest/v1/` that the integration uses.

## Public REST API error responses

When a public REST core service fails, the client receives a JSON response. The HTTP status code distinguishes, for example, a bad request (`400`), insufficient permissions (`403`), resource not found (`404`), and temporary service unavailability (`503`).

| Field | Meaning |
| --- | --- |
| `status` | HTTP response status code. |
| `code` | A machine-readable error code that the integration can use to decide what to do next. For example, `PAGE_NOT_FOUND` indicates a page not found, and `VALIDATION_FAILED` indicates a validation failure. For general errors, the status name is used, for example `METHOD_NOT_ALLOWED`. |
| `message` | A brief description of the error for the client. |
| `correlationId` | The request identifier (UUID) assigned by the server. The same value is contained in the `X-Correlation-ID` header. |

When reporting an error, pass the value `correlationId` to the administrator. In the WebJET CMS application log, it will find the error code and, in the case of an exception, its text and stack trace. These technical details remain in the log. When requesting `HEAD`, you will get the identifier from the response header. [Example of a response when reading a page](../../frontend/headless/services.md)

Some services also report an error with HTTP `200`. The integration recognizes it based on the `code` field.

| HTTP `200` code | Meaning |
| --- | --- |
| `VALIDATION_FAILED` | The multi-step form contains invalid data. You can find messages for individual fields in the `fieldErrors` field. |
| `ALREADY_VOTED` | The visitor has already voted in the poll. |
| `QUIZ_RATE_LIMITED` | Resubmission protection rejected the quiz answers. |
| `PRICE_UNAVAILABLE` | The service was unable to calculate the price of the reservation. The `price` field has the value `-1`. |
| `INVALID_DATE` | The calendar could not read a date in the requested range. Please use the `yyyy-MM-dd` format. |

In your own public service under `/rest/v1/`, just return an HTTP error status or call `ResponseStatusException`. The common filter will compile the response and write the identifier to the log. If the client needs to distinguish a specific cause, for example invalid form data, set a permanent code and message for the client via `PublicRestError.describe(...)`. Pass the caught exception via `PublicRestError.recordException(request, exception)`.

## Access to REST administration services

An external system can use the [API key](api-auth.md) to call any existing REST administration service under the path `/admin/rest/` to which the relevant account has access. The same permissions apply to the call as when working in the administration. Therefore, the list `restAllowedIpAddresses` for public services does not need to be expanded.

For example, if an account has permission to the **Forms** application and access to a specific form, the external system can [read the list of submitted responses](api-auth.md#read-submitted-forms).

## Website text

When reading a public page via the `/rest/v1/documents` service, the caller receives the entire `DocDetails` object in JSON format from an allowed IP address, even without logging in. The response also contains the page author's email (`authorEmail`) and the values ​​of the user fields `fieldA` to `fieldT`. For pages protected by user groups, the service also checks the visitor's rights.

Before enabling the service, check what you are storing in the fields `fieldA` to `fieldT` in your project and who is allowed to read these values ​​and the author's email. If you are sending data directly to the mobile application, the user can retrieve it from the response even if the application does not display it on the screen.

```java
    @RequestMapping(path="/rest/v1/documents/{param}/**", method=RequestMethod.GET)
```

The input parameter is the **id** or **virtual path** of the object you want to get.

Usage examples:

- `/rest/v1/documents/50124`
- `/rest/v1/documents/en/gallery/kitchen`
- `/rest/v1/documents/en/home-html`

## Searching in Markdown documentation

The service semantically searches the configured Markdown documentation roots. It returns found documents with text samples and, if `ragAnswerAllowed` is enabled, an AI response compiled from accessible content.

Example of calling an endpoint of type `GET`:

```http
GET /rest/v1/rag/markdown/search?query=How%20to%20edit%20a%20page&language=en
```

Parameters:

- `query` - ​​required question or search text.
- `language` - ​​mandatory documentation language code, for example `sk`, `cs` or `en`.
- `directory` - ​​optional restriction to the directory including subdirectories, for example `/en/redactor/`. The language in the path must match the `language` parameter.

The response is JSON with a field `results`. Each result contains `title`, `url`, `sourcePath`, `snippet`, and `score`. The AI ​​response is in the field `answer` ; if not available, it has the value `null`.

Even after allowing the IP address, a login is required by default; a regular user account is sufficient. For anonymous searches, set `ragMarkdownSearchRequireLogin=false` in addition. File access rights and request limits still apply.

After the IP check, the service verifies the availability of semantic search. If it is not available, it returns HTTP `503` without further processing the request, even if there are results in the cache.

For root settings, indexing, and the full response format, see the [Markdown Search Documentation](../apps/rag/markdown-search.md) documentation.

## Translation keys

The service will only return translation keys whose beginnings are set in the configuration variable `propertiesRestControllerAllowedKeysPrefixes` separated by a newline or comma. By default, the value is empty, before use it is necessary to set a prefix, or the character `*` to allow all keys.

### Obtaining translation texts

To obtain translation texts, an endpoint of type `GET` is used:

```java
    @RequestMapping(path="/rest/v1/properties/{lng}/{prefix:.+}", method=RequestMethod.GET)
```

The input parameters are the **language** (e.g. `sk`, `en`) in which the key values ​​will be translated and the very beginning/prefix of the translation keys.

Usage examples:

- `/rest/v1/properties/sk/components.abtesting`

This endpoint returns a list of pairs as a map of `Map<String, String>`, where each pair consists of a **key with a prefix** and its **value (translation)**.

Example of returned values:

- `components.abtesting.dialog_title = AB testovanie`
- `components.abtesting.allowed = AB testovanie povolene`
- `components.abtesting.ratio = Pomer`
- `components.abtesting.variantName = Nazov varianty`
- `components.abtesting.example = Priklad`

### Get translations by key

To get translations by key with value in the format `Entry<String, String>`, use the following endpoint of type `GET` :

```java
    @RequestMapping(path="/rest/v1/property/{lng}/{key:.+}/**", method=RequestMethod.GET)
```

The input parameters are the **language** (e.g. `sk`, `en`) in which the key value will be translated and the **translation key** itself. If the translation key value contains variables `{0}, {1} ...`, they can be filled with additional variables from the path (from the endpoint).

#### Usage and return values ​​examples

When entering the path `/rest/v1/property/sk/calendar.invitation.saveok-A`, the value of the translation key `calendar.invitation.saveok-A` in the Slovak (`sk`) language is returned as `Dakujeme za akceptovanie schodzky.`.

**A complicated example**

When entering a path as `/rest/v1/property/sk/converter.number.invalidNumber/4/test`, we want to get the translation key `converter.number.invalidNumber` with the value translated into the language `sk`. The value of the translation key is `Hodnota ({1}) v poli {0} musi byt cislo`.

Two optional parameters were specified, `4` and `test`. Since the parameter `4` was the first, it will replace the parameter `{0}` and the parameter `test` will replace the parameter `{1}`.

The resulting returned combination is `converter.number.invalidNumber` - ​​`Hodnota (test) v poli 4 musi byt cislo`.
