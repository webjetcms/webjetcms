# Formuláre

## Validácia pri opustení poľa

Kontrola textových polí pri strate fokusu je predvolene zapnutá. Konfiguračná premenná `multistepform_validateOnBlur` má predvolenú hodnotu `true`; nastavením na `false` kontrolu vypnete. Nastavenie platí pre všetky viackrokové formuláre.

Kontrola používa nastavenie **Povinné pole** a pred validáciou oreže úvodné a koncové medzery podľa nastavenia **Orezať medzery**. **Povolená hodnota** označuje [regulárne výrazy](../../../redactor/apps/form/regexps.md) vybrané v editore konkrétnej položky. Zadaná hodnota musí vyhovieť všetkým vybraným pravidlám. Ak nie je vybrané žiadne pravidlo, formát hodnoty sa touto kontrolou neoveruje.

Chyba sa zobrazí pri poli. Kontrola neukladá údaje ani nevolá spracovateľa. Úplná validácia vrátane podmienok prebehne pri odoslaní kroku.

Pre polia s nastavením **Povolené možnosti** odosielajte hodnotu možnosti. Viac zaškrtnutých možností odošlite ako pole reťazcov. Ak hodnota nepatrí medzi možnosti, služba `save-form` vráti HTTP 200 s kódom `VALIDATION_FAILED` a správou v `fieldErrors` pod identifikátorom poľa. Ak možnosť zanikla v už potvrdenom kroku, odpoveď obsahuje aj `errorStepId`. Klient môže načítať príslušný krok a zobraziť pri poli vrátenú správu.

Podmienky zobrazenia a povinnosti vyhodnotia odpovede `"SK"` a `["SK"]` rovnako. Pri viacerých vybraných možnostiach vynechajú prázdne hodnoty aj hodnoty tvorené iba medzerami. Ostatné spoja čiarkou v poradí odoslania. Napríklad pri `["", "SK", "CZ"]` porovnávajú text `SK,CZ`. Prázdny výber `[]` spĺňa podmienku **je prázdne**.

Pri zaškrtávacích poliach, rádiových tlačidlách a výberových zoznamoch server overuje hodnoty po nahradení [značiek šablóny](../../../redactor/apps/formsimple/README.md). Platí to pre samostatné polia, skupiny aj možnosti generované cez `${iterable}`. Ak má položka s ID `103` v šablóne `value="${itemId}"`, odošlite reťazec `"103"`. Pri automatickom dopĺňaní použite hodnotu z odpovede služby `autocomplete`.

Pre skupinu rádiových tlačidiel s rovnakým `name="${id}"` odošlite iba jednu hodnotu z viditeľných a povolených možností. Ak má napríklad samostatné rádiové tlačidlo hodnotu `home` a v šablóne `value="r-${value}"`, odošlite `"r-home"`. Ak atribút `value` chýba, prehliadač odošle `"on"`.

!> Ak výber ovplyvňuje zobrazenie alebo povinnosť iného poľa, **v šablóne ponechajte `value="${value}"`**. Pri výbere možnosti *Slovensko* uloží [editor podmienok](../../../redactor/apps/multistep-form/README.md#ako-vytvoriť-podmienku) jej nastavenú hodnotu `SK`. So šablónou `value="r-${value}"` však prehliadač odošle `r-SK` a podmienka **rovná sa** nebude splnená. Ak potrebujete odosielať `r-SK`, zadajte túto hodnotu priamo v časti **Povolené možnosti**. V existujúcich podmienkach potom znova vyberte možnosť *Slovensko* a zmeny uložte.

Server odmietne hodnoty zakázaných výberových polí. Atribút `disabled` na `<fieldset>` platí aj pre polia v jeho vnútri s výnimkou polí v prvom prvku `<legend>`.

Pre `<option value="SK">Slovensko</option>` odošlite `SK`. Ak atribút `value` chýba, odošlite text možnosti. Možnosť označená ako `disabled` alebo možnosť v zakázanej skupine `<optgroup disabled>` je neplatná.

Pri poli `<select multiple>` odošlite vybrané hodnoty ako pole reťazcov, napríklad `["SK", "CZ"]`. Po zrušení celého výberu odošlite `[]`. Formulár pri návrate na krok obnoví všetky vybrané možnosti vrátane hodnôt s čiarkou. Platí to pre možnosti zapísané priamo v HTML aj pre možnosti generované cez `${iterable}`.

Pri samostatnom zaškrtávacom poli odošlite presnú hodnotu atribútu `value` ako reťazec. Štandardný typ `suhlasPodmienky` očakáva `"true"`, typ `checkbox` používa hodnotu nastavenú redaktorom cez `${value}`. Ak v šablóne atribút `value` chýba, odošlite `"on"`. Nezaškrtnuté pole vynechajte. Pri povinnom poli takáto odpoveď neprejde validáciou.

Ak sa zmenila definícia potvrdeného kroku, napríklad redaktor zmazal samostatné rádiové tlačidlo, služba vráti HTTP 400 s kódom `FORM_STEP_UNCONFIRMED` a identifikátorom `errorStepId`. Klient uloží rozpracovaný krok a vráti návštevníka na krok, ktorý musí znova potvrdiť.

## Rozpracované údaje pri návrate

Tlačidlo **Späť** dočasne uloží hodnoty aktuálneho kroku do HTTP session, oddelene od potvrdených odpovedí. Zachovajú sa aj neúplné hodnoty, skryté polia, zrušené výbery a dokončené nahrávania. Toto uloženie nevyžaduje úspešnú validáciu a funguje aj pri vypnutej kontrole pri opustení poľa.

Pri návrate do kroku majú rozpracované hodnoty prednosť pred staršími potvrdenými odpoveďami. Prechod dopredu skontroluje a potvrdí hodnoty viditeľných polí. Ak dočasné uloženie zlyhá, aktuálny krok zostane otvorený. Rozpracované údaje sa odstránia po dokončení formulára, definitívnom ukončení pokusu alebo zániku session; po obnovení stránky sa neobnovia.

## Vlastné spracovanie formulára

Spracovateľ viackrokového formulára implementuje rozhranie [`FormProcessorInterface`](#rozhranie-formprocessorinterface). Jeho metódy WebJET CMS volá pri spracovaní jednotlivých krokov aj pri dokončení formulára.

- Pri odoslaní kroku môžete v metóde `validateStep` overiť zadané hodnoty a priradiť chybové hlásenie ku konkrétnemu poľu.
- Po úspešnej validácii a pred uložením kroku môžete v metóde `runStepInterceptor` napríklad odoslať overovací kód, ktorý návštevník zadá v ďalšom kroku.
- Pri dokončení formulára môžete v metóde `handleFormSave` zabezpečiť vlastné uloženie alebo odoslať údaje do CRM a určiť, či ich má uložiť aj WebJET CMS.

V nastaveniach konkrétneho formulára vyberte Java triedu implementujúcu toto rozhranie v poli **Spracovateľ formulárov**.

Text výnimky `SaveFormException` zostáva v zázname na serveri. Pokyny na opravu konkrétneho poľa odovzdajte v mape `errors`. Pri prekročení limitu odoslaní alebo vyčerpaní pokusov na zadanie overovacieho kódu vráti služba `POST /rest/v1/multistep-form/save-form` v poliach `message` a `err_msg` preložené vysvetlenie. Pri dočasnom limite môže návštevník odoslanie zopakovať (`end_try=false`). Po vyčerpaní pokusov o overenie sa vypĺňanie ukončí (`end_try=true`).

## Pridanie nového spracovateľa formuláru

Pre pridanie nového spracovateľa formuláru musíme vytvoriť novú triedu, ktorá spĺňa nasledujúce podmienky:

- implementuje rozhranie [`FormProcessorInterface`](../../../../../src/main/java/sk/iway/iwcm/components/multistep_form/support/FormProcessorInterface.java), ktoré definuje povinné metódy k implementácií.
- je notovaná pomocou anotácie ```@Component``` alebo ```@Service```

Príkladom takejto implementácie je napríklad trieda [FormEmailVerificationProcessor](../../../../../src/main/java/sk/iway/iwcm/components/multistep_form/support/FormEmailVerificationProcessor.java).

```java
@Component
public class FormEmailVerificationProcessor implements FormProcessorInterface {
    //  ....
}
```

Každý takto vytvorený spracovateľ formuláru je získaný v [FormSettingsService](../../../../../src/main/java/sk/iway/iwcm/components/form_settings/rest/FormSettingsService.java) a následné ponúknutý v editore pre výber spracovateľa formuláru.

## Rozhranie `FormProcessorInterface`

Rozhranie [`FormProcessorInterface`](../../../../../src/main/java/sk/iway/iwcm/components/multistep_form/support/FormProcessorInterface.java) definuje tri metódy.

- V `validateStep` overte údaje aktuálneho kroku. Formát hodnoty môžete upraviť v `stepData`, ak tým nezmeníte výsledok podmienok zobrazenia alebo povinnosti polí. WebJET pri potvrdení kroku uloží upravenú hodnotu.
- V `runStepInterceptor` vykonajte operácie potrebné na pokračovanie vo formulári. WebJET volá túto metódu po úspešnej validácii aktuálneho kroku, ešte pred jeho potvrdením.
- V `handleFormSave` vykonajte operácie, ktoré majú prebehnúť až po potvrdení všetkých krokov, vrátane zápisu výsledku do externého systému. Návratovou hodnotou `true` povolíte následné štandardné uloženie vo WebJET CMS, hodnotou `false` ho vynecháte.

Po úspešnom vykonaní `validateStep` a `runStepInterceptor` WebJET podľa aktuálnych hodnôt v `stepData` znova vyhodnotí viditeľnosť polí, vymaže skryté odpovede a overí povinné polia, povolené možnosti aj formát hodnôt. Kontrolu CAPTCHA ani volania spracovateľa pritom neopakuje.

**Ak výber ovplyvňuje zobrazenie alebo povinnosť iného poľa, vyzvite návštevníka na opravu výberu.** Zmeny v `stepData` sa pri chybe neprenesú do polí v prehliadači. Ak napríklad spracovateľ prepíše krajinu z `CZ` na `SK`, server môže vyžadovať okres, ktorý v prehliadači zostane skrytý aj s chybovým hlásením.

V tomto príklade pole **Krajina** ponúka Česko a Slovensko, ale daný typ žiadosti vyžaduje Slovensko. V metóde `validateStep` priraďte chybu k viditeľnému poľu **Krajina**. Ako kľúč v mape `errors` použite identifikátor položky z editora formulára (`krajina-1`).

```java
if ("CZ".equals(stepData.optString("krajina-1"))) {
    errors.put("krajina-1", "Pre tento typ žiadosti vyberte Slovensko a vyplňte okres.");
    return;
}
```

WebJET zobrazí pokyn pri krajine a `runStepInterceptor` sa pri tomto odoslaní nespustí. Keď návštevník vyberie Slovensko, prehliadač vyhodnotí podmienku zobrazenia a sprístupní pole **Okres**.

Pri spracovaní ďalšieho kroku zachovajte potvrdené odpovede v HTTP session. Pred finálnym uložením ich WebJET znova porovná s hodnotami potvrdenými v jednotlivých krokoch. Aj zmena formátu skoršej odpovede môže spôsobiť, že WebJET odmietne odoslanie s HTTP 400. Ak už spracovateľ počas validácie zapísal výsledok do externého systému, tento zápis tam zostane aj po odmietnutí formulára.

Pomocné údaje spracovateľa ukladajte pod vlastnými kľúčmi. Ak ich potrebujete iba medzi validáciou posledného kroku a `handleFormSave`, stačia atribúty aktuálnej HTTP požiadavky. Hodnoty určené pre výstup môžete naformátovať v `handleFormSave`.

Všetky tri metódy dostanú za `formName` parameter `FormSettingsEntity formSettings`. Ide o nastavenia už načítané pre spracovávaný formulár a aktuálnu doménu; vo validátore ich nemusíte znova vyhľadávať podľa mena.

```java
@Override
public void validateStep(String formName, FormSettingsEntity formSettings,
        FormStepEntity stepEntity, JSONObject stepData,
        HttpServletRequest request, Map<String, String> errors) throws SaveFormException {
    String expectedValue = formSettings.getFieldA();
    if (Tools.isNotEmpty(expectedValue) && !expectedValue.equals(stepData.optString("reference"))) {
        errors.put("reference", "Zadaná referencia nezodpovedá nastaveniu formulára.");
    }
}

@Override
public void runStepInterceptor(String formName, FormSettingsEntity formSettings,
        FormStepEntity stepEntity, JSONObject stepData,
        HttpServletRequest request, Map<String, String> errors) throws SaveFormException {
    // Use the provided settings when processing the submitted step.
}
```

**Prelomová zmena:** vlastné implementácie `validateStep` a `runStepInterceptor` musia doplniť druhý parameter `FormSettingsEntity formSettings` a znova sa skompilovať. Staré podpisy nie sú podporované. Podpis `handleFormSave` sa nemení.

Bližšie informácie o fungovaní jednotlivých metód a ich parametrov je popísané priamo v súbore.

!>**Upozornenie:** O načítanie a vyvolanie jednotlivých metód spracovateľa formulárov (ak je zadefinovaný) sa stará trieda [MultistepFormsService](../../../../../src/main/java/sk/iway/iwcm/components/multistep_form/rest/MultistepFormsService.java).
