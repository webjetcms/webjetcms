# API autorizácia

Externý systém môže cez API kľúč volať rovnaké REST služby pod `/admin/rest/`, aké používa administrácia WebJET CMS. Môže napríklad pracovať s webovými stránkami a priečinkami, [skladať stránky z blokov Page Buildera](../../frontend/page-builder/blocks.md#tvorba-stránky-z-blokov-cez-rest-api) alebo čítať odoslané formuláre bez úprav zdrojového kódu CMS. Každé volanie sa vykoná s oprávneniami účtu, ktorému patrí kľúč. Pri prihlásení API kľúčom sa CSRF token nevyžaduje.

Prihlásenie API kľúčom je predvolene povolené. Riadi ho hodnota `api-token` v [konfiguračnej premennej `springSecurityAllowedAuths`](../../sysadmin/pentests/README.md#konfigurácia).

API kľúč možno použiť iba pre účet, pre ktorý sa pri prihlásení nevyžaduje [dvojstupňové overovanie](../../redactor/admin/logon.md#dvojstupňové-overovanie). Po zapnutí overovania prestane fungovať aj už vydaný kľúč.

## Nastavenie kľúča

API kľúč je priradený k reálnemu používateľskému kontu. V editácii používateľa v karte Osobné údaje zadajte kľúč do poľa API kľúč. Odporúčame zadať znak ```*``` pre vygenerovanie náhodného API kľúča. Po vygenerovaní sa v notifikácii zobrazí kľúč a aj hodnota, ktorá sa zadáva do HTTP hlavičky.

![](api-key-notification.png)

## Zasielanie kľúča

Zadaný API kľúč sa odosiela v HTTP hlavičke ```x-auth-token``` (meno hlavičky je možné zmeniť v konf. premennej ```logonTokenHeaderName```) vo formáte ```base64(login:token)```. Presnú hodnotu vám zobrazí notifikácia pri vygenerovaní náhodného tokenu.

V príkladoch obsahuje premenná prostredia `WEBJET_AUTH_TOKEN` hodnotu hlavičky z notifikácie.

```shell
# Zoznam webových stránok v priečinku 25
curl 'https://cms.example.com/admin/rest/web-pages/all?groupId=25' \
  --header "x-auth-token: ${WEBJET_AUTH_TOKEN}"

# Detail stránky s ID 4
curl 'https://cms.example.com/admin/rest/web-pages/4' \
  --header "x-auth-token: ${WEBJET_AUTH_TOKEN}"
```

## Čítanie odoslaných formulárov

Na čítanie uložených odpovedí potrebuje účet s prístupom do administrácie právo na aplikáciu **Formuláre** (`cmp_form`) aj prístup ku konkrétnemu formuláru. Platia rovnaké obmedzenia na editovateľné stránky a priečinky ako v [zozname formulárov](../../redactor/apps/form/README.md).

Nasledujúca požiadavka načíta prvú stranu odpovedí formulára s názvom `kontakt`. Pole `content` obsahuje najviac 20 záznamov. Ďalšiu stranu získate zvýšením parametra `page` o jeden.

```shell
curl 'https://cms.example.com/admin/rest/forms-list/all?detail=true&formName=kontakt&page=0&size=20' \
  --header "x-auth-token: ${WEBJET_AUTH_TOKEN}"
```

Ak má napríklad CRM dostať odpoveď hneď pri dokončení viackrokového formulára, vývojár môže pre daný formulár pridať [vlastného spracovateľa](../apps/multistep-forms/README.md#vlastné-spracovanie-formulára).

## Zoznam všetkých REST služieb

Zoznam všetkých REST služieb môžete získať pri lokálnom spustení WebJETu na URL adrese ```/admin/swagger-ui/index.html``` (vyžaduje nastavenie konf. premennej ```swaggerEnabled``` na ```true```).

![](swagger.png)

## Technické informácie

Autorizácia je zabezpečená pomocou ```SpringSecurity``` filtra implementovaného v triede ```sk.iway.iwcm.system.spring.ApiTokenAuthFilter```. Filter je inicializovaný v ```sk.iway.webjet.v9.V9SpringConfig.configureSecurity```. Technicky prebehne štandardné prihlásenie zadaného používateľa, následne po vykonaní HTTP požiadavky je ```session``` invalidovaná.
