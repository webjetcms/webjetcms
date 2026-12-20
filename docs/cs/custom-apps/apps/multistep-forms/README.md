# Vícekrokové formuláře

## Vlastní zpracování formuláře

Vlastní zpracovatel vám umožní ověřit údaje v jednotlivých krocích, odeslat návštěvníkovi ověřovací kód nebo po dokončení formuláře zapsat údaje do CRM.

WebJET CMS volá zpracovatele při odeslání kroku. Při [validaci po opuštění pole](../../../redactor/apps/multistep-form/README.md#validace-při-opuštění-pole) ani při [návratu na předchozí krok](../../../redactor/apps/multistep-form/README.md#návrat-návrat- Rozpracované údaje ukládá v HTTP session odděleně od potvrzených odpovědí.

## Obnovení rozpracovaných údajů

Při návratu tlačítkem **Zpět** nebo při automatickém návratu na opravu dřívějšího kroku uloží `save-draft` celý rozpracovaný krok bez validace. Uložení konceptu krok nepotvrdí.

Odpověď `get-step` obsahuje příznak `lastStep`. Pouze pokud má hodnotu `false`, prohlížeč při přechodu dopředu připojí k odpovědím v `POST /rest/v1/multistep-form/save-form` i rozpracované hodnoty podmíněně skrytých polí. Při finálním odeslání formuláře nebo při komunikaci se starším serverem objekt `draftValues` vynechá.

Klíče v `draftValues` jsou identifikátory položek bez prefixu instance. Hodnotou je řetězec nebo pole řetězců. Například po vymazání kontaktu, zrušení výběru služeb a změně dopravy může mít požadavek následující tělo.

```json
{
  "doprava-true": "Osobný odber",
  "draftValues": { "kontakt-1": "", "sluzby-1": [] }
}
```

Server oddělí `draftValues` před vyhodnocením podmínek, validací a voláním zpracovatele. Po úspěšném potvrzení kroku uchová v konceptu jen ty z přiložených hodnot, které podle pravidel formuláře patří skrytým polím. Stejně jako při návratu zpět vynechá CAPTCHA az formátovaného textu odstraní nepovolené HTML.

U samostatných rádií se společným názvem má přednost potvrzená viditelná volba. Prázdný řetězec i prázdné pole možností přepíší starý údaj. Pokud klient hodnotu skrytého pole vynechá, původní koncept zůstane zachován.

Při načtení kroku přes `get-step` má hodnota z `draftValues` přednost před `savedValues` a před hodnotou v HTML. Při potvrzení viditelného pole se i jeho případný koncept aktualizuje podle výsledku zpracování včetně oříznutí mezer. Značky položek a podmínky v dalších krocích používají pouze potvrzené odpovědi. Po dokončení nebo definitivním ukončení pokusu server koncepty odstraní.

## Přidání nového zpracovatele

1. Vytvořte veřejnou třídu, která implementuje [`FormProcessorInterface`](../../../../../src/main/java/sk/iway/iwcm/components/multistep_form/support/FormProcessorInterface.java) a má veřejný bezparametrický konstruktor.
2. Označte ji anotací `@Component` nebo `@Service` a umístěte ji do balíku, který [Spring prohledává](../../spring-config/README.md#nastavení-spring). Třída se tak zobrazí v nabídce zpracovatelů.
3. V [nastaveních formuláře](../../../redactor/apps/form/README.md#karta---pokročilé) na kartě **Pokročilé** vyberte třídu v poli **Zpracovatel formulářů**.

Při každém odeslání kroku vytváří [`MultistepFormsService`](../../../../../src/main/java/sk/iway/iwcm/components/multistep_form/rest/MultistepFormsService.java) novou instanci přímo přes bezparametrický konstruktor. Spring do ní nevloží závislosti přes `@Autowired`. Údaje potřebné mezi kroky ukládejte v HTTP session pod vlastními klíči.

## Rozhraní `FormProcessorInterface`

Všechny tři metody dostávají v parametru `formSettings` nastavení formuláře pro aktuální doménu. Pokud vaše implementace ještě používá starší podpisy metod `validateStep` a `runStepInterceptor`, doplňte za `formName` parametr `FormSettingsEntity formSettings` a třídu znovu zkompilujte.

### Validace kroku – `validateStep`

Ověřujte pouze pole aktuálního kroku. Jako klíč v objektu `JSONObject stepData` použijte **Identifikátor položky ve formuláři** z editoru. U výběrových polí počítejte s řetězcem is polem řetězců (`JSONArray`). I jediná vybraná možnost může mít podobu `"SK"` nebo `["SK"]`.

Mapa `errors` již může obsahovat chyby ze standardní validace. Vlastní zprávu vložte pod identifikátor viditelného pole, které má návštěvník opravit. Pokud redaktor nastavil pro pole **Vlastní chybovou zprávu**, WebJET CMS ji zobrazí místo zprávy z `errors`. Text výjimky `SaveFormException` zůstane v záznamu na serveru.

Odpovědi `save-form` a `validate-field` zachovávají lokalizované zprávy v mapě `fieldErrors`. Při standardní chybě může `fieldErrorDetails` pod stejným identifikátorem obsahovat `type` s hodnotou `required`, `invalidOption` nebo `format`. Pokud prázdné povinné pole nevyhovělo i regulárním výrazům, `remaining` obsahuje zprávu pro případ, že po zániku povinnosti zůstane nutné ověřit formát vyplněné hodnoty. Při vlastní zprávě redaktora se použije stejný text i v `remaining`.

Pokud zpracovatel přidá nebo změní zprávu v `errors`, prohlížeč nemá informaci o důvodu chyby. Při změně výběru nebo povinnosti ji proto ponechá do další validace. Při skrytí celého pole odstraní i jeho hlášení.

### Zpracování před potvrzením kroku – `runStepInterceptor`

Pokud je mapa `errors` po validaci prázdná, WebJET CMS zavolá `runStepInterceptor`. Zde můžete například [odeslat ověřovací kód](../../../../../src/main/java/sk/iway/iwcm/components/multistep_form/support/FormEmailVerificationProcessor.java), který návštěvník zadá v dalším kroku.

Pokud obě metody skončí bez chyb, WebJET CMS znovu vyhodnotí podmínky podle aktuálních hodnot v `stepData`, vymaže odpovědi skrytých polí a zkontroluje povinná pole, povolené možnosti a formát hodnot. Kontrolu CAPTCHA ani volání zpracovatele neopakuje. Při potvrzení kroku uloží upravené hodnoty.

### Uložení formuláře – `handleFormSave`

Potvrzené odpovědi v HTTP session neměňte. Před dokončením formuláře je WebJET CMS znovu zkontroluje a při změně může odeslání odmítnout. Hodnotu pole můžete přečíst přes `request.getSession().getAttribute(MultistepFormsService.getSessionKey(formName, request) + "_" + itemFormId)`.

Údaje pro externí systém naformátujte a odešlete až v `handleFormSave`. WebJET CMS tuto metodu zavolá po potvrzení všech kroků. Vraťte `true`, pokud má data následně uložit i WebJET CMS, nebo `false`, pokud stačí vlastní uložení.

## Uložené hodnoty skupiny zaškrtávacích polí

Při přímém čtení `forms.data` oddělte položky podle `|` a identifikátor od hodnoty podle první `~`. Pro `checkboxgroup` rozdělte hodnotu podle čárek ještě před dekódováním entit. Pokud je hodnota šifrována, nejprve dešifrujte celý obsah pole.

| Výběr | Zápis v `forms.data` bez šifrování |
| --- | --- |
| Jedna možnost `A,B` | `baliky~A&#44;B` |
| Dvě možnosti `A` a `B` | `baliky~A,B` |
| Dvě možnosti `A,B` a `C` | `baliky~A&#44;B,C` |
| Doslovný text `&#44;` | `baliky~&amp;#44;` |

`SaveFormService` používá přesné hodnoty potvrzené v session. Po filtrování HTML zapíše čárku v možnosti jako `&#44;`. Znak `|` se ukládá jako `&#124;` a v nešifrované hodnotě se `~` ukládá jako `&#126;`. Oddělovače v každé možnosti dekódujte pouze jednou, před zpracováním `&amp;`. Pro [podmínky](../../../redactor/apps/multistep-form/README.md#vyhodnocování-pravidel), zpracovatele a textové výstupy zůstává zachován spojený text.

Pokud přesné hodnoty v session chybí nebo jejich spojením nevznikne aktuální odpověď, uloží se původní text. Starší záznamy se nepřepisují. Z původního zápisu `baliky~A,B` nelze určit, zda návštěvník vybral jednu nebo dvě možnosti. Statistika jej zpracuje jako dvě možnosti i v období, které obsahuje odpovědi z obou verzí. Uložené HTML může obsahovat označená políčka, ale nemusí obsahovat jejich odeslané hodnoty.

## Příklad implementace

Pokud by změna hodnoty v `stepData` ovlivnila zobrazení nebo povinnost jiného pole, požádejte návštěvníka o opravu přes `errors`.

V příkladu lze podat žádost pouze pro Slovensko. V prvním kroku se povinné pole **Okres** zobrazí až po výběru Slovenska v poli **Země** (`krajina-1`). Pokud by zpracovatel sám změnil zemi na `SK`, pole **Okres** by v prohlížeči zůstalo skryto is chybovým hlášením.

```java
package sk.example.forms;

import java.util.Map;

import jakarta.servlet.http.HttpServletRequest;
import org.json.JSONArray;
import org.json.JSONObject;
import org.springframework.stereotype.Component;

import sk.iway.iwcm.components.form_settings.jpa.FormSettingsEntity;
import sk.iway.iwcm.components.multistep_form.jpa.FormStepEntity;
import sk.iway.iwcm.components.multistep_form.support.FormProcessorInterface;

@Component
public class CountryProcessor implements FormProcessorInterface {
    private static final String COUNTRY = "krajina-1";

    @Override
    public void validateStep(String formName, FormSettingsEntity formSettings,
            FormStepEntity stepEntity, JSONObject stepData,
            HttpServletRequest request, Map<String, String> errors) {
        if (stepEntity.getCurrentPosition() != 1 || errors.containsKey(COUNTRY)) return;

        Object country = stepData.opt(COUNTRY);
        if (country instanceof JSONArray values && values.length() == 1) {
            country = values.get(0);
        }
        if (!"SK".equals(country)) {
            errors.put(COUNTRY, "Pre tento typ žiadosti vyberte Slovensko a vyplňte okres.");
        }
    }

    @Override
    public void runStepInterceptor(String formName, FormSettingsEntity formSettings,
            FormStepEntity stepEntity, JSONObject stepData,
            HttpServletRequest request, Map<String, String> errors) {
        // No action is needed between steps.
    }

    @Override
    public boolean handleFormSave(String formName, FormSettingsEntity formSettings,
            Integer iLastDocId, HttpServletRequest request) {
        return true;
    }
}
```
