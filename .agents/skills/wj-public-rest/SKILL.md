---
name: wj-public-rest
description: Create or change a WebJET CMS public REST endpoint, choose its versioned URL, and implement or test its public error contract with PublicRestError.
---

# WebJET public REST services

## Choose the route from the caller

Trace the request from its client to the controller. A visitor submitting a form uses the public API. An editor reading the same form's statistics uses `/admin/rest/`, with a module permission, access to the selected form and the administration's CSRF support. An external integration acting as an administrator can use that admin endpoint with an API key. [REST access rules](../../../docs/sk/custom-apps/spring/rest-url.md) · [API key authentication](../../../docs/sk/custom-apps/spring/api-auth.md)

Map a new public service under `/rest/v1/<resource>`. Enforce its access rules before reading or changing data. For an IP-restricted integration, call `isIpAddressAllowed(request)` on WebJET's [RestController](../../../src/main/java/sk/iway/iwcm/rest/RestController.java). Check the module, domain and access to the requested resource as applicable.

Keep compatible additions in v1. For a breaking change, add `/rest/v2/` alongside v1. Announce the retirement date and migration steps in the changelog before ending support. When migrating an existing public service with an unversioned URL, keep that URL as a controller alias and list the canonical path first for OpenAPI. Use the versioned URL in callers, examples and documentation. [Public API versioning and error codes](../../../docs/sk/custom-apps/spring/public-services.md)

## Return errors through the public filter

Preserve the endpoint's HTTP status. For a standard HTTP error, return the status or throw `ResponseStatusException`. [PublicRestErrorFilter](../../../src/main/java/sk/iway/iwcm/rest/PublicRestErrorFilter.java) formats the JSON and logs the server-generated correlation ID.

When clients need a specific error code, use [PublicRestError](../../../src/main/java/sk/iway/iwcm/rest/PublicRestError.java) with a stable code and a short, client-safe message. This handler reports a missing page.

```java
PublicRestError.describe(request, new JSONObject(), 404, "PAGE_NOT_FOUND", "Page not found.");
return ResponseEntity.notFound().build();
```

If the handler catches an exception and turns it into a response, call `PublicRestError.recordException(request, ex)` so the log includes the cause. Keep exception text and stack traces in the log. Pass existing client-safe fields such as `fieldErrors` to `describe` when callers rely on them. For an established business error carried by HTTP 200, pass 200 to `describe` as well.

## Verify the HTTP contract

Exercise the controller through MockMvc with the public filter installed. Cover the success response, access rules and a representative error. Check the HTTP status, JSON `status`, `code` and `message`, and that `correlationId` matches `X-Correlation-ID`. For a caught exception, verify the client receives only the safe message and the log contains the cause under that ID. [Core filter tests](../../../src/test/java/sk/iway/iwcm/rest/PublicRestErrorFilterTest.java)
