# Položky formuláře

Přes kartu položky formuláře umíte vytvářet vícekrokové formuláře. Tyto formuláře umožňují rozdělení formulářů na více kroků, což zlepšuje uživatelskou zkušenost a zvyšuje přehlednost. Samozřejmě můžete vytvářet jednoduché formuláře pouze s jedním krokem.

## Vytvoření formuláře

Formulář můžete vytvořit v sekci **Aplikace > Formuláře**, přesněji v kartě [Seznam formulářů](../form/README.md). Seznam obsahuje formuláře všech typů, včetně vícekrokových, ale při vytvoření nového se vždy vytvoří vícekrokový formulář.

![](forms-list.png)

Klepnutím na tlačítko přidat se zobrazí dialog pro [vytvoření nového formuláře](../form/README.md#vytvoření-formuláře).

![](form-create-dialog.png)

Musíte zadat unikátní název formuláře a chcete-li odesílat odpovědi na email i vaši email adresu. Více informací k polím formuláře naleznete v sekci [Vytvoření formuláře](../form/README.md#vytvoření-formuláře).

## Položky formuláře

V seznamu odeslaných formulářů se pro formulář typu vícekrokový zobrazuje karta **Položky formuláře**.

![](form-detail.png)

Klepnutím na tuto kartu se zobrazí sekce, kde můžeme formuláři přidávat položky a kroky.

![](default-form.png)

Karta **Položky formuláře** je rozdělena na tři sloupce:

- **Kroky formuláře** - tabulka obsahující seznam kroků formuláře.
- **Položky formuláře** - tabulka obsahující seznam položek (jednotlivá formulářová pole) formuláře patřících do právě vybraného kroku.
- **Náhled formuláře** - zobrazení náhledu právě zvoleného kroku formuláře s možností [výběru CSS šablony](#výběr-css-šablony-v-náhledu).

![](real-form.png)

## Kroky formuláře

První sloupec zobrazuje seznam kroků formuláře. V tomto seznamu můžeme přidávat, duplikovat, mazat, upravovat a měnit pořadí kroků formuláře. Každý vytvořený krok tedy představuje reálný krok ve formuláři, který se zobrazí uživateli. K jednotlivým krokům můžete přidávat položky formuláře, které se zobrazí v daném kroku.

![](form-step-editor.png)

Můžete vyplnit **Úvodní text**, který se zobrazí na začátku kroku. V textu můžete použít [značky přihlášeného uživatele](#značky-přihlášeného-uživatele) a [značky hodnot položek](#značky-hodnot-položek) z již vyplněných kroků. V kartě **Pokročilé** můžete změnit text tlačítka pro přechod na další krok (nebo odeslání formuláře, pokud jde o poslední krok) i text tlačítka pro návrat na předchozí krok. V kartě **Kód skriptu** můžete vložit vlastní HTML/JavaScript kód, který se vloží a provede při zobrazení kroku.

### Návrat na předchozí krok

Od druhého kroku se zobrazuje tlačítko **Přejít na předchozí krok**. Návštěvník se jím může vrátit k již vyplněným údajům a opravit je. Text tlačítka nastavíte v editoru daného kroku v kartě **Pokročilé**, v poli **Předchozí krok**, například na **Zpět**. Pokud pole necháte prázdné, použije se výchozí text.

Web designér může upravit také [HTML kód tlačítka](../formsimple/README.md#html-kód-tlačítek), například jeho CSS třídy nebo přidat ikonu.

<div class="video-container">
    <iframe width="790" height="444" src="https://www.youtube.com/embed/5ooxA3JVWc0" title="YouTube video player" frameborder="0" allow="accelerometer; autoplay; clipboard-write; encrypted-media; gyroscope; picture-in-picture" allowfullscreen></iframe>
</div>

Tlačítko **Zpět** zachová rozpracované údaje i bez vyplnění všech povinných polí. Když se do kroku vrátíte, obnoví se texty, výběry i dokončená nahrávání. Zachová se také vymazání hodnoty nebo zrušení výběru. Ověření CAPTCHA je třeba zopakovat. Pokud se data nepodaří uchovat, zůstanete v aktuálním kroku a můžete návrat zkusit znovu.

Při přechodu na další krok formulář zkontroluje viditelná pole. Pokud návštěvník některé pole skryje změnou výběru, jeho poslední hodnota zůstane rozpracována i po přechodu na jiný krok a návratu. Platí to už v prvním kroku. Pokud návštěvník před skrytím text vymazal nebo zrušil výběr, pole zůstane prázdné.

Například při dopravě **Kuriér** návštěvník opraví telefonní číslo a poté zvolí **Osobní odběr**. Číslo se skryje. Pokud se z následujícího kroku vrátí a vybere **Kuriér**, uvidí opravené číslo. Pokud dokončí formulář s osobním odběrem, číslo se do odpovědi neuloží a nezobrazí se ani v e-mailu či PDF.

!>**Upozornění:** Používejte tlačítko **Zpět** ve formuláři. Zachování dat je dočasné a neslouží k pokračování po obnovení nebo zavření stránky.

### Duplikování

Při duplikování kroku se zkopírují všechny položky, které se v daném kroku nacházejí, do nového kroku. Tímto způsobem můžeme rychle vytvořit podobné kroky bez nutnosti přidávat všechny položky znovu.

### Mazání

Při mazání kroku se odstraní všechny položky, které se v daném kroku nacházejí. Před mazáním je vhodné zkontrolovat, zda v daném kroku nejsou žádné důležité položky, které bychom chtěli zachovat.

## Položky formuláře

Druhý sloupec obsahuje položky formuláře (nebo položky kroku formuláře), které se zobrazí až po zvolení kroku v prvním sloupci. V této tabulce můžete přidávat, duplikovat, upravovat, mazat a měnit pořadí položek formuláře. Položky se přidávají do právě zvoleného kroku (takže jednotlivé kroky formulář se nebudou navzájem ovlivňovat).

![](form-item-editor.png)

Pole **Název pole** používá jednořádkový editor. Text můžete zvýraznit, změnit jeho barvu nebo přidat odkaz. Nadpisy, seznamy a zalomení řádků nejsou povoleny. Při vložení víceřádkového textu nebo úpravě HTML se řádky spojí mezerami a blokové formátování se odstraní.

### Kopírování polí mezi formuláři

Nastavené pole můžete použít v jiném formuláři nebo kroku bez opětovného vyplňování jeho nastavení:

1. V tabulce **Položky formuláře** označte jedno uložené pole a klikněte na <button class="btn btn-sm btn-outline-secondary" type="button"><span><i class="ti ti-clipboard" aria-hidden="true"></i></span></button> pro zkopírování.
2. Otevřete cílový formulář ve stejné nebo jiné kartě prohlížeče a vyberte krok.
3. Klepněte na <button class="btn btn-sm btn-outline-secondary buttons-paste-field" type="button"><span><i class="ti ti-clipboard-plus" aria-hidden="true"></i></span></button> pro vložení zkopírovaného pole. Otevře se editor nového pole s původním nastavením a vybraným cílovým krokem. Pořadí je předvyplněno na konec kroku.
4. Podle potřeby upravte nastavení a uložte. Zavřením editoru bez uložení nevznikne nové pole.

Kopíruje se uložený stav pole včetně textů, možností nebo odkazů na číselník, validaci, nastavení **Povinné pole** a nastavení statistiky. **Podmínky zobrazení a povinnosti se nekopírují**, protože odkazují na pole původního formuláře. Nekopírují se ani počítadla chyb. Původní pole i jeho podmínky zůstanou zachovány.

Interní schránka uchovává jedno pole **30 minut** a umožňuje opakované vložení. Kopírování dalšího pole nahradí její obsah; vložení platnost neprodlužuje. Schránka funguje i po obnovení stránky a mezi kartami stejné adresy administrace ve stejném profilu prohlížeče, pro stejného uživatele a doménu. Systémová schránka se nemění. Tlačítko **Vložit pole** je dostupné po výběru kroku, pokud schránka obsahuje platné pole podporovaného typu. Můžete také vkládat do prázdného kroku.

Kopie je samostatná: následné úpravy původního pole ji nezmění. CSS šablony a skripty kroku se nepřenášejí, proto výsledný vzhled závisí na cílovém formuláři.

### Přidávání a úprava položek

Editor pro přidávání a úpravu položek je speciální tím, že mění svůj obsah podle zvoleného typu pole (položky). To znamená, že pro každý typ položky (např. Jméno, Příjmení atd.) se zobrazí různá nastavení a možnosti konfigurace. Podle zvoleného typu položky můžete nastavit parametry jako:

- **Typ pole** - určuje jaký druh vstupu bude položka představovat (např. textové pole, výběr z rozbalovacího seznamu, zaškrtávací políčko atd.). Jednotlivá pole [připravuje designér web sídla](../formsimple/README.md#informace-pro-web-designera) a jsou stejné jako pro aplikaci formulář snadno.
- **Povinné pole** - zda je položka povinná k vyplnění.
- **Povolená hodnota** - pro pokročilou validaci vstupu uživatele umíte zvolit libovolný počet regulárních výrazů, které musí být splněny, aby byl vstup platný. Každá možnost používá formát **kód - název**, například **alphabetLowercase - povoleno jen malé znaky**. Název se zobrazuje v jazyce administrace. Podle názvu i kódu můžete vyhledávat. Kód odpovídá sloupci **Kód** v sekci [Regulární výrazy](../form/regexps.md).
- **Oříznout mezery** - pokud je zvoleno, úvodní a koncové mezery se z hodnoty odstraní ještě před vyhodnocením podmínek zobrazení a povinnosti polí, validací a uložením. Nastavení je dostupné pro podporovaná textová pole. Nepoužívá se pro výběrová pole a formátované textové pole.
- **Název pole** - název, který se zobrazí uživateli. Pokud není zadán použije se název shodný s typem pole.
- **Podrobnější popis** - volitelná nápověda, která se ve formuláři zobrazuje za názvem pole. Editor podporuje odstavce, seznamy, odkazy a rozsáhlejší HTML obsah. Pole je dostupné pro všechny typy položek hned za názvem pole a přenáší se i při kopírování položky. Vlastní HTML šablony polí mohou nápovědu vložit značkou `${hint}`.
- **Identifikátor položky ve formuláři** - technický identifikátor se automaticky vytvoří z názvu položky bez HTML značek a doplní se rozlišující příponou tak, aby byl ve formuláři jedinečný. Zobrazuje se až při úpravě uložené položky a nelze jej měnit. Používá se v podmínkách, uložených datech a v [značkách hodnot položek](#značky-hodnot-položek).

Pravidla **Povolená hodnota** se u povinného pole kontrolují i ​​pro prázdnou hodnotu. U nepovinného pole se kontrolují pouze tehdy, když je pole vyplněno. Při odeslání kroku se povinnost určí podle karty **Povinnost**, pokud obsahuje podmínky, jinak podle přepínače **Povinné pole**.

Pokud návštěvník při přechodu na další krok zapomene vybrat povinnou možnost, hlášení zmizí hned po výběru. Při automatickém doplňování je třeba vybrat návrh ze seznamu. Hlášení zmizí i tehdy, když se pole skryje nebo prázdné pole přestane být povinné. Pokud však návštěvník zadal e-mail v nesprávném tvaru, upozornění na chybný formát zůstane i při nepovinném poli.

Na kartě **Pokročilé** můžete nastavit i tyto parametry:

- **Krok formuláře** - krok, ke kterému položka patří, můžete tak snadno položku přesunout do jiného kroku.
- **Pořadí** - určuje pořadí položky v rámci kroku.
- **Předvyplněná hodnota** - v textovém poli se zobrazí jako počáteční text. U samostatného pole typu **Zaškrtávací pole** nebo **Výběrové pole (radio)** zadejte text možnosti, například *Ano* nebo *Kuriér*. Návštěvník ho uvidí vedle políčka a po označení se tento text odešle. U rádií se stejným názvem zadejte každé možnosti jinou hodnotu.
- **Povolené možnosti** - u položky typu výběrové pole (select, checkbox skupina, radio skupina, automatické doplňování apod.) můžete manuálně definovat seznam možností. Každá možnost se skládá z textu zobrazeného uživateli a hodnoty odeslané při odeslání formuláře. Možnosti lze přidávat, odebírat a měnit jejich pořadí pomocí `drag & drop`. Přepínačem **Přidat prázdnou možnost** - můžete do výběrového seznamu nebo skupiny výběrových polí vložit na začátek i volbu bez hodnoty. U nového pole je přepínač vypnutý. Pole se zobrazuje pouze pokud není povolena možnost **Použít propojení na číselník**.

Do názvu i hodnoty ručně zadané možnosti můžete přímo napsat dvojtečku `:` i svislou čáru `|`. Zadáte-li název `Ráno 09:30` a hodnotu `AM`, návštěvník uvidí celý název a formulář odešle `AM`. Při názvu `Popoludnie` a hodnotě `14:00` použijte v podmínkách celou hodnotu `14:00`. Název `BA | Centrum` a hodnota `BA|1` v jednom řádku vytvoří jednu možnost.

Při starším zápisu `Morning:09:00` zůstává název `Morning` a hodnota `09:00`. Pokud ve starším formuláři chybí část názvu či hodnoty nebo se možnost rozdělila na více řádků, opravte ji v editoru. Původní obsah obou sloupců nelze spolehlivě obnovit.

Po opravě zkontrolujte i navazující podmínky. Pokud máte ve starších údajích uloženy zápisy `&#58;` nebo `&#124;`, automatické doplňování i podmínky je čtou jako `:` nebo `|`.

![](form-item-editor-advanced.png)

- **Použít odkaz na číselník** - přepínač, který určuje, zda se možnosti výběrového pole zadávají manuálně přes **Povolené možnosti**, nebo se načítají dynamicky z aplikace [Číselníky](../../apps/enumeration/README.md).
- **Propojení na číselník** - zobrazí se u položky typu výběrové pole, pokud je povolena možnost **Použít propojení na číselník**. Nastavíte číslo (ID) číselníku, sloupec číselníku pro text zobrazený uživateli a sloupec pro odesílanou hodnotu. Možnosti se tak generují dynamicky z dat číselníku a při změně údajů v číselníku se automaticky aktualizují i ​​ve formuláři.

![](form-item-editor-advanced-enum.png)

- **Zástupní text** - text, který se zobrazí v poli jako nápověda pro uživatele pokud není pole vyplněno (je prázdné).
- **Tooltip** - pokud zadáte hodnotu tooltipu, zobrazí se při názvu pole informační bublina.
- **Vlastní chybová zpráva** - text nebo překladový klíč, který nahradí standardní zprávu při chybě validace dané položky.

Při odeslání kroku WebJET CMS ověří, zda každá vybraná hodnota patří mezi možnosti pole. Platí to i pro možnosti z číselníku a automatické doplňování. Pokud výběr není platný, u pole se zobrazí zpráva **Zadaná hodnota v poli není platná.** Nahradit ji můžete v nastavení **Vlastní chybová zpráva**.

Pokud během vyplňování odstraníte již vybranou možnost, při odeslání formuláře se návštěvník vrátí na příslušný krok a může výběr opravit.

U samostatného zaškrtávacího pole a rádia vyplňte **Předvyplněnou hodnotu** i tehdy, když je výběr nepovinný nebo jeho povinnost závisí na podmínce na kartě **Povinnost**. Samotné mezery nestačí. Pokud má starší položka prázdnou hodnotu, otevřete ji a doplňte hodnotu na kartě **Pokročilé**. Dokud ji nedoplníte, návštěvník nedokáže splnit povinný výběr.

Samostatná rádiová tlačítka se stejným textem v poli **Název pole** a stejným nastavením přepínače **Povinné pole** tvoří jednu skupinu. Formulář zobrazí společný nadpis pouze jednou. Pokud do stejného názvu vložíte odkazy na různé stránky, v nadpisu se zobrazí pouze odkaz z prvního tlačítka.

Pokud má každá možnost vlastní odkaz, vložte jej do pole **Podrobnější popis** příslušné položky. Například pro obě tlačítka zadejte název *Podmínky* bez odkazu. U možnosti *Domácnost* vložte do popisu odkaz na podmínky pro domácnosti a u možnosti *Firma* odkaz na podmínky pro firmy.

U typu **Souhlas s podmínkami** se po zaškrtnutí automaticky odešle `true`. Chcete-li souhlas vyžadovat, stačí zapnout **Povinné pole**.

Chcete-li definovat vlastní položky formulářů, nebo chcete změnit existující, či změnit jaká nastavení jsou dostupná pro jednotlivé typy položek, podívejte se do dokumentace v sekci [Položky formulářů](../formsimple/README.md#informace-pro-web-designera).

!>**Upozornění:** ve vícekrokovém formuláři nefungují vlastní typy položek, které přímo vykreslí nativní element `<input type="file">`. Soubor lze nahrát pouze pomocí komponenty `Dropzone`.

!>**Upozornění:** při úpravě položky formuláře nedoporučujeme měnit typ položky, ale raději nahradit původní položku novou.

### Prázdná možnost

Přepínač **Přidat prázdnou možnost** přidá do seznamu (select) prázdný řádek a do skupiny rádií volbu **Bez zvolené možnosti** pro zrušení výběru. Hodnota je prázdná, takže povinné pole vyžaduje jinou možnost. Text rádia určuje klíč `components.formsimple.emptyOptionLabel.radiogroup`. Při zaškrtávacím poli a automatickém doplňování je přepínač ve výchozím nastavení skryt, protože je lze vyprázdnit bez něj.

Přítomnost `emptyOption` v klíči `components.formsimple.hide.TYP_POLA` přepínač skryje; odstraněním jej znovu zpřístupníte. Pro rádio:

```properties
components.formsimple.hide.radiogroup=placeholder,trimValue,regexValidationArr,emptyOption
```

Ostatní položky zachovejte a změnu nastavte ve všech používaných jazycích. Při skrytí se prázdná možnost nezobrazí ani ve starších formulářích a při uložení se odstraní z konfigurace. Nastavení platí pouze pro manuální možnosti, nikoli pro propojení na číselník.

### Validace při opuštění pole

Kontrola upozorní na chybu v textovém poli hned po jeho opuštění, například klávesou `Tab`. Chybová zpráva se zobrazí u pole. Funkce je ve výchozím nastavení zapnuta.

Vypnete ji v administraci v [Konfigurace](../../../admin/setup/configuration/README.md) nastavením proměnné `multistepform_validateOnBlur` na hodnotu `false`.

Kontrola se řídí nastaveními **Povinné pole**, **Oříznout mezery** a **Povolená hodnota**. Podmínky povinnosti se zohlední až při odeslání kroku, kdy se zkontrolují všechny údaje. Samotné opuštění pole údaje neukládá.

V poli **Povolená hodnota** vybíráte [regulární výrazy](../form/regexps.md), kterým musí zadaná hodnota vyhovět. Kontrolují se všechna vybraná pravidla. Při prázdném výběru se formát hodnoty neověřuje.

### Automatické doplňování

Typ pole **Automatické doplňování - autocomplete** nabízí návštěvníkovi možnosti dle zadávaného textu. Seznam vytvoříte v poli **Povolené možnosti** nebo jej propojíte s aplikací [Číselníky](../../apps/enumeration/README.md). Každá možnost může mít odlišný zobrazovaný text a odesílanou hodnotu.

Vyhledávání se spustí po zadání nejméně dvou znaků, nerozlišuje velikost písmen ani diakritiku a prohledává text i hodnotu možnosti. Zobrazí se nejvýše 30 výsledků. Po výběru se do formuláře uloží hodnota zvolené možnosti.

### Řádkové zobrazení

Můžete se setkat se situací, kdy Vám editor nedovolí přidat zvolenou položku. To může nastat, pokud se jedná o speciální položku určenou pro řádkové zobrazení formuláře (obecně mají tyto položky v názvu "řádkové zobrazení"). Dokud formulář nebude v režimu řádkového zobrazení, tyto položky sice ve výběru uvidíte, ale nebudete je moci použít.

![](row-view.png)

Formulář přepnete do režimu řádkového zobrazení v [nastaveních formuláře](../form/README.md#vytvoření-formuláře).

### Značky přihlášeného uživatele

Pokud chcete v položce nebo v úvodním textu kroku použít informace o aktuálním přihlášeném uživateli (např. jeho jméno nebo email), můžete použít speciální značky. Tyto značky se automaticky nahradí příslušnými hodnotami při zobrazení formuláře. Pro nepřihlášené uživatele budou nahrazeny prázdnou hodnotou. V položce je zadejte do pole **Předvyplněná hodnota**, pokud je pro daný typ položky dostupné.

Dostupné značky jsou:

- ```!LOGGED_USER_NAME!``` - ​​jméno a příjmení (je-li konf. proměnná ```fullNameIncludeTitle``` nastavena na true obsahuje i titul)
- ```!LOGGED_USER_FIRSTNAME!``` - ​​jméno
- ```!LOGGED_USER_LASTNAME!``` - ​​příjmení
- ```!LOGGED_USER_TITLE!``` - ​​titul
- ```!LOGGED_USER_LOGIN!``` - ​​přihlašovací jméno
- ```!LOGGED_USER_EMAIL!``` - ​​emailová adresa
- ```!LOGGED_USER_COMPANY!``` - ​​firma
- ```!LOGGED_USER_CITY!``` - ​​město
- ```!LOGGED_USER_ADDRESS!``` - ​​adresa (ulice)
- ```!LOGGED_USER_COUNTRY!``` - ​​stát
- ```!LOGGED_USER_PHONE!``` - ​​telefon
- ```!LOGGED_USER_ZIP!``` - ​​PSČ
- ```!LOGGED_USER_ID!``` - ​​ID uživatele
- ```!LOGGED_USER_BIRTH_DATE!``` - ​​datum narození
- ```!LOGGED_USER_FIELDA!``` - ​​volné pole A
- ```!LOGGED_USER_FIELDB!``` - ​​volné pole B
- ```!LOGGED_USER_FIELDC!``` - ​​volné pole C
- ```!LOGGED_USER_FIELDD!``` - ​​volné pole D
- ```!LOGGED_USER_FIELDE!``` - ​​volné pole E
- `!LOGGED_USER_GROUPS!` - ​​seznam skupin uživatelů

### Značky hodnot položek

Hodnotu již vyplněné položky můžete vložit do **Úvodního textu** následujícího kroku nebo do [stránky s verzí pro email](../form/README.md#karta---nastavení) značkou `!identifikator-polozky!`. Identifikátor se zobrazuje při úpravě uložené položky.

Pokud má například položka identifikátor `emailova-adresa-1`, použijte značku `!emailova-adresa-1!`. Při zobrazení dalšího kroku nebo při vytvoření e-mailu se značka nahradí potvrzenou hodnotou. Pokud položka zůstala prázdná nebo byla při potvrzení kroku skryta, místo značky se nevypíše nic.

### Podmíněné zobrazení/validování položky

Pro každou položku formuláře můžete nastavit pravidla, která dynamicky mění její chování podle hodnot jiných položek.

K dispozici jsou dvě samostatné karty:

- **Zobrazení** - určují, zda se položka zobrazí nebo skryje (podmínky zobrazení).
- **Povinnost** - určují, zda bude položka povinná nebo nepovinná (podmínky povinnosti).

Obě karty používají stejný typ pravidel a stejný způsob vyhodnocování. Liší se pouze výsledným efektem. Nastavení z jedné karty neovlivňují nastavení druhé karty.

Ve videu nastavíte formulář **Poptávka na službu** tak, aby se název firmy zobrazil pouze při výběru možnosti **Firma**. Telefon zůstane viditelný pro každého, ale povinen bude pouze pro firmu. Na kartě [Vazby](#vazby) uvidíte, která pole používají odpověď na otázku **Typ zákazníka**.

<div class="video-container">
    <iframe width="790" height="444" src="https://www.youtube.com/embed/rsLmwmGuP8k" title="Formulár, ktorý sa prispôsobí odpovediam návštevníka | WebJET CMS" frameborder="0" allow="accelerometer; autoplay; clipboard-write; encrypted-media; gyroscope; picture-in-picture" allowfullscreen></iframe>
</div>

![](tab-visibilityConditions.png)

!>**Upozornění:** Systém nekontroluje, zda jsou zadané podmínky reálně splnitelné, proto je nastavujte tak, aby mohly nastat. Vyhněte se i situacím, kdy má položka podmíněné zobrazení a zároveň se její hodnota používá v další podmínce, protože může vzniknout mrtvá situace. Rovněž nedoporučujeme měnit pořadí kroků, pokud již máte nastavené podmínky, protože může nastat situace, kdy pole z kroku 1 čeká na hodnotu pole z kroku 3, což nebude fungovat správně.

#### Kdy jsou podmínky dostupné

- Karty s podmínkami se zobrazí pouze při editaci stávající položky (ne při vytváření nové).
- Dostupnost karet závisí na typu pole:
  - Pokud položka nepodporuje nastavení **Povinné pole**, nebude dostupná ani karta **Podmínky povinnosti**.
  - U grafických položek (např. mezera, nový řádek, prázdná buňka) podmínky nejsou dostupné, protože se nejedná o interaktivní vstupní pole.
- Jsou-li nastaveny **Podmínky povinnosti**, hodnota přepínače **Povinné pole** se ignoruje.
- V podmínkách můžete použít pouze položky ze stejného nebo z předchozích kroků formuláře.

#### Jak vytvořit podmínku

Výsledné pravidlo vytvoříte kombinací jednotlivých řádků v tabulce podmínek. Každý řádek představuje jednu podmínku s více parametry. Na jednu položku můžete přidat více podmínek.

Jedná se o plochou strukturu (bez závorek), takže není podpořeno vnořování podmínek.

Každá podmínka obsahuje tyto parametry:

- **Pole formuláře** - položka, jejíž hodnota se použije při vyhodnocení podmínky. Možnosti jsou seřazeny stejně jako ve formuláři. Rádiová tlačítka se stejným názvem pole a nastavením **Povinné pole** se nabízejí jako jedna skupina na pozici prvního tlačítka, i když jsou mezi nimi jiná pole. Upravovaná položka se v seznamu nenabízí. Při úpravě rádiového tlačítka se nenabízí celá jeho skupina, protože tlačítka sdílejí stejný identifikátor položky.
- **Podmínka porovnání** - způsob porovnání hodnoty pole:
  - **rovná se**
  - **nerovná se**
  - **obsahuje**
  - **neobsahuje**
  - **začíná na**
  - **končí na**
  - **je prázdné**
  - **není prázdné**
- **Srovnávaná hodnota** - hodnota, vůči které se porovná obsah vybraného pole. U výběrových seznamů, skupin výběrových a zaškrtávacích polí a samostatných rádiových tlačítek vybíráte pro podmínky **rovná se** a **nerovná se** z možností daného pole. Zobrazuje se text možnosti, uloží se její hodnota. Podporovány jsou i možnosti z číselníku. Při podmínkách **obsahuje**, **neobsahuje**, **začíná na** a **končí na** iu ostatních polí zadáváte text. Prázdnou hodnotu ověříte podmínkou **je prázdné** nebo **není prázdné**.
- **Ignorovat velikost písmen** - porovnání nebude citlivé na velká/malá písmena. Volba se zobrazuje pouze při ručním zadávání srovnávané hodnoty, při výběru z předdefinovaných možností je skrytá.
- **Logický operátor** - spojení s následující podmínkou:
  - `AND` - ​​musí platit obě podmínky,
  - `OR` - ​​stačí, pokud platí alespoň jedna podmínka.

![](tab-visibilityConditions-create.png)

!>**Upozornění:** U operátorů **je prázdné** a **není prázdné** se pole **Srovnávaná hodnota** a **Ignorovat velikost písmen** automaticky skryjí, protože se testuje pouze existence obsahu pole, nikoli jeho konkrétní hodnota.

#### Vyhodnocování pravidel

- Podmínky se vyhodnocují průběžně během vyplňování kroku.
- Jsou-li splněny **Podmínky zobrazení**, pole se zobrazí, jinak se skryje.
- Jsou-li splněny **Podmínky povinnosti**, pole je povinné, jinak je nepovinné.
- V uložené HTML kopii a ve standardním HTML e-mailu označuje hvězdička pole, která byla povinná při odeslání formuláře. Po návratu na předchozí krok rozhodují poslední potvrzené odpovědi. Skrytá pole se nezobrazí.
- Pokud je výběr povinný, u nadpisu samostatného zaškrtávacího pole nebo skupiny samostatných rádiových tlačítek se zobrazí jedna hvězdička. Pokud šablona nemá nadpis, hvězdička se zobrazí při první viditelné možnosti. Když podmínky skryjí poslední možnost, skryje se i nadpis.
- U samostatných rádiových tlačítek se stejným názvem a nastavením přepínače **Povinné pole** se podmínky povinnosti vyhodnocují pro každou možnost zvlášť. Pokud alespoň jedna viditelná možnost vyžaduje výběr, návštěvník musí vybrat jednu z viditelných možností.
- Pokud návštěvník nevybere povinnou možnost ve skupině samostatných rádiových tlačítek, chybové hlášení se zobrazí jednou pod poslední viditelnou možností. Pokud ji podmínka skryje, hlášení se přesune pod poslední ze zbývajících možností. Když se skryjí všechny možnosti, hlášení zmizí.
- Pokud se po změně podmínky znovu zobrazí již označená možnost, hlášení o chybějícím výběru zmizí, jakmile je tato možnost dostupná a má neprázdnou hodnotu. Návštěvník ji nemusí označit znovu.
- Při výběru více možností se jejich hodnoty porovnávají jako jeden text v pořadí odeslání, například `SK,CZ`. Prázdné hodnoty a hodnoty obsahující pouze mezery se vynechají. Pokud návštěvník nic nevybere, platí podmínka **je prázdné**.
- Skryté pole není povinné a formulář jej nevaliduje. Podmínky zobrazení a povinnosti v tomto i v dalších krocích jej považují za prázdné.
- Když se pole znovu zobrazí ve stejném kroku nebo po [návratu na krok](#návrat-na-předchozí-krok), obnoví se poslední rozpracovaná hodnota. Při dalším potvrzení kroku ji formulář zkontroluje podle aktuálních pravidel a povolených možností.

#### Důležitá omezení

- Podmínka nemůže odkazovat sama na sebe. Jedná se o nepovolený stav a podmínka nebude možné uložit.
- Položku, která je použita v podmínkách jiných položek, nelze odstranit.
- Při odstranění položky se odstraní i její podmínky zobrazení a povinnosti. Pole, na která tyto podmínky odkazovaly, pak můžete odstranit, pokud je nepoužívá podmínka další existující položky. Podmínky se odstraní i při smazání celého kroku nebo formuláře.
- Při úpravě takové položky editor zobrazí upozornění na závislé položky. Uložení můžete povolit v kartě **Pokročilé** volbou **Uložit iu existujících závislých položek**.

Při pokusu o úpravu nebo odstranění položky, která je použita v podmínce jiné položky, se zobrazí chyba i notifikace se seznamem závislých položek.

![](save-condition-error.png)

### Vazby

Karta **Vazby** při úpravě stávajícího pole ukazuje, která další pole používají jeho hodnotu.

- **Zobrazení polí** – pole, jejichž zobrazení závisí na tomto poli.
- **Povinné vyplnění polí** – pole, jejichž povinné vyplnění závisí na tomto poli.

![Karta Vazby se seznamy polí používaných v podmínkách zobrazení a povinnosti.](tab-relations.png)

Každé pole se v příslušném seznamu zobrazí jednou, i když se na něj odkazuje ve více částech podmínky.

Klepnutím na název otevřete editor daného pole. Pokud je v jiném kroku, přepne se i vybraný krok formuláře. Při neuložených změnách si před přechodem můžete vybrat, zda je chcete zahodit, nebo zůstat v původním editoru.

Například u pravidla „Telefonní číslo je povinné, pokud Jméno a příjmení obsahuje text“ naleznete v kartě **Vazby** pole **Jméno a příjmení** položku **Telefonní číslo** v seznamu podmínek povinnosti. Samotné pravidlo nadále upravujete v kartě **Povinnost** pole **Telefonní číslo**.

### Statistika

Karta **Statistika** umožňuje zapnout statistiku odpovědí pro danou položku formuláře. Statistiku aktivujete zvolením možnosti **Zobrazit statistiku**. Po jejím zapnutí se zobrazí všechna dostupná nastavení statistiky pro danou položku.

!>**Upozornění:** Povolením/zamítnutím možnosti **Zobrazit statistiku** ovlivníte pouze statistiku této jedné položky formuláře, ne ostatních položek.

Dostupná nastavení:

- **Zobrazit statistiku** – po zvolení se zobrazí graf reprezentující odpovědi na toto pole v sekci **Statistiky formuláře**.
- **Typ grafu** – určuje, jakým typem grafu chcete data reprezentovat.
- **Počet hodnot** – počet nejčastějších hodnot, které se zobrazí v grafu.
- **Zobrazit "Ostatní"** – po zvolení se v grafu zobrazí zbývající hodnoty (ty, které nepatří mezi top X podle nastavení **Počet hodnot**) jako jedna položka s názvem "Ostatní".
- **Zobrazit "Nezodpovězeno"** – po zvolení se v grafu zobrazí i nezodpovězené odpovědi jako položka "Nezodpovězeno". Užitečné zejména tehdy, pokud pole není povinné a uživatel mohl nechat pole nevyplněno.
- **Srovnávat laxně** – po zvolení se při seskupování odpovědí ignoruje velikost písmen a diakritika (např. `Áno` a `ano` se sečtou dohromady jako stejná odpověď).
- **Vybrat barevné schéma pro graf** – po zvolení se zpřístupní výběr barevného schématu grafu. Každé barevné schéma obsahuje 5 barev. Pokud graf obsahuje více než 5 hodnot, barvy se začnou opakovat. Při velkém počtu hodnot doporučujeme schéma nenastavovat – použije se výchozí schéma, které vzniká kombinací tří 5-barevných schémat s různými odstíny.

![](form-item-editor-stat.png)

## Náhled formuláře

Třetí sloupec sekce **Obsah formuláře** je náhled formuláře. Tento náhled zobrazuje aktuální krok formuláře tak, podobně jako jej uvidí uživatel. Náhled se aktualizuje vždy, když nastane nějaká změna v tabulce kroky nebo položky formuláře. Tímto způsobem můžete orientačně vidět, jak bude formulář vypadat po provedení změn.

Na konci každého kroku se automaticky vygeneruje tlačítko, jehož text se mění podle toho, zda je krok poslední nebo ne. Pokud není poslední, tlačítko bude mít text **Přejít na další krok**, jinak **Odeslat formulář**. Text tlačítka můžete změnit v nastavení kroku, například na **Pokračovat** nebo **Registrovat se**.

Od druhého kroku se zobrazuje také tlačítko na [návrat na předchozí krok](#návrat-na-předchozí-krok).

### Výběr CSS šablony v náhledu

V záhlaví náhledu je výběrové pole **CSS šablona**, pomocí kterého můžete ihned vyzkoušet připravené vzhledy formuláře. Seznam obsahuje všechny dostupné CSS šablony a možnost **Bez šablony**, která zobrazí základní vzhled.

Vybraná šablona se použije pouze v administračním náhledu a neuloží se do nastavení formuláře. Vzhled formuláře na webové stránce nastavíte zvlášť v poli **CSS šablona** při [vložení aplikace Formulář](#css-šablony). Každá vložená instance formuláře může mít zvolenou jinou šablonu.

![](real-form.png)

!>**Upozornění:** Náhled formuláře je orientační a může se kompozičně i graficky lišit od skutečného zobrazení na stránce. V editoru se zobrazují všechny položky bez ohledu na nastavené podmínky, abyste uměli formulář lépe navrhnout a zkontrolovat. Na reálné stránce se však formulář mění dynamicky podle podmínek zobrazení (některá pole se mohou skrýt nebo zobrazit podle hodnot jiných polí) a zároveň podle použité šablony a stylů stránky, do které je formulář vložen.

## Vložení formuláře do stránky

Vytvořený formulář můžete vložit do web stránky pomocí aplikace Formulář ve které vyberete název vytvořeného formuláře.

![](app-editor.png)

Na jednu stránku můžete vložit i více instancí stejného vícekrokového formuláře. Každá instance pracuje nezávisle a vygenerované HTML identifikátory polí obdrží vlastní prefix, například `f1-` a `f2-`, aby se navzájem neovlivňovaly.

### CSS šablony

Při vkládání nebo úpravě aplikace **Formulář** na stránce můžete v poli **CSS šablona** vybrat připravený vzhled formuláře. Volba **Bez šablony** ponechá základní zobrazení podle stylů stránky. Každá vložená instance může používat jinou připravenou šablonu, aniž by ovlivnila ostatní formuláře na stránce, včetně formulářů s volbou **Bez šablony**.

Stejný výběr je dostupný v [náhledu formuláře v administraci](#výběr-css-šablony-v-náhledu). Tam slouží pouze k vyzkoušení vzhledu a nemění nastavení aplikace vložené na stránce. Po výběru vhodného vzhledu proto nastavte šablonu iv příslušné aplikaci na stránce.

### JavaScript událost po zobrazení kroku

Po vložení HTML kódu kroku do stránky a inicializaci jeho podmínek formulář odešle na objektu `window` nativní událost `CustomEvent` s názvem `WJ.multistepForm.stepShown`. Událost se odešle pro první krok, po přechodu na další krok i při návratu na předchozí krok. Není třeba načítat administrační soubor `webjet.js` ani knihovnu `jQuery`.

```javascript
window.addEventListener("WJ.multistepForm.stepShown", (event) => {
    const {
        wrapper,
        stepElement,
        form,
        formName,
        stepId,
        language,
        domIdPrefix,
        isInitialStep
    } = event.detail;

    console.log("Multistep form step shown", formName, stepId, stepElement);
});
```

Objekt `event.detail` obsahuje:

- `wrapper` - ​​kořenový `div.multistep-form-app` konkrétní instance formuláře,
- `stepElement` - ​​`div.multistepStepContent` s právě vloženým krokem,
- `form` - ​​element `form` právě zobrazeného kroku,
- `formName` - ​​název formuláře používaný na serveru,
- `stepId` - ​​identifikátor právě zobrazeného kroku,
- `language` - ​​jazyk použitý při načtení kroku,
- `domIdPrefix` - ​​prefix HTML identifikátorů polí konkrétní instance, například `f1-`,
- `isInitialStep` - ​​hodnota `true` při prvním zobrazeném kroku dané instance, jinak `false`.

Pokud je na stránce více vícekrokových formulářů, event listener přijme události ze všech instancí. Konkrétní formulář rozlišíte pomocí hodnot `wrapper` nebo `formName`.

Pokud potřebujete zachytit i událost prvního kroku, listener zaregistrujte před inicializací aplikace vícekrokového formuláře.

## Konfigurační proměnné

Dostupné konfigurační proměnné pro vícekrokové formuláře:

- `multistepform_nameFields` - ​​seznam začátků identifikátorů polí, která budou považována za pole pro jméno. Například hodnota `meno` odpovídá také položce `meno-priezvisko-1`. Do emailu se použije první nalezené neprázdné jméno.
- `multistepform_emailFields` - ​​seznam začátků identifikátorů polí, která budou považována za pole pro emailovou adresu. Například hodnota `email` odpovídá také položce `emailova-adresa-1`. Na potvrzení přijetí formuláře se použijí všechny nalezené platné emailové adresy.
- `multistepform_attachmentDefaultName` - ​​přednastavený název přílohy v emailech, který se použije pokud se nepodaří získat skutečný název souboru přílohy.
- `multistepform_subjectDefaultValue` - ​​přednastavený překladový klíč pro předmět emailu, který se použije pokud není zadaný předmět v nastaveních/atributech formuláře.
- `multistepform_validateOnBlur` - ​​řídí [validaci textových polí při jejich opuštění](#validace-při-opuštění-pole). Výchozí hodnota je `true`. Kontrolu vypnete nastavením hodnoty `false` v **Nastavení → Konfigurace**. Nastavení platí pro všechny vícekrokové formuláře a uplatní se při načtení kroku.
