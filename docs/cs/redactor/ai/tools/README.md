# Nástroje

V **AI nástroje → Nástroje** uvidíte dostupné REST operace. Seznam lze filtrovat například podle názvu nástroje nebo HTTP metody. Otevřením řádku si operaci prohlédnete. Katalog slouží pouze ke čtení a otevřením detailu nástroj nespustíte.

![Katalog nástrojů s názvy, HTTP metodami a REST cestami](tools-datatable.png)

1. Vyhledejte nástroj, například `webpages_add`, a klikněte na jeho název.
2. Na kartě **Základní** zkontrolujte popis, HTTP metodu a REST cestu.
3. Na kartě **Vstupní argumenty** si prohlédněte povinná pole a příklad volání.
4. Na kartě **Očekávaná odpověď** ověřte, jaké údaje nástroj vrátí.
5. Pro přiřazení vložte odkaz na nástroj nebo jeho skupinu do [instrukcí asistenta](../settings/README.md#karta-instrukce) nebo do přiřazené [dovednosti](../skills/README.md). Samotná viditelnost v seznamu nástroj nepřiřazuje.

![Základní informace o nástroji pro vytvoření stránky](tool-detail.png)

![Příklad argumentů webpages_add s názvem stránky a cílovou složkou](tool-input-example.png)

Na kartě **Vstupní argumenty** uvádí seznam **Povinné argumenty** i povinná vnořená pole. U nástroje `webpages_edit` mezi nimi najdete `body.editorFields.groupDetails.groupId`.

Asistent upravuje každou stránku samostatně pomocí `webpages_edit`. Při každé úpravě musí uvést dostupnost stránky (`body.available`) a požadavek na zveřejnění (`body.editorFields.requestPublish`). Pokud vynechá seznam přístupových nebo e-mailových skupin, WebJET zachová příslušný seznam z upravované verze. Prázdné pole `[]` zruší všechna přiřazení v daném seznamu.

**Příklad hodnoty** ukáže vzorek JSON dat. **Schéma** zobrazí rozbalovací strom s názvy polí, typy, popisy a označením povinných polí. Objekt či seznam rozbalte pro zobrazení vnořených polí. Povinnost platí uvnitř nadřazeného objektu. Je-li tento objekt volitelný, lze jej vynechat. **JSON** zobrazí celé původní schéma včetně definic a odkazů. Stejně můžete prozkoumat **Očekávanou odpověď**.

![Vstupní schéma s povinnými poli body, title a groupId](tool-input-schema.png)

U `webpages_add` jsou povinné `groupId` a `body.title`. Pole `data`, `navbar` a `publish` jsou volitelná. WebJET převezme výchozí nastavení cílové složky a bez požadavku na zveřejnění vytvoří pracovní verzi. Odpověď obsahuje identifikátory a stav uložení.

![Schéma odpovědi s ID stránky, ID verze a stavem publikování](tool-output-schema.png)

Nástroje skupiny **Konfigurace** předávají asistentovi hodnoty běžných i vlastních proměnných, například `smtpPort`. U šifrované hodnoty nebo názvu vyhodnoceného jako citlivý nástroj vynechá `value`, `displayValue` a `oldValue`. V názvu kontroluje části slov, například `pass`, `heslo`, `secret`, `key` nebo `token`. U dotazu, zda je nastaveno `smtpPassword`, asistent získá `redacted: true` a v `configured` zjistí, zda má heslo v běžící aplikaci neprázdnou hodnotu.

Restart CMS přes administraci i přes `server_maintenance_restart` vyžaduje právo **Restart serveru** (`modRestart`). Nástroj můžete přiřadit samostatně nebo společně se skupinou **Konfigurace**.

Přepínač **Seskupit podle REST kontroléru** zobrazí název souboru každého kontroléru a počet dostupných koncových bodů. Sloupec **Prefix REST cesty** uvádí jejich společnou část, například `/admin/rest/settings/configuration` pro `ConfigurationController.java`. V poli **Popis** zjistíte, jaká data kontrolér spravuje. Kliknutím na název souboru otevřete nabídku **Koncový bod**. Operaci vyhledejte podle názvu nástroje, HTTP metody nebo REST cesty. Výběrem jiné operace se v témže okně změní náhled.
