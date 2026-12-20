# Formulář snadno

Aplikace formulář snadno slouží ke snadné tvorbě formulářů. Výhoda je v jednoduchosti vytvoření formuláře pouhým vkládáním připravených vstupních polí s možností zadání jiného názvu pole, označení povinnosti vyplnění a nastavení textu vysvětlivky (```tooltip```). S výstupním HTML formátem se autor formuláře nemusí zabývat, je připraven podle designu webu pro jednotlivé typy vstupních polí.

## Základní

Formuláři je třeba nastavit následující hodnoty.

- **Unikátní jméno formuláře** - zadané jméno formuláře by mělo být unikátní pro celý web, pod tímto jménem se formulář uloží do aplikace Formuláře.
- **Email adresa příjemce** - seznam email adres oddělených čárkami na které má být zaslán vyplněný formulář.
- **Řádkové zobrazení** - pole formuláře se zobrazí v řádku vedle sebe (jinak je každé pole na novém řádku). Pro vytvoření nového řádku vložte do formuláře pole Nový řádek.
- **Text na začátku e-mailu** - text, který se přidá do emailu před pole formuláře.
- **Text na konci e-mailu** - text, který se přidá do emailu za pole formuláře.
- **Odeslat email jako text bez formátování** - pokud zaškrtnete je email odeslán jako neformátovaná text verze (ve formátu jméno pole: hodnota), jinak je odeslán jako formátovaný HTML text v podobě jak je zobrazen na web stránce.
- **Přidat technické informace** - pokud zaškrtnete přidají se do emailu i technické informace (název stránky, adresa stránky, datum a čas odeslání, informace o prohlížeči).

![](editor-dialog-basic.png)

Standardně se pole formuláře zobrazují pod sebou:

![](formsimple.png)

Po zvolení možnosti Řádkové zobrazení se pole mohou zobrazovat v řádku vedle sebe. Pro vytvoření nového řádku vložte do formuláře pole **Nový řádek**:

![](formsimple-rowview.png)

## Pokročilé

Záložka pokročilé obsahuje pokročilá nastavení nastavení, která nejsou povinná.

- **Šifrovací klíč** - pokud chcete hodnoty formuláře zašifrovat, můžete zadat [šifrovací klíč](../../admin/README.md#hlavička).
- **Příjemce kopie emailu** - seznam email adres oddělených čárkami na které má být zaslána kopie emailu.
- **Neviditelní příjemci** - seznam email adres oddělených čárkami na které má být zaslána skrytá kopie emailu.
- **Předmět emailu** - předmět emailu. Není-li vyplněno automaticky se použije podle web stránky.
- **Přesměrování po vyplnění** - url adresa, na kterou se má provést přesměrování po uložení formuláře. Není-li zadáno, přesměruje se na původní stránku.
- **Přesměrování po chybě** - url adresa, na kterou se má provést přesměrování, pokud se formulář nepodaří odeslat. Pokud není zadáno, použije se stejná hodnota jako má **Přesměrování po vyplnění**.
- **Způsob přesměrování** - typ přesměrování po zpracování formuláře.
  - Pokud není hodnota zadaná tak se formulář zpracuje a následně se provede přesměrování na zadanou stránku s nastaveným parametrem stavu odeslání (např. `formSend=true`).
  - Hodnota ```forward``` znamená, že na cílovou stránku se provede interní přesměrování. Cílová stránka má tak přístup k identickým parametrům jako formulář a může provést dodatečnou akci. Jelikož se jedná o interní přesměrování v adresním řádku prohlížeče zůstane hodnota ```/formmail.do```.
  - Hodnota ```addParams``` provede přesměrování na cílovou stránku s přidáním jednotlivých parametrů do URL. V takovém případě přesměrování provede prohlížeč a v adresním řádku zůstane adresa cílové stránky. Jelikož ale parametry jsou přidány do URL adresy je limitován jejich počet délkou URL což je standardně 2048 znaků.
- **Doc id notifikace pro uživatele** - pokud je nastaveno na hodnotu docId některé web stránky, tak po úspěšném uložení formuláře je na email návštěvníka (z pole s názvem `email / e-mail`) zaslán email s textem dané web stránky. Může se jednat například o poděkování za vyplnění formuláře, nebo další instrukce postupu. Hodnotu z formuláře do stránky vložíte jako výraz `!field-name!`, což je hodnota v `name` atributu formulářového pole.
- **Doc id stránky s verzí pro email** - doc ID stránky s verzí pro email. Stránku systém potřebuje k tomu, aby uměl vygenerovat emailovou podobu. Pokud je zadaná hodnota `none` nepoužije se určení web stránky pro email. Pokud hodnota není zadaná vůbec použije se hodnota zadaná parametrem ```useFormDocId```. Hodnota je užitečná v tom případě, pokud na všech stránkách máte jeden kontaktní formulář vkládaný např. v patičce. Při generování emailu se jako kód použije kód samotné stránky, ve které se ale formulář nenachází. Takto lze říci, aby pro email použil jinou stránku.
- **Doc id stránky, na které se formulář nachází** - stránka, na které se formulář nachází. Je třeba vyplnit, pokud je formulář vložen například v patičce stránky a systém potřebuje vědět z jaké stránky má načítat údaje formuláře při jeho odeslání.
- **Interceptor před odesláním emailu** - hodnota je název třídy, která **musí implementovat interface ```AfterSendInterceptor```**. Po odeslání emailu se provede kód z této třídy.

![](editor-dialog-advanced.png)

## Položky

V kartě položky můžete přidat/upravit/duplikovat pole formuláře, přesouvat pořadí polí (pomocí drag & drop) nebo mazat pole formuláře.

![](editor-dialog-items.png)

Při vytváření nebo úpravě položek ve formuláři si můžete v rozbalovacím poli Typ pole vybrat jeden z předdefinovaných typů polí. Na základě zvoleného typu se následně zobrazí další možnosti, pomocí kterých můžete upravit jeho vlastnosti:

- **Název** - představuje jméno pole formuláře (zobrazený název), pokud ponecháte prázdné použije se název z výběrového menu Typ pole. Pro informační pole (popisky) zadejte text, který chcete zobrazit.
- **Hodnota** - před vyplněná hodnota, která se zobrazí v poli při jeho načtení.
- **Zástupní text** - pro standardní textová pole reprezentuje hodnotu zástupného textu (```placeholder```), který se zobrazí, když je pole prázdné.
- **Povinné pole** - zaškrtnutím se pole označí jako povinné pro odeslání formuláře.
- **Tooltip** - pokud zadáte hodnotu zobrazí se při názvu pole informační bublina (vysvětlivka) s textem zadaným v tomto poli. Způsob zobrazení záleží na designu webové stránky (typicky vyžaduje podporu [FontAwesome](https://fontawesome.com) pro zobrazení ikony).

![](editor-dialog-items_edit_1.png)

Název a tooltip podporují jednořádkový formátovaný text. Přes tlačítko **Upravit HTML kód** můžete na elementech `a`, `span`, `strong`, `em`, `u`, `s`, `sub` a `sup` použít atributy `data-*` a `aria-*`, například Atributy včetně prázdných hodnot se zachovají i po uložení a opětovném otevření položky. Odkazy si zachovají i zadanou CSS třídu. Otevírání a ovládání modálního okna musí zajistit skript web stránky. Nadpisy, seznamy a zalomení řádků editor převede na jeden řádek.

**Poznámka:** pokud je v poli **Hodnota** prázdný text a je zadán text v poli **Zástupní text**, tak se při zobrazení formuláře na web stránce nezobrazí název pole samostatně ale jen jako zástupný text. Umožňuje to vytvořit menší formulář z pohledu jeho prostoru na webové stránce.

Pro **skupiny polí (např. Skupina výběrových nebo zaškrtávacích polí)** se v poli Hodnota definuje seznam možností. Jako rozdělovač možností se hledá znak ```|```, pokud se nenajde hledá se znak ```,```, pokud se nenajde použije se mezera. Můžete tedy zadat např. ```Slobodný,Ženatý,Rozvedený```, nebo pokud v možnosti potřebujete zadat čárku tak použijte oddělovač ```|``` jako ```Predjedlo|Polievku|Hlavné jedlo|Koláč, kávu``` (možnost ```Koláč, káva``` bude jedna položka).

Pro **Výběrový seznam - select** je možné zadat i rozdílný text pro zobrazenou informaci a zvolenou hodnotu. Zobrazený text a hodnota se odděluje znakem ```:```. Příklad: ```Pomaranč:orange,Jablko:apple``` vypíše výběrové pole (select) s textovými hodnotami Pomeranč nebo Jablko, ale při výběru se ve formuláři uloží hodnota ```orange``` nebo ```apple```.

![](formsimple-radiogroup.png)

## Informace pro web designéra

HTML kód zobrazení polí a formuláře se definuje v Nastavení-Editace textů. Textové klíče mají prefix ```components.formsimple.```.

![](formsimple-wysiwyg.png)

Základní kód formuláře je v klíčích:

- ```components.formsimple.form.start``` - ​​HTML kód začátku formuláře (otevírací form tag)
- ```components.formsimple.form.end``` - ​​HTML kód konce formuláře (zavírací form tag)
- ```components.formsimple.requiredLabelAdd``` - ​​text, který se přidá k textu label elementu pro povinné pole (typicky znak *)
- ```components.formsimple.tooltipCode``` - ​​HTML kód pro generování ```${tooltip}``` náhrady
- ```components.formsimple.techinfo``` - ​​HTML kód pro generování technických informací do emailu

Jednotlivé položky definujete přes klíče:

- ```components.formsimple.label.NAZOV``` - ​​název položky (typicky hodnota label elementu)
- ```components.formsimple.input.NAZOV``` - ​​HTML kód položky
- ```components.formsimple.hide.NAZOV``` - ​​seznam polí, která se pro tuto položku v administraci nezobrazí (možné hodnoty: label, required, tooltip, placeholder)
- ```components.formsimple.firstTimeHeading.NAZOV``` - ​​nadpis nad polem, zobrazí se pouze při prvním výpisu pole s tímto názvem (používá se pro výběrová a zaškrtávací pole)

Příklad:

```properties
//najjednoduchsi typ pola
components.formsimple.label.meno=Meno
components.formsimple.input.meno=<div class="form-group"><label for="${id}">${label}${tooltip}</label> <input class="${classes}form-control" data-name="${labelSanitized}" id="${id}" name="${id}" placeholder="${placeholder}" type="text" maxlength="20" />${cs-error}</div>

//pole, ktoremu sa nezobrazi moznost zadat ze sa jedna o povinne pole (moznost .hide)
components.formsimple.label.popiska=Popiska (info text)
components.formsimple.input.popiska=<div class="form-group"><label for="${id}">${label}${tooltip}</label></div>
components.formsimple.hide.popiska=required

//ukazka pouzitia nadpisu nad vyberovym polom, hodnota .firstTimeHeading sa zobrazi len pred prvym polom
components.formsimple.label.radio=Výberové pole
components.formsimple.input.radio=<div class="form-check"><input class="${classes}form-check-input" data-name="${labelSanitized}" id="${id}" name="${id}" type="radio" value="${value}"/> <label for="${id}" class="form-check-label">${value}${tooltip}</label> ${cs-error}</div>
components.formsimple.firstTimeHeading.radio=<div class="form-group mt-3 mb-0"><label class="first-time">${label}</label></div>
components.formsimple.hide.radio=placeholder

//ukazka pouzitia ${iterable} pre vypis zoznamu vyberovych poli. Z pola Hodnota sa vytvori zoznam, ako oddelovac sa hlada znak | ak sa nenajde pouzije sa , a ak sa ani ta nenajde pouzije sa ako oddelovac medzera
//v kluci components.formsimple.iterable.radiogroup sa definuje HTML kod opakovaneho zaznamu, ten sa vlozi na miesto ${iterable}
components.formsimple.label.radiogroup=Skupina výberových polí
components.formsimple.input.radiogroup=<div class="form-group"><label for="${id}">${label}${tooltip}</label>${iterable} ${cs-error}</div>
components.formsimple.iterable.radiogroup=<div class="form-check"><input class="${classes}form-check-input" data-name="${labelSanitized}" id="${id}-${counter}" name="${id}" placeholder="${placeholder}" type="radio" value="${value}"/> <label for="${id}-${counter}" class="form-check-label">${value}</label></div>
components.formsimple.hide.radiogroup=placeholder

//ukazka pouzitie ${iterable} pre vypis SELECT pola
components.formsimple.label.select=Výberový zoznam - select
components.formsimple.input.select=<div class="form-group"><label for="${id}">${label}${tooltip}</label><select name="${id}" id="${id}" class="form-control form-select">${iterable} </select>${cs-error}</div>
components.formsimple.iterable.select=<option value="${value}">${value-label}</option>

//example of wysiwyg/cleditor - it must contains class ending formsimple-wysiwyg to render cleditor on page
components.formsimple.label.wysiwyg=Formátované textové pole
components.formsimple.input.wysiwyg=<div class="form-group"><label for="${id}">${label}${tooltip}</label> <textarea class="${classes}form-control formsimple-wysiwyg" data-name="${labelSanitized}" id="${id}" name="${id}" placeholder="${placeholder}">${value}</textarea>${cs-error}</div>
components.formsimple.hide.wysiwyg=placeholder
```

Pokud šablona samostatného checkboxu nebo rádia používá `value="${value}"` nebo `value="${valueSanitized}"`, editor [víceletého formuláře](../multistep-form/README.md) vyžaduje **Předvyplněnou hodnotu**. Proto ponechte pole `value` v klíči `components.formsimple.hide.NAZOV` dostupné. Pokud má být hodnota skryta před redaktorem, nastavte ji přímo v šabloně, například `value="true"` jako při souhlasu s podmínkami.

!>**Upozornění pro vícekrokové formuláře:** vlastní definice `components.formsimple.input.NAZOV`, která obsahuje nativní element `<input type="file">`, nebude fungovat. Nahrávání souborů je podporováno pouze pomocí komponenty `Dropzone`.
V kódu lze použít následující značky, které se při zobrazení formuláře nahradí:

- ```${formname}``` - ​​jméno formuláře bez mezer, diakritiky, malými písmeny, používá se pro form element do atributu name (to by mělo ještě začínat výrazem formMail pro použití ve standardním validačním mechanismu)
- ```${savedb}``` - ​​stejná hodnota jako ```formname```, používá se pro přehlednost v URL odeslání formuláře
- ```${id}``` - ​​ID elementu generované z jeho názvu (pole Hodnota v administraci), bez mezer, diakritiky, malými písmeny
- ```${itemId}``` - ​​identifikátor položky v rámci vykresleného formuláře
- ```${stepId}``` - ​​identifikátor kroku vícekrokového formuláře; u formuláře snadno je hodnota prázdná
- ```${label}``` - ​​text pro label element, hodnota z pole název v administraci
- ```${labelSanitized}``` - ​​text pro label element, hodnota z pole název v administraci, upravené speciální znaky aby jej bylo možné použít v HTML atributu
- ```${hint}``` - ​​HTML obsah pole **Nápověda** položky vícekrokového formuláře. Vkládá se za název pole do `<div class="form-hint">${hint}</div>`. Pokud nápověda není zadána, značka se nahradí prázdným textem.
- ```${value}``` - ​​text z pole hodnota v administraci
- ```${valueSanitized}``` - ​​hodnota pole upravená bez mezer, diakritiky a speciálních znaků pro použití v HTML atributu
- ```${placeholder}``` - ​​zástupný text, zobrazí se když má pole prázdnou hodnotu
- ```${classes}``` - ​​dodatečné CSS styly, aktuálně ```required``` pokud je zaškrtnuto Povinné pole v administraci
- ```${tooltip}``` - ​​HTML kód pro tooltip, hodnota z pole Tooltip v administraci
- ```${tooltipId}``` - ​​unikátní a pro HTML atribut bezpečné ID tooltipu, určené k propojení ovládacího prvku s obsahem tooltipu
- ```${cs-error}``` - ​​generovaný HTML kód pro chybovou hlášku
- ```${iterable}``` - ​​na uvedené místo se vloží opakující seznam polí (např. skupina výběrových polí), přičemž kód, který se opakuje je definován klíčem ```components.formsimple.iterable.MENO_POLA```
- ```${counter}``` - ​​pořadové číslo pro opakující záznam, je potřebný k nastavení unikátního ```id``` a ```for``` atributu
- ```${value-label}``` - ​​textová hodnota (label) pro opakující záznam, pokud obsahuje jinou hodnotu pro ```value``` a pro ```label``` (např v ```option``` tagu). Uživatel zadává možné hodnoty jako ```label:value```, tedy jako např. ```Pomaranč:orange,Jablko:apple``` pro zobrazení uvedených možností.
- ```{enumeration-options|ID_CISELNIKA|MENO_VALUE|MENO_LABEL}``` - ​​napojení získání seznamu ```option``` hodnot z aplikace číselník. Zadáno je ID číselníku, název sloupce pro hodnotu a název sloupce pro text.

!> Pokud výběr ve vícekrokovém formuláři ovlivňuje zobrazení nebo povinnost jiného pole, v šabloně ponechte `value="${value}"`. Například při výběru možnosti *Slovensko* uloží [editor podmínek](../multistep-form/README.md#jako-vytvořit-podmínku) její hodnotu `SK`. Se šablonou `value="r-${value}"` však prohlížeč odešle `r-SK` a podmínka **rovná se** nebude splněna. Pokud potřebujete odesílat `r-SK`, nastavte tuto hodnotu přímo v části **Povolené možnosti**. Ve stávajících podmínkách znovu vyberte možnost *Slovensko* a změny uložte.

### Pole z nastavení formuláře

V HTML překladových klíčích můžete použít i uložená nastavení formuláře přes značky `${settings.NAZOV_POLA}`. Jsou dostupné ve Formuláři snadno i ve vícekrokových formulářích, v náhledu položek v administraci a v emailové podobě formuláře.

| Značka | Hodnota |
| --- | --- |
| `${settings.fieldA}` až `${settings.fieldF}` | Volitelná pole A–F z nastavení formuláře. |
| `${settings.formName}` | Uložené jméno formuláře; na rozdíl od `${formname}` se při náhradě neupravuje na HTML identifikátor. |
| `${settings.recipients}` | Emailové adresy příjemců. |
| `${settings.ccEmails}` | Emailové adresy příjemců kopie. |
| `${settings.bccEmails}` | Emailové adresy skrytých příjemců. |
| `${settings.replyTo}` | Emailové adresy pro odpověď. |
| `${settings.subject}` | Nastavený předmět emailu. |
| `${settings.forward}` | URL přesměrování po úspěšném odeslání. |
| `${settings.forwardFail}` | URL přesměrování po chybě. |
| `${settings.maxSizeInKilobytes}` | Maximální velikost jednoho souboru v kB. |
| `${settings.maxCombinedSizeInKilobytes}` | Maximální celková velikost souborů v kB. |
| `${settings.allowedExtensions}` | Nastavený seznam povolených přípon. |
| `${settings.pictureHeight}` | Maximální výška obrázku v pixelech. |
| `${settings.pictureWidth}` | Maximální šířka obrázku v pixelech. |
| `${settings.formAddClasses}` | Dodatečné CSS třídy formuláře. |
| `${settings.rowView}` | Uložená nastavení zobrazení v řádku jako `true` nebo `false`. |
| `${settings.emailTextBefore}` | Text před obsahem emailu, může obsahovat HTML. |
| `${settings.emailTextAfter}` | Text za obsahem emailu, může obsahovat HTML. |

Pole **A–F**, **Text před emailem** a **Text za emailem** se vkládají jako HTML bez escapování. Oba emailové texty podporují HTML i při jejich běžném vložení před a za obsah emailu. Ostatní nastavení se escapují pro HTML text a atributy uzavřené v uvozovkách. Značky nejsou určeny pro přímé vkládání do JavaScriptu nebo CSS. Pole umožňující HTML používejte na místech určených pro HTML obsah, nikoli jako hodnoty atributů.

Příklad vlastního informačního pole, pokud volitelné pole A obsahuje `<strong>Pokyny k vyplneniu</strong>`:

```properties
components.formsimple.label.pokyny=Pokyny
components.formsimple.input.pokyny=<div class="form-instructions">${settings.fieldA}</div><p>Povolené prípony: ${settings.allowedExtensions}; maximálna veľkosť súboru: ${settings.maxSizeInKilobytes} kB.</p>
```

Značky můžete také přidat do stávajícího kódu začátku formuláře, například jako atribut `data-form-name="${settings.formName}"`, nebo za otevírací `<form>` vložit `<div class="form-intro">${settings.fieldB}</div>`. Ponechte přitom původní atributy a skripty šablony. Pro Formulář snadno jde o klíč `components.formsimple.form.start`, pro vícekrokový formulář o `components.multistep.form.start`.

Stejné značky fungují v konci formuláře, tooltipových šablonách, prvních nadpisech polí, opakovaných položkách `${iterable}` a technických informacích `components.formsimple.techinfo`. Ve vícekrokovém formuláři jsou dostupné iv HTML obalech kroků a řádků, nadpisu kroku, tlačítku Zpět a indikátoru načítání.

Používají se uložené hodnoty. Prázdné nebo chybějící nastavení se nahradí prázdným řetězcem; nedopočítává se například výchozí předmět emailu ani náhradní přesměrování po chybě. Neznámá značka zůstane nezměněna. Náhrada není rekurzivní: pokud hodnota pole A obsahuje `${settings.fieldB}` nebo `${id}`, tento výraz zůstane doslovný.

Použitím značky vložíte hodnotu do výsledného HTML dostupného návštěvníkovi. Platí to i pro emailové adresy včetně `${settings.bccEmails}` ; skrytý příjemce emailu se tak může zveřejnit na stránce. Dostupná jsou pouze uvedená nastavení, nikoli šifrovací klíč ani interní údaje entity.

### Vlastní HTML kód tooltipu

HTML kód tooltipu můžete v projektu upravit překladovým klíčem `components.formsimple.tooltipCode`. V jeho hodnotě jsou dostupné značky `${tooltipId}`, `${id}`, `${itemId}`, `${stepId}`, `${label}`, `${labelSanitized}`, `${value}`, `${valueSanitized}`, `${placeholder}` a `${classes}`. Značka `${label}` v tomto klíči obsahuje text z pole **Tooltip**, nikoli název formulářového pole.

Pro přístupné a jednoznačné propojení ovládacího prvku s obsahem tooltipu použijte stejnou hodnotu `${tooltipId}` v atributu `aria-describedby` ovládacího prvku av atributu `id` elementu s `role="tooltip"`. Nevytvářejte ID ručně pouze z `${id}`, `${itemId}` nebo `${stepId}`, protože samostatně nemusí být při opakovaném vložení formuláře unikátní.

Příklad:

```properties
components.formsimple.tooltipCode=<button type="button" class="info-tooltip" data-tooltip-trigger="true" aria-describedby="${tooltipId}" aria-owns="${tooltipId}"><svg class="icon info-tooltip__icon" aria-hidden="true"><use xlink:href="/sprite.svg#assistance"></use></svg><span class="sr-only">Info</span></button><span id="${tooltipId}" class="tooltip" role="tooltip" hidden="" data-tooltip="true"><span class="tooltip__arrow"> </span><span class="tooltip__dialog">${label}</span></span>
```

Pro popisnou vazbu tooltipu je rozhodující atribut `aria-describedby`, jehož hodnota musí odpovídat `id` elementu s obsahem tooltipu.

Hodnota tooltipu se nahrazuje pouze jednou. Pokud samotný text tooltipu obsahuje výraz jako `${id}`, zůstane zobrazen doslovně a neprovede se nad ním další substituce.

V zobrazení do emailu se hodnota pole tooltip nahrazuje za prázdný znak (aby v emailu nebyl zbytečně nefunkční tooltip).

### HTML kód tlačítek

HTML kód tlačítek ve [víceletých formulářích](../multistep-form/README.md) můžete upravit v sekci **Nastavení → Editace textů**. Změnou CSS tříd nebo přidáním ikony přizpůsobíte vzhled tlačítek designu webu.

#### Tlačítko pro pokračování nebo odeslání

Klíč `components.multistep.form.end` obsahuje HTML kód tlačítka pro přechod na další krok a v posledním kroku pro odeslání formuláře. Výchozí část hodnoty, která určuje vzhled tlačítka, je:

```html
<button type="submit" class="btn btn-primary mt-3" name="saveForm">${submitButtonText}</button>
```

Značka `${submitButtonText}` se nahradí textem nastaveným v aktuálním kroku. Pokud text není zadán, použije se překlad `components.multistep.form.next_step` (**Přejít na další krok**) nebo v posledním kroku `components.multistep.form.save_form` (**Odeslat formulář**).

Při změně vzhledu zachovejte `type="submit"`, `name="saveForm"` a značku `${submitButtonText}`. Klíč obsahuje také značku `{tech-info}` pro technické informace, zavírací tag `</form>` a skript pro inicializaci tooltipů. Tyto části ponechte; při úpravě tlačítka měňte pouze jeho HTML kód.

#### Tlačítko na předchozí krok

HTML kód tlačítka **Zpět** se nastavuje přes klíč `components.multistep.form.back_button`. Tlačítko se zobrazí od druhého kroku; do emailové podoby formuláře se nevkládá.

V hodnotě klíče jsou dostupné značky:

- `${previousStepId}` - ​​ID předchozího kroku.
- `${backButtonText}` - ​​text tlačítka nastavený v aktuálním kroku, případně výchozí překlad `components.multistep.form.back_step`. Text se před vložením do HTML escapuje.

Výchozí kód:

```properties
components.multistep.form.back_button=<button type="button" class="btn btn-outline-secondary mt-3 me-2" data-multistep-back-step="${previousStepId}">${backButtonText}</button>
```

Při změně vzhledu zachovejte `type="button"` a atribut `data-multistep-back-step="${previousStepId}"`, podle kterého se provádí návrat na předchozí krok.

### Napojení na číselník

Výběrové pole (`select`) můžete snadno napojit na číselník:

```html
<div class="govuk-form-group">
  <label for="${id}" class="govuk-label govuk-heading-m">${label}</label>
  ${tooltip} ${cs-error}
  <select name="${id}" id="${id}" class="form-control form-select govuk-select">{enumeration-options|${value}|value|label_sk}</select>
</div>
```

pomocí výrazu `{enumeration-options|ID_CISELNIKA|MENO_VALUE|MENO_LABEL}` jsou vytvořeny `<option>` elementy, přičemž při vkládání pole uživatel do hodnoty v dialogovém okně pole formuláře zadá ID typu číselníku (např. 4). To se ve výrazu nahradí za `${value}` a systém načte z daného číselníku hodnoty pro `<option value="value">label_sk</option>`. Číselník musí mít definovaná pole `value` s hodnotou a `label_sk` s textem. Pokud používáte formulář ve více jazycích, můžete mít i pole `label_en,label_cs` a v překladovém klíči v jednotlivých jazycích použít správné hodnoty místo `label_sk`.

Samozřejmě můžete vytvořit i přímo pole napojená na konkrétní typ číselník (v příkladu 4), tehdy nepoužijete hodnotu `${value}` ale přímo zadané ID v překladovém klíči. Uživatel pak nemusí při přidání pole nic zadávat:

```html
<div class="govuk-form-group">
  <label for="${id}" class="govuk-label govuk-heading-m">${label}</label>
  ${tooltip} ${cs-error}
  <select name="${id}" id="${id}" class="form-control form-select govuk-select">{enumeration-options|4|value|label_sk}</select>
</div>
```
