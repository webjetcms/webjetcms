# API autorizace

Externí systém může přes API klíč volat stejné REST služby pod `/admin/rest/`, jaké používá administrace WebJET CMS. Může například pracovat s webovými stránkami a složkami, [skládat stránky z bloků Page Buildera](../../frontend/page-builder/blocks.md#tvorba-stránky-z-bloků-přes-rest-api) nebo číst odeslané formuláře bez úprav zdrojového kódu CMS. Každé volání se provede s oprávněními účtu, jemuž patří klíč. Při přihlášení API klíčem se CSRF token nevyžaduje.

Přihlášení API klíčem je ve výchozím nastavení povoleno. Řídí jej hodnota `api-token` v [konfigurační proměnné `springSecurityAllowedAuths`](../../sysadmin/pentests/README.md#konfigurace).

API klíč lze použít pouze pro účet, pro který se při přihlášení nevyžaduje [dvoustupňové ověřování](../../redactor/admin/logon.md#dvoustupňové-ověřování). Po zapnutí ověřování přestane fungovat i již vydaný klíč.

## Nastavení klíče

API klíč je přiřazen k reálnému uživatelskému účtu. V editaci uživatele v kartě Osobní údaje zadejte klíč do pole API klíč. Doporučujeme zadat znak ```*``` pro vygenerování náhodného API klíče. Po vygenerování se v notifikaci zobrazí klíč a také hodnota, která se zadává do HTTP hlavičky.

![](api-key-notification.png)

## Zasílání klíče

Zadaný API klíč se odesílá v HTTP hlavičce ```x-auth-token``` (jméno hlavičky lze změnit v konf. proměnné ```logonTokenHeaderName```) ve formátu ```base64(login:token)```. Přesnou hodnotu vám zobrazí notifikace při vygenerování náhodného tokenu.

V příkladech obsahuje proměnná prostředí `WEBJET_AUTH_TOKEN` hodnotu záhlaví z oznámení.

```shell
# Zoznam webových stránok v priečinku 25
curl 'https://cms.example.com/admin/rest/web-pages/all?groupId=25' \
  --header "x-auth-token: ${WEBJET_AUTH_TOKEN}"

# Detail stránky s ID 4
curl 'https://cms.example.com/admin/rest/web-pages/4' \
  --header "x-auth-token: ${WEBJET_AUTH_TOKEN}"
```

## Čtení odeslaných formulářů

Ke čtení uložených odpovědí potřebuje účet s přístupem do administrace právo na aplikaci **Formuláře** (`cmp_form`) i přístup ke konkrétnímu formuláři. Platí stejná omezení na editovatelné stránky a složky jako v [seznamu formulářů](../../redactor/apps/form/README.md).

Následující požadavek načte první stranu odpovědí formuláře s názvem `kontakt`. Pole `content` obsahuje nejvýše 20 záznamů. Další stranu získáte zvýšením parametru `page` o jeden.

```shell
curl 'https://cms.example.com/admin/rest/forms-list/all?detail=true&formName=kontakt&page=0&size=20' \
  --header "x-auth-token: ${WEBJET_AUTH_TOKEN}"
```

Pokud má například CRM obdržet odpověď hned při dokončení vícekrokového formuláře, vývojář může pro daný formulář přidat [vlastního zpracovatele](../apps/multistep-forms/README.md#vlastní-zpracování-formuláře).

## Seznam všech REST služeb

Seznam všech REST služeb můžete získat při lokálním spuštění WebJETu na URL adrese ```/admin/swagger-ui/index.html``` (vyžaduje nastavení konf. proměnné ```swaggerEnabled``` na ```true```).

![](swagger.png)

## Technické informace

Autorizace je zabezpečena pomocí ```SpringSecurity``` filtru implementovaného ve třídě ```sk.iway.iwcm.system.spring.ApiTokenAuthFilter```. Filtr je inicializován v ```sk.iway.webjet.v9.V9SpringConfig.configureSecurity```. Technicky proběhne standardní přihlášení zadaného uživatele, následně po provedení HTTP požadavku je ```session``` invalidována.
