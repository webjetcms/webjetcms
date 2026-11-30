# Publikačné balíky (POC)

Publikačný balík spojí prípravu viacerých stránok, priečinkov, médií a súborov. Tím môže upravovať kampaň a preklikávať jej náhľad, kým návštevníci vidia pôvodný web. Funkciu musí najprv zapnúť správca na overenom prostredí. Predvolene je vypnutá. Ak používate Microsoft SQL Server, pre publikačné balíky je potrebný **SQL Server 2022 (16.x)**. Na Oracle je pre túto funkciu potrebná **Oracle Database 19c**. [Podmienky zapnutia](../../admin/setup/publishing-packages.md#zapnutie-na-schválenom-nasadení)

## Príprava kampane

1. V časti **Webové stránky → Pracovné verzie** vyberte doménu v ľavom menu. Tabuľka zobrazuje jej pracovné verzie vrátane publikovaných, ich farbu, stav a poslednú úpravu. Termín publikovania a ďalšie údaje si môžete zapnúť vo výbere stĺpcov. Zoznam môžete filtrovať a zoradiť.
2. Tlačidlom **Pridať** vytvorte novú kampaň. Zadajte názov, poznámku a farbu. Ukážka zobrazí jej označenie v hlavičke. Keď chcete začať upravovať obsah, označte rozpracovanú verziu a použite akciu **Prepnúť na úpravy webu**. Nad hlavičkou sa zobrazí pás s jej názvom. Z neho môžete prepnúť verziu alebo sa odkazom **Spravovať pracovné verzie** vrátiť do tabuľky.
3. Stránky a priečinky upravujte obvyklým editorom. Uložená zmena sa pridá do balíka. Nové položky dostanú konečné ID, ktoré sa pri publikovaní nemení. Kolegovia vyberú ten istý balík vo vlastnom prihlásení. Potrebujú svoje bežné práva na dotknutý obsah.
4. Pridajte médiá a obrázky/prílohy mimo galérie. Možno vytvoriť prázdny súborový adresár a pracovať s jednotlivými súbormi. Súbor spoločný viacerým doménam po publikovaní ovplyvní všetky jeho použitia.
5. Pred zmenou verzie alebo domény uložte rozpracovaný formulár. Ak kolega či druhá záložka zmení kontext alebo obsah, staré uloženie server odmietne. Zachovajte si text a otvorte čerstvý editor.

Zvolenú pracovnú verziu ukazuje prepínač v hlavičke administrácie. Editor zobrazí upozornenie, ak konkrétnu stránku nemožno upravovať, napríklad pri zdieľanej System stránke. Individuálne plány publikovania, históriu a atribúty spravujete mimo balíka.

Ak je stránka uložená vo viacerých priečinkoch, môžete otvoriť originál alebo ktorúkoľvek jeho kópiu. Uložený obsah sa v pracovnej verzii zobrazí na všetkých prepojených stránkach. Každá má vlastnú URL. Priečinok s kópiou môžete premenovať. Ak zmeníte aj jeho URL, prepočíta sa cesta stránok, ktoré ju dedia.

Kópie pridávajte, presúvajte do iných priečinkov a odpájajte v hlavnej verzii. Platí to aj pre odstránenie prepojenej stránky alebo priečinka, ktorý ju obsahuje. Ak sa po uložení obsahu v balíku zmenia väzby v hlavnej verzii, kontrola pred publikovaním vás upozorní na dotknutú stránku.

Pri vytvorení priečinka WebJET pridá do pracovnej verzie aj jeho hlavnú stránku s názvom priečinka, ak je zapnuté automatické vytváranie stránok a máte právo pridávať stránky.

Obrázky môžete vyberať priamo cez dialóg CKEditora. Zobrazia sa z pracovnej verzie, pričom v poli **URL adresa** aj v HTML zostáva bežná cesta `/images/...`. Nový obrázok pridaný iba do balíka bude na verejnej adrese dostupný až po publikovaní.

## Náhľad a konflikt

Tlačidlo **Náhľad** v pätičke editora zobrazí aj neuložené úpravy stránky bez ich uloženia do balíka. Funguje aj bez zmeny formulára. Obrázky a odkazy sa načítajú v kontexte zvolenej pracovnej verzie.

Odkaz **Náhľad** v páse pracovnej verzie otvorí v novej karte úvodnú stránku domény na adrese `/`. Ak na tejto adrese v balíku nie je dostupná stránka, použije sa hlavná stránka prvého koreňového priečinka domény s nastavenou hlavnou stránkou.

V náhľade môžete prejsť menu, Novinky, detaily, obrázky a prílohy. Náhľad vyžaduje prihlásenie do administrácie. Plávajúci panel vpravo dole uvádza názov pracovnej verzie a používa jej nastavenú farbu. Jeho [vzhľad možno upraviť v CSS šablóny](../../admin/setup/publishing-packages.md#vzhľad-panela-náhľadu). Pri naplánovanom balíku zobrazí aj termín publikovania; Novinky pri náhľade používajú tento termín na vyhodnotenie dátumových filtrov. Pri rozpracovanej verzii sa priebežne meniaci aktuálny čas nezobrazuje.

Odkaz **Pracovné zmeny** v hlavičke otvorí priamo kartu **Zmeny** aktívnej pracovnej verzie. V zozname pracovných verzií môžete označiť ľubovoľný riadok a použiť rovnakú akciu. Širší dialóg poskytuje viac miesta pre zoznam zmien. Stĺpec **Akcia** je hneď za stĺpcom **Typ**, aby boli tlačidlá dostupné aj na užšej obrazovke. Zoznam zúžite filtrom v stĺpci **Typ** alebo prepínačom **Len problémy** v lište. Po úpravách v inej karte prehliadača použite obnovenie tabuľky.

Akciou **Porovnať** otvoríte hlavnú a pracovnú verziu položky. Ak sa hlavná verzia líši od východiskového stavu, zobrazí sa aj tretí stĺpec **Východiskový stav**, a to aj po vyriešení konfliktu. Pri zhode sú viditeľné iba dva širšie stĺpce; nová položka vytvorená v pracovnej verzii zobrazuje iba pracovnú verziu. Na karte **Polia** má každý údaj samostatný riadok. Vľavo je názov poľa, vedľa neho hodnoty porovnávaných verzií. Na mobile sú verzie pod sebou a názov poľa je pri hodnote. Pri webových stránkach sú dostupné aj karty **HTML kód** s očíslovanými riadkami zdroja a rozbaliteľným textovým náhľadom a **Obsah stránky** s vykreslenou stránkou vrátane šablóny. Pri priečinkoch, médiách a súboroch sa tieto dve karty nezobrazujú. Prepínač **Zobraziť aj nezmenené polia** rozšíri porovnanie o ostatné údaje. Ikonou oka v hlavičke verzie otvoríte príslušnú stránku. Ikonou ceruzky pri pracovnej verzii ju môžete upraviť. Akcie sú dostupné na kartách porovnania aj pri zobrazení verzií pod sebou na mobile. Ikonou v hlavičke môžete okno maximalizovať a vrátiť na pôvodnú veľkosť.

**Východiskový stav** zachytáva hlavnú verziu položky pri prvom uložení jej úpravy v pracovnej verzii. Pri ďalších úpravách sa nemení. **Hlavná verzia** zobrazuje aktuálny stav, ktorý sa mohol medzitým zmeniť. Tento rozdiel vysvetľuje aj tooltip pri nadpise **Východiskový stav**, dostupný myšou aj klávesnicou.

Na karte **Obsah stránky** je vľavo hlavná a vpravo pracovná verzia. Posúvanie stránok je synchronizované v oboch smeroch. Prepínač **Zvýrazniť rozdiely** označí pridaný a odstránený text v pravej strane farbami známymi z porovnania v histórii stránok. Zmeny HTML značiek a ich atribútov skontrolujete na karte **HTML kód**. Pri novej stránke sa zobrazí iba pracovná verzia; pri odstránenej verzii informácia o jej stave. Obsah sa načíta až po otvorení karty. Náhľady slúžia na čítanie; skripty a odosielanie formulárov sú vypnuté.

Zvýrazňovanie a skrývanie nezmenených polí vychádza z porovnania **Hlavnej verzie** s **Pracovnou verziou**. Rovnaké hodnoty sa nezvýrazňujú, aj keď sa líšia od východiskového stavu. Ten slúži iba ako kontext. Nevyplnená hodnota, prázdny text, text obsahujúci iba medzery a prázdny zoznam sa považujú za rovnakú prázdnu hodnotu a zobrazujú sa ako **—**. Hodnoty **0** a **false** sa od prázdnej hodnoty odlišujú. Pravidlá platia na kartách **Polia** aj **HTML kód**; prepínač **Zobraziť aj nezmenené polia** sprístupní aj zhodné údaje bez zvýraznenia.

Tlačidlom **Upraviť** v bloku **Pracovná verzia** otvoríte pracovný obsah v editore. Po uložení sa vráťte do porovnania a znova skontrolujte zmeny. Uloženie obsahu zruší predchádzajúcu voľbu výslednej verzie. Pokyny k úprave sú dostupné aj v tooltipe tlačidla; vysvetlenie voľby verzie nájdete pri **Uložiť riešenie**.

Pri konflikte kliknite na **Vyriešiť**. V pätičke porovnania vyberte **Použiť hlavnú verziu** alebo **Použiť pracovnú verziu** a kliknite na **Uložiť riešenie**. Po úspešnom uložení sa porovnanie zatvorí a zoznam zmien sa aktualizuje. Pri chybe zostane porovnanie otvorené s hlásením a zvolenou verziou. Voľba platí pre celú položku a zostáva zachovaná pri prepínaní kariet. Pätička je dostupná aj pri posúvaní dlhého obsahu; tlačidlom **Zatvoriť** sa vrátite do zoznamu zmien.

Ak chcete odstrániť pracovnú zmenu stránky alebo priečinka, označte položku a použite **Vrátiť zmenu** v lište tabuľky. Pri zmazanom priečinku sa obnovia aj položky zmazané spolu s ním.

Ak stránka vznikla iba v pracovnej verzii, pred jej zmazaním alebo vrátením zmeny odstráňte záznamy na karte **Médiá**. Pri mazaní celého priečinka WebJET uvedie ID stránky, ktorá ešte má médiá. Po ich odstránení môžete zmazanie priečinka zopakovať.

Voľbou **Použiť hlavnú verziu** zahodíte úpravu tejto položky. Editor, náhľad, menu aj Novinky odvtedy zobrazujú aktuálnu hlavnú verziu. Ak ste v balíku presunuli priečinok a zahodili premenovanie jeho stránky, stránku nájdete na novom mieste s názvom z hlavnej verzie. Pri súbore sa zahodí pripravená zmena a verejný súbor zostane na pôvodnej adrese.

Voľbou **Použiť pracovnú verziu** ponecháte obsah balíka. Ak sa hlavná verzia pred publikovaním opäť odlišne zmení, WebJET si vyžiada nové rozhodnutie. Naplánovaný balík vtedy počká v stave **Vyžaduje zásah**.

## Publikovanie a termín

Ak má upravovaná stránka v hlavnej verzii naplánovanú vlastnú verziu, karta **Zmeny** zobrazí jej názov, ID a termín. Ak má pôvodný plán zostať v platnosti, potvrďte **Publikovať a ponechať plány stránok**. Naplánovaná stránka môže neskôr prepísať obsah z balíka. Pred publikovaním WebJET znova skontroluje, či niektorá naplánovaná verzia nepribudla alebo sa nezmenila.

Po kontrole zmien a náhľadu použite **Publikovať do hlavnej verzie** v pätičke editora alebo v lište označeného riadka. Potvrdením sa spustí publikovanie na pozadí. Ak sa už spracúva iný balík, požiadavka počká na jeho dokončenie. Tlačidlo **Uložiť** na karte **Základné** alebo **Plán publikovania** ukladá názov, farbu, poznámku a termín pracovnej verzie. Samotné uloženie termínu publikovanie nespustí ani nenaplánuje. Publikujúci musí mať práva na priamu publikáciu celého balíka. Balík neobchádza schvaľovanie a nemení existujúce individuálne plány.

Na karte **Plán publikovania** zadajte dátum a čas štandardným dátumovým poľom a použite spoločnú akciu publikovania. Rozpracované nastavenia sa uložia automaticky a zmeny sa znova overia pred potvrdením. S termínom sa akcia zmení na **Naplánovať publikovanie** a uzavrie balík do čakania na CRON; žlté oznámenie s nadpisom **Pracovné verzie** potvrdí dátum a čas. Bez termínu sa publikovanie spustí ihneď. Ak potrebujete zmeniť termín alebo znova upravovať obsah, použite **Zrušiť plánovanie**, zadajte nový termín a opäť potvrďte publikovanie. Pracovné zmeny aj uložené riešenia konfliktov zostanú k dispozícii. Náhľad Noviniek používa budúci termín, po zrušení aktuálny čas. Menu nemá nový časový filter.

Spoločná úloha kontroluje termíny predvolene každých päť minút aj po odhlásení redaktora. Presný interval nastavuje správca. Znovu preverí používateľa, práva, konflikty a individuálne plány. Nový problém zastaví balík a prehľad uvedie dôvod. Po oprave použite **Obnoviť prípravu** a nové porovnanie.

Publikovanie prebieha po položkách. Pri chybe už dokončené položky môžu byť verejné. Skontrolujte priebeh a dôvod; po odstránení príčiny overte **Pokračovať**. Balík ani jeho hotové položky neprepisujte ručne bez posúdenia správcu. Úspešný balík je uzavretý; pre ďalšiu kampaň vytvorte nový. Ak máte publikovanú pracovnú verziu stále vybranú, WebJET pri najbližšom otvorení alebo obnovení správy pracovných verzií či zoznamu webových stránok prepne na **Hlavnú verziu**.

## Zmazanie pracovnej verzie

V tabuľke **Pracovné verzie** označte jednu alebo viac verzií a kliknite na ikonu **Zmazať**. Po potvrdení sa trvalo odstránia aj ich pracovné stránky, priečinky, médiá, súbory a náhľadové obrázky. Už publikovaný obsah hlavnej verzie zostáva zachovaný.

Zmazať môžete verziu v ktoromkoľvek stave, vrátane naplánovanej a publikovanej, bez čakania na bežiace publikovanie. Po zmazaní aktívnej verzie sa administrácia prepne na **Hlavnú verziu**.

> Ak zmažete balík práve vo chvíli, keď WebJET dokončuje publikovanie súboru, tento súbor sa môže výnimočne zverejniť aj po potvrdení zmazania.

Ak sa mazanie preruší, verzia zostane v tabuľke so stavom **Mazanie**. Dokončíte ho opätovným kliknutím na **Zmazať**, prípadne ho zopakuje plánovač. V tomto stave je dostupné iba mazanie.

Export a import nie sú dostupné, pretože samotné metadáta verzie neobsahujú jej pracovný obsah a súbory.

## Čo v POC pripraviť mimo balíka

Vo vybranej pracovnej verzii môžete otvoriť každú časť administrácie, na ktorú máte oprávnenie. V tabuľke sú adresy, ktoré podporujú prácu s balíkom.

| Obrazovka | URL |
| --- | --- |
| Prehľad administrácie a výber balíka | `/admin/v9/` |
| Správa pracovných verzií | `/admin/v9/webpages/branches/` |
| Webové stránky a ich editor vrátane záložky **Médiá** | `/admin/v9/webpages/web-pages-list/` |
| Editor komponentu stránky | `/admin/v9/webpages/component/` |
| Novinky | `/apps/news/admin/` |
| Súbory a výber súboru, odkazu alebo obrázka | `/admin/v9/files/index/`, `/admin/v9/files/dialog/`, `/admin/v9/files/wj_link/`, `/admin/v9/files/wj_image/` |

Pri otvorení sekcie **Šablóny** alebo celowebového prehľadu **Médiá** sa zobrazí názov vášho balíka. Tlačidlom **Prepnúť do hlavnej verzie a pokračovať** otvoríte požadovanú sekciu v hlavnej verzii. Tá zostane vybraná aj po návrate na Webové stránky. V práci na balíku môžete pokračovať po jeho výbere v hlavičke. Ak prepnutie odmietnete, zostanete v balíku.

Ak máte v inej karte rozpísanú stránku balíka, po prepnutí vás pokus o uloženie upozorní na zmenu verzie. Text zostane v editore. Pred obnovením stránky si ho môžete skopírovať.

Definície kategórií, atribúty, multigroup väzby, galériu a jej varianty, archív súborov, nastavenia adresárov, šablóny, CSS/JS a zdroje aplikácií pripravuje správca mimo pracovnej verzie. Spoločné System stránky sú iba na čítanie. Jazykové stránky tím pripraví explicitne; balík nevytvára skryté preklady ani zrkadlené kópie. Zmena URL nevytvorí automatické presmerovanie.

V pracovnej verzii môžete nastaviť zobrazenie vloženej Fotogalérie a vybrať existujúci adresár obrázkov. Karta **Fotografie** otvorí správu v hlavnej verzii po potvrdení. Pri aplikácii Formulár ľahko môžete upraviť polia a zobrazenie vloženého formulára. Zdieľané nastavenia, napríklad adresy príjemcov, upravujte v hlavnej verzii.

Overený rozsah šablón/aplikácií, konfigurácia a obnova sú v [návode pre správcu](../../admin/setup/publishing-packages.md). Pred použitím na ďalšom webe treba overiť jeho vlastné komponenty.
