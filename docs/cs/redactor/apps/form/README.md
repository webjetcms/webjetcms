# Seznam formulářů

Aplikace formuláře slouží pro pokročilou správu formulářů. Každá web stránka může obsahovat formulář, který návštěvník vyplní. Mohou to být žádosti o pracovní místo, žádosti o podrobnější informace a podobně.

Formuláře mohou být odeslány na email adresu, přičemž v email zprávě formulář vypadá stejně jako na web stránce, lze jej vytisknout a dále zpracovat.

Navíc všechny formuláře se ukládají do databáze, v administrační části Web JET je možné se k nim kdykoli vrátit. Položky ve formulářích lze pořádat podle libovolného sloupce a exportovat do programu MS Excel.

Máte-li právo upravovat pouze vybrané stránky nebo složky, přístup k vícekrokovému formuláři určuje stránka posledního odeslání. Před prvním odesláním nebo pokud při poslední odpovědi chybí ID stránky, formulář uvidíte, pokud můžete upravovat alespoň jednu stránku, na které je vložen.

Jako autor můžete nový formulář nebo jeho kopii upravovat hned po vytvoření, ještě před vložením na stránku. Toto právo platí, dokud formulář nemá žádné odpovědi.

![](detail.png)

V seznamu formulářů se pro [víceleté formuláře](../multistep-form/README.md) zobrazuje také sloupec Trvání vyplnění, který zobrazuje jak dlouho trvalo vyplnění formuláře uživatelem (čas od jeho zobrazení po odeslání).

Klepnutím na ikonu oka můžete formulář zobrazit do podoby, v jaké je na webové stránce a vytisknout jej.

V editaci formuláře můžete měnit pole poznámka (ve kterém si můžete evidovat zpracování/stav formuláře). Jednotlivá vyplněná pole jsou pouze pro čtení, nelze je po odeslání měnit. V kartě Položky formuláře jsou jednotlivé položky vyplněného formuláře, v kartě Osobní údaje, Kontaktní údaje a Volitelná pole jsou údaje uživatele, který formulář odeslal (pokud byl při jeho odeslání přihlášen).

![](detail-editnote.png)

Vymazáním všech odeslaných záznamů v detailu formuláře se nevymaže jeho definice, nastavení ani položky.

Tlačítko **Smazat** v seznamu formulářů odstraní odeslané záznamy. Pokud formulář používá web stránka se zapnutým zobrazováním nebo obsahuje data v archivu, jeho nastavení, kroky, položky a podmínky zůstanou zachovány.

Pokud formulář nepoužívá žádná zobrazovaná stránka a nemá data v archivu, smaže se celý včetně nastavení, kroků, položek a podmínek. Notifikace potvrdí úplné odstranění.

Vymazání formuláře ze seznamu archivů odstraní pouze jeho archivní záznamy. Nastavení a položky se zachovají, pokud formulář zůstává v aktivním seznamu nebo jej používá zobrazovaná stránka.

## Vytvoření formuláře

Formulář nejjednodušeji vytvoříte kliknutím na ikonu Přidat a nastavením jeho základních parametrů v kartě Základní. Vytvoříte tak nový formulář typu [Vícekrokový formulář](../multistep-form/README.md). Následně můžete k formuláři přidat jednotlivé položky formuláře (textová pole, zaškrtávací pole, výběrová pole a podobně) kliknutím na název vytvořeného formuláře v tabulce a přechodem do karty [Položky formuláře](../multistep-form/README.md).

<div class="video-container">
    <iframe width="560" height="315" src="https://www.youtube.com/embed/XRnwipQ-mH4" title="YouTube video player" frameborder="0" allow="accelerometer; autoplay; clipboard-write; encrypted-media; gyroscope; picture-in-picture" allowfullscreen></iframe>
</div>

### Duplikování formuláře

Označený vícekrokový formulář můžete v seznamu formulářů duplikovat. Při duplikování zadejte nový unikátní název formuláře. Do nového formuláře se zkopírují jeho nastavení, všechny kroky a položky formuláře; původní odeslané záznamy se nekopírují.

### Karta Základní

![](edit-tab-basic.png)

- **Název formuláře** - unikátní název formuláře.
- **Email adresa příjemce** - seznam příjemců emailu. Může obsahovat více příjemců oddělených čárkou.
  - **Upozornění:** z důvodu zamezení odesílání emailů přes systém na cizí adresy (`mail relay server`) kontroluje systém, zda zadaná cílová email adresa se nachází v těle původní stránky, nebo v nastaveních formuláře. Pokud tedy emailovou adresu dynamicky měníte, musí se nacházet v těle stránky ve které je formulář vložen.
- **Typ formuláře** - určuje detekovaný typ formuláře, podle kterého se zobrazí dostupné možnosti nastavení. Pro nové formuláře je vždy nastaven typ Vícekrokový formulář.

Formuláři lze nastavit další nepovinné parametry, které ovlivní jeho zpracování.

### Karta - Nastavení

![](edit-tab-settings-basic.png)

- **Přesměrování po vyplnění** - url adresa, na kterou se má provést přesměrování po uložení formuláře. Není-li zadáno, přesměruje se na původní stránku.
- **Přesměrování po chybě** - stránka, kterou návštěvník uvidí, pokud se formulář nepodaří odeslat.
  V klasickém formuláři můžete pro obě přesměrování zadat lokální cestu, například `/dakujeme/`, nebo adresu na [povolené externí doméně](../../../install/config/README.md#povolené-domény-pro-přesměrování). Při přesměrování na externí stránku WebJET přidá k zadané adrese pouze stav odeslání. Při prázdné nebo neplatné cestě se návštěvník po běžném odeslání vrátí na původní stránku nebo na úvodní stránku webu.
- **Zobrazit obsah bez přesměrování** - u vícekrokového formuláře zobrazí po úspěšném odeslání obsah webové stránky z pole **Přesměrování po vyplnění** nebo **Přesměrování po chybě** místo přednastavené hlášky. Návštěvník zůstane na stejné URL adrese. Pokud nemá oprávnění k zobrazení této webové stránky, formulář se odešle a zobrazí se přednastavená hláška o úspěšném odeslání. Ve výchozím nastavení je vypnuto. Při zapnutí je pole **Přesměrování po vyplnění** povinné.
- **Ulož kopii jako PDF** - pokud je nastaveno na `true`, tak systém po uložení formuláře vygeneruje i jeho PDF verzi do adresáře ```/WEB-INF/formfiles/ID_FORMULARU_pdf.pdf```, přičemž hodnota ```ID_FORMULARU``` je ```id``` formuláře v databázi.
- **Umožni pouze jedno odeslání** - pokud je přihlášený uživatel a toto pole je nastaveno na hodnotu ```true```, tak pokud již daný uživatel formulář odeslal, systém mu nedovolí další odeslání. Formulář se takto bude v databázi od jednoho uživatele nacházet jen jednou.
- **Přepiš starší odeslání** - pokud je přihlášený uživatel a toto pole je nastaveno na hodnotu ```true```, tak pokud již daný uživatel formulář odeslal, bude jeho hodnota přepsána novou verzí. Formulář se takto bude v databázi od jednoho uživatele nacházet jen jednou.
- **Vyžadovat potvrzení souhlasu emailem** - aktivuje režim [potvrzení emailové adresy](#nastavení-potvrzení-emailové-adresy).
- **Poslat formulář jako přílohu do e-mailu** - zapnutím se formulář do emailu přiloží jako příloha ve formátu HTML.
  - **Název přílohy formuláře** - název přílohy ve formátu HTML.
- **Šifrovací klíč** - veřejný klíč pro šifrování hodnot a HTML podoby odeslaného formuláře v databázi. Vytvoření páru klíčů, nastavení a dešifrování dat popisuje [Šifrování formulářů](encryption.md). Odeslaný email a generovaná PDF kopie obsahují čitelné vyplněné hodnoty.
- **Doc id stránky, na které se formulář nachází** - doc ID stránky na které se formulář nachází. Standardně se systém tuto stránku snaží určit na základě ```refereru```, nebo posledně zobrazené stránky v `session`. Pro přesné určení lze zadat tuto hodnotu. Pokud není zadaná WebJET ji automaticky doplní při zobrazení formuláře.
- **Doc id notifikace pro uživatele** - pokud je nastaveno na hodnotu některé web stránky, tak po úspěšném uložení formuláře je na email návštěvníka (z pole email/e-mail) zaslán email s textem dané web stránky. Může se jednat například o poděkování za vyplnění formuláře, nebo další instrukce postupu.
- **Doc id stránky s verzí pro email** - doc ID stránky, jejíž obsah se použije k vytvoření emailové podoby formuláře. Pokud je zadaná hodnota `none`, určení stránky pro email se nepoužije. Pokud hodnota není zadaná vůbec, použije se hodnota parametru ```useFormDocId```. U vícekrokového formuláře můžete v obsahu zvolené stránky použít značku ve tvaru `!identifikator-polozky!` ; při odeslání se nahradí hodnotou příslušné [položky formuláře](../multistep-form/README.md#značky-hodnot-položek). Obsah a CSS styly stránky se použijí také pro uloženou HTML podobu a PDF verzi formuláře. Pokud zvolená stránka neexistuje, použije se standardní zobrazení formuláře.

### Karta - Email

![](edit-tab-settings-email.png)

- **Příjemce kopie emailu** - seznam email adres oddělených čárkami na které má být zaslána kopie emailu.
- **Neviditelní příjemci** - seznam email adres oddělených čárkami na které má být zaslána skrytá kopie emailu.
- **Odpovědět na e-maily** - emailová adresa, na kterou má být zaslána odpověď na email (nastavuje email hlavičku `Reply-To`).
- **Předmět emailu** - předmět emailu odeslaného formuláře pro administrátora. Není-li vyplněno automaticky se použije podle jména web stránky na které se formulář nachází.
- **Odeslat email jako text bez formátování** - pokud zaškrtnete je email odeslán jako neformátovaná text verze (ve formátu jméno pole: hodnota), jinak je odeslán jako formátovaný HTML text v podobě jak je zobrazen na web stránce.
- **Odstraň diakritiku** - standardně se použije kódování znaků stejné jako má web stránka. Zapnutím se diakritika odstraní a text emailu bude bez diakritiky.
- **Přidat technické informace** - pokud zaškrtnete přidají se do emailu i technické informace (název stránky, adresa stránky, datum a čas odeslání, informace o prohlížeči).
- **Text na začátku e-mailu** - text, který se přidá do emailu před pole formuláře.
- **Text na konci e-mailu** - text, který se přidá do emailu za pole formuláře.
- **Hlavička emailu** - pokud má vygenerovaný email obsahovat speciální hlavičku je možné do tohoto pole zadat čárkou oddělený seznam názvů polí, jejichž hodnoty se nastaví do hlavičky.

!>**Upozornění:** formulář očekává následně pojmenovaná pole pro správné nastavení emailu odesílatele a jeho jména:

- ```email / e-mail``` - ​​pole určující emailovou adresu odesílatele emailu. Pokud se jedná o kontaktní formulář je ideální pokud se takto jmenuje přímo pole, kde návštěvník stránky zadává email.
- ```name / firstname / lastname / meno / priezvisko / jmeno / prijmeni``` - ​​pole určující jméno odesílatele emailu. Pokud se jedná o kontaktní formulář je ideální pokud se takto jmenuje přímo pole, kde návštěvník stránky zadává své jméno.

### Karta - Pokročilé

![](edit-tab-settings-advanced.png)

- **Řádkové zobrazení** - umožní vkládat pole do formuláře v řádkovém zobrazení. Nový řádek vytvoříte vložením pole Nový řádek.
- **Přidat CSS třídy** - seznam CSS tříd, které se přidají do obalového elementu formuláře při jeho zobrazení.
- **Přidat CSS styly** - čárkou oddělený seznam souborů s CSS styly, které se přidají k zobrazenému formuláři.
- **Způsob přesměrování** - typ přesměrování po zpracování formuláře.
  - Pokud není hodnota zadaná tak se formulář zpracuje a následně se provede přesměrování na zadanou stránku s nastaveným parametrem stavu odeslání (např.`formSend=true`).
  - Při hodnotě `forward` se formulář interně předá cílové stránce. V prohlížeči zůstane adresa `/formmail.do`. Cílem může být virtuální adresa stránky WebJETu, adresa typu `/showdoc.do?docid=42` nebo cesta povolená v `formMailAllowedForwardPaths`. Cíl obdrží původní pole formuláře, běžné parametry adresy i hodnoty z interceptoru. Cíl přesměrování a stav `formsend` určuje server.
  - Hodnota ```addParams``` provede přesměrování na cílovou stránku s přidáním jednotlivých parametrů do URL. V takovém případě přesměrování provede prohlížeč a v adresním řádku zůstane adresa cílové stránky. Jelikož ale parametry jsou přidány do URL adresy je limitován jejich počet délkou URL což je standardně 2048 znaků.
- **Interceptor před odesláním emailu** - hodnota je název třídy, která **musí implementovat interface `AfterSendInterceptor`**. Po odeslání emailu se provede kód z této třídy. Používá se u starší verze formulářů odesílaných na URL adresu `/formMailAction.do`.
- **Zpracovatel formulářů** - hodnota je název třídy, která musí implementovat interface [FormProcessorInterface](../../../../../src/main/java/sk/iway/iwcm/components/multistep_form/support/FormProcessorInterface.java). Třída zajistí zpracování kroků formuláře dle vlastní logiky. Příkladem je třída [FormEmailVerificationProcessor](../../../../../src/main/java/sk/iway/iwcm/components/multistep_form/support/FormEmailVerificationProcessor.java), která zajistí odeslání ověřovacího kódu na email a jeho verifikaci. Používá se u vícekrokových formulářů.
- **Maximální velikost souboru** - maximální velikost jednoho nahrávaného souboru v bajtech.
- **Maximální kombinovaná velikost souboru** - maximální velikost všech nahraných souborů v bajtech.
- **Povolené přípony** - čárkou oddělený seznam povolených přípon nahrávaných souborů. `jpg,png,pdf,docx`.
- **Maximální výška (pro obrázky)** - maximální výška nahrávaného obrázku v pixelech.
- **Maximální šířka (pro obrázky)** - maximální šířka nahrávaného obrázku v pixelech.

## reCAPTCHA

V editoru stránky otevřete nastavení položky **CAPTCHA**. Do pole **ReCaptcha Site Key** vložte veřejný klíč pro svůj web a do pole **ReCaptcha Secret** příslušný tajný klíč. Potvrzením dialogu uložíte hodnoty do konfigurace WebJET CMS jako `reCaptchaSiteKey` a `reCaptchaSecret`. Změna ovlivní i ostatní formuláře, které používají stejnou konfiguraci.

## CSS styly pro email a PDF

Při přípravě HTML emailu z klasického nebo vícekrokového formuláře WebJET načte CSS styly stránky použité pro email. Velké CSS soubory webu zvětšují i ​​odesílanou zprávu. Designér může připravit menší soubory obsahující pouze styly potřebné k zobrazení vyplněného formuláře.

Pro každý CSS soubor WebJET nejprve hledá soubor s příponou `-email.css` ve stejné složce. Například:

| CSS soubor šablony | Přednostně použitá verze pro email |
| --- | --- |
| `/templates/orange/dist/css/main.css` | `/templates/orange/dist/css/main-email.css` |
| `/templates/orange/dist/css/theme.css` | `/templates/orange/dist/css/theme-email.css` |

Pokud verze `*-email.css` existuje, nahradí původní soubor. Pokud neexistuje, načte se původní CSS. Toto pravidlo se vyhodnocuje samostatně pro hlavní a druhořadé CSS šablony, soubory z konfigurační proměnné `editorEditorCss` a dodatečné CSS předané z nastavení formuláře. Náhrada jednoho souboru nevypne ostatní styly, proto připravte menší verze pro všechny velké CSS soubory, které formulář používá.

Obsah vybraných souborů se vloží do emailu a PDF podkladu přes značku `<style>`. Uložená HTML podoba formuláře odkazuje na stejné soubory značkami `<link>`, proto je ponechte dostupné i po odeslání formuláře. Úpravu emailových CSS ověřte i při zobrazení uloženého formuláře a jeho PDF verze. Zobrazení formuláře na webové stránce nadále používá původní CSS.

Pokud stránka nemá dostupnou šablonu, použije se `/css/email.css` ; pokud ani tento soubor neexistuje, použije se soubor z konfigurační proměnné `editorPageCss`. Při odesílání jako čistý text se CSS nepřidává.

## Nastavení potvrzení emailové adresy

Formuláři lze nastavit **potvrzení e-mailové adresy** ( ```double opt-in``` ). Dosáhnete tak potvrzení odeslání formuláře kliknutím na odkaz v e-mailu a tedy **ověříte**, že návštěvník, který formulář vyplnil, zadal **skutečně platnou e-mailovou adresu**.

Pro zapnutí potvrzení emailové adresy je třeba nastavit:

1. Ve vlastnostech formuláře, konkrétně v rozšířených nastaveních ![](advanced-settings.png) je třeba zvolit možnost **Vyžadovat potvrzení souhlasu e-mailem**. ![](checkbox-confirmation.png)
2. Vytvořit stránku pro potvrzení souhlasu, v ní musí být vložena aplikace `!INCLUDE(sk.iway.iwcm.components.form.DoubleOptInComponent)!`, která souhlas na základě parametrů v databázi potvrdí. Stránka může být použita pro více různých formulářů, může mít URL adresu například `/potvrdenie-double-optin/`.
3. Vytvořit stránku s textem e-mailu např. "Pro potvrzení platnosti email adresy klikněte na následující odkaz" a vložit odkaz na stránku, kde bude potvrzení souhlasu. Odkaz musí obsahovat parametry `!FORM_ID!,!OPTIN_HASH!`, tzn. `/potvrdenie-double-optin/?formId=!FORM_ID!&hash=!OPTIN_HASH!`. ID této stránky nastavit do pole ```Doc ID``` oznámení pro uživatele.

Po kliknutí na odkaz v emailu se ve formuláři nastaví pole Datum potvrzení souhlasu, tak umíte identifikovat formuláře, které mají souhlas potvrzen. Zároveň formuláře, které nemají potvrzený souhlas, jsou zobrazeny červenou barvou.

![](forms-list.png)

## Nastavení potvrzení zaslaným kódem

Pro ochranu formulářů lze nastavit i potvrzení zaslaným kódem. Po vyplnění prvního kroku formuláře je na zadanou emailovou adresu odeslán kód, který je třeba zadat ve druhém kroku formuláře pro jeho úspěšné odeslání.

V nastavení formuláře v kartě Pokročilé je třeba do pole Zpracovatel formulářů zadat hodnotu `sk.iway.iwcm.components.multistep_form.support.FormEmailVerificationProcessor`. Tento zajistí odeslání kódu na email a jeho verifikaci ve druhém kroku.

![](form-step-email-verification-advanced.png)

V položkách formuláře v prvním kroku zadejte pole, která potřebujete pro vyplnění formuláře včetně pole pro emailovou adresu.

![](form-step-email-verification-1.png)

Následně ve druhém kroku přidáte položku typu Ověřovací kód, která zajistí zobrazení vstupního pole pro zadání kódu a jeho verifikaci při odeslání formuláře.

![](form-step-email-verification-2.png)

Pokud potřebujete implementovat podobnou funkčnost, ale s jinou logikou, pak v části Programování zákaznických aplikací je více technických informací o možnosti implementace [vlastního zpracovatele formuláře](../../../custom-apps/apps/multistep-forms/README.md), který zajistí požadovanou funkcionalitu.

## Událost při odeslání formuláře

Po odeslání formuláře přes AJAX je publikována událost `WJ.formSubmit`, na kterou lze poslouchat. jako:

```javascript
    window.addEventListener("WJ.formSubmit", function(e) { console.log("DataLayer, submitEvent: ", e); dataLayer.push({"formSubmit": e.detail.formDiv, "formSuccess": e.detail.success}); });
```

## Export dat

Formulářové záznamy lze exportovat do formátu ```xlsx``` a ```csv```. V kartě Pokročilé lze nastavit následující možnosti exportu:

- Aktuálně vyfiltrovaná data - máte-li v tabulce data filtrována podle určitého sloupce exportují se pouze tyto údaje.
- Všechna data - exportují se všechna data bez ohledu na nastavený filtr v zobrazené tabulce.
- Zatím neexportovaná data - exportují se pouze data, která zatím nebyla exportována (mají prázdnou hodnotu ve sloupci Datum posledního exportu). Můžete tak snadno postupně exportovat jen nově přidaná data.
- Pouze označené řádky - exportují se pouze označené řádky v tabulce.

Po exportu se automaticky nastaví sloupec Datum posledního exportu na aktuální datum a čas.

![](export-advanced.png)

## Možné konfigurační proměnné

- ```sendMailSaveEmail``` - ​​pokud je nastaveno na ```true```, emaily z klasických i vícekrokových formulářů se místo SMTP odeslání uloží jako soubory `.eml`. Pokud se zápis nezdaří, formulář oznámí chybu odeslání.
- ```sendMailSaveEmailPath``` - ​​adresář pro ukládání souborů `.eml`, ve výchozím nastavení ```/WEB-INF/tmp/emails```. Pro vývojové prostředí můžete nastavit například ```/files/protected/emails```; adresář musí být zapisovatelný. U ```useSMTPServer=false``` zůstává zachováno přednostní odložené odeslání emailu.
- `formMailAllowedForwardPaths` - přesné lokální cesty pro interní přesměrování mimo stránky WebJETu. Ve výchozím nastavení je seznam prázdný. Pokud například vlastní aplikace zpracovává POST na adrese `/spring/thanks?view=receipt`, zadejte `/spring/thanks`. Více cest oddělte čárkou. Při nepovoleném cíli se po úspěšném odeslání zobrazí poslední navštívená stránka nebo úvodní stránka, pokud v relaci chybí ID stránky.
- ```formmailAllowedRecipients``` - ​​Seznam koncových částí email adres na které je možné odeslat formuláře, například: ```@interway.sk,podpora@demo.webjet.sk```. Standardně prázdné, což znamená, že formulář lze odeslat na libovolnou adresu
- ```formMailEncoding``` - ​​znaková sada pro odesílání emailů z formulářů. Standardně nastaveno na prázdnou hodnotu, což znamená, že se použije stejné kódování znaků jako je nastaveno pro web stránky.
- ```spamProtection``` - ​​pokud je nastaveno na ```true```, bude zapnuta ochrana proti spamu ve formulářích. Standardně nastaveno na ```true```.
- ```spamProtectionJavascript``` - ​​pokud je nastaveno na ```all``` (budou chráněny všechny formuláře) nebo ```formmail``` (chráněny budou jen formuláře odesílány na email), budou formuláře chráněny ```javascriptom```, pro deaktivování funkce je třeba zadat ```none```. Standardně nastaveno na ```all```.
- ```spamProtectionSendInterval``` - ​​čas v sekundách během kterého není možné znovu odeslat formulář na email. Standardně nastaveno na 30.
- ```spamProtectionDisabledIPs``` - ​​seznam začátků IP adres oddělených čárkou (nebo znak `*` pro všechny), pro které je spam ochrana vypnuta.
- ```formMailSendPlainText``` - ​​pokud je nastaveno na ```true``` je email z formuláře odeslán jako čistý text (ne HTML formát).
- ```formMailRenderRadioCheckboxText``` - ​​pokud je nastaveno na ```true``` bude zobrazovat výběrová a zaškrtávací pole jako text ```[X]``` nebo ```[ ]```.
- ```formMailCropForm``` - ​​pokud je nastaveno na ```true``` bude se odesílat pouze část obalená do ```tagov``` form.
- ```formmailHttpsDomains``` - ​​Seznam domén oddělených čárkou, pro které se budou formuláře vždy odesílat přes zabezpečené httpS spojení.
- ```checkFormValidateOnInit``` - ​​Nastavení validace formuláře při jeho inicializaci, při nastavení na ```false``` se při zobrazení nevaliduje celý formulář, při nastavení na ```true``` se validuje.
- ```formMailFixedSenderEmail``` - ​​Je-li nastaveno na email adresu, použije se jako fixní hodnota emailu odesílatele. Na rozdíl od ```emailProtectionSenderEmail``` nenastaví původní email do pole ```reply-to```, takže odesílatel není žádný oznámen při chybném doručení (což kvůli bezpečnosti může být někdy zapotřebí).
- ```formmailShowClassicErrorMessage``` - ​​Pokud je nastaveno na ```true``` bude zobrazovat klasické validační hlášení formuláře nahoře nad formulářem namísto hlášení u jednotlivých polí.
- ```formmailScrollTopAfterSend``` - ​​Je-li nastaveno na ```true``` posune se stránka po odeslání na vrch formuláře (aby bylo vidět hlášení o odeslání).
- ```formmailResetFormAfterSend``` - ​​Pokud je nastaveno na ```true``` po úspěšném odeslání se vyčistí formulář.
- ```formmailSendUserInfoSenderName``` - ​​Pošle se jako jméno odesílatele v e-mailu při odesílání stránky podle zadaného ```formMailSendUserInfoDocId```. Pokud je prázdné, zašle se jméno autora stránky, jejíž obsah se posílá do e-mailu.
- ```formmailSendUserInfoSenderEmail``` - ​​Pošle se jako e-mail odesílatele v e-mailu při odesílání stránky podle zadaného ```formMailSendUserInfoDocId```. Pokud je prázdné, zašle se e-mail autora stránky, jejíž obsah se posílá do e-mailu.
