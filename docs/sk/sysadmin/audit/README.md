# Audit

Aplikácia Audit je nástroj pre sledovanie zmien v systéme. Sekcia Audit -> Vyhľadávanie umožňuje zobraziť a filtrovať jednotlivé zaznamenané hodnoty.
Filtrovanie je možné podľa typu auditných záznamov, času, používateľa atď.

![](audit-search.png)

## Dĺžka opisu udalosti

V časti **Nastavenia → Konfigurácia** určuje premenná `adminlogDescriptionMaxLength` dĺžku opisu udalosti pri zápise do databázy. Predvolená hodnota je `60000` znakov. Po doplnení údajov požiadavky (napríklad URI a domény) môže mať celý zápis najviac o 5 000 znakov viac. Pri hodnote `0` WebJET uloží opis aj údaje požiadavky bez tohto skrátenia.

Pred zvýšením alebo vypnutím limitu overte kapacitu stĺpca `description` v auditnej tabuľke. V dodanej schéme pre MariaDB má stĺpec `_adminlog_.description` typ `TEXT` s kapacitou 65 535 **bajtov**. Pri texte s diakritikou alebo emoji môže byť počet znakov podstatne menší. Ak potrebujete dlhšie záznamy, správca databázy môže napríklad zväčšiť stĺpec príkazom `ALTER TABLE _adminlog_ MODIFY description LONGTEXT` a potom zvýšiť limit vo WebJET CMS. [Typ TEXT v MariaDB](https://mariadb.com/docs/server/reference/data-types/string-data-types/text)

## Citlivé údaje v audite

Ak pri uložení konfiguračnej premennej zvolíte **Šifrovať**, nová hodnota má predponu `encrypted:`. V opise udalosti `CONF_UPDATE` WebJET CMS zaznamená iba názov premennej a novú hodnotu v zašifrovanom tvare. Pôvodnú hodnotu vynechá aj pri prvom zapnutí šifrovania.

Ak pri zmene vypnete šifrovanie, WebJET CMS skontroluje pôvodnú hodnotu uloženú v databáze. Ak má predponu `encrypted:`, vynechá ju aj v tomto prípade. Napríklad pri nahradení šifrovanej hodnoty textom `AAA` bude v opise len názov premennej a `AAA`.

Pri zmene medzi dvoma nešifrovanými hodnotami audit uvedie aj pôvodnú neprázdnu hodnotu z databázy. Pri prvom uložení premennej alebo ak sa pôvodnú hodnotu nepodarí načítať, uvedie iba novú hodnotu a názov premennej.

WebJET CMS maskuje parameter `hash` v údajoch požiadavky pridávaných do databázového auditu. Nastavenie `auditHideProperties` sa vzťahuje na polia pri auditovaní zmien JPA entít. Ak používate `adminlogCustomLogger`, vlastná implementácia dostane opis udalosti `CONF_UPDATE` zostavený podľa rovnakých pravidiel. [Odosielanie auditu do externej platformy](../../install/architecture.md#odosielanie-auditu-do-externej-platformy)

# Typy auditných záznamov

Každý auditný záznam automaticky zaznamená dátum a čas, ID prihláseného používateľa, IP adresu a ak je povolený reverzný DNS server aj meno počítača. Do textu auditného záznamu sa automaticky vkladá meno uzla clustra, URI adresa, doména a hodnota http hlavičky User-Agent.

- ```ADMINLOG_NOTIFY``` - zmena v zozname notifikácií v aplikácii Audit.
- `AI` - zmeny nastavení AI asistentov vrátane inštrukcií a záznamy o volaniach asistentov a nástrojov. [Rozsah auditu inštrukcií a odpovedí](../../redactor/ai/settings/README.md#audit-inštrukcií-a-odpovedí). V sekcii **Audit → Vyhľadávanie** zvoľte typ `AI` a do filtra **Opis** zadajte napríklad `AI tool: configuration_add`. Záznam obsahuje meno a ID asistenta, HTTP metódu, cestu a stavový kód odpovede. Pri ručnom volaní nástroja je pri jeho názve uvedené `(manual call)`. Ak zrušíte filter typu, uvidíte aj súvisiace auditné záznamy z dátových tabuliek, napríklad záznam typu `CONF_UPDATE` o zmene konfiguračnej premennej. V stĺpci **Používateľ** vidíte, v koho mene nástroj konal.
- ```BANNER``` - operácie v aplikácii Bannerový systém
- ```BASKET``` - operácie v aplikácii Elektronický obchod
- ```CALENDAR``` - operácie v aplikácii Kalendár udalostí
- ```CONF_DELETE``` - zmazanie konfiguračnej premennej, zaznamená jej meno
- `CONF_UPDATE` - pridanie alebo zmena konfiguračnej premennej v sekcii Nastavenia. [Obsah záznamu pri zapnutom a vypnutom šifrovaní](#citlivé-údaje-v-audite)
- ```COOKIE_ACCEPTED``` - akceptovanie cookie na web stránke
- ```COOKIE_REJECTED``` - zamietnutie použitia cookies na web stránke
- ```CRON``` - zaznamená beh úloh na pozadí, ak je zaškrtnutá možnosť Auditovať. Ukladá aj chyby pri vykonávaní úloh (ak nastanú), v takom prípade zaznamená ```Stack Trace```.
- ```DATA_DELETING``` - zaznamenáva vykonanie mazania dát v Nastavenia-Mazanie dát. Zaznamená kľúč ktorý sa v cache zmazal, alebo ```ALL``` pre zmazanie všetkého. Pri mazaní cache obrázkov zaznamená cestu k adresáru. Pri mazaní persistent cache zaznamená ID záznamu.
- ```DMAIL``` - aplikácia Hromadný email
- ```DMAIL_AUTOSENDER``` - používa sa v špeciálnej situácii automatického odosielania hromadného emailu
- ```DMAIL_BLACKLIST``` - zmena v Hromadný email->Odhlásené e-maily
- ```DMAIL_DOMAINLIMITS``` - zmena v Hromadný email->Doménové limity
- ```EXPORT_WEBJET``` - nepoužíva sa
- ```EXPORT``` - operácie v aplikácii Export dát (pridanie, zmena, zmazanie exportu dát)
- ```FILE_CREATE``` - vytvorenie súboru alebo adresáru, zaznamená cestu
- ```FILE_DELETE``` - zmazanie súboru alebo adresáru, zaznamená cestu
- ```FILE_EDIT``` - premenovanie, alebo editácia súboru, zaznamená cestu
- ```FILE_SAVE``` - uloženie súboru, napr. pri jeho kopírovaní / presúvaní a podobne. Zaznamená cestu k súboru
- ```FILE_UPLOAD``` - nahratie súboru do WebJETu, či už cez klasické nahratie, alebo Drag & Drop. Typicky zaznamenáva cestu k nahratému súboru.
- ```FORMMAIL``` - odoslanie formuláru. Zaznamená úspešné odoslanie s hlásením ```FormMail formName:``` meno formuláru, zoznam príjemcov a ```referer```. Pri neúspechu zaznamená dôvod ne odoslania s hlásením ```ERROR: formName:``` meno formuláru, ```fail:``` dôvod ne odoslania. Zaznamenáva aj detekciu spamu hlásením ```detectSpam TRUE:``` dôvod detekcie ako spam.
- ```FORM_ARCHIVE``` - archivácia formuláru, zaznamená meno formuláru
- ```FORM_DELETE``` - zmazanie formuláru, zaznamená meno formuláru a prípadne ID ak sa jedná o zmazanie jedného záznamu
- ```FORM_EXPORT``` - export formuláru cez záložku Exportovať, aktuálne sa nezaznamenáva univerzálny export cez tlačítka pod tabuľkou. Podľa tohto záznamu sa určuje dátum posledného exportu pre možnosť exportu od posledného exportu.
- ```FORM_REGEXP``` - zmena v Formuláre->Regulárne výrazy
- ```FORM_VIEW``` - nepoužíva sa
- ```FORUM_SAVE``` - zaznamená detekciu vulgarizmu v diskusnom fóre
- ```FORUM``` - operácie v aplikácii Diskusia
- ```GALLERY``` - zmeny v aplikácii Galéria - vytvorenie adresára, pridanie/zmazanie fotky
- ```GDPR_FORMS_DELETE``` - aplikácia GDPR, mazanie starých formulárov
- ```GDPR_USERS_DELETE``` - aplikácia GDPR, mazanie starých používateľov
- ```GDPR_BASKET_INVOICES_DELETE``` - aplikácia GDPR, mazanie  starých objednávok z elektronického obchodu
- ```GDPR_EMAILS_DELETE``` - aplikácia GDPR, mazanie starých emailov
- ```GDPR_REGEXP``` - aplikácia GDPR, správa regulárnych výrazov
- ```GDPR_DELETE``` - aplikácia GDPR, nastavenie mazania dát
- ```GDPR_COOKIES``` - aplikácia GDPR, správa cookies
- ```GROUP``` - vytvorenie / uloženie / zmazanie adresára v sekcii Web stránky
- ```HELPDESK``` - nepoužíva sa
- ```HELP_LAST_SEEN``` - používa sa na evidenciu dátumu zobrazenia sekcie Čo je nové v pomocníkovi. Pri prihlasovaní sa v tejto sekcii hľadá najnovší súbor a porovnáva sa voči zaznamenanému dátumu v Audite. Ak existuje novší súbor, zobrazí sa po prihlásení vyskakovacie okno pomocníka so sekciou Čo je nové.
- ```IMPORTXLS``` - importu Excel súboru, používa sa v zákazníckych implementáciách. Zaznamenáva cestu k importovanému súboru a jeho veľkosť
- ```IMPORT_WEBJET``` - nepoužíva sa
- ```INIT``` - inicializácia WebJETu (štart), zaznamenáva cestu k adresáru v ktorom bol WebJET na aplikačnom serveri spustený a číslo verzie WebJETu
- ```INQUIRY``` - operácie v aplikácii Anketa
- ```INQUIRY``` - pridanie otázky v aplikácii Anketa, zaznamená text otázky
- ```INSERT_SCRIPT``` - zmena v aplikácii Skripty
- ```INVENTORY``` - operácie v aplikácii Majetok
- ```JSPERROR``` - chyba pri vykonávaní JSP súboru pri zobrazení web stránky, zaznamená ```Stack Trace``` chyby
- ```MEDIA``` - operácia s Médiami (karta Média vo web stránke).
- ```MEDIA_GROUP``` - aplikácia správa skupín médií.
- ```PAGE_DELETE``` - zmazanie, presun do koša, alebo požiadanie o zmazanie stránky, zaznamená ID stránky
- ```PAGE_UPDATE``` - zaznamenáva zmeny v stránke mimo štandardného uloženia v editore - hromadné operácie v zozname stránok
- ```PAYMENT_GATEWAY``` - volanie platobnej brány v aplikácii Elektronický obchod
- ```PEREX_GROUP_CREATE``` - vytvorenie perex skupiny, zaznamená jej meno
- ```PEREX_GROUP_DELETE``` - zmazanie perex skupiny, zaznamená jej meno a ID
- ```PEREX_GROUP_UPDATE``` - zmena perex skupiny, zaznamená jej meno
- ```PERSISTENT_CACHE``` - zmena v Mazanie dát->Persistent cache objekty
- ```PROP_DELETE``` - zmazanie prekladového textu, zaznamená jazyk a kľúč
- ```PROP_UPDATE``` - editácia prekladového textu (v sekcii Nastavenia), zaznamená jazyk, kľúč a hodnotu
- ```PROXY``` - operácie v aplikácii proxy
- ```QA``` - operácie v aplikácii Otázky a odpovede
- ```REDIRECT_CREATE``` - vytvorenie nového presmerovania (url alebo domény)
- ```REDIRECT_DELETE``` - zmazanie presmerovania (url alebo doména), zaznamená zdroj a pre doménu aj cieľ presmerovania
- ```REDIRECT_UPDATE``` - zmena presmerovania (url alebo domény), zaznamená zdrojovú a cieľovú adresu
- ```RUNTIME_ERROR``` - zaznamená chýbajúcu šablónu pre zobrazenie stránky
- ```SAVEDOC``` - uloženie web stránky v Editore, zaznamenáva aj žiadosti o schválenie. Zaznamenáva titulok stránky, ID stránky a ID v histórii
- ```SENDMAIL``` - odoslanie emailu (mimo formulárov), zaznamená email odosielateľa, príjemcu a predmet emailu
- ```SE_SITEMAP``` - generovanie súboru ```/sitemap.xml```, zaznamená ID adresára pre ktorý sa mapa stránky generuje a obsah hlavičky User-Agent
- ```SQLERROR``` - databázová chyba, zaznamená SQL chybu, zdroj chyby a ```Stack Trace```
- ```TEMPLATE_DELETE``` - zmazanie šablóny, zaznamená meno zmazanej šablóny
- ```TEMPLATE_INSERT``` - vytvorenie novej šablóny, zaznamená jej meno
- ```TEMPLATE_UPDATE``` - zmena v šablóne, zaznamená zoznam zmenených polí
- ```TEMPLATE_GROUP``` - zmena v skupine šablón
- ```TIP``` - operácie v aplikácii Tip dňa
- ```TOOLTIP``` - zmena v aplikácii Tooltip
- ```UPDATEDB``` - vykonanie zmeny v databáze cez admin konzolu
- ```USER_AUTHORIZE``` - autorizácia používateľa (schválenie prístupu do zaheslovanej sekcie). Zaznamenáva ID zmazaného používateľa, ak je známe aj jeho ```login``` a meno.
- ```USER_CHANGE_PASSWORD``` - audituje zmenu hesla používateľa. Na základe dátumu sa počíta interval zmeny hesla (ak je nastavený)
- ```USER_DELETE``` - zmazanie používateľa. Zaznamenáva ID zmazaného používateľa, ak je známe aj jeho ```login``` a meno.
- ```USER_EDIT``` - zaznamená udalosť otvorenia editácie používateľa, nejedná sa ešte o jeho uloženie. Zaznamená ID používateľa, ```login``` a meno.
- ```USER_GROUP_DELETE``` - zmazanie skupiny používateľov, zaznamená meno skupiny a jej ID
- ```USER_GROUP_INSERT``` - vytvorenie novej skupiny používateľov, zaznamená meno novej skupiny a jej typ
- ```USER_GROUP_UPDATE``` - uloženie skupiny používateľov, zaznamená meno skupiny a zoznam zmien
- ```USER_INSERT``` - vytvorenie nového používateľa (alebo nová registrácia v zaheslovanej sekcii). Zaznamená ID používateľa, ```login``` a meno.
- ```USER_LOGOFF``` - odhlásenie používateľa kliknutím na ikonu odhlásenia, zaznamená prihlasovacie meno a informáciu o tom, či sa jedná o administrátora alebo registrovaného návštevníka
- ```USER_LOGON``` - prihlásenie používateľa, zaznamená prihlasovacie meno a informáciu o tom, či sa jedná o administrátora alebo registrovaného návštevníka. Zaznamená aj udalosť zadania neplatného hesla, ak používateľ nie je autorizovaný alebo prihlasovacie meno je neznáme
- ```USER_PERM_GROUP``` - operácie so skupinami práv, zaznamená meno skupiny a pri zmene zoznam zmien
- ```USER_SAVE``` - zaznamenáva zmeny v používateľovi v zaheslovanej sekcii (ak obsahuje formulár pre zmenu údajov)
- ```USER_UPDATE``` - uloženie existujúceho používateľa. Zaznamenáva aktuálne nastavenie práv a zmeny v zadaných údajoch
- ```WEB_SERVICES``` - volanie zákazníckych ```WebServices``` (použitie záleži od implementácie pre konkrétneho zákazníka)
- ```XSRF``` - XSRF útok na server (nepovolený referer header), zaznamená hodnotu doménového mena z ```referer``` hlavičky
- ```XSS``` - XSS útok na server alebo priame (nepovolené) volanie JSP súboru. Zaznamená URL adresu alebo výraz kvôli ktorému sa útok vyhodnotil (napr. nepovolený token v URL, nepovolené HTTP metóda). Zaznamenáva aj ukradnutie cookie (zmena IP adresy session).

# Špeciálny formát auditu

V prípade potreby je možné do WebJETu doplniť kód, ktorý audit záznamy bude ukladať do špeciálneho súboru, alebo posielať na určenú službu. Je potrebné nastaviť konf. premennú ```adminlogCustomLogger``` na Java triedu, ktorá implementuje triedu ```sk.iway.iwcm.AdminlogCustomLogger```. Pri každom zápise sa volá metóda ```addLog(logType, requestBean, descriptionParam, timestamp)```

