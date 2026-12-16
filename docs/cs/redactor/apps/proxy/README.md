# Proxy

Aplikace proxy umožňuje do stránky ve WebJETu vložit stránku nebo celou část z jiného web sídla. Podmínkou použití je to, aby při integraci celé části vzdáleného web sídla jej bylo možné identifikovat prefixem URL adresy.

## Nastavení stránky

Pokud nepoužíváte proxy k volání REST služeb, ale výstup vkládáte do vašeho webu je třeba vytvořit Web stránku na které má být vložena část přes aplikaci proxy. Vytvořte ji jako běžnou web stránku, která bude mít **prázdný text**. Pokud vkládáte celou část z jiného web sídla upravte virtuální cestu stránky tak, aby byl na konci znak ```*```. Takto bude stránku WebJET zobrazovat pro jakékoli URL začínající na danou adresu. Například ```/cobrand/poistenie/*```.

## Nastavení aplikace

Po vytvoření stránky je třeba nastavit parametry mapování adres. Přejděte do menu Aplikace/Proxy. Klepněte na ikonu pro přidání nového záznamu. Zadejte následující položky:

- Název - váš identifikační název proxy (libovolný text)
- Lokální URL adresa - adresa mapování na vašem web sídle, například ```/cobrand/poistenie/``` (bez koncové ```*```). Ve web stránkách vytvořte web stránku s takovou URL adresou, můžete použít znak `*` v URL adrese. `/cobrand/poistenie/*` pro vytvoření web stránky, která bude akceptovat všechna URL začínající na zadanou hodnotu.
- Vzdálený server - název serveru nebo IP adresa bez portu, cesty a přihlašovacích údajů, například `partner.example.com` nebo `192.168.1.10`. U typu `ProxyByHttpClient4` můžete také uvést protokol, například `https://partner.example.com`. U typu `ProxyBySocket` zadejte pouze název serveru nebo IP adresu.
- Vzdálená URL adresa - cesta začínající znakem `/`, například `/custom/index.php` nebo `/web/kalkulacka/`. Zadejte ji bez parametrů a fragmentu. Při mapování adresáře ukončete místní i vzdálenou cestu znakem `/`.
- Vzdálený port - číslo od `1` do `65535`. Pokud u typu `ProxyByHttpClient4` neuvedete protokol, pro port `443` se použije HTTPS a pro ostatní porty HTTP.
- Kódování znaků - kódování znaků vzdáleného serveru (např. ```windows-1250``` nebo ```utf-8```)
- Typ proxy - zvolte možnost `ProxyByHttpClient4`, starší verze `ProxyBySocket` nepodporuje všechny možnosti (např. autorizaci).
- Přípony vložené do stránky - seznam přípon, které budou vkládány do web stránky (např. ```.htm,.html,.php,.asp,.aspx,.jsp,.do,.action```), ostatní soubory (obrázky, PDF...) budou přímo poslány na výstup. Pokud proxy používáte pro volání REST služby zadejte prázdnou hodnotu, pro takto zadanou hodnotu se odpověď nikdy nebude vkládat do web stránky, odpověď se přepošle přímo na klienta.
- HTML kód oříznutí - začátek - pokud je potřeba přijatý HTML kód oříznout sem zadejte začátek oříznutí, například ```<body```
- Ponechat počáteční HTML kód ve výstupu - pokud chcete, aby zadaný začátek oříznutí byl ponechán ve výstupu zapněte tuto možnost. Např. pokud je začáteční kód oříznutí zadán jako `<div id="content` a tento kód potřebujete mít i ve výstupu.
- HTML kód oříznutí - začátek - konec HTML kódu pro oříznutí, například ```</body```
- Ponechat koncový HTML kód ve výstupu - podobně jako počáteční kód při zapnutí možnosti vloží do výstupu i zadaný koncový HTML kód.

Do pole **Lokální URL adresa** zadejte každé pravidlo na samostatný řádek. Prefix začněte znakem `/` a přesnou cestu uzavřete mezi znaky `^` a `Do pole **Lokální URL adresa** zadejte každé pravidlo na samostatný řádek. Prefix začněte znakem ` /` a přesnou cestu uzavřete mezi znaky `^` a .

- `/url-adresa/` - ​​použije se pro stránky začínající na uvedenou URL adresu, například. i pro `/url-adresa/25/`.
- `^/url-adresa/-  platí pouze pro cestu ` /url-adresa/`.
- `/url-adresa/-  platí pro cesty končící na ` /url-adresa/`, například `/nieco/ine/url-adresa/`. Můžete také zadat příponu souboru, například `.jsp- ` /url-adresa/-  platí pro cesty končící na `/url-adresa/`, například `/nieco/ine/url-adresa/`. Můžete také zadat příponu souboru, například .

## Kontrola mapování před aktualizací

V části **Aplikace → Proxy** zkontrolujte mapování typu `ProxyByHttpClient4` (i starší `ProxyByHttpClient`). Při ukládání WebJET kontroluje každý lokální prefix. Koncový lomítko `/` uveďte na obou cestách nebo jej na obou vynechejte. Aktualizace stávající záznamy automaticky nezmění.

- Při mapování adresáře použijte například `/local/` → `/remote/`. Požadavek na `/local/item` se odešle na `/remote/item`. Funguje také dvojice `/local` → `/remote`. Pravidlo `/shop` obslouží také `/shop/polozka`. Pro `/shop-help` WebJET pokračuje dalším pravidlem.
- Pokud máte pro `/local/` nastavenou cestu `/remote` nebo `/remote/report-`, požadavek na `/local/item` skončí chybou HTTP 400. Proxy již nepřipojuje název položky přímo k názvu vzdáleného souboru. Pokud potřebujete konkrétní soubor, zadejte přesnou shodu, například `^/local/item- Pokud máte pro ` /local/` nastavenou cestu `/remote` nebo `/remote/report-`, požadavek na `/local/item` skončí chybou HTTP 400. Proxy již nepřipojuje název položky přímo k názvu vzdáleného souboru. Pokud potřebujete konkrétní soubor, zadejte přesnou shodu, například  → `/remote/report-item`.
- Pravidla s přesnou shodou a shodou podle konce adresy (zakončená znakem `- Pravidla s přesnou shodou a shodou podle konce adresy (zakončená znakem ) směřují přímo na zadanou vzdálenou cestu. Kontrola koncového lomítka se na ně nevztahuje.

## Zabezpečení

U typu `ProxyByHttpClient4` může návštěvník přes mapování adresáře vybrat cestu v daném adresáři a odeslat parametry. Pokud například mapujete `/poistenie/` na `/web/kalkulacka/`, požadavek `/poistenie/auto/?rok=2025` se na nakonfigurovaném serveru zpracuje jako `/web/kalkulacka/auto/?rok=2025`. Chcete-li zpřístupnit jedinou stránku, použijte přesnou shodu, například `^/poistenie/U typu ` ProxyByHttpClient4` může návštěvník přes mapování adresáře vybrat cestu v daném adresáři a odeslat parametry. Pokud například mapujete `/poistenie/` na `/web/kalkulacka/`, požadavek `/poistenie/auto/?rok=2025` se na nakonfigurovaném serveru zpracuje jako `/web/kalkulacka/auto/?rok=2025`. Chcete-li zpřístupnit jedinou stránku, použijte přesnou shodu, například .

Přesměrování v rámci mapování WebJET přeloží na lokální adresu a předá jej prohlížeči. Pokud vzdálený server při přesměrování nastaví platnou cookie, WebJET dokončí přesměrování s touto cookie na serveru. Cookie platí pouze během vyřizování aktuálního požadavku. WebJET při každém kroku ověří protokol, server, port a cestu v mapování. Při nepovoleném cíli nebo po překročení deseti přesměrování vrátí chybu `502`. Neplatnou cestu v původním požadavku návštěvníka odmítne s chybou `400`.

V kartě zabezpečení je možné aktivovat autorizaci vůči vzdálenému serveru. Při volání REST služby se v HTTP hlavičce `AUTH_USER_CMS` posílá přihlašovací jméno aktuálně přihlášeného uživatele (je-li přihlášen).

Při způsobu autorizace Basic je třeba zadat jméno a heslo, pro autorizaci typu NTLM i Host a Doména.

Pokud potřebujete povolit jen některé HTTP metody, můžete jejich seznam oddělený čárkou zadat do pole Povolené HTTP metody. Pro jiné než povolené metody se vrátí HTTP stav `403`.

## Pokročilé možnosti

Pokud potřebujete ve výstupním HTML kódu ze vzdáleného serveru provést určité úpravy můžete použít připravenou komponentu ```proxy.jsp```. Nejprve si udělejte její kopii v adresáři
```/components/INSTALL_NAME/proxy/nazov_proxy/proxy.jsp```.
Komponentu vložte do pôvodnej stránky pomocou kódu:

```!INCLUDE(/components/INSTALL_NAME/proxy/nazov_proxy/proxy.jsp)!```

Následne môžete v komponente vykonať nahradenia HTML kódu, prípadne vykonať iné úpravy. Komponentu môžete použiť aj ak potrebujete do stránky okrem výstupu zo vzdialeného servera vkladať aj iné texty.