# Import z GitHubu

Import prenesie vybrané definície [asistentov](../settings/README.md) a [zručností](../skills/README.md) zo spoločného GitHub katalógu do aktuálnej domény. Rovnaké tlačidlo slúži na prvé pridanie aj na neskoršiu aktualizáciu. Zmeny v GitHube sa do uložených asistentov a zručností neprenášajú automaticky.

## Prvé pridanie zručností a asistenta

Ak chcete v editore vytvárať stránky s asistentom **DOC-HTML-01 Website Builder**, vyberte najprv obe jeho zručnosti. Podľa `PageBuilder_1.0` si asistent načíta knižnicu blokov pre šablónu stránky, vyberie sekcie podľa zadania a doplní text do ich editovateľných stĺpcov. Zručnosť `Webpages_Management_1.0` opisuje postup pri čítaní a ukladaní stránok a priečinkov. Po importe oboch zručností vyberte v katalógu asistenta. Rovnaký postup použite pri aktualizácii zo staršej verzie s pevne zadanými blokmi.

1. Otvorte **AI nástroje → Zručnosti** a kliknite na tlačidlo s ikonou GitHub **Importovať z GitHubu** vpravo v nástrojovej lište.
2. V dialógu skontrolujte dostupné položky. Kliknutím na **Náhľad** rozbalíte obsah súboru pod riadkom; náhľad môžete otvoriť aj bez označenia položky.
3. Označte požadované zručnosti a kliknite na **Importovať vybrané**. Číslo v zátvorke udáva počet označených položiek. **Vybrať všetky** označí všetky položky, ktoré možno importovať.
4. Skontrolujte výsledok pri každej položke a dialóg zatvorte.
5. Rovnaký postup zopakujte v **AI nástroje → Asistenti**. Najprv musia existovať zručnosti, na ktoré asistent odkazuje.
6. Importovaného asistenta otvorte a overte poskytovateľa, model, **Povoliť používanie** a cieľové polia. Import nenastavuje API kľúč poskytovateľa. Asistent sa používateľovi ponúkne až po splnení bežných podmienok jeho dostupnosti.

V čete pri rozpracovanej stránke môžete napríklad zadať „Pridaj sekciu s dvoma službami, školenie a podpora.“ Website Builder vyberie vhodnú sekciu z knižnice vybranej šablóny a pripraví obsah pre náhľad. Ak v knižnici chýba vhodný blok, asistent vám to oznámi. Ak chcete opraviť iba nadpis, označte ho v editovateľnom stĺpci a zadajte nový text.

## Aktualizácia existujúcich definícií

Otvorte **Importovať z GitHubu** znova. Pri už otvorenom dialógu tlačidlom **Znova načítať** získate aktuálny obsah katalógu a znovu overíte existujúce záznamy. Najprv aktualizujte potrebné zručnosti a potom asistentov.

| Typ importu | Čo znamená |
| --- | --- |
| **Nový záznam** | V aktuálnej doméne neexistuje zodpovedajúca zručnosť alebo asistent. Import vytvorí nový záznam. |
| **Aktualizácia** | Zodpovedajúci záznam už existuje. Označenie neznamená, že WebJET našiel rozdiel v obsahu; aj rovnaký obsah sa po potvrdení znova uloží. |
| Chybové hlásenie | Položku nemožno vybrať, kým neodstránite uvedenú príčinu a katalóg znova nenačítate. |

Zručnosti sa párujú podľa názvu, asistenti podľa názvu a poskytovateľa. Párovanie nerozlišuje veľké a malé písmená. Zmena názvu nad rámec veľkosti písmen alebo zmena poskytovateľa asistenta znamená nový záznam.

![Aktualizácia zručnosti s rozbaleným obsahom súboru a označenou položkou](github-skills-update.png)

Pred potvrdením porovnajte náhľad s miestnymi úpravami. Pri aktualizácii sa nahradí **celý text inštrukcií** a pri asistentovi aj nastavenia uvedené v hlavičke súboru, napríklad model, cieľové polia alebo povolenie používania. Inštrukcie sa nezlučujú s miestnymi zmenami. Nastavenia asistenta, ktoré súbor neobsahuje, zostávajú zachované, rovnako ako ID, pôvodný zápis názvu, miestne limity tokenov a adresa pre upozornenia.

![Aktualizácia asistenta s náhľadom jeho nastavení a inštrukcií](github-assistants-update.png)

Po kliknutí na **Importovať vybrané** sa výsledok zobrazí pri každej označenej položke. Súhrn **Uložené / Neúspešné** umožní overiť, či prešiel celý výber. Úspešne uložené riadky sa už v tom istom zobrazení nedajú znova označiť. Neoznačené položky sa nemenia a import žiadny záznam nemaže.

![Výsledok aktualizácie vybranej zručnosti](github-skills-result.png)

![Výsledok aktualizácie vybraného asistenta](github-assistants-result.png)

Po aktualizácii otvorte záznam v tabuľke a skontrolujte uložené inštrukcie. Správanie overte v novom čete, aby výsledok neovplyvnil starší kontext rozhovoru.

## Chyby pri importe

Ak asistent odkazuje na neexistujúcu zručnosť, import najprv vypíše jej názov. Importujte ju v zozname **Zručnosti** a v dialógu asistentov kliknite na **Znova načítať**.

![Zablokovaný import pri chýbajúcej zručnosti a neplatnom súbore asistenta](github-missing-skills.png)

| Problém | Ako pokračovať |
| --- | --- |
| Neplatný súbor alebo hlavička asistenta | Opravte súbor podľa [príkladu definície asistenta](#pridanie-a-úprava-súborov-v-githube) a po sprístupnení na GitHube katalóg znova načítajte. |
| Viac záznamov s rovnakou identitou | Skontrolujte duplicity v aktuálnej doméne a upravte ich názvy alebo odstráňte nepotrebné záznamy. |
| Záznam sa od načítania katalógu zmenil | Ak medzitým niekto záznam vytvoril, zmazal, nahradil alebo upravil jeho inštrukcie, WebJET túto položku preskočí. Ostatné vybrané položky spracuje. Kliknite na **Znova načítať**, skontrolujte typ importu aj miestne inštrukcie a položku znova označte. |
| Priečinok alebo súbor nie je na GitHube dostupný | Overte, či bol katalóg publikovaný na nastavenej vetve a či je dostupné spojenie s GitHubom. |
| Chyba uloženia alebo neistý výsledok | Skontrolujte príslušný záznam v tabuľke. Neúspešné uloženia sa automaticky neopakujú; pred ďalším pokusom použite **Znova načítať**. |

## Nastavenie zdroja katalógu

Ak chcete použiť iný katalóg, nastavte premennú `ai_githubCatalogUrl` v časti **Nastavenia → Konfigurácia**. Predvolená adresa odkazuje na zdieľaný katalóg WebJET CMS.

```text
https://api.github.com/repos/webjetcms/webjetcms/contents/.wj-assistants?ref=main
```

URL používa GitHub Contents API. Časť `webjetcms/webjetcms` určuje vlastníka a repozitár, `.wj-assistants` koreňový priečinok katalógu a parameter `ref` vetvu alebo značku.

Import k adrese automaticky pridáva priečinok `skills` alebo `assistants`. Katalóg musí byť verejne dostupný, pretože požiadavky na GitHub neobsahujú prihlasovacie údaje.

## Pridanie a úprava súborov v GitHube

Nové súbory ukladajte priamo do príslušného priečinka katalógu v nastavenom repozitári a vetve. Pri predvolenej ceste má katalóg túto štruktúru:

```text
.wj-assistants/
├── README.md
├── assistants/
│   └── DOC-HTML-01 Website Builder.md
└── skills/
    ├── PageBuilder_1.0.md
    └── Webpages_Management_1.0.md
```

- **Zručnosť:** vytvorte `.wj-assistants/skills/<názov zručnosti>.md`. Názov súboru bez `.md` sa použije ako názov zručnosti vo WebJET CMS a celý obsah súboru ako jej inštrukcie. Ak do úvodnej hlavičky medzi riadkami `---` pridáte jednoriadkový údaj `description`, import ním vyplní prázdne pole **Opis**. Existujúci opis zostane zachovaný.
- **Asistent:** vytvorte `.wj-assistants/assistants/<názov súboru>.md`. Súbor začína konfiguráciou vo formáte JSON medzi riadkami `---`, po ktorej nasleduje prázdny riadok a inštrukcie. Povinné sú neprázdne textové hodnoty `name`, `provider`, `action`, `className` a `fieldTo`. Názov a poskytovateľa pri aktualizácii zachovajte.

Napríklad tento súbor pridá četového asistenta do rýchleho vyhľadávania. Pred importom pridajte zručnosť `Webpages_Management_1.0`, na ktorú odkazuje.

```markdown
---
{
  "name": "Správa stránok",
  "provider": "gemini",
  "model": "gemini-pro-latest",
  "active": true,
  "action": "live_chat",
  "className": "CHAT_SEARCH",
  "fieldTo": "top-search-field"
}
---

Pri úprave stránok postupuj podľa @skill(Webpages_Management_1.0).
```

Pri importe sa načítavajú súbory `.md` priamo v príslušnom priečinku. Ak zoznam z GitHubu obsahuje 1 000 alebo viac položiek, import ho odmietne ako neúplný. Počet zahŕňa aj položky, ktoré nie sú definíciami.

Pri úprave existujúcej definície zmeňte jej pôvodný súbor. Ak má import aktualizovať rovnaký záznam, zachovajte názov súboru zručnosti, pri asistentovi hodnoty `name` a `provider` v hlavičke.

Zmeny uložte do Gitu a odošlite na GitHub (`commit` a `push`) do vetvy určenej parametrom `ref`. Až potom budú dostupné v importe. Vo WebJET CMS otvorte **Importovať z GitHubu**, prípadne kliknite na **Znova načítať**, skontrolujte náhľad a importujte vybrané položky. Najprv importujte zručnosti a potom asistentov, ktorí ich používajú.
