# Aktualizácia WebJETu

Sekcia Aktualizácia WebJETu slúži k aktualizácií verzií WebJETu. Ľavá časť obrazovky zobrazuje zoznam dostupných verzií WebJETu na ktoré sa dá Váš WebJET aktualizovať. Práve aktuálna verzia Vášho WebJETu je v zozname označená ikonou ![](badge.png ":no-zoom").

Pri kliknutí na jednotlivé verzie sa v pravej časti obrazovky zobrazí zoznam všetkých zmien, ktoré vybraná verzia prináša.

Veľkosť každého zoznamu z aktualizačného servera obmedzuje konfiguračná premenná `xmlImportMaxSizeMB` (predvolene 64 MiB). Ak limit prekročí zoznam verzií, zoznam v administrácii zostane prázdny. Ak ho prekročí zoznam modulov, WebJET pri príprave aktualizácie použije lokálny zoznam modulov.

![](main-page.png)

!>**Upozornenie:** aktualizáciu WebJETu vykonávajte len v prípade ak viete čo robíte. Pred aktualizáciou kontaktujte vášho poskytovateľa hostingu pre prípadnú podporu. Môže sa stať, že po aktualizácii WebJET nenaštartuje správne a bude nutný reštart servera.

Ak váš projekt obsahuje doplnkové JAR knižnice je potrebné ich umiestniť aj do priečinka `/WEB-INF/lib-custom/`. Počas aktualizácie je plne nahradený priečinok `/WEB-INF/lib/` a teda vaše knižnice by boli zmazané. To môže mať za následok neschopnosť spustenia po reštarte. Ak taká situácia nastane skopírujte chýbajúce knižnice do `/WEB-INF/lib/` zo zálohy.

## Aktualizácia na konkrétnu verziu

Pre aktualizovanie WebJETu na konkrétnu verziu je potrebné zvoliť želanú verziu a následne použiť tlačidlo pre spustenie aktualizácie ![](submit-button.png ":no-zoom")

## Aktualizovanie zo súboru

Podporovaná je taktiež možnosť využiť aktualizovanie zo súboru. Táto možnosť sa dá vybrať taktiež v ľavom menu ako ![](upload-selector.png ":no-zoom").

Následne budete vyzvaný k výberu a následnému nahratiu súboru pomocou tlačidla ![](file-submit-button.png ":no-zoom"). Ak bude súbor úspešne nahratý, budete vyzvaný k spusteniu samotnej aktualizácie pomocou tlačidla ![](submit-button.png ":no-zoom").

![](upload-page.png)

## Optimalizácia identifikátorov prehliadačov :id=stat-browser-migration

Ak historické štatistiky rozlišujú jednotlivé verzie toho istého prehliadača, môžete ich zlúčiť. V administrácii otvorte `/admin/v9/settings/stat-browser-migration/`.

1. Kliknite na **Analyzovať** a skontrolujte navrhované zlúčenia.
2. Kliknite na **Spustiť / pokračovať**. Migrácia upraví historické záznamy na pozadí. Tlačidlom **Pozastaviť** ju môžete prerušiť a neskôr pokračovať.
3. Po dokončení kliknite na **Finalizovať**, ak je tlačidlo aktívne. Po potvrdení WebJET CMS odstráni nepoužívané identifikátory a ponechá tie, na ktoré sa údaje stále odkazujú.

## Postupná aktualizácia uzlov v klastri

Pri postupnej aktualizácii (*rolling update*) môže web zostať dostupný, ak ho obsluhujú aspoň dva uzly s rovnakou úlohou a zostávajúce uzly zvládnu prevádzku počas reštartu jedného z nich. Nasadenie riadi prevádzkovateľ alebo jeho nasadzovací nástroj. Load balancer smeruje požiadavky a WebJET CMS poskytuje stav každého uzla. Ak má administrácia jediný uzol, jeho reštart dočasne preruší prácu redaktorov aj vtedy, keď verejný web zostane dostupný.

**Pred nasadením overte spoločnú databázu.** WebJET CMS pri štarte spracúva databázové zmeny novej verzie. Pri vývoji uprednostňujeme spätne kompatibilné zmeny, napríklad pridanie nepovinného stĺpca alebo stĺpca s predvolenou hodnotou. Na testovacej kópii databázy overte, že pôvodná verzia funguje aj počas migrácie. Po migrácii vyskúšajte čítanie aj zápis z oboch verzií vrátane zákazníckych rozšírení. Ak migrácia napríklad premenuje tabuľku, ktorú pôvodná verzia ešte používa, alebo na dlhší čas zablokuje zápis, naplánujte pre dotknutú službu servisné okno.

1. Vyberte uzol, ktorý chcete aktualizovať. Ak vydanie mení databázu, začnite uzlom s oprávneniami na vykonanie migrácií (typicky administračným uzlom).
2. Vyraďte vybraný uzol z prijímania nových požiadaviek.

   - Ak load balancer sleduje `/components/server_monitoring/monitor.jsp` bez parametrov, prihláste sa priamo do administrácie vybraného uzla. V **Nastavenia → Konfigurácia** vyberte pohľad **Všetky**, nastavte `monitorMaintenanceMode=true`, zaškrtnite **Nastaviť dočasne** a zmenu uložte. Hodnota platí iba v pamäti tohto uzla. Ak ostatné kontroly prejdú, kontrolný bod vráti HTTP `500` s textom `UNAVAILABLE`. Load balancer podľa výsledku vyradí uzol zo smerovania. [Dočasné nastavenie hodnoty](../../admin/setup/configuration/README.md#dočasné-nastavenie-hodnoty)
   - Ak uzol nemá administráciu alebo load balancer túto kontrolu nepoužíva, vyraďte uzol priamo na load balanceri.

3. Na load balanceri overte, že nové požiadavky smerujú na ostatné uzly. Počkajte na dokončenie rozpracovaných požiadaviek, potom na vyradený uzol nasaďte novú verziu a spustite ho. V štartovacom logu overte výsledok databázových migrácií.
4. Po reštarte dočasné nastavenie zanikne a uzol použije nakonfigurovanú hodnotu `monitorMaintenanceMode` (predvolene `false`). Priamo na uzle skontrolujte `/components/server_monitoring/monitor.jsp` bez parametrov. Ak ste cez `monitoringPreheatTime` vyhradili čas na načítanie cache, odpoveď `TOO SHORT AFTER START` znamená, že tento čas ešte neuplynul. Počkajte na HTTP `200` s textom `OK` a overte aj typickú operáciu pre daný uzol, napríklad zobrazenie stránky. [Kontrola pripravenosti uzla](../monitoring/README.md#vzdialené-monitorovanie-behu-servera)
5. Pri automatickom smerovaní load balancer uzol po úspešných kontrolách opäť zaradí. Ak ste ho vyradili ručne, opäť ho povoľte. Overte, že obsluhuje požiadavky cez load balancer, a až potom pokračujte ďalším uzlom. Ak niektorá kontrola zlyhá, smerujte požiadavky iba na funkčné uzly a aktualizáciu pozastavte. Návrat k pôvodnej verzii aplikácie je možný, ak dokáže pracovať s už vykonanými zmenami schémy a údajov.

Pri údržbe alebo reštarte uzla použite rovnaký postup aj bez zmeny verzie. Ak Tomcat uchováva relácie iba lokálne, po presmerovaní na iný uzol sa používateľ môže musieť znova prihlásiť. Pri zdieľaných reláciách overte, že ich obe verzie vedia načítať. [Zdieľanie používateľských relácií medzi uzlami](../../install/architecture.md#zdieľanie-používateľských-relácií-medzi-uzlami)
