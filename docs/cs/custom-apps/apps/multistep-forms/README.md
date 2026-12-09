# Formuláře

## Validace při opuštění pole

Kontrola textových polí při ztrátě fokusu je ve výchozím nastavení zapnuta. Konfigurační proměnná `multistepform_validateOnBlur` má výchozí hodnotu `true` ; nastavením na `false` kontrolu vypnete. Nastavení platí pro všechny vícekrokové formuláře.

Kontrola používá nastavení **Povinné pole** a před validací ořízne úvodní a koncové mezery podle nastavení **Oříznout mezery**. **Povolená hodnota** označuje [regulární výrazy](../../../redactor/apps/form/regexps.md) vybrané v editoru konkrétní položky. Zadaná hodnota musí vyhovět všem vybraným pravidlům. Pokud není vybráno žádné pravidlo, formát hodnoty se touto kontrolou neověřuje.

Chyba se zobrazí u pole. Kontrola neukládá údaje ani nevolá zpracovatele. Úplná validace včetně podmínek proběhne při odeslání kroku.

## Rozpracované údaje při návratu

Tlačítko **Zpět** dočasně uloží hodnoty aktuálního kroku do HTTP session, odděleně od potvrzených odpovědí. Zachovají se i neúplné hodnoty, skrytá pole, zrušené výběry a dokončená nahrávání. Toto uložení nevyžaduje úspěšnou validaci a funguje i při vypnuté kontrole při opuštění pole.

Při návratu do kroku mají rozpracované hodnoty přednost před staršími potvrzenými odpověďmi. Přechod dopředu zkontroluje a potvrdí hodnoty viditelných polí. Pokud dočasné uložení selže, aktuální krok zůstane otevřený. Rozpracované údaje se odstraní po dokončení formuláře, definitivním ukončení pokusu nebo zániku session; po obnovení stránky se neobnoví.

## Vlastní zpracování formuláře

V některých případech je třeba provést složitější operace nebo validace formulářů. Pro tento účel je ve vícekrokových formulářích možné nastavit Java třídu v poli Zpracovatel formulářů. Jedná se o speciální třídu, která slouží ke zpracování kroků formuláře a umožňuje:

- validaci kroku
- spuštění interceptor-a kroku
- vlastní uložení formuláře

Základem je implementace rozhraní [`FormProcessor`](../../../../../src/main/java/sk/iway/iwcm/components/multistep_form/support/FormProcessorInterface.java), který definuje potřebné metody pro zpracování formuláře.

## Přidání nového zpracovatele formuláře

Pro přidání nového zpracovatele formuláře musíme vytvořit novou třídu, která splňuje následující podmínky:

- implementuje rozhraní [`FormProcessorInterface`](../../../../../src/main/java/sk/iway/iwcm/components/multistep_form/support/FormProcessorInterface.java), které definuje povinné metody k implementaci.
- je notována pomocí anotace ```@Component``` nebo ```@Service```

Příkladem takové implementace je například třída [FormEmailVerificationProcessor](../../../../../src/main/java/sk/iway/iwcm/components/multistep_form/support/FormEmailVerificationProcessor.java).

```java
@Component
public class FormEmailVerificationProcessor implements FormProcessorInterface {
    //  ....
}
```

Každý takto vytvořený zpracovatel formuláře je získán v [FormSettingsService](../../../../../src/main/java/sk/iway/iwcm/components/form_settings/rest/FormSettingsService.java) a následně nabídnut v editoru pro výběr zpracovatele formuláře.

## Rozhraní `FormProcessorInterface`

Rozhraní [`FormProcessorInterface`](../../../../../src/main/java/sk/iway/iwcm/components/multistep_form/support/FormProcessorInterface.java) definuje tři metody.

- V `validateStep` ověřte údaje aktuálního kroku. Pokud potřebujete sjednotit formát hodnoty, upravte ji v `stepData` v kroku, do kterého pole patří. WebJET při potvrzení kroku uloží upravenou hodnotu.
- V `runStepInterceptor` proveďte operace potřebné pro pokračování ve formuláři. WebJET volá tuto metodu po úspěšné validaci aktuálního kroku, ještě před jeho potvrzením.
- V `handleFormSave` proveďte operace, které mají proběhnout až po potvrzení všech kroků, včetně zápisu výsledku do externího systému. Návratovou hodnotou `true` povolíte následné standardní uložení ve WebJET CMS, hodnotou `false` jej vynecháte.

Při zpracování dalšího kroku zachovejte potvrzené odpovědi v HTTP session. Před finálním uložením je WebJET znovu porovná s hodnotami potvrzenými v jednotlivých krocích. I změna formátu dřívější odpovědi může způsobit, že WebJET odmítne odeslání s HTTP 400. Pokud již zpracovatel během validace zapsal výsledek do externího systému, tento zápis tam zůstane i po odmítnutí formuláře.

Pomocné údaje zpracovatele ukládejte pod vlastními klíči. Pokud je potřebujete pouze mezi validací posledního kroku a `handleFormSave`, stačí atributy aktuálního HTTP požadavku. Hodnoty určené pro výstup můžete naformátovat v `handleFormSave`.

Všechny tři metody obdrží za `formName` parametr `FormSettingsEntity formSettings`. Jedná se o nastavení již načtená pro zpracovávaný formulář a aktuální doménu; ve validátoru je nemusíte znovu vyhledávat podle jména.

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

**Přelomová změna:** vlastní implementace `validateStep` a `runStepInterceptor` musí doplnit druhý parametr `FormSettingsEntity formSettings` a znovu se zkompilovat. Staré podpisy nejsou podporovány. Podpis `handleFormSave` se nemění.

Bližší informace o fungování jednotlivých metod a jejich parametrů je popsáno přímo v souboru.

!>**Upozornění:** O načtení a vyvolání jednotlivých metod zpracovatele formulářů (je-li definován) se stará třída [MultistepFormsService](../../../../../src/main/java/sk/iway/iwcm/components/multistep_form/rest/Mult
