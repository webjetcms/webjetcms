# Proxy

Aplikácia proxy umožňuje do stránky vo WebJETe vložiť stránku, alebo celú časť z iného web sídla. Podmienkou použitia je to, aby pri integrácii celej časti vzdialeného web sídla ho bolo možné identifikovať prefixom URL adresy.

## Nastavenie stránky

Ak nepoužívate proxy na volanie REST služieb, ale výstup vkladáte do vášho webu je potrebné vytvoriť Web stránku na ktorej má byť vložená časť cez aplikáciu proxy. Vytvorte ju ako bežnú web stránku, ktorá bude mať **prázdny text**. Ak vkladáte celú časť z iného web sídla upravte virtuálnu cestu stránky tak, aby bol na konci znak ```*```. Takto bude stránku WebJET zobrazovať pre akékoľvek URL začínajúce na danú adresu. Napríklad ```/cobrand/poistenie/*```.

## Nastavenie aplikácie

Po vytvorení stránky je potrebné nastaviť parametre mapovania adries. Prejdite do menu Aplikácie/Proxy. Kliknite na ikonu pre pridanie nového záznamu. Zadajte nasledovné položky:

- Názov - váš identifikačný názov proxy (ľubovoľný text)
- Lokálna URL adresa - adresa mapovania na vašom web sídle, napríklad ```/cobrand/poistenie/``` (bez koncovej ```*```). Vo web stránkach vytvorte web stránku s takouto URL adresou, môžete použiť znak `*` v URL adrese, napr. `/cobrand/poistenie/*` pre vytvorenie web stránky, ktorá bude akceptovať všetky URL začínajúce na zadanú hodnotu.
- Vzdialený server - názov servera alebo IP adresa bez portu, cesty a prihlasovacích údajov, napríklad `partner.example.com` alebo `192.168.1.10`. Pri type `ProxyByHttpClient4` môžete uviesť aj protokol, napríklad `https://partner.example.com`. Pri type `ProxyBySocket` zadajte iba názov servera alebo IP adresu.
- Vzdialená URL adresa - cesta začínajúca znakom `/`, napríklad `/custom/index.php` alebo `/web/kalkulacka/`. Zadajte ju bez parametrov a fragmentu. Pri mapovaní adresára ukončite lokálnu aj vzdialenú cestu znakom `/`.
- Vzdialený port - číslo od `1` do `65535`. Ak pri type `ProxyByHttpClient4` neuvediete protokol, pre port `443` sa použije HTTPS a pre ostatné porty HTTP.
- Kódovanie znakov - kódovanie znakov vzdialeného servera (napr. ```windows-1250``` alebo ```utf-8```)
- Typ proxy - zvoľte možnosť `ProxyByHttpClient4`, staršia verzia `ProxyBySocket` nepodporuje všetky možnosti (napr. autorizáciu).
- Prípony vložené do stránky - zoznam prípon, ktoré budú vkladané do web stránky (napr. ```.htm,.html,.php,.asp,.aspx,.jsp,.do,.action```), ostatné súbory (obrázky, PDF...) budú priamo poslané na výstup. Ak proxy používate pre volanie REST služby zadajte prázdnu hodnotu, pre takto zadanú hodnotu sa odpoveď nikdy nebude vkladať do web stránky, odpoveď sa prepošle priamo na klienta.
- HTML kód orezania - začiatok - ak je potrebné prijatý HTML kód orezať sem zadajte začiatok orezania, napríklad ```<body```
- Ponechať začiatočný HTML kód vo výstupe - ak chcete, aby zadaný začiatok orezania bol ponechaný vo výstupe zapnite túto možnosť. Napr. ak začiatočný kód orezania je zadaný ako `<div id="content` a tento kód potrebujete mať aj vo výstupe.
- HTML kód orezania - začiatok - koniec HTML kódu pre orezanie, napríklad ```</body```
- Ponechať koncový HTML kód vo výstupe - podobne ako začiatočný kód pri zapnutí možnosti vloží do výstupu aj zadaný koncový HTML kód.

Do poľa **Lokálna URL adresa** zadajte každé pravidlo na samostatný riadok. Prefix začnite znakom `/` a presnú cestu uzavrite medzi znaky `^` a `$`.

- `/url-adresa/` - použije sa pre stránky začínajúce na uvedenú URL adresu, napr. aj pre `/url-adresa/25/`.
- `^/url-adresa/$` platí iba pre cestu `/url-adresa/`.
- `/url-adresa/$` platí pre cesty končiace na `/url-adresa/`, napríklad `/nieco/ine/url-adresa/`. Môžete zadať aj príponu súboru, napríklad `.jsp$`.

## Kontrola mapovaní pred aktualizáciou

V časti **Aplikácie → Proxy** skontrolujte mapovania typu `ProxyByHttpClient4` (aj staršie `ProxyByHttpClient`). Pri ukladaní WebJET kontroluje každý lokálny prefix. Koncovú lomku `/` uveďte na oboch cestách alebo ju na oboch vynechajte. Aktualizácia existujúce záznamy automaticky nezmení.

- Pri mapovaní adresára použite napríklad `/local/` → `/remote/`. Požiadavka na `/local/item` sa odošle na `/remote/item`. Funguje aj dvojica `/local` → `/remote`. Pravidlo `/shop` obslúži aj `/shop/polozka`. Pre `/shop-help` WebJET pokračuje ďalším pravidlom.
- Ak máte pre `/local/` nastavenú cestu `/remote` alebo `/remote/report-`, požiadavka na `/local/item` skončí chybou HTTP 400. Proxy už nepripája názov položky priamo k názvu vzdialeného súboru. Ak potrebujete konkrétny súbor, zadajte presnú zhodu, napríklad `^/local/item$` → `/remote/report-item`.
- Pravidlá s presnou zhodou a zhodou podľa konca adresy (zakončené znakom `$`) smerujú priamo na zadanú vzdialenú cestu. Kontrola koncovej lomky sa na ne nevzťahuje.

## Zabezpečenie

Pri type `ProxyByHttpClient4` môže návštevník cez mapovanie adresára vybrať cestu v danom adresári a odoslať parametre. Ak napríklad mapujete `/poistenie/` na `/web/kalkulacka/`, požiadavka `/poistenie/auto/?rok=2025` sa na nakonfigurovanom serveri spracuje ako `/web/kalkulacka/auto/?rok=2025`. Ak chcete sprístupniť jedinú stránku, použite presnú zhodu, napríklad `^/poistenie/$`.

Presmerovanie v rámci mapovania WebJET preloží na lokálnu adresu a odovzdá ho prehliadaču. Ak vzdialený server pri presmerovaní nastaví platnú cookie, WebJET dokončí presmerovanie s touto cookie na serveri. Cookie platí iba počas vybavovania aktuálnej požiadavky. WebJET pri každom kroku overí protokol, server, port a cestu v mapovaní. Pri nepovolenom cieli alebo po prekročení desiatich presmerovaní vráti chybu `502`. Neplatnú cestu v pôvodnej požiadavke návštevníka odmietne s chybou `400`.

Pri vkladaní výstupu cez `ProxyByHttpClient4` môže parameter `wjforward` vybrať iba JSP zo zoznamu `proxyAllowedForwardPaths`. Predvolená hodnota je `/components/search/ajax.jsp`. Zadajte presné cesty pod `/components/` bez parametrov, oddelené čiarkou. WebJET pre povolenú cestu automaticky vyhľadá zákaznícku a jazykovú verziu JSP. Pri inej hodnote sa výstup zobrazí na stránke WebJETu podľa mapovania proxy.

V karte zabezpečenie je možné aktivovať autorizáciu voči vzdialenému serveru. Pri volaní REST služby sa v HTTP hlavičke `AUTH_USER_CMS` posiela prihlasovacie meno aktuálne prihláseného používateľa (ak je prihlásený).

Pri spôsobe autorizácie Basic je potrebné zadať meno a heslo, pre autorizáciu typu NTLM aj Host a Doména.

Ak potrebujete povoliť len niektoré HTTP metódy môžete ich zoznam oddelený čiarkou zadať do poľa Povolené HTTP metódy. Pre iné ako povolené metódy sa vráti HTTP stav `403`.

## Pokročilé možnosti

Ak potrebujete vo výstupnom HTML kóde zo vzdialeného servera vykonať určité úpravy môžete použiť pripravenú komponentu ```proxy.jsp```. Najskôr si spravte jej kópiu v adresári
```/components/INSTALL_NAME/proxy/nazov_proxy/proxy.jsp```.
Komponentu vložte do pôvodnej stránky pomocou kódu:

```!INCLUDE(/components/INSTALL_NAME/proxy/nazov_proxy/proxy.jsp)!```

Následne môžete v komponente vykonať nahradenia HTML kódu, prípadne vykonať iné úpravy. Komponentu môžete použiť aj ak potrebujete do stránky okrem výstupu zo vzdialeného servera vkladať aj iné texty.