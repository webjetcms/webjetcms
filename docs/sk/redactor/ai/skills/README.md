# Zručnosti

Ak má viac asistentov používať rovnaký postup, vytvorte ho raz v **AI nástroje → Zručnosti**. Zmena uloženej zručnosti sa potom prejaví u všetkých asistentov v tej istej doméne, ktorí na ňu odkazujú.

Hotové zručnosti môžete [importovať alebo aktualizovať z GitHubu](../github/README.md).

![Zoznam zručností s tlačidlom na import z GitHubu](skills-datatable.png)

## Vytvorenie a priradenie zručnosti

1. V zozname **Zručnosti** kliknite na **Pridať**.
2. Na karte **Základné** zadajte jedinečný názov, napríklad `Tvorba pracovnej verzie`. Do poľa **Opis** napíšte, kedy má asistent zručnosť použiť. Máte k dispozícii 512 znakov. Príklad opisu je „Použite, keď chce redaktor pripraviť zmeny stránky bez ich zverejnenia.“
3. Na karte **Inštrukcie** opíšte, kedy má asistent postup použiť, čo si má vypýtať od používateľa a čo má vykonať. Nástroje vložte z panela **Odkazy na nástroje**.
4. Zručnosť uložte. V zozname **Asistenti** otvorte požadovaného asistenta a prejdite na kartu [Inštrukcie](../settings/README.md#karta---inštrukcie).
5. V paneli **Odkazy** vyberte kartu **Zručnosti**, vyhľadajte názov a kliknite na riadok. Do textu sa vloží napríklad `@skill(Tvorba pracovnej verzie)`.
6. Uložte asistenta a overte postup v [novom čete](../chat/README.md#volania-nástrojov).

V texte zručnosti môžete odkazovať na [nástroje](../tools/README.md) a skupiny. Ďalšie zručnosti priraďujte priamo asistentovi.

![Inštrukcie zručnosti s odkazmi na nástroj a skupinu operácií](skill-instructions.png)

Pri vytváraní alebo úprave zručnosti sa na karte **Inštrukcie** automaticky zobrazí panel **Odkazy na nástroje**. Kliknutím na ikonu bočného panela <i class="ti ti-layout-sidebar-right" aria-hidden="true"></i> vpravo nad inštrukciami ho môžete skryť a znova otvoriť. Kliknite do poľa **Vyhľadať skupinu** a vyberte skupinu zo zoznamu. Ak začnete písať jej názov, ponuka sa zúži na zodpovedajúce skupiny. Nástroje vybranej skupiny môžete filtrovať podľa HTTP metódy, napríklad na nástroje `GET` v skupine **Konfigurácia**. Vymazaním názvu skupiny zobrazíte nástroje zvolenej metódy zo všetkých skupín.

Kliknutím na riadok vložíte na miesto kurzora odkaz na nástroj, napríklad `@tool(configuration_get_autocomplete_detail)`. Tlačidlo **Vložiť skupinu** v hlavičke panela vloží odkaz na všetky nástroje vybranej skupiny, napríklad `@group(configuration)`, aj keď máte zapnutý filter metódy.

Pri kontrole jedinečnosti názvu v doméne, importe aj načítaní zručnosti WebJET nerozlišuje veľké a malé písmená. Odkazy `@skill(PageBuilder_1.0)` a `@skill(pagebuilder_1.0)` preto načítajú tú istú zručnosť. Ak zmeníte názov aj inak než veľkosťou písmen, upravte ho aj v odkazoch v inštrukciách asistentov.

Asistent dostane stručný zoznam priradených zručností s názvom, opisom a verziou. Ak opis chýba, v tomto zozname sa zobrazí prvých 160 znakov inštrukcií. Úplné inštrukcie si vyžiada až vtedy, keď ich potrebuje na splnenie požiadavky. Nástroj `ai_tools_load_skill` sa sprístupní automaticky; do inštrukcií stačí vložiť odkaz `@skill(...)`.

V pokračujúcom čete môže asistent použiť už načítanú zručnosť z kontextu rozhovoru. Po úprave inštrukcií sa zmení jej verzia v zozname a asistent má pred ďalším použitím načítať aktuálny text. Samostatná požiadavka bez histórie potrebuje zručnosť načítať znova. Nástroje, na ktoré zručnosť odkazuje, zostávajú dostupné podľa oprávnení používateľa.

Načítavanie podľa potreby šetrí tokeny pri požiadavkách, ktoré zručnosť nepoužijú. Aj už načítaný text v kontexte rozhovoru však môže vstupovať do spotreby tokenov poskytovateľa.

Ak má asistent vyhľadávať aj nepriradené zručnosti v aktuálnej doméne, pridajte mu nástroje `@tool(ai_skill_preview)` a `@tool(ai_skill_get_by_name)`. Používateľ musí mať oprávnenie na správu AI nástrojov. Prvý nástroj vráti názvy a opisy. Chýbajúci opis zostane prázdny. Druhý načíta uložené inštrukcie podľa názvu. Samotné načítanie zručnosti asistentovi nepridelí nástroje uvedené v jej texte.
