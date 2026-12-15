# Import dokumentov

Upravený import slúži na importovanie dokumentov/vzorov zo `ZIP` súboru späť do [Manažéra dokumentov](./README.md). Pre prácu s importom potrebujete právo Manažér dokumentov-Import dokumentov (`menuFileArchivImportFiles`).

![](import_base.png)

Po vybratí `ZIP` súboru spustite proces tlačidlom **Načítať** (prípadne tlačidlom `OK`). Nakoľko tento proces môže trvať niekoľko minút v závislosti od množstva dát, zobrazí sa upozornenie.

![](import_start.png)

WebJET rozbalí každý ZIP do samostatného priečinka v úložisku `syncExportStorageDir`. Import môže potvrdiť správca, ktorý ZIP nahral, v tej istej doméne. Po dokončení importu WebJET pracovný priečinok odstráni. Nedokončené importy staršie ako 24 hodín odstráni naplánovaná úloha `AiTempFileRemover` pri najbližšom spustení.

Systém skontroluje či sú medzi importovanými dokumentami/vzormi také, ktoré už existujú. Ak áno, zobrazí ich. Vy máte následne možnosť zvoliť tie, ktoré chcete nahradiť. Prednastavené je to tak, že sú vybrané všetky, ale vy môžete vybrať iba časť alebo aj žiaden z nich.

![](import_replace.png)

Pokračujete stlačením tlačidlá `OK`, kde sa následne vypíšu dokumenty/vzory, ktoré boli nahradené (ak ste nejake zvolili) a tie, ktoré sa v manažéra dokumentov nenachádzali vôbec a museli byť importované.

![](import_replace_done.png)
