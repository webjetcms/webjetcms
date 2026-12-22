# Web stránky - API

Ukladanie a editácia web stránok je komplexný proces. Triedy sú v package ```sk.iway.iwcm.editor``` rozdelené nasledovne:

- [facade.EditorFacade](../../../../javadoc/sk/iway/iwcm/editor/facade/EditorFacade.html) - hlavná trieda zastrešujúca komplexnosť načítania a uloženia web stránky. Štandardne nie je dôvod, aby ste použili na prácu inú ako túto triedu.
- [rest.WebpagesRestController](../../../../javadoc/sk/iway/iwcm/editor/rest/WebpagesRestController.html) - rest rozhranie pre načítavanie tabuľky web stránok a jej editáciu.
- [service.ApproveService](../../../../javadoc/sk/iway/iwcm/editor/service/ApproveService.html) - služby spojené so schvaľovaním web stránok.
- [service.EditorService](../../../../javadoc/sk/iway/iwcm/editor/service/EditorService.html) - služba pre ukladanie web stránok (tabuľka ```documents``` a ```documents_history```).
- [service.MediaService](../../../../javadoc/sk/iway/iwcm/editor/service/MediaService.html) - služba pre ukladanie médií novo vytvorenej stránky. Keďže stránka ešte nemá priradenú ```doc_id``` hodnotu ukladajú sa média do databázy s hodnotou ```-user_id```.
- [service.MultigroupService](../../../../javadoc/sk/iway/iwcm/editor/service/MultigroupService.html) - služba pre web stránky uložené vo viacerých adresároch.
- [service.WebpagesService](../../../../javadoc/sk/iway/iwcm/editor/service/WebpagesService.html) - služba pre zoznam stránok v datatabuľke.
- [util.EditorUtils](../../../../javadoc/sk/iway/iwcm/editor/util/EditorUtils.html) - doplnkové metódy pre editor.

Ak potrebujete upravovať stránku vo vašom kóde použite výhradne triedu ```EditorFacade``` pre získanie existujúceho/nového ```DocDetails``` objektu volaním ```getDocForEditor(int docId, int historyId, int groupId)```, alebo pre uloženie zmien volaním ```save(DocDetails entity)```.

Pre rýchle vytvorenie novej stránky môžete použiť metódu ```EditorFacade.createEmptyWebPage(GroupDetails group, String title, boolean available)```. Ak je hodnota ```title``` prázdna použije sa ako názov stránky meno adresára. Atribút ```available``` určuje, či má byť stránka po vytvorení ihneď dostupná na zobrazenie, alebo nie.

## Zmazanie nepoužívaných súborov stránky

Súbory možno zmazať iba pri trvalom zmazaní stránky z Koša bez schválenia ďalším používateľom. Potrebujete prístup k stránke, oprávnenia `pageSave`, `deletePage` a `menuFbrowser` a právo zapisovať do príslušného priečinka.

Pre každú takúto stránku nastavte `editorFields.deleteUnusedPageFiles=true` a do `editorFields.previewedPageFiles` skopírujte pole `files` z [náhľadu](../docmirroring.md#náhľad-zrkadlených-položiek-pred-zmazaním) pre rovnaké `docId`.

V tejto požiadavke `POST /admin/rest/web-pages/editor` sa mažú obe stránky. Zmazanie súborov sa žiada iba pre stránku `17`.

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

Pri `DELETE /admin/rest/web-pages/{id}` pošlite objekt s `editorFields` priamo v tele požiadavky. Ak je mazanie súborov zapnuté, prázdne pole `[]` zachová všetky súbory. **Ak pole `previewedPageFiles` vynecháte alebo pošlete hodnotu `null`, server môže zmazať aj nepoužívané súbory, ktoré pribudli po načítaní náhľadu.**

`PageMediaCleanup` znova určí súbory stránky a pred zmazaním overí ich použitie. Zaslaný zoznam môže výber iba zúžiť. Pri prerušení dávky spracuje iba už zmazané stránky. Aj pri chybe skontrolujte `notify`, kde nájdete výsledok mazania súborov a ID zmazaných stránok.
