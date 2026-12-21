# Nástroje

Na stránke **AI nástroje → Nástroje** vidíte REST operácie, ku ktorým máte prístup. Zoznam môžete filtrovať napríklad podľa názvu nástroja alebo HTTP metódy. Slúži na prezeranie dostupných operácií; otvorenie detailu nástroj nespustí a v tomto zozname sa nástroje nevytvárajú ani neupravujú.

![Katalóg nástrojov s názvami, HTTP metódami a REST cestami](tools-datatable.png)

1. Vyhľadajte nástroj, napríklad `webpages_add`, a kliknite na jeho názov.
2. Na karte **Základné** skontrolujte opis, HTTP metódu a REST cestu.
3. Na karte **Vstupné argumenty** si pozrite povinné údaje a príklad volania.
4. Na karte **Očakávaná odpoveď** overte, aké údaje nástroj vráti.
5. Ak ho má asistent používať, vložte odkaz na nástroj alebo jeho skupinu do [inštrukcií asistenta](../settings/README.md#karta---inštrukcie), prípadne do priradenej [zručnosti](../skills/README.md). Viditeľnosť v katalógu sama osebe nástroj asistentovi nepriraďuje.

![Základné informácie o nástroji na vytvorenie stránky](tool-detail.png)

![Príklad argumentov nástroja webpages_add s názvom stránky a cieľovým priečinkom](tool-input-example.png)

Na karte **Vstupné argumenty** zoznam **Povinné argumenty** uvádza aj povinné vnorené polia. Pri nástroji `webpages_edit` medzi nimi nájdete aj `body.editorFields.groupDetails.groupId`.

Pri výpise stránok cez `webpages_get_all` a vyhľadávaní cez `webpages_find_by_columns` dostane asistent pre každú stránku jej ID, ID priečinka, titulok, virtuálnu cestu a informáciu o dostupnosti. Ak potrebuje perex, HTML obsah alebo nastavenia editora, načíta detail stránky cez `webpages_get_one`.

Ak môžete upravovať stránky v priečinku `/Web/Novinky`, ale priečinok `/Web` v strome iba vidíte, asistent ich nájde aj pri výpise z `/Web`. Nástroj `webpages_get_all` s parametrom `recursive=true` zahrnie z podpriečinkov iba stránky, ku ktorým máte prístup.

Pri výpise priečinkov cez `groups_get_all` dostane asistent názov a celú cestu priečinka spolu s ID priečinka, nadradeného priečinka, hlavnej stránky a šablóny. Pred úpravou načíta úplné nastavenia priečinka cez `groups_get_one`.

Pri [plánovaní zmeny priečinka](../../webpages/group.md#karta-publikovanie) asistent nastaví `editorFields.publishPlan=true` a do `editorFields.publishDate` zadá budúci termín v milisekundách od začiatku unixovej epochy alebo vo formáte ISO 8601. Ak termín chýba, už uplynul alebo ide o vytvorenie či duplikovanie priečinka, WebJET požiadavku odmietne (HTTP 400). Pri hromadnej úprave cez `groups_handle_editor` skontroluje plány všetkých riadkov pred prvým zápisom.

Ak WebJET pri vytvorení priečinka automaticky vytvorí aj hlavnú stránku, nástroj `groups_add` vráti jej ID v poliach `defaultDocId` aj `editorFields.defaultDocDetails.docId`. Asistent tak môže upraviť vytvorenú stránku bez pridávania ďalšej. ID stránky dostane aj vtedy, keď priečinok čaká na schválenie.

Asistent upravuje každú stránku samostatne cez `webpages_edit`. Pri každej úprave musí uviesť dostupnosť stránky (`body.available`) a požiadavku na publikovanie (`body.editorFields.requestPublish`). Ak vynechá zoznam prístupových alebo e-mailových skupín, WebJET zachová príslušný zoznam z upravovanej verzie. Prázdne pole `[]` zruší všetky priradenia v danom zozname.

Pri plánovaní publikovania asistent nastaví `body.editorFields.requestPublish=true` a `body.editorFields.publishAfterStart=true`. Nový termín zadá do `body.publishStart` v milisekundách od začiatku unixovej epochy. Ak termín vynechá, WebJET použije termín z upravovanej verzie. Ak termín chýba alebo nie je v budúcnosti, WebJET úpravu odmietne (HTTP 400) a stránku nezmení.

Po uložení asistent dostane stav upravenej verzie. Ak stránka čaká na schválenie, dostane aj oznam s menami schvaľovateľov. Aj pri nastavenom dátume publikovania sa táto verzia môže zverejniť až po schválení.

Pri vypnutej histórii asistent uloží bežnú úpravu existujúcej stránky priamo (`requestPublish=true`) bez ďalšieho potvrdenia a zachová jej dostupnosť. Ak výslovne žiadate pracovnú verziu alebo si neželáte zmenu publikovať, asistent vám vysvetlí obmedzenie a počká na váš súhlas s priamym uložením. WebJET v tomto režime odmietne uloženie pracovnej verzie (`requestPublish=false`) s chybou HTTP 400.

Pri [plánovanom publikovaní s chránenými súbormi](../../webpages/planned-publishing.md) WebJET odmietne uložiť naplánovanú zmenu ako pracovnú verziu (HTTP 409). Pôvodný plán zostane v platnosti. Website Builder sa vás opýta, či má pripraviť samostatnú pracovnú verziu z aktuálnej stránky.

**AI môže stránky a priečinky iba presunúť do koša.** Ak je história vypnutá (`historyDisabled=true`), kôš je nedostupný alebo už v ňom položka je, WebJET zmazanie cez AI odmietne (HTTP 409). Trvalé zmazanie aj odstránenie prepojenej kópie zo zoznamu priečinkov vykonajte v administrácii.

Pred zmazaním má Website Builder skontrolovať náhľad cez `webpages_get_deletion_preview` alebo `groups_get_deletion_preview`. Náhľad uvádza iba zrkadlené položky mimo výberu. Ak vyberiete slovenskú aj anglickú verziu zrkadlenej stránky, už prvé zmazanie môže presunúť obe verzie do koša. Asistent má pred ďalším volaním overiť aktuálny stav a presunuté položky preskočiť.

Pri mazaní priečinka cez `groups_delete` alebo `groups_handle_editor` s akciou `remove` WebJET overí oprávnenia podľa aktuálneho umiestnenia priečinka. Asistent nemusí uvádzať ID nadradeného priečinka (`parentGroupId`).

Ak zmazanie vyžaduje schválenie, nástroje `webpages_delete` a `groups_delete` vrátia v poli `notify` oznam o žiadosti. Website Builder má vtedy uviesť, že zmazanie čaká na schválenie. Dovtedy môže stránka zostať verejne dostupná.

Pri [obnove z koša](../../webpages/recover.md) vrátia nástroje `webpages_action` (akcia `recoverDoc`) a `groups_action` (akcia `recoverGroup`) zoznam obnovených ID v poli `recoveredIds` a neúspešných ID v poli `failedIds`. Ak sa obnoví iba časť výberu alebo výsledok nemožno overiť, AI čet zastaví ďalšie zápisy v rámci tej istej požiadavky. Asistent môže stav položiek overiť čítaním.

Voľba **Príklad hodnoty** ukazuje vzor JSON údajov. Voľba **Schéma** zobrazuje rozbaľovaciu štruktúru s názvami polí, typmi, opismi a označením povinných polí. Objekt alebo zoznam rozbaľte, keď chcete vidieť jeho vnorené polia. Označenie povinnosti platí v rámci nadradeného objektu; ak je tento objekt voliteľný, nemusíte ho odoslať. Voľba **JSON** zobrazí úplnú pôvodnú schému vrátane definícií a odkazov. Rovnako môžete preskúmať štruktúru na karte **Očakávaná odpoveď**.

![Vstupná schéma s povinnými poľami body, title a groupId](tool-input-schema.png)

Pri `webpages_add` sú povinné `groupId` a `body.title`. Polia `data`, `navbar`, `tempId` a `publish` sú voliteľné. Cez `body.tempId` môžete vybrať šablónu dostupnú v cieľovom priečinku. Ak priečinok vynucuje svoju šablónu, WebJET použije túto šablónu. Bez požiadavky na publikovanie vytvorí pracovnú verziu. Odpoveď obsahuje identifikátory a stav uloženia.

![Schéma odpovede s ID stránky, ID verzie a stavom publikovania](tool-output-schema.png)

Nástroje skupiny **Konfigurácia** posielajú asistentovi hodnoty bežných aj vlastných premenných, napríklad `smtpPort`. Pri šifrovanej hodnote alebo názve, ktorý WebJET vyhodnotí ako citlivý, nástroj vynechá polia `value`, `displayValue` a `oldValue`. Názov kontroluje podľa častí slov, napríklad `pass`, `heslo`, `secret`, `key` alebo `token`. Pri otázke, či je nastavené `smtpPassword`, asistent dostane `redacted: true` a v poli `configured` zistí, či má heslo v bežiacej aplikácii neprázdnu hodnotu.

Reštart CMS cez administráciu aj cez nástroj `server_maintenance_restart` vyžaduje právo **Reštart servera** (`modRestart`). Nástroj môžete asistentovi priradiť samostatne alebo spolu so skupinou **Konfigurácia**.

Prepínač **Zoskupiť podľa REST kontroléra** zobrazí názov súboru každého kontroléra a počet jeho dostupných koncových bodov. Stĺpec **Prefix REST cesty** zobrazuje spoločnú časť ich ciest, napríklad `/admin/rest/settings/configuration` pre `ConfigurationController.java`. V stĺpci **Opis** si môžete prečítať, aké údaje kontrolér spravuje. Kliknutím na názov súboru otvoríte ponuku **Koncový bod**. Operáciu môžete vyhľadať podľa názvu nástroja, HTTP metódy alebo REST cesty. Výberom inej operácie v tom istom okne zmeníte náhľad.
