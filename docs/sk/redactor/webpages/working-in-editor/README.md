# Práca v editore

WebJET obsahuje inteligentný editor web stránok, ktorý vám čo najvernejšie zobrazuje, ako daná stránka bude vyzerať.

![](editor_preview.png)

Prehľad skratiek pre textový editor aj ďalšie časti administrácie nájdete na stránke [Klávesové skratky](../../admin/keyboard-shortcuts.md). Na Macu sa pri kopírovaní, vystrihovaní, vkladaní a úprave odkazov používa **Command (⌘)** namiesto **Ctrl**.

## Panel nástrojov v úzkom okne

Skupiny, ktoré sa nezmestia na lištu, nájdete pod tlačidlom **… Ďalšie nástroje**. Lišta zostáva v jednom riadku v Štandardnom editore aj v Page Builderi. Keď okno alebo náhľad rozšírite, skupiny sa vrátia na pôvodné miesta.

![Panel Ďalšie nástroje v mobilnom náhľade Page Buildera](toolbar-overflow.png)

Panel zostáva otvorený pri formátovaní textu, takže môžete použiť viac nástrojov za sebou. Zatvoríte ho kliknutím mimo panela, opätovným kliknutím na **…**, krížikom alebo klávesom **Escape**. Zatvorí sa aj pri prechode do iného bloku či otvorení dialógu. Dlhší obsah panela môžete posúvať.

Ak sa dialóg, napríklad Obrázok, Odkaz alebo Aplikácie, nezmestí do šírky náhľadu v Page Builderi, automaticky sa otvorí vo veľkosti okna prehliadača. Po potvrdení alebo zatvorení dialógu sa obnoví pôvodná šírka náhľadu a posun stránky. Počas automatického rozšírenia sa tlačidlo **Zmenšiť** nezobrazuje.

Klávesom **Alt+F10** prejdete na lištu. **Tab** prepína medzi dostupnými skupinami a tlačidlom **…**, šípky medzi nástrojmi v skupine. Tlačidlo **…** otvoríte klávesom **Enter**, medzerníkom alebo šípkou dole. Ak otvoríte vnorenú ponuku, napríklad farby či Štýly, prvý **Escape** zatvorí túto ponuku a ďalší panel nástrojov.

## Práca s textom (písanie / vkladanie / kopírovanie)

Pri práci s textom si musíte v prvom rade uvedomiť rozdiel medzi odsekom a zalomeným textom, čiže rozdelením vety do ďalšieho riadku. Jednotlivé odseky vytvoríte bežným stlačením ```ENTER```, zatiaľ čo zalomenie textu pomocou klávesovej kombinácie ```SHIFT + ENTER```.

Rozdiel medzi nimi je zreteľný hlavne kvôli väčšiemu odsadeniu medzi odsekmi (oproti zalomeniu textu). Ďalší dôležitý rozdiel je v tom, že viaceré úpravy textu (ako napríklad vytvorenie nadpisu) sa aplikujú na celý odsek. Pokiaľ takýto odsek obsahuje zalomenie riadka, tak sa táto zmena aplikuje aj na zalomený riadok.

Pokiaľ chcete, aby sa text po napísaní medzery nezalomil, môžete okrem normálnej medzery vložiť **pevnú medzeru**. Takýto prípad sa môže vyskytnúť napríklad pri písaní dátumov ```10. 2. 2009``` alebo rôznych iných textov, ktoré by nemali byť rozdelené na dva riadky, ako napr. veľkosť súborov ```123 kB``` alebo telefónne číslo ```0905 123 456```. Pevná medzera sa vkladá klávesovou kombináciou **Shift + medzerník**. Vzhľadovo sa nijak neodlišuje, rozdielne je len jej správanie sa voči okolitému textu na konci riadka.

**Text vo WebJET editore môžete upravovať nasledovnými spôsobmi**:

- písaním priamo do editora
- vložením z iného dokumentu (```DOC```, ```PDF```, ```XLS```, iná web stránka...)

### Vloženie z iného dokumentu

Na paneli nástrojov kliknite na <button type="button" class="editor-button editor-button--large editor-button--paste" disabled aria-label="Vložiť"><i class="ti ti-clipboard-text" aria-hidden="true"></i></button> **Vložiť** alebo stlačte `Ctrl+V`. Vložený text si zachová pôvodné formátovanie, ktoré sa môže líšiť od štýlu stránky.

**Vloženie neformátovaného textu** z panelu nástrojov pomocou ikony <button type="button" class="editor-button" disabled aria-label="Vložiť ako čistý text"><i class="ti ti-clipboard-typography" aria-hidden="true"></i></button>. Môžete použiť aj skratku pre vloženie bez formátovania, ktorú poskytuje váš prehliadač. Jej podoba závisí od prehliadača a operačného systému, napríklad `Ctrl+Shift+V`.
Tento spôsob vkladania textu vám text vloží bez akéhokoľvek formátovania, pre vkladanie bežného textu je preto najvhodnejší.

**Vloženie textu z ```Word``` / ```Excel``` súboru** z panelu nástrojov pomocou ikony <button type="button" class="editor-button" disabled aria-label="Vložiť z Wordu"><i class="ti ti-file-word" aria-hidden="true"></i></button>.
Táto možnosť vloží text so zachovanými odsekmi a tabuľkami, ale očistený od všetkých štýlov z pôvodného dokumentu.

### Kopírovanie textu

Kopírovanie textu je možné označením textu a kliknutím na ikonku <button type="button" class="editor-button editor-button--muted" disabled aria-label="Kopírovať"><i class="ti ti-copy" aria-hidden="true"></i></button> (alebo kombináciou kláves ```CTRL + c```).

### Vystrihnutie textu

Vystrihnutie textu je možné označením textu a kliknutím na ikonku <button type="button" class="editor-button editor-button--muted" disabled aria-label="Vystrihnúť"><i class="ti ti-cut" aria-hidden="true"></i></button> (alebo kombináciou kláves ```CTRL + x```).

## Práca so štýlmi a formátovanie textu

Ponuka **Štýly** obsahuje predvoľby pripravené pre dizajn vašej stránky, napríklad farby textu, odsadenie, pozadia alebo orámovanie. Dostupné štýly a ich názvy závisia od šablóny. Ovládanie je rovnaké v Štandardnom editore aj v Page Builderi.

<div class="video-container">
    <iframe width="790" height="444" src="https://www.youtube.com/embed/IomtyBHpx64" title="YouTube video player" frameborder="0" allow="accelerometer; autoplay; clipboard-write; encrypted-media; gyroscope; picture-in-picture" allowfullscreen></iframe>
</div>

Tlačidlo v paneli nástrojov zobrazuje aktuálny element, napríklad **Odsek** alebo **Nadpis 2**. Ak má nastavené štýly, uvedie skrátenú HTML značku a ich názvy, napríklad **H2 + Spodné odsadenie xs**. Dlhý zoznam sa oreže podľa šírky tlačidla; celý text zobrazíte podržaním kurzora nad ním. Pri výbere viacerých typov elementov sa zobrazí **Výber**.

Kliknite do textu alebo označte jeho časť a otvorte **Štýly** v paneli nástrojov. Vybraný štýl sa použije ihneď a okno zostane otvorené, takže môžete nastaviť viac vlastností za sebou. Na web sa zmeny prenesú až uložením stránky.

![Ponuka Štýly s výberom elementu, aktívnymi štýlmi a náhľadmi](roletka.png)

Pre správnu funkčnosť je potrebné mať správne nastavené [CSS selektory](../../../frontend/page-builder/blocks.md#selektory-štruktúry) a vytvorené [doplnkové komentáre](../../../frontend/examples/template-bare/README.md#vyhľadávanie-a-skupiny-štýlov) v CSS súbore web stránky.

### Výber upravovanej časti stránky

V hornej časti okna je cesta k aktuálnemu elementu, napríklad **Sekcia › Kontajner › Stĺpec › Odsek › Text**. Zvýraznená položka určuje, čo práve upravujete. Kliknutím na inú položku môžete nastaviť napríklad pozadie celej sekcie namiesto farby odseku. Farebné štvorčeky označujú rovnaké časti stránky ako v Page Builderi. Podržaním kurzora nad položkou zobrazíte podrobnosti o elemente.

- **Celý odsek:** umiestnite doň kurzor. Štýly odseku sa použijú na celý odsek.
- **Časť textu:** najprv označte slová, ktoré chcete upraviť. Ponuka sprístupní aj štýly pre vybraný text, napríklad jeho farbu.
- **Už upravený úsek textu:** kliknite dovnútra úseku. Ak je samostatne označený ako **Text**, ponuka upravuje tento úsek. Na nastavenie celého odseku prepnite v hornej ceste na **Odsek**.

### Vyhľadávanie, náhľady a kombinovanie štýlov

Štýly sú rozdelené do kategórií, ktoré môžete jednotlivo rozbaliť alebo zbaliť. Odkaz **Rozbaliť všetko / Zbaliť všetko** ovláda všetky zobrazené kategórie. Pole na vyhľadávanie hľadá v názvoch, CSS triedach, kategóriách aj skupinách bez rozlišovania veľkých písmen a diakritiky.

Vpravo pri každej položke vidíte náhľad jej vzhľadu: farbu textu, pozadie, rámik alebo podobu písma. Veľké písmo sa prispôsobí priestoru náhľadu; údaj v pixeloch ukazuje skutočnú veľkosť. Pri odsadení náhľad znázorňuje medzeru a jej hodnotu. Výsledok vždy vidíte aj priamo v obsahu stránky.

Vlastnosti môžete kombinovať, napríklad farbu textu s odsadením. Voľby s krúžkom v rovnakej skupine sa nahrádzajú: výber inej farby odoberie predchádzajúcu farbu z tejto skupiny. Samostatné štýly so štvorcovým políčkom sa dajú zapínať nezávisle. **Odstrániť** pri názve skupiny zruší voľbu danej skupiny. Opakovaným kliknutím na aktívny štýl ho odoberiete; rovnako funguje **×** pri jeho názve v hornej časti okna.

Ponuka zobrazuje štýly použiteľné pre aktuálny výber. Po zapnutí **Všetky štýly** uvidíte aj ostatné položky, ale tie, ktoré na vybraný element nemožno použiť, zostanú neaktívne.

Ak okno prekrýva upravovaný obsah, presuňte ho za bodkovanú rukoväť vedľa názvu **Štýly**. Po zatvorení a opätovnom otvorení sa vráti k tlačidlu v paneli nástrojov a zoznam sa posunie na začiatok. Zatvoríte ho krížikom, klávesom **Escape** alebo kliknutím mimo okna. Zmenu štýlu môžete vrátiť príkazom **Späť**.

### Obnovenie základného vzhľadu

Odkaz **Obnoviť základný vzhľad** odoberie z aktuálne vybraného elementu všetky odstrániteľné CSS triedy známe ponuke štýlov. Zachová jeho základné konštrukčné triedy aj ostatné triedy, ktoré ponuka nepozná. Zobrazí sa pri elemente, pre ktorý šablóna definuje základné triedy.

Ak máte vybraný **Kontajner**, obnoví vzhľad kontajnera; vnorené odseky ani textové úseky neupravuje. Ich zobrazenie však môže ovplyvniť napríklad farba zdedená z kontajnera. Obsah aj typ elementu zostanú zachované. Reset zahŕňa aj štýly skryté vyhľadávaním alebo zbalenou kategóriou a možno ho vrátiť jedným krokom **Späť**.

### Formát odseku a nadpisy

Na začiatku ponuky je kategória **Formát odseku** s voľbami **Odsek** a **Nadpis 1–6**. Kliknite do odseku a vyberte požadovanú úroveň nadpisu. Táto voľba mení typ celého odseku a jeho význam v štruktúre dokumentu. Samotný CSS štýl, ktorý zväčší písmo, z odseku nadpis nevytvorí.

![Formát odseku s výberom odseku a úrovní nadpisov](format-odseku.png)

Úrovne nadpisov voľte podľa členenia obsahu: hlavný nadpis, názvy sekcií, potom ich podsekcie. Ak šablóna už zobrazuje hlavný nadpis z názvu stránky, v obsahu ho nemusíte pridávať znova. Výberom **Odsek** zmeníte nadpis späť na bežný odsek; samostatne nastavené CSS štýly zostanú zachované.

Keď upravujete **Text** alebo celý kontajner, pre zmenu formátu najprv vyberte príslušný odsek. V niektorých blokoch Page Buildera určuje typ elementu samotná šablóna; vtedy je zmena formátu nedostupná a ponuka zobrazí vysvetlenie.

Definovanie dostupných štýlov opisuje [manuál pre web dizajnéra](../../../frontend/examples/template-bare/README.md#zoznam-štýlov-pre-editor).

### Ďalšie nástroje formátovania

Ďalší spôsob formátovania textu je pomocou nasledujúcich štandardných nástrojov (aplikujú sa označením textu, ktorý chcete upraviť):

- <button type="button" class="editor-button" disabled aria-label="Tučné"><i class="ti ti-bold" aria-hidden="true"></i></button>, **hrubé písmo**
- <button type="button" class="editor-button" disabled aria-label="Kurzíva"><i class="ti ti-italic" aria-hidden="true"></i></button>, *kurzíva*
- <button type="button" class="editor-button" disabled aria-label="Podčiarknuté"><i class="ti ti-underline" aria-hidden="true"></i></button>, <ins>podčiarknutie</ins>
- <button type="button" class="editor-button" disabled aria-label="Prečiarknuté"><i class="ti ti-strikethrough" aria-hidden="true"></i></button>, ~~prečiarknutie~~
- <button type="button" class="editor-button" disabled aria-label="Dolný index"><i class="ti ti-subscript" aria-hidden="true"></i></button>, <sub>dolný index</sub>
- <button type="button" class="editor-button" disabled aria-label="Horný index"><i class="ti ti-superscript" aria-hidden="true"></i></button>, <sup>horný index</sup>

Pre jednotný vzhľad stránky použite preddefinované štýly. Ručné nastavenie farby textu <button type="button" class="editor-button editor-button--menu" disabled aria-label="Farba textu"><i class="ti ti-text-color" aria-hidden="true"></i></button> alebo jeho pozadia <button type="button" class="editor-button editor-button--menu" disabled aria-label="Farba pozadia"><i class="ti ti-highlight" aria-hidden="true"></i></button> môže vzhľad stránky narušiť.

## Odstraňovanie formátovania

Ak chcete zmeniť nadpis na bežný odsek, kliknite doň a v ponuke **Štýly → Formát odseku** vyberte **Odsek**. CSS štýly odoberajte samostatne kliknutím na aktívnu položku alebo na **×** pri jej názve.

Pokiaľ chcete odstrániť z textu bežné formátovanie napríklad tučný text alebo kurzívu, môžete to spraviť dvomi spôsobmi. Buď po označení daného textu znova kliknete na daný formátovací nástroj, až kým sa formátovanie nezruší, alebo použijete univerzálny nástroj na odstraňovanie formátovania <button type="button" class="editor-button" disabled aria-label="Odstrániť formátovanie"><i class="ti ti-clear-formatting" aria-hidden="true"></i></button>

Tento nástroj funguje tak, že formátovaný text označíte a po kliknutí na <button type="button" class="editor-button" disabled aria-label="Odstrániť formátovanie"><i class="ti ti-clear-formatting" aria-hidden="true"></i></button> sa odstráni formátovanie na označenom texte. Tento nástroj odstraňuje aj kombinované formátovanie na texte (napr. kurzíva a tučný text spolu)

## Zoznamy (odrážkové / číslované) a odsadenie textu

Na vytvorenie očíslovaného zoznamu slúži ikonka <button type="button" class="editor-button" disabled aria-label="Vložiť/odstrániť číslovaný zoznam"><i class="ti ti-list-numbers" aria-hidden="true"></i></button>.
Na vytvorenie odrážkového (nečíslovaného) zoznamu slúži ikonka <button type="button" class="editor-button" disabled aria-label="Vložiť/odstrániť zoznam s odrážkami"><i class="ti ti-list" aria-hidden="true"></i></button>.

Z obyčajného odseku vytvoríte zoznam tak, že kliknete do daného odseku a kliknete na ikonku požadovaného zoznamu (číslovaný alebo odrážkový).

Pokiaľ chcete zmeniť typ odrážok pri číslovanom zozname, kliknite do položky zoznamu a cez kontextové menu (pravý klik myši) sa dostanete do vlastností zoznamu, kde si môžete zvoliť iný typ zoznamu.

![](list_right_click.png)

![](list_settings.png)

Pokiaľ chcete vytvoriť vnorený zoznam, kliknete do danej položky zoznamu a kliknutím na ikonku odsadenia doprava <button type="button" class="editor-button" disabled aria-label="Zväčšiť odsadenie"><i class="ti ti-indent-increase" aria-hidden="true"></i></button> vytvoríte vnorený zoznam. Zrušiť vnorený zoznam môžete ikonkou na odsadenie textu doľava <button type="button" class="editor-button editor-button--muted" disabled aria-label="Zmenšiť odsadenie"><i class="ti ti-indent-decrease" aria-hidden="true"></i></button>.

Vytváranie zoznamu ukončíte dvoj násobným stlačením klávesy ```ENTER``` na konci zoznamu.

## Odkazy na súbory a nahrávanie súborov

Ak chcete vytvoriť odkaz na dokument/súbor označte si text, ktorý má byť odkazom, kliknete na ikonku Odkaz <button type="button" class="editor-button" disabled aria-label="Odkaz"><i class="ti ti-link" aria-hidden="true"></i></button> alebo pomocou skratky ```CTRL + k```, zobrazí sa vám dialógové okno pre vytvorenie odkazu:

![](link_dialog.png)

- ak máte právo na **Manažér dokumentov** (`cmp_file_archiv`), v dialógu **Odkaz** sa zobrazí aj karta **Manažér dokumentov**.
  - V karte je dostupná stromová štruktúra priečinkov archívu a tabuľka dokumentov z vybraného priečinka.
  - Kliknutím na názov dokumentu sa jeho URL adresa automaticky skopíruje do poľa URL.
  - Ak potrebný dokument ešte nie je v archíve, môžete ho nahrať priamo v tejto karte presunutím súboru z počítača (`drag&drop`) do dialógu. Súbor sa nahrá do aktuálne zvoleného priečinka v strome.
  - Pri nahrávaní viacerých súborov alebo pri duplicite reálneho mena súboru sa zobrazia rovnaké možnosti ako v manažéri dokumentov: **Preskočiť**, **Nahradiť** alebo **Nová verzia**.
  - Potvrdíte OK, čím sa vám na vyznačenom mieste vytvorí odkaz na súbor z manažéra dokumentov.

![](link_dialog-file-archive.png)

!> Súbory a priečinky [Manažéra dokumentov](../../files/file-archive/README.md) uložené v `/files/archiv` sú v stromovej štruktúre dialógov **Odkaz** a **Obrázok** dostupné iba na zobrazenie a výber. Nie je ich možné nahrávať, premenovať, mazať ani inak upravovať. Na správu týchto súborov a priečinkov použite kartu **Manažér dokumentov**.

V dialógu **Odkaz** ich označuje ikona <i class="ti ti-folder-x"></i> iba na čítanie:

![](link_dialog-read-only-archive.png)

- v prípade ak je dokument **určený len pre aktuálnu web stránku**, je potrebné zvoliť položku “Média tejto stránky” a v nej položku “Súbory”.
  - Vyhľadáte dokument, kliknete naň a odkaz na dokument sa automaticky skopíruje do poľa URL.
  - V prípade ak sa v zozname požadovaný dokument nenachádza, funkciou ```drag&drop``` je možné nahrať dokument z vášho počítača
  - Potvrdíte OK, čím sa vám na vyznačenom mieste vytvorí odkaz na súbor.

- v prípade ak dokument **nie je určený len pre danú stránku** (dokument sa môže nachádzať aj na inej stránke), je potrebné zvoliť položku **Média všetkých stránok** a v nej položku **Súbory**.
  - Zobrazí sa vám adresárová štruktúra adresárov a súborov na serveri, na ktoré máte povolený prístup.
  - Vyhľadáte v adresároch požadovaný súbor, kliknete naň a odkaz na dokument sa automaticky skopíruje do poľa URL
  - Potvrdíte OK, čím sa vám na vyznačenom mieste vytvorí odkaz na súbor.

Podľa smernice na prístupnosť web sídla by všetky textové súbory na stiahnutie nachádzajúce sa na web stránkach mali byť uverejňované hlavne vo formáte ```PDF```. Formáty používané aplikáciou ```Word``` a ```Excel``` (```DOC``` a ```XLS```) nie sú vyhovujúce.

Pokiaľ máte na to oprávnenie, tak môžete v danom adresári pre súbory vytvárať aj nové pod-adresáre kliknutím na ikonku <button type="button" class="editor-button editor-button--action editor-button--add" disabled aria-label="Nový priečinok"><i class="ti ti-folder-plus" aria-hidden="true"></i></button>.
Názvy súborov na serveri by nemali obsahovať medzery, špeciálne znaky a písmená s diakritikou.

## Vkladanie a úprava odkazov na iné web stránky

Linky / odkazy na ďalšie stránky vkladáte podobne ako odkaz na dokument/súbor:

![](link_dialog-webpage.png)

- Označte text (slovo), ktorý má byť klikateľný ako odkaz. Potom kliknete na ikonku Odkaz <button type="button" class="editor-button" disabled aria-label="Odkaz"><i class="ti ti-link" aria-hidden="true"></i></button> alebo pomocou skratky ```CTRL+ k```. Otvorí sa vám dialógové okno, v ktorom je potrebné zvoliť položku **Web stránky** a v stromovej štruktúre vyhľadať stránku na ktorú chcete vytvoriť odkaz. Po kliknutí na meno stránky sa vám do poľa URL adresa skopíruje adresa označenej stránky. Potvrdením ```OK``` sa vám na stránke vytvorí odkaz na zvolenú web stránku.

- Ak chcete vložiť odkaz na stránku nachádzajúcu sa na inom web sídle (linka na externú web stránku), zadajte jej adresu priamo do poľa URL adresa (aj s prefixom ```https://```). Zároveň sa automaticky zmení pole **Cieľ** (v karte Cieľ) na hodnotu **Nové okno (```_blank```)**, čo zabezpečí, že po kliknutí na tento odkaz sa stránka otvorí v novom okne/karte prehliadača. Pole **Cieľ** sa na hodnotu  **Nové okno (```_blank```)** nastavuje aj v prípade, ak chcete vytvoriť odkaz na dokument na stiahnutie. Ak nechcete, aby sa odkaz otvoril do nového okna, treba parameter **Cieľ** nastaviť na hodnotu **To isté okno ```_self```**. Pri odkazoch na externé web stránky a na dokumenty je však otvorenie odkazu do nového okna odporúčané.

## Tlačidlá

Ak je vo web stránke vložený odkaz, alebo tlačidlo, ktoré má nastavený CSS štýl obsahujúci výraz `btn` (nastaviteľné cez konfiguračnú premennú `ckeditor_button_baseClass`) zobrazí sa po kliknutí na takýto odkaz v editore okno nastavenia tlačidla. V ňom je možné jednoducho zmeniť text tlačidla a nastaviť odkaz po kliknutí, štýl tlačidla a podobne.

![](link_dialog_button.png)

V karte rozšírené je možné nastaviť ďalšie atribúty ako ID elementu, titulok, popis pre čítačky (aria-label) a podobne.

![](link_dialog_button_advanced.png)

V ponuke formulárových prvkov vyberte **Tlačidlo**. V jeho nastaveniach môžete pridať aj SVG ikonu. Podrobnosti nájdete v [návode pre web dizajnéra](../../../frontend/setup/ckeditor.md#tlačidlo).

![Ponuka formulárových prvkov v editore](form-menu.png)

![](wjformbutton.png)

## Vkladanie obrázkov

Ak chcete vložiť na stránku obrázok, umiestnite kurzor na riadok alebo do bunky tabuľky, kde sa obrázok má nachádzať, a kliknite na ikonku pre vloženie obrázku <button type="button" class="editor-button editor-button--large editor-button--image" disabled aria-label="Obrázok"><i class="ti ti-photo" aria-hidden="true"></i></button>.

Ak chcete zmeniť existujúci obrázok je potrebné najprv raz kliknúť na obrázok, ktorý si želáte zmeniť. Následne je treba kliknúť na rovnakú ikonku vložiť/zmeniť obrázok alebo cez kontextové menu na položku **Vlastnosti obrázku**. Ďalší postup je v oboch prípadoch zhodný.

![](image_right_click.png)

Po kliknutí na ikonku sa vám zobrazí dialógové okno na vloženie obrázka:

![](image_dialog.png)

Dialóg predvolene zobrazuje len obrázky, videá a zvukové súbory. Rovnaké obmedzenie platí aj pri nahrávaní, vrátane priečinka **Súbory**. Výber súborov v počítači je obmedzený na tieto typy. Ak napríklad PDF alebo ZIP presuniete do dialógu, zobrazí sa chyba **Nepovolený typ súboru** ešte pred odoslaním súboru. Súbory, ktorých typ prehliadač nerozpozná, skontroluje server pred uložením. Pri nahrávaní viacerých súborov sa podporované súbory nahrajú a pri ostatných sa zobrazí upozornenie.

PDF a ďalšie dokumenty môžete nahrať cez dialóg na vloženie odkazu, kartu **Médiá** alebo **Prieskumník**.

Ak chcete spravovať dokumenty priamo v dialógu **Vlastnosti obrázka**, v časti **Nastavenia → Konfigurácia** nastavte `editorImageDialogAllowAllFiles` na `true`. V priečinku **Súbory** potom uvidíte aj existujúce PDF a ďalšie súbory. Nové súbory môžete nahrať tlačidlom **Nahrať súbory** alebo pretiahnutím do priečinka. Aj tu platia oprávnenia používateľa a bežné obmedzenia nahrávania. Ak chcete na dokument odkázať zo stránky, použite dialóg **Odkaz**.

### Karta Obsah

Ak sa súbor obrázka už nachádza na serveri, môžete ho vyhľadať v adresárovej štruktúre a kliknutím naň sa umiestnenie obrázka automaticky zapíše do políčka URL adresa.

Pri obrázkoch je potrebné zadefinovať aj Alternatívny text pre obrázok, ktorý sa využíva hlavne pre komunikáciu so slabozrakými a nevidiacimi návštevníkmi web stránky, alebo keď má používateľ vypnuté zobrazovanie obrázkov na web stránkach. Alternatívny text by mal vystihovať, čoho sa obrázok týka alebo čo je na ňom zobrazené.

Po zvolení obrázka sa automaticky vyplnia polia šírka a výška, ktoré definujú aktuálnu veľkosť zvoleného obrázka.

### Karta Fotobanka

Karta **Fotobanka** umožňuje získanie (stiahnutie) obrázkov z bezplatnej online platformy [Pixabay](https://pixabay.com). Táto platforma poskytuje rozsiahlu zbierku obrázkov, ktoré je [možné použiť zdarma](https://pixabay.com/service/license-summary/).

Po zadaní a vyhľadaní výrazu, Vám budú ponúknuté vyhovujúce obrázky. Ponuka obsahuje niekoľko strán, medzi ktorými viete prechádzať.

Pri vyhľadávaní vo fotobanke máte k dispozícii aj filtre:

- **Typ média** umožňuje vybrať režim vyhľadávania:
  - obrázky: `all`, `photo`, `illustration`, `vector`
  - videá: `all`, `film`, `animation`
- **Kategória** filtruje výsledky podľa tematickej oblasti (napr. `nature`, `business`, `travel`, ...).

Ak v poli **Typ média** vyberiete video, vyhľadávanie sa automaticky prepne na hľadanie video súborov.

![](image_dialog-pixabay.png)

Po kliknutí na niektorý z ponúkaných obrázkov sa zobrazí dialóg s náhľadom, poľom **Názov súboru** a hodnotami **šírka** / **výška** daného obrázka.

Pri vybranom videu sa zobrazí náhľad a názov súboru rovnako, ale rozmery (**šírka** / **výška**) sa v ukladacom dialógu nezadávajú.

Pole **Názov súboru** sa automaticky predvyplní podľa posledného vyhľadaného výrazu, ale pred uložením ho môžete upraviť. WebJET názov automaticky prevedie na malé písmená, odstráni diakritiku a nepovolené znaky a medzery nahradí pomlčkami. Príponu súboru nezadávajte, WebJET ju zistí podľa zdrojového obrázka a jej typ zobrazí ikonou napravo od názvu.

![](image_dialog-pixabay-add.png)

Ak si želáte zmeniť rozmery obrázka, môžete upraviť hodnotu **šírka** a jeho **výška** sa automaticky vypočíta podľa pôvodného pomeru obrázka.

Rozmery obrázka sa do názvu súboru nepridávajú. Ak názov nezadáte alebo súbor s rovnakým názvom už existuje vo zvolenom priečinku, zobrazí sa upozornenie a obrázok sa neuloží. Existujúci súbor sa neprepíše.

![](image_dialog-pixabay-add2.png)

Následne po kliknutí na tlačidlo **Uložiť do WebJET** sa obrázok stiahne a uloží pod zvoleným názvom. Automaticky sa prepne karta na **Obsah**, kde máte okamžite tento obrázok dostupný.

![](image_dialog-pixabay-save.png)

**URL adresa zdroja obrázku**

Uložené obrázky z **Fotobanky** majú automaticky vyplnenú hodnotu **URL adresa zdroja obrázku**. Túto hodnotu si viete pozrieť/upraviť v časti [Prieskumník](../../files/fbrowser/README.md) pri akcii [Úprava súborov](../../files/fbrowser/file-edit/README.md).

![](image_dialog-pixabay-edit.png)

### Karta Miniatúra

Karta **Miniatúra** umožňuje nastaviť parametre automatického generovania zmenšených obrázkov `thumbnail` priamo z dialógového okna vkladania obrázkov.

![](image_dialog-thumb.png)

**Režim bodu záujmu (IP)**

Výberom [režimu bodu záujmu](../../../frontend/thumb-servlet/interest-point.md) určíte, ktorá časť obrázka bude pri orezávaní zachovaná:

| Režim | Popis |
| ------- | ------- |
| `1` | Zachováva iba šírku (výška sa prispôsobí automaticky) |
| `2` | Zachováva iba výšku (šírka sa prispôsobí automaticky) |
| `3` | Zachováva šírku aj výšku + doplnenie pozadia farbou |
| `4` | Zachováva šírku aj výšku + doplnenie pozadia farbou |
| `5` | Zachováva šírku aj výšku bez doplnenia pozadia |
| `6` | Zachováva celý bod záujmu rozšírením výrezu na požadovaný pomer strán |

**Dynamické zobrazenie polí**

Polia na karte Miniatúra sa dynamicky zobrazujú/skrývajú podľa vybraného režimu bodu záujmu:

- Režimy `1` a `2`: Zobrazí sa iba jedno rozmerné pole (šírka alebo výška).
- Režimy `3` a `4`: Zobrazia sa obe rozmerné polia + pole pre farbu pozadia. Farbu zadajte vo formáte `#rrggbb`
- Režimy `5` a `6`: Zobrazia sa obe rozmerné polia bez poľa pre farbu.
- Pole **Vypnúť bod záujmu** sa zobrazí pre všetky režimy okrem prázdnej hodnoty a režimu `0`. To nastavuje, či sa pri generovaní aplikuje aj nastavený bod záujmu, alebo sa použije celý obrázok.

**Výber povoleného rozmeru**

Ak sú nastavené [povolené rozmery](../../../frontend/thumb-servlet/README.md#obmedzenia), karta ponúkne ich výber s názvom režimu a číslom `ip`, napríklad **96 px – Fixná výška (ip2)**. Voľba **Nepoužiť miniatúru** použije pôvodný obrázok.

V režime `strict` sa dá vybrať len povolená kombinácia. Existujúci nepovolený rozmer treba nahradiť povoleným alebo použiť pôvodný obrázok. Režimy `learn`, `check` a `allow` ponúkajú aj **Zadať vlastný rozmer…**, čo zobrazí polia opísané vyššie; pri prázdnom zozname sa tieto polia zobrazia priamo. V režime `deny` je karta skrytá.

![](image_dialog-thumb-strict.png)

### Video súbory

Cez dialógové okno pre vloženie obrázku môžete vkladať aj video súbory. Buď priamo z vášho servera výberom video súboru, alebo do poľa URL adresa zadáte odkaz na web stránku `YouTube/Facebook/TikTok`.

WebJET automaticky pre video súbor vloží namiesto obrázka video prehrávač.

### Editácia obrázkov

Pokiaľ je obrázok príliš veľký a nevojde sa vám do stránky, alebo potrebujete vykonať v obrázku inú zmenu môžete použiť editor obrázkov. Kliknite na obrázok a následne na ikonu ceruzky pre otvorenie [editora obrázkov](../../image-editor/README.md).

![](../../image-editor/editor-preview.png)

## Vkladanie a úprava tabuliek

Tabuľku je možné vytvoriť dvomi spôsobmi. Použiť preddefinovanú oštýlovanú tabuľku, alebo vložiť tabuľku kopírovaním z ```Word``` / ```Excel``` súboru.

### Vytvorenie farebnej tabuľky

Tabuľku vytvoríte kliknutím na ikonku **Vložiť tabuľku**,  <button type="button" class="editor-button editor-button--menu" disabled aria-label="Tabuľka"><i class="ti ti-table" aria-hidden="true"></i></button>:

![](table_preview.png)

V prípade ak potrebujete vytvoriť komplexnejšiu tabuľku, je potrebné kliknúť na **Viac** kde sa vám zobrazí dialógové okno pre nastavenie tabuľky:

![](table_dialog.png)

Tu môžete nastaviť počet stĺpcov a riadkov. Pokiaľ chcete, aby sa tabuľka šírkou prispôsobovala obsahu, tak šírku zadávať nemusíte (vymažte pred-vyplnenú hodnotu). Ostatné parametre by mali ostať s nulovou hodnotou, aby sa nebili s prednastaveným štýlom tabuľky. Potvrdením ```OK``` vložíte tabuľka na pôvodnú pozíciu kurzora.

### Vkladanie tabuľky z ```Word``` a ```Excel``` súboru

Pri vkladaní tabuľky z iných aplikácií, resp. dokumentov cez klávesovú skratku ```CTRL + v``` sa vás systém automaticky spýta, či chcete tabuľku vyčistiť. Pokiaľ kliknete ```OK```, tak editor očistí tabuľku  od neželaných formátovacích znakov pôvodného dokumentu, ale ponechá štruktúru tabuľky v pôvodnej forme.

Tabuľka zostane v obsahu stránky zachovaná aj vtedy, ak použijete na vkladanie textu nástroj na vkladanie textu z ```Word``` / ```Excel``` súboru <button type="button" class="editor-button" disabled aria-label="Vložiť z Wordu"><i class="ti ti-file-word" aria-hidden="true"></i></button>.

### Úprava existujúcej tabuľky

Ak potrebujete nejakým spôsobom upraviť existujúcu tabuľku, ktorá sa na stránke nachádza, alebo ktorú ste tam práve vložili niektorým z už spomenutých spôsobov, tak na jej úpravu máte k dispozícii viacero nástrojov. Kliknutím do niektorej z buniek tabuľky pravým tlačidlom myši sa vám zobrazí kontextové menu.

![](table_edit.png)

Pre vymazanie alebo pridanie ďalšieho riadka slúži pod-menu položky **Riadok**.

![](table_edit_row.png)

Pre vkladanie alebo zmazanie stĺpca slúži pod-menu položky **Stĺpec**.

![](table_edit_column.png)

Pokiaľ chcete zlúčiť dve susedné bunky (v rámci riadka), tak musíte označiť ich obsah (ak neobsahujú žiaden text najskôr do bunky zadajte ľubovoľný text aby sa dala bunka lepšie označiť), kliknúť pravým tlačidlom na tento označený obsah a zvoliť pod-menu položky **Bunka** a v tomto pod-menu položku **Zlúčiť bunky**.

![](table_edit_cell.png)

Obsah buniek sa potom zlúči do jednej a vy ho môžete ďalej upravovať.

Pokiaľ chcete odstrániť pôvodné orámovanie tabuľky, zmeniť odsadenie buniek, alebo urobiť tabuľku farebnú kliknite na položku **Vlastnosti tabuľky**. Zobrazí sa vám dialógové okno, v ktorom môžete zmeniť rôzne parametre tabuľky okrem počtu riadkov a stĺpcov tabuľky (tie sa upravujú už spomenutým spôsobom na predchádzajúcej strane).

![](table_dialog.png)

Pokiaľ chcete, aby sa tabuľka svojou šírkou prispôsobovala obsahu, tak sa šírka tabuľky zadávať nemusí (vymažte hodnotu). Ak chcete, aby bola tabuľka na celú šírku stránky, tak môžete zadať hodnotu 100 percent. Výšku nezadávajte.

Pokiaľ chcete zmeniť zarovnanie textu v bunke tabuľky na stred alebo doprava, tak kliknite do danej bunky pravým tlačidlom myši a zvoliť pod-menu položky **Bunka** a v tomto pod-menu položku **Vlastnosti bunky**.

Zobrazí sa vám dialógové okno pre vlastnosti bunky, v ktorom si môžete nastaviť vertikálne alebo horizontálne zarovnanie textu v bunke. Ostatné parametre v okne nemeňte.

![](table_edit_cell_edit.png)

## Vloženie aplikácie

Na paneli editora kliknite na ikonu **Aplikácie** <button type="button" class="editor-button editor-button--large editor-button--apps" disabled aria-label="Aplikácie"><i class="ti ti-box" aria-hidden="true"></i></button>. V časti **Objavovať** nájdete vybrané aplikácie s ukážkami. Tlačidlom **Vložiť** na karte otvoríte nastavenia aplikácie.

![Vybrané aplikácie v časti Objavovať](appstore.png)

Vľavo vyberte kategóriu alebo **Všetky aplikácie**. Jednu aplikáciu môžete nájsť vo viacerých kategóriách. V predvolenom nastavení patrí napríklad **Mapa** do kategórií **Kontakt** aj **Podujatia**. Na začiatku kategórie môžu byť jedna alebo dve veľké karty s ukážkami aplikácií. Správca môže [zmeniť kategórie, ich obsah aj výber veľkých kariet](../../../custom-apps/appstore/README.md#kategórie-aplikácií).

![Fotogaléria a Video v kategórii Obrázky a video](../../../custom-apps/appstore/category-featured.png)

V úzkom okne vyberte kategóriu alebo všetky aplikácie z ponuky nad zoznamom.

![Výber kategórie nad zoznamom aplikácií](appstore-narrow.png)

Do poľa **Hľadať** zadajte časť názvu, napríklad `map`. Vyhľadávanie funguje aj bez diakritiky. Pri nadpise **Výsledky vyhľadávania** vidíte počet zhôd. Vyhľadáva sa vo všetkých dostupných aplikáciách. Kliknutím na krížik vo vyhľadávacom poli sa vrátite do vybratej kategórie.

![Výsledky vyhľadávania výrazu map](appstore-search.png)

Pod názvom aplikácie v zozname vidíte prvú vetu jej opisu. Ak sa nezmestí do jedného riadka, skráti sa výpustkou. Ak opis chýba, zobrazí sa kategória. Kliknutím na riadok otvoríte celý opis a ukážky. Tlačidlo **Vrátiť sa späť na zoznam** vás vráti na pôvodné miesto v zozname aj so zadaným vyhľadávaním. Ak máte v systéme zapnuté obmedzenie pohybu, kategórie aj detaily aplikácií sa otvoria bez animácií.

Ak má aplikácia návod, pod opisom nájdete tlačidlo **Viac informácií**. Návod sa otvorí na novej karte v jazyku administrácie. Po návrate môžete pokračovať vo vkladaní aplikácie.

![Opis a ukážka aplikácie Mapa](appstore-insert.png)

Tlačidlom **Vložiť do stránky** otvoríte nastavenia mapy. Ikonou **Pomocník** vedľa tlačidla maximalizácie otvoríte rovnaký návod ako v detaile aplikácie. Potvrdením nastavení vložíte mapu do editora.

![Nastavenia mapy pred vložením](appstore-editorcomponent.png)

Ak chcete neskôr zmeniť nastavenia alebo sa vrátiť k návodu, v editore kliknite na vloženú aplikáciu.

### Karta zobrazenie

Väčšina aplikácii obsahuje kartu Zobrazenie pre spoločné nastavenia (ak táto možnosť v aplikácii nie je z rôznych dôvodov vypnutá).

![](../../../custom-apps/appstore/common-settings-tab.png)

Karta obsahuje parametre:

- Zobrazenie na zariadeniach, slúžiaci na nastavenie [podmieneného zobrazenia aplikácia](../../../custom-apps/appstore/README.md#podmienené-zobrazenie-aplikácie) na zariadeniach typu tablet, telefón alebo štandardný počítač. Ak nie je zvolená žiadna možnosť, zobrazí sa aplikácia na všetkých zariadeniach (rovnako ako keď sú zvolené všetky možnosti).
- Prihlásený používateľ - umožňuje nastaviť zobrazenie aplikácie podľa stavu prihlásenia návštevníka web sídla - zobrazenie vždy, len ak je používateľ prihlásený, alebo ak nie je prihlásený. V editore stránok sa aplikácia zobrazí vždy, ale v náhľade, alebo zobrazení stránky sa zobrazí podľa nastavenej hodnoty.
- Čas vyrovnávacej pamäte (minúty) - slúži na nastavenie doby v minútach, po akú má byť inicializovaná aplikácia uložená vo vyrovnávacej pamäti pre jej rýchlejšie zobrazenie. Napríklad zoznam noviniek sa nemení často a ich načítanie je náročné na databázový server, je teda vhodné nastaviť napríklad hodnotu 30. Ak je prihlásený administrátor, vyrovnávacia pamäť sa nepoužije a vždy sa zobrazia aktuálne údaje.

**Štýl** - sekcia obsahuje nastavenia pre obalenie výstupu aplikácie do `div` kontajnera. Môžete tak nastaviť napríklad odsadenie aplikácie v stránke, šírku alebo rôzne štýly zobrazenia, ale aj informácie pre čítačku pre slabozrakých návštevníkov:

- CSS trieda - výber CSS tried z preddefinovaného zoznamu (napr. `container`, `mt-2`, `w-100`). Zoznam dostupných tried je nastaviteľný cez konfiguračnú premennú `appWrapperClasses` (čiarkou oddelený zoznam). Konfiguračná premenná podporuje dva formáty zápisu:
  - jednoduchý formát - len názov CSS triedy, napr. `container,mt-2,w-100` - názov triedy sa zobrazí priamo v editore.
  - formát s prekladovým kľúčom - `prekladový_kľúč:css_trieda`, napr. `apps.wrapper.container:container` - v editore sa zobrazí preložený text podľa jazyka administrácie (napr. "Kontajner (container)"), ale do HTML sa vloží len hodnota CSS triedy. Prekladový kľúč sa vyhľadá v prekladových textoch.
  - oba formáty je možné kombinovať v jednom zozname, napr. `apps.wrapper.container:container,mt-2,apps.wrapper.w-75:w-75`.
- ID - nastavenie HTML `id` atribútu pre obaľovací `div` element.
- Titulok - nastavenie HTML `title` atribútu pre obaľovací `div` element.
- `Aria Label` - nastavenie `aria-label` atribútu pre obaľovací `div` element, ktorý slúži na zlepšenie prístupnosti pre čítačky obrazovky.

Ak je nastavená niektorá z týchto hodnôt, výstup aplikácie sa automaticky obalí do `div` elementu so zadanými atribútmi. V náhľade aplikácie v editore sa zobrazia informácie o nastavených atribútoch.

## Pred pripravené bloky

Editor stránky ponúka možnosť vkladania prednastavených blokov (```HTML``` objektov) na stránku. Napr. tabuľka, text, kontaktný formulár atď. Viete vložiť aj obsah inej stránky do aktuálnej stránky (napr. opakujúci sa formulár).

Zobrazenie blokov vykonáte kliknutím na ikonu <button type="button" class="editor-button editor-button--large editor-button--blocks" disabled aria-label="Vložiť predpripravený blok"><i class="ti ti-layout-board-split" aria-hidden="true"></i></button>  v editore stránky, ktorá zobrazí dialógové okno s kategóriami blokov.

Viac informácii v opise aplikácie [pred-pripravené bloky](../../apps/htmlbox/README.md).

## Vkladanie špeciálnych znakov

Ak chcete vložiť znak, ktorý nemáte na klávesnici (napríklad `$`, `€` alebo `@`), kliknite na <button type="button" class="editor-button" disabled aria-label="Vložiť špeciálny znak"><i class="ti ti-omega" aria-hidden="true"></i></button> **Vložiť špeciálny znak** a vyberte ho z ponuky.

![](specialchar_dialog.png)

Po kliknutí na požadovaný znak sa vám daný znak napíše na pozíciu kurzora. Špeciálne znaky sa vkladajú ako text, takže nemajú žiadne ďalšie nastavenia.

!> Upozornenie: ikona pre vkladanie špeciálnych znakov môže byť v niektorých prípadoch zmenená na ikonu <button type="button" class="editor-button" disabled aria-label="Vložiť ikonu Font Awesome"><i class="ti ti-icons" aria-hidden="true"></i></button> pre vkladanie [FontAwesome](../../../frontend/webpages/fontawesome/README.md) obrázkov.

## Vkladanie textu na ťažko dostupné miesta

Niekedy je ťažké umiestniť kurzor napríklad za posledný odstavec alebo obrázok. Editor v takejto situácii zobrazuje tzv. pomocnú čiaru. Tá umožňuje vložiť prázdny text, obrázok, aplikáciu alebo blok. V prípade Page Builder po kliknutí umožní vložiť pripravený blok do stránky.

![](wjmagicline.png)

Podobne je niekedy problém vložiť kurzor za poslednú SVG ikonu, tučný text a podobne. V takom prípade za elementom editor zobrazuje ikonu pre presun kurzora na dané miesto. Niekedy sa presun nemusí podariť na prvé kliknutie, odporúčame vopred kliknúť kdekoľvek do textu a potom na ikonu pre presun kurzora.

![](wjmagicline-append.png)

## Detekcia zmeny obsahu stránky

Editor stránok obsahuje mechanizmus, ktorý detekuje zmeny obsahu stránky. Keď kliknete na tlačidlo Zrušiť na zatvorenie okna a zároveň boli vykonané zmeny v obsahu stránky, zobrazí sa vám dialógové okno s upozornením, že neboli uložené zmeny. Kliknutím na OK okno zatvoríte bez uloženia zmien, kliknutím na Zrušiť sa vrátite späť do editora stránky.

Po otvorení stránky v editore sa po 5 sekundách získa aktuálny obsah stránky (aby sa stihli načítať všetky skripty a náhľady aplikácii) a tento sa následne porovnáva s aktuálnym obsahom pri kliknutí na tlačidlo Zrušiť. Čiže správna detekcia funguje po 5 sekundách od otvorenia stránky v editore.
