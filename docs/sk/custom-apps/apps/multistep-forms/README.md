# Formuláre

## Validácia pri opustení poľa

Kontrola textových polí pri strate fokusu je predvolene zapnutá. Konfiguračná premenná `multistepform_validateOnBlur` má predvolenú hodnotu `true`; nastavením na `false` kontrolu vypnete. Nastavenie platí pre všetky viackrokové formuláre.

Kontrola používa nastavenie **Povinné pole** a pred validáciou oreže úvodné a koncové medzery podľa nastavenia **Orezať medzery**. **Povolená hodnota** označuje [regulárne výrazy](../../../redactor/apps/form/regexps.md) vybrané v editore konkrétnej položky. Zadaná hodnota musí vyhovieť všetkým vybraným pravidlám. Ak nie je vybrané žiadne pravidlo, formát hodnoty sa touto kontrolou neoveruje.

Chyba sa zobrazí pri poli. Kontrola neukladá údaje ani nevolá spracovateľa. Úplná validácia vrátane podmienok prebehne pri odoslaní kroku.

## Rozpracované údaje pri návrate

Tlačidlo **Späť** dočasne uloží hodnoty aktuálneho kroku do HTTP session, oddelene od potvrdených odpovedí. Zachovajú sa aj neúplné hodnoty, skryté polia, zrušené výbery a dokončené nahrávania. Toto uloženie nevyžaduje úspešnú validáciu a funguje aj pri vypnutej kontrole pri opustení poľa.

Pri návrate do kroku majú rozpracované hodnoty prednosť pred staršími potvrdenými odpoveďami. Prechod dopredu skontroluje a potvrdí hodnoty viditeľných polí. Ak dočasné uloženie zlyhá, aktuálny krok zostane otvorený. Rozpracované údaje sa odstránia po dokončení formulára, definitívnom ukončení pokusu alebo zániku session; po obnovení stránky sa neobnovia.

## Vlastné spracovanie formulára

V niektorých prípadoch je potrebné vykonať zložitejšie operácie, alebo validácie formulárov. Pre tento účel je vo viackrokových formulároch možné nastaviť Java triedu v poli Spracovateľ formulárov. Ide o špeciálnu triedu, ktorá slúži na spracovanie krokov formuláru a umožňuje:

- validáciu kroku
- spustenie interceptor-a kroku
- vlastné uloženie formuláru

Základom je implementácia rozhrania [`FormProcessor`](../../../../../src/main/java/sk/iway/iwcm/components/multistep_form/support/FormProcessorInterface.java), ktorý definuje potrebné metódy pre spracovanie formuláru.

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

- V `validateStep` overte údaje aktuálneho kroku. Ak potrebujete zjednotiť formát hodnoty, upravte ju v `stepData` v kroku, do ktorého pole patrí. WebJET pri potvrdení kroku uloží upravenú hodnotu.
- V `runStepInterceptor` vykonajte operácie potrebné na pokračovanie vo formulári. WebJET volá túto metódu po úspešnej validácii aktuálneho kroku, ešte pred jeho potvrdením.
- V `handleFormSave` vykonajte operácie, ktoré majú prebehnúť až po potvrdení všetkých krokov, vrátane zápisu výsledku do externého systému. Návratovou hodnotou `true` povolíte následné štandardné uloženie vo WebJET CMS, hodnotou `false` ho vynecháte.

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
