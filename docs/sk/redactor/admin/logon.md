# Prihlásenie a odhlásenie

## Prihlásenie

### Prihlásenie menom a heslom

Do administrácie WebJET CMS sa prihlásite na adrese ```https://vasa-domena.sk/admin/```. Zobrazí sa prihlasovacia obrazovka:

![](logon.png)

v ktorej zadajte vaše prihlasovacie meno a heslo. Do prihlasovacieho dialógu je integrovaná kontrola kvality hesla, ak vaše heslo nedosahuje kvalitu minimálne 4 je potrebné heslo po prihlásení zmeniť na bezpečnejšie heslo (musí obsahovať viaceré veľké a malá písmená, číslice a špeciálne znaky ako ```.-_?/```).

Kliknutím na odkaz **Zabudnuté heslo** sa zobrazí formulár na zmenu hesla. Zadajte vašu emailovú adresu, ak je evidovaná v systéme dostanete na email odkaz na zmenu hesla. Kliknite na odkaz v maile, ktorý ste dostali pre zobrazenie formuláru na zmenu hesla.

Podľa nastavenia systému môže uplynúť platnosť vášho hesla, alebo nemusí už spĺňať bezpečnostné požiadavky. Vtedy sa po zadaní správneho hesla zobrazí výzva na zadanie nového hesla:

![](logon-weak-password.png)

Zadajte nové heslo tak, aby spĺňalo požadované kritéria.

### Použiť prístupový kľúč

**Prístupový kľúč** (angl. *PassKey*) je moderná metóda prihlásenia, ktorá nahrádza tradičné heslo. Využíva asymetrické šifrovanie (štandard WebAuthn/FIDO2) – do systému sa ukladá iba verejná časť kľúča, súkromná zostáva uložená vo vašom zariadení. Prístupový kľúč je viazaný na konkrétnu doménu, čo zabraňuje phishingovým útokom.

![](passkey-logon.png)

#### Výhody oproti heslu

- **Vyššia bezpečnosť** – na serveri nie je uložené žiadne heslo, ktoré by mohlo uniknúť pri bezpečnostnom incidente.
- **Odolnosť voči phishingu** – kľúč funguje iba na adrese, pre ktorú bol vytvorený, na podvrhnutej stránke sa nepoužije.
- **Žiadne zabudnuté heslo** – prihlásenie funguje biometriou (odtlačok prsta, rozpoznanie tváre) alebo PIN-om zariadenia.
- **Rýchle prihlásenie** – nie je potrebné zadávať meno, heslo ani kód z autentifikátora.

#### Ako sa prihlásiť prístupovým kľúčom

Na prihlasovacej stránke kliknite na tlačidlo **Použiť prístupový kľúč**. Následne vás prehliadač vyzve na overenie totožnosti pomocou biometrie alebo PIN-u vášho zariadenia.

![](passkey-logon-button.png)

**Windows (Windows Hello)**

Systém zobrazí výzvu `Windows Hello`. Overte sa odtlačkom prsta, rozpoznaním tváre alebo zadaním PIN-u zariadenia. Po úspešnom overení budete automaticky prihlásený.

**macOS / iOS (Touch ID / Face ID)**

Systém zobrazí výzvu `Touch ID` alebo `Face ID`. Priložte prst na snímač alebo pozerajte do kamery. Po úspešnom overení budete automaticky prihlásený.

**Mobilné zariadenie (Android / iOS)**

Systém zobrazí výzvu na odomknutie zariadenia (odtlačok prsta, tvár alebo PIN). Po úspešnom overení budete automaticky prihlásený.

#### Pridanie nového prístupového kľúča

Prístupový kľúč pridáte po prihlásení kliknutím na vaše **meno v pravej hornej časti** hlavičky administrácie

![](passkeys-userselect.png)

a výberom položky **Prístupový kľúč**.

![](passkey-menu.png)

Zobrazí sa správca prístupových kľúčov.

![](passkey-table.png)

Nový prístupový kľúč pridáte kliknutím na ikonu <button class="btn btn-sm btn-success"><span><i class="ti ti-plus"></i></span></button>

1. Do poľa **Názov nového prístupového kľúča** zadajte pomenovanie (napr. Môj notebook), aby ste kľúče ľahko rozlíšili.
2. Kliknite na tlačidlo **Pridať**.
3. Prehliadač vás vyzve na overenie totožnosti biometriou alebo PIN-om zariadenia.
4. Po úspešnom overení sa kľúč zobrazí v zozname zaregistrovaných kľúčov.

![](passkey-register.png)

Zaregistrovaný kľúč môžete kedykoľvek odstrániť jeho označením a kliknutím na ikonu koša. Verejný kľúč sa ale takto odstráni len v databáze WebJET CMS, samotný privátny kľúč zostáva uložený vo vašom zariadení. Ak sa chcete uistiť, že kľúč už nebude možné použiť, musíte ho odstrániť aj z nastavení vášho zariadenia (napríklad v nastavení `Windows Hello` alebo `Apple heslách`).

!>**Upozornenie:** Prístupový kľúč je viazaný na konkrétne zariadenie a prehliadač. Ak sa chcete prihlasovať z viacerých zariadení, zaregistrujte ho na každom zariadení zvlášť, alebo využite cloud synchronizačnú službu na prenos kľúčov medzi zariadeniami (napríklad iCloud kľúčenka, `Google Password Manager`).

Možnosť prihlasovania prístupovým kľúčom môžete vypnúť nastavením konfiguračnej premennej `password_passKeyEnabled` na hodnotu `false`.

## Prihlásenie z nového zariadenia

WebJET CMS eviduje, z ktorého prehliadača sa prihlasujete do administrácie. Pri novom prehliadači vám odošle email a na [úvodnej obrazovke](welcome.md#systémové-upozornenia) zobrazí upozornenie **Prihlásili ste sa z nového prehliadača**. V administrácii môžete pracovať, upozornenie vám umožňuje skontrolovať, či ste sa prihlásili vy.

![](device-new-browser-email.png)

Zariadením sa tu rozumie konkrétny prehliadač a jeho profil, nie celý počítač. Upozornenie preto môžete dostať aj na svojom bežnom počítači pri prvom prihlásení po zavedení evidencie zariadení, po vymazaní cookies alebo v anonymnom okne. Bežné odhlásenie zapamätanie prehliadača nezruší.

![](device-my-devices.png)

Ak prihlásenie poznáte, potvrďte ho odkazom **Bol som to ja** v emaile alebo rovnakým tlačidlom pri upozornení. Tlačidlo v administrácii odošle emailový kód a zobrazí pole na jeho zadanie.

![](device-confirm-code.png)

Ak prihlásenie nepoznáte, postupujte podľa [návodu na zablokovanie zariadenia](welcome.md#ak-prihlásenie-nepoznáte). Vo [videu o prihlásení z nového prehliadača](welcome.md#nové-prihlásenie-z-neznámeho-zariadenia) uvidíte potvrdenie vlastného prihlásenia aj odhlásenie zablokovaného prehliadača.

![](device-block.png)

Po úspešnom dvojstupňovom overení sa nezablokovaný prehliadač potvrdí automaticky. Dostanete informačný email bez potreby ďalšieho potvrdenia.

## Overenie zablokovaného zariadenia

Ak ste prehliadač označili cez **Nebol som to ja** a zablokovali ho, pri ďalšom prihlásení sa po zadaní správneho mena a hesla zobrazí stránka **Overenie zablokovaného zariadenia**. Ak máte zapnuté [dvojstupňové overovanie](#dvojstupňové-overovanie), najprv zadáte aj kód z autentifikačnej aplikácie. Výzva na emailový kód je ďalší krok na odblokovanie prehliadača - neznamená, že ste zadali nesprávne heslo.

![Výzva na zadanie emailového kódu pri prihlásení zo zablokovaného prehliadača](logon-device-verification.png)

1. Otvorte emailovú schránku účtu uvedeného na obrazovke. WebJET CMS do nej automaticky odošle šesťmiestny kód.
2. V tom istom prehliadači, v ktorom ste začali prihlásenie, zadajte kód do poľa **Jednorazový kód z e-mailu**. Použite kód z emailu, nie kód z autentifikačnej aplikácie.
3. Kliknite na **Potvrdiť kód**. Prehliadač sa odblokuje, potvrdí a otvorí sa administrácia. Pri nasledujúcom prihlásení už toto overenie nepotrebuje, pokiaľ ho znova nezablokujete.

Email obsahuje údaje o zablokovanom prehliadači a kód na jeho odblokovanie a dokončenie prihlásenia:

![Email s kódom na odblokovanie zariadenia a dokončenie prihlásenia](logon-device-verification-email.png)

Kód platí **10 minút** a umožňuje najviac **5 pokusov**. Ak email neprišiel, skontrolujte aj nevyžiadanú poštu a adresu zobrazenú na obrazovke. Tlačidlom **Poslať nový kód** môžete po minúte vyžiadať ďalší email. Nový kód nahradí predchádzajúci. Opätovné odoslanie počas platnosti predchádzajúceho kódu neobnoví počet zostávajúcich pokusov. Po piatich neúspešných pokusoch počkajte na vypršanie platnosti kódu.

Pri nesprávnom alebo neplatnom kóde sa zobrazí chybové hlásenie a zostanete na overovacej stránke:

![Hlásenie po zadaní nesprávneho emailového kódu](logon-device-verification-error.png)

Celé overenie treba dokončiť do **15 minút**, inak sa prihláste znova. Tlačidlo **Zrušiť** ukončí rozpracované prihlásenie a prehliadač zostane zablokovaný. Bez správneho kódu zostáva administrácia neprístupná. Ak k emailovej schránke nemáte prístup, obráťte sa na správcu.

Pri špecifickom prihlásení cez `doFilterLogon` alebo hlavičku `wjlogontoken` sa zablokovaný prehliadač neprihlási a emailová výzva sa nezobrazí. Na odblokovanie otvorte v tom istom prehliadači bežný prihlasovací formulár `/admin/logon/` a dokončite overenie emailovým kódom. Potom môžete znova použiť pôvodný spôsob prihlásenia.

Rozpoznávanie slúži na prehľad o prihláseniach a upozornenie na neznámy prehliadač. Blokovanie sa viaže na cookie `wjdevice`, nie na fyzické zariadenie. Po vymazaní cookie sa prehliadač pri bežnom prihlásení zaeviduje ako nový. Táto funkcia preto nenahrádza silné heslo, zmenu prezradeného hesla ani dvojstupňové overovanie.

## Odhlásenie

Odkaz na odhlásenie sa nachádza v hlavičke administrácie v pravej hornej časti ako ikona ![](icon-logoff.png ":no-zoom"):

![](header-logoff.png)

Kliknutím na ikonu odhlásenia sa odhlásite z WebJET CMS. Z dôvodu bezpečnosti odporúčame, aby ste sa **vždy po skončení práce odhlásili** a nielen zatvorili okno v prehliadači.

!>**Upozornenie:** pri menšej veľkosti okna sa nezobrazuje hlavička, kliknite na ikonu hamburger menu ![](icon-hamburger.png ":no-zoom") pre zobrazenie hlavičky.

## Dvojstupňové overovanie

**Dvojstupňové overovanie** tiež známe ako **Dvojfaktorová autorizácia (2FA)** pomocou aplikácie `Google Authenticator` (alebo `Microsoft Authenticator`) zvyšuje bezpečnosť vášho konta, pretože okrem hesla je pre prihlásenie potrebné zadať aj kód z vášho mobilného zariadenia.

!>**Upozornenie:** Odporúčame nastaviť na všetky kontá, cez ktoré je možné spravovať používateľské účty a práva.

Pri predvolenom nastavení `2factorAuthEnabled=true` si administrátori môžu spravovať dvojstupňové overovanie vo svojom profile. Ak správu overovania zabezpečuje napríklad externý poskytovateľ identity cez SSO, môžete nastaviť `2factorAuthEnabled=false`. WebJET skryje položku **Dvojstupňové overovanie** a zablokuje aj prístup k REST rozhraniu na správu zariadení.

!> **Prihlásenie do WebJET-u sa tým nemení.** Ak už máte nastavené zariadenie, WebJET bude pri prihlásení naďalej vyžadovať kód. Pri `isGoogleAuthRequiredForAdmin=true` je overovanie povinné pre všetkých administrátorov. Tým, ktorí ešte nemajú nastavené zariadenie, WebJET pri prihlásení zobrazí QR kód.

Účet so zapnutým dvojstupňovým overovaním sa cez HTTP Basic, API kľúč (`x-auth-token`), `doFilterLogon` ani `wjlogontoken` neprihlási. Použite prihlasovací formulár. Pri povinnom dvojstupňovom overovaní to platí aj pre administrátora, ktorý si ešte nenastavil autentifikačnú aplikáciu.

### Nastavenie dvojstupňového overovania

Nastavenie `2FA` nájdete kliknutím na meno používateľa v pravej hornej časti

![](2fa_part_1.png)

následne sa zobrazí menu, v ktorej zvolíte možnosť **Dvojstupňové overovanie**

![](2fa_part_2.png)

Zobrazí sa Vám okno s nastavením dvojstupňového overovania.

![](2fa_part_3.png)

Pre ďalší krok, budete potrebovať nainštalovanú aplikáciu. V okne už sú pripravené linky pre aplikáciu `Google Authenticator`

- <a href="https://itunes.apple.com/us/app/google-authenticator/id388497605" target="_blank">Google Authenticator pre iOS</a>
- <a href="https://play.google.com/store/apps/details?id=com.google.android.apps.authenticator2" target="_blank">Google Authenticator pre Android</a>

ale môžete používať aj `Microsoft Authenticator` alebo inú aplikáciu podporujúcu `TOTP` kódy.

- <a href="https://apps.apple.com/us/app/microsoft-authenticator/id983156458" target="_blank">Microsoft Authenticator pre iOS</a>
- <a href="https://play.google.com/store/search?q=microsoft%20auth&c=apps" target="_blank">Microsoft Authenticator pre Android</a>

Zaškrtnite **Povoliť dvojstupňové overovanie**. V mobilnej aplikácii naskenujte QR kód zobrazený vo svojom profile alebo ručne zadajte kľúč pod ním. QR kód a kľúč na snímke sú iba ukážky.

![Nastavenie dvojstupňového overovania s poľami na aktuálne heslo a kód z nového zariadenia](2fa_part_4.png)

Zadajte **aktuálne heslo** do WebJET-u a **šesťmiestny kód z novej aplikácie**. Ak správca povolil [zapnutie bez opätovného zadania hesla](../../sysadmin/pentests/README.md#pravidlá-hesiel) (`2factorAuthAllowEnrollmentWithoutPassword=true`), pole pre heslo sa nezobrazí. Kód z aplikácie zadajte vždy.

Nastavenie potvrďte tlačidlom **OK**. Na dokončenie nastavenia máte 10 minút od zobrazenia QR kódu. Ak čas uplynie, obnovte stránku a naskenujte nový QR kód.

### Výmena zariadenia a vypnutie overovania

Ak prechádzate na nový telefón, ponechajte si prístup k pôvodnej aplikácii. V nastavení dvojstupňového overovania kliknite na **Vymeniť zariadenie**. Naskenujte QR kód novým telefónom, zadajte kódy z pôvodného aj nového zariadenia a kliknite na **OK**. Pôvodné nastavenie zostáva platné až do potvrdenia zmeny.

Ak chcete dvojstupňové overovanie vypnúť, zrušte zaškrtnutie možnosti **Povoliť dvojstupňové overovanie**, zadajte kód z aktuálneho zariadenia a kliknite na **OK**. Ak je overovanie povinné, môžete zariadenie vymeniť, ale overovanie sa nedá vypnúť.

### Prihlásenie so zadaním kódu

Pri nasledujúcom prihlásení zadáte svoje štandardné prihlasovacie údaje

![](2fa_part_5.png)

a ak sa **dvojstupňové overovanie** úspešne nastavilo, po zadaní mena a hesla budete ešte vyzvaný na zadanie kódu z autentifikačnej aplikácie.

![](2fa_part_6.png)

Môže nastať situácia, kedy zadanému kód vyprší platnosť, kým sa stihnete prihlásiť. V takom prípade musíte zadať nový kód vygenerovaný aplikáciou.

![](2fa_part_7.png)

Ak zadáte platný kód, budete úspešne prihlásený.

### Strata mobilného zariadenia

Pri strate zariadenia môžete stratiť prístup k účtu, preto odporúčame v aplikácii nastaviť zálohovanie dát, pre ich jednoduchú obnovu na novom zariadení. Ak používate viacej zariadení, je možné QR kód pri nastavení dvoj faktorovej autentifikácie pridať do viacerých zariadení, alebo rôznych aplikácií naraz.
