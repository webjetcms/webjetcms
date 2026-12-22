# Web stránky - API

Ukládání a editace web stránek je komplexní proces. Třídy jsou v package ```sk.iway.iwcm.editor``` rozděleny následovně:

- [facade.EditorFacade](../../../../javadoc/cs/iway/iwcm/editor/facade/EditorFacade.html) - hlavní třída zastřešující komplexnost načítání a uložení web stránky. Standardně není důvod, abyste použili pro práci jinou než tuto třídu.
- [rest.WebpagesRestController](../../../../javadoc/cs/iway/iwcm/editor/rest/WebpagesRestController.html) - rest rozhraní pro načítání tabulky web stránek a její editaci.
- [service.ApproveService](../../../../javadoc/cs/iway/iwcm/editor/service/ApproveService.html) - služby spojené se schvalováním webových stránek.
- [service.EditorService](../../../../javadoc/cs/iway/iwcm/editor/service/EditorService.html) - služba pro ukládání webových stránek (tabulka ```documents``` a ```documents_history```).
- [service.MediaService](../../../../javadoc/cs/iway/iwcm/editor/service/MediaService.html) - služba pro ukládání médií nově vytvořené stránky. Jelikož stránka ještě nemá přiřazenou ```doc_id``` hodnotu ukládají se média do databáze s hodnotou ```-user_id```.
- [service.MultigroupService](../../../../javadoc/cs/iway/iwcm/editor/service/MultigroupService.html) - služba pro web stránky uložené ve více adresářích.
- [service.WebpagesService](../../../../javadoc/cs/iway/iwcm/editor/service/WebpagesService.html) - služba pro seznam stránek v datatabulce.
- [util.EditorUtils](../../../../javadoc/cs/iway/iwcm/editor/util/EditorUtils.html) - doplňkové metody pro editor.

Pokud potřebujete upravovat stránku ve vašem kódu použijte výhradně třídu ```EditorFacade``` pro získání existujícího/nového ```DocDetails``` objektu voláním ```getDocForEditor(int docId, int historyId, int groupId)```, nebo pro uložení změn voláním ```save(DocDetails entity)```.

Pro rychlé vytvoření nové stránky můžete použít metodu ```EditorFacade.createEmptyWebPage(GroupDetails group, String title, boolean available)```. Pokud je hodnota ```title``` prázdná použije se jako název stránky jméno adresáře. Atribut ```available``` určuje, zda má být stránka po vytvoření ihned dostupná k zobrazení, nebo ne.

## Smazání nepoužívaných souborů stránky

Soubory lze smazat pouze při trvalém smazání stránky z Koše bez schválení dalším uživatelem. Potřebujete přístup ke stránce, oprávnění `pageSave`, `deletePage` a `menuFbrowser` a právo zapisovat do příslušné složky.

Pro každou takovou stránku nastavte `editorFields.deleteUnusedPageFiles=true` a do `editorFields.previewedPageFiles` zkopírujte pole `files` z [náhledu](../docmirroring.md#náhled-zrcadlených-položek-před-smazáním) pro stejné `docId`.

V tomto požadavku `POST /admin/rest/web-pages/editor` se mažou obě stránky. O smazání souborů žádáte pouze u stránky `17`.

```json
{
  "action": "remove",
  "data": {
    "17": {
      "editorFields": {
        "deleteUnusedPageFiles": true,
        "previewedPageFiles": ["/files/news/guide.pdf"]
      }
    },
    "18": {}
  }
}
```

Při `DELETE /admin/rest/web-pages/{id}` pošlete objekt s `editorFields` přímo v těle požadavku. Je-li mazání souborů zapnuté, prázdné pole `[]` zachová všechny soubory. **Pokud pole `previewedPageFiles` vynecháte nebo pošlete hodnotu `null`, server může smazat i nepoužívané soubory nahrané po načtení náhledu.**

`PageMediaCleanup` znovu určí soubory stránky a před smazáním ověří jejich použití. Zaslaný seznam může výběr pouze zúžit. Při přerušení dávky zpracuje pouze již smazané stránky. I při chybě zkontrolujte `notify`, kde najdete výsledek mazání souborů a ID smazaných stránek.
