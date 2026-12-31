# Prihlásenie a odhlásenie

## Prihlásenie

Do administrácie WebJET CMS sa prihlásite na adrese ```https://vasa-domena.sk/admin/```. Zobrazí sa prihlasovacia obrazovka:

![](logon.png)

v ktorej zadajte vaše prihlasovacie meno a heslo. Do prihlasovacieho dialógu je integrovaná kontrola kvality hesla, ak vaše heslo nedosahuje kvalitu minimálne 4 je potrebné heslo po prihlásení zmeniť na bezpečnejšie heslo (musí obsahovať viaceré veľké a malá písmená, číslice a špeciálne znaky ako ```.-_?/```).

Kliknutím na odkaz **Zabudnuté heslo** sa zobrazí formulár na zmenu hesla. Zadajte vašu emailovú adresu, ak je evidovaná v systéme dostanete na email odkaz na zmenu hesla. Kliknite na odkaz v maile, ktorý ste dostali pre zobrazenie formuláru na zmenu hesla.

Podľa nastavenia systému môže uplynúť platnosť vášho hesla, alebo nemusí už spĺňať bezpečnostné požiadavky. Vtedy sa po zadaní správneho hesla zobrazí výzva na zadanie nového hesla:

![](logon-weak-password.png)

Zadajte nové heslo tak, aby spĺňalo požadované kritéria.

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
