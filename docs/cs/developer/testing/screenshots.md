# Generování snímků obrazovky dokumentace

Snímky obrazovky (```screenshot```) pro manuál/dokumentaci je třeba generovat automatizovaně, aby je bylo možné kdykoli znovu vygenerovat (např. po změně designu). Pro jejich generování je využit CodeceptJS framework používaný pro automatizované testování. Skripty jsou tedy velmi podobné těm pro testování.

Pro potřeby dokumentace existují speciální funkce:

- ```Document.screenshot(screenshotFilePath, width, height)``` - ​​pořídí snímek celé obrazovky, parametry ```width``` a ```height``` jsou volitelné.
- ```Document.screenshotElement(selector, screenshotFilePath, width, height)``` - ​​pořídí snímek elementu podle zadaného ```selector``` parametru.
- ```Document.screenshotAppEditor(docId, path, callback, width, height)``` - ​​pořídí snímek nastavení aplikace v editoru (např. galerie).

Například při nastavení `CODECEPT_LNG=sk` se snímek s cestou `/redactor/webpages/domain-select.png` uloží do `docs/sk/redactor/webpages/domain-select.png`.

[Příklad](../../../../src/test/webapp/screenshots/generator/manual-redactor.js) scénáře pro pořízení snímků obrazovky:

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

Snímky obrazovky vygenerujete následujícím příkazem:

```shell
cd src/test/webapp
# Vygenerovať všetky snímky
npm run scr
# Spustiť jeden súbor
npm run scr screenshots/generator/manual-sysadmin.js
# Spustiť scenáre so značkou @current
npm run scr:current
```

## Snímky ze stávajících E2E testů

Volání `Document.screenshot()` a `Document.screenshotElement()` můžete přidat i do existujícího scénáře E2E a jeho název označit `@screenshot`. Obrázky se ukládají pouze u `CODECEPT_SCREENSHOTS=true` ; samotné označení slouží k výběru scénářů. Při běžném běhu se snímky dokumentace nepřepisují.

Následující příkazy vytvoří ve všech třech jazycích snímky AI nástrojů, dovedností, importu z GitHubu, četu (včetně četu v editoru), nastavení a statistik. Vyžadují spuštěnou lokální instanci WebJETu.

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

Scénáře používají běžné testovací přihlášení. Každý běh nastaví jazyk administrace i ukázkových textů pomocí `CODECEPT_LNG` a uloží obrázky do `docs/<jazyk>/redactor/ai/`. Bez nastavené hodnoty se používá `sk`.

Test katalogu nahrazuje odpovědi GitHubu ukázkovými soubory a vytváří pouze záznamy s jedinečným prefixem `catalog-autotest-`. Jeho závěrečný scénář je odstraní a má také označení `@screenshot`, proto jej při filtrování nevynechejte. Čet používá ukázkové odpovědi AI i nástrojů, takže generování obrázků nevolá poskytovatele AI ani nevytváří webovou stránku. Katalog nástrojů se načítá ze spuštěné aplikace. Snímky zachycují skutečné rozhraní s reprodukovatelnými testovacími údaji.

## Úprava CSS stylů

V některých případech při pořízení snímku elementu je vhodné mít zobrazenou větší část (okraje), případně elementu nastavit vhodnou CSS třídu (např. pro orámování elementu). Z automatizovaného testu lze provést JavaScript kód v kontextu stránky. Příklad je v testu [manual-redactor.js](../../../../src/test/webapp/screenshots/generator/manual-redactor.js):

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

kde pro pole A i pole B v editoru je nastaveno odsazení shora a dolů. Pro pole B je nastaveno větší odsazení z dolů, jelikož na snímek chceme mít zobrazeno i výběrové pole a jeho hodnoty.

## Porovnání obrázků

Často GIT označí obrázek za změněn, i když vypadá na pohled stejně. Můžete spustit skript [rm-same-images.sh](../../../../src/test/webapp/rm-same-images.sh), který pomocí nástroje ImageMagick porovná nový a původní obrázek. Pokud je rozdíl menší než 1%, tak obrrázek vrátí do původního stavu. Ve složce `/build/images-diff` jsou vytvořeny obrázky se zvýrazněním změn.
