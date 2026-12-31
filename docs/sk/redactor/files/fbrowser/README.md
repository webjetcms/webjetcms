# Prieskumník

Prieskumník slúži na nahrávanie, vyhľadávanie a správu súborov a priečinkov.

Pozostáva z niekoľkých častí:

- panel nástrojov
- strom priečinkov
- hlavná plocha
- pätička s cestou k otvorenému priečinku a údajmi o položkách

![](page.png)

## Vyhľadávanie priečinkov

Nad stromom priečinkov je pole **Názov priečinku**, ktoré funguje podobne ako v galérii. Vyberte spôsob porovnania **Obsahuje**, **Začína na**, **Končí na** alebo **Rovná sa**, zadajte názov a stlačte Enter alebo tlačidlo s lupou. Vyhľadávanie prehľadá aj nerozbalené priečinky v dostupných vetvách a nerozlišuje veľké písmená ani diakritiku.

Počas vyhľadávania je strom priečinkov neaktívny. Prieskumník zvýrazní nájdené priečinky tučným písmom a rozbalí ich nadradené priečinky. Ak sa niektorú vetvu nepodarí prehľadať, zobrazí sa upozornenie a výsledky z ostatných vetiev zostanú dostupné.

Kliknutím na názov otvoríte priečinok. Filter zrušíte tlačidlom s krížikom alebo stlačením klávesu Escape vo vyhľadávacom poli. Vyhľadávanie súborov na paneli nástrojov funguje nezávisle od tohto filtra.

![Vyhľadávanie priečinkov so zachovanou hierarchiou](folder_search.png)

## Panel nástrojov

Dostupnosť tlačidiel závisí od vybraných položiek a oprávnení na prácu s nimi. Názov akcie sa zobrazí v bublinovej nápovede po podržaní kurzora nad tlačidlom. Rovnakú nápovedu používajú aj súbory, strom priečinkov a dialógy.

Nástroje sú rozdelené do troch kariet:

- Súbor
- Nástroje
- Export - Import

### Karta Súbor

Karta Súbor ponúka základné možnosti na prácu ako:

- <button class="btn btn-sm btn-success"><span><i class="ti ti-upload"></i></span></button>, **Nahrať súbory**, nahrá súbory do otvoreného priečinka.
- <button class="btn btn-sm btn-success"><span><i class="ti ti-folder-plus"></i></span></button>, **Nový priečinok**, vytvorí priečinok v aktuálnom umiestnení.
- <button class="btn btn-sm btn-danger"><span><i class="ti ti-cut"></i></span></button>, **Vystrihnúť**, pripraví označené položky na presun. Po vložení do cieľového priečinka sa odstránia z pôvodného umiestnenia.
- <button class="btn btn-sm btn-outline-secondary"><span><i class="ti ti-copy"></i></span></button>, **Kopírovať**, pripraví označené položky na kopírovanie.
- <button class="btn btn-sm btn-outline-secondary"><span><i class="ti ti-clipboard"></i></span></button>, **Vložiť**, vloží skopírované alebo vystrihnuté položky do otvoreného priečinka.

- <button class="btn btn-sm btn-outline-secondary"><span><i class="ti ti-list"></i></span></button>, **Zoznam**, zmení zobrazenie súborov/priečinkov v pracovnej zóne na tabuľkové zobrazenie.
- <button class="btn btn-sm btn-outline-secondary"><span><i class="ti ti-layout-grid"></i></span></button>, **Ikony**, zmení zobrazenie súborov/priečinkov v pracovnej zóne na zobrazenie pomocou ikon.

Zoznam                     |  Ikony
:-------------------------:|:-------------------------:
![](page_sorted_B.png)     |  ![](page_sorted_A.png)

- <button class="btn btn-sm btn-outline-secondary"><span><i class="ti ti-arrows-up-down"></i></span></button>, **Zoradiť**, umožňuje zoradiť súbory/priečinky podľa vybraného kritéria.

![](sort_menu.png)

### Karta Nástroje

Karta **Nástroje** obsahuje náhľad, informácie o položke, sťahovanie, premenovanie, úpravu, duplikovanie, prácu s archívmi a vymazanie. Prepínač zobrazenia, zoradenie a vyhľadávanie sú dostupné aj na tejto karte.

![Panel na karte Nástroje](toolbar_tools.png)

- <button class="btn btn-sm btn-outline-secondary"><span><i class="ti ti-file-download"></i></span></button>, **Stiahnuť**, umožňuje stiahnutie vybraného súboru (IBA súboru).

- <button class="btn btn-sm btn-outline-secondary"><span><i class="ti ti-eye"></i></span></button>, **Náhľad**, poskytuje rozdielnu funkcionalitu v závislosti od zvoleného elementu, základom je vždy dialógové okno, ktoré je možné zväčšiť/zmenšiť. Naraz môže byť otvorené vždy **len jedno okno**. Pri výbere iného súboru/priečinka sa okno aktualizuje (neotvorí sa nové). Pomocou šípok viete meniť zvolený súbor/priečinok v aktuálne zvolenej lokácií.
  - Priečinok alebo bežný súbor, poskytne informáciu o názve a poslednej úprave.
  - Textový súbor ako `text/plain`, `text/html`, `text/jsp`, `text/javascript`, `text/css`, `text/xml`, `text/x-js`, `text/markdown`, otvorí súbor v dialógovom okne (súbor sa však **nedá upraviť**).
  - Obrázok sa zobrazí ako náhľad v dialógovom okne.

Priečinok/súbor            |  Textové súbory           | Obrázok
:-------------------------:|:-------------------------:|:-------------------------:
![](quicklook_folder.png)  |  ![](quicklook_file.png)  | ![](quicklook_image.png)

- <button class="btn btn-sm btn-outline-secondary"><span><i class="ti ti-info-square-rounded"></i></span></button> **Získať info** otvorí okno s podrobnosťami o vybranom súbore alebo priečinku. Naraz môžete otvoriť viac takýchto okien. Pri výbere viacerých súborov uvidíte ich počet a spoločnú veľkosť. Ak výber obsahuje aj priečinky, spoločná veľkosť sa nezobrazí.

Priečinok                  |  Súbor
:-------------------------:|:-------------------------:
![](info_folder.png)       |  ![](info_file.png)

Veľkosť priečinka sa po otvorení okna **Získať info** vypočíta na pozadí vrátane súborov v podpriečinkoch, ku ktorým máte prístup. Počas výpočtu sa zobrazuje priebežná veľkosť a počet skontrolovaných priečinkov. Zatvorením okna sa prebiehajúci výpočet zastaví. Pri chybe ho môžete zopakovať tlačidlom **Skúsiť znova**.

Výpočet je dostupný pre priečinky súborového systému. Ak vidíte názov priečinka, ale nemáte prístup k jeho obsahu, okno **Získať info** jeho veľkosť nezobrazí. Prieskumník vynechá aj symbolické odkazy, virtuálne korene a položky webových stránok.

Tlačidlom **Kopírovať odkaz** skopírujete adresu súboru. Ak sú k dispozícii kontrolné súčty súboru, nájdete ich v rozbaľovacej časti **Technické údaje**.

<br/><br/>
- <button class="btn btn-sm btn-warning"><span><i class="ti ti-edit"></i></span></button>, **Upraviť**, umožňuje úpravy súborov a IBA súborov. Bližšie informácie v časti [Úprava súborov](../fbrowser/file-edit/README.md).
- <button class="btn btn-sm btn-duplicate"><span><i class="ti ti-copy"></i></span></button>, **Duplikovať**, umožňuje duplikovať označené priečinky/súbory. Klonované priečinky/súbory sa uložia do rovnakej lokácie, z ktorej boli duplikované.
- <button class="btn btn-sm btn-danger"><span><i class="ti ti-trash"></i></span></button>, **Vymazať**, umožňuje permanentne vymazať zvolené priečinky/súbory.
- <button class="btn btn-sm btn-outline-secondary"><span><i class="ti ti-abc"></i></span></button>, **Premenovať**, umožňuje premenovať priečinok/súbor. Zvolený môže byť v rovnakej chvíli iba JEDEN priečinok/súbor.
<br/><br/>
- <button class="btn btn-sm btn-outline-secondary"><span><i class="ti ti-archive"></i></span></button>, **Vytvoriť archív**, umožňuje archivovať všetky označené priečinky/súbory do jedného ZIP archívu (ZIP je jediný podporovaný). Archív sa uloží do rovnakej lokácie ako zvolené priečinky/súbory.
- <button class="btn btn-sm btn-outline-secondary"><span><i class="ti ti-archive-off"></i></span></button>, **Extrahovať súbory z archívu**, umožňuje extrahovanie dát z označených ZIP archívov. Extrahovanie sa vykoná v rovnakej lokalite, v ktorej sa archív nachádza.

### Karta Export - Import

Klikom na kartu Export - Import sa otvorí dialógové okno k exportu/importu/rollback-u súborov.

![](import-export.png)

Exporty, rozbalené importy aj zálohy sa ukladajú do [neverejného úložiska `syncExportStorageDir`](../../webpages/import-export.md#Úložisko-exportov-a-obnovy). Úložisko môže byť mimo webového koreňa Tomcatu.

- **Export** vytvorí archív ZIP, TGZ alebo výpis JSON. Odkaz na stiahnutie môže použiť autor exportu s právom na synchronizáciu v pôvodnej doméne.
- **Import** rozbalí ZIP alebo TGZ do priečinka `import-files-<UUID>/`. Súbory môžete prezerať, porovnať a importovať iba v tej istej relácii a na doméne, na ktorej ste archív nahrali. Ak prepnete doménu, pred pokračovaním sa vráťte na pôvodnú doménu. Po potvrdení importu alebo úspešnom nahratí ďalšieho archívu na tej istej doméne WebJET odstráni predchádzajúci pracovný priečinok.
- **Rollback** obnoví pôvodné súbory a odstráni tie, ktoré import pridal. Pred importom zaškrtnite **Vytvoriť zálohu**. Správca s prístupom ku všetkým priečinkom môže obnoviť najnovšiu zálohu danej domény. Po úspešnej obnove WebJET túto zálohu odstráni a sprístupní predchádzajúcu.

Naplánovaná úloha `AiTempFileRemover` odstraňuje hotové exporty a nedokončené importy staršie ako 24 hodín. **Zálohy pre rollback uchováva bez časového obmedzenia.**

Pri aktualizácii preneste z pôvodného `rollbackArchivePath` každý priečinok s dátumom a jeho rovnomenný súbor `.json` do `syncExportStorageDir/rollback/files-d<ID domény>/`. Zachovajte ich názvy, napríklad `31-12-2025_15-30-00/` a `31-12-2025_15-30-00.json`. Na jednodoménovej inštalácii bez delenia dát použite `files-d1/`. WebJET staršie zálohy automaticky nepresúva.

### Vyhľadávanie

V poli **Hľadať v priečinku…** zadáte názov súboru alebo jeho časť vrátane prípony a stlačíte Enter. Predvolene sa prehľadáva aktuálny priečinok. V ponuke pod poľom môžete zvoliť aj vyhľadávanie **V podpriečinkoch**.

![Voľba rozsahu vyhľadávania](search.png)

Ak sa nenájdu žiadne súbory, hlavná plocha zobrazí hlásenie a tlačidlá **Zrušiť vyhľadávanie** a **Hľadať aj v podpriečinkoch**. Druhé tlačidlo rozšíri hľadanie rovnakého výrazu na vnorené priečinky; pri už zapnutom rekurzívnom hľadaní sa nezobrazuje.

Hľadanie v aktuálnom priečinku | Hľadanie aj v podpriečinkoch
:----------------------------:|:---------------------------:
![](search_normal.png)        | ![](search_recursive.png)

Vyhľadávanie zrušíte tlačidlom s krížikom v poli alebo tlačidlom **Zrušiť vyhľadávanie** na hlavnej ploche. Vyhľadávanie súborov je nezávislé od filtra názvu priečinka nad stromom.

## Navigačná lišta

Vľavo v pätičke vidíte cestu k otvorenému priečinku. Kliknutím na názov nadradeného priečinka doň prejdete. Ikona domčeka otvorí ponuku koreňov, napríklad **Médiá všetkých stránok**, **Všetky súbory** a **Webové stránky**, podľa vašich oprávnení.

Tlačidlom **Kopírovať cestu** vedľa názvu priečinka skopírujete jeho URL adresu, aj keď máte označený súbor. Ak napríklad otvoríte **Médiá všetkých stránok / Foto galéria / o-spolocnosti**, do schránky sa skopíruje cesta bez domény `/images/gallery/o-spolocnosti`.

Ak priečinok v časti **Webové stránky** nemá vlastnú URL adresu, skopíruje sa cesta z navigačnej lišty.

Vľavo je strom priečinkov. Šípkou pri názve rozbalíte alebo zbalíte podpriečinky; kliknutím na názov otvoríte priečinok na hlavnej ploche.

Šírka navigačnej lišty nie je fixná, a dá sa meniť podľa potreby. Stromová štruktúra podporuje taktiež `Drag and Drop`, čiže umožňuje presúvanie priečinkov. Každý riadok s priečinkom môže obsahovať ikony:

- <span><i class="ti ti-home"></i></span>, hlavný priečinok, ktorý už nemá nad sebou rodičovský priečinok
- <span><i class="ti ti-lock"></i></span>, uzamknutý priečinok, povolené je len čítanie
- <span><i class="ti ti-caret-right-filled"></i></span>, priečinok ktorý obsahuje pod-priečinky, ale zoznam je zbalený
- <span><i class="ti ti-caret-down-filled"></i></span>, priečinok ktorý obsahuje pod-priečinky, a zoznam je rozbalený

![](navbar.png)

## Hlavná plocha

Hlavná plocha zobrazuje priamy obsah otvoreného priečinka. Vnorené súbory uvidíte až po otvorení podpriečinka alebo pri vyhľadávaní v podpriečinkoch.

V prázdnom priečinku sa zobrazí oznam. Ak máte oprávnenie nahrávať súbory, zobrazí sa aj výzva na ich presunutie a tlačidlo na nahratie.

Ako aj "Navigačná lišta", "Hlavná plocha" taktiež podporuje `Drag and Drop` akciu.
!>**Upozornenie:** akcia `Drag and Drop` funguje aj medzi "Hlavná plocha" a "Navigačná lišta", čiže môžete priečinok/súbor presunúť z plochy priamo do priečinka navigačnej lišty.

**Ľavý klik**, slúži na označenie priečinkov a súborov.

**Dvojitý ľavý klik**, na:

- priečinok, vykoná jeho otvorenie
- na textový súbor typov `text/plain`, `text/html`, `text/jsp`, `text/javascript`, `text/css`, `text/xml`, `text/x-js`, `text/markdown`, spusti akciu úpravy
- na iné nepodporované súbory ako `.tld`, neurobí nič

**Pravý klik** slúži hlavne na zobrazenie najpoužívanejších nástrojov z [Panela nástrojov](#panel-nástrojov). Zobrazí sa malé okno s dostupnými nástrojmi, ktoré sa môžu líšiť podľa toho, na ktorej položke ste klikli. Pri súbore alebo priečinku je v záhlaví ponuky jeho názov.

Pravý klik na plochu       |  Pravý klik na priečinok  | Pravý klik na súbor
:-------------------------:|:-------------------------:|:-------------------------:
![](rc_workspace.png)      |  ![](rc_folder.png)       | ![](rc_file.png)

Ako môžete vidieť z predchádzajúcej série obrázkov, zobrazené nástroje sa líšia v závislosti od zvoleného elementu. Napríklad pre súbor máme zobrazenú možnosť **Stiahnuť** ale pre priečinok nie, nakoľko povolené je IBA sťahovanie súborov.
Taktiež ste si mohli všimnúť nástroje, ktoré sme si v sekcií [Panela nástrojov](#panel-nástrojov) nespomenuli, nakoľko nemajú vlastné tlačidlo v paneli. Ide o nástroje:

- <span><i class="ti ti-reload"></i></span>, **Obnoviť**, je to akcia nad hlavnou plochou, ktorá vykoná opätovné načítanie dát aktuálneho priečinka.
- <span><i class="ti ti-file-plus"></i></span>, **Nový súbor**, je to akcia nad hlavnou plochou, umožňuje okamžite v aktuálnom priečinku vytvoriť textový súbor týchto typov `TEXT, CSS, HTML`.
- <span><i class="ti ti-folder-cog"></i></span>, **Nastavenie priečinka**, je to akcia nad priečinkom, bližšie informácie v časti [Nastavenie adresáru](../fbrowser/folder-settings/README.md).
- <span><i class="ti ti-maximize"></i></span>, **Zobraziť súbor**, otvorí súbor v novej karte.
- <span><i class="ti ti-file-upload"></i></span>, **Aktualizovať súbor**, je to akcia nad súborom, umožňuje nahrať nový súbor, ktorý nahradí zvolený súbor (nad ktorom sme volali túto akciu).
- <span><i class="ti ti-file-settings"></i></span>, **Nastavenie súboru**, je to akcia nad súborom, bližšie informácie v časti [Nastavenie súboru](../fbrowser/file-settings/README.md).

## Pätička

Pri prechádzaní priečinkov vidíte v pätičke počet položiek a údaj o veľkosti otvoreného priečinka. Po označení položiek sa zobrazia aj údaje o výbere. Ak chcete zistiť celkovú veľkosť priečinka vrátane podpriečinkov, vyberte ho a kliknite na **Získať info**.

## Konfigurácia

Ak administrácia beží na viacerých serveroch, nastavte smerovanie požiadaviek jednej relácie na rovnaký server (`sticky sessions`). Priebeh výpočtu veľkosti priečinka môžete sledovať a výpočet zrušiť len na serveri, ktorý ho spustil. Platí to aj pri zdieľaní relácií cez Redis.

- `elfinderMoveConfirm` - štandardne sa zobrazí potvrdenie presunu súboru alebo priečinka, pri použití funkcie "drag & drop" alebo kopírovania/vloženia cez kontextové menu. Ak chcete potvrdzovanie presunu súboru alebo priečinka vypnúť zmeňte hodnotu konfiguračnej premennej `elfinderMoveConfirm` na `false`.

![](move-confirm.png)

### História súborov

Históriu zmien zapnete nastavením `iwfs_useVersioning=true`. V kontextovom menu prieskumníka vyberte **Nastavenie súboru**. Uložené verzie môžete zobraziť, porovnať a obnoviť.

Ak ponecháte `fileHistoryPath=/WEB-INF/libfilehistory/` a nastavíte `cloudStaticFilesDir`, WebJET CMS ukladá verzie súborov do [externého adresára domény](../../../install/architecture.md#zdieľanie-statických-súborov-medzi-uzlami). Bez nastaveného `cloudStaticFilesDir` zostáva predvolený priečinok v adresári webovej aplikácie. Vlastná cesta v `fileHistoryPath` si zachová doterajšie umiestnenie.

#### Presun histórie pri aktualizácii

Ak sa pri aktualizácii zmení umiestnenie histórie, **WebJET CMS staršie verzie automaticky nepresunie**. Aby ste ich mohli zobraziť a obnoviť, počas odstávky postupujte nasledovne.

1. Zálohujte pôvodný priečinok `WEB-INF/libfilehistory/` a tabuľku `file_history`.
2. Pre každú uloženú verziu určte doménu podľa `file_history.domain_id`. Pri starších záznamoch s predvolenou hodnotou `1` overte, ktorej doméne súbor patrí.
3. Skopírujte súbor do externého adresára príslušnej domény. Zachovajte cestu z `history_path` a názov súboru z `file_history_id`. Ak už používate delenie údajov podľa domén, záznamy v databáze ponechajte bez zmeny. Ak súčasne zapínate `enableStaticFilesExternalDir=true`, overte aj správnosť hodnoty `domain_id` v tabuľke `file_history`.
4. Po nasadení overte v prieskumníku, že na každej doméne otvoríte staršiu verziu a pri zmene súboru pribudne nová verzia.

Napríklad pri `cloudStaticFilesDir=/mnt/cluster/static-files/` presuňte verziu `123` s cestou `/WEB-INF/libfilehistory/images/` pre doménu `www.example.sk` do príslušného priečinka podľa typu inštalácie.

| Nastavenie | Cieľový súbor |
| --- | --- |
| `multiDomainEnabled=true` | `/mnt/cluster/static-files/example.sk/WEB-INF/libfilehistory/images/123` |
| `multiDomainEnabled=true`, inštalácia `cloud` | `/mnt/cluster/static-files/e/x/a/example.sk/WEB-INF/libfilehistory/images/123` |
| `multiDomainEnabled=false` | `/mnt/cluster/static-files/defaulthost/WEB-INF/libfilehistory/images/123` |
