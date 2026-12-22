# Bloky

Súčasťou Page Builder je aj vkladanie pripravených blokov. Ich zoznam sa automatický načíta z adresára ```/templates/INSTALL_NAME/skupina_sablon/menosablony/pagebuilder```. **Vždy odporúčame pripraviť sadu blokov pre šablónu.**

V koreňovom adresári pre bloky môžete mať nasledovné pod adresáre:

- ```section``` - pre bloky sekcií (modré označenie v Page Builder)
- ```container``` - pre kontajnery (ružové označenie v Page Builder)
- ```column``` - pre stĺpce (zelené označenie v Page Builder)
- ```content``` - pre vkladané rôzne texty, tlačidlá a podobne. Vkladajú sa pomocou ikony Bloky a žltej čiary, ktorá sa zobrazuje medzi blokmi.

V každom z týchto podadresárov je potrebné ešte vytvoriť **skupiny blokov ako ďalšie pod adresáre**, napr. ```Contact, Features```. Až v týchto pod adresároch vytvárate jednotlivé HTML bloky. Príkladom je teda adresárová štruktúra:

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

Do HTML blokov nevkladajte atribút `contenteditable`. Editovateľné oblasti spravuje Page Builder. Editor odstraňuje tento atribút bez ohľadu na hodnotu (`true`, `false`, `plaintext-only` aj prázdna hodnota) pri načítaní obsahu a pred uložením, aj keď ho používateľ doplní v HTML režime. Atribúty potrebné počas editovania zostávajú v živom editore, do databázy sa neukladajú.

## Názov a značky bloku

Ak chcete mať pekný názov bloku v zozname blokov, môžete vytvoriť súbor `pagebuilder.properties` v kódovaní `utf-8` v príslušnom pod adresári skupiny blokov (napr. v `section/Contact/pagebuilder.properties`). V ňom môžete definovať názov skupiny blokov, ikonu a značky (tagy) pre vyhľadávanie:

```properties
title=Základné prvky
icon=fa fa-cubes
tags=Základné prvky
title.Citat_v1=Citát v1
title.Citat_v2=Citát v2
```

Môžete vytvoriť aj jazykové verzie súboru, napr. `pagebuilder_en.properties`.

Ak používate `pug` formát, tak v súbore `build-pug.js` skontrolujte/doplňte podmienku tak, aby sa preniesol aj `.properties` súbor pre bloky:

```javascript
  } else if (
    (filePath.match(/\.png$/) || filePath.match(/\.properties$/))
    && filePath.match(/pagebuilder/)
  )
```

## Tvorba stránky z blokov cez REST API

Externý klient s právom na webové stránky a s prístupom k cieľovej stránke alebo priečinku môže použiť rovnakú knižnicu ako Website Builder. Na prihlásenie použite [API kľúč](../../custom-apps/spring/api-auth.md).

Pre existujúcu stránku pošlite `docId`, pre novú stránku `groupId` cieľového priečinka. Pri rozpracovanom presune stránky pošlite jej `docId` aj nové `groupId`. WebJET overí prístup k pôvodnej stránke aj k cieľovému priečinku a použije predvolenú šablónu cieľového priečinka. Vybranú šablónu môžete zadať parametrom `tempId`. Ak cieľový priečinok vynucuje svoju šablónu, WebJET použije jej knižnicu a cesty k súborom. Pri ďalších volaniach použite rovnaký kontext.

1. Načítajte `GET /admin/rest/page-builder-library/list?groupId=25`. Pole `blocks` obsahuje ID, skupinu, názov, typ, značky a adresu náhľadu dostupných sekcií. Podľa nich vyberte bloky vhodné pre zadanie. Zoznam môžete filtrovať parametrom `search`. Ak je `hasMore` nastavené na `true`, zvýšte parameter `page` o jeden. Prvá strana má číslo 0.
2. Načítajte `GET /admin/rest/page-builder-library/describe?groupId=25&ids=…`. Použite ID z prvého kroku. Pri viacerých výberoch zopakujte parameter `ids` pre každé ID. Pre každý blok dostanete jeho `id` a zoznam `slots`. V každej položke je identifikátor textového poľa `id`, poradie sekcie `section` a stĺpca `column` počítané od 1, názov elementu `element` a jeho pôvodný `text`.
3. Pripravte sekcie požiadavkou `POST /admin/rest/page-builder-library/prepare?groupId=25` s typom obsahu `application/json`. Pošlite bloky v poradí, v akom majú byť na stránke, a nové hodnoty ako obyčajný text. V ukážke nahraďte obidva identifikátory hodnotami z predchádzajúcich odpovedí.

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

Odpoveď obsahuje pole `html` s pripravenými sekciami. Nástroj doplní hodnoty len do označených textových polí v stĺpcoch. Pôvodný text vynechaných polí, štruktúra bloku, obrázky, odkazy aj aplikácie zostávajú v sekcii. Pre náhľad použite tento fragment priamo. Pri vytvorení alebo úprave stránky vložte výsledok do poľa `data` bežnej REST operácie webových stránok. Ak ste pri príprave vybrali šablónu cez `tempId`, pošlite rovnaké `tempId` aj v tele požiadavky na uloženie stránky. Pri vkladaní sekcie do existujúcej stránky najprv načítajte jej aktuálny obsah a doplňte fragment na požadované miesto.

Príprava bloku a uloženie stránky sú dve samostatné operácie. Obmedzenie na textové polia uplatňuje služba prípravy blokov. Server číta nastavené selektory mriežky. Ak šablóna mení pravidlá stĺpcov až v prehliadači cez `pbCustomSettings`, overte použiteľné textové polia v odpovedi `describe` a výsledok v editore. Blok s automatickou navigáciou `ul.pb-automenu` vložte v editore. Položky navigácie sa zostavujú zo sekcií celej stránky vrátane jej pôvodného obsahu. Pri priamom zápise vlastného HTML do `data` sa JavaScript editora nespúšťa. Pri ukladaní platia bežné oprávnenia, spracovanie obsahu a schvaľovanie stránky. [Konvencie blokov Page Buildera](settings.md#konvencia-css-tried-s-podporou-pre-ninja-page-builder)

## Nastavenie šírky stĺpcov

Editor umožňuje nastaviť šírky stĺpca podľa zvoleného zariadenia. V nástrojovej lište pri prepínači typu editora je možnosť nastaviť veľkosť (šírku) zariadenia.

![](../../redactor/webpages/pagebuilder-switcher.png)

- Desktop - je určený pre šírku väčšiu/rovnú ako 1200 bodov (nastavuje CSS triedu ```col-xl```).
- Tablet - je určený pre šírku 768-1199 bodov (nastavuje CSS triedu ```col-md```)
- Mobil - je určený pre šírku menšiu ako 768 bodov (nastavuje CSS triedu ```col-```)

Správne nastavenie bloku obsahuje prednastavené všetky šírky, napr. `col-12 col-md-6 col-xl-3`:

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

Dôležité je si uvedomiť, že bloky sa do stránky vložia bez vykonania Thymeleaf kódu (technicky sa vloží priamo kód z html súboru do editora). Pri vložení sú aktuálne ale podporované nasledovné thymeleaf atribúty:

- ```data-iwcm-write``` - pre podporu vkladania aplikácií
- ```data-iwcm-remove``` - pre podporu vkladania aplikácií
- ```data-th-src``` - vkladanie obrázku
- ```data-th-href``` - vkladanie odkazu

Zároveň pri vkladaní sú vykonané nasledovné ninja objekty (zapísané napr. ako ```src="./assets/images/logo.png" data-th-src="${ninja.temp.basePathImg}logo.png"```):

- ```${ninja.temp.basePath}```
- ```${ninja.temp.basePathAssets}```
- ```${ninja.temp.basePathCss}```
- ```${ninja.temp.basePathJs}```
- ```${ninja.temp.basePathPlugins}```
- ```${ninja.temp.basePathImg}```

Ak pre vašu prácu potrebujete vykonanie iných Thymeleaf značiek môžete nám zaslať požiadavku cez funkciu Spätná väzba na úvodnej strane administrácie.

## Generovanie náhľadových obrázkov

Všimnite si, že ku každému HTML bloku existuje aj obrázok s rovnakým názvom. Ak existuje, zobrazí sa v Page Builder v zozname blokov ako obrázok bloku. Obrázky je možné pripraviť manuálne, ale aj automaticky vygenerovať volaním skriptu ```/components/grideditor/phantom/generator.jsp```.

Skript vkladá jednotlivé bloky do zadanej JSP šablóny so simuláciou zadaného ```docid``` a vytvára screenshoty. Vyžaduje nainštalovaný program [PhantomJS](https://phantomjs.org) a v konfiguračnej premennej ```grideditorPhantomjsPath``` nastavenú cestu k adresáru kde je ```PhantomJS``` nainštalovaný.

## Spoločné bloky

Žiaľ aktuálne neexistuje možnosť vkladania blokov do seba. Môže existovať požiadavka vkladať ```section``` blok obsahujúci určitý ```container``` blok, pričom je potrebné mať možnosť vložiť aj rovnaký ```container``` blok samostatne. V takom prípade vzniká duplicita HTML kódu blokov v adresári ```section``` aj ```container```.

Odporúčame bloky generovať pomocou [PugJS](https://pugjs.org).

## CSS triedy pre obrázok

Ak má obrázok nastavenú CSS triedu ```fixedSize-w-h-ip``` je automaticky po zmene adresy obrázka nastavený zadaný rozmer ```w``` a ```h```, ak je zadaný aj posledný údaj ```ip``` nastaví sa aj [bod záujmu](../../frontend/thumb-servlet/README.md). Napr. CSS trieda ```fixedSize-160-160-5``` automaticky generuje obrázok rozmeru 160 x 160 bodov s nastaveným bodom záujmu 5. Triedu odporúčame nastaviť na všetky ilustračné obrázky, pri ktorých je dôležitý ich rozmer.

### Rozšírený formát fixedSize

Formát CSS triedy je ```fixedSize-w-h-ip[-color][-true]``` kde:

| Parameter | Povinný | Popis |
| ----------- | --------- | ------- |
| `w` | Áno | Šírka obrázka v pixeloch |
| `h` | Áno | Výška obrázka v pixeloch |
| `ip` | Áno | Režim bodu záujmu (1-5) |
| `color` | Nie | Hex hodnota farby pozadia bez `#` a bez `c` prefixu (napr. `ff0000`) |
| `true` | Nie | Parameter pre vypnutie bodu záujmu |

#### Príklady formátov

| Formát | Význam |
| -------- | -------- |
| ```fixedSize-700-400-1``` | Základný formát so šírkou 700, výškou 400 a IP režimom 1 |
| ```fixedSize-700-400-3-ff0000``` | S farbou pozadia (červená) |
| ```fixedSize-700-400-1-true``` | S vypnutým bodom záujmu |
| ```fixedSize-700-400-3-ff0000-true``` | S farbou pozadia aj vypnutým bodom záujmu |

Pri kliknutí na obrázok s CSS triedou ```fixedSize/w-100/autoimg``` sa ihneď otvorí okno vlastností obrázku pre jeho jednoduchú výmenu. Redaktor tak nemusí kliknúť na obrázok a následne v nástrojovej lište na ikonu zmeny obrázka.

Ak obrázok obsahuje v URL adrese výraz `placeholder` alebo `stock` neotvorí sa dialógové okno výberu obrázka do priečinka s týmto obrázkom, ale do priečinka Média tejto stránky. Používateľ tak môže ľahko nahrať nový obrázok.

## Podpora kariet

Pre pohodlnú editáciu kariet (```tabs```) je podporované ich automatické generovanie z HTML štruktúry. Každá karta je reprezentovaná kontajnerom. Kontajnery je ľahko možné duplikovať a presúvať, z ich obsahu sa automaticky generujú karty.

Element ```UL``` je potrebné označiť CSS triedou ```pb-autotabs```. JavaScript kód v súbore ```/admin/webpages/page-builder/scripts/pagesupport.js``` zabezpečí generovanie kariet po pridaní elementu / každých 5 sekúnd. Meno karty berie z ```title``` atribútu kontajnera, alebo z elementu s CSS triedou ```pb-tab-title``` (čo je pohodlnejšie na editáciu).

Samotné karty nie sú teda editovateľné, generujú sa automaticky. Editovateľný je len obsah ```tab``` kontajneru. Všimnite si, že v ukážkovom kóde UL element neobsahuje žiadne ```LI taby```, tie sa vygenerujú automaticky. V HTML kóde zostanú následne vygenerované a aj sa korektne uložia. Na stránke zostane zobrazená karta tak, ako bola zobrazený počas editácie (je na to potrebné myslieť).

Atribúty ID jednotlivých kariet sú generované automaticky podľa názvu karty. Ak potrebujete použiť špecifický názov je možné v HTML kóde nastaviť hodnotu `data-title` na `.tab-pane` elemente.

Všimnite si použitie CSS triedy ```pb-not-container``` na hlavnom kontajner elemente. To zabezpečí, že tento element nebude označený ako kontajner a za kontajnery budú považované až jednotlivé karty. Každá karta používa CSS triedu ```pb-custom-container```, čo zabezpečí označenie kontajnera ružovým rámikom a sprístupnenie jeho nástrojov v spoločnej lište.

Pri zvolení možnosti presunutia tabu (v nástrojovej lište kontajnera) sa automaticky zobrazia všetky karty, aby bolo možné ľahko označiť kartu, kde sa má presunúť. To je zabezpečené CSS štýlom Page Builder.

Ukážkový kód bloku (v ```section``` adresári):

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

Pri požiadavke vnárania objektov typu karta do ```accordion-u``` je možné využiť vlastnosť Page Builder - označuje aj **vnorené kontajnery**. Je potrebné uvažovať, čo bude možné editovať, ako duplikovať jednotlivé položky a podobne. Prakticky funguje vkladanie kariet do ```accordion-ov``` (čo je kontajner) ako vloženie ďalšieho ```columnu``` do kontajnera (pričom vložený ```column``` ďalej obsahuje vnorené kontajnery jednotlivých kariet).

V príklade si všimnite, že hlavný ```column``` má CSS štýl ```pb-not-editable``` aby automaticky nebol editovateľný CK editorom a zároveň CSS triedu ```pb-always-mark```. Ne editovateľný column sa štandardne neoznačí zeleným rámom, bez tejto možnosti by ale nebolo možné pridať za karty ďalší column, alebo celé karty zmazať (neboli by dostupné nástroje stĺpca).

Pri vložení HTML kódu obsahujúceho výraz ```container``` ako column objektu je spustený ```PageBuilder.mark_grid_elements();``` pre označenie všetkých elementov (aby sa zobrazili nástrojové lišty aj pre vnorené kontajnery).

Ukážkový kód kariet pre accordion (v adresári column):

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

po vložení vznikne vo web stránke štruktúra typu:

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

PageBuilder vie generovať menu položky do bootstrap menu, zabezpečuje to funkcia `pbAutoMenu` v `pagesupport.js`. Menu položky generuje do `ul.pb-automenu` zo všetkých `section` elementov vo web stránke. Pracuje nasledovne:

- `section.pb-not-automenu` je vynechané so zoznamu.
- Názov položky v menu sa berie z:
  - elementu s CSS štýlom `.section-title`
  - ak nie je nájdený berie sa z `h1` elementu
  - ak nie je nájdený, berie sa atribút `title` na `section` elemente
- Ak section nemá nastavený `id` atribút, je nastavený podľa poradového čísla sekcie.

Z nájdených údajov sa vygenerujú položky `li.nav-item` do `ul.pb-automenu`.

Ukážkový blok s menu:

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

V ukážke sa elementy `Home, Features, Pricing a Disabled` nahradia za obsah v PageBuilder stránke. Obsah sa automaticky aktualizuje po pridaní, zmazaní alebo presune sekcie vo web stránke. Názov sa aktualizuje raz za 5 sekúnd, ak teda zmeníte `h1` nadpis počkajte chvíľu na vygenerovanie novej verzie menu.

Kompletná ukážka HTML kódu web stránky s ukážkovými sekciami:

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

## Selektory štruktúry

Page Builder a ponuka **Štýly** v klasickom aj Page Builder editore používajú štyri spoločné konfiguračné premenné na rozpoznanie sekcie, kontajnera, riadka a stĺpca. Pre vlastný grid nastavte príslušné CSS selektory priamo v týchto premenných:

| Konfiguračná premenná | Predvolená hodnota |
| --- | --- |
| `pageBuilderGridSectionSelector` | `section:not(.pb-not-section), div.pb-section` |
| `pageBuilderGridContainerSelector` | `div[class^="container"]:not(.pb-not-container), div[class*="pb-custom-container"]` |
| `pageBuilderGridRowSelector` | `div.row` |
| `pageBuilderGridColumnSelector` | `div[class*="col-"]:not(.pb-not-column), div[class*="pb-col"]:not(.pb-not-column):not(.pb-column__content)` |

Ponuka **Štýly** v oboch režimoch číta selektory iba z týchto štyroch premenných. Existujúce nastavenia `pageBuilderGrid`, `pbCustomOptions` a `pbCustomSettings` zostávajú dostupné na úpravu Page Buildera, ale ponuka **Štýly** ich automaticky nepreberá. Ak nimi meníte selektory, udržiavajte ich zhodné s uvedenými konfiguračnými premennými.

Vlastný selektor stĺpca musí vylúčiť aj obal jeho obsahu (predvolene `.pb-column__content`), pri vlastnom prefixe použite príslušnú triedu.

Tieto štyri premenné menia iba rozpoznávanie elementov. Triedy pridávané pri vložení nových blokov (`section_default_class`, `container_default_class`, `row_default_class`, `column_default_class`) a prefixy šírok stĺpcov (`me.column.valid_prefixes`) nastavujte naďalej v `pbCustomSettings`, ako v nasledujúcom príklade.

## Podporný JavaScript kód

Ak potrebujete vlastný podporný JavaScript súbor (viď vyššie spomínaný `pagesupport.js`), môžete vytvoriť súbor `/components/INSTALL_NAME/admin/pagesupport-custom.js`, ktorý ak existuje načíta sa po súbore `pagesupport.js`. Môžete tak doplniť vlastné funkcie, alebo upraviť štandardné existujúce funkcie z [pagesupport.js](../../../../src/main/webapp/admin/webpages/page-builder/scripts/pagesupport.js).

Môžete upraviť napríklad zoznam farieb, triedy nových blokov alebo šírku pre rôzne zariadenia. Selektory riadkov a stĺpcov pre vlastný grid nastavte cez `pageBuilderGridRowSelector` a `pageBuilderGridColumnSelector`. Nasledujúci kód je ukážkový, vložte ho do súboru `pagesupport-custom.js`:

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
 * Customize tab menu in style dialog
 * @param {Object} me - page builder instance
 * @param {JSON} tabMenu - tab menu object
 * @returns {JSON} modified tab menu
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

Okno **Štýl** zobrazuje vlastnosti v samostatne rozbaľovacích skupinách. Funkcia `pbBuildTabMenu` dostáva pôvodnú konfiguráciu `tabs` a `items`: `visible: false` skryje skupinu alebo všetky skupiny danej karty, `name` zmení nadpis skupiny a vlastné poradie položiek sa zachová. Ak poradie nezmeníte, použije sa nové predvolené poradie začínajúce identifikáciou. Prázdne skupiny, napríklad animácie bez ovládacích prvkov, sa nezobrazujú. Pri otvorení sa rozbalí skupina `10` (Identifikácia), prípadne prvá dostupná skupina.

## Vlastné funkcie pre čistenie HTML kódu

Ak je to potrebné môžete pridať vlastnú funkciu pre čistenie HTML kódu po vložení z Microsoft Office alebo pri získaní HTML kódu. Upozorňujeme, že funkcia `wysiwygGetCallback` sa môže volať viackrát, nemusí ísť len o finálne získanie HTML kódu pred uložením stránky. Zároveň platí, že editor stránok modifikuje HTML kód, entity a podobne, je teda vhodné čistenie HTML kódu a náhradu znakov/entít vykonať aj vo funkcii `wysiwygGetCallback`.

```javascript
/**
 * Callback function to modify pasted HTML from word before it is inserted into editor
 * @param {*} html - pasted HTML code
 * @param {*} editor - editor instance
 * @returns
 */
window.afterPasteFromWordCallback = function(html, editor) {
    if (window.location.pathname == "/test-stavov/page-builder/style-test-osk.html") {
        console.log("afterPasteFromWordCallback called, html=", html, "editor=", editor);
        //custom code to modify pasted html from word before it is inserted into editor
    }
    return html;
};

/**
 * Callback function to modify HTML code from editor before it is returned from get() method of wysiwyg field type
 * @param {*} html - HTML code from editor
 * @param {*} conf - configuration
 * @returns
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

Po vložení bloku do stránky sa nastaví do atribútu `data-pb-id` cesta k HTML súboru bloku kódovaná cez `Base64`. Pomocou hodnoty teda viete nájsť cez vyhľadávanie v administrácii všetky stránky, ktoré obsahujú daný blok. Môžete tak ľahko zistiť, kde sa používa určitý blok v prípade jeho úpravy.

Cestu k HTML súboru z atribútu viete získať cez JavaScript funkciu `atob()`, napríklad:

```JavaScript
atob("c2VjdGlvbi8wMC1aYWtsYWRuZS1wcnZreS9DaXRhdF92MQ==");
'section/00-Zakladne-prvky/Citat_v1'
```

Pre bloky z karty Základné sa ako ID používa výraz typu `pb-basic-2.1`, kde prvé číslo je typ bloku (0=stĺpec, 1=kontajner, 2=sekcia, 4=content) a druhé číslo je poradové číslo bloku v zozname.

ID bloku sa nastaví na vložený element, teda napríklad na `section`, `div` kontajner a podobne podľa typu bloku. Nie je nastavený na celú vloženú štruktúru, ale len na vložený element.
