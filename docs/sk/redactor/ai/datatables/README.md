# Používanie AI asistentov

Logika využívania AI asistentov je jednotná naprieč celým CMS, aby mal používateľ konzistentný zážitok bez ohľadu na kontext. V tejto kapitole nájdete prehľad správania asistenta v dátových tabuľkách, editore webových stránok, v nástroji PageBuilder, pri označení textu aj v editore obrázkov.

## Textové polia

Asistent pri textovom poli (jednoriadkové pole aj `textarea`) slúži na vygenerovanie nového obsahu alebo úpravu existujúceho. Spúšťa sa cez tlačidlo <button class="btn btn-outline-secondary btn-ai" type="button"><i class="ti ti-sparkles"></i></button> na konci poľa.

![](textarea-focus.png)

Po kliknutí sa otvorí okno so všetkými dostupnými asistentmi pre dané pole. Sú prehľadne rozdelení do skupín (napr. **Generovanie**, **Vylepšenie**). Pri každom je názov, ikona a poskytovateľ.

![](textarea-assistants.png)

Kliknutím na asistenta sa spustí jeho vykonanie. Ak má povolené postupné načítavanie, výsledok sa bude zobrazovať po častiach; inak sa zobrazí až po dokončení.

![](textarea-waiting.png)

Pri bežnom generovaní textu sa výsledok po dokončení automaticky vloží do poľa. V okne sa zobrazí potvrdenie a informácia o spotrebe tokenov. Ak výsledok nevyhovuje, pomocou tlačidla <button class="btn btn-outline-secondary btn-ai-undo" type="button"><i class="ti ti-arrow-back"></i> Zrušiť zmenu</button> vrátite pôvodnú hodnotu.

![](textarea-done.png)

### Asistent so zápisovým nástrojom

Ak má textový asistent priradený [nástroj na zápis](../settings/README.md#karta---inštrukcie), môže napríklad vytvoriť stránku z označeného textu. Odpoveď sa zobrazí v okne asistenta a obsah poľa sa zachová. Pri zápise uvidíte názov nástroja, výsledok a podľa odpovede aj ID záznamu. Ak je výsledok neistý, pred ďalším spustením skontrolujte záznam v príslušnej tabuľke. Hlásenie **Nevykonali sa žiadne zmeny.** znamená, že asistent pri spracovaní požiadavky nevykonal zápis.

### Vstup od používateľa

Ak asistent vyžaduje dodatočné pokyny, po jeho zvolení sa najprv zobrazí formulár na zadanie vstupu namiesto okamžitého spustenia.

Asistenti, ktorí potrebujú vstup používateľa, majú pri názve ikonu <i class="ti ti-blockquote has-user-prompt"></i> na jednoduché rozlíšenie.

![](textarea-prompt.png)

Pole môže mať zástupný text (`placeholder`) s návodom ako správne zadať požiadavku. Ak je pole prázdne a 2x do neho kliknete (alebo stlačíte klávesu `TAB`), tak sa tento zástupný text prenesie ako editovateľný text do poľa. Môžete tak ľahko upraviť potrebné časti a použiť ho ako základ vašej požiadavky.

Po zadaní pokynov stlačte **Generovať**. Ďalší priebeh (načítanie, vloženie výsledku, možnosť vrátenia) je rovnaký ako pri asistentovi bez používateľského vstupu.

![](textarea-prompt-loading.png)

### Quill

Nakoľko aj pole typu `Quill` patrí medzi textové polia, AI asistenti preň fungujú rovnako ako pre klasické textové polia. Jediný rozdiel je v umiestnení ikony, ktorá nie je na konci poľa, ale v hlavičke medzi nástrojmi.

![](quill.png)

## Obrázkové polia

Asistent pri obrázkovom poli slúži na vygenerovanie alebo úpravu obrázka. Spúšťa sa cez tlačidlo <button class="btn btn-outline-secondary btn-ai" type="button"><i class="ti ti-sparkles"></i></button> na konci poľa.

![](image-focus.png)

Po kliknutí sa otvorí okno so všetkými dostupnými asistentmi pre dané pole. Sú prehľadne rozdelení do skupín (napr. **Generovanie**, **Úprava**). Pri každom je názov, ikona a poskytovateľ.

![](image-assistants.png)

Kliknutím na asistenta sa spustí jeho vykonanie. Ak si vyberiete asistenta, ktorý má upraviť už existujúci obrázok (napr. **Odstrániť pozadie**), ale obrázkové pole nemá nastavený žiadny obrázok, vráti sa chybová hláška.

![](image-error-1.png)

Ak pole obsahuje obrázok, spustí sa spracovanie a zobrazí sa indikácia priebehu.

![](image-loading.png)

Po dokončení sa zobrazí potvrdenie, informácia o spotrebe tokenov a náhľad výsledku. Pomocou tlačidla <a target="_blank" class="zoom-in"><i class="ti ti-zoom-in"></i></a> si môžete obrázok otvoriť v plnej veľkosti na novej karte.

Po výbere obrázka skontrolujte **Názov obrázka** a **Umiestnenie**. Pri úprave vlastného obrázka sa polia predvyplnia podľa pôvodného súboru. V strome môžete vybrať iný priečinok, do ktorého máte právo zapisovať. Ukladať môžete do `/images`, `/files`, `/shared` a ich podpriečinkov.

Na uloženie stlačte **Uložiť obrázok**.

![](image-done.png)

WebJET v cieľovom priečinku skontroluje zadaný aj navrhnutý názov v tvare, v akom by ho uložil. Pri porovnaní vynechá príponu a nerozlišuje veľké a malé písmená. Napríklad pri existujúcom súbore `Foto.jpg` si názov `foto.png` vyžiada potvrdenie. Pri konflikte máte tieto možnosti.

- **Prepísať súbor** uloží obrázok pod zadaným názvom.
- **Premenovať súbor na** uloží obrázok pod navrhnutým názvom. Táto možnosť sa zobrazí, ak je navrhnutý názov voľný.
- **Zrušiť** vás vráti k výberu. Môžete zmeniť obrázok, názov aj priečinok a znova kliknúť na **Uložiť obrázok**.

Ak kontrola názvu zlyhá, zostanete pri výbere obrázka a zobrazí sa chyba. Po úspešnom uložení sa do poľa vloží cesta k uloženému obrázku.

![](image-name-select.png)

### Vstup od používateľa

Ak asistent vyžaduje dodatočné pokyny, zobrazí sa formulár. Doplňujúce polia sa určujú podľa možností konkrétneho **poskytovateľa, modelu a operácie**, preto sa môžu meniť. Zobraziť sa môžu napríklad:

- **Počet obrázkov**,
- **Rozmer**,
- **Kvalita**,
- **Pomer strán**.

CMS zobrazí iba polia a hodnoty, ktoré vybraný model podporuje. Ak model pre danú operáciu nepublikuje žiadne doplnkové možnosti, formulár bude obsahovať iba používateľský pokyn.

Asistenti, ktorí potrebujú vstup používateľa, majú pri názve ikonu <i class="ti ti-blockquote has-user-prompt"></i>.

![](image-prompt.png)

Ak vybraný model podporuje pole **Počet obrázkov**, môže v jednej požiadavke vygenerovať viac výsledkov. Na príklade nižšie bolo nastavené číslo 3.

Vybrať a uložiť môžete len jeden výsledok – zvolíte ho kliknutím. Všetky náhľady je možné otvoriť cez <a target="_blank" class="zoom-in"><i class="ti ti-zoom-in"></i></a>.

![](image-select.png)

### Problémy s obsahom

Poskytovateľ môže odmietnuť požiadavku, ak pokyny obsahujú chránenú alebo citlivú entitu (známa osoba, postava, licencovaná značka a pod.). Konkrétne pravidlá sa líšia podľa **poskytovateľa**. V takom prípade sa môže vrátiť chybová hláška `PROHIBITED_CONTENT`.

![](image-error-2.png)

## Editor webových stránok

Asistenti fungujú aj v editore webových stránok a slúžia na vygenerovanie nového obsahu alebo úpravu existujúceho obsahu stránky. Spúšťajú sa cez ikonu <button class="btn-ai" type="button"><i class="ti ti-sparkles"></i></button> umiestnenú v paneli nástrojov webového editora.

![](ckeditor.png)

Po kliknutí sa otvorí okno so všetkými dostupnými asistentmi pre dané pole. Sú prehľadne rozdelení do skupín (napr. **Generovanie**, **Copywriting**, **Vylepšenie**). Pri každom je názov, ikona a poskytovateľ.

![](ckeditor-assistants.png)

Kliknutím na asistenta sa spustí jeho vykonanie. Ak má povolené postupné načítavanie, výsledok sa bude zobrazovať po častiach; inak sa zobrazí až po dokončení. Ak sa bude obsah načítavať po častiach, môže to vzbudiť dojem, že štruktúra stránky sa pokazila, ale všetko sa vráti do normálu, keď sa načíta celý obsah.

![](ckeditor-loading.png)

Po úspešnom dokončení sa výsledný obsah automaticky vloží do stránky. V okne sa zobrazí potvrdenie a informácia o spotrebe tokenov. Ak výsledok nevyhovuje, pomocou tlačidla <button class="btn btn-outline-secondary btn-ai-undo" type="button"><i class="ti ti-arrow-back"></i> Zrušiť zmenu</button> vrátite pôvodnú hodnotu.

V tomto prípade je asistent nastavený tak (a to aj odporúčame pri úprave obsahu stránky), aby v okne ešte opísal všetky zmeny, ktoré vykonal na obsahu stránky, čím ponúka spätnú väzbu, čo bolo potrebné upraviť.

![](ckeditor-done.png)

### Iba časť textu

Nemusíte upravovať celý obsah stránky. Asistent pracujúci s `CKEditor` podporuje aj úpravy iba vybranej časti. Ak označíte iba časť obsahu a následne zavoláte asistenta, upraví iba danú vybranú časť.

![](ckeditor-text-selection.png)

## PageBuilder

Asistenti fungujú aj v `PageBuilder` a slúžia na vygenerovanie nového obsahu alebo úpravu existujúceho obsahu stránky vloženého v `PageBuilder`. Spúšťajú sa cez ikonu <button class="btn-ai" type="button"><i class="ti ti-sparkles"></i></button> umiestnenú v paneli nástrojov.

![](page_builder.png)

Po kliknutí sa otvorí okno so všetkými dostupnými asistentmi pre dané pole. Sú prehľadne rozdelení do skupín (napr. **Generovanie**, **Copywriting**, **Vylepšenie**). Pri každom je názov, ikona a poskytovateľ.

![](page_builder-assistants.png)

Kliknutím na asistenta sa spustí jeho vykonanie. Pri bežnej úprave textu sa každý blok spracuje samostatne. Asistent so zápisovým nástrojom sa spustí raz pre celý výber alebo obsah zdrojového poľa. Okno bude postupne aktualizovať stav, koľko blokov z celkového počtu už bolo spracovaných.

![](page_builder-loading.png)

Po úspešnom dokončení sa výsledný obsah automaticky vloží do stránky. V okne sa zobrazí potvrdenie a informácia o spotrebe tokenov. Ak výsledok nevyhovuje, pomocou tlačidla <button class="btn btn-outline-secondary btn-ai-undo" type="button"><i class="ti ti-arrow-back"></i> Zrušiť zmenu</button> vrátite pôvodnú hodnotu.

V tomto prípade je asistent nastavený tak (a to aj odporúčame pri úprave obsahu stránky), aby v okne ešte opísal všetky zmeny, ktoré vykonal na obsahu stránky, čím ponúka spätnú väzbu, čo bolo potrebné upraviť.

![](page_builder-done.png)

### Iba časť textu

Nemusíte upravovať celý obsah stránky. Asistent pracujúci s `PageBuilder` podporuje aj úpravy iba vybranej časti. Ak označíte iba časť obsahu a následne zavoláte asistenta, upraví iba danú vybranú časť.

![](page_builder-selection.png)

## Režim čet

V PageBuilderi môžete z podkladov vytvoriť stránku a potom ju upravovať v tom istom rozhovore. Ak chcete rozhovor neskôr otvoriť z histórie, novú stránku najprv uložte a znova otvorte v editore. Pri novej, ešte neuloženej stránke je čet dočasný (neuloží sa do histórie). Odporúčame vám teda novú stránku najskôr uložiť až potom upravovať jej text pre zachovanie histórie.

V paneli nástrojov kliknite na ikonu AI a vyberte asistenta **Webový dizajnér (PageBuilder)**. Ikonou plus **Nahrať súbor** priložte podklad. Môže to byť PDF s textovou vrstvou, dokument Word (DOCX) alebo prezentácia PowerPoint (PPTX). Do správy napíšte napríklad „Podľa PDF vytvor stránku kaderníckeho salónu s úvodným blokom, službami a otváracími hodinami.“ Odošlite správu.

![Zadanie pre webového dizajnéra s priloženým PDF salónu](pb-chat-prompt.png)

Po odoslaní správy asistent pripraví HTML bloky. Keď odpoveď dokončí, na karte **Návrh obsahu** sa automaticky otvorí **Náhľad**. Ikonami **Desktop**, **Tablet** a **Mobil** si skontrolujte, ako sa bloky zobrazia na rôznych obrazovkách. Tlačidlom **Maximalizovať okno** zväčšíte náhľad na celú plochu četu. Klávesom **Esc** sa vrátite k odpovedi.

![Návrh stránky salónu s prepínačmi zariadení a tlačidlami na vloženie blokov](pb-chat-preview.png)

Keď vám návrh celej stránky vyhovuje, kliknite pod odpoveďou na **Nahradiť obsah**. Ak požiadate o pridanie sekcie na koniec stránky alebo polohu neuvediete, Website Builder vráti iba nové bloky. Tlačidlom **Pridať** ich pripojíte na koniec. Pri zadaní „Vlož sekciu s cenníkom pred kontakt“ obsahuje návrh aj pôvodné sekcie vrátane rozpracovaných zmien. Skontrolujte ich poradie v náhľade a kliknite na **Nahradiť obsah**. Asistent pod návrhom uvedie, ktoré tlačidlo máte použiť.

Tlačidlom **Minimalizovať čet** (mínus vpravo hore) minimalizujete okno četu do malej ikony vpravo dole a môžete pokračovať v práci priamo v stránke.

![Stránka salónu vytvorená z PDF a ikona minimalizovaného četu](pb-chat-success.png)

Kliknutím na ikonu AI v pravom dolnom rohu obnovíte ten istý čet. Prílohu už nemusíte posielať znova. Napíšte napríklad „Zmeň hlavný nadpis na Super Barber Bernolákovo a pridaj blok s tipmi na starostlivosť o vlasy. Vráť celú upravenú stránku.“

![Pokračovanie v čete s požiadavkou na úpravu stránky](pb-chat-edit.png)

Pod novou odpoveďou kliknite na **Nahradiť obsah** a skontrolujte výsledok v PageBuilderi. Ak ste obsah medzitým ručne neupravili, posledný krok môžete vrátiť tlačidlom **Zrušiť vloženie**. Hotovú stránku uložte v editore.

![Upravená stránka s novým nadpisom po druhej správe](pb-chat-edit-success.png)

Pri uloženej stránke a asistentovi OpenAI alebo Gemini s vypnutým dočasným četom nájdete správy aj prílohy cez **História četov** pri tom istom poli stránky. Rozhovor môžete otvoriť aj po zatvorení a opätovnom otvorení editora. Keď ho už nepotrebujete, kliknite pri jeho názve na ikonu koša a potvrďte vymazanie.

Rovnaký režim podporujú aj textové polia a editor stránky podľa nastavenia asistenta. Prácu s výberom textu, prílohami a históriou opisuje kapitola [Čet pri poli a v editore stránky](../chat/README.md#čet-pri-poli-a-v-editore-stránky).

## Obrázky v stránke

AI asistenta môžete využiť aj pri vkladaní obrázkov do webovej stránky. Tlačidlo asistenta sa nachádza v pravom dolnom rohu na konci poľa s adresou obrázka.

![](page-image.png)

Po kliknutí sa otvorí okno so všetkými dostupnými asistentmi, s ktorými sa pracuje rovnako, ako je to opísané v časti [Obrázkové polia](./README.md#obrázkové-polia)

![](page-image-assistants.png)

## Prázdne pole

Pri prázdnom poli môžete otvoriť **Čet** alebo spustiť textového asistenta, ktorému podklady poskytne vaša požiadavka, priradená zručnosť alebo dostupný nástroj. Asistenti, ktorí potrebujú existujúci obsah, sa zobrazia až po jeho doplnení. Napríklad asistent na preklad potrebuje text a asistent na úpravu obrázka potrebuje obrázok.

Nie vždy sa ale používa rovnaké pole pre vstupnú hodnotu. Napríklad v editácii webovej stránky je asistent na generovanie Názvu webovej stránky z jej textu. Ak text web stránky je zatiaľ prázdny nemusí sa táto možnosť zobraziť.

![Upozornenie pri prázdnom poli s názvom skupiny](no-assistants-available.png)

*Ak všetci asistenti pre toto pole potrebujú vstupný text, WebJET zobrazí toto upozornenie. Po zadaní textu znova otvorte ponuku asistentov.*
