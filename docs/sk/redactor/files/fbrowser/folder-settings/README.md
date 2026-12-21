# Nastavenie priečinka

Nastavenie priečinka zobrazíte kliknutím pravým tlačidlom na priečinok a voľbou Nastavenie priečinka. Okno obsahuje nasledovné karty:

- Základné
- Indexovanie (**Upozornenie:** zobrazená iba za špeciálnych okolnosti)
- Použitie
- Nepoužívané súbory

## Základné

Karta **Základné** poskytuje základné informácie o priečinku ako aj možnosť obmedziť prístupové práva pomocou Skupiny používateľov.

Možnosťou **Indexovať súbory pre vyhľadávanie** povoľujete indexovanie súborov daného priečinka. Na zmenu nastavenia aj na ručné spustenie indexovania potrebujete oprávnenie **Indexovanie súborov**. Ak ho nemáte, pri prvom uložení vlastností sa do priečinka skopíruje nastavenie indexovania z najbližšieho nadradeného priečinka s uloženými vlastnosťami. Ak také nastavenie chýba, indexovanie zostane vypnuté. Neskoršia zmena nadradeného priečinka už uloženú hodnotu neovplyvní.

![](folder_settings_basic.png)

## Indexovanie

Karta **Indexovanie** sa zobrazí IBA ak URL adresa daného priečinka začína hodnotou `/files`. Slúži k akcií indexovania súborov. Indexovanie sa vykoná IBA  ak je povolené v karte [Základné](#základné).

![](folder_settings_index.png)

Po stlačení tlačidla "Indexuj" sa spustí indexovanie, ktoré môže trvať niekoľko minút. Podpriečinky, do ktorých nemáte právo zápisu, sa preskočia.

Indexovanie nie je povolené, alebo sa nenašli súbory k indexovaniu |  Indexovanie je povolené a našli sa súbory k indexovaniu
:-----------------------------------------------------------------:|:-----------------------------------------------------------------:
![](folder_settings_index_empty.png)                               |  ![](folder_settings_index_not-empty.png)

## Použitie

Karta **Použitie** zobrazuje použitie priečinka vo forme vnorenej datatabuľky. Každý záznam predstavuje web stránku. Datatabuľka obsahuje stĺpce:

- Názov, web stránky
- URL adresa, web stránky

Obe hodnoty sú súčasne linky smerujúce na rozdielne lokácie.

**Názov** web stránky je linka na [Zoznam web stránok](../../../../redactor/webpages/README.md), kde sa daná web stránka vyhľadá a automatický otvorí editor.

![](folder_link_A.png)

**URL adresa** web stránky je linka priamo na danú web stránku.

![](folder_link_B.png)

## Nepoužívané súbory

Na karte **Nepoužívané súbory** nájdete súbory, na ktoré WebJET v [kontrolovanom obsahu](#Čo-sa-kontroluje) nenašiel odkaz. Pred zmazaním si môžete každý súbor prezrieť.

!> Karta je dostupná iba používateľovi s právom na správu súborov, ktorý má zároveň právo zapisovať do zvoleného priečinka. Ostatným používateľom sa karta nezobrazí.

![Karta Nepoužívané súbory pred spustením kontroly s vypnutou voľbou Zahrnúť podpriečinky](folder_settings_unused_files.png)

### Spustenie kontroly

Nová kontrola sa **nespustí automaticky** – vždy ju musíte spustiť ručne. Ak je však pre aktuálneho administrátora, doménu a priečinok dostupná posledná kontrola, po otvorení karty sa automaticky obnoví jej stav, nastavenie prepínača **Zahrnúť podpriečinky** a výsledok. Ak kontrola ešte prebieha, obnoví sa aj sledovanie jej stavu. Postup spustenia novej kontroly:

1. V prípade potreby povoľte prepínač **Zahrnúť podpriečinky**. Predvolene je vypnutý, takže sa kontrolujú iba súbory priamo v zvolenom priečinku. Po zapnutí sa kontrolujú aj všetky jeho podpriečinky.
2. Spustite kontrolu tlačidlom <button class="btn btn-sm btn-warning" type="button"><span><i class="ti ti-line-scan"></i></span></button> **Spustiť kontrolu**.
3. Počkajte na dokončenie. Kontrola prebieha na pozadí, okno priečinka zostáva použiteľné a jeho stav sa priebežne aktualizuje.

Stav kontroly sa zobrazuje v informačnom pruhu nad tabuľkou:

Stav | Význam
:----|:------
Kontrola zatiaľ nebola spustená. | Východiskový stav pred prvým spustením.
Kontrolujú sa nepoužívané súbory... | Kontrola práve prebieha.
Počet nájdených nepoužívaných súborov: N | Kontrola skončila a našla N súborov.
Nenašli sa žiadne nepoužívané súbory. | WebJET nenašiel žiadny súbor na zmazanie.
Kontrolu nepoužívaných súborov sa nepodarilo dokončiť. | Ak zlyhá čítanie databázy alebo súboru, WebJET neponúkne čiastočný výsledok. Spustite kontrolu znova.

### Výsledok a mazanie

Výsledok sa zobrazí v tabuľke, ktorá obsahuje tieto stĺpce:

- **Názov súboru** – kliknutím naň otvoríte náhľad súboru
- **URL adresa** – úplná virtuálna cesta k súboru
- **Dátum** – dátum poslednej zmeny súboru
- **Veľkosť**

![Tri nepoužívané súbory nájdené po zahrnutí podpriečinkov](folder_settings_unused_files_result.png)

Súbory z výsledku odstránite dvoma spôsobmi:

- Označené súbory zmažete tlačidlom <button class="btn btn-sm buttons-selected btn-danger" type="button"><span><i class="ti ti-trash"></i></span></button> **Zmazať označené**.
- Celý zobrazený výsledok naraz zmažete tlačidlom <button class="btn btn-sm btn-danger" type="button"><span><i class="ti ti-recycle"></i></span></button> **Zmazať všetky**.

!> Mazanie je nevratné. Pred potvrdením si preto skontrolujte, či skutočne ide o súbory, ktoré už nepotrebujete. Prečítajte si aj časť [Obmedzenia](#obmedzenia), pretože použitie z niektorých zdrojov systém nemusí rozpoznať.

?> Každý administrátor spúšťa vlastnú kontrolu s vlastným výsledkom. Výsledky sa medzi administrátormi ani doménami nezdieľajú a môže ich načítať iba používateľ, ktorý kontrolu spustil. Dokončený výsledok je uložený v aplikačnej pamäti 30 minút a pri opätovnom otvorení rovnakého priečinka sa automaticky načíta. Po uplynutí tohto času je potrebné kontrolu spustiť znova. Súbory, ktoré medzičasom prestali existovať, sa pri opätovnom načítaní výsledku nezobrazia.

### Čo sa kontroluje

Voľba **Zahrnúť podpriečinky** určuje, ktoré súbory sa môžu objaviť vo výsledku. Odkazy na ne hľadá WebJET aj mimo zvoleného priečinka.

- **Webové stránky** – vrátane stránok v Koši, najnovších konceptov a verzií čakajúcich na schválenie alebo publikovanie. Kontrolujú sa aj externé odkazy stránok, priradené médiá, atribúty a voliteľné polia.
- **Vložený obsah** – adresa dokumentu v aplikácii [Vloženie dokumentu](../../../apps/app-docsembed/README.md), odkazy v aplikácii [Vloženie HTML kódu](../../../apps/app-htmlembed/README.md) a obrázky či odkazy v položkách aplikácií ako **Slider**, **Carousel Slider** a **Odporúčania**.
- **Ďalšie aplikácie** – galérie vrátane popisov fotografií a albumov, bannery, dotazníky, ankety, kalendár, diskusné fórum, tipy dňa, otázky a odpovede, slovník, viackrokové formuláre a rezervačné objekty.
- **Voliteľné polia** – napríklad pri používateľoch, udalostiach v kalendári, otázkach a odpovediach, dokumentoch v archíve, objednávkach, značkách (perex skupinách) a číselníkoch.
- **Šablóny a súbory** – nastavenia šablón, šablóny noviniek, vložené skripty, HTML kód v hlavičkách priečinkov a štýly CSS priradené k šablónam. WebJET prehľadá aj vybrané typy textových súborov v šablónach, komponentoch aktuálnej inštalácie a v priečinkoch `/files` a `/images`.

Ak galéria zobrazuje obrázky z celého priečinka, stačí odkaz na priečinok. WebJET tieto obrázky neponúkne na zmazanie, aj keď ich názvy v texte stránky nenájde.

**Systémové a skryté cesty** sa vo výsledku nezobrazujú.

- `/WEB-INF`, `/META-INF`, `/admin`, `/wjerrorpages`,
- priečinok `/components` (okrem priečinka komponentov aktuálnej inštalácie),
- skryté súbory a priečinky (cesta obsahuje `/.`) a cesty obsahujúce `CVS`.

### Súbežná práca viacerých administrátorov

S kartou môže naraz pracovať viacero administrátorov. Aby sa nestalo, že sa súbor kontroluje presne v okamihu, keď ho iný administrátor maže, systém dodržiava jednoduché pravidlá:

- **Kontroly sa navzájom nikdy neblokujú.** Rovnaký priečinok môže súčasne kontrolovať viacero administrátorov a každý dostane vlastný výsledok.
- **Mazanie sa uzamkne k priečinku.** Kým v priečinku prebieha mazanie, iná kontrola alebo mazanie toho istého priečinka sa nespustí.
- **Konfliktná akcia sa nezaradí do fronty.** Ak je akcia zablokovaná, systém ju rovno odmietne (nečaká sa na uvoľnenie). Po dokončení prebiehajúcej operácie ju jednoducho spustite znova.

Nasledujúca tabuľka ukazuje, čo je povolené a čo je dočasne zablokované:

Súbežné operácie | Správanie
:-----------------|:---------
Dve kontroly rovnakého priečinka | ✅ Povolené – každý administrátor dostane vlastný výsledok.
Kontrola a mazanie v rovnakom priečinku | ⛔ Druhá operácia je zablokovaná.
Kontrola *so* podpriečinkami + mazanie v jeho podpriečinku | ⛔ Druhá operácia je zablokovaná.
Kontrola *bez* podpriečinkov + mazanie v jeho podpriečinku | ✅ Povolené – kontrola sa podpriečinka netýka.
Kontrola podpriečinka + mazanie v rodičovskom priečinku | ✅ Povolené.
Dve mazania v rovnakom priečinku | ⛔ Druhá operácia je zablokovaná.
Mazania v rôznych priečinkoch (napr. rodič a podpriečinok) | ✅ Povolené – uzamyká sa vždy konkrétny priečinok.

?> Ak jedna požiadavka maže súbory z viacerých priečinkov, systém najprv skontroluje a rezervuje všetky dotknuté priečinky. Pri konflikte odmietne celú požiadavku ešte pred odstránením prvého súboru.

### Obmedzenia

Pred spustením kontroly a mazania je dobré poznať tieto obmedzenia:

- **Kontrola môže chvíľu trvať.** Pri veľkom počte súborov alebo webových stránok môže trvať aj niekoľko minút. Naraz bežia najviac dve kontroly, ďalšie čakajú v poradí. Aj čakajúca kontrola dočasne blokuje mazanie v priečinkoch, ktoré pokrýva.
- **Niektoré odkazy môže kontrola prehliadnuť.** Pred zmazaním overte najmä odkazy z externých systémov, cesty zostavené vlastným kódom a odkazy uložené iba v starších verziách stránok.
- **Mazanie na tejto karte vychádza z poslednej kontroly.** WebJET znova neoveruje použitie, veľkosť ani dátum zmeny súboru. Ak medzitým niekto upravil súbor alebo naň pridal odkaz, spustite kontrolu znova. Pri [zmazaní súborov spolu so stránkou](../../../webpages/README.md#zmazanie-súborov-stránky) WebJET pred zmazaním použitie overí znova.
- **Pred každým mazaním prebehne bezpečnostná kontrola.** Systém overí cestu súboru, jeho typ a vaše právo na zápis. Súbor, ktorý medzičasom prestal existovať, sa považuje za bezpečne odstránený; súbor, ktorý sa nepodarí odstrániť, zostane vo výsledku.
- **Koordinácia platí len v rámci jedného servera.** Pri prevádzke na viacerých serveroch (uzloch) sa operácie spustené na rôznych serveroch navzájom neblokujú.
