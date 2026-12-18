# Základný opis použitých frameworkov

Spoluprácu administrácie, jadra a databázy opisuje [Architektúra WebJET CMS](../../install/architecture.md).

Použité technológie:

- [Spring REST + Spring DATA](spring.md)
- [thymeleaf.org](thymeleaf.md) - šablónovací systém napojený na Java backend
- ```rspack+node``` pre kompilovanie html/PUG/JS súborov
- datatables.net + [editor](https://editor.datatables.net) - základná práca a editácia tabuľkových dát, napojené na Spring cez DatatablesRestControllerV2 - príklad v [GalleryRestController.java](../../../../src/main/java/sk/iway/iwcm/components/gallery/GalleryRestController.java) a [gallery.pug](../../../../src/main/webapp/admin/v9/views/pages/apps/gallery.pug)
- [pugjs.org](pugjs.md) - ```preprocessor``` pre generovanie HTML kódu stránok
- [Web komponenty](web-components.md) - štandardné JavaScript komponenty používané v administrácii

Celý postup generovania web stránky v ```/admin/v9/``` je nasledovný:

```mermaid
graph TD;
    src/views/pages/app/gallery.pug-->rspack
    rspack-->dist/views/apps/gallery.html
    dist/views/apps/gallery.html-->Thymeleaf
    Thymeleaf-->ThymeleafAdminController.java/LayoutService.java
    ThymeleafAdminController.java/LayoutService.java-->prehliadac
```

je teda potrebné rozmýšľať čo sa v ktorom kroku deje.

## npm

Pre build JS/CSS súborov sa používa ```node```, základné príkazy:

- ```npm install``` - nainštaluje všetky potrebné moduly
- ```npm outdated``` - vypíše zoznam zastaralých modulov
- ```npm update MODUL``` - aktualizuje zadaný modul, pozor aktualizuje len ```minor``` verziu, ak meno modulu nezadáte, aktualizuje všetky moduly
- ```npm i MODUL@VERZIA``` - nainštaluje/aktualizuje modul do zadanej verzie
- ```npm audit``` - vypíše zoznam modulov obsahujúcich zraniteľnosť
- ```npm audit fix``` - aktualizuje moduly obsahujúce zraniteľnosť
- ```npm list --depth=0``` - vypíše zoznam nainštalovaných modulov, parametrom depth je možné určiť hĺbku vnorenia
- ```npm view MODUL version``` - vypíše aktuálnu najnovšiu verziu daného modulu

Ak potrebujete aktualizovať aj závislosti, môžete postupovať s využitím modulu [npm-check-updates](https://flaviocopes.com/update-npm-dependencies/):

```shell
//instalacia modulu
npm install -g npm-check-updates
//vypis verzii na aktualizaciu
ncu
//aktualizacia verzii v zavislostiach
ncu -u
//aktualizacia
npm install
```

## Udalosti

!>**Upozornenie:** v JavaScript kóde nie je možné využívať udalosť ```$(document).ready```, pretože najskôr musí byť inicializované úložisko prekladových kľúčov. Implementovali sme vlastnú funkciu ```window.domReady.add``` v knižnici [ready](../libraries/ready-extender.md), ktorá je vykonaná až po inicializácii úložiska prekladových kľúčov.

```javascript
window.domReady.add(function () {
    //vas kod
});

//nastavenie poradia na 10, cize typicky na koniec
window.domReady.add(function () {
    //vas kod
}, 10);
```

## Navigácia v administrácii

Pri kliknutí na odkaz na podporovanú administračnú obrazovku prehliadač zavolá jej bežnú URL metódou `GET` s hlavičkou `X-WebJET-Fragment: main`. Controller pripraví model a overí oprávnenia rovnako ako pri priamom otvorení stránky. Pre čiastočné načítanie vráti HTML element `main#main-content` s atribútom `data-wj-fragment="main"` a rovnomennou hlavičkou odpovede `X-WebJET-Fragment: main`. Pri priamom otvorení adresy alebo obnovení stránky dostane prehliadač celý dokument.

Pre [vlastnú aplikáciu](../../custom-apps/admin-menu-item/README.md#frontend) môžete tento režim zapnúť cez konfiguračnú premennú `adminFragmentRoutes`. Zadajte cesty k jednotlivým kompatibilným stránkam oddelené čiarkou, napríklad `/apps/contact/admin/,/apps/contact/admin/detail/`. Prázdna hodnota ponechá vlastné aplikácie pri štandardnom načítaní celej stránky. Do menu aj do obsahu vkladajte bežné odkazy s atribútom `href`, aby fungovali aj pri otvorení v novej karte.

Skript obrazovky sa vykoná pri každej návšteve. Premenné `let` a `const` umiestnite do `window.domReady.add(...)`. Pri opakovanej deklarácii na najvyššej úrovni klasického skriptu by prehliadač vyhlásil chybu `SyntaxError`. Nasledujúci príklad zobrazuje počet minút od poslednej obnovy zoznamu. Aplikácia po načítaní kontaktov vyvolá vlastnú udalosť `contacts:refreshed`. WebJET pri odchode zruší časovač aj poslucháč udalosti.

```javascript
window.domReady.add(function () {
    const status = document.querySelector('#minutes-since-refresh');
    let updated = Date.now();
    const showTime = () => {
        status.textContent = Math.floor((Date.now() - updated) / 60000);
    };
    WJ.adminPage.on(window, 'contacts:refreshed', () => {
        updated = Date.now();
        showTime();
    });
    WJ.adminPage.setInterval(showTime, 60000);
    showTime();
});
```

Pri načítaní dát použite `WJ.adminPage.fetch(url)`. Pre knižnicu s vlastnou metódou na uvoľnenie zdrojov zaregistrujte `WJ.adminPage.onDispose(() => widget.destroy())`. Ak staršia aplikácia vystavuje funkciu cez `window.editContact`, zaregistrujte jej názov cez `WJ.adminPage.ownGlobals("editContact")`, aby ju WebJET pri odchode uvoľnil. Pri overovaní aplikácie navštívte jej obrazovku dvakrát a skontrolujte, že každé uloženie alebo klávesová skratka spustí obsluhu iba raz.

## Rspack

Skladanie a kompilácia ```pug/js/css``` sa vykonáva pomocou [Rspack](https://rspack.dev/) (cez `npm` skripty v `admin/v9/package.json`).

Najčastejšie používané príkazy:

- ```npm run dev``` - vývojový build cez `rspack.config.dev.js`
- ```npm run watch``` - vývojový build vo `watch` režime + automatické obnovenie stránky po zmene súborov
- ```npm run watch:plain``` - čistý `rspack --watch` bez live reload servera
- ```npm run prod``` - produkčný build cez `rspack.config.prod.js`
- ```npm run analyze``` - vygeneruje report veľkosti balíkov do `dist/bundle-report.html`

JS a CSS súbory sa po skompilovaní ukladajú do ```dist``` priečinka. PUG šablóny sa renderujú cez vlastný renderer v súbore ```pug.render.js```, ktorý prekladá stránky z ```views/pages/*.pug``` do ```dist/views/*.html```.

Do PUG sa vkladajú assety zo zoznamu ```files.js``` a ```files.css``` (kompatibilne cez objekt `htmlWebpackPlugin.files`). Zároveň sa predvolene vkladajú len skripty, ktoré nezačínajú na prefix ```pages_```. Súbor s týmto prefixom sa vloží len v prípade, že sa jeho meno zhoduje s menom pug súboru.

```javascript
// Outpul all script files
-
    let filename = htmlWebpackPlugin.options.filename;
    var slash = filename.lastIndexOf("/");
    var dot = filename.indexOf(".", slash);
    if (slash > 0 && dot > slash) filename = filename.substring(slash+1, dot);

each js in WPF.js
    - if (js.indexOf("pages_")==-1 || js.indexOf("pages_"+filename+".")!=-1)
        script(type='text/javascript', src=js)
```

V režime ```watch``` sa zároveň sledujú aj všetky ```*.pug``` súbory. Pri zmene konkrétnej stránky sa prekompiluje len daná stránka, pri zmene zdieľaných častí (layout/mixins/partials) sa prekompilujú všetky stránky.

Ak teda potrebujete pre niektorú stránku v administrácii vložiť špeciálny JavaScript súbor vytvorte ho v priečinku ```src/main/webapp/admin/v9/src/js/pages/```, ak predpokladáte použitie viacerých samostatných JS súborov kombinovaných do jedného celku vytvorte si aj podpriečinok. Príkladom je ```src/main/webapp/admin/v9/src/js/pages/web-pages-list/web-pages-list.js``` ktorý je v podpriečinku ```web-pages-list``` a v skripte ```web-pages-list.js``` sa importuje trieda z ```preview.js```.

Tento skript sa vloží len pri volaní web stránky ```web-pages-list.pug```, čiže pri URL adrese ```/admin/v9/webpages/web-pages-list/```.

Uvedený postup je možné použiť len pre PUG súbory, keďže skript sa vkladá do vygenerovaného HTML počas kompilácie. Pre aplikácie z ```/apps``` priečinka, ktoré používajú priamo ```.html``` súbory je pripravené vkladanie JavaScript [súboru ako modul](../../custom-apps/admin-menu-item/README.md#priloženie-javascript-súboru) počas zobrazenia HTML stránky.
