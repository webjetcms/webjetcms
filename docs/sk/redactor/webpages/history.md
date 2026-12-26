# História

V karte História sa zobrazujú publikované historické verzie web stránky a **aktuálne rozpracované (ešte nepublikované) verzie**. Pri publikovaní rozpracovanej verzie sa z histórie zmažú dočasné/pracovné verzie stránky a v histórii sa ponechá publikovaná verzia.

V stĺpci **Bude publikované** vidíte termín publikovania naplánovanej verzie. Ak chcete publikovanie zrušiť, zmažte túto verziu. Bez oprávnenia na čistenie databázy môžete zmazať len verzie plánované na publikovanie v budúcnosti.

Ak naplánujete inú verziu stránky na rovnaký termín, WebJET zruší pôvodný plán a jeho dátum v stĺpci **Bude publikované** preškrtne. Pri bežnom plánovaní môžete pri úprave naplánovanej verzie zvoliť **Uložiť pracovnú verziu**. Pôvodný plán zostane v platnosti. Pracovná verzia si zachová dátum začiatku, ale automaticky sa nezverejní.

Pri [plánovanom publikovaní s chránenými súbormi](planned-publishing.md) je voľba **Uložiť pracovnú verziu** počas úpravy plánu nedostupná. Ak chcete vytvoriť samostatnú pracovnú verziu, otvorte aktuálnu stránku zo zoznamu stránok. Pôvodný plán zostane v platnosti.

S oprávnením **Čistenie databázy** môžete priamo v Histórii zmazať aj staršie publikované, pracovné alebo zrušené plánované verzie. Musíte mať aj právo upravovať danú stránku. **Aktuálne publikovanú verziu a verzie čakajúce na schválenie nemožno zmazať.**

Staršie verzie môžete vyhľadať filtrom v stĺpci **Dátum** a označiť ich jednotlivo alebo hromadne. Tlačidlo **Zmazať** sa aktivuje, len ak možno odstrániť všetky označené riadky. Po potvrdení sa verzie trvalo odstránia a nebude ich možné obnoviť ani porovnať. Zmazanie sa zaznamená do auditu; obsah aktuálnej stránky sa nemení.

Stránky, ktoré majú nastavenú možnosť **Odverejniť stránku po tomto dátume** zobrazujú dátum v stĺpci **Bude vypnuté**. V danom čase sa vypne verejné zobrazovanie web stránky (stránka nebude pre verejnosť dostupná). Ak potrebujete vypnutie stránky zrušiť je potrebné upraviť danú verziu a plánované vypnutie zrušiť jej znova uložením.

Tučným písmom je zvýraznená aktuálne zverejnená verzia stránky.

Stĺpce dátum začiatku a dátum konca zobrazujú nastavené údaje v karte Perex v editore stránok.

V prípade schvaľovania/zamietnutia stránky sa zobrazuje aj meno používateľa, ktorý danú verziu schválil, alebo zamietol.

![](history.png)

Zvolením riadku a kliknutím na ikonu je možné vykonať akcie:

- <button type="button" class="editor-button editor-button--action editor-button--edit" disabled aria-label="Editovať stránku"><i class="ti ti-pencil" aria-hidden="true"></i></button> - Editovať stránku - zvolená verzia sa načíta z histórie do editora. Umožňuje Vám nanovo publikovať staršiu verziu stránky.
- <button type="button" class="editor-button editor-button--action editor-button--delete" disabled aria-label="Zmazať"><i class="ti ti-trash" aria-hidden="true"></i></button> - Zmazať - odstráni označené verzie z histórie podľa vyššie uvedených oprávnení. Zmazaním budúcej naplánovanej verzie zrušíte jej publikovanie.
- <button type="button" class="editor-button editor-button--action" disabled aria-label="Zobraziť stránku"><i class="ti ti-eye" aria-hidden="true"></i></button> - Zobraziť stránku - zobrazí zvolenú web stránku z histórie. Upozorňujeme, že v histórii sa ukladá text stránky, ak dôjde k zmene šablóny (napr. v pätičke stránky) toto nebude reflektované pri zobrazení.
- <button type="button" class="editor-button editor-button--action" disabled aria-label="Porovnať stránku"><i class="ti ti-git-compare" aria-hidden="true"></i></button> - Porovnať stránku - zobrazí sa vám nové okno, ktoré je rozdelené na dve časti s obsahom aktuálnej a novej verzie stránky. Obe časti sú vzájomne synchronizované, takže sa vám pri prezeraní obsahu pohybujú súčasne. V okne porovnania máte tiež možnosť zvýrazniť zmeny uloženej verzie z histórie voči aktuálnej publikovanej verzii web stránky. Táto operácia sa vykoná po kliknutí na odkaz "Zvýrazniť rozdiely" v hornej časti okna.
