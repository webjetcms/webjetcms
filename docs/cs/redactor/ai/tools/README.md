# Nástroje

Na stránce **AI nástroje → Nástroje** vidíte REST operace, ke kterým máte přístup. Seznam můžete filtrovat například podle názvu nástroje nebo HTTP metody. Slouží k prohlížení dostupných operací; otevření detailu nástroj nespustí av tomto seznamu se nástroje nevytváří ani neupravují.

![Katalog nástrojů s názvy, HTTP metodami a REST cestami](tools-datatable.png)

1. Vyhledejte nástroj, například `webpages_add`, a klepněte na jeho název.
2. Na kartě **Základní** zkontrolujte popis, HTTP metodu a REST cestu.
3. Na kartě **Vstupní argumenty** si prohlédněte povinné údaje a příklad volání.
4. Na kartě **Očekávaná odpověď** ověřte, jaké údaje nástroj vrátí.
5. Pokud ho má asistent používat, vložte odkaz na nástroj nebo jeho skupinu do [instrukcí asistenta](../settings/README.md#karta---instrukce), případně do přiřazené [dovednosti](../skills/README.md). Viditelnost v katalogu sama o sobě nástroj asistentovi nepřiřazuje.

![Základní informace o nástroji pro vytvoření stránky](tool-detail.png)

![Příklad argumentů nástroje webpages_add s názvem stránky a cílovou složkou](tool-input-example.png)

Na kartě **Vstupní argumenty** seznam **Povinné argumenty** uvádí i povinná vnořená pole. U nástroje `webpages_edit` mezi nimi najdete i `body.editorFields.groupDetails.groupId`.

Při výpisu stránek přes `webpages_get_all` a vyhledávání přes `webpages_find_by_columns` obdrží asistent pro každou stránku její ID, ID složky, titulek, virtuální cestu a informaci o dostupnosti. Pokud potřebuje perex, HTML obsah nebo nastavení editoru, načte detail stránky přes `webpages_get_one`.

Pokud můžete upravovat stránky ve složce `/Web/Novinky`, ale složku `/Web` ve stromu pouze vidíte, asistent je najde i při výpisu z `/Web`. Nástroj `webpages_get_all` s parametrem `recursive=true` zahrne z podsložek pouze stránky, ke kterým máte přístup.

Při výpisu složek přes `groups_get_all` obdrží asistent název a celou cestu složky spolu s ID složky, nadřazené složky, hlavní stránky a šablony. Před úpravou načte úplná nastavení složky přes `groups_get_one`.

Při [plánování změny složky](../../webpages/group.md#karta-publikování) asistent nastaví `editorFields.publishPlan=true` a do `editorFields.publishDate` zadá příští termín v milisekundách od začátku unixové epochy nebo ve formátu ISO 8601. Pokud termín chybí, již uplynul nebo oddešel 400). Při hromadné úpravě přes `groups_handle_editor` zkontroluje plány všech řádků před prvním zápisem.

Pokud WebJET při vytvoření složky automaticky vytvoří i hlavní stránku, nástroj `groups_add` vrátí její ID v polích `defaultDocId` i `editorFields.defaultDocDetails.docId`. Asistent tak může upravit vytvořenou stránku bez přidávání další. ID stránky obdrží i tehdy, když složka čeká na schválení.

Asistent upravuje každou stránku samostatně přes `webpages_edit`. Při každé úpravě musí uvést dostupnost stránky (`body.available`) a požadavek na publikování (`body.editorFields.requestPublish`). Pokud vynechá seznam přístupových nebo e-mailových skupin, WebJET zachová příslušný seznam z upravované verze. Prázdné pole `[]` zruší všechna přiřazení v daném seznamu.

Při plánování publikování asistent nastaví `body.editorFields.requestPublish=true` a `body.editorFields.publishAfterStart=true`. Nový termín zadá do `body.publishStart` v milisekundách od začátku unixové epochy. Pokud termín vynechá, WebJET použije termín z upravované verze. Pokud termín chybí nebo není v budoucnosti, WebJET úpravu odmítne (HTTP 400) a stránku nezmění.

Po uložení asistent obdrží stav upravené verze. Pokud stránka čeká na schválení, obdrží také oznámení se jmény schvalovatelů. I při nastaveném datu publikování se tato verze může zveřejnit až po schválení.

Při vypnuté historii asistent uloží běžnou úpravu stávající stránky přímo (`requestPublish=true`) bez dalšího potvrzení a zachová její dostupnost. Pokud výslovně žádáte pracovní verzi nebo si nepřejete změnu publikovat, asistent vám vysvětlí omezení a počká na váš souhlas s přímým uložením. WebJET v tomto režimu odmítne uložení pracovní verze (`requestPublish=false`) s chybou HTTP 400.

Při [plánovaném publikování s chráněnými soubory](../../webpages/planned-publishing.md) WebJET odmítne uložit naplánovanou změnu jako pracovní verzi (HTTP 409). Původní plán zůstane v platnosti. Website Builder se vás zeptá, zda má připravit samostatnou pracovní verzi z aktuální stránky.

**AI může stránky a složky pouze přesunout do koše.** Pokud je historie vypnuta (`historyDisabled=true`), koš je nedostupný nebo již v něm položka je, WebJET smazání přes AI odmítne (HTTP 409). Trvalé smazání i odstranění propojené kopie ze seznamu složek proveďte v administraci.

Před smazáním má Website Builder zkontrolovat náhled přes `webpages_get_deletion_preview` nebo `groups_get_deletion_preview`. Náhled uvádí pouze zrcadlené položky mimo výběr. Pokud vyberete českou i anglickou verzi zrcadlené stránky, již první smazání může přesunout obě verze do koše. Asistent má před dalším voláním ověřit aktuální stav a přesunuté položky přeskočit.

Při mazání složky přes `groups_delete` nebo `groups_handle_editor` s akcí `remove` WebJET ověří oprávnění podle aktuálního umístění složky. Asistent nemusí uvádět ID nadřazené složky (`parentGroupId`).

Pokud smazání vyžaduje schválení, nástroje `webpages_delete` a `groups_delete` vrátí v poli `notify` oznámení o žádosti. Website Builder má tehdy uvést, že smazání čeká na schválení. Do té doby může stránka zůstat veřejně dostupná.

Při [obnově z koše](../../webpages/recover.md) vrátí nástroje `webpages_action` (akce `recoverDoc`) a `groups_action` (akce `recoverGroup`) seznam obnovených ID v poli `recoveredIds` a neúspěšných ID v poli `failedIds`. Pokud se obnoví pouze část výběru nebo výsledek nelze ověřit, AI čet zastaví další zápisy v rámci stejného požadavku. Asistent může stav položek ověřit čtením.

Volba **Příklad hodnoty** ukazuje vzor JSON údajů. Volba **Schéma** zobrazuje rozbalovací strukturu s názvy polí, typy, popisy a označením povinných polí. Objekt nebo seznam rozbalte, když chcete vidět jeho vnořená pole. Označení povinnosti platí v rámci nadřazeného objektu; pokud je tento objekt volitelný, nemusíte jej odeslat. Volba **JSON** zobrazí úplné původní schéma včetně definic a odkazů. Můžete také prozkoumat strukturu na kartě **Očekávaná odpověď**.

![Vstupní schéma s povinnými poli body, title a groupId](tool-input-schema.png)

U `webpages_add` jsou povinné `groupId` a `body.title`. Pole `data`, `navbar`, `tempId` a `publish` jsou volitelná. Přes `body.tempId` můžete vybrat šablonu dostupnou v cílové složce. Pokud složka vynucuje svou šablonu, WebJET použije tuto šablonu. Bez požadavku na publikování vytvoří pracovní verzi. Odpověď obsahuje identifikátory a stav uložení.

![Schéma odpovědi s ID stránky, ID verze a stavem publikování](tool-output-schema.png)

Nástroje skupiny **Konfigurace** posílají asistentovi hodnoty běžných i vlastních proměnných, například `smtpPort`. Při šifrované hodnotě nebo názvu, který WebJET vyhodnotí jako citlivý, nástroj vynechá pole `value`, `displayValue` a `oldValue`. Název kontroluje podle částí slov, například `pass`, `heslo`, `secret`, `key` nebo `token`. Při otázce, zda je nastaveno `smtpPassword`, asistent obdrží `redacted: true` a v poli `configured` zjistí, zda má heslo v běžící aplikaci neprázdnou hodnotu.

Restart CMS přes administraci i přes nástroj `server_maintenance_restart` vyžaduje právo **Restart serveru** (`modRestart`). Nástroj můžete asistentovi přiřadit samostatně nebo spolu se skupinou **Konfigurace**.

Přepínač **Seskupit podle REST kontroléru** zobrazí název souboru každého kontroléru a počet jeho dostupných koncových bodů. Sloupec **Prefix REST cesty** zobrazuje společnou část jejich cest, například `/admin/rest/settings/configuration` pro `ConfigurationController.java`. Ve sloupci **Opis** si můžete přečíst, jaké údaje kontrolér spravuje. Klepnutím na název souboru otevřete nabídku **Koncový bod**. Operaci můžete vyhledat podle názvu nástroje, HTTP metody nebo REST cesty. Výběrem jiné operace ve stejném okně změníte náhled.
