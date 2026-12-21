# Viackrokové formuláre

## Vlastné spracovanie formulára

Vlastný spracovateľ vám umožní overiť údaje v jednotlivých krokoch, odoslať návštevníkovi overovací kód alebo po dokončení formulára zapísať údaje do CRM.

WebJET CMS volá spracovateľa pri odoslaní kroku. Pri [validácii po opustení poľa](../../../redactor/apps/multistep-form/README.md#validácia-pri-opustení-poľa) ani pri [návrate na predchádzajúci krok](../../../redactor/apps/multistep-form/README.md#návrat-na-predchádzajúci-krok) ho nevolá. Rozpracované údaje ukladá v HTTP session oddelene od potvrdených odpovedí.

## Obnovenie rozpracovaných údajov

Pri návrate tlačidlom **Späť** alebo pri automatickom návrate na opravu skoršieho kroku uloží `save-draft` celý rozpracovaný krok bez validácie. Uloženie konceptu krok nepotvrdí.

Odpoveď `get-step` obsahuje príznak `lastStep`. Iba ak má hodnotu `false`, prehliadač pri prechode dopredu pripojí k odpovediam v `POST /rest/v1/multistep-form/save-form` aj rozpracované hodnoty podmienečne skrytých polí. Pri finálnom odoslaní formulára alebo pri komunikácii so starším serverom objekt `draftValues` vynechá.

Kľúče v `draftValues` sú identifikátory položiek bez prefixu inštancie. Hodnotou je reťazec alebo pole reťazcov. Napríklad po vymazaní kontaktu, zrušení výberu služieb a zmene dopravy môže mať požiadavka nasledujúce telo.

```json
{
  "doprava-true": "Osobný odber",
  "draftValues": { "kontakt-1": "", "sluzby-1": [] }
}
```

Server oddelí `draftValues` pred vyhodnotením podmienok, validáciou a volaním spracovateľa. Po úspešnom potvrdení kroku uchová v koncepte len tie z priložených hodnôt, ktoré podľa pravidiel formulára patria skrytým poliam. Rovnako ako pri návrate späť vynechá CAPTCHA a z formátovaného textu odstráni nepovolené HTML.

Pri samostatných rádiách so spoločným názvom má prednosť potvrdená viditeľná voľba. Prázdny reťazec aj prázdne pole možností prepíšu starý údaj. Ak klient hodnotu skrytého poľa vynechá, pôvodný koncept zostane zachovaný.

Pri načítaní kroku cez `get-step` má hodnota z `draftValues` prednosť pred `savedValues` a pred hodnotou v HTML. Pri potvrdení viditeľného poľa sa aj jeho prípadný koncept aktualizuje podľa výsledku spracovania vrátane orezania medzier. Značky položiek a podmienky v ďalších krokoch používajú iba potvrdené odpovede. Po dokončení alebo definitívnom ukončení pokusu server koncepty odstráni.

## Pridanie nového spracovateľa

1. Vytvorte verejnú triedu, ktorá implementuje [`FormProcessorInterface`](../../../../../src/main/java/sk/iway/iwcm/components/multistep_form/support/FormProcessorInterface.java) a má verejný bezparametrický konštruktor.
2. Označte ju anotáciou `@Component` alebo `@Service` a umiestnite ju do balíka, ktorý [Spring prehľadáva](../../spring-config/README.md#nastavenie-spring). Trieda sa tak zobrazí v ponuke spracovateľov.
3. V [nastaveniach formulára](../../../redactor/apps/form/README.md#karta---pokročilé) na karte **Pokročilé** vyberte triedu v poli **Spracovateľ formulárov**.

Pri každom odoslaní kroku vytvára [`MultistepFormsService`](../../../../../src/main/java/sk/iway/iwcm/components/multistep_form/rest/MultistepFormsService.java) novú inštanciu priamo cez bezparametrický konštruktor. Spring do nej nevloží závislosti cez `@Autowired`. Údaje potrebné medzi krokmi ukladajte v HTTP session pod vlastnými kľúčmi.

## Rozhranie `FormProcessorInterface`

Všetky tri metódy dostávajú v parametri `formSettings` nastavenia formulára pre aktuálnu doménu. Ak vaša implementácia ešte používa staršie podpisy metód `validateStep` a `runStepInterceptor`, doplňte za `formName` parameter `FormSettingsEntity formSettings` a triedu znova skompilujte.

### Validácia kroku – `validateStep`

Overujte iba polia aktuálneho kroku. Ako kľúč v objekte `JSONObject stepData` použite **Identifikátor položky vo formulári** z editora. Pri výberových poliach počítajte s reťazcom aj s poľom reťazcov (`JSONArray`). Aj jediná vybraná možnosť môže mať podobu `"SK"` alebo `["SK"]`.

Mapa `errors` už môže obsahovať chyby zo štandardnej validácie. Vlastnú správu vložte pod identifikátor viditeľného poľa, ktoré má návštevník opraviť. Ak redaktor nastavil pre pole **Vlastnú chybovú správu**, WebJET CMS ju zobrazí namiesto správy z `errors`. Text výnimky `SaveFormException` zostane v zázname na serveri.

Odpovede `save-form` a `validate-field` zachovávajú lokalizované správy v mape `fieldErrors`. Pri štandardnej chybe môže `fieldErrorDetails` pod rovnakým identifikátorom obsahovať `type` s hodnotou `required`, `invalidOption` alebo `format`. Ak prázdne povinné pole nevyhovelo aj regulárnym výrazom, `remaining` obsahuje správu pre prípad, že po zániku povinnosti ostane potrebné overiť formát vyplnenej hodnoty. Pri vlastnej správe redaktora sa použije rovnaký text aj v `remaining`.

Ak spracovateľ pridá alebo zmení správu v `errors`, prehliadač nemá informáciu o dôvode chyby. Pri zmene výberu alebo povinnosti ju preto ponechá do ďalšej validácie. Pri skrytí celého poľa odstráni aj jeho hlásenie.

### Spracovanie pred potvrdením kroku – `runStepInterceptor`

Ak je mapa `errors` po validácii prázdna, WebJET CMS zavolá `runStepInterceptor`. Tu môžete napríklad [odoslať overovací kód](../../../../../src/main/java/sk/iway/iwcm/components/multistep_form/support/FormEmailVerificationProcessor.java), ktorý návštevník zadá v ďalšom kroku.

Ak obe metódy skončia bez chýb, WebJET CMS znova vyhodnotí podmienky podľa aktuálnych hodnôt v `stepData`, vymaže odpovede skrytých polí a skontroluje povinné polia, povolené možnosti a formát hodnôt. Kontrolu CAPTCHA ani volania spracovateľa neopakuje. Pri potvrdení kroku uloží upravené hodnoty.

### Uloženie formulára – `handleFormSave`

Potvrdené odpovede v HTTP session nemeňte. Pred dokončením formulára ich WebJET CMS znova skontroluje a pri zmene môže odoslanie odmietnuť. Hodnotu poľa môžete prečítať cez `request.getSession().getAttribute(MultistepFormsService.getSessionKey(formName, request) + "_" + itemFormId)`.

Údaje pre externý systém naformátujte a odošlite až v `handleFormSave`. WebJET CMS túto metódu zavolá po potvrdení všetkých krokov. Vráťte `true`, ak má údaje následne uložiť aj WebJET CMS, alebo `false`, ak stačí vlastné uloženie.

## Uložené hodnoty skupiny zaškrtávacích polí

Pri priamom čítaní `forms.data` oddeľte položky podľa `|` a identifikátor od hodnoty podľa prvej `~`. Pre `checkboxgroup` rozdeľte hodnotu podľa čiarok ešte pred dekódovaním entít. Ak je hodnota šifrovaná, najprv dešifrujte celý obsah poľa.

| Výber | Zápis v `forms.data` bez šifrovania |
| --- | --- |
| Jedna možnosť `A,B` | `baliky~A&#44;B` |
| Dve možnosti `A` a `B` | `baliky~A,B` |
| Dve možnosti `A,B` a `C` | `baliky~A&#44;B,C` |
| Doslovný text `&#44;` | `baliky~&amp;#44;` |

`SaveFormService` používa presné hodnoty potvrdené v session. Po filtrovaní HTML zapíše čiarku v možnosti ako `&#44;`. Znak `|` sa ukladá ako `&#124;` a v nešifrovanej hodnote sa `~` ukladá ako `&#126;`. Oddeľovače v každej možnosti dekódujte iba raz, pred spracovaním `&amp;`. Pre [podmienky](../../../redactor/apps/multistep-form/README.md#vyhodnocovanie-pravidiel), spracovateľa a textové výstupy zostáva zachovaný spojený text.

Ak presné hodnoty v session chýbajú alebo ich spojením nevznikne aktuálna odpoveď, uloží sa pôvodný text. Staršie záznamy sa neprepisujú. Z pôvodného zápisu `baliky~A,B` sa nedá určiť, či návštevník vybral jednu alebo dve možnosti. Štatistika ho spracuje ako dve možnosti aj v období, ktoré obsahuje odpovede z oboch verzií. Uložené HTML môže obsahovať označené políčka, ale nemusí obsahovať ich odoslané hodnoty.

## Príklad implementácie

Ak by zmena hodnoty v `stepData` ovplyvnila zobrazenie alebo povinnosť iného poľa, požiadajte návštevníka o opravu cez `errors`.

V príklade možno podať žiadosť iba pre Slovensko. V prvom kroku sa povinné pole **Okres** zobrazí až po výbere Slovenska v poli **Krajina** (`krajina-1`). Ak by spracovateľ sám zmenil krajinu na `SK`, pole **Okres** by v prehliadači zostalo skryté aj s chybovým hlásením.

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
