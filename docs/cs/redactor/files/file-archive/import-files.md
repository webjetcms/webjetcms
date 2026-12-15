# Import dokumentů

Upravený import slouží k importování dokumentů/vzorů ze `ZIP` souboru zpět do [Manažéru dokumentů](./README.md). Pro práci s importem potřebujete právo Manažer dokumentů-Import dokumentů (`menuFileArchivImportFiles`).

![](import_base.png)

Po vybrání `ZIP` souboru spusťte proces tlačítkem **Načíst** (případně tlačítkem `OK`). Protože tento proces může trvat několik minut v závislosti na množství dat, zobrazí se upozornění.

![](import_start.png)

WebJET rozbalí každý ZIP do samostatné složky v úložišti `syncExportStorageDir`. Import může potvrdit správce, který ZIP nahrál, ve stejné doméně. Po dokončení importu WebJET pracovní složku odstraní. Nedokončené importy starší 24 hodin odstraní naplánovanou úlohu `AiTempFileRemover` při příštím spuštění.

Systém zkontroluje zda jsou mezi importovanými dokumenty/vzory takové, které již existují. Pokud ano, zobrazí je. Vy máte následně možnost zvolit ty, které chcete nahradit. Přednastaveno je to tak, že jsou vybrány všechny, ale vy můžete vybrat pouze část nebo i žádný z nich.

![](import_replace.png)

Pokračujete stisknutím tlačítka `OK`, kde se následně vypíší dokumenty/vzory, které byly nahrazeny (pokud jste nějak zvolili) a ty, které se v manažeru dokumentů nenacházely vůbec a musely být importovány.

![](import_replace_done.png)
