# Proxies

The proxy application allows you to insert a page, or a whole section, from another website into a WebJET page. The condition for use is that when integrating the entire section of the remote website, it can be identified by the URL prefix.

## Page setup

If you are not using a proxy to call REST services, but you are embedding the output into your website, you need to create a Web page on which the part is to be embedded via the proxy application. Create it as a regular web page that will have **empty text**. If you are embedding the entire part from another website, edit the virtual path of the page so that the character ```*``` ends. This way, WebJET will display the page for any URL starting with the given address. For example ```/cobrand/poistenie/*```.

## Application settings

After creating the page, you need to set the address mapping parameters. Go to the Applications/Proxy menu. Click the icon to add a new record. Enter the following items:

- Name - your proxy identification name (any text)
- Local URL - the mapping address on your website, for example ```/cobrand/poistenie/``` (without the trailing ```*```). In websites, create a website with such a URL, you can use the `*` character in the URL, for example `/cobrand/poistenie/*` to create a website that will accept all URLs starting with the specified value.
- Remote server - server name or IP address without port, path and login details, for example `partner.example.com` or `192.168.1.10`. For type `ProxyByHttpClient4` you can also specify the protocol, for example `https://partner.example.com`. For type `ProxyBySocket` enter only the server name or IP address.
- Remote URL - a path starting with `/`, such as `/custom/index.php` or `/web/kalkulacka/`. Enter it without parameters and fragment. When mapping a directory, end both the local and remote paths with `/`.
- Remote port - a number from `1` to `65535`. If you do not specify a protocol for `ProxyByHttpClient4`, HTTPS will be used for port `443` and HTTP for the other ports.
- Character encoding - character encoding of the remote server (e.g. ```windows-1250``` or ```utf-8```)
- Proxy type - select option `ProxyByHttpClient4`, the older version `ProxyBySocket` does not support all options (e.g. authorization).
- Extensions inserted into the page - a list of extensions that will be inserted into the web page (e.g. ```.htm,.html,.php,.asp,.aspx,.jsp,.do,.action```), other files (images, PDF...) will be directly sent to the output. If you use a proxy to call the REST service, enter an empty value, for this value the response will never be inserted into the web page, the response will be forwarded directly to the client.
- HTML trim code - start - if the received HTML code needs to be trimmed, enter the start of the trim here, for example ```<body```
- Keep starting HTML code in output - if you want the specified start of the trim to be kept in the output, enable this option. For example, if the starting trim code is specified as `<div id="content` and you need to have this code in the output as well.
- HTML trim code - start - end HTML trim code, for example ```</body```
- Leave the end HTML code in the output - similar to the start code, when this option is enabled, the specified end HTML code will also be inserted into the output.

In the **Local URL** field, enter each rule on a separate line. Start the prefix with `/` and enclose the exact path between `^` and `In the **Local URL** field, enter each rule on a separate line. Start the prefix with ` /` and enclose the exact path between `^` and .

- `/url-adresa/` - ​​will be used for pages starting with the specified URL address, e.g. also for `/url-adresa/25/`.
- `^/url-adresa/-  only applies to path ` /url-adresa/`.
- `/url-adresa/-  applies to paths ending in ` /url-adresa/`, for example `/nieco/ine/url-adresa/`. You can also specify a file extension, for example `.jsp- ` /url-adresa/-  applies to paths ending in `/url-adresa/`, for example `/nieco/ine/url-adresa/`. You can also specify a file extension, for example .

## Check mappings before updating

In **Applications → Proxy**, check for mappings of type `ProxyByHttpClient4` (also older `ProxyByHttpClient`). WebJET checks each local prefix when saving. Include the trailing slash `/` on both paths or omit it on both. The update will not automatically change existing entries.

- When mapping a directory, use, for example, `/local/` → `/remote/`. A request for `/local/item` is sent to `/remote/item`. The pair `/local` → `/remote` also works. The rule `/shop` also serves `/shop/polozka`. For `/shop-help` WebJET continues with the next rule.
- If you have a path of `/remote` or `/remote/report-` set for `/local/`, a request for `/local/item` will result in an HTTP 400 error. The proxy no longer appends the item name directly to the remote file name. If you need a specific file, specify an exact match, for example `^/local/item- If you have a path of ` /remote` or `/remote/report-` set for `/local/`, a request for `/local/item` will result in an HTTP 400 error. The proxy no longer appends the item name directly to the remote file name. If you need a specific file, specify an exact match, for example  → `/remote/report-item`.
- Exact and trailing-address matching rules (ending with `- Exact and trailing-address matching rules (ending with ) go directly to the specified remote path. They are not subject to trailing slash checking.

## Security

With type `ProxyByHttpClient4`, the visitor can select a path in that directory and send parameters via directory mapping. For example, if you map `/poistenie/` to `/web/kalkulacka/`, a request for `/poistenie/auto/?rok=2025` will be processed as `/web/kalkulacka/auto/?rok=2025` on the configured server. To access a single page, use an exact match, such as `^/poistenie/With type ` ProxyByHttpClient4`, the visitor can select a path in that directory and send parameters via directory mapping. For example, if you map `/poistenie/` to `/web/kalkulacka/`, a request for `/poistenie/auto/?rok=2025` will be processed as `/web/kalkulacka/auto/?rok=2025` on the configured server. To access a single page, use an exact match, such as .

Redirects within a mapping are translated by WebJET to a local address and passed to the browser. If the remote server sets a valid cookie during the redirect, WebJET completes the redirect with this cookie on the server. The cookie is valid only while the current request is being processed. At each step, WebJET verifies the protocol, server, port, and path in the mapping. If the destination is not allowed or if ten redirects are exceeded, it returns an error `502`. It rejects an invalid path in the visitor's original request with an error `400`.

In the security tab, you can activate authorization against a remote server. When calling a REST service, the login name of the currently logged in user (if logged in) is sent in the HTTP header `AUTH_USER_CMS`.

For the Basic authorization method, you need to enter a name and password, and for NTLM authorization, you need to enter a Host and Domain.

If you need to allow only some HTTP methods, you can enter a comma-separated list of them in the Allowed HTTP Methods field. For methods other than those allowed, an HTTP status of `403` will be returned.

## Advanced options

If you need to make some adjustments to the output HTML code from a remote server, you can use the ready-made component ```proxy.jsp```. First, make a copy of it in the directory
```/components/INSTALL_NAME/proxy/nazov_proxy/proxy.jsp```.
Komponentu vložte do pôvodnej stránky pomocou kódu:

```!INCLUDE(/components/INSTALL_NAME/proxy/nazov_proxy/proxy.jsp)!```

Následne môžete v komponente vykonať nahradenia HTML kódu, prípadne vykonať iné úpravy. Komponentu môžete použiť aj ak potrebujete do stránky okrem výstupu zo vzdialeného servera vkladať aj iné texty.