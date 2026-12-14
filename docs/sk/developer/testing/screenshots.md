# Generovanie snímkov obrazovky dokumentácie

Snímky obrazovky (```screenshot```) pre manuál/dokumentáciu je potrebné generovať automatizovane, aby ich bolo možné kedykoľvek znova vygenerovať (napr. po zmene dizajnu). Pre ich generovanie je využitý CodeceptJS framework používaný pre automatizované testovanie. Skripty sú teda veľmi podobné tým pre testovanie.

Pre potreby dokumentácie existujú špeciálne funkcie:

- ```Document.screenshot(screenshotFilePath, width, height)``` - vytvorí snímku celej obrazovky, parametre ```width``` a ```height``` sú voliteľné.
- ```Document.screenshotElement(selector, screenshotFilePath, width, height)``` - vytvorí snímku elementu podľa zadaného ```selector``` parametra.
- ```Document.screenshotAppEditor(docId, path, callback, width, height)``` - vytvorí snímku nastavenia aplikácie v editore (napr. galérie).

Napríklad pri nastavení `CODECEPT_LNG=sk` sa snímka s cestou `/redactor/webpages/domain-select.png` uloží do `docs/sk/redactor/webpages/domain-select.png`.

[Príklad](../../../../src/test/webapp/screenshots/generator/manual-redactor.js) scenára pre vytvorenie snímkov obrazovky:

```javascript
Feature('manual-redactor');

Before(({ I, login }) => {
    login('admin');
});

Scenario('web-pages-list', ({ I, DT, Document }) => {
    I.amOnPage("/admin/v9/webpages/web-pages-list/");

    // Výber domény
    I.click("div.js-domain-toggler div.bootstrap-select button");
    Document.screenshot("/redactor/webpages/domain-select.png", 1280, 220);
    I.click("div.js-domain-toggler div.bootstrap-select button");

    // Systémový priečinok
    I.clickCss("#pills-system-tab");
    DT.waitForLoader();
    Document.screenshotElement("div.tree-col", "/redactor/webpages/system-folder.png", 1280, 300);

    // Nastavenia aplikácie Galéria
    Document.screenshotAppEditor(45926, "/redactor/apps/gallery/editor-dialog.png", function(Document, I, DT, DTE) {
        // Otvoriť prvú kartu
        I.clickCss("#tabLink1");
    }, 1280, 800);
});
```

Snímky obrazovky vygenerujete nasledovným príkazom:

```shell
cd src/test/webapp
# Vygenerovať všetky snímky
npm run scr
# Spustiť jeden súbor
npm run scr screenshots/generator/manual-sysadmin.js
# Spustiť scenáre so značkou @current
npm run scr:current
```

## Snímky z existujúcich E2E testov

Volania `Document.screenshot()` a `Document.screenshotElement()` môžete pridať aj do existujúceho E2E scenára a jeho názov označiť `@screenshot`. Obrázky sa ukladajú iba pri `CODECEPT_SCREENSHOTS=true`; samotné označenie slúži na výber scenárov. Pri bežnom behu sa snímky dokumentácie neprepisujú.

Nasledujúce príkazy vytvoria vo všetkých troch jazykoch snímky AI nástrojov, zručností, importu z GitHubu, četu (vrátane četu v editore), nastavení a štatistík. Vyžadujú spustenú lokálnu inštanciu WebJETu.

```shell
cd src/test/webapp
export CODECEPT_URL='http://iwcm.interway.sk' CODECEPT_SHOW=false CODECEPT_SCREENSHOTS=true
for lang in sk cs en; do
    export CODECEPT_LNG="$lang"
    for test in ai-tools catalog-import chat-quick-search chat-window; do
        npx codeceptjs run "tests/ai/$test.js" --grep '@screenshot' || exit 1
    done
    npx codeceptjs run --override '{"tests":"./screenshots/generator/ai/*.js"}' --grep 'AI Chat documentation screenshots|ai-stats screenshots|ai-assistants (table screenshots|token limits screenshot)' || exit 1
done
```

Scenáre používajú bežné testovacie prihlásenie. Každý beh nastaví jazyk administrácie aj ukážkových textov pomocou `CODECEPT_LNG` a uloží obrázky do `docs/<jazyk>/redactor/ai/`. Bez nastavenej hodnoty sa používa `sk`.

Test katalógu nahrádza odpovede GitHubu ukážkovými súbormi a vytvára iba záznamy s jedinečným prefixom `catalog-autotest-`. Jeho záverečný scenár ich odstráni a má tiež označenie `@screenshot`, preto ho pri filtrovaní nevynechajte. Čet používa ukážkové odpovede AI aj nástrojov, takže generovanie obrázkov nevolá poskytovateľa AI ani nevytvára webovú stránku. Katalóg nástrojov sa načítava zo spustenej aplikácie. Snímky zachytávajú skutočné rozhranie s reprodukovateľnými testovacími údajmi.

## Úprava CSS štýlov

V niektorých prípadoch pri vytvorení snímky elementu je vhodné mať zobrazenú väčšiu časť (okraje), prípadne elementu nastaviť vhodnú CSS triedu (napr. na orámovanie elementu). Z automatizovaného testu je možné vykonať JavaScript kód v kontexte stránky. Príklad je v teste [manual-redactor.js](../../../../src/test/webapp/screenshots/generator/manual-redactor.js):

```javascript
Scenario('custom-fields', async({ I, Document }) => {

    I.executeScript(function() {
        $('div.DTE_Action_Edit div.DTE_Field_Name_fieldA').css("padding-top", "10px");
        $('div.DTE_Action_Edit div.DTE_Field_Name_fieldA').css("padding-bottom", "10px");
        $('div.DTE_Action_Edit div.DTE_Field_Name_fieldB').css("padding-top", "10px");
        $('div.DTE_Action_Edit div.DTE_Field_Name_fieldB').css("padding-bottom", "175px");
    });

    Document.screenshotElement("div.DTE_Action_Edit div.DTE_Field_Name_fieldA", "/frontend/webpages/customfields/webpages-text.png");

    I.click("div.DTE_Action_Edit div.DTE_Field_Name_fieldB button.dropdown-toggle")
    Document.screenshotElement("div.DTE_Action_Edit div.DTE_Field_Name_fieldB", "/frontend/webpages/customfields/webpages-select.png");
    I.pressKey('Escape');
});
```

kde pre pole A aj pole B v editore je nastavené odsadenie z hora a dola. Pre pole B je nastavené väčšie odsadenie z dola, keďže na snímku chceme mať zobrazené aj výberové pole a jeho hodnoty.

## Porovnanie obrázkov

Často GIT označí obrázok za zmenený, aj keď vyzerá na pohľad rovnako. Môžete spustiť skript [rm-same-images.sh](../../../../src/test/webapp/rm-same-images.sh), ktorý pomocou nástroja ImageMagick porovná nový a pôvodný obrázok. Ak je rozdiel menší ako 1% tak obrrázok vráti do pôvodného stavu. V priečinku `/build/images-diff` sú vytvorené obrázky so zvýraznením zmien.
