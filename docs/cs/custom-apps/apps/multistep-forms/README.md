# Formuláře

## Validace při opuštění pole

Kontrola textových polí při ztrátě fokusu je ve výchozím nastavení zapnuta. Konfigurační proměnná `multistepform_validateOnBlur` má výchozí hodnotu `true` ; nastavením na `false` kontrolu vypnete. Nastavení platí pro všechny vícekrokové formuláře.

Kontrola používá nastavení **Povinné pole** a před validací ořízne úvodní a koncové mezery podle nastavení **Oříznout mezery**. **Povolená hodnota** označuje [regulární výrazy](../../../redactor/apps/form/regexps.md) vybrané v editoru konkrétní položky. Zadaná hodnota musí vyhovět všem vybraným pravidlům. Pokud není vybráno žádné pravidlo, formát hodnoty se touto kontrolou neověřuje.

Chyba se zobrazí u pole. Kontrola neukládá údaje ani nevolá zpracovatele. Úplná validace včetně podmínek proběhne při odeslání kroku.

Pro pole s nastavením **Povolené možnosti** odesílejte hodnotu možnosti. Více zaškrtnutých možností odešlete jako pole řetězců. Pokud hodnota nepatří mezi možnosti, služba `save-form` vrátí HTTP 200 s kódem `VALIDATION_FAILED` a zprávou v `fieldErrors` pod identifikátorem pole. Pokud možnost zanikla v již potvrzeném kroku, odpověď obsahuje také `errorStepId`. Klient může načíst příslušný krok a zobrazit u pole vrácenou zprávu.

Podmínky zobrazení a povinnosti vyhodnotí odpovědi `"SK"` a `["SK"]` stejně. Při více vybraných možnostech vynechají prázdné hodnoty i hodnoty tvořené pouze mezerami. Ostatní spojí čárkou v pořadí odeslání. Například při `["", "SK", "CZ"]` porovnávají text `SK,CZ`. Prázdný výběr `[]` splňuje podmínku **je prázdné**.

U zaškrtávacích polí, rádiových tlačítek a výběrových seznamů server ověřuje hodnoty po nahrazení [značek šablony](../../../redactor/apps/formsimple/README.md). Platí to pro samostatná pole, skupiny i možnosti generované přes `${iterable}`. Pokud má položka s ID `103` v šabloně `value="${itemId}"`, odešlete řetězec `"103"`. Při automatickém doplňování použijte hodnotu z odpovědi služby `autocomplete`.

Pro skupinu rádiových tlačítek se stejným `name="${id}"` odešlete pouze jednu hodnotu z viditelných a povolených možností. Pokud má například samostatné rádiové tlačítko hodnotu `home` a v šabloně `value="r-${value}"`, odešlete `"r-home"`. Pokud atribut `value` chybí, prohlížeč odešle `"on"`.

!> Pokud výběr ovlivňuje zobrazení nebo povinnost jiného pole, **v šabloně ponechte `value="${value}"`**. Při výběru možnosti *Slovensko* uloží [editor podmínek](../../../redactor/apps/multistep-form/README.md#jako-vytvořit-podmínku) její nastavenou hodnotu `SK`. Se šablonou `value="r-${value}"` však prohlížeč odešle `r-SK` a podmínka **rovná se** nebude splněna. Pokud potřebujete odesílat `r-SK`, zadejte tuto hodnotu přímo v části **Povolené možnosti**. Ve stávajících podmínkách pak znovu vyberte možnost *Slovensko* a změny uložte.

Server odmítne hodnoty zakázaných výběrových polí. Atribut `disabled` na `<fieldset>` platí i pro pole v jeho nitru s výjimkou polí v prvním prvku `<legend>`.

Pro `<option value="SK">Slovensko</option>` odešlete `SK`. Pokud atribut `value` chybí, odešlete text možnosti. Možnost označená jako `disabled` nebo možnost v zakázané skupině `<optgroup disabled>` je neplatná.

V poli `<select multiple>` odešlete vybrané hodnoty jako pole řetězců, například `["SK", "CZ"]`. Po zrušení celého výběru odešlete `[]`. Formulář při návratu na krok obnoví všechny vybrané možnosti včetně hodnot s čárkou. Platí to pro možnosti zapsané přímo v HTML i pro možnosti generované přes `${iterable}`.

U samostatného zaškrtávacího pole odešlete přesnou hodnotu atributu `value` jako řetězec. Standardní typ `suhlasPodmienky` očekává `"true"`, typ `checkbox` používá hodnotu nastavenou redaktorem přes `${value}`. Pokud v šabloně atribut `value` chybí, odešlete `"on"`. Nezaškrtnuté pole vynechejte. U povinného pole taková odpověď neprojde validací.

Pokud se změnila definice potvrzeného kroku, například redaktor smazal samostatné rádiové tlačítko, služba vrátí HTTP 400 s kódem `FORM_STEP_UNCONFIRMED` a identifikátorem `errorStepId`. Klient uloží rozpracovaný krok a vrátí návštěvníka na krok, který musí znovu potvrdit.

## Rozpracované údaje při návratu

Tlačítko **Zpět** dočasně uloží hodnoty aktuálního kroku do HTTP session, odděleně od potvrzených odpovědí. Zachovají se i neúplné hodnoty, skrytá pole, zrušené výběry a dokončená nahrávání. Toto uložení nevyžaduje úspěšnou validaci a funguje i při vypnuté kontrole při opuštění pole.

Při návratu do kroku mají rozpracované hodnoty přednost před staršími potvrzenými odpověďmi. Přechod dopředu zkontroluje a potvrdí hodnoty viditelných polí. Pokud dočasné uložení selže, aktuální krok zůstane otevřený. Rozpracované údaje se odstraní po dokončení formuláře, definitivním ukončení pokusu nebo zániku session; po obnovení stránky se neobnoví.

## Vlastní zpracování formuláře

Zpracovatel vícekrokového formuláře implementuje rozhraní [`FormProcessorInterface`](#rozhraní-formprocessorinterface). Jeho metody WebJET CMS volá při zpracování jednotlivých kroků i při dokončení formuláře.

- Při odeslání kroku můžete v metodě `validateStep` ověřit zadané hodnoty a přiřadit chybové hlášení ke konkrétnímu poli.
- Po úspěšné validaci a před uložením kroku můžete v metodě `runStepInterceptor` například odeslat ověřovací kód, který návštěvník zadá v dalším kroku.
- Při dokončení formuláře můžete v metodě `handleFormSave` zajistit vlastní uložení nebo odeslat údaje do CRM a určit, zda je má uložit i WebJET CMS.

V nastavení konkrétního formuláře vyberte Java třídu implementující toto rozhraní v poli **Zpracovatel formulářů**.

Text výjimky `SaveFormException` zůstává v záznamu na serveru. Pokyny pro opravu konkrétního pole odevzdejte v mapě `errors`. Při překročení limitu odeslání nebo vyčerpání pokusů na zadání ověřovacího kódu vrátí služba `POST /rest/v1/multistep-form/save-form` v polích `message` a `err_msg` přeložené vysvětlení. Při dočasném limitu může návštěvník odeslání zopakovat (`end_try=false`). Po vyčerpání pokusů o ověření se vyplňování ukončí (`end_try=true`).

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

- V `validateStep` ověřte údaje aktuálního kroku. Formát hodnoty můžete upravit v `stepData`, pokud tím nezměníte výsledek podmínek zobrazení nebo povinnosti polí. WebJET při potvrzení kroku uloží upravenou hodnotu.
- V `runStepInterceptor` proveďte operace potřebné pro pokračování ve formuláři. WebJET volá tuto metodu po úspěšné validaci aktuálního kroku, ještě před jeho potvrzením.
- V `handleFormSave` proveďte operace, které mají proběhnout až po potvrzení všech kroků, včetně zápisu výsledku do externího systému. Návratovou hodnotou `true` povolíte následné standardní uložení ve WebJET CMS, hodnotou `false` jej vynecháte.

Po úspěšném provedení `validateStep` a `runStepInterceptor` WebJET podle aktuálních hodnot v `stepData` znovu vyhodnotí viditelnost polí, vymaže skryté odpovědi a ověří povinná pole, povolené možnosti i formát hodnot. Kontrolu CAPTCHA ani volání zpracovatele přitom neopakuje.

**Pokud výběr ovlivňuje zobrazení nebo povinnost jiného pole, vyzvěte návštěvníka k opravě výběru.** Změny v `stepData` se při chybě nepřenesou do polí v prohlížeči. Pokud například zpracovatel přepíše zemi z `CZ` na `SK`, server může vyžadovat okres, který v prohlížeči zůstane skrytý is chybovým hlášením.

V tomto příkladu pole **Země** nabízí Česko a Slovensko, ale daný typ žádosti vyžaduje Slovensko. V metodě `validateStep` přiřaďte chybu k viditelnému poli **Země**. Jako klíč v mapě `errors` použijte identifikátor položky z editoru formuláře (`krajina-1`).

```java
if ("CZ".equals(stepData.optString("krajina-1"))) {
    errors.put("krajina-1", "Pre tento typ žiadosti vyberte Slovensko a vyplňte okres.");
    return;
}
```

WebJET zobrazí pokyn u země a `runStepInterceptor` se při tomto odeslání nespustí. Když návštěvník vybere Slovensko, prohlížeč vyhodnotí podmínku zobrazení a zpřístupní pole **Okres**.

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
