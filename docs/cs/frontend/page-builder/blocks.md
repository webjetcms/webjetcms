# Bloky

Součástí Page Builder je i vkládání připravených bloků. Jejich seznam se automaticky načte z adresáře ```/templates/INSTALL_NAME/skupina_sablon/menosablony/pagebuilder```. **Vždy doporučujeme připravit sadu bloků pro šablonu.**

V kořenovém adresáři pro bloky můžete mít následující pod adresáře:

- ```section``` - ​​pro bloky sekcí (modré označení v Page Builder)
- ```container``` - ​​pro kontejnery (růžové označení v Page Builder)
- ```column``` - ​​pro sloupce (zelené označení v Page Builder)
- ```content``` - ​​pro vkládané různé texty, tlačítka a podobně. Vkládají se pomocí ikony Bloky a žluté čáry, která se zobrazuje mezi bloky.

V každém z těchto podadresářů je třeba ještě vytvořit **skupiny bloků jako další pod adresáře**. ```Contact, Features```. Teprve v těchto pod adresářích vytváříte jednotlivé HTML bloky. Příkladem je tedy adresářová struktura:

```java
- section
  - Contact
    - contact01.html
    - contact01.jpg
    - form.html
    - form.jpg
  - Features
    - promo.html
    - promo.jpg
    - pricelist.html
    - pricelist.jpg
- container
  - Teams
    - teams01.html
    - teams01.jpg
    - teams02.html
    - teams02.jpg
- column
  - Text-With-Picture
    - left.html
    - left.jpg
    - right.html
    - right.jpg
- content
  - Buttons
    - standard.html
    - big.jpg
    - contactus.html
```

Nevkládejte do HTML bloků atribut `contenteditable`. Editovatelné oblasti spravuje Page Builder. Editor odstraňuje tento atribut bez ohledu na hodnotu (`true`, `false`, `plaintext-only` i prázdná hodnota) při načtení obsahu a před uložením, i když jej uživatel doplní v HTML režimu. Atributy potřebné během editování zůstávají v živém editoru, do databáze se neukládají.

## Název a značky bloku

Chcete-li mít hezký název bloku v seznamu bloků, můžete vytvořit soubor `pagebuilder.properties` v kódování `utf-8` v příslušném pod adresáři skupiny bloků (např. v `section/Contact/pagebuilder.properties`). V něm můžete definovat název skupiny bloků, ikonu a značky (tagy) pro vyhledávání:

```properties
title=Základné prvky
icon=fa fa-cubes
tags=Základné prvky
title.Citat_v1=Citát v1
title.Citat_v2=Citát v2
```

Můžete také vytvořit jazykové verze souboru. `pagebuilder_en.properties`.

Pokud používáte `pug` formát, tak v souboru `build-pug.js` zkontrolujte/doplňte podmínku tak, aby se přenesl i `.properties` soubor pro bloky:

```javascript
  } else if (
    (filePath.match(/\.png$/) || filePath.match(/\.properties$/))
    && filePath.match(/pagebuilder/)
  )
```

## Tvorba stránky z bloků přes REST API

Externí klient s právem na webové stránky as přístupem k cílové stránce nebo složce může použít stejnou knihovnu jako Website Builder. K přihlášení použijte [API klíč](../../custom-apps/spring/api-auth.md).

Pro stávající stránku pošlete `docId`, pro novou stránku `groupId` cílové složky. Při rozpracovaném přesunu stránky pošlete jí `docId` i nové `groupId`. WebJET ověří přístup k původní stránce ik cílové složce a použije výchozí šablonu cílové složky. Vybranou šablonu můžete zadat parametrem `tempId`. Pokud cílová složka vynucuje svou šablonu, WebJET použije její knihovnu a cesty k souborům. Při dalších voláních použijte stejný kontext.

1. Načtěte `GET /admin/rest/page-builder-library/list?groupId=25`. Pole `blocks` obsahuje ID, skupinu, název, typ, značky a adresu náhledu dostupných sekcí. Podle nich vyberte bloky vhodné pro zadání. Seznam můžete filtrovat parametrem `search`. Pokud je `hasMore` nastaveno na `true`, zvyšte parametr `page` o jeden. První strana má číslo 0.
2. Načtěte `GET /admin/rest/page-builder-library/describe?groupId=25&ids=…`. Použijte ID z prvního kroku. Při více výběrech opakujte parametr `ids` pro každé ID. Pro každý blok dostanete jeho `id` a seznam `slots`. V každé položce je identifikátor textového pole `id`, pořadí sekce `section` a sloupce `column` počítáno od 1, název elementu `element` a jeho původní `text`.
3. Připravte sekce požadavkem `POST /admin/rest/page-builder-library/prepare?groupId=25` s typem obsahu `application/json`. Pošlete bloky v pořadí, v jakém mají být na stránce, a nové hodnoty jako obyčejný text. V ukázce nahraďte oba identifikátory hodnotami z předchozích odpovědí.

```json
{
  "blocks": [
    {
      "id": "<id z blocks>",
      "texts": {
        "<id zo slots>": "Školenie a podpora"
      }
    }
  ]
}
```

Odpověď obsahuje pole `html` s připravenými sekcemi. Nástroj doplní hodnoty pouze do označených textových polí ve sloupcích. Původní text vynechaných polí, struktura bloku, obrázky, odkazy i aplikace zůstávají v sekci. Pro náhled použijte tento fragment přímo. Při vytvoření nebo úpravě stránky vložte výsledek do pole `data` běžné REST operace webových stránek. Pokud jste při přípravě vybrali šablonu přes `tempId`, pošlete stejné `tempId` iv těle požadavky na uložení stránky. Při vkládání sekce do existující stránky nejprve načtěte její aktuální obsah a doplňte fragment na požadované místo.

Příprava bloku a uložení stránky jsou dvě samostatné operace. Omezení na textová pole uplatňuje služba přípravy bloků. Server čte nastavené selektory mřížky. Pokud šablona mění pravidla sloupců až v prohlížeči přes `pbCustomSettings`, ověřte použitelná textová pole v odpovědi `describe` a výsledek v editoru. Blok s automatickou navigací `ul.pb-automenu` vložte v editoru. Položky navigace se sestavují ze sekcí celé stránky včetně jejího původního obsahu. Při přímém zápisu vlastního HTML do `data` se JavaScript editoru nespouští. Při ukládání platí běžná oprávnění, zpracování obsahu a schvalování stránky. [Konvence bloků Page Buildera](settings.md#konvence-css-tried-s-podporou-pro-ninja-page-builder)

## Nastavení šířky sloupců

Editor umožňuje nastavit šířky sloupce podle zvoleného zařízení. V nástrojové liště u přepínače typu editoru je možnost nastavit velikost (šířku) zařízení.

![](../../redactor/webpages/pagebuilder-switcher.png)

- Desktop - je určen pro šířku větší/rovnou než 1200 bodů (nastavuje CSS třídu ```col-xl```).
- Tablet - je určen pro šířku 768-1199 bodů (nastavuje CSS třídu ```col-md```)
- Mobil - je určen pro šířku menší než 768 bodů (nastavuje CSS třídu ```col-```)

Správné nastavení bloku obsahuje přednastavené všechny šířky, například. `col-12 col-md-6 col-xl-3`:

```html
<section>
  <div class="container">
    <div class="row">
      <div class="col-12">
        <h2 class="text-center">Etiam orci</h2>
      </div>
    </div>
    <div class="row">
      <div class="col-12 col-md-6 col-xl-3 text-center">
        <p class="text-center">
          <img src="/thumb/images/zo-sveta-financii/foto-1.jpg?w=160&h=160&ip=5" class="fixedSize-160-160-5" />
        </p>
        <h3>Etiam orci</h3>
        <p>Suspendisse interdum dolor justo, ac venenatis massa suscipit nec. Vivamus dictum malesuada mollis.</p>
      </div>
      <div class="col-12 col-md-6 col-xl-3  text-center">
        <p class="text-center">
          <img src="/thumb/images/zo-sveta-financii/foto-1.jpg?w=160&h=160&ip=5" class="fixedSize-160-160-5" />
        </p>
        <h3>Aenean </h3>
        <p>Aliquam elementum ut ante vitae dapibus. Interdum et malesuada fames ac ante ipsum primis in faucibus.</p>
      </div>
      <div class="col-12 col-md-6 col-xl-3  text-center">
        <p class="text-center">
          <img src="/thumb/images/zo-sveta-financii/foto-1.jpg?w=160&h=160&ip=5" class="fixedSize-160-160-5" />
        </p>
        <h3>Maecenas</h3>
        <p>Sed sollicitudin eros quis leo imperdiet, id congue lorem ornare. Suspendisse eleifend at ante id ultrices.</p>
      </div>
      <div class="col-12 col-md-6 col-xl-3  text-center">
        <p class="text-center">
          <img src="/thumb/images/zo-sveta-financii/foto-1.jpg?w=160&h=160&ip=5" class="fixedSize-160-160-5" />
        </p>
        <h3>Suspendisse</h3>
        <p>Nullam ornare, magna in ultrices mattis, lectus neque mollis libero, vitae varius mauris metus a risus.</p>
      </div>
    </div>
  </div>
</section>
```

## Podpora Thymeleaf kódu

Důležité je si uvědomit, že bloky se do stránky vloží bez provedení Thymeleaf kódu (technicky se vloží přímo kód z html souboru do editoru). Při vložení jsou aktuální ale podporovány následující thymeleaf atributy:

- ```data-iwcm-write``` - ​​pro podporu vkládání aplikací
- ```data-iwcm-remove``` - ​​pro podporu vkládání aplikací
- ```data-th-src``` - ​​vkládání obrázku
- ```data-th-href``` - ​​vkládání odkazu

Zároveň při vkládání jsou provedeny následující ninja objekty (zapsané např. jako ```src="./assets/images/logo.png" data-th-src="${ninja.temp.basePathImg}logo.png"```):

- ```${ninja.temp.basePath}```
- ```${ninja.temp.basePathAssets}```
- ```${ninja.temp.basePathCss}```
- ```${ninja.temp.basePathJs}```
- ```${ninja.temp.basePathPlugins}```
- ```${ninja.temp.basePathImg}```

Pokud pro vaši práci potřebujete provedení jiných Thymeleaf značek můžete nám zaslat požadavek přes funkci Zpětná vazba na úvodní straně administrace.

## Generování náhledových obrázků

Všimněte si, že ke každému HTML bloku existuje také obrázek se stejným názvem. Pokud existuje, zobrazí se v Page Builder v seznamu bloků jako obrázek bloku. Obrázky lze připravit manuálně, ale také automaticky vygenerovat voláním skriptu ```/components/grideditor/phantom/generator.jsp```.

Skript vkládá jednotlivé bloky do zadané JSP šablony se simulací zadaného ```docid``` a vytváří screenshoty. Vyžaduje nainstalovaný program [PhantomJS](https://phantomjs.org) a v konfigurační proměnné ```grideditorPhantomjsPath``` nastavenou cestu k adresáři kde je ```PhantomJS``` nainstalován.

## Společné bloky

Bohužel aktuálně neexistuje možnost vkládání bloků do sebe. Může existovat požadavek vkládat ```section``` blok obsahující určitý ```container``` blok, přičemž je třeba mít možnost vložit i stejný ```container``` blok samostatně. V takovém případě vzniká duplicita HTML kódu bloků v adresáři ```section``` i ```container```.

Doporučujeme bloky generovat pomocí [PugJS](https://pugjs.org).

## CSS třídy pro obrázek

Pokud má obrázek nastavenou CSS třídu ```fixedSize-w-h-ip``` je automaticky po změně adresy obrázku nastaven zadaný rozměr ```w``` a ```h```, je-li zadaný i poslední údaj ```ip``` nastaví se i [bod zájmu](../../frontend/thumb-servlet/README). Např. CSS třída ```fixedSize-160-160-5``` automaticky generuje obrázek rozměru 160 x 160 bodů s nastaveným bodem zájmu 5. Třídu doporučujeme nastavit na všechny ilustrační obrázky, u kterých je důležitý jejich rozměr.

### Rozšířený formát fixedSize

Formát CSS třídy je ```fixedSize-w-h-ip[-color][-true]``` kde:

| Parametr | Povinný | Popis |
| ----------- | --------- | ------- |
| `w` | Ano | Šířka obrázku v pixelech |
| `h` | Ano | Výška obrázku v pixelech |
| `ip` | Ano | Režim bodu zájmu (1-5) |
| `color` | Ne | Hex hodnota barvy pozadí bez `#` a bez `c` prefixu (např. `ff0000`) |
| `true` | Ne | Parametr pro vypnutí bodu zájmu |

#### Příklady formátů

| Formát | Význam |
| -------- | -------- |
| ```fixedSize-700-400-1``` | Základní formát o šířce 700, výšce 400 a IP režimu 1 |
| ```fixedSize-700-400-3-ff0000``` | S barvou pozadí (červená) |
| ```fixedSize-700-400-1-true``` | S vypnutým bodem zájmu |
| ```fixedSize-700-400-3-ff0000-true``` | S barvou pozadí i vypnutým bodem zájmu |

Při kliknutí na obrázek s CSS třídou ```fixedSize/w-100/autoimg``` se ihned otevře okno vlastností obrázku pro jeho jednoduchou výměnu. Redaktor tak nemusí kliknout na obrázek a následně v nástrojové liště na ikonu změny obrázku.

Pokud obrázek obsahuje v URL adrese výraz `placeholder` nebo `stock` neotevře se dialogové okno výběru obrázku do složky s tímto obrázkem, ale do složky Média této stránky. Uživatel tak může snadno nahrát nový obrázek.

## Podpora karet

Pro pohodlnou editaci karet (```tabs```) je podporováno jejich automatické generování z HTML struktury. Každá karta je reprezentována kontejnerem. Kontejnery lze snadno duplikovat a přesouvat, z jejich obsahu se automaticky generují karty.

Element ```UL``` je třeba označit CSS třídou ```pb-autotabs```. JavaScript kód v souboru ```/admin/webpages/page-builder/scripts/pagesupport.js``` zajistí generování karet po přidání elementu / každých 5 sekund. Jméno karty bere z ```title``` atributu kontejneru, nebo z elementu s CSS třídou ```pb-tab-title``` (což je pohodlnější k editaci).

Samotné karty nejsou tedy editovatelné, generují se automaticky. Editovatelný je pouze obsah ```tab``` kontejneru. Všimněte si, že v ukázkovém kódu UL element neobsahuje žádné ```LI taby```, ty se vygenerují automaticky. V HTML kódu zůstanou následně vygenerovány a také se korektně uloží. Na stránce zůstane zobrazená karta tak, jak byla zobrazena během editace (je na to třeba myslet).

Atributy ID jednotlivých karet jsou generovány automaticky podle názvu karty. Pokud potřebujete použít specifický název je možné v HTML kódu nastavit hodnotu `data-title` na `.tab-pane` elementu.

Všimněte si použití CSS třídy ```pb-not-container``` na hlavním kontejner elementu. To zajistí, že tento element nebude označen jako kontejner a za kontejnery budou považovány až jednotlivé karty. Každá karta používá CSS třídu ```pb-custom-container```, což zajistí označení kontejneru růžovým rámečkem a zpřístupnění jeho nástrojů ve společné liště.

Při zvolení možnosti přesunutí tabu (v nástrojové liště kontejneru) se automaticky zobrazí všechny karty, aby bylo možné snadno označit kartu, kde se má přesunout. To je zajištěno CSS stylem Page Builder.

Ukázkový kód bloku (v ```section``` adresáři):

```html
<section>
   <div class="container pb-not-container">

         <div class="tabsBox">
            <ul class="nav nav-tabs pb-autotabs"></ul>
         </div>

         <div class="tab-content">
           <div class="tab-pane fade active show pb-custom-container">
             <div class="row">
                <div class="col-12 pb-col-12 pb-tab-title">
                  <h3>Tab 1</h3>
               </div>
               <div class="col-12 pb-col-12">
                  <p>Text 1</p>
               </div>

             </div>

           </div>

           <div class="tab-pane fade pb-custom-container">
             <div class="row">
                <div class="col-12 pb-col-12 pb-tab-title">
                  <h3>Tab 2</h3>
               </div>
               <div class="col-12 pb-col-12">
                  <p>Text 2</p>
               </div>

             </div>
           </div>

           <div class="tab-pane fade pb-custom-container">
             <div class="row">
                <div class="col-12 pb-col-12 pb-tab-title">
                  <h3>Tab 3</h3>
               </div>
               <div class="col-12 pb-col-12">
                  <p>Text 3</p>
               </div>

             </div>
           </div>
         </div>

   </div>
 </section>
```

## Podpora accordion

```Accordion``` pracuje podobne ako karty, Page Builder zabezpečí korektné vygenerovanie potrebných atribútov a ich automatickú obnovu pri zduplikovaní položky ```accordion-u```. Funkčnosť je napojená na CSS triedu ```pb-autoaccordion``` a implementovaná podobne ako pre karty. Podobne sa používajú aj kontajnery.

Ukážkový kód:

```html
<section>
  <div class="container pb-not-container pb-autoaccordion">

    <h2 class="text-center pb-editable">Nadpis nad accordionom</h2>

    <div class="card pb-custom-container">
      <div class="card-header">
        <a class="accordionLink" data-toggle="collapse">
          <div class="pb-editable">
            <p>Nadpis accordionu 1</p>
          </div>
        </a>
      </div>
      <div class="collapse">
        <div class="card-body">
          <div class="row">
            <div class="pb-col-12">
              <p>Text accodrionu 1</p>
            </div>
          </div>
        </div>
      </div>
    </div>

    <div class="card pb-custom-container">
      <div class="card-header">
        <a class="accordionLink" data-toggle="collapse">
          <div class="pb-editable">
            <p>Nadpis accordionu 2</p>
          </div>
        </a>
      </div>
      <div class="collapse">
        <div class="card-body">
          <div class="row">
            <div class="pb-col-12">
              <p>Text accodrionu 2</p>
            </div>
          </div>
        </div>
      </div>
    </div>

  </div>
</section>
```

## Karty v accordion

Při požadavku vnořování objektů typu karta do ```accordion-u``` lze využít vlastnost Page Builder - označuje i **vnořené kontejnery**. Je třeba uvažovat, co bude možné editovat, jak duplikovat jednotlivé položky a podobně. Prakticky funguje vkládání karet do ```accordion-ov``` (což je kontejner) jako vložení dalšího ```columnu``` do kontejneru (přičemž vložený ```column``` dále obsahuje vnořené kontejnery jednotlivých karet).

V příkladu si všimněte, že hlavní ```column``` má CSS styl ```pb-not-editable``` aby automaticky nebyl editovatelný CK editorem a zároveň CSS třídu ```pb-always-mark```. Needitovatelný column se standardně neoznačí zeleným rámem, bez této možnosti by ale nebylo možné přidat za karty další column, nebo celé karty smazat (nebyly by dostupné nástroje sloupce).

Při vložení HTML kódu obsahujícího výraz ```container``` jako column objektu je spuštěn ```PageBuilder.mark_grid_elements();``` pro označení všech elementů (aby se zobrazily nástrojové lišty i pro vnořené kontejnery).

Ukázkový kód karet pro accordion (v adresáři column):

```html
<div class="col-12 pb-not-editable pb-always-mark">
   <div class="tabsBox" role="tablist">
      <ul class="nav nav-tabs pb-autotabs"></ul>
   </div>

   <div class="tab-content">
      <div class="tab-pane fade active show pb-custom-container">
         <div class="row">
            <div class="col-12 pb-tab-title">
               <h3>Tab 1</h3>
            </div>
            <div class="col-12">
               <p>Tab text 1</p>
            </div>

         </div>
      </div>

      <div class="tab-pane fade pb-custom-container">
         <div class="row">
            <div class="col-12 pb-tab-title">
               <h3>Tab 2</h3>
            </div>
            <div class="col-12">
               <p>Tab text 2</p>
            </div>
         </div>
      </div>
   </div>

</div>
```

po vložení vznikne ve web stránce struktura typu:

```html
<section>
  <div class="container pb-not-container pb-autoaccordion">

    <h2 class="text-center pb-editable">Nadpis nad accordionom</h2>

    <div class="card pb-custom-container">
      <div class="card-header">
        <a class="accordionLink" data-toggle="collapse">
          <div class="pb-editable">
            <p>Nadpis accordionu 1</p>
          </div>
        </a>
      </div>
      <div class="collapse">
        <div class="card-body">
          <div class="row">
            <div class="pb-col-12">
              <p>Text accodrionu 1</p>
            </div>

            <div class="col-12 pb-not-editable pb-always-mark">
              <div class="tabsBox" role="tablist">
                  <ul class="nav nav-tabs pb-autotabs"></ul>
              </div>
              <div class="tab-content">
                  <div class="tab-pane fade active show pb-custom-container">
                    <div class="row">
                        <div class="col-12 pb-tab-title">
                          <h3>Tab 1</h3>
                        </div>
                        <div class="col-12">
                          <p>Tab text 1</p>
                        </div>
                    </div>
                  </div>
                  <div class="tab-pane fade pb-custom-container">
                    <div class="row">
                        <div class="col-12 pb-tab-title">
                          <h3>Tab 2</h3>
                        </div>
                        <div class="col-12">
                          <p>Tab text 2</p>
                        </div>
                    </div>
                  </div>
              </div>

            </div>

          </div>
        </div>
      </div>
    </div>

  </div>
</section>
```

## Podpora menu

PageBuilder umí generovat menu položky do bootstrap menu, zajišťuje to funkce `pbAutoMenu` v `pagesupport.js`. Menu položky generuje do `ul.pb-automenu` ze všech `section` elementů ve web stránce. Pracuje následovně:

- `section.pb-not-automenu` je vynecháno ze seznamu.
- Název položky v menu se bere z:
  - elementu s CSS stylem `.section-title`
  - pokud není nalezen bere se z `h1` elementu
  - pokud není nalezen, bere se atribut `title` na `section` elementu
- Pokud section nemá nastaven `id` atribut, je nastaven podle pořadového čísla sekce.

Z nalezených dat se vygenerují položky `li.nav-item` do `ul.pb-automenu`.

Ukázkový blok s menu:

```html
<section class="pb-not-automenu">
    <div class="container pb-not-container md-tabs">
        <nav class="navbar navbar-expand-lg navbar-light bg-light">
            <div class="container-fluid">
                <a class="navbar-brand" href="#">Navbar</a>
                <button class="navbar-toggler" type="button" data-bs-toggle="collapse" data-bs-target="#navbarNav"
                    aria-controls="navbarNav" aria-expanded="false" aria-label="Toggle navigation">
                    <span class="navbar-toggler-icon"></span>
                </button>
                <div class="collapse navbar-collapse" id="navbarNav">
                    <ul class="navbar-nav pb-automenu">
                        <li class="nav-item">
                            <a class="nav-link active" aria-current="page" href="#">Home</a>
                        </li>
                        <li class="nav-item">
                            <a class="nav-link" href="#">Features</a>
                        </li>
                        <li class="nav-item">
                            <a class="nav-link" href="#">Pricing</a>
                        </li>
                        <li class="nav-item">
                            <a class="nav-link disabled" href="#" tabindex="-1" aria-disabled="true">Disabled</a>
                        </li>
                    </ul>
                </div>
            </div>
        </nav>
    </div>
</section>
```

V ukázce se elementy `Home, Features, Pricing a Disabled` nahradí za obsah v stránce PageBuilder. Obsah se automaticky aktualizuje po přidání, smazání nebo přesunu sekce ve web stránce. Název se aktualizuje jednou za 5 sekund, pokud tedy změníte `h1` nadpis počkejte chvíli na vygenerování nové verze menu.

Kompletní ukázka HTML kódu web stránky s ukázkovými sekcemi:

```html
<section class="pb-not-automenu">
    <div class="container pb-not-container md-tabs">
        <nav class="navbar navbar-expand-lg navbar-light bg-light">
            <div class="container-fluid"><a class="navbar-brand" href="#">Navbar</a><button aria-controls="navbarNav"
                    aria-expanded="false" aria-label="Toggle navigation" class="navbar-toggler"
                    data-bs-target="#navbarNav" data-bs-toggle="collapse" type="button"><span
                        class="navbar-toggler-icon"></span></button>
                <div class="collapse navbar-collapse" id="navbarNav">
                    <ul class="navbar-nav pb-automenu">
                        <li class="nav-item"><a aria-current="page" class="nav-link active" href="#">Home</a></li>
                        <li class="nav-item"><a class="nav-link" href="#">Features</a></li>
                        <li class="nav-item"><a class="nav-link" href="#">Pricing</a></li>
                        <li class="nav-item"><a aria-disabled="true" class="nav-link disabled" href="#" tabindex="-1">Disabled</a></li>
                    </ul>
                </div>
            </div>
        </nav>
    </div>
</section>

<section>
    <div class="container">
        <div class="row">
            <div class="col-md-12">
                <h1>Úvod</h1>
            </div>
        </div>
    </div>
</section>

<section>
    <div class="container">
        <div class="row">
            <div class="col-md-12">
                <p class="section-title">Stred</p>
                <h1>Toto nie je nadpis</h1>
            </div>
        </div>
    </div>
</section>

<section title="TITLE nadpis">
    <div class="container">
        <div class="row">
            <div class="col-md-12">
                <p>Záver</p>
            </div>
        </div>
    </div>
</section>
```

## Selektory struktury

Page Builder a nabídka **Styly** v klasickém i Page Builder editoru používají čtyři společné konfigurační proměnné k rozpoznání sekce, kontejneru, řádku a sloupce. Pro vlastní grid nastavte příslušné CSS selektory přímo v těchto proměnných:

| Konfigurační proměnná | Výchozí hodnota |
| --- | --- |
| `pageBuilderGridSectionSelector` | `section:not(.pb-not-section), div.pb-section` |
| `pageBuilderGridContainerSelector` | `div[class^="container"]:not(.pb-not-container), div[class*="pb-custom-container"]` |
| `pageBuilderGridRowSelector` | `div.row` |
| `pageBuilderGridColumnSelector` | `div[class*="col-"]:not(.pb-not-column), div[class*="pb-col"]:not(.pb-not-column):not(.pb-column__content)` |

Nabídka **Styly** v obou režimech čte selektory pouze z těchto čtyř proměnných. Stávající nastavení `pageBuilderGrid`, `pbCustomOptions` a `pbCustomSettings` zůstávají dostupná pro úpravu Page Buildera, ale nabídka **Styly** je automaticky nepřebírá. Pokud jimi měníte selektory, udržujte je shodné s uvedenými konfiguračními proměnnými.

Vlastní selektor sloupce musí vyloučit i obal jeho obsahu (výchozí `.pb-column__content`), při vlastním prefixu použijte příslušnou třídu.

Tyto čtyři proměnné mění pouze rozpoznávání prvků. Třídy přidávané při vložení nových bloků (`section_default_class`, `container_default_class`, `row_default_class`, `column_default_class`) a prefixy šířek sloupců (`me.column.valid_prefixes`) nastavujte nadále v `pbCustomSettings`, jako v následujícím příkladu.

## Podpůrný JavaScript kód

Pokud potřebujete vlastní podpůrný JavaScript soubor (viz výše zmíněný `pagesupport.js`), můžete vytvořit soubor `/components/INSTALL_NAME/admin/pagesupport-custom.js`, který pokud existuje načte se po souboru `pagesupport.js`. Můžete tak doplnit vlastní funkce, nebo upravit standardní stávající funkce z [pagesupport.js](../../../../src/main/webapp/admin/webpages/page-builder/scripts/pagesupport.js).

Můžete upravit například seznam barev, třídy nových bloků nebo šířku pro různá zařízení. Selektory řádků a sloupců pro vlastní grid nastavte přes `pageBuilderGridRowSelector` a `pageBuilderGridColumnSelector`. Následující kód je ukázkový, vložte jej do souboru `pagesupport-custom.js`:

```JavaScript
window.pbCustomOptions = function(options) {
    if (window.location.pathname == "/test-stavov/page-builder/style-test-osk.html") {
        //custom code to modify options on page builder init
        console.log("pbCustomOptions called, options=", options, "href=", window.location.href);
        options.color_swatches = [
            "#ff0000",
            "#00ff00",
            "#0000ff",
            "#ffff00",
            "#00ffff",
        ];
        //disable any color picker, only swatches will be available
        options.color_picker = false;
    }
};

window.pbCustomSettings = function(me) {
    // Configure row and column selectors through pageBuilderGridRowSelector and pageBuilderGridColumnSelector.
    // Set classes for newly inserted blocks and column width prefixes.
    me.grid.section_default_class = 'section';
    me.grid.row_default_class = 'grid';
    me.grid.column_default_class = 'grid__col grid__col--12';

    me.column.valid_prefixes = ['grid__col--', 'grid__col--sm-', 'grid__col--md-', 'grid__col--lg-', 'grid__col--xl-']
};

window.pbScreenSizePrefix = function(me) {
    var screenSize =  $(window).width();
    var colPrefix = me.column.valid_prefixes[0];
    if (screenSize >= 1240) colPrefix = me.column.valid_prefixes[4];
    else if (screenSize >= 992) colPrefix = me.column.valid_prefixes[3];
    else if (screenSize >= 768) colPrefix = me.column.valid_prefixes[2];
    else if (screenSize >= 480) colPrefix = me.column.valid_prefixes[1];

    //console.log("pbScreenSizePrefix, screenSize=", screenSize, "colPrefix=", colPrefix);

    return colPrefix;
}

window.pbGetWindowSize = function(name) {
    var maxWidth = "";
    if ('tablet'==name) {
        maxWidth = "768px";
    } else if ('phone'==name) {
        maxWidth = "479px";
    }
    //console.log("pbGetWindowSize, name=", name, "maxWidth=", maxWidth);
    return maxWidth;
}

/**

- Customize tab menu in style dialog
- @param {Object} me - page builder instance
- @param {JSON} tabMenu - tab menu object
- @returns {JSON} modified tab menu
 */
window.pbBuildTabMenu = function(me, tabMenu) {

    console.log("pbBuildTabMenu called, me=", me, "tabMenu=", tabMenu);
    //hide first main tab
    tabMenu.tabs[0].visible = false;

    //move item id=10 to the first position
    var items = tabMenu.tabs[1].items;
    const tab10Index = items.findIndex(tab => tab.id === "10");
    if (tab10Index > -1) {
        const [tab10] = items.splice(tab10Index, 1);
        items.unshift(tab10);
    }

    //hide items 09,11,12
    items.forEach(tab => {
        if (["09", "11", "12"].includes(tab.id)) {
            tab.visible = false;
        }
    });

    return tabMenu;

};
```

Okno **Styl** zobrazuje vlastnosti v samostatně rozbalovacích skupinách. Funkce `pbBuildTabMenu` dostává původní konfiguraci `tabs` a `items`: `visible: false` skryje skupinu nebo všechny skupiny dané karty, `name` změní nadpis skupiny a vlastní pořadí položek se zachová. Pokud pořadí nezměníte, použije se nové výchozí pořadí začínající identifikací. Prázdné skupiny, například animace bez ovládacích prvků, se nezobrazují. Při otevření se rozbalí skupina `10` (Identifikace), případně první dostupná skupina.

## Vlastní funkce pro čištění HTML kódu

Pokud je to nutné můžete přidat vlastní funkci pro čištění HTML kódu po vložení z Microsoft Office nebo při získání HTML kódu. Upozorňujeme, že funkce `wysiwygGetCallback` se může volat vícekrát, nemusí jít jen o finální získání HTML kódu před uložením stránky. Zároveň platí, že editor stránek modifikuje HTML kód, entity a podobně, je tedy vhodné čištění HTML kódu a náhradu znaků/entit provést i ve funkci `wysiwygGetCallback`.

```javascript
/**

- Callback function to modify pasted HTML from word before it is inserted into editor
- @param {*} html - pasted HTML code
- @param {*} editor - editor instance
- @returns
 */
window.afterPasteFromWordCallback = function(html, editor) {
    if (window.location.pathname == "/test-stavov/page-builder/style-test-osk.html") {
        console.log("afterPasteFromWordCallback called, html=", html, "editor=", editor);
        //custom code to modify pasted html from word before it is inserted into editor
    }
    return html;
};

/**

- Callback function to modify HTML code from editor before it is returned from get() method of wysiwyg field type
- @param {*} html - HTML code from editor
- @param {*} conf - configuration
- @returns
 */
window.wysiwygGetCallback = function(html, conf) {
    if (window.location.pathname == "/test-stavov/page-builder/style-test-osk.html") {
        console.log("wysiwygGetCallback called, html=", html, "conf=", conf);
        //custom code to modify html before it is returned from get() method of wysiwyg field type

        const replacements = [
            ['×', '&times;'],
            ['„', '&bdquo;'],
            ['“', '&ldquo;'],
            ['”', '&rdquo;'],
            ['‚', '&sbquo;'],
            ['‘', '&lsquo;'],
            ['’', '&rsquo;'],
            [' Eur(?![\\p{L}])', '&nbsp;&euro;'],
            [' €(?![\\p{L}])', '&nbsp;&euro;'],
            [' GB(?![\\p{L}])', '&nbsp;GB'],
            [' MB(?![\\p{L}])', '&nbsp;MB'],
            [' kB(?![\\p{L}])', '&nbsp;kB'],
            [' TB(?![\\p{L}])', '&nbsp;TB'],
            [' x (?![\\p{L}])', '&nbsp;&times; '],
        ];
        replacements.forEach(([search, replace]) => {
            const regex = new RegExp(search, 'gu'); // 'g' = globálne nahradenie, 'u' = podpora Unicode (\p{L})
            html = html.replace(regex, replace);
        });

        console.log("wysiwygGetCallback modified html=", html);
    }
    return html;
};
```

## ID bloku

Po vložení bloku do stránky se nastaví do atributu `data-pb-id` cesta k HTML souboru bloku kódovaná přes `Base64`. Pomocí hodnoty tedy umíte najít přes vyhledávání v administraci všechny stránky, které obsahují daný blok. Můžete tak snadno zjistit, kde se používá určitý blok v případě jeho úpravy.

Cestu k HTML souboru z atributu umíte získat přes JavaScript funkci `atob()`, například:

```JavaScript
atob("c2VjdGlvbi8wMC1aYWtsYWRuZS1wcnZreS9DaXRhdF92MQ==");
'section/00-Zakladne-prvky/Citat_v1'
```

Pro bloky z karty Základní se jako ID používá výraz typu `pb-basic-2.1`, kde první číslo je typ bloku (0=sloupec, 1=kontejner, 2=sekce, 4=content) a druhé číslo je pořadové číslo bloku v seznamu.

ID bloku se nastaví na vložený element, tedy například na `section`, `div` kontejner a podobně podle typu bloku. Není nastaven na celou vloženou strukturu, ale pouze na vložený element.
